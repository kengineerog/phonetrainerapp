import org.json.JSONArray;
import org.json.JSONObject;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;

/**
 * Java org.json baseline of the saved screen forms replaced in v1.40.0 (migration step 3d): the
 * v1.39.1 code of DatasetsForm, TrainingForm (toJson, fromJson, configJson), TrainingExtras,
 * VocabularyForm and ExperimentForm. Runs a fixed realistic workload and prints the canonical
 * field digest that appcore/examples/bench.rs (IMA_FORMS_BENCH=1, the pure Rust code) and
 * tools/CoreBench.java (-Dima.forms=1, through JNI) print too.
 *
 * Build and run (org.json 20240303 jar of the host JVM tests):
 *   JSON=$(ls ~/.gradle/caches/modules-2/files-2.1/org.json/json/20240303/&#42;/json-20240303.jar)
 *   "$JAVA_HOME/bin/javac" -cp "$JSON" -d /tmp/imatest/bench tools/FormsBench.java
 *   "$JAVA_HOME/bin/java" -cp "/tmp/imatest/bench;$JSON" FormsBench
 *
 * Workload per run: fromJson -> toJson -> fromJson of each of the five stored forms, plus
 * TrainingForm.configJson(form, 0.5). Digest: SHA-256 of the six lines described in digest().
 */
public final class FormsBench {
    static final String DATASETS = "{\"query\":\"fineweb-edu\",\"datasetId\":\"HuggingFaceFW/fineweb-edu\",\"selected\":[\"data/train-00000-of-00001.parquet\",\"data/train-00001-of-00002.parquet\"]}";
    static final String TRAINING = "{\"optimizer\":\"pbf\",\"chunkTokens\":32,\"maxChunks\":6,\"fixedCycles\":3,\"checkpointEvery\":4,\"recurrent\":true,\"adaptive\":true,\"engram\":true,\"ngram\":false,\"assoc\":false,\"mtp\":true,\"acl\":true,\"binaryKv\":true}";
    static final String EXTRAS = "{\"tokenKey\":\"/data/user/0/com.iqmax.ima/files/tokenized/fineweb_edu_train.tokens\",\"prompt\":\"The quick brown fox jumps over the lazy dog.\",\"scope\":3,\"domain\":0,\"maxTokens\":24}";
    static final String VOCAB = "{\"sourceKey\":\"content://com.android.externalstorage.documents/tree/primary%3AIMA/document/primary%3AIMA%2Fraw%2Ffineweb_sample.txt\",\"sampleIndex\":2}";
    static final String EXPERIMENT = "{\"expId\":10,\"chunks\":8,\"chunkTokens\":32,\"fileA\":\"/data/user/0/com.iqmax.ima/files/tokenized/test.tokens\",\"fileB\":\"/data/user/0/com.iqmax.ima/files/tokenized/code.tokens\"}";
    static final double FLIP = 0.5;
    static final List<String> OPTIMIZERS = java.util.Arrays.asList("diode", "pbf", "sgdat");
    static final int[] CHUNK_TOKENS = {8, 16, 24, 32, 48, 64};
    static final int[] CYCLES = {1, 2, 3, 4};
    static final int[] CKPT_EVERY = {1, 2, 4, 8, 0};

    static String str(JSONObject o, String key, int max) {
        Object v = o.opt(key);
        if (!(v instanceof String)) return "";
        String s = ((String) v).trim();
        return s.length() > max ? s.substring(0, max) : s;
    }

    static JSONObject parse(String json) {
        if (json == null || json.isEmpty()) return null;
        try { return new JSONObject(json); } catch (Exception e) { return null; }
    }

    static boolean in(int v, int[] list) { for (int x : list) if (x == v) return true; return false; }

    static String datasetsFromJson(String json) {
        JSONObject o = parse(json);
        if (o == null) return new JSONObject().put("query", "").put("datasetId", "").put("selected", new JSONArray()).toString();
        ArrayList<String> sel = new ArrayList<>();
        JSONArray arr = o.optJSONArray("selected");
        if (arr != null) for (int i = 0; i < arr.length(); i++) {
            Object v = arr.opt(i);
            if (v instanceof String) sel.add((String) v);
        }
        LinkedHashSet<String> out = new LinkedHashSet<>();
        for (String s : sel) {
            String t = s.trim();
            if (t.length() > 512) t = t.substring(0, 512);
            if (!t.isEmpty()) out.add(t);
            if (out.size() == 200) break;
        }
        JSONArray a = new JSONArray();
        int n = 0;
        for (String s : out) { if (n++ == 200) break; a.put(s); }
        return new JSONObject().put("query", str(o, "query", 200)).put("datasetId", str(o, "datasetId", 200)).put("selected", a).toString();
    }

    static String trainingFromJson(String json) {
        JSONObject o = parse(json);
        String optimizer = "diode"; int chunk = 16, maxChunks = 4, cycles = 2, ckpt = 2;
        boolean recurrent = true, adaptive = true, engram = true, ngram = true, assoc = true, mtp = true, acl = true, binKv = true;
        if (o != null) {
            String opt = o.optString("optimizer", "");
            if (OPTIMIZERS.contains(opt)) optimizer = opt;
            if (o.has("chunkTokens")) { int v = o.optInt("chunkTokens", Integer.MIN_VALUE); if (in(v, CHUNK_TOKENS)) chunk = v; }
            if (o.has("maxChunks")) { int v = o.optInt("maxChunks", 4); maxChunks = v < 0 ? 4 : Math.min(v, 1_000_000); }
            if (o.has("fixedCycles")) { int v = o.optInt("fixedCycles", Integer.MIN_VALUE); if (in(v, CYCLES)) cycles = v; }
            if (o.has("checkpointEvery")) { int v = o.optInt("checkpointEvery", Integer.MIN_VALUE); if (in(v, CKPT_EVERY)) ckpt = v; }
            recurrent = o.has("recurrent") ? o.optBoolean("recurrent", true) : o.optBoolean("recurrentEnabled", true);
            adaptive = o.has("adaptive") ? o.optBoolean("adaptive", true) : o.optBoolean("adaptiveDepth", true);
            engram = o.has("engram") ? o.optBoolean("engram", true) : o.optBoolean("engramEnabled", true);
            ngram = o.has("ngram") ? o.optBoolean("ngram", true) : o.optBoolean("engramNgramEnabled", true);
            assoc = o.has("assoc") ? o.optBoolean("assoc", true) : o.optBoolean("engramAssocEnabled", true);
            mtp = o.has("mtp") ? o.optBoolean("mtp", true) : o.optBoolean("mtpEnabled", true);
            acl = o.has("acl") ? o.optBoolean("acl", true) : o.optBoolean("aclEnabled", true);
            binKv = o.has("binaryKv") ? o.optBoolean("binaryKv", true) : o.optBoolean("binaryKvCache", true);
        }
        return new JSONObject().put("optimizer", optimizer).put("chunkTokens", chunk).put("maxChunks", maxChunks)
                .put("fixedCycles", cycles).put("checkpointEvery", ckpt).put("recurrent", recurrent).put("adaptive", adaptive)
                .put("engram", engram).put("ngram", ngram).put("assoc", assoc).put("mtp", mtp).put("acl", acl).put("binaryKv", binKv).toString();
    }

    static String clampTraining(JSONObject o) {
        String optimizer = OPTIMIZERS.contains(o.optString("optimizer")) ? o.getString("optimizer") : "diode";
        int chunk = in(o.getInt("chunkTokens"), CHUNK_TOKENS) ? o.getInt("chunkTokens") : 16;
        int maxChunks = Math.min(Math.max(o.getInt("maxChunks"), 0), 1_000_000);
        int cycles = in(o.getInt("fixedCycles"), CYCLES) ? o.getInt("fixedCycles") : 2;
        int ckpt = in(o.getInt("checkpointEvery"), CKPT_EVERY) ? o.getInt("checkpointEvery") : 2;
        return new JSONObject().put("optimizer", optimizer).put("chunkTokens", chunk).put("maxChunks", maxChunks)
                .put("fixedCycles", cycles).put("checkpointEvery", ckpt).put("recurrent", o.getBoolean("recurrent"))
                .put("adaptive", o.getBoolean("adaptive")).put("engram", o.getBoolean("engram")).put("ngram", o.getBoolean("ngram"))
                .put("assoc", o.getBoolean("assoc")).put("mtp", o.getBoolean("mtp")).put("acl", o.getBoolean("acl"))
                .put("binaryKv", o.getBoolean("binaryKv")).toString();
    }

    static String configJson(String trainingFormJson, double flipScale) {
        JSONObject c = new JSONObject(clampTraining(new JSONObject(trainingFormJson)));
        boolean engram = c.getBoolean("engram"), ngram = c.getBoolean("ngram"), assoc = c.getBoolean("assoc");
        return new JSONObject().put("optimizer", c.getString("optimizer")).put("flipScale", flipScale)
                .put("recurrentEnabled", c.getBoolean("recurrent")).put("adaptiveDepth", c.getBoolean("adaptive"))
                .put("fixedCycles", c.getInt("fixedCycles")).put("maxCycles", 4)
                .put("engramEnabled", engram).put("engramNgramEnabled", engram && ngram).put("engramAssocEnabled", engram && ngram && assoc)
                .put("mtpEnabled", c.getBoolean("mtp")).put("aclEnabled", c.getBoolean("acl")).put("binaryKvCache", c.getBoolean("binaryKv")).toString();
    }

    static String extrasFromJson(String json) {
        JSONObject o = parse(json);
        if (o == null) return new JSONObject().put("tokenKey", "").put("prompt", "The quick brown fox").put("scope", 0).put("domain", 0).put("maxTokens", 8).toString();
        String tokenKey = str(o, "tokenKey", 1024);
        Object pv = o.opt("prompt");
        String prompt = pv instanceof String ? (String) pv : "The quick brown fox";
        if (prompt.length() > 2048) prompt = prompt.substring(0, 2048);
        int scope = 0, domain = 0, maxTokens = 8;
        if (o.has("scope")) { int v = o.optInt("scope", -1); if (v >= 0 && v < 6) scope = v; }
        if (o.has("domain")) { int v = o.optInt("domain", -1); if (v >= 0 && v < 2) domain = v; }
        if (o.has("maxTokens")) { int v = o.optInt("maxTokens", 8); maxTokens = v < 1 ? 8 : Math.min(v, 64); }
        return new JSONObject().put("tokenKey", tokenKey).put("prompt", prompt).put("scope", scope).put("domain", domain).put("maxTokens", maxTokens).toString();
    }

    static String clampExtras(JSONObject o) {
        String key = o.getString("tokenKey").trim();
        if (key.length() > 1024) key = key.substring(0, 1024);
        String prompt = o.getString("prompt");
        if (prompt.length() > 2048) prompt = prompt.substring(0, 2048);
        int scope = o.getInt("scope"); if (scope < 0 || scope >= 6) scope = 0;
        int domain = o.getInt("domain"); if (domain < 0 || domain >= 2) domain = 0;
        int maxTokens = Math.min(Math.max(o.getInt("maxTokens"), 1), 64);
        return new JSONObject().put("tokenKey", key).put("prompt", prompt).put("scope", scope).put("domain", domain).put("maxTokens", maxTokens).toString();
    }

    static String vocabFromJson(String json) {
        JSONObject o = parse(json);
        String key = ""; int idx = 1;
        if (o != null) {
            key = str(o, "sourceKey", 1024);
            if (o.has("sampleIndex")) { int v = o.optInt("sampleIndex", -1); if (v >= 0 && v < 4) idx = v; }
        }
        return new JSONObject().put("sourceKey", key).put("sampleIndex", idx).toString();
    }

    static String clampVocab(JSONObject o) {
        String key = o.getString("sourceKey").trim();
        if (key.length() > 1024) key = key.substring(0, 1024);
        int idx = Math.min(Math.max(o.getInt("sampleIndex"), 0), 3);
        return new JSONObject().put("sourceKey", key).put("sampleIndex", idx).toString();
    }

    static boolean expIdOk(int id) { return id >= 1 && id <= 13; }

    static String experimentFromJson(String json) {
        JSONObject o = parse(json);
        int expId = 1, chunks = 4, chunkTokens = 16; String fileA = "", fileB = "";
        if (o != null) {
            if (o.has("expId")) { int v = o.optInt("expId", 1); if (expIdOk(v)) expId = v; }
            if (o.has("chunks")) { int v = o.optInt("chunks", 4); chunks = v < 1 ? 4 : Math.min(v, 256); }
            if (o.has("chunkTokens")) { int v = o.optInt("chunkTokens", 16); if (v == 8 || v == 16 || v == 24 || v == 32) chunkTokens = v; }
            fileA = str(o, "fileA", 1024);
            fileB = str(o, "fileB", 1024);
        }
        return new JSONObject().put("expId", expId).put("chunks", chunks).put("chunkTokens", chunkTokens).put("fileA", fileA).put("fileB", fileB).toString();
    }

    static String clampExperiment(JSONObject o) {
        int expId = expIdOk(o.getInt("expId")) ? o.getInt("expId") : 1;
        int chunks = Math.min(Math.max(o.getInt("chunks"), 1), 256);
        int ct = o.getInt("chunkTokens"); if (ct != 8 && ct != 16 && ct != 24 && ct != 32) ct = 16;
        String a = o.getString("fileA").trim(); if (a.length() > 1024) a = a.substring(0, 1024);
        String b = o.getString("fileB").trim(); if (b.length() > 1024) b = b.substring(0, 1024);
        return new JSONObject().put("expId", expId).put("chunks", chunks).put("chunkTokens", ct).put("fileA", a).put("fileB", b).toString();
    }

    /** One run of the workload; returns the six digest lines joined with '\n'. */
    static String run() {
        String d = datasetsFromJson(datasetsFromJson(datasetsFromJson(DATASETS)));
        String t = clampTraining(new JSONObject(trainingFromJson(trainingFromJson(TRAINING))));
        String cfg = configJson(t, FLIP);
        String x = clampExtras(new JSONObject(extrasFromJson(extrasFromJson(EXTRAS))));
        String v = clampVocab(new JSONObject(vocabFromJson(vocabFromJson(VOCAB))));
        String e = clampExperiment(new JSONObject(experimentFromJson(experimentFromJson(EXPERIMENT))));
        return digest(d, t, cfg, x, v, e);
    }

    static String hex(byte[] b) {
        StringBuilder sb = new StringBuilder();
        for (byte x : b) sb.append(String.format("%02x", x));
        return sb.toString();
    }

    static String list(JSONObject o, String key, String[] names) {
        StringBuilder sb = new StringBuilder();
        for (String n : names) sb.append('|').append(o.get(n));
        return sb.toString();
    }

    static String digest(String d, String t, String cfg, String x, String v, String e) {
        JSONObject dO = new JSONObject(d), tO = new JSONObject(t), cO = new JSONObject(cfg), xO = new JSONObject(x), vO = new JSONObject(v), eO = new JSONObject(e);
        JSONArray sel = dO.getJSONArray("selected");
        StringBuilder text = new StringBuilder();
        text.append("datasets|").append(dO.getString("query")).append('|').append(dO.getString("datasetId"));
        for (int i = 0; i < sel.length(); i++) text.append('|').append(sel.getString(i));
        text.append("\ntraining").append(list(tO, "", new String[]{"optimizer", "chunkTokens", "maxChunks", "fixedCycles", "checkpointEvery", "recurrent", "adaptive", "engram", "ngram", "assoc", "mtp", "acl", "binaryKv"}));
        text.append("\nconfig|").append(cO.getString("optimizer")).append('|').append(String.format(Locale.ROOT, "%.2f", cO.getDouble("flipScale")));
        for (String n : new String[]{"recurrentEnabled", "adaptiveDepth", "fixedCycles", "maxCycles", "engramEnabled", "engramNgramEnabled", "engramAssocEnabled", "mtpEnabled", "aclEnabled", "binaryKvCache"}) {
            text.append('|').append(cO.get(n));
        }
        text.append("\nextras").append(list(xO, "", new String[]{"tokenKey", "prompt", "scope", "domain", "maxTokens"}));
        text.append("\nvocab").append(list(vO, "", new String[]{"sourceKey", "sampleIndex"}));
        text.append("\nexperiment").append(list(eO, "", new String[]{"expId", "chunks", "chunkTokens", "fileA", "fileB"}));
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return hex(md.digest(text.toString().getBytes(StandardCharsets.UTF_8)));
        } catch (Exception ex) { throw new RuntimeException(ex); }
    }

    public static void main(String[] args) {
        int runs = 200;
        String last = "";
        for (int i = 0; i < 40; i++) last = run();
        long best = Long.MAX_VALUE; long sum = 0;
        for (int i = 0; i < runs; i++) {
            long t = System.nanoTime();
            last = run();
            long ns = System.nanoTime() - t;
            best = Math.min(best, ns); sum += ns;
        }
        System.out.printf("Java org.json forms: mean %.3f ms, best %.3f ms%n", sum / runs / 1e6, best / 1e6);
        System.out.println("  digest " + last);
    }
}
