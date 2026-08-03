package com.github.zworion.chip.service;

import com.github.zworion.chip.model.BurnReason;
import com.github.zworion.runtime.signal.SignalVector;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

public interface ChipRuntimeService {
    void onNeighborSignalChanged(ServerLevel level, BlockPos pos);

    void recomputeOutput(ServerLevel level, BlockPos pos, SignalVector input);

    void burn(ServerLevel level, BlockPos pos, BurnReason reason);
}
