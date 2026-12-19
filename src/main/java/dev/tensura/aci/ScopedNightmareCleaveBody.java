package dev.tensura.aci;

import com.github.hvnbael.trnightmare.config.ability.battlewill.NightmareBattlewillConfig;
import com.github.hvnbael.trnightmare.entity.beam.CleaveSlashEntity;
import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.TensuraSkill;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.EnergyHelper;
import java.lang.ref.WeakReference;
import java.util.List;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Exact native paid advance of a short-lived CleaveSlashEntity; no arbitrary projectile or held-arts activation. */
public enum ScopedNightmareCleaveBody implements AciApi.Adapter {
    INPUT;
    public static final String SKILL="com.github.hvnbael.trnightmare.ability.battlewill.CleavingSlashSkill";
    public static final String BODY="com.github.hvnbael.trnightmare.entity.beam.CleaveSlashEntity";
    private static final ResourceLocation ID=ResourceLocation.parse("trnightmare:cleaving_slash");
    private static final double COST=32000D;
    private static final float WIDTH=5F,SPEED=1.6F;
    private static final double HEIGHT=2D,RANGE=32D,REACH=24D;
    private static final int LIFE=Math.max(1,(int)Math.ceil(RANGE/Math.max(.05D,SPEED)))+5;
    public interface Hook{}
    public interface Carrier {
        LivingEntity aci$bladeOwner();
        Supplier<DamageSource> aci$nativeDamage();
        float aci$bladeDamage();
        double aci$bladeHeight();
        int aci$bladeLife();
        float aci$bladeSpeed();
        float aci$bladeWidth();
        Vec3 aci$bladeFacing();
        Lease aci$lease();
        void aci$lease(Lease f);
    }
    private static final class Exact{static final boolean MATCH=OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11);}
    private record Ray(Vec3 start,Vec3 unit,AABB volume){}
    private static final ThreadLocal<Lease> PRESS=new ThreadLocal<>();
    private static final WeakHashMap<Mob,WeakReference<Lease>> BODIES=new WeakHashMap<>();
    public static final class Lease {
        final Mob actor,foe;final ManasSkillInstance instance;final ServerLevel world;
        final int key;final long birth;final Ray ray;final float damage;
        final boolean finisher;
        float width(){return finisher?4F:WIDTH;}
        float speed(){return finisher?1.5F:SPEED;}
        double range(){return finisher?12D:RANGE;}
        int duration(){return finisher?13:LIFE;}
        boolean official(){return finisher?ScopedThousandCuts.bodyLive(actor,foe,instance):live(actor,foe,instance);}
        Entity entity;boolean entered,attempted,billing,paid,firing,inserted,armed,revoked,hit,writing;
        Lease(Mob a,Mob foe,ManasSkillInstance i,int slot,Ray ray,boolean finisher){
            this.actor=a;this.foe=foe;this.instance=i;this.world=(ServerLevel)a.level();this.key=slot;this.birth=world.getGameTime();this.ray=ray;
            this.finisher=finisher;
            var attack=a.getAttributeValue(Attributes.ATTACK_DAMAGE);this.damage=(float)(finisher?70D+attack:attack*3D);
        }
        boolean input(){
            var slots=TensuraStorages.getAbilityFrom(actor);
            return !revoked&&official()&&(finisher?ScopedThousandCuts.finisherReady(actor,instance,key,false):Combat.authorizesDirectPress(actor,foe,instance,0))
                &&slots!=null&&slots.isAbilityInActivePreset(key,instance.getSkill(),0);
        }
        boolean owns(Entity e){
            return armed&&!revoked&&e!=null&&e==entity&&e.level()==world&&!e.isRemoved()&&world.getEntity(e.getUUID())==e
                &&world.getGameTime()>=birth&&world.getGameTime()-birth<=duration()&&official()&&loaded(world,ray.volume);
        }
    }
    private static final class Declined extends RuntimeException{Declined(){super(null,null,false,false);}}
    static boolean matches(ManasSkillInstance i){
        return Settings.enabled&&Settings.verifiedDefaults&&Settings.nightmaresMagic&&Settings.nightmareCleaveBody
            &&!Settings.legacyNativeAdapters&&Exact.MATCH&&StockCastOwnership.pinnedPair()&&i!=null&&i.getModes()==1
            &&ID.equals(i.getSkillId())&&i.getSkill() instanceof Hook&&SKILL.equals(i.getSkill().getClass().getName());
    }
    private static boolean config(Mob a,ManasSkillInstance i){
        var root=ConfigRegistry.getConfig(NightmareBattlewillConfig.class);if(root==null)return false;
        var c=root.CleavingSlash;
        return c!=null&&c.auraCost==COST&&c.learningAuraCost==10000D&&c.damageMultiplier==3D&&c.width==WIDTH
            &&c.height==HEIGHT&&c.speed==1.6D&&c.range==RANGE&&c.cooldownSeconds==6&&i.getSkill() instanceof TensuraSkill nativeSkill
            &&nativeSkill.getAuraCost(a,i,0)==COST&&nativeSkill.getMagiculeCost(a,i,0)==0D;
    }
    private static boolean live(Mob a,Mob t,ManasSkillInstance i){
        if(!matches(i)||a.getClass()!=GoblinEntity.class||t.getClass()!=Zombie.class||!(a.level() instanceof ServerLevel w)
            ||!w.getServer().isSameThread()||t.level()!=w||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t
            ||a.getTarget()!=t||t.getTarget()!=a||!a.isAlive()||!t.isAlive()||a.isBaby()||t.isBaby()||a.isNoAi()||t.isNoAi()
            ||t.isInvulnerable()||!t.isPickable()||!a.hasLineOfSight(t)||a.distanceToSqr(t)>REACH*REACH
            ||!Combat.eligibleBaseDelayedAttack(a,t)||!Combat.ordinaryMovementMob(a)||StockCastOwnership.blocksAci(a)
            ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)||!NativeOwnership.singleOwnerLane(a,t,null)
            ||SerpentLance.summoned(a)||SerpentLance.summoned(t)||NativeOrigins.changing(a)||NativeOrigins.changing(t)||DragonForceModes.carrying(a)
            ||w.getNearestPlayer(a,64)!=null||w.getNearestPlayer(t,64)!=null||!DragonDashes.floorPose(a)||!DragonDashes.floorPose(t)
            ||!a.getMainHandItem().is(Items.IRON_SWORD)||!a.getOffhandItem().isEmpty()||a.isUsingItem()||a.isSleeping()
            ||i.isTemporarySkill()||i.isSubInstance()||i.shouldRemove()||i.isToggled()||i.getMastery()<0||i.isMastered(a)
            ||!i.canInteractSkill(a)||!config(a,i))return false;
        var s=SkillAPI.getSkillsFrom(a);var attack=a.getAttributeValue(Attributes.ATTACK_DAMAGE);
        return s!=null&&s.getSkill(ID).orElse(null)==i&&Double.isFinite(attack)&&attack>0&&attack<=96;
    }
    private static boolean budget(Mob a,ManasSkillInstance i){
        var ep=TensuraStorages.getExistenceFrom(a);double cap=EnergyHelper.getMaxAura(a);
        return ep!=null&&Double.isFinite(ep.getAura())&&Double.isFinite(ep.getMagicule())&&Double.isFinite(cap)&&cap>0
            &&ep.getAura()>=COST+Math.max(1D,cap*.10)&&!i.onCoolDown(0)&&i.canActivateSkill(a,0);
    }
    private static boolean loaded(ServerLevel w,AABB bounds){
        return w.getWorldBorder().isWithinBounds(bounds)&&w.hasChunksAt(BlockPos.containing(bounds.minX,bounds.minY,bounds.minZ),
            BlockPos.containing(bounds.maxX,bounds.maxY,bounds.maxZ));
    }
    private static Ray layout(Mob a,boolean finisher){
        var unit=a.getLookAngle().normalize();var start=a.getEyePosition().add(unit).add(0,-.4,0);
        return new Ray(start,unit,new AABB(start,start.add(unit.scale(finisher?1.5D*13D:SPEED*LIFE))).inflate(4D,2D,4D));
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        return a.getTarget() instanceof Mob foe&&a.distanceToSqr(foe)>=9D&&live(a,foe,i)&&budget(a,i);
    }
    private static boolean occupied(ServerLevel w,Mob a,Entity itself){
        for(var e:w.getAllEntities())
            if(e!=itself&&e.getClass()==CleaveSlashEntity.class&&e.isAlive()&&e instanceof Carrier c&&c.aci$bladeOwner()==a)return true;
        return false;
    }
    private static boolean geometry(ServerLevel w,Mob t,Ray r){
        if(!loaded(w,r.volume)||r.unit.lengthSqr()<.99D)return false;
        var center=t.getBoundingBox().getCenter().subtract(r.start);
        var travel=center.dot(r.unit);
        return travel>0D&&travel<=REACH&&center.subtract(r.unit.scale(travel)).lengthSqr()<=4D;
    }
    static boolean aim(Mob a,LivingEntity t,ManasSkillInstance i){
        if(a.getTarget()!=t||!(t instanceof Mob foe)||!candidate(a,i))return false;
        a.lookAt(Anchor.EYES,t.getBoundingBox().getCenter());a.setYHeadRot(a.getYRot());
        return geometry((ServerLevel)a.level(),foe,layout(a,false));
    }
    public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    public int mode(){return 0;}
    public boolean pressed(){return true;}
    public int castTicks(Mob a,ManasSkillInstance i){return 0;}
    public double priority(){return 73;}
    public double range(Mob a,ManasSkillInstance i){return REACH;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return t==a.getTarget()&&candidate(a,i);}
    static boolean press(Mob a,LivingEntity t,ManasSkillInstance i,int key,BooleanSupplier original){
        if(PRESS.get()!=null||!(t instanceof Mob foe)||!aim(a,t,i))return false;
        var f=new Lease(a,foe,i,key,layout(a,false),false);if(occupied(f.world,a,null))return false;
        PRESS.set(f);
        try{
            boolean called=original.getAsBoolean();
            if(!called||!f.paid||!f.inserted||f.entity==null||f.revoked||!f.input()||i.getCoolDown(0)!=6
                ||f.world.getEntity(f.entity.getUUID())!=f.entity)return false;
            f.armed=true;BODIES.put(a,new WeakReference<>(f));return true;
        }catch(Declined rejected){return false;}
        finally{if(!f.armed&&f.entity!=null)f.entity.discard();PRESS.remove();}
    }
    static boolean finisherCanCommit(Mob a,ManasSkillInstance i,int key){
        var f=current(a);return f!=null&&f.finisher&&f.key==key&&f.instance==i&&!f.firing&&!f.inserted&&f.input()
            &&geometry(f.world,f.foe,f.ray)&&!occupied(f.world,a,null);
    }
    static boolean finisher(Mob a,Mob foe,ManasSkillInstance i,int key,Runnable original){
        if(PRESS.get()!=null)return false;
        var f=new Lease(a,foe,i,key,layout(a,true),true);
        if(!f.input()||!geometry(f.world,foe,f.ray)||occupied(f.world,a,null))return false;
        PRESS.set(f);
        try{
            original.run();
            if(!f.paid||!f.inserted||f.entity==null||f.revoked||!f.input()||i.getCoolDown(0)!=12
                ||f.world.getEntity(f.entity.getUUID())!=f.entity)return false;
            f.armed=true;BODIES.put(a,new WeakReference<>(f));return true;
        }catch(Declined rejected){return false;}
        finally{if(!f.armed&&f.entity!=null)f.entity.discard();PRESS.remove();}
    }
    static Lease current(LivingEntity a){var f=PRESS.get();return f!=null&&f.actor==a?f:null;}
    public static boolean enter(LivingEntity a,ManasSkillInstance i,int key,int mode){
        var f=current(a);if(f==null)return true;
        return !f.entered&&f.instance==i&&f.key==key&&mode==0&&f.input()&&(f.entered=true);
    }
    public static boolean pay(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier original){
        var f=current(a);if(f==null)return original.getAsBoolean();
        if(!f.entered||f.billing||f.attempted||i!=f.instance||mode!=0||!f.input()||!budget(f.actor,i)
            ||!geometry(f.world,f.foe,f.ray)||occupied(f.world,f.actor,null))return true;
        var ep=TensuraStorages.getExistenceFrom(a);double aura=ep.getAura(),mp=ep.getMagicule();
        f.attempted=true;f.billing=true;
        try{
            if(original.getAsBoolean())return true;
            f.paid=TensuraStorages.getExistenceFrom(a)==ep&&Math.abs(aura-ep.getAura()-COST)<1e-5&&mp==ep.getMagicule();
            return !f.paid||!f.input();
        }finally{f.billing=false;}
    }
    public static CleaveSlashEntity fire(Level w,LivingEntity a,Vec3 start,Vec3 dir,float wide,double height,float speed,double range,float damage,
                                        Supplier<DamageSource> src,Supplier<CleaveSlashEntity> original){
        var f=current(a);if(f==null)return original.get();
        if(f.finisher)f.paid=ScopedThousandCuts.finisherReady(f.actor,f.instance,f.key,true);
        if(f.firing||f.inserted||!f.paid||!f.input()||w!=f.world||!f.ray.start.equals(start)||!f.ray.unit.equals(dir)
            ||wide!=f.width()||height!=HEIGHT||speed!=f.speed()||range!=f.range()||damage!=f.damage||src==null
            ||!geometry(f.world,f.foe,f.ray)||occupied(f.world,f.actor,null))throw new Declined();
        f.firing=true;
        try{
            var body=original.get();if(!f.inserted||body!=f.entity)throw new Declined();
            return body;
        }finally{f.firing=false;}
    }
    public static boolean insert(Level w,Entity e,LivingEntity a,BooleanSupplier nativeInsert){
        var f=current(a);if(f==null)return nativeInsert.getAsBoolean();
        if(w!=f.world||e.getClass()!=CleaveSlashEntity.class||!(e instanceof Carrier c)||c.aci$lease()!=null||!f.firing
            ||f.entity!=null||!f.paid||!f.input()||!e.position().equals(f.ray.start)||c.aci$bladeOwner()!=a
            ||c.aci$nativeDamage()==null||c.aci$bladeDamage()!=f.damage||c.aci$bladeHeight()!=HEIGHT||c.aci$bladeLife()!=f.duration()
            ||c.aci$bladeSpeed()!=f.speed()||c.aci$bladeWidth()!=f.width()||c.aci$bladeFacing().distanceToSqr(f.ray.unit)>1e-10
            ||occupied(f.world,f.actor,e))throw new Declined();
        c.aci$lease(f);f.entity=e;
        if(!nativeInsert.getAsBoolean()||f.world.getEntity(e.getUUID())!=e||!f.input())throw new Declined();
        f.inserted=true;return true;
    }
    public static boolean tick(Entity e,Lease f){
        if(f==null)return true;
        if(f.owns(e))return true;
        f.revoked=true;e.discard();return false;
    }
    public static <T extends LivingEntity> List<T> targets(Entity e,Lease f,ServerLevel w,AABB b,Class<T> type,Predicate<? super T> predicate,
                                                            java.util.function.Function<Predicate<? super T>,List<T>> nativeQuery){
        if(f==null)return nativeQuery.apply(predicate);
        if(!f.owns(e)||f.hit||w!=f.world||!loaded(w,b)||!type.isInstance(f.foe))return List.of();
        return nativeQuery.apply(t->t==f.foe&&predicate.test(t));
    }
    public static void frames(Entity e,Lease f,LivingEntity t,int value,Runnable nativeFrames){
        if(f==null){nativeFrames.run();return;}
        if(t!=f.foe||value!=0||f.hit||f.writing||!f.owns(e))return;
        f.writing=true;nativeFrames.run();
    }
    public static boolean hit(Entity e,Lease f,LivingEntity t,DamageSource source,float amount,BooleanSupplier original){
        if(f==null)return original.getAsBoolean();
        if(t!=f.foe||f.hit||!f.writing||!f.owns(e)||source==null||source.getEntity()!=f.actor
            ||!(f.finisher?source.is(io.github.manasmods.tensura.damage.TensuraDamageTypes.AURA_SLASH):source.is(DamageTypes.MOB_ATTACK))
            ||!(source instanceof TensuraDamageSource ds)
            ||ds.tensura$getAbilityInstance()!=f.instance||ds.tensura$getAbilityMode()!=0||amount!=f.damage)return false;
        f.hit=true;return original.getAsBoolean();
    }
    private static void invalidate(Entity who,Predicate<Lease> check){
        var p=PRESS.get();if(p!=null&&check.test(p))p.revoked=true;
        for(var ref:BODIES.values()){var f=ref.get();if(f!=null&&f.world==who.level()&&check.test(f))f.revoked=true;}
    }
    static void target(net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent e){
        var a=e.getEntity();var next=e.getNewAboutToBeSetTarget();
        if(!e.isCanceled()&&a.level() instanceof ServerLevel w&&w.getServer().isSameThread())
            invalidate(a,f->a==f.actor&&next!=f.foe||a==f.foe&&next!=f.actor);
    }
    static void leave(net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent e){
        var a=e.getEntity();if(e.getLevel() instanceof ServerLevel w&&w.getServer().isSameThread())
            invalidate(a,f->a==f.actor||a==f.foe||a==f.entity);
    }
}
