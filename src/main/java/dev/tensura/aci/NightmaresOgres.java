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
    private static final ResourceLocation STONE = ResourceLocation.parse("tensura:stone_shot");

    static boolean matches(Mob entity) {
        String type = entity.getClass().getName();
        if (!type.startsWith(PREFIX)) return false;
        ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());
        if (id == null || !id.getNamespace().equals("trnightmare")) return false;
        return switch (id.getPath()) {
            case "ogre" -> type.equals(PREFIX+"OgreEntity");
            case "kijin" -> type.equals(PREFIX+"KijinEntity");
            case "enlightened_ogre" -> type.equals(PREFIX+"EnlightenedOgreEntity");
            case "mystic_oni" -> type.equals(PREFIX+"MysticOniEntity");
            case "wicked_oni" -> type.equals(PREFIX+"WickedOniEntity");
            case "spirit_oni" -> type.equals(PREFIX+"SpiritOniEntity");
            case "death_oni" -> type.equals(PREFIX+"DeathOniEntity");
            case "divine_oni" -> type.equals(PREFIX+"DivineOniEntity");
            case "divine_fighter" -> type.equals(PREFIX+"DivineFighterEntity");
            default -> false;
        };
    }

    static boolean ownsSkillLane(ResourceLocation id) {
        if (id == null || Lane.access == null) return false;
        try {
            Object config = Lane.access.get().invoke(null);
            if (config == null) return false;
            if (!Lane.access.enabled().getBoolean(config)) return true;
            // A connected-player replay proved the 0.1.0 reflective adapter can call Stone Shot
            // even with that ID denied. Native press destroys existing prepared stones.
            // New delayed darts also require exclusive casting until a real handoff is demonstrated.
            if (STONE.equals(id)||TouchContact.PARALYSIS_ID.equals(id)||TouchContact.POISON_ID.equals(id)||TouchContact.CORROSION_ID.equals(id)||GravitySelf.ID.equals(id)||StrengthPress.ID.equals(id)||BlackLightningPress.ID.equals(id)||HeatWavePress.ID.equals(id)||SnakeEyeChannel.ID.equals(id)||StickyThreadPress.ID.equals(id)||DirectCoercion.ID.equals(id)||DirectVoiceCannon.ID.equals(id)||ProjectileSpells.WATER_BLADE_ID.equals(id)||NightmaresQueuedFields.ID.equals(id)||NightmaresQueuedFields.MIASMA_ID.equals(id)||NightmaresQueuedFields.SCALE_ID.equals(id)||NightmaresDarts.ID.equals(id)||ProjectileSpells.singleLance(id)||ScopedFields.exclusive(id)) return false;
            return Boolean.FALSE.equals(Lane.access.permits().invoke(config,id));
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
            return false;
        }
    }

    static boolean exclusiveAutocastOff(){
        if(Lane.access==null)return false;
        try{
            var config=Lane.access.get().invoke(null);
            return config!=null&&!Lane.access.enabled().getBoolean(config);
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ignored){return false;}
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
