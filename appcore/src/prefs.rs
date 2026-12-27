//! Saved Datasets-tab JSON (Rust migration step 3c, v1.39.0).
//!
//! Replaces the `org.json` logic of two Kotlin files:
//! - `DatasetsResults` (prefs key `datasets_results_json`): `results_clamped` (query trimmed and
//!   cut to 200 UTF-16 units, `saved_at` at least 0, row ids trimmed and cut to 200, empty ids
//!   dropped, duplicate ids keep their first place, counts clamped to `0..1_000_000_000`, at
//!   most 20 rows), `results_from_search` (rows of a raw search API body through the same
//!   parser as the display rows, `hfmeta::search_rows`: id as text when not a string, counts
//!   through the 64-bit reader with numeric strings, a non-object element stops the page; then
//!   counts are clamped through a double to `0..MAX_COUNT` like the old `intOf` on the `Long`
//!   value, and the result clamps apply; an invalid body gives no rows; composed path since
//!   v1.39.1), `results_from_json` and `results_to_json` (the
//!   stored object `query`, `savedAt`, `rows`). Keys are written in alphabetical order by the
//!   serde map (`query`, `rows`, `savedAt`); readers use names.
//! - `DatasetSummary` stored facts (prefs keys `datasets_summary_json` and
//!   `datasets_meta_json`): `Summary` (`id`, `files`, `bytes`, `gated`, `saved_at`) and `Meta`
//!   (`id`, `gated`, `sha`). `*_from_json` needs a JSON string `id` (else the default value),
//!   reads `gated`/`sha` only as JSON strings (else ""), clamps `files`, `bytes` and `savedAt`
//!   to at least 0 with the `json_int` / `json_long` readers, and trims and cuts the strings
//!   (id 200, gated 20, sha 64, UTF-16 units). `*_to_json` applies the same clamps (the old
//!   Kotlin writer stored the fields as given; `fromTree`, `metaOf` and `fromJson` already
//!   clamped them).
//!
//! `*_fields` are the JNI forms: flat string arrays (results: query, savedAt, row count, then
//! id, downloads, likes per row; summary: 5 strings; meta: 3 strings).
//!
//! Deliberate differences, like steps 3a and 3b: serde_json is strict on malformed JSON (no
//! single quotes, trailing commas or trailing text); a stored `savedAt` must be a JSON integer
//! in the `i64` range (a double or a bigger integer gives 0, as in the old Kotlin `when`);
//! numeric strings in `files`/`bytes` follow the `json_int` / `json_long` rules described in
//! `hf.rs` (org.json `optInt`/`optLong` differ for padded, signed or out-of-range strings).
//! There are no Android or JNI types here.

use crate::hf::{json_int, json_long, take_utf16, trim_kotlin};
use crate::hfmeta;
use serde_json::{Map, Value};

pub const MAX_QUERY_LEN: usize = 200;
pub const MAX_ID_LEN: usize = 200;
pub const MAX_ROWS: usize = 20;
pub const MAX_COUNT: i32 = 1_000_000_000;
pub const MAX_GATED_LEN: usize = 20;
pub const MAX_SHA_LEN: usize = 64;

/// One saved search result row.
#[derive(Clone, Debug, PartialEq, Eq)]
pub struct Row {
    pub id: String,
    pub downloads: i32,
    pub likes: i32,
}

/// Saved Datasets-tab search results.
#[derive(Clone, Debug, PartialEq, Eq)]
pub struct Results {
    pub query: String,
    pub saved_at: i64,
    pub rows: Vec<Row>,
}

/// Saved dataset facts for the Hardware-tab System checks card.
#[derive(Clone, Debug, PartialEq, Eq)]
pub struct Summary {
    pub id: String,
    pub files: i32,
    pub bytes: i64,
    pub gated: String,
    pub saved_at: i64,
}

/// Saved inspected-dataset metadata facts.
#[derive(Clone, Debug, PartialEq, Eq)]
pub struct Meta {
    pub id: String,
    pub gated: String,
    pub sha: String,
}

fn cut(s: &str, max: usize) -> String {
    take_utf16(trim_kotlin(s), max)
}

/// A count field of the replaced `DatasetsResults.intOf`: a JSON number only, through a
/// double, clamped to `0..MAX_COUNT` and truncated; everything else (string, boolean, null,
/// missing, non-finite) is 0.
fn count_of(v: Option<&Value>) -> i32 {
    if let Some(Value::Number(n)) = v {
        if let Some(d) = n.as_f64() {
            if d.is_finite() {
                return d.clamp(0.0, MAX_COUNT as f64) as i32;
            }
        }
    }
    0
}

/// A search count of the old composed path: `hfmeta::search_rows` gives an `i64`, and the old
/// `DatasetsResults.intOf` took that `Long` through a double, clamped to `0..MAX_COUNT` and
/// truncated. Negative values become 0, large values `MAX_COUNT`.
fn count_long(v: i64) -> i32 {
    (v as f64).clamp(0.0, MAX_COUNT as f64) as i32
}

/// Clamps a result set: trimmed and bounded query and ids, counts in range, empty and repeated
/// ids dropped, at most 20 rows.
pub fn results_clamped(query: &str, saved_at: i64, rows: &[Row]) -> Results {
    let mut out: Vec<Row> = Vec::new();
    for r in rows {
        let id = cut(&r.id, MAX_ID_LEN);
        if id.is_empty() || out.iter().any(|x| x.id == id) {
            continue;
        }
        out.push(Row { id, downloads: r.downloads.clamp(0, MAX_COUNT), likes: r.likes.clamp(0, MAX_COUNT) });
        if out.len() == MAX_ROWS {
            break;
        }
    }
    Results { query: cut(query, MAX_QUERY_LEN), saved_at: saved_at.max(0), rows: out }
}

/// Results of a search API body (`/api/datasets?search=...`): the rows of
/// `hfmeta::search_rows` (the same parser as the display rows, so shown and saved rows always
/// agree) with the old count clamp, then the result clamps. See the module docs.
pub fn results_from_search(query: &str, body: &str, saved_at: i64) -> Results {
    let rows: Vec<Row> = hfmeta::search_rows(body)
        .into_iter()
        .map(|r| Row { id: r.id, downloads: count_long(r.downloads), likes: count_long(r.likes) })
        .collect();
    results_clamped(query, saved_at, &rows)
}

fn rows_from_value(o: &Map<String, Value>) -> Vec<Row> {
    let mut rows: Vec<Row> = Vec::new();
    if let Some(Value::Array(arr)) = o.get("rows") {
        for v in arr {
            let ro = match v.as_object() {
                Some(x) => x,
                None => continue,
            };
            let id = match ro.get("id") {
                Some(Value::String(s)) => s.clone(),
                _ => continue,
            };
            rows.push(Row { id, downloads: count_of(ro.get("downloads")), likes: count_of(ro.get("likes")) });
        }
    }
    rows
}

/// Parses stored results JSON; missing or invalid fields keep their defaults.
pub fn results_from_json(json: &str) -> Results {
    let o = match serde_json::from_str::<Value>(json) {
        Ok(Value::Object(m)) => m,
        _ => return results_clamped("", 0, &[]),
    };
    let query = match o.get("query") {
        Some(Value::String(s)) => s.clone(),
        _ => String::new(),
    };
    // The old Kotlin `when` took a Long or an Int only; a double or a bigger integer gave 0.
    let saved_at = match o.get("savedAt") {
        Some(Value::Number(n)) => n.as_i64().unwrap_or(0),
        _ => 0,
    };
    results_clamped(&query, saved_at, &rows_from_value(&o))
}

fn row_json(r: &Row) -> Value {
    let mut m = Map::new();
    m.insert("id".to_string(), Value::String(r.id.clone()));
    m.insert("downloads".to_string(), Value::Number(r.downloads.into()));
    m.insert("likes".to_string(), Value::Number(r.likes.into()));
    Value::Object(m)
}

/// Stored JSON text of a clamped result set.
pub fn results_to_json(r: &Results) -> String {
    let c = results_clamped(&r.query, r.saved_at, &r.rows);
    let mut m = Map::new();
    m.insert("query".to_string(), Value::String(c.query));
    m.insert("savedAt".to_string(), Value::Number(c.saved_at.into()));
    m.insert("rows".to_string(), Value::Array(c.rows.iter().map(row_json).collect()));
    Value::Object(m).to_string()
}

/// JNI form of a result set: query, savedAt, row count, then id, downloads, likes per row.
pub fn results_fields(r: &Results) -> Vec<String> {
    let mut out = Vec::with_capacity(3 + 3 * r.rows.len());
    out.push(r.query.clone());
    out.push(r.saved_at.to_string());
    out.push(r.rows.len().to_string());
    for row in &r.rows {
        out.push(row.id.clone());
        out.push(row.downloads.to_string());
        out.push(row.likes.to_string());
    }
    out
}

/// A count from its decimal text (the JNI flat row array): an integer is clamped to
/// `0..MAX_COUNT`, a finite decimal is truncated and clamped, anything else is 0.
fn count_text(s: &str) -> i32 {
    let t = s.trim();
    if let Ok(i) = t.parse::<i64>() {
        return i.clamp(0, MAX_COUNT as i64) as i32;
    }
    match t.parse::<f64>() {
        Ok(d) if d.is_finite() => d.clamp(0.0, MAX_COUNT as f64) as i32,
        _ => 0,
    }
}

/// Stored JSON text built from a JNI flat row array (id, downloads text, likes text per row);
/// malformed count text counts as 0. The result is clamped like every other result set.
pub fn results_json(query: &str, saved_at: i64, rows_flat: &[String]) -> String {
    let mut rows: Vec<Row> = Vec::new();
    let mut i = 0;
    while i + 2 < rows_flat.len() {
        rows.push(Row { id: rows_flat[i].clone(), downloads: count_text(&rows_flat[i + 1]), likes: count_text(&rows_flat[i + 2]) });
        i += 3;
    }
    results_to_json(&results_clamped(query, saved_at, &rows))
}

/// Clamps the saved dataset facts.
pub fn summary_clamped(id: &str, files: i32, bytes: i64, gated: &str, saved_at: i64) -> Summary {
    Summary {
        id: cut(id, MAX_ID_LEN),
        files: files.max(0),
        bytes: bytes.max(0),
        gated: cut(gated, MAX_GATED_LEN),
        saved_at: saved_at.max(0),
    }
}

fn empty_summary() -> Summary {
    summary_clamped("", 0, 0, "", 0)
}

/// Parses stored summary JSON; a missing or non-string `id` (or an invalid body) gives the
/// empty summary.
pub fn summary_from_json(text: &str) -> Summary {
    let o = match serde_json::from_str::<Value>(text) {
        Ok(Value::Object(m)) => m,
        _ => return empty_summary(),
    };
    let id = match o.get("id") {
        Some(Value::String(s)) => s.clone(),
        _ => return empty_summary(),
    };
    let gated = match o.get("gated") {
        Some(Value::String(s)) => s.clone(),
        _ => String::new(),
    };
    summary_clamped(
        &id,
        json_int(o.get("files")).unwrap_or(0),
        json_long(o.get("bytes")).unwrap_or(0),
        &gated,
        json_long(o.get("savedAt")).unwrap_or(0),
    )
}

/// Stored JSON text of clamped dataset facts.
pub fn summary_to_json(s: &Summary) -> String {
    let c = summary_clamped(&s.id, s.files, s.bytes, &s.gated, s.saved_at);
    let mut m = Map::new();
    m.insert("id".to_string(), Value::String(c.id));
    m.insert("files".to_string(), Value::Number(c.files.into()));
    m.insert("bytes".to_string(), Value::Number(c.bytes.into()));
    m.insert("gated".to_string(), Value::String(c.gated));
    m.insert("savedAt".to_string(), Value::Number(c.saved_at.into()));
    Value::Object(m).to_string()
}

/// JNI form of the dataset facts: id, files, bytes, gated, savedAt.
pub fn summary_fields(s: &Summary) -> Vec<String> {
    vec![s.id.clone(), s.files.to_string(), s.bytes.to_string(), s.gated.clone(), s.saved_at.to_string()]
}

/// Stored JSON text built from the JNI fields (clamped).
pub fn summary_json(id: &str, files: i32, bytes: i64, gated: &str, saved_at: i64) -> String {
    summary_to_json(&summary_clamped(id, files, bytes, gated, saved_at))
}

/// Clamps the inspected-dataset metadata facts.
pub fn meta_clamped(id: &str, gated: &str, sha: &str) -> Meta {
    Meta { id: cut(id, MAX_ID_LEN), gated: cut(gated, MAX_GATED_LEN), sha: cut(sha, MAX_SHA_LEN) }
}

fn empty_meta() -> Meta {
    meta_clamped("", "", "")
}

/// Parses stored metadata JSON; a missing or non-string `id` (or an invalid body) gives the
/// empty value; `gated` and `sha` count only as JSON strings.
pub fn meta_from_json(text: &str) -> Meta {
    let o = match serde_json::from_str::<Value>(text) {
        Ok(Value::Object(m)) => m,
        _ => return empty_meta(),
    };
    let id = match o.get("id") {
        Some(Value::String(s)) => s.clone(),
        _ => return empty_meta(),
    };
    let gated = match o.get("gated") {
        Some(Value::String(s)) => s.clone(),
        _ => String::new(),
    };
    let sha = match o.get("sha") {
        Some(Value::String(s)) => s.clone(),
        _ => String::new(),
    };
    meta_clamped(&id, &gated, &sha)
}

/// Stored JSON text of clamped metadata facts.
pub fn meta_to_json(m: &Meta) -> String {
    let c = meta_clamped(&m.id, &m.gated, &m.sha);
    let mut out = Map::new();
    out.insert("id".to_string(), Value::String(c.id));
    out.insert("gated".to_string(), Value::String(c.gated));
    out.insert("sha".to_string(), Value::String(c.sha));
    Value::Object(out).to_string()
}

/// JNI form of the metadata facts: id, gated, sha.
pub fn meta_fields(m: &Meta) -> Vec<String> {
    vec![m.id.clone(), m.gated.clone(), m.sha.clone()]
}

/// Stored JSON text built from the JNI fields (clamped).
pub fn meta_json(id: &str, gated: &str, sha: &str) -> String {
    meta_to_json(&meta_clamped(id, gated, sha))
}

#[cfg(test)]
mod tests {
    use super::*;

    fn row(id: &str, d: i32, l: i32) -> Row {
        Row { id: id.to_string(), downloads: d, likes: l }
    }

    #[test]
    fn results_from_search_follows_the_old_row_rules() {
        // The old composed path: hfmeta::search_rows gave the rows (id as JSON text when not a
        // string, counts as i64 including numeric strings, a non-object stops the page), then
        // the old DatasetsResults.fromSearch clamped them.
        let body = r#"[
            {"id":"  HuggingFaceFW/fineweb  ","downloads":123,"likes":4},
            {"id":"HuggingFaceFW/fineweb","downloads":9,"likes":9},
            {"id":"   ","downloads":5},
            {"downloads":7},
            {"id":5,"downloads":9},
            {"id":"a/b","downloads":-3,"likes":2500000000},
            {"id":"c/d","downloads":"12","likes":1.9},
            {"id":"e/f","downloads":3000000000,"likes":true},
            42
        ]"#;
        assert_eq!(
            results_from_search(" fineweb ", body, 1_700_000_000_000),
            Results {
                query: "fineweb".to_string(),
                saved_at: 1_700_000_000_000,
                rows: vec![
                    row("HuggingFaceFW/fineweb", 123, 4),
                    row("5", 9, 0),
                    row("a/b", 0, MAX_COUNT),
                    row("c/d", 12, 1),
                    row("e/f", MAX_COUNT, 0),
                ],
            }
        );
        // A non-object element stops the page (keeps the rows before it), like search_rows.
        assert_eq!(results_from_search("q", r#"[{"id":"a"}, 42, {"id":"b"}]"#, 1).rows, vec![row("a", 0, 0)]);
        // Invalid or non-array bodies keep no rows but still clamp query and time.
        assert_eq!(results_from_search(" q ", "garbage", -5), Results { query: "q".to_string(), saved_at: 0, rows: vec![] });
        assert_eq!(results_from_search("q", "{}", 5).rows, vec![]);
        let many: String = (0..25).map(|i| format!("{{\"id\":\"org/ds-{}\"}}", i)).collect::<Vec<_>>().join(",");
        let r = results_from_search("q", &format!("[{}]", many), 42);
        assert_eq!(r.rows.len(), MAX_ROWS);
        assert_eq!(r.rows[19].id, "org/ds-19");
    }

    #[test]
    fn utf16_cuts_end_in_replacement_char() {
        // 200 UTF-16 units cut the emoji after its high surrogate: U+FFFD, like hf::first_file
        // (the old Kotlin take() kept a lone high surrogate).
        let long = format!("{}😀", "x".repeat(199));
        let r = results_from_search(&long, &format!(r#"[{{"id":"{}"}}]"#, long), 0);
        assert_eq!(r.query.encode_utf16().count(), MAX_QUERY_LEN);
        assert!(r.query.ends_with('\u{FFFD}'));
        assert_eq!(r.query.chars().count(), MAX_QUERY_LEN);
        assert_eq!(r.rows[0].id.encode_utf16().count(), MAX_ID_LEN);
        assert!(r.rows[0].id.ends_with('\u{FFFD}'));
        assert_eq!(r.rows[0].id.chars().count(), MAX_ID_LEN);
        // A shorter emoji string is not cut and keeps its pair.
        let r = results_from_search("q😀", r#"[{"id":"a😀"}]"#, 0);
        assert_eq!(r.query, "q😀");
        assert_eq!(r.rows[0].id, "a😀");
    }

    #[test]
    fn results_json_round_trips_and_keeps_defaults() {
        let r = Results { query: "q".to_string(), saved_at: 42, rows: vec![row("x", 1, 2), row("x", 3, 4), row(" ", 1, 1), row("y", -5, MAX_COUNT)] };
        let text = results_to_json(&r);
        assert_eq!(
            results_from_json(&text),
            Results { query: "q".to_string(), saved_at: 42, rows: vec![row("x", 1, 2), row("y", 0, MAX_COUNT)] }
        );
        assert_eq!(results_to_json(&results_from_json(&text)), text);
        for bad in ["", "not json", "[1, 2]", "null"] {
            assert_eq!(results_from_json(bad), Results { query: String::new(), saved_at: 0, rows: vec![] });
        }
        // Field types of the old Kotlin reader: only strings count for query and ids, only
        // numbers for counts, and savedAt only as an integer.
        let r = results_from_json(
            r#"{"query":5,"savedAt":"x","rows":[{"id":7},{"id":"ok","downloads":"many","likes":3},42]}"#,
        );
        assert_eq!(r, Results { query: String::new(), saved_at: 0, rows: vec![row("ok", 0, 3)] });
        let r = results_from_json(r#"{"query":"q","savedAt":-5,"rows":[{"id":"  a  ","downloads":1.9,"likes":-2}]}"#);
        assert_eq!(r, Results { query: "q".to_string(), saved_at: 0, rows: vec![row("a", 1, 0)] });
        assert_eq!(results_from_json(r#"{"savedAt":5000000000,"rows":[]}"#).saved_at, 5_000_000_000);
        assert_eq!(results_from_json(r#"{"savedAt":5.5,"rows":[]}"#).saved_at, 0);
        // A stored savedAt outside i64 gives 0; a stored rows value that is not an array gives no rows.
        assert_eq!(results_from_json(r#"{"savedAt":9223372036854775808,"rows":[]}"#).saved_at, 0);
        assert_eq!(results_from_json(r#"{"query":"q","rows":5}"#), Results { query: "q".to_string(), saved_at: 0, rows: vec![] });
        // 3000000000 counts clamp to MAX_COUNT; the JNI flat writer rounds back through text.
        assert_eq!(results_from_json(r#"{"rows":[{"id":"big","downloads":3000000000,"likes":7}]}"#).rows, vec![row("big", MAX_COUNT, 7)]);
        let flat = vec![" a ".to_string(), "3000000000".to_string(), "7".to_string(), "b".to_string(), "x".to_string(), "".to_string()];
        let text = results_json("q", 7, &flat);
        assert_eq!(results_from_json(&text).rows, vec![row("a", MAX_COUNT, 7), row("b", 0, 0)]);
        assert_eq!(results_fields(&Results { query: "q".to_string(), saved_at: 7, rows: vec![row("a", -1, 2)] }), vec!["q", "7", "1", "a", "-1", "2"]);
    }

    #[test]
    fn summary_and_meta_json_follow_the_old_rules() {
        let s = Summary { id: " Trelis/tiny-shakespeare ".to_string(), files: 3, bytes: 1200008, gated: " false ".to_string(), saved_at: 123 };
        let text = summary_to_json(&s);
        assert_eq!(
            summary_from_json(&text),
            Summary { id: "Trelis/tiny-shakespeare".to_string(), files: 3, bytes: 1200008, gated: "false".to_string(), saved_at: 123 }
        );
        assert_eq!(summary_from_json(""), empty_summary());
        assert_eq!(summary_from_json("garbage"), empty_summary());
        assert_eq!(summary_from_json(r#"{"id": 5}"#), empty_summary());
        assert_eq!(
            summary_from_json(r#"{"id":"x","files":-3,"bytes":-9,"gated":7,"savedAt":-1}"#),
            Summary { id: "x".to_string(), files: 0, bytes: 0, gated: String::new(), saved_at: 0 }
        );
        let long = "x".repeat(260);
        let s = summary_from_json(&format!(r#"{{"id":"{}","gated":"{}","sha":9}}"#, long, "g".repeat(30)));
        assert_eq!(s.id.len(), 200);
        assert_eq!(s.gated.len(), 20);
        assert_eq!(summary_fields(&s), vec![s.id.clone(), "0".to_string(), "0".to_string(), s.gated.clone(), "0".to_string()]);
        assert_eq!(summary_json("x", -1, -2, " y ", -3), r#"{"bytes":0,"files":0,"gated":"y","id":"x","savedAt":0}"#);
        let m = Meta { id: " lmsys/lmsys-chat-1m ".to_string(), gated: " manual ".to_string(), sha: " 200748d9d3cd ".to_string() };
        assert_eq!(meta_from_json(&meta_to_json(&m)), Meta { id: "lmsys/lmsys-chat-1m".to_string(), gated: "manual".to_string(), sha: "200748d9d3cd".to_string() });
        assert_eq!(meta_from_json(""), empty_meta());
        assert_eq!(meta_from_json("garbage"), empty_meta());
        assert_eq!(meta_from_json(r#"{"id": 7}"#), empty_meta());
        assert_eq!(meta_from_json(r#"{"id":"y","gated":true,"sha":9}"#), Meta { id: "y".to_string(), gated: String::new(), sha: String::new() });
        assert_eq!(meta_fields(&m), vec![" lmsys/lmsys-chat-1m ", " manual ", " 200748d9d3cd "]);
        assert_eq!(meta_json("x", "false", ""), r#"{"gated":"false","id":"x","sha":""}"#);
        let long_meta = meta_json(&"x".repeat(260), "", "");
        assert_eq!(meta_from_json(&long_meta).id.len(), 200);
        assert_eq!(long_meta.len(), r#"{"gated":"","id":"","sha":""}"#.len() + 200);
    }
}
