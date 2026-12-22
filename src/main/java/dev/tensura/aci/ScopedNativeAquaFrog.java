package dev.tensura.aci;

import io.github.manasmods.tensura.damage.TensuraDamageSource;

import io.github.manasmods.tensura.effect.template.TensuraMobEffectInstance;

import net.minecraft.world.entity.projectile.Projectile;

import io.github.manasmods.tensura.entity.projectile.TensuraFlyingProjectile;

import io.github.manasmods.tensura.entity.TensuraProjectile;

import dev.tensura.aci.mixin.ScopedNativePegasusContactFrame;
import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.skill.api.ManasSkill;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.EntityEvents.ProjectileHitResult;
import io.github.manasmods.tensura.ability.SkillUtils;
import io.github.manasmods.tensura.ability.magic.Element;
import io.github.manasmods.tensura.ability.magic.spiritual.SpiritualMagic.SpiritLevel;
import io.github.manasmods.tensura.config.entity.ProjectileConfig;
import io.github.manasmods.tensura.damage.TensuraDamageHelper;
import io.github.manasmods.tensura.damage.TensuraDamageTypes;
import io.github.manasmods.tensura.entity.monster.AquaFrogEntity;
import io.github.manasmods.tensura.entity.monster.GreaterDaemonEntity;
import io.github.manasmods.tensura.entity.projectile.magic.PoisonBallProjectile;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import io.github.manasmods.tensura.registry.skill.CommonSkills;
import io.github.manasmods.tensura.registry.skill.ExtraSkills;
import io.github.manasmods.tensura.storage.TensuraStorages;
import java.lang.ref.WeakReference;
import java.util.*;
import java.util.function.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/** Scoped water Medium Elemental: live native AquaFrog, not a scripted pet or poison proxy. */
public final class ScopedNativeAquaFrog {
    public static final String KIND="io.github.manasmods.tensura.entity.monster.AquaFrogEntity";
    public static final String SKILL="io.github.manasmods.tensura.ability.magic.summon.SummonMediumElementalMagic";
    private static final String SHOT="tensura_aci_native_frog_poisonball_v1";
    static final int WATER=3;
    private static final class Profile {
        static final boolean EXACT=OfflinePackProjectileProfile.matchesManifest("/aci/profiles/skeleton-250.sha256",68);
    }
    private static final int MAX_FLIGHTS=24,MAX_STATUS=48;
    private static final WeakHashMap<PoisonBallProjectile,Flight> FLIGHTS=new WeakHashMap<>();
    private static final IdentityHashMap<MobEffectInstance,Dose> DOSES=new IdentityHashMap<>();
    private static final ThreadLocal<Fight> LAUNCH=new ThreadLocal<>(),BITE=new ThreadLocal<>(),RETALIATE=new ThreadLocal<>();
    private static final ThreadLocal<Flight> FLOW=new ThreadLocal<>();
    private static final ThreadLocal<Offer> OFFER=new ThreadLocal<>();
    private static final class Stop extends RuntimeException { Stop(){super(null,null,false,false);} }
    private static final Stop STOP=new Stop();
    private static final class Fight {
        final AquaFrogEntity body;final LivingEntity foe;final ServerLevel world;final float hp;
        final DamageSource incoming;
        boolean inserted,landed,offered;
        BooleanSupplier terminal;
        Fight(AquaFrogEntity a,LivingEntity t,DamageSource d){
            body=a;foe=t;world=(ServerLevel)a.level();hp=d==null?t.getHealth():a.getHealth();incoming=d;
        }
    }
    private static final class Flight {
        final PoisonBallProjectile body;final WeakReference<AquaFrogEntity> frog;final WeakReference<LivingEntity> foe;
        final ServerLevel world;final float damage;
        boolean inserted,nativeRemoval;int frameAge=-1;
        LivingEntity direct,rosterFoe;
        EntityHitResult entityHit;BlockHitResult blockHit;BlockState hitBlock;
        boolean roster,aggro,areaOffered,directOffered,directDamaged;
        Flight(PoisonBallProjectile p,Fight f){
            body=p;frog=new WeakReference<>(f.body);foe=new WeakReference<>(f.foe);world=f.world;damage=p.getDamage();
        }
        void next(){
            frameAge=body.getAge();direct=null;rosterFoe=null;entityHit=null;blockHit=null;hitBlock=null;
            roster=aggro=areaOffered=directOffered=directDamaged=false;
        }
    }
    private static final class Dose {
        final WeakReference<AquaFrogEntity> body;final WeakReference<LivingEntity> foe;final ServerLevel world;
        final UUID id;BooleanSupplier terminal;
        Dose(Offer f){
            body=new WeakReference<>(f.a);foe=new WeakReference<>(f.t);world=(ServerLevel)f.t.level();id=f.a.getUUID();
            var dead=RETALIATE.get();if(dead!=null&&dead.body==f.a&&dead.foe==f.t)terminal=dead.terminal;
        }
    }
    private static final class Offer {
        final AquaFrogEntity a;final LivingEntity t;final MobEffectInstance e,old;
        final Entity nativeEventSource;final ManasSkill ability;final int amp;final BooleanSupplier authority;
        boolean entered,committed;
        Offer(AquaFrogEntity a,LivingEntity t,MobEffectInstance e,Entity source,ManasSkill ability,int amp,BooleanSupplier authority){
            this.a=a;this.t=t;this.e=e;old=t.getEffect(fatal());nativeEventSource=source;this.ability=ability;this.amp=amp;this.authority=authority;
        }
    }
    private ScopedNativeAquaFrog(){}
    private static boolean main(Level w){return w instanceof ServerLevel s&&s.getServer().isSameThread();}
    public static boolean frog(Entity a){return a!=null&&a.getClass()==AquaFrogEntity.class&&ScopedNativeSummons.marked(a);}
    public static boolean shot(Entity p){return p!=null&&p.getClass()==PoisonBallProjectile.class&&p.level() instanceof ServerLevel&&p.getPersistentData().getBoolean(SHOT);}
    static boolean qualified(Mob a,ManasSkillInstance i){
        if(a.getClass()!=GreaterDaemonEntity.class&&a.getClass()!=io.github.manasmods.tensura.entity.monster.GoblinEntity.class)return false;
        if(!Settings.scopedNativeAquaFrog||!Profile.EXACT||i==null||!i.getSkill().getClass().getName().equals(SKILL))return false;
        var spirit=TensuraStorages.getSpiritFrom(a);
        // Enroll the intact real contract only. No SpiritTamed tag writes, spell grants or mode substitution.
        return spirit!=null&&spirit.getSpiritLevelId(Element.WATER)>=SpiritLevel.MEDIUM.getId();
    }
    private static ManasSkill water(){return ExtraSkills.WATER_MANIPULATION.get();}
    private static ManasSkill poison(){return CommonSkills.POISON.get();}
    private static Holder<MobEffect> fatal(){return TensuraMobEffects.getReference(TensuraMobEffects.FATAL_POISON);}
    static boolean bodyShape(Mob a){
        return a.getClass()==AquaFrogEntity.class&&a instanceof AquaFrogEntity p&&!p.isKermit()&&!p.hasCustomName()
            &&p.getSpiritLevel()==SpiritLevel.MEDIUM&&p.getElemental()==Element.WATER
            &&p.getAttributeBaseValue(Attributes.MAX_HEALTH)==50D&&p.getAttributeBaseValue(Attributes.ATTACK_DAMAGE)==15D
            &&p.getMaxHealth()==50F&&p.getMainHandItem().isEmpty()&&p.getOffhandItem().isEmpty();
    }
    static boolean nativeBody(Mob a){
        return bodyShape(a)&&SkillUtils.getSkillOrNull(a,water())!=null&&SkillUtils.getSkillOrNull(a,poison())!=null;
    }
    private static boolean loaded(ServerLevel w,AABB b){return w.getWorldBorder().isWithinBounds(b)
        &&w.hasChunksAt(BlockPos.containing(b.minX,b.minY,b.minZ),BlockPos.containing(b.maxX,b.maxY,b.maxZ));}
    private static boolean finite(Vec3 p){return p!=null&&Double.isFinite(p.x)&&Double.isFinite(p.y)&&Double.isFinite(p.z);}
    private static boolean bound(AquaFrogEntity p,LivingEntity t){
        return p!=null&&t!=null&&main(p.level())&&frog(p)&&nativeBody(p)
            &&ScopedNativeSummons.liveContact(p,t)&&!p.isInvulnerable()&&!t.isInvulnerable()
            &&!t.isOnFire()&&!t.isInLiquid()&&ScopedNuclearProtection.clear(t);
    }
    private static boolean defense(Fight x){
        return x!=null&&frog(x.body)&&x.foe!=null&&nativeBody(x.body)&&ScopedNativeSummons.allowTarget(x.body,x.foe)
            &&(x.body.getTarget()==null||x.body.getTarget()==x.foe)&&x.incoming!=null
            &&x.incoming.getEntity()==x.foe&&x.incoming.getDirectEntity()==x.foe
            &&x.incoming.is(DamageTypes.MOB_ATTACK)&&TensuraDamageHelper.isPhysicalAttack(x.incoming)
            &&!x.foe.isAlliedTo(x.body)&&x.body.distanceToSqr(x.foe)<=16D&&x.foe.hasLineOfSight(x.body)
            &&!x.foe.isOnFire()&&!x.foe.isInvulnerable()&&ScopedNuclearProtection.clear(x.foe);
    }
    private static boolean effect(MobEffectInstance e,int amp){
        return e!=null&&e.is(fatal())&&e.getDuration()==200&&e.getAmplifier()==amp&&e.isAmbient()&&!e.isVisible()&&e.showIcon();
    }
    private static boolean shape(Flight f){
        var p=f.body;var a=f.frog.get();var i=p.getSkill();
        return a!=null&&p.getOwner()==a&&p.getMode()==0&&p.getSize()==1.75F&&p.getLife()==100&&p.getDelayTick()==0
            &&p.getElement()==Element.WATER&&p.isElementalAttack()&&p.getExplosionRadius()==0F&&p.getHitRadius()==0F
            &&!p.isIgnoreInvulnerabilityOnHit()&&p.getArmorHurt()==0&&p.getBurnTicks()==0&&p.getKnockForce()==0F&&p.getSecondaryDamage()==0F&&!p.isPiercingEntity()&&!p.isPiercingBlock()
            &&p.getApCost()==0D&&p.getMpCost()==0D&&p.getEffectRange()==2F&&effect(p.getMobEffect(),1)
            &&i!=null&&i.getSkill()==water()&&p.getDamage()==f.damage&&f.damage==15F;
    }
    public static void fire(AquaFrogEntity a,LivingEntity t,Runnable stock){
        if(!frog(a)){stock.run();return;}
        var config=ConfigRegistry.getConfig(ProjectileConfig.class);
        if(!bound(a,t)||LAUNCH.get()!=null||FLIGHTS.size()>=MAX_FLIGHTS||config==null||config.projectileDespawnTick!=100
            ||!a.hasLineOfSight(t)||a.distanceToSqr(t)<25D||a.distanceToSqr(t)>256D||!ready(a,t))return;
        var f=new Fight(a,t,null);LAUNCH.set(f);
        try{stock.run();}catch(Stop e){if(e!=STOP)throw e;}finally{LAUNCH.remove();}
    }
    public static boolean nativeSpit(AquaFrogEntity a){
        if(!frog(a))return true;var f=LAUNCH.get();return f!=null&&f.body==a&&!f.inserted&&bound(a,f.foe);
    }
    public static boolean spawn(AquaFrogEntity a,Level w,Entity raw,BooleanSupplier stock){
        if(!frog(a))return stock.getAsBoolean();
        var x=LAUNCH.get();
        if(x==null||x.inserted||x.body!=a||w!=x.world||raw==null||raw.getClass()!=PoisonBallProjectile.class||!bound(a,x.foe))throw STOP;
        var p=(PoisonBallProjectile)raw;var f=new Flight(p,x);
        if(p.getAge()!=0||!shape(f)||!room(f)||!p.position().closerThan(a.getEyePosition(),2.01D))throw STOP;
        x.inserted=true;p.getPersistentData().putBoolean(SHOT,true);FLIGHTS.put(p,f);
        boolean ok=stock.getAsBoolean()&&w.getEntity(p.getId())==p&&x.world.getEntity(p.getUUID())==p&&bound(a,x.foe)&&shape(f);
        if(!ok){p.discard();throw STOP;}f.inserted=true;return true;
    }
    private static boolean room(Flight f){
        var p=f.body;var a=f.frog.get();var t=f.foe.get();var w=f.world;
        if(p.level()!=w||!main(w)||!bound(a,t)||!finite(p.position())||!finite(p.getDeltaMovement())
            ||p.getDeltaMovement().lengthSqr()>9D||w.getNearestPlayer(p,48D)!=null)return false;
        var sweep=p.getBoundingBox().expandTowards(p.getDeltaMovement()).inflate(2.5D);
        return loaded(w,sweep)&&!w.containsAnyLiquid(sweep)
            &&w.getEntitiesOfClass(LivingEntity.class,sweep,e->e.isAlive()&&e!=a&&e!=t).isEmpty()
            &&!a.isOnFire()&&!t.isOnFire();
    }
    private static boolean authorized(Flight f){
        return f!=null&&f.inserted&&shot(f.body)&&shape(f)&&room(f)
            &&(f.body.isRemoved()?FLOW.get()==f&&f.nativeRemoval&&f.body.getRemovalReason()==Entity.RemovalReason.DISCARDED
                :f.world.getEntity(f.body.getUUID())==f.body);
    }
    private static Flight frame(TensuraProjectile p){
        var f=FLOW.get();return f!=null&&f.body==p&&p.getAge()==f.frameAge&&authorized(f)?f:null;
    }
    public static void flight(TensuraFlyingProjectile p,Runnable stock){
        if(!shot(p)){stock.run();return;}
        var f=FLIGHTS.get(p);
        if(FLOW.get()!=null||!authorized(f)){p.discard();return;}
        FLOW.set(f);
        try{stock.run();}catch(Stop ex){if(ex!=STOP)throw ex;if(!p.isRemoved())p.discard();}
        finally{FLOW.remove();if(p.isRemoved())FLIGHTS.remove(p,f);}
    }
    public static void trajectory(TensuraFlyingProjectile p,Runnable stock){
        if(!shot(p)){stock.run();return;}
        var f=FLOW.get();if(f==null||f.body!=p||!authorized(f))throw STOP;
        f.next();stock.run();
    }
    public static void nativeExpiry(TensuraProjectile p,Runnable stock){
        if(!shot(p)){stock.run();return;}
        var f=FLOW.get();if(f==null||f.body!=p||!authorized(f)||p.getAge()!=p.getLife()+1)throw STOP;
        f.nativeRemoval=true;stock.run();
    }
    public static void nativeDiscard(TensuraFlyingProjectile p,Runnable stock){
        if(!shot(p)){stock.run();return;}
        var f=frame(p);if(f==null||f.direct==null&&f.blockHit==null)throw STOP;
        f.nativeRemoval=true;stock.run();
    }
    public static List<Entity> collisions(Level w,Entity p,AABB box,Supplier<List<Entity>> stock){
        if(!shot(p))return stock.get();var f=frame((TensuraProjectile)p);
        if(f==null||w!=f.world||!loaded(f.world,box))throw STOP;
        var hits=stock.get();
        if(hits.size()>1||hits.stream().anyMatch(e->e!=f.foe.get()))throw STOP;
        return hits;
    }
    private static boolean inertState(BlockState s){
        return s.getFluidState().isEmpty()&&(s.isAir()||s.is(Blocks.STONE)||s.is(Blocks.DIRT)
            ||s.is(Blocks.GRASS_BLOCK)||s.is(Blocks.COBBLESTONE));
    }
    public static void insideBlocks(TensuraFlyingProjectile p,Runnable stock){
        if(!shot(p)){stock.run();return;}var f=frame(p);if(f==null)throw STOP;
        var b=p.getBoundingBox().deflate(1.e-6D);
        if(!loaded(f.world,b))throw STOP;
        for(var pos:BlockPos.betweenClosed(BlockPos.containing(b.minX,b.minY,b.minZ),BlockPos.containing(b.maxX,b.maxY,b.maxZ)))
            if(!inertState(f.world.getBlockState(pos))||f.world.getBlockEntity(pos)!=null)throw STOP;
        stock.run();
    }
    private static BlockState inert(Flight f,BlockHitResult h){
        var w=f.world;var pos=h.getBlockPos();
        if(!w.hasChunkAt(pos)||!w.getWorldBorder().isWithinBounds(pos)||w.getBlockEntity(pos)!=null)return null;
        var s=w.getBlockState(pos);return inertState(s)&&!s.isAir()?s:null;
    }
    public static void nativeEvent(Projectile p,HitResult h,Runnable stock,Supplier<Boolean> cleanDeflection){
        if(!shot(p)){stock.run();return;}
        var f=frame((TensuraProjectile)p);
        if(f==null||h==null)throw STOP;
        if(h instanceof EntityHitResult e){
            if(e.getEntity()!=f.foe.get()||f.entityHit!=null)throw STOP;
            f.entityHit=e;
        }else if(h instanceof BlockHitResult b&&h.getType()==HitResult.Type.BLOCK){
            if(f.blockHit!=null)throw STOP;
            f.blockHit=b;f.hitBlock=inert(f,b);if(f.hitBlock==null)throw STOP;
        }else throw STOP;
        stock.run();
        if(frame((TensuraProjectile)p)!=f||!cleanDeflection.get())throw STOP;
    }
    public static void contact(TensuraFlyingProjectile p,EntityHitResult h,ProjectileHitResult r,Runnable stock){
        if(!shot(p)){stock.run();return;}
        var f=frame(p);
        if(f==null&&FLOW.get()==null)return;
        if(f==null||f.entityHit!=h||f.foe.get()!=h.getEntity()||f.direct!=null)throw STOP;
        if(r==ProjectileHitResult.PASS){stock.run();return;}
        f.direct=f.foe.get();
        try{stock.run();}finally{f.direct=null;}
    }
    public static void terminal(TensuraFlyingProjectile p,BlockHitResult h,Runnable stock){
        if(!shot(p)){stock.run();return;}
        var f=frame(p);
        if(f==null&&FLOW.get()==null)return;
        if(f==null||f.blockHit!=h||f.hitBlock==null||f.hitBlock!=inert(f,h)
            ||f.world.getEntitiesOfClass(LivingEntity.class,p.getBoundingBox().inflate(2D),Entity::isOnFire).size()!=0)throw STOP;
        stock.run(); // original empty extinguish pass and native block/discard/particles
    }
    public static boolean waterHit(TensuraProjectile p,Entity raw,DamageSource d,float amount,BooleanSupplier stock){
        if(!shot(p))return stock.getAsBoolean();var f=frame(p);
        if(f==null||f.direct!=raw||!(raw instanceof LivingEntity t)||f.directDamaged||amount!=f.damage||d==null
            ||!d.is(TensuraDamageTypes.WATER_ELEMENTAL)||d.getEntity()!=f.frog.get()||d.getDirectEntity()!=p
            ||((TensuraDamageSource)(Object)d).tensura$getAbilityMode()!=0||((TensuraDamageSource)(Object)d).tensura$getAbilityInstance()==null||((TensuraDamageSource)(Object)d).tensura$getAbilityInstance().getSkill()!=water())return false;
        f.directDamaged=true;float before=t.getHealth();
        boolean ok=ScopedNativePegasusContactFrame.frogBall(t,d,f.frog.get(),p,amount,()->frame(p)==f&&f.direct==t,stock);
        if(ok)ScopedNativeSummons.observeNativeContact(f.frog.get(),t,before);
        return ok;
    }
    public static <T extends Entity> List<T> roster(TensuraProjectile p,Level world,Class<T> type,AABB box,Supplier<List<T>> stock){
        if(!shot(p))return stock.get();var f=frame(p);
        if(f==null||f.roster||f.world!=world||type!=LivingEntity.class||!box.equals(p.getBoundingBox().inflate(2D)))throw STOP;
        var hits=stock.get();var a=f.frog.get();var t=f.foe.get();
        for(T e:hits)if(e!=t)throw STOP; // retain the entire real native roster or decline it
        f.roster=true;f.rosterFoe=hits.isEmpty()?null:t;return hits;
    }
    public static void aggro(TensuraProjectile p,LivingEntity t,LivingEntity source,Runnable stock){
        if(!shot(p)){stock.run();return;}var f=frame(p);
        if(f==null||!f.roster||f.aggro||f.rosterFoe!=t||f.frog.get()!=source||!ready((AquaFrogEntity)source,t))throw STOP;
        f.aggro=true;stock.run();
        if(t.getLastHurtByMob()!=source)throw STOP;
        ScopedNativeSummons.observeNativeFrogAggro(source,t);
    }
    public static boolean waterPoison(TensuraProjectile p,LivingEntity t,MobEffectInstance e,Entity source,
            ManasSkill skill,int mode,boolean area,BooleanSupplier stock){
        if(!shot(p))return stock.getAsBoolean();var f=frame(p);
        if(f==null||f.frog.get()!=source||f.foe.get()!=t||skill!=water()||mode!=0)return false;
        if(area){if(!f.aggro||f.rosterFoe!=t||f.areaOffered)return false;f.areaOffered=true;}
        else {if(f.direct!=t||f.directOffered||!f.directDamaged)return false;f.directOffered=true;}
        return offer(f.frog.get(),t,e,source,skill,1,()->frame(p)==f&&(area?f.aggro&&f.rosterFoe==t:f.direct==t),stock);
    }
    public static boolean bite(AquaFrogEntity a,Entity raw,BooleanSupplier stock){
        if(!frog(a))return stock.getAsBoolean();
        if(!(raw instanceof LivingEntity t)||!bound(a,t)||BITE.get()!=null||!ready(a,t)||!a.isWithinMeleeAttackRange(t))return false;
        var f=new Fight(a,t,null);BITE.set(f);
        try{return stock.getAsBoolean();}finally{BITE.remove();}
    }
    public static boolean biteContact(AquaFrogEntity p,Entity raw,BooleanSupplier stock){
        if(!frog(p))return stock.getAsBoolean();
        var f=BITE.get();if(f==null||f.body!=p||raw!=f.foe||!bound(p,f.foe))return false;
        boolean ok=stock.getAsBoolean();
        f.landed=ok&&f.foe.getHealth()<f.hp&&f.foe.getLastHurtByMob()==p;
        return ok;
    }
    public static boolean defend(AquaFrogEntity a,DamageSource source,float amount,BooleanSupplier stock){
        if(!frog(a)||!(source.getDirectEntity() instanceof LivingEntity t)||RETALIATE.get()!=null)return stock.getAsBoolean();
        var f=new Fight(a,t,source);
        if(!defense(f)||!Float.isFinite(amount)||amount<=0F||!ready(a,t))return stock.getAsBoolean();
        RETALIATE.set(f);try{return stock.getAsBoolean();}finally{RETALIATE.remove();}
    }
    private static void continueDoses(AquaFrogEntity a,LivingEntity t,BooleanSupplier checked){
        if(checked==null||!checked.getAsBoolean())return;
        for(var entry:DOSES.entrySet()){
            var d=entry.getValue();
            if(d.body.get()==a&&d.foe.get()==t&&t.getEffect(fatal())==entry.getKey())d.terminal=checked;
        }
    }
    public static boolean trueIntake(AquaFrogEntity a,DamageSource source,float amount,BooleanSupplier stock){
        var f=RETALIATE.get();
        if(!frog(a)||f==null||f.body!=a||f.incoming!=source||!defense(f))return stock.getAsBoolean();
        var terminal=ScopedNativeSummons.frogTerminal(a,f.foe,false);
        boolean result=stock.getAsBoolean();
        f.landed=result&&a.getHealth()<f.hp;
        if(f.landed&&a.isDeadOrDying()&&a.getHealth()<=0F&&terminal!=null&&terminal.getAsBoolean()){
            f.terminal=terminal;continueDoses(a,f.foe,terminal);
        }
        return result;
    }
    public static boolean nativeSummonEnd(LivingEntity raw,DamageSource source,float amount,BooleanSupplier stock){
        if(!frog(raw)||source==null||!source.is(TensuraDamageTypes.ENERGY_DRAIN)||source.getEntity()!=null||source.getDirectEntity()!=null
            ||!((TensuraDamageSource)(Object)source).tensura$isNotActualDeath()||!"tensura.summon.end".equals(((TensuraDamageSource)(Object)source).tensura$getCustomMessage())||amount!=raw.getMaxHealth())return stock.getAsBoolean();
        var a=(AquaFrogEntity)raw;var original=ScopedNativeSummons.frogOriginal(a);
        var terminal=original==null?null:ScopedNativeSummons.frogTerminal(a,original,true);
        float before=a.getHealth();boolean result=stock.getAsBoolean();
        if(result&&before>0F&&a.getHealth()<=0F&&a.isDeadOrDying()&&terminal!=null)continueDoses(a,original,terminal);
        return result;
    }
    public static boolean contactPoison(AquaFrogEntity p,LivingEntity t,MobEffectInstance e,UUID source,ManasSkill ability,
            int mode,boolean bite,BooleanSupplier stock){
        if(!frog(p))return stock.getAsBoolean();var f=(bite?BITE:RETALIATE).get();
        if(f==null||f.body!=p||f.foe!=t||f.offered||!p.getUUID().equals(source)||ability!=poison()||mode!=0)return false;
        BooleanSupplier now=bite?()->f.landed&&bound(p,t)&&t.getLastHurtByMob()==p&&t.getLastHurtByMobTimestamp()==t.tickCount
            :()->f.landed&&(defense(f)||f.terminal!=null&&f.terminal.getAsBoolean())&&p.getHealth()<f.hp;
        if(!now.getAsBoolean())return false;
        f.offered=true;return offer(p,t,e,null,ability,bite?2:1,now,stock);
    }
    public static boolean leap(Mob mob,LivingEntity t,double x,double y,double z){
        if(!frog(mob))return true;
        var a=(AquaFrogEntity)mob;var v=new Vec3(x,y,z);
        if(!bound(a,t)||!a.onGround()||!finite(v)||v.lengthSqr()>4D||y<0D)return false;
        var w=(ServerLevel)a.level();var b=a.getBoundingBox().expandTowards(v.scale(3D)).inflate(.3D);
        return loaded(w,b)&&!w.containsAnyLiquid(b)&&w.getEntitiesOfClass(LivingEntity.class,b,e->e!=a&&e!=t&&e.isAlive()).isEmpty();
    }
    private static boolean ready(AquaFrogEntity a,LivingEntity t){
        var e=t.getEffect(fatal());var d=DOSES.get(e);
        return e==null?DOSES.size()<MAX_STATUS:d!=null&&d.body.get()==a&&d.foe.get()==t&&source(e,a);
    }
    private static boolean source(MobEffectInstance e,AquaFrogEntity a){return source(e,a.getUUID());}
    private static boolean source(MobEffectInstance e,UUID a){
        var slot=((TensuraMobEffectInstance)(Object)e).tensura$getSourceAbility();
        return a.equals(((TensuraMobEffectInstance)(Object)e).tensura$getSource())&&slot!=null&&slot.getMode()==0&&(slot.getSkill()==poison()||slot.getSkill()==water());
    }
    private static boolean received(Offer f){
        return f!=null&&f.authority.getAsBoolean()&&f.t.getEffect(fatal())==f.old&&ready(f.a,f.t)&&effect(f.e,f.amp)
            &&source(f.e,f.a)&&((TensuraMobEffectInstance)(Object)f.e).tensura$getSourceAbility().getSkill()==f.ability;
    }
    private static boolean offer(AquaFrogEntity a,LivingEntity t,MobEffectInstance e,Entity addSource,
            ManasSkill ability,int amp,BooleanSupplier auth,BooleanSupplier stock){
        if(OFFER.get()!=null||!auth.getAsBoolean()||!effect(e,amp)||!ready(a,t))return false;
        var f=new Offer(a,t,e,addSource,ability,amp,auth);OFFER.set(f);
        try{return stock.getAsBoolean();}finally{OFFER.remove();}
    }
    public static boolean scopedOffer(MobEffectInstance e){var f=OFFER.get();return f!=null&&f.e==e;}
    public static boolean statusHead(LivingEntity t,MobEffectInstance e,Entity source){
        var f=OFFER.get();if(!scopedOffer(e))return true;
        if(f.entered||f.t!=t||f.nativeEventSource!=source||!received(f))return false;
        f.entered=true;return true;
    }
    public static boolean statusPut(LivingEntity t,MobEffectInstance e){
        var f=OFFER.get();if(!scopedOffer(e))return true;
        if(!f.entered||f.committed||f.t!=t||f.old!=null||!received(f))return false;
        f.committed=true;DOSES.put(e,new Dose(f));return true;
    }
    private static MobEffectInstance hidden(MobEffectInstance e){return ((ScopedNativeBasilisk.Hidden)(Object)e).aci$basiliskHidden();}
    public static boolean statusUpdate(LivingEntity t,MobEffectInstance old,MobEffectInstance e,BooleanSupplier stock){
        if(!main(t.level()))return stock.getAsBoolean();
        var d=DOSES.get(old);
        if(scopedOffer(e)){
            var f=OFFER.get();
            if(!f.entered||f.committed||f.t!=t||f.old!=old||d==null||d.body.get()!=f.a||!received(f))return false;
            f.committed=true;boolean ok=stock.getAsBoolean();
            // Keep native vanilla amplifier refresh/hidden downgrade semantics, no direct effect writes.
            return ok;
        }
        if(d==null||d.foe.get()!=t||t.getEffect(fatal())!=old)return stock.getAsBoolean();
        int amp=old.getAmplifier(),duration=old.getDuration();var previous=hidden(old);var owner=d.body.get();
        var previousId=((TensuraMobEffectInstance)(Object)old).tensura$getSource();var previousSlot=((TensuraMobEffectInstance)(Object)old).tensura$getSourceAbility();
        boolean result=stock.getAsBoolean();
        if(result&&(old.getAmplifier()!=amp||old.getDuration()!=duration||!Objects.equals(previousId,((TensuraMobEffectInstance)(Object)old).tensura$getSource())||previousSlot!=((TensuraMobEffectInstance)(Object)old).tensura$getSourceAbility())){
            var copy=hidden(old);
            if(copy!=null&&copy!=previous&&old.getAmplifier()>amp&&copy.is(fatal())&&copy.getAmplifier()==amp
                &&copy.getDuration()==duration&&hidden(copy)==previous&&owner!=null&&Objects.equals(previousId,owner.getUUID()))
                ((ScopedNativeBasilisk.Hidden)(Object)old).aci$basiliskHidden(stripOwnHidden(previous,owner));
            DOSES.remove(old,d);
        }
        return result;
    }
    private static MobEffectInstance stripOwnHidden(MobEffectInstance e,AquaFrogEntity a){
        int n=0;while(e!=null&&a!=null&&source(e,a)&&n++<8)e=hidden(e);return e;
    }
    public static void replaced(LivingEntity t,MobEffectInstance old,MobEffectInstance next){
        if(!main(t.level())||old==next)return;var d=DOSES.get(old);if(d!=null&&d.foe.get()==t)DOSES.remove(old,d);
    }
    public static boolean save(LivingEntity t,MobEffectInstance e){
        if(!(t.level() instanceof ServerLevel w)||!main(w)||!e.is(fatal()))return true;
        var l=DOSES.get(e);return (l==null||l.foe.get()!=t)&&(((TensuraMobEffectInstance)(Object)e).tensura$getSource()==null||!frog(w.getEntity(((TensuraMobEffectInstance)(Object)e).tensura$getSource())));
    }
    public static boolean pulse(LivingEntity t,DamageSource d,float amount,BooleanSupplier stock){
        if(!main(t.level()))return stock.getAsBoolean();
        var e=t.getEffect(fatal());var mark=DOSES.get(e);
        if(mark==null)return d==null||!frog(d.getEntity())||!d.is(TensuraDamageTypes.FATAL_POISON)?stock.getAsBoolean():false;
        var a=mark.body.get();
        BooleanSupplier now=()->t==mark.foe.get()&&t.level()==mark.world&&t.getEffect(fatal())==e&&DOSES.get(e)==mark
            &&source(e,mark.id)&&e.getDuration()>0&&(a!=null&&bound(a,t)||mark.terminal!=null&&mark.terminal.getAsBoolean());
        if(!now.getAsBoolean()||d==null||!d.is(TensuraDamageTypes.FATAL_POISON)||!((TensuraDamageSource)(Object)d).tensura$isDodgeBypass()||((TensuraDamageSource)(Object)d).tensura$getAbilityMode()!=0
            ||((TensuraDamageSource)(Object)d).tensura$getAbilityInstance()==null||((TensuraDamageSource)(Object)d).tensura$getAbilityInstance().getSkill()!=((TensuraMobEffectInstance)(Object)e).tensura$getSourceAbility().getSkill()
            ||e.getAmplifier()!=1&&e.getAmplifier()!=2||amount!=2F*(e.getAmplifier()+1))return false;
        var resolved=mark.world.getEntity(mark.id);
        if(resolved==null)return mark.terminal!=null&&d.getEntity()==null&&d.getDirectEntity()==null
            &&ScopedNativePegasusContactFrame.frogResidue(t,d,amount,now,stock);
        return resolved==a&&d.getDirectEntity()==a&&d.getEntity()==a&&ScopedNativePegasusContactFrame.external(t,d,a,amount,now,stock);
    }
    static void tick(EntityTickEvent.Pre e){
        if(e.getEntity() instanceof LivingEntity t&&main(t.level())&&!DOSES.isEmpty())
            DOSES.entrySet().removeIf(x->x.getValue().foe.get()==null||x.getValue().foe.get()==t&&t.getEffect(fatal())!=x.getKey());
    }
    static void leave(EntityLeaveLevelEvent e){
        if(!main(e.getLevel()))return;
        if(e.getEntity() instanceof PoisonBallProjectile p){var f=FLIGHTS.get(p);if(f!=null&&!(FLOW.get()==f&&f.nativeRemoval))FLIGHTS.remove(p,f);}
        // Retain the weak exact effect custody across the synchronous original leave/save stack.
    }
    static void stopped(ServerStoppedEvent e){
        FLIGHTS.values().removeIf(x->x.world.getServer()==e.getServer());
        DOSES.values().removeIf(x->x.world.getServer()==e.getServer());
    }
}
