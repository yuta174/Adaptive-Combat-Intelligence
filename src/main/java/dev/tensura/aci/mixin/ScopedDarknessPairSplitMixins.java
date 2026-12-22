package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import dev.tensura.aci.ScopedDarknessPair;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;

public final class ScopedDarknessPairSplitMixins {
    private static final String SPLIT="hurt(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;FFZ)Z";
    private static final String DOUBLE="hurtDouble(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/damagesource/DamageSource;FLnet/minecraft/world/damagesource/DamageSource;F)Z";
    @Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.SplitMagicDamage",remap=false)
    static abstract class First {
        @WrapMethod(method=SPLIT)
        private static boolean aci$actualDarkCall(LivingEntity t,DamageSource d,float n,float pct,boolean reset,Operation<Boolean> stock){
            return ScopedDarknessPair.nativeSplit(t,d,n,pct,reset,()->stock.call(t,d,n,pct,reset));
        }
        @WrapOperation(method=SPLIT,at=@At(value="FIELD",opcode=Opcodes.PUTFIELD,
            target="Lnet/minecraft/world/entity/LivingEntity;invulnerableTime:I"),require=1)
        private static void aci$initialDarkIFrame(LivingEntity t,int ticks,Operation<Void> stock,
            LivingEntity victim,DamageSource d,float damage,float pct,boolean reset){
            if(ScopedDarknessPair.firstIFrame(t,ticks,d))stock.call(t,ticks);
        }
        @WrapOperation(method=SPLIT,at=@At(value="INVOKE",
            target="Lio/github/manasmods/tensura/damage/TensuraDamageHelper;"+DOUBLE),require=1)
        private static boolean aci$preserveDarkSplit(Entity t,DamageSource dark,float x,DamageSource magic,float y,Operation<Boolean> stock){
            return ScopedDarknessPair.split(t,dark,x,magic,y,()->stock.call(t,dark,x,magic,y));
        }
        @WrapOperation(method=SPLIT,at=@At(value="INVOKE",target=
            "Lnet/minecraft/world/entity/LivingEntity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"),require=3)
        private static boolean aci$unprovedFallback(LivingEntity t,DamageSource d,float n,Operation<Boolean> stock){
            return ScopedDarknessPair.fallback(t,d)&&stock.call(t,d,n);
        }
    }
    @Pseudo @Mixin(targets="io.github.manasmods.tensura.damage.TensuraDamageHelper",remap=false)
    static abstract class Double {
        @WrapOperation(method=DOUBLE,at=@At(value="FIELD",opcode=Opcodes.PUTFIELD,
            target="Lnet/minecraft/world/entity/Entity;invulnerableTime:I"),require=2)
        private static void aci$exactDarkIFrames(Entity t,int ticks,Operation<Void> stock,Entity victim,
            DamageSource dark,float x,DamageSource magic,float y){
            if(ScopedDarknessPair.splitIFrame(t,ticks,dark,magic))stock.call(t,ticks);
        }
        @WrapOperation(method=DOUBLE,at=@At(value="INVOKE",target=
            "Lnet/minecraft/world/entity/Entity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"),require=3)
        private static boolean aci$exactDarkDamage(Entity t,DamageSource d,float n,Operation<Boolean> stock){
            return ScopedDarknessPair.splitHurt(t,d,n)&&stock.call(t,d,n);
        }
    }
}
