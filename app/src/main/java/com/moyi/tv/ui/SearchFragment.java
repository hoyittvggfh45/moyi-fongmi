package com.moyi.tv.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.github.catvod.crawler.Spider;
import com.moyi.tv.R;
import com.moyi.tv.api.Site;
import com.moyi.tv.api.SitePack;
import com.moyi.tv.api.SpiderManager;
import com.moyi.tv.bean.Vod;
import com.moyi.tv.util.Parser;
import com.moyi.tv.util.Task;

import java.util.ArrayList;
import java.util.List;

public class SearchFragment extends Fragment {

    private EditText input;
    private RecyclerView grid;
    private VodAdapter adapter;
    private boolean searching;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_search, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        input = view.findViewById(R.id.input);
        grid = view.findViewById(R.id.grid);
        adapter = new VodAdapter(this::openDetail);
        grid.setLayoutManager(new GridLayoutManager(requireContext(), 3));
        grid.setAdapter(adapter);
        view.findViewById(R.id.go).setOnClickListener(v -> search());
        input.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                search();
                return true;
            }
            return false;
        });
    }

    private void search() {
        String keyword = input.getText().toString().trim();
        if (keyword.isEmpty()) {
            Toast.makeText(requireContext(), "先输入关键词", Toast.LENGTH_SHORT).show();
            return;
        }
        if (searching) return;
        searching = true;
        List<Site> sites = new ArrayList<>(SitePack.get().sites());
        if (sites.isEmpty()) {
            searching = false;
            Toast.makeText(requireContext(), "还没装站点插件", Toast.LENGTH_SHORT).show();
            return;
        }
        adapter.submit(new ArrayList<>());
        Task.call(() -> {
            List<Vod> all = new ArrayList<>();
            for (Site site : sites) {
                try {
                    Spider spider = SpiderManager.get(requireContext().getApplicationContext(), site);
                    if (spider == null) continue;
                    List<Vod> part = Parser.list(spider.searchContent(keyword, true));
                    for (Vod vod : part) {
                        vod.siteKey = site.key;
                        vod.siteName = site.name;
                        all.add(vod);
                    }
                } catch (Throwable ignored) {
                }
            }
            return all;
        }, list -> {
            searching = false;
            if (!isAdded()) return;
            adapter.submit(list);
            if (list.isEmpty()) Toast.makeText(requireContext(), "没搜到结果", Toast.LENGTH_SHORT).show();
        });
    }

    private void openDetail(Vod vod) {
        String siteKey = vod.siteKey == null || vod.siteKey.isEmpty()
                ? SitePack.get().sites().get(0).key
                : vod.siteKey;
        Intent intent = new Intent(requireContext(), DetailActivity.class);
        intent.putExtra("site", siteKey);
        intent.putExtra("id", vod.id);
        intent.putExtra("name", vod.name);
        intent.putExtra("pic", vod.pic);
        startActivity(intent);
    }
}
