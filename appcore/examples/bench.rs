//! Host benchmark of the pure Rust core (no JNI): nanoseconds per System checks row and per
//! full card refresh (all seven rows). Run: `cargo run --release --example bench` in `appcore/`.

use std::hint::black_box;
use std::time::Instant;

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
}
