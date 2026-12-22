package dev.tensura.aci;

import dev.tensura.aci.mixin.StrengthConfigAccessor;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.skill.common.StrengthSkill;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import io.github.manasmods.tensura.storage.TensuraStorages;
import java.util.function.BooleanSupplier;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;

/** Common Strength's exact native untoggled self press, never its remove or toggle path. */
public final class StrengthPress {
    static final ResourceLocation ID=ResourceLocation.parse("tensura:strength");
    private static final ThreadLocal<Cast> ACTIVE=new ThreadLocal<>();
    private record Tuning(double cost,int duration,int amp,int cooldown,boolean mastered){}
    private static final class Cast {
        final Mob actor;final LivingEntity enemy;final ManasSkillInstance skill;final int key;
        final ServerLevel world;final Tuning tuning;final boolean mark;
        boolean storing,dispatching,entered,debitTried,debited,cdSet,installTried,applied;
        MobEffectInstance pending,installed;
        Cast(Mob actor,LivingEntity enemy,ManasSkillInstance skill,int key,ServerLevel world,Tuning tuning,boolean mark){
            this.actor=actor;this.enemy=enemy;this.skill=skill;this.key=key;this.world=world;this.tuning=tuning;this.mark=mark;
        }
    }
    private static final StandardCast.Profile PROFILE=new StandardCast.Profile(AciApi.Role.BUFF,0,67,false,false,
        (actor,skill)->1,(actor,skill,range)->null,
        (actor,self,skill)->self==actor&&eligible(actor,Combat.currentHostile(actor),skill),target->null,true);

    static AciApi.Adapter adapter(ManasSkillInstance skill){return exact(skill)?PROFILE:null;}
    static boolean tracked(AciApi.Adapter adapter){return adapter==PROFILE;}
    static boolean exact(ManasSkillInstance skill){
        return ScopedFields.baseVersion()&&ID.equals(skill.getSkillId())&&skill.getSkill().getClass()==StrengthSkill.class&&skill.getModes()==1;
    }
    static boolean enabled(Mob actor,ManasSkillInstance skill){
        return (LegacyConfig.enables(LegacyConfig.Lane.STRENGTH)&&Settings.strengthPress)||VerifiedLanes.strength(actor,skill,0);
    }
    private static Tuning tuning(Mob actor,ManasSkillInstance skill){
        var c=StrengthConfigAccessor.aci$config();
        if(c==null||!Double.isFinite(c.magiculeCost)||c.magiculeCost<=0||c.magiculeCost>10_000
            ||c.cooldown<1||c.cooldown>600)return null;
        boolean mastered=skill.isMastered(actor);
        int duration=mastered?c.strengthenDurationMastered:c.strengthenDuration;
        int level=mastered?c.strengthenLevelMastered:c.strengthenLevel;
        if(duration<20||duration>2400||level<1||level>4)return null;
        return new Tuning(c.magiculeCost,duration,level-1,c.cooldown+duration/20,mastered);
    }
    public static Holder<MobEffect> effect(){return TensuraMobEffects.getReference(TensuraMobEffects.STRENGTHEN);}
    private static boolean posture(Mob actor,LivingEntity enemy){
        if(enemy==null||actor.isShiftKeyDown()||actor.isPassenger()||actor.distanceToSqr(enemy)>36
            ||!actor.isWithinMeleeAttackRange(enemy)||!actor.hasLineOfSight(enemy))return false;
        var attack=actor.getAttribute(Attributes.ATTACK_DAMAGE);
        return attack!=null&&Double.isFinite(attack.getValue())&&attack.getValue()>0;
    }
    private static boolean eligible(Mob actor,LivingEntity enemy,ManasSkillInstance skill){
        return enabled(actor,skill)&&exact(skill)&&!skill.isToggled()&&!actor.hasEffect(effect())
            &&Combat.ordinaryMovementMob(actor)&&posture(actor,enemy)&&tuning(actor,skill)!=null;
    }
    static boolean press(Mob actor,LivingEntity target,LivingEntity enemy,ManasSkillInstance skill,int key,BooleanSupplier original){
        if(ACTIVE.get()!=null||target!=actor||!(actor.level() instanceof ServerLevel level)||!level.getServer().isSameThread()
            ||!eligible(actor,enemy,skill)||!Combat.authorizesStrengthPress(actor,enemy,skill,key))return false;
        var t=tuning(actor,skill);
        if(t==null)return false;
        var cast=new Cast(actor,enemy,skill,key,level,t,false);
        ACTIVE.set(cast);
        try{original.getAsBoolean();return cast.applied;}
        finally{ACTIVE.remove();}
    }
    static boolean markLauren(Mob actor,Mob foe,ManasSkillInstance i,int key,BooleanSupplier original){
        if(ACTIVE.get()!=null||!(actor.level() instanceof ServerLevel l)||!MarkLaurenStrength.authority(actor,foe,i,key)
            ||!i.canActivateSkill(actor,0)||i.onCoolDown(0)||actor.hasEffect(effect())||!posture(actor,foe))return false;
        var t=tuning(actor,i);
        if(t==null||t.cost!=30||t.duration!=1200||t.amp!=0||t.cooldown!=63||t.mastered)return false;
        var cast=new Cast(actor,foe,i,key,l,t,true);
        ACTIVE.set(cast);
        try{original.getAsBoolean();return cast.applied;}finally{ACTIVE.remove();}
    }
    private static Cast scope(LivingEntity entity){var c=ACTIVE.get();return c!=null&&c.actor==entity?c:null;}
    public static boolean scoped(LivingEntity entity){return scope(entity)!=null;}
    private static boolean live(Cast c,ManasSkillInstance skill,int key,int mode){
        return c.skill==skill&&c.key==key&&mode==0&&(c.mark||enabled(c.actor,skill))&&exact(skill)&&!skill.isToggled()
            &&c.actor.level()==c.world&&c.world.getServer().isSameThread()&&c.tuning.equals(tuning(c.actor,skill))
            &&posture(c.actor,c.enemy)&&(c.mark?c.enemy instanceof Mob foe&&MarkLaurenStrength.authority(c.actor,foe,skill,key)
                :Combat.authorizesStrengthPress(c.actor,c.enemy,skill,key));
    }
    /** Reject recursive storage presses before a nested activation event can open the lane. */
    public static boolean storageCall(LivingEntity actor,ManasSkillInstance skill,int key,int mode,BooleanSupplier original){
        var c=scope(actor);
        if(c==null)return original.getAsBoolean();
        if(c.storing||c.skill!=skill||c.key!=key||mode!=0)return false;
        c.storing=true;
        try{return original.getAsBoolean();}
        finally{c.storing=false;}
    }
    /** Open only the validated SkillStorage dispatch, never an earlier activation-event reentry. */
    public static void nativeDispatch(LivingEntity actor,ManasSkillInstance skill,int key,int mode,Runnable nativePress){
        var c=scope(actor);
        if(c==null){nativePress.run();return;}
        if(!c.storing||c.dispatching||!live(c,skill,key,mode))return;
        c.dispatching=true;
        try{nativePress.run();}
        finally{c.dispatching=false;}
    }
    public static boolean claim(LivingEntity actor,ManasSkillInstance skill,int key,int mode){
        var c=scope(actor);if(c==null)return true;
        if(!c.dispatching||c.entered||!live(c,skill,key,mode)||skill.onCoolDown(mode)||actor.hasEffect(effect()))return false;
        c.entered=true;return true;
    }
    public static boolean debit(LivingEntity actor,ManasSkillInstance skill,int key,int mode,BooleanSupplier original){
        var c=scope(actor);if(c==null)return original.getAsBoolean();
        if(!c.entered||c.debitTried||!live(c,skill,key,mode)||actor.hasEffect(effect()))return true;
        c.debitTried=true;
        if(!c.mark){boolean out=original.getAsBoolean();c.debited=!out;return out;}
        var x=TensuraStorages.getExistenceFrom(actor);if(x==null)return true;
        double mp=x.getMagicule(),ap=x.getAura();
        if(!Double.isFinite(mp)||!Double.isFinite(ap)||mp<c.tuning.cost)return true;
        boolean out=original.getAsBoolean();
        c.debited=!out&&Math.abs(mp-x.getMagicule()-c.tuning.cost)<.001&&Math.abs(ap-x.getAura())<.001;
        return !c.debited;
    }
    public static boolean cooldown(LivingEntity actor,ManasSkillInstance skill,int key,int mode,int ticks){
        var c=scope(actor);if(c==null)return true;
        if(!c.debited||c.cdSet||ticks!=c.tuning.cooldown||!live(c,skill,key,mode)||actor.hasEffect(effect()))return false;
        c.cdSet=true;return true;
    }
    private static boolean matches(MobEffectInstance effect,Tuning t){
        return effect.is(effect())&&effect.getAmplifier()==t.amp&&effect.getDuration()==t.duration
            &&effect.isAmbient()&&!effect.isVisible()&&effect.showIcon();
    }
    public static boolean install(LivingEntity actor,LivingEntity recipient,ManasSkillInstance skill,int key,int mode,
                                  MobEffectInstance effect,BooleanSupplier original){
        var c=scope(actor);if(c==null)return original.getAsBoolean();
        if(!c.cdSet||c.installTried||recipient!=actor||!live(c,skill,key,mode)||actor.hasEffect(effect())||!matches(effect,c.tuning))return false;
        c.installTried=true;c.pending=effect;
        try{
            var accepted=original.getAsBoolean();
            c.applied=accepted&&actor.getEffect(effect.getEffect())==effect;
            if(c.applied)c.installed=effect;
            return accepted;
        }finally{c.pending=null;}
    }
    /** The exact incoming instance only. Recheck after NeoForge callbacks and before put/merge. */
    public static boolean allowWrite(LivingEntity actor,MobEffectInstance effect,Entity source){
        var c=scope(actor);
        return c==null||c.pending!=effect||(source==null&&matches(effect,c.tuning)&&!actor.hasEffect(effect())
            &&live(c,c.skill,c.key,0));
    }
    public static boolean cue(LivingEntity actor,Level level,ManasSkillInstance skill,int key,int mode){
        var c=scope(actor);
        return c==null||c.applied&&c.world==level&&actor.getEffect(effect())==c.installed&&live(c,skill,key,mode);
    }
    private StrengthPress(){}
}
