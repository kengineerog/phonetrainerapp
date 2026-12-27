//! Host benchmark of the pure Rust core (no JNI): nanoseconds per System checks row and per
//! full card refresh (all seven rows), plus the step 2 workloads (v1.36.0): streaming SHA-256 of
//! a 64 MiB file (the same file as tools/HashBench.java and tools/CoreBench.java,
//! `<temp>/ima-bench-64m.bin`) and one checkpoint manifest verification (67,222,352 bytes in
//! six files), the step 3a workload (v1.37.0): parsing real Hugging Face tree API pages, and
//! the step 3b workload (v1.38.0): the catalogue search response and the dataset metadata with
//! the datasets-server splits response, and the step 3c workload (v1.39.0): the saved
//! Datasets results (`IMA_SAVED_BENCH=<search.json>`; fromSearch -> toJson -> fromJson).
//! Run: `cargo run --release --example bench` in `appcore/`. The tree pages are given with
//! `IMA_TREE_BENCH=<file>[;<file>...]` (for example the saved fineweb page 1 and page 2, see
//! tools/TreeBench.java); the printed checksum must equal the one from tools/TreeBench.java
//! (Java org.json baseline) and tools/CoreBench.java (through JNI). The step 3b inputs are
//! given with `IMA_META_BENCH="search|<file>;meta|<id>|<meta.json>|<splits.json>;..."`
//! (saved API responses, see tools/MetaBench.java); the field digests must equal the ones
//! from tools/MetaBench.java (Java org.json baseline), and the text digest must equal the JNI
//! one from tools/CoreBench.java (`-Dima.meta=` with the same entries). The step 3d workload
//! (v1.40.0) times the five saved screen forms (`IMA_FORMS_BENCH=1`): fromJson -> toJson ->
//! fromJson of each form plus the Training engine config; the digest must equal the ones from
//! tools/FormsBench.java (Java org.json baseline) and tools/CoreBench.java (`-Dima.forms=1`).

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

/// Tree JSON parse bench: every file named in `IMA_TREE_BENCH` (semicolon separated) is parsed
/// with `hf::parse_tree` (and `hf::first_file`), timed, and reduced to a checksum over the rows
/// `path|size|sha256|lfs\n` that the Java baselines print too.
fn bench_tree() {
    use sha2::{Digest, Sha256};
    let list = std::env::var("IMA_TREE_BENCH").unwrap_or_default();
    if list.trim().is_empty() {
        println!("tree parse: set IMA_TREE_BENCH=<file>[;<file>...] to time real tree pages");
        return;
    }
    for path in list.split(';').filter(|p| !p.trim().is_empty()) {
        let body = std::fs::read_to_string(path).unwrap();
        let bytes = body.len();
        let mut rows = Vec::new();
        for _ in 0..3 {
            rows = ima_core::hf::parse_tree(&body);
        }
        let runs = 15;
        let mut best = f64::MAX;
        let mut sum = 0.0;
        for _ in 0..runs {
            let t = Instant::now();
            rows = ima_core::hf::parse_tree(&body);
            let ms = t.elapsed().as_secs_f64() * 1000.0;
            best = best.min(ms);
            sum += ms;
        }
        let total: i64 = rows.iter().map(|r| r.size).sum();
        let mut h = Sha256::new();
        for r in &rows {
            h.update(format!("{}|{}|{}|{}\n", r.path, r.size, r.sha256, if r.lfs { "1" } else { "0" }).as_bytes());
        }
        let sha: String = h.finalize().iter().map(|b| format!("{:02x}", b)).collect();
        let name = Path::new(path).file_name().map(|s| s.to_string_lossy().to_string()).unwrap_or_else(|| path.to_string());
        println!("Rust parse_tree {}: {} bytes, {} rows, total {} bytes, mean {:.2} ms, best {:.2} ms, {:.1} MB/s (best)",
            name, bytes, rows.len(), total, sum / runs as f64, best, bytes as f64 / 1e6 / (best / 1000.0));
        println!("  checksum {}", sha);
        let mut best1 = f64::MAX;
        for _ in 0..runs {
            let t = Instant::now();
            let p = ima_core::hf::first_file(&body);
            best1 = best1.min(t.elapsed().as_secs_f64() * 1000.0);
            black_box(p.len());
        }
        println!("  first_file: best {:.2} ms", best1);
    }
}


/// Step 3b bench: catalogue search rows and metadata objects from saved API responses.
/// Entries in `IMA_META_BENCH`, separated by `;`: `search|<search.json>` or
/// `meta|<id>|<meta.json>|<splits.json>`. Prints the same canonical field digests as
/// tools/MetaBench.java and, for meta, the SHA-256 of the output text (compared with JNI).
fn bench_meta() {
    use sha2::{Digest, Sha256};
    let list = std::env::var("IMA_META_BENCH").unwrap_or_default();
    if list.trim().is_empty() {
        println!("meta parse: set IMA_META_BENCH=\"search|<file>;meta|<id>|<meta.json>|<splits.json>\" to time real responses");
        return;
    }
    let runs = 15;
    let hex = |h: Sha256| -> String { h.finalize().iter().map(|b| format!("{:02x}", b)).collect() };
    for entry in list.split(';').filter(|e| !e.trim().is_empty()) {
        let f: Vec<&str> = entry.split('|').collect();
        match f.first().copied() {
            Some("search") if f.len() == 2 => {
                let body = std::fs::read_to_string(f[1]).unwrap();
                let mut rows = Vec::new();
                for _ in 0..3 {
                    rows = ima_core::hfmeta::search_rows(&body);
                }
                let mut best = f64::MAX;
                let mut sum = 0.0;
                for _ in 0..runs {
                    let t = Instant::now();
                    rows = ima_core::hfmeta::search_rows(&body);
                    let ms = t.elapsed().as_secs_f64() * 1000.0;
                    best = best.min(ms);
                    sum += ms;
                }
                let mut h = Sha256::new();
                for (i, r) in rows.iter().enumerate() {
                    if i > 0 { h.update(b"\n"); }
                    h.update(format!("{}|{}|{}", r.id, r.downloads, r.likes).as_bytes());
                }
                let name = Path::new(f[1]).file_name().map(|s| s.to_string_lossy().to_string()).unwrap_or_else(|| f[1].to_string());
                println!("Rust search {}: {} bytes, {} rows, mean {:.2} ms, best {:.2} ms", name, body.len(), rows.len(), sum / runs as f64, best);
                println!("  digest {}", hex(h));
            }
            Some("meta") if f.len() == 4 => {
                let id = f[1];
                let body = std::fs::read_to_string(f[2]).unwrap();
                let splits = std::fs::read_to_string(f[3]).unwrap();
                let mut out = String::new();
                for _ in 0..3 {
                    out = ima_core::hfmeta::meta_json(id, &body, &splits);
                }
                let mut best = f64::MAX;
                let mut sum = 0.0;
                for _ in 0..runs {
                    let t = Instant::now();
                    out = ima_core::hfmeta::meta_json(id, &body, &splits);
                    let ms = t.elapsed().as_secs_f64() * 1000.0;
                    best = best.min(ms);
                    sum += ms;
                }
                let v: serde_json::Value = serde_json::from_str(&out).unwrap();
                let s = |k: &str| v[k].as_str().unwrap_or("").to_string();
                let cfg: Vec<String> = v["configs"].as_array().unwrap().iter().map(|x| x.as_str().unwrap_or("").to_string()).collect();
                let spl: Vec<String> = v["splits"].as_array().unwrap().iter().map(|x| x.as_str().unwrap_or("").to_string()).collect();
                let cf: Vec<String> = v["configFiles"].as_array().unwrap().iter()
                    .map(|x| format!("{}|{}|{}", x["config"].as_str().unwrap_or(""), x["split"].as_str().unwrap_or(""), x["path"].as_str().unwrap_or("")))
                    .collect();
                let canon = format!("{}\n{}\n{}\n{}\n{}\n{}\n{}\n--\n{}\n--\n{}",
                    s("id"), s("sha"), s("license"), s("gated"), s("lastModified"), v["downloads"], cfg.join("\n"), spl.join("\n"), cf.join("\n"));
                let mut h = Sha256::new();
                h.update(canon.as_bytes());
                let mut ht = Sha256::new();
                ht.update(out.as_bytes());
                println!("Rust meta {}: {} + {} bytes, {} configs, {} splits, {} configFiles, {} out bytes, mean {:.2} ms, best {:.2} ms",
                    id, body.len(), splits.len(), cfg.len(), spl.len(), cf.len(), out.len(), sum / runs as f64, best);
                println!("  digest {}", hex(h));
                println!("  text digest {}", hex(ht));
            }
            _ => println!("meta parse: bad IMA_META_BENCH entry: {}", entry),
        }
    }
}

/// Step 3c bench: saved Datasets results built from a real search API body: `fromSearch` ->
/// `results_to_json` -> `results_from_json`. Files named in `IMA_SAVED_BENCH` (semicolon
/// separated). Prints the same field digest as tools/SavedBench.java and tools/CoreBench.java
/// (`-Dima.saved=`).
fn bench_saved() {
    use sha2::{Digest, Sha256};
    let list = std::env::var("IMA_SAVED_BENCH").unwrap_or_default();
    if list.trim().is_empty() {
        println!("saved JSON: set IMA_SAVED_BENCH=<search.json> to time real search results");
        return;
    }
    let runs = 15;
    let query = " fineweb ";
    let saved_at = 1_700_000_000_000i64;
    for path in list.split(';').filter(|p| !p.trim().is_empty()) {
        let body = std::fs::read_to_string(path).unwrap();
        let mut r = ima_core::prefs::results_from_search(query, &body, saved_at);
        for _ in 0..3 {
            r = ima_core::prefs::results_from_json(&ima_core::prefs::results_to_json(&r));
        }
        let mut best = f64::MAX;
        let mut sum = 0.0;
        for _ in 0..runs {
            let t = Instant::now();
            let text = ima_core::prefs::results_to_json(&ima_core::prefs::results_from_search(query, &body, saved_at));
            r = ima_core::prefs::results_from_json(&text);
            let ms = t.elapsed().as_secs_f64() * 1000.0;
            best = best.min(ms);
            sum += ms;
        }
        let mut h = Sha256::new();
        h.update(format!("{}\n{}\n{}\n", r.query, r.saved_at, r.rows.len()).as_bytes());
        for (i, row) in r.rows.iter().enumerate() {
            if i > 0 { h.update(b"\n"); }
            h.update(format!("{}|{}|{}", row.id, row.downloads, row.likes).as_bytes());
        }
        let sha: String = h.finalize().iter().map(|b| format!("{:02x}", b)).collect();
        let name = Path::new(path).file_name().map(|s| s.to_string_lossy().to_string()).unwrap_or_else(|| path.to_string());
        println!("Rust saved results {}: {} bytes, {} rows, mean {:.3} ms, best {:.3} ms", name, body.len(), r.rows.len(), sum / runs as f64, best);
        println!("  digest {}", sha);
    }
}

/// Step 3d bench: the five saved screen forms on a fixed realistic stored set: fromJson ->
/// to_json -> from_json of each form, plus `training_config_json(form, 0.5)`. Prints the same
/// digest as tools/FormsBench.java and tools/CoreBench.java (`-Dima.forms=1`).
fn bench_forms() {
    use sha2::{Digest, Sha256};
    if std::env::var("IMA_FORMS_BENCH").unwrap_or_default().trim().is_empty() {
        println!("forms: set IMA_FORMS_BENCH=1 to time the five saved screen forms");
        return;
    }
    const DATASETS: &str = r#"{"query":"fineweb-edu","datasetId":"HuggingFaceFW/fineweb-edu","selected":["data/train-00000-of-00001.parquet","data/train-00001-of-00002.parquet"]}"#;
    const TRAINING: &str = r#"{"optimizer":"pbf","chunkTokens":32,"maxChunks":6,"fixedCycles":3,"checkpointEvery":4,"recurrent":true,"adaptive":true,"engram":true,"ngram":false,"assoc":false,"mtp":true,"acl":true,"binaryKv":true}"#;
    const EXTRAS: &str = r#"{"tokenKey":"/data/user/0/com.iqmax.ima/files/tokenized/fineweb_edu_train.tokens","prompt":"The quick brown fox jumps over the lazy dog.","scope":3,"domain":0,"maxTokens":24}"#;
    const VOCAB: &str = r#"{"sourceKey":"content://com.android.externalstorage.documents/tree/primary%3AIMA/document/primary%3AIMA%2Fraw%2Ffineweb_sample.txt","sampleIndex":2}"#;
    const EXPERIMENT: &str = r#"{"expId":10,"chunks":8,"chunkTokens":32,"fileA":"/data/user/0/com.iqmax.ima/files/tokenized/test.tokens","fileB":"/data/user/0/com.iqmax.ima/files/tokenized/code.tokens"}"#;
    use ima_core::forms::*;
    let run = || -> String {
        let d = datasets_form_from_json(&datasets_form_to_json(&datasets_form_from_json(DATASETS)));
        let t = training_form_from_json(&training_form_to_json(&training_form_from_json(TRAINING)));
        let cfg = training_config_json(&t, 0.5);
        let c: serde_json::Value = serde_json::from_str(&cfg).unwrap();
        let x = training_extras_from_json(&training_extras_to_json(&training_extras_from_json(EXTRAS)));
        let v = vocabulary_form_from_json(&vocabulary_form_to_json(&vocabulary_form_from_json(VOCAB)));
        let e = experiment_form_from_json(&experiment_form_to_json(&experiment_form_from_json(EXPERIMENT)));
        let mut text = format!("datasets|{}|{}", d.query, d.dataset_id);
        for p in &d.selected {
            text.push('|');
            text.push_str(p);
        }
        text.push_str(&format!("\ntraining|{}|{}|{}|{}|{}|{}|{}|{}|{}|{}|{}|{}|{}", t.optimizer, t.chunk_tokens, t.max_chunks, t.fixed_cycles, t.ckpt_every, t.recurrent, t.adaptive, t.engram, t.ngram, t.assoc, t.mtp, t.acl, t.bin_kv));
        text.push_str(&format!("\nconfig|{}|{:.2}", c["optimizer"].as_str().unwrap_or(""), c["flipScale"].as_f64().unwrap_or(0.0)));
        for k in ["recurrentEnabled", "adaptiveDepth", "fixedCycles", "maxCycles", "engramEnabled", "engramNgramEnabled", "engramAssocEnabled", "mtpEnabled", "aclEnabled", "binaryKvCache"] {
            text.push('|');
            text.push_str(&c[k].to_string());
        }
        text.push_str(&format!("\nextras|{}|{}|{}|{}|{}", x.token_key, x.prompt, x.scope, x.domain, x.max_tokens));
        text.push_str(&format!("\nvocab|{}|{}", v.source_key, v.sample_index));
        text.push_str(&format!("\nexperiment|{}|{}|{}|{}|{}", e.exp_id, e.chunks, e.chunk_tokens, e.file_a, e.file_b));
        let sha: String = Sha256::digest(text.as_bytes()).iter().map(|b| format!("{:02x}", b)).collect();
        sha
    };
    let runs = 200;
    for _ in 0..40 {
        black_box(run());
    }
    let mut best = f64::MAX;
    let mut sum = 0.0;
    let mut last = String::new();
    for _ in 0..runs {
        let t = Instant::now();
        last = run();
        let ms = t.elapsed().as_secs_f64() * 1000.0;
        best = best.min(ms);
        sum += ms;
    }
    println!("Rust forms: mean {:.3} ms, best {:.3} ms", sum / runs as f64, best);
    println!("  digest {}", last);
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
    bench_tree();
    bench_meta();
    bench_saved();
    bench_forms();
}
