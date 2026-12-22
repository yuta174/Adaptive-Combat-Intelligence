package dev.tensura.aci;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.skill.extra.WaterManipulationSkill;
import io.github.manasmods.tensura.entity.projectile.magic.WaterBladeProjectile;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.ObjectSelectionHelper;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import java.util.*;
import java.lang.ref.WeakReference;
import java.util.function.BooleanSupplier;
import java.util.function.IntSupplier;
import dev.tensura.aci.mixin.StoneShotConfigAccessor;
/** Opt-in exact native projectile casts. No projectile damage is synthesized here. */
public final class ProjectileSpells {
    private static final String P="io.github.manasmods.tensura.ability.magic.", J="io.github.manasmods.tensura.entity.projectile.magic.";
    private static final String MARK="tensura_aci_projectile_v1", CASTER=MARK+"_caster", TARGET=MARK+"_target", OWNER=MARK+"_owner", NS=MARK+"_ns", PATH=MARK+"_path", OBSERVED=MARK+"_observed", PENDING=MARK+"_pending";
    static final ResourceLocation WATER_BLADE_ID=ResourceLocation.parse("tensura:water_blade");
    private static final String WATER_BLADE_CLASS="io.github.manasmods.tensura.ability.skill.common.WaterBladeSkill";
    private static final String BLADE_END=MARK+"_blade_end", BLADE_ORIGIN=MARK+"_blade_origin";
    private static final double BLADE_RANGE=18, BLADE_FLIGHT=20;
    private static final int BLADE_TICKS=20;
    private static final int MAX_PREPARED = 4;
    // An ACI flight cannot survive the loaded caster object that authorized it.
    // No strong world/entity reference and no rebind by a persistent UUID.
    private static final Map<Entity,WeakReference<Mob>> FLIGHT_OWNERS=new WeakHashMap<>();
    private record FieldFlight(WeakReference<LivingEntity> target, WeakReference<ManasSkillInstance> skill) {}
    private static final Map<Entity,FieldFlight> FIELD_FLIGHTS=new WeakHashMap<>();
    private record Spec(String projectile, double range, double priority, String preparationKey, IntSupplier batchSize) {
        Spec(String type, double range, double priority) { this(type, range, priority, null, null); }
        Spec(String type, double range, double priority, String key) { this(type, range, priority, key, null); }
        boolean prepared() { return preparationKey != null; }
        boolean batch() { return batchSize != null; }
        int count() { return batch() ? batchSize.getAsInt() : 1; }
        boolean bounded(int count) { return count >= 1 && count <= MAX_PREPARED; }
        String key(int index) { return batch() ? preparationKey + index : preparationKey; }
    }
    private static final String ICE_CLASS=P+"aspectual.ice.IcicleLanceMagic",
        LIGHTNING_CLASS=P+"spiritual.wind.LightningLanceMagic",
        STONE_CLASS=P+"aspectual.earth.StoneShotMagic",
        FIRE_CLASS=P+"aspectual.fire.FireLanceMagic", THUNDER_CLASS=P+"aspectual.lightning.ThunderLanceMagic";
    private static final ResourceLocation ICE_ID=ResourceLocation.parse("tensura:icicle_lance"),
        LIGHTNING_ID=ResourceLocation.parse("tensura:lightning_lance"),
        STONE_ID=ResourceLocation.parse("tensura:stone_shot");
    static final ResourceLocation FIRE_ID=ResourceLocation.parse("tensura:fire_lance"),
        THUNDER_ID=ResourceLocation.parse("tensura:thunder_lance");
    private static int stoneCount() {
        var config = StoneShotConfigAccessor.aci$config();
        return config == null ? 0 : config.stoneNumber;
    }
    private static final Map<String,Spec> SPECS=Map.ofEntries(
        Map.entry(ReflectorEchoRoutes.IMPL,new Spec(J+"ReflectorEchoProjectile",8,76)),
        Map.entry(ScopedCutShots.FUSION,new Spec(J+"FusionistProjectile",12,64)),
        Map.entry(ScopedCutShots.SLASH,new Spec(J+"AuraSlashProjectile",12,63)),
        Map.entry(ScopedCutShots.CUT,new Spec(J+"SpaceCutProjectile",12,64)),
        Map.entry(ScopedCutShots.CANNON,new Spec(J+"AuraSlashProjectile",8,67)),
        Map.entry(ScopedCutShots.FIRE,new Spec(J+"FireBallProjectile",12,64)),
        Map.entry(ScopedCutShots.BURDEN,new Spec(J+"GravitySphereProjectile",12,65)),
        Map.entry(ScopedCutShots.FLOAT,new Spec(J+"FloatSphereProjectile",12,66)),
        Map.entry(WaterOrb.CLASS,new Spec(J+"WaterBallProjectile",12,69)),
        Map.entry(ScopedAuraBullet.BASE,new Spec(J+"AuraBulletProjectile",18,64,ScopedAuraBullet.BODY)),
        Map.entry(ScopedAuraBullet.MAX,new Spec(J+"AuraBulletProjectile",18,66,ScopedAuraBullet.BODY)),
        Map.entry(WATER_BLADE_CLASS,new Spec(J+"WaterBladeProjectile",BLADE_RANGE,64)),
        Map.entry(P+"aspectual.fire.FireMagic",new Spec(J+"FireBoltProjectile",16,62)),
        Map.entry(P+"spiritual.fire.FireBoltMagic",new Spec(J+"FireBallProjectile",16,62)),
        Map.entry(P+"spiritual.water.WaterCutterMagic",new Spec(J+"WaterBladeProjectile",18,64)),
        Map.entry(P+"aspectual.water.WaterCutterMagic",new Spec(J+"WaterBladeProjectile",18,64)),
        Map.entry(P+"spiritual.wind.WindBladeMagic",new Spec(J+"WindBladeProjectile",18,64)),
        Map.entry(P+"aspectual.wind.WindCutterMagic",new Spec(J+"WindBladeProjectile",18,65)),
        Map.entry(FIRE_CLASS,new Spec(J+"FireLanceProjectile",16,65,"LanceID")),
        Map.entry(THUNDER_CLASS,new Spec(J+"ThunderLanceProjectile",16,66,"LanceID")),
        Map.entry(LIGHTNING_CLASS,new Spec(J+"LightningLanceProjectile",16,65,"LanceID")),
        Map.entry(P+"aspectual.water.AcidShellMagic",new Spec(J+"AcidBallProjectile",16,64,"ShellID")),
        Map.entry(ICE_CLASS,new Spec(J+"IceLanceProjectile",16,66,"LanceID")),
        Map.entry(STONE_CLASS,new Spec(J+"StoneShotProjectile",16,68,"StoneID_",ProjectileSpells::stoneCount)));
    private static final Map<Class<?>,AciApi.Adapter> CACHE=new HashMap<>();
    private static final Map<Entity,WeakReference<ManasSkillInstance>> BLADES=new WeakHashMap<>();
    private static final class PressGate {
        final int key;
        boolean storing,dispatching,entered,debitTried,debited,admitted,inserted;
        PressGate(int key){this.key=key;}
    }
    private record Context(Mob caster,LivingEntity target,ManasSkillInstance instance,int mode,Spec spec,Prepared prepared,PressGate gate){
        Context(Mob caster,LivingEntity target,ManasSkillInstance instance,int mode,Spec spec,Prepared prepared) {
            this(caster,target,instance,mode,spec,prepared,null);
        }
    }
    private static final ThreadLocal<Context> ACTIVE=new ThreadLocal<>();
    private static Spec spec(ManasSkillInstance instance) {
        String type = instance.getSkill().getClass().getName();
        var id = instance.getSkillId();
        if (id != null && id.getNamespace().equals("tensura")
                && (id.getPath().equals("fire_aspectual") || id.getPath().equals("water_cutter_aspectual"))
                && aspectualShape(instance)==0) return null;
        if(ScopedCutShots.bodyClass(type)&&!ScopedCutShots.shape(instance))return null;
        if(type.equals(WaterOrb.CLASS)&&!WaterOrb.matches(instance))return null;
        if((type.equals(ScopedAuraBullet.BASE)||type.equals(ScopedAuraBullet.MAX))&&!ScopedAuraBullet.shape(instance))return null;
        if (type.equals(WATER_BLADE_CLASS) && !commonBlade(instance)) return null;
        if (type.equals(LIGHTNING_CLASS) && !LIGHTNING_ID.equals(instance.getSkillId())) return null;
        if (type.equals(ICE_CLASS) && !ICE_ID.equals(instance.getSkillId())) return null;
        if (type.equals(STONE_CLASS) && !STONE_ID.equals(instance.getSkillId())) return null;
        if (type.equals(FIRE_CLASS) && !FIRE_ID.equals(instance.getSkillId())) return null;
        if (type.equals(THUNDER_CLASS) && !THUNDER_ID.equals(instance.getSkillId())) return null;
        return SPECS.get(type);
    }
    static boolean migrationCandidate(ManasSkillInstance skill) { return spec(skill)!=null; }

    static boolean commonBlade(ManasSkillInstance skill) {
        return ScopedFields.baseVersion() && WATER_BLADE_ID.equals(skill.getSkillId())
            && skill.getSkill().getClass().getName().equals(WATER_BLADE_CLASS);
    }

    static boolean supportsBasicTrajectory(Mob actor) {
        // The optional native Warp Shot augmentation can debit extra MP and jump past walls.
        // Until separately audited, leave actors with this augmentation to native behavior.
        double warp = actor.getAttributeValue(TensuraAttributes.WARP_SHOT);
        return Double.isFinite(warp) && warp <= 0;
    }

    private static final String ASPECT_FIRE=P+"aspectual.fire.FireMagic", ASPECT_WATER=P+"aspectual.water.WaterCutterMagic";

    // Fire's mastered form fires three shots. Water mode 1 is a held repeat.
    // Admit only a one-shot native release with the exact registry shape.
    static int aspectualShape(String id,String type,int modes,String alternate) {
        if ("tensura:fire_aspectual".equals(id) && ASPECT_FIRE.equals(type) && modes==1) return 1;
        if ("tensura:water_cutter_aspectual".equals(id) && ASPECT_WATER.equals(type)
                && modes==2 && "water_cutter.repeat".equals(alternate)) return 2;
        return 0;
    }

    static int aspectualShape(ManasSkillInstance skill) {
        if (skill==null || skill.getSkillId()==null) return 0;
        var id=skill.getSkillId();
        if (!"tensura".equals(id.getNamespace()) ||
                !("fire_aspectual".equals(id.getPath()) || "water_cutter_aspectual".equals(id.getPath()))) return 0;
        if (!(skill.getSkill() instanceof io.github.manasmods.tensura.ability.magic.Magic magic)) return 0;
        int modes=skill.getModes();
        return aspectualShape(id.toString(),magic.getClass().getName(),modes,modes==2?magic.getModeId(skill,1):null);
    }

    static boolean aspectualCast(Mob actor,ManasSkillInstance skill) {
        if (!VerifiedLanes.aspectualActor(actor,skill) || !supportsBasicTrajectory(actor)
                || !(Combat.currentHostile(actor) instanceof Mob foe) || !Combat.ordinaryMovementMob(foe)) return false;
        double distance=actor.distanceToSqr(foe);
        return distance>16 && distance<=144 && Combat.owner(foe)==null;
    }

    private static boolean aspectualContact(Mob actor,Mob foe,ManasSkillInstance skill) {
        // A range floor is useful at cast time but should not invalidate a legal shot
        // when its target closes distance. A mastery change on release is also legal.
        var storage=io.github.manasmods.manascore.skill.api.SkillAPI.getSkillsFrom(actor);
        return Settings.aspectualProjectiles && Settings.verifiedDefaults && !Settings.legacyNativeAdapters
            && aspectualShape(skill)!=0 && !skill.isTemporarySkill() && !skill.shouldRemove() && !skill.isToggled()
            && storage!=null && storage.getSkill(skill.getSkillId()).orElse(null)==skill
            && supportsBasicTrajectory(actor) && Combat.owner(actor)==null && Combat.owner(foe)==null
            && Combat.ordinaryMovementMob(foe) && Combat.eligibleBaseDelayedAttack(actor,foe)
            && Combat.stillTargets(actor,foe);
    }

    private static boolean bladeResource(Mob actor) {
        var ability=TensuraStorages.getAbilityFrom(actor);
        double stored=ability==null ? 0 : ability.getWaterPoint();
        return supportsBasicTrajectory(actor) && (WaterManipulationSkill.hasWater(actor)
            || Double.isFinite(stored) && stored>=1);
    }

    // Prepared, targeted mode zero only. Recheck the very same learned instance in flight.
    private static boolean salvoShape(ManasSkillInstance i) {
        if (Settings.legacyNativeAdapters || i==null || i.getSkillId()==null
                || !(i.getSkill() instanceof io.github.manasmods.tensura.ability.magic.Magic spell))return false;
        if(expandedShape(i)||Settings.serpentLance&&SerpentLance.shape(i))return true;
        if(!Settings.fieldSalvos)return false;
        var id=i.getSkillId();
        String expected=STONE_ID.equals(id)?"stone_shot.spread":FIRE_ID.equals(id)?"fire_lance.single":
                THUNDER_ID.equals(id)?"thunder_lance.single":null;
        return expected!=null && spec(i)!=null && i.getModes()==2 && expected.equals(spell.getModeId(i,0));
    }
    static boolean addedLanceShape(String id,String type,int modes,String alternate) {
        return "tensura:lightning_lance".equals(id)&&LIGHTNING_CLASS.equals(type)&&modes==1
            ||"tensura:icicle_lance".equals(id)&&ICE_CLASS.equals(type)&&modes==2&&"icicle_lance.shot".equals(alternate);
    }
    private static boolean expandedShape(ManasSkillInstance i){
        if(!Settings.expandedLances||Settings.legacyNativeAdapters||i==null||i.getSkillId()==null
                || !(i.getSkill() instanceof io.github.manasmods.tensura.ability.magic.Magic spell))return false;
        var id=i.getSkillId();
        if(!ICE_ID.equals(id)&&!LIGHTNING_ID.equals(id))return false;
        return addedLanceShape(id.toString(),spell.getClass().getName(),i.getModes(),i.getModes()==2?spell.getModeId(i,1):null);
    }
    private static boolean fieldSalvoActor(Mob actor,ManasSkillInstance i){
        if(SerpentLance.species(actor,i))return SerpentLance.ready(actor,i);
        if(!expandedShape(i))return !SerpentLance.shape(i)&&VerifiedLanes.extendedActor(actor,i);
        if(!VerifiedLanes.expandedLanceActor(actor,i))return false;
        if(i.getSkill() instanceof io.github.manasmods.tensura.ability.magic.spiritual.wind.LightningLanceMagic skill){
            var spirit=TensuraStorages.getSpiritFrom(actor);
            var level=spirit==null?null:spirit.getSpiritLevel(io.github.manasmods.tensura.ability.magic.Element.WIND);
            if(level==null||level.compareTo(skill.getLevel())<0)return false;
        }
        return true;
    }
    static boolean fieldSalvo(Mob actor,ManasSkillInstance i){
        return salvoShape(i) && supportsBasicTrajectory(actor) && fieldSalvoActor(actor,i)
            && actor.distanceToSqr(actor.getTarget())>16 && (expandedShape(i)||!i.isMastered(actor));
    }
    private static boolean salvoContact(Mob actor,Mob foe,ManasSkillInstance i){
        var storage=io.github.manasmods.manascore.skill.api.SkillAPI.getSkillsFrom(actor);
        if(SerpentLance.species(actor,i))return SerpentLance.contact(actor,foe,i);
        return salvoShape(i) && storage!=null && storage.getSkill(i.getSkillId()).orElse(null)==i
            && actor.getTarget()==foe && supportsBasicTrajectory(actor)
            && Combat.eligibleBaseDelayedAttack(actor,foe) && fieldSalvoActor(actor,i);
    }
    static boolean enabled(Mob caster,ManasSkillInstance instance){
        if(ScopedCutShots.shape(instance))return ScopedCutShots.candidate(caster,instance);
        if(ScopedAuraBullet.id(instance))return ScopedAuraBullet.candidate(caster,instance);
        return WaterOrb.matches(instance)?WaterOrb.candidate(caster,instance):commonBlade(instance)?enabledBlade(caster,instance)
            :NightmaresDarts.enabled(caster,instance)||VerifiedLanes.projectile(caster,instance,0);
    }
    static boolean enabledBlade(Mob caster,ManasSkillInstance skill){
        return commonBlade(skill)&&((LegacyConfig.enables(LegacyConfig.Lane.PROJECTILE)&&Settings.projectiles)||VerifiedLanes.blade(caster,skill,0));
    }

    static AciApi.Adapter adapter(ManasSkillInstance instance) {
        Class<?> type = instance.getSkill().getClass();
        var spec = spec(instance);
        if (spec == null) return null;
        if(ScopedCutShots.echo(instance))return CACHE.computeIfAbsent(type,ignored->new StandardCast.Profile(
            AciApi.Role.DAMAGE,0,spec.priority(),true,false,(a,i)->8,(a,i,r)->ObjectSelectionHelper.getTargetingEntity(a,r,false,true),
            (a,t,i)->t==a.getTarget()&&ScopedCutShots.candidate(a,i),t->null,true,-1));
        if(ScopedAuraBullet.shape(instance))return CACHE.computeIfAbsent(type, ignored -> new StandardCast.Profile(
            AciApi.Role.DAMAGE,0,spec.priority(),true,false,(a,i)->18,
            (a,i,r)->ObjectSelectionHelper.getTargetingEntity(a,r,false,true),
            (a,foe,i)->foe==a.getTarget()&&ScopedAuraBullet.candidate(a,i),t->null,false,61));
        return CACHE.computeIfAbsent(type, ignored -> new StandardCast.Profile(
            AciApi.Role.DAMAGE, ScopedCutShots.shape(instance)?ScopedCutShots.mode(instance):0, spec.priority(), true, false,
            (caster, skill) -> SerpentWindBlade.range(caster,skill,spec.range()),
            (caster, skill, range) -> ObjectSelectionHelper.getTargetingEntity(caster, range, false, true),
            (caster, target, skill) -> enabled(caster,skill) && target != null && caster.distanceTo(target) > 2
                && (!spec.batch() || spec.bounded(spec.count()))
                && (!VerifiedLanes.isWindProjectile(skill)
                    || target instanceof Mob mob && Combat.ordinaryMovementMob(mob))
                && (!commonBlade(skill) || (bladeResource(caster)&&NativeOwnership.singleOwnerLane(caster,target,Combat.owner(caster)))),
            target -> null, commonBlade(instance)||ScopedCutShots.slash(instance)||ScopedCutShots.fusion(instance),ScopedCutShots.cannon(instance)?41:-1));
    }
    static boolean press(Mob actor,LivingEntity target,ManasSkillInstance skill,int key,int mode,BooleanSupplier original){
        if(ACTIVE.get()!=null||mode!=0||!enabledBlade(actor,skill)||!bladeResource(actor))return false;
        var gate=new PressGate(key);
        ACTIVE.set(new Context(actor,target,skill,mode,spec(skill),null,gate));
        try{original.getAsBoolean();return gate.inserted;}
        finally{ACTIVE.remove();}
    }
    private static Context bladeScope(LivingEntity actor){
        var c=ACTIVE.get();return c!=null&&c.gate!=null&&c.caster==actor?c:null;
    }
    public static boolean bladeScoped(LivingEntity actor){return bladeScope(actor)!=null;}
    static boolean activeBladePress(LivingEntity actor,ManasSkillInstance skill){
        var c=bladeScope(actor);return c!=null&&c.gate.entered&&c.instance==skill;
    }
    public static boolean bladeStorage(LivingEntity actor,ManasSkillInstance skill,int key,int mode,BooleanSupplier original){
        var c=bladeScope(actor);
        if(c==null)return original.getAsBoolean();
        var g=c.gate;
        if(g.storing||skill!=c.instance||key!=g.key||mode!=0)return false;
        g.storing=true;
        try{return original.getAsBoolean();}finally{g.storing=false;}
    }
    public static void bladeDispatch(LivingEntity actor,ManasSkillInstance skill,int key,int mode,Runnable original){
        var c=bladeScope(actor);
        if(c==null){original.run();return;}
        var g=c.gate;
        if(!g.storing||g.dispatching||skill!=c.instance||key!=g.key||mode!=0)return;
        g.dispatching=true;
        try{original.run();}finally{g.dispatching=false;}
    }
    public static boolean claimBladePress(LivingEntity actor,ManasSkillInstance skill,int key,int mode){
        var c=bladeScope(actor);if(c==null)return true;
        if(!c.gate.dispatching||c.gate.entered||c.instance!=skill||c.gate.key!=key||mode!=0
            ||!bladeResource(c.caster)||!Combat.stillAuthorizesProjectilePress(c.caster,c.target,skill,mode))return false;
        c.gate.entered=true;return true;
    }
    public static boolean bladeOutOfEnergy(LivingEntity actor,ManasSkillInstance skill,int mode,BooleanSupplier original){
        var c=bladeScope(actor);if(c==null)return original.getAsBoolean();
        if(c.gate.debitTried||!bladeLive(c,skill,mode)||!bladeResource(c.caster))return true;
        c.gate.debitTried=true;boolean out=original.getAsBoolean();c.gate.debited=!out;return out;
    }
    private static boolean bladeLive(Context c,ManasSkillInstance skill,int mode){
        return c.instance==skill&&c.gate.dispatching&&c.gate.entered&&mode==0&&supportsBasicTrajectory(c.caster)
            &&Combat.stillAuthorizesProjectilePress(c.caster,c.target,skill,mode);
    }
    public static boolean bladePressAuthority(LivingEntity actor,ManasSkillInstance skill,int mode){
        var c=bladeScope(actor);return c==null||c.gate.debited&&bladeLive(c,skill,mode);
    }
    public static void bladePlacement(LivingEntity actor,Entity shot,boolean inserted){
        var c=bladeScope(actor);
        if(c==null||!c.gate.admitted||!isCommonBlade(shot))return;
        if(inserted)c.gate.inserted=true;else BLADES.remove(shot);
    }

    private static boolean straight(WaterBladeProjectile blade) {
        var v=blade.getDeltaMovement();
        return Double.isFinite(v.lengthSqr()) && v.lengthSqr()>1.0e-6 && v.lengthSqr()<=64
            && blade.getSize()>0 && Float.isFinite(blade.getSize()) && blade.getSize()<=2
            && blade.getHitRadius()==0 && blade.getExplosionRadius()==0 && blade.getEffectRange()==0
            && blade.getMobEffect()==null && blade.getBurnTicks()==0
            && blade.getSecondaryDamage()==0 && blade.getKnockForce()==0
            && blade.getDelayTick()==0 && blade.getArmorHurt()==0 && !blade.isIgnoreInvulnerabilityOnHit()
            && !blade.isPiercingBlock() && !blade.isPiercingEntity() && !blade.noPhysics;
    }

    private static boolean clear(ServerLevel level, Entity shot, Vec3 from, Vec3 to) {
        var start=BlockPos.containing(from); var end=BlockPos.containing(to);
        return level.hasChunksAt(start,end)
            && level.clip(new ClipContext(from,to,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,shot))
                .getType()==HitResult.Type.MISS;
    }

    public static boolean admitBlade(Entity entity, LivingEntity caster, ManasSkillInstance skill, int mode) {
        var c=ACTIVE.get();
        if (c==null || !commonBlade(c.instance) || c.caster!=caster || c.instance!=skill) return true;
        if (!(entity instanceof WaterBladeProjectile blade) || !(blade.level() instanceof ServerLevel level)
                || !isCommonBlade(blade) || blade.getOwner()!=caster || !bladePressAuthority(caster,skill,mode)
                || c.gate.admitted || !straight(blade) || blade.getLife()<=0
                || !Float.isFinite(blade.getDamage()) || blade.getDamage()<=0) return false;
        Vec3 origin=blade.getBoundingBox().getCenter(), eyes=caster.getEyePosition();
        var contact=c.target.getBoundingBox().inflate(0.1)
            .clip(origin,origin.add(blade.getDeltaMovement().normalize().scale(BLADE_RANGE)));
        if (eyes.distanceToSqr(origin)>2.25 || contact.isEmpty()
                || !clear(level,blade,eyes,origin) || !clear(level,blade,origin,contact.get())) return false;
        var tag=blade.getPersistentData();
        tag.putLong(BLADE_END,level.getGameTime()+BLADE_TICKS);
        tag.putLong(BLADE_ORIGIN,BlockPos.containing(origin).asLong());
        c.gate.admitted=true;
        BLADES.put(blade,new WeakReference<>(skill));
        return true;
    }

    public static boolean isCommonBlade(Entity shot) {
        return committedType(shot,J+"WaterBladeProjectile",WATER_BLADE_ID);
    }

    public static boolean safeBladeTick(Entity shot) {
        if (!(shot instanceof WaterBladeProjectile blade) || !(shot.level() instanceof ServerLevel level)
                || !ScopedFields.baseVersion() || !straight(blade)) return false;
        var tag=shot.getPersistentData();
        long remaining=tag.getLong(BLADE_END)-level.getGameTime();
        if (!tag.contains(BLADE_ORIGIN) || remaining<=0 || remaining>BLADE_TICKS) return false;
        Vec3 from=shot.getBoundingBox().getCenter();
        // The native entity broad phase is translated one extra unit ahead of movement
        // and executes before the native block clip. Include that margin in the guard.
        Vec3 sweep=shot.getDeltaMovement().add(shot.getDeltaMovement().normalize());
        Vec3 to=from.add(sweep);
        Vec3 origin=Vec3.atCenterOf(BlockPos.of(tag.getLong(BLADE_ORIGIN)));
        var target=delayedLaunchTarget(shot);
        return target!=null && origin.distanceToSqr(from)<=BLADE_FLIGHT*BLADE_FLIGHT
            && clear(level,shot,from,to) && clear(level,shot,shot.position(),shot.position().add(sweep));
    }

    static void release(Mob caster,LivingEntity target,ManasSkillInstance instance,int mode,Runnable original){
        Spec s=spec(instance);if(s==null||ACTIVE.get()!=null)return;
        ACTIVE.set(new Context(caster,target,instance,mode,s,null));try{original.run();}finally{ACTIVE.remove();}
    }
    static boolean prepares(ManasSkillInstance instance) {
        var spec = spec(instance);
        return spec != null && spec.prepared();
    }
    static final class Prepared {
        private final WeakReference<ManasSkillInstance> skill;
        private record Entry(int id, WeakReference<Entity> entity) {}
        private final List<Entry> entities = new ArrayList<>();
        private final Spec spec;
        private final int expected;
        private boolean committed, overflow;
        private Long serpentOpportunity;
        Prepared(ManasSkillInstance instance) {
            skill = new WeakReference<>(instance);
            spec = spec(instance);
            expected = spec.count();
        }
        void capture(Entity projectile) {
            if (entities.size() >= expected || entities.size() >= MAX_PREPARED) {
                overflow = true;
                projectile.discard();
                return;
            }
            entities.add(new Entry(projectile.getId(), new WeakReference<>(projectile)));
        }
        boolean present(Mob actor) {
            if(serpentOpportunity!=null&&!Objects.equals(serpentOpportunity,SerpentLance.opportunity(actor)))return false;
            if (overflow || entities.size() != expected || spec.count() != expected) return false;
            var i = skill.get();
            if (i == null || i.getTag() == null) return false;
            var tag = i.getTag();
            if (spec.batch() && (tag.getInt(spec.key(expected)) != 0 || tag.getInt("MagicCircleID") != 0))
                return false;
            for (int n = 0; n < entities.size(); n++) {
                var p = entities.get(n).entity().get();
                if (!(p instanceof Projectile projectile) || p.isRemoved() || !p.noPhysics
                        || RaphaelBodies.marked(p)&&!RaphaelBodies.live(p,null)
                        || projectile.getOwner() != actor || actor.level().getEntity(p.getId()) != p
                        || tag.getInt(spec.key(n)) != p.getId()) return false;
            }
            return true;
        }
        Entity ownedEntity(){return entities.size()==1?entities.getFirst().entity().get():null;}
        void confirmLaunch() {
            var i = skill.get();
            if (i == null || i.getTag() == null || entities.size() != expected) return;
            for (int n = 0; n < entities.size(); n++) {
                var p = entities.get(n).entity().get();
                if (p == null || p.isRemoved() || p.noPhysics||RaphaelBodies.marked(p)&&!RaphaelBodies.live(p,null)
                        || i.getTag().getInt(spec.key(n)) == p.getId()) return;
            }
            committed = true;
            for (var ref : entities) {
                var p = ref.entity().get();
                if (p != null) p.getPersistentData().remove(PENDING);
            }
        }
        void cancel() {
            if (committed) return;
            var i = skill.get();
            var tag = i == null ? null : i.getTag();
            boolean dirty = false;
            for (int n = 0; n < entities.size(); n++) {
                var entry = entities.get(n);
                var p = entry.entity().get();
                if (p != null) p.discard();
                String key = spec.key(n);
                if (tag != null && tag.getInt(key) == entry.id()) {
                    tag.remove(key);
                    if(ScopedAuraBullet.id(i))tag.remove(ScopedAuraBullet.TIER);
                    dirty = true;
                }
            }
            if (dirty) i.markDirty();
            entities.clear();
        }
    }
    private static boolean canPrepare(Mob caster, ManasSkillInstance instance, Prepared prepared) {
        var spec = prepared.spec;
        if (!spec.bounded(prepared.expected) || spec.count() != prepared.expected) return false;
        if(ScopedAuraBullet.id(instance)&&!ScopedAuraBullet.empty(instance))return false;
        var tag = instance.getTag();
        if (tag != null && spec.batch()) {
            // Stone release reads a sentinel slot too. Native press can discard existing objects,
            // and a pre-existing circle may be adopted by the spells. Neither belongs to this cast.
            for (int n = 0; n <= prepared.expected; n++)
                if (tag.getInt(spec.key(n)) != 0) return false;
            if (tag.getInt("MagicCircleID") != 0) return false;
        } else if (tag != null && (singleLance(instance.getSkillId())||(expandedShape(instance)||SerpentLance.species(caster,instance))&&!RaphaelBodies.selected(caster))
                && (tag.getInt("MagicCircleID") != 0 || tag.getInt(spec.key(0)) != 0)) {
            return false;
        } else if (tag != null && tag.getInt(spec.key(0)) != 0) {
            var existing = caster.level().getEntity(tag.getInt(spec.key(0)));
            if (existing != null && existing.getClass().getName().equals(spec.projectile())) return false;
        }
        return true;
    }
    static boolean checkPreparation(Mob caster, ManasSkillInstance skill, Prepared prepared, boolean releasing) {
        return prepared == null || (releasing ? prepared.present(caster) : canPrepare(caster, skill, prepared));
    }
    static boolean prepare(Mob caster, LivingEntity target, ManasSkillInstance instance, int mode,
                           Prepared prepared, BooleanSupplier nativePress) {
        if (ACTIVE.get() != null || mode != 0 || !canPrepare(caster, instance, prepared)) return false;
        var spec = prepared.spec;
        if(SerpentLance.species(caster,instance)){prepared.serpentOpportunity=SerpentLance.opportunity(caster);if(prepared.serpentOpportunity==null)return false;}
        ACTIVE.set(new Context(caster,target,instance,mode,spec,prepared));
        try { return nativePress.getAsBoolean() && prepared.present(caster); }
        finally { ACTIVE.remove(); }
    }
    public static void mark(Entity projectile,LivingEntity caster,ManasSkillInstance instance,int mode){
        Context c=ACTIVE.get();if(c==null||c.caster!=caster||c.instance!=instance||c.mode!=mode||!projectile.getClass().getName().equals(c.spec.projectile))return;
        var tag=projectile.getPersistentData();var id=instance.getSkillId();if(id==null)return;
        tag.putString(CASTER,caster.getUUID().toString());tag.putString(TARGET,c.target.getUUID().toString());tag.putString(OWNER,Objects.toString(Combat.owner(caster),""));tag.putString(NS,id.getNamespace());tag.putString(PATH,id.getPath());tag.putInt(MARK,1);
        FLIGHT_OWNERS.put(projectile,new WeakReference<>(c.caster));
        if(WaterOrb.cutterSpecies(c.caster,instance))WaterOrb.cutterLaunched(c.caster);
        if(ScopedAuraBullet.id(instance)&&!tag.contains("tensura_aci_aura_bullet_birth"))
            tag.putLong("tensura_aci_aura_bullet_birth",caster.level().getGameTime());
        if (ScopedAuraBullet.id(instance)||WaterOrb.cutterSpecies(c.caster,instance) || aspectualShape(instance)!=0 || VerifiedLanes.fieldWind(c.caster,instance) || salvoShape(instance) && !RaphaelBodies.selected(c.caster)) {
            FIELD_FLIGHTS.put(projectile,new FieldFlight(new WeakReference<>(c.target),new WeakReference<>(instance)));
        }
        if(RaphaelBodies.selected(c.caster)){
            RaphaelBodies.mark(projectile,c.caster,instance,c.target);
            if(projectile.isRemoved())return;
        }
        if(c.prepared()!=null) {
            // The native mob form creates no casting circle, so native noPhysics preparation
            // can otherwise stay at the constructor's world origin until release.
            if (STONE_ID.equals(id) || singleLance(id) || isExpandedLance(projectile) || RaphaelBodies.marked(projectile)) projectile.setPos(caster.getEyePosition());
            tag.putBoolean(PENDING,true);
            c.prepared().capture(projectile);
        }
    }
    public static boolean marked(Entity p){return p.level() instanceof ServerLevel&&p.getPersistentData().getInt(MARK)==1;}
    private static Mob residentCaster(Entity p){
        if(!(p instanceof Projectile projectile)||!(projectile.getOwner() instanceof Mob mob)
            ||!mob.isAlive()||mob.isRemoved()||mob.level()!=p.level())return null;
        var authorized=FLIGHT_OWNERS.get(p);
        return authorized!=null&&authorized.get()==mob&&!StockCastOwnership.blocksAci(mob)?mob:null;
    }
    private static Mob caster(Entity p){
        var mob=residentCaster(p);
        if(mob==null)return null;
        var tag=p.getPersistentData();
        return tag.getString(CASTER).equals(mob.getUUID().toString())
            &&tag.getString(OWNER).equals(Objects.toString(Combat.owner(mob),""))?mob:null;
    }
    public static boolean liveStockFlight(Entity shot){
        if(!marked(shot))return true;
        var a=residentCaster(shot);if(a==null)return false;
        if(cutShot(shot))return ScopedCutShots.live(shot,null);
        if(!scopedAuraBullet(shot))return true;
        var ref=FIELD_FLIGHTS.get(shot);
        if(ref==null)return false;
        var skill=ref.skill().get();var foe=ref.target().get();
        if(skill==null||foe==null)return false;
        return shot.getPersistentData().getBoolean(PENDING)
            ?shot.noPhysics&&ScopedAuraBullet.stable(a,foe,skill)
            :ScopedAuraBullet.safeFlight(shot,a,foe,skill);
    }
    public static boolean cutShot(Entity p){
        if(!marked(p))return false;
        var tag=p.getPersistentData();String path=tag.getString(PATH);
        return tag.getString(NS).equals("tensura")&&(path.equals("aura_slash")||path.equals("dimension_cutter")||path.equals("ogre_sword_cannon")||path.equals("fire_ball")||path.equals("burden")||path.equals("float")||path.equals("reflector")||path.equals("fusionist"));
    }
    public static boolean echoShot(Entity p){
        if(!marked(p))return false;
        var tag=p.getPersistentData();
        return "tensura".equals(tag.getString(NS))&&"reflector".equals(tag.getString(PATH));
    }
    public static boolean scopedAuraBullet(Entity p){
        if(!marked(p))return false;
        var tag=p.getPersistentData();String skill=tag.getString(PATH);
        return tag.getString(NS).equals("tensura")&&(skill.equals("magic_bullet")||skill.equals("maximum_magic_bullet"));
    }
    static void rejectOrphanedPreparation(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent event) {
        var projectile = event.getEntity();
        if (event.loadedFromDisk() && projectile instanceof Projectile && marked(projectile))
            event.setCanceled(true);
    }
    private static ManasSkillInstance launchedBladeSkill(Entity shot){var ref=BLADES.get(shot);return ref==null?null:ref.get();}
    public static boolean allow(Entity p,Entity target){if(!marked(p))return true;if(WaterOrb.flight(p)&&!WaterOrb.allow(p,target))return false;
        if(p.isRemoved() || p.getPersistentData().getBoolean(PENDING)||!RaphaelBodies.live(p,target))return false;
        Mob mob=caster(p);if(mob==null)return false;
        // Preserve native barrier collision. Do not turn a projectile into barrier bypass.
        if(!(target instanceof LivingEntity living))return target.getClass().getName().equals("io.github.manasmods.tensura.entity.magic.barrier.BarrierPart");
        if(cutShot(p)&&!ScopedCutShots.live(p,target))return false;
        var flight=FIELD_FLIGHTS.get(p);
        if (flight!=null) {
            var learned=flight.skill().get();
            if (!(living instanceof Mob foe) || flight.target().get()!=foe || learned==null
                    || !(ScopedAuraBullet.id(learned)?ScopedAuraBullet.safeFlight(p,mob,foe,learned):WaterOrb.cutterSpecies(mob,learned) ? WaterOrb.cutterContact(mob,foe,learned) : aspectualShape(learned)!=0 ? aspectualContact(mob,foe,learned)
                        : salvoShape(learned) ? salvoContact(mob,foe,learned) : VerifiedLanes.fieldContact(mob,foe,learned))) return false;
        }
        if (isCommonBlade(p)) {
            if (!p.getPersistentData().getString(TARGET).equals(target.getUUID().toString())
                    || !(p instanceof WaterBladeProjectile blade) || !straight(blade)
                    || ((ServerLevel)p.level()).getGameTime()>=p.getPersistentData().getLong(BLADE_END)
                    || !supportsBasicTrajectory(mob)
                    || !Combat.learnedProjectileAuthority(mob,living,launchedBladeSkill(p))) return false;
        }
        return Policy.projectileAllowed(true,true,target.level()==p.level()&&target.isAlive()&&!target.isRemoved()&&!target.isSpectator()&&!living.hasInfiniteMaterials(),p.getPersistentData().getString(TARGET).equals(target.getUUID().toString()),Combat.friendly(mob,living));
    }
    public static boolean physicalBladeContact(Entity shot, Entity target) {
        if (!isCommonBlade(shot)) return true;
        Vec3 from=shot.getBoundingBox().getCenter(), to=target.getBoundingBox().getCenter();
        return from.distanceToSqr(to)<=10*10 && clear((ServerLevel)shot.level(),shot,from,to);
    }

    static boolean singleLance(ResourceLocation id) {
        return FIRE_ID.equals(id) || THUNDER_ID.equals(id);
    }

    private static boolean committedType(Entity shot,String type,ResourceLocation id) {
        if (!marked(shot) || !shot.getClass().getName().equals(type)) return false;
        var tag = shot.getPersistentData();
        return !tag.getBoolean(PENDING) && tag.getString(NS).equals(id.getNamespace())
            && tag.getString(PATH).equals(id.getPath());
    }

    public static boolean hasSingleLanceLock(Entity shot) {
        return committedType(shot,J+"FireLanceProjectile",FIRE_ID)
            || committedType(shot,J+"ThunderLanceProjectile",THUNDER_ID);
    }

    /** Only exact committed delayed preparations use this input. A pending native press also updates
     * its orientation; forcing a committed target lookup there would discard the projectile before add. */
    public static boolean hasDelayedLaunchLock(Entity shot) {
        return hasSingleLanceLock(shot)||RaphaelBodies.marked(shot)&&committedType(shot,J+"LightningLanceProjectile",RaphaelBodies.LANCE)
            ||committedType(shot,J+"StoneShotProjectile",STONE_ID)||isExpandedLance(shot)&&!shot.getPersistentData().getBoolean(PENDING);
    }

    public static boolean isExpandedLance(Entity shot){
        if(!marked(shot)||!FIELD_FLIGHTS.containsKey(shot))return false;
        var tag=shot.getPersistentData();
        if(!"tensura".equals(tag.getString(NS)))return false;
        return switch(tag.getString(PATH)){
            case "icicle_lance" -> shot.getClass().getName().equals(J+"IceLanceProjectile");
            case "lightning_lance" -> shot.getClass().getName().equals(J+"LightningLanceProjectile");
            default -> false;
        };
    }

    public static boolean expandedLanceFlight(Entity shot){
        if(!isExpandedLance(shot))return true;
        if(!(shot instanceof io.github.manasmods.tensura.entity.projectile.TensuraFlyingProjectile p)
                ||!(shot.level() instanceof ServerLevel level)||!Settings.enabled
                ||!Settings.expandedLances&&!(Settings.serpentLance&&SerpentLance.species(residentCaster(shot),FIELD_FLIGHTS.get(shot).skill().get()))
                ||p.getHitRadius()!=0||p.getExplosionRadius()!=0||p.isPiercingBlock()
                ||p.getArmorHurt()!=0||p.getBurnTicks()!=0)return false;
        if(p instanceof io.github.manasmods.tensura.entity.projectile.magic.IceLanceProjectile ice&&ice.isIceBreaker())return false;
        if(shot.getPersistentData().getBoolean(PENDING))return shot.noPhysics&&residentCaster(shot)!=null;
        if(!Float.isFinite(p.getDamage())||p.getDamage()<0||p.getDamage()>1024||!Float.isFinite(p.getSecondaryDamage())
                ||p.getSecondaryDamage()<0||p.getSecondaryDamage()>1024)return false;
        var foe=delayedLaunchTarget(shot);
        if(foe==null)return false;
        if(shot.getVehicle()!=null)return shot.getVehicle()==foe&&expandedLanceContact(shot,foe);
        if(p.getDelayTick()>0)return safeSingleLanceLaunch(shot);
        var from=shot.getBoundingBox().getCenter();
        var v=shot.getDeltaMovement();
        return Double.isFinite(v.lengthSqr())&&v.lengthSqr()<=64&&clear(level,shot,from,from.add(v).add(v.normalize()));
    }

    public static boolean expandedLanceContact(Entity shot,Entity target){
        if(!isExpandedLance(shot))return true;
        if(target.getClass().getName().equals("io.github.manasmods.tensura.entity.magic.barrier.BarrierPart"))return true;
        var from=shot.getBoundingBox().getCenter();var to=target.getBoundingBox().getCenter();
        return allow(shot,target)&&from.distanceToSqr(to)<=16&&clear((ServerLevel)shot.level(),shot,from,to);
    }

    static LivingEntity markedTarget(Entity shot,ServerLevel level){
        try{
            var e=level.getEntity(UUID.fromString(shot.getPersistentData().getString(TARGET)));
            return e instanceof LivingEntity t?t:null;
        }catch(IllegalArgumentException ignored){return null;}
    }

    public static LivingEntity delayedLaunchTarget(Entity shot) {
        if (!(shot.level() instanceof ServerLevel level)) return null;
        try {
            var entity = level.getEntity(UUID.fromString(shot.getPersistentData().getString(TARGET)));
            return entity instanceof LivingEntity target && allow(shot,target)?target:null;
        } catch (IllegalArgumentException invalidId) {
            return null;
        }
    }

    /** A single pass per delayed projectile tick, before any native collision or movement. */
    public static boolean safeSingleLanceLaunch(Entity shot) {
        if (!(shot.level() instanceof ServerLevel level) || !(shot instanceof Projectile p)
                || !(p.getOwner() instanceof Mob actor) || !Settings.enabled) return false;
        if (!Settings.projectiles) {
            var flight=FIELD_FLIGHTS.get(shot);
            if(flight==null || !salvoShape(flight.skill().get()))return false;
        }
        var target=delayedLaunchTarget(shot);
        if(target==null || actor.distanceToSqr(target)>16*16 || !actor.hasLineOfSight(target))return false;
        // Native repositioning can put the muzzle ahead of the caster's eyes. Do not launch
        // from the far side of a new wall between the two.
        var aim=actor.getEyePosition();
        var muzzle=shot.position();
        if(aim.distanceToSqr(muzzle)>9)return false;
        var clip=level.clip(new net.minecraft.world.level.ClipContext(aim,muzzle,
            net.minecraft.world.level.ClipContext.Block.COLLIDER,
            net.minecraft.world.level.ClipContext.Fluid.NONE,actor));
        return clip.getType()==net.minecraft.world.phys.HitResult.Type.MISS;
    }

    public record Impact(float health, double spiritualHealth) {
        boolean damaged(LivingEntity target) {
            return target.getHealth() < health || spirit(target) < spiritualHealth || !target.isAlive();
        }
    }
    private static double spirit(LivingEntity target) {
        var existence = TensuraStorages.getExistenceFrom(target);
        return existence == null ? 0 : existence.getSpiritualHealth();
    }
    public static Impact beforeHit(Entity projectile, Entity target) {
        if (!(target instanceof LivingEntity living) || !marked(projectile)
            || projectile.getPersistentData().getInt(OBSERVED) == 1) return null;
        return new Impact(living.getHealth(), spirit(living));
    }
    public static void hit(Entity p,Entity target,Impact impact){if(impact==null||!(target instanceof LivingEntity living))return;Mob mob=caster(p);if(mob==null||!p.getPersistentData().getString(TARGET).equals(target.getUUID().toString()))return;
        var tag=p.getPersistentData();if(tag.getInt(OBSERVED)==1)return;tag.putInt(OBSERVED,1);try{Combat.projectileOutcome(mob,living,ResourceLocation.fromNamespaceAndPath(tag.getString(NS),tag.getString(PATH)),impact.damaged(living));}catch(RuntimeException ignored){} // diagnostics cannot break native hits
    }
    private ProjectileSpells(){}
}
