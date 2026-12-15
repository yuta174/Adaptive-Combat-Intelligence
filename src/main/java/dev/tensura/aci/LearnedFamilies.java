package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.entity.Mob;

/** Dedicated opt-in. Never enables the catch-all legacy policy. */
final class LearnedFamilies {
    static boolean candidate(Mob actor,ManasSkillInstance i){
        return Settings.makerFamilies && Settings.nightmaresMagic && !Settings.legacyNativeAdapters
            && i.getSkillId()!=null && "trnightmare".equals(i.getSkillId().getNamespace())
            && i.getSkill().getClass().getName().startsWith("com.github.hvnbael.trnightmare.ability.magic.maker.")
            && NightmaresSupport.matched() && VerifiedLanes.packFighter(actor,i);
    }

    static boolean allows(Mob actor,ManasSkillInstance i,AciApi.Adapter a){
        if (!candidate(actor,i) || a.mode()!=0) return false;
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
