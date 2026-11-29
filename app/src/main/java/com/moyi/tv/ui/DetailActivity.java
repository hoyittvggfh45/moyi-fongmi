package com.moyi.tv.ui;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.github.catvod.crawler.Spider;
import com.moyi.tv.R;
import com.moyi.tv.api.Site;
import com.moyi.tv.api.SitePack;
import com.moyi.tv.api.SpiderManager;
import com.moyi.tv.bean.Flag;
import com.moyi.tv.bean.Vod;
import com.moyi.tv.util.Parser;
import com.moyi.tv.util.Task;

import java.util.Arrays;
import java.util.Collections;

public class DetailActivity extends AppCompatActivity {

    private String siteKey;
    private String vodId;
    private Site site;
    private Vod detail;
    private EpisodeAdapter adapter;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_detail);
        siteKey = getIntent().getStringExtra("site");
        vodId = getIntent().getStringExtra("id");
        String name = getIntent().getStringExtra("name");
        String pic = getIntent().getStringExtra("pic");
        site = SitePack.get().find(siteKey);
        ImageView image = findViewById(R.id.pic);
        TextView title = findViewById(R.id.name);
        TextView meta = findViewById(R.id.meta);
        TextView content = findViewById(R.id.content);
        title.setText(name == null ? "" : name);
        if (!TextUtils.isEmpty(pic)) Glide.with(this).load(pic).centerCrop().into(image);
        RecyclerView grid = findViewById(R.id.episodes);
        grid.setLayoutManager(new GridLayoutManager(this, 4));
        adapter = new EpisodeAdapter(this::play);
        grid.setAdapter(adapter);
        findViewById(R.id.play).setOnClickListener(v -> {
            if (detail != null && !detail.flags.isEmpty() && !detail.flags.get(0).episodes.isEmpty()) {
                play(detail.flags.get(0).episodes.get(0), 0);
            }
        });
        if (site == null || vodId == null) {
            Toast.makeText(this, "站点或影片信息缺失", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }
        meta.setText("加载中…");
        Task.call(() -> {
            Spider spider = SpiderManager.get(getApplicationContext(), site);
            if (spider == null) return null;
            return Parser.detail(spider.detailContent(Collections.singletonList(vodId)));
        }, value -> {
            if (value == null) {
                meta.setText("详情加载失败");
                return;
            }
            detail = value;
            if (!TextUtils.isEmpty(detail.pic)) Glide.with(this).load(detail.pic).centerCrop().into(image);
            if (!TextUtils.isEmpty(detail.name)) title.setText(detail.name);
            meta.setText(buildMeta(detail));
            content.setText(detail.content == null ? "" : detail.content.replaceAll("<[^>]+>", "").trim());
            if (!detail.flags.isEmpty()) {
                adapter.submit(detail.flags.get(0).episodes);
            } else {
                Toast.makeText(this, "没有解析到播放列表", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private String buildMeta(Vod vod) {
        StringBuilder builder = new StringBuilder();
        if (!TextUtils.isEmpty(vod.year)) builder.append("年份：").append(vod.year).append("\n");
        if (!TextUtils.isEmpty(vod.area)) builder.append("地区：").append(vod.area).append("\n");
        if (!TextUtils.isEmpty(vod.actor)) builder.append("演员：").append(vod.actor).append("\n");
        if (!TextUtils.isEmpty(vod.remarks)) builder.append(vod.remarks).append("\n");
        if (!vod.flags.isEmpty()) builder.append("线路：").append(vod.flags.size()).append(" 条");
        return builder.toString().trim();
    }

    private void play(com.moyi.tv.bean.Episode episode, int index) {
        if (detail == null) return;
        Flag flag = detail.flags.isEmpty() ? null : detail.flags.get(0);
        Intent intent = new Intent(this, PlayerActivity.class);
        intent.putExtra("site", site.key);
        intent.putExtra("flag", flag == null ? "" : flag.name);
        intent.putExtra("url", episode.url);
        intent.putExtra("title", detail.name + " " + episode.name);
        startActivity(intent);
    }
}
