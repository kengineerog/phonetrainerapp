import org.json.JSONArray;
import org.json.JSONObject;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.security.MessageDigest;

// Java baseline of the Hugging Face tree page parse that v1.37.0 moves to the Rust core:
// the replaced Datasets.fetchTree loop (org.json: JSONArray(body), getJSONObject(i),
// optString/optLong/optJSONObject, lfs size + oid fallbacks). It reads real tree API pages
// saved as files and prints the same row checksum as tools/CoreBench.java (through JNI) and
// appcore/examples/bench.rs (pure Rust), so the three outputs can be compared.
//
// Run from the repository root:
//   JSON=$(ls ~/.gradle/caches/modules-2/files-2.1/org.json/json/20240303/*/json-20240303.jar)
//   "$JAVA_HOME/bin/javac" -cp "$JSON" -d /tmp/imatest/bench tools/TreeBench.java
//   "$JAVA_HOME/bin/java" -cp "/tmp/imatest/bench;$JSON" TreeBench <tree.json> [<tree.json> ...]
//
// Sample files (real responses, saved once): the first two pages of
// https://huggingface.co/api/datasets/HuggingFaceFW/fineweb/tree/main?recursive=true
// (page 1: directories + files; page 2, 1000 LFS parquet files) and the Trelis/tiny-shakespeare
// tree (plain files).
public class TreeBench {
    static JSONArray parseOld(String body) {
        JSONArray out = new JSONArray();
        try {
            JSONArray arr = new JSONArray(body);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                if (!"file".equals(o.optString("type"))) continue;
                JSONObject lfs = o.optJSONObject("lfs");
                out.put(new JSONObject()
                        .put("path", o.optString("path"))
                        .put("size", lfs != null ? lfs.optLong("size", o.optLong("size", 0)) : o.optLong("size", 0))
                        .put("sha256", lfs != null ? lfs.optString("oid", "") : "")
                        .put("lfs", lfs != null));
            }
        } catch (Exception e) {
            // the Kotlin runCatching { } did the same: rows before the bad element stay
        }
        return out;
    }

    static String checksum(JSONArray rows) throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        long total = 0;
        for (int i = 0; i < rows.length(); i++) {
            JSONObject r = rows.getJSONObject(i);
            total += r.optLong("size", 0);
            md.update((r.optString("path") + "|" + r.optLong("size", 0) + "|" + r.optString("sha256") + "|" + (r.optBoolean("lfs", false) ? "1" : "0") + "\n").getBytes(StandardCharsets.UTF_8));
        }
        StringBuilder sb = new StringBuilder();
        for (byte b : md.digest()) sb.append(String.format("%02x", b));
        return sb.toString();
    }

    public static void main(String[] args) throws Exception {
        if (args.length == 0) {
            System.out.println("usage: TreeBench <tree.json> [...]");
            return;
        }
        for (String path : args) {
            String body = new String(Files.readAllBytes(Paths.get(path)), StandardCharsets.UTF_8);
            JSONArray last = null;
            for (int i = 0; i < 4; i++) last = parseOld(body); // warm-up
            double best = Double.MAX_VALUE, sum = 0;
            int runs = 7;
            for (int i = 0; i < runs; i++) {
                long t = System.nanoTime();
                last = parseOld(body);
                double ms = (System.nanoTime() - t) / 1e6;
                best = Math.min(best, ms);
                sum += ms;
            }
            long total = 0;
            for (int i = 0; i < last.length(); i++) total += last.getJSONObject(i).optLong("size", 0);
            System.out.printf("Java org.json %s: %d bytes, %d rows, total %d bytes, mean %.2f ms, best %.2f ms, %.1f MB/s (best)%n",
                    Paths.get(path).getFileName(), body.getBytes(StandardCharsets.UTF_8).length, last.length(), total, sum / runs, best,
                    body.getBytes(StandardCharsets.UTF_8).length / 1e6 / (best / 1000.0));
            System.out.println("  checksum " + checksum(last));
        }
    }
}
