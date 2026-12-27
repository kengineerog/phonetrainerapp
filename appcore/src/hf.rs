//! Hugging Face dataset JSON parsing (Rust migration step 3a, v1.37.0; audit fixes v1.37.1).
//!
//! Replaces the `org.json` loops of two functions:
//! - `parse_tree`: one page of the tree API (`/api/datasets/<id>/tree/<rev>?recursive=true`),
//!   the files that `Datasets.fetchTree` keeps: entries with `"type": "file"` only, in page
//!   order, with the size and `sha256` of the `lfs` object when one exists (the same rules as
//!   the replaced Kotlin loop: `lfs?.optLong("size", size) ?: size`, `lfs?.optString("oid", "")`,
//!   `lfs != null`). An element that is not an object stops the page and keeps the rows before
//!   it (Kotlin `getJSONObject(i)` throws inside `runCatching`); an invalid body or a body that
//!   is not an array gives no rows.
//! - `first_file`: the first file path of a tree page (`HfAuth.firstFile`): non-object
//!   elements are skipped, the path must be a JSON string, it is trimmed with the Kotlin
//!   `String.trim()` whitespace set and cut to 512 UTF-16 code units.
//!
//! `tree_row_fields` is the JNI form of one row: four strings (path, size decimal text, sha256,
//! `1`/`0`); the bridge returns them flat, four elements per row, so tabs, newlines and
//! backslashes need no escaping. `CoreNative.parseTree` reads them back.
//!
//! Two deliberate differences from the old Kotlin code, both for malformed input only:
//! serde_json is strict (no single quotes, no trailing commas; HF serves strict JSON), and a
//! path cut in the middle of a surrogate pair ends in U+FFFD instead of a lone high surrogate.
//! There are no Android or JNI types here.

use serde_json::Value;

/// One file row of a tree API page.
#[derive(Clone, Debug, PartialEq, Eq)]
pub struct TreeFile {
    pub path: String,
    pub size: i64,
    pub sha256: String,
    pub lfs: bool,
}

/// Parses a JSON document with the number rule serde_json had before v1.40.0 (no
/// `arbitrary_precision`): a number that is not a finite `f64` (`1e400`) makes the whole body
/// invalid. Since v1.40.0 the crate keeps the exact number text (`arbitrary_precision`, for the
/// saved forms in `forms.rs`); `hf.rs`, `hfmeta.rs` and `prefs.rs` call this to keep their
/// documented "invalid body" rule for such numbers.
pub(crate) fn parse_finite(body: &str) -> Option<Value> {
    fn finite(v: &Value) -> bool {
        match v {
            Value::Number(n) => n.as_f64().map(|f| f.is_finite()).unwrap_or(false),
            Value::Array(a) => a.iter().all(finite),
            Value::Object(m) => m.values().all(finite),
            _ => true,
        }
    }
    let v: Value = serde_json::from_str(body).ok()?;
    if finite(&v) { Some(v) } else { None }
}

/// Top-level JSON array of a tree page body; anything else gives `None`.
fn tree_array(body: &str) -> Option<Vec<Value>> {
    match parse_finite(body) {
        Some(Value::Array(a)) => Some(a),
        _ => None,
    }
}

/// JSON number or numeric string to a long (`i64`): a JSON integer as is (an unsigned value
/// above `i64::MAX` saturates), a decimal number truncated toward zero and saturated, a string
/// trimmed, parsed as `i64` (a leading `+` is accepted) or as a finite `f64` truncated and
/// saturated; `null`, missing, booleans, objects, arrays and malformed strings → `None`.
/// Known differences from org.json 20240303 (`optLong`): padded or signed strings (`" 12 "`,
/// `"+5"`) give 0 there, numeric strings beyond 64-bit range wrap to the low bits there, and a
/// number outside the finite `f64` range (`1e400`) is read as 0 there (an invalid body here,
/// see `parse_finite`).
/// Hugging Face sends plain integers.
pub(crate) fn json_long(v: Option<&Value>) -> Option<i64> {
    match v? {
        Value::Number(n) => {
            if let Some(i) = n.as_i64() {
                Some(i)
            } else if let Some(u) = n.as_u64() {
                Some(if u > i64::MAX as u64 { i64::MAX } else { u as i64 })
            } else {
                n.as_f64().map(|f| f.trunc() as i64)
            }
        }
        Value::String(s) => {
            let t = s.trim();
            if t.is_empty() {
                None
            } else if let Ok(i) = t.parse::<i64>() {
                Some(i)
            } else {
                t.parse::<f64>().ok().filter(|f| f.is_finite()).map(|f| f.trunc() as i64)
            }
        }
        _ => None,
    }
}

/// org.json `optString(key, "")` for a value: strings as is, `null`/missing → "", other JSON
/// values as their text (a number `5` → `"5"`, like `JSONObject.optString` on the JVM).
pub(crate) fn json_string(v: Option<&Value>) -> String {
    opt_string(v, "")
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

/// JSON number or numeric string to an int (`i32`): a JSON integer's low 32 bits (`as i32`,
/// like Java `longValue()` then `intValue()`), a decimal number truncated toward zero and
/// saturated, a string trimmed, parsed as a finite `f64`, truncated and saturated; everything
/// else → `None`. For strings the differences from org.json 20240303 are the same as listed
/// on `json_long`.
pub(crate) fn json_int(v: Option<&Value>) -> Option<i32> {
    match v? {
        Value::Number(n) => {
            if let Some(i) = n.as_i64() {
                Some(i as i32)
            } else if let Some(u) = n.as_u64() {
                Some(u as i32)
            } else {
                n.as_f64().map(|f| f.trunc() as i32)
            }
        }
        Value::String(s) => {
            let t = s.trim();
            if t.is_empty() {
                None
            } else {
                t.parse::<f64>().ok().filter(|f| f.is_finite()).map(|f| f.trunc() as i32)
            }
        }
        _ => None,
    }
}

/// File rows of one tree API page, in page order. See the module docs for the rules.
pub fn parse_tree(body: &str) -> Vec<TreeFile> {
    let arr = match tree_array(body) {
        Some(a) => a,
        None => return Vec::new(),
    };
    let mut out = Vec::new();
    for v in &arr {
        let o = match v.as_object() {
            Some(o) => o,
            None => break,
        };
        if o.get("type").and_then(|t| t.as_str()) != Some("file") {
            continue;
        }
        let lfs = o.get("lfs").and_then(|l| l.as_object());
        let outer = json_long(o.get("size"));
        let size = lfs.and_then(|l| json_long(l.get("size"))).or(outer).unwrap_or(0);
        let sha256 = lfs.map(|l| json_string(l.get("oid"))).unwrap_or_default();
        out.push(TreeFile {
            path: json_string(o.get("path")),
            size,
            sha256,
            lfs: lfs.is_some(),
        });
    }
    out
}

/// The set of characters that Kotlin `String.trim()` removes (Kotlin `Char.isWhitespace()`,
/// the same as `Character.isWhitespace` plus the three non-breaking spaces U+00A0, U+2007 and
/// U+202F; U+2007 lies inside the U+2000..U+200A range). `CoreHfTest` compares this with
/// Kotlin `trim()` through JNI.
fn kotlin_ws(c: char) -> bool {
    matches!(c,
        '\u{9}'..='\u{D}' | '\u{1C}'..='\u{1F}' | ' ' | '\u{A0}' | '\u{1680}'
        | '\u{2000}'..='\u{200A}' | '\u{2028}' | '\u{2029}' | '\u{202F}'
        | '\u{205F}' | '\u{3000}')
}

/// Trims the Kotlin `String.trim()` whitespace set (see `kotlin_ws`).
pub(crate) fn trim_kotlin(s: &str) -> &str {
    s.trim_matches(kotlin_ws)
}

/// First `max` UTF-16 code units of a string (Kotlin `String.take(max)`). A cut inside a
/// surrogate pair becomes U+FFFD in the lossy conversion (the old Kotlin code kept a lone high
/// surrogate; paths are ASCII in practice).
pub(crate) fn take_utf16(s: &str, max: usize) -> String {
    // UTF-16 code units never outnumber UTF-8 bytes, so short and ASCII paths take no copy.
    if s.len() <= max {
        return s.to_string();
    }
    let units: Vec<u16> = s.encode_utf16().collect();
    if units.len() <= max {
        s.to_string()
    } else {
        String::from_utf16_lossy(&units[..max])
    }
}

/// First file path of a tree API page (`HfAuth.firstFile`): entries with `"type": "file"`,
/// a string `path`, trimmed; empty paths are skipped; the answer is cut to 512 UTF-16 code
/// units. An invalid body or a body that is not an array gives "".
pub fn first_file(body: &str) -> String {
    let arr = match tree_array(body) {
        Some(a) => a,
        None => return String::new(),
    };
    for v in &arr {
        let o = match v.as_object() {
            Some(o) => o,
            None => continue,
        };
        if o.get("type").and_then(|t| t.as_str()) != Some("file") {
            continue;
        }
        let p = match o.get("path") {
            Some(Value::String(s)) => s.as_str(),
            _ => continue,
        };
        let p = trim_kotlin(p);
        if !p.is_empty() {
            return take_utf16(p, 512);
        }
    }
    String::new()
}

/// JNI form of one row: path, size decimal text, sha256, `1`/`0`. The bridge returns them
/// flat, four elements per row; `CoreNative.parseTree` is the matching reader.
pub fn tree_row_fields(f: &TreeFile) -> [String; 4] {
    [f.path.clone(), f.size.to_string(), f.sha256.clone(), if f.lfs { "1".to_string() } else { "0".to_string() }]
}

#[cfg(test)]
mod tests {
    use super::*;

    fn f(path: &str, size: i64, sha256: &str, lfs: bool) -> TreeFile {
        TreeFile { path: path.to_string(), size, sha256: sha256.to_string(), lfs }
    }

    #[test]
    fn tree_page_keeps_files_with_lfs_size_and_sha() {
        let body = r#"[
            {"type":"directory","oid":"aaa","size":0,"path":"data"},
            {"type":"file","oid":"b1","size":2146705281,"lfs":{"oid":"3a0807726a8795de006571be5543f9b4fb405aefb5b00c11a9067184444cf355","size":2146705281,"pointerSize":135},"path":"data/001_00004.parquet"},
            {"type":"file","oid":"b2","size":8,"path":".gitignore"},
            {"type":"file","oid":"b3","size":2307,"path":".gitattributes"},
            {"type":"file","oid":"b4","path":"no-size.txt"}
        ]"#;
        let rows = parse_tree(body);
        assert_eq!(rows, vec![
            f("data/001_00004.parquet", 2_146_705_281, "3a0807726a8795de006571be5543f9b4fb405aefb5b00c11a9067184444cf355", true),
            f(".gitignore", 8, "", false),
            f(".gitattributes", 2307, "", false),
            f("no-size.txt", 0, "", false),
        ]);
        assert_eq!(rows.iter().map(|r| r.size).sum::<i64>(), 2_146_707_596);
    }

    #[test]
    fn tree_page_size_and_lfs_fallbacks() {
        // lfs without size falls back to the outer size; a numeric string counts; doubles truncate.
        let body = r#"[
            {"type":"file","size":500,"lfs":{"oid":"ab"},"path":"a"},
            {"type":"file","size":"12","path":"b"},
            {"type":"file","size":1.9,"path":"c"},
            {"type":"file","size":-5,"path":"d"},
            {"type":"file","size":null,"path":"e"},
            {"type":"file","size":7,"lfs":{"oid":"cd","size":"9"},"path":"f"},
            {"type":"file","size":7,"lfs":null,"path":"g"}
        ]"#;
        assert_eq!(parse_tree(body), vec![
            f("a", 500, "ab", true),
            f("b", 12, "", false),
            f("c", 1, "", false),
            f("d", -5, "", false),
            f("e", 0, "", false),
            f("f", 9, "cd", true),
            f("g", 7, "", false),
        ]);
    }

    #[test]
    fn tree_page_bad_and_partial_bodies() {
        assert!(parse_tree("").is_empty());
        assert!(parse_tree("garbage").is_empty());
        assert!(parse_tree(r#"{"type":"file","path":"a"}"#).is_empty());
        assert!(parse_tree("[]").is_empty());
        // Other types are skipped; type missing, null and non-string too.
        let body = r#"[
            {"path":"dir-or-unknown"},
            {"type":null,"path":"x"},
            {"type":5,"path":"y"},
            {"type":"file","path":"ok"}
        ]"#;
        assert_eq!(parse_tree(body), vec![f("ok", 0, "", false)]);
        // A non-object element stops the page and keeps the rows before it (Kotlin getJSONObject throws).
        let body = r#"[{"type":"file","path":"one"},{"type":"file","path":"two"},"oops",{"type":"file","path":"three"}]"#;
        assert_eq!(parse_tree(body), vec![f("one", 0, "", false), f("two", 0, "", false)]);
        // Non-string path/oid take their JSON text, like org.json optString on the JVM.
        let body = r#"[{"type":"file","path":5,"size":3,"lfs":{"oid":7,"size":3}}]"#;
        assert_eq!(parse_tree(body), vec![f("5", 3, "7", true)]);
    }

    #[test]
    fn first_file_rules() {
        assert_eq!(first_file(r#"[{"type":"directory","path":"data"},{"type":"file","path":"data/train.parquet"},{"type":"file","path":"other"}]"#), "data/train.parquet");
        assert_eq!(first_file(r#"[{"type":"directory","path":"data"}]"#), "");
        assert_eq!(first_file("[]"), "");
        assert_eq!(first_file("garbage"), "");
        assert_eq!(first_file(r#"[{"type":"file","path":"   "},{"type":"file"}]"#), "");
        assert_eq!(first_file(r#"[{"type":"file","path":" a.txt "}]"#), "a.txt");
        // Non-object elements are skipped here (Kotlin optJSONObject(i) ?: continue).
        assert_eq!(first_file(r#"["x",{"type":"file","path":"\ta.txt\n"}]"#), "a.txt");
        // A non-string path is skipped.
        assert_eq!(first_file(r#"[{"type":"file","path":5},{"type":"file","path":"b.txt"}]"#), "b.txt");
        // Kotlin String.trim() also removes the non-breaking spaces U+00A0, U+2007 and U+202F.
        assert_eq!(first_file("[{\"type\":\"file\",\"path\":\"\u{A0}a.txt\u{202F}\"}]"), "a.txt");
        assert_eq!(first_file("[{\"type\":\"file\",\"path\":\"\u{2007}\u{3000}  \"}]"), "");
        // Cut to 512 UTF-16 code units.
        let long = "p".repeat(600);
        let body = format!(r#"[{{"type":"file","path":"{}"}}]"#, long);
        assert_eq!(first_file(&body), "p".repeat(512));
        // Emoji: 2 UTF-16 code units each; a cut inside a pair becomes U+FFFD (the old Kotlin
        // take(512) kept the lone high surrogate here).
        let emoji = format!("{}😀tail", "e".repeat(511));
        let body = format!(r#"[{{"type":"file","path":"{}"}}]"#, emoji);
        assert_eq!(first_file(&body), format!("{}e\u{FFFD}", "e".repeat(510)));
    }

    #[test]
    fn row_fields_are_flat_and_lossless() {
        assert_eq!(tree_row_fields(&f("a/b.parquet", 42, "deadbeef", true)), ["a/b.parquet", "42", "deadbeef", "1"]);
        assert_eq!(tree_row_fields(&f("plain.txt", 0, "", false)), ["plain.txt", "0", "", "0"]);
        // Tabs, newlines and backslashes pass through JNI strings unchanged: no escaping.
        let odd = f("tab\there\nnew\rline\\x", -3, "sha\t\\", false);
        assert_eq!(tree_row_fields(&odd), ["tab\there\nnew\rline\\x", "-3", "sha\t\\", "0"]);
    }
}
