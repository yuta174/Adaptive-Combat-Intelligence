package dev.tensura.aci;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.skill.Skill;
import io.github.manasmods.tensura.ability.skill.unique.BerserkSkill;
import io.github.manasmods.tensura.ability.skill.unique.FalsifierSkill;
import java.util.function.Supplier;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import io.github.manasmods.tensura.util.ObjectSelectionHelper;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import net.minecraft.world.entity.*;
import java.util.*;
import java.lang.reflect.Field;
import static dev.tensura.aci.AciApi.Role.*;
/** Explicitly audited modes only. Never activates the rest of a multi-mode skill. */
final class AdvancedAdapters {
    private static final String P="io.github.manasmods.tensura.ability.skill.";
    private static final Map<Class<?>,List<AciApi.Adapter>> CACHE=new HashMap<>();
    static List<AciApi.Adapter> get(ManasSkillInstance i) {
        var uniqueBuff = uniqueBuff(i);
        return uniqueBuff != null ? List.of(uniqueBuff) : CACHE.computeIfAbsent(i.getSkill().getClass(), AdvancedAdapters::create);
    }
    private static List<AciApi.Adapter> create(Class<?> c){try{
        return switch(c.getName()){
            case P+"extra.SteelStrengthSkill" -> {var effect=Effects.resolve("tensura:STRENGTHEN");yield List.of(new AciApi.Adapter(){
                public AciApi.Role role(){return BUFF;} public int mode(){return 0;} public boolean pressed(){return true;} public double priority(){return 85;}
                public int castTicks(Mob e,ManasSkillInstance i){return 0;} public double range(Mob e,ManasSkillInstance i){return 1;} public LivingEntity select(Mob e,ManasSkillInstance i){return null;}
                public boolean eligible(Mob e,LivingEntity t,ManasSkillInstance i){return Settings.extraSkills&&t==e&&!i.isToggled()&&effect!=null&&!e.hasEffect(effect);}
            });}
            case P+"unique.DivineBerserkerSkill" -> List.of(DIVINE_BERSERKER);
            case P+"unique.HealerSkill" -> List.of(healer(c));
            case P+"unique.OppressorSkill" -> {Object cfg=config(c);yield List.of(movement(cfg,0,"repelRange",true),movement(cfg,1,"attractRange",false));}
            default -> List.of();
        };
    }catch(ReflectiveOperationException|RuntimeException|LinkageError ex){System.getLogger("TensuraACI").log(System.Logger.Level.WARNING,"Advanced adapter unavailable: "+c.getName(),ex);return List.of();}}
    private static final AciApi.Adapter RAGE = uniqueBuff(
        () -> TensuraMobEffects.getReference(TensuraMobEffects.STRENGTHEN), 68);
    private static final AciApi.Adapter CONCEALMENT = uniqueBuff(
        () -> TensuraMobEffects.getReference(TensuraMobEffects.FALSIFIER), 62);

    private static AciApi.Adapter uniqueBuff(Supplier<Holder<MobEffect>> effect, double priority) {
        return new StandardCast.Profile(BUFF, 0, priority, false, false,
            (actor, skill) -> 1, (actor, skill, range) -> null,
            (actor, target, skill) -> actor == target && !actor.isShiftKeyDown()
                && Combat.currentHostile(actor) != null && !actor.hasEffect(effect.get()),
            target -> null, true);
    }

    static AciApi.Adapter uniqueBuff(ManasSkillInstance instance) {
        if (instance.getSkillId() == null || instance.isToggled()
                || !(instance.getSkill() instanceof Skill skill)) return null;
        var type = skill.getClass();
        return switch (instance.getSkillId().toString()) {
            case "tensura:berserk" -> type == BerserkSkill.class && instance.getModes() == 2
                && "berserk.rage".equals(skill.getModeId(instance, 0)) ? RAGE : null;
            case "tensura:falsifier" -> type == FalsifierSkill.class && instance.getModes() == 3
                && "falsifier.concealment".equals(skill.getModeId(instance, 0)) ? CONCEALMENT : null;
            default -> null;
        };
    }

    private static final AciApi.Adapter DIVINE_BERSERKER = new AciApi.Adapter() {
        public AciApi.Role role() { return BUFF; }
        public int mode() { return 0; }
        public boolean pressed() { return true; }
        public boolean selfOnly() { return true; }
        public double priority() { return 66; }
        public int castTicks(Mob actor, ManasSkillInstance skill) { return 0; }
        public double range(Mob actor, ManasSkillInstance skill) { return 1; }
        public LivingEntity select(Mob actor, ManasSkillInstance skill) { return null; }
        public boolean eligible(Mob actor, LivingEntity target, ManasSkillInstance skill) {
            return actor == target && VerifiedLanes.divineBerserker(actor, skill, 0) && Combat.currentHostile(actor) != null
                && !actor.hasEffect(TensuraMobEffects.getReference(TensuraMobEffects.OGRE_BERSERKER));
        }
    };

    static boolean divineBerserker(AciApi.Adapter adapter) {
        return adapter == DIVINE_BERSERKER;
    }

    private static AciApi.Adapter healer(Class<?> type) throws ReflectiveOperationException {
        Object config = config(type);
        Field normal = config.getClass().getField("magiculeCostHP");
        Field master = config.getClass().getField("magiculeCostHPMastered");
        Field spirit = config.getClass().getField("magiculeCostSHP");
        return new AciApi.Adapter() {
            private static final double REACH = 5;
            public AciApi.Role role() { return HEAL; }
            public int mode() { return 0; }
            public boolean pressed() { return true; }
            public boolean sneakToHealOwner() { return true; }
            public double priority() { return 98; }
            public int castTicks(Mob actor, ManasSkillInstance skill) { return 0; }
            public double range(Mob actor, ManasSkillInstance skill) { return REACH; }
            public LivingEntity select(Mob actor, ManasSkillInstance skill) {
                return actor.isShiftKeyDown() ? ObjectSelectionHelper.getTargetingEntity(actor, REACH, false) : null;
            }
            public double estimatedMagiculeCost(Mob actor, LivingEntity target, ManasSkillInstance skill, double nativeCost) {
                try {
                    boolean mastered = skill.isMastered(actor);
                    double cost = (target.getMaxHealth() - target.getHealth()) * (mastered ? master : normal).getDouble(config);
                    if (mastered) {
                        double missingSpirit = target.getAttributeValue(TensuraAttributes.MAX_SPIRITUAL_HEALTH)
                            - TensuraStorages.getExistenceFrom(target).getSpiritualHealth();
                        cost += Math.max(0, missingSpirit) * spirit.getDouble(config);
                    }
                    return Math.max(nativeCost, cost);
                } catch (ReflectiveOperationException ex) {
                    return Double.POSITIVE_INFINITY;
                }
            }
            public boolean eligible(Mob actor, LivingEntity target, ManasSkillInstance skill) {
                return (Settings.uniqueSkills||VerifiedLanes.healer(actor,skill,0)) && (target == actor || actor.hasLineOfSight(target));
            }
        };
    }

    private static Object config(Class<?> c)throws ReflectiveOperationException{Field f=c.getDeclaredField("CONFIG");if(!f.trySetAccessible())throw new IllegalAccessException(c.getName());return f.get(null);}
    private static AciApi.Adapter movement(Object cfg,int mode,String field,boolean repel)throws ReflectiveOperationException{Field range=cfg.getClass().getField(field);return new AciApi.Adapter(){
        public AciApi.Role role(){return CONTROL;} public int mode(){return mode;} public double priority(){return repel?64:56;} public int castTicks(Mob e,ManasSkillInstance i){return 12;}
        public double range(Mob e,ManasSkillInstance i){try{return Math.min(16,range.getDouble(cfg));}catch(ReflectiveOperationException ex){return 0;}}
        public LivingEntity select(Mob e,ManasSkillInstance i){try{double r=range.getDouble(cfg);if(!Double.isFinite(r)||r<=0||r>64)return null;var h=ObjectSelectionHelper.getTargetingEntity(e,r,.75,false,true,true);var release=ObjectSelectionHelper.getTargetingEntity(e,r,.5,false,true,true);return h==release&&h instanceof LivingEntity l?l:null;}catch(ReflectiveOperationException ex){return null;}}
        public boolean eligible(Mob e,LivingEntity t,ManasSkillInstance i){if(!Settings.uniqueSkills||t==null||i.isToggled()||(i.getTag()!=null&&i.getTag().getBoolean("masteryPower")))return false;double d=e.distanceTo(t);return repel?d<=4&&e.getHealth()<e.getMaxHealth()*.55f:d>=6&&d<=16&&e.getHealth()>=e.getMaxHealth()*.65f;}
    };}
}
