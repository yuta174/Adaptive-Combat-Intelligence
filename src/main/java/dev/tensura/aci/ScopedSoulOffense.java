package dev.tensura.aci;

import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.ability.TensuraSkill;
import io.github.manasmods.tensura.ability.skill.unique.GreedSkill;
import io.github.manasmods.tensura.ability.skill.unique.MercilessSkill;
import io.github.manasmods.tensura.ability.skill.unique.ReaperSkill;
import io.github.manasmods.tensura.config.ability.skill.UniqueSkillConfig;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.damage.TensuraDamageTypes;
import io.github.manasmods.tensura.data.TensuraEntityTags;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.EnergyHelper;
import io.github.manasmods.tensura.util.ObjectSelectionHelper;
import java.util.*;
import java.util.function.BooleanSupplier;
import java.util.function.DoubleSupplier;
import java.util.function.Supplier;
import dev.architectury.event.EventResult;
import io.github.manasmods.manascore.network.api.util.Changeable;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Zombie;

/** Exact provider-controlled native damage modes with no extra targeting, buffs, or summons. */
public enum ScopedSoulOffense implements AciApi.Adapter {
    FLARE("greed",1,3,20D), STEAL("merciless",0,2,15D), EATER("reaper",1,2,5D);
    public static final String GREED="io.github.manasmods.tensura.ability.skill.unique.GreedSkill";
    public static final String MERCILESS="io.github.manasmods.tensura.ability.skill.unique.MercilessSkill";
    public interface FlareHook {}
    public interface StealHook {}
    public static final String REAPER="io.github.manasmods.tensura.ability.skill.unique.ReaperSkill";
    public interface EaterHook {}
    final ResourceLocation id;final int mode,modes;final double reach;
    ScopedSoulOffense(String path,int mode,int modes,double reach){
        this.id=ResourceLocation.parse("tensura:"+path);this.mode=mode;this.modes=modes;this.reach=reach;
    }
    private static final class Profile {
        static final boolean PIN=VerifiedLanes.pinnedCore()&&OfflinePackProjectileProfile.matches()&&StockCastOwnership.pinnedPair();
    }
    private record Quote(double cost,float damage){}
    private static final class Frame {
        final ScopedSoulOffense r;final Mob a,t;final ManasSkillInstance i;final int key;final Quote q;
        final Object targetStorage;
        final ServerLevel world;
        final boolean priorFood;
        final CompoundTag learnedTag, priorList;
        CompoundTag pendingList;
        double gain=-1D;
        boolean entered,seen,paid,attempted,hit,accepted,revoked,normal,recorded,drained,maxAward;
        Frame(ScopedSoulOffense r,Mob a,Mob t,ManasSkillInstance i,int key,Quote q){
            this.r=r;this.a=a;this.t=t;this.i=i;this.key=key;this.q=q;
            world=(ServerLevel)a.level();targetStorage=TensuraStorages.getExistenceFrom(t);learnedTag=i.getTag();
            priorList=learnedTag!=null&&learnedTag.contains("eatenList",Tag.TAG_COMPOUND)?learnedTag.getCompound("eatenList"):null;
            priorFood=priorList!=null&&priorList.contains(foodKey(t));
        }
    }
    private static final ThreadLocal<Frame> ACTIVE=new ThreadLocal<>();
    private static final ThreadLocal<Frame> EATER_DRAIN=new ThreadLocal<>();
    private static final WeakHashMap<Mob,Long> NEXT=new WeakHashMap<>();
    private static final class Decline extends RuntimeException {Decline(){super(null,null,false,false);}}
    static ScopedSoulOffense adapter(ManasSkillInstance i){
        if(i==null||!Settings.enabled||!Settings.verifiedDefaults||Settings.legacyNativeAdapters||!Profile.PIN)return null;
        if(Settings.scopedReaperEater&&EATER.id.equals(i.getSkillId())&&i.getModes()==EATER.modes&&i.getSkill() instanceof EaterHook
            &&i.getSkill().getClass()==ReaperSkill.class&&"reaper.eater".equals(((ReaperSkill)i.getSkill()).getModeId(i,1)))return EATER;
        if(!Settings.scopedSoulOffense)return null;
        if(FLARE.id.equals(i.getSkillId())&&i.getModes()==FLARE.modes&&i.getSkill() instanceof FlareHook
            &&i.getSkill().getClass()==GreedSkill.class&&"greed.flare".equals(((GreedSkill)i.getSkill()).getModeId(i,1)))return FLARE;
        if(STEAL.id.equals(i.getSkillId())&&i.getModes()==STEAL.modes&&i.getSkill() instanceof StealHook
            &&i.getSkill().getClass()==MercilessSkill.class&&"merciless.steal".equals(((MercilessSkill)i.getSkill()).getModeId(i,0)))return STEAL;
        return null;
    }
    private boolean live(Mob a,Mob t,ManasSkillInstance i){
        if(adapter(i)!=this||(a.getClass()!=GoblinEntity.class&&!VerifiedLanes.fieldInput(a,t,i))||t.getClass()!=Zombie.class
            ||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()||t.level()!=w
            ||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t||a.getTarget()!=t||t.getTarget()!=a
            ||!a.isAlive()||!t.isAlive()||a.isBaby()||t.isBaby()||a.isNoAi()||t.isNoAi()
            ||a.isPassenger()||a.isVehicle()||a.isUsingItem()||a.isSleeping()||a.isShiftKeyDown()
            ||t.isInvulnerable()||!t.isPickable()||w.getDifficulty()==Difficulty.HARD||t.getType().is(TensuraEntityTags.NO_SPIRITUAL_DAMAGE)
            ||!a.canAttack(t)||a.isAlliedTo(t)||t.isAlliedTo(a)||!a.hasLineOfSight(t)||a.distanceToSqr(t)>reach*reach
            ||!Combat.eligibleBaseDelayedAttack(a,t)||!Combat.ordinaryMovementMob(a)||StockCastOwnership.blocksAci(a)
            ||NativeOrigins.changing(a)||NativeOrigins.changing(t)||SerpentLance.summoned(a)||SerpentLance.summoned(t)
            ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)||!NativeOwnership.singleOwnerLane(a,t,null)
            ||w.getNearestPlayer(a,48)!=null||w.getNearestPlayer(t,48)!=null||i.isTemporarySkill()||i.isSubInstance()||i.shouldRemove()
            ||i.isToggled()||i.isMastered(a)||!Double.isFinite(i.getMastery())||i.getMastery()<0||i.getMastery()+3D>=i.getMaxMastery()
            ||!i.canInteractSkill(a)||i.onCoolDown(mode)||!i.canActivateSkill(a,mode))return false;
        var s=SkillAPI.getSkillsFrom(a);var slots=TensuraStorages.getAbilityFrom(a);
        return s!=null&&s.getSkill(id).orElse(null)==i&&slots!=null&&(this!=STEAL
            ||slots.getAbilitySlots(slots.getActivePreset()).stream().noneMatch(p->p.getSkill()==i.getSkill()&&p.getMode()==1));
    }
    private Quote quote(Mob a,Mob t,ManasSkillInstance i){
        var root=ConfigRegistry.getConfig(UniqueSkillConfig.class);
        if(root==null||!(i.getSkill() instanceof TensuraSkill nativeSkill)||nativeSkill.getAuraCost(a,i,mode)!=0D)return null;
        if(this==FLARE){
            var v=root.Greed;var state=TensuraStorages.getExistenceFrom(a);
            if(v==null||state==null||v.flareRange!=20D||v.flareAttack!=.025F||v.magiculeCostFlareAttack!=20D
                ||v.flareAttackCooldown!=20||nativeSkill.getMagiculeCost(a,i,mode)!=10D)return null;
            double hp=state.getSpiritualHealth();
            float d=(float)(hp*(double)v.flareAttack);double c=v.magiculeCostFlareAttack*(double)d;
            return Double.isFinite(hp)&&Float.isFinite(d)&&Double.isFinite(c)&&d>=1F?new Quote(c,d):null;
        }
        if(this==EATER){
            var c=root.Reaper;var own=TensuraStorages.getExistenceFrom(a);var victim=TensuraStorages.getExistenceFrom(t);
            var scale=a.getAttribute(Attributes.SCALE);var tag=i.getTag();double needed=nativeSkill.getLearningPointRequirement(i,a,mode);
            if(c==null||own==null||victim==null||!egoFree(a)||!egoFree(t)||c.eaterBonusRange!=3D||c.eaterEPSteal!=.5D
                ||c.eaterCooldown!=10||c.eaterCooldownMastered!=5||a.getAttribute(Attributes.ENTITY_INTERACTION_RANGE)==null
                ||a.getAttributeValue(Attributes.ENTITY_INTERACTION_RANGE)!=2D||scale==null
                ||scale.hasModifier(ResourceLocation.parse("tensura:reaper"))||!Double.isFinite(needed)||needed<0
                ||needed>0D&&(tag==null||!tag.contains("reaper.eater",Tag.TAG_ANY_NUMERIC)
                    ||!Double.isFinite(tag.getDouble("reaper.eater"))||tag.getDouble("reaper.eater")<needed)
                ||tag!=null&&tag.contains("eatenList")&&!tag.contains("eatenList",Tag.TAG_COMPOUND))return null;
            double ep=victim.getEP(),sourceEp=own.getEP();float raw=t.getMaxHealth()*10F;
            return Double.isFinite(ep)&&ep>0D&&Double.isFinite(sourceEp)&&sourceEp>=ep
                &&Float.isFinite(raw)&&raw>0F?new Quote(ep,raw):null;
        }
        var v=root.Merciless;
        if(v==null||v.stealRadius!=15||v.magiculeCostSteal!=100D||v.stealHP!=.1D||v.stealEP!=.1D||v.stealFear!=5D
            ||nativeSkill.getMagiculeCost(a,i,mode)!=100D)return null;
        var fear=t.getEffect(TensuraMobEffects.getReference(TensuraMobEffects.FEAR));
        double own=EnergyHelper.getMaxEP(a),foe=EnergyHelper.getMaxEP(t);float max=t.getMaxHealth(),hp=t.getHealth(),damage=max*10F;
        if(!Double.isFinite(own)||!Double.isFinite(foe)||!Float.isFinite(max)||max<=0||!Float.isFinite(hp)||!Float.isFinite(damage))return null;
        return hp<(double)max*v.stealHP||foe<own*v.stealEP||fear!=null&&fear.getAmplifier()>=v.stealFear-1?new Quote(100D,damage):null;
    }
    private static boolean funds(Mob a,Quote q){
        var ep=TensuraStorages.getExistenceFrom(a);double max=EnergyHelper.getMaxMagicule(a);
        return q!=null&&ep!=null&&Double.isFinite(max)&&max>0&&Double.isFinite(ep.getAura())&&Double.isFinite(ep.getMagicule())
            &&ep.getMagicule()>=q.cost+Math.max(1,max*.1);
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        var r=adapter(i);return r!=null&&a.getTarget() instanceof Mob t&&r.live(a,t,i)&&funds(a,r.quote(a,t,i))
            &&a.level().getGameTime()>=NEXT.getOrDefault(a,0L);
    }
    private static boolean ray(Mob a,Mob t,double distance){return ObjectSelectionHelper.getTargetingEntity(a,distance,false)==t;}
    static boolean aim(Mob a,LivingEntity t,ManasSkillInstance i){
        var r=adapter(i);if(r==null||a.getTarget()!=t||!(t instanceof Mob foe)||!candidate(a,i))return false;
        if(r==STEAL)return true;
        a.lookAt(Anchor.EYES,t.getBoundingBox().getCenter());a.setYHeadRot(a.getYRot());return ray(a,foe,r.reach);
    }
    @Override public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    @Override public int mode(){return mode;}
    @Override public boolean pressed(){return this!=STEAL;}
    @Override public int castTicks(Mob a,ManasSkillInstance i){return this==STEAL?1:0;}
    @Override public double range(Mob a,ManasSkillInstance i){return reach;}
    @Override public double priority(){return this==FLARE?77:this==EATER?82:81;}
    @Override public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    @Override public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return t==a.getTarget()&&candidate(a,i);}
    @Override public double estimatedMagiculeCost(Mob a,LivingEntity t,ManasSkillInstance i,double base){
        var q=t instanceof Mob foe?quote(a,foe,i):null;return q==null?Double.POSITIVE_INFINITY:q.cost;
    }
    private static boolean scoped(ScopedSoulOffense r,Mob a,LivingEntity t,ManasSkillInstance i,int key,BooleanSupplier original){
        if(ACTIVE.get()!=null||r!=adapter(i)||!(t instanceof Mob foe)||!aim(a,t,i))return false;
        var q=r.quote(a,foe,i);if(q==null)return false;
        var f=new Frame(r,a,foe,i,key,q);
        if(!authority(f))return false;
        ACTIVE.set(f);
        try{original.getAsBoolean();return f.paid&&f.hit&&f.accepted&&(r==STEAL||i.getCoolDown(r.mode)==(r==FLARE?20:i.isMastered(a)?5:10));}
        catch(Decline refused){return false;}
        finally{ACTIVE.remove();if(f.attempted)NEXT.put(a,a.level().getGameTime()+(r==STEAL?100:40));}
    }
    static boolean press(Mob a,LivingEntity t,ManasSkillInstance i,int key,BooleanSupplier original){
        var r=adapter(i);return r!=null&&r.pressed()&&scoped(r,a,t,i,key,original);
    }
    static void pulse(Mob a,LivingEntity t,ManasSkillInstance i,int key,int tick,BooleanSupplier original){
        if(tick==0)scoped(STEAL,a,t,i,key,original);
    }
    private static Frame frame(LivingEntity a){var f=ACTIVE.get();return f!=null&&f.a==a?f:null;}
    private static boolean authority(Frame f){
        var slots=TensuraStorages.getAbilityFrom(f.a);
        return !f.revoked&&f.r.live(f.a,f.t,f.i)&&f.q.equals(f.r.quote(f.a,f.t,f.i))&&slots!=null
            &&slots.isAbilityInActivePreset(f.key,f.i.getSkill(),f.r.mode)&&(f.r==STEAL||ray(f.a,f.t,f.r.reach));
    }
    public static void flare(ManasSkillInstance i,LivingEntity a,int key,int mode,Runnable nativePress){
        var f=frame(a);if(f==null){nativePress.run();return;}
        if(f.r!=FLARE||f.i!=i||f.key!=key||mode!=f.r.mode||f.entered||!authority(f)||!funds(f.a,f.q))return;
        f.entered=true;
        try{nativePress.run();}catch(Decline refused){/* native storage handles canceled press bookkeeping */}
    }
    public static boolean steal(ManasSkillInstance i,LivingEntity a,int tick,int mode,BooleanSupplier nativeHold){
        var f=frame(a);if(f==null)return nativeHold.getAsBoolean();
        if(f.r!=STEAL||f.i!=i||tick!=0||mode!=f.r.mode||f.entered||!authority(f)||!funds(f.a,f.q))return false;
        f.entered=true;
        try{return nativeHold.getAsBoolean();}catch(Decline refused){return false;}
    }
    public static LivingEntity target(LivingEntity a,LivingEntity found){
        var f=frame(a);if(f==null)return found;
        if(!f.entered||f.r==STEAL||f.seen||f.t!=found||!authority(f))throw new Decline();
        f.seen=true;return found;
    }
    public static <T extends Entity> List<T> roster(LivingEntity a,List<T> stock){
        var f=frame(a);if(f==null)return stock;
        if(!f.entered||!f.paid||f.r!=STEAL||f.seen||!authority(f))throw new Decline();
        f.seen=true;
        return stock.stream().filter(t->t==f.t).limit(1).toList();
    }
    private static boolean pay(Frame f,double aura,double mp,BooleanSupplier original){
        if(!f.entered||f.attempted||aura!=0D||mp!=f.q.cost||!authority(f)||!funds(f.a,f.q))return true;
        f.attempted=true;
        var e=TensuraStorages.getExistenceFrom(f.a);double ap=e.getAura(),before=e.getMagicule();
        if(original.getAsBoolean())return true;
        f.paid=TensuraStorages.getExistenceFrom(f.a)==e&&Double.isFinite(e.getMagicule())&&Double.isFinite(e.getAura())
            &&e.getAura()==ap&&Math.abs(before-e.getMagicule()-mp)<1e-6;
        return !f.paid;
    }
    public static boolean payFlare(LivingEntity a,double aura,double mp,boolean hostile,BooleanSupplier original){
        var f=frame(a);if(f==null)return original.getAsBoolean();
        return !hostile||f.r!=FLARE||!f.seen||pay(f,aura,mp,original);
    }
    public static void eater(ManasSkillInstance i,LivingEntity a,int key,int mode,Runnable nativePress){
        var f=frame(a);if(f==null){nativePress.run();return;}
        if(f.r!=EATER||f.i!=i||f.key!=key||mode!=f.r.mode||f.entered||!authority(f)||!funds(f.a,f.q))return;
        f.entered=true;nativePress.run();
    }
    public static boolean payEater(LivingEntity a,double ap,double mp,BooleanSupplier stock){
        var f=frame(a);if(f==null)return stock.getAsBoolean();
        return f.r!=EATER||!f.seen||pay(f,ap,mp,stock);
    }
    public static boolean paySteal(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier original){
        var f=frame(a);if(f==null)return original.getAsBoolean();
        return f.r!=STEAL||f.i!=i||mode!=0||pay(f,0D,100D,original);
    }
    public static boolean damage(LivingEntity a,LivingEntity t,DamageSource d,float raw,BooleanSupplier original){
        var f=frame(a);if(f==null)return original.getAsBoolean();
        if(!f.entered||!f.seen||!f.paid||f.hit||f.t!=t||raw!=f.q.damage||!authority(f)
            ||d.getEntity()!=a||d.getDirectEntity()!=a||!(d instanceof TensuraDamageSource data)
            ||data.tensura$getAbilityInstance()!=f.i||data.tensura$getAbilityMode()!=f.r.mode
            ||!d.is(f.r==FLARE?TensuraDamageTypes.DEATH_WISH:f.r==EATER?TensuraDamageTypes.INFINITE_EATER:TensuraDamageTypes.SOUL_CONSUMED))return false;
        f.hit=true;f.accepted=original.getAsBoolean();return f.accepted;
    }
    private static boolean egoFree(LivingEntity e){
        try{
            return !com.github.hvnbael.trnightmare.feature.ego.helper.CollectionUtils.hasEgo(e);
        }catch(RuntimeException|LinkageError unavailable){return false;}
    }
    private static String foodKey(LivingEntity foe){return EntityType.getKey(foe.getType()).toString();}
    private static boolean late(Frame f){
        var slots=TensuraStorages.getAbilityFrom(f.a);var book=SkillAPI.getSkillsFrom(f.a);
        return f.r==EATER&&f.hit&&f.accepted&&!f.revoked&&adapter(f.i)==EATER&&f.a.isAlive()
            &&f.a.level()==f.world&&f.t.level()==f.world&&f.world.getEntity(f.a.getUUID())==f.a
            &&f.world.getEntity(f.t.getUUID())==f.t&&f.targetStorage!=null&&TensuraStorages.getExistenceFrom(f.t)==f.targetStorage
            &&(f.a.getTarget()==f.t||!f.t.isAlive()&&f.a.getTarget()==null)
            &&(f.t.getTarget()==f.a||!f.t.isAlive()&&f.t.getTarget()==null)
            &&f.world.getNearestPlayer(f.a,48)==null&&f.world.getNearestPlayer(f.t,48)==null
            &&NativeOwnership.confirmedUnowned(f.a)&&NativeOwnership.confirmedUnowned(f.t)&&NativeOwnership.singleOwnerLane(f.a,f.t,null)
            &&egoFree(f.a)&&egoFree(f.t)
            &&!NativeOrigins.changing(f.a)&&!NativeOrigins.changing(f.t)&&!f.a.isAlliedTo(f.t)&&!f.t.isAlliedTo(f.a)
            &&book!=null&&book.getSkill(f.i.getSkillId()).orElse(null)==f.i&&slots!=null
            &&slots.isAbilityInActivePreset(f.key,f.i.getSkill(),EATER.mode);
    }
    public static double eaterGain(LivingEntity victim,LivingEntity actor,DoubleSupplier stock){
        var f=frame(actor);if(f==null)return stock.getAsDouble();
        if(f.t!=victim||f.gain>=0D||!late(f))throw new Decline();
        var g=stock.getAsDouble();double cap=EnergyHelper.CONFIG.maximumEPSteal;
        if(!Double.isFinite(g)||g<0D||!Double.isFinite(cap)||cap<0D||!late(f))throw new Decline();
        f.gain=Math.min(g,cap/.5D)*.5D;return g;
    }
    public static void eatCredit(LivingEntity actor,double amount,EnergyHelper.GainType kind,Runnable stock){
        var f=frame(actor);if(f==null){stock.run();return;}
        if(!late(f)||f.gain<0D||amount!=f.gain)throw new Decline();
        if(kind==EnergyHelper.GainType.NORMAL&&!f.normal)f.normal=true;
        else if(kind==EnergyHelper.GainType.MAX&&f.drained&&!f.maxAward)f.maxAward=true;
        else throw new Decline();
        stock.run();
    }
    public static void trackFood(CompoundTag tag,String key,boolean value,Runnable stock){
        var f=ACTIVE.get();if(f==null){stock.run();return;}
        if(!late(f)||!f.normal||f.priorFood||f.recorded||f.pendingList!=null||!foodKey(f.t).equals(key)||!value
            ||tag.contains(key)||(f.priorList!=null?f.priorList!=tag:!tag.isEmpty()))throw new Decline();
        stock.run();if(!tag.getBoolean(key))throw new Decline();
        if(f.priorList==tag&&f.i.getTag()==f.learnedTag)f.recorded=true;else f.pendingList=tag;
    }
    public static Tag attachFood(CompoundTag tag,String key,Tag value,java.util.function.Supplier<Tag> stock){
        var f=ACTIVE.get();if(f==null)return stock.get();
        if(!late(f)||!f.normal||f.priorList!=null||f.recorded||f.pendingList==null||value!=f.pendingList||!"eatenList".equals(key)
            ||f.i.getTag()!=tag||(f.learnedTag!=null&&f.learnedTag!=tag)||tag.contains(key))throw new Decline();
        var prev=stock.get();f.recorded=prev==null&&tag.get(key)==value;
        return prev;
    }
    public static boolean eatDrain(LivingEntity victim,Entity actor,double amount,boolean heal,EnergyHelper.DrainType type,EnergyHelper.GainType gain,BooleanSupplier stock){
        var f=actor instanceof LivingEntity e?frame(e):null;if(f==null)return stock.getAsBoolean();
        if(!late(f)||!f.normal||!f.recorded||f.priorFood||f.drained||f.t!=victim||!Double.isFinite(amount)||amount!=f.gain
            ||victim.getType().is(TensuraEntityTags.NO_EP_PLUNDER)||heal||type!=EnergyHelper.DrainType.MAX_EP||gain!=EnergyHelper.GainType.NONE)
            return false;
        if(EATER_DRAIN.get()!=null||amount<=0D)return false;
        EATER_DRAIN.set(f);
        try{f.drained=stock.getAsBoolean();return f.drained;}
        finally{EATER_DRAIN.remove();}
    }
    public static EventResult eaterDrainEvent(LivingEntity t,Entity a,Changeable<EnergyHelper.DrainType> type,
            Changeable<EnergyHelper.GainType> gain,Changeable<Double> amount,Changeable<Boolean> heal,Supplier<EventResult> stock){
        var f=EATER_DRAIN.get();if(f==null||f.a!=a||f.t!=t)return stock.get();
        if(!late(f)||!drainQuote(f,type,gain,amount,heal))return EventResult.interruptFalse();
        var result=stock.get();
        // Honor native cancellation; decline changed amounts/types instead of awarding the larger unadjusted credit.
        if(result==null||result.isFalse())return result==null?EventResult.interruptFalse():result;
        return late(f)&&drainQuote(f,type,gain,amount,heal)?result:EventResult.interruptFalse();
    }
    private static boolean drainQuote(Frame f,Changeable<EnergyHelper.DrainType> type,Changeable<EnergyHelper.GainType> gain,
            Changeable<Double> amount,Changeable<Boolean> heal){
        return type.get()==EnergyHelper.DrainType.MAX_EP&&gain.get()==EnergyHelper.GainType.NONE
            &&Boolean.FALSE.equals(heal.get())&&amount.get()!=null&&Double.isFinite(amount.get())&&amount.get()==f.gain;
    }
    public static void skipNativeDrop(Object existence,boolean value,Runnable stock){
        var f=ACTIVE.get();if(f==null){stock.run();return;}
        if(late(f)&&f.drained&&f.maxAward&&f.targetStorage==existence&&value)stock.run();
    }
    static void onEaterTarget(net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent e){
        var f=ACTIVE.get();if(f==null||f.r!=EATER||e.isCanceled())return;
        var who=e.getEntity();var next=e.getNewAboutToBeSetTarget();
        if(f.hit&&next==null&&!f.t.isAlive())return;
        if(who==f.a&&next!=f.t||who==f.t&&next!=f.a)f.revoked=true;
    }
    static void onEaterLeave(net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent e){
        var f=ACTIVE.get();if(f!=null&&f.r==EATER&&(e.getEntity()==f.a||e.getEntity()==f.t))f.revoked=true;
    }
}
