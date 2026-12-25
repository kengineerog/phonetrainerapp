// Host CLI for the IMA tokenizer (validation / desktop vocabulary construction).
use ima_tokenizer::{encode_file_streaming, Vocab, Trainer, TARGET_VOCAB};
use std::time::Instant;

fn main() {
    let args: Vec<String> = std::env::args().collect();
    if args.len() < 2 {
        eprintln!("usage: ima_tok train <input> <vocab_out> [target=256000] [maxBytes=33554432]");
        eprintln!("       ima_tok info <vocab>");
        eprintln!("       ima_tok encode <vocab> <input> <tokens_out_u32le> [threads=4]");
        eprintln!("       ima_tok roundtrip <vocab> <text>");
        std::process::exit(2);
    }
    match args[1].as_str() {
        "train" => {
            if args.len() < 4 {
                eprintln!("train needs <input> <vocab_out>");
                std::process::exit(2);
            }
            let target: u32 = args.get(4).and_then(|s| s.parse().ok()).unwrap_or(TARGET_VOCAB);
            let max_bytes: u64 = args.get(5).and_then(|s| s.parse().ok()).unwrap_or(32 * 1024 * 1024);
            let mut t = Trainer::new(&args[2], target, max_bytes);
            let start = Instant::now();
            loop {
                let p = t.step(2000);
                let v: serde_like::Val = serde_like::parse(&p);
                if v.bool("done") {
                    println!("{}", p);
                    break;
                }
                if v.int("merges") % 20000 < 2000 {
                    println!("{}", p);
                }
                if start.elapsed().as_secs() > 900 {
                    println!("time budget reached, finishing early");
                    break;
                }
            }
            println!("{}", t.finish(&args[3]));
        }
        "info" => match Vocab::load(&args[2]) {
            Ok(v) => {
                println!(
                    "vocabSize={} merges={} hash={}",
                    v.vocab_size(),
                    v.trained_merges,
                    v.hash_hex
                );
            }
            Err(e) => {
                eprintln!("error: {}", e);
                std::process::exit(1);
            }
        },
        "encode" => {
            if args.len() < 5 {
                eprintln!("encode needs <vocab> <input> <out>");
                std::process::exit(2);
            }
            let v = Vocab::load(&args[2]).unwrap_or_else(|e| {
                eprintln!("error: {}", e);
                std::process::exit(1);
            });
            let threads: usize = args.get(5).and_then(|s| s.parse().ok()).unwrap_or(4);
            let mut cb = |r: u64, w: u64| eprintln!("read={} tokens={}", r, w);
            match encode_file_streaming(&args[3], &args[4], &v, threads, &mut cb) {
                Ok((b, t)) => println!("ok bytes={} tokens={}", b, t),
                Err(e) => {
                    eprintln!("error: {}", e);
                    std::process::exit(1);
                }
            }
        }
        "roundtrip" => {
            let v = Vocab::load(&args[2]).unwrap_or_else(|e| {
                eprintln!("error: {}", e);
                std::process::exit(1);
            });
            let text = args.get(3).cloned().unwrap_or_else(|| "Hello, world! IMA 256K.".to_string());
            let ids = v.encode(text.as_bytes());
            let back = v.decode(&ids);
            println!("ids={:?}", ids);
            println!("text={}", String::from_utf8_lossy(&back));
            assert_eq!(back, text.as_bytes(), "roundtrip mismatch");
            println!("roundtrip ok ({} tokens)", ids.len());
        }
        other => {
            eprintln!("unknown command {}", other);
            std::process::exit(2);
        }
    }
}

// Tiny JSON reader for the trainer progress strings (flat object only).
mod serde_like {
    pub struct Val(std::collections::HashMap<String, String>);
    pub fn parse(s: &str) -> Val {
        let mut m = std::collections::HashMap::new();
        let b = s.as_bytes();
        let mut i = 0;
        while i < b.len() {
            if b[i] == b'"' {
                let ks = i + 1;
                let mut ke = ks;
                while ke < b.len() && b[ke] != b'"' {
                    ke += 1;
                }
                let key = s[ks..ke].to_string();
                let mut j = ke + 1;
                while j < b.len() && (b[j] == b' ' || b[j] == b':') {
                    j += 1;
                }
                let vs = j;
                while j < b.len() && b[j] != b',' && b[j] != b'}' {
                    j += 1;
                }
                let val = s[vs..j].trim().trim_matches('"').to_string();
                m.insert(key, val);
                i = j;
            } else {
                i += 1;
            }
        }
        Val(m)
    }
    impl Val {
        pub fn int(&self, k: &str) -> i64 {
            self.0.get(k).and_then(|v| v.parse().ok()).unwrap_or(0)
        }
        pub fn bool(&self, k: &str) -> bool {
            self.0.get(k).map(|v| v == "true").unwrap_or(false)
        }
    }
}
