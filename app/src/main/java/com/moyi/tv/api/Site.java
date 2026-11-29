package com.moyi.tv.api;

public class Site {

    public String key = "";
    public String name = "";
    public String className = "";
    public String jarName = "";
    public String jarPath = "";
    public String ext = "";
    public String section = "video";
    public String packName = "";

    public Site() {
    }

    public Site(String key, String name, String className, String jarPath, String ext) {
        this.key = key;
        this.name = name;
        this.className = className;
        this.jarPath = jarPath;
        this.ext = ext == null ? "" : ext;
    }

    @Override
    public String toString() {
        return name.isEmpty() ? key : name;
    }
}
