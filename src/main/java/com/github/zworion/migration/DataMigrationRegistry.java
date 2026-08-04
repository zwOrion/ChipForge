package com.github.zworion.migration;

import com.google.gson.JsonObject;
import net.minecraft.nbt.CompoundTag;

/**
 * 数据迁移注册表接口。
 *
 * <p>芯片 NBT、模板 JSON 和运行时 SavedData 都带 schemaVersion。
 * 读取旧数据时必须先通过这里迁移到当前结构，再交给业务 codec 解码。</p>
 */
public interface DataMigrationRegistry {
    /**
     * 迁移芯片 BlockEntity NBT。
     *
     * @param tag 原始芯片 NBT。
     * @return 迁移到当前 schema 后的 NBT。
     */
    CompoundTag migrateChipNbt(CompoundTag tag);

    /**
     * 迁移模板 JSON。
     *
     * @param json 原始模板 JSON。
     * @return 迁移到当前 schema 后的模板 JSON。
     */
    JsonObject migrateTemplate(JsonObject json);

    /**
     * 迁移全局运行时 SavedData。
     *
     * @param tag 原始运行时数据 NBT。
     * @return 迁移到当前 schema 后的运行时数据 NBT。
     */
    CompoundTag migrateRuntimeData(CompoundTag tag);
}
