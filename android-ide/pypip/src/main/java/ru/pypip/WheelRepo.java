package ru.pypip;

import android.content.Context;
import android.content.res.AssetManager;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Finds, downloads and caches prebuilt Android wheels for the Python
 * interpreter used by PyIDE.
 */
final class WheelRepo {

    private static final Pattern WHEEL_NAME = Pattern.compile(
            "^([A-Za-z0-9_.]+)-([A-Za-z0-9_.!+]+)(?:-(\\d[^-]*))?-([^-]+)-([^-]+)-([^-]+)\\.whl$");
    private static final Pattern ANDROID_PLATFORM = Pattern.compile("^android_(\\d+)_(.+)$");
    private static final Pattern HREF_WHEEL = Pattern.compile("href=\"([^\"]+\\.whl)\"");

    private static final class Candidate {
        String filename;
        String url;
        String sha256 = "";
        String version;
        int score;
        int api = 0;
        String build = "";
    }

    private static final String USER_AGENT = "PyPIP/3.0 (Android)";
    private static final long INDEX_TTL_MS = 60L * 60L * 1000L;

    private final Context context;
    private final File cacheDir;
    private final File indexCacheDir;
    private String pythonTag = "315";
    private long cacheLimitMb = 500;
    private final List<JSONObject> indexes = new ArrayList<>();

    WheelRepo(Context context) {
        this.context = context.getApplicationContext();
        this.cacheDir = new File(this.context.getFilesDir(), "wheels");
        this.cacheDir.mkdirs();
        this.indexCacheDir = new File(this.cacheDir, "index");
        loadConfig();
    }

    private void loadConfig() {
        try {
            AssetManager assets = context.getAssets();
            try (InputStream in = assets.open("pypip.json")) {
                ByteArrayOutputStream buffer = new ByteArrayOutputStream();
                byte[] chunk = new byte[4096];
                int n;
                while ((n = in.read(chunk)) > 0) {
                    buffer.write(chunk, 0, n);
                }
                JSONObject cfg = new JSONObject(new String(buffer.toByteArray(), StandardCharsets.UTF_8));
                if (cfg.has("python")) {
                    pythonTag = cfg.optString("python", "315");
                }
                cacheLimitMb = Math.max(50L, cfg.optLong("cache_limit_mb", 500L));
                JSONArray list = cfg.optJSONArray("indexes");
                if (list != null) {
                    for (int i = 0; i < list.length(); i++) {
                        indexes.add(list.getJSONObject(i));
                    }
                }
            }
        } catch (Exception ignored) {
        }
        if (indexes.isEmpty()) {
            try {
                indexes.add(new JSONObject()
                        .put("type", "pypi_json")
                        .put("url", "https://pypi.org/pypi/{name}/json"));
            } catch (Exception ignored) {
            }
        }
    }

    String pythonTag() {
        return pythonTag;
    }

    File cacheDir() {
        return cacheDir;
    }

    JSONObject resolve(String name, String versionReq, String abi, int api, String py) {
        JSONObject res = new JSONObject();
        try {
            if (name == null || name.trim().isEmpty()) {
                return res.put("ok", false).put("error", "Package name is empty");
            }
            if (py == null || py.isEmpty()) {
                py = pythonTag;
            }
            String wantDist = normalize(name);
            String wantAbi = normalizeAbi(abi);
            String wantVersion = requestedVersion(versionReq);

            String matchedIndex = "cache";
            Candidate best = pickBest(cachedCandidates(wantDist, wantVersion, wantAbi, api), py);
            if (best != null) {
                best.url = new File(cacheDir, best.filename).getAbsolutePath();
            }
            if (best == null) {
                List<Candidate> all = new ArrayList<>();
                List<String> tried = new ArrayList<>();
                for (JSONObject index : indexes) {
                    String type = index.optString("type", "");
                    String url = index.optString("url", "").replace("{name}", name.toLowerCase(Locale.ROOT));
                    tried.add(url);
                    try {
                        if ("pypi_json".equals(type)) {
                            collectFromPypi(url, wantDist, wantVersion, wantAbi, api, all);
                        } else if ("html_listing".equals(type)) {
                            collectFromListing(url, wantDist, wantVersion, wantAbi, api, all);
                        }
                    } catch (Exception ignored) {
                    }
                    best = pickBest(all, py);
                    if (best != null) {
                        matchedIndex = url;
                        break;
                    }
                }
                if (best == null) {
                    return res.put("ok", false)
                            .put("error", "No compatible Android wheel for " + name
                                    + (versionReq == null || versionReq.isEmpty() ? "" : " " + versionReq)
                                    + " (Python " + py + ", ABI " + abi + ", API " + api + ")")
                            .put("tried", new JSONArray(tried));
                }
                File target = new File(cacheDir, best.filename);
                if (!best.url.startsWith("file:") && new File(best.url).isFile()) {
                    target = new File(best.url);
                } else {
                    download(best.url, target, best.sha256);
                }
                best = candidateFromFile(target, wantDist, wantVersion, wantAbi, api, py);
                if (best == null) {
                    return res.put("ok", false).put("error", "Downloaded wheel is not compatible");
                }
                best.url = target.getAbsolutePath();
                pruneCache();
            }
            File file = new File(cacheDir, best.filename);
            if (!file.isFile() && best.url != null) {
                file = new File(best.url);
            }
            touch(file);
            return res.put("ok", true)
                    .put("file", file.getAbsolutePath())
                    .put("filename", best.filename)
                    .put("version", best.version)
                    .put("abi", wantAbi)
                    .put("api", api)
                    .put("index", matchedIndex)
                    .put("kind", best.score >= 3 ? "native" : "pure")
                    .put("sha256", sha256File(file));
        } catch (Exception exc) {
            try {
                return res.put("ok", false).put("error", String.valueOf(exc.getMessage()));
            } catch (Exception ignored) {
                return res;
            }
        }
    }

    JSONObject listCache() {
        JSONObject res = new JSONObject();
        try {
            JSONArray arr = new JSONArray();
            long total = 0;
            File[] files = cacheDir.listFiles();
            if (files != null) {
                for (File f : files) {
                    if (f.isFile() && f.getName().endsWith(".whl")) {
                        arr.put(f.getName());
                        total += f.length();
                    }
                }
            }
            return res.put("ok", true).put("wheels", arr)
                    .put("count", arr.length()).put("size", total);
        } catch (Exception exc) {
            return res;
        }
    }

    JSONObject stats() {
        JSONObject res = new JSONObject();
        try {
            File[] files = cacheDir.listFiles();
            int wheels = 0;
            long wheelBytes = 0;
            if (files != null) {
                for (File f : files) {
                    if (f.isFile() && f.getName().endsWith(".whl")) {
                        wheels++;
                        wheelBytes += f.length();
                    }
                }
            }
            int indexEntries = 0;
            File[] idx = indexCacheDir.listFiles();
            if (idx != null) {
                for (File f : idx) {
                    if (f.isFile() && f.getName().endsWith(".body")) {
                        indexEntries++;
                    }
                }
            }
            return res.put("ok", true)
                    .put("wheels", wheels)
                    .put("size", wheelBytes)
                    .put("limit_mb", cacheLimitMb)
                    .put("limit", cacheLimitMb * 1024L * 1024L)
                    .put("index_entries", indexEntries)
                    .put("cache", cacheDir.getAbsolutePath());
        } catch (Exception exc) {
            return res;
        }
    }

    JSONObject clearCache() {
        JSONObject res = new JSONObject();
        try {
            int count = 0;
            long freed = 0;
            File[] files = cacheDir.listFiles();
            if (files != null) {
                for (File f : files) {
                    freed += deleteTree(f);
                    count++;
                }
            }
            cacheDir.mkdirs();
            return res.put("ok", true).put("removed", count).put("freed", freed);
        } catch (Exception exc) {
            return res;
        }
    }

    private static long deleteTree(File file) {
        long bytes = 0;
        if (file.isDirectory()) {
            File[] children = file.listFiles();
            if (children != null) {
                for (File child : children) {
                    bytes += deleteTree(child);
                }
            }
        } else {
            bytes += file.length();
        }
        file.delete();
        return bytes;
    }

    private void touch(File file) {
        if (file != null && file.isFile()) {
            file.setLastModified(System.currentTimeMillis());
        }
    }

    /** Removes the least recently used wheels until the cache fits its limit. */
    private void pruneCache() {
        File[] files = cacheDir.listFiles();
        if (files == null) {
            return;
        }
        List<File> wheels = new ArrayList<>();
        long total = 0;
        for (File f : files) {
            if (f.isFile() && f.getName().endsWith(".whl")) {
                wheels.add(f);
                total += f.length();
            }
        }
        long limit = cacheLimitMb * 1024L * 1024L;
        if (total <= limit) {
            return;
        }
        wheels.sort((a, b) -> Long.compare(a.lastModified(), b.lastModified()));
        for (File f : wheels) {
            if (total <= limit) {
                break;
            }
            long size = f.length();
            if (f.delete()) {
                total -= size;
            }
        }
    }

    // ---- Available versions / search ----

    JSONObject versions(String name, String abi, int api, String py) {
        JSONObject res = new JSONObject();
        try {
            if (name == null || name.trim().isEmpty()) {
                return res.put("ok", false).put("error", "Package name is empty");
            }
            if (py == null || py.isEmpty()) {
                py = pythonTag;
            }
            String wantDist = normalize(name);
            String wantAbi = normalizeAbi(abi);
            String url = "https://pypi.org/pypi/" + name.trim().toLowerCase(Locale.ROOT) + "/json";
            JSONObject root = new JSONObject(getTextCached(url));
            JSONObject releases = root.optJSONObject("releases");
            JSONArray out = new JSONArray();
            List<String> seen = new ArrayList<>();
            if (releases != null) {
                for (java.util.Iterator<String> it = releases.keys(); it.hasNext(); ) {
                    String ver = it.next();
                    JSONArray files = releases.optJSONArray(ver);
                    if (files == null) {
                        continue;
                    }
                    List<Candidate> list = new ArrayList<>();
                    for (int i = 0; i < files.length(); i++) {
                        JSONObject entry = files.optJSONObject(i);
                        if (entry == null || entry.optBoolean("yanked", false)) {
                            continue;
                        }
                        String filename = entry.optString("filename", "");
                        Candidate c = parseCandidate(filename);
                        if (c == null) {
                            continue;
                        }
                        if (!normalize(filename.substring(0, filename.indexOf('-'))).equals(wantDist)) {
                            continue;
                        }
                        List<Candidate> probe = new ArrayList<>();
                        if (!matchesPlatform(c, wantAbi, api, probe)) {
                            continue;
                        }
                        list.add(c);
                    }
                    Candidate best = pickBest(list, py);
                    if (best != null) {
                        JSONObject row = new JSONObject();
                        row.put("version", ver);
                        row.put("filename", best.filename);
                        row.put("kind", best.score >= 3 ? "native" : "pure");
                        out.put(row);
                        seen.add(ver);
                    }
                }
            }
            // Sort newest first.
            List<JSONObject> sorted = new ArrayList<>();
            for (int i = 0; i < out.length(); i++) {
                sorted.add(out.getJSONObject(i));
            }
            sorted.sort((a, b) -> compareVersions(b.optString("version", ""),
                    a.optString("version", "")));
            JSONArray ordered = new JSONArray();
            for (int i = 0; i < sorted.size() && i < 40; i++) {
                ordered.put(sorted.get(i));
            }
            return res.put("ok", true).put("name", name).put("python", py)
                    .put("abi", wantAbi).put("api", api).put("versions", ordered);
        } catch (Exception exc) {
            try {
                return res.put("ok", false).put("error", String.valueOf(exc.getMessage()));
            } catch (Exception ignored) {
                return res;
            }
        }
    }

    // ---- Source distributions ----

    JSONObject source(String name, String versionReq) {
        JSONObject res = new JSONObject();
        try {
            if (name == null || name.trim().isEmpty()) {
                return res.put("ok", false).put("error", "Package name is empty");
            }
            String url = "https://pypi.org/pypi/" + name.trim().toLowerCase(Locale.ROOT) + "/json";
            JSONObject root = new JSONObject(getTextCached(url));
            String want = requestedVersion(versionReq);
            JSONArray files;
            if (want != null) {
                JSONObject releases = root.optJSONObject("releases");
                files = releases != null ? releases.optJSONArray(want) : null;
                if (files == null) {
                    return res.put("ok", false)
                            .put("error", "Version " + want + " not found for " + name);
                }
            } else {
                files = root.optJSONArray("urls");
            }
            if (files == null) {
                return res.put("ok", false).put("error", "No files for " + name);
            }
            String bestName = "";
            String bestUrl = "";
            String bestSha = "";
            for (int i = 0; i < files.length(); i++) {
                JSONObject entry = files.optJSONObject(i);
                if (entry == null || entry.optBoolean("yanked", false)) {
                    continue;
                }
                if (!"sdist".equals(entry.optString("packagetype", ""))) {
                    continue;
                }
                String fn = entry.optString("filename", "");
                String u = entry.optString("url", "");
                if (fn.isEmpty() || u.isEmpty()) {
                    continue;
                }
                String sha = "";
                JSONObject digests = entry.optJSONObject("digests");
                if (digests != null) {
                    sha = digests.optString("sha256", "");
                }
                boolean tar = fn.endsWith(".tar.gz");
                if (bestName.isEmpty() || (tar && !bestName.endsWith(".tar.gz"))) {
                    bestName = fn;
                    bestUrl = u;
                    bestSha = sha;
                }
            }
            if (bestName.isEmpty()) {
                return res.put("ok", false)
                        .put("error", "No source archive for " + name
                                + (want != null ? " " + want : ""));
            }
            File dir = new File(context.getFilesDir(), "sdists");
            if (!dir.isDirectory()) {
                dir.mkdirs();
            }
            File target = new File(dir, bestName);
            download(bestUrl, target, bestSha);
            String version = want;
            if (version == null || version.isEmpty()) {
                version = root.optJSONObject("info") != null
                        ? root.optJSONObject("info").optString("version", "") : "";
            }
            return res.put("ok", true)
                    .put("file", target.getAbsolutePath())
                    .put("filename", bestName)
                    .put("version", version)
                    .put("sha256", sha256File(target));
        } catch (Exception exc) {
            try {
                return res.put("ok", false).put("error", String.valueOf(exc.getMessage()));
            } catch (Exception ignored) {
                return res;
            }
        }
    }

    // ---- Candidate collection ----

    private List<Candidate> cachedCandidates(String wantDist, String wantVersion,
                                             String wantAbi, int api) {
        List<Candidate> out = new ArrayList<>();
        File[] files = cacheDir.listFiles();
        if (files == null) {
            return out;
        }
        for (File f : files) {
            if (!f.isFile() || !f.getName().endsWith(".whl")) {
                continue;
            }
            Candidate c = parseCandidate(f.getName());
            if (c == null) {
                continue;
            }
            if (!normalize(c.filename.substring(0, c.filename.indexOf('-'))).equals(wantDist)) {
                continue;
            }
            if (wantVersion != null && !wantVersion.equals(normalizeVersion(c.version))) {
                continue;
            }
            if (!matchesPlatform(c, wantAbi, api, out)) {
                continue;
            }
            c.url = f.getAbsolutePath();
            out.add(c);
        }
        return out;
    }

    private Candidate candidateFromFile(File file, String wantDist, String wantVersion,
                                        String wantAbi, int api, String py) {
        List<Candidate> list = new ArrayList<>();
        Candidate c = parseCandidate(file.getName());
        if (c == null) {
            return null;
        }
        if (!normalize(c.filename.substring(0, c.filename.indexOf('-'))).equals(wantDist)) {
            return null;
        }
        if (wantVersion != null && !wantVersion.equals(normalizeVersion(c.version))) {
            return null;
        }
        if (!matchesPlatform(c, wantAbi, api, list) || !matchesPython(c.filename, py)) {
            return null;
        }
        return c;
    }

    private void collectFromPypi(String url, String wantDist, String wantVersion,
                                 String wantAbi, int api, List<Candidate> out) throws Exception {
        JSONObject root = new JSONObject(getTextCached(url));
        JSONArray files = null;
        JSONObject releases = root.optJSONObject("releases");
        if (wantVersion != null && releases != null && releases.has(wantVersion)) {
            files = releases.optJSONArray(wantVersion);
        }
        if (files == null) {
            files = root.optJSONArray("urls");
        }
        if (files == null) {
            return;
        }
        for (int i = 0; i < files.length(); i++) {
            JSONObject entry = files.optJSONObject(i);
            if (entry == null) {
                continue;
            }
            if (entry.optBoolean("yanked", false)) {
                continue;
            }
            String filename = entry.optString("filename", "");
            if (filename.isEmpty()) {
                continue;
            }
            Candidate c = parseCandidate(filename);
            if (c == null) {
                continue;
            }
            if (!normalize(filename.substring(0, filename.indexOf('-'))).equals(wantDist)) {
                continue;
            }
            if (wantVersion != null && !wantVersion.equals(normalizeVersion(c.version))) {
                continue;
            }
            List<Candidate> probe = new ArrayList<>();
            if (!matchesPlatform(c, wantAbi, api, probe)) {
                continue;
            }
            c.url = entry.optString("url", "");
            JSONObject digests = entry.optJSONObject("digests");
            if (digests != null) {
                c.sha256 = digests.optString("sha256", "");
            }
            if (c.url.isEmpty()) {
                continue;
            }
            out.add(c);
        }
    }

    private void collectFromListing(String url, String wantDist, String wantVersion,
                                    String wantAbi, int api, List<Candidate> out) throws Exception {
        String base = getTextCached(url);
        Matcher m = HREF_WHEEL.matcher(base);
        URL baseUrl = new URL(url);
        while (m.find()) {
            String href = m.group(1);
            String filename = href.substring(href.lastIndexOf('/') + 1);
            Candidate c = parseCandidate(filename);
            if (c == null) {
                continue;
            }
            if (!normalize(filename.substring(0, filename.indexOf('-'))).equals(wantDist)) {
                continue;
            }
            if (wantVersion != null && !wantVersion.equals(normalizeVersion(c.version))) {
                continue;
            }
            List<Candidate> probe = new ArrayList<>();
            if (!matchesPlatform(c, wantAbi, api, probe)) {
                continue;
            }
            c.url = href.startsWith("http") ? href : new URL(baseUrl, href).toString();
            out.add(c);
        }
    }

    private Candidate pickBest(List<Candidate> all, String py) {
        Candidate best = null;
        for (Candidate c : all) {
            if (!matchesPython(c.filename, py)) {
                continue;
            }
            if (best == null || better(c, best)) {
                best = c;
            }
        }
        return best;
    }

    private boolean better(Candidate a, Candidate b) {
        if (a.score != b.score) {
            return a.score > b.score;
        }
        int cmp = compareVersions(a.version, b.version);
        if (cmp != 0) {
            return cmp > 0;
        }
        if (a.api != b.api) {
            return a.api > b.api;
        }
        return a.build.compareTo(b.build) > 0;
    }

    private Candidate parseCandidate(String filename) {
        Matcher m = WHEEL_NAME.matcher(filename);
        if (!m.matches()) {
            return null;
        }
        Candidate c = new Candidate();
        c.filename = filename;
        c.version = m.group(2);
        c.build = m.group(3) != null ? m.group(3) : "";
        return c;
    }

    private boolean matchesPython(String filename, String py) {
        Matcher m = WHEEL_NAME.matcher(filename);
        if (!m.matches()) {
            return false;
        }
        String pyTag = m.group(4);
        String abiTag = m.group(5);
        for (String p : pyTag.split("\\.")) {
            if (p.equals("cp" + py) && abiTag.equals("cp" + py)) {
                return true;
            }
            if ((p.equals("py3") || p.equals("py" + py)) && abiTag.equals("none")) {
                return true;
            }
            if ((p.equals("cp3") || p.equals("cp" + py)) && abiTag.equals("abi3")) {
                return true;
            }
        }
        return false;
    }

    private boolean matchesPlatform(Candidate c, String wantAbi, int api, List<Candidate> probe) {
        Matcher m = WHEEL_NAME.matcher(c.filename);
        if (!m.matches()) {
            return false;
        }
        String abiTag = m.group(5);
        String plat = m.group(6);
        for (String p : plat.split("\\.")) {
            if (p.equals("any")) {
                c.score = 1;
                probe.add(c);
                return true;
            }
            Matcher pm = ANDROID_PLATFORM.matcher(p);
            if (!pm.matches()) {
                continue;
            }
            int wheelApi;
            try {
                wheelApi = Integer.parseInt(pm.group(1));
            } catch (Exception e) {
                continue;
            }
            String wheelAbi = normalizeAbi(pm.group(2));
            if (wheelAbi.equals(wantAbi) && wheelApi <= api) {
                // Native Android wheels are preferred over pure-Python ones.
                boolean nativeTag = abiTag.startsWith("cp") || abiTag.equals("abi3");
                c.score = nativeTag && !abiTag.equals("none") ? 3 : 2;
                c.api = wheelApi;
                probe.add(c);
                return true;
            }
        }
        return false;
    }

    // ---- Network ----

    private static String urlHash(String url) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return hex(md.digest(url.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception exc) {
            return Integer.toHexString(url.hashCode());
        }
    }

    private static String readAll(File file) throws Exception {
        try (InputStream in = new FileInputStream(file)) {
            ByteArrayOutputStream buffer = new ByteArrayOutputStream();
            byte[] chunk = new byte[8192];
            int n;
            while ((n = in.read(chunk)) > 0) {
                buffer.write(chunk, 0, n);
            }
            return new String(buffer.toByteArray(), StandardCharsets.UTF_8);
        }
    }

    private static void writeAll(File file, String text) throws Exception {
        try (FileOutputStream out = new FileOutputStream(file)) {
            out.write(text.getBytes(StandardCharsets.UTF_8));
        }
    }

    /** Fetches a text index with ETag caching. Uses the cache when offline. */
    private String getTextCached(String url) throws Exception {
        if (!indexCacheDir.isDirectory()) {
            indexCacheDir.mkdirs();
        }
        String hash = urlHash(url);
        File bodyFile = new File(indexCacheDir, hash + ".body");
        File metaFile = new File(indexCacheDir, hash + ".meta");
        String etag = "";
        long savedAt = 0L;
        String cached = null;
        if (bodyFile.isFile()) {
            try {
                cached = readAll(bodyFile);
            } catch (Exception ignored) {
            }
        }
        if (metaFile.isFile()) {
            try {
                String[] lines = readAll(metaFile).split("\\n", 2);
                etag = lines.length > 0 ? lines[0].trim() : "";
                savedAt = lines.length > 1 ? Long.parseLong(lines[1].trim()) : 0L;
            } catch (Exception ignored) {
            }
        }
        if (cached != null && System.currentTimeMillis() - savedAt < INDEX_TTL_MS) {
            return cached;
        }
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setConnectTimeout(20000);
            conn.setReadTimeout(60000);
            conn.setInstanceFollowRedirects(true);
            conn.setRequestProperty("User-Agent", USER_AGENT);
            if (!etag.isEmpty()) {
                conn.setRequestProperty("If-None-Match", etag);
            }
            int code = conn.getResponseCode();
            if (code == 304 && cached != null) {
                writeAll(metaFile, etag + "\n" + System.currentTimeMillis());
                return cached;
            }
            if (code != 200) {
                throw new Exception("HTTP " + code + " for " + url);
            }
            String text;
            try (InputStream in = conn.getInputStream()) {
                ByteArrayOutputStream buffer = new ByteArrayOutputStream();
                byte[] chunk = new byte[8192];
                int n;
                while ((n = in.read(chunk)) > 0) {
                    buffer.write(chunk, 0, n);
                }
                text = new String(buffer.toByteArray(), StandardCharsets.UTF_8);
            }
            String newTag = conn.getHeaderField("ETag");
            writeAll(bodyFile, text);
            writeAll(metaFile, (newTag != null ? newTag : "") + "\n"
                    + System.currentTimeMillis());
            return text;
        } catch (Exception exc) {
            if (cached != null && savedAt > 0L) {
                return cached;
            }
            throw exc;
        } finally {
            if (conn != null) {
                conn.disconnect();
            }
        }
    }

    private String getText(String url) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
        conn.setConnectTimeout(20000);
        conn.setReadTimeout(60000);
        conn.setInstanceFollowRedirects(true);
        conn.setRequestProperty("User-Agent", USER_AGENT);
        try {
            int code = conn.getResponseCode();
            if (code != 200) {
                throw new Exception("HTTP " + code + " for " + url);
            }
            try (InputStream in = conn.getInputStream()) {
                ByteArrayOutputStream buffer = new ByteArrayOutputStream();
                byte[] chunk = new byte[8192];
                int n;
                while ((n = in.read(chunk)) > 0) {
                    buffer.write(chunk, 0, n);
                }
                return new String(buffer.toByteArray(), StandardCharsets.UTF_8);
            }
        } finally {
            conn.disconnect();
        }
    }

    private void download(String url, File target, String sha256) throws Exception {
        File tmp = new File(target.getParentFile(), target.getName() + ".part");
        HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
        conn.setConnectTimeout(20000);
        conn.setReadTimeout(180000);
        conn.setInstanceFollowRedirects(true);
        conn.setRequestProperty("User-Agent", USER_AGENT);
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        try {
            int code = conn.getResponseCode();
            if (code != 200) {
                throw new Exception("HTTP " + code + " for " + url);
            }
            try (InputStream in = conn.getInputStream();
                 FileOutputStream out = new FileOutputStream(tmp)) {
                byte[] buf = new byte[32768];
                int n;
                while ((n = in.read(buf)) > 0) {
                    out.write(buf, 0, n);
                    md.update(buf, 0, n);
                }
            }
        } finally {
            conn.disconnect();
        }
        if (sha256 != null && !sha256.isEmpty()) {
            String actual = hex(md.digest());
            if (!actual.equalsIgnoreCase(sha256)) {
                tmp.delete();
                throw new Exception("SHA-256 mismatch for " + target.getName());
            }
        }
        if (target.exists() && !target.delete()) {
            tmp.delete();
            throw new Exception("Cannot replace " + target.getName());
        }
        if (!tmp.renameTo(target)) {
            tmp.delete();
            throw new Exception("Cannot save " + target.getName());
        }
    }

    private String sha256File(File file) {
        try (InputStream in = new FileInputStream(file)) {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] buf = new byte[32768];
            int n;
            while ((n = in.read(buf)) > 0) {
                md.update(buf, 0, n);
            }
            return hex(md.digest());
        } catch (Exception exc) {
            return "";
        }
    }

    private static String hex(byte[] bytes) {
        StringBuilder sb = new StringBuilder();
        for (byte b : bytes) {
            sb.append(String.format("%02x", b & 0xff));
        }
        return sb.toString();
    }

    // ---- Helpers ----

    private static String normalize(String name) {
        return name.trim().toLowerCase(Locale.ROOT).replaceAll("[-_.]+", "-");
    }

    private static String normalizeAbi(String abi) {
        if (abi == null) {
            return "";
        }
        return abi.trim().toLowerCase(Locale.ROOT).replace('-', '_');
    }

    private static String normalizeVersion(String v) {
        return v == null ? "" : v.trim().replace('_', '-');
    }

    /** Returns an exact version to look for, or null for "any version". */
    private static String requestedVersion(String req) {
        if (req == null) {
            return null;
        }
        String r = req.trim();
        if (r.startsWith("==")) {
            r = r.substring(2).trim();
        }
        if (r.matches("^[0-9][0-9A-Za-z.+!_-]*$")) {
            return r;
        }
        return null;
    }

    private static int compareVersions(String a, String b) {
        String[] pa = a.split("[._-]");
        String[] pb = b.split("[._-]");
        int len = Math.max(pa.length, pb.length);
        for (int i = 0; i < len; i++) {
            String x = i < pa.length ? pa[i] : "0";
            String y = i < pb.length ? pb[i] : "0";
            boolean xn = x.matches("\\d+");
            boolean yn = y.matches("\\d+");
            int cmp;
            if (xn && yn) {
                try {
                    cmp = Long.compare(Long.parseLong(x), Long.parseLong(y));
                } catch (Exception e) {
                    cmp = x.compareTo(y);
                }
            } else {
                cmp = x.compareTo(y);
            }
            if (cmp != 0) {
                return cmp;
            }
        }
        return 0;
    }
}
