package dev.tensura.aci.mixin;

import com.github.hvnbael.trnightmare.ability.magic.slayer.SlayerArts;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.*;
import java.util.Map;
import java.util.function.BiFunction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo @Mixin(targets=ScopedGoldDevil.PKG+"SlayerForms",remap=false)
abstract class ScopedGoldDevilFormsMixin {
    private static final String F="Lcom/github/hvnbael/trnightmare/ability/magic/slayer/SlayerForms;";
    private static final String S="Lcom/github/hvnbael/trnightmare/ability/magic/slayer/SlayerArts$Striker;";
    private static final String T="Lnet/minecraft/world/entity/LivingEntity;";
    @WrapOperation(method="tickZones",at=@At(value="INVOKE",target=F+"strike("+S+T+"FF)V"),require=1)
    private static void aci$hoardScope(SlayerArts.Striker k,LivingEntity t,float dmg,float seconds,Operation<Void> stock){
        SlayerZones.goldStrike(k,t,dmg,seconds,()->stock.call(k,t,dmg,seconds));
    }
    @WrapOperation(method="rush",at=@At(value="INVOKE",target=F+"strike("+S+T+"FF)V"),require=1)
    private static void aci$rushScope(SlayerArts.Striker k,LivingEntity t,float dmg,float seconds,Operation<Void> stock){
        SlayerRushes.goldStrike(k,t,dmg,seconds,()->stock.call(k,t,dmg,seconds));
    }
    @WrapOperation(method="tickBursts",at=@At(value="INVOKE",target=F+"strike("+S+T+"FF)V"),require=1)
    private static void aci$midasStrikeScope(SlayerArts.Striker k,LivingEntity t,float dmg,float seconds,Operation<Void> stock){
        SlayerBursts.goldStrike(k,t,dmg,seconds,()->stock.call(k,t,dmg,seconds));
    }
    @WrapOperation(method="tickBursts",at=@At(value="INVOKE",target=F+"encase("+S+T+"I)V"),require=1)
    private static void aci$midasNativeEncase(SlayerArts.Striker k,LivingEntity t,int ticks,Operation<Void> stock){
        SlayerBursts.goldEncase(k,t,ticks,()->stock.call(k,t,ticks));
    }
    @WrapOperation(method="rush",at=@At(value="FIELD",opcode=org.objectweb.asm.Opcodes.PUTFIELD,target=T+"fallDistance:F"),require=1)
    private static void aci$scopedSchoolRushFallReset(LivingEntity a,float distance,Operation<Void> stock){
        if(SlayerRushes.hazardFallWrite(a))stock.call(a,distance);
    }
    @WrapOperation(method="rush",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/DragonSlayerKit;noFall("+T+"I)V"),require=1)
    private static void aci$rushGrace(LivingEntity a,int ticks,Operation<Void> stock,
        ServerLevel w,SlayerArts.Striker k,com.github.hvnbael.trnightmare.config.ability.magic.NightmareSlayerArtsMagicConfig.RushArt c){
        SlayerRushes.goldGrace(k,a,ticks,()->stock.call(a,ticks));
    }
    @WrapOperation(method="touch",at=@At(value="INVOKE",target=F+"gild("+S+T+")V"),require=1)
    private static void aci$gildSubject(SlayerArts.Striker k,LivingEntity t,Operation<Void> stock){
        ScopedGoldDevil.gild(k,t,()->stock.call(k,t));
    }
    @WrapOperation(method="gild",at=@At(value="INVOKE",target="Ljava/util/Map;merge(Ljava/lang/Object;Ljava/lang/Object;Ljava/util/function/BiFunction;)Ljava/lang/Object;"),require=1)
    private static Object aci$spellStack(Map<?,?> m,Object key,Object value,BiFunction<?,?,?> op,Operation<Object> stock,
                                      SlayerArts.Striker k,LivingEntity t){
        return ScopedGoldDevil.addGild(m,key,value,(map,fn)->stock.call(map,key,value,fn),op,k,t);
    }
    @WrapOperation(method="gild",at=@At(value="INVOKE",target="Ljava/util/Map;remove(Ljava/lang/Object;)Ljava/lang/Object;"),require=1)
    private static Object aci$onlyOwnThreshold(Map<?,?> m,Object key,Operation<Object> stock,SlayerArts.Striker k,LivingEntity t){
        return ScopedGoldDevil.removeGild(m,key,map->stock.call(map,key),k,t);
    }
    @WrapOperation(method="gild",at=@At(value="INVOKE",target=F+"encase("+S+T+"I)V"),require=1)
    private static void aci$scopedThreshold(SlayerArts.Striker k,LivingEntity t,int ticks,Operation<Void> stock){
        ScopedGoldDevil.encase(k,t,ticks,false,()->stock.call(k,t,ticks));
    }
    @WrapOperation(method="encase",at=@At(value="INVOKE",
        target="Lcom/github/hvnbael/trnightmare/ability/magic/slayer/SlayerArts;sealHealing("+T+"I)V"),require=1)
    private static void aci$scopeExactSeal(LivingEntity t,int ticks,Operation<Void> stock,
        SlayerArts.Striker k,LivingEntity victim,int expectedTicks){
        ScopedGoldDevil.sealHealing(k,t,ticks,()->stock.call(t,ticks));
    }
    @WrapOperation(method="encase",at=@At(value="INVOKE",
        target=T+"addEffect(Lnet/minecraft/world/effect/MobEffectInstance;)Z"),require=1)
    private static boolean aci$scopeNativeIce(LivingEntity t,MobEffectInstance status,Operation<Boolean> stock,
        SlayerArts.Striker k,LivingEntity victim,int ticks){
        return ScopedGoldDevil.ice(t,status,k,ticks,()->stock.call(t,status));
    }
    @WrapOperation(method="tickAll",at=@At(value="INVOKE",target="Ljava/util/Map;clear()V"),require=1)
    private static void aci$exact600GlobalEpoch(Map<?,?> live,Operation<Void> stock,MinecraftServer server){
        stock.call(live);ScopedGoldDevil.nativeReset(server);
    }
}
