package dev.tensura.aci;
import com.github.hvnbael.trnightmare.ability.skill.intrinsic.humansoul.KindnessSoulSkill;
import com.github.hvnbael.trnightmare.ability.skill.intrinsic.humansoul.KindnessGuard;
import com.github.hvnbael.trnightmare.entity.soul.KindnessShieldEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
public final class ScopedNuclearProtection {
    private ScopedNuclearProtection(){}
    public static boolean clear(LivingEntity t){
        if(!(t.level() instanceof ServerLevel w)||!w.getServer().isSameThread())return false;
        var c=KindnessSoulSkill.CONFIG;if(c==null||c.shieldSize!=3D)return false;
        var b=t.getBoundingBox().inflate(c.shieldSize);
        return w.getWorldBorder().isWithinBounds(b)&&w.hasChunksAt(BlockPos.containing(b.minX,b.minY,b.minZ),BlockPos.containing(b.maxX,b.maxY,b.maxZ))
            &&!KindnessGuard.isImmortal(t)&&KindnessShieldEntity.findProtecting(t)==null;
    }
    public static boolean blocked(DamageSource source){return ScopedBlastStep.blocked(source)||ScopedSkyDash.blocked(source)||ScopedBrilliantFlame.blocked(source)||ScopedMeltdownerBeam.blocked(source)||ScopedStickyCharge.blocked(source)||ScopedDarkChi.blocked(source)||ScopedIronDragonSword.blocked(source)||ScopedChainReaction.blocked(source)||ScopedChainExplosion.blocked(source)||ScopedNuclearFlame.blockedNuclear(source)||ScopedNuclearCollapse.blockedNuclear(source)||ScopedAnnihilationBloom.blocked(source);}
}
