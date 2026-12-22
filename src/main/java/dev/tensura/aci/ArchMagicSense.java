package dev.tensura.aci;

import dev.architectury.event.EventResult;
import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.ability.skill.extra.MagicSenseSkill;
import io.github.manasmods.tensura.config.ability.skill.ExtraSkillConfig;
import io.github.manasmods.tensura.entity.monster.ArchDaemonEntity;
import io.github.manasmods.tensura.entity.human.ShizuEntity;
import java.util.function.BooleanSupplier;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import io.github.manasmods.tensura.storage.TensuraStorages;
import java.util.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;

/** A native counter to the loss of an already selected, concealing hostile mob. */
public final class ArchMagicSense {
    static final ResourceLocation ID=ResourceLocation.parse("tensura:magic_sense");
    private static final ResourceLocation SHIZU=ResourceLocation.parse("tensura:shizu");
    private static final String OWN="tensura_aci_arch_magic_sense_v1";
    private static final ThreadLocal<Start> START=new ThreadLocal<>();
    private static final Map<Mob,Lease> LEASE=new WeakHashMap<>();
    private static final Map<Mob,Long> LAST=new WeakHashMap<>();
    // NPC Manas skill upkeep is scheduled every 100 server ticks. A full
    // lease spans a native upkeep window; early interruption keeps native timing.
    private static final int WINDOW=105, SPACING=200;
    private record Lease(UUID target, long until){}
    private static final class Start {
        final Mob a,t; final ManasSkillInstance i; final int key; boolean entered,storing;
        Start(Mob a,Mob t,ManasSkillInstance i,int key){this.a=a;this.t=t;this.i=i;this.key=key;}
    }
    private static final class Declined extends RuntimeException {
        Declined(){super(null,null,false,false);}
    }
    private ArchMagicSense(){}
    private static boolean shizu(Mob actor){
        return actor.getClass()==ShizuEntity.class&&SHIZU.equals(BuiltInRegistries.ENTITY_TYPE.getKey(actor.getType()));
    }
    private static boolean supported(Mob actor){
        return actor.getClass()==ArchDaemonEntity.class?Settings.archMagicSense:shizu(actor)&&Settings.shizuMagicSense;
    }
    private static boolean shizuSafe(Mob actor,Mob foe){
        var x=TensuraStorages.getExistenceFrom(actor);
        return !Combat.operatorDisabled(actor)&&!Settings.blocked.contains(SHIZU.toString())&&!actor.isNoAi()&&!actor.isBaby()
            &&(Settings.namespaces.contains("tensura")||Settings.entities.contains(SHIZU.toString()))
            &&Combat.currentHostile(actor)==foe&&x!=null&&x.getHarvestTick()<=0&&x.getHarvestGiftTick()<=0
            &&!StockCastOwnership.blocksAci(actor)&&!StockCastOwnership.blocksAci(foe)&&VerifiedLanes.pinnedCore();
    }
    private static boolean shape(ManasSkillInstance i){
        return i!=null&&ID.equals(i.getSkillId())&&i.getSkill().getClass()==MagicSenseSkill.class&&i.getModes()==1;
    }
    private static boolean active(Mob a){return a.getPersistentData().getBoolean(OWN);}
    static boolean owned(Mob a){return active(a);}
    private static double sense(LivingEntity a){return a.getAttributeValue(TensuraAttributes.PRESENCE_SENSE);}
    private static double conceal(LivingEntity a){return a.getAttributeValue(TensuraAttributes.PRESENCE_CONCEALMENT);}
    private static boolean scope(Mob a,Mob t,ManasSkillInstance i,boolean running){
        if(!Settings.enabled||!supported(a)||!Settings.verifiedDefaults||Settings.legacyNativeAdapters
            ||!shape(i)||!(a.level() instanceof ServerLevel l)
            ||!l.getServer().isSameThread()||!OfflinePackProjectileProfile.matches()
            ||a.level()!=t.level()||l.getEntity(a.getUUID())!=a||l.getEntity(t.getUUID())!=t
            ||a.getTarget()!=t||!BuiltInRegistries.ENTITY_TYPE.getKey(t.getType()).getNamespace().equals("minecraft")
            ||a.distanceToSqr(t)>144||!a.hasLineOfSight(t)||!VerifiedLanes.fieldOpponent(a,t)
            ||(shizu(a)?!shizuSafe(a,t):!Combat.ordinaryMovementMob(a)||!Combat.eligibleBaseDelayedAttack(a,t))
            ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)||SerpentLance.summoned(a)||SerpentLance.summoned(t)
            ||a.isPassenger()||a.isVehicle()||a.isSleeping()||!running&&(a.isUsingItem()||a.isShiftKeyDown())
            ||i.isTemporarySkill()||i.shouldRemove()||i.getMastery()<0||i.getMastery()>500||i.isMastered(a)
            ||!i.canInteractSkill(a)||!t.hasEffect(TensuraMobEffects.getReference(TensuraMobEffects.PRESENCE_CONCEALMENT)))return false;
        var cfg=ConfigRegistry.getConfig(ExtraSkillConfig.class).MagicSense;
        var storage=SkillAPI.getSkillsFrom(a);var x=TensuraStorages.getExistenceFrom(a);
        if(cfg==null||cfg.presenceSensePress!=.5||cfg.presenceSenseMastered!=1.0||cfg.magiculeCost!=5
            ||storage==null||TensuraStorages.getAbilityFrom(a)==null||storage.getSkill(ID).orElse(null)!=i||x==null||l.players().stream().anyMatch(p->p.distanceToSqr(a)<256))return false;
        double s=sense(a),c=conceal(t),mp=x.getMagicule();
        if(!Double.isFinite(s)||!Double.isFinite(c)||!Double.isFinite(mp)||c<1)return false;
        if(running)return i.isToggled()&&s>c&&mp>=25;
        double max=a.getAttributeValue(TensuraAttributes.MAX_MAGICULE);
        return !active(a)&&!i.isToggled()&&!i.onCoolDown(0)&&i.canActivateSkill(a,0)&&storage.getHeldSkills().isEmpty()
            &&s<=c&&s+.5>c&&Double.isFinite(max)&&max>0&&mp>=max*.1+50
            &&l.getGameTime()-LAST.getOrDefault(a,-1000L)>=SPACING;
    }
    /** Called only where the native condition was about to clear the actor's current target. */
    public static boolean defend(Mob a,LivingEntity hidden,double searchRadius){
        if(!supported(a)||START.get()!=null||!(hidden instanceof Mob t)||searchRadius!=40||active(a))return false;
        var storage=SkillAPI.getSkillsFrom(a);if(storage==null)return false;
        var i=storage.getSkill(ID).orElse(null);
        if(!scope(a,t,i,false))return false;
        var slot=NativeSlot.choose(a,i,0,true);if(slot==null||shizu(a)&&!slot.temporary())return false;
        var start=new Start(a,t,i,slot.index());double before=sense(a);START.set(start);
        try{
            slot.perform(a,i,0,()->scope(a,t,i,false)&&storage.startHoldSkill(i,slot.index(),0));
        }finally{
            START.remove();
            var it=storage.getHeldSkills().iterator();
            while(it.hasNext()){
                var h=it.next();if(!h.matches(i.getSkill(),0,slot.index()))continue;
                it.remove();i.getSkill().removeAttributeModifiers(i,a,0);
            }
        }
        if(!start.entered||!i.isToggled())return false;
        a.getPersistentData().putBoolean(OWN,true);
        LAST.put(a,a.level().getGameTime());
        LEASE.put(a,new Lease(t.getUUID(),a.level().getGameTime()+WINDOW));
        if(Math.abs(sense(a)-before-.5)>1e-8||!scope(a,t,i,true)){release(a,i);return false;}
        return sense(a)>conceal(t);
    }
    public static boolean shizuScoped(LivingEntity a){
        var x=START.get();return x!=null&&x.a==a&&shizu(x.a);
    }
    public static boolean shizuStore(LivingEntity a,ManasSkillInstance i,int key,int mode,BooleanSupplier nativeStart){
        var x=START.get();
        if(x==null||x.a!=a||x.i!=i||x.key!=key||mode!=0||x.storing)return false;
        x.storing=true;
        try{return nativeStart.getAsBoolean()&&x.entered;}catch(Declined expected){return false;}
    }
    public static void shizuDispatch(LivingEntity a,ManasSkillInstance i,int key,int mode,Runnable nativePress){
        var x=START.get();
        if(x==null||x.a!=a||x.i!=i||x.key!=key||mode!=0||!x.storing||x.entered||!scope(x.a,x.t,x.i,false))
            throw new Declined();
        nativePress.run();
    }
    public static boolean allowPress(LivingEntity e,ManasSkillInstance i,int key,int mode){
        var x=START.get();
        if(x==null||x.a!=e){
            if(e instanceof Mob a&&active(a)&&shape(i)){a.getPersistentData().remove(OWN);LEASE.remove(a);}
            return true;
        }
        if(x.entered||x.i!=i||x.key!=key||mode!=0||!scope(x.a,x.t,i,false))return false;
        x.entered=true;return true;
    }
    /** Intercept only our own expired lease before native insufficient-reserve cleanup can use the mastered decrement. */
    public static boolean nativeTick(LivingEntity e,ManasSkillInstance i){
        if(!(e instanceof Mob a)||!active(a)||!shape(i))return false;
        if(!(a.level() instanceof ServerLevel l)||!l.getServer().isSameThread())return false;
        var lease=LEASE.get(a);
        if(lease!=null&&l.getGameTime()<lease.until&&l.getEntity(lease.target) instanceof Mob t&&scope(a,t,i,true))return false;
        release(a,i);return true;
    }
    private static void release(Mob a,ManasSkillInstance i){
        if(!active(a))return;
        a.getPersistentData().remove(OWN);LEASE.remove(a);
        if(!shape(i)||!i.isToggled())return;
        // Unmastered Magic Sense's normal native manual-off press subtracts exactly +0.5.
        // Do not route lease cleanup through another activate/cost/hold event.
        i.getSkill().onPressed(i,a,0,0);
        var storage=SkillAPI.getSkillsFrom(a);if(storage!=null)storage.checkAndMarkDirty(i);
    }
    static void register(){
        SkillEvents.REMOVE_SKILL.register((i,e,ignored)->{
            if(e instanceof Mob a&&shape(i)&&active(a)&&a.level() instanceof ServerLevel l&&l.getServer().isSameThread())release(a,i);
            return EventResult.pass();
        });
    }
    static void afterMobTick(Mob a){
        if((a.getClass()!=ArchDaemonEntity.class&&!shizu(a))||!active(a)||!(a.level() instanceof ServerLevel l)||!l.getServer().isSameThread())return;
        var storage=SkillAPI.getSkillsFrom(a);var i=storage==null?null:storage.getSkill(ID).orElse(null);
        if(i==null){a.getPersistentData().remove(OWN);LEASE.remove(a);return;}
        nativeTick(a,i);
    }
}
