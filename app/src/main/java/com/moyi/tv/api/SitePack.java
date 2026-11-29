package com.moyi.tv.api;

import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.moyi.tv.util.JarClasses;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/** 站点插件包：一个 APK 里带全部站点 jar，宿主扫描后整体注册，无需逐站转换。 */
public class SitePack {

    public static final String ACTION = "moyi.sitepack.PROVIDE";
    private static final String ASSET_DIR = "assets/sites/";
    private static final String MANIFEST = "assets/sites.json";
    private static final String META_KEY = "moyi.sitepack";

    private static final SitePack instance = new SitePack();

    private final List<Site> sites = new ArrayList<>();
    private final Map<String, String> packs = new LinkedHashMap<>();
    private boolean refreshing;

    public static SitePack get() {
        return instance;
    }

    public List<Site> sites() {
        return Collections.unmodifiableList(sites);
    }

    public Map<String, String> packs() {
        return Collections.unmodifiableMap(packs);
    }

    public int siteCount() {
        return sites.size();
    }

    public Site find(String key) {
        for (Site site : sites) if (site.key.equals(key)) return site;
        return sites.isEmpty() ? null : sites.get(0);
    }

    public void refresh(Context context) {
        if (refreshing) return;
        refreshing = true;
        new Thread(() -> {
            try {
                load(context.getApplicationContext());
            } finally {
                refreshing = false;
            }
        }, "site-pack").start();
    }

    private void load(Context context) {
        List<Site> loaded = new ArrayList<>();
        Map<String, String> found = new LinkedHashMap<>();
        PackageManager pm = context.getPackageManager();
        for (ApplicationInfo info : candidates(context, pm)) {
            try {
                List<Site> result = loadPack(context, pm, info);
                if (result.isEmpty()) continue;
                loaded.addAll(result);
                String label = String.valueOf(pm.getApplicationLabel(info));
                found.put(info.packageName, label + "（" + result.size() + " 站）");
            } catch (Throwable ignored) {
            }
        }
        synchronized (this) {
            sites.clear();
            sites.addAll(loaded);
            packs.clear();
            packs.putAll(found);
        }
    }

    private List<ApplicationInfo> candidates(Context context, PackageManager pm) {
        Map<String, ApplicationInfo> map = new LinkedHashMap<>();
        Intent probe = new Intent(ACTION).addCategory(Intent.CATEGORY_DEFAULT);
        List<ResolveInfo> resolved = pm.queryIntentActivities(probe, 0);
        for (ResolveInfo item : resolved) {
            ApplicationInfo info = item.activityInfo != null ? item.activityInfo.applicationInfo : null;
            if (info != null) map.put(info.packageName, info);
        }
        if (map.isEmpty()) {
            for (ApplicationInfo info : pm.getInstalledApplications(PackageManager.GET_META_DATA)) {
                boolean declared = info.metaData != null && info.metaData.getBoolean(META_KEY, false);
                if (!declared && !info.packageName.startsWith("moyi.sitepack")) continue;
                map.put(info.packageName, info);
            }
        }
        return new ArrayList<>(map.values());
    }

    private List<Site> loadPack(Context context, PackageManager pm, ApplicationInfo info) throws Exception {
        File apk = new File(info.sourceDir);
        File outDir = new File(context.getFilesDir(), "sitepacks/" + info.packageName);
        if (!outDir.exists() && !outDir.mkdirs()) return new ArrayList<>();
        List<Site> result = new ArrayList<>();
        Map<String, String> jarPaths = new LinkedHashMap<>();
        String manifest = "";
        try (ZipFile zip = new ZipFile(apk)) {
            java.util.Enumeration<? extends ZipEntry> entries = zip.entries();
            while (entries.hasMoreElements()) {
                ZipEntry entry = entries.nextElement();
                if (entry.isDirectory()) continue;
                String name = entry.getName();
                if (name.equals(MANIFEST)) {
                    manifest = read(zip.getInputStream(entry));
                    continue;
                }
                if (!name.startsWith(ASSET_DIR) || !name.toLowerCase().endsWith(".jar")) continue;
                String simple = name.substring(ASSET_DIR.length());
                if (simple.contains("/")) continue;
                File target = new File(outDir, simple);
                write(zip.getInputStream(entry), target);
                jarPaths.put(simple, target.getAbsolutePath());
            }
        }
        if (jarPaths.isEmpty()) return result;
        Map<String, JarMeta> metas = parseManifest(manifest);
        for (Map.Entry<String, String> entry : jarPaths.entrySet()) {
            String jarName = entry.getKey();
            String jarPath = entry.getValue();
            List<JarMeta> declared = new ArrayList<>();
            for (JarMeta meta : metas.values()) {
                if (meta.jar.isEmpty() || meta.jar.equals(jarName)) declared.add(meta);
            }
            if (!declared.isEmpty() && allMatchJar(metas, jarName)) {
                for (JarMeta meta : declared) {
                    result.add(toSite(info.packageName, meta, jarName, jarPath));
                }
                continue;
            }
            List<String> classes = JarClasses.enumerate(new File(jarPath), new File(outDir, "dex_" + jarName));
            for (String className : classes) {
                String simple = className.substring(className.lastIndexOf('.') + 1);
                String display = simple;
                JarMeta meta = metas.get(className);
                if (meta != null && !meta.name.isEmpty()) display = meta.name;
                Site site = new Site();
                site.key = info.packageName + ":" + simple;
                site.name = display;
                site.className = className;
                site.jarName = jarName;
                site.jarPath = jarPath;
                site.packName = info.packageName;
                if (meta != null) {
                    site.ext = meta.ext;
                    site.section = meta.section;
                    if (!meta.key.isEmpty()) site.key = info.packageName + ":" + meta.key;
                }
                result.add(site);
            }
        }
        return result;
    }

    private boolean allMatchJar(Map<String, JarMeta> metas, String jarName) {
        for (JarMeta meta : metas.values()) {
            if (!meta.jar.isEmpty() && !meta.jar.equals(jarName)) return false;
        }
        return true;
    }

    private Site toSite(String packName, JarMeta meta, String jarName, String jarPath) {
        Site site = new Site();
        site.key = packName + ":" + (meta.key.isEmpty() ? meta.className.substring(meta.className.lastIndexOf('.') + 1) : meta.key);
        site.name = meta.name.isEmpty() ? meta.className.substring(meta.className.lastIndexOf('.') + 1) : meta.name;
        site.className = meta.className;
        site.jarName = jarName;
        site.jarPath = jarPath;
        site.ext = meta.ext;
        site.section = meta.section;
        site.packName = packName;
        return site;
    }

    private Map<String, JarMeta> parseManifest(String json) {
        Map<String, JarMeta> map = new LinkedHashMap<>();
        if (json == null || json.isEmpty()) return map;
        try {
            JsonObject root = new Gson().fromJson(json, JsonObject.class);
            JsonArray array = root.has("sites") ? root.getAsJsonArray("sites") : null;
            if (array == null) return map;
            for (JsonElement element : array) {
                if (!element.isJsonObject()) continue;
                JsonObject row = element.getAsJsonObject();
                JarMeta meta = new JarMeta();
                meta.key = str(row, "key");
                meta.name = str(row, "name");
                meta.className = str(row, "class");
                meta.jar = str(row, "jar");
                meta.ext = str(row, "ext");
                meta.section = row.has("section") ? str(row, "section") : "video";
                if (!meta.className.isEmpty()) map.put(meta.className, meta);
            }
        } catch (Throwable ignored) {
        }
        return map;
    }

    private String str(JsonObject row, String key) {
        try {
            return row.has(key) && !row.get(key).isJsonNull() ? row.get(key).getAsString() : "";
        } catch (Throwable error) {
            return "";
        }
    }

    private String read(InputStream in) throws Exception {
        try (InputStream input = in) {
            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            byte[] buffer = new byte[16 * 1024];
            int count;
            while ((count = input.read(buffer)) > 0) out.write(buffer, 0, count);
            return out.toString("UTF-8");
        }
    }

    private void write(InputStream in, File target) throws Exception {
        try (InputStream input = in; FileOutputStream out = new FileOutputStream(target)) {
            byte[] buffer = new byte[64 * 1024];
            int count;
            while ((count = input.read(buffer)) > 0) out.write(buffer, 0, count);
        }
    }

    private static class JarMeta {
        String key = "";
        String name = "";
        String className = "";
        String jar = "";
        String ext = "";
        String section = "video";
    }
}
