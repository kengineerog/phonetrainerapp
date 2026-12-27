//! org.json 20240303-compatible JSON field readers shared by the core modules (v1.45.1).
//!
//! `forms.rs`, `hf.rs`, `hfmeta.rs`, `streamidentity.rs` and (since v1.49.8) `protohistory.rs`
//! replaced `org.json` code that read fields from a `JSONObject`. Their generic field readers lived in feature modules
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
//! - `opt_double` (`optDouble`, v1.49.8): a JSON number as `f64` (`BigDecimal.doubleValue()`:
//!   `1e400` → Infinity, `1e-400` → 0, a huge integer rounds to the nearest double); a JSON
//!   string through org.json 20240303 `stringToNumber` (first character an ASCII digit or `-`;
//!   decimal notation → Java `BigDecimal(String)` when its syntax and exponent fit, else Java
//!   `Double.valueOf` with a finite result: one trailing `d`/`f`/`D`/`F` suffix and trailing
//!   spaces up to U+0020 are accepted; integer notation → org.json's leading-zero rule then
//!   digits only, read as the nearest double); every other value gives the fallback. A
//!   hexadecimal float string such as `"0x1.8p1"` (which org.json reads through
//!   `Double.valueOf` only) gives the fallback here: deliberate difference.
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

/// Splits Java decimal syntax (`-? digits [. digits] [e|E [+-] digits]`, at least one digit
/// before or after the dot) into (negative, integer digits, fraction digits, exponent text after
/// the marker without a leading `+`). `None` when the text is not of that form.
fn decimal_parts(s: &str) -> Option<(bool, &str, &str, &str)> {
    let b = s.as_bytes();
    let mut i = 0;
    let neg = b.first() == Some(&b'-');
    if neg {
        i = 1;
    }
    let i0 = i;
    while i < b.len() && b[i].is_ascii_digit() {
        i += 1;
    }
    let int = &s[i0..i];
    let mut frac = "";
    if i < b.len() && b[i] == b'.' {
        i += 1;
        let f0 = i;
        while i < b.len() && b[i].is_ascii_digit() {
            i += 1;
        }
        frac = &s[f0..i];
    }
    if int.is_empty() && frac.is_empty() {
        return None;
    }
    let mut exp = "";
    if i < b.len() && (b[i] == b'e' || b[i] == b'E') {
        i += 1;
        let e0 = i;
        if i < b.len() && (b[i] == b'+' || b[i] == b'-') {
            i += 1;
        }
        let d0 = i;
        while i < b.len() && b[i].is_ascii_digit() {
            i += 1;
        }
        if i == d0 {
            return None;
        }
        exp = &s[e0..i];
    }
    if i != b.len() {
        return None;
    }
    Some((neg, int, frac, exp))
}

/// Value of validated decimal parts as the correctly rounded `f64` (Rust's float parser:
/// overflow → ±Infinity, underflow → ±0), `None` only when the parser rejects the text.
fn decimal_f64(neg: bool, int: &str, frac: &str, exp: &str) -> Option<f64> {
    let mut t = String::with_capacity(int.len() + frac.len() + exp.len() + 4);
    if neg {
        t.push('-');
    }
    t.push_str(if int.is_empty() { "0" } else { int });
    t.push('.');
    t.push_str(if frac.is_empty() { "0" } else { frac });
    if !exp.is_empty() {
        t.push('e');
        t.push_str(exp);
    }
    t.parse::<f64>().ok()
}

/// Java `new BigDecimal(s)` value as `f64` (`BigDecimal.doubleValue()`): `None` when Java
/// BigDecimal rejects the text (not decimal syntax, or an exponent whose scale does not fit an
/// `i32`: the exponent must be in -2,147,483,647..=2,147,483,648; `1e2147483649` and
/// `1e-2147483648` throw).
fn big_decimal_value(s: &str) -> Option<f64> {
    let (neg, int, frac, exp) = decimal_parts(s)?;
    if !exp.is_empty() {
        let (eneg, mag) = match exp.as_bytes()[0] {
            b'-' => (true, &exp[1..]),
            b'+' => (false, &exp[1..]),
            _ => (false, exp),
        };
        let m = mag.trim_start_matches('0');
        let limit: u64 = if eneg { 2_147_483_647 } else { 2_147_483_648 };
        if m.len() > 10 || (m.len() == 10 && m.parse::<u64>().map_or(true, |v| v > limit)) {
            return None;
        }
    }
    decimal_f64(neg, int, frac, exp)
}

/// org.json 20240303 `stringToNumber` as `f64` (the value `optDouble` returns through
/// `Number.doubleValue()`); `None` when org.json rejects the text.
fn string_to_number_f64(s: &str) -> Option<f64> {
    let b = s.as_bytes();
    let first = *b.first()?;
    if !(first.is_ascii_digit() || first == b'-') {
        return None; // org.json: a number starts with an ASCII digit or '-'
    }
    if s.contains('.') || s.contains('e') || s.contains('E') || s == "-0" {
        if let Some(v) = big_decimal_value(s) {
            return Some(v);
        }
        // Java Double.valueOf fallback (org.json retries it when BigDecimal throws): trailing
        // spaces up to U+0020 and one trailing d/D/f/F suffix are accepted, the value must be
        // finite. A hexadecimal float ("0x1.8p1") is a deliberate difference: not read here.
        let t = s.trim_end_matches(|c: char| c <= ' ');
        let t = match t.as_bytes().last() {
            Some(&b'd') | Some(&b'D') | Some(&b'f') | Some(&b'F') => &t[..t.len() - 1],
            _ => t,
        };
        let (neg, int, frac, exp) = decimal_parts(t)?;
        let v = decimal_f64(neg, int, frac, exp)?;
        if v.is_finite() { Some(v) } else { None }
    } else {
        // Integer notation: org.json's leading-zero rule, then BigInteger syntax (digits only),
        // read as the nearest double (a huge integer rounds or gives Infinity).
        let d = if first == b'-' { &b[1..] } else { b };
        if d.len() > 1 && d[0] == b'0' {
            return None; // "04", "-04", "00", "-00" are not numbers for org.json
        }
        if d.is_empty() || !d.iter().all(|c| c.is_ascii_digit()) {
            return None;
        }
        let mut t = String::with_capacity(d.len() + 1);
        if first == b'-' {
            t.push('-');
        }
        t.push_str(std::str::from_utf8(d).ok()?);
        t.parse::<f64>().ok()
    }
}

/// `JSONObject.optDouble(key, fallback)` of org.json 20240303: a JSON number as `f64`
/// (`BigDecimal.doubleValue()`: `1e400` → Infinity, `1e-400` → 0, `9223372036854775808` →
/// 9.223372036854776e18); a JSON string through `string_to_number_f64` (`"18.7"` → 18.7,
/// `"18.7 "` and `"18.7d"` → 18.7, `"1e2"` → 100, `"-0"` → -0.0, `"04"`, `" 18.7"`,
/// `"+5.5"`, `"NaN"`, `"Infinity"` → fallback); every other value (boolean, array, object,
/// null, missing) gives the fallback.
pub(crate) fn opt_double(o: &Map<String, Value>, key: &str, fallback: f64) -> f64 {
    match o.get(key) {
        Some(Value::Number(n)) => n.as_str().parse::<f64>().unwrap_or(fallback),
        Some(Value::String(s)) => string_to_number_f64(s).unwrap_or(fallback),
        _ => fallback,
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

    #[test]
    fn double_reader_follows_org_json() {
        let o = obj(r#"{"d":18.7,"i":512,"big":9223372036854775808,"inf":1e400,"tiny":1e-400,"ninf":-1e400,"s":"18.7","t":"18.7 ","u":"18.7\t","sd":"18.7d","se":"18.7e1d","dd":"18.7dd","e2":"1e2","p5":"5.","e2d":"1.e2","nd":"-.5","plus":"+5.5","dot":".5","z4":"04","z45":"04.5","hex":"0x1.8p1","nan":"NaN","sinf":"Infinity","sz":"0","nz":"-0","nzd":"-0.0","nzs":"-0 ","nz00":"-00","nz000":"-00.0","fs":" 18.7","b":true,"a":[1],"ob":{"a":1},"n":null}"#);
        assert_eq!(opt_double(&o, "d", -1.0), 18.7);
        assert_eq!(opt_double(&o, "i", -1.0), 512.0);
        assert_eq!(opt_double(&o, "big", -1.0), 9.223372036854776e18);
        assert!(opt_double(&o, "inf", -1.0).is_infinite() && opt_double(&o, "inf", -1.0) > 0.0);
        assert_eq!(opt_double(&o, "tiny", -1.0), 0.0);
        assert_eq!(opt_double(&o, "ninf", -1.0), f64::NEG_INFINITY);
        assert_eq!(opt_double(&o, "s", -1.0), 18.7);
        assert_eq!(opt_double(&o, "t", -1.0), 18.7); // Double.valueOf trims trailing spaces
        assert_eq!(opt_double(&o, "u", -1.0), 18.7);
        assert_eq!(opt_double(&o, "sd", -1.0), 18.7); // d/D/f/F suffix
        assert_eq!(opt_double(&o, "se", -1.0), 187.0);
        assert_eq!(opt_double(&o, "dd", -1.0), -1.0); // two suffixes: not a number
        assert_eq!(opt_double(&o, "e2", -1.0), 100.0);
        assert_eq!(opt_double(&o, "p5", -1.0), 5.0);
        assert_eq!(opt_double(&o, "e2d", -1.0), 100.0);
        assert_eq!(opt_double(&o, "nd", -1.0), -0.5);
        assert_eq!(opt_double(&o, "plus", -1.0), -1.0); // '+' does not start a number
        assert_eq!(opt_double(&o, "dot", -1.0), -1.0);
        assert_eq!(opt_double(&o, "z4", -1.0), -1.0); // leading zero
        assert_eq!(opt_double(&o, "z45", -1.0), 4.5); // decimal notation: leading zeros are fine
        assert_eq!(opt_double(&o, "hex", -1.0), -1.0); // deliberate difference (org.json: 3.0)
        assert_eq!(opt_double(&o, "nan", -1.0), -1.0);
        assert_eq!(opt_double(&o, "sinf", -1.0), -1.0);
        assert_eq!(opt_double(&o, "sz", -1.0), 0.0);
        assert_eq!(opt_double(&o, "nz", -1.0).to_bits(), (-0.0f64).to_bits());
        assert_eq!(opt_double(&o, "nzd", -1.0).to_bits(), (-0.0f64).to_bits());
        assert_eq!(opt_double(&o, "nzs", -1.0), -1.0); // integer notation, not "-0": trailing space fails
        assert_eq!(opt_double(&o, "nz00", -1.0), -1.0);
        assert_eq!(opt_double(&o, "nz000", -1.0).to_bits(), (-0.0f64).to_bits());
        assert_eq!(opt_double(&o, "fs", -1.0), -1.0); // leading space is not trimmed
        assert_eq!(opt_double(&o, "b", -1.0), -1.0);
        assert_eq!(opt_double(&o, "a", -1.0), -1.0);
        assert_eq!(opt_double(&o, "ob", -1.0), -1.0);
        assert_eq!(opt_double(&o, "n", -1.0), -1.0);
        assert_eq!(opt_double(&o, "missing", 7.5), 7.5);
    }

    #[test]
    fn double_string_exponents_follow_big_decimal_then_double() {
        let d = |s: &str| {
            let mut m = Map::new();
            m.insert("v".to_string(), Value::String(s.to_string()));
            opt_double(&m, "v", -1.0)
        };
        // Java BigDecimal keeps the exponent in an int scale: valid from -2,147,483,647 to
        // 2,147,483,648; the value overflows to Infinity or underflows to 0.
        assert_eq!(d("1e2147483647"), f64::INFINITY);
        assert_eq!(d("1e2147483648"), f64::INFINITY);
        assert_eq!(d("1e2147483649"), -1.0); // BigDecimal throws, Double.valueOf gives Infinity
        assert_eq!(d("1e-2147483647"), 0.0);
        assert_eq!(d("1e-2147483648"), 0.0); // BigDecimal throws, Double.valueOf gives 0.0
        assert_eq!(d("1e999999999999"), -1.0); // Double.valueOf gives Infinity: not a number
        assert_eq!(d("1e-999999999999"), 0.0);
        // BigInteger values round to the nearest double.
        assert_eq!(d("9223372036854775808"), 9.223372036854776e18);
        assert_eq!(d("-9223372036854775808"), -9.223372036854776e18);
        assert_eq!(d("123456789012345678901234567890123456789012345678901234567890"), 1.2345678901234567e59);
        assert_eq!(d("-00.0").to_bits(), (-0.0f64).to_bits());
        assert_eq!(d("-0e5").to_bits(), (-0.0f64).to_bits());
        assert_eq!(d("01e1"), 10.0);
        assert_eq!(d("1e+0002"), 100.0);
        assert_eq!(d("\u{0661}\u{0662}"), -1.0); // non-ASCII digits are not numbers
        assert_eq!(d(""), -1.0);
        assert_eq!(d("-"), -1.0);
        assert_eq!(d("1e"), -1.0);
        assert_eq!(d("1e+"), -1.0);
        assert_eq!(d("-0.0 ").to_bits(), (-0.0f64).to_bits());
    }
}
