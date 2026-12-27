package com.iqmax.ima

/**
 * True when release version [remote] is newer than installed version [local] (moved out of
 * `Updates.isNewer` in v1.49.6 so host tests can call it; the rule runs in the Rust core,
 * `appcore/src/netupdate.rs`, through `CoreNative.versionNewer`; tested in `UpdateVersionTest`).
 *
 * Rule: trim the text, drop one leading `v` and then one leading `V`, cut at the first `-` and
 * then at the first `+`, split at `.`; every part is a 32-bit decimal number (a non-numeric or
 * missing part counts as 0). The first differing part decides; equal numbers give false.
 */
fun versionNewer(remote: String, local: String): Boolean = CoreNative.versionNewer(remote, local)
