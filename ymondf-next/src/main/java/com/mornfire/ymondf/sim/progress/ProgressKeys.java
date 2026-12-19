package com.mornfire.ymondf.sim.progress;

public final class ProgressKeys {

    public static String quest(String questId) {
        return "ymondf:quest." + questId;
    }

    public static String kills(String questId) {
        return "ymondf:quest.kills." + questId;
    }

    public static String chainDone(String nodeId) {
        return "ymondf:chain." + nodeId;
    }

    public static String node(String nodeId) {
        return "ymondf:node." + nodeId;
    }

    public static final String SANITY = "ymondf:sanity";

    public static final String PAGES = "ymondf:prelude_pages";

    public static final String PAGE_BASELINE = "ymondf:prelude_page_baseline";

    public static final String PAGE_BASE_INIT = "ymondf:prelude_page_base_init";

    public static final String MUTATION = "ymondf:prelude_mutation";

    public static String pageSeen(int pageIndex) {
        return "ymondf:page_seen_" + pageIndex;
    }

    public static final String PROLOGUE_READ = "ymondf:prologue_read";

    public static final String PROLOGUE_DAY = "ymondf:prologue_day";

    private ProgressKeys() {
    }
}
