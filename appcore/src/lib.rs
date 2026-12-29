//! IMA core logic in Rust (`libima_core.so`, crate `ima_core`).
//!
//! Modules:
//! - the pure texts and numbers of the Hardware-tab "System checks" card (v1.35.0, formerly the
//!   Kotlin object `SystemChecks`): no I/O, no state, deterministic;
//! - streaming SHA-256 and checkpoint manifest verification (`hash.rs`, v1.36.0, migration step
//!   2): file and file-descriptor hashing plus the manifest rules of `Model::loadCheckpoint`;
//! - Hugging Face tree JSON parsing (`hf.rs`, v1.37.0, migration step 3a; audit fixes v1.37.1):
//!   the file rows of a tree API page (`Datasets.fetchTree`) and the first file path
//!   (`HfAuth.firstFile`);
//! - Hugging Face metadata and search JSON parsing (`hfmeta.rs`, v1.38.0, migration step 3b):
//!   the catalogue search rows (`Datasets.search`) and the metadata object of
//!   `Datasets.fetchMeta` (card configs, `data_files` patterns, `dataset_info`, served splits);
//! - saved Datasets-tab JSON (`prefs.rs`, v1.39.0, migration step 3c): the stored search
//!   results (`DatasetsResults`) and the saved dataset summary and metadata facts
//!   (`DatasetSummary`);
//! - saved screen-form JSON (`forms.rs`, v1.40.0, migration step 3d): `DatasetsForm`,
//!   `TrainingForm` with its engine config JSON, `TrainingExtras`, `VocabularyForm` and
//!   `ExperimentForm`, with the clamp, default and org.json field rules of the replaced code;
//! - download status lines (`download.rs`, v1.42.0, migration step 4b): the `DownloadText` batch
//!   begin, progress, failed and finished texts with the UI byte sizes;
//! - dataset config/split resolution (`configsplit.rs`, v1.43.0, migration step 4c): the
//!   `ConfigSplitIndex` rules (card path globs, split names in file names and folders, config
//!   folders and the single-config rule), data-file names, and the label and tag texts;
//! - spinner index restore (`restoreindex.rs`, v1.44.0, migration step 4d): the `restoreIndex`
//!   rule (the stored key match wins, else the previous position clamped);
//! - token-stream sidecar `stream.json` (`streamidentity.rs`, v1.45.0, migration step 4e): the
//!   `StreamIdentity` parse and write rules of a prototype checkpoint's recorded stream.
//! - shared org.json 20240303-compatible JSON field readers (`jsonfields.rs`, v1.45.1):
//!   `opt_int`, `opt_long`, `opt_bool` and `opt_string` (and `opt_double` since v1.49.8) for
//!   `forms.rs`, `hf.rs`, `hfmeta.rs`, `streamidentity.rs` and `protohistory.rs` (moved from
//!   those modules without behavior change).
//! - update version compare (`version_newer`, the `Updates.isNewer` rule) and Datasets
//!   network-error text selection (`net_error`, the message rule of `NetError.text`)
//!   (`netupdate.rs`, v1.49.6, migration step 4g; the trim rule matches Kotlin `String.trim()`
//!   since v1.49.7).
//! - run-history JSON of the automatic prototype (`protohistory.rs`, v1.49.8, migration step 4h):
//!   the `PrototypeStore.historyEntry` entry rule, the first-use seeding of `loadHistory` and
//!   the newest-first `appendHistory` rule (at most 32 entries since v1.49.26; 12 before); since v1.49.25 the 17 entry
//!   fields include the four held-out probe fields (`probeStartToken`, `probeTokens`,
//!   `probeBeforeNll`, `probeAfterNll`). Since v1.49.41 `csv` turns a history array into CSV
//!   text for the Dashboard export button (header line plus one row per object entry). Since
//!   v1.50.0 `merge_json` adds an imported history array to the stored one (v1.50.1: duplicates
//!   match by the canonical 17 fields).
//! - mask and evaluation rules of the automatic prototype (`protoeval.rs`, v1.49.10, migration
//!   step 4i; audit follow-up v1.49.11; the arm mask note since v1.49.12): the vocabulary mask
//!   and uniform-reference label rules, the org.json mask reads, the held-out reference
//!   choice and the mask note of an experiment arm.
//! - rate, budget and label texts of the automatic prototype (`protoformat.rs`, v1.49.12,
//!   migration step 4j): the engine learning-rate rule and its texts, the budget table with
//!   its labels, the Custom budget rules, the stable budget settings keys, the ETA text and
//!   the grouped integer texts (`%,d`).
//! - stream-choice rules and refusal texts of the automatic prototype (`protostream.rs`,
//!   v1.49.13, migration step 4k): the budget need and the stream choice for fresh and
//!   continued runs, the skipped-unreadable list and note, the checkpoint-stream test, the
//!   offset, short-stream, mismatch and unreadable-stream error texts and the Continue hint.
//! - report text helpers of the automatic prototype (`protoreport.rs`, v1.49.14, migration
//!   step 4l): the boundary-hit, start, sample-summary, long-sample meta and block, manual
//!   check, spec-summary and check-row texts of `PrototypeReport` that need no float
//!   formatting or dates.
//!
//! The crate has no Android or JNI types; the JNI bridge is `bridge.rs` and the Kotlin side is
//! `CoreNative.kt` plus the existing callers (`SystemChecks.kt`, `Datasets.kt`,
//! `CheckpointStore.kt`, `StreamIdentity.kt`). Host JVM tests load a host build of this
//! library, so the same assertions check the Rust code.

mod bridge;
pub mod configsplit;
pub mod download;
pub mod forms;
pub mod hash;
pub mod hf;
pub mod hfmeta;
mod jsonfields;
pub mod netupdate;
pub mod prefs;
pub mod protoeval;
pub mod protoformat;
pub mod protohistory;
pub mod protoreport;
pub mod protostream;
pub mod restoreindex;
pub mod streamidentity;

pub const STORAGE_TITLE: &str = "Storage target";
pub const TOKEN_TITLE: &str = "Hugging Face token";
pub const VULKAN_TITLE: &str = "Vulkan GPU";
pub const OPENCL_TITLE: &str = "OpenCL GPU";
pub const CPU_TITLE: &str = "App CPU";
pub const RAM_TITLE: &str = "RAM";

/// Row level; the integer values are the Kotlin `SystemChecks.Level` ordinals
/// (OK = 0, WARN = 1, BAD = 2, INFO = 3).
#[derive(Clone, Copy, Debug, PartialEq, Eq)]
#[repr(i32)]
pub enum Level {
    Ok = 0,
    Warn = 1,
    Bad = 2,
    Info = 3,
}

impl Level {
    /// Level from the Kotlin `SystemChecks.Level` ordinal (0 OK, 1 WARN, 2 BAD, 3 INFO);
    /// anything else is INFO.
    pub fn from_ordinal(v: i32) -> Level {
        match v {
            0 => Level::Ok,
            1 => Level::Warn,
            2 => Level::Bad,
            _ => Level::Info,
        }
    }
}

/// One row of the System checks card: title, short chip, detail line, percent 0..100.
#[derive(Clone, Debug, PartialEq, Eq)]
pub struct Check {
    pub title: String,
    pub chip: String,
    pub detail: String,
    pub percent: i32,
    pub level: Level,
}

impl Check {
    fn new(title: &str, chip: &str, detail: String, percent: i32, level: Level) -> Check {
        Check { title: title.to_string(), chip: chip.to_string(), detail, percent, level }
    }

    /// The five fields in JNI order: title, chip, detail, percent (decimal text), level
    /// (ordinal text).
    pub fn fields(&self) -> [String; 5] {
        [self.title.clone(), self.chip.clone(), self.detail.clone(), self.percent.to_string(), (self.level as i32).to_string()]
    }
}

/// Version text shown in the card subtitle (and by the host benchmark).
pub fn version() -> String {
    format!("ima_core {} (Rust)", env!("CARGO_PKG_VERSION"))
}

/// Fixed-point text with Java `String.format(Locale.US, "%.Nf", v)` behaviour for the
/// non-negative values this module formats: round the exact value half-up at the last digit.
fn fmt_fixed(v: f64, digits: usize) -> String {
    let scale = 10f64.powi(digits as i32);
    let scaled = (v * scale + 0.5).floor();
    let s = 10i64.pow(digits as u32);
    let n = scaled as i64;
    if digits == 0 {
        n.to_string()
    } else {
        format!("{}.{:0w$}", n / s, n % s, w = digits)
    }
}

/// Binary byte unit of `fmt_bytes` and the two switch points where one decimal would round to
/// 1024.0: `ceil(1023.95 × 1024) = 1_048_525` and `ceil(1023.95 × 1 MiB) = 1_073_689_396`
/// (behaviour in v1.49.18, named constants since v1.49.19; `Ui.kt` has the same three values).
const BYTES_KB: i64 = 1024;
const BYTES_MB_SWITCH: i64 = 1_048_525;
const BYTES_GB_SWITCH: i64 = 1_073_689_396;

/// Byte sizes as the UI shows them: `B`, `KB` (1 decimal), `MB` (1 decimal), `GB` (2 decimals),
/// binary units (1024), same thresholds and texts as `fmtBytes` in Ui.kt. Since v1.49.18 the unit
/// follows the rounded value, so the text never reads `1024.0 KB` or `1024.0 MB`: the switch is
/// where one decimal would round to 1024.0 (1023.95 × 1024 = 1_048_524.8 and
/// 1023.95 × 1 MiB = 1_073_689_395.2, rounded up to whole bytes), i.e. 1 MiB − 51 B reads
/// `1.0 MB` and 1 GiB − 52,428 B reads `1.00 GB`. The switch points are the named constants
/// `BYTES_MB_SWITCH` and `BYTES_GB_SWITCH`.
pub fn fmt_bytes(b: i64) -> String {
    if b >= BYTES_GB_SWITCH {
        format!("{} GB", fmt_fixed(b as f64 / 1_073_741_824.0, 2))
    } else if b >= BYTES_MB_SWITCH {
        format!("{} MB", fmt_fixed(b as f64 / 1_048_576.0, 1))
    } else if b >= BYTES_KB {
        format!("{} KB", fmt_fixed(b as f64 / 1024.0, 1))
    } else {
        format!("{} B", b)
    }
}

/// Percent of `done` in `total`, clamped to 0..100 (0 when the total is unknown).
pub fn percent_of(done: i64, total: i64) -> i32 {
    if total <= 0 || done <= 0 {
        return 0;
    }
    let p = (done as f64 * 100.0 / total as f64) as i64;
    p.clamp(0, 100) as i32
}

/// ProgressBar value for a row percent (the bars use max 1000).
pub fn bar(percent: i32) -> i32 {
    percent.clamp(0, 100) * 10
}

/// A saved token with its middle hidden: `hf_abcd…1234`; `…` for a token of 10 characters or
/// fewer. Length, head and tail count UTF-16 code units, like Kotlin `String.length`, `take(7)`
/// and `takeLast(4)` in the replaced code (tokens are ASCII, so this only matters for odd
/// input; a lone surrogate becomes U+FFFD).
pub fn mask_token(token: &str) -> String {
    let units: Vec<u16> = token.encode_utf16().collect();
    if units.len() <= 10 {
        "…".to_string()
    } else {
        let head = String::from_utf16_lossy(&units[..7]);
        let tail = String::from_utf16_lossy(&units[units.len() - 4..]);
        format!("{}…{}", head, tail)
    }
}

/// True for a gated Hugging Face flag other than "false" (auto and manual both need a token).
pub fn gated(gated: &str) -> bool {
    !(gated.is_empty() || gated == "false" || gated == "False")
}

/// Gated flag of Hugging Face metadata as a short note.
pub fn gated_note(gated: &str) -> String {
    if !gated_flag(gated) {
        "not gated".to_string()
    } else if gated == "auto" {
        "gated: auto (a token may be needed)".to_string()
    } else {
        format!("GATED ({}): needs a Hugging Face token with access", gated)
    }
}

// Private alias so the `gated` parameter names in the functions below do not shadow the
// `gated()` helper.
fn gated_flag(g: &str) -> bool {
    gated(g)
}

/// Storage target row: is the microSD card the storage target, how much space is free, and are
/// the verified manifest files really there. `app_files` / `app_bytes` are the verified files
/// in internal app storage (manifest `storage` = "app"); under a microSD target they turn the
/// row to WARN (`PARTLY INTERNAL` / `IN INTERNAL`).
#[allow(clippy::too_many_arguments)]
pub fn storage(
    label: &str,
    saf: bool,
    removable: bool,
    ok: bool,
    free_known: bool,
    free_bytes: i64,
    total_bytes: i64,
    ds_files: i32,
    ds_bytes: i64,
    app_files: i32,
    app_bytes: i64,
) -> Check {
    let app_note = if saf && app_files > 0 {
        format!(
            " · {} file(s) · {} are in internal app storage (download them again to move them to the microSD card)",
            app_files,
            fmt_bytes(app_bytes)
        )
    } else {
        String::new()
    };
    let stored = format!("stored datasets: {} file(s) · {}{}", ds_files, fmt_bytes(ds_bytes), app_note);
    let free_pct = percent_of(free_bytes, total_bytes);
    let free = if free_known {
        format!("free {} of {} ({}% free) · {}", fmt_bytes(free_bytes), fmt_bytes(total_bytes), free_pct, stored)
    } else {
        format!("free space unknown · {}", stored)
    };
    if saf && !ok {
        Check::new(
            STORAGE_TITLE,
            "PERMISSION",
            format!("{} · Storage folder permission is missing: Settings → Choose storage folder. · {}", label, stored),
            0,
            Level::Bad,
        )
    } else if saf && removable && app_files > 0 {
        let chip = if app_files >= ds_files { "IN INTERNAL" } else { "PARTLY INTERNAL" };
        Check::new(STORAGE_TITLE, chip, format!("microSD card: {} · {}", label, free), free_pct, Level::Warn)
    } else if saf && removable {
        Check::new(STORAGE_TITLE, "MICROSD", format!("microSD card: {} · {}", label, free), free_pct, Level::Ok)
    } else if saf {
        Check::new(STORAGE_TITLE, "NOT MICROSD", format!("SAF folder on non-removable storage: {} · {}", label, free), free_pct, Level::Warn)
    } else {
        Check::new(STORAGE_TITLE, "INTERNAL", format!("internal app storage (no microSD folder chosen) · {}", free), free_pct, Level::Warn)
    }
}

/// Last inspected dataset row: verified bytes of all files (the "percentage of all dataset").
pub fn dataset(id: &str, verified_files: i32, verified_bytes: i64, total_files: i32, total_bytes: i64, gated_flag_value: &str) -> Check {
    if id.is_empty() {
        return Check::new(
            "Dataset",
            "NONE",
            "No dataset inspected yet. Open the Datasets tab and inspect a dataset; its downloaded share of all files shows here.".to_string(),
            0,
            Level::Info,
        );
    }
    let pct = percent_of(verified_bytes, total_bytes);
    let chip = if total_bytes > 0 && verified_bytes >= total_bytes { "COMPLETE".to_string() } else { format!("{}%", pct) };
    let files = if total_files > 0 { format!("{} of {} files", verified_files, total_files) } else { format!("{} file(s)", verified_files) };
    let detail = format!(
        "{} on disk · {} of {} verified ({}%) · {}",
        files,
        fmt_bytes(verified_bytes),
        fmt_bytes(total_bytes),
        pct,
        gated_note(gated_flag_value)
    );
    Check::new(&format!("Dataset: {}", id), &chip, detail, pct, if verified_bytes > 0 { Level::Ok } else { Level::Info })
}

/// Hugging Face token row; the detail tells where to put the token. When the last inspected
/// dataset (`gated_id`, `gated_flag_value`) is gated, the detail adds that `Test token` checks
/// whether the token can open that dataset.
pub fn token(token: &str, gated_id: &str, gated_flag_value: &str) -> Check {
    let gnote = if !gated_id.is_empty() && gated_flag(gated_flag_value) {
        format!(
            "\nInspected dataset {}: {}. Test token checks whether the token can open it.",
            gated_id,
            gated_note(gated_flag_value)
        )
    } else {
        String::new()
    };
    if token.is_empty() {
        Check::new(
            TOKEN_TITLE,
            "NOT SET",
            format!(
                "No token saved. Put a read token in Settings → Hugging Face access (field hf_…), tap Save token, then tap Test token here. Gated datasets (for example lmsys) need it.{}",
                gnote
            ),
            0,
            Level::Warn,
        )
    } else {
        Check::new(
            TOKEN_TITLE,
            "SET",
            format!(
                "Saved token {} (app-private preferences, sent only to huggingface.co). Tap Test token to check it.{}",
                mask_token(token),
                gnote
            ),
            100,
            Level::Ok,
        )
    }
}

/// Detail of the token row while the background check runs.
pub fn token_testing(detail: &str) -> String {
    format!("{}\nTesting token…", detail)
}

/// Token row with a typed check result appended on its own line. `status`: 0 = VALID,
/// 1 = REJECTED, 2 = NO_ACCESS, 3 = NOT_CHECKED (any other value is treated as NOT_CHECKED,
/// so a row never stays green on an unknown result). A failed check turns the row to WARN
/// with a matching chip and an empty bar.
pub fn with_result(mut c: Check, status: i32, text: &str) -> Check {
    c.detail = format!("{}\n{}", c.detail, text);
    match status {
        0 => c,
        1 => {
            c.chip = "REJECTED".to_string();
            c.percent = 0;
            c.level = Level::Warn;
            c
        }
        2 => {
            c.chip = "NO ACCESS".to_string();
            c.percent = 0;
            c.level = Level::Warn;
            c
        }
        _ => {
            c.chip = "NOT CHECKED".to_string();
            c.percent = 0;
            c.level = Level::Warn;
            c
        }
    }
}

/// A GPU row for an API the hardware probe did not describe.
pub fn gpu_no_data(title: &str) -> Check {
    Check::new(title, "NO DATA", "The hardware probe returned no data for this API.".to_string(), 0, Level::Warn)
}

/// Vulkan state from the hardware probe: loader, devices, compute backend (probe only in v1).
pub fn vulkan(loader: bool, devices: i32, device_name: &str, compute_backend: bool) -> Check {
    if !loader {
        Check::new(VULKAN_TITLE, "NO LOADER", "Vulkan loader: no — this device has no Vulkan loader library.".to_string(), 0, Level::Warn)
    } else if devices <= 0 {
        Check::new(VULKAN_TITLE, "NO DEVICE", "Vulkan loader: yes · no Vulkan device found.".to_string(), 33, Level::Warn)
    } else if compute_backend {
        Check::new(
            VULKAN_TITLE,
            "READY",
            format!("Vulkan loader: yes · devices: {} · {} · compute backend: yes.", devices, device_name),
            100,
            Level::Ok,
        )
    } else {
        Check::new(
            VULKAN_TITLE,
            "PROBE ONLY",
            format!(
                "Vulkan loader: yes · devices: {} · {} · compute backend: no (probe only in v1; training and inference run on the CPU backend).",
                devices, device_name
            ),
            66,
            Level::Info,
        )
    }
}

/// OpenCL state from the hardware probe: loader, device, kernel build and kernel result.
pub fn opencl(loader: bool, device: bool, device_name: &str, kernel_build: bool, kernel_correct: bool, matvec_ms: f64) -> Check {
    if !loader {
        Check::new(OPENCL_TITLE, "NO LOADER", "OpenCL loader: no — this device has no OpenCL loader library.".to_string(), 0, Level::Warn)
    } else if !device {
        Check::new(OPENCL_TITLE, "NO DEVICE", "OpenCL loader: yes · no OpenCL device found.".to_string(), 25, Level::Warn)
    } else if !kernel_build {
        Check::new(OPENCL_TITLE, "NOT BUILT", format!("OpenCL device: {} · kernel build failed.", device_name), 50, Level::Warn)
    } else if !kernel_correct {
        Check::new(OPENCL_TITLE, "WRONG RESULT", format!("OpenCL device: {} · kernel built: yes · result mismatch.", device_name), 75, Level::Warn)
    } else {
        let ms = if matvec_ms > 0.0 { format!(" · matvec {} ms", fmt_fixed(matvec_ms, 2)) } else { String::new() };
        Check::new(
            OPENCL_TITLE,
            "KERNEL OK",
            format!("OpenCL device: {} · kernel built: yes · correct: yes{}.", device_name, ms),
            100,
            Level::Ok,
        )
    }
}

/// App process CPU in percent of one core (a negative value means no sample yet).
pub fn cpu(pct: i32, max_temp_c: f64) -> Check {
    if pct < 0 {
        return Check::new(
            CPU_TITLE,
            "SAMPLING",
            "No CPU sample yet; the value shows after the next refresh (about 1.5 s).".to_string(),
            0,
            Level::Info,
        );
    }
    let p = pct.clamp(0, 100);
    let temp = if max_temp_c > 0.0 { format!(" · max SoC temperature {} °C", fmt_fixed(max_temp_c, 1)) } else { String::new() };
    Check::new(
        CPU_TITLE,
        &format!("{}%", p),
        format!("{}% of one core since the last refresh (Android 8+ blocks whole-device CPU load for apps){}.", p, temp),
        p,
        if p >= 90 { Level::Warn } else { Level::Info },
    )
}

/// RAM use from telemetry: used = total - available (kB).
pub fn ram(total_kb: i64, avail_kb: i64) -> Check {
    if total_kb <= 0 {
        return Check::new(RAM_TITLE, "N/A", "RAM use is not reported by this device's telemetry.".to_string(), 0, Level::Info);
    }
    let avail = avail_kb.clamp(0, total_kb);
    let used_kb = total_kb - avail;
    let pct = percent_of(used_kb, total_kb);
    Check::new(
        RAM_TITLE,
        &format!("{}%", pct),
        format!(
            "used {} of {} · available {}",
            fmt_bytes(used_kb.saturating_mul(1024)),
            fmt_bytes(total_kb.saturating_mul(1024)),
            fmt_bytes(avail.saturating_mul(1024))
        ),
        pct,
        if pct >= 85 { Level::Warn } else { Level::Info },
    )
}

#[cfg(test)]
mod tests {
    use super::*;

    fn chk(title: &str, chip: &str, detail: &str, percent: i32, level: Level) -> Check {
        Check { title: title.to_string(), chip: chip.to_string(), detail: detail.to_string(), percent, level }
    }

    #[test]
    fn numbers_and_mask() {
        assert_eq!(percent_of(0, 10), 0);
        assert_eq!(percent_of(5, 0), 0);
        assert_eq!(percent_of(3, 3), 100);
        assert_eq!(percent_of(1, 3), 33);
        assert_eq!(percent_of(12, 10), 100);
        assert_eq!(bar(-5), 0);
        assert_eq!(bar(37), 370);
        assert_eq!(bar(100), 1000);
        assert_eq!(bar(150), 1000);
        assert_eq!(mask_token("hf_abcdefghijklmnop1234"), "hf_abcd…1234");
        assert_eq!(mask_token("hf_123"), "…");
        assert!(!gated(""));
        assert!(!gated("false"));
        assert!(!gated("False"));
        assert!(gated("auto"));
        assert!(gated("manual"));
        assert_eq!(fmt_bytes(508_600_000), "485.0 MB");
        assert_eq!(fmt_bytes(0), "0 B");
        assert_eq!(fmt_bytes(1024), "1.0 KB");
        assert_eq!(fmt_bytes(1_932_735_283), "1.80 GB");
        // v1.49.18: the unit follows the rounded value; nothing reads 1024.0 KB / 1024.0 MB.
        assert_eq!(fmt_bytes(1_048_524), "1023.9 KB");
        assert_eq!(fmt_bytes(1_048_525), "1.0 MB");
        assert_eq!(fmt_bytes(1_048_575), "1.0 MB");
        assert_eq!(fmt_bytes(1_073_689_395), "1023.9 MB");
        assert_eq!(fmt_bytes(1_073_689_396), "1.00 GB");
        assert_eq!(fmt_bytes(1_073_741_823), "1.00 GB");
        assert_eq!(fmt_fixed(41.26, 1), "41.3");
        assert_eq!(fmt_fixed(0.42, 2), "0.42");
        assert_eq!(version(), "ima_core 0.25.1 (Rust)");
        // UTF-16 code units like Kotlin String.length/take/takeLast: 3 + 4 emoji x 2 units = 11.
        assert_eq!(mask_token("hf_😀😀😀😀"), "hf_😀😀…😀😀");
    }

    #[test]
    fn storage_targets() {
        let free = 508_600_000i64;
        let total = 510_000_000i64;
        let micro = storage("microSD (SDCARD)", true, true, true, true, free, total, 4, 2_469_009, 0, 0);
        assert_eq!(micro.title, "Storage target");
        assert_eq!(micro.chip, "MICROSD");
        assert_eq!(micro.level, Level::Ok);
        assert_eq!(micro.percent, 99);
        assert_eq!(
            micro.detail,
            format!(
                "microSD card: microSD (SDCARD) · free {} of {} (99% free) · stored datasets: 4 file(s) · {}",
                fmt_bytes(free),
                fmt_bytes(total),
                fmt_bytes(2_469_009)
            )
        );
        // Manifest files in internal app storage are not on the card: the row turns to WARN.
        let partly = storage("microSD (SDCARD)", true, true, true, true, free, total, 4, 2_469_009, 2, 1_200_000);
        assert_eq!(partly.chip, "PARTLY INTERNAL");
        assert_eq!(partly.level, Level::Warn);
        assert_eq!(partly.percent, 99);
        assert!(partly.detail.contains(&format!(
            " · 2 file(s) · {} are in internal app storage (download them again to move them to the microSD card)",
            fmt_bytes(1_200_000)
        )));
        let all_in = storage("microSD (SDCARD)", true, true, true, true, free, total, 4, 2_469_009, 4, 2_469_009);
        assert_eq!(all_in.chip, "IN INTERNAL");
        assert_eq!(all_in.level, Level::Warn);

        let lost = storage("SAF folder (permission lost — choose the folder again)", true, false, false, true, free, total, 4, 2_469_009, 0, 0);
        assert_eq!(lost.chip, "PERMISSION");
        assert_eq!(lost.level, Level::Bad);
        assert_eq!(lost.percent, 0);
        assert_eq!(
            lost.detail,
            format!(
                "SAF folder (permission lost — choose the folder again) · Storage folder permission is missing: Settings → Choose storage folder. · stored datasets: 4 file(s) · {}",
                fmt_bytes(2_469_009)
            )
        );

        let saf = storage("SAF folder", true, false, true, true, free, total, 1, 8, 0, 0);
        assert_eq!(saf.chip, "NOT MICROSD");
        assert_eq!(saf.level, Level::Warn);
        assert_eq!(saf.percent, 99);
        assert_eq!(
            saf.detail,
            format!(
                "SAF folder on non-removable storage: SAF folder · free {} of {} (99% free) · stored datasets: 1 file(s) · 8 B",
                fmt_bytes(free),
                fmt_bytes(total)
            )
        );

        let internal = storage("internal app storage", false, false, true, true, free, total, 2, 100, 2, 100);
        assert_eq!(internal.chip, "INTERNAL");
        assert_eq!(internal.level, Level::Warn);
        assert_eq!(internal.percent, 99);
        assert_eq!(
            internal.detail,
            format!(
                "internal app storage (no microSD folder chosen) · free {} of {} (99% free) · stored datasets: 2 file(s) · 100 B",
                fmt_bytes(free),
                fmt_bytes(total)
            )
        );

        let unknown = storage("microSD (SDCARD)", true, true, true, false, 0, 0, 4, 2_469_009, 0, 0);
        assert_eq!(unknown.chip, "MICROSD");
        assert_eq!(unknown.percent, 0);
        assert_eq!(unknown.detail, format!("microSD card: microSD (SDCARD) · free space unknown · stored datasets: 4 file(s) · {}", fmt_bytes(2_469_009)));
    }

    #[test]
    fn dataset_share() {
        let none = dataset("", 0, 0, 0, 0, "");
        assert_eq!(none.title, "Dataset");
        assert_eq!(none.chip, "NONE");
        assert_eq!(none.level, Level::Info);
        assert_eq!(none.percent, 0);
        assert!(none.detail.starts_with("No dataset inspected yet."));

        let part = dataset("Trelis/tiny-shakespeare", 4, 2_469_009, 9, 2_475_039, "false");
        assert_eq!(part.title, "Dataset: Trelis/tiny-shakespeare");
        assert_eq!(part.chip, "99%");
        assert_eq!(part.level, Level::Ok);
        assert_eq!(part.percent, 99);
        assert_eq!(part.detail, format!("4 of 9 files on disk · {} of {} verified (99%) · not gated", fmt_bytes(2_469_009), fmt_bytes(2_475_039)));

        let half = dataset("a/b", 1, 500, 2, 1000, "manual");
        assert_eq!(half.chip, "50%");
        assert_eq!(half.percent, 50);
        assert!(half.detail.ends_with("(50%) · GATED (manual): needs a Hugging Face token with access"));

        let done = dataset("a/b", 9, 1000, 9, 1000, "auto");
        assert_eq!(done.chip, "COMPLETE");
        assert_eq!(done.percent, 100);
        assert!(done.detail.ends_with("(100%) · gated: auto (a token may be needed)"));

        let empty = dataset("a/b", 0, 0, 0, 0, "False");
        assert_eq!(empty.chip, "0%");
        assert_eq!(empty.level, Level::Info);
        assert_eq!(empty.detail, "0 file(s) on disk · 0 B of 0 B verified (0%) · not gated");
        assert_eq!(gated_note(""), "not gated");
    }

    #[test]
    fn token_row_and_result() {
        let none = token("", "", "");
        assert_eq!(none.title, "Hugging Face token");
        assert_eq!(none.chip, "NOT SET");
        assert_eq!(none.level, Level::Warn);
        assert_eq!(none.percent, 0);
        assert!(none.detail.contains("Settings → Hugging Face access"));
        assert!(none.detail.contains("Test token"));
        assert!(!none.detail.contains("Inspected dataset"));

        let set = token("hf_abcdefghijklmnop1234", "", "");
        assert_eq!(set.chip, "SET");
        assert_eq!(set.level, Level::Ok);
        assert_eq!(set.percent, 100);
        assert_eq!(set.detail, "Saved token hf_abcd…1234 (app-private preferences, sent only to huggingface.co). Tap Test token to check it.");

        // The inspected gated dataset is named; a non-gated one adds nothing.
        let gset = token("hf_abcdefghijklmnop1234", "lmsys/lmsys-chat-1m", "auto");
        assert_eq!(
            gset.detail,
            set.detail.clone() + "\nInspected dataset lmsys/lmsys-chat-1m: gated: auto (a token may be needed). Test token checks whether the token can open it."
        );
        let gnone = token("", "lmsys/lmsys-chat-1m", "manual");
        assert!(gnone.detail.ends_with(
            "\nInspected dataset lmsys/lmsys-chat-1m: GATED (manual): needs a Hugging Face token with access. Test token checks whether the token can open it."
        ));
        assert_eq!(token("hf_abcdefghijklmnop1234", "Trelis/tiny-shakespeare", "false").detail, set.detail);
        assert_eq!(token("hf_abcdefghijklmnop1234", "", "manual").detail, set.detail);

        assert_eq!(token_testing(&set.detail), set.detail.clone() + "\nTesting token…");

        // The chip follows the typed status, not the wording of the text.
        let tested = with_result(set.clone(), 0, "Token valid: user alice · token role read.");
        assert_eq!(tested.detail, set.detail.clone() + "\nToken valid: user alice · token role read.");
        assert_eq!(tested.chip, "SET");
        assert_eq!(tested.level, Level::Ok);
        assert_eq!(tested.percent, 100);
        let odd_valid = with_result(set.clone(), 0, "Access to the gated dataset: OK (HTTP 307).");
        assert_eq!(odd_valid.chip, "SET");
        // A VALID result keeps the base row untouched, including a WARN/BAD/INFO level.
        for lv in [Level::Warn, Level::Bad, Level::Info] {
            let base = Check { chip: "BASE".to_string(), level: lv, ..set.clone() };
            let kept = with_result(base, 0, "Token valid: user alice.");
            assert_eq!(kept.chip, "BASE");
            assert_eq!(kept.level, lv);
            assert_eq!(kept.percent, 100);
            assert_eq!(kept.title, "Hugging Face token");
            let failed = with_result(Check { chip: "BASE".to_string(), level: lv, ..set.clone() }, 1, "no");
            assert_eq!(failed.level, Level::Warn);
            assert_eq!(failed.percent, 0);
        }
        assert_eq!(Level::from_ordinal(0), Level::Ok);
        assert_eq!(Level::from_ordinal(1), Level::Warn);
        assert_eq!(Level::from_ordinal(2), Level::Bad);
        assert_eq!(Level::from_ordinal(3), Level::Info);
        assert_eq!(Level::from_ordinal(9), Level::Info);
        let rejected = with_result(set.clone(), 1, "Token rejected (HTTP 401).");
        assert_eq!(rejected.chip, "REJECTED");
        assert_eq!(rejected.level, Level::Warn);
        assert_eq!(rejected.percent, 0);
        assert_eq!(rejected.detail, set.detail.clone() + "\nToken rejected (HTTP 401).");
        let no_access = with_result(set.clone(), 2, "Access to the gated dataset: no access (HTTP 403).");
        assert_eq!(no_access.chip, "NO ACCESS");
        assert_eq!(no_access.level, Level::Warn);
        assert_eq!(no_access.percent, 0);
        let offline = with_result(set.clone(), 3, "Not checked: network unavailable.");
        assert_eq!(offline.chip, "NOT CHECKED");
        assert_eq!(offline.level, Level::Warn);
        assert_eq!(offline.percent, 0);
        // Unknown status never stays green.
        assert_eq!(with_result(set.clone(), 9, "?").chip, "NOT CHECKED");
        assert_eq!(gpu_no_data(VULKAN_TITLE).chip, "NO DATA");
        assert_eq!(gpu_no_data(VULKAN_TITLE).title, "Vulkan GPU");
        assert_eq!(gpu_no_data(OPENCL_TITLE).title, "OpenCL GPU");
    }

    #[test]
    fn gpu_stages() {
        assert_eq!(vulkan(false, 0, "", false).percent, 0);
        assert_eq!(vulkan(false, 0, "", false).chip, "NO LOADER");
        assert_eq!(vulkan(false, 0, "", false).level, Level::Warn);
        assert_eq!(vulkan(true, 0, "", false).percent, 33);
        assert_eq!(vulkan(true, 0, "", false).chip, "NO DEVICE");
        let probe = vulkan(true, 1, "Emulator Vulkan", false);
        assert_eq!(probe.title, "Vulkan GPU");
        assert_eq!(probe.percent, 66);
        assert_eq!(probe.chip, "PROBE ONLY");
        assert_eq!(probe.level, Level::Info);
        assert_eq!(
            probe.detail,
            "Vulkan loader: yes · devices: 1 · Emulator Vulkan · compute backend: no (probe only in v1; training and inference run on the CPU backend)."
        );
        let ready = vulkan(true, 2, "X", true);
        assert_eq!(ready.percent, 100);
        assert_eq!(ready.chip, "READY");
        assert_eq!(ready.level, Level::Ok);
        let long = vulkan(true, 1, "Goldfish GFXStream (SwiftShader Device (LLVM 10.0.0))", false);
        assert!(long.detail.contains("devices: 1 · Goldfish GFXStream (SwiftShader Device (LLVM 10.0.0)) · compute backend: no"));

        let no_loader = opencl(false, false, "", false, false, -1.0);
        assert_eq!(no_loader.title, "OpenCL GPU");
        assert_eq!(no_loader.chip, "NO LOADER");
        assert_eq!(no_loader.percent, 0);
        let no_dev = opencl(true, false, "", false, false, -1.0);
        assert_eq!(no_dev.percent, 25);
        assert_eq!(no_dev.chip, "NO DEVICE");
        let not_built = opencl(true, true, "GPU", false, false, -1.0);
        assert_eq!(not_built.percent, 50);
        assert_eq!(not_built.chip, "NOT BUILT");
        let wrong = opencl(true, true, "GPU", true, false, 0.5);
        assert_eq!(wrong.percent, 75);
        assert_eq!(wrong.chip, "WRONG RESULT");
        let ok = opencl(true, true, "Adreno", true, true, 0.42);
        assert_eq!(ok.percent, 100);
        assert_eq!(ok.chip, "KERNEL OK");
        assert_eq!(ok.level, Level::Ok);
        assert_eq!(ok.detail, "OpenCL device: Adreno · kernel built: yes · correct: yes · matvec 0.42 ms.");
        let ok_no_ms = opencl(true, true, "Adreno", true, true, -1.0);
        assert_eq!(ok_no_ms.detail, "OpenCL device: Adreno · kernel built: yes · correct: yes.");
    }

    #[test]
    fn cpu_and_ram() {
        let wait = cpu(-1, 40.0);
        assert_eq!(wait.title, "App CPU");
        assert_eq!(wait.chip, "SAMPLING");
        assert_eq!(wait.level, Level::Info);
        assert_eq!(wait.percent, 0);
        assert_eq!(wait.detail, "No CPU sample yet; the value shows after the next refresh (about 1.5 s).");
        let busy = cpu(37, 41.26);
        assert_eq!(busy.chip, "37%");
        assert_eq!(busy.percent, 37);
        assert_eq!(busy.level, Level::Info);
        assert_eq!(busy.detail, "37% of one core since the last refresh (Android 8+ blocks whole-device CPU load for apps) · max SoC temperature 41.3 °C.");
        let hot = cpu(95, -1.0);
        assert_eq!(hot.percent, 95);
        assert_eq!(hot.level, Level::Warn);
        assert_eq!(hot.detail, "95% of one core since the last refresh (Android 8+ blocks whole-device CPU load for apps).");
        assert_eq!(cpu(170, -1.0).percent, 100);
        assert_eq!(cpu(0, -1.0).percent, 0);

        let r = ram(5_700_000, 2_300_000);
        assert_eq!(r.title, "RAM");
        assert_eq!(r.chip, "59%");
        assert_eq!(r.percent, 59);
        assert_eq!(r.level, Level::Info);
        assert_eq!(
            r.detail,
            format!("used {} of {} · available {}", fmt_bytes(3_400_000 * 1024), fmt_bytes(5_700_000 * 1024), fmt_bytes(2_300_000 * 1024))
        );
        assert_eq!(ram(0, 0).chip, "N/A");
        assert_eq!(ram(1000, 100).level, Level::Warn);
        assert_eq!(ram(1000, 2000).percent, 0);
    }

    #[test]
    fn jni_fields() {
        let c = chk("T", "C", "D", 42, Level::Warn);
        assert_eq!(c.fields(), ["T".to_string(), "C".to_string(), "D".to_string(), "42".to_string(), "1".to_string()]);
        assert_eq!(Level::Ok as i32, 0);
        assert_eq!(Level::Bad as i32, 2);
        assert_eq!(Level::Info as i32, 3);
    }

    /// v1.49.18: the unit follows the rounded value, so no byte size reads `1024.0 KB` or
    /// `1024.0 MB`; the two switch points are 1023.95 × 1024 and 1023.95 × 1 MiB (whole bytes).
    #[test]
    fn fmt_bytes_promotes_before_1024() {
        assert_eq!(fmt_bytes(1_048_523), "1023.9 KB");
        assert_eq!(fmt_bytes(1_048_524), "1023.9 KB");
        assert_eq!(fmt_bytes(1_048_525), "1.0 MB");
        assert_eq!(fmt_bytes(1_048_576), "1.0 MB");
        assert_eq!(fmt_bytes(1_073_689_395), "1023.9 MB");
        assert_eq!(fmt_bytes(1_073_689_396), "1.00 GB");
        assert_eq!(fmt_bytes(1_073_741_824), "1.00 GB");
        // v1.49.19: the named switch points are the values the function switches at.
        assert_eq!(BYTES_KB, 1024);
        assert_eq!(fmt_bytes(BYTES_KB - 1), "1023 B");
        assert_eq!(fmt_bytes(BYTES_KB), "1.0 KB");
        assert_eq!(fmt_bytes(BYTES_MB_SWITCH - 1), "1023.9 KB");
        assert_eq!(fmt_bytes(BYTES_MB_SWITCH), "1.0 MB");
        assert_eq!(fmt_bytes(BYTES_GB_SWITCH - 1), "1023.9 MB");
        assert_eq!(fmt_bytes(BYTES_GB_SWITCH), "1.00 GB");
        for b in 1_044_480..=1_052_672i64 {
            assert!(!fmt_bytes(b).starts_with("1024."), "{} -> {}", b, fmt_bytes(b));
        }
        let mut b = 1_069_547_520i64;
        while b <= 1_077_936_128 {
            assert!(!fmt_bytes(b).starts_with("1024."), "{} -> {}", b, fmt_bytes(b));
            b += 65_536;
        }
    }
}
