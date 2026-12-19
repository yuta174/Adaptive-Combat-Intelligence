package dev.tensura.aci;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.skill.Skill;
import io.github.manasmods.tensura.ability.skill.unique.AbsoluteSeveranceSkill;
import io.github.manasmods.tensura.ability.skill.unique.BerserkSkill;
import io.github.manasmods.tensura.ability.skill.unique.FalsifierSkill;
import io.github.manasmods.tensura.ability.skill.unique.SeerSkill;
import io.github.manasmods.tensura.ability.skill.unique.RoyalBeastSkill;
import io.github.manasmods.tensura.ability.skill.intrinsic.BeastTransformationSkill;
import io.github.manasmods.tensura.ability.skill.intrinsic.OgreBerserkerSkill;
import io.github.manasmods.tensura.data.TensuraTags;
import io.github.manasmods.tensura.ability.skill.intrinsic.DragonModeSkill;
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
        if (GuardianWall.matches(i)) return List.of(GuardianWall.INPUT);
        if (ChefSelfHeal.invigorate(i)) return List.of(ChefSelfHeal.INVIGORATE);
        if (ChefSelfHeal.matches(i)) return List.of(ChefSelfHeal.INPUT);
        if (transformation(i)) return List.of(TRANSFORM);
        var uniqueBuff = uniqueBuff(i);
        return uniqueBuff != null ? List.of(uniqueBuff) : CACHE.computeIfAbsent(i.getSkill().getClass(), AdvancedAdapters::create);
    }
    private static List<AciApi.Adapter> create(Class<?> c){try{
        return switch(c.getName()){
            case P+"extra.SteelStrengthSkill" -> {var effect=Effects.resolve("tensura:STRENGTHEN");yield List.of(new AciApi.Adapter(){
                public AciApi.Role role(){return BUFF;} public int mode(){return 0;} public boolean pressed(){return true;} public double priority(){return 85;}
                public int castTicks(Mob e,ManasSkillInstance i){return 0;} public double range(Mob e,ManasSkillInstance i){return 1;} public LivingEntity select(Mob e,ManasSkillInstance i){return null;}
                public boolean eligible(Mob e,LivingEntity t,ManasSkillInstance i){return t==e && !i.isToggled() && effect!=null && !e.hasEffect(effect)
                    && (Settings.extraSkills || VerifiedLanes.fieldSteel(e,i));}
            });}
            case P+"unique.DivineBerserkerSkill" -> List.of(DIVINE_BERSERKER);
            case P+"unique.HealerSkill" -> List.of(healer(c));
            case P+"unique.OppressorSkill" -> {Object cfg=config(c);
                var repel = movement(cfg,0,"repelRange",true);
                var attract = movement(cfg,1,"attractRange",false);
                yield Settings.oppressorPress && !Settings.legacyNativeAdapters
                    ? List.of(repel, attract, OppressorPress.OPPRESS, OppressorPress.BLEVE)
                    : List.of(repel, attract);
            }
            default -> List.of();
        };
    }catch(ReflectiveOperationException|RuntimeException|LinkageError ex){System.getLogger("TensuraACI").log(System.Logger.Level.WARNING,"Advanced adapter unavailable: "+c.getName(),ex);return List.of();}}
    private static final AciApi.Adapter RAGE = uniqueBuff(
        () -> TensuraMobEffects.getReference(TensuraMobEffects.STRENGTHEN), 68, false);
    private static final AciApi.Adapter CONCEALMENT = uniqueBuff(
        () -> TensuraMobEffects.getReference(TensuraMobEffects.FALSIFIER), 62, false);
    private static final AciApi.Adapter SEVERANCE_COAT = uniqueBuff(
        () -> TensuraMobEffects.getReference(TensuraMobEffects.SEVERANCE_BLADE), 64, true);
    private static final AciApi.Adapter FUTURE_VISION = uniqueBuff(
        () -> TensuraMobEffects.getReference(TensuraMobEffects.FUTURE_VISION), 65, true);

    private static AciApi.Adapter uniqueBuff(Supplier<Holder<MobEffect>> effect, double priority, boolean staged) {
        return new StandardCast.Profile(BUFF, 0, priority, false, false,
            (actor, skill) -> 1, (actor, skill, range) -> null,
            (actor, target, skill) -> actor == target && !actor.isShiftKeyDown()
                && (staged ? Settings.experimentalUniqueSelfBuffs && VerifiedLanes.baseUniqueBuff(actor, skill)
                    && Combat.currentHostile(actor) instanceof Mob : Combat.currentHostile(actor) != null)
                && !actor.hasEffect(effect.get()),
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
            case "tensura:absolute_severance" -> Settings.experimentalUniqueSelfBuffs
                && type == AbsoluteSeveranceSkill.class && instance.getModes() == 2
                && "absolute_severance.coat".equals(skill.getModeId(instance, 0)) ? SEVERANCE_COAT : null;
            case "tensura:seer" -> Settings.experimentalUniqueSelfBuffs
                && type == SeerSkill.class && instance.getModes() == 1
                && "default".equals(skill.getModeId(instance, 0)) ? FUTURE_VISION : null;
            default -> null;
        };
    }

    // One native mode-0 press. A second press can cancel a form, even during cooldown.
    static boolean transformation(ManasSkillInstance i) {
        if ((!Settings.learnedTransformations && !Settings.evolvedDragonMode)
                || i.getSkillId() == null || i.getModes() != 1
                || i.isToggled() || !(i.getSkill() instanceof Skill skill)) return false;
        if ("tensura:dragon_mode".equals(i.getSkillId().toString()))
            return Settings.evolvedDragonMode && skill.getClass() == DragonModeSkill.class;
        if (!Settings.learnedTransformations) return false;
        return switch (i.getSkillId().toString()) {
            case "tensura:royal_beast" -> skill.getClass() == RoyalBeastSkill.class;
            case "tensura:beast_transformation" -> skill.getClass() == BeastTransformationSkill.class;
            case "tensura:ogre_berserker" -> skill.getClass() == OgreBerserkerSkill.class;
            default -> false;
        };
    }

    static boolean canTransform(Mob actor, ManasSkillInstance i) {
        if (!transformation(i)) return false;
        boolean dragon = i.getSkill().getClass() == DragonModeSkill.class;
        if (!(dragon ? VerifiedLanes.evolvedDragon(actor,i) : VerifiedLanes.baseUniqueBuff(actor,i))
                || actor.isBaby() || actor.isVehicle() || actor.isPassenger() || actor.isShiftKeyDown()
                || !(Combat.currentHostile(actor) instanceof Mob) || i.onCoolDown(0)) return false;
        // Both Beast skills share an effect. Check it explicitly as well as the native
        // transformation tag so a modified tag cannot turn a refresh into a cancel.
        return (!dragon || !actor.hasEffect(TensuraMobEffects.getReference(TensuraMobEffects.DRAGON_MODE)))
            && !actor.hasEffect(TensuraMobEffects.getReference(TensuraMobEffects.BEAST_TRANSFORMATION))
            && !actor.hasEffect(TensuraMobEffects.getReference(TensuraMobEffects.OGRE_BERSERKER))
            && actor.getActiveEffects().stream().noneMatch(e -> e.getEffect().is(TensuraTags.MobEffects.TRANSFORMATION));
    }

    static final AciApi.Adapter TRANSFORM = new StandardCast.Profile(BUFF, 0, 66, false, false,
        (actor, skill) -> 1, (actor, skill, range) -> null,
        (actor, target, skill) -> actor == target && canTransform(actor,skill),
        target -> null, true);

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
                return (Settings.uniqueSkills||VerifiedLanes.healer(actor,skill,0)) && (target == actor || actor.hasLineOfSight(target))
                    || (target == actor && VerifiedLanes.spiritHealer(actor,skill));
            }
        };
    }

    private static Object config(Class<?> c)throws ReflectiveOperationException{Field f=c.getDeclaredField("CONFIG");if(!f.trySetAccessible())throw new IllegalAccessException(c.getName());return f.get(null);}
    private static AciApi.Adapter movement(Object cfg,int mode,String field,boolean repel)throws ReflectiveOperationException{Field range=cfg.getClass().getField(field);return new AciApi.Adapter(){
        public AciApi.Role role(){return CONTROL;} public int mode(){return mode;} public double priority(){return repel?64:56;} public int castTicks(Mob e,ManasSkillInstance i){return 12;}
        public double range(Mob e,ManasSkillInstance i){try{return Math.min(16,range.getDouble(cfg));}catch(ReflectiveOperationException ex){return 0;}}
        private boolean scoped(){ return Settings.oppressorMovement && !Settings.legacyNativeAdapters; }

        public LivingEntity select(Mob e,ManasSkillInstance i){
            try {
                double r=range.getDouble(cfg);
                if(!Double.isFinite(r)||r<=0||r>64)return null;
                var held=ObjectSelectionHelper.getTargetingEntity(e,r,.75,false,true,true);
                var release=ObjectSelectionHelper.getTargetingEntity(e,r,.5,false,true,true);
                if(held!=release || !(held instanceof LivingEntity target))return null;
                // Native payment precedes the release ray. Also require an unobstructed center lock.
                if(scoped() && (target!=Combat.currentHostile(e)
                        || ObjectSelectionHelper.getTargetingEntity(LivingEntity.class,e,r,0,false)!=target))return null;
                return target;
            }catch(ReflectiveOperationException ex){return null;}
        }

        public boolean eligible(Mob e,LivingEntity t,ManasSkillInstance i){
            if(t==null||i.isToggled()||(i.getTag()!=null&&i.getTag().getBoolean("masteryPower")))return false;
            if(scoped()){
                if(!VerifiedLanes.displacementCaster(e,i) || t!=Combat.currentHostile(e)
                        || !e.hasLineOfSight(t) || i.onCoolDown(mode)
                        || t.getType().is(io.github.manasmods.tensura.data.TensuraEntityTags.NO_FORCED_MOVE))return false;
                var skill=(io.github.manasmods.tensura.ability.skill.unique.OppressorSkill)i.getSkill();
                var settings=(io.github.manasmods.tensura.config.ability.skill.UniqueSkillConfig.Oppressor)cfg;
                if(settings.maxScale!=10 || (repel?settings.repelRange!=10:settings.attractRange!=30)
                        || skill.getMagiculeCost(e,i,mode)!=50 || skill.getAuraCost(e,i,mode)!=0)return false;
            }else if(!Settings.uniqueSkills)return false;
            double d=e.distanceTo(t);
            return repel?d<=4&&e.getHealth()<e.getMaxHealth()*.55f:d>=6&&d<=16&&e.getHealth()>=e.getMaxHealth()*.65f;
        }
    };}
}
