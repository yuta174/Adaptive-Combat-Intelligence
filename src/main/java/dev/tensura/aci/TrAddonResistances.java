package dev.tensura.aci;

import dev.architectury.event.EventResult;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.manascore.skill.impl.SkillStorage;
import io.github.manasmods.tensura.ability.skill.resist.*;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import java.lang.ref.WeakReference;
import java.util.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Zombie;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/** Source draft. Toggle the inherited ResistSkill damage gate only. Never press, slot,
 * hold, reflect, synthesize damage events or replace the provider's damage calculation. */
public final class TrAddonResistances {
    private TrAddonResistances(){}
    private static final String TAG="tensura_aci_resistance_lease";
    private enum Route {
        SHELL("refractive_shell","intrinsic.RefractiveShellSkill",1),
        CORE("resonant_core","unique.ResonantCoreSkill",2),
        ABNORMAL_CONDITION_NULLIFICATION("abnormal_condition_nullification",AbnormalConditionNullification.class,true),
        COLD_NULLIFICATION("cold_nullification",ColdNullification.class,true),
        CORROSION_NULLIFICATION("corrosion_nullification",CorrosionNullification.class,true),
        DARKNESS_ATTACK_NULLIFICATION("darkness_attack_nullification",DarknessAttackNullification.class,true),
        EARTH_ATTACK_NULLIFICATION("earth_attack_nullification",EarthAttackNullification.class,true),
        ELECTRICITY_NULLIFICATION("electricity_nullification",ElectricityNullification.class,true),
        FLAME_ATTACK_NULLIFICATION("flame_attack_nullification",FireAttackNullification.class,true),
        GRAVITY_ATTACK_NULLIFICATION("gravity_attack_nullification",GravityAttackNullification.class,true),
        HEAT_NULLIFICATION("heat_nullification",HeatNullification.class,true),
        HOLY_ATTACK_NULLIFICATION("holy_attack_nullification",HolyAttackNullification.class,true),
        LIGHT_ATTACK_NULLIFICATION("light_attack_nullification",LightAttackNullification.class,true),
        MAGIC_NULLIFICATION("magic_nullification",MagicNullification.class,true),
        PARALYSIS_NULLIFICATION("paralysis_nullification",ParalysisNullification.class,true),
        PHYSICAL_ATTACK_NULLIFICATION("physical_attack_nullification",PhysicalAttackNullification.class,true),
        PIERCE_NULLIFICATION("pierce_nullification",PierceNullification.class,true),
        POISON_NULLIFICATION("poison_nullification",PoisonNullification.class,true),
        SPATIAL_ATTACK_NULLIFICATION("spatial_attack_nullification",SpatialAttackNullification.class,true),
        SPIRITUAL_ATTACK_NULLIFICATION("spiritual_attack_nullification",SpiritualAttackNullification.class,true),
        THERMAL_FLUCTUATION_NULLIFICATION("thermal_fluctuation_nullification",ThermalFluctuationNullification.class,true),
        WATER_ATTACK_NULLIFICATION("water_attack_nullification",WaterAttackNullification.class,true),
        WIND_ATTACK_NULLIFICATION("wind_attack_nullification",WindAttackNullification.class,true),
        ABNORMAL_CONDITION_RESISTANCE("abnormal_condition_resistance",AbnormalConditionResistance.class,false),
        COLD_RESISTANCE("cold_resistance",ColdResistance.class,false),
        CORROSION_RESISTANCE("corrosion_resistance",CorrosionResistance.class,false),
        DARKNESS_ATTACK_RESISTANCE("darkness_attack_resistance",DarknessAttackResistance.class,false),
        EARTH_ATTACK_RESISTANCE("earth_attack_resistance",EarthAttackResistance.class,false),
        ELECTRICITY_RESISTANCE("electricity_resistance",ElectricityResistance.class,false),
        FLAME_ATTACK_RESISTANCE("flame_attack_resistance",FireAttackResistance.class,false),
        GRAVITY_ATTACK_RESISTANCE("gravity_attack_resistance",GravityAttackResistance.class,false),
        HEAT_RESISTANCE("heat_resistance",HeatResistance.class,false),
        HOLY_ATTACK_RESISTANCE("holy_attack_resistance",HolyAttackResistance.class,false),
        LIGHT_ATTACK_RESISTANCE("light_attack_resistance",LightAttackResistance.class,false),
        MAGIC_RESISTANCE("magic_resistance",MagicResistance.class,false),
        PARALYSIS_RESISTANCE("paralysis_resistance",ParalysisResistanceSkill.class,false),
        PHYSICAL_ATTACK_RESISTANCE("physical_attack_resistance",PhysicalAttackResistance.class,false),
        PIERCE_RESISTANCE("pierce_resistance",PierceResistance.class,false),
        POISON_RESISTANCE("poison_resistance",PoisonResistance.class,false),
        SPATIAL_ATTACK_RESISTANCE("spatial_attack_resistance",SpatialAttackResistance.class,false),
        SPIRITUAL_ATTACK_RESISTANCE("spiritual_attack_resistance",SpiritualAttackResistance.class,false),
        THERMAL_FLUCTUATION_RESISTANCE("thermal_fluctuation_resistance",ThermalFluctuationResistance.class,false),
        WATER_ATTACK_RESISTANCE("water_attack_resistance",WaterAttackResistance.class,false),
        WIND_ATTACK_RESISTANCE("wind_attack_resistance",WindAttackResistance.class,false);
        final ResourceLocation id;
        final String impl;
        final int modes;
        final boolean base, nullification;
        Route(String path,Class<? extends ResistSkill> type,boolean nullification){
            this.id=ResourceLocation.fromNamespaceAndPath("tensura",path);
            this.impl=type.getName();
            this.modes=1;
            this.base=true;
            this.nullification=nullification;
        }
        boolean enabled(){
            return base ? Settings.baseResistanceResponses : Settings.trAddonResistances;
        }
        Route(String path,String name,int modes){
            this.id=ResourceLocation.fromNamespaceAndPath("traddon",path);
            this.impl="com.github.dominickwd04.traddon.ability.skill."+name;
            this.modes=modes;
            this.base=false;
            this.nullification=false;
        }
        boolean matches(ManasSkillInstance i){
            return i!=null&&id.equals(i.getSkillId())&&i.getSkill() instanceof ResistSkill
                &&impl.equals(i.getSkill().getClass().getName())&&i.getModes()==modes;
        }
    }
    private static final Route[] ROUTES=Route.values();
    // Only concrete, public provider overrides expose these exact immunity lists.
    // Never clear effects here. ResistSkill.onToggleOn owns the removal.
    private static boolean cleansable(Mob a,ManasSkillInstance i,Route r){
        if(a.getActiveEffects().isEmpty())return false;
        List<net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect>> effects=switch(r){
            case ABNORMAL_CONDITION_NULLIFICATION -> ((AbnormalConditionNullification)i.getSkill()).getImmuneEffects(i,a);
            case ABNORMAL_CONDITION_RESISTANCE -> ((AbnormalConditionResistance)i.getSkill()).getImmuneEffects(i,a);
            case COLD_NULLIFICATION -> ((ColdNullification)i.getSkill()).getImmuneEffects(i,a);
            case COLD_RESISTANCE -> ((ColdResistance)i.getSkill()).getImmuneEffects(i,a);
            case CORROSION_NULLIFICATION -> ((CorrosionNullification)i.getSkill()).getImmuneEffects(i,a);
            case CORROSION_RESISTANCE -> ((CorrosionResistance)i.getSkill()).getImmuneEffects(i,a);
            case GRAVITY_ATTACK_NULLIFICATION -> ((GravityAttackNullification)i.getSkill()).getImmuneEffects(i,a);
            case GRAVITY_ATTACK_RESISTANCE -> ((GravityAttackResistance)i.getSkill()).getImmuneEffects(i,a);
            case PARALYSIS_NULLIFICATION -> ((ParalysisNullification)i.getSkill()).getImmuneEffects(i,a);
            case PARALYSIS_RESISTANCE -> ((ParalysisResistanceSkill)i.getSkill()).getImmuneEffects(i,a);
            case POISON_NULLIFICATION -> ((PoisonNullification)i.getSkill()).getImmuneEffects(i,a);
            case POISON_RESISTANCE -> ((PoisonResistance)i.getSkill()).getImmuneEffects(i,a);
            case SPIRITUAL_ATTACK_NULLIFICATION -> ((SpiritualAttackNullification)i.getSkill()).getImmuneEffects(i,a);
            case THERMAL_FLUCTUATION_NULLIFICATION -> ((ThermalFluctuationNullification)i.getSkill()).getImmuneEffects(i,a);
            case THERMAL_FLUCTUATION_RESISTANCE -> ((ThermalFluctuationResistance)i.getSkill()).getImmuneEffects(i,a);
            default -> List.of();
        };
        return effects.stream().anyMatch(a::hasEffect);
    }

    private record Lease(Route route,WeakReference<Mob> foe,WeakReference<ManasSkillInstance> skill,long until){}
    private static final Map<Mob,Lease> ACTIVE=new WeakHashMap<>();
    private static final Map<Mob,Long> NEXT=new WeakHashMap<>();
    private static final ThreadLocal<ManasSkillInstance> SETTING=new ThreadLocal<>();

    private static boolean allowed(Mob a,Mob t,SkillStorage b,ManasSkillInstance i,Route r){
        return Settings.enabled&&Settings.verifiedDefaults&&r.enabled()&&!Settings.legacyNativeAdapters
            &&(r.base ? VerifiedLanes.resistanceProfile() :
                OfflinePackProjectileProfile.matches()&&StockCastOwnership.pinnedPair())
            &&a.getClass()==GoblinEntity.class&&t!=null
            &&(r.base ? Combat.ordinaryMovementMob(t)&&a.canAttack(t)&&t.canAttack(a) : t.getClass()==Zombie.class)
            &&a.level() instanceof ServerLevel l&&t.level()==l&&l.getServer().isSameThread()
            &&l.getEntity(a.getUUID())==a&&l.getEntity(t.getUUID())==t
            &&a.getTarget()==t&&t.getTarget()==a&&a.isAlive()&&t.isAlive()&&!a.isBaby()&&!t.isBaby()
            &&!a.isNoAi()&&!t.isNoAi()&&!a.isSleeping()&&!a.isUsingItem()&&!a.isShiftKeyDown()
            &&!a.isPassenger()&&!a.isVehicle()&&!t.isPassenger()&&!t.isVehicle()
            &&l.getNearestPlayer(a,48)==null&&a.hasLineOfSight(t)&&a.distanceToSqr(t)<=144
            &&Combat.eligibleBaseDelayedAttack(a,t)&&Combat.ordinaryMovementMob(a)
            &&!NativeOrigins.changing(a)&&!StockCastOwnership.blocksAci(a)
            &&!SerpentLance.summoned(a)&&!SerpentLance.summoned(t)
            &&NativeOwnership.confirmedUnowned(a)&&NativeOwnership.confirmedUnowned(t)
            &&NativeOwnership.singleOwnerLane(a,t,null)&&SkillAPI.getSkillsFrom(a)==b
            &&b.getSkill(r.id).orElse(null)==i&&r.matches(i)&&!i.shouldRemove()&&!i.isTemporarySkill()&&!i.isSubInstance()
            &&i.getMastery()>=0&&b.getHeldSkills().isEmpty()&&!DragonForceModes.carrying(a)
            &&(!(r.nullification||r==Route.CORE)||!ResistSkill.isNullificationDisabled(l));
    }

    private static boolean ready(Mob a,Mob t,SkillStorage b,ManasSkillInstance i,Route r){
        if(!allowed(a,t,b,i,r)||a.getPersistentData().contains(TAG)||i.isToggled()||i.onCoolDown(0)
            ||!i.canInteractSkill(a)||!i.canBeToggled(a)||!i.canActivateSkill(a,0)
            ||i.getTag()!=null&&i.getTag().contains(TAG))return false;
        var hit=a.getLastDamageSource();
        if(r.base){
            if(b.getLearnedSkills().stream().noneMatch(k->k==i))return false;
            if(cleansable(a,i,r))return true;
            int age=a.tickCount-a.getLastHurtByMobTimestamp();
            if(age<0||age>30||hit==null||hit.getEntity()!=t||a.getLastHurtByMob()!=t)return false;
            var nativeRule=(ResistSkill)i.getSkill();
            if(nativeRule.isResistanceBypass(hit)||nativeRule.isNullificationBypass(hit)
                ||!nativeRule.isDamageResisted(a,hit,i))return false;
            // Do not pile a second toggle on top of an already active matching defense.
            for(var other:ROUTES){
                if(other==r)continue;
                var active=b.getSkill(other.id).orElse(null);
                if(other.matches(active)&&active.isToggled()&&((ResistSkill)active.getSkill()).isDamageResisted(a,hit,active))return false;
            }
            return true;
        }
        return hit!=null&&hit.getEntity()==t&&a.getLastHurtByMob()==t
            &&((ResistSkill)i.getSkill()).isDamageResisted(a,hit,i);
    }

    static boolean start(Mob a,LivingEntity enemy,SkillStorage b){
        if((!Settings.trAddonResistances&&!Settings.baseResistanceResponses)||a.getClass()!=GoblinEntity.class||!(enemy instanceof Mob t)
            ||SETTING.get()!=null||ACTIVE.containsKey(a)||a.level().getGameTime()<NEXT.getOrDefault(a,0L))return false;
        for(var r:ROUTES){
            if(!r.enabled())continue;
            var i=b.getSkill(r.id).orElse(null);
            if(i==null||!ready(a,t,b,i,r))continue;
            long now=a.level().getGameTime();
            NEXT.put(a,now+120);
            try{
                return ExtraToggles.change(a,b,i,true,()->{
                    if(!ready(a,t,b,i,r))return false;
                    a.getPersistentData().putString(TAG,r.id.toString());
                    i.getOrCreateTag().putUUID(TAG,a.getUUID());
                    ACTIVE.put(a,new Lease(r,new WeakReference<>(t),new WeakReference<>(i),now+60));
                    SETTING.set(i);
                    return true;
                });
            }finally{SETTING.remove();}
        }
        return false;
    }

    // Consume the exemption at the first setter so a reentrant provider change disowns the lease.
    public static void noticeSetter(ManasSkillInstance i,boolean on){
        if(SETTING.get()==i){SETTING.remove();return;}
        if(i.getTag()!=null&&i.getTag().hasUUID(TAG))i.getTag().remove(TAG);
    }
    private static void review(Mob a,boolean force){
        var data=a.getPersistentData();
        if(!data.contains(TAG)||!(a.level() instanceof ServerLevel l)||!l.getServer().isSameThread())return;
        var b=SkillAPI.getSkillsFrom(a);
        if(b==null)return;
        var lease=ACTIVE.get(a);
        for(var r:ROUTES){
            if(!data.getString(TAG).equals(r.id.toString()))continue;
            var i=b.getSkill(r.id).orElse(null);
            boolean ours=r.matches(i)&&i.getTag()!=null&&i.getTag().hasUUID(TAG)&&a.getUUID().equals(i.getTag().getUUID(TAG))
                &&(lease==null||lease.skill.get()==i&&lease.route==r);
            if(ours&&!force&&lease!=null&&i.isToggled()&&l.getGameTime()<lease.until&&allowed(a,lease.foe.get(),b,i,r))return;
            ACTIVE.remove(a);
            data.remove(TAG);
            if(!ours)return;
            i.getOrCreateTag().remove(TAG);
            if(i.isToggled()){
                i.setToggled(false);
                i.onToggleOff(a);
            }
            b.checkAndMarkDirty(i);
            return;
        }
    }
    static void pre(EntityTickEvent.Pre e){if(e.getEntity() instanceof Mob a&&a.getClass()==GoblinEntity.class)review(a,false);}
    static void join(EntityJoinLevelEvent e){if(e.getEntity() instanceof Mob a&&a.getClass()==GoblinEntity.class)review(a,true);}
    static void leave(EntityLeaveLevelEvent e){
        if(!(e.getEntity() instanceof Mob a)||!(a.level() instanceof ServerLevel))return;
        review(a,true);
        for(var v:new ArrayList<>(ACTIVE.entrySet()))if(v.getKey()!=null&&v.getValue().foe.get()==a)review(v.getKey(),true);
    }
    static void target(LivingChangeTargetEvent e){
        if(e.isCanceled()||!(e.getEntity().level() instanceof ServerLevel l)||!l.getServer().isSameThread()||ACTIVE.isEmpty())return;
        for(var v:new ArrayList<>(ACTIVE.entrySet())){
            var a=v.getKey();var t=v.getValue().foe.get();
            if(a!=null&&(e.getEntity()==a&&e.getNewAboutToBeSetTarget()!=t||e.getEntity()==t&&e.getNewAboutToBeSetTarget()!=a))review(a,true);
        }
    }
    static void register(){
        SkillEvents.REMOVE_SKILL.register((i,e,m)->{
            if(e instanceof Mob a&&i.getTag()!=null&&i.getTag().hasUUID(TAG))review(a,true);
            return EventResult.pass();
        });
    }
}
