import com.iqmax.ima.CoreNative;

import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.security.MessageDigest;

// Host benchmark of the Rust core through JNI (the same host library the JVM unit tests load).
// Run from the repository root after a build (see docs/RUST_MIGRATION.md, "Benchmarks"):
//   JAVAC="$JAVA_HOME/bin/javac"; JAVA="$JAVA_HOME/bin/java"
//   APP=app/build/intermediates/built_in_kotlinc/debug/compileDebugKotlin/classes
//   KJ=$(ls ~/.gradle/caches/modules-2/files-2.1/org.jetbrains.kotlin/kotlin-stdlib/2.2.10/*/kotlin-stdlib-2.2.10.jar)
//   $JAVAC -cp "$APP:$KJ" -d /tmp tools/CoreBench.java
//   $JAVA -Dima.core.dir=appcore/target/release -cp "/tmp:$APP:$KJ" CoreBench
//
// v1.36.0 adds the step 2 workloads: sha256File of the 64 MiB file shared with
// tools/HashBench.java (the Java MessageDigest baseline) and one verifyManifest of a generated
// checkpoint folder (67,222,364 bytes in six files). Both print the SHA-256 they used, so the
// three benchmarks can be compared and the hashes must be equal.
//
// v1.37.0 adds the step 3a workload: Hugging Face tree page parsing through JNI
// (CoreNative.parseTree: nativeParseTree plus the row text decode). Give the saved tree
// pages with -Dima.tree=<file>[;<file>...] (same files as tools/TreeBench.java); the printed
// row checksum must equal the Java baseline and the Rust bench.
//
// v1.38.0 adds -Dima.meta= (search|<file>;meta|<id>|<meta.json>|<splits.json>; since v1.41.0
// the meta path is CoreNative.metaFields, flat fields, and it prints the field digest) and v1.39.0
// adds -Dima.saved=<search.json> (saved Datasets results: resultsFromSearch -> resultsJson ->
// resultsFromJson; digest compared with tools/SavedBench.java and IMA_SAVED_BENCH).
// v1.40.0 adds -Dima.forms=1 (the five saved screen forms: CoreNative.*FormFromJson ->
// *FormJson -> *FormFromJson plus trainingConfigJson; digest compared with tools/FormsBench.java
// and IMA_FORMS_BENCH=1).
public class CoreBench {
    interface Op { long run(); }

    static final String F_DATASETS = "{\"query\":\"fineweb-edu\",\"datasetId\":\"HuggingFaceFW/fineweb-edu\",\"selected\":[\"data/train-00000-of-00001.parquet\",\"data/train-00001-of-00002.parquet\"]}";
    static final String F_TRAINING = "{\"optimizer\":\"pbf\",\"chunkTokens\":32,\"maxChunks\":6,\"fixedCycles\":3,\"checkpointEvery\":4,\"recurrent\":true,\"adaptive\":true,\"engram\":true,\"ngram\":false,\"assoc\":false,\"mtp\":true,\"acl\":true,\"binaryKv\":true}";
    static final String F_EXTRAS = "{\"tokenKey\":\"/data/user/0/com.iqmax.ima/files/tokenized/fineweb_edu_train.tokens\",\"prompt\":\"The quick brown fox jumps over the lazy dog.\",\"scope\":3,\"domain\":0,\"maxTokens\":24}";
    static final String F_VOCAB = "{\"sourceKey\":\"content://com.android.externalstorage.documents/tree/primary%3AIMA/document/primary%3AIMA%2Fraw%2Ffineweb_sample.txt\",\"sampleIndex\":2}";
    static final String F_EXPERIMENT = "{\"expId\":10,\"chunks\":8,\"chunkTokens\":32,\"fileA\":\"/data/user/0/com.iqmax.ima/files/tokenized/test.tokens\",\"fileB\":\"/data/user/0/com.iqmax.ima/files/tokenized/code.tokens\"}";

    /** Raw JSON value text of a flat key in a JSON object written by the core (no spaces). */
    static String jval(String json, String key) {
        String pat = "\"" + key + "\":";
        int i = json.indexOf(pat);
        if (i < 0) return "";
        i += pat.length();
        if (i < json.length() && json.charAt(i) == '"') {
            int e = json.indexOf('"', i + 1);
            return e < 0 ? "" : json.substring(i + 1, e);
        }
        int e = i;
        while (e < json.length() && ",}".indexOf(json.charAt(e)) < 0) e++;
        return json.substring(i, e);
    }

    /** One run of the step 3d workload through the CoreNative wrappers; returns the digest. */
    static String formsDigest(CoreNative c) throws Exception {
        StringBuilder sb = new StringBuilder("datasets");
        java.util.List<String> d = c.datasetsFormFromJson(F_DATASETS);
        d = c.datasetsFormFromJson(c.datasetsFormJson(d.toArray(new String[0])));
        for (String s : d) sb.append('|').append(s);
        java.util.List<String> tr = c.trainingFormFromJson(F_TRAINING);
        tr = c.trainingFormFromJson(c.trainingFormJson(tr.toArray(new String[0])));
        sb.append("\ntraining");
        for (int i = 0; i < tr.size(); i++) {
            String s = tr.get(i);
            if (i >= 5) s = "1".equals(s) ? "true" : "false";
            sb.append('|').append(s);
        }
        String cfg = c.trainingConfigJson(tr.toArray(new String[0]), 0.5);
        sb.append("\nconfig|").append(jval(cfg, "optimizer")).append('|').append(String.format(java.util.Locale.ROOT, "%.2f", Double.parseDouble(jval(cfg, "flipScale"))));
        for (String k : new String[]{"recurrentEnabled", "adaptiveDepth", "fixedCycles", "maxCycles", "engramEnabled", "engramNgramEnabled", "engramAssocEnabled", "mtpEnabled", "aclEnabled", "binaryKvCache"}) {
            sb.append('|').append(jval(cfg, k));
        }
        java.util.List<String> x = c.trainingExtrasFromJson(F_EXTRAS);
        x = c.trainingExtrasFromJson(c.trainingExtrasJson(x.toArray(new String[0])));
        sb.append("\nextras");
        for (String s : x) sb.append('|').append(s);
        java.util.List<String> v = c.vocabularyFormFromJson(F_VOCAB);
        v = c.vocabularyFormFromJson(c.vocabularyFormJson(v.toArray(new String[0])));
        sb.append("\nvocab");
        for (String s : v) sb.append('|').append(s);
        java.util.List<String> e = c.experimentFormFromJson(F_EXPERIMENT);
        e = c.experimentFormFromJson(c.experimentFormJson(e.toArray(new String[0])));
        sb.append("\nexperiment");
        for (String s : e) sb.append('|').append(s);
        return hexDigest(MessageDigest.getInstance("SHA-256").digest(sb.toString().getBytes(StandardCharsets.UTF_8)));
    }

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

    /** Same 64 MiB deterministic file as tools/HashBench.java (xorshift64, little endian). */
    static File benchFile() throws Exception {
        long size = 64L * 1024 * 1024;
        File f = new File(System.getProperty("java.io.tmpdir"), "ima-bench-64m.bin");
        if (f.isFile() && f.length() == size) return f;
        byte[] buf = new byte[1 << 16];
        long x = 0x9E3779B97F4A7C15L;
        try (OutputStream o = new BufferedOutputStream(new FileOutputStream(f))) {
            long left = size;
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

    static void writeZeros(File f, int size) throws Exception {
        byte[] z = new byte[1 << 20];
        try (OutputStream o = new BufferedOutputStream(new FileOutputStream(f))) {
            int left = size;
            while (left > 0) {
                int n = Math.min(z.length, left);
                o.write(z, 0, n);
                left -= n;
            }
        }
    }

    static void deleteTree(File f) {
        File[] kids = f.listFiles();
        if (kids != null) for (File k : kids) deleteTree(k);
        f.delete();
    }

    /** Creates a valid checkpoint folder and returns its manifest.sha256 text. */
    static String ckptManifest(CoreNative c, File dir) throws Exception {
        deleteTree(dir);
        dir.mkdirs();
        writeZeros(new File(dir, "weights.bin"), 32_000_000);
        writeZeros(new File(dir, "optimizer.bin"), 32_000_000);
        writeZeros(new File(dir, "kv.bin"), 3_096_576);
        byte[] engram = new byte[125_008];
        System.arraycopy("IMAEIDX1".getBytes("US-ASCII"), 0, engram, 0, 8);
        try (OutputStream o = new FileOutputStream(new File(dir, "engram_index.bin"))) { o.write(engram); }
        writeZeros(new File(dir, "optimizer_meta.bin"), 768);
        try (OutputStream o = new FileOutputStream(new File(dir, "state.json"))) { o.write("{\"step\": 0}\n".getBytes("UTF-8")); }
        String[] names = {"weights.bin", "optimizer.bin", "kv.bin", "engram_index.bin", "optimizer_meta.bin", "state.json"};
        StringBuilder sb = new StringBuilder();
        for (String n : names) {
            CoreNative.FileHash h = c.sha256File(new File(dir, n).getAbsolutePath());
            sb.append(h.getSha256()).append("  ").append(n).append('\n');
        }
        return sb.toString();
    }

    static String hexDigest(byte[] d) {
        StringBuilder sb = new StringBuilder();
        for (byte b : d) sb.append(String.format("%02x", b));
        return sb.toString();
    }

    /** Checksum of parsed tree rows: sha256 over "path|size|sha256|lfs\n" for every row. */
    static String rowChecksum(java.util.List<CoreNative.TreeFile> rows) throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        for (CoreNative.TreeFile r : rows) {
            md.update((r.getPath() + "|" + r.getSize() + "|" + r.getSha256() + "|" + (r.getLfs() ? "1" : "0") + "\n").getBytes(StandardCharsets.UTF_8));
        }
        StringBuilder sb = new StringBuilder();
        for (byte b : md.digest()) sb.append(String.format("%02x", b));
        return sb.toString();
    }

    public static void main(String[] args) throws Exception {
        CoreNative c = CoreNative.INSTANCE;
        System.out.println("version: " + c.nativeVersion());
        int n = 100000;
        bench("JNI percentOf", n, () -> c.nativePercentOf(1, 3));
        bench("JNI bar", n, () -> c.nativeBar(37));
        bench("JNI maskToken", n, () -> c.nativeMaskToken("hf_abcdefghijklmnop1234").length());
        bench("JNI storage row", n, () -> c.nativeStorage("microSD (SDCARD)", true, true, true, true, 508600000L, 510000000L, 4, 2469009L, 2, 1200000L)[2].length());
        bench("JNI dataset row", n, () -> c.nativeDataset("Trelis/tiny-shakespeare", 4, 2469009L, 9, 2475039L, "false")[2].length());
        bench("JNI token row", n, () -> c.nativeToken("hf_invalidtoken123", "lmsys/lmsys-chat-1m", "auto")[2].length());
        bench("JNI withResult", n, () -> c.nativeWithResult("T", "SET", "D", 100, 0, 2, "Access to the gated dataset: no access (HTTP 401).")[2].length());
        bench("JNI vulkan row", n, () -> c.nativeVulkan(true, 1, "Goldfish GFXStream (SwiftShader Device (LLVM 10.0.0))", false)[2].length());
        bench("JNI opencl row", n, () -> c.nativeOpencl(false, false, "", false, false, -1.0)[2].length());
        bench("JNI cpu row", n, () -> c.nativeCpu(8, 41.26)[2].length());
        bench("JNI ram row", n, () -> c.nativeRam(5700000L, 3000000L)[2].length());
        bench("JNI card (7 rows)", n, () -> card(c));

        // Step 2 workloads (v1.36.0): SHA-256 of a file and checkpoint manifest verification.
        File f = benchFile();
        CoreNative.FileHash warm = c.sha256File(f.getAbsolutePath());
        System.out.println("hash file: " + f + " (" + warm.getBytes() + " bytes) sha256 " + warm.getSha256());
        if (!warm.getOk()) System.out.println("ERROR " + warm.getError());
        double best = Double.MAX_VALUE;
        for (int i = 0; i < 3; i++) {
            long t = System.nanoTime();
            CoreNative.FileHash h = c.sha256File(f.getAbsolutePath());
            double ms = (System.nanoTime() - t) / 1e6;
            if (!h.getOk()) System.out.println("ERROR " + h.getError());
            best = Math.min(best, ms);
            System.out.printf("JNI sha256File 64 MiB: %.1f ms  %.0f MB/s%n", ms, f.length() / 1e6 / (ms / 1000.0));
        }
        System.out.printf("JNI sha256File best: %.1f ms  %.0f MB/s%n", best, f.length() / 1e6 / (best / 1000.0));

        File ck = new File(System.getProperty("java.io.tmpdir"), "ima-bench-ckpt-jni");
        String manifest = ckptManifest(c, ck);
        String err = c.verifyManifest(ck.getAbsolutePath(), manifest);
        System.out.println("verifyManifest warm-up: " + (err.isEmpty() ? "valid" : "ERROR " + err));
        double bestV = Double.MAX_VALUE;
        for (int i = 0; i < 3; i++) {
            long t = System.nanoTime();
            String e = c.verifyManifest(ck.getAbsolutePath(), manifest);
            double ms = (System.nanoTime() - t) / 1e6;
            if (!e.isEmpty()) System.out.println("ERROR " + e);
            bestV = Math.min(bestV, ms);
            System.out.printf("JNI verifyManifest (67,222,364 B, 6 files): %.1f ms  %.0f MB/s%n", ms, 67.222364 / (ms / 1000.0));
        }
        System.out.printf("JNI verifyManifest best: %.1f ms%n", bestV);
        deleteTree(ck);

        // Step 3a workload (v1.37.0): Hugging Face tree page parsing.
        String trees = System.getProperty("ima.tree", "");
        if (trees.trim().isEmpty()) {
            System.out.println("tree parse: set -Dima.tree=<file>[;<file>...] to time saved tree pages");
        } else {
            for (String tp : trees.split(";")) {
                if (tp.trim().isEmpty()) continue;
                String body = new String(Files.readAllBytes(Paths.get(tp)), StandardCharsets.UTF_8);
                int len = body.getBytes(StandardCharsets.UTF_8).length;
                java.util.List<CoreNative.TreeFile> rows = c.parseTree(body);
                for (int i = 0; i < 3; i++) rows = c.parseTree(body);
                double bestT = Double.MAX_VALUE, sumT = 0;
                int runs = 15;
                for (int i = 0; i < runs; i++) {
                    long t = System.nanoTime();
                    rows = c.parseTree(body);
                    double ms = (System.nanoTime() - t) / 1e6;
                    bestT = Math.min(bestT, ms);
                    sumT += ms;
                }
                long total = 0;
                for (CoreNative.TreeFile r : rows) total += r.getSize();
                String name = Paths.get(tp).getFileName().toString();
                System.out.printf("JNI parseTree %s: %d bytes, %d rows, total %d bytes, mean %.2f ms, best %.2f ms, %.1f MB/s (best)%n",
                        name, len, rows.size(), total, sumT / runs, bestT, len / 1e6 / (bestT / 1000.0));
                System.out.println("  checksum " + rowChecksum(rows));
            }
        }

        // Step 3b workload (v1.38.0): catalogue search rows and dataset metadata objects.
        // Entries in -Dima.meta separated by ";": search|<search.json> or
        // meta|<id>|<meta.json>|<splits.json> (same entries as IMA_META_BENCH in bench.rs).
        String metas = System.getProperty("ima.meta", "");
        if (metas.trim().isEmpty()) {
            System.out.println("meta parse: set -Dima.meta=search|<file>;meta|<id>|<meta.json>|<splits.json> to time real responses");
        } else {
            for (String entry : metas.split(";")) {
                if (entry.trim().isEmpty()) continue;
                String[] mf = entry.split("\\|");
                if (mf.length == 2 && mf[0].equals("search")) {
                    String body = new String(Files.readAllBytes(Paths.get(mf[1])), StandardCharsets.UTF_8);
                    java.util.List<CoreNative.SearchRow> rows = c.searchRows(body);
                    for (int i = 0; i < 3; i++) rows = c.searchRows(body);
                    double bestS = Double.MAX_VALUE, sumS = 0;
                    int runs = 15;
                    for (int i = 0; i < runs; i++) {
                        long t = System.nanoTime();
                        rows = c.searchRows(body);
                        double ms = (System.nanoTime() - t) / 1e6;
                        bestS = Math.min(bestS, ms);
                        sumS += ms;
                    }
                    StringBuilder sb = new StringBuilder();
                    for (int i = 0; i < rows.size(); i++) {
                        if (i > 0) sb.append('\n');
                        CoreNative.SearchRow r = rows.get(i);
                        sb.append(r.getId()).append('|').append(r.getDownloads()).append('|').append(r.getLikes());
                    }
                    String name = Paths.get(mf[1]).getFileName().toString();
                    System.out.printf("JNI searchRows %s: %d bytes, %d rows, mean %.2f ms, best %.2f ms%n",
                            name, body.getBytes(StandardCharsets.UTF_8).length, rows.size(), sumS / runs, bestS);
                    System.out.println("  digest " + hexDigest(MessageDigest.getInstance("SHA-256").digest(sb.toString().getBytes(StandardCharsets.UTF_8))));
                } else if (mf.length == 4 && mf[0].equals("meta")) {
                    String id = mf[1];
                    String body = new String(Files.readAllBytes(Paths.get(mf[2])), StandardCharsets.UTF_8);
                    String splits = new String(Files.readAllBytes(Paths.get(mf[3])), StandardCharsets.UTF_8);
                    java.util.List<String> fields = c.metaFields(id, body, splits);
                    for (int i = 0; i < 3; i++) fields = c.metaFields(id, body, splits);
                    double bestM = Double.MAX_VALUE, sumM = 0;
                    int runs = 15;
                    for (int i = 0; i < runs; i++) {
                        long t = System.nanoTime();
                        fields = c.metaFields(id, body, splits);
                        double ms = (System.nanoTime() - t) / 1e6;
                        bestM = Math.min(bestM, ms);
                        sumM += ms;
                    }
                    int p = 6;
                    int nCfg = Integer.parseInt(fields.get(p++));
                    java.util.List<String> cfgs = new java.util.ArrayList<>(fields.subList(p, p + nCfg)); p += nCfg;
                    int nSpl = Integer.parseInt(fields.get(p++));
                    java.util.List<String> spls = new java.util.ArrayList<>(fields.subList(p, p + nSpl)); p += nSpl;
                    int nCf = Integer.parseInt(fields.get(p++));
                    java.util.List<String> cfs = new java.util.ArrayList<>();
                    for (int k = 0; k < nCf; k++) { cfs.add(fields.get(p) + "|" + fields.get(p + 1) + "|" + fields.get(p + 2)); p += 3; }
                    String canon = fields.get(0) + "\n" + fields.get(1) + "\n" + fields.get(2) + "\n" + fields.get(3) + "\n" + fields.get(4) + "\n" + fields.get(5) + "\n"
                            + String.join("\n", cfgs) + "\n--\n" + String.join("\n", spls) + "\n--\n" + String.join("\n", cfs);
                    System.out.printf("JNI metaFields %s: %d + %d bytes, %d configs, %d splits, %d configFiles, %d fields, mean %.2f ms, best %.2f ms%n",
                            id, body.getBytes(StandardCharsets.UTF_8).length, splits.getBytes(StandardCharsets.UTF_8).length,
                            nCfg, nSpl, nCf, fields.size(), sumM / runs, bestM);
                    System.out.println("  digest " + hexDigest(MessageDigest.getInstance("SHA-256").digest(canon.getBytes(StandardCharsets.UTF_8))));
                } else {
                    System.out.println("meta parse: bad -Dima.meta entry: " + entry);
                }
            }
        }

        // Step 3c workload (v1.39.0): saved Datasets results through JNI on a saved search API
        // body: CoreNative.resultsFromSearch -> resultsJson -> resultsFromJson. Give the files
        // with -Dima.saved=<search.json>[;<search.json>...] (same file as SavedBench.java); the
        // printed digest must equal the Java baseline and the Rust bench (IMA_SAVED_BENCH).
        String saveds = System.getProperty("ima.saved", "");
        if (saveds.trim().isEmpty()) {
            System.out.println("saved JSON: set -Dima.saved=<search.json> to time real search results");
        } else {
            for (String sp : saveds.split(";")) {
                if (sp.trim().isEmpty()) continue;
                String body = new String(Files.readAllBytes(Paths.get(sp)), StandardCharsets.UTF_8);
                String query = " fineweb ";
                long savedAt = 1_700_000_000_000L;
                java.util.List<String> sf = c.resultsFromSearch(query, body, savedAt);
                for (int i = 0; i < 3; i++) sf = c.resultsFromSearch(query, body, savedAt);
                double bestS = Double.MAX_VALUE, sumS = 0;
                int runs = 15;
                for (int i = 0; i < runs; i++) {
                    long t = System.nanoTime();
                    java.util.List<String> a = c.resultsFromSearch(query, body, savedAt);
                    String[] flat = new String[Math.max(0, a.size() - 3)];
                    for (int k = 0; k < flat.length; k++) flat[k] = a.get(k + 3);
                    String text = c.resultsJson(a.get(0), Long.parseLong(a.get(1)), flat);
                    sf = c.resultsFromJson(text);
                    double ms = (System.nanoTime() - t) / 1e6;
                    bestS = Math.min(bestS, ms);
                    sumS += ms;
                }
                int rows = sf.size() >= 3 ? Integer.parseInt(sf.get(2)) : 0;
                StringBuilder sb = new StringBuilder();
                if (sf.size() >= 3) {
                    sb.append(sf.get(0)).append('\n').append(sf.get(1)).append('\n').append(rows).append('\n');
                    for (int i = 0; i < rows && 3 + 3 * i + 2 < sf.size(); i++) {
                        if (i > 0) sb.append('\n');
                        sb.append(sf.get(3 + 3 * i)).append('|').append(sf.get(4 + 3 * i)).append('|').append(sf.get(5 + 3 * i));
                    }
                }
                String name = Paths.get(sp).getFileName().toString();
                System.out.printf("JNI saved results %s: %d bytes, %d rows, mean %.3f ms, best %.3f ms%n",
                        name, body.getBytes(StandardCharsets.UTF_8).length, rows, sumS / runs, bestS);
                System.out.println("  digest " + hexDigest(MessageDigest.getInstance("SHA-256").digest(sb.toString().getBytes(StandardCharsets.UTF_8))));
            }
        }

        // Step 3d workload (v1.40.0): the five saved screen forms through JNI (CoreNative
        // wrappers): fromJson -> formJson -> fromJson per form plus trainingConfigJson(0.5).
        // -Dima.forms=1; the digest must equal tools/FormsBench.java and IMA_FORMS_BENCH=1.
        if (System.getProperty("ima.forms", "").trim().isEmpty()) {
            System.out.println("forms: set -Dima.forms=1 to time the five saved screen forms");
        } else {
            String last = "";
            for (int i = 0; i < 40; i++) last = formsDigest(c);
            double bestF = Double.MAX_VALUE, sumF = 0;
            int runs = 200;
            for (int i = 0; i < runs; i++) {
                long t = System.nanoTime();
                last = formsDigest(c);
                double ms = (System.nanoTime() - t) / 1e6;
                bestF = Math.min(bestF, ms);
                sumF += ms;
            }
            System.out.printf("JNI forms: mean %.3f ms, best %.3f ms%n", sumF / runs, bestF);
            System.out.println("  digest " + last);
        }
    }
}
