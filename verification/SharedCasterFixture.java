package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.magic.Element;
import io.github.manasmods.tensura.ability.magic.Magic;
import io.github.manasmods.tensura.ability.magic.spiritual.SpiritualMagic.SpiritLevel;
import io.github.manasmods.tensura.entity.projectile.magic.LightningLanceProjectile;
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
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = "aci_fixture")
public final class SharedCasterFixture {
    static final boolean ACTIVE = "shared-caster".equals(System.getProperty("aci.scenario"));
    private static final ResourceLocation LANCE = ResourceLocation.parse("tensura:lightning_lance");
    private static ServerLevel level;
    private static Mob caster, target;
    private static ManasSkillInstance lance;
    private static LightningLanceProjectile shot;
    private static int stage, shots, nativeTicks, preparedAt, releasedAt;
    private static double before;
    private static boolean done;

    @SubscribeEvent
    public static void start(ServerStartedEvent event) {
        if (ACTIVE) level = event.getServer().overworld();
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void target(EntityTickEvent.Post event) {
        if (ACTIVE && !done && caster != null && event.getEntity() == caster) caster.setTarget(target);
    }

    @SubscribeEvent
    public static void projectile(EntityJoinLevelEvent event) {
        if (!ACTIVE || done || caster == null) return;
        if (event.getEntity() instanceof LightningLanceProjectile p && p.getOwner() == caster) {
            shot = p;
            shots++;
            preparedAt = level.getServer().getTickCount();
            check(ProjectileSpells.marked(p) && p.noPhysics, "shared caster tags preparation before launch");
        }
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        int tick = event.getServer().getTickCount();
        if (!ACTIVE || done || level == null || tick < 45) return;
        try {
            if (tick > 420) throw new AssertionError("shared caster timed out phase " + stage
                + ", projectiles " + shots + ", status " + Combat.status(caster));
            switch (stage) {
                case 0 -> {
                    check(!ModList.get().isLoaded("trnightmare") && !ModList.get().isLoaded("nightmareutils"),
                        "shared caster has no Nightmares or NightmareUtils dependency");
                    caster = spawn(EntityType.ZOMBIE.create(level), 4.5);
                    target = spawn(EntityType.COW.create(level), 12.5);
                    stage++;
                }
                case 1 -> {
                    if (tick < 70) return;
                    caster.getAttribute(TensuraAttributes.MAX_MAGICULE).setBaseValue(1_000_000);
                    TensuraStorages.getExistenceFrom(caster).setMagicule(500_000);
                    TensuraStorages.getSpiritFrom(caster).setSpiritLevel(Element.WIND, SpiritLevel.MEDIUM);
                    var skill = SkillAPI.getSkillRegistry().get(LANCE);
                    lance = skill.createDefaultInstance();
                    lance.setMastery(0);
                    SkillAPI.getSkillsFrom(caster).updateSkill(lance, true);
                    nativeTicks = ((Magic) skill).getCastingTime(lance, caster);
                    check(AciApi.supportedModes(lance).equals(java.util.List.of(0)) && nativeTicks > 1,
                        "Lightning Lance uses shared mode zero with a nonzero native charge");
                    check(lance.getMastery() == 0 && TensuraStorages.getAbilityFrom(caster)
                        .getAbilitySlots(TensuraStorages.getAbilityFrom(caster).getActivePreset())
                        .stream().noneMatch(slot -> slot.getSkill() == skill),
                        "newly learned Lightning Lance has zero mastery and is not in the preset");
                    check(Settings.discoverUnusedMagic, "experimental first-use discovery is enabled");
                    before = TensuraStorages.getExistenceFrom(caster).getMagicule();
                    caster.setNoAi(false);
                    stage++;
                }
                case 2 -> {
                    if (shot == null || shot.noPhysics) return;
                    releasedAt = tick;
                    check(releasedAt - preparedAt >= nativeTicks - 1,
                        "shared caster waits for native charge rather than casting instantly");
                    check(TensuraStorages.getExistenceFrom(caster).getMagicule() < before,
                        "Lightning Lance pays native magicule cost");
                    stage++;
                }
                case 3 -> {
                    if (CombatMemory.read(caster, target.getUUID(), LANCE + "/mode/0") <= 0) return;
                    check(shots == 1 && target.getHealth() < target.getMaxHealth(),
                        "shared caster lands one native projectile and records its damage");
                    check(lance.getMastery() > 0, "first cast gains native mastery");
                    check(TensuraStorages.getAbilityFrom(caster)
                        .getAbilitySlots(TensuraStorages.getAbilityFrom(caster).getActivePreset())
                        .stream().noneMatch(slot -> slot.getSkill() == lance.getSkill()),
                        "first-use discovery leaves the original preset untouched");
                    target.discard();
                    target = spawn(EntityType.COW.create(level), 12.5);
                    stage++;
                }
                case 4 -> {
                    if (shots < 2) return;
                    check(shot.noPhysics && !ProjectileSpells.allow(shot, target),
                        "a prepared projectile cannot hit before release");
                    target.discard();
                    target = null;
                    stage++;
                }
                case 5 -> {
                    var storage = SkillAPI.getSkillsFrom(caster);
                    if (!shot.isRemoved() || !storage.getHeldSkills().isEmpty()) return;
                    check(lance.getOrCreateTag().getInt("LanceID") == 0,
                        "losing the target during charge removes the projectile and clears native preparation");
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

    private static Mob spawn(Mob entity, double z) {
        entity.moveTo(5.5, 100, z);
        entity.setNoGravity(true);
        entity.setNoAi(true);
        entity.setPersistenceRequired();
        entity.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
        entity.getAttribute(Attributes.MAX_HEALTH).setBaseValue(500);
        entity.setHealth(entity.getMaxHealth());
        level.addFreshEntity(entity);
        return entity;
    }

    private static void check(boolean condition, String description) {
        if (!condition) throw new AssertionError(description);
        System.out.println("ACI-PASS " + description);
    }
}
