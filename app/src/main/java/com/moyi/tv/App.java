package com.moyi.tv;

import android.app.Application;

import com.moyi.tv.api.SitePack;

public class App extends Application {

    private static App instance;

    public static App get() {
        return instance;
    }

    @Override
    public void onCreate() {
        super.onCreate();
        instance = this;
        SitePack.get().refresh(this);
    }
}
