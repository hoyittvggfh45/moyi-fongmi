package com.moyi.tv.util;

import android.os.Handler;
import android.os.Looper;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class Task {

    public interface Callback<T> {
        void onResult(T value);
    }

    private static final ExecutorService pool = Executors.newFixedThreadPool(4);
    private static final Handler main = new Handler(Looper.getMainLooper());

    private Task() {
    }

    public static void run(Runnable block) {
        pool.execute(block);
    }

    public static <T> void call(java.util.concurrent.Callable<T> block, Callback<T> callback) {
        pool.execute(() -> {
            T value = null;
            try {
                value = block.call();
            } catch (Throwable ignored) {
            }
            T result = value;
            main.post(() -> callback.onResult(result));
        });
    }

    public static void ui(Runnable block) {
        main.post(block);
    }
}
