package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.tensura.aci.ScopedTrueDragonPassives;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

public interface ScopedTrueDragonPassivesMixins {
    @Pseudo @Mixin(targets="io.github.manasmods.manascore.skill.impl.SkillStorage",remap=false)
    abstract class Tick {
        @WrapOperation(method="tickSkills",require=1,at=@At(value="INVOKE",
            target="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;onTick(Lnet/minecraft/world/entity/LivingEntity;)V"))
        private static void aci$originalLordTick(ManasSkillInstance i,LivingEntity a,Operation<Void> stock){
            dev.tensura.aci.ScopedConcentrator.nativeTick(i,a,()->dev.tensura.aci.ScopedElegyRefinement.natural(i,a,()->ScopedTrueDragonPassives.naturalTick(i,a,()->stock.call(i,a))));
        }
    }
    @Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.feature.dragon.TrueDragonHelper",remap=false)
    abstract class Provider {
        @WrapOperation(method="applyBoost",require=1,at=@At(value="INVOKE",
            target="Lio/github/manasmods/tensura/util/AttributeHelper;multiplyElementalBoost(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/core/Holder;D)V"))
        private static void aci$nativeLordMultiply(LivingEntity a,Holder<Attribute> h,double mult,Operation<Void> stock){
            ScopedTrueDragonPassives.nativeMultiply(a,h,mult,()->stock.call(a,h,mult));
        }
        @WrapOperation(method="removeBoost",require=1,at=@At(value="INVOKE",
            target="Lio/github/manasmods/tensura/util/AttributeHelper;removeElementalMultiplier(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/core/Holder;D)V"))
        private static void aci$nativeLordCleanup(LivingEntity a,Holder<Attribute> h,double mult,Operation<Void> stock){
            ScopedTrueDragonPassives.nativeRemove(a,h,mult,()->stock.call(a,h,mult));
        }
    }
    @Pseudo @Mixin(targets="io.github.manasmods.tensura.util.AttributeHelper",remap=false)
    abstract class AttributeWrite {
        @WrapOperation(method="addPermanentAttributeIfHigher",require=1,at=@At(value="INVOKE",
            target="Lnet/minecraft/world/entity/ai/attributes/AttributeInstance;removeModifier(Lnet/minecraft/resources/ResourceLocation;)Z"))
        private static boolean aci$nativeLordVacancy(AttributeInstance at,ResourceLocation id,Operation<Boolean> stock,
                @Local(argsOnly=true) LivingEntity actor,@Local(argsOnly=true) Holder<Attribute> h){
            return ScopedTrueDragonPassives.transientBefore(actor,h,at,id,()->stock.call(at,id));
        }
        @WrapOperation(method="addPermanentAttributeIfHigher",require=1,at=@At(value="INVOKE",
            target="Lnet/minecraft/world/entity/ai/attributes/AttributeInstance;addPermanentModifier(Lnet/minecraft/world/entity/ai/attributes/AttributeModifier;)V"))
        private static void aci$exactStockModifier(AttributeInstance at,AttributeModifier mod,Operation<Void> stock,
                @Local(argsOnly=true) LivingEntity actor,@Local(argsOnly=true) Holder<Attribute> h){
            ScopedTrueDragonPassives.transientInstall(actor,h,at,mod,()->stock.call(at,mod));
        }
    }
    @Pseudo @Mixin(targets="io.github.manasmods.tensura.handler.DamagingHandler",remap=false)
    abstract class Reader {
        @WrapOperation(method="lambda$init$1",require=1,at=@At(value="INVOKE",
            target="Lio/github/manasmods/tensura/handler/DamagingHandler;applyElementalBoost(Lnet/minecraft/world/damagesource/DamageSource;Lio/github/manasmods/manascore/network/api/util/Changeable;)V"))
        private static void aci$originalLordImpact(DamageSource d,Changeable<Float> v,Operation<Void> stock,
                @Local(argsOnly=true) LivingEntity victim){
            ScopedTrueDragonPassives.nativeReader(victim,d,v,()->stock.call(d,v));
        }
    }
}
