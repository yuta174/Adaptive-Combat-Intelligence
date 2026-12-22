package dev.tensura.aci;

import io.github.manasmods.manascore.race.api.RaceAPI;
import io.github.manasmods.manascore.race.api.Races;
import io.github.manasmods.tensura.entity.monster.*;
import io.github.manasmods.tensura.storage.TensuraStorages;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;

/** Fill a missing race attachment for an exact native NPC, never replace an existing race. */
final class NativeOrigins {
    static boolean changing(Mob actor) {
        return actor instanceof LizardmanEntity l && l.getEvolving()>0
            || actor instanceof OrcEntity o && o.getEvolving()>0;
    }

    static ResourceLocation origin(Mob actor) {
        var type=BuiltInRegistries.ENTITY_TYPE.getKey(actor.getType());
        if(type==null || !"tensura".equals(type.getNamespace()) || changing(actor))return null;
        String race=switch(type.getPath()){
            case "goblin" -> actor.getClass()==GoblinEntity.class
                ? (((GoblinEntity)actor).isHobgoblin()?"hobgoblin":"goblin") : null;
            case "lizardman" -> actor.getClass()==LizardmanEntity.class
                ? (((LizardmanEntity)actor).isDragonewt()?"dragonewt":"lizardman") : null;
            case "orc" -> actor.getClass()==OrcEntity.class && ((OrcEntity)actor).getCurrentEvolutionState()==0
                ? "orc" : null;
            case "lesser_daemon" -> actor.getClass()==LesserDaemonEntity.class ? type.getPath() : null;
            case "greater_daemon" -> actor.getClass()==GreaterDaemonEntity.class ? type.getPath() : null;
            case "arch_daemon" -> actor.getClass()==ArchDaemonEntity.class ? type.getPath() : null;
            default -> null;
        };
        return race==null?null:ResourceLocation.fromNamespaceAndPath("tensura",race);
    }

    static boolean bind(Mob actor,Races storage) {
        var expected=origin(actor);
        if(!Settings.origins || expected==null || actor.tickCount<200 || storage.hasHeldAbility()
                || storage.getRace().isPresent() || !Combat.ordinaryMovementMob(actor)
                || StockCastOwnership.blocksAci(actor))return false;
        var data=TensuraStorages.getExistenceFrom(actor);
        if(data==null || data.isTrueHero() || data.isTrueDemonLord() || data.getTemporaryOwner()!=null)return false;
        var before=ProgressionIntegrity.snapshot(actor);
        if(before==null)return false;
        var owner=before.owner();
        // Keep the pre-existing stricter origin rule: a tamed mob needs its live native owner.
        if(actor instanceof TamableAnimal tame && (tame.isOrderedToSit()
            || tame.isTame()!=(owner!=null) || !java.util.Objects.equals(owner,tame.getOwnerUUID())))return false;
        if(owner!=null) {
            if(!(actor instanceof TamableAnimal tame))return false;
            var live=tame.getOwner();
            if(live==null || !live.isAlive() || live.isRemoved() || live.isSpectator()
                    || live.level()!=actor.level() || !owner.equals(live.getUUID()))return false;
        }
        var race=RaceAPI.getRaceRegistry().get(expected);
        if(!BranchProfiles.permits(race) || !expected.equals(race.getRegistryName())
                || storage.getRace().isPresent() || !expected.equals(origin(actor)))return false;
        return ProgressionIntegrity.mutate(actor,storage,null,expected,before,()->storage.setRace(expected,false));
    }
}
