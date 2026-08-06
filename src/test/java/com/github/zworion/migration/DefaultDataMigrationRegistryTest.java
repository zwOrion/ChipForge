package com.github.zworion.migration;

import com.github.zworion.ChipForgeConstants;
import com.github.zworion.chip.codec.ChipNbtKeys;
import com.google.gson.JsonObject;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;

/**
 * 默认数据迁移注册表测试。
 *
 * <p>v0.1.0 还没有历史迁移链，因此当前测试固定三个基础契约：
 * 当前 schemaVersion 直通、未知 schemaVersion 保留原始数据副本、迁移结果不会复用调用方传入对象。</p>
 */
class DefaultDataMigrationRegistryTest {
    /**
     * 待测迁移注册表。
     */
    private final DataMigrationRegistry registry = new DefaultDataMigrationRegistry();

    /**
     * 芯片 NBT 当前版本应按等价副本直通。
     */
    @Test
    void currentChipNbtVersionPassesThroughAsCopy() {
        CompoundTag input = chipNbt(ChipNbtKeys.CURRENT_SCHEMA_VERSION);

        CompoundTag migrated = registry.migrateChipNbt(input);

        assertEquals(input, migrated);
        assertNotSame(input, migrated);
        assertResultMutationDoesNotAffectOriginal(input, migrated);
    }

    /**
     * 芯片 NBT 未知版本应触发拒绝策略，并以原始数据副本形式返回，避免破坏存档。
     */
    @Test
    void unknownChipNbtVersionKeepsOriginalCopy() {
        CompoundTag input = chipNbt(999);

        CompoundTag migrated = registry.migrateChipNbt(input);

        assertEquals(input, migrated);
        assertNotSame(input, migrated);
        assertEquals(999, migrated.getIntOr(ChipNbtKeys.SCHEMA_VERSION, 0));
        assertResultMutationDoesNotAffectOriginal(input, migrated);
    }

    /**
     * 模板 JSON 当前版本应按等价副本直通。
     */
    @Test
    void currentTemplateVersionPassesThroughAsCopy() {
        JsonObject input = templateJson(ChipForgeConstants.TEMPLATE_SCHEMA_VERSION);

        JsonObject migrated = registry.migrateTemplate(input);

        assertEquals(input, migrated);
        assertNotSame(input, migrated);
        assertJsonResultMutationDoesNotAffectOriginal(input, migrated);
    }

    /**
     * 模板 JSON 未知版本应保留原始数据副本，不在当前阶段尝试猜测迁移。
     */
    @Test
    void unknownTemplateVersionKeepsOriginalCopy() {
        JsonObject input = templateJson(999);

        JsonObject migrated = registry.migrateTemplate(input);

        assertEquals(input, migrated);
        assertNotSame(input, migrated);
        assertEquals(999, migrated.get("schemaVersion").getAsInt());
        assertJsonResultMutationDoesNotAffectOriginal(input, migrated);
    }

    /**
     * 运行时 SavedData 当前版本应按等价副本直通。
     */
    @Test
    void currentRuntimeDataVersionPassesThroughAsCopy() {
        CompoundTag input = runtimeData(ChipForgeConstants.RUNTIME_DATA_SCHEMA_VERSION);

        CompoundTag migrated = registry.migrateRuntimeData(input);

        assertEquals(input, migrated);
        assertNotSame(input, migrated);
        assertResultMutationDoesNotAffectOriginal(input, migrated);
    }

    /**
     * 运行时 SavedData 未知版本应保留原始数据副本，等待后续版本实现明确迁移链。
     */
    @Test
    void unknownRuntimeDataVersionKeepsOriginalCopy() {
        CompoundTag input = runtimeData(999);

        CompoundTag migrated = registry.migrateRuntimeData(input);

        assertEquals(input, migrated);
        assertNotSame(input, migrated);
        assertEquals(999, migrated.getIntOr("schemaVersion", 0));
        assertResultMutationDoesNotAffectOriginal(input, migrated);
    }

    /**
     * 创建芯片 NBT 测试数据。
     *
     * @param schemaVersion 待写入的 schemaVersion。
     * @return 包含最小业务字段的芯片 NBT。
     */
    private static CompoundTag chipNbt(int schemaVersion) {
        CompoundTag tag = new CompoundTag();
        tag.putInt(ChipNbtKeys.SCHEMA_VERSION, schemaVersion);
        tag.putString(ChipNbtKeys.STATUS, "draft");
        tag.putString(ChipNbtKeys.TIER, "copper");
        tag.putString("payload", "chip");
        return tag;
    }

    /**
     * 创建模板 JSON 测试数据。
     *
     * @param schemaVersion 待写入的 schemaVersion。
     * @return 包含最小业务字段的模板 JSON。
     */
    private static JsonObject templateJson(int schemaVersion) {
        JsonObject json = new JsonObject();
        json.addProperty("schemaVersion", schemaVersion);
        json.addProperty("templateId", "template-1");
        json.addProperty("name", "测试模板");
        return json;
    }

    /**
     * 创建运行时 SavedData 测试数据。
     *
     * @param schemaVersion 待写入的 schemaVersion。
     * @return 包含最小业务字段的运行时 NBT。
     */
    private static CompoundTag runtimeData(int schemaVersion) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("schemaVersion", schemaVersion);
        tag.putLong("lastActiveGameTime", 1234L);
        return tag;
    }

    /**
     * 验证修改迁移结果不会影响原始 NBT。
     *
     * @param original 原始 NBT。
     * @param migrated 迁移结果。
     */
    private static void assertResultMutationDoesNotAffectOriginal(CompoundTag original, CompoundTag migrated) {
        migrated.putString("mutated", "yes");

        assertFalse(original.contains("mutated"));
    }

    /**
     * 验证修改迁移结果不会影响原始 JSON。
     *
     * @param original 原始 JSON。
     * @param migrated 迁移结果。
     */
    private static void assertJsonResultMutationDoesNotAffectOriginal(JsonObject original, JsonObject migrated) {
        migrated.addProperty("mutated", "yes");

        assertFalse(original.has("mutated"));
    }
}
