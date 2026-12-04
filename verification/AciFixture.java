package dev.tensura.aci;

import dev.architectury.event.EventResult;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.manascore.skill.api.SkillEvents;
import io.github.manasmods.tensura.entity.projectile.magic.FireBallProjectile;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@Mod("aci_fixture")
@EventBusSubscriber(modid = "aci_fixture")
public final class AciFixture {
    private static ServerLevel level;
    private static Mob caster, enemy;
    private static ManasSkillInstance healer, strength, fire, substitution, asmodeus, uriel;
    private static int stage, age, stageAge, projectiles, substituted;
    private static boolean done;
    private static double available;
    private static java.util.List<io.github.manasmods.tensura.storage.ability.AbilitySlot> preset;
    private static final java.util.List<Mob> CROWD = new java.util.ArrayList<>();
    private static final boolean LOAD_TEST = "crowd".equals(System.getProperty("aci.scenario"));
    private static int loadStart;
    private static long serverTickStart;
    private static final long[] CROWD_TICK_TIMES = new long[200];
    private static final ResourceLocation BARRIER = ResourceLocation.parse("trnightmare:uriel_multilayer_self");
    private static final boolean PATCH = "patch".equals(System.getProperty("aci.scenario"));
    private static final boolean FULL = PATCH || "full".equals(System.getProperty("aci.scenario"));

    @SubscribeEvent
    public static void start(ServerStartedEvent event) {
        level = event.getServer().overworld();
        level.setChunkForced(0, 0, true);
        level.setDayTime(18000);
        level.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DOMOBSPAWNING).set(false, event.getServer());
        SkillEvents.ACTIVATE_SKILL.register((skill, actor, key, mode) -> {
            if (stage == 2 && actor == caster && skill.get() == healer) {
                skill.set(substitution);
                substituted++;
            }
            return EventResult.pass();
        });
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void selectTarget(EntityTickEvent.Post event) {
        if (event.getEntity() == caster && caster != null && caster.isAlive()) caster.setTarget(enemy);
    }

    @SubscribeEvent
    public static void projectile(EntityJoinLevelEvent event) {
        if (event.getEntity() instanceof FireBallProjectile fireball && fireball.getOwner() == caster) projectiles++;
    }

    private static Mob spawn(EntityType<? extends Mob> type, double z, boolean ai) {
        Mob mob = type.create(level);
        mob.moveTo(5.5, 100, z);
        mob.setNoAi(!ai);
        mob.setNoGravity(true);
        mob.setPersistenceRequired();
        mob.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
        level.addFreshEntity(mob);
        return mob;
    }

    private static void power(Mob mob) {
        mob.getAttribute(TensuraAttributes.MAX_MAGICULE).setBaseValue(1000000);
        TensuraStorages.getExistenceFrom(mob).setMagicule(500000);
    }

    private static ManasSkillInstance learn(Mob mob, String name) {
        var id = ResourceLocation.parse(name);
        var type = SkillAPI.getSkillRegistry().get(id);
        if (type == null) throw new AssertionError("Missing fixture skill " + name);
        var storage = SkillAPI.getSkillsFrom(mob);
        if (!storage.learnSkill(type)) {
            storage.updateSkill(type.createDefaultInstance(), true);
            System.out.println("ACI-FIXTURE fixture inserted " + name + " through native storage after learning veto");
        }
        var instance = storage.getSkill(id).orElseThrow();
        instance.setMastery(Math.max(0, instance.getMastery()));
        check(AciApi.recognized(mob).contains(id) && AciApi.supports(instance), "recognized live adapter for " + name);
        return instance;
    }

    private static void check(boolean condition, String description) {
        if (!condition) throw new AssertionError(description);
        System.out.println("ACI-PASS " + description);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void startTick(ServerTickEvent.Pre event) {
        if (LOAD_TEST) serverTickStart = System.nanoTime();
    }

    private static void crowd(ServerTickEvent.Post event) {
        int tick = event.getServer().getTickCount();
        if (CROWD.isEmpty()) {
            Settings.enabled = false;
            Settings.interval = 10;
            Settings.budget = 2;
            Settings.debug = false;
            level.setChunkForced(1, 0, true);
            level.setChunkForced(0, 1, true);
            level.setChunkForced(1, 1, true);
            for (int i = 0; i < 128; i++) {
                var mob = spawn(EntityType.ZOMBIE, 2.5 + 1.75 * (i / 16), true);
                mob.setPos(2.5 + 1.75 * (i % 16), 100, mob.getZ());
                CROWD.add(mob);
            }
            loadStart = tick;
        } else if (tick == loadStart + 40) {
            var type = SkillAPI.getSkillRegistry().get(ResourceLocation.parse("tensura:healer"));
            for (Mob mob : CROWD) {
                power(mob);
                var healer = type.createDefaultInstance();
                healer.setMastery(0);
                SkillAPI.getSkillsFrom(mob).updateSkill(healer, true);
                mob.setHealth(8);
            }
            Settings.enabled = true;
        } else if (tick > loadStart + 40 && tick <= loadStart + 240) {
            CROWD_TICK_TIMES[tick - loadStart - 41] = System.nanoTime() - serverTickStart;
            if (tick != loadStart + 240) return;
            var timings = CROWD_TICK_TIMES.clone();
            java.util.Arrays.sort(timings);
            System.out.printf(java.util.Locale.ROOT, "ACI-SERVER-TICK median=%.3f ms p95=%.3f ms peak=%.3f ms%n",
                timings[99] / 1e6, timings[189] / 1e6, timings[199] / 1e6);
            var stats = Combat.stats(level);
            long healed = CROWD.stream().filter(mob -> mob.getHealth() > 8).count();
            System.out.println("ACI-PROFILE mobCount=" + CROWD.size() + ", healed=" + healed + ", " + stats.report());
            check(stats.peakDecisions() == 2 && stats.deferred() > 0, "crowd enforced the configured two-decision cap");
            check(stats.holds() > 0 && stats.decisionNanos() > 0, "runtime recorded both decisions and held callbacks");
            check(healed >= 110, "crowd scheduling served at least 110 of 128 injured mobs within 200 ticks");
            event.getServer().getCommands().performPrefixedCommand(event.getServer().createCommandSourceStack(), "aci stats");
            finish();
        }
    }

    private static void advance() { stage++; stageAge = 0; }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        if (TargetFixture.ACTIVE || SupportFixture.ACTIVE || SquadFixture.ACTIVE || RestartFixture.ACTIVE
            || BossFixture.ACTIVE || CoverageFixture.ACTIVE || NightmaresFamilyFixture.ACTIVE || NightmaresWatersFixture.ACTIVE || NightmaresLancesFixture.ACTIVE || NightmaresHammersFixture.ACTIVE || NightmaresFloorsFixture.ACTIVE || NightmaresCannonsFixture.ACTIVE || NightmaresGeysersFixture.ACTIVE || NightmaresBowsFixture.ACTIVE || NightmaresBladesFixture.ACTIVE || NightmaresSaucersFixture.ACTIVE || NightmaresPrisonsFixture.ACTIVE || NightmaresRampartsFixture.ACTIVE || NightmaresUnlimitedFixture.ACTIVE || NightmaresGrapplesFixture.ACTIVE || EnduranceFixture.ACTIVE || AdaptationFixture.ACTIVE || SpellSwitchFixture.ACTIVE || SharedCasterFixture.ACTIVE || KijinFixture.ACTIVE
            || level == null || done || ++age < 45) return;
        try {
            if (LOAD_TEST) {
                crowd(event);
                return;
            }
            if (++stageAge > 200) throw new AssertionError("Timeout at stage " + stage + " with shots=" + projectiles
                + " mobTicks=" + (caster == null ? 0 : caster.tickCount)
                + " aura=" + (caster == null ? 0 : TensuraStorages.getExistenceFrom(caster).getAura())
                + " harvest=" + (caster == null ? 0 : TensuraStorages.getExistenceFrom(caster).getHarvestTick())
                + " target=" + (caster == null ? "-" : caster.getTarget()) + " magic=" + (caster == null ? 0 : TensuraStorages.getExistenceFrom(caster).getMagicule()));
            switch (stage) {
                case 0 -> {
                    caster = spawn(EntityType.ZOMBIE, 4.5, true);
                    advance();
                }
                case 1 -> {
                    if (stageAge < 22) return;
                    if (FULL) {
                        check(ModList.get().isLoaded("trnightmare") && ModList.get().isLoaded("tensura_neb")
                            && ModList.get().isLoaded("tensura_better_subs") && ModList.get().isLoaded("tensura_nef"),
                            "Nightmares, Not Enough Bosses, Better Subs and NEF loaded together");
                        asmodeus = learn(caster, "trnightmare:asmodeus");
                        asmodeus.setMastery(asmodeus.getMaxMastery());
                        power(caster);
                        caster.setHealth(8);
                        stage = 9;
                        stageAge = 0;
                        return;
                    }
                    event.getServer().getCommands().performPrefixedCommand(event.getServer().createCommandSourceStack(),
                        "aci inspect " + caster.getStringUUID());
                    preset = java.util.List.copyOf(TensuraStorages.getAbilityFrom(caster).getAbilitySlots());
                    healer = learn(caster, "tensura:healer");
                    strength = learn(caster, "tensura:strength_aspectual");
                    substitution = strength;
                    power(caster);
                    caster.setHealth(8);
                    advance();
                }
                case 2 -> {
                    if (stageAge == 50) System.out.printf("ACI-DEBUG Healer tick=%d hp=%f activate=%s interact=%s eligible=%s status=%s%n",
                        caster.tickCount, caster.getHealth(), healer.canActivateSkill(caster, 0), healer.canInteractSkill(caster),
                        AciApi.adapters(healer).getFirst().eligible(caster, caster, healer), Combat.status(caster));
                    if (substituted < 1) return;
                    check(caster.getHealth() == 8 && !caster.hasEffect(MobEffects.DAMAGE_BOOST),
                        "substituted activation never runs either native effect");
                    check(SkillAPI.getSkillsFrom(caster).getHeldSkills().isEmpty(), "substituted activation leaves no held input");
                    check(preset.equals(TensuraStorages.getAbilityFrom(caster).getAbilitySlots()), "veto restores the borrowed native slot");
                    available = TensuraStorages.getExistenceFrom(caster).getMagicule();
                    advance();
                }
                case 3 -> {
                    if (!healer.onCoolDown(0) || caster.getHealth() <= 8) return;
                    check(caster.getHealth() > 8 && TensuraStorages.getExistenceFrom(caster).getMagicule() < available,
                        "Healer increases health and consumes magicules");
                    check(healer.onCoolDown(0), "native Healer cooldown applied");
                    check(preset.equals(TensuraStorages.getAbilityFrom(caster).getAbilitySlots()), "successful heal restores the original preset");
                    enemy = spawn(EntityType.COW, 10.5, false);
                    enemy.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200);
                    enemy.setHealth(200);
                    advance();
                }
                case 4 -> {
                    if (!caster.hasEffect(MobEffects.DAMAGE_BOOST)) return;
                    check(caster.hasEffect(MobEffects.DAMAGE_BOOST), "charged Strength grants the native effect");
                    fire = learn(caster, "tensura:fire_bolt");
                    TensuraStorages.getSpiritFrom(caster).setSpiritLevel(
                        io.github.manasmods.tensura.ability.magic.Element.FLAME,
                        io.github.manasmods.tensura.ability.magic.spiritual.SpiritualMagic.SpiritLevel.MEDIUM);
                    advance();
                }
                case 5 -> {
                    if (projectiles == 0 || enemy.getHealth() == 200) return;
                    check(projectiles == 1 && enemy.getHealth() < 200, "Fire Bolt completes native charge and damages intended victim");
                    var storage = SkillAPI.getSkillsFrom(caster);
                    check(storage.getHeldSkills().isEmpty(), "completed Fire Bolt clears held input");
                    advance();
                }
                case 6 -> {
                    if (SkillAPI.getSkillsFrom(caster).getHeldSkills().stream().noneMatch(held -> held.getSkill() == fire.getSkill())) return;
                    var board = level.getScoreboard();
                    var allies = board.addPlayerTeam("aci_test_allies");
                    board.addPlayerToTeam(caster.getScoreboardName(), allies);
                    board.addPlayerToTeam(enemy.getScoreboardName(), allies);
                    advance();
                }
                case 7 -> {
                    if (stageAge < 75) return;
                    check(projectiles == 1 && SkillAPI.getSkillsFrom(caster).getHeldSkills().isEmpty(),
                        "mid-charge alliance change prevents release and clears the hold");
                    check(preset.equals(TensuraStorages.getAbilityFrom(caster).getAbilitySlots()), "projectile and cancellation restore the original preset");
                    var board = level.getScoreboard();
                    board.removePlayerTeam(board.getPlayerTeam("aci_test_allies"));
                    advance();
                }
                case 8 -> {
                    var storage = SkillAPI.getSkillsFrom(caster);
                    if (storage.getHeldSkills().stream().noneMatch(held -> held.getSkill() == fire.getSkill())) return;
                    storage.updateSkill(fire.getSkill().createDefaultInstance(), true);
                    stage = 10;
                    stageAge = 0;
                }
                case 9 -> {
                    if (stageAge == 50) {
                        var adapter = AciApi.adapters(asmodeus).getFirst();
                        var nativeSkill = (io.github.manasmods.tensura.ability.TensuraSkill)asmodeus.getSkill();
                        System.out.printf("ACI-DEBUG Asmodeus hp=%f max=%f activate=%s interact=%s adapter=%s cost=%f aura cost=%f mastered=%s status=%s%n",
                            caster.getHealth(), caster.getMaxHealth(), asmodeus.canActivateSkill(caster, 3), asmodeus.canInteractSkill(caster),
                            adapter.eligible(caster, caster, asmodeus), nativeSkill.getMagiculeCost(caster, asmodeus, 3),
                            nativeSkill.getAuraCost(caster, asmodeus, 3), asmodeus.isMastered(caster), Combat.status(caster));
                    }
                    if (!asmodeus.onCoolDown(3) || caster.getHealth() <= 8) return;
                    check(caster.getHealth() > 8 && asmodeus.onCoolDown(3), "mastered Asmodeus heals a non-player and applies native cooldown");
                    uriel = learn(caster, "trnightmare:uriel_lord_of_oath");
                    uriel.setMastery(uriel.getMaxMastery());
                    enemy = spawn(EntityType.COW, 10.5, false);
                    stage = 11;
                    stageAge = 0;
                }
                case 11 -> {
                    var attribute = caster.getAttribute(TensuraAttributes.MULTILAYER_BARRIER);
                    var barrier = attribute.getModifier(BARRIER);
                    if (barrier == null || barrier.amount() <= 0) return;
                    check(barrier.amount() > 0 && uriel.onCoolDown(1), "Uriel mode 1 creates the native self barrier and applies cooldown");
                    uriel.setCoolDown(0, 1);
                    stage = 12;
                    stageAge = 0;
                }
                case 12 -> {
                    if (stageAge < 65) return;
                    var barrier = caster.getAttribute(TensuraAttributes.MULTILAYER_BARRIER).getModifier(BARRIER);
                    check(barrier != null && barrier.amount() > 0 && !uriel.onCoolDown(1),
                        "ACI leaves an existing Uriel barrier active even with cooldown cleared");
                    if (PATCH) {
                        check(ModList.get().isLoaded("lumi_asmodeus"), "legacy Luminous patch loads with ACI and the full stack");
                        var registry = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE;
                        var typeId = registry.keySet().stream().filter(id -> id.getNamespace().equals("tensura_neb")
                            && id.getPath().contains("luminous")).findFirst().orElseThrow();
                        var boss = (Mob)registry.get(typeId).create(level);
                        check(Combat.status(boss).contains("disabled"), "ACI leaves Luminous casting to native and legacy controllers");
                    }
                    finish();
                }
                case 10 -> {
                    if (stageAge < 10) return;
                    check(projectiles == 1 && SkillAPI.getSkillsFrom(caster).getHeldSkills().isEmpty(),
                        "replacing the live instance during charge prevents stale release");
                    CombatMemory.write(caster, enemy.getUUID(), "fixture/0", -12);
                    var restored = EntityType.ZOMBIE.create(level);
                    restored.load(caster.saveWithoutId(new net.minecraft.nbt.CompoundTag()));
                    check(CombatMemory.read(restored, enemy.getUUID(), "fixture/0") == -12,
                        "encounter memory survives native mob NBT serialization and reload");
                    finish();
                }
            }
        } catch (RuntimeException | LinkageError | AssertionError error) {
            done = true;
            System.err.println("ACI-FIXTURE-FAIL " + error);
            error.printStackTrace();
        }
    }

    private static void finish() {
        done = true;
        System.out.println("ACI-FIXTURE-DONE");
    }
}
