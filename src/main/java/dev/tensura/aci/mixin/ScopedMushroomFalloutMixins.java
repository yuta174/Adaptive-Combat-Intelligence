package dev.tensura.aci.mixin;

import com.github.hvnbael.trnightmare.ability.magic.slayer.SlayerArts;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmareSlayerArtsMagicConfig.ZoneArt;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedMushroomFallout;
import java.util.*;
import java.util.function.Predicate;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.injection.At;

public final class ScopedMushroomFalloutMixins {
    @Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.slayer.SlayerForms$Zone",remap=false)
    public abstract static class Zone implements ScopedMushroomFallout.Body {
        @Accessor("level") public abstract ServerLevel aci$world();
        @Accessor("striker") public abstract SlayerArts.Striker aci$striker();
        @Accessor("art") public abstract ZoneArt aci$art();
        @Accessor("center") public abstract Vec3 aci$center();
        @Accessor("start") public abstract long aci$start();
        @Accessor("exposure") public abstract Map<?,?> aci$exposure();
        @Unique private ScopedMushroomFallout.Mark aci$ownedFallout;
        public ScopedMushroomFallout.Mark aci$mark(){return aci$ownedFallout;}
        public void aci$mark(ScopedMushroomFallout.Mark m){aci$ownedFallout=m;}
    }
    @Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.slayer.SlayerForms",remap=false)
    public abstract static class Driver {
        @Shadow @Final private static List<?> ZONES;
        @Unique private static final String F="Lcom/github/hvnbael/trnightmare/ability/magic/slayer/SlayerForms;";
        @Unique private static final String S="Lcom/github/hvnbael/trnightmare/ability/magic/slayer/SlayerArts$Striker;";
        @Unique private static final String E="Lnet/minecraft/world/entity/LivingEntity;";
        @Unique private static final String W="Lnet/minecraft/server/level/ServerLevel;";
        @Unique private static final String V="Lnet/minecraft/world/phys/Vec3;";
        @WrapMethod(method="tickZones")
        private static void aci$oneChildTick(MinecraftServer s,Operation<Void> stock){ScopedMushroomFallout.tick(ZONES,s,()->stock.call(s));}
        @WrapOperation(method="tickZones",require=1,at=@At(value="INVOKE",ordinal=0,target="Ljava/util/Iterator;next()Ljava/lang/Object;"))
        private static Object aci$actualChild(Iterator<?> i,Operation<Object> stock){return ScopedMushroomFallout.select(stock.call(i));}
        @WrapOperation(method="tickZones",require=1,at=@At(value="INVOKE",ordinal=0,
            target=W+"getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
        private static <T extends LivingEntity> List<T> aci$originalFallout(ServerLevel w,Class<T> cl,AABB box,Predicate<? super T> match,Operation<List<T>> stock){
            return ScopedMushroomFallout.filter(w,cl,box,match,p->stock.call(w,cl,box,p));
        }
        @WrapOperation(method="tickZones",require=1,at=@At(value="INVOKE",target=F+"pullToward("+W+E+V+"DD)V"))
        private static void aci$falloutNoPull(ServerLevel w,LivingEntity a,Vec3 p,double range,double speed,Operation<Void> stock){
            if(ScopedMushroomFallout.pull())stock.call(w,a,p,range,speed);
        }
        @WrapOperation(method="tickZones",require=1,at=@At(value="INVOKE",target=F+"strike("+S+E+"FF)V"))
        private static void aci$scopedExactChildHit(SlayerArts.Striker k,LivingEntity t,float v,float secs,Operation<Void> stock){
            ScopedMushroomFallout.strike(k,t,v,secs,()->stock.call(k,t,v,secs));
        }
    }
    private ScopedMushroomFalloutMixins(){}
}

