package com.github.zworion.runtime.tick;

import net.minecraft.server.level.ServerLevel;

public interface ServerTickCoordinator {
    void tick(ServerLevel level);
}
