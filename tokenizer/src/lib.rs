//! IMA tokenizer: a byte-level BPE implementation written for Android/NDK.
//!
//! Design notes
//! ------------
//! The upstream Gigatoken project (github.com/marcelroed/gigatoken) is a
//! Rust + PyO3 crate whose Python extension module cannot be installed on
//! Android. IMA therefore ships this standalone Rust port of the same core
//! ideas: byte-level BPE, a lightweight pretokenizer, word-frequency based
//! merge training with incremental pair priority queues, skip-file style
//! streaming, and bounded-memory chunked encoding suitable for JNI calls.
//!
//! Token id layout: 0..15 special tokens, 16..271 raw bytes, 272.. learned
//! merges in rank order. A trained vocabulary is immutable: the 32-byte
//! SHA-256 trailer is the version lock hash recorded by checkpoints.

use sha2::{Digest, Sha256};
use std::cmp::Reverse;
use std::collections::{BinaryHeap, HashMap};
use std::fs::File;
use std::io::{BufWriter, Read, Write};
use std::path::Path;
use std::time::Instant;

pub const N_SPECIAL: usize = 16;
pub const N_BYTE: usize = 256;
pub const BASE_OFFSET: u32 = (N_SPECIAL + N_BYTE) as u32; // 272
pub const FIRST_BYTE_ID: u32 = N_SPECIAL as u32;          // 16
pub const TARGET_VOCAB: u32 = 256_000;
pub const MAX_WORD_BYTES: usize = 48;
const MAGIC: &[u8] = b"IMAVOCAB1\n";

pub fn special_tokens() -> Vec<&'static str> {
    vec![
        "<pad>", "<bos>", "<eos>", "<unk>", "<|user|>", "<|assistant|>", "<|system|>", "<|code|>",
        "<|/code|>", "<|tool|>", "<|nl|>", "<|scope_word|>", "<|scope_phrase|>", "<|scope_sentence|>",
        "<|scope_paragraph|>", "<|scope_block|>",
    ]
}

/// Lightweight pretokenizer: runs of letters, runs of digits, runs of spaces,
/// and single other bytes. Deterministic and locale independent.
pub fn pretokenize(data: &[u8], carry: &mut Vec<u8>, eof: bool, mut emit: impl FnMut(&[u8])) {
    let mut buf = std::mem::take(carry);
    buf.extend_from_slice(data);
    let n = buf.len();
    let mut i = 0usize;
    while i < n {
        let b = buf[i];
        let start = i;
        if b == b' ' || b == b'\t' || b == b'\r' {
            while i < n && (buf[i] == b' ' || buf[i] == b'\t' || buf[i] == b'\r') {
                i += 1;
            }
        } else if b.is_ascii_alphabetic() {
            while i < n && buf[i].is_ascii_alphabetic() {
                i += 1;
            }
        } else if b.is_ascii_digit() {
            while i < n && buf[i].is_ascii_digit() {
                i += 1;
            }
        } else {
            i += 1;
        }
        if i == n && !eof && start < n {
            // The run may continue in the next chunk.
            *carry = buf[start..].to_vec();
            return;
        }
        emit(&buf[start..i]);
    }
}

// ---------------------------------------------------------------------------
// Vocabulary
// ---------------------------------------------------------------------------

#[derive(Clone)]
pub struct Vocab {
    pub tokens: Vec<Vec<u8>>, // id -> bytes (0..15 specials, 16..271 bytes, >=272 merges)
    pub merges: Vec<(u32, u32, u32)>,
    pub ranks: HashMap<(u32, u32), u32>,
    pub hash_hex: String,
    pub trained_merges: u32,
}

impl Vocab {
    pub fn vocab_size(&self) -> usize {
        self.tokens.len()
    }

    pub fn encode_word(&self, word: &[u8], out: &mut Vec<i32>) {
        let mut ids: Vec<u32> = word.iter().map(|&b| FIRST_BYTE_ID + b as u32).collect();
        while ids.len() > 1 {
            let mut best: Option<(u32, usize)> = None;
            for i in 0..ids.len() - 1 {
                if let Some(&r) = self.ranks.get(&(ids[i], ids[i + 1])) {
                    if best.map_or(true, |(br, _)| r < br) {
                        best = Some((r, i));
                    }
                }
            }
            match best {
                None => break,
                Some((r, i)) => {
                    // Merges are assigned ids in rank order: id = BASE_OFFSET + rank.
                    ids[i] = BASE_OFFSET + r;
                    ids.remove(i + 1);
                }
            }
        }
        for id in ids {
            out.push(id as i32);
        }
    }

    /// Encodes raw text. Special token strings (e.g. "<eos>") are recognized
    /// literally and emitted as their special ids.
    pub fn encode(&self, text: &[u8]) -> Vec<i32> {
        let specials = special_tokens();
        let mut out: Vec<i32> = Vec::new();
        let mut carry: Vec<u8> = Vec::new();
        let mut i = 0usize;
        while i < text.len() {
            if text[i] == b'<' {
                let mut matched = false;
                for (sid, s) in specials.iter().enumerate() {
                    if text[i..].starts_with(s.as_bytes()) {
                        let mut words: Vec<Vec<u8>> = Vec::new();
                        pretokenize(&[], &mut carry, true, |w| words.push(w.to_vec()));
                        for w in &words {
                            self.encode_word(w, &mut out);
                        }
                        out.push(sid as i32);
                        i += s.len();
                        matched = true;
                        break;
                    }
                }
                if matched {
                    continue;
                }
            }
            // Find the next possible special-token start; the segment before it is
            // encoded as a self-contained piece.
            let next_lt = text[i..]
                .iter()
                .skip(1)
                .position(|&b| b == b'<')
                .map(|p| i + 1 + p)
                .unwrap_or(text.len());
            let seg = &text[i..next_lt];
            let mut words: Vec<Vec<u8>> = Vec::new();
            pretokenize(seg, &mut carry, true, |w| words.push(w.to_vec()));
            for w in &words {
                self.encode_word(w, &mut out);
            }
            i = next_lt;
        }
        out
    }

    pub fn decode(&self, ids: &[i32]) -> Vec<u8> {
        let mut out = Vec::new();
        for &id in ids {
            if id < 0 {
                continue;
            }
            let u = id as usize;
            if u < self.tokens.len() {
                out.extend_from_slice(&self.tokens[u]);
            } else if u < N_SPECIAL + N_BYTE {
                out.push((u - N_SPECIAL) as u8);
            }
        }
        out
    }

    pub fn save(&self, path: &str) -> Result<(), String> {
        let mut body: Vec<u8> = Vec::new();
        body.extend_from_slice(MAGIC);
        let n = self.tokens.len() as u32;
        body.extend_from_slice(&n.to_le_bytes());
        body.extend_from_slice(&(self.merges.len() as u32).to_le_bytes());
        for t in &self.tokens {
            body.extend_from_slice(&(t.len() as u32).to_le_bytes());
            body.extend_from_slice(t);
        }
        for &(a, b, c) in &self.merges {
            body.extend_from_slice(&a.to_le_bytes());
            body.extend_from_slice(&b.to_le_bytes());
            body.extend_from_slice(&c.to_le_bytes());
        }
        let mut h = Sha256::new();
        h.update(&body);
        let digest = h.finalize();
        body.extend_from_slice(&digest);
        let tmp = format!("{}.tmp", path);
        {
            let f = File::create(&tmp).map_err(|e| format!("create {}: {}", tmp, e))?;
            let mut w = BufWriter::new(f);
            w.write_all(&body).map_err(|e| format!("write: {}", e))?;
            w.flush().map_err(|e| format!("flush: {}", e))?;
        }
        std::fs::rename(&tmp, path).map_err(|e| format!("rename: {}", e))?;
        Ok(())
    }

    pub fn load(path: &str) -> Result<Vocab, String> {
        let data = std::fs::read(path).map_err(|e| format!("read {}: {}", path, e))?;
        Self::from_bytes(&data)
    }

    pub fn from_bytes(data: &[u8]) -> Result<Vocab, String> {
        if data.len() < MAGIC.len() + 40 || &data[..MAGIC.len()] != MAGIC {
            return Err("not an IMA vocabulary file".to_string());
        }
        let content = &data[..data.len() - 32];
        let digest = &data[data.len() - 32..];
        let mut h = Sha256::new();
        h.update(content);
        let got = h.finalize();
        if got.as_slice() != digest {
            return Err("vocabulary hash mismatch (corrupt file or modified vocab)".to_string());
        }
        let mut p = MAGIC.len();
        let rd32 = |p: &mut usize| -> Result<u32, String> {
            if *p + 4 > content.len() {
                return Err("truncated vocabulary".to_string());
            }
            let v = u32::from_le_bytes([content[*p], content[*p + 1], content[*p + 2], content[*p + 3]]);
            *p += 4;
            Ok(v)
        };
        let n = rd32(&mut p)? as usize;
        let nm = rd32(&mut p)? as usize;
        if n < N_SPECIAL + N_BYTE || n > 4_000_000 {
            return Err(format!("invalid vocabulary size {}", n));
        }
        let mut tokens: Vec<Vec<u8>> = Vec::with_capacity(n);
        for _ in 0..n {
            let len = rd32(&mut p)? as usize;
            if len > 4096 || p + len > content.len() {
                return Err("invalid token entry".to_string());
            }
            tokens.push(content[p..p + len].to_vec());
            p += len;
        }
        let mut merges = Vec::with_capacity(nm);
        let mut ranks = HashMap::with_capacity(nm * 2);
        for i in 0..nm {
            let a = rd32(&mut p)?;
            let b = rd32(&mut p)?;
            let c = rd32(&mut p)?;
            merges.push((a, b, c));
            ranks.insert((a, b), i as u32);
        }
        if p != content.len() {
            return Err("trailing bytes in vocabulary".to_string());
        }
        let mut hex = String::with_capacity(64);
        for b in digest {
            hex.push_str(&format!("{:02x}", b));
        }
        Ok(Vocab { tokens, merges, ranks, hash_hex: hex, trained_merges: nm as u32 })
    }
}

// ---------------------------------------------------------------------------
// BPE trainer
// ---------------------------------------------------------------------------

pub struct Trainer {
    path: String,
    target_vocab: u32,
    max_bytes: u64,
    bytes_read: u64,
    seqs: Vec<Vec<u32>>,
    freqs: Vec<u64>,
    word_ids: HashMap<Vec<u8>, u32>,
    pair_counts: HashMap<(u32, u32), i64>,
    pair_words: HashMap<(u32, u32), Vec<u32>>,
    heap: BinaryHeap<(i64, Reverse<u32>, Reverse<u32>)>,
    merges: Vec<(u32, u32, u32)>,
    tokens: Vec<Vec<u8>>,
    carry: Vec<u8>,
    ingested: bool,
    finished: bool,
    ingest_ms: f64,
    started: Instant,
    last_error: String,
}

const MAX_UNIQUE_WORDS: usize = 600_000;

impl Trainer {
    pub fn new(path: &str, target_vocab: u32, max_bytes: u64) -> Trainer {
        let mut tokens: Vec<Vec<u8>> = Vec::with_capacity(target_vocab as usize);
        for s in special_tokens() {
            tokens.push(s.as_bytes().to_vec());
        }
        for b in 0..=255u8 {
            tokens.push(vec![b]);
        }
        Trainer {
            path: path.to_string(),
            target_vocab: target_vocab.max(BASE_OFFSET + 1),
            max_bytes,
            bytes_read: 0,
            seqs: Vec::new(),
            freqs: Vec::new(),
            word_ids: HashMap::new(),
            pair_counts: HashMap::new(),
            pair_words: HashMap::new(),
            heap: BinaryHeap::new(),
            merges: Vec::new(),
            tokens,
            carry: Vec::new(),
            ingested: false,
            finished: false,
            ingest_ms: 0.0,
            started: Instant::now(),
            last_error: String::new(),
        }
    }

    fn add_word(&mut self, w: &[u8]) {
        if w.len() > MAX_WORD_BYTES {
            return;
        }
        if let Some(&id) = self.word_ids.get(w) {
            self.freqs[id as usize] += 1;
            return;
        }
        if self.seqs.len() >= MAX_UNIQUE_WORDS {
            return;
        }
        let id = self.seqs.len() as u32;
        self.word_ids.insert(w.to_vec(), id);
        self.seqs.push(w.iter().map(|&b| FIRST_BYTE_ID + b as u32).collect());
        self.freqs.push(1);
    }

    fn ingest(&mut self) -> Result<(), String> {
        let mut f = File::open(&self.path).map_err(|e| format!("open {}: {}", self.path, e))?;
        let mut buf = vec![0u8; 1 << 20];
        let mut remaining = self.max_bytes;
        let t0 = Instant::now();
        let mut carry: Vec<u8> = Vec::new();
        loop {
            if remaining == 0 {
                break;
            }
            let want = std::cmp::min(buf.len() as u64, remaining) as usize;
            let n = f.read(&mut buf[..want]).map_err(|e| format!("read: {}", e))?;
            if n == 0 {
                break;
            }
            self.bytes_read += n as u64;
            remaining -= n as u64;
            let mut words: Vec<Vec<u8>> = Vec::new();
            {
                let add = &mut words;
                pretokenize(&buf[..n], &mut carry, false, |w| add.push(w.to_vec()));
            }
            for w in &words {
                self.add_word(w);
            }
        }
        let mut tail: Vec<Vec<u8>> = Vec::new();
        pretokenize(&[], &mut carry, true, |w| tail.push(w.to_vec()));
        for w in &tail {
            self.add_word(w);
        }
        // Build pair statistics and heap.
        for wid in 0..self.seqs.len() {
            let freq = self.freqs[wid] as i64;
            let seq = &self.seqs[wid];
            for i in 0..seq.len().saturating_sub(1) {
                let p = (seq[i], seq[i + 1]);
                *self.pair_counts.entry(p).or_insert(0) += freq;
                self.pair_words.entry(p).or_default().push(wid as u32);
            }
        }
        for (&p, &c) in &self.pair_counts {
            if c > 1 {
                self.heap.push((c, Reverse(p.0), Reverse(p.1)));
            }
        }
        self.ingest_ms = t0.elapsed().as_secs_f64() * 1000.0;
        self.ingested = true;
        Ok(())
    }

    fn apply_merge(&mut self, a: u32, b: u32, new_id: u32) {
        let affected = match self.pair_words.remove(&(a, b)) {
            Some(v) => v,
            None => return,
        };
        let mut touched: Vec<(u32, u32)> = Vec::new();
        for wid in affected {
            let freq = self.freqs[wid as usize] as i64;
            let mut old_pairs: Vec<(u32, u32)> = {
                let seq = &self.seqs[wid as usize];
                seq.windows(2).map(|w| (w[0], w[1])).collect()
            };
            old_pairs.sort_unstable();
            old_pairs.dedup();
            for p in &old_pairs {
                if *p != (a, b) {
                    if let Some(c) = self.pair_counts.get_mut(p) {
                        *c -= freq;
                    }
                    if let Some(v) = self.pair_words.get_mut(p) {
                        if let Some(pos) = v.iter().position(|&x| x == wid) {
                            v.swap_remove(pos);
                        }
                    }
                }
            }
            // Replace occurrences of (a,b) in the word sequence.
            {
                let seq = &mut self.seqs[wid as usize];
                let mut ns: Vec<u32> = Vec::with_capacity(seq.len());
                let mut i = 0usize;
                while i < seq.len() {
                    if i + 1 < seq.len() && seq[i] == a && seq[i + 1] == b {
                        ns.push(new_id);
                        i += 2;
                    } else {
                        ns.push(seq[i]);
                        i += 1;
                    }
                }
                *seq = ns;
            }
            let new_pairs: Vec<(u32, u32)> = {
                let seq = &self.seqs[wid as usize];
                seq.windows(2).map(|w| (w[0], w[1])).collect()
            };
            let mut uniq = new_pairs.clone();
            uniq.sort_unstable();
            uniq.dedup();
            for p in uniq {
                *self.pair_counts.entry(p).or_insert(0) += freq;
                let v = self.pair_words.entry(p).or_default();
                if !v.contains(&wid) {
                    v.push(wid);
                }
                touched.push(p);
            }
            for p in &old_pairs {
                if *p != (a, b) {
                    touched.push(*p);
                }
            }
        }
        touched.sort_unstable();
        touched.dedup();
        for p in touched {
            match self.pair_counts.get(&p).copied() {
                Some(c) if c > 1 => {
                    self.heap.push((c, Reverse(p.0), Reverse(p.1)));
                }
                Some(_) => {}
                None => {
                    self.pair_counts.remove(&p);
                    self.pair_words.remove(&p);
                }
            }
        }
        // Ensure zero/negative entries are dropped lazily (filtered by the c > 1 check).
    }

    /// Performs up to `max_merges` BPE merges. Returns progress JSON.
    pub fn step(&mut self, max_merges: u32) -> String {
        if !self.ingested && !self.finished {
            if let Err(e) = self.ingest() {
                self.last_error = e;
                self.finished = true;
            }
        }
        let mut done = 0u32;
        while done < max_merges && !self.finished {
            let target_merges = self.target_vocab as usize - self.tokens.len();
            if target_merges == 0 {
                self.finished = true;
                break;
            }
            let top = match self.heap.pop() {
                Some(t) => t,
                None => {
                    self.finished = true;
                    break;
                }
            };
            let (cnt, Reverse(a), Reverse(b)) = top;
            let cur = self.pair_counts.get(&(a, b)).copied().unwrap_or(0);
            if cur != cnt {
                continue; // stale heap entry
            }
            if cnt <= 1 {
                // No pair occurs more than once: corpus exhausted for this sample.
                self.finished = true;
                break;
            }
            let new_id = self.tokens.len() as u32;
            let bytes_a = self.tokens[a as usize].clone();
            let bytes_b = self.tokens[b as usize].clone();
            let mut nb = bytes_a;
            nb.extend_from_slice(&bytes_b);
            self.tokens.push(nb);
            self.merges.push((a, b, new_id));
            self.pair_counts.remove(&(a, b));
            self.apply_merge(a, b, new_id);
            done += 1;
        }
        if self.tokens.len() >= self.target_vocab as usize {
            self.finished = true;
        }
        self.progress_json()
    }

    pub fn progress_json(&self) -> String {
        let best = self.heap.peek().map(|t| t.0).unwrap_or(0);
        format!(
            "{{\"merges\":{},\"vocabSize\":{},\"target\":{},\"uniqueWords\":{},\"bytesRead\":{},\"maxBytes\":{},\"bestPairCount\":{},\"ingestMs\":{},\"elapsedMs\":{},\"done\":{},\"error\":\"{}\"}}",
            self.merges.len(),
            self.tokens.len(),
            self.target_vocab,
            self.seqs.len(),
            self.bytes_read,
            self.max_bytes,
            best,
            self.ingest_ms,
            self.started.elapsed().as_secs_f64() * 1000.0,
            if self.finished { "true" } else { "false" },
            self.last_error.replace('"', "'")
        )
    }

    pub fn finish(&mut self, out_path: &str) -> String {
        if let Err(e) = self.ingest_if_needed() {
            let _ = e;
        }
        if self.merges.is_empty() && self.tokens.len() <= BASE_OFFSET as usize {
            self.step(1);
        }
        let mut ranks = HashMap::with_capacity(self.merges.len() * 2);
        for (i, &(a, b, _)) in self.merges.iter().enumerate() {
            ranks.insert((a, b), i as u32);
        }
        let vocab = Vocab {
            tokens: self.tokens.clone(),
            merges: self.merges.clone(),
            ranks,
            hash_hex: String::new(),
            trained_merges: self.merges.len() as u32,
        };
        match vocab.save(out_path) {
            Ok(()) => {
                let loaded = Vocab::load(out_path).map(|v| v.hash_hex).unwrap_or_default();
                let reached = vocab.tokens.len() >= self.target_vocab as usize;
                format!(
                    "{{\"ok\":true,\"saved\":true,\"vocabSize\":{},\"target\":{},\"targetReached\":{},\"merges\":{},\"hash\":\"{}\",\"path\":\"{}\"}}",
                    vocab.tokens.len(),
                    self.target_vocab,
                    if reached { "true" } else { "false" },
                    self.merges.len(),
                    loaded,
                    out_path.replace('\\', "/")
                )
            }
            Err(e) => format!("{{\"ok\":false,\"error\":\"{}\"}}", e.replace('"', "'")),
        }
    }

    fn ingest_if_needed(&mut self) -> Result<(), String> {
        if !self.ingested && !self.finished {
            self.ingest()?;
        }
        Ok(())
    }
}

pub const BOS_ID: u32 = 1;
pub const EOS_ID: u32 = 2;
pub const CODE_OPEN_ID: u32 = 7;
pub const CODE_CLOSE_ID: u32 = 8;

/// Stream layout for `encode_file_streaming_fmt`. The app uses the same layout as the Kotlin
/// streaming encoder (`Tokenizer.encodeTo` in `Core.kt`; change both together): `<bos>`, optional
/// `<|code|>`, an `<eos>` after every `eos_every` text tokens, `<|/code|>` (code domain only) and
/// a final `<eos>`. Text token ids are counted in the returned token total; the inserted
/// markers are not. `progress` is called once per encoded piece (after each batch of up to
/// `threads` pieces), with cumulative bytes and text tokens. Since v1.49.15 the callback returns
/// `bool`: `false` cancels the encode, which then stops, removes the `.tmp` file, leaves the
/// output untouched and returns `Err("cancelled")`.
pub struct StreamFormat {
    pub markers: bool,
    pub code_domain: bool,
    pub eos_every: usize,
}

pub fn encode_file_streaming_fmt(
    input: &str,
    output: &str,
    vocab: &Vocab,
    threads: usize,
    fmt: &StreamFormat,
    progress: &mut dyn FnMut(u64, u64) -> bool,
) -> Result<(u64, u64), String> {
    // Streaming tokenization with bounded memory: read 1 MiB pieces, cut at
    // whitespace so no pretoken is split, and encode pieces in parallel.
    let tmp = format!("{}.tmp", output);
    let res = (|| -> Result<(u64, u64), String> {
        let mut fin = File::open(input).map_err(|e| format!("open {}: {}", input, e))?;
        let fout = File::create(&tmp).map_err(|e| format!("create {}: {}", tmp, e))?;
        let mut w = BufWriter::new(fout);
        let nthreads = threads.clamp(1, 8);
        let piece_max = 1usize << 20;
        let mut pending: Vec<u8> = Vec::new();
        let mut batch: Vec<Vec<u8>> = Vec::new();
        let mut read_total = 0u64;
        let mut written = 0u64;
        let mut bytes_done = 0u64;
        let mut since_eos = 0usize;
        let mut buf = vec![0u8; piece_max];
        if fmt.markers {
            w.write_all(&BOS_ID.to_le_bytes()).map_err(|e| format!("write: {}", e))?;
        }
        if fmt.code_domain {
            w.write_all(&CODE_OPEN_ID.to_le_bytes()).map_err(|e| format!("write: {}", e))?;
        }
        loop {
            let n = fin.read(&mut buf).map_err(|e| format!("read: {}", e))?;
            let eof = n == 0;
            if n > 0 {
                read_total += n as u64;
                pending.extend_from_slice(&buf[..n]);
            }
            loop {
                if pending.len() < piece_max && !eof {
                    break;
                }
                let cut = if eof {
                    pending.len()
                } else {
                    let mut c = piece_max;
                    while c > 0 && !pending[c - 1].is_ascii_whitespace() {
                        c -= 1;
                    }
                    if c == 0 {
                        piece_max
                    } else {
                        c
                    }
                };
                let piece: Vec<u8> = pending.drain(..cut).collect();
                if !piece.is_empty() {
                    batch.push(piece);
                }
                if eof {
                    break;
                }
            }
            if !batch.is_empty() && (batch.len() >= nthreads || eof) {
                let mut results: Vec<Vec<i32>> = Vec::new();
                if nthreads <= 1 || batch.len() == 1 {
                    for b in &batch {
                        results.push(vocab.encode(b));
                    }
                } else {
                    let per = batch.len().div_ceil(nthreads);
                    let chunks: Vec<Vec<Vec<u8>>> = batch.chunks(per).map(|c| c.to_vec()).collect();
                    let parts: Vec<Vec<Vec<i32>>> = std::thread::scope(|s| {
                        let mut hs = Vec::new();
                        for ch in &chunks {
                            hs.push(s.spawn(move || ch.iter().map(|b| vocab.encode(b)).collect::<Vec<_>>()));
                        }
                        hs.into_iter().map(|h| h.join().unwrap_or_default()).collect()
                    });
                    for p in parts {
                        results.extend(p);
                    }
                }
                let mut bytes: Vec<u8> = Vec::new();
                let piece_lens: Vec<usize> = batch.iter().map(|b| b.len()).collect();
                for (idx, ids) in results.into_iter().enumerate() {
                    bytes.clear();
                    for v in &ids {
                        bytes.extend_from_slice(&v.to_le_bytes());
                        written += 1;
                        if fmt.eos_every > 0 {
                            since_eos += 1;
                            if since_eos >= fmt.eos_every {
                                bytes.extend_from_slice(&EOS_ID.to_le_bytes());
                                since_eos = 0;
                            }
                        }
                    }
                    w.write_all(&bytes).map_err(|e| format!("write: {}", e))?;
                    bytes_done += piece_lens.get(idx).copied().unwrap_or(0) as u64;
                    if !progress(bytes_done, written) {
                        return Err("cancelled".to_string());
                    }
                }
                batch.clear();
            }
            if eof {
                break;
            }
        }
        if fmt.code_domain {
            w.write_all(&CODE_CLOSE_ID.to_le_bytes()).map_err(|e| format!("write: {}", e))?;
        }
        if fmt.markers {
            w.write_all(&EOS_ID.to_le_bytes()).map_err(|e| format!("write: {}", e))?;
        }
        w.flush().map_err(|e| format!("flush: {}", e))?;
        std::fs::rename(&tmp, output).map_err(|e| format!("rename: {}", e))?;
        let _ = Path::new(output);
        Ok((read_total, written))
    })();
    if res.is_err() {
        let _ = std::fs::remove_file(&tmp);
    }
    res
}

/// Plain encoder kept for the host CLI (`ima_tok encode`): token ids only, no stream markers.
pub fn encode_file_streaming(
    input: &str,
    output: &str,
    vocab: &Vocab,
    threads: usize,
    progress: &mut dyn FnMut(u64, u64),
) -> Result<(u64, u64), String> {
    let fmt = StreamFormat { markers: false, code_domain: false, eos_every: 0 };
    let mut cb = |r: u64, w: u64| {
        progress(r, w);
        true
    };
    encode_file_streaming_fmt(input, output, vocab, threads, &fmt, &mut cb)
}

// ---------------------------------------------------------------------------
// JNI exports
// ---------------------------------------------------------------------------

#[cfg(not(target_os = "android"))]
mod android_stubs {}

#[cfg(target_os = "android")]
mod android_stubs {}

mod jni_api {
    use super::*;
    use jni::objects::{JByteArray, JClass, JIntArray, JObject, JString, JValue};
    use jni::sys::{jboolean, jbyteArray, jint, jintArray, jlong, jstring};
    use jni::JNIEnv;

    fn jstr(env: &mut JNIEnv, s: &JString) -> String {
        env.get_string(s).map(|x| x.into()).unwrap_or_default()
    }

    fn new_jstr(env: &mut JNIEnv, s: &str) -> jstring {
        env.new_string(s).map(|x| x.into_raw()).unwrap_or(std::ptr::null_mut())
    }

    #[no_mangle]
    pub extern "system" fn Java_com_iqmax_ima_TokNative_nativeLoad(
        mut env: JNIEnv,
        _this: JObject,
        path: JString,
    ) -> jlong {
        let p = jstr(&mut env, &path);
        match Vocab::load(&p) {
            Ok(v) => Box::into_raw(Box::new(v)) as jlong,
            Err(_) => 0,
        }
    }

    #[no_mangle]
    pub extern "system" fn Java_com_iqmax_ima_TokNative_nativeFree(_env: JNIEnv, _this: JObject, h: jlong) {
        if h != 0 {
            unsafe {
                drop(Box::from_raw(h as *mut Vocab));
            }
        }
    }

    #[no_mangle]
    pub extern "system" fn Java_com_iqmax_ima_TokNative_nativeInfo(
        mut env: JNIEnv,
        _this: JObject,
        h: jlong,
    ) -> jstring {
        if h == 0 {
            return new_jstr(&mut env, "{\"loaded\":false}");
        }
        let v = unsafe { &*(h as *const Vocab) };
        let specials: Vec<String> = special_tokens().iter().map(|s| format!("\"{}\"", s)).collect();
        let out = format!(
            "{{\"loaded\":true,\"vocabSize\":{},\"merges\":{},\"baseTokens\":{},\"specialTokens\":[{}],\"hash\":\"{}\"}}",
            v.vocab_size(),
            v.trained_merges,
            BASE_OFFSET,
            specials.join(","),
            v.hash_hex
        );
        new_jstr(&mut env, &out)
    }

    #[no_mangle]
    pub extern "system" fn Java_com_iqmax_ima_TokNative_nativeEncode(
        mut env: JNIEnv,
        _this: JObject,
        h: jlong,
        text: JByteArray,
    ) -> jintArray {
        if h == 0 {
            return std::ptr::null_mut();
        }
        let v = unsafe { &*(h as *const Vocab) };
        let bytes = env.convert_byte_array(&text).unwrap_or_default();
        let ids = v.encode(&bytes);
        let arr = match env.new_int_array(ids.len() as i32) {
            Ok(a) => a,
            Err(_) => return std::ptr::null_mut(),
        };
        env.set_int_array_region(&arr, 0, &ids).ok();
        arr.into_raw()
    }

    #[no_mangle]
    pub extern "system" fn Java_com_iqmax_ima_TokNative_nativeDecode(
        mut env: JNIEnv,
        _this: JObject,
        h: jlong,
        ids: JIntArray,
    ) -> jbyteArray {
        if h == 0 {
            return std::ptr::null_mut();
        }
        let v = unsafe { &*(h as *const Vocab) };
        let n = env.get_array_length(&ids).unwrap_or(0) as usize;
        let mut buf = vec![0i32; n];
        env.get_int_array_region(&ids, 0, &mut buf).ok();
        let out = v.decode(&buf);
        match env.byte_array_from_slice(&out) {
            Ok(a) => a.into_raw(),
            Err(_) => std::ptr::null_mut(),
        }
    }

    #[no_mangle]
    pub extern "system" fn Java_com_iqmax_ima_TokNative_nativePinThread(
        _env: JNIEnv,
        _this: JObject,
        cpus: JString,
    ) -> jint {
        let mut env = _env;
        let s = jstr(&mut env, &cpus);
        #[cfg(target_os = "linux")]
        {
            let mut set: libc::cpu_set_t = unsafe { std::mem::zeroed() };
            let mut any = false;
            for part in s.split(',') {
                if let Ok(c) = part.trim().parse::<i32>() {
                    if c >= 0 && (c as usize) < 1024 {
                        unsafe {
                            libc::CPU_SET(c as usize, &mut set);
                        }
                        any = true;
                    }
                }
            }
            if any {
                let rc = unsafe { libc::sched_setaffinity(0, std::mem::size_of::<libc::cpu_set_t>(), &set) };
                return if rc == 0 { 1 } else { 0 };
            }
        }
        let _ = s;
        0
    }

    #[no_mangle]
    pub extern "system" fn Java_com_iqmax_ima_TokNative_nativeTrainerCreate(
        mut env: JNIEnv,
        _this: JObject,
        input_path: JString,
        target_vocab: jint,
        max_bytes: jlong,
    ) -> jlong {
        let p = jstr(&mut env, &input_path);
        let t = Trainer::new(&p, target_vocab.max(273) as u32, max_bytes.max(1024) as u64);
        Box::into_raw(Box::new(t)) as jlong
    }

    #[no_mangle]
    pub extern "system" fn Java_com_iqmax_ima_TokNative_nativeTrainerStep(
        mut env: JNIEnv,
        _this: JObject,
        h: jlong,
        merges: jint,
    ) -> jstring {
        if h == 0 {
            return new_jstr(&mut env, "{\"error\":\"no trainer\"}");
        }
        let t = unsafe { &mut *(h as *mut Trainer) };
        let out = t.step(merges.clamp(1, 100_000) as u32);
        new_jstr(&mut env, &out)
    }

    #[no_mangle]
    pub extern "system" fn Java_com_iqmax_ima_TokNative_nativeTrainerFinish(
        mut env: JNIEnv,
        _this: JObject,
        h: jlong,
        out_path: JString,
    ) -> jstring {
        if h == 0 {
            return new_jstr(&mut env, "{\"ok\":false,\"error\":\"no trainer\"}");
        }
        let p = jstr(&mut env, &out_path);
        let t = unsafe { &mut *(h as *mut Trainer) };
        let out = t.finish(&p);
        new_jstr(&mut env, &out)
    }

    #[no_mangle]
    pub extern "system" fn Java_com_iqmax_ima_TokNative_nativeTrainerFree(_env: JNIEnv, _this: JObject, h: jlong) {
        if h != 0 {
            unsafe {
                drop(Box::from_raw(h as *mut Trainer));
            }
        }
    }

    /// Shared body of `nativeEncodeFile` (void `onProgress`, no cancel) and
    /// `nativeEncodeFileCancellable` (boolean `onProgress`: false cancels the encode; v1.49.15).
    #[allow(clippy::too_many_arguments)]
    fn encode_file_jni(
        env: &mut JNIEnv,
        input_path: &JString,
        output_path: &JString,
        vocab_path: &JString,
        threads: jint,
        code_domain: jboolean,
        eos_every: jint,
        progress: &JObject,
        cancellable: bool,
    ) -> jstring {
        let inp = jstr(env, input_path);
        let outp = jstr(env, output_path);
        let vp = jstr(env, vocab_path);
        let vocab = match Vocab::load(&vp) {
            Ok(v) => v,
            Err(e) => return new_jstr(env, &format!("{{\"ok\":false,\"error\":\"{}\"}}", e.replace('"', "'"))),
        };
        let t0 = Instant::now();
        let nthreads = threads.clamp(1, 8) as usize;
        let eos = eos_every.max(0) as usize;
        let fmt = StreamFormat { markers: true, code_domain: code_domain != 0, eos_every: eos };
        let result = {
            // The callback runs on the calling Java thread between parallel batches.
            let mut cb = |r: u64, w: u64| -> bool {
                let args = [JValue::Long(r as i64), JValue::Long(w as i64)];
                if cancellable {
                    match env.call_method(progress, "onProgress", "(JJ)Z", &args) {
                        Ok(v) => v.z().unwrap_or(true),
                        Err(_) => {
                            let _ = env.exception_clear();
                            true
                        }
                    }
                } else {
                    if env.call_method(progress, "onProgress", "(JJ)V", &args).is_err() {
                        let _ = env.exception_clear();
                    }
                    true
                }
            };
            encode_file_streaming_fmt(&inp, &outp, &vocab, nthreads, &fmt, &mut cb)
        };
        let out = match result {
            Ok((rb, wt)) => format!(
                "{{\"ok\":true,\"bytesRead\":{},\"tokens\":{},\"ms\":{},\"vocabHash\":\"{}\",\"threads\":{},\"markers\":true,\"eosEvery\":{}}}",
                rb,
                wt,
                t0.elapsed().as_secs_f64() * 1000.0,
                vocab.hash_hex,
                nthreads,
                eos
            ),
            Err(e) => format!("{{\"ok\":false,\"error\":\"{}\"}}", e.replace('"', "'")),
        };
        new_jstr(env, &out)
    }

    #[no_mangle]
    pub extern "system" fn Java_com_iqmax_ima_TokNative_nativeEncodeFile(
        mut env: JNIEnv,
        _this: JObject,
        input_path: JString,
        output_path: JString,
        vocab_path: JString,
        threads: jint,
        _cpus: JString,
        code_domain: jboolean,
        eos_every: jint,
        progress: JObject,
    ) -> jstring {
        encode_file_jni(&mut env, &input_path, &output_path, &vocab_path, threads, code_domain, eos_every, &progress, false)
    }

    /// Cancellable variant of `nativeEncodeFile`: [progress] implements
    /// `EncodeProgressCancel` (`onProgress(JJ)Z`); returning false stops the encode (v1.49.15).
    #[no_mangle]
    pub extern "system" fn Java_com_iqmax_ima_TokNative_nativeEncodeFileCancellable(
        mut env: JNIEnv,
        _this: JObject,
        input_path: JString,
        output_path: JString,
        vocab_path: JString,
        threads: jint,
        _cpus: JString,
        code_domain: jboolean,
        eos_every: jint,
        progress: JObject,
    ) -> jstring {
        encode_file_jni(&mut env, &input_path, &output_path, &vocab_path, threads, code_domain, eos_every, &progress, true)
    }

    #[allow(dead_code)]
    fn _unused(_: JClass, _: JIntArray) -> jint {
        0
    }
}

pub use jni_api::*;

#[cfg(test)]
mod stream_tests {
    use super::*;
    use std::fs;
    use std::time::{SystemTime, UNIX_EPOCH};

    fn tmp_path(tag: &str) -> String {
        let nanos = SystemTime::now().duration_since(UNIX_EPOCH).map(|d| d.as_nanos()).unwrap_or(0);
        let mut p = std::env::temp_dir();
        p.push(format!("ima_tok_test_{}_{}_{}", std::process::id(), nanos, tag));
        p.to_string_lossy().into_owned()
    }

    /// The stream written by the app's Kotlin encoder (`Tokenizer.encodeTo`): <bos>, optional
    /// <|code|>, text ids with <eos> after every 512 ids, <|/code|> (code only), final <eos>.
    fn reference_stream(text: &[u8], vocab: &Vocab, code_domain: bool) -> Vec<u32> {
        let mut out = vec![BOS_ID];
        if code_domain {
            out.push(CODE_OPEN_ID);
        }
        let mut since = 0usize;
        for id in vocab.encode(text) {
            out.push(id as u32);
            since += 1;
            if since >= 512 {
                out.push(EOS_ID);
                since = 0;
            }
        }
        if code_domain {
            out.push(CODE_CLOSE_ID);
        }
        out.push(EOS_ID);
        out
    }

    fn read_u32(path: &str) -> Vec<u32> {
        let data = fs::read(path).unwrap();
        assert_eq!(data.len() % 4, 0, "stream is not a whole number of u32 ids");
        data.chunks_exact(4).map(|c| u32::from_le_bytes([c[0], c[1], c[2], c[3]])).collect()
    }

    #[test]
    fn formatted_stream_matches_kotlin_layout() {
        let train_path = tmp_path("train_sample.txt");
        let vocab_path = tmp_path("vocab.imavocab");
        let unit = "the quick brown fox jumps over the lazy dog. the lazy dog sleeps while the fox runs. ";
        let sample = unit.repeat(3000);
        fs::write(&train_path, sample.as_bytes()).unwrap();
        let mut t = Trainer::new(&train_path, 420, sample.len() as u64);
        for _ in 0..200 {
            let p = t.step(1000);
            if p.contains("\"done\":true") {
                break;
            }
        }
        let fin = t.finish(&vocab_path);
        assert!(fin.contains("\"ok\":true"), "vocab training failed: {}", fin);
        let vocab = Vocab::load(&vocab_path).unwrap();
        // More than 9 MiB: the 1 MiB piece loop runs several batches on 2 and 4 threads, so the
        // parallel branch, piece-boundary <eos> carry, output order and per-piece progress are
        // all compared with the reference.
        let big = unit.repeat((9 * 1024 * 1024 / unit.len()) + 50);
        assert!(big.len() > 9 * 1024 * 1024);
        let big_path = tmp_path("big_input.txt");
        fs::write(&big_path, big.as_bytes()).unwrap();
        let text_ids = vocab.encode(big.as_bytes());
        assert!(text_ids.len() > 40_000, "unexpected token count: {}", text_ids.len());
        let expected_plain: Vec<u32> = text_ids.iter().map(|&v| v as u32).collect();
        for code_domain in [false, true] {
            let expected = reference_stream(big.as_bytes(), &vocab, code_domain);
            for threads in [1usize, 2, 4] {
                let outp = tmp_path(&format!("out_{}_{}.tokens", code_domain, threads));
                let mut calls = 0u32;
                let mut last = (0u64, 0u64);
                let mut increasing = true;
                let mut cb = |r: u64, w: u64| {
                    calls += 1;
                    if r <= last.0 {
                        increasing = false;
                    }
                    last = (r, w);
                    true
                };
                let fmt = StreamFormat { markers: true, code_domain, eos_every: 512 };
                let (rb, wt) = encode_file_streaming_fmt(&big_path, &outp, &vocab, threads, &fmt, &mut cb).unwrap();
                assert_eq!(rb, big.len() as u64, "bytes read");
                assert_eq!(wt as usize, text_ids.len(), "text token count");
                assert!(calls >= 9, "expected one progress report per ~1 MiB piece, got {}", calls);
                assert!(increasing, "progress reports must increase");
                assert_eq!(last, (big.len() as u64, text_ids.len() as u64), "last progress report");
                let ids = read_u32(&outp);
                assert_eq!(ids, expected, "stream mismatch (code_domain={}, threads={})", code_domain, threads);
                assert_eq!(ids.len(), text_ids.len() + 2 + (text_ids.len() / 512) + if code_domain { 2 } else { 0 });
                // Plain CLI encoder: ids only, unchanged format.
                let plain = tmp_path(&format!("plain_{}_{}.tokens", code_domain, threads));
                let mut nocb = |_r: u64, _w: u64| {};
                let (prb, pwt) = encode_file_streaming(&big_path, &plain, &vocab, threads, &mut nocb).unwrap();
                assert_eq!((prb, pwt as usize), (big.len() as u64, text_ids.len()));
                assert_eq!(read_u32(&plain), expected_plain, "plain stream mismatch");
                for p in [outp, plain] {
                    let _ = fs::remove_file(&p);
                    assert!(!Path::new(&format!("{}.tmp", p)).exists(), ".tmp left behind");
                }
            }
        }
        let _ = fs::remove_file(&train_path);
        let _ = fs::remove_file(&big_path);
        let _ = fs::remove_file(&vocab_path);
    }

    #[test]
    fn failed_encode_removes_stale_tmp() {
        let input = tmp_path("missing_input.txt");
        let outp = tmp_path("never.tokens");
        let stale = format!("{}.tmp", outp);
        fs::write(&stale, b"stale partial stream").unwrap();
        let vocab = Vocab {
            tokens: Vec::new(),
            merges: Vec::new(),
            ranks: HashMap::new(),
            hash_hex: String::new(),
            trained_merges: 0,
        };
        let mut cb = |_r: u64, _w: u64| true;
        let fmt = StreamFormat { markers: true, code_domain: false, eos_every: 512 };
        let r = encode_file_streaming_fmt(&input, &outp, &vocab, 2, &fmt, &mut cb);
        assert!(r.is_err());
        assert!(!Path::new(&outp).exists());
        assert!(!Path::new(&stale).exists(), "stale .tmp left behind");
    }

    /// v1.49.15: returning false from the progress callback cancels the encode. The encoder stops
    /// at that report, removes its `.tmp` file, writes no output and returns `Err("cancelled")`;
    /// a later run on the same input that never cancels still writes the whole stream.
    #[test]
    fn cancelled_encode_stops_and_removes_partial_tmp() {
        let train_path = tmp_path("cancel_train.txt");
        let vocab_path = tmp_path("cancel_vocab.imavocab");
        let unit = "the quick brown fox jumps over the lazy dog. ";
        let sample = unit.repeat(3000);
        fs::write(&train_path, sample.as_bytes()).unwrap();
        let mut t = Trainer::new(&train_path, 420, sample.len() as u64);
        for _ in 0..200 {
            if t.step(1000).contains("\"done\":true") {
                break;
            }
        }
        assert!(t.finish(&vocab_path).contains("\"ok\":true"), "vocab training failed");
        let vocab = Vocab::load(&vocab_path).unwrap();
        // 3 MiB on 2 threads: the first batch holds two 1 MiB pieces, so a cancel at the first
        // progress report must leave the second piece and the last MiB unencoded.
        let big = unit.repeat((3 * 1024 * 1024 / unit.len()) + 50);
        let big_path = tmp_path("cancel_big.txt");
        fs::write(&big_path, big.as_bytes()).unwrap();
        let outp = tmp_path("cancel_out.tokens");
        let fmt = StreamFormat { markers: true, code_domain: false, eos_every: 512 };
        let mut calls = 0u32;
        let mut last_bytes = 0u64;
        let mut cancel_cb = |r: u64, _w: u64| {
            calls += 1;
            last_bytes = r;
            false
        };
        let r = encode_file_streaming_fmt(&big_path, &outp, &vocab, 2, &fmt, &mut cancel_cb);
        assert_eq!(r.unwrap_err(), "cancelled");
        assert_eq!(calls, 1, "encoder must stop at the first cancelled progress report");
        assert!(last_bytes < big.len() as u64, "cancel must happen before the whole input is encoded");
        assert!(!Path::new(&outp).exists(), "cancelled encode must not create the output");
        assert!(!Path::new(&format!("{}.tmp", outp)).exists(), ".tmp left behind after cancel");
        // Same input, a callback that never cancels: the whole stream is written.
        let mut ok_calls = 0u32;
        let mut ok_cb = |_r: u64, _w: u64| {
            ok_calls += 1;
            true
        };
        let (rb, wt) = encode_file_streaming_fmt(&big_path, &outp, &vocab, 2, &fmt, &mut ok_cb).unwrap();
        assert_eq!(rb, big.len() as u64);
        assert!(wt > 0);
        assert!(ok_calls >= 2, "expected several progress reports, got {}", ok_calls);
        assert!(Path::new(&outp).exists());
        let _ = fs::remove_file(&outp);
        for p in [train_path, big_path, vocab_path] {
            let _ = fs::remove_file(&p);
        }
    }
}
