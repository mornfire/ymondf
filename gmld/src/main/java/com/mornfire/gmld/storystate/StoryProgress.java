package com.mornfire.gmld.storystate;

import com.mornfire.gmld.Gmld;
import com.mornfire.gmld.storystate.event.StoryFlagChangedEvent;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.attachment.AttachmentSyncHandler;
import net.neoforged.neoforge.attachment.IAttachmentHolder;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.INBTSerializable;
import org.jetbrains.annotations.Nullable;

public final class StoryProgress implements INBTSerializable<CompoundTag> {
    private static final String FLAGS_KEY = "flags";
    private static final String COUNTERS_KEY = "counters";
    private static final String QUESTS_KEY = "quests";
    private static final String ACTIVE_KEY = "active_quests";
    private static final String FAILED_KEY = "failed_quests";
    private static final String STRINGS_KEY = "strings";
    private static final String DIALOGUE_KEY = "dialogue";
    private static final String DIALOGUE_NODE_KEY = "dialogue_node";

    public static final AttachmentSyncHandler<StoryProgress> SYNC_HANDLER = new AttachmentSyncHandler<>() {
        @Override
        public boolean sendToPlayer(IAttachmentHolder holder, ServerPlayer to) {
            return holder == to;
        }

        @Override
        public void write(RegistryFriendlyByteBuf buf, StoryProgress attachment, boolean initialSync) {
            ByteBufCodecs.COMPOUND_TAG.encode(buf, attachment.toTag());
        }

        @Override
        public StoryProgress read(IAttachmentHolder holder, RegistryFriendlyByteBuf buf,
                @Nullable StoryProgress previousValue) {
            CompoundTag tag = ByteBufCodecs.COMPOUND_TAG.decode(buf);
            Player owner = holder instanceof Player player ? player : null;
            return tag == null ? new StoryProgress(owner) : fromTag(owner, tag);
        }
    };

    @Nullable
    private final Player owner;
    private final Set<String> flags = new HashSet<>();
    private final Map<String, Integer> counters = new HashMap<>();
    private final Set<ResourceLocation> completedQuests = new HashSet<>();
    private final Set<ResourceLocation> activeQuests = new HashSet<>();
    private final Set<ResourceLocation> failedQuests = new HashSet<>();
    private final Map<String, String> strings = new HashMap<>();
    @Nullable
    private ResourceLocation dialogue;
    private String dialogueNode = "";

    public StoryProgress(@Nullable Player owner) {
        this.owner = owner;
    }

    public static StoryProgress of(Player player) {
        return player.getData(Gmld.STORY_PROGRESS);
    }

    public static StoryProgress fromTag(@Nullable Player owner, CompoundTag tag) {
        StoryProgress progress = new StoryProgress(owner);
        progress.readFrom(tag);
        return progress;
    }

    public void copyFrom(StoryProgress other) {
        readFrom(other.toTag());
    }

    public boolean isEmpty() {
        return flags.isEmpty() && counters.isEmpty()
                && completedQuests.isEmpty() && activeQuests.isEmpty() && failedQuests.isEmpty()
                && strings.isEmpty() && dialogue == null && dialogueNode.isEmpty();
    }

    public boolean hasFlag(String flag) {
        return flags.contains(flag);
    }

    public boolean getFlag(String flag) {
        return flags.contains(flag);
    }

    public boolean setFlag(String flag) {
        return setFlag(flag, true);
    }

    public boolean setFlag(String flag, boolean value) {
        boolean changed = value ? flags.add(flag) : flags.remove(flag);
        if (changed) {
            afterChange();
            if (owner != null) {
                NeoForge.EVENT_BUS.post(StoryFlagChangedEvent.player(owner, flag, !value, value));
            }
        }
        return changed;
    }

    public int getCounter(String key) {
        return counters.getOrDefault(key, 0);
    }

    public int setCounter(String key, int value) {
        int previous = getCounter(key);
        if (previous != value) {
            counters.put(key, value);
            afterChange();
        }
        return previous;
    }

    public int addCounter(String key, int delta) {
        int updated = getCounter(key) + delta;
        if (delta != 0) {
            counters.put(key, updated);
            afterChange();
        }
        return updated;
    }

    public Set<String> getCounterKeys() {
        return Collections.unmodifiableSet(counters.keySet());
    }

    public boolean isQuestCompleted(ResourceLocation quest) {
        return completedQuests.contains(quest);
    }

    public boolean completeQuest(ResourceLocation quest) {
        boolean changed = completedQuests.add(quest);
        if (changed) {
            afterChange();
        }
        return changed;
    }

    public boolean revokeQuest(ResourceLocation quest) {
        boolean changed = completedQuests.remove(quest);
        if (changed) {
            afterChange();
        }
        return changed;
    }

    public boolean isQuestActive(ResourceLocation quest) {
        return activeQuests.contains(quest);
    }

    public boolean activateQuest(ResourceLocation quest) {
        boolean changed = activeQuests.add(quest);
        if (changed) {
            afterChange();
        }
        return changed;
    }

    public boolean deactivateQuest(ResourceLocation quest) {
        boolean changed = activeQuests.remove(quest);
        if (changed) {
            afterChange();
        }
        return changed;
    }

    public boolean hasFailedQuest(ResourceLocation quest) {
        return failedQuests.contains(quest);
    }

    public boolean failQuest(ResourceLocation quest) {
        boolean changed = failedQuests.add(quest);
        if (changed) {
            afterChange();
        }
        return changed;
    }

    public boolean clearFailedQuest(ResourceLocation quest) {
        boolean changed = failedQuests.remove(quest);
        if (changed) {
            afterChange();
        }
        return changed;
    }

    public Optional<ResourceLocation> getDialogue() {
        return Optional.ofNullable(dialogue);
    }

    public String getString(String key) {
        return strings.getOrDefault(key, "");
    }

    public boolean hasString(String key) {
        return strings.containsKey(key);
    }

    public boolean setString(String key, String value) {
        String previous = strings.get(key);
        if (previous == null ? value == null : previous.equals(value)) {
            return false;
        }
        strings.put(key, value);
        afterChange();
        return true;
    }

    public boolean clearString(String key) {
        if (strings.remove(key) == null) {
            return false;
        }
        afterChange();
        return true;
    }

    public Set<String> getStringKeys() {
        return Collections.unmodifiableSet(strings.keySet());
    }
    public String getDialogueNode() {
        return dialogueNode;
    }

    public boolean setDialogue(ResourceLocation dialogue, String node) {
        if (dialogue.equals(this.dialogue) && node.equals(this.dialogueNode)) {
            return false;
        }
        this.dialogue = dialogue;
        this.dialogueNode = node;
        afterChange();
        return true;
    }

    public boolean clearDialogue() {
        if (dialogue == null && dialogueNode.isEmpty()) {
            return false;
        }
        this.dialogue = null;
        this.dialogueNode = "";
        afterChange();
        return true;
    }

    public Set<String> getFlags() {
        return Collections.unmodifiableSet(flags);
    }

    public Set<ResourceLocation> getCompletedQuests() {
        return Collections.unmodifiableSet(completedQuests);
    }

    public Set<ResourceLocation> getActiveQuests() {
        return Collections.unmodifiableSet(activeQuests);
    }

    public Set<ResourceLocation> getFailedQuests() {
        return Collections.unmodifiableSet(failedQuests);
    }

    @Override
    public CompoundTag serializeNBT(HolderLookup.Provider provider) {
        return toTag();
    }

    @Override
    public void deserializeNBT(HolderLookup.Provider provider, CompoundTag tag) {
        readFrom(tag);
    }

    public CompoundTag toTag() {
        CompoundTag tag = new CompoundTag();

        ListTag flagList = new ListTag();
        for (String flag : flags) {
            flagList.add(StringTag.valueOf(flag));
        }
        tag.put(FLAGS_KEY, flagList);

        CompoundTag counterTag = new CompoundTag();
        counters.forEach(counterTag::putInt);
        tag.put(COUNTERS_KEY, counterTag);

        tag.put(QUESTS_KEY, questList(completedQuests));
        tag.put(ACTIVE_KEY, questList(activeQuests));
        tag.put(FAILED_KEY, questList(failedQuests));

        CompoundTag stringTag = new CompoundTag();
        strings.forEach(stringTag::putString);
        tag.put(STRINGS_KEY, stringTag);

        if (dialogue != null) {
            tag.putString(DIALOGUE_KEY, dialogue.toString());
            tag.putString(DIALOGUE_NODE_KEY, dialogueNode);
        }

        return tag;
    }

    private void readFrom(CompoundTag tag) {
        flags.clear();
        counters.clear();
        completedQuests.clear();
        activeQuests.clear();
        failedQuests.clear();

        ListTag flagList = tag.getList(FLAGS_KEY, Tag.TAG_STRING);
        for (int i = 0; i < flagList.size(); i++) {
            flags.add(flagList.getString(i));
        }

        CompoundTag counterTag = tag.getCompound(COUNTERS_KEY);
        for (String key : counterTag.getAllKeys()) {
            counters.put(key, counterTag.getInt(key));
        }

        readQuests(tag.getList(QUESTS_KEY, Tag.TAG_STRING), completedQuests);
        readQuests(tag.getList(ACTIVE_KEY, Tag.TAG_STRING), activeQuests);
        readQuests(tag.getList(FAILED_KEY, Tag.TAG_STRING), failedQuests);

        strings.clear();
        CompoundTag stringTag = tag.getCompound(STRINGS_KEY);
        for (String key : stringTag.getAllKeys()) {
            strings.put(key, stringTag.getString(key));
        }

        dialogue = tag.contains(DIALOGUE_KEY) ? ResourceLocation.parse(tag.getString(DIALOGUE_KEY)) : null;
        dialogueNode = tag.getString(DIALOGUE_NODE_KEY);
    }

    private static ListTag questList(Set<ResourceLocation> quests) {
        ListTag list = new ListTag();
        for (ResourceLocation quest : quests) {
            list.add(StringTag.valueOf(quest.toString()));
        }
        return list;
    }

    private static void readQuests(ListTag list, Set<ResourceLocation> target) {
        for (int i = 0; i < list.size(); i++) {
            target.add(ResourceLocation.parse(list.getString(i)));
        }
    }

    private void afterChange() {
        if (owner instanceof ServerPlayer serverPlayer) {
            serverPlayer.syncData(Gmld.STORY_PROGRESS);
        }
    }
}
