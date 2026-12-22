package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.datafixers.util.Pair;
import dev.tensura.aci.ScopedHaemalCrown;
import dev.tensura.aci.ScopedCrimsonThorns;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.damage.TensuraDamageHelper;
import io.github.manasmods.tensura.entity.magic.MagicCircle;
import io.github.manasmods.tensura.entity.variant.MagicCircleVariant;
import java.util.Map;
import java.util.Set;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.blood.BloodRite$Crown",remap=false)
interface ScopedHaemalCrownRecordMixin extends ScopedHaemalCrown.NativeCrown {
    @Override @Accessor("level") ServerLevel aci$world();
    @Override @Accessor("caster") LivingEntity aci$caster();
    @Override @Accessor("until") long aci$until();
    @Override @Accessor("paid") Set<ResourceLocation> aci$paid();
}

@Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.blood.BloodRite",remap=false)
abstract class ScopedHaemalCrownRiteMixin {
    @WrapOperation(method="crown",at=@At(value="INVOKE",target="Ljava/util/Map;put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;"),require=1)
    private static Object aci$record(Map<?,?> m,Object key,Object row,Operation<Object> original,ServerLevel w,LivingEntity a,long seed){
        return ScopedHaemalCrown.store(m,key,row,w,a,()->original.call(m,key,row));
    }
    @WrapMethod(method="crownCost")
    private static Boolean aci$nativeHealthConversion(LivingEntity a,ManasSkillInstance i,double ap,double mp,Operation<Boolean> original){
        return ScopedHaemalCrown.conversion(a,i,ap,mp,()->original.call(a,i,ap,mp));
    }
    @WrapOperation(method="crownCost",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/blood/BloodRite;spill(Lnet/minecraft/world/entity/LivingEntity;F)V"),require=1)
    private static void aci$actualConvertedDebit(LivingEntity a,float hp,Operation<Void> original){
        ScopedHaemalCrown.conversionSpill(a,hp,()->original.call(a,hp));
    }
    @WrapOperation(method="crownCost",at=@At(value="INVOKE",target="Ljava/util/Set;add(Ljava/lang/Object;)Z"),require=1)
    private static boolean aci$ownNativePaidSkillSet(Set<?> s,Object key,Operation<Boolean> original){
        return ScopedHaemalCrown.paidRecord(s,key,()->original.call(s,key));
    }
    @WrapMethod(method="tickCrowns")
    private static void aci$revokeBeforeStockCrownClock(MinecraftServer server,Operation<Void> original){
        ScopedHaemalCrown.beforeTick(server);
        try{original.call(server);}finally{ScopedHaemalCrown.afterTick(server);}
    }
}

@Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.event.BloodRiteHandler",remap=false)
abstract class ScopedHaemalCrownBoostMixin {
    @WrapOperation(method="onCrownedDamage",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/blood/BloodRite;crownBoost(Lnet/minecraft/world/damagesource/DamageSource;F)F"),require=1)
    private static float aci$boostOnlyNativeThorns(DamageSource s,float raw,Operation<Float> original,LivingIncomingDamageEvent e){
        return ScopedHaemalCrown.boost(e.getEntity(),s,raw,n->original.call(s,n));
    }
}

@Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.blood.AbstractBloodRiteMagic",remap=false)
abstract class ScopedHaemalCrownWindupMixin {
    @WrapOperation(method="onHeld",at=@At(value="INVOKE",target="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;getOrCreateTag()Lnet/minecraft/nbt/CompoundTag;"),require=1)
    private CompoundTag aci$noOwnedCosmeticTag(ManasSkillInstance i,Operation<CompoundTag> original,ManasSkillInstance actual,LivingEntity a,int age,int mode){
        return i==actual&&ScopedHaemalCrown.hideWindup(a,i,mode)?new CompoundTag():original.call(i);
    }
    @WrapOperation(method="onHeld",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/entity/magic/MagicCircle;castMagicCircle(FILio/github/manasmods/tensura/entity/variant/MagicCircleVariant;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/nbt/CompoundTag;FLnet/minecraft/world/phys/Vec3;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;ILcom/mojang/datafixers/util/Pair;)Lio/github/manasmods/tensura/entity/magic/MagicCircle;"),require=1)
    private MagicCircle aci$omitOnlyTheOptionalOwnedCircle(float size,int lifetime,MagicCircleVariant variant,LivingEntity a,CompoundTag tag,float f,Vec3 offset,ManasSkillInstance i,int mode,Pair<?,?> quote,Operation<MagicCircle> original){
        return ScopedHaemalCrown.hideWindup(a,i,mode)?null:original.call(size,lifetime,variant,a,tag,f,offset,i,mode,quote);
    }
}

@Mixin(value=TensuraDamageHelper.class,remap=false)
abstract class ScopedHaemalCrownDamageMixin {
    @WrapOperation(method="hurtDouble(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/damagesource/DamageSource;FLnet/minecraft/world/damagesource/DamageSource;F)Z",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/Entity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"),require=3)
    private static boolean aci$lateOriginalDamage(Entity t,DamageSource s,float raw,Operation<Boolean> original){
        return ScopedCrimsonThorns.crownNativePart(t,s,raw,()->original.call(t,s,raw));
    }
}

