package dev.tensura.aci.mixin;

import com.github.hvnbael.trnightmare.ability.magic.slayer.SlayerArts;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmareSlayerArtsMagicConfig.StrikeArt;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import com.llamalad7.mixinextras.sugar.Local;
import dev.tensura.aci.ScopedSlayerStrikeMarks;
import java.util.*;
import java.util.function.Predicate;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.slayer.SlayerForms$Mark",remap=false)
abstract class ScopedSlayerStrikeRecordMixin implements ScopedSlayerStrikeMarks.Mark {
    @Unique private boolean aci$ownsStrike;
    @Accessor("level") public abstract ServerLevel aci$world();
    @Accessor("striker") public abstract SlayerArts.Striker aci$striker();
    @Accessor("art") public abstract StrikeArt aci$shape();
    @Accessor("target") public abstract LivingEntity aci$victim();
    @Accessor("strikeAt") public abstract long aci$due();
    public boolean aci$owned(){return aci$ownsStrike;}
    public void aci$owned(boolean b){aci$ownsStrike=b;}
}
