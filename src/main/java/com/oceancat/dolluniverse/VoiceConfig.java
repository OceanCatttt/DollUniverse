package com.oceancat.dolluniverse;

import net.neoforged.neoforge.common.ModConfigSpec;

final class VoiceConfig {
    private static final ModConfigSpec.Builder builder=new ModConfigSpec.Builder();
    static final ModConfigSpec.BooleanValue SHARED=builder.define("shareVoiceCooldownByType",false);
    static final ModConfigSpec SPEC=builder.build();
    static boolean enabled(){return SPEC.isLoaded() && SHARED.get();}
}
