package dev.tensura.aci;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.ObjectSelectionHelper;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import java.util.*;
import java.lang.ref.WeakReference;
import java.util.function.BooleanSupplier;
/** Opt-in, release-driven native projectile spells. No projectile damage is synthesized here. */
public final class ProjectileSpells {
    private static final String P="io.github.manasmods.tensura.ability.magic.", J="io.github.manasmods.tensura.entity.projectile.magic.";
    private static final String MARK="tensura_aci_projectile_v1", CASTER=MARK+"_caster", TARGET=MARK+"_target", OWNER=MARK+"_owner", NS=MARK+"_ns", PATH=MARK+"_path", OBSERVED=MARK+"_observed", PENDING=MARK+"_pending";
    private record Spec(String projectile,double range,double priority,boolean prepared){
        Spec(String type,double range,double priority){this(type,range,priority,false);}
    }
    private static final Map<String,Spec> SPECS=Map.of(
        P+"aspectual.fire.FireMagic",new Spec(J+"FireBoltProjectile",16,62),
        P+"spiritual.fire.FireBoltMagic",new Spec(J+"FireBallProjectile",16,62),
        P+"spiritual.water.WaterCutterMagic",new Spec(J+"WaterBladeProjectile",18,64),
        P+"aspectual.water.WaterCutterMagic",new Spec(J+"WaterBladeProjectile",18,64),
        P+"spiritual.wind.WindBladeMagic",new Spec(J+"WindBladeProjectile",18,64),
        P+"aspectual.wind.WindCutterMagic",new Spec(J+"WindBladeProjectile",18,65),
        P+"aspectual.fire.FireLanceMagic",new Spec(J+"FireLanceProjectile",16,65,true),
        P+"aspectual.lightning.ThunderLanceMagic",new Spec(J+"ThunderLanceProjectile",16,66,true),
        P+"spiritual.wind.LightningLanceMagic",new Spec(J+"LightningLanceProjectile",16,65,true));
    private static final Map<Class<?>,AciApi.Adapter> CACHE=new HashMap<>();
    private record Context(Mob caster,LivingEntity target,ManasSkillInstance instance,int mode,Spec spec,Prepared prepared){}
    private static final ThreadLocal<Context> ACTIVE=new ThreadLocal<>();
    static AciApi.Adapter adapter(Class<?> type) {
        var spec = SPECS.get(type.getName());
        if (spec == null) return null;
        return CACHE.computeIfAbsent(type, ignored -> new StandardCast.Profile(
            AciApi.Role.DAMAGE, 0, spec.priority(), true, false,
            (caster, skill) -> spec.range(),
            (caster, skill, range) -> ObjectSelectionHelper.getTargetingEntity(caster, range, false, true),
            (caster, target, skill) -> Settings.projectiles && target != null && caster.distanceTo(target) > 2,
            target -> null));
    }
    static void release(Mob caster,LivingEntity target,ManasSkillInstance instance,int mode,Runnable original){
        Spec s=SPECS.get(instance.getSkill().getClass().getName());if(s==null||ACTIVE.get()!=null)return;
        ACTIVE.set(new Context(caster,target,instance,mode,s,null));try{original.run();}finally{ACTIVE.remove();}
    }
    static boolean prepares(ManasSkillInstance instance) {
        var spec = SPECS.get(instance.getSkill().getClass().getName());
        return spec != null && spec.prepared();
    }
    static final class Prepared {
        private final WeakReference<ManasSkillInstance> skill;
        private WeakReference<Entity> entity = new WeakReference<>(null);
        private boolean committed;
        Prepared(ManasSkillInstance instance) { skill = new WeakReference<>(instance); }
        void capture(Entity projectile) { entity = new WeakReference<>(projectile); }
        boolean present(Mob actor) {
            var p = entity.get();
            var i = skill.get();
            return p instanceof Projectile projectile && !p.isRemoved() && p.noPhysics
                && projectile.getOwner() == actor && i != null && i.getTag() != null
                && i.getTag().getInt("LanceID") == p.getId();
        }
        void confirmLaunch() {
            var p = entity.get();
            var i = skill.get();
            if (p != null && !p.isRemoved() && !p.noPhysics
                    && i != null && i.getTag() != null && i.getTag().getInt("LanceID") != p.getId()) {
                committed = true;
                p.getPersistentData().remove(PENDING);
            }
        }
        void cancel() {
            if (committed) return;
            var p = entity.get();
            if (p == null) return;
            p.discard();
            var i = skill.get();
            if (i != null && i.getTag() != null && i.getTag().getInt("LanceID") == p.getId()) {
                i.getTag().remove("LanceID");
                i.markDirty();
            }
            entity.clear();
        }
    }
    static boolean prepare(Mob caster, LivingEntity target, ManasSkillInstance instance, int mode,
                           Prepared prepared, BooleanSupplier nativePress) {
        if (ACTIVE.get() != null) return false;
        var spec = SPECS.get(instance.getSkill().getClass().getName());
        if (spec == null || !spec.prepared()) return false;
        var tag = instance.getTag();
        if (tag != null && tag.getInt("LanceID") != 0) {
            var existing = caster.level().getEntity(tag.getInt("LanceID"));
            if (existing != null && existing.getClass().getName().equals(spec.projectile())) return false;
        }
        ACTIVE.set(new Context(caster,target,instance,mode,spec,prepared));
        try { return nativePress.getAsBoolean() && prepared.present(caster); }
        finally { ACTIVE.remove(); }
    }
    public static void mark(Entity projectile,LivingEntity caster,ManasSkillInstance instance,int mode){
        Context c=ACTIVE.get();if(c==null||c.caster!=caster||c.instance!=instance||c.mode!=mode||!projectile.getClass().getName().equals(c.spec.projectile))return;
        var tag=projectile.getPersistentData();var id=instance.getSkillId();if(id==null)return;
        tag.putString(CASTER,caster.getUUID().toString());tag.putString(TARGET,c.target.getUUID().toString());tag.putString(OWNER,Objects.toString(Combat.owner(caster),""));tag.putString(NS,id.getNamespace());tag.putString(PATH,id.getPath());tag.putInt(MARK,1);
        if(c.prepared()!=null) {
            tag.putBoolean(PENDING,true);
            c.prepared().capture(projectile);
        }
    }
    public static boolean marked(Entity p){return p.level() instanceof ServerLevel&&p.getPersistentData().getInt(MARK)==1;}
    private static Mob caster(Entity p){if(!(p instanceof Projectile projectile)||!(projectile.getOwner() instanceof Mob mob)||!mob.isAlive()||mob.level()!=p.level())return null;var tag=p.getPersistentData();return tag.getString(CASTER).equals(mob.getUUID().toString())&&tag.getString(OWNER).equals(Objects.toString(Combat.owner(mob),""))?mob:null;}
    static void rejectOrphanedPreparation(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent event) {
        var projectile = event.getEntity();
        if (event.loadedFromDisk() && projectile instanceof Projectile && marked(projectile) && projectile.getPersistentData().getBoolean(PENDING))
            event.setCanceled(true);
    }
    public static boolean allow(Entity p,Entity target){if(!marked(p))return true;
        if(p.getPersistentData().getBoolean(PENDING))return false;
        Mob mob=caster(p);if(mob==null)return false;
        // Preserve native barrier collision. Do not turn a projectile into barrier bypass.
        if(!(target instanceof LivingEntity living))return target.getClass().getName().equals("io.github.manasmods.tensura.entity.magic.barrier.BarrierPart");
        return Policy.projectileAllowed(true,true,target.level()==p.level()&&target.isAlive()&&!target.isRemoved()&&!target.isSpectator()&&!living.hasInfiniteMaterials(),p.getPersistentData().getString(TARGET).equals(target.getUUID().toString()),Combat.friendly(mob,living));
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
