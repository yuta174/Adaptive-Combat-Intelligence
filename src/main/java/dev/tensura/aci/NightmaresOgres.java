package dev.tensura.aci;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Mob;
import net.neoforged.fml.ModList;

/** Exact known non-boss Nightmares NPCs; split casting with NightmareUtils rather than double-driving skills. */
final class NightmaresOgres {
    private static final String PREFIX = "com.github.hvnbael.trnightmare.entity.ogre.";

    static boolean matches(Mob entity) {
        String type = entity.getClass().getName();
        if (!type.startsWith(PREFIX)) return false;
        ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());
        if (id == null || !id.getNamespace().equals("trnightmare")) return false;
        return switch (id.getPath()) {
            case "ogre" -> type.equals(PREFIX+"OgreEntity");
            case "kijin" -> type.equals(PREFIX+"KijinEntity");
            default -> false;
        };
    }

    static boolean ownsSkillLane(ResourceLocation id) {
        if (id == null || Lane.access == null) return false;
        try {
            Object config = Lane.access.get().invoke(null);
            return config != null && (!Lane.access.enabled().getBoolean(config)
                || Boolean.FALSE.equals(Lane.access.permits().invoke(config,id)));
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
            return false;
        }
    }

    private record ConfigAccess(Method get, Field enabled, Method permits) {}

    private static final class Lane {
        private static final ConfigAccess access = resolve();
        private static ConfigAccess resolve() {
            if (!NightmaresSupport.matched() || ModList.get().getModContainerById("nightmareutils")
                .filter(mod -> mod.getModInfo().getVersion().toString().equals("0.1.0")).isEmpty()) return null;
            try {
                Class<?> type = Class.forName("dev.shadowako.nightmareutils.config.AutocastConfig");
                return new ConfigAccess(type.getMethod("get"), type.getField("enabled"),
                    type.getMethod("permits",ResourceLocation.class));
            } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
                return null;
            }
        }
    }

    private NightmaresOgres() {}
}
