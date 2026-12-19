package com.mornfire.ymondf.mc.archive;

import com.mornfire.ymondf.content.archive.CredentialSegments;
import com.mornfire.ymondf.mc.registry.ModItems;
import com.mornfire.ymondf.sim.archive.CredentialLedger;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Server-side view of the five credential parts the player currently carries.
 *
 * <p>The dossier page only reads state; handing in or dropping parts is ordinary inventory
 * movement, so no extra bookkeeping is stored on the item.</p>
 */
public final class CredentialParts {

    private static final int COUNT = CredentialSegments.PARTS.size();

    public static Item item(int index) {
        return switch (index) {
            case 0 -> ModItems.KEY_PART_MOON.get();
            case 1 -> ModItems.KEY_PART_GATEKEEPER.get();
            case 2 -> ModItems.KEY_PART_HERALD.get();
            case 3 -> ModItems.KEY_PART_NAMER.get();
            case 4 -> ModItems.KEY_PART_WINDLESS.get();
            default -> throw new IndexOutOfBoundsException("credential segment " + index);
        };
    }

    public static boolean[] present(ServerPlayer player) {
        boolean[] present = CredentialLedger.none();
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (stack.isEmpty()) {
                continue;
            }
            for (int index = 0; index < COUNT; index++) {
                if (!present[index] && stack.is(item(index))) {
                    present[index] = true;
                }
            }
        }
        return present;
    }

    public static int count() {
        return COUNT;
    }

    public static int count(boolean[] present) {
        int found = 0;
        for (boolean value : present) {
            if (value) {
                found++;
            }
        }
        return found;
    }

    public static void grant(ServerPlayer player, int index) {
        ItemStack stack = new ItemStack(item(index));
        if (!player.getInventory().add(stack)) {
            player.drop(stack, false);
        }
        player.playNotifySound(
                com.mornfire.ymondf.mc.registry.ModSounds.event("part.pickup"),
                net.minecraft.sounds.SoundSource.PLAYERS, 1.0F, 1.0F);
    }

    private CredentialParts() {
    }
}
