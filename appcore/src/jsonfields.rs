//! org.json 20240303-compatible JSON field readers shared by the core modules (v1.45.1).
//!
//! `forms.rs`, `hf.rs`, `hfmeta.rs` and `streamidentity.rs` replaced `org.json` code that read
//! fields from a `JSONObject`. Their generic field readers lived in feature modules
//! (`opt_int`, `opt_long` and `opt_bool` in `forms.rs`, `opt_string` in `hf.rs`); since v1.45.1
//! they live here with no behavior change, so one module owns the org.json 20240303 rules:
//!
//! - `opt_int` (`optInt`): the number as org.json 20240303 reads it through `BigDecimal`: the
//!   integer part truncated toward zero, wrapped to its low 32 bits (`16.9` → 16, `1e10` →
//!   1410065408, `1e30` → 1073741824, `1e32` and larger → 0). A string value follows
//!   org.json's own string-to-number rule (`JSONObject.stringToValue`): a plain integer string
//!   must be `-?(0|[1-9][0-9]*)` (so `"04"`, `"00"` and `"-04"` are not numbers), while a
//!   string with `.` or `e`/`E` (or `"-0"`) is read as a decimal, including `"5."`, `"4.e1"`,
//!   `"04.5"`, `"01e1"`; no spaces, no sign `+`, no hex. When the decimal scale does not fit
//!   an `i32` (exponent beyond about 2.1 billion) org.json retries `Double`: a non-zero value
//!   with a huge positive exponent overflows to Infinity and gives the fallback, a huge
//!   negative exponent underflows to 0 (`"1e-3000000000"` → 0). Booleans, null, arrays,
//!   objects and other strings give the fallback. JSON numbers keep their text (`serde_json`
//!   `arbitrary_precision`), so decimals are exact, not `f64` approximations.
//! - `opt_long` (`optLong`): the same rules in 64 bits (`5000000000` → 5000000000,
//!   `9223372036854775808` → `i64::MIN`, `1e30` → 5076944270305263616, `1e64` → 0).
//! - `opt_bool` (`optBoolean`): a JSON boolean, or the strings `"true"` / `"false"` ignoring
//!   case (other strings, numbers, null give the fallback).
//! - `opt_string` (`optString`): a JSON string as is, `null`/missing → fallback, other JSON
//!   values as their text (a number `5` → `"5"`, an array → its compact JSON text, an object
//!   with sorted keys).
//!
//! There are no Android or JNI types here.

use serde_json::{Map, Value};

/// Decimal text to the low `BITS` bits (32 or 64) of its integer value, like org.json 20240303
/// `BigDecimal.intValue()` / `longValue()`: `"-3"` → -3, `"16.9"` → 16, `"5."` → 5,
/// `"4.e1"` → 40, `"1e2"` → 100, `"5000000000"` → 705032704 (32 bits),
/// `"1e30"` → 1073741824 (32 bits) / 5076944270305263616 (64 bits), `"1e32"` → 0 (32 bits),
/// `"1e64"` → 0 (64 bits); `"+5"`, `" 16"`, `"0x10"`, `"NaN"`, `".4"`, `"4.e"` and other
/// text → `None`. A positive exponent of `BITS` or more gives 0 low bits (10^BITS has 2^BITS as
/// a factor). `string_value` adds org.json's string-to-number gate: a plain integer string (no
/// `.`, `e`, `E`, not `"-0"`) must be `-?(0|[1-9][0-9]*)`, so `"04"`, `"00"` and `"-04"` give
/// `None`. When the decimal scale (`frac - exp`) does not fit an `i32`, org.json's `BigDecimal`
/// constructor fails and it retries `Double.valueOf`: a non-zero value with a huge positive
/// exponent becomes Infinity and gives `None` (`"1e3000000000"`), a huge negative exponent
/// underflows to 0 (`"1e-3000000000"`, `"1e-99999999999999999999"`), and a zero mantissa stays
/// 0. The result is signed in 64 bits; `opt_int` keeps its low 32 bits.
fn decimal_low<const BITS: u32>(text: &str, string_value: bool) -> Option<i64> {
    let mask: u64 = if BITS >= 64 { u64::MAX } else { (1u64 << BITS) - 1 };
    let b = text.as_bytes();
    let mut i = 0;
    let neg = b.first() == Some(&b'-');
    if neg {
        i = 1;
    }
    let start = i;
    while i < b.len() && b[i].is_ascii_digit() {
        i += 1;
    }
    if i == start {
        return None;
    }
    let int_part = &text[start..i];
    let mut digits = String::from(int_part);
    let mut frac = 0usize;
    let mut has_dot = false;
    if i < b.len() && b[i] == b'.' {
        has_dot = true;
        i += 1;
        let fs = i;
        while i < b.len() && b[i].is_ascii_digit() {
            i += 1;
        }
        frac = i - fs;
        digits.push_str(&text[fs..i]);
    }
    let mut exp: i64 = 0;
    let mut has_exp = false;
    if i < b.len() && (b[i] == b'e' || b[i] == b'E') {
        has_exp = true;
        i += 1;
        let mut eneg = false;
        if i < b.len() && (b[i] == b'+' || b[i] == b'-') {
            eneg = b[i] == b'-';
            i += 1;
        }
        let es = i;
        while i < b.len() && b[i].is_ascii_digit() {
            i += 1;
        }
        if i == es {
            return None;
        }
        let mant = text[es..i].trim_start_matches('0');
        if !mant.is_empty() {
            match mant.parse::<i64>() {
                Ok(e) => exp = if eneg { -e } else { e },
                // Exponent too large for i64: clamp it so the scale check below sends it
                // to the Double path (positive → Infinity, negative → 0).
                Err(_) => exp = if eneg { -i64::MAX } else { i64::MAX },
            }
        }
    }
    if i != b.len() {
        return None;
    }
    if string_value && !has_dot && !has_exp && text != "-0" {
        // org.json: plain integer strings must be JSON integers; leading zeros stay strings.
        let d = int_part.as_bytes();
        if d.len() > 1 && d[0] == b'0' {
            return None;
        }
    }
    let trimmed = digits.trim_start_matches('0');
    // BigDecimal scale = frac - exp must fit an i32; otherwise org.json retries Double.
    if exp > frac as i64 + 2_147_483_648 || exp < frac as i64 - 2_147_483_647 {
        if trimmed.is_empty() {
            return Some(0);
        }
        return if exp > 0 { None } else { Some(0) };
    }
    let shift = exp - frac as i64;
    if trimmed.is_empty() {
        return Some(0);
    }
    // Low `BITS` bits of the digit sequence, wrapping like BigDecimal.intValue()/longValue().
    let low = |d: &[u8]| -> u64 {
        let mut v: u64 = 0;
        for b in d {
            v = v.wrapping_mul(10).wrapping_add((b - b'0') as u64) & mask;
        }
        v
    };
    let signed = |v: u64| -> i64 { if neg { (v as i64).wrapping_neg() } else { v as i64 } };
    if shift >= 0 {
        if shift >= BITS as i64 {
            return Some(0);
        }
        let mut v = low(trimmed.as_bytes());
        for _ in 0..shift {
            v = v.wrapping_mul(10) & mask;
        }
        Some(signed(v))
    } else {
        let cut_n = (-shift) as usize;
        if trimmed.len() <= cut_n {
            return Some(0);
        }
        let keep = trimmed.len() - cut_n;
        Some(signed(low(&trimmed.as_bytes()[..keep])))
    }
}

/// `JSONObject.optInt(key, fallback)` of org.json 20240303: see the module docs.
pub(crate) fn opt_int(o: &Map<String, Value>, key: &str, fallback: i32) -> i32 {
    match o.get(key) {
        // With `arbitrary_precision`, `as_str()` is the number text exactly as stored in the
        // JSON, so integers, decimals and exponents follow the same BigDecimal rule.
        Some(Value::Number(n)) => decimal_low::<32>(n.as_str(), false).map(|v| v as i32).unwrap_or(fallback),
        Some(Value::String(s)) => decimal_low::<32>(s, true).map(|v| v as i32).unwrap_or(fallback),
        _ => fallback,
    }
}

/// `JSONObject.optLong(key, fallback)` of org.json 20240303: the same rules as `opt_int` in 64
/// bits (`16.9` → 16, `"16"` → 16, `"04"` and `" 16 "` → fallback, `5000000000` → 5000000000,
/// `9223372036854775808` → -9223372036854775808, `1e30` → 5076944270305263616, `1e64` → 0,
/// `1e400` → 0).
pub(crate) fn opt_long(o: &Map<String, Value>, key: &str, fallback: i64) -> i64 {
    match o.get(key) {
        Some(Value::Number(n)) => decimal_low::<64>(n.as_str(), false).unwrap_or(fallback),
        Some(Value::String(s)) => decimal_low::<64>(s, true).unwrap_or(fallback),
        _ => fallback,
    }
}

/// `JSONObject.optBoolean(key, fallback)` of org.json 20240303: a boolean, or the strings
/// `"true"` / `"false"` ignoring case; everything else gives the fallback.
pub(crate) fn opt_bool(o: &Map<String, Value>, key: &str, fallback: bool) -> bool {
    match o.get(key) {
        Some(Value::Bool(b)) => *b,
        Some(Value::String(s)) if s.eq_ignore_ascii_case("true") => true,
        Some(Value::String(s)) if s.eq_ignore_ascii_case("false") => false,
        _ => fallback,
    }
}

/// org.json `optString(key, fallback)`: strings as is, `null`/missing → fallback, other JSON
/// values as their text (a number `5` → `"5"`, an array → its compact JSON text).
pub(crate) fn opt_string(v: Option<&Value>, fallback: &str) -> String {
    match v {
        None | Some(Value::Null) => fallback.to_string(),
        Some(Value::String(s)) => s.clone(),
        Some(other) => other.to_string(),
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    fn obj(text: &str) -> Map<String, Value> {
        match serde_json::from_str(text).unwrap() {
            Value::Object(m) => m,
            _ => unreachable!(),
        }
    }

    #[test]
    fn number_readers_follow_org_json() {
        let o = obj(r#"{"a":16.9,"b":"16","c":"04","d":5000000000,"e":1e30,"f":1e64,"g":9223372036854775808,"h":" 16 ","i":true,"j":"1e-3000000000"}"#);
        assert_eq!(opt_int(&o, "a", -1), 16);
        assert_eq!(opt_int(&o, "b", -1), 16);
        assert_eq!(opt_int(&o, "c", -1), -1);
        assert_eq!(opt_int(&o, "d", -1), 705032704);
        assert_eq!(opt_int(&o, "e", -1), 1073741824);
        assert_eq!(opt_int(&o, "i", -1), -1);
        assert_eq!(opt_long(&o, "a", -1), 16);
        assert_eq!(opt_long(&o, "b", -1), 16);
        assert_eq!(opt_long(&o, "c", -1), -1);
        assert_eq!(opt_long(&o, "d", -1), 5000000000);
        assert_eq!(opt_long(&o, "e", -1), 5_076_944_270_305_263_616);
        assert_eq!(opt_long(&o, "f", -1), 0);
        assert_eq!(opt_long(&o, "g", -1), i64::MIN);
        assert_eq!(opt_long(&o, "h", -1), -1);
        assert_eq!(opt_long(&o, "j", -1), 0);
        assert_eq!(opt_long(&o, "missing", 7), 7);
        assert_eq!(opt_long(&o, "i", 7), 7);
    }

    #[test]
    fn bool_and_string_readers_follow_org_json() {
        let o = obj(r#"{"t":true,"f":false,"ts":"TRUE","fs":"False","n":5,"z":null,"a":[1,2],"o":{"b":1,"a":2},"bad":"yes"}"#);
        assert!(opt_bool(&o, "t", false));
        assert!(!opt_bool(&o, "f", true));
        assert!(opt_bool(&o, "ts", false));
        assert!(!opt_bool(&o, "fs", true));
        assert!(opt_bool(&o, "bad", true));
        assert!(!opt_bool(&o, "n", false));
        assert!(opt_bool(&o, "missing", true));
        assert_eq!(opt_string(o.get("n"), ""), "5");
        assert_eq!(opt_string(o.get("a"), ""), "[1,2]");
        assert_eq!(opt_string(o.get("o"), ""), r#"{"a":2,"b":1}"#);
        assert_eq!(opt_string(o.get("z"), "fb"), "fb");
        assert_eq!(opt_string(None, "fb"), "fb");
        assert_eq!(opt_string(o.get("bad"), "fb"), "yes");
    }
}
