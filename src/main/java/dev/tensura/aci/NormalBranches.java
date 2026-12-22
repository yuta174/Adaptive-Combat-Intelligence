package dev.tensura.aci;

import io.github.manasmods.manascore.race.api.*;
import io.github.manasmods.tensura.race.RaceHelper;
import io.github.manasmods.tensura.race.TensuraRace;
import io.github.manasmods.tensura.race.goblin.GoblinRace;
import io.github.manasmods.tensura.race.goblin.HobgoblinRace;
import io.github.manasmods.tensura.race.template.EvolutionRequirement;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.util.EnergyHelper;
import net.minecraft.resources.ResourceLocation;
import io.github.manasmods.tensura.storage.TensuraStorages;
import net.minecraft.world.entity.Mob;
import net.neoforged.fml.ModList;
import java.util.LinkedHashSet;

/** One provider operation per pass. Never simulate naming or awakening. */
final class NormalBranches {
    private static final ResourceLocation GOBLIN=ResourceLocation.parse("tensura:goblin"),
        HOBGOBLIN=ResourceLocation.parse("tensura:hobgoblin");

    private static boolean goblinBoundary(Mob actor,ManasRaceInstance current,TensuraRace branch){
        if(actor.getClass()!=GoblinEntity.class || !GOBLIN.equals(current.getRaceId())
                || !HOBGOBLIN.equals(branch.getRegistryName()))return true;
        if(current.getRace().getClass()!=GoblinRace.class || branch.getClass()!=HobgoblinRace.class
                || ((GoblinEntity)actor).isHobgoblin())return false;
        var requirements=branch.getEvolutionRequirements(current,actor);
        if(requirements==null || requirements.size()!=1)return false;
        var requirement=requirements.keySet().iterator().next();
        if(requirement.getClass()!=EvolutionRequirement.EPRequirement.class)return false;
        double minimum=((EvolutionRequirement.EPRequirement)requirement).getRequirement();
        double actual=EnergyHelper.getBaseMaxEP(actor);
        // The native progress ratio is float. Do not admit below-threshold doubles rounded to 1.
        return Double.isFinite(minimum)&&minimum>0&&Double.isFinite(actual)&&actual>=minimum;
    }

    private static boolean idle(Mob actor) {
        var data=TensuraStorages.getExistenceFrom(actor);
        return data!=null && actor.isAlive() && !actor.isRemoved() && !actor.isNoAi()
            && !actor.isBaby() && !actor.isPassenger() && !actor.isVehicle()
            && !actor.isUsingItem() && !actor.isSleeping() && actor.getTarget()==null
            && actor.getHealth()>=actor.getMaxHealth() && actor.hurtTime==0
            && data.getTemporaryOwner()==null && data.getHarvestTick()<=0 && data.getHarvestGiftTick()<=0
            && !StockCastOwnership.blocksAci(actor);
    }

    private static boolean complete(Mob actor, ManasRaceInstance current, TensuraRace branch) {
        var requirements=branch.getEvolutionRequirements(current,actor);
        if (requirements==null || requirements.isEmpty()) return false;
        for (var entry:requirements.entrySet()) {
            var rule=entry.getKey();
            if (rule==null || entry.getValue()==null || !Float.isFinite(entry.getValue())
                    || entry.getValue()<0) return false;
            String name=rule.getClass().getName();
            if (!name.startsWith("io.github.manasmods.tensura.race.template.EvolutionRequirement$")) return false;
            switch (rule.getClass().getSimpleName()) {
                case "EPRequirement","PhysicalBodyRequirement","NamedRequirement" -> {}
                case "AbilityRequirement" -> {
                    if (!(rule instanceof io.github.manasmods.tensura.race.template.EvolutionRequirement.AbilityRequirement ability)) return false;
                    var required=ability.getRequirementAbility();
                    var skills=io.github.manasmods.manascore.skill.api.SkillAPI.getSkillsFrom(actor);
                    if(required==null || skills==null)return false;
                    var learned=skills.getSkill(required).orElse(null);
                    if(learned==null || learned.getSkill()!=required || learned.isTemporarySkill()
                            || learned.shouldRemove() || (ability.isMastered() && !learned.isMastered(actor)))return false;
                }
                case "AwakenRequirement" -> {
                    var data=TensuraStorages.getExistenceFrom(actor);
                    if(!Settings.awakenedBranches || data==null || !(data.isTrueHero() || data.isTrueDemonLord())
                        || data.getHarvestTick()>0 || data.getHarvestGiftTick()>0)return false;
                }
                default -> {return false;}
            }
            float fraction=rule.getProgress(current,actor);
            if (!Float.isFinite(fraction) || fraction<1) return false;
        }
        float percent=current.getEvolutionProgress(actor,branch);
        return Float.isFinite(percent) && percent>=100;
    }

    static boolean accepts(ManasRaceInstance current, Mob actor, ManasRace branch) {
        if (!(branch instanceof TensuraRace tr) || tr.getRegistryName()==null
            || !BranchProfiles.permits(tr) || RaceAPI.getRaceRegistry().get(tr.getRegistryName())!=tr
            || current.getRaceId().equals(tr.getRegistryName())) return false;
        try {return goblinBoundary(actor,current,tr)&&complete(actor,current,tr);}
        catch (RuntimeException | LinkageError unavailable) {return false;}
    }

    static boolean attempt(Mob actor) {
        if (!Settings.enabled || !Settings.progression || !Settings.normalBranches || !VerifiedLanes.pinnedCore() || ModList.get().isLoaded("tensura_nef")
                || ((ModList.get().isLoaded("nightmareutils") || ModList.get().isLoaded("trnightmare"))
                    && !StockCastOwnership.pinnedPair()) || !idle(actor)) return false;
        var storage=RaceAPI.getRaceFrom(actor);
        if (storage==null || storage.hasHeldAbility() || NativeOrigins.changing(actor)) return false;
        var current=storage.getRace().orElse(null);
        if (current==null) return Settings.origins && NativeOrigins.bind(actor,storage);
        if (current.getRaceId()==null || !BranchProfiles.permits(RaceAPI.getRaceRegistry().get(current.getRaceId()))) return false;
        var before=ProgressionIntegrity.snapshot(actor);
        if(before==null)return false;
        var ready=new LinkedHashSet<TensuraRace>();
        var next=current.getNextEvolutions(actor);
        if (next==null) return false;
        for (var branch:next) {
            if (accepts(current,actor,branch)) ready.add((TensuraRace)branch);
        }
        if (ready.isEmpty()) return false;
        var chosen=ready.size()==1?ready.getFirst():current.getDefaultEvolution(actor);
        if (!(chosen instanceof TensuraRace target) || !ready.contains(target)
                || storage.getRace().orElse(null)!=current || storage.hasHeldAbility()
                || NativeOrigins.changing(actor) || !idle(actor)
                || !current.getNextEvolutions(actor).contains(target) || !accepts(current,actor,target)) return false;
        var expected=target.getRegistryName();
        return ProgressionIntegrity.mutate(actor,storage,current,expected,before,()->RaceHelper.evolveRace(actor,target,true));
    }
}
