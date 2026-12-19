package com.mornfire.ymondf.sim.progress;

public interface PlayerFlags {
    boolean has(String key);

    boolean set(String key, boolean value);

    boolean claim(String key);

    int counter(String key);

    void setCounter(String key, int value);

    void addCounter(String key, int amount);
}
