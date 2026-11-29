package com.moyi.sitepack;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * 插件入口页：说明这个包带了哪些站点，并能直接跳到主程序。
 * 同时这个 Activity 的 intent-filter 让主程序能发现插件。
 */
public class StubActivity extends Activity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_pack);
        TextView summary = findViewById(R.id.summary);
        summary.setText(describe());
        findViewById(R.id.open).setOnClickListener(v -> openHost());
    }

    private String describe() {
        int sites = 0;
        int jars = 0;
        try (ZipFile zip = new ZipFile(getApplicationInfo().sourceDir)) {
            ZipEntry manifest = zip.getEntry("assets/sites.json");
            if (manifest != null) {
                JSONObject root = new JSONObject(read(zip.getInputStream(manifest)));
                JSONArray array = root.optJSONArray("sites");
                if (array != null) sites = array.length();
            }
            java.util.Enumeration<? extends ZipEntry> entries = zip.entries();
            while (entries.hasMoreElements()) {
                ZipEntry entry = entries.nextElement();
                String name = entry.getName();
                if (!entry.isDirectory() && name.startsWith("assets/sites/") && name.endsWith(".jar")) jars++;
            }
        } catch (Throwable ignored) {
        }
        String version;
        try {
            version = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Exception error) {
            version = "";
        }
        return "已装入 " + sites + " 个站点\n" + jars + " 个站点包\n版本 " + version;
    }

    private String read(InputStream in) {
        try (InputStream input = in) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[16 * 1024];
            int count;
            while ((count = input.read(buffer)) > 0) out.write(buffer, 0, count);
            return out.toString("UTF-8");
        } catch (Exception error) {
            return "";
        }
    }

    private void openHost() {
        Intent intent = getPackageManager().getLaunchIntentForPackage("com.moyi.tv");
        if (intent == null) {
            Toast.makeText(this, "没装魔蚁TV，先装主程序", Toast.LENGTH_LONG).show();
            return;
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(intent);
    }
}
