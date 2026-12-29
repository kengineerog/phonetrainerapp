//! JNI bridge of the Rust core (`com.iqmax.ima.CoreNative`).
//!
//! Every function returns plain Java types: `Check` rows cross as `String[5]`
//! (title, chip, detail, percent decimal text, level ordinal), see `Check::fields`; hash
//! results cross as `String[3]` (sha256 hex, bytes hashed, error text; empty error = ok);
//! tree rows cross as a flat `String[]`, four strings per file (`hf::tree_row_fields`:
//! path, size decimal text, sha256, `1`/`0`; v1.37.0, flat since v1.37.1); search rows cross
//! as a flat `String[]`, three strings per row (`hfmeta::search_row_fields`: id, downloads,
//! likes), and the metadata as a flat `String[]` (`hfmeta::meta_fields`: id, sha, license,
//! gated, lastModified, downloads, counts and items; empty = parse error; JSON text until
//! v1.40.1, flat since v1.41.0, step 4a); saved Datasets results cross as a flat `String[]` (query, savedAt,
//! row count, then id, downloads, likes per row: `prefs::results_fields`), saved summary and
//! metadata facts as `String[5]` / `String[3]`, and the stored prefs JSON is built from those
//! fields (`prefs.rs`; v1.39.0, step 3c). Saved screen forms cross as flat `String[]` fields and
//! their stored JSON text is built and read by `forms.rs` (five forms, `from_json` returns
//! fields, `*Json` takes fields; the Training engine config takes fields plus `flipScale`;
//! v1.40.0, step 3d). Download status lines cross as plain `String` texts (`download.rs`; v1.42.0,
//! step 4b: `nativeDownloadBegin`, `nativeDownloadProgress`, `nativeDownloadFailed`,
//! `nativeDownloadFinished`, and `nativeDownloadFixed` as `String[2]` = idle, busy). Dataset
//! config/split resolution (`configsplit.rs`; v1.43.0, step 4c): `nativeConfigSplitFixed` returns
//! the normalized lists as flat fields (`[config count, configs…, split count, splits…]`),
//! `nativeConfigSplitResolve` takes the lists, flat pattern triples (path, config, split) and one
//! path and returns `String[2]` = config, split, `nativeConfigSplitLabel` / `nativeConfigSplitTag`
//! return the display texts, and `nativeConfigSplitIsDataName` tests a file name. Spinner index
//! restore (`restoreindex.rs`; v1.44.0, step 4d): `nativeRestoreIndex` takes the item keys, the
//! stored key (null = none) and the previous position and returns the index to select.
//! Token-stream sidecar `stream.json` (`streamidentity.rs`; v1.45.0, step 4e):
//! `nativeStreamIdentityParse` returns `String[3]` = name, bytes decimal text, sha256 (null when
//! the text is not a valid version-1 identity), and `nativeStreamIdentityJson` returns the
//! sidecar JSON text.
//! Update version compare and Datasets network-error text (`netupdate.rs`; v1.49.6, step 4g):
//! `nativeVersionNewer` takes the release version and the installed version and returns whether
//! the release is newer; `nativeNetError` takes the failure kind (1 unknown host, 2 socket
//! error, 3 socket timeout, 0 other) and the exception text and returns the message to show.
//! Run-history JSON of the automatic prototype (`protohistory.rs`; v1.49.8, step 4h):
//! `nativeHistoryEntry` takes the result JSON text and the fallback time and returns the entry
//! JSON text; `nativeHistoryAppend` takes the old history array text, the result text and the
//! clock and returns the new array text (newest first, at most 32); `nativeHistorySeed` takes
//! the saved result text and returns the one-entry array text of a ready result. The three
//! return null when the entry cannot be written (a non-finite number). Since v1.49.41
//! `nativeHistoryCsv` takes a history array text and returns its CSV text (header line plus
//! one row per object entry, 17 columns; header only for no object entry or invalid text).
//! Since v1.49.43 `nativeHistoryImportCsv` takes a run-history CSV text and returns `String[2]`
//! = `ok` and the imported history array JSON text, or `error` and the reason text (bad header,
//! wrong field count, a number that is not valid, more than 32 runs, no runs). Since v1.50.0
//! `nativeHistoryMerge` takes the stored history array text and an imported array text and
//! returns `String[2]` = the merged history array JSON text (newest first, at most 32, equal
//! entries once) and the number of imported entries in it as decimal text.
//! Mask and evaluation rules of the automatic prototype (`protoeval.rs`; v1.49.10, step 4i,
//! audit follow-up v1.49.11): `nativeEvalNormalizeMask`, `nativeEvalVocabMask`,
//! `nativeEvalVocabLabel` and `nativeEvalIdsFromLabel` are the mask and uniform-reference label
//! rules; `nativeEvalLossMask` and `nativeEvalMask` read a mask field from a result / evaluator
//! JSON text; `nativeEvalReferenceValue` returns the uniform reference as a JNI `double` (exact
//! IEEE-754) and `nativeEvalReferenceLabel` its ln label text (the held-out reference choice;
//! Kotlin formats the number text); since v1.49.12 (step 4j) `nativeEvalArmMaskNote` returns
//! the mask note of one experiment arm JSON text.
//! Rate, budget and label texts of the automatic prototype (`protoformat.rs`; v1.49.12, step
//! 4j): `nativeProtoRateScale`, `nativeProtoRateLabel`, `nativeProtoRateNote`,
//! `nativeProtoRateChoiceLabel`, `nativeProtoRateArmLabel` and `nativeProtoRateChoiceIndex` are
//! the engine learning-rate rule and its texts; `nativeProtoBudgetName`, `nativeProtoBudgetScale`,
//! `nativeProtoBudgetLabel`, `nativeProtoCustomLabel`, `nativeProtoClampCustomChunks` and
//! `nativeProtoTrainMoreLabel` are the budget table, labels and Custom budget rules;
//! `nativeProtoBudgetPrefKey`, `nativeProtoBudgetPrefIndex` and
//! `nativeProtoCustomChunksFromTyped` are the stable budget settings keys and the typed Custom
//! chunk field rule; `nativeProtoFmtEta` is the ETA text.
//! Stream-choice rules and refusal texts of the automatic prototype (`protostream.rs`; v1.49.13,
//! step 4k): `nativeProtoMinStreamTokens` returns the budget need; `nativeProtoPickStream` and
//! `nativeProtoPickReadableStream` choose a stream index from parallel long / boolean arrays;
//! `nativeProtoSavedStreamIndex` and `nativeProtoIsCheckpointStream` test and find the
//! checkpoint's recorded stream; `nativeProtoSkippedUnreadable` returns an `int[]` of skipped
//! candidates and `nativeProtoSkippedUnreadableNote` their note text; `nativeProtoOffsetError`,
//! `nativeProtoShortStreamError` and `nativeProtoStreamMismatchError` return a refusal text or
//! "" when the run may start; `nativeProtoUnreadableStreamError` and `nativeProtoContinueHint`
//! return their texts. `nativeProtoContinueHint` takes a `hasCount` flag in front of the
//! processed-token count (a null count passes 0 and false).
//! Keep the names and signatures in sync with `app/src/main/java/com/iqmax/ima/CoreNative.kt`.

use crate::*;
use jni::objects::{JBooleanArray, JLongArray, JObject, JObjectArray, JString};
use jni::sys::{jboolean, jdouble, jint, jintArray, jlong, jobjectArray, jstring};
use jni::JNIEnv;

fn jstr(env: &mut JNIEnv, s: &JString) -> String {
    env.get_string(s).map(|x| x.into()).unwrap_or_default()
}

fn new_jstr(env: &mut JNIEnv, s: &str) -> jstring {
    env.new_string(s).map(|x| x.into_raw()).unwrap_or(std::ptr::null_mut())
}

fn check_array(env: &mut JNIEnv, c: &Check) -> jobjectArray {
    str_array(env, &c.fields())
}

/// Java `String[]` of the given strings (null on a JNI allocation failure).
fn str_array(env: &mut JNIEnv, fields: &[String]) -> jobjectArray {
    let arr = match env.new_object_array(fields.len() as i32, "java/lang/String", JObject::null()) {
        Ok(a) => a,
        Err(_) => return std::ptr::null_mut(),
    };
    for (i, f) in fields.iter().enumerate() {
        match env.new_string(f) {
            Ok(js) => {
                let o: JObject = js.into();
                if env.set_object_array_element(&arr, i as i32, &o).is_err() {
                    return std::ptr::null_mut();
                }
            }
            Err(_) => return std::ptr::null_mut(),
        }
    }
    arr.into_raw()
}

/// A Java `String[]` as a vector; a missing or unreadable element becomes "" so positions stay
/// aligned with the array the caller passed.
fn jstrs(env: &mut JNIEnv, arr: &JObjectArray) -> Vec<String> {
    let n = env.get_array_length(arr).unwrap_or(0).max(0);
    let mut out = Vec::with_capacity(n as usize);
    for i in 0..n {
        match env.get_object_array_element(arr, i) {
            Ok(o) => out.push(jstr(env, &JString::from(o))),
            Err(_) => out.push(String::new()),
        }
    }
    out
}

/// A Java `long[]` as a vector; empty on a read failure (which reads as "no candidate").
fn jlongs(env: &mut JNIEnv, arr: &JLongArray) -> Vec<i64> {
    let n = env.get_array_length(arr).unwrap_or(0).max(0);
    let mut out = vec![0i64; n as usize];
    if n > 0 && env.get_long_array_region(arr, 0, &mut out).is_err() {
        return Vec::new();
    }
    out
}

/// A Java `boolean[]` as a vector; empty on a read failure.
fn jbools(env: &mut JNIEnv, arr: &JBooleanArray) -> Vec<bool> {
    let n = env.get_array_length(arr).unwrap_or(0).max(0);
    let mut buf = vec![0 as jboolean; n as usize];
    if n > 0 && env.get_boolean_array_region(arr, 0, &mut buf).is_err() {
        return Vec::new();
    }
    buf.into_iter().map(|b| b != 0).collect()
}

/// A Java `int[]` of the given values (null on a JNI allocation failure).
fn int_array(env: &mut JNIEnv, items: &[i32]) -> jintArray {
    let arr = match env.new_int_array(items.len() as i32) {
        Ok(a) => a,
        Err(_) => return std::ptr::null_mut(),
    };
    if !items.is_empty() && env.set_int_array_region(&arr, 0, items).is_err() {
        return std::ptr::null_mut();
    }
    arr.into_raw()
}

/// `String[3]`: sha256 hex, bytes hashed (decimal text), error text (empty = ok).
fn hash_array(env: &mut JNIEnv, r: Result<(String, u64), String>) -> jobjectArray {
    let fields = match r {
        Ok((sha, bytes)) => [sha, bytes.to_string(), String::new()],
        Err(e) => [String::new(), "0".to_string(), e],
    };
    str_array(env, &fields)
}

#[no_mangle]
pub extern "system" fn Java_com_iqmax_ima_CoreNative_nativeVersion(mut env: JNIEnv, _this: JObject) -> jstring {
    new_jstr(&mut env, &version())
}

#[no_mangle]
pub extern "system" fn Java_com_iqmax_ima_CoreNative_nativePercentOf(_env: JNIEnv, _this: JObject, done: jlong, total: jlong) -> jint {
    percent_of(done, total)
}

#[no_mangle]
pub extern "system" fn Java_com_iqmax_ima_CoreNative_nativeBar(_env: JNIEnv, _this: JObject, percent: jint) -> jint {
    bar(percent)
}

#[no_mangle]
pub extern "system" fn Java_com_iqmax_ima_CoreNative_nativeMaskToken(mut env: JNIEnv, _this: JObject, token: JString) -> jstring {
    let t = jstr(&mut env, &token);
    new_jstr(&mut env, &mask_token(&t))
}

#[no_mangle]
pub extern "system" fn Java_com_iqmax_ima_CoreNative_nativeGated(mut env: JNIEnv, _this: JObject, gated_js: JString) -> jboolean {
    let g = jstr(&mut env, &gated_js);
    if crate::gated(&g) { 1 } else { 0 }
}

#[no_mangle]
pub extern "system" fn Java_com_iqmax_ima_CoreNative_nativeGatedNote(mut env: JNIEnv, _this: JObject, gated_js: JString) -> jstring {
    let g = jstr(&mut env, &gated_js);
    new_jstr(&mut env, &gated_note(&g))
}

#[no_mangle]
#[allow(clippy::too_many_arguments)]
pub extern "system" fn Java_com_iqmax_ima_CoreNative_nativeStorage(
    mut env: JNIEnv,
    _this: JObject,
    label: JString,
    saf: jboolean,
    removable: jboolean,
    ok: jboolean,
    free_known: jboolean,
    free_bytes: jlong,
    total_bytes: jlong,
    ds_files: jint,
    ds_bytes: jlong,
    app_files: jint,
    app_bytes: jlong,
) -> jobjectArray {
    let label = jstr(&mut env, &label);
    let c = storage(&label, saf != 0, removable != 0, ok != 0, free_known != 0, free_bytes, total_bytes, ds_files, ds_bytes, app_files, app_bytes);
    check_array(&mut env, &c)
}

#[no_mangle]
pub extern "system" fn Java_com_iqmax_ima_CoreNative_nativeDataset(
    mut env: JNIEnv,
    _this: JObject,
    id: JString,
    verified_files: jint,
    verified_bytes: jlong,
    total_files: jint,
    total_bytes: jlong,
    gated: JString,
) -> jobjectArray {
    let id = jstr(&mut env, &id);
    let g = jstr(&mut env, &gated);
    let c = dataset(&id, verified_files, verified_bytes, total_files, total_bytes, &g);
    check_array(&mut env, &c)
}

#[no_mangle]
pub extern "system" fn Java_com_iqmax_ima_CoreNative_nativeToken(
    mut env: JNIEnv,
    _this: JObject,
    token_js: JString,
    gated_id_js: JString,
    gated_js: JString,
) -> jobjectArray {
    let t = jstr(&mut env, &token_js);
    let gi = jstr(&mut env, &gated_id_js);
    let g = jstr(&mut env, &gated_js);
    let c = crate::token(&t, &gi, &g);
    check_array(&mut env, &c)
}

#[no_mangle]
pub extern "system" fn Java_com_iqmax_ima_CoreNative_nativeTokenTesting(mut env: JNIEnv, _this: JObject, detail: JString) -> jstring {
    let d = jstr(&mut env, &detail);
    new_jstr(&mut env, &token_testing(&d))
}

#[no_mangle]
pub extern "system" fn Java_com_iqmax_ima_CoreNative_nativeWithResult(
    mut env: JNIEnv,
    _this: JObject,
    title: JString,
    chip: JString,
    detail: JString,
    percent: jint,
    level: jint,
    status: jint,
    text: JString,
) -> jobjectArray {
    let title = jstr(&mut env, &title);
    let chip = jstr(&mut env, &chip);
    let detail = jstr(&mut env, &detail);
    let text = jstr(&mut env, &text);
    let c = Check { title, chip, detail, percent, level: Level::from_ordinal(level) };
    let r = with_result(c, status, &text);
    check_array(&mut env, &r)
}

#[no_mangle]
pub extern "system" fn Java_com_iqmax_ima_CoreNative_nativeGpuNoData(mut env: JNIEnv, _this: JObject, title: JString) -> jobjectArray {
    let t = jstr(&mut env, &title);
    let c = gpu_no_data(&t);
    check_array(&mut env, &c)
}

#[no_mangle]
pub extern "system" fn Java_com_iqmax_ima_CoreNative_nativeVulkan(
    mut env: JNIEnv,
    _this: JObject,
    loader: jboolean,
    devices: jint,
    device_name: JString,
    compute_backend: jboolean,
) -> jobjectArray {
    let name = jstr(&mut env, &device_name);
    let c = vulkan(loader != 0, devices, &name, compute_backend != 0);
    check_array(&mut env, &c)
}

#[no_mangle]
pub extern "system" fn Java_com_iqmax_ima_CoreNative_nativeOpencl(
    mut env: JNIEnv,
    _this: JObject,
    loader: jboolean,
    device: jboolean,
    device_name: JString,
    kernel_build: jboolean,
    kernel_correct: jboolean,
    matvec_ms: jdouble,
) -> jobjectArray {
    let name = jstr(&mut env, &device_name);
    let c = opencl(loader != 0, device != 0, &name, kernel_build != 0, kernel_correct != 0, matvec_ms);
    check_array(&mut env, &c)
}

#[no_mangle]
pub extern "system" fn Java_com_iqmax_ima_CoreNative_nativeCpu(_env: JNIEnv, _this: JObject, pct: jint, max_temp_c: jdouble) -> jobjectArray {
    let mut env = _env;
    let c = cpu(pct, max_temp_c);
    check_array(&mut env, &c)
}

#[no_mangle]
pub extern "system" fn Java_com_iqmax_ima_CoreNative_nativeRam(mut env: JNIEnv, _this: JObject, total_kb: jlong, avail_kb: jlong) -> jobjectArray {
    let c = ram(total_kb, avail_kb);
    check_array(&mut env, &c)
}

#[no_mangle]
pub extern "system" fn Java_com_iqmax_ima_CoreNative_nativeSha256File(mut env: JNIEnv, _this: JObject, path: JString) -> jobjectArray {
    let p = jstr(&mut env, &path);
    let r = hash::sha256_file(std::path::Path::new(&p));
    hash_array(&mut env, r)
}

#[no_mangle]
pub extern "system" fn Java_com_iqmax_ima_CoreNative_nativeSha256Fd(mut env: JNIEnv, _this: JObject, fd: jint) -> jobjectArray {
    #[cfg(unix)]
    let r = hash::sha256_fd(fd);
    #[cfg(not(unix))]
    let r: Result<(String, u64), String> = {
        let _ = fd;
        Err("file descriptors are not supported on this host".to_string())
    };
    hash_array(&mut env, r)
}

#[no_mangle]
pub extern "system" fn Java_com_iqmax_ima_CoreNative_nativeVerifyManifest(mut env: JNIEnv, _this: JObject, dir: JString, manifest: JString) -> jstring {
    let d = jstr(&mut env, &dir);
    let m = jstr(&mut env, &manifest);
    match hash::verify_manifest(std::path::Path::new(&d), &m) {
        Ok(()) => new_jstr(&mut env, ""),
        Err(e) => new_jstr(&mut env, &e),
    }
}

#[no_mangle]
pub extern "system" fn Java_com_iqmax_ima_CoreNative_nativeParseTree(mut env: JNIEnv, _this: JObject, body: JString) -> jobjectArray {
    let b = jstr(&mut env, &body);
    let mut rows: Vec<String> = Vec::new();
    for f in &hf::parse_tree(&b) {
        rows.extend(hf::tree_row_fields(f));
    }
    str_array(&mut env, &rows)
}

#[no_mangle]
pub extern "system" fn Java_com_iqmax_ima_CoreNative_nativeFirstFile(mut env: JNIEnv, _this: JObject, body: JString) -> jstring {
    let b = jstr(&mut env, &body);
    new_jstr(&mut env, &hf::first_file(&b))
}

#[no_mangle]
pub extern "system" fn Java_com_iqmax_ima_CoreNative_nativeSearchRows(mut env: JNIEnv, _this: JObject, body: JString) -> jobjectArray {
    let b = jstr(&mut env, &body);
    let mut rows: Vec<String> = Vec::new();
    for r in &hfmeta::search_rows(&b) {
        rows.extend(hfmeta::search_row_fields(r));
    }
    str_array(&mut env, &rows)
}

// Step 4a (v1.41.0): the metadata fields are flat strings; empty = the metadata body is not
// a JSON object (Kotlin reports "parse error").
#[no_mangle]
pub extern "system" fn Java_com_iqmax_ima_CoreNative_nativeMetaFields(mut env: JNIEnv, _this: JObject, id: JString, body: JString, splits_body: JString) -> jobjectArray {
    let id = jstr(&mut env, &id);
    let b = jstr(&mut env, &body);
    let s = jstr(&mut env, &splits_body);
    match hfmeta::meta(&id, &b, &s) {
        Some(m) => str_array(&mut env, &hfmeta::meta_fields(&m)),
        None => str_array(&mut env, &[]),
    }
}

// ---- Step 3c (v1.39.0): saved Datasets-tab JSON (`prefs.rs`) ----

#[no_mangle]
pub extern "system" fn Java_com_iqmax_ima_CoreNative_nativeResultsFromJson(mut env: JNIEnv, _this: JObject, json: JString) -> jobjectArray {
    let j = jstr(&mut env, &json);
    str_array(&mut env, &prefs::results_fields(&prefs::results_from_json(&j)))
}

#[no_mangle]
pub extern "system" fn Java_com_iqmax_ima_CoreNative_nativeResultsFromSearch(
    mut env: JNIEnv,
    _this: JObject,
    query: JString,
    body: JString,
    saved_at: jlong,
) -> jobjectArray {
    let q = jstr(&mut env, &query);
    let b = jstr(&mut env, &body);
    str_array(&mut env, &prefs::results_fields(&prefs::results_from_search(&q, &b, saved_at)))
}

#[no_mangle]
pub extern "system" fn Java_com_iqmax_ima_CoreNative_nativeResultsJson(
    mut env: JNIEnv,
    _this: JObject,
    query: JString,
    saved_at: jlong,
    rows: JObjectArray,
) -> jstring {
    let q = jstr(&mut env, &query);
    let flat = jstrs(&mut env, &rows);
    new_jstr(&mut env, &prefs::results_json(&q, saved_at, &flat))
}

#[no_mangle]
pub extern "system" fn Java_com_iqmax_ima_CoreNative_nativeSummaryFromJson(mut env: JNIEnv, _this: JObject, json: JString) -> jobjectArray {
    let j = jstr(&mut env, &json);
    str_array(&mut env, &prefs::summary_fields(&prefs::summary_from_json(&j)))
}

#[no_mangle]
pub extern "system" fn Java_com_iqmax_ima_CoreNative_nativeSummaryJson(
    mut env: JNIEnv,
    _this: JObject,
    id: JString,
    files: jint,
    bytes: jlong,
    gated: JString,
    saved_at: jlong,
) -> jstring {
    let id = jstr(&mut env, &id);
    let g = jstr(&mut env, &gated);
    new_jstr(&mut env, &prefs::summary_json(&id, files, bytes, &g, saved_at))
}

#[no_mangle]
pub extern "system" fn Java_com_iqmax_ima_CoreNative_nativeMetaSavedFromJson(mut env: JNIEnv, _this: JObject, json: JString) -> jobjectArray {
    let j = jstr(&mut env, &json);
    str_array(&mut env, &prefs::meta_fields(&prefs::meta_from_json(&j)))
}

#[no_mangle]
pub extern "system" fn Java_com_iqmax_ima_CoreNative_nativeMetaSavedJson(
    mut env: JNIEnv,
    _this: JObject,
    id: JString,
    gated: JString,
    sha: JString,
) -> jstring {
    let id = jstr(&mut env, &id);
    let g = jstr(&mut env, &gated);
    let s = jstr(&mut env, &sha);
    new_jstr(&mut env, &prefs::meta_json(&id, &g, &s))
}

// ---- Step 3d (v1.40.0): saved screen-form JSON (`forms.rs`) ----

#[no_mangle]
pub extern "system" fn Java_com_iqmax_ima_CoreNative_nativeDatasetsFormFromJson(mut env: JNIEnv, _this: JObject, json: JString) -> jobjectArray {
    let j = jstr(&mut env, &json);
    str_array(&mut env, &forms::datasets_form_fields(&forms::datasets_form_from_json(&j)))
}

#[no_mangle]
pub extern "system" fn Java_com_iqmax_ima_CoreNative_nativeDatasetsFormJson(mut env: JNIEnv, _this: JObject, fields: JObjectArray) -> jstring {
    let f = jstrs(&mut env, &fields);
    new_jstr(&mut env, &forms::datasets_form_to_json(&forms::datasets_form_from_fields(&f)))
}

#[no_mangle]
pub extern "system" fn Java_com_iqmax_ima_CoreNative_nativeTrainingFormFromJson(mut env: JNIEnv, _this: JObject, json: JString) -> jobjectArray {
    let j = jstr(&mut env, &json);
    str_array(&mut env, &forms::training_form_fields(&forms::training_form_from_json(&j)))
}

#[no_mangle]
pub extern "system" fn Java_com_iqmax_ima_CoreNative_nativeTrainingFormJson(mut env: JNIEnv, _this: JObject, fields: JObjectArray) -> jstring {
    let f = jstrs(&mut env, &fields);
    new_jstr(&mut env, &forms::training_form_to_json(&forms::training_form_from_fields(&f)))
}

#[no_mangle]
pub extern "system" fn Java_com_iqmax_ima_CoreNative_nativeTrainingConfigJson(
    mut env: JNIEnv,
    _this: JObject,
    fields: JObjectArray,
    flip_scale: jdouble,
) -> jstring {
    let f = jstrs(&mut env, &fields);
    new_jstr(&mut env, &forms::training_config_json(&forms::training_form_from_fields(&f), flip_scale))
}

#[no_mangle]
pub extern "system" fn Java_com_iqmax_ima_CoreNative_nativeTrainingExtrasFromJson(mut env: JNIEnv, _this: JObject, json: JString) -> jobjectArray {
    let j = jstr(&mut env, &json);
    str_array(&mut env, &forms::training_extras_fields(&forms::training_extras_from_json(&j)))
}

#[no_mangle]
pub extern "system" fn Java_com_iqmax_ima_CoreNative_nativeTrainingExtrasJson(mut env: JNIEnv, _this: JObject, fields: JObjectArray) -> jstring {
    let f = jstrs(&mut env, &fields);
    new_jstr(&mut env, &forms::training_extras_to_json(&forms::training_extras_from_fields(&f)))
}

#[no_mangle]
pub extern "system" fn Java_com_iqmax_ima_CoreNative_nativeVocabularyFormFromJson(mut env: JNIEnv, _this: JObject, json: JString) -> jobjectArray {
    let j = jstr(&mut env, &json);
    str_array(&mut env, &forms::vocabulary_form_fields(&forms::vocabulary_form_from_json(&j)))
}

#[no_mangle]
pub extern "system" fn Java_com_iqmax_ima_CoreNative_nativeVocabularyFormJson(mut env: JNIEnv, _this: JObject, fields: JObjectArray) -> jstring {
    let f = jstrs(&mut env, &fields);
    new_jstr(&mut env, &forms::vocabulary_form_to_json(&forms::vocabulary_form_from_fields(&f)))
}

#[no_mangle]
pub extern "system" fn Java_com_iqmax_ima_CoreNative_nativeExperimentFormFromJson(mut env: JNIEnv, _this: JObject, json: JString) -> jobjectArray {
    let j = jstr(&mut env, &json);
    str_array(&mut env, &forms::experiment_form_fields(&forms::experiment_form_from_json(&j)))
}

#[no_mangle]
pub extern "system" fn Java_com_iqmax_ima_CoreNative_nativeExperimentFormJson(mut env: JNIEnv, _this: JObject, fields: JObjectArray) -> jstring {
    let f = jstrs(&mut env, &fields);
    new_jstr(&mut env, &forms::experiment_form_to_json(&forms::experiment_form_from_fields(&f)))
}

// ---- Step 4b (v1.42.0): download status lines (appcore/src/download.rs) ----

#[no_mangle]
pub extern "system" fn Java_com_iqmax_ima_CoreNative_nativeDownloadBegin(
    mut env: JNIEnv,
    _this: JObject,
    files: jint,
    target: JString,
) -> jstring {
    let target = jstr(&mut env, &target);
    new_jstr(&mut env, &download::begin(files, &target))
}

#[no_mangle]
pub extern "system" fn Java_com_iqmax_ima_CoreNative_nativeDownloadProgress(
    mut env: JNIEnv,
    _this: JObject,
    index: jint,
    files: jint,
    target: JString,
    path: JString,
    have: jlong,
    total: jlong,
) -> jstring {
    let target = jstr(&mut env, &target);
    let path = jstr(&mut env, &path);
    new_jstr(&mut env, &download::progress(index, files, &target, &path, have, total))
}

#[no_mangle]
pub extern "system" fn Java_com_iqmax_ima_CoreNative_nativeDownloadFailed(
    mut env: JNIEnv,
    _this: JObject,
    path: JString,
    error: JString,
) -> jstring {
    let path = jstr(&mut env, &path);
    let error = jstr(&mut env, &error);
    new_jstr(&mut env, &download::failed(&path, &error))
}

#[no_mangle]
pub extern "system" fn Java_com_iqmax_ima_CoreNative_nativeDownloadFinished(
    mut env: JNIEnv,
    _this: JObject,
    ok: jint,
    files: jint,
    target: JString,
) -> jstring {
    let target = jstr(&mut env, &target);
    new_jstr(&mut env, &download::finished(ok, files, &target))
}

#[no_mangle]
pub extern "system" fn Java_com_iqmax_ima_CoreNative_nativeDownloadFixed(mut env: JNIEnv, _this: JObject) -> jobjectArray {
    str_array(&mut env, &[download::IDLE.to_string(), download::BUSY.to_string()])
}

// ---- Step 4c (v1.43.0): dataset config/split resolution (appcore/src/configsplit.rs) ----

#[no_mangle]
pub extern "system" fn Java_com_iqmax_ima_CoreNative_nativeConfigSplitFixed(
    mut env: JNIEnv,
    _this: JObject,
    configs: JObjectArray,
    splits: JObjectArray,
) -> jobjectArray {
    let c = jstrs(&mut env, &configs);
    let s = jstrs(&mut env, &splits);
    str_array(&mut env, &configsplit::fixed_fields(&c, &s))
}

#[no_mangle]
pub extern "system" fn Java_com_iqmax_ima_CoreNative_nativeConfigSplitResolve(
    mut env: JNIEnv,
    _this: JObject,
    configs: JObjectArray,
    splits: JObjectArray,
    patterns: JObjectArray,
    path: JString,
) -> jobjectArray {
    let c = jstrs(&mut env, &configs);
    let s = jstrs(&mut env, &splits);
    let f = jstrs(&mut env, &patterns);
    let p = jstr(&mut env, &path);
    let (cfg, spl) = configsplit::resolve(&c, &s, &configsplit::patterns_from_fields(&f), &p);
    str_array(&mut env, &[cfg, spl])
}

#[no_mangle]
pub extern "system" fn Java_com_iqmax_ima_CoreNative_nativeConfigSplitLabel(
    mut env: JNIEnv,
    _this: JObject,
    config: JString,
    split: JString,
) -> jstring {
    let c = jstr(&mut env, &config);
    let s = jstr(&mut env, &split);
    new_jstr(&mut env, &configsplit::label(&c, &s))
}

#[no_mangle]
pub extern "system" fn Java_com_iqmax_ima_CoreNative_nativeConfigSplitTag(
    mut env: JNIEnv,
    _this: JObject,
    config: JString,
    split: JString,
) -> jstring {
    let c = jstr(&mut env, &config);
    let s = jstr(&mut env, &split);
    new_jstr(&mut env, &configsplit::tag(&c, &s))
}

#[no_mangle]
pub extern "system" fn Java_com_iqmax_ima_CoreNative_nativeConfigSplitIsDataName(
    mut env: JNIEnv,
    _this: JObject,
    base: JString,
) -> jboolean {
    let b = jstr(&mut env, &base);
    if configsplit::is_data_name(&b) { 1 } else { 0 }
}

// ---- Step 4d (v1.44.0): spinner index restore (appcore/src/restoreindex.rs) ----

#[no_mangle]
pub extern "system" fn Java_com_iqmax_ima_CoreNative_nativeRestoreIndex(
    mut env: JNIEnv,
    _this: JObject,
    keys: JObjectArray,
    prev_key: JString,
    prev_pos: jint,
) -> jint {
    let k = jstrs(&mut env, &keys);
    // A null stored key never searches (Kotlin `prevKey: String?`); an empty key is a key.
    let pk = if prev_key.as_raw().is_null() { None } else { Some(jstr(&mut env, &prev_key)) };
    restoreindex::restore_index(&k, pk.as_deref(), prev_pos as i64) as jint
}

// ---- Step 4e (v1.45.0): token-stream sidecar `stream.json` (appcore/src/streamidentity.rs) ----
// v1.45.1: `to_json` takes an `Identity`; the JNI names and parameters are unchanged.

#[no_mangle]
pub extern "system" fn Java_com_iqmax_ima_CoreNative_nativeStreamIdentityParse(
    mut env: JNIEnv,
    _this: JObject,
    text: JString,
) -> jobjectArray {
    let t = jstr(&mut env, &text);
    match streamidentity::parse(&t) {
        Some(id) => str_array(&mut env, &streamidentity::fields(&id)),
        None => std::ptr::null_mut(),
    }
}

#[no_mangle]
pub extern "system" fn Java_com_iqmax_ima_CoreNative_nativeStreamIdentityJson(
    mut env: JNIEnv,
    _this: JObject,
    name: JString,
    bytes: jlong,
    sha256: JString,
) -> jstring {
    let id = streamidentity::Identity { name: jstr(&mut env, &name), bytes, sha256: jstr(&mut env, &sha256) };
    new_jstr(&mut env, &streamidentity::to_json(&id))
}

// ---- Step 4g (v1.49.6): update version compare + Datasets network-error text (appcore/src/netupdate.rs) ----

#[no_mangle]
pub extern "system" fn Java_com_iqmax_ima_CoreNative_nativeVersionNewer(
    mut env: JNIEnv,
    _this: JObject,
    remote: JString,
    local: JString,
) -> jboolean {
    let r = jstr(&mut env, &remote);
    let l = jstr(&mut env, &local);
    if netupdate::version_newer(&r, &l) { 1 } else { 0 }
}

#[no_mangle]
pub extern "system" fn Java_com_iqmax_ima_CoreNative_nativeNetError(
    mut env: JNIEnv,
    _this: JObject,
    kind: jint,
    message: JString,
) -> jstring {
    let m = jstr(&mut env, &message);
    new_jstr(&mut env, &netupdate::net_error(kind, &m))
}

// ---- Step 4h (v1.49.8): run-history JSON of the automatic prototype (appcore/src/protohistory.rs) ----

#[no_mangle]
pub extern "system" fn Java_com_iqmax_ima_CoreNative_nativeHistoryEntry(
    mut env: JNIEnv,
    _this: JObject,
    result: JString,
    fallback_time: jlong,
) -> jstring {
    let r = jstr(&mut env, &result);
    match protohistory::entry_json(&r, fallback_time) {
        Some(s) => new_jstr(&mut env, &s),
        None => std::ptr::null_mut(),
    }
}

#[no_mangle]
pub extern "system" fn Java_com_iqmax_ima_CoreNative_nativeHistoryAppend(
    mut env: JNIEnv,
    _this: JObject,
    old: JString,
    result: JString,
    now: jlong,
) -> jstring {
    let o = jstr(&mut env, &old);
    let r = jstr(&mut env, &result);
    match protohistory::append_json(&o, &r, now) {
        Some(s) => new_jstr(&mut env, &s),
        None => std::ptr::null_mut(),
    }
}

#[no_mangle]
pub extern "system" fn Java_com_iqmax_ima_CoreNative_nativeHistorySeed(
    mut env: JNIEnv,
    _this: JObject,
    result: JString,
) -> jstring {
    let r = jstr(&mut env, &result);
    match protohistory::seed_json(&r) {
        Some(s) => new_jstr(&mut env, &s),
        None => std::ptr::null_mut(),
    }
}

#[no_mangle]
pub extern "system" fn Java_com_iqmax_ima_CoreNative_nativeHistoryCsv(
    mut env: JNIEnv,
    _this: JObject,
    history: JString,
) -> jstring {
    let h = jstr(&mut env, &history);
    new_jstr(&mut env, &protohistory::csv(&h))
}

#[no_mangle]
pub extern "system" fn Java_com_iqmax_ima_CoreNative_nativeHistoryImportCsv(
    mut env: JNIEnv,
    _this: JObject,
    history_csv: JString,
) -> jobjectArray {
    let c = jstr(&mut env, &history_csv);
    match protohistory::import_csv(&c) {
        Ok(json) => str_array(&mut env, &[String::from("ok"), json]),
        Err(msg) => str_array(&mut env, &[String::from("error"), msg]),
    }
}

#[no_mangle]
pub extern "system" fn Java_com_iqmax_ima_CoreNative_nativeHistoryMerge(
    mut env: JNIEnv,
    _this: JObject,
    stored: JString,
    imported: JString,
) -> jobjectArray {
    let s = jstr(&mut env, &stored);
    let i = jstr(&mut env, &imported);
    let (json, added) = protohistory::merge_json(&s, &i);
    str_array(&mut env, &[json, added.to_string()])
}

// ---- Step 4i (v1.49.10; audit follow-up v1.49.11): mask and evaluation rules of the automatic prototype (appcore/src/protoeval.rs) ----

#[no_mangle]
pub extern "system" fn Java_com_iqmax_ima_CoreNative_nativeEvalNormalizeMask(_env: JNIEnv, _this: JObject, mask: jint) -> jint {
    protoeval::normalize_mask(mask)
}

#[no_mangle]
pub extern "system" fn Java_com_iqmax_ima_CoreNative_nativeEvalVocabMask(_env: JNIEnv, _this: JObject, vocab_size: jint, min_vocab: jint) -> jint {
    protoeval::vocab_mask(vocab_size, min_vocab)
}

#[no_mangle]
pub extern "system" fn Java_com_iqmax_ima_CoreNative_nativeEvalVocabLabel(mut env: JNIEnv, _this: JObject, mask: jint) -> jstring {
    new_jstr(&mut env, &protoeval::vocab_label(mask))
}

#[no_mangle]
pub extern "system" fn Java_com_iqmax_ima_CoreNative_nativeEvalIdsFromLabel(mut env: JNIEnv, _this: JObject, label: JString) -> jint {
    let l = jstr(&mut env, &label);
    protoeval::ids_from_label(&l)
}

#[no_mangle]
pub extern "system" fn Java_com_iqmax_ima_CoreNative_nativeEvalLossMask(mut env: JNIEnv, _this: JObject, result: JString) -> jint {
    let r = jstr(&mut env, &result);
    protoeval::loss_mask(&r)
}

#[no_mangle]
pub extern "system" fn Java_com_iqmax_ima_CoreNative_nativeEvalMask(mut env: JNIEnv, _this: JObject, eval: JString) -> jint {
    let e = jstr(&mut env, &eval);
    protoeval::eval_mask(&e)
}

#[no_mangle]
pub extern "system" fn Java_com_iqmax_ima_CoreNative_nativeEvalReferenceValue(mut env: JNIEnv, _this: JObject, result: JString) -> jdouble {
    let r = jstr(&mut env, &result);
    protoeval::eval_reference_value(&r)
}

#[no_mangle]
pub extern "system" fn Java_com_iqmax_ima_CoreNative_nativeEvalReferenceLabel(mut env: JNIEnv, _this: JObject, result: JString) -> jstring {
    let r = jstr(&mut env, &result);
    new_jstr(&mut env, &protoeval::eval_reference_label(&r))
}

// ---- Step 4j (v1.49.12): rate, budget and label texts of the automatic prototype (appcore/src/protoformat.rs) ----
// The arm mask note of step 4i (`protoeval::arm_mask_note`) is part of this step's JNI group.

#[no_mangle]
pub extern "system" fn Java_com_iqmax_ima_CoreNative_nativeEvalArmMaskNote(mut env: JNIEnv, _this: JObject, arm: JString) -> jstring {
    let a = jstr(&mut env, &arm);
    new_jstr(&mut env, &protoeval::arm_mask_note(&a))
}

#[no_mangle]
pub extern "system" fn Java_com_iqmax_ima_CoreNative_nativeProtoRateScale(_env: JNIEnv, _this: JObject, scale: jdouble) -> jdouble {
    protoformat::normalize_scale(scale)
}

#[no_mangle]
pub extern "system" fn Java_com_iqmax_ima_CoreNative_nativeProtoRateLabel(mut env: JNIEnv, _this: JObject, scale: jdouble) -> jstring {
    new_jstr(&mut env, &protoformat::rate_label(scale))
}

#[no_mangle]
pub extern "system" fn Java_com_iqmax_ima_CoreNative_nativeProtoRateNote(mut env: JNIEnv, _this: JObject, scale: jdouble) -> jstring {
    new_jstr(&mut env, &protoformat::rate_note(scale))
}

#[no_mangle]
pub extern "system" fn Java_com_iqmax_ima_CoreNative_nativeProtoRateChoiceLabel(mut env: JNIEnv, _this: JObject, scale: jdouble) -> jstring {
    new_jstr(&mut env, &protoformat::rate_choice_label(scale))
}

#[no_mangle]
pub extern "system" fn Java_com_iqmax_ima_CoreNative_nativeProtoRateArmLabel(mut env: JNIEnv, _this: JObject, scale: jdouble) -> jstring {
    new_jstr(&mut env, &protoformat::rate_arm_label(scale))
}

#[no_mangle]
pub extern "system" fn Java_com_iqmax_ima_CoreNative_nativeProtoRateChoiceIndex(_env: JNIEnv, _this: JObject, scale: jdouble) -> jint {
    protoformat::rate_choice_index(scale)
}

#[no_mangle]
pub extern "system" fn Java_com_iqmax_ima_CoreNative_nativeProtoBudgetName(mut env: JNIEnv, _this: JObject, chunks: jint) -> jstring {
    new_jstr(&mut env, &protoformat::budget_name(chunks))
}

#[no_mangle]
pub extern "system" fn Java_com_iqmax_ima_CoreNative_nativeProtoBudgetScale(_env: JNIEnv, _this: JObject, budget_chunks: jint) -> jdouble {
    protoformat::budget_learn_scale(budget_chunks)
}

#[no_mangle]
pub extern "system" fn Java_com_iqmax_ima_CoreNative_nativeProtoBudgetLabel(
    mut env: JNIEnv,
    _this: JObject,
    name: JString,
    chunks: jint,
    chunk_tokens: jint,
) -> jstring {
    let n = jstr(&mut env, &name);
    new_jstr(&mut env, &protoformat::budget_label(&n, chunks, chunk_tokens))
}

#[no_mangle]
pub extern "system" fn Java_com_iqmax_ima_CoreNative_nativeProtoCustomLabel(mut env: JNIEnv, _this: JObject, chunks: jint, chunk_tokens: jint) -> jstring {
    new_jstr(&mut env, &protoformat::custom_label(chunks, chunk_tokens))
}

#[no_mangle]
pub extern "system" fn Java_com_iqmax_ima_CoreNative_nativeProtoClampCustomChunks(_env: JNIEnv, _this: JObject, chunks: jint) -> jint {
    protoformat::clamp_custom_chunks(chunks)
}

#[no_mangle]
pub extern "system" fn Java_com_iqmax_ima_CoreNative_nativeProtoTrainMoreLabel(mut env: JNIEnv, _this: JObject, chunks: jint) -> jstring {
    new_jstr(&mut env, &protoformat::train_more_label(chunks))
}

#[no_mangle]
pub extern "system" fn Java_com_iqmax_ima_CoreNative_nativeProtoBudgetPrefKey(mut env: JNIEnv, _this: JObject, index: jint) -> jstring {
    new_jstr(&mut env, &protoformat::budget_pref_key(index))
}

#[no_mangle]
pub extern "system" fn Java_com_iqmax_ima_CoreNative_nativeProtoBudgetPrefIndex(mut env: JNIEnv, _this: JObject, key: JString) -> jint {
    let k = jstr(&mut env, &key); // a null key reads as "", which is no key: -1
    protoformat::budget_pref_index(&k)
}

#[no_mangle]
pub extern "system" fn Java_com_iqmax_ima_CoreNative_nativeProtoCustomChunksFromTyped(mut env: JNIEnv, _this: JObject, typed: JString, last_valid: jint) -> jint {
    let t = jstr(&mut env, &typed); // null reads as "", which keeps clamped last_valid, like Kotlin null
    protoformat::custom_chunks_from_typed(&t, last_valid)
}

#[no_mangle]
pub extern "system" fn Java_com_iqmax_ima_CoreNative_nativeProtoFmtEta(mut env: JNIEnv, _this: JObject, sec: jlong) -> jstring {
    new_jstr(&mut env, &protoformat::fmt_eta(sec))
}

// ---- Step 4k (v1.49.13): stream-choice rules and refusal texts of the automatic prototype (appcore/src/protostream.rs) ----

#[no_mangle]
pub extern "system" fn Java_com_iqmax_ima_CoreNative_nativeProtoMinStreamTokens(_env: JNIEnv, _this: JObject, chunks: jint, chunk_tokens: jint) -> jlong {
    protostream::min_stream_tokens(chunks, chunk_tokens)
}

#[no_mangle]
pub extern "system" fn Java_com_iqmax_ima_CoreNative_nativeProtoPickStream(mut env: JNIEnv, _this: JObject, tokens: JLongArray, need: jlong) -> jint {
    let t = jlongs(&mut env, &tokens);
    protostream::pick_stream(&t, need)
}

#[no_mangle]
pub extern "system" fn Java_com_iqmax_ima_CoreNative_nativeProtoPickReadableStream(
    mut env: JNIEnv,
    _this: JObject,
    tokens: JLongArray,
    readable: JBooleanArray,
    need: jlong,
) -> jint {
    let t = jlongs(&mut env, &tokens);
    let r = jbools(&mut env, &readable);
    protostream::pick_readable_stream(&t, &r, need)
}

#[no_mangle]
pub extern "system" fn Java_com_iqmax_ima_CoreNative_nativeProtoSavedStreamIndex(
    mut env: JNIEnv,
    _this: JObject,
    names: JObjectArray,
    shas: JObjectArray,
    saved_sha: JString,
    saved_name: JString,
) -> jint {
    let ns = jstrs(&mut env, &names);
    let ss = jstrs(&mut env, &shas);
    let sha = jstr(&mut env, &saved_sha);
    let name = jstr(&mut env, &saved_name);
    protostream::saved_stream_index(&ns, &ss, &sha, &name)
}

#[no_mangle]
pub extern "system" fn Java_com_iqmax_ima_CoreNative_nativeProtoSkippedUnreadable(
    mut env: JNIEnv,
    _this: JObject,
    tokens: JLongArray,
    readable: JBooleanArray,
    need: jlong,
    chosen: jint,
) -> jintArray {
    let t = jlongs(&mut env, &tokens);
    let r = jbools(&mut env, &readable);
    let skipped = protostream::skipped_unreadable(&t, &r, need, chosen);
    int_array(&mut env, &skipped)
}

#[no_mangle]
pub extern "system" fn Java_com_iqmax_ima_CoreNative_nativeProtoSkippedUnreadableNote(mut env: JNIEnv, _this: JObject, names: JObjectArray) -> jstring {
    let ns = jstrs(&mut env, &names);
    new_jstr(&mut env, &protostream::skipped_unreadable_note(&ns))
}

#[no_mangle]
pub extern "system" fn Java_com_iqmax_ima_CoreNative_nativeProtoIsCheckpointStream(
    mut env: JNIEnv,
    _this: JObject,
    cand_sha: JString,
    cand_name: JString,
    saved_sha: JString,
    saved_name: JString,
) -> jboolean {
    let cs = jstr(&mut env, &cand_sha);
    let cn = jstr(&mut env, &cand_name);
    let ss = jstr(&mut env, &saved_sha);
    let sn = jstr(&mut env, &saved_name);
    protostream::is_checkpoint_stream(&cs, &cn, &ss, &sn) as jboolean
}

#[no_mangle]
pub extern "system" fn Java_com_iqmax_ima_CoreNative_nativeProtoOffsetError(
    mut env: JNIEnv,
    _this: JObject,
    checkpoint: JString,
    processed_tokens: jlong,
    stream_tokens: jlong,
    stream_name: JString,
) -> jstring {
    let c = jstr(&mut env, &checkpoint);
    let s = jstr(&mut env, &stream_name);
    new_jstr(&mut env, &protostream::offset_error(&c, processed_tokens, stream_tokens, &s))
}

#[no_mangle]
pub extern "system" fn Java_com_iqmax_ima_CoreNative_nativeProtoShortStreamError(
    mut env: JNIEnv,
    _this: JObject,
    stream_name: JString,
    start_token: jlong,
    stream_tokens: jlong,
    budget_chunks: jint,
    chunk_tokens: jint,
) -> jstring {
    let s = jstr(&mut env, &stream_name);
    new_jstr(&mut env, &protostream::short_stream_error(&s, start_token, stream_tokens, budget_chunks, chunk_tokens))
}

#[no_mangle]
pub extern "system" fn Java_com_iqmax_ima_CoreNative_nativeProtoStreamMismatchError(
    mut env: JNIEnv,
    _this: JObject,
    checkpoint: JString,
    saved_stream: JString,
    saved_sha: JString,
    stream_name: JString,
    stream_sha: JString,
) -> jstring {
    let c = jstr(&mut env, &checkpoint);
    let ss = jstr(&mut env, &saved_stream);
    let ssha = jstr(&mut env, &saved_sha);
    let sn = jstr(&mut env, &stream_name);
    let nsha = jstr(&mut env, &stream_sha);
    new_jstr(&mut env, &protostream::stream_mismatch_error(&c, &ss, &ssha, &sn, &nsha))
}

#[no_mangle]
pub extern "system" fn Java_com_iqmax_ima_CoreNative_nativeProtoUnreadableStreamError(mut env: JNIEnv, _this: JObject, stream_name: JString) -> jstring {
    let s = jstr(&mut env, &stream_name);
    new_jstr(&mut env, &protostream::unreadable_stream_error(&s))
}

#[no_mangle]
pub extern "system" fn Java_com_iqmax_ima_CoreNative_nativeProtoContinueHint(
    mut env: JNIEnv,
    _this: JObject,
    load_name: JString,
    has_count: jboolean,
    processed_tokens: jlong,
    chosen: jboolean,
    stream_recorded: jboolean,
) -> jstring {
    let n = jstr(&mut env, &load_name);
    let count = if has_count != 0 { Some(processed_tokens) } else { None };
    new_jstr(&mut env, &protostream::continue_hint(&n, count, chosen != 0, stream_recorded != 0))
}

#[no_mangle]
pub extern "system" fn Java_com_iqmax_ima_CoreNative_nativeProtoReportBoundaryHit(mut env: JNIEnv, _this: JObject, step: jint) -> jstring {
    new_jstr(&mut env, &protoreport::boundary_hit(step))
}

#[no_mangle]
pub extern "system" fn Java_com_iqmax_ima_CoreNative_nativeProtoReportStartLine(mut env: JNIEnv, _this: JObject, result: JString) -> jstring {
    let r = jstr(&mut env, &result);
    new_jstr(&mut env, &protoreport::start_line(&r))
}

#[no_mangle]
pub extern "system" fn Java_com_iqmax_ima_CoreNative_nativeProtoReportSampleSummary(mut env: JNIEnv, _this: JObject, result: JString) -> jstring {
    let r = jstr(&mut env, &result);
    new_jstr(&mut env, &protoreport::sample_summary(&r))
}

#[no_mangle]
pub extern "system" fn Java_com_iqmax_ima_CoreNative_nativeProtoReportLongSampleMeta(mut env: JNIEnv, _this: JObject, sample: JString) -> jstring {
    let c = jstr(&mut env, &sample);
    new_jstr(&mut env, &protoreport::long_sample_meta(&c))
}

#[no_mangle]
pub extern "system" fn Java_com_iqmax_ima_CoreNative_nativeProtoReportLongSampleBlock(mut env: JNIEnv, _this: JObject, result: JString) -> jstring {
    let r = jstr(&mut env, &result);
    new_jstr(&mut env, &protoreport::long_sample_block(&r))
}

#[no_mangle]
pub extern "system" fn Java_com_iqmax_ima_CoreNative_nativeProtoReportManualLine(mut env: JNIEnv, _this: JObject, manual: JString) -> jstring {
    let m = jstr(&mut env, &manual);
    new_jstr(&mut env, &protoreport::manual_line(&m))
}

#[no_mangle]
pub extern "system" fn Java_com_iqmax_ima_CoreNative_nativeProtoReportSpecSummary(mut env: JNIEnv, _this: JObject, spec: JString) -> jstring {
    let s = jstr(&mut env, &spec);
    new_jstr(&mut env, &protoreport::spec_summary(&s))
}

#[no_mangle]
pub extern "system" fn Java_com_iqmax_ima_CoreNative_nativeProtoReportCheckRows(mut env: JNIEnv, _this: JObject, result: JString) -> jobjectArray {
    let r = jstr(&mut env, &result);
    let rows = protoreport::check_rows(&r);
    let mut flat: Vec<String> = Vec::with_capacity(rows.len() * 3);
    for row in rows {
        flat.push(row.name);
        flat.push(if row.ok { "1".to_string() } else { "0".to_string() });
        flat.push(row.detail);
    }
    str_array(&mut env, &flat)
}
