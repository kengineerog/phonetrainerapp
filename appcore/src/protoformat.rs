//! Rate, budget and label texts of the automatic prototype (Rust migration step 4j, v1.49.12).
//!
//! Replaces the rule and text logic of `PrototypeFormat` (`PrototypeFormat.kt`) that does not
//! depend on the platform floating-point formatter: the engine learning-rate scale rule and its
//! texts, the automatic-prototype budget table with its labels, the Custom budget rules, the
//! stable budget settings keys, the ETA text and the grouped decimal texts (`%,d`). The KDoc of
//! the replaced Kotlin functions was the specification; the function docs below state each rule
//! once.
//!
//! The Kotlin side keeps the UI tables and mirrors the constants here (`RATE_CHOICES`,
//! `AUTO_BUDGETS`, the Custom budget limits; `AUTO_BUDGET_PREF_KEYS` is built from
//! `budget_pref_key`). `CoreProtoTest` locks the copies to these rules.
//!
//! `f3` and `pct` stay in Kotlin (`String.format(Locale.US, "%.3f"` / `"%.1f%%"`): the rounding
//! of a tie belongs to the platform `Formatter` (JDK 21 rounds the shortest decimal text, older
//! JDK and Android libcore round the binary value), so no single Rust rule can match the host
//! tests and the phone together. `floats` stays Kotlin too (a `JSONArray` accessor of a chart
//! series, no rule).
//!
//! There are no Android or JNI types here.

use crate::hf::trim_kotlin;
use crate::netupdate::nd_digit;

/// Smallest learning-rate multiplier (`flipScale`) the engine accepts: 1/16.
pub const SCALE_MIN: f64 = 0.0625;
/// Largest learning-rate multiplier (`flipScale`) the engine accepts: 16.
pub const SCALE_MAX: f64 = 16.0;
/// Custom budget limits in chunks of 16 tokens: 1..4,096 chunks (16..65,536 tokens).
pub const CUSTOM_CHUNKS_MIN: i32 = 1;
pub const CUSTOM_CHUNKS_MAX: i32 = 4096;
/// Learning-rate choices offered by the Training tab and experiment 13 (`RATE_CHOICES`), in
/// display order; the order decides ties of [`rate_choice_index`] (the earlier offer wins).
pub const RATE_CHOICES: [f64; 6] = [1.0, 0.5, 0.25, 0.125, 2.0, 4.0];
/// Automatic-prototype presets (`AUTO_BUDGETS`): name, chunks (16 tokens each) and
/// learning-rate scale — Quick 32 chunks at 1.0, Standard 128 chunks at 0.5, Long 512 chunks
/// at 0.5.
pub const AUTO_BUDGETS: [(&str, i32, f64); 3] = [
    ("Quick", 32, 1.0),
    ("Standard", 128, 0.5),
    ("Long", 512, 0.5),
];
/// Stable settings keys of the budget spinner in [`AUTO_BUDGETS`] order, then Custom.
pub const BUDGET_PREF_KEYS: [&str; 4] = ["quick", "standard", "long", "custom"];

/// Java `String.format(Locale.US, "%,d", n)` for a 32-bit int: decimal digits grouped by three
/// with commas (`11262` → `"11,262"`, `-1234567` → `"-1,234,567"`, `i32::MIN` included).
/// Moved from `protoeval.rs` in v1.49.12 (one owner for the grouping).
pub(crate) fn group_int(n: i32) -> String {
    group_digits(n < 0, (n as i64).unsigned_abs())
}

/// Java `String.format(Locale.US, "%,d", n)` for a 64-bit long: the same grouping for a `Long`
/// (`1234567` → `"1,234,567"`, `i64::MIN` included). Used by the stream texts since v1.49.13.
pub(crate) fn group_long(n: i64) -> String {
    group_digits(n < 0, n.unsigned_abs())
}

fn group_digits(negative: bool, value: u64) -> String {
    let digits = value.to_string();
    let mut out = String::with_capacity(digits.len() + digits.len() / 3 + 1);
    if negative {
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

/// Engine learning-rate rule (`Model::setConfig`): a non-finite or non-positive value is 1.0
/// (the original bases), everything else is clamped to [`SCALE_MIN`]..[`SCALE_MAX`].
pub fn normalize_scale(scale: f64) -> f64 {
    if !scale.is_finite() || scale <= 0.0 {
        1.0
    } else if scale < SCALE_MIN {
        SCALE_MIN
    } else if scale > SCALE_MAX {
        SCALE_MAX
    } else {
        scale
    }
}

/// Rate text of a learning-rate multiplier after the engine rule: the shortest decimal text
/// without trailing zeros, like Kotlin `BigDecimal.valueOf(s).stripTrailingZeros().toPlainString()`
/// — 0.5 → `"0.5"`, 0.0625 → `"0.0625"`, 2 → `"2"`, 16 → `"16"`, 0 and NaN → `"1"`. In the
/// engine range 0.0625..16 the text is plain decimal (never an exponent), where Java
/// `Double.toString` and Rust `{}` give the same shortest digits; `CoreProtoTest` compares the
/// rule with `BigDecimal` over sample rates.
pub fn rate_label(scale: f64) -> String {
    format!("{}", normalize_scale(scale))
}

/// Learning-rate note after a result detail or a budget label: empty for a normalized scale of
/// 1.0 (also for 0 and NaN), else `" · learning rate ×<rateLabel>"`.
pub fn rate_note(scale: f64) -> String {
    let s = normalize_scale(scale);
    if s == 1.0 {
        String::new()
    } else {
        format!(" · learning rate ×{}", rate_label(s))
    }
}

/// Training-tab spinner label of one offered rate: `"1.0× (default)"` for exactly 1.0, else
/// `"<rateLabel>×"` (0.5 → `"0.5×"`, 0.125 → `"0.125×"`, 2 → `"2×"`).
pub fn rate_choice_label(scale: f64) -> String {
    if scale == 1.0 {
        "1.0× (default)".to_string()
    } else {
        format!("{}×", rate_label(scale))
    }
}

/// Experiment-arm label of one offered rate: `"×1.0 (default)"` for exactly 1.0, else
/// `"×<rateLabel>"` (0.5 → `"×0.5"`, 0.25 → `"×0.25"`).
pub fn rate_arm_label(scale: f64) -> String {
    if scale == 1.0 {
        "×1.0 (default)".to_string()
    } else {
        format!("×{}", rate_label(scale))
    }
}

/// Index in [`RATE_CHOICES`] of the offered rate closest to the normalized scale: a custom
/// rate maps to the nearest offer and a tie keeps the earlier offer (3.0 → 2×, not 4×;
/// 0.375 → 0.5×, not 0.25×).
pub fn rate_choice_index(scale: f64) -> i32 {
    let s = normalize_scale(scale);
    let mut best = 0usize;
    let mut best_d = (RATE_CHOICES[0] - s).abs();
    for (i, &c) in RATE_CHOICES.iter().enumerate().skip(1) {
        let d = (c - s).abs();
        if d < best_d {
            best = i;
            best_d = d;
        }
    }
    best as i32
}

/// Preset budget name of a run with `chunks` chunks (`"Quick"`, `"Standard"`, `"Long"`), or `""`
/// for another chunk count (older 16-chunk runs, Custom budgets).
pub fn budget_name(chunks: i32) -> String {
    AUTO_BUDGETS
        .iter()
        .find(|b| b.1 == chunks)
        .map(|b| b.0.to_string())
        .unwrap_or_default()
}

/// Learning-rate scale of the automatic prototype for a run of `budget_chunks` chunks: the
/// rate of the largest preset whose chunk count is at most `budget_chunks`, or the first
/// preset's rate below that (Quick 1.0 for fewer than 128 chunks, Standard/Long 0.5 from 128
/// chunks up).
pub fn budget_learn_scale(budget_chunks: i32) -> f64 {
    AUTO_BUDGETS
        .iter()
        .rev()
        .find(|b| b.1 <= budget_chunks)
        .map(|b| b.2)
        .unwrap_or(AUTO_BUDGETS[0].2)
}

/// Spinner label of one budget: `"<name>: <chunks> chunks × <chunkTokens> tokens (<total> tokens)"`
/// with the product grouped like `%,d` and computed in 32 bits (`Int` multiplication, as the
/// replaced Kotlin `b.chunks * chunkTokens`).
pub fn budget_label(name: &str, chunks: i32, chunk_tokens: i32) -> String {
    format!(
        "{}: {} chunks × {} tokens ({} tokens)",
        name,
        chunks,
        chunk_tokens,
        group_int(chunks.wrapping_mul(chunk_tokens))
    )
}

/// Clamps a Custom budget chunk count to [`CUSTOM_CHUNKS_MIN`]..[`CUSTOM_CHUNKS_MAX`].
pub fn clamp_custom_chunks(chunks: i32) -> i32 {
    chunks.clamp(CUSTOM_CHUNKS_MIN, CUSTOM_CHUNKS_MAX)
}

/// Label of the Custom budget for `chunks` chunks (clamped) with `chunk_tokens` tokens per
/// chunk: the budget label shape with the name `"Custom"` plus the rate note of the preset
/// rule (`" · learning rate ×0.5"` from 128 chunks up, no note at 1.0).
pub fn custom_label(chunks: i32, chunk_tokens: i32) -> String {
    let c = clamp_custom_chunks(chunks);
    let rate = budget_learn_scale(c);
    format!("{}{}", budget_label("Custom", c, chunk_tokens), rate_note(rate))
}

/// Label of the Dashboard "Train more" button: `"Train more (continue, 16 chunks)"` or
/// `"Train more (continue, 1 chunk)"`; the chunk count is clamped and grouped.
pub fn train_more_label(chunks: i32) -> String {
    let c = clamp_custom_chunks(chunks);
    let tail = if c == 1 { " chunk)" } else { " chunks)" };
    format!("Train more (continue, {}{}", group_int(c), tail)
}

/// Settings key of budget spinner `index`, clamped to the [`BUDGET_PREF_KEYS`] range: an
/// out-of-range index gives the last key (Custom), a negative one the first (Quick).
pub fn budget_pref_key(index: i32) -> String {
    let i = index.clamp(0, BUDGET_PREF_KEYS.len() as i32 - 1) as usize;
    BUDGET_PREF_KEYS[i].to_string()
}

/// Budget spinner index of a saved settings key: -1 when the key is unknown (the caller then
/// falls back to the old index key).
pub fn budget_pref_index(key: &str) -> i32 {
    BUDGET_PREF_KEYS
        .iter()
        .position(|&k| k == key)
        .map(|i| i as i32)
        .unwrap_or(-1)
}

/// Decimal digit value of a Kotlin `Char.isDigit()` character: ASCII digits and the BMP
/// Unicode `Nd` blocks (`netupdate::nd_digit`); a supplementary-plane digit is not a digit
/// here, as in Kotlin's UTF-16 chars.
fn digit_value(c: char) -> Option<u32> {
    if c.is_ascii_digit() {
        Some((c as u32) - ('0' as u32))
    } else {
        nd_digit(c)
    }
}

/// Kotlin `String.toLongOrNull()`: an optional single leading `+` or `-`, then one or more
/// decimal digits (any Unicode `Nd` digit of [`digit_value`]), within the 64-bit `Long` range;
/// `None` for anything else (no trimming here).
fn parse_long_kotlin(t: &str) -> Option<i64> {
    let mut chars = t.chars();
    let mut c = chars.next()?;
    let mut negative = false;
    if c == '-' || c == '+' {
        negative = c == '-';
        c = chars.next()?;
    }
    let limit: u64 = if negative { 1u64 << 63 } else { (1u64 << 63) - 1 };
    let mut value: u64 = 0;
    loop {
        let d = digit_value(c)? as u64;
        value = value.checked_mul(10)?.checked_add(d)?;
        if value > limit {
            return None;
        }
        match chars.next() {
            Some(n) => c = n,
            None => break,
        }
    }
    Some(if negative { (value as i64).wrapping_neg() } else { value as i64 })
}

/// Custom budget chunk count after editing ends: the typed number clamped to
/// [`CUSTOM_CHUNKS_MIN`]..[`CUSTOM_CHUNKS_MAX`]. The text is trimmed with Kotlin
/// `String.trim()`; empty text (or `null`) and text that is not a number give `last_valid`
/// (clamped). A number is read like Kotlin `toLongOrNull()` (sign, Unicode digits, `Long`
/// range); a digit string that overflows `Long` gives the limit on its side of the range
/// (`1` for a negative sign, 4,096 otherwise), a sign with any other tail keeps `last_valid`.
pub fn custom_chunks_from_typed(typed: &str, last_valid: i32) -> i32 {
    let t = trim_kotlin(typed);
    if t.is_empty() {
        return clamp_custom_chunks(last_valid);
    }
    if let Some(n) = parse_long_kotlin(t) {
        return if n < CUSTOM_CHUNKS_MIN as i64 {
            CUSTOM_CHUNKS_MIN
        } else if n > CUSTOM_CHUNKS_MAX as i64 {
            CUSTOM_CHUNKS_MAX
        } else {
            n as i32
        };
    }
    // Not a Long: a digit string that overflows gives the limit on its side of the range;
    // any other text (letters, punctuation) keeps the last valid count. A leading sign is
    // accepted as by toLongOrNull; Unicode digits count.
    let negative = t.starts_with('-');
    let digits = if negative || t.starts_with('+') { &t[1..] } else { t };
    if digits.is_empty() || !digits.chars().all(|c| digit_value(c).is_some()) {
        return clamp_custom_chunks(last_valid);
    }
    if negative {
        CUSTOM_CHUNKS_MIN
    } else {
        CUSTOM_CHUNKS_MAX
    }
}

/// Time left as `m:ss` below one hour or `h:mm:ss` from 3,600 seconds (Java
/// `String.format(Locale.US, "%d:%02d" / "%d:%02d:%02d", ...)` on non-negative seconds): 75 →
/// `"1:15"`, 3599 → `"59:59"`, 3600 → `"1:00:00"`, 3661 → `"1:01:01"`.
pub fn fmt_eta(sec: i64) -> String {
    if sec >= 3600 {
        format!("{}:{:02}:{:02}", sec / 3600, (sec % 3600) / 60, sec % 60)
    } else {
        format!("{}:{:02}", sec / 60, sec % 60)
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn rate_rules_follow_the_engine_range() {
        assert_eq!(normalize_scale(0.0), 1.0);
        assert_eq!(normalize_scale(-2.0), 1.0);
        assert_eq!(normalize_scale(f64::NAN), 1.0);
        assert_eq!(normalize_scale(f64::INFINITY), 1.0);
        assert_eq!(normalize_scale(f64::NEG_INFINITY), 1.0);
        assert_eq!(normalize_scale(0.5), 0.5);
        assert_eq!(normalize_scale(0.01), 0.0625);
        assert_eq!(normalize_scale(100.0), 16.0);
        assert_eq!(normalize_scale(SCALE_MIN), SCALE_MIN);
        assert_eq!(normalize_scale(SCALE_MAX), SCALE_MAX);
        assert_eq!(rate_label(0.5), "0.5");
        assert_eq!(rate_label(0.25), "0.25");
        assert_eq!(rate_label(0.125), "0.125");
        assert_eq!(rate_label(2.0), "2");
        assert_eq!(rate_label(4.0), "4");
        assert_eq!(rate_label(0.01), "0.0625");
        assert_eq!(rate_label(100.0), "16");
        assert_eq!(rate_label(0.0), "1");
        assert_eq!(rate_label(f64::NAN), "1");
        assert_eq!(rate_label(0.3), "0.3");
        assert_eq!(rate_note(1.0), "");
        assert_eq!(rate_note(0.0), "");
        assert_eq!(rate_note(f64::NAN), "");
        assert_eq!(rate_note(0.5), " · learning rate ×0.5");
        assert_eq!(rate_note(0.25), " · learning rate ×0.25");
        assert_eq!(rate_note(2.0), " · learning rate ×2");
        assert_eq!(rate_note(0.01), " · learning rate ×0.0625");
        assert_eq!(rate_note(100.0), " · learning rate ×16");
        assert_eq!(rate_choice_label(1.0), "1.0× (default)");
        assert_eq!(rate_choice_label(0.5), "0.5×");
        assert_eq!(rate_choice_label(2.0), "2×");
        assert_eq!(rate_arm_label(1.0), "×1.0 (default)");
        assert_eq!(rate_arm_label(0.5), "×0.5");
        assert_eq!(rate_arm_label(0.25), "×0.25");
        let labels: Vec<String> = RATE_CHOICES.iter().map(|&v| rate_choice_label(v)).collect();
        assert_eq!(labels, ["1.0× (default)", "0.5×", "0.25×", "0.125×", "2×", "4×"]);
        let arms: Vec<String> = RATE_CHOICES.iter().take(3).map(|&v| rate_arm_label(v)).collect();
        assert_eq!(arms, ["×1.0 (default)", "×0.5", "×0.25"]);
        // Each offered rate maps back to its own index; edge values follow the normalized rule.
        for (i, &v) in RATE_CHOICES.iter().enumerate() {
            assert_eq!(rate_choice_index(v), i as i32);
        }
        assert_eq!(rate_choice_index(0.0), 0);
        assert_eq!(rate_choice_index(f64::NAN), 0);
        assert_eq!(rate_choice_index(0.0625), 3);
        assert_eq!(rate_choice_index(16.0), 5);
        // A tie keeps the earlier offer in RATE_CHOICES order.
        assert_eq!(rate_choice_index(3.0), 4);
        assert_eq!(rate_choice_index(0.375), 1);
        assert_eq!(rate_choice_index(0.3), 2);
    }

    #[test]
    fn budget_table_labels_and_rates() {
        assert_eq!(budget_name(32), "Quick");
        assert_eq!(budget_name(128), "Standard");
        assert_eq!(budget_name(512), "Long");
        assert_eq!(budget_name(16), "");
        assert_eq!(budget_name(0), "");
        assert_eq!(budget_name(64), "");
        assert_eq!(budget_name(1024), "");
        for (name, chunks, rate) in AUTO_BUDGETS {
            assert_eq!(budget_learn_scale(chunks), rate);
            assert_eq!(budget_name(chunks), name);
        }
        assert_eq!(budget_learn_scale(0), 1.0);
        assert_eq!(budget_learn_scale(1), 1.0);
        assert_eq!(budget_learn_scale(64), 1.0);
        assert_eq!(budget_learn_scale(127), 1.0);
        assert_eq!(budget_learn_scale(128), 0.5);
        assert_eq!(budget_learn_scale(256), 0.5);
        assert_eq!(budget_learn_scale(4096), 0.5);
        assert_eq!(budget_learn_scale(i32::MAX), 0.5);
        assert_eq!(budget_label("Quick", 32, 16), "Quick: 32 chunks × 16 tokens (512 tokens)");
        assert_eq!(budget_label("Standard", 128, 16), "Standard: 128 chunks × 16 tokens (2,048 tokens)");
        assert_eq!(budget_label("Long", 512, 16), "Long: 512 chunks × 16 tokens (8,192 tokens)");
        assert_eq!(budget_label("Custom", 24, 16), "Custom: 24 chunks × 16 tokens (384 tokens)");
        // The token total is a 32-bit product with %,d grouping (wraps like Kotlin Int * Int).
        assert_eq!(budget_label("X", 100000, 100000), format!("X: 100000 chunks × 100000 tokens ({} tokens)", group_int(100000i32.wrapping_mul(100000))));
    }

    #[test]
    fn custom_budget_rules_and_pref_keys() {
        assert_eq!(clamp_custom_chunks(0), 1);
        assert_eq!(clamp_custom_chunks(-500), 1);
        assert_eq!(clamp_custom_chunks(i32::MIN), 1);
        assert_eq!(clamp_custom_chunks(24), 24);
        assert_eq!(clamp_custom_chunks(4097), 4096);
        assert_eq!(clamp_custom_chunks(i32::MAX), 4096);
        assert_eq!(custom_label(24, 16), "Custom: 24 chunks × 16 tokens (384 tokens)");
        assert_eq!(custom_label(127, 16), "Custom: 127 chunks × 16 tokens (2,032 tokens)");
        assert_eq!(custom_label(128, 16), "Custom: 128 chunks × 16 tokens (2,048 tokens) · learning rate ×0.5");
        assert_eq!(custom_label(1024, 16), "Custom: 1024 chunks × 16 tokens (16,384 tokens) · learning rate ×0.5");
        assert_eq!(custom_label(99999, 16), "Custom: 4096 chunks × 16 tokens (65,536 tokens) · learning rate ×0.5");
        assert_eq!(custom_label(0, 16), "Custom: 1 chunks × 16 tokens (16 tokens)");
        assert_eq!(train_more_label(16), "Train more (continue, 16 chunks)");
        assert_eq!(train_more_label(32), "Train more (continue, 32 chunks)");
        assert_eq!(train_more_label(128), "Train more (continue, 128 chunks)");
        assert_eq!(train_more_label(1), "Train more (continue, 1 chunk)");
        assert_eq!(train_more_label(0), "Train more (continue, 1 chunk)");
        assert_eq!(train_more_label(4096), "Train more (continue, 4,096 chunks)");
        assert_eq!(train_more_label(99999), "Train more (continue, 4,096 chunks)");
        assert_eq!(BUDGET_PREF_KEYS, ["quick", "standard", "long", "custom"]);
        assert_eq!(budget_pref_key(0), "quick");
        assert_eq!(budget_pref_key(1), "standard");
        assert_eq!(budget_pref_key(2), "long");
        assert_eq!(budget_pref_key(3), "custom");
        assert_eq!(budget_pref_key(-1), "quick");
        assert_eq!(budget_pref_key(4), "custom");
        assert_eq!(budget_pref_key(i32::MAX), "custom");
        assert_eq!(budget_pref_index("quick"), 0);
        assert_eq!(budget_pref_index("standard"), 1);
        assert_eq!(budget_pref_index("long"), 2);
        assert_eq!(budget_pref_index("custom"), 3);
        assert_eq!(budget_pref_index(""), -1);
        assert_eq!(budget_pref_index("Standard"), -1);
        assert_eq!(budget_pref_index("custom "), -1);
    }

    #[test]
    fn custom_chunks_from_typed_follows_kotlin_parsing() {
        assert_eq!(custom_chunks_from_typed("16", 1024), 16);
        assert_eq!(custom_chunks_from_typed(" 24 ", 1024), 24);
        assert_eq!(custom_chunks_from_typed("0042", 1024), 42);
        assert_eq!(custom_chunks_from_typed("0", 1024), 1);
        assert_eq!(custom_chunks_from_typed("4097", 1024), 4096);
        assert_eq!(custom_chunks_from_typed("99999", 1024), 4096);
        assert_eq!(custom_chunks_from_typed("99999999999", 1024), 4096);
        assert_eq!(custom_chunks_from_typed("9223372036854775807", 1024), 4096); // Long.MAX_VALUE
        assert_eq!(custom_chunks_from_typed("9223372036854775808", 1024), 4096); // one above Long.MAX_VALUE
        assert_eq!(custom_chunks_from_typed("99999999999999999999999999", 1024), 4096);
        assert_eq!(custom_chunks_from_typed("+99999999999999999999", 1024), 4096);
        assert_eq!(custom_chunks_from_typed("+16", 1024), 16);
        assert_eq!(custom_chunks_from_typed("-9223372036854775808", 1024), 1); // Long.MIN_VALUE
        assert_eq!(custom_chunks_from_typed("-9223372036854775809", 1024), 1); // one below Long.MIN_VALUE
        assert_eq!(custom_chunks_from_typed("-99999999999999999999", 1024), 1);
        assert_eq!(custom_chunks_from_typed("-5", 1024), 1);
        assert_eq!(custom_chunks_from_typed("-0", 1024), 1);
        assert_eq!(custom_chunks_from_typed("-12a", 1024), 1024);
        assert_eq!(custom_chunks_from_typed("+", 1024), 1024);
        assert_eq!(custom_chunks_from_typed("-", 1024), 1024);
        assert_eq!(custom_chunks_from_typed("++5", 1024), 1024);
        assert_eq!(custom_chunks_from_typed("0x10", 1024), 1024);
        assert_eq!(custom_chunks_from_typed("", 24), 24);
        assert_eq!(custom_chunks_from_typed("   ", 24), 24);
        assert_eq!(custom_chunks_from_typed("abc", 24), 24);
        assert_eq!(custom_chunks_from_typed("12.5", 24), 24);
        assert_eq!(custom_chunks_from_typed("", 0), 1);
        assert_eq!(custom_chunks_from_typed("", 99999), 4096);
        // Kotlin String.trim() set: NBSP and tab are trimmed, NEL is kept.
        assert_eq!(custom_chunks_from_typed("\u{00A0}16\t", 1024), 16);
        assert_eq!(custom_chunks_from_typed("\u{0085}16", 1024), 1024);
        // Unicode decimal digits parse like Kotlin toLongOrNull(); astral digits and other
        // numeric-looking characters do not.
        assert_eq!(custom_chunks_from_typed("\u{0661}\u{0662}\u{0663}", 1024), 123); // Arabic-Indic
        assert_eq!(custom_chunks_from_typed("\u{FF11}\u{FF16}", 1024), 16); // fullwidth
        assert_eq!(custom_chunks_from_typed("-\u{0661}\u{0662}", 1024), 1); // -12
        assert_eq!(custom_chunks_from_typed("\u{1D7CF}", 1024), 1024); // astral digit: not a digit
        assert_eq!(custom_chunks_from_typed("\u{00B2}", 1024), 1024); // superscript two
    }

    #[test]
    fn group_texts_and_eta() {
        assert_eq!(group_int(0), "0");
        assert_eq!(group_int(123), "123");
        assert_eq!(group_int(1234), "1,234");
        assert_eq!(group_int(11262), "11,262");
        assert_eq!(group_int(-1234567), "-1,234,567");
        assert_eq!(group_int(i32::MIN), "-2,147,483,648");
        assert_eq!(group_int(i32::MAX), "2,147,483,647");
        assert_eq!(group_long(0), "0");
        assert_eq!(group_long(1234567), "1,234,567");
        assert_eq!(group_long(-1234), "-1,234");
        assert_eq!(group_long(9223372036854775807), "9,223,372,036,854,775,807");
        assert_eq!(group_long(-9223372036854775808), "-9,223,372,036,854,775,808");
        assert_eq!(fmt_eta(0), "0:00");
        assert_eq!(fmt_eta(9), "0:09");
        assert_eq!(fmt_eta(59), "0:59");
        assert_eq!(fmt_eta(60), "1:00");
        assert_eq!(fmt_eta(75), "1:15");
        assert_eq!(fmt_eta(3599), "59:59");
        assert_eq!(fmt_eta(3600), "1:00:00");
        assert_eq!(fmt_eta(3661), "1:01:01");
        assert_eq!(fmt_eta(86399), "23:59:59");
        assert_eq!(fmt_eta(360000), "100:00:00");
    }
}
