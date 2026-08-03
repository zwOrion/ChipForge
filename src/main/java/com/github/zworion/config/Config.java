package com.github.zworion.config;

import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.common.ModConfigSpec;

public final class Config {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    private static final ModConfigSpec.IntValue RUNTIME_SAVE_INTERVAL_SECONDS = BUILDER
            .comment("Runtime state save interval in seconds.")
            .defineInRange("runtime.save_interval_seconds", 30, 1, 3600);

    public static final ModConfigSpec SPEC = BUILDER.build();

    public static int runtimeSaveIntervalSeconds;

    private Config() {
    }

    public static void onLoad(final ModConfigEvent event) {
        if (!(event instanceof ModConfigEvent.Loading || event instanceof ModConfigEvent.Reloading)) {
            return;
        }
        if (event.getConfig().getSpec() != SPEC) {
            return;
        }
        runtimeSaveIntervalSeconds = RUNTIME_SAVE_INTERVAL_SECONDS.get();
    }
}
