package dev.tensura.aci;

import dev.tensura.aci.mixin.GravitySelfConfigAccessor;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.entity.magic.field.AreaField;
import io.github.manasmods.tensura.entity.magic.field.GravityField;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import java.util.function.BooleanSupplier;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Exact mode 1: native stationary placement and pulse, limited to one committed hostile. */
public final class GravityArea {
    static final int MODE=1;
    private static final ThreadLocal<Cast> ACTIVE=new ThreadLocal<>();
    static final StandardCast.Profile ADAPTER=new StandardCast.Profile(AciApi.Role.CONTROL,MODE,65,false,false,
        (actor,skill)->range(tuning()),(actor,skill,range)->Combat.currentHostile(actor),
        GravityArea::eligible,target->null,true);

    record Tuning(int radius,int life,int speedAmp,int burdenAmp,double mp,int cooldown){}
    private static final class Cast {
        final Combat.FieldInput input;
        final int key;
        final ServerLevel level;
        final Tuning tuning;
        boolean entered,debitTried,debited,insertionTried,inserted;
        Cast(Combat.FieldInput input,int key,ServerLevel level,Tuning tuning){
            this.input=input;this.key=key;this.level=level;this.tuning=tuning;
        }
    }

    private static final class Stack {
        // TR Nightmare replaces GravityField.applyEffect, not just its damage tuning.
        static final boolean BASE_DISPATCH=!net.neoforged.fml.ModList.get().isLoaded("trnightmare");
    }
    static boolean availableStack(){return Stack.BASE_DISPATCH;}
    static boolean tracked(AciApi.Adapter adapter){return adapter==ADAPTER;}
    static Tuning tuning(){
        var c=GravitySelfConfigAccessor.aci$config();
        if(c==null||c.fieldRadius<1||c.fieldRadius>6||c.fieldDuration<20||c.fieldDuration>1200
            ||c.speedLevel<1||c.speedLevel>4||c.slowFallLevel<1||c.slowFallLevel>2
            ||!Double.isFinite(c.magiculeCost)||c.magiculeCost<=0||c.magiculeCost>10_000
            ||c.cooldown<1||c.cooldown>600)return null;
        return new Tuning(c.fieldRadius,c.fieldDuration,c.speedLevel-1,c.slowFallLevel-1,c.magiculeCost,c.cooldown);
    }
    private static double range(Tuning t){return t==null?0:(t.radius+1.5)*Math.sqrt(3);}
    private static Holder<MobEffect> burden(){return TensuraMobEffects.getReference(TensuraMobEffects.BURDEN);}
    private static Vec3 origin(Mob actor,Tuning t){return actor.position().add(0,-t.radius,0);}
    private static AABB box(Vec3 origin,Tuning t){
        double r=t.radius;
        return new AABB(origin.x-r,origin.y,origin.z-r,origin.x+r,origin.y+2*r,origin.z+r);
    }
    static boolean authority(Mob actor,LivingEntity target,ManasSkillInstance skill){
        return availableStack()&&Settings.gravityArea&&GravitySelf.exact(skill)&&skill.canInteractSkill(actor)
            &&Combat.ordinaryMovementMob(actor)&&Combat.eligibleBaseDelayedAttack(actor,target)&&Combat.stillTargets(actor,target)
            &&(!NightmaresOgres.matches(actor)||NightmaresOgres.ownsSkillLane(GravitySelf.ID))
            &&actor.level() instanceof ServerLevel level&&level.getEntity(actor.getUUID())==actor&&level.getEntity(target.getUUID())==target;
    }
    private static boolean eligible(Mob actor,LivingEntity target,ManasSkillInstance skill){
        if(target==null||actor.isShiftKeyDown()||actor.isPassenger()||!authority(actor,target,skill))return false;
        var t=tuning();if(t==null||!ScopedFields.available(actor,target))return false;
        var origin=origin(actor,t);
        return actor.level().hasChunkAt(net.minecraft.core.BlockPos.containing(origin))
            &&box(origin,t).intersects(target.getBoundingBox())
            &&!(target.hasEffect(burden())&&target.hasEffect(MobEffects.MOVEMENT_SLOWDOWN));
    }
    static boolean shape(AreaField f,Combat.FieldInput input,Tuning t,boolean mastery){
        var at=origin(input.actor(),t);
        return f.getLife()==t.life*(mastery?2:1)&&f.position().equals(at)
            &&f.getBoundingBox().intersects(input.target().getBoundingBox())
            &&stable(f,t)&&f.getAge()==0;
    }
    static boolean stable(AreaField f,Tuning t){
        return f.getClass()==GravityField.class&&t!=null&&f.getSize()==t.radius&&f.getTickEachHit()==20
            &&f.getBoundingBox().equals(box(f.position(),t))
            &&f.getDamage()==0&&f.getSecondaryDamage()==0&&f.getBurnTicks()==0&&f.getKnockForce()==0&&!f.isInstant();
    }
    static boolean press(Mob actor,LivingEntity target,ManasSkillInstance skill,int key,BooleanSupplier nativePress){
        if(ACTIVE.get()!=null||!eligible(actor,target,skill)||!(actor.level() instanceof ServerLevel level)
            ||!level.getServer().isSameThread())return false;
        var input=Combat.activeGravityField(actor,target,skill,key);
        var tuning=tuning();
        if(input==null||tuning==null)return false;
        ACTIVE.set(new Cast(input,key,level,tuning));
        try{nativePress.getAsBoolean();return ACTIVE.get().inserted;}
        finally{ACTIVE.remove();}
    }
    private static Cast scope(LivingEntity actor){
        var c=ACTIVE.get();return c!=null&&c.input.actor()==actor?c:null;
    }
    public static boolean scoped(LivingEntity actor){return scope(actor)!=null;}
    private static boolean live(Cast c,ManasSkillInstance skill,int key,int mode){
        var actor=c.input.actor();var target=c.input.target();
        return skill==c.input.skill()&&key==c.key&&mode==MODE&&c.level==actor.level()&&c.level.getServer().isSameThread()
            &&c.tuning.equals(tuning())&&eligible(actor,target,skill)&&Combat.activeGravityField(actor,target,skill,key)!=null;
    }
    public static boolean claim(LivingEntity actor,ManasSkillInstance skill,int key,int mode){
        var c=scope(actor);
        if(c==null)return true;
        if(c.entered||!live(c,skill,key,mode))return false;
        c.entered=true;return true;
    }
    public static boolean outOfEnergy(LivingEntity actor,ManasSkillInstance skill,int key,int mode,BooleanSupplier debit){
        var c=scope(actor);
        if(c==null)return debit.getAsBoolean();
        if(!c.entered||c.debitTried||!live(c,skill,key,mode))return true;
        c.debitTried=true;var exhausted=debit.getAsBoolean();
        c.debited=!exhausted;return exhausted;
    }
    public static boolean spawn(Level level,Entity entity,LivingEntity actor,ManasSkillInstance skill,int key,int mode,
                                BooleanSupplier add){
        var c=scope(actor);
        if(c==null)return add.getAsBoolean();
        if(!c.debited||c.insertionTried||level!=c.level||!live(c,skill,key,mode))return false;
        c.insertionTried=true;
        c.inserted=ScopedFields.spawnGravity(level,entity,c.input,c.tuning,add);
        return c.inserted;
    }
    public static boolean cue(Level level,LivingEntity actor,ManasSkillInstance skill,int key,int mode){
        var c=scope(actor);
        return c==null||c.inserted&&c.level==level&&mode==MODE&&c.key==key&&c.input.skill()==skill
            &&c.tuning.equals(tuning())&&authority(c.input.actor(),c.input.target(),skill)
            &&Combat.activeGravityField(c.input.actor(),c.input.target(),skill,key)!=null;
    }
    static int status(MobEffectInstance effect,Tuning t){
        if(effect.getDuration()!=100||!effect.isAmbient()||effect.isVisible()||!effect.showIcon())return -1;
        if(effect.is(burden())&&effect.getAmplifier()==t.burdenAmp)return 0;
        if(effect.is(MobEffects.MOVEMENT_SLOWDOWN)&&effect.getAmplifier()==t.speedAmp)return 1;
        return -1;
    }
    private GravityArea(){}
}
