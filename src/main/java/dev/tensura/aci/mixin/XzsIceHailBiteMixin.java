package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.XzsIceHail;
import java.util.Map;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
@Pseudo @Mixin(targets="com.maxime.infernoskills.server.Frostbite",remap=false)
abstract class XzsIceHailBiteMixin {
    @WrapMethod(method="apply")
    private static void aci$apply(LivingEntity t,DamageSource s,float n,int d,Operation<Void> o){
        XzsIceHail.apply(t,s,n,d,()->o.call(t,s,n,d));
    }
    @WrapOperation(method="onServerTick",at=@At(value="INVOKE",target="Ljava/util/Map$Entry;getValue()Ljava/lang/Object;"))
    private static Object aci$entry(Map.Entry<?,?> e,Operation<Object> o){return XzsIceHail.beforeBiteTick(e,o.call(e));}
    @WrapOperation(method="onServerTick",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;setTicksFrozen(I)V"))
    private static void aci$freeze(LivingEntity t,int n,Operation<Void> o){if(XzsIceHail.freeze(t))o.call(t,n);}
    @WrapOperation(method="onServerTick",at=@At(value="FIELD",target="Lnet/minecraft/world/entity/LivingEntity;invulnerableTime:I",opcode=Opcodes.PUTFIELD))
    private static void aci$iframes(LivingEntity t,int n,Operation<Void> o){if(XzsIceHail.freeze(t))o.call(t,n);}
    @WrapOperation(method="lambda$onServerTick$1",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private static boolean aci$hurt(LivingEntity t,DamageSource s,float n,Operation<Boolean> o, LivingEntity nativeVictim,@Coerce Object bite){
        return t==nativeVictim&&XzsIceHail.biteDamage(bite,t,s,n)&&o.call(t,s,n);
    }
}
