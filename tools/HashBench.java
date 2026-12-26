import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.security.MessageDigest;

/**
 * Host baseline of the Kotlin/Java SHA-256 code IMA used before Rust migration step 2:
 * `Datasets.sha256File`, the SAF verify loop in `Datasets.download` and the per-file loop in
 * `CheckpointStore.verifyManifest` all used MessageDigest "SHA-256", a 64 KiB buffer
 * (1 shl 16) and lowercase hex via "%02x".format(byte). The Rust core is compared against
 * this baseline on the same generated file (see docs/RUST_MIGRATION.md, "Benchmarks").
 *
 * Run from the repository root:
 *   JAVAC="$JAVA_HOME/bin/javac"; JAVA="$JAVA_HOME/bin/java"
 *   $JAVAC -d /tmp/imatest/bench tools/HashBench.java
 *   $JAVA -cp /tmp/imatest/bench HashBench [sizeMiB=64] [reps=3]
 *
 * The file <java.io.tmpdir>/ima-bench-<size>m.bin is created once and kept: the Rust host
 * benchmark (`cargo run --release --example bench`) and the JNI benchmark (tools/CoreBench.java)
 * hash the same file, so the reported SHA-256 values must be equal.
 */
public class HashBench {
    static String hex(byte[] d) {
        StringBuilder sb = new StringBuilder(64);
        for (byte b : d) sb.append(String.format("%02x", b));
        return sb.toString();
    }

    static String sha256File(File f) throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        try (InputStream in = new FileInputStream(f)) {
            byte[] buf = new byte[1 << 16];
            while (true) {
                int n = in.read(buf);
                if (n <= 0) break;
                md.update(buf, 0, n);
            }
        }
        return hex(md.digest());
    }

    /** Deterministic xorshift64 content: the same generator as appcore/examples/bench.rs. */
    static File makeFile(File f, long bytes) throws IOException {
        byte[] buf = new byte[1 << 16];
        long x = 0x9E3779B97F4A7C15L;
        try (OutputStream o = new BufferedOutputStream(new FileOutputStream(f))) {
            long left = bytes;
            while (left > 0) {
                for (int i = 0; i < buf.length; i += 8) {
                    x ^= x << 13;
                    x ^= x >>> 7;
                    x ^= x << 17;
                    for (int k = 0; k < 8; k++) buf[i + k] = (byte) (x >>> (8 * k));
                }
                int n = (int) Math.min(buf.length, left);
                o.write(buf, 0, n);
                left -= n;
            }
        }
        return f;
    }

    public static void main(String[] a) throws Exception {
        int mb = a.length > 0 ? Integer.parseInt(a[0]) : 64;
        int reps = a.length > 1 ? Integer.parseInt(a[1]) : 3;
        long size = mb * 1024L * 1024L;
        File f = new File(System.getProperty("java.io.tmpdir"), "ima-bench-" + mb + "m.bin");
        if (!f.isFile() || f.length() != size) makeFile(f, size);
        System.out.println("file: " + f + " (" + f.length() + " bytes)");
        String sha = sha256File(f); // warm-up + correctness value
        System.out.println("sha256: " + sha);
        double best = Double.MAX_VALUE;
        for (int i = 0; i < reps; i++) {
            long t = System.nanoTime();
            sha = sha256File(f);
            double ms = (System.nanoTime() - t) / 1e6;
            best = Math.min(best, ms);
            System.out.printf("Java MessageDigest SHA-256 (64 KiB buffer): %.1f ms  %.0f MB/s%n", ms, size / 1e6 / (ms / 1000.0));
        }
        System.out.printf("best: %.1f ms  %.0f MB/s  (hex %s)%n", best, size / 1e6 / (best / 1000.0), sha.equals(sha256File(f)) ? "ok" : "changed");
    }
}
