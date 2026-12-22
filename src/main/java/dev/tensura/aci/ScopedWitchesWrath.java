package dev.tensura.aci;

import com.github.hvnbael.trnightmare.config.ability.skill.NightmareUniqueSkillConfig;
import com.github.hvnbael.trnightmare.registry.NightmareMobEffects;
import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.manascore.skill.api.SkillEvents;
import io.github.manasmods.tensura.ability.TensuraSkill;
import io.github.manasmods.tensura.damage.TensuraDamageTypes;
import io.github.manasmods.tensura.effect.template.TensuraMobEffectInstance;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.storage.ep.IExistence;
import io.github.manasmods.tensura.util.ObjectSelectionHelper;
import java.util.function.BooleanSupplier;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Ravager;

/** Witches Envy: one real mastered defensive Curse proc, spent by genuine native mode-0 Wrath. */
public final class ScopedWitchesWrath {
    public static final String SKILL="com.github.hvnbael.trnightmare.ability.skill.unique.WitchesEnvySkill";
    private static final ResourceLocation ID=ResourceLocation.parse("trnightmare:witches_envy");
    private static final int MODE=0,DURATION=360000;
    private static final float DAMAGE=25F;
    private static final double RANGE=12D;
    private static final class Pins {
        static final boolean EXACT=VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()&&
            OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11);
    }
    private static final class Frame {
        final Mob a,t; final ServerLevel w; final ManasSkillInstance i; final DamageSource incoming;
        final NativeSlot lease; final Object heldSlot;
        MobEffectInstance candidate; int nested,lateIFrames;
        boolean produce,wrath,foreigner,accepted,consumed,physicalTried,physicalAccepted,spiritualTried,spiritualAccepted;
        boolean removalEntered,removalCommitted,deepEntered,spiritualWritten;
        Frame(Mob a,Mob t,ManasSkillInstance i,DamageSource d,NativeSlot slot,Object carrier){
            this.a=a;this.t=t;this.i=i;incoming=d;lease=slot;heldSlot=carrier;w=(ServerLevel)a.level();
        }
    }
    private static final ThreadLocal<Frame> LIVE=new ThreadLocal<>(),WRATH_BODY=new ThreadLocal<>(),
        REMOVAL_INTENT=new ThreadLocal<>(),NATIVE_REMOVAL=new ThreadLocal<>(),SPIRIT_INTENT=new ThreadLocal<>(),DEEP=new ThreadLocal<>();
    private static final class Declined extends RuntimeException {Declined(){super(null,null,false,false);}}
    private static Holder<MobEffect> curse(){return NightmareMobEffects.WITCHES_CURSE;}
    private static boolean enabled(){
        return Settings.enabled&&Settings.verifiedDefaults&&Settings.scopedWitchesWrath&&!Settings.legacyNativeAdapters&&Pins.EXACT;
    }
    private static boolean pair(Mob a,Mob t){
        return a.getClass()==GoblinEntity.class&&t.getClass()==Ravager.class&&a.level() instanceof ServerLevel w&&
            w.getServer().isSameThread()&&t.level()==w&&w.getEntity(a.getUUID())==a&&w.getEntity(t.getUUID())==t&&
            a.getTarget()==t&&t.getTarget()==a&&a.canAttack(t)&&t.canAttack(a)&&!a.isAlliedTo(t)&&!t.isAlliedTo(a)&&
            a.isAlive()&&t.isAlive()&&!a.isRemoved()&&!t.isRemoved()&&!a.isBaby()&&!t.isBaby()&&!a.isNoAi()&&!t.isNoAi()&&
            !a.isPassenger()&&!a.isVehicle()&&!t.isPassenger()&&!t.isVehicle()&&!a.isUsingItem()&&!a.isShiftKeyDown()&&
            a.distanceToSqr(t)<=RANGE*RANGE&&a.hasLineOfSight(t)&&NativeOwnership.confirmedUnowned(a)&&
            NativeOwnership.confirmedUnowned(t)&&NativeOwnership.singleOwnerLane(a,t,null)&&!SerpentLance.summoned(a)&&
            !SerpentLance.summoned(t)&&!NativeOrigins.changing(a)&&!NativeOrigins.changing(t)&&!StockCastOwnership.blocksAci(a);
    }
    private static boolean durable(Mob t,float hpReserve){
        var x=TensuraStorages.getExistenceFrom(t);
        return x!=null&&!t.isInvulnerable()&&Float.isFinite(t.getHealth())&&t.getHealth()>hpReserve&&
            Double.isFinite(x.getSpiritualHealth())&&x.getSpiritualHealth()>DAMAGE;
    }
    private static boolean learned(Mob a,ManasSkillInstance i){
        var book=SkillAPI.getSkillsFrom(a);
        return book!=null&&book.getHeldSkills().isEmpty()&&book.getSkill(ID).orElse(null)==i&&i.getSkill() instanceof TensuraSkill&&ID.equals(i.getSkillId())&&
            SKILL.equals(i.getSkill().getClass().getName())&&i.getModes()==3&&!i.isTemporarySkill()&&!i.isSubInstance()&&
            !i.shouldRemove()&&!i.isToggled()&&Double.isFinite(i.getMastery())&&i.isMastered(a)&&!i.onCoolDown(MODE)&&
            i.canInteractSkill(a)&&i.canActivateSkill(a,MODE);
    }
    private static boolean configured(Mob a,ManasSkillInstance i){
        var root=ConfigRegistry.getConfig(NightmareUniqueSkillConfig.class);
        if(root==null||root.witchesEnvy==null)return false;
        var cfg=root.witchesEnvy;var skill=(TensuraSkill)i.getSkill();
        return cfg.wrathRange==RANGE&&cfg.wrathDamageMastered==DAMAGE&&cfg.curseOnHitChance>0F&&
            skill.getMagiculeCost(a,i,MODE)==0D&&skill.getAuraCost(a,i,MODE)==0D;
    }
    private static boolean exact(Frame f){
        if(f.a.level()!=f.w||!pair(f.a,f.t)||!learned(f.a,f.i)||f.incoming.getEntity()!=f.t||f.incoming.getDirectEntity()!=f.t)return false;
        var b=TensuraStorages.getAbilityFrom(f.a);
        return b!=null&&b.getActivePreset()==f.lease.preset()&&
            b.isAbilityInActivePreset(f.lease.index(),f.i.getSkill(),MODE)&&
            b.getAbilitySlots(f.lease.preset()).get(f.lease.index())==f.heldSlot;
    }
    private static boolean plain(MobEffectInstance m){
        if(m==null||!m.getEffect().equals(curse())||m.getAmplifier()!=0||m.getDuration()!=DURATION||
            m.isAmbient()||!m.isVisible()||!m.showIcon())return false;
        var x=(TensuraMobEffectInstance)(Object)m;
        return x.tensura$getSource()==null&&x.tensura$getSourceAbility()==null&&!x.tensura$hasTag()&&
            !x.tensura$shouldOverride();
    }
    private static boolean exactMark(Frame f){
        return f.candidate!=null&&!f.foreigner&&f.t.getEffect(curse())==f.candidate&&plain(f.candidate)&&
            ScopedNightmareHybridStatus.capture(f.t,f.candidate)!=null;
    }
    public static boolean incoming(ManasSkillInstance i,LivingEntity actor,DamageSource d,float amount,BooleanSupplier stock){
        Frame active=LIVE.get();
        if(active!=null){active.nested++;try{return stock.getAsBoolean();}finally{active.nested--;}}
        if(!enabled()||!(actor instanceof Mob a)||d==null||!(d.getEntity() instanceof Mob t)||d.getDirectEntity()!=t||
            !d.is(DamageTypes.MOB_ATTACK)||!Float.isFinite(amount)||amount<=0F||a.getHealth()<=amount||
            !pair(a,t)||!learned(a,i)||!configured(a,i)||!durable(t,2F*DAMAGE)||t.invulnerableTime!=0||
            t.hasEffect(curse())||ObjectSelectionHelper.getTargetingEntity(a,RANGE,false,false)!=t)return stock.getAsBoolean();
        var b=TensuraStorages.getAbilityFrom(a);
        if(b==null)return stock.getAsBoolean();
        var slot=NativeSlot.choose(a,i,MODE,true);
        if(slot==null||!slot.temporary())return stock.getAsBoolean();
        boolean[] result={true};
        boolean invoked=slot.perform(a,i,MODE,()->{
            var f=new Frame(a,t,i,d,slot,b.getAbilitySlots(slot.preset()).get(slot.index()));
            var chosen=Changeable.of(i);
            if(SkillEvents.ACTIVATE_SKILL.invoker().activateSkill(chosen,a,slot.index(),MODE).isFalse()||chosen.get()!=i||
                !exact(f)||t.hasEffect(curse())||!durable(t,2F*DAMAGE)||t.invulnerableTime!=0||
                ObjectSelectionHelper.getTargetingEntity(a,RANGE,false,false)!=t)return false;
            LIVE.set(f);
            try{
                f.produce=true;
                try{result[0]=stock.getAsBoolean();}finally{f.produce=false;}
                if(result[0]&&f.accepted&&exactMark(f)&&exact(f)&&durable(t,2F*DAMAGE)&&t.invulnerableTime==0){
                    f.wrath=true;
                    try{i.onPressed(a,slot.index(),MODE);}finally{f.wrath=false;}
                }
                return true;
            }finally{
                try{
                    // Only undo our own unspent transient carrier, not a foreign or merged status.
                    ScopedNightmareHybridStatus.revoke(f);
                }finally{LIVE.remove();}
            }
        });
        return invoked?result[0]:stock.getAsBoolean();
    }
    public static boolean mark(LivingEntity target,MobEffectInstance candidate,LivingEntity author,BooleanSupplier stock){
        var f=LIVE.get();
        if(f==null||author!=f.a)return stock.getAsBoolean();
        if(target!=f.t||!f.produce||f.nested!=0||f.candidate!=null||!exact(f)||target.hasEffect(curse())||!plain(candidate))return false;
        f.candidate=candidate;
        boolean installed=ScopedNightmareHybridStatus.witchesCurseInstall(f,f.t,candidate,
            ()->LIVE.get()==f&&!f.foreigner&&exact(f),stock);
        f.accepted=installed&&exactMark(f);
        return installed;
    }
    public static void foreignUpdate(LivingEntity receiver,MobEffectInstance live){
        var f=LIVE.get();
        if(f!=null&&f.t==receiver&&f.candidate==live)f.foreigner=true;
    }
    public static void nativeWrath(ManasSkillInstance i,LivingEntity a,Runnable stock){
        var f=LIVE.get();var before=WRATH_BODY.get();
        // An independent stock Wrath in another provider's nested callback keeps its own behavior.
        if(f==null||f.a!=a||f.i!=i||!f.wrath||f.nested!=0){
            WRATH_BODY.remove();
            try{stock.run();}finally{if(before!=null)WRATH_BODY.set(before);}
            return;
        }
        if(before==f)return;
        WRATH_BODY.set(f);
        try{stock.run();}finally{if(before==null)WRATH_BODY.remove();else WRATH_BODY.set(before);}
    }
    public static LivingEntity ray(LivingEntity actor,LivingEntity picked){
        var f=WRATH_BODY.get();
        if(f==null||f.a!=actor)return picked;
        return f.wrath&&f.nested==0&&picked==f.t&&exactMark(f)&&exact(f)?picked:null;
    }
    public static boolean consume(LivingEntity target,Holder<MobEffect> effect,BooleanSupplier stock){
        var f=WRATH_BODY.get();
        if(f==null||!f.wrath||f.nested!=0)return stock.getAsBoolean();
        if(f.consumed||target!=f.t||!curse().equals(effect)||!exact(f)||!exactMark(f)||
            !durable(f.t,2F*DAMAGE)||f.t.invulnerableTime!=0)return false;
        REMOVAL_INTENT.set(f);
        try{
            f.consumed=stock.getAsBoolean()&&f.removalCommitted&&!target.hasEffect(curse());
            if(f.consumed)ScopedNightmareHybridStatus.forget(f);
            return f.consumed;
        }finally{REMOVAL_INTENT.remove();}
    }
    public static boolean nativeRemoval(LivingEntity victim,Holder<MobEffect> kind,BooleanSupplier stock){
        var f=REMOVAL_INTENT.get();var before=NATIVE_REMOVAL.get();
        boolean ours=f!=null&&!f.removalEntered&&f.t==victim&&curse().equals(kind);
        if(ours){f.removalEntered=true;NATIVE_REMOVAL.set(f);}else NATIVE_REMOVAL.remove();
        try{return stock.getAsBoolean();}
        finally{if(before==null)NATIVE_REMOVAL.remove();else NATIVE_REMOVAL.set(before);}
    }
    public static MobEffectInstance commitRemoval(LivingEntity t,Holder<MobEffect> kind,
            java.util.function.Supplier<MobEffectInstance> stock){
        var f=NATIVE_REMOVAL.get();
        if(f==null||f.t!=t||!curse().equals(kind))return stock.get();
        if(f.removalCommitted||!exact(f)||!exactMark(f)||!durable(f.t,2F*DAMAGE)||f.t.invulnerableTime!=0)return null;
        var removed=stock.get();f.removalCommitted=removed==f.candidate;return removed;
    }
    public static boolean corrosion(LivingEntity target,DamageSource source,float amount,BooleanSupplier stock){
        var f=WRATH_BODY.get();
        if(f==null||!f.wrath||f.nested!=0)return stock.getAsBoolean();
        if(!f.consumed||f.physicalTried||target!=f.t||source==null||!source.is(TensuraDamageTypes.CORROSION)||
            source.getEntity()!=f.a||source.getDirectEntity()!=f.a||amount!=DAMAGE||!exact(f)||!durable(f.t,2F*DAMAGE)||
            f.t.invulnerableTime!=0||f.t.isInvulnerableTo(source))return false;
        f.physicalTried=true;f.physicalAccepted=stock.getAsBoolean();f.lateIFrames=f.t.invulnerableTime;
        return f.physicalAccepted;
    }
    public static boolean spiritual(LivingEntity target,Entity actor,float amount,BooleanSupplier stock){
        var f=WRATH_BODY.get();
        if(f==null||!f.wrath||f.nested!=0)return stock.getAsBoolean();
        if(!f.consumed||!f.physicalAccepted||f.spiritualTried||target!=f.t||actor!=f.a||amount!=DAMAGE||
            !exact(f)||!durable(f.t,DAMAGE)||f.t.invulnerableTime!=f.lateIFrames)return false;
        f.spiritualTried=true;SPIRIT_INTENT.set(f);
        try{f.spiritualAccepted=stock.getAsBoolean()&&f.spiritualWritten;return f.spiritualAccepted;}
        finally{SPIRIT_INTENT.remove();}
    }
    public static boolean deepSpiritual(LivingEntity target,Entity caster,DamageSource raw,float amount,
            BooleanSupplier stock){
        var f=SPIRIT_INTENT.get();var before=DEEP.get();
        boolean ours=f!=null&&!f.deepEntered&&target==f.t&&caster==f.a;
        if(ours){
            if(amount<=0F||amount>DAMAGE||!Float.isFinite(amount)||raw!=null||!exact(f))return false;
            f.deepEntered=true;DEEP.set(f);
        }else DEEP.remove();
        try{return stock.getAsBoolean();}
        catch(Declined d){if(ours)return false;throw d;}
        finally{if(before==null)DEEP.remove();else DEEP.set(before);}
    }
    public static void nativeSpiritWrite(IExistence existence,double after,DamageSource original,
            Changeable<?> finalSource,Changeable<?> finalAmount,Runnable stock){
        var f=DEEP.get();
        if(f==null){stock.run();return;}
        double before=existence.getSpiritualHealth();
        Object bound=finalAmount==null?null:finalAmount.get();
        if(f.spiritualWritten||!exact(f)||!durable(f.t,DAMAGE)||f.t.invulnerableTime!=f.lateIFrames||
            TensuraStorages.getExistenceFrom(f.t)!=existence||original==null||!original.is(TensuraDamageTypes.SOUL_SCATTER)||
            original.getEntity()!=f.a||original.getDirectEntity()!=f.a||finalSource==null||finalSource.get()!=original||
            !(bound instanceof Float delta)||!Float.isFinite(delta)||delta<=0F||delta>DAMAGE||
            !Double.isFinite(before)||!Double.isFinite(after)||after<=0D||after>=before||after!=before-delta)
            throw new Declined();
        stock.run();f.spiritualWritten=true;
    }
    public static void beforeSpiritualLethal(){if(DEEP.get()!=null)throw new Declined();}
    public static void nativeMastery(ManasSkillInstance i,LivingEntity a,Runnable stock){
        var f=WRATH_BODY.get();if(f==null||f.i!=i||f.a!=a||f.spiritualAccepted)stock.run();
    }
}
