package dev.tensura.aci;

import dev.architectury.event.EventResult;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.manascore.skill.impl.SkillStorage;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import java.lang.reflect.*;
import java.util.*;
import java.util.function.*;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/** Exact learned native defensive toggle + real upkeep. No raw damage, attribute installation or fake billing. */
public final class NightmareDefenseStances {
    public static final String HEARING_SKILL="com.github.hvnbael.trnightmare.ability.magic.water.poison.HearingMagic";
    public static final String SCALES_SKILL="com.github.hvnbael.trnightmare.ability.magic.earth.steel.IronDragonScalesMagic";
    public static final String POISON="com.github.hvnbael.trnightmare.ability.magic.water.poison.PoisonMagic";
    public static final String STEEL="com.github.hvnbael.trnightmare.ability.magic.earth.steel.SteelMagic";
    public static final String PIN="46b7164fdbbc01e3261d85f8fd967133ae0f9ac3aa4bb1e479c797ae85db0fd0";
    private static final String TAG="tensura_aci_night_defense_stance_v1";
    private static final ResourceLocation SCALES_KEY=ResourceLocation.parse("trnightmare:iron_dragon_scales");
    private static final ResourceLocation FORCE=ResourceLocation.parse("trnightmare:iron_dragon_force");
    private static final int WINDOW=44, SPACING=160;
    public interface Hook {}
    public interface DetectHook {}
    public interface HearingHook {}
    public interface SteelHook {}
    private enum Route {
        HEARING("hearing_magic",HEARING_SKILL,20), IRON("iron_dragon_scales",SCALES_SKILL,120);
        final ResourceLocation id;final String type;final double cost;
        Route(String p,String type,double cost){id=ResourceLocation.fromNamespaceAndPath("trnightmare",p);this.type=type;this.cost=cost;}
    }
    private static final class Config {
        final Method cfg;final Field[] keys; final double[] expected;
        Config(Class<?> type, Route r) throws ReflectiveOperationException {
            cfg=type.getDeclaredMethod("cfg");
            if(!cfg.trySetAccessible())throw new IllegalAccessException();
            var names=r==Route.HEARING?new String[]{"magiculePerSecond","radius","windupRange","dodgeChance","masteryIntervalSeconds"}
                :new String[]{"magiculePerSecond","armor","toughness","hotSeconds","burnDamage","igniteSeconds","masteryIntervalSeconds"};
            expected=r==Route.HEARING?new double[]{20,24,4,.1,30}
                :new double[]{120,10,6,5,(double)18.13f,3,30};
            keys=new Field[names.length];
            for(int k=0;k<names.length;k++)keys[k]=cfg.getReturnType().getField(names[k]);
        }
        boolean match(){
            try{var x=cfg.invoke(null);if(x==null)return false;
                for(int k=0;k<keys.length;k++)if(!(keys[k].get(x) instanceof Number n)||n.doubleValue()!=expected[k])return false;
                return true;
            }catch(ReflectiveOperationException|RuntimeException|LinkageError unavailable){return false;}
        }
    }
    private static final ClassValue<Optional<Config>> CONFIG=new ClassValue<>(){
        @Override protected Optional<Config> computeValue(Class<?> type){
            for(var r:Route.values())if(r.type.equals(type.getName()))try{return Optional.of(new Config(type,r));}
                catch(ReflectiveOperationException|RuntimeException|LinkageError bad){return Optional.empty();}
            return Optional.empty();
        }
    };
    private static final class Provider {
        static final boolean PINNED=pinned();
        static final boolean EXACT=PINNED&&OfflinePackProjectileProfile.matches();
        static final Field HEARINGS=record(POISON,"HEARINGS"), HOT=record(STEEL,"HOT"), HEARING_OWNER=record(POISON+"$Hearing","listener");
        static final Class<?> HEARING_TYPE=type(POISON+"$Hearing");
        private static boolean pinned(){
            try{return VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()
                &&NightmareDiscovery.hasDigest("trnightmare",PIN);
            }catch(java.io.IOException|java.security.GeneralSecurityException|RuntimeException|LinkageError absent){return false;}
        }
        private static Class<?> type(String name){
            if(!PINNED)return null;
            try{return Class.forName(name,false,NightmareDefenseStances.class.getClassLoader());}
            catch(ReflectiveOperationException|RuntimeException|LinkageError bad){return null;}
        }
        private static Field record(String name,String key){
            try{var c=type(name);if(c==null)return null;var f=c.getDeclaredField(key);return f.trySetAccessible()?f:null;}
            catch(ReflectiveOperationException|RuntimeException|LinkageError bad){return null;}
        }
        static Map<?,?> lookup(Field f){
            try{return f!=null&&f.get(null) instanceof Map<?,?> m?m:null;}
            catch(ReflectiveOperationException|RuntimeException|LinkageError bad){return null;}
        }
        static boolean owner(Object entry, Mob a){
            try{return HEARING_OWNER!=null&&HEARING_TYPE!=null&&entry!=null&&entry.getClass()==HEARING_TYPE&&HEARING_OWNER.get(entry)==a;}
            catch(ReflectiveOperationException|RuntimeException|LinkageError bad){return false;}
        }
        static boolean hearingAvailable(){
            var t=type(POISON);
            return t!=null&&HearingHook.class.isAssignableFrom(t)&&HEARING_OWNER!=null
                &&detect();
        }
        private static boolean detect(){
            var p=type("com.github.hvnbael.trnightmare.event.PoisonMagicHandler");
            return p!=null&&DetectHook.class.isAssignableFrom(p);
        }
        static boolean steelAvailable(){
            var t=type("com.github.hvnbael.trnightmare.event.SteelMagicHandler");
            return t!=null&&SteelHook.class.isAssignableFrom(t)&&HOT!=null;
        }
    }
    private static final class Lease {
        final Route r;final Mob a,foe;final ServerLevel w;final SkillStorage b;final ManasSkillInstance i;final long expiry;
        Object hearing;
        AttributeModifier armor,toughness;
        boolean captured,revoked,retiring;
        int tick=-1, billed=-1;
        Lease(Route r,Mob a,Mob foe,SkillStorage b,ManasSkillInstance i){
            this.r=r;this.a=a;this.foe=foe;this.b=b;this.i=i;w=(ServerLevel)a.level();expiry=w.getGameTime()+WINDOW;
        }
    }
    private static final Map<Mob,Lease> OWNED=new IdentityHashMap<>();
    private static final Map<ManasSkillInstance,Lease> INSTANCES=Collections.synchronizedMap(new IdentityHashMap<>());
    private static final Map<Mob,Long> NEXT=new WeakHashMap<>();
    private static final ThreadLocal<Lease> SET=new ThreadLocal<>(), TICK=new ThreadLocal<>();
    private static Route lane(ManasSkillInstance i){
        if(i==null||!(i.getSkill() instanceof Hook)||i.getModes()!=1)return null;
        for(var r:Route.values())if(r.id.equals(i.getSkillId())&&r.type.equals(i.getSkill().getClass().getName()))return r;
        return null;
    }
    private static boolean enabled(){
        return Settings.enabled&&Settings.verifiedDefaults&&Settings.nightmaresMagic&&!Settings.legacyNativeAdapters
            &&Settings.nightmareDefenseStances&&Provider.EXACT;
    }
    private static AttributeModifier attr(Mob a,boolean armor){
        var t=a.getAttribute(armor?Attributes.ARMOR:Attributes.ARMOR_TOUGHNESS);return t==null?null:t.getModifier(SCALES_KEY);
    }
    private static boolean identity(Lease c){
        var n=c.i.getTag();
        return c.b==SkillAPI.getSkillsFrom(c.a)&&c.b.getSkill(c.r.id).orElse(null)==c.i&&n!=null&&n.hasUUID(TAG)
            &&c.a.getUUID().equals(n.getUUID(TAG))&&c.r.id.toString().equals(c.a.getPersistentData().getString(TAG));
    }
    private static Object nativeHearing(Mob a){var m=Provider.lookup(Provider.HEARINGS);return m==null?null:m.get(a.getUUID());}
    private static boolean cold(Mob a,SkillStorage b){
        var m=Provider.lookup(Provider.HOT);
        return m!=null&&!m.containsKey(a.getUUID())&&!a.isOnFire()&&!b.getSkill(FORCE).map(ManasSkillInstance::isToggled).orElse(false)
            &&!DragonForceModes.carrying(a);
    }
    private static boolean loaded(ServerLevel w,AABB box){
        return w.getWorldBorder().isWithinBounds(box)&&w.hasChunksAt(BlockPos.containing(box.minX,box.minY,box.minZ),BlockPos.containing(box.maxX,box.maxY,box.maxZ));
    }
    private static boolean same(Route r,Mob a,Mob t,SkillStorage b,ManasSkillInstance i){
        if(!enabled()||r==null||lane(i)!=r||a.getClass()!=GoblinEntity.class||t==null||t.getClass()!=Zombie.class
            ||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t
            ||t.level()!=w||a.getTarget()!=t||t.getTarget()!=a||!a.isAlive()||!t.isAlive()||a.isBaby()||t.isBaby()
            ||a.isNoAi()||t.isNoAi()||a.isPassenger()||a.isVehicle()||t.isPassenger()||t.isVehicle()||a.isSleeping()
            ||a.isUsingItem()||a.isShiftKeyDown()||a.isInLiquid()||t.isInLiquid()||a.distanceToSqr(t)>36||!a.hasLineOfSight(t)
            ||w.getNearestPlayer(a,56)!=null||w.getNearestPlayer(t,56)!=null||!Combat.eligibleBaseDelayedAttack(a,t)
            ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)||!NativeOwnership.singleOwnerLane(a,t,null)
            ||StockCastOwnership.blocksAci(a)||NativeOrigins.changing(a)||NativeOrigins.changing(t)||SerpentLance.summoned(a)||SerpentLance.summoned(t)
            ||i.isTemporarySkill()||i.isSubInstance()||i.shouldRemove()||!Double.isFinite(i.getMastery())||i.getMastery()<0||i.isMastered(a)
            ||!i.canInteractSkill(a)||b.getSkill(r.id).orElse(null)!=i||b.getLearnedSkills().size()>128
            ||!CONFIG.get(i.getSkill().getClass()).map(Config::match).orElse(false))return false;
        return r==Route.IRON?Provider.steelAvailable()&&cold(a,b):
            Provider.hearingAvailable()&&Provider.lookup(Provider.HEARINGS)!=null&&loaded(w,a.getBoundingBox().inflate(24));
    }
    private static boolean budget(Mob a,double cost){
        var e=TensuraStorages.getExistenceFrom(a);if(e==null||!a.getAttributes().hasAttribute(TensuraAttributes.MAX_MAGICULE))return false;
        double max=a.getAttributeValue(TensuraAttributes.MAX_MAGICULE);
        return Double.isFinite(max)&&max>0&&Double.isFinite(e.getMagicule())&&Double.isFinite(e.getAura())
            &&e.getMagicule()>=cost+Math.max(1,max*.1);
    }
    private static boolean candidate(Route r,Mob a,Mob t,SkillStorage b,ManasSkillInstance i){
        if(!same(r,a,t,b,i)||i.isToggled()||i.onCoolDown(0)||!i.canActivateSkill(a,0)||!i.canBeToggled(a)||!b.getHeldSkills().isEmpty()
            ||!budget(a,3*r.cost)||(!t.isWithinMeleeAttackRange(a)&&!t.isAggressive()))return false;
        return r==Route.HEARING?nativeHearing(a)==null:
            a.getAttribute(Attributes.ARMOR)!=null&&a.getAttribute(Attributes.ARMOR_TOUGHNESS)!=null&&attr(a,true)==null&&attr(a,false)==null;
    }
    static boolean start(Mob a,LivingEntity foe,SkillStorage b){
        if(!Settings.nightmareDefenseStances||!(foe instanceof Mob t)||OWNED.containsKey(a)||SET.get()!=null
            ||a.getPersistentData().contains(TAG)||a.level().getGameTime()<NEXT.getOrDefault(a,0L))return false;
        for(var r:Route.values()){
            var i=b.getSkill(r.id).orElse(null);if(!candidate(r,a,t,b,i))continue;
            var c=new Lease(r,a,t,b,i);NEXT.put(a,c.w.getGameTime()+SPACING);
            try{
                boolean invoked=ExtraToggles.change(a,b,i,true,()->{
                    if(!candidate(r,a,t,b,i))return false;
                    OWNED.put(a,c);INSTANCES.put(i,c);
                    a.getPersistentData().putString(TAG,r.id.toString());i.getOrCreateTag().putUUID(TAG,a.getUUID());
                    SET.set(c);return true;
                });
                if(!invoked||!identity(c)||!i.isToggled()||c.revoked)return false;
                if(r==Route.IRON){
                    if(!shape(c.armor,10)||!shape(c.toughness,6)||!ownsEffect(c))return false;
                }
                c.captured=true;return true;
            }catch(RuntimeException|LinkageError declined){return false;}
            finally{SET.remove();if(!c.captured&&OWNED.get(a)==c)retire(c);}
        }
        return false;
    }
    private static boolean shape(AttributeModifier v,double expected){
        return v!=null&&v.id().equals(SCALES_KEY)&&v.amount()==expected&&v.operation()==AttributeModifier.Operation.ADD_VALUE;
    }
    private static boolean ownsEffect(Lease c){
        if(c.r==Route.HEARING){
            var m=Provider.lookup(Provider.HEARINGS);if(m==null)return false;var record=m.get(c.a.getUUID());
            return c.hearing==record&&(record==null||Provider.owner(record,c.a));
        }
        return attr(c.a,true)==c.armor&&attr(c.a,false)==c.toughness;
    }
    private static boolean live(Lease c){
        return !c.revoked&&!c.retiring&&c.captured&&OWNED.get(c.a)==c&&INSTANCES.get(c.i)==c&&c.w.getGameTime()<c.expiry
            &&identity(c)&&c.i.isToggled()&&same(c.r,c.a,c.foe,c.b,c.i)&&ownsEffect(c);
    }
    public static void notice(ManasSkillInstance i){
        var c=INSTANCES.get(i);
        if(c!=null&&(SET.get()==c||TICK.get()==c))return;
        if(c!=null){c.revoked=true;detach(c);}
        var n=i.getTag();if(n!=null&&n.hasUUID(TAG))n.remove(TAG);
    }
    private static void detach(Lease c){
        OWNED.remove(c.a,c);INSTANCES.remove(c.i,c);
        if(c.r.id.toString().equals(c.a.getPersistentData().getString(TAG)))c.a.getPersistentData().remove(TAG);
    }
    private static void removeOwnArmor(Lease c){
        var a=c.a.getAttribute(Attributes.ARMOR);var t=c.a.getAttribute(Attributes.ARMOR_TOUGHNESS);
        if(a!=null&&c.armor!=null&&a.getModifier(SCALES_KEY)==c.armor)a.removeModifier(SCALES_KEY);
        if(t!=null&&c.toughness!=null&&t.getModifier(SCALES_KEY)==c.toughness)t.removeModifier(SCALES_KEY);
    }
    private static void retire(Lease c){
        if(c.retiring)return;
        c.retiring=true;c.revoked=true;
        var old=SET.get();SET.set(c);
        try{
            if(identity(c)&&c.i.isToggled()){
                boolean providerSafe=ownsEffect(c);
                c.i.setToggled(false);
                if(providerSafe)c.i.onToggleOff(c.a);
                else if(c.r==Route.IRON)removeOwnArmor(c);
                c.b.checkAndMarkDirty(c.i);
            }
        }finally{
            var n=c.i.getTag();if(n!=null&&n.hasUUID(TAG)&&c.a.getUUID().equals(n.getUUID(TAG)))n.remove(TAG);
            detach(c);if(old==null)SET.remove();else SET.set(old);
        }
    }
    public static void addIron(AttributeInstance a,AttributeModifier modifier,Runnable nativeAdd){
        var c=SET.get()!=null?SET.get():TICK.get();
        if(c==null||c.r!=Route.IRON||a!=c.a.getAttribute(Attributes.ARMOR)&&a!=c.a.getAttribute(Attributes.ARMOR_TOUGHNESS)){
            nativeAdd.run();return;
        }
        boolean armor=a==c.a.getAttribute(Attributes.ARMOR);var owned=armor?c.armor:c.toughness;
        if(!identity(c)||c.revoked||!shape(modifier,armor?10:6)
            ||a.getModifier(SCALES_KEY)!=owned||owned!=null)throw new Declined();
        nativeAdd.run();
        if(a.getModifier(SCALES_KEY)!=modifier)throw new Declined();
        if(armor)c.armor=modifier;else c.toughness=modifier;
    }
    /** End before vanilla computes foreign incoming damage with these leased armor attributes. */
    public static void hostileWrite(LivingEntity a,DamageSource source){
        if(OWNED.isEmpty()||!(a instanceof Mob m)||!(m.level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        var c=OWNED.get(m);if(c==null)return;
        if(source==null||source.getEntity()!=c.foe||source.getDirectEntity()!=c.foe||source.is(DamageTypeTags.IS_FIRE)||!live(c))retire(c);
    }
    public static void upkeep(LivingEntity a,ManasSkillInstance i,Runnable vanilla){
        var c=a instanceof Mob m?OWNED.get(m):null;
        if(c==null||c.i!=i){vanilla.run();return;}
        if(TICK.get()!=null||!live(c)){retire(c);return;}
        if(a.tickCount==c.tick)return;
        c.tick=a.tickCount;TICK.set(c);
        try{vanilla.run();}
        finally{
            TICK.remove();
            if(!live(c))retire(c);
        }
    }
    public static boolean bill(LivingEntity a,double ap,double mp,BooleanSupplier nativePay){
        var c=TICK.get();
        if(c==null||a!=c.a)return nativePay.getAsBoolean();
        if(!live(c)||ap!=0D||mp!=c.r.cost||c.billed==c.tick||!budget(c.a,c.r.cost))return true;
        c.billed=c.tick;var e=TensuraStorages.getExistenceFrom(c.a);
        double before=e.getMagicule(),aura=e.getAura();
        return nativePay.getAsBoolean()||TensuraStorages.getExistenceFrom(c.a)!=e
            ||!Double.isFinite(e.getMagicule())||Math.abs(before-e.getMagicule()-mp)>1e-6||e.getAura()!=aura||!live(c);
    }
    public static Object hearingRecord(LivingEntity a,Map<?,?> m,Object key, Supplier<Object> original){
        var c=TICK.get();
        if(c==null||c.r!=Route.HEARING||c.a!=a)return original.get();
        if(!live(c)||m!=Provider.lookup(Provider.HEARINGS)||!a.getUUID().equals(key))throw new Declined();
        Object obj=original.get();
        if(!Provider.owner(obj,c.a)||m.get(key)!=obj||c.hearing!=null&&c.hearing!=obj)throw new Declined();
        c.hearing=obj;return obj;
    }
    private static final class Declined extends RuntimeException {Declined(){super(null,null,false,false);}}
    public static boolean beforeListen(LivingEntity a){
        if(!(a instanceof Mob m))return true;
        var c=OWNED.get(m);if(c==null||c.r!=Route.HEARING)return true;
        if(TICK.get()==c)return live(c);
        retire(c);return true;
    }
    public static boolean originalRead(LivingEntity a,Entity t){
        if(!(a instanceof Mob m))return true;
        var c=OWNED.get(m);return c==null||c.r!=Route.HEARING||t==c.foe&&live(c);
    }
    public static boolean heard(LivingEntity a,Entity t,DamageSource s){
        if(!(a instanceof Mob m))return true;
        var c=OWNED.get(m);return c==null||c.r!=Route.HEARING||t==c.foe&&s!=null
            &&s.getEntity()==t&&s.getDirectEntity()==t&&c.hearing!=null&&live(c);
    }
    public static void nativeColdScales(LivingEntity a,DamageSource source){
        if(!(a instanceof Mob m))return;
        var c=OWNED.get(m);if(c==null||c.r!=Route.IRON)return;
        // A native fire hit would create a separate HOT retaliation state surviving toggle-off.
        // End the ACI cold-armor lease first; provider logic then sees genuine remaining stock modes.
        if(source==null||source.getEntity()!=c.foe||source.getDirectEntity()!=c.foe||source.is(DamageTypeTags.IS_FIRE)||!live(c)){
            retire(c);
        }
    }
    public static boolean existingMapRemoval(LivingEntity a,Map<?,?> map,Object key){
        if(!(a instanceof Mob m))return true;
        var c=OWNED.get(m);
        if(c==null||c.r!=Route.HEARING||SET.get()!=c&&TICK.get()!=c)return true;
        var record=map.get(key);
        return map==Provider.lookup(Provider.HEARINGS)&&a.getUUID().equals(key)&&record==c.hearing
            &&(record==null||Provider.owner(record,c.a));
    }
    public static void tickUpkeep(LivingEntity a,ManasSkillInstance i,Runnable vanilla){
        try{upkeep(a,i,vanilla);}catch(Declined refused){
            if(a instanceof Mob m){var c=OWNED.get(m);if(c!=null&&c.i==i)retire(c);}
        }
    }
    static void pre(EntityTickEvent.Pre ev){
        if(ev.getEntity() instanceof Mob m){var c=OWNED.get(m);if(c!=null&&!live(c))retire(c);}
    }
    static void target(LivingChangeTargetEvent ev){
        if(ev.isCanceled()||!(ev.getEntity().level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        for(var c:List.copyOf(OWNED.values()))if(ev.getEntity()==c.a&&ev.getNewAboutToBeSetTarget()!=c.foe
            ||ev.getEntity()==c.foe&&ev.getNewAboutToBeSetTarget()!=c.a)retire(c);
    }
    static void leave(EntityLeaveLevelEvent ev){
        if(ev.getLevel() instanceof ServerLevel w&&w.getServer().isSameThread())
            for(var c:List.copyOf(OWNED.values()))if(ev.getEntity()==c.a||ev.getEntity()==c.foe)retire(c);
    }
    static void join(EntityJoinLevelEvent ev){
        if(!(ev.getEntity() instanceof Mob m)||!Provider.PINNED||!m.getPersistentData().contains(TAG)
            ||!(ev.getLevel() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        var b=SkillAPI.getSkillsFrom(m);if(b==null)return;
        var id=ResourceLocation.tryParse(m.getPersistentData().getString(TAG));var i=id==null?null:b.getSkill(id).orElse(null);
        var r=lane(i);var n=i==null?null:i.getTag();
        if(r!=null&&n!=null&&n.hasUUID(TAG)&&m.getUUID().equals(n.getUUID(TAG))){
            // Per-actor persisted owner token only. Native attributes are transient; do not clear any loaded foreign modifier or native shared record.
            if(i.isToggled())i.setToggled(false);
            n.remove(TAG);b.checkAndMarkDirty(i);
        }
        m.getPersistentData().remove(TAG);
    }
    static void stopped(ServerStoppedEvent ev){
        for(var c:List.copyOf(OWNED.values()))if(c.w.getServer()==ev.getServer())retire(c);
        NEXT.keySet().removeIf(a->a.level() instanceof ServerLevel w&&w.getServer()==ev.getServer());
    }
    static void register(){
        SkillEvents.REMOVE_SKILL.register((i,e,mode)->{
            var c=INSTANCES.get(i);if(c!=null&&c.a==e)retire(c);return EventResult.pass();
        });
    }
    private NightmareDefenseStances(){}
}