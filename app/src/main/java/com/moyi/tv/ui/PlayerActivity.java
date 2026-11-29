package com.moyi.tv.ui;

import android.os.Bundle;
import android.text.TextUtils;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.media3.common.MediaItem;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.datasource.DefaultHttpDataSource;
import androidx.media3.exoplayer.DefaultRenderersFactory;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector;
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory;
import androidx.media3.ui.PlayerView;

import com.github.catvod.crawler.Spider;
import com.moyi.tv.R;
import com.moyi.tv.api.Site;
import com.moyi.tv.api.SitePack;
import com.moyi.tv.api.SpiderManager;
import com.moyi.tv.util.Parser;
import com.moyi.tv.util.Prefs;
import com.moyi.tv.util.Task;

import java.util.Collections;
import java.util.Map;

public class PlayerActivity extends AppCompatActivity {

    private ExoPlayer player;
    private PlayerView playerView;
    private TextView tip;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_player);
        playerView = findViewById(R.id.player);
        tip = findViewById(R.id.tip);
        tip.setText("解析中…");
        String siteKey = getIntent().getStringExtra("site");
        String flag = getIntent().getStringExtra("flag");
        String url = getIntent().getStringExtra("url");
        String title = getIntent().getStringExtra("title");
        if (!TextUtils.isEmpty(title)) setTitle(title);
        Site site = SitePack.get().find(siteKey);
        if (site == null || url == null) {
            tip.setText("缺少站点信息");
            return;
        }
        Task.call(() -> {
            Spider spider = SpiderManager.get(getApplicationContext(), site);
            if (spider == null) return null;
            String json = spider.playerContent(flag, url, Collections.emptyList());
            Map<String, String> header = Parser.playerHeader(json);
            String playUrl = Parser.playerUrl(json);
            if (TextUtils.isEmpty(playUrl)) playUrl = url;
            return new Object[]{playUrl, header};
        }, value -> {
            if (value == null) {
                tip.setText("这个线路解析失败");
                return;
            }
            Object[] data = (Object[]) value;
            String playUrl = (String) data[0];
            @SuppressWarnings("unchecked") Map<String, String> header = (Map<String, String>) data[1];
            start(playUrl, header);
        });
    }

    private void start(String url, Map<String, String> header) {
        tip.setText("");
        DefaultHttpDataSource.Factory http = new DefaultHttpDataSource.Factory()
                .setAllowCrossProtocolRedirects(true)
                .setConnectTimeoutMs(15000)
                .setReadTimeoutMs(15000);
        if (header != null && !header.isEmpty()) {
            http.setDefaultRequestProperties(header);
            String ua = header.get("User-Agent");
            if (ua != null) http.setUserAgent(ua);
        }
        DefaultRenderersFactory renderers = new DefaultRenderersFactory(this)
                .setEnableDecoderFallback(true);
        if (Prefs.softwareDecode(this)) renderers.setMediaCodecSelector(MediaCodecSelector.PREFER_SOFTWARE);
        player = new ExoPlayer.Builder(this, renderers)
                .setMediaSourceFactory(new DefaultMediaSourceFactory(http))
                .build();
        player.setPlaybackSpeed(Prefs.speed(this));
        playerView.setPlayer(player);
        player.addListener(new Player.Listener() {
            @Override
            public void onPlayerError(PlaybackException error) {
                tip.setText("播放失败：" + error.getErrorCodeName());
            }
        });
        player.setMediaItem(MediaItem.fromUri(url));
        player.prepare();
        player.setPlayWhenReady(Prefs.autoplay(this));
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (player != null) player.pause();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (player != null) {
            playerView.setPlayer(null);
            player.release();
            player = null;
        }
    }
}
