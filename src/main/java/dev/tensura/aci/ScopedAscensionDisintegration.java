package dev.tensura.aci;

import io.github.manasmods.tensura.effect.template.TensuraMobEffectInstance;

import com.github.hvnbael.trnightmare.ability.skill.intrinsic.humansoul.KindnessGuard;
import com.github.hvnbael.trnightmare.entity.soul.KindnessShieldEntity;
import dev.tensura.aci.mixin.ScopedNativePegasusContactFrame;
import com.simplygray.tensuraaddon.AddonSkillConfig;
import com.simplygray.tensuraaddon.entity.SkillFxEntity;
import com.simplygray.tensuraaddon.registry.AddonEntityTypes;
import io.github.manasmods.manascore.attribute.api.ManasCoreAttributes;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.ability.magic.*;
import io.github.manasmods.tensura.ability.skill.resist.ResistSkill;
import io.github.manasmods.tensura.damage.*;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.storage.ep.IExistence;
import io.github.manasmods.tensura.util.ObjectSelectionHelper;
import java.util.*;
import java.util.function.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;

/** Native Ascension release, exact no-save SkillFx body, native freeze, and the original two damage calls. */
public final class ScopedAscensionDisintegration implements AciApi.Adapter {
    public static final ScopedAscensionDisintegration INPUT=new ScopedAscensionDisintegration();
    public static final String TYPE="com.simplygray.tensuraaddon.magic.DisintegrationMagic";
    private static final ResourceLocation ID=ResourceLocation.parse("ascension:disintegration");
    private static final ResourceLocation PARALYSIS=ResourceLocation.parse("tensura:paralysis");
    private static final int STRIKE=160, LOCK=162, LIFE=230, MAX=10;
    private static final double FRACTION=.9D, DIVISOR=1000D, RANGE=40D;
    /** Independent exact bytecode weave evidence. No partial adapter is selectable. */
    public interface SkillWoven{}
    public interface BodyWoven{}
    public interface EffectAccess {}
    public interface ResistRead {double aci$disintegrationResistanceThreshold();}
    public interface EffectState {
        MobEffectInstance aci$disintegrationHidden();
    }
    private static final class Denied extends RuntimeException{Denied(){super(null,null,false,false);}}
    private static final class ForeignVeto extends RuntimeException{ForeignVeto(){super(null,null,false,false);}}
    private static final class Profile{
        static final boolean TRUSTED=exact();
        private static boolean exact(){
            try{return OfflinePackProjectileProfile.matches()&&VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()
                &&NightmareDiscovery.hasDigest("trnightmare","46b7164fdbbc01e3261d85f8fd967133ae0f9ac3aa4bb1e479c797ae85db0fd0")
                &&NightmareDiscovery.hasDigest("ascension","e60daf54c5728a900c65a49bb34723f7b20b4b3efb856a25bae44714cebb35b6");}
            catch(java.io.IOException|java.security.GeneralSecurityException|RuntimeException|LinkageError ex){return false;}
        }
    }
    private static final Map<Mob,Cast> CASTERS=new IdentityHashMap<>(), TARGETS=new IdentityHashMap<>();
    private static final Map<Holder<Attribute>,Double> ATTRS=Map.of(Attributes.MOVEMENT_SPEED,-.20000000298023224D*5,
        ManasCoreAttributes.SWIM_SPEED_MULTIPLIER,-.20000000298023224D*5,Attributes.JUMP_STRENGTH,-.33000001311302185D*5,
        Attributes.ATTACK_SPEED,-.10000000149011612D*5,Attributes.BLOCK_BREAK_SPEED,-.30000001192092896D*5);
    private static final Map<SkillFxEntity,Cast> BODIES=new IdentityHashMap<>();
    private static final Map<MobEffectInstance,Carrier> EFFECTS=new IdentityHashMap<>();
    private static final ThreadLocal<Cast> INPUT_FRAME=new ThreadLocal<>(), TICK=new ThreadLocal<>(),
        HIT=new ThreadLocal<>(), DEEP=new ThreadLocal<>();
    private static final ThreadLocal<Carrier> OFFER=new ThreadLocal<>(), ATTRIBUTES=new ThreadLocal<>(),
        REMOVAL=new ThreadLocal<>();
    private static final class Cast{
        final Mob a,t;final ManasSkillInstance i;final ServerLevel w;final int key,preset;
        final Vec3 origin;final float radius,raw;final double mp,ap;final IExistence billing;
        final long until;
        final Map<AttributeInstance,AttributeModifier> modifiers=new IdentityHashMap<>();
        SkillFxEntity body;
        Carrier carrier;
        DamageSource nativeSource;
        IExistence spirit;
        int lastFreeze,lastAge,postPhysicalIframes;
        boolean aimed,attempted,paid,atSpawn,inserted,ticker,strike,committed,revoked,force,zero,teleported,stopped;
        boolean struck,enteredStrike,zeroIframes,physicalEntered,physicalCompleted,physicalBlocked,spiritOffered,enteredSpirit,spiritBlocked,written;
        Cast(Mob a,Mob t,ManasSkillInstance i,int key,int preset,IExistence x){
            this.a=a;this.t=t;this.i=i;this.key=key;this.preset=preset;billing=x;w=(ServerLevel)a.level();
            origin=t.position();radius=Math.max(2.5F,t.getBbWidth()*1.5F+1.5F);
            mp=x.getMagicule();ap=x.getAura();raw=(float)(mp/DIVISOR);until=w.getGameTime()+LIFE+5;
        }
    }
    private static final class Carrier{
        final Cast f;final MobEffectInstance e;boolean entered,published,installed;
        Carrier(Cast f,MobEffectInstance e){this.f=f;this.e=e;}
    }
    private static ServerLevel main(Entity e){
        return e!=null&&e.level() instanceof ServerLevel w&&w.getServer().isSameThread()?w:null;
    }
    private static boolean finite(Vec3 p){return p!=null&&Double.isFinite(p.x)&&Double.isFinite(p.y)&&Double.isFinite(p.z);}
    private static Holder<MobEffect> paralysis(){return TensuraMobEffects.getReference(TensuraMobEffects.PARALYSIS);}
    private static boolean cfg(ServerLevel w){
        return w!=null&&Settings.enabled&&Settings.verifiedDefaults&&!Settings.legacyNativeAdapters&&Settings.scopedAscensionDisintegration
            &&Profile.TRUSTED&&AddonSkillConfig.DISINTEGRATION_ENABLED.get()&&AddonSkillConfig.DISINTEGRATION_MAGICS.get()==20
            &&AddonSkillConfig.DISINTEGRATION_CAST.get()==40&&AddonSkillConfig.DISINTEGRATION_CAST_M.get()==20
            &&AddonSkillConfig.DISINTEGRATION_COOLDOWN.get()==60&&AddonSkillConfig.DISINTEGRATION_RANGE.get()==RANGE
            &&AddonSkillConfig.DISINTEGRATION_FRACTION.get()==FRACTION&&AddonSkillConfig.DISINTEGRATION_DIVISOR.get()==DIVISOR
            &&(!AddonSkillConfig.DISINTEGRATION_CRATER.get()||!w.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING));
    }
    private static boolean exact(ManasSkillInstance i){
        return i!=null&&ID.equals(i.getSkillId())&&i.getModes()==1&&i.getSkill() instanceof SkillWoven
            &&TYPE.equals(i.getSkill().getClass().getName());
    }
    private static boolean learned(ManasSkillInstance i){
        return i!=null&&!i.isTemporarySkill()&&!i.isSubInstance()&&!i.shouldRemove()&&Double.isFinite(i.getMastery())&&i.getMastery()>=0;
    }
    private static boolean known(Mob a,ManasSkillInstance i,boolean atCast){
        var b=SkillAPI.getSkillsFrom(a);var e=TensuraStorages.getExistenceFrom(a);
        if(!exact(i)||!learned(i)||i.isToggled()||b==null||b.getSkill(ID).orElse(null)!=i||e==null
            ||!e.isTrueHero()&&!e.isTrueDemonLord()||e.isSpiritualForm()||!i.canInteractSkill(a))return false;
        if(!atCast)return true;
        if(e.getSleepModeTime()>0||!i.canActivateSkill(a,0)||i.onCoolDown(0)||b.getLearnedSkills().size()>256)return false;
        int n=0;
        for(var learned:b.getLearnedSkills())if(learned(learned)&&learned.getSkill() instanceof Magic m&&m.isMastered(learned,a)&&++n>=20)return true;
        return false;
    }
    private static boolean pair(Mob a,Mob t,ServerLevel w){
        return w!=null&&a.getClass()==GoblinEntity.class&&t.getClass()==Zombie.class&&(Object)t instanceof EffectAccess
            &&a.level()==w&&t.level()==w&&w.getEntity(a.getUUID())==a&&w.getEntity(t.getUUID())==t
            &&a.isAlive()&&t.isAlive()&&!a.isBaby()&&!t.isBaby()&&!a.isNoAi()&&!t.isNoAi()&&!t.isInvulnerable()
            &&!a.isPassenger()&&!a.isVehicle()&&!t.isPassenger()&&!t.isVehicle()&&!a.isSleeping()&&!t.isSleeping()
            &&!a.isUsingItem()&&!a.isShiftKeyDown()&&a.getTarget()==t&&t.getTarget()==a&&a.canAttack(t)&&t.canAttack(a)
            &&!NativeOrigins.changing(a)&&!NativeOrigins.changing(t)&&!StockCastOwnership.blocksAci(a)
            &&NativeOwnership.confirmedUnowned(a)&&NativeOwnership.confirmedUnowned(t)&&NativeOwnership.singleOwnerLane(a,t,null)
            &&!SerpentLance.summoned(a)&&!SerpentLance.summoned(t)&&!Combat.operatorDisabled(t)
            &&Combat.eligibleBaseDelayedAttack(a,t)&&a.distanceToSqr(t)<=RANGE*RANGE&&w.getNearestPlayer(t,64)==null;
    }
    private static boolean loaded(ServerLevel w,AABB b){
        return w.getWorldBorder().isWithinBounds(b)&&w.hasChunksAt(BlockPos.containing(b.minX,b.minY,b.minZ),BlockPos.containing(b.maxX,b.maxY,b.maxZ));
    }
    private static AABB landing(ServerLevel w,Mob a,Mob t,Vec3 origin,float radius){
        if(!finite(origin)||!finite(t.position())||!finite(a.position())||radius!=2.5F||t.distanceToSqr(origin)>.64D||!t.onGround())return null;
        var targetAt=t.getBoundingBox().move(origin.subtract(t.position()));var swept=targetAt.minmax(t.getBoundingBox());
        if(!loaded(w,swept.inflate(.05D))||!w.noCollision(t,swept)||w.containsAnyLiquid(swept))return null;
        return swept;
    }
    private static boolean arena(ServerLevel w,Mob a,Mob t,Vec3 origin,float radius,boolean physical){
        var sweep=landing(w,a,t,origin,radius);if(sweep==null)return false;
        var near=sweep.inflate(physical?radius*4F:1.2D);
        return loaded(w,near)&&w.getEntitiesOfClass(LivingEntity.class,near,e->e!=a&&e!=t&&e.isAlive()).isEmpty();
    }
    private static boolean noForeignAttributes(Mob t,Cast f){
        for(var k:ATTRS.keySet()){
            var stat=t.getAttribute(k);if(stat==null)continue;
            var active=stat.getModifier(PARALYSIS);if(active!=null&&(f==null||active!=f.modifiers.get(stat)))return false;
        }
        return t.getAttribute(Attributes.MOVEMENT_SPEED)!=null&&t.getAttribute(Attributes.JUMP_STRENGTH)!=null;
    }
    private static boolean noForeignEffect(Mob t,Cast f){
        var live=t.getEffect(paralysis());
        return live==null||f!=null&&f.carrier!=null&&live==f.carrier.e&&EFFECTS.get(live)==f.carrier
            &&live instanceof EffectState state&&state.aci$disintegrationHidden()==null;
    }
    private static double mp(Mob a){
        var x=TensuraStorages.getExistenceFrom(a);return x==null?Double.NaN:x.getMagicule();
    }
    private static boolean durable(Mob t,float raw){
        var x=TensuraStorages.getExistenceFrom(t);
        return x!=null&&Double.isFinite(x.getSpiritualHealth())&&x.getSpiritualHealth()>2D*raw
            &&Float.isFinite(t.getHealth())&&t.getHealth()>2F*raw&&!t.isDeadOrDying();
    }

    private static boolean noNativeProtection(Mob t){
        var x=com.github.hvnbael.trnightmare.ability.skill.intrinsic.humansoul.KindnessSoulSkill.CONFIG;
        if(x==null||x.shieldSize!=3D||!loaded((ServerLevel)t.level(),t.getBoundingBox().inflate(x.shieldSize)))return false;
        var ogre=t.getEffect(TensuraMobEffects.getReference(TensuraMobEffects.OGRE_BERSERKER));
        return (ogre==null||ogre.getAmplifier()<1)&&!KindnessGuard.isImmortal(t)&&KindnessShieldEntity.findProtecting(t)==null;
    }
    private static boolean noPotentialSpiritLearning(Mob t,float raw){
        var book=SkillAPI.getSkillsFrom(t);if(book==null||book.getLearnedSkills().size()>256)return false;
        for(var i:book.getLearnedSkills()){
            if(i.getMastery()>=0D||!(i.getSkill() instanceof ResistSkill r)||r.getResistType()!=ResistSkill.ResistType.RESISTANCE)continue;
            // This read does not warm or edit the native skill singleton's lazily computed cache.
            if(!(r instanceof ResistRead read))return false;
            double threshold=read.aci$disintegrationResistanceThreshold();
            if(!Double.isFinite(threshold)||threshold<raw)return false;
        }
        return true;
    }
    public static boolean protectedPhysical(LivingEntity victim,DamageSource source){
        var f=HIT.get();
        if(f==null||!f.physicalEntered||f.physicalCompleted||f.nativeSource!=source)return false;
        // A reentrant attempt to spend our exact source on a different victim is still ours to decline.
        f.physicalBlocked=true;return true;
    }
    /** Compose with a late native physical boundary: never revive a canceled/protected owned hit. */
    public static boolean latePhysicalAllowed(LivingEntity victim,DamageSource source){
        var f=HIT.get();
        if(f==null||!f.physicalEntered||f.physicalCompleted||f.nativeSource!=source)return true;
        if(f.t!=victim||f.physicalBlocked||!authority(f)||!source(f,source)||!noNativeProtection(f.t)
            ||!durable(f.t,f.raw)||!arena(f.w,f.a,f.t,f.origin,f.radius,true)){
            f.physicalBlocked=true;return false;
        }
        return true;
    }
    /** Active only in our installed native deep call, even if predecessors changed their mutable source. */
    public static boolean protectedSpirit(LivingEntity victim,Entity attacker){
        var f=DEEP.get();
        if(f==null||!f.enteredSpirit||f.t!=victim||f.a!=attacker)return false;
        f.spiritBlocked=true;return true;
    }
    public static void beforeSpiritLearning(LivingEntity victim,Entity attacker){
        if(protectedSpirit(victim,attacker))throw new Denied();
    }


    static boolean listed(ManasSkillInstance i){return Settings.scopedAscensionDisintegration&&Profile.TRUSTED&&exact(i);}
    static boolean candidate(Mob a,ManasSkillInstance i){
        if(!Settings.scopedAscensionDisintegration||!(a.getTarget() instanceof Mob t)||!exact(i)||CASTERS.size()>=MAX||BODIES.size()>=2*MAX||EFFECTS.size()>=2*MAX
            ||CASTERS.containsKey(a)||TARGETS.containsKey(t))return false;
        var w=main(a);float raw=(float)(mp(a)/DIVISOR);
        return cfg(w)&&pair(a,t,w)&&known(a,i,true)&&i.getSkill() instanceof Magic m&&m.getAuraCost(a,i,0)==0D
            &&raw>=1F&&raw<=9F&&durable(t,raw)&&noForeignAttributes(t,null)&&noForeignEffect(t,null)
            &&noNativeProtection(t)&&noPotentialSpiritLearning(t,raw)
            &&arena(w,a,t,t.position(),Math.max(2.5F,t.getBbWidth()*1.5F+1.5F),true);
    }
    public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    public int mode(){return 0;}
    public int castTicks(Mob a,ManasSkillInstance i){return i.getSkill() instanceof Magic m?m.getCastingTime(i,a):-1;}
    public double range(Mob a,ManasSkillInstance i){return RANGE;}
    public double priority(){return 69;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return ObjectSelectionHelper.getTargetingEntity(a,RANGE,false);}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return t==a.getTarget()&&candidate(a,i);}
    private static boolean slotted(Cast f){
        var s=TensuraStorages.getAbilityFrom(f.a);
        return s!=null&&s.getActivePreset()==f.preset&&s.isAbilityInActivePreset(f.key,f.i.getSkill(),0);
    }
    private static boolean pre(Cast f){
        return !f.revoked&&main(f.a)==f.w&&cfg(f.w)&&pair(f.a,f.t,f.w)&&known(f.a,f.i,!f.paid)&&slotted(f)
            &&TensuraStorages.getExistenceFrom(f.a)==f.billing&&durable(f.t,f.raw)&&noForeignEffect(f.t,f)&&noForeignAttributes(f.t,f)
            &&noNativeProtection(f.t)&&noPotentialSpiritLearning(f.t,f.raw)
            &&arena(f.w,f.a,f.t,f.origin,f.radius,true);
    }
    static boolean release(Mob a,LivingEntity victim,ManasSkillInstance i,int key,Runnable stock){
        if(INPUT_FRAME.get()!=null||!(victim instanceof Mob t)||a.getTarget()!=t||!candidate(a,i))return false;
        var ep=TensuraStorages.getExistenceFrom(a);var slots=TensuraStorages.getAbilityFrom(a);
        if(ep==null||slots==null||!Double.isFinite(ep.getAura())||!Double.isFinite(ep.getMagicule())||ep.getMagicule()<DIVISOR)return false;
        var f=new Cast(a,t,i,key,slots.getActivePreset(),ep);if(!pre(f))return false;
        INPUT_FRAME.set(f);CASTERS.put(a,f);TARGETS.put(t,f);
        try{
            stock.run();
            if(f.revoked||!f.paid||!f.inserted||!f.ticker||!f.strike||i.getCoolDown(0)!=60
               ||ep.getMagicule()!=f.mp*(1D-FRACTION)||ep.getAura()!=f.ap||!body(f))return false;
            f.committed=true;return true;
        }catch(Denied nope){return false;}
        finally{INPUT_FRAME.remove();if(!f.committed)revoke(f);}
    }
    private static Cast input(LivingEntity a,ManasSkillInstance i){var f=INPUT_FRAME.get();return f!=null&&f.a==a&&f.i==i?f:null;}
    public static LivingEntity aim(LivingEntity a,ManasSkillInstance i,double range,boolean fluid,Supplier<LivingEntity> stock){
        var f=input(a,i);if(f==null)return stock.get();
        if(f.aimed||range!=RANGE||fluid||!pre(f))return null;
        LivingEntity actual=stock.get();
        if(actual!=f.t||!pre(f))return null;
        f.aimed=true;return actual;
    }
    public static void debit(LivingEntity a,ManasSkillInstance i,IExistence e,double amount,Runnable stock){
        var f=input(a,i);if(f==null){stock.run();return;}
        if(!f.aimed||f.attempted||!pre(f)||e!=f.billing||e.getMagicule()!=f.mp||e.getAura()!=f.ap||amount!=f.mp*(1D-FRACTION))throw new Denied();
        f.attempted=true;stock.run();f.paid=e.getMagicule()==amount&&e.getAura()==f.ap;
        if(!f.paid)throw new Denied();
    }
    public static SkillFxEntity spawn(LivingEntity a,ManasSkillInstance i,SkillFxEntity.Kind k,Level w,Entity actor,Entity victim,Vec3 point,float size,Supplier<SkillFxEntity> stock){
        var f=input(a,i);if(f==null)return stock.get();
        if(!f.paid||!pre(f)||f.atSpawn||f.body!=null||actor!=a||victim!=f.t||w!=f.w||k!=SkillFxEntity.Kind.DISINTEGRATION
            ||!f.t.position().equals(f.origin)||!point.equals(f.origin.add(0,f.t.getBbHeight(),0))||size!=f.radius)throw new Denied();
        f.atSpawn=true;
        try{var e=stock.get();if(!f.inserted||f.body!=e||!body(f))throw new Denied();return e;}
        finally{f.atSpawn=false;}
    }
    public static boolean insert(Level w,Entity e,BooleanSupplier stock){
        var f=INPUT_FRAME.get();
        if(f==null||!f.atSpawn||!(e instanceof SkillFxEntity p)||p.kind()!=SkillFxEntity.Kind.DISINTEGRATION
            ||p.owner()!=f.a||p.target()!=f.t)return stock.getAsBoolean();
        if(f.body!=null||f.inserted||w!=f.w||p.level()!=w||p.getClass()!=SkillFxEntity.class||!(p instanceof BodyWoven)
            ||p.getType()!=AddonEntityTypes.SKILL_FX.get()||!p.position().equals(f.origin)||p.size()!=f.radius||!pre(f))throw new Denied();
        Vec3 nativeCue=f.origin.add(0,f.t.getBbHeight(),0);
        if(!p.point().equals(new Vec3((float)nativeCue.x,(float)nativeCue.y,(float)nativeCue.z)))throw new Denied();
        f.body=p;BODIES.put(p,f);
        boolean added=stock.getAsBoolean();
        f.inserted=added&&f.w.getEntity(p.getUUID())==p&&!p.isRemoved()&&!f.revoked;return f.inserted;
    }
    private static boolean body(Cast f){
        var p=f.body;
        return p!=null&&f.inserted&&BODIES.get(p)==f&&p.kind()==SkillFxEntity.Kind.DISINTEGRATION
            &&p.level()==f.w&&f.w.getEntity(p.getUUID())==p&&!p.isRemoved()&&p.owner()==f.a&&p.target()==f.t
            &&p.position().equals(f.origin)&&p.size()==f.radius;
    }
    private static boolean authority(Cast f){
        return f.committed&&!f.revoked&&main(f.a)==f.w&&cfg(f.w)&&pair(f.a,f.t,f.w)&&known(f.a,f.i,false)
            &&CASTERS.get(f.a)==f&&TARGETS.get(f.t)==f&&body(f)&&f.w.getGameTime()<=f.until;
    }
    public static Consumer<SkillFxEntity> ticker(LivingEntity a,ManasSkillInstance i,SkillFxEntity body,Consumer<SkillFxEntity> stock){
        var f=input(a,i);if(f==null)return stock;
        if(f.ticker||!body(f)||f.body!=body||stock==null)throw new Denied();
        f.ticker=true;
        return p->{
            if(f.revoked||!f.committed)return;
            int age=p.tickCount;if(p!=f.body||TICK.get()!=null||!authority(f)||age!=f.lastAge+1||age>LIFE){revoke(f);return;}
            f.lastAge=age;
            if(age<=LOCK&&(!noForeignEffect(f.t,f)||!noForeignAttributes(f.t,f)||!arena(f.w,f.a,f.t,f.origin,f.radius,age==STRIKE))){revoke(f);return;}
            TICK.set(f);
            try{stock.accept(p);if(age<=LOCK&&f.lastFreeze!=age)revoke(f);}
            catch(Denied no){revoke(f);}
            finally{TICK.remove();}
        };
    }
    public static Runnable strike(LivingEntity a,ManasSkillInstance i,SkillFxEntity p,int tick,Runnable stock){
        var f=input(a,i);if(f==null)return stock;
        if(f.strike||!f.ticker||f.body!=p||tick!=STRIKE||!body(f)||stock==null)throw new Denied();
        f.strike=true;
        return ()->{
            if(f.struck||HIT.get()!=null||!authority(f)||p.tickCount!=STRIKE||f.lastFreeze!=STRIKE||!durable(f.t,f.raw)||!noNativeProtection(f.t)||!noPotentialSpiritLearning(f.t,f.raw)
                ||!arena(f.w,f.a,f.t,f.origin,f.radius,true)){revoke(f);return;}
            f.struck=true;HIT.set(f);
            try{stock.run();if(!f.enteredStrike||!f.physicalCompleted)revoke(f);}
            catch(Denied no){revoke(f);}
            finally{HIT.remove();}
        };
    }
    public static boolean tickBody(SkillFxEntity body){
        var f=BODIES.get(body);if(f==null)return true;
        if(!f.committed&&!f.revoked)return false; // no re-entrant native tick inside add transaction
        if(f.revoked||!authority(f)){revoke(f);body.discard();return false;}
        return true;
    }
    private static boolean freezeLane(Cast f,LivingEntity t){
        return f!=null&&t==f.t&&f.force&&f.lastAge<=LOCK&&main(t)==f.w&&!f.revoked&&f.t.isAlive()&&f.a.isAlive()
            &&CASTERS.get(f.a)==f&&TARGETS.get(f.t)==f&&f.a.getTarget()==t&&f.t.getTarget()==f.a&&body(f)
            &&noForeignEffect(f.t,f)&&noForeignAttributes(f.t,f);
    }
    public static void freeze(LivingEntity t,Vec3 origin,Runnable stock){
        var f=TICK.get();if(f==null){stock.run();return;}
        if(f.force&&t!=f.t){TICK.remove();try{stock.run();}finally{TICK.set(f);}return;}
        if(f.force||f.lastFreeze==f.lastAge||t!=f.t||!f.origin.equals(origin)||!authority(f))throw new Denied();
        f.force=true;f.zero=false;f.stopped=false;f.teleported=false;
        try{stock.run();if(f.carrier==null||!f.carrier.installed||f.t.getEffect(paralysis())!=f.carrier.e||!freezeLane(f,t)
            ||!f.zero||!f.stopped||f.t.position().distanceToSqr(origin)>.010000001D)throw new Denied();
            f.lastFreeze=f.lastAge;
        }finally{f.force=false;}
    }
    public static void zero(LivingEntity t,Vec3 v,Runnable stock){
        var f=TICK.get();if(f==null){stock.run();return;}
        if(!freezeLane(f,t)||f.zero||!v.equals(Vec3.ZERO)||landing(f.w,f.a,f.t,f.origin,f.radius)==null)throw new Denied();
        f.zero=true;stock.run();
    }
    public static void teleport(LivingEntity t,double x,double y,double z,Runnable stock){
        var f=TICK.get();if(f==null){stock.run();return;}
        if(!freezeLane(f,t)||!f.zero||f.teleported||x!=f.origin.x||y!=f.origin.y||z!=f.origin.z||t.position().distanceToSqr(f.origin)<=.01||!arena(f.w,f.a,f.t,f.origin,f.radius,false))throw new Denied();
        f.teleported=true;stock.run();
        if(!t.position().equals(f.origin))throw new Denied();
    }
    public static void stop(PathNavigation nav,Runnable stock){
        var f=TICK.get();if(f==null){stock.run();return;}
        if(!freezeLane(f,f.t)||!f.zero||f.stopped||nav!=f.t.getNavigation()||f.t.position().distanceToSqr(f.origin)>.010000001D)throw new Denied();
        f.stopped=true;stock.run();
    }
    private static boolean shape(MobEffectInstance e){
        return e!=null&&e.is(paralysis())&&e.getDuration()==5&&e.getAmplifier()==4&&!e.isAmbient()&&!e.isVisible()&&!e.showIcon()
            &&e instanceof TensuraMobEffectInstance source&&source.tensura$getSource()==null&&source.tensura$getSourceAbility()==null&&e instanceof EffectState state&&state.aci$disintegrationHidden()==null;
    }
    public static void offer(LivingEntity t,MobEffectInstance e,Entity source,Runnable stock){
        var f=TICK.get();if(f==null){stock.run();return;}
        if(!freezeLane(f,t)||!f.zero||!f.stopped||OFFER.get()!=null||source!=null||!shape(e))throw new Denied();
        var c=new Carrier(f,e);OFFER.set(c);
        try{stock.run();if(!c.published||!c.installed||f.carrier!=c||t.getEffect(paralysis())!=e)throw new Denied();}
        finally{OFFER.remove();}
    }
    public static void force(LivingEntity t,MobEffectInstance e,Entity source,Runnable stock){
        var c=OFFER.get();
        if(c==null||c.e!=e){try{stock.run();}catch(ForeignVeto veto){}return;}
        if(t!=c.f.t||c.entered)return; // no replay of the same proposed carrier
        if(source!=null||!shape(e)||!freezeLane(c.f,t))throw new Denied();
        c.entered=true;stock.run();
    }
    public static Object forcePut(LivingEntity t,Map<?,?> map,Object key,Object proposal,Supplier<Object> stock){
        var c=OFFER.get();
        if(c==null&&EFFECTS.isEmpty()||main(t)==null||!paralysis().equals(key))return stock.get();
        var old=map.get(key);
        if(c==null||c.e!=proposal){
            if(proposal instanceof MobEffectInstance next&&!forceBoundary(t,next))throw new ForeignVeto();
            return stock.get();
        }
        var f=c.f;
        if(!c.entered||c.published||!shape(c.e)||!freezeLane(f,t)||old!=null&&(f.carrier==null||old!=f.carrier.e||EFFECTS.get(old)!=f.carrier))
            throw new Denied();
        var prior=f.carrier;
        EFFECTS.put(c.e,c);c.published=true;f.carrier=c; // before callbacks, including saving
        var replaced=stock.get();
        if(prior!=null&&replaced==prior.e)EFFECTS.remove(prior.e,prior);
        if(replaced!=old||t.getEffect(paralysis())!=c.e)throw new Denied();
        return replaced;
    }
    public static boolean privateProposal(MobEffectInstance e){var c=OFFER.get();return c!=null&&c.e==e;}
    public record Admission(MobEffectInstance previous){}
    public static Admission foreignObserved(LivingEntity t,MobEffectInstance incoming,Object observed){
        if(EFFECTS.isEmpty()||main(t)==null||!incoming.is(paralysis()))return null;
        var c=EFFECTS.get(observed);
        return c!=null&&c.f.t==t&&t.getEffect(paralysis())==c.e?new Admission(c.e):null;
    }
    private static boolean materiallyUpdates(MobEffectInstance old,MobEffectInstance incoming){
        return incoming.getAmplifier()>old.getAmplifier()||!old.isInfiniteDuration()
            &&(incoming.isInfiniteDuration()||incoming.getDuration()>old.getDuration())
            ||incoming.isVisible()!=old.isVisible()||incoming.showIcon()!=old.showIcon()
            ||!incoming.isAmbient()&&old.isAmbient();
    }
    public static boolean foreignAfterAdded(LivingEntity t,MobEffectInstance incoming,Admission plan){
        return plan!=null&&t.getEffect(paralysis())==plan.previous&&materiallyUpdates(plan.previous,incoming);
    }
    public static boolean foreignCommit(LivingEntity t,MobEffectInstance incoming,Admission plan,boolean put){
        if(plan==null&&EFFECTS.isEmpty()||main(t)==null||!incoming.is(paralysis()))return true;
        var old=t.getEffect(paralysis());var c=EFFECTS.get(old);
        if(plan==null)return c==null||c.f.t!=t; // never overwrite a new private carrier published by Added
        if(c==null||c.f.t!=t||plan.previous!=old)return false;
        boolean material=materiallyUpdates(old,incoming);
        if(!put)return !material; // ineffective native update remains stock, with the real old instance
        if(!material||!retireExactly(c)||t.getEffect(paralysis())!=null)return false;
        revoke(c.f);return true;
    }
    public static boolean forceBoundary(LivingEntity t,MobEffectInstance incoming){
        if(main(t)==null||!incoming.is(paralysis()))return true;
        var scoped=OFFER.get();
        if(scoped!=null&&scoped.e==incoming)return scoped.entered&&freezeLane(scoped.f,t);
        var c=EFFECTS.get(t.getEffect(paralysis()));
        if(c==null||c.f.t!=t)return true;
        if(!retireExactly(c)||t.getEffect(paralysis())!=null)return false;
        revoke(c.f);return true;
    }
    private static void clearAttributes(Cast f){
        for(var e:f.modifiers.entrySet())if(e.getKey().getModifier(PARALYSIS)==e.getValue())e.getKey().removeModifier(PARALYSIS);
        f.modifiers.clear();
    }
    public static boolean omitSave(LivingEntity t,MobEffectInstance e){
        var c=EFFECTS.get(e);return c!=null&&c.f.t==t;
    }
    private static boolean retireExactly(Carrier c){
        var t=c.f.t;var prior=REMOVAL.get();
        if(EFFECTS.get(c.e)!=c||t.getEffect(paralysis())!=c.e||(prior!=null&&prior.f.t==t))return false;
        REMOVAL.set(c);
        try{return t.removeEffect(paralysis())&&t.getEffect(paralysis())!=c.e;}
        finally{if(prior==null)REMOVAL.remove();else REMOVAL.set(prior);}
    }
    private static void detach(Carrier c){
        if(EFFECTS.get(c.e)==c&&c.f.t.getEffect(paralysis())==c.e)retireExactly(c);
        if(c.f.t.getEffect(paralysis())!=c.e)EFFECTS.remove(c.e,c);
        clearAttributes(c.f); // cancellation leaves only the original short-lived no-save native carrier
    }
    public static Object removeKey(LivingEntity t,Map<?,?> map,Object key,Supplier<Object> stock){
        var c=REMOVAL.get();
        return c!=null&&c.f.t==t&&paralysis().equals(key)&&(EFFECTS.get(c.e)!=c||map.get(key)!=c.e)?null:stock.get();
    }
    public static void removedAttributes(LivingEntity t,MobEffectInstance e,MobEffect type,AttributeMap map,boolean terminal,Runnable stock){
        var c=EFFECTS.get(e);
        if(c==null||c.f.t!=t||type!=paralysis().value()||map!=t.getAttributes()){stock.run();return;}
        clearAttributes(c.f);
        if(terminal){EFFECTS.remove(e,c);if(c.f.carrier==c)c.f.carrier=null;}
    }
    public static void addAttributes(LivingEntity t,MobEffectInstance e,MobEffect type,AttributeMap map,int amp,Runnable stock){
        var c=EFFECTS.get(e);
        if(c==null){stock.run();return;}
        if(c.f.t!=t||type!=paralysis().value()||map!=t.getAttributes()||amp!=4||e!=t.getEffect(paralysis())
            ||c!=OFFER.get()||!c.published||c.installed||!freezeLane(c.f,t)||ATTRIBUTES.get()!=null)throw new Denied();
        ATTRIBUTES.set(c);
        try{
            stock.run();
            for(var k:ATTRS.keySet()){
                var at=t.getAttribute(k);if(at!=null&&(!c.f.modifiers.containsKey(at)||at.getModifier(PARALYSIS)!=c.f.modifiers.get(at)))throw new Denied();
            }
            c.installed=true;
        }finally{ATTRIBUTES.remove();}
    }
    public static boolean removeTemplate(MobEffect effect,AttributeMap map,AttributeInstance a,ResourceLocation id,BooleanSupplier stock){
        var c=ATTRIBUTES.get();
        if(c==null||effect!=paralysis().value()||map!=c.f.t.getAttributes()||!id.equals(PARALYSIS))return stock.getAsBoolean();
        if(a.getModifier(id)!=null)throw new Denied();
        return stock.getAsBoolean();
    }
    public static void addTemplate(MobEffect effect,AttributeMap map,AttributeInstance a,AttributeModifier template,Runnable stock){
        var c=ATTRIBUTES.get();
        if(c==null||effect!=paralysis().value()||map!=c.f.t.getAttributes()){stock.run();return;}
        var expected=ATTRS.get(a.getAttribute());
        if(expected==null||!template.id().equals(PARALYSIS)||template.amount()!=expected||template.operation()!=AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL
            ||c.f.t.getAttribute(a.getAttribute())!=a||a.getModifier(PARALYSIS)!=null||!freezeLane(c.f,c.f.t)||c.f.modifiers.containsKey(a))throw new Denied();
        c.f.modifiers.put(a,template);a.addTransientModifier(template);
        if(a.getModifier(PARALYSIS)!=template)throw new Denied();
    }
    private static boolean source(Cast f,DamageSource src){
        return src!=null&&src.is(TensuraDamageTypes.DISINTEGRATION)&&src.getEntity()==f.a&&src.getDirectEntity()==f.a
            &&src instanceof TensuraDamageSource exact&&exact.tensura$getAbilityInstance()==f.i&&exact.tensura$getAbilityMode()==0
            &&exact.tensura$getElement()==Element.HOLY&&exact.tensura$getMagicType()==Magic.MagicType.SPIRITUAL
            &&exact.tensura$getResistanceBypassLevel()>=2F&&Float.isFinite(exact.tensura$getResistanceBypassLevel());
    }
    public static void strikeBody(ServerLevel w,LivingEntity a,LivingEntity t,DamageSource src,float damage,Vec3 at,float size,Runnable stock){
        var f=HIT.get();if(f==null){stock.run();return;}
        if(f.enteredStrike&&src!=f.nativeSource&&(a!=f.a||t!=f.t)){
            HIT.remove();try{stock.run();}finally{HIT.set(f);}return;
        }
        if(f.enteredStrike||w!=f.w||a!=f.a||t!=f.t||!at.equals(f.origin)||size!=f.radius||damage!=f.raw||!authority(f)
            ||!source(f,src)||!arena(w,f.a,f.t,f.origin,f.radius,true)||!durable(f.t,f.raw)
            ||!noNativeProtection(f.t)||!noPotentialSpiritLearning(f.t,f.raw))throw new Denied();
        f.enteredStrike=true;f.nativeSource=src;stock.run();
    }
    public static void iframes(LivingEntity t,int n,Runnable stock){
        var f=HIT.get();if(f==null){stock.run();return;}
        if(!f.enteredStrike||f.zeroIframes||n!=0||t!=f.t||!authority(f)||!durable(f.t,f.raw)||!noNativeProtection(f.t))throw new Denied();
        f.zeroIframes=true;stock.run();
    }
    public static boolean physical(LivingEntity t,DamageSource d,float amount,BooleanSupplier stock){
        var f=HIT.get();if(f==null)return stock.getAsBoolean();
        if(!f.zeroIframes||f.physicalEntered||t!=f.t||d!=f.nativeSource||amount!=f.raw||t.invulnerableTime!=0
            ||!authority(f)||!durable(f.t,f.raw)||!source(f,d)||!noNativeProtection(f.t)||!arena(f.w,f.a,f.t,f.origin,f.radius,true)){
            throw new Denied();
        }
        f.physicalEntered=true;
        boolean result=ScopedNativePegasusContactFrame.external(t,d,f.a,amount,
            ()->HIT.get()==f&&authority(f)&&source(f,d)&&latePhysicalAllowed(t,d),stock);
        if(f.physicalBlocked)throw new Denied();
        f.physicalCompleted=true;f.postPhysicalIframes=t.invulnerableTime;return result;
    }
    public static boolean spirit(LivingEntity t,Entity a,DamageSource d,float raw,BooleanSupplier stock){
        var f=HIT.get();if(f==null)return stock.getAsBoolean();
        if(!f.physicalCompleted||f.spiritOffered||t!=f.t||a!=f.a||d!=f.nativeSource||raw!=f.raw||!authority(f)||!source(f,d)
            ||!t.isAlive()||t.invulnerableTime!=f.postPhysicalIframes||DEEP.get()!=null||!noNativeProtection(f.t)||!noPotentialSpiritLearning(f.t,f.raw))return false;
        f.spiritOffered=true;f.spirit=TensuraStorages.getExistenceFrom(t);
        if(f.spirit==null||!Double.isFinite(f.spirit.getSpiritualHealth())||f.spirit.getSpiritualHealth()<=f.raw)return false;
        DEEP.set(f);
        try{return stock.getAsBoolean()&&f.written;}
        catch(Denied no){return false;}
        finally{DEEP.remove();}
    }
    public static boolean spiritBody(LivingEntity t,Entity a,DamageSource src,float raw,float roll,BooleanSupplier stock){
        var f=DEEP.get();if(f==null)return stock.getAsBoolean();
        if(f.enteredSpirit){
            if(src==f.nativeSource)return false; // no nested reuse of our exact provider source
            DEEP.remove();try{return stock.getAsBoolean();}finally{DEEP.set(f);}
        }
        if(t!=f.t||a!=f.a||src!=f.nativeSource||raw!=f.raw||!Float.isFinite(roll)||roll<0F||roll>1F||!authority(f)||!noNativeProtection(f.t))return false;
        f.enteredSpirit=true;return stock.getAsBoolean();
    }
    public static void spiritWrite(IExistence e,double after,DamageSource nativeSource,Changeable<?> finalSource,Changeable<?> finalAmount,Runnable stock){
        var f=DEEP.get();if(f==null){stock.run();return;}
        double before=e.getSpiritualHealth();
        if(!f.enteredSpirit||f.spiritBlocked||f.written||!noNativeProtection(f.t)||e!=f.spirit||e!=TensuraStorages.getExistenceFrom(f.t)||!authority(f)
            ||nativeSource!=f.nativeSource||!source(f,nativeSource)||finalSource==null||finalSource.get()!=nativeSource
            ||finalAmount==null||!(finalAmount.get() instanceof Float amount)||!Float.isFinite(amount)||amount<=0F||amount>f.raw
            ||!Double.isFinite(before)||!Double.isFinite(after)||after<=0D||after>=before||after!=before-amount)throw new Denied();
        stock.run();f.written=true;
    }
    public static void noLethal(){if(DEEP.get()!=null)throw new Denied();}
    public static <E extends Entity> List<E> occupants(ServerLevel w,Class<E> cls,AABB area,Supplier<List<E>> stock){
        var f=HIT.get();if(f==null)return stock.get();
        if(!f.physicalCompleted||w!=f.w||!LivingEntity.class.equals(cls)||!area.equals(f.t.getBoundingBox().inflate(f.radius*4F))||!loaded(w,area))throw new Denied();
        var actual=stock.get();if(!actual.isEmpty())throw new Denied();return actual;
    }
    public static void crater(Runnable stock){if(HIT.get()!=null)throw new Denied();stock.run();}
    private static void revoke(Cast f){
        f.revoked=true;CASTERS.remove(f.a,f);TARGETS.remove(f.t,f);
        if(f.carrier!=null)detach(f.carrier);else clearAttributes(f);
        if(f.body!=null&&f.w.getEntity(f.body.getUUID())!=f.body)BODIES.remove(f.body,f);
        // No discard in a section-manager leave callback. Exact body head or native unload handles it.
    }
    static void changed(LivingChangeTargetEvent e){
        if(CASTERS.isEmpty()||e.isCanceled()||main(e.getEntity())==null||!(e.getEntity() instanceof Mob a))return;
        var f=CASTERS.get(a);if(f!=null&&f.t!=e.getNewAboutToBeSetTarget())revoke(f);
        f=TARGETS.get(a);if(f!=null&&f.a!=e.getNewAboutToBeSetTarget())revoke(f);
    }
    static void left(EntityLeaveLevelEvent e){
        if(CASTERS.isEmpty()&&BODIES.isEmpty()||!(e.getLevel() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        if(e.getEntity() instanceof Mob m){var f=CASTERS.get(m);if(f!=null)revoke(f);f=TARGETS.get(m);if(f!=null)revoke(f);}
        if(e.getEntity() instanceof SkillFxEntity p){var f=BODIES.remove(p);if(f!=null)revoke(f);}
    }
    static void stopped(ServerStoppingEvent e){
        for(var f:List.copyOf(CASTERS.values()))if(f.w.getServer()==e.getServer())revoke(f);
        BODIES.values().removeIf(f->f.w.getServer()==e.getServer());
        EFFECTS.entrySet().removeIf(p->{if(p.getValue().f.w.getServer()!=e.getServer())return false;clearAttributes(p.getValue().f);return true;});
    }
    private ScopedAscensionDisintegration(){}
}
