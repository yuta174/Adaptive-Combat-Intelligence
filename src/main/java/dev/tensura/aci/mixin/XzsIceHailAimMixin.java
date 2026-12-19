package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.XzsIceHail;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
@Pseudo @Mixin(targets="com.maxime.infernoskills.fx.IceFx$Spear",remap=false)
abstract class XzsIceHailAimMixin {
    @WrapOperation(method="aim",require=2,at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;clip(Lnet/minecraft/world/level/ClipContext;)Lnet/minecraft/world/phys/BlockHitResult;"))
    private static BlockHitResult aci$clip(Level l,ClipContext ctx,Operation<BlockHitResult> o,Level w,Entity caster,float p){
        return XzsIceHail.trace(l,caster,ctx,()->o.call(l,ctx));
    }
}
