package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.*;
import net.minecraft.world.entity.*;
import io.github.manasmods.tensura.ability.magic.Magic;
import net.minecraft.resources.ResourceLocation;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/** Experimental API: register during mod setup. Adapters describe native release-driven, single-target spells only. */
public final class AciApi {
    /** First experimental bridge schema, independent of the ACI build number. */
    public static final int ADDON_BINDING_VERSION = 1;
    /** Only native direct hostile release and native self-healing release are supported. */
    public enum AddonCastFamily { DIRECT_DAMAGE, SELF_HEAL }

    /**
     * Declare one audited native skill mode during common setup. This does not grant skills or enroll entities.
     * Match the dependency version exactly and document any native side effects in the contributing bridge.
     * Delayed callbacks, area effects, player menus, and custom projectile families are not supported here.
     */
    public static boolean registerAddonMagic(int apiVersion, String modId, String exactVersion,
            ResourceLocation skillId, Class<? extends Magic> exactClass, int mode,
            AddonCastFamily family, double range) {
        return AddonBindings.register(apiVersion, modId, exactVersion, skillId, exactClass, mode, family, range);
    }

    public static final int ADDON_ENTITY_VERSION = 1;

    /**
     * Called on the server thread; return true only if no other controller owns this exact skill and mode.
     * Must be cheap, read-only, and fail closed when the other controller's state is unknown.
     */
    @FunctionalInterface
    public interface AddonCastHandoff {
        boolean allows(Mob caster, ResourceLocation skill, int mode);
    }

    /**
     * Declare an owned, non-boss entity type/class during common setup. Requires a separate server opt-in.
     * This grants no skills and does not replace targeting, movement, toggles or progression.
     * Only already-audited synchronous StandardCast modes are eligible; handoff is checked through release.
     */
    public static boolean registerAddonEntity(int apiVersion, String modId, String exactVersion,
            ResourceLocation entityId, Class<? extends Mob> exactClass, AddonCastHandoff handoff) {
        return AddonEntities.register(apiVersion, modId, exactVersion, entityId, exactClass, handoff);
    }

    public enum Role { DAMAGE, CONTROL, HEAL, BUFF }
    public interface Adapter {
        Role role();
        int mode();
        /** Actual target selection, matching the native skill; null means self for HEAL only. */
        LivingEntity select(Mob caster, ManasSkillInstance instance);
        double range(Mob caster, ManasSkillInstance instance);
        int castTicks(Mob caster, ManasSkillInstance instance);
        default boolean eligible(Mob caster, LivingEntity target, ManasSkillInstance instance) {return true;}
        default double priority(){return 50;}
        /** True only for the built-in, explicitly audited projectile adapters. */
        default boolean projectile(){return false;}
        default boolean pressed(){return false;}
        default boolean selfOnly(){return false;}
        /** Self-targeted guard whose native geometry should face an existing hostile target. */
        default boolean faceFoeForSelf(){return false;}
        /** The audited native callback uses alternate input for the owner and neutral input for self. */
        default boolean sneakToHealOwner(){return false;}
        /** Opt-in score hint; never changes native effect. */
        default boolean defensive(){return false;}
        /** Optional score-only estimate for skills with variable costs. Native calls still charge energy. */
        default double estimatedMagiculeCost(Mob caster,LivingEntity target,ManasSkillInstance instance,double nativeCost){return nativeCost;}
        default Boolean observedControl(LivingEntity target){return null;}
    }
    /** Trusted addon extension. Implement only native, mob-compatible evolution; enforce all costs, requirements and transactional safety. No built-in routes. */
    public interface EvolutionAdapter {
        boolean eligible(Mob mob,ManasSkillInstance source,ResourceLocation target);
        boolean evolve(Mob mob,ManasSkillInstance source,ResourceLocation target);
    }
    public static boolean registerEvolution(ResourceLocation source,ResourceLocation target,EvolutionAdapter adapter){return SkillEvolution.register(source,target,adapter);}
    private static final Map<ResourceLocation,Adapter> CUSTOM=new ConcurrentHashMap<>();
    public static boolean register(ResourceLocation id, Adapter adapter){return CUSTOM.putIfAbsent(Objects.requireNonNull(id),Objects.requireNonNull(adapter))==null;}
    static List<Adapter> adapters(ManasSkillInstance i) {
        var nativeOrLegacy = existingAdapters(i);
        if (Settings.reactiveWards && ReactiveWard.matches(i) && !CUSTOM.containsKey(i.getSkillId())) {
            // Retain the existing combined adapter when separately opted in.
            if (nativeOrLegacy.isEmpty()) return List.of(ReactiveWard.MAGIC, ReactiveWard.PHYSICAL);
            if (nativeOrLegacy.size()==1 && nativeOrLegacy.get(0)==NativeCombatArts.adapter(i))
                return List.of(nativeOrLegacy.get(0), ReactiveWard.MAGIC, ReactiveWard.PHYSICAL);
        }
        return nativeOrLegacy.isEmpty() ? AddonBindings.adapters(i) : nativeOrLegacy;
    }
    private static List<Adapter> existingAdapters(ManasSkillInstance i){if(i.getSkillId()==null)return List.of();Adapter a=CUSTOM.get(i.getSkillId());if(a!=null)return List.of(a);if(DemonicPower.matches(i))return List.of(DemonicPower.INPUT);Adapter recovery=NativeRecoveryCast.adapter(i);if(recovery!=null)return List.of(recovery);Adapter mental=NativeMentalCast.adapter(i);if(mental!=null)return List.of(mental);Adapter nativeAdapter=NativeAdapters.get(i);if(nativeAdapter!=null)return List.of(nativeAdapter);var direct=DirectVoiceCannon.adapter(i);if(direct!=null)return List.of(direct);var coercion=DirectCoercion.adapter(i);if(coercion!=null)return List.of(coercion);var breath=FlameBreathChannel.adapter(i);if(breath!=null)return List.of(breath);var selfEffect=NativeSelfEffectPress.adapter(i);if(selfEffect!=null)return List.of(selfEffect);var heavy=HeavySlashPress.adapter(i);if(heavy!=null)return List.of(heavy);var strength=StrengthPress.adapter(i);if(strength!=null)return List.of(strength);var gaze=SnakeEyeChannel.adapter(i);if(gaze!=null)return List.of(gaze);var thread=StickyThreadPress.adapter(i);if(thread!=null)return List.of(thread);var heat=HeatWavePress.adapter(i);if(heat!=null)return List.of(heat);var bolt=BlackLightningPress.adapter(i);if(bolt!=null)return List.of(bolt);var gravity=GravitySelf.adapter(i);if(gravity!=null)return GravityArea.availableStack()?List.of(gravity,GravityArea.ADAPTER):List.of(gravity);var field=ScopedFields.adapter(i);if(field!=null)return List.of(field);var advanced=AdvancedAdapters.get(i);if(!advanced.isEmpty())return advanced;var optional=NightmaresSupport.get(i);if(!optional.isEmpty())return optional;var lances=NightmaresLances.get(i);if(!lances.isEmpty())return lances;var hammers=NightmaresHammers.get(i);if(!hammers.isEmpty())return hammers;var floors=NightmaresFloors.get(i);if(!floors.isEmpty())return floors;var cannons=NightmaresCannons.get(i);if(!cannons.isEmpty())return cannons;var geysers=NightmaresGeysers.get(i);if(!geysers.isEmpty())return geysers;var bows=NightmaresBows.get(i);if(!bows.isEmpty())return bows;var blades=NightmaresBlades.get(i);if(!blades.isEmpty())return blades;var saucers=NightmaresSaucers.get(i);if(!saucers.isEmpty())return saucers;var steel=NightmaresQueuedFields.get(i);if(!steel.isEmpty())return steel;var darts=NightmaresDarts.get(i);if(!darts.isEmpty())return darts;var isolate=NightmaresIsolate.get(i);if(!isolate.isEmpty())return isolate;var roots=NightmaresWoodBind.get(i);if(!roots.isEmpty())return roots;var prisons=NightmaresPrisons.get(i);if(!prisons.isEmpty())return prisons;var ramparts=NightmaresRamparts.get(i);if(!ramparts.isEmpty())return ramparts;var unlimited=NightmaresUnlimited.get(i);if(!unlimited.isEmpty())return unlimited;var grapples=NightmaresGrapples.get(i);return grapples.isEmpty()?UltimateAdapters.get(i):grapples;}
    public static List<Integer> supportedModes(ManasSkillInstance i){return adapters(i).stream().map(Adapter::mode).distinct().toList();}
    public static List<ResourceLocation> recognized(LivingEntity entity){
        var storage=SkillAPI.getSkillsFrom(entity); if(storage==null)return List.of();
        return storage.getLearnedSkills().stream().map(ManasSkillInstance::getSkillId).filter(Objects::nonNull).sorted(Comparator.comparing(Object::toString)).toList();
    }
    public static boolean supports(ManasSkillInstance i){return !adapters(i).isEmpty();}
    /** Exact adapters for genuine melee contacts, not scheduled cast modes or toggles. */
    public static boolean supportsTouch(ManasSkillInstance i){return TouchContact.exact(i);}
    public static boolean supportsToggle(ManasSkillInstance i){return ExtraToggles.supported(i);}
    private AciApi(){}
}
