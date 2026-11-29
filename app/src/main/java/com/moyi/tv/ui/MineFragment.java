package com.moyi.tv.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.moyi.tv.R;
import com.moyi.tv.api.SitePack;
import com.moyi.tv.util.Prefs;
import com.moyi.tv.util.Task;

public class MineFragment extends Fragment implements SitePack.Listener {

    private TextView packState;
    private TextView siteCount;
    private TextView version;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_mine, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        packState = view.findViewById(R.id.packState);
        siteCount = view.findViewById(R.id.siteCount);
        version = view.findViewById(R.id.version);
        TextView about = view.findViewById(R.id.about);
        about.setText("魔蚁TV · FongMi 爬虫内核 · Media3 播放\n站点不内置，装插件包即用");

        view.findViewById(R.id.rowSettings).setOnClickListener(v ->
                startActivity(new Intent(requireContext(), SettingsActivity.class)));
        view.findViewById(R.id.rowSites).setOnClickListener(v -> {
            SiteSheet sheet = SiteSheet.create(siteKey());
            sheet.setOnSiteSelected(site -> Prefs.setLastSite(requireContext(), site.key));
            sheet.show(getChildFragmentManager(), "sites");
        });
        view.findViewById(R.id.rowRescan).setOnClickListener(v -> {
            SitePack.get().refresh(requireContext(), true);
            Toast.makeText(requireContext(), "正在重新扫描", Toast.LENGTH_SHORT).show();
        });
        render();
    }

    @Override
    public void onResume() {
        super.onResume();
        SitePack.get().addListener(this);
        render();
    }

    @Override
    public void onPause() {
        SitePack.get().removeListener(this);
        super.onPause();
    }

    @Override
    public void onSitePackChanged() {
        if (!isAdded()) return;
        Task.ui(() -> {
            if (isAdded()) render();
        });
    }

    private String siteKey() {
        return Prefs.lastSite(requireContext());
    }

    private void render() {
        if (packState == null) return;
        int count = SitePack.get().siteCount();
        siteCount.setText(count > 0 ? count + " 站" : "无站点");
        packState.setText(SitePack.get().status());
        try {
            String name = requireContext().getPackageManager()
                    .getPackageInfo(requireContext().getPackageName(), 0).versionName;
            version.setText("v" + name);
        } catch (Exception ignored) {
            version.setText("");
        }
    }
}
