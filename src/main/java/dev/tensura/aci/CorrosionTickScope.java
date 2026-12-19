package dev.tensura.aci;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/** Per-call state for one native Corrosion tick, including reentrant native callbacks. */
public final class CorrosionTickScope {
    private final LivingEntity victim;
    private TouchStatusLease.Pulse pulse;
    private DamageSource observed;
    private ScopedNightmareHybridStatus.Mark hybrid;
    public CorrosionTickScope(LivingEntity victim){this.victim=victim;}
    public void capture(MobEffectInstance effect){
        pulse=TouchStatusLease.capture(TouchStatusLease.Kind.CORROSION,effect);
        hybrid=ScopedNightmareHybridStatus.capture(victim,effect);
    }
    public boolean mayDamage(LivingEntity subject,DamageSource source,float damage){
        if(hybrid!=null){
            if(victim!=subject)return false;
            observed=source;
            return ScopedNightmareHybridStatus.mayCorrosionDamage(hybrid,subject,source,damage);
        }
        if(pulse==null)return true;
        if(victim!=subject)return false;
        observed=source;
        return TouchStatusLease.mayDamage(pulse,subject,source,damage);
    }
    public boolean mayWear(LivingEntity subject,int damage,EquipmentSlot slot,ItemStack item){
        if(hybrid!=null)return victim==subject&&ScopedNightmareHybridStatus.mayCorrosionWear(hybrid,subject,observed,damage,slot,item);
        return pulse==null||victim==subject&&TouchStatusLease.mayWear(pulse,subject,observed,damage,slot,item);
    }
    public boolean mayCue(){
        if(hybrid!=null)return ScopedNightmareHybridStatus.mayTick(hybrid,victim);
        return TouchStatusLease.authorized(pulse,victim,observed);
    }
}
