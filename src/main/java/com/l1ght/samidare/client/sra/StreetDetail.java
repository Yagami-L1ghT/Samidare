package com.l1ght.samidare.client.sra;

import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;

/** The exporter assigns whole parts to 1 (small shoots/pins) or 2 (larger shoots/bolts).
 *  Missing metadata and unregistered render paths always mean full geometry. */
public final class StreetDetail {
    public enum Tier { FULL, MEDIUM, DISTANT }
    public static final ModelProperty<Tier> DETAIL = new ModelProperty<>();
    public static final ModelData PREVIEW = data(Tier.FULL);
    private static final ModelData MEDIUM = data(Tier.MEDIUM);
    private static final ModelData DISTANT = data(Tier.DISTANT);

    private StreetDetail() {}

    private static ModelData data(Tier tier) {
        return ModelData.builder().with(DETAIL, tier).build();
    }

    public static ModelData with(ModelData in, Tier tier) {
        if (tier == Tier.FULL) return in;
        if (in == ModelData.EMPTY) return tier == Tier.MEDIUM ? MEDIUM : DISTANT;
        return in.derive().with(DETAIL, tier).build();
    }
}
