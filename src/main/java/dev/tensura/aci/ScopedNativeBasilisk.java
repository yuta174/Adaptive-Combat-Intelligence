package dev.tensura.aci;

import io.github.manasmods.tensura.effect.template.TensuraMobEffectInstance;

import dev.tensura.aci.mixin.ScopedNativePegasusContactFrame;
import io.github.manasmods.manascore.attribute.api.ManasCoreAttributes;
import io.github.manasmods.tensura.damage.TensuraDamageTypes;
import io.github.manasmods.tensura.entity.monster.BasiliskEntity;
import io.github.manasmods.tensura.entity.projectile.MonsterSpitProjectile;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import java.lang.ref.WeakReference;
import java.util.*;
import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeMap;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.tslat.smartbrainlib.util.BrainUtils;

/** Egress of the exact, already-owned Basilisk spawned by the native NPC summon lease. */
public final class ScopedNativeBasilisk {
    private static final String MARK="tensura_aci_basilisk_spit_v1";
    private static final ResourceLocation ATTRIBUTE=ResourceLocation.parse("tensura:petrification");
    private static final String SPIT="io.github.manasmods.tensura.entity.projectile.MonsterSpitProjectile";
    private static final String BASILISK="io.github.manasmods.tensura.entity.monster.BasiliskEntity";
    private static final int EFFECT_TICKS=100,MAX_SHOTS=24;
    private static final ThreadLocal<Launch> LAUNCH=new ThreadLocal<>();
    private static final ThreadLocal<MonsterSpitProjectile> TICKING=new ThreadLocal<>();
    private static final ThreadLocal<Impact> IMPACT=new ThreadLocal<>();
    private static final ThreadLocal<Status> ATTRIBUTES=new ThreadLocal<>();
    private static final WeakHashMap<MonsterSpitProjectile, Flight> FLIGHTS=new WeakHashMap<>();
    private static final IdentityHashMap<MobEffectInstance,Status> EFFECTS=new IdentityHashMap<>();
    public static final class Declined extends RuntimeException {
        private Declined(){super(null,null,false,false);}
    }
    private static final Declined DECLINED=new Declined();
    private static final class Launch {
        final BasiliskEntity body;final LivingEntity foe;final ServerLevel world;
        boolean attempted;
        Launch(BasiliskEntity a,LivingEntity t,ServerLevel w){body=a;foe=t;world=w;}
    }
    private static final class Flight {
        final WeakReference<BasiliskEntity> body;final WeakReference<LivingEntity> foe;
        final ServerLevel world;final Vec3 origin;final long deadline;
        boolean joined,spent;
        Flight(Launch l,Vec3 p){
            body=new WeakReference<>(l.body);foe=new WeakReference<>(l.foe);world=l.world;origin=p;deadline=world.getGameTime()+40L;
        }
    }
    private static final class Impact {
        final MonsterSpitProjectile shot;final Flight flight;final BasiliskEntity body;final LivingEntity foe;
        DamageSource damage;
        boolean entered,damaged,offered;
        Status admission;
        Impact(MonsterSpitProjectile shot,Flight f,BasiliskEntity a,LivingEntity t){this.shot=shot;flight=f;body=a;foe=t;}
    }
    private static final class Status {
        final WeakReference<LivingEntity> foe;final ServerLevel world;final long deadline;
        final MobEffectInstance effect;
        final Map<AttributeInstance,AttributeModifier> mods=new IdentityHashMap<>();
        boolean entered,published,installed;
        Status(Impact i,MobEffectInstance e){
            foe=new WeakReference<>(i.foe);world=i.flight.world;deadline=world.getGameTime()+EFFECT_TICKS;effect=e;
        }
    }
    public interface Hidden {MobEffectInstance aci$basiliskHidden();void aci$basiliskHidden(MobEffectInstance p);}
    private ScopedNativeBasilisk(){}

    private static boolean main(Level w){return w instanceof ServerLevel s&&s.getServer().isSameThread();}
    public static boolean body(Entity a){return a!=null&&a.getClass().getName().equals(BASILISK)&&ScopedNativeSummons.marked(a);}
    public static boolean shot(Entity p){
        return p!=null&&p.level() instanceof ServerLevel&&p.getClass().getName().equals(SPIT)&&p.getPersistentData().getBoolean(MARK);
    }
    private static boolean finite(Vec3 v){return v!=null&&Double.isFinite(v.x)&&Double.isFinite(v.y)&&Double.isFinite(v.z);}
    private static boolean loaded(ServerLevel w,AABB b){
        return w.getWorldBorder().isWithinBounds(b)&&w.hasChunksAt(BlockPos.containing(b.minX,b.minY,b.minZ),BlockPos.containing(b.maxX,b.maxY,b.maxZ));
    }
    /** The registered shape is shared by all four stock biome variants. Do not choose or change a variant. */
    public static boolean correctBodyFootprint(Mob a){
        return a instanceof BasiliskEntity b&&b.getVariant()!=null&&!b.isBaby()
            &&b.getBbWidth()==1.2F&&b.getBbHeight()==2.25F&&b.getEyeHeight()==2.2F;
    }
    private static boolean validBody(BasiliskEntity a,LivingEntity t,ServerLevel w){
        return a!=null&&t!=null&&main(w)&&a.level()==w&&t.level()==w&&body(a)
            &&correctBodyFootprint(a)&&ScopedNativeSummons.liveContact(a,t)&&BrainUtils.getTargetOfEntity(a)==t
            &&!a.isInLiquid()&&!a.isPassenger()&&!a.isVehicle();
    }
    public static void fire(BasiliskEntity a,LivingEntity t,double speed,double divergence,Vec3 offset,Runnable stock){
        if(!body(a)){stock.run();return;}
        if(a.level() instanceof ServerLevel w&&validBody(a,t,w)&&a.hasLineOfSight(t)&&a.distanceToSqr(t)<=400D&&
            a.distanceToSqr(t)>1D&&speed==1D&&divergence==2D
            &&new Vec3(1D,-.5D,0D).yRot(-a.getYRot()*(float)(Math.PI/180D)).equals(offset)
            &&loaded(w,new AABB(a.getEyePosition(),t.getEyePosition()).inflate(2D))
            &&LAUNCH.get()==null&&FLIGHTS.size()<MAX_SHOTS&&FLIGHTS.values().stream().noneMatch(f->f.body.get()==a)){
            LAUNCH.set(new Launch(a,t,w));
            try{stock.run();}finally{LAUNCH.remove();}
        }
    }
    public static boolean insert(Level w,Entity carrier,BooleanSupplier stock){
        if(!(carrier instanceof MonsterSpitProjectile p))return stock.getAsBoolean();
        var l=LAUNCH.get();var actual=p.getOwner();
        if(l==null)return !body(actual)&&stock.getAsBoolean();
        if(actual!=l.body)return !body(actual)&&stock.getAsBoolean();
        if(l.attempted||w!=l.world||!validBody(l.body,l.foe,l.world)||p.getClass()!=MonsterSpitProjectile.class
            ||!finite(p.position())||p.position().distanceToSqr(l.body.position())>16D||!motion(p,l.world,l.body,l.foe))return false;
        l.attempted=true;
        var f=new Flight(l,p.position());
        p.getPersistentData().putBoolean(MARK,true);FLIGHTS.put(p,f); // before native spawn callbacks or saves
        boolean kept=false;
        try{
            if(!stock.getAsBoolean())return false;
            f.joined=l.world.getEntity(p.getUUID())==p;
            kept=live(p,f);return kept;
        }finally{if(!kept){FLIGHTS.remove(p,f);p.discard();}}
    }
    private static boolean motion(MonsterSpitProjectile p,ServerLevel w,BasiliskEntity a,LivingEntity t){
        var v=p.getDeltaMovement();
        if(!finite(p.position())||!finite(v)||v.lengthSqr()>9D||p.isInLiquid())return false;
        var box=p.getBoundingBox().expandTowards(v).inflate(.3D);
        return loaded(w,box)&&!w.containsAnyLiquid(box)&&
            w.getEntitiesOfClass(LivingEntity.class,box,e->e!=a&&e!=t&&e.isAlive()).isEmpty();
    }
    private static boolean live(MonsterSpitProjectile p,Flight f){
        if(f==null||!f.joined||!shot(p)||p.level()!=f.world||p.isRemoved()||f.world.getEntity(p.getUUID())!=p
            ||f.world.getGameTime()>=f.deadline||
            !finite(p.position())||p.position().distanceToSqr(f.origin)>625D)return false;
        var a=f.body.get();var t=f.foe.get();
        return a!=null&&p.getOwner()==a&&validBody(a,t,f.world)&&motion(p,f.world,a,t);
    }
    private static boolean nativeHit(MonsterSpitProjectile p,HitResult raw){
        var f=FLIGHTS.get(p);
        if(!live(p,f)||f.spent||!finite(raw.getLocation()))return false;
        if(raw.getType()==HitResult.Type.MISS)return true; // Basilisk's native MISS is only particle impact, never Hound's poison trail.
        return raw instanceof EntityHitResult e&&e.getEntity()==f.foe.get()&&
            p.getBoundingBox().expandTowards(p.getDeltaMovement()).inflate(.5D).intersects(e.getEntity().getBoundingBox());
    }
    public static void tick(MonsterSpitProjectile p,Runnable stock){
        if(!shot(p)){stock.run();return;}
        var before=TICKING.get();TICKING.set(p);
        try{if(!live(p,FLIGHTS.get(p)))throw DECLINED;stock.run();}
        catch(Declined d){if(d!=DECLINED)throw d;p.discard();}
        finally{if(before==null)TICKING.remove();else TICKING.set(before);}
    }
    public static void beforeHitEvent(MonsterSpitProjectile p,HitResult raw,Runnable stock){
        if(!shot(p)){stock.run();return;}
        if(!nativeHit(p,raw))throw DECLINED; // unrelated entities/blocks never receive the scoped projectile callback
        stock.run(); // respect provider PASS or its changes; no resurrection or reassignment
        if(!nativeHit(p,raw))throw DECLINED;
    }
    public static void onHit(MonsterSpitProjectile p,HitResult raw,Runnable stock){
        if(!shot(p)){stock.run();return;}
        if(!nativeHit(p,raw)){p.discard();return;}
        try{stock.run();}
        catch(Declined d){if(d!=DECLINED)throw d;p.discard();}
        if(p.isRemoved()&&TICKING.get()==p)throw DECLINED; // no stock post-impact motion or inside-block egress after discard
    }
    public static void spitContact(MonsterSpitProjectile p,LivingEntity t,Runnable stock){
        if(!shot(p)){stock.run();return;}
        var f=FLIGHTS.get(p);
        if(!live(p,f)||f.spent||t!=f.foe.get()||IMPACT.get()!=null)return;
        var a=f.body.get();
        f.spent=true;IMPACT.set(new Impact(p,f,a,t));
        try{stock.run();}finally{IMPACT.remove();}
    }
    private static Impact liveImpact(BasiliskEntity a,LivingEntity t){
        var i=IMPACT.get();
        return i!=null&&i.body==a&&i.foe==t&&live(i.shot,i.flight)?i:null;
    }
    public static boolean enter(BasiliskEntity a,LivingEntity t){
        if(!body(a))return true;
        var i=liveImpact(a,t);if(i==null||i.entered)return false;i.entered=true;return true;
    }
    public static boolean damage(BasiliskEntity a,LivingEntity t,DamageSource source,float amount,BooleanSupplier stock){
        if(!body(a))return stock.getAsBoolean();
        var i=liveImpact(a,t);
        if(i==null||!i.entered||i.damaged||source==null||!source.is(TensuraDamageTypes.PETRIFICATION)
            ||source.getEntity()!=a||source.getDirectEntity()!=a||!Float.isFinite(amount)||amount<=0F
            ||amount!=(float)a.getAttributeValue(Attributes.ATTACK_DAMAGE)*.75F)return false;
        i.damaged=true;i.damage=source;
        return ScopedNativePegasusContactFrame.damage(a,t,source,amount,stock);
    }
    public static boolean projectileDamageStill(Entity body,LivingEntity foe,DamageSource source){
        if(!body(body)||source==null||!source.is(TensuraDamageTypes.PETRIFICATION))return true;
        return body instanceof BasiliskEntity a&&liveImpact(a,foe)!=null&&IMPACT.get().damage==source;
    }
    public static boolean tail(BasiliskEntity a,Entity raw,float factor,BooleanSupplier stock){
        if(!body(a))return stock.getAsBoolean();
        if(!(raw instanceof LivingEntity t)||!(a.level() instanceof ServerLevel w)||!validBody(a,t,w)
            ||factor!=2F||!a.hasLineOfSight(t)||a.distanceToSqr(t)>25D||
            !loaded(w,new AABB(a.getEyePosition(),t.getEyePosition()).inflate(.75D)))return false;
        return stock.getAsBoolean(); // original 2× native tail contact, same generic late damage/knockback commit
    }
    public static boolean leap(Mob raw,LivingEntity t,double x,double y,double z){
        if(!body(raw))return true;
        if(!(raw instanceof BasiliskEntity a)||!(a.level() instanceof ServerLevel w)||!validBody(a,t,w)
            ||!a.onGround()||a.distanceToSqr(t)>25D)return false;
        var v=new Vec3(x,y,z);
        if(!finite(v)||v.lengthSqr()>2.25D||v.y<0D)return false;
        var sweep=a.getBoundingBox().expandTowards(v.scale(3D)).inflate(.3D);
        return loaded(w,sweep)&&!w.containsAnyLiquid(sweep)&&
            w.getEntitiesOfClass(LivingEntity.class,sweep,e->e!=a&&e!=t&&e.isAlive()).isEmpty();
    }
    private static Holder<MobEffect> petrif(){return TensuraMobEffects.getReference(TensuraMobEffects.PETRIFICATION);}
    private static Set<Holder<Attribute>> kinds(){
        return Set.of(Attributes.JUMP_STRENGTH,Attributes.MOVEMENT_SPEED,ManasCoreAttributes.SWIM_SPEED_MULTIPLIER,
            ManasCoreAttributes.LAVA_SPEED_MULTIPLIER,ManasCoreAttributes.GLIDE_SPEED_MULTIPLIER);
    }
    private static boolean free(LivingEntity t){
        if(t.getEffect(petrif())!=null)return false;
        if(EFFECTS.size()>=MAX_SHOTS){
            for(var s:List.copyOf(EFFECTS.values()))if(s.foe.get()==null)releaseOwnership(s.effect);
            if(EFFECTS.size()>=MAX_SHOTS)return false;
        }
        for(var k:kinds()){var a=t.getAttribute(k);if(a!=null&&a.getModifier(ATTRIBUTE)!=null)return false;}
        return true;
    }
    private static boolean shape(MobEffectInstance e){
        return e.is(petrif())&&e.getAmplifier()==0&&e.getDuration()==EFFECT_TICKS&&e.isAmbient()&&!e.isVisible()&&e.showIcon()
            &&((TensuraMobEffectInstance)(Object)e).tensura$getSource()==null&&((TensuraMobEffectInstance)(Object)e).tensura$getSourceAbility()==null;
    }
    public static boolean offer(BasiliskEntity a,LivingEntity t,MobEffectInstance e,Entity source,BooleanSupplier stock){
        if(!body(a))return stock.getAsBoolean();
        var i=liveImpact(a,t);
        if(i==null||!i.entered||!i.damaged||i.offered||source!=a||!shape(e)||!free(t))return false;
        i.offered=true;i.admission=new Status(i,e);
        try{return stock.getAsBoolean()&&i.admission.installed;}
        finally{
            var s=i.admission;
            if(!s.installed&&EFFECTS.get(e)==s)clear(s); // an exact published carrier stays unsaved to expiry
            i.admission=null;
        }
    }
    public static boolean admissionHead(LivingEntity t,MobEffectInstance e,Entity source){
        var i=IMPACT.get();var s=i==null?null:i.admission;
        if(s==null||s.effect!=e)return true;
        if(s.entered||source!=i.body||t!=i.foe||liveImpact(i.body,t)!=i||!shape(e)||!free(t))return false;
        s.entered=true;return true;
    }
    public static void verifyMutation(LivingEntity t,MobEffectInstance e){
        var i=IMPACT.get();var s=i==null?null:i.admission;
        if(s==null||s.effect!=e)return;
        if(!s.entered||s.published||liveImpact(i.body,t)!=i||s.foe.get()!=t||!shape(e)||!free(t))throw DECLINED;
        s.published=true;EFFECTS.put(e,s);
    }
    public static boolean scopedOffer(MobEffectInstance e){
        var i=IMPACT.get();return i!=null&&i.admission!=null&&i.admission.effect==e;
    }
    public static void addAttributes(LivingEntity a,MobEffect effect,AttributeMap map,int amp,
                                      MobEffectInstance e,Runnable stock){
        var s=EFFECTS.get(e);
        if(s==null){stock.run();return;}
        if(s.foe.get()!=a||s.world!=a.level()||a.getEffect(petrif())!=e||a.getAttributes()!=map||effect!=petrif().value()||amp!=0
            ||ATTRIBUTES.get()!=null||!s.published||s.installed)return;
        ATTRIBUTES.set(s);
        try{
            stock.run();
            s.installed=true;
            for(var k:kinds()){
                var at=a.getAttribute(k);if(at==null)continue;
                var exact=s.mods.get(at);if(exact==null||at.getModifier(ATTRIBUTE)!=exact){s.installed=false;break;}
            }
            if(!s.installed||a.getAttribute(Attributes.MOVEMENT_SPEED)==null){s.installed=false;clear(s);}
        }finally{ATTRIBUTES.remove();}
    }
    private static Status attributeScope(MobEffect e,AttributeMap m){
        var s=ATTRIBUTES.get();var t=s==null?null:s.foe.get();
        return t!=null&&m==t.getAttributes()&&e==petrif().value()&&t.getEffect(petrif())==s.effect?s:null;
    }
    public static boolean removeTemplate(MobEffect e,AttributeMap m,AttributeInstance a,ResourceLocation id,BooleanSupplier stock){
        return attributeScope(e,m)==null||!ATTRIBUTE.equals(id)?stock.getAsBoolean():false;
    }
    public static void addTemplate(MobEffect e,AttributeMap m,AttributeInstance a,AttributeModifier mod,Runnable stock){
        var s=attributeScope(e,m);
        if(s==null){stock.run();return;}
        if(!mod.id().equals(ATTRIBUTE)||!kinds().contains(a.getAttribute())||mod.amount()!=-.25D
            ||mod.operation()!=AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL||a.getModifier(ATTRIBUTE)!=null)return;
        a.addTransientModifier(mod);
        if(a.getModifier(ATTRIBUTE)==mod)s.mods.put(a,mod);
    }
    private static void clear(Status s){
        for(var en:s.mods.entrySet())if(en.getKey().getModifier(ATTRIBUTE)==en.getValue())en.getKey().removeModifier(ATTRIBUTE);
        s.mods.clear();
    }
    public static boolean saved(LivingEntity t,MobEffectInstance e){
        if(!main(t.level())||EFFECTS.isEmpty())return true;
        var s=EFFECTS.get(e);return s==null||s.foe.get()!=t;
    }
    public static boolean foreignUpdate(LivingEntity t,MobEffectInstance old,MobEffectInstance incoming,BooleanSupplier stock){
        if(scopedOffer(incoming))return false; // no stacking / refresh of a native foreign or our own status via private spit
        if(!main(t.level()))return stock.getAsBoolean();
        var s=EFFECTS.get(old);
        if(s==null||s.foe.get()!=t||t.getEffect(petrif())!=old)return stock.getAsBoolean();
        int amp=old.getAmplifier(),duration=old.getDuration();
        var access=(Hidden)(Object)old;
        var before=access.aci$basiliskHidden();
        boolean changed=stock.getAsBoolean();
        if(changed&&(old.getAmplifier()!=amp||old.getDuration()!=duration)){
            var copy=access.aci$basiliskHidden();
            // Stock can tuck the old short-lived instance beneath a stronger, shorter effect.
            // Retire only the new copy of our exact amp/duration and retain any old foreign underneath.
            if(old.getAmplifier()>amp&&copy!=null&&copy!=before&&copy.is(petrif())&&copy.getAmplifier()==amp
                &&copy.getDuration()==duration&&((Hidden)(Object)copy).aci$basiliskHidden()==before)access.aci$basiliskHidden(before);
            releaseOwnership(old);
        }
        return changed;
    }
    public static void replacedByForce(LivingEntity t,MobEffectInstance old,MobEffectInstance replacement){
        if(!main(t.level())||old==replacement||replacement==null||!replacement.is(petrif()))return;
        var s=EFFECTS.get(old);
        if(s!=null&&s.foe.get()==t)releaseOwnership(old);
    }
    public static void releaseOwnership(MobEffectInstance old){
        var s=EFFECTS.remove(old);if(s!=null)clear(s);
    }
    public static void removed(LivingEntity t,MobEffectInstance e,boolean terminal,Runnable stock){
        if(!main(t.level())){stock.run();return;}
        var s=EFFECTS.get(e);
        if(s==null||s.foe.get()!=t){stock.run();return;}
        if(terminal)releaseOwnership(e);else{clear(s);s.installed=false;} // exact owned objects only
    }
    static void tick(EntityTickEvent.Pre ev){
        if(!(ev.getEntity() instanceof LivingEntity t)||!main(t.level())||EFFECTS.isEmpty())return;
        for(var s:List.copyOf(EFFECTS.values())){
            if(s.foe.get()!=t)continue;
            if(t.getEffect(petrif())!=s.effect)releaseOwnership(s.effect);
            else if(s.world.getGameTime()>=s.deadline)clear(s); // keep the no-save marker until natural removal
        }
    }
    static void leave(EntityLeaveLevelEvent e){
        if(!main(e.getLevel()))return;
        if(e.getEntity() instanceof MonsterSpitProjectile p)FLIGHTS.remove(p);
        for(var s:List.copyOf(EFFECTS.values()))if(s.foe.get()==e.getEntity())clear(s);
    }
    static void stopped(ServerStoppedEvent e){
        FLIGHTS.values().removeIf(f->f.world.getServer()==e.getServer());
        for(var s:List.copyOf(EFFECTS.values()))if(s.world.getServer()==e.getServer())releaseOwnership(s.effect);
    }
}
