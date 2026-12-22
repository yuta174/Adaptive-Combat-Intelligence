package dev.tensura.aci.mixin;
import com.github.hvnbael.trnightmare.ability.magic.slayer.SlayerArts;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.tensura.aci.SlayerLines;
import java.util.List;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Pseudo
@Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.slayer.SlayerForms",remap=false)
abstract class SlayerFormsLineMixin {
    @Shadow @Final private static List<?> LINES;
    @WrapOperation(method="line",at=@At(value="INVOKE",target="Ljava/util/List;add(Ljava/lang/Object;)Z"))
    private static boolean aci$nativeQueue(List<?> q,Object o,Operation<Boolean> stock,@Local(argsOnly=true) SlayerArts.Striker k,
            @Local(ordinal=1) Vec3 start,@Local(ordinal=3) Vec3 end,@Local(ordinal=0) int travel){
        return SlayerLines.enqueue(k,o,start,end,travel,()->stock.call(q,o));
    }
    @Inject(method="tickLines",at=@At("HEAD"))
    private static void aci$prune(MinecraftServer server,CallbackInfo ci){SlayerLines.sweep(LINES,server);}
}
