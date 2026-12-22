package dev.tensura.aci;

import com.github.hvnbael.trnightmare.entity.breath.ZombieBreathProjectile;
import dev.tensura.aci.mixin.ScopedNativePegasusContactFrame;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.manascore.skill.impl.TickingSkill;
import io.github.manasmods.tensura.ability.magic.Magic;
import io.github.manasmods.tensura.damage.*;
import io.github.manasmods.tensura.entity.monster.GreaterDaemonEntity;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.storage.ability.AbilitySlot;
import io.github.manasmods.tensura.storage.ep.IExistence;
import io.github.manasmods.tensura.util.EnergyHelper;
import java.util.*;
import java.util.function.*;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.level.*;
import net.minecraft.world.phys.*;

/** One authentic nonlethal Zombie Breath channel, including both native corrosion and spiritual output. */
public enum ScopedZombieBreath implements AciApi.Adapter {
    INPUT;
    public static final String TYPE="com.github.hvnbael.trnightmare.ability.magic.necromancy.ZombieBreathMagic";
    private static final ResourceLocation ID=ResourceLocation.parse("trnightmare:zombie_breath");
    private static final int CHANT=20,LIFE=10;
    private static final double MP=120D,RANGE=8D,EPS=1e-6;
    private static final class Pin {static final boolean EXACT=VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()
        &&OfflinePackProjectileProfile.matchesManifest("/aci/profiles/skeleton-250.sha256",68);}
    public interface Woven {}
    private static final class Cast {
        final GreaterDaemonEntity a;final Warden t;final ManasSkillInstance i;final ServerLevel w;final int key,preset;
        final CompoundTag tag=new CompoundTag();final long started;
        TickingSkill held;AbilitySlot slot;int tick=-1,bills;boolean attempt,armed,closed,failed;
        ZombieBreathProjectile p;long born;
        Cast(GreaterDaemonEntity a,Warden t,ManasSkillInstance i,int key,int preset){
            this.a=a;this.t=t;this.i=i;this.key=key;this.preset=preset;w=(ServerLevel)a.level();started=w.getGameTime();
        }
    }
    private static final class Hit {
        final Cast c;DamageSource primary,secondary,spirit;
        int physicalAttempts;boolean entered,split,spiritStarted,spiritBound,spiritWritten,failed;
        Hit(Cast c){this.c=c;}
    }
    private static final Map<Mob,Cast> RUNS=new IdentityHashMap<>();
    private static final Map<ZombieBreathProjectile,Cast> SHOTS=new WeakHashMap<>();
    private static final ThreadLocal<Cast> PRESS=new ThreadLocal<>(),HOLD=new ThreadLocal<>();
    private static final ThreadLocal<Hit> CONTACT=new ThreadLocal<>(),DEEP=new ThreadLocal<>();
    private static final class Declined extends RuntimeException{Declined(){super(null,null,false,false);}}
    static ScopedZombieBreath adapter(ManasSkillInstance i){
        return Settings.enabled&&Settings.verifiedDefaults&&Settings.nightmaresMagic&&Settings.scopedZombieBreath
            &&!Settings.legacyNativeAdapters&&Pin.EXACT&&i!=null&&ID.equals(i.getSkillId())&&i.getModes()==1
            &&i.getSkill() instanceof Magic&&i.getSkill() instanceof Woven&&i.getSkill().getClass().getName().equals(TYPE)?INPUT:null;
    }
    private static boolean resident(Mob a,ServerLevel w){
        return a.level()==w&&w.getEntity(a.getUUID())==a&&w.getEntity(a.getId())==a&&a.isAlive()&&!a.isRemoved()
            &&!a.isPassenger()&&!a.isVehicle()&&!a.isNoAi()&&!a.isBaby()&&!a.isInvulnerable()&&!a.isInLiquid()
            &&!NativeOrigins.changing(a)&&!StockCastOwnership.blocksAci(a)&&NativeOwnership.confirmedUnowned(a)
            &&!SerpentLance.summoned(a)&&w.getNearestPlayer(a,48D)==null;
    }
    private static boolean safeFoe(Cast f){
        var t=f.t;var ep=TensuraStorages.getExistenceFrom(t);
        var r=t.getEffect(TensuraMobEffects.getReference(TensuraMobEffects.OGRE_BERSERKER));
        return Float.isFinite(t.getHealth())&&t.getHealth()>0F&&t.getMaxHealth()==500F
            &&t.getAbsorptionAmount()==0F&&(r==null||r.getAmplifier()<1)&&ScopedNuclearProtection.clear(t)
            &&ep!=null&&Double.isFinite(ep.getSpiritualHealth())&&ep.getSpiritualHealth()>50D;
    }
    private static boolean live(Cast f){
        var a=f.a;var t=f.t;var i=f.i;var w=f.w;
        if(f.failed||adapter(i)==null||!w.getServer().isSameThread()||a.getClass()!=GreaterDaemonEntity.class||t.getClass()!=Warden.class
            ||!resident(a,w)||!resident(t,w)||Combat.operatorDisabled(a)||!a.canAttack(t)||!t.canAttack(a)||a.getTarget()!=t||t.getTarget()!=a
            ||a.distanceToSqr(t)>(RANGE+3D)*(RANGE+3D)||!NativeOwnership.singleOwnerLane(a,t,null)||DragonForceModes.carrying(a)
            ||!safeFoe(f)||w.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)||a.hasInfiniteMaterials()
            ||i.isTemporarySkill()||i.isSubInstance()||i.shouldRemove()||i.isToggled()||!i.canInteractSkill(a)||i.getMastery()<0D
            ||!Double.isFinite(i.getMastery()))return false;
        var ss=SkillAPI.getSkillsFrom(a);return ss!=null&&ss.getSkill(ID).orElse(null)==i;
    }
    private static boolean startable(Cast f){
        var m=(Magic)f.i.getSkill();var ep=TensuraStorages.getExistenceFrom(f.a);double cap=EnergyHelper.getMaxMagicule(f.a);
        return !f.i.isMastered(f.a)&&m.getCastingTime(f.i,f.a)==CHANT&&m.getMagiculeCost(f.a,f.i,0)==MP
            &&m.getAuraCost(f.a,f.i,0)==0D&&!f.i.onCoolDown(0)&&f.i.canActivateSkill(f.a,0)
            &&ep!=null&&Double.isFinite(ep.getAura())&&Double.isFinite(ep.getMagicule())&&Double.isFinite(cap)
            &&cap>0D&&ep.getMagicule()>=(3-f.bills)*MP+Math.max(1D,cap*.1D)&&f.t.getHealth()>230F;
    }
    private static boolean finite(Vec3 v){return v!=null&&Double.isFinite(v.x)&&Double.isFinite(v.y)&&Double.isFinite(v.z);}
    private static boolean loaded(Cast f,AABB b){
        return b.minY>=f.w.getMinBuildHeight()&&b.maxY<f.w.getMaxBuildHeight()&&f.w.getWorldBorder().isWithinBounds(b)
            &&f.w.hasChunksAt(BlockPos.containing(b.minX,b.minY,b.minZ),BlockPos.containing(b.maxX,b.maxY,b.maxZ));
    }
    private static boolean clear(Cast f,Entity except,Vec3 from,Vec3 to,AABB area){
        return finite(from)&&finite(to)&&loaded(f,area)
            &&f.w.clip(new ClipContext(from,to,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,except)).getType()==HitResult.Type.MISS
            &&f.w.getEntities(except,area,e->e!=f.a&&e!=f.t&&e.isAlive()&&(e.isPickable()||e.canBeCollidedWith())).isEmpty();
    }
    private static boolean aim(Cast f){
        var a=f.a;var t=f.t;
        if(!a.onGround()||!a.hasLineOfSight(t)||a.distanceToSqr(t)<4D||a.distanceToSqr(t)>RANGE*RANGE||a.isUsingItem()||a.isSleeping())return false;
        a.lookAt(Anchor.EYES,t.getBoundingBox().getCenter());a.setYHeadRot(a.getYRot());
        Vec3 from=a.getEyePosition().add(0D,-.25D,0D),to=t.getBoundingBox().getCenter();
        return clear(f,a,from,to,new AABB(from,to).inflate(1.5D));
    }
    private static Cast draft(Mob a,LivingEntity t,ManasSkillInstance i,int k){
        if(!(a instanceof GreaterDaemonEntity g)||!(a.level() instanceof ServerLevel)||!(t instanceof Warden w))return null;
        var s=TensuraStorages.getAbilityFrom(a);return s==null?null:new Cast(g,w,i,k,s.getActivePreset());
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        var f=draft(a,a.getTarget(),i,-1);
        return f!=null&&live(f)&&startable(f)&&!RUNS.containsKey(a)&&a.distanceToSqr(f.t)<=RANGE*RANGE&&a.distanceToSqr(f.t)>=4D;
    }
    static boolean aim(Mob a,LivingEntity t,ManasSkillInstance i){
        var f=RUNS.get(a);if(f==null)f=draft(a,t,i,-1);
        return f!=null&&f.t==t&&f.i==i&&live(f)&&startable(f)&&aim(f);
    }
    public int mode(){return 0;} public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    public int castTicks(Mob a,ManasSkillInstance i){return CHANT;}
    public double range(Mob a,ManasSkillInstance i){return RANGE;}
    public double priority(){return 80D;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return t==a.getTarget()&&candidate(a,i);}
    private static boolean currentSlot(Cast f){
        var s=TensuraStorages.getAbilityFrom(f.a);if(s==null||s.getActivePreset()!=f.preset)return false;
        var l=s.getAbilitySlots(f.preset);return f.key>=0&&f.key<l.size()&&l.get(f.key)==f.slot
            &&s.isAbilityInActivePreset(f.key,f.i.getSkill(),0);
    }
    private static boolean takeSlot(Cast f){
        var s=TensuraStorages.getAbilityFrom(f.a);if(s==null||s.getActivePreset()!=f.preset)return false;
        var l=s.getAbilitySlots(f.preset);
        if(f.key<0||f.key>=l.size())return false;
        f.slot=l.get(f.key);return currentSlot(f);
    }
    private static boolean held(Cast f,TickingSkill row,int tick){
        var s=SkillAPI.getSkillsFrom(f.a);return s!=null&&row!=null&&row==f.held&&row.getDuration()==tick
            &&row.matches(f.i.getSkill(),0,f.key)&&s.getHeldSkills().stream().anyMatch(h->h==row);
    }
    static boolean press(Mob a,LivingEntity t,ManasSkillInstance i,int key,BooleanSupplier stock){
        var f=draft(a,t,i,key);var s=SkillAPI.getSkillsFrom(a);
        if(f==null||s==null||!s.getHeldSkills().isEmpty()||PRESS.get()!=null||RUNS.containsKey(a)||RUNS.size()>=16
            ||!live(f)||!startable(f)||!aim(f)||!takeSlot(f))return false;
        PRESS.set(f);try{
            if(!stock.getAsBoolean()||!f.attempt||s.getHeldSkills().size()!=1)return false;
            f.held=s.getHeldSkills().getFirst();
            if(!held(f,f.held,0)||!live(f)||!currentSlot(f))return false;
            RUNS.put(a,f);return true;
        }catch(Declined no){return false;}finally{PRESS.remove();}
    }
    public static CompoundTag privatePressTag(ManasSkillInstance i,LivingEntity a,int key,int mode,Supplier<CompoundTag> stock){
        var f=PRESS.get();if(f==null||f.a!=a)return stock.get();
        if(f.attempt||i!=f.i||key!=f.key||mode!=0||!live(f)||!currentSlot(f))throw new Declined();
        f.attempt=true;return f.tag;
    }
    static boolean hold(Mob a,LivingEntity t,ManasSkillInstance i,TickingSkill row,int key,BooleanSupplier stock,Runnable release){
        var f=RUNS.get(a);int tick=row.getDuration();
        if(f==null||f.t!=t||f.i!=i||f.key!=key||!held(f,row,tick)||!takeSlot(f)||HOLD.get()!=null
            ||!live(f)||tick!=f.tick+1||tick>CHANT+1)return false;
        if(tick==CHANT+1){
            if(!f.armed||f.p==null||f.bills!=3)return false;
            f.closed=true;release.run();return false;
        }
        if(!startable(f)||!aim(f))return false;
        f.tick=tick;HOLD.set(f);try{
            if(!stock.getAsBoolean()||!live(f)||!currentSlot(f))return false;
            if(tick==CHANT){f.armed=f.p!=null&&f.bills==3&&f.w.getEntity(f.p.getUUID())==f.p;return f.armed;}
            return true;
        }catch(Declined no){return false;}finally{HOLD.remove();}
    }
    static void finish(Mob a,ManasSkillInstance i){
        var f=RUNS.get(a);if(f==null||f.i!=i)return;
        RUNS.remove(a,f);if(!f.armed&&f.p!=null&&!f.p.isRemoved())f.p.discard();
    }
    public static boolean circle(LivingEntity a,ManasSkillInstance i){var f=HOLD.get();return f==null||f.a!=a||f.i!=i;}
    public static boolean debit(LivingEntity a,ManasSkillInstance i,int m,BooleanSupplier stock){
        var f=HOLD.get();if(f==null||f.a!=a)return stock.getAsBoolean();
        if(i!=f.i||m!=0||f.tick%10!=0||f.tick/10!=f.bills||!live(f)||!startable(f)||!currentSlot(f))return true;
        var ep=TensuraStorages.getExistenceFrom(a);double mp=ep.getMagicule(),ap=ep.getAura();
        if(stock.getAsBoolean())return true;
        if(TensuraStorages.getExistenceFrom(a)!=ep||ep.getMagicule()!=mp-MP||ep.getAura()!=ap)throw new Declined();
        f.bills++;return false;
    }
    public static boolean place(Level w,Entity e,BooleanSupplier stock){
        var f=HOLD.get();if(f==null)return stock.getAsBoolean();
        if(!(e instanceof ZombieBreathProjectile p)||p.getOwner()!=f.a)return stock.getAsBoolean();
        if(f.p!=null||f.tick!=CHANT||f.bills!=3||w!=f.w||!live(f)||!currentSlot(f)||!shape(f,p)
            ||p.getAge()!=0||!loaded(f,p.getBoundingBox())||p.position().distanceToSqr(f.a.getEyePosition())>4D)return false;
        f.p=p;f.born=f.w.getGameTime();SHOTS.put(p,f);
        if(!stock.getAsBoolean()||f.w.getEntity(p.getUUID())!=p||!shape(f,p)||!live(f)){
            p.discard();f.failed=true;return false;
        }
        return true;
    }
    private static boolean shape(Cast f,ZombieBreathProjectile p){
        return p.getClass()==ZombieBreathProjectile.class&&p.level()==f.w&&p.getOwner()==f.a&&p.getSkill()==f.i&&p.getMode()==0
            &&p.getLife()==LIFE&&p.getDamage()==150F&&p.getSecondaryDamage()==50F&&p.getSize()==2F&&p.getSpeed()==.9F&&p.isNoGravity()
            &&!p.isPiercingEntity()&&!p.isElementalAttack()&&p.getDelayTick()==0&&p.getHitRadius()==0F&&p.getExplosionRadius()==0F
            &&p.getEffectRange()==0F&&p.getMobEffect()==null&&p.getArmorHurt()==0&&p.getBurnTicks()==0&&p.getKnockForce()==0F
            &&p.getDamageType()==TensuraDamageTypes.CORROSION&&p.getSecondaryDamageType()==TensuraDamageTypes.CORROSION
            &&finite(p.position())&&finite(p.getDeltaMovement())&&p.getDeltaMovement().lengthSqr()<=2.25D;
    }
    private static Cast shot(Entity e){return e instanceof ZombieBreathProjectile p?SHOTS.get(p):null;}
    public static boolean marked(Entity e){return shot(e)!=null;}
    private static boolean authorized(Cast f){
        return f.armed&&!f.failed&&f.p!=null&&!f.p.isRemoved()&&f.w.getEntity(f.p.getUUID())==f.p&&
            f.w.getGameTime()-f.born<=LIFE+1L&&f.p.getAge()<=LIFE&&shape(f,f.p)&&live(f);
    }
    public static boolean flight(Entity e){
        var f=shot(e);if(f==null)return true;var p=f.p;var v=p.getDeltaMovement();
        var bounds=p.getBoundingBox().move(v.normalize()).expandTowards(v);
        return authorized(f)&&v.lengthSqr()>EPS
            &&clear(f,p,p.position(),p.position().add(v),bounds.inflate(.2D))
            &&!f.w.getBlockCollisions(p,bounds.deflate(.02D)).iterator().hasNext();
    }
    public static boolean canHit(Entity e,Entity t){var f=shot(e);return f==null||t==f.t&&authorized(f);}
    public static void contact(Entity p,Entity t,Runnable stock){
        var f=shot(p);if(f==null){stock.run();return;}
        if(!flight(p)||t!=f.t||f.t.getHealth()<=210F||CONTACT.get()!=null)return;
        var h=new Hit(f);CONTACT.set(h);
        try{stock.run();}catch(Declined rejected){f.failed=true;f.p.discard();}finally{CONTACT.remove();}
    }
    public static boolean initialIframe(Entity p,Entity t,int n){
        var f=shot(p);if(f==null)return true;var h=CONTACT.get();
        return h!=null&&h.c==f&&t==f.t&&n==0&&!h.entered&&authorized(f)&&f.t.getHealth()>210F;
    }
    public static boolean coreDamage(Entity p,Entity t,BooleanSupplier stock){
        var f=shot(p);if(f==null)return stock.getAsBoolean();
        var h=CONTACT.get();if(h==null||h.c!=f||t!=f.t||h.entered||!authorized(f))return false;
        h.entered=true;return stock.getAsBoolean();
    }
    private static boolean attributed(Hit h,DamageSource s){
        if(s==null||!s.is(TensuraDamageTypes.CORROSION)||s.getEntity()!=h.c.a||s.getDirectEntity()!=h.c.p
            ||!(s instanceof TensuraDamageSource x))return false;
        return x.tensura$getAbilityInstance()==h.c.i&&x.tensura$getAbilityMode()==0;
    }
    public static boolean split(Entity p,Entity t,DamageSource one,float raw,DamageSource two,float secondary,BooleanSupplier stock){
        var f=shot(p);if(f==null)return stock.getAsBoolean();
        var h=CONTACT.get();
        if(h==null||h.c!=f||h.split||!h.entered||t!=f.t||!authorized(f)||raw!=150F||secondary!=50F
            ||one==two||!attributed(h,one)||!attributed(h,two))return false;
        h.split=true;h.primary=one;h.secondary=two;
        return stock.getAsBoolean();
    }
    public static boolean physical(Entity t,DamageSource s,float amount,BooleanSupplier stock){
        var h=CONTACT.get();if(h==null||!h.split||s!=h.primary&&s!=h.secondary)return stock.getAsBoolean();
        if(t!=h.c.t||!authorized(h.c)||!attributed(h,s)||h.physicalAttempts>=2
            ||h.physicalAttempts==0&&(s!=h.secondary||amount!=50F)
            ||h.physicalAttempts==1&&(s!=h.primary||amount!=150F))return false;
        h.physicalAttempts++;
        return ScopedNativePegasusContactFrame.zombieBreath(h.c.t,s,h.c.a,h.c.p,amount,()->authorized(h.c)&&attributed(h,s),stock);
    }
    public static boolean splitIframe(Entity t,int n,DamageSource one,DamageSource two){
        var h=CONTACT.get();if(h==null||!h.split||t!=h.c.t||one!=h.primary||two!=h.secondary)return true;
        return authorized(h.c)&&(h.physicalAttempts==1&&n==0||h.physicalAttempts==2&&n==20);
    }
    public static boolean necroSpiritual(Entity p,LivingEntity t,Entity a,float n,BooleanSupplier stock){
        var f=shot(p);if(f==null)return stock.getAsBoolean();
        var h=CONTACT.get();
        if(h==null||h.c!=f||t!=f.t||a!=f.a||n!=50F||!h.entered||!h.split||h.spiritStarted||!authorized(f))return false;
        h.spiritStarted=true;DEEP.set(h);
        try{return stock.getAsBoolean()&&h.spiritWritten;}catch(Declined no){return false;}
        finally{DEEP.remove();}
    }
    public static boolean spiritBody(LivingEntity t,Entity a,DamageSource raw,float n,float roll,BooleanSupplier stock){
        var h=DEEP.get();if(h==null||t!=h.c.t||a!=h.c.a)return stock.getAsBoolean();
        if(h.spiritBound||raw!=null||n!=50F||!authorized(h.c))return false;
        h.spiritBound=true;return stock.getAsBoolean();
    }
    public static DamageSource spiritSource(Level w,ResourceKey<DamageType> kind,Entity a,Supplier<DamageSource> stock){
        var h=DEEP.get();if(h==null||a!=h.c.a)return stock.get();
        if(!h.spiritBound||h.spirit!=null||w!=h.c.w||kind!=TensuraDamageTypes.SOUL_SCATTER||!authorized(h.c))throw new Declined();
        var d=stock.get();if(!nativeSoul(h,d))throw new Declined();
        h.spirit=d;return d;
    }
    private static boolean nativeSoul(Hit h,DamageSource d){
        return d!=null&&d.is(TensuraDamageTypes.SOUL_SCATTER)&&d.getEntity()==h.c.a&&d.getDirectEntity()==h.c.a;
    }
    public static void spiritWrite(IExistence ep,double after,DamageSource raw,Changeable<?> source,Changeable<?> amount,Runnable stock){
        var h=DEEP.get();if(h==null||raw!=h.spirit){stock.run();return;}
        double prior=ep.getSpiritualHealth();
        if(!nativeSoul(h,raw)||h.spiritWritten||source.get()!=raw||!(amount.get() instanceof Number n)
            ||!Double.isFinite(after)||after<=0D||!Double.isFinite(prior)||!Double.isFinite(n.doubleValue())
            ||n.doubleValue()<=0D||n.doubleValue()>50D||Math.abs((prior-after)-n.doubleValue())>EPS
            ||ep!=TensuraStorages.getExistenceFrom(h.c.t)||!authorized(h.c))throw new Declined();
        stock.run();h.spiritWritten=ep.getSpiritualHealth()==after;
    }
    public static boolean protectedSpirit(LivingEntity t,Entity a){var h=DEEP.get();return h!=null&&h.c.t==t&&h.c.a==a;}
    public static void noLearning(LivingEntity t,Entity a){if(protectedSpirit(t,a))throw new Declined();}
    public static void noLethal(){if(DEEP.get()!=null)throw new Declined();}
    static void leave(net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent e){
        Entity x=e.getEntity();if(x instanceof ZombieBreathProjectile p){SHOTS.remove(p);return;}
        for(var f:List.copyOf(RUNS.values()))if(f.a==x||f.t==x){f.failed=true;RUNS.remove(f.a,f);}
        for(var f:List.copyOf(SHOTS.values()))if(f.a==x||f.t==x){f.failed=true;if(f.p!=null&&!f.p.isRemoved())f.p.discard();}
    }
    static void stopped(net.neoforged.neoforge.event.server.ServerStoppedEvent e){
        RUNS.values().removeIf(f->f.w.getServer()==e.getServer());SHOTS.values().removeIf(f->f.w.getServer()==e.getServer());
    }
    public static boolean blocked(LivingEntity t,DamageSource s){
        var h=CONTACT.get();return h!=null&&t==h.c.t&&s!=null&&(s==h.primary||s==h.secondary);
    }
}
