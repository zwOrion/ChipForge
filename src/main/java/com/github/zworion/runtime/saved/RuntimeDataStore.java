package com.github.zworion.runtime.saved;

public interface RuntimeDataStore {
    void markDirty();

    boolean isDirty();

    void saveIfDirty();

    void forceSave();
}
