package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import dev.tensura.aci.ScopedDarknessPair;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import java.util.*;
import java.util.function.Predicate;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;

public final class ScopedDarknessPairTimingMixins {
    private static final String STOCK_HURT="Lcom/github/hvnbael/trnightmare/ability/magic/dark/DarknessMagic;hurt(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;F)Z";
    private static final String MAP_PUT="Ljava/util/Map;put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;";
    private static final String COOLDOWN="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;setCoolDown(II)V";
    private static final String DIRTY="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;markDirty()V";
    @Pseudo @Mixin(targets=ScopedDarknessPair.REALM_CLASS,remap=false)
    static abstract class Realm {
        @WrapOperation(method="cast",at=@At(value="INVOKE",target=MAP_PUT),require=1)
        private Object aci$realRealm(Map<?,?> map,Object key,Object row,Operation<Object> stock,
            ServerLevel w,ManasSkillInstance i,LivingEntity a,int mode){
            return ScopedDarknessPair.admit(ScopedDarknessPair.REALM,map,key,row,a,()->stock.call(map,key,row));
        }
        @WrapOperation(method="tickAll",at=@At(value="INVOKE",target=
            "Lcom/github/hvnbael/trnightmare/ability/magic/dark/SlashingRealmMagic;tickRealm(Lcom/github/hvnbael/trnightmare/ability/magic/dark/SlashingRealmMagic$Realm;J)V"),require=1)
        private static void aci$realmTick(@Coerce Object row,long remaining,Operation<Void> stock){
            ScopedDarknessPair.realmTick(row,()->stock.call(row,remaining));
        }
        @WrapOperation(method="tickRealm",at=@At(value="INVOKE",target=
            "Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"),require=2)
        private static <E extends Entity> List<E> aci$realmPair(ServerLevel w,Class<E> k,AABB b,Predicate<? super E> p,Operation<List<E>> stock){
            return ScopedDarknessPair.realmQuery(w,k,b,p,test->stock.call(w,k,b,test));
        }
        @WrapOperation(method="tickRealm",at=@At(value="INVOKE",target=STOCK_HURT),require=1)
        private static boolean aci$realmCut(LivingEntity t,DamageSource d,float n,Operation<Boolean> stock){
            return ScopedDarknessPair.realmDamage(t,d,n,()->stock.call(t,d,n));
        }
        @WrapOperation(method="end",at=@At(value="INVOKE",target=COOLDOWN),require=1)
        private static void aci$realmCooldown(ManasSkillInstance i,int cd,int mode,Operation<Void> stock,@Coerce Object row){
            if(ScopedDarknessPair.cooldown(row,i,cd,mode))stock.call(i,cd,mode);
        }
        @WrapOperation(method="end",at=@At(value="INVOKE",target=DIRTY),require=1)
        private static void aci$realmDirty(ManasSkillInstance i,Operation<Void> stock,@Coerce Object row){
            if(ScopedDarknessPair.dirty(row,i))stock.call(i);
        }
    }
    @Pseudo @Mixin(targets=ScopedDarknessPair.BLADE_CLASS,remap=false)
    static abstract class Blade {
        @WrapOperation(method="cast",at=@At(value="INVOKE",target=MAP_PUT),require=1)
        private Object aci$realBlade(Map<?,?> map,Object key,Object row,Operation<Object> stock,
            ServerLevel w,ManasSkillInstance i,LivingEntity a,int mode){
            return ScopedDarknessPair.admit(ScopedDarknessPair.BLADE,map,key,row,a,()->stock.call(map,key,row));
        }
        @WrapMethod(method="onIncomingDamage")
        private static void aci$bladeReaction(LivingIncomingDamageEvent e,Operation<Void> stock){
            ScopedDarknessPair.reaction(e,()->stock.call(e));
        }
        @WrapOperation(method="onIncomingDamage",at=@At(value="INVOKE",target=
            "Lio/github/manasmods/tensura/damage/TensuraDamageSource;tensura$setBarrierBypassLevel(F)Lnet/minecraft/world/damagesource/DamageSource;"),require=1)
        private static DamageSource aci$bladeBypass(TensuraDamageSource d,float n,Operation<DamageSource> stock){
            return ScopedDarknessPair.barrier(d,n,()->stock.call(d,n));
        }
        @WrapOperation(method="onIncomingDamage",at=@At(value="INVOKE",target="Ljava/util/List;add(Ljava/lang/Object;)Z"),require=1)
        private static boolean aci$bladeQueue(List<?> collection,Object row,Operation<Boolean> stock){
            return ScopedDarknessPair.queue(collection,row,()->stock.call(collection,row));
        }
        @WrapMethod(method="tickAll")
        private static void aci$bladeTick(MinecraftServer s,Operation<Void> stock){ScopedDarknessPair.bladeTick(s,()->stock.call(s));}
        @WrapOperation(method="tickAll",at=@At(value="INVOKE",target="Ljava/util/Iterator;next()Ljava/lang/Object;",ordinal=0),require=1)
        private static Object aci$bladeBonusRow(Iterator<?> it,Operation<Object> stock,@Share("darkBonusRow") LocalRef<Object> record){
            var row=stock.call(it);record.set(row);return row;
        }
        @WrapOperation(method="tickAll",at=@At(value="INVOKE",target="Ljava/util/Iterator;next()Ljava/lang/Object;",ordinal=1),require=1)
        private static Object aci$bladeCurrentRow(Iterator<?> it,Operation<Object> stock){
            return ScopedDarknessPair.bladeRow(stock.call(it));
        }
        @WrapOperation(method="tickAll",at=@At(value="INVOKE",target=STOCK_HURT),require=1)
        private static boolean aci$bladeBonus(LivingEntity t,DamageSource d,float n,Operation<Boolean> stock,@Share("darkBonusRow") LocalRef<Object> record){
            return ScopedDarknessPair.bonus(record.get(),t,d,n,()->stock.call(t,d,n));
        }
        @WrapOperation(method="tickAll",at=@At(value="INVOKE",target=COOLDOWN),require=1)
        private static void aci$bladeCooldown(ManasSkillInstance i,int cd,int mode,Operation<Void> stock){
            if(ScopedDarknessPair.cooldown(null,i,cd,mode))stock.call(i,cd,mode);
        }
        @WrapOperation(method="tickAll",at=@At(value="INVOKE",target=DIRTY),require=1)
        private static void aci$bladeDirty(ManasSkillInstance i,Operation<Void> stock){
            if(ScopedDarknessPair.dirty(null,i))stock.call(i);
        }
    }
    @Pseudo @Mixin(targets="io.github.manasmods.tensura.entity.template.TensuraTamableEntity",remap=false)
    static abstract class OriginalMelee {
        @WrapOperation(method="doHurtTarget(Lnet/minecraft/world/entity/Entity;F)Z",at=@At(value="INVOKE",target=
            "Lnet/minecraft/world/entity/Entity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"),require=1)
        private boolean aci$realOriginalMelee(Entity t,DamageSource source,float amount,Operation<Boolean> stock){
            return ScopedDarknessPair.nativeMelee((LivingEntity)(Object)this,t,source,amount,()->stock.call(t,source,amount));
        }
    }
}
