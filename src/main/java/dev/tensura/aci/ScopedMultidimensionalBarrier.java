package dev.tensura.aci;

import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.manascore.skill.api.SkillEvents;
import io.github.manasmods.tensura.ability.TensuraSkill;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.ability.skill.Skill;
import io.github.manasmods.tensura.data.TensuraTags;
import io.github.manasmods.tensura.damage.TensuraDamageHelper;
import net.minecraft.tags.DamageTypeTags;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.EnergyHelper;
import java.util.function.BooleanSupplier;
import java.util.function.DoubleSupplier;
import java.util.function.Supplier;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.monster.Zombie;

/** One actual incoming original melee and the provider's own paid on/off, never a persistent stance. */
public final class ScopedMultidimensionalBarrier {
    private static final ResourceLocation ID=ResourceLocation.parse("trnightmare:multidimensional_barrier"),
        POINTS=ResourceLocation.parse("trnightmare:multidimensional_barrier_points");
    public static final String TYPE="com.github.hvnbael.trnightmare.ability.skill.extra.MultidimensionalBarrierSkill";
    private static final String FLAG="dim_fault_field";
    private static final double PRESS=250D;
    private static final int COOLDOWN=10;
    public interface Hook { boolean aci$multidimensionalDefaults(); }
    private static final class Pins { static final boolean EXACT=VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()&&
        OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11); }
    private static final ThreadLocal<Frame> ACTIVE=new ThreadLocal<>();
    private enum Phase { ON, BLOCK, OFF, DONE }
    private static final class Frame {
        final Mob a,t;
        final ServerLevel world;
        final ManasSkillInstance skill;
        final DamageSource source;
        final Changeable<Float> amount;
        final float initial;
        final double reserve;
        final NativeSlot slot;
        final AttributeInstance attr;
        final CompoundTag state=new CompoundTag();
        Phase phase=Phase.ON;
        AttributeModifier modifier;
        boolean paidPress,paidHit,pressed,enteredHit,off,inPress,allowPress;
        Frame(Mob a,Mob t,ManasSkillInstance i,DamageSource d,Changeable<Float> c,double reserve,NativeSlot slot,AttributeInstance attr){
            this.a=a;this.t=t;world=(ServerLevel)a.level();skill=i;source=d;amount=c;initial=c.get();
            this.reserve=reserve;this.slot=slot;this.attr=attr;
        }
        boolean current(){
            var b=TensuraStorages.getAbilityFrom(a);
            return pair(a,t)&&a.level()==world&&learned(a,skill)&&b!=null&&b.getActivePreset()==slot.preset()
                &&b.isAbilityInActivePreset(slot.index(),skill.getSkill(),0)&&ScopedManasHeldInput.idle(a)
                &&a.getAttribute(TensuraAttributes.MULTILAYER_BARRIER)==attr;
        }
    }
    private static boolean enabled(){return Settings.enabled&&Settings.verifiedDefaults&&!Settings.legacyNativeAdapters&&Settings.scopedMultidimensionalBarrier&&Pins.EXACT;}
    private static boolean learned(Mob a,ManasSkillInstance i){
        if(i==null||!ID.equals(i.getSkillId())||i.getModes()!=1||!(i.getSkill() instanceof Hook h)||!h.aci$multidimensionalDefaults()
            ||!TYPE.equals(i.getSkill().getClass().getName())||i.isTemporarySkill()||i.isSubInstance()||i.shouldRemove()
            ||i.isToggled()||!Double.isFinite(i.getMastery())||i.getMastery()<0D
            ||!i.canInteractSkill(a)||!(i.getSkill() instanceof TensuraSkill k)||k.getMagiculeCost(a,i,0)!=PRESS||k.getAuraCost(a,i,0)!=0D)return false;
        var tag=i.getTag();var b=SkillAPI.getSkillsFrom(a);
        return (tag==null||!tag.contains(FLAG)||tag.contains(FLAG,Tag.TAG_BYTE)&&!tag.getBoolean(FLAG))
            &&b!=null&&b.getSkill(ID).orElse(null)==i;
    }
    private static boolean pair(Mob a,Mob t){
        return a.getClass()==GoblinEntity.class&&t.getClass()==Zombie.class&&a.level() instanceof ServerLevel w&&w.getServer().isSameThread()
            &&t.level()==w&&w.getEntity(a.getUUID())==a&&w.getEntity(t.getUUID())==t&&w.hasChunkAt(a.blockPosition())&&w.hasChunkAt(t.blockPosition())
            &&a.isAlive()&&t.isAlive()&&!a.isRemoved()&&!t.isRemoved()&&!a.isBaby()&&!t.isBaby()&&!a.isNoAi()&&!t.isNoAi()
            &&!a.isUsingItem()&&!a.isSleeping()&&!a.isPassenger()&&!a.isVehicle()&&!t.isPassenger()&&!t.isVehicle()&&a.getTarget()==t&&t.getTarget()==a
            &&a.distanceToSqr(t)<=16D&&a.hasLineOfSight(t)&&Combat.eligibleBaseDelayedAttack(a,t)
            &&!StockCastOwnership.blocksAci(a)&&!NativeOrigins.changing(a)&&!NativeOrigins.changing(t)
            &&NativeOwnership.confirmedUnowned(a)&&NativeOwnership.confirmedUnowned(t)&&NativeOwnership.singleOwnerLane(a,t,null)
            &&!SerpentLance.summoned(a)&&!SerpentLance.summoned(t)&&w.getNearestPlayer(a,64)==null;
    }
    private static boolean ordinarySource(Mob t, DamageSource d){
        var b=SkillAPI.getSkillsFrom(t);
        return b!=null&&b.getLearnedSkills().stream().noneMatch(i->i.getSkill() instanceof Skill s&&s.getType()==Skill.SkillType.ULTIMATE)
            &&!d.is(DamageTypeTags.BYPASSES_INVULNERABILITY)&&!d.is(TensuraTags.DamageTypes.BYPASS_DIMENSION_FAULT)&&!TensuraDamageHelper.isSpatialDamage(d)&&!TensuraDamageHelper.isSpiritual(d);
    }
    private static Frame frame(LivingEntity a,ManasSkillInstance i){
        var f=ACTIVE.get();return f!=null&&f.a==a&&f.skill==i?f:null;
    }
    public static boolean react(ManasSkillInstance i,LivingEntity actor,DamageSource d,Changeable<Float> v,BooleanSupplier stock){
        if(!enabled()||i==null||!ID.equals(i.getSkillId())||!(actor instanceof Mob a)||d==null||
            !(d.getEntity() instanceof Mob t)||d.getDirectEntity()!=t||!d.is(DamageTypes.MOB_ATTACK)
            ||v==null||v.get()==null||!Float.isFinite(v.get())||v.get()<=0F||v.get()>64F||!pair(a,t)||!learned(a,i)
            ||ACTIVE.get()!=null||i.isMastered(a)||!ordinarySource(t,d)||i.onCoolDown(0)||!i.canActivateSkill(a,0))return stock.getAsBoolean();
        var b=TensuraStorages.getAbilityFrom(a);var ep=TensuraStorages.getExistenceFrom(a);
        var attr=a.getAttribute(TensuraAttributes.MULTILAYER_BARRIER);double max=EnergyHelper.getMaxMagicule(a);
        double reserve=Math.max(1D,max*.1D);
        if(b==null||!ScopedManasHeldInput.idle(a)||ep==null||attr==null||attr.getModifier(POINTS)!=null||
            !Double.isFinite(max)||!Double.isFinite(ep.getMagicule())||!Double.isFinite(ep.getAura())||
            ep.getMagicule()<PRESS+v.get()*50D+reserve)return stock.getAsBoolean();
        var slot=NativeSlot.choose(a,i,0,true);if(slot==null||!slot.temporary())return stock.getAsBoolean();
        var f=new Frame(a,t,i,d,v,reserve,slot,attr);
        boolean[] result={true};
        boolean ran=slot.perform(a,i,0,()->{
            var chosen=Changeable.of(i);
            if(!f.current()||i.onCoolDown(0)||SkillEvents.ACTIVATE_SKILL.invoker().activateSkill(chosen,a,slot.index(),0).isFalse()
                ||chosen.get()!=i||!f.current()||i.onCoolDown(0)||attr.getModifier(POINTS)!=null||v.get()==null||v.get()!=f.initial)
                return false;
            ACTIVE.set(f);
            try{
                f.allowPress=true;i.onPressed(a,slot.index(),0);
                if(f.paidPress&&f.modifier!=null&&f.state.getBoolean(FLAG)&&i.getCoolDown(0)==COOLDOWN
                    &&f.attr.getModifier(POINTS)==f.modifier&&f.current()){
                    f.phase=Phase.BLOCK;
                    try{result[0]=stock.getAsBoolean();}catch(Lost noLongerOwned){result[0]=true;}
                    return true;
                }
                return false;
            }finally{
                try{
                    if(f.state.getBoolean(FLAG)&&f.attr.getModifier(POINTS)==f.modifier&&f.modifier!=null){
                        f.phase=Phase.OFF;
                        f.allowPress=true;i.onPressed(a,slot.index(),0);
                    }
                }finally{
                    if(f.modifier!=null&&f.attr.getModifier(POINTS)==f.modifier)f.attr.removeModifier(POINTS);
                    f.phase=Phase.DONE;ACTIVE.remove();
                }
            }
        });
        return ran?result[0]:stock.getAsBoolean();
    }
    public static void providerPress(ManasSkillInstance i,LivingEntity a,int k,int mode,Runnable stock){
        var f=frame(a,i);if(f==null){stock.run();return;}
        if(f.inPress||!f.allowPress||k!=f.slot.index()||mode!=0
            ||f.phase!=Phase.ON&&f.phase!=Phase.OFF)return;
        f.allowPress=false;f.inPress=true;
        try{stock.run();}finally{f.inPress=false;}
    }
    public static CompoundTag pressTag(ManasSkillInstance i,LivingEntity a,Supplier<CompoundTag> original){
        var f=frame(a,i);
        return f!=null&&f.inPress&&(f.phase==Phase.ON||f.phase==Phase.OFF)?f.state:original.get();
    }
    public static CompoundTag hitTag(ManasSkillInstance i,LivingEntity a,DamageSource d,Changeable<Float> v,Supplier<CompoundTag> original){
        var f=frame(a,i);
        if(f==null||f.phase!=Phase.BLOCK||d!=f.source||v!=f.amount||f.enteredHit||!f.current())return original.get();
        f.enteredHit=true;return f.state;
    }
    public static boolean press(LivingEntity a,ManasSkillInstance i,int k,int mode,BooleanSupplier original){
        var f=frame(a,i);if(f==null)return original.getAsBoolean();
        if(f.phase!=Phase.ON||!f.inPress||f.pressed||k!=f.slot.index()||mode!=0||!f.current())return true;
        f.pressed=true;
        var ep=TensuraStorages.getExistenceFrom(a);if(ep==null)return true;double b=ep.getMagicule(),p=ep.getAura();
        if(!Double.isFinite(b)||!Double.isFinite(p)||b<PRESS+50D*f.initial+f.reserve||original.getAsBoolean())return true;
        f.paidPress=ep==TensuraStorages.getExistenceFrom(a)&&Math.abs((b-ep.getMagicule())-PRESS)<1e-6&&ep.getAura()==p;
        return !f.paidPress;
    }
    public static boolean removeOn(LivingEntity a,ManasSkillInstance i,AttributeInstance x,ResourceLocation key,BooleanSupplier original){
        var f=frame(a,i);if(f==null)return original.getAsBoolean();
        return f.phase==Phase.ON&&f.paidPress&&x==f.attr&&POINTS.equals(key)&&x.getModifier(key)==null&&original.getAsBoolean();
    }
    public static void points(LivingEntity a,ManasSkillInstance i,AttributeInstance x,AttributeModifier p,Runnable original){
        var f=frame(a,i);
        if(f==null){original.run();return;}
        if(f.phase!=Phase.ON||!f.paidPress||f.modifier!=null||x!=f.attr||!POINTS.equals(p.id())
            ||p.operation()!=AttributeModifier.Operation.ADD_VALUE||!Double.isFinite(p.amount())||p.amount()<=0D
            ||x.getModifier(POINTS)!=null||!f.current())return;
        x.addTransientModifier(p);
        if(x.getModifier(POINTS)==p)f.modifier=p;
    }
    public static boolean removeOff(LivingEntity a,AttributeInstance x,ResourceLocation key,BooleanSupplier original){
        var f=ACTIVE.get();if(f==null||f.a!=a)return original.getAsBoolean();
        if(f.phase!=Phase.OFF||f.off||x!=f.attr||!POINTS.equals(key)||f.modifier==null||x.getModifier(key)!=f.modifier)return false;
        f.off=true;return original.getAsBoolean();
    }
    public static double damageFee(LivingEntity a,double cost,ManasSkillInstance i,DamageSource d,Changeable<Float> v,DoubleSupplier original){
        var f=frame(a,i);if(f==null||d!=f.source||v!=f.amount)return original.getAsDouble();
        if(f.phase!=Phase.BLOCK||!f.enteredHit||f.paidHit||!f.current()||!ordinarySource(f.t,d)||!f.state.getBoolean(FLAG)||cost!=50D*f.initial
            ||f.modifier==null||f.attr.getModifier(POINTS)!=f.modifier)return cost;
        var ep=TensuraStorages.getExistenceFrom(a);if(ep==null)return cost;double b=ep.getMagicule(),p=ep.getAura();
        if(!Double.isFinite(b)||!Double.isFinite(p)||b<cost+f.reserve)return cost;
        double missing=original.getAsDouble();
        f.paidHit=missing==0D&&ep==TensuraStorages.getExistenceFrom(a)&&Math.abs((b-ep.getMagicule())-cost)<1e-6&&ep.getAura()==p;
        return f.paidHit?0D:cost;
    }
    public static void setIncoming(ManasSkillInstance i,LivingEntity a,DamageSource d,Changeable<Float> recipient,Object next,Runnable stock){
        var f=frame(a,i);
        if(f==null||f.phase!=Phase.BLOCK||d!=f.source||recipient!=f.amount||!f.enteredHit){stock.run();return;}
        if(!(next instanceof Float value)||!Float.isFinite(value)||value!=0F||!f.paidHit)return;
        if(!f.current()||recipient.get()==null||recipient.get()!=f.initial||!ordinarySource(f.t,d)
            ||!f.state.getBoolean(FLAG)||f.modifier==null||f.attr.getModifier(POINTS)!=f.modifier)throw new Lost();
        stock.run();
    }
    private static final class Lost extends RuntimeException { Lost(){super(null,null,false,false);} }
    private ScopedMultidimensionalBarrier(){}
}
