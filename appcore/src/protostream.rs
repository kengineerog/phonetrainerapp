//! Stream-choice rules and refusal texts of the automatic prototype (Rust migration step 4k,
//! v1.49.13).
//!
//! Replaces the stream rules and texts of `PrototypeFormat` (`PrototypeFormat.kt`): the
//! smallest token count that fills a budget, the choice of the token stream for a fresh or a
//! continued run, the skipped-unreadable list and its note, the checkpoint-stream test, the
//! offset, short-stream, stream-mismatch and unreadable-stream error texts, and the Continue
//! hint. The KDoc of the replaced Kotlin functions was the specification; the function docs
//! below state each rule once.
//!
//! The grouped counts (`%,d`) come from `protoformat::group_long` (one owner for the decimal
//! grouping). The fingerprint cut of the mismatch text is Kotlin `String.take(12)` on the
//! SHA-256 hex text (`hf::take_utf16`); the text is ASCII hex in practice.
//!
//! There are no Android or JNI types here.

use crate::hf::{take_utf16, trim_kotlin};
use crate::protoformat::group_long;

/// Smallest token count that can fill a budget of `chunks` chunks with `chunk_tokens` tokens
/// each: `(chunks - 1) * chunk_tokens + 2`. A value of 1 or less for `chunks` gives 2. The
/// product is computed in 64 bits, so any `i32` pair is safe.
pub fn min_stream_tokens(chunks: i32, chunk_tokens: i32) -> i64 {
    (chunks as i64 - 1).max(0) * chunk_tokens as i64 + 2
}

/// Index of the first (newest) stream with at least `need` tokens; -1 when none fits or the
/// list is empty. Since v1.48.0 -1 means "no fit": the caller falls back to a raw file (or
/// reuses the newest stream for the short-stream refusal).
pub fn pick_stream(tokens: &[i64], need: i64) -> i32 {
    match tokens.iter().position(|&t| t >= need) {
        Some(i) => i as i32,
        None => -1,
    }
}

/// Index of the first stream that is readable and has at least `need` tokens; -1 when none
/// qualifies or the lists differ in length. A readable stream that is too short and a stream
/// that cannot be opened are both skipped.
pub fn pick_readable_stream(tokens: &[i64], readable: &[bool], need: i64) -> i32 {
    if tokens.len() != readable.len() {
        return -1;
    }
    match tokens.iter().zip(readable).position(|(&t, &r)| r && t >= need) {
        Some(i) => i as i32,
        None => -1,
    }
}

/// True when a stream candidate is the stream recorded by a checkpoint: the same SHA-256 when
/// the checkpoint records one (the same bytes, also under another name), else the same name
/// when the checkpoint has no SHA-256; false when the checkpoint has neither.
pub fn is_checkpoint_stream(cand_sha: &str, cand_name: &str, saved_sha: &str, saved_name: &str) -> bool {
    if !saved_sha.is_empty() {
        cand_sha == saved_sha
    } else if !saved_name.is_empty() {
        cand_name == saved_name
    } else {
        false
    }
}

/// Index of the token stream a continued run must take when the checkpoint records a stream:
/// the first candidate that is the recorded stream (`is_checkpoint_stream`). When none has the
/// recorded SHA-256, a candidate with the recorded name whose SHA-256 is empty (it cannot be
/// read) is the checkpoint's own stream; with only a recorded name the first candidate with
/// that name wins. -1 when no candidate is the recorded stream or the lists differ in length.
pub fn saved_stream_index(names: &[String], shas: &[String], saved_sha: &str, saved_name: &str) -> i32 {
    if names.len() != shas.len() {
        return -1;
    }
    if let Some(i) = names.iter().zip(shas).position(|(n, s)| is_checkpoint_stream(s, n, saved_sha, saved_name)) {
        return i as i32;
    }
    if !saved_sha.is_empty() {
        if let Some(i) = names.iter().zip(shas).position(|(n, s)| s.is_empty() && n == saved_name) {
            return i as i32;
        }
    }
    -1
}

/// Indices before `chosen` (all candidates when `chosen` is negative) of the candidates that
/// are not readable and would have filled the budget (`need` tokens or more); an empty list
/// when the lists differ in length. A readable stream that is too short is not listed.
pub fn skipped_unreadable(tokens: &[i64], readable: &[bool], need: i64, chosen: i32) -> Vec<i32> {
    if tokens.len() != readable.len() {
        return Vec::new();
    }
    let end = if chosen >= 0 {
        (chosen as usize).min(tokens.len())
    } else {
        tokens.len()
    };
    let mut out = Vec::new();
    for i in 0..end {
        if !readable[i] && tokens[i] >= need {
            out.push(i as i32);
        }
    }
    out
}

/// Run-card data-line suffix for streams skipped because they cannot be read: "" when none,
/// else `" · skipped unreadable: "` and the names joined with `", "`.
pub fn skipped_unreadable_note(names: &[String]) -> String {
    if names.is_empty() {
        String::new()
    } else {
        format!(" · skipped unreadable: {}", names.join(", "))
    }
}

/// Error text when a continued run cannot start at the stream token index `processed_tokens`
/// because the token stream ends there or earlier; "" when the offset is usable or the stream
/// length is unknown (0).
pub fn offset_error(checkpoint: &str, processed_tokens: i64, stream_tokens: i64, stream_name: &str) -> String {
    if stream_tokens <= 0 || processed_tokens < stream_tokens {
        return String::new();
    }
    format!(
        "The checkpoint {} has processed {} tokens, but the token stream {} has only {} tokens. \
         Pick another checkpoint or token stream, or use fresh weights.",
        checkpoint,
        group_long(processed_tokens),
        stream_name,
        group_long(stream_tokens)
    )
}

/// Error text when a token stream is too short for the budget from `start_token` on; "" when
/// the stream length, chunk count or chunk size is unknown (0 or less) or the budget fits.
/// The remaining count is clamped at 0 and the subtraction wraps like Kotlin `Long` math.
pub fn short_stream_error(
    stream_name: &str,
    start_token: i64,
    stream_tokens: i64,
    budget_chunks: i32,
    chunk_tokens: i32,
) -> String {
    if stream_tokens <= 0 || budget_chunks <= 0 || chunk_tokens <= 0 {
        return String::new();
    }
    let min_tokens = min_stream_tokens(budget_chunks, chunk_tokens);
    let remaining = stream_tokens.wrapping_sub(start_token);
    if remaining >= min_tokens {
        return String::new();
    }
    format!(
        "The token stream {} has only {} tokens left from token {}; the {}-chunk budget needs at \
         least {} tokens. Pick another token stream or checkpoint, or use a larger dataset.",
        stream_name,
        group_long(remaining.max(0)),
        group_long(start_token),
        budget_chunks,
        group_long(min_tokens)
    )
}

/// Error text when a continued run would train on a token stream that is not the stream the
/// checkpoint trained on; "" when the SHA-256 values match (the same bytes, also under another
/// name) or either side is unknown (empty SHA-256). The fingerprints are the first 12 chars of
/// each SHA-256.
pub fn stream_mismatch_error(
    checkpoint: &str,
    saved_stream: &str,
    saved_sha: &str,
    stream_name: &str,
    stream_sha: &str,
) -> String {
    if saved_sha.is_empty() || stream_sha.is_empty() || saved_sha == stream_sha {
        return String::new();
    }
    format!(
        "The checkpoint {} was trained on the token stream {} (fingerprint {}…); the selected token \
         stream {} is a different stream (fingerprint {}…). Its processed-token count belongs to the \
         stream it trained on. Pick another checkpoint or use fresh weights.",
        checkpoint,
        saved_stream,
        take_utf16(saved_sha, 12),
        stream_name,
        take_utf16(stream_sha, 12)
    )
}

/// Error text when the selected token stream cannot be read: the name is trimmed with Kotlin
/// `String.trim()`; a blank name gives "The selected token stream".
pub fn unreadable_stream_error(stream_name: &str) -> String {
    let n = trim_kotlin(stream_name);
    let prefix = if n.is_empty() {
        "The selected token stream".to_string()
    } else {
        format!("The token stream {}", n)
    };
    format!(
        "{} cannot be read (no read permission, or the file or document is missing). \
         The run cannot train on it: restore read access, tokenize the file again, or pick another stream.",
        prefix
    )
}

/// Hint under the Dashboard start-mode spinners. `load_name` is the checkpoint Continue will
/// load and `processed_tokens` its processed-token count (`None` when its summary has none);
/// `chosen` names it the chosen checkpoint, else the latest valid checkpoint. The hint names
/// the start token and says that a stream too short from there is refused before training;
/// when `stream_recorded` is true it also says that a different stream is refused.
pub fn continue_hint(load_name: &str, processed_tokens: Option<i64>, chosen: bool, stream_recorded: bool) -> String {
    let which = if chosen { "chosen checkpoint" } else { "latest valid checkpoint" };
    let n = processed_tokens.map(group_long);
    let count = match &n {
        Some(n) => format!("{} tokens trained", n),
        None => "trained token count unknown".to_string(),
    };
    let start = match &n {
        Some(n) => format!("from token {}", n),
        None => "from the checkpoint's processed-token count".to_string(),
    };
    let different = if stream_recorded {
        ", or is not the stream the checkpoint trained on,"
    } else {
        ""
    };
    format!(
        "Fresh: reset the session to the same deterministic weights before training. Continue ({}): \
         load {} ({}) first, then train the selected budget on the next part of the token stream, {}. \
         A stream that cannot fill the budget from there{} is refused before training.",
        which, load_name, count, start, different
    )
}

#[cfg(test)]
mod tests {
    use super::*;

    fn v(items: &[&str]) -> Vec<String> {
        items.iter().map(|s| s.to_string()).collect()
    }

    #[test]
    fn min_stream_tokens_and_pick_stream_follow_the_budget_rule() {
        assert_eq!(min_stream_tokens(1, 16), 2);
        assert_eq!(min_stream_tokens(32, 16), 498);
        assert_eq!(min_stream_tokens(128, 16), 2034);
        assert_eq!(min_stream_tokens(136, 16), 2162);
        assert_eq!(min_stream_tokens(4096, 16), 65522);
        assert_eq!(min_stream_tokens(0, 16), 2);
        assert_eq!(min_stream_tokens(16, 16), 242);
        assert_eq!(min_stream_tokens(i32::MIN, 16), 2);
        assert_eq!(min_stream_tokens(i32::MAX, 16), 34359738338);
        assert_eq!(min_stream_tokens(2, i32::MIN), -2147483646);
        // The newest stream that fits wins; -1 when none fits or the list is empty.
        assert_eq!(pick_stream(&[480812, 86], 2162), 0);
        assert_eq!(pick_stream(&[86, 480812], 2162), 1);
        assert_eq!(pick_stream(&[86, 2033, 480812], 2034), 2);
        assert_eq!(pick_stream(&[498], 498), 0);
        assert_eq!(pick_stream(&[86, 60], 2162), -1);
        assert_eq!(pick_stream(&[86], 242), -1);
        assert_eq!(pick_stream(&[86, 480812], 242), 1);
        assert_eq!(pick_stream(&[], 498), -1);
    }

    #[test]
    fn readable_and_saved_stream_choice_rules() {
        assert_eq!(pick_readable_stream(&[480812, 86], &[true, true], 2162), 0);
        assert_eq!(pick_readable_stream(&[480812, 2033], &[false, true], 2000), 1);
        assert_eq!(pick_readable_stream(&[3000, 100, 4000], &[false, true, true], 2162), 2);
        assert_eq!(pick_readable_stream(&[480812, 2033], &[false, false], 2000), -1);
        assert_eq!(pick_readable_stream(&[100, 498], &[true, true], 2162), -1);
        assert_eq!(pick_readable_stream(&[498], &[true], 498), 0);
        assert_eq!(pick_readable_stream(&[498], &[], 498), -1);
        assert_eq!(pick_readable_stream(&[], &[], 498), -1);

        let sha = "69afe6f26e40aaaa";
        let names = v(&["a.tokens", "b.tokens"]);
        let shas = v(&[sha, ""]);
        assert_eq!(saved_stream_index(&names, &shas, sha, "a.tokens"), 0);
        assert_eq!(saved_stream_index(&v(&["zz.tokens", "auto.tokens"]), &v(&["", sha]), sha, "auto.tokens"), 1);
        assert_eq!(saved_stream_index(&v(&["none.tokens", "moved.tokens"]), &v(&["other", sha]), sha, "none.tokens"), 1);
        assert_eq!(saved_stream_index(&v(&["zz.tokens", "auto.tokens"]), &v(&["", "other"]), sha, "zz.tokens"), 0);
        assert_eq!(saved_stream_index(&v(&["zz.tokens", "moved.tokens"]), &v(&["", sha]), sha, "zz.tokens"), 1);
        assert_eq!(saved_stream_index(&v(&["zz.tokens", "auto.tokens"]), &v(&["other", "more"]), sha, "zz.tokens"), -1);
        assert_eq!(saved_stream_index(&v(&["a.tokens", "n.tokens"]), &v(&["", ""]), "", "n.tokens"), 1);
        assert_eq!(saved_stream_index(&v(&["a.tokens"]), &[], sha, "a.tokens"), -1);
        assert_eq!(saved_stream_index(&[], &[], sha, "a.tokens"), -1);

        // The checkpoint-stream test: recorded SHA-256 wins, else the recorded name, else false.
        assert!(is_checkpoint_stream(sha, "input.txt_32010.tokens", sha, "input.txt_32010.tokens"));
        assert!(is_checkpoint_stream(sha, "renamed.tokens", sha, "input.txt_32010.tokens"));
        assert!(!is_checkpoint_stream("other", "input.txt_32010.tokens", sha, "input.txt_32010.tokens"));
        assert!(!is_checkpoint_stream("", "input.txt_32010.tokens", sha, "input.txt_32010.tokens"));
        assert!(is_checkpoint_stream("anything", "input.txt_32010.tokens", "", "input.txt_32010.tokens"));
        assert!(is_checkpoint_stream("", "input.txt_32010.tokens", "", "input.txt_32010.tokens"));
        assert!(!is_checkpoint_stream("anything", "other.tokens", "", "input.txt_32010.tokens"));
        assert!(!is_checkpoint_stream(sha, "input.txt_32010.tokens", "", ""));
        assert!(!is_checkpoint_stream("", "", "", ""));
    }

    #[test]
    fn skipped_unreadable_indices_and_note() {
        assert_eq!(skipped_unreadable(&[3000, 100, 4000], &[false, true, true], 2162, 2), vec![0]);
        assert_eq!(skipped_unreadable(&[3000, 4000], &[true, true], 2162, 0), Vec::<i32>::new());
        assert_eq!(skipped_unreadable(&[3000, 4000], &[false, false], 2162, -1), vec![0, 1]);
        assert_eq!(skipped_unreadable(&[3000, 100, 50], &[false, true, false], 2162, -1), vec![0]);
        assert_eq!(skipped_unreadable(&[3000, 4000, 5000], &[false, false, false], 2162, 1), vec![0]);
        assert_eq!(skipped_unreadable(&[3000, 4000], &[false, false], 2162, 99), vec![0, 1]);
        assert_eq!(skipped_unreadable(&[3000], &[], 2162, -1), Vec::<i32>::new());
        assert_eq!(skipped_unreadable_note(&[]), "");
        assert_eq!(skipped_unreadable_note(&v(&["a.tokens", "b.tokens"])), " · skipped unreadable: a.tokens, b.tokens");
    }

    #[test]
    fn offset_short_and_mismatch_error_texts() {
        // offset_error: no text for a usable offset or an unknown stream length.
        assert_eq!(offset_error("proto_a", 512, 480812, "auto.tokens"), "");
        assert_eq!(offset_error("proto_a", 512, 0, "auto.tokens"), "");
        assert_eq!(offset_error("proto_a", 511, 512, "auto.tokens"), "");
        assert_eq!(offset_error("proto_a", 512, 512, "auto.tokens"),
            "The checkpoint proto_a has processed 512 tokens, but the token stream auto.tokens has only 512 tokens. Pick another checkpoint or token stream, or use fresh weights.");
        assert_eq!(offset_error("proto_b", 1234567, 1024, "big.tokens"),
            "The checkpoint proto_b has processed 1,234,567 tokens, but the token stream big.tokens has only 1,024 tokens. Pick another checkpoint or token stream, or use fresh weights.");

        // short_stream_error: unknown inputs or a fitting budget give no text.
        assert_eq!(short_stream_error("s.tokens", 0, 0, 32, 16), "");
        assert_eq!(short_stream_error("s.tokens", 0, 480812, 0, 16), "");
        assert_eq!(short_stream_error("s.tokens", 0, 480812, 32, 0), "");
        assert_eq!(short_stream_error("s.tokens", 512, 480812, 32, 16), "");
        assert_eq!(short_stream_error("s.tokens", 512, 512 + 498, 32, 16), "");
        assert_eq!(short_stream_error("s.tokens", 512, 512 + 497, 32, 16),
            "The token stream s.tokens has only 497 tokens left from token 512; the 32-chunk budget needs at least 498 tokens. Pick another token stream or checkpoint, or use a larger dataset.");
        assert_eq!(short_stream_error("s.tokens", 5000, 1024, 32, 16),
            "The token stream s.tokens has only 0 tokens left from token 5,000; the 32-chunk budget needs at least 498 tokens. Pick another token stream or checkpoint, or use a larger dataset.");
        assert_eq!(short_stream_error("s.tokens", -10, 5, 32, 16),
            "The token stream s.tokens has only 15 tokens left from token -10; the 32-chunk budget needs at least 498 tokens. Pick another token stream or checkpoint, or use a larger dataset.");
        assert_eq!(short_stream_error("s.tokens", 9223372036854775807, 10, 2, 16),
            "The token stream s.tokens has only 0 tokens left from token 9,223,372,036,854,775,807; the 2-chunk budget needs at least 18 tokens. Pick another token stream or checkpoint, or use a larger dataset.");

        // stream_mismatch_error: unknown or equal fingerprints give no text.
        let sha_a = "a".repeat(64);
        let sha_b = "b".repeat(64);
        assert_eq!(stream_mismatch_error("proto_a", "small.tokens", &sha_a, "small.tokens", &sha_a), "");
        assert_eq!(stream_mismatch_error("proto_a", "small.tokens", &sha_a, "copy.tokens", &sha_a), "");
        assert_eq!(stream_mismatch_error("proto_a", "", "", "small.tokens", &sha_a), "");
        assert_eq!(stream_mismatch_error("proto_a", "small.tokens", &sha_a, "big.tokens", ""), "");
        assert_eq!(stream_mismatch_error("proto_a", "small.tokens", &sha_a, "big.tokens", &sha_b),
            "The checkpoint proto_a was trained on the token stream small.tokens (fingerprint aaaaaaaaaaaa…); the selected token stream big.tokens is a different stream (fingerprint bbbbbbbbbbbb…). Its processed-token count belongs to the stream it trained on. Pick another checkpoint or use fresh weights.");
        assert_eq!(stream_mismatch_error("p", "one.tokens", "short", "two.tokens", "other"),
            "The checkpoint p was trained on the token stream one.tokens (fingerprint short…); the selected token stream two.tokens is a different stream (fingerprint other…). Its processed-token count belongs to the stream it trained on. Pick another checkpoint or use fresh weights.");
    }

    #[test]
    fn unreadable_error_and_continue_hint_texts() {
        let m = unreadable_stream_error("auto_1227_050340.tokens");
        assert!(m.starts_with("The token stream auto_1227_050340.tokens cannot be read (no read permission, or the file or document is missing)."));
        assert!(m.ends_with("The run cannot train on it: restore read access, tokenize the file again, or pick another stream."));
        assert!(unreadable_stream_error("  ").starts_with("The selected token stream cannot be read"));
        assert!(unreadable_stream_error("").starts_with("The selected token stream cannot be read"));
        assert!(unreadable_stream_error(" a.tokens ").starts_with("The token stream a.tokens cannot be read"));
        assert!(unreadable_stream_error("\u{A0}b.tokens\t").starts_with("The token stream b.tokens cannot be read"));

        let head = "Fresh: reset the session to the same deterministic weights before training. ";
        assert_eq!(
            continue_hint("proto_1225_144823", Some(1024), true, true),
            format!("{}Continue (chosen checkpoint): load proto_1225_144823 (1,024 tokens trained) first, then train the selected budget on the next part of the token stream, from token 1,024. A stream that cannot fill the budget from there, or is not the stream the checkpoint trained on, is refused before training.", head)
        );
        assert_eq!(
            continue_hint("run_x", None, false, true),
            format!("{}Continue (latest valid checkpoint): load run_x (trained token count unknown) first, then train the selected budget on the next part of the token stream, from the checkpoint's processed-token count. A stream that cannot fill the budget from there, or is not the stream the checkpoint trained on, is refused before training.", head)
        );
        assert_eq!(
            continue_hint("proto_a", Some(0), false, true),
            format!("{}Continue (latest valid checkpoint): load proto_a (0 tokens trained) first, then train the selected budget on the next part of the token stream, from token 0. A stream that cannot fill the budget from there, or is not the stream the checkpoint trained on, is refused before training.", head)
        );
        assert_eq!(
            continue_hint("proto_b", Some(8192), true, false),
            format!("{}Continue (chosen checkpoint): load proto_b (8,192 tokens trained) first, then train the selected budget on the next part of the token stream, from token 8,192. A stream that cannot fill the budget from there is refused before training.", head)
        );
        assert!(continue_hint("run_x", None, false, false).ends_with(
            "from the checkpoint's processed-token count. A stream that cannot fill the budget from there is refused before training."));
        assert!(!continue_hint("proto_1225_144823", Some(1024), true, false).contains("trained on"));
    }
}
