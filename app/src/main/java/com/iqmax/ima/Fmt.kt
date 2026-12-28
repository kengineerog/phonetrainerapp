package com.iqmax.ima

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * US-locale text helpers with no Android types (host-testable): `.` decimals, `,` grouping,
 * ASCII digits and hex on every phone language, for screen, card and report numbers and for
 * generated checkpoint and stream names.
 */

/**
 * Number text with `Locale.US` (`.` decimal point, `,` thousands grouping): the pattern and
 * arguments are those of `String.format`. The one formatter for formatted numbers in
 * `app/src/main` (v1.49.34, one owner since v1.49.39), so a decimal-comma phone does not show
 * `0,00e+00` or `0,0 s` next to the report and the core, and phones with other digits (for
 * example `ar-EG`) keep ASCII digits and hex (`%02x` fingerprints). Stored values are unchanged.
 */
fun fmtUs(pattern: String, vararg args: Any?): String = String.format(Locale.US, pattern, *args)

/**
 * Date/time text with `Locale.US` (ASCII digits), for the generated names `proto_<stamp>`,
 * `auto_<stamp>.tokens`, `manual_<stamp>` and `run_<stamp>` (pattern `MMdd_HHmmss`).
 * `android.text.format.DateFormat.format` and `SimpleDateFormat` without a locale zero-pad with
 * the phone's digits, so Arabic, Persian or Devanagari phones got non-ASCII digits in those
 * names while the report and the history stayed ASCII (fixed in v1.49.40). Same output as the
 * US formatter on every phone, and the same as before on phones with ASCII digits.
 */
fun fmtStamp(pattern: String, ms: Long): String = SimpleDateFormat(pattern, Locale.US).format(Date(ms))
