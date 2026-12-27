//! Dataset config and split of a Hugging Face repository file path (Rust migration step 4c,
//! v1.43.0).
//!
//! Replaces the Kotlin `ConfigSplitIndex` (`ConfigSplit.kt`). Rules, in order:
//! 1. The matching card glob with the most literal characters wins (config and split as written
//!    in the card); a tie keeps the earlier pattern. Literal characters are counted in UTF-16
//!    code units, like Kotlin `String.length`.
//! 2. Otherwise, for a file name that looks like a data file ([`is_data_name`]), the split is the
//!    longest served split name that the file name starts with (`train-00000-of-00001.parquet`,
//!    `test.csv`) or a folder named like a served split.
//! 3. The config is a folder named like a served config, or the only config of a dataset that has
//!    exactly one config.
//!
//! A part that these rules do not identify stays `""`. Globs support `*` (zero or more
//! characters except `/`), `**` (any characters except the Java regex line terminators `\n`,
//! `\r`, U+0085, U+2028 and U+2029, because the replaced Kotlin code built `.*` without DOTALL)
//! and `?` (one character except `/`); all other characters are literal (the replaced code
//! escaped them with `Regex.escape`). The config and split lists are normalized: empty names are
//! dropped, duplicates keep their first position.
//!
//! All rules and texts are owned here; the Kotlin class is a thin wrapper over
//! `CoreNative.configSplit*`, and `ConfigSplitIndexTest` is the parity oracle through the host
//! library. There are no Android or JNI types here.

/// Data-file extensions that may carry a split in their name or folder.
const DATA_EXT: [&str; 10] =
    [".parquet", ".jsonl", ".json", ".jsonlines", ".ndjson", ".csv", ".tsv", ".txt", ".arrow", ".xml"];
/// Compression suffixes stripped once before the extension check, in this order.
const COMPRESSION: [&str; 6] = [".gz", ".zst", ".zip", ".tar", ".xz", ".bz2"];

/// One card pattern: a repository path glob with the config and split it declares.
#[derive(Clone, Debug, PartialEq, Eq)]
pub struct Pattern {
    pub path: String,
    pub config: String,
    pub split: String,
}

/// Patterns from flat fields: three strings per pattern (`path`, `config`, `split`); a short tail
/// gives the missing values `""`, so the positions stay aligned with the caller's array.
pub fn patterns_from_fields(fields: &[String]) -> Vec<Pattern> {
    let mut out = Vec::with_capacity(fields.len() / 3 + 1);
    let mut i = 0;
    while i < fields.len() {
        out.push(Pattern {
            path: fields[i].clone(),
            config: fields.get(i + 1).cloned().unwrap_or_default(),
            split: fields.get(i + 2).cloned().unwrap_or_default(),
        });
        i += 3;
    }
    out
}

/// Non-empty names, duplicates dropped (first position kept).
pub fn normalize(names: &[String]) -> Vec<String> {
    let mut out: Vec<String> = Vec::new();
    for n in names {
        if !n.is_empty() && !out.iter().any(|x| x == n) {
            out.push(n.clone());
        }
    }
    out
}

/// Flat fields of the normalized lists: `[config count, configs…, split count, splits…]`.
pub fn fixed_fields(configs: &[String], splits: &[String]) -> Vec<String> {
    let c = normalize(configs);
    let s = normalize(splits);
    let mut out = Vec::with_capacity(2 + c.len() + s.len());
    out.push(c.len().to_string());
    out.extend(c);
    out.push(s.len().to_string());
    out.extend(s);
    out
}

/// True when the file name looks like a dataset file: a known data extension, optionally followed
/// by one compression suffix. Scripts, markdown, configuration files and files without an
/// extension are not data files, so a name like `train.py` or `test_utils.py` never gives a split.
pub fn is_data_name(base: &str) -> bool {
    // Kotlin `lowercase()` is locale-invariant (Unicode default case mapping), as is Rust.
    let mut b = base.to_lowercase();
    for z in COMPRESSION {
        if b.ends_with(z) {
            let cut = b.len() - z.len();
            b.truncate(cut);
            break;
        }
    }
    match b.rfind('.') {
        Some(dot) if dot > 0 => DATA_EXT.contains(&&b[dot..]),
        _ => false,
    }
}

/// Display text: `config/split` with `?` for an unknown part, or `config/split unknown`.
pub fn label(config: &str, split: &str) -> String {
    if config.is_empty() && split.is_empty() {
        "config/split unknown".to_string()
    } else {
        format!("{}/{}", if config.is_empty() { "?" } else { config }, if split.is_empty() { "?" } else { split })
    }
}

/// Tag added to a file row: `  · config/split`, or `""` when both parts are unknown.
pub fn tag(config: &str, split: &str) -> String {
    if config.is_empty() && split.is_empty() {
        String::new()
    } else {
        format!("  · {}", label(config, split))
    }
}

/// One glob token. `*` and `**` work as in the replaced Kotlin `glob` function, which turned them
/// into `[^/]*` and `.*`; the other characters were escaped and match themselves.
#[derive(Clone, Debug, PartialEq, Eq)]
enum Tok {
    /// One literal character.
    Lit(char),
    /// `?`: one character except `/`.
    One,
    /// `*`: zero or more characters except `/`.
    Seg,
    /// `**`: zero or more characters except the Java regex line terminators.
    Any,
}

/// Literal characters of a glob in UTF-16 code units, like Kotlin
/// `path.count { c -> c != '*' && c != '?' }`.
fn literal_count(g: &str) -> usize {
    g.encode_utf16().filter(|u| *u != '*' as u16 && *u != '?' as u16).count()
}

/// Tokens of a glob string: `**` (a pair of stars), `*`, `?`, or one literal character.
fn compile_glob(g: &str) -> Vec<Tok> {
    let chars: Vec<char> = g.chars().collect();
    let mut toks = Vec::with_capacity(chars.len());
    let mut i = 0;
    while i < chars.len() {
        match chars[i] {
            '*' => {
                if i + 1 < chars.len() && chars[i + 1] == '*' {
                    toks.push(Tok::Any);
                    i += 1;
                } else {
                    toks.push(Tok::Seg);
                }
            }
            '?' => toks.push(Tok::One),
            c => toks.push(Tok::Lit(c)),
        }
        i += 1;
    }
    toks
}

/// Java regex line terminators: the replaced `**` glob (`.*`) does not match them without DOTALL.
fn line_terminator(c: char) -> bool {
    matches!(c, '\n' | '\r' | '\u{85}' | '\u{2028}' | '\u{2029}')
}

/// Full match of the glob tokens against `text` starting at token `ki` and character `ti`.
fn glob_here(toks: &[Tok], text: &[char], ti: usize, ki: usize) -> bool {
    if ki == toks.len() {
        return ti == text.len();
    }
    match &toks[ki] {
        Tok::Lit(c) => ti < text.len() && text[ti] == *c && glob_here(toks, text, ti + 1, ki + 1),
        Tok::One => ti < text.len() && text[ti] != '/' && glob_here(toks, text, ti + 1, ki + 1),
        Tok::Seg => {
            let mut j = ti;
            loop {
                if glob_here(toks, text, j, ki + 1) {
                    return true;
                }
                if j >= text.len() || text[j] == '/' {
                    return false;
                }
                j += 1;
            }
        }
        Tok::Any => {
            let mut j = ti;
            loop {
                if glob_here(toks, text, j, ki + 1) {
                    return true;
                }
                if j >= text.len() || line_terminator(text[j]) {
                    return false;
                }
                j += 1;
            }
        }
    }
}

struct Pat {
    toks: Vec<Tok>,
    literal: usize,
    config: String,
    split: String,
}

/// A compiled resolver over normalized config and split names and the card patterns.
pub struct Index {
    configs: Vec<String>,
    splits: Vec<String>,
    patterns: Vec<Pat>,
}

impl Index {
    /// Build the index: empty config/split names are dropped, duplicates keep their first
    /// position; patterns without a path or without a config are ignored.
    pub fn new(configs: &[String], splits: &[String], patterns: &[Pattern]) -> Index {
        let compiled = patterns
            .iter()
            .filter(|p| !p.path.is_empty() && !p.config.is_empty())
            .map(|p| Pat {
                toks: compile_glob(&p.path),
                literal: literal_count(&p.path),
                config: p.config.clone(),
                split: p.split.clone(),
            })
            .collect();
        Index { configs: normalize(configs), splits: normalize(splits), patterns: compiled }
    }

    /// Config and split of one repository file path (`""` for a part that is not identified).
    pub fn resolve(&self, path: &str) -> (String, String) {
        let clean = path.trim_matches('/');
        let text: Vec<char> = clean.chars().collect();
        let mut config = String::new();
        let mut split = String::new();
        let mut best: Option<&Pat> = None;
        for p in &self.patterns {
            if glob_here(&p.toks, &text, 0, 0) && best.map_or(true, |b| p.literal > b.literal) {
                best = Some(p);
            }
        }
        if let Some(p) = best {
            config = p.config.clone();
            split = p.split.clone();
        }
        let segs: Vec<&str> = clean.split('/').collect();
        let base = *segs.last().unwrap_or(&"");
        if !is_data_name(base) {
            return (config, split);
        }
        if split.is_empty() {
            // File names such as train-00000-of-00001.parquet, train.csv or test.jsonl, then folders.
            let mut in_name: Option<&String> = None;
            for s in &self.splits {
                if base == s.as_str()
                    || base.starts_with(&format!("{}-", s))
                    || base.starts_with(&format!("{}.", s))
                    || base.starts_with(&format!("{}_", s))
                {
                    if in_name.map_or(true, |b| s.encode_utf16().count() > b.encode_utf16().count()) {
                        in_name = Some(s);
                    }
                }
            }
            if let Some(s) = in_name {
                split = s.clone();
            } else {
                for i in (0..segs.len().saturating_sub(1)).rev() {
                    if self.splits.iter().any(|s| s == segs[i]) {
                        split = segs[i].to_string();
                        break;
                    }
                }
            }
        }
        if config.is_empty() {
            let dirs = &segs[..segs.len() - 1];
            if let Some(d) = dirs.iter().rev().find(|d| self.configs.iter().any(|c| c == *d)) {
                config = (*d).to_string();
            } else if self.configs.len() == 1 {
                config = self.configs[0].clone();
            }
        }
        (config, split)
    }
}

/// Build an index and resolve `path` in one call (the JNI bridge path).
pub fn resolve(configs: &[String], splits: &[String], patterns: &[Pattern], path: &str) -> (String, String) {
    Index::new(configs, splits, patterns).resolve(path)
}

#[cfg(test)]
mod tests {
    use super::*;

    fn pat(path: &str, config: &str, split: &str) -> Pattern {
        Pattern { path: path.to_string(), config: config.to_string(), split: split.to_string() }
    }

    fn v(items: &[&str]) -> Vec<String> {
        items.iter().map(|s| s.to_string()).collect()
    }

    fn r(configs: &[String], splits: &[String], patterns: &[Pattern], path: &str) -> String {
        let (c, s) = resolve(configs, splits, patterns, path);
        format!("{}/{}", c, s)
    }

    #[test]
    fn card_globs_and_rules_match_the_replaced_kotlin() {
        // FineWeb-style card: a broad "data/*/*" default plus one glob per crawl config.
        let configs = v(&["default", "CC-MAIN-2013-20", "CC-MAIN-2025-05", "sample-10BT"]);
        let splits = v(&["train"]);
        let patterns = [
            pat("data/*/*", "default", "train"),
            pat("data/CC-MAIN-2013-20/*", "CC-MAIN-2013-20", "train"),
            pat("data/CC-MAIN-2025-05/*", "CC-MAIN-2025-05", "train"),
            pat("sample/10BT/*", "sample-10BT", "train"),
        ];
        assert_eq!(r(&configs, &splits, &patterns, "data/CC-MAIN-2013-20/000_00000.parquet"), "CC-MAIN-2013-20/train");
        assert_eq!(r(&configs, &splits, &patterns, "data/CC-MAIN-2025-05/000_00000.parquet"), "CC-MAIN-2025-05/train");
        assert_eq!(r(&configs, &splits, &patterns, "data/CC-MAIN-2019-04/000_00000.parquet"), "default/train");
        assert_eq!(r(&configs, &splits, &patterns, "sample/10BT/000_00000.parquet"), "sample-10BT/train");
        assert_eq!(r(&configs, &splits, &patterns, "README.md"), "/");

        // Wikipedia-style card: one glob, served configs; no glob for .de.
        let configs = v(&["20231101.en", "20231101.de"]);
        let splits = v(&["train"]);
        let patterns = [pat("20231101.en/train-*", "20231101.en", "train")];
        assert_eq!(r(&configs, &splits, &patterns, "20231101.en/train-00000-of-00001.parquet"), "20231101.en/train");
        assert_eq!(r(&configs, &splits, &patterns, "20231101.de/train-00000-of-00001.parquet"), "20231101.de/train");
        assert_eq!(r(&configs, &splits, &patterns, "train-00000-of-00001.parquet"), "/train");

        // Tiny Shakespeare: no card configs; datasets-server serves default with train and test.
        let configs = v(&["default"]);
        let splits = v(&["train", "test"]);
        for (path, want) in [
            ("test.csv", "default/test"),
            ("train.csv", "default/train"),
            ("input.txt", "default/"),
            ("README.md", "/"),
            ("LICENSE", "/"),
            ("train.py", "/"),
            ("test_utils.py", "/"),
            (".gitignore", "/"),
            ("create_dataset.py", "/"),
        ] {
            assert_eq!(r(&configs, &splits, &[], path), want, "path {}", path);
        }

        // Multi-config without patterns leaves unknown parts empty; folder configs work.
        let configs = v(&["config-a", "config-b"]);
        let splits = v(&["train"]);
        assert_eq!(r(&configs, &splits, &[], "train.jsonl"), "/train");
        assert_eq!(r(&configs, &splits, &[], "config-a/part-00000.parquet"), "config-a/");
        assert_eq!(r(&configs, &splits, &[], "part-00000.parquet"), "/");

        // A split folder only applies to data files.
        let configs = v(&["default"]);
        let splits = v(&["validation"]);
        assert_eq!(r(&configs, &splits, &[], "data/validation/part-00000.parquet"), "default/validation");
        assert_eq!(r(&configs, &splits, &[], "tools/validation/run.py"), "/");
        assert_eq!(r(&configs, &splits, &[], "data/validation/README.md"), "/");

        // No metadata at all.
        assert_eq!(r(&[], &[], &[], "data/train-00000-of-00001.parquet"), "/");
    }

    #[test]
    fn glob_wildcards_ties_and_trim() {
        let configs = v(&["c1"]);
        let splits = v(&["train"]);
        let patterns = [pat("data/**/*.parquet", "c1", "train")];
        assert_eq!(r(&configs, &splits, &patterns, "data/x/z.parquet"), "c1/train");
        assert_eq!(r(&configs, &splits, &patterns, "data/x/y/z.parquet"), "c1/train");
        assert_eq!(r(&configs, &splits, &patterns, "other/z.parquet"), "c1/");
        let q = [pat("file-?.jsonl", "c2", "train")];
        assert_eq!(r(&[], &splits, &q, "file-1.jsonl"), "c2/train");
        assert_eq!(r(&[], &splits, &q, "file-12.jsonl"), "/");
        // ? does not match '/', * does not cross '/'; ** crosses '/' but not a line terminator
        // (Java regex `.` without DOTALL, as in the replaced Kotlin code).
        let star = [pat("a*b", "c", "s1")];
        assert_eq!(resolve(&[], &[], &star, "axxb").1, "s1");
        assert_eq!(resolve(&[], &[], &star, "ax/xb"), ("".to_string(), "".to_string()));
        let any = [pat("a**b", "c", "s1")];
        assert_eq!(resolve(&[], &[], &any, "a/x/b").1, "s1");
        assert_eq!(resolve(&[], &[], &any, "a\nb").1, "");
        assert_eq!(resolve(&[], &[], &any, "a\u{2028}b").1, "");
        // `*` ([^/]*) does match a newline; `***` is `.*` then `[^/]*`.
        let seg = [pat("*", "c", "s1")];
        assert_eq!(resolve(&[], &[], &seg, "a\nb").1, "s1");
        let three = [pat("a***", "c", "s1")];
        assert_eq!(resolve(&[], &[], &three, "a/x").1, "s1");
        assert_eq!(resolve(&[], &[], &three, "a\n").1, "s1");
        // Regex metacharacters are literal characters.
        let meta = [pat("data/[x]+(y){2}.parquet", "c", "s1")];
        assert_eq!(resolve(&[], &[], &meta, "data/[x]+(y){2}.parquet").1, "s1");
        assert_eq!(resolve(&[], &[], &meta, "data/x+y.parquet").1, "");
        // A tie in literal characters (4 each) keeps the earlier pattern.
        let tie = [pat("*.csv", "first", "s1"), pat("?*.csv", "second", "s2")];
        assert_eq!(r(&[], &[], &tie, "a.csv"), "first/s1");
        // Patterns without a path or without a config are ignored.
        let ignored = [pat("", "empty-path", "s1"), pat("data/*", "", "s1"), pat("data/*", "ok", "s1")];
        assert_eq!(r(&[], &[], &ignored, "data/a.parquet"), "ok/s1");
        // Leading and trailing slashes are trimmed before matching.
        assert_eq!(r(&[], &[], &tie, "///a.csv///"), "first/s1");
        // The longest served split name wins; a split name matches with '-', '.' or '_'.
        let splits = v(&["train", "train-long"]);
        let long = [pat("x/*", "c", "")];
        assert_eq!(r(&[], &splits, &long, "x/train-long-00000.parquet"), "c/train-long");
        assert_eq!(r(&[], &splits, &long, "x/train-long_000.parquet"), "c/train-long");
        assert_eq!(r(&[], &splits, &long, "x/train.jsonl"), "c/train");
        assert_eq!(r(&[], &splits, &long, "x/test.csv"), "c/");
        // The last config folder wins; the single-config rule applies only to exactly one config.
        let cs = v(&["a", "b"]);
        assert_eq!(r(&cs, &[], &[], "a/b/train.csv"), "b/");
    }

    #[test]
    fn data_names_labels_tags_and_fixed_fields() {
        for (base, want) in [
            ("train.csv", true),
            ("data.json.gz", true),
            ("part-00000.parquet.zst", true),
            ("data.tsv.gz", true),
            ("archive.tar.gz", false),
            ("train.py", false),
            ("README.md", false),
            ("LICENSE", false),
            (".gitignore", false),
            ("config.yaml", false),
            // Case-insensitive extension and compression suffix.
            ("TRAIN.CSV", true),
            ("DATA.JSON.GZ", true),
            ("PART-00000.PARQUET.ZST", true),
            // One compression suffix only; a known extension needs a name before the dot.
            ("data.json.gz.gz", false),
            ("file.gz", false),
            (".csv", false),
            ("data.csv.bz2", true),
            ("data.csv.xz", true),
            ("a.ndjson", true),
            ("a.jsonlines", true),
            ("a.arrow", true),
            ("a.xml", true),
            ("a.parquet.zip", true),
            ("a.parquet.tar", true),
            ("", false),
            ("data.", false),
        ] {
            assert_eq!(is_data_name(base), want, "base {}", base);
        }

        assert_eq!(label("", ""), "config/split unknown");
        assert_eq!(label("default", "test"), "default/test");
        assert_eq!(label("default", ""), "default/?");
        assert_eq!(label("", "train"), "?/train");
        assert_eq!(tag("", ""), "");
        assert_eq!(tag("default", "test"), "  · default/test");
        assert_eq!(tag("default", ""), "  · default/?");

        // Normalized lists cross as flat fields: [config count, configs…, split count, splits…].
        assert_eq!(
            fixed_fields(&v(&["", "a", "a", "b", ""]), &v(&["train", "", "train", "test"])),
            v(&["2", "a", "b", "2", "train", "test"])
        );
        assert_eq!(fixed_fields(&[], &[]), v(&["0", "0"]));
        assert_eq!(fixed_fields(&v(&["x"]), &[]), v(&["1", "x", "0"]));

        // Flat patterns: three fields each; a short tail gives "" to the missing parts.
        assert_eq!(
            patterns_from_fields(&v(&["p1", "c1", "s1", "p2", "c2", "s2"])),
            vec![pat("p1", "c1", "s1"), pat("p2", "c2", "s2")]
        );
        assert_eq!(
            patterns_from_fields(&v(&["p1", "c1", "s1", "p2"])),
            vec![pat("p1", "c1", "s1"), pat("p2", "", "")]
        );
        assert_eq!(patterns_from_fields(&[]), vec![]);
    }
}
