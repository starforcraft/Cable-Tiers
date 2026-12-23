package com.ultramega.cabletiers.common.support;

import com.ultramega.cabletiers.common.CableTiers;
import com.ultramega.cabletiers.common.CableType;

import com.refinedmods.refinedstorage.api.network.node.NetworkNodeType;

public record TieredNetworkNodeType(CableTiers tier, CableType type) implements NetworkNodeType {
}
