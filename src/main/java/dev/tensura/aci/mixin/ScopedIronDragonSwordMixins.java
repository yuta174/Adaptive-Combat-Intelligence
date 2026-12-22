package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedIronDragonSword;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import java.util.Map;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Invoker;
import org.spongepowered.asm.mixin.injection.At;

public final class ScopedIronDragonSwordMixins {
    @Pseudo @Mixin(targets=ScopedIronDragonSword.STEEL+"$Sword",remap=false)
    public interface Row extends ScopedIronDragonSword.Sword {
        @Invoker("entity") LivingEntity aci$swordActor();
        @Invoker("instance") ManasSkillInstance aci$swordSkill();
        @Invoker("mode") int aci$swordMode();
        @Invoker("until") long aci$swordUntil();
        @Invoker("multiplier") double aci$swordMultiplier();
    }
    @Pseudo @Mixin(targets=ScopedIronDragonSword.STEEL,remap=false)
    static abstract class Table {
        @WrapOperation(method="startSword",require=1,at=@At(value="INVOKE",target="Ljava/util/Map;put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;"))
        private static Object aci$onlyExactNativeRow(Map<?,?> map,Object k,Object row,Operation<Object> stock){
            return ScopedIronDragonSword.put(map,k,row,()->stock.call(map,k,row));
        }
        @WrapOperation(method="tickSwords",require=2,at=@At(value="INVOKE",
            target="Lcom/github/hvnbael/trnightmare/ability/magic/earth/steel/SteelMagic;reach(Lnet/minecraft/world/entity/LivingEntity;Z)V"))
        private static void aci$noArtificialMobReach(LivingEntity a,boolean on,Operation<Void> stock){
            if(ScopedIronDragonSword.allowReach(a))stock.call(a,on);
        }
    }
    @Pseudo @Mixin(targets="io.github.manasmods.tensura.entity.template.TensuraTamableEntity",remap=false)
    static abstract class Melee {
        @WrapOperation(method="doHurtTarget(Lnet/minecraft/world/entity/Entity;F)Z",require=1,at=@At(value="INVOKE",
            target="Lnet/minecraft/world/entity/Entity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
        private boolean aci$actualBodyOriginalMelee(Entity target,DamageSource d,float amount,Operation<Boolean> stock){
            return ScopedIronDragonSword.actualHit((Entity)(Object)this,target,d,amount,()->stock.call(target,d,amount));
        }
    }
    @Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.event.SteelMagicHandler",remap=false)
    static abstract class NativeDamage {
        @WrapOperation(method="onIncomingDamage",require=1,at=@At(value="INVOKE",
            target="Lcom/github/hvnbael/trnightmare/ability/magic/earth/steel/SteelMagic;swordMultiplier(Lnet/minecraft/world/entity/LivingEntity;)Ljava/lang/Double;"))
        private static Double aci$ownedOriginalNativeRead(LivingEntity a,Operation<Double> stock,LivingIncomingDamageEvent e){
            return ScopedIronDragonSword.nativeRead(a,e,()->stock.call(a));
        }
        @WrapOperation(method="onIncomingDamage",require=1,at=@At(value="INVOKE",
            target="Lnet/neoforged/neoforge/event/entity/living/LivingIncomingDamageEvent;setAmount(F)V"))
        private static void aci$ownedNativeScalar(LivingIncomingDamageEvent e,float n,Operation<Void> stock){
            if(ScopedIronDragonSword.allowScalar(e,n))stock.call(e,n);
        }
        @WrapOperation(method="onIncomingDamage",require=1,at=@At(value="INVOKE",
            target="Lio/github/manasmods/tensura/damage/TensuraDamageSource;tensura$setBarrierBypassLevel(F)Lnet/minecraft/world/damagesource/DamageSource;"))
        private static DamageSource aci$ownedNativeBarrier(TensuraDamageSource source,float n,Operation<DamageSource> stock){
            return ScopedIronDragonSword.allowBarrier(source,n)?stock.call(source,n):(DamageSource)(Object)source;
        }
    }
    @Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.dualdragon.DualDragon",remap=false)
    static abstract class OtherMode {
        @WrapOperation(method="tick",require=1,at=@At(value="INVOKE",
            target="Lcom/github/hvnbael/trnightmare/ability/magic/earth/steel/SteelMagic;swordMultiplier(Lnet/minecraft/world/entity/LivingEntity;)Ljava/lang/Double;"))
        private static Double aci$doNotLendOwnedSwordToIronShadow(LivingEntity a,Operation<Double> stock){
            return ScopedIronDragonSword.allowOtherMode(a)?stock.call(a):null;
        }
    }
    private ScopedIronDragonSwordMixins(){}
}
