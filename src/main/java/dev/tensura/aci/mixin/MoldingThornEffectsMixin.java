package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedMoldings;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.earth.wood.WoodBinds",remap=false)
public abstract class MoldingThornEffectsMixin {
    private static final String OWNER="Lcom/github/hvnbael/trnightmare/ability/magic/earth/wood/WoodBinds";
    @Inject(method="bind",at=@At("HEAD"))
    private static void aci$foreignRootTouch(LivingEntity a,LivingEntity t,int ticks,boolean fire,boolean loose,CallbackInfoReturnable<Integer> ci){
        ScopedMoldings.nativeRootTouch(a,t);
    }
    @WrapOperation(method="bind",at=@At(value="INVOKE",target="Ljava/util/Map;put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;"))
    private static Object aci$rootRecord(Map<?,?> list,Object key,Object record,Operation<Object> stock){
        return ScopedMoldings.rootInserted(list,key,record,()->stock.call(list,key,record));
    }
    @Inject(method="tickAll",at=@At("HEAD"))
    private static void aci$expireBeforeHold(MinecraftServer server,CallbackInfo ci){ScopedMoldings.pruneRoots(server);}
    @WrapOperation(method="tickAll",at=@At(value="INVOKE",target=OWNER+";hold("+OWNER+"$Bind;)V"))
    private static void aci$onlyWhileOurs(@Coerce Object record,Operation<Void> stock){
        if(ScopedMoldings.rootHold(record))stock.call(record);
    }
    @Inject(method="release",at=@At("HEAD"))
    private static void aci$nativeRootRelease(@Coerce Object record,CallbackInfo ci){ScopedMoldings.rootRelease(record);}
}
