package com.moyi.tv.ui;

import android.content.Intent;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.github.catvod.crawler.Spider;
import com.moyi.tv.R;
import com.moyi.tv.api.Site;
import com.moyi.tv.api.SitePack;
import com.moyi.tv.api.SpiderManager;
import com.moyi.tv.bean.Vod;
import com.moyi.tv.util.Parser;
import com.moyi.tv.util.Task;
import com.moyi.tv.util.Ui;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class HomeFragment extends Fragment {

    private LinearLayout siteBar;
    private LinearLayout classBar;
    private RecyclerView grid;
    private SwipeRefreshLayout refresh;
    private TextView empty;
    private VodAdapter adapter;

    private Site site;
    private String typeId = "";
    private int page = 1;
    private boolean loading;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_home, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        siteBar = view.findViewById(R.id.siteBar);
        classBar = view.findViewById(R.id.classBar);
        grid = view.findViewById(R.id.grid);
        refresh = view.findViewById(R.id.refresh);
        empty = view.findViewById(R.id.empty);
        adapter = new VodAdapter(this::openDetail);
        grid.setLayoutManager(new GridLayoutManager(requireContext(), 3));
        grid.setAdapter(adapter);
        grid.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrolled(@NonNull RecyclerView recyclerView, int dx, int dy) {
                if (dy <= 0 || loading) return;
                GridLayoutManager manager = (GridLayoutManager) recyclerView.getLayoutManager();
                if (manager == null) return;
                if (manager.findLastVisibleItemPosition() >= adapter.size() - 6) loadMore();
            }
        });
        refresh.setOnRefreshListener(() -> {
            page = 1;
            loadList();
        });
        bindSites();
    }

    @Override
    public void onResume() {
        super.onResume();
        if (site == null) bindSites();
    }

    private void bindSites() {
        siteBar.removeAllViews();
        List<Site> sites = SitePack.get().sites();
        if (sites.isEmpty()) {
            Ui.show(empty, true);
            classBar.removeAllViews();
            adapter.submit(new ArrayList<>());
            SitePack.get().refresh(requireContext());
            Task.run(() -> {
                try {
                    Thread.sleep(1200);
                } catch (InterruptedException ignored) {
                }
                Task.ui(() -> {
                    if (!isAdded()) return;
                    if (SitePack.get().sites().isEmpty()) return;
                    bindSites();
                });
            });
            return;
        }
        Ui.show(empty, false);
        for (Site item : sites) {
            TextView chip = chipView(item.name);
            chip.setSelected(site == null ? item == sites.get(0) : item.key.equals(site.key));
            chip.setOnClickListener(v -> {
                if (site != null && site.key.equals(item.key)) return;
                site = item;
                typeId = "";
                page = 1;
                for (int i = 0; i < siteBar.getChildCount(); i++) {
                    View child = siteBar.getChildAt(i);
                    if (child instanceof TextView) child.setSelected(child == v);
                }
                loadHome();
            });
            siteBar.addView(chip);
        }
        if (site == null) site = sites.get(0);
        for (int i = 0; i < siteBar.getChildCount(); i++) {
            View child = siteBar.getChildAt(i);
            if (child instanceof TextView) child.setSelected(((TextView) child).getText().toString().equals(site.name));
        }
        loadHome();
    }

    private void loadHome() {
        refresh.setRefreshing(true);
        Task.call(() -> {
            Spider spider = SpiderManager.get(requireContext().getApplicationContext(), site);
            if (spider == null) return null;
            String json = spider.homeContent(true);
            Map<String, String> classes = Parser.classes(json);
            List<Vod> list = Parser.list(json);
            if (list.isEmpty()) {
                String video = spider.homeVideoContent();
                List<Vod> more = Parser.list(video);
                if (!more.isEmpty()) list = more;
            }
            Map<String, String> result = new LinkedHashMap<>(classes);
            Bundle bundle = new Bundle();
            return new Object[]{classes, list};
        }, value -> {
            if (!isAdded()) return;
            refresh.setRefreshing(false);
            if (value == null) {
                toast("这个站点暂时没响应");
                return;
            }
            Object[] data = (Object[]) value;
            @SuppressWarnings("unchecked") Map<String, String> classes = (Map<String, String>) data[0];
            @SuppressWarnings("unchecked") List<Vod> list = (List<Vod>) data[1];
            bindClasses(classes);
            adapter.submit(list);
            if (list.isEmpty()) toast("站点没有返回内容");
        });
    }

    private void bindClasses(Map<String, String> classes) {
        classBar.removeAllViews();
        TextView recommend = chipView("推荐");
        recommend.setSelected(true);
        recommend.setOnClickListener(v -> {
            selectClass(v, "");
        });
        classBar.addView(recommend);
        for (Map.Entry<String, String> entry : classes.entrySet()) {
            TextView chip = chipView(entry.getValue());
            chip.setSelected(false);
            chip.setOnClickListener(v -> selectClass(v, entry.getKey()));
            classBar.addView(chip);
        }
    }

    private void selectClass(View view, String id) {
        typeId = id;
        page = 1;
        for (int i = 0; i < classBar.getChildCount(); i++) {
            View child = classBar.getChildAt(i);
            if (child instanceof TextView) child.setSelected(child == view);
        }
        if (id.isEmpty()) {
            loadHome();
        } else {
            loadList();
        }
    }

    private void loadList() {
        if (site == null || loading) return;
        loading = true;
        refresh.setRefreshing(page == 1);
        final int current = page;
        Task.call(() -> {
            Spider spider = SpiderManager.get(requireContext().getApplicationContext(), site);
            if (spider == null) return null;
            return Parser.list(spider.categoryContent(typeId, String.valueOf(current), false, new HashMap<>()));
        }, list -> {
            if (!isAdded()) {
                loading = false;
                return;
            }
            loading = false;
            refresh.setRefreshing(false);
            if (list == null) {
                toast("分类加载失败");
                return;
            }
            if (current == 1) adapter.submit(list);
            else adapter.append(list);
        });
    }

    private void loadMore() {
        if (typeId.isEmpty()) return;
        page++;
        loadList();
    }

    private void openDetail(Vod vod) {
        Intent intent = new Intent(requireContext(), DetailActivity.class);
        intent.putExtra("site", site.key);
        intent.putExtra("id", vod.id);
        intent.putExtra("name", vod.name);
        intent.putExtra("pic", vod.pic);
        startActivity(intent);
    }

    private TextView chipView(String text) {
        TextView view = new TextView(requireContext());
        view.setText(text);
        view.setTextSize(12.5f);
        view.setTextColor(getResources().getColor(R.color.text));
        view.setBackgroundResource(R.drawable.bg_chip);
        int padH = Ui.dp(requireContext(), 14);
        int padV = Ui.dp(requireContext(), 7);
        view.setPadding(padH, padV, padH, padV);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.rightMargin = Ui.dp(requireContext(), 8);
        view.setLayoutParams(params);
        return view;
    }

    private void toast(String message) {
        if (isAdded()) Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
    }
}
