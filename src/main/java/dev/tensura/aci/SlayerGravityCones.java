package dev.tensura.aci;

import com.github.hvnbael.trnightmare.ability.magic.DragonSlayerKit;
import com.github.hvnbael.trnightmare.ability.magic.slayer.*;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmareSlayerArtsMagicConfig.ConeArt;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import java.util.*;
import java.util.function.BooleanSupplier;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Zombie;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;

/** Original Forms.ConeArt scheduler with one identity lease across damage, gravity status and pull. */
public enum SlayerGravityCones implements AciApi.Adapter {
    INPUT;
    private static final String TYPE="com.github.hvnbael.trnightmare.ability.magic.slayer.ArcaneSlayerSpellMagic";
    private static final Map<String,Double> PULLS=Map.of("gravity_dragon_roar",.2,"gravity_god_bellow",.25);
    private static final class Profile {static final boolean MATCH=OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11);}
    private static final ThreadLocal<Frame> ACTIVE=new ThreadLocal<>();
    private record Queue(Mob a,ServerLevel level,SlayerArts.Striker striker,Lease lease) {}
    private static final Map<Object,Queue> QUEUES=new IdentityHashMap<>();
    private static final Map<SlayerArts.Striker,Lease> LEASES=new IdentityHashMap<>();
    private static final class Lease {
        final Frame f; final ServerLevel level; final long born;
        boolean revoked;long pulse;
        Lease(Frame f,ServerLevel l){this.f=f;level=l;born=l.getGameTime();pulse=Long.MIN_VALUE;}
    }
    private static final class Frame {
        final Mob a,t;final ManasSkillInstance i;final int key;
        SlayerArts.Striker striker;boolean dispatch,entered,paying,paid,queued;
        Frame(Mob a,Mob t,ManasSkillInstance i,int key){this.a=a;this.t=t;this.i=i;this.key=key;}
    }
    private static final class Declined extends RuntimeException {Declined(){super(null,null,false,false);}}
    public static Set<String> ids(){return PULLS.keySet();}
    private static boolean enabled(){return Settings.enabled&&Settings.verifiedDefaults&&Settings.scopedSlayerGravityCones
        &&Settings.nightmaresMagic&&!Settings.legacyNativeAdapters&&Profile.MATCH&&StockCastOwnership.pinnedPair();}
    static SlayerGravityCones adapter(ManasSkillInstance i){
        var id=i.getSkillId();
        return Settings.scopedSlayerGravityCones&&id!=null&&id.getNamespace().equals("trnightmare")&&PULLS.containsKey(id.getPath())&&enabled()
            &&i.getModes()==1&&i.getSkill().getClass().getName().equals(TYPE)?INPUT:null;
    }
    private static boolean shape(Mob a,ManasSkillInstance i){
        if(adapter(i)!=INPUT)return false;
        try{
            var magic=(ArcaneSlayerSpellMagic)i.getSkill();
            if(!i.getSkillId().equals(magic.spell().location())||!(SlayerForms.art(magic.spell()) instanceof ConeArt c)||c.getClass()!=ConeArt.class)
                return false;
            return c.castTicks==12&&c.magiculeCost==14000&&c.cooldown==10&&c.length==13&&c.coneDegrees==42
                &&c.pulses==4&&c.pulseTicks==5&&c.pulseDamage==58&&c.pull==PULLS.get(i.getSkillId().getPath())&&c.effectSeconds==3
                &&magic.getMagiculeCost(a,i,0)==14000&&magic.getCastingTime(i,a)==12
                &&SchoolSlayerArts.canStart(a,magic.spell())&&SchoolSlayerArts.cooldown(magic.spell())==10;
        }catch(RuntimeException|LinkageError unavailable){return false;}
    }
    private static boolean live(Mob a,LivingEntity t,ManasSkillInstance i){
        if(a.getClass()!=GoblinEntity.class||!(a.level() instanceof ServerLevel l)||!l.getServer().isSameThread()
            ||t==null||t.getClass()!=Zombie.class||t.level()!=l||l.getEntity(a.getUUID())!=a||l.getEntity(t.getUUID())!=t
            ||a.getTarget()!=t||((Mob)t).getTarget()!=a||((Mob)t).isNoAi()||t.isInvulnerable()||!t.isPickable()
            ||!Combat.eligibleBaseDelayedAttack(a,t)||!Combat.ordinaryMovementMob(a)||a.isBaby()||t.isBaby()
            ||!DragonDashes.floorPose(a)||t.isPassenger()||t.isVehicle()||t.isInWaterOrBubble()||t.isInLava()||!a.hasLineOfSight(t)
            ||a.distanceToSqr(t)<25||a.distanceToSqr(t)>169||Math.abs(a.getY()-t.getY())>1.25
            ||a.isShiftKeyDown()||a.isUsingItem()||a.isSleeping()||l.getNearestPlayer(a,32)!=null
            ||NativeOrigins.changing(a)||DragonForceModes.carrying(a)||DemonChannels.busy(a)||SlayerHolds.busy(a)
            ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)||!NativeOwnership.singleOwnerLane(a,t,null)
            ||i.isTemporarySkill()||i.shouldRemove()||i.isToggled()||i.getMastery()<0||i.isMastered(a)||!i.canInteractSkill(a)
            ||!shape(a,i))return false;
        var b=SkillAPI.getSkillsFrom(a);return b!=null&&b.getSkill(i.getSkillId()).orElse(null)==i;
    }
    private static boolean budget(Mob a,ManasSkillInstance i){
        var v=TensuraStorages.getExistenceFrom(a);double max=a.getAttributeValue(TensuraAttributes.MAX_MAGICULE);
        return v!=null&&Double.isFinite(max)&&max>0&&Double.isFinite(v.getMagicule())&&v.getMagicule()>=14000+.1*max
            &&!i.onCoolDown(0)&&i.canActivateSkill(a,0);
    }
    static boolean busy(Mob a){
        if(!Settings.scopedSlayerGravityCones||QUEUES.isEmpty())return false;
        return QUEUES.values().stream().anyMatch(q->q.a==a&&q.level==a.level());
    }
    private static boolean picked(Mob a,LivingEntity t){
        return DragonSlayerKit.lookTarget(a,13)==t&&DragonSlayerKit.inCone(t,a.getEyePosition().add(0,-.15,0),
            a.getLookAngle().normalize(),13,DragonSlayerKit.clampCone(42));
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        var t=a.getTarget();return Settings.scopedSlayerGravityCones&&!busy(a)&&t!=null&&DragonDashes.floorPose(t)
            &&Math.abs(a.getY()-t.getY())<=.60&&live(a,t,i)&&budget(a,i);
    }
    static boolean aim(Mob a,LivingEntity t,ManasSkillInstance i){
        if(!candidate(a,i)||a.getTarget()!=t)return false;
        a.lookAt(Anchor.EYES,t.getBoundingBox().getCenter());a.setYHeadRot(a.getYRot());return picked(a,t);
    }
    public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    public int mode(){return 0;}
    public double priority(){return 86;}
    public double range(Mob a,ManasSkillInstance i){return 13;}
    public int castTicks(Mob a,ManasSkillInstance i){return ((ArcaneSlayerSpellMagic)i.getSkill()).getCastingTime(i,a);}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return a.getTarget()==t&&candidate(a,i);}
    static boolean release(Mob a,LivingEntity t,ManasSkillInstance i,int key,Runnable stock){
        if(ACTIVE.get()!=null||!aim(a,t,i))return false;
        var x=new Frame(a,(Mob)t,i,key);ACTIVE.set(x);
        try{stock.run();return x.paid&&x.queued;}
        catch(Declined stopped){return false;}finally{ACTIVE.remove();}
    }
    private static boolean armed(Frame x){
        var slots=TensuraStorages.getAbilityFrom(x.a);
        return !busy(x.a)&&DragonDashes.floorPose(x.t)&&Math.abs(x.a.getY()-x.t.getY())<=.60&&live(x.a,x.t,x.i)
            &&slots!=null&&slots.isAbilityInActivePreset(x.key,x.i.getSkill(),0)&&picked(x.a,x.t);
    }
    public static boolean scoped(LivingEntity a){var x=ACTIVE.get();return x!=null&&x.a==a;}
    public static void dispatch(LivingEntity a,ManasSkillInstance i,int key,int mode,Runnable stock){
        var x=ACTIVE.get();if(x==null||x.a!=a||x.i!=i||x.key!=key||mode!=0||x.dispatch||x.entered||!armed(x)||!budget(x.a,x.i))throw new Declined();
        x.dispatch=true;try{stock.run();}finally{x.dispatch=false;}
    }
    public static void enter(LivingEntity a,ManasSkillInstance i,int mode,Runnable stock){
        var x=ACTIVE.get();if(x==null||x.a!=a){stock.run();return;}
        if(!x.dispatch||x.entered||x.i!=i||mode!=0)return;
        x.entered=true;stock.run();
    }
    public static boolean debit(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier stock){
        var x=ACTIVE.get();if(x==null||x.a!=a)return stock.getAsBoolean();
        if(!x.entered||!x.dispatch||x.i!=i||mode!=0||x.paying||x.paid||!armed(x)||!budget(x.a,x.i))return true;
        x.paying=true;try{boolean failed=stock.getAsBoolean();x.paid=!failed;return failed;}finally{x.paying=false;}
    }
    public static boolean cast(SlayerArts.Striker k,BooleanSupplier stock){
        var x=ACTIVE.get();if(x==null||x.a!=k.caster())return stock.getAsBoolean();
        if(!x.paid||!x.dispatch||!x.entered||x.striker!=null||x.i!=k.instance()||x.i.getSkill()!=k.magic()||k.mode()!=0
            ||!x.i.getSkillId().equals(k.spell().location())||!Float.isFinite(k.scale())||k.scale()<=.25f||k.scale()>4||!armed(x))return false;
        x.striker=k;try{return stock.getAsBoolean()&&x.queued;}finally{x.striker=null;}
    }
    public static boolean enqueue(SlayerArts.Striker k,Object nativeTask,ConeArt config,BooleanSupplier stock){
        if(!Settings.scopedSlayerGravityCones||!(k.caster() instanceof Mob a)||a.getClass()!=GoblinEntity.class
            ||!(a.level() instanceof ServerLevel l)||!l.getServer().isSameThread()||!enabled())return stock.getAsBoolean();
        var x=ACTIVE.get();boolean ours=x!=null&&x.a==a;Lease lease=null;
        if(ours){
            if(!x.paid||x.striker!=k||x.queued||!armed(x)||!nativeTask.getClass().getName().equals(TYPE.replace("ArcaneSlayerSpellMagic","SlayerForms$Cone"))
                ||config!=SlayerForms.art(k.spell()))throw new Declined();
            lease=new Lease(x,l);
        }
        boolean ok=stock.getAsBoolean();
        if(ok){
            QUEUES.put(nativeTask,new Queue(a,l,k,lease));
            if(ours){LEASES.put(k,lease);x.queued=true;}
        }else if(ours)throw new Declined();
        return ok;
    }
    private static boolean valid(Lease q){
        long age=q.level.getGameTime()-q.born;
        return !q.revoked&&q.level==q.f.a.level()&&age>=0&&age<20&&live(q.f.a,q.f.t,q.f.i);
    }
    public static void sweep(List<?> stock,MinecraftServer server){
        if(QUEUES.isEmpty()||!server.isSameThread())return;
        for(var it=QUEUES.entrySet().iterator();it.hasNext();){
            var e=it.next();var q=e.getValue();if(q.level.getServer()!=server)continue;
            boolean present=stock.stream().anyMatch(n->n==e.getKey());
            if(!present||q.lease!=null&&!valid(q.lease)){
                if(present&&q.lease!=null)stock.removeIf(n->n==e.getKey());
                LEASES.remove(q.striker);it.remove();
            }
        }
    }
    public static List<LivingEntity> recipients(Object key,List<LivingEntity> stock){
        var q=LEASES.get(key);
        if(q==null)return stock;
        return valid(q)&&stock.stream().anyMatch(e->e==q.f.t)?List.of(q.f.t):List.of();
    }
    public static boolean pulse(SlayerArts.Striker k,LivingEntity t,BooleanSupplier stock){
        var q=LEASES.get(k);if(q==null)return stock.getAsBoolean();
        long now=q.level.getGameTime();
        if(q.f.t!=t||!valid(q)||now<=q.pulse)return false;
        q.pulse=now;return stock.getAsBoolean()&&valid(q);
    }
    public static boolean shove(Object key,LivingEntity t){
        var q=LEASES.get(key);return q==null||q.f.t==t&&valid(q)&&q.pulse==q.level.getGameTime();
    }
    public static void target(LivingChangeTargetEvent e){
        if(e.isCanceled()||LEASES.isEmpty()||!(e.getEntity().level() instanceof ServerLevel l)||!l.getServer().isSameThread())return;
        for(var q:LEASES.values())if(e.getEntity()==q.f.a&&e.getNewAboutToBeSetTarget()!=q.f.t
            ||e.getEntity()==q.f.t&&e.getNewAboutToBeSetTarget()!=q.f.a)q.revoked=true;
    }
    public static void leave(EntityLeaveLevelEvent e){
        if(LEASES.isEmpty()||!(e.getLevel() instanceof ServerLevel l)||!l.getServer().isSameThread())return;
        for(var q:LEASES.values())if(e.getEntity()==q.f.a||e.getEntity()==q.f.t)q.revoked=true;
    }
    public static void serverStopped(net.neoforged.neoforge.event.server.ServerStoppedEvent e){QUEUES.clear();LEASES.clear();}
}
