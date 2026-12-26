//! Streaming SHA-256 and checkpoint manifest verification (Rust migration step 2, v1.36.0).
//!
//! Since v1.36.1 `verify_manifest` also enforces the 64 KiB manifest size cap itself, with the
//! message of `CheckpointStore` (which keeps its own check as the first line of defence).
//!
//! Replaces the Kotlin `MessageDigest` code of the former `Datasets.sha256File`, the SAF
//! verify step of `Datasets.download`, `StreamIdentity.hash(File)` and the whole
//! `CheckpointStore.verifyManifest` loop. There are no Android or JNI types here; the bridge is
//! in `bridge.rs` and the Kotlin side is `CoreNative.kt` plus its existing callers.
//!
//! The manifest rules are the rules of the engine's `Model::loadCheckpoint`
//! (engine/src/checkpoint.cpp) and of the replaced Kotlin function: same line format, same
//! messages, same blob sizes, same `engram_index.bin` magic. Error texts are part of the
//! behaviour because `CheckpointStore.importZip` shows them to the user.

use sha2::{Digest, Sha256};
use std::fs::File;
use std::io::Read;
use std::path::Path;

/// Read buffer of the streaming hash: 64 KiB, the buffer the Kotlin code used; the
/// buffer-size sweep in `examples/bench.rs` showed no gain for larger buffers here.
pub const BUF_SIZE: usize = 64 * 1024;

/// Lowercase hex text of a digest.
fn hex(digest: &[u8]) -> String {
    const HEX: &[u8; 16] = b"0123456789abcdef";
    let mut s = String::with_capacity(digest.len() * 2);
    for &b in digest {
        s.push(HEX[(b >> 4) as usize] as char);
        s.push(HEX[(b & 15) as usize] as char);
    }
    s
}

/// SHA-256 of a byte slice as 64 lowercase hex characters.
pub fn sha256_bytes(data: &[u8]) -> String {
    let mut h = Sha256::new();
    h.update(data);
    hex(&h.finalize())
}

/// Reads `r` to the end once and returns (hex SHA-256, bytes read). No seek and no file size
/// are needed, so pipes and SAF file descriptors work like plain files.
pub fn sha256_reader<R: Read>(mut r: R) -> std::io::Result<(String, u64)> {
    let mut h = Sha256::new();
    let mut buf = vec![0u8; BUF_SIZE];
    let mut total: u64 = 0;
    loop {
        match r.read(&mut buf) {
            Ok(0) => break,
            Ok(n) => {
                h.update(&buf[..n]);
                total += n as u64;
            }
            Err(e) if e.kind() == std::io::ErrorKind::Interrupted => continue,
            Err(e) => return Err(e),
        }
    }
    Ok((hex(&h.finalize()), total))
}

/// SHA-256 of the file at `path`: (64 lowercase hex characters, bytes hashed).
pub fn sha256_file(path: &Path) -> Result<(String, u64), String> {
    let f = File::open(path).map_err(|e| format!("cannot open {}: {}", path.display(), e))?;
    sha256_reader(f).map_err(|e| format!("cannot read {}: {}", path.display(), e))
}

/// SHA-256 of an open file descriptor. Takes ownership of `fd` and closes it on return (also
/// on error). Used for SAF documents: Kotlin opens a `ParcelFileDescriptor`, detaches the
/// descriptor and passes the number here, so a stored dataset file is read once through the
/// provider and never copied.
#[cfg(unix)]
pub fn sha256_fd(fd: i32) -> Result<(String, u64), String> {
    use std::os::unix::io::FromRawFd;
    if fd < 0 {
        return Err("invalid file descriptor".to_string());
    }
    // SAFETY: the caller transfers ownership of a valid, open descriptor (Kotlin
    // ParcelFileDescriptor.detachFd); `File` closes it when dropped, also on error.
    let f = unsafe { File::from_raw_fd(fd) };
    sha256_reader(f).map_err(|e| format!("cannot read file descriptor: {}", e))
}

/// Size cap of `manifest.sha256` (engine manifests are about 480 bytes).
pub const MANIFEST_MAX_BYTES: u64 = 64 * 1024;

/// Blobs `Model::loadCheckpoint` reads on load, with the exact byte sizes it requires.
pub const BLOB_SIZES: [(&str, u64); 5] = [
    ("weights.bin", 32_000_000),
    ("optimizer.bin", 32_000_000),
    ("kv.bin", 3_096_576),
    ("engram_index.bin", 125_008),
    ("optimizer_meta.bin", 768),
];

/// First 8 bytes of `engram_index.bin`.
pub const ENGRAM_MAGIC: &[u8; 8] = b"IMAEIDX1";

fn ascii_alnum(c: u16) -> bool {
    (b'a' as u16..=b'z' as u16).contains(&c) || (b'A' as u16..=b'Z' as u16).contains(&c) || (b'0' as u16..=b'9' as u16).contains(&c)
}

/// `[0-9a-f]{64}` on UTF-16 code units (Kotlin `HEX64_RE`).
fn lower_hex64(u: &[u16]) -> bool {
    u.len() == 64 && u.iter().all(|&c| (b'0' as u16..=b'9' as u16).contains(&c) || (b'a' as u16..=b'f' as u16).contains(&c))
}

/// `[A-Za-z0-9][A-Za-z0-9._-]*` on UTF-16 code units (Kotlin `NAME_RE`).
fn plain_name(u: &[u16]) -> bool {
    match u.first() {
        Some(&first) if ascii_alnum(first) => {
            u[1..].iter().all(|&c| ascii_alnum(c) || c == b'.' as u16 || c == b'-' as u16 || c == b'_' as u16)
        }
        _ => false,
    }
}

/// First 60 UTF-16 code units (Kotlin `line.take(60)`), lossy for a cut surrogate pair.
fn take60(u: &[u16]) -> String {
    String::from_utf16_lossy(&u[..u.len().min(60)])
}

/// Checks a checkpoint manifest against the files in `dir`, with the same rules and messages as
/// the former Kotlin `CheckpointStore.verifyManifest` (which mirrored the engine's
/// `Model::loadCheckpoint`):
/// - each non-empty line is exactly `"<64 lowercase hex>  <name>"`;
/// - no name is listed twice, every listed file exists and has that SHA-256;
/// - the five binary blobs are listed with their exact sizes;
/// - `state.json` is listed and not empty;
/// - `engram_index.bin` starts with `IMAEIDX1`;
/// - the text is at most `MANIFEST_MAX_BYTES` (64 KiB, checked before any file access).
///
/// `Ok(())` when the folder is a valid checkpoint, otherwise the message for the user.
pub fn verify_manifest(dir: &Path, manifest_text: &str) -> Result<(), String> {
    if manifest_text.len() as u64 > MANIFEST_MAX_BYTES {
        return Err("manifest.sha256 is too large".to_string());
    }
    let mut lines: Vec<&str> = Vec::new();
    for raw in manifest_text.split('\n') {
        let line = raw.trim_end_matches('\r');
        if !line.is_empty() {
            lines.push(line);
        }
    }
    if lines.is_empty() {
        return Err("manifest.sha256 is empty".to_string());
    }
    let mut seen: std::collections::HashSet<String> = std::collections::HashSet::new();
    for line in lines {
        let units: Vec<u16> = line.encode_utf16().collect();
        if units.len() < 68 || units[64] != b' ' as u16 || units[65] != b' ' as u16 {
            return Err(format!("bad manifest line: {}", take60(&units)));
        }
        let (hex_units, name_units) = (&units[..64], &units[66..]);
        if !lower_hex64(hex_units) || !plain_name(name_units) {
            return Err(format!("bad manifest line: {}", take60(&units)));
        }
        let hex = String::from_utf16_lossy(hex_units);
        let name = String::from_utf16_lossy(name_units);
        if !seen.insert(name.clone()) {
            return Err(format!("duplicate manifest entry: {}", name));
        }
        let file = dir.join(&name);
        if !file.is_file() {
            return Err(format!("manifest lists a missing file: {}", name));
        }
        let (got, _) = sha256_file(&file).map_err(|e| format!("cannot read {}: {}", name, e))?;
        if got != hex {
            return Err(format!("manifest mismatch: {}", name));
        }
    }
    for (name, size) in BLOB_SIZES {
        if !seen.contains(name) {
            return Err(format!("manifest does not list {}", name));
        }
        let len = std::fs::metadata(dir.join(name)).map(|m| m.len()).unwrap_or(0);
        if len != size {
            return Err(format!("{} is {} bytes, expected {}", name, len, size));
        }
    }
    if !seen.contains("state.json") {
        return Err("manifest does not list state.json".to_string());
    }
    if std::fs::metadata(dir.join("state.json")).map(|m| m.len()).unwrap_or(0) == 0 {
        return Err("state.json is empty".to_string());
    }
    let mut f = File::open(dir.join("engram_index.bin")).map_err(|e| format!("cannot read engram_index.bin: {}", e))?;
    let mut magic = [0u8; 8];
    match f.read_exact(&mut magic) {
        Ok(()) => {}
        Err(e) if e.kind() == std::io::ErrorKind::UnexpectedEof => return Err("engram_index.bin is too short".to_string()),
        Err(e) => return Err(format!("cannot read engram_index.bin: {}", e)),
    }
    if &magic != ENGRAM_MAGIC {
        return Err("engram_index.bin magic mismatch".to_string());
    }
    Ok(())
}

#[cfg(test)]
mod tests {
    use super::*;
    use std::fs;
    use std::path::PathBuf;
    use std::sync::atomic::{AtomicU32, Ordering};

    static SEQ: AtomicU32 = AtomicU32::new(0);

    fn tmp_dir(tag: &str) -> PathBuf {
        let d = std::env::temp_dir().join(format!("ima_core_hash_{}_{}_{}", std::process::id(), tag, SEQ.fetch_add(1, Ordering::SeqCst)));
        let _ = fs::remove_dir_all(&d);
        fs::create_dir_all(&d).unwrap();
        d
    }

    #[test]
    fn sha256_known_vectors() {
        assert_eq!(sha256_bytes(b""), "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855");
        assert_eq!(sha256_bytes(b"abc"), "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad");
        let million = vec![b'a'; 1_000_000];
        assert_eq!(sha256_bytes(&million), "cdc76e5c9914fb9281a1c7e284d73e67f1809a48a497200e046d39ccc7112cd0");
        assert_eq!(sha256_bytes(b"abc").len(), 64);
    }

    #[test]
    fn file_and_reader_hash_match_bytes() {
        let d = tmp_dir("file");
        // 300,000 bytes: more than four 64 KiB reads and a short last read.
        let data: Vec<u8> = (0..300_000u32).map(|i| (i.wrapping_mul(31) ^ (i >> 5)) as u8).collect();
        let p = d.join("data.bin");
        fs::write(&p, &data).unwrap();
        let want = sha256_bytes(&data);
        assert_eq!(sha256_file(&p).unwrap(), (want.clone(), 300_000));
        let empty = d.join("empty.bin");
        fs::write(&empty, b"").unwrap();
        assert_eq!(sha256_file(&empty).unwrap(), (sha256_bytes(b""), 0));
        assert!(sha256_file(&d.join("missing.bin")).is_err());
        assert!(sha256_file(&d).is_err(), "a directory is not a readable hash input");

        // Reader that returns at most 7 bytes per call, like a pipe or a SAF stream.
        struct Trickle<'a>(&'a [u8]);
        impl Read for Trickle<'_> {
            fn read(&mut self, buf: &mut [u8]) -> std::io::Result<usize> {
                let n = self.0.len().min(buf.len()).min(7);
                buf[..n].copy_from_slice(&self.0[..n]);
                self.0 = &self.0[n..];
                Ok(n)
            }
        }
        assert_eq!(sha256_reader(Trickle(&data)).unwrap(), (want.clone(), 300_000));
        // An interrupted read is retried, a real error is reported (never an empty hash).
        struct Flaky<'a> {
            data: &'a [u8],
            once: bool,
        }
        impl Read for Flaky<'_> {
            fn read(&mut self, buf: &mut [u8]) -> std::io::Result<usize> {
                if !self.once {
                    self.once = true;
                    return Err(std::io::Error::new(std::io::ErrorKind::Interrupted, "eintr"));
                }
                let n = self.data.len().min(buf.len());
                buf[..n].copy_from_slice(&self.data[..n]);
                self.data = &self.data[n..];
                Ok(n)
            }
        }
        assert_eq!(sha256_reader(Flaky { data: &data, once: false }).unwrap(), (want, 300_000));
        struct Fail;
        impl Read for Fail {
            fn read(&mut self, _buf: &mut [u8]) -> std::io::Result<usize> {
                Err(std::io::Error::new(std::io::ErrorKind::Other, "boom"))
            }
        }
        assert!(sha256_reader(Fail).is_err());
        let _ = fs::remove_dir_all(&d);
    }

    #[cfg(unix)]
    #[test]
    fn fd_hash_takes_ownership() {
        use std::os::unix::io::IntoRawFd;
        let d = tmp_dir("fd");
        let data: Vec<u8> = (0..200_000u32).map(|i| (i * 7) as u8).collect();
        let p = d.join("data.bin");
        fs::write(&p, &data).unwrap();
        let f = File::open(&p).unwrap();
        let fd = f.into_raw_fd();
        assert_eq!(sha256_fd(fd).unwrap(), (sha256_bytes(&data), data.len() as u64));
        // The core closed the descriptor: Linux lists open descriptors as /proc/self/fd/<n>
        // (the check is skipped on Unix hosts without procfs, such as macOS).
        let proc_fd = std::path::Path::new("/proc/self/fd");
        if proc_fd.is_dir() {
            assert!(!proc_fd.join(fd.to_string()).exists(), "sha256_fd must close the descriptor");
        }
        assert!(sha256_fd(-1).is_err());
        let _ = fs::remove_dir_all(&d);
    }

    const WEIGHTS: usize = 32_000_000;

    struct Fixture {
        dir: PathBuf,
        manifest: String,
    }

    /// Valid checkpoint folder: six files (the five blobs with exact sizes, state.json) and a
    /// manifest in the engine's line format.
    fn fixture(tag: &str) -> Fixture {
        let dir = tmp_dir(tag);
        let mut engram = vec![0u8; 125_008];
        engram[..8].copy_from_slice(ENGRAM_MAGIC);
        let files: [(&str, Vec<u8>); 6] = [
            ("weights.bin", vec![0u8; WEIGHTS]),
            ("optimizer.bin", vec![1u8; WEIGHTS]),
            ("kv.bin", vec![2u8; 3_096_576]),
            ("engram_index.bin", engram),
            ("optimizer_meta.bin", vec![3u8; 768]),
            ("state.json", b"{\"step\": 0}\n".to_vec()),
        ];
        let mut manifest = String::new();
        for (name, data) in &files {
            fs::write(dir.join(name), data).unwrap();
            manifest.push_str(&format!("{}  {}\n", sha256_bytes(data), name));
        }
        Fixture { dir, manifest }
    }

    #[test]
    fn valid_manifest_passes() {
        let fx = fixture("valid");
        assert_eq!(verify_manifest(&fx.dir, &fx.manifest), Ok(()));
        // CRLF line ends and a missing final newline are accepted like the Kotlin version.
        assert_eq!(verify_manifest(&fx.dir, &fx.manifest.replace('\n', "\r\n")), Ok(()));
        assert_eq!(verify_manifest(&fx.dir, fx.manifest.trim_end()), Ok(()));
        // Extra files not listed in the manifest are ignored, as before.
        fs::write(fx.dir.join("notes.txt"), b"x").unwrap();
        assert_eq!(verify_manifest(&fx.dir, &fx.manifest), Ok(()));
        let _ = fs::remove_dir_all(&fx.dir);
    }

    #[test]
    fn bad_lines_and_duplicates() {
        let fx = fixture("lines");
        let d = &fx.dir;
        let first = fx.manifest.lines().next().unwrap().to_string();
        assert_eq!(verify_manifest(d, ""), Err("manifest.sha256 is empty".into()));
        assert_eq!(verify_manifest(d, "\n\r\n"), Err("manifest.sha256 is empty".into()));
        assert_eq!(verify_manifest(d, "abc\n"), Err("bad manifest line: abc".into()));
        // The message shows only the first 60 characters of a bad line (Kotlin take(60)).
        let bad = |line: &str| Err(format!("bad manifest line: {}", &line[..line.len().min(60)]));
        // One space instead of two between hash and name.
        let one_space = format!("{} {}", &first[..64], &first[66..]);
        assert_eq!(verify_manifest(d, &one_space), bad(&one_space));
        // Uppercase hex is not accepted (the engine reads lowercase hex only).
        let upper = format!("{}{}", first[..64].to_uppercase(), &first[64..]);
        assert_eq!(verify_manifest(d, &upper), bad(&upper));
        // Path parts are not plain names.
        let bad_name = format!("{}  ../weights.bin", &first[..64]);
        assert_eq!(verify_manifest(d, &bad_name), bad(&bad_name));
        // A duplicate entry is refused.
        let dup = format!("{}{}", fx.manifest, first);
        assert_eq!(verify_manifest(d, &dup), Err(format!("duplicate manifest entry: {}", &first[66..])));
        // A long bad line is shown with its first 60 UTF-16 code units only (Kotlin take(60)).
        let long_bad = "x".repeat(80);
        assert_eq!(verify_manifest(d, &long_bad), Err(format!("bad manifest line: {}", "x".repeat(60))));
        // The cut counts UTF-16 code units: an emoji is two units, and a cut inside its surrogate
        // pair becomes U+FFFD in the lossy conversion (never a panic, never a different length).
        let emoji_bad = format!("{}\u{1F600}zzz", "y".repeat(59));
        assert_eq!(verify_manifest(d, &emoji_bad), Err(format!("bad manifest line: {}y\u{FFFD}", "y".repeat(58))));
        // A non-ASCII name is not a plain name.
        let non_ascii_name = format!("{}  weight\u{1F600}.bin", &first[..64]);
        assert_eq!(verify_manifest(d, &non_ascii_name), bad(&non_ascii_name));
        let _ = fs::remove_dir_all(d);
    }

    #[test]
    fn missing_files_and_hash_mismatch() {
        let fx = fixture("files");
        let d = &fx.dir;
        let ghost = format!("{}  ghost.bin\n", "0".repeat(64));
        assert_eq!(verify_manifest(d, &ghost), Err("manifest lists a missing file: ghost.bin".into()));
        // Good list with one extra file: passes while the content matches, fails after a byte
        // changes (same rule as the old Kotlin check: manifest mismatch).
        fs::write(d.join("extra.bin"), b"one").unwrap();
        let extra = format!("{}  extra.bin\n", sha256_bytes(b"one"));
        let full = format!("{}{}", fx.manifest, extra);
        assert_eq!(verify_manifest(d, &full), Ok(()));
        fs::write(d.join("extra.bin"), b"two").unwrap();
        assert_eq!(verify_manifest(d, &full), Err("manifest mismatch: extra.bin".into()));
        let _ = fs::remove_dir_all(d);
    }

    #[test]
    fn blob_size_and_structure_rules() {
        let fx = fixture("rules");
        let d = &fx.dir;
        let lines: Vec<&str> = fx.manifest.lines().collect();
        let without = |suffix: &str| -> String {
            lines.iter().filter(|l| !l.ends_with(suffix)).map(|l| format!("{}\n", l)).collect()
        };
        // Missing blob listing, in the order of the blob table.
        assert_eq!(verify_manifest(d, &without("  kv.bin")), Err("manifest does not list kv.bin".into()));
        assert_eq!(verify_manifest(d, &without("  state.json")), Err("manifest does not list state.json".into()));
        // Wrong blob size (hash updated for the shorter file, so the size rule is the failure).
        let short = vec![0u8; 767];
        fs::write(d.join("optimizer_meta.bin"), &short).unwrap();
        let short_line = format!("{}  optimizer_meta.bin", sha256_bytes(&short));
        let fixed = fx.manifest.replace(lines[4], &short_line);
        assert_eq!(verify_manifest(d, &fixed), Err("optimizer_meta.bin is 767 bytes, expected 768".into()));
        fs::write(d.join("optimizer_meta.bin"), vec![3u8; 768]).unwrap();
        assert_eq!(verify_manifest(d, &fx.manifest), Ok(()));
        // Empty state.json.
        fs::write(d.join("state.json"), b"").unwrap();
        let empty_state = fx.manifest.replace(lines[5], &format!("{}  state.json", sha256_bytes(b"")));
        assert_eq!(verify_manifest(d, &empty_state), Err("state.json is empty".into()));
        fs::write(d.join("state.json"), b"{\"step\": 0}\n").unwrap();
        // Wrong engram magic with a hash that matches the changed file.
        let mut engram = vec![0u8; 125_008];
        engram[..8].copy_from_slice(b"BADMAGIC");
        fs::write(d.join("engram_index.bin"), &engram).unwrap();
        let bad_magic = fx.manifest.replace(lines[3], &format!("{}  engram_index.bin", sha256_bytes(&engram)));
        assert_eq!(verify_manifest(d, &bad_magic), Err("engram_index.bin magic mismatch".into()));
        // A short engram_index.bin fails the size rule first (as in the Kotlin code); the
        // "too short" branch stays for parity and for a file that shrinks between checks.
        let tiny = vec![0u8; 4];
        fs::write(d.join("engram_index.bin"), &tiny).unwrap();
        let tiny_line = format!("{}  engram_index.bin", sha256_bytes(&tiny));
        let tiny_manifest = fx.manifest.replace(lines[3], &tiny_line);
        assert_eq!(verify_manifest(d, &tiny_manifest), Err("engram_index.bin is 4 bytes, expected 125008".into()));
        let _ = fs::remove_dir_all(d);
    }

    #[test]
    fn manifest_cap_is_enforced_and_constants_match_the_engine() {
        // The five blobs sum to 67,222,352 bytes (sizes in engine/src/checkpoint.cpp).
        assert_eq!(MANIFEST_MAX_BYTES, 65_536);
        assert_eq!(BLOB_SIZES.iter().map(|(_, s)| s).sum::<u64>(), 67_222_352);
        // The cap is a rule of verify_manifest itself, checked before any file access: an
        // empty folder is enough to see it. The message is the one Kotlin uses.
        let d = tmp_dir("cap");
        assert_eq!(verify_manifest(&d, &"a".repeat(65_537)), Err("manifest.sha256 is too large".into()));
        // One byte under the cap is not too large: it is checked as a manifest (bad line).
        assert_eq!(verify_manifest(&d, &"a".repeat(65_536)), Err(format!("bad manifest line: {}", "a".repeat(60))));
        let _ = fs::remove_dir_all(&d);
    }
}
