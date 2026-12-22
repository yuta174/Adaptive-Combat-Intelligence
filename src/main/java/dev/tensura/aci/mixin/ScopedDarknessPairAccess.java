package dev.tensura.aci.mixin;
import dev.tensura.aci.ScopedDarknessPair;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import java.util.*;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.gen.Accessor;

public interface ScopedDarknessPairAccess {
    @Pseudo @Mixin(targets=ScopedDarknessPair.REALM_CLASS,remap=false)
    interface Realm {
        @Accessor("REALMS") static Map<UUID,?> aci$darkRealms(){throw new AssertionError();}
    }
    @Pseudo @Mixin(targets=ScopedDarknessPair.BLADE_CLASS,remap=false)
    interface Blade {
        @Accessor("BLADES") static Map<UUID,?> aci$darkBlades(){throw new AssertionError();}
        @Accessor("BONUSES") static List<?> aci$darkBonuses(){throw new AssertionError();}
    }
    @Pseudo @Mixin(targets=ScopedDarknessPair.REALM_ROW,remap=false)
    interface RealmRow extends ScopedDarknessPair.NativeRow {
        @Override @Accessor("caster") LivingEntity aci$darkOwner();
        @Override @Accessor("instance") ManasSkillInstance aci$darkSkill();
        @Override @Accessor("mode") int aci$darkMode();
        @Override @Accessor("started") long aci$darkTime();
        @Override @Accessor("source") DamageSource aci$darkSource();
    }
    @Pseudo @Mixin(targets=ScopedDarknessPair.BLADE_ROW,remap=false)
    interface BladeRow extends ScopedDarknessPair.NativeRow {
        @Override @Accessor("entity") LivingEntity aci$darkOwner();
        @Override @Accessor("instance") ManasSkillInstance aci$darkSkill();
        @Override @Accessor("mode") int aci$darkMode();
        @Override @Accessor("until") long aci$darkTime();
        @Override @Accessor("source") DamageSource aci$darkSource();
    }
    @Pseudo @Mixin(targets=ScopedDarknessPair.BLADE_BONUS,remap=false)
    interface BonusRow extends ScopedDarknessPair.NativeBonus {
        @Override @Accessor("target") LivingEntity aci$darkVictim();
        @Override @Accessor("source") DamageSource aci$darkBonusSource();
        @Override @Accessor("amount") float aci$darkAmount();
    }
}
