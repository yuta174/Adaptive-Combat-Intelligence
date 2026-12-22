package dev.tensura.aci;

import com.github.hvnbael.trnightmare.ability.magic.grimoire.Grimoire;
import com.github.hvnbael.trnightmare.ability.skill.unique.TuskSkill;
import com.github.hvnbael.trnightmare.config.ability.skill.TuskConfig;
import com.github.hvnbael.trnightmare.entity.tusk.TuskNailEntity;
import com.github.hvnbael.trnightmare.entity.tusk.TuskStandEntity;
import com.github.hvnbael.trnightmare.registry.entity.NightmareEntityTypes;
import dev.tensura.aci.mixin.ScopedNativePegasusContactFrame;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.manascore.skill.impl.TickingSkill;
import io.github.manasmods.tensura.entity.monster.*;
import io.github.manasmods.tensura.registry.entity.MonsterEntityTypes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import java.util.*;
import java.util.function.*;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/** Ordinary native Tusk nail clip: real key, real dry spell (0 MP/AP), real clip costs, no Stand or alternate fire. */
public enum ScopedTuskNails implements AciApi.Adapter {
    INPUT;
    public static final String TYPE="com.github.hvnbael.trnightmare.ability.skill.unique.TuskSkill";
    private static final ResourceLocation ID=ResourceLocation.parse("trnightmare:tusk");
    private static final int MODE=1, LIFE=40, GAP=4, MAX_HOLD=86;
    private static final float RAW=10F;
    private static final double SPEED=2.4D,RAY=64D;
    private static final String LAST="TuskNailLast",FIRED="TuskNailsFired",ARM="TuskArm",SPIN="TuskSpinShotHeld";
    private static final class Pin{static final boolean OK=VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()
        &&OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11);}
    private static final class Denied extends RuntimeException{Denied(){super(null,null,false,false);}}
    public interface Woven {}
    public interface Body {float aci$damage();double aci$widen();int aci$life();}
    private static final class Fire {
        final Mob a,t;final ManasSkillInstance i;final ServerLevel w;final int skillKey,preset;final long born;
        TickingSkill h;int age=-1;long driven=Long.MIN_VALUE;
        boolean starting,input,nativeInput,firing,due,thrown;
        Shot launched;
        Fire(Mob a,Mob t,ManasSkillInstance i,int k,int p){this.a=a;this.t=t;this.i=i;skillKey=k;preset=p;w=(ServerLevel)a.level();born=w.getGameTime();}
    }
    private record Geometry(Vec3 from,Vec3 velocity) {}
    private static final class Shot {
        final Fire f;final TuskNailEntity body;final long born;final Geometry movement;
        DamageSource raw;
        boolean striking,invul,resetCommitted,attempt,landed,loss,revoked;
        Runnable reset;
        int prior;
        Shot(Fire f,TuskNailEntity p,Geometry g){this.f=f;body=p;movement=g;born=f.w.getGameTime();}
    }
    private static final ThreadLocal<Fire> INPUTTING=new ThreadLocal<>();
    private static final ThreadLocal<Shot> IMPACT=new ThreadLocal<>();
    private static final Map<Mob,Fire> HOLDS=new IdentityHashMap<>();
    private static final Map<TuskNailEntity,Shot> SHOTS=new IdentityHashMap<>();
    static ScopedTuskNails adapter(ManasSkillInstance i){
        return Settings.enabled&&Settings.verifiedDefaults&&Settings.nightmaresMagic&&Settings.scopedTuskNails
            &&!Settings.legacyNativeAdapters&&Pin.OK&&i!=null&&ID.equals(i.getSkillId())&&i.getModes()==3
            &&i.getSkill() instanceof TuskSkill&&i.getSkill() instanceof Woven&&i.getSkill().getClass().getName().equals(TYPE)?INPUT:null;
    }
    private static boolean config(){
        var c=TuskConfig.get();return c!=null&&c.maxMastery==1000&&c.clip==10&&c.masteredClip==20&&c.nailMastery==1D
            &&c.nailDamage==RAW&&c.nailGapTicks==GAP&&c.clipCooldownSeconds==20&&c.masteredClipCooldownSeconds==30
            &&c.nailSpeed==SPEED&&c.aimRange==RAY&&c.nailLifeTicks==LIFE;
    }
    private static boolean exact(ServerLevel w,Mob e){
        return e.isAlive()&&!e.isRemoved()&&!e.isBaby()&&!e.isNoAi()&&!e.isInvulnerable()&&e.isPickable()&&e.level()==w
            &&w.getEntity(e.getId())==e&&w.getEntity(e.getUUID())==e&&w.hasChunkAt(e.blockPosition())&&!e.isInLiquid()
            &&!e.isVehicle()&&!e.isPassenger()&&!NativeOrigins.changing(e)&&!SerpentLance.summoned(e)&&!Grimoire.isThrall(e)
            &&NativeOwnership.confirmedUnowned(e)&&w.getNearestPlayer(e,64D)==null;
    }
    private static boolean pair(Fire f){
        var a=f.a;var t=f.t;var w=f.w;var i=f.i;
        if(adapter(i)==null||!config()||a.getClass()!=GoblinEntity.class||a.getType()!=MonsterEntityTypes.GOBLIN.get()
            ||t.getClass()!=OrcDisasterEntity.class||t.getType()!=MonsterEntityTypes.ORC_DISASTER.get()||t.getMaxHealth()!=700F
            ||!w.getServer().isSameThread()||!exact(w,a)||!exact(w,t)||a.getTarget()!=t||t.getTarget()!=a
            ||!a.canAttack(t)||!t.canAttack(a)||!Combat.eligibleBaseDelayedAttack(a,t)||StockCastOwnership.blocksAci(a)
            ||Combat.operatorDisabled(a)||!NativeOwnership.singleOwnerLane(a,t,null)||a.isUsingItem()||a.isSleeping()||a.isShiftKeyDown()
            ||a.hasInfiniteMaterials()||a.distanceToSqr(t)>144D||i.shouldRemove()||i.isTemporarySkill()||i.isSubInstance()
            ||i.getParentSkill()!=null||i.isToggled()||!Double.isFinite(i.getMastery())||i.getMastery()<0D||!i.canInteractSkill(a)
            ||TuskSkill.spinMastered(a)||TuskStandEntity.of(a)!=null||TuskSkill.instanceOf(a)!=i
            ||t.getAbsorptionAmount()!=0F||!ScopedNuclearProtection.clear(t))return false;
        var tag=i.getTag();return tag==null||!tag.getBoolean("TuskStand")&&!tag.getBoolean("TuskNailSpin")&&!tag.getBoolean(SPIN);
    }
    private static boolean finite(Vec3 v){return Double.isFinite(v.x)&&Double.isFinite(v.y)&&Double.isFinite(v.z);}
    private static boolean same(Vec3 x,Vec3 y){return finite(x)&&finite(y)&&x.distanceToSqr(y)<1e-12;}
    private static boolean loaded(ServerLevel w,AABB b){
        return b.minY>=w.getMinBuildHeight()&&b.maxY<w.getMaxBuildHeight()&&w.getWorldBorder().isWithinBounds(b)
            &&w.hasChunksAt(BlockPos.containing(b.minX,b.minY,b.minZ),BlockPos.containing(b.maxX,b.maxY,b.maxZ));
    }
    private static Geometry geometry(Fire f,int arm){
        var eye=f.a.getEyePosition();var look=f.a.getLookAngle();var end=eye.add(look.scale(RAY));
        if(!finite(eye)||!finite(look)||!loaded(f.w,new AABB(eye,end).inflate(2D)))return null;
        var hit=f.w.clip(new ClipContext(eye,end,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,f.a));
        var aim=hit.getType()==HitResult.Type.MISS?end:hit.getLocation();
        var side=look.cross(new Vec3(0,1,0));
        side=side.lengthSqr()<1e-6D?Vec3.ZERO:side.normalize();
        // Alternating native Arm is still recorded; without a Stand the provider uses one actual hand offset.
        var from=eye.add(look.scale(.5D)).add(side.scale(.32D)).subtract(0D,.28D,0D);
        var delta=aim.subtract(from);
        var dir=delta.lengthSqr()<1e-4D?look:delta.normalize();
        var vel=dir.scale(SPEED);var original=f.t.getBoundingBox().inflate(.3D);
        var p=original.clip(from,from.add(vel.scale(6D)));
        if(!finite(from)||!finite(vel)||p.isEmpty()||!loaded(f.w,new AABB(from,p.get()).inflate(2D))
            ||f.w.clip(new ClipContext(from,p.get(),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,f.a)).getType()!=HitResult.Type.MISS)return null;
        return new Geometry(from,vel);
    }
    private static Fire frame(Mob a,LivingEntity t,ManasSkillInstance i,int key){
        if(adapter(i)==null||!(a.level() instanceof ServerLevel)||!(t instanceof Mob m))return null;
        var b=TensuraStorages.getAbilityFrom(a);return b==null?null:new Fire(a,m,i,key,b.getActivePreset());
    }
    private static int clip(Fire f){return f.i.isMastered(f.a)?20:10;}
    private static int consumed(Fire f){var tag=f.i.getTag();return tag==null?0:tag.getInt(FIRED);}
    private static int arm(Fire f){var tag=f.i.getTag();return tag==null?0:tag.getInt(ARM)&1;}
    private static long last(Fire f){var tag=f.i.getTag();return tag==null?0:tag.getLong(LAST);}
    private static boolean due(Fire f){return last(f)<=0||f.w.getGameTime()-last(f)>=GAP;}
    private static boolean available(Fire f){
        if(!pair(f)||f.i.onCoolDown(MODE)||!f.i.canActivateSkill(f.a,MODE)||consumed(f)<0||consumed(f)>=clip(f)
            ||f.w.getGameTime()<=0||last(f)>f.w.getGameTime()||f.t.getHealth()<=20F)return false;
        var sk=(TuskSkill)f.i.getSkill();return sk.getMagiculeCost(f.a,f.i,MODE)==0D&&sk.getAuraCost(f.a,f.i,MODE)==0D;
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        var f=frame(a,a.getTarget(),i,-1);if(f==null||HOLDS.containsKey(a)||SHOTS.size()>=24||!available(f)||!due(f)
            ||a.distanceToSqr(f.t)<4D||!loaded(f.w,new AABB(a.getEyePosition(),f.t.getEyePosition()).inflate(2D)))return false;
        var b=SkillAPI.getSkillsFrom(a);return b!=null&&b.getHeldSkills().isEmpty();
    }
    static boolean aim(Mob a,LivingEntity t,ManasSkillInstance i){
        if(t!=a.getTarget()||!candidate(a,i))return false;
        var f=frame(a,t,i,-1);if(f==null)return false;
        face(f);return geometry(f,arm(f))!=null;
    }
    private static void face(Fire f){f.a.lookAt(Anchor.EYES,f.t.getBoundingBox().getCenter());f.a.setYHeadRot(f.a.getYRot());}
    public int mode(){return MODE;}
    public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    public double range(Mob a,ManasSkillInstance i){return 12D;}
    public int castTicks(Mob a,ManasSkillInstance i){return i!=null&&i.isMastered(a)?78:38;}
    public double priority(){return 77D;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return t==a.getTarget()&&candidate(a,i);}
    private static boolean slot(Fire f){
        var b=TensuraStorages.getAbilityFrom(f.a);return b!=null&&b.getActivePreset()==f.preset&&b.isAbilityInActivePreset(f.skillKey,f.i.getSkill(),MODE);
    }
    private static boolean held(Fire f){
        var b=SkillAPI.getSkillsFrom(f.a);return b!=null&&f.h!=null&&b.getHeldSkills().size()==1&&b.getHeldSkills().getFirst()==f.h
            &&f.h.matches(f.i.getSkill(),MODE,f.skillKey);
    }
    static boolean press(Mob a,LivingEntity t,ManasSkillInstance i,int key,BooleanSupplier stock){
        var f=frame(a,t,i,key);if(f==null||INPUTTING.get()!=null||!aim(a,t,i)||!slot(f))return false;
        f.starting=true;INPUTTING.set(f);
        try{
            if(!stock.getAsBoolean()||!f.input||!f.nativeInput||!f.thrown||!held(f)||f.h.getDuration()!=0||!slot(f))return false;
            HOLDS.put(a,f);return true;
        }catch(Denied invalid){return false;}
        finally{INPUTTING.remove();f.starting=false;if(HOLDS.get(a)!=f){dropHold(f);if(f.launched!=null)discard(f.launched);}}
    }
    private static void dropHold(Fire f){var b=SkillAPI.getSkillsFrom(f.a);if(b!=null&&f.h!=null)b.getHeldSkills().removeIf(h->h==f.h);}
    static void finish(Mob a,ManasSkillInstance i){var f=HOLDS.get(a);if(f!=null&&(i==null||i==f.i)){HOLDS.remove(a,f);dropHold(f);}}
    public static boolean starting(LivingEntity a){var f=INPUTTING.get();return f!=null&&f.starting&&f.a==a;}
    public static boolean storage(LivingEntity a,ManasSkillInstance i,int key,int mode,BooleanSupplier stock){
        var f=INPUTTING.get();if(f==null||f.a!=a||!f.starting)return stock.getAsBoolean();
        if(f.input||f.i!=i||f.skillKey!=key||mode!=MODE||!slot(f)||!available(f))return false;
        f.input=true;return stock.getAsBoolean();
    }
    public static void exactInput(LivingEntity a,ManasSkillInstance i,int key,int mode){
        var f=INPUTTING.get();if(f!=null&&f.a==a&&f.starting&&(f.i!=i||f.skillKey!=key||mode!=MODE))throw new Denied();
    }
    public static void enroll(LivingEntity a,ManasSkill skill,int key,int mode,Runnable stock){
        var f=INPUTTING.get();if(f==null||f.a!=a||!f.starting){stock.run();return;}
        var b=SkillAPI.getSkillsFrom(a);
        if(!f.nativeInput||!f.thrown||f.h!=null||b==null||skill!=f.i.getSkill()||key!=f.skillKey||mode!=MODE
            ||!slot(f)||!b.getHeldSkills().isEmpty())throw new Denied();
        stock.run();
        if(b.getHeldSkills().size()!=1)throw new Denied();
        var h=b.getHeldSkills().getFirst();if(!h.matches(skill,mode,key)||h.getDuration()!=0)throw new Denied();f.h=h;
    }
    public static void nativePress(ManasSkillInstance i,LivingEntity a,int key,int mode,Runnable stock){
        var f=INPUTTING.get();
        if(f==null||f.a!=a){if(!(a instanceof Mob m)||HOLDS.get(m)==null||HOLDS.get(m).i!=i||mode!=MODE)stock.run();return;}
        if(!f.starting||!f.input||f.nativeInput||i!=f.i||key!=f.skillKey||mode!=MODE||!slot(f)||!available(f))throw new Denied();
        f.nativeInput=true;stock.run();
    }
    static boolean drive(Mob a,LivingEntity t,ManasSkillInstance i,TickingSkill h,BooleanSupplier stock){
        var f=HOLDS.get(a);long now=a.level().getGameTime();
        if(f==null||f.t!=t||f.i!=i||f.h!=h||!held(f)||!slot(f)||h.getDuration()!=f.age+1||!available(f)
            ||f.born+MAX_HOLD<now||f.driven>=now||INPUTTING.get()!=null)return false;
        f.age=h.getDuration();f.driven=now;f.nativeInput=false;f.thrown=false;f.launched=null;
        if(due(f)){face(f);if(geometry(f,arm(f))==null)return false;}
        INPUTTING.set(f);
        try{return stock.getAsBoolean()&&f.nativeInput&&(!f.due||f.thrown)&&held(f)&&pair(f);}
        catch(Denied invalid){if(f.launched!=null)discard(f.launched);return false;}
        finally{INPUTTING.remove();}
    }
    public static boolean nativeHeld(ManasSkillInstance i,LivingEntity a,int age,int mode,BooleanSupplier stock){
        var f=INPUTTING.get();
        if(f==null||f.a!=a)return !(mode==MODE&&a instanceof Mob m&&HOLDS.get(m)!=null&&HOLDS.get(m).i==i)&&stock.getAsBoolean();
        if(f.starting||f.nativeInput||i!=f.i||age!=f.age||mode!=MODE||!held(f)||!slot(f)||!available(f))return false;
        f.nativeInput=true;return stock.getAsBoolean();
    }
    public static void nativeFire(ManasSkillInstance i,LivingEntity a,Runnable stock){
        var f=INPUTTING.get();if(f==null||f.a!=a){stock.run();return;}
        if(!f.nativeInput||f.firing||i!=f.i||!slot(f)||!available(f))throw new Denied();
        int old=consumed(f),hand=arm(f),capacity=clip(f);long t=f.w.getGameTime();
        f.due=due(f);f.firing=true;
        try{
            if(f.due&&(SHOTS.size()>=24||geometry(f,hand)==null))throw new Denied();
            stock.run();
            if(f.due){
                int next=old+1;boolean reloaded=next==capacity;
                if(!f.thrown||f.launched==null||last(f)!=t||arm(f)!=(1-hand)
                    ||consumed(f)!=(reloaded?0:next)||reloaded&&i.getCoolDown(MODE)!=(capacity==20?30:20))throw new Denied();
            }else if(f.thrown||consumed(f)!=old||arm(f)!=hand)throw new Denied();
        }finally{f.firing=false;}
    }
    public static boolean spawn(Level w,Entity e,LivingEntity a,Vec3 start,Vec3 v,float n,boolean spin,boolean wormhole,double widen,int life,BooleanSupplier stock){
        var f=INPUTTING.get();if(f==null||a!=f.a)return stock.getAsBoolean();
        if(!f.nativeInput||!f.firing||!f.due||f.thrown||w!=f.w||!(e instanceof TuskNailEntity p)||!(p instanceof Body b)
            ||e.getType()!=NightmareEntityTypes.TUSK_NAIL.get()||e.getClass()!=TuskNailEntity.class||p.getOwner()!=a
            ||n!=RAW||b.aci$damage()!=RAW||spin||wormhole||p.spinShot()||p.wormhole()||widen!=0D||b.aci$widen()!=0D
            ||life!=LIFE||b.aci$life()!=LIFE||!slot(f)||!available(f))throw new Denied();
        var g=geometry(f,arm(f));
        if(g==null||!same(g.from(),start)||!same(g.velocity(),v)||!same(start,p.position())||!same(v,p.getDeltaMovement()))throw new Denied();
        if(!stock.getAsBoolean()||p.isRemoved()||p.level()!=f.w||f.w.getEntity(p.getUUID())!=p||f.w.getEntity(p.getId())!=p)throw new Denied();
        f.launched=new Shot(f,p,g);SHOTS.put(p,f.launched);f.thrown=true;return true;
    }
    private static boolean live(Shot h){
        var p=h.body;var f=h.f;
        return !h.revoked&&SHOTS.get(p)==h&&f.w.getGameTime()-h.born<=LIFE+1&&f.w.getGameTime()>=h.born
            &&pair(f)&&!p.isRemoved()&&p.level()==f.w&&f.w.getEntity(p.getId())==p&&f.w.getEntity(p.getUUID())==p&&p.getOwner()==f.a
            &&same(h.movement.velocity(),p.getDeltaMovement())&&!p.spinShot()&&!p.wormhole()
            &&loaded(f.w,p.getBoundingBox().expandTowards(p.getDeltaMovement()).inflate(2D));
    }
    public static boolean marked(Entity e){return e!=null&&SHOTS.containsKey(e);}
    public static void tick(TuskNailEntity p,Runnable stock){
        var h=SHOTS.get(p);if(h==null){stock.run();return;}
        if(!h.f.w.getServer().isSameThread())return;
        if(!live(h)){discard(h);return;}
        try{stock.run();}finally{if(p.isRemoved())SHOTS.remove(p,h);}
    }
    public static void impact(TuskNailEntity p,ServerLevel w,Entity t,Vec3 at,Runnable stock){
        var h=SHOTS.get(p);if(h==null){stock.run();return;}
        if(IMPACT.get()!=null||!live(h)||w!=h.f.w||t!=h.f.t||!finite(at)||at.distanceToSqr(p.position())>SPEED*SPEED+1e-6D
            ||!h.f.t.getBoundingBox().inflate(.301D).contains(at)){discard(h);return;}
        h.striking=true;h.prior=t.invulnerableTime;IMPACT.set(h);
        try{stock.run();if(h.loss)Combat.directOutcome(h.f.a,h.f.t,ID,true);}
        finally{
            IMPACT.remove();
            if(p.isRemoved())SHOTS.remove(p,h);else discard(h);
        }
    }
    private static boolean hitLive(Shot h){return h.striking&&IMPACT.get()==h&&live(h);}
    public static void iframe(TuskNailEntity p,Entity t,int age,Runnable stock){
        var h=SHOTS.get(p);if(h==null){stock.run();return;}
        if(!hitLive(h)||h.invul||t!=h.f.t||age!=0||t.invulnerableTime!=h.prior)return;
        h.invul=true;h.reset=stock;
    }
    public static boolean hurt(TuskNailEntity p,Entity t,DamageSource d,float n,BooleanSupplier stock){
        var h=SHOTS.get(p);if(h==null)return stock.getAsBoolean();
        if(!hitLive(h)||!h.invul||h.attempt||t!=h.f.t||t.invulnerableTime!=h.prior||n!=RAW
            ||!d.is(DamageTypes.THROWN)||d.getDirectEntity()!=p||d.getEntity()!=h.f.a)return false;
        h.attempt=true;h.raw=d;float before=h.f.t.getHealth();
        try{
            h.landed=ScopedNativePegasusContactFrame.tuskNail(h.f.t,d,h.f.a,p,n,()->hitLive(h)&&h.raw==d,stock);
            h.loss=h.landed&&h.f.t.getHealth()<before;return h.landed;
        }finally{h.raw=null;}
    }
    public static int readNativeTimer(LivingEntity t,DamageSource d,IntSupplier stock){
        var h=IMPACT.get();
        if(h==null||!h.attempt||h.raw!=d||h.f.t!=t)return stock.getAsInt();
        var scope=ScopedNativePegasusContactFrame.IMPACT.get();
        if(scope==null||!scope.exact(t,d)||!scope.entered||scope.container==null)return stock.getAsInt();
        if(h.resetCommitted||h.reset==null||!hitLive(h)||t.invulnerableTime!=h.prior)throw scope.declined;
        h.reset.run();h.resetCommitted=true;
        return stock.getAsInt();
    }
    public static boolean mayCommit(LivingEntity t,DamageSource d){
        var h=IMPACT.get();
        return h==null||!h.attempt||h.raw!=d||h.f.t!=t||h.resetCommitted&&hitLive(h);
    }
    public static boolean blocked(LivingEntity t,DamageSource d){var h=IMPACT.get();return h!=null&&d!=null&&h.raw==d&&(t!=h.f.t||!hitLive(h));}
    public static void reward(TuskNailEntity p,LivingEntity a,boolean spin,Runnable stock){
        var h=SHOTS.get(p);if(h==null){stock.run();return;}
        if(h.striking&&IMPACT.get()==h&&h.landed&&a==h.f.a&&!spin&&TuskSkill.instanceOf(a)==h.f.i
            &&h.f.w.getEntity(a.getUUID())==a&&NativeOwnership.confirmedUnowned(a))stock.run();
    }
    private static void discard(Shot h){
        SHOTS.remove(h.body,h);
        if(h.body.level()==h.f.w&&!h.body.isRemoved()&&h.f.w.getEntity(h.body.getUUID())==h.body)h.body.discard();
    }
    static void leave(EntityLeaveLevelEvent e){
        if(!(e.getLevel() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        if(e.getEntity() instanceof Mob m)finish(m,null);
        for(var h:List.copyOf(SHOTS.values()))if(h.f.w==w){
            if(h.body==e.getEntity())SHOTS.remove(h.body,h);
            else if(h.f.a==e.getEntity()||h.f.t==e.getEntity())h.revoked=true;
        }
    }
    static void sweep(net.neoforged.neoforge.event.tick.ServerTickEvent.Post e){
        for(var h:List.copyOf(SHOTS.values()))if(h.f.w.getServer()==e.getServer()&&(h.revoked||h.f.w.getGameTime()>h.born+LIFE+1L))discard(h);
    }
    static void stopped(ServerStoppedEvent e){
        for(var h:List.copyOf(SHOTS.values()))if(h.f.w.getServer()==e.getServer())discard(h);
        for(var f:List.copyOf(HOLDS.values()))if(f.w.getServer()==e.getServer())finish(f.a,f.i);
    }
}
