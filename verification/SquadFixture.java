package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = "aci_fixture")
public final class SquadFixture {
    static final boolean ACTIVE = "squad".equals(System.getProperty("aci.scenario"));
    private static final ResourceLocation HEALING = ResourceLocation.parse("tensura:healing");
    private static ServerLevel level;
    private static Mob lead, backup, owner;
    private static int phase, ticks;
    private static long interruptedAt;
    private static float woundedHealth;
    private static boolean done;

    @SubscribeEvent
    public static void start(ServerStartedEvent event) {
        if (!ACTIVE) return;
        level = event.getServer().overworld();
        Settings.coordination = true;
        Settings.interval = 10;
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        if (!ACTIVE || level == null || done || event.getServer().getTickCount() < 45) return;
        try {
            if (++ticks > 180) throw new AssertionError("Squad phase " + phase + " timed out");
            switch (phase) {
                case 0 -> {
                    owner = spawn(EntityType.COW.create(level), 7.5, 8.5, false);
                    lead = spawn(EntityType.ZOMBIE.create(level), 5.5, 5.5, true);
                    backup = spawn(EntityType.ZOMBIE.create(level), 9.5, 5.5, false);
                    advance();
                }
                case 1 -> {
                    if (ticks < 30) return;
                    supplyHeal(lead);
                    supplyHeal(backup);
                    woundedHealth = owner.getMaxHealth() * .54f;
                    owner.setHealth(woundedHealth);
                    advance();
                }
                case 2 -> {
                    if (!casting(lead)) return;
                    backup.setNoAi(false);
                    advance();
                }
                case 3 -> {
                    if (ticks < 26) {
                        if (casting(backup)) throw new AssertionError("duplicate owner heal started during a reserved cast");
                        return;
                    }
                    check(casting(lead) && owner.getHealth() == woundedHealth,
                        "second healer waits while the first is still charging on the same owner");
                    var server = event.getServer();
                    server.getCommands().performPrefixedCommand(server.createCommandSourceStack(),
                        "aci disable " + lead.getStringUUID());
                    check(Combat.status(lead).equals("disabled by an operator") && !lead.isNoAi(),
                        "the operator command blocks ACI while keeping the mob's native AI enabled");
                    interruptedAt = level.getGameTime();
                    advance();
                }
                case 4 -> {
                    if (!casting(backup)) return;
                    check(level.getGameTime() - interruptedAt < 30 && !casting(lead),
                        "an operator-disabled cast releases the owner reservation so the backup can take over early");
                    advance();
                }
                case 5 -> {
                    if (owner.getHealth() <= woundedHealth) return;
                    check(owner.getHealth() > woundedHealth && !casting(lead),
                        "the backup completes a native owner heal after the handoff");
                    lead.discard();
                    backup.discard();
                    lead = spawn(EntityType.ZOMBIE.create(level), 5.5, 5.5, false);
                    backup = spawn(EntityType.ZOMBIE.create(level), 9.5, 5.5, false);
                    advance();
                }
                case 6 -> {
                    if (ticks < 30) return;
                    supplyHeal(lead);
                    supplyHeal(backup);
                    owner.setHealth(owner.getMaxHealth() * .20f);
                    lead.setNoAi(false);
                    backup.setNoAi(false);
                    advance();
                }
                case 7 -> {
                    if (!casting(lead) || !casting(backup)) return;
                    check(owner.getHealth() < owner.getMaxHealth() * .35,
                        "the reservation permits simultaneous emergency healing below 35 percent health");
                    done = true;
                    System.out.println("ACI-FIXTURE-DONE");
                }
            }
        } catch (RuntimeException | LinkageError | AssertionError error) {
            done = true;
            System.err.println("ACI-FIXTURE-FAIL " + error);
            error.printStackTrace();
        }
    }

    private static boolean casting(Mob actor) {
        return SkillAPI.getSkillsFrom(actor).getHeldSkills().stream()
            .anyMatch(held -> HEALING.equals(held.getSkill().getRegistryName()));
    }

    private static void supplyHeal(Mob actor) {
        actor.getAttribute(TensuraAttributes.MAX_MAGICULE).setBaseValue(1_000_000);
        var existence = TensuraStorages.getExistenceFrom(actor);
        existence.setMagicule(500_000);
        existence.setPermanentOwner(owner.getUUID());
        var skill = SkillAPI.getSkillRegistry().get(HEALING).createDefaultInstance();
        skill.setMastery(0);
        SkillAPI.getSkillsFrom(actor).updateSkill(skill, true);
        actor.setHealth(actor.getMaxHealth());
    }

    private static Mob spawn(Mob mob, double x, double z, boolean ai) {
        mob.moveTo(x, 100, z);
        mob.setNoGravity(true);
        mob.setNoAi(!ai);
        mob.setPersistenceRequired();
        mob.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
        level.addFreshEntity(mob);
        return mob;
    }

    private static void check(boolean condition, String label) {
        if (!condition) throw new AssertionError(label);
        System.out.println("ACI-PASS " + label);
    }

    private static void advance() { phase++; ticks = 0; }
}
