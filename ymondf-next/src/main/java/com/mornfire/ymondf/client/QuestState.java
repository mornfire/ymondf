package com.mornfire.ymondf.client;

import com.mornfire.ymondf.core.ModId;
import com.mornfire.ymondf.mc.net.QuestSyncPayload;
import java.util.ArrayList;
import java.util.List;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;

@EventBusSubscriber(modid = ModId.MOD_ID, value = Dist.CLIENT)
public final class QuestState {
    private static int stage;
    private static int total;
    private static String objective = "";
    private static boolean mwChapter;
    private static List<String> done = List.of();
    private static List<String> steps = List.of();

    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        clear();
    }

    public static void update(QuestSyncPayload payload) {
        update(payload.stage(), payload.total(), payload.objective(), payload.mwChapter(),
                payload.done(), payload.steps());
    }

    public static void update(int nextStage, int nextTotal, String nextObjective,
                              boolean nextMwChapter, List<String> nextDone,
                              List<String> nextSteps) {
        if (nextTotal < 0 || nextStage < 0 || nextStage > nextTotal) {
            return;
        }
        List<String> safeDone = nextDone == null ? List.of() : List.copyOf(nextDone);
        List<String> safeSteps = nextSteps == null ? List.of() : List.copyOf(nextSteps);
        if (safeSteps.size() != nextTotal || safeDone.size() > nextTotal) {
            return;
        }
        for (String id : safeDone) {
            if (!safeSteps.contains(id)) {
                return;
            }
        }
        stage = nextStage;
        total = nextTotal;
        objective = nextObjective == null ? "" : nextObjective;
        mwChapter = nextMwChapter;
        done = safeDone;
        steps = safeSteps;
    }

    public static boolean active() {
        return total > 0;
    }

    public static int stage() {
        return stage;
    }

    public static int total() {
        return total;
    }

    public static String objective() {
        return objective;
    }

    public static boolean mwChapter() {
        return mwChapter;
    }

    public static List<String> steps() {
        return steps;
    }

    public static boolean isDone(String stepId) {
        return done.contains(stepId);
    }

    public static String titleKey(String stepId) {
        return mwChapter ? "ymondf.quest." + stepId + ".title" : "ymondf.quest.step." + stepId;
    }

    public static String objectiveKey(String stepId) {
        return mwChapter ? "ymondf.quest." + stepId + ".objective" : "ymondf.quest.step." + stepId;
    }

    public static void clear() {
        stage = 0;
        total = 0;
        objective = "";
        mwChapter = false;
        done = List.of();
        steps = List.of();
    }

    private QuestState() {
    }
}
