package dev.tensura.aci;

import com.github.hvnbael.trnightmare.ability.magic.fire.BrilliantFlameMagic;
import com.github.hvnbael.trnightmare.ability.skill.ultimate.TrueDragonGrief;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmareFireMagicConfig;
import dev.tensura.aci.mixin.ScopedBrilliantFlameAccess;
import dev.tensura.aci.mixin.ScopedNativePegasusContactFrame;
import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.manascore.skill.impl.TickingSkill;
import io.github.manasmods.tensura.damage.*;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.entity.monster.OrcDisasterEntity;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.*;
import java.util.*;
import java.util.function.*;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/** Full ordinary Brilliant Flame: native held cost, caster's actual injury, authentic due burst, genuine original burn. */
public enum ScopedBrilliantFlame implements AciApi.Adapter {
    INPUT;
    public static final String TYPE="com.github.hvnbael.trnightmare.ability.magic.fire.BrilliantFlameMagic";
    static final ResourceLocation ID=ResourceLocation.parse("trnightmare:brilliant_flame");
    private static final double MP=1350000D,RAW_RANGE=48D,RANGE=18D;
    private static final float R=7F,BONUS=200F;
    private static final int CHANT=3,CD=20,BURN=100;
    private static final class Pin {static final boolean OK=VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()
        &&OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11);}
    private static final class Denied extends RuntimeException {Denied(){super(null,null,false,false);}}
    public interface Hook {}
    public interface Flame {
        ServerLevel level();LivingEntity caster();ManasSkillInstance instance();DamageSource source();float damage();Vec3 impact();boolean burst();long lands();
    }
    private static final class Cast {
        final GoblinEntity a;final OrcDisasterEntity t;final ManasSkillInstance i;final ServerLevel w;final int key;final long born;
        TickingSkill held;int age=-1,oldCasterTimer;
        Flame row;DamageSource raw;
        long castAt,burnAt;float before,selfRaw;Vec3 impact,start;
        boolean entered,paid,selfReset,selfHurt,accepted,launched,revoked,detonated,burn,observed;
        Cast(GoblinEntity a,OrcDisasterEntity t,ManasSkillInstance i,int k){this.a=a;this.t=t;this.i=i;key=k;w=(ServerLevel)a.level();born=w.getGameTime();}
    }
    private static final class Burst {
        final Cast f;boolean scan,reset,hit,accepted;int oldTimer;
        Burst(Cast f){this.f=f;}
    }
    private static final Map<Mob,Cast> CASTS=new IdentityHashMap<>(),BURNS=new IdentityHashMap<>();
    private static final Map<Flame,Cast> ROWS=new IdentityHashMap<>();
    private static final ThreadLocal<Cast> NATIVE=new ThreadLocal<>();
    private static final ThreadLocal<Burst> BURST=new ThreadLocal<>();
    static ScopedBrilliantFlame adapter(ManasSkillInstance i){
        return Settings.enabled&&Settings.verifiedDefaults&&Settings.nightmaresMagic&&Settings.experimentalBrilliantFlame
            &&!Settings.legacyNativeAdapters&&Pin.OK&&i!=null&&ID.equals(i.getSkillId())&&i.getModes()==1
            &&i.getSkill() instanceof BrilliantFlameMagic&&i.getSkill() instanceof Hook&&i.getSkill().getClass().getName().equals(TYPE)?INPUT:null;
    }
    private static boolean config(){
        var r=ConfigRegistry.getConfig(NightmareFireMagicConfig.class);var c=r==null?null:r.BrilliantFlame;
        return c!=null&&c.castTime==CHANT&&c.magiculeCost==MP&&c.healthShare==.5D&&c.bonusDamage==BONUS&&c.spellRadius==RAW_RANGE
            &&c.burstRadius==R&&c.fireballRadius==3F&&c.fireballKnockback==3D&&c.cooldown==CD;
    }
    private static boolean exact(ServerLevel w,LivingEntity e){
        return e.isAlive()&&!e.isRemoved()&&e.level()==w&&w.getEntity(e.getUUID())==e&&w.getEntity(e.getId())==e;
    }
    private static boolean finite(Vec3 v){return v!=null&&Double.isFinite(v.x)&&Double.isFinite(v.y)&&Double.isFinite(v.z);}
    private static boolean same(Vec3 a,Vec3 b){return finite(a)&&finite(b)&&a.distanceToSqr(b)<1e-10;}
    private static boolean loaded(ServerLevel w,AABB b){
        return b.minY>=w.getMinBuildHeight()&&b.maxY<w.getMaxBuildHeight()&&w.getWorldBorder().isWithinBounds(b)
            &&w.hasChunksAt(BlockPos.containing(b.minX,b.minY,b.minZ),BlockPos.containing(b.maxX,b.maxY,b.maxZ));
    }
    private static boolean quiet(Cast f){
        return !f.w.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)&&!TrueDragonGrief.allowed(f.w);
    }
    private static boolean pair(Cast f){
        var a=f.a;var t=f.t;var w=f.w;var b=SkillAPI.getSkillsFrom(a);
        return !f.revoked&&adapter(f.i)!=null&&config()&&w.getServer().isSameThread()&&quiet(f)&&a.getClass()==GoblinEntity.class
            &&a.getType()==io.github.manasmods.tensura.registry.entity.MonsterEntityTypes.GOBLIN.get()
            &&t.getClass()==OrcDisasterEntity.class&&t.getType()==io.github.manasmods.tensura.registry.entity.MonsterEntityTypes.ORC_DISASTER.get()&&t.getMaxHealth()==700F&&exact(w,a)&&exact(w,t)&&a.getTarget()==t&&t.getTarget()==a
            &&a.canAttack(t)&&t.canAttack(a)&&!a.isAlliedTo(t)&&!t.isAlliedTo(a)&&!a.isNoAi()&&!a.isBaby()&&!t.isNoAi()&&!t.isBaby()
            &&!a.isPassenger()&&!t.isPassenger()&&!a.isVehicle()&&!t.isVehicle()&&!a.isInLiquid()&&!t.isInLiquid()
            &&!a.isSleeping()&&!a.isShiftKeyDown()&&!a.isUsingItem()&&!a.isInvulnerable()&&!t.isInvulnerable()&&!a.fireImmune()&&!t.fireImmune()
            &&!a.hasEffect(MobEffects.FIRE_RESISTANCE)&&!t.hasEffect(MobEffects.FIRE_RESISTANCE)&&!a.isOnFire()
            &&t.getAttributeValue(Attributes.BURNING_TIME)==1D
            &&Combat.eligibleBaseDelayedAttack(a,t)&&Combat.ordinaryMovementMob(a)&&!StockCastOwnership.blocksAci(a)
            &&NativeOwnership.confirmedUnowned(a)&&NativeOwnership.confirmedUnowned(t)&&NativeOwnership.singleOwnerLane(a,t,null)
            &&!NativeOrigins.changing(a)&&!NativeOrigins.changing(t)&&!SerpentLance.summoned(a)&&!SerpentLance.summoned(t)
            &&w.players().stream().noneMatch(p->p.distanceToSqr(a)<4096D||p.distanceToSqr(t)<4096D)&&a.distanceToSqr(t)<=RANGE*RANGE
            &&b!=null&&b.getSkill(ID).orElse(null)==f.i&&!f.i.isTemporarySkill()&&!f.i.isSubInstance()&&!f.i.shouldRemove()
            &&!f.i.isToggled()&&f.i.canInteractSkill(a)&&ScopedNuclearProtection.clear(t)&&ScopedNuclearProtection.clear(a);
    }
    private static boolean funds(Cast f){
        var x=TensuraStorages.getExistenceFrom(f.a);var cap=EnergyHelper.getMaxMagicule(f.a);
        return f.i.getSkill() instanceof BrilliantFlameMagic m&&x!=null&&!f.a.hasInfiniteMaterials()&&Double.isFinite(cap)&&cap>0D
            &&Double.isFinite(x.getMagicule())&&Double.isFinite(x.getAura())&&x.getMagicule()>=MP+Math.max(1D,cap*.1D)
            &&!f.i.onCoolDown(0)&&f.i.canActivateSkill(f.a,0)&&!m.isCastingBlocked(f.i,f.a)&&m.getCastingTime(f.i,f.a)==CHANT
            &&m.getMagiculeCost(f.a,f.i,0)==MP&&m.getAuraCost(f.a,f.i,0)==0D;
    }
    private static boolean slot(Cast f){
        var b=TensuraStorages.getAbilityFrom(f.a);return b!=null&&b.isAbilityInActivePreset(f.key,f.i.getSkill(),0);
    }
    private static boolean vacant(Cast f){
        return ROWS.size()<16&&BURNS.size()<16&&f.a.getAbsorptionAmount()==0F&&f.a.getHealth()>8F&&f.a.getHealth()<=400F
            &&f.a.getArmorValue()==0&&f.t.getHealth()>f.a.getHealth()*.5F+BONUS+8F&&ScopedFlameBurn.vacant(f.t)
            &&!BURNS.containsKey(f.a)&&ScopedBrilliantFlameAccess.aci$flames().stream().noneMatch(x->x instanceof Flame q&&q.caster()==f.a);
    }
    private static AABB volume(Vec3 p){return new AABB(p,p).inflate(R);}
    private static boolean within(LivingEntity e,Vec3 p){return volume(p).intersects(e.getBoundingBox())&&e.distanceToSqr(p)<=R*R+e.getBbWidth();}
    private static boolean room(Cast f,Vec3 point){
        if(!finite(point)||!loaded(f.w,volume(point).inflate(.3D))||within(f.a,point)||!within(f.t,point))return false;
        return f.w.getEntitiesOfClass(LivingEntity.class,volume(point),e->e.isAlive()&&e!=f.a&&e!=f.t).isEmpty();
    }
    private static LivingEntity selected(Cast f){
        var target=ObjectSelectionHelper.getTargetingEntity(LivingEntity.class,f.a,RAW_RANGE,1.5D,true,true,true);
        return target==null&&f.a.getTarget()==f.t&&f.t.distanceTo(f.a)<=RAW_RANGE?f.t:target;
    }
    private static boolean aim(Cast f,boolean turn){
        if(!pair(f)||!vacant(f)||!f.a.hasLineOfSight(f.t)||f.a.distanceToSqr(f.t)<64D)return false;
        if(turn){f.a.lookAt(Anchor.EYES,f.t.getBoundingBox().getCenter());f.a.setYHeadRot(f.a.getYRot());}
        var e=f.a.getEyePosition();var d=f.a.getLookAngle();var p=f.t.getBoundingBox().getCenter();
        return loaded(f.w,new AABB(e,e.add(d.scale(RAW_RANGE))).inflate(1.7D))&&selected(f)==f.t&&room(f,p);
    }
    private static Cast draft(Mob a,LivingEntity t,ManasSkillInstance i,int k){
        if(!(a instanceof GoblinEntity g)||!(t instanceof OrcDisasterEntity z)||!(a.level() instanceof ServerLevel))return null;
        var f=CASTS.get(a);return f==null?new Cast(g,z,i,k):f.i==i&&f.t==t?f:null;
    }
    static boolean candidate(Mob a,ManasSkillInstance i){var f=draft(a,a.getTarget(),i,-1);return f!=null&&pair(f)&&funds(f)&&vacant(f)&&f.a.distanceToSqr(f.t)>=64D;}
    static boolean aim(Mob a,LivingEntity t,ManasSkillInstance i){var f=draft(a,t,i,-1);return f!=null&&aim(f,true);}
    public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    public int mode(){return 0;}
    public int castTicks(Mob a,ManasSkillInstance i){return CHANT;}
    public double range(Mob a,ManasSkillInstance i){return RANGE;}
    public double priority(){return 77D;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return t==a.getTarget()&&candidate(a,i);}
    private static boolean held(Cast f,TickingSkill h,int age){
        var b=SkillAPI.getSkillsFrom(f.a);
        return h!=null&&f.held==h&&h.getDuration()==age&&b!=null&&b.getHeldSkills().size()==1&&b.getHeldSkills().getFirst()==h&&h.matches(f.i.getSkill(),0,f.key);
    }
    static boolean press(Mob a,LivingEntity t,ManasSkillInstance i,int k,BooleanSupplier stock){
        var f=draft(a,t,i,k);var b=SkillAPI.getSkillsFrom(a);
        if(f==null||b==null||!b.getHeldSkills().isEmpty()||CASTS.size()>=16||CASTS.containsKey(a)||!funds(f)||!aim(f,true)||!slot(f)
            ||!stock.getAsBoolean()||b.getHeldSkills().size()!=1)return false;
        f.held=b.getHeldSkills().getFirst();if(!held(f,f.held,0))return false;
        CASTS.put(a,f);return true;
    }
    static boolean held(Mob a,LivingEntity t,ManasSkillInstance i,TickingSkill h,int k,BooleanSupplier stock){
        var f=CASTS.get(a);int age=h.getDuration();
        if(f==null||f.i!=i||f.t!=t||f.key!=k||age!=f.age+1||age>CHANT||!held(f,h,age)
            ||f.w.getGameTime()-f.born>CHANT+2||!slot(f)||!funds(f)||!aim(f,true)||NATIVE.get()!=null)return false;
        f.age=age;NATIVE.set(f);
        try{
            boolean keep=stock.getAsBoolean();
            if(age<CHANT)return keep&&pair(f)&&slot(f);
            f.accepted=!keep&&f.entered&&f.paid&&f.launched&&f.selfHurt&&f.row!=null&&ROWS.get(f.row)==f&&i.getCoolDown(0)==CD&&pair(f);
            return false;
        }catch(Denied no){return false;}
        finally{NATIVE.remove();if(age==CHANT&&!f.accepted)f.revoked=true;}
    }
    static void finish(Mob a,ManasSkillInstance i){var f=CASTS.get(a);if(f!=null&&f.i==i){CASTS.remove(a,f);if(!f.accepted)f.revoked=true;}}
    public static boolean body(ManasSkillInstance i,LivingEntity a,int age,int m,BooleanSupplier stock){
        var f=NATIVE.get();
        if(f==null||f.a!=a||f.i!=i){
            if(a instanceof Mob u){var owned=CASTS.get(u);if(owned!=null&&owned.i==i)return false;}
            return stock.getAsBoolean();
        }
        if(f.age!=age||m!=0||!slot(f)||!pair(f))return false;
        f.entered=true;return stock.getAsBoolean();
    }
    public static boolean pay(LivingEntity a,ManasSkillInstance i,int m,BooleanSupplier stock){
        var f=NATIVE.get();if(f==null||f.a!=a||f.i!=i)return stock.getAsBoolean();
        if(!f.entered||f.age!=CHANT||f.paid||m!=0||!slot(f)||!aim(f,false)||!funds(f))return true;
        var e=TensuraStorages.getExistenceFrom(a);double mp=e.getMagicule(),ap=e.getAura();
        if(stock.getAsBoolean())return true;
        f.paid=e==TensuraStorages.getExistenceFrom(a)&&Math.abs(mp-e.getMagicule()-MP)<1e-7&&e.getAura()==ap;
        return !f.paid||!aim(f,false);
    }
    public static void cast(ServerLevel w,LivingEntity a,ManasSkillInstance i,int m,boolean sneak,Runnable stock){
        var f=NATIVE.get();if(f==null||f.a!=a||f.i!=i){stock.run();return;}
        if(w!=f.w||m!=0||sneak||!f.paid||f.launched||!slot(f)||!aim(f,false))throw new Denied();
        f.castAt=w.getGameTime();f.before=a.getHealth();f.selfRaw=f.before*.5F;
        f.start=a.getEyePosition().add(a.getLookAngle()).add(0D,-.4D,0D);f.impact=f.t.getBoundingBox().getCenter();
        stock.run();f.launched=f.row!=null&&f.selfHurt;
    }
    private static boolean source(Cast f,DamageSource d){
        return d!=null&&d.getEntity()==f.a&&d.getDirectEntity()==f.a&&d.is(TensuraDamageTypes.FIRE_ELEMENTAL)
            &&d instanceof TensuraDamageSource t&&t.tensura$getAbilityMode()==0&&t.tensura$getAbilityInstance()==f.i
            &&t.tensura$getMagiculeCost()==MP&&t.tensura$getAuraCost()==0D;
    }
    private static boolean self(Cast f){return f.paid&&f.castAt==f.w.getGameTime()&&pair(f)&&slot(f)&&room(f,f.impact);}
    public static boolean selfReset(LivingEntity a,int value){
        var f=NATIVE.get();if(f==null||f.a!=a)return true;
        if(value!=0||f.selfReset||!self(f)||a.getHealth()!=f.before)return false;
        f.oldCasterTimer=a.invulnerableTime;f.selfReset=true;return true;
    }
    public static boolean selfHurt(LivingEntity a,DamageSource d,float raw,BooleanSupplier stock){
        var f=NATIVE.get();if(f==null||f.a!=a)return stock.getAsBoolean();
        if(!f.selfReset||f.raw!=null||raw!=f.selfRaw||a.getHealth()!=f.before||!self(f)||!source(f,d))throw new Denied();
        f.raw=d;
        try{
            f.selfHurt=ScopedNativePegasusContactFrame.externalNonlethal(f.a,d,f.a,raw,()->self(f)&&source(f,d),stock)
                &&a.getHealth()<f.before&&a.getHealth()>0F;
            if(!f.selfHurt)throw new Denied();return true;
        }finally{if(!f.selfHurt&&exact(f.w,a)&&a.invulnerableTime==0)a.invulnerableTime=f.oldCasterTimer;}
    }
    public static boolean enqueue(List<?> list,Object row,BooleanSupplier stock){
        var f=NATIVE.get();if(f==null)return stock.getAsBoolean();
        if(!f.selfHurt||!self(f)||f.row!=null||list!=ScopedBrilliantFlameAccess.aci$flames()||!(row instanceof Flame r)
            ||r.level()!=f.w||r.caster()!=f.a||r.instance()!=f.i||r.source()!=f.raw||r.damage()!=f.selfRaw+BONUS
            ||!r.burst()||!same(r.impact(),f.impact)||r.lands()!=f.castAt+Mth.clamp(Mth.ceil(f.start.distanceTo(f.impact)/1.4D),4,50)
            ||selected(f)!=f.t||!source(f,r.source()))throw new Denied();
        if(!stock.getAsBoolean()||list.stream().noneMatch(x->x==r))throw new Denied();
        f.row=r;ROWS.put(r,f);return true;
    }
    private static boolean burst(Cast f){
        return f.accepted&&f.row!=null&&ROWS.get(f.row)==f&&pair(f)&&source(f,f.raw)&&room(f,f.impact)
            &&f.w.getGameTime()==f.row.lands()&&f.t.getHealth()>f.row.damage()+6F&&ScopedFlameBurn.vacant(f.t);
    }
    private static boolean effect(Cast f){
        return f.accepted&&f.row!=null&&ROWS.get(f.row)==f&&pair(f)&&source(f,f.raw)&&room(f,f.impact)
            &&f.w.getGameTime()==f.row.lands();
    }
    public static void detonate(Object row,Runnable stock){
        var f=row instanceof Flame r?ROWS.get(r):null;
        if(f==null){stock.run();return;}
        if(!burst(f)||BURST.get()!=null){ROWS.remove(f.row,f);return;}
        var b=new Burst(f);BURST.set(b);
        try{stock.run();f.detonated=b.scan&&b.reset&&b.hit&&b.accepted&&f.burn;if(f.detonated&&!f.observed){f.observed=true;Combat.directOutcome(f.a,f.t,ID,true);}}
        catch(Denied no){f.revoked=true;}
        finally{BURST.remove();ROWS.remove(f.row,f);}
    }
    public static <T extends LivingEntity> List<T> roster(ServerLevel w,Class<T> type,AABB b,Supplier<List<T>> stock){
        var s=BURST.get();if(s==null)return stock.get();var f=s.f;
        if(s.scan||!burst(f)||w!=f.w||(Class<?>)type!=LivingEntity.class||!b.equals(volume(f.impact)))throw new Denied();
        var r=stock.get();if(r.size()!=1||r.getFirst()!=f.t)throw new Denied();s.scan=true;return r;
    }
    public static boolean targetReset(LivingEntity t,int n){
        var s=BURST.get();if(s==null)return true;
        if(!s.scan||s.reset||t!=s.f.t||n!=0||!effect(s.f))return false;
        s.reset=true;s.oldTimer=t.invulnerableTime;return true;
    }
    public static boolean targetHurt(LivingEntity t,DamageSource d,float power,BooleanSupplier stock){
        var s=BURST.get();if(s==null||s.f.raw!=d)return stock.getAsBoolean();var f=s.f;
        if(!s.reset||s.hit||t!=f.t||!effect(f)||power!=f.row.damage()||t.getHealth()<=power)return false;
        s.hit=true;
        try{s.accepted=ScopedNativePegasusContactFrame.externalNonlethal(t,d,f.a,power,()->effect(f)&&source(f,d),stock);return s.accepted;}
        finally{if(!s.accepted&&exact(f.w,t)&&t.invulnerableTime==0)t.invulnerableTime=s.oldTimer;}
    }
    public static void ignite(LivingEntity t,float seconds,Runnable stock){
        var s=BURST.get();if(s==null){stock.run();return;}var f=s.f;
        if(!s.hit||!s.accepted||t!=f.t||seconds!=5F||!effect(f)||t.getAttributeValue(Attributes.BURNING_TIME)!=1D||!ScopedFlameBurn.vacant(t))return;
        f.burnAt=f.w.getGameTime();BURNS.put(f.a,f);
        ScopedFlameBurn.nativeIgnition(f,t,BURN,()->burnLive(f),stock);
        f.burn=t.getRemainingFireTicks()==BURN&&BURNS.get(f.a)==f;
        if(!f.burn)BURNS.remove(f.a,f);
    }
    private static boolean burnLive(Cast f){
        return BURNS.get(f.a)==f&&f.row!=null&&f.accepted&&!f.revoked&&quiet(f)&&pair(f)
            &&f.w.getGameTime()>=f.burnAt&&f.w.getGameTime()-f.burnAt<BURN;
    }
    static boolean ownBurn(Object key,Entity target){return key instanceof Cast f&&target==f.t&&f.t.getClass()==OrcDisasterEntity.class&&burnLive(f);}
    public static boolean blocked(DamageSource d){
        var s=BURST.get();if(s!=null&&s.f.raw==d)return !effect(s.f);
        var f=NATIVE.get();return f!=null&&f.raw==d&&!self(f);
    }
    static void serverTick(MinecraftServer server){
        for(var f:List.copyOf(ROWS.values()))if(f.w.getServer()==server&&f.w.getGameTime()>f.row.lands()+1){
            ScopedBrilliantFlameAccess.aci$flames().removeIf(q->q==f.row);ROWS.remove(f.row,f);
        }
        for(var f:List.copyOf(BURNS.values()))if(f.w.getServer()==server&&!burnLive(f)){BURNS.remove(f.a,f);ScopedFlameBurn.revokeByBody(f);}
    }
    static void leave(EntityLeaveLevelEvent e){
        if(!(e.getEntity().level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        invalidate(e.getEntity(),null,true);
    }
    static void target(LivingChangeTargetEvent e){
        if(e.isCanceled()||!(e.getEntity().level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        invalidate(e.getEntity(),e.getNewAboutToBeSetTarget(),false);
    }
    private static void invalidate(Entity who,Entity newTarget,boolean leaving){
        for(var f:CASTS.values())if(who==f.a&&(leaving||newTarget!=f.t)||who==f.t&&(leaving||newTarget!=f.a))f.revoked=true;
        for(var f:ROWS.values())if(who==f.a&&(leaving||newTarget!=f.t)||who==f.t&&(leaving||newTarget!=f.a))f.revoked=true;
        for(var f:BURNS.values())if(who==f.a&&(leaving||newTarget!=f.t)||who==f.t&&(leaving||newTarget!=f.a))f.revoked=true;
    }
    static void stop(ServerStoppedEvent e){
        var server=e.getServer();
        CASTS.values().removeIf(f->f.w.getServer()==server);BURNS.values().removeIf(f->f.w.getServer()==server);
        for(var f:List.copyOf(ROWS.values()))if(f.w.getServer()==server){ScopedBrilliantFlameAccess.aci$flames().removeIf(q->q==f.row);ROWS.remove(f.row,f);}
    }
}
