/*
 * Copyright (c) 2026 N-Gage Play Contributors
 * Based on EKA2L1 project (GPLv3).
 */

package com.github.eka2l1.ngage;

import static com.github.eka2l1.emu.Constants.PREF_DEFAULT_PROFILE;
import static com.github.eka2l1.emu.Constants.PREF_KEEP_SCREEN;
import static com.github.eka2l1.emu.Constants.PREF_NGAGE_DEFAULTS_APPLIED;
import static com.github.eka2l1.emu.Constants.PREF_NGAGE_PRESET;
import static com.github.eka2l1.emu.Constants.PREF_RTOS_LEVEL;
import static com.github.eka2l1.emu.Constants.PREF_THEME;
import static com.github.eka2l1.emu.Constants.PREF_VIBRATION;

import com.github.eka2l1.config.ProfileModel;
import com.github.eka2l1.config.ProfilesManager;
import com.github.eka2l1.emu.Emulator;
import com.github.eka2l1.settings.AppDataStore;

import java.io.File;

/**
 * Manages N-Gage focused performance presets and first-launch handheld defaults
 * so Nokia N-Gage Classic / QD games run smoothly out of the box on Android arm64-v8a.
 */
public final class NGagePresetManager {
    public static final int PRESET_SMOOTH = 0;
    public static final int PRESET_MAX_FPS = 1;
    public static final int PRESET_HIGH_ACCURACY = 2;

    public static final String DEFAULT_HANDHELD_PROFILE_NAME = "N-Gage Handheld";

    private NGagePresetManager() {
    }

    /**
     * Applies smooth N-Gage defaults once on first launch after folders are created.
     */
    public static void applyInitialDefaultsIfNeeded() {
        AppDataStore androidStore = AppDataStore.getAndroidStore();
        if (androidStore.getBoolean(PREF_NGAGE_DEFAULTS_APPLIED, false)) {
            return;
        }

        androidStore.putString(PREF_THEME, "dark");
        androidStore.putBoolean(PREF_KEEP_SCREEN, true);
        androidStore.putBoolean(PREF_VIBRATION, true);
        androidStore.putInt(PREF_NGAGE_PRESET, PRESET_SMOOTH);

        ensureDefaultHandheldProfile(androidStore);

        androidStore.putBoolean(PREF_NGAGE_DEFAULTS_APPLIED, true);
        androidStore.save();

        applyPerformancePreset(PRESET_SMOOTH);
    }

    public static int getCurrentPreset() {
        return AppDataStore.getAndroidStore().getInt(PREF_NGAGE_PRESET, PRESET_SMOOTH);
    }

    /**
     * Applies one of the N-Gage performance presets to config.yml and reloads the native core.
     */
    public static void applyPerformancePreset(int preset) {
        AppDataStore emuStore = AppDataStore.getEmulatorStore();

        // Core arm64-v8a smooth N-Gage settings
        emuStore.putString("cpu", "dynarmic");
        emuStore.putBoolean("enable-hw-gles1", true);
        emuStore.putBoolean("enable-nearest-neighbor-filter", true);
        emuStore.putBoolean("integer-scaling", true);
        emuStore.putBoolean("cpu-load-save", true);
        emuStore.putBoolean("extensive-logging", false);
        emuStore.putBoolean("hide-system-apps", true);
        emuStore.putBoolean("fbs-enable-compression-queue", false);

        String existingName = emuStore.getString("device-display-name", "");
        if (existingName == null || existingName.isEmpty() || "EKA2L1".equals(existingName)) {
            emuStore.putString("device-display-name", "N-Gage Play");
        }

        int rtosIndex;
        switch (preset) {
            case PRESET_MAX_FPS:
                emuStore.putString(PREF_RTOS_LEVEL, "low");
                emuStore.putString("screen-buffer-sync", "off");
                rtosIndex = 0;
                break;
            case PRESET_HIGH_ACCURACY:
                emuStore.putString(PREF_RTOS_LEVEL, "high");
                emuStore.putString("screen-buffer-sync", "on");
                rtosIndex = 2;
                break;
            case PRESET_SMOOTH:
            default:
                emuStore.putString(PREF_RTOS_LEVEL, "mid");
                emuStore.putString("screen-buffer-sync", "preferred");
                rtosIndex = 1;
                preset = PRESET_SMOOTH;
                break;
        }
        emuStore.save();

        AppDataStore androidStore = AppDataStore.getAndroidStore();
        androidStore.putInt(PREF_NGAGE_PRESET, preset);
        androidStore.save();

        if (Emulator.isInitialized()) {
            Emulator.loadConfig();
            Emulator.setRtosLevel(rtosIndex);
        }
    }

    private static void ensureDefaultHandheldProfile(AppDataStore androidStore) {
        File profileDir = new File(Emulator.getProfilesDir(), DEFAULT_HANDHELD_PROFILE_NAME);
        if (!profileDir.exists()) {
            //noinspection ResultOfMethodCallIgnored
            profileDir.mkdirs();
        }
        File configFile = new File(profileDir, Emulator.APP_CONFIG_FILE);
        if (!configFile.exists()) {
            ProfileModel model = new ProfileModel(profileDir);
            ProfilesManager.saveConfig(model);
        }
        if (androidStore.getString(PREF_DEFAULT_PROFILE, null) == null) {
            androidStore.putString(PREF_DEFAULT_PROFILE, DEFAULT_HANDHELD_PROFILE_NAME);
        }
    }
}
