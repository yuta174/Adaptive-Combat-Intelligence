package dev.tensura.aci;

import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.manascore.skill.impl.SkillStorage;
import io.github.manasmods.tensura.ability.SkillUtils;
import io.github.manasmods.tensura.ability.skill.unique.HealerSkill;
import io.github.manasmods.tensura.config.ability.skill.UniqueSkillConfig;
import io.github.manasmods.tensura.entity.human.FalmuthKnightEntity;
import io.github.manasmods.tensura.entity.human.FolgenEntity;
import io.github.manasmods.tensura.entity.human.ShinjiTanimuraEntity;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.storage.effect.EffectStorage;
import io.github.manasmods.tensura.util.ObjectSelectionHelper;
import java.util.Comparator;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.damagesource.DamageTypes;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import java.lang.ref.WeakReference;
import java.util.WeakHashMap;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/** Stock Shinji heals himself. This exact, separate native mode-zero lane lets him heal one
 * same-team knight in combat or perform post-fight triage on a knight or Folgen.
 * A separately enabled idle mode-one route only cures existing native Infection. */
public final class ShinjiAllyHealer {
    static final ResourceLocation ID=ResourceLocation.parse("tensura:healer");
    private static final ResourceLocation SHINJI=ResourceLocation.parse("tensura:shinji_tanimura");
    private static final ResourceLocation KNIGHT=ResourceLocation.parse("tensura:falmuth_knight");
    private static final ResourceLocation FOLGEN=ResourceLocation.parse("tensura:folgen");
    private static final int RECENT_WOUND_TICKS=160;
    private record Wound(WeakReference<Mob> attacker,long instant) {}
    private static final WeakHashMap<Mob,Wound> WOUNDS=new WeakHashMap<>();
    /** A later native removal veto must not repeatedly bill for the same extant effect. */
    private static final WeakHashMap<Mob,MobEffectInstance> PAID_CURES=new WeakHashMap<>();
    private static final ThreadLocal<Frame> FRAME=new ThreadLocal<>();
    private static final double REACH=5, CHOSEN_RANGE=4.5, COST_PER_HP=80;
    private static final class Frame {
        final Mob actor,foe,ally;
        final SkillStorage book;
        final ManasSkillInstance skill;
        final int key,quote,mode;
        final MobEffectInstance infection;
        final Wound wound;
        boolean storing,entered,targetRead,paid,branchRead;
        Frame(Mob a,Mob e,Mob t,SkillStorage b,ManasSkillInstance i,int k,int q,int m){
            actor=a;foe=e;ally=t;book=b;skill=i;key=k;quote=q;mode=m;
            infection=m==1?infection(t):null;wound=m==0&&e==null?WOUNDS.get(t):null;
        }
    }
    private static final class Declined extends RuntimeException {
        Declined(){super(null,null,false,false);}
    }
    private ShinjiAllyHealer(){}
    private static ResourceLocation id(Mob a){return BuiltInRegistries.ENTITY_TYPE.getKey(a.getType());}
    static void tick(EntityTickEvent.Post e){
        if((Settings.shinjiCure||Settings.shinjiHealer||Settings.shinjiTriage)
            &&e.getEntity() instanceof ShinjiTanimuraEntity a&&(a.tickCount&15)==0
            &&!tryCure(a))decide(a);
    }
    private static boolean live(Mob a,ServerLevel l){
        return a.level()==l&&l.getEntity(a.getUUID())==a&&a.isAlive()&&!a.isRemoved()&&!a.isNoAi()&&!a.isBaby()
            &&!a.isSleeping()&&!a.isPassenger()&&!a.isVehicle()&&!a.isUsingItem()
            &&!Combat.operatorDisabled(a)&&!Settings.blocked.contains(id(a).toString())
            &&NativeOwnership.confirmedUnowned(a)&&!StockCastOwnership.blocksAci(a)&&!SerpentLance.summoned(a);
    }
    private static boolean actorReady(Mob a){
        return Settings.enabled&&Settings.verifiedDefaults&&!Settings.legacyNativeAdapters
            &&a.getClass()==ShinjiTanimuraEntity.class&&SHINJI.equals(id(a))
            &&(Settings.namespaces.contains("tensura")||Settings.entities.contains(SHINJI.toString()))
            &&a.level() instanceof ServerLevel l&&l.getServer().isSameThread()&&a.getTeam()!=null
            &&a.getHealth()>=a.getMaxHealth()*.95F&&live(a,l)
            &&VerifiedLanes.pinnedCore()&&OfflinePackProjectileProfile.matches();
    }
    private static boolean idle(Mob a){
        return a.getTarget()==null&&Combat.currentHostile(a)==null
            &&!a.getBrain().checkMemory(MemoryModuleType.ATTACK_TARGET,MemoryStatus.VALUE_PRESENT)
            &&!a.isAggressive();
    }
    private static boolean combat(Mob a,Mob foe){
        if(!actorReady(a))return false;
        if(foe==null)return Settings.shinjiTriage&&idle(a);
        return Settings.shinjiHealer&&live(foe,(ServerLevel)a.level())
            &&id(foe).getNamespace().equals("minecraft")&&a.getTarget()==foe&&Combat.currentHostile(a)==foe
            &&a.distanceToSqr(foe)<=144&&VerifiedLanes.fieldOpponent(a,foe);
    }
    private static boolean knight(Mob t){return t.getClass()==FalmuthKnightEntity.class&&KNIGHT.equals(id(t));}
    private static boolean folgen(Mob t){return t.getClass()==FolgenEntity.class&&FOLGEN.equals(id(t));}
    static void injured(LivingDamageEvent.Post e){
        if(!Settings.enabled||!Settings.shinjiTriage||!Settings.verifiedDefaults||Settings.legacyNativeAdapters
            ||!(e.getEntity() instanceof Mob t)||!knight(t)&&!folgen(t)||t.getTeam()==null
            ||!(t.level() instanceof ServerLevel l)||!l.getServer().isSameThread()
            ||!Float.isFinite(e.getNewDamage())||e.getNewDamage()<=0
            ||!VerifiedLanes.pinnedCore()||!OfflinePackProjectileProfile.matches())return;
        WOUNDS.remove(t);
        var source=e.getSource();
        if(!(source.getEntity() instanceof Mob previous)||source.getDirectEntity()!=previous
            ||!source.is(DamageTypes.MOB_ATTACK)||!(previous instanceof Enemy)||previous instanceof NeutralMob
            ||!id(previous).getNamespace().equals("minecraft")||previous.getTarget()!=t||!t.canAttack(previous)
            ||!live(t,l)||!live(previous,l))return;
        WOUNDS.put(t,new Wound(new WeakReference<>(previous),l.getGameTime()));
    }
    private static boolean recentEndedPveFight(Mob a,Mob t){
        var wound=WOUNDS.get(t);
        if(wound==null)return false;
        var previous=wound.attacker.get();
        long age=a.level().getGameTime()-wound.instant;
        return age>=0&&age<=RECENT_WOUND_TICKS&&previous!=null&&previous.isDeadOrDying()
            &&previous.level()==a.level()&&!t.isAlliedTo(previous)&&!previous.isAlliedTo(t);
    }
    private static boolean recipient(Mob a,Mob foe,Mob t){
        boolean knight=knight(t);
        boolean folgen=folgen(t);
        if(foe==null){
            if(!Settings.shinjiTriage||!knight&&!folgen||t.isShiftKeyDown()||!idle(t)||!recentEndedPveFight(a,t)
                ||!(t.getHealth()<t.getMaxHealth()*.9F)||t.getMaxHealth()-t.getHealth()<12)return false;
        }else if(!knight||t.getTarget()!=foe||!t.canAttack(foe)||!Combat.stillTargets(t,foe)
                ||!(t.getHealth()<t.getMaxHealth()*.7F))return false;
        return t.getTeam()!=null&&t.getTeam()==a.getTeam()&&a.isAlliedTo(t)&&t.isAlliedTo(a)
            &&t!=a&&t!=foe&&a.distanceToSqr(t)<=CHOSEN_RANGE*CHOSEN_RANGE&&a.hasLineOfSight(t)
            &&live(t,(ServerLevel)a.level())&&t.getHealth()>0
            &&!t.hasEffect(TensuraMobEffects.getReference(TensuraMobEffects.INFECTION))
            &&!SkillUtils.shouldCancelHealing(t)&&t.getMaxHealth()==EffectStorage.getSeveranceMaxHealth(t);
    }
    private static MobEffectInstance infection(Mob t){
        return t.getEffect(TensuraMobEffects.getReference(TensuraMobEffects.INFECTION));
    }
    private static boolean cureRecipient(Mob a,Mob t){
        var effect=infection(t);
        return (knight(t)||folgen(t))&&t!=a&&t.getTeam()!=null&&t.getTeam()==a.getTeam()
            &&a.isAlliedTo(t)&&t.isAlliedTo(a)&&a.distanceToSqr(t)<=CHOSEN_RANGE*CHOSEN_RANGE
            &&a.hasLineOfSight(t)&&live(t,(ServerLevel)a.level())&&idle(t)&&!t.isShiftKeyDown()
            &&t.getHealth()>0&&effect!=null&&(effect.isInfiniteDuration()||effect.getDuration()>=8)
            &&PAID_CURES.get(t)!=effect;
    }
    private static boolean cureContext(Mob a){
        return Settings.shinjiCure&&actorReady(a)&&idle(a)&&!a.isShiftKeyDown()&&infection(a)==null;
    }
    private static boolean cureReady(Frame f){
        var a=f.actor;var i=f.skill;
        if(!cureContext(a)||!cureRecipient(a,f.ally)||infection(f.ally)!=f.infection
            ||f.book.getSkill(ID).orElse(null)!=i||i.getSkill().getClass()!=HealerSkill.class||i.getModes()!=3
            ||i.isTemporarySkill()||i.shouldRemove()||i.isToggled()||!Double.isFinite(i.getMastery())
            ||i.getMastery()<0||i.isMastered(a)||i.onCoolDown(1)||!i.canInteractSkill(a)
            ||!i.canActivateSkill(a,1)||!f.book.getHeldSkills().isEmpty()||a.hasInfiniteMaterials())return false;
        var en=TensuraStorages.getExistenceFrom(a);
        var skill=(HealerSkill)i.getSkill();
        return en!=null&&Double.isFinite(en.getMagicule())&&en.getMagicule()>=200
            &&en.getHarvestTick()<=0&&en.getHarvestGiftTick()<=0
            &&skill.getMagiculeCost(a,i,1)==200&&skill.getAuraCost(a,i,1)==0;
    }
    private static boolean tryCure(Mob a){
        if(FRAME.get()!=null||!cureContext(a))return false;
        var l=(ServerLevel)a.level();
        var t=l.getEntitiesOfClass(Mob.class,a.getBoundingBox().inflate(CHOSEN_RANGE),m->cureRecipient(a,m))
            .stream().min(Comparator.<Mob>comparingDouble(a::distanceToSqr).thenComparing(Mob::getUUID)).orElse(null);
        if(t==null)return false;
        var book=SkillAPI.getSkillsFrom(a);
        var i=book==null?null:book.getSkill(ID).orElse(null);
        if(i==null||i.getSkill().getClass()!=HealerSkill.class)return false;
        // Respect any external Healer slot, regardless of its mode.
        var abilities=TensuraStorages.getAbilityFrom(a);
        if(abilities.getAbilitySlots(abilities.getActivePreset()).stream().anyMatch(x->x.getSkill()==i.getSkill()))return false;
        var slot=NativeSlot.choose(a,i,1,true);
        if(slot==null||!slot.temporary())return false;
        var f=new Frame(a,null,t,book,i,slot.index(),200,1);
        if(!cureReady(f))return false;
        perform(f,slot);
        return true; // Do not queue another ability in a tick where a cure was attempted.
    }
    private static int quote(Mob t){
        float loss=t.getMaxHealth()-t.getHealth();
        return Float.isFinite(loss)&&loss>=4&&loss<=100?(int)(loss*COST_PER_HP):-1;
    }
    private static boolean ready(Frame f){
        var a=f.actor; var foe=f.foe; var t=f.ally; var i=f.skill;var book=f.book;
        if(!combat(a,foe)||!recipient(a,foe,t)||foe==null&&(f.wound==null||WOUNDS.get(t)!=f.wound)||f.quote<=0||quote(t)!=f.quote||book.getSkill(ID).orElse(null)!=i
            ||i.getSkill().getClass()!=HealerSkill.class||i.getModes()!=3||i.isTemporarySkill()||i.shouldRemove()
            ||i.isToggled()||!Double.isFinite(i.getMastery())||i.getMastery()<0||i.isMastered(a)
            ||i.onCoolDown(0)||!i.canInteractSkill(a)||!i.canActivateSkill(a,0)||!book.getHeldSkills().isEmpty())return false;
        var cfg=ConfigRegistry.getConfig(UniqueSkillConfig.class).Healer;var en=TensuraStorages.getExistenceFrom(a);
        double nextGain=a.getAttributeValue(TensuraAttributes.ABILITY_MASTERY_GAIN);
        return cfg!=null&&cfg.magiculeCostHP==COST_PER_HP&&cfg.cooldown==5
            &&Double.isFinite(nextGain)&&nextGain>=0&&i.getMastery()+nextGain+4<i.getMaxMastery()
            &&en!=null&&Double.isFinite(en.getMagicule())&&en.getMagicule()>=f.quote
            &&en.getHarvestTick()<=0&&en.getHarvestGiftTick()<=0&&((HealerSkill)i.getSkill()).getAuraCost(a,i,0)==0;
    }
    private static void decide(Mob a){
        if(FRAME.get()!=null||a.isShiftKeyDown())return;
        var target=a.getTarget();
        if(target!=null&&!(target instanceof Mob))return;
        var foe=(Mob)target;
        if(!combat(a,foe))return;
        var l=(ServerLevel)a.level();
        var box=a.getBoundingBox().inflate(CHOSEN_RANGE);
        var candidates=l.getEntitiesOfClass(FalmuthKnightEntity.class,box,t->recipient(a,foe,t)).stream().map(t->(Mob)t);
        var distance=Comparator.<Mob>comparingDouble(a::distanceToSqr);
        var order=foe==null?Comparator.<Mob>comparingDouble(t->t.getHealth()/t.getMaxHealth()).thenComparing(distance):distance;
        var ally=candidates.filter(t->quote(t)>0).min(order.thenComparing(Mob::getUUID)).orElse(null);
        if(ally==null)return;
        var book=SkillAPI.getSkillsFrom(a);
        var i=book==null?null:book.getSkill(ID).orElse(null);
        if(i==null||i.getSkill().getClass()!=HealerSkill.class)return;
        var slot=NativeSlot.choose(a,i,0,true);
        if(slot==null||!slot.temporary())return;
        var f=new Frame(a,foe,ally,book,i,slot.index(),quote(ally),0);
        if(ready(f))perform(f,slot);
    }
    private static boolean current(Frame f){return f.mode==1?cureReady(f):ready(f);}
    private static boolean nativeSlot(Frame f){
        return TensuraStorages.getAbilityFrom(f.actor).isAbilityInActivePreset(f.key,f.skill.getSkill(),f.mode);
    }
    private static void perform(Frame f,NativeSlot slot){
        var a=f.actor;var i=f.skill;var ally=f.ally;
        float yaw=a.getYRot(),pitch=a.getXRot(),head=a.getYHeadRot();
        a.lookAt(EntityAnchorArgument.Anchor.EYES,ally.getBoundingBox().getCenter());a.setYHeadRot(a.getYRot());
        float castingYaw=a.getYRot(),castingPitch=a.getXRot(),castingHead=a.getYHeadRot();
        FRAME.set(f);
        try {
            if(ObjectSelectionHelper.getTargetingEntity(a,REACH,false)!=ally)return;
            if(f.mode==0)a.setShiftKeyDown(true); // Native mode 0 only targets others on the sneak path.
            slot.perform(a,i,f.mode,()->current(f)&&f.book.startHoldSkill(i,slot.index(),f.mode));
        }finally{
            FRAME.remove();
            if(f.mode==0&&a.isShiftKeyDown())a.setShiftKeyDown(false);
            if(a.getYRot()==castingYaw&&a.getXRot()==castingPitch&&a.getYHeadRot()==castingHead){
                a.setYRot(yaw);a.setXRot(pitch);a.setYHeadRot(head);
            }
            var held=f.book.getHeldSkills().iterator();
            while(held.hasNext())if(held.next().matches(i.getSkill(),f.mode,slot.index())){
                held.remove();i.getSkill().removeAttributeModifiers(i,a,f.mode);
            }
        }
    }
    public static boolean scoped(LivingEntity a){var f=FRAME.get();return f!=null&&f.actor==a;}
    public static boolean store(LivingEntity a,ManasSkillInstance i,int key,int mode,BooleanSupplier orig){
        var f=FRAME.get();
        if(f==null||f.actor!=a||f.storing||f.skill!=i||f.key!=key||mode!=f.mode)return false;
        f.storing=true;
        try{return orig.getAsBoolean()&&f.entered&&f.targetRead&&(mode==0||f.paid&&f.branchRead);}catch(Declined expected){return false;}
        finally{if(f.targetRead&&f.wound!=null)WOUNDS.remove(f.ally,f.wound);}
    }
    public static void press(LivingEntity a,ManasSkillInstance i,int key,int mode,Runnable orig){
        var f=FRAME.get();
        if(f==null||f.actor!=a||!f.storing||f.entered||f.skill!=i||f.key!=key||mode!=f.mode||(mode==0&&!a.isShiftKeyDown())
            ||!current(f)||mode==1&&!nativeSlot(f)||ObjectSelectionHelper.getTargetingEntity(a,REACH,false)!=f.ally)throw new Declined();
        f.entered=true;
        orig.run();
    }
    public static LivingEntity nativeTarget(LivingEntity a,double range,boolean alternative,ManasSkillInstance i,int mode,Supplier<LivingEntity> orig){
        var f=FRAME.get();
        if(f==null||f.actor!=a)return orig.get();
        if(!f.entered||f.targetRead||a!=f.actor||i!=f.skill||mode!=f.mode||range!=REACH||alternative||!current(f)||mode==1&&!nativeSlot(f))throw new Declined();
        var selected=orig.get();
        // Returning null here would invoke native self-heal. Abort before mastery, cooldown or cost instead.
        if(selected!=f.ally)throw new Declined();
        f.targetRead=true;
        return selected;
    }
    public static boolean nativeCureEnergy(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier orig){
        var f=FRAME.get();
        if(f==null||f.actor!=a||f.mode!=1)return orig.getAsBoolean();
        if(!f.entered||!f.targetRead||f.paid||i!=f.skill||mode!=1||!cureReady(f)||!nativeSlot(f)
            ||ObjectSelectionHelper.getTargetingEntity(a,REACH,false)!=f.ally)throw new Declined();
        boolean insufficient=orig.getAsBoolean(); // The native helper, not ACI, makes the debit.
        f.paid=!insufficient;
        return insufficient;
    }
    public static boolean nativeCureBranch(LivingEntity recipient,LivingEntity actor,ManasSkillInstance i,
                                           int mode,boolean infectionCheck,BooleanSupplier orig){
        var f=FRAME.get();
        if(f==null||f.actor!=actor||f.mode!=1)return orig.getAsBoolean();
        // Never allow the false (apply-Infection) branch, even if something changes during native debit.
        if(!f.paid||f.branchRead||f.ally!=recipient||i!=f.skill||mode!=1||!infectionCheck
            ||!cureContext(f.actor)||!cureRecipient(f.actor,f.ally)||!nativeSlot(f)
            ||infection(f.ally)!=f.infection
            ||ObjectSelectionHelper.getTargetingEntity(actor,REACH,false)!=recipient
            ||!orig.getAsBoolean())throw new Declined();
        f.branchRead=true;
        PAID_CURES.put(f.ally,f.infection);
        return true;
    }
}
