package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.EntityEvents;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.magic.Element;
import io.github.manasmods.tensura.ability.magic.spiritual.SpiritualMagic;
import io.github.manasmods.tensura.entity.projectile.magic.FireBallProjectile;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.EntityHitResult;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import java.util.UUID;

@EventBusSubscriber(modid = "aci_fixture")
public final class AdaptationFixture {
    static final boolean ACTIVE = "adaptation".equals(System.getProperty("aci.scenario"));
    private static final ResourceLocation FIRE = ResourceLocation.parse("tensura:fire_bolt");
    private static final String SKILL_KEY = FIRE + "/mode/0";
    private static final String FAMILY_KEY = "family/flame_attack";
    private static ServerLevel level;
    private static Mob caster, target, nextTarget;
    private static ManasSkillInstance fire;
    private static int blockedHits;
    private static double previousScore;
    private static float healthBeforeHit;
    private static boolean block = true, done;

    @SubscribeEvent
    public static void start(ServerStartedEvent event) {
        if (!ACTIVE) return;
        level = event.getServer().overworld();
        EntityEvents.PROJECTILE_HIT.register((hit, projectile, deflection, result) -> {
            if (done || !(hit instanceof EntityHitResult entityHit) || entityHit.getEntity() != target
                || !(projectile instanceof FireBallProjectile) || projectile.getOwner() != caster) return;
            healthBeforeHit = target.getHealth();
            if (block) {
                blockedHits++;
                result.set(EntityEvents.ProjectileHitResult.HIT_NO_DAMAGE);
            }
        });
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void nativeTarget(EntityTickEvent.Post event) {
        if (!done && caster != null && event.getEntity() == caster) caster.setTarget(nextTarget == null ? target : nextTarget);
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        int tick = event.getServer().getTickCount();
        if (!ACTIVE || done || level == null || tick < 45) return;
        try {
            if (tick > 350) throw new AssertionError("Adaptation fixture timed out");
            if (caster == null) {
                caster = spawn(EntityType.ZOMBIE.create(level), 4.5);
                target = spawn(EntityType.COW.create(level), 11.5);
                return;
            }
            if (tick == 70) {
                caster.getAttribute(TensuraAttributes.MAX_MAGICULE).setBaseValue(1_000_000);
                TensuraStorages.getExistenceFrom(caster).setMagicule(500_000);
                TensuraStorages.getSpiritFrom(caster).setSpiritLevel(Element.FLAME, SpiritualMagic.SpiritLevel.MEDIUM);
                fire = SkillAPI.getSkillRegistry().get(FIRE).createDefaultInstance();
                fire.setMastery(fire.getMaxMastery());
                SkillAPI.getSkillsFrom(caster).updateSkill(fire, true);
                caster.setNoAi(false);
            }
            if (nextTarget != null) {
                var encounter = Combat.encounterMemory(caster);
                if (encounter.containsKey(SKILL_KEY)) return;
                double oldScore = CombatMemory.read(caster, target.getUUID(), SKILL_KEY);
                double oldFamily = CombatMemory.read(caster, target.getUUID(), FAMILY_KEY);
                double newScore = CombatMemory.read(caster, nextTarget.getUUID(), SKILL_KEY);
                double newFamily = CombatMemory.read(caster, nextTarget.getUUID(), FAMILY_KEY);
                // Inject the outcome at the production impact entry point, after ACI selects a new opponent.
                Combat.projectileOutcome(caster, target, FIRE, false);
                check(CombatMemory.read(caster, target.getUUID(), SKILL_KEY) < oldScore
                        && CombatMemory.read(caster, target.getUUID(), FAMILY_KEY) < oldFamily,
                    "a delayed impact updates the original opponent's saved spell and family scores");
                check(oldScore > -36 && oldFamily > -36 && Combat.encounterMemory(caster).equals(encounter)
                        && CombatMemory.read(caster, nextTarget.getUUID(), SKILL_KEY) == newScore
                        && CombatMemory.read(caster, nextTarget.getUUID(), FAMILY_KEY) == newFamily,
                    "a delayed impact does not change the new opponent's encounter or saved scores");
                Combat.setAdminDisabled(caster, true);
                double disabledScore = CombatMemory.read(caster, target.getUUID(), SKILL_KEY);
                Combat.projectileOutcome(caster, target, FIRE, true);
                check(CombatMemory.read(caster, target.getUUID(), SKILL_KEY) == disabledScore,
                    "an operator-disabled mob does not learn from an outstanding impact");
                var opponent = target.getUUID();
                // Java string hashes for "Aa" and "BB" are identical.
                String first = "aci-test/Aa", second = "aci-test/BB";
                int slot = CombatMemory.slot(CombatMemory.key(opponent, first));
                caster.getPersistentData().putString("tensura_aci_memory_v1_" + slot + "_key",
                    CombatMemory.key(opponent, first));
                caster.getPersistentData().putInt("tensura_aci_memory_v1_" + slot + "_score", 100);
                CombatMemory.write(caster, opponent, second, -8);
                check(CombatMemory.read(caster, opponent, first) == 10
                        && CombatMemory.read(caster, opponent, second) == -8,
                    "two colliding scores survive in real NeoForge NBT, including a legacy slot");
                done = true;
                System.out.println("ACI-FIXTURE-DONE");
                return;
            }
            if (blockedHits == 0) return;
            double score = CombatMemory.read(caster, target.getUUID(), SKILL_KEY);
            double family = CombatMemory.read(caster, target.getUUID(), FAMILY_KEY);
            if (block) {
                check(target.getHealth() == healthBeforeHit && target.getRemainingFireTicks() > 0,
                    "native no-damage Fire Bolt still applies its burn timer");
                check(score < 0 && family < 0, "a burn-only collision produces negative skill and flame-family evidence");
                previousScore = score;
                target.setRemainingFireTicks(0);
                fire.setCoolDown(0, 0);
                block = false;
            } else if (score > previousScore) {
                check(target.getHealth() < healthBeforeHit && family > previousScore,
                    "a subsequent damaging Fire Bolt recovers the skill and flame-family scores");
                nextTarget = spawn(EntityType.COW.create(level), 14.5);
            }
        } catch (RuntimeException | LinkageError | AssertionError error) {
            done = true;
            System.err.println("ACI-FIXTURE-FAIL " + error);
            error.printStackTrace();
        }
    }

    private static Mob spawn(Mob mob, double z) {
        mob.setUUID(UUID.fromString("11111111-1111-1111-1111-11111111111" + (z < 10 ? "0" : z < 13 ? "1" : "2")));
        mob.moveTo(5.5, 100, z);
        mob.setNoGravity(true);
        mob.setNoAi(true);
        mob.setPersistenceRequired();
        mob.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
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
