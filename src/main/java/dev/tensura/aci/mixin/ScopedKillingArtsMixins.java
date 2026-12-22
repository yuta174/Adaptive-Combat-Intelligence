package dev.tensura.aci.mixin;

import com.github.hvnbael.trnightmare.ability.battlewill.killingarts.DraconicBurstArt;
import com.github.hvnbael.trnightmare.config.ability.battlewill.NightmareBattlewillConfig;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedKillingArts;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import java.util.*;
import java.util.function.Predicate;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.*;
import net.minecraft.world.phys.*;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

public final class ScopedKillingArtsMixins {
    private static final String L="Lnet/minecraft/world/entity/LivingEntity;",V="Lnet/minecraft/world/phys/Vec3;",
        I="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;",
        D="Lnet/minecraft/world/damagesource/DamageSource;",
        ADD="Ljava/util/List;add(Ljava/lang/Object;)Z",NEXT="Ljava/util/Iterator;next()Ljava/lang/Object;",
        PAY="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy("+L+I+"I)Z",
        FIND="Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;",
        CLIP="Lnet/minecraft/server/level/ServerLevel;clip(Lnet/minecraft/world/level/ClipContext;)Lnet/minecraft/world/phys/BlockHitResult;",
        FIRE="Lcom/github/hvnbael/trnightmare/ability/battlewill/killingarts/BurningBulletArt;fire(Lcom/github/hvnbael/trnightmare/ability/battlewill/killingarts/BurningBulletArt$Barrage;Lcom/github/hvnbael/trnightmare/config/ability/battlewill/NightmareBattlewillConfig$KillingArts;)V",
        RELEASE="Lcom/github/hvnbael/trnightmare/ability/battlewill/killingarts/DraconicBurstArt;release(Lcom/github/hvnbael/trnightmare/ability/battlewill/killingarts/DraconicBurstArt$Charge;)V",
        GRIEF="Lcom/github/hvnbael/trnightmare/ability/skill/ultimate/TrueDragonGrief;allowed(Lnet/minecraft/world/level/Level;)Z";
    @Pseudo @Mixin(targets=ScopedKillingArts.BULLET_TYPE+"$Barrage",remap=false)
    abstract static class Barrage implements ScopedKillingArts.Barrage {
        @Accessor("level") public abstract ServerLevel aci$level();
        @Accessor("user") public abstract LivingEntity aci$user();
        @Accessor("cooldownHolder") public abstract ManasSkillInstance aci$cooldown();
        @Accessor("cooldownMode") public abstract int aci$cooldownMode();
        @Accessor("punchesLeft") public abstract int aci$punches();
        @Accessor("wait") public abstract int aci$wait();
        @Accessor("target") public abstract LivingEntity aci$target();
        @Accessor("source") public abstract DamageSource aci$source();
    }
    @Pseudo @Mixin(targets=ScopedKillingArts.BULLET_TYPE+"$Bullet",remap=false)
    abstract static class Shot implements ScopedKillingArts.Shot {
        @Accessor("level") public abstract ServerLevel aci$level();
        @Accessor("owner") public abstract LivingEntity aci$user();
        @Accessor("source") public abstract DamageSource aci$source();
        @Accessor("damage") public abstract float aci$damage();
        @Accessor("velocity") public abstract Vec3 aci$velocity();
        @Accessor("pos") public abstract Vec3 aci$position();
        @Accessor("ticksLeft") public abstract int aci$life();
    }
    @Pseudo @Mixin(targets=ScopedKillingArts.BURST_TYPE+"$Charge",remap=false)
    abstract static class Charge implements ScopedKillingArts.Charge {
        @Accessor("level") public abstract ServerLevel aci$level();
        @Accessor("user") public abstract LivingEntity aci$user();
        @Accessor("art") public abstract ManasSkillInstance aci$art();
        @Accessor("artMode") public abstract int aci$artMode();
        @Accessor("style") public abstract ManasSkillInstance aci$style();
        @Accessor("styleMode") public abstract int aci$styleMode();
        @Accessor("ticksLeft") public abstract int aci$charge();
    }
    @Pseudo @Mixin(targets=ScopedKillingArts.BULLET_TYPE,remap=false)
    abstract static class Bullet implements ScopedKillingArts.Woven {
        @WrapMethod(method="perform")
        private void aci$press(ManasSkillInstance i,LivingEntity a,int m,ManasSkillInstance style,int sm,Operation<Void> stock){
            ScopedKillingArts.perform(ScopedKillingArts.BULLET,i,a,m,style,sm,()->stock.call(i,a,m,style,sm));
        }
        @WrapOperation(method="perform",at=@At(value="INVOKE",target=PAY),require=1)
        private boolean aci$pay(LivingEntity a,ManasSkillInstance i,int m,Operation<Boolean> stock){
            return ScopedKillingArts.pay(a,i,m,()->stock.call(a,i,m));
        }
        @WrapOperation(method="perform",at=@At(value="INVOKE",target=ADD),require=1)
        private boolean aci$enqueue(List<?> store,Object r,Operation<Boolean> stock){
            return ScopedKillingArts.root(store,r,()->stock.call(store,r));
        }
        @WrapOperation(method="perform",at=@At(value="INVOKE",target=
            "Lio/github/manasmods/tensura/util/ObjectSelectionHelper;getTargetingEntity(Ljava/lang/Class;"+L+"DDZZZ)Lnet/minecraft/world/entity/Entity;"),require=1)
        private Entity aci$target(Class<?> type,LivingEntity a,double range,double width,boolean w,boolean x,boolean y,Operation<Entity> stock){
            return (Entity)ScopedKillingArts.selected(a,()->stock.call(type,a,range,width,w,x,y));
        }
        @WrapOperation(method="perform",at=@At(value="INVOKE",target=I+"addMasteryPoint("+L+")V"),require=1)
        private void aci$learn(ManasSkillInstance i,LivingEntity a,Operation<Void> stock){
            if(ScopedKillingArts.mastery(a,i))stock.call(i,a);
        }
        @WrapMethod(method="tickBarrages")
        private static void aci$barrages(MinecraftServer server,Operation<Void> stock){
            ScopedKillingArts.scanner(server,false,()->stock.call(server));
        }
        @WrapMethod(method="tickBullets")
        private static void aci$bullets(MinecraftServer server,Operation<Void> stock){
            ScopedKillingArts.scanner(server,true,()->stock.call(server));
        }
        @WrapOperation(method="tickBarrages",at=@At(value="INVOKE",target=NEXT),require=1)
        private static Object aci$root(Iterator<?> r,Operation<Object> stock){return ScopedKillingArts.nextRoot(stock.call(r));}
        @WrapOperation(method="tickBullets",at=@At(value="INVOKE",target=NEXT,ordinal=0),require=1)
        private static Object aci$shot(Iterator<?> r,Operation<Object> stock){return ScopedKillingArts.nextBullet(stock.call(r));}
        @WrapOperation(method="tickBarrages",at=@At(value="INVOKE",target=FIRE),require=1)
        private static void aci$fire(@Coerce Object row,NightmareBattlewillConfig.KillingArts cfg,Operation<Void> stock){
            ScopedKillingArts.fire(row,()->stock.call(row,cfg));
        }
        @WrapOperation(method="tickBarrages",at=@At(value="INVOKE",target=I+"setCoolDown(II)V"),require=1)
        private static void aci$cool(ManasSkillInstance i,int cd,int m,Operation<Void> stock){
            ScopedKillingArts.cooldown(i,cd,m,()->stock.call(i,cd,m));
        }
        @WrapOperation(method="fire",at=@At(value="INVOKE",target=ADD),require=1)
        private static boolean aci$addBullet(List<?> store,Object r,Operation<Boolean> stock){
            return ScopedKillingArts.bullet(store,r,()->stock.call(store,r));
        }
        @WrapOperation(method="tickBullets",at=@At(value="INVOKE",target=CLIP),require=1)
        private static BlockHitResult aci$clip(ServerLevel w,ClipContext c,Operation<BlockHitResult> stock){
            return ScopedKillingArts.clip(w,c,()->stock.call(w,c));
        }
        @WrapOperation(method="tickBullets",at=@At(value="INVOKE",target=FIND),require=1)
        private static <T extends LivingEntity> List<T> aci$query(ServerLevel w,Class<T> type,AABB box,Predicate<? super T> p,Operation<List<T>> stock){
            return ScopedKillingArts.query(w,type,box,p,()->stock.call(w,type,box,p));
        }
        @WrapOperation(method="tickBullets",at=@At(value="FIELD",opcode=Opcodes.PUTFIELD,target=L+"invulnerableTime:I"),require=1)
        private static void aci$reset(LivingEntity t,int n,Operation<Void> stock){if(ScopedKillingArts.reset(t,n))stock.call(t,n);}
        @WrapOperation(method="tickBullets",at=@At(value="INVOKE",target=L+"hurt("+D+"F)Z"),require=1)
        private static boolean aci$hit(LivingEntity t,DamageSource d,float n,Operation<Boolean> stock){
            return ScopedKillingArts.hit(t,d,n,()->stock.call(t,d,n));
        }
        @WrapOperation(method="tickBullets",at=@At(value="INVOKE",target=L+"igniteForSeconds(F)V"),require=1)
        private static void aci$ignite(LivingEntity t,float sec,Operation<Void> stock){
            ScopedKillingArts.ignite(t,sec,()->stock.call(t,sec));
        }
    }
    @Pseudo @Mixin(targets=ScopedKillingArts.BURST_TYPE,remap=false)
    abstract static class Burst implements ScopedKillingArts.Woven {
        @WrapMethod(method="perform")
        private void aci$press(ManasSkillInstance i,LivingEntity a,int m,ManasSkillInstance style,int sm,Operation<Void> stock){
            ScopedKillingArts.perform(ScopedKillingArts.BURST,i,a,m,style,sm,()->stock.call(i,a,m,style,sm));
        }
        @WrapOperation(method="perform",at=@At(value="INVOKE",target=PAY),require=1)
        private boolean aci$pay(LivingEntity a,ManasSkillInstance i,int m,Operation<Boolean> stock){
            return ScopedKillingArts.pay(a,i,m,()->stock.call(a,i,m));
        }
        @WrapOperation(method="perform",at=@At(value="INVOKE",target=ADD),require=1)
        private boolean aci$enqueue(List<?> store,Object r,Operation<Boolean> stock){
            return ScopedKillingArts.root(store,r,()->stock.call(store,r));
        }
        @WrapMethod(method="tickAll")
        private static void aci$tick(MinecraftServer server,Operation<Void> stock){
            ScopedKillingArts.scanner(server,false,()->stock.call(server));
        }
        @WrapOperation(method="tickAll",at=@At(value="INVOKE",target=RELEASE),require=1)
        private static void aci$release(DraconicBurstArt art,@Coerce Object r,Operation<Void> stock){
            ScopedKillingArts.release(r,()->stock.call(art,r));
        }
        @WrapOperation(method="release",at=@At(value="INVOKE",target=FIND),require=1)
        private <T extends LivingEntity> List<T> aci$query(ServerLevel w,Class<T> type,AABB box,Predicate<? super T> p,Operation<List<T>> stock){
            return ScopedKillingArts.query(w,type,box,p,()->stock.call(w,type,box,p));
        }
        @WrapOperation(method="release",at=@At(value="FIELD",opcode=Opcodes.PUTFIELD,target=L+"invulnerableTime:I"),require=1)
        private void aci$reset(LivingEntity t,int n,Operation<Void> stock){if(ScopedKillingArts.reset(t,n))stock.call(t,n);}
        @WrapOperation(method="release",at=@At(value="INVOKE",target=L+"hurt("+D+"F)Z"),require=1)
        private boolean aci$hit(LivingEntity t,DamageSource d,float n,Operation<Boolean> stock){
            return ScopedKillingArts.hit(t,d,n,()->stock.call(t,d,n));
        }
        @WrapOperation(method="release",at=@At(value="INVOKE",target=L+"setDeltaMovement("+V+")V"),require=1)
        private void aci$move(LivingEntity t,Vec3 displacement,Operation<Void> stock){
            ScopedKillingArts.movement(t,displacement,()->stock.call(t,displacement));
        }
        @WrapOperation(method="release",at=@At(value="FIELD",opcode=Opcodes.PUTFIELD,target=L+"hurtMarked:Z"),require=1)
        private void aci$sync(LivingEntity t,boolean moved,Operation<Void> stock){
            if(ScopedKillingArts.impulse(t,moved))stock.call(t,moved);
        }
        @WrapOperation(method="release",at=@At(value="INVOKE",target=GRIEF),require=1)
        private boolean aci$grief(Level w,Operation<Boolean> stock){return ScopedKillingArts.grief(()->stock.call(w));}
        @WrapOperation(method="release",at=@At(value="INVOKE",target=I+"setCoolDown(II)V"),require=1)
        private void aci$cool(ManasSkillInstance i,int cd,int m,Operation<Void> stock){
            ScopedKillingArts.cooldown(i,cd,m,()->stock.call(i,cd,m));
        }
        @WrapOperation(method="release",at=@At(value="INVOKE",target=I+"addMasteryPoint("+L+")V"),require=1)
        private void aci$learn(ManasSkillInstance i,LivingEntity a,Operation<Void> stock){
            if(ScopedKillingArts.mastery(a,i))stock.call(i,a);
        }
    }
    private ScopedKillingArtsMixins(){}
}
