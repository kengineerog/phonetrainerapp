package com.iqmax.ima

/**
 * Spinner index to select in a rebuilt list (moved out of Ui.kt in v1.29.1 so host JVM tests can
 * call it; since v1.44.0 the rule runs in the Rust core, `appcore/src/restoreindex.rs`, through
 * `CoreNative.restoreIndex`; tested in RestoreIndexTest through the host library): the item
 * whose key matches [prevKey] if it still exists, else [prevPos] clamped to the list (0 when the
 * list is empty). A rebuilt spinner starts at position 0, so an unknown or deleted key then
 * selects the first item; a Rescan that keeps its previous position selects the same position in
 * the new list.
 */
fun <T> restoreIndex(items: List<T>, key: (T) -> String, prevKey: String?, prevPos: Int): Int {
    if (items.isEmpty()) return 0
    return CoreNative.restoreIndex(Array(items.size) { key(items[it]) }, prevKey, prevPos)
}
