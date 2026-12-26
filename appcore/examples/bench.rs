//! Host benchmark of the pure Rust core (no JNI): nanoseconds per System checks row and per
//! full card refresh (all seven rows), plus the step 2 workloads (v1.36.0): streaming SHA-256 of
//! a 64 MiB file (the same file as tools/HashBench.java and tools/CoreBench.java,
//! `<temp>/ima-bench-64m.bin`) and one checkpoint manifest verification (67,222,352 bytes in
//! six files). Run: `cargo run --release --example bench` in `appcore/`.

use std::hint::black_box;
use std::io::Write;
use std::path::{Path, PathBuf};
use std::time::Instant;

/// 64 MiB: the size of the Java baseline file and about one checkpoint's hashed bytes
/// (67,222,352 bytes for the five blobs plus state.json).
const BENCH_BYTES: u64 = 64 * 1024 * 1024;

/// Deterministic xorshift64 content, the same generator as tools/HashBench.java.
fn make_bench_file(p: &Path, size: u64) {
    let mut buf = vec![0u8; 1 << 16];
    let mut x: u64 = 0x9E37_79B9_7F4A_7C15;
    let mut f = std::io::BufWriter::new(std::fs::File::create(p).unwrap());
    let mut left = size;
    while left > 0 {
        for i in (0..buf.len()).step_by(8) {
            x ^= x << 13;
            x ^= x >> 7;
            x ^= x << 17;
            buf[i..i + 8].copy_from_slice(&x.to_le_bytes());
        }
        let n = (buf.len() as u64).min(left) as usize;
        f.write_all(&buf[..n]).unwrap();
        left -= n as u64;
    }
    f.flush().unwrap();
}

/// SHA-256 of a file with a given read buffer (sha2 streaming, for the buffer-size sweep).
fn hash_with_buf(path: &Path, buf_size: usize) -> String {
    use sha2::{Digest, Sha256};
    let mut f = std::fs::File::open(path).unwrap();
    let mut h = Sha256::new();
    let mut buf = vec![0u8; buf_size];
    loop {
        let n = std::io::Read::read(&mut f, &mut buf).unwrap();
        if n == 0 {
            break;
        }
        h.update(&buf[..n]);
    }
    h.finalize().iter().map(|b| format!("{:02x}", b)).collect()
}

fn write_zeros(path: &Path, size: usize) {
    let mut f = std::io::BufWriter::new(std::fs::File::create(path).unwrap());
    let z = vec![0u8; 1 << 20];
    let mut left = size;
    while left > 0 {
        let n = left.min(z.len());
        f.write_all(&z[..n]).unwrap();
        left -= n;
    }
    f.flush().unwrap();
}

/// Step 2 benchmarks: file hash and checkpoint manifest verification.
fn bench_hash() {
    let dir = std::env::temp_dir();
    let file: PathBuf = dir.join("ima-bench-64m.bin");
    let len = std::fs::metadata(&file).map(|m| m.len()).unwrap_or(0);
    if len != BENCH_BYTES {
        make_bench_file(&file, BENCH_BYTES);
    }
    let (sha, n) = ima_core::hash::sha256_file(&file).unwrap();
    assert_eq!(n, BENCH_BYTES);
    println!("hash file: {} ({} bytes)", file.display(), n);
    let mut best = f64::MAX;
    for _ in 0..3 {
        let t = Instant::now();
        let _ = ima_core::hash::sha256_file(&file).unwrap();
        let ms = t.elapsed().as_secs_f64() * 1e3;
        best = best.min(ms);
        println!("sha256_file 64 MiB: {:.1} ms  {:.0} MB/s", ms, BENCH_BYTES as f64 / 1e6 / (ms / 1e3));
    }
    println!("sha256_file best: {:.1} ms  {:.0} MB/s  sha256 {}", best, BENCH_BYTES as f64 / 1e6 / (best / 1e3), sha);
    for &bs in &[64 * 1024usize, 128 * 1024, 256 * 1024, 512 * 1024, 1024 * 1024] {
        let t = Instant::now();
        let h = hash_with_buf(&file, bs);
        let ms = t.elapsed().as_secs_f64() * 1e3;
        assert_eq!(h, sha);
        println!("sha256 buffer {:>7} B: {:.1} ms  {:.0} MB/s", bs, ms, BENCH_BYTES as f64 / 1e6 / (ms / 1e3));
    }

    // One checkpoint folder: the five blobs with their exact sizes plus state.json.
    let ckpt = dir.join("ima-bench-ckpt");
    let _ = std::fs::remove_dir_all(&ckpt);
    std::fs::create_dir_all(&ckpt).unwrap();
    write_zeros(&ckpt.join("weights.bin"), 32_000_000);
    write_zeros(&ckpt.join("optimizer.bin"), 32_000_000);
    write_zeros(&ckpt.join("kv.bin"), 3_096_576);
    let mut engram = vec![0u8; 125_008];
    engram[..8].copy_from_slice(b"IMAEIDX1");
    std::fs::write(ckpt.join("engram_index.bin"), &engram).unwrap();
    std::fs::write(ckpt.join("optimizer_meta.bin"), vec![7u8; 768]).unwrap();
    std::fs::write(ckpt.join("state.json"), b"{\"step\": 0}\n").unwrap();
    let names = ["weights.bin", "optimizer.bin", "kv.bin", "engram_index.bin", "optimizer_meta.bin", "state.json"];
    let mut manifest = String::new();
    let mut bytes = 0u64;
    for name in names {
        let (h, n) = ima_core::hash::sha256_file(&ckpt.join(name)).unwrap();
        bytes += n;
        manifest.push_str(&format!("{}  {}\n", h, name));
    }
    let mut best_v = f64::MAX;
    for _ in 0..3 {
        let t = Instant::now();
        ima_core::hash::verify_manifest(&ckpt, &manifest).unwrap();
        let ms = t.elapsed().as_secs_f64() * 1e3;
        best_v = best_v.min(ms);
        println!("verify_manifest ({} B, 6 files): {:.1} ms  {:.0} MB/s", bytes, ms, bytes as f64 / 1e6 / (ms / 1e3));
    }
    println!("verify_manifest best: {:.1} ms", best_v);
    // A manifest with a missing file is refused after the format checks, before any hash.
    assert!(ima_core::hash::verify_manifest(&ckpt, &manifest.replace("  weights.bin", "  weights.bi")).is_err());
    let t = Instant::now();
    let e = ima_core::hash::verify_manifest(&ckpt, "garbage\n").unwrap_err();
    println!("verify_manifest reject (bad line, no file read): {:.3} ms, error: {}", t.elapsed().as_secs_f64() * 1e3, e);
    let _ = std::fs::remove_dir_all(&ckpt);
}

fn bench(name: &str, n: u32, mut f: impl FnMut() -> usize) -> usize {
    let t = Instant::now();
    let mut sink = 0usize;
    for _ in 0..n {
        sink += black_box(f());
    }
    let ns = t.elapsed().as_nanos() as f64 / n as f64;
    println!("{:<14} {:>7.1} ns/op", format!("{}:", name), ns);
    sink
}

fn main() {
    println!("{}", ima_core::version());
    let n = 1_000_000u32;
    let mut sink = 0usize;
    sink += bench("storage row", n, || {
        ima_core::storage("microSD (SDCARD)", true, true, true, true, 508_600_000, 510_000_000, 4, 2_469_009, 2, 1_200_000).detail.len()
    });
    sink += bench("dataset row", n, || ima_core::dataset("Trelis/tiny-shakespeare", 4, 2_469_009, 9, 2_475_039, "false").detail.len());
    sink += bench("token row", n, || ima_core::token("hf_invalidtoken123", "lmsys/lmsys-chat-1m", "auto").detail.len());
    sink += bench("with_result", n, || {
        ima_core::with_result(ima_core::token("hf_invalidtoken123", "", ""), 2, "Access to the gated dataset: no access (HTTP 401).").detail.len()
    });
    sink += bench("vulkan row", n, || ima_core::vulkan(true, 1, "Goldfish GFXStream (SwiftShader Device (LLVM 10.0.0))", false).detail.len());
    sink += bench("opencl row", n, || ima_core::opencl(false, false, "", false, false, -1.0).detail.len());
    sink += bench("cpu row", n, || ima_core::cpu(8, 41.26).detail.len());
    sink += bench("ram row", n, || ima_core::ram(5_700_000, 3_000_000).detail.len());
    sink += bench("card refresh", n, || {
        // One Hardware-tab refresh of the card: seven rows and two bar values, as HardwareScreen
        // asks for them (token row with a result; CPU and RAM from one telemetry sample).
        let mut s = 0usize;
        s += ima_core::storage("microSD (SDCARD)", true, true, true, true, 508_600_000, 510_000_000, 4, 2_469_009, 2, 1_200_000).detail.len();
        s += ima_core::dataset("Trelis/tiny-shakespeare", 4, 2_469_009, 9, 2_475_039, "false").detail.len();
        s += ima_core::with_result(ima_core::token("hf_invalidtoken123", "lmsys/lmsys-chat-1m", "auto"), 2, "Access to the gated dataset: no access (HTTP 401).").detail.len();
        s += ima_core::vulkan(true, 1, "Goldfish GFXStream (SwiftShader Device (LLVM 10.0.0))", false).detail.len();
        s += ima_core::opencl(false, false, "", false, false, -1.0).detail.len();
        s += ima_core::cpu(8, 41.26).detail.len();
        s += ima_core::ram(5_700_000, 3_000_000).detail.len();
        s += ima_core::bar(99) as usize + ima_core::bar(66) as usize;
        s
    });
    println!("(sink {} bytes)", black_box(sink).min(1));
    bench_hash();
}
