package dev.tensura.aci.mixin;

import com.github.hvnbael.trnightmare.ability.magic.DragonSlayerKit;
import dev.tensura.aci.ScopedPoisonSweeps;
import dev.tensura.aci.ScopedPoisonSweeps.Lease;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

public final class ScopedPoisonFangRecords {
    private ScopedPoisonFangRecords(){}
    @Pseudo @Mixin(targets=ScopedPoisonSweeps.FANG,remap=false)
    public abstract static class Fang implements ScopedPoisonSweeps.TimedCarrier {
        @Shadow @Final private ServerLevel level;
        @Shadow @Final private LivingEntity caster;
        @Shadow @Final private DamageSource source;
        @Shadow @Final private long at;
        @Shadow @Final private float damage;
        @Shadow @Final private int index;
        @Unique private Lease aci$lease;
        public ServerLevel aci$poisonLevel(){return level;}
        public LivingEntity aci$poisonOwner(){return caster;}
        public DamageSource aci$poisonSource(){return source;}
        public long aci$poisonAt(){return at;}
        public float aci$poisonDamage(){return damage;}
        public int aci$poisonIndex(){return index;}
        public Lease aci$poisonLease(){return aci$lease;}
        public void aci$poisonLease(Lease v){aci$lease=v;}
    }
    @Pseudo @Mixin(targets=ScopedPoisonSweeps.STORM,remap=false)
    public abstract static class Storm implements ScopedPoisonSweeps.TimedCarrier {
        @Shadow @Final private ServerLevel level;
        @Shadow @Final private DragonSlayerKit.Striker striker;
        @Shadow @Final private DamageSource venom;
        @Shadow @Final private long start;
        @Unique private Lease aci$lease;
        public ServerLevel aci$poisonLevel(){return level;}
        public LivingEntity aci$poisonOwner(){return striker.caster();}
        public DamageSource aci$poisonSource(){return venom;}
        public DragonSlayerKit.Striker aci$poisonStriker(){return striker;}
        public long aci$poisonAt(){return start;}
        public Lease aci$poisonLease(){return aci$lease;}
        public void aci$poisonLease(Lease v){aci$lease=v;}
    }
    @Pseudo @Mixin(targets=ScopedPoisonSweeps.VENOM,remap=false)
    public abstract static class Venom implements ScopedPoisonSweeps.VenomCarrier {
        @Shadow @Final private LivingEntity target, caster;
        @Shadow @Final private DamageSource source;
        @Shadow @Final private long start,until;
        @Unique private Lease aci$lease;
        public LivingEntity aci$venomTarget(){return target;}
        public LivingEntity aci$venomOwner(){return caster;}
        public DamageSource aci$venomSource(){return source;}
        public long aci$venomStart(){return start;}
        public long aci$venomEnd(){return until;}
        public Lease aci$venomLease(){return aci$lease;}
        public void aci$venomLease(Lease v){aci$lease=v;}
    }
}
