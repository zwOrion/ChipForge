package com.github.zworion.runtime.saved;

/**
 * 运行时状态持久化仓库接口。
 *
 * <p>该接口服务于“内存脏标记 + 定期落盘”策略，只保存服务器重启后需要恢复的动态状态。
 * 芯片静态配置仍保存在 BlockEntity NBT 中，不应通过这里重复落盘。</p>
 */
public interface RuntimeDataStore {
    /**
     * 标记运行时数据已变化。
     */
    void markDirty();

    /**
     * 查询运行时数据是否需要落盘。
     *
     * @return 存在未保存变更时返回 true。
     */
    boolean isDirty();

    /**
     * 如果存在脏数据则执行落盘。
     */
    void saveIfDirty();

    /**
     * 强制落盘。
     *
     * <p>世界保存事件和服务器关闭事件应调用该方法，确保重要运行时状态不会等待下一次定时检查。</p>
     */
    void forceSave();
}
