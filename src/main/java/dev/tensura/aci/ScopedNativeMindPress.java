package dev.tensura.aci;

import io.github.manasmods.tensura.effect.template.TensuraMobEffectInstance;

import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.ability.SkillUtils;
import io.github.manasmods.tensura.ability.TensuraSkill;
import io.github.manasmods.tensura.ability.skill.intrinsic.CharmSkill;
import io.github.manasmods.tensura.ability.skill.unique.BewilderSkill;
import io.github.manasmods.tensura.config.ability.skill.*;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.race.RaceUtils;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import io.github.manasmods.tensura.registry.skill.ResistanceSkills;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.storage.ep.IExistence;
import io.github.manasmods.tensura.util.EnergyHelper;
import io.github.manasmods.tensura.util.ObjectSelectionHelper;
import java.util.*;
import java.util.function.*;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Zombie;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;

/** Finite original-foe Charm and Bewilder Target. Reuses provider payment, ForceTame and MindControl cleanup. */
public enum ScopedNativeMindPress implements AciApi.Adapter {
    INPUT;
    private enum Lane {
        CHARM("charm",CharmSkill.class,1,80), BEWILDER("bewilder",BewilderSkill.class,4,50);
        final ResourceLocation id;final Class<?> type;final int modes;final double base;
        Lane(String id,Class<?> type,int modes,double base){
            this.id=ResourceLocation.fromNamespaceAndPath("tensura",id);this.type=type;this.modes=modes;this.base=base;
        }
    }
    private record Quote(double amount,int duration){}
    private static final class Profile {
        static final boolean PIN=VerifiedLanes.pinnedCore()&&OfflinePackProjectileProfile.matchesManifest("/aci/profiles/skeleton-250.sha256",68);
    }
    private static final class Frame {
        final Mob a,t;final ManasSkillInstance i;final Lane lane;final Quote quote;final int key;
        boolean entered,paying,paid,installed,committed,revoked;MobEffectInstance effect;
        Frame(Mob a,Mob t,ManasSkillInstance i,Lane lane,Quote quote,int key){
            this.a=a;this.t=t;this.i=i;this.lane=lane;this.quote=quote;this.key=key;
        }
    }
    private static final ThreadLocal<Frame> ACTIVE=new ThreadLocal<>();
    private static final Map<Mob,Long> RETRY=new WeakHashMap<>();
    private static final class Declined extends RuntimeException{Declined(){super(null,null,false,false);}}
    private static boolean enabled(){return Settings.enabled&&Settings.verifiedDefaults&&Settings.scopedNativeMindPress
        &&!Settings.legacyNativeAdapters&&Profile.PIN&&StockCastOwnership.pinnedPair();}
    private static Lane shape(ManasSkillInstance i){
        if(i==null||i.getSkillId()==null)return null;
        for(var l:Lane.values())if(l.id.equals(i.getSkillId())&&i.getModes()==l.modes&&i.getSkill().getClass()==l.type
            &&(l==Lane.CHARM||"bewilder.target".equals(((BewilderSkill)i.getSkill()).getModeId(i,0))))return l;
        return null;
    }
    static AciApi.Adapter adapter(ManasSkillInstance i){return enabled()&&shape(i)!=null?INPUT:null;}
    private static Holder<MobEffect> control(){return TensuraMobEffects.getReference(TensuraMobEffects.MIND_CONTROL);}
    private static Quote quote(Mob a,Mob t,ManasSkillInstance i,Lane l){
        if(l==null||!(i.getSkill() instanceof TensuraSkill s)||s.getMagiculeCost(a,i,0)!=l.base||s.getAuraCost(a,i,0)!=0)return null;
        boolean res=SkillUtils.hasSkill(t,ResistanceSkills.SPIRITUAL_ATTACK_RESISTANCE.get());
        if(l==Lane.CHARM){
            var root=ConfigRegistry.getConfig(IntrinsicSkillConfig.class);var c=root==null?null:root.Charm;
            if(c==null||c.magiculeCost!=80||c.range!=5||c.fullMultiplier!=.25f||c.resistedMultiplier!=.2f||c.controlDuration!=6000)return null;
            double selfEp=EnergyHelper.getMaxEP(a),targetEp=EnergyHelper.getMaxEP(t);
            double threshold=selfEp*c.fullMultiplier-(res?selfEp*c.resistedMultiplier:0);
            if(!Double.isFinite(selfEp)||!Double.isFinite(targetEp)||!Double.isFinite(threshold)||targetEp<0||targetEp>threshold)return null;
            return new Quote(c.magiculeCost+targetEp,c.controlDuration);
        }
        var root=ConfigRegistry.getConfig(UniqueSkillConfig.class);var c=root==null?null:root.Bewilder;
        if(c==null||c.magiculeCostTarget!=50||c.controlDuration!=12000||c.controlResistedDuration!=6000)return null;
        return new Quote(c.magiculeCostTarget,res?c.controlResistedDuration:c.controlDuration);
    }
    private static boolean live(Mob a,Mob t,ManasSkillInstance i,Lane l){
        if(!enabled()||shape(i)!=l||l==null||t==null||(a.getClass()!=GoblinEntity.class&&!VerifiedLanes.fieldInput(a,t,i))||t.getClass()!=Zombie.class
            ||!(a.level() instanceof ServerLevel w)||t.level()!=w||!w.getServer().isSameThread()
            ||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t||a.getTarget()!=t||t.getTarget()!=a
            ||!Combat.eligibleBaseDelayedAttack(a,t)||!Combat.ordinaryMovementMob(a)||NativeOrigins.changing(a)
            ||a.isBaby()||t.isBaby()||a.isNoAi()||t.isNoAi()||a.isPassenger()||a.isVehicle()||a.isSleeping()
            ||a.isUsingItem()||a.isShiftKeyDown()||t.isInvulnerable()||a.distanceToSqr(t)>25||!a.hasLineOfSight(t)
            ||w.getNearestPlayer(a,48)!=null||w.getNearestPlayer(t,48)!=null||RaceUtils.isSpiritual(t)
            ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)||!NativeOwnership.singleOwnerLane(a,t,null)
            ||SerpentLance.summoned(a)||SerpentLance.summoned(t)||i.isTemporarySkill()||i.shouldRemove()||i.isSubInstance()
            ||i.isToggled()||i.isMastered(a)||i.getMastery()<0||!i.canInteractSkill(a)||i.onCoolDown(0)||!i.canActivateSkill(a,0))return false;
        var book=SkillAPI.getSkillsFrom(a);
        return book!=null&&book.getSkill(l.id).orElse(null)==i;
    }
    private static boolean budget(Mob a,Quote q){
        if(q==null)return false;
        var e=TensuraStorages.getExistenceFrom(a);double max=a.getAttributeValue(TensuraAttributes.MAX_MAGICULE);
        return e!=null&&Double.isFinite(max)&&Double.isFinite(e.getMagicule())&&Double.isFinite(q.amount)&&q.amount>0
            &&e.getMagicule()>=q.amount+Math.max(1,max*.1);
    }
    private static boolean ray(Mob a,Mob t){return ObjectSelectionHelper.getTargetingEntity(a,5,false)==t;}
    static boolean candidate(Mob a,ManasSkillInstance i){
        var l=shape(i);
        return a.getTarget() instanceof Mob t&&live(a,t,i,l)&&!t.hasEffect(control())&&budget(a,quote(a,t,i,l))
            &&a.level().getGameTime()>=RETRY.getOrDefault(a,0L);
    }
    static boolean aim(Mob a,LivingEntity t,ManasSkillInstance i){
        if(!(t instanceof Mob foe)||a.getTarget()!=t||!candidate(a,i))return false;
        a.lookAt(Anchor.EYES,t.getBoundingBox().getCenter());a.setYHeadRot(a.getYRot());return ray(a,foe);
    }
    @Override public AciApi.Role role(){return AciApi.Role.CONTROL;}
    @Override public int mode(){return 0;}
    @Override public boolean pressed(){return true;}
    @Override public int castTicks(Mob a,ManasSkillInstance i){return 0;}
    @Override public double range(Mob a,ManasSkillInstance i){return 5;}
    @Override public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    @Override public double priority(){return 72;}
    @Override public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return a.getTarget()==t&&candidate(a,i);}
    @Override public double estimatedMagiculeCost(Mob a,LivingEntity t,ManasSkillInstance i,double advertised){
        var q=t instanceof Mob foe?quote(a,foe,i,shape(i)):null;return q==null?Double.POSITIVE_INFINITY:q.amount;
    }
    static boolean press(Mob a,LivingEntity t,ManasSkillInstance i,int key,BooleanSupplier original){
        if(ACTIVE.get()!=null||!(t instanceof Mob foe)||!aim(a,t,i))return false;
        var lane=shape(i);var q=quote(a,foe,i,lane);if(q==null)return false;
        var f=new Frame(a,foe,i,lane,q,key);
        ACTIVE.set(f);RETRY.put(a,a.level().getGameTime()+100);
        boolean success=false;
        try{
            original.getAsBoolean();
            var data=TensuraStorages.getExistenceFrom(t);
            success=f.paid&&f.installed&&f.committed&&data!=null&&data.getPermanentOwner()==null
                &&a.getUUID().equals(data.getTemporaryOwner())&&t.getEffect(control())==f.effect;
            return success;
        }catch(Declined declined){return false;}
        finally{
            ACTIVE.remove();
            if(!success&&f.effect!=null&&t.getEffect(control())==f.effect&&a.getUUID().equals(((TensuraMobEffectInstance)(Object)f.effect).tensura$getSource()))
                t.removeEffect(control());
        }
    }
    private static Frame current(LivingEntity a){
        var f=ACTIVE.get();return f!=null&&f.a==a?f:null;
    }
    private static boolean authority(Frame f){
        var slots=TensuraStorages.getAbilityFrom(f.a);
        return !f.revoked&&live(f.a,f.t,f.i,f.lane)&&f.quote.equals(quote(f.a,f.t,f.i,f.lane))
            &&slots!=null&&slots.isAbilityInActivePreset(f.key,f.i.getSkill(),0)&&ray(f.a,f.t);
    }
    public static void entry(ManasSkillInstance i,LivingEntity a,int key,int mode,Runnable original){
        var f=current(a);if(f==null){original.run();return;}
        if(f.entered||f.i!=i||f.key!=key||mode!=0||!authority(f)||f.t.hasEffect(control()))return;
        f.entered=true;original.run();
    }
    public static LivingEntity nativeRay(LivingEntity a,Supplier<LivingEntity> original){
        var found=original.get();var f=current(a);
        return f==null||f.entered&&f.t==found&&authority(f)?found:null;
    }
    private static boolean debit(Frame f,BooleanSupplier original){
        if(!f.entered||f.paying||f.paid||!authority(f)||f.t.hasEffect(control())||!budget(f.a,f.quote))return true;
        f.paying=true;try{boolean reject=original.getAsBoolean();f.paid=!reject;return reject;}finally{f.paying=false;}
    }
    public static boolean charmDebit(LivingEntity a,double aura,double magicule,BooleanSupplier original){
        var f=current(a);if(f==null)return original.getAsBoolean();
        return f.lane!=Lane.CHARM||aura!=0||magicule!=f.quote.amount||debit(f,original);
    }
    public static boolean neutralDebit(LivingEntity a,BooleanSupplier original){
        return current(a)!=null||original.getAsBoolean();
    }
    public static boolean bewilderDebit(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier original){
        var f=current(a);if(f==null)return original.getAsBoolean();
        return f.lane!=Lane.BEWILDER||mode!=0||i!=f.i||debit(f,original);
    }
    public static boolean install(LivingEntity t,MobEffectInstance effect,Entity caster,ManasSkill i,int mode,BooleanSupplier original){
        var f=caster instanceof LivingEntity living?current(living):null;if(f==null)return original.getAsBoolean();
        if(!f.paid||f.effect!=null||f.t!=t||f.i.getSkill()!=i||mode!=0||!authority(f)||t.hasEffect(control())
            ||!effect.is(control())||effect.getAmplifier()!=0||effect.getDuration()!=f.quote.duration)return false;
        f.effect=effect;
        boolean result=original.getAsBoolean();
        f.installed=result&&t.getEffect(control())==effect&&f.a.getUUID().equals(((TensuraMobEffectInstance)(Object)effect).tensura$getSource());
        return f.installed;
    }
    public static void owner(LivingEntity caster,IExistence status,UUID value,Runnable original){
        var f=current(caster);if(f==null){original.run();return;}
        if(!f.installed||f.committed||f.effect!=f.t.getEffect(control())||!authority(f)
            ||status!=TensuraStorages.getExistenceFrom(f.t)||!f.a.getUUID().equals(value)
            ||status.getPermanentOwner()!=null||status.getTemporaryOwner()!=null)throw new Declined();
        original.run();
        f.committed=value.equals(status.getTemporaryOwner());if(!f.committed)throw new Declined();
    }
    static void target(LivingChangeTargetEvent e){
        var f=ACTIVE.get();
        if(f==null||f.committed||e.isCanceled())return;
        if(e.getEntity()==f.a&&e.getNewAboutToBeSetTarget()!=f.t||e.getEntity()==f.t&&e.getNewAboutToBeSetTarget()!=f.a)f.revoked=true;
    }
    static void leave(EntityLeaveLevelEvent e){
        var f=ACTIVE.get();
        if(f!=null&&!f.committed&&(f.a==e.getEntity()||f.t==e.getEntity()))f.revoked=true;
    }
}
