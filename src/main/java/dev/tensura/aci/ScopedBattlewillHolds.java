package dev.tensura.aci;

import dev.tensura.aci.mixin.ScopedBattlewillHoldConfig;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.ability.TensuraSkill;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.storage.ep.IExistence;
import io.github.manasmods.tensura.util.EnergyHelper;
import java.util.WeakHashMap;
import java.util.function.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Zombie;

/** Scoped native held utility skills, not presses, toggles, aura grants or synthetic cooldowns. */
public enum ScopedBattlewillHolds implements AciApi.Adapter {
    RESERVE("battlewill","BattlewillArt",30,200,0),
    FORM("formhide","FormhideArt",8,15,0),
    HAZE("haze","HazeArt",8,20,1),
    BREAK("violent_break","ViolentBreakArt",60,150,0);
    public static final String PKG="io.github.manasmods.tensura.ability.battlewill.utility.";
    private final ResourceLocation id;private final String type;private final int stop;private final double accessAura;private final int amp;
    ScopedBattlewillHolds(String id,String type,int stop,double accessAura,int amp){
        this.id=ResourceLocation.parse("tensura:"+id);this.type=type;this.stop=stop;this.accessAura=accessAura;this.amp=amp;
    }
    private static final class Profile {
        static final boolean MATCH=OfflinePackProjectileProfile.matches()
            ||OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11);
    }
    static ScopedBattlewillHolds adapter(ManasSkillInstance i){
        if(i==null||!Settings.enabled||!Settings.verifiedDefaults||!Settings.scopedBattlewillHolds||Settings.legacyNativeAdapters
            ||!Profile.MATCH||!StockCastOwnership.pinnedPair()||i.getModes()!=1)return null;
        for(var rule:values())if((rule!=BREAK||Settings.violentBreak)&&rule.id.equals(i.getSkillId())&&i.getSkill().getClass().getName().equals(PKG+rule.type))return rule;
        return null;
    }
    private static final ThreadLocal<Pulse> ACTIVE=new ThreadLocal<>();
    private static final WeakHashMap<Mob,Trail> TRAILS=new WeakHashMap<>();
    private static final class Trail {
        final ScopedBattlewillHolds lane;final Mob foe;final ManasSkillInstance skill;final long start;final ServerLevel world;
        final int key;int last=-1;boolean paid;
        MobEffectInstance status;
        Trail(ScopedBattlewillHolds lane,Mob a,Mob foe,ManasSkillInstance i,int k){
            this.lane=lane;this.foe=foe;this.skill=i;this.key=k;this.world=(ServerLevel)a.level();this.start=world.getGameTime();
        }
    }
    private static final class Pulse {
        final Trail trail;final Mob caster;final int held;final IExistence data;final double mp,ap,due;
        boolean paying,bill,gained;int effects;
        Pulse(Trail t,Mob a,int held){
            trail=t;caster=a;this.held=held;data=TensuraStorages.getExistenceFrom(a);
            mp=data.getMagicule();ap=data.getAura();due=EnergyHelper.getMaxMagicule(a)/100;
        }
    }
    private static boolean pinned(ScopedBattlewillHolds lane,TensuraSkill spell,Mob a,ManasSkillInstance i){
        if(spell.getMagiculeCost(a,i,0)!=0||spell.getAuraCost(a,i,0)!=lane.accessAura)return false;
        if(lane==BREAK){
            var cfg=ScopedBattlewillHoldConfig.Break.aci$get();
            return cfg!=null&&cfg.holdTime==60&&cfg.strengthenLevel==1&&cfg.strengthenTime==1200
                &&a.getMainHandItem().isEmpty()&&a.getOffhandItem().isEmpty()&&a.onGround()&&!a.isInLiquid();
        }
        if(lane==RESERVE)return ScopedBattlewillHoldConfig.aci$battlewill().percentage==1;
        return lane==FORM?ScopedBattlewillHoldConfig.aci$formhide().concealment==1:ScopedBattlewillHoldConfig.aci$haze().concealment==2;
    }
    private static boolean live(ScopedBattlewillHolds lane,Mob a,Mob t,ManasSkillInstance i){
        if(adapter(i)!=lane||a.getClass()!=GoblinEntity.class||t.getClass()!=Zombie.class
            ||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()||t.level()!=w
            ||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t||a.getTarget()!=t||t.getTarget()!=a||!a.isAlive()||!t.isAlive()
            ||a.isBaby()||t.isBaby()||t.isNoAi()||t.isInvulnerable()||!t.isPickable()||!Combat.eligibleBaseDelayedAttack(a,t)
            ||a.isPassenger()||a.isVehicle()||a.isShiftKeyDown()||a.isUsingItem()||a.isSleeping()||NativeOrigins.changing(a)
            ||StockCastOwnership.blocksAci(a)||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)
            ||!NativeOwnership.singleOwnerLane(a,t,null)||SerpentLance.summoned(a)||SerpentLance.summoned(t)
            ||w.getNearestPlayer(a,64)!=null||w.getNearestPlayer(t,64)!=null||!a.hasLineOfSight(t)||a.distanceToSqr(t)>256
            ||a.distanceToSqr(t)<(lane==RESERVE?64:lane==BREAK?0:9)||!(i.getSkill() instanceof TensuraSkill spell)||!pinned(lane,spell,a,i)
            ||i.isTemporarySkill()||i.isSubInstance()||i.shouldRemove()||i.isToggled()||i.getMastery()<0||i.isMastered(a)
            ||!i.canInteractSkill(a))return false;
        var storage=SkillAPI.getSkillsFrom(a);return storage!=null&&storage.getSkill(i.getSkillId()).orElse(null)==i;
    }
    private static boolean funds(ScopedBattlewillHolds rule,Mob a,Trail t){
        var ep=TensuraStorages.getExistenceFrom(a);
        double maxAura=EnergyHelper.getMaxAura(a);
        if(ep==null||!Double.isFinite(ep.getAura())||!Double.isFinite(maxAura)||maxAura<=0)return false;
        if(rule==RESERVE){
            double max=EnergyHelper.getMaxMagicule(a),cost=max/100;
            return a.getAttribute(TensuraAttributes.MAX_AURA)!=null&&Double.isFinite(max)&&max>=100
                &&Double.isFinite(ep.getMagicule())&&ep.getMagicule()>=cost+max*.2&&ep.getAura()>=0
                &&ep.getAura()<maxAura*.35&&ep.getAura()+cost<=maxAura*.85;
        }
        if(rule==BREAK)return ScopedBreakLease.needed(a)&&ep.getAura()>=rule.accessAura+Math.max(1,maxAura*.1);
        var current=a.getEffect(TensuraMobEffects.getReference(TensuraMobEffects.PRESENCE_CONCEALMENT));
        return (current==null||t!=null&&t.status==current&&current.getAmplifier()==rule.amp)
            &&(t!=null&&t.paid||ep.getAura()>=rule.accessAura+Math.max(1,maxAura*.1));
    }
    private static Trail find(Mob a,ManasSkillInstance i){
        var t=TRAILS.get(a);
        if(t==null)return null;
        if(a.level()!=t.world||t.skill!=i||t.world.getGameTime()-t.start>t.lane.stop+1){TRAILS.remove(a);return null;}
        return t;
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        var rule=adapter(i);
        return rule!=null&&a.getTarget() instanceof Mob t&&live(rule,a,t,i)&&funds(rule,a,find(a,i))
            &&!i.onCoolDown(0)&&i.canActivateSkill(a,0);
    }
    public AciApi.Role role(){return AciApi.Role.CONTROL;}
    public int mode(){return 0;}
    public double range(Mob a,ManasSkillInstance i){return 16;}
    public double priority(){return this==RESERVE?90:68;}
    public int castTicks(Mob a,ManasSkillInstance i){return stop+1;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return t==a.getTarget()&&candidate(a,i);}
    public double estimatedMagiculeCost(Mob a,LivingEntity foe,ManasSkillInstance i,double ignored){
        return this==RESERVE?EnergyHelper.getMaxMagicule(a)/100:0;
    }
    private static boolean owns(Trail t,Mob a){
        if(!live(t.lane,a,t.foe,t.skill)||t.world.getGameTime()-t.start>t.lane.stop+1)return false;
        var slots=TensuraStorages.getAbilityFrom(a);
        return slots!=null&&slots.isAbilityInActivePreset(t.key,t.skill.getSkill(),0);
    }
    static boolean hold(ScopedBattlewillHolds rule,Mob a,LivingEntity target,ManasSkillInstance i,int key,int held,BooleanSupplier original){
        if(ACTIVE.get()!=null||!(target instanceof Mob foe)||held<0||held>rule.stop)return false;
        var context=find(a,i);
        if(held==0){
            if(context!=null||!candidate(a,i))return false;
            context=new Trail(rule,a,foe,i,key);TRAILS.put(a,context);
        }
        if(context==null||context.foe!=foe||context.lane!=rule||context.key!=key
            ||context.last+1!=held||!owns(context,a)||!funds(rule,a,context)){
            TRAILS.remove(a);return false;
        }
        var p=new Pulse(context,a,held);context.last=held;ACTIVE.set(p);
        try{
            boolean result=original.getAsBoolean();
            return result&&held<rule.stop&&(rule==BREAK||rule==RESERVE||(held==0?p.effects>0:context.paid));
        }finally{
            ACTIVE.remove();
            if(held>=rule.stop||held==0&&rule!=RESERVE&&rule!=BREAK&&(!context.paid||p.effects==0))TRAILS.remove(a);
        }
    }
    static void finish(Mob a){TRAILS.remove(a);}
    private static Pulse get(LivingEntity a){var p=ACTIVE.get();return p!=null&&p.caster==a?p:null;}
    public static boolean heldIdentity(LivingEntity a,ManasSkillInstance i,int d,int mode){
        var p=get(a);
        return p==null||i==p.trail.skill&&d==p.held&&mode==0&&owns(p.trail,p.caster);
    }
    public static boolean debit(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier nativePay){
        var p=get(a);if(p==null)return nativePay.getAsBoolean();
        if(p.trail.lane==RESERVE||p.held!=(p.trail.lane==BREAK?60:0)||p.trail.paid||p.paying||mode!=0||i!=p.trail.skill
            ||!owns(p.trail,p.caster)||!funds(p.trail.lane,p.caster,p.trail))return true;
        p.paying=true;
        try{boolean fail=nativePay.getAsBoolean();p.trail.paid=!fail&&(p.trail.lane!=BREAK||
            (p.data==TensuraStorages.getExistenceFrom(p.caster)&&Math.abs(p.ap-p.data.getAura()-150)<1e-6&&p.mp==p.data.getMagicule()));
            return !p.trail.paid;}finally{p.paying=false;}
    }
    static boolean breakStillOwned(Mob a,Mob foe,ManasSkillInstance i){
        return foe!=null&&live(BREAK,a,foe,i);
    }
    public static void cleanse(LivingEntity a,net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect> type,
                               int amount,Runnable stock){
        var p=get(a);
        if(p==null){stock.run();return;}
        if(p.trail.lane==BREAK&&p.held==60&&p.trail.paid&&amount==1&&owns(p.trail,p.caster)
            &&ScopedBreakLease.allowed(type)&&a.hasEffect(type))stock.run();
    }
    public static boolean strengthen(LivingEntity a,MobEffectInstance effect,BooleanSupplier stock){
        var p=get(a);
        if(p==null)return stock.getAsBoolean();
        if(p.trail.lane!=BREAK||p.held!=60||!p.trail.paid||p.effects!=0||!owns(p.trail,p.caster))return false;
        p.effects++;
        return ScopedBreakLease.install(p.caster,p.trail.foe,p.trail.skill,effect,stock);
    }
    public static boolean conceal(LivingEntity a,MobEffectInstance effect,BooleanSupplier nativeEffect){
        var p=get(a);if(p==null)return nativeEffect.getAsBoolean();
        var n=p.trail;var key=TensuraMobEffects.getReference(TensuraMobEffects.PRESENCE_CONCEALMENT);
        var old=a.getEffect(key);
        if(n.lane==RESERVE||!n.paid||!owns(n,p.caster)||p.effects>0||!effect.is(key)
            ||effect.getDuration()!=5||effect.getAmplifier()!=n.lane.amp||old!=null&&old!=n.status)return false;
        boolean ok=nativeEffect.getAsBoolean();
        var now=a.getEffect(key);
        if(now==effect||now==old&&old!=null&&ok){n.status=now;p.effects++;}
        return ok;
    }
    public static void convertDebit(IExistence storage,double newBalance,Runnable nativeDebit){
        var p=ACTIVE.get();if(p==null){nativeDebit.run();return;}
        if(p.trail.lane!=RESERVE||p.held!=30||p.bill||storage!=p.data||!owns(p.trail,p.caster)
            ||!funds(RESERVE,p.caster,p.trail)||storage.getMagicule()!=p.mp||newBalance!=p.mp-p.due)return;
        nativeDebit.run();p.bill=storage.getMagicule()==newBalance;
    }
    public static void convertGain(LivingEntity actor,double amount,EnergyHelper.GainType type,Runnable nativeGain){
        var p=get(actor);if(p==null){nativeGain.run();return;}
        if(p.trail.lane!=RESERVE||!p.bill||p.gained||p.held!=30||type!=EnergyHelper.GainType.NORMAL
            ||amount!=p.due||!owns(p.trail,p.caster)||p.data.getAura()!=p.ap
            ||p.data.getMagicule()!=p.mp-p.due)return;
        p.gained=true;nativeGain.run();
    }
}
