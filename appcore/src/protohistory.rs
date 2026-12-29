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
//! Since v1.49.41 the core also writes the run history as CSV (`csv`, [CSV_HEADER]), and since
//! v1.49.43 it reads that CSV back ([import_csv]): the exported `.csv` file can be imported as
//! the run history of another device. The two directions share [CSV_COLUMNS], so a CSV file
//! exported here imports back to the same 17-field entries.
//!
//! Since v1.50.0 [merge_json] adds an imported history array to the stored one: the stored
//! entries are kept, an imported entry that matches a kept entry is skipped (the same canonical
//! 17 fields since v1.50.1, so a legacy 13-field entry matches its imported row), the result is
//! ordered newest first by `time` and keeps at most `MAX` entries. The returned count is the
//! number of imported entries in that result.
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

/// Entries of a history array text; an invalid or non-array text counts as empty.
fn array_of(text: &str) -> Vec<Value> {
    match serde_json::from_str::<Value>(text) {
        Ok(Value::Array(a)) => a,
        _ => Vec::new(),
    }
}

/// Canonical 17-field form of a history entry (v1.50.1): the readers of [entry_value] with time
/// fallback 0. A legacy 13-field entry and an imported row whose probe fields are the defaults
/// have the same canonical form, and numbers written differently (`9`, `9.0`) compare equal.
/// `None` for a non-object value or a non-finite double.
fn canonical_entry(v: &Value) -> Option<Value> {
    match v {
        Value::Object(o) => entry_value(o, 0),
        _ => None,
    }
}

/// True when [a] matches an entry already kept: the same canonical 17-field form when both are
/// objects ([canonical_entry]), else the same JSON value.
fn already_kept(kept: &[(Value, bool)], a: &Value) -> bool {
    let ca = canonical_entry(a);
    kept.iter().any(|(k, _)| match (ca.as_ref(), canonical_entry(k)) {
        (Some(x), Some(y)) => *x == y,
        _ => *k == *a,
    })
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
    let old = array_of(old_array_json);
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
    let entries = array_of(history_json);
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

/// Error text for one imported run: `Run 3: …` (the run number counts data rows, 1 = the first
/// row after the header; the header is row 0).
fn run_error(run: usize, what: String) -> String {
    format!("Run {}: {}", run, what)
}

/// A cell text cut to 24 characters for an error message (a long bad cell does not flood it).
fn short_cell(s: &str) -> String {
    if s.chars().count() <= 24 {
        s.to_string()
    } else {
        let mut t: String = s.chars().take(24).collect();
        t.push('\u{2026}');
        t
    }
}

/// CSV text as records of cells (RFC 4180): fields are separated by `,`, records by LF, CRLF or
/// CR, a field is quoted when it starts with `"` (`""` inside a quoted field is one `"`), and a
/// quoted field may hold commas and line breaks. A quote inside an unquoted field is a literal, and
/// text after a closing quote is appended (lenient, like common spreadsheet exports). Blank lines
/// (a record with one empty cell) are dropped, and a leading UTF-8 byte-order mark is skipped.
pub(crate) fn csv_records(text: &str) -> Vec<Vec<String>> {
    let text = text.strip_prefix('\u{feff}').unwrap_or(text);
    let mut out: Vec<Vec<String>> = Vec::new();
    let mut rec: Vec<String> = Vec::new();
    let mut cell = String::new();
    let mut started = false;
    let mut in_quotes = false;
    let mut after_quote = false;
    let mut it = text.chars().peekable();
    while let Some(c) = it.next() {
        if in_quotes {
            if c == '"' {
                if it.peek() == Some(&'"') {
                    it.next();
                    cell.push('"');
                } else {
                    in_quotes = false;
                    after_quote = true;
                }
            } else {
                cell.push(c);
            }
            continue;
        }
        match c {
            '"' if cell.is_empty() && !after_quote => {
                in_quotes = true;
                started = true;
            }
            ',' => {
                rec.push(std::mem::take(&mut cell));
                after_quote = false;
                started = true;
            }
            '\r' | '\n' => {
                if c == '\r' && it.peek() == Some(&'\n') {
                    it.next();
                }
                if started || !cell.is_empty() || !rec.is_empty() {
                    rec.push(std::mem::take(&mut cell));
                    if !(rec.len() == 1 && rec[0].is_empty()) {
                        out.push(std::mem::take(&mut rec));
                    } else {
                        rec.clear();
                    }
                }
                started = false;
                after_quote = false;
            }
            _ => {
                cell.push(c);
                started = true;
                after_quote = false;
            }
        }
    }
    if started || !cell.is_empty() || !rec.is_empty() {
        rec.push(cell);
        if !(rec.len() == 1 && rec[0].is_empty()) {
            out.push(rec);
        }
    }
    out
}

/// One whole-number cell of an imported run: trimmed; empty, not a whole number, negative or
/// above [hi] gives the row error. Every whole-number column (times, counts, the vocabulary
/// mask and the probe index) starts at 0; the export never writes a negative value.
fn import_int(cell: &str, run: usize, col: &str, hi: i64) -> Result<i64, String> {
    let t = cell.trim();
    if t.is_empty() {
        return Err(run_error(run, format!("{} is empty", col)));
    }
    let v: i64 = t.parse().map_err(|_| run_error(run, format!("{} \"{}\" is not a whole number", col, short_cell(t))))?;
    if v < 0 {
        return Err(run_error(run, format!("{} cannot be negative", col)));
    }
    if v > hi {
        return Err(run_error(run, format!("{} {} is out of range", col, t)));
    }
    Ok(v)
}

/// One whole-number cell whose empty cell is a default (`probe_tokens` = 0 and
/// `probe_start_token` = -1, the two columns the export leaves empty when there is no value):
/// empty gives [empty], otherwise [import_int] (0 or more, at most [hi]).
fn import_opt_int(cell: &str, run: usize, col: &str, empty: i64, hi: i64) -> Result<i64, String> {
    if cell.trim().is_empty() {
        Ok(empty)
    } else {
        import_int(cell, run, col, hi)
    }
}

/// One decimal cell of an imported run: trimmed; empty gives [empty] (-1.0 for a not-measured
/// value, 0.0 for a rate). Otherwise a finite number; with [non_negative] a value below 0 gives
/// the error `cannot be negative` (the export never writes a negative measured value).
fn import_double(cell: &str, run: usize, col: &str, empty: f64, non_negative: bool) -> Result<f64, String> {
    let t = cell.trim();
    if t.is_empty() {
        return Ok(empty);
    }
    let v: f64 = t.parse().map_err(|_| run_error(run, format!("{} \"{}\" is not a number", col, short_cell(t))))?;
    if !v.is_finite() {
        return Err(run_error(run, format!("{} \"{}\" is not a finite number", col, short_cell(t))));
    }
    if non_negative && v < 0.0 {
        return Err(run_error(run, format!("{} cannot be negative", col)));
    }
    Ok(v)
}

/// One imported cell as its JSON value, read by the column [kind] of [CSV_COLUMNS] (v1.49.44):
/// the one place that turns a CSV cell into an entry field. Whole-number columns (`Long`, `Int`)
/// take 0 or more; measured values take empty (= -1.0) or 0 or more; the rate takes empty
/// (= 0.0) or any finite number; `probe_tokens` takes empty (= 0) or 0 or more;
/// `probe_start_token` takes empty (= -1) or 0 or more; text cells are kept as they are.
fn import_cell(cell: &str, run: usize, col: &str, kind: CsvKind) -> Result<Value, String> {
    Ok(match kind {
        CsvKind::Long(_) => Value::Number(import_int(cell, run, col, i64::MAX)?.into()),
        CsvKind::Int(_) => Value::Number((import_int(cell, run, col, i32::MAX as i64)? as i32).into()),
        CsvKind::Text => Value::String(cell.to_string()),
        // import_double returns a finite number only, so Value::from makes a JSON number.
        CsvKind::Measured => Value::from(import_double(cell, run, col, -1.0, true)?),
        CsvKind::Rate => Value::from(import_double(cell, run, col, 0.0, false)?),
        CsvKind::Positive => Value::Number((import_opt_int(cell, run, col, 0, i32::MAX as i64)? as i32).into()),
        CsvKind::Index => Value::Number(import_opt_int(cell, run, col, -1, i64::MAX)?.into()),
    })
}

/// Run-history array JSON text imported from a run-history CSV text ([csv] output, v1.49.43).
///
/// The first record must be the [CSV_HEADER] column names in order (spaces around a name are
/// ignored); then each record is one history entry of the 17 fields of [CSV_COLUMNS], read by
/// the same kinds the export writes ([import_cell]): whole-number cells (`time_ms`,
/// `budget_chunks`, `resumed_tokens`, `trained_tokens`, `vocab_loss_mask`: 0 or more;
/// `probe_tokens`: empty = 0, else 0 or more; `probe_start_token`: empty = -1, else 0 or more),
/// measured cells (`loss`, `loss_next`, `top1_acc`, `eval_nll`, `probe_before_nll`,
/// `probe_after_nll`: empty = not measured = -1.0, else 0 or more), the rate `tokens_per_sec`
/// (empty = 0.0, else any finite number) and text cells kept as they are (RFC 4180 quotes
/// removed). Rows stay in file order (the export writes newest first) and are stored as JSON
/// objects with the 17 entry keys of [entry_value], so `csv` of the result gives the imported
/// text back. Blank lines are skipped.
///
/// Errors are plain texts for the user and name the problem: `The file is empty`, `The first row
/// is not the run-history CSV header (17 columns, time_ms first)`, `The file holds no runs`,
/// `The file holds N runs; the run history keeps at most 32`, or `Run N: …` for a row with the
/// wrong field count, an empty whole number, a number that is not valid, a negative whole
/// number or measured value, or a value out of range.
pub fn import_csv(text: &str) -> Result<String, String> {
    let records = csv_records(text);
    let Some(header) = records.first() else {
        return Err("The file is empty".to_string());
    };
    let want: Vec<&str> = CSV_COLUMNS.iter().map(|c| c.0).collect();
    let got: Vec<&str> = header.iter().map(|s| s.trim()).collect();
    if got != want {
        return Err(format!("The first row is not the run-history CSV header ({} columns, {} first)", CSV_COLUMNS.len(), CSV_COLUMNS[0].0));
    }
    let rows = &records[1..];
    if rows.is_empty() {
        return Err("The file holds no runs".to_string());
    }
    if rows.len() > MAX {
        return Err(format!("The file holds {} runs; the run history keeps at most {}", rows.len(), MAX));
    }
    let mut entries = Vec::with_capacity(rows.len());
    for (ri, row) in rows.iter().enumerate() {
        let run = ri + 1;
        if row.len() != CSV_COLUMNS.len() {
            return Err(run_error(run, format!("{} fields found, {} are needed", row.len(), CSV_COLUMNS.len())));
        }
        let mut m = Map::new();
        for (ci, &(col, key, kind)) in CSV_COLUMNS.iter().enumerate() {
            m.insert(key.to_string(), import_cell(row[ci].as_str(), run, col, kind)?);
        }
        entries.push(Value::Object(m));
    }
    Ok(Value::Array(entries).to_string())
}

/// Merged run-history array JSON text of the stored history and an imported one (v1.50.0).
///
/// Every entry of [stored_array_json] is kept; an entry of [imported_array_json] is dropped
/// when it matches a kept entry (a stored entry or an earlier imported entry): the same
/// canonical 17-field form when both are objects ([canonical_entry]), so a legacy 13-field entry
/// matches an imported row with default probe fields and `9` matches `9.0` (v1.50.1), else the
/// same JSON value. Merging the same CSV file twice adds nothing. The kept entries are sorted by
/// `time` (newest first; `opt_long(o, "time", 0)`, a non-object or timeless entry counts as time
/// 0) with a stable sort, so an equal time keeps the stored entry before the imported one; at
/// most `MAX` entries are kept (the oldest are dropped). An invalid or non-array text counts as
/// empty, like [append_json]. Returns the merged array text and the number of imported entries
/// in the result: `0` when every imported entry was a duplicate or older than the kept runs.
pub fn merge_json(stored_array_json: &str, imported_array_json: &str) -> (String, usize) {
    fn time_of(v: &Value) -> i64 {
        match v {
            Value::Object(o) => opt_long(o, "time", 0),
            _ => 0,
        }
    }
    let stored = array_of(stored_array_json);
    let imported = array_of(imported_array_json);
    let mut kept: Vec<(Value, bool)> = Vec::with_capacity(stored.len() + imported.len());
    for v in stored {
        kept.push((v, false));
    }
    for v in imported {
        if !already_kept(&kept, &v) {
            kept.push((v, true));
        }
    }
    kept.sort_by(|a, b| time_of(&b.0).cmp(&time_of(&a.0)));
    kept.truncate(MAX);
    let added = kept.iter().filter(|(_, imp)| *imp).count();
    let out: Vec<Value> = kept.into_iter().map(|(v, _)| v).collect();
    (Value::Array(out).to_string(), added)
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

    #[test]
    fn import_csv_round_trips_the_exported_history() {
        // Two full runs, a minimal run and a run with commas, quotes and a line break in its text
        // cells: export, import and export again give the same entries and the same CSV text.
        let full = r#"{"status":"ready","finishedAt":1404,"budgetChunks":32,"startWeights":"checkpoint","resumedFrom":"proto_1225_110754","resumedTokens":512,"trainedTokens":512,"loss":18.719,"lossNext":12.041,"top1Acc":0.021,"tokensPerSec":2.39,"evalNll":12.344,"vocabLossMask":11262,"checkpoint":"proto_1225_140008","probeBeforeNll":9.282,"probeAfterNll":9.191,"probeTokens":128,"probeStartToken":1024}"#;
        let tricky = r#"{"status":"ready","finishedAt":1700000000123,"budgetChunks":128,"startWeights":"checkpoint","resumedFrom":"a,b","resumedTokens":9223372036854775807,"trainedTokens":2048,"loss":0,"lossNext":0,"top1Acc":0,"tokensPerSec":1e-7,"evalNll":0,"vocabLossMask":11262,"checkpoint":"my \"run\", 1\nline two","probeBeforeNll":0,"probeAfterNll":0,"probeTokens":1,"probeStartToken":0}"#;
        let zeros = r#"{"status":"ready","finishedAt":5,"budgetChunks":4096,"startWeights":"fresh","loss":-1,"lossNext":-1,"top1Acc":-1,"tokensPerSec":1e20,"evalNll":-1,"probeBeforeNll":-1,"probeAfterNll":-1,"probeTokens":0,"probeStartToken":-1}"#;
        let mut h = append_json("[]", full, 0).unwrap();
        h = append_json(&h, tricky, 0).unwrap();
        h = append_json(&h, zeros, 0).unwrap();
        h = append_json(&h, "{}", 7000).unwrap();
        let csv_out = csv(&h);
        let back = import_csv(&csv_out).unwrap();
        assert_eq!(list(&back), list(&h));
        assert_eq!(csv(&back), csv_out);
        let rows = list(&back);
        assert_eq!(rows.len(), 4);
        // Rows stay in file order: the newest entry first ("{}" with time 7000), then zeros, tricky, full.
        let r0 = rows[2].as_object().unwrap();
        assert_eq!(num(r0, "loss"), 0.0);
        assert_eq!(num(r0, "tokensPerSec"), 1e-7);
        assert_eq!(int(r0, "resumedTokens"), i64::MAX);
        assert_eq!(text(r0, "resumedFrom"), "a,b");
        assert_eq!(text(r0, "checkpoint"), "my \"run\", 1\nline two");
        let r1 = rows[1].as_object().unwrap();
        assert_eq!(num(r1, "loss"), -1.0);
        assert_eq!(int(r1, "probeTokens"), 0);
        assert_eq!(int(r1, "probeStartToken"), -1);
        assert_eq!(num(r1, "tokensPerSec"), 1e20);
        let r3 = rows[0].as_object().unwrap();
        assert_eq!(int(r3, "time"), 7000);
        assert_eq!(num(r3, "loss"), -1.0);
        assert_eq!(text(r3, "checkpoint"), "");
    }

    #[test]
    fn import_csv_accepts_crlf_bom_spaces_and_quoted_cells() {
        // CRLF line ends, a byte-order mark, no final newline, spaces around number cells and a
        // quoted cell with an embedded comma, quotes and CRLF inside the quotes.
        let row1 = "1, 32 ,fresh,, 0 ,512,15.3133,9.16246,0.0195312,3.71408,9.01485,11262,\"ck, \"\"x\"\"\r\nline\",10.0393,9.01485,128,512";
        let row2 = "2,32,checkpoint,proto_a,512,512,,,,,,0,proto_b,,,,";
        let csv_in = format!("\u{feff}{}\r\n{}\r\n\r\n{}\r\n\r\n", CSV_HEADER, row1, row2);
        let rows = list(&import_csv(&csv_in).unwrap());
        assert_eq!(rows.len(), 2);
        let r0 = rows[0].as_object().unwrap();
        assert_eq!(int(r0, "time"), 1);
        assert_eq!(int(r0, "budgetChunks"), 32);
        assert_eq!(int(r0, "trainedTokens"), 512);
        assert_eq!(text(r0, "checkpoint"), "ck, \"x\"\r\nline");
        assert_eq!(num(r0, "tokensPerSec"), 3.71408);
        assert_eq!(int(r0, "probeTokens"), 128);
        let r1 = rows[1].as_object().unwrap();
        assert_eq!(text(r1, "startWeights"), "checkpoint");
        assert_eq!(text(r1, "resumedFrom"), "proto_a");
        assert_eq!(num(r1, "loss"), -1.0);
        assert_eq!(num(r1, "lossNext"), -1.0);
        assert_eq!(num(r1, "tokensPerSec"), 0.0);
        assert_eq!(text(r1, "checkpoint"), "proto_b");
        assert_eq!(int(r1, "probeTokens"), 0);
        assert_eq!(int(r1, "probeStartToken"), -1);
        // Exporting the imported rows again gives the header and rows that import back the same.
        let again = csv(&import_csv(&csv_in).unwrap());
        assert!(again.starts_with(&format!("{}\n", CSV_HEADER)));
        assert!(again.ends_with('\n'));
        assert_eq!(list(&import_csv(&again).unwrap()), rows);
        // The low-level reader: blank lines dropped, CR alone ends a record, a quoted field at EOF.
        assert_eq!(csv_records("\n\na,b\r\n\r\nc,\"d\ne\""), vec![vec!["a".to_string(), "b".to_string()], vec!["c".to_string(), "d\ne".to_string()]]);
        assert_eq!(csv_records("x\ry"), vec![vec!["x".to_string()], vec!["y".to_string()]]);
        assert_eq!(csv_records("\"a\"\"b\"").len(), 1);
        assert_eq!(csv_records("\"a\"\"b\"")[0][0], "a\"b");
    }

    #[test]
    fn import_csv_explains_what_is_wrong() {
        let header = CSV_HEADER;
        let base: [&str; 17] = ["1", "32", "fresh", "", "0", "512", "15.3133", "9.16246", "0.0195312", "3.71408", "9.01485", "11262", "proto_a", "10.0393", "9.01485", "128", "512"];
        let err = |t: &str| import_csv(t).unwrap_err();
        let with = |i: usize, v: &str| -> String {
            let mut c = base;
            c[i] = v;
            format!("{}\n{}\n", header, c.join(","))
        };
        assert_eq!(err(""), "The file is empty");
        assert_eq!(err("\u{feff}\n\n\r\n"), "The file is empty");
        assert_eq!(err("time_ms,loss\n1,2\n"), "The first row is not the run-history CSV header (17 columns, time_ms first)");
        let short_hdr = header.rsplit_once(',').unwrap().0;
        assert_eq!(err(&format!("{}\n{}\n", short_hdr, base.join(","))), "The first row is not the run-history CSV header (17 columns, time_ms first)");
        assert_eq!(err(&format!("{}\n", header)), "The file holds no runs");
        // Spaces around a header name are ignored.
        let spaced = header.split(',').map(|s| format!(" {} ", s)).collect::<Vec<_>>().join(",");
        assert_eq!(list(&import_csv(&format!("{}\n{}\n", spaced, base.join(","))).unwrap()).len(), 1);
        // Whole-number cells: empty, not a whole number, negative (0 is the floor for every
        // whole-number column since v1.49.44), out of range.
        assert_eq!(err(&with(0, "")), "Run 1: time_ms is empty");
        assert_eq!(err(&with(0, "1.5")), "Run 1: time_ms \"1.5\" is not a whole number");
        assert_eq!(err(&with(0, "-5")), "Run 1: time_ms cannot be negative");
        assert_eq!(err(&with(1, "x")), "Run 1: budget_chunks \"x\" is not a whole number");
        assert_eq!(err(&with(1, "-1")), "Run 1: budget_chunks cannot be negative");
        assert_eq!(err(&with(1, "3000000000")), "Run 1: budget_chunks 3000000000 is out of range");
        assert_eq!(err(&with(4, "-512")), "Run 1: resumed_tokens cannot be negative");
        assert_eq!(err(&with(5, "-7")), "Run 1: trained_tokens cannot be negative");
        assert_eq!(err(&with(5, "9223372036854775808")), "Run 1: trained_tokens \"9223372036854775808\" is not a whole number");
        assert_eq!(err(&with(11, "-11262")), "Run 1: vocab_loss_mask cannot be negative");
        // Measured cells: not a number, not finite, negative.
        assert_eq!(err(&with(6, "abc")), "Run 1: loss \"abc\" is not a number");
        assert_eq!(err(&with(6, "-0.5")), "Run 1: loss cannot be negative");
        assert_eq!(err(&with(6, "1e400")), "Run 1: loss \"1e400\" is not a finite number");
        assert_eq!(err(&with(6, "NaN")), "Run 1: loss \"NaN\" is not a finite number");
        assert_eq!(err(&with(13, "-")), "Run 1: probe_before_nll \"-\" is not a number");
        // The rate takes any finite number; probe_tokens and probe_start_token start at 0.
        assert!(import_csv(&with(9, "-1")).is_ok());
        assert_eq!(err(&with(9, "fast")), "Run 1: tokens_per_sec \"fast\" is not a number");
        assert_eq!(err(&with(15, "-1")), "Run 1: probe_tokens cannot be negative");
        assert_eq!(err(&with(15, "1.5")), "Run 1: probe_tokens \"1.5\" is not a whole number");
        assert_eq!(err(&with(16, "-2")), "Run 1: probe_start_token cannot be negative");
        // A row with the wrong field count names its run; the run number counts data rows.
        let bad = format!("{}\n{}\n1,2,3\n{}\n", header, base.join(","), base.join(","));
        assert_eq!(err(&bad), "Run 2: 3 fields found, 17 are needed");
        let mut c = base;
        c[6] = "x";
        let three = format!("{}\n{}\n{}\n{}\n", header, base.join(","), base.join(","), c.join(","));
        assert_eq!(err(&three), "Run 3: loss \"x\" is not a number");
        // A long bad cell is cut to 24 characters in the message.
        let mut c = base;
        c[6] = "abcdefghijklmnopqrstuvwxyz0123456789";
        assert_eq!(err(&format!("{}\n{}\n", header, c.join(","))), "Run 1: loss \"abcdefghijklmnopqrstuvwx\u{2026}\" is not a number");
        // 32 runs import; 33 are refused with the limit.
        let row = base.join(",");
        let rows32 = vec![row.as_str(); MAX].join("\n");
        assert_eq!(list(&import_csv(&format!("{}\n{}\n", header, rows32)).unwrap()).len(), MAX);
        let rows33 = vec![row.as_str(); MAX + 1].join("\n");
        assert_eq!(err(&format!("{}\n{}\n", header, rows33)), "The file holds 33 runs; the run history keeps at most 32");
    }

    #[test]
    fn merge_adds_imported_runs_newest_first_without_duplicates() {
        // Stored history in an old order (s1 older than s2); the imported file holds i3 (200),
        // a copy of s2 (300, a duplicate) and i4 (300, the same time as s2).
        let row = |t: i64, name: &str| format!("{t},32,fresh,,0,512,15.5,9.5,0.02,3.5,9.2,11262,{name},,,,");
        let stored = import_csv(&format!("{}\n{}\n{}\n", CSV_HEADER, row(100, "s1"), row(300, "s2"))).unwrap();
        let imported = import_csv(&format!("{}\n{}\n{}\n{}\n", CSV_HEADER, row(200, "i3"), row(300, "s2"), row(300, "i4"))).unwrap();
        let (merged, added) = merge_json(&stored, &imported);
        assert_eq!(added, 2);
        let rows = list(&merged);
        let names: Vec<&str> = rows.iter().map(|v| text(v.as_object().unwrap(), "checkpoint")).collect();
        // Newest first; the equal time keeps the stored entry s2 before the imported i4.
        assert_eq!(names, vec!["s2", "i4", "i3", "s1"]);
        // Merging the same file again adds nothing and keeps the same entries.
        let (again, added_again) = merge_json(&merged, &imported);
        assert_eq!(added_again, 0);
        assert_eq!(list(&again), rows);
    }

    #[test]
    fn merge_caps_at_thirty_two_and_counts_only_kept_imports() {
        let row = |t: i64, name: &str| format!("{t},32,fresh,,0,512,15.5,9.5,0.02,3.5,9.2,11262,{name},,,,");
        // Stored: 32 runs, times 1..=32 (newest 32, oldest 1).
        let stored_rows: Vec<String> = (1..=MAX as i64).map(|t| row(t, &format!("s{t}"))).collect();
        let stored = import_csv(&format!("{}\n{}\n", CSV_HEADER, stored_rows.join("\n"))).unwrap();
        // Imported: 34 and 33 (newer than every stored run) and 0 (older than all).
        let imported = import_csv(&format!("{}\n{}\n{}\n{}\n", CSV_HEADER, row(34, "a"), row(33, "b"), row(0, "old"))).unwrap();
        let (merged, added) = merge_json(&stored, &imported);
        assert_eq!(added, 2);
        let rows = list(&merged);
        assert_eq!(rows.len(), MAX);
        let names: Vec<&str> = rows.iter().map(|v| text(v.as_object().unwrap(), "checkpoint")).collect();
        assert_eq!(names[0], "a");
        assert_eq!(names[1], "b");
        assert_eq!(names[2], "s32");
        assert_eq!(names[MAX - 1], "s3");
        // The stored runs s2, s1 and the imported old run were dropped by the cap.
        assert!(!names.contains(&"old") && !names.contains(&"s1") && !names.contains(&"s2"));
        // An imported run older than the 32 kept runs adds nothing.
        let older = import_csv(&format!("{}\n{}\n", CSV_HEADER, row(0, "older"))).unwrap();
        let (same, added_older) = merge_json(&merged, &older);
        assert_eq!(added_older, 0);
        assert_eq!(list(&same), rows);
    }

    #[test]
    fn merge_keeps_loose_values_last_and_counts_file_duplicates_once() {
        // Stored history with non-object values and a timeless object, plus one dated entry.
        let dated = entry(r#"{"status":"ready","finishedAt":10,"checkpoint":"d"}"#, 0);
        let stored = Value::Array(vec![
            Value::from(5),
            Value::String("x".to_string()),
            Value::Object(Map::new()),
            Value::Object(dated),
        ])
        .to_string();
        // Imported: one run (time 5) twice: the first is kept, the second equals it.
        let row = "5,32,fresh,,0,512,15.5,9.5,0.02,3.5,9.2,11262,i1,,,,";
        let imported = import_csv(&format!("{}\n{}\n{}\n", CSV_HEADER, row, row)).unwrap();
        let (merged, added) = merge_json(&stored, &imported);
        assert_eq!(added, 1);
        let rows = list(&merged);
        assert_eq!(rows.len(), 5);
        assert_eq!(int(rows[0].as_object().unwrap(), "time"), 10);
        assert_eq!(text(rows[1].as_object().unwrap(), "checkpoint"), "i1");
        // Time 0 entries keep their stored order after the dated ones: 5, "x", {}.
        assert_eq!(rows[2], Value::from(5));
        assert_eq!(rows[3], Value::String("x".to_string()));
        assert_eq!(rows[4], Value::Object(Map::new()));
        // Invalid or non-array texts count as empty, like append_json.
        let (empty, none) = merge_json("nope", "{}");
        assert_eq!(empty, "[]");
        assert_eq!(none, 0);
        let (sorted_stored, none_again) = merge_json(&stored, "[]");
        assert_eq!(none_again, 0);
        assert_eq!(list(&sorted_stored)[0], rows[0]);
    }

    #[test]
    fn merge_matches_legacy_thirteen_field_entries_by_fields() {
        // A stored entry saved before v1.49.25 (13 fields, no probe fields), with the numbers
        // written as integers: plain JSON equality does not match the imported 17-field copy.
        let legacy = r#"{"time":100,"budgetChunks":32,"startWeights":"fresh","resumedFrom":"","resumedTokens":0,"trainedTokens":512,"loss":9,"lossNext":8,"top1Acc":0,"tokensPerSec":3,"evalNll":9,"vocabLossMask":11262,"checkpoint":"legacy"}"#;
        let stored = format!("[{legacy}]");
        let imported = import_csv(&csv(&stored)).unwrap();
        assert_ne!(list(&imported)[0], list(&stored)[0]);
        let (merged, added) = merge_json(&stored, &imported);
        assert_eq!(added, 0);
        // The stored legacy entry stays as it was: 13 keys, not the imported 17-key copy.
        let rows = list(&merged);
        assert_eq!(rows.len(), 1);
        assert_eq!(rows[0], list(&stored)[0]);
        assert_eq!(rows[0].as_object().unwrap().len(), 13);
        // A row with another checkpoint name is a new run; the equal time keeps the stored
        // entry first.
        let other = imported.replacen("\"legacy\"", "\"other\"", 1);
        let (two, added_two) = merge_json(&stored, &other);
        assert_eq!(added_two, 1);
        let rows_two = list(&two);
        assert_eq!(rows_two.len(), 2);
        assert_eq!(text(rows_two[0].as_object().unwrap(), "checkpoint"), "legacy");
        assert_eq!(text(rows_two[1].as_object().unwrap(), "checkpoint"), "other");
    }
}
