package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.magic.Magic;
import io.github.manasmods.tensura.util.ObjectSelectionHelper;
import java.util.*;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;

/** Trusted mod interoperability only. Built-in profiles keep precedence. No dependencies loaded on demand. */
final class AddonBindings {
    private record Binding(Class<?> type, AciApi.Adapter adapter) {}
    private static final Map<ResourceLocation, NavigableMap<Integer, Binding>> PENDING = new HashMap<>();
    private static volatile Map<ResourceLocation, List<Binding>> published;

    static synchronized boolean register(int apiVersion, String modId, String exactVersion,
            ResourceLocation id, Class<? extends Magic> type, int mode, AciApi.AddonCastFamily family, double range) {
        if (published != null || apiVersion != AciApi.ADDON_BINDING_VERSION || id == null
                || type == null || !Magic.class.isAssignableFrom(type)
                || modId == null || exactVersion == null || exactVersion.isBlank()
                || family == null || mode < 0 || mode > 127 || !Double.isFinite(range) || range <= 0 || range > 64
                || ModList.get().getModContainerById(modId)
                    .filter(mod -> exactVersion.equals(mod.getModInfo().getVersion().toString())).isEmpty()) return false;
        var modes = PENDING.computeIfAbsent(id, key -> new TreeMap<>());
        if (modes.containsKey(mode)) return false;
        boolean heal = family == AciApi.AddonCastFamily.SELF_HEAL;
        var profile = new StandardCast.Profile(heal ? AciApi.Role.HEAL : AciApi.Role.DAMAGE, mode, 60, false, false,
            (caster, skill) -> range,
            (caster, skill, reach) -> heal ? null : ObjectSelectionHelper.getTargetingEntity(caster, reach, false, true),
            (caster, target, skill) -> !heal || caster == target, target -> null);
        modes.put(mode, new Binding(type, profile));
        return true;
    }

    static synchronized void beforeServer(ServerAboutToStartEvent event) {
        if (published != null) return;
        var snapshot = new HashMap<ResourceLocation, List<Binding>>();
        PENDING.forEach((id, modes) -> snapshot.put(id, List.copyOf(modes.values())));
        published = Map.copyOf(snapshot);
        PENDING.clear();
    }

    static List<AciApi.Adapter> adapters(ManasSkillInstance instance) {
        var snapshot = published;
        var id = instance.getSkillId();
        if (!Settings.addonSkillBindings || snapshot == null || id == null) return List.of();
        var bindings = snapshot.get(id);
        if (bindings == null) return List.of();
        var exactClass = instance.getSkill().getClass();
        int count = instance.getModes();
        return bindings.stream().filter(b -> b.type() == exactClass && b.adapter().mode() < count)
            .map(Binding::adapter).toList();
    }

    private AddonBindings() {}
}
