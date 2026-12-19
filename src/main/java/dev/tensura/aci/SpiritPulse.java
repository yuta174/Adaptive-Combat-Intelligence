package dev.tensura.aci;

import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.skill.ElementalTransformSkill;
import io.github.manasmods.tensura.ability.skill.intrinsic.*;
import io.github.manasmods.tensura.config.ability.skill.IntrinsicSkillConfig;
import io.github.manasmods.tensura.entity.monster.*;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import io.github.manasmods.tensura.storage.TensuraStorages;
import java.util.function.BooleanSupplier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;

/** Restrict a single native transformation tick to an existing mutual fight. */
public final class SpiritPulse {
    private SpiritPulse() {}
    public interface Scoped {}
    static final AciApi.Adapter INPUT = new StandardCast.Profile(AciApi.Role.DAMAGE,0,63,false,false,
        (a,i)->4, (a,i,r)->Combat.currentHostile(a), SpiritPulse::eligible, t->null, false,1);

    private enum Form {
        WIND(WindTransformSkill.class), WATER(WaterTransformSkill.class),
        EARTH(EarthTransformSkill.class), SPACE(SpaceTransformSkill.class),
        DARKNESS(DarknessTransformSkill.class), FLAME(FlameTransformSkill.class),
        LIGHT(LightTransformSkill.class);
        final Class<? extends ElementalTransformSkill> type;
        Form(Class<? extends ElementalTransformSkill> type){this.type=type;}
    }

    static String variant(String id,String type,int modes) {
        if(id==null||modes!=1)return null;
        String name=switch(id){
            case "tensura:wind_transform" -> "Wind";
            case "tensura:water_transform" -> "Water";
            case "tensura:earth_transform" -> "Earth";
            case "tensura:space_transform" -> "Space";
            case "tensura:darkness_transform" -> "Darkness";
            case "tensura:flame_transform" -> "Flame";
            case "tensura:light_transform" -> "Light";
            default -> null;
        };
        return name!=null&&("io.github.manasmods.tensura.ability.skill.intrinsic."+name+"TransformSkill").equals(type)?name:null;
    }

    private static Form form(ManasSkillInstance skill) {
        if(skill.getSkillId()==null||!(skill.getSkill() instanceof Scoped))return null;
        var type=skill.getSkill().getClass();
        String name=variant(skill.getSkillId().toString(),type.getName(),skill.getModes());
        if(name==null)return null;
        Form form=Form.valueOf(name.toUpperCase(java.util.Locale.ROOT));
        return type==form.type?form:null;
    }

    static boolean matches(ManasSkillInstance skill) {
        if(!Settings.spiritPulse&&!Settings.serpentWind&&!Settings.intrinsicPulses&&!Settings.faunaPulses)return false;
        var form=form(skill);
        if(form==null)return false;
        if(Settings.intrinsicPulses&&!Settings.legacyNativeAdapters)return true;
        if(Settings.faunaPulses&&Settings.verifiedDefaults&&!Settings.legacyNativeAdapters&&(form==Form.WIND||form==Form.WATER||form==Form.EARTH||form==Form.SPACE||form==Form.FLAME))return true;
        return switch(form){
            case WIND -> Settings.serpentWind&&!Settings.legacyNativeAdapters;
            case WATER,EARTH,SPACE -> Settings.spiritPulse;
            default -> false;
        };
    }

    private static boolean naturalSpecies(Mob a,ManasSkillInstance i){
        if(i==null)return false;var f=form(i);var c=a.getClass();return f!=null&&(f==Form.WIND&&c==FeatheredSerpentEntity.class||f==Form.WATER&&c==AquaFrogEntity.class||f==Form.EARTH&&(c==BeastGnomeEntity.class||c==WarGnomeEntity.class)||f==Form.SPACE&&c==WingedCatEntity.class||f==Form.FLAME&&c==SalamanderEntity.class);
    }
    static String naturalOwnershipStatus(Mob a,ManasSkillInstance i){
        if(!naturalSpecies(a,i)||!OfflinePackProjectileProfile.matches())return null;
        if(!NativeOwnership.confirmedUnowned(a))return "natural pulse: excludes owned, summoned or tamed casters (a name alone is OK)";
        if(((StockClaimMemory)a).aci$hasSeenStockClaim()||StockCastOwnership.reserved(a))return "natural pulse: reserved for the native controller";
        if(!Settings.enabled||!Settings.faunaPulses||!Settings.verifiedDefaults||Settings.legacyNativeAdapters)return "natural pulse: disabled by ACI settings";
        if(Combat.currentHostile(a) instanceof Mob foe&&!NativeOwnership.confirmedUnowned(foe))return "natural pulse: opponent has ownership or cannot be verified as unowned";
        return "natural pulse: ownership clear; learned skill and combat conditions still apply";
    }
    static boolean natural(Mob a,ManasSkillInstance i){
        if(!Settings.enabled||!Settings.faunaPulses||!Settings.verifiedDefaults||Settings.legacyNativeAdapters
                ||!OfflinePackProjectileProfile.matches()||i==null||i.isTemporarySkill()||i.shouldRemove()||i.isToggled()||!(i.getMastery()>=0)||i.isMastered(a)
                ||a.isBaby()||a.isPassenger()||a.isVehicle()||a.isSleeping()||a.isNoAi()||a.isUsingItem()||a.isShiftKeyDown()
                ||a instanceof net.minecraft.world.entity.TamableAnimal pet&&(pet.isTame()||pet.isOrderedToSit())
                ||Combat.owner(a)!=null||StockCastOwnership.blocksAci(a)||!NativeOwnership.matched())return false;
        if(!naturalSpecies(a,i)||!NativeOwnership.confirmedUnowned(a))return false;
        var store=SkillAPI.getSkillsFrom(a);
        return store!=null&&store.getSkill(i.getSkillId()).orElse(null)==i&&Combat.currentHostile(a) instanceof Mob foe
            &&NativeOwnership.confirmedUnowned(foe)&&Combat.ordinaryMovementMob(foe)&&Combat.stillTargets(a,foe)&&a.hasLineOfSight(foe)&&NativeOwnership.singleOwnerLane(a,foe,null);
    }
    private static boolean eligible(Mob a, LivingEntity t, ManasSkillInstance i) {
        if (t instanceof Mob subject && Settings.faunaPulses && naturalSpecies(a,i) && OfflinePackProjectileProfile.matches()
                && (!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(subject))) return false;
        if (!(t instanceof Mob foe) || !(foe instanceof Enemy)
                || foe instanceof net.minecraft.world.entity.NeutralMob || foe.getTarget()!=a
                || !Combat.ordinaryMovementMob(foe) || Combat.owner(foe)!=null
                || !VerifiedLanes.spiritPulse(a,i) || !Combat.stillTargets(a,t)
                || a.distanceToSqr(t)>16 || i.shouldRemove() || i.onCoolDown(0)
                || a.hasEffect(TensuraMobEffects.getReference(TensuraMobEffects.MAGIC_INTERFERENCE))) return false;
        var s=(ElementalTransformSkill)i.getSkill();
        var cfg=ConfigRegistry.getConfig(IntrinsicSkillConfig.class).ElementalTransform;
        if (cfg.radius!=5 || cfg.damage!=2 || cfg.effectDuration!=160 || cfg.magiculeCost!=30
                || s.getMagiculeCost(a,i,0)!=30 || s.getAuraCost(a,i,0)!=0
                || s.isAlreadyTransformed(a,null)) return false;
        var form=form(i);
        if(form==null)return false;
        boolean extended=VerifiedLanes.extendedSpiritPulse(a,i)||natural(a,i);
        // Keep the previous species-specific lanes separate from the new optional field casters.
        return switch(form){
            case WIND -> (extended||Settings.serpentWind&&a.getClass()==FeatheredSerpentEntity.class)
                &&a.hasLineOfSight(t)&&!t.isInvulnerable()&&t.hurtTime==0
                &&!t.hasEffect(TensuraMobEffects.getReference(TensuraMobEffects.PARALYSIS));
            case WATER -> (extended||Settings.spiritPulse&&a.getClass()==AquaFrogEntity.class)
                &&!t.hasEffect(MobEffects.POISON);
            case EARTH -> (extended||Settings.spiritPulse&&a.getClass()==BeastGnomeEntity.class)
                &&!t.hasEffect(TensuraMobEffects.getReference(TensuraMobEffects.BURDEN));
            case SPACE -> (extended||Settings.spiritPulse&&a.getClass()==WingedCatEntity.class)
                &&!t.hasEffect(MobEffects.WEAKNESS);
            case DARKNESS -> extended&&!t.hasEffect(MobEffects.DARKNESS);
            case LIGHT -> extended&&!t.hasEffect(MobEffects.CONFUSION);
            case FLAME -> extended&&!t.fireImmune()&&!t.isOnFire()&&t.hurtTime==0
                &&(natural(a,i)||!io.github.manasmods.tensura.world.TensuraGameRules.canSkillGrief(a.level()));
        };
    }

    private static final ThreadLocal<Scope> CURRENT=new ThreadLocal<>();
    private enum Route { BASE, SHADOW, STAG }
    private static final class Scope {
        final Combat.FieldInput input;
        final int key;
        final Route route;
        boolean attempted, paid, dispatched;
        Scope(Combat.FieldInput input,int key,Route route){this.input=input;this.key=key;this.route=route;}
        boolean valid() {
            var a=input.actor(); var t=input.target(); var i=input.skill();
            return Settings.enabled && a.isAlive() && !a.isRemoved() && a.level() instanceof ServerLevel level && level.getServer().isSameThread()
                && level.getEntity(a.getUUID())==a && level.getEntity(t.getUUID())==t
                && input.owner()==null
                && SkillAPI.getSkillsFrom(a).getSkill(i.getSkillId()).orElse(null)==i
                && TensuraStorages.getAbilityFrom(a).isAbilityInActivePreset(key,i.getSkill(),0)
                && switch(route){
                    case SHADOW -> ShadowImpPulse.authority(a,t,i);
                    case STAG -> StagLightPulse.authority(a,t,i);
                    case BASE -> Combat.eligibleBaseDelayedAttack(a,t)&&eligible(a,t,i);
                };
        }
    }

    static boolean run(Combat.FieldInput input,int key) {return run(input,key,Route.BASE);}
    static boolean shadowImp(Combat.FieldInput input,int key) {return run(input,key,Route.SHADOW);}
    static boolean stag(Combat.FieldInput input,int key) {return run(input,key,Route.STAG);}
    private static boolean run(Combat.FieldInput input,int key,Route route) {
        if (CURRENT.get()!=null) return false;
        Scope scope=new Scope(input,key,route);
        if (!scope.valid()) return false;
        int max=input.skill().getMaxHeldTime(input.actor());
        if (max!=-1 && max<1) return false;
        CURRENT.set(scope);
        try {
            input.skill().onHeld(input.actor(),0,0);
            return scope.dispatched;
        } finally { CURRENT.remove(); }
    }

    public static boolean outOfEnergy(LivingEntity actor,ManasSkillInstance i,int mode,BooleanSupplier nativeCheck) {
        var s=CURRENT.get();
        if (s==null || actor!=s.input.actor()) return nativeCheck.getAsBoolean();
        if (s.attempted || i!=s.input.skill() || mode!=0 || !s.valid()) return true;
        s.attempted=true;
        s.paid=!nativeCheck.getAsBoolean();
        return !s.paid;
    }

    // Only this admission narrows the native query itself. Preserve every test
    // in the native predicate and do not let a bystander reach source creation.
    public static boolean narrowQuery(LivingEntity actor){
        var s=CURRENT.get();return s!=null&&s.route!=Route.BASE&&s.input.actor()==actor;
    }
    public static boolean narrowTarget(LivingEntity actor,Object victim){
        var s=CURRENT.get();return s!=null&&s.route!=Route.BASE&&s.paid&&s.input.actor()==actor
            &&s.input.target()==victim&&s.valid();
    }

    // Suppress only the block side effect of the particular native contact currently paid
    // and dispatched by ACI; never alter gamerules or unrelated native/user casts.
    public static boolean suppressFireBlock(ManasSkillInstance skill,LivingEntity target){
        var s=CURRENT.get();return s!=null&&s.paid&&s.dispatched&&s.input.skill()==skill
                &&s.input.target()==target&&form(skill)==Form.FLAME;
    }

    public static boolean allow(LivingEntity actor,ManasSkillInstance i,LivingEntity victim,int ticks,int mode) {
        var s=CURRENT.get();
        if (s==null || actor!=s.input.actor()) return true;
        if (!s.paid || s.dispatched || ticks!=0 || mode!=0 || i!=s.input.skill()
                || victim!=s.input.target() || !s.valid()) return false;
        s.dispatched=true;
        return true;
    }
}
