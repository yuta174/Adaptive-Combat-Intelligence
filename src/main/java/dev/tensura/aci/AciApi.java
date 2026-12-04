package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.*;
import net.minecraft.world.entity.*;
import net.minecraft.resources.ResourceLocation;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/** Experimental API: register during mod setup. Adapters describe native release-driven, single-target spells only. */
public final class AciApi {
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
    static List<Adapter> adapters(ManasSkillInstance i){if(i.getSkillId()==null)return List.of();Adapter a=CUSTOM.get(i.getSkillId());if(a!=null)return List.of(a);Adapter nativeAdapter=NativeAdapters.get(i);if(nativeAdapter!=null)return List.of(nativeAdapter);var advanced=AdvancedAdapters.get(i);if(!advanced.isEmpty())return advanced;var optional=NightmaresSupport.get(i);if(!optional.isEmpty())return optional;var lances=NightmaresLances.get(i);if(!lances.isEmpty())return lances;var hammers=NightmaresHammers.get(i);if(!hammers.isEmpty())return hammers;var floors=NightmaresFloors.get(i);if(!floors.isEmpty())return floors;var cannons=NightmaresCannons.get(i);if(!cannons.isEmpty())return cannons;var geysers=NightmaresGeysers.get(i);if(!geysers.isEmpty())return geysers;var bows=NightmaresBows.get(i);if(!bows.isEmpty())return bows;var blades=NightmaresBlades.get(i);if(!blades.isEmpty())return blades;var saucers=NightmaresSaucers.get(i);if(!saucers.isEmpty())return saucers;var prisons=NightmaresPrisons.get(i);if(!prisons.isEmpty())return prisons;var ramparts=NightmaresRamparts.get(i);if(!ramparts.isEmpty())return ramparts;var unlimited=NightmaresUnlimited.get(i);if(!unlimited.isEmpty())return unlimited;var grapples=NightmaresGrapples.get(i);return grapples.isEmpty()?UltimateAdapters.get(i):grapples;}
    public static List<Integer> supportedModes(ManasSkillInstance i){return adapters(i).stream().map(Adapter::mode).distinct().toList();}
    public static List<ResourceLocation> recognized(LivingEntity entity){
        var storage=SkillAPI.getSkillsFrom(entity); if(storage==null)return List.of();
        return storage.getLearnedSkills().stream().map(ManasSkillInstance::getSkillId).filter(Objects::nonNull).sorted(Comparator.comparing(Object::toString)).toList();
    }
    public static boolean supports(ManasSkillInstance i){return !adapters(i).isEmpty();}
    public static boolean supportsToggle(ManasSkillInstance i){return ExtraToggles.supported(i);}
    private AciApi(){}
}
