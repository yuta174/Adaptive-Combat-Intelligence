package dev.tensura.aci;

import io.github.manasmods.manascore.race.api.ManasRace;
import io.github.manasmods.manascore.race.api.RaceAPI;
import io.github.manasmods.manascore.skill.api.ManasSkill;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.battlewill.Battlewill;
import io.github.manasmods.tensura.ability.magic.Magic;
import io.github.manasmods.tensura.ability.skill.Skill;
import io.github.manasmods.tensura.race.TensuraRace;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.Locale;
import java.util.Objects;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.storage.LevelResource;

/** Registry discovery never activates an ability or changes a race. */
final class NativeInventory {
    private NativeInventory() {}

    static int export(CommandSourceStack source) {
        Path dir = source.getServer().getWorldPath(LevelResource.ROOT).resolve("aci-inventory");
        try {
            if (Files.isSymbolicLink(dir)) throw new IOException("inventory directory is a symlink");
            Files.createDirectories(dir);
            var skills = SkillAPI.getSkillRegistry();
            var races = RaceAPI.getRaceRegistry();
            Path skillFile = Files.createTempFile(dir, "skills-", ".tsv");
            Path raceFile = Files.createTempFile(dir, "races-", ".tsv");
            try (var sw = Files.newBufferedWriter(skillFile); var rw = Files.newBufferedWriter(raceFile)) {
                row(sw, "namespace", "id", "category", "implementation", "press", "hold", "release", "tick", "coverage");
                for (var id : skills.getIds().stream().sorted().toList()) {
                    ManasSkill skill = skills.get(id);
                    if (skill == null) continue;
                    Class<?> cls = skill.getClass();
                    try {
                        row(sw, id.getNamespace(), id.toString(), category(skill), cls.getName(),
                            hook(cls,"onPressed",ManasSkillInstance.class,LivingEntity.class,int.class,int.class),
                            hook(cls,"onHeld",ManasSkillInstance.class,LivingEntity.class,int.class,int.class),
                            hook(cls,"onRelease",ManasSkillInstance.class,LivingEntity.class,int.class,int.class,int.class),
                            hook(cls,"onTick",ManasSkillInstance.class,LivingEntity.class), "discovered-only");
                    } catch (RuntimeException | LinkageError incompatible) {
                        row(sw,id.getNamespace(),id.toString(),"unknown",cls.getName(),"-","-","-","-","metadata-error");
                    }
                }
                row(rw, "namespace", "id", "implementation", "branch_status");
                for (var id : races.getIds().stream().sorted().toList()) {
                    ManasRace race = races.get(id);
                    if (race != null) row(rw,id.getNamespace(),id.toString(),race.getClass().getName(),"requires-actor-probe");
                }
            }
            source.sendSuccess(() -> Component.literal("ACI catalog saved in world/aci-inventory: "
                + skillFile.getFileName() + ", " + raceFile.getFileName() + ". Registry entries, not verified coverage."),false);
            return 1;
        } catch (IOException ex) {
            source.sendFailure(Component.literal("Could not write the ACI inventory: " + ex.getClass().getSimpleName()));
            return 0;
        }
    }

    static int inspectBranches(CommandSourceStack source, Mob mob) {
        try {
            var storage = RaceAPI.getRaceFrom(mob);
            var race = storage == null ? null : storage.getRace().orElse(null);
            if (race == null) {
                var origin=NativeOrigins.origin(mob);
                source.sendSystemMessage(Component.literal("No ManasCore race bound. Native origin candidate "
                    + (origin==null?"unavailable":origin.toString()) + ". Preview only."));
                return 1;
            }
            source.sendSystemMessage(Component.literal("Native race " + race.getRaceId()
                + ". Preview only; no evolution, costs or rewards are applied."));
            var next = race.getNextEvolutions(mob);
            if (next == null || next.isEmpty()) {
                source.sendSystemMessage(Component.literal("No normal branch exposed for this mob. This does not rule out naming or awakening paths."));
                return 1;
            }
            for (var target : next.stream().filter(Objects::nonNull)
                    .sorted(Comparator.comparing(x -> String.valueOf(x.getRegistryName()))).limit(64).toList()) {
                try {
                    ResourceLocation id = target.getRegistryName();
                    float value = race.getEvolutionProgress(mob,target);
                    String progress = Float.isFinite(value) ? String.format(Locale.ROOT,"%.1f%%",value) : "unknown";
                    String requirements = target instanceof TensuraRace tr
                        ? tr.getEvolutionRequirements(race,mob).keySet().stream()
                            .map(x -> x.getClass().getSimpleName()).distinct().sorted().toList().toString()
                        : "[provider-specific]";
                    source.sendSystemMessage(Component.literal(id + " · native progress " + progress
                        + " · " + requirements + " · normal branch criteria "
                        + (NormalBranches.accepts(race,mob,target)?"met":"unsupported or unmet")
                        + " · subject to actor and provider checks"));
                } catch (RuntimeException | LinkageError incompatible) {
                    source.sendSystemMessage(Component.literal("Branch metadata unavailable from " + target.getClass().getName()));
                }
            }
            if (next.size() > 64) source.sendSystemMessage(Component.literal("Showing up to 64 normal branches."));
            return 1;
        } catch (RuntimeException | LinkageError incompatible) {
            source.sendFailure(Component.literal("This provider could not report NPC race branches."));
            return 0;
        }
    }

    private static String category(ManasSkill skill) {
        if (skill instanceof Skill s) return s.getType().name().toLowerCase(Locale.ROOT);
        if (skill instanceof Magic) return "magic";
        if (skill instanceof Battlewill) return "battlewill";
        return "provider-specific";
    }

    private static String hook(Class<?> cls,String name,Class<?>... signature) {
        try {
            Class<?> owner = cls.getMethod(name,signature).getDeclaringClass();
            return owner == ManasSkill.class ? "-" : owner.getName();
        } catch (NoSuchMethodException ex) {
            return "unknown";
        }
    }

    private static void row(BufferedWriter writer,String... cells) throws IOException {
        writer.write(String.join("\t",cells));
        writer.newLine();
    }
}
