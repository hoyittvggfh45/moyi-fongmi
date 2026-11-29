package com.moyi.tv.util;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

import dalvik.system.DexClassLoader;
import dalvik.system.DexFile;

/** 从 jar 中枚举所有可实例化的 Spider 子类，避免逐站手工转换。 */
public final class JarClasses {

    private JarClasses() {
    }

    public static List<String> enumerate(File jar, File workDir) {
        List<String> result = new ArrayList<>();
        if (jar == null || !jar.isFile()) return result;
        if (!workDir.exists()) workDir.mkdirs();
        List<File> dexs = new ArrayList<>();
        try (ZipFile zip = new ZipFile(jar)) {
            Enumeration<? extends ZipEntry> entries = zip.entries();
            while (entries.hasMoreElements()) {
                ZipEntry entry = entries.nextElement();
                if (entry.isDirectory()) continue;
                String name = entry.getName();
                if (!name.matches("classes(\\d*)\\.dex")) continue;
                File out = new File(workDir, name);
                try (InputStream in = zip.getInputStream(entry); FileOutputStream os = new FileOutputStream(out)) {
                    byte[] buffer = new byte[64 * 1024];
                    int read;
                    while ((read = in.read(buffer)) > 0) os.write(buffer, 0, read);
                }
                dexs.add(out);
            }
        } catch (Exception ignored) {
            return result;
        }
        DexClassLoader loader = new DexClassLoader(jar.getAbsolutePath(), workDir.getAbsolutePath(), null, JarClasses.class.getClassLoader());
        Class<?> spiderClass;
        try {
            spiderClass = Class.forName("com.github.catvod.crawler.Spider", false, loader);
        } catch (Throwable error) {
            return result;
        }
        for (File dex : dexs) {
            DexFile dexFile = null;
            try {
                dexFile = DexFile.loadDex(dex.getAbsolutePath(), new File(workDir, dex.getName() + ".odex").getAbsolutePath(), 0);
                Enumeration<String> names = dexFile.entries();
                while (names.hasMoreElements()) {
                    String name = names.nextElement();
                    if (name.contains("$")) continue;
                    if (name.startsWith("com.github.catvod.spider.merge")) continue;
                    if (!name.startsWith("com.github.catvod.spider.")) continue;
                    try {
                        Class<?> clazz = Class.forName(name, false, loader);
                        if (java.lang.reflect.Modifier.isAbstract(clazz.getModifiers())) continue;
                        if (!spiderClass.isAssignableFrom(clazz)) continue;
                        result.add(name);
                    } catch (Throwable ignored) {
                    }
                }
            } catch (Throwable ignored) {
            } finally {
                if (dexFile != null) try {
                    dexFile.close();
                } catch (Exception ignored) {
                }
            }
        }
        return result;
    }
}
