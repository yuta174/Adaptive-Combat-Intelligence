package dev.tensura.aci;

import dev.tensura.aci.mixin.VoiceCannonConfigAccessor;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.skill.common.VoiceCannonSkill;
import io.github.manasmods.tensura.race.RaceUtils;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import io.github.manasmods.tensura.storage.TensuraStorages;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import io.github.manasmods.tensura.entity.monster.BladeTigerEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Exact synchronous Common Voice Cannon lane, with no scoped native area queries. */
public final class DirectVoiceCannon {
    static final ResourceLocation ID=ResourceLocation.parse("tensura:voice_cannon");
    private static final int MAX_RANGE=24;
    private static final ThreadLocal<Cast> ACTIVE=new ThreadLocal<>();
    private record Tuning(double mp,int cooldown,int range,int damage) {}
    private record SourceConfig(double mp,int cooldown,int range,int masteredRange,int damage,int masteredDamage) {
        Tuning forMastery(boolean mastered) {
            return new Tuning(mp,cooldown,mastered?masteredRange:range,mastered?masteredDamage:damage);
        }
    }
    private record Sample(AABB bounds,Vec3 point,Vec3 eye,Vec3 look) {}
    private static final class Cast {
        final Mob actor;
        final LivingEntity target;
        final ManasSkillInstance skill;
        boolean entered,attempted,charged,bill;
        SourceConfig config;
        Tuning tuning;
        Sample sample;
        Cast(Mob actor,LivingEntity target,ManasSkillInstance skill) {
            this.actor=actor;this.target=target;this.skill=skill;
        }
    }

    private static final StandardCast.Profile PROFILE=new StandardCast.Profile(
        AciApi.Role.DAMAGE,0,61,false,false,
        (actor,skill)->{var t=tuning(actor,skill);return t==null?0:t.range;},
        (actor,skill,range)->{
            var target=Combat.currentHostile(actor);
            return basicTarget(target) && selectedSample(actor,target,(int)range)!=null ? target : null;
        },
        (actor,target,skill)->pollReady(actor,skill)&&basicTarget(target)&&actor.distanceToSqr(target)>4,
        target->null,true);

    static AciApi.Adapter adapter(ManasSkillInstance skill) {
        return exact(skill)?PROFILE:null;
    }

    static boolean tracked(AciApi.Adapter adapter) { return adapter==PROFILE; }

    private static boolean exact(ManasSkillInstance skill) {
        return ScopedFields.baseVersion() && ID.equals(skill.getSkillId())
            && skill.getSkill().getClass()==VoiceCannonSkill.class;
    }

    private static SourceConfig sourceConfig() {
        var cfg=VoiceCannonConfigAccessor.aci$config();
        if(cfg==null || !Double.isFinite(cfg.magiculeCost) || cfg.magiculeCost<=0 || cfg.magiculeCost>100_000
                || cfg.cannonCooldown<1 || cfg.cannonCooldown>1200
                || cfg.cannonRange<4 || cfg.cannonRange>MAX_RANGE || cfg.cannonRangeMastered<4 || cfg.cannonRangeMastered>MAX_RANGE
                || cfg.cannonDamage<=0 || cfg.cannonDamage>200 || cfg.cannonDamageMastered<=0 || cfg.cannonDamageMastered>200) return null;
        return new SourceConfig(cfg.magiculeCost,cfg.cannonCooldown,cfg.cannonRange,cfg.cannonRangeMastered,
            cfg.cannonDamage,cfg.cannonDamageMastered);
    }

    private static Tuning tuning(Mob actor,ManasSkillInstance skill) {
        var source=sourceConfig();
        return source==null?null:source.forMastery(skill.isMastered(actor));
    }

    // Blade Tiger stock fight goals already own the learned Voice Cannon.
    static boolean stockOwns(Mob actor,ManasSkillInstance skill) {
        return actor instanceof BladeTigerEntity && ID.equals(skill.getSkillId());
    }

    static boolean pollReady(Mob actor,ManasSkillInstance skill) {
        if(!exact(skill)||!canSpeak(actor))return false;
        if(stockOwns(actor,skill))return historicalTigerTuning(tuning(actor,skill))&&BladeTigerVoice.candidate(actor,skill);
        return Settings.directSkills&&tuning(actor,skill)!=null;
    }

    private static boolean historicalTigerTuning(Tuning t){
        return t!=null&&t.mp==500&&t.cooldown==3&&(t.range==15&&t.damage==20||t.range==20&&t.damage==30);
    }

    private static boolean canSpeak(Mob actor) {
        return actor.getAirSupply()>=actor.getMaxAirSupply()
            && !actor.hasEffect(TensuraMobEffects.getReference(TensuraMobEffects.SILENCE));
    }

    private static boolean basicTarget(LivingEntity target) {
        return target instanceof Mob
            && BuiltInRegistries.ENTITY_TYPE.getKey(target.getType()).getNamespace().equals("minecraft")
            && !RaceUtils.isSpiritual(target);
    }

    static boolean loaded(ServerLevel level,Vec3 a,Vec3 b) {
        return level.hasChunksAt(BlockPos.containing(a),BlockPos.containing(b));
    }

    static Vec3 clip(ServerLevel level,Mob actor,Vec3 from,Vec3 to) {
        var hit=level.clip(new ClipContext(from,to,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,actor));
        return hit.getType()==HitResult.Type.MISS?to:hit.getLocation();
    }

    static boolean clear(ServerLevel level,Mob actor,Vec3 from,Vec3 to) {
        return loaded(level,from,to) && clip(level,actor,from,to).distanceToSqr(to)<1e-8;
    }

    /** Mirror native feet/eye projection and Java's truncation toward zero. Use no world entity scans. */
    private static Sample selectedSample(Mob actor,LivingEntity target,int range) {
        if (!(actor.level() instanceof ServerLevel level) || target.level()!=level
                || range<4 || range>MAX_RANGE || actor.distanceToSqr(target)>range*range) return null;
        Vec3 eye=actor.getEyePosition(), look=actor.getLookAngle();
        var rayContact=target.getBoundingBox().inflate(.15).clip(eye,eye.add(look.scale(range)));
        if (rayContact.isEmpty() || !clear(level,actor,eye,rayContact.get())) return null;
        Vec3 end=actor.position().add(look.scale(range)), vector=end.subtract(eye), step=vector.normalize();
        if (!loaded(level,eye,end)) return null;
        double unobstructed=clip(level,actor,eye,end).distanceTo(eye);
        for(int n=1;n<(int)Math.floor(vector.length()) && n<unobstructed-.005;n++){
            Vec3 point=eye.add(step.scale(n));
            var box=new AABB(new BlockPos((int)point.x,(int)point.y,(int)point.z)).inflate(2);
            if (box.intersects(target.getBoundingBox())) return new Sample(box,point,eye,look);
        }
        return null;
    }

    static boolean press(Mob actor,LivingEntity target,ManasSkillInstance skill,BooleanSupplier original) {
        if (ACTIVE.get()!=null) return false;
        ACTIVE.set(new Cast(actor,target,skill));
        try { return original.getAsBoolean(); }
        finally { ACTIVE.remove(); }
    }

    static boolean activePress(LivingEntity caster,ManasSkillInstance skill) {
        var c=ACTIVE.get();
        return c!=null&&c.entered&&c.actor==caster&&c.skill==skill;
    }

    static boolean awaitingMastery(LivingEntity caster,ManasSkillInstance skill) {
        var c=scope(caster);
        return c!=null && c.entered && c.skill==skill && c.tuning==null;
    }

    public static boolean scoped(LivingEntity actor) { return scope(actor)!=null; }

    private static Cast scope(LivingEntity actor) {
        var cast=ACTIVE.get();return cast!=null&&cast.actor==actor?cast:null;
    }

    public static boolean claim(LivingEntity actor,ManasSkillInstance skill,int mode) {
        var c=scope(actor);
        if(c==null)return true;
        if (c.entered || c.skill!=skill || mode!=0 || !pollReady(c.actor,skill)) return false;
        if(stockOwns(c.actor,skill)&&(!liveTiger(c,skill,mode,true)
                ||selectedSample(c.actor,c.target,15)==null))return false;
        c.config=sourceConfig();
        if(c.config==null||stockOwns(c.actor,skill)&&(!historicalTigerTuning(c.config.forMastery(false))
                ||!historicalTigerTuning(c.config.forMastery(true))
                ||c.config.range!=15||c.config.masteredRange!=20))return false;
        c.entered=true;
        return true;
    }

    private static boolean live(Cast c,ManasSkillInstance skill,int mode) {
        if(stockOwns(c.actor,skill))return c.entered&&c.charged&&liveTiger(c,skill,mode,false);
        return c.entered && c.skill==skill && mode==0 && Settings.directSkills && canSpeak(c.actor)
            && basicTarget(c.target) && Combat.authorizesDirectPress(c.actor,c.target,skill,mode);
    }

    private static boolean liveTiger(Cast c,ManasSkillInstance skill,int mode,boolean beforePayment){
        return c.skill==skill&&mode==0&&canSpeak(c.actor)&&historicalTigerTuning(tuning(c.actor,skill))
            &&(!beforePayment||!skill.isMastered(c.actor))
            &&BladeTigerVoice.ready(c.actor,c.target,skill,beforePayment,c.charged)
            &&Combat.authorizesDirectPress(c.actor,c.target,skill,mode);
    }

    public static boolean debit(LivingEntity actor,ManasSkillInstance skill,int mode,BooleanSupplier nativeDebit){
        var c=scope(actor);
        if(c==null||!stockOwns(c.actor,c.skill))return nativeDebit.getAsBoolean();
        if(c.bill||!c.entered||!liveTiger(c,skill,mode,true)||!c.config.equals(sourceConfig())
                ||selectedSample(c.actor,c.target,15)==null)return true;
        c.bill=true;
        var data=TensuraStorages.getExistenceFrom(actor);
        double mp=data.getMagicule(), aura=data.getAura();
        if(nativeDebit.getAsBoolean())return true;
        c.charged=Math.abs(mp-data.getMagicule()-500)<.0001&&aura==data.getAura();
        BladeTigerVoice.spent(c.actor);
        return !c.charged;
    }

    public static boolean afterMastery(LivingEntity actor,ManasSkillInstance skill,int mode) {
        var c=scope(actor);
        if(c==null)return true;
        if(!live(c,skill,mode) || !c.config.equals(sourceConfig()))return false;
        var current=tuning(c.actor,skill);
        if(current==null)return false;
        c.sample=selectedSample(c.actor,c.target,current.range);
        c.tuning=current;
        return c.sample!=null;
    }

    private static boolean unchanged(Cast c,ManasSkillInstance skill,int mode) {
        if(stockOwns(c.actor,skill)&&skill.getCoolDown(0)!=3)return false;
        if(c.sample==null || !live(c,skill,mode) || !c.config.equals(sourceConfig())
                || !c.tuning.equals(c.config.forMastery(skill.isMastered(c.actor)))) return false;
        if(!(c.actor.level() instanceof ServerLevel level)
                || c.sample.eye.distanceToSqr(c.actor.getEyePosition())>1e-6
                || c.sample.look.distanceToSqr(c.actor.getLookAngle())>1e-6
                || !c.sample.bounds.intersects(c.target.getBoundingBox())) return false;
        return clear(level,c.actor,c.actor.getEyePosition(),c.sample.point)
            && clear(level,c.actor,c.actor.getEyePosition(),c.target.getEyePosition());
    }

    /** Return null only for unscoped native casts, which keep the original query. */
    public static List<LivingEntity> recipients(Level level,AABB nativeBounds,Predicate<? super LivingEntity> nativeFilter,
            LivingEntity actor,ManasSkillInstance skill,int mode) {
        var c=scope(actor);
        if(c==null)return null;
        if(c.attempted || c.sample==null || level!=actor.level() || !c.sample.bounds.equals(nativeBounds)
                || !unchanged(c,skill,mode) || !nativeFilter.test(c.target)) return List.of();
        return List.of(c.target);
    }

    public static boolean permitDamage(LivingEntity caster,LivingEntity victim,ManasSkillInstance skill,int mode,float damage) {
        var c=scope(caster);
        if(c==null)return true;
        if(c.attempted || c.target!=victim || !unchanged(c,skill,mode) || c.tuning.damage!=damage) return false;
        c.attempted=true;
        return true;
    }

    public static void observe(LivingEntity caster,LivingEntity victim,ManasSkillInstance skill,float health,double spirit) {
        var c=scope(caster);
        if(c==null || c.skill!=skill || c.target!=victim || !c.attempted)return;
        Combat.directOutcome(c.actor,victim,ID,victim.getHealth()<health||spirit(victim)<spirit||!victim.isAlive());
    }

    public static boolean permitShake(LivingEntity caster,LivingEntity victim,ManasSkillInstance skill,int mode) {
        var c=scope(caster);
        return c==null || c.attempted && c.target==victim && unchanged(c,skill,mode);
    }

    public static boolean permitParticle(Level world,double x,double y,double z,LivingEntity caster,ManasSkillInstance skill,int mode) {
        var c=scope(caster);
        if(c==null)return true;
        if(c.sample==null || c.attempted || world!=c.actor.level() || skill!=c.skill || mode!=0) return false;
        // The chosen sample already had a clear native beam segment. Don't dispatch
        // effects behind it or add per-sample line-of-sight and entity scans.
        var point=new Vec3(x,y,z);
        return c.sample.eye.distanceToSqr(point)<=c.sample.eye.distanceToSqr(c.sample.point)+1e-6;
    }

    public static double spirit(LivingEntity target) {
        var existence=TensuraStorages.getExistenceFrom(target);
        return existence==null?0:existence.getSpiritualHealth();
    }

    private DirectVoiceCannon() {}
}
