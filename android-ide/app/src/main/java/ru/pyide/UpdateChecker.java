package ru.pyide;

import org.json.JSONArray;
import org.json.JSONObject;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;

import javax.xml.parsers.DocumentBuilderFactory;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StringReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Reads PyIDE and PyPIP releases from GitHub. */
public final class UpdateChecker {
    private static final String RELEASES_API =
            "https://api.github.com/repos/bogdangotj/PyIDE/releases?per_page=30";
    private static final String ATOM_URL =
            "https://github.com/bogdangotj/PyIDE/releases.atom";
    private static final String DOWNLOAD_URL =
            "https://github.com/bogdangotj/PyIDE/releases/download/";
    private static final String ATOM_NS =
            "http://www.w3.org/2005/Atom";
    private static final Pattern VERSION_TAG =
            Pattern.compile("^[vV]?\\d+(?:\\.\\d+)*$");
    private static final Pattern PYPIP_TAG =
            Pattern.compile("^[pP][yY][pP][iI][pP]-[vV]?(\\d+(?:\\.\\d+)*)$");

    public static final class Result {
        public String version = "";
        public String notes = "";
        public String apkUrl = "";
        public String pageUrl = "";
        public String error = null;
        public boolean isPypip = false;
        /** Asset name → download URL. */
        public Map<String, String> assets = new LinkedHashMap<>();
    }

    /** Steps from the installed version to the latest release. */
    public static final class Plan {
        public String error = null;
        public String localVersion = "";
        public String latestVersion = "";
        /** Newest PyIDE release on GitHub, even if it is not newer than local. */
        public String newestVersion = "";
        public Result latest = null;
        public boolean smartAvailable = false;
        public final List<String> stepFrom = new ArrayList<>();
        public final List<String> stepTo = new ArrayList<>();
        public final List<String> patchUrls = new ArrayList<>();
    }

    private UpdateChecker() {
    }

    /** Latest PyIDE release (tags like v1.7). */
    public static Result fetchLatest() {
        return fetchRelease(false, null);
    }

    /** Latest PyPIP release (tags like pypip-v3.0). */
    public static Result fetchLatestPypip() {
        return fetchRelease(true, null);
    }

    /** PyPIP release with the exact version (for example 3.0 or 2.0). */
    public static Result fetchPypipVersion(String version) {
        return fetchRelease(true, version);
    }

    /** Asset name for a patch from one PyIDE version to the next one. */
    public static String patchAssetName(String from, String to) {
        return "PyIDE-patch-" + from + "-to-" + to + ".patch";
    }

    /**
     * Builds the update plan for localVersion: finds every newer release and
     * the patch between each pair of neighbour versions.
     */
    public static Plan planUpdate(String localVersion) {
        Plan plan = new Plan();
        plan.localVersion = localVersion == null ? "" : localVersion;
        List<Result> releases = fetchAllReleases();
        if (releases.size() == 1 && releases.get(0).error != null) {
            plan.error = releases.get(0).error;
            return plan;
        }
        List<Result> sorted = new ArrayList<>(releases);
        Collections.sort(sorted, new Comparator<Result>() {
            @Override
            public int compare(Result a, Result b) {
                return compareVersions(a.version, b.version);
            }
        });
        if (!sorted.isEmpty()) {
            plan.newestVersion = sorted.get(sorted.size() - 1).version;
        }
        List<Result> newer = new ArrayList<>();
        for (Result r : sorted) {
            if (compareVersions(r.version, plan.localVersion) > 0) {
                newer.add(r);
            }
        }
        if (newer.isEmpty()) {
            return plan;
        }
        Result latest = newer.get(newer.size() - 1);
        plan.latest = latest;
        plan.latestVersion = latest.version;
        String from = plan.localVersion;
        boolean smart = true;
        for (Result r : newer) {
            String want = patchAssetName(from, r.version);
            String url = findAsset(r.assets, want);
            if (url == null) {
                smart = false;
            } else {
                plan.stepFrom.add(from);
                plan.stepTo.add(r.version);
                plan.patchUrls.add(url);
            }
            from = r.version;
        }
        plan.smartAvailable = smart && !plan.patchUrls.isEmpty();
        if (!plan.smartAvailable) {
            plan.stepFrom.clear();
            plan.stepTo.clear();
            plan.patchUrls.clear();
        }
        return plan;
    }

    private static String findAsset(Map<String, String> assets, String name) {
        if (assets == null) {
            return null;
        }
        for (Map.Entry<String, String> e : assets.entrySet()) {
            if (e.getKey().equalsIgnoreCase(name)) {
                return e.getValue();
            }
        }
        return null;
    }

    /** All PyIDE releases, newest first. On network error one Result with error. */
    public static List<Result> fetchAllReleases() {
        List<Result> api = fetchAllReleasesApi();
        if (!(api.size() == 1 && api.get(0).error != null)) {
            return api;
        }
        try {
            List<Result> atom = fetchAtomReleases();
            if (!atom.isEmpty()) {
                return atom;
            }
        } catch (Exception ignored) {
        }
        return api;
    }

    private static List<Result> fetchAllReleasesApi() {
        List<Result> out = new ArrayList<>();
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
                Result err = new Result();
                err.error = "HTTP " + code;
                out.add(err);
                return out;
            }
            String body = readBody(conn);
            JSONArray releases = new JSONArray(body);
            for (int r = 0; r < releases.length(); r++) {
                JSONObject rel = releases.optJSONObject(r);
                if (rel == null || rel.optBoolean("draft", false)
                        || rel.optBoolean("prerelease", false)) {
                    continue;
                }
                String tag = rel.optString("tag_name", "").trim();
                if (!VERSION_TAG.matcher(tag).matches()) {
                    continue;
                }
                Result res = parseRelease(rel, tag, false);
                out.add(res);
            }
            return out;
        } catch (Exception e) {
            Result err = new Result();
            err.error = e.getMessage() != null ? e.getMessage() : e.toString();
            out.add(err);
            return out;
        } finally {
            if (conn != null) {
                conn.disconnect();
            }
        }
    }

    private static String readBody(HttpURLConnection conn) throws Exception {
        StringBuilder sb = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                conn.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line).append('\n');
            }
        }
        return sb.toString();
    }

    private static Result parseRelease(JSONObject rel, String tag, boolean pypip) {
        Result out = new Result();
        out.isPypip = pypip;
        out.version = tag.startsWith("v") || tag.startsWith("V")
                ? tag.substring(1) : tag;
        out.notes = rel.optString("body", "").trim();
        out.pageUrl = rel.optString("html_url", "");
        JSONArray assets = rel.optJSONArray("assets");
        if (assets != null) {
            String prefer = pypip ? "pypip" : "pyide";
            String fallback = "";
            for (int i = 0; i < assets.length(); i++) {
                JSONObject asset = assets.optJSONObject(i);
                if (asset == null) {
                    continue;
                }
                String name = asset.optString("name", "");
                String urlStr = asset.optString("browser_download_url", "");
                if (name.isEmpty() || urlStr.isEmpty()) {
                    continue;
                }
                out.assets.put(name, urlStr);
                String lower = name.toLowerCase(Locale.ROOT);
                if (!lower.endsWith(".apk")) {
                    continue;
                }
                if (fallback.isEmpty()) {
                    fallback = urlStr;
                }
                if (lower.contains(prefer)) {
                    out.apkUrl = urlStr;
                }
            }
            if (out.apkUrl.isEmpty()) {
                out.apkUrl = fallback;
            }
        }
        return out;
    }

    private static Result fetchRelease(boolean pypip, String wantVersion) {
        Result out = fetchReleaseApi(pypip, wantVersion);
        if (out.error == null) {
            return out;
        }
        try {
            for (Result r : fetchAtomReleases()) {
                if (r.isPypip != pypip) {
                    continue;
                }
                if (wantVersion != null && !wantVersion.equals(r.version)) {
                    continue;
                }
                return r;
            }
        } catch (Exception ignored) {
        }
        return out;
    }

    private static Result fetchReleaseApi(boolean pypip, String wantVersion) {
        Result out = new Result();
        out.isPypip = pypip;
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
            JSONArray releases = new JSONArray(readBody(conn));
            JSONObject obj = null;
            String version = "";
            for (int r = 0; r < releases.length(); r++) {
                JSONObject rel = releases.optJSONObject(r);
                if (rel == null || rel.optBoolean("draft", false)
                        || rel.optBoolean("prerelease", false)) {
                    continue;
                }
                String tag = rel.optString("tag_name", "").trim();
                if (pypip) {
                    Matcher m = PYPIP_TAG.matcher(tag);
                    if (m.matches()
                            && (wantVersion == null || wantVersion.equals(m.group(1)))) {
                        obj = rel;
                        version = m.group(1);
                        break;
                    }
                } else if (VERSION_TAG.matcher(tag).matches()) {
                    obj = rel;
                    version = tag.startsWith("v") || tag.startsWith("V")
                            ? tag.substring(1) : tag;
                    break;
                }
            }
            if (obj == null) {
                out.error = pypip ? "no PyPIP release" : "no PyIDE release";
                return out;
            }
            String wanted = pypip ? "pypip-v" + version : version;
            Result parsed = parseRelease(obj, wanted, pypip);
            parsed.version = version;
            if (parsed.version.isEmpty()) {
                parsed.error = "no version";
            }
            return parsed;
        } catch (Exception e) {
            out.error = e.getMessage() != null ? e.getMessage() : e.toString();
            return out;
        } finally {
            if (conn != null) {
                conn.disconnect();
            }
        }
    }

    /** Releases from the Atom feed (no API limit, no 403). */
    private static List<Result> fetchAtomReleases() throws Exception {
        String body = httpGet(ATOM_URL, "application/atom+xml");
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setNamespaceAware(true);
        Document doc = factory.newDocumentBuilder()
                .parse(new InputSource(new StringReader(body)));
        NodeList entries = doc.getElementsByTagNameNS(ATOM_NS, "entry");
        List<Result> out = new ArrayList<>();
        for (int i = 0; i < entries.getLength(); i++) {
            Element entry = (Element) entries.item(i);
            String href = "";
            NodeList links = entry.getElementsByTagNameNS(ATOM_NS, "link");
            for (int j = 0; j < links.getLength(); j++) {
                Element link = (Element) links.item(j);
                String rel = link.getAttribute("rel");
                String value = link.getAttribute("href");
                if (value != null && !value.isEmpty()
                        && (rel == null || rel.isEmpty() || "alternate".equals(rel))) {
                    href = value;
                    break;
                }
            }
            String content = "";
            NodeList contents = entry.getElementsByTagNameNS(ATOM_NS, "content");
            if (contents.getLength() > 0) {
                content = contents.item(0).getTextContent();
            }
            Result res = atomEntryToResult(href, content);
            if (res != null) {
                out.add(res);
            }
        }
        return out;
    }

    private static Result atomEntryToResult(String href, String content) {
        if (href == null) {
            return null;
        }
        String tag = href.trim();
        while (tag.endsWith("/")) {
            tag = tag.substring(0, tag.length() - 1);
        }
        int slash = tag.lastIndexOf('/');
        if (slash >= 0) {
            tag = tag.substring(slash + 1);
        }
        if (tag.isEmpty()) {
            return null;
        }
        Result out = new Result();
        out.notes = htmlToText(content == null ? "" : content);
        out.pageUrl = href;
        if (VERSION_TAG.matcher(tag).matches()) {
            out.version = tag.startsWith("v") || tag.startsWith("V")
                    ? tag.substring(1) : tag;
            String apk = DOWNLOAD_URL + tag + "/PyIDE-release.apk";
            out.assets.put("PyIDE-release.apk", apk);
            out.apkUrl = apk;
            return out;
        }
        Matcher m = PYPIP_TAG.matcher(tag);
        if (m.matches()) {
            out.isPypip = true;
            out.version = m.group(1);
            String apk = DOWNLOAD_URL + tag + "/PyPIP-release.apk";
            out.assets.put("PyPIP-release.apk", apk);
            out.apkUrl = apk;
            return out;
        }
        return null;
    }

    private static String htmlToText(String text) {
        String s = text.replaceAll("(?i)<br\\s*/?>", "\n");
        s = s.replaceAll("(?i)<li[^>]*>", "- ");
        s = s.replaceAll("(?i)</(p|li|ul|ol|div|h\\d)>", "\n");
        s = s.replaceAll("<[^>]+>", "");
        s = s.replace("&nbsp;", " ")
                .replace("&lt;", "<").replace("&gt;", ">")
                .replace("&quot;", "\"").replace("&#39;", "'")
                .replace("&amp;", "&");
        StringBuilder sb = new StringBuilder();
        for (String line : s.split("\\r?\\n")) {
            if (line.trim().isEmpty()) {
                continue;
            }
            if (sb.length() > 0) {
                sb.append('\n');
            }
            sb.append(line.trim());
        }
        return sb.toString();
    }

    private static String httpGet(String urlStr, String accept) throws Exception {
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(urlStr).openConnection();
            conn.setConnectTimeout(10000);
            conn.setReadTimeout(10000);
            conn.setRequestProperty("Accept", accept);
            conn.setRequestProperty("User-Agent", "PyIDE-Android");
            int code = conn.getResponseCode();
            if (code != 200) {
                throw new IOException("HTTP " + code);
            }
            return readBody(conn);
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
