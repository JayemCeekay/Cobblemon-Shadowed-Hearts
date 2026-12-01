package com.jayemceekay.shadowedhearts.common.shadow.battle;

import com.jayemceekay.shadowedhearts.config.ShadowBattleRulesConfig;
import com.jayemceekay.shadowedhearts.config.ShadowedHeartsConfigs;

/** Server-authoritative settings used to display battles on the client. */
public record ShadowBattleSettings(boolean colosseumRush, boolean unlimitedShadowPP, boolean hyperShadowRushCrit,
                                  int opponentLevelOffset) {
    public ShadowBattleSettings(boolean colosseumRush, boolean unlimitedShadowPP, boolean hyperShadowRushCrit) {
        this(colosseumRush, unlimitedShadowPP, hyperShadowRushCrit, -1);
    }

    public ShadowBattleSettings {
        if (opponentLevelOffset < -1 || opponentLevelOffset > ShadowBattleRulesConfig.MAX_OPPONENT_LEVEL_OFFSET) {
            throw new IllegalArgumentException("Invalid opponent level display offset: " + opponentLevelOffset);
        }
    }

    public static ShadowBattleSettings serverCurrent() {
        var rules = ShadowBattleRulesConfig.INSTANCE;
        boolean hyperCrit = rules.hyperShadowRushCrit() && ShadowedHeartsConfigs.getInstance().getShadowConfig().hyperModeEnabled();
        return new ShadowBattleSettings(rules.shadowRushVariant() == ShadowBattleRulesConfig.ShadowRushVariant.COLOSSEUM,
                rules.unlimitedShadowPP(), hyperCrit, rules.opponentLevelOffset());
    }
}
