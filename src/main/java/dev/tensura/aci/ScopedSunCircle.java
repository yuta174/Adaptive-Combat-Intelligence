package dev.tensura.aci;

import com.github.hvnbael.trnightmare.ability.flame.SunWheelHelper;
import com.github.hvnbael.trnightmare.ability.magic.grimoire.Grimoire;
import com.github.hvnbael.trnightmare.ability.skill.unique.SunWheelSkill;
import com.github.hvnbael.trnightmare.config.ability.skill.NightmareUniqueSkillConfig;
import com.github.hvnbael.trnightmare.entity.flame.SunWheelVfxEntity;
import com.github.hvnbael.trnightmare.registry.NightmareMobEffects;
import dev.tensura.aci.mixin.ScopedNativePegasusContactFrame;
import dev.tensura.aci.mixin.ScopedSunCircleAccess;
import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.manascore.skill.impl.TickingSkill;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.damage.TensuraDamageTypes;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.entity.monster.OrcDisasterEntity;
import io.github.manasmods.tensura.registry.entity.MonsterEntityTypes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.EnergyHelper;
import java.util.*;
import java.util.function.*;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/** Native unraised Sun Circle: actual charge/ring, original homing flight, pulse and custody of authentic burn. */
public enum ScopedSunCircle implements AciApi.Adapter {
    INPUT;
    public static final String HELPER="com.github.hvnbael.trnightmare.ability.flame.SunWheelHelper";
    private static final ResourceLocation ID=ResourceLocation.parse("trnightmare:sun_wheel");
    private static final int CD=3, LIFETIME=53, CHARGE=12, BURN=60;
    private static final double MP=2000D, RAY=40D, SPEED=1.4D;
    private static final float DAMAGE=30F;
    private static final class Pin{static final boolean OK=VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()
        &&OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11);}
    private static final class Decline extends RuntimeException {Decline(){super(null,null,false,false);}}
    public interface Hook {}
    public interface Task {
        LivingEntity aci$owner();ServerLevel aci$level();float aci$damage();boolean aci$blue();int aci$age();
        Vec3 aci$pos();Vec3 aci$dir();LivingEntity aci$target();SunWheelVfxEntity aci$ring();
    }
    private static final class Flow {
        final Mob a,t;final ServerLevel w;final ManasSkillInstance i;final int key,preset;final long born;
        Task task;TickingSkill nativeRow;SunWheelVfxEntity ring;Vec3 from,next,dir;
        long tick=Long.MIN_VALUE,burnAt;int age;
        DamageSource raw;
        boolean entered,billed,added,finished,ticking,scan,contact,hurt,realDamage,ignited,revoked,enteredVfx;
        Flow(Mob a,Mob t,ManasSkillInstance i,int key,int preset){
            this.a=a;this.t=t;this.i=i;this.key=key;this.preset=preset;w=(ServerLevel)a.level();born=w.getGameTime();
        }
    }
    private static final ThreadLocal<Flow> PRESS=new ThreadLocal<>(), TICK=new ThreadLocal<>(), VFX=new ThreadLocal<>();
    private static final Map<Task,Flow> ROWS=new IdentityHashMap<>();
    private static final Map<Mob,Flow> CASTS=new IdentityHashMap<>(), BURNS=new IdentityHashMap<>();
    private static final Map<Mob,Long> RETRY=new WeakHashMap<>();
    private static final String SKILL="com.github.hvnbael.trnightmare.ability.skill.unique.SunWheelSkill";
    static ScopedSunCircle adapter(ManasSkillInstance i){
        return Settings.enabled&&Settings.verifiedDefaults&&Settings.nightmaresMagic&&Settings.scopedSunCircle
            &&!Settings.legacyNativeAdapters&&Pin.OK&&i!=null&&ID.equals(i.getSkillId())&&i.getModes()==3
            &&i.getSkill() instanceof SunWheelSkill&&i.getSkill() instanceof Hook&&i.getSkill().getClass().getName().equals(SKILL)?INPUT:null;
    }
    private static boolean resident(ServerLevel w,Mob a){
        return a.isAlive()&&!a.isRemoved()&&!a.isBaby()&&!a.isNoAi()&&!a.isInvulnerable()&&a.isPickable()
            &&a.level()==w&&w.getEntity(a.getId())==a&&w.getEntity(a.getUUID())==a&&w.hasChunkAt(a.blockPosition())
            &&!a.isInLiquid()&&!a.isPassenger()&&!a.isVehicle()&&!NativeOrigins.changing(a)&&!Grimoire.isThrall(a)
            &&NativeOwnership.confirmedUnowned(a)&&!SerpentLance.summoned(a)&&w.getNearestPlayer(a,64D)==null;
    }
    private static boolean residentPair(Flow f){
        var a=f.a;var t=f.t;var w=f.w;var i=f.i;
        if(f.revoked||adapter(i)==null||!w.getServer().isSameThread()
            ||a.getClass()!=GoblinEntity.class||a.getType()!=MonsterEntityTypes.GOBLIN.get()
            ||t.getClass()!=OrcDisasterEntity.class||t.getType()!=MonsterEntityTypes.ORC_DISASTER.get()||t.getMaxHealth()!=700F
            ||!resident(w,a)||!resident(w,t)||a.getTarget()!=t||t.getTarget()!=a||!a.canAttack(t)||!t.canAttack(a)
            ||!Combat.eligibleBaseDelayedAttack(a,t)||StockCastOwnership.blocksAci(a)||Combat.operatorDisabled(a)
            ||!NativeOwnership.singleOwnerLane(a,t,null)||a.isUsingItem()||a.isSleeping()||a.isShiftKeyDown()
            ||a.hasInfiniteMaterials()||a.distanceToSqr(t)>576D||i.isSubInstance()||i.isTemporarySkill()||i.shouldRemove()
            ||!Double.isFinite(i.getMastery())||i.getMastery()<0D||!i.canInteractSkill(a))return false;
        var book=SkillAPI.getSkillsFrom(a);
        return book!=null&&book.getSkill(ID).orElse(null)==i;
    }
    private static boolean loaded(ServerLevel w,AABB b){
        return b.minY>=w.getMinBuildHeight()&&b.maxY<w.getMaxBuildHeight()&&w.getWorldBorder().isWithinBounds(b)
            &&w.hasChunksAt(BlockPos.containing(b.minX,b.minY,b.minZ),BlockPos.containing(b.maxX,b.maxY,b.maxZ));
    }
    private static boolean finite(Vec3 x){return x!=null&&Double.isFinite(x.x)&&Double.isFinite(x.y)&&Double.isFinite(x.z);}
    private static boolean same(Vec3 a,Vec3 b){return finite(a)&&finite(b)&&a.distanceToSqr(b)<1e-12;}
    private static boolean open(Flow f,Vec3 from,Vec3 to,double r){
        return finite(from)&&finite(to)&&loaded(f.w,new AABB(from,to).inflate(r))
            &&f.w.clip(new ClipContext(from,to,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,f.a)).getType()==HitResult.Type.MISS;
    }
    private static boolean nativeShape(Flow f){
        var tag=f.i.getTag();
        var config=(NightmareUniqueSkillConfig)ConfigRegistry.getConfig(NightmareUniqueSkillConfig.class);
        var x=config==null?null:config.sunWheel;
        var m=(SunWheelSkill)f.i.getSkill();
        return x!=null&&x.defaultIgnition==30&&x.sunCircleMaxDamage==100D&&x.magiculeCostSunCircle==MP
            &&(tag==null||tag.getInt("sun_form")==0&&(!tag.contains("ignition")||tag.getInt("ignition")==30))
            &&m.getAuraCost(f.a,f.i,0)==0D&&m.getMagiculeCost(f.a,f.i,0)==MP
            &&!f.a.hasEffect(NightmareMobEffects.BURNED_OUT)&&!f.i.isToggled();
    }
    private static boolean burnable(Flow f){
        return f.t.getAbsorptionAmount()==0F&&!f.t.fireImmune()&&!f.t.hasEffect(MobEffects.FIRE_RESISTANCE)
            &&f.t.getAttributes().hasAttribute(Attributes.BURNING_TIME)&&f.t.getAttributeValue(Attributes.BURNING_TIME)==1D
            &&!f.w.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)&&!com.github.hvnbael.trnightmare.ability.skill.ultimate.TrueDragonGrief.allowed(f.w)
            &&ScopedNuclearProtection.clear(f.t)&&ScopedFlameBurn.vacant(f.t);
    }
    private static boolean budget(Flow f){
        var ep=TensuraStorages.getExistenceFrom(f.a);double max=EnergyHelper.getMaxMagicule(f.a);
        return ep!=null&&Double.isFinite(max)&&max>0D&&Double.isFinite(ep.getMagicule())&&Double.isFinite(ep.getAura())
            &&ep.getMagicule()>=MP+Math.max(1D,max*.1D);
    }
    private static boolean ready(Flow f){
        return residentPair(f)&&nativeShape(f)&&!f.i.onCoolDown(0)&&f.i.canActivateSkill(f.a,0)
            &&burnable(f)&&f.t.getHealth()>DAMAGE+BURN/20F&&budget(f)&&f.a.distanceToSqr(f.t)>=16D
            &&open(f,f.a.getEyePosition(),f.t.getBoundingBox().getCenter(),2D)
            &&loaded(f.w,new AABB(f.a.position(),f.a.position()).inflate(RAY+2D,8D,RAY+2D));
    }
    private static Flow draft(Mob a,LivingEntity t,ManasSkillInstance i,int key){
        if(adapter(i)==null||!(a.level() instanceof ServerLevel)||!(t instanceof Mob m))return null;
        var s=TensuraStorages.getAbilityFrom(a);return s==null?null:new Flow(a,m,i,key,s.getActivePreset());
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        var f=draft(a,a.getTarget(),i,-1);
        return f!=null&&CASTS.size()<8&&!CASTS.containsKey(a)&&!BURNS.containsKey(a)
            &&f.born>=RETRY.getOrDefault(a,Long.MIN_VALUE)&&ready(f);
    }
    private static void face(Flow f){
        f.a.lookAt(Anchor.EYES,f.t.getBoundingBox().getCenter());f.a.setYHeadRot(f.a.getYRot());
    }
    private static boolean nativeAim(Flow f){
        return loaded(f.w,new AABB(f.a.getEyePosition(),f.a.getEyePosition().add(f.a.getLookAngle().scale(RAY))).inflate(2))
            &&SunWheelHelper.findTarget(f.a,RAY)==f.t;
    }
    static boolean aim(Mob a,LivingEntity t,ManasSkillInstance i){
        if(t!=a.getTarget()||!candidate(a,i))return false;
        var f=draft(a,t,i,-1);if(f==null)return false;
        face(f);return nativeAim(f);
    }
    public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    public int mode(){return 0;}
    public int castTicks(Mob a,ManasSkillInstance i){return 0;}
    public boolean pressed(){return true;}
    public double range(Mob a,ManasSkillInstance i){return 24D;}
    public double priority(){return 78D;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return t==a.getTarget()&&candidate(a,i);}
    private static boolean slot(Flow f){
        var b=TensuraStorages.getAbilityFrom(f.a);return b!=null&&b.getActivePreset()==f.preset&&b.isAbilityInActivePreset(f.key,f.i.getSkill(),0);
    }
    static boolean press(Mob a,LivingEntity t,ManasSkillInstance i,int key,BooleanSupplier stock){
        var f=draft(a,t,i,key);if(f==null||PRESS.get()!=null||!aim(a,t,i)||!slot(f)
            ||ScopedSunCircleAccess.aci$tasks().stream().anyMatch(q->q instanceof Task u&&u.aci$owner()==a))return false;
        PRESS.set(f);
        try{
            if(!stock.getAsBoolean()||!f.entered||!f.billed||!f.added||f.task==null||!slot(f)
                ||f.nativeRow==null||i.getCoolDown(0)!=CD||!residentPair(f))return false;
            ROWS.put(f.task,f);CASTS.put(a,f);return true;
        }catch(Decline invalid){return false;}
        finally{
            try{
                var book=SkillAPI.getSkillsFrom(a);
                if(book!=null&&f.nativeRow!=null)book.getHeldSkills().removeIf(row->row==f.nativeRow);
                if(f.billed)RETRY.put(a,f.born+CD*20L);
                if(f.added&&ROWS.get(f.task)!=f)erase(f);
            }finally{PRESS.remove();}
        }
    }
    public static void eagerHold(LivingEntity a,ManasSkill skill,int mode,int key,Runnable stock){
        var f=PRESS.get();if(f==null||f.a!=a){stock.run();return;}
        var book=SkillAPI.getSkillsFrom(a);
        if(book==null||f.i.getSkill()!=skill||mode!=0||key!=f.key||!f.entered||!f.billed||!f.added
            ||f.nativeRow!=null||!slot(f)||!residentPair(f)||!book.getHeldSkills().isEmpty())throw new Decline();
        stock.run();
        if(book.getHeldSkills().size()!=1)throw new Decline();
        var row=book.getHeldSkills().getFirst();
        if(!row.matches(skill,mode,key))throw new Decline();
        f.nativeRow=row;
    }
    public static void nativePress(ManasSkillInstance i,LivingEntity a,int key,int mode,Runnable stock){
        var f=PRESS.get();
        if(f==null||f.a!=a){stock.run();return;}
        if(f.entered||i!=f.i||key!=f.key||mode!=0||!slot(f)||!ready(f)||!nativeAim(f))throw new Decline();
        f.entered=true;stock.run();
    }
    public static boolean bill(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier stock){
        var f=PRESS.get();if(f==null||f.a!=a)return stock.getAsBoolean();
        if(!f.entered||f.billed||f.i!=i||mode!=0||!slot(f)||!ready(f)||!nativeAim(f))return true;
        var ep=TensuraStorages.getExistenceFrom(a);if(ep==null)return true;
        double mp=ep.getMagicule(),ap=ep.getAura();
        f.billed=!stock.getAsBoolean()&&TensuraStorages.getExistenceFrom(a)==ep
            &&Math.abs(mp-ep.getMagicule()-MP)<1e-6D&&ep.getAura()==ap;
        return !f.billed;
    }
    public static boolean enqueue(List<?> list,Object o,LivingEntity a,float raw,boolean blue,BooleanSupplier stock){
        var f=PRESS.get();if(f==null||f.a!=a)return stock.getAsBoolean();
        if(!f.billed||!f.entered||f.task!=null||list!=ScopedSunCircleAccess.aci$tasks()|| !(o instanceof Task q)
            ||q.aci$owner()!=f.a||q.aci$level()!=f.w||q.aci$age()!=0||q.aci$ring()!=null||q.aci$target()!=null
            ||q.aci$damage()!=DAMAGE||q.aci$blue()||raw!=DAMAGE||blue||!residentPair(f)||!slot(f)
            ||!nativeShape(f)||!burnable(f)||!nativeAim(f))throw new Decline();
        f.task=q;f.added=stock.getAsBoolean();
        if(!f.added)throw new Decline();
        return true;
    }
    private static boolean live(Flow f,Task q){
        return f.ticking&&ROWS.get(q)==f&&CASTS.get(f.a)==f&&f.task==q&&q.aci$level()==f.w&&q.aci$owner()==f.a
            &&f.w.getGameTime()==f.tick&&residentPair(f)&&q.aci$age()==f.age&&q.aci$damage()==DAMAGE&&!q.aci$blue()
            &&!f.finished;
    }
    private static boolean exactRing(Flow f){
        return f.ring!=null&&f.task.aci$ring()==f.ring&&!f.ring.isRemoved()&&f.ring.level()==f.w
            &&f.w.getEntity(f.ring.getUUID())==f.ring&&f.w.getEntity(f.ring.getId())==f.ring
            &&f.ring.getClass()==SunWheelVfxEntity.class&&f.ring.getKind()==0&&!f.ring.isBlue()&&f.ring.getLife()==-1;
    }
    public static boolean tick(Object q0,BooleanSupplier stock){
        if(!(q0 instanceof Task q)||ROWS.get(q)==null)return stock.getAsBoolean();
        var f=ROWS.get(q);
        if(!f.w.getServer().isSameThread())return false;
        if(TICK.get()!=null||!residentPair(f)||q.aci$age()<0||q.aci$age()>=LIFETIME
            ||f.w.getGameTime()-f.born>LIFETIME+2L||f.tick>=f.w.getGameTime()||!burnable(f)||f.t.getHealth()<=DAMAGE+BURN/20F
            ||q.aci$age()>0&&!exactRing(f)){erase(f);return true;}
        f.age=q.aci$age()+1;f.tick=f.w.getGameTime();f.scan=f.contact=f.hurt=f.realDamage=f.ignited=false;
        if(f.age<=CHARGE){
            face(f);var axis=f.a.getLookAngle().multiply(1D,0D,1D).normalize();
            f.next=f.a.position().add(0D,f.a.getBbHeight()*.62D,0D).subtract(axis.scale(.75D));f.dir=axis;
            if(!open(f,f.a.position().add(0D,f.a.getBbHeight()*.62D,0D),f.next,1.3D)||!nativeAim(f)){erase(f);return true;}
        }else{
            if(q.aci$target()!=f.t||!finite(q.aci$pos())||!finite(q.aci$dir())){erase(f);return true;}
            var desired=f.t.getBoundingBox().getCenter().subtract(q.aci$pos()).normalize();
            f.dir=q.aci$dir().add(desired.subtract(q.aci$dir()).scale(.25D)).normalize();
            f.from=q.aci$pos();f.next=f.from.add(f.dir.scale(SPEED));
            if(!open(f,f.from,f.next,1.3D)){erase(f);return true;}
        }
        f.ticking=true;TICK.set(f);boolean keep=false;
        try{
            boolean done=stock.getAsBoolean();
            if(q.aci$age()!=f.age||f.age==CHARGE&&(q.aci$target()!=f.t||!same(q.aci$pos(),f.next))
                ||f.age>CHARGE&&(!same(q.aci$pos(),f.next)||!same(q.aci$dir(),f.dir)||!f.scan)
                ||!done&&!exactRing(f))return true;
            if(done&&f.realDamage)Combat.directOutcome(f.a,f.t,ID,true);
            keep=!done;return done;
        }catch(Decline invalid){return true;}
        finally{TICK.remove();f.ticking=false;if(!keep){f.finished=true;erase(f);}}
    }
    private static void erase(Flow f){
        CASTS.remove(f.a,f);
        if(f.task!=null){ROWS.remove(f.task,f);if(f.added)ScopedSunCircleAccess.aci$tasks().removeIf(q->q==f.task);}
        if(f.ring!=null&&f.ring.level()==f.w&&!f.ring.isRemoved()&&f.w.getEntity(f.ring.getUUID())==f.ring)f.ring.discard();
    }
    public static LivingEntity select(LivingEntity a,double range,Supplier<LivingEntity> stock){
        var f=TICK.get();if(f==null||a!=f.a)return stock.get();
        if(!live(f,f.task)||f.age!=CHARGE||range!=RAY||!exactRing(f))throw new Decline();
        var t=stock.get();if(t!=f.t)throw new Decline();return t;
    }
    public static <T> T visual(Object row,int kind,Supplier<T> stock){
        if(!(row instanceof Task q)||ROWS.get(q)==null)return stock.get();
        var f=ROWS.get(q);
        if(f!=TICK.get()||VFX.get()!=null||!live(f,q)
            ||(kind==0?(f.age!=1||f.ring!=null):(kind!=4||f.age<=CHARGE||!f.scan)))throw new Decline();
        VFX.set(f);try{return stock.get();}finally{VFX.remove();}
    }
    public static boolean spawn(Level w,Entity e,int kind,Supplier<Boolean> stock){
        var f=VFX.get();if(f==null)return stock.get();
        if(!live(f,f.task)||w!=f.w||!(e instanceof SunWheelVfxEntity v)||v.getClass()!=SunWheelVfxEntity.class
            ||v.isBlue()||kind!=v.getKind()||!same(v.position(),f.next))throw new Decline();
        if(kind==0){
            if(f.age!=1||f.ring!=null||f.enteredVfx||v.getLife()!=-1)throw new Decline();
            f.enteredVfx=true;
        }else if(kind!=4||f.age<=CHARGE||!f.scan||v.getLife()!=14)throw new Decline();
        boolean inserted=stock.get();
        if(kind==0){
            if(!inserted||v.isRemoved()||v.level()!=f.w||f.w.getEntity(v.getUUID())!=v||f.w.getEntity(v.getId())!=v)throw new Decline();
            f.ring=v;
        }
        return inserted;
    }
    public static <E extends Entity> List<E> scan(Object row,ServerLevel w,Class<E> type,AABB box,Supplier<List<E>> stock){
        if(!(row instanceof Task q)||ROWS.get(q)==null)return stock.get();
        var f=ROWS.get(q);
        if(f!=TICK.get()||!live(f,q)||f.scan||f.age<=CHARGE||w!=f.w||type!=LivingEntity.class||!exactRing(f)
            ||!box.equals(new AABB(f.next,f.next).inflate(1.3D))||!loaded(w,box))throw new Decline();
        var hits=stock.get();if(!hits.isEmpty()&&(hits.size()!=1||hits.getFirst()!=f.t))throw new Decline();
        f.scan=true;f.contact=!hits.isEmpty();return hits;
    }
    public static void strike(Object row,LivingEntity a,LivingEntity t,float n,Runnable stock){
        if(!(row instanceof Task q)||ROWS.get(q)==null){stock.run();return;}
        var f=ROWS.get(q);
        if(f!=TICK.get()||!live(f,q)||!f.scan||!f.contact||f.hurt||a!=f.a||t!=f.t||n!=DAMAGE||!burnable(f))throw new Decline();
        stock.run();
    }
    private static boolean impact(Flow f){return live(f,f.task)&&f.scan&&f.contact&&burnable(f)&&!f.ignited
        &&f.t.getBoundingBox().intersects(new AABB(f.next,f.next).inflate(1.3D));}
    public static boolean raw(LivingEntity a,LivingEntity t,DamageSource d,float n,BooleanSupplier stock){
        var f=TICK.get();if(f==null||a!=f.a)return stock.getAsBoolean();
        if(!impact(f)||f.hurt||f.raw!=null||t!=f.t||n!=DAMAGE||!d.is(TensuraDamageTypes.FIRE_ELEMENTAL)
            ||d.getDirectEntity()!=a||d.getEntity()!=a||!(d instanceof TensuraDamageSource ts)||ts.tensura$getAbilityInstance()!=null)return false;
        f.raw=d;f.hurt=true;float hp=t.getHealth();
        try{
            boolean ok=ScopedNativePegasusContactFrame.externalNonlethal(t,d,a,n,()->f.raw==d&&impact(f),stock);
            f.realDamage=ok&&t.getHealth()<hp;return ok;
        }finally{f.raw=null;}
    }
    public static boolean blocked(LivingEntity t,DamageSource d){var f=TICK.get();return f!=null&&f.raw==d&&d!=null&&(t!=f.t||!impact(f));}
    public static void ignite(LivingEntity a,LivingEntity t,float seconds,Runnable stock){
        var f=TICK.get();if(f==null||a!=f.a){stock.run();return;}
        if(t!=f.t||seconds!=3F||!f.hurt||!impact(f))return;
        f.burnAt=f.tick;BURNS.put(f.a,f);
        ScopedFlameBurn.nativeIgnition(f,t,BURN,()->burnLive(f),stock);
        f.ignited=t.getRemainingFireTicks()==BURN&&BURNS.get(f.a)==f;
        if(!f.ignited)BURNS.remove(f.a,f);
    }
    private static boolean burnLive(Flow f){
        return BURNS.get(f.a)==f&&residentPair(f)&&f.w.getGameTime()>=f.burnAt&&f.w.getGameTime()-f.burnAt<BURN;
    }
    static boolean ownBurn(Object body,Entity t){return body instanceof Flow f&&t==f.t&&burnLive(f);}
    static void leave(EntityLeaveLevelEvent e){
        if(!(e.getLevel() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        for(var f:List.copyOf(ROWS.values()))if(f.w==w&&(e.getEntity()==f.a||e.getEntity()==f.t))f.revoked=true;
        for(var f:List.copyOf(BURNS.values()))if(f.w==w&&(e.getEntity()==f.a||e.getEntity()==f.t))revoke(f);
    }
    private static void revoke(Flow f){BURNS.remove(f.a,f);ScopedFlameBurn.revokeByBody(f);}
    static void sweep(net.neoforged.neoforge.event.tick.ServerTickEvent.Post e){
        for(var f:List.copyOf(ROWS.values()))if(f.w.getServer()==e.getServer()&&(f.revoked||f.w.getGameTime()>f.born+LIFETIME+2L))erase(f);
        for(var f:List.copyOf(BURNS.values()))if(f.w.getServer()==e.getServer()&&!burnLive(f))revoke(f);
    }
    static void stopped(ServerStoppedEvent e){
        for(var f:List.copyOf(ROWS.values()))if(f.w.getServer()==e.getServer())erase(f);
        for(var f:List.copyOf(BURNS.values()))if(f.w.getServer()==e.getServer())revoke(f);
    }
}
