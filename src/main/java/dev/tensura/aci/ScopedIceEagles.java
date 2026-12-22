package dev.tensura.aci;

import com.github.hvnbael.trnightmare.ability.magic.maker.MakeMagic;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.damage.*;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.EnergyHelper;
import java.lang.ref.WeakReference;
import java.util.*;
import java.util.function.*;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;

/** Six exact provider-created transient bodies, one paid MakeMagic release and one retained hostile. */
public enum ScopedIceEagles implements AciApi.Adapter {
    INPUT;
    public static final String SKILL="com.github.hvnbael.trnightmare.ability.magic.maker.IceMoldEagles";
    public static final String BODY="com.github.hvnbael.trnightmare.entity.maker.IceEagleEntity";
    private static final ResourceLocation ID=ResourceLocation.parse("trnightmare:ice_molding_eagles");
    private static final int COUNT=6,LIFE=100,CD=6,MP=1200;
    private static final float DAMAGE=30.38F;
    private static final double RANGE=18,SEEK=24;
    public interface Hook {}
    public interface Mark {
        Object aci$eagleLease();void aci$eagleLease(Object v);DamageSource aci$eagleSource();
    }
    private static final ClassValue<Optional<java.lang.reflect.Method>> CFG=new ClassValue<>(){
        protected Optional<java.lang.reflect.Method> computeValue(Class<?> c) {
            try {var m=c.getDeclaredMethod("cfg");return m.trySetAccessible()?Optional.of(m):Optional.empty();}
            catch(ReflectiveOperationException|RuntimeException|LinkageError bad){return Optional.empty();}
        }
    };
    private static boolean pinned(ManasSkillInstance i){
        if(i==null||!ID.equals(i.getSkillId())||i.getModes()!=1||!(i.getSkill() instanceof Hook)||!i.getSkill().getClass().getName().equals(SKILL)
            ||!Settings.iceMoldEagles||!Settings.enabled||!Settings.verifiedDefaults||Settings.legacyNativeAdapters
            ||!OfflinePackProjectileProfile.matches()||!VerifiedLanes.pinnedCore()||!StockCastOwnership.pinnedPair())return false;
        try {
            var m=CFG.get(i.getSkill().getClass()).orElse(null);if(m==null)return false;
            var c=m.invoke(null);if(c==null)return false;
            String[] k={"castTicks","magiculeCost","cooldown","eagles","damage","lifetimeTicks","speed","turnRate","seekRange"};
            double[] expect={10,MP,CD,COUNT,DAMAGE,LIFE,.9,.22,SEEK};
            for(int j=0;j<k.length;j++)if(!(c.getClass().getField(k[j]).get(c) instanceof Number n)||n.doubleValue()!=expect[j])return false;
            return true;
        }catch(ReflectiveOperationException|RuntimeException|LinkageError bad){return false;}
    }
    static boolean shape(ManasSkillInstance i){return pinned(i);}
    static boolean candidate(Mob a,ManasSkillInstance i){return INPUT.eligible(a,a.getTarget(),i);}
    public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    public double priority(){return 66;}
    public int mode(){return 0;}
    public double range(Mob a,ManasSkillInstance i){return RANGE;}
    public int castTicks(Mob a,ManasSkillInstance i){return i.getSkill() instanceof MakeMagic m?m.getCastingTime(i,a):-1;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    private static boolean loaded(ServerLevel w,AABB b){
        return w.getWorldBorder().isWithinBounds(b)&&w.hasChunksAt(BlockPos.containing(b.minX,b.minY,b.minZ),BlockPos.containing(b.maxX,b.maxY,b.maxZ));
    }
    private static boolean pair(Mob a,LivingEntity t,ManasSkillInstance i){
        if(!pinned(i)||a.getClass()!=GoblinEntity.class||t==null||t.getClass()!=Zombie.class||a.getTarget()!=t||((Mob)t).getTarget()!=a
            ||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()||t.level()!=w||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t
            ||!a.isAlive()||!t.isAlive()||t.isInvulnerable()||a.isBaby()||t.isBaby()||a.isNoAi()||((Mob)t).isNoAi()
            ||a.isPassenger()||a.isVehicle()||t.isPassenger()||t.isVehicle()||StockCastOwnership.blocksAci(a)
            ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)||!NativeOwnership.singleOwnerLane(a,t,null)
            ||SerpentLance.summoned(a)||SerpentLance.summoned((Mob)t)||!Combat.eligibleBaseDelayedAttack(a,t)||!a.hasLineOfSight(t)
            ||w.getNearestPlayer(a,64)!=null||w.getNearestPlayer(t,64)!=null||a.distanceToSqr(t)>RANGE*RANGE
            ||!loaded(w,new AABB(a.getEyePosition(),t.getEyePosition()).inflate(28))
            ||!Double.isFinite(i.getMastery())||i.getMastery()<0||i.isMastered(a)||i.isTemporarySkill()||i.isSubInstance()||i.shouldRemove()
            ||!i.canInteractSkill(a)||!(i.getSkill() instanceof MakeMagic m)||m.getMagiculeCost(a,i,0)!=MP||m.getAuraCost(a,i,0)!=0)return false;
        var bag=SkillAPI.getSkillsFrom(a);return bag!=null&&bag.getSkill(ID).orElse(null)==i;
    }
    private static final WeakHashMap<Mob,WeakReference<Frame>> GROUPS=new WeakHashMap<>();
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){
        if(!pair(a,t,i)||a.distanceToSqr(t)<16||i.onCoolDown(0)||!i.canActivateSkill(a,0)||castTicks(a,i)<1||castTicks(a,i)>10)return false;
        var w=(ServerLevel)a.level();var group=GROUPS.get(a);var f=group==null?null:group.get();
        if(f!=null&&f.armed&&!f.revoked&&w.getGameTime()-f.born<=LIFE)return false;
        if(!w.getEntitiesOfClass(Projectile.class,a.getBoundingBox().inflate(28),e->e.getClass().getName().equals(BODY)&&e.getOwner()==a).isEmpty())return false;
        var e=TensuraStorages.getExistenceFrom(a);double max=EnergyHelper.getMaxMagicule(a);
        return e!=null&&Double.isFinite(max)&&max>0&&Double.isFinite(e.getAura())&&Double.isFinite(e.getMagicule())&&e.getMagicule()>=MP+Math.max(1,max*.10);
    }
    static boolean aim(Mob a,LivingEntity t,ManasSkillInstance i){
        if(!candidate(a,i)||t!=a.getTarget())return false;
        a.lookAt(Anchor.EYES,t.getBoundingBox().getCenter());a.setYHeadRot(a.getYRot());return true;
    }
    private static final class Frame {
        final Mob a;final LivingEntity t;final ManasSkillInstance i;final int slot;final ServerLevel w;final long born;
        final ArrayList<Projectile> spawned=new ArrayList<>(COUNT);
        boolean entered,attempted,paid,picked,armed,revoked;
        Frame(Mob a,LivingEntity t,ManasSkillInstance i,int slot){this.a=a;this.t=t;this.i=i;this.slot=slot;w=(ServerLevel)a.level();born=w.getGameTime();}
        boolean live(){return !revoked&&pair(a,t,i)&&a.level()==w;}
        boolean slot(){var s=TensuraStorages.getAbilityFrom(a);return s!=null&&s.isAbilityInActivePreset(slot,i.getSkill(),0);}
    }
    private static final class Lease {
        final Frame f;final Projectile e;boolean spent;int damageDepth;DamageSource first,second;
        Lease(Frame f,Projectile e){this.f=f;this.e=e;}
        boolean live(){
            var w=f.w;var pos=e.position();var v=e.getDeltaMovement();
            return f.armed&&f.live()&&e.level()==w&&!e.isRemoved()&&e.getOwner()==f.a&&w.getEntity(e.getUUID())==e
              &&w.getGameTime()>=f.born&&w.getGameTime()-f.born<=LIFE&&e.tickCount<=LIFE&&Double.isFinite(v.lengthSqr())&&v.lengthSqr()<=4
              &&pos.distanceToSqr(f.a.position())<=28*28&&loaded(w,new AABB(pos,pos.add(v)).inflate(2));
        }
    }
    private static final ThreadLocal<Frame> ARM=new ThreadLocal<>();
    private static final ThreadLocal<Lease> CONTACT=new ThreadLocal<>();
    private static final class Declined extends RuntimeException {Declined(){super(null,null,false,false);}}
    private static Lease lease(Object body){return body instanceof Mark m&&m.aci$eagleLease() instanceof Lease l?l:null;}
    static boolean release(Mob a,LivingEntity t,ManasSkillInstance i,int key,Runnable stock){
        if(ARM.get()!=null||!aim(a,t,i))return false;
        var f=new Frame(a,t,i,key);if(!f.slot()||!f.live())return false;
        ARM.set(f);
        try {
            stock.run();
            if(!f.paid||f.spawned.size()!=COUNT||!f.live()||!f.slot()||i.getCoolDown(0)!=CD)return false;
            f.armed=true;GROUPS.put(a,new WeakReference<>(f));return true;
        }catch(Declined e){return false;}
        finally {
            ARM.remove();
            if(!f.armed){f.revoked=true;for(var e:f.spawned)if(lease(e)!=null&&!e.isRemoved())e.discard();}
        }
    }
    public static void enter(MakeMagic m,LivingEntity a,ManasSkillInstance i,int held,int key,int mode,Runnable stock){
        var f=ARM.get();if(f==null||a!=f.a){stock.run();return;}
        if(f.entered||f.i!=i||i.getSkill()!=m||key!=f.slot||mode!=0||held!=INPUT.castTicks(f.a,i)||!f.live()||!f.slot())return;
        f.entered=true;stock.run();
    }
    public static boolean debit(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier out){
        var f=ARM.get();if(f==null||f.a!=a)return out.getAsBoolean();
        if(!f.entered||f.attempted||f.i!=i||mode!=0||!f.live()||!f.slot()||!candidate(f.a,i))return true;
        f.attempted=true;var e=TensuraStorages.getExistenceFrom(a);double mp=e.getMagicule(),ap=e.getAura();
        if(out.getAsBoolean())return true;
        f.paid=TensuraStorages.getExistenceFrom(a)==e&&Math.abs(mp-e.getMagicule()-MP)<1e-6&&e.getAura()==ap;return !f.paid;
    }
    public static List<LivingEntity> roster(LivingEntity a,ServerLevel w,double reach,int count,Supplier<List<LivingEntity>> stock){
        var f=ARM.get();if(f==null||f.a!=a)return stock.get();
        if(!f.paid||f.picked||!f.live()||!f.slot()||w!=f.w||reach!=SEEK||count!=COUNT)throw new Declined();
        var original=stock.get();if(original.stream().noneMatch(t->t==f.t)||!f.live())throw new Declined();
        f.picked=true;return List.of(f.t);
    }
    private static boolean source(Frame f,DamageSource s){
        return s!=null&&s.getEntity()==f.a&&s instanceof TensuraDamageSource ds&&ds.tensura$getAbilityInstance()==f.i&&ds.tensura$getAbilityMode()==0;
    }
    public static boolean spawn(ServerLevel w,Entity e,LivingEntity a,DamageSource s,float damage,BooleanSupplier stock){
        var f=ARM.get();if(f==null||f.a!=a)return stock.getAsBoolean();
        if(!f.picked||!f.paid||f.spawned.size()>=COUNT||w!=f.w||!f.live()||!f.slot()||damage!=DAMAGE||!source(f,s)
            ||!(e instanceof Projectile p)||!(e instanceof Mark m)||m.aci$eagleLease()!=null||m.aci$eagleSource()!=s
            ||!e.getClass().getName().equals(BODY)||e.shouldBeSaved()||p.getOwner()!=a||e.level()!=w||!loaded(w,e.getBoundingBox())
            ||w.getBlockCollisions(e,e.getBoundingBox()).iterator().hasNext()||e.position().distanceToSqr(a.getEyePosition())>9)throw new Declined();
        m.aci$eagleLease(new Lease(f,p));f.spawned.add(p);
        if(!stock.getAsBoolean()||w.getEntity(e.getUUID())!=e||!f.live()||!f.slot())throw new Declined();
        return true;
    }
    public static void tick(Entity body,Runnable stock){
        var l=lease(body);if(l==null){stock.run();return;}
        if(body.level().isClientSide()){stock.run();return;}
        if(!l.live()||CONTACT.get()!=null){if(!body.isRemoved())body.discard();return;}
        CONTACT.set(l);try{stock.run();}finally{CONTACT.remove();}
    }
    public static LivingEntity prey(Entity e,Supplier<LivingEntity> stock){
        var l=lease(e);if(l==null)return stock.get();
        if(!l.live()||CONTACT.get()!=l){e.discard();return null;}
        var pick=stock.get();if(pick==l.f.t&&l.live())return pick;
        e.discard();return null;
    }
    public static <T extends Entity> List<T> targets(Entity e,ServerLevel w,Class<T> type,AABB box,Predicate<? super T> p,
        Function<Predicate<? super T>,List<T>> stock) {
        var l=lease(e);if(l==null)return stock.apply(p);
        if(!l.live()||CONTACT.get()!=l||w!=l.f.w||!loaded(w,box)||!type.equals(LivingEntity.class))return List.of();
        return stock.apply(t->t==l.f.t&&p.test(t));
    }
    public static boolean strike(Entity e,LivingEntity t,DamageSource s,float damage){
        var l=lease(e);if(l==null)return true;
        if(l.spent||CONTACT.get()!=l||!l.live()||t!=l.f.t||!source(l.f,s)||((Mark)e).aci$eagleSource()!=s||damage!=DAMAGE)return false;
        return l.spent=true;
    }
    public static boolean hit(Entity e,LivingEntity t,DamageSource s,float damage,BooleanSupplier stock){
        var l=lease(e);if(l==null)return stock.getAsBoolean();
        if(!strike(e,t,s,damage)||l.damageDepth!=0)return false;
        l.damageDepth++;
        try{return stock.getAsBoolean();}finally{l.damageDepth--;}
    }
    private static boolean shares(Lease l,DamageSource original){
        return l!=null&&l.damageDepth!=0&&((Mark)l.e).aci$eagleSource()==original;
    }
    public static boolean actualDamage(LivingEntity t,DamageSource s,DamageSource original){
        var l=CONTACT.get();if(!shares(l,original))return true;
        return l.spent&&l.live()&&t==l.f.t&&source(l.f,s);
    }
    public static boolean split(Entity t,DamageSource first,DamageSource second,DamageSource original,BooleanSupplier stock){
        var l=CONTACT.get();if(!shares(l,original))return stock.getAsBoolean();
        if(t!=l.f.t||!l.spent||!l.live()||l.first!=null||!source(l.f,first)||!source(l.f,second))return false;
        l.first=first;l.second=second;try{return stock.getAsBoolean();}finally{l.first=l.second=null;}
    }
    public static boolean splitNext(Entity t,DamageSource first,DamageSource second){
        var l=CONTACT.get();if(l==null||l.first==null||!(first==l.first&&second==l.second||first==l.second&&second==l.first))return true;
        return t==l.f.t&&l.spent&&l.live();
    }
    public static boolean secondary(Entity e,LivingEntity t,LivingEntity a){
        var l=lease(e);return l==null||CONTACT.get()==l&&l.spent&&l.live()&&t==l.f.t&&a==l.f.a;
    }
    public static boolean status(LivingEntity t,net.minecraft.world.effect.MobEffectInstance e,Entity owner) {
        var l=CONTACT.get();
        return l==null||l.spent&&l.live()&&t==l.f.t&&owner==l.f.a&&e.getDuration()==60&&e.getAmplifier()==0
            &&e.is(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN)&&!t.hasEffect(e.getEffect());
    }
    public static boolean freeze(LivingEntity t,int ticks){var l=CONTACT.get();return l==null||l.spent&&l.live()&&t==l.f.t&&ticks==70;}
    public static boolean collision(Entity a,Entity b){return lease(a)!=null||lease(b)!=null;}
    public static void target(LivingChangeTargetEvent e) {
        if(e.isCanceled()||!(e.getEntity() instanceof Mob a))return;
        revoke(ARM.get(),e);var c=CONTACT.get();if(c!=null)revoke(c.f,e);
        var self=GROUPS.get(a);if(self!=null)revoke(self.get(),e);
        if(a.getTarget() instanceof Mob m){var foe=GROUPS.get(m);if(foe!=null)revoke(foe.get(),e);}
    }
    private static void revoke(Frame f,LivingChangeTargetEvent e){
        if(f!=null&&((e.getEntity()==f.a&&e.getNewAboutToBeSetTarget()!=f.t)||(e.getEntity()==f.t&&e.getNewAboutToBeSetTarget()!=f.a)))f.revoked=true;
    }
}
