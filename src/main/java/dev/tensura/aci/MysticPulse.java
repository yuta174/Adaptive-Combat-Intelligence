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

/** One native Mysticism pulse. Other native manual/AI input remains untouched. */
public final class MysticPulse {
    private MysticPulse() {}
    public interface Scoped {}
    static final AciApi.Adapter INPUT = new StandardCast.Profile(AciApi.Role.DAMAGE,0,63,false,false,
        (a,i)->4, (a,i,r)->Combat.currentHostile(a), MysticPulse::eligible, t->null, false,1);

    private static final String ID="mysticism:paralysis_transform",
        TYPE="io.github.Memoires.mysticism.ability.skill.intrinsic.ParalysisTransformSkill";
    static boolean matches(ManasSkillInstance i){
        if(ScopedMysticToxins.matches(i))return true;
        return Settings.enabled&&Settings.verifiedDefaults&&Settings.mysticPulse&&!Settings.legacyNativeAdapters
            && i!=null&&i.getSkillId()!=null&&ID.equals(i.getSkillId().toString())&&i.getModes()==1
            && i.getSkill() instanceof Scoped && TYPE.equals(i.getSkill().getClass().getName());
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        return matches(i)&&eligible(a,Combat.currentHostile(a),i);
    }
    private static boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){
        if(ScopedMysticToxins.matches(i))return ScopedMysticToxins.eligible(a,t,i,true);
        if(!matches(i)||a.getClass()!=net.minecraft.world.entity.monster.Zombie.class||!(t instanceof Mob foe)
                ||AddonPressLanes.opponent(a,i)!=t||!a.hasLineOfSight(t)||a.distanceToSqr(t)>16
                ||t.isInvulnerable()||t.hurtTime!=0||i.onCoolDown(0)
                ||t.hasEffect(TensuraMobEffects.getReference(TensuraMobEffects.PARALYSIS))
                ||a.hasEffect(TensuraMobEffects.getReference(TensuraMobEffects.MAGIC_INTERFERENCE)))return false;
        var cfg=ConfigRegistry.getConfig(IntrinsicSkillConfig.class).ElementalTransform;
        var skill=i.getSkill();
        return cfg.radius==5&&cfg.damage==2&&cfg.effectDuration==160&&cfg.magiculeCost==30
            &&skill instanceof io.github.manasmods.tensura.ability.skill.Skill nativeSkill
            &&nativeSkill.getMagiculeCost(a,i,0)==30&&nativeSkill.getAuraCost(a,i,0)==0
            &&skill instanceof io.github.manasmods.tensura.effect.template.ITransformation transform&&!transform.isAlreadyTransformed(a,null);
    }
    public static boolean blockSecondary(LivingEntity actor,ManasSkillInstance i){
        return Combat.ownsMysticInput(actor,i);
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
        if(ScopedMysticToxins.matches(input.skill()))return ScopedMysticToxins.run(input,key);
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
