package dev.tensura.aci;

import com.github.hvnbael.trnightmare.ability.magic.DragonSlayerKit;
import com.github.hvnbael.trnightmare.ability.magic.earth.steel.SteelMagic;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmarePoisonMagicConfig;
import dev.tensura.aci.mixin.ScopedPoisonQueueLists;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.magic.Magic;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.damage.TensuraDamageTypes;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.ObjectSelectionHelper;
import java.lang.ref.WeakReference;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import java.util.function.BooleanSupplier;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.phys.AABB;

/** Exact native ChantedPoison release with independently owned Roar/Wing records, original hostile only. */
public enum ScopedPoisonSweeps implements AciApi.Adapter {
    INPUT;
    public static final String PKG="com.github.hvnbael.trnightmare.ability.magic.water.poison.";
    public static final String POISON=PKG+"PoisonMagic", ROAR=POISON+"$Roar", WING=POISON+"$Wing";
    public static final String FANG=POISON+"$Fang", STORM=POISON+"$Storm", VENOM=POISON+"$Venom";
    private enum Lane {
        ROAR("poison_dragon_roar","PoisonDragonRoarMagic",ScopedPoisonSweeps.ROAR,20,12000,15,2,8,10,32,4,36.25f,50.75f,.15),
        WING("poison_dragon_wing","PoisonDragonWingMagic",ScopedPoisonSweeps.WING,10,1500,8,1.4,3.7,4,20,2,42.19f,54f,.4),
        FANG("poison_dragon_twin_fang","PoisonDragonTwinFangMagic",ScopedPoisonSweeps.FANG,10,1000,5,1.4,3.7,4,6,2,50.63f,67.5f,.3),
        STORM("poison_dragon_fang_storm","PoisonDragonFangStormMagic",ScopedPoisonSweeps.STORM,40,75000,60,1.4,8,9,40,8,700f,1050f,.25);
        final String id,type,record;final int cast,cd,life,maxHits;final double mp,min,reach,nativeReach,knockback;
        final float damage,mastered;
        boolean venom(){return this==FANG||this==STORM;}
        Lane(String id,String type,String record,int cast,double mp,int cd,double min,double reach,double nativeReach,
             int life,int maxHits,float damage,float mastered,double knockback){
            this.id=id;this.type=PKG+type;this.record=record;this.cast=cast;this.mp=mp;this.cd=cd;this.min=min;
            this.reach=reach;this.nativeReach=nativeReach;this.life=life;this.maxHits=maxHits;
            this.damage=damage;this.mastered=mastered;this.knockback=knockback;
        }
    }
    private static final class Profile {
        static final boolean EXACT=OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11);
    }
    private static boolean enabled(){return Settings.enabled&&Settings.verifiedDefaults&&(Settings.poisonSweeps||Settings.poisonFangLanes)
        &&Settings.nightmaresMagic&&!Settings.legacyNativeAdapters&&Profile.EXACT&&StockCastOwnership.pinnedPair();}
    private static final ThreadLocal<Lease> RELEASE=new ThreadLocal<>(), VENOM_WRITE=new ThreadLocal<>();
    private record Hit(Lease lease,boolean venom){}
    private static final ThreadLocal<Hit> ACTIVE_HIT=new ThreadLocal<>();
    private record Split(Lease lease,Entity target,DamageSource first,DamageSource second,boolean venom){}
    private static final ThreadLocal<Split> SPLIT=new ThreadLocal<>();
    private record Status(Lease lease,boolean corrosion){}
    private static final ThreadLocal<Status> STATUS=new ThreadLocal<>();
    private static final Map<Mob,Long> RETRY=new WeakHashMap<>();
    private static final Map<Mob,WeakReference<Lease>> PENDING=new WeakHashMap<>();
    public interface Carrier {
        LivingEntity aci$poisonOwner();
        Lease aci$poisonLease();
        void aci$poisonLease(Lease lease);
    }
    public interface TimedCarrier extends Carrier {
        ServerLevel aci$poisonLevel();
        DamageSource aci$poisonSource();
        long aci$poisonAt();
        default int aci$poisonIndex(){return 0;}
        default float aci$poisonDamage(){return 0;}
        default DragonSlayerKit.Striker aci$poisonStriker(){return null;}
    }
    public interface VenomCarrier {
        LivingEntity aci$venomTarget();
        LivingEntity aci$venomOwner();
        DamageSource aci$venomSource();
        long aci$venomStart();
        long aci$venomEnd();
        Lease aci$venomLease();
        void aci$venomLease(Lease lease);
    }
    public static final class Lease {
        final Mob a,t;final ManasSkillInstance i;final Lane lane;final ServerLevel world;final long born;
        final int key;final float damage;
        DamageSource source;DragonSlayerKit.Striker striker;
        boolean paying,paid,entered,queued,committed,revoked;int hits,children;
        Lease(Mob a,Mob t,ManasSkillInstance i,Lane lane,int key){
            this.a=a;this.t=t;this.i=i;this.lane=lane;this.key=key;this.world=(ServerLevel)a.level();
            this.born=world.getGameTime();this.damage=i.isMastered(a)?lane.mastered:lane.damage;
        }
        public LivingEntity target(){return t;}
        public boolean alive(){
            long age=world.getGameTime()-born;
            boolean allowed=committed&&!revoked&&age>=0&&age<lane.life&&a.level()==world&&t.level()==world&&live(a,t,i,lane);
            if(!allowed&&committed&&(!lane.venom()||age<lane.life))revoked=true;
            return allowed;
        }
        public boolean allows(LivingEntity victim){return victim==t&&alive();}
        boolean venomAllows(LivingEntity victim){
            if(victim!=t||!lane.venom()||!committed||revoked)return false;
            long age=world.getGameTime()-born;
            boolean allowed=age>=0&&age<lane.life+300&&a.level()==world&&t.level()==world&&live(a,t,i,lane,false);
            if(!allowed)revoked=true;
            return allowed;
        }
        boolean permits(LivingEntity victim,boolean venom){return venom?venomAllows(victim):allows(victim);}
        boolean armed(){
            var slots=TensuraStorages.getAbilityFrom(a);
            return !revoked&&a.level()==world&&live(a,t,i,lane)&&slots!=null&&slots.isAbilityInActivePreset(key,i.getSkill(),0);
        }
    }
    private static final class Declined extends RuntimeException {Declined(){super(null,null,false,false);}}
    private static Lane route(Mob a,ManasSkillInstance i){
        if(!enabled()||i==null||i.getSkillId()==null||!"trnightmare".equals(i.getSkillId().getNamespace())
            ||i.getModes()!=1||!(i.getSkill() instanceof Magic magic))return null;
        Lane l=null;
        for(Lane candidate:Lane.values())if(i.getSkillId().getPath().equals(candidate.id)&&magic.getClass().getName().equals(candidate.type)){l=candidate;break;}
        if(l==null||a!=null&&(magic.getCastingTime(i,a)!=l.cast||magic.getMagiculeCost(a,i,0)!=l.mp||magic.getAuraCost(a,i,0)!=0))return null;
        if(l.venom()?!Settings.poisonFangLanes:!Settings.poisonSweeps)return null;
        var c=NightmarePoisonMagicConfig.get();if(c==null||c.Toxins==null)return null;
        if(l.venom()){
            var v=c.PoisonDragonTwinFang;
            if(v==null||v.venomSeconds!=15||v.venomDamagePerSecond!=6.75f||v.jumpRadius!=5)return null;
        }
        var tox=c.Toxins;
        if(tox.poisonSeconds!=6||tox.maxPoisonAmplifier!=3||tox.corrosionSeconds!=5||tox.corrosionAmplifier!=0)return null;
        return switch(l){
            case ROAR -> {
                var v=c.PoisonDragonRoar;
                yield v!=null&&v.castTicks==20&&v.magiculeCost==12000&&v.cooldown==15&&v.length==10
                    &&v.coneAngle==20&&v.pulses==4&&v.pulseTicks==8&&v.pulseDamage==36.25f&&v.masteredPulseDamage==50.75f
                    &&v.armorShred==3&&v.knockback==.15?l:null;
            }
            case WING -> {
                var v=c.PoisonDragonWing;
                yield v!=null&&v.castTicks==10&&v.magiculeCost==1500&&v.cooldown==8&&v.radius==4
                    &&v.rotations==3&&v.durationTicks==20&&v.damage==42.19f&&v.masteredDamage==54f
                    &&v.maxHitsPerTarget==2&&v.height==2&&v.knockback==.4?l:null;
            }
            case FANG -> {
                var v=c.PoisonDragonTwinFang;
                yield v.castTicks==10&&v.magiculeCost==1000&&v.cooldown==5&&v.reach==4&&v.arcDegrees==110
                    &&v.swipeGapTicks==5&&v.damage==50.63f&&v.masteredDamage==67.5f&&v.knockback==.3?l:null;
            }
            case STORM -> {
                var v=c.FangStorm;
                yield v!=null&&v.castTicks==40&&v.magiculeCost==75000&&v.cooldown==60&&v.radius==9&&v.durationTicks==40
                    &&v.pulseTicks==5&&v.totalDamage==700f&&v.masteredDamageMultiplier==1.5f&&v.height==3&&v.knockback==.25?l:null;
            }
        };
    }
    static ScopedPoisonSweeps adapter(ManasSkillInstance i){return route(null,i)==null?null:INPUT;}
    private static boolean live(Mob a,LivingEntity t,ManasSkillInstance i,Lane lane){return live(a,t,i,lane,true);}
    private static boolean live(Mob a,LivingEntity t,ManasSkillInstance i,Lane lane,boolean body){
        if(lane==null||a.getClass()!=GoblinEntity.class||!(a.level() instanceof ServerLevel l)
            ||!l.getServer().isSameThread()||t==null||t.getClass()!=Zombie.class||t.level()!=l
            ||l.getEntity(a.getUUID())!=a||l.getEntity(t.getUUID())!=t||a.getTarget()!=t||((Mob)t).getTarget()!=a
            ||((Mob)t).isNoAi()||t.isInvulnerable()||!t.isPickable()||a.isBaby()||t.isBaby()
            ||!Combat.eligibleBaseDelayedAttack(a,t)||!Combat.ordinaryMovementMob(a)||StockCastOwnership.blocksAci(a)
            ||(body?(a.distanceToSqr(t)<lane.min*lane.min||a.distanceToSqr(t)>lane.reach*lane.reach
                ||Math.abs(a.getY()-t.getY())>.75||!a.hasLineOfSight(t)):a.distanceToSqr(t)>4096)
            ||l.getNearestPlayer(a,32)!=null||l.getNearestPlayer(t,32)!=null
            ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)
            ||!NativeOwnership.singleOwnerLane(a,t,null)||SerpentLance.summoned(a)||(!(t instanceof net.minecraft.world.entity.Mob)||SerpentLance.summoned((net.minecraft.world.entity.Mob)t))
            ||NativeOrigins.changing(a)||DragonForceModes.carrying(a)||a.isSleeping()||a.isUsingItem()||a.isShiftKeyDown()
            ||!SteelMagic.enemy(a,t)||i.isTemporarySkill()||i.isSubInstance()||i.shouldRemove()||i.isToggled()
            ||i.getMastery()<0||!i.canInteractSkill(a)||route(a,i)!=lane)return false;
        var s=SkillAPI.getSkillsFrom(a);var box=new AABB(a.getEyePosition(),t.getEyePosition()).inflate(lane.nativeReach+3,4,lane.nativeReach+3);
        return s!=null&&s.getSkill(i.getSkillId()).orElse(null)==i&&l.getWorldBorder().isWithinBounds(box)
            &&l.hasChunksAt(BlockPos.containing(box.minX,box.minY,box.minZ),BlockPos.containing(box.maxX,box.maxY,box.maxZ));
    }
    private static boolean budget(Mob a,ManasSkillInstance i,Lane lane){
        var e=TensuraStorages.getExistenceFrom(a);double m=a.getAttributeValue(TensuraAttributes.MAX_MAGICULE);
        return e!=null&&Double.isFinite(m)&&m>0&&Double.isFinite(e.getMagicule())
            &&e.getMagicule()>=lane.mp+.1*m&&!i.onCoolDown(0)&&i.canActivateSkill(a,0);
    }
    private static boolean vacant(Mob a,LivingEntity t,Lane lane){
        if(!lane.venom())return ScopedPoisonQueueLists.aci$roars().stream().noneMatch(o->!(o instanceof Carrier c)||c.aci$poisonOwner()==a)
            &&ScopedPoisonQueueLists.aci$wings().stream().noneMatch(o->!(o instanceof Carrier c)||c.aci$poisonOwner()==a);
        var both=lane==Lane.FANG?ScopedPoisonQueueLists.aci$fangs():ScopedPoisonQueueLists.aci$storms();
        return both.stream().noneMatch(o->!(o instanceof TimedCarrier c)||c.aci$poisonOwner()==a)
            &&venomSlot(a,t);
    }
    private static boolean venomSlot(LivingEntity a,LivingEntity t){
        var old=ScopedPoisonQueueLists.aci$venoms().get(t.getUUID());
        return old==null||old instanceof VenomCarrier c&&c.aci$venomLease()!=null
            &&c.aci$venomOwner()==a&&c.aci$venomTarget()==t;
    }
    private static boolean ray(Mob a,LivingEntity t,Lane l){
        return ObjectSelectionHelper.getTargetingEntity(LivingEntity.class,a,l.nativeReach,1.0,true,true,true)==t;
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        var l=route(a,i);return l!=null&&live(a,a.getTarget(),i,l)&&DragonDashes.floorPose(a)&&budget(a,i,l)
            &&a.level().getGameTime()>=RETRY.getOrDefault(a,0L)&&vacant(a,a.getTarget(),l);
    }
    static boolean aim(Mob a,LivingEntity t,ManasSkillInstance i){
        if(a.getTarget()!=t||!candidate(a,i))return false;
        a.lookAt(Anchor.EYES,t.getBoundingBox().getCenter());a.setYHeadRot(a.getYRot());
        var l=route(a,i);return l!=null&&ray(a,t,l);
    }
    public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    public int mode(){return 0;}
    public double priority(){return 83;}
    public double range(Mob a,ManasSkillInstance i){var r=route(a,i);return r==null?0:r.reach;}
    public int castTicks(Mob a,ManasSkillInstance i){var r=route(a,i);return r==null?-1:r.cast;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return a.getTarget()==t&&candidate(a,i);}
    static boolean release(Mob a,LivingEntity t,ManasSkillInstance i,int slot,Runnable original){
        if(RELEASE.get()!=null||!(t instanceof Mob foe)||!aim(a,t,i))return false;
        var l=route(a,i);if(l==null)return false;
        var f=new Lease(a,foe,i,l,slot);RELEASE.set(f);
        try{
            original.run();f.committed=f.paid&&f.entered&&f.queued&&i.onCoolDown(0);return f.committed;
        }catch(Declined refused){return false;}
        finally{if(!f.committed){f.revoked=true;if(f.paid)RETRY.put(a,f.world.getGameTime()+20L*l.cd);}RELEASE.remove();}
    }
    public static boolean debit(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier original){
        var f=RELEASE.get();if(f==null||f.a!=a)return original.getAsBoolean();
        if(mode!=0||f.i!=i||f.paid||f.paying||f.entered||!f.armed()||!vacant(f.a,f.t,f.lane)||!ray(f.a,f.t,f.lane)||!budget(f.a,i,f.lane))return true;
        f.paying=true;try{boolean reject=original.getAsBoolean();f.paid=!reject;return reject;}finally{f.paying=false;}
    }
    public static void enter(ServerLevel w,LivingEntity caster,ManasSkillInstance i,int mode,Runnable original){
        var f=RELEASE.get();if(f==null||f.a!=caster){original.run();return;}
        if(mode!=0||f.i!=i||w!=f.world||f.entered||!f.paid||!f.armed()||!vacant(f.a,f.t,f.lane)||!ray(f.a,f.t,f.lane))throw new Declined();
        f.entered=true;original.run();
        if(!f.queued)throw new Declined();
    }
    private static boolean source(Lease f,DamageSource source){
        return source!=null&&source.getEntity()==f.a&&source instanceof TensuraDamageSource td
            &&td.tensura$getAbilityInstance()==f.i&&td.tensura$getAbilityMode()==0;
    }
    public static boolean admit(Object obj,ServerLevel w,LivingEntity caster,DamageSource source,float damage,boolean wing,BooleanSupplier original){
        var f=RELEASE.get();if(f==null||f.a!=caster)return original.getAsBoolean();
        if(f.lane!=(wing?Lane.WING:Lane.ROAR)||!f.paid||!f.entered||f.world!=w||f.queued||!f.armed()
            ||!(obj instanceof Carrier c)||c.aci$poisonOwner()!=caster||c.aci$poisonLease()!=null
            ||!obj.getClass().getName().equals(f.lane.record)||damage!=f.damage||!source(f,source)
            ||!source.is(wing?TensuraDamageTypes.WATER_ELEMENTAL:TensuraDamageTypes.POISONOUS_BREATH))throw new Declined();
        f.source=source;c.aci$poisonLease(f);
        if(!original.getAsBoolean()){c.aci$poisonLease(null);throw new Declined();}
        f.queued=true;PENDING.put(f.a,new WeakReference<>(f));return true;
    }
    public static boolean stormReplace(LivingEntity caster,BooleanSupplier original){
        var f=RELEASE.get();
        if(f==null||f.a!=caster)return original.getAsBoolean();
        if(f.lane!=Lane.STORM||!f.entered||!f.paid||!f.armed()||!vacant(f.a,f.t,f.lane))throw new Declined();
        // Admission proves this caster has no storm. Do not allow a native replace
        // to consume any existing record while a scoped activation is in progress.
        return false;
    }
    public static boolean admitFollow(Object nativeRecord,ServerLevel w,LivingEntity caster,DamageSource source,
                                      DragonSlayerKit.Striker striker,float damage,BooleanSupplier original){
        var f=RELEASE.get();if(f==null||f.a!=caster)return original.getAsBoolean();
        var lane=striker==null?Lane.FANG:Lane.STORM;
        if(f.lane!=lane||!f.paid||!f.entered||f.queued||f.world!=w||!f.armed()
            ||!(nativeRecord instanceof TimedCarrier c)||!nativeRecord.getClass().getName().equals(lane.record)
            ||c.aci$poisonLease()!=null||c.aci$poisonOwner()!=caster||c.aci$poisonLevel()!=w||c.aci$poisonSource()!=source
            ||!source(f,source)||!source.is(TensuraDamageTypes.WATER_ELEMENTAL)||!venomSlot(f.a,f.t))throw new Declined();
        if(lane==Lane.FANG){
            if(c.aci$poisonIndex()!=f.children||f.children>=2||c.aci$poisonAt()!=f.born+5L*f.children
                ||damage!=f.damage||c.aci$poisonDamage()!=damage||f.children>0&&f.source!=source)throw new Declined();
        }else if(f.children!=0||c.aci$poisonAt()!=f.born||c.aci$poisonStriker()!=striker||striker.caster()!=caster
            ||striker.instance()!=f.i||striker.magic()!=f.i.getSkill()||striker.mode()!=0
            ||!TensuraDamageTypes.WATER_ELEMENTAL.equals(striker.element())
            ||striker.scale()!=(f.i.isMastered(f.a)?1.5f:1f))throw new Declined();
        f.source=source;f.striker=striker;c.aci$poisonLease(f);
        if(!original.getAsBoolean()){c.aci$poisonLease(null);throw new Declined();}
        f.children++;
        f.queued=f.children==(lane==Lane.FANG?2:1);
        if(f.queued)PENDING.put(f.a,new WeakReference<>(f));
        return true;
    }
    public static Lease carried(Object record){return record instanceof Carrier c?c.aci$poisonLease():null;}
    private static boolean nativeHit(Lease lease,LivingEntity t,boolean venom,BooleanSupplier original){
        if(!lease.permits(t,venom))return false;
        var old=ACTIVE_HIT.get();ACTIVE_HIT.set(new Hit(lease,venom));
        try{return original.getAsBoolean();}finally{if(old==null)ACTIVE_HIT.remove();else ACTIVE_HIT.set(old);}
    }
    public static boolean hit(Lease lease,LivingEntity t,DamageSource source,float damage,BooleanSupplier original){
        if(lease==null)return original.getAsBoolean();
        if(!lease.allows(t)||source!=lease.source||damage!=lease.damage||lease.hits>=lease.lane.maxHits)return false;
        lease.hits++;
        return nativeHit(lease,t,false,original);
    }
    public static boolean stormHit(Lease lease,DragonSlayerKit.Striker striker,LivingEntity t,float amount,BooleanSupplier original){
        if(lease==null)return original.getAsBoolean();
        if(lease.lane!=Lane.STORM||striker!=lease.striker||!Float.isFinite(amount)||amount<=0
            ||amount>700f||!lease.allows(t)||lease.hits>=lease.lane.maxHits)return false;
        lease.hits++;
        return nativeHit(lease,t,false,original);
    }
    public static void venom(Lease f,LivingEntity t,LivingEntity caster,DamageSource source,Runnable original){
        if(f==null){original.run();return;}
        if(!f.lane.venom()||caster!=f.a||f.source!=source||!f.allows(t)||!venomSlot(caster,t))return;
        var old=VENOM_WRITE.get();VENOM_WRITE.set(f);
        try{original.run();}finally{if(old==null)VENOM_WRITE.remove();else VENOM_WRITE.set(old);}
    }
    public static Object markVenom(Map<Object,Object> map,Object key,Object record,LivingEntity target,LivingEntity caster,
                                   DamageSource source,java.util.function.Supplier<Object> original){
        var f=VENOM_WRITE.get();if(f==null)return original.get();
        long now=f.world.getGameTime();
        if(f.a!=caster||f.t!=target||source!=f.source||!f.allows(target)||!target.getUUID().equals(key)
            ||!(record instanceof VenomCarrier c)||!record.getClass().getName().equals(VENOM)
            ||c.aci$venomLease()!=null||c.aci$venomOwner()!=caster||c.aci$venomTarget()!=target||c.aci$venomSource()!=source
            ||c.aci$venomStart()!=now||c.aci$venomEnd()!=now+300||!venomSlot(caster,target))return map.get(key);
        c.aci$venomLease(f);
        return original.get();
    }
    public static boolean liveVenom(Object record,LivingEntity target){
        return !(record instanceof VenomCarrier c)||c.aci$venomLease()==null
            ||c.aci$venomTarget()==target&&ScopedPoisonQueueLists.aci$venoms().get(target.getUUID())==record
              &&c.aci$venomLease().venomAllows(target);
    }
    public static boolean venomHit(Object record,LivingEntity target,DamageSource source,float amount,BooleanSupplier original){
        if(!(record instanceof VenomCarrier c)||c.aci$venomLease()==null)return original.getAsBoolean();
        var f=c.aci$venomLease();
        return c.aci$venomSource()==source&&f.source==source&&amount==6.75f&&liveVenom(record,target)
            &&nativeHit(f,target,true,original);
    }
    public static Object noDeathJump(Object record){
        // Native removal already happened. A dead marked victim cannot authorize a replacement foe.
        return record instanceof VenomCarrier c&&c.aci$venomLease()!=null?null:record;
    }
    public static boolean split(Entity t,DamageSource first,DamageSource second,BooleanSupplier original){
        var hit=ACTIVE_HIT.get();
        if(hit==null||hit.lease.t!=t||!source(hit.lease,first)||!source(hit.lease,second))return original.getAsBoolean();
        var f=hit.lease;
        if(!f.permits(f.t,hit.venom))return false;
        var old=SPLIT.get();SPLIT.set(new Split(f,t,first,second,hit.venom));
        try{return original.getAsBoolean();}finally{if(old==null)SPLIT.remove();else SPLIT.set(old);}
    }
    public static boolean splitNext(Entity t,DamageSource first,DamageSource second){
        var s=SPLIT.get();return s==null||s.target!=t||s.first!=first||s.second!=second||s.lease.permits(s.lease.t,s.venom);
    }
    public static void toxin(Lease lease,LivingEntity t,LivingEntity caster,boolean corrosion,Runnable original){
        if(lease==null){original.run();return;}
        if(caster!=lease.a||!lease.allows(t)||corrosion&&lease.lane!=Lane.ROAR&&lease.lane!=Lane.STORM)return;
        var old=STATUS.get();STATUS.set(new Status(lease,corrosion));
        try{original.run();}finally{if(old==null)STATUS.remove();else STATUS.set(old);}
    }
    public static boolean nativeToxin(LivingEntity t,MobEffectInstance effect,Entity caster,BooleanSupplier original){
        var s=STATUS.get();if(s==null)return original.getAsBoolean();
        if(caster!=s.lease.a||!s.lease.allows(t)||effect.getDuration()<1)return false;
        boolean valid=s.corrosion?effect.is(TensuraMobEffects.getReference(TensuraMobEffects.CORROSION))
            &&effect.getAmplifier()==0&&effect.getDuration()==100
            :effect.is(MobEffects.POISON)&&effect.getAmplifier()>=0&&effect.getAmplifier()<=3&&effect.getDuration()<=120;
        if(!valid)return false;
        STATUS.remove();
        try{
            // Storm's delayed native Corrosion health and equipment writes keep custody.
            // Never attach to a pre-existing foreign carrier or leak to a new target.
            if(s.lease.lane==Lane.STORM)return s.corrosion?
                ScopedNightmareHybridStatus.acidRefresh(s.lease,t,effect,()->s.lease.venomAllows(t),original):
                ScopedNightmareHybridStatus.hazardRefresh(s.lease,t,effect,()->s.lease.venomAllows(t),original);
            return original.getAsBoolean();
        }finally{STATUS.set(s);}
    }
    private static void invalidate(Entity x,java.util.function.Predicate<Lease> test){
        var own=RELEASE.get();if(own!=null&&test.test(own))own.revoked=true;
        for(var ref:PENDING.values()){var l=ref.get();if(l!=null&&l.world==x.level()&&test.test(l))l.revoked=true;}
        if(!(x instanceof LivingEntity)||PENDING.isEmpty()&&!Settings.poisonFangLanes||!StockCastOwnership.pinnedPair())return;
        for(var rec:ScopedPoisonQueueLists.aci$venoms().values()){
            if(rec instanceof VenomCarrier c){
                var l=c.aci$venomLease();if(l!=null&&l.world==x.level()&&test.test(l))l.revoked=true;
            }
        }
    }
    static void leave(net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent e){
        if(e.getLevel() instanceof ServerLevel w&&w.getServer().isSameThread())
            invalidate(e.getEntity(),f->f.a==e.getEntity()||f.t==e.getEntity());
    }
    static void target(net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent e){
        if(e.isCanceled()||!(e.getEntity().level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        var who=e.getEntity();var next=e.getNewAboutToBeSetTarget();
        invalidate(who,f->who==f.a&&next!=f.t||who==f.t&&next!=f.a);
    }
    public static boolean push(Lease f,LivingEntity t,double amount){
        return f==null||amount==f.lane.knockback&&f.allows(t);
    }
}
