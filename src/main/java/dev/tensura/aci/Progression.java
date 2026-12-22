package dev.tensura.aci;

import dev.tensura.nef.EvolutionApi;
import io.github.manasmods.manascore.race.api.RaceAPI;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Mob;

final class Progression {
    static boolean attempt(Mob e) {
        if (EvolutionApi.currentRace(e).isEmpty()) return false;
        if (EvolutionApi.canAwaken(e,false)) return EvolutionApi.startHarvestFestival(e);
        if (EvolutionApi.canAwaken(e,true)) return EvolutionApi.awakenHero(e);
        return EvolutionApi.canAcquireDemonLordSeed(e)&&EvolutionApi.acquireDemonLordSeed(e);
    }

    /** Keep the native preferred path only when the NPC provider says it is ready. */
    static <T> T selectReady(List<T> ready, T nativeDefault) {
        if (ready.size() == 1) return ready.getFirst();
        return nativeDefault != null && ready.contains(nativeDefault) ? nativeDefault : null;
    }
}
