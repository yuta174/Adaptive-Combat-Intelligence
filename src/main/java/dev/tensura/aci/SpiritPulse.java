package dev.tensura.aci;

import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.skill.ElementalTransformSkill;
import io.github.manasmods.tensura.ability.skill.intrinsic.*;
import io.github.manasmods.tensura.config.ability.skill.IntrinsicSkillConfig;
import io.github.manasmods.tensura.entity.monster.*;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import io.github.manasmods.tensura.storage.TensuraStorages;
import java.util.function.BooleanSupplier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;

/** Restrict a single native transformation tick to an existing mutual fight. */
public final class SpiritPulse {
    private SpiritPulse() {}
    public interface Scoped {}
    static final AciApi.Adapter INPUT = new StandardCast.Profile(AciApi.Role.DAMAGE,0,63,false,false,
        (a,i)->4, (a,i,r)->Combat.currentHostile(a), SpiritPulse::eligible, t->null, false,1);

    static boolean matches(ManasSkillInstance i) {
        if ((!Settings.spiritPulse && !Settings.serpentWind) || i.getSkillId()==null || !(i.getSkill() instanceof Scoped)
                || i.getModes()!=1) return false;
        var type=i.getSkill().getClass();
        if (type==WindTransformSkill.class)
            return Settings.serpentWind && !Settings.legacyNativeAdapters
                && "tensura:wind_transform".equals(i.getSkillId().toString());
        if (!Settings.spiritPulse) return false;
        return switch (i.getSkillId().toString()) {
            case "tensura:water_transform" -> type==WaterTransformSkill.class;
            case "tensura:earth_transform" -> type==EarthTransformSkill.class;
            case "tensura:space_transform" -> type==SpaceTransformSkill.class;
            default -> false;
        };
    }

    private static boolean eligible(Mob a, LivingEntity t, ManasSkillInstance i) {
        if (!(t instanceof Mob foe) || !(foe instanceof Enemy)
                || foe instanceof net.minecraft.world.entity.NeutralMob || foe.getTarget()!=a
                || !Combat.ordinaryMovementMob(foe) || Combat.owner(foe)!=null
                || !VerifiedLanes.spiritPulse(a,i) || !Combat.stillTargets(a,t)
                || a.distanceToSqr(t)>16 || i.shouldRemove() || i.onCoolDown(0)
                || a.hasEffect(TensuraMobEffects.getReference(TensuraMobEffects.MAGIC_INTERFERENCE))) return false;
        var s=(ElementalTransformSkill)i.getSkill();
        var cfg=ConfigRegistry.getConfig(IntrinsicSkillConfig.class).ElementalTransform;
        if (cfg.radius!=5 || cfg.damage!=2 || cfg.effectDuration!=160 || cfg.magiculeCost!=30
                || s.getMagiculeCost(a,i,0)!=30 || s.getAuraCost(a,i,0)!=0
                || s.isAlreadyTransformed(a,null)) return false;
        // Tail Swing can already paralyze without using this learned transformation.
        if (s instanceof WindTransformSkill)
            return a.getClass()==FeatheredSerpentEntity.class && a.hasLineOfSight(t)
                && !t.isInvulnerable() && t.hurtTime==0
                && !t.hasEffect(TensuraMobEffects.getReference(TensuraMobEffects.PARALYSIS));
        if (s instanceof WaterTransformSkill)
            return a.getClass()==AquaFrogEntity.class && !t.hasEffect(MobEffects.POISON);
        if (s instanceof EarthTransformSkill)
            return a.getClass()==BeastGnomeEntity.class
                && !t.hasEffect(TensuraMobEffects.getReference(TensuraMobEffects.BURDEN));
        return s instanceof SpaceTransformSkill && a.getClass()==WingedCatEntity.class
            && !t.hasEffect(MobEffects.WEAKNESS);
    }

    private static final ThreadLocal<Scope> CURRENT=new ThreadLocal<>();
    private static final class Scope {
        final Combat.FieldInput input;
        final int key;
        boolean attempted, paid, dispatched;
        Scope(Combat.FieldInput input,int key){this.input=input;this.key=key;}
        boolean valid() {
            var a=input.actor(); var t=input.target(); var i=input.skill();
            return Settings.enabled && a.isAlive() && !a.isRemoved() && a.level() instanceof ServerLevel level && level.getServer().isSameThread()
                && level.getEntity(a.getUUID())==a && level.getEntity(t.getUUID())==t
                && input.owner()==null && Combat.eligibleBaseDelayedAttack(a,t)
                && SkillAPI.getSkillsFrom(a).getSkill(i.getSkillId()).orElse(null)==i
                && TensuraStorages.getAbilityFrom(a).isAbilityInActivePreset(key,i.getSkill(),0)
                && eligible(a,t,i);
        }
    }

    static boolean run(Combat.FieldInput input,int key) {
        if (CURRENT.get()!=null) return false;
        Scope scope=new Scope(input,key);
        if (!scope.valid()) return false;
        int max=input.skill().getMaxHeldTime(input.actor());
        if (max!=-1 && max<1) return false;
        CURRENT.set(scope);
        try {
            input.skill().onHeld(input.actor(),0,0);
            return scope.dispatched;
        } finally { CURRENT.remove(); }
    }

    public static boolean outOfEnergy(LivingEntity actor,ManasSkillInstance i,int mode,BooleanSupplier nativeCheck) {
        var s=CURRENT.get();
        if (s==null || actor!=s.input.actor()) return nativeCheck.getAsBoolean();
        if (s.attempted || i!=s.input.skill() || mode!=0 || !s.valid()) return true;
        s.attempted=true;
        s.paid=!nativeCheck.getAsBoolean();
        return !s.paid;
    }

    public static boolean allow(LivingEntity actor,ManasSkillInstance i,LivingEntity victim,int ticks,int mode) {
        var s=CURRENT.get();
        if (s==null || actor!=s.input.actor()) return true;
        if (!s.paid || s.dispatched || ticks!=0 || mode!=0 || i!=s.input.skill()
                || victim!=s.input.target() || !s.valid()) return false;
        s.dispatched=true;
        return true;
    }
}
