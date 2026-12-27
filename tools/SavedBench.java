import org.json.JSONArray;
import org.json.JSONObject;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.security.MessageDigest;

/**
 * Java org.json baseline of the saved Datasets-tab JSON replaced in v1.39.0 (migration step
 * 3c): the v1.38.1 code of DatasetsResults (fromSearch, toJson, fromJson) and the stored JSON
 * of DatasetSummary. Runs on a saved real search API response and prints the canonical field
 * digest that appcore/examples/bench.rs (IMA_SAVED_BENCH) and tools/CoreBench.java
 * (-Dima.saved=) print too.
 *
 * Build and run (org.json 20240303 jar of the host JVM tests):
 *   JSON=$(ls ~/.gradle/caches/modules-2/files-2.1/org.json/json/20240303/&#42;/json-20240303.jar)
 *   "$JAVA_HOME/bin/javac" -cp "$JSON" -d /tmp/imatest/bench tools/SavedBench.java
 *   "$JAVA_HOME/bin/java" -cp "/tmp/imatest/bench;$JSON" SavedBench <search.json>
 *
 * Workload per run: fromSearch(query, JSONArray(body), 1700000000000) -> toJson -> fromJson.
 * Digest: SHA-256 over "query\nsavedAt\nrowCount\n" + rows joined "\n" as
 * "id|downloads|likes" (no trailing newline). The trimmed strings of this Java copy use
 * String.trim(); the saved search rows it is run on are ASCII.
 */
public final class SavedBench {
    static final String QUERY = " fineweb ";
    static final long SAVED_AT = 1_700_000_000_000L;
    static final int MAX = 1_000_000_000;

    static final class Row {
        final String id; final int downloads; final int likes;
        Row(String id, int downloads, int likes) { this.id = id; this.downloads = downloads; this.likes = likes; }
    }

    static final class Results {
        final String query; final long savedAt; final java.util.List<Row> rows;
        Results(String query, long savedAt, java.util.List<Row> rows) { this.query = query; this.savedAt = savedAt; this.rows = rows; }
    }

    static int intOf(JSONObject o, String key) {
        Object v = o.opt(key);
        if (!(v instanceof Number)) return 0;
        double d = ((Number) v).doubleValue();
        return Double.isFinite(d) ? (int) Math.min(Math.max(d, 0.0), MAX) : 0;
    }

    static Results clamped(Results r) {
        String q = r.query.trim();
        if (q.length() > 200) q = q.substring(0, 200);
        java.util.ArrayList<Row> rows = new java.util.ArrayList<>();
        java.util.HashSet<String> seen = new java.util.HashSet<>();
        for (Row x : r.rows) {
            String id = x.id.trim();
            if (id.length() > 200) id = id.substring(0, 200);
            if (id.isEmpty() || !seen.add(id)) continue;
            rows.add(new Row(id, Math.min(Math.max(x.downloads, 0), MAX), Math.min(Math.max(x.likes, 0), MAX)));
            if (rows.size() == 20) break;
        }
        return new Results(q, Math.max(r.savedAt, 0L), rows);
    }

    static Results fromSearch(String query, JSONArray arr, long savedAt) {
        java.util.ArrayList<Row> list = new java.util.ArrayList<>();
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            Object id = o.opt("id");
            if (!(id instanceof String)) continue;
            list.add(new Row((String) id, intOf(o, "downloads"), intOf(o, "likes")));
        }
        return clamped(new Results(query, savedAt, list));
    }

    static String toJson(Results r) {
        Results c = clamped(r);
        JSONArray a = new JSONArray();
        for (Row row : c.rows) a.put(new JSONObject().put("id", row.id).put("downloads", row.downloads).put("likes", row.likes));
        return new JSONObject().put("query", c.query).put("savedAt", c.savedAt).put("rows", a).toString();
    }

    static String str(JSONObject o, String key, int max) {
        Object v = o.opt(key);
        if (!(v instanceof String)) return "";
        String s = ((String) v).trim();
        return s.length() > max ? s.substring(0, max) : s;
    }

    static Results fromJson(String json) {
        Results d = new Results("", 0L, new java.util.ArrayList<>());
        if (json == null || json.isEmpty()) return d;
        JSONObject o;
        try { o = new JSONObject(json); } catch (Exception e) { return d; }
        java.util.ArrayList<Row> list = new java.util.ArrayList<>();
        JSONArray arr = o.optJSONArray("rows");
        if (arr != null) for (int i = 0; i < arr.length(); i++) {
            JSONObject ro = arr.optJSONObject(i);
            if (ro == null) continue;
            Object id = ro.opt("id");
            if (!(id instanceof String)) continue;
            list.add(new Row((String) id, intOf(ro, "downloads"), intOf(ro, "likes")));
        }
        Object sv = o.opt("savedAt");
        long savedAt = sv instanceof Long ? (Long) sv : sv instanceof Integer ? ((Integer) sv).longValue() : 0L;
        return clamped(new Results(str(o, "query", 200), savedAt, list));
    }

    static String hex(byte[] b) {
        StringBuilder sb = new StringBuilder();
        for (byte x : b) sb.append(String.format("%02x", x));
        return sb.toString();
    }

    static String digest(Results r) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            md.update((r.query + "\n" + r.savedAt + "\n" + r.rows.size() + "\n").getBytes(StandardCharsets.UTF_8));
            int i = 0;
            for (Row row : r.rows) {
                if (i++ > 0) md.update((byte) '\n');
                md.update((row.id + "|" + row.downloads + "|" + row.likes).getBytes(StandardCharsets.UTF_8));
            }
            return hex(md.digest());
        } catch (Exception e) { throw new RuntimeException(e); }
    }

    public static void main(String[] args) throws Exception {
        if (args.length < 1) { System.out.println("usage: SavedBench <search.json>"); return; }
        String body = new String(Files.readAllBytes(Paths.get(args[0])), StandardCharsets.UTF_8);
        JSONArray arr;
        try { arr = new JSONArray(body); } catch (Exception e) { arr = new JSONArray(); }
        int runs = 7;
        Results r = null;
        for (int i = 0; i < 4; i++) r = fromJson(toJson(fromSearch(QUERY, arr, SAVED_AT)));
        long best = Long.MAX_VALUE; long sum = 0;
        for (int i = 0; i < runs; i++) {
            long t = System.nanoTime();
            r = fromJson(toJson(fromSearch(QUERY, arr, SAVED_AT)));
            long ns = System.nanoTime() - t;
            best = Math.min(best, ns); sum += ns;
        }
        System.out.printf("Java org.json saved-results %s: %d bytes, %d rows, mean %.3f ms, best %.3f ms%n",
                Paths.get(args[0]).getFileName().toString(), body.getBytes(java.nio.charset.StandardCharsets.UTF_8).length, r.rows.size(), sum / runs / 1e6, best / 1e6);
        System.out.println("  digest " + digest(r));
    }
}
