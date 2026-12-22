package dev.tensura.aci;

import com.github.hvnbael.trnightmare.config.ability.magic.NightmareDarknessMagicConfig;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmareGreatTombMagicConfig;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.magic.Magic;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.entity.magic.shield.ShieldEntity;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.EnergyHelper;
import java.lang.ref.WeakReference;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import java.util.function.Predicate;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/** Exact paid native cleaves; no arbitrary shield deletion, no new victims in a native Great Tomb tear. */
public enum ScopedNativeCleaves implements AciApi.Adapter {
    DARK("dark_cloaked_dimension_slash",ScopedNativeCleaves.DARK_SLASH,40,42000,400,40,4.75,24),
    REALITY("reality_slash",ScopedNativeCleaves.REALITY_SLASH,50,120000,900,12,6,10);
    public static final String DARK_SLASH="com.github.hvnbael.trnightmare.ability.magic.dark.DimensionSlashMagic";
    public static final String REALITY_SLASH="com.github.hvnbael.trnightmare.ability.magic.greattomb.RealitySlashMagic";
    public static final String DARK_BASE="com.github.hvnbael.trnightmare.ability.magic.dark.AbstractDarknessMagic";
    public static final String TOMB="com.github.hvnbael.trnightmare.ability.magic.greattomb.GreatTomb";
    public interface Woven {}
    public interface Tear {
        ServerLevel aci$level();
        LivingEntity aci$caster();
        Vec3 aci$start();
        Vec3 aci$end();
        DamageSource aci$source();
        float aci$damage();
        int aci$delay();
    }
    private static final class Install {static final boolean PIN=OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11);}
    private final ResourceLocation id;
    private final String impl;
    private final int cast, mp, baseHit;
    private final double length, padding, reach;
    ScopedNativeCleaves(String path,String impl,int cast,int mp,int baseHit,double length,double padding,double reach){
        this.id=ResourceLocation.fromNamespaceAndPath("trnightmare",path);this.impl=impl;this.cast=cast;this.mp=mp;
        this.baseHit=baseHit;this.length=length;this.padding=padding;this.reach=reach;
    }
    private record Beam(Vec3 start,Vec3 end,Vec3 direction,AABB area){}
    private static final class Frame {
        final Mob a,t; final ManasSkillInstance i; final ScopedNativeCleaves r; final ServerLevel w; final int key; final long born; final Beam ray;
        boolean paid,attempted,part,hit,revoked,armed;
        WeakReference<Object> tear;
        Frame(Mob a,Mob t,ManasSkillInstance i,ScopedNativeCleaves r,int key,Beam ray){
            this.a=a;this.t=t;this.i=i;this.r=r;this.key=key;this.ray=ray;w=(ServerLevel)a.level();born=w.getGameTime();
        }
    }
    private static final ThreadLocal<Frame> ACTIVE=new ThreadLocal<>();
    private static final Map<Object,Frame> TEARS=new WeakHashMap<>();
    private static final Map<DamageSource,WeakReference<Frame>> AFTER=new WeakHashMap<>();
    private static final Map<Mob,Long> NEXT=new WeakHashMap<>();
    private static final Map<Mob,Frame> OWN=new WeakHashMap<>();
    static ScopedNativeCleaves adapter(ManasSkillInstance i){
        if(!Settings.scopedNativeCleaves||!Settings.enabled||!Settings.verifiedDefaults||!Settings.nightmaresMagic
            ||Settings.legacyNativeAdapters||!Install.PIN||!StockCastOwnership.pinnedPair()||!VerifiedLanes.pinnedCore()
            ||i==null||i.getModes()!=1||!(i.getSkill() instanceof Woven)||!(i.getSkill() instanceof Magic))return null;
        for(var x:values())if(x.id.equals(i.getSkillId())&&x.impl.equals(i.getSkill().getClass().getName()))return x;
        return null;
    }
    private boolean config(Mob a,ManasSkillInstance i){
        var m=(Magic)i.getSkill();
        if(m.getCastingTime(i,a)!=cast||m.getMagiculeCost(a,i,0)!=mp||m.getAuraCost(a,i,0)!=0D||!m.canLearnSkill(i,a))return false;
        if(this==DARK){var c=NightmareDarknessMagicConfig.get().DimensionSlash;
            return c.length==40D&&c.hitRadius==1.75D&&c.castTicks==cast&&c.magiculeCost==mp&&c.damage==baseHit
                &&c.cooldown==45&&c.barrierBypass==1F&&c.cutsShields&&c.crescentWidth==7F;}
        var c=NightmareGreatTombMagicConfig.get().RealitySlash;
        return c.length==12D&&c.width==8D&&c.height==5D&&c.castTicks==cast&&c.magiculeCost==mp&&c.damage==baseHit
            &&c.cooldown==60&&c.barrierBypass==1F&&c.cutsShields&&c.ignoresArmor&&c.tearTicks==60&&c.tearDamage==100F&&c.tearHitDelay==20;
    }
    private static boolean live(ScopedNativeCleaves r,Mob a,Mob t,ManasSkillInstance i){
        if(r==null||a==null||t==null||adapter(i)!=r
            ||!(r==DARK?a.getClass()==GoblinEntity.class&&t.getClass()==Zombie.class:a.getClass()==Zombie.class&&t.getClass()==GoblinEntity.class)
            ||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()||t.level()!=w
            ||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t||a.getTarget()!=t||t.getTarget()!=a||!a.isAlive()||!t.isAlive()
            ||!t.isPickable()||t.isInvulnerable()||!a.canAttack(t)||!t.canAttack(a)||a.isBaby()||t.isBaby()||a.isNoAi()||t.isNoAi()
            ||a.isPassenger()||a.isVehicle()||a.isUsingItem()||a.isSleeping()||a.isShiftKeyDown()||a.isInLiquid()||t.isInLiquid()
            ||!Combat.eligibleBaseDelayedAttack(a,t)||StockCastOwnership.blocksAci(a)||NativeOrigins.changing(a)||NativeOrigins.changing(t)
            ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)||!NativeOwnership.singleOwnerLane(a,t,null)
            ||SerpentLance.summoned(a)||SerpentLance.summoned(t)||w.getNearestPlayer(a,80)!=null||w.getNearestPlayer(t,80)!=null
            ||!a.hasLineOfSight(t)||a.distanceToSqr(t)<4D||a.distanceToSqr(t)>r.reach*r.reach
            ||i.isTemporarySkill()||i.isSubInstance()||i.shouldRemove()||i.isToggled()||!i.canInteractSkill(a)
            ||!r.config(a,i))return false;
        var s=SkillAPI.getSkillsFrom(a);
        return s!=null&&s.getSkill(r.id).orElse(null)==i;
    }
    private static boolean loaded(ServerLevel w,AABB b){return w.getWorldBorder().isWithinBounds(b)
        &&w.hasChunksAt(BlockPos.containing(b.minX,b.minY,b.minZ),BlockPos.containing(b.maxX,b.maxY,b.maxZ));}
    private static boolean unshielded(ServerLevel w,AABB b){
        return loaded(w,b)&&w.getEntitiesOfClass(ShieldEntity.class,b,Entity::isAlive).isEmpty();
    }
    private static Beam beam(ScopedNativeCleaves r,Mob a,Mob t){
        var w=(ServerLevel)a.level();var direction=a.getLookAngle().normalize();var start=a.getEyePosition().add(0,-.2D,0);
        if(!Double.isFinite(direction.lengthSqr())||direction.lengthSqr()<.999)return null;
        var end=start.add(direction.scale(r.length));var box=new AABB(start,end).inflate(r.padding);
        Vec3 diff=t.getBoundingBox().getCenter().subtract(start);
        double projection=diff.dot(direction);
        if(projection<.5D||projection>r.length-.5||diff.subtract(direction.scale(projection)).lengthSqr()>.8)return null;
        return unshielded(w,box)?new Beam(start,end,direction,box):null;
    }
    private static boolean budget(Mob a,ManasSkillInstance i,ScopedNativeCleaves r){
        var ep=TensuraStorages.getExistenceFrom(a);double max=EnergyHelper.getMaxMagicule(a);
        return ep!=null&&Double.isFinite(max)&&max>0&&Double.isFinite(ep.getMagicule())&&Double.isFinite(ep.getAura())
            &&ep.getMagicule()>=r.mp+Math.max(1,max*.1)&&!i.isMastered(a)&&Double.isFinite(i.getMastery())&&i.getMastery()>=0
            &&!i.onCoolDown(0)&&i.canActivateSkill(a,0);
    }
    private static boolean busy(Mob a){var f=OWN.get(a);return f!=null&&f.armed&&f.tear.get()!=null&&!f.revoked&&f.w.getGameTime()<f.born+60;}
    static boolean candidate(Mob a,ManasSkillInstance i){
        var r=adapter(i);
        return r!=null&&a.getTarget() instanceof Mob t&&!busy(a)&&a.level().getGameTime()>=NEXT.getOrDefault(a,0L)
            &&live(r,a,t,i)&&budget(a,i,r);
    }
    static boolean aim(Mob a,LivingEntity t,ManasSkillInstance i){
        if(!(t instanceof Mob foe)||a.getTarget()!=t||!candidate(a,i))return false;
        a.lookAt(Anchor.EYES,t.getBoundingBox().getCenter());a.setYHeadRot(a.getYRot());
        return beam(adapter(i),a,foe)!=null;
    }
    public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    public int mode(){return 0;}
    public double priority(){return 63;}
    public double range(Mob a,ManasSkillInstance i){return reach;}
    public int castTicks(Mob a,ManasSkillInstance i){return cast;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return a.getTarget()==t&&candidate(a,i);}
    private static boolean slot(Frame f){
        var s=TensuraStorages.getAbilityFrom(f.a);return s!=null&&s.isAbilityInActivePreset(f.key,f.i.getSkill(),0);
    }
    private static boolean scoped(Frame f){return !f.revoked&&live(f.r,f.a,f.t,f.i)&&unshielded(f.w,f.ray.area);}
    static boolean release(Mob a,LivingEntity t,ManasSkillInstance i,int key,Runnable original){
        if(ACTIVE.get()!=null||!(t instanceof Mob foe)||!aim(a,t,i))return false;
        var r=adapter(i);var ray=beam(r,a,foe);if(ray==null)return false;
        var f=new Frame(a,foe,i,r,key,ray);
        if(!slot(f))return false;
        ACTIVE.set(f);
        try{
            original.run();
            if(f.paid&&f.hit&&f.tear!=null&&scoped(f)){f.armed=true;OWN.put(a,f);}
            return f.paid&&f.hit;
        }finally{
            ACTIVE.remove();
            if(!f.armed&&f.tear!=null)f.revoked=true;
            if(f.paid)NEXT.put(a,f.born+100);
        }
    }
    private static Frame frame(LivingEntity a){var f=ACTIVE.get();return f!=null&&f.a==a?f:null;}
    private static boolean same(Beam a,Beam b){return b!=null&&a.start.equals(b.start)&&a.end.equals(b.end);}
    public static boolean debit(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier original){
        var f=frame(a);if(f==null)return original.getAsBoolean();
        if(f.attempted||f.i!=i||mode!=0||!scoped(f)||!slot(f)||!budget(f.a,i,f.r)
            ||!same(f.ray,beam(f.r,f.a,f.t)))return true;
        var ep=TensuraStorages.getExistenceFrom(a);double mp=ep.getMagicule(),ap=ep.getAura();f.attempted=true;
        if(original.getAsBoolean())return true;
        f.paid=ep==TensuraStorages.getExistenceFrom(a)&&Math.abs(mp-ep.getMagicule()-f.r.mp)<=1e-5&&ap==ep.getAura();
        return !f.paid||!scoped(f)||!slot(f);
    }
    public static <T extends Entity> List<T> recipients(ServerLevel w,LivingEntity a,ManasSkillInstance i,int mode,Class<T> type,AABB bounds,
            Predicate<? super T> predicate,Function<Predicate<? super T>,List<T>> original){
        var f=frame(a);if(f==null)return original.apply(predicate);
        // Native shield-destruction queries must not affect an unrelated shield, including after a hit callback.
        if(ShieldEntity.class.equals(type))return List.of();
        if(!f.paid||f.part||w!=f.w||f.i!=i||mode!=0||!slot(f)||!scoped(f)||!LivingEntity.class.equals(type)
            ||!type.isInstance(f.t)||!bounds.intersects(f.t.getBoundingBox())||!loaded(w,bounds)||!sameBounds(f.ray.area,bounds))return List.of();
        T victim=type.cast(f.t);var roster=original.apply(e->e==victim&&predicate.test(e));
        f.part=roster.size()==1&&roster.getFirst()==victim;
        return f.part?roster:List.of();
    }
    private static boolean sameBounds(AABB a,AABB b){
        return Math.abs(a.minX-b.minX)<1e-7&&Math.abs(a.minY-b.minY)<1e-7&&Math.abs(a.minZ-b.minZ)<1e-7
            &&Math.abs(a.maxX-b.maxX)<1e-7&&Math.abs(a.maxY-b.maxY)<1e-7&&Math.abs(a.maxZ-b.maxZ)<1e-7;
    }
    private static boolean source(Frame f,DamageSource source){
        return source!=null&&source.getEntity()==f.a&&source instanceof TensuraDamageSource tagged&&tagged.tensura$getAbilityInstance()==f.i
            &&tagged.tensura$getAbilityMode()==0;
    }
    public static boolean strike(LivingEntity a,LivingEntity t,DamageSource d,float n){
        var f=frame(a);if(f==null)return true;
        if(!f.paid||!f.part||f.hit||t!=f.t||n!=f.r.baseHit||!source(f,d)||!scoped(f)||!slot(f))return false;
        f.hit=true;return true;
    }
    public static boolean noShieldCut(LivingEntity actor){return frame(actor)==null;}
    public static boolean splitWrite(LivingEntity target,DamageSource source){
        var f=ACTIVE.get();
        if(f==null||f.r!=DARK||!source(f,source))return true;
        return f.paid&&f.hit&&target==f.t&&scoped(f)&&slot(f);
    }
    public static boolean nestedWrite(Entity target,DamageSource source){return !(target instanceof LivingEntity t)||splitWrite(t,source);}
    private static boolean ongoing(Frame f){
        return f.armed&&f.tear!=null&&f.tear.get()!=null&&OWN.get(f.a)==f&&f.w.getGameTime()<f.born+60&&scoped(f);
    }
    public static boolean queue(Object value,ServerLevel w,LivingEntity a,Vec3 start,Vec3 end,DamageSource d,float n,int delay,int time,BooleanSupplier original){
        var f=frame(a);if(f==null)return original.getAsBoolean();
        if(f.r!=REALITY||!f.paid||!f.hit||f.tear!=null||w!=f.w||!source(f,d)||n!=100F||delay!=20||time!=60
            ||!start.equals(f.ray.start.add(f.ray.direction))||!end.equals(f.ray.end)||!scoped(f)||!slot(f)||!(value instanceof Tear body)
            ||body.aci$level()!=w||body.aci$caster()!=a||body.aci$source()!=d||!body.aci$start().equals(start)
            ||!body.aci$end().equals(end)||body.aci$delay()!=delay||body.aci$damage()!=n)return false;
        if(!original.getAsBoolean())return false;
        f.tear=new WeakReference<>(value);TEARS.put(value,f);AFTER.put(d,new WeakReference<>(f));return true;
    }
    public static long expiry(Object value,long expiry,long nativeClock){
        var f=TEARS.get(value);if(f==null||expiry>nativeClock&&ongoing(f))return expiry;
        f.revoked=true;OWN.remove(f.a,f);
        return Long.MIN_VALUE; // Native iterator owns removal; no concurrent mutation of the provider list.
    }
    public static boolean originalTearVictim(Object value,LivingEntity t){var f=TEARS.get(value);return f==null||t==f.t&&ongoing(f);}
    public static boolean tearStrike(LivingEntity t,DamageSource d,float amount){
        var ref=AFTER.get(d);if(ref==null)return true;
        var f=ref.get();return f!=null&&t==f.t&&source(f,d)&&amount==100F&&ongoing(f);
    }
    private static void invalidate(Predicate<Frame> rule){
        var f=ACTIVE.get();if(f!=null&&rule.test(f))f.revoked=true;
        for(var x:OWN.values())if(rule.test(x))x.revoked=true;
    }
    static void target(LivingChangeTargetEvent e){
        if(!e.isCanceled()&&e.getEntity().level() instanceof ServerLevel w&&w.getServer().isSameThread())
            invalidate(f->e.getEntity()==f.a&&e.getNewAboutToBeSetTarget()!=f.t||e.getEntity()==f.t&&e.getNewAboutToBeSetTarget()!=f.a);
    }
    static void leave(EntityLeaveLevelEvent e){
        if(e.getLevel() instanceof ServerLevel w&&w.getServer().isSameThread())invalidate(f->e.getEntity()==f.a||e.getEntity()==f.t);
    }
    static void stopped(ServerStoppedEvent e){
        OWN.values().removeIf(f->{if(f.w.getServer()!=e.getServer())return false;f.revoked=true;return true;});
        TEARS.values().removeIf(f->{if(f.w.getServer()!=e.getServer())return false;f.revoked=true;return true;});
        AFTER.entrySet().removeIf(row->{var f=row.getValue().get();return f==null||f.w.getServer()==e.getServer();});
        NEXT.keySet().removeIf(m->m.level().getServer()==e.getServer());
    }
}
