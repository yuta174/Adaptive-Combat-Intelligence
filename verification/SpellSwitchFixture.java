package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.magic.Element;
import io.github.manasmods.tensura.ability.magic.spiritual.SpiritualMagic.SpiritLevel;
import io.github.manasmods.tensura.entity.projectile.magic.FireBallProjectile;
import io.github.manasmods.tensura.entity.projectile.magic.WaterBladeProjectile;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import java.util.UUID;

@EventBusSubscriber(modid = "aci_fixture")
public final class SpellSwitchFixture {
    static final boolean ACTIVE = "switching".equals(System.getProperty("aci.scenario"));
    private static final ResourceLocation FIRE = ResourceLocation.parse("tensura:fire_bolt");
    private static final ResourceLocation WATER = ResourceLocation.parse("tensura:water_cutter");
    private static final ResourceLocation ASPECTUAL = ResourceLocation.parse("tensura:water_cutter_aspectual");
    private static final ResourceLocation IMMUNITY = ResourceLocation.parse("tensura:water_attack_nullification");
    private static ServerLevel level;
    private static Mob caster, target;
    private static ManasSkillInstance fire, water, immunity;
    private static int stage, waterShots, fireShots, fixtureMobIndex;
    private static boolean done;

    @SubscribeEvent
    public static void start(ServerStartedEvent event) {
        if (ACTIVE) level = event.getServer().overworld();
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void nativeTarget(EntityTickEvent.Post event) {
        if (ACTIVE && !done && caster != null && event.getEntity() == caster) caster.setTarget(target);
    }

    @SubscribeEvent
    public static void launched(EntityJoinLevelEvent event) {
        if (!ACTIVE || caster == null || done) return;
        if (event.getEntity() instanceof WaterBladeProjectile blade && blade.getOwner() == caster) waterShots++;
        if (event.getEntity() instanceof FireBallProjectile bolt && bolt.getOwner() == caster) fireShots++;
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        int tick = event.getServer().getTickCount();
        if (!ACTIVE || done || level == null || tick < 45) return;
        try {
            if (tick > 450) throw new AssertionError("Spell switching timed out at stage " + stage
                + " (water " + waterShots + ", fire " + fireShots + ", health " + target.getHealth()
                + ", status " + Combat.status(caster) + ")");
            switch (stage) {
                case 0 -> {
                    caster = spawn(EntityType.ZOMBIE.create(level), 4.5);
                    target = spawn(EntityType.COW.create(level), 11.5);
                    stage++;
                }
                case 1 -> {
                    if (tick < 70) return;
                    caster.getAttribute(TensuraAttributes.MAX_MAGICULE).setBaseValue(1_000_000);
                    TensuraStorages.getExistenceFrom(caster).setMagicule(500_000);
                    TensuraStorages.getSpiritFrom(caster).setSpiritLevel(Element.WATER, SpiritLevel.MEDIUM);
                    TensuraStorages.getSpiritFrom(caster).setSpiritLevel(Element.FLAME, SpiritLevel.MEDIUM);
                    fire = grant(caster, FIRE);
                    water = grant(caster, WATER);
                    immunity = grant(target, IMMUNITY);
                    immunity.setToggled(true);
                    immunity.onToggleOn(target);
                    caster.setNoAi(false);
                    stage++;
                }
                case 2 -> {
                    if (score(WATER) >= 0) return;
                    check(waterShots == 1 && fireShots == 0 && target.getHealth() == target.getMaxHealth()
                        && CombatMemory.read(caster, target.getUUID(), "family/water_attack") < 0,
                        "Tensura Water Attack Nullification blocks the preferred spiritual Water Cutter and ACI learns from it");
                    double evidence = CombatMemory.read(caster, target.getUUID(), "family/water_attack");
                    double activePenalty = ResistanceLearning.assess(target, "water_attack", evidence, Policy.Profile.ANALYTICAL);
                    immunity.setToggled(false);
                    double inactivePenalty = ResistanceLearning.assess(target, "water_attack", evidence, Policy.Profile.ANALYTICAL);
                    immunity.setToggled(true);
                    check(activePenalty > inactivePenalty && inactivePenalty == Policy.resistancePenalty(evidence, false, false),
                        "analytical scoring only adds the registered nullification penalty while the native skill is active");
                    water.setCoolDown(0, 0);
                    stage++;
                }
                case 3 -> {
                    if (score(FIRE) <= 0) return;
                    check(waterShots == 1 && fireShots == 1 && !water.onCoolDown(0) && target.getHealth() < target.getMaxHealth(),
                        "ACI switches to a damaging Fire Bolt against the same foe while Water Cutter is ready");
                    target.discard();
                    target = spawn(EntityType.COW.create(level), 11.5);
                    fire.setCoolDown(0, 0);
                    stage++;
                }
                case 4 -> {
                    if (score(WATER) <= 0) return;
                    check(waterShots == 2 && fireShots == 1 && target.getHealth() < target.getMaxHealth(),
                        "ACI resumes spiritual Water Cutter against a fresh foe without transferring the prior foe's resistance");
                    target.discard();
                    target = spawn(EntityType.COW.create(level), 11.5);
                    water.setCoolDown(500, 0);
                    fire.setCoolDown(500, 0);
                    var aspectual = grant(caster, ASPECTUAL);
                    check(AciApi.supportedModes(aspectual).equals(java.util.List.of(0)),
                        "aspectual Water Cutter exposes only its single-cast mode");
                    stage++;
                }
                case 5 -> {
                    if (score(ASPECTUAL) <= 0) return;
                    check(waterShots == 3 && fireShots == 1 && target.getHealth() < target.getMaxHealth(),
                        "aspectual Water Cutter lands a native single projectile and records damage evidence");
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

    private static ManasSkillInstance grant(Mob actor, ResourceLocation id) {
        var nativeSkill = SkillAPI.getSkillRegistry().get(id);
        if (nativeSkill == null) throw new AssertionError("Missing fixture skill " + id);
        var instance = nativeSkill.createDefaultInstance();
        instance.setMastery(instance.getMaxMastery());
        SkillAPI.getSkillsFrom(actor).updateSkill(instance, true);
        return instance;
    }

    private static double score(ResourceLocation skill) {
        return CombatMemory.read(caster, target.getUUID(), skill + "/mode/0");
    }

    private static Mob spawn(Mob mob, double z) {
        mob.setUUID(UUID.fromString("22222222-2222-2222-2222-22222222222" + fixtureMobIndex++));
        mob.moveTo(5.5, 100, z);
        mob.setNoGravity(true);
        mob.setNoAi(true);
        mob.setPersistenceRequired();
        mob.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
        mob.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(500);
        mob.setHealth(mob.getMaxHealth());
        level.addFreshEntity(mob);
        return mob;
    }

    private static void check(boolean condition, String description) {
        if (!condition) throw new AssertionError(description);
        System.out.println("ACI-PASS " + description);
    }
}
