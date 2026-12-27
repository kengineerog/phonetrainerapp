//! Spinner index after a list rebuild or a Rescan (Rust migration step 4d, v1.44.0).
//!
//! Replaces the Kotlin `restoreIndex` (`RestoreIndex.kt`, v1.29.1). Rule, given the item keys in
//! list order, the stored key and the previous position:
//! 1. An empty list gives 0.
//! 2. The first item whose key equals the stored key wins (a `null` stored key never matches).
//! 3. Otherwise the previous position, clamped to `0..=len-1` (a rebuilt list passes 0, so an
//!    unknown or deleted key then selects the first item; a Rescan keeps its position).
//!
//! Only the rule lives here; the Kotlin wrapper maps the items to their keys (the file pickers
//! use the file path, the Experiment picker `tokenKey`) and calls the core once per rebuild.
//! There are no Android or JNI types here.

/// Index of the item to select: see the module rules. `prev_pos` is the Kotlin `Int` widened to
/// `i64`, so every value clamps into the list.
pub fn restore_index(keys: &[String], prev_key: Option<&str>, prev_pos: i64) -> usize {
    if keys.is_empty() {
        return 0;
    }
    if let Some(k) = prev_key {
        if let Some(i) = keys.iter().position(|x| x == k) {
            return i;
        }
    }
    prev_pos.clamp(0, keys.len() as i64 - 1) as usize
}

#[cfg(test)]
mod tests {
    use super::*;

    fn v(items: &[&str]) -> Vec<String> {
        items.iter().map(|s| s.to_string()).collect()
    }

    #[test]
    fn stored_key_wins_else_previous_position_clamped() {
        let keys = v(&["a.tokens", "b.tokens", "c.tokens"]);
        assert_eq!(restore_index(&keys, Some("c.tokens"), 0), 2); // first item shown, saved key c
        assert_eq!(restore_index(&keys, Some("b.tokens"), 2), 1); // the saved key wins over the position
        assert_eq!(restore_index(&keys, Some("a.tokens"), 6), 0);
        // Deleted or unknown key: the previous position, clamped (a rebuild passes 0).
        assert_eq!(restore_index(&keys, Some("gone.tokens"), 1), 1);
        assert_eq!(restore_index(&keys, Some("gone.tokens"), 9), 2);
        assert_eq!(restore_index(&keys, Some("gone.tokens"), -5), 0);
        assert_eq!(restore_index(&keys, Some("gone.tokens"), 0), 0);
        assert_eq!(restore_index(&keys, None, 0), 0);
        assert_eq!(restore_index(&keys, None, 2), 2);
        // A shorter list clamps both the fallback and a key match's position is the new match.
        let short = v(&["x.tokens", "b.tokens"]);
        assert_eq!(restore_index(&short, Some("b.tokens"), 0), 1);
        assert_eq!(restore_index(&short, Some("c.tokens"), 5), 1);
    }

    #[test]
    fn duplicates_empty_and_unicode_keys() {
        // Duplicate keys: the first position wins, as with indexOfFirst.
        let d = v(&["x", "b", "b", "c"]);
        assert_eq!(restore_index(&d, Some("b"), 0), 1);
        assert_eq!(restore_index(&d, Some("x"), 3), 0);
        // An empty stored key matches an empty key; a null stored key never searches.
        let e = v(&["", "a"]);
        assert_eq!(restore_index(&e, Some(""), 1), 0);
        assert_eq!(restore_index(&e, None, 1), 1);
        // Keys compare exactly: case, Unicode and digit text.
        let u = v(&["café", "😀", "数据", "01", "1"]);
        assert_eq!(restore_index(&u, Some("😀"), 0), 1);
        assert_eq!(restore_index(&u, Some("CAFÉ"), 2), 2);
        assert_eq!(restore_index(&u, Some("1"), 0), 4);
        assert_eq!(restore_index(&u, Some("01"), 4), 3);
    }

    #[test]
    fn extreme_positions_and_empty_list() {
        assert_eq!(restore_index(&[], Some("a"), 3), 0);
        assert_eq!(restore_index(&[], None, 0), 0);
        let one = v(&["only"]);
        assert_eq!(restore_index(&one, Some("gone"), 5), 0);
        assert_eq!(restore_index(&one, Some("only"), 5), 0);
        let keys = v(&["a.tokens", "b.tokens", "c.tokens"]);
        assert_eq!(restore_index(&keys, Some("gone"), i64::MAX), 2);
        assert_eq!(restore_index(&keys, Some("gone"), i64::MIN), 0);
        let many: Vec<String> = (0..120).map(|i| format!("file-{:03}.tokens", i)).collect();
        assert_eq!(restore_index(&many, Some("file-119.tokens"), 0), 119);
        assert_eq!(restore_index(&many, Some("file-999.tokens"), 500), 119);
    }
}
