package dev.tensura.aci;

import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.SkillUtils;
import io.github.manasmods.tensura.ability.skill.extra.ShadowMotionSkill;
import io.github.manasmods.tensura.config.ability.skill.ExtraSkillConfig;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.EnergyHelper;
import java.lang.ref.WeakReference;
import java.util.List;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.entity.monster.Endermite;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/** Short, self-only native Shadow Motion mode zero. Native presence checks can see the original foe only. */
public final class EndermanShadowVeil {
    private static final String MARK="aci_192_scoped_shadow_veil";
    private static final int MODE=0, MAX_TICKS=63, SPACING=160, SHORT_RETRY=20;
    private static final double COST=10;
    private static final WeakHashMap<EnderMan,Session> ACTIVE=new WeakHashMap<>();
    private static final WeakHashMap<EnderMan,Lease> APPLIED=new WeakHashMap<>();
    private static final WeakHashMap<EnderMan,Long> LAST=new WeakHashMap<>();
    private static final ThreadLocal<Pulse> INPUT=new ThreadLocal<>();
    private static final ThreadLocal<Scan> SCAN=new ThreadLocal<>();
    private static final class Session {
        final WeakReference<Endermite> foe;
        final WeakReference<ManasSkillInstance> skill;
        int next;
        boolean nativeCleared;
        Session(Endermite t,ManasSkillInstance i){foe=new WeakReference<>(t);skill=new WeakReference<>(i);}
    }
    private record Scan(EnderMan actor, Session session) {}
    private record Lease(Session session, MobEffectInstance effect,long at) {}
    private static final class Pulse {
        final EnderMan actor;final Session s; final ManasSkillInstance i;final int when,key;
        boolean entered,debited,wrote,foreign;
        MobEffectInstance incoming;
        Pulse(EnderMan a,Session s,ManasSkillInstance i,int key){actor=a;this.s=s;this.i=i;this.key=key;when=s.next;}
    }
    private EndermanShadowVeil(){}
    public static boolean enabled(){return Settings.endermanShadowVeil&&Settings.enabled&&Settings.verifiedDefaults&&!Settings.legacyNativeAdapters;}
    private static net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect> effect(){
        return TensuraMobEffects.getReference(TensuraMobEffects.SHADOW_STEP);
    }
    private static boolean shape(MobEffectInstance e){return e!=null&&e.is(effect())&&e.getAmplifier()==0&&e.getDuration()>0&&e.getDuration()<=5;}
    private static boolean valid(EnderMan a,Session s,boolean start){
        var t=s.foe.get();var i=s.skill.get();
        if(!enabled()||t==null||i==null||a.getClass()!=EnderMan.class||a.getType()!=EntityType.ENDERMAN
            ||t.getClass()!=Endermite.class||t.getType()!=EntityType.ENDERMITE||!(a.level() instanceof ServerLevel l)
            ||!l.getServer().isSameThread()||l!=t.level()||l.getEntity(a.getUUID())!=a||l.getEntity(t.getUUID())!=t
            ||!OfflinePackProjectileProfile.matches()||!VerifiedLanes.pinnedCore()||!a.isAlive()||!t.isAlive()
            ||a.isRemoved()||t.isRemoved()||a.isNoAi()||a.isPassenger()||a.isVehicle()||a.isSleeping()||a.isUsingItem()
            ||t.isPassenger()||t.isVehicle()||a.isShiftKeyDown()||a.isInWaterOrRain()||a.getCarriedBlock()!=null
            ||a.hasCustomName()||a.getAirSupply()<65||a.getHealth()>a.getMaxHealth()*.55F||a.getTarget()!=t
            ||(t.getTarget()!=a&&(t.getTarget()!=null||!s.nativeCleared||start))
            ||a.distanceToSqr(t)<4||a.distanceToSqr(t)>81||!a.canAttack(t)||!a.hasLineOfSight(t)
            ||Combat.friendly(a,t)||!EndermanShadowStep.free(a)||!EndermanShadowStep.free(t)
            ||SkillUtils.shouldCancelTeleportation(a)||l.getMaxLocalRawBrightness(a.blockPosition())>10
            ||l.players().stream().anyMatch(p->p.distanceToSqr(a)<1600||p.distanceToSqr(t)<1600)
            ||Settings.blocked.contains("minecraft:enderman")||Combat.operatorDisabled(a)||StockCastOwnership.blocksAci(a)
            ||!EndermanShadowStep.ID.equals(i.getSkillId())||i.getSkill().getClass()!=ShadowMotionSkill.class||i.getModes()!=3
            ||i.isTemporarySkill()||i.shouldRemove()||i.isToggled()||!Double.isFinite(i.getMastery())||i.getMastery()<0
            ||i.isMastered(a)||i.onCoolDown(MODE)||!i.canInteractSkill(a)||!i.canActivateSkill(a,MODE)
            ||a.hasEffect(TensuraMobEffects.getReference(TensuraMobEffects.MAGIC_INTERFERENCE)))return false;
        var conf=ConfigRegistry.getConfig(ExtraSkillConfig.class).ShadowMotion; var spell=(ShadowMotionSkill)i.getSkill();
        var store=SkillAPI.getSkillsFrom(a);
        return conf!=null&&conf.magiculeCost==COST&&spell.getMagiculeCost(a,i,MODE)==COST&&spell.getAuraCost(a,i,MODE)==0
            &&store!=null&&store.getSkill(EndermanShadowStep.ID).orElse(null)==i&&TensuraStorages.getAbilityFrom(a)!=null
            &&DirectVoiceCannon.loaded(l,a.getEyePosition(),t.getEyePosition())&&DirectVoiceCannon.clear(l,a,a.getEyePosition(),t.getEyePosition());
    }
    private static boolean hasOwnEffect(EnderMan a,Session s){
        var e=a.getEffect(effect());var lease=APPLIED.get(a);
        return e==null||lease!=null&&lease.session==s&&lease.effect==e&&shape(e)&&a.level().getGameTime()-lease.at<=5;
    }
    private static boolean budget(EnderMan a){
        double current=TensuraStorages.getExistenceFrom(a).getMagicule(), max=EnergyHelper.getMaxMagicule(a);
        return Double.isFinite(current)&&Double.isFinite(max)&&current>=COST+Math.max(1,max*.1);
    }
    private static boolean slot(Pulse p){return TensuraStorages.getAbilityFrom(p.actor).isAbilityInActivePreset(p.key,p.i.getSkill(),MODE);}
    static void tick(EntityTickEvent.Post e){
        if(!(e.getEntity() instanceof EnderMan a)||a.getClass()!=EnderMan.class
                ||!(a.level() instanceof ServerLevel l)||INPUT.get()!=null)return;
        // Persistence only protects a very short orphaned effect; it never restores a cast.
        if(a.getPersistentData().getBoolean(MARK)&&a.getEffect(effect())==null){
            a.getPersistentData().remove(MARK);APPLIED.remove(a);
        }
        if(!enabled())return;
        long now=l.getGameTime();var applied=APPLIED.get(a);
        if(applied!=null&&applied.effect!=a.getEffect(effect()))APPLIED.remove(a,applied);
        var sess=ACTIVE.get(a);boolean start=sess==null;
        if(start){
            if(a.tickCount<12||a.tickCount%5!=0||now-LAST.getOrDefault(a,-300L)<SHORT_RETRY
                    ||!(a.getTarget() instanceof Endermite t)||a.hasEffect(effect()))return;
            var st=SkillAPI.getSkillsFrom(a);if(st==null)return;
            var i=st.getSkill(EndermanShadowStep.ID).orElse(null);if(i==null)return;
            sess=new Session(t,i);
        }
        if(Combat.progressionBusy(a)||!valid(a,sess,start)||!hasOwnEffect(a,sess)
                ||sess.next>=MAX_TICKS||sess.next%20==0&&!budget(a)){
            if(!start)ACTIVE.remove(a,sess);
            return;
        }
        var store=SkillAPI.getSkillsFrom(a);var i=sess.skill.get();
        if(i==null||!store.getHeldSkills().isEmpty()){
            if(!start)ACTIVE.remove(a,sess);
            return;
        }
        var selected=NativeSlot.choose(a,i,MODE,true);
        if(selected==null){if(!start)ACTIVE.remove(a,sess);return;}
        var p=new Pulse(a,sess,i,selected.index());
        if(start){LAST.put(a,now);ACTIVE.put(a,sess);}
        INPUT.set(p);
        boolean worked=false;
        try{
            worked=selected.perform(a,i,MODE,()->valid(a,p.s,start)&&hasOwnEffect(a,p.s)
                &&(!start||store.startHoldSkill(i,p.key,MODE)
                    &&store.getHeldSkills().stream().anyMatch(h->h.matches(i.getSkill(),MODE,p.key)))
                &&i.onHeld(a,p.when,MODE))&&p.wrote;
        }finally{
            INPUT.remove();
            if(start) {
                var it=store.getHeldSkills().iterator();
                while(it.hasNext()){
                    var h=it.next();if(!h.matches(i.getSkill(),MODE,p.key))continue;
                    it.remove();i.getSkill().removeAttributeModifiers(i,a,MODE);
                }
            }
            if(worked){sess.next++;LAST.put(a,now+SPACING-SHORT_RETRY);}
            if(!worked||sess.next>=MAX_TICKS)ACTIVE.remove(a,sess);
        }
    }
    public static boolean scoped(LivingEntity a){var p=INPUT.get();return p!=null&&p.actor==a;}
    public static boolean enter(ManasSkillInstance i,LivingEntity a,int at,int mode){
        var p=INPUT.get();if(p==null||p.actor!=a)return true;
        if(p.entered||p.i!=i||p.when!=at||mode!=MODE||!slot(p)||!valid(p.actor,p.s,p.when==0)
                ||!hasOwnEffect(p.actor,p.s))return false;
        p.entered=true;return true;
    }
    public static boolean outOfEnergy(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier nativeCheck){
        var p=INPUT.get();if(p==null||p.actor!=a)return nativeCheck.getAsBoolean();
        if(!p.entered||p.debited||p.when%20!=0||p.i!=i||mode!=MODE||!slot(p)
                ||!valid(p.actor,p.s,p.when==0)||!budget(p.actor)||!hasOwnEffect(p.actor,p.s))return true;
        p.debited=!nativeCheck.getAsBoolean();return !p.debited;
    }
    public static boolean write(LivingEntity a,MobEffectInstance e,BooleanSupplier nativeWrite){
        var p=INPUT.get();if(p==null||p.actor!=a)return nativeWrite.getAsBoolean();
        if(!p.entered||p.wrote||p.incoming!=null||p.when%20==0&&!p.debited||!slot(p)
                ||!shape(e)||!valid(p.actor,p.s,p.when==0)||!hasOwnEffect(p.actor,p.s))return false;
        p.incoming=e;
        var accepted=nativeWrite.getAsBoolean();
        var active=p.actor.getEffect(effect());
        if(p.foreign||!shape(active))return accepted;
        // Native refresh keeps the same instance; mark the exact installed object, not all effects on this mob.
        APPLIED.put(p.actor,new Lease(p.s,active,a.level().getGameTime()));
        p.actor.getPersistentData().putBoolean(MARK,true);
        p.wrote=true;return accepted;
    }
    static void effectAdded(MobEffectEvent.Added e){
        if(!(e.getEntity() instanceof EnderMan a)||!e.getEffectInstance().is(effect()))return;
        var p=INPUT.get();
        if(p!=null&&p.actor==a){if(p.incoming==e.getEffectInstance())return;p.foreign=true;}
        // External native/toggled applications do not acquire ACI ownership.
        APPLIED.remove(a);ACTIVE.remove(a);a.getPersistentData().remove(MARK);
    }
    public static void scan(LivingEntity a,double radius,Runnable nativeScan){
        if(!(a instanceof EnderMan end)){nativeScan.run();return;}
        var lease=APPLIED.get(end);
        if(lease==null||end.getEffect(effect())!=lease.effect){
            if(!end.getPersistentData().getBoolean(MARK))nativeScan.run();
            return;
        }
        // An old ACI-owned effect can finish its natural five-tick lifetime, but cannot widen after a retarget.
        var s=lease.session;var t=s.foe.get();
        if(radius!=40||SCAN.get()!=null||!shape(lease.effect)||a.level().getGameTime()-lease.at>5
                ||!valid(end,s,false)||t==null||t.getTarget()!=end)return;
        SCAN.set(new Scan(end,s));
        try{
            nativeScan.run();
            if(t.getTarget()==null)s.nativeCleared=true;
        }finally{SCAN.remove();}
    }
    public static <T extends LivingEntity> List<T> find(Class<T> type,AABB bounds,LivingEntity a,Supplier<List<T>> nativeFind){
        var at=SCAN.get();if(at==null||at.actor!=a)return nativeFind.get();
        var t=at.session.foe.get();
        if(t==null||!type.isInstance(t)||!t.isAlive()||t.isRemoved()||t.isSpectator()
                ||t.level()!=a.level()||t.getTarget()!=a||!bounds.intersects(t.getBoundingBox()))return List.of();
        return List.of(type.cast(t));
    }
}
