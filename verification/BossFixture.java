package dev.tensura.aci;

import io.github.manasmods.tensura.storage.TensuraStorages;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = "aci_fixture")
public final class BossFixture {
    static final boolean ACTIVE = "bosses".equals(System.getProperty("aci.scenario"));
    private static final ResourceLocation ANTI_SKILL = ResourceLocation.parse("tensura:anti_skill");
    private static Mob drago;
    private static int expectedPhase;
    private static boolean done;

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        int tick = event.getServer().getTickCount();
        if (!ACTIVE || done || tick < 45) return;
        try {
            if (tick > 300) throw new AssertionError("Drago phase " + expectedPhase + " timed out");
            if (drago == null) {
                var level = event.getServer().overworld();
                drago = spawn(level, "trnightmare:drago_warden", 4.5);
                var yuuki = spawn(level, "trnightmare:sentient_boss_yuuki_desire", 12.5);
                check(Combat.status(drago).contains("disabled") && Combat.status(yuuki).contains("disabled"),
                    "wild Drago and Yuuki remain outside default ACI activation");
                check((int) yuuki.getClass().getMethod("bossStage").invoke(yuuki) == 0, "Yuuki begins in his first stage");
                yuuki.getClass().getMethod("enterBossStage", int.class).invoke(yuuki, 1);
                check((int) yuuki.getClass().getMethod("bossStage").invoke(yuuki) == 1
                    && AciApi.recognized(yuuki).contains(ANTI_SKILL),
                    "Yuuki's native phase method grants Anti-Skill and live recognition sees it");
                yuuki.discard();
                check(phase() == 1, "Drago starts in phase one");
                expectedPhase = 2;
                return;
            }
            boolean acting = (boolean) drago.getClass().getMethod("acting").invoke(drago);
            if (phase() == expectedPhase && acting) {
                check(drago.getHealth() >= drago.getMaxHealth() * .9f,
                    "Drago's native phase " + expectedPhase + " transformation restores health");
                expectedPhase++;
            }
            if (acting) return;
            if (expectedPhase == 4) {
                check(phase() == 3 && !drago.isNoAi(), "both native transformations finish with the original controller active");
                done = true;
                System.out.println("ACI-FIXTURE-DONE");
                return;
            }
            // Trigger the native health threshold without invoking the transition or action setter.
            if (phase() < expectedPhase && drago.getHealth() > drago.getMaxHealth() * .15f) {
                drago.setHealth(drago.getMaxHealth() * .1f);
                TensuraStorages.getExistenceFrom(drago).setMagicule(0);
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError | AssertionError error) {
            done = true;
            System.err.println("ACI-FIXTURE-FAIL " + error);
            error.printStackTrace();
        }
    }

    private static int phase() throws ReflectiveOperationException {
        return (int) drago.getClass().getMethod("phase").invoke(drago);
    }

    private static Mob spawn(ServerLevel level, String id, double x) {
        var mob = (Mob) BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse(id)).create(level);
        mob.moveTo(x, 100, 5.5);
        mob.setNoGravity(true);
        mob.setPersistenceRequired();
        mob.finalizeSpawn(level, level.getCurrentDifficultyAt(mob.blockPosition()), MobSpawnType.COMMAND, null);
        level.addFreshEntity(mob);
        return mob;
    }

    private static void check(boolean condition, String label) {
        if (!condition) throw new AssertionError(label);
        System.out.println("ACI-PASS " + label);
    }
}
