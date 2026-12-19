package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.skill.common.CoercionSkill;
import io.github.manasmods.tensura.effect.template.TensuraMobEffect;
import io.github.manasmods.tensura.race.RaceUtils;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import io.github.manasmods.tensura.util.EnergyHelper;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.ElderGuardian;
import io.github.manasmods.tensura.entity.monster.DirewolfEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Exact Common Coercion scope. Its native control effects run individually, on one opponent only. */
public final class DirectCoercion {
    static final ResourceLocation ID=ResourceLocation.parse("tensura:coercion");
    private static final ThreadLocal<Cast> ACTIVE=new ThreadLocal<>();
    private record Config(double cost,double range,double multiplier,int duration,int cooldown,int maxFear) {}
    private record Sample(AABB bounds,Vec3 point,Vec3 eye,Vec3 look) {}
    private record Strength(double scale,double casterEP,double targetEP,int amplifier) {}
    private static final class Cast {
        final Mob caster;
        final LivingEntity target;
        final ManasSkillInstance skill;
        final Config config;
        final Strength strength;
        Sample sample;
        boolean entered,admitted,fearChanged,weaknessChanged,inPush,pushEntered,pushed,observed;
        Cast(Mob caster,LivingEntity target,ManasSkillInstance skill,Config config,Strength strength){
            this.caster=caster;this.target=target;this.skill=skill;this.config=config;this.strength=strength;
        }
    }

    private static final StandardCast.Profile PROFILE=new StandardCast.Profile(
        AciApi.Role.CONTROL,0,60,false,false,
        (actor,skill)->{var c=config();return c==null?0:c.range;},
        (actor,skill,range)->{var target=Combat.currentHostile(actor);
            return ordinary(target)&&firstSample(actor,target,range)!=null?target:null;},
        (actor,target,skill)->{
            var c=config();if(c==null||!allowed(actor,target,skill)||!ordinary(target)||actor.distanceToSqr(target)<=4)return false;
            var s=strength(actor,target,skill,c);
            return s!=null&&(canImprove(target,fear(),s.amplifier,c.duration)
                ||canImprove(target,MobEffects.WEAKNESS,s.amplifier,c.duration));
        }, target->null, true);

    private static boolean exact(ManasSkillInstance skill) {
        return ScopedFields.baseVersion()&&ID.equals(skill.getSkillId())&&skill.getSkill().getClass()==CoercionSkill.class;
    }
    static AciApi.Adapter adapter(ManasSkillInstance skill) {return exact(skill)?PROFILE:null;}
    static boolean tracked(AciApi.Adapter adapter) {return adapter==PROFILE;}
    // Only the normal learned-skill scan reaches this opt-in. No generic direct skills.
    static boolean elderCandidate(Mob actor, ManasSkillInstance skill) {
        return Settings.elderGuardianCoercion && ID.equals(skill.getSkillId())
            && actor.getClass() == ElderGuardian.class && Combat.ordinaryMovementMob(actor)
            && !actor.isVehicle() && !actor.isPassenger() && Combat.owner(actor) == null;
    }

    // Direwolf stock combat performs this same learned skill as a native roar,
    // including Weakness and Fear. Do not take its second, Manas-input path.
    static boolean stockOwns(Mob actor, ManasSkillInstance skill) {
        return actor instanceof DirewolfEntity && ID.equals(skill.getSkillId());
    }

    private static boolean allowed(Mob actor, LivingEntity target, ManasSkillInstance skill) {
        if(stockOwns(actor,skill))return false;
        if (Settings.elderGuardianCoercion && actor instanceof ElderGuardian)
            return elderCandidate(actor,skill) && target instanceof Mob && actor.getTarget() == target
                && NativeOwnership.matched() && NativeOwnership.singleOwnerLane(actor,target,null);
        return Settings.legacyNativeAdapters && Settings.directSkills;
    }

    static boolean pollReady(Mob actor, ManasSkillInstance skill) {
        return !stockOwns(actor,skill) && (elderCandidate(actor,skill) || (Settings.legacyNativeAdapters && Settings.directSkills))
            && exact(skill) && config()!=null && scale(skill)>0;
    }
    private static Holder<MobEffect> fear(){return TensuraMobEffects.getReference(TensuraMobEffects.FEAR);}

    private static Config config() {
        var c=CoercionSkill.CONFIG;
        var e=TensuraMobEffect.CONFIG;
        if(c==null||e==null||!Double.isFinite(c.magiculeCost)||c.magiculeCost<=0||c.magiculeCost>100_000
                || !Double.isFinite(c.roarRange)||c.roarRange<4||c.roarRange>24
                || !Double.isFinite(c.epDifferenceMultiplier)||c.epDifferenceMultiplier<0||c.epDifferenceMultiplier>8
                || c.fearDuration<1||c.fearDuration>600 || c.cooldown<2||c.cooldown>1200
                || e.maxFear<0||e.maxFear>127)return null;
        return new Config(c.magiculeCost,c.roarRange,c.epDifferenceMultiplier,c.fearDuration,c.cooldown,e.maxFear);
    }

    private static double scale(ManasSkillInstance skill) {
        var tag=skill.getTag();
        if(tag==null||!tag.contains("scale"))return 1;
        double value=tag.getDouble("scale");
        return Double.isFinite(value)&&value>0?Math.min(1,value):0;
    }

    private static Strength strength(Mob actor,LivingEntity target,ManasSkillInstance skill,Config c) {
        double fraction=scale(skill), from=EnergyHelper.getMaxEP(actor), to=EnergyHelper.getMaxEP(target);
        double ratio=from*fraction/to;
        if(fraction<=0||to<=0||!Double.isFinite(from)||!Double.isFinite(to)||!Double.isFinite(ratio)||ratio<=2)return null;
        return new Strength(fraction,from,to,Math.min((int)(c.multiplier*(ratio-2)),c.maxFear));
    }

    private static boolean ordinary(LivingEntity target) {
        return target instanceof Mob && BuiltInRegistries.ENTITY_TYPE.getKey(target.getType()).getNamespace().equals("minecraft")
            && !RaceUtils.isSpiritual(target);
    }
    private static boolean canImprove(LivingEntity target,Holder<MobEffect> effect,int amplifier,int duration){
        var current=target.getEffect(effect);
        return current==null || !current.isInfiniteDuration() && current.getAmplifier()<=amplifier && current.getDuration()<duration;
    }

    private static Sample firstSample(Mob actor,LivingEntity target,double range) {
        if(!(actor.level() instanceof ServerLevel world)||target.level()!=world||range<4||range>24
                ||actor.distanceToSqr(target)>range*range)return null;
        var eye=actor.getEyePosition();
        var look=actor.getLookAngle();
        var end=eye.add(look.scale(range));
        var contact=target.getBoundingBox().inflate(.15).clip(eye,end);
        if(contact.isEmpty()||!DirectVoiceCannon.clear(world,actor,eye,contact.get())
                ||!DirectVoiceCannon.loaded(world,eye,end))return null;
        var origin=eye.add(look.scale(2));
        var segment=end.subtract(origin);var step=segment.normalize();
        double visible=DirectVoiceCannon.clip(world,actor,eye,end).distanceTo(eye);
        for(int n=1;n<(int)Math.floor(segment.length())&&n+2<visible-.005;n++){
            var point=origin.add(step.scale(n));
            var box=new AABB(BlockPos.containing(point)).inflate(4);
            if(box.intersects(target.getBoundingBox()))return new Sample(box,point,eye,look);
        }
        return null;
    }

    static boolean press(Mob actor,LivingEntity target,ManasSkillInstance skill,BooleanSupplier original) {
        if(ACTIVE.get()!=null||!ordinary(target)||!allowed(actor,target,skill))return false;
        var config=config();if(config==null)return false;
        var strength=strength(actor,target,skill,config);if(strength==null)return false;
        ACTIVE.set(new Cast(actor,target,skill,config,strength));
        try {return original.getAsBoolean();}
        finally {ACTIVE.remove();}
    }
    private static Cast scope(LivingEntity actor){var c=ACTIVE.get();return c!=null&&c.caster==actor?c:null;}
    public static boolean scoped(LivingEntity actor){return scope(actor)!=null;}
    static boolean activePress(LivingEntity actor,ManasSkillInstance skill){var c=scope(actor);return c!=null&&c.entered&&c.skill==skill;}

    public static boolean claim(LivingEntity actor,ManasSkillInstance skill,int mode){
        var c=scope(actor);if(c==null)return true;
        if(c.entered||c.skill!=skill||mode!=0||!pollReady(c.caster,skill)||!allowed(c.caster,c.target,skill))return false;
        c.entered=true;return true;
    }

    private static boolean live(Cast c,ManasSkillInstance skill,int mode){
        return c.entered&&allowed(c.caster,c.target,skill)&&c.skill==skill&&mode==0&&ordinary(c.target)
            &&c.config.equals(config())&&c.strength.equals(strength(c.caster,c.target,skill,c.config))
            &&Combat.authorizesDirectPress(c.caster,c.target,skill,mode);
    }

    public static boolean planAfterDebit(LivingEntity actor,ManasSkillInstance skill,int mode){
        var c=scope(actor);if(c==null)return true;
        if(!live(c,skill,mode))return false;
        c.sample=firstSample(c.caster,c.target,c.config.range);
        return c.sample!=null&&(canImprove(c.target,fear(),c.strength.amplifier,c.config.duration)
            ||canImprove(c.target,MobEffects.WEAKNESS,c.strength.amplifier,c.config.duration));
    }

    private static boolean sameGeometry(Cast c){
        if(c.sample==null||!(c.caster.level() instanceof ServerLevel world)
                ||c.caster.getEyePosition().distanceToSqr(c.sample.eye)>1e-6
                ||c.caster.getLookAngle().distanceToSqr(c.sample.look)>1e-6
                ||!c.sample.bounds.intersects(c.target.getBoundingBox()))return false;
        return DirectVoiceCannon.clear(world,c.caster,c.sample.eye,c.sample.point)
            &&DirectVoiceCannon.clear(world,c.caster,c.sample.eye,c.target.getEyePosition());
    }

    public static List<LivingEntity> recipients(Level level,AABB box,Predicate<? super LivingEntity> filter,
            LivingEntity actor,ManasSkillInstance skill,int mode) {
        var c=scope(actor);if(c==null)return null;
        if(c.admitted||c.sample==null||level!=actor.level()||!c.sample.bounds.equals(box)
                ||!live(c,skill,mode)||!sameGeometry(c)||!filter.test(c.target))return List.of();
        c.admitted=true;return List.of(c.target);
    }
    public static boolean particle(Level level,Vec3 at,LivingEntity actor,ManasSkillInstance skill,int mode){
        var c=scope(actor);
        return c==null || c.sample!=null&&!c.admitted&&level==actor.level()&&c.skill==skill&&mode==0
            &&c.sample.eye.distanceToSqr(at)<=c.sample.eye.distanceToSqr(c.sample.point)+1e-6;
    }
    public static boolean effect(LivingEntity actor,LivingEntity victim,ManasSkillInstance skill,int mode){
        var c=scope(actor);
        return c==null || c.admitted&&c.target==victim&&live(c,skill,mode)&&sameGeometry(c);
    }
    public static boolean admitStatus(LivingEntity actor,LivingEntity victim,ManasSkillInstance skill,int mode,
            Holder<MobEffect> effect,int amplifier,int duration,boolean fearStage){
        var c=scope(actor);if(c==null)return true;
        return effect(actor,victim,skill,mode)&&effect.equals(fearStage?fear():MobEffects.WEAKNESS)
            &&amplifier==c.strength.amplifier&&duration==c.config.duration&&canImprove(victim,effect,amplifier,duration);
    }
    public static void recordStatus(LivingEntity actor,LivingEntity victim,boolean isFear,boolean changed){
        var c=scope(actor);if(c==null||c.target!=victim||!changed)return;
        if(isFear)c.fearChanged=true; else c.weaknessChanged=true;
    }

    /** Participate only while dispatching this exact native Haki push. */
    public static void push(LivingEntity actor,LivingEntity victim,ManasSkillInstance skill,int mode,int amp,Runnable nativePush){
        var c=scope(actor);
        if(c==null){nativePush.run();return;}
        if(!c.weaknessChanged||c.inPush||c.pushed||amp!=c.strength.amplifier||!effect(actor,victim,skill,mode))return;
        c.inPush=true;
        try{nativePush.run();}finally{c.inPush=false;}
    }
    public static boolean claimNativePush(LivingEntity victim,Entity source,ManasSkillInstance skill,int amp){
        if(!(source instanceof LivingEntity actor))return true;
        var c=scope(actor);if(c==null||!c.inPush)return true;
        if(c.pushEntered||c.skill!=skill||amp!=c.strength.amplifier||!effect(actor,victim,skill,0))return false;
        c.pushEntered=true;return true;
    }
    public static boolean allowNativePush(LivingEntity victim,Entity source,ManasSkillInstance skill,Vec3 vector){
        if(!(source instanceof LivingEntity actor))return true;
        var c=scope(actor);
        if(c==null||!c.inPush)return true;
        if(!c.pushEntered||c.pushed||!effect(actor,victim,skill,0)||!Double.isFinite(vector.lengthSqr())
                ||vector.lengthSqr()>.20001*.20001)return false;
        c.pushed=true;return true;
    }

    public static boolean finish(LivingEntity actor,ManasSkillInstance skill,int mode,int cooldown){
        var c=scope(actor);if(c==null)return true;
        if(c.admitted&&!c.observed&&c.skill==skill&&mode==0){
            c.observed=true;
            Combat.directControlOutcome(c.caster,c.target,c.skill,c.fearChanged||c.weaknessChanged);
        }
        // Keep the already-earned normal native cooldown even if a hit callback revokes later effects.
        return c.skill==skill&&mode==0&&c.admitted
            &&cooldown==(skill.isMastered(actor)?c.config.cooldown/2:c.config.cooldown);
    }
    private DirectCoercion(){}
}
