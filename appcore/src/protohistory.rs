//! Run-history JSON of the automatic prototype (Rust migration step 4h, v1.49.8).
//!
//! Replaces the `org.json` rules of `PrototypeStore.historyEntry` (the history entry of one
//! finished run), the first-use seeding in `PrototypeStore.loadHistory` and the append rule in
//! `PrototypeStore.appendHistory`. The file I/O (`prototype.json`, `prototype_history.json`,
//! `manual_check.json`) and the in-memory cache of `prototype.json` stay in Kotlin.
//!
//! Rules of the replaced Kotlin code:
//! - A history entry has 17 fields, all read from the finished result with the org.json
//!   20240303 readers of `jsonfields.rs`: `time` = `optLong("finishedAt", fallbackTime)`;
//!   `budgetChunks` = `optInt("budgetChunks", 0)`; `startWeights`, `resumedFrom` =
//!   `optString(..., "")`; `resumedTokens`, `trainedTokens` = `optLong(..., 0)`; `loss`,
//!   `lossNext`, `top1Acc`, `evalNll` = `optDouble(..., -1.0)`; `tokensPerSec` =
//!   `optDouble(..., 0.0)`; `vocabLossMask` = `optInt(..., 0)`; `checkpoint` =
//!   `optString("checkpoint", "")`; and the four held-out probe fields since v1.49.25:
//!   `probeBeforeNll`, `probeAfterNll` = `optDouble(..., -1.0)`; `probeTokens` =
//!   `optInt(..., 0)`; `probeStartToken` = `optLong(..., -1)`. A double that is not finite cannot be
//!   written (`JSONObject.put`
//!   throws "JSON does not allow non-finite numbers."), so the entry functions return `None`
//!   then, like org.json throws (`1e400` as a number or as a string gives Infinity).
//! - Appending: the new entry (time fallback = the caller's clock) first, then the first 31
//!   entries of the old array (any JSON values, unchanged), so the file keeps at most 32
//!   (12 in v1.49.8–v1.49.25; since v1.49.26).
//! - Seeding on first use: only a saved result whose `status` is `"ready"` gives one entry, with
//!   `time` = `optLong("finishedAt", optLong("time", 0))`; any other status or text seeds nothing.
//!
//! The input texts are `JSONObject.toString()` / `JSONArray.toString()` output from Kotlin, so
//! they are strict JSON. Keys are written in alphabetical order by the serde map (the replaced
//! Kotlin wrote insertion order); readers use names. A double is written as the shortest text
//! that reads back as the same `f64` (org.json then stores a `BigDecimal` for it instead of a
//! `Double`; `optDouble`, `optInt` and `optLong` give the same values). Deliberate difference,
//! like steps 3a-4e: serde_json is strict (no single quotes, unquoted keys or trailing commas).
//!
//! There are no Android or JNI types here.

use crate::jsonfields::{opt_double, opt_int, opt_long, opt_string};
use serde_json::{Map, Number, Value};

/// Finished runs kept in the history file (12 in v1.49.8–v1.49.25; `PrototypeStore.HISTORY_MAX`
/// before v1.49.8).
pub const MAX: usize = 32;

/// A result text as a JSON object; an invalid text or another JSON value counts as empty.
fn object_of(text: &str) -> Map<String, Value> {
    match serde_json::from_str::<Value>(text) {
        Ok(Value::Object(m)) => m,
        _ => Map::new(),
    }
}

/// A finite double as a JSON number; `None` for NaN and ±Infinity (org.json refuses them too).
fn double_value(v: f64) -> Option<Value> {
    Number::from_f64(v).map(Value::Number)
}

/// History entry of a result object: the 17 fields, or `None` when a double is not finite.
fn entry_value(o: &Map<String, Value>, fallback_time: i64) -> Option<Value> {
    let mut m = Map::new();
    m.insert("budgetChunks".to_string(), Value::Number(opt_int(o, "budgetChunks", 0).into()));
    m.insert("checkpoint".to_string(), Value::String(opt_string(o.get("checkpoint"), "")));
    m.insert("evalNll".to_string(), double_value(opt_double(o, "evalNll", -1.0))?);
    m.insert("loss".to_string(), double_value(opt_double(o, "loss", -1.0))?);
    m.insert("lossNext".to_string(), double_value(opt_double(o, "lossNext", -1.0))?);
    m.insert("probeAfterNll".to_string(), double_value(opt_double(o, "probeAfterNll", -1.0))?);
    m.insert("probeBeforeNll".to_string(), double_value(opt_double(o, "probeBeforeNll", -1.0))?);
    m.insert("probeStartToken".to_string(), Value::Number(opt_long(o, "probeStartToken", -1).into()));
    m.insert("probeTokens".to_string(), Value::Number(opt_int(o, "probeTokens", 0).into()));
    m.insert("resumedFrom".to_string(), Value::String(opt_string(o.get("resumedFrom"), "")));
    m.insert("resumedTokens".to_string(), Value::Number(opt_long(o, "resumedTokens", 0).into()));
    m.insert("startWeights".to_string(), Value::String(opt_string(o.get("startWeights"), "")));
    m.insert("time".to_string(), Value::Number(opt_long(o, "finishedAt", fallback_time).into()));
    m.insert("tokensPerSec".to_string(), double_value(opt_double(o, "tokensPerSec", 0.0))?);
    m.insert("top1Acc".to_string(), double_value(opt_double(o, "top1Acc", -1.0))?);
    m.insert("trainedTokens".to_string(), Value::Number(opt_long(o, "trainedTokens", 0).into()));
    m.insert("vocabLossMask".to_string(), Value::Number(opt_int(o, "vocabLossMask", 0).into()));
    Some(Value::Object(m))
}

/// History entry JSON text of a finished run taken from [result_json] (the saved result
/// object): the 17 entry fields, `time` = `optLong("finishedAt", fallback_time)`. An invalid or
/// non-object text counts as an empty result (all defaults). `None` when a double field is not
/// finite (org.json throws then).
pub fn entry_json(result_json: &str, fallback_time: i64) -> Option<String> {
    Some(entry_value(&object_of(result_json), fallback_time)?.to_string())
}

/// New history array JSON text after a finished run: the new entry (time fallback [now]) first,
/// then up to `MAX` − 1 entries of [old_array_json]; an invalid or non-array text counts as
/// empty. `None` when the entry cannot be written (non-finite number).
pub fn append_json(old_array_json: &str, result_json: &str, now: i64) -> Option<String> {
    let entry = entry_value(&object_of(result_json), now)?;
    let old: Vec<Value> = match serde_json::from_str::<Value>(old_array_json) {
        Ok(Value::Array(a)) => a,
        _ => Vec::new(),
    };
    let mut out = Vec::with_capacity(MAX);
    out.push(entry);
    out.extend(old.into_iter().take(MAX - 1));
    Some(Value::Array(out).to_string())
}

/// Seeded history array JSON text of a saved result: one entry when the result's `status` is
/// `"ready"` (time fallback `optLong("time", 0)`), else `None` (no seed). `None` also when the
/// entry cannot be written (non-finite number).
pub fn seed_json(result_json: &str) -> Option<String> {
    let v: Value = serde_json::from_str(result_json).ok()?;
    let Value::Object(o) = v else {
        return None;
    };
    if opt_string(o.get("status"), "") != "ready" {
        return None;
    }
    let fallback = opt_long(&o, "time", 0);
    Some(Value::Array(vec![entry_value(&o, fallback)?]).to_string())
}


/// CSV header of [csv]: the 17 history entry fields, one column each (the column names of
/// [CSV_COLUMNS], checked by a unit test).
pub const CSV_HEADER: &str = "time_ms,budget_chunks,start_weights,resumed_from,resumed_tokens,trained_tokens,loss,loss_next,top1_acc,tokens_per_sec,eval_nll,vocab_loss_mask,checkpoint,probe_before_nll,probe_after_nll,probe_tokens,probe_start_token";

/// How [csv] reads and writes one column of a history entry.
#[derive(Clone, Copy)]
enum CsvKind {
    /// Integer field through `opt_long` with the stored default.
    Long(i64),
    /// Integer field through `opt_int` with the stored default.
    Int(i32),
    /// Text field through `opt_string`; RFC 4180 quoted when needed ([csv_field]).
    Text,
    /// Measured double through `opt_double(key, -1.0)`; empty cell below 0 ([csv_measured]).
    Measured,
    /// Rate double through `opt_double(key, 0.0)`; always printed ([csv_rate]).
    Rate,
    /// Positive count through `opt_int(key, 0)`; empty cell at 0 or less.
    Positive,
    /// Non-negative index through `opt_long(key, -1)`; empty cell below 0.
    Index,
}

/// One CSV column of [csv] (v1.49.42): (column name, history entry key, kind with its reader
/// default). The one list of the CSV schema: every row cell comes from it ([csv_cell]), and a unit
/// test checks the column names against [CSV_HEADER] and the keys against the 17 fields of
/// [entry_value].
const CSV_COLUMNS: [(&str, &str, CsvKind); 17] = [
    ("time_ms", "time", CsvKind::Long(0)),
    ("budget_chunks", "budgetChunks", CsvKind::Int(0)),
    ("start_weights", "startWeights", CsvKind::Text),
    ("resumed_from", "resumedFrom", CsvKind::Text),
    ("resumed_tokens", "resumedTokens", CsvKind::Long(0)),
    ("trained_tokens", "trainedTokens", CsvKind::Long(0)),
    ("loss", "loss", CsvKind::Measured),
    ("loss_next", "lossNext", CsvKind::Measured),
    ("top1_acc", "top1Acc", CsvKind::Measured),
    ("tokens_per_sec", "tokensPerSec", CsvKind::Rate),
    ("eval_nll", "evalNll", CsvKind::Measured),
    ("vocab_loss_mask", "vocabLossMask", CsvKind::Int(0)),
    ("checkpoint", "checkpoint", CsvKind::Text),
    ("probe_before_nll", "probeBeforeNll", CsvKind::Measured),
    ("probe_after_nll", "probeAfterNll", CsvKind::Measured),
    ("probe_tokens", "probeTokens", CsvKind::Positive),
    ("probe_start_token", "probeStartToken", CsvKind::Index),
];

/// One CSV text cell: wrapped in `"` with inner quotes doubled when the text holds `,`, `"`, CR or
/// LF.
fn csv_field(s: &str) -> String {
    if s.contains(',') || s.contains('"') || s.contains('\n') || s.contains('\r') {
        format!("\"{}\"", s.replace('"', "\"\""))
    } else {
        s.to_string()
    }
}

/// A measured value as CSV text: `format!("{}", v)` (dot decimal, `1.0` reads `1`); empty when the
/// value is below zero (loss, top1, eval and the two probe NLLs use -1 for "not recorded") or not
/// finite.
fn csv_measured(v: f64) -> String {
    if !v.is_finite() || v < 0.0 {
        String::new()
    } else {
        format!("{}", v)
    }
}

/// A rate as CSV text: `format!("{}", v)`; empty only when not finite.
fn csv_rate(v: f64) -> String {
    if !v.is_finite() {
        String::new()
    } else {
        format!("{}", v)
    }
}

/// One CSV cell of the entry field [key] in [o], read as [kind] (`opt_long`, `opt_int`, `opt_string`,
/// `opt_double` with the history defaults of [entry_value]).
fn csv_cell(o: &Map<String, Value>, key: &str, kind: CsvKind) -> String {
    match kind {
        CsvKind::Long(d) => opt_long(o, key, d).to_string(),
        CsvKind::Int(d) => opt_int(o, key, d).to_string(),
        CsvKind::Text => csv_field(&opt_string(o.get(key), "")),
        CsvKind::Measured => csv_measured(opt_double(o, key, -1.0)),
        CsvKind::Rate => csv_rate(opt_double(o, key, 0.0)),
        CsvKind::Positive => {
            let v = opt_int(o, key, 0);
            if v <= 0 { String::new() } else { v.to_string() }
        }
        CsvKind::Index => {
            let v = opt_long(o, key, -1);
            if v < 0 { String::new() } else { v.to_string() }
        }
    }
}

/// CSV text of a run-history array ([history_json] = `JSONArray.toString()`): [CSV_HEADER], then
/// one row per object entry in stored order (newest first). Each row is the 17 columns of
/// [CSV_COLUMNS] in header order, read by the same org.json readers and defaults as [entry_value]
/// (`opt_long`, `opt_int`, `opt_double`, `opt_string`). A not-measured value is an empty cell:
/// `loss`, `lossNext`, `top1Acc`, `evalNll`, `probeBeforeNll` and `probeAfterNll` below 0,
/// `probeTokens` 0 or less, `probeStartToken` below 0. Text cells are quoted per RFC 4180 when
/// needed ([csv_field]). Non-object entries are skipped (like the report rows); an invalid or
/// non-array text, or an array with no object entry, gives the header line only. The text ends
/// with a newline.
pub fn csv(history_json: &str) -> String {
    let mut out = String::from(CSV_HEADER);
    out.push('\n');
    let entries: Vec<Value> = match serde_json::from_str::<Value>(history_json) {
        Ok(Value::Array(a)) => a,
        _ => Vec::new(),
    };
    for v in &entries {
        let Value::Object(o) = v else { continue };
        for (i, &(_, key, kind)) in CSV_COLUMNS.iter().enumerate() {
            if i > 0 {
                out.push(',');
            }
            out.push_str(&csv_cell(o, key, kind));
        }
        out.push('\n');
    }
    out
}

#[cfg(test)]
mod tests {
    use super::*;

    fn entry(text: &str, t: i64) -> Map<String, Value> {
        match serde_json::from_str(&entry_json(text, t).unwrap()).unwrap() {
            Value::Object(m) => m,
            _ => unreachable!(),
        }
    }

    fn text<'a>(m: &'a Map<String, Value>, k: &str) -> &'a str {
        m.get(k).unwrap().as_str().unwrap()
    }

    fn int(m: &Map<String, Value>, k: &str) -> i64 {
        m.get(k).unwrap().as_i64().unwrap()
    }

    fn num(m: &Map<String, Value>, k: &str) -> f64 {
        m.get(k).unwrap().as_f64().unwrap()
    }

    fn list(text: &str) -> Vec<Value> {
        match serde_json::from_str(text).unwrap() {
            Value::Array(a) => a,
            _ => unreachable!(),
        }
    }

    #[test]
    fn entry_keeps_the_key_numbers_and_defaults() {
        let r = r#"{"status":"ready","finishedAt":1404,"budgetChunks":32,"startWeights":"checkpoint","resumedFrom":"proto_1225_110754","resumedTokens":512,"trainedTokens":512,"loss":18.719,"lossNext":12.041,"top1Acc":0.021,"tokensPerSec":2.39,"evalNll":12.344,"checkpoint":"proto_1225_140008","vocabLossMask":11262,"probeStartToken":1024,"probeTokens":128,"probeBeforeNll":9.282,"probeAfterNll":9.191}"#;
        let e = entry(r, 9999);
        assert_eq!(e.len(), 17);
        assert_eq!(int(&e, "probeStartToken"), 1024);
        assert_eq!(int(&e, "probeTokens"), 128);
        assert_eq!(num(&e, "probeBeforeNll"), 9.282);
        assert_eq!(num(&e, "probeAfterNll"), 9.191);
        assert_eq!(int(&e, "time"), 1404);
        assert_eq!(int(&e, "budgetChunks"), 32);
        assert_eq!(text(&e, "startWeights"), "checkpoint");
        assert_eq!(text(&e, "resumedFrom"), "proto_1225_110754");
        assert_eq!(int(&e, "resumedTokens"), 512);
        assert_eq!(int(&e, "trainedTokens"), 512);
        assert_eq!(num(&e, "loss"), 18.719);
        assert_eq!(num(&e, "lossNext"), 12.041);
        assert_eq!(num(&e, "top1Acc"), 0.021);
        assert_eq!(num(&e, "tokensPerSec"), 2.39);
        assert_eq!(num(&e, "evalNll"), 12.344);
        assert_eq!(int(&e, "vocabLossMask"), 11262);
        assert_eq!(text(&e, "checkpoint"), "proto_1225_140008");
        // Kotlin order before v1.49.8: time, budgetChunks, startWeights, resumedFrom, resumedTokens,
        // trainedTokens, loss, lossNext, top1Acc, tokensPerSec, evalNll, vocabLossMask, checkpoint.
        // The serde map writes the keys in alphabetical order.
        let json = entry_json(r, 9999).unwrap();
        assert!(json.starts_with(r#"{"budgetChunks":32,"checkpoint":"proto_1225_140008","evalNll":12.344,"#));
        let d = entry("{}", 1000);
        assert_eq!(d.len(), 17);
        assert_eq!(int(&d, "probeStartToken"), -1);
        assert_eq!(int(&d, "probeTokens"), 0);
        assert_eq!(num(&d, "probeBeforeNll"), -1.0);
        assert_eq!(num(&d, "probeAfterNll"), -1.0);
        assert_eq!(int(&d, "time"), 1000);
        assert_eq!(int(&d, "budgetChunks"), 0);
        assert_eq!(text(&d, "startWeights"), "");
        assert_eq!(text(&d, "resumedFrom"), "");
        assert_eq!(int(&d, "resumedTokens"), 0);
        assert_eq!(int(&d, "trainedTokens"), 0);
        assert_eq!(num(&d, "loss"), -1.0);
        assert_eq!(num(&d, "lossNext"), -1.0);
        assert_eq!(num(&d, "top1Acc"), -1.0);
        assert_eq!(num(&d, "tokensPerSec"), 0.0);
        assert_eq!(num(&d, "evalNll"), -1.0);
        assert_eq!(int(&d, "vocabLossMask"), 0);
        assert_eq!(text(&d, "checkpoint"), "");
        // An invalid text counts as an empty result.
        assert_eq!(entry("not json", 7), entry("{}", 7));
    }

    #[test]
    fn entry_fields_follow_org_json_coercion() {
        let r = r#"{"finishedAt":"77","budgetChunks":"128","resumedTokens":"512","trainedTokens":"1e3","loss":"18.7 ","lossNext":"04","top1Acc":true,"tokensPerSec":[1],"evalNll":{"a":1},"vocabLossMask":"11262","startWeights":5,"checkpoint":null,"probeStartToken":"1024","probeTokens":"128","probeBeforeNll":"9.282 ","probeAfterNll":"1e1"}"#;
        let e = entry(r, 1);
        assert_eq!(int(&e, "probeStartToken"), 1024); // numeric string
        assert_eq!(int(&e, "probeTokens"), 128);
        assert_eq!(num(&e, "probeBeforeNll"), 9.282); // trailing space: Double.valueOf trims it
        assert_eq!(num(&e, "probeAfterNll"), 10.0); // "1e1" through BigDecimal
        let p = entry(r#"{"probeStartToken":"x","probeTokens":true,"probeBeforeNll":[1],"probeAfterNll":{}}"#, 1);
        assert_eq!(int(&p, "probeStartToken"), -1); // not a number: default
        assert_eq!(int(&p, "probeTokens"), 0);
        assert_eq!(num(&p, "probeBeforeNll"), -1.0);
        assert_eq!(num(&p, "probeAfterNll"), -1.0);
        assert_eq!(int(&e, "time"), 77); // numeric string
        assert_eq!(int(&e, "budgetChunks"), 128);
        assert_eq!(int(&e, "resumedTokens"), 512);
        assert_eq!(int(&e, "trainedTokens"), 1000); // "1e3" through BigDecimal
        assert_eq!(num(&e, "loss"), 18.7); // trailing space: Double.valueOf trims it
        assert_eq!(num(&e, "lossNext"), -1.0); // "04" is not a number for org.json
        assert_eq!(num(&e, "top1Acc"), -1.0); // boolean
        assert_eq!(num(&e, "tokensPerSec"), 0.0); // array: fallback 0.0
        assert_eq!(num(&e, "evalNll"), -1.0); // object
        assert_eq!(int(&e, "vocabLossMask"), 11262);
        assert_eq!(text(&e, "startWeights"), "5"); // optString of a number
        assert_eq!(text(&e, "checkpoint"), ""); // null: empty
        // finishedAt that is not a number falls back to the caller's time, not to "time".
        assert_eq!(int(&entry(r#"{"finishedAt":"x","time":42}"#, 7), "time"), 7);
        assert_eq!(int(&entry(r#"{"finishedAt":1.9}"#, 7), "time"), 1);
        // Unknown fields are not copied into the entry.
        assert!(!entry(r#"{"status":"ready","samples":[1]}"#, 1).contains_key("status"));
    }

    #[test]
    fn non_finite_numbers_refuse_the_entry() {
        // org.json optDouble gives Infinity here and JSONObject.put throws.
        assert_eq!(entry_json(r#"{"loss":1e400}"#, 1), None);
        assert_eq!(entry_json(r#"{"loss":"1e400"}"#, 1), None);
        assert_eq!(entry_json(r#"{"loss":"-1e400"}"#, 1), None);
        assert_eq!(entry_json(r#"{"tokensPerSec":"1e2147483648"}"#, 1), None);
        // The probe doubles refuse the entry the same way (org.json optDouble/put).
        assert_eq!(entry_json(r#"{"probeBeforeNll":1e400}"#, 1), None);
        assert_eq!(entry_json(r#"{"probeAfterNll":"1e400"}"#, 1), None);
        // A string that only Java Double.valueOf overflows is a plain fallback, not a refusal.
        assert_eq!(num(&entry(r#"{"loss":"1e999999999999"}"#, 1), "loss"), -1.0);
        assert!(entry_json(r#"{"loss":"1e999999999999"}"#, 1).is_some());
    }

    #[test]
    fn append_keeps_thirty_two_newest_first() {
        let mut old = String::from("[");
        for i in 1..=33 {
            if i > 1 {
                old.push(',');
            }
            old.push_str(&format!(r#"{{"time":{},"budgetChunks":32,"trainedTokens":{}}}"#, i, i * 10));
        }
        old.push(']');
        let r = r#"{"status":"ready","finishedAt":99,"budgetChunks":32,"trainedTokens":512}"#;
        let out = list(&append_json(&old, r, 5000).unwrap());
        assert_eq!(out.len(), 32);
        let first = out[0].as_object().unwrap();
        assert_eq!(int(first, "time"), 99);
        assert_eq!(int(first, "trainedTokens"), 512);
        let times: Vec<i64> = out[1..].iter().map(|v| int(v.as_object().unwrap(), "time")).collect();
        assert_eq!(times, (1..=31).collect::<Vec<i64>>());
        assert_eq!(int(out[31].as_object().unwrap(), "trainedTokens"), 310);
        // Without finishedAt the caller's clock is the time.
        let now = list(&append_json("[]", r#"{"status":"ready","budgetChunks":128}"#, 7000).unwrap());
        assert_eq!(now.len(), 1);
        assert_eq!(int(now[0].as_object().unwrap(), "time"), 7000);
        assert_eq!(int(now[0].as_object().unwrap(), "budgetChunks"), 128);
        // An invalid or non-array old text counts as empty; non-object entries are kept as they are.
        assert_eq!(list(&append_json("not json", "{}", 5).unwrap()).len(), 1);
        assert_eq!(list(&append_json(r#"{"a":1}"#, "{}", 5).unwrap()).len(), 1);
        let mixed = list(&append_json(r#"[1,"x",null,{"time":2}]"#, "{}", 5).unwrap());
        assert_eq!(mixed.len(), 5);
        assert_eq!(mixed[1], Value::from(1));
        assert_eq!(mixed[2], Value::String("x".to_string()));
        assert_eq!(mixed[3], Value::Null);
        assert_eq!(int(mixed[4].as_object().unwrap(), "time"), 2);
        // A non-finite number refuses the whole append (org.json throws in historyEntry).
        assert_eq!(append_json("[]", r#"{"loss":1e400}"#, 5), None);
    }

    #[test]
    fn seed_needs_a_ready_result_and_uses_saved_times() {
        let seed = |t: &str| seed_json(t).map(|s| list(&s));
        let a = seed(r#"{"status":"ready","finishedAt":555,"budgetChunks":32,"trainedTokens":512,"loss":18.7,"checkpoint":"proto_x"}"#).unwrap();
        assert_eq!(a.len(), 1);
        assert_eq!(int(a[0].as_object().unwrap(), "time"), 555);
        assert_eq!(num(a[0].as_object().unwrap(), "loss"), 18.7);
        assert_eq!(text(a[0].as_object().unwrap(), "checkpoint"), "proto_x");
        // finishedAt missing: the saved time; neither: 0.
        assert_eq!(int(seed(r#"{"status":"ready","time":42}"#).unwrap()[0].as_object().unwrap(), "time"), 42);
        assert_eq!(int(seed(r#"{"status":"ready"}"#).unwrap()[0].as_object().unwrap(), "time"), 0);
        // finishedAt that is not a number falls back to the saved time.
        assert_eq!(int(seed(r#"{"status":"ready","finishedAt":"x","time":42}"#).unwrap()[0].as_object().unwrap(), "time"), 42);
        // Non-ready statuses, arrays, invalid text and non-finite numbers seed nothing.
        assert_eq!(seed(r#"{"status":"error","time":1}"#), None);
        assert_eq!(seed(r#"{"status":"running","time":1}"#), None);
        assert_eq!(seed(r#"{"status":"stopped","time":1}"#), None);
        assert_eq!(seed(r#"{"time":1}"#), None);
        assert_eq!(seed(r#"{"status":5,"time":1}"#), None); // optString(5) = "5", not "ready"
        assert_eq!(seed(r#"[{"status":"ready"}]"#), None);
        assert_eq!(seed("not json"), None);
        assert_eq!(seed(r#"{"status":"ready","loss":1e400}"#), None);
        assert_eq!(seed(r#"{"status":"READY"}"#), None); // case matters
    }

    /// One CSV row text from its 17 column cells.
    fn csv_row(fields: &[&str; 17]) -> String {
        fields.join(",")
    }

    #[test]
    fn csv_has_the_header_and_one_row_per_object_entry() {
        let full = r#"{"status":"ready","finishedAt":1404,"budgetChunks":32,"startWeights":"checkpoint","resumedFrom":"proto_1225_110754","resumedTokens":512,"trainedTokens":512,"loss":18.719,"lossNext":12.041,"top1Acc":0.021,"tokensPerSec":2.39,"evalNll":12.344,"vocabLossMask":11262,"checkpoint":"proto_1225_140008","probeBeforeNll":9.282,"probeAfterNll":9.191,"probeTokens":128,"probeStartToken":1024}"#;
        let old = append_json("[]", full, 0).unwrap();
        let mixed = append_json(&old, r#"{"status":"ready","budgetChunks":128}"#, 7000).unwrap();
        let text = csv(&mixed);
        assert!(text.ends_with('\n'));
        assert!(!text.ends_with("\n\n"));
        let lines: Vec<&str> = text.lines().collect();
        assert_eq!(lines.len(), 3);
        assert_eq!(lines[0], CSV_HEADER);
        assert_eq!(CSV_HEADER.split(',').count(), 17);
        // Newest first, like the stored array: the minimal entry leaves the unmeasured cells empty.
        assert_eq!(lines[1], csv_row(&["7000", "128", "", "", "0", "0", "", "", "", "0", "", "0", "", "", "", "", ""]));
        assert_eq!(lines[2], csv_row(&["1404", "32", "checkpoint", "proto_1225_110754", "512", "512", "18.719", "12.041", "0.021", "2.39", "12.344", "11262", "proto_1225_140008", "9.282", "9.191", "128", "1024"]));
        // Zero loss, top-1 and eval are measured values, not empty cells; probe tokens 0 / start -1 are empty.
        let zero = csv(r#"[{"time":1,"loss":0,"top1Acc":0,"evalNll":0,"probeTokens":0,"probeStartToken":-1}]"#);
        let zl: Vec<&str> = zero.lines().collect();
        assert_eq!(zl.len(), 2);
        assert_eq!(zl[1], csv_row(&["1", "0", "", "", "0", "0", "0", "", "0", "0", "0", "0", "", "", "", "", ""]));
        assert_eq!(zl[1].split(',').count(), 17);
    }

    #[test]
    fn csv_quotes_text_cells_with_commas_quotes_and_line_breaks() {
        assert_eq!(csv_field("plain"), "plain");
        assert_eq!(csv_field("a,b"), "\"a,b\"");
        assert_eq!(csv_field("a\"b"), "\"a\"\"b\"");
        assert_eq!(csv_field("a\nb"), "\"a\nb\"");
        assert_eq!(csv_field("a\rb"), "\"a\rb\"");
        let h = r#"[{"time":1,"resumedFrom":"a,b","checkpoint":"my \"run\", 1","loss":0,"top1Acc":0.5,"evalNll":0}]"#;
        let text = csv(h);
        let lines: Vec<&str> = text.lines().collect();
        assert_eq!(lines.len(), 2);
        assert_eq!(lines[1], csv_row(&["1", "0", "", "\"a,b\"", "0", "0", "0", "", "0.5", "0", "0", "0", "\"my \"\"run\"\", 1\"", "", "", "", ""]));
    }

    #[test]
    fn csv_skips_non_objects_and_reads_like_the_history_rows() {
        for t in ["not json", "{}", "[]", "[1,\"x\",null,[]]"] {
            assert_eq!(csv(t), format!("{}\n", CSV_HEADER));
        }
        let h = r#"[1,{"time":"55","loss":"12.5","lossNext":"x","top1Acc":true,"evalNll":0,"checkpoint":5,"probeTokens":64,"probeStartToken":"8"},null]"#;
        let text = csv(h);
        let lines: Vec<&str> = text.lines().collect();
        assert_eq!(lines.len(), 2);
        assert_eq!(lines[1], csv_row(&["55", "0", "", "", "0", "0", "12.5", "", "", "0", "0", "0", "5", "", "", "64", "8"]));
    }

    #[test]
    fn csv_columns_match_the_header_and_the_entry_fields() {
        // One schema list: the column names equal the header, and the keys are exactly the 17
        // fields of a history entry (no field left out, none extra).
        let names: Vec<&str> = CSV_COLUMNS.iter().map(|c| c.0).collect();
        assert_eq!(CSV_HEADER, names.join(","));
        assert_eq!(CSV_COLUMNS.len(), 17);
        let e = entry(r#"{"status":"ready","finishedAt":1404}"#, 0);
        let keys: std::collections::BTreeSet<&str> = e.keys().map(|s| s.as_str()).collect();
        let cols: std::collections::BTreeSet<&str> = CSV_COLUMNS.iter().map(|c| c.1).collect();
        assert_eq!(keys, cols);
        assert_eq!(keys.len(), 17);
    }
}
