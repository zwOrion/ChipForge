package com.github.zworion.runtime.power;

import com.github.zworion.chip.model.ChipTier;

public final class PulseWindow {
    public static final int WINDOW_TICKS = 20;

    private final int[] buckets = new int[WINDOW_TICKS];
    private long lastTick = Long.MIN_VALUE;

    public void recordPulse(long gameTime) {
        rotateTo(gameTime);
        buckets[(int) (gameTime % WINDOW_TICKS)]++;
    }

    public double averagePerTick(long gameTime) {
        rotateTo(gameTime);
        int total = 0;
        for (int bucket : buckets) {
            total += bucket;
        }
        return total / (double) WINDOW_TICKS;
    }

    public boolean exceedsLimit(ChipTier tier, long gameTime) {
        return averagePerTick(gameTime) > tier.pulsePerTickLimit();
    }

    private void rotateTo(long gameTime) {
        if (lastTick == Long.MIN_VALUE) {
            lastTick = gameTime;
            return;
        }
        long elapsed = gameTime - lastTick;
        if (elapsed <= 0) {
            return;
        }
        int steps = (int) Math.min(elapsed, WINDOW_TICKS);
        for (int i = 1; i <= steps; i++) {
            buckets[(int) ((lastTick + i) % WINDOW_TICKS)] = 0;
        }
        lastTick = gameTime;
    }
}
