package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.manascore.skill.api.ManasSkill;
import io.github.manasmods.tensura.ability.magic.spiritual.fire.HellfireMagic;
import dev.tensura.aci.mixin.HellfireConfigAccessor;
import io.github.manasmods.tensura.entity.magic.field.Hellfire;
import io.github.manasmods.tensura.ability.magic.spiritual.necromancy.CurseBindMagic;
import io.github.manasmods.tensura.ability.magic.spiritual.darkness.ShadowBindMagic;
import io.github.manasmods.tensura.ability.magic.spiritual.SpiritualMagic;
import io.github.manasmods.tensura.ability.SkillUtils;
import io.github.manasmods.tensura.registry.skill.ResistanceSkills;
import io.github.manasmods.tensura.entity.magic.field.ShadowBindHands;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.entity.magic.field.AreaField;
import io.github.manasmods.tensura.entity.magic.field.CurseBindHands;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.race.RaceUtils;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import net.neoforged.fml.ModList;
import io.github.manasmods.tensura.util.ObjectSelectionHelper;
import java.lang.ref.WeakReference;
import java.util.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Safe subset of stationary native fields: one committed recipient, never a world scan. */
public final class ScopedFields {
    static final ResourceLocation CURSE_BIND = ResourceLocation.parse("tensura:curse_bind");
    static final ResourceLocation SHADOW_BIND=ResourceLocation.parse("tensura:shadow_bind");
    static final ResourceLocation HELLFIRE = ResourceLocation.parse("tensura:hellfire");
    private static final String MARK = "tensura_aci_scoped_field_v1";
    private static final Map<AreaField,Commit> TRACKED = new WeakHashMap<>();
    private static final Map<Mob,WeakReference<AreaField>> CASTERS = new WeakHashMap<>();
    private static final Map<LivingEntity,WeakReference<AreaField>> TARGETS = new WeakHashMap<>();
    private record Binding(ResourceLocation id,Class<? extends ManasSkill> skillClass,Class<? extends AreaField> fieldClass,
                           StandardCast.Profile profile,Shape shape) {}
    @FunctionalInterface private interface Shape { boolean matches(AreaField field,Combat.FieldInput input); }

    private static StandardCast.Profile profile(ResourceLocation id,AciApi.Role role,int priority,
                                                 StandardCast.Range distance,StandardCast.Check target) {
        return new StandardCast.Profile(role,0,priority,false,false,distance,
            (caster,instance,range)->nativeTarget(caster,range),
            (caster,victim,instance)->allowed(id,caster,victim,distance.get(caster,instance))
                &&vacant(CASTERS.get(caster))&&vacant(TARGETS.get(victim))&&target.allowed(caster,victim,instance)
                &&(!(Settings.fieldZones&&!Settings.legacyNativeAdapters)||candidate(caster,instance)),
            ignored->null);
    }
    private static final Binding CURSE=new Binding(CURSE_BIND,CurseBindMagic.class,CurseBindHands.class,
        profile(CURSE_BIND,AciApi.Role.CONTROL,67,(caster,skill)->curseRange(),
            (caster,target,skill)->!RaceUtils.isUndead(target)
                &&!target.hasEffect(TensuraMobEffects.getReference(TensuraMobEffects.CURSE))
                &&!target.hasEffect(TensuraMobEffects.getReference(TensuraMobEffects.CORROSION))),
        (field,input)->field.getLife()==CurseBindMagic.CONFIG.bindDuration&&field.position().equals(input.target().position()));
    private static final Binding FIRE=new Binding(HELLFIRE,HellfireMagic.class,Hellfire.class,
        profile(HELLFIRE,AciApi.Role.DAMAGE,69,ScopedFields::fireRange,(caster,target,skill)->!target.fireImmune()),
        ScopedFields::fireShape);
    private static final Binding SHADOW=new Binding(SHADOW_BIND,ShadowBindMagic.class,ShadowBindHands.class,
        profile(SHADOW_BIND,AciApi.Role.CONTROL,68,(caster,skill)->shadowRange(),ScopedFields::shadowTarget),
        ScopedFields::shadowShape);
    private static final Map<ResourceLocation,Binding> BINDINGS=Map.of(CURSE_BIND,CURSE,HELLFIRE,FIRE,SHADOW_BIND,SHADOW);

    private static final Binding GRAVITY=new Binding(GravitySelf.ID,
        io.github.manasmods.tensura.ability.skill.common.GravityFieldSkill.class,
        io.github.manasmods.tensura.entity.magic.field.GravityField.class,GravityArea.ADAPTER,null);

    private static final class Commit {
        final WeakReference<Mob> caster;
        final WeakReference<LivingEntity> target;
        final WeakReference<ManasSkillInstance> skill;
        final UUID owner;
        final Binding binding;
        final double reach;
        final long until;
        final Vec3 origin;
        final GravityArea.Tuning gravity;
        final int life;
        GravityPulse pulse;
        boolean credited;
        Commit(Combat.FieldInput input,AreaField field,Binding binding,GravityArea.Tuning gravity){
            this.binding=binding;this.gravity=gravity;life=field.getLife();reach=binding.profile.range(input.actor(),input.skill());
            caster=new WeakReference<>(input.actor());target=new WeakReference<>(input.target());
            skill=new WeakReference<>(input.skill());owner=input.owner();
            until=field.level().getGameTime()+field.getLife()+1;origin=field.position();
        }
    }
    private static final class GravityPulse {
        final MobEffectInstance[] installed=new MobEffectInstance[2]; // vanilla active instance retained across our refresh
        final long[] installedAt=new long[2];
        final int[] attemptedAge={-1,-1};
        boolean running,applying;
    }
    private static final class Version {
        static final boolean MATCH=ModList.get().getModContainerById("tensura")
            .filter(mod->"2.0.1.5".equals(mod.getModInfo().getVersion().toString())).isPresent();
    }

    static boolean baseVersion(){return Version.MATCH;}
    private static Binding binding(ManasSkillInstance skill){
        if(!Version.MATCH||skill.getSkillId()==null)return null;
        var binding=BINDINGS.get(skill.getSkillId());
        return binding!=null&&skill.getSkill().getClass()==binding.skillClass?binding:null;
    }
    static AciApi.Adapter adapter(ManasSkillInstance skill){
        var binding=binding(skill);
        return binding==null||binding==SHADOW&&!Settings.fieldZones?null:binding.profile;
    }
    static boolean tracked(AciApi.Adapter adapter){return adapter==CURSE.profile||adapter==FIRE.profile||adapter==SHADOW.profile;}
    static boolean exclusive(ResourceLocation id){return BINDINGS.containsKey(id)&&(!SHADOW_BIND.equals(id)||Settings.fieldZones);}

    static boolean candidate(Mob actor,ManasSkillInstance skill){
        if(!Settings.fieldZones||Settings.legacyNativeAdapters||skill.getModes()!=1||binding(skill)==null
                ||!VerifiedLanes.zoneFighter(actor,skill)||!(skill.getSkill() instanceof SpiritualMagic spiritual))return false;
        var spirit=TensuraStorages.getSpiritFrom(actor);
        var level=spirit==null?null:spirit.getSpiritLevel(spiritual.getElemental());
        return level!=null&&level.compareTo(spiritual.getLevel())>=0;
    }

    private static final class ShadowAccess {
        static final java.lang.reflect.Method IN_SHADOW=resolve();
        private static java.lang.reflect.Method resolve(){
            try {
                var method=ShadowBindMagic.class.getDeclaredMethod("inShadow",LivingEntity.class);
                return method.trySetAccessible()?method:null;
            }catch(ReflectiveOperationException|RuntimeException|LinkageError unavailable){return null;}
        }
    }

    static boolean shadowBounds(double range,int duration,float damage,float scale,int level,int resisted){
        return bounded(range,24)&&duration>10&&duration<=300&&Float.isFinite(damage)
            &&damage>=0&&damage<=150&&Float.isFinite(scale)&&scale>=0&&scale<=.02f
            &&level>=0&&level<=10&&resisted>=0&&resisted<=level;
    }
    private static double shadowRange(){
        var cfg=ShadowBindMagic.CONFIG;
        return cfg!=null&&shadowBounds(cfg.range,cfg.bindDuration,cfg.bindDamage,cfg.bindDamageMastered,cfg.bindLevel,cfg.bindLevelResisted)
            &&cfg.cooldown>0&&cfg.cooldownMastered>0&&Double.isFinite(cfg.magiculeCost)&&cfg.magiculeCost>0?cfg.range:0;
    }
    private static float shadowDamage(Mob actor,LivingEntity target,ManasSkillInstance skill){
        var c=ShadowBindMagic.CONFIG;
        return c.bindDamage+(skill.isMastered(actor)?(float)target.getAttributeValue(TensuraAttributes.MAX_SPIRITUAL_HEALTH)*c.bindDamageMastered:0);
    }
    private static boolean shadowTarget(Mob actor,LivingEntity target,ManasSkillInstance skill){
        if(!Settings.fieldZones||Settings.legacyNativeAdapters||!target.onGround()
            ||target.hasEffect(TensuraMobEffects.getReference(TensuraMobEffects.MOVEMENT_INTERFERENCE))
            ||SkillUtils.isSkillToggled(target,ResistanceSkills.DARKNESS_ATTACK_NULLIFICATION.get()))return false;
        var amount=shadowDamage(actor,target,skill);
        if(!Float.isFinite(amount)||amount<0||amount>150)return false;
        try {
            return skill.isMastered(actor)||ShadowAccess.IN_SHADOW!=null
                &&Boolean.TRUE.equals(ShadowAccess.IN_SHADOW.invoke(skill.getSkill(),target));
        }catch(ReflectiveOperationException|RuntimeException|LinkageError unavailable){return false;}
    }
    private static boolean shadowEffect(AreaField field){
        var status=field.getMobEffect();
        return status!=null&&status.is(TensuraMobEffects.getReference(TensuraMobEffects.MOVEMENT_INTERFERENCE))
            &&status.getDuration()==25&&status.getAmplifier()>=0&&status.getAmplifier()<=10
            &&Float.isFinite(field.getDamage())&&field.getDamage()>=0&&field.getDamage()<=150;
    }
    private static boolean shadowShape(AreaField field,Combat.FieldInput input){
        var c=ShadowBindMagic.CONFIG;
        return field.getLife()==c.bindDuration&&field.position().equals(input.target().position())
            &&field.getDamage()==shadowDamage(input.actor(),input.target(),input.skill())&&shadowEffect(field);
    }

    private static double curseRange(){
        var c=CurseBindMagic.CONFIG;
        return c!=null&&Double.isFinite(c.range)&&c.range>0&&c.range<=24&&c.bindDuration>10&&c.bindDuration<=400
            &&c.damageInterval>=20&&c.damageInterval<=c.bindDuration&&c.curseInterval>=60&&c.curseInterval<=c.bindDuration
            &&c.curseDuration>0&&c.curseDuration<=600&&c.curseLevel==1&&c.corrosionLevel==1
            &&c.paralysisLevel>=1&&c.paralysisLevel<=3&&Float.isFinite(c.bindDamage)&&c.bindDamage>=0
            &&c.bindDamage<=150&&Float.isFinite(c.bindDamageMastered)&&c.bindDamageMastered>=0&&c.bindDamageMastered<=150
            ? c.range : 0;
    }
    private static double fireRange(Mob caster,ManasSkillInstance skill){
        var c=HellfireConfigAccessor.aci$config();
        if(c==null||!bounded(c.range,24)||!bounded(c.rangeMastered,24)||!bounded(c.sphereRadius,5)
            ||!bounded(c.sphereRadiusMastered,5)||!bounded(c.sphereDamage,300)||!bounded(c.sphereDamageMastered,300))
            return 0;
        return skill.isMastered(caster)?c.rangeMastered:c.range;
    }
    private static boolean bounded(double value,double max){return Double.isFinite(value)&&value>0&&value<=max;}
    private static boolean fireShape(AreaField field,Combat.FieldInput input){
        var c=HellfireConfigAccessor.aci$config();
        boolean mastered=input.skill().isMastered(input.actor());
        var target=input.target();
        float radius=mastered?c.sphereRadiusMastered:c.sphereRadius;
        return field.getLife()==80&&field.getTickEachHit()==20&&field.getSize()==radius
            &&field.getDamage()==(mastered?c.sphereDamageMastered:c.sphereDamage)
            &&field.position().equals(target.position().add(0,target.getBbHeight()/2f,0).add(0,-radius,0));
    }
    private static LivingEntity nativeTarget(LivingEntity actor,double range){
        return range>0?ObjectSelectionHelper.getTargetingEntity(actor,range,false,true):null;
    }
    private static boolean vacant(WeakReference<AreaField> ref){
        if(ref==null)return true;
        AreaField field=ref.get();
        return field==null || field.isRemoved();
    }
    static boolean available(Mob caster,LivingEntity target){
        return vacant(CASTERS.get(caster))&&vacant(TARGETS.get(target));
    }
    static boolean allowed(ResourceLocation id,Mob caster,LivingEntity target,double range){
        if(!(target instanceof Mob mob)||!(mob instanceof Enemy)||!Combat.ordinaryMovementMob(mob))return false;
        var type=BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType());
        return type!=null&&type.getNamespace().equals("minecraft")&&(Settings.areaFields||Settings.fieldZones&&!Settings.legacyNativeAdapters)&&range>0
            &&Combat.ordinaryMovementMob(caster)
            &&mob.getBbWidth()<=1.25f&&mob.getBbHeight()<=2.9f
            &&Combat.eligibleBaseDelayedAttack(caster,target)&&caster.distanceToSqr(target)<=range*range
            &&(!NightmaresOgres.matches(caster)||NightmaresOgres.ownsSkillLane(id));
    }
    /** Recheck the real ray before native debit; a guard failure uses the native no-energy exit. */
    public static boolean prepare(LivingEntity caster,ManasSkillInstance skill,int mode){
        var input=Combat.activeField(caster,skill,mode);
        if(input==null)return true;
        var binding=binding(skill);
        return validInput(input,binding)&&nativeTarget(caster,binding.profile.range(input.actor(),skill))==input.target();
    }
    public static LivingEntity select(LivingEntity caster,ManasSkillInstance skill,int mode,LivingEntity actual){
        var input=Combat.activeField(caster,skill,mode);
        return input==null||actual==input.target()&&validInput(input,binding(skill))?actual:null;
    }
    private static boolean validInput(Combat.FieldInput input,Binding binding){
        return binding!=null&&Objects.equals(input.owner(),Combat.owner(input.actor()))
            &&Combat.stillTargets(input.actor(),input.target())
            &&binding.profile.eligible(input.actor(),input.target(),input.skill());
    }

    /** Mark before world insertion. A refused insertion cannot leave an unmarked field in the world. */
    public static boolean spawn(Level level,Entity entity,LivingEntity caster,ManasSkillInstance skill,int mode,boolean acceptedRay){
        return spawn(level,entity,caster,skill,mode,acceptedRay,()->level.addFreshEntity(entity));
    }
    public static boolean spawn(Level level,Entity entity,LivingEntity caster,ManasSkillInstance skill,int mode,
                                boolean acceptedRay,java.util.function.BooleanSupplier original){
        var input=Combat.activeField(caster,skill,mode);
        if(input==null)return original.getAsBoolean();
        var binding=binding(skill);
        if(!acceptedRay||!(entity instanceof AreaField field)||!(level instanceof ServerLevel server)
            ||!server.getServer().isSameThread()||!validInput(input,binding)||field.getClass()!=binding.fieldClass
            ||field.level()!=level||field.getOwner()!=caster||field.getMode()!=0
            ||(binding==SHADOW?field.getTarget()!=input.target():field.getTarget()!=null)
            ||!binding.shape.matches(field,input))return false;
        // TensuraProjectile derives a new instance from synced NBT on every getSkill().
        var synced=field.getSkill();
        if(synced==null||binding(synced)!=binding)return false;
        return insert(field,input,binding,null,original);
    }

    static boolean spawnGravity(Level level,Entity entity,Combat.FieldInput input,GravityArea.Tuning tuning,
                               java.util.function.BooleanSupplier original){
        if(!(entity instanceof AreaField f)||f.getClass()!=GRAVITY.fieldClass||f.level()!=level
            ||f.getOwner()!=input.actor()||f.getTarget()!=null||f.getMode()!=GravityArea.MODE
            ||!available(input.actor(),input.target())||!GravityArea.shape(f,input,tuning,input.skill().isMastered(input.actor())))return false;
        var synced=f.getSkill();
        if(synced==null||!GravitySelf.exact(synced))return false;
        boolean added=insert(f,input,GRAVITY,tuning,original);
        if(added&&current(f)==null){f.discard();return false;}
        return added;
    }
    private static boolean insert(AreaField field,Combat.FieldInput input,Binding binding,GravityArea.Tuning gravity,
                                  java.util.function.BooleanSupplier original){
        field.getPersistentData().putBoolean(MARK,true);
        TRACKED.put(field,new Commit(input,field,binding,gravity));
        var reference=new WeakReference<AreaField>(field);
        CASTERS.put(input.actor(),reference);TARGETS.put(input.target(),reference);
        boolean added=false;
        try{added=original.getAsBoolean();return added;}
        finally{if(!added)field.discard();}
    }

    public static boolean marked(Entity e){return e instanceof AreaField&&e.getPersistentData().getBoolean(MARK);}
    private static LivingEntity current(AreaField field){
        var c=TRACKED.get(field);
        if(c==null||field.isRemoved()||!(field.level() instanceof ServerLevel level)
            ||!level.getServer().isSameThread()||level.getGameTime()>=c.until||field.getMode()!=c.binding.profile.mode()
            ||(c.binding==SHADOW?field.getTarget()!=c.target.get():field.getTarget()!=null||!field.position().equals(c.origin)))return null;
        Mob caster=c.caster.get();
        LivingEntity target=c.target.get();
        ManasSkillInstance skill=c.skill.get();
        if(caster==null||target==null||skill==null||caster.level()!=level
            ||field.getOwner()!=caster||!Objects.equals(c.owner,Combat.owner(caster)))return null;
        if(c.binding==GRAVITY){
            if(!c.gravity.equals(GravityArea.tuning())||!GravityArea.stable(field,c.gravity)||field.getLife()!=c.life
                ||!level.hasChunkAt(field.blockPosition())||!GravityArea.authority(caster,target,skill))return null;
        }else{
            if(!allowed(c.binding.id,caster,target,Math.min(c.reach,c.binding.profile.range(caster,skill)))
                ||(c.binding==CURSE&&RaceUtils.isUndead(target))||(c.binding==FIRE&&target.fireImmune()))return null;
            if(Settings.fieldZones&&!Settings.legacyNativeAdapters
                &&(!candidate(caster,skill)||!Combat.stillTargets(caster,target)))return null;
            if(c.binding==SHADOW&&(!Settings.fieldZones||!shadowEffect(field)||field.getLife()!=c.life
                ||!level.hasChunkAt(field.blockPosition())||!target.onGround()
                ||SkillUtils.isSkillToggled(target,ResistanceSkills.DARKNESS_ATTACK_NULLIFICATION.get())))return null;
        }
        var storage=SkillAPI.getSkillsFrom(caster);
        return storage!=null&&storage.getSkill(c.binding.id).orElse(null)==skill&&!skill.shouldRemove()?target:null;
    }
    public static boolean discardOrphan(AreaField field){
        if(!field.level().isClientSide()&&marked(field)&&current(field)==null){
            field.discard();return true;
        }
        return false;
    }
    /** Preserves one impact cue instead of broadcasting the native tick loop's cue every tick. */
    public static boolean fieldSound(AreaField field){
        return !marked(field)||field.getAge()==field.getTickEachHit()&&current(field)!=null;
    }
    public static boolean allow(Entity entity,Entity target){
        if(!marked(entity))return true;
        var current=current((AreaField)entity);
        return current!=null&&current==target&&entity.getBoundingBox().intersects(current.getBoundingBox());
    }
    /** Null means preserve the native query (unmarked). Empty means a committed field has no eligible occupant. */
    public static <T extends Entity> List<T> occupants(AreaField field,Class<T> type,AABB box){
        if(!marked(field))return null;
        LivingEntity target=current(field);
        return target!=null&&type.isInstance(target)&&box.intersects(target.getBoundingBox())?List.of(type.cast(target)):List.of();
    }

    public static void gravityPulse(AreaField field,LivingEntity target,Runnable original){
        if(!marked(field)){original.run();return;}
        var c=TRACKED.get(field);
        if(c==null||c.gravity==null||!allow(field,target))return;
        int age=field.getAge();
        if(age!=1&&(age<20||age%20!=0))return;
        if(c.pulse==null)c.pulse=new GravityPulse();
        if(c.pulse.running)return;
        c.pulse.running=true;
        try{original.run();}
        finally{c.pulse.running=false;}
    }

    public static boolean gravityStatus(AreaField field,LivingEntity target,MobEffectInstance effect,Entity source,
                                        java.util.function.BooleanSupplier original){
        if(!marked(field))return original.getAsBoolean();
        var c=TRACKED.get(field);
        if(c==null||c.gravity==null||c.pulse==null||!c.pulse.running||c.pulse.applying||source!=c.caster.get()||!allow(field,target))return false;
        int lane=GravityArea.status(effect,c.gravity);
        if(lane<0||c.pulse.attemptedAge[lane]==field.getAge())return false;
        c.pulse.attemptedAge[lane]=field.getAge();
        long now=field.level().getGameTime();
        var old=target.getEffect(effect.getEffect());
        // Preserve other native sources, including a stronger/manual application merged into our old instance.
        if(old!=null&&(old!=c.pulse.installed[lane]||old.getAmplifier()!=effect.getAmplifier()
                ||old.getDuration()>101-(now-c.pulse.installedAt[lane])))return false;
        var before=before(field,target,effect);
        boolean accepted;
        c.pulse.applying=true;
        try{accepted=original.getAsBoolean();}
        finally{c.pulse.applying=false;}
        var active=target.getEffect(effect.getEffect());
        if(accepted&&(active==effect||old!=null&&active==old&&active.getAmplifier()==effect.getAmplifier()
                &&active.getDuration()==effect.getDuration())){
            c.pulse.installed[lane]=active;c.pulse.installedAt[lane]=now;
            var caster=c.caster.get();
            var skill=c.skill.get();
            if(before!=null&&caster!=null&&skill!=null
                &&(active.getDuration()>before.duration||active.getAmplifier()>before.amplifier)){
                c.credited=true;Combat.gravityFieldOutcome(caster,target,skill);
            }
        }
        return accepted;
    }

    public static boolean allowStatus(Entity field,LivingEntity target,MobEffectInstance effect){
        if(!marked(field))return true;
        if(!allow(field,target))return false;
        // A manual cast can introduce an existing high amplifier after admission.
        var old=target.getEffect(effect.getEffect());
        return effect.getAmplifier()<=3&&(old==null||old.getAmplifier()<=3);
    }

    public record Outcome(float hp,double spirit,int duration,int amplifier){}
    public static Outcome before(Entity field,Entity target,MobEffectInstance effect){
        if(!marked(field)||!(target instanceof LivingEntity living))return null;
        var c=TRACKED.get(field);
        if(c==null||c.credited)return null;
        var old=effect==null?null:living.getEffect(effect.getEffect());
        var existence=TensuraStorages.getExistenceFrom(living);
        return new Outcome(living.getHealth(),existence==null?0:existence.getSpiritualHealth(),
            old==null?0:old.getDuration(),old==null?-1:old.getAmplifier());
    }
    public static void after(Entity field,Entity target,MobEffectInstance effect,Outcome before){
        if(before==null||!(target instanceof LivingEntity living))return;
        var c=TRACKED.get(field);
        if(c==null||c.credited)return;
        var caster=c.caster.get();
        var status=effect==null?null:living.getEffect(effect.getEffect());
        var existence=TensuraStorages.getExistenceFrom(living);
        if(caster!=null&&(living.getHealth()<before.hp||!living.isAlive()
            ||existence!=null&&existence.getSpiritualHealth()<before.spirit
            ||status!=null&&(status.getDuration()>before.duration||status.getAmplifier()>before.amplifier))){
            c.credited=true;Combat.fieldOutcome(caster,living,c.binding.id);
        }
    }

    public static void recordBurn(Entity field,LivingEntity target,int before){
        if(!marked(field)||target.getRemainingFireTicks()<=before)return;
        var c=TRACKED.get(field);
        if(c==null||c.credited)return;
        var caster=c.caster.get();
        if(caster!=null&&c.target.get()==target){c.credited=true;Combat.fieldOutcome(caster,target,c.binding.id);}
    }

    private ScopedFields(){}
}
