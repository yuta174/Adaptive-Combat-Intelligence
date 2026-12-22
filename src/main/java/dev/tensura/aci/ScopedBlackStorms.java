package dev.tensura.aci;

import com.github.hvnbael.trnightmare.config.ability.magic.NightmareTrueDragonMagicConfig;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.magic.Magic;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.damage.TensuraDamageTypes;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.world.TensuraGameRules;
import java.util.*;
import java.util.function.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** One exact true-dragon storm channel, with its three original native variants. */
public enum ScopedBlackStorms implements AciApi.Adapter {
    DESTRUCTION("destruction_storm","storm","DestructionStormMagic",45_000,5_000,24,500,300,300,150),
    DEVASTATING("devastating_storm","headwind","DevastatingStormMagic",45_000,5_000,24,500,300,300,150),
    RUIN("ruin_tempest","storm","RuinTempestMagic",145_000,35_000,36,750,400,500,450);

    public static final String PROVIDER="com.github.hvnbael.trnightmare.ability.magic.truedragon.storm.BlackStormMagic";
    public interface Hook {}
    private static final String LAST="trnightmareBlackStormUntil", START="trnightmareBlackStormUntilStart";
    private static final int HOLD=31;
    private final ResourceLocation id;
    private final String type;
    private final double first,upkeep;
    private final float radius,weakWind,weakLightning,strongWind,strongLightning;
    ScopedBlackStorms(String id,String folder,String name,double first,double upkeep,float radius,float weakWind,float weakLightning,float strongWind,float strongLightning){
        this.id=ResourceLocation.fromNamespaceAndPath("trnightmare",id);
        this.type="com.github.hvnbael.trnightmare.ability.magic.truedragon."+folder+"."+name;
        this.first=first;this.upkeep=upkeep;this.radius=radius;
        this.weakWind=weakWind;this.weakLightning=weakLightning;this.strongWind=strongWind;this.strongLightning=strongLightning;
    }
    private static final class Run {
        final ScopedBlackStorms r;final Mob a,t;final ManasSkillInstance i;final ServerLevel w;final int slot;
        final CompoundTag data;final long born;
        int tick=-1,hits,clears;long nativeStart=-1;
        boolean held,paying,paid,roster,pushed,called,cut,ending,released,revoked;
        Run(ScopedBlackStorms r,Mob a,Mob t,ManasSkillInstance i,int slot){
            this.r=r;this.a=a;this.t=t;this.i=i;this.slot=slot;w=(ServerLevel)a.level();born=w.getGameTime();
            var original=i.getTag();data=original==null?new CompoundTag():original.copy();
        }
    }
    private static final Map<Mob,Run> ACTIVE=new IdentityHashMap<>();
    private static final Map<Mob,Long> NEXT=new WeakHashMap<>();
    private static final ThreadLocal<Run> INPUT=new ThreadLocal<>();
    private static final class Decline extends RuntimeException {Decline(){super(null,null,false,false);}}
    static ScopedBlackStorms adapter(ManasSkillInstance i){
        if(i==null||!(i.getSkill() instanceof Hook)||i.getModes()!=1||!Settings.scopedBlackStorms||!Settings.enabled||!Settings.verifiedDefaults
            ||Settings.legacyNativeAdapters||!OfflinePackProjectileProfile.matches()||!VerifiedLanes.pinnedCore()||!StockCastOwnership.pinnedPair())return null;
        for(var r:values())if(r.id.equals(i.getSkillId())&&r.type.equals(i.getSkill().getClass().getName()))return r;
        return null;
    }
    private boolean config(Mob a,ManasSkillInstance i){
        var root=NightmareTrueDragonMagicConfig.get();if(root==null)return false;
        var c=switch(this){case DESTRUCTION->root.Storm==null?null:root.Storm.DestructionStorm;
            case DEVASTATING->root.Headwind==null?null:root.Headwind.DevastatingStorm;
            case RUIN->root.Storm==null?null:root.Storm.RuinTempest;};
        return c!=null&&c.baseRadius==radius&&c.formTicks==30&&c.masteryIntervalTicks==100&&c.weakRatio==.5D&&c.executeRatio==.3D
            &&c.weakWindDamage==weakWind&&c.weakLightningDamage==weakLightning&&c.strongWindDamage==strongWind
            &&c.strongLightningDamage==strongLightning&&c.castCost==first&&c.upkeepPerSecond==upkeep
            &&i.getSkill() instanceof Magic m&&m.getDefaultCastTime()==0&&m.getMagiculeCost(a,i,0)==first&&m.getAuraCost(a,i,0)==0D
            &&m.canLearnSkill(i,a)&&!m.isCastingBlocked(i,a);
    }
    private static boolean noGrief(ServerLevel w){
        return w.getDifficulty()!=Difficulty.HARD&&!w.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)&&!TensuraGameRules.canSkillGrief(w);
    }
    private static boolean area(ServerLevel w,AABB b){
        return w.getWorldBorder().isWithinBounds(b)&&w.hasChunksAt(BlockPos.containing(b.minX,b.minY,b.minZ),BlockPos.containing(b.maxX,b.maxY,b.maxZ));
    }
    private static double epRatio(Mob a,Mob t){
        var e=TensuraStorages.getExistenceFrom(a);var victim=TensuraStorages.getExistenceFrom(t);
        if(e==null||victim==null)return Double.NaN;
        double before=e.getEP(),other=victim.getEP();
        return Double.isFinite(before)&&before>0D&&Double.isFinite(other)&&other>0D?other/before:Double.NaN;
    }
    private static boolean nativePair(ScopedBlackStorms r,Mob a,Mob t,ManasSkillInstance i){
        if(r==null||t==null||adapter(i)!=r||a.getClass()!=GoblinEntity.class||t.getClass()!=Zombie.class
            ||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()||!noGrief(w)||t.level()!=w
            ||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t||!a.isAlive()||!t.isAlive()||a.getTarget()!=t||t.getTarget()!=a
            ||a.isBaby()||t.isBaby()||a.isNoAi()||t.isNoAi()||!t.isPickable()||t.isInvulnerable()||a.isPassenger()||a.isVehicle()
            ||t.isPassenger()||t.isVehicle()||a.isInLiquid()||t.isInLiquid()||a.isSleeping()||a.isShiftKeyDown()||a.isUsingItem()
            ||a.distanceToSqr(t)>144D||!a.hasLineOfSight(t)||Math.abs(a.getY()-t.getY())>2
            ||w.getNearestPlayer(a,64)!=null||w.getNearestPlayer(t,64)!=null||!Combat.eligibleBaseDelayedAttack(a,t)
            ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)||!NativeOwnership.singleOwnerLane(a,t,null)
            ||StockCastOwnership.blocksAci(a)||NativeOrigins.changing(a)||NativeOrigins.changing(t)||SerpentLance.summoned(a)||SerpentLance.summoned(t)
            ||i.shouldRemove()||i.isTemporarySkill()||i.isSubInstance()||i.isToggled()||!Double.isFinite(i.getMastery())||i.getMastery()<0
            ||i.isMastered(a)||i.onCoolDown(0)||!i.canInteractSkill(a)||!i.canActivateSkill(a,0)||!r.config(a,i))return false;
        var b=SkillAPI.getSkillsFrom(a);
        return b!=null&&b.getSkill(r.id).orElse(null)==i&&area(w,a.getBoundingBox().inflate(r.radius+4))
            &&epRatio(a,t)>=.3D;
    }
    private static boolean slot(Run f){
        var s=TensuraStorages.getAbilityFrom(f.a);
        return s!=null&&s.isAbilityInActivePreset(f.slot,f.i.getSkill(),0);
    }
    private static boolean spare(ManasSkillInstance i,long now){
        var n=i.getTag();return n==null||!n.contains(LAST)||n.getLong(LAST)<now-1;
    }
    private static boolean budget(Mob a,double amount){
        var e=TensuraStorages.getExistenceFrom(a);
        return e!=null&&Double.isFinite(e.getAura())&&Double.isFinite(e.getMagicule())&&e.getAura()>=amount;
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        var r=adapter(i);if(r==null||!(a.getTarget() instanceof Mob t)||!nativePair(r,a,t,i))return false;
        var f=ACTIVE.get(a);
        if(f!=null)return f.i==i&&f.t==t&&!f.revoked;
        long now=a.level().getGameTime();
        return now>=NEXT.getOrDefault(a,0L)&&spare(i,now)&&a.distanceToSqr(t)<r.radius*r.radius/16D&&budget(a,r.first+r.upkeep);
    }
    @Override public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    @Override public int mode(){return 0;}
    @Override public int castTicks(Mob a,ManasSkillInstance i){return HOLD;}
    @Override public double range(Mob a,ManasSkillInstance i){return radius/4D;}
    @Override public double priority(){return 70D;}
    @Override public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    @Override public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return t==a.getTarget()&&candidate(a,i);}
    @Override public double estimatedMagiculeCost(Mob a,LivingEntity t,ManasSkillInstance i,double advisory){return 0;}
    double auraQuote(){return first+upkeep;}
    static boolean aim(Mob a,LivingEntity t,ManasSkillInstance i){return t==a.getTarget()&&candidate(a,i);}
    static boolean press(Mob a,LivingEntity t,ManasSkillInstance i,int key,BooleanSupplier nativePress){
        if(!(t instanceof Mob foe)||!aim(a,t,i)||ACTIVE.containsKey(a)||INPUT.get()!=null)return false;
        var f=new Run(adapter(i),a,foe,i,key);
        if(!slot(f)||!nativePress.getAsBoolean()||!slot(f)||!nativePair(f.r,a,foe,i)||!spare(i,f.born))return false;
        ACTIVE.put(a,f);NEXT.put(a,f.born+140);return true;
    }
    private static boolean current(Run f){
        return ACTIVE.get(f.a)==f&&!f.revoked&&slot(f)&&nativePair(f.r,f.a,f.t,f.i)&&spare(f.i,f.w.getGameTime());
    }
    private static Run frame(){
        return INPUT.get();
    }
    static boolean drive(Mob a,LivingEntity t,ManasSkillInstance i,int key,int tick,BooleanSupplier nativeHold,Runnable nativeRelease){
        var f=ACTIVE.get(a);
        if(f==null||frame()!=null||f.i!=i||f.t!=t||f.slot!=key||tick!=f.tick+1||tick>HOLD||!current(f))return false;
        long now=f.w.getGameTime();
        if(tick==0)f.nativeStart=now;
        if(f.nativeStart<0||now-f.nativeStart!=tick)return false;
        f.tick=tick;f.held=f.paying=f.paid=f.roster=f.pushed=f.called=f.cut=false;f.hits=f.clears=0;
        INPUT.set(f);
        try{
            if(tick==HOLD){f.ending=true;nativeRelease.run();return false;}
            return nativeHold.getAsBoolean()&&f.held&&f.roster&&(tick!=0&&tick%20!=0||f.paid)&&current(f);
        }catch(Decline denied){return false;}
        finally{INPUT.remove();}
    }
    static void finish(Mob a,ManasSkillInstance i){var f=ACTIVE.get(a);if(f!=null&&f.i==i){f.revoked=true;ACTIVE.remove(a,f);}}
    public static boolean nativeHeld(LivingEntity a,ManasSkillInstance i,int tick,int mode,BooleanSupplier stock){
        var f=frame();if(f==null||f.a!=a||f.i!=i){
            if(a instanceof Mob m&&ACTIVE.get(m)!=null&&ACTIVE.get(m).i==i)return false;
            if(f==null)return stock.getAsBoolean();
            INPUT.remove();try{return stock.getAsBoolean();}finally{INPUT.set(f);}
        }
        if(mode!=0||f.held||f.tick!=tick||f.ending||!current(f))return false;
        f.held=true;
        return stock.getAsBoolean();
    }
    public static void nativeRelease(LivingEntity a,ManasSkillInstance i,int tick,int key,int mode,Runnable stock){
        var f=frame();
        if(f==null||f.a!=a||f.i!=i){
            if(a instanceof Mob m)finish(m,i);
            if(f==null){stock.run();return;}
            INPUT.remove();try{stock.run();}finally{INPUT.set(f);}return;
        }
        if(f.ending&&!f.released&&key==f.slot&&mode==0&&tick==HOLD&&slot(f)){f.released=true;stock.run();}
    }
    public static CompoundTag state(ManasSkillInstance j,Supplier<CompoundTag> stock){
        var f=frame();return f==null||f.i!=j?stock.get():f.data;
    }
    public static boolean debit(LivingEntity a,double aura,double mp,BooleanSupplier stock){
        var f=frame();if(f==null||f.a!=a)return stock.getAsBoolean();
        double quote=f.tick==0?f.r.first:f.tick%20==0?f.r.upkeep:Double.NaN;
        if(!current(f)||!f.held||f.ending||f.paying||aura!=quote||mp!=0D||!budget(f.a,quote))return true;
        f.paying=true;var e=TensuraStorages.getExistenceFrom(a);double ap=e.getAura(),before=e.getMagicule();
        if(stock.getAsBoolean())return true;
        f.paid=e==TensuraStorages.getExistenceFrom(a)&&e.getMagicule()==before&&Math.abs(ap-e.getAura()-quote)<1e-6&&current(f);
        return !f.paid;
    }
    public static <T extends LivingEntity> List<T> recipients(Level w,Class<T> type,AABB bounds,Predicate<? super T> provider,
            Function<Predicate<? super T>,List<T>> query){
        var f=frame();if(f==null||f.w!=w)return query.apply(provider);
        if(!current(f)||!f.held||f.ending||f.roster||!area(f.w,bounds)||!type.isInstance(f.t)
            ||(f.tick==0||f.tick%20==0)&&!f.paid||f.data.getLong(START)!=f.nativeStart||f.data.getLong(LAST)!=f.w.getGameTime())throw new Decline();
        f.roster=true;
        var t=type.cast(f.t);
        return query.apply(e->e==t&&provider.test(e));
    }
    public static boolean cueEffect(LivingEntity a,BooleanSupplier stock){
        // Exact provider StormVisualEffect is cosmetic only. No shared status is added, refreshed or removed by an ACI lease.
        var f=frame();return f!=null&&f.a==a?false:stock.getAsBoolean();
    }
    public static boolean grief(Level w,BooleanSupplier stock){
        var f=frame();if(f==null||f.w!=w)return stock.getAsBoolean();
        if(!noGrief(f.w)||stock.getAsBoolean())throw new Decline();
        return false;
    }
    private static boolean contact(Run f,LivingEntity t){return t==f.t&&f.roster&&!f.ending&&current(f);}
    public static void movement(LivingEntity t,Vec3 motion,Runnable stock){
        var f=frame();if(f==null||!f.called){stock.run();return;}
        if(!contact(f,t)||f.pushed||!finite(motion)||motion.lengthSqr()>4D||Math.abs(motion.y)>.8D
            ||!area(f.w,t.getBoundingBox().expandTowards(motion).inflate(.1))
            ||!f.w.noCollision(t,t.getBoundingBox().move(motion)))throw new Decline();
        f.pushed=true;stock.run();
    }
    private static boolean finite(Vec3 v){return Double.isFinite(v.x)&&Double.isFinite(v.y)&&Double.isFinite(v.z);}
    public static void push(LivingEntity t,Runnable stock){
        var f=frame();if(f==null){stock.run();return;}
        if(!contact(f,t)||f.called||f.pushed)throw new Decline();
        f.called=true;try{stock.run();}finally{f.called=false;}
    }
    public static void strike(ManasSkillInstance i,LivingEntity a,LivingEntity t,int mode,Runnable stock){
        var f=frame();if(f==null||f.a!=a||f.i!=i){stock.run();return;}
        if(mode!=0||!contact(f,t)||!f.pushed||f.cut||f.tick%20!=0)throw new Decline();
        f.cut=true;stock.run();
    }
    public static void clearIframes(LivingEntity t,int ticks,IntConsumer stock){
        var f=frame();if(f==null||!f.cut){stock.accept(ticks);return;}
        if(ticks==0&&contact(f,t)&&f.clears==f.hits&&f.clears<2){f.clears++;stock.accept(ticks);}
    }
    public static boolean damage(LivingEntity t,DamageSource s,float amount,BooleanSupplier stock){
        var f=frame();if(f==null||!f.cut)return stock.getAsBoolean();
        if(!contact(f,t)||f.clears!=f.hits+1||f.hits>=2||s.getEntity()!=f.a||s.getDirectEntity()!=f.a
            ||!(s instanceof TensuraDamageSource ds)||ds.tensura$getAbilityInstance()!=f.i||ds.tensura$getAbilityMode()!=0)return false;
        boolean wind=f.hits==0;
        if(!s.is(wind?TensuraDamageTypes.WIND_ELEMENTAL:TensuraDamageTypes.LIGHTNING_ELEMENTAL)
            ||amount!=(wind?f.r.weakWind:f.r.weakLightning)&&amount!=(wind?f.r.strongWind:f.r.strongLightning))return false;
        f.hits++;return stock.getAsBoolean();
    }
    public static void execute(LivingEntity target,DamageSource source,Runnable stock){
        var f=frame();if(f==null||!f.cut){stock.run();return;}
        // The provider execution path manually kills even after a rejected hit; it is not part of this admitted EP band.
        throw new Decline();
    }
    static void target(LivingChangeTargetEvent e){
        if(e.isCanceled()||!(e.getEntity().level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        for(var f:List.copyOf(ACTIVE.values()))if(f.w==w&&(e.getEntity()==f.a&&e.getNewAboutToBeSetTarget()!=f.t||e.getEntity()==f.t&&e.getNewAboutToBeSetTarget()!=f.a))
            finish(f.a,f.i);
    }
    static void leave(EntityLeaveLevelEvent e){
        if(!(e.getLevel() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        for(var f:List.copyOf(ACTIVE.values()))if(f.w==w&&(e.getEntity()==f.a||e.getEntity()==f.t))finish(f.a,f.i);
    }
    static void tick(ServerTickEvent.Post e){for(var f:List.copyOf(ACTIVE.values()))if(f.w.getServer()==e.getServer()&&f.w.getGameTime()-f.born>HOLD+4)finish(f.a,f.i);}
    static void stopped(ServerStoppedEvent e){for(var f:List.copyOf(ACTIVE.values()))if(f.w.getServer()==e.getServer())finish(f.a,f.i);NEXT.clear();}
}
