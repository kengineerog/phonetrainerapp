//! Hugging Face dataset metadata and search JSON parsing (Rust migration step 3b, v1.38.0;
//! metadata read in the core step 4a, v1.41.0).
//!
//! Replaces the `org.json` logic of two functions of `Datasets.kt`:
//! - `search_rows`: the catalogue search response (`/api/datasets?search=...`), the rows that
//!   `Datasets.search` keeps: `id`, `downloads`, `likes` of every object element, in page
//!   order; a non-object element stops the page and keeps the rows before it (Kotlin
//!   `getJSONObject(i)` throws inside `runCatching`); an invalid body gives no rows.
//! - `meta`: the dataset metadata card (`/api/datasets/<id>`) together with the
//!   datasets-server splits response, as the pure part of `Datasets.fetchMeta` did it:
//!   `cardData.configs[].data_files[]` patterns (config files and split names),
//!   `cardData.dataset_info` (object or array: config and split names), the served
//!   (config, split) names first and the card names that are not already present, the license
//!   text (`"(not declared in cardData)"` when empty), `sha` (fallback `lastModified`), the
//!   `gated` flag text (default `"false"`), `lastModified` and `downloads` (default 0). An
//!   invalid metadata body gives `None` (Kotlin reports "parse error"); an invalid splits
//!   body is ignored, like the `runCatching` around it in the old code.
//!
//! `meta` returns a typed [`Meta`] struct and `meta_fields` its flat JNI form (id, sha,
//! license, gated, lastModified, downloads, config count, configs, split count, splits,
//! config file count, then config, split, path per file); `CoreNative.metaFields` is the
//! matching Kotlin reader and builds the typed `Datasets.Meta` from it. The old JSON text
//! (`meta_json`) was removed in v1.41.0: the metadata object no longer passes through
//! `JSONObject(text)` in Kotlin. Deliberate difference, like step 3a: serde_json is strict (no
//! single quotes, no trailing commas, no text after the JSON value); Hugging Face serves
//! strict JSON. Count rules: `search_rows` counts use the 64-bit reader (`json_long`), `meta`
//! `downloads` the 32-bit reader (`json_int`); see `hf.rs` for the exact rule and the known
//! differences from org.json 20240303 for padded, signed or out-of-range numeric strings and
//! for numbers outside the finite f64 range (`1e400`: invalid body here, 0 in org.json; see
//! `hf::parse_finite`).
//! Hugging Face sends plain integers. There are no Android or JNI types here.

use crate::hf::{json_int, json_long, json_string, parse_finite};
use crate::jsonfields::opt_string;
use serde_json::{Map, Value};

/// One row of the dataset search response.
#[derive(Clone, Debug, PartialEq, Eq)]
pub struct SearchRow {
    pub id: String,
    pub downloads: i64,
    pub likes: i64,
}

fn array<'a>(o: &'a Map<String, Value>, key: &str) -> Option<&'a Vec<Value>> {
    o.get(key).and_then(|v| v.as_array())
}

fn object<'a>(o: &'a Map<String, Value>, key: &str) -> Option<&'a Map<String, Value>> {
    o.get(key).and_then(|v| v.as_object())
}

fn push_unique(set: &mut Vec<String>, s: &str) {
    if !s.is_empty() && !set.iter().any(|x| x == s) {
        set.push(s.to_string());
    }
}

/// Search rows of one catalogue response, in page order. See the module docs for the rules.
pub fn search_rows(body: &str) -> Vec<SearchRow> {
    let arr = match parse_finite(body) {
        Some(Value::Array(a)) => a,
        _ => return Vec::new(),
    };
    let mut out = Vec::new();
    for v in &arr {
        let o = match v.as_object() {
            Some(o) => o,
            None => break,
        };
        out.push(SearchRow {
            id: json_string(o.get("id")),
            downloads: json_long(o.get("downloads")).unwrap_or(0),
            likes: json_long(o.get("likes")).unwrap_or(0),
        });
    }
    out
}

/// JNI form of one search row: id, downloads decimal text, likes decimal text. The bridge
/// returns them flat, three elements per row; `CoreNative.searchRows` is the matching reader.
pub fn search_row_fields(r: &SearchRow) -> [String; 3] {
    [r.id.clone(), r.downloads.to_string(), r.likes.to_string()]
}

/// One config file pattern of the dataset card: repository path glob and its config/split.
#[derive(Clone, Debug, PartialEq, Eq)]
pub struct ConfigFile {
    pub config: String,
    pub split: String,
    pub path: String,
}

/// Dataset metadata of `Datasets.fetchMeta` (v1.38.0; typed struct since v1.41.0, step 4a).
/// `ok` is implied: the error results are made by the Kotlin caller.
#[derive(Clone, Debug, PartialEq, Eq)]
pub struct Meta {
    pub id: String,
    pub sha: String,
    pub license: String,
    pub gated: String,
    pub last_modified: String,
    pub downloads: i32,
    pub configs: Vec<String>,
    pub splits: Vec<String>,
    pub config_files: Vec<ConfigFile>,
}

fn add_info(di: &Map<String, Value>, card_cfg: &mut Vec<String>, card_spl: &mut Vec<String>) {
    let name = opt_string(di.get("config_name"), "");
    push_unique(card_cfg, &name);
    if let Some(sp) = array(di, "splits") {
        for s in sp {
            let s = s.as_object().map(|so| opt_string(so.get("name"), "")).unwrap_or_default();
            push_unique(card_spl, &s);
        }
    }
}

/// Metadata of `Datasets.fetchMeta` from the API body and the datasets-server splits body;
/// `None` when the metadata body is not a JSON object. See the module docs for the rules.
pub fn meta(id: &str, body: &str, splits_body: &str) -> Option<Meta> {
    let o = match parse_finite(body) {
        Some(Value::Object(m)) => m,
        _ => return None,
    };
    let empty = Map::new();
    let card = object(&o, "cardData").unwrap_or(&empty);
    let license = opt_string(card.get("license"), "");
    let mut card_cfg: Vec<String> = Vec::new();
    let mut card_spl: Vec<String> = Vec::new();
    let mut cfg_files: Vec<ConfigFile> = Vec::new();
    if let Some(cfgs) = array(card, "configs") {
        for c in cfgs {
            let c = match c.as_object() {
                Some(c) => c,
                None => continue,
            };
            // optString("config_name", optString("name", "")): a null or missing config_name
            // falls back to name.
            let name = opt_string(c.get("config_name"), &opt_string(c.get("name"), ""));
            push_unique(&mut card_cfg, &name);
            if let Some(dfs) = array(c, "data_files") {
                for d in dfs {
                    let d = match d.as_object() {
                        Some(d) => d,
                        None => continue,
                    };
                    let p = opt_string(d.get("path"), "");
                    let s = opt_string(d.get("split"), "");
                    if !name.is_empty() && !p.is_empty() {
                        cfg_files.push(ConfigFile { config: name.clone(), split: s.clone(), path: p });
                    }
                    push_unique(&mut card_spl, &s);
                }
            }
        }
    }
    if let Some(di_arr) = array(card, "dataset_info") {
        for x in di_arr {
            if let Some(di) = x.as_object() {
                add_info(di, &mut card_cfg, &mut card_spl);
            }
        }
    }
    if let Some(di) = object(card, "dataset_info") {
        add_info(di, &mut card_cfg, &mut card_spl);
    }
    // Served (config, split) pairs from the datasets-server; an invalid or empty splits body
    // adds none (the old code ignored parse errors there).
    let mut cfg_names: Vec<String> = Vec::new();
    let mut spl_names: Vec<String> = Vec::new();
    if let Some(Value::Object(so)) = parse_finite(splits_body) {
        if let Some(arr) = array(&so, "splits") {
            for x in arr {
                let s = match x.as_object() {
                    Some(s) => s,
                    None => continue,
                };
                push_unique(&mut cfg_names, &opt_string(s.get("config"), ""));
                push_unique(&mut spl_names, &opt_string(s.get("split"), ""));
            }
        }
    }
    for c in &card_cfg {
        push_unique(&mut cfg_names, c);
    }
    for s in &card_spl {
        push_unique(&mut spl_names, s);
    }
    let sha = opt_string(o.get("sha"), &opt_string(o.get("lastModified"), ""));
    Some(Meta {
        id: id.to_string(),
        sha,
        license: if license.is_empty() { "(not declared in cardData)".to_string() } else { license },
        gated: opt_string(o.get("gated"), "false"),
        last_modified: opt_string(o.get("lastModified"), ""),
        downloads: json_int(o.get("downloads")).unwrap_or(0),
        configs: cfg_names,
        splits: spl_names,
        config_files: cfg_files,
    })
}

/// JNI form of [`Meta`]: id, sha, license, gated, lastModified, downloads (decimal text),
/// config count, configs…, split count, splits…, config file count, then config, split, path
/// per config file. `CoreNative.metaFields` and `Datasets.metaFromFields` are the matching
/// readers.
pub fn meta_fields(m: &Meta) -> Vec<String> {
    let mut out = Vec::with_capacity(9 + m.configs.len() + m.splits.len() + m.config_files.len() * 4);
    out.push(m.id.clone());
    out.push(m.sha.clone());
    out.push(m.license.clone());
    out.push(m.gated.clone());
    out.push(m.last_modified.clone());
    out.push(m.downloads.to_string());
    out.push(m.configs.len().to_string());
    out.extend(m.configs.iter().cloned());
    out.push(m.splits.len().to_string());
    out.extend(m.splits.iter().cloned());
    out.push(m.config_files.len().to_string());
    for f in &m.config_files {
        out.push(f.config.clone());
        out.push(f.split.clone());
        out.push(f.path.clone());
    }
    out
}

#[cfg(test)]
mod tests {
    use super::*;

    fn r(id: &str, downloads: i64, likes: i64) -> SearchRow {
        SearchRow { id: id.to_string(), downloads, likes }
    }

    #[test]
    fn search_rows_keep_id_and_counts() {
        let body = r#"[
            {"_id":"a1","id":"HuggingFaceFW/fineweb","downloads":990558,"likes":26,"gated":false},
            {"id":"a/b","downloads":"12","likes":1.9},
            {"id":"neg","downloads":-5},
            {"downloads":7},
            {"id":5,"likes":3}
        ]"#;
        assert_eq!(search_rows(body), vec![
            r("HuggingFaceFW/fineweb", 990558, 26),
            r("a/b", 12, 1),
            r("neg", -5, 0),
            r("", 7, 0),
            r("5", 0, 3),
        ]);
        assert!(search_rows("").is_empty());
        assert!(search_rows("garbage").is_empty());
        assert!(search_rows(r#"{"id":"x"}"#).is_empty());
        // A non-object element stops the page and keeps the rows before it.
        let body = r#"[{"id":"one"},{"id":"two"},5,{"id":"three"}]"#;
        assert_eq!(search_rows(body), vec![r("one", 0, 0), r("two", 0, 0)]);
        assert_eq!(search_row_fields(&r("x", -3, 9)), ["x", "-3", "9"]);
    }

    #[test]
    fn counts_pin_the_documented_numeric_rule() {
        // 64-bit search counts: strings are trimmed and parsed, "+5" is accepted, out-of-range
        // strings saturate, JSON integers keep 64 bits.
        let body = r#"[{"id":"a","downloads":" 12 ","likes":"+5"},{"id":"b","downloads":5000000000,"likes":"99999999999999999999"},{"id":"c","downloads":"-1.9","likes":true}]"#;
        assert_eq!(search_rows(body), vec![
            r("a", 12, 5),
            r("b", 5000000000, i64::MAX),
            r("c", -1, 0),
        ]);
        assert!(search_rows(r#"[{"id":"x","downloads":1e400}]"#).is_empty());
        // Metadata downloads: 32-bit reader (JSON integer low 32 bits, strings saturated).
        assert_eq!(meta("org/ds", r#"{"downloads":"99999999999999999999"}"#, "").unwrap().downloads, 2147483647);
        assert_eq!(meta("org/ds", r#"{"downloads":5000000000}"#, "").unwrap().downloads, 705032704);
        assert!(meta("org/ds", r#"{"downloads":1e400}"#, "").is_none());
    }

    #[test]
    fn meta_uses_served_names_then_card_names() {
        let body = r#"{
            "id":"org/ds","sha":"abc123","gated":false,"lastModified":"2024-01-04T16:49:18.000Z","downloads":4492747,
            "cardData":{
                "license":["cc-by-sa-3.0","gfdl"],
                "configs":[
                    {"config_name":"main","data_files":[{"path":"data/train-*.parquet","split":"train"},{"path":"data/test.parquet","split":"test"},{"split":"nosplitpath"}]},
                    {"name":"alt","data_files":[{"path":"alt/*.parquet","split":"train"},{"path":"","split":"empty"}]},
                    {"config_name":"main","data_files":[{"path":"more.parquet","split":"train"}]}
                ],
                "dataset_info":[{"config_name":"info-cfg","splits":[{"name":"validation"},{"name":"train"}]}],
                "license_name":"ignored"
            }
        }"#;
        let splits = r#"{"splits":[
            {"dataset":"org/ds","config":"main","split":"train"},
            {"dataset":"org/ds","config":"main","split":"train"},
            {"dataset":"org/ds","config":"served-only","split":"test"},
            {"dataset":"org/ds","config":"","split":""},
            "oops"
        ]}"#;
        let m = meta("org/ds", body, splits).unwrap();
        assert_eq!(m.id, "org/ds");
        assert_eq!(m.sha, "abc123");
        assert_eq!(m.license, "[\"cc-by-sa-3.0\",\"gfdl\"]");
        assert_eq!(m.gated, "false");
        assert_eq!(m.last_modified, "2024-01-04T16:49:18.000Z");
        assert_eq!(m.downloads, 4492747);
        assert_eq!(m.configs, ["main", "served-only", "alt", "info-cfg"]);
        // split names are kept even when a data_files entry has no path (old Kotlin rule).
        assert_eq!(m.splits, ["train", "test", "nosplitpath", "empty", "validation"]);
        let cf = |c: &str, s: &str, p: &str| ConfigFile { config: c.to_string(), split: s.to_string(), path: p.to_string() };
        assert_eq!(m.config_files, vec![
            cf("main", "train", "data/train-*.parquet"),
            cf("main", "test", "data/test.parquet"),
            cf("alt", "train", "alt/*.parquet"),
            cf("main", "train", "more.parquet"),
        ]);
        // Flat JNI layout: header, counts, then items in order.
        let f = meta_fields(&m);
        assert_eq!(&f[..6], &["org/ds", "abc123", "[\"cc-by-sa-3.0\",\"gfdl\"]", "false", "2024-01-04T16:49:18.000Z", "4492747"]);
        assert_eq!(f[6], "4");
        assert_eq!(&f[7..11], &["main", "served-only", "alt", "info-cfg"]);
        assert_eq!(f[11], "5");
        assert_eq!(&f[12..17], &["train", "test", "nosplitpath", "empty", "validation"]);
        assert_eq!(f[17], "4");
        assert_eq!(&f[18..21], &["main", "train", "data/train-*.parquet"]);
        assert_eq!(&f[27..30], &["main", "train", "more.parquet"]);
        assert_eq!(f.len(), 30);
    }

    #[test]
    fn meta_rules_and_invalid_bodies() {
        // gated flag shapes, dataset_info as an object, license absent, downloads forms.
        let body = r#"{"id":"x","gated":"auto","downloads":"17","cardData":{"dataset_info":{"config_name":"c1","splits":[{"name":"s1"}]}}}"#;
        let m = meta("x", body, "").unwrap();
        assert_eq!(m.gated, "auto");
        assert_eq!(m.license, "(not declared in cardData)");
        assert_eq!(m.downloads, 17);
        assert_eq!(m.sha, "");
        assert_eq!(m.last_modified, "");
        assert_eq!(m.configs, ["c1"]);
        assert_eq!(m.splits, ["s1"]);
        assert!(m.config_files.is_empty());
        // sha falls back to lastModified when sha is missing or null; gated defaults to "false".
        let body = r#"{"lastModified":"2024-01-04","sha":null,"gated":true,"downloads":1.9}"#;
        let m = meta("y", body, "").unwrap();
        assert_eq!(m.sha, "2024-01-04");
        assert_eq!(m.gated, "true");
        assert_eq!(m.downloads, 1);
        assert!(m.configs.is_empty());
        assert!(m.splits.is_empty());
        // No cardData, non-object cardData and invalid splits bodies are tolerated.
        for b in [r#"{"id":"z"}"#, r#"{"id":"z","cardData":"nope"}"#, r#"{"id":"z","cardData":null}"#] {
            let m = meta("z", b, "garbage").unwrap();
            assert_eq!(m.gated, "false");
            assert_eq!(m.license, "(not declared in cardData)");
        }
        assert!(meta("z", r#"{"id":"z"}"#, r#"{"splits":"nope"}"#).unwrap().splits.is_empty());
        // Empty metadata fields: header (with defaults), then three zero counts.
        let f = meta_fields(&meta("z", r#"{"id":"z"}"#, "").unwrap());
        assert_eq!(f, ["z", "", "(not declared in cardData)", "false", "", "0", "0", "0", "0"]);
        // An invalid metadata body gives None (the caller reports "parse error").
        for b in ["", "garbage", "[1,2]", "null"] {
            assert!(meta("x", b, "").is_none());
        }
    }
}
