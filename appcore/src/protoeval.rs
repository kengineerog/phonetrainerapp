//! Mask and evaluation rules of the automatic prototype (Rust migration step 4i, v1.49.10).
//!
//! Replaces the rules of `PrototypeFormat` (`PrototypeFormat.kt`) that decide which vocabulary
//! mask is valid ([`normalize_mask`], [`vocab_mask`]), how a mask or a uniform-reference label
//! is printed or read ([`vocab_label`], [`ids_from_label`]) and which uniform reference the
//! held-out line shows ([`eval_reference`]). The KDoc of the replaced Kotlin functions is the
//! specification:
//! - `normalize_mask`: a value in `[2, 256000]` is a mask, anything else (0, 1, negative,
//!   above the head) is 0 = off (the engine's `Model::setConfig` uses the same rule).
//! - `vocab_mask(vocab_size, min_vocab)`: the vocabulary size when it is above `min_vocab` and
//!   below 256,000, else 0.
//! - `vocab_label(mask)`: `"256,000"` for a normalized mask of 0, else the mask with Java
//!   `%,d` grouping (`"11,262"`).
//! - `ids_from_label(label)`: remove every `,` and space, trim with the Kotlin `String.trim()`
//!   set (`hf::trim_kotlin`), then the text must be non-empty and made of decimal digits only
//!   (Kotlin `Char.isDigit()` = Java `Character.isDigit`: ASCII digits and the 36 BMP `Nd`
//!   blocks of `netupdate::nd_digit`; an astral digit is two UTF-16 chars in Kotlin and is not
//!   a digit); the number must fit an `Int` (`toIntOrNull()`; a larger value is 0) and is
//!   normalized with `normalize_mask`.
//! - `loss_mask(result_json)`: `normalize_mask(optInt("vocabLossMask", 0))` read from a result
//!   text with the org.json 20240303 readers of `jsonfields.rs`.
//! - `eval_mask(eval_json)`: `normalize_mask(optInt("vocabMaskHi", 0))` when
//!   `optBoolean("ok", false)` is true, else 0.
//! - `eval_reference(result_json)`: the (uniform value, ln label) pair of the held-out line.
//!   `label` = `optString("evalUniformLabel", "")`; `ids` = `ids_from_label(label)`;
//!   `stored` = `optDouble("evalUniformNll", -1.0)` when the key is present (`has`), else -1.
//!   When `ids > 0`: `(ln ids, label)`. Else when `stored` is above 0 and within 5e-4 of
//!   `ln 256000`: `(ln 256000, "256,000")`. Else when `stored > 0`: `(stored, "")`. Else
//!   `(ln 256000, "256,000")`.
//!
//! The number text of the held-out line stays in Kotlin (`unseenSummary`): it formats the NLL,
//! bits/token, token count and the reference with `String.format(Locale.US, ...)`. The exact
//! rounding of `%.3f` / `%.2f` at a tie belongs to the platform `Formatter` (JDK 21 rounds the
//! shortest decimal text, so `%.3f` of 1.0005 is `1.001`; older JDK and Android libcore
//! Formatter code rounds the binary value, `1.000`). The core therefore returns the reference
//! value as its exact `f64` bits (decimal text of `to_bits()`) and the label, and Kotlin
//! prints it; a `String[2]` = [bits, label]. An invalid result text counts as an empty object
//! (all defaults).
//!
//! There are no Android or JNI types here.

use crate::hf::trim_kotlin;
use crate::jsonfields::{opt_bool, opt_double, opt_int, opt_string};
use crate::netupdate::nd_digit;
use serde_json::{Map, Value};

/// Output ids of the model head (`PrototypeFormat.VOCAB_SIZE`).
pub const VOCAB_SIZE: i32 = 256_000;
/// Smallest id count the engine treats as a vocabulary mask (1 is normalized to off).
pub const MASK_MIN: i32 = 2;
/// Label of the full output head: 256,000 ids (`PrototypeFormat.VOCAB_LABEL`).
pub const VOCAB_LABEL: &str = "256,000";

/// Uniform-guess cross-entropy over the 256,000 output ids: ln(256,000) (Kotlin
/// `PrototypeFormat.UNIFORM_NLL`).
pub fn uniform_nll() -> f64 {
    (VOCAB_SIZE as f64).ln()
}

/// Normalized mask count: a value in `[MASK_MIN, VOCAB_SIZE]` is a mask, anything else is 0.
pub fn normalize_mask(mask: i32) -> i32 {
    if (MASK_MIN..=VOCAB_SIZE).contains(&mask) {
        mask
    } else {
        0
    }
}

/// Mask an automatic run uses for a vocabulary of `vocab_size` ids: the vocabulary size when it
/// is above `min_vocab` and below the full head, else 0.
pub fn vocab_mask(vocab_size: i32, min_vocab: i32) -> i32 {
    if vocab_size > min_vocab && vocab_size < VOCAB_SIZE {
        vocab_size
    } else {
        0
    }
}

/// Java `String.format(Locale.US, "%,d", n)` for a 32-bit int: decimal digits grouped by three
/// with commas (`11262` → `"11,262"`, `-1234567` → `"-1,234,567"`, `i32::MIN` included).
fn group_int(n: i32) -> String {
    let digits = (n as i64).unsigned_abs().to_string();
    let mut out = String::with_capacity(digits.len() + digits.len() / 3 + 1);
    if n < 0 {
        out.push('-');
    }
    let head = digits.len() % 3;
    for (i, c) in digits.chars().enumerate() {
        if i != 0 && i % 3 == head {
            out.push(',');
        }
        out.push(c);
    }
    out
}

/// Id-count label for a uniform reference: `256,000` for mask 0, the grouped mask otherwise.
pub fn vocab_label(mask: i32) -> String {
    if normalize_mask(mask) > 0 {
        group_int(mask)
    } else {
        VOCAB_LABEL.to_string()
    }
}

/// Id count parsed from a uniform-reference label such as `"11,262"` or `"256,000"`; 0 when the
/// label is not a usable mask count (empty, not only digits, or outside the mask range).
pub fn ids_from_label(label: &str) -> i32 {
    let filtered: String = label.chars().filter(|&c| c != ',' && c != ' ').collect();
    let digits = trim_kotlin(&filtered);
    if digits.is_empty() {
        return 0;
    }
    let mut value: i64 = 0;
    for c in digits.chars() {
        let d = if c.is_ascii_digit() {
            (c as u32) - ('0' as u32)
        } else {
            match nd_digit(c) {
                Some(v) => v,
                None => return 0,
            }
        };
        value = value * 10 + d as i64;
        if value > i32::MAX as i64 {
            return 0; // Kotlin toIntOrNull() gives null
        }
    }
    normalize_mask(value as i32)
}

/// A JSON text as an object; an invalid text or another JSON value counts as empty.
fn object_of(text: &str) -> Map<String, Value> {
    match serde_json::from_str::<Value>(text) {
        Ok(Value::Object(m)) => m,
        _ => Map::new(),
    }
}

/// Normalized loss mask of a result: 0 = the loss covers all 256,000 output ids, otherwise the
/// scored id count (`optInt("vocabLossMask", 0)` through `normalize_mask`).
pub fn loss_mask(result_json: &str) -> i32 {
    normalize_mask(opt_int(&object_of(result_json), "vocabLossMask", 0))
}

/// Normalized mask an evaluator result scored with: `optBoolean("ok", false)` must be true, then
/// `optInt("vocabMaskHi", 0)` through `normalize_mask`; else 0.
pub fn eval_mask(eval_json: &str) -> i32 {
    let o = object_of(eval_json);
    if opt_bool(&o, "ok", false) {
        normalize_mask(opt_int(&o, "vocabMaskHi", 0))
    } else {
        0
    }
}

/// Uniform reference and ln label of the held-out line: see the module rules.
fn reference(o: &Map<String, Value>) -> (f64, String) {
    let label = opt_string(o.get("evalUniformLabel"), "");
    let ids = ids_from_label(&label);
    let stored = if o.contains_key("evalUniformNll") { opt_double(o, "evalUniformNll", -1.0) } else { -1.0 };
    let uniform = uniform_nll();
    if ids > 0 {
        ((ids as f64).ln(), label)
    } else if stored > 0.0 && (stored - uniform).abs() < 5e-4 {
        (uniform, VOCAB_LABEL.to_string())
    } else if stored > 0.0 {
        (stored, String::new())
    } else {
        (uniform, VOCAB_LABEL.to_string())
    }
}

/// Uniform reference of the held-out line taken from a result text: `[uniform bits, ln label]`,
/// where the bits are the decimal text of the `f64` bit pattern (`0x…` as a `u64` decimal) and
/// the label is empty when the line prints no `(ln …)` suffix. Kotlin formats the number text.
pub fn eval_reference(result_json: &str) -> [String; 2] {
    let (v, ln) = reference(&object_of(result_json));
    [v.to_bits().to_string(), ln]
}

#[cfg(test)]
mod tests {
    use super::*;

    fn bits(s: &str) -> f64 {
        f64::from_bits(s.parse::<u64>().unwrap())
    }

    #[test]
    fn mask_rules_and_labels() {
        assert_eq!(normalize_mask(0), 0);
        assert_eq!(normalize_mask(1), 0);
        assert_eq!(normalize_mask(-4), 0);
        assert_eq!(normalize_mask(2), 2);
        assert_eq!(normalize_mask(11262), 11262);
        assert_eq!(normalize_mask(256000), 256000);
        assert_eq!(normalize_mask(256001), 0);
        assert_eq!(normalize_mask(i32::MAX), 0);
        assert_eq!(normalize_mask(i32::MIN), 0);
        assert_eq!(vocab_mask(11262, 16), 11262);
        assert_eq!(vocab_mask(17, 16), 17);
        assert_eq!(vocab_mask(16, 16), 0);
        assert_eq!(vocab_mask(0, 16), 0);
        assert_eq!(vocab_mask(256000, 16), 0);
        assert_eq!(vocab_mask(300000, 16), 0);
        assert_eq!(vocab_mask(255999, 16), 255999);
        assert_eq!(vocab_label(0), "256,000");
        assert_eq!(vocab_label(1), "256,000");
        assert_eq!(vocab_label(-1), "256,000");
        assert_eq!(vocab_label(300000), "256,000");
        assert_eq!(vocab_label(2), "2");
        assert_eq!(vocab_label(999), "999");
        assert_eq!(vocab_label(1000), "1,000");
        assert_eq!(vocab_label(11262), "11,262");
        assert_eq!(vocab_label(256000), "256,000");
        // Java %,d grouping of a negative int and of Int.MIN_VALUE.
        assert_eq!(group_int(-1234567), "-1,234,567");
        assert_eq!(group_int(0), "0");
        assert_eq!(group_int(i32::MIN), "-2,147,483,648");
        assert_eq!(group_int(123), "123");
        assert_eq!(group_int(1234), "1,234");
    }

    #[test]
    fn ids_from_label_follows_kotlin_digit_rules() {
        assert_eq!(ids_from_label("11,262"), 11262);
        assert_eq!(ids_from_label("256,000"), 256000);
        assert_eq!(ids_from_label("11 262"), 11262);
        assert_eq!(ids_from_label(" 11,262 "), 11262);
        assert_eq!(ids_from_label("\u{A0}11,262\t"), 11262); // NBSP and tab are trimmed
        assert_eq!(ids_from_label("\u{2007}11,262\u{202F}"), 11262);
        assert_eq!(ids_from_label("\u{0085}11,262"), 0); // NEL is not trimmed by Kotlin trim()
        assert_eq!(ids_from_label("011262"), 11262); // leading zero is a digit
        assert_eq!(ids_from_label("2"), 2);
        assert_eq!(ids_from_label("1"), 0); // normalized to off
        assert_eq!(ids_from_label("0"), 0);
        assert_eq!(ids_from_label("300,000"), 0);
        assert_eq!(ids_from_label("2147483647"), 0); // parses, then normalized to off
        assert_eq!(ids_from_label("2147483648"), 0); // toIntOrNull() gives null
        assert_eq!(ids_from_label("99999999999999999999"), 0);
        assert_eq!(ids_from_label("-11262"), 0);
        assert_eq!(ids_from_label("+11262"), 0);
        assert_eq!(ids_from_label("11.262"), 0);
        assert_eq!(ids_from_label(""), 0);
        assert_eq!(ids_from_label(","), 0);
        assert_eq!(ids_from_label("n/a"), 0);
        // Unicode decimal digits parse like Kotlin toIntOrNull() (Character.digit).
        assert_eq!(ids_from_label("\u{0661}\u{0661}\u{0662}\u{0666}\u{0662}"), 11262); // Arabic-Indic
        assert_eq!(ids_from_label("\u{FF11}\u{FF11}\u{FF12}\u{FF16}\u{FF12}"), 11262); // fullwidth
        assert_eq!(ids_from_label("\u{0967}\u{0968}"), 12); // Devanagari 12 -> 12
        // An astral digit is two UTF-16 chars in Kotlin: not a digit there.
        assert_eq!(ids_from_label("\u{1D7CF}"), 0);
        assert_eq!(ids_from_label("\u{00B2}"), 0); // superscript two is not a decimal digit
    }

    #[test]
    fn json_masks_follow_org_json_readers() {
        assert_eq!(loss_mask(r#"{"vocabLossMask":11262}"#), 11262);
        assert_eq!(loss_mask(r#"{"vocabLossMask":2}"#), 2);
        assert_eq!(loss_mask(r#"{"vocabLossMask":256000}"#), 256000);
        assert_eq!(loss_mask(r#"{"vocabLossMask":1}"#), 0);
        assert_eq!(loss_mask(r#"{"vocabLossMask":-4}"#), 0);
        assert_eq!(loss_mask(r#"{"vocabLossMask":300000}"#), 0);
        assert_eq!(loss_mask(r#"{"vocabLossMask":"11262"}"#), 11262); // numeric string
        assert_eq!(loss_mask(r#"{"vocabLossMask":11262.9}"#), 11262); // truncated
        assert_eq!(loss_mask(r#"{"vocabLossMask":true}"#), 0);
        assert_eq!(loss_mask(r#"{"vocabLossMask":null}"#), 0);
        assert_eq!(loss_mask("{}"), 0);
        assert_eq!(loss_mask("not json"), 0);
        assert_eq!(loss_mask("[1]"), 0);
        assert_eq!(eval_mask(r#"{"ok":true,"vocabMaskHi":11262}"#), 11262);
        assert_eq!(eval_mask(r#"{"ok":"TRUE","vocabMaskHi":"11262"}"#), 11262);
        assert_eq!(eval_mask(r#"{"ok":false,"vocabMaskHi":11262}"#), 0);
        assert_eq!(eval_mask(r#"{"vocabMaskHi":11262}"#), 0);
        assert_eq!(eval_mask(r#"{"ok":"yes","vocabMaskHi":11262}"#), 0);
        assert_eq!(eval_mask(r#"{"ok":true,"vocabMaskHi":300000}"#), 0);
        assert_eq!(eval_mask(r#"{"ok":true}"#), 0);
        assert_eq!(eval_mask("not json"), 0);
    }

    #[test]
    fn reference_choice_matches_the_prototype_format_rule() {
        let full = uniform_nll();
        assert!((full - 12.4529327).abs() < 1e-6);
        // A valid label wins and prints its own text next to ln(ids).
        let a = eval_reference(r#"{"evalUniformLabel":"11,262"}"#);
        assert_eq!(bits(&a[0]), 11262f64.ln());
        assert_eq!(a[1], "11,262");
        let b = eval_reference(r#"{"evalUniformLabel":"256,000","evalUniformNll":9.5}"#);
        assert_eq!(bits(&b[0]), full);
        assert_eq!(b[1], "256,000");
        // No valid label: the stored NLL decides.
        let c = eval_reference(r#"{"evalUniformLabel":"n/a","evalUniformNll":12.4529}"#);
        assert_eq!(bits(&c[0]), full); // within 5e-4 of ln 256,000
        assert_eq!(c[1], "256,000");
        let d = eval_reference(r#"{"evalUniformLabel":"n/a","evalUniformNll":12.452}"#);
        assert_eq!(bits(&d[0]), 12.452); // no guessed id count: no (ln …) text
        assert_eq!(d[1], "");
        let e = eval_reference(r#"{"evalUniformNll":9.5}"#);
        assert_eq!(bits(&e[0]), 9.5);
        assert_eq!(e[1], "");
        // Nothing usable: ln 256,000 with its label.
        let f = eval_reference("{}");
        assert_eq!(bits(&f[0]), full);
        assert_eq!(f[1], "256,000");
        let g = eval_reference(r#"{"evalUniformLabel":"1","evalUniformNll":0.0}"#);
        assert_eq!(bits(&g[0]), full);
        assert_eq!(g[1], "256,000");
        let h = eval_reference("not json");
        assert_eq!(bits(&h[0]), full);
        assert_eq!(h[1], "256,000");
        // Spacing in the label is kept in the printed suffix, like the replaced Kotlin rule.
        let i = eval_reference(r#"{"evalUniformLabel":" 11 262 "}"#);
        assert_eq!(bits(&i[0]), 11262f64.ln());
        assert_eq!(i[1], " 11 262 ");
        // A numeric label is read through optString ("11262"), then parsed.
        let j = eval_reference(r#"{"evalUniformLabel":11262}"#);
        assert_eq!(bits(&j[0]), 11262f64.ln());
        assert_eq!(j[1], "11262");
        // A non-finite stored NLL is above 0: printed as stored without an ln suffix.
        let k = eval_reference(r#"{"evalUniformNll":"1e400"}"#);
        assert!(bits(&k[0]).is_infinite() && bits(&k[0]) > 0.0);
        assert_eq!(k[1], "");
        // The stored value must be above 0: zero and negative give the full-head default.
        let l = eval_reference(r#"{"evalUniformNll":-3.0}"#);
        assert_eq!(bits(&l[0]), full);
        assert_eq!(l[1], "256,000");
        // A NLL just outside the 5e-4 window is printed alone.
        let m = eval_reference(&format!(r#"{{"evalUniformNll":{:.6}}}"#, full + 6e-4));
        assert!((bits(&m[0]) - (full + 6e-4)).abs() < 1e-6);
        assert_eq!(m[1], "");
        // An org.json-coerced value: a boolean is not a number.
        let n = eval_reference(r#"{"evalUniformNll":true}"#);
        assert_eq!(bits(&n[0]), full);
        assert_eq!(n[1], "256,000");
    }
}
