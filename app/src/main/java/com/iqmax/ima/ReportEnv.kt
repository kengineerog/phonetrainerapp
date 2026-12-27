package com.iqmax.ima

import android.content.Context

/**
 * App and device text shared by the plain-text reports ([PrototypeReport] and
 * [ExperimentReport]): one owner for the `app:` and `device:` header values, so both reports
 * name the build and the device the same way. Android classes only; the report rules are
 * host-tested separately (`ExperimentReportTest`, `PrototypeTextTest`).
 */
object ReportEnv {
    /** `<versionName> (versionCode <n>) · package <pkg>`; `?` and `-1` when the package info is not readable. */
    fun app(ctx: Context): String {
        val pi = runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0) }.getOrNull()
        return (pi?.versionName ?: "?") + " (versionCode " + (pi?.longVersionCode ?: -1) +
            ") · package " + ctx.packageName
    }

    /**
     * `<manufacturer> <model> · Android <release> (API <sdk>) · <ABI>+<ABI>`; repeated maker/model
     * words collapse and an empty maker and model read `unknown`.
     */
    fun device(): String {
        val device = listOf(android.os.Build.MANUFACTURER, android.os.Build.MODEL)
            .map { it.trim() }.filter { it.isNotEmpty() }.distinct().joinToString(" ")
        return device.ifEmpty { "unknown" } + " · Android " + android.os.Build.VERSION.RELEASE +
            " (API " + android.os.Build.VERSION.SDK_INT + ") · " + android.os.Build.SUPPORTED_ABIS.joinToString("+")
    }
}
