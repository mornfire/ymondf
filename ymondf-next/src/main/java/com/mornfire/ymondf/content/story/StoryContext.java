package com.mornfire.ymondf.content.story;

public interface StoryContext {

    record Pos(double x, double z) {
    }

    boolean hasFlag(String key);

    int counter(String key);

    int sanity();

    Pos position();

    double pitch();

    long dayTime();

    boolean night();

    int collectedPages();

    Pos site(String key);
}
