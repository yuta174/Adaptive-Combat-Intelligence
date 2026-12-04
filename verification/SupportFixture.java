package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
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
public final class SupportFixture {
    static final boolean ACTIVE = "support".equals(System.getProperty("aci.scenario"));
    private static ServerLevel level;
    private static Mob caster, owner, blocker;
    private static ManasSkillInstance healer;
    private static int phase, ticks;
    private static double available;
    private static boolean done;

    @SubscribeEvent
    public static void start(ServerStartedEvent event) {
        if (ACTIVE) level = event.getServer().overworld();
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        if (!ACTIVE || level == null || done || event.getServer().getTickCount() < 45) return;
        try {
            if (++ticks > 200) throw new AssertionError("Support phase " + phase + " timed out, caster HP="
                + caster.getHealth() + ", owner HP=" + owner.getHealth() + ", blocker HP=" + blocker.getHealth());
            switch (phase) {
                case 0 -> {
                    caster = spawn(EntityType.ZOMBIE.create(level), 4.0, 100, true);
                    owner = spawn(EntityType.COW.create(level), 8.3, 100, false);
                    blocker = spawn(EntityType.COW.create(level), 6.0, 100.3, false);
                    advance();
                }
                case 1 -> {
                    if (ticks < 30) return;
                    caster.getAttribute(TensuraAttributes.MAX_MAGICULE).setBaseValue(1000000);
                    var existence = TensuraStorages.getExistenceFrom(caster);
                    existence.setMagicule(500000);
                    var type = SkillAPI.getSkillRegistry().get(ResourceLocation.parse("tensura:healer"));
                    healer = type.createDefaultInstance();
                    healer.setMastery(0);
                    SkillAPI.getSkillsFrom(caster).updateSkill(healer, true);
                    existence.setPermanentOwner(owner.getUUID());
                    caster.setHealth(caster.getMaxHealth());
                    owner.setHealth(8);
                    blocker.setHealth(8);
                    advance();
                }
                case 2 -> {
                    if (ticks < 70) return;
                    check(owner.getHealth() == 8 && blocker.getHealth() == 8 && !healer.onCoolDown(0),
                        "a bystander blocks owner healing without receiving it");
                    caster.setHealth(caster.getMaxHealth() * 0.38f);
                    advance();
                }
                case 3 -> {
                    if (caster.getHealth() < caster.getMaxHealth() * 0.95f) return;
                    check(owner.getHealth() == 8 && blocker.getHealth() == 8,
                        "the same healer falls back to self when the more injured owner is blocked");
                    blocker.discard();
                    available = TensuraStorages.getExistenceFrom(caster).getMagicule();
                    advance();
                }
                case 4 -> {
                    if (owner.getHealth() <= 8) return;
                    check(healer.onCoolDown(0) && TensuraStorages.getExistenceFrom(caster).getMagicule() < available,
                        "native owner healing charges the subordinate and applies cooldown");
                    check(!caster.isShiftKeyDown() && caster.getTarget() == null,
                        "owner heal restores sneak input and leaves combat targeting alone");
                    healer.setMastery(healer.getMaxMastery());
                    owner.getAttribute(TensuraAttributes.MAX_SPIRITUAL_HEALTH).setBaseValue(50);
                    TensuraStorages.getExistenceFrom(owner).setSpiritualHealth(4);
                    owner.setHealth(8);
                    advance();
                }
                case 5 -> {
                    if (owner.getHealth() <= 8) return;
                    check(TensuraStorages.getExistenceFrom(owner).getSpiritualHealth() >= 50,
                        "mastered Healer restores its owner's spiritual health through the native ability");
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

    private static Mob spawn(Mob mob, double z, double y, boolean mobile) {
        mob.moveTo(5.5, y, z);
        mob.setNoGravity(true);
        mob.setNoAi(!mobile);
        mob.setPersistenceRequired();
        mob.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
        mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200);
        mob.setHealth(200);
        level.addFreshEntity(mob);
        return mob;
    }

    private static void check(boolean condition, String label) {
        if (!condition) throw new AssertionError(label);
        System.out.println("ACI-PASS " + label);
    }

    private static void advance() { phase++; ticks = 0; }
}
