package dev.tensura.aci;

import java.util.function.BooleanSupplier;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;

/** Vanilla Wither does not look up the installed instance or put its original caster in DamageSource. */
public final class WitherPulseScope {
    private static final ThreadLocal<Frame> ACTIVE=new ThreadLocal<>();
    private static final class Frame {
        final TouchStatusLease.Pulse pulse;
        final LivingEntity victim;
        boolean seenHurt;
        Frame(TouchStatusLease.Pulse pulse,LivingEntity victim){this.pulse=pulse;this.victim=victim;}
    }

    public static boolean dispatch(MobEffectInstance effect,LivingEntity victim,BooleanSupplier nativeTick){
        var previous=ACTIVE.get();
        var pulse=effect.is(MobEffects.WITHER)?TouchStatusLease.capture(TouchStatusLease.Kind.WITHER,effect):null;
        if(previous==null&&pulse==null)return nativeTick.getAsBoolean();
        // A nested independent vanilla dispatch must never inherit an outer marked pulse.
        if(pulse==null)ACTIVE.remove();
        else ACTIVE.set(new Frame(pulse,victim));
        try{return nativeTick.getAsBoolean();}
        finally{if(previous==null)ACTIVE.remove();else ACTIVE.set(previous);}
    }

    public static boolean mayHurt(LivingEntity victim,DamageSource source,float amount){
        var f=ACTIVE.get();
        if(f==null)return true;
        if(f.victim!=victim||f.seenHurt)return false;
        f.seenHurt=true;
        return TouchStatusLease.mayDamage(f.pulse,victim,source,amount);
    }
    private WitherPulseScope(){}
}
