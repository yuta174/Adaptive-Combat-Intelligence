package dev.tensura.aci;

import io.github.manasmods.tensura.effect.template.TensuraMobEffectInstance;

import dev.tensura.aci.mixin.ScopedNativePegasusContactFrame;
import io.github.manasmods.tensura.damage.TensuraDamageTypes;
import io.github.manasmods.tensura.entity.monster.HoundDogEntity;
import io.github.manasmods.tensura.entity.projectile.MonsterSpitProjectile;
import io.github.manasmods.tensura.entity.variant.HoundDogVariant;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import java.lang.ref.WeakReference;
import java.util.*;
import java.util.function.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.tslat.smartbrainlib.util.BrainUtils;

/** Exact native Hound launch, full moving poison roster, direct bite, and its own native healing. */
public final class ScopedNativeHound {
    private static final String MARK="tensura_aci_hound_spit_v1";
    private static final String HOUND="io.github.manasmods.tensura.entity.monster.HoundDogEntity";
    private static final String SPIT="io.github.manasmods.tensura.entity.projectile.MonsterSpitProjectile";
    private static final int CAP=24, EFFECT_CAP=48;
    private static final Declined DECLINED=new Declined();
    private static final class Declined extends RuntimeException{Declined(){super(null,null,false,false);}}
    private static final WeakHashMap<HoundDogEntity,Windup> WINDS=new WeakHashMap<>();
    private static final WeakHashMap<MonsterSpitProjectile,Flight> FLIGHTS=new WeakHashMap<>();
    private static final IdentityHashMap<MobEffectInstance,Status> STATUSES=new IdentityHashMap<>();
    private static final ThreadLocal<Windup> LAUNCH=new ThreadLocal<>();
    private static final ThreadLocal<Impact> IMPACT=new ThreadLocal<>();
    private static final ThreadLocal<Bite> BITE=new ThreadLocal<>();
    private static final ThreadLocal<Admission> ADMISSION=new ThreadLocal<>();
    private static final ThreadLocal<Heal> HEAL=new ThreadLocal<>();
    private static final ThreadLocal<MonsterSpitProjectile> TICKING=new ThreadLocal<>();

    private static final class Windup{
        final WeakReference<HoundDogEntity> body;final WeakReference<LivingEntity> foe;
        final Object behavior;final ServerLevel world;final long start;boolean attempted;
        Windup(HoundDogEntity a,LivingEntity t,Object behavior,ServerLevel w){
            body=new WeakReference<>(a);foe=new WeakReference<>(t);this.behavior=behavior;world=w;start=w.getGameTime();
        }
    }
    private static final class Flight{
        final Windup wind;final Vec3 origin;final long expires;
        boolean joined;
        Flight(Windup wind,Vec3 p){this.wind=wind;origin=p;expires=wind.world.getGameTime()+40L;}
    }
    private static final class Impact{
        final MonsterSpitProjectile shot;final Flight flight;final HoundDogEntity a;final LivingEntity t;
        final HitResult result;final BlockState block;
        boolean trailed,queried,member,stung,entered,damage;
        DamageSource source;
        Impact(MonsterSpitProjectile shot,Flight f,HitResult hit,BlockState block){
            this.shot=shot;flight=f;result=hit;this.block=block;a=f.wind.body.get();t=f.wind.foe.get();
        }
    }
    private static final class Bite{
        final HoundDogEntity a;final LivingEntity t;
        boolean entered,hit,offered,healed;
        float dose;
        Bite(HoundDogEntity a,LivingEntity t){this.a=a;this.t=t;}
    }
    private enum Kind {
        FATAL,POISON;
        Holder<MobEffect> type(){
            return this==POISON?MobEffects.POISON:TensuraMobEffects.getReference(TensuraMobEffects.FATAL_POISON);
        }
        boolean shape(MobEffectInstance e,int duration,int amp){
            return e.is(type())&&e.getAmplifier()==amp&&e.getDuration()==duration&&e.showIcon()
                &&(this==FATAL?e.isAmbient()&&!e.isVisible():!e.isAmbient()&&e.isVisible())
                &&((TensuraMobEffectInstance)(Object)e).tensura$getSource()==null&&((TensuraMobEffectInstance)(Object)e).tensura$getSourceAbility()==null;
        }
        boolean damage(LivingEntity t,DamageSource d,float amount){
            return d!=null&&d.getEntity()==null&&d.getDirectEntity()==null
                &&(this==FATAL?d.is(TensuraDamageTypes.FATAL_POISON)&&amount==2F:d==t.damageSources().magic()&&amount==1F);
        }
    }
    private static final class Status{
        final WeakReference<HoundDogEntity> body;final WeakReference<LivingEntity> foe;
        final Kind kind;final ServerLevel world;final MobEffectInstance effect;long expires;
        Status(Admission a){
            body=new WeakReference<>(a.a);foe=new WeakReference<>(a.t);kind=a.kind;world=(ServerLevel)a.t.level();
            effect=a.incoming;expires=world.getGameTime()+a.duration;
        }
    }
    private static final class Admission{
        final HoundDogEntity a;final LivingEntity t;final MobEffectInstance incoming,old;
        final Kind kind;final int duration,amp;final BooleanSupplier authority;
        boolean entered,committed;
        Admission(HoundDogEntity a,LivingEntity t,MobEffectInstance e,MobEffectInstance old,Kind k,int n,int amp,BooleanSupplier auth){
            this.a=a;this.t=t;incoming=e;this.old=old;kind=k;duration=n;this.amp=amp;authority=auth;
        }
    }
    private static final class Heal{
        final Bite bite;final float before,max,nominal;float approved;
        boolean invoked,entered,checked,wrote;float measured;
        Heal(Bite b,float amount){bite=b;before=b.a.getHealth();max=b.a.getMaxHealth();nominal=amount;}
    }
    private ScopedNativeHound(){}

    private static boolean main(Level w){return w instanceof ServerLevel s&&s.getServer().isSameThread();}
    public static boolean body(Entity a){return a!=null&&a.getClass().getName().equals(HOUND)&&ScopedNativeSummons.marked(a);}
    public static boolean shot(Entity p){return p!=null&&p.level() instanceof ServerLevel&&p.getClass().getName().equals(SPIT)&&p.getPersistentData().getBoolean(MARK);}
    public static boolean correctBodyFootprint(Mob a){
        return a instanceof HoundDogEntity h&&!h.isBaby()&&h.getVariant()==HoundDogVariant.EVOLVED&&h.getBbWidth()==1F&&h.getBbHeight()==1.3F;
    }
    private static boolean valid(HoundDogEntity a,LivingEntity t){
        return a!=null&&t!=null&&main(a.level())&&body(a)&&correctBodyFootprint(a)&&ScopedNativeSummons.liveContact(a,t)
            &&BrainUtils.getTargetOfEntity(a)==t&&!a.isInLiquid()&&!a.isPassenger()&&!a.isVehicle()&&t.isAlive();
    }
    private static boolean finite(Vec3 v){return v!=null&&Double.isFinite(v.x)&&Double.isFinite(v.y)&&Double.isFinite(v.z);}
    private static boolean loaded(ServerLevel w,AABB b){
        return w.getWorldBorder().isWithinBounds(b)&&w.hasChunksAt(BlockPos.containing(b.minX,b.minY,b.minZ),BlockPos.containing(b.maxX,b.maxY,b.maxZ));
    }
    public static void started(Object behavior,LivingEntity raw,LivingEntity t,Runnable stock){
        if(!(raw instanceof HoundDogEntity a)||!body(a)){stock.run();return;}
        if(!valid(a,t)||!a.isSnakeControlled()||a.distanceToSqr(t)>400D){
            WINDS.remove(a);return;
        }
        var f=new Windup(a,t,behavior,(ServerLevel)a.level());
        WINDS.put(a,f);stock.run();
    }
    public static void stopped(Object behavior,LivingEntity raw){
        if(raw instanceof HoundDogEntity a&&body(a)){
            var f=WINDS.get(a);if(f!=null&&f.behavior==behavior)WINDS.remove(a,f);
        }
    }
    public static void fire(HoundDogEntity a,LivingEntity t,double xz,double y,Runnable stock){
        if(!body(a)){stock.run();return;}
        var f=WINDS.remove(a);
        if(f==null||f.body.get()!=a||f.foe.get()!=t||!valid(a,t)||f.world!=a.level()||f.world.getGameTime()-f.start!=8
            ||xz!=2D||y!=2D||LAUNCH.get()!=null||FLIGHTS.size()>=CAP||FLIGHTS.values().stream().anyMatch(p->p.wind.body.get()==a))return;
        LAUNCH.set(f);try{stock.run();}finally{LAUNCH.remove();}
    }
    public static boolean insert(Level world,Entity carrier,BooleanSupplier fallback){
        if(!(carrier instanceof MonsterSpitProjectile p)||!body(p.getOwner()))return fallback.getAsBoolean();
        var f=LAUNCH.get();var a=f==null?null:f.body.get();
        if(f==null||f.attempted||world!=f.world||p.getOwner()!=a||!valid(a,f.foe.get())||p.getClass()!=MonsterSpitProjectile.class
            ||!finite(p.position())||p.position().distanceToSqr(a.position())>9D||!motion(p,f.world))return false;
        // Initial true trail must already be clear of the NPC summoner, whom vanilla getOwner() does not resolve.
        var owner=io.github.manasmods.tensura.util.SubordinateHelper.getSubordinateOwner(a);
        if(owner==null||p.getBoundingBox().inflate(3D).intersects(owner.getBoundingBox()))return false;
        f.attempted=true;
        var shot=new Flight(f,p.position());
        p.getPersistentData().putBoolean(MARK,true);FLIGHTS.put(p,shot);
        boolean valid=false;
        try{
            if(!fallback.getAsBoolean())return false;
            shot.joined=f.world.getEntity(p.getUUID())==p;
            valid=live(p,shot);return valid;
        }finally{if(!valid){FLIGHTS.remove(p,shot);p.discard();}}
    }
    private static boolean motion(MonsterSpitProjectile p,ServerLevel w){
        var v=p.getDeltaMovement();
        if(!finite(v)||!finite(p.position())||v.lengthSqr()>9D||p.isInLiquid())return false;
        var b=p.getBoundingBox();
        return loaded(w,b.expandTowards(v).inflate(3D))&&!w.containsAnyLiquid(b.expandTowards(v).inflate(.3D));
    }
    private static boolean live(MonsterSpitProjectile p,Flight f){
        if(f==null||!f.joined||!shot(p)||p.isRemoved()||p.level()!=f.wind.world||!main(p.level())
            ||f.wind.world.getEntity(p.getUUID())!=p||f.wind.world.getGameTime()>=f.expires
            ||!finite(p.position())||p.position().distanceToSqr(f.origin)>625D)return false;
        var a=f.wind.body.get();return a!=null&&p.getOwner()==a&&valid(a,f.wind.foe.get())&&motion(p,f.wind.world);
    }
    private static BlockState inert(ServerLevel w,BlockHitResult hit){
        if(!w.hasChunkAt(hit.getBlockPos()))return null;
        var s=w.getBlockState(hit.getBlockPos());var b=s.getBlock();
        return b.getClass()==Block.class&&
            (b==Blocks.STONE||b==Blocks.COBBLESTONE||b==Blocks.DIRT||b==Blocks.DEEPSLATE)
            &&s.getFluidState().isEmpty()&&!s.hasBlockEntity()?s:null;
    }
    private static boolean rawAllowed(MonsterSpitProjectile p,Flight f,HitResult h){
        if(!live(p,f)||h==null||!finite(h.getLocation()))return false;
        if(h.getType()==HitResult.Type.MISS)return true;
        if(h instanceof EntityHitResult e)return e.getEntity()==f.wind.foe.get()
            &&p.getBoundingBox().expandTowards(p.getDeltaMovement()).inflate(.5D).intersects(e.getEntity().getBoundingBox());
        return h instanceof BlockHitResult b&&h.getType()==HitResult.Type.BLOCK&&inert(f.wind.world,b)!=null;
    }
    public static void tick(MonsterSpitProjectile p,Runnable fallback){
        if(!shot(p)){fallback.run();return;}
        var prev=TICKING.get();TICKING.set(p);
        try{if(!live(p,FLIGHTS.get(p)))throw DECLINED;fallback.run();}
        catch(Declined d){if(d!=DECLINED)throw d;p.discard();}
        finally{if(prev==null)TICKING.remove();else TICKING.set(prev);}
    }
    public static void hitEvent(MonsterSpitProjectile p,HitResult h,Runnable fallback){
        if(!shot(p)){fallback.run();return;}
        var f=FLIGHTS.get(p);
        if(!rawAllowed(p,f,h))throw DECLINED;
        var old=h instanceof BlockHitResult b&&h.getType()==HitResult.Type.BLOCK?inert(f.wind.world,b):null;
        fallback.run();
        if(!rawAllowed(p,f,h)||old!=null&&inert(f.wind.world,(BlockHitResult)h)!=old)throw DECLINED;
    }
    public static void onHit(MonsterSpitProjectile p,HitResult h,Runnable fallback){
        if(!shot(p)){fallback.run();return;}
        var f=FLIGHTS.get(p);
        if(!rawAllowed(p,f,h)||IMPACT.get()!=null||TICKING.get()!=p){p.discard();return;}
        var i=new Impact(p,f,h,h instanceof BlockHitResult b&&h.getType()==HitResult.Type.BLOCK?inert(f.wind.world,b):null);
        IMPACT.set(i);
        try{
            fallback.run();
            if(!i.trailed||!i.queried||p.isRemoved())throw DECLINED; // no post-discard stock movement
        }finally{IMPACT.remove();}
    }
    private static boolean active(Impact i){
        return i!=null&&live(i.shot,i.flight)&&i.a==i.flight.wind.body.get()&&i.t==i.flight.wind.foe.get();
    }
    public static void trail(Entity a,MonsterSpitProjectile p,Runnable fallback){
        if(!shot(p)){fallback.run();return;}
        var i=IMPACT.get();
        if(!active(i)||i.a!=a||i.shot!=p||i.trailed)throw DECLINED;
        i.trailed=true;fallback.run();if(!i.queried)throw DECLINED;
    }
    public static <T extends Entity> List<T> roster(HoundDogEntity a,Level w,Class<T> type,AABB box,Supplier<List<T>> stock){
        if(!body(a))return stock.get();
        var i=IMPACT.get();
        if(!active(i)||i.a!=a||w!=i.flight.wind.world||!i.trailed||i.queried||!type.equals(LivingEntity.class)||
            !box.equals(i.shot.getBoundingBox().inflate(3D))||!loaded(i.flight.wind.world,box))throw DECLINED;
        var actual=stock.get();
        if(!active(i)||actual.stream().anyMatch(e->e!=i.t)||actual.size()>1)throw DECLINED; // deliberately not a filtered list
        if(!actual.isEmpty()&&!readyStatus(i.a,i.t,Kind.FATAL))throw DECLINED;
        i.queried=true;i.member=!actual.isEmpty();return actual;
    }
    public static boolean block(MonsterSpitProjectile p,BlockHitResult h){
        if(!shot(p))return true;
        var i=IMPACT.get();
        return active(i)&&i.shot==p&&i.result==h&&i.trailed&&i.queried&&i.block!=null&&inert(i.flight.wind.world,h)==i.block;
    }
    public static void contact(MonsterSpitProjectile p,LivingEntity t,Runnable fallback){
        if(!shot(p)){fallback.run();return;}
        var i=IMPACT.get();
        if(!active(i)||i.shot!=p||i.t!=t||!i.trailed||!i.queried||!i.member||i.stung||
            !(i.result instanceof EntityHitResult e)||e.getEntity()!=t)throw DECLINED;
        i.stung=true;fallback.run();
    }
    public static boolean enter(HoundDogEntity a,LivingEntity t){
        if(!body(a))return true;
        var i=IMPACT.get();if(!active(i)||!i.stung||i.a!=a||i.t!=t||i.entered)return false;
        i.entered=true;return true;
    }
    public static boolean spitDamage(HoundDogEntity a,LivingEntity t,DamageSource d,float amount,BooleanSupplier stock){
        if(!body(a))return stock.getAsBoolean();
        var i=IMPACT.get();
        if(!active(i)||!i.entered||i.a!=a||i.t!=t||i.damage||d==null||!d.is(TensuraDamageTypes.POISONOUS_BREATH)
            ||d.getEntity()!=a||d.getDirectEntity()!=a||amount!=3F)return false;
        i.damage=true;i.source=d;return ScopedNativePegasusContactFrame.damage(a,t,d,amount,stock);
    }
    public static boolean projectileDamageStill(Entity body,LivingEntity t,DamageSource d){
        if(!body(body)||d==null||!d.is(TensuraDamageTypes.POISONOUS_BREATH))return true;
        var i=IMPACT.get();return active(i)&&i.a==body&&i.t==t&&i.source==d;
    }
    public static boolean trailPoison(HoundDogEntity a,LivingEntity t,MobEffectInstance e,Entity source,BooleanSupplier stock){
        if(!body(a))return stock.getAsBoolean();
        var i=IMPACT.get();
        if(!active(i)||i.a!=a||i.t!=t||!i.queried||!i.member||source!=a)throw DECLINED;
        return offer(a,t,e,Kind.FATAL,100,0,()->active(i)&&i.member,stock);
    }
    private static boolean biteLive(Bite b){
        return b!=null&&b.hit&&b.t.getLastHurtByMob()==b.a&&b.t.getLastHurtByMobTimestamp()==b.t.tickCount
          &&(valid(b.a,b.t)||!b.t.isAlive()&&b.t.getHealth()<=0F&&ScopedNativeSummons.allowOriginalFinalHeal(b.a,b.t));
    }
    public static boolean bite(HoundDogEntity a,Entity raw,BooleanSupplier stock){
        if(!body(a))return stock.getAsBoolean();
        if(!(raw instanceof LivingEntity t)||!valid(a,t)||BITE.get()!=null||!a.isWithinMeleeAttackRange(t)
            ||!a.hasLineOfSight(t)||!readyStatus(a,t,a.isSnakeControlled()?Kind.FATAL:Kind.POISON))return false;
        BITE.set(new Bite(a,t));try{return stock.getAsBoolean();}finally{BITE.remove();}
    }
    public static boolean biteContact(HoundDogEntity a,Entity t,BooleanSupplier stock){
        if(!body(a))return stock.getAsBoolean();
        var b=BITE.get();
        if(b==null||b.a!=a||b.t!=t||b.entered||!valid(a,b.t))return false;
        b.entered=true;float before=b.t.getHealth();
        boolean landed=stock.getAsBoolean();
        b.hit=landed&&Float.isFinite(before)&&b.t.getHealth()<before&&b.t.getLastHurtByMob()==a;
        return landed;
    }
    public static boolean bitePoison(HoundDogEntity a,LivingEntity t,MobEffectInstance e,Entity source,BooleanSupplier stock){
        if(!body(a))return stock.getAsBoolean();
        var b=BITE.get();if(!biteLive(b)||b.a!=a||b.t!=t||b.offered||source!=a)return false;
        var kind=e.is(Kind.FATAL.type())?Kind.FATAL:e.is(Kind.POISON.type())?Kind.POISON:null;
        if(kind==null)return false;
        int amp=kind==Kind.POISON&&t.hasEffect(MobEffects.POISON)?1:0;
        if(!kind.shape(e,200,amp))return false;
        b.offered=true;b.dose=kind==Kind.FATAL?2F:1F;
        if(!b.t.isAlive())return false; // native final self heal, never grant an active status to a corpse
        return offer(a,t,e,kind,200,amp,()->biteLive(b),stock);
    }
    public static void heal(HoundDogEntity a,float amount,Runnable stock){
        if(!body(a)){stock.run();return;}
        var b=BITE.get();
        if(!biteLive(b)||b.a!=a||!b.offered||b.healed||b.dose!=amount||HEAL.get()!=null)return;
        b.healed=true;
        var h=new Heal(b,amount);
        if(!Float.isFinite(h.max)||!Float.isFinite(h.before)||h.before<=0F||h.before>h.max)return;
        HEAL.set(h);try{stock.run();}finally{HEAL.remove();}
    }
    public static void healBody(LivingEntity receiver,float requested,Runnable stock){
        var h=HEAL.get();
        if(h==null||h.bite.a!=receiver){stock.run();return;}
        if(h.invoked){
            HEAL.remove();
            try{stock.run();}finally{HEAL.set(h);}
            return;
        }
        if(requested!=h.nominal||!biteLive(h.bite))return;
        h.invoked=true;stock.run();
    }
    public static float healEvent(LivingEntity receiver,float requested,Supplier<Float> stock){
        var h=HEAL.get();
        if(h==null||h.bite.a!=receiver)return stock.get();
        if(!h.invoked||h.entered||!biteLive(h.bite)||requested!=h.nominal||receiver.getHealth()!=h.before)return 0F;
        h.entered=true;float result=stock.get();
        if(!biteLive(h.bite)||!Float.isFinite(result)||result<=0F||result>requested||
            receiver.getHealth()!=h.before||receiver.getMaxHealth()!=h.max)return 0F;
        h.checked=true;h.approved=result;return result;
    }
    public static void healWrite(LivingEntity receiver,float requested,Runnable stock){
        var h=HEAL.get();
        if(h==null||h.bite.a!=receiver){stock.run();return;}
        if(h.checked&&!h.wrote&&biteLive(h.bite)&&receiver.getHealth()==h.before&&receiver.getMaxHealth()==h.max
            &&requested==h.before+h.approved){
            h.wrote=true;stock.run();
            float after=receiver.getHealth(),delta=after-h.before;
            h.measured=Float.isFinite(delta)&&delta>=0F&&after==Math.min(h.max,h.before+h.approved)?delta:0F;
            // No retry or back-write: unrelated callback changes are not ours to undo.
        }
    }
    public static boolean leap(Mob raw,LivingEntity t,double x,double y,double z){
        if(!body(raw))return true;
        if(!(raw instanceof HoundDogEntity a)||!valid(a,t)||!a.onGround()||a.distanceToSqr(t)>25D)return false;
        var v=new Vec3(x,y,z);
        if(!finite(v)||v.lengthSqr()>2.25D||v.y<0D)return false;
        var w=(ServerLevel)a.level();var sweep=a.getBoundingBox().expandTowards(v.scale(3D)).inflate(.3D);
        return loaded(w,sweep)&&!w.containsAnyLiquid(sweep)&&w.getEntitiesOfClass(LivingEntity.class,sweep,e->e!=a&&e!=t&&e.isAlive()).isEmpty();
    }
    private static boolean readyStatus(HoundDogEntity a,LivingEntity t,Kind kind){
        var current=t.getEffect(kind.type());var l=STATUSES.get(current);
        if(current!=null)return l!=null&&l.foe.get()==t&&l.body.get()==a&&l.kind==kind;
        if(STATUSES.size()>=EFFECT_CAP)STATUSES.values().removeIf(s->s.foe.get()==null);
        return STATUSES.size()<EFFECT_CAP;
    }
    private static boolean offer(HoundDogEntity a,LivingEntity t,MobEffectInstance e,Kind k,int n,int amp,
                                 BooleanSupplier authority,BooleanSupplier stock){
        if(ADMISSION.get()!=null||!authority.getAsBoolean()||!k.shape(e,n,amp)||!readyStatus(a,t,k))return false;
        var f=new Admission(a,t,e,t.getEffect(k.type()),k,n,amp,authority);
        ADMISSION.set(f);try{return stock.getAsBoolean();}finally{ADMISSION.remove();}
    }
    private static boolean authorized(Admission a,LivingEntity t,MobEffectInstance e){
        return a!=null&&a.t==t&&a.incoming==e&&a.authority.getAsBoolean()&&a.kind.shape(e,a.duration,a.amp)
            &&t.getEffect(a.kind.type())==a.old&&readyStatus(a.a,t,a.kind);
    }
    public static boolean scopedOffer(MobEffectInstance e){
        var a=ADMISSION.get();return a!=null&&a.incoming==e;
    }
    public static boolean statusHead(LivingEntity t,MobEffectInstance e,Entity source){
        var a=ADMISSION.get();if(!scopedOffer(e))return true;
        if(a.entered||source!=a.a||!authorized(a,t,e))return false;
        a.entered=true;return true;
    }
    public static boolean statusPut(LivingEntity t,MobEffectInstance e){
        var a=ADMISSION.get();if(!scopedOffer(e))return true;
        if(!a.entered||a.committed||a.old!=null||!authorized(a,t,e))return false;
        a.committed=true;STATUSES.put(e,new Status(a));return true;
    }
    public static boolean statusUpdate(LivingEntity t,MobEffectInstance old,MobEffectInstance e,BooleanSupplier stock){
        if(!main(t.level()))return stock.getAsBoolean();
        var f=ADMISSION.get();var l=STATUSES.get(old);
        if(scopedOffer(e)){
            if(l==null||!f.entered||f.committed||f.old!=old||l.foe.get()!=t||l.body.get()!=f.a||!authorized(f,t,e))return false;
            f.committed=true;var prior=old.getDuration();boolean result=stock.getAsBoolean();
            if(result&&old.getDuration()>prior)l.expires=l.world.getGameTime()+old.getDuration();
            return result;
        }
        if(l==null||l.foe.get()!=t||t.getEffect(l.kind.type())!=old)return stock.getAsBoolean();
        int amp=old.getAmplifier(), n=old.getDuration();
        var holder=(ScopedNativeBasilisk.Hidden)(Object)old;
        var previous=holder.aci$basiliskHidden();boolean changed=stock.getAsBoolean();
        if(changed&&(old.getAmplifier()!=amp||old.getDuration()!=n)){
            var copy=holder.aci$basiliskHidden();
            if(copy!=null&&copy!=previous&&old.getAmplifier()>amp&&copy.is(l.kind.type())
                &&copy.getAmplifier()==amp&&copy.getDuration()==n&&((ScopedNativeBasilisk.Hidden)(Object)copy).aci$basiliskHidden()==previous)
                holder.aci$basiliskHidden(previous);
            STATUSES.remove(old,l);
        }
        return changed;
    }
    public static void statusReplaced(LivingEntity t,MobEffectInstance old,MobEffectInstance e){
        if(!main(t.level())||old==e)return;
        var l=STATUSES.get(old);if(l!=null&&l.foe.get()==t)STATUSES.remove(old,l);
    }
    public static boolean saveStatus(LivingEntity t,MobEffectInstance e){
        if(!main(t.level())||STATUSES.isEmpty())return true;var s=STATUSES.get(e);return s==null||s.foe.get()!=t;
    }
    public static boolean pulse(boolean fatal,LivingEntity t,DamageSource d,float amount,BooleanSupplier stock){
        if(!main(t.level())||STATUSES.isEmpty())return stock.getAsBoolean();
        var k=fatal?Kind.FATAL:Kind.POISON;
        var e=t.getEffect(k.type());var l=STATUSES.get(e);
        if(l==null)return stock.getAsBoolean();
        BooleanSupplier authority=()->l.foe.get()==t&&t.level()==l.world&&t.getEffect(k.type())==e&&STATUSES.get(e)==l
            &&l.world.getGameTime()<l.expires&&e.getDuration()>0&&((TensuraMobEffectInstance)(Object)e).tensura$getSource()==null&&((TensuraMobEffectInstance)(Object)e).tensura$getSourceAbility()==null
            &&e.getAmplifier()>=0&&e.getAmplifier()<=(fatal?0:1)&&valid(l.body.get(),t);
        return k.damage(t,d,amount)&&authority.getAsBoolean()&&ScopedNativePegasusContactFrame.actorless(t,d,amount,authority,stock);
    }
    static void tick(EntityTickEvent.Pre event){
        if(!(event.getEntity() instanceof LivingEntity t)||!main(t.level())||STATUSES.isEmpty())return;
        for(var l:List.copyOf(STATUSES.values()))if(l.foe.get()==t&&t.getEffect(l.kind.type())!=l.effect)STATUSES.remove(l.effect,l);
    }
    static void leave(EntityLeaveLevelEvent e){
        if(!main(e.getLevel()))return;
        if(e.getEntity() instanceof HoundDogEntity a)WINDS.remove(a);
        if(e.getEntity() instanceof MonsterSpitProjectile p)FLIGHTS.remove(p);
    }
    static void stopped(ServerStoppedEvent e){
        WINDS.values().removeIf(w->w.world.getServer()==e.getServer());
        FLIGHTS.values().removeIf(f->f.wind.world.getServer()==e.getServer());
        STATUSES.values().removeIf(s->s.world.getServer()==e.getServer());
    }
}
