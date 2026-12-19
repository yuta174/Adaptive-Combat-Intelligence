package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedTimeAccelerate;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import java.util.Map;
import java.util.Iterator;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo @Mixin(targets=ScopedTimeAccelerate.TIME,remap=false)
abstract class ScopedTimeAccelerateNativeMixin {
    @WrapOperation(method="accelerate",at=@At(value="INVOKE",target="Ljava/util/Map;put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;"))
    private static Object aci$ownedMap(Map<?,?> map,Object key,Object value,Operation<Object> stock,
                                      ServerLevel world,LivingEntity actor,long seed){
        return ScopedTimeAccelerate.admit(map,key,value,actor,()->stock.call(map,key,value));
    }
    @WrapOperation(method="accelerate",require=2,at=@At(value="INVOKE",
        target="Lcom/github/hvnbael/trnightmare/ability/magic/time/TimeMagic;setModifier(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/core/Holder;Lnet/minecraft/resources/ResourceLocation;D)V"))
    private static void aci$modifiers(LivingEntity actor,Holder<Attribute> h,ResourceLocation key,double amount,Operation<Void> stock){
        ScopedTimeAccelerate.modifier(actor,h,key,amount,()->stock.call(actor,h,key,amount));
    }
    @WrapMethod(method="tickAccels")
    private static void aci$pollScope(MinecraftServer server,Operation<Void> stock){
        ScopedTimeAccelerate.nativeTick(()->stock.call(server));
    }
    @WrapOperation(method="tickAccels",at=@At(value="INVOKE",target="Ljava/util/Iterator;next()Ljava/lang/Object;"))
    private static Object aci$poll(Iterator<?> it,Operation<Object> stock,MinecraftServer server){
        return ScopedTimeAccelerate.poll(stock.call(it),server);
    }
    @WrapOperation(method="tickAccels",at=@At(value="INVOKE",
        target="Lcom/github/hvnbael/trnightmare/ability/magic/time/TimeMagic;clearAccel(Lnet/minecraft/world/entity/LivingEntity;)V"))
    private static void aci$prune(LivingEntity actor,Operation<Void> stock){
        ScopedTimeAccelerate.nativeClear(actor,()->stock.call(actor));
    }
    @WrapOperation(method="tickAccels",at=@At(value="INVOKE",
        target="Lcom/github/hvnbael/trnightmare/ability/magic/time/TimeMagic;hastenSpells(Lnet/minecraft/world/entity/LivingEntity;I)V"))
    private static void aci$available(LivingEntity actor,int ticks,Operation<Void> stock){
        ScopedTimeAccelerate.hurry(actor,ticks,()->stock.call(actor,ticks));
    }
    @WrapOperation(method="hastenSpells",at=@At(value="INVOKE",
        target="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;decreaseCoolDown(II)V"))
    private static void aci$liveSpell(ManasSkillInstance i,int ticks,int index,Operation<Void> stock,LivingEntity actor,int amount){
        ScopedTimeAccelerate.decrease(actor,i,ticks,index,()->stock.call(i,ticks,index));
    }
}
