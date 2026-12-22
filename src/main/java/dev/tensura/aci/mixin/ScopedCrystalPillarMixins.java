package dev.tensura.aci.mixin;

import com.github.hvnbael.trnightmare.config.ability.magic.NightmareCrystalMagicConfig;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedCrystalPillar;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import java.util.*;
import java.util.function.Predicate;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.*;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

public final class ScopedCrystalPillarMixins {
    private static final String L="Lnet/minecraft/world/entity/LivingEntity;",
        I="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;", W="Lnet/minecraft/server/level/ServerLevel;",
        V="Lnet/minecraft/world/phys/Vec3;", N="Lcom/github/hvnbael/trnightmare/ability/magic/crystal/CrystalMagic;",
        WALL="Lcom/github/hvnbael/trnightmare/ability/magic/crystal/CrystalMagic$Wall;",
        CFG="Lcom/github/hvnbael/trnightmare/config/ability/magic/NightmareCrystalMagicConfig$CrystalPillar;",
        CHANT="Lcom/github/hvnbael/trnightmare/ability/magic/crystal/ChantedCrystalMagic;",
        QUERY=W+"getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;";
    @Pseudo @Mixin(targets=ScopedCrystalPillar.TYPE,remap=false)
    abstract static class Spell implements ScopedCrystalPillar.Woven {
        @WrapOperation(method="cast",require=1,at=@At(value="INVOKE",target=I+"setCoolDown(II)V"))
        private void aci$realCooldown(ManasSkillInstance i,int amount,int mode,Operation<Void> original){
            ScopedCrystalPillar.cooldown(i,amount,mode,()->original.call(i,amount,mode));
        }
    }
    @Pseudo @Mixin(targets=ScopedCrystalPillar.PACKAGE+"ChantedCrystalMagic",remap=false)
    abstract static class Input {
        @WrapMethod(method="onRelease("+I+L+"III)V")
        private void aci$exactNormalRelease(ManasSkillInstance i,LivingEntity a,int age,int key,int mode,Operation<Void> original){
            ScopedCrystalPillar.providerRelease(this,i,a,age,key,mode,()->original.call(i,a,age,key,mode));
        }
        @WrapOperation(method="onRelease",require=1,at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy("+L+I+"I)Z"))
        private boolean aci$realDebit(LivingEntity a,ManasSkillInstance i,int mode,Operation<Boolean> original){
            return ScopedCrystalPillar.pay(a,i,mode,()->original.call(a,i,mode));
        }
        @WrapOperation(method="onHeld",require=1,at=@At(value="INVOKE",target=CHANT+"chantCircle("+I+L+"IF)V"))
        private void aci$noStandaloneCircle(@Coerce Object spell,ManasSkillInstance i,LivingEntity a,int mode,float size,Operation<Void> original){
            if(ScopedCrystalPillar.visual(a,i,mode))original.call(spell,i,a,mode,size);
        }
    }
    @Pseudo @Mixin(targets=ScopedCrystalPillar.NATIVE+"$Wall",remap=false)
    abstract static class Wall implements ScopedCrystalPillar.Wall {
        @Accessor("level") public abstract ServerLevel aci$world();
        @Accessor("caster") public abstract LivingEntity aci$caster();
        @Accessor("base") public abstract Vec3 aci$base();
        @Accessor("normal") public abstract Vec3 aci$normal();
        @Accessor("side") public abstract Vec3 aci$side();
        @Accessor("half") public abstract double aci$half();
        @Accessor("height") public abstract double aci$height();
        @Accessor("thick") public abstract double aci$thick();
        @Accessor("until") public abstract long aci$until();
        @Accessor("seed") public abstract long aci$seed();
    }
    @Pseudo @Mixin(targets=ScopedCrystalPillar.NATIVE,remap=false)
    abstract static class WallTick {
        @WrapMethod(method="raiseWall")
        private static void aci$realWall(ServerLevel w,LivingEntity a,long seed,Operation<Void> original){
            ScopedCrystalPillar.create(w,a,seed,()->original.call(w,a,seed));
        }
        @WrapOperation(method="raiseWall",require=1,at=@At(value="INVOKE",target="Ljava/util/List;add(Ljava/lang/Object;)Z"))
        private static boolean aci$actualRow(List<?> list,Object row,Operation<Boolean> original){
            return ScopedCrystalPillar.insert(list,row,()->original.call(list,row));
        }
        @WrapMethod(method="tickWalls")
        private static void aci$nativeExpiryAndRoster(MinecraftServer s,Operation<Void> original){
            ScopedCrystalPillar.wallTick(s,()->original.call(s));
        }
        @WrapOperation(method="tickWalls",require=1,at=@At(value="INVOKE",target="Ljava/util/Iterator;next()Ljava/lang/Object;",ordinal=0))
        private static Object aci$turn(Iterator<?> i,Operation<Object> original){
            return ScopedCrystalPillar.wallRow(original.call(i));
        }
        @WrapOperation(method="tickWalls",require=2,at=@At(value="INVOKE",target=QUERY))
        private static <T extends Entity> List<T> aci$roster(ServerLevel w,Class<T> t,AABB b,Predicate<? super T> p,Operation<List<T>> original){
            return ScopedCrystalPillar.scan(w,t,b,()->original.call(w,t,b,p));
        }
        @WrapOperation(method="tickWalls",require=1,at=@At(value="INVOKE",target=N+"repel("+WALL+L+CFG+")V"))
        private static void aci$nativeRepel(@Coerce Object wall,LivingEntity t,NightmareCrystalMagicConfig.CrystalPillar cfg,Operation<Void> original){
            ScopedCrystalPillar.repel(wall,t,()->original.call(wall,t,cfg));
        }
        @WrapOperation(method="repel",require=1,at=@At(value="INVOKE",target=L+"teleportTo(DDD)V"))
        private static void aci$entityOnly(LivingEntity t,double x,double y,double z,Operation<Void> original){
            ScopedCrystalPillar.teleport(t,x,y,z,()->original.call(t,x,y,z));
        }
        @WrapOperation(method="repel",require=2,at=@At(value="INVOKE",target=L+"setDeltaMovement("+V+")V"))
        private static void aci$actualPush(LivingEntity t,Vec3 v,Operation<Void> original){
            ScopedCrystalPillar.velocity(t,v,()->original.call(t,v));
        }
        @WrapOperation(method="repel",require=2,at=@At(value="FIELD",opcode=Opcodes.PUTFIELD,target=L+"hurtMarked:Z"))
        private static void aci$syncOriginal(LivingEntity t,boolean b,Operation<Void> original){
            if(ScopedCrystalPillar.sync(t,b))original.call(t,b);
        }
    }
}
