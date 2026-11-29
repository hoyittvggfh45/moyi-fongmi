package com.moyi.tv.api;

import android.content.Context;

import com.github.catvod.crawler.Spider;
import com.github.catvod.crawler.SpiderDebug;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import dalvik.system.DexClassLoader;

/** 站点爬虫的统一入口：按站点惰性加载 jar 内的 Spider 实现。 */
public final class SpiderManager {

    private static final Map<String, Spider> spiders = new ConcurrentHashMap<>();
    private static final Map<String, DexClassLoader> loaders = new ConcurrentHashMap<>();

    private SpiderManager() {
    }

    public static Spider get(Context context, Site site) {
        if (site == null) return null;
        Spider cached = spiders.get(site.key);
        if (cached != null) return cached;
        synchronized (SpiderManager.class) {
            cached = spiders.get(site.key);
            if (cached != null) return cached;
            Spider spider = create(context, site);
            if (spider != null) spiders.put(site.key, spider);
            return spider;
        }
    }

    private static Spider create(Context context, Site site) {
        try {
            String jarPath = site.jarPath;
            File jar = new File(jarPath);
            if (!jar.isFile()) return null;
            String key = jarPath + "#" + site.className;
            DexClassLoader loader = loaders.get(key);
            if (loader == null) {
                File opt = new File(context.getDir("dex", Context.MODE_PRIVATE), md5(jarPath).substring(0, 8));
                if (!opt.exists()) opt.mkdirs();
                loader = new DexClassLoader(jarPath, opt.getAbsolutePath(), null, context.getClassLoader());
                loaders.put(key, loader);
            }
            Class<?> clazz = loader.loadClass(site.className);
            Object instance = clazz.getDeclaredConstructor().newInstance();
            if (!(instance instanceof Spider)) return null;
            Spider spider = (Spider) instance;
            spider.init(context, site.ext == null ? "" : site.ext);
            return spider;
        } catch (Throwable error) {
            SpiderDebug.log(error);
            return null;
        }
    }

    public static void release() {
        for (Spider spider : spiders.values()) {
            try {
                spider.destroy();
            } catch (Throwable ignored) {
            }
        }
        spiders.clear();
        loaders.clear();
    }

    public static void invalidate(Site site) {
        if (site == null) return;
        Spider spider = spiders.remove(site.key);
        if (spider != null) try {
            spider.destroy();
        } catch (Throwable ignored) {
        }
    }

    private static String md5(String value) {
        try {
            java.security.MessageDigest digest = java.security.MessageDigest.getInstance("MD5");
            byte[] bytes = digest.digest(value.getBytes("UTF-8"));
            StringBuilder builder = new StringBuilder();
            for (byte b : bytes) builder.append(String.format("%02x", b));
            return builder.toString();
        } catch (Exception error) {
            return Integer.toHexString(value.hashCode());
        }
    }
}
