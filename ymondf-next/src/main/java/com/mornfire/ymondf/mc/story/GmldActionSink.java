package com.mornfire.ymondf.mc.story;

import com.mornfire.gmld.cutscene.Cutscenes;
import com.mornfire.gmld.dialogue.Dialogues;
import com.mornfire.gmld.storystate.StoryProgress;
import com.mornfire.ymondf.content.story.ActionSink;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.item.component.ItemLore;

public final class GmldActionSink implements ActionSink {
    private final ServerPlayer player;
    private final ServerLevel level;
    private final com.mornfire.ymondf.sim.quest.QuestBoard quests;

    public GmldActionSink(ServerPlayer player, ServerLevel level,
                             com.mornfire.ymondf.sim.quest.QuestBoard quests) {
        this.player = player;
        this.level = level;
        this.quests = quests;
    }

    @Override
    public void playCutscene(String id) {
        Cutscenes.play(player, ResourceLocation.parse(id));
    }

    @Override
    public void startDialogue(String id) {
        Dialogues.start(player, ResourceLocation.parse(id));
    }

    @Override
    public void setFlag(String key, boolean value) {
        StoryProgress.of(player).setFlag(key, value);
    }

    @Override
    public void completeQuest(String questId) {

        quests.complete(questId);
    }

    @Override
    public void setCounter(String key, int value) {
        StoryProgress.of(player).setCounter(key, value);
    }

    @Override
    public void addCounter(String key, int amount) {
        StoryProgress.of(player).addCounter(key, amount);
    }

    @Override
    public void playSound(String sound, float volume, float pitch, boolean personal) {
        SoundEvent event = BuiltInRegistries.SOUND_EVENT.get(ResourceLocation.parse(sound));
        if (event == null) {
            return;
        }
        if (personal) {

            player.playNotifySound(event, SoundSource.AMBIENT, volume, pitch);
            return;
        }
        level.playSound(null, player.getX(), player.getY(), player.getZ(), event,
                SoundSource.AMBIENT, volume, pitch);
    }

    @Override
    public void giveMap(double x, double z, int scale) {
        ItemStack map = MapItem.create(level, (int) Math.round(x), (int) Math.round(z),
                (byte) scale, false, false);
        if (map == null) {
            return;
        }
        map.set(DataComponents.CUSTOM_NAME,
                Component.translatable("ymondf.map.joined.title").withStyle(ChatFormatting.GOLD));
        map.set(DataComponents.LORE, new ItemLore(List.of(
                Component.translatable("ymondf.map.joined.lore")
                        .withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC))));
        if (!player.getInventory().add(map)) {
            player.drop(map, false);
        }
    }

    @Override
    public void message(String key) {
        player.displayClientMessage(Component.translatable(key), true);
    }
}
