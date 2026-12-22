package dev.tensura.aci;

import net.minecraft.world.phys.Vec3;

import com.github.hvnbael.trnightmare.ability.magic.earth.steel.SteelMagic;
import com.github.hvnbael.trnightmare.ability.magic.DragonSlayerKit;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmareBloodMagicConfig;
import com.github.hvnbael.trnightmare.registry.NightmareMobEffects;
import io.github.manasmods.tensura.damage.TensuraDamageTypes;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmareSteelMagicConfig;
import dev.tensura.aci.mixin.ScopedSteelQueueLists;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.magic.Magic;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.ObjectSelectionHelper;
import java.lang.ref.WeakReference;
import java.util.*;
import java.util.function.BooleanSupplier;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.phys.AABB;

/** Original-foe leases for one immediate and two finite ChantedSteelMagic native lanes. */
public enum ScopedChantedSteel implements AciApi.Adapter {
    INPUT;
    public static final String PKG="com.github.hvnbael.trnightmare.ability.magic.earth.steel.";
    public static final String CLUB=PKG+"IronDragonClubMagic";
    public static final String STEEL=PKG+"SteelMagic";
    public static final String ROAR=STEEL+"$Roar", SPIKE=STEEL+"$Spike";
    public static final String VOLLEY=PKG+"SteelSpikeVolleyMagic";
    public static final String FIELD=STEEL+"$Field", RAIN=STEEL+"$Rain", SWING=STEEL+"$Swing", LOGS=STEEL+"$Logs";
    private enum Lane {
        CLUB("iron_dragon_club",ScopedChantedSteel.CLUB,0,800,2,1.8,5.5,6,1),
        ROAR("iron_dragon_roar",PKG+"IronDragonRoarMagic",20,12000,10,3.5,12.5,14,42),
        VOLLEY("steel_spike_volley",ScopedChantedSteel.VOLLEY,10,700,2,9,22,32,18),
        FIELD("steel_thorn_field",PKG+"SteelThornFieldMagic",30,14000,16,2,24,32,164),
        RAIN("blade_rain",PKG+"BladeRainMagic",40,20000,20,3,28,40,80),
        SWING("iron_god_sword",PKG+"IronGodSwordMagic",60,70000,60,3,8,10,10),
        LOGS("demon_logs_steel_shards",PKG+"DemonLogsSteelShardsMagic",40,75000,60,2.5,9,10,80);
        boolean extended(){return this==FIELD||this==RAIN||this==SWING||this==LOGS;}
        final String id,type;final int duration,cooldown,lifetime;final double mp,min,range,nativeRange;
        Lane(String id,String type,int duration,double mp,int cooldown,double min,double range,double nativeRange,int lifetime){
            this.id=id;this.type=type;this.duration=duration;this.mp=mp;this.cooldown=cooldown;
            this.min=min;this.range=range;this.nativeRange=nativeRange;this.lifetime=lifetime;
        }
    }
    private static final class Install {
        static final boolean MATCH=OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11);
    }
    private static final ThreadLocal<Lease> RELEASE=new ThreadLocal<>(), HIT=new ThreadLocal<>();
    private record Split(Lease lease,Entity target,DamageSource first,DamageSource second){}
    private static final ThreadLocal<Split> SPLIT=new ThreadLocal<>();
    private static final Map<Mob,WeakReference<Lease>> PENDING=new WeakHashMap<>();
    public interface Carrier {
        Lease aci$steelLease();
        void aci$steelLease(Lease lease);
        LivingEntity aci$steelOwner();
    }
    public interface LogData extends Carrier{
        ServerLevel aci$logWorld();
        DragonSlayerKit.Striker aci$striker();
        Vec3 aci$logOrigin();
        Vec3 aci$logDirection();
        long aci$logStart();
    }
    private static final ThreadLocal<Lease> BLEEDING=new ThreadLocal<>();
    private static final Set<Lease> LOG_RESIDUE=Collections.newSetFromMap(new IdentityHashMap<>());
    public interface Extension extends Carrier {
        ServerLevel aci$world();
        DamageSource aci$damageSource();
    }
    public interface RainData extends Extension {
        Vec3[] aci$landings();
        long[] aci$times();
    }
    public interface FieldData extends Extension {
        Vec3 aci$center();
        long aci$until();
    }
    public static final class Lease {
        final Mob actor,target;final ManasSkillInstance skill;final Lane lane;
        final int slot;final ServerLevel level;final long born;
        boolean paid,paying,enter,attempted,moved,committed,revoked;int queued;
        long extendedLast=Long.MIN_VALUE,logPushed=Long.MIN_VALUE,logUntil;
        float logDamage;
        LogData logs;
        java.lang.ref.WeakReference<net.minecraft.world.effect.MobEffectInstance> ownSlow;
        Lease(Mob a,Mob t,ManasSkillInstance i,Lane l,int key){
            actor=a;target=t;skill=i;lane=l;slot=key;level=(ServerLevel)a.level();born=level.getGameTime();
        }
        public boolean allows(LivingEntity t){
            long age=level.getGameTime()-born;
            return t==target&&!revoked&&age>=0&&age<lane.lifetime&&
                (lane==Lane.CLUB?enter&&paid:committed)&&live(actor,target,skill,lane);
        }
        boolean armed(){
            var s=TensuraStorages.getAbilityFrom(actor);
            return !revoked&&live(actor,target,skill,lane)&&s!=null&&s.isAbilityInActivePreset(slot,skill.getSkill(),0);
        }
    }
    private static final class Declined extends RuntimeException {Declined(){super(null,null,false,false);}}
    private static boolean enabled(){
        return Settings.enabled&&Settings.verifiedDefaults&&(Settings.scopedChantedSteel||Settings.scopedSteelExtensions||Settings.scopedSteelLogs)&&Settings.nightmaresMagic
            &&!Settings.legacyNativeAdapters&&Install.MATCH&&StockCastOwnership.pinnedPair();
    }
    private static Lane shape(Mob a,ManasSkillInstance i){
        if(i==null||i.getSkillId()==null||!enabled()||i.getModes()!=1||!"trnightmare".equals(i.getSkillId().getNamespace())
            ||!(i.getSkill() instanceof Magic magic))return null;
        try{
            var id=i.getSkillId().getPath();Lane lane=null;
            for(var l:Lane.values())if(l.id.equals(id)&&l.type.equals(magic.getClass().getName())){lane=l;break;}
            if(lane==null||(lane==Lane.LOGS?!Settings.scopedSteelLogs:lane.extended()?!Settings.scopedSteelExtensions:!Settings.scopedChantedSteel))return null;
            if(lane.extended()&&!VerifiedLanes.pinnedCore())return null;
            if(a!=null&&(magic.getCastingTime(i,a)!=lane.duration||magic.getMagiculeCost(a,i,0)!=lane.mp||lane.extended()&&(magic.getAuraCost(a,i,0)!=0D||!magic.canLearnSkill(i,a))))return null;
            var cfg=NightmareSteelMagicConfig.get();
            if(cfg==null)return null;
            return switch(lane){
                case CLUB -> {
                    var c=cfg.IronDragonClub;
                    yield c.cooldown==2&&c.reach==6&&c.radius==.9&&c.damage==101.25f
                        &&c.masteredDamage==135f&&c.knockback==2.2?lane:null;
                }
                case ROAR -> {
                    var c=cfg.IronDragonRoar;
                    yield c.cooldown==10&&c.length==14&&c.coneAngle==22&&c.durationTicks==40&&c.pulseTicks==10
                        &&c.pulseDamage==54.38f&&c.masteredPulseDamage==72.5f&&c.armorShred==12&&c.knockback==.35?lane:null;
                }
                case FIELD -> {
                    var c=cfg.SteelThornField;
                    yield c.castTicks==30&&c.magiculeCost==14000&&c.cooldown==16&&c.aimRange==32&&c.radius==6
                        &&c.durationSeconds==8&&c.damagePerSecond==21.75f&&c.slownessAmplifier==2?lane:null;
                }
                case RAIN -> {
                    var c=cfg.BladeRain;
                    yield c.castTicks==40&&c.magiculeCost==20000&&c.cooldown==20&&c.aimRange==40&&c.radius==8
                        &&c.swords==20&&c.durationTicks==60&&c.fallTicks==8&&c.damage==45.31f
                        &&c.impactRadius==1.6D&&c.maxHitsPerTarget==6?lane:null;
                }
                case SWING -> {
                    var c=cfg.IronGodSword;
                    yield c.castTicks==60&&c.magiculeCost==70000&&c.cooldown==60&&c.reach==10&&c.arcDegrees==180
                        &&c.damage==600f&&c.swingTicks==8&&c.knockback==2&&c.height==4?lane:null;
                }
                case LOGS -> {
                    var c=cfg.DemonLogs;var blood=NightmareBloodMagicConfig.get();
                    yield c!=null&&c.castTicks==40&&c.magiculeCost==75000D&&c.cooldown==60&&c.length==10D&&c.coneDegrees==40D
                        &&c.eruptTicks==20&&c.pulseTicks==4&&c.totalDamage==700F&&c.masteredDamageMultiplier==1.5F
                        &&c.knockUp==.25D&&c.fieldSeconds==3&&c.bleedTicks==80&&c.bleedAmplifier==0
                        &&blood!=null&&blood.BloodArmory!=null&&blood.BloodArmory.bleedDamage==4F?lane:null;
                }
                case VOLLEY -> {
                    var c=cfg.SteelSpikeVolley;
                    yield c.cooldown==2&&c.spikes==5&&c.spreadDegrees==6&&c.damage==25.31f&&c.masteredDamage==37.13f
                        &&c.range==32&&c.speed==2.2&&c.bleedTicks==60&&c.lodgeSeconds==3?lane:null;
                }
            };
        }catch(RuntimeException|LinkageError unavailable){return null;}
    }
    static ScopedChantedSteel adapter(ManasSkillInstance i){return shape(null,i)==null?null:INPUT;}
    private static boolean live(Mob a,LivingEntity t,ManasSkillInstance i,Lane lane){
        if(lane==null||a.getClass()!=GoblinEntity.class||!(a.level() instanceof ServerLevel l)
            ||!l.getServer().isSameThread()||t==null||t.getClass()!=Zombie.class||t.level()!=l
            ||l.getEntity(a.getUUID())!=a||l.getEntity(t.getUUID())!=t||a.getTarget()!=t||((Mob)t).getTarget()!=a
            ||((Mob)t).isNoAi()||t.isInvulnerable()||!t.isPickable()||a.isBaby()||t.isBaby()
            ||!Combat.eligibleBaseDelayedAttack(a,t)||!Combat.ordinaryMovementMob(a)||StockCastOwnership.blocksAci(a)
            ||a.distanceToSqr(t)<lane.min*lane.min||a.distanceToSqr(t)>lane.range*lane.range
            ||Math.abs(a.getY()-t.getY())>.75||!a.hasLineOfSight(t)||l.getNearestPlayer(a,32)!=null
            ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)
            ||!NativeOwnership.singleOwnerLane(a,t,null)||NativeOrigins.changing(a)||DragonForceModes.carrying(a)
            ||a.isSleeping()||a.isUsingItem()||a.isShiftKeyDown()||!SteelMagic.enemy(a,t)
            ||i.isTemporarySkill()||i.shouldRemove()||i.isToggled()||i.getMastery()<0||i.isMastered(a)
            ||!i.canInteractSkill(a)||shape(a,i)!=lane)return false;
        if(lane.extended()&&(i.isSubInstance()||!a.isAlive()||!t.isAlive()||!a.canAttack(t)||!((Mob)t).canAttack(a)
            ||SerpentLance.summoned(a)||SerpentLance.summoned((Mob)t)||NativeOrigins.changing((Mob)t)||a.isPassenger()||t.isPassenger()
            ||a.isVehicle()||t.isVehicle()||a.isInLiquid()||t.isInLiquid()||l.getNearestPlayer(a,64)!=null||l.getNearestPlayer(t,64)!=null
            ||lane==Lane.SWING&&(t.getType().is(io.github.manasmods.tensura.data.TensuraEntityTags.NO_FORCED_MOVE)
                ||com.github.hvnbael.trnightmare.ability.magic.dualdragon.DualDragon.steelReach(a)!=0D)))return false;
        var s=SkillAPI.getSkillsFrom(a);
        var box=new AABB(a.getEyePosition(),t.getEyePosition()).inflate(lane.nativeRange+3,4,lane.nativeRange+3);
        return s!=null&&s.getSkill(i.getSkillId()).orElse(null)==i&&l.getWorldBorder().isWithinBounds(box)
            &&l.hasChunksAt(BlockPos.containing(box.minX,box.minY,box.minZ),BlockPos.containing(box.maxX,box.maxY,box.maxZ));
    }
    private static boolean budget(Mob a,ManasSkillInstance i,Lane lane){
        var e=TensuraStorages.getExistenceFrom(a);double m=a.getAttributeValue(TensuraAttributes.MAX_MAGICULE);
        return e!=null&&Double.isFinite(m)&&m>0&&Double.isFinite(e.getMagicule())
            &&e.getMagicule()>=lane.mp+.1*m&&!i.onCoolDown(0)&&i.canActivateSkill(a,0);
    }
    private static boolean vacant(Mob a,Lane lane){
        var old=PENDING.get(a);var x=old==null?null:old.get();
        if(x!=null&&x.level==a.level()&&x.level.getGameTime()-x.born<x.lane.lifetime)return false;
        if(lane.extended()&&(!free(a,ScopedSteelQueueLists.aci$fields())||!free(a,ScopedSteelQueueLists.aci$rains())
            ||!free(a,ScopedSteelQueueLists.aci$swings())))return false;
        if(lane==Lane.LOGS&&(LOG_RESIDUE.size()>=32||ScopedSteelQueueLists.aci$logs().stream()
                .anyMatch(o->!(o instanceof LogData c)||c.aci$steelOwner()==a)))return false;
        // A stock roar can be replaced by native startRoar; never take that queue over.
        return ScopedSteelQueueLists.aci$roars().stream().noneMatch(o->!(o instanceof Carrier c)||c.aci$steelOwner()==a)
            &&ScopedSteelQueueLists.aci$spikes().stream().noneMatch(o->!(o instanceof Carrier c)||c.aci$steelOwner()==a);
    }
    private static boolean free(Mob a,java.util.List<?> table){
        return table.stream().noneMatch(e->!(e instanceof Extension x)||x.aci$steelOwner()==a);
    }
    private static boolean selectRay(Mob a,LivingEntity t,Lane lane){
        return ObjectSelectionHelper.getTargetingEntity(LivingEntity.class,a,lane.nativeRange,lane==Lane.FIELD||lane==Lane.RAIN?1.5D:1D,true,true,true)==t;
    
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        var lane=shape(a,i);var t=a.getTarget();
        return live(a,t,i,lane)&&DragonDashes.floorPose(a)&&vacant(a,lane)&&budget(a,i,lane)
            &&(lane!=Lane.LOGS||!t.hasEffect(NightmareMobEffects.BLEEDING));
    }
    static boolean logsKey(ManasSkillInstance i){
        return i!=null&&i.getSkillId()!=null&&"trnightmare:demon_logs_steel_shards".equals(i.getSkillId().toString())
            &&Lane.LOGS.type.equals(i.getSkill().getClass().getName());
    }
    static boolean logsReady(Mob a,LivingEntity t,ManasSkillInstance i){
        return logsKey(i)&&t==a.getTarget()&&candidate(a,i)&&!t.hasEffect(NightmareMobEffects.BLEEDING);
    }
    static boolean aim(Mob a,LivingEntity t,ManasSkillInstance i){
        if(!candidate(a,i)||a.getTarget()!=t)return false;
        a.lookAt(Anchor.EYES,t.getBoundingBox().getCenter());a.setYHeadRot(a.getYRot());
        var lane=shape(a,i);
        return lane!=null&&selectRay(a,t,lane);
    }
    public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    public int mode(){return 0;}
    public double priority(){return 84;}
    public double range(Mob a,ManasSkillInstance i){var l=shape(a,i);return l==null?0:l.range;}
    public int castTicks(Mob a,ManasSkillInstance i){var l=shape(a,i);return l==null?-1:l.duration;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return a.getTarget()==t&&candidate(a,i);}
    static boolean release(Mob a,LivingEntity t,ManasSkillInstance i,int key,Runnable nativeRelease){
        if(RELEASE.get()!=null||!(t instanceof Mob foe)||!aim(a,t,i))return false;
        var l=shape(a,i);if(l==null||l==Lane.LOGS&&!ScopedAcidChant.ready(a,t,i,key))return false;
        var x=new Lease(a,foe,i,l,key); RELEASE.set(x);
        try{
            nativeRelease.run();
            x.committed=x.paid&&x.enter&&i.onCoolDown(0)&&(l==Lane.CLUB?x.attempted:x.queued>0)
                &&(l!=Lane.LOGS||i.getCoolDown(0)==60&&x.armed()&&x.logs!=null);
            return x.committed;
        }catch(Declined stopped){return false;}
        finally{if(!x.committed)x.revoked=true;RELEASE.remove();}
    }
    public static boolean debit(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier original){
        var x=RELEASE.get();if(x==null||x.actor!=a)return original.getAsBoolean();
        if(x.skill!=i||mode!=0||x.paid||x.paying||x.enter||!x.armed()||!vacant(x.actor,x.lane)
            ||!selectRay(x.actor,x.target,x.lane)||!budget(x.actor,i,x.lane))return true;
        var ep=TensuraStorages.getExistenceFrom(a);
        if(x.lane.extended()&&(ep==null||!Double.isFinite(ep.getAura())))return true;
        double before=ep==null?Double.NaN:ep.getMagicule(),ap=ep==null?Double.NaN:ep.getAura();
        x.paying=true;try{
            boolean denied=original.getAsBoolean();
            x.paid=!denied&&(!x.lane.extended()||ep==TensuraStorages.getExistenceFrom(a)
                &&Math.abs(before-ep.getMagicule()-x.lane.mp)<=1e-5&&ap==ep.getAura());
            return !x.paid;
        }
        finally{x.paying=false;}
    }
    public static void enter(LivingEntity a,ManasSkillInstance i,int mode,Runnable original){
        var x=RELEASE.get();if(x==null||x.actor!=a){original.run();return;}
        if(x.skill!=i||mode!=0||!x.paid||x.enter||!x.armed()||!vacant(x.actor,x.lane)||!selectRay(x.actor,x.target,x.lane))throw new Declined();
        x.enter=true;original.run();
        if(x.lane==Lane.CLUB?!x.attempted:x.queued==0)throw new Declined();
    }
    public static Lease club(LivingEntity a,ManasSkillInstance i,int mode){
        var x=RELEASE.get();return x!=null&&x.actor==a&&x.skill==i&&mode==0&&x.lane==Lane.CLUB?x:null;
    }
    private static boolean source(DamageSource d,Lease x){
        return d!=null&&d.getEntity()==x.actor&&d instanceof TensuraDamageSource td
            &&td.tensura$getAbilityInstance()==x.skill&&td.tensura$getAbilityMode()==0;
    }
    public static boolean arm(Object task,ServerLevel l,LivingEntity a,DamageSource src,LivingEntity recipient,int travel,
                              float damage,boolean volley,BooleanSupplier original){
        var x=RELEASE.get();if(x==null||x.actor!=a)return original.getAsBoolean();
        var expected=volley?Lane.VOLLEY:Lane.ROAR;
        if(x.lane!=expected||!x.enter||!x.paid||!x.armed()||l!=x.level||!source(src,x)
            ||!(task instanceof Carrier c)||c.aci$steelOwner()!=a||c.aci$steelLease()!=null
            ||!task.getClass().getName().equals(volley?SPIKE:ROAR))throw new Declined();
        if(volley&&recipient!=x.target)return false; // Preserve native selection; do not substitute a victim.
        if(volley?(x.queued>=5||travel<1||travel>=x.lane.lifetime||damage!=25.31f)
            :(x.queued!=0||damage!=54.38f))throw new Declined();
        c.aci$steelLease(x);if(!original.getAsBoolean()){c.aci$steelLease(null);throw new Declined();}
        if(x.queued++==0)PENDING.put(x.actor,new WeakReference<>(x));
        return true;
    }
    private static boolean loaded(ServerLevel w,AABB b){return w.getWorldBorder().isWithinBounds(b)
        &&w.hasChunksAt(BlockPos.containing(b.minX,b.minY,b.minZ),BlockPos.containing(b.maxX,b.maxY,b.maxZ));}
    public static Vec3 extAim(ServerLevel w,LivingEntity a,double range,java.util.function.Supplier<Vec3> original){
        var x=RELEASE.get();if(x==null||x.actor!=a||!x.lane.extended())return original.get();
        if(!x.armed()||!x.enter||!x.paid||w!=x.level||range!=x.lane.nativeRange||!selectRay(x.actor,x.target,x.lane))throw new Declined();
        Vec3 p=original.get(),t=x.target.position();
        if(p==null||Math.abs(p.x-t.x)>.01D||Math.abs(p.z-t.z)>.01D||Math.abs(p.y-t.y)>1.1D
            ||!loaded(w,new AABB(p,p).inflate(11,27,11)))throw new Declined();
        return p;
    }
    public static boolean extend(Object record,ServerLevel w,LivingEntity caster,DamageSource source,Vec3 center,int life,BooleanSupplier original){
        var x=RELEASE.get();if(x==null||x.actor!=caster)return original.getAsBoolean();
        if(!x.lane.extended()||x.lane==Lane.LOGS||x.queued!=0||!x.paid||!x.enter||!x.armed()||w!=x.level||!source(source,x)
           ||!(record instanceof Extension entry)||entry.aci$steelOwner()!=caster||entry.aci$world()!=w
           ||entry.aci$damageSource()!=source||entry.aci$steelLease()!=null||!vacant(x.actor,x.lane))throw new Declined();
        if(x.lane==Lane.FIELD){
            if(life!=160||!(entry instanceof FieldData f)||!f.aci$center().equals(center)||f.aci$until()!=x.born+160
                ||!loaded(w,new AABB(center,center).inflate(8)))throw new Declined();
        }else if(x.lane==Lane.RAIN){
            if(!(entry instanceof RainData r)||r.aci$landings().length!=20||r.aci$times().length!=20||center==null
                ||!loaded(w,new AABB(center,center).inflate(11,27,11)))throw new Declined();
            for(Vec3 p:r.aci$landings())if(p==null||!loaded(w,new AABB(p,p).inflate(2))||Math.abs(p.y-center.y)>10D
                ||Math.hypot(p.x-center.x,p.z-center.z)>8.001D)throw new Declined();
        }else if(!record.getClass().getName().equals(SWING))throw new Declined();
        entry.aci$steelLease(x);
        if(!original.getAsBoolean()){entry.aci$steelLease(null);throw new Declined();}
        x.queued++;PENDING.put(x.actor,new WeakReference<>(x));return true;
    }
    public static boolean queueLogs(Object value,ServerLevel w,DragonSlayerKit.Striker s,Vec3 origin,Vec3 direction,BooleanSupplier accept){
        var x=RELEASE.get();
        if(x==null||s.caster()!=x.actor){
            boolean inserted=accept.getAsBoolean();
            if(inserted&&s.caster() instanceof Mob m){
                var ref=PENDING.get(m);var ours=ref==null?null:ref.get();
                if(ours!=null&&ours.lane==Lane.LOGS)ours.revoked=true;
            }
            return inserted;
        }
        if(x.lane!=Lane.LOGS||!x.paid||!x.enter||!x.armed()||x.queued!=0||!vacant(x.actor,x.lane)||s.magic()!=x.skill.getSkill()
            ||s.instance()!=x.skill||s.mode()!=0||s.element()!=TensuraDamageTypes.EARTH_ELEMENTAL||s.scale()!=1F
            ||!(value instanceof LogData q)||q.aci$steelLease()!=null||q.aci$striker()!=s||q.aci$steelOwner()!=x.actor
            ||w!=x.level||q.aci$logWorld()!=w||q.aci$logStart()!=x.born||!origin.equals(q.aci$logOrigin())
            ||!direction.equals(q.aci$logDirection())||Math.abs(direction.lengthSqr()-1D)>.001||
            direction.y!=0D||direction.distanceToSqr(SteelMagic.flatForward(x.actor))>.000001
            ||Math.abs(origin.y-x.actor.getY())>1.5||origin.distanceToSqr(x.actor.position())>5D
            ||!loaded(w,new AABB(origin,origin).inflate(12,6,12)))throw new Declined();
        q.aci$steelLease(x);x.logs=q;
        if(!accept.getAsBoolean())throw new Declined();
        x.queued=1;PENDING.put(x.actor,new WeakReference<>(x));return true;
    }
    public static Lease logScope(Object value){return value instanceof LogData q?q.aci$steelLease():null;}
    public static boolean nativeLogLive(Lease x){
        if(x==null)return true;
        // Expiry retains an already committed native bleed, but not a subsequent native hit or field query.
        if(x.level.getGameTime()-x.born>=80)return false;
        if(x.logs!=null&&x.logs.aci$steelLease()==x&&x.allows(x.target)
             &&loaded(x.level,new AABB(x.logs.aci$logOrigin(),x.logs.aci$logOrigin()).inflate(12,6,12)))return true;
        x.revoked=true;return false;
    }
    public static boolean logHit(Lease x,DragonSlayerKit.Striker s,LivingEntity t,float raw,BooleanSupplier nativePulse){
        if(x==null)return nativePulse.getAsBoolean();
        long now=x.level.getGameTime(),age=now-x.born;
        if(x.logs==null||x.logs.aci$striker()!=s||t!=x.target||!nativeLogLive(x)||age<0||age>=20||age%4!=0
            ||x.extendedLast==now||!Float.isFinite(raw)||raw<=0||raw>700F/3F+.0001F||x.logDamage+raw>700.001F)return false;
        x.extendedLast=now;x.logDamage+=raw;
        var outer=HIT.get();HIT.set(x);
        try{return nativePulse.getAsBoolean();}finally{if(outer==null)HIT.remove();else HIT.set(outer);}
    }
    public static boolean logPush(Lease x,LivingEntity t,double dx,double dy,double dz){
        if(x==null)return true;
        long now=x.level.getGameTime();
        if(t!=x.target||x.logPushed==now||now-x.born>=20||dx!=0D||dy!=.25D||dz!=0D||!nativeLogLive(x)
             ||t.getType().is(io.github.manasmods.tensura.data.TensuraEntityTags.NO_FORCED_MOVE)
             ||!loaded(x.level,t.getBoundingBox().expandTowards(0D,.5D,0D))
             ||!x.level.noCollision(t,t.getBoundingBox().move(0D,.25D,0D)))return false;
        x.logPushed=now;return true;
    }
    public static boolean logMarked(Lease x,LivingEntity t,boolean v){
        return x==null||v&&t==x.target&&x.logPushed==x.level.getGameTime()&&nativeLogLive(x);
    }
    private static boolean logResidue(Lease x){
        return x.lane==Lane.LOGS&&!x.revoked&&x.committed&&x.level.getGameTime()<=x.logUntil&&live(x.actor,x.target,x.skill,x.lane);
    }
    public static void logBleed(Lease x,LivingEntity t,LivingEntity a,Runnable nativeConf){
        if(x==null){nativeConf.run();return;}
        if(t!=x.target||a!=x.actor||!nativeLogLive(x)||BLEEDING.get()!=null
            ||!ScopedNightmareHybridStatus.availablePlain(x,t,NightmareMobEffects.BLEEDING))return;
        BLEEDING.set(x);try{nativeConf.run();}finally{BLEEDING.remove();}
    }
    public static boolean logStatus(LivingEntity t,net.minecraft.world.effect.MobEffectInstance e,Entity caster,BooleanSupplier nativeWrite){
        var x=BLEEDING.get();if(x==null)return nativeWrite.getAsBoolean();
        if(t!=x.target||caster!=x.actor||!nativeLogLive(x)||!e.is(NightmareMobEffects.BLEEDING))return false;
        long was=x.logUntil;x.logUntil=x.level.getGameTime()+81;BLEEDING.remove();
        try{
            boolean installed=ScopedNightmareHybridStatus.plainRefresh(x,t,e,80,0,()->logResidue(x),nativeWrite);
            if(installed)LOG_RESIDUE.add(x);else x.logUntil=was;
            return installed;
        }finally{BLEEDING.set(x);}
    }
    static void logTick(net.neoforged.neoforge.event.tick.ServerTickEvent.Post e){
        for(var x:List.copyOf(LOG_RESIDUE))if(x.level.getServer()==e.getServer()&&!logResidue(x)&&LOG_RESIDUE.remove(x))
            ScopedNightmareHybridStatus.revoke(x);
    }
    static void logStop(net.neoforged.neoforge.event.server.ServerStoppedEvent e){
        var server=e.getServer();
        for(var x:List.copyOf(LOG_RESIDUE))if(x.level.getServer()==server&&LOG_RESIDUE.remove(x)){
            x.revoked=true;ScopedNightmareHybridStatus.dropIf(o->o==x);
        }
        if(PENDING.values().stream().map(WeakReference::get).noneMatch(x->x!=null&&x.lane==Lane.LOGS&&x.level.getServer()==server))return;
        ScopedSteelQueueLists.aci$logs().removeIf(o->{var x=logScope(o);return x!=null&&x.level.getServer()==server;});
    }
    public static Lease extension(Object record){return record instanceof Extension e?e.aci$steelLease():null;}
    public static boolean extPulse(Lease x){
        return x==null||x.lane.extended()&&x.allows(x.target);
    }
    public static boolean extHit(Lease x,LivingEntity t,DamageSource d,float amount,BooleanSupplier original){
        if(x==null)return original.getAsBoolean();
        float expected=x.lane==Lane.FIELD?10.875f:x.lane==Lane.RAIN?45.31f:600f;
        if(!x.lane.extended()||!x.allows(t)||!source(d,x)||amount!=expected)return false;
        x.extendedLast=x.level.getGameTime();
        var old=HIT.get();HIT.set(x);
        try{return original.getAsBoolean();}finally{if(old==null)HIT.remove();else HIT.set(old);}
    }
    public static boolean extPush(Lease x,LivingEntity t,Vec3 direction,double strength){
        if(x==null)return true;
        if(x.lane!=Lane.SWING||x.extendedLast!=x.level.getGameTime()||!x.allows(t)||x.moved||strength!=2D
            ||!Double.isFinite(direction.lengthSqr())||direction.lengthSqr()>1.01D
            ||!loaded(x.level,t.getBoundingBox().expandTowards(direction.scale(4D)).inflate(1D)))return false;
        x.moved=true;return true;
    }
    public static boolean extSlow(Lease x,LivingEntity t,net.minecraft.world.effect.MobEffectInstance e,Entity owner,BooleanSupplier original){
        if(x==null)return original.getAsBoolean();
        var type=net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN;
        if(x.lane!=Lane.FIELD||!x.allows(t)||x.extendedLast!=x.level.getGameTime()||owner!=x.actor
            ||!e.is(type)||e.getAmplifier()!=2||e.getDuration()!=30)return false;
        var prev=t.getEffect(type);if(prev!=null&&(x.ownSlow==null||x.ownSlow.get()!=prev||prev.getAmplifier()!=2||prev.getDuration()>30))return false;
        boolean ok=original.getAsBoolean();
        if(ok&&t.getEffect(type)!=null)x.ownSlow=new WeakReference<>(t.getEffect(type));return ok;
    }
    private static void invalidate(Entity subject,java.util.function.Predicate<Lease> when){
        var now=RELEASE.get();if(now!=null&&when.test(now))now.revoked=true;
        for(var x:LOG_RESIDUE)if(x.level==subject.level()&&when.test(x))x.revoked=true;
        for(var ref:PENDING.values()){
            var x=ref.get();
            if(x!=null&&x.level==subject.level()&&when.test(x))x.revoked=true;
        }
    }
    static void leave(net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent e){
        if(e.getLevel() instanceof ServerLevel l&&l.getServer().isSameThread())
            invalidate(e.getEntity(),x->x.actor==e.getEntity()||x.target==e.getEntity());
    }
    static void target(net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent e){
        if(!e.isCanceled()&&e.getEntity().level() instanceof ServerLevel l&&l.getServer().isSameThread())
            invalidate(e.getEntity(),x->x.actor==e.getEntity()&&x.target!=e.getNewAboutToBeSetTarget()
                ||x.target==e.getEntity()&&x.actor!=e.getNewAboutToBeSetTarget());
    }
    public static <T extends Entity> List<T> filter(Lease x,List<T> selected){
        if(x==null)return selected;
        return selected.stream().filter(t->t==x.target&&x.allows(x.target)).toList();
    }
    public static boolean damage(Lease x,LivingEntity t,DamageSource d,float amount,BooleanSupplier original){
        if(x==null)return original.getAsBoolean();
        if(!x.allows(t)||!source(d,x)||amount!=(x.lane==Lane.CLUB?101.25f:x.lane==Lane.ROAR?54.38f:25.31f))return false;
        if(x.lane==Lane.CLUB){if(x.attempted)return false;x.attempted=true;}
        var old=HIT.get();HIT.set(x);
        try{return original.getAsBoolean();}finally{if(old==null)HIT.remove();else HIT.set(old);}
    }
    public static boolean split(Entity t,DamageSource first,DamageSource second,BooleanSupplier original){
        var x=HIT.get();
        if(x==null||x.target!=t||!source(first,x)||!source(second,x))return original.getAsBoolean();
        if(!x.allows(x.target))return false;
        var old=SPLIT.get();SPLIT.set(new Split(x,t,first,second));
        try{return original.getAsBoolean();}finally{if(old==null)SPLIT.remove();else SPLIT.set(old);}
    }
    public static boolean splitFollowup(Entity t,DamageSource first,DamageSource second){
        var s=SPLIT.get();
        return s==null||s.target!=t||s.first!=first||s.second!=second||s.lease.allows(s.lease.target);
    }
    public static boolean clubPush(Lease x,LivingEntity t){
        if(x==null)return true;
        if(x.moved||!x.attempted||!x.allows(t))return false;
        x.moved=true;return true;
    }
}
