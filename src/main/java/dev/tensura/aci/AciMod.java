package dev.tensura.aci;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
@Mod("tensura_aci") public final class AciMod {
    public AciMod(ModContainer container){Settings.load();StockCastOwnership.registerObservations();NeoForge.EVENT_BUS.addListener(StockCastOwnership::observeJoin);NeoForge.EVENT_BUS.addListener(this::tick);NeoForge.EVENT_BUS.addListener(NightmaresQueuedFields::serverStopped);NeoForge.EVENT_BUS.addListener(AddonBindings::beforeServer);NeoForge.EVENT_BUS.addListener(AddonEntities::beforeServer);NeoForge.EVENT_BUS.addListener(Diagnostics::register);NeoForge.EVENT_BUS.addListener(Combat::releaseOwnerHealOnLeave);NeoForge.EVENT_BUS.addListener(ProjectileSpells::rejectOrphanedPreparation);System.getLogger("TensuraACI").log(System.Logger.Level.INFO,"ACI "+container.getModInfo().getVersion()+" initialized; safe native spell subset, NEF progression="+Settings.progression);}
    private void tick(EntityTickEvent.Post event){if(event.getEntity() instanceof net.minecraft.world.entity.Mob mob) Combat.tick(mob);}
}
