package com.mornfire.ymondf.sim.story;

import com.mornfire.ymondf.content.story.ActionSink;
import com.mornfire.ymondf.content.story.StoryChainCatalog;
import com.mornfire.ymondf.content.story.StoryCondition;
import com.mornfire.ymondf.content.story.StoryContext;
import com.mornfire.ymondf.content.story.StoryNode;
import com.mornfire.ymondf.sim.progress.PlayerFlags;
import com.mornfire.ymondf.sim.progress.ProgressKeys;
import java.util.Collection;
import java.util.List;
import java.util.function.BooleanSupplier;

public final class StoryRunner {
    public record Outcome(String nodeId, boolean ran) {
        static final Outcome IDLE = new Outcome(null, false);
    }

    private final StoryChainCatalog catalog;
    private final PlayerFlags flags;
    private final StoryContext context;
    private final ActionSink sink;
    private final BooleanSupplier busy;
    private final ErrorListener errors;

    public interface ErrorListener {
        void nodeFailed(String nodeId, Throwable error);
    }

    public StoryRunner(StoryChainCatalog catalog, PlayerFlags flags, StoryContext context,
                       ActionSink sink, BooleanSupplier busy, ErrorListener errors) {
        this.catalog = catalog;
        this.flags = flags;
        this.context = context;
        this.sink = sink;
        this.busy = busy;
        this.errors = errors;
    }

    public Outcome tick() {
        if (busy.getAsBoolean()) {
            return Outcome.IDLE;
        }
        Collection<StoryNode> nodes = catalog.nodes().values();
        for (StoryNode node : nodes) {
            if (isDone(node)) {
                continue;
            }
            if (!dependenciesMet(node)) {
                continue;
            }
            if (!canRun(node)) {
                continue;
            }
            if (!flags.claim(ProgressKeys.chainDone(node.id()))) {
                continue;
            }
            try {
                node.run(context, sink);
            } catch (RuntimeException error) {
                errors.nodeFailed(node.id(), error);
            }
            return new Outcome(node.id(), true);
        }
        return Outcome.IDLE;
    }

    public int drain(int limit) {
        int ran = 0;
        while (ran < limit) {
            Outcome outcome = tick();
            if (!outcome.ran()) {
                break;
            }
            ran++;
        }
        return ran;
    }

    public boolean isDone(StoryNode node) {
        return flags.has(ProgressKeys.chainDone(node.id()));
    }

    public boolean dependenciesMet(StoryNode node) {
        for (String dependency : node.after()) {
            if (!flags.has(ProgressKeys.chainDone(dependency))) {
                return false;
            }
        }
        return true;
    }

    public boolean canRun(StoryNode node) {
        for (StoryCondition condition : node.when()) {
            if (!condition.test(context)) {
                return false;
            }
        }
        return true;
    }

    public List<String> waiting() {
        return catalog.nodes().values().stream()
                .filter(node -> !isDone(node) && dependenciesMet(node) && canRun(node))
                .map(StoryNode::id)
                .toList();
    }
}
