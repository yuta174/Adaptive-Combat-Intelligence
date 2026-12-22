package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Mob;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

final class Diagnostics {
    static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("aci")
            .requires(source -> source.hasPermission(2))
            .then(entitySwitch("disable", true))
            .then(entitySwitch("enable", false))
            .then(Commands.literal("catalog").executes(context -> NativeInventory.export(context.getSource())))
            .then(Commands.literal("evolve-race")
                .then(Commands.argument("mob", EntityArgument.entity())
                    .then(Commands.argument("race",net.minecraft.commands.arguments.ResourceLocationArgument.id())
                        .executes(context -> {
                            if (!(EntityArgument.getEntity(context,"mob") instanceof Mob mob)) return requireMob(context.getSource());
                            var id=net.minecraft.commands.arguments.ResourceLocationArgument.getId(context,"race");
                            return NaturalNpcEvolution.manual(context.getSource(),mob,()->ManualRaceEvolution.request(context.getSource(),mob,id));
                        }))))
            .then(Commands.literal("evolve-form")
                .then(Commands.argument("mob", EntityArgument.entity()).executes(context -> {
                    if (!(EntityArgument.getEntity(context,"mob") instanceof Mob mob)) return requireMob(context.getSource());
                    return NaturalNpcEvolution.manual(context.getSource(),mob,()->NativeRacialForms.request(context.getSource(),mob));
                })))
            .then(Commands.literal("evolution-paths")
                .then(Commands.argument("mob", EntityArgument.entity()).executes(context -> {
                    if (!(EntityArgument.getEntity(context, "mob") instanceof Mob mob)) return requireMob(context.getSource());
                    return NaturalNpcEvolution.manual(context.getSource(),mob,()->NativeInventory.inspectBranches(context.getSource(),mob));
                })))
            .then(Commands.literal("stats").executes(context -> {
                var source = context.getSource();
                source.sendSystemMessage(Component.literal(Combat.stats(source.getLevel()).report()));
                return 1;
            }))
            .then(Commands.literal("memory")
                .then(Commands.argument("mob", EntityArgument.entity()).executes(context -> {
                    if (!(EntityArgument.getEntity(context, "mob") instanceof Mob mob)) return requireMob(context.getSource());
                    var source = context.getSource();
                    var encounter = Combat.encounterMemory(mob);
                    var saved = CombatMemory.saved(mob);
                    source.sendSystemMessage(Component.literal("ACI encounter memory " + encounter.size()
                        + ", saved observations " + saved.size() + " (persistence "
                        + (Settings.persistentMemory ? "enabled" : "disabled") + ")"));
                    encounter.entrySet().stream().sorted(java.util.Map.Entry.comparingByKey()).limit(16).forEach(entry ->
                        source.sendSystemMessage(Component.literal("Encounter " + entry.getKey() + " = " + entry.getValue())));
                    saved.entrySet().stream().limit(16).forEach(entry ->
                        source.sendSystemMessage(Component.literal("Saved " + entry.getKey() + " = " + entry.getValue())));
                    if (encounter.size() > 16 || saved.size() > 16)
                        source.sendSystemMessage(Component.literal("Showing up to 16 observations per list."));
                    return 1;
                })).then(Commands.literal("clear").then(Commands.argument("mob", EntityArgument.entity()).executes(context -> {
                    if (!(EntityArgument.getEntity(context, "mob") instanceof Mob mob)) return requireMob(context.getSource());
                    Combat.clearMemory(mob);
                    context.getSource().sendSystemMessage(Component.literal("ACI combat observations cleared for " + mob.getStringUUID()));
                    return 1;
                }))))
            .then(Commands.literal("nightmare-discovery")
                .then(Commands.argument("mob", EntityArgument.entity()).executes(context -> {
                    if (!(EntityArgument.getEntity(context, "mob") instanceof Mob mob)) return requireMob(context.getSource());
                    var report = NightmareDiscovery.report(mob);
                    var source = context.getSource();
                    source.sendSystemMessage(Component.literal("ACI Nightmare discovery: " + report.status()
                        + "; learned overlap=" + report.shared() + ", candidates outside learned storage="
                        + report.providerOnly() + ". No casting enabled."));
                    report.learned().forEach(row -> source.sendSystemMessage(Component.literal(
                        row.id() + ": NightmareUtils " + (row.inProvider() ? "candidate" : "not discovered")
                        + "; ACI " + row.coverage().describe())));
                    return 1;
                })))
            .then(Commands.literal("coverage")
                .then(Commands.argument("mob", EntityArgument.entity()).executes(context -> {
                    if (!(EntityArgument.getEntity(context, "mob") instanceof Mob mob)) return requireMob(context.getSource());
                    var storage = SkillAPI.getSkillsFrom(mob);
                    if (storage == null) {
                        context.getSource().sendFailure(Component.literal("This mob has no ManasCore skill storage."));
                        return 0;
                    }
                    var source = context.getSource();
                    var learned = storage.getLearnedSkills().stream()
                        .sorted(java.util.Comparator.comparing(skill -> String.valueOf(skill.getSkillId()))).toList();
                    source.sendSystemMessage(Component.literal("ACI coverage: " + Combat.status(mob)
                        + ". Adapter availability is not permission to cast; config and native requirements still apply."));
                    learned.stream().limit(64).forEach(skill -> source.sendSystemMessage(Component.literal(
                        skill.getSkillId() + ": " + NativePassiveView.describe(mob,skill))));
                    if (learned.size() > 64) source.sendSystemMessage(Component.literal("Showing 64 of " + learned.size() + " learned skills."));
                    return 1;
                })))
            .then(Commands.literal("inspect")
                .then(Commands.argument("mob", EntityArgument.entity()).executes(context -> {
                    if (!(EntityArgument.getEntity(context, "mob") instanceof Mob mob)) {
                        context.getSource().sendFailure(Component.literal("ACI requires a mob."));
                        return 0;
                    }
                    var source = context.getSource();
                    var learned = SkillAPI.getSkillsFrom(mob).getLearnedSkills();
                    source.sendSystemMessage(Component.literal("ACI " + Combat.status(mob) + ". Learned skills " + learned.size()));
                    learned.stream().limit(32).forEach(skill -> source.sendSystemMessage(Component.literal(describe(skill))));
                    if (learned.size() > 32) source.sendSystemMessage(Component.literal("Showing the first 32 skills."));
                    return 1;
                }))));
    }

    private static com.mojang.brigadier.builder.LiteralArgumentBuilder<net.minecraft.commands.CommandSourceStack>
            entitySwitch(String action, boolean disabled) {
        return Commands.literal(action).then(Commands.argument("mob", EntityArgument.entity()).executes(context -> {
            if (!(EntityArgument.getEntity(context, "mob") instanceof Mob mob)) return requireMob(context.getSource());
            Combat.setAdminDisabled(mob, disabled);
            String status = disabled ? "ACI disabled for " : "ACI operator block removed for ";
            context.getSource().sendSystemMessage(Component.literal(status + mob.getStringUUID()));
            return 1;
        }));
    }

    private static int requireMob(net.minecraft.commands.CommandSourceStack source) {
        source.sendFailure(Component.literal("ACI requires a mob."));
        return 0;
    }

    private static String describe(ManasSkillInstance skill) {
        var modes = AciApi.supportedModes(skill);
        if (modes.isEmpty()) return skill.getSkillId() + (AciApi.supportsToggle(skill) ? " — toggle adapter" : AciApi.supportsTouch(skill) ? " — native touch adapter" : " — no adapter");
        var details = modes.stream().filter(mode -> mode < skill.getModes())
            .map(mode -> mode + " (" + skill.getCoolDown(mode) + " ticks cooldown)").toList();
        return skill.getSkillId() + " — native modes " + details;
    }

    private Diagnostics() {}
}
