//! Update version compare and Datasets network-error text (Rust migration step 4g, v1.49.6;
//! the trim rule matches Kotlin `String.trim()` exactly since v1.49.7).
//!
//! Replaces the Kotlin `Updates.isNewer` version comparison (`Update.kt`, v1.0) and the message
//! selection of `NetError.text` (`NetError.kt`, v1.31.2). Only the rules live here; the Kotlin
//! side classifies the Java exception type and passes a kind number. There are no Android or
//! JNI types here.
//!
//! `version_newer(remote, local)` is true when release version `remote` is newer than installed
//! version `local`:
//! 1. Trim leading and trailing whitespace with the Kotlin `String.trim()` rule (`Char.isWhitespace`
//!    = Java `Character.isWhitespace || isSpaceChar`): the 28 characters U+0009–U+000D,
//!    U+001C–U+001F, U+0020, U+00A0, U+1680, U+2000–U+200A, U+2028, U+2029, U+202F, U+205F and
//!    U+3000 (NBSP is trimmed). U+0085, U+180E and U+FEFF are kept, like Kotlin.
//! 2. Drop one leading `v` and then one leading `V`.
//! 3. Cut the text at the first `-` (pre-release part), then at the first `+` (build metadata).
//! 4. Split at `.`; every part is a 32-bit decimal number parsed like Kotlin `String.toIntOrNull()`:
//!    an optional single leading `+` or `-`, then decimal digits (any Unicode `Nd` digit, Arabic-Indic
//!    and fullwidth digits included; a supplementary-plane digit counts as non-numeric because
//!    Kotlin parses UTF-16 chars). A non-numeric or empty part, or a value outside the 32-bit `Int`
//!    range (so a value above `Int.MAX_VALUE` is 0), counts as 0.
//! 5. Compare part by part over the longer list, a missing part counts as 0; the first differing
//!    part decides. Equal numbers give false.
//!
//! `net_error(kind, message)` returns `NET_ERROR_TEXT` for the kinds 1 (unknown host), 2 (socket
//! error: connection refused, no route) and 3 (socket timeout); every other kind keeps `message`
//! (the exception's own text), so a local file error is not reported as a network error.

/// Shown when a Datasets request did not reach the server: no connection, DNS failure or timeout.
pub const NET_ERROR_TEXT: &str = "network unavailable (no connection or timeout)";

/// Kotlin `Char.isWhitespace()`: `Character.isWhitespace(c) || Character.isSpaceChar(c)`, the
/// terminator of `String.trim()` (pinned by the host parity test
/// `trimMatchesKotlinStringTrimForEveryBmpChar`).
fn kotlin_space(c: char) -> bool {
    matches!(c,
        '\u{0009}'..='\u{000D}' | '\u{001C}'..='\u{001F}' | '\u{0020}' | '\u{00A0}' | '\u{1680}'
        | '\u{2000}'..='\u{200A}' | '\u{2028}' | '\u{2029}' | '\u{202F}' | '\u{205F}' | '\u{3000}')
}

/// Nulls of the 36 Unicode `Nd` decimal-digit blocks of the Basic Multilingual Plane (each block is
/// ten consecutive digits 0..9), the digits Java `Character.digit(c, 10)` accepts and Kotlin
/// `toIntOrNull()` parses. Supplementary-plane digits are left out on purpose: a Kotlin string
/// iterates UTF-16 chars, so they never form a part (pinned by
/// `trimMatchesKotlinStringTrimForEveryBmpChar`).
const ND_ZEROS: [u32; 36] = [
    0x0660, 0x06F0, 0x07C0, 0x0966, 0x09E6, 0x0A66, 0x0AE6, 0x0B66, 0x0BE6, 0x0C66, 0x0CE6, 0x0D66,
    0x0DE6, 0x0E50, 0x0ED0, 0x0F20, 0x1040, 0x1090, 0x17E0, 0x1810, 0x1946, 0x19D0, 0x1A80, 0x1A90,
    0x1B50, 0x1BB0, 0x1C40, 0x1C50, 0xA620, 0xA8D0, 0xA900, 0xA9D0, 0xA9F0, 0xAA50, 0xABF0, 0xFF10,
];

/// Decimal digit value of a non-ASCII BMP decimal digit, like Java `Character.digit(c, 10)`.
/// Shared with `protoeval.rs` since v1.49.10 (`ids_from_label` accepts the same digits).
pub(crate) fn nd_digit(c: char) -> Option<u32> {
    let u = c as u32;
    ND_ZEROS.iter().find(|&&z| u >= z && u <= z + 9).map(|&z| u - z)
}

/// One dot part parsed like Kotlin `String.toIntOrNull()`: optional single `+`/`-`, then one or
/// more decimal digits; `None` for anything else or a value outside the 32-bit `Int` range.
fn parse_part(p: &str) -> Option<i32> {
    let mut chars = p.chars();
    let mut c = chars.next()?;
    let mut neg = false;
    if c == '-' || c == '+' {
        neg = c == '-';
        c = chars.next()?;
    }
    let mut value: i64 = 0;
    loop {
        let d = if c.is_ascii_digit() { (c as u32) - ('0' as u32) } else { nd_digit(c)? };
        value = value * 10 + d as i64;
        if value > 2_147_483_648 {
            return None; // out of Int range (and more digits only grow it)
        }
        match chars.next() {
            Some(n) => c = n,
            None => break,
        }
    }
    let signed = if neg { -value } else { value };
    i32::try_from(signed).ok()
}

/// Numeric dot parts of a version text: see the module rules, steps 1 to 4.
fn version_parts(s: &str) -> Vec<i32> {
    let t = s.trim_matches(kotlin_space);
    let t = t.strip_prefix('v').unwrap_or(t);
    let t = t.strip_prefix('V').unwrap_or(t);
    let t = t.split('-').next().unwrap_or("");
    let t = t.split('+').next().unwrap_or("");
    t.split('.').map(|p| parse_part(p).unwrap_or(0)).collect()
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
    fn parts_parse_like_kotlin_to_int_or_null() {
        // Kotlin toIntOrNull() accepts any Unicode decimal (Nd) digit through Character.digit(c, 10).
        assert!(version_newer("\u{0661}0.0", "9.0")); // Arabic-Indic 10 > 9
        assert!(version_newer("\u{FF11}.\u{FF10}", "0.9")); // fullwidth 1.0
        assert!(!version_newer("\u{FF11}.\u{FF10}", "1.0"));
        assert!(version_newer("\u{0968}.0", "1.5")); // Devanagari 2.0
        assert!(version_newer("1.\u{0CED}", "1.5")); // Kannada 7 in the second part
        assert!(!version_newer("\u{1D7CF}.0", "1.0")); // astral digit: two UTF-16 chars in Kotlin, part 0
        assert!(!version_newer("\u{00B2}.0", "1.0")); // superscript two is not a decimal digit
        assert!(version_newer("\u{0661}\u{0662}.0", "11.9")); // 12 > 11
    }

    #[test]
    fn trim_matches_kotlin_string_trim() {
        // Kotlin String.trim() trims Char.isWhitespace() = Character.isWhitespace || isSpaceChar.
        assert!(version_newer("\u{00A0}2.0", "1.5")); // NBSP is trimmed
        assert!(version_newer("2.0\u{00A0}", "1.5"));
        assert!(version_newer("\u{001C}2.0", "1.5")); // U+001C..U+001F are trimmed
        assert!(version_newer("2.0\u{001F}", "1.5"));
        assert!(version_newer("\u{000B}2.0\u{000C}", "1.5")); // VT and FF are trimmed
        assert!(version_newer("\u{2000}\u{2007}\u{202F}\u{3000}2.0\u{2028}\u{205F}", "1.5"));
        assert!(version_newer("\u{00A0}v2.0", "1.5")); // trimmed before the v prefix is dropped
        assert!(!version_newer("\u{0085}2.0", "1.5")); // NEL is kept: part "\u{0085}2" is 0, so 0 < 1
        assert!(!version_newer("\u{180E}2.0", "1.5")); // Mongolian vowel separator is kept
        assert!(!version_newer("\u{FEFF}2.0", "1.5")); // BOM is kept
        assert!(!version_newer("1.6\u{0085}", "1.5")); // kept: last part "6\u{0085}" is 0, so 1.0 < 1.5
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
