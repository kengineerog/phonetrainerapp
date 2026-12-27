//! Saved screen-form JSON (Rust migration step 3d, v1.40.0; audit fixes v1.40.1).
//!
//! Replaces the `org.json` code of five Kotlin form objects; each keeps its data class,
//! constants, spinner helpers and prefs glue:
//! - `DatasetsForm` (prefs key `datasets_form_json`): query, dataset id and selected file paths.
//! - `TrainingForm` (prefs key `train_form_json`): saved form JSON and the engine config JSON
//!   of `Apply config` / `Start training` (`chunkTokens`, `maxChunks`, `fixedCycles`,
//!   `checkpointEvery`, the eight raw switches, and the engine keys with the gating rules
//!   `engramNgramEnabled = engram && ngram`, `engramAssocEnabled = engram && ngram && assoc`).
//! - `TrainingExtras` (prefs key `train_extras_json`): token stream key, prompt, scope, domain
//!   and generation length.
//! - `VocabularyForm` (prefs key `vocab_form_json`): raw source key and sample-budget index.
//! - `ExperimentForm` (prefs key `exp_form_json`): experiment id, chunks, chunk tokens and the
//!   two token-file keys.
//!
//! Every form has the rules of the replaced Kotlin code: clamp (trim and cut strings with the
//! Kotlin `trim()` set and UTF-16 units, de-duplicate and bound lists, keep values inside the
//! offered choices), `from_json` (a missing, invalid or out-of-range field keeps its default),
//! `to_json` (clamps first). Keys are written in alphabetical order by the serde map; readers
//! use names.
//!
//! JSON field readers follow org.json 20240303 as the old Kotlin code used it:
//! - `str_field`: a JSON string only (else ""), trimmed and cut.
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
//! - `opt_bool` (`optBoolean`): a JSON boolean, or the strings `"true"` / `"false"` ignoring
//!   case (other strings, numbers, null give the fallback).
//! `JSONObject(json)` throws on a non-object body (`null`, arrays, broken text), so every
//! `from_json` returns the defaults there. Deliberate differences, like steps 3a-3c: serde_json
//! is strict on malformed JSON (no single quotes, trailing commas or trailing text), and an
//! object with a duplicate key keeps the last value here while org.json 20240303 throws (the
//! old code gave the defaults). No form the app writes has duplicate keys. There are no
//! Android or JNI types here.

use crate::hf::{take_utf16, trim_kotlin};
use serde_json::{Map, Value};

pub const DATASETS_MAX_QUERY_LEN: usize = 200;
pub const DATASETS_MAX_ID_LEN: usize = 200;
pub const DATASETS_MAX_PATH_LEN: usize = 512;
pub const DATASETS_MAX_SELECTED: usize = 200;

pub const OPTIMIZERS: [&str; 3] = ["diode", "pbf", "sgdat"];
pub const CHUNK_TOKENS: [i32; 6] = [8, 16, 24, 32, 48, 64];
pub const CYCLES: [i32; 4] = [1, 2, 3, 4];
pub const CKPT_EVERY: [i32; 5] = [1, 2, 4, 8, 0];
pub const TRAIN_DEFAULT_OPTIMIZER: &str = "diode";
pub const TRAIN_DEFAULT_CHUNK_TOKENS: i32 = 16;
pub const TRAIN_DEFAULT_MAX_CHUNKS: i32 = 4;
pub const TRAIN_DEFAULT_CYCLES: i32 = 2;
pub const TRAIN_DEFAULT_CKPT_EVERY: i32 = 2;
pub const TRAIN_MAX_CHUNKS_LIMIT: i32 = 1_000_000;

pub const EXTRAS_MAX_KEY_LEN: usize = 1024;
pub const EXTRAS_MAX_PROMPT_LEN: usize = 2048;
pub const EXTRAS_SCOPE_COUNT: i32 = 6;
pub const EXTRAS_DOMAIN_COUNT: i32 = 2;
pub const EXTRAS_DEFAULT_GEN_MAX: i32 = 8;
pub const EXTRAS_GEN_MAX_LIMIT: i32 = 64;
pub const EXTRAS_DEFAULT_PROMPT: &str = "The quick brown fox";

pub const VOCAB_MAX_KEY_LEN: usize = 1024;
pub const VOCAB_SAMPLE_COUNT: i32 = 4;
pub const VOCAB_DEFAULT_SAMPLE_INDEX: i32 = 1;

pub const EXP_MAX_KEY_LEN: usize = 1024;
/// Ids of `ExperimentDefs.DEFS` (1..13); `ExperimentFormTest.storedIdsMatchTheCatalog` fails
/// if the Kotlin catalogue and this list drift apart.
pub const EXPERIMENT_IDS: [i32; 13] = [1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13];
pub const EXP_DEFAULT_ID: i32 = 1;
pub const EXP_DEFAULT_CHUNKS: i32 = 4;
pub const EXP_MAX_CHUNKS: i32 = 256;
pub const EXP_CHUNK_TOKENS: [i32; 4] = [8, 16, 24, 32];
pub const EXP_DEFAULT_CHUNK_TOKENS: i32 = 16;

/// Kotlin `trim().take(max)`: the Kotlin `trim()` whitespace set, cut to `max` UTF-16 units
/// (a cut surrogate pair ends in U+FFFD).
fn cut(s: &str, max: usize) -> String {
    take_utf16(trim_kotlin(s), max)
}

/// `PrefsJson.str`: a JSON string only, trimmed and cut to `max`; "" for anything else.
fn str_field(o: &Map<String, Value>, key: &str, max: usize) -> String {
    match o.get(key) {
        Some(Value::String(s)) => cut(s, max),
        _ => String::new(),
    }
}

/// Decimal text to the low `bits` bits (32 or 64) of its integer value, like org.json 20240303
/// `BigDecimal.intValue()` / `longValue()`: `"-3"` → -3, `"16.9"` → 16, `"5."` → 5,
/// `"4.e1"` → 40, `"1e2"` → 100, `"5000000000"` → 705032704 (32 bits),
/// `"1e30"` → 1073741824 (32 bits) / 5076944270305263616 (64 bits), `"1e32"` → 0 (32 bits),
/// `"1e64"` → 0 (64 bits); `"+5"`, `" 16"`, `"0x10"`, `"NaN"`, `".4"`, `"4.e"` and other
/// text → `None`. A positive exponent of `bits` or more gives 0 low bits (10^bits has 2^bits as
/// a factor). `string_value` adds org.json's string-to-number gate: a plain integer string (no
/// `.`, `e`, `E`, not `"-0"`) must be `-?(0|[1-9][0-9]*)`, so `"04"`, `"00"` and `"-04"` give
/// `None`. When the decimal scale (`frac - exp`) does not fit an `i32`, org.json's `BigDecimal`
/// constructor fails and it retries `Double.valueOf`: a non-zero value with a huge positive
/// exponent becomes Infinity and gives `None` (`"1e3000000000"`), a huge negative exponent
/// underflows to 0 (`"1e-3000000000"`, `"1e-99999999999999999999"`), and a zero mantissa stays
/// 0. The result is signed in 64 bits; `opt_int` keeps its low 32 bits.
fn decimal_low_ex(text: &str, string_value: bool, bits: u32) -> Option<i64> {
    let mask: u64 = if bits >= 64 { u64::MAX } else { (1u64 << bits) - 1 };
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
    // Low `bits` bits of the digit sequence, wrapping like BigDecimal.intValue()/longValue().
    let low = |d: &[u8]| -> u64 {
        let mut v: u64 = 0;
        for b in d {
            v = v.wrapping_mul(10).wrapping_add((b - b'0') as u64) & mask;
        }
        v
    };
    let signed = |v: u64| -> i64 { if neg { (v as i64).wrapping_neg() } else { v as i64 } };
    if shift >= 0 {
        if shift >= bits as i64 {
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
        Some(Value::Number(n)) => decimal_low_ex(n.as_str(), false, 32).map(|v| v as i32).unwrap_or(fallback),
        Some(Value::String(s)) => decimal_low_ex(s, true, 32).map(|v| v as i32).unwrap_or(fallback),
        _ => fallback,
    }
}

/// `JSONObject.optLong(key, fallback)` of org.json 20240303 (the same rules as `opt_int` in 64
/// bits: `16.9` → 16, `"16"` → 16, `"04"` and `" 16 "` → fallback, `5000000000` → 5000000000,
/// `9223372036854775808` → -9223372036854775808, `1e30` → 5076944270305263616, `1e64` → 0,
/// `1e400` → 0).
pub(crate) fn opt_long(o: &Map<String, Value>, key: &str, fallback: i64) -> i64 {
    match o.get(key) {
        Some(Value::Number(n)) => decimal_low_ex(n.as_str(), false, 64).unwrap_or(fallback),
        Some(Value::String(s)) => decimal_low_ex(s, true, 64).unwrap_or(fallback),
        _ => fallback,
    }
}

/// `JSONObject.optBoolean(key, fallback)` of org.json 20240303: a boolean, or the strings
/// `"true"` / `"false"` ignoring case; everything else gives the fallback.
fn opt_bool(o: &Map<String, Value>, key: &str, fallback: bool) -> bool {
    match o.get(key) {
        Some(Value::Bool(b)) => *b,
        Some(Value::String(s)) if s.eq_ignore_ascii_case("true") => true,
        Some(Value::String(s)) if s.eq_ignore_ascii_case("false") => false,
        _ => fallback,
    }
}

fn parse_object(json: &str) -> Option<Map<String, Value>> {
    match serde_json::from_str::<Value>(json) {
        Ok(Value::Object(m)) => Some(m),
        _ => None,
    }
}

// ============================================================ DatasetsForm

/// Saved Datasets-tab inputs: search query, inspected dataset id, selected file paths.
#[derive(Clone, Debug, PartialEq, Eq)]
pub struct DatasetsForm {
    pub query: String,
    pub dataset_id: String,
    pub selected: Vec<String>,
}

impl Default for DatasetsForm {
    fn default() -> Self {
        DatasetsForm { query: String::new(), dataset_id: String::new(), selected: Vec::new() }
    }
}

/// Trim and bound the fields; the selection is trimmed, cut, de-duplicated in order, at most
/// 200 paths.
pub fn datasets_form_clamped(f: &DatasetsForm) -> DatasetsForm {
    let mut selected: Vec<String> = Vec::new();
    for p in &f.selected {
        let p = cut(p, DATASETS_MAX_PATH_LEN);
        if p.is_empty() || selected.iter().any(|x| x == &p) {
            continue;
        }
        selected.push(p);
        if selected.len() == DATASETS_MAX_SELECTED {
            break;
        }
    }
    DatasetsForm {
        query: cut(&f.query, DATASETS_MAX_QUERY_LEN),
        dataset_id: cut(&f.dataset_id, DATASETS_MAX_ID_LEN),
        selected,
    }
}

/// Stored form JSON (`query`, `datasetId`, `selected`); missing or invalid fields keep their
/// defaults, a non-string path is dropped.
pub fn datasets_form_from_json(json: &str) -> DatasetsForm {
    let o = match parse_object(json) {
        Some(o) => o,
        None => return DatasetsForm::default(),
    };
    let query = str_field(&o, "query", DATASETS_MAX_QUERY_LEN);
    let dataset_id = str_field(&o, "datasetId", DATASETS_MAX_ID_LEN);
    let mut selected = Vec::new();
    if let Some(Value::Array(arr)) = o.get("selected") {
        for v in arr {
            if let Value::String(s) = v {
                selected.push(s.clone());
            }
        }
    }
    datasets_form_clamped(&DatasetsForm { query, dataset_id, selected })
}

/// Stored JSON text of the clamped form.
pub fn datasets_form_to_json(f: &DatasetsForm) -> String {
    let c = datasets_form_clamped(f);
    let mut m = Map::new();
    m.insert("query".to_string(), Value::String(c.query));
    m.insert("datasetId".to_string(), Value::String(c.dataset_id));
    m.insert(
        "selected".to_string(),
        Value::Array(c.selected.into_iter().map(Value::String).collect()),
    );
    Value::Object(m).to_string()
}

/// JNI form: query, datasetId, then the selected paths.
pub fn datasets_form_fields(f: &DatasetsForm) -> Vec<String> {
    let mut out = Vec::with_capacity(2 + f.selected.len());
    out.push(f.query.clone());
    out.push(f.dataset_id.clone());
    out.extend(f.selected.iter().cloned());
    out
}

/// Builds a clamped form from the flat JNI fields (missing fields are defaults).
pub fn datasets_form_from_fields(fields: &[String]) -> DatasetsForm {
    let query = fields.first().cloned().unwrap_or_default();
    let dataset_id = fields.get(1).cloned().unwrap_or_default();
    let selected = if fields.len() > 2 { fields[2..].to_vec() } else { Vec::new() };
    datasets_form_clamped(&DatasetsForm { query, dataset_id, selected })
}

// ============================================================ TrainingForm

/// Training-tab Configuration form: domain values and the eight raw switches.
#[derive(Clone, Debug, PartialEq, Eq)]
pub struct TrainingForm {
    pub optimizer: String,
    pub chunk_tokens: i32,
    pub max_chunks: i32,
    pub fixed_cycles: i32,
    pub ckpt_every: i32,
    pub recurrent: bool,
    pub adaptive: bool,
    pub engram: bool,
    pub ngram: bool,
    pub assoc: bool,
    pub mtp: bool,
    pub acl: bool,
    pub bin_kv: bool,
}

impl Default for TrainingForm {
    fn default() -> Self {
        TrainingForm {
            optimizer: TRAIN_DEFAULT_OPTIMIZER.to_string(),
            chunk_tokens: TRAIN_DEFAULT_CHUNK_TOKENS,
            max_chunks: TRAIN_DEFAULT_MAX_CHUNKS,
            fixed_cycles: TRAIN_DEFAULT_CYCLES,
            ckpt_every: TRAIN_DEFAULT_CKPT_EVERY,
            recurrent: true,
            adaptive: true,
            engram: true,
            ngram: true,
            assoc: true,
            mtp: true,
            acl: true,
            bin_kv: true,
        }
    }
}

/// Domain-value clamps: a value that is not offered falls back to its default, `maxChunks`
/// stays `0..=1,000,000` (0 = all available).
pub fn training_form_clamped(f: &TrainingForm) -> TrainingForm {
    let mut c = f.clone();
    if !OPTIMIZERS.contains(&c.optimizer.as_str()) {
        c.optimizer = TRAIN_DEFAULT_OPTIMIZER.to_string();
    }
    if !CHUNK_TOKENS.contains(&c.chunk_tokens) {
        c.chunk_tokens = TRAIN_DEFAULT_CHUNK_TOKENS;
    }
    c.max_chunks = c.max_chunks.clamp(0, TRAIN_MAX_CHUNKS_LIMIT);
    if !CYCLES.contains(&c.fixed_cycles) {
        c.fixed_cycles = TRAIN_DEFAULT_CYCLES;
    }
    if !CKPT_EVERY.contains(&c.ckpt_every) {
        c.ckpt_every = TRAIN_DEFAULT_CKPT_EVERY;
    }
    c
}

/// Saved form JSON; a missing, invalid or out-of-range field keeps its default. Switch keys:
/// the raw names first (`recurrent` …), the v1.28.0 engine-like keys as the fallback when the
/// raw key is absent.
pub fn training_form_from_json(json: &str) -> TrainingForm {
    let o = match parse_object(json) {
        Some(o) => o,
        None => return TrainingForm::default(),
    };
    let d = TrainingForm::default();
    let optimizer = match o.get("optimizer") {
        Some(Value::String(s)) if OPTIMIZERS.contains(&s.as_str()) => s.clone(),
        _ => d.optimizer.clone(),
    };
    let pick = |key: &str, list: &[i32], def: i32| -> i32 {
        if !o.contains_key(key) {
            return def;
        }
        let v = opt_int(&o, key, i32::MIN);
        if list.contains(&v) {
            v
        } else {
            def
        }
    };
    // 0 = all available chips is valid; a negative count is corrupt and falls back to the
    // default (not to 0, which would start the longest run).
    let max_chunks = if o.contains_key("maxChunks") {
        let v = opt_int(&o, "maxChunks", d.max_chunks);
        if v < 0 {
            d.max_chunks
        } else {
            v.min(TRAIN_MAX_CHUNKS_LIMIT)
        }
    } else {
        d.max_chunks
    };
    let sw = |key: &str, old_key: &str, def: bool| -> bool {
        if o.contains_key(key) {
            opt_bool(&o, key, def)
        } else {
            opt_bool(&o, old_key, def)
        }
    };
    TrainingForm {
        optimizer,
        chunk_tokens: pick("chunkTokens", &CHUNK_TOKENS, d.chunk_tokens),
        max_chunks,
        fixed_cycles: pick("fixedCycles", &CYCLES, d.fixed_cycles),
        ckpt_every: pick("checkpointEvery", &CKPT_EVERY, d.ckpt_every),
        recurrent: sw("recurrent", "recurrentEnabled", d.recurrent),
        adaptive: sw("adaptive", "adaptiveDepth", d.adaptive),
        engram: sw("engram", "engramEnabled", d.engram),
        ngram: sw("ngram", "engramNgramEnabled", d.ngram),
        assoc: sw("assoc", "engramAssocEnabled", d.assoc),
        mtp: sw("mtp", "mtpEnabled", d.mtp),
        acl: sw("acl", "aclEnabled", d.acl),
        bin_kv: sw("binaryKv", "binaryKvCache", d.bin_kv),
    }
}

/// Saved form JSON text: domain values and the raw switch states, clamped first.
pub fn training_form_to_json(f: &TrainingForm) -> String {
    let c = training_form_clamped(f);
    let mut m = Map::new();
    m.insert("optimizer".to_string(), Value::String(c.optimizer));
    m.insert("chunkTokens".to_string(), Value::Number(c.chunk_tokens.into()));
    m.insert("maxChunks".to_string(), Value::Number(c.max_chunks.into()));
    m.insert("fixedCycles".to_string(), Value::Number(c.fixed_cycles.into()));
    m.insert("checkpointEvery".to_string(), Value::Number(c.ckpt_every.into()));
    m.insert("recurrent".to_string(), Value::Bool(c.recurrent));
    m.insert("adaptive".to_string(), Value::Bool(c.adaptive));
    m.insert("engram".to_string(), Value::Bool(c.engram));
    m.insert("ngram".to_string(), Value::Bool(c.ngram));
    m.insert("assoc".to_string(), Value::Bool(c.assoc));
    m.insert("mtp".to_string(), Value::Bool(c.mtp));
    m.insert("acl".to_string(), Value::Bool(c.acl));
    m.insert("binaryKv".to_string(), Value::Bool(c.bin_kv));
    Value::Object(m).to_string()
}

/// Engine config JSON for `Apply config` and `Start training`: one owner of the engine keys.
/// The form is clamped first; `flipScale` is written as a JSON number (1.0 → `1.0`); a
/// non-finite scale falls back to 1.0 (the engine clamps the range itself).
pub fn training_config_json(f: &TrainingForm, flip_scale: f64) -> String {
    let c = training_form_clamped(f);
    let scale = if flip_scale.is_finite() { flip_scale } else { 1.0 };
    let mut m = Map::new();
    m.insert("optimizer".to_string(), Value::String(c.optimizer));
    m.insert("flipScale".to_string(), Value::Number(serde_json::Number::from_f64(scale).unwrap_or_else(|| serde_json::Number::from(1))));
    m.insert("recurrentEnabled".to_string(), Value::Bool(c.recurrent));
    m.insert("adaptiveDepth".to_string(), Value::Bool(c.adaptive));
    m.insert("fixedCycles".to_string(), Value::Number(c.fixed_cycles.into()));
    m.insert("maxCycles".to_string(), Value::Number(4.into()));
    m.insert("engramEnabled".to_string(), Value::Bool(c.engram));
    m.insert("engramNgramEnabled".to_string(), Value::Bool(c.engram && c.ngram));
    m.insert("engramAssocEnabled".to_string(), Value::Bool(c.engram && c.ngram && c.assoc));
    m.insert("mtpEnabled".to_string(), Value::Bool(c.mtp));
    m.insert("aclEnabled".to_string(), Value::Bool(c.acl));
    m.insert("binaryKvCache".to_string(), Value::Bool(c.bin_kv));
    Value::Object(m).to_string()
}

fn bstr(b: bool) -> String {
    if b { "1".to_string() } else { "0".to_string() }
}

/// JNI form: optimizer, chunkTokens, maxChunks, fixedCycles, checkpointEvery, then the eight
/// switches as `1`/`0` (recurrent, adaptive, engram, ngram, assoc, mtp, acl, binaryKv).
pub fn training_form_fields(f: &TrainingForm) -> Vec<String> {
    vec![
        f.optimizer.clone(),
        f.chunk_tokens.to_string(),
        f.max_chunks.to_string(),
        f.fixed_cycles.to_string(),
        f.ckpt_every.to_string(),
        bstr(f.recurrent),
        bstr(f.adaptive),
        bstr(f.engram),
        bstr(f.ngram),
        bstr(f.assoc),
        bstr(f.mtp),
        bstr(f.acl),
        bstr(f.bin_kv),
    ]
}

/// Builds a clamped form from the flat JNI fields; malformed entries keep their defaults.
pub fn training_form_from_fields(fields: &[String]) -> TrainingForm {
    let d = TrainingForm::default();
    let s = |i: usize| -> &str { fields.get(i).map(|x| x.as_str()).unwrap_or("") };
    let n = |i: usize, def: i32| -> i32 { s(i).parse::<i32>().unwrap_or(def) };
    let b = |i: usize, def: bool| -> bool {
        match fields.get(i).map(|x| x.as_str()) {
            Some("1") => true,
            Some("0") => false,
            _ => def,
        }
    };
    let opt = s(0);
    training_form_clamped(&TrainingForm {
        optimizer: if OPTIMIZERS.contains(&opt) { opt.to_string() } else { d.optimizer.clone() },
        chunk_tokens: n(1, d.chunk_tokens),
        max_chunks: n(2, d.max_chunks),
        fixed_cycles: n(3, d.fixed_cycles),
        ckpt_every: n(4, d.ckpt_every),
        recurrent: b(5, d.recurrent),
        adaptive: b(6, d.adaptive),
        engram: b(7, d.engram),
        ngram: b(8, d.ngram),
        assoc: b(9, d.assoc),
        mtp: b(10, d.mtp),
        acl: b(11, d.acl),
        bin_kv: b(12, d.bin_kv),
    })
}

// ============================================================ TrainingExtras

/// Training-tab inputs outside the Configuration form.
#[derive(Clone, Debug, PartialEq, Eq)]
pub struct TrainingExtras {
    pub token_key: String,
    pub prompt: String,
    pub scope: i32,
    pub domain: i32,
    pub max_tokens: i32,
}

impl Default for TrainingExtras {
    fn default() -> Self {
        TrainingExtras {
            token_key: String::new(),
            prompt: EXTRAS_DEFAULT_PROMPT.to_string(),
            scope: 0,
            domain: 0,
            max_tokens: EXTRAS_DEFAULT_GEN_MAX,
        }
    }
}

/// Live-form clamp: the key is trimmed and bounded, the prompt is only cut (it may be empty on
/// purpose), an unknown scope or domain falls back to its default, the length stays 1..64.
pub fn training_extras_clamped(f: &TrainingExtras) -> TrainingExtras {
    TrainingExtras {
        token_key: cut(&f.token_key, EXTRAS_MAX_KEY_LEN),
        prompt: take_utf16(&f.prompt, EXTRAS_MAX_PROMPT_LEN),
        scope: if (0..EXTRAS_SCOPE_COUNT).contains(&f.scope) { f.scope } else { 0 },
        domain: if (0..EXTRAS_DOMAIN_COUNT).contains(&f.domain) { f.domain } else { 0 },
        max_tokens: f.max_tokens.clamp(1, EXTRAS_GEN_MAX_LIMIT),
    }
}

/// Stored JSON; a missing or invalid field keeps its default. A stored length over 64 clamps
/// to 64, a stored length below 1 falls back to 8; a stored empty prompt stays empty.
pub fn training_extras_from_json(json: &str) -> TrainingExtras {
    let o = match parse_object(json) {
        Some(o) => o,
        None => return TrainingExtras::default(),
    };
    let d = TrainingExtras::default();
    let token_key = str_field(&o, "tokenKey", EXTRAS_MAX_KEY_LEN);
    let prompt = match o.get("prompt") {
        Some(Value::String(s)) => take_utf16(s, EXTRAS_MAX_PROMPT_LEN),
        _ => d.prompt.clone(),
    };
    let scope = if o.contains_key("scope") {
        let v = opt_int(&o, "scope", -1);
        if (0..EXTRAS_SCOPE_COUNT).contains(&v) { v } else { d.scope }
    } else {
        d.scope
    };
    let domain = if o.contains_key("domain") {
        let v = opt_int(&o, "domain", -1);
        if (0..EXTRAS_DOMAIN_COUNT).contains(&v) { v } else { d.domain }
    } else {
        d.domain
    };
    let max_tokens = if o.contains_key("maxTokens") {
        let v = opt_int(&o, "maxTokens", d.max_tokens);
        if v < 1 {
            d.max_tokens
        } else {
            v.min(EXTRAS_GEN_MAX_LIMIT)
        }
    } else {
        d.max_tokens
    };
    TrainingExtras { token_key, prompt, scope, domain, max_tokens }
}

/// Stored JSON text of the clamped inputs.
pub fn training_extras_to_json(f: &TrainingExtras) -> String {
    let c = training_extras_clamped(f);
    let mut m = Map::new();
    m.insert("tokenKey".to_string(), Value::String(c.token_key));
    m.insert("prompt".to_string(), Value::String(c.prompt));
    m.insert("scope".to_string(), Value::Number(c.scope.into()));
    m.insert("domain".to_string(), Value::Number(c.domain.into()));
    m.insert("maxTokens".to_string(), Value::Number(c.max_tokens.into()));
    Value::Object(m).to_string()
}

/// JNI form: tokenKey, prompt, scope, domain, maxTokens.
pub fn training_extras_fields(f: &TrainingExtras) -> Vec<String> {
    vec![
        f.token_key.clone(),
        f.prompt.clone(),
        f.scope.to_string(),
        f.domain.to_string(),
        f.max_tokens.to_string(),
    ]
}

/// Builds a clamped value from the flat JNI fields; malformed entries keep their defaults.
pub fn training_extras_from_fields(fields: &[String]) -> TrainingExtras {
    let d = TrainingExtras::default();
    let s = |i: usize| -> &str { fields.get(i).map(|x| x.as_str()).unwrap_or("") };
    training_extras_clamped(&TrainingExtras {
        token_key: s(0).to_string(),
        prompt: match fields.get(1) {
            Some(p) => p.clone(),
            None => d.prompt.clone(),
        },
        scope: s(2).parse::<i32>().unwrap_or(d.scope),
        domain: s(3).parse::<i32>().unwrap_or(d.domain),
        max_tokens: s(4).parse::<i32>().unwrap_or(d.max_tokens),
    })
}

// ============================================================ VocabularyForm

/// Vocabulary-tab inputs: raw source key and sample-budget index.
#[derive(Clone, Debug, PartialEq, Eq)]
pub struct VocabularyForm {
    pub source_key: String,
    pub sample_index: i32,
}

impl Default for VocabularyForm {
    fn default() -> Self {
        VocabularyForm { source_key: String::new(), sample_index: VOCAB_DEFAULT_SAMPLE_INDEX }
    }
}

/// Live clamp: the index stays a valid spinner position, the key is trimmed and bounded.
pub fn vocabulary_form_clamped(f: &VocabularyForm) -> VocabularyForm {
    VocabularyForm {
        source_key: cut(&f.source_key, VOCAB_MAX_KEY_LEN),
        sample_index: f.sample_index.clamp(0, VOCAB_SAMPLE_COUNT - 1),
    }
}

/// Stored JSON; a missing, non-integer or out-of-range index gives 1 (32 MB).
pub fn vocabulary_form_from_json(json: &str) -> VocabularyForm {
    let o = match parse_object(json) {
        Some(o) => o,
        None => return VocabularyForm::default(),
    };
    let d = VocabularyForm::default();
    let source_key = str_field(&o, "sourceKey", VOCAB_MAX_KEY_LEN);
    let sample_index = if o.contains_key("sampleIndex") {
        let v = opt_int(&o, "sampleIndex", -1);
        if (0..VOCAB_SAMPLE_COUNT).contains(&v) { v } else { d.sample_index }
    } else {
        d.sample_index
    };
    VocabularyForm { source_key, sample_index }
}

/// Stored JSON text of the clamped inputs.
pub fn vocabulary_form_to_json(f: &VocabularyForm) -> String {
    let c = vocabulary_form_clamped(f);
    let mut m = Map::new();
    m.insert("sourceKey".to_string(), Value::String(c.source_key));
    m.insert("sampleIndex".to_string(), Value::Number(c.sample_index.into()));
    Value::Object(m).to_string()
}

/// JNI form: sourceKey, sampleIndex.
pub fn vocabulary_form_fields(f: &VocabularyForm) -> Vec<String> {
    vec![f.source_key.clone(), f.sample_index.to_string()]
}

/// Builds a clamped value from the flat JNI fields; malformed entries keep their defaults.
pub fn vocabulary_form_from_fields(fields: &[String]) -> VocabularyForm {
    let d = VocabularyForm::default();
    let source_key = fields.first().cloned().unwrap_or_default();
    let sample_index = fields.get(1).and_then(|s| s.parse::<i32>().ok()).unwrap_or(d.sample_index);
    vocabulary_form_clamped(&VocabularyForm { source_key, sample_index })
}

// ============================================================ ExperimentForm

/// Experiments-tab setup: experiment id, chunks, tokens per chunk and the file keys A and B.
#[derive(Clone, Debug, PartialEq, Eq)]
pub struct ExperimentForm {
    pub exp_id: i32,
    pub chunks: i32,
    pub chunk_tokens: i32,
    pub file_a: String,
    pub file_b: String,
}

impl Default for ExperimentForm {
    fn default() -> Self {
        ExperimentForm {
            exp_id: EXP_DEFAULT_ID,
            chunks: EXP_DEFAULT_CHUNKS,
            chunk_tokens: EXP_DEFAULT_CHUNK_TOKENS,
            file_a: String::new(),
            file_b: String::new(),
        }
    }
}

/// Live clamp: an unknown experiment or chunk size falls back to the default, chunks stay
/// 1..256 (below 1 becomes 1), the file keys are trimmed and bounded. Stored JSON uses
/// `experiment_form_from_json` instead.
pub fn experiment_form_clamped(f: &ExperimentForm) -> ExperimentForm {
    ExperimentForm {
        exp_id: if EXPERIMENT_IDS.contains(&f.exp_id) { f.exp_id } else { EXP_DEFAULT_ID },
        chunks: f.chunks.clamp(1, EXP_MAX_CHUNKS),
        chunk_tokens: if EXP_CHUNK_TOKENS.contains(&f.chunk_tokens) {
            f.chunk_tokens
        } else {
            EXP_DEFAULT_CHUNK_TOKENS
        },
        file_a: cut(&f.file_a, EXP_MAX_KEY_LEN),
        file_b: cut(&f.file_b, EXP_MAX_KEY_LEN),
    }
}

/// Stored JSON; a missing or invalid field keeps its default (chunks below 1 → 4, above 256 →
/// 256, unknown experiment → 1, a chunk size that is not offered → 16; only JSON strings count
/// for the file keys).
pub fn experiment_form_from_json(json: &str) -> ExperimentForm {
    let o = match parse_object(json) {
        Some(o) => o,
        None => return ExperimentForm::default(),
    };
    let d = ExperimentForm::default();
    let exp_id = if o.contains_key("expId") {
        let v = opt_int(&o, "expId", d.exp_id);
        if EXPERIMENT_IDS.contains(&v) { v } else { d.exp_id }
    } else {
        d.exp_id
    };
    let chunks = if o.contains_key("chunks") {
        let v = opt_int(&o, "chunks", d.chunks);
        if v < 1 {
            d.chunks
        } else {
            v.min(EXP_MAX_CHUNKS)
        }
    } else {
        d.chunks
    };
    let chunk_tokens = if o.contains_key("chunkTokens") {
        let v = opt_int(&o, "chunkTokens", d.chunk_tokens);
        if EXP_CHUNK_TOKENS.contains(&v) { v } else { d.chunk_tokens }
    } else {
        d.chunk_tokens
    };
    ExperimentForm {
        exp_id,
        chunks,
        chunk_tokens,
        file_a: str_field(&o, "fileA", EXP_MAX_KEY_LEN),
        file_b: str_field(&o, "fileB", EXP_MAX_KEY_LEN),
    }
}

/// Stored JSON text of the clamped setup.
pub fn experiment_form_to_json(f: &ExperimentForm) -> String {
    let c = experiment_form_clamped(f);
    let mut m = Map::new();
    m.insert("expId".to_string(), Value::Number(c.exp_id.into()));
    m.insert("chunks".to_string(), Value::Number(c.chunks.into()));
    m.insert("chunkTokens".to_string(), Value::Number(c.chunk_tokens.into()));
    m.insert("fileA".to_string(), Value::String(c.file_a));
    m.insert("fileB".to_string(), Value::String(c.file_b));
    Value::Object(m).to_string()
}

/// JNI form: expId, chunks, chunkTokens, fileA, fileB.
pub fn experiment_form_fields(f: &ExperimentForm) -> Vec<String> {
    vec![
        f.exp_id.to_string(),
        f.chunks.to_string(),
        f.chunk_tokens.to_string(),
        f.file_a.clone(),
        f.file_b.clone(),
    ]
}

/// Builds a clamped setup from the flat JNI fields; malformed entries keep their defaults.
pub fn experiment_form_from_fields(fields: &[String]) -> ExperimentForm {
    let d = ExperimentForm::default();
    let s = |i: usize| -> &str { fields.get(i).map(|x| x.as_str()).unwrap_or("") };
    experiment_form_clamped(&ExperimentForm {
        exp_id: s(0).parse::<i32>().unwrap_or(d.exp_id),
        chunks: s(1).parse::<i32>().unwrap_or(d.chunks),
        chunk_tokens: s(2).parse::<i32>().unwrap_or(d.chunk_tokens),
        file_a: s(3).to_string(),
        file_b: fields.get(4).cloned().unwrap_or_default(),
    })
}

#[cfg(test)]
mod tests {
    use super::*;

    fn long(n: usize, ch: &str) -> String {
        ch.repeat(n)
    }

    #[test]
    fn datasets_form_follows_the_old_rules() {
        let d = DatasetsForm::default();
        for bad in ["", "{not json", "{}", "[1,2,3]", "null", "garbage"] {
            assert_eq!(datasets_form_from_json(bad), d);
        }
        let mixed = r#"{"query":"  code  ","datasetId":12,"selected":["  data/a.parquet  ",9,"data/a.parquet","","data/b.parquet"]}"#;
        let f = datasets_form_from_json(mixed);
        assert_eq!(f.query, "code");
        assert_eq!(f.dataset_id, "");
        assert_eq!(f.selected, vec!["data/a.parquet".to_string(), "data/b.parquet".to_string()]);
        // Clamp: trim, cut, drop empty, de-duplicate in order, at most 200 paths.
        let many: Vec<String> = (0..DATASETS_MAX_SELECTED + 20).map(|i| format!("f{}.txt", i)).collect();
        let mut sel = vec!["  a.txt  ".to_string(), String::new(), "   ".to_string(), "b.txt".to_string(), "a.txt".to_string()];
        sel.extend(many.iter().cloned());
        let c = datasets_form_clamped(&DatasetsForm {
            query: format!("  {}  ", long(DATASETS_MAX_QUERY_LEN + 10, "q")),
            dataset_id: format!("  {}  ", long(DATASETS_MAX_ID_LEN + 10, "i")),
            selected: sel,
        });
        assert_eq!(c.query.chars().count(), DATASETS_MAX_QUERY_LEN);
        assert_eq!(c.dataset_id.chars().count(), DATASETS_MAX_ID_LEN);
        assert_eq!(c.selected.len(), DATASETS_MAX_SELECTED);
        assert_eq!(&c.selected[..3], &["a.txt".to_string(), "b.txt".to_string(), "f0.txt".to_string()]);
        let p = datasets_form_clamped(&DatasetsForm { selected: vec![format!("  {}  ", long(DATASETS_MAX_PATH_LEN + 10, "p"))], ..d.clone() });
        assert_eq!(p.selected[0].chars().count(), DATASETS_MAX_PATH_LEN);
        // to_json clamps and round-trips; fields round-trip; non-string selected entries are dropped.
        let f = DatasetsForm { query: "fineweb".to_string(), dataset_id: "Trelis/tiny-shakespeare".to_string(), selected: vec!["data/train.parquet".to_string(), "data/val.parquet".to_string()] };
        let text = datasets_form_to_json(&f);
        assert_eq!(datasets_form_from_json(&text), f);
        assert_eq!(datasets_form_from_fields(&datasets_form_fields(&f)), f);
        assert_eq!(datasets_form_from_json(r#"{"query":7,"datasetId":true,"selected":"a.txt"}"#), d);
        assert_eq!(datasets_form_from_json(r#"{"selected":[3,null,{"a":1}]}"#), d);
        let unclamped = DatasetsForm { query: " q ".to_string(), dataset_id: " d ".to_string(), selected: vec!["  x  ".to_string(), "".to_string(), "x".to_string()] };
        assert_eq!(datasets_form_from_json(&datasets_form_to_json(&unclamped)), DatasetsForm { query: "q".to_string(), dataset_id: "d".to_string(), selected: vec!["x".to_string()] });
    }

    #[test]
    fn training_form_follows_the_old_rules() {
        let d = TrainingForm::default();
        assert_eq!(d.optimizer, "diode");
        assert_eq!(d.chunk_tokens, 16);
        assert_eq!(d.max_chunks, 4);
        assert_eq!(d.fixed_cycles, 2);
        assert_eq!(d.ckpt_every, 2);
        assert!(d.recurrent && d.adaptive && d.engram && d.ngram && d.assoc && d.mtp && d.acl && d.bin_kv);
        for bad in ["", "{not json", "{}", "[1,2,3]", "null"] {
            assert_eq!(training_form_from_json(bad), d);
        }
        let f = TrainingForm {
            optimizer: "sgdat".to_string(), chunk_tokens: 32, max_chunks: 6, fixed_cycles: 3, ckpt_every: 8,
            recurrent: false, adaptive: true, engram: false, ngram: false, assoc: false, mtp: true, acl: false, bin_kv: false,
        };
        let text = training_form_to_json(&f);
        assert_eq!(training_form_from_json(&text), f);
        assert_eq!(training_form_from_fields(&training_form_fields(&f)), f);
        // Stored form: domain values and raw switch states; no flipScale key.
        let v: Value = serde_json::from_str(&text).unwrap();
        assert_eq!(v["optimizer"], "sgdat");
        assert_eq!(v["chunkTokens"], 32);
        assert_eq!(v["checkpointEvery"], 8);
        assert_eq!(v["recurrent"], false);
        assert_eq!(v["binaryKv"], false);
        assert!(v.get("flipScale").is_none());
        // Bad fields fall back one by one; switch keys prefer the raw name. Stored "mtp" is a
        // non-boolean string → default on. Old v1.28.0 keys only apply when the raw key is absent.
        let mixed = r#"{"optimizer":"bogus","chunkTokens":33,"maxChunks":-5,"fixedCycles":9,"checkpointEvery":3,"recurrent":false,"mtp":"notabool"}"#;
        let g = training_form_from_json(mixed);
        assert_eq!(g.optimizer, "diode");
        assert_eq!(g.chunk_tokens, 16);
        assert_eq!(g.max_chunks, 4);
        assert_eq!(g.fixed_cycles, 2);
        assert_eq!(g.ckpt_every, 2);
        assert!(!g.recurrent);
        assert!(g.mtp && g.adaptive && g.engram && g.ngram && g.assoc && g.acl && g.bin_kv);
        let old = r#"{"optimizer":"sgdat","chunkTokens":32,"maxChunks":6,"fixedCycles":2,"checkpointEvery":2,"recurrentEnabled":true,"adaptiveDepth":true,"engramEnabled":true,"engramNgramEnabled":false,"engramAssocEnabled":true,"mtpEnabled":true,"aclEnabled":true,"binaryKvCache":false}"#;
        let h = training_form_from_json(old);
        assert_eq!(h.optimizer, "sgdat");
        assert_eq!(h.chunk_tokens, 32);
        assert_eq!(h.max_chunks, 6);
        assert!(h.recurrent && h.adaptive && h.engram && !h.ngram && h.assoc && h.mtp && h.acl && !h.bin_kv);
        let both = training_form_from_json(r#"{"ngram":true,"engramNgramEnabled":false}"#);
        assert!(both.ngram);
        // maxChunks: 0 means all available, values clamp to 1,000,000, negatives fall back to 4.
        let f = TrainingForm { max_chunks: 0, ..d.clone() };
        assert_eq!(training_form_from_json(&training_form_to_json(&f)).max_chunks, 0);
        assert_eq!(training_form_from_json(&training_form_to_json(&TrainingForm { max_chunks: 512, ..d.clone() })).max_chunks, 512);
        assert_eq!(training_form_from_json(&training_form_to_json(&TrainingForm { max_chunks: 5_000_000, ..d.clone() })).max_chunks, TRAIN_MAX_CHUNKS_LIMIT);
        assert_eq!(training_form_clamped(&TrainingForm { max_chunks: -3, ..d.clone() }).max_chunks, 0);
        // A stored form with bad values clamps through to_json; clamped() = from_json(to_json()).
        let bad = TrainingForm { optimizer: "bogus".to_string(), chunk_tokens: 33, max_chunks: 5_000_000, fixed_cycles: 9, ckpt_every: 3, ..d.clone() };
        let c = training_form_clamped(&bad);
        assert_eq!(c.optimizer, "diode");
        assert_eq!(c.chunk_tokens, 16);
        assert_eq!(c.max_chunks, TRAIN_MAX_CHUNKS_LIMIT);
        assert_eq!(c.fixed_cycles, 2);
        assert_eq!(c.ckpt_every, 2);
        assert_eq!(training_form_from_json(&training_form_to_json(&bad)), c);
    }

    #[test]
    fn training_config_json_owns_the_engine_keys_and_gating() {
        let base = TrainingForm { optimizer: "sgdat".to_string(), chunk_tokens: 32, fixed_cycles: 3, ..TrainingForm::default() };
        let text = training_config_json(&base, 0.5);
        let v: Value = serde_json::from_str(&text).unwrap();
        assert_eq!(v["optimizer"], "sgdat");
        assert_eq!(v["flipScale"], 0.5);
        assert_eq!(v["recurrentEnabled"], true);
        assert_eq!(v["adaptiveDepth"], true);
        assert_eq!(v["fixedCycles"], 3);
        assert_eq!(v["maxCycles"], 4);
        assert_eq!(v["engramEnabled"], true);
        assert_eq!(v["engramNgramEnabled"], true);
        assert_eq!(v["engramAssocEnabled"], true);
        assert_eq!(v["mtpEnabled"], true);
        assert_eq!(v["aclEnabled"], true);
        assert_eq!(v["binaryKvCache"], true);
        assert!(v.get("chunkTokens").is_none());
        assert!(v.get("maxChunks").is_none());
        // 1.0 is written as a JSON number; the engine reads it with strtod.
        let one = training_config_json(&TrainingForm::default(), 1.0);
        assert!(one.contains("\"flipScale\":1.0"));
        assert_eq!(training_config_json(&TrainingForm::default(), f64::NAN).contains("\"flipScale\":1.0"), true);
        // Gating: n-grams need the Engram memory, associative memory needs n-grams too.
        let no_ngram = training_config_json(&TrainingForm { engram: true, ngram: false, assoc: true, ..TrainingForm::default() }, 1.0);
        let v: Value = serde_json::from_str(&no_ngram).unwrap();
        assert_eq!(v["engramEnabled"], true);
        assert_eq!(v["engramNgramEnabled"], false);
        assert_eq!(v["engramAssocEnabled"], false);
        let no_engram = training_config_json(&TrainingForm { engram: false, ngram: true, assoc: true, ..TrainingForm::default() }, 1.0);
        let v: Value = serde_json::from_str(&no_engram).unwrap();
        assert_eq!(v["engramEnabled"], false);
        assert_eq!(v["engramNgramEnabled"], false);
        assert_eq!(v["engramAssocEnabled"], false);
        let no_assoc = training_config_json(&TrainingForm { engram: true, ngram: true, assoc: false, ..TrainingForm::default() }, 1.0);
        let v: Value = serde_json::from_str(&no_assoc).unwrap();
        assert_eq!(v["engramNgramEnabled"], true);
        assert_eq!(v["engramAssocEnabled"], false);
        // An out-of-range form is clamped before it reaches the engine config.
        let bad = training_config_json(&TrainingForm { optimizer: "bogus".to_string(), fixed_cycles: 9, max_chunks: -3, ..TrainingForm::default() }, 1.0);
        let v: Value = serde_json::from_str(&bad).unwrap();
        assert_eq!(v["optimizer"], "diode");
        assert_eq!(v["fixedCycles"], 2);
        assert_eq!(v["flipScale"], 1.0);
    }

    #[test]
    fn training_extras_follows_the_old_rules() {
        let d = TrainingExtras::default();
        assert_eq!(d.token_key, "");
        assert_eq!(d.prompt, "The quick brown fox");
        assert_eq!((d.scope, d.domain, d.max_tokens), (0, 0, 8));
        for bad in ["", "{not json", "{}", "[1,2,3]", "null"] {
            assert_eq!(training_extras_from_json(bad), d);
        }
        assert_eq!(training_extras_from_json(r#"{"tokenKey":7,"prompt":true}"#), d);
        assert_eq!(training_extras_from_json(r#"{"prompt":""}"#).prompt, "");
        let f = TrainingExtras { token_key: "/data/user/0/com.iqmax.ima/files/tokenized/test.tokens".to_string(), prompt: "Once upon a time".to_string(), scope: 3, domain: 1, max_tokens: 24 };
        let text = training_extras_to_json(&f);
        assert_eq!(training_extras_from_json(&text), f);
        assert_eq!(training_extras_from_fields(&training_extras_fields(&f)), f);
        let v: Value = serde_json::from_str(&text).unwrap();
        assert_eq!(v["scope"], 3);
        assert_eq!(v["maxTokens"], 24);
        // Live clamp: key trimmed and cut, prompt only cut (spaces stay), unknown scope/domain
        // fall back to 0, length 1..64.
        let c = training_extras_clamped(&TrainingExtras {
            token_key: "  /a/b.tokens  ".to_string(), prompt: long(EXTRAS_MAX_PROMPT_LEN + 10, "x"), scope: 9, domain: 5, max_tokens: 0,
        });
        assert_eq!(c.token_key, "/a/b.tokens");
        assert_eq!(c.prompt.chars().count(), EXTRAS_MAX_PROMPT_LEN);
        assert_eq!((c.scope, c.domain, c.max_tokens), (0, 0, 1));
        let sp = training_extras_clamped(&TrainingExtras { prompt: "  padded  ".to_string(), ..d.clone() });
        assert_eq!(sp.prompt, "  padded  ");
        assert_eq!(training_extras_clamped(&TrainingExtras { max_tokens: 999, ..d.clone() }).max_tokens, 64);
        assert_eq!(training_extras_clamped(&TrainingExtras { scope: 5, domain: 1, max_tokens: 64, ..d.clone() }).scope, 5);
        // Stored bad values fall back per field; stored values over the limits clamp.
        let g = training_extras_from_json(r#"{"tokenKey":"  keep.tokens  ","prompt":"Hi","scope":6,"domain":-1,"maxTokens":0}"#);
        assert_eq!(g.token_key, "keep.tokens");
        assert_eq!(g.prompt, "Hi");
        assert_eq!((g.scope, g.domain, g.max_tokens), (0, 0, 8));
        let h = training_extras_from_json(&format!(r#"{{"maxTokens":500,"tokenKey":"  {}  "}}"#, long(EXTRAS_MAX_KEY_LEN + 50, "x")));
        assert_eq!(h.max_tokens, 64);
        assert_eq!(h.token_key.chars().count(), EXTRAS_MAX_KEY_LEN);
        assert_eq!(training_extras_from_json(r#"{"scope":"Sentence"}"#).scope, 0);
        assert_eq!(training_extras_from_json(r#"{"scope":4,"domain":1,"maxTokens":1}"#).scope, 4);
        assert_eq!(training_extras_from_json(r#"{"maxTokens":1}"#).max_tokens, 1);
        // clamped() as from_json(to_json()): a typed 0 length becomes 1 on the round trip.
        let typed = TrainingExtras { max_tokens: 0, ..d.clone() };
        assert_eq!(training_extras_from_json(&training_extras_to_json(&typed)).max_tokens, 1);
    }

    #[test]
    fn vocabulary_form_follows_the_old_rules() {
        let d = VocabularyForm::default();
        assert_eq!(d.source_key, "");
        assert_eq!(d.sample_index, 1);
        for bad in ["", "{not json", "{}", "[1,2,3]"] {
            assert_eq!(vocabulary_form_from_json(bad), d);
        }
        assert_eq!(vocabulary_form_from_json(r#"{"sourceKey":5}"#), d);
        assert_eq!(vocabulary_form_from_json(r#"{"sampleIndex":-1}"#).sample_index, 1);
        assert_eq!(vocabulary_form_from_json(r#"{"sampleIndex":4}"#).sample_index, 1);
        assert_eq!(vocabulary_form_from_json(r#"{"sampleIndex":"64 MB"}"#).sample_index, 1);
        let f = vocabulary_form_from_json(r#"{"sourceKey":"  /raw/a.txt  ","sampleIndex":3}"#);
        assert_eq!(f.source_key, "/raw/a.txt");
        assert_eq!(f.sample_index, 3);
        assert_eq!(vocabulary_form_from_json(r#"{"sampleIndex":0}"#).sample_index, 0);
        let g = VocabularyForm { source_key: "content://tree/primary%3AIMA/document/x.txt".to_string(), sample_index: 2 };
        assert_eq!(vocabulary_form_from_json(&vocabulary_form_to_json(&g)), g);
        assert_eq!(vocabulary_form_from_fields(&vocabulary_form_fields(&g)), g);
        assert_eq!(vocabulary_form_clamped(&VocabularyForm { source_key: String::new(), sample_index: -5 }).sample_index, 0);
        assert_eq!(vocabulary_form_clamped(&VocabularyForm { source_key: String::new(), sample_index: 9 }).sample_index, 3);
        let c = vocabulary_form_clamped(&VocabularyForm { source_key: format!("  {}  ", long(VOCAB_MAX_KEY_LEN + 30, "y")), sample_index: 2 });
        assert_eq!(c.source_key.chars().count(), VOCAB_MAX_KEY_LEN);
        assert_eq!(vocabulary_form_from_json(&vocabulary_form_to_json(&VocabularyForm { source_key: "k".to_string(), sample_index: 9 })).sample_index, 3);
    }

    #[test]
    fn experiment_form_follows_the_old_rules() {
        let d = ExperimentForm::default();
        assert_eq!((d.exp_id, d.chunks, d.chunk_tokens), (1, 4, 16));
        assert_eq!((d.file_a.as_str(), d.file_b.as_str()), ("", ""));
        for bad in ["", "{not json", "{}", "[1,2,3]", "null"] {
            assert_eq!(experiment_form_from_json(bad), d);
        }
        let f = ExperimentForm { exp_id: 12, chunks: 8, chunk_tokens: 24, file_a: "/data/user/0/com.iqmax.ima/files/tokenized/test.tokens".to_string(), file_b: "content://tree/primary%3AIMA/document/x.tokens".to_string() };
        let text = experiment_form_to_json(&f);
        assert_eq!(experiment_form_from_json(&text), f);
        assert_eq!(experiment_form_from_fields(&experiment_form_fields(&f)), f);
        let v: Value = serde_json::from_str(&text).unwrap();
        assert_eq!((v["expId"].clone(), v["chunks"].clone(), v["chunkTokens"].clone()), (Value::from(12), Value::from(8), Value::from(24)));
        // Live clamp.
        let c = experiment_form_clamped(&ExperimentForm { exp_id: 99, chunks: 999, chunk_tokens: 33, file_a: "  a.tokens  ".to_string(), file_b: String::new() });
        assert_eq!((c.exp_id, c.chunks, c.chunk_tokens, c.file_a.as_str(), c.file_b.as_str()), (1, 256, 16, "a.tokens", ""));
        let c2 = experiment_form_clamped(&ExperimentForm { exp_id: 1, chunks: 0, chunk_tokens: 8, file_a: String::new(), file_b: String::new() });
        assert_eq!((c2.chunks, c2.chunk_tokens), (1, 8));
        // Stored bad fields fall back per field.
        let g = experiment_form_from_json(r#"{"expId":14,"chunks":0,"chunkTokens":20,"fileA":"keep.tokens","fileB":"  "}"#);
        assert_eq!((g.exp_id, g.chunks, g.chunk_tokens, g.file_a.as_str(), g.file_b.as_str()), (1, 4, 16, "keep.tokens", ""));
        assert_eq!(experiment_form_from_json(r#"{"chunks":5000}"#).chunks, 256);
        assert_eq!(experiment_form_from_json(r#"{"chunks":-3}"#).chunks, 4);
        let h = experiment_form_from_json(&format!(r#"{{"fileA":"  {}  "}}"#, long(EXP_MAX_KEY_LEN + 50, "x")));
        assert_eq!(h.file_a.chars().count(), EXP_MAX_KEY_LEN);
        for bad in [r#"{"fileA":null}"#, r#"{"fileA":7}"#, r#"{"fileA":true}"#] {
            assert_eq!(experiment_form_from_json(bad).file_a, "");
        }
        // Every catalog id is accepted; clamped() = from_json(to_json()) for a bad setup.
        for id in EXPERIMENT_IDS {
            let e = ExperimentForm { exp_id: id, ..d.clone() };
            assert_eq!(experiment_form_clamped(&e).exp_id, id);
            assert_eq!(experiment_form_from_json(&experiment_form_to_json(&e)).exp_id, id);
        }
        assert_eq!(experiment_form_clamped(&ExperimentForm { exp_id: 13, chunks: 128, chunk_tokens: 32, ..d.clone() }).exp_id, 13);
        let round = experiment_form_from_json(&experiment_form_to_json(&ExperimentForm { exp_id: 99, chunks: 999, chunk_tokens: 33, file_a: "  a  ".to_string(), file_b: String::new() }));
        assert_eq!(round, experiment_form_clamped(&ExperimentForm { exp_id: 99, chunks: 999, chunk_tokens: 33, file_a: "  a  ".to_string(), file_b: String::new() }));
    }

    #[test]
    fn org_json_number_and_string_rules_are_pinned() {
        // optInt: JSON numbers and string values follow org.json 20240303 (probed jar):
        // decimals truncate toward zero, big integers wrap to their low 32 bits; a plain
        // integer string must be -?(0|[1-9][0-9]*); strings with '.' or an exponent use
        // BigDecimal (trailing dot allowed, leading zeros allowed), and a scale beyond an
        // i32 retries Double (huge negative exponent -> 0, huge positive -> fallback).
        // All asserted on maxChunks (0..1,000,000; default 4).
        assert_eq!(training_form_from_json(r#"{"maxChunks":"04"}"#).max_chunks, 4);
        assert_eq!(training_form_from_json(r#"{"maxChunks":"00"}"#).max_chunks, 4);
        assert_eq!(training_form_from_json(r#"{"maxChunks":"-04"}"#).max_chunks, 4);
        assert_eq!(training_form_from_json(r#"{"maxChunks":"-00"}"#).max_chunks, 4);
        assert_eq!(training_form_from_json(r#"{"maxChunks":"01"}"#).max_chunks, 4);
        assert_eq!(training_form_from_json(r#"{"maxChunks":"00000000000000000005"}"#).max_chunks, 4);
        assert_eq!(training_form_from_json(r#"{"maxChunks":"5."}"#).max_chunks, 5);
        assert_eq!(training_form_from_json(r#"{"maxChunks":"4.e1"}"#).max_chunks, 40);
        assert_eq!(training_form_from_json(r#"{"maxChunks":"04.5"}"#).max_chunks, 4);
        assert_eq!(training_form_from_json(r#"{"maxChunks":"-04.5"}"#).max_chunks, 4);
        assert_eq!(training_form_from_json(r#"{"maxChunks":"01e1"}"#).max_chunks, 10);
        assert_eq!(training_form_from_json(r#"{"maxChunks":"004e1"}"#).max_chunks, 40);
        assert_eq!(training_form_from_json(r#"{"maxChunks":"45.e-1"}"#).max_chunks, 4);
        assert_eq!(training_form_from_json(r#"{"maxChunks":"0."}"#).max_chunks, 0);
        assert_eq!(training_form_from_json(r#"{"maxChunks":"-0"}"#).max_chunks, 0);
        assert_eq!(training_form_from_json(r#"{"maxChunks":"-0."}"#).max_chunks, 0);
        assert_eq!(training_form_from_json(r#"{"maxChunks":"1e2"}"#).max_chunks, 100);
        assert_eq!(training_form_from_json(r#"{"maxChunks":"1e02"}"#).max_chunks, 100);
        assert_eq!(training_form_from_json(r#"{"maxChunks":"1e000000000000000000000000002"}"#).max_chunks, 100);
        assert_eq!(training_form_from_json(r#"{"maxChunks":".4"}"#).max_chunks, 4);
        assert_eq!(training_form_from_json(r#"{"maxChunks":"4.e"}"#).max_chunks, 4);
        assert_eq!(training_form_from_json(r#"{"maxChunks":"4e+"}"#).max_chunks, 4);
        assert_eq!(training_form_from_json(r#"{"maxChunks":"1e-3000000000"}"#).max_chunks, 0);
        assert_eq!(training_form_from_json(r#"{"maxChunks":"4e-3000000000"}"#).max_chunks, 0);
        assert_eq!(training_form_from_json(r#"{"maxChunks":"1e-99999999999999999999"}"#).max_chunks, 0);
        assert_eq!(training_form_from_json(r#"{"maxChunks":"0e3000000000"}"#).max_chunks, 0);
        assert_eq!(training_form_from_json(r#"{"maxChunks":"1e3000000000"}"#).max_chunks, 4);
        assert_eq!(training_form_from_json(r#"{"maxChunks":"4.0e3000000000"}"#).max_chunks, 4);
        assert_eq!(training_form_from_json(r#"{"maxChunks":"1e2147483648"}"#).max_chunks, 0);
        assert_eq!(training_form_from_json(r#"{"maxChunks":"1e2147483649"}"#).max_chunks, 4);
        assert_eq!(training_form_from_json(r#"{"maxChunks":"1e-2147483648"}"#).max_chunks, 0);
        assert_eq!(training_form_from_json(r#"{"maxChunks":"1e99999999999999999999"}"#).max_chunks, 4);
        assert_eq!(training_form_from_json(r#"{"maxChunks":" 4"}"#).max_chunks, 4);
        assert_eq!(training_form_from_json(r#"{"maxChunks":"+4"}"#).max_chunks, 4);
        assert_eq!(training_form_from_json(r#"{"maxChunks":"0x4"}"#).max_chunks, 4);
        assert_eq!(training_extras_from_json(r#"{"scope":"4"}"#).scope, 4);
        assert_eq!(training_extras_from_json(r#"{"scope":" 4"}"#).scope, 0);
        assert_eq!(training_extras_from_json(r#"{"scope":"+4"}"#).scope, 0);
        assert_eq!(training_extras_from_json(r#"{"scope":4.9}"#).scope, 4);
        assert_eq!(training_extras_from_json(r#"{"scope":4.0}"#).scope, 4);
        assert_eq!(training_extras_from_json(r#"{"scope":true}"#).scope, 0);
        assert_eq!(vocabulary_form_from_json(r#"{"sampleIndex":"0"}"#).sample_index, 0);
        assert_eq!(vocabulary_form_from_json(r#"{"sampleIndex":"1e0"}"#).sample_index, 1);
        assert_eq!(vocabulary_form_from_json(r#"{"sampleIndex":"0x1"}"#).sample_index, 1);
        assert_eq!(training_form_from_json(r#"{"chunkTokens":"32"}"#).chunk_tokens, 32);
        assert_eq!(training_form_from_json(r#"{"chunkTokens":32.9}"#).chunk_tokens, 32);
        assert_eq!(training_form_from_json(r#"{"chunkTokens":33.9}"#).chunk_tokens, 16);
        assert_eq!(training_form_from_json(r#"{"maxChunks":5.9}"#).max_chunks, 5);
        assert_eq!(training_form_from_json(r#"{"maxChunks":5000000000}"#).max_chunks, TRAIN_MAX_CHUNKS_LIMIT);
        // 4,294,967,297 = 2^32 + 1 wraps to 1 chunk.
        assert_eq!(training_form_from_json(r#"{"maxChunks":4294967297}"#).max_chunks, 1);
        // Decimals keep their exact text: 10^30 mod 2^32 = 2^30 = 1,073,741,824 (a positive
        // 32-bit int), 10^32 mod 2^32 = 0, and 1e400 gives 0 — all like BigDecimal.intValue().
        assert_eq!(training_extras_from_json(r#"{"maxTokens":1e30}"#).max_tokens, 64);
        assert_eq!(training_extras_from_json(r#"{"scope":1e30}"#).scope, 0);
        assert_eq!(training_form_from_json(r#"{"chunkTokens":1e30}"#).chunk_tokens, 16);
        assert_eq!(training_form_from_json(r#"{"maxChunks":1e30}"#).max_chunks, TRAIN_MAX_CHUNKS_LIMIT);
        assert_eq!(training_form_from_json(r#"{"maxChunks":1e32}"#).max_chunks, 0);
        assert_eq!(training_extras_from_json(r#"{"maxTokens":1e400}"#).max_tokens, 8);
        assert_eq!(training_extras_from_json(r#"{"maxTokens":-1e30}"#).max_tokens, 8);
        assert_eq!(training_extras_from_json(r#"{"scope":-1e30}"#).scope, 0);
        assert_eq!(experiment_form_from_json(r#"{"chunks":1e30}"#).chunks, 256);
        assert_eq!(experiment_form_from_json(r#"{"chunks":1e9}"#).chunks, 256);
        assert_eq!(experiment_form_from_json(r#"{"expId":1e0}"#).exp_id, 1);
        assert_eq!(experiment_form_from_json(r#"{"chunks":4294967297}"#).chunks, 1);
        assert_eq!(vocabulary_form_from_json(r#"{"sampleIndex":1e0}"#).sample_index, 1);
        assert_eq!(vocabulary_form_from_json(r#"{"sampleIndex":1.9}"#).sample_index, 1);
        assert_eq!(vocabulary_form_from_json(r#"{"sampleIndex":2.9}"#).sample_index, 2);
        assert_eq!(experiment_form_from_json(r#"{"chunks":"8"}"#).chunks, 8);
        // optBoolean: a boolean or the strings "true"/"false" ignoring case; anything else falls back.
        let t = training_form_from_json(r#"{"recurrent":"false","acl":"TRUE","mtp":"yes","engram":1}"#);
        assert!(!t.recurrent);
        assert!(t.acl);
        assert!(t.mtp);
        assert!(t.engram);
        // optString: only an exact optimizer name is kept.
        assert_eq!(training_form_from_json(r#"{"optimizer":5}"#).optimizer, "diode");
        assert_eq!(training_form_from_json(r#"{"optimizer":" pbf "}"#).optimizer, "diode");
    }

    #[test]
    fn utf16_cuts_end_in_replacement_char() {
        // 199 characters + emoji cut at 200 UTF-16 units ends in U+FFFD, like the other modules.
        let long = format!("{}😀", "x".repeat(199));
        let f = datasets_form_from_json(&format!(r#"{{"query":"{}","datasetId":"{}"}}"#, long, long));
        assert_eq!(f.query.encode_utf16().count(), DATASETS_MAX_QUERY_LEN);
        assert!(f.query.ends_with('\u{FFFD}'));
        assert_eq!(f.dataset_id.encode_utf16().count(), DATASETS_MAX_ID_LEN);
        assert!(f.dataset_id.ends_with('\u{FFFD}'));
        let long_key = format!("{}😀", "k".repeat(EXTRAS_MAX_KEY_LEN - 1));
        let e = training_extras_from_json(&format!(r#"{{"tokenKey":"{}","prompt":"{}"}}"#, long_key, format!("{}😀", "p".repeat(EXTRAS_MAX_PROMPT_LEN - 1))));
        assert_eq!(e.token_key.encode_utf16().count(), EXTRAS_MAX_KEY_LEN);
        assert!(e.token_key.ends_with('\u{FFFD}'));
        assert_eq!(e.prompt.encode_utf16().count(), EXTRAS_MAX_PROMPT_LEN);
        assert!(e.prompt.ends_with('\u{FFFD}'));
        let cut_prompt = training_extras_clamped(&TrainingExtras { prompt: format!("{}😀", "p".repeat(EXTRAS_MAX_PROMPT_LEN - 1)), ..TrainingExtras::default() });
        assert_eq!(cut_prompt.prompt.encode_utf16().count(), EXTRAS_MAX_PROMPT_LEN);
        assert!(cut_prompt.prompt.ends_with('\u{FFFD}'));
        // A short emoji pair is not cut.
        assert_eq!(datasets_form_from_json(r#"{"query":"q😀"}"#).query, "q😀");
    }
}
