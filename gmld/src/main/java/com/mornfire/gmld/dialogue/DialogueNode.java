package com.mornfire.gmld.dialogue;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.mornfire.gmld.storystate.action.StoryAction;
import java.util.List;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.resources.ResourceLocation;

public record DialogueNode(
        Optional<Speaker> speaker,
        Component text,
        Optional<String> next,
        List<DialogueOption> options,
        List<StoryAction> actions,
        Optional<Component> continueText,
        Optional<InputSpec> input,
        Optional<ResourceLocation> portrait,
        Optional<Component> identity,
        Optional<ResourceLocation> voice) {

    public static final Codec<DialogueNode> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Speaker.CODEC.optionalFieldOf("speaker").forGetter(DialogueNode::speaker),
            ComponentSerialization.CODEC.fieldOf("text").forGetter(DialogueNode::text),
            Codec.STRING.optionalFieldOf("next").forGetter(DialogueNode::next),
            DialogueOption.CODEC.listOf().optionalFieldOf("options", List.of()).forGetter(DialogueNode::options),
            StoryAction.CODEC.listOf().optionalFieldOf("actions", List.of()).forGetter(DialogueNode::actions),
            ComponentSerialization.CODEC.optionalFieldOf("continue_text").forGetter(DialogueNode::continueText),
            InputSpec.CODEC.optionalFieldOf("input").forGetter(DialogueNode::input),
            ResourceLocation.CODEC.optionalFieldOf("portrait").forGetter(DialogueNode::portrait),
            ComponentSerialization.CODEC.optionalFieldOf("identity").forGetter(DialogueNode::identity),
            ResourceLocation.CODEC.optionalFieldOf("voice").forGetter(DialogueNode::voice))
            .apply(instance, DialogueNode::new));

    public DialogueOption continueOption() {
        return new DialogueOption(continueText.orElseGet(() -> Component.literal("...")),
                Optional.empty(), next, List.of());
    }

    public boolean waitsForClick() {
        return continueText.isPresent() && next.isPresent();
    }

    /** 有收束提示、但没有后继节点：应显示到玩家点击为止，而不是被静默跳过。 */
    public boolean terminal() {
        return continueText.isPresent() && next.isEmpty() && input.isEmpty();
    }

    public boolean expectsInput() {
        return input.isPresent() && next.isPresent();
    }
}
