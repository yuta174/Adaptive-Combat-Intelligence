package dev.tensura.aci;

import dev.tensura.aci.mixin.GravitySelfConfigAccessor;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.skill.common.GravityFieldSkill;
import java.util.function.BooleanSupplier;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;

/** The exact pressed Common Gravity Field self mode. Offensive field modes are not admitted. */
public final class GravitySelf {
    static final ResourceLocation ID=ResourceLocation.parse("tensura:gravity_field");
    private static final double MAX_DISTANCE_SQ=24*24;
    private static final ThreadLocal<Cast> ACTIVE=new ThreadLocal<>();
    private record Tuning(double mp,int cooldown,int duration,int speedAmp,int fallingAmp) {}
    private static final class Cast {
        final Mob actor; final LivingEntity enemy; final ManasSkillInstance skill; final int key;
        final ServerLevel level; final Tuning tuning;
        final boolean warStep;
        boolean entered, debitTried, debited, speedTried, fallingTried, applied;
        int nativeDuration;
        Cast(Mob actor,LivingEntity enemy,ManasSkillInstance skill,int key,ServerLevel level,Tuning tuning,boolean warStep){
            this.actor=actor;this.enemy=enemy;this.skill=skill;this.key=key;this.level=level;this.tuning=tuning;this.warStep=warStep;
        }
    }
    private static final StandardCast.Profile PROFILE=new StandardCast.Profile(AciApi.Role.BUFF,0,68,false,false,
        (actor,skill)->1,(actor,skill,range)->null,
        (actor,target,skill)->target==actor&&eligible(actor,skill,Combat.currentHostile(actor)),target->null,true);

    static AciApi.Adapter adapter(ManasSkillInstance i){return exact(i)?PROFILE:null;}
    static boolean tracked(AciApi.Adapter adapter){return adapter==PROFILE||adapter==GravityStep.INPUT;}
    static boolean exact(ManasSkillInstance i){
        return ScopedFields.baseVersion()&&ID.equals(i.getSkillId())&&i.getSkill().getClass()==GravityFieldSkill.class&&i.getModes()==3;
    }
    private static Tuning tuning(){
        var c=GravitySelfConfigAccessor.aci$config();
        if(c==null||!Double.isFinite(c.magiculeCost)||c.magiculeCost<=0||c.magiculeCost>10_000
                ||c.cooldown<1||c.cooldown>600||c.fieldDuration<1||c.fieldDuration>1200
                ||c.speedLevel<1||c.speedLevel>4||c.slowFallLevel<1||c.slowFallLevel>2)return null;
        return new Tuning(c.magiculeCost,c.cooldown,c.fieldDuration,c.speedLevel-1,c.slowFallLevel-1);
    }
    static boolean clear(Mob actor){
        return !actor.hasEffect(MobEffects.MOVEMENT_SPEED)&&!actor.hasEffect(MobEffects.SLOW_FALLING);
    }
    private static boolean posture(Mob actor){
        return !actor.isShiftKeyDown()&&!actor.isPassenger()&&!actor.isInWaterOrBubble();
    }
    static boolean meaningful(Mob actor,LivingEntity enemy){
        if(enemy==null||actor.distanceToSqr(enemy)>MAX_DISTANCE_SQ||!posture(actor))return false;
        if(!actor.onGround()&&actor.getDeltaMovement().y<-.14&&actor.fallDistance>=2.5f)return true;
        double dx=actor.getX()-enemy.getX(),dz=actor.getZ()-enemy.getZ();
        double gap=dx*dx+dz*dz;
        return actor.onGround()&&gap>=36&&gap<=18*18&&Math.abs(actor.getY()-enemy.getY())<=4
            &&actor.getAttributeValue(Attributes.MOVEMENT_SPEED)>.01;
    }
    private static boolean eligible(Mob actor,ManasSkillInstance skill,LivingEntity enemy){
        return Settings.gravitySelf&&exact(skill)&&clear(actor)&&meaningful(actor,enemy)&&tuning()!=null;
    }
    static boolean press(Mob actor,LivingEntity target,LivingEntity enemy,ManasSkillInstance skill,int key,boolean warStep,BooleanSupplier nativePress){
        if(ACTIVE.get()!=null||target!=actor||!(actor.level() instanceof ServerLevel level)||!level.getServer().isSameThread())return false;
        var tuning=tuning();
        if(tuning==null||!(warStep?GravityStep.approach(actor,enemy,skill,true):eligible(actor,skill,enemy))
                ||!Combat.authorizesGravitySelf(actor,enemy,skill,key))return false;
        var c=new Cast(actor,enemy,skill,key,level,tuning,warStep);
        ACTIVE.set(c);
        try{var submitted=nativePress.getAsBoolean();return submitted&&(!warStep||c.applied);}
        finally{ACTIVE.remove();}
    }
    private static Cast scope(LivingEntity actor){
        var c=ACTIVE.get();
        return c!=null&&c.actor==actor?c:null;
    }
    public static boolean scoped(LivingEntity actor){return scope(actor)!=null;}
    private static boolean live(Cast c,ManasSkillInstance skill,int key,int mode){
        return c.skill==skill&&c.key==key&&mode==0&&(c.warStep?GravityStep.approach(c.actor,c.enemy,skill,false):Settings.gravitySelf)&&exact(skill)&&posture(c.actor)
            &&c.actor.level()==c.level&&c.level.getServer().isSameThread()&&c.tuning.equals(tuning())
            &&c.actor.distanceToSqr(c.enemy)<=MAX_DISTANCE_SQ&&Combat.authorizesGravitySelf(c.actor,c.enemy,skill,key);
    }

    public static boolean claim(LivingEntity actor,ManasSkillInstance skill,int key,int mode){
        var c=scope(actor);
        if(c==null)return true;
        if(c.entered||!live(c,skill,key,mode)||!clear(c.actor)||!meaningful(c.actor,c.enemy))return false;
        c.entered=true;
        return true;
    }
    public static boolean outOfEnergy(LivingEntity actor,ManasSkillInstance skill,int key,int mode,BooleanSupplier nativeDebit){
        var c=scope(actor);
        if(c==null)return nativeDebit.getAsBoolean();
        if(!c.entered||c.debitTried||!live(c,skill,key,mode)||!clear(c.actor)||!meaningful(c.actor,c.enemy))return true;
        c.debitTried=true;
        var exhausted=nativeDebit.getAsBoolean();
        c.debited=!exhausted;
        return exhausted;
    }
    public static boolean admit(LivingEntity actor,LivingEntity recipient,Entity source,ManasSkillInstance skill,
            int key,int mode,MobEffectInstance effect){
        var c=scope(actor);
        if(c==null)return true;
        if(!c.debited||recipient!=actor||source!=actor||!live(c,skill,key,mode)||effect.isInfiniteDuration())return false;
        int expected=c.tuning.duration*(skill.isMastered(actor)?2:1); // native mastery was awarded just before duration selection
        if(effect.is(MobEffects.MOVEMENT_SPEED)&&!c.speedTried&&!c.fallingTried&&clear(c.actor)
                &&effect.getAmplifier()==c.tuning.speedAmp&&effect.getDuration()==expected){
            c.speedTried=true;c.nativeDuration=expected;return true;
        }
        if(effect.is(MobEffects.SLOW_FALLING)&&!c.fallingTried&&c.speedTried&&!actor.hasEffect(MobEffects.SLOW_FALLING)
                &&effect.getAmplifier()==c.tuning.fallingAmp&&effect.getDuration()==c.nativeDuration&&c.nativeDuration==expected){
            c.fallingTried=true;return true;
        }
        return false;
    }
    public static void observed(LivingEntity actor,LivingEntity target,MobEffectInstance effect,boolean accepted){
        var c=scope(actor);
        if(c!=null&&target==actor&&accepted&&actor.getEffect(effect.getEffect())==effect)c.applied=true;
    }
    public static boolean cue(LivingEntity actor,Level level,ManasSkillInstance skill,int key,int mode){
        var c=scope(actor);
        return c==null||c.applied&&c.level==level&&live(c,skill,key,mode);
    }
    static boolean warScope(LivingEntity actor){var c=scope(actor);return c!=null&&c.warStep;}
    private GravitySelf(){}
}
