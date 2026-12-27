//! Update version compare and Datasets network-error text (Rust migration step 4g, v1.49.6).
//!
//! Replaces the Kotlin `Updates.isNewer` version comparison (`Update.kt`, v1.0) and the message
//! selection of `NetError.text` (`NetError.kt`, v1.31.2). Only the rules live here; the Kotlin
//! side classifies the Java exception type and passes a kind number. There are no Android or
//! JNI types here.
//!
//! `version_newer(remote, local)` is true when release version `remote` is newer than installed
//! version `local`:
//! 1. Trim leading and trailing whitespace (NBSP is kept, like Java `String.trim`).
//! 2. Drop one leading `v` and then one leading `V`.
//! 3. Cut the text at the first `-` (pre-release part), then at the first `+` (build metadata).
//! 4. Split at `.`; every part is a 32-bit decimal number (`i32`), a non-numeric or empty part
//!    counts as 0 (the Kotlin `toIntOrNull() ?: 0` rule, so a value above `Int.MAX_VALUE` is 0).
//! 5. Compare part by part over the longer list, a missing part counts as 0; the first differing
//!    part decides. Equal numbers give false.
//!
//! `net_error(kind, message)` returns `NET_ERROR_TEXT` for the kinds 1 (unknown host), 2 (socket
//! error: connection refused, no route) and 3 (socket timeout); every other kind keeps `message`
//! (the exception's own text), so a local file error is not reported as a network error.

/// Shown when a Datasets request did not reach the server: no connection, DNS failure or timeout.
pub const NET_ERROR_TEXT: &str = "network unavailable (no connection or timeout)";

/// Numeric dot parts of a version text: see the module rules, steps 1 to 4.
fn version_parts(s: &str) -> Vec<i32> {
    let t = s.trim_matches(|c: char| c.is_whitespace() && c != '\u{00A0}');
    let t = t.strip_prefix('v').unwrap_or(t);
    let t = t.strip_prefix('V').unwrap_or(t);
    let t = t.split('-').next().unwrap_or("");
    let t = t.split('+').next().unwrap_or("");
    t.split('.').map(|p| p.parse::<i32>().unwrap_or(0)).collect()
}

/// True when release version `remote` is newer than installed version `local`: see the module rules.
pub fn version_newer(remote: &str, local: &str) -> bool {
    let a = version_parts(remote);
    let b = version_parts(local);
    let n = a.len().max(b.len());
    for i in 0..n {
        let x = *a.get(i).unwrap_or(&0);
        let y = *b.get(i).unwrap_or(&0);
        if x != y {
            return x > y;
        }
    }
    false
}

/// Message to show for a failed Datasets request: [`NET_ERROR_TEXT`] for the network kinds 1, 2
/// and 3, else `message`: see the module rules.
pub fn net_error(kind: i32, message: &str) -> String {
    match kind {
        1 | 2 | 3 => NET_ERROR_TEXT.to_string(),
        _ => message.to_string(),
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn newer_release_wins_part_by_part() {
        assert!(version_newer("v1.49.6", "1.49.5"));
        assert!(!version_newer("v1.49.5", "1.49.5")); // equal is not newer
        assert!(!version_newer("v1.49.5", "v1.49.6"));
        assert!(version_newer("1.50.0", "1.49.9"));
        assert!(version_newer("v2.0", "v1.9.9"));
        assert!(version_newer("v1.49.10", "v1.49.9")); // numbers compare, not text
        assert!(!version_newer("v1.49.9", "v1.49.10"));
    }

    #[test]
    fn missing_or_non_numeric_parts_count_as_zero() {
        assert!(!version_newer("1.49", "1.49.0")); // a missing part is 0, so 1.49 equals 1.49.0
        assert!(!version_newer("1.49.0", "1.49"));
        assert!(version_newer("1.49.0.1", "1.49"));
        assert!(version_newer("1.2.1", "1.2.x"));
        assert!(!version_newer("1.2.x", "1.2.0"));
        assert!(!version_newer("1.2.x", "1.2.1"));
        assert!(version_newer("1.2.3", ""));
        assert!(!version_newer("", ""));
        assert!(!version_newer("", "0.0.0"));
        assert!(!version_newer("2147483648.1", "1.0")); // above Int.MAX_VALUE: part 0, like toIntOrNull
        assert!(version_newer("2147483647.0", "1.0")); // Int.MAX_VALUE itself still parses
        assert!(!version_newer("1.-1", "1.0")); // text before the '-' is only "1.": parts 1, 0
        assert!(version_newer("1.2.3", "1.2.2.9"));
    }

    #[test]
    fn prefixes_suffixes_and_spaces_are_handled() {
        assert!(version_newer("V2.0", "1.0"));
        assert!(version_newer("vV2.0", "1.0")); // one v, then one V, like removePrefix twice
        assert!(version_newer("  v1.10  ", "1.9")); // trimmed
        assert!(!version_newer("1.49.5-rc1", "1.49.5")); // pre-release text is cut
        assert!(version_newer("1.49.5-rc1", "1.49.4"));
        assert!(!version_newer("1.49.5+build.7", "1.49.5")); // build metadata is cut
        assert!(!version_newer("1.49.5+9", "1.49.5.1")); // "+9" is not a part
        assert!(!version_newer("1.49.5", "1.49.5-rc9"));
        assert!(version_newer("1.50-rc1", "1.49.9+build"));
        assert!(!version_newer("v1.49.5-rc1+build", "1.49.5"));
    }

    #[test]
    fn network_error_kinds_pick_the_text() {
        assert_eq!(NET_ERROR_TEXT, "network unavailable (no connection or timeout)");
        assert_eq!(net_error(1, "Unable to resolve host huggingface.co"), NET_ERROR_TEXT);
        assert_eq!(net_error(2, "Connection refused"), NET_ERROR_TEXT);
        assert_eq!(net_error(3, "timeout"), NET_ERROR_TEXT);
        assert_eq!(net_error(0, "disk full"), "disk full");
        assert_eq!(net_error(4, "HTTP 404"), "HTTP 404");
        assert_eq!(net_error(-1, ""), "");
        assert_eq!(net_error(0, ""), "");
    }
}
