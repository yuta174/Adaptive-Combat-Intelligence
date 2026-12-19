package dev.tensura.aci.mixin;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmareTimeMagicConfig;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedTime;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Pseudo
@Mixin(targets=ScopedTime.TIME,remap=false)
public abstract class ScopedTimeEntropyEffectsMixin {
    private static final String OWN="Lcom/github/hvnbael/trnightmare/ability/magic/time/TimeMagic";
    @Inject(method="startEntropy",at=@At("HEAD"),cancellable=true)
    private static void aci$keepIncumbent(ServerLevel w,LivingEntity a,LivingEntity t,DamageSource d,float scale,long seed,CallbackInfo ci){
        if(!ScopedTime.beforeAging(a,t))ci.cancel();
    }
    @WrapOperation(method="startEntropy",at=@At(value="INVOKE",target="Ljava/util/List;add(Ljava/lang/Object;)Z"))
    private static boolean aci$queue(List<Object> records,Object r,Operation<Boolean> stock,
                                    ServerLevel w,LivingEntity a,LivingEntity t,DamageSource d,float scale,long seed){
        return ScopedTime.admit(w,a,t,d,scale,r,()->stock.call(records,r));
    }
    @Inject(method="tickAging",at=@At("HEAD"))
    private static void aci$retire(MinecraftServer s,CallbackInfo ci){ScopedTime.prune(s);}
    @WrapOperation(method="tickAging",at=@At(value="INVOKE",target=OWN+";ageOnce("+OWN+"$Aging;Lcom/github/hvnbael/trnightmare/config/ability/magic/NightmareTimeMagicConfig$Entropy;)V"))
    private static void aci$ownedPulse(@Coerce Object r,NightmareTimeMagicConfig.Entropy settings,Operation<Void> stock){
        ScopedTime.actualAge(r,()->stock.call(r,settings));
    }
    @WrapOperation(method="ageOnce",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/SplitMagicDamage;hurt(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;FZ)Z"))
    private static boolean aci$ageDamage(LivingEntity t,DamageSource d,float hit,boolean mode,Operation<Boolean> stock){
        return ScopedTime.damage(t,d,hit,()->stock.call(t,d,hit,mode));
    }
    @WrapOperation(method="ageOnce",at=@At(value="INVOKE",target="Lnet/minecraft/world/item/ItemStack;hurtAndBreak(ILnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/EquipmentSlot;)V"))
    private static void aci$wear(ItemStack s,int amount,LivingEntity t,EquipmentSlot slot,Operation<Void> stock){
        if(ScopedTime.mutable(t))stock.call(s,amount,t,slot);
    }
    @WrapOperation(method="ageOnce",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;removeEffect(Lnet/minecraft/core/Holder;)Z"))
    private static boolean aci$decay(LivingEntity t,Holder<MobEffect> effect,Operation<Boolean> stock){
        return ScopedTime.mutable(t)&&stock.call(t,effect);
    }
    @WrapOperation(method="ageOnce",at=@At(value="INVOKE",target=OWN+";effect(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/core/Holder;II)V"))
    private static void aci$weakness(LivingEntity t,Holder<MobEffect> effect,int duration,int amplifier,Operation<Void> stock){
        if(ScopedTime.mutable(t))stock.call(t,effect,duration,amplifier);
    }
}
