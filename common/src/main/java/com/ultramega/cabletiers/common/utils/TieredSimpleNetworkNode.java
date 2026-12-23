package com.ultramega.cabletiers.common.utils;

import com.ultramega.cabletiers.common.CableTiers;
import com.ultramega.cabletiers.common.CableType;
import com.ultramega.cabletiers.common.support.TieredNetworkNodeType;

import com.refinedmods.refinedstorage.api.network.impl.node.ConfigurableEnergyNetworkNode;

public abstract class TieredSimpleNetworkNode extends ConfigurableEnergyNetworkNode {
    private final CableTiers tier;
    private final CableType cableType;

    protected TieredSimpleNetworkNode(final CableTiers tier, final CableType cableType) {
        super(new TieredNetworkNodeType(tier, cableType), tier.getEnergyUsage(cableType));
        this.tier = tier;
        this.cableType = cableType;
    }

    protected int getSpeed() {
        return this.tier.getSpeed(this.cableType);
    }
}
