package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.TensuraSkill;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.storage.ability.AbilitySlot;
import java.util.function.BooleanSupplier;
import net.minecraft.world.entity.Mob;

/** Restores a temporary empty-slot assignment before returning to the mob's normal tick. */
record NativeSlot(int preset, int index, AbilitySlot original, boolean temporary) {
    static NativeSlot choose(Mob actor, ManasSkillInstance instance, int mode, boolean allowTemporary) {
        var abilities = TensuraStorages.getAbilityFrom(actor);
        int preset = abilities.getActivePreset();
        var slots = abilities.getAbilitySlots(preset);
        int empty = -1;
        for (int index = 0; index < slots.size(); index++) {
            AbilitySlot slot = slots.get(index);
            if (slot.getSkill() == instance.getSkill() && slot.getMode() == mode) {
                return new NativeSlot(preset, index, slot, false);
            }
            if (empty < 0 && slot.isEmpty()) empty = index;
        }
        if (!allowTemporary || empty < 0 || !(instance.getSkill() instanceof TensuraSkill nativeSkill)
                || !nativeSkill.canBeSlotted(instance, actor, mode)) return null;
        return new NativeSlot(preset, empty, slots.get(empty), true);
    }

    boolean perform(Mob actor, ManasSkillInstance instance, int mode, BooleanSupplier action) {
        var abilities = TensuraStorages.getAbilityFrom(actor);
        if (abilities.getActivePreset() != preset) return false;
        var slots = abilities.getAbilitySlots(preset);
        if (index >= slots.size() || slots.get(index) != original) return false;
        if (!temporary) return abilities.isAbilityInActivePreset(index, instance.getSkill(), mode) && action.getAsBoolean();
        if (!original.isEmpty() || !(instance.getSkill() instanceof TensuraSkill nativeSkill)
                || !nativeSkill.canBeSlotted(instance, actor, mode)) return false;
        var input = new AbilitySlot(instance.getSkill(), mode);
        var masking=ScopedActionSlotMask.begin(instance,original,input);
        try {
            slots.set(index,input);
            return action.getAsBoolean();
        } finally {
            try {
                if ((masking==null||masking.owns())&&index < slots.size() && slots.get(index) == input
                        && input.getSkill() == instance.getSkill() && input.getMode() == mode) slots.set(index, original);
            } finally{if(masking!=null)masking.close();}
        }
    }
}
