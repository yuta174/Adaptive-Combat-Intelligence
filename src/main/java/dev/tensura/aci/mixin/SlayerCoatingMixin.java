package dev.tensura.aci.mixin;
import com.github.hvnbael.trnightmare.ability.magic.slayer.SlayerArts;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.tensura.aci.SlayerCoatings;
import java.util.Map;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Pseudo
@Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.slayer.SlayerForms",remap=false)
abstract class SlayerCoatingMixin {
    @Shadow @Final private static Map<?,?> ARMS;
    @WrapOperation(method="arms",at=@At(value="INVOKE",target="Ljava/util/Map;put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;"))
    private static Object aci$installed(Map<?,?> map,Object id,Object token,Operation<Object> stock,@Local(argsOnly=true) SlayerArts.Striker k,@Local(ordinal=0) int lifetime){
        return SlayerCoatings.install(k,id,token,lifetime,()->stock.call(map,id,token));
    }
    @Inject(method="onMelee",at=@At("HEAD"),cancellable=true)
    private static void aci$oneOpponent(LivingEntity a,LivingEntity t,float damage,CallbackInfo ci){
        if(!SlayerCoatings.melee(a,t,ARMS.get(a.getUUID())))ci.cancel();
    }
    @Inject(method="tickAll",at=@At("HEAD"))
    private static void aci$expire(MinecraftServer s,CallbackInfo ci){SlayerCoatings.sweep(ARMS,s);}
}
