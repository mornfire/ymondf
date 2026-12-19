package com.mornfire.ymondf.mc.registry;

import com.mojang.serialization.Codec;
import com.mornfire.ymondf.content.archive.DossierData;
import com.mornfire.ymondf.core.ModId;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModDataComponents {
    public static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, ModId.MOD_ID);

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> FRAGMENT_NUMBER =
            COMPONENTS.registerComponentType(RegistryIds.COMPONENT_FRAGMENT_NUMBER,
                    builder -> builder.persistent(Codec.INT));

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<String>> SEALED_FRAGMENT =
            COMPONENTS.registerComponentType(RegistryIds.COMPONENT_SEALED_FRAGMENT,
                    builder -> builder.persistent(Codec.STRING));

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<DossierData>> DOSSIER =
            COMPONENTS.registerComponentType(RegistryIds.COMPONENT_DOSSIER,
                    builder -> builder.persistent(DossierData.CODEC));

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> MALICE =
            COMPONENTS.registerComponentType(RegistryIds.COMPONENT_MALICE,
                    builder -> builder.persistent(Codec.INT));

    private ModDataComponents() {
    }
}
