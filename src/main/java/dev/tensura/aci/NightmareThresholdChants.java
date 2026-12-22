package dev.tensura.aci;

import com.github.hvnbael.trnightmare.config.ability.magic.NightmareEarthMagicConfig;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmareWaterMagicConfig;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmareWindMagicConfig;
import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.magic.Magic;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;

/**
 * These three providers commit inside onHeld and not onRelease. A normal release
 * at the casting threshold skips their actual effects. No ACI debit, cooldown,
 * effect, projectile, spiritron payment or companion scheduler is substituted.
 */
enum NightmareThresholdChants implements AciApi.Adapter {
    COLD("temperature_drop", "water.TemperatureDropMagic"),
    WIND("wind_reaping_edge", "wind.WindReapingEdgeMagic"),
    METEORS("meteor_swarm", "earth.MeteorSwarmMagic");

    final ResourceLocation id;
    final String provider;
    NightmareThresholdChants(String path, String suffix) {
        id = ResourceLocation.fromNamespaceAndPath("trnightmare", path);
        provider = "com.github.hvnbael.trnightmare.ability.magic." + suffix;
    }

    private static final class Pins {
        static final boolean OK = match();
        private static boolean match() {
            try {
                return VerifiedLanes.pinnedCore() && NightmareDiscovery.hasDigest("trnightmare",
                    "46b7164fdbbc01e3261d85f8fd967133ae0f9ac3aa4bb1e479c797ae85db0fd0");
            } catch (java.io.IOException | java.security.GeneralSecurityException | RuntimeException | LinkageError ex) {
                return false;
            }
        }
    }
    static NightmareThresholdChants adapter(ManasSkillInstance i) {
        if (!Settings.enabled || !Settings.verifiedDefaults || Settings.legacyNativeAdapters ||
            !Settings.nightmareThresholdChants || i == null || i.getSkillId() == null ||
            !i.getSkillId().getNamespace().equals("trnightmare") || !(i.getSkill() instanceof Magic) ||
            i.getModes() != 1 || !Pins.OK) return null;
        for (var lane : values())
            if (lane.id.equals(i.getSkillId()) && lane.provider.equals(i.getSkill().getClass().getName())) return lane;
        return null;
    }
    @Override public AciApi.Role role() { return AciApi.Role.DAMAGE; }
    @Override public int mode() { return 0; }
    @Override public int castTicks(Mob a, ManasSkillInstance i) {
        if (adapter(i) != this) return -1;
        int base = ((Magic)i.getSkill()).getCastingTime(i, a);
        if (base < 0 || base > 200) return -1;
        return base;
    }
    @Override public double range(Mob a, ManasSkillInstance i) {
        double nativeRange = switch(this) {
            case COLD -> ConfigRegistry.getConfig(NightmareWaterMagicConfig.class).TemperatureDrop.spellRadius;
            case WIND -> ConfigRegistry.getConfig(NightmareWindMagicConfig.class).WindReapingEdge.spellRadius;
            case METEORS -> ConfigRegistry.getConfig(NightmareEarthMagicConfig.class).MeteorSwarm.spellRadius;
        };
        return Double.isFinite(nativeRange) ? Math.max(0.0, Math.min(24.0, nativeRange)) : 0.0;
    }
    @Override public LivingEntity select(Mob a, ManasSkillInstance i) {
        return a.getTarget();
    }
    @Override public boolean eligible(Mob a, LivingEntity t, ManasSkillInstance i) {
        if (adapter(i) != this || !(a.level() instanceof ServerLevel w) || !w.getServer().isSameThread() ||
            !(t instanceof Mob) || !a.isAlive() || !t.isAlive() || a.isRemoved() || t.isRemoved() || a.isNoAi() ||
            t.level() != w || a == t || StockCastOwnership.blocksAci(a) || Combat.operatorDisabled(a) ||
            !Combat.ordinaryMovementMob(a) || !a.hasLineOfSight(t) || w.getEntity(t.getUUID()) != t ||
            !i.canInteractSkill(a) || i.onCoolDown(0) || i.isTemporarySkill() || i.isSubInstance() ||
            i.getParentSkill() != null || i.shouldRemove() || castTicks(a,i) < 0) return false;
        var book = SkillAPI.getSkillsFrom(a);
        if (book == null || book != i.getOwningStorage() || book.getSkill(id).orElse(null) != i) return false;
        double r = range(a,i);
        if (r <= 0 || a.distanceToSqr(t) > r*r) return false;
        return a.getTarget() == t && !Combat.friendly(a,t) && a.canAttack(t);
    }

    // Called only with the exact ACI-owned TickingSkill from Combat.held.
    boolean advance(Mob a, LivingEntity t, ManasSkillInstance i, int tick, java.util.function.BooleanSupplier stock) {
        int terminal = castTicks(a,i);
        if (tick < 0 || tick > terminal || !eligible(a,t,i)) return false;
        // The stock terminal callback performs all targeting and charges for real effected recipients.
        // Do not hand the same input to a second release/debit path after the terminal callback.
        boolean keep = stock.getAsBoolean();
        return tick < terminal && keep;
    }
}
