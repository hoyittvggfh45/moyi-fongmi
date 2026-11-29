package com.moyi.tv.ui;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.moyi.tv.R;
import com.moyi.tv.api.SitePack;
import com.moyi.tv.util.Prefs;

import java.util.List;

/** 设置页：站源、播放、显示、缓存。 */
public class SettingsActivity extends AppCompatActivity implements SitePack.Listener {

    private LinearLayout content;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);
        content = findViewById(R.id.content);
        TextView version = findViewById(R.id.version);
        version.setText(versionName());
        findViewById(R.id.back).setOnClickListener(v -> finish());
        SitePack.get().addListener(this);
        render();
    }

    @Override
    protected void onResume() {
        super.onResume();
        render();
    }

    @Override
    protected void onDestroy() {
        SitePack.get().removeListener(this);
        super.onDestroy();
    }

    @Override
    public void onSitePackChanged() {
        runOnUiThread(this::render);
    }

    private String versionName() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Exception error) {
            return "";
        }
    }

    private void render() {
        if (content == null) return;
        content.removeAllViews();
        addSection("站源");
        addRow("源", "站源管理",
                SitePack.get().siteCount() + " 个站点可用 · 点击切换当前站源", true, () -> {
                    SiteSheet sheet = SiteSheet.create(Prefs.lastSite(this));
                    sheet.setOnSiteSelected(site -> Prefs.setLastSite(this, site.key));
                    sheet.show(getSupportFragmentManager(), "sites");
                });
        addRow("扫", "重新扫描插件", SitePack.get().status(), true, () -> {
            SitePack.get().refresh(this, true);
            Toast.makeText(this, "正在重新扫描", Toast.LENGTH_SHORT).show();
        });
        addRow("清", "清理站点缓存", "删掉已解压的站点包，下次扫描重新读取", false, () ->
                new AlertDialog.Builder(this)
                        .setTitle("清理站点缓存")
                        .setMessage("清理后需要等首页重新扫描一次，站点配置不会丢。")
                        .setNegativeButton("取消", null)
                        .setPositiveButton("清理", (dialog, which) -> {
                            SitePack.get().clearCache(this);
                            Toast.makeText(this, "已清理", Toast.LENGTH_SHORT).show();
                            render();
                        })
                        .show());

        List<String> diagnostics = SitePack.get().diagnostics();
        if (!diagnostics.isEmpty()) {
            StringBuilder builder = new StringBuilder();
            for (String line : diagnostics) {
                if (builder.length() > 0) builder.append("\n");
                builder.append(line);
            }
            addRow("诊", "插件诊断", builder.toString(), false, null);
        }

        addSection("播放");
        addSwitch("解", "软解优先", "播放花屏、音画不同步时打开，兼容性更好", Prefs.softwareDecode(this), value -> {
            Prefs.setSoftwareDecode(this, value);
            Toast.makeText(this, value ? "已切到软解，下次播放生效" : "已切回硬解，下次播放生效", Toast.LENGTH_SHORT).show();
        });
        addSwitch("播", "自动播放", "打开播放页直接开始", Prefs.autoplay(this), value -> Prefs.setAutoplay(this, value));
        addRow("速", "默认倍速", speedLabel(Prefs.speed(this)), true, () -> {
            final float[] speeds = {0.75f, 1f, 1.25f, 1.5f, 2f};
            String[] labels = new String[speeds.length];
            for (int i = 0; i < speeds.length; i++) labels[i] = speedLabel(speeds[i]);
            new AlertDialog.Builder(this)
                    .setTitle("默认倍速")
                    .setSingleChoiceItems(labels, indexOf(speeds, Prefs.speed(this)), (dialog, which) -> {
                        Prefs.setSpeed(this, speeds[which]);
                        dialog.dismiss();
                        render();
                    })
                    .show();
        });

        addSection("显示");
        addRow("列", "首页每行卡片数", Prefs.gridCount(this) + " 列", true, () -> {
            String[] labels = {"2 列", "3 列", "4 列"};
            new AlertDialog.Builder(this)
                    .setTitle("每行卡片数")
                    .setSingleChoiceItems(labels, Prefs.gridCount(this) - 2, (dialog, which) -> {
                        Prefs.setGridCount(this, which + 2);
                        dialog.dismiss();
                        render();
                    })
                    .show();
        });

        addSection("关于");
        addRow("魔", "魔蚁TV", "版本 " + versionName() + " · FongMi 爬虫内核 · Media3 播放", false, null);
        addRow("站", "站点插件", SitePack.get().siteCount() > 0
                ? "已装载 " + SitePack.get().siteCount() + " 站"
                : "未装载", false, null);
    }

    private int indexOf(float[] values, float target) {
        for (int i = 0; i < values.length; i++) if (Math.abs(values[i] - target) < 0.01f) return i;
        return 1;
    }

    private String speedLabel(float value) {
        if (Math.abs(value - 1f) < 0.01f) return "1.0x（正常）";
        return String.format(java.util.Locale.US, "%.2fx", value).replace(".00x", "x");
    }

    private void addSection(String title) {
        TextView label = new TextView(this);
        label.setText(title);
        label.setTextColor(getResources().getColor(R.color.text_dim));
        label.setTextSize(12);
        label.setPadding(dp(6), dp(18), 0, dp(2));
        content.addView(label);
    }

    private void addSwitch(String icon, String title, String sub, boolean checked, ValueListener listener) {
        View row = inflateRow(icon, title, sub);
        Switch toggle = row.findViewById(R.id.toggle);
        toggle.setVisibility(View.VISIBLE);
        toggle.setChecked(checked);
        row.findViewById(R.id.arrow).setVisibility(View.GONE);
        toggle.setOnCheckedChangeListener((button, value) -> listener.onChange(value));
        row.setOnClickListener(v -> toggle.setChecked(!toggle.isChecked()));
        content.addView(row);
    }

    private void addRow(String icon, String title, String sub, boolean clickable, Runnable action) {
        View row = inflateRow(icon, title, sub);
        if (!clickable) row.findViewById(R.id.arrow).setVisibility(View.GONE);
        if (action != null) row.setOnClickListener(v -> action.run());
        content.addView(row);
    }

    private View inflateRow(String icon, String title, String sub) {
        View row = LayoutInflater.from(this).inflate(R.layout.setting_row, content, false);
        ((TextView) row.findViewById(R.id.icon)).setText(icon);
        ((TextView) row.findViewById(R.id.title)).setText(title);
        TextView subView = row.findViewById(R.id.sub);
        if (sub == null || sub.isEmpty()) {
            subView.setVisibility(View.GONE);
        } else {
            subView.setText(sub);
        }
        return row;
    }

    private int dp(float value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private interface ValueListener {
        void onChange(boolean value);
    }
}
