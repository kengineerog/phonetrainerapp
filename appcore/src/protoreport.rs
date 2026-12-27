//! Report text helpers of the automatic prototype (Rust migration step 4l, v1.49.14).
//!
//! Replaces the pure JSON-to-text helpers of `PrototypeReport` that need no float formatting
//! or dates: `boundaryHit`, `startLine`, `sampleSummary`, `longSampleMeta`, `longSampleBlock`,
//! `manualLine`, `specSummary` and `checkRows`. `cardState`, `report`, `readyDetail`,
//! `otherDetail`, `stoppedDetail`, `previousLine`, `formatHistory`, `sampleRows`,
//! `longSampleRow` and `sampleMeta` stay in Kotlin.
//!
//! The input texts are `JSONObject.toString()` output from Kotlin, so they are strict JSON;
//! an invalid text counts as an empty object, like the empty `JSONObject()` the callers pass
//! when nothing is saved. Fields follow the org.json 20240303 readers of `jsonfields.rs`:
//! `optInt`, `optLong`, `optBool` (`"true"` / `"false"` strings ignore case) and `optString`
//! (null or missing gives the fallback). `optJSONArray` / `optJSONObject` give `None` when the
//! value is missing or of another JSON type. An array element that is not an object is skipped
//! where the replaced Kotlin used `optJSONObject(i)` and `continue`.
//!
//! One deliberate difference: `specSummary` skips a `components` element that is not an object
//! (the old Kotlin `getJSONObject(i)` threw `JSONException`); the engine never emits one.
//! Text formats: `specSummary` pads the component name to 16 UTF-16 code units on the right
//! (`%-16s`) and the grouped counts to 12 characters on the left (`%,12d`), like Java
//! `String.format(Locale.US, ...)`; grouped counts use `protoformat::group_long`.
//!
//! There are no Android or JNI types here.

use crate::jsonfields::{opt_bool, opt_int, opt_long, opt_string};
use crate::protoformat::group_long;
use serde_json::{Map, Value};

/// Smallest vocabulary id of a suggestion sample (Kotlin `AutoPrototype.SAMPLE_VOCAB_MIN`).
pub const SAMPLE_VOCAB_MIN: i32 = 16;
/// Default maximum token count of the longer automatic sample (`AutoPrototype.LONG_SAMPLE_TOKENS`).
pub const LONG_SAMPLE_TOKENS: i32 = 64;

/// A result text as a JSON object; an invalid text or another JSON value counts as empty.
fn object_of(text: &str) -> Map<String, Value> {
    match serde_json::from_str::<Value>(text) {
        Ok(Value::Object(m)) => m,
        _ => Map::new(),
    }
}

/// `optJSONArray(key)`: the array at `key`, or `None`.
fn array<'a>(o: &'a Map<String, Value>, key: &str) -> Option<&'a Vec<Value>> {
    o.get(key).and_then(|v| v.as_array())
}

/// `optJSONObject(key)`: the object at `key`, or `None`.
fn object<'a>(o: &'a Map<String, Value>, key: &str) -> Option<&'a Map<String, Value>> {
    o.get(key).and_then(|v| v.as_object())
}

/// Java `String.format("%-16s", s)`: [s] padded on the right with spaces to [width] UTF-16 code
/// units (longer strings are kept whole).
fn pad_right(s: &str, width: usize) -> String {
    let n = s.encode_utf16().count();
    let mut out = String::with_capacity(s.len() + width.saturating_sub(n));
    out.push_str(s);
    for _ in n..width {
        out.push(' ');
    }
    out
}

/// Java `%,12d` after grouping: the grouped decimal text padded on the left with spaces to
/// [width] characters (longer texts are kept whole).
fn pad_left(s: &str, width: usize) -> String {
    let n = s.chars().count();
    let mut out = String::with_capacity(s.len() + width.saturating_sub(n));
    for _ in n..width {
        out.push(' ');
    }
    out.push_str(s);
    out
}

/// `PrototypeReport.boundaryHit`: "ACL boundary hit after N tokens" for a step at or after 0,
/// else "ACL boundary hit: none".
pub fn boundary_hit(step: i32) -> String {
    if step >= 0 {
        format!("ACL boundary hit after {step} tokens")
    } else {
        "ACL boundary hit: none".to_string()
    }
}

/// `PrototypeReport.startLine`: the "how the run started" line of a saved result. `"fresh"` gives
/// the deterministic-start text; `"checkpoint"` gives "continued from <resumedFrom> (<grouped
/// resumedTokens> tokens trained before this run)"; any other or missing `startWeights`, and an
/// invalid text, give "".
pub fn start_line(result_json: &str) -> String {
    let o = object_of(result_json);
    match opt_string(o.get("startWeights"), "").as_str() {
        "fresh" => "fresh weights (same deterministic start every run)".to_string(),
        "checkpoint" => format!(
            "continued from {} ({} tokens trained before this run)",
            opt_string(o.get("resumedFrom"), ""),
            group_long(opt_long(&o, "resumedTokens", 0))
        ),
        _ => String::new(),
    }
}

/// `PrototypeReport.sampleSummary`: "N prompts · all ids inside mask [lo, hi): in/N · with
/// readable text: readable/N" over `sampleCandidates`. "" when `sampleCandidates` is missing or
/// not an array, when no object candidate exists, or when one object candidate has no `inMask`
/// field. `lo` = `optInt("sampleVocabMin", 16)`, `hi` = `optInt("sampleVocabMax", 0)`.
pub fn sample_summary(result_json: &str) -> String {
    let o = object_of(result_json);
    let Some(arr) = array(&o, "sampleCandidates") else {
        return String::new();
    };
    let mut in_mask = 0i32;
    let mut readable = 0i32;
    let mut n = 0i32;
    for v in arr {
        let Some(c) = v.as_object() else { continue };
        if !c.contains_key("inMask") {
            return String::new();
        }
        n += 1;
        if opt_bool(c, "inMask", false) {
            in_mask += 1;
        }
        if opt_int(c, "readable", 0) > 0 {
            readable += 1;
        }
    }
    if n == 0 {
        return String::new();
    }
    let lo = opt_int(&o, "sampleVocabMin", SAMPLE_VOCAB_MIN);
    let hi = opt_int(&o, "sampleVocabMax", 0);
    format!("{n} prompts · all ids inside mask [{lo}, {hi}): {in_mask}/{n} · with readable text: {readable}/{n}")
}

/// Meta line of one sample object: tokens, mask range, inside/outside, readable chars,
/// boundary stop and the boundary-hit text; defaults `tokens` 0, `maskMin` 16, `maskMax` 0,
/// `inMask` false, `readable` 0, `stoppedByBoundary` false, `firstBoundaryStep` -1.
fn long_sample_meta_map(c: &Map<String, Value>) -> String {
    format!(
        "{} tokens · mask [{}, {}): {} · readable chars: {} · stopped by boundary: {} · {}",
        opt_int(c, "tokens", 0),
        opt_int(c, "maskMin", SAMPLE_VOCAB_MIN),
        opt_int(c, "maskMax", 0),
        if opt_bool(c, "inMask", false) { "all ids inside" } else { "ids outside" },
        opt_int(c, "readable", 0),
        opt_bool(c, "stoppedByBoundary", false),
        boundary_hit(opt_int(c, "firstBoundaryStep", -1))
    )
}

/// `PrototypeReport.longSampleMeta`: the meta line of a `longSample` object; an invalid text
/// counts as an empty object.
pub fn long_sample_meta(sample_json: &str) -> String {
    long_sample_meta_map(&object_of(sample_json))
}

/// `PrototypeReport.longSampleBlock`: report block of the longer automatic sample, or "" when
/// the result has none (`longSample` missing, not an object, empty, or with `tokens` <= 0 and
/// no `text`). The header prints `optInt("longSampleMax", 64)`; prompt and text escape a line
/// feed as `\n` (two characters), like Kotlin `replace("\n", "\\n")`.
pub fn long_sample_block(result_json: &str) -> String {
    let o = object_of(result_json);
    let Some(c) = object(&o, "longSample") else {
        return String::new();
    };
    if c.is_empty() || (opt_int(c, "tokens", 0) <= 0 && opt_string(c.get("text"), "").is_empty()) {
        return String::new();
    }
    let max = opt_int(&o, "longSampleMax", LONG_SAMPLE_TOKENS);
    let mut out = String::new();
    out.push_str(&format!("\nLONG SAMPLE (ACL boundary stop off, up to {max} tokens)\n"));
    out.push_str(&format!("prompt: \"{}\"\n", opt_string(c.get("prompt"), "").replace('\n', "\\n")));
    out.push_str(&format!("text: \"{}\"\n", opt_string(c.get("text"), "").replace('\n', "\\n")));
    out.push_str(&long_sample_meta_map(c));
    out.push('\n');
    out
}

/// `PrototypeReport.manualLine`: report text of the last manual check. The prompt and text
/// escape a line feed as `\n`; the session text is printed as is. `stopAtBoundary` is printed
/// only when the field is present (fallback true), `firstBoundaryStep` only when present
/// (fallback -1).
pub fn manual_line(manual_json: &str) -> String {
    let o = object_of(manual_json);
    let mut out = String::new();
    out.push_str(&format!(
        "prompt: \"{}\" · session: {}\n",
        opt_string(o.get("prompt"), "").replace('\n', "\\n"),
        opt_string(o.get("session"), "")
    ));
    out.push_str(&format!(
        "text: \"{}\" · {} tokens · readable {} · all ids inside {} · stopped by boundary {}",
        opt_string(o.get("text"), "").replace('\n', "\\n"),
        opt_int(&o, "tokens", 0),
        opt_int(&o, "readable", 0),
        opt_bool(&o, "inMask", false),
        opt_bool(&o, "stoppedByBoundary", false)
    ));
    if o.contains_key("stopAtBoundary") {
        out.push_str(" · boundary stop ");
        out.push_str(if opt_bool(&o, "stopAtBoundary", true) { "on" } else { "off" });
    }
    if o.contains_key("firstBoundaryStep") {
        out.push_str(&format!(" · {}", boundary_hit(opt_int(&o, "firstBoundaryStep", -1))));
    }
    out
}

/// `PrototypeReport.specSummary`: one line per `components` element
/// ("<name padded to 16> <actual grouped to 12> / <target grouped to 12>  ok|MISMATCH"), then
/// "vocab V · hidden H · heads N×D". A non-object element is skipped (see the module docs);
/// an invalid text counts as an empty spec.
pub fn spec_summary(spec_json: &str) -> String {
    let o = object_of(spec_json);
    let mut out = String::new();
    if let Some(comps) = array(&o, "components") {
        for v in comps {
            let Some(c) = v.as_object() else { continue };
            let actual = opt_long(c, "actual", 0);
            let target = opt_long(c, "target", 0);
            out.push_str(&format!(
                "{} {} / {}  {}\n",
                pad_right(&opt_string(c.get("name"), ""), 16),
                pad_left(&group_long(actual), 12),
                pad_left(&group_long(target), 12),
                if actual == target { "ok" } else { "MISMATCH" }
            ));
        }
    }
    out.push_str(&format!(
        "vocab {} · hidden {} · heads {}×{}",
        opt_int(&o, "vocab", 0),
        opt_int(&o, "hidden", 0),
        opt_int(&o, "heads", 0),
        opt_int(&o, "headDim", 0)
    ));
    out
}

/// One automatic check result (`PrototypeReport.CheckRow`).
#[derive(Clone, Debug, PartialEq, Eq)]
pub struct CheckRow {
    pub name: String,
    pub ok: bool,
    pub detail: String,
}

/// `PrototypeReport.checkRows`: the objects of the `checks` array as name / ok / detail rows;
/// non-object elements are skipped, a missing or non-array `checks` gives no rows.
pub fn check_rows(result_json: &str) -> Vec<CheckRow> {
    let o = object_of(result_json);
    let Some(arr) = array(&o, "checks") else {
        return Vec::new();
    };
    let mut out = Vec::new();
    for v in arr {
        let Some(c) = v.as_object() else { continue };
        out.push(CheckRow {
            name: opt_string(c.get("name"), ""),
            ok: opt_bool(c, "ok", false),
            detail: opt_string(c.get("detail"), ""),
        });
    }
    out
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn boundary_hit_and_start_line_follow_the_replaced_kotlin_rules() {
        assert_eq!(boundary_hit(6), "ACL boundary hit after 6 tokens");
        assert_eq!(boundary_hit(0), "ACL boundary hit after 0 tokens");
        assert_eq!(boundary_hit(-1), "ACL boundary hit: none");
        assert_eq!(boundary_hit(i32::MIN), "ACL boundary hit: none");
        assert_eq!(boundary_hit(i32::MAX), "ACL boundary hit after 2147483647 tokens");
        assert_eq!(start_line(r#"{"startWeights":"fresh"}"#), "fresh weights (same deterministic start every run)");
        assert_eq!(
            start_line(r#"{"startWeights":"checkpoint","resumedFrom":"proto_1225_110754","resumedTokens":512}"#),
            "continued from proto_1225_110754 (512 tokens trained before this run)"
        );
        // optString / optLong coercions: missing fields, numbers as strings, grouping, extremes.
        assert_eq!(start_line(r#"{"startWeights":"checkpoint"}"#), "continued from  (0 tokens trained before this run)");
        assert_eq!(
            start_line(r#"{"startWeights":"checkpoint","resumedFrom":7,"resumedTokens":"1234567"}"#),
            "continued from 7 (1,234,567 tokens trained before this run)"
        );
        assert_eq!(
            start_line(r#"{"startWeights":"checkpoint","resumedFrom":"p","resumedTokens":-9223372036854775808}"#),
            "continued from p (-9,223,372,036,854,775,808 tokens trained before this run)"
        );
        assert_eq!(
            start_line(r#"{"startWeights":"checkpoint","resumedFrom":null,"resumedTokens":1e3}"#),
            "continued from  (1,000 tokens trained before this run)"
        );
        assert_eq!(
            start_line(r#"{"startWeights":"checkpoint","resumedFrom":"p","resumedTokens":"04"}"#),
            "continued from p (0 tokens trained before this run)"
        );
        // Other or missing startWeights, non-object and invalid texts give "".
        for t in [r#"{"startWeights":"FRESH"}"#, r#"{"startWeights":null}"#, r#"{"startWeights":5}"#,
                  r#"{}"#, r#"[]"#, "not json", r#"{"status":"ready"}"#] {
            assert_eq!(start_line(t), "", "{t}");
        }
    }

    #[test]
    fn sample_summary_counts_masks_and_readable_text() {
        let r = r#"{"sampleVocabMin":16,"sampleVocabMax":11262,"sampleCandidates":[{"inMask":true,"readable":12},{"inMask":true,"readable":0}]}"#;
        assert_eq!(sample_summary(r), "2 prompts · all ids inside mask [16, 11262): 2/2 · with readable text: 1/2");
        // Defaults [16, 0); string and number coercion; non-object elements are skipped.
        let r = r#"{"sampleCandidates":[{"inMask":false,"readable":"3"},7,"x",{"inMask":"TRUE"},{"inMask":1,"readable":2},{"inMask":null,"readable":-5}]}"#;
        assert_eq!(sample_summary(r), "4 prompts · all ids inside mask [16, 0): 1/4 · with readable text: 2/4");
        // optInt of the range: plain numbers, strings, decimals and non-numbers.
        let r = r#"{"sampleVocabMin":"32","sampleVocabMax":-3,"sampleCandidates":[{"inMask":true,"readable":1}]}"#;
        assert_eq!(sample_summary(r), "1 prompts · all ids inside mask [32, -3): 1/1 · with readable text: 1/1");
        let r = r#"{"sampleVocabMin":"04","sampleVocabMax":1.9,"sampleCandidates":[{"inMask":true}]}"#;
        assert_eq!(sample_summary(r), "1 prompts · all ids inside mask [16, 1): 1/1 · with readable text: 0/1");
        // No array, an empty array, only non-objects, or a candidate without inMask: "".
        for t in [r#"{}"#, r#"{"sampleCandidates":[]}"#, r#"{"sampleCandidates":null}"#, r#"{"sampleCandidates":{}}"#,
                  r#"{"sampleCandidates":[1,"x",null,[{"inMask":true}]]}"#,
                  r#"{"sampleCandidates":[{"inMask":true},{"tokens":1}]}"#, r#"{"sampleCandidates":[{"inMask":true},7,{"tokens":1}]}"#,
                  "not json"] {
            assert_eq!(sample_summary(t), "", "{t}");
        }
    }

    #[test]
    fn long_sample_meta_and_block_follow_the_replaced_kotlin_rules() {
        let c = r#"{"prompt":"The ","text":"First Citizen:\nBefore we proceed","tokens":64,"maskMin":16,"maskMax":11262,"inMask":true,"readable":33,"stoppedByBoundary":false,"firstBoundaryStep":4}"#;
        assert_eq!(
            long_sample_meta(c),
            "64 tokens · mask [16, 11262): all ids inside · readable chars: 33 · stopped by boundary: false · ACL boundary hit after 4 tokens"
        );
        let r = format!(r#"{{"longSample":{c},"longSampleMax":64}}"#);
        assert_eq!(
            long_sample_block(&r),
            "\nLONG SAMPLE (ACL boundary stop off, up to 64 tokens)\nprompt: \"The \"\ntext: \"First Citizen:\\nBefore we proceed\"\n64 tokens · mask [16, 11262): all ids inside · readable chars: 33 · stopped by boundary: false · ACL boundary hit after 4 tokens\n"
        );
        // Meta defaults: empty object or invalid text.
        let d = "0 tokens · mask [16, 0): ids outside · readable chars: 0 · stopped by boundary: false · ACL boundary hit: none";
        assert_eq!(long_sample_meta("{}"), d);
        assert_eq!(long_sample_meta("not json"), d);
        assert_eq!(
            long_sample_meta(r#"{"tokens":5,"inMask":"TRUE","firstBoundaryStep":0,"readable":"9"}"#),
            "5 tokens · mask [16, 0): all ids inside · readable chars: 9 · stopped by boundary: false · ACL boundary hit after 0 tokens"
        );
        // No usable longSample: missing, null, array, empty object, tokens 0 with empty text.
        for t in [r#"{}"#, r#"{"longSample":null}"#, r#"{"longSample":[]}"#, r#"{"longSample":{}}"#,
                  r#"{"longSample":{"tokens":0,"text":""}}"#, r#"{"longSample":{"tokens":-3}}"#, "not json"] {
            assert_eq!(long_sample_block(t), "", "{t}");
        }
        // tokens 0 with text, or a positive count, still print; the max falls back to 64.
        assert!(long_sample_block(r#"{"longSample":{"tokens":0,"text":"x"}}"#).starts_with("\nLONG SAMPLE (ACL boundary stop off, up to 64 tokens)\n"));
        assert!(long_sample_block(r#"{"longSample":{"tokens":1},"longSampleMax":128}"#).starts_with("\nLONG SAMPLE (ACL boundary stop off, up to 128 tokens)\n"));
        assert!(long_sample_block(r#"{"longSample":{"tokens":1},"longSampleMax":"7"}"#).starts_with("\nLONG SAMPLE (ACL boundary stop off, up to 7 tokens)\n"));
        assert!(long_sample_block(r#"{"longSample":{"tokens":1},"longSampleMax":"x"}"#).starts_with("\nLONG SAMPLE (ACL boundary stop off, up to 64 tokens)\n"));
        // A line feed in the prompt escapes; a carriage return stays.
        let b = long_sample_block(r#"{"longSample":{"tokens":2,"prompt":"a\nb\rc","text":"t\n\nu"}}"#);
        assert!(b.contains("\nprompt: \"a\\nb\rc\"\n"));
        assert!(b.contains("\ntext: \"t\\n\\nu\"\n"));
    }

    #[test]
    fn spec_summary_formats_components_and_shape() {
        let line = |name: &str, a: &str, b: &str, s: &str| format!("{name:<16} {a:>12} / {b:>12}  {s}");
        let spec = r#"{"vocab":11262,"hidden":512,"heads":8,"headDim":64,"components":[{"name":"total","actual":256000000,"target":256000000},{"name":"engram","actual":64000000,"target":64000000},{"name":"weights","actual":1,"target":2}]}"#;
        let text = spec_summary(spec);
        let lines: Vec<&str> = text.split('\n').collect();
        assert_eq!(lines.len(), 4);
        assert_eq!(lines[0], line("total", "256,000,000", "256,000,000", "ok"));
        assert_eq!(lines[1], line("engram", "64,000,000", "64,000,000", "ok"));
        assert_eq!(lines[2], line("weights", "1", "2", "MISMATCH"));
        assert_eq!(lines[3], "vocab 11262 · hidden 512 · heads 8×64");
        // optLong coercions: negative, strings, decimals, numbers wider than the 12-char field.
        let spec = r#"{"components":[{"name":"neg","actual":-1234,"target":"1234567"},{"name":"big","actual":9223372036854775807,"target":1e30},{"name":"dec","actual":1.9,"target":"04"}]}"#;
        let lines: Vec<String> = spec_summary(spec).split('\n').map(|s| s.to_string()).collect();
        assert_eq!(lines[0], line("neg", "-1,234", "1,234,567", "MISMATCH"));
        assert_eq!(lines[1], line("big", "9,223,372,036,854,775,807", "5,076,944,270,305,263,616", "MISMATCH"));
        assert_eq!(lines[2], line("dec", "1", "0", "MISMATCH"));
        assert_eq!(lines[3], "vocab 0 · hidden 0 · heads 0×0");
        // Names: longer than 16 stay whole, missing or numeric names follow optString, and the
        // width counts UTF-16 code units like Java Formatter (an emoji is two units).
        let spec = r#"{"components":[{"name":"a_very_long_component_name","actual":0,"target":0},{"actual":1,"target":0},{"name":5,"actual":0,"target":0},{"name":"😀","actual":0,"target":0}]}"#;
        let lines: Vec<String> = spec_summary(spec).split('\n').map(|s| s.to_string()).collect();
        assert_eq!(lines[0], format!("{:<16} {:>12} / {:>12}  ok", "a_very_long_component_name", "0", "0"));
        assert_eq!(lines[1], line("", "1", "0", "MISMATCH"));
        assert_eq!(lines[2], line("5", "0", "0", "ok"));
        assert_eq!(lines[3], format!("😀{} {:>12} / {:>12}  ok", " ".repeat(14), "0", "0"));
        // Shape line only: missing, non-array or empty components; optInt coercion of the shape.
        assert_eq!(spec_summary("{}"), "vocab 0 · hidden 0 · heads 0×0");
        assert_eq!(spec_summary("not json"), "vocab 0 · hidden 0 · heads 0×0");
        assert_eq!(spec_summary(r#"{"components":{"a":1}}"#), "vocab 0 · hidden 0 · heads 0×0");
        assert_eq!(spec_summary(r#"{"vocab":"11262","hidden":1.9,"heads":1e2,"headDim":"x"}"#), "vocab 11262 · hidden 1 · heads 100×0");
        // A non-object component is skipped (the old Kotlin getJSONObject(i) threw).
        let text = spec_summary(r#"{"components":[1,{"name":"x","actual":1,"target":1},null,[]]}"#);
        assert_eq!(text, format!("{}\nvocab 0 · hidden 0 · heads 0×0", line("x", "1", "1", "ok")));
    }

    #[test]
    fn manual_line_keeps_the_old_format_and_adds_boundary_stop_fields() {
        let old = r#"{"ok":true,"prompt":"The ","session":"loaded checkpoint proto_x","text":"MIRAN","tokens":3,"readable":5,"inMask":true,"stoppedByBoundary":true}"#;
        assert_eq!(
            manual_line(old),
            "prompt: \"The \" · session: loaded checkpoint proto_x\ntext: \"MIRAN\" · 3 tokens · readable 5 · all ids inside true · stopped by boundary true"
        );
        // A line feed escapes in the prompt and text only; the session text keeps it.
        let off = r#"{"prompt":"The\nA","session":"s\nx","text":"T\nB","tokens":64,"readable":"5","inMask":"TRUE","stoppedByBoundary":false,"stopAtBoundary":false,"firstBoundaryStep":6}"#;
        assert_eq!(
            manual_line(off),
            "prompt: \"The\\nA\" · session: s\nx\ntext: \"T\\nB\" · 64 tokens · readable 5 · all ids inside true · stopped by boundary false · boundary stop off · ACL boundary hit after 6 tokens"
        );
        // Both optional fields present with defaults: boundary stop on, no boundary hit.
        assert_eq!(
            manual_line(r#"{"stopAtBoundary":true,"firstBoundaryStep":-1}"#),
            "prompt: \"\" · session: \ntext: \"\" · 0 tokens · readable 0 · all ids inside false · stopped by boundary false · boundary stop on · ACL boundary hit: none"
        );
        // Present null values still print: optBoolean(null, true) is true, optInt(null, -1) is -1.
        assert_eq!(
            manual_line(r#"{"stopAtBoundary":null,"firstBoundaryStep":null}"#),
            "prompt: \"\" · session: \ntext: \"\" · 0 tokens · readable 0 · all ids inside false · stopped by boundary false · boundary stop on · ACL boundary hit: none"
        );
        assert!(manual_line(r#"{"stopAtBoundary":"false"}"#).ends_with(" · boundary stop off"));
        assert!(manual_line(r#"{"firstBoundaryStep":0}"#).ends_with(" · ACL boundary hit after 0 tokens"));
        assert_eq!(manual_line("not json"), manual_line("{}"));
    }

    #[test]
    fn check_rows_read_name_ok_and_detail() {
        let r = r#"{"checks":[{"name":"training","ok":true,"detail":"32 / 32 chunks"},{"name":"unseen","ok":false,"detail":"n/a"},7,{"name":"x","ok":"TRUE"},{"detail":5},{"name":null,"ok":1,"detail":null}]}"#;
        let rows = check_rows(r);
        assert_eq!(rows.len(), 5);
        let row = |i: usize| (rows[i].name.as_str(), rows[i].ok, rows[i].detail.as_str());
        assert_eq!(row(0), ("training", true, "32 / 32 chunks"));
        assert_eq!(row(1), ("unseen", false, "n/a"));
        assert_eq!(row(2), ("x", true, ""));
        assert_eq!(row(3), ("", false, "5"));
        assert_eq!(row(4), ("", false, ""));
        for t in ["{}", r#"{"checks":null}"#, r#"{"checks":{}}"#, r#"{"checks":[1,"x",null,[]]}"#, "not json"] {
            assert!(check_rows(t).is_empty(), "{t}");
        }
    }
}
