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
        STONE_CLASS=P+"aspectual.earth.StoneShotMagic",
        FIRE_CLASS=P+"aspectual.fire.FireLanceMagic", THUNDER_CLASS=P+"aspectual.lightning.ThunderLanceMagic";
    private static final ResourceLocation ICE_ID=ResourceLocation.parse("tensura:icicle_lance"),
        STONE_ID=ResourceLocation.parse("tensura:stone_shot");
    static final ResourceLocation FIRE_ID=ResourceLocation.parse("tensura:fire_lance"),
        THUNDER_ID=ResourceLocation.parse("tensura:thunder_lance");
    private static int stoneCount() {
        var config = StoneShotConfigAccessor.aci$config();
        return config == null ? 0 : config.stoneNumber;
    }
    private static final Map<String,Spec> SPECS=Map.ofEntries(
        Map.entry(WATER_BLADE_CLASS,new Spec(J+"WaterBladeProjectile",BLADE_RANGE,64)),
        Map.entry(P+"aspectual.fire.FireMagic",new Spec(J+"FireBoltProjectile",16,62)),
        Map.entry(P+"spiritual.fire.FireBoltMagic",new Spec(J+"FireBallProjectile",16,62)),
        Map.entry(P+"spiritual.water.WaterCutterMagic",new Spec(J+"WaterBladeProjectile",18,64)),
        Map.entry(P+"aspectual.water.WaterCutterMagic",new Spec(J+"WaterBladeProjectile",18,64)),
        Map.entry(P+"spiritual.wind.WindBladeMagic",new Spec(J+"WindBladeProjectile",18,64)),
        Map.entry(P+"aspectual.wind.WindCutterMagic",new Spec(J+"WindBladeProjectile",18,65)),
        Map.entry(FIRE_CLASS,new Spec(J+"FireLanceProjectile",16,65,"LanceID")),
        Map.entry(THUNDER_CLASS,new Spec(J+"ThunderLanceProjectile",16,66,"LanceID")),
        Map.entry(P+"spiritual.wind.LightningLanceMagic",new Spec(J+"LightningLanceProjectile",16,65,"LanceID")),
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
        if (type.equals(WATER_BLADE_CLASS) && !commonBlade(instance)) return null;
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

    private static boolean supportsBasicTrajectory(Mob actor) {
        // The optional native Warp Shot augmentation can debit extra MP and jump past walls.
        // Until separately audited, leave actors with this augmentation to native behavior.
        double warp = actor.getAttributeValue(TensuraAttributes.WARP_SHOT);
        return Double.isFinite(warp) && warp <= 0;
    }

    private static boolean bladeResource(Mob actor) {
        var ability=TensuraStorages.getAbilityFrom(actor);
        double stored=ability==null ? 0 : ability.getWaterPoint();
        return supportsBasicTrajectory(actor) && (WaterManipulationSkill.hasWater(actor)
            || Double.isFinite(stored) && stored>=1);
    }

    static boolean enabled(Mob caster,ManasSkillInstance instance){
        return commonBlade(instance)?enabledBlade(caster,instance)
            :Settings.projectiles||VerifiedLanes.projectile(caster,instance,0);
    }
    static boolean enabledBlade(Mob caster,ManasSkillInstance skill){
        return commonBlade(skill)&&((LegacyConfig.enables(LegacyConfig.Lane.PROJECTILE)&&Settings.projectiles)||VerifiedLanes.blade(caster,skill,0));
    }

    static AciApi.Adapter adapter(ManasSkillInstance instance) {
        Class<?> type = instance.getSkill().getClass();
        var spec = spec(instance);
        if (spec == null) return null;
        return CACHE.computeIfAbsent(type, ignored -> new StandardCast.Profile(
            AciApi.Role.DAMAGE, 0, spec.priority(), true, false,
            (caster, skill) -> spec.range(),
            (caster, skill, range) -> ObjectSelectionHelper.getTargetingEntity(caster, range, false, true),
            (caster, target, skill) -> enabled(caster,skill) && target != null && caster.distanceTo(target) > 2
                && (!spec.batch() || spec.bounded(spec.count()))
                && (!VerifiedLanes.isWindProjectile(skill)
                    || target instanceof Mob mob && Combat.ordinaryMovementMob(mob))
                && (!commonBlade(skill) || (bladeResource(caster)&&NativeOwnership.singleOwnerLane(caster,target,Combat.owner(caster)))),
            target -> null, commonBlade(instance)));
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
        var tag = instance.getTag();
        if (tag != null && spec.batch()) {
            // Stone release reads a sentinel slot too. Native press can discard existing objects,
            // and a pre-existing circle may be adopted by the spells. Neither belongs to this cast.
            for (int n = 0; n <= prepared.expected; n++)
                if (tag.getInt(spec.key(n)) != 0) return false;
            if (tag.getInt("MagicCircleID") != 0) return false;
        } else if (tag != null && singleLance(instance.getSkillId())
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
        ACTIVE.set(new Context(caster,target,instance,mode,spec,prepared));
        try { return nativePress.getAsBoolean() && prepared.present(caster); }
        finally { ACTIVE.remove(); }
    }
    public static void mark(Entity projectile,LivingEntity caster,ManasSkillInstance instance,int mode){
        Context c=ACTIVE.get();if(c==null||c.caster!=caster||c.instance!=instance||c.mode!=mode||!projectile.getClass().getName().equals(c.spec.projectile))return;
        var tag=projectile.getPersistentData();var id=instance.getSkillId();if(id==null)return;
        tag.putString(CASTER,caster.getUUID().toString());tag.putString(TARGET,c.target.getUUID().toString());tag.putString(OWNER,Objects.toString(Combat.owner(caster),""));tag.putString(NS,id.getNamespace());tag.putString(PATH,id.getPath());tag.putInt(MARK,1);
        FLIGHT_OWNERS.put(projectile,new WeakReference<>(c.caster));
        if (VerifiedLanes.fieldWind(c.caster,instance)) {
            FIELD_FLIGHTS.put(projectile,new FieldFlight(new WeakReference<>(c.target),new WeakReference<>(instance)));
        }
        if(RaphaelBodies.selected(c.caster)){
            RaphaelBodies.mark(projectile,c.caster,instance,c.target);
            if(projectile.isRemoved())return;
        }
        if(c.prepared()!=null) {
            // The native mob form creates no casting circle, so native noPhysics preparation
            // can otherwise stay at the constructor's world origin until release.
            if (STONE_ID.equals(id) || singleLance(id) || RaphaelBodies.marked(projectile)) projectile.setPos(caster.getEyePosition());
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
    public static boolean liveStockFlight(Entity shot){return !marked(shot)||residentCaster(shot)!=null;}
    static void rejectOrphanedPreparation(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent event) {
        var projectile = event.getEntity();
        if (event.loadedFromDisk() && projectile instanceof Projectile && marked(projectile))
            event.setCanceled(true);
    }
    private static ManasSkillInstance launchedBladeSkill(Entity shot){var ref=BLADES.get(shot);return ref==null?null:ref.get();}
    public static boolean allow(Entity p,Entity target){if(!marked(p))return true;
        if(p.isRemoved() || p.getPersistentData().getBoolean(PENDING)||!RaphaelBodies.live(p,target))return false;
        Mob mob=caster(p);if(mob==null)return false;
        // Preserve native barrier collision. Do not turn a projectile into barrier bypass.
        if(!(target instanceof LivingEntity living))return target.getClass().getName().equals("io.github.manasmods.tensura.entity.magic.barrier.BarrierPart");
        var flight=FIELD_FLIGHTS.get(p);
        if (flight!=null) {
            var learned=flight.skill().get();
            if (!(living instanceof Mob foe) || flight.target().get()!=foe || learned==null
                    || !VerifiedLanes.fieldContact(mob,foe,learned)) return false;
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
            ||committedType(shot,J+"StoneShotProjectile",STONE_ID);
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
                || !(p.getOwner() instanceof Mob actor) || !Settings.enabled || !Settings.projectiles) return false;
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
