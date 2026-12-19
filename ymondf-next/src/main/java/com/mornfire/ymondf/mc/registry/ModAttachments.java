package com.mornfire.ymondf.mc.registry;

import com.mornfire.ymondf.core.ModId;
import com.mornfire.ymondf.sim.avatar.SkillCooldowns;
import com.mornfire.ymondf.sim.prelude.MoonGazeCharge;
import com.mornfire.ymondf.sim.prelude.SanityClock;
import java.util.function.Supplier;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

public final class ModAttachments {
    public static final DeferredRegister<AttachmentType<?>> TYPES =
            DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, ModId.MOD_ID);

    public static final Supplier<AttachmentType<MoonGazeCharge>> MOON_GAZE =
            TYPES.register(RegistryIds.ATTACHMENT_MOON_GAZE,
                    () -> AttachmentType.builder(MoonGazeCharge::new).build());

    public static final Supplier<AttachmentType<SanityClock>> SANITY =
            TYPES.register(RegistryIds.ATTACHMENT_SANITY,
                    () -> AttachmentType.builder(SanityClock::new).build());

    public static final Supplier<AttachmentType<SkillCooldowns>> SKILL_STATE =
            TYPES.register(RegistryIds.ATTACHMENT_SKILL_STATE,
                    () -> AttachmentType.builder(SkillCooldowns::new).build());

    private ModAttachments() {
    }
}
