package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.magic.Element;
import io.github.manasmods.tensura.ability.magic.spiritual.SpiritualMagic;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = "aci_fixture")
public final class RestartFixture {
    private static final String PHASE = System.getProperty("aci.restartPhase", "");
    static final boolean ACTIVE = !PHASE.isEmpty();
    private static final String CASTER = "aci_restart_caster";
    private static final String TARGET = "aci_restart_target";
    private static final ResourceLocation FIRE = ResourceLocation.parse("tensura:fire_bolt");
    private static final String FIRE_MEMORY = FIRE + "/mode/0";
    private static ServerLevel level;
    private static Mob caster, target;
    private static boolean done;

    @SubscribeEvent
    public static void start(ServerStartedEvent event) {
        if (ACTIVE) level = event.getServer().overworld();
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void feedNativeTarget(EntityTickEvent.Post event) {
        if (!done && "write".equals(PHASE) && event.getEntity() == caster && caster != null) caster.setTarget(target);
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        if (!ACTIVE || level == null || done || event.getServer().getTickCount() < 45) return;
        try {
            if (event.getServer().getTickCount() > 240) throw new AssertionError("Restart fixture timed out in " + PHASE);
            if ("write".equals(PHASE)) write(event.getServer().getTickCount());
            else read(event);
        } catch (RuntimeException | LinkageError | AssertionError error) {
            done = true;
            System.err.println("ACI-FIXTURE-FAIL " + error);
            error.printStackTrace();
        }
    }

    private static void write(int tick) {
        if (caster == null) {
            caster = spawn(EntityType.ZOMBIE.create(level), CASTER, 4.5);
            target = spawn(EntityType.COW.create(level), TARGET, 11.5);
            return;
        }
        if (tick == 70) {
            caster.getAttribute(TensuraAttributes.MAX_MAGICULE).setBaseValue(1_000_000);
            TensuraStorages.getExistenceFrom(caster).setMagicule(500_000);
            TensuraStorages.getSpiritFrom(caster).setSpiritLevel(Element.FLAME, SpiritualMagic.SpiritLevel.MEDIUM);
            var fire = SkillAPI.getSkillRegistry().get(FIRE).createDefaultInstance();
            fire.setMastery(fire.getMaxMastery());
            SkillAPI.getSkillsFrom(caster).updateSkill(fire, true);
            caster.setNoAi(false);
        }
        if (CombatMemory.read(caster, target.getUUID(), FIRE_MEMORY) <= 0) return;
        check(target.getHealth() < target.getMaxHealth(), "a native Fire Bolt impact wrote a positive observation and damaged the foe");
        check(Combat.encounterMemory(caster).containsKey(FIRE_MEMORY), "the live encounter held the learned observation");
        caster.setNoAi(true);
        caster.setTarget(null);
        finish();
    }

    private static void read(ServerTickEvent.Post event) {
        var list = level.getEntitiesOfClass(Mob.class, new AABB(0, 95, 0, 15, 105, 15),
            mob -> mob.getTags().contains(CASTER) || mob.getTags().contains(TARGET));
        caster = list.stream().filter(mob -> mob.getTags().contains(CASTER)).findFirst().orElse(null);
        target = list.stream().filter(mob -> mob.getTags().contains(TARGET)).findFirst().orElse(null);
        if (caster == null || target == null) return;
        var server = event.getServer();
        var console = server.createCommandSourceStack();
        if ("clear".equals(PHASE)) {
            check(caster.isNoAi() && Combat.encounterMemory(caster).isEmpty(), "restart loads the mob without live combat state");
            check(CombatMemory.read(caster, target.getUUID(), FIRE_MEMORY) > 0,
                "the real Fire Bolt observation survives a new server process with the same opponent");
            server.getCommands().performPrefixedCommand(console, "aci memory " + caster.getStringUUID());
            server.getCommands().performPrefixedCommand(console, "aci memory clear " + caster.getStringUUID());
            check(CombatMemory.saved(caster).isEmpty() && CombatMemory.read(caster, target.getUUID(), FIRE_MEMORY) == 0,
                "the operator command clears saved combat memory");
            server.getCommands().performPrefixedCommand(console, "aci disable " + caster.getStringUUID());
            check(Combat.status(caster).equals("disabled by an operator"), "the operator disable takes effect");
        } else {
            check(CombatMemory.saved(caster).isEmpty(), "cleared combat memory stays cleared after a second process restart");
            check(Combat.status(caster).equals("disabled by an operator"), "the operator block survives a server restart");
            server.getCommands().performPrefixedCommand(console, "aci enable " + caster.getStringUUID());
            check(Combat.status(caster).startsWith("idle"), "the operator enable removes the saved block");
        }
        finish();
    }

    private static Mob spawn(Mob mob, String name, double z) {
        mob.moveTo(5.5, 100, z);
        mob.addTag(name);
        mob.setNoGravity(true);
        mob.setNoAi(true);
        mob.setPersistenceRequired();
        mob.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
        mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(500);
        mob.setHealth(mob.getMaxHealth());
        level.addFreshEntity(mob);
        return mob;
    }

    private static void check(boolean condition, String label) {
        if (!condition) throw new AssertionError(label);
        System.out.println("ACI-PASS " + label);
    }

    private static void finish() {
        done = true;
        System.out.println("ACI-FIXTURE-DONE");
    }
}
