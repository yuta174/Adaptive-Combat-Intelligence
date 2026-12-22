package dev.tensura.aci.mixin;

import com.github.hvnbael.trnightmare.ability.magic.DragonSlayerKit;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedSwordHorn;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import java.util.*;
import java.util.function.BiFunction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.Vec3;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.injection.*;

public final class ScopedSwordHornMixins {
    private static final String L="Lnet/minecraft/world/entity/LivingEntity;",E="Lnet/minecraft/world/entity/Entity;",
        D="Lnet/minecraft/world/damagesource/DamageSource;",I="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;",
        W="Lnet/minecraft/server/level/ServerLevel;",V="Lnet/minecraft/world/phys/Vec3;",
        C="Lcom/github/hvnbael/trnightmare/ability/magic/fire/firedragon/ChantedFireDragonMagic;",
        F="Lcom/github/hvnbael/trnightmare/ability/magic/fire/firedragon/FireDragonMagic;",
        K="Lcom/github/hvnbael/trnightmare/ability/magic/DragonSlayerKit",S=K+"$Striker;",KIT=K+";",
        DOUBLE="hurtDouble("+E+D+"F"+D+"F)Z",
        SPLIT="hurt(Lio/github/manasmods/tensura/ability/magic/Magic;"+I+L+"I"+E+"Lnet/minecraft/resources/ResourceKey;FF)Z";
    @Pseudo @Mixin(targets=ScopedSwordHorn.TYPE,remap=false)
    abstract static class Skill implements ScopedSwordHorn.Woven {
        @WrapOperation(method="cast",at=@At(value="INVOKE",target=I+"setCoolDown(II)V"),require=1)
        private void aci$cool(ManasSkillInstance i,int seconds,int mode,Operation<Void> stock){
            ScopedSwordHorn.cooldown(i,seconds,mode,()->stock.call(i,seconds,mode));
        }
    }
    @Pseudo @Mixin(targets=ScopedSwordHorn.PKG+"ChantedFireDragonMagic",remap=false)
    abstract static class Cast {
        @WrapOperation(method="onRelease",at=@At(value="INVOKE",target=KIT+"stopCharge("+L+")V"),require=1)
        private void aci$uncharged(LivingEntity a,Operation<Void> stock){if(ScopedSwordHorn.stopCharge(a))stock.call(a);}
        @WrapOperation(method="onRelease",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy("+L+I+"I)Z"),require=1)
        private boolean aci$pay(LivingEntity a,ManasSkillInstance i,int m,Operation<Boolean> stock){
            return ScopedSwordHorn.pay(a,i,m,()->stock.call(a,i,m));
        }
        @WrapOperation(method="onHeld",at=@At(value="INVOKE",target=C+"chantCircle("+I+L+"IF)V"),require=1)
        private void aci$circle(@Coerce Object c,ManasSkillInstance i,LivingEntity a,int m,float r,Operation<Void> stock){
            if(ScopedSwordHorn.holdVisual(a,i))stock.call(c,i,a,m,r);
        }
        @WrapOperation(method="onHeld",at=@At(value="INVOKE",target=C+"applyCastingVisual("+I+L+"II)V"),require=1)
        private void aci$visual(@Coerce Object c,ManasSkillInstance i,LivingEntity a,int n,int m,Operation<Void> stock){
            if(ScopedSwordHorn.holdVisual(a,i))stock.call(c,i,a,n,m);
        }
    }
    @Pseudo @Mixin(targets=ScopedSwordHorn.CORE+"$Horn",remap=false)
    abstract static class Horn implements ScopedSwordHorn.Horn {
        @Accessor("level") public abstract ServerLevel aci$world();
        @Accessor("striker") public abstract DragonSlayerKit.Striker aci$striker();
        @Accessor("from") public abstract Vec3 aci$from();
        @Accessor("to") public abstract Vec3 aci$to();
        @Accessor("dir") public abstract Vec3 aci$dir();
        @Accessor("last") public abstract Vec3 aci$last();
        @Accessor("start") public abstract long aci$start();
        @Accessor("ticks") public abstract int aci$ticks();
        @Accessor("carried") public abstract LivingEntity aci$carried();
        @Accessor("struck") public abstract boolean aci$struck();
    }
    @Pseudo @Mixin(targets=ScopedSwordHorn.CORE,remap=false)
    abstract static class Native {
        @WrapMethod(method="startHorn")
        private static void aci$start(ServerLevel w,DragonSlayerKit.Striker s,Operation<Void> stock){
            ScopedSwordHorn.start(w,s,()->stock.call(w,s));
        }
        @WrapOperation(method="startHorn",at=@At(value="INVOKE",target="Ljava/util/List;add(Ljava/lang/Object;)Z"),require=1)
        private static boolean aci$add(List<?> list,Object value,Operation<Boolean> stock){
            return ScopedSwordHorn.add(list,value,()->stock.call(list,value));
        }
        @WrapMethod(method="tickHorns")
        private static void aci$tick(MinecraftServer s,Operation<Void> stock){ScopedSwordHorn.tick(s,()->stock.call(s));}
        @WrapOperation(method="tickHorns",at=@At(value="INVOKE",target="Ljava/util/Iterator;next()Ljava/lang/Object;"),require=1)
        private static Object aci$next(Iterator<?> i,Operation<Object> stock,MinecraftServer server){return ScopedSwordHorn.next(server,stock.call(i));}
        @WrapOperation(method="tickHorns",at=@At(value="INVOKE",target=KIT+"along("+W+L+V+V+"D)Ljava/util/List;"),require=1)
        private static List<LivingEntity> aci$along(ServerLevel w,LivingEntity a,Vec3 from,Vec3 to,double radius,Operation<List<LivingEntity>> stock){
            return ScopedSwordHorn.along(w,a,from,to,radius,()->stock.call(w,a,from,to,radius));
        }
        @WrapOperation(method="tickHorns",at=@At(value="INVOKE",target=S+"hit("+L+"F)Z"),require=1)
        private static boolean aci$hit(DragonSlayerKit.Striker s,LivingEntity t,float n,Operation<Boolean> stock){
            return ScopedSwordHorn.hit(s,t,n,()->stock.call(s,t,n));
        }
        @WrapOperation(method="tickHorns",at=@At(value="INVOKE",target=F+"ignite("+L+"F)V"),require=1)
        private static void aci$burn(LivingEntity t,float s,Operation<Void> stock){ScopedSwordHorn.burn(t,s,()->stock.call(t,s));}
        @WrapOperation(method="tickHorns",at=@At(value="INVOKE",target=KIT+"carriable("+L+")Z"),require=1)
        private static boolean aci$carriable(LivingEntity t,Operation<Boolean> stock){return ScopedSwordHorn.carriable(t,()->stock.call(t));}
        @WrapOperation(method="tickHorns",at=@At(value="INVOKE",target=KIT+"dashEnd("+W+L+V+"D)"+V),require=1)
        private static Vec3 aci$carry(ServerLevel w,LivingEntity t,Vec3 v,double n,Operation<Vec3> stock){
            return ScopedSwordHorn.carry(w,t,v,n,()->stock.call(w,t,v,n));
        }
        @WrapOperation(method="tickHorns",at=@At(value="INVOKE",ordinal=0,target=L+"teleportTo(DDD)V"),require=1)
        private static void aci$moveCaster(LivingEntity t,double x,double y,double z,Operation<Void> stock){
            ScopedSwordHorn.move(t,x,y,z,false,()->stock.call(t,x,y,z));
        }
        @WrapOperation(method="tickHorns",at=@At(value="INVOKE",ordinal=1,target=L+"teleportTo(DDD)V"),require=1)
        private static void aci$moveOriginal(LivingEntity t,double x,double y,double z,Operation<Void> stock){
            ScopedSwordHorn.move(t,x,y,z,true,()->stock.call(t,x,y,z));
        }
        @WrapOperation(method="tickHorns",at=@At(value="INVOKE",ordinal=0,target=L+"setDeltaMovement("+V+")V"),require=1)
        private static void aci$stopCaster(LivingEntity t,Vec3 v,Operation<Void> stock){
            if(ScopedSwordHorn.velocity(t,v,false))stock.call(t,v);
        }
        @WrapOperation(method="tickHorns",at=@At(value="INVOKE",ordinal=1,target=L+"setDeltaMovement("+V+")V"),require=1)
        private static void aci$stopOriginal(LivingEntity t,Vec3 v,Operation<Void> stock){
            if(ScopedSwordHorn.velocity(t,v,true))stock.call(t,v);
        }
        @WrapOperation(method="tickHorns",at=@At(value="FIELD",ordinal=0,opcode=Opcodes.PUTFIELD,target=L+"fallDistance:F"),require=1)
        private static void aci$resetCaster(LivingEntity t,float n,Operation<Void> stock){
            if(ScopedSwordHorn.fallWrite(t,n,false))stock.call(t,n);
        }
        @WrapOperation(method="tickHorns",at=@At(value="FIELD",ordinal=1,opcode=Opcodes.PUTFIELD,target=L+"fallDistance:F"),require=1)
        private static void aci$resetOriginal(LivingEntity t,float n,Operation<Void> stock){
            if(ScopedSwordHorn.fallWrite(t,n,true))stock.call(t,n);
        }
        @WrapOperation(method="tickHorns",at=@At(value="INVOKE",target=KIT+"push("+L+V+"D)V"),require=1)
        private static void aci$release(LivingEntity t,Vec3 v,double n,Operation<Void> stock){ScopedSwordHorn.push(t,v,n,()->stock.call(t,v,n));}
        @WrapOperation(method="startHorn",at=@At(value="INVOKE",target=KIT+"noFall("+L+"I)V"),require=1)
        private static void aci$startFall(LivingEntity t,int n,Operation<Void> stock){ScopedSwordHorn.noFall(t,n,false,()->stock.call(t,n));}
        @WrapOperation(method="tickHorns",at=@At(value="INVOKE",target=KIT+"noFall("+L+"I)V"),require=1)
        private static void aci$endFall(LivingEntity t,int n,Operation<Void> stock){ScopedSwordHorn.noFall(t,n,true,()->stock.call(t,n));}
    }
    @Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.DragonSlayerKit",remap=false)
    abstract static class Falls {
        @WrapOperation(method="noFall",at=@At(value="INVOKE",target="Ljava/util/Map;merge(Ljava/lang/Object;Ljava/lang/Object;Ljava/util/function/BiFunction;)Ljava/lang/Object;"),require=1)
        private static Object aci$merge(Map<?,?> map,Object id,Object end,BiFunction<?,?,?> combine,Operation<Object> stock,LivingEntity t,int n){
            return ScopedSwordHorn.merge(map,id,end,combine,t,n,(m,f)->stock.call(m,id,end,f));
        }
        @WrapOperation(method="noFall",at=@At(value="FIELD",opcode=Opcodes.PUTFIELD,target=L+"fallDistance:F"),require=1)
        private static void aci$reset(LivingEntity t,float n,Operation<Void> stock){if(ScopedSwordHorn.nativeFallReset(t,n))stock.call(t,n);}
        @WrapOperation(method="fallProtected",at=@At(value="INVOKE",target="Ljava/util/Map;get(Ljava/lang/Object;)Ljava/lang/Object;"),require=1)
        private static Object aci$read(Map<?,?> map,Object id,Operation<Object> stock,LivingEntity t){
            return ScopedSwordHorn.fallRead(t,id,()->stock.call(map,id));
        }
    }
    @Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.SplitMagicDamage",remap=false)
    abstract static class Split {
        @WrapOperation(method=SPLIT,at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/damage/TensuraDamageHelper;"+DOUBLE),require=1)
        private static boolean aci$split(Entity t,DamageSource a,float x,DamageSource b,float y,Operation<Boolean> stock){
            return ScopedSwordHorn.split(t,a,x,b,y,()->stock.call(t,a,x,b,y));
        }
    }
    @Pseudo @Mixin(targets="io.github.manasmods.tensura.damage.TensuraDamageHelper",remap=false)
    abstract static class Halves {
        @WrapOperation(method=DOUBLE,at=@At(value="FIELD",opcode=Opcodes.PUTFIELD,target=E+"invulnerableTime:I"),require=2)
        private static void aci$frames(Entity t,int n,Operation<Void> stock,Entity victim,DamageSource a,float x,DamageSource b,float y){
            if(ScopedSwordHorn.frames(t,n,a,b))stock.call(t,n);
        }
        @WrapOperation(method=DOUBLE,at=@At(value="INVOKE",target=E+"hurt("+D+"F)Z"),require=3)
        private static boolean aci$half(Entity t,DamageSource d,float n,Operation<Boolean> stock){
            return ScopedSwordHorn.half(t,d,n,()->stock.call(t,d,n));
        }
    }
    private ScopedSwordHornMixins(){}
}
