package com.moyi.tv.ui;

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

import java.util.Map;

public class MineFragment extends Fragment {

    private TextView packState;
    private TextView about;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_mine, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        packState = view.findViewById(R.id.packState);
        about = view.findViewById(R.id.about);
        view.findViewById(R.id.refreshPack).setOnClickListener(v -> {
            SitePack.get().refresh(requireContext());
            Toast.makeText(requireContext(), "正在重新扫描插件", Toast.LENGTH_SHORT).show();
            packState.postDelayed(() -> {
                if (isAdded()) render();
            }, 1500);
        });
        about.setText("魔蚁TV 手机版\n内核：FongMi 爬虫引擎\n播放：Media3\n版本 1.0.0");
        render();
    }

    @Override
    public void onResume() {
        super.onResume();
        render();
    }

    private void render() {
        Map<String, String> packs = SitePack.get().packs();
        StringBuilder builder = new StringBuilder();
        if (packs.isEmpty()) {
            builder.append("未检测到站点插件。\n装一个站点插件 APK，全部站点会自动出现在首页。");
        } else {
            builder.append("已装载插件：\n");
            for (Map.Entry<String, String> entry : packs.entrySet()) {
                builder.append("· ").append(entry.getValue()).append("\n");
            }
            builder.append("\n站点总数：").append(SitePack.get().siteCount());
        }
        if (packState != null) packState.setText(builder.toString());
    }
}
