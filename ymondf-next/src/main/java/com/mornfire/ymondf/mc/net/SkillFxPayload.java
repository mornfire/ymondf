package com.mornfire.ymondf.mc.net;

import com.mornfire.ymondf.core.ModId;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record SkillFxPayload(int kind, Vec3 at, Vec3 to, int color, float size, int life,
                             float param) implements CustomPacketPayload {

    public SkillFxPayload {
        kind = PayloadGuards.clamp(kind, 0, PayloadGuards.MAX_SKILL_FX_KIND);
        life = Math.max(1, life);
    }

    public static final Type<SkillFxPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(ModId.MOD_ID, "skill_fx"));

    private static final StreamCodec<RegistryFriendlyByteBuf, Vec3> VEC_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.DOUBLE, Vec3::x,
                    ByteBufCodecs.DOUBLE, Vec3::y,
                    ByteBufCodecs.DOUBLE, Vec3::z,
                    Vec3::new);

    public static final StreamCodec<RegistryFriendlyByteBuf, SkillFxPayload> STREAM_CODEC =
            StreamCodec.of(
                    (buffer, payload) -> {
                        buffer.writeVarInt(payload.kind());
                        VEC_CODEC.encode(buffer, payload.at());
                        VEC_CODEC.encode(buffer, payload.to());
                        buffer.writeInt(payload.color());
                        buffer.writeFloat(payload.size());
                        buffer.writeVarInt(payload.life());
                        buffer.writeFloat(payload.param());
                    },
                    buffer -> new SkillFxPayload(buffer.readVarInt(), VEC_CODEC.decode(buffer),
                            VEC_CODEC.decode(buffer), buffer.readInt(), buffer.readFloat(),
                            buffer.readVarInt(), buffer.readFloat()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(SkillFxPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> SkillFxView.Holder.add(payload.kind(), payload.at(), payload.to(),
                payload.color(), payload.size(), payload.life(), payload.param()));
    }
}
