package dev.tensura.aci;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Mob;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;

/** Owned actor admission is independent from spell declarations and the built-in Nightmares gates. */
final class AddonEntities {
    private static final Set<String> RESERVED = Set.of("minecraft", "tensura", "tensura_neb", "trnightmare");
    private static final Map<ResourceLocation, Binding> PENDING = new HashMap<>();
    private static volatile Map<ResourceLocation, Binding> published;

    record Binding(Class<? extends Mob> type, AciApi.AddonCastHandoff handoff) {
        boolean allows(Mob actor, ResourceLocation skill, int mode) {
            if (skill == null) return false;
            try {
                return handoff.allows(actor, skill, mode);
            } catch (RuntimeException | LinkageError ignored) {
                return false;
            }
        }
    }

    static synchronized boolean register(int apiVersion, String modId, String version,
            ResourceLocation id, Class<? extends Mob> type, AciApi.AddonCastHandoff handoff) {
        if (published != null || apiVersion != AciApi.ADDON_ENTITY_VERSION || id == null
                || RESERVED.contains(id.getNamespace()) || type == null || !Mob.class.isAssignableFrom(type)
                || handoff == null || modId == null || version == null || version.isBlank()
                || ModList.get().getModContainerById(modId)
                    .filter(mod -> version.equals(mod.getModInfo().getVersion().toString())).isEmpty()) return false;
        return PENDING.putIfAbsent(id, new Binding(type, handoff)) == null;
    }

    static synchronized void beforeServer(ServerAboutToStartEvent event) {
        if (published != null) return;
        published = Map.copyOf(PENDING);
        PENDING.clear();
    }

    static Binding get(ResourceLocation id) {
        var snapshot = published;
        return snapshot == null || snapshot.isEmpty() ? null : snapshot.get(id);
    }

    static Binding get(Mob actor) {
        var snapshot = published;
        if (snapshot == null || snapshot.isEmpty()) return null;
        var id = BuiltInRegistries.ENTITY_TYPE.getKey(actor.getType());
        return id == null ? null : snapshot.get(id);
    }

    private AddonEntities() {}
}
