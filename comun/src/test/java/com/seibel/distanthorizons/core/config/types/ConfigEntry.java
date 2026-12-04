package com.seibel.distanthorizons.core.config.types;

/** Stub de test de la entrada de config de Distant Horizons. */
public class ConfigEntry<T> {
    public T value;
    public int saveCount;
    private final T defaultValue;

    public ConfigEntry(T defaultValue) {
        this.defaultValue = defaultValue;
        this.value = defaultValue;
    }

    public T get() {
        return value;
    }

    public T getDefaultValue() {
        return defaultValue;
    }

    public void set(T nuevo) {
        this.value = nuevo;
        this.saveCount++;
    }

    public void setWithoutSaving(T nuevo) {
        this.value = nuevo;
    }

    public void reset() {
        this.value = defaultValue;
        this.saveCount = 0;
    }
}
