package dev.tensura.aci;
import dev.tensura.nef.EvolutionApi;
import net.minecraft.world.entity.Mob;
final class Progression {
    static boolean attempt(Mob e){
        if(EvolutionApi.currentRace(e).isEmpty()) {if(Settings.bind) return EvolutionApi.bindNativeRace(e);return false;}
        if(EvolutionApi.canAwaken(e,false))return EvolutionApi.startHarvestFestival(e);
        if(EvolutionApi.canAwaken(e,true))return EvolutionApi.awakenHero(e);
        if(EvolutionApi.canAcquireDemonLordSeed(e))return EvolutionApi.acquireDemonLordSeed(e);
        var paths=EvolutionApi.paths(e).stream().filter(EvolutionApi.Path::ready).toList();
        return paths.size()==1&&EvolutionApi.evolve(e,paths.getFirst().id());
    }
}
