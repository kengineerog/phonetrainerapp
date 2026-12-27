//! Status lines of the Datasets-tab download batch (Rust migration step 4b, v1.42.0).
//!
//! Replaces the Kotlin object `DownloadText` (v1.33.0). The texts are built here and read through
//! `CoreNative.download*`; `DownloadTextTest` is the parity oracle through the host library and
//! these Rust tests pin the same lines:
//! - `IDLE` = `"Idle."`, `BUSY` = `"A download is already running"`;
//! - `begin(files, target)` = `"Downloading N file(s) → target…"`;
//! - `progress(index, files, target, path, have, total)` = `"Downloading i/N → target: path\n"` +
//!   `fmt_bytes(have)` + `" / "` + `fmt_bytes(total)` (the same byte sizes as the manifest text
//!   and the UI `fmtBytes`);
//! - `failed(path, error)` = `"Failed path: error"`;
//! - `finished(ok, files, target)` = `"Download finished: ok/N files verified → target."`.
//!
//! The counts, sizes and texts pass through unchanged: the core never clamps caller numbers, and
//! Unicode (arrow, ellipsis, emoji) and newlines in a path or error text are kept. There are no
//! Android or JNI types here.

use crate::fmt_bytes;

/// The idle status line (`DownloadText.IDLE`).
pub const IDLE: &str = "Idle.";
/// The busy toast text (`DownloadText.BUSY`).
pub const BUSY: &str = "A download is already running";

/// First line of a batch before the first file starts.
pub fn begin(files: i32, target: &str) -> String {
    format!("Downloading {} file(s) → {}…", files, target)
}

/// Progress line of file `index` (1-based) of `files`: the file name and bytes done / total.
pub fn progress(index: i32, files: i32, target: &str, path: &str, have: i64, total: i64) -> String {
    format!(
        "Downloading {}/{} → {}: {}\n{} / {}",
        index,
        files,
        target,
        path,
        fmt_bytes(have),
        fmt_bytes(total)
    )
}

/// Interim line when one file of the batch fails; the batch continues with the next file.
pub fn failed(path: &str, error: &str) -> String {
    format!("Failed {}: {}", path, error)
}

/// Final line of the batch: how many files verified and where they went.
pub fn finished(ok: i32, files: i32, target: &str) -> String {
    format!("Download finished: {}/{} files verified → {}.", ok, files, target)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn batch_lines_match_the_replaced_kotlin_texts() {
        let target = "microSD (SDCARD)";
        assert_eq!(begin(2, target), "Downloading 2 file(s) → microSD (SDCARD)…");
        assert_eq!(finished(2, 2, target), "Download finished: 2/2 files verified → microSD (SDCARD).");
        assert_eq!(
            progress(1, 2, target, "train.csv", 0, 1_200_000),
            "Downloading 1/2 → microSD (SDCARD): train.csv\n0 B / 1.1 MB"
        );
        assert_eq!(
            progress(2, 2, "internal storage", "input.txt", 1_000_000, 1_100_000),
            format!(
                "Downloading 2/2 → internal storage: input.txt\n{} / {}",
                crate::fmt_bytes(1_000_000),
                crate::fmt_bytes(1_100_000)
            )
        );
        assert_eq!(
            failed("train.csv", "network unavailable (no connection or timeout)"),
            "Failed train.csv: network unavailable (no connection or timeout)"
        );
        assert_eq!(finished(0, 2, "internal storage"), "Download finished: 0/2 files verified → internal storage.");
    }

    #[test]
    fn fixed_texts_byte_units_and_odd_inputs() {
        assert_eq!(IDLE, "Idle.");
        assert_eq!(BUSY, "A download is already running");
        assert_eq!(
            progress(1, 1, "microSD (SDCARD)", "input.txt", 0, 1),
            "Downloading 1/1 → microSD (SDCARD): input.txt\n0 B / 1 B"
        );
        // Sizes follow the shared fmt_bytes rule (B, KB 1 decimal, MB 1 decimal, GB 2 decimals).
        assert_eq!(progress(1, 1, "t", "p", 1_073_741_824, 1024), "Downloading 1/1 → t: p\n1.00 GB / 1.0 KB");
        assert_eq!(progress(1, 1, "t", "p", -1, 1023), "Downloading 1/1 → t: p\n-1 B / 1023 B");
        // Unicode, emoji and newlines in a path or error text pass through unchanged.
        assert_eq!(failed("dir/😀.parquet", "bad\nline"), "Failed dir/😀.parquet: bad\nline");
        // Zero or negative counts format as given (no clamping in the core).
        assert_eq!(begin(0, "internal storage"), "Downloading 0 file(s) → internal storage…");
        assert_eq!(finished(0, 0, "internal storage"), "Download finished: 0/0 files verified → internal storage.");
        assert_eq!(progress(0, 0, "t", "p", 0, 0), "Downloading 0/0 → t: p\n0 B / 0 B");
    }
}
