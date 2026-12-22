package dev.tensura.aci;

import com.github.hvnbael.trnightmare.ability.battlewill.ArtSupport;
import com.github.hvnbael.trnightmare.ability.magic.ark.ArkHelper;
import com.github.hvnbael.trnightmare.ability.magic.fire.NapalmBurstMagic;
import com.github.hvnbael.trnightmare.ability.skill.unique.triskelion.TriskelionGrace;
import com.github.hvnbael.trnightmare.config.ability.magic.ArkConfig;
import com.github.hvnbael.trnightmare.config.ability.skill.TriskelionConfig;
import com.github.hvnbael.trnightmare.registry.NightmareMobEffects;
import dev.tensura.aci.mixin.ScopedArkTwinMaps;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.ability.magic.Magic;
import io.github.manasmods.tensura.damage.*;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import io.github.manasmods.tensura.util.*;
import java.util.*;
import java.util.function.*;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Four opt-in native Ark routes for prelearned nonplayer spells and Triskelion. */
public enum ScopedArkTwin implements AciApi.Adapter {
    MARK("ark",ScopedArkTwin.MARK_TYPE,20,1500,10,80F,2),
    RADIANCE("ark_radiance",ScopedArkTwin.RADIANCE_TYPE,30,20000,40,600F,20),
    CHEST("ark_holy_chest",ScopedArkTwin.CHEST_TYPE,20,60000,20,400F,30),
    COAT("ark_saints_coat",ScopedArkTwin.COAT_TYPE,20,5000,5,0F,0);
    public static final String HELPER="com.github.hvnbael.trnightmare.ability.magic.ark.ArkHelper";
    public static final String MARK_TYPE="com.github.hvnbael.trnightmare.ability.magic.ark.ArkMagic";
    public static final String RADIANCE_TYPE="com.github.hvnbael.trnightmare.ability.magic.ark.ArkRadianceMagic";
    public static final String CHEST_TYPE="com.github.hvnbael.trnightmare.ability.magic.ark.ArkHolyChestMagic";
    public static final String COAT_TYPE="com.github.hvnbael.trnightmare.ability.magic.ark.ArkSaintsCoatMagic";
    public static final String GRACE="com.github.hvnbael.trnightmare.ability.skill.unique.triskelion.TriskelionGrace";
    public interface Woven {}
    public interface NativeMark {UUID aci$caster();long aci$until();}
    public interface NativeSeal {
        UUID aci$sealCaster(); Vec3 aci$sealAnchor(); long aci$sealStart(); long aci$sealUntil();
        ManasSkillInstance aci$sealInstance(); int aci$sealMode();
    }
    private static final ResourceLocation TRISK=ResourceLocation.parse("trnightmare:triskelion");
    private final ResourceLocation id;private final String type;
    private final int windup,spirit,cd;private final double advert;private final float raw;
    ScopedArkTwin(String id,String type,int windup,double advert,int sp,float raw,int cd){
        this.id=ResourceLocation.parse("trnightmare:"+id);this.type=type;this.windup=windup;this.advert=advert;spirit=sp;this.raw=raw;this.cd=cd;
    }
    private static final class Profile{static final boolean OK=OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11);}
    private static final class Declined extends RuntimeException{Declined(){super(null,null,false,false);}}
    private record Line(Vec3 from,Vec3 end,AABB region){}
    private static final class SealLease {
        final Cast frame;
        final NativeSeal nativeRow;
        MobEffectInstance paralysis,silence;
        boolean committed,revoked,removed,finalHit,iframes,drained,restored;
        SealLease(Cast f,NativeSeal row){frame=f;nativeRow=row;}
    }
    private record Lease(Mob a,Mob t,ServerLevel w,ManasSkillInstance spell,ManasSkillInstance trisk,NativeMark body,UUID reverse){}
    private static final class Cast {
        final ScopedArkTwin row;final Mob a,t;final ServerLevel w;final ManasSkillInstance i,trisk;final int key;final Lease lease;final long begun;
        int tick=-1;Line line;Vec3 impact;MobEffectInstance charge;float expectedHit;
        boolean holding,enteredHold,releasing,entered,chargeRemoved,asked,paid,sawTarget,put,revPut,detonating,rem,revRem;
        boolean query,smite,iframes,hurt,accepted,pushed,impulse,healed,cd,revoked;
        boolean blessing,cleanse;NativeMark newMark;UUID newReverse;
        SealLease seal;MobEffectInstance coat; 
        Cast(ScopedArkTwin r,Mob a,Mob t,ManasSkillInstance i,int key,Lease old){
            row=r;this.a=a;this.t=t;this.i=i;trisk=TriskelionGrace.instance(a);this.key=key;lease=old;
            w=(ServerLevel)a.level();begun=w.getGameTime();
        }
        int duration(){return lease==null?row.windup:1;}
    }
    private static final Map<Mob,Cast> CHARGES=new IdentityHashMap<>();
    private static final Map<Mob,Lease> LEASES=new IdentityHashMap<>();
    private static final ThreadLocal<Cast> INPUT=new ThreadLocal<>();
    private static final Map<NativeSeal,SealLease> SEALS=new IdentityHashMap<>();
    private static final ThreadLocal<SealLease> SEAL_TICK=new ThreadLocal<>();
    private static final ThreadLocal<Boolean> SEAL_PASS=new ThreadLocal<>();

    static ScopedArkTwin adapter(ManasSkillInstance i){
        if(i==null||!Settings.experimentalArkTwin||!Settings.enabled||!Settings.verifiedDefaults||!Settings.nightmaresMagic
            ||Settings.legacyNativeAdapters||!(i.getSkill() instanceof Woven)||i.getModes()!=1
            ||!Profile.OK||!VerifiedLanes.pinnedCore()||!StockCastOwnership.pinnedPair())return null;
        for(var r:values())if(r.id.equals(i.getSkillId())&&r.type.equals(i.getSkill().getClass().getName()))return r;
        return null;
    }
    private static boolean config(ScopedArkTwin r,Mob a,ManasSkillInstance i){
        if(!(i.getSkill() instanceof Magic s)||s.getCastingTime(i,a,r!=CHEST&&i.isMastered(a))!=(r==COAT?1:r.windup)||s.getMagiculeCost(a,i,0)!=r.advert||s.getAuraCost(a,i,0)!=0D)return false;
        var c=ArkConfig.get();var k=TriskelionConfig.get();
        if(c==null||k==null||k.ark==null||k.ark.costShare!=.7D||TriskelionGrace.arkCostShare(a)!=.7D
            ||ArkHelper.scale(a)!=1F||c.majinMultiplier!=2D)return false;
        if(r==CHEST)return c.chestMagiculeCost==60000D&&c.chestSpiritronCost==20&&c.chestCastTicks==20
            &&c.chestRange==24D&&c.chestSealTicks==80&&c.chestDrainPerSecond==.1D&&c.chestDamage==400F
            &&c.chestCooldown==30&&k.ark.chestSpiritualShare==.03D&&k.ark.chestRadius==8D;
        if(r==COAT)return c.coatMagiculePerSecond==5000D&&c.coatSpiritronPerSecond==5&&c.coatReduction==.5D
            &&c.coatMajinReduction==.75D&&c.coatScorchDamage==20F&&k.ark.coatRange==16D&&k.ark.coatLingerSeconds==20;
        return r==MARK?c.markMagiculeCost==1500D&&c.markSpiritronCost==10&&c.markRange==16D&&c.markRadius==3D
            &&c.markCastTicks==20&&c.markDamage==80F&&c.markCooldown==2&&c.markDisarmTicks==0&&c.markLifeTicks==600
            &&k.ark.blastHealShare==.25D:c.radianceMagiculeCost==20000D&&c.radianceSpiritronCost==40
            &&c.radianceChargeTicks==30&&c.radianceRange==48D&&c.radianceRadius==1.5D&&c.radianceDamage==600F&&c.radianceCooldown==20;
    }
    private static boolean actor(ScopedArkTwin r,Mob a,ManasSkillInstance i,ManasSkillInstance trisk){
        if(r==null||adapter(i)!=r||trisk==null||!TRISK.equals(trisk.getSkillId())||trisk!=TriskelionGrace.instance(a)
            ||trisk.shouldRemove()||trisk.isSubInstance()||trisk.isTemporarySkill()||!trisk.canInteractSkill(a)
            ||!Double.isFinite(trisk.getMastery())||trisk.getMastery()<0D||!ArkHelper.canUseArk(a)||ArkHelper.isGoddess(a)
            ||a.getClass()!=GoblinEntity.class||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()
            ||w.getEntity(a.getUUID())!=a||!a.isAlive()||a.isRemoved()||a.isBaby()||a.isNoAi()||a.isPassenger()||a.isVehicle()
            ||a.isInLiquid()||a.isSleeping()||a.isUsingItem()||a.isShiftKeyDown()||w.getNearestPlayer(a,56)!=null
            ||StockCastOwnership.blocksAci(a)||NativeOrigins.changing(a)||!NativeOwnership.confirmedUnowned(a)||SerpentLance.summoned(a)
            ||i.shouldRemove()||i.isSubInstance()||i.isTemporarySkill()||i.isToggled()||!Double.isFinite(i.getMastery())
            ||i.getMastery()<0||r!=CHEST&&i.isMastered(a)||!i.canInteractSkill(a)||!config(r,a,i))return false;
        var book=SkillAPI.getSkillsFrom(a);return book!=null&&book.getSkill(r.id).orElse(null)==i&&book.getSkill(TRISK).orElse(null)==trisk;
    }
    private static boolean live(ScopedArkTwin r,Mob a,Mob t,ManasSkillInstance i,ManasSkillInstance trisk){
        if(!actor(r,a,i,trisk)||t.getClass()!=Zombie.class||t.level()!=a.level()||a.getTarget()!=t||t.getTarget()!=a
            ||!t.isAlive()||t.isRemoved()||t.isBaby()||t.isNoAi()||t.isPassenger()||t.isVehicle()||t.isInLiquid()
            ||t.isInvulnerable()||!t.isPickable()||!a.hasLineOfSight(t)||!Combat.eligibleBaseDelayedAttack(a,t)
            ||!ArkHelper.hostile(a,t)||ArtSupport.noForcedMove(t)||StockCastOwnership.blocksAci(t)
            ||NativeOrigins.changing(t)||!NativeOwnership.confirmedUnowned(t)||!NativeOwnership.singleOwnerLane(a,t,null)
            ||SerpentLance.summoned(t))return false;
        var w=(ServerLevel)a.level();
        return w.getEntity(t.getUUID())==t&&w.getNearestPlayer(t,56)==null&&a.distanceToSqr(t)<=r.range(a,i)*r.range(a,i);
    }
    private static boolean enough(Mob a,ScopedArkTwin r){
        var ep=TensuraStorages.getExistenceFrom(a);double max=EnergyHelper.getMaxMagicule(a);
        return !a.hasInfiniteMaterials()&&ep!=null&&Double.isFinite(max)&&max>0D&&Double.isFinite(ep.getAura())
            &&Double.isFinite(ep.getMagicule())&&ep.getMagicule()>=r.advert*.7D+Math.max(1D,max*.1D);
    }
    private static boolean loaded(ServerLevel w,AABB q){return w.getWorldBorder().isWithinBounds(q)
        &&w.hasChunksAt(BlockPos.containing(q.minX,q.minY,q.minZ),BlockPos.containing(q.maxX,q.maxY,q.maxZ));}
    private static boolean beamHits(Line l,LivingEntity t){
        var b=t.getBoundingBox().inflate(1.5D);return b.contains(l.from)||b.clip(l.from,l.end).isPresent();
    }
    private static Line optical(Mob a,Mob t,ServerLevel w){
        var from=NapalmBurstMagic.hand(a,1F);var to=from.add(a.getLookAngle().scale(48D));
        if(!loaded(w,new AABB(from,to).inflate(2.5D)))return null;
        var clip=w.clip(new ClipContext(from,to,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,a));
        var end=clip.getType()==HitResult.Type.MISS?to:clip.getLocation();
        var line=new Line(from,end,new AABB(from,end).inflate(2.5D));
        if(!line.region.intersects(t.getBoundingBox())||!beamHits(line,t))return null;
        return w.getEntitiesOfClass(LivingEntity.class,line.region,e->e!=a&&e!=t&&e.isAlive()
            &&(ArkHelper.hostile(a,e)||TriskelionGrace.ally(a,e))&&beamHits(line,e)).isEmpty()?line:null;
    }
    private static boolean inSphere(Vec3 center,LivingEntity e){
        return e.getBoundingBox().getCenter().distanceTo(center)<=3D+e.getBbWidth()*.5D;
    }
    private static boolean sphere(Cast f,Vec3 center){
        var box=new AABB(center,center).inflate(3D);
        return loaded(f.w,box.inflate(2D))&&inSphere(center,f.t)
            &&f.w.getEntitiesOfClass(LivingEntity.class,box,e->e!=f.a&&e!=f.t&&e.isAlive()
                &&(ArkHelper.hostile(f.a,e)||TriskelionGrace.ally(f.a,e))&&inSphere(center,e)).isEmpty();
    }
    private static boolean free(Mob a,Mob t){
        return ScopedArkTwinMaps.forward().get(t.getUUID())==null&&ScopedArkTwinMaps.reverse().get(a.getUUID())==null;
    }
    private static boolean owns(Lease l){
        return l!=null&&l.w.getGameTime()<=l.body.aci$until()
            &&ScopedArkTwinMaps.forward().get(l.t.getUUID())==l.body
            &&ScopedArkTwinMaps.reverse().get(l.a.getUUID())==l.reverse&&l.reverse.equals(l.t.getUUID())
            &&l.body.aci$caster().equals(l.a.getUUID());
    }
    private static boolean leaseLive(Lease l){return owns(l)&&live(MARK,l.a,l.t,l.spell,l.trisk);}
    private static Holder<MobEffect> paralysis(){return TensuraMobEffects.getReference(TensuraMobEffects.PARALYSIS);}
    private static Holder<MobEffect> silence(){return TensuraMobEffects.getReference(TensuraMobEffects.SILENCE);}
    private static boolean sealResource(LivingEntity target){
        var ep=TensuraStorages.getExistenceFrom(target);double cap=EnergyHelper.getMaxMagicule(target);
        return ep!=null&&Double.isFinite(cap)&&cap>0D&&Double.isFinite(ep.getMagicule())&&ep.getMagicule()>=0D;
    }
    private static boolean sealReady(Cast f){
        return ScopedArkTwinMaps.seals().get(f.t.getUUID())==null
            &&!f.t.hasEffect(paralysis())&&!f.t.hasEffect(silence())&&f.t.onGround()
            &&anchorSafe(f,f.t.position())&&sealResource(f.t);
    }
    private static boolean coatThreat(Mob a,Mob t){return !ArkHelper.isMajin(t)&&t.getMainHandItem().isEmpty()&&a.distanceToSqr(t)<=16D;}
    private static boolean branch(Cast f){
        if(f.row==COAT)return coatThreat(f.a,f.t)&&ScopedNightmareHybridStatus.availablePlain(f,f.a,NightmareMobEffects.ARK_SAINTS_COAT);
        if(f.row==CHEST)return f.seal==null?sealReady(f):sealLive(f.seal,false);
        if(f.row==RADIANCE)return true;
        return f.lease==null?free(f.a,f.t):f.detonating
            ?f.rem&&f.revRem||owns(f.lease):leaseLive(f.lease);
    }
    private static boolean opportunity(Cast f){
        if(f.row==COAT)return coatThreat(f.a,f.t);
        if(f.row==CHEST){
            var eye=f.a.getEyePosition();
            return loaded(f.w,new AABB(eye,eye.add(f.a.getViewVector(1F).scale(24D))).inflate(1D))
                &&ObjectSelectionHelper.getTargetingEntity(f.a,24D,false)==f.t;
        }
        if(f.row==RADIANCE){var line=optical(f.a,f.t,f.w);if(line==null)return false;f.line=line;return true;}
        if(f.lease!=null)return sphere(f,f.t.getBoundingBox().getCenter());
        var eye=f.a.getEyePosition();
        return loaded(f.w,new AABB(eye,eye.add(f.a.getViewVector(1F).scale(16D))).inflate(1D))
            &&ObjectSelectionHelper.getTargetingEntity(f.a,16D,false)==f.t;
    }
    private static boolean slot(Cast f){
        var b=TensuraStorages.getAbilityFrom(f.a);return b!=null&&b.isAbilityInActivePreset(f.key,f.i.getSkill(),0);
    }
    private static boolean armed(Cast f){
        return !f.revoked&&slot(f)&&live(f.row,f.a,f.t,f.i,f.trisk)&&f.i.canActivateSkill(f.a,0)&&!f.i.onCoolDown(0)&&branch(f);
    }
    private static boolean staying(Cast f){return slot(f)&&actor(f.row,f.a,f.i,f.trisk)&&f.a.level()==f.w;}
    private static boolean chargeAvailable(Cast f){
        return f.row!=RADIANCE||ScopedNightmareHybridStatus.availablePlain(f,f.a,NightmareMobEffects.ARK_RADIANCE_CHARGE);
    }
    private static Lease pending(Mob a){var l=LEASES.get(a);return leaseLive(l)?l:null;}
    static boolean candidate(Mob a,ManasSkillInstance i){
        var r=adapter(i);if(r==null||!(a.getTarget() instanceof Mob t)||!live(r,a,t,i,TriskelionGrace.instance(a))
            ||!a.onGround()||i.onCoolDown(0)||!i.canActivateSkill(a,0))return false;
        var l=r==MARK?pending(a):null;
        if(r==CHEST)return !i.isMastered(a)&&enough(a,r)&&sealReady(new Cast(r,a,t,i,-1,null));
        if(r==COAT){
            var active=CHARGES.get(a);
            return coatThreat(a,t)&&(active==null?enough(a,r)&&!a.hasEffect(NightmareMobEffects.ARK_SAINTS_COAT):
                active.row==COAT&&active.i==i&&active.t==t&&(active.paid||enough(a,r))&&branch(active));
        }
        if(r==MARK){if(l!=null)return l.spell==i&&l.t==t;return free(a,t)&&enough(a,r);}
        var busy=CHARGES.get(a);return a.distanceToSqr(t)>=9D&&enough(a,r)
            &&(busy==null?!a.hasEffect(NightmareMobEffects.ARK_RADIANCE_CHARGE):busy.i==i&&busy.t==t&&chargeAvailable(busy));
    }
    static boolean aim(Mob a,LivingEntity x,ManasSkillInstance i){
        if(!(x instanceof Mob t)||t!=a.getTarget()||!candidate(a,i))return false;
        a.lookAt(Anchor.EYES,t.getBoundingBox().getCenter());a.setYHeadRot(a.getYRot());
        var r=adapter(i);return opportunity(new Cast(r,a,t,i,-1,r==MARK?pending(a):null));
    }
    public AciApi.Role role(){return this==COAT?AciApi.Role.BUFF:this==CHEST?AciApi.Role.CONTROL:AciApi.Role.DAMAGE;}
    public boolean defensive(){return this==COAT;}
    public int mode(){return 0;}
    public double range(Mob a,ManasSkillInstance i){return this==MARK?14D:this==CHEST?20D:this==COAT?4D:32D;}
    public double priority(){return this==MARK?84D:69D;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return t==a.getTarget()&&candidate(a,i);}
    public int castTicks(Mob a,ManasSkillInstance i){return this==MARK&&pending(a)!=null?1:windup;}
    public double estimatedMagiculeCost(Mob a,LivingEntity t,ManasSkillInstance i,double nativeCost){return this==MARK&&pending(a)!=null?0D:advert*.7D;}
    static boolean start(Mob a,LivingEntity x,ManasSkillInstance i,int key,BooleanSupplier stock){
        if(INPUT.get()!=null||CHARGES.containsKey(a)||!aim(a,x,i)||!(x instanceof Mob t))return false;
        var r=adapter(i);var f=new Cast(r,a,t,i,key,r==MARK?pending(a):null);
        if(!armed(f)||!chargeAvailable(f)||!stock.getAsBoolean())return false;
        CHARGES.put(a,f);return true;
    }
    static boolean drive(Mob a,LivingEntity x,ManasSkillInstance i,int key,int tick,BooleanSupplier stockHold,Runnable stockRelease){
        var f=CHARGES.get(a);
        if(f==null||INPUT.get()!=null||f.t!=x||f.i!=i||f.key!=key||f.tick+1!=tick||tick>f.duration()
            ||!armed(f)||!aim(a,x,i)||!opportunity(f)||!chargeAvailable(f)
            ||f.lease==null&&(!f.paid||f.row!=COAT)&&!enough(a,f.row))return false;
        f.tick=tick;INPUT.set(f);
        boolean accepted=false;
        try{
            if(tick<f.duration()){
                f.holding=true;f.enteredHold=f.row==CHEST; // Chest inherits the exact read-only NPC Magic.onHeld.
                boolean keep=stockHold.getAsBoolean()&&f.enteredHold&&armed(f)&&chargeAvailable(f)
                    &&(f.row!=RADIANCE||f.charge!=null&&f.a.getEffect(NightmareMobEffects.ARK_RADIANCE_CHARGE)==f.charge)
                    &&(f.row!=COAT||f.paid&&f.coat!=null&&f.a.getEffect(NightmareMobEffects.ARK_SAINTS_COAT)==f.coat
                        &&ScopedNightmareHybridStatus.ownsCarrier(f.coat));
                return keep;
            }
            f.releasing=true;stockRelease.run();
            if(f.row==RADIANCE){accepted=f.paid&&f.hurt&&f.cd;if(accepted)Combat.directOutcome(a,f.t,f.row.id,f.accepted);}
            else if(f.row==CHEST){accepted=f.paid&&f.cd&&sealLive(f.seal,false)&&sealEffects(f.seal);if(accepted)f.seal.committed=true;}
            else if(f.row==COAT){accepted=f.paid&&f.entered&&f.chargeRemoved;}
            else if(f.lease==null){
                var l=f.newMark==null||f.newReverse==null?null:new Lease(f.a,f.t,f.w,f.i,f.trisk,f.newMark,f.newReverse);
                if(f.paid&&f.put&&f.revPut&&leaseLive(l)){LEASES.put(a,l);accepted=true;}
            }else{
                accepted=f.rem&&f.revRem&&f.hurt&&f.cd;
                if(accepted)Combat.directOutcome(a,f.t,f.row.id,f.accepted);
            }
            return false;
        }catch(Declined no){return false;}
        finally{
            INPUT.remove();f.holding=false;
            if(f.releasing&&f.lease!=null&&f.rem){
                if(f.revRem)LEASES.remove(a,f.lease);else forget(f.lease);
            }
            if(f.releasing&&!accepted&&f.seal!=null)retireSeal(f.seal);
            if(f.releasing&&!accepted&&f.newMark!=null)forget(new Lease(f.a,f.t,f.w,f.i,f.trisk,f.newMark,f.newReverse));
        }
    }
    private static boolean foreign(Cast f,BooleanSupplier stock){
        if(f==null)return stock.getAsBoolean();INPUT.remove();try{return stock.getAsBoolean();}finally{INPUT.set(f);}
    }
    private static void foreign(Cast f,Runnable stock){
        if(f==null){stock.run();return;}INPUT.remove();try{stock.run();}finally{INPUT.set(f);}
    }
    public static boolean holdBody(ScopedArkTwin r,LivingEntity a,ManasSkillInstance i,int tick,int mode,BooleanSupplier stock){
        var f=INPUT.get();
        if(f==null||f.row!=r||f.a!=a||f.i!=i){
            if(a instanceof Mob m&&((CHARGES.get(m)!=null&&CHARGES.get(m).i==i)||(r==MARK&&LEASES.get(m)!=null&&LEASES.get(m).spell==i)))return false;
            if(f==null)return stock.getAsBoolean();
            INPUT.remove();try{return stock.getAsBoolean();}finally{INPUT.set(f);}
        }
        if(!armed(f)||!f.holding||f.enteredHold||mode!=0||tick!=f.tick)return false;
        f.enteredHold=true;return stock.getAsBoolean();
    }
    public static void releaseBody(ScopedArkTwin r,LivingEntity a,ManasSkillInstance i,int tick,int key,int mode,Runnable stock){
        var f=INPUT.get();
        if(f==null||f.row!=r||f.a!=a||f.i!=i){
            if(a instanceof Mob m&&((CHARGES.get(m)!=null&&CHARGES.get(m).i==i)||(r==MARK&&LEASES.get(m)!=null&&LEASES.get(m).spell==i)))return;
            foreign(f,stock);return;
        }
        if(f.entered)return;
        if(!armed(f)||!f.releasing||key!=f.key||mode!=0||tick!=f.duration()||tick!=f.tick)throw new Declined();
        f.entered=true;stock.run();
    }
    public static boolean charge(LivingEntity a,MobEffectInstance effect,BooleanSupplier stock){
        var f=INPUT.get();if(f==null||f.a!=a)return stock.getAsBoolean();
        if(f.row!=RADIANCE||!f.holding||!f.enteredHold||!armed(f)||!effect.is(NightmareMobEffects.ARK_RADIANCE_CHARGE))return false;
        boolean result=ScopedNightmareHybridStatus.plainRefresh(f,a,effect,6,0,()->!f.revoked&&CHARGES.get(f.a)==f
            &&live(f.row,f.a,f.t,f.i,f.trisk),stock);
        if(ScopedNightmareHybridStatus.availablePlain(f,a,effect.getEffect()))f.charge=a.getEffect(effect.getEffect());
        return result;
    }
    public static boolean clearCharge(LivingEntity a,Holder<MobEffect> kind,BooleanSupplier stock){
        var f=INPUT.get();if(f==null||f.a!=a)return stock.getAsBoolean();
        if(f.row!=RADIANCE||!f.entered||!armed(f)||f.chargeRemoved||f.charge==null
            ||!kind.equals(NightmareMobEffects.ARK_RADIANCE_CHARGE)||a.getEffect(kind)!=f.charge||!chargeAvailable(f))return false;
        boolean changed=stock.getAsBoolean();f.chargeRemoved=changed&&a.getEffect(kind)==null;return changed;
    }
    public static boolean pay(LivingEntity a,double mp,int spirit,BooleanSupplier stock){
        var f=INPUT.get();if(f==null||f.a!=a)return stock.getAsBoolean();
        if(f.asked||f.lease!=null||!armed(f)||!opportunity(f)||!enough(f.a,f.row)
            ||mp!=f.row.advert||spirit!=f.row.spirit
            ||(f.row==COAT?(!f.holding||!f.enteredHold||f.tick!=0):
                (!f.entered||(f.row==RADIANCE?!f.chargeRemoved:!f.sawTarget))))return false;
        f.asked=true;var s=TensuraStorages.getExistenceFrom(a);double before=s.getMagicule(),aura=s.getAura();
        f.paid=stock.getAsBoolean()&&TensuraStorages.getExistenceFrom(a)==s
            &&Math.abs(before-s.getMagicule()-mp*.7D)<1e-6D&&s.getAura()==aura;
        return f.paid&&armed(f);
    }
    public static LivingEntity original(LivingEntity a,double range,boolean allied,Supplier<LivingEntity> stock){
        var f=INPUT.get();if(f==null||f.a!=a)return stock.get();
        if(f.row!=MARK&&f.row!=CHEST||f.lease!=null||!f.entered||f.sawTarget||!armed(f)
            ||range!=(f.row==CHEST?24D:16D)||allied)return null;
        var t=stock.get();f.sawTarget=t==f.t;return f.sawTarget?t:null;
    }
    public static LivingEntity marked(LivingEntity a,Supplier<LivingEntity> stock){
        var f=INPUT.get();var lease=a instanceof Mob m?LEASES.get(m):null;
        if(lease==null){
            if(f!=null&&f.a==a&&f.row==MARK){if(f.lease!=null||!free(f.a,f.t))throw new Declined();return null;}
            return stock.get();
        }
        if(f==null||f.a!=a||f.row!=MARK||f.lease!=lease||!leaseLive(lease))return null;
        var found=stock.get();return found==f.t?found:null;
    }
    public static void install(LivingEntity a,LivingEntity t,Runnable stock){
        var f=INPUT.get();if(f==null||f.a!=a){foreign(f,stock);return;}
        if(f.row!=MARK||f.lease!=null||t!=f.t||!f.paid||!f.sawTarget||f.put||!armed(f))throw new Declined();
        stock.run();
    }
    public static Object put(Map<?,?> map,Object k,Object value,Supplier<Object> stock){
        var f=INPUT.get();if(f==null)return stock.get();
        if(f.row!=MARK||f.lease!=null||!f.paid||!f.sawTarget||f.revoked||!staying(f))throw new Declined();
        if(map==ScopedArkTwinMaps.forward()){
            if(f.put||!free(f.a,f.t)||!k.equals(f.t.getUUID())||!(value instanceof NativeMark body)
                ||!body.aci$caster().equals(f.a.getUUID())||body.aci$until()!=f.w.getGameTime()+600L)throw new Declined();
            Object out=stock.get();if(out!=null||map.get(k)!=body)throw new Declined();
            f.put=true;f.newMark=body;return out;
        }
        if(map!=ScopedArkTwinMaps.reverse()||!f.put||f.revPut||!k.equals(f.a.getUUID())
            ||!(value instanceof UUID t)||!t.equals(f.t.getUUID())||map.get(k)!=null||ScopedArkTwinMaps.forward().get(t)!=f.newMark)throw new Declined();
        Object out=stock.get();if(out!=null||map.get(k)!=t)throw new Declined();f.revPut=true;f.newReverse=t;return out;
    }
    public static boolean detonate(Magic s,ManasSkillInstance i,LivingEntity a,float raw,int mode,BooleanSupplier stock){
        var f=INPUT.get();if(f==null||f.a!=a)return foreign(f,stock);
        if(f.row!=MARK||f.lease==null||s!=f.i.getSkill()||f.i!=i||raw!=f.row.raw||mode!=0||!f.entered
            ||f.paid||f.detonating||!armed(f)||!leaseLive(f.lease)||!opportunity(f))return false;
        f.impact=f.t.getBoundingBox().getCenter();f.detonating=true;
        return stock.getAsBoolean()&&f.hurt&&f.rem&&f.revRem;
    }
    public static Object remove(Map<?,?> map,Object key,Supplier<Object> stock){
        var f=INPUT.get();if(f==null)return stock.get();
        if(f.row!=MARK||!f.detonating||f.lease==null||f.revoked||!staying(f))throw new Declined();
        if(map==ScopedArkTwinMaps.forward()){
            if(f.rem||!owns(f.lease)||!f.t.getUUID().equals(key))throw new Declined();
            Object v=stock.get();if(v!=f.lease.body)throw new Declined();
            f.rem=true;return v;
        }
        if(map!=ScopedArkTwinMaps.reverse()||!f.rem||f.revRem||!f.a.getUUID().equals(key)||map.get(key)!=f.lease.reverse)throw new Declined();
        Object v=stock.get();if(v!=f.lease.reverse)throw new Declined();f.revRem=true;return v;
    }
    public static <T extends LivingEntity> List<T> enemies(ServerLevel w,Class<T> type,AABB box,Predicate<? super T> nativeTest,Function<Predicate<? super T>,List<T>> stock){
        var f=INPUT.get();if(f==null)return stock.apply(nativeTest);
        if(f.query||!type.equals(LivingEntity.class)||!armed(f)||w!=f.w||!loaded(w,box))throw new Declined();
        if(f.row==RADIANCE){
            if(!f.paid||f.line==null||!f.line.region.equals(box)||!beamHits(f.line,f.t))throw new Declined();
        }else if(!f.detonating||!f.rem||!f.revRem||f.impact==null||!new AABB(f.impact,f.impact).inflate(3D).equals(box))throw new Declined();
        f.query=true;return stock.apply(e->e==f.t&&nativeTest.test(e));
    }
    public static boolean smite(Magic s,ManasSkillInstance i,LivingEntity a,LivingEntity t,float raw,int mode,BooleanSupplier stock){
        var f=INPUT.get();if(f==null||f.a!=a)return foreign(f,stock);
        if(f.smite||!f.query||t!=f.t||s!=f.i.getSkill()||i!=f.i||mode!=0||raw!=f.row.raw||!armed(f))return false;
        f.expectedHit=f.row.raw*(ArkHelper.isMajin(t)?2F:1F);
        f.smite=true;return stock.getAsBoolean();
    }
    public static void iframes(LivingEntity t,int n,Runnable stock){
        var f=INPUT.get();if(f==null){stock.run();return;}
        if(t!=f.t||n!=0||!f.smite||f.iframes||!armed(f))throw new Declined();
        f.iframes=true;stock.run();
    }
    public static boolean hurt(LivingEntity t,DamageSource d,float raw,BooleanSupplier stock){
        var f=INPUT.get();if(f==null)return stock.getAsBoolean();
        if(!f.iframes||f.hurt||t!=f.t||raw!=f.expectedHit||!armed(f)||d.getEntity()!=f.a||d.getDirectEntity()!=f.a
            ||!d.is(TensuraDamageTypes.HOLY_DAMAGE)||!(d instanceof TensuraDamageSource m)
            ||m.tensura$getAbilityInstance()!=f.i||m.tensura$getAbilityMode()!=0)return false;
        f.hurt=true;return f.accepted=stock.getAsBoolean();
    }
    public static void push(LivingEntity t,double x,double y,double z,Runnable stock){
        var f=INPUT.get();if(f==null){stock.run();return;}
        if(f.row!=MARK||t!=f.t||!f.accepted||f.pushed||!t.isAlive()||!armed(f)||y!=.35D||!loaded(f.w,t.getBoundingBox().inflate(2D)))return;
        Vec3 v=t.getBoundingBox().getCenter().subtract(f.impact);
        v=v.lengthSqr()<.0001D?t.getLookAngle():v.normalize();
        if(!Double.isFinite(x)||!Double.isFinite(z)||Math.abs(x-v.x*1.1D)>1e-9||Math.abs(z-v.z*1.1D)>1e-9)return;
        f.pushed=true;stock.run();
    }
    public static void impulse(LivingEntity t,boolean mark,Runnable stock){
        var f=INPUT.get();if(f==null){stock.run();return;}
        if(f.row==MARK&&t==f.t&&mark&&f.pushed&&!f.impulse&&armed(f)){f.impulse=true;stock.run();}
    }
    public static void bless(LivingEntity a,Vec3 center,double r,Runnable stock){
        var f=INPUT.get();if(f==null||f.a!=a){foreign(f,stock);return;}
        if(f.row!=MARK||!f.rem||!f.revRem||f.blessing||!f.hurt||!staying(f)||r!=3D||!center.equals(f.impact)||!inSphere(center,a))return;
        f.blessing=true;try{stock.run();}finally{f.blessing=false;}
    }
    public static <T extends LivingEntity> List<T> friends(ServerLevel w,Class<T> type,AABB box,Predicate<? super T> nativeTest,Function<Predicate<? super T>,List<T>> stock){
        var f=INPUT.get();if(f==null)return stock.apply(nativeTest);
        if(f.w!=w||!type.equals(LivingEntity.class)||!loaded(w,box))return List.of();
        if(f.row==MARK&&f.blessing&&new AABB(f.impact,f.impact).inflate(3D).equals(box))
            return stock.apply(e->e==f.a&&nativeTest.test(e));
        if(f.row==RADIANCE&&f.cleanse&&f.line!=null&&f.line.region.equals(box))
            return stock.apply(e->false); // no admitted ally in this ordinary original-foe-only profile
        return List.of();
    }
    public static void heal(LivingEntity a,double offered,Runnable stock){
        var f=INPUT.get();if(f==null){stock.run();return;}
        if(f.row==MARK&&f.blessing&&!f.healed&&a==f.a&&staying(f)&&Double.isFinite(offered)&&offered>0D){
            f.healed=true;stock.run();
        }
    }
    public static void cleanse(LivingEntity a,Vec3 from,Vec3 end,double r,Runnable stock){
        var f=INPUT.get();if(f==null||f.a!=a){foreign(f,stock);return;}
        if(f.row!=RADIANCE||!f.paid||!staying(f)||f.cleanse||r!=1.5D||f.line==null
            ||!f.line.from.equals(from)||!f.line.end.equals(end))return;
        f.cleanse=true;try{stock.run();}finally{f.cleanse=false;}
    }
    public static void cooldown(ManasSkillInstance i,int secs,int mode,Runnable stock){
        var f=INPUT.get();if(f==null){stock.run();return;}
        if(i!=f.i||f.cd||mode!=0||secs!=f.row.cd||!staying(f)
            ||(f.row==CHEST?!f.paid||!sealLive(f.seal,false)||!sealEffects(f.seal):!f.hurt)
            ||(f.row==MARK?!f.rem||!f.revRem:!f.paid))return;
        stock.run();f.cd=i.getCoolDown(0)==secs;
    }
    private static boolean anchorSafe(Cast f,Vec3 anchor){
        if(anchor==null||!Double.isFinite(anchor.x)||!Double.isFinite(anchor.y)||!Double.isFinite(anchor.z)
            ||f.t.position().distanceToSqr(anchor)>4D)return false;
        var here=f.t.getBoundingBox().move(anchor.subtract(f.t.position()));
        return loaded(f.w,here.inflate(2D))&&!f.w.getBlockCollisions(f.t,here).iterator().hasNext()
            &&f.w.getEntities(f.t,here,e->e!=f.a&&e.isAlive()&&e.isPickable()).isEmpty();
    }
    private static boolean sealLive(SealLease l,boolean removed){
        if(l==null||l.revoked||l.frame.revoked)return false;
        var f=l.frame;var row=l.nativeRow;long age=f.w.getGameTime()-row.aci$sealStart();
        return age>=0&&age<=80&&row.aci$sealUntil()==row.aci$sealStart()+80L
            &&row.aci$sealMode()==0&&row.aci$sealInstance()==f.i&&row.aci$sealCaster().equals(f.a.getUUID())
            &&live(CHEST,f.a,f.t,f.i,f.trisk)&&anchorSafe(f,row.aci$sealAnchor())
            &&SEALS.get(row)==l&&(removed?l.removed:ScopedArkTwinMaps.seals().get(f.t.getUUID())==row);
    }
    private static boolean sealEffects(SealLease l){
        var t=l.frame.t;
        return l.paralysis!=null&&l.silence!=null&&t.getEffect(paralysis())==l.paralysis&&t.getEffect(silence())==l.silence
            &&ScopedNightmareHybridStatus.ownsCarrier(l.paralysis)&&ScopedNightmareHybridStatus.ownsCarrier(l.silence);
    }
    private static void retireSeal(SealLease l){
        if(l==null)return;
        l.revoked=true;
        ScopedArkTwinMaps.seals().remove(l.frame.t.getUUID(),l.nativeRow);
        SEALS.remove(l.nativeRow,l);
        ScopedNightmareHybridStatus.revoke(l);
    }
    public static void chestSeal(Magic spell,ManasSkillInstance i,LivingEntity a,LivingEntity t,int mode,Runnable stock){
        var f=INPUT.get();if(f==null||f.a!=a){foreign(f,stock);return;}
        if(f.row!=CHEST||spell!=i.getSkill()||i!=f.i||f.t!=t||mode!=0||!f.paid||!f.sawTarget
            ||!f.entered||f.seal!=null||!armed(f))throw new Declined();
        stock.run();
        if(f.seal==null||!sealLive(f.seal,false)||!sealEffects(f.seal))throw new Declined();
    }
    public static Object chestRow(Map<?,?> map,Object key,Object value,Supplier<Object> stock){
        var f=INPUT.get();if(f==null)return stock.get();
        if(f.row!=CHEST||!f.entered||!f.paid||f.seal!=null||!armed(f)||map!=ScopedArkTwinMaps.seals()||map.get(key)!=null
            ||!f.t.getUUID().equals(key)||!(value instanceof NativeSeal row)||row.aci$sealInstance()!=f.i
            ||row.aci$sealMode()!=0||!row.aci$sealCaster().equals(f.a.getUUID())||!row.aci$sealAnchor().equals(f.t.position())
            ||row.aci$sealStart()!=f.w.getGameTime()||row.aci$sealUntil()!=f.w.getGameTime()+80L)throw new Declined();
        Object prior=stock.get();
        if(prior!=null||map.get(key)!=row)throw new Declined();
        var l=new SealLease(f,row);f.seal=l;SEALS.put(row,l);return prior;
    }
    public static boolean chestStatus(LivingEntity t,MobEffectInstance incoming,BooleanSupplier stock){
        var f=INPUT.get();if(f==null)return stock.getAsBoolean();
        var l=f.seal;
        if(f.row!=CHEST||f.t!=t||!sealLive(l,false)||!(incoming.is(paralysis())||incoming.is(silence())))throw new Declined();
        boolean isParalysis=incoming.is(paralysis());
        if((isParalysis?l.paralysis:l.silence)!=null||!ScopedNightmareHybridStatus.arkSeal(l,t,incoming,()->sealLive(l,false),stock)
            ||t.getEffect(incoming.getEffect())!=incoming||!ScopedNightmareHybridStatus.ownsCarrier(incoming))throw new Declined();
        if(isParalysis)l.paralysis=incoming;else l.silence=incoming;
        return true;
    }
    public static void tickSeals(net.minecraft.server.MinecraftServer server,Runnable stock){
        if(SEALS.isEmpty()){stock.run();return;}
        if(SEAL_PASS.get()!=null)return;
        for(var l:List.copyOf(SEALS.values()))if(l.frame.w.getServer()==server&&(!l.committed||!sealLive(l,false)||!sealEffects(l)))retireSeal(l);
        SEAL_PASS.set(Boolean.TRUE);
        try{stock.run();}finally{
            SEAL_TICK.remove();SEAL_PASS.remove();
            for(var l:List.copyOf(SEALS.values()))if(l.frame.w.getServer()==server
                &&(l.removed||!sealLive(l,false)||!sealEffects(l)))retireSeal(l);
        }
    }
    public static Object selectSeal(Map.Entry<?,?> entry,Supplier<Object> stock){
        Object value=stock.get();
        if(SEAL_PASS.get()==null)return value;
        var l=value instanceof NativeSeal row?SEALS.get(row):null;
        if(l==null)SEAL_TICK.remove();else{
            if(!l.frame.t.getUUID().equals(entry.getKey()))throw new IllegalStateException("Ark seal record mismatch");
            l.drained=false;l.restored=false;SEAL_TICK.set(l);
        }
        return value;
    }
    public static LivingEntity sealFind(UUID id,boolean caster,Supplier<LivingEntity> stock){
        var l=SEAL_TICK.get();if(l==null)return stock.get();
        var expected=caster?l.frame.a:l.frame.t;
        if(!id.equals(expected.getUUID())||!l.committed||!sealLive(l,false)||!sealEffects(l))return null;
        var result=stock.get();return result==expected?result:null;
    }
    public static void sealMotion(LivingEntity t,Vec3 anchor,Runnable stock){
        var l=SEAL_TICK.get();if(l==null){stock.run();return;}
        if(t==l.frame.t&&anchor.equals(l.nativeRow.aci$sealAnchor())&&sealLive(l,false)&&sealEffects(l))stock.run();
    }
    public static void sealKinetics(LivingEntity t,boolean nativeShape,Runnable stock){
        var l=SEAL_TICK.get();
        if(l==null||t==l.frame.t&&nativeShape&&sealLive(l,false)&&sealEffects(l))stock.run();
    }
    public static void sealTeleport(LivingEntity t,double x,double y,double z,Runnable stock){
        var l=SEAL_TICK.get();if(l==null){stock.run();return;}
        if(t==l.frame.t&&new Vec3(x,y,z).equals(l.nativeRow.aci$sealAnchor())&&sealLive(l,false)&&sealEffects(l))stock.run();
    }
    private static boolean due(SealLease l){
        long age=l.frame.w.getGameTime()-l.nativeRow.aci$sealStart();return age>=20&&age<=80&&age%20L==0L;
    }
    public static void sealDrain(LivingEntity t,double ratio,Runnable stock){
        var l=SEAL_TICK.get();if(l==null){stock.run();return;}
        if(t==l.frame.t&&ratio==.1D&&!l.drained&&due(l)&&sealLive(l,false)&&sealEffects(l)&&sealResource(t)){
            l.drained=true;stock.run();
        }
    }
    public static void sealRestore(LivingEntity a,Runnable stock){
        var l=SEAL_TICK.get();if(l==null){stock.run();return;}
        if(a==l.frame.a&&l.drained&&due(l)&&sealLive(l,false)&&sealEffects(l))stock.run();
    }
    public static <T extends LivingEntity> List<T> sealAllies(ServerLevel w,Class<T> type,AABB box,
            Predicate<? super T> p,Function<Predicate<? super T>,List<T>> stock){
        var l=SEAL_TICK.get();if(l==null)return stock.apply(p);
        if(w!=l.frame.w||!type.equals(LivingEntity.class)||!box.equals(l.frame.a.getBoundingBox().inflate(8D))
            ||!loaded(w,box)||!l.drained||!sealLive(l,false)||!sealEffects(l))return List.of();
        return stock.apply(e->e==l.frame.a&&p.test(e));
    }
    public static void sealSpirit(LivingEntity a,double ratio,Runnable stock){
        var l=SEAL_TICK.get();if(l==null){stock.run();return;}
        if(a==l.frame.a&&l.drained&&!l.restored&&ratio==.03D&&sealLive(l,false)&&sealEffects(l)
            &&a.getAttribute(TensuraAttributes.MAX_SPIRITUAL_HEALTH)!=null){
            l.restored=true;stock.run();
        }
    }
    public static void sealDetach(Runnable stock){
        var l=SEAL_TICK.get();if(l==null){stock.run();return;}
        if(ScopedArkTwinMaps.seals().get(l.frame.t.getUUID())==l.nativeRow){
            stock.run();l.removed=ScopedArkTwinMaps.seals().get(l.frame.t.getUUID())==null;
        }
    }
    public static boolean unseal(LivingEntity t,Holder<MobEffect> kind,BooleanSupplier stock){
        var l=SEAL_TICK.get();if(l==null)return stock.getAsBoolean();
        var expected=kind.equals(paralysis())?l.paralysis:kind.equals(silence())?l.silence:null;
        return t==l.frame.t&&expected!=null&&t.getEffect(kind)==expected&&ScopedNightmareHybridStatus.ownsCarrier(expected)
            &&sealLive(l,true)&&l.frame.w.getGameTime()==l.nativeRow.aci$sealUntil()&&stock.getAsBoolean();
    }
    public static boolean sealHit(Magic m,ManasSkillInstance i,LivingEntity a,LivingEntity t,float raw,int mode,BooleanSupplier stock){
        var l=SEAL_TICK.get();if(l==null)return stock.getAsBoolean();
        var f=l.frame;if(m!=f.i.getSkill()||i!=f.i||a!=f.a||t!=f.t||raw!=400F||mode!=0||l.finalHit
            ||!sealLive(l,true)||f.w.getGameTime()!=l.nativeRow.aci$sealUntil())return false;
        l.finalHit=true;
        boolean accepted=stock.getAsBoolean();
        if(l.iframes)Combat.directOutcome(f.a,f.t,CHEST.id,accepted);
        return accepted;
    }
    public static void sealIFrames(LivingEntity t,int ticks,Runnable stock){
        var l=SEAL_TICK.get();if(l==null){stock.run();return;}
        if(l.finalHit&&!l.iframes&&t==l.frame.t&&ticks==0&&sealLive(l,true)){l.iframes=true;stock.run();}
    }
    public static boolean sealHurt(LivingEntity t,DamageSource d,float raw,BooleanSupplier stock){
        var l=SEAL_TICK.get();if(l==null)return stock.getAsBoolean();
        var f=l.frame;
        if(!l.iframes||t!=f.t||!sealLive(l,true)||raw!=(ArkHelper.isMajin(t)?800F:400F)
            ||d.getEntity()!=f.a||d.getDirectEntity()!=f.a||!d.is(TensuraDamageTypes.HOLY_DAMAGE)
            ||!(d instanceof TensuraDamageSource m)||m.tensura$getAbilityInstance()!=f.i||m.tensura$getAbilityMode()!=0)return false;
        SEAL_TICK.remove();try{return stock.getAsBoolean();}finally{SEAL_TICK.set(l);}
    }
    public static boolean coatStatus(LivingEntity a,MobEffectInstance effect,BooleanSupplier stock){
        var f=INPUT.get();if(f==null||f.a!=a)return stock.getAsBoolean();
        if(f.row!=COAT||!f.holding||!f.enteredHold||!f.paid||!armed(f)||!effect.is(NightmareMobEffects.ARK_SAINTS_COAT))return false;
        boolean placed=ScopedNightmareHybridStatus.plainRefresh(f,a,effect,6,0,()->coatLive(f),stock);
        var current=a.getEffect(effect.getEffect());
        if(current!=null&&ScopedNightmareHybridStatus.ownsCarrier(current))f.coat=current;
        return placed;
    }
    private static boolean coatLive(Cast f){
        return !f.revoked&&f.paid&&f.row==COAT&&CHARGES.get(f.a)==f&&live(COAT,f.a,f.t,f.i,f.trisk)
            &&coatThreat(f.a,f.t)&&f.w.getGameTime()-f.begun<=24L;
    }
    public static void coatShare(LivingEntity a,int ticks,Runnable stock){
        var f=INPUT.get();if(f==null||f.a!=a){foreign(f,stock);return;}
        if(f.row!=COAT||!f.holding||f.tick!=ticks||!armed(f))return;
        // The only admitted second participant is the hostile original, never a buff recipient.
        if(ticks%10!=0||ObjectSelectionHelper.getTargetingEntity(a,16D,false)==f.t&&!TriskelionGrace.ally(a,f.t))
            stock.run();
    }
    public static boolean coatRemove(LivingEntity a,Holder<MobEffect> kind,BooleanSupplier stock){
        var f=INPUT.get();
        if(f==null||f.a!=a)return stock.getAsBoolean();
        if(f.row!=COAT||!f.releasing||!f.entered||!f.paid||!kind.equals(NightmareMobEffects.ARK_SAINTS_COAT)
            ||f.coat==null||a.getEffect(kind)!=f.coat||!ScopedNightmareHybridStatus.ownsCarrier(f.coat))return false;
        f.chargeRemoved=stock.getAsBoolean();return f.chargeRemoved;
    }
    public static boolean coatHit(LivingEntity wearer,Holder<MobEffect> kind,LivingIncomingDamageEvent e,BooleanSupplier stock){
        if(!kind.equals(NightmareMobEffects.ARK_SAINTS_COAT))return stock.getAsBoolean();
        var effect=wearer.getEffect(kind);if(effect==null||!ScopedNightmareHybridStatus.ownsCarrier(effect))return stock.getAsBoolean();
        var f=wearer instanceof Mob a?CHARGES.get(a):null;
        // Do not reinterpret another scoped lane's generic carrier.
        if(f==null||f.row!=COAT||f.coat!=effect||!coatLive(f)||e.getEntity()!=wearer||e.isCanceled()
            ||!Float.isFinite(e.getAmount())||e.getAmount()<=0F||e.getSource().getEntity()!=f.t||e.getSource().getDirectEntity()!=f.t
            ||!e.getSource().is(net.minecraft.world.damagesource.DamageTypes.MOB_ATTACK)||ArkHelper.isMajin(f.t))return false;
        return stock.getAsBoolean();
    }
    static void finish(Mob a,ManasSkillInstance i){
        var f=CHARGES.get(a);if(f!=null&&f.i==i){if(f.seal==null||!f.seal.committed)f.revoked=true;CHARGES.remove(a,f);ScopedNightmareHybridStatus.revoke(f);}
    }
    private static void forget(Lease l){
        if(l==null)return;
        var fw=ScopedArkTwinMaps.forward();var rev=ScopedArkTwinMaps.reverse();UUID a=l.a.getUUID(),t=l.t.getUUID();
        var current=fw.get(t);
        if(current==l.body)fw.remove(t,l.body);
        if(l.reverse!=null&&rev.get(a)==l.reverse&&(current==null||current==l.body
            ||current instanceof NativeMark m&&!m.aci$caster().equals(a)))rev.remove(a,l.reverse);
        LEASES.remove(l.a,l);
    }
    private static boolean targetChanged(Mob a,Mob t,LivingEntity from,LivingEntity to){return from==a&&to!=t||from==t&&to!=a;}
    static void changed(LivingChangeTargetEvent e){
        if(e.isCanceled()||!(e.getEntity().level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        var f=INPUT.get();if(f!=null&&targetChanged(f.a,f.t,e.getEntity(),e.getNewAboutToBeSetTarget()))f.revoked=true;
        for(var c:List.copyOf(CHARGES.values()))if(c!=f&&c.w==w&&targetChanged(c.a,c.t,e.getEntity(),e.getNewAboutToBeSetTarget()))finish(c.a,c.i);
        for(var l:List.copyOf(LEASES.values()))if((f==null||l!=f.lease)&&l.w==w&&targetChanged(l.a,l.t,e.getEntity(),e.getNewAboutToBeSetTarget()))forget(l);
        for(var l:List.copyOf(SEALS.values()))if(l.frame.w==w&&targetChanged(l.frame.a,l.frame.t,e.getEntity(),e.getNewAboutToBeSetTarget())){
            if(SEAL_PASS.get()!=null)l.revoked=true;else retireSeal(l);
        }
    }
    static void leave(EntityLeaveLevelEvent e){
        if(!(e.getLevel() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        var f=INPUT.get();if(f!=null&&(e.getEntity()==f.a||e.getEntity()==f.t))f.revoked=true;
        for(var c:List.copyOf(CHARGES.values()))if(c!=f&&c.w==w&&(e.getEntity()==c.a||e.getEntity()==c.t))finish(c.a,c.i);
        for(var l:List.copyOf(LEASES.values()))if((f==null||l!=f.lease)&&l.w==w&&(e.getEntity()==l.a||e.getEntity()==l.t))forget(l);
        for(var l:List.copyOf(SEALS.values()))if(l.frame.w==w&&(e.getEntity()==l.frame.a||e.getEntity()==l.frame.t)){
            if(SEAL_PASS.get()!=null)l.revoked=true;else retireSeal(l);
        }
    }
    static void tick(ServerTickEvent.Post e){
        for(var f:List.copyOf(CHARGES.values()))if(f.w.getServer()==e.getServer()
            &&(f.revoked||f.w.getGameTime()>f.begun+f.duration()+4||!live(f.row,f.a,f.t,f.i,f.trisk)))finish(f.a,f.i);
        for(var l:List.copyOf(LEASES.values()))if(l.w.getServer()==e.getServer()&&!leaseLive(l))forget(l);
    }
    static void stopped(ServerStoppedEvent e){
        for(var f:List.copyOf(CHARGES.values()))if(f.w.getServer()==e.getServer())finish(f.a,f.i);
        for(var l:List.copyOf(LEASES.values()))if(l.w.getServer()==e.getServer())forget(l);
        for(var l:List.copyOf(SEALS.values()))if(l.frame.w.getServer()==e.getServer())retireSeal(l);
    }
}
