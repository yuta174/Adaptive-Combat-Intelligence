package dev.tensura.aci;

import dev.tensura.nef.EvolutionApi;
import io.github.manasmods.manascore.race.api.RaceAPI;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Mob;

final class Progression {
    static boolean attempt(Mob e) {
        if (EvolutionApi.currentRace(e).isEmpty()) {
            return Settings.bind && EvolutionApi.bindNativeRace(e);
        }
        if (EvolutionApi.canAwaken(e,false)) return EvolutionApi.startHarvestFestival(e);
        if (EvolutionApi.canAwaken(e,true)) return EvolutionApi.awakenHero(e);
        if (EvolutionApi.canAcquireDemonLordSeed(e)) return EvolutionApi.acquireDemonLordSeed(e);

        var ready = EvolutionApi.paths(e).stream().filter(EvolutionApi.Path::ready)
            .map(EvolutionApi.Path::id).filter(java.util.Objects::nonNull).distinct().toList();
        var races = RaceAPI.getRaceFrom(e);
        var current = races == null ? null : races.getRace().orElse(null);
        var fallback = current == null || ready.size() <= 1 ? null : current.getDefaultEvolution(e);
        var chosen = selectReady(ready, fallback == null ? null : fallback.getRegistryName());
        // The owning provider rechecks requirements and performs the transaction.
        return chosen != null && EvolutionApi.evolve(e,chosen);
    }

    /** Keep the native preferred path only when the NPC provider says it is ready. */
    static <T> T selectReady(List<T> ready, T nativeDefault) {
        if (ready.size() == 1) return ready.getFirst();
        return nativeDefault != null && ready.contains(nativeDefault) ? nativeDefault : null;
    }
}
