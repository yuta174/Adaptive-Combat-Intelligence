package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import dev.tensura.aci.NightmaresQueuedFields;
import java.util.List;
import java.util.Iterator;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Redirect;

@Pseudo
@Mixin(targets=NightmaresQueuedFields.POISON,remap=false)
public abstract class NightmaresMiasmaFieldMixin {
    @Redirect(method="startField",at=@At(value="INVOKE",target="Ljava/util/List;add(Ljava/lang/Object;)Z"))
    private static boolean aci$track(List<Object> queue,Object record,ServerLevel level,LivingEntity caster,
                                     DamageSource source,int kind,Vec3 center,double radius,int duration){
        return NightmaresQueuedFields.queue(true,kind,radius,(NightmaresQueuedFields.FieldAccess)record,level,caster,source,center,duration,
            ()->queue.add(record));
    }
    @WrapOperation(method="tickFields",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/water/poison/PoisonMagic$Field;level()Lnet/minecraft/server/level/ServerLevel;",ordinal=0))
    private static ServerLevel aci$current(@Coerce Object field,Operation<ServerLevel> call,
                                          @Share("aci$field") LocalRef<NightmaresQueuedFields.Commit> current){
        current.set(((NightmaresQueuedFields.FieldAccess)field).aci$commit());
        return call.call(field);
    }
    @WrapOperation(method="tickFields",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;isAlive()Z"))
    private static boolean aci$keep(LivingEntity caster,Operation<Boolean> call,
                                    @Share("aci$field") LocalRef<NightmaresQueuedFields.Commit> current){
        return current.get()==null?call.call(caster):current.get().alive();
    }
    @WrapOperation(method="tickFields",at=@At(value="INVOKE",target="Ljava/util/Iterator;remove()V"))
    private static void aci$retire(Iterator<?> queue,Operation<Void> call,
                                      @Share("aci$field") LocalRef<NightmaresQueuedFields.Commit> current){
        call.call(queue);
        NightmaresQueuedFields.retire(current.get());
    }
    @WrapOperation(method="tickFields",at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private static <T extends Entity> List<T> aci$onlyTarget(ServerLevel level,Class<T> type,AABB box,Predicate<? super T> predicate,
                                         Operation<List<T>> call,@Share("aci$field") LocalRef<NightmaresQueuedFields.Commit> current){
        var c=current.get();
        if(c==null)return call.call(level,type,box,predicate);
        var target=c.target();
        return type.isInstance(target)&&c.allows(target)&&box.intersects(target.getBoundingBox())&&predicate.test(type.cast(target))
            ?List.of(type.cast(target)):List.of();
    }
    @WrapOperation(method="tickFields",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/water/poison/PoisonMagic;hurt(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private static boolean aci$hit(LivingEntity target,DamageSource source,float damage,Operation<Boolean> call,
                                   @Share("aci$field") LocalRef<NightmaresQueuedFields.Commit> current){
        var c=current.get();
        return c==null?call.call(target,source,damage):c.damage(target,source,damage,()->call.call(target,source,damage));
    }
    @WrapOperation(method="tickFields",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z"))
    private static boolean aci$status(LivingEntity target,MobEffectInstance status,Entity caster,Operation<Boolean> call,
                                      @Share("aci$field") LocalRef<NightmaresQueuedFields.Commit> current){
        var c=current.get();
        if(c==null)return call.call(target,status,caster);
        if(!(caster instanceof LivingEntity living))return false;
        boolean changed=c.statusWrite(target,status,living,()->call.call(target,status,caster));
        if(changed)c.credit();
        return changed;
    }
    @WrapOperation(method="tickFields",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/water/poison/PoisonMagic;poison(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/LivingEntity;)V"))
    private static void aci$poison(LivingEntity target,LivingEntity caster,Operation<Void> call,
                                   @Share("aci$field") LocalRef<NightmaresQueuedFields.Commit> current){
        var c=current.get();
        if(c==null)call.call(target,caster);
        else c.poison(target,caster,()->call.call(target,caster));
    }
    // Native kind 2 operations only pass for the separately admitted Acid Rain record.
    @WrapOperation(method="tickFields",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/water/poison/PoisonMagic;corrode(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/LivingEntity;)V"))
    private static void aci$unmarkedCorrosion(LivingEntity target,LivingEntity caster,Operation<Void> call,
                                             @Share("aci$field") LocalRef<NightmaresQueuedFields.Commit> current){
        var c=current.get();
        if(c==null)call.call(target,caster);else c.corrode(target,caster,()->call.call(target,caster));
    }
    @WrapOperation(method="corrode",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z"))
    private static boolean aci$nativeAcidEffect(LivingEntity target,MobEffectInstance effect,Entity caster,Operation<Boolean> call){
        return NightmaresQueuedFields.nativeAcidEffect(target,effect,caster,()->call.call(target,effect,caster));
    }
    @WrapOperation(method="tickFields",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/earth/steel/SteelMagic;shredArmor(Lnet/minecraft/world/entity/LivingEntity;I)V"))
    private static void aci$unmarkedArmor(LivingEntity target,int amount,Operation<Void> call,
                                         @Share("aci$field") LocalRef<NightmaresQueuedFields.Commit> current){
        var c=current.get();
        if(c==null)call.call(target,amount);else c.armor(target,amount,()->call.call(target,amount));
    }
    @WrapOperation(method="poison",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z"))
    private static boolean aci$nativePoisonEffect(LivingEntity target,MobEffectInstance effect,Entity caster,Operation<Boolean> call){
        return NightmaresQueuedFields.nativePoisonEffect(target,effect,caster,()->call.call(target,effect,caster));
    }
    @WrapOperation(method="tickFields",at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;playSound(Lnet/minecraft/world/entity/player/Player;DDDLnet/minecraft/sounds/SoundEvent;Lnet/minecraft/sounds/SoundSource;FF)V"))
    private static void aci$sound(ServerLevel level,Player except,double x,double y,double z,SoundEvent sound,SoundSource category,
                                  float volume,float pitch,Operation<Void> call,
                                  @Share("aci$field") LocalRef<NightmaresQueuedFields.Commit> current){
        if(current.get()==null||current.get().sound())call.call(level,except,x,y,z,sound,category,volume,pitch);
    }
}
