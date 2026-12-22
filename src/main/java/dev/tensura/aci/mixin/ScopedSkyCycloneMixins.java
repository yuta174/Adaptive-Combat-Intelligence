package dev.tensura.aci.mixin;

import com.github.hvnbael.trnightmare.ability.magic.slayer.SlayerArts;
import com.github.hvnbael.trnightmare.ability.magic.slayer.SlayerTornadoes;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmareSlayerArtsMagicConfig.TornadoArt;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import com.llamalad7.mixinextras.sugar.Local;
import dev.tensura.aci.ScopedSkyCyclones;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import java.util.*;
import java.util.function.Predicate;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

public final class ScopedSkyCycloneMixins {
    private static final String P="Lcom/github/hvnbael/trnightmare/ability/magic/slayer/";
    private static final String X=P+"SlayerTornadoes;";
    private static final String H=P+"SlayerTornadoes$Hitter;";
    private static final String T=P+"SlayerTornadoes$Twister;";
    private static final String S=P+"SlayerArts$Striker;";
    private static final String W="Lnet/minecraft/server/level/ServerLevel;";
    private static final String E="Lnet/minecraft/world/entity/LivingEntity;";
    private static final String V="Lnet/minecraft/world/phys/Vec3;";
    private static final String I="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;";
    private static final String A="Lcom/github/hvnbael/trnightmare/config/ability/magic/NightmareSlayerArtsMagicConfig$TornadoArt;";
    private static final String LAUNCH=X+"launch("+W+E+H+A+"I)V";
    @Pseudo @Mixin(targets=ScopedSkyCyclones.DRAGON,remap=false)
    public abstract static class Dragon implements ScopedSkyCyclones.DragonHook {
        @WrapMethod(method="onRelease")
        private void aci$actualDragonRelease(ManasSkillInstance i,LivingEntity a,int ticks,int key,int mode,Operation<Void> stock){
            ScopedSkyCyclones.enter(a,i,ticks,key,mode,false,()->stock.call(i,a,ticks,key,mode));
        }
        @WrapOperation(method="onRelease",require=1,at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy("+E+I+"I)Z"))
        private boolean aci$dragonNativeFee(LivingEntity a,ManasSkillInstance i,int mode,Operation<Boolean> stock){
            return ScopedSkyCyclones.debit(a,i,mode,false,()->stock.call(a,i,mode));
        }
        @WrapOperation(method="onHeld",require=1,at=@At(value="INVOKE",
            target="Lcom/github/hvnbael/trnightmare/ability/magic/DragonTornadoMagic;applyCastingVisual("+I+E+"II)V"))
        private void aci$noUnownedDragonGlow(@Coerce Object self,ManasSkillInstance i,LivingEntity a,int tick,int mode,Operation<Void> stock){
            ScopedSkyCyclones.dragonVisual(a,i,mode,()->stock.call(self,i,a,tick,mode));
        }
        @WrapOperation(method="onRelease",require=1,at=@At(value="INVOKE",target=LAUNCH))
        private void aci$dragonNativeTwister(ServerLevel w,LivingEntity a,SlayerTornadoes.Hitter h,TornadoArt art,int school,Operation<Void> stock){
            ScopedSkyCyclones.launch(w,a,h,art,school,()->stock.call(w,a,h,art,school));
        }
    }
    @Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.slayer.SlayerForms",remap=false)
    public abstract static class Arcane {
        @WrapOperation(method="cast",require=1,at=@At(value="INVOKE",target=LAUNCH))
        private static void aci$godNativeTwister(ServerLevel w,LivingEntity a,SlayerTornadoes.Hitter h,TornadoArt art,int school,Operation<Void> stock){
            ScopedSkyCyclones.launch(w,a,h,art,school,()->stock.call(w,a,h,art,school));
        }
        @WrapOperation(method="touch",require=1,at=@At(value="INVOKE",target=P+"SlayerForms;effect("+E+"Lnet/minecraft/core/Holder;FI)V"))
        private static void aci$actualGodStatus(LivingEntity t,Holder<MobEffect> holder,float secs,int amp,Operation<Void> stock,@Local(argsOnly=true) SlayerArts.Striker k){
            ScopedSkyCyclones.effect(k,t,holder,secs,amp,()->stock.call(t,holder,secs,amp));
        }
    }
    @Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.slayer.SlayerTornadoes$Twister",remap=false)
    public abstract static class Record implements ScopedSkyCyclones.Twister {
        @Accessor("caster") public abstract LivingEntity aci$caster();
        @Accessor("level") public abstract ServerLevel aci$world();
        @Accessor("art") public abstract TornadoArt aci$art();
        @Accessor("pos") public abstract Vec3 aci$pos();
        @Accessor("dir") public abstract Vec3 aci$dir();
        @Accessor("born") public abstract long aci$born();
        @Accessor("hitter") public abstract SlayerTornadoes.Hitter aci$hitter();
        @Unique private ScopedSkyCyclones.Lease aci$scope;
        public ScopedSkyCyclones.Lease aci$lease(){return aci$scope;}
        public void aci$lease(ScopedSkyCyclones.Lease s){aci$scope=s;}
    }
    @Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.slayer.SlayerTornadoes",remap=false)
    public abstract static class Driver {
        @Shadow @Final private static List<?> TWISTERS;
        @WrapOperation(method="launch",require=1,at=@At(value="INVOKE",target="Ljava/util/List;add(Ljava/lang/Object;)Z"))
        private static boolean aci$actualQueue(List<?> list,Object record,Operation<Boolean> stock,
                @Local(argsOnly=true) LivingEntity a,@Local(argsOnly=true) SlayerTornadoes.Hitter h){
            return ScopedSkyCyclones.append(list,record,a,h,()->stock.call(list,record));
        }
        @WrapMethod(method="onServerTick")
        private static void aci$exactNativeTick(ServerTickEvent.Post ev,Operation<Void> stock){
            ScopedSkyCyclones.tick(ev.getServer(),TWISTERS,()->stock.call(ev));
        }
        @WrapOperation(method="onServerTick",require=1,at=@At(value="INVOKE",ordinal=0,target="Ljava/util/Iterator;next()Ljava/lang/Object;"))
        private static Object aci$currentTwister(Iterator<?> i,Operation<Object> stock){return ScopedSkyCyclones.select(stock.call(i));}
        @WrapOperation(method="onServerTick",require=1,at=@At(value="FIELD",opcode=Opcodes.PUTFIELD,target=T+"pos:"+V))
        private static void aci$boundedNativeMovement(@Coerce Object body,Vec3 pos,Operation<Void> stock){
            if(ScopedSkyCyclones.step(body,pos))stock.call(body,pos);
        }
        @WrapOperation(method="onServerTick",require=1,at=@At(value="INVOKE",target=W+"getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
        private static <Q extends LivingEntity> List<Q> aci$originalNativeRoster(ServerLevel w,Class<Q> type,AABB box,Predicate<? super Q> pred,Operation<List<Q>> stock){
            return ScopedSkyCyclones.original(w,type,box,pred,p->stock.call(w,type,box,p));
        }
        @WrapOperation(method="onServerTick",require=1,at=@At(value="INVOKE",target=E+"setDeltaMovement(DDD)V"))
        private static void aci$originalNativeCarry(LivingEntity t,double x,double y,double z,Operation<Void> stock){
            if(ScopedSkyCyclones.move(t,x,y,z)){stock.call(t,x,y,z);ScopedSkyCyclones.moved(t);}
        }
        @WrapOperation(method="onServerTick",require=1,at=@At(value="FIELD",opcode=Opcodes.PUTFIELD,target=E+"hurtMarked:Z"))
        private static void aci$originalNativeSync(LivingEntity t,boolean b,Operation<Void> stock){
            if(ScopedSkyCyclones.motionWrite(t))stock.call(t,b);
        }
        @WrapOperation(method="onServerTick",require=1,at=@At(value="FIELD",opcode=Opcodes.PUTFIELD,target=E+"fallDistance:F"))
        private static void aci$originalNativeFall(LivingEntity t,float value,Operation<Void> stock){
            if(ScopedSkyCyclones.motionWrite(t))stock.call(t,value);
        }
        @WrapOperation(method="onServerTick",require=1,at=@At(value="INVOKE",target=H+"hit("+E+"F)Z"))
        private static boolean aci$originalNativePulse(SlayerTornadoes.Hitter h,LivingEntity t,float raw,Operation<Boolean> stock){
            return ScopedSkyCyclones.hit(h,t,raw,()->stock.call(h,t,raw));
        }
    }
    @Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.slayer.SlayerArts$Striker",remap=false)
    public abstract static class ArcaneImpact {
        @WrapOperation(method="pulse",at=@At(value="FIELD",opcode=Opcodes.PUTFIELD,target=E+"invulnerableTime:I"),require=1)
        private void aci$onlyAuthorizedReset(LivingEntity t,int ticks,Operation<Void> stock){
            if(ScopedSkyCyclones.late((SlayerArts.Striker)(Object)this,t))stock.call(t,ticks);
        }
        @WrapOperation(method="hit",at=@At(value="INVOKE",target=E+"hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"),require=2)
        private boolean aci$onlyAuthorizedDamage(LivingEntity t,DamageSource s,float raw,Operation<Boolean> stock){
            return ScopedSkyCyclones.late((SlayerArts.Striker)(Object)this,t)&&ScopedSkyCyclones.write(t,s)&&stock.call(t,s,raw);
        }
    }
    private ScopedSkyCycloneMixins(){}
}

