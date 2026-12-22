package dev.tensura.aci;

import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.magic.aspectual.earth.LiquidizeMagic;
import io.github.manasmods.tensura.config.ability.magic.AspectualMagicConfig;
import io.github.manasmods.tensura.entity.magic.spike.PillarEntity;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.registry.entity.MiscEntityTypes;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.ObjectSelectionHelper;
import io.github.manasmods.tensura.world.TensuraGameRules;
import java.util.*;
import java.util.function.*;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Native Liquidize dismisses the already present Earth Pillar of the actual original foe. No block route. */
public enum ScopedLiquidizePillar implements AciApi.Adapter {
    INPUT;
    private static final ResourceLocation ID=ResourceLocation.parse("tensura:liquidize");
    private static final int CAST=80;
    private static final double MP=250D, REACH=10D;
    public interface Woven {}
    private static final Map<Mob,F> PENDING=new IdentityHashMap<>();
    private static final Map<Mob,Long> NEXT=new WeakHashMap<>();
    private static final ThreadLocal<F> ACTIVE=new ThreadLocal<>();
    private static final class Decline extends RuntimeException {Decline(){super(null,null,false,false);}}
    private static final class F{
        final Mob a,foe;final PillarEntity pillar;final ManasSkillInstance i;final ServerLevel w;final int key;final long born;
        boolean revoked,attempted,paid,selected,roster,written;
        F(Mob a,Mob foe,PillarEntity pillar,ManasSkillInstance i,int key){
            this.a=a;this.foe=foe;this.pillar=pillar;this.i=i;this.key=key;w=(ServerLevel)a.level();born=w.getGameTime();
        }
    }
    static boolean matches(ManasSkillInstance i){
        return i!=null&&i.getSkill().getClass()==LiquidizeMagic.class&&i.getSkill() instanceof Woven&&ID.equals(i.getSkillId())&&i.getModes()==1
            &&Settings.enabled&&Settings.verifiedDefaults&&Settings.scopedLiquidizePillar&&!Settings.legacyNativeAdapters
            &&OfflinePackProjectileProfile.matches()&&VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair();
    }
    private static boolean loaded(ServerLevel w,AABB b){
        return w.getWorldBorder().isWithinBounds(b)&&w.hasChunksAt(BlockPos.containing(b.minX,b.minY,b.minZ),BlockPos.containing(b.maxX,b.maxY,b.maxZ));
    }
    private static boolean pair(Mob a,LivingEntity t,ManasSkillInstance i){
        if(!matches(i)||a.getClass()!=GoblinEntity.class||!(t instanceof Mob foe)||!(a.level() instanceof ServerLevel w)
            ||!w.getServer().isSameThread()||TensuraGameRules.canSkillGrief(w)||foe.level()!=w||!a.isAlive()||!foe.isAlive()
            ||w.getEntity(a.getUUID())!=a||w.getEntity(foe.getUUID())!=foe||a.getTarget()!=foe||foe.getTarget()!=a
            ||a.isBaby()||foe.isBaby()||a.isNoAi()||foe.isNoAi()||a.isPassenger()||a.isVehicle()||foe.isPassenger()||foe.isVehicle()
            ||a.isInLiquid()||foe.isInLiquid()||a.isUsingItem()||a.isSleeping()||a.isShiftKeyDown()
            ||!a.getMainHandItem().isEmpty()||!a.getOffhandItem().isEmpty()||!a.getAttributes().hasAttribute(TensuraAttributes.MAGIC_COST_MULTIPLIER)
            ||a.getAttributeValue(TensuraAttributes.MAGIC_COST_MULTIPLIER)!=1D
            ||!a.canAttack(foe)||!foe.canAttack(a)||a.isAlliedTo(foe)||foe.isAlliedTo(a)||a.distanceToSqr(foe)>100D
            ||w.getNearestPlayer(a,64)!=null||w.getNearestPlayer(foe,64)!=null||!Combat.eligibleBaseDelayedAttack(a,foe)
            ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(foe)||!NativeOwnership.singleOwnerLane(a,foe,null)
            ||StockCastOwnership.blocksAci(a)||NativeOrigins.changing(a)||NativeOrigins.changing(foe)||SerpentLance.summoned(a)||SerpentLance.summoned(foe)
            ||i.shouldRemove()||i.isTemporarySkill()||i.isSubInstance()||i.isToggled()||!Double.isFinite(i.getMastery())
            ||i.getMastery()<0||i.isMastered(a)||!i.canInteractSkill(a)||!i.canActivateSkill(a,0)||i.onCoolDown(0))return false;
        var b=SkillAPI.getSkillsFrom(a);if(b==null||b.getSkill(ID).orElse(null)!=i)return false;
        var c=ConfigRegistry.getConfig(AspectualMagicConfig.class).Liquidize;var m=(LiquidizeMagic)i.getSkill();
        return c!=null&&c.castTime==CAST&&c.castTimeMastered==60&&c.magiculeCost==MP&&c.range==REACH&&c.radius==2
            &&m.getCastingTime(i,a)==CAST&&m.getMagiculeCost(a,i,0)==MP&&m.getAuraCost(a,i,0)==0D&&m.canLearnSkill(i,a)&&!m.isCastingBlocked(i,a);
    }
    private static boolean funds(Mob a){
        var e=TensuraStorages.getExistenceFrom(a);
        return e!=null&&Double.isFinite(e.getMagicule())&&Double.isFinite(e.getAura())&&e.getMagicule()>=MP+1D;
    }
    private static boolean pillar(F f,int minLife){
        var p=f.pillar;
        if(p.getClass()!=PillarEntity.class||p.getType()!=MiscEntityTypes.EARTH_PILLAR.get()||p.level()!=f.w
            ||f.w.getEntity(p.getUUID())!=p||!p.isAlive()||p.isRemoved()||p.getOwner()!=f.foe||p.getLife()-p.getAge()<=minLife
            ||p.getExtendingTick()<1||p.getExtendingTick()>40||!loaded(f.w,p.getBoundingBox().inflate(2D)))return false;
        return new AABB(f.a.getEyePosition(),f.foe.getBoundingBox().getCenter()).inflate(.25D).intersects(p.getBoundingBox());
    }
    private static PillarEntity ray(Mob a,ServerLevel w){
        var eye=a.getEyePosition();
        if(!loaded(w,new AABB(eye,eye.add(a.getViewVector(1F).scale(REACH))).inflate(.25D)))return null;
        Entity selected=ObjectSelectionHelper.getTargetingEntity(PillarEntity.class,a,REACH,.2D,false);
        return selected instanceof PillarEntity p?p:null;
    }
    private static boolean slot(F f){
        var s=TensuraStorages.getAbilityFrom(f.a);
        return s!=null&&s.isAbilityInActivePreset(f.key,f.i.getSkill(),0);
    }
    private static boolean live(F f){return !f.revoked&&f.a.level()==f.w&&f.w.getGameTime()-f.born<=CAST+4
        &&slot(f)&&pair(f.a,f.foe,f.i)&&pillar(f,20);}
    private static boolean scene(Mob a,LivingEntity t,ManasSkillInstance i){
        if(!(t instanceof Mob foe)||!(a.level() instanceof ServerLevel w)||!pair(a,foe,i)||!funds(a))return false;
        var existing=PENDING.get(a);
        if(existing!=null)return !existing.revoked&&existing.i==i&&existing.foe==foe&&pillar(existing,20)&&ray(a,w)==existing.pillar;
        var selected=ray(a,w);
        return selected!=null&&pillar(new F(a,foe,selected,i,-1),CAST+23);
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        if(!(a.getTarget() instanceof Mob foe)||!(a.level() instanceof ServerLevel w)||!pair(a,foe,i)||!funds(a))return false;
        var f=PENDING.get(a);
        if(f!=null)return !f.revoked&&f.i==i&&f.foe==foe&&pillar(f,20);
        if(w.getGameTime()<NEXT.getOrDefault(a,0L))return false;
        var b=new AABB(a.getEyePosition(),foe.getBoundingBox().getCenter()).inflate(.5D);
        return loaded(w,b)&&!w.getEntitiesOfClass(PillarEntity.class,b,p->pillar(new F(a,foe,p,i,-1),CAST+23)).isEmpty();
    }
    public AciApi.Role role(){return AciApi.Role.CONTROL;}
    public int mode(){return 0;}
    public int castTicks(Mob a,ManasSkillInstance i){return CAST;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public double range(Mob a,ManasSkillInstance i){return REACH;}
    public double priority(){return 65D;}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return a.getTarget()==t&&candidate(a,i);}
    static boolean aim(Mob a,LivingEntity t,ManasSkillInstance i){return scene(a,t,i);}
    static boolean press(Mob a,LivingEntity t,ManasSkillInstance i,int key,BooleanSupplier stock){
        if(PENDING.containsKey(a)||!(t instanceof Mob foe)||!(a.level() instanceof ServerLevel w)||!candidate(a,i))return false;
        var p=ray(a,w);if(p==null)return false;
        var f=new F(a,foe,p,i,key);
        if(!live(f)||!pillar(f,CAST+23)||!stock.getAsBoolean()||!live(f))return false;
        PENDING.put(a,f);NEXT.put(a,w.getGameTime()+CAST+60);return true;
    }
    static boolean release(Mob a,LivingEntity t,ManasSkillInstance i,int key,Runnable stock){
        var f=PENDING.get(a);
        if(f==null||ACTIVE.get()!=null||f.i!=i||f.key!=key||f.foe!=t||!live(f)||ray(a,f.w)!=f.pillar||!funds(a))return false;
        ACTIVE.set(f);try{stock.run();return f.paid&&f.selected&&f.roster&&f.written;}
        catch(Decline refused){return false;}
        finally{ACTIVE.remove();finish(a,i);}
    }
    public static boolean debit(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier stock){
        var f=ACTIVE.get();if(f==null||f.a!=a||f.i!=i)return stock.getAsBoolean();
        if(f.attempted||mode!=0||!live(f)||ray(f.a,f.w)!=f.pillar||!funds(f.a))return true;
        f.attempted=true;var e=TensuraStorages.getExistenceFrom(a);double mp=e.getMagicule(),ap=e.getAura();
        if(stock.getAsBoolean())return true;
        f.paid=e==TensuraStorages.getExistenceFrom(a)&&Math.abs(mp-e.getMagicule()-MP)<1e-6&&ap==e.getAura()&&live(f);
        return !f.paid;
    }
    public static <T extends Entity>T target(Class<T> clazz,LivingEntity a,double range,double radius,boolean piercing,Supplier<T> stock){
        var f=ACTIVE.get();if(f==null||f.a!=a)return stock.get();
        if(!PillarEntity.class.equals(clazz)||!f.paid||f.selected||range!=REACH||radius!=.2D||piercing||!live(f))throw new Decline();
        T actual=stock.get();if((Object)actual!=f.pillar||!live(f))throw new Decline();
        f.selected=true;return actual;
    }
    public static <T extends Entity>List<T> roster(Level w,Class<T> clazz,AABB b,Predicate<? super T> nativeCheck,
            Function<Predicate<? super T>,List<T>> stock){
        var f=ACTIVE.get();if(f==null)return stock.apply(nativeCheck);
        if(w!=f.w||!PillarEntity.class.equals(clazz)||!f.selected||f.roster||!live(f)||!b.equals(f.pillar.getBoundingBox().inflate(2D)))throw new Decline();
        var roster=stock.apply(p->(Object)p==f.pillar&&nativeCheck.test(p));
        if(roster.size()!=1||(Object)roster.getFirst()!=f.pillar||!live(f))throw new Decline();
        f.roster=true;return roster;
    }
    public static void shorten(PillarEntity p,int ticks,Runnable stock){
        var f=ACTIVE.get();
        if(f==null){stock.run();return;}
        if(!f.roster||f.written||p!=f.pillar||!live(f)||ticks!=p.getExtendingTick())throw new Decline();
        stock.run();f.written=p.getLife()-p.getAge()==ticks;
    }
    public static boolean stockTerrain(LivingEntity a){var f=ACTIVE.get();return f==null||f.a!=a;}
    static void finish(Mob a,ManasSkillInstance i){var f=PENDING.get(a);if(f!=null&&f.i==i){f.revoked=true;PENDING.remove(a,f);}}
    static void target(LivingChangeTargetEvent e){
        if(e.isCanceled()||!(e.getEntity().level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        for(var f:List.copyOf(PENDING.values()))if(f.w==w&&(e.getEntity()==f.a&&e.getNewAboutToBeSetTarget()!=f.foe||e.getEntity()==f.foe&&e.getNewAboutToBeSetTarget()!=f.a))finish(f.a,f.i);
    }
    static void leave(EntityLeaveLevelEvent e){
        if(!(e.getLevel() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        for(var f:List.copyOf(PENDING.values()))if(f.w==w&&(e.getEntity()==f.a||e.getEntity()==f.foe||e.getEntity()==f.pillar))finish(f.a,f.i);
    }
    static void tick(ServerTickEvent.Post e){for(var f:List.copyOf(PENDING.values()))if(f.w.getServer()==e.getServer()&&f.w.getGameTime()-f.born>CAST+4)finish(f.a,f.i);}
    static void stop(ServerStoppedEvent e){for(var f:List.copyOf(PENDING.values()))if(f.w.getServer()==e.getServer())finish(f.a,f.i);NEXT.clear();}
}
