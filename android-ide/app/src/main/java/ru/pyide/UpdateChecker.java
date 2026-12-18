package ru.pyide;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

/** Reads the latest PyIDE release from GitHub. */
public final class UpdateChecker {
    private static final String RELEASES_API =
            "https://api.github.com/repos/bogdangotj/PyIDE/releases?per_page=30";
    private static final java.util.regex.Pattern VERSION_TAG =
            java.util.regex.Pattern.compile("^[vV]?\\d+(?:\\.\\d+)*$");

    public static final class Result {
        public String version = "";
        public String notes = "";
        public String apkUrl = "";
        public String pageUrl = "";
        public String error = null;
    }

    private UpdateChecker() {
    }

    public static Result fetchLatest() {
        Result out = new Result();
        HttpURLConnection conn = null;
        try {
            URL url = new URL(RELEASES_API);
            conn = (HttpURLConnection) url.openConnection();
            conn.setConnectTimeout(10000);
            conn.setReadTimeout(10000);
            conn.setRequestProperty("Accept", "application/vnd.github+json");
            conn.setRequestProperty("User-Agent", "PyIDE-Android");
            int code = conn.getResponseCode();
            if (code != 200) {
                out.error = "HTTP " + code;
                return out;
            }
            StringBuilder sb = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                    conn.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    sb.append(line).append('\n');
                }
            }
            JSONArray releases = new JSONArray(sb.toString());
            JSONObject obj = null;
            for (int r = 0; r < releases.length(); r++) {
                JSONObject rel = releases.optJSONObject(r);
                if (rel == null || rel.optBoolean("draft", false)
                        || rel.optBoolean("prerelease", false)) {
                    continue;
                }
                String relTag = rel.optString("tag_name", "").trim();
                if (VERSION_TAG.matcher(relTag).matches()) {
                    obj = rel;
                    break;
                }
            }
            if (obj == null) {
                out.error = "no PyIDE release";
                return out;
            }
            String tag = obj.optString("tag_name", "").trim();
            if (tag.startsWith("v") || tag.startsWith("V")) {
                tag = tag.substring(1);
            }
            out.version = tag;
            out.notes = obj.optString("body", "").trim();
            out.pageUrl = obj.optString("html_url", "");
            JSONArray assets = obj.optJSONArray("assets");
            if (assets != null) {
                String fallback = "";
                for (int i = 0; i < assets.length(); i++) {
                    JSONObject asset = assets.optJSONObject(i);
                    if (asset == null) {
                        continue;
                    }
                    String name = asset.optString("name", "");
                    String urlStr = asset.optString("browser_download_url", "");
                    String lower = name.toLowerCase(Locale.ROOT);
                    if (!lower.endsWith(".apk") || urlStr.isEmpty()) {
                        continue;
                    }
                    if (fallback.isEmpty()) {
                        fallback = urlStr;
                    }
                    if (lower.contains("pyide")) {
                        out.apkUrl = urlStr;
                        break;
                    }
                }
                if (out.apkUrl.isEmpty()) {
                    out.apkUrl = fallback;
                }
            }
            if (out.version.isEmpty()) {
                out.error = "no version";
            }
            return out;
        } catch (Exception e) {
            out.error = e.getMessage() != null ? e.getMessage() : e.toString();
            return out;
        } finally {
            if (conn != null) {
                conn.disconnect();
            }
        }
    }

    /** Returns -1 if a is older, 0 if equal, 1 if a is newer. */
    public static int compareVersions(String a, String b) {
        int[] pa = parse(a);
        int[] pb = parse(b);
        int n = Math.max(pa.length, pb.length);
        for (int i = 0; i < n; i++) {
            int x = i < pa.length ? pa[i] : 0;
            int y = i < pb.length ? pb[i] : 0;
            if (x != y) {
                return x < y ? -1 : 1;
            }
        }
        return 0;
    }

    private static int[] parse(String v) {
        if (v == null) {
            return new int[0];
        }
        String s = v.trim();
        if (s.startsWith("v") || s.startsWith("V")) {
            s = s.substring(1);
        }
        String[] parts = s.split("[^0-9]+");
        int count = 0;
        for (String p : parts) {
            if (!p.isEmpty()) {
                count++;
            }
        }
        int[] res = new int[count];
        int i = 0;
        for (String p : parts) {
            if (p.isEmpty()) {
                continue;
            }
            try {
                res[i] = Integer.parseInt(p);
            } catch (NumberFormatException e) {
                res[i] = 0;
            }
            i++;
        }
        return res;
    }
}
