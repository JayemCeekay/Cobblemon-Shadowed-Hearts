package com.jayemceekay.shadowedhearts.common.snag;

import com.cobblemon.mod.common.battles.ShowdownActionResponse;

import java.util.List;

/** Implemented by Asymmetric Battles actors that submit a separate choice list per slot. */
public interface MultiAttackResponses {
    List<List<ShowdownActionResponse>> shadowedhearts$getMultiAttackResponses();
}
