package dev.tensura.aci.mixin;

import com.github.hvnbael.trnightmare.ability.magic.slayer.SlayerArts;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmareSlayerArtsMagicConfig.StrikeArt;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import com.llamalad7.mixinextras.sugar.Local;
import dev.tensura.aci.ScopedSlayerStrikeMarks;
import dev.tensura.aci.ScopedSlayerFireBrand;
import java.util.*;
import java.util.function.Predicate;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.slayer.SlayerForms",remap=false)
abstract class ScopedSlayerStrikeFormsMixin {
    @WrapOperation(method="mark",require=1,at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/DragonSlayerKit;lookTarget(Lnet/minecraft/world/entity/LivingEntity;D)Lnet/minecraft/world/entity/LivingEntity;"))
    private static LivingEntity aci$originalOnly(LivingEntity a,double dist,Operation<LivingEntity> stock,@Local(argsOnly=true) SlayerArts.Striker key){
        return ScopedSlayerStrikeMarks.selection(a,dist,key,stock.call(a,dist));
    }
    @WrapOperation(method={"mark","constellation"},require=2,at=@At(value="INVOKE",target="Ljava/util/List;add(Ljava/lang/Object;)Z"))
    private static boolean aci$ownedMark(List<Object> list,Object row,Operation<Boolean> stock,@Local(argsOnly=true) SlayerArts.Striker k){
        return row instanceof ScopedSlayerStrikeMarks.Mark?ScopedSlayerStrikeMarks.add(list,row,k,()->stock.call(list,row)):stock.call(list,row);
    }
    @WrapOperation(method="constellation",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private static <T extends LivingEntity> List<T> aci$solitaryNativeConstellation(ServerLevel w,Class<T> o,AABB box,Predicate<? super T> match,Operation<List<T>> stock,@Local(argsOnly=true) SlayerArts.Striker k){
        return ScopedSlayerStrikeMarks.links(k,stock.call(w,o,box,match));
    }
    @WrapMethod(method="tickMarks")
    private static void aci$tickQualified(MinecraftServer s,Operation<Void> stock){ScopedSlayerStrikeMarks.tick(s,()->stock.call(s));}
    @WrapOperation(method="tickMarks",require=1,at=@At(value="INVOKE",target="Ljava/util/Iterator;next()Ljava/lang/Object;"))
    private static Object aci$record(Iterator<?> i,Operation<Object> stock){return ScopedSlayerStrikeMarks.next(stock.call(i));}
    @WrapOperation(method="tickMarks",require=2,at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/slayer/SlayerForms;strike(Lcom/github/hvnbael/trnightmare/ability/magic/slayer/SlayerArts$Striker;Lnet/minecraft/world/entity/LivingEntity;FF)V"))
    private static void aci$ownedImpact(SlayerArts.Striker k,LivingEntity t,float raw,float seconds,Operation<Void> stock){
        if(ScopedSlayerStrikeMarks.impact(k,t))ScopedSlayerFireBrand.impact(k,t,()->stock.call(k,t,raw,seconds));
    }
    @WrapOperation(method="tickMarks",require=1,at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/slayer/SlayerWards;brand(Lcom/github/hvnbael/trnightmare/ability/magic/slayer/SlayerArts$Striker;Lnet/minecraft/world/entity/LivingEntity;)V"))
    private static void aci$ownedBrand(SlayerArts.Striker k,LivingEntity t,Operation<Void> stock){
        if(ScopedSlayerStrikeMarks.impact(k,t))ScopedSlayerFireBrand.mark(k,t,()->stock.call(k,t));
    }
    @WrapOperation(method="tickMarks",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private static <T extends LivingEntity> List<T> aci$noForeignSplash(ServerLevel w,Class<T> o,AABB box,Predicate<? super T> match,Operation<List<T>> stock){
        return ScopedSlayerStrikeMarks.splash()?stock.call(w,o,box,match):List.of();
    }
}
