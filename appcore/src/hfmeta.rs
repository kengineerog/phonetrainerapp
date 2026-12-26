//! Hugging Face dataset metadata and search JSON parsing (Rust migration step 3b, v1.38.0).
//!
//! Replaces the `org.json` logic of two functions of `Datasets.kt`:
//! - `search_rows`: the catalogue search response (`/api/datasets?search=...`), the rows that
//!   `Datasets.search` keeps: `id`, `downloads`, `likes` of every object element, in page
//!   order; a non-object element stops the page and keeps the rows before it (Kotlin
//!   `getJSONObject(i)` throws inside `runCatching`); an invalid body gives no rows.
//! - `meta_json`: the dataset metadata card (`/api/datasets/<id>`) together with the
//!   datasets-server splits response, as the pure part of `Datasets.fetchMeta` did it:
//!   `cardData.configs[].data_files[]` patterns (config files and split names),
//!   `cardData.dataset_info` (object or array: config and split names), the served
//!   (config, split) names first and the card names that are not already present, the license
//!   text (`"(not declared in cardData)"` when empty), `sha` (fallback `lastModified`), the
//!   `gated` flag text (default `"false"`), `lastModified` and `downloads` (default 0). An
//!   invalid metadata body gives "" (Kotlin reports "parse error"); an invalid splits body is
//!   ignored, like the `runCatching` around it in the old code.
//!
//! The output of `meta_json` is the JSON text of the object `Datasets.fetchMeta` returns
//! (`ok` = true, the keys above, `configs`, `splits`, `configFiles`); Kotlin reads it with
//! `JSONObject(text)`. Deliberate difference, like step 3a: serde_json is strict (no single
//! quotes, no trailing commas, no text after the JSON value); Hugging Face serves strict
//! JSON. Count rules: `search_rows` counts use the 64-bit reader (`json_long`), `meta_json`
//! `downloads` the 32-bit reader (`json_int`); see `hf.rs` for the exact rule and the known
//! differences from org.json 20240303 for padded, signed or out-of-range numeric strings and
//! for numbers serde_json cannot represent (`1e400`: invalid body here, 0 in org.json).
//! Hugging Face sends plain integers. There are no Android or JNI types here.

use crate::hf::{json_int, json_long, json_string, opt_string};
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
    let arr = match serde_json::from_str::<Value>(body) {
        Ok(Value::Array(a)) => a,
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

struct ConfigFile {
    config: String,
    split: String,
    path: String,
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

/// Metadata object of `Datasets.fetchMeta` as JSON text, or "" when the metadata body is not
/// a JSON object. See the module docs for the rules.
pub fn meta_json(id: &str, body: &str, splits_body: &str) -> String {
    let o = match serde_json::from_str::<Value>(body) {
        Ok(Value::Object(m)) => m,
        _ => return String::new(),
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
    if let Ok(Value::Object(so)) = serde_json::from_str::<Value>(splits_body) {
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
    let mut out = Map::new();
    out.insert("ok".to_string(), Value::Bool(true));
    out.insert("id".to_string(), Value::String(id.to_string()));
    out.insert("sha".to_string(), Value::String(opt_string(o.get("sha"), &opt_string(o.get("lastModified"), ""))));
    out.insert(
        "license".to_string(),
        Value::String(if license.is_empty() { "(not declared in cardData)".to_string() } else { license }),
    );
    out.insert("gated".to_string(), Value::String(opt_string(o.get("gated"), "false")));
    out.insert("lastModified".to_string(), Value::String(opt_string(o.get("lastModified"), "")));
    out.insert("downloads".to_string(), Value::Number(json_int(o.get("downloads")).unwrap_or(0).into()));
    out.insert("configs".to_string(), Value::Array(cfg_names.into_iter().map(Value::String).collect()));
    out.insert("splits".to_string(), Value::Array(spl_names.into_iter().map(Value::String).collect()));
    out.insert(
        "configFiles".to_string(),
        Value::Array(
            cfg_files
                .into_iter()
                .map(|f| {
                    let mut m = Map::new();
                    m.insert("config".to_string(), Value::String(f.config));
                    m.insert("split".to_string(), Value::String(f.split));
                    m.insert("path".to_string(), Value::String(f.path));
                    Value::Object(m)
                })
                .collect(),
        ),
    );
    Value::Object(out).to_string()
}

#[cfg(test)]
mod tests {
    use super::*;
    use serde_json::json;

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
        let m = meta_json("org/ds", r#"{"downloads":"99999999999999999999"}"#, "");
        assert_eq!(serde_json::from_str::<Value>(&m).unwrap()["downloads"], json!(2147483647));
        let m = meta_json("org/ds", r#"{"downloads":5000000000}"#, "");
        assert_eq!(serde_json::from_str::<Value>(&m).unwrap()["downloads"], json!(705032704));
        assert_eq!(meta_json("org/ds", r#"{"downloads":1e400}"#, ""), "");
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
        let v: Value = serde_json::from_str(&meta_json("org/ds", body, splits)).unwrap();
        assert_eq!(v["ok"], json!(true));
        assert_eq!(v["id"], json!("org/ds"));
        assert_eq!(v["sha"], json!("abc123"));
        assert_eq!(v["license"], json!("[\"cc-by-sa-3.0\",\"gfdl\"]"));
        assert_eq!(v["gated"], json!("false"));
        assert_eq!(v["lastModified"], json!("2024-01-04T16:49:18.000Z"));
        assert_eq!(v["downloads"], json!(4492747));
        assert_eq!(v["configs"], json!(["main", "served-only", "alt", "info-cfg"]));
        // split names are kept even when a data_files entry has no path (old Kotlin rule).
        assert_eq!(v["splits"], json!(["train", "test", "nosplitpath", "empty", "validation"]));
        assert_eq!(v["configFiles"], json!([
            {"config": "main", "split": "train", "path": "data/train-*.parquet"},
            {"config": "main", "split": "test", "path": "data/test.parquet"},
            {"config": "alt", "split": "train", "path": "alt/*.parquet"},
            {"config": "main", "split": "train", "path": "more.parquet"}
        ]));
        // Every key of the Kotlin object is present (and nothing else).
        let keys: Vec<&str> = v.as_object().unwrap().keys().map(|k| k.as_str()).collect();
        assert_eq!(keys, ["configFiles", "configs", "downloads", "gated", "id", "lastModified", "license", "ok", "sha", "splits"]);
    }

    #[test]
    fn meta_rules_and_invalid_bodies() {
        // gated flag shapes, dataset_info as an object, license absent, downloads forms.
        let body = r#"{"id":"x","gated":"auto","downloads":"17","cardData":{"dataset_info":{"config_name":"c1","splits":[{"name":"s1"}]}}}"#;
        let v: Value = serde_json::from_str(&meta_json("x", body, "")).unwrap();
        assert_eq!(v["gated"], json!("auto"));
        assert_eq!(v["license"], json!("(not declared in cardData)"));
        assert_eq!(v["downloads"], json!(17));
        assert_eq!(v["sha"], json!(""));
        assert_eq!(v["lastModified"], json!(""));
        assert_eq!(v["configs"], json!(["c1"]));
        assert_eq!(v["splits"], json!(["s1"]));
        assert_eq!(v["configFiles"], json!([]));
        // sha falls back to lastModified when sha is missing or null; gated defaults to "false".
        let body = r#"{"lastModified":"2024-01-04","sha":null,"gated":true,"downloads":1.9}"#;
        let v: Value = serde_json::from_str(&meta_json("y", body, "")).unwrap();
        assert_eq!(v["sha"], json!("2024-01-04"));
        assert_eq!(v["gated"], json!("true"));
        assert_eq!(v["downloads"], json!(1));
        assert_eq!(v["configs"], json!([]));
        assert_eq!(v["splits"], json!([]));
        // No cardData, non-object cardData and invalid splits bodies are tolerated.
        for b in [r#"{"id":"z"}"#, r#"{"id":"z","cardData":"nope"}"#, r#"{"id":"z","cardData":null}"#] {
            let out = meta_json("z", b, "garbage");
            let v: Value = serde_json::from_str(&out).unwrap();
            assert_eq!(v["ok"], json!(true));
            assert_eq!(v["gated"], json!("false"));
            assert_eq!(v["license"], json!("(not declared in cardData)"));
        }
        let v: Value = serde_json::from_str(&meta_json("z", r#"{"id":"z"}"#, r#"{"splits":"nope"}"#)).unwrap();
        assert_eq!(v["splits"], json!([]));
        // An invalid metadata body gives "" (the caller reports "parse error").
        assert_eq!(meta_json("x", "", ""), "");
        assert_eq!(meta_json("x", "garbage", ""), "");
        assert_eq!(meta_json("x", "[1,2]", ""), "");
        assert_eq!(meta_json("x", "null", ""), "");
    }
}
