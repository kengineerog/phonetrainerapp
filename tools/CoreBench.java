import com.iqmax.ima.CoreNative;

/** Host benchmark of the Rust core through JNI (the same host library the JVM unit tests load).
 *  Run from the repository root after a build (see docs/RUST_MIGRATION.md, "Benchmarks"):
 *    JAVAC="$JAVA_HOME/bin/javac"; JAVA="$JAVA_HOME/bin/java"
 *    APP=app/build/intermediates/built_in_kotlinc/debug/compileDebugKotlin/classes
 *    KJ=$(ls ~/.gradle/caches/modules-2/files-2.1/org.jetbrains.kotlin/kotlin-stdlib/2.2.10/*/kotlin-stdlib-2.2.10.jar)
 *    $JAVAC -cp "$APP:$KJ" -d /tmp tools/CoreBench.java
 *    $JAVA -Dima.core.dir=appcore/target/release -cp "/tmp:$APP:$KJ" CoreBench
 */
public class CoreBench {
    interface Op { long run(); }

    static void bench(String name, int n, Op op) {
        long sink = 0;
        for (int i = 0; i < 20000; i++) sink += op.run();
        long t = System.nanoTime();
        for (int i = 0; i < n; i++) sink += op.run();
        double ns = (System.nanoTime() - t) / (double) n;
        System.out.printf("%-24s %8.1f ns/op%n", name + ":", ns);
        if (sink == 42) System.out.print("");
    }

    static long card(CoreNative c) {
        long s = c.nativeStorage("microSD (SDCARD)", true, true, true, true, 508600000L, 510000000L, 4, 2469009L, 2, 1200000L)[2].length();
        s += c.nativeDataset("Trelis/tiny-shakespeare", 4, 2469009L, 9, 2475039L, "false")[2].length();
        s += c.nativeToken("hf_invalidtoken123", "lmsys/lmsys-chat-1m", "auto")[2].length();
        s += c.nativeVulkan(true, 1, "Goldfish GFXStream (SwiftShader Device (LLVM 10.0.0))", false)[2].length();
        s += c.nativeOpencl(false, false, "", false, false, -1.0)[2].length();
        s += c.nativeCpu(8, 41.26)[2].length();
        s += c.nativeRam(5700000L, 3000000L)[2].length();
        return s;
    }

    public static void main(String[] args) {
        CoreNative c = CoreNative.INSTANCE;
        System.out.println("version: " + c.nativeVersion());
        int n = 100000;
        bench("JNI percentOf", n, () -> c.nativePercentOf(1, 3));
        bench("JNI bar", n, () -> c.nativeBar(37));
        bench("JNI maskToken", n, () -> c.nativeMaskToken("hf_abcdefghijklmnop1234").length());
        bench("JNI storage row", n, () -> c.nativeStorage("microSD (SDCARD)", true, true, true, true, 508600000L, 510000000L, 4, 2469009L, 2, 1200000L)[2].length());
        bench("JNI dataset row", n, () -> c.nativeDataset("Trelis/tiny-shakespeare", 4, 2469009L, 9, 2475039L, "false")[2].length());
        bench("JNI token row", n, () -> c.nativeToken("hf_invalidtoken123", "lmsys/lmsys-chat-1m", "auto")[2].length());
        bench("JNI withResult", n, () -> c.nativeWithResult("T", "SET", "D", 100, 2, "Access to the gated dataset: no access (HTTP 401).")[2].length());
        bench("JNI vulkan row", n, () -> c.nativeVulkan(true, 1, "Goldfish GFXStream (SwiftShader Device (LLVM 10.0.0))", false)[2].length());
        bench("JNI opencl row", n, () -> c.nativeOpencl(false, false, "", false, false, -1.0)[2].length());
        bench("JNI cpu row", n, () -> c.nativeCpu(8, 41.26)[2].length());
        bench("JNI ram row", n, () -> c.nativeRam(5700000L, 3000000L)[2].length());
        bench("JNI card (7 rows)", n, () -> card(c));
    }
}
