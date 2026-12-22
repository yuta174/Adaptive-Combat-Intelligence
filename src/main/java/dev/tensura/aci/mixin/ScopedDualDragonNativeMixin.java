package dev.tensura.aci.mixin;

import com.github.hvnbael.trnightmare.ability.magic.DragonSlayerKit;
import com.github.hvnbael.trnightmare.ability.magic.dualdragon.DualDragon;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmareDualDragonMagicConfig;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedDualDragonForms;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.magic.Magic;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value=DualDragon.class,remap=false)
abstract class ScopedDualDragonNativeMixin {
    @WrapMethod(method="start")
    private static void aci$bindNativeEntry(LivingEntity a,DualDragon.Mode mode,int life,ManasSkillInstance i,Operation<Void> stock){
        if(ScopedDualDragonForms.start(a,mode,life,i))stock.call(a,mode,life,i);
    }
    @WrapOperation(method="start",at=@At(value="INVOKE",target="Ljava/util/Map;put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;"))
    private static Object aci$ownExactForm(Map<UUID,Object> map,Object id,Object value,Operation<Object> stock,
            LivingEntity a,DualDragon.Mode mode,int life,ManasSkillInstance i){
        return id instanceof UUID uuid?ScopedDualDragonForms.put(map,uuid,value,a,()->stock.call(map,id,value)):stock.call(map,id,value);
    }
    @WrapOperation(method="arcTarget",at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private static <T extends LivingEntity> List<T> aci$arcRoster(ServerLevel w,Class<T> type,AABB box,Predicate<? super T> filter,
            Operation<List<T>> stock,ServerLevel level,LivingEntity a,LivingEntity primary,NightmareDualDragonMagicConfig.LightningFlame cfg){
        return stock.call(w,type,box,(Predicate<T>)(t->ScopedDualDragonForms.candidateArc(a,primary,t)&&filter.test(t)));
    }
    @WrapOperation(method="afterStrike",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/SplitMagicDamage;hurt(Lio/github/manasmods/tensura/ability/magic/Magic;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;Lnet/minecraft/world/entity/LivingEntity;ILnet/minecraft/world/entity/Entity;Lnet/minecraft/resources/ResourceKey;F)Z"))
    private static boolean aci$oneArc(Magic magic,ManasSkillInstance i,LivingEntity a,int mode,Entity t,ResourceKey<DamageType> damage,float amount,Operation<Boolean> stock){
        return ScopedDualDragonForms.originalArcWrite(a,t)&&stock.call(magic,i,a,mode,t,damage,amount);
    }
    @WrapOperation(method="afterStrike",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;igniteForSeconds(F)V"))
    private static void aci$oneIgnite(LivingEntity t,float secs,Operation<Void> stock,DragonSlayerKit.Striker c,LivingEntity foe,float amount){
        if(ScopedDualDragonForms.outgoing(c,t))stock.call(t,secs);
    }
    @WrapOperation(method="reach",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/ai/attributes/AttributeInstance;addTransientModifier(Lnet/minecraft/world/entity/ai/attributes/AttributeModifier;)V"))
    private static void aci$nativeReachOwn(AttributeInstance attr,AttributeModifier modifier,Operation<Void> stock,LivingEntity a,boolean enable){
        ScopedDualDragonForms.addReach(a,attr,modifier,()->stock.call(attr,modifier));
    }
    @WrapOperation(method="reach",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/ai/attributes/AttributeInstance;removeModifier(Lnet/minecraft/resources/ResourceLocation;)Z"))
    private static boolean aci$nativeReachRemove(AttributeInstance attr,ResourceLocation id,Operation<Boolean> stock,LivingEntity a,boolean enable){
        return ScopedDualDragonForms.removeReach(a,attr,id,()->stock.call(attr,id));
    }
}
