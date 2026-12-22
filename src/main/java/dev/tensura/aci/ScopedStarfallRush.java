package dev.tensura.aci;

import dev.tensura.aci.mixin.ScopedNightmareStarfallAccess;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.manascore.skill.impl.TickingSkill;
import io.github.manasmods.tensura.ability.magic.Magic;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.damage.TensuraDamageTypes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.EnergyHelper;
import java.lang.ref.WeakReference;
import java.util.*;
import java.util.function.*;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;

/** Exact real Starfall Rush: paid native temporary stance and original target's actual swept collision. */
public final class ScopedStarfallRush implements AciApi.Adapter {
    static final ScopedStarfallRush INPUT=new ScopedStarfallRush();
    public static final String STAR="com.github.hvnbael.trnightmare.ability.magic.space.star.";
    private static final ResourceLocation ID=ResourceLocation.parse("trnightmare:starfall_rush"),
        SPEED=ResourceLocation.parse("trnightmare:starfall_rush_speed"),STEP=ResourceLocation.parse("trnightmare:starfall_rush_step"),
        BLESS=ResourceLocation.parse("trnightmare:starlight_blessing_speed");
    private static final int CAST=10, CD=12, LIFE=100, GRACE=40;
    private static final double MP=12_000D;
    private static final float DAMAGE=54.38F;
    public interface InputHook {}
    public interface Rush{
        LivingEntity aci$starCaster();DamageSource aci$starSource();float aci$starDamage();long aci$starUntil();Vec3 aci$starLast();
    }
    private static final class Pin{
        static final boolean EXACT=OfflinePackProjectileProfile.matches()&&StockCastOwnership.pinnedPair()&&VerifiedLanes.pinnedCore();
    }
    private static final class Lease {
        final WeakReference<PathfinderMob> a;final WeakReference<Mob> t;final WeakReference<ManasSkillInstance> i;
        final ServerLevel w;final long start;
        Rush record; AttributeModifier speed,step;Long grace;boolean active,revoked,hit,turnOff;
        Lease(PathfinderMob a,Mob t,ManasSkillInstance i){
            this.a=new WeakReference<>(a);this.t=new WeakReference<>(t);this.i=new WeakReference<>(i);w=(ServerLevel)a.level();start=w.getGameTime();
        }
    }
    private static final class Run {
        final Lease l;final PathfinderMob a;final Mob t;final ManasSkillInstance i;final TickingSkill h;final int k;
        final int held; final boolean release;boolean entered,attempted,paid,installed;
        Run(PathfinderMob a,Mob t,ManasSkillInstance i,TickingSkill h,int key,int held,boolean release){
            l=new Lease(a,t,i);this.a=a;this.t=t;this.i=i;this.h=h;k=key;this.held=held;this.release=release;
        }
        boolean binding(){
            var book=SkillAPI.getSkillsFrom(a);var slots=TensuraStorages.getAbilityFrom(a);
            return !l.revoked&&l.w.getGameTime()==l.start&&live(a,t,i,true)&&book!=null&&h.matches(i.getSkill(),0,k)&&h.getDuration()==held
                &&book.getHeldSkills().stream().anyMatch(x->x==h)&&slots!=null&&slots.isAbilityInActivePreset(k,i.getSkill(),0);
        }
    }
    private static final ThreadLocal<Run> ACTION=new ThreadLocal<>();
    private static final Map<PathfinderMob,Lease> LEASES=new WeakHashMap<>();
    static boolean matches(ManasSkillInstance i){
        return Settings.enabled&&Settings.verifiedDefaults&&Settings.nightmaresMagic&&Settings.scopedStarfallRush&&!Settings.legacyNativeAdapters
            &&Pin.EXACT&&i!=null&&ID.equals(i.getSkillId())&&i.getModes()==1&&i.getSkill() instanceof InputHook
            &&i.getSkill().getClass().getName().equals(STAR+"StarfallRushMagic");
    }
    private static boolean shape(PathfinderMob a,ManasSkillInstance i){
        if(!(i.getSkill() instanceof Magic m)||m.getCastingTime(i,a)!=CAST
            ||m.getMagiculeCost(a,i,0)!=MP||m.getAuraCost(a,i,0)!=0D)return false;
        try{
            var f=m.getClass().getDeclaredMethod("cfg");if(!f.trySetAccessible())return false;
            var x=f.invoke(null);if(x==null)return false;var k=x.getClass();
            return k.getField("castTicks").getInt(x)==CAST&&k.getField("cooldown").getInt(x)==CD
                &&k.getField("durationTicks").getInt(x)==LIFE&&k.getField("fallImmunityTicks").getInt(x)==GRACE
                &&k.getField("speedBonus").getDouble(x)==2.5D&&k.getField("stepHeight").getDouble(x)==.6D
                &&k.getField("damage").getFloat(x)==DAMAGE&&k.getField("hitRadius").getDouble(x)==.6D
                &&k.getField("knockback").getDouble(x)==.6D;
        }catch(ReflectiveOperationException|RuntimeException e){return false;}
    }
    private static boolean loaded(ServerLevel w,AABB b){
        return w.getWorldBorder().isWithinBounds(b)
            &&w.hasChunksAt(BlockPos.containing(b.minX,b.minY,b.minZ),BlockPos.containing(b.maxX,b.maxY,b.maxZ));
    }
    private static boolean live(PathfinderMob a,Mob t,ManasSkillInstance i,boolean start){
        if(a==null||t==null||!matches(i)||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()
            ||t.level()!=w||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t||!a.isAlive()||!t.isAlive()
            ||a.getTarget()!=t||t.getTarget()!=a||!a.hasLineOfSight(t)||!Combat.eligibleBaseDelayedAttack(a,t)
            ||!Combat.ordinaryMovementMob(a)||StockCastOwnership.blocksAci(a)||NativeOrigins.changing(a)||NativeOrigins.changing(t)
            ||a.isBaby()||t.isBaby()||a.isNoAi()||t.isNoAi()||a.isPassenger()||a.isVehicle()||a.isSleeping()
            ||a.isUsingItem()||a.isShiftKeyDown()||a.isInLiquid()||t.isInvulnerable()||!t.isPickable()
            ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)
            ||!NativeOwnership.singleOwnerLane(a,t,null)||SerpentLance.summoned(a)||SerpentLance.summoned(t)
            ||w.getNearestPlayer(a,64)!=null||w.getNearestPlayer(t,64)!=null
            ||i.shouldRemove()||i.isTemporarySkill()||i.isSubInstance()||i.isToggled()||i.isMastered(a)
            ||!Double.isFinite(i.getMastery())||i.getMastery()<0||!i.canInteractSkill(a)||!shape(a,i))return false;
        if(a.distanceToSqr(t)>(start?81D:324D)||start&&(!a.onGround()||a.distanceToSqr(t)<6.25D))return false;
        return SkillAPI.getSkillsFrom(a)!=null&&SkillAPI.getSkillsFrom(a).getSkill(ID).orElse(null)==i
            &&loaded(w,a.getBoundingBox().inflate(4D))&&loaded(w,t.getBoundingBox().inflate(2D));
    }
    private static AttributeInstance speed(Entity e){return e instanceof LivingEntity a?a.getAttribute(Attributes.MOVEMENT_SPEED):null;}
    private static AttributeInstance step(Entity e){return e instanceof LivingEntity a?a.getAttribute(Attributes.STEP_HEIGHT):null;}
    private static boolean vacant(PathfinderMob a){
        var x=speed(a);var y=step(a);
        return x!=null&&y!=null&&x.getModifier(SPEED)==null&&x.getModifier(BLESS)==null&&y.getModifier(STEP)==null
            &&!LEASES.containsKey(a)&&!ScopedNightmareStarfallAccess.aci$rushMap().containsKey(a.getUUID())
            &&!ScopedNightmareStarfallAccess.aci$fallMap().containsKey(a.getUUID());
    }
    private static boolean budget(Mob a){
        var ex=TensuraStorages.getExistenceFrom(a);double max=EnergyHelper.getMaxMagicule(a);
        return ex!=null&&Double.isFinite(max)&&max>0D&&Double.isFinite(ex.getAura())&&Double.isFinite(ex.getMagicule())
            &&ex.getMagicule()>=MP+Math.max(1D,.1D*max);
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        return a instanceof PathfinderMob p&&a.getTarget() instanceof Mob t&&live(p,t,i,true)
            &&i instanceof ScopedHeroHakiInput.BoundInstance stored&&!stored.aci$heroCooldowns().isEmpty()
            &&vacant(p)&&budget(a)&&!i.onCoolDown(0)&&i.canActivateSkill(a,0);
    }
    public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    public int mode(){return 0;}
    public int castTicks(Mob a,ManasSkillInstance i){return CAST;}
    public double priority(){return 75;}
    public double range(Mob a,ManasSkillInstance i){return 9D;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return t==a.getTarget()&&candidate(a,i);}
    static boolean chant(Mob a,LivingEntity target,ManasSkillInstance i,TickingSkill h,int key,BooleanSupplier stock){
        if(!(a instanceof PathfinderMob p)||!(target instanceof Mob t)||target!=a.getTarget()||ACTION.get()!=null
            ||h.getDuration()<0||h.getDuration()>=CAST||!candidate(a,i))return false;
        var f=new Run(p,t,i,h,key,h.getDuration(),false);if(!f.binding())return false;
        ACTION.set(f);try{return stock.getAsBoolean();}finally{ACTION.remove();}
    }
    static boolean release(Mob a,LivingEntity target,ManasSkillInstance i,TickingSkill h,int key,Runnable stock){
        if(!(a instanceof PathfinderMob p)||!(target instanceof Mob t)||target!=a.getTarget()||ACTION.get()!=null
            ||h.getDuration()!=CAST||!candidate(a,i))return false;
        var f=new Run(p,t,i,h,key,CAST,true);if(!f.binding())return false;
        var l=f.l;ACTION.set(f);
        try{
            stock.run();
            if(!f.entered||!f.paid||!f.installed||l.revoked||i.getCoolDown(0)!=CD)return false;
            l.active=true;return true;
        }finally{ACTION.remove();if(!l.active&&l.record!=null)retire(l);}
    }
    private static Run frame(LivingEntity a){var f=ACTION.get();return f!=null&&f.a==a?f:null;}
    // The native chant circle is cosmetic. Do not create an unowned world entity when adopting the hold.
    public static boolean circle(LivingEntity a,ManasSkillInstance i){
        var f=frame(a);return f==null;
    }
    public static boolean enter(LivingEntity a,ManasSkillInstance i,int age,int key,int m){
        var f=frame(a);return f==null||f.release&&!f.entered&&f.i==i&&age==CAST&&f.k==key&&m==0&&f.binding()&&(f.entered=true);
    }
    public static boolean debit(LivingEntity a,ManasSkillInstance i,int m,BooleanSupplier stock){
        var f=frame(a);if(f==null)return stock.getAsBoolean();
        if(!f.entered||f.attempted||i!=f.i||m!=0||!f.binding()||!vacant(f.a)||!budget(f.a))return true;
        var d=TensuraStorages.getExistenceFrom(a);if(d==null)return true;
        double mp=d.getMagicule(),ap=d.getAura();f.attempted=true;
        if(stock.getAsBoolean())return true;
        f.paid=TensuraStorages.getExistenceFrom(a)==d&&Math.abs(mp-d.getMagicule()-MP)<1e-5D&&d.getAura()==ap;
        return !f.paid||!f.binding();
    }
    private static boolean source(PathfinderMob a,ManasSkillInstance i,DamageSource s){
        return s.getEntity()==a&&s.is(TensuraDamageTypes.SPACE_ELEMENTAL)&&s instanceof TensuraDamageSource ts
            &&ts.tensura$getAbilityInstance()==i&&ts.tensura$getAbilityMode()==0;
    }
    public static void install(ServerLevel w,LivingEntity actor,DamageSource s,float n,Runnable stock){
        var f=frame(actor);
        if(f==null){
            var old=LEASES.get(actor);if(old!=null)old.revoked=true;
            stock.run();return;
        }
        if(!f.entered||!f.paid||f.l.record!=null||n!=DAMAGE||w!=f.l.w||!f.binding()||!vacant(f.a)||!source(f.a,f.i,s))return;
        stock.run();
        var r=ScopedNightmareStarfallAccess.aci$rushMap().get(actor.getUUID());
        if(!(r instanceof Rush nativeRush)||nativeRush.aci$starSource()!=s||nativeRush.aci$starCaster()!=actor)return;
        var l=f.l;l.record=nativeRush;l.speed=speed(actor).getModifier(SPEED);l.step=step(actor).getModifier(STEP);
        l.grace=ScopedNightmareStarfallAccess.aci$fallMap().get(actor.getUUID());LEASES.put(f.a,l);
        f.installed=nativeRush.aci$starDamage()==DAMAGE&&nativeRush.aci$starUntil()==l.start+LIFE
            &&nativeRush.aci$starLast().equals(actor.position())&&l.grace!=null&&l.grace.longValue()==l.start+LIFE+GRACE
            &&l.speed!=null&&l.speed.amount()==2.5D&&l.speed.operation()==AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL
            &&l.step!=null&&l.step.amount()==.6D&&l.step.operation()==AttributeModifier.Operation.ADD_VALUE;
    }
    private static boolean identity(Lease l,PathfinderMob a){
        var r=l.record;var x=speed(a);var y=step(a);
        return r!=null&&ScopedNightmareStarfallAccess.aci$rushMap().get(a.getUUID())==r&&r.aci$starCaster()==a
            &&x!=null&&y!=null&&x.getModifier(SPEED)==l.speed&&y.getModifier(STEP)==l.step&&x.getModifier(BLESS)==null;
    }
    private static boolean inFight(Lease l){
        var a=l.a.get();var t=l.t.get();var i=l.i.get();
        return l.active&&!l.revoked&&a!=null&&a.level()==l.w&&t!=null&&i!=null&&live(a,t,i,false);
    }
    private static boolean sweep(Lease l,PathfinderMob a){
        return inFight(l)&&identity(l,a)&&l.w.getGameTime()<l.start+LIFE
            &&l.record.aci$starLast().distanceToSqr(a.position())<=16D
            &&loaded(l.w,new AABB(l.record.aci$starLast(),a.position()).inflate(3D));
    }
    private static void retire(Lease l){
        l.revoked=true;var a=l.a.get();if(a==null)return;
        if(l.record!=null)ScopedNightmareStarfallAccess.aci$rushMap().remove(a.getUUID(),l.record);
        if(l.grace!=null&&ScopedNightmareStarfallAccess.aci$fallMap().get(a.getUUID())==l.grace)
            ScopedNightmareStarfallAccess.aci$fallMap().remove(a.getUUID(),l.grace);
        var x=speed(a);var y=step(a);
        if(x!=null&&l.speed!=null&&x.getModifier(SPEED)==l.speed)x.removeModifier(SPEED);
        if(y!=null&&l.step!=null&&y.getModifier(STEP)==l.step)y.removeModifier(STEP);
        LEASES.remove(a,l);
    }
    public static void reconcile(MinecraftServer server){
        for(var l:List.copyOf(LEASES.values())){
            var a=l.a.get();if(a==null||l.w.getServer()!=server)continue;
            long age=l.w.getGameTime()-l.start;
            if(age>=LIFE+GRACE||!inFight(l)){retire(l);continue;}
            if(age>=LIFE){
                if(!l.turnOff&&!identity(l,a)){retire(l);continue;}
                l.turnOff=true; // allow normal native endRush to clear its exact modifiers and send its exit cue
            }else if(!sweep(l,a))retire(l);
        }
    }
    public static boolean fall(LivingEntity a){var l=LEASES.get(a);return l==null||inFight(l)&&l.w.getGameTime()<l.start+LIFE+GRACE;}
    public static boolean zero(LivingEntity a){var l=LEASES.get(a);return l==null||a instanceof PathfinderMob p&&sweep(l,p);}
    public static boolean remove(LivingEntity a,ResourceLocation key){
        var l=LEASES.get(a);if(l==null)return true;
        if(SPEED.equals(key))return speed(a)!=null&&speed(a).getModifier(SPEED)==l.speed;
        if(STEP.equals(key))return step(a)!=null&&step(a).getModifier(STEP)==l.step;
        return true;
    }
    public static <T extends Entity> List<T> roster(ServerLevel w,Class<T> k,AABB b,Predicate<? super T> p,Function<Predicate<? super T>,List<T>> stock,LivingEntity a){
        var l=LEASES.get(a);if(l==null)return stock.apply(p);
        var t=l.t.get();
        if(!(a instanceof PathfinderMob owner)||w!=l.w||!sweep(l,owner)||!loaded(w,b)||!LivingEntity.class.equals(k)||t==null||!k.isInstance(t))return List.of();
        var target=k.cast(t);var selected=stock.apply(e->e==target&&p.test(e));
        return selected.size()==1&&selected.getFirst()==target?selected:List.of();
    }
    public static boolean hit(LivingEntity t,DamageSource s,float n,BooleanSupplier stock){
        var a=s.getEntity();var l=LEASES.get(a);if(l==null)return stock.getAsBoolean();
        if(!(a instanceof PathfinderMob p)||l.hit||l.t.get()!=t||!sweep(l,p)||l.record.aci$starSource()!=s||n!=DAMAGE)return false;
        l.hit=true;return stock.getAsBoolean();
    }
    public static void push(LivingEntity a,LivingEntity t,double n,Runnable stock){
        var l=LEASES.get(a);if(l==null){stock.run();return;}
        if(a instanceof PathfinderMob p&&l.hit&&l.t.get()==t&&n==.6D&&sweep(l,p)&&loaded(l.w,t.getBoundingBox().inflate(2D)))stock.run();
    }
    static void target(LivingChangeTargetEvent e){
        if(e.isCanceled()||e.getEntity().level().isClientSide())return;
        var f=ACTION.get();
        if(f!=null&&(e.getEntity()==f.a&&e.getNewAboutToBeSetTarget()!=f.t||e.getEntity()==f.t&&e.getNewAboutToBeSetTarget()!=f.a))f.l.revoked=true;
        for(var l:List.copyOf(LEASES.values())){
            var a=l.a.get();var t=l.t.get();
            if(e.getEntity()==a&&e.getNewAboutToBeSetTarget()!=t||e.getEntity()==t&&e.getNewAboutToBeSetTarget()!=a)l.revoked=true;
        }
    }
    static void leave(EntityLeaveLevelEvent e){
        if(e.getLevel().isClientSide())return;
        var f=ACTION.get();if(f!=null&&(e.getEntity()==f.a||e.getEntity()==f.t))f.l.revoked=true;
        for(var l:List.copyOf(LEASES.values()))if(e.getEntity()==l.a.get()||e.getEntity()==l.t.get())l.revoked=true;
    }
    static void stopped(net.neoforged.neoforge.event.server.ServerStoppedEvent e){
        for(var l:List.copyOf(LEASES.values()))if(l.w.getServer()==e.getServer())retire(l);
    }
}
