package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import org.spongepowered.asm.mixin.Unique;
import dev.tensura.aci.CorrosionTickScope;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(targets="io.github.manasmods.tensura.effect.CorrosionEffect",remap=false)
abstract class CorrosionTickMixin {
    @Unique private static final ThreadLocal<CorrosionTickScope> aci$activeTick=new ThreadLocal<>();

    // Keep the scoped state outside generated wide-operand shims. Older supported
    // MixinExtras versions can reuse a shared ref slot for half of a double there.
    @WrapMethod(method="applyEffectTick")
    private boolean aci$scope(LivingEntity victim,int amplifier,Operation<Boolean> original){
        var outer=aci$activeTick.get();
        var current=new CorrosionTickScope(victim);
        aci$activeTick.set(current);
        try{return original.call(victim,amplifier);}
        finally{if(outer==null)aci$activeTick.remove();else aci$activeTick.set(outer);}
    }

    @WrapOperation(method="applyEffectTick",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;getEffect(Lnet/minecraft/core/Holder;)Lnet/minecraft/world/effect/MobEffectInstance;"))
    private MobEffectInstance aci$capture(LivingEntity victim,Holder<MobEffect> type,Operation<MobEffectInstance> original){
        var effect=original.call(victim,type);
        aci$activeTick.get().capture(effect);
        return effect;
    }

    @WrapOperation(method="applyEffectTick",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private boolean aci$health(LivingEntity victim,DamageSource source,float amount,Operation<Boolean> original){
        return aci$activeTick.get().mayDamage(victim,source,amount)&&original.call(victim,source,amount);
    }

    // Tensura loops over every equipped slot even if its health hit was rejected.
    // A native hit or earlier item callback can revoke authority before the next mutation.
    @WrapOperation(method="applyEffectTick",at=@At(value="INVOKE",target="Lnet/minecraft/world/item/ItemStack;hurtAndBreak(ILnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/EquipmentSlot;)V"))
    private void aci$wear(ItemStack current,int damage,LivingEntity victim,EquipmentSlot slot,Operation<Void> original){
        if(aci$activeTick.get().mayWear(victim,damage,slot,current))
            original.call(current,damage,victim,slot);
    }

    @WrapOperation(method="applyEffectTick",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;playSound(Lnet/minecraft/world/entity/player/Player;DDDLnet/minecraft/sounds/SoundEvent;Lnet/minecraft/sounds/SoundSource;FF)V"))
    private void aci$sound(Level world,Player player,double x,double y,double z,SoundEvent sound,SoundSource category,
            float volume,float pitch,Operation<Void> original){
        if(aci$activeTick.get().mayCue())original.call(world,player,x,y,z,sound,category,volume,pitch);
    }

    @WrapOperation(method="applyEffectTick",at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;sendParticles(Lnet/minecraft/core/particles/ParticleOptions;DDDIDDDD)I"))
    private int aci$particles(ServerLevel world,ParticleOptions particles,double x,double y,double z,int count,
            double dx,double dy,double dz,double speed,Operation<Integer> original){
        return aci$activeTick.get().mayCue()?original.call(world,particles,x,y,z,count,dx,dy,dz,speed):0;
    }
}
