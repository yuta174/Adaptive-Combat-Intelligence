package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.entity.Mob;

/** Dedicated opt-in. Never enables the catch-all legacy policy. */
final class LearnedFamilies {
    // These native selectors have distinct commitment and delayed-effect guards.
    // Accept only a known adapter object, never another registration for the same ID.
    static boolean fieldControl(Mob actor,ManasSkillInstance i) {
        if (!Settings.fieldControl || !Settings.nightmaresMagic || Settings.legacyNativeAdapters
                || i.getSkillId()==null || !NightmaresSupport.matched()) return false;
        return switch (i.getSkillId().toString()) {
            case "trnightmare:wood_bind", "trnightmare:isolate", "trnightmare:venom_dart" ->
                VerifiedLanes.packFighter(actor,i) && actor.getTarget() instanceof net.minecraft.world.entity.monster.Enemy
                && "minecraft".equals(net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE
                    .getKey(actor.getTarget().getType()).getNamespace())
                && NativeOwnership.singleOwnerLane(actor,actor.getTarget(),Combat.owner(actor));
            default -> false;
        };
    }

    static boolean fieldAdapter(Mob actor,ManasSkillInstance i,AciApi.Adapter a) {
        if (a.mode()!=0 || !fieldControl(actor,i)) return false;
        var adapters=switch(i.getSkillId().getPath()){
            case "isolate" -> NightmaresIsolate.get(i);
            case "wood_bind" -> NightmaresWoodBind.get(i);
            default -> NightmaresDarts.get(i);
        };
        return adapters.stream().anyMatch(mode->mode==a);
    }

    static boolean candidate(Mob actor,ManasSkillInstance i){
        if (MakerRoutes.enabled(i)) return MakerRoutes.accepts(actor,i);
        return Settings.makerFamilies && Settings.nightmaresMagic && !Settings.legacyNativeAdapters
            && i.getSkillId()!=null && "trnightmare".equals(i.getSkillId().getNamespace())
            && i.getSkill().getClass().getName().startsWith("com.github.hvnbael.trnightmare.ability.magic.maker.")
            && NightmaresSupport.matched() && VerifiedLanes.packFighter(actor,i);
    }

    static boolean allows(Mob actor,ManasSkillInstance i,AciApi.Adapter a){
        if (!candidate(actor,i) || a.mode()!=0) return false;
        if (MakerRoutes.enabled(i)) return MakerRoutes.resolve(i).stream().anyMatch(nativeMode->nativeMode==a);
        // Match the exact resolved native adapter. An external adapter cannot inherit this permission.
        return NightmaresLances.delayed(a) || NightmaresHammers.delayed(a)
            || NightmaresFloors.delayed(a) || NightmaresGeysers.delayed(a)
            || NightmaresBows.delayed(a) || NightmaresSaucers.delayed(a)
            || NightmaresPrisons.trackedControl(a) || NightmaresRamparts.trackedBuff(a)
            || NightmaresUnlimited.delayed(a) || NightmaresGrapples.grapple(a)
            || NightmaresBlades.trackedBuff(a) || NightmaresCannons.delayed(a)
            || NightmaresSupport.makerShield(a);
    }
}
