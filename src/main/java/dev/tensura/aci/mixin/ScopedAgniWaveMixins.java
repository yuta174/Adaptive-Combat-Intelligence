package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedAgniWave;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.manascore.skill.impl.SkillStorage;
import java.util.List;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

public final class ScopedAgniWaveMixins {
    private static final String I="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;";
    private static final String L="Lnet/minecraft/world/entity/LivingEntity;", E="Lnet/minecraft/world/entity/Entity;";
    private static final String H="Lcom/github/hvnbael/trnightmare/ability/skill/ultimate/AgniHelper;";
    private static final String M="Lio/github/manasmods/manascore/skill/api/ManasSkill;";
    private static final String D="Lnet/minecraft/world/damagesource/DamageSource;";
    private static final String ON="onHeld("+I+L+"II)Z", WAVE="tickBlazeWave("+I+L+"I)Z";
    private static final String PRESS="startHoldSkill("+I+"II)Z", OFF="handleSkillRelease("+I+"IIZ)V";
    private static final String VALUE="Lio/github/manasmods/manascore/network/api/util/Changeable;get()Ljava/lang/Object;";
    @Pseudo @Mixin(targets=ScopedAgniWave.TYPE,remap=false)
    static abstract class Skill implements ScopedAgniWave.Woven {
        @WrapMethod(method=ON)
        private boolean aci$originalAgniHeldMode(ManasSkillInstance i,LivingEntity a,int n,int m,Operation<Boolean> stock){
            return ScopedAgniWave.held(i,a,n,m,()->stock.call(i,a,n,m));
        }
        @WrapOperation(method=ON,require=1,at=@At(value="INVOKE",target=H+WAVE))
        private boolean aci$actualResolvedAgniWave(ManasSkillInstance i,LivingEntity a,int n,Operation<Boolean> stock){
            return ScopedAgniWave.wave(i,a,n,()->stock.call(i,a,n));
        }
    }
    @Pseudo @Mixin(targets=ScopedAgniWave.HELPER,remap=false)
    static abstract class Wave {
        @WrapOperation(method=WAVE,require=1,at=@At(value="INVOKE",target=
            "Lcom/github/hvnbael/trnightmare/compat/tensura/LegacyTensuraDamageSources;heatWave("+E+")"+D))
        private static DamageSource aci$realHeatWaveSource(Entity a,Operation<DamageSource> stock){
            return ScopedAgniWave.source(a,()->stock.call(a));
        }
        @WrapOperation(method=WAVE,require=1,at=@At(value="INVOKE",target=
            "Lnet/minecraft/world/level/Level;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;)Ljava/util/List;"))
        private static <T extends Entity> List<T> aci$unchangedNativeWaveRoster(Level w,Class<T> type,AABB b,Operation<List<T>> stock,
                  ManasSkillInstance i,LivingEntity a){
            return ScopedAgniWave.roster(w,type,b,()->stock.call(w,type,b),a);
        }
        @WrapOperation(method=WAVE,require=1,at=@At(value="INVOKE",target=L+"hurt("+D+"F)Z"))
        private static boolean aci$onlyActualAgniWaveReceiver(LivingEntity t,DamageSource d,float n,Operation<Boolean> stock,
                    ManasSkillInstance i,LivingEntity a){
            return ScopedAgniWave.raw(t,d,n,a,()->stock.call(t,d,n));
        }
    }
    @Mixin(value=SkillStorage.class,remap=false)
    static abstract class Store {
        @WrapOperation(method=PRESS,require=1,at=@At(value="INVOKE",target=VALUE))
        private Object aci$restoreRealAgniInputAfterListeners(Changeable<?> change,Operation<Object> stock,
                ManasSkillInstance i,int key,int mode){
            return ScopedAgniWave.approved(((SkillStorage)(Object)this).getOwner(),i,key,mode,stock.call(change),true);
        }
        @WrapOperation(method=OFF,require=1,at=@At(value="INVOKE",ordinal=0,target=VALUE))
        private Object aci$matchOriginalAgniRelease(Changeable<?> change,Operation<Object> stock,
                ManasSkillInstance i,int key,int mode){
            return ScopedAgniWave.approved(((SkillStorage)(Object)this).getOwner(),i,key,mode,stock.call(change),false);
        }
        @WrapOperation(method=OFF,require=1,at=@At(value="INVOKE",ordinal=1,target=VALUE))
        private Object aci$matchOriginalAgniDuration(Changeable<?> change,Operation<Object> stock){
            return ScopedAgniWave.duration(((SkillStorage)(Object)this).getOwner(),stock.call(change));
        }
        @WrapOperation(method=PRESS,require=1,at=@At(value="INVOKE",target=
            "Lio/github/manasmods/manascore/skill/impl/TickingSkill;addTickingSkill("+L+M+"II)V"))
        private void aci$exactAuthoredAgniRow(LivingEntity a,ManasSkill s,int mode,int key,Operation<Void> stock){
            ScopedAgniWave.row(a,s,mode,key,()->stock.call(a,s,mode,key));
        }
    }
    private ScopedAgniWaveMixins(){}
}
