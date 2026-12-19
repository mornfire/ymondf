package com.mornfire.ymondf.mc.archive;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mornfire.ymondf.content.archive.CredentialSegments;
import com.mornfire.ymondf.sim.archive.CredentialLedger;
import java.util.List;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** {@code /ymondf key ...}: inspect and (for testing) hand out dossier credential parts. */
public final class KeyCommands {

    private static final String ALL = "all";

    public static int status(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        boolean[] present = CredentialParts.present(player);
        int found = CredentialLedger.found(present);
        Component line = Component.literal("[ymondf] " + CredentialLedger.code(present)
                + "  " + found + "/" + CredentialSegments.PARTS.size());
        context.getSource().sendSuccess(() -> line, false);
        return found;
    }

    public static int grant(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        String raw = StringArgumentType.getString(context, "part");
        if (ALL.equals(raw)) {
            for (int index = 0; index < CredentialSegments.PARTS.size(); index++) {
                CredentialParts.grant(player, index);
            }
            context.getSource().sendSuccess(
                    () -> Component.translatable("ymondf.key.granted.all"), false);
            return CredentialSegments.PARTS.size();
        }
        int index = indexOf(raw);
        if (index < 0) {
            context.getSource().sendFailure(Component.translatable("ymondf.key.unknown", raw));
            return 0;
        }
        CredentialParts.grant(player, index);
        context.getSource().sendSuccess(
                () -> Component.translatable("ymondf.key.granted", raw), false);
        return 1;
    }

    public static java.util.concurrent.CompletableFuture<com.mojang.brigadier.suggestion.Suggestions>
            suggest(CommandContext<CommandSourceStack> context,
                    com.mojang.brigadier.suggestion.SuggestionsBuilder builder) {
        List<String> ids = CredentialSegments.PARTS.stream().map(CredentialSegments.Part::id).toList();
        SharedSuggestionProvider.suggest(ids, builder);
        builder.suggest(ALL);
        return builder.buildFuture();
    }

    public static int indexOf(String id) {
        for (int index = 0; index < CredentialSegments.PARTS.size(); index++) {
            if (CredentialSegments.PARTS.get(index).id().equals(id)) {
                return index;
            }
        }
        return -1;
    }

    private KeyCommands() {
    }
}
