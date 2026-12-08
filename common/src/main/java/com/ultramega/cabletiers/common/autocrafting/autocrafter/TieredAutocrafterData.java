package com.ultramega.cabletiers.common.autocrafting.autocrafter;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

public record TieredAutocrafterData(boolean partOfChain, boolean headOfChain, boolean locked, int patternSlotCount) {
    public static final StreamCodec<RegistryFriendlyByteBuf, TieredAutocrafterData> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.BOOL, TieredAutocrafterData::partOfChain,
        ByteBufCodecs.BOOL, TieredAutocrafterData::headOfChain,
        ByteBufCodecs.BOOL, TieredAutocrafterData::locked,
        ByteBufCodecs.VAR_INT, TieredAutocrafterData::patternSlotCount,
        TieredAutocrafterData::new
    );
}
