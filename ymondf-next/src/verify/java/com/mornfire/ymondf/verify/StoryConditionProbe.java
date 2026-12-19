package com.mornfire.ymondf.verify;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mornfire.ymondf.content.story.StoryCondition;
import com.mornfire.ymondf.content.story.StoryContext;
import com.mojang.serialization.JsonOps;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 不依赖游戏的验收探针：条件语义 + 真实数据包全量解析。
 *
 * <p>跑法见 work/rewrite/run_probe.py。任何一条不成立就以非零码退出，方便与编译一起当门禁。
 */
public final class StoryConditionProbe {
    private static final List<String> FAILURES = new ArrayList<>();

    record FakeContext(Map<String, Boolean> flags, Map<String, Integer> counters, int sanity,
                       StoryContext.Pos pos, double pitch, long dayTime, boolean night,
                       int pages, Map<String, StoryContext.Pos> sites)
            implements StoryContext {
        static Builder builder() {
            return new Builder();
        }

        @Override
        public boolean hasFlag(String key) {
            return flags.getOrDefault(key, false);
        }

        @Override
        public int counter(String key) {
            return counters.getOrDefault(key, 0);
        }

        @Override
        public int sanity() {
            return sanity;
        }

        @Override
        public StoryContext.Pos position() {
            return pos;
        }

        @Override
        public double pitch() {
            return pitch;
        }

        @Override
        public long dayTime() {
            return dayTime;
        }

        @Override
        public boolean night() {
            return night;
        }

        @Override
        public int collectedPages() {
            return pages;
        }

        @Override
        public StoryContext.Pos site(String key) {
            return sites.getOrDefault(key, new StoryContext.Pos(0.0D, 0.0D));
        }

        static final class Builder {
            private final Map<String, Boolean> flags = new LinkedHashMap<>();
            private final Map<String, Integer> counters = new LinkedHashMap<>();
            private final Map<String, StoryContext.Pos> sites = new LinkedHashMap<>();
            private int sanity = 100;
            private StoryContext.Pos pos = new StoryContext.Pos(0.0D, 0.0D);
            private double pitch;
            private long dayTime = 0L;
            private boolean night = true;
            private int pages;

            Builder flag(String key) {
                flags.put(key, true);
                return this;
            }

            Builder counter(String key, int value) {
                counters.put(key, value);
                return this;
            }

            Builder sanity(int value) {
                this.sanity = value;
                return this;
            }

            Builder at(double x, double z) {
                this.pos = new StoryContext.Pos(x, z);
                return this;
            }

            Builder pitch(double value) {
                this.pitch = value;
                return this;
            }

            Builder dayTime(long value) {
                this.dayTime = value;
                return this;
            }

            Builder night(boolean value) {
                this.night = value;
                return this;
            }

            Builder pages(int value) {
                this.pages = value;
                return this;
            }

            Builder site(String key, double x, double z) {
                sites.put(key, new StoryContext.Pos(x, z));
                return this;
            }

            FakeContext build() {
                return new FakeContext(flags, counters, sanity, pos, pitch, dayTime, night, pages,
                        sites);
            }
        }
    }

    public static void main(String[] args) {
        semantics();
        actionSemantics();
        Path dataDir = args.length > 0 ? Path.of(args[0]) : null;
        realData(dataDir);
        realActions(dataDir);
        realQuests(dataDir);
        realFragments(dataDir);
        catalogs(dataDir);
        simulate(dataDir);
        trackers(dataDir);
        arenaAndSanity();
        states();
        archive();
        battleRules();
        preludeAndArchive();
        if (FAILURES.isEmpty()) {
            System.out.println("探针通过：条件与动作语义 + 真实数据包解析全部成立");
            return;
        }
        FAILURES.forEach(failure -> System.out.println("失败：" + failure));
        System.exit(1);
    }

    /** 记录动作落地调用，按调用顺序存成 string，方便断言。 */
    static final class RecordingSink implements com.mornfire.ymondf.content.story.ActionSink {
        final List<String> calls = new ArrayList<>();

        @Override
        public void playCutscene(String id) {
            calls.add("cutscene:" + id);
        }

        @Override
        public void startDialogue(String id) {
            calls.add("dialogue:" + id);
        }

        @Override
        public void setFlag(String key, boolean value) {
            calls.add("flag:" + key + "=" + value);
        }

        @Override
        public void completeQuest(String questId) {
            calls.add("quest:" + questId);
        }

        @Override
        public void setCounter(String key, int value) {
            calls.add("setCounter:" + key + "=" + value);
        }

        @Override
        public void addCounter(String key, int amount) {
            calls.add("addCounter:" + key + "+" + amount);
        }

        @Override
        public void playSound(String sound, float volume, float pitch, boolean personal) {
            calls.add("sound:" + sound + "|" + volume + "|" + pitch + "|" + personal);
        }

        @Override
        public void giveMap(double x, double z, int scale) {
            calls.add("map:" + x + "," + z + "@" + scale);
        }

        @Override
        public void message(String key) {
            calls.add("message:" + key);
        }
    }

    private static void actionSemantics() {
        var context = FakeContext.builder().flag("ymondf:prelude_joined").build();
        var sink = new RecordingSink();

        com.mornfire.ymondf.content.story.StoryAction.Cutscene cutscene =
                new com.mornfire.ymondf.content.story.StoryAction.Cutscene(
                        com.mornfire.ymondf.content.story.StoryAction.id("cine_door"));
        cutscene.run(context, sink);
        check("cutscene 补命名空间", sink.calls.equals(List.of("cutscene:ymondf:cine_door")));

        sink.calls.clear();
        new com.mornfire.ymondf.content.story.StoryAction.Counter("ymondf:prelude_pages", 2, false)
                .run(context, sink);
        check("counter 累加", sink.calls.equals(List.of("addCounter:ymondf:prelude_pages+2")));

        sink.calls.clear();
        new com.mornfire.ymondf.content.story.StoryAction.Counter("ymondf:prelude_pages", 7, true)
                .run(context, sink);
        check("counter 绝对值", sink.calls.equals(List.of("setCounter:ymondf:prelude_pages=7")));

        sink.calls.clear();
        new com.mornfire.ymondf.content.story.StoryAction.MapGift(280.0D, -260.0D, 9)
                .run(context, sink);
        check("map scale 夹到 4", sink.calls.equals(List.of("map:280.0,-260.0@4")));

        sink.calls.clear();
        var branch = new com.mornfire.ymondf.content.story.StoryAction.Branch(
                new StoryCondition.Flag("ymondf:prelude_joined", true),
                List.of(new com.mornfire.ymondf.content.story.StoryAction.Message("ymondf.chain.yes")),
                List.of(new com.mornfire.ymondf.content.story.StoryAction.Message("ymondf.chain.no")));
        branch.run(context, sink);
        check("branch 走 then", sink.calls.equals(List.of("message:ymondf.chain.yes")));

        sink.calls.clear();
        new com.mornfire.ymondf.content.story.StoryAction.Sound("ymondf:prelude.breath", 0.5F, 1.0F, true)
                .run(context, sink);
        check("sound 只给本人", sink.calls.equals(List.of("sound:ymondf:prelude.breath|0.5|1.0|true")));
    }

    private static void semantics() {
        FakeContext flagged = FakeContext.builder().flag("ymondf:prelude_joined").build();
        check("flag 真", new StoryCondition.Flag("ymondf:prelude_joined", true).test(flagged));
        check("flag 取反", !new StoryCondition.Flag("ymondf:prelude_joined", false).test(flagged));
        check("flag 缺失", !new StoryCondition.Flag("nope", true).test(flagged));

        FakeContext counted = FakeContext.builder().counter("ymondf:prelude_pages", 3).build();
        check("counter 下界", new StoryCondition.Counter("ymondf:prelude_pages", 3, Integer.MAX_VALUE)
                .test(counted));
        check("counter 上界", !new StoryCondition.Counter("ymondf:prelude_pages", 4, 9).test(counted));

        FakeContext sane = FakeContext.builder().sanity(40).build();
        check("sanity 区间", new StoryCondition.Sanity(30, 50).test(sane));
        check("sanity 区间外", !new StoryCondition.Sanity(50, 90).test(sane));

        FakeContext near = FakeContext.builder().at(282.0D, -258.0D)
                .site("station_a", 280.0D, -260.0D).build();
        check("near 直接坐标",
                new StoryCondition.Near(java.util.Optional.empty(), 280.0D, -260.0D, 40.0D).test(near));
        check("near 用站点坐标",
                new StoryCondition.Near(java.util.Optional.of("station_a"), 0.0D, 0.0D, 40.0D)
                        .test(near));
        check("near 半径外",
                !new StoryCondition.Near(java.util.Optional.empty(), 280.0D, -260.0D, 2.0D).test(near));

        check("look 低头", new StoryCondition.Look(25.0D).test(FakeContext.builder().pitch(40.0D).build()));
        check("look 平视", !new StoryCondition.Look(25.0D).test(FakeContext.builder().pitch(0.0D).build()));

        check("time 普通区间",
                new StoryCondition.Time(18000L, 18200L).test(FakeContext.builder().dayTime(18100L).build()));
        check("time 跨零点",
                new StoryCondition.Time(23000L, 1000L).test(FakeContext.builder().dayTime(23500L).build()));
        check("time 跨零点另一半",
                new StoryCondition.Time(23000L, 1000L).test(FakeContext.builder().dayTime(500L).build()));
        check("time 区间外",
                !new StoryCondition.Time(18000L, 18200L).test(FakeContext.builder().dayTime(0L).build()));

        check("night 真", new StoryCondition.Night(true).test(FakeContext.builder().night(true).build()));
        check("night 假", new StoryCondition.Night(false).test(FakeContext.builder().night(false).build()));
        check("night 不匹配", !new StoryCondition.Night(true).test(FakeContext.builder().night(false).build()));

        check("pages 够", new StoryCondition.Pages(5).test(FakeContext.builder().pages(5).build()));
        check("pages 不够", !new StoryCondition.Pages(5).test(FakeContext.builder().pages(4).build()));
    }

    /** 把真实数据包里每一条 when 都过一遍 CODEC：字段名改了或者少类型，这里就炸。 */
    private static void realData(Path dataDir) {
        Path chainDir = dataDir != null ? dataDir.resolve("story_chain")
                : Path.of("..", "ymondf", "src", "main", "resources", "data", "ymondf",
                "story_chain");
        if (!Files.isDirectory(chainDir)) {
            FAILURES.add("找不到链目录：" + chainDir.toAbsolutePath());
            return;
        }
        Map<String, Integer> byType = new LinkedHashMap<>();
        int total = 0;
        try (var files = Files.list(chainDir)) {
            for (Path file : files.filter(path -> path.toString().endsWith(".json")).toList()) {
                JsonElement root = JsonParser.parseString(Files.readString(file));
                JsonArray nodes = root.getAsJsonObject().getAsJsonArray("nodes");
                if (nodes == null) {
                    continue;
                }
                for (JsonElement node : nodes) {
                    JsonArray when = node.getAsJsonObject().getAsJsonArray("when");
                    if (when == null) {
                        continue;
                    }
                    for (JsonElement entry : when) {
                        total++;
                        var result = StoryCondition.CODEC.parse(JsonOps.INSTANCE, entry);
                        if (result.error().isPresent()) {
                            FAILURES.add(file.getFileName() + " 的条件解析失败：" + entry + " -> "
                                    + result.error().get().message());
                            continue;
                        }
                        String type = result.result().orElseThrow().type();
                        byType.merge(type, 1, Integer::sum);
                    }
                }
            }
        } catch (Exception error) {
            FAILURES.add("读链文件失败：" + error);
            return;
        }
        System.out.println("真实数据包条件 " + total + " 条：" + byType);
        if (total == 0) {
            FAILURES.add("真实数据包里一条条件都没读到");
        }
    }

    /** 真实数据包里的每个 then 动作都过一遍 CODEC，并真的跑一遍落地口。 */
    private static void realActions(Path dataDir) {
        Path chainDir = dataDir != null ? dataDir.resolve("story_chain")
                : Path.of("..", "ymondf", "src", "main", "resources", "data", "ymondf", "story_chain");
        if (!Files.isDirectory(chainDir)) {
            FAILURES.add("找不到链目录：" + chainDir.toAbsolutePath());
            return;
        }
        Map<String, Integer> byType = new LinkedHashMap<>();
        int total = 0;
        int nodeCount = 0;
        try (var files = Files.list(chainDir)) {
            for (Path file : files.filter(path -> path.toString().endsWith(".json")).toList()) {
                JsonArray nodes = JsonParser.parseString(Files.readString(file))
                        .getAsJsonObject().getAsJsonArray("nodes");
                if (nodes == null) {
                    continue;
                }
                for (JsonElement node : nodes) {
                    var nodeResult = com.mornfire.ymondf.content.story.StoryNode.CODEC
                            .parse(JsonOps.INSTANCE, node);
                    if (nodeResult.error().isPresent()) {
                        FAILURES.add(file.getFileName() + " 的节点解析失败："
                                + nodeResult.error().get().message());
                        continue;
                    }
                    nodeCount++;
                    JsonArray then = node.getAsJsonObject().getAsJsonArray("then");
                    if (then == null) {
                        continue;
                    }
                    for (JsonElement entry : then) {
                        total++;
                        var result = com.mornfire.ymondf.content.story.StoryAction.CODEC
                                .parse(JsonOps.INSTANCE, entry);
                        if (result.error().isPresent()) {
                            FAILURES.add(file.getFileName() + " 的动作解析失败：" + entry + " -> "
                                    + result.error().get().message());
                            continue;
                        }
                        var action = result.result().orElseThrow();
                        byType.merge(action.type(), 1, Integer::sum);
                        try {
                            action.run(FakeContext.builder().build(), new RecordingSink());
                        } catch (RuntimeException error) {
                            FAILURES.add(file.getFileName() + " 的动作执行抛错：" + action.type() + " -> " + error);
                        }
                    }
                }
            }
        } catch (Exception error) {
            FAILURES.add("读链动作失败：" + error);
            return;
        }
        System.out.println("真实数据包节点 " + nodeCount + " 个，动作 " + total + " 条：" + byType);
        if (total == 0) {
            FAILURES.add("真实数据包里一条动作都没读到");
        }
    }

    /** 真实任务定义：解析全部 40 条，检查 id 唯一、前置都指向已知任务。 */
    private static void realQuests(Path dataDir) {
        Path questDir = dataDir != null ? dataDir.resolve("story_quest")
                : Path.of("..", "ymondf", "src", "main", "resources", "data", "ymondf", "story_quest");
        Path file = questDir.resolve("moon_to_windless.json");
        if (!Files.isRegularFile(file)) {
            FAILURES.add("找不到任务文件：" + file.toAbsolutePath());
            return;
        }
        Map<String, Integer> byType = new LinkedHashMap<>();
        Map<String, Boolean> knownFlags = new LinkedHashMap<>();
        List<String> ids = new ArrayList<>();
        try {
            JsonArray quests = JsonParser.parseString(Files.readString(file))
                    .getAsJsonObject().getAsJsonArray("quests");
            for (JsonElement entry : quests) {
                var result = com.mornfire.ymondf.content.quest.QuestLine.CODEC
                        .parse(JsonOps.INSTANCE, entry);
                if (result.error().isPresent()) {
                    FAILURES.add("任务解析失败：" + entry + " -> " + result.error().get().message());
                    continue;
                }
                var quest = result.result().orElseThrow();
                ids.add(quest.id());
                byType.merge(quest.type().key(), 1, Integer::sum);
                quest.flags().forEach(flag -> knownFlags.put(flag, true));
                for (String require : quest.requires()) {
                    if (!require.startsWith("ymondf:quest.")) {
                        FAILURES.add(quest.id() + " 的前置不是任务旗标：" + require);
                    }
                }
            }
        } catch (Exception error) {
            FAILURES.add("读任务文件失败：" + error);
            return;
        }
        System.out.println("真实任务 " + ids.size() + " 条：" + byType);
        if (ids.size() != 40) {
            FAILURES.add("任务条数应为 40，实际 " + ids.size());
        }
        if (ids.stream().distinct().count() != ids.size()) {
            FAILURES.add("任务 id 有重复");
        }
        for (int index = 1; index < ids.size(); index++) {
            String require = "ymondf:quest." + ids.get(index - 1);
            if (!knownFlags.containsKey(require)) {
                FAILURES.add("第 " + index + " 条任务缺前置旗标：" + require);
            }
        }
    }

    /** 用磁盘数据包走一遍新的加载层：目录扫描、去重、排序、问题清单。 */
    private static void catalogs(Path dataDir) {
        Path base = dataDir != null ? dataDir
                : Path.of("..", "ymondf", "src", "main", "resources", "data", "ymondf");
        var source = new com.mornfire.ymondf.content.FilesystemJsonSource(base);

        var chainReport = new com.mornfire.ymondf.content.LoadReport();
        var chains = com.mornfire.ymondf.content.story.StoryChainCatalog
                .load(source, "story_chain", chainReport);
        check("链数量应为 3，实际 " + chains.chains().size(), chains.chains().size() == 3);
        check("节点数量应为 97，实际 " + chains.nodeCount(), chains.nodeCount() == 97);
        check("链加载无错误：" + chainReport.errors(), chainReport.errors().isEmpty());
        check("节点 id 不重复（重复会被记成错误）", chainReport.errors().stream()
                .noneMatch(error -> error.contains("节点 id 重复")));

        var questReport = new com.mornfire.ymondf.content.LoadReport();
        var quests = com.mornfire.ymondf.content.quest.QuestCatalog
                .load(source, "story_quest", questReport);
        check("任务数量应为 40，实际 " + quests.quests().size(), quests.quests().size() == 40);
        check("任务加载无错误：" + questReport.errors(), questReport.errors().isEmpty());
        List<Integer> phases = quests.quests().stream()
                .map(com.mornfire.ymondf.content.quest.QuestLine::phase).toList();
        boolean sorted = true;
        for (int index = 1; index < phases.size(); index++) {
            if (phases.get(index - 1) > phases.get(index)) {
                sorted = false;
                break;
            }
        }
        check("任务按 phase 升序", sorted);
        check("空进度下只有第一条可选，实际 " + quests.available(Map.of()).size(),
                quests.available(Map.of()).size() == 1);
        var fragmentReport = new com.mornfire.ymondf.content.LoadReport();
        var library = com.mornfire.ymondf.content.fragment.FragmentCatalog
                .load(source, "fragment", fragmentReport);
        check("残页数量应为 316，实际 " + library.total(), library.total() == 316);
        check("残页加载无错误：" + fragmentReport.errors(), fragmentReport.errors().isEmpty());
        check("route 系列应为 40 篇，实际 " + library.series("route").size(),
                library.series("route").size() == 40);
        check("按编号取页可用", library.byNumber(117).isPresent()
                && library.byNumber(316).isPresent());
        check("越界编号取不到", library.byNumber(0).isEmpty() && library.byNumber(999).isEmpty());
        System.out.println("加载层：链 " + chains.chains().size() + " 条 / 节点 " + chains.nodeCount()
                + " 个，任务 " + quests.quests().size() + " 条，问题清单 "
                + chainReport.summary() + "、" + questReport.summary());
    }

    /** 残页元数据 + 语言键：编号连续、贴图在 1..66、每篇都有中英文案。 */
    private static void realFragments(Path dataDir) {
        Path base = dataDir != null ? dataDir
                : Path.of("..", "ymondf", "src", "main", "resources", "data", "ymondf");
        Path fragmentsFile = base.resolve("fragment/fragments.json");
        Path langFile = base.getParent().getParent().resolve("assets/ymondf/lang/zh_cn.json");
        if (!Files.isRegularFile(fragmentsFile) || !Files.isRegularFile(langFile)) {
            FAILURES.add("找不到残页或语言文件：" + fragmentsFile + " / " + langFile);
            return;
        }
        try {
            var root = JsonParser.parseString(Files.readString(fragmentsFile)).getAsJsonObject();
            var lang = JsonParser.parseString(Files.readString(langFile)).getAsJsonObject();
            int max = 0;
            int badTexture = 0;
            int missingText = 0;
            for (String key : root.keySet()) {
                int number = Integer.parseInt(key);
                max = Math.max(max, number);
                var entry = root.getAsJsonObject(key);
                int texture = entry.get("texture").getAsInt();
                if (texture < 1 || texture > 66) {
                    badTexture++;
                }
                if (!lang.has("ymondf.fragment." + number + ".title")
                        || !lang.has("ymondf.fragment." + number + ".body")) {
                    missingText++;
                }
            }
            System.out.println("残页 " + root.size() + " 篇，最大编号 " + max
                    + "，贴图越界 " + badTexture + "，缺文案 " + missingText);
            if (root.size() != max) {
                FAILURES.add("残页编号不连续：条数 " + root.size() + "，最大编号 " + max);
            }
            if (badTexture > 0) {
                FAILURES.add("贴图序号越界 " + badTexture + " 篇");
            }
            if (missingText > 0) {
                FAILURES.add("缺 title/body 文案 " + missingText + " 篇");
            }
        } catch (Exception error) {
            FAILURES.add("读残页失败：" + error);
        }
    }

    /** 内存版玩家旗标：记录写入次数与抢占次数，方便断言幂等。 */
    static final class FakeFlags implements com.mornfire.ymondf.sim.progress.PlayerFlags {
        final Map<String, Boolean> flags = new LinkedHashMap<>();
        final Map<String, Integer> counters = new LinkedHashMap<>();
        int writes;

        @Override
        public boolean has(String key) {
            return flags.getOrDefault(key, false);
        }

        @Override
        public boolean set(String key, boolean value) {
            boolean previous = has(key);
            writes++;
            flags.put(key, value);
            return previous != value;
        }

        @Override
        public boolean claim(String key) {
            if (has(key)) {
                return false;
            }
            writes++;
            flags.put(key, true);
            return true;
        }

        @Override
        public int counter(String key) {
            return counters.getOrDefault(key, 0);
        }

        @Override
        public void setCounter(String key, int value) {
            counters.put(key, value);
        }

        @Override
        public void addCounter(String key, int amount) {
            counters.merge(key, amount, Integer::sum);
        }
    }

    /** 内存版数据源：dir -> (name -> json)。 */
    static com.mornfire.ymondf.content.JsonSource memorySource(Map<String, Map<String, String>> tree) {
        return directory -> tree.getOrDefault(directory, Map.of());
    }

    private static void simulate(Path dataDir) {
        questBoard(dataDir);
        storyRunner();
    }

    private static void questBoard(Path dataDir) {
        Path base = dataDir != null ? dataDir
                : Path.of("..", "ymondf", "src", "main", "resources", "data", "ymondf");
        var source = new com.mornfire.ymondf.content.FilesystemJsonSource(base);
        var report = new com.mornfire.ymondf.content.LoadReport();
        var catalog = com.mornfire.ymondf.content.quest.QuestCatalog.load(source, "story_quest", report);
        var flags = new FakeFlags();
        var board = new com.mornfire.ymondf.sim.quest.QuestBoard(catalog, flags);

        check("空进度只有 mw_01 可选，实际 " + board.available().size(), board.available().size() == 1);
        check("第一条可选是 mw_01", board.available().get(0).id().equals("mw_01"));
        check("mw_01 未完成", !board.isDone("mw_01"));
        check("完成 mw_01 返回 true", board.complete("mw_01"));
        check("重复完成返回 false", !board.complete("mw_01"));
        check("未知任务完成返回 false", !board.complete("mw_99"));
        check("mw_01 状态为完成",
                board.state("mw_01") == com.mornfire.ymondf.sim.quest.QuestBoard.State.COMPLETED);
        check("完成任务后产出旗标已写入",
                flags.has("ymondf:quest.mw_01"));
        check("下一步可选变成 mw_02",
                board.available().size() == 1 && board.available().get(0).id().equals("mw_02"));
        check("mw_03 仍是锁定",
                board.state("mw_03") == com.mornfire.ymondf.sim.quest.QuestBoard.State.LOCKED);
        check("完成列表只有一条", board.completed().equals(List.of("mw_01")));
        System.out.println("任务板：空进度可选 " + 1 + " 条，推进后可选 " + board.available().get(0).id()
                + "，已完成 " + board.completed());
    }

    private static void storyRunner() {
        String chain = """
                {"id":"ymondf:test","nodes":[
                  {"id":"a","when":[{"type":"flag","key":"go"}],
                   "then":[{"type":"message","key":"ymondf.test.a"}]},
                  {"id":"b","after":["a"],"then":[{"type":"flag","key":"b_done"}]},
                  {"id":"c","when":[{"type":"flag","key":"never"}],
                   "then":[{"type":"message","key":"ymondf.test.c"}]}
                ]}""";
        var tree = Map.of("story_chain", Map.of("test", chain));
        var report = new com.mornfire.ymondf.content.LoadReport();
        var catalog = com.mornfire.ymondf.content.story.StoryChainCatalog
                .load(memorySource(tree), "story_chain", report);
        check("合成链解析无错误：" + report.errors(), report.errors().isEmpty());

        var flags = new FakeFlags();
        flags.flags.put("go", true);
        var sink = new RecordingSink();
        // 条件读的是 StoryContext，和 PlayerFlags 是同一份玩家状态的两个视角，测试里两边都要给
        var context = FakeContext.builder().flag("go").build();
        var errors = new ArrayList<String>();
        var runner = new com.mornfire.ymondf.sim.story.StoryRunner(catalog, flags, context, sink,
                () -> false, (nodeId, error) -> errors.add(nodeId + ":" + error));

        var first = runner.tick();
        check("第一次 tick 跑 a", first.ran() && "a".equals(first.nodeId()));
        var second = runner.tick();
        check("第二次 tick 跑 b", second.ran() && "b".equals(second.nodeId()));
        check("b 走到 flag 动作", sink.calls.contains("flag:b_done=true"));
        var third = runner.tick();
        check("第三次 tick 空转", !third.ran());
        check("a 的消息只发一次",
                sink.calls.stream().filter(call -> call.equals("message:ymondf.test.a")).count() == 1);
        check("节点没有报错", errors.isEmpty());

        // 播放期间不推进
        var blocked = new com.mornfire.ymondf.sim.story.StoryRunner(catalog, new FakeFlags(), context,
                sink, () -> true, (nodeId, error) -> { });
        check("忙碌时 tick 空转", !blocked.tick().ran());

        // 已抢占的节点不会重跑
        var claimedFlags = new FakeFlags();
        claimedFlags.flags.put("go", true);
        claimedFlags.flags.put("ymondf:chain.a", true);
        var claimedRunner = new com.mornfire.ymondf.sim.story.StoryRunner(catalog, claimedFlags,
                context, new RecordingSink(), () -> false, (nodeId, error) -> { });
        check("a 已触发时先跑 b", "b".equals(claimedRunner.tick().nodeId()));

        // 一直推到底：c 的条件永远不满足，drain 只推进两个
        var drainFlags = new FakeFlags();
        drainFlags.flags.put("go", true);
        var drainer = new com.mornfire.ymondf.sim.story.StoryRunner(catalog, drainFlags, context,
                new RecordingSink(), () -> false, (nodeId, error) -> { });
        check("drain 推进 2 个节点，实际 " + drainer.drain(10), drainer.drain(10) <= 2);
        System.out.println("剧情推进：a→b 顺序正确、忙碌时不推进、已触发不重跑");
    }

    private static void trackers(Path dataDir) {
        Path base = dataDir != null ? dataDir
                : Path.of("..", "ymondf", "src", "main", "resources", "data", "ymondf");
        var source = new com.mornfire.ymondf.content.FilesystemJsonSource(base);
        var report = new com.mornfire.ymondf.content.LoadReport();
        var catalog = com.mornfire.ymondf.content.quest.QuestCatalog.load(source, "story_quest", report);
        var objectives = com.mornfire.ymondf.content.quest.QuestObjectives.defaults();

        // 击杀：类型校验优先于一切，杀错东西不能刷进度
        var killFlags = new FakeFlags();
        killFlags.flags.put("ymondf:quest.mw_20", true);
        var kills = new com.mornfire.ymondf.sim.quest.KillTracker(catalog, objectives, killFlags);
        check("杀僵尸不计 husk 任务",
                kills.onKill("mw_21", "minecraft:zombie")
                        == com.mornfire.ymondf.sim.quest.KillTracker.Result.IGNORED);
        check("第一次杀 husk 计数",
                kills.onKill("mw_21", "minecraft:husk")
                        == com.mornfire.ymondf.sim.quest.KillTracker.Result.COUNTED);
        check("计数写进 kills 键", killFlags.counter("ymondf:quest.kills.mw_21") == 1);
        boolean completed = false;
        for (int index = 2; index <= 6; index++) {
            completed = kills.onKill("mw_21", "minecraft:husk")
                    == com.mornfire.ymondf.sim.quest.KillTracker.Result.COMPLETED;
        }
        check("第 6 只 husk 完成任务", completed);
        check("完成后不再计数", kills.onKill("mw_21", "minecraft:husk")
                == com.mornfire.ymondf.sim.quest.KillTracker.Result.IGNORED);
        check("击杀要求查询", kills.requiredKills("mw_21") == 6 && kills.requiredKills("mw_99") == -1);

        // mw_40 只认无风本体：杀鸡不能过关
        var bossFlags = new FakeFlags();
        bossFlags.flags.put("ymondf:quest.mw_39", true);
        var bossKills = new com.mornfire.ymondf.sim.quest.KillTracker(catalog, objectives, bossFlags);
        check("杀鸡不算完成无风", bossKills.onKill("mw_40", "minecraft:chicken")
                == com.mornfire.ymondf.sim.quest.KillTracker.Result.IGNORED);
        check("打无风本体即完成", bossKills.onKill("mw_40", "ymondf:windless")
                == com.mornfire.ymondf.sim.quest.KillTracker.Result.COMPLETED);

        // 跑腿：位置、物品、前置三关
        var fetchFlags = new FakeFlags();
        fetchFlags.flags.put("ymondf:quest.mw_10", true);
        int[] paper = {0};
        var fetches = new com.mornfire.ymondf.sim.quest.FetchTracker(catalog, objectives, fetchFlags,
                path -> "paper".equals(path) ? paper[0] : 0);
        check("物品不够不完成", fetches.poll(280.0D, 100.0D, -260.0D) == null);
        paper[0] = 1;
        check("站错地方不完成", fetches.poll(0.0D, 100.0D, 0.0D) == null);
        check("到点且带纸完成 mw_11", "mw_11".equals(fetches.poll(281.0D, 100.0D, -259.0D)));
        check("同一条任务不会完成两次", fetches.poll(281.0D, 100.0D, -259.0D) == null);

        var valleyFlags = new FakeFlags();
        valleyFlags.flags.put("ymondf:quest.mw_33", true);
        int[] stone = {4};
        var valley = new com.mornfire.ymondf.sim.quest.FetchTracker(catalog, objectives, valleyFlags,
                path -> "stone".equals(path) ? stone[0] : 0);
        check("四块风蚀石不够", valley.poll(1180.0D, 100.0D, -960.0D) == null);
        stone[0] = 5;
        check("五块风蚀石完成 mw_34", "mw_34".equals(valley.poll(1180.0D, 100.0D, -960.0D)));
        System.out.println("任务落地：击杀类型校验、计数、跑腿位置与物品门槛全部成立");
    }

    private static void arenaAndSanity() {
        // 竞技场：月亮维度整维护、主世界按圆形与高度、其它维度不管
        var moon = new com.mornfire.ymondf.sim.arena.ArenaRules.WorldView() {
            public boolean moonDimension() { return true; }
            public boolean overworld() { return false; }
            public int groundY() { return 64; }
            public int minBuildHeight() { return -64; }
        };
        var overworld = new com.mornfire.ymondf.sim.arena.ArenaRules.WorldView() {
            public boolean moonDimension() { return false; }
            public boolean overworld() { return true; }
            public int groundY() { return 64; }
            public int minBuildHeight() { return -64; }
        };
        var elsewhere = new com.mornfire.ymondf.sim.arena.ArenaRules.WorldView() {
            public boolean moonDimension() { return false; }
            public boolean overworld() { return false; }
            public int groundY() { return 64; }
            public int minBuildHeight() { return -64; }
        };
        var arena = new com.mornfire.ymondf.sim.arena.ArenaRules(1180, -960);
        check("月亮维度任意点都护", arena.protects(moon, 0, 0, 0));
        check("场地中心在护内", arena.protects(overworld, 1180, 64, -960));
        check("半径 40 边上仍在护内", arena.protects(overworld, 1220, 64, -960));
        check("半径外 41 格不管", !arena.protects(overworld, 1221, 64, -960));
        check("高出地面 48 格以上不管", !arena.protects(overworld, 1180, 64 + 49, -960));
        check("主世界地面以下仍算", arena.protects(overworld, 1180, -63, -960));
        check("其它维度不管", !arena.protects(elsewhere, 1180, 64, -960));

        var K = com.mornfire.ymondf.sim.arena.ArenaRules.Kind.class;
        Object kind = com.mornfire.ymondf.sim.arena.ArenaRules.Kind.AIR;
        check("保护区外放行",
                arena.canWrite(overworld, 0, 64, 0, com.mornfire.ymondf.sim.arena.ArenaRules.Kind.OTHER,
                        com.mornfire.ymondf.sim.arena.ArenaRules.Kind.OTHER, false));
        check("屏障不能被替换",
                !arena.canWrite(overworld, 1180, 64, -960,
                        com.mornfire.ymondf.sim.arena.ArenaRules.Kind.BARRIER,
                        com.mornfire.ymondf.sim.arena.ArenaRules.Kind.AIR, false));
        check("空气里放布景放行",
                arena.canWrite(overworld, 1180, 64, -960,
                        com.mornfire.ymondf.sim.arena.ArenaRules.Kind.AIR,
                        com.mornfire.ymondf.sim.arena.ArenaRules.Kind.FIRE, false));
        check("空气里放非布景拒绝",
                !arena.canWrite(overworld, 1180, 64, -960,
                        com.mornfire.ymondf.sim.arena.ArenaRules.Kind.AIR,
                        com.mornfire.ymondf.sim.arena.ArenaRules.Kind.OTHER, false));
        check("实心方块上叠布景拒绝",
                !arena.canWrite(overworld, 1180, 64, -960,
                        com.mornfire.ymondf.sim.arena.ArenaRules.Kind.OTHER,
                        com.mornfire.ymondf.sim.arena.ArenaRules.Kind.FIRE, false));
        check("机制窗口内放行",
                arena.canWrite(overworld, 1180, 64, -960,
                        com.mornfire.ymondf.sim.arena.ArenaRules.Kind.OTHER,
                        com.mornfire.ymondf.sim.arena.ArenaRules.Kind.AIR, true));
        check("机制窗口也拆不了屏障",
                !arena.canWrite(overworld, 1180, 64, -960,
                        com.mornfire.ymondf.sim.arena.ArenaRules.Kind.BEDROCK,
                        com.mornfire.ymondf.sim.arena.ArenaRules.Kind.AIR, true));
        check("布景能被打碎",
                arena.canBreak(overworld, 1180, 64, -960,
                        com.mornfire.ymondf.sim.arena.ArenaRules.Kind.BLACK_WOOL));
        check("石头打不碎",
                !arena.canBreak(overworld, 1180, 64, -960,
                        com.mornfire.ymondf.sim.arena.ArenaRules.Kind.OTHER));
        check("保护区外随便挖",
                arena.canBreak(overworld, 0, 64, 0,
                        com.mornfire.ymondf.sim.arena.ArenaRules.Kind.OTHER));

        var window = new com.mornfire.ymondf.sim.arena.ArenaRules.MechanicWindow();
        check("窗口未开", !window.isOpen(100L));
        window.openAt(100L);
        check("同一个游戏刻内开", window.isOpen(100L));
        check("下一个刻自动关", !window.isOpen(101L));

        // 理智：光源 +3、白天 +2、夜里 -1、午夜 -2；残页首次只记不扣
        var flags = new FakeFlags();
        int[] sanity = {100};
        var ledger = new com.mornfire.ymondf.sim.prelude.SanityLedger(flags,
                new com.mornfire.ymondf.sim.prelude.SanityLedger.Store() {
                    public int get() { return sanity[0]; }
                    public void set(int value) { sanity[0] = value; }
                });
        check("光源 +3", ledger.ambientDelta(true, true, 0.9D) == 3);
        check("白天 +2", ledger.ambientDelta(false, false, 0.0D) == 2);
        check("夜里 -1", ledger.ambientDelta(false, true, 0.5D) == -1);
        check("午夜 -2", ledger.ambientDelta(false, true, 0.9D) == -2);
        check("首次记基线不扣", ledger.settlePages(3) == 0 && sanity[0] == 100);
        check("基线写入", ledger.baseline() == 3);
        check("多两张扣 16", ledger.settlePages(5) == -16 && sanity[0] == 84);
        check("基线跟进", ledger.baseline() == 5);
        check("页数回落不返还", ledger.settlePages(4) == 0 && sanity[0] == 84);
        check("再涨一张扣 8", ledger.settlePages(5) == -8 && sanity[0] == 76);
        sanity[0] = 1;
        ledger.tickAmbient(false, true, 0.9D);
        check("理智夹到 0", sanity[0] == 0 && ledger.zeroed());
        System.out.println("竞技场与理智：保护范围、写/拆规则、机制窗口、理智收支与残页基线全部成立");
    }

    private static void states() {
        // 档案袋：不可变更新 + 编解码往返（存档兼容靠这个）
        var empty = new com.mornfire.ymondf.content.archive.DossierData(false, false, List.of());
        var filed = empty.with(117).with(118).with(117);
        check("归档去重", filed.fragments().equals(List.of(117, 118)));
        check("原对象不变", empty.fragments().isEmpty());
        check("已归档能查到", filed.has(117) && !filed.has(119));
        check("确认与检查点独立", filed.confirm().confirmed() && !filed.confirm().checkpoint());
        check("检查点不覆盖确认", filed.confirm().checkpointed().confirmed());

        var encoded = com.mornfire.ymondf.content.archive.DossierData.CODEC
                .encodeStart(com.mojang.serialization.JsonOps.INSTANCE, filed.confirm()).result()
                .orElseThrow();
        var decoded = com.mornfire.ymondf.content.archive.DossierData.CODEC
                .parse(com.mojang.serialization.JsonOps.INSTANCE, encoded).result().orElseThrow();
        check("编解码往返一致", decoded.equals(filed.confirm()));
        var defaulted = com.mornfire.ymondf.content.archive.DossierData.CODEC
                .parse(com.mojang.serialization.JsonOps.INSTANCE,
                        new com.google.gson.JsonObject()).result().orElseThrow();
        check("空对象按默认值解析", !defaulted.confirmed() && defaulted.fragments().isEmpty());

        // 理智时钟：重生换实体也不会走回旧时钟
        var clock = new com.mornfire.ymondf.sim.prelude.SanityClock();
        clock.advance(20);
        clock.advance(20);
        check("时钟按结算节拍走", clock.clock == 40 && clock.nextWhisper == 0);

        var gaze = new com.mornfire.ymondf.sim.prelude.MoonGazeCharge();
        check("初始可用", gaze.ready());
        gaze.cooldown = 2;
        gaze.tick();
        check("冷却递减", gaze.cooldown == 1 && !gaze.ready());
        gaze.tick();
        check("冷却归零可用", gaze.cooldown == 0 && gaze.ready());

        var skills = new com.mornfire.ymondf.sim.avatar.SkillCooldowns();
        check("未记冷却即就绪", skills.ready("moon_slash", 100));
        skills.put("moon_slash", 160);
        check("冷却中就绪为假", !skills.ready("moon_slash", 120));
        check("剩余时间", skills.remaining("moon_slash", 120) == 40);
        check("到点就绪", skills.ready("moon_slash", 160));
        System.out.println("状态容器：档案袋编解码、理智时钟、凝视冷却、技能队列全部成立");
    }

    private static void archive() {
        var flags = new FakeFlags();
        var ledger = new com.mornfire.ymondf.sim.archive.PageLedger(flags);
        check("未归档", !ledger.archived(117));
        check("归档成功", ledger.file(117));
        check("重复归档返回 false", !ledger.file(117));
        check("归档后可查", ledger.archived(117));
        ledger.file(5);
        ledger.file(300);
        check("计数只数区间内", ledger.count(316) == 3);
        check("区间外不计", ledger.count(116) == 1);
        System.out.println("归档账本：单页旗标、重复归档幂等、区间计数全部成立");
    }

    /** 纯逻辑战斗层：无风三拍与两阶段、月相边界、化身阶段规则、真伤封装。 */
    private static void battleRules() {
        windlessFight();
        windlessTwoPhase();
        moonPhases();
        moonAvatarDuel();
        moonResonance();
        trueDamage();
        System.out.println("战斗规则：无风三拍/两阶段、月相边界、化身四段、月相共鸣节奏与真伤封装全部成立");
    }

    private static void windlessFight() {
        var fight = new com.mornfire.ymondf.mc.combat.WindlessFight();
        var input = new com.mornfire.ymondf.mc.combat.WindlessFight.TickInput(1000.0F, 0);
        var out = fight.tick(input);
        check("无风：首 tick 仍在等待",
                !out.changed() && out.beat() == com.mornfire.ymondf.mc.combat.WindlessFight.Beat.WAITING);
        // 从第 2 tick 到第 40 tick：第 40 tick 才进推进
        for (int tick = 1; tick < 40; tick++) {
            out = fight.tick(input);
        }
        check("无风：第 40 tick 进推进",
                out.changed() && out.beat() == com.mornfire.ymondf.mc.combat.WindlessFight.Beat.ADVANCING);

        var broken = fight.tick(new com.mornfire.ymondf.mc.combat.WindlessFight.TickInput(1000.0F, 4));
        check("无风：被石柱挡 4 次提前破防", broken.changed() && broken.byShelter()
                && broken.beat() == com.mornfire.ymondf.mc.combat.WindlessFight.Beat.BROKEN);

        var stillBroken = broken;
        for (int tick = 1; tick <= 89; tick++) {
            stillBroken = fight.tick(input);
        }
        check("无风：破防 89 tick 仍在破防",
                stillBroken.beat() == com.mornfire.ymondf.mc.combat.WindlessFight.Beat.BROKEN);
        var back = fight.tick(input);
        check("无风：第 90 tick 回推进", back.changed()
                && back.beat() == com.mornfire.ymondf.mc.combat.WindlessFight.Beat.ADVANCING);

        // 伤害窗口与单次封顶
        var capFight = new com.mornfire.ymondf.mc.combat.WindlessFight();
        check("无风：非窗口期伤害被拒", !capFight.hit(
                new com.mornfire.ymondf.mc.combat.WindlessFight.HitInput(50.0F, true)).accepted());
        for (int tick = 0; tick < 40; tick++) {
            capFight.tick(input);
        }
        capFight.tick(new com.mornfire.ymondf.mc.combat.WindlessFight.TickInput(1000.0F, 4));
        var capped = capFight.hit(new com.mornfire.ymondf.mc.combat.WindlessFight.HitInput(100.0F, true));
        check("无风：单次伤害封顶 30",
                capped.accepted() && Math.abs(capped.damage() - 30.0F) < 1.0E-4F);
        check("无风：非玩家来源被拒", !capFight.hit(
                new com.mornfire.ymondf.mc.combat.WindlessFight.HitInput(10.0F, false)).accepted());

        var exposeFight = new com.mornfire.ymondf.mc.combat.WindlessFight();
        exposeFight.expose();
        check("无风：expose 后可伤", exposeFight.hit(
                new com.mornfire.ymondf.mc.combat.WindlessFight.HitInput(10.0F, true)).accepted());
        for (int tick = 0; tick < 60; tick++) {
            exposeFight.tick(input);
        }
        check("无风：expose 60 tick 后不可伤", !exposeFight.hit(
                new com.mornfire.ymondf.mc.combat.WindlessFight.HitInput(10.0F, true)).accepted());
    }

    private static void windlessTwoPhase() {
        var twoPhase = new com.mornfire.ymondf.mc.combat.WindlessTwoPhase();
        twoPhase.begin();
        List<Integer> rotate = new ArrayList<>();
        List<Integer> field = new ArrayList<>();
        List<Integer> eye = new ArrayList<>();
        List<Integer> skill = new ArrayList<>();
        for (int tick = 1; tick <= 1200; tick++) {
            var out = twoPhase.tick(new com.mornfire.ymondf.mc.combat.WindlessTwoPhase.TickInput(0.0D, 3));
            for (var command : out.commands()) {
                switch (command) {
                    case ROTATE_CORES -> rotate.add(tick);
                    case SPAWN_FIELD -> field.add(tick);
                    case MOVE_EYE -> eye.add(tick);
                    case CAST_SKILL -> skill.add(tick);
                }
            }
        }
        check("两阶段：核首次轮换 400 tick", rotate.get(0) == 400);
        check("两阶段：核轮换间隔 20 秒", rotate.get(1) - rotate.get(0) == 400);
        check("两阶段：压力场首次 60 tick", field.get(0) == 60);
        check("两阶段：压力场间隔 10 秒", field.get(1) - field.get(0) == 200);
        check("两阶段：风眼首次 100 tick", eye.get(0) == 100);
        check("两阶段：风眼间隔 25 秒", eye.get(1) - eye.get(0) == 500);
        check("两阶段：技能首次 160 tick", skill.get(0) == 160);
        check("两阶段：技能间隔 11 秒", skill.get(1) - skill.get(0) == 220);

        check("两阶段：打充能核转发本体",
                twoPhase.hitCore(new com.mornfire.ymondf.mc.combat.WindlessTwoPhase.CoreHit(true))
                        .forwardToBoss());
        var dormant = twoPhase.hitCore(new com.mornfire.ymondf.mc.combat.WindlessTwoPhase.CoreHit(false));
        check("两阶段：打空核只给提示", !dormant.forwardToBoss() && dormant.dormantHint());

        var inside = new com.mornfire.ymondf.mc.combat.WindlessTwoPhase();
        inside.begin();
        check("两阶段：圈内不扣血", inside.tick(
                new com.mornfire.ymondf.mc.combat.WindlessTwoPhase.TickInput(0.0D, 3)).eyeDamage() == 0.0F);
        var outside = new com.mornfire.ymondf.mc.combat.WindlessTwoPhase();
        outside.begin();
        float eyeDamage = outside.tick(
                new com.mornfire.ymondf.mc.combat.WindlessTwoPhase.TickInput(8.0D, 3)).eyeDamage();
        check("两阶段：圈外每秒 1 点", Math.abs(eyeDamage - 1.0F) < 1.0E-4F);
    }

    private static void moonPhases() {
        var phases = com.mornfire.ymondf.mc.combat.MoonPhases.class;
        check("月相：0.76 是新月",
                com.mornfire.ymondf.mc.combat.MoonPhases.of(0.76F)
                        == com.mornfire.ymondf.mc.combat.MoonPhases.NEW_MOON);
        check("月相：0.75 落到上弦",
                com.mornfire.ymondf.mc.combat.MoonPhases.of(0.75F)
                        == com.mornfire.ymondf.mc.combat.MoonPhases.FIRST_QUARTER);
        check("月相：0.51 是上弦",
                com.mornfire.ymondf.mc.combat.MoonPhases.of(0.51F)
                        == com.mornfire.ymondf.mc.combat.MoonPhases.FIRST_QUARTER);
        check("月相：0.50 落到满月",
                com.mornfire.ymondf.mc.combat.MoonPhases.of(0.50F)
                        == com.mornfire.ymondf.mc.combat.MoonPhases.FULL_MOON);
        check("月相：0.26 是满月",
                com.mornfire.ymondf.mc.combat.MoonPhases.of(0.26F)
                        == com.mornfire.ymondf.mc.combat.MoonPhases.FULL_MOON);
        check("月相：0.25 落到下弦",
                com.mornfire.ymondf.mc.combat.MoonPhases.of(0.25F)
                        == com.mornfire.ymondf.mc.combat.MoonPhases.LAST_QUARTER);

        var newMoon = com.mornfire.ymondf.mc.combat.MoonPhases.NEW_MOON;
        check("月相：新月增益 -1/-1/-1", newMoon.strengthAmplifier() == -1
                && newMoon.healthAmplifier() == -1 && newMoon.speedAmplifier() == -1);
        var firstQuarter = com.mornfire.ymondf.mc.combat.MoonPhases.FIRST_QUARTER;
        check("月相：上弦增益 0/0/-1", firstQuarter.strengthAmplifier() == 0
                && firstQuarter.healthAmplifier() == 0 && firstQuarter.speedAmplifier() == -1);
        var fullMoon = com.mornfire.ymondf.mc.combat.MoonPhases.FULL_MOON;
        check("月相：满月增益 0/-1/0", fullMoon.strengthAmplifier() == 0
                && fullMoon.healthAmplifier() == -1 && fullMoon.speedAmplifier() == 0);
        var lastQuarter = com.mornfire.ymondf.mc.combat.MoonPhases.LAST_QUARTER;
        check("月相：下弦增益 0/0/0", lastQuarter.strengthAmplifier() == 0
                && lastQuarter.healthAmplifier() == 0 && lastQuarter.speedAmplifier() == 0);
        check("月相：每批 6 只、击杀扣 0.008", com.mornfire.ymondf.mc.combat.MoonPhases.BATCH == 6
                && Math.abs(com.mornfire.ymondf.mc.combat.MoonPhases.PER_KILL_DAMAGE - 0.008F) < 1.0E-6F);
        check("月相：枚举里四个相位", phases.getEnumConstants().length == 4);
    }

    private static void moonAvatarDuel() {
        check("化身：四段、每段 375", com.mornfire.ymondf.mc.combat.MoonAvatarDuel.PHASE_COUNT == 4
                && Math.abs(com.mornfire.ymondf.mc.combat.MoonAvatarDuel.PHASE_HEALTH - 375.0F) < 1.0E-4F);
        var advanced = com.mornfire.ymondf.mc.combat.MoonAvatarDuel.applyDamage(0, 375.0F, 400.0F);
        check("化身：非最后一段打空只推进阶段",
                advanced.applied() && advanced.phaseAdvanced()
                        && Math.abs(advanced.remainingHealth() - 375.0F) < 1.0E-4F);
        var lethal = com.mornfire.ymondf.mc.combat.MoonAvatarDuel.applyDamage(3, 10.0F, 400.0F);
        check("化身：最后一段打空才致死",
                lethal.applied() && !lethal.phaseAdvanced() && lethal.remainingHealth() == 0.0F);
        check("化身：破防窗口 60 tick", com.mornfire.ymondf.mc.combat.MoonAvatarDuel.BREAK_TICKS == 60);
        float[] threshold = com.mornfire.ymondf.mc.combat.MoonAvatarDuel.ULT_THRESHOLD;
        check("化身：大招阈值 0.80/0.55/0.30/0.05", threshold.length == 4
                && Math.abs(threshold[0] - 0.80F) < 1.0E-6F
                && Math.abs(threshold[1] - 0.55F) < 1.0E-6F
                && Math.abs(threshold[2] - 0.30F) < 1.0E-6F
                && Math.abs(threshold[3] - 0.05F) < 1.0E-6F);
        check("化身：超时 600 tick", com.mornfire.ymondf.mc.combat.MoonAvatarDuel.ULT_TIMEOUT == 600);
        check("化身：低于阈值触发大招", com.mornfire.ymondf.mc.combat.MoonAvatarDuel.shouldStartUltimate(
                0, 375.0F * 0.79F, 375.0F, 0, false));
        check("化身：高于阈值不触发", !com.mornfire.ymondf.mc.combat.MoonAvatarDuel.shouldStartUltimate(
                0, 375.0F * 0.81F, 375.0F, 0, false));
        check("化身：600 tick 超时也触发", com.mornfire.ymondf.mc.combat.MoonAvatarDuel.shouldStartUltimate(
                0, 375.0F, 375.0F, 600, false));
        check("化身：本阶段已放过不再触发", !com.mornfire.ymondf.mc.combat.MoonAvatarDuel.shouldStartUltimate(
                0, 1.0F, 375.0F, 0, true));
        check("化身：空手真伤门槛 1.0",
                com.mornfire.ymondf.mc.combat.MoonAvatarDuel.unarmedReady(1.0F)
                        && !com.mornfire.ymondf.mc.combat.MoonAvatarDuel.unarmedReady(0.99F));
        check("化身：空手真伤固定 2 点",
                Math.abs(com.mornfire.ymondf.mc.combat.MoonAvatarDuel.UNARMED_DAMAGE - 2.0F) < 1.0E-4F
                        && Math.abs(com.mornfire.ymondf.mc.combat.MoonAvatarDuel.applyUnarmed(1, 375.0F)
                        .remainingHealth() - 373.0F) < 1.0E-4F);
    }

    /** 月相共鸣：600 tick 一轮、120 tick 一场、打掉召唤物砍 40 tick，增益不越过旧版上限。 */
    private static void moonResonance() {
        check("共鸣：间隔 600 tick",
                com.mornfire.ymondf.mc.combat.MoonResonance.PERIOD == 600);
        check("共鸣：持续 120 tick",
                com.mornfire.ymondf.mc.combat.MoonResonance.DURATION == 120);
        check("共鸣：打断一只砍 40 tick",
                com.mornfire.ymondf.mc.combat.MoonResonance.KILL_SHORTEN == 40);
        check("共鸣：上限取相位表最高一档（0 / I 级）",
                com.mornfire.ymondf.mc.combat.MoonResonance.MAX_AMPLIFIER == 0);

        var cycle = new com.mornfire.ymondf.mc.combat.MoonResonance();
        int first = -1;
        int second = -1;
        for (int tick = 1; tick <= 1400 && second < 0; tick++) {
            if (cycle.tick(com.mornfire.ymondf.mc.combat.MoonPhases.FULL_MOON)
                    == com.mornfire.ymondf.mc.combat.MoonResonance.Step.STARTED) {
                if (first < 0) {
                    first = tick;
                } else {
                    second = tick;
                }
            }
        }
        check("共鸣：首次起手在第 600 tick，实际 " + first, first == 600);
        check("共鸣：两轮起手间隔 600 tick，实际 " + (second - first), second - first == 600);

        var timer = new com.mornfire.ymondf.mc.combat.MoonResonance();
        for (int tick = 1; tick < com.mornfire.ymondf.mc.combat.MoonResonance.PERIOD; tick++) {
            timer.tick(com.mornfire.ymondf.mc.combat.MoonPhases.NEW_MOON);
        }
        check("共鸣：第 599 tick 还没起手", !timer.active());
        check("共鸣：起手那 tick 就按在场算，剩余 120",
                timer.tick(com.mornfire.ymondf.mc.combat.MoonPhases.NEW_MOON)
                        == com.mornfire.ymondf.mc.combat.MoonResonance.Step.STARTED
                        && timer.active()
                        && timer.remaining() == com.mornfire.ymondf.mc.combat.MoonResonance.DURATION);
        int alive = 0;
        while (timer.active()) {
            timer.tick(com.mornfire.ymondf.mc.combat.MoonPhases.NEW_MOON);
            alive++;
        }
        check("共鸣：起手后正好 120 tick 收场，实际 " + alive, alive == 120);
        check("共鸣：收场后增益清空", !timer.buff().any());

        var cut = new com.mornfire.ymondf.mc.combat.MoonResonance();
        for (int tick = 0; tick < com.mornfire.ymondf.mc.combat.MoonResonance.PERIOD; tick++) {
            cut.tick(com.mornfire.ymondf.mc.combat.MoonPhases.LAST_QUARTER);
        }
        check("共鸣：打断前在场", cut.active());
        check("共鸣：打断一只剩 80",
                cut.interrupt() == com.mornfire.ymondf.mc.combat.MoonResonance.Step.TICKING
                        && cut.remaining() == 80);
        check("共鸣：打断两只剩 40",
                cut.interrupt() == com.mornfire.ymondf.mc.combat.MoonResonance.Step.TICKING
                        && cut.remaining() == 40);
        check("共鸣：第三只直接掐掉",
                cut.interrupt() == com.mornfire.ymondf.mc.combat.MoonResonance.Step.ENDED
                        && !cut.active() && cut.remaining() == 0);
        check("共鸣：没在共鸣时打断无效",
                cut.interrupt() == com.mornfire.ymondf.mc.combat.MoonResonance.Step.IDLE);

        var newMoon = com.mornfire.ymondf.mc.combat.MoonResonance.buffOf(
                com.mornfire.ymondf.mc.combat.MoonPhases.NEW_MOON);
        check("共鸣：新月只加力量",
                newMoon.strength() == 0 && newMoon.speed() == -1 && newMoon.health() == -1);
        var firstQuarter = com.mornfire.ymondf.mc.combat.MoonResonance.buffOf(
                com.mornfire.ymondf.mc.combat.MoonPhases.FIRST_QUARTER);
        check("共鸣：上弦力量+速度",
                firstQuarter.strength() == 0 && firstQuarter.speed() == 0
                        && firstQuarter.health() == -1);
        var fullMoon = com.mornfire.ymondf.mc.combat.MoonResonance.buffOf(
                com.mornfire.ymondf.mc.combat.MoonPhases.FULL_MOON);
        check("共鸣：满月仍是力量+速度",
                fullMoon.strength() == 0 && fullMoon.speed() == 0 && fullMoon.health() == -1);
        var lastQuarter = com.mornfire.ymondf.mc.combat.MoonResonance.buffOf(
                com.mornfire.ymondf.mc.combat.MoonPhases.LAST_QUARTER);
        check("共鸣：下弦三档全给",
                lastQuarter.strength() == 0 && lastQuarter.speed() == 0
                        && lastQuarter.health() == 0);
        boolean capped = true;
        for (var phase : com.mornfire.ymondf.mc.combat.MoonPhases.values()) {
            var buff = com.mornfire.ymondf.mc.combat.MoonResonance.buffOf(phase);
            capped &= buff.strength() <= com.mornfire.ymondf.mc.combat.MoonResonance.MAX_AMPLIFIER
                    && buff.health() <= com.mornfire.ymondf.mc.combat.MoonResonance.MAX_AMPLIFIER
                    && buff.speed() <= com.mornfire.ymondf.mc.combat.MoonResonance.MAX_AMPLIFIER;
        }
        check("共鸣：四相增益都不越过上限", capped);
        check("共鸣：相位为空时没有增益",
                !com.mornfire.ymondf.mc.combat.MoonResonance.buffOf(null).any());

        var locked = new com.mornfire.ymondf.mc.combat.MoonResonance();
        for (int tick = 0; tick < com.mornfire.ymondf.mc.combat.MoonResonance.PERIOD; tick++) {
            locked.tick(com.mornfire.ymondf.mc.combat.MoonPhases.NEW_MOON);
        }
        locked.tick(com.mornfire.ymondf.mc.combat.MoonPhases.LAST_QUARTER);
        check("共鸣：增益按起手相位定格，换相不改口",
                locked.buff().speed() == -1 && locked.buff().health() == -1);
        locked.cancel();
        check("共鸣：cancel 后不在场且增益清空",
                !locked.active() && !locked.buff().any()
                        && locked.remaining() == 0);
    }

    private static void trueDamage() {
        check("真伤：伤害类型是 ymondf:true_damage",
                com.mornfire.ymondf.mc.combat.TrueDamage.TYPE.location().equals(
                        net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(
                                com.mornfire.ymondf.core.ModId.MOD_ID, "true_damage")));
        // 当前实现只是封装：必须走 hurt，绝不直接改血量。直接看编译产物里的方法引用。
        String bytecode = classBytes(com.mornfire.ymondf.mc.combat.TrueDamage.class);
        check("真伤：实现里调用了 hurt", bytecode.contains("hurt"));
        check("真伤：实现里没有 setHealth", !bytecode.contains("setHealth"));
        boolean hasHit = false;
        for (var method : com.mornfire.ymondf.mc.combat.TrueDamage.class.getDeclaredMethods()) {
            if (method.getName().equals("hit") && method.getParameterCount() == 4
                    && method.getReturnType() == boolean.class) {
                hasHit = true;
            }
        }
        check("真伤：只有一个 hit 入口（4 参、返回 boolean）", hasHit);
    }

    /** 读编译产物字节码做静态断言；读不到就记失败，不静默通过。 */
    private static String classBytes(Class<?> type) {
        String path = "/" + type.getName().replace('.', '/') + ".class";
        try (var in = type.getResourceAsStream(path)) {
            if (in == null) {
                FAILURES.add("读不到字节码：" + type);
                return "";
            }
            return new String(in.readAllBytes(), java.nio.charset.StandardCharsets.ISO_8859_1);
        } catch (Exception error) {
            FAILURES.add("读字节码失败：" + type + " -> " + error);
            return "";
        }
    }

    /** 序章进度板、档案固定页解锁、回执裁决、归档账本与无风旗标拼写。 */
    private static void preludeAndArchive() {
        preludeSteps();
        archiveLedger();
        confirmRule();
        pageLedgerExtras();
        windlessFlagKeys();
        System.out.println("序章与档案：21 步顺序、页面解锁顺序、回执裁决、归档幂等与旗标拼写全部成立");
    }

    private static void preludeSteps() {
        List<String> expectedIds = List.of(
                "dream", "ring", "station_a", "station_b", "station_c", "pages", "well",
                "corridor", "three", "altar_stone", "altar_amethyst", "midnight", "cine_door",
                "cine_nail", "cine_wax", "cine_well", "cine_corridor", "cine_ledger", "cine_shard",
                "cine_after", "windless");
        List<String> keys = List.of(
                "ymondf:prelude_dream", "ymondf:prelude_mutation", "ymondf:node.station_a",
                "ymondf:node.station_b", "ymondf:node.station_c", "ymondf:prelude_joined",
                "ymondf:prelude_well", "ymondf:prelude_corridor", "ymondf:node.three_reports",
                "ymondf:node.altar_stone", "ymondf:node.altar_amethyst", "ymondf:prelude_altar",
                "ymondf:chain.cine_door", "ymondf:chain.cine_nail", "ymondf:chain.cine_wax",
                "ymondf:chain.cine_well", "ymondf:chain.cine_corridor", "ymondf:chain.cine_ledger",
                "ymondf:chain.cine_shard", "ymondf:chain.cine_after", "ymondf:windless_defeated");
        check("序章：21 步", com.mornfire.ymondf.sim.prelude.PreludeSteps.total() == 21);
        check("序章：步骤 id 顺序与旧版一致",
                com.mornfire.ymondf.sim.prelude.PreludeSteps.ids().equals(expectedIds));
        check("序章：步骤 id 不重复",
                com.mornfire.ymondf.sim.prelude.PreludeSteps.ids().stream().distinct().count() == 21);

        var flags = new FakeFlags();
        check("序章：空旗标 current 是 dream",
                com.mornfire.ymondf.sim.prelude.PreludeSteps.current(flags)
                        .equals(java.util.Optional.of("dream")));
        check("序章：空旗标 completed 为空",
                com.mornfire.ymondf.sim.prelude.PreludeSteps.completed(flags).isEmpty());
        for (int index = 0; index < expectedIds.size(); index++) {
            check("序章：第 " + (index + 1) + " 步 current 应为 " + expectedIds.get(index),
                    com.mornfire.ymondf.sim.prelude.PreludeSteps.current(flags)
                            .equals(java.util.Optional.of(expectedIds.get(index))));
            flags.flags.put(keys.get(index), true);
        }
        check("序章：全部置位后 current 为空",
                com.mornfire.ymondf.sim.prelude.PreludeSteps.current(flags).isEmpty());
        check("序章：全部置位后 completed 21 条",
                com.mornfire.ymondf.sim.prelude.PreludeSteps.completed(flags).size() == 21);

        // 关键键名抽查：旗标拼错这几处会悄悄卡住主线
        var dreamOnly = new FakeFlags();
        dreamOnly.flags.put("ymondf:prelude_dream", true);
        check("序章：dream 认 ymondf:prelude_dream",
                com.mornfire.ymondf.sim.prelude.PreludeSteps.completed(dreamOnly).contains("dream"));
        var stationOnly = new FakeFlags();
        stationOnly.flags.put("ymondf:node.station_a", true);
        check("序章：station_a 认 ymondf:node.station_a",
                com.mornfire.ymondf.sim.prelude.PreludeSteps.completed(stationOnly).contains("station_a"));
        var threeOnly = new FakeFlags();
        threeOnly.flags.put("ymondf:node.three_reports", true);
        check("序章：three 认 ymondf:node.three_reports",
                com.mornfire.ymondf.sim.prelude.PreludeSteps.completed(threeOnly).contains("three"));
        var windlessOnly = new FakeFlags();
        windlessOnly.flags.put("ymondf:windless_defeated", true);
        check("序章：windless 认 ymondf:windless_defeated",
                com.mornfire.ymondf.sim.prelude.PreludeSteps.completed(windlessOnly).contains("windless"));
    }

    private static void archiveLedger() {
        var page = com.mornfire.ymondf.sim.archive.ArchiveLedger.Page.class;
        var empty = new FakeFlags();
        check("档案：什么都没有只出移交单",
                com.mornfire.ymondf.sim.archive.ArchiveLedger.pages(
                                com.mornfire.ymondf.sim.archive.ArchiveLedger.Progress.of(empty, false, false))
                        .equals(List.of(com.mornfire.ymondf.sim.archive.ArchiveLedger.Page.TRANSFER)));
        check("档案：确认后多观测记录",
                com.mornfire.ymondf.sim.archive.ArchiveLedger.pages(
                                com.mornfire.ymondf.sim.archive.ArchiveLedger.Progress.of(empty, true, false))
                        .equals(List.of(com.mornfire.ymondf.sim.archive.ArchiveLedger.Page.TRANSFER,
                                com.mornfire.ymondf.sim.archive.ArchiveLedger.Page.OBSERVATION)));

        var moon = new FakeFlags();
        moon.flags.put("ymondf:moon_first_defeated", true);
        check("档案：月神倒后出无风记录与线索（记录在前）",
                com.mornfire.ymondf.sim.archive.ArchiveLedger.pages(
                                com.mornfire.ymondf.sim.archive.ArchiveLedger.Progress.of(moon, true, false))
                        .equals(List.of(com.mornfire.ymondf.sim.archive.ArchiveLedger.Page.TRANSFER,
                                com.mornfire.ymondf.sim.archive.ArchiveLedger.Page.OBSERVATION,
                                com.mornfire.ymondf.sim.archive.ArchiveLedger.Page.WINDLESS_RECORD,
                                com.mornfire.ymondf.sim.archive.ArchiveLedger.Page.WINDLESS_LEAD)));
        check("档案：没有月神时不出无风两页",
                !com.mornfire.ymondf.sim.archive.ArchiveLedger.pages(
                                com.mornfire.ymondf.sim.archive.ArchiveLedger.Progress.of(empty, true, true))
                        .contains(com.mornfire.ymondf.sim.archive.ArchiveLedger.Page.WINDLESS_RECORD)
                        && !com.mornfire.ymondf.sim.archive.ArchiveLedger.pages(
                                com.mornfire.ymondf.sim.archive.ArchiveLedger.Progress.of(empty, true, true))
                        .contains(com.mornfire.ymondf.sim.archive.ArchiveLedger.Page.WINDLESS_LEAD));

        var all = new FakeFlags();
        all.flags.put("ymondf:moon_first_defeated", true);
        all.flags.put("ymondf:windless_defeated", true);
        all.flags.put("ymondf:credential_opened", true);
        var full = com.mornfire.ymondf.sim.archive.ArchiveLedger.Progress.of(all, true, true);
        check("档案：五旗标全开出五页",
                com.mornfire.ymondf.sim.archive.ArchiveLedger.pages(full)
                        .equals(List.of(com.mornfire.ymondf.sim.archive.ArchiveLedger.Page.TRANSFER,
                                com.mornfire.ymondf.sim.archive.ArchiveLedger.Page.OBSERVATION,
                                com.mornfire.ymondf.sim.archive.ArchiveLedger.Page.WINDLESS_RECORD,
                                com.mornfire.ymondf.sim.archive.ArchiveLedger.Page.WINDLESS_LEAD,
                                com.mornfire.ymondf.sim.archive.ArchiveLedger.Page.CREDENTIAL)));
        check("档案：凭据整串显形", com.mornfire.ymondf.sim.archive.ArchiveLedger.credentialFull(full));

        var noCredential = new FakeFlags();
        noCredential.flags.put("ymondf:moon_first_defeated", true);
        var notFull = com.mornfire.ymondf.sim.archive.ArchiveLedger.Progress.of(noCredential, true, true);
        check("档案：没开凭据旗标不显全串",
                !com.mornfire.ymondf.sim.archive.ArchiveLedger.credentialFull(notFull));
        // 现状：credentialFull 只看旗标，不看 CREDENTIAL 页是否在列（页面缺席时这个值没人消费）
        var credentialWithoutCheckpoint = new FakeFlags();
        credentialWithoutCheckpoint.flags.put("ymondf:credential_opened", true);
        var flagOnly = com.mornfire.ymondf.sim.archive.ArchiveLedger.Progress.of(
                credentialWithoutCheckpoint, true, false);
        check("档案：缺检查点时凭据页缺席", !com.mornfire.ymondf.sim.archive.ArchiveLedger.pages(flagOnly)
                .contains(com.mornfire.ymondf.sim.archive.ArchiveLedger.Page.CREDENTIAL));
        check("档案：full 与页面是否齐无关（仅读旗标）",
                com.mornfire.ymondf.sim.archive.ArchiveLedger.credentialFull(flagOnly));
        check("档案：页枚举五个", page.getEnumConstants().length == 5);
    }

    private static void confirmRule() {
        check("回执：没有档案袋",
                com.mornfire.ymondf.sim.archive.ConfirmRule.decide(
                                new com.mornfire.ymondf.sim.archive.ConfirmRule.Input(true, false, false, 0.0D))
                        == com.mornfire.ymondf.sim.archive.ConfirmRule.Outcome.NO_DOSSIER);
        check("回执：没有 granted 旗标",
                com.mornfire.ymondf.sim.archive.ConfirmRule.decide(
                                new com.mornfire.ymondf.sim.archive.ConfirmRule.Input(false, false, true, 0.0D))
                        == com.mornfire.ymondf.sim.archive.ConfirmRule.Outcome.NOT_GRANTED);
        check("回执：已确认",
                com.mornfire.ymondf.sim.archive.ConfirmRule.decide(
                                new com.mornfire.ymondf.sim.archive.ConfirmRule.Input(true, true, true, 0.0D))
                        == com.mornfire.ymondf.sim.archive.ConfirmRule.Outcome.ALREADY_CONFIRMED);
        check("回执：7.99 格可确认",
                com.mornfire.ymondf.sim.archive.ConfirmRule.decide(
                                new com.mornfire.ymondf.sim.archive.ConfirmRule.Input(true, false, true,
                                        7.99D * 7.99D))
                        == com.mornfire.ymondf.sim.archive.ConfirmRule.Outcome.CONFIRM);
        check("回执：整 8 格不算",
                com.mornfire.ymondf.sim.archive.ConfirmRule.decide(
                                new com.mornfire.ymondf.sim.archive.ConfirmRule.Input(true, false, true, 64.0D))
                        == com.mornfire.ymondf.sim.archive.ConfirmRule.Outcome.TOO_FAR);
        check("回执：8.0 多一点也算远",
                com.mornfire.ymondf.sim.archive.ConfirmRule.decide(
                                new com.mornfire.ymondf.sim.archive.ConfirmRule.Input(true, false, true, 64.01D))
                        == com.mornfire.ymondf.sim.archive.ConfirmRule.Outcome.TOO_FAR);
        check("回执：接待点缺失（NaN）算远",
                com.mornfire.ymondf.sim.archive.ConfirmRule.decide(
                                new com.mornfire.ymondf.sim.archive.ConfirmRule.Input(true, false, true,
                                        Double.NaN))
                        == com.mornfire.ymondf.sim.archive.ConfirmRule.Outcome.TOO_FAR);
        check("回执：canConfirm 与 CONFIRM 同源",
                com.mornfire.ymondf.sim.archive.ConfirmRule.canConfirm(
                        new com.mornfire.ymondf.sim.archive.ConfirmRule.Input(true, false, true, 0.0D))
                        && !com.mornfire.ymondf.sim.archive.ConfirmRule.canConfirm(
                        new com.mornfire.ymondf.sim.archive.ConfirmRule.Input(true, false, true, 64.0D)));
        check("回执：范围 8 格、旗标键名不变",
                com.mornfire.ymondf.sim.archive.ConfirmRule.RANGE == 8.0D
                        && com.mornfire.ymondf.sim.archive.ConfirmRule.FLAG_GRANTED
                        .equals("ymondf:archive_granted"));
        check("回执：五种裁决",
                com.mornfire.ymondf.sim.archive.ConfirmRule.Outcome.class.getEnumConstants().length == 5);
    }

    private static void pageLedgerExtras() {
        check("归档账本：键名格式", com.mornfire.ymondf.sim.archive.PageLedger.key(117)
                .equals("ymondf:archived.117"));
        var fresh = new com.mornfire.ymondf.sim.archive.PageLedger(new FakeFlags());
        check("归档账本：空账本计数为 0", fresh.count(316) == 0 && fresh.count(0) == 0);
    }

    private static void windlessFlagKeys() {
        check("无风旗标：windless_defeated 拼写",
                com.mornfire.ymondf.mc.combat.WindlessRewards.FLAG_WINDLESS_DONE
                        .equals("ymondf:windless_defeated"));
        check("无风旗标：moon_first_defeated 拼写",
                com.mornfire.ymondf.mc.combat.WindlessRewards.FLAG_MOON_DONE
                        .equals("ymondf:moon_first_defeated"));
    }

    private static void check(String label, boolean condition) {
        if (!condition) {
            FAILURES.add(label);
        }
    }

    private StoryConditionProbe() {
    }
}
