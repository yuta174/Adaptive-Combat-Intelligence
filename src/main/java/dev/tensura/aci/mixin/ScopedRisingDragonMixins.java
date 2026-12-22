package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import dev.tensura.aci.ScopedRisingDragon;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import java.util.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.injection.At;

public final class ScopedRisingDragonMixins {
    private static final String LIVING="Lnet/minecraft/world/entity/LivingEntity;";
    private static final String TICKER="Lcom/github/hvnbael/trnightmare/ability/battlewill/ArtServerTicker;";
    private static final String MOVEMENT=LIVING+"setDeltaMovement(DDD)V", DIRTY=LIVING+"hurtMarked:Z";
    @Pseudo @Mixin(targets=ScopedRisingDragon.TYPE,remap=false)
    abstract static class Skill implements ScopedRisingDragon.Woven {
        @WrapMethod(method="onPressed")
        private void aci$nativePress(ManasSkillInstance i,LivingEntity a,int key,int mode,Operation<Void> stock){
            if(ScopedRisingDragon.enter(a,i,key,mode))stock.call(i,a,key,mode);
        }
        @WrapOperation(method="onPressed",at=@At(value="INVOKE",target=
            "Lcom/github/hvnbael/trnightmare/ability/battlewill/BattlewillHelper;getTarget("+LIVING+"D)"+LIVING),require=1)
        private LivingEntity aci$nativeTarget(LivingEntity a,double d,Operation<LivingEntity> stock){
            return ScopedRisingDragon.ray(a,d,()->stock.call(a,d));
        }
        @WrapOperation(method="onPressed",at=@At(value="INVOKE",target=
            "Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy("+LIVING+"DD)Z"),require=1)
        private boolean aci$native5000Aura(LivingEntity a,double aura,double mp,Operation<Boolean> stock){
            return ScopedRisingDragon.debit(a,aura,mp,()->stock.call(a,aura,mp));
        }
        @WrapOperation(method="onPressed",at=@At(value="INVOKE",target=
            "Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;setCoolDown(II)V"),require=1)
        private void aci$nativeCooldown(ManasSkillInstance i,int cd,int mode,Operation<Void> stock,
            ManasSkillInstance input,LivingEntity a,int key,int inputMode){
            ScopedRisingDragon.cooldown(a,i,cd,mode,()->stock.call(i,cd,mode));
        }
        @WrapOperation(method="onPressed",at=@At(value="INVOKE",target=
            TICKER+"schedule(Lnet/minecraft/server/level/ServerLevel;ILjava/lang/Runnable;)V"),require=1)
        private void aci$nativeSchedule(ServerLevel w,int delay,Runnable run,Operation<Void> stock,
            ManasSkillInstance i,LivingEntity a,int key,int mode){
            ScopedRisingDragon.schedule(w,delay,run,a,()->stock.call(w,delay,run));
        }
        @WrapMethod(method="strike")
        private void aci$originalWindup(ManasSkillInstance i,LivingEntity a,LivingEntity t,int mode,Operation<Void> stock){
            if(ScopedRisingDragon.strike(a,t,i,mode))stock.call(i,a,t,mode);
        }
        @WrapOperation(method="strike",at=@At(value="FIELD",opcode=Opcodes.PUTFIELD,target=LIVING+"invulnerableTime:I"),require=1)
        private void aci$originalIFrame(LivingEntity t,int ticks,Operation<Void> stock){
            if(ScopedRisingDragon.iframe(t,ticks))stock.call(t,ticks);
        }
        @WrapOperation(method="strike",at=@At(value="INVOKE",target=LIVING+"hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"),require=1)
        private boolean aci$nativeFirstHurt(LivingEntity t,DamageSource d,float n,Operation<Boolean> stock){
            return ScopedRisingDragon.hurt(t,d,n,()->stock.call(t,d,n));
        }
        @WrapOperation(method="strike",at=@At(value="INVOKE",target=MOVEMENT),require=1)
        private void aci$nativeLaunch(LivingEntity t,double x,double y,double z,Operation<Void> stock){
            ScopedRisingDragon.launch(t,x,y,z,()->stock.call(t,x,y,z));
        }
        @WrapOperation(method="strike",at=@At(value="FIELD",opcode=Opcodes.PUTFIELD,target=DIRTY),require=1)
        private void aci$nativeLaunchDirty(LivingEntity t,boolean value,Operation<Void> stock){
            if(ScopedRisingDragon.dirty(t,value))stock.call(t,value);
        }
        @WrapOperation(method="strike",at=@At(value="INVOKE",target=TICKER+"juggle("+LIVING+LIVING+"I)V"),require=1)
        private void aci$nativeJuggleMark(LivingEntity a,LivingEntity t,int ticks,Operation<Void> stock){
            ScopedRisingDragon.juggle(a,t,ticks,()->stock.call(a,t,ticks));
        }
        @WrapMethod(method="onDamageEntity")
        private boolean aci$actualLaterHit(ManasSkillInstance i,LivingEntity a,LivingEntity t,DamageSource d,
            Changeable<?> amount,Operation<Boolean> stock){
            return ScopedRisingDragon.follow(i,a,t,d,amount,()->stock.call(i,a,t,d,amount));
        }
        @WrapOperation(method="onDamageEntity",at=@At(value="INVOKE",target=
            "Lio/github/manasmods/manascore/network/api/util/Changeable;set(Ljava/lang/Object;)V"),require=1)
        private void aci$nativeMultiplier(Changeable<?> c,Object amount,Operation<Void> stock){
            if(ScopedRisingDragon.amount(c,amount))stock.call(c,amount);
        }
        @WrapOperation(method="onDamageEntity",at=@At(value="INVOKE",target=MOVEMENT),require=1)
        private void aci$nativeFollowLift(LivingEntity t,double x,double y,double z,Operation<Void> stock){
            ScopedRisingDragon.lift(t,x,y,z,()->stock.call(t,x,y,z));
        }
        @WrapOperation(method="onDamageEntity",at=@At(value="FIELD",opcode=Opcodes.PUTFIELD,target=DIRTY),require=1)
        private void aci$nativeFollowDirty(LivingEntity t,boolean value,Operation<Void> stock){
            if(ScopedRisingDragon.followDirty(t,value))stock.call(t,value);
        }
    }
    @Pseudo @Mixin(targets=ScopedRisingDragon.TASK,remap=false)
    interface Task extends ScopedRisingDragon.NativeTask {
        @Override @Accessor("level") ServerLevel aci$risingLevel();
        @Override @Accessor("at") long aci$risingAt();
        @Override @Accessor("action") Runnable aci$risingAction();
    }
    @Pseudo @Mixin(targets=ScopedRisingDragon.TICKER,remap=false)
    abstract static class Ticker {
        @WrapOperation(method="schedule",at=@At(value="INVOKE",target="Ljava/util/List;add(Ljava/lang/Object;)Z"),require=1)
        private static boolean aci$actualTask(List<?> list,Object row,Operation<Boolean> stock){
            return ScopedRisingDragon.append(list,row,()->stock.call(list,row));
        }
        @WrapOperation(method="onServerTick",at=@At(value="INVOKE",target="Ljava/util/Iterator;next()Ljava/lang/Object;",ordinal=1),require=1)
        private static Object aci$dequeuedTask(Iterator<?> it,Operation<Object> stock,@Share("risingTask") LocalRef<Object> due){
            var row=stock.call(it);due.set(row);return row;
        }
        @WrapOperation(method="onServerTick",at=@At(value="INVOKE",target="Ljava/lang/Runnable;run()V"),require=1)
        private static void aci$actualDueCallback(Runnable action,Operation<Void> stock,ServerTickEvent.Post e,
            @Share("risingTask") LocalRef<Object> due){
            ScopedRisingDragon.runTask(due.get(),action,e.getServer(),()->stock.call(action));
        }
        @WrapMethod(method="onServerTick")
        private static void aci$nativeTick(ServerTickEvent.Post e,Operation<Void> stock){
            try{stock.call(e);}finally{ScopedRisingDragon.cleanup(e.getServer());}
        }
        @WrapOperation(method="juggle",at=@At(value="INVOKE",target="Ljava/util/Map;put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;"),require=1)
        private static Object aci$nativePairJuggle(Map<?,?> map,Object key,Object value,Operation<Object> stock,
            LivingEntity a,LivingEntity t,int ticks){
            return ScopedRisingDragon.put(map,key,value,a,t,ticks,()->stock.call(map,key,value));
        }
    }
    @Pseudo @Mixin(targets="io.github.manasmods.tensura.entity.template.TensuraTamableEntity",remap=false)
    abstract static class OriginalMelee {
        @WrapOperation(method="doHurtTarget(Lnet/minecraft/world/entity/Entity;F)Z",at=@At(value="INVOKE",target=
            "Lnet/minecraft/world/entity/Entity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"),require=1)
        private boolean aci$realLaterNativeMelee(Entity t,DamageSource d,float n,Operation<Boolean> stock){
            return ScopedRisingDragon.melee((LivingEntity)(Object)this,t,d,()->stock.call(t,d,n));
        }
    }
}
