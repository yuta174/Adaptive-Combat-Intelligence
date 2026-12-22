package dev.tensura.aci;

import com.github.hvnbael.trnightmare.ability.magic.fire.NapalmBurstMagic;
import com.github.hvnbael.trnightmare.registry.NightmareMobEffects;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.magic.Magic;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.damage.TensuraDamageTypes;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.util.EnergyHelper;
import io.github.manasmods.tensura.util.ObjectSelectionHelper;
import java.util.*;
import java.util.function.*;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Shared native charge cue / paid release / original living contact, currently Nuclear Cannon only. */
public enum ScopedFireChantBeam implements AciApi.Adapter {
    CANNON;
    public static final String TYPE="com.github.hvnbael.trnightmare.ability.magic.fire.NuclearCannonMagic";
    public static final String CHANT="com.github.hvnbael.trnightmare.ability.magic.fire.NapalmBurstMagic";
    private static final ResourceLocation ID=ResourceLocation.parse("trnightmare:nuclear_cannon"),
        NUCLEAR=ResourceLocation.parse("trnightmare:nuclear");
    private static final int CAST=100;
    private static final double PAY=750_000D, NATIVE_RANGE=48D;
    private static final float[] PARTS={150F,350F,300F};
    private static final class Profile {static final boolean MATCH=OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11);}
    public interface SkillHook {}
    public interface ChantHook {}
    private static final class Declined extends RuntimeException {Declined(){super(null,null,false,false);}}
    private static final ThreadLocal<Frame> ACTIVE=new ThreadLocal<>();
    private static final Map<Mob,Frame> CHARGES=new IdentityHashMap<>();
    private static final Map<Mob,Long> NEXT=new WeakHashMap<>();
    private static final Map<Mob,Frame> BURNS=new IdentityHashMap<>();
    private record Line(Vec3 start,Vec3 end,AABB area){}
    private static final class Frame {
        final Mob a,t;final ManasSkillInstance i;final ServerLevel w;final int key;final long born;
        MobEffectInstance cue;Line line;DamageSource current;
        boolean hold,enterHold,chant,release,entered,cleared,attempted,paid,chosen,revoked,hit,ignite;
        boolean actual,reset,worked;
        int clock=-1, component;long burnUntil;
        Frame(Mob a,Mob t,ManasSkillInstance i,int key){
            this.a=a;this.t=t;this.i=i;this.key=key;w=(ServerLevel)a.level();born=w.getGameTime();
        }
    }
    public static ScopedFireChantBeam adapter(ManasSkillInstance i){
        return Settings.enabled&&Settings.verifiedDefaults&&Settings.nightmaresMagic&&Settings.fireChantBeam&&!Settings.legacyNativeAdapters
            &&i!=null&&ID.equals(i.getSkillId())&&i.getSkill() instanceof SkillHook&&TYPE.equals(i.getSkill().getClass().getName())
            &&i.getModes()==1&&Profile.MATCH&&VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()?CANNON:null;
    }
    private static boolean learned(Mob a,ManasSkillInstance i){
        if(adapter(i)==null||i.isTemporarySkill()||i.isSubInstance()||i.shouldRemove()||i.isToggled()||i.getMastery()<0D
            ||!Double.isFinite(i.getMastery())||!(i.getSkill() instanceof Magic g)||g.getCastingTime(i,a)!=CAST
            ||g.getMagiculeCost(a,i,0)!=PAY||g.getAuraCost(a,i,0)!=0D||!i.canInteractSkill(a))return false;
        var b=SkillAPI.getSkillsFrom(a);return b!=null&&b.getSkill(ID).orElse(null)==i;
    }
    private static boolean pair(Mob a,Mob t,ManasSkillInstance i){
        return a.getClass()==GoblinEntity.class&&t.getClass()==Zombie.class&&a.level() instanceof ServerLevel w&&w.getServer().isSameThread()
            &&t.level()==w&&w.getEntity(a.getUUID())==a&&w.getEntity(t.getUUID())==t&&a.isAlive()&&t.isAlive()&&!a.isRemoved()&&!t.isRemoved()
            &&!a.isBaby()&&!t.isBaby()&&!a.isNoAi()&&!t.isNoAi()&&a.getTarget()==t&&t.getTarget()==a
            &&!a.isSleeping()&&!a.isUsingItem()&&!a.isShiftKeyDown()&&!a.isPassenger()&&!a.isVehicle()&&!t.isPassenger()&&!t.isVehicle()
            &&!a.isInLiquid()&&!t.isInLiquid()&&!t.isInvulnerable()&&t.isPickable()&&!a.hasInfiniteMaterials()
            &&a.getUseItem().isEmpty()&&a.getAttributes().hasAttribute(TensuraAttributes.MAGIC_COST_MULTIPLIER)
            &&a.getAttributeValue(TensuraAttributes.MAGIC_COST_MULTIPLIER)==1D
            &&a.distanceToSqr(t)>=16D&&a.distanceToSqr(t)<=24D*24D&&a.hasLineOfSight(t)&&Combat.eligibleBaseDelayedAttack(a,t)
            &&!StockCastOwnership.blocksAci(a)&&!StockCastOwnership.blocksAci(t)&&!NativeOrigins.changing(a)&&!NativeOrigins.changing(t)
            &&NativeOwnership.confirmedUnowned(a)&&NativeOwnership.confirmedUnowned(t)&&NativeOwnership.singleOwnerLane(a,t,null)
            &&!SerpentLance.summoned(a)&&!SerpentLance.summoned(t)&&w.getNearestPlayer(a,64D)==null&&w.getNearestPlayer(t,64D)==null
            &&w.getDifficulty()!=Difficulty.HARD&&!w.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)&&learned(a,i);
    }
    private static int burnTicks(LivingEntity target){
        if(!target.getAttributes().hasAttribute(Attributes.BURNING_TIME))return 0;
        double v=100D*target.getAttributeValue(Attributes.BURNING_TIME);
        return Double.isFinite(v)&&v>0D&&v<=200D?Mth.ceil(v):0;
    }
    private static boolean budget(Mob a){
        var ep=TensuraStorages.getExistenceFrom(a);double m=EnergyHelper.getMaxMagicule(a);
        return ep!=null&&Double.isFinite(ep.getMagicule())&&Double.isFinite(ep.getAura())&&Double.isFinite(m)
            &&ep.getMagicule()>=PAY+Math.max(1D,m*.10D);
    }
    private static boolean loaded(ServerLevel w,AABB q){
        return w.getWorldBorder().isWithinBounds(q)&&w.hasChunksAt(BlockPos.containing(q.minX,q.minY,q.minZ),BlockPos.containing(q.maxX,q.maxY,q.maxZ));
    }
    private static Line originalLine(Mob a,Mob t,boolean actualRay){
        var w=(ServerLevel)a.level();var from=NapalmBurstMagic.hand(a,1F);
        var mid=t.getBoundingBox().getCenter();var dir=mid.subtract(from).normalize();var end=from.add(dir.scale(NATIVE_RANGE));
        var eye=a.getEyePosition();
        if(!loaded(w,new AABB(from,end).inflate(3D))||!loaded(w,new AABB(eye,eye.add(a.getViewVector(1F).scale(NATIVE_RANGE))).inflate(3D)))return null;
        if(actualRay&&ObjectSelectionHelper.getTargetingEntity(LivingEntity.class,a,NATIVE_RANGE,1.5D,true,true,true)!=t)return null;
        if(w.clip(new ClipContext(from,mid,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,a)).getType()!=HitResult.Type.MISS)return null;
        return new Line(from,mid,new AABB(from,mid).inflate(2.5D));
    }
    private static Holder<MobEffect> cueKind(){return NightmareMobEffects.CANNON_CHANT;}
    static boolean candidate(Mob a,ManasSkillInstance i){
        if(adapter(i)==null||!(a.getTarget() instanceof Mob t)||!pair(a,t,i)||!i.canActivateSkill(a,0)||i.onCoolDown(0)
            ||a.level().getGameTime()<NEXT.getOrDefault(a,0L)||!budget(a)||burnTicks(t)==0||!ScopedFlameBurn.vacant(t))return false;
        var f=CHARGES.get(a);
        return (f==null?!a.hasEffect(cueKind()):f.i==i&&f.t==t&&ScopedNightmareHybridStatus.availablePlain(f,a,cueKind()))
            &&originalLine(a,t,false)!=null;
    }
    static boolean aim(Mob a,LivingEntity original,ManasSkillInstance i){
        if(!(original instanceof Mob t)||a.getTarget()!=t||!candidate(a,i))return false;
        a.lookAt(Anchor.EYES,t.getBoundingBox().getCenter());a.setYHeadRot(a.getYRot());
        return originalLine(a,t,true)!=null;
    }
    private static boolean slot(Frame f){
        var b=TensuraStorages.getAbilityFrom(f.a);
        return b!=null&&b.isAbilityInActivePreset(f.key,f.i.getSkill(),0);
    }
    private static boolean owns(Frame f){
        return !f.revoked&&CHARGES.get(f.a)==f&&f.a.level()==f.w&&pair(f.a,f.t,f.i);
    }
    private static boolean armed(Frame f){
        return owns(f)&&slot(f)&&f.i.canActivateSkill(f.a,0)&&!f.i.onCoolDown(0);
    }
    @Override public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    @Override public int mode(){return 0;}
    @Override public double range(Mob a,ManasSkillInstance i){return 24D;}
    @Override public double priority(){return 68D;}
    @Override public int castTicks(Mob a,ManasSkillInstance i){return CAST;}
    @Override public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    @Override public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return t==a.getTarget()&&candidate(a,i);}

    static boolean start(Mob a,LivingEntity x,ManasSkillInstance i,int key,BooleanSupplier nativePress){
        if(ACTIVE.get()!=null||CHARGES.containsKey(a)||!aim(a,x,i)||!(x instanceof Mob t))return false;
        var f=new Frame(a,t,i,key);
        if(!slot(f)||!nativePress.getAsBoolean()||!pair(a,t,i))return false;
        CHARGES.put(a,f);return true;
    }
    static boolean drive(Mob a,LivingEntity x,ManasSkillInstance i,int key,int tick,BooleanSupplier nativeHold,Runnable nativeRelease){
        var f=CHARGES.get(a);
        if(f==null||f.i!=i||f.t!=x||f.key!=key||f.clock+1!=tick||tick>CAST||ACTIVE.get()!=null||!armed(f)||!aim(a,x,i))return false;
        f.clock=tick;ACTIVE.set(f);
        try{
            f.hold=true;f.enterHold=f.chant=false;
            if(!nativeHold.getAsBoolean()||!f.enterHold||!f.chant||!armed(f)||f.cue==null
                ||a.getEffect(cueKind())!=f.cue||!ScopedNightmareHybridStatus.availablePlain(f,a,cueKind()))return false;
            if(tick<CAST)return true;
            f.hold=false;f.release=true;
            nativeRelease.run();
            if(f.hit&&f.paid)Combat.directOutcome(a,f.t,ID,f.worked);
            return false;
        }catch(Declined ignored){return false;}finally{
            ACTIVE.remove();f.hold=false;
            if(f.attempted)NEXT.put(a,f.w.getGameTime()+80L);
        }
    }
    static void finish(Mob a,ManasSkillInstance i){
        var f=CHARGES.get(a);if(f!=null&&f.i==i){CHARGES.remove(a,f);ScopedNightmareHybridStatus.revoke(f);}
    }
    public static boolean nativeHeld(ManasSkillInstance i,LivingEntity a,int tick,int mode,BooleanSupplier stock){
        var f=ACTIVE.get();
        if(f==null||f.a!=a||f.i!=i){
            if(a instanceof Mob m&&CHARGES.get(m)!=null&&CHARGES.get(m).i==i)return false;
            if(f==null)return stock.getAsBoolean();
            ACTIVE.remove();try{return stock.getAsBoolean();}finally{ACTIVE.set(f);}
        }
        if(!f.hold||f.enterHold||tick!=f.clock||mode!=0||!armed(f))return false;
        f.enterHold=true;return stock.getAsBoolean();
    }
    public static void nativeRelease(ManasSkillInstance i,LivingEntity a,int tick,int key,int mode,Runnable stock){
        var f=ACTIVE.get();
        if(f==null||f.a!=a||f.i!=i){
            if(a instanceof Mob m&&CHARGES.get(m)!=null&&CHARGES.get(m).i==i)return;
            if(f==null){stock.run();return;}
            ACTIVE.remove();try{stock.run();}finally{ACTIVE.set(f);}
        }else if(f.release&&!f.entered&&f.clock==CAST&&tick==CAST&&key==f.key&&mode==0&&armed(f)){
            f.entered=true;stock.run();
        }
    }
    public static void chant(LivingEntity a,Holder<MobEffect> h,int amp,Runnable stock){
        var f=ACTIVE.get();
        if(f==null||f.a!=a){stock.run();return;}
        if(!f.hold||!f.enterHold||f.chant||!h.equals(cueKind())||amp!=(f.clock==CAST?255:5)
            ||!armed(f)||!ScopedNightmareHybridStatus.availablePlain(f,a,h))throw new Declined();
        f.chant=true;stock.run();
        f.cue=a.getEffect(h);
        if(f.cue==null||f.cue.getAmplifier()!=amp||!ScopedNightmareHybridStatus.availablePlain(f,a,h))throw new Declined();
    }
    public static boolean chantWrite(LivingEntity a,MobEffectInstance effect,BooleanSupplier stock){
        var f=ACTIVE.get();if(f==null||f.a!=a||!f.chant||!effect.is(cueKind()))return stock.getAsBoolean();
        if(!f.hold||!armed(f)||effect.getDuration()!=6||effect.getAmplifier()!=(f.clock==CAST?255:5))return false;
        return ScopedNightmareHybridStatus.fireChantCue(f,a,effect,()->owns(f),stock);
    }
    public static boolean removeCue(LivingEntity a,Holder<MobEffect> h,boolean finished,BooleanSupplier stock){
        var f=ACTIVE.get();if(f==null||f.a!=a||!h.equals(cueKind()))return stock.getAsBoolean();
        if(!armed(f)||f.cue==null||a.getEffect(h)!=f.cue||!ScopedNightmareHybridStatus.availablePlain(f,a,h)
            ||(finished?(!f.release||!f.entered||f.cleared):(!f.hold||!f.chant||f.clock!=CAST)))return false;
        boolean removed=stock.getAsBoolean()&&a.getEffect(h)==null;
        if(removed){f.cue=null;if(finished)f.cleared=true;}
        return removed;
    }
    public static boolean debit(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier stock){
        var f=ACTIVE.get();if(f==null||f.a!=a)return stock.getAsBoolean();
        if(f.i!=i||mode!=0||!f.entered||!f.cleared||f.attempted||!armed(f)||!budget(f.a)
            ||burnTicks(f.t)==0||!ScopedFlameBurn.permitsCounter(f,f.t)||originalLine(f.a,f.t,true)==null)return true;
        var ep=TensuraStorages.getExistenceFrom(a);if(ep==null)return true;
        double before=ep.getMagicule(),aura=ep.getAura();f.attempted=true;
        f.paid=!stock.getAsBoolean()&&TensuraStorages.getExistenceFrom(a)==ep
            &&Math.abs(before-ep.getMagicule()-PAY)<1e-6D&&ep.getAura()==aura;
        return !f.paid||!armed(f);
    }
    public static Entity selection(LivingEntity a,Class<?> type,double range,double padding,boolean x,boolean y,boolean z,Supplier<Entity> stock){
        var f=ACTIVE.get();if(f==null||f.a!=a)return stock.get();
        if(!f.paid||!armed(f)||f.chosen||type!=LivingEntity.class||range!=NATIVE_RANGE||padding!=1.5D||!x||!y||!z)throw new Declined();
        Entity original=stock.get();
        if(original!=f.t||(f.line=originalLine(f.a,f.t,false))==null||!armed(f))throw new Declined();
        f.chosen=true;return original;
    }
    private static boolean right(Frame f,DamageSource source,float raw,int part){
        if(part<0||part>=PARTS.length||raw!=PARTS[part]||source==null||source.getEntity()!=f.a||source.getDirectEntity()!=f.a
            ||!(source instanceof TensuraDamageSource ds)||ds.tensura$getAbilityInstance()!=f.i||ds.tensura$getAbilityMode()!=0)return false;
        return switch(part){case 0->source.typeHolder().unwrapKey().map(k->k.location().equals(NUCLEAR)).orElse(false);
            case 1->source.is(TensuraDamageTypes.HEAT_WAVE);case 2->source.is(TensuraDamageTypes.MAGIC_GENERIC);default->false;};
    }
    public static void component(LivingEntity t,DamageSource d,float raw,Runnable stock){
        var f=ACTIVE.get();if(f==null){stock.run();return;}
        if(!f.paid||!f.chosen||t!=f.t||f.current!=null||!right(f,d,raw,f.component))throw new Declined();
        f.component++;
        if(!t.isAlive())return; // provider's actual helper also skips dead targets
        if(!armed(f)||originalLine(f.a,f.t,false)==null)throw new Declined();
        f.current=d;f.reset=f.actual=false;
        try{stock.run();if(!f.reset||!f.actual)throw new Declined();}finally{f.current=null;}
    }
    public static boolean reset(LivingEntity t,int value){
        var f=ACTIVE.get();if(f==null||f.current==null)return true;
        return value==0&&t==f.t&&!f.reset&&armed(f)&&(f.reset=true);
    }
    public static boolean nativeHurt(LivingEntity t,DamageSource d,float raw,BooleanSupplier stock){
        var f=ACTIVE.get();if(f==null||f.current==null)return stock.getAsBoolean();
        if(!f.reset||f.actual||t!=f.t||d!=f.current||!armed(f)||!right(f,d,raw,f.component-1))return false;
        f.actual=true;f.hit=true;
        boolean hit=stock.getAsBoolean();f.worked|=hit;
        return hit;
    }
    public static void ignite(LivingEntity t,float seconds,Runnable stock){
        var f=ACTIVE.get();if(f==null){stock.run();return;}
        if(f.ignite||!f.hit||f.component!=3||seconds!=5F||t!=f.t||!armed(f)||!ScopedFlameBurn.permitsCounter(f,t))return;
        int actualTicks=burnTicks(t);if(actualTicks==0)return;
        f.ignite=true;f.burnUntil=f.w.getGameTime()+actualTicks;
        ScopedFlameBurn.nativeIgnition(f,t,actualTicks,()->!f.revoked&&f.w.getGameTime()<f.burnUntil&&pair(f.a,f.t,f.i),stock);
        BURNS.put(f.a,f);
    }
    private static void revoke(Frame f){
        f.revoked=true;finish(f.a,f.i);BURNS.remove(f.a,f);ScopedFlameBurn.revokeByBody(f);
    }
    private static List<Frame> both(){
        var out=new LinkedHashSet<Frame>(CHARGES.values());out.addAll(BURNS.values());return List.copyOf(out);
    }
    static void target(LivingChangeTargetEvent e){
        if(e.isCanceled())return;
        for(var f:both())if(e.getEntity()==f.a&&e.getNewAboutToBeSetTarget()!=f.t||e.getEntity()==f.t&&e.getNewAboutToBeSetTarget()!=f.a)revoke(f);
    }
    static void leave(EntityLeaveLevelEvent e){
        if(!(e.getLevel() instanceof ServerLevel))return;
        for(var f:both())if(e.getEntity()==f.a||e.getEntity()==f.t)revoke(f);
    }
    static void tick(ServerTickEvent.Post e){
        for(var f:both())if(f.w.getServer()==e.getServer()){
            if(!pair(f.a,f.t,f.i)){revoke(f);continue;}
            if(f.w.getGameTime()-f.born>CAST+12L)finish(f.a,f.i);
            if(f.w.getGameTime()>=f.burnUntil)BURNS.remove(f.a,f);
        }
    }
    static void stopped(ServerStoppedEvent e){
        for(var f:both())if(f.w.getServer()==e.getServer())revoke(f);
    }
}

