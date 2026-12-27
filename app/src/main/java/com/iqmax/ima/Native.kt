package com.iqmax.ima

/** JNI bridge to the C++ IMA binary engine (libima_engine.so). */
object Native {
    init { System.loadLibrary("ima_engine") }

    external fun specJson(): String
    external fun hardwareJson(): String
    external fun telemetryJson(): String
    external fun create(): Long
    external fun destroy(ptr: Long)
    external fun setConfig(ptr: Long, json: String): Boolean
    external fun configJson(ptr: Long): String
    external fun saveCheckpoint(ptr: Long, dir: String, name: String): String
    external fun loadCheckpoint(ptr: Long, dir: String): String
    external fun trainSession(ptr: Long, fd: Int, maxChunks: Int, chunkTokens: Int,
                              checkpointEveryChunks: Int, ckptDir: String, name: String): String
    external fun evaluateFile(ptr: Long, fd: Int, maxChunks: Int, chunkTokens: Int): String
    external fun generate(ptr: Long, prompt: IntArray, maxTokens: Int, scope: Int, boundary: Int, domain: Int, vocabMin: Int, vocabMax: Int, stopAtBoundary: Boolean): String
    external fun layerFlipJson(ptr: Long): String
    external fun metricsJson(ptr: Long): String
    external fun statusJson(ptr: Long): String
    external fun requestPause(ptr: Long, pause: Boolean)
    external fun requestStop(ptr: Long)
    external fun setSchedulerProfile(ptr: Long, p: Int)
    external fun schedulerRefresh(ptr: Long, excludeCore: Int)
    external fun schedulerJson(ptr: Long): String
    external fun benchCpu(ptr: Long, rows: Int, cols: Int, iters: Int): String
}

/** Progress callback for the parallel Rust file encoder: bytes read, text tokens written. */
interface EncodeProgress {
    fun onProgress(read: Long, written: Long)
}

/**
 * Progress callback for the cancellable parallel Rust file encoder (v1.49.15): return `false` from
 * [onProgress] to stop the encode; the encoder then removes its `.tmp` file and returns
 * `{"ok":false,"error":"cancelled"}`.
 */
interface EncodeProgressCancel {
    fun onProgress(read: Long, written: Long): Boolean
}

/** JNI bridge to the Rust tokenizer (libima_tokenizer.so). */
object TokNative {
    init { System.loadLibrary("ima_tokenizer") }

    external fun nativeLoad(path: String): Long
    external fun nativeFree(h: Long)
    external fun nativeInfo(h: Long): String
    external fun nativeEncode(h: Long, text: ByteArray): IntArray
    external fun nativeDecode(h: Long, ids: IntArray): ByteArray
    external fun nativePinThread(cpus: String): Int
    external fun nativeTrainerCreate(inputPath: String, targetVocab: Int, maxBytes: Long): Long
    external fun nativeTrainerStep(h: Long, merges: Int): String
    external fun nativeTrainerFinish(h: Long, outPath: String): String
    external fun nativeTrainerFree(h: Long)
    external fun nativeEncodeFile(inputPath: String, outputPath: String, vocabPath: String, threads: Int, cpus: String,
                                  codeDomain: Boolean, eosEvery: Int, progress: EncodeProgress): String
    external fun nativeEncodeFileCancellable(inputPath: String, outputPath: String, vocabPath: String, threads: Int, cpus: String,
                                             codeDomain: Boolean, eosEvery: Int, progress: EncodeProgressCancel): String
}
