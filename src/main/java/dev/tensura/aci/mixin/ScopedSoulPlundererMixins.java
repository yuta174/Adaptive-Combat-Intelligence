package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.*;
import com.llamalad7.mixinextras.sugar.Local;
import dev.tensura.aci.ScopedSoulPlunderer;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.entity.living.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;

public final class ScopedSoulPlundererMixins {
    private static final String L="Lnet/minecraft/world/entity/LivingEntity;";
    private static final String SOUL="Lcom/sammy/malum/common/data/attachment/soul_data/LivingSoulData;";
    private static final String HARVEST="Lcom/sammy/malum/core/handlers/SoulHarvestHandler;";
    private static final String SPAWNER="Lcom/sammy/malum/core/handlers/SoulHarvestHandler$SpiritSpawner;";
    private static final String ATTR="Lnet/minecraft/world/entity/ai/attributes/AttributeInstance;";

    @Pseudo @Mixin(targets=ScopedSoulPlunderer.IMPL,remap=false)
    static abstract class Provider implements ScopedSoulPlunderer.Woven {
        @WrapOperation(method="onToggleOn",require=1,at=@At(value="INVOKE",
            target=ATTR+"addOrReplacePermanentModifier(Lnet/minecraft/world/entity/ai/attributes/AttributeModifier;)V"))
        private void aci$plundererExactNativeSpoils(AttributeInstance at,AttributeModifier mod,Operation<Void> stock,
                ManasSkillInstance i,LivingEntity a){
            ScopedSoulPlunderer.add(a,i,at,mod,()->stock.call(at,mod));
        }
        @WrapOperation(method="onToggleOff",require=1,at=@At(value="INVOKE",
            target=ATTR+"removeModifier(Lnet/minecraft/resources/ResourceLocation;)Z"))
        private boolean aci$plundererKeepForeignWard(AttributeInstance at,ResourceLocation id,Operation<Boolean> stock,
                ManasSkillInstance i,LivingEntity a){
            return ScopedSoulPlunderer.offRemove(a,i,at,id,()->stock.call(at,id));
        }
    }
    @Pseudo @Mixin(targets="com.sammy.malum.core.handlers.SoulDataHandler",remap=false)
    static abstract class Expose {
        @WrapOperation(method="exposeSoul",require=1,at=@At(value="INVOKE",target=SOUL+"setExposed()V",ordinal=0))
        private static void aci$otherNativeSource(@Coerce Object soul,Operation<Void> stock,LivingDamageEvent.Post e){
            ScopedSoulPlunderer.exposure(soul,e,false,()->stock.call(soul));
        }
        @WrapOperation(method="exposeSoul",require=1,at=@At(value="INVOKE",target=SOUL+"setExposed()V",ordinal=1))
        private static void aci$otherNativeProjectile(@Coerce Object soul,Operation<Void> stock,LivingDamageEvent.Post e){
            ScopedSoulPlunderer.exposure(soul,e,false,()->stock.call(soul));
        }
        @WrapOperation(method="exposeSoul",require=1,at=@At(value="INVOKE",target=SOUL+"setExposed()V",ordinal=2))
        private static void aci$realPreviouslyHeldScythe(@Coerce Object soul,Operation<Void> stock,LivingDamageEvent.Post e){
            ScopedSoulPlunderer.exposure(soul,e,true,()->stock.call(soul));
        }
    }
    @Pseudo @Mixin(targets="com.sammy.malum.core.handlers.SoulHarvestHandler",remap=false)
    static abstract class Harvest {
        @WrapOperation(method="onDeath",require=1,at=@At(value="INVOKE",target=SOUL+"shouldDropSpirits()Z"))
        private static boolean aci$alreadyExposedSameVictim(@Coerce Object soul,Operation<Boolean> stock,LivingDeathEvent e){
            return ScopedSoulPlunderer.actualExposure(soul,e,()->stock.call(soul));
        }
        @WrapOperation(method="onDeath",require=1,at=@At(value="INVOKE",target=HARVEST+"dropSpirits("+L+L+")V"))
        private static void aci$oneCreditedNativeHarvest(LivingEntity t,LivingEntity a,Operation<Void> stock,LivingDeathEvent e){
            ScopedSoulPlunderer.harvest(t,a,e,()->stock.call(t,a));
        }
        @WrapOperation(method="dropSpirits",require=1,at=@At(value="INVOKE",target=SPAWNER+"spawnSpirits(Lnet/minecraft/world/level/Level;)V"))
        private static void aci$uncachedNativeWorldSpawn(@Coerce Object spawner,Level w,Operation<Void> stock,LivingEntity t,LivingEntity a){
            ScopedSoulPlunderer.genuineSpawn(t,a,w,()->stock.call(spawner,w));
        }
        @WrapOperation(method="applySpiritLootBonuses",require=1,at=@At(value="INVOKE",
            target=L+"getAttributeValue(Lnet/minecraft/core/Holder;)D"))
        private static double aci$exactNativeSpoilsSample(LivingEntity a,Holder<Attribute> key,Operation<Double> stock,
                @Coerce Object data,LivingEntity target,LivingEntity collector,@Local(index=3) List<ItemStack> entries){
            return ScopedSoulPlunderer.read(a,key,data,target,collector,entries,()->stock.call(a,key));
        }
    }
    @Mixin(value=LivingEntity.class,remap=false)
    static abstract class Save {
        @WrapOperation(method="addAdditionalSaveData",require=1,at=@At(value="INVOKE",
            target="Lnet/minecraft/world/entity/ai/attributes/AttributeMap;save()Lnet/minecraft/nbt/ListTag;"))
        private ListTag aci$noBorrowedSpoilsSaved(AttributeMap attrs,Operation<ListTag> stock){
            return ScopedSoulPlunderer.saveAttrs((LivingEntity)(Object)this,stock.call(attrs));
        }
    }
    private ScopedSoulPlundererMixins(){}
}

