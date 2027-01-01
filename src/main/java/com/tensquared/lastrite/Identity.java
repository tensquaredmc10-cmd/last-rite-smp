package com.tensquared.lastrite;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import java.util.UUID;

/** Hidden mark on every real mythic. */
public record Identity(UUID id, int stamp) {
    public static final Codec<Identity> CODEC = RecordCodecBuilder.create(i -> i.group(
            UUIDUtil.CODEC.fieldOf("id").forGetter(Identity::id), Codec.INT.fieldOf("stamp").forGetter(Identity::stamp)).apply(i, Identity::new));
    public static final StreamCodec<ByteBuf, Identity> STREAM = StreamCodec.composite(UUIDUtil.STREAM_CODEC, Identity::id, ByteBufCodecs.VAR_INT, Identity::stamp, Identity::new);
}
