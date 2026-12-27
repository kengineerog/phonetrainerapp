//! Token-stream sidecar `stream.json` (Rust migration step 4e, v1.45.0; cleanup v1.45.1).
//!
//! Replaces the `org.json` code of `StreamIdentity` (`parse` and `toJson`). A prototype
//! checkpoint stores the identity of the token stream it trained on (name, byte length, SHA-256
//! of the whole stream) in `stream.json` next to it; `parse` returns `None` for anything that is
//! not a valid version-1 identity, so a corrupt, too large or old sidecar means "unknown stream"
//! (the checkpoint is accepted for any stream, as before).
//!
//! Rules of the replaced Kotlin code: the text must be a JSON object with `version` = 1
//! (`optInt`, default 0); `name` = `optString("name", "")`, non-empty and at most 200 UTF-16
//! units (Kotlin `String.length`); `bytes` = `optLong("bytes", -1)` at least 0; `tokens` =
//! `optLong("tokens", -1)` must equal `bytes / 4`; `sha256` = `optString("sha256", "")` must be
//! 64 lowercase hex digits. `to_json` writes version 1, name, bytes, tokens (`Identity::tokens`,
//! `bytes / 4`) and sha256 without clamping (the old `toJson` wrote the fields as given); keys
//! are written in alphabetical order by the serde map, readers use names.
//!
//! Field readers follow org.json 20240303 as the old Kotlin code used it: `opt_int` / `opt_long`
//! keep the BigDecimal rules (numbers and numeric strings: `16.9` → 16, `"16"` → 16, `"04"` /
//! `" 16 "` → fallback, wrapping low bits, `1e400` → 0); `optString` gives strings as is,
//! `null`/missing → fallback, and other JSON values as their text (a number `5` → `"5"`,
//! `true` → `"true"`, an array → its compact JSON text). Since v1.45.1 these shared readers
//! live in `jsonfields.rs`.
//!
//! Deliberate differences, like steps 3a-3d: serde_json is strict on malformed JSON (no single
//! quotes, unquoted keys, trailing commas or trailing text, which org.json 20240303 accepts); an
//! object with a duplicate key keeps the last value here while org.json throws; a JSON number
//! used as `name` takes the core's number text here (`1e2` is read as `1e+2`) where org.json
//! prints it through BigDecimal (`1E+2`); an object or array used as `name` takes its compact
//! JSON text with sorted keys here where org.json keeps insertion order. No sidecar written by
//! the app hits these cases (`to_json` writes strings).
//!
//! `*_fields` is the JNI form: [name, bytes decimal text, sha256]. There are no Android or JNI
//! types here.

use crate::jsonfields::{opt_int, opt_long, opt_string};
use serde_json::{Map, Value};

const VERSION: i32 = 1;
const NAME_MAX: usize = 200;
const SHA_LEN: usize = 64;

/// Identity of a token stream stored in `stream.json`.
#[derive(Clone, Debug, PartialEq, Eq)]
pub struct Identity {
    pub name: String,
    pub bytes: i64,
    pub sha256: String,
}

impl Identity {
    /// Token count of the stream: four bytes per token id.
    pub fn tokens(&self) -> i64 {
        self.bytes / 4
    }
}

fn is_sha256(s: &str) -> bool {
    s.len() == SHA_LEN && s.bytes().all(|b| b.is_ascii_digit() || (b'a'..=b'f').contains(&b))
}

/// Parses `stream.json` text; `None` when it is not a valid version-1 identity (unknown
/// stream).
pub fn parse(text: &str) -> Option<Identity> {
    let v: Value = serde_json::from_str(text).ok()?;
    let o: Map<String, Value> = match v {
        Value::Object(m) => m,
        _ => return None,
    };
    if opt_int(&o, "version", 0) != VERSION {
        return None;
    }
    let name = opt_string(o.get("name"), "");
    let bytes = opt_long(&o, "bytes", -1);
    let sha256 = opt_string(o.get("sha256"), "");
    if name.is_empty() || name.encode_utf16().count() > NAME_MAX {
        return None;
    }
    if bytes < 0 || opt_long(&o, "tokens", -1) != bytes / 4 {
        return None;
    }
    if !is_sha256(&sha256) {
        return None;
    }
    Some(Identity { name, bytes, sha256 })
}

/// Sidecar JSON text of an identity: version, name, bytes, tokens and sha256 (no clamping).
pub fn to_json(id: &Identity) -> String {
    let mut m = Map::new();
    m.insert("version".to_string(), Value::Number(VERSION.into()));
    m.insert("name".to_string(), Value::String(id.name.clone()));
    m.insert("bytes".to_string(), Value::Number(id.bytes.into()));
    m.insert("tokens".to_string(), Value::Number(id.tokens().into()));
    m.insert("sha256".to_string(), Value::String(id.sha256.clone()));
    Value::Object(m).to_string()
}

/// JNI form of an identity: name, bytes decimal text, sha256.
pub fn fields(id: &Identity) -> Vec<String> {
    vec![id.name.clone(), id.bytes.to_string(), id.sha256.clone()]
}

#[cfg(test)]
mod tests {
    use super::*;

    const SHA: &str = "9f9f5111f7b27a781f1f1ddde5ebc2dd2b796bfc7365c9c28b548e564176929f";

    fn id(name: &str, bytes: i64, sha256: &str) -> Identity {
        Identity { name: name.to_string(), bytes, sha256: sha256.to_string() }
    }

    /// Base sidecar with one more field (raw JSON text) appended.
    fn with(field: &str, value: &str) -> String {
        format!(r#"{{"version":1,"name":"s.tokens","bytes":16,"tokens":4,"sha256":"{}","{}":{}}}"#, SHA, field, value)
    }

    fn edited(field: &str, value: &str) -> Option<Identity> {
        // Field values are raw JSON text. Build a map without duplicate keys so the edit does
        // not depend on the duplicate-key rule; tests that pin that rule build the text directly.
        let mut m: Map<String, Value> = match serde_json::from_str(&with("x", "0")).ok()? {
            Value::Object(m) => m,
            _ => return None,
        };
        m.remove("x");
        m.insert(field.to_string(), serde_json::from_str(value).ok()?);
        parse(&Value::Object(m).to_string())
    }

    #[test]
    fn round_trip_and_json_shape() {
        let good = id("auto_1225_144823.tokens", 16, SHA);
        assert_eq!(good.tokens(), 4);
        let text = to_json(&good);
        assert_eq!(
            text,
            format!(r#"{{"bytes":16,"name":"auto_1225_144823.tokens","sha256":"{}","tokens":4,"version":1}}"#, SHA)
        );
        let back = parse(&text).unwrap();
        assert_eq!(back, good);
        assert_eq!(back.tokens(), 4);
        assert_eq!(fields(&back), vec!["auto_1225_144823.tokens".to_string(), "16".to_string(), SHA.to_string()]);
        // The old Kotlin toJson wrote the fields as given: no clamping, tokens = bytes / 4
        // (Kotlin and Rust both truncate toward zero).
        assert_eq!(
            to_json(&id(" a\"b\u{1}é😀 ", -3, "")),
            "{\"bytes\":-3,\"name\":\" a\\\"b\\u0001é😀 \",\"sha256\":\"\",\"tokens\":0,\"version\":1}"
        );
        assert_eq!(parse(&to_json(&id("n", -3, SHA))), None);
        // 17 bytes with 4 tokens is a valid identity (integer division), 20 is not.
        assert_eq!(parse(&to_json(&id("n", 17, SHA))).unwrap().bytes, 17);
    }

    #[test]
    fn parse_rejects_invalid_sidecars() {
        let good = id("s.tokens", 16, SHA);
        assert_eq!(parse(&to_json(&good)), Some(good.clone()));
        // Not JSON, or JSON that is not an object with version 1.
        for bad in ["", "not json", "[]", "null", "42", "{\"name\":\"s.tokens\"}"] {
            assert_eq!(parse(bad), None, "{}", bad);
        }
        assert_eq!(edited("version", "2"), None);
        assert_eq!(edited("version", "0"), None);
        assert_eq!(edited("version", "true"), None);
        // Name must be a non-empty string of at most 200 UTF-16 units.
        assert_eq!(edited("name", "\"\""), None);
        assert_eq!(edited("name", "null"), None);
        let n200 = format!("\"{}\"", "x".repeat(200));
        let n201 = format!("\"{}\"", "x".repeat(201));
        assert!(edited("name", &n200).is_some());
        assert_eq!(edited("name", &n201), None);
        // Emoji count as two UTF-16 units each (Kotlin String.length).
        let e100 = format!("\"{}\"", "😀".repeat(100));
        let e100x = format!("\"{}x\"", "😀".repeat(100));
        assert!(edited("name", &e100).is_some());
        assert_eq!(edited("name", &e100x), None);
        // Bytes must be non-negative and tokens must equal bytes / 4.
        assert_eq!(edited("bytes", "-4"), None);
        assert_eq!(edited("bytes", "-1"), None);
        assert_eq!(edited("tokens", "5"), None);
        assert_eq!(edited("tokens", "null"), None);
        assert_eq!(edited("bytes", "20"), None);
        assert!(edited("bytes", "17").is_some());
        assert!(edited("bytes", "4").is_none());
        // SHA-256 must be 64 lowercase hex digits, as a JSON string.
        assert_eq!(edited("sha256", &format!("\"{}\"", SHA.to_uppercase())), None);
        assert_eq!(edited("sha256", &format!("\"{}\"", &SHA[..63])), None);
        assert_eq!(edited("sha256", "\"\""), None);
        assert_eq!(edited("sha256", "null"), None);
        assert_eq!(edited("sha256", "64"), None);
    }

    #[test]
    fn duplicate_keys_keep_the_last_value() {
        // org.json 20240303 throws on a duplicate key; the core keeps the last one. No app
        // sidecar has duplicate keys.
        let twice = |a: &str, b: &str| {
            format!(
                r#"{{"version":{},"name":"s.tokens","bytes":16,"tokens":4,"sha256":"{}","version":{}}}"#,
                a, SHA, b
            )
        };
        assert_eq!(parse(&twice("2", "1")), Some(id("s.tokens", 16, SHA)));
        assert_eq!(parse(&twice("1", "2")), None);
    }

    #[test]
    fn field_rules_follow_org_json() {
        let name = |o: Option<Identity>| o.map(|i| i.name);
        // optInt / optLong: numbers and numeric strings through the BigDecimal rules.
        assert!(edited("version", "\"1\"").is_some());
        assert!(edited("version", "1.9").is_some());
        assert!(edited("version", "\"1.0\"").is_some());
        assert!(edited("version", "\"01\"").is_none());
        assert!(edited("version", "\" 1\"").is_none());
        assert_eq!(edited("bytes", "\"16\"").unwrap().bytes, 16);
        assert_eq!(edited("bytes", "16.9").unwrap().bytes, 16);
        assert_eq!(edited("bytes", "\"16.5\"").unwrap().bytes, 16);
        assert!(edited("bytes", "\"04\"").is_none());
        assert!(edited("bytes", "\" 16 \"").is_none());
        assert_eq!(edited("tokens", "\"4\"").unwrap().tokens(), 4);
        assert!(edited("tokens", "4.9").is_some());
        assert!(edited("tokens", "\"4.0\"").is_some());
        assert!(edited("tokens", "true").is_none());
        // Wrapping low 64 bits and huge exponents, like BigDecimal.longValue().
        let pair = |bytes: &str, tokens: &str| {
            parse(&with("x", "0").replace("\"bytes\":16,\"tokens\":4", &format!("\"bytes\":{},\"tokens\":{}", bytes, tokens)))
        };
        let big = pair("1e30", "1269236067576315904").unwrap();
        assert_eq!(big.bytes, 5_076_944_270_305_263_616);
        assert_eq!(big.tokens(), 1_269_236_067_576_315_904);
        assert_eq!(pair("1e30", "4"), None);
        // bytes 2^63 wraps to i64::MIN (negative) → rejected; 1e64 and 1e400 give 0.
        assert_eq!(pair("9223372036854775808", "0"), None);
        assert_eq!(pair("1e64", "0").unwrap().bytes, 0);
        assert_eq!(pair("1e400", "0").unwrap().bytes, 0);
        // optString: non-string values take their text (5 → "5", true → "true").
        assert_eq!(name(edited("name", "5")), Some("5".to_string()));
        assert_eq!(name(edited("name", "true")), Some("true".to_string()));
        assert_eq!(name(edited("name", "\"1e2\"")), Some("1e2".to_string()));
        // A JSON number as name: the core's number text here (org.json prints 1E+2).
        assert_eq!(name(edited("name", "1e2")), Some("1e+2".to_string()));
        // An object as name: compact JSON text with sorted keys (org.json keeps insertion order).
        assert_eq!(name(edited("name", r#"{"b":1,"a":2}"#)), Some(r#"{"a":2,"b":1}"#.to_string()));
        // A sha256 that is not a string cannot match the hex pattern.
        assert_eq!(edited("sha256", "true"), None);
    }
}
