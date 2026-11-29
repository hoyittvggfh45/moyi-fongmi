package com.moyi.tv.util;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.moyi.tv.bean.Episode;
import com.moyi.tv.bean.Flag;
import com.moyi.tv.bean.Vod;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** TVBox 标准 JSON 解析。 */
public final class Parser {

    private static final Gson gson = new Gson();

    private Parser() {
    }

    public static List<Vod> list(String json) {
        List<Vod> result = new ArrayList<>();
        JsonObject root = object(json);
        if (root == null) return result;
        JsonElement element = root.get("list");
        if (element == null || !element.isJsonArray()) return result;
        JsonArray array = element.getAsJsonArray();
        for (JsonElement item : array) {
            if (!item.isJsonObject()) continue;
            try {
                Vod vod = gson.fromJson(item, Vod.class);
                if (vod != null && vod.name != null) result.add(vod);
            } catch (Throwable ignored) {
            }
        }
        return result;
    }

    public static Vod detail(String json) {
        List<Vod> list = list(json);
        if (list.isEmpty()) return null;
        Vod vod = list.get(0);
        parseFlags(vod);
        return vod;
    }

    public static Map<String, String> classes(String json) {
        Map<String, String> result = new LinkedHashMap<>();
        JsonObject root = object(json);
        if (root == null) return result;
        JsonElement element = root.get("class");
        if (element == null || !element.isJsonArray()) return result;
        for (JsonElement item : element.getAsJsonArray()) {
            if (!item.isJsonObject()) continue;
            JsonObject row = item.getAsJsonObject();
            String id = str(row, "type_id");
            String name = str(row, "type_name");
            if (!id.isEmpty() && !name.isEmpty()) result.put(id, name);
        }
        return result;
    }

    public static String playerUrl(String json) {
        JsonObject root = object(json);
        if (root == null) return "";
        String url = str(root, "url");
        if (url.isEmpty()) url = str(root, "playUrl");
        return url;
    }

    public static Map<String, String> playerHeader(String json) {
        Map<String, String> header = new LinkedHashMap<>();
        JsonObject root = object(json);
        if (root == null) return header;
        JsonElement element = root.get("header");
        if (element == null || !element.isJsonObject()) return header;
        for (Map.Entry<String, JsonElement> entry : element.getAsJsonObject().entrySet()) {
            try {
                header.put(entry.getKey(), entry.getValue().getAsString());
            } catch (Throwable ignored) {
            }
        }
        return header;
    }

    private static void parseFlags(Vod vod) {
        vod.flags = new ArrayList<>();
        if (vod.playUrl == null || vod.playUrl.isEmpty()) return;
        String[] flagNames = vod.playFrom == null ? new String[0] : vod.playFrom.split("\\$\\$\\$");
        String[] groups = vod.playUrl.split("\\$\\$\\$");
        for (int i = 0; i < groups.length; i++) {
            String flagName = i < flagNames.length && !flagNames[i].isEmpty() ? flagNames[i] : ("线路" + (i + 1));
            Flag flag = new Flag(flagName);
            for (String part : groups[i].split("#")) {
                if (part.isEmpty()) continue;
                String[] pair = part.split("\\$", 2);
                if (pair.length < 2 || pair[1].isEmpty()) continue;
                flag.episodes.add(new Episode(pair[0].isEmpty() ? "正片" : pair[0], pair[1]));
            }
            if (!flag.episodes.isEmpty()) vod.flags.add(flag);
        }
    }

    private static JsonObject object(String json) {
        if (json == null || json.isEmpty()) return null;
        try {
            JsonElement element = gson.fromJson(json, JsonElement.class);
            return element != null && element.isJsonObject() ? element.getAsJsonObject() : null;
        } catch (Throwable error) {
            return null;
        }
    }

    private static String str(JsonObject row, String key) {
        try {
            return row.has(key) && !row.get(key).isJsonNull() ? row.get(key).getAsString() : "";
        } catch (Throwable error) {
            return "";
        }
    }
}
