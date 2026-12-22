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
    private ItemStack[] ownedDissolveItems;
    private java.util.EnumSet<EquipmentSlot> dissolveWear;
    private boolean dissolve,dissolveAdmitted,dissolveDamageAttempt;
    public CorrosionTickScope(LivingEntity victim){this.victim=victim;}
    public void capture(MobEffectInstance effect){
        pulse=TouchStatusLease.capture(TouchStatusLease.Kind.CORROSION,effect);
        hybrid=ScopedNightmareHybridStatus.capture(victim,effect);
        dissolve=ScopedNightmareHybridStatus.ownedDissolve(hybrid);
        if(dissolve&&ScopedNightmareHybridStatus.claimDissolvePulse(hybrid,victim)){
            dissolveAdmitted=true;ownedDissolveItems=new ItemStack[EquipmentSlot.values().length];
            dissolveWear=java.util.EnumSet.noneOf(EquipmentSlot.class);
            for(var slot:EquipmentSlot.values())ownedDissolveItems[slot.ordinal()]=victim.getItemBySlot(slot);
        }
    }
    public boolean mayDamage(LivingEntity subject,DamageSource source,float damage){
        if(dissolve){
            if(!dissolveAdmitted||dissolveDamageAttempt||victim!=subject||!ScopedNightmareHybridStatus.mayCorrosionDamage(hybrid,subject,source,damage))return false;
            dissolveDamageAttempt=true;observed=source;return true;
        }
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
        if(dissolve)return dissolveDamageAttempt&&dissolveAdmitted&&victim==subject&&ownedDissolveItems[slot.ordinal()]==item
            &&ScopedNightmareHybridStatus.mayCorrosionWear(hybrid,subject,observed,damage,slot,item)&&dissolveWear.add(slot);
        if(hybrid!=null)return victim==subject&&ScopedNightmareHybridStatus.mayCorrosionWear(hybrid,subject,observed,damage,slot,item);
        return pulse==null||victim==subject&&TouchStatusLease.mayWear(pulse,subject,observed,damage,slot,item);
    }
    public boolean mayCue(){
        if(dissolve)return dissolveAdmitted&&dissolveDamageAttempt&&ScopedNightmareHybridStatus.mayTick(hybrid,victim);
        if(hybrid!=null)return ScopedNightmareHybridStatus.mayTick(hybrid,victim);
        return TouchStatusLease.authorized(pulse,victim,observed);
    }
}
