package dev.tensura.aci;

import com.github.hvnbael.trnightmare.ability.magic.blood.BloodRite;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmareBloodRiteConfig;
import com.github.hvnbael.trnightmare.registry.NightmareMobEffects;
import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.ability.magic.Magic;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.damage.TensuraDamageTypes;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.EnergyHelper;
import java.lang.reflect.Method;
import java.util.*;
import java.util.function.*;
import dev.tensura.aci.mixin.ScopedNativePegasusContactFrame;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;

/** Crimson Thorns' paid native single living target cast. Source-only exact .250 lab projection. */
public enum ScopedCrimsonThorns implements AciApi.Adapter {
    INPUT;
    private static final ResourceLocation ID=ResourceLocation.parse("trnightmare:crimson_thorns");
    private static final String TYPE="com.github.hvnbael.trnightmare.ability.magic.blood.CrimsonThornsMagic";
    private static final int HOLD=10,MP=8000,HP=4,COOLDOWN=10;
    private static final float DAMAGE=72.5f;
    private static final double RAY=24, AI_RANGE=12;
    private static final class Profile{
        static final boolean EXACT=OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11);
        static final Method PACT=resolve();
        private static Method resolve(){
            if(!EXACT)return null;
            try{
                var m=BloodRite.class.getDeclaredMethod("pactOf",LivingEntity.class);
                return m.getReturnType().getName().equals(BloodRite.class.getName()+"$Pact")&&m.trySetAccessible()?m:null;
            }catch(ReflectiveOperationException|RuntimeException|LinkageError e){return null;}
        }
    }
    static ScopedCrimsonThorns adapter(ManasSkillInstance i){
        return i!=null&&Settings.enabled&&Settings.verifiedDefaults&&Settings.nightmaresMagic&&Settings.scopedCrimsonThorns
            &&!Settings.legacyNativeAdapters&&Profile.EXACT&&Profile.PACT!=null&&StockCastOwnership.pinnedPair()
            &&ID.equals(i.getSkillId())&&i.getModes()==1&&i.getSkill() instanceof Magic m&&TYPE.equals(m.getClass().getName())?INPUT:null;
    }
    private static boolean exact(Mob a,ManasSkillInstance i){
        try{
            var c=ConfigRegistry.getConfig(NightmareBloodRiteConfig.class);var q=c.CrimsonThorns;var m=(Magic)i.getSkill();
            return !c.General.selfDamageCanKill&&c.General.masteredDamageMultiplier==1.25f&&q.castTicks==HOLD
                &&q.magiculeCost==MP&&q.healthCost==HP&&q.cooldown==COOLDOWN&&q.range==RAY&&q.damage==DAMAGE
                &&q.bonusPerBleedLevel==.25f&&q.bleedingFlatBonus==29f&&q.consumeBleeding
                &&m.getDefaultCastTime()==HOLD&&m.getCastingTime(i,a)==HOLD&&m.getMagiculeCost(a,i,0)==MP&&m.getAuraCost(a,i,0)==0;
        }catch(RuntimeException|LinkageError unavailable){return false;}
    }
    static boolean unbound(LivingEntity a,boolean ours){
        try{return (!BloodRite.crowned(a)||ours)&&!BloodRite.puppeted(a)&&Profile.PACT.invoke(null,a)==null;}
        catch(ReflectiveOperationException|RuntimeException|LinkageError e){return false;}
    }
    private static boolean worlds(ServerLevel w,AABB box){
        return w.getWorldBorder().isWithinBounds(box)&&w.hasChunksAt(BlockPos.containing(box.minX,box.minY,box.minZ),
            BlockPos.containing(box.maxX,box.maxY,box.maxZ));
    }
    private static boolean pair(Mob a,LivingEntity target,ManasSkillInstance i){
        return pair(a,target,i,false);
    }
    private static boolean pair(Mob a,LivingEntity target,ManasSkillInstance i,boolean preview){
        boolean ours=ScopedHaemalCrown.follows(a,target,i)||ScopedHaemalCrown.paidFollows(a,target,i);
        if(adapter(i)!=INPUT||((preview||ours)?!ScopedHaemalCrown.actorShape(a):a.getClass()!=GoblinEntity.class)||!(target instanceof Mob t)
            ||target.getClass()!=((preview||ours)?net.minecraft.world.entity.monster.Ravager.class:Zombie.class)
            ||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()||t.level()!=w
            ||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t||a.getTarget()!=t||t.getTarget()!=a
            ||a.isRemoved()||t.isRemoved()||!a.isAlive()||!t.isAlive()||a.isBaby()||t.isBaby()||a.isNoAi()||t.isNoAi()
            ||a.isSleeping()||a.isUsingItem()||a.isShiftKeyDown()||a.isPassenger()||a.isVehicle()||t.isPassenger()||t.isVehicle()
            ||a.isInvulnerable()||t.isInvulnerable()||!t.isPickable()||!a.canAttack(t)||!t.canAttack(a)||!BloodRite.enemy(a,t)
            ||!Combat.eligibleBaseDelayedAttack(a,t)||!Combat.ordinaryMovementMob(a)||StockCastOwnership.blocksAci(a)
            ||NativeOrigins.changing(a)||NativeOrigins.changing(t)||SerpentLance.summoned(a)||SerpentLance.summoned(t)
            ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)||!NativeOwnership.singleOwnerLane(a,t,null)
            ||w.getNearestPlayer(a,64)!=null||w.getNearestPlayer(t,64)!=null||!a.hasLineOfSight(t)||a.distanceToSqr(t)>AI_RANGE*AI_RANGE
            ||!worlds(w,new AABB(a.position(),t.position()).inflate(2))||!unbound(a,ours)||!unbound(t,false)
            ||!NightmareMobEffects.BLEEDING.isBound()||t.hasEffect(NightmareMobEffects.BLEEDING)
            ||i.isTemporarySkill()||i.isSubInstance()||i.shouldRemove()||i.isToggled()||i.getMastery()<0||i.isMastered(a)
            ||!i.canInteractSkill(a)||!exact(a,i))return false;
        var storage=SkillAPI.getSkillsFrom(a);return storage!=null&&storage.getSkill(ID).orElse(null)==i;
    }
    static ManasSkillInstance crownFollowup(Mob a,LivingEntity t,boolean preview){
        var s=SkillAPI.getSkillsFrom(a);
        var i=s==null?null:s.getSkill(ID).orElse(null);
        if(i==null||!pair(a,t,i,preview)||i.onCoolDown(0)||!i.canActivateSkill(a,0)
            ||a.level().getGameTime()<NEXT.getOrDefault(a,0L))return null;
        var slot=NativeSlot.choose(a,i,0,true);
        return slot!=null&&slot.temporary()&&slot.original().getSkill()==null?i:null;
    }
    @Override public double estimatedMagiculeCost(Mob a,LivingEntity t,ManasSkillInstance i,double declared){
        return ScopedHaemalCrown.healthQuote(a,t,i)?0D:declared;
    }
    private static boolean funds(Mob a,LivingEntity t,ManasSkillInstance i){ 
        if(ScopedHaemalCrown.follows(a,t,i))return ScopedHaemalCrown.healthQuote(a,t,i);
        var x=TensuraStorages.getExistenceFrom(a);double max=EnergyHelper.getMaxMagicule(a);
        return x!=null&&Double.isFinite(max)&&max>0&&Double.isFinite(x.getMagicule())&&Double.isFinite(x.getAura())
            &&x.getMagicule()>=MP+Math.max(1,.1*max)&&a.getAttributeValue(TensuraAttributes.MAGIC_COST_MULTIPLIER)==1
            &&a.getAbsorptionAmount()==0&&a.getHealth()>=Math.max(2*HP+2,a.getMaxHealth()*.4)&&BloodRite.canSpill(a,HP);
    }
    private static final Map<Mob,Long> NEXT=new WeakHashMap<>();
    private static boolean selected(Mob a,LivingEntity t){
        if(!(a.level() instanceof ServerLevel w))return false;
        var eye=a.getEyePosition();var end=eye.add(a.getLookAngle().scale(RAY));
        return worlds(w,new AABB(eye,end).inflate(2))&&BloodRite.looked(a,RAY,true)==t;
    }
    static boolean aim(Mob a,LivingEntity t,ManasSkillInstance i){
        if(!INPUT.eligible(a,t,i))return false;
        a.lookAt(Anchor.EYES,t.getBoundingBox().getCenter());a.setYHeadRot(a.getYRot());
        return selected(a,t);
    }
    public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    public double priority(){return 65;}
    public int mode(){return 0;}
    public int castTicks(Mob a,ManasSkillInstance i){return HOLD;}
    public double range(Mob a,ManasSkillInstance i){return AI_RANGE;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){
        return pair(a,t,i)&&!i.onCoolDown(0)&&i.canActivateSkill(a,0)&&funds(a,t,i)
            &&a.level().getGameTime()>=NEXT.getOrDefault(a,0L);
    }
    private static final class Frame{
        final Mob actor;final LivingEntity foe;final ManasSkillInstance skill;final ServerLevel world;final int slot;
        boolean entered,attempted,paid,hpScope,iframe,hpAttempted,hpPaid,strike,splitCalled,revoked;
        boolean crownPositive;int parts;
        final boolean crowned;
        final Set<DamageSource> seen=Collections.newSetFromMap(new IdentityHashMap<>());
        int oldInv;DamageSource source;
        Frame(Mob a,LivingEntity f,ManasSkillInstance i,int s){
            actor=a;foe=f;skill=i;world=(ServerLevel)a.level();slot=s;crowned=ScopedHaemalCrown.follows(a,f,i);
        }
    }
    private record Pair(Frame f,Entity t,DamageSource one,DamageSource two){}
    private static final ThreadLocal<Frame> LIVE=new ThreadLocal<>();
    private static final ThreadLocal<Pair> SPLIT=new ThreadLocal<>();
    private static final class Declined extends RuntimeException{Declined(){super(null,null,false,false);}}
    private static boolean commit(Frame f,boolean bill){
        if(f.revoked||f.actor.level()!=f.world||!pair(f.actor,f.foe,f.skill))return false;
        var slots=TensuraStorages.getAbilityFrom(f.actor);
        return slots!=null&&slots.isAbilityInActivePreset(f.slot,f.skill.getSkill(),0)
            &&(!bill||!f.skill.onCoolDown(0)&&f.skill.canActivateSkill(f.actor,0)&&funds(f.actor,f.foe,f.skill)&&selected(f.actor,f.foe));
    }
    static boolean release(Mob a,LivingEntity t,ManasSkillInstance i,int slot,Runnable stock){
        if(LIVE.get()!=null||!aim(a,t,i))return false;var f=new Frame(a,t,i,slot);
        if(!commit(f,true))return false;
        LIVE.set(f);
        try{
            stock.run();return f.paid&&f.hpPaid&&f.strike&&f.splitCalled&&i.onCoolDown(0)&&(!f.crowned||f.crownPositive);
        }catch(Declined expected){return false;}
        finally{LIVE.remove();if(f.attempted&&!i.onCoolDown(0))NEXT.put(a,f.world.getGameTime()+20L*COOLDOWN);}
    }
    public static boolean enter(LivingEntity a,ManasSkillInstance i,int held,int slot,int mode){
        var f=LIVE.get();if(f==null||f.actor!=a)return true;
        if(f.entered||f.skill!=i||held<HOLD||held>HOLD+2||f.slot!=slot||mode!=0||!commit(f,true))return false;
        f.entered=true;return true;
    }
    public static boolean debit(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier stock){
        var f=LIVE.get();if(f==null||f.actor!=a)return stock.getAsBoolean();
        if(!f.entered||f.attempted||f.skill!=i||mode!=0||!commit(f,true))return true;
        if(f.crowned){
            f.attempted=true;f.paid=!ScopedHaemalCrown.payFollowup(f.actor,f.foe,i,stock);
            return !f.paid;
        }
        var x=TensuraStorages.getExistenceFrom(a);double before=x.getMagicule(),aura=x.getAura();float health=a.getHealth();
        f.attempted=true;f.paid=!stock.getAsBoolean()&&TensuraStorages.getExistenceFrom(a)==x
            &&Math.abs(before-x.getMagicule()-MP)<=1e-5&&x.getAura()==aura&&a.getHealth()==health;
        return !f.paid;
    }
    public static void spill(LivingEntity a,float hp,Runnable stock){
        var f=LIVE.get();if(f==null||f.actor!=a){stock.run();return;}
        if(!f.paid||f.hpScope||f.hpAttempted||hp!=HP||a.getAbsorptionAmount()!=0||a.getHealth()<=2*hp
            ||!BloodRite.canSpill(a,hp)||!commit(f,false)||!selected(f.actor,f.foe))throw new Declined();
        f.hpScope=true;float before=a.getHealth();
        try{
            stock.run();
            if(!f.hpPaid||!f.iframe||!f.hpAttempted||!commit(f,false)||!selected(f.actor,f.foe))throw new Declined();
        }finally{
            if(f.iframe&&!f.hpPaid&&a.getHealth()==before&&a.invulnerableTime==0)a.invulnerableTime=f.oldInv;
            f.hpScope=false;
        }
    }
    public static void reset(LivingEntity a,int v,Runnable stock){
        var f=LIVE.get();if(f==null||f.actor!=a){stock.run();return;}
        if(!f.hpScope||f.iframe||v!=0||!commit(f,false)||!selected(f.actor,f.foe))throw new Declined();
        f.oldInv=a.invulnerableTime;f.iframe=true;stock.run();
    }
    public static boolean selfHurt(LivingEntity a,DamageSource source,float n,BooleanSupplier stock){
        var f=LIVE.get();if(f==null||f.actor!=a)return stock.getAsBoolean();
        if(!f.hpScope||!f.iframe||f.hpAttempted||n!=HP||source==null||!source.is(TensuraDamageTypes.BLOOD_DRAIN)
            ||source.getEntity()!=null||source.getDirectEntity()!=null||a.getAbsorptionAmount()!=0||!commit(f,false))throw new Declined();
        f.hpAttempted=true;float before=a.getHealth();
        boolean accepted=f.crowned?ScopedHaemalCrown.secondDebit(a,source,n,()->f.hpScope&&commit(f,false),stock):stock.getAsBoolean();
        f.hpPaid=accepted&&a.isAlive()&&before-a.getHealth()==HP;
        return f.hpPaid;
    }
    private static boolean source(Frame f,DamageSource s){
        return s!=null&&s.getEntity()==f.actor&&s instanceof TensuraDamageSource ts
            &&ts.tensura$getAbilityInstance()==f.skill&&ts.tensura$getAbilityMode()==0;
    }
    public static float strike(ServerLevel w,LivingEntity a,LivingEntity t,DamageSource s,float n,Supplier<Float> stock){
        var f=LIVE.get();if(f==null||f.actor!=a)return stock.get();
        if(f.strike||!f.hpPaid||!f.paid||f.hpScope||w!=f.world||t!=f.foe||n!=DAMAGE
            ||!source(f,s)||!s.is(TensuraDamageTypes.BLOOD_RAY)||!commit(f,false)||!selected(f.actor,f.foe))throw new Declined();
        f.strike=true;f.source=s;return stock.get();
    }
    public static boolean noConsume(LivingEntity a){
        var f=LIVE.get();return f==null||f.actor!=a; // Do not consume any Bleeding even if a native callback reintroduced it.
    }
    public static boolean hit(LivingEntity a,LivingEntity t,DamageSource s,float n,boolean reset,BooleanSupplier stock){
        var f=LIVE.get();if(f==null||f.actor!=a)return stock.getAsBoolean();
        if(!f.strike||f.source!=s||t!=f.foe||n!=DAMAGE||!reset||!commit(f,false))throw new Declined();
        return stock.getAsBoolean();
    }
    public static boolean split(Entity t,DamageSource a,DamageSource b,BooleanSupplier stock){
        var f=LIVE.get();if(f==null||!f.strike)return stock.getAsBoolean();
        if(t!=f.foe||!source(f,a)||!source(f,b)){
            // Re-entrant damage by unrelated native actors must continue to use its original path.
            if(!source(f,a)&&!source(f,b))return stock.getAsBoolean();
            return false;
        }
        if(f.splitCalled||SPLIT.get()!=null||a==b
          ||!(a.is(TensuraDamageTypes.BLOOD_RAY)&&b.is(TensuraDamageTypes.MAGIC_GENERIC)
             ||b.is(TensuraDamageTypes.BLOOD_RAY)&&a.is(TensuraDamageTypes.MAGIC_GENERIC))||!commit(f,false))return false;
        f.splitCalled=true;SPLIT.set(new Pair(f,t,a,b));try{return stock.getAsBoolean();}finally{SPLIT.remove();}
    }
    public static boolean splitNext(Entity t,DamageSource a,DamageSource b){
        var p=SPLIT.get();return p==null||p.t!=t||p.one!=a||p.two!=b||commit(p.f,false);
    }
    static boolean crownSplit(Mob a,LivingEntity t,ManasSkillInstance i,DamageSource s){
        var p=SPLIT.get();
        return p!=null&&p.f.crowned&&p.f.actor==a&&p.t==t&&p.f.skill==i&&(p.one==s||p.two==s)
            &&p.f.seen.contains(s)&&s.getDirectEntity()==a&&s.getEntity()==a&&commit(p.f,false);
    }
    public static boolean crownNativePart(Entity t,DamageSource s,float raw,BooleanSupplier original){
        var p=SPLIT.get();
        if(p==null||!p.f.crowned||p.t!=t||p.one!=s&&p.two!=s)return original.getAsBoolean();
        var f=p.f;
        if(!(t instanceof LivingEntity foe)||f.parts>=2||!commit(f,false)||!f.seen.add(s)
            ||s.getDirectEntity()!=f.actor||s.getEntity()!=f.actor||!Float.isFinite(raw)||raw<=0F||raw>72.5F)return false;
        f.parts++;
        float hp=foe.getHealth();
        boolean accepted=ScopedNativePegasusContactFrame.external(foe,s,f.actor,raw,
            ()->crownSplit(f.actor,foe,f.skill,s),original);
        f.crownPositive|=accepted&&foe.getHealth()<hp&&ScopedHaemalCrown.hitReadback(f.actor,foe,f.skill,s);
        return accepted;
    }
    static void target(LivingChangeTargetEvent e){
        var f=LIVE.get();if(f!=null&&!e.isCanceled()&&(e.getEntity()==f.actor&&e.getNewAboutToBeSetTarget()!=f.foe
                ||e.getEntity()==f.foe&&e.getNewAboutToBeSetTarget()!=f.actor))f.revoked=true;
    }
    static void leave(EntityLeaveLevelEvent e){
        var f=LIVE.get();if(f!=null&&(e.getEntity()==f.actor||e.getEntity()==f.foe))f.revoked=true;
    }
}
