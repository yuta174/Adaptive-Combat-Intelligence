package dev.tensura.aci;

import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.ability.magic.Element;
import io.github.manasmods.tensura.ability.battlewill.projectile.OgreFlameArt;
import io.github.manasmods.tensura.config.ability.BattlewillConfig;
import io.github.manasmods.tensura.util.EnergyHelper;
import io.github.manasmods.tensura.ability.magic.Magic;
import io.github.manasmods.tensura.ability.magic.spiritual.SpiritualMagic;
import io.github.manasmods.tensura.config.ability.magic.AspectualMagicConfig;
import io.github.manasmods.tensura.config.ability.magic.SpiritualMagicConfig;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.damage.TensuraDamageTypes;
import io.github.manasmods.tensura.entity.TensuraProjectile;
import io.github.manasmods.tensura.entity.magic.MagicCircle;
import io.github.manasmods.tensura.entity.magic.barrier.*;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.entity.variant.MagicCircleVariant;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.ObjectSelectionHelper;
import io.github.manasmods.tensura.world.TensuraGameRules;
import java.util.*;
import java.util.function.*;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.ClipContext;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** One shared native aimed flame-jail lease: exact condensed release or exact first spiritual held body. */
public enum ScopedFlameJails implements AciApi.Adapter {
    STORM("fire_storm","io.github.manasmods.tensura.ability.magic.aspectual.fire.FireStormMagic",1,2,100,120,100,300,FireJailEntity.class),
    FLARE("flare_circle","io.github.manasmods.tensura.ability.magic.spiritual.fire.FlareCircleMagic",0,1,60,50,80,0,FlareCircleEntity.class),
    OGRE("ogre_flame","io.github.manasmods.tensura.ability.battlewill.projectile.OgreFlameArt",0,1,100,50,50,0,FlareCircleEntity.class);
    public static final String STORM_SKILL="io.github.manasmods.tensura.ability.magic.aspectual.fire.FireStormMagic";
    public static final String FLARE_SKILL="io.github.manasmods.tensura.ability.magic.spiritual.fire.FlareCircleMagic";
    public static final String OGRE_SKILL="io.github.manasmods.tensura.ability.battlewill.projectile.OgreFlameArt";
    public interface InputHook {}
    private double feeMP(){return this==OGRE?0D:MP;}
    private double feeAP(){return this==OGRE?200D:0D;}
    private int finishAt(){return this==OGRE?101:cast;}
    public interface BodyHook {}
    private static final String CIRCLE="MagicCircleID", BODY="BarrierID";
    private static final double MP=10_000D,RAY=20D,RANGE=17D;
    private final ResourceLocation id;private final String className;
    private final int mode,modes,cast,life;
    private final float primary,secondary;
    private final Class<? extends BarrierEntity> body;
    ScopedFlameJails(String path,String name,int mode,int modes,int cast,int life,float p,float s,Class<? extends BarrierEntity> body){
        id=ResourceLocation.fromNamespaceAndPath("tensura",path);className=name;this.mode=mode;this.modes=modes;
        this.cast=cast;this.life=life;primary=p;secondary=s;this.body=body;
    }
    private static final class Run {
        final ScopedFlameJails r;final Mob a,t;final ManasSkillInstance i;final int key;final ServerLevel w;
        final long start;
        Vec3 point,ogreRayPoint;
        MagicCircle cue;
        BarrierEntity body;
        long lastBurnUntil=-1;
        int tick=-1,nativeLife;
        boolean ogreGrew;
        boolean input,held,dispatch,release,releaseEntered,attempted,paid,armed,revoked,ended;
        Run(ScopedFlameJails r,Mob a,Mob t,ManasSkillInstance i,int k){this.r=r;this.a=a;this.t=t;this.i=i;key=k;w=(ServerLevel)a.level();start=w.getGameTime();nativeLife=r.life;}
    }
    private static final ThreadLocal<Run> INPUT=new ThreadLocal<>(), IMPACT=new ThreadLocal<>();
    private static final Map<Mob,Run> PENDING=new IdentityHashMap<>(), FIELDS=new IdentityHashMap<>();
    private static final Map<Entity,Run> MARKS=new IdentityHashMap<>();
    private static final Set<Entity> TOMBSTONES=Collections.synchronizedSet(Collections.newSetFromMap(new WeakHashMap<>()));
    private static final Set<Run> BURN_RESIDUE=Collections.newSetFromMap(new IdentityHashMap<>());
    private static final Map<Mob,Long> NEXT=new WeakHashMap<>();
    private static final class Declined extends RuntimeException {Declined(){super(null,null,false,false);}}
    static ScopedFlameJails adapter(ManasSkillInstance i){
        if(i==null||!(i.getSkill() instanceof InputHook)||!Settings.enabled||!Settings.verifiedDefaults
            ||Settings.legacyNativeAdapters||!OfflinePackProjectileProfile.matches()||!VerifiedLanes.pinnedCore()||!StockCastOwnership.pinnedPair())return null;
        for(var r:values())if((r==OGRE?Settings.scopedOgreFlame:Settings.scopedFlameJails)&&r.id.equals(i.getSkillId())&&r.className.equals(i.getSkill().getClass().getName())&&i.getModes()==r.modes)return r;
        return null;
    }
    private boolean shape(Mob a,ManasSkillInstance i,boolean before){
        if(this==OGRE){
            var b=ConfigRegistry.getConfig(BattlewillConfig.class);
            var c=b==null?null:b.OgreFlame;
            return i.getSkill() instanceof OgreFlameArt art&&c!=null&&c.auraCost==200D&&c.castTime==100&&c.maxTime==100
                &&c.maxDistance==15D&&c.flameDamage==50f&&c.flameRadius==4f
                &&art.getAuraCost(a,i,mode)==feeAP()&&art.getMagiculeCost(a,i,mode)==feeMP();
        }
        if(!(i.getSkill() instanceof Magic m)||m.getDefaultCastTime()!=cast||m.getMagiculeCost(a,i,mode)!=MP||m.getAuraCost(a,i,mode)!=0
            ||before&&(m.getCastingTime(i,a)!=cast||m.isCastingBlocked(i,a)))return false;
        if(this==STORM){
            var c=ConfigRegistry.getConfig(AspectualMagicConfig.class).FireStorm;
            return c!=null&&c.castTime==100&&c.range==RAY&&c.condensedSize==5&&c.condensedInterval==20
                &&c.condensedDuration==40&&c.fireCondensedDamage==100f&&c.magicCondensedDamage==300f&&c.magiculeCost==MP;
        }
        var c=ConfigRegistry.getConfig(SpiritualMagicConfig.class).FlareCircle;
        var spirit=TensuraStorages.getSpiritFrom(a);
        return m instanceof SpiritualMagic spell&&spell.getElemental()==Element.FLAME&&spell.getLevel()==SpiritualMagic.SpiritLevel.GREATER
            &&spirit!=null&&spirit.getSpiritLevelId(Element.FLAME)>=SpiritualMagic.SpiritLevel.GREATER.getId()
            &&c!=null&&c.castTime==60&&c.castTimeMastered==60&&c.range==RAY&&c.magiculeCost==MP&&c.flareDamage==80f
            &&c.flareHeight==7f&&c.flareRadius==5f&&c.flareDuration==100&&c.flareDurationMastered==200;
    }
    private static boolean area(ServerLevel w,AABB b){return w.getWorldBorder().isWithinBounds(b)&&w.hasChunksAt(
        BlockPos.containing(b.minX,b.minY,b.minZ),BlockPos.containing(b.maxX,b.maxY,b.maxZ));}
    private static boolean hostile(ScopedFlameJails r,Mob a,Mob t,ManasSkillInstance i,boolean before){
        if(r==null||t==null||adapter(i)!=r||a.getClass()!=GoblinEntity.class||t.getClass()!=Zombie.class
            ||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t
            ||t.level()!=w||a.getTarget()!=t||t.getTarget()!=a||r==OGRE&&w.getDifficulty()==net.minecraft.world.Difficulty.HARD||TensuraGameRules.canSkillGrief(w)||w.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)
            ||!a.isAlive()||!t.isAlive()||a.isBaby()||t.isBaby()||a.isNoAi()||t.isNoAi()||!t.isPickable()||t.isInvulnerable()
            ||a.isPassenger()||a.isVehicle()||t.isPassenger()||t.isVehicle()||a.isInLiquid()||t.isInLiquid()||a.isSleeping()
            ||a.isShiftKeyDown()||a.isUsingItem()||a.distanceToSqr(t)>Math.pow(r==OGRE?12D:RANGE,2)||!a.hasLineOfSight(t)
            ||w.getNearestPlayer(a,64)!=null||w.getNearestPlayer(t,64)!=null||!Combat.eligibleBaseDelayedAttack(a,t)
            ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)||!NativeOwnership.singleOwnerLane(a,t,null)
            ||StockCastOwnership.blocksAci(a)||NativeOrigins.changing(a)||NativeOrigins.changing(t)||SerpentLance.summoned(a)||SerpentLance.summoned(t)
            ||i.shouldRemove()||i.isTemporarySkill()||i.isSubInstance()||i.isToggled()||!Double.isFinite(i.getMastery())||i.getMastery()<0
            ||i.isMastered(a)||!i.canInteractSkill(a)||!r.shape(a,i,before))return false;
        var storage=SkillAPI.getSkillsFrom(a);
        return storage!=null&&storage.getSkill(i.getSkillId()).orElse(null)==i
            &&area(w,new AABB(a.getEyePosition(),t.getEyePosition()).inflate(12));
    }
    private static boolean budget(Mob a,ScopedFlameJails r){
        var e=TensuraStorages.getExistenceFrom(a);
        if(r==OGRE){
            double cap=EnergyHelper.getMaxAura(a);
            return e!=null&&Double.isFinite(cap)&&cap>0&&Double.isFinite(e.getAura())&&Double.isFinite(e.getMagicule())
                &&e.getAura()>=200D+Math.max(1,cap*.1D);
        }
        if(e==null||!a.getAttributes().hasAttribute(TensuraAttributes.MAX_MAGICULE))return false;
        double max=a.getAttributeValue(TensuraAttributes.MAX_MAGICULE);
        return Double.isFinite(max)&&max>0&&Double.isFinite(e.getMagicule())&&Double.isFinite(e.getAura())
            &&e.getMagicule()>=MP+Math.max(1D,max*.1);
    }
    private static boolean spare(ManasSkillInstance i){var n=i.getTag();return n==null||n.getInt(CIRCLE)==0&&n.getInt(BODY)==0;}
    private static Vec3 ogrePoint(Mob a,Mob t){
        if(!(a.level() instanceof ServerLevel w)||!t.onGround()||!a.onGround()
            ||a.distanceToSqr(t)<9||a.distanceToSqr(t)>144)return null;
        var base=BlockPos.containing(t.position().add(0,-.2,0));
        var expected=Vec3.atLowerCornerOf(base);
        if(expected.y-9<w.getMinBuildHeight()||expected.y+9>=w.getMaxBuildHeight()||!area(w,new AABB(a.getEyePosition(),expected).inflate(2))||!area(w,new AABB(expected,expected).inflate(7,9,7))
            ||!w.getBlockState(base).isFaceSturdy(w,base,Direction.UP))return null;
        var hit=ObjectSelectionHelper.getPlayerPOVHitResult(w,a,ClipContext.Fluid.NONE,15D);
        return hit.getType()==HitResult.Type.BLOCK&&base.equals(hit.getBlockPos())?expected:null;
    }
    private static void targetOgreFloor(Mob a,Mob t){
        var base=BlockPos.containing(t.position().add(0,-.2,0));
        a.lookAt(Anchor.EYES,Vec3.atBottomCenterOf(base).add(0,.96,0));a.setYHeadRot(a.getYRot());
    }
    private static boolean selectedRay(Mob a,Mob t){
        if(!(a.level() instanceof ServerLevel w))return false;
        var from=a.getEyePosition();return area(w,new AABB(from,from.add(a.getViewVector(1f).scale(RAY))).inflate(2))
            &&ObjectSelectionHelper.getTargetingEntity(a,RAY,false,true)==t;
    }
    private static boolean slot(Run f){var l=TensuraStorages.getAbilityFrom(f.a);return l!=null&&l.isAbilityInActivePreset(f.key,f.i.getSkill(),f.r.mode);}
    private static boolean anchored(Run f){
        var n=f.i.getTag();
        if(f.r==OGRE)return f.point!=null&&(!f.paid||f.t.position().distanceToSqr(f.point)<=12D)
            &&area(f.w,new AABB(f.point,f.point).inflate(7,9,7));
        return f.point!=null&&n!=null&&n.contains("circleX")&&n.contains("circleY")&&n.contains("circleZ")
            &&f.point.equals(new Vec3(n.getDouble("circleX"),n.getDouble("circleY"),n.getDouble("circleZ")))
            &&f.t.position().distanceToSqr(f.point)<=9D;
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        var r=adapter(i);if(r==null||!(a.getTarget() instanceof Mob t)||!hostile(r,a,t,i,true)||!budget(a,r))return false;
        var f=PENDING.get(a);
        return f!=null?f.i==i&&f.t==t&&!f.revoked&&anchored(f)
            :!FIELDS.containsKey(a)&&spare(i)&&!t.isOnFire()&&!t.fireImmune()&&a.level().getGameTime()>=NEXT.getOrDefault(a,0L)
                &&!i.onCoolDown(r.mode)&&i.canActivateSkill(a,r.mode);
    }
    @Override public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    @Override public int mode(){return mode;}
    @Override public double range(Mob a,ManasSkillInstance i){return this==OGRE?12D:RANGE;}
    @Override public int castTicks(Mob a,ManasSkillInstance i){return cast;}
    @Override public double priority(){return 69;}
    @Override public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    @Override public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return t==a.getTarget()&&candidate(a,i);}
    static boolean aim(Mob a,LivingEntity t,ManasSkillInstance i){
        if(!(t instanceof Mob foe)||!candidate(a,i)||a.getTarget()!=t)return false;
        if(adapter(i)==OGRE){
            targetOgreFloor(a,foe);return ogrePoint(a,foe)!=null;
        }
        a.lookAt(Anchor.EYES,t.getEyePosition());a.setYHeadRot(a.getYRot());
        var f=PENDING.get(a);return f==null?selectedRay(a,foe):f.t==t&&anchored(f);
    }
    static boolean press(Mob a,LivingEntity t,ManasSkillInstance i,int key,BooleanSupplier original){
        if(INPUT.get()!=null||PENDING.containsKey(a)||!(t instanceof Mob foe)||!aim(a,t,i))return false;
        var f=new Run(adapter(i),a,foe,i,key);if(!slot(f))return false;
        if(f.r==OGRE){f.point=ogrePoint(a,foe);if(f.point==null)return false;}
        NEXT.put(a,f.start+60);INPUT.set(f);
        try{
            if(!original.getAsBoolean()||!f.input||!anchored(f)||!spare(i)||f.revoked)return false;
            PENDING.put(a,f);return true;
        }catch(Declined|Combat.InputDeclined refused){return false;}
        finally{INPUT.remove();}
    }
    static boolean hold(Mob a,LivingEntity t,ManasSkillInstance i,int key,int tick,BooleanSupplier nativeHeld,Runnable nativeRelease){
        var f=PENDING.get(a);
        if(f==null||INPUT.get()!=null||f.i!=i||f.t!=t||key!=f.key||tick!=f.tick+1||tick<0||tick>f.r.finishAt()
            ||f.revoked||!slot(f)||!anchored(f)||!hostile(f.r,a,f.t,i,true)||!f.paid&&!budget(a,f.r)
            ||!i.canActivateSkill(a,f.r.mode)||i.onCoolDown(f.r.mode)){
            if(f!=null)close(f,false);return false;
        }
        if(f.r==OGRE&&tick>=f.r.cast){
            targetOgreFloor(a,f.t);
            var base=ogrePoint(a,f.t);
            if(base==null||f.armed&&base.distanceToSqr(f.point)>4D){close(f,false);return false;}
            f.ogreRayPoint=base;
            if(!f.armed)f.point=base;
        }
        f.tick=tick;f.held=false;INPUT.set(f);
        boolean keep=false;
        try{
            if(tick<f.r.cast){keep=nativeHeld.getAsBoolean()&&f.held&&!f.revoked&&!f.paid&&f.body==null;return keep;}
            if(f.r==OGRE){
                if(!nativeHeld.getAsBoolean()||!f.held||!f.paid||!bodyCurrent(f)||tick==f.r.finishAt()&&!f.ogreGrew){close(f,false);return false;}
                if(tick==f.r.cast){
                    f.armed=true;FIELDS.put(a,f);NEXT.put(a,f.w.getGameTime()+f.r.life+55);
                    keep=true;return true;
                }
            }
            if(f.r==FLARE&&(!nativeHeld.getAsBoolean()||!f.held||!f.paid||!bodyCurrent(f)))return false;
            f.release=true;nativeRelease.run();
            if(f.releaseEntered&&f.paid&&!f.revoked&&bodyCurrent(f)&&hostile(f.r,a,f.t,i,false)){
                f.armed=true;FIELDS.put(a,f);NEXT.put(a,f.w.getGameTime()+f.r.life+55);
            }
            return false;
        }catch(Declined|Combat.InputDeclined refused){return false;}
        finally{
            INPUT.remove();
            if(!keep){PENDING.remove(a,f);if(!f.armed)close(f,false);}
        }
    }
    private static Run frame(LivingEntity a,ManasSkillInstance i){var f=INPUT.get();return f!=null&&f.a==a&&f.i==i?f:null;}
    private static void external(LivingEntity a){
        if(!(a instanceof Mob m)||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        var in=INPUT.get();if(in!=null&&in.a==a){in.revoked=true;return;}
        var f=PENDING.get(m);if(f==null)f=FIELDS.get(m);if(f!=null)close(f,false);
    }
    public static boolean nativePress(LivingEntity a,ManasSkillInstance i,int k,int mode){
        var f=frame(a,i);if(f==null){external(a);return true;}
        if(f.tick!=-1||f.input||f.key!=k||f.r.mode!=mode||!slot(f))return false;
        f.input=true;return true;
    }
    public static boolean ogrePressScoped(LivingEntity a){
        var f=INPUT.get();return f!=null&&a==f.a&&f.r==OGRE&&f.tick<0;
    }
    public static void ogrePress(LivingEntity a,ManasSkillInstance i,int key,int mode,Runnable stock){
        var f=frame(a,i);
        if(f==null||f.r!=OGRE||!nativePress(a,i,key,mode)||!anchored(f)||!spare(i))throw new Declined();
        stock.run();
    }
    public static BlockHitResult ogreGround(LivingEntity a,ManasSkillInstance i,BlockHitResult nativeHit){
        var f=frame(a,i);if(f==null)return nativeHit;
        if(f.r!=OGRE||!f.held||f.tick<f.r.cast||f.tick>f.r.finishAt()||!slot(f)||!anchored(f)
            ||nativeHit.getType()!=HitResult.Type.BLOCK||f.ogreRayPoint==null||!same(f.ogreRayPoint,Vec3.atLowerCornerOf(nativeHit.getBlockPos())))throw new Declined();
        return nativeHit;
    }
    public static boolean nativeHold(LivingEntity a,ManasSkillInstance i,int tick,int mode){
        var f=frame(a,i);if(f==null){external(a);return true;}
        if(f.tick!=tick||f.held||f.release||f.r.mode!=mode||f.revoked||!slot(f)||!anchored(f))return false;
        f.held=true;return true;
    }
    public static boolean scopedRelease(LivingEntity a){var f=INPUT.get();return f!=null&&f.a==a&&f.release;}
    public static void dispatch(LivingEntity a,ManasSkillInstance i,int time,int key,int mode,Runnable original){
        var f=frame(a,i);
        if(f==null||!f.release||f.dispatch||f.releaseEntered||f.key!=key||f.r.mode!=mode||time!=f.r.finishAt()
            ||f.tick!=f.r.finishAt()||f.revoked||!slot(f)||!anchored(f)||!hostile(f.r,f.a,f.t,f.i,true))throw new Declined();
        f.dispatch=true;
        try{
            if(f.r!=STORM){if(!bodyCurrent(f)||!f.paid)throw new Declined();f.releaseEntered=true;}
            original.run();
        }finally{f.dispatch=false;}
    }
    public static boolean stormRelease(LivingEntity a,ManasSkillInstance i,int time,int key,int mode){
        var f=frame(a,i);if(f==null){external(a);return true;}
        if(f.r!=STORM||!f.release||!f.dispatch||f.releaseEntered||f.r.mode!=mode||time!=f.r.cast||f.key!=key||!scoped(f,true))return false;
        f.releaseEntered=true;return true;
    }
    public static LivingEntity picked(LivingEntity a,ManasSkillInstance i,LivingEntity actual){
        var f=frame(a,i);if(f==null)return actual;
        if(f.tick!=-1||!f.input||f.point!=null||actual!=f.t||!hostile(f.r,f.a,f.t,f.i,true)||!selectedRay(f.a,f.t)
            ||actual.position().equals(Vec3.ZERO))throw new Declined();
        f.point=actual.position();return actual;
    }
    private static boolean scoped(Run f,boolean physical){
        return f!=null&&f.tick>=0&&(!physical||f.tick==f.r.cast)&&f.input&&!f.revoked&&!f.ended
            &&(f.held&&!f.release||f.dispatch&&f.r==STORM)&&slot(f)&&anchored(f)&&hostile(f.r,f.a,f.t,f.i,true);
    }
    private static boolean pay(Run f,BooleanSupplier original){
        if(!scoped(f,true)||f.attempted||f.body!=null||!budget(f.a,f.r)||!ownedCue(f)||f.t.isOnFire()||f.t.fireImmune()
            ||f.i.getOrCreateTag().getInt(BODY)!=0)return true;
        var e=TensuraStorages.getExistenceFrom(f.a);double mp=e.getMagicule(),ap=e.getAura();
        f.attempted=true;
        f.paid=!original.getAsBoolean()&&e==TensuraStorages.getExistenceFrom(f.a)&&(f.r==OGRE?e.getMagicule()==mp&&Math.abs(ap-e.getAura()-f.r.feeAP())<1e-6:Math.abs(mp-e.getMagicule()-MP)<1e-6&&e.getAura()==ap);
        return !f.paid||!scoped(f,true)||f.i.getOrCreateTag().getInt(BODY)!=0||!ownedCue(f);
    }
    public static boolean stormPay(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier original){
        var f=INPUT.get();if(f==null||f.a!=a)return original.getAsBoolean();
        return f.i!=i||f.r!=STORM||mode!=f.r.mode||!f.releaseEntered||pay(f,original);
    }
    public static boolean flarePay(LivingEntity a,double ap,double mp,BooleanSupplier original){
        var f=INPUT.get();if(f==null||f.a!=a)return original.getAsBoolean();
        return f.r==STORM||f.release||ap!=f.r.feeAP()||mp!=f.r.feeMP()||pay(f,original);
    }
    public static void nativeFlareGrowth(BarrierEntity body,int ticks,Runnable original){
        var f=INPUT.get();
        if(f==null||body.getOwner()!=f.a){original.run();return;}
        if(f.r!=OGRE||f.body!=body||ticks!=1||f.tick!=101||!f.held||f.release||f.ogreGrew
            ||!f.armed||!bodyCurrent(f)||f.nativeLife!=50||f.revoked||!slot(f))throw new Declined();
        original.run();
        if(body.getLife()!=51||f.revoked){close(f,false);throw new Declined();}
        f.nativeLife=51;f.ogreGrew=true;
    }
    private static boolean same(Vec3 x,Vec3 y){return x.distanceToSqr(y)<1e-10;}
    private static Vec3 cuePoint(Run f){return f.r==FLARE?f.point.add(0,(double).2f,0):f.point;}
    private static Vec3 bodyPoint(Run f){return f.r==OGRE?f.point:f.r==FLARE?cuePoint(f):f.point.add(0,.2D+(double)(5f/-5f),0);}
    private static boolean isBody(Run f,Entity e){
        if(!(e instanceof TensuraProjectile p)||e.level()!=f.w||p.getOwner()!=f.a||p.getMode()!=f.r.mode
            ||p.getMpCost()!=f.r.feeMP()||p.getApCost()!=f.r.feeAP())return false;
        var identity=p.getSkill();return identity!=null&&f.r.id.equals(identity.getSkillId())&&identity.getSkill()==f.i.getSkill();
    }
    public static boolean visualBody(Level w,Entity e,BooleanSupplier original){
        var f=INPUT.get();
        if(f==null||!(e instanceof MagicCircle circle)||circle.getOwner()!=f.a)return original.getAsBoolean();
        if(w!=f.w||!scoped(f,false)||!isBody(f,e)||f.cue!=null&&!f.cue.isRemoved()
            ||circle.getSize()!=5f||circle.getLife()!=(f.r==STORM?25:30)||circle.getVariant()!=MagicCircleVariant.FLAME
            ||!same(circle.position(),cuePoint(f)))throw new Declined();
        if(f.cue!=null)remove(f,f.cue);
        f.cue=circle;MARKS.put(circle,f);
        if(!original.getAsBoolean()||circle.isRemoved()||!scoped(f,false))throw new Declined();
        return true;
    }
    public static boolean physicalBody(Level w,Entity e,boolean storm,BooleanSupplier original){
        var f=INPUT.get();if(f==null)return original.getAsBoolean();
        if(!(e instanceof BarrierEntity p)||p.getOwner()!=f.a)return original.getAsBoolean();
        if(w!=f.w||storm!=(f.r==STORM)||!f.paid||!scoped(f,true)||f.body!=null||!ownedCue(f)||!bodyShape(f,p)
            ||!(e instanceof BodyHook)||f.i.getOrCreateTag().getInt(BODY)!=0)throw new Declined();
        f.body=p;MARKS.put(p,f);
        if(!ScopedFlameJailBodyRules.arm(e)||!original.getAsBoolean()||p.isRemoved()||!scoped(f,true))throw new Declined();
        return true;
    }
    private static boolean ownedCue(Run f){
        var n=f.i.getTag();if(n==null)return false;
        return f.cue==null||f.cue.isRemoved()?n.getInt(CIRCLE)==0:MARKS.get(f.cue)==f&&n.getInt(CIRCLE)==f.cue.getId()&&f.w.getEntity(f.cue.getUUID())==f.cue;
    }
    private static boolean bodyShape(Run f,BarrierEntity b){
        return b.getClass()==f.r.body&&isBody(f,b)&&b.getAge()>=0&&b.getAge()<=f.nativeLife&&b.getLife()==f.nativeLife
            &&b.getDamage()==f.r.primary&&b.getSecondaryDamage()==f.r.secondary&&b.getSize()==(f.r==OGRE?4f:5f)&&b.getBurnTicks()==100
            &&b.getTickEachHit()==20&&!b.isFollowOwner()&&b.getMobEffect()==null&&b.getKnockForce()==0f&&same(b.position(),bodyPoint(f))
            &&(f.r==STORM?b.getDelayHitTime()==40:b.getHeight()==7f&&b.isElementalAttack());
    }
    private static boolean bodyCurrent(Run f){
        var b=f.body;return b!=null&&f.w.getEntity(b.getUUID())==b&&MARKS.get(b)==f&&!b.isRemoved()
            &&bodyShape(f,b)&&(f.r==STORM?f.i.getOrCreateTag().getInt(BODY)==0:f.i.getOrCreateTag().getInt(BODY)==b.getId());
    }
    private static boolean active(Run f){
        return f.armed&&!f.ended&&!f.revoked&&FIELDS.get(f.a)==f&&bodyCurrent(f)&&hostile(f.r,f.a,f.t,f.i,false);
    }
    public static boolean marked(Entity e){return MARKS.containsKey(e)||TOMBSTONES.contains(e);}
    public static boolean allow(Entity e,Entity t){
        var f=MARKS.get(e);return f==null?!TOMBSTONES.contains(e):e==f.body&&t==f.t&&active(f);
    }
    public static boolean flare(Entity e){var f=MARKS.get(e);return f!=null&&f.body==e&&f.r!=STORM;}
    public static boolean damageSource(Entity e,LivingEntity t,DamageSource s){
        var f=MARKS.get(e);if(f==null)return !TOMBSTONES.contains(e);
        return allow(e,t)&&s!=null&&s.getDirectEntity()==e&&s.getEntity()==f.a&&s.is(TensuraDamageTypes.FIRE_ELEMENTAL)
            &&s instanceof TensuraDamageSource d&&d.tensura$getAbilityInstance()!=null
            &&d.tensura$getAbilityInstance().getSkill()==f.i.getSkill()&&d.tensura$getAbilityMode()==f.r.mode;
    }
    public static void withBody(Entity e,LivingEntity t,Runnable original){
        var f=MARKS.get(e);if(f==null){if(!TOMBSTONES.contains(e))original.run();return;}
        if(!allow(e,t))return;
        var before=IMPACT.get();IMPACT.set(f);
        try{original.run();}finally{if(before==null)IMPACT.remove();else IMPACT.set(before);}
    }
    public static boolean attackWrite(Entity t,DamageSource s){
        var e=s==null?null:s.getDirectEntity();if(e==null||!marked(e))return true;
        var f=IMPACT.get();return f!=null&&f.body==e&&t==f.t&&damageSource(e,f.t,s);
    }
    public static BooleanSupplier provenance(Entity e,LivingEntity t){
        var f=MARKS.get(e);
        if(f==null||t!=f.t||!allow(e,t))return ()->false;
        long until=f.w.getGameTime()+101;f.lastBurnUntil=Math.max(f.lastBurnUntil,until);BURN_RESIDUE.add(f);
        return ()->!f.revoked&&f.w.getGameTime()<until&&hostile(f.r,f.a,f.t,f.i,false);
    }
    public static boolean retireIfInvalid(Entity e){
        var f=MARKS.get(e);if(f==null)return TOMBSTONES.contains(e);
        if(e==f.body&&active(f)||e==f.cue&&!e.isRemoved()&&(active(f)||PENDING.get(f.a)==f&&!f.revoked))return false;
        close(f,natural(f));return true;
    }
    private static boolean natural(Run f){return !f.revoked&&f.armed&&f.body!=null&&f.body.getAge()>=f.nativeLife
        &&hostile(f.r,f.a,f.t,f.i,false);}
    private static void remove(Run f,Entity e){
        if(e==null||MARKS.get(e)!=f)return;
        var n=f.i.getTag();String key=e==f.cue?CIRCLE:BODY;
        if(n!=null&&n.getInt(key)==e.getId()){n.remove(key);f.i.markDirty();}
        TOMBSTONES.add(e);MARKS.remove(e,f);if(!e.isRemoved())e.discard();
    }
    private static void close(Run f,boolean natural){
        if(!natural&&!f.revoked){f.revoked=true;BURN_RESIDUE.remove(f);if(f.body!=null)ScopedFlameBurn.revokeByBody(f.body);}
        else if(!natural){BURN_RESIDUE.remove(f);if(f.body!=null)ScopedFlameBurn.revokeByBody(f.body);}
        if(f.ended)return;
        f.ended=true;PENDING.remove(f.a,f);FIELDS.remove(f.a,f);remove(f,f.cue);remove(f,f.body);
    }
    private static Set<Run> runs(){var r=new LinkedHashSet<Run>();r.addAll(PENDING.values());r.addAll(FIELDS.values());r.addAll(BURN_RESIDUE);return r;}
    static boolean busy(Mob a){return PENDING.containsKey(a)||FIELDS.containsKey(a);}
    static void abandon(Mob a){
        var f=PENDING.get(a);if(f==null)return;
        if(!f.armed)close(f,false);else if(f.r==OGRE)PENDING.remove(a,f);
    }
    static void target(LivingChangeTargetEvent e){
        if(e.isCanceled()||!(e.getEntity().level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        for(var f:runs())if(e.getEntity()==f.a&&e.getNewAboutToBeSetTarget()!=f.t||e.getEntity()==f.t&&e.getNewAboutToBeSetTarget()!=f.a)close(f,false);
        var f=INPUT.get();if(f!=null&&(e.getEntity()==f.a&&e.getNewAboutToBeSetTarget()!=f.t
            ||e.getEntity()==f.t&&e.getNewAboutToBeSetTarget()!=f.a))f.revoked=true;
    }
    static void leave(EntityLeaveLevelEvent e){
        if(!(e.getLevel() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        ScopedFlameBurn.leave(e.getEntity());
        for(var f:runs()){
            if(f.a==e.getEntity()||f.t==e.getEntity())close(f,false);
            else if(f.body==e.getEntity()&&!f.ended)close(f,natural(f));
            else if(f.cue==e.getEntity())remove(f,f.cue);
        }
    }
    static void post(ServerTickEvent.Post event){
        ScopedFlameBurn.tick(event.getServer());
        ScopedMagmaSurge.fireTick(event.getServer());
        for(var f:runs())if(f.w.getServer()==event.getServer()){
            if(f.revoked||!hostile(f.r,f.a,f.t,f.i,!f.armed&&!f.ended))close(f,false);
            else if(FIELDS.get(f.a)==f&&!active(f))close(f,natural(f));
            else if(PENDING.get(f.a)==f&&f.w.getGameTime()-f.start>f.r.finishAt()+5){if(f.armed)PENDING.remove(f.a,f);else close(f,false);}
            if(f.w.getGameTime()>=f.lastBurnUntil)BURN_RESIDUE.remove(f);
        }
    }
    static void stopped(ServerStoppedEvent event){
        ScopedFlameBurn.stopped(event.getServer());
        ScopedMagmaSurge.fireStopped(event.getServer());
        for(var f:runs())if(f.w.getServer()==event.getServer())close(f,false);
        NEXT.keySet().removeIf(a->a.level() instanceof ServerLevel w&&w.getServer()==event.getServer());
    }
}