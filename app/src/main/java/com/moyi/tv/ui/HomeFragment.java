package com.moyi.tv.ui;

import android.content.Intent;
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
import com.moyi.tv.util.Prefs;
import com.moyi.tv.util.Task;
import com.moyi.tv.util.Ui;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class HomeFragment extends Fragment implements SitePack.Listener, SiteSheet.OnSiteSelected {

    private LinearLayout siteBar;
    private LinearLayout classBar;
    private RecyclerView grid;
    private SwipeRefreshLayout refresh;
    private TextView empty;
    private TextView siteName;
    private VodAdapter adapter;

    private Site site;
    private String typeId = "";
    private int page = 1;
    private boolean loading;
    private boolean bound;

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
        siteName = view.findViewById(R.id.siteName);
        adapter = new VodAdapter(this::openDetail);
        grid.setLayoutManager(new GridLayoutManager(requireContext(), Prefs.gridCount(requireContext())));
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
            if (typeId.isEmpty()) loadHome();
            else loadList();
        });
        view.findViewById(R.id.siteBtn).setOnClickListener(v -> openSiteSheet());
        view.findViewById(R.id.gear).setOnClickListener(v ->
                startActivity(new Intent(requireContext(), SettingsActivity.class)));
        empty.setOnClickListener(v -> {
            empty.setText("正在扫描…");
            SitePack.get().refresh(requireContext(), true);
        });
        bindSites();
    }

    @Override
    public void onResume() {
        super.onResume();
        SitePack.get().addListener(this);
        if (!bound || site == null) bindSites();
        if (grid != null && grid.getLayoutManager() instanceof GridLayoutManager) {
            ((GridLayoutManager) grid.getLayoutManager()).setSpanCount(Prefs.gridCount(requireContext()));
        }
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
            if (!isAdded()) return;
            bindSites();
        });
    }

    private void openSiteSheet() {
        SiteSheet sheet = SiteSheet.create(site == null ? "" : site.key);
        sheet.setOnSiteSelected(this);
        sheet.show(getChildFragmentManager(), "sites");
    }

    @Override
    public void onSiteSelected(Site selected) {
        if (selected == null) return;
        if (site != null && site.key.equals(selected.key)) return;
        site = selected;
        typeId = "";
        page = 1;
        Prefs.setLastSite(requireContext(), site.key);
        bindSites();
    }

    private void bindSites() {
        if (siteBar == null || !isAdded()) return;
        List<Site> sites = SitePack.get().sites();
        bound = true;
        if (sites.isEmpty()) {
            siteBar.removeAllViews();
            classBar.removeAllViews();
            adapter.submit(new ArrayList<>());
            siteName.setText(SitePack.get().isRefreshing() ? "正在扫描站点插件…" : SitePack.get().status());
            empty.setText(SitePack.get().isRefreshing()
                    ? "正在扫描站点插件…"
                    : "还没读到站点\n装好「魔蚁站点插件」后点这里重新扫描");
            Ui.show(empty, true);
            if (!SitePack.get().isRefreshing()) SitePack.get().refresh(requireContext());
            return;
        }
        Ui.show(empty, false);
        if (site == null || !contains(sites, site.key)) {
            String last = Prefs.lastSite(requireContext());
            site = null;
            for (Site item : sites) {
                if (item.key.equals(last)) {
                    site = item;
                    break;
                }
            }
            if (site == null) site = sites.get(0);
        }
        siteName.setText(site.name + " · 共 " + sites.size() + " 站");
        siteBar.removeAllViews();
        for (Site item : sites) {
            TextView chip = chipView(item.name);
            chip.setSelected(item.key.equals(site.key));
            chip.setOnClickListener(v -> onSiteSelected(item));
            siteBar.addView(chip);
        }
        TextView more = chipView("全部 " + sites.size() + " ▾");
        more.setTextColor(getResources().getColor(R.color.accent));
        more.setOnClickListener(v -> openSiteSheet());
        siteBar.addView(more);
        if (adapter.getItemCount() == 0) loadHome();
    }

    private boolean contains(List<Site> sites, String key) {
        for (Site item : sites) if (item.key.equals(key)) return true;
        return false;
    }

    private void loadHome() {
        if (site == null) return;
        refresh.setRefreshing(true);
        final Site target = site;
        Task.call(() -> {
            Spider spider = SpiderManager.get(requireContext().getApplicationContext(), target);
            if (spider == null) return new Object[]{null, null};
            String json = spider.homeContent(true);
            Map<String, String> classes = Parser.classes(json);
            List<Vod> list = Parser.list(json);
            if (list.isEmpty()) {
                List<Vod> more = Parser.list(spider.homeVideoContent());
                if (!more.isEmpty()) list = more;
            }
            Map<String, String> safeClasses = new LinkedHashMap<>(classes);
            return new Object[]{safeClasses, list};
        }, value -> {
            if (!isAdded()) return;
            refresh.setRefreshing(false);
            Object[] data = (Object[]) value;
            if (data == null || data[0] == null) {
                toast(target.name + " 没响应");
                return;
            }
            @SuppressWarnings("unchecked") Map<String, String> classes = (Map<String, String>) data[0];
            @SuppressWarnings("unchecked") List<Vod> list = (List<Vod>) data[1];
            if (site != target) return;
            bindClasses(classes);
            adapter.submit(list);
            if (list.isEmpty()) toast("站点没有返回内容");
        });
    }

    private void loadList() {
        if (site == null || loading) return;
        loading = true;
        refresh.setRefreshing(page == 1);
        final int current = page;
        final Site target = site;
        Task.call(() -> {
            Spider spider = SpiderManager.get(requireContext().getApplicationContext(), target);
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

    private void bindClasses(Map<String, String> classes) {
        classBar.removeAllViews();
        TextView recommend = chipView("推荐");
        recommend.setSelected(true);
        recommend.setOnClickListener(v -> selectClass(v, ""));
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
        if (id.isEmpty()) loadHome();
        else loadList();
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
