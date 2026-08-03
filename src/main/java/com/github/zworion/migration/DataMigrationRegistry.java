package com.github.zworion.migration;

import com.google.gson.JsonObject;
import net.minecraft.nbt.CompoundTag;

public interface DataMigrationRegistry {
    CompoundTag migrateChipNbt(CompoundTag tag);

    JsonObject migrateTemplate(JsonObject json);

    CompoundTag migrateRuntimeData(CompoundTag tag);
}
