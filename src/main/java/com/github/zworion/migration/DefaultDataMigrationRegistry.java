package com.github.zworion.migration;

import com.github.zworion.ChipForge;
import com.github.zworion.ChipForgeConstants;
import com.github.zworion.chip.codec.ChipNbtKeys;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.nbt.CompoundTag;

/**
 * 默认数据迁移注册表。
 *
 * <p>v0.1.0 当前只有 schemaVersion=1，因此迁移策略是“当前版本直通、未知版本拒绝”。
 * 所有迁移方法都不会修改传入对象；迁移失败时记录日志并返回原始数据副本，避免破坏玩家存档。</p>
 */
public final class DefaultDataMigrationRegistry implements DataMigrationRegistry {
    /**
     * JSON schemaVersion 字段名。
     */
    private static final String SCHEMA_VERSION = "schemaVersion";

    /**
     * 迁移芯片 BlockEntity NBT。
     *
     * @param tag 原始芯片 NBT。
     * @return 当前 schema 的芯片 NBT；失败时返回原始 NBT 副本。
     */
    @Override
    public CompoundTag migrateChipNbt(CompoundTag tag) {
        CompoundTag original = tag.copy();
        try {
            int schemaVersion = tag.getIntOr(ChipNbtKeys.SCHEMA_VERSION, ChipNbtKeys.CURRENT_SCHEMA_VERSION);
            requireCurrentVersion("芯片 NBT", schemaVersion, ChipNbtKeys.CURRENT_SCHEMA_VERSION);
            return original;
        } catch (RuntimeException exception) {
            ChipForge.LOGGER.warn("芯片 NBT 迁移失败，已保留原始数据。原始 NBT: {}", tag, exception);
            return original;
        }
    }

    /**
     * 迁移模板 JSON。
     *
     * @param json 原始模板 JSON。
     * @return 当前 schema 的模板 JSON；失败时返回原始 JSON 副本。
     */
    @Override
    public JsonObject migrateTemplate(JsonObject json) {
        JsonObject original = json.deepCopy();
        try {
            int schemaVersion = readJsonSchemaVersion(json, ChipForgeConstants.TEMPLATE_SCHEMA_VERSION);
            requireCurrentVersion("模板 JSON", schemaVersion, ChipForgeConstants.TEMPLATE_SCHEMA_VERSION);
            return original;
        } catch (RuntimeException exception) {
            ChipForge.LOGGER.warn("模板 JSON 迁移失败，已保留原始数据。原始 JSON: {}", json, exception);
            return original;
        }
    }

    /**
     * 迁移全局运行时 SavedData。
     *
     * @param tag 原始运行时数据 NBT。
     * @return 当前 schema 的运行时 NBT；失败时返回原始 NBT 副本。
     */
    @Override
    public CompoundTag migrateRuntimeData(CompoundTag tag) {
        CompoundTag original = tag.copy();
        try {
            int schemaVersion = tag.getIntOr(SCHEMA_VERSION, ChipForgeConstants.RUNTIME_DATA_SCHEMA_VERSION);
            requireCurrentVersion("运行时数据 NBT", schemaVersion, ChipForgeConstants.RUNTIME_DATA_SCHEMA_VERSION);
            return original;
        } catch (RuntimeException exception) {
            ChipForge.LOGGER.warn("运行时数据迁移失败，已保留原始数据。原始 NBT: {}", tag, exception);
            return original;
        }
    }

    /**
     * 读取 JSON schemaVersion。
     *
     * @param json 原始 JSON。
     * @param defaultVersion 缺省版本。
     * @return JSON 中声明的 schema 版本，缺失时返回默认版本。
     */
    private static int readJsonSchemaVersion(JsonObject json, int defaultVersion) {
        JsonElement element = json.get(SCHEMA_VERSION);
        if (element == null || element.isJsonNull()) {
            return defaultVersion;
        }
        return element.getAsInt();
    }

    /**
     * 要求数据版本等于当前版本。
     *
     * <p>当前还没有历史迁移链，因此非当前版本都按未知版本拒绝。后续新增 v2 时应在这里分派到具体 migrator。</p>
     *
     * @param dataType 数据类型名称，用于日志和异常信息。
     * @param actualVersion 数据中读取到的版本。
     * @param currentVersion 当前支持版本。
     */
    private static void requireCurrentVersion(String dataType, int actualVersion, int currentVersion) {
        if (actualVersion != currentVersion) {
            throw new IllegalArgumentException(dataType + " 存在未知 schemaVersion: " + actualVersion);
        }
    }
}
