package com.mornfire.ymondf.content.story;

public interface ActionSink {
    void playCutscene(String id);

    void startDialogue(String id);

    void setFlag(String key, boolean value);

    void completeQuest(String questId);

    void setCounter(String key, int value);

    void addCounter(String key, int amount);

    void playSound(String sound, float volume, float pitch, boolean personal);

    void giveMap(double x, double z, int scale);

    void message(String key);
}
