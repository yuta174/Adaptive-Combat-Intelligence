package dev.tensura.aci;

import com.github.hvnbael.trnightmare.config.mob.VoidSerpentConfig;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.manascore.skill.api.SkillEvents;
import io.github.manasmods.tensura.ability.TensuraSkill;
import io.github.manasmods.tensura.entity.monster.ArchDaemonEntity;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.storage.ability.AbilitySlot;
import io.github.manasmods.tensura.util.EnergyHelper;
import io.github.manasmods.tensura.util.ObjectSelectionHelper;
import java.util.List;
import java.util.function.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Witch;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.phys.AABB;

/** Real native hostile dispel, only the original Witch's witnessed native self-drunk swiftness. */
public final class ScopedVacuity {
    public static final String TYPE="com.github.hvnbael.trnightmare.ability.skill.extra.VacuitySkill";
    private static final ResourceLocation ID=ResourceLocation.parse("trnightmare:vacuity");
    private static final double MP=50000D,RANGE=20D;
    private static final int MODE=0,DURATION=3600,CD=30;
    public interface Woven {}
    public interface BufferState {MobEffectInstance aci$vacuityHidden();}
    private static final class Pin {static final boolean EXACT=VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()
        &&OfflinePackProjectileProfile.matchesManifest("/aci/profiles/skeleton-250.sha256",68);}
    private static final class Drink {
        final Witch t;final ArchDaemonEntity a;final ServerLevel w;final ManasSkillInstance i;final long at;
        MobEffectInstance pulse;boolean nativePotion;
        Drink(Witch t,ArchDaemonEntity a,ServerLevel w,ManasSkillInstance i){
            this.t=t;this.a=a;this.w=w;this.i=i;at=w.getGameTime();
        }
    }
    private static final class Press {
        final Drink d;final NativeSlot slot;final int duration;final double speed;
        AbilitySlot assigned;boolean pressing,entered,ray,paid,roster,removing,registered,committed,mastery,cool;
        Press(Drink d,NativeSlot slot,double speed){this.d=d;this.slot=slot;duration=d.pulse.getDuration();this.speed=speed;}
    }
    private static final ThreadLocal<Drink> DRINK=new ThreadLocal<>();
    private static final ThreadLocal<Press> PRESS=new ThreadLocal<>();
    private static boolean allowed(){return Settings.enabled&&Settings.verifiedDefaults&&Settings.scopedVacuity
        &&!Settings.legacyNativeAdapters&&Pin.EXACT;}
    private static boolean config(){
        var q=VoidSerpentConfig.get();return q!=null&&q.vacuityCost==MP&&q.vacuityRange==RANGE&&q.vacuityCooldown==CD;
    }
    private static ManasSkillInstance learned(ArchDaemonEntity a){
        var s=SkillAPI.getSkillsFrom(a);return s==null?null:s.getSkill(ID).orElse(null);
    }
    private static boolean skill(Drink d){
        var i=d.i;var a=d.a;
        return i!=null&&i==learned(a)&&ID.equals(i.getSkillId())&&i.getModes()==1&&i.getSkill() instanceof Woven
            &&i.getSkill() instanceof TensuraSkill sk&&i.getSkill().getClass().getName().equals(TYPE)&&!i.isToggled()
            &&!i.shouldRemove()&&!i.isTemporarySkill()&&!i.isSubInstance()&&Double.isFinite(i.getMastery())
            &&i.getMastery()>=0D&&i.canInteractSkill(a)&&i.canActivateSkill(a,MODE)&&sk.getMagiculeCost(a,i,MODE)==MP
            &&sk.getAuraCost(a,i,MODE)==0D;
    }
    private static boolean pair(Drink d){
        var a=d.a;var t=d.t;var w=d.w;
        return allowed()&&config()&&w.getServer().isSameThread()&&d.at==w.getGameTime()
            &&a.getClass()==ArchDaemonEntity.class&&t.getClass()==Witch.class
            &&a.level()==w&&t.level()==w&&w.getEntity(a.getUUID())==a&&w.getEntity(t.getUUID())==t
            &&a.isAlive()&&t.isAlive()&&!a.isRemoved()&&!t.isRemoved()&&!a.isBaby()&&!a.isNoAi()&&!t.isNoAi()
            &&a.getTarget()==t&&t.getTarget()==a&&!a.isAlliedTo(t)&&!t.isAlliedTo(a)
            &&!a.isPassenger()&&!t.isPassenger()&&!a.isVehicle()&&!t.isVehicle()&&!a.isInLiquid()&&!t.isInLiquid()
            &&!a.isSleeping()&&!a.isUsingItem()&&!a.hasInfiniteMaterials()&&!t.isInvulnerable()
            &&t.getCurrentRaid()==null&&a.distanceToSqr(t)<=RANGE*RANGE
            &&w.getNearestPlayer(a,48D)==null&&w.getNearestPlayer(t,48D)==null
            &&NativeOwnership.confirmedUnowned(a)&&NativeOwnership.confirmedUnowned(t)&&NativeOwnership.singleOwnerLane(a,t,null)
            &&!Combat.operatorDisabled(a)&&!StockCastOwnership.blocksAci(a)&&!StockCastOwnership.blocksAci(t)&&!NativeOrigins.changing(a)
            &&!SerpentLance.summoned(a)&&!DragonForceModes.carrying(a)&&skill(d);
    }
    private static boolean funds(Drink d){
        var ep=TensuraStorages.getExistenceFrom(d.a);double cap=EnergyHelper.getMaxMagicule(d.a);
        return ep!=null&&Double.isFinite(ep.getAura())&&Double.isFinite(ep.getMagicule())&&Double.isFinite(cap)
            &&cap>0D&&ep.getMagicule()>=MP+Math.max(1D,cap*.1D)&&!d.i.onCoolDown(MODE);
    }
    private static boolean clearRay(Drink d){
        var a=d.a;var t=d.t;var w=d.w;if(!a.hasLineOfSight(t))return false;
        var start=a.getEyePosition();var end=start.add(a.getViewVector(1F).scale(RANGE));
        if(!Double.isFinite(end.x)||!Double.isFinite(end.y)||!Double.isFinite(end.z))return false;
        var b=new AABB(start,end).inflate(1D);
        return b.minY>=w.getMinBuildHeight()&&b.maxY<w.getMaxBuildHeight()&&w.getWorldBorder().isWithinBounds(b)
            &&w.hasChunksAt(BlockPos.containing(b.minX,b.minY,b.minZ),BlockPos.containing(b.maxX,b.maxY,b.maxZ))
            &&ObjectSelectionHelper.getTargetingEntity(a,RANGE,false)==t;
    }
    private static boolean plain(MobEffectInstance x){
        return x!=null&&x.getEffect()==MobEffects.MOVEMENT_SPEED&&x.getAmplifier()==0&&x.getDuration()>0
            &&!x.isAmbient()&&x.isVisible()&&x.showIcon()
            &&(Object)x instanceof BufferState own&&own.aci$vacuityHidden()==null;
    }
    private static boolean onlyBuff(Drink d){
        if(!plain(d.pulse)||d.t.getEffect(MobEffects.MOVEMENT_SPEED)!=d.pulse)return false;
        int seen=0;
        for(var e:d.t.getActiveEffects())if(e.getEffect().value().getCategory()==MobEffectCategory.BENEFICIAL){
            if(e!=d.pulse||++seen!=1)return false;
        }
        return seen==1;
    }
    public static void witchTick(Witch t,Runnable stock){
        if(DRINK.get()!=null||PRESS.get()!=null||!allowed()||!t.isDrinkingPotion()||t.getClass()!=Witch.class
            ||!(t.getTarget() instanceof ArchDaemonEntity a)||!(t.level() instanceof ServerLevel w)){
            stock.run();return;
        }
        var d=new Drink(t,a,w,learned(a));if(!pair(d)||!funds(d)){stock.run();return;}
        DRINK.set(d);
        try{stock.run();}finally{DRINK.remove();}
        if(d.nativePotion&&d.pulse!=null&&!t.isDrinkingPotion()&&t.getMainHandItem().isEmpty()&&pair(d)&&funds(d)
            &&onlyBuff(d)&&d.pulse.getDuration()>=DURATION-1&&clearRay(d)){
            var attrs=t.getAttribute(Attributes.MOVEMENT_SPEED);if(attrs==null)return;
            double speed=attrs.getValue();if(!Double.isFinite(speed)||speed<=attrs.getBaseValue())return;
            perform(d,speed);
        }
    }
    public static void vanillaDrink(Witch t,PotionContents contents,Consumer<MobEffectInstance> apply,
                              Consumer<Consumer<MobEffectInstance>> stock){
        var d=DRINK.get();if(d==null||d.t!=t||d.nativePotion||!contents.is(Potions.SWIFTNESS)||!pair(d)){
            stock.accept(apply);return;
        }
        d.nativePotion=true;
        stock.accept(actual->{
            boolean eligible=d.pulse==null&&plain(actual)&&actual.getDuration()==DURATION&&!t.hasEffect(MobEffects.MOVEMENT_SPEED);
            apply.accept(actual);
            if(eligible&&t.getEffect(MobEffects.MOVEMENT_SPEED)==actual&&plain(actual))d.pulse=actual;
        });
    }
    private static boolean slot(Press f){
        var s=TensuraStorages.getAbilityFrom(f.d.a); if(s==null||f.assigned==null||s.getActivePreset()!=f.slot.preset())return false;
        var l=s.getAbilitySlots(f.slot.preset());return f.slot.index()<l.size()&&l.get(f.slot.index())==f.assigned
            &&s.isAbilityInActivePreset(f.slot.index(),f.d.i.getSkill(),MODE);
    }
    private static boolean before(Press f){
        return pair(f.d)&&slot(f)&&clearRay(f.d)&&onlyBuff(f.d)&&f.d.pulse.getDuration()==f.duration
            &&f.d.t.getAttributeValue(Attributes.MOVEMENT_SPEED)==f.speed;
    }
    private static boolean after(Press f){
        double now=f.d.t.getAttributeValue(Attributes.MOVEMENT_SPEED);
        return f.committed&&pair(f.d)&&slot(f)&&!f.d.t.hasEffect(MobEffects.MOVEMENT_SPEED)&&Double.isFinite(now)&&now<f.speed;
    }
    private static void perform(Drink d,double speed){
        var a=d.a;var i=d.i;var storage=SkillAPI.getSkillsFrom(a);var s=NativeSlot.choose(a,i,MODE,true);
        if(s==null||!s.temporary()||storage==null||!storage.getHeldSkills().isEmpty())return;
        var f=new Press(d,s,speed);PRESS.set(f);
        try{
            s.perform(a,i,MODE,()->{
                var slots=TensuraStorages.getAbilityFrom(a);f.assigned=slots.getAbilitySlots(s.preset()).get(s.index());
                if(!before(f)||!funds(d))return false;
                var input=Changeable.of(i);
                if(SkillEvents.ACTIVATE_SKILL.invoker().activateSkill(input,a,s.index(),MODE).isFalse()||input.get()!=i
                    ||!before(f)||!funds(d)||!storage.getHeldSkills().isEmpty())return false;
                f.pressing=true;try{i.onPressed(a,s.index(),MODE);}finally{f.pressing=false;}
                return f.paid&&f.committed&&f.mastery&&f.cool;
            });
        }finally{PRESS.remove();}
    }
    private static Press current(LivingEntity a){
        var f=PRESS.get();return f!=null&&f.pressing&&f.d.a==a?f:null;
    }
    public static boolean enter(ManasSkillInstance i,LivingEntity a,int key,int mode){
        var f=current(a);if(f==null)return true;
        if(f.entered||f.d.i!=i||f.slot.index()!=key||mode!=MODE||!before(f))return false;
        f.entered=true;return true;
    }
    public static LivingEntity ray(LivingEntity a,double range,boolean broad,Supplier<LivingEntity> stock){
        var f=current(a);if(f==null)return stock.get();
        if(f.ray||!f.entered||range!=RANGE||broad||!before(f))return null;
        var t=stock.get();f.ray=t==f.d.t&&before(f);return f.ray?t:null;
    }
    public static boolean payment(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier stock){
        var f=current(a);if(f==null)return stock.getAsBoolean();var d=f.d;
        if(!f.ray||f.paid||i!=d.i||mode!=MODE||!before(f)||!funds(d))return true;
        var ep=TensuraStorages.getExistenceFrom(a);double mp=ep.getMagicule(),ap=ep.getAura();
        if(stock.getAsBoolean())return true;
        f.paid=TensuraStorages.getExistenceFrom(a)==ep&&ep.getMagicule()==mp-MP&&ep.getAura()==ap&&before(f);
        return !f.paid;
    }
    public static void authoredRoster(List<Holder<MobEffect>> list,Consumer<? super Holder<MobEffect>> callback,LivingEntity a,
                                     Consumer<Consumer<? super Holder<MobEffect>>> stock){
        var f=current(a);if(f==null){stock.accept(callback);return;}
        if(f.roster||!f.paid||list.size()!=1||list.getFirst()!=MobEffects.MOVEMENT_SPEED||!before(f))return;
        f.roster=true;
        stock.accept(h->{
            if(h!=MobEffects.MOVEMENT_SPEED||!before(f)||f.removing||f.registered)return;
            f.removing=true;try{callback.accept(h);}finally{f.removing=false;}
        });
    }
    public static boolean remove(LivingEntity t,Holder<MobEffect> holder,BooleanSupplier stock){
        var f=PRESS.get();
        if(f==null||!f.pressing||!f.removing||f.d.t!=t||holder!=MobEffects.MOVEMENT_SPEED)return stock.getAsBoolean();
        if(f.registered||!before(f))return false;
        f.registered=true;return stock.getAsBoolean();
    }
    public static MobEffectInstance removeCommit(LivingEntity t,Holder<MobEffect> holder,Supplier<MobEffectInstance> stock){
        var f=PRESS.get();
        if(f==null||!f.pressing||!f.removing||f.d.t!=t||holder!=MobEffects.MOVEMENT_SPEED)return stock.get();
        if(f.committed||!f.registered||!before(f))return null;
        var removed=stock.get();
        f.committed=removed==f.d.pulse;return removed;
    }
    private static boolean nativeSettled(Press f){return after(f)||(f.registered&&!f.committed&&before(f));}
    public static boolean cue(LivingEntity a){var f=current(a);return f==null||nativeSettled(f);}
    public static void mastery(ManasSkillInstance i,LivingEntity a,Runnable stock){
        var f=current(a);if(f==null){stock.run();return;}
        if(f.mastery||f.d.i!=i||!nativeSettled(f))return;
        f.mastery=true;stock.run();
    }
    public static void cooldown(ManasSkillInstance i,int cd,int mode,LivingEntity a,Runnable stock){
        var f=current(a);if(f==null){stock.run();return;}
        if(f.cool||!f.mastery||f.d.i!=i||cd!=CD||mode!=MODE||!nativeSettled(f))return;
        stock.run();f.cool=i.getCoolDown(MODE)==CD;
    }
    private ScopedVacuity(){}
}
