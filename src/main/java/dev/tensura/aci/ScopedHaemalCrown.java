package dev.tensura.aci;

import com.github.hvnbael.trnightmare.ability.magic.blood.BloodRite;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmareBloodRiteConfig;
import dev.tensura.aci.mixin.ScopedNativePegasusContactFrame;
import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.magic.Magic;
import io.github.manasmods.tensura.damage.TensuraDamageTypes;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.entity.monster.GreaterDaemonEntity;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Ravager;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/** Haemal Crown's genuine resource substitution and original-only Crimson Thorns follow-up. */
public enum ScopedHaemalCrown implements AciApi.Adapter {
    INPUT;
    private static final ResourceLocation ID=ResourceLocation.parse("trnightmare:haemal_crown");
    private static final String CROWN_TYPE="com.github.hvnbael.trnightmare.ability.magic.blood.HaemalCrownMagic";
    private static final int CHANT=60,MP=52500,COOLDOWN=180,LIFE=400,RANGE=12;
    private static final float CROWN_THORNS_HP=8,THORNS_HP=4;
    public interface NativeCrown {
        ServerLevel aci$world();
        LivingEntity aci$caster();
        long aci$until();
        Set<ResourceLocation> aci$paid();
    }
    private static final class Pin {
        static final boolean EXACT=OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11);
        static final Field MAP=field();
        private static Field field(){
            if(!EXACT)return null;
            try{
                var f=BloodRite.class.getDeclaredField("CROWNS");
                return f.trySetAccessible()?f:null;
            }catch(ReflectiveOperationException|RuntimeException|LinkageError ex){return null;}
        }
    }
    private static Map<?,?> stockMap(){
        try{return Pin.MAP!=null&&Pin.MAP.get(null) instanceof Map<?,?> m?m:null;}
        catch(ReflectiveOperationException|RuntimeException|LinkageError ex){return null;}
    }
    static ScopedHaemalCrown adapter(ManasSkillInstance i){
        return i!=null&&Settings.enabled&&Settings.verifiedDefaults&&Settings.nightmaresMagic
            &&Settings.scopedHaemalCrown&&Settings.scopedCrimsonThorns&&!Settings.legacyNativeAdapters
            &&Pin.EXACT&&Pin.MAP!=null&&StockCastOwnership.pinnedPair()
            &&ID.equals(i.getSkillId())&&i.getModes()==1&&i.getSkill() instanceof Magic
            &&CROWN_TYPE.equals(i.getSkill().getClass().getName())?INPUT:null;
    }
    private static boolean settings(){
        try{
            var q=ConfigRegistry.getConfig(NightmareBloodRiteConfig.class);
            var c=q.HaemalCrown;
            return !q.General.selfDamageCanKill&&c.castTicks==CHANT&&c.magiculeCost==MP&&c.cooldown==COOLDOWN
                &&c.durationTicks==LIFE&&c.magiculePerHealth==1000D&&c.minimumHealthCost==2F&&c.damageMultiplier==1.5F;
        }catch(RuntimeException|LinkageError ex){return false;}
    }
    private static boolean book(Mob a,ManasSkillInstance i){
        var s=SkillAPI.getSkillsFrom(a);
        return i!=null&&s!=null&&s.getSkill(i.getSkillId()).orElse(null)==i&&i.getMastery()>=0
            &&!i.isSubInstance()&&!i.isTemporarySkill()&&!i.shouldRemove()&&!i.isToggled()&&i.canInteractSkill(a);
    }
    private static boolean loaded(ServerLevel w,Mob a,Mob foe){
        var b=new AABB(a.position(),foe.position()).inflate(2D);
        return w.getWorldBorder().isWithinBounds(b)&&w.hasChunksAt(BlockPos.containing(b.minX,b.minY,b.minZ),
            BlockPos.containing(b.maxX,b.maxY,b.maxZ));
    }
    static boolean actorShape(Mob a){return a.getClass()==GoblinEntity.class||a.getClass()==GreaterDaemonEntity.class;}
    private static boolean pair(Mob a,Mob foe,ServerLevel w){
        return actorShape(a)&&foe.getClass()==Ravager.class&&((Ravager)foe).getCurrentRaid()==null
            &&a.level()==w&&foe.level()==w&&w.getServer().isSameThread()&&w.getEntity(a.getUUID())==a&&w.getEntity(foe.getUUID())==foe
            &&a.getTarget()==foe&&foe.getTarget()==a&&a.isAlive()&&foe.isAlive()&&!a.isRemoved()&&!foe.isRemoved()
            &&!a.isBaby()&&!a.isNoAi()&&!foe.isNoAi()&&a.getVehicle()==null&&foe.getVehicle()==null&&!a.isVehicle()&&!foe.isVehicle()
            &&!a.isShiftKeyDown()&&!a.isSleeping()&&!a.isUsingItem()&&!a.isInvulnerable()&&!foe.isInvulnerable()
            &&a.getAbsorptionAmount()==0&&foe.getAbsorptionAmount()==0
            &&a.getActiveEffects().isEmpty()&&foe.getActiveEffects().isEmpty()&&a.getMainHandItem().isEmpty()&&a.getOffhandItem().isEmpty()
            &&!StockCastOwnership.blocksAci(a)&&!NativeOrigins.changing(a)&&!NativeOrigins.changing(foe)
            &&!SerpentLance.summoned(a)&&!SerpentLance.summoned(foe)
            &&NativeOwnership.confirmedUnowned(a)&&NativeOwnership.confirmedUnowned(foe)
            &&NativeOwnership.singleOwnerLane(a,foe,null)&&a.canAttack(foe)&&foe.canAttack(a)
            &&Combat.eligibleBaseDelayedAttack(a,foe)&&Combat.ordinaryMovementMob(a)&&BloodRite.enemy(a,foe)
            &&a.distanceToSqr(foe)<=RANGE*RANGE&&w.getNearestPlayer(a,64)==null&&w.getNearestPlayer(foe,64)==null&&loaded(w,a,foe);
    }
    private static boolean resources(Mob a,int minimum){
        var x=TensuraStorages.getExistenceFrom(a);
        return x!=null&&Double.isFinite(x.getMagicule())&&x.getMagicule()>=minimum&&Double.isFinite(x.getAura())
            &&a.getAttributeValue(TensuraAttributes.MAGIC_COST_MULTIPLIER)==1D;
    }
    private static boolean health(Mob a){
        return a.getHealth()>16F&&Float.isFinite(a.getHealth())&&BloodRite.canSpill(a,CROWN_THORNS_HP);
    }
    private static final IdentityHashMap<Mob,Lease> LEASES=new IdentityHashMap<>();
    private static final class Lease {
        final Mob actor,foe;
        final ManasSkillInstance i,thorns;
        final ServerLevel w;
        final int key;
        final long until;
        Object nativeRow;
        boolean incoming,billAttempted,billed,armed,spent,revoked,converted,convertAttempt,chargeHurt,hit;
        final Set<DamageSource> boosted=java.util.Collections.newSetFromMap(new IdentityHashMap<>());
        final Set<DamageSource> positiveSources=java.util.Collections.newSetFromMap(new IdentityHashMap<>());
        float hpBefore;
        Lease(Mob a,Mob t,ManasSkillInstance i,ManasSkillInstance thorns,ServerLevel w,int key){
            actor=a;foe=t;this.i=i;this.thorns=thorns;this.w=w;this.key=key;until=w.getGameTime()+LIFE;
        }
    }
    private static final ThreadLocal<Lease> INSTALL=new ThreadLocal<>(),PAYING=new ThreadLocal<>(),SELF=new ThreadLocal<>();
    private static final class Declined extends RuntimeException{Declined(){super(null,null,false,false);}}
    private static ManasSkillInstance ready(Mob a,LivingEntity foe,ManasSkillInstance i){
        if(adapter(i)!=INPUT||!(foe instanceof Mob t)||!(a.level() instanceof ServerLevel w)||!pair(a,t,w)
            ||!book(a,i)||i.isMastered(a)||i.onCoolDown(0)||!i.canActivateSkill(a,0)||!settings()
            ||!resources(a,MP)||!health(a)||t.getHealth()<80F||LEASES.containsKey(a))return null;
        var nativeRows=stockMap();
        if(nativeRows==null||nativeRows.containsKey(a.getUUID()))return null;
        var mg=(Magic)i.getSkill();
        if(mg.getCastingTime(i,a)!=CHANT||mg.getMagiculeCost(a,i,0)!=MP||mg.getAuraCost(a,i,0)!=0D)return null;
        return ScopedCrimsonThorns.crownFollowup(a,t,true);
    }
    public static boolean hideWindup(LivingEntity a,ManasSkillInstance i,int mode){
        return mode==0&&a instanceof Mob mob&&Combat.haemalHeld(mob,i);
    }
    @Override public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    @Override public double priority(){return 75D;}
    @Override public int mode(){return 0;}
    @Override public int castTicks(Mob a,ManasSkillInstance i){return CHANT;}
    @Override public double range(Mob a,ManasSkillInstance i){return RANGE;}
    @Override public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    @Override public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return ready(a,t,i)!=null;}
    static boolean aim(Mob a,LivingEntity t,ManasSkillInstance i){return ready(a,t,i)!=null;}
    private static boolean slot(Lease f){
        var s=TensuraStorages.getAbilityFrom(f.actor);
        return s!=null&&s.isAbilityInActivePreset(f.key,f.i.getSkill(),0);
    }
    private static boolean installing(Lease f){
        return !f.revoked&&adapter(f.i)==INPUT&&settings()&&pair(f.actor,f.foe,f.w)&&slot(f)
            &&book(f.actor,f.i)&&book(f.actor,f.thorns)&&f.w.getGameTime()+LIFE==f.until;
    }
    static boolean release(Mob a,LivingEntity t,ManasSkillInstance i,int key,Runnable nativeRelease){
        if(INSTALL.get()!=null)return false;
        var thorns=ready(a,t,i);if(thorns==null)return false;
        var f=new Lease(a,(Mob)t,i,thorns,(ServerLevel)a.level(),key);
        if(!slot(f))return false;
        INSTALL.set(f);
        try{
            nativeRelease.run();
            return (f.armed=f.billed&&resident(f)&&i.getCoolDown(0)==COOLDOWN&&installing(f));
        }catch(Declined stopped){
            return false;
        }finally{
            INSTALL.remove();
            if(!f.armed)retire(f);
        }
    }
    public static boolean enter(LivingEntity a,ManasSkillInstance i,int clock,int key,int mode,BooleanSupplier stock){
        var f=INSTALL.get();if(f==null||f.actor!=a)return stock.getAsBoolean();
        if(f.i!=i||f.incoming||clock<CHANT||clock>CHANT+2||key!=f.key||mode!=0||!installing(f))return false;
        f.incoming=true;return stock.getAsBoolean();
    }
    public static boolean debit(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier stock){
        var f=INSTALL.get();if(f==null||f.actor!=a)return stock.getAsBoolean();
        if(!f.incoming||f.billAttempted||f.i!=i||mode!=0||!installing(f)||!resources(f.actor,MP))return true;
        f.billAttempted=true;
        var x=TensuraStorages.getExistenceFrom(a);double mp=x.getMagicule(),ap=x.getAura();float hp=a.getHealth();
        boolean insufficient=stock.getAsBoolean();
        f.billed=!insufficient&&x==TensuraStorages.getExistenceFrom(a)&&mp-x.getMagicule()==MP&&ap==x.getAura()&&hp==a.getHealth()&&installing(f);
        return !f.billed;
    }
    public static Object store(Map<?,?> m,Object key,Object item,ServerLevel w,LivingEntity a,Supplier<Object> stock){
        var f=INSTALL.get();if(f==null||f.actor!=a)return stock.get();
        if(!f.incoming||!f.billed||f.nativeRow!=null||!installing(f)||w!=f.w||stockMap()!=m||!a.getUUID().equals(key)
            ||m.containsKey(key)||!(item instanceof NativeCrown n)||n.aci$caster()!=a||n.aci$world()!=w
            ||n.aci$until()!=f.until||!n.aci$paid().isEmpty())throw new Declined();
        Object old=stock.get();
        if(old!=null||m.get(key)!=item)throw new Declined();
        f.nativeRow=item;LEASES.put(f.actor,f);return old;
    }
    private static boolean resident(Lease f){
        var rows=stockMap();
        return f.nativeRow!=null&&rows!=null&&rows.get(f.actor.getUUID())==f.nativeRow&&LEASES.get(f.actor)==f;
    }
    private static boolean live(Lease f){
        return f.armed&&!f.revoked&&f.w.getGameTime()<f.until&&adapter(f.i)==INPUT&&settings()&&resident(f)
            &&pair(f.actor,f.foe,f.w)&&book(f.actor,f.i)&&book(f.actor,f.thorns);
    }
    private static void retire(Lease f){
        f.revoked=true;
        if(LEASES.get(f.actor)!=f)return;
        LEASES.remove(f.actor);
        var rows=stockMap();if(rows!=null&&rows.get(f.actor.getUUID())==f.nativeRow)rows.remove(f.actor.getUUID());
    }
    public static void beforeTick(MinecraftServer server){
        for(var f:new ArrayList<>(LEASES.values())){
            if(f.w.getServer()!=server||!f.armed)continue;
            // Keep the provider's own terminal visual/removal on natural expiry.
            if(f.w.getGameTime()>=f.until&&resident(f))continue;
            if(!live(f))retire(f);
        }
    }
    public static void afterTick(MinecraftServer server){
        for(var f:new ArrayList<>(LEASES.values()))if(f.w.getServer()==server&&f.armed&&!resident(f))retire(f);
    }
    static void target(LivingChangeTargetEvent e){
        if(e.isCanceled())return;
        for(var f:new ArrayList<>(LEASES.values()))if(e.getEntity()==f.actor&&e.getNewAboutToBeSetTarget()!=f.foe
            ||e.getEntity()==f.foe&&e.getNewAboutToBeSetTarget()!=f.actor)retire(f);
        var f=INSTALL.get();
        if(f!=null&&(e.getEntity()==f.actor&&e.getNewAboutToBeSetTarget()!=f.foe
            ||e.getEntity()==f.foe&&e.getNewAboutToBeSetTarget()!=f.actor))f.revoked=true;
    }
    static void leave(EntityLeaveLevelEvent e){
        for(var f:new ArrayList<>(LEASES.values()))if(e.getEntity()==f.actor||e.getEntity()==f.foe)retire(f);
        var f=INSTALL.get();if(f!=null&&(e.getEntity()==f.actor||e.getEntity()==f.foe))f.revoked=true;
    }
    static void stop(ServerStoppedEvent ignored){for(var f:new ArrayList<>(LEASES.values()))retire(f);}
    static boolean follows(Mob a,LivingEntity t,ManasSkillInstance i){
        var f=LEASES.get(a);return f!=null&&f.foe==t&&f.thorns==i&&live(f)&&!f.spent;
    }
    static boolean paidFollows(Mob a,LivingEntity t,ManasSkillInstance i){
        var f=LEASES.get(a);return f!=null&&f.foe==t&&f.thorns==i&&live(f)&&f.spent&&f.converted;
    }
    static boolean healthQuote(Mob a,LivingEntity t,ManasSkillInstance i){
        return follows(a,t,i)&&resources(a,0)&&health(a)&&t.getHealth()>=80F;
    }
    static boolean payFollowup(Mob a,LivingEntity t,ManasSkillInstance i,BooleanSupplier stock){
        var f=LEASES.get(a);
        if(f==null||!healthQuote(a,t,i)||PAYING.get()!=null)return true;
        var x=TensuraStorages.getExistenceFrom(a);double mp=x.getMagicule(),ap=x.getAura();float hp=a.getHealth();
        f.convertAttempt=false;f.converted=false;f.chargeHurt=false;PAYING.set(f);
        try{
            boolean insufficient=stock.getAsBoolean();
            return insufficient||!f.converted||!live(f)||x!=TensuraStorages.getExistenceFrom(a)
                ||mp!=x.getMagicule()||ap!=x.getAura()||hp-a.getHealth()!=CROWN_THORNS_HP;
        }finally{PAYING.remove();if(f.convertAttempt)f.spent=true;}
    }
    public static Boolean conversion(LivingEntity a,ManasSkillInstance i,double ap,double mp,Supplier<Boolean> stock){
        var owned=LEASES.get(a);
        if(owned==null)return stock.get();
        var f=PAYING.get();
        // Do not divert any other native input's economy through an ACI-owned Crown.
        if(f!=owned||f.thorns!=i||SELF.get()!=null)return null;
        if(f.convertAttempt||ap!=0D||mp!=8000D||!healthQuote(f.actor,f.foe,i))return Boolean.TRUE;
        f.convertAttempt=true;f.hpBefore=a.getHealth();
        try{
            Boolean output=stock.get();
            return Boolean.FALSE.equals(output)&&f.converted?Boolean.FALSE:Boolean.TRUE;
        }catch(Declined veto){return Boolean.TRUE;}
    }
    public static void conversionSpill(LivingEntity a,float amount,Runnable stock){
        var f=PAYING.get();
        if(f==null||f.actor!=a){stock.run();return;}
        if(!f.convertAttempt||f.chargeHurt||SELF.get()!=null||f.converted||!live(f)||amount!=CROWN_THORNS_HP||a.getHealth()!=f.hpBefore)throw new Declined();
        int oldInv=a.invulnerableTime;
        SELF.set(f);
        try{stock.run();if(!f.converted||!live(f))throw new Declined();}
        finally{
            SELF.remove();
            if(!f.converted&&a.getHealth()==f.hpBefore&&a.invulnerableTime==0)a.invulnerableTime=oldInv;
        }
    }
    public static boolean convertingSelf(LivingEntity a){var f=SELF.get();return f!=null&&f.actor==a;}
    public static void convertedReset(LivingEntity a,int n,Runnable stock){
        var f=SELF.get();
        if(f==null||f.actor!=a){stock.run();return;}
        if(n!=0||!live(f)||f.converted||a.getHealth()!=f.hpBefore)throw new Declined();
        stock.run();
    }
    public static boolean convertedHurt(LivingEntity a,DamageSource src,float n,BooleanSupplier stock){
        var f=SELF.get();
        if(f==null||f.actor!=a)return stock.getAsBoolean();
        if(n!=CROWN_THORNS_HP||f.chargeHurt||f.converted||!live(f)||a.getHealth()!=f.hpBefore)throw new Declined();
        f.chargeHurt=true;
        f.converted=ScopedNativePegasusContactFrame.bloodDebit(a,src,n,()->live(f)&&SELF.get()==f,stock)
            &&a.getHealth()==f.hpBefore-n;
        if(!f.converted)throw new Declined();
        return true;
    }
    public static boolean paidRecord(Set<?> storage,Object key,BooleanSupplier stock){
        var f=PAYING.get();
        if(f==null||!(f.nativeRow instanceof NativeCrown n)||n.aci$paid()!=storage)return stock.getAsBoolean();
        if(!f.converted||!live(f)
            ||!f.thorns.getSkillId().equals(key)||!storage.isEmpty())throw new Declined();
        if(!stock.getAsBoolean())throw new Declined();
        return true;
    }
    public static float boost(LivingEntity foe,DamageSource s,float raw,Function<Float,Float> stock){
        var f=s==null?null:LEASES.get(s.getEntity());
        if(f==null)return stock.apply(raw);
        if(!f.spent||!f.converted||f.foe!=foe||!live(f)||!ScopedCrimsonThorns.crownSplit(f.actor,foe,f.thorns,s)
            ||!Float.isFinite(raw)||raw<=0F||raw>72.5F||!f.boosted.add(s))return raw;
        float out=stock.apply(raw);
        if(out!=raw*1.5F)return raw;
        f.positiveSources.add(s);return out;
    }
    static boolean hitReadback(Mob a,LivingEntity t,ManasSkillInstance i,DamageSource s){
        var f=LEASES.get(a);return f!=null&&f.foe==t&&f.thorns==i&&f.positiveSources.contains(s);
    }
    static boolean secondDebit(LivingEntity a,DamageSource s,float n,BooleanSupplier auth,BooleanSupplier stock){
        return n==THORNS_HP&&ScopedNativePegasusContactFrame.bloodDebit(a,s,n,auth,stock);
    }
}

