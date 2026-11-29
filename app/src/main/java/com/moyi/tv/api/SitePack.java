package com.moyi.tv.api;

import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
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
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * 站点插件包：一个 APK 里带全部站点 jar，宿主扫描后整体注册，无需逐站转换。
 *
 * 三条扫描通道（按可靠性从高到低），任一命中即用：
 * 1. Intent 探测（moyi.sitepack.PROVIDE）
 * 2. 已安装应用里带 meta-data 的包
 * 3. 已知包名直查（覆盖部分系统限制包可见性的机型）
 */
public class SitePack {

    public static final String ACTION = "moyi.sitepack.PROVIDE";
    private static final String ASSET_DIR = "assets/sites/";
    private static final String MANIFEST = "assets/sites.json";
    private static final String META_KEY = "moyi.sitepack";

    private static final String[] KNOWN_PACKAGES = {
            "com.moyi.sitepack",
            "com.moyi.sitepack2",
            "com.moyi.tv.sitepack",
    };

    public interface Listener {
        void onSitePackChanged();
    }

    private static final SitePack instance = new SitePack();

    private final List<Site> sites = new CopyOnWriteArrayList<>();
    private final Map<String, String> packs = new LinkedHashMap<>();
    private final List<Listener> listeners = new CopyOnWriteArrayList<>();

    private volatile boolean refreshing;
    private volatile boolean ready;
    private volatile String status = "尚未扫描站点插件";
    private volatile long loadedAt;
    private volatile List<String> diagnostics = new ArrayList<>();

    public static SitePack get() {
        return instance;
    }

    public List<Site> sites() {
        return Collections.unmodifiableList(new ArrayList<>(sites));
    }

    public Map<String, String> packs() {
        synchronized (this) {
            return Collections.unmodifiableMap(new LinkedHashMap<>(packs));
        }
    }

    public int siteCount() {
        return sites.size();
    }

    public boolean isReady() {
        return ready;
    }

    public boolean isRefreshing() {
        return refreshing;
    }

    public String status() {
        return status;
    }

    public long loadedAt() {
        return loadedAt;
    }

    /** 扫描诊断：每个候选插件包读到了什么，定位「装了插件但没站点」用。 */
    public List<String> diagnostics() {
        return Collections.unmodifiableList(new ArrayList<>(diagnostics));
    }

    public Site find(String key) {
        if (key != null) {
            for (Site site : sites) if (site.key.equals(key)) return site;
        }
        return sites.isEmpty() ? null : sites.get(0);
    }

    public Site first() {
        return sites.isEmpty() ? null : sites.get(0);
    }

    public void addListener(Listener listener) {
        if (listener != null && !listeners.contains(listener)) listeners.add(listener);
    }

    public void removeListener(Listener listener) {
        listeners.remove(listener);
    }

    private void notifyChanged() {
        for (Listener listener : listeners) {
            try {
                listener.onSitePackChanged();
            } catch (Throwable ignored) {
            }
        }
    }

    public void refresh(Context context) {
        refresh(context, false);
    }

    /** force=true 时清掉已解压的 jar 重新解一次（换插件包后用）。 */
    public void refresh(Context context, boolean force) {
        if (refreshing) return;
        refreshing = true;
        ready = false;
        status = "正在扫描站点插件…";
        notifyChanged();
        final Context app = context.getApplicationContext();
        new Thread(() -> {
            List<Site> loaded = new ArrayList<>();
            Map<String, String> found = new LinkedHashMap<>();
            String message;
            try {
                Object[] result = scan(app, force);
                @SuppressWarnings("unchecked") List<Site> resultSites = (List<Site>) result[0];
                @SuppressWarnings("unchecked") Map<String, String> resultPacks = (Map<String, String>) result[1];
                message = String.valueOf(result[2]);
                loaded.addAll(resultSites);
                found.putAll(resultPacks);
            } catch (Throwable error) {
                message = "扫描出错：" + error.getClass().getSimpleName();
            }
            synchronized (this) {
                sites.clear();
                sites.addAll(loaded);
                packs.clear();
                packs.putAll(found);
            }
            loadedAt = System.currentTimeMillis();
            ready = true;
            refreshing = false;
            status = message;
            notifyChanged();
        }, "site-pack").start();
    }

    private Object[] scan(Context context, boolean force) {
        List<Site> loaded = new ArrayList<>();
        Map<String, String> found = new LinkedHashMap<>();
        List<ApplicationInfo> targets = candidates(context);
        diagnostics = new ArrayList<>();
        if (targets.isEmpty()) {
            diagnostics.add("没找到任何站点插件包");
            return new Object[]{loaded, found, "没找到站点插件。装好「魔蚁站点插件」后点重新扫描。"};
        }
        int failed = 0;
        String lastError = "";
        List<String> logs = new ArrayList<>();
        for (ApplicationInfo info : targets) {
            try {
                List<Site> result = loadPack(context, info, force);
                logs.add(info.packageName + " → " + result.size() + " 站");
                if (result.isEmpty()) {
                    failed++;
                    continue;
                }
                String label;
                try {
                    label = String.valueOf(context.getPackageManager().getApplicationLabel(info));
                } catch (Throwable error) {
                    label = info.packageName;
                }
                loaded.addAll(result);
                found.put(info.packageName, label + "（" + result.size() + " 站）");
            } catch (Throwable error) {
                failed++;
                lastError = error.getClass().getSimpleName() + ": " + error.getMessage();
                logs.add(info.packageName + " → 读取失败 " + lastError);
            }
        }
        diagnostics = logs;
        String message;
        if (loaded.isEmpty()) {
            message = failed > 0
                    ? "插件在，但一个站点都没读出来（" + lastError + "）。点重新扫描再试。"
                    : "插件在，但包里没有站点。请换一个站点插件包。";
        } else {
            message = "已装载 " + loaded.size() + " 个站点，来自 " + found.size() + " 个插件包";
        }
        return new Object[]{loaded, found, message};
    }

    private List<ApplicationInfo> candidates(Context context) {
        Map<String, ApplicationInfo> map = new LinkedHashMap<>();
        PackageManager pm = context.getPackageManager();

        // 通道 1：Intent 探测
        try {
            android.content.Intent probe = new android.content.Intent(ACTION)
                    .addCategory(android.content.Intent.CATEGORY_DEFAULT);
            List<ResolveInfo> resolved = pm.queryIntentActivities(probe, PackageManager.MATCH_DEFAULT_ONLY);
            for (ResolveInfo item : resolved) {
                ApplicationInfo info = item.activityInfo != null ? item.activityInfo.applicationInfo : null;
                if (info != null) map.put(info.packageName, info);
            }
        } catch (Throwable ignored) {
        }

        // 通道 2：遍历已安装应用，挑声明了 meta-data 的
        try {
            for (ApplicationInfo info : pm.getInstalledApplications(PackageManager.GET_META_DATA)) {
                boolean declared = false;
                try {
                    declared = info.metaData != null && info.metaData.getBoolean(META_KEY, false);
                } catch (Throwable ignored) {
                }
                if (declared) map.put(info.packageName, info);
            }
        } catch (Throwable ignored) {
        }

        // 通道 3：已知包名直查（绕过包可见性限制）
        for (String name : KNOWN_PACKAGES) {
            if (map.containsKey(name)) continue;
            try {
                ApplicationInfo info = pm.getApplicationInfo(name, PackageManager.GET_META_DATA);
                if (info != null) map.put(name, info);
            } catch (Throwable ignored) {
            }
        }
        return new ArrayList<>(map.values());
    }

    private List<Site> loadPack(Context context, ApplicationInfo info, boolean force) throws Exception {
        File apk = new File(info.sourceDir);
        if (!apk.isFile()) return new ArrayList<>();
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
                if (force || !target.isFile() || target.length() != entry.getSize()) {
                    write(zip.getInputStream(entry), target);
                }
                if (target.isFile() && target.length() > 0) jarPaths.put(simple, target.getAbsolutePath());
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

    /** 清空解压缓存，下次扫描重新取包内文件。 */
    public void clearCache(Context context) {
        File dir = new File(context.getFilesDir(), "sitepacks");
        delete(dir);
        File dex = context.getDir("dex", Context.MODE_PRIVATE);
        delete(dex);
        synchronized (this) {
            sites.clear();
            packs.clear();
        }
        ready = false;
        status = "缓存已清理";
        notifyChanged();
    }

    private void delete(File file) {
        if (file == null || !file.exists()) return;
        if (file.isDirectory()) {
            File[] children = file.listFiles();
            if (children != null) for (File child : children) delete(child);
        }
        //noinspection ResultOfMethodCallIgnored
        file.delete();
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
