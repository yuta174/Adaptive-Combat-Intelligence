package dev.tensura.aci;

import com.github.hvnbael.trnightmare.ability.magic.DragonSlayerKit;
import com.github.hvnbael.trnightmare.ability.magic.slayer.*;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmareSlayerArtsMagicConfig.HoldArt;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import io.github.manasmods.tensura.storage.TensuraStorages;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BooleanSupplier;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Zombie;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;

/** Scoped, native one-target hold in the provider's exact native queue. */
public enum SlayerHolds implements AciApi.Adapter {
    INPUT;
    private static final String MAGIC="com.github.hvnbael.trnightmare.ability.magic.slayer.ArcaneSlayerSpellMagic";
    private static final String PREFIX="com.github.hvnbael.trnightmare.ability.magic.slayer.";
    private record Lane(String id,boolean dark,int cast,int cd,int duration,int pulses,double cost,float damage,int slow,float afflict){}
    private static final Map<String,Lane> LANES=Map.of(
        "dark_god_grasp",new Lane("dark_god_grasp",true,12,12,60,3,15000,240,5,0),
        "gravity_god_pin",new Lane("gravity_god_pin",false,12,12,60,3,15000,240,5,2),
        "gravity_dragon_grip",new Lane("gravity_dragon_grip",false,14,14,70,4,16000,260,7,3),
        "wood_dragon_bind",new Lane("wood_dragon_bind",false,12,12,60,3,15000,240,5,2),
        "sand_devil_coffin",new Lane("sand_devil_coffin",false,14,14,70,4,16000,260,7,3));
    private static final ThreadLocal<Start> START=new ThreadLocal<>();
    // Provider records use value equality. Both indices deliberately use reference identity.
    private static final Map<Object,Queued> QUEUES=new IdentityHashMap<>();
    private static final Map<SlayerArts.Striker,Lease> STRIKES=new IdentityHashMap<>();
    private record Queued(Mob a,ServerLevel level,long born,boolean dark,Lease lease,SlayerArts.Striker striker){}
    private static final class Lease {
        final Mob a,t;final ManasSkillInstance i;final Lane f;final long born;
        boolean revoked;long lastPulse=Long.MIN_VALUE;
        Lease(Start from){a=from.a;t=from.t;i=from.i;f=from.f;born=a.level().getGameTime();}
    }
    private static final class Start {
        final Mob a,t;final ManasSkillInstance i;final Lane f;final int key;
        boolean dispatched,entered,inDebit,paid,casting,queued;
        Start(Mob a,Mob t,ManasSkillInstance i,Lane f,int key){this.a=a;this.t=t;this.i=i;this.f=f;this.key=key;}
    }
    private static final class Stop extends RuntimeException {Stop(){super(null,null,false,false);}}
    private static final class Install {
        static final boolean EXACT=OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11);
    }
    public static Set<String> ids(){return LANES.keySet();}
    private static boolean enabled(){
        return Settings.scopedSlayerHolds&&Settings.enabled&&Settings.verifiedDefaults&&Settings.nightmaresMagic
            &&!Settings.legacyNativeAdapters&&StockCastOwnership.pinnedPair()&&Install.EXACT;
    }
    static SlayerHolds adapter(ManasSkillInstance i){
        if(!Settings.scopedSlayerHolds||i==null||i.getSkillId()==null||!i.getSkillId().getNamespace().equals("trnightmare")
            ||!LANES.containsKey(i.getSkillId().getPath())||i.getModes()!=1||!i.getSkill().getClass().getName().equals(MAGIC)
            ||!enabled())return null;
        return INPUT;
    }
    private static Lane shape(Mob a,ManasSkillInstance i){
        if(adapter(i)==null)return null;
        try{
            var m=(ArcaneSlayerSpellMagic)i.getSkill();Lane f=LANES.get(i.getSkillId().getPath());
            if(!m.spell().id().equals(f.id)||m.getCastingTime(i,a)!=f.cast
                ||m.getMagiculeCost(a,i,0)!=f.cost||SchoolSlayerArts.cooldown(m.spell())!=f.cd
                ||!SchoolSlayerArts.canStart(a,m.spell()))return null;
            if(f.dark){
                var c=SlayerArts.cfg().DarkGrasp;
                return c.range==24&&c.durationTicks==f.duration&&c.pulses==f.pulses&&c.damage==f.damage&&c.slowLevel==f.slow?f:null;
            }
            if(!(SlayerForms.art(m.spell()) instanceof HoldArt c)||c.getClass()!=HoldArt.class)return null;
            return c.range==24&&c.durationTicks==f.duration&&c.pulses==f.pulses&&c.damage==f.damage&&c.slowLevel==f.slow
                &&c.effectSeconds==f.afflict?f:null;
        }catch(RuntimeException|LinkageError mismatch){return null;}
    }
    private static boolean live(Mob a,LivingEntity t,ManasSkillInstance i,Lane f){
        if(f==null||t==null||a.getClass()!=GoblinEntity.class||t.getClass()!=Zombie.class
            ||!(a.level() instanceof ServerLevel l)||!l.getServer().isSameThread()
            ||a.getTarget()!=t||((Mob)t).getTarget()!=a||((Mob)t).isNoAi()||t.level()!=l||a.isBaby()||t.isBaby()
            ||l.getEntity(a.getUUID())!=a||l.getEntity(t.getUUID())!=t||!a.isAlive()||!t.isAlive()
            ||!Combat.eligibleBaseDelayedAttack(a,t)||!Combat.ordinaryMovementMob(a)||t.isInvulnerable()||!t.isPickable()
            ||a.isSleeping()||a.isUsingItem()||a.isShiftKeyDown()||a.isVehicle()||a.isPassenger()||t.isVehicle()||t.isPassenger()
            ||NativeOrigins.changing(a)||DragonForceModes.carrying(a)||DemonChannels.busy(a)
            ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)||!NativeOwnership.singleOwnerLane(a,t,null)
            ||a.distanceToSqr(t)>576||a.distanceToSqr(t)<16||l.getNearestPlayer(a,32)!=null
            ||i.isTemporarySkill()||i.shouldRemove()||i.isToggled()||i.isMastered(a)||!i.canInteractSkill(a)||shape(a,i)!=f)return false;
        var book=SkillAPI.getSkillsFrom(a);return book!=null&&book.getSkill(i.getSkillId()).orElse(null)==i;
    }
    private static boolean enough(Mob a,ManasSkillInstance i,Lane f){
        var v=TensuraStorages.getExistenceFrom(a);double cap=a.getAttributeValue(TensuraAttributes.MAX_MAGICULE);
        return v!=null&&Double.isFinite(cap)&&cap>0&&Double.isFinite(v.getMagicule())&&v.getMagicule()>=f.cost+.1*cap
            &&i.canActivateSkill(a,0)&&!i.onCoolDown(0);
    }
    public static boolean busy(Mob a) {
        if(!Settings.scopedSlayerHolds||QUEUES.isEmpty())return false;
        for(var q:QUEUES.values())if(q.a==a&&q.level==a.level()&&q.level.getGameTime()-q.born<=122)return true;
        return false;
    }
    private static boolean clearAim(Mob a,LivingEntity t){
        if(t.hasEffect(TensuraMobEffects.getReference(TensuraMobEffects.MOVEMENT_INTERFERENCE)))return false;
        a.lookAt(Anchor.EYES,t.getBoundingBox().getCenter());a.setYHeadRot(a.getYRot());
        return a.level().getEntitiesOfClass(LivingEntity.class,a.getBoundingBox().minmax(t.getBoundingBox()).inflate(1.75),
            o->o!=a&&o!=t&&o.isAlive()&&o.isPickable()).isEmpty()&&DragonSlayerKit.lookTarget(a,24)==t;
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        if(!Settings.scopedSlayerHolds||a.getClass()!=GoblinEntity.class||busy(a))return false;
        var f=shape(a,i);return live(a,a.getTarget(),i,f)&&enough(a,i,f);
    }
    static boolean aim(Mob a,LivingEntity t,ManasSkillInstance i){return candidate(a,i)&&a.getTarget()==t&&clearAim(a,t);}
    public AciApi.Role role(){return AciApi.Role.CONTROL;}
    public int mode(){return 0;}
    public double priority(){return 88;}
    public int castTicks(Mob a,ManasSkillInstance i){var f=shape(a,i);return f==null?-1:f.cast;}
    public double range(Mob a,ManasSkillInstance i){return 24;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return t==a.getTarget()&&candidate(a,i);}

    static boolean release(Mob a,LivingEntity t,ManasSkillInstance i,int key,Runnable nativeRelease){
        if(START.get()!=null||!(t instanceof Mob target)||!aim(a,t,i))return false;
        var s=new Start(a,target,i,shape(a,i),key);START.set(s);
        try{nativeRelease.run();return s.paid&&s.queued;}
        catch(Stop ignored){return false;}
        finally{START.remove();}
    }
    private static boolean allowed(Start s,boolean payable){
        var slots=TensuraStorages.getAbilityFrom(s.a);
        return !busy(s.a)&&live(s.a,s.t,s.i,s.f)&&slots!=null
            &&slots.isAbilityInActivePreset(s.key,s.i.getSkill(),0)&&(!payable||enough(s.a,s.i,s.f))&&clearAim(s.a,s.t);
    }
    public static boolean scoped(LivingEntity a){var s=START.get();return s!=null&&s.a==a;}
    public static void dispatch(LivingEntity a,ManasSkillInstance i,int key,int mode,Runnable nativeRelease){
        var s=START.get();
        if(s==null||s.a!=a||s.i!=i||s.key!=key||mode!=0||s.dispatched||s.entered||!allowed(s,true))throw new Stop();
        s.dispatched=true;try{nativeRelease.run();}finally{s.dispatched=false;}
    }
    public static void enter(LivingEntity a,ManasSkillInstance i,int mode,Runnable nativeRelease){
        var s=START.get();if(s==null||s.a!=a){nativeRelease.run();return;}
        if(!s.dispatched||s.entered||s.i!=i||mode!=0)return;
        s.entered=true;nativeRelease.run();
    }
    public static boolean debit(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier nativePay){
        var s=START.get();if(s==null||s.a!=a)return nativePay.getAsBoolean();
        if(!s.dispatched||!s.entered||s.i!=i||mode!=0||s.paid||s.inDebit||!allowed(s,true))return true;
        s.inDebit=true;
        try{boolean denied=nativePay.getAsBoolean();s.paid=!denied;return denied;}finally{s.inDebit=false;}
    }
    private static boolean matches(Start s,SlayerArts.Striker k){
        return s.a==k.caster()&&s.i==k.instance()&&s.i.getSkill()==k.magic()&&k.mode()==0
            &&Float.isFinite(k.scale())&&k.scale()>=.25f&&k.scale()<=4&&s.f.id.equals(k.spell().id());
    }
    public static boolean cast(SlayerArts.Striker k,BooleanSupplier nativeCast){
        var s=START.get();if(s==null||s.a!=k.caster())return nativeCast.getAsBoolean();
        if(!s.dispatched||!s.entered||!s.paid||s.casting||s.queued||!matches(s,k)||!allowed(s,false))return false;
        s.casting=true;
        try{return nativeCast.getAsBoolean()&&s.queued;}finally{s.casting=false;}
    }
    public static LivingEntity nativePick(SlayerArts.Striker k,LivingEntity selected,boolean dark){
        var s=START.get();if(s==null||s.a!=k.caster())return selected;
        return s.casting&&s.paid&&s.f.dark==dark&&matches(s,k)&&s.t==selected&&allowed(s,false)?selected:null;
    }
    public static boolean enqueue(SlayerArts.Striker k,Object task,boolean dark,BooleanSupplier add){
        if(!Settings.scopedSlayerHolds||!(k.caster() instanceof Mob a)||a.getClass()!=GoblinEntity.class
            ||!(a.level() instanceof ServerLevel l)||!l.getServer().isSameThread()||!enabled())return add.getAsBoolean();
        var s=START.get();boolean ours=s!=null&&s.a==a;Lease lease=null;
        if(ours){
            String expected=PREFIX+(dark?"SchoolSlayerArts":"SlayerForms")+"$Hold";
            if(!task.getClass().getName().equals(expected)||!s.casting||!s.paid||s.queued||s.f.dark!=dark||!matches(s,k)
                ||!allowed(s,false))throw new Stop();
            lease=new Lease(s);
        }
        boolean ok=add.getAsBoolean();
        if(ok){
            QUEUES.put(task,new Queued(a,l,l.getGameTime(),dark,lease,k));
            if(ours){s.queued=true;STRIKES.put(k,lease);}
        }else if(ours)throw new Stop();
        return ok;
    }
    private static boolean leaseValid(Lease p){
        return !p.revoked&&p.a.level().getGameTime()-p.born<p.f.duration&&live(p.a,p.t,p.i,p.f);
    }
    public static void sweep(List<?> nativeHolds,MinecraftServer server,boolean dark){
        // Never remove an independently scheduled native task. For them discard
        // tracking only; they keep the provider's own duration, mechanics and targeting.
        if(QUEUES.isEmpty()||!server.isSameThread())return;
        var it=QUEUES.entrySet().iterator();
        while(it.hasNext()){
            var e=it.next();var q=e.getValue();
            if(q.dark!=dark)continue;
            boolean old=q.level.getServer()!=server||q.level.getGameTime()-q.born>122;
            if(q.lease==null){if(old||nativeHolds.stream().noneMatch(x->x==e.getKey()))it.remove();continue;}
            if(old||!leaseValid(q.lease)){
                nativeHolds.removeIf(t->t==e.getKey());
                STRIKES.remove(q.striker);it.remove();
            }
        }
    }
    public static boolean beginPulse(SlayerArts.Striker k,LivingEntity t){
        var p=STRIKES.get(k);if(p==null)return true;
        if(!pulse(k,t))return false;
        long now=p.a.level().getGameTime();
        if(p.lastPulse==now)return false;
        p.lastPulse=now;return true;
    }
    public static boolean pulse(SlayerArts.Striker k,LivingEntity t){
        var p=STRIKES.get(k);return p==null||p.t==t&&leaseValid(p);
    }
    public static void target(LivingChangeTargetEvent event){
        if(event.isCanceled()||QUEUES.isEmpty()||!(event.getEntity().level() instanceof ServerLevel l)||!l.getServer().isSameThread())return;
        for(var q:QUEUES.values())if(q.lease!=null){
            var p=q.lease;
            if(event.getEntity()==p.a&&event.getNewAboutToBeSetTarget()!=p.t||event.getEntity()==p.t&&event.getNewAboutToBeSetTarget()!=p.a)p.revoked=true;
        }
    }
    public static void leave(EntityLeaveLevelEvent event){
        if(QUEUES.isEmpty()||!(event.getLevel() instanceof ServerLevel l)||!l.getServer().isSameThread())return;
        for(var q:QUEUES.values())if(q.lease!=null&&(q.lease.a==event.getEntity()||q.lease.t==event.getEntity()))q.lease.revoked=true;
    }
}
