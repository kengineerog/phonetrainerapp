import org.json.JSONArray;
import org.json.JSONObject;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

// Java baseline of the Hugging Face metadata and search JSON parsing that v1.38.0 moves to
// the Rust core: the code of Datasets.search and the pure part of Datasets.fetchMeta as they
// are in v1.37.1 (org.json: JSONArray/JSONObject, optString/optLong/optInt/optJSONObject/
// optJSONArray). It reads saved API responses and prints the same canonical digest as
// tools/CoreBench.java (through JNI) and appcore/examples/bench.rs (pure Rust), so the three
// outputs can be compared.
//
// Run from the repository root:
//   JSON=$(ls ~/.gradle/caches/modules-2/files-2.1/org.json/json/20240303/*/json-20240303.jar)
//   "$JAVA_HOME/bin/javac" -cp "$JSON" -d /tmp/imatest/bench tools/MetaBench.java
//   "$JAVA_HOME/bin/java" -cp "/tmp/imatest/bench;$JSON" MetaBench <search.json> <id> <meta.json> <splits.json> [...]
//
// Canonical digests (SHA-256 hex):
//   search: rows joined with "\n" as id|downloads|likes
//   meta:   id\nsha\nlicense\ngated\nlastModified\ndownloads\n + configs joined "\n" +
//           "\n--\n" + splits joined "\n" + "\n--\n" + configFiles config|split|path joined "\n"
public class MetaBench {
    static JSONArray oldSearch(String body) {
        JSONArray out = new JSONArray();
        try {
            JSONArray arr = new JSONArray(body);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                out.put(new JSONObject().put("id", o.optString("id")).put("downloads", o.optLong("downloads")).put("likes", o.optLong("likes")));
            }
        } catch (Throwable ignored) {
        }
        return out;
    }

    static JSONObject oldMeta(String id, String body, String sbody) {
        JSONObject o = new JSONObject(body);
        JSONObject card = o.optJSONObject("cardData");
        if (card == null) card = new JSONObject();
        String license = card.optString("license", "") + (card.optJSONArray("license_name") != null ? "" : "");
        LinkedHashSet<String> cardCfg = new LinkedHashSet<>();
        LinkedHashSet<String> cardSpl = new LinkedHashSet<>();
        JSONArray cfgFiles = new JSONArray();
        JSONArray cfgs = card.optJSONArray("configs");
        if (cfgs != null) for (int i = 0; i < cfgs.length(); i++) {
            JSONObject c = cfgs.optJSONObject(i);
            if (c == null) continue;
            String name = c.optString("config_name", c.optString("name", ""));
            if (!name.isEmpty()) cardCfg.add(name);
            JSONArray dfs = c.optJSONArray("data_files");
            if (dfs != null) for (int j = 0; j < dfs.length(); j++) {
                JSONObject d = dfs.optJSONObject(j);
                if (d == null) continue;
                String p = d.optString("path", "");
                String s = d.optString("split", "");
                if (!name.isEmpty() && !p.isEmpty()) cfgFiles.put(new JSONObject().put("config", name).put("split", s).put("path", p));
                if (!s.isEmpty()) cardSpl.add(s);
            }
        }
        JSONArray diArr = card.optJSONArray("dataset_info");
        if (diArr != null) for (int i = 0; i < diArr.length(); i++) {
            JSONObject di = diArr.optJSONObject(i);
            if (di != null) addInfo(di, cardCfg, cardSpl);
        }
        JSONObject diObj = card.optJSONObject("dataset_info");
        if (diObj != null) addInfo(diObj, cardCfg, cardSpl);
        LinkedHashSet<String> srvCfg = new LinkedHashSet<>();
        LinkedHashSet<String> srvSpl = new LinkedHashSet<>();
        try {
            JSONArray arr = new JSONObject(sbody).optJSONArray("splits");
            if (arr != null) for (int i = 0; i < arr.length(); i++) {
                JSONObject s = arr.optJSONObject(i);
                if (s == null) continue;
                String c = s.optString("config", "");
                String sp = s.optString("split", "");
                if (!c.isEmpty()) srvCfg.add(c);
                if (!sp.isEmpty()) srvSpl.add(sp);
            }
        } catch (Throwable ignored) {
        }
        LinkedHashSet<String> cfgNames = new LinkedHashSet<>(srvCfg);
        cfgNames.addAll(cardCfg);
        LinkedHashSet<String> splNames = new LinkedHashSet<>(srvSpl);
        splNames.addAll(cardSpl);
        return new JSONObject()
            .put("ok", true).put("id", id).put("sha", o.optString("sha", o.optString("lastModified", "")))
            .put("license", license.isEmpty() ? "(not declared in cardData)" : license)
            .put("gated", o.optString("gated", "false"))
            .put("lastModified", o.optString("lastModified", ""))
            .put("downloads", o.optInt("downloads", 0))
            .put("configs", new JSONArray(cfgNames))
            .put("splits", new JSONArray(splNames))
            .put("configFiles", cfgFiles);
    }

    static void addInfo(JSONObject di, LinkedHashSet<String> cardCfg, LinkedHashSet<String> cardSpl) {
        String name = di.optString("config_name", "");
        if (!name.isEmpty()) cardCfg.add(name);
        JSONArray sp = di.optJSONArray("splits");
        if (sp != null) for (int j = 0; j < sp.length(); j++) {
            JSONObject so = sp.optJSONObject(j);
            String s = so != null ? so.optString("name", "") : "";
            if (!s.isEmpty()) cardSpl.add(s);
        }
    }

    static String hex(byte[] b) {
        StringBuilder sb = new StringBuilder();
        for (byte x : b) sb.append(String.format("%02x", x));
        return sb.toString();
    }

    static String sha(String s) {
        try {
            return hex(MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    static String searchDigest(JSONArray rows) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < rows.length(); i++) {
            if (i > 0) sb.append('\n');
            JSONObject o = rows.optJSONObject(i);
            sb.append(o != null ? o.optString("id") : "").append('|').append(o != null ? o.optLong("downloads") : 0).append('|').append(o != null ? o.optLong("likes") : 0);
        }
        return sha(sb.toString());
    }

    static String metaDigest(JSONObject m) {
        StringBuilder sb = new StringBuilder();
        sb.append(m.optString("id")).append('\n').append(m.optString("sha")).append('\n').append(m.optString("license")).append('\n')
            .append(m.optString("gated")).append('\n').append(m.optString("lastModified")).append('\n').append(m.optInt("downloads")).append('\n');
        JSONArray cfg = m.optJSONArray("configs");
        if (cfg != null) for (int i = 0; i < cfg.length(); i++) { if (i > 0) sb.append('\n'); sb.append(cfg.optString(i)); }
        sb.append("\n--\n");
        JSONArray spl = m.optJSONArray("splits");
        if (spl != null) for (int i = 0; i < spl.length(); i++) { if (i > 0) sb.append('\n'); sb.append(spl.optString(i)); }
        sb.append("\n--\n");
        JSONArray cf = m.optJSONArray("configFiles");
        if (cf != null) for (int i = 0; i < cf.length(); i++) {
            if (i > 0) sb.append('\n');
            JSONObject f = cf.optJSONObject(i);
            sb.append(f != null ? f.optString("config") : "").append('|').append(f != null ? f.optString("split") : "").append('|').append(f != null ? f.optString("path") : "");
        }
        return sha(sb.toString());
    }

    static String read(String p) throws Exception {
        return new String(Files.readAllBytes(Paths.get(p)), StandardCharsets.UTF_8);
    }

    public static void main(String[] args) throws Exception {
        if (args.length < 1) { System.out.println("usage: MetaBench <search.json> <id> <meta.json> <splits.json> [...]"); return; }
        String search = read(args[0]);
        System.out.println("org.json version: " + JSONObject.class.getPackage().getImplementationVersion());
        int warm = 4, runs = 7;
        for (int i = 0; i < warm; i++) { oldSearch(search); }
        List<Long> t = new ArrayList<>();
        JSONArray rows = null;
        for (int i = 0; i < runs; i++) {
            long t0 = System.nanoTime(); rows = oldSearch(search); t.add(System.nanoTime() - t0);
        }
        long best = Long.MAX_VALUE, sum = 0;
        for (long x : t) { best = Math.min(best, x); sum += x; }
        System.out.println("Java search " + args[0] + ": " + search.length() + " bytes, " + rows.length() + " rows, mean " + (sum / runs / 1e6) + " ms, best " + (best / 1e6) + " ms");
        System.out.println("  digest " + searchDigest(rows));
        for (int a = 1; a + 2 < args.length; a += 3) {
            String id = args[a], metaPath = args[a + 1], splPath = args[a + 2];
            String meta = read(metaPath), spl = read(splPath);
            for (int i = 0; i < warm; i++) { oldMeta(id, meta, spl); }
            t.clear();
            JSONObject m = null;
            for (int i = 0; i < runs; i++) {
                long t0 = System.nanoTime(); m = oldMeta(id, meta, spl); t.add(System.nanoTime() - t0);
            }
            best = Long.MAX_VALUE; sum = 0;
            for (long x : t) { best = Math.min(best, x); sum += x; }
            System.out.println("Java meta " + id + ": " + meta.length() + " + " + spl.length() + " bytes, " + m.optJSONArray("configs").length() + " configs, "
                + m.optJSONArray("splits").length() + " splits, " + m.optJSONArray("configFiles").length() + " configFiles, mean " + (sum / runs / 1e6) + " ms, best " + (best / 1e6) + " ms");
            System.out.println("  digest " + metaDigest(m));
        }
    }
}
