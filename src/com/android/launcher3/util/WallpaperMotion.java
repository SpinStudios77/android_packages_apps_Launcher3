/*
 * Copyright (C) 2026 The LineageOS Project
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.launcher3.util;

import android.content.ContentResolver;
import android.content.Context;
import android.database.ContentObserver;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.Log;

import com.android.launcher3.R;

import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Home screen "Wallpaper motion" switch: whether the wallpaper scrolls with the pages
 * (parallax) and zooms out when the app drawer or the notification shade opens.
 *
 * The value lives in {@link Settings.Secure} under {@link #SETTING} so that SystemUI can apply
 * it to the shade zoom too. When it has never been set, the default comes from
 * {@code R.bool.config_wallpaperMotionDefault} and is written back once.
 */
public final class WallpaperMotion {

    private static final String TAG = "WallpaperMotion";

    /** Settings.Secure key, 1 = motion on, 0 = off. SystemUI reads the same key. */
    public static final String SETTING = "launcher_wallpaper_motion";

    private static volatile Boolean sEnabled;
    private static final CopyOnWriteArrayList<Runnable> sListeners = new CopyOnWriteArrayList<>();

    private WallpaperMotion() { }

    /**
     * @brief Returns whether wallpaper motion is enabled (cached after the first read).
     * @param context any context of the launcher process.
     * @return true when the wallpaper may scroll and zoom.
     */
    public static boolean isEnabled(Context context) {
        Boolean cached = sEnabled;
        return cached != null ? cached : load(context.getApplicationContext());
    }

    /**
     * @brief Turns wallpaper motion on or off and tells the registered listeners.
     * @param context any context of the launcher process.
     * @param enabled the new value.
     * @return nothing.
     */
    public static void setEnabled(Context context, boolean enabled) {
        try {
            Settings.Secure.putInt(context.getContentResolver(), SETTING, enabled ? 1 : 0);
        } catch (SecurityException e) {
            Log.w(TAG, "Can't store " + SETTING, e);
        }
        update(enabled);
    }

    /**
     * @brief Registers a callback run on the main thread whenever the value changes.
     * @param listener the callback.
     * @return nothing.
     */
    public static void addListener(Runnable listener) {
        sListeners.addIfAbsent(listener);
    }

    /**
     * @brief Unregisters a callback added with {@link #addListener}.
     * @param listener the callback.
     * @return nothing.
     */
    public static void removeListener(Runnable listener) {
        sListeners.remove(listener);
    }

    /**
     * @brief Reads the setting (writing the default when unset) and starts observing it.
     * @param app the application context.
     * @return the current value.
     */
    private static synchronized boolean load(Context app) {
        if (sEnabled != null) {
            return sEnabled;
        }
        final ContentResolver resolver = app.getContentResolver();
        int value = Settings.Secure.getInt(resolver, SETTING, -1);
        if (value == -1) {
            value = app.getResources().getBoolean(R.bool.config_wallpaperMotionDefault) ? 1 : 0;
            try {
                Settings.Secure.putInt(resolver, SETTING, value);
            } catch (SecurityException e) {
                Log.w(TAG, "Can't store the default " + SETTING, e);
            }
        }
        resolver.registerContentObserver(Settings.Secure.getUriFor(SETTING), false,
                new ContentObserver(new Handler(Looper.getMainLooper())) {
                    @Override
                    public void onChange(boolean selfChange) {
                        update(Settings.Secure.getInt(resolver, SETTING, 1) != 0);
                    }
                });
        sEnabled = value != 0;
        return sEnabled;
    }

    /**
     * @brief Stores a new value and notifies listeners if it changed.
     * @param enabled the new value.
     * @return nothing.
     */
    private static void update(boolean enabled) {
        Boolean old = sEnabled;
        sEnabled = enabled;
        if (old == null || old != enabled) {
            for (Runnable listener : sListeners) {
                listener.run();
            }
        }
    }
}
