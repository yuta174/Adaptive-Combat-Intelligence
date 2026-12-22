package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.battlewill.utility.ViolentBreakArt;
import io.github.manasmods.tensura.effect.template.TensuraMobEffectInstance;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import java.lang.ref.WeakReference;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/** Track only the native Strengthen instance we witnessed. An external update gets priority. */
public final class ScopedBreakLease {
    private static final String TAG="aci_break_owner";
    private record Lease(WeakReference<Mob> foe,WeakReference<ManasSkillInstance> skill,
                         WeakReference<MobEffectInstance> effect,long end){}
    private static final WeakHashMap<Mob,Lease> ACTIVE=new WeakHashMap<>();
    private static Holder<MobEffect> strength(){return TensuraMobEffects.getReference(TensuraMobEffects.STRENGTHEN);}
    static boolean allowed(Holder<MobEffect> e){
        return e.equals(MobEffects.WEAKNESS)||e.equals(MobEffects.POISON)||e.equals(MobEffects.MOVEMENT_SLOWDOWN);
    }
    static boolean needed(Mob a){
        if(a.hasEffect(strength())||a.getActiveEffects().isEmpty()||ViolentBreakArt.harmfulEffects==null)return false;
        for(var e:a.getActiveEffects())
            if(!allowed(e.getEffect())||!ViolentBreakArt.harmfulEffects.contains(e.getEffect()))return false;
        return true;
    }
    private static TensuraMobEffectInstance info(MobEffectInstance e){return (TensuraMobEffectInstance)(Object)e;}
    static boolean install(Mob a,Mob t,ManasSkillInstance i,MobEffectInstance e,BooleanSupplier stock){
        if(!e.is(strength())||a.hasEffect(strength())||e.getAmplifier()!=0||e.getDuration()!=1200)return false;
        info(e).tensura$getOrCreateTag().putUUID(TAG,a.getUUID());
        ACTIVE.put(a,new Lease(new WeakReference<>(t),new WeakReference<>(i),new WeakReference<>(e),a.level().getGameTime()+1200));
        try{return stock.getAsBoolean();}
        finally{review(a,null,false);}
    }
    private static boolean ours(Mob a,MobEffectInstance e){
        if(e==null)return false;
        var tag=info(e).tensura$getTag();
        return tag!=null&&tag.hasUUID(TAG)&&tag.getUUID(TAG).equals(a.getUUID());
    }
    public record Before(java.util.UUID owner,int amp,int ticks){}
    public static Before capture(MobEffectInstance current){
        if(!current.is(strength()))return null;
        var tag=info(current).tensura$getTag();
        return tag!=null&&tag.hasUUID(TAG)?new Before(tag.getUUID(TAG),current.getAmplifier(),current.getDuration()):null;
    }
    public static void merged(MobEffectInstance current,MobEffectInstance incoming,Before prior){
        if(prior==null)return;
        boolean replaced=(incoming.getAmplifier()>prior.amp||
            incoming.getAmplifier()==prior.amp&&(incoming.isInfiniteDuration()||incoming.getDuration()>prior.ticks))
            &&current.getAmplifier()==incoming.getAmplifier()&&current.getDuration()==incoming.getDuration();
        var info=info(current);
        var tag=info.tensura$getOrCreateTag().copy();
        if(replaced)tag.remove(TAG);else tag.putUUID(TAG,prior.owner);
        info.tensura$setTag(tag);
    }
    private static boolean review(Mob a,Entity victim,boolean force){
        if(!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread())return true;
        var e=a.getEffect(strength());
        if(!ours(a,e)){ACTIVE.remove(a);return true;}
        var state=ACTIVE.get(a);
        if(!force&&state!=null&&state.effect.get()==e&&state.skill.get()!=null&&state.foe.get()!=null
            &&(victim==null||victim==state.foe.get())&&w.getGameTime()<state.end
            &&ScopedBattlewillHolds.breakStillOwned(a,state.foe.get(),state.skill.get()))return true;
        ACTIVE.remove(a);
        if(a.getEffect(strength())==e)a.removeEffect(strength());
        return !ours(a,a.getEffect(strength()));
    }
    public static boolean beforeHit(Mob a,Entity victim){
        return !(a instanceof io.github.manasmods.tensura.entity.monster.GoblinEntity)||review(a,victim,false);
    }
    static void pre(EntityTickEvent.Pre event){
        if(event.getEntity() instanceof io.github.manasmods.tensura.entity.monster.GoblinEntity a)review(a,null,false);
    }
    static void target(LivingChangeTargetEvent e){
        if(e.isCanceled()||e.getEntity().level().isClientSide())return;
        for(var a:new java.util.ArrayList<>(ACTIVE.keySet())){
            var state=ACTIVE.get(a);if(a==null||state==null)continue;
            var t=state.foe.get();
            if(e.getEntity()==a&&e.getNewAboutToBeSetTarget()!=t||e.getEntity()==t&&e.getNewAboutToBeSetTarget()!=a)review(a,null,true);
        }
    }
    static void leave(EntityLeaveLevelEvent event){
        if(event.getEntity().level().isClientSide())return;
        for(var a:new java.util.ArrayList<>(ACTIVE.keySet())){
            var state=ACTIVE.get(a);
            if(a!=null&&state!=null&&(a==event.getEntity()||state.foe.get()==event.getEntity()))review(a,null,true);
        }
    }
}
