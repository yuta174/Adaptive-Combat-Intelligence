package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.ManasSkill;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.skill.Skill;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.damage.TensuraDamageTypes;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.entity.projectile.magic.StoneShotProjectile;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.EnergyHelper;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Original CreationKit press only. The providers own cooldowns, resource spend,
 * projectile construction, staggered launch, damage and progression. */
public enum ScopedCreationRocks implements AciApi.Adapter {
    RUSH(2,1200,6,25,2.2F), JET(3,1800,5,70,3.5F);
    public static final String COMMON="com.github.hvnbael.trnightmare.ability.skill.";
    public static final String BASE=COMMON+"unique.CreationSkill",ULT=COMMON+"ultimate.GideonSkill";
    public static final String KIT=COMMON+"unique.creation.CreationKit";
    public interface Woven {}
    private static final ResourceLocation CREATION=ResourceLocation.parse("trnightmare:creation");
    private static final ResourceLocation GIDEON=ResourceLocation.parse("trnightmare:gideon");
    private static final String MARK="tensura_aci_creation_rock";
    private final int input,bill,seconds;
    private final float power,speed;
    ScopedCreationRocks(int input,int bill,int seconds,float power,float speed){
        this.input=input;this.bill=bill;this.seconds=seconds;this.power=power;this.speed=speed;
    }
    private static boolean evolved(ManasSkillInstance i){return GIDEON.equals(i.getSkillId());}
    private double cost(ManasSkillInstance i){return bill*(evolved(i)?10D:1D);}
    private int count(ManasSkillInstance i){return this==JET?1:evolved(i)?14:8;}
    private int cooldown(ManasSkillInstance i){return (int)Math.round(seconds*(evolved(i)?.75D:1D));}
    private static final class Rules {
        static boolean pinned(ManasSkillInstance i){
            var c=com.github.hvnbael.trnightmare.config.ability.skill.CreationConfig.get();
            if(c==null||c.rushRock==null||c.jetHammer==null)return false;
            var r=c.rushRock;var j=c.jetHammer;
            if(r.rocks!=8||r.cost!=RUSH.bill||r.damage!=RUSH.power||r.hoverTicks!=12||r.speed!=2.2D||
                r.cooldownSeconds!=RUSH.seconds||j.cost!=JET.bill||j.cooldownSeconds!=JET.seconds||
                j.damage!=JET.power||j.speed!=3.5D||j.size!=2.5D||j.knockback!=2.5D)return false;
            if(!evolved(i))return true;
            var u=com.github.hvnbael.trnightmare.ability.skill.ultimate.GideonSkill.cfg();
            return u!=null&&u.creationPower==3D&&u.creationArea==1.5D&&u.creationCost==10D&&
                u.creationCooldown==.75D&&u.creationExtraRocks==6;
        }
    }
    static boolean matches(ManasSkillInstance i){
        if(!Settings.enabled||!Settings.verifiedDefaults||Settings.legacyNativeAdapters||!Settings.nightmaresMagic||
            !Settings.scopedCreationRocks||i==null||!(i.getSkill() instanceof Woven))return false;
        String type=i.getSkill().getClass().getName();
        return (evolved(i)?ULT.equals(type)&&i.getModes()==6:CREATION.equals(i.getSkillId())&&BASE.equals(type)&&i.getModes()==4)
            &&VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()&&OfflinePackProjectileProfile.matches()&&Rules.pinned(i);
    }
    private static boolean pair(Mob a,Mob t,ManasSkillInstance i){
        if(!matches(i)||t==null||t.getClass()!=Zombie.class||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()
            ||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t||!ScopedNightmareSlotReactions.ordinary(a,t)
            ||(a.getClass()!=GoblinEntity.class&&!VerifiedLanes.fieldInput(a,t,i))
            ||Combat.operatorDisabled(a)||!Combat.ordinaryMovementMob(a)||!Combat.eligibleBaseDelayedAttack(a,t)
            ||StockCastOwnership.blocksAci(t)||SpellcraftPriority.blocks(a)||a.isInvulnerable()||t.isInvulnerable()
            ||a.isBaby()||t.isBaby()||a.isSleeping()||a.isPassenger()||a.isVehicle()||t.isPassenger()||t.isVehicle()
            ||a.isUsingItem()||a.isShiftKeyDown()||a.hasInfiniteMaterials()||a.isInLiquid()||t.isInLiquid()
            ||!t.isPickable()||!a.hasLineOfSight(t)||a.distanceToSqr(t)>400D||a.distanceToSqr(t)<16D
            ||w.players().stream().anyMatch(p->p.distanceToSqr(a)<=4096||p.distanceToSqr(t)<=4096)
            ||i.isTemporarySkill()||i.isSubInstance()||i.getParentSkill()!=null||i.isToggled()||i.shouldRemove()
            ||!Double.isFinite(i.getMastery())||i.getMastery()<0||i.isMastered(a)||!i.canInteractSkill(a)
            ||!(i.getSkill() instanceof Skill s)||!s.canLearnSkill(i,a))return false;
        var warp=a.getAttribute(TensuraAttributes.WARP_SHOT);
        if(warp!=null&&warp.getValue()!=0D)return false;
        var b=SkillAPI.getSkillsFrom(a);
        return b!=null&&b==i.getOwningStorage()&&b.getOwner()==a&&b.getSkill(i.getSkillId()).orElse(null)==i
            &&(evolved(i)||b.getSkill(GIDEON).isEmpty());
    }
    private static boolean clear(ServerLevel w,AABB box,Mob a,Mob t){
        return w.getWorldBorder().isWithinBounds(box)&&w.hasChunksAt(BlockPos.containing(box.minX,box.minY,box.minZ),
            BlockPos.containing(box.maxX,box.maxY,box.maxZ))&&w.getEntitiesOfClass(LivingEntity.class,box,
                e->e!=a&&e!=t&&e.isAlive()).isEmpty();
    }
    private boolean start(Mob a,LivingEntity target,ManasSkillInstance i){
        if(!(target instanceof Mob t)||!pair(a,t,i)||!a.onGround()||i.onCoolDown(input)||!i.canActivateSkill(a,input)
            ||!SkillAPI.getSkillsFrom(a).getHeldSkills().isEmpty())return false;
        double d=a.distanceToSqr(t);
        if(d<36D||d>289D||(this==RUSH)!=(d>121D))return false;
        var e=TensuraStorages.getExistenceFrom(a);double max=EnergyHelper.getMaxMagicule(a);
        var s=(Skill)i.getSkill();
        return s.getMagiculeCost(a,i,input)==cost(i)&&s.getAuraCost(a,i,input)==0&&e!=null&&max>0&&Double.isFinite(max)
            &&Double.isFinite(e.getMagicule())&&Double.isFinite(e.getAura())&&e.getMagicule()>=cost(i)+Math.max(1D,max*.1D)
            &&clear((ServerLevel)a.level(),a.getBoundingBox().minmax(t.getBoundingBox()).inflate(4D),a,t);
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        return a.getTarget() instanceof Mob t&&((a.distanceToSqr(t)>121D?RUSH:JET).start(a,t,i));
    }
    public int mode(){return input;}
    public boolean pressed(){return true;}
    public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    public double priority(){return 78D;}
    public double range(Mob a,ManasSkillInstance i){return this==JET?11D:17D;}
    public int castTicks(Mob a,ManasSkillInstance i){return 0;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return t==a.getTarget()&&start(a,t,i);}
    boolean aim(Mob a,LivingEntity t,ManasSkillInstance i){
        if(!eligible(a,t,i))return false;
        a.lookAt(Anchor.EYES,t.getBoundingBox().getCenter());a.setYHeadRot(a.getYRot());
        return facing(a,t);
    }
    private static boolean facing(Mob a,LivingEntity t){
        return a.getLookAngle().dot(t.getBoundingBox().getCenter().subtract(a.getEyePosition()).normalize())>.97D;
    }
    private static final class Declined extends RuntimeException { Declined(){super(null,null,false,false);} }
    private static final class Frame {
        final ScopedCreationRocks route; final Mob a,t;final ManasSkillInstance i;final int slot;
        final ServerLevel w; final long now; final List<StoneShotProjectile> shots=new ArrayList<>();
        boolean selected,entered,attempted,paid,done,revoked;
        Frame(ScopedCreationRocks r,Mob a,Mob t,ManasSkillInstance i,int slot){
            route=r;this.a=a;this.t=t;this.i=i;this.slot=slot;w=(ServerLevel)a.level();now=w.getGameTime();
        }
        boolean bound(){
            var bar=TensuraStorages.getAbilityFrom(a);
            return !revoked&&w==a.level()&&w.getGameTime()==now&&pair(a,t,i)&&bar!=null&&bar.isAbilityInActivePreset(slot,i.getSkill(),route.input)&&facing(a,t);
        }
    }
    private static final ThreadLocal<Frame> ACTIVE=new ThreadLocal<>();
    private static final class Flight{
        final WeakReference<Mob> caster,foe; final WeakReference<ManasSkillInstance> learned;
        final long expires;final ScopedCreationRocks route;
        boolean committed,contact,spent;
        Flight(Frame f){
            caster=new WeakReference<>(f.a);foe=new WeakReference<>(f.t);learned=new WeakReference<>(f.i);
            route=f.route;expires=f.now+(route==RUSH?52:10);
        }
    }
    private static final Map<Entity,Flight> SHOTS=new WeakHashMap<>();
    boolean press(Mob a,LivingEntity enemy,ManasSkillInstance i,int slot,BooleanSupplier nativeInput){
        if(ACTIVE.get()!=null||!(enemy instanceof Mob t)||!aim(a,t,i))return false;
        var f=new Frame(this,a,t,i,slot); ACTIVE.set(f);
        try{
            if(!nativeInput.getAsBoolean()||!f.entered||!f.paid||!f.bound()||f.shots.size()!=count(i)
                ||i.getCoolDown(input)!=cooldown(i)||!SkillAPI.getSkillsFrom(a).getHeldSkills().isEmpty())return false;
            for(var p:f.shots)if(p.isRemoved()||!SHOTS.containsKey(p)||p.getOwner()!=a||f.w.getEntity(p.getUUID())!=p)return false;
            for(var p:f.shots)SHOTS.get(p).committed=true;
            return f.done=true;
        }catch(Declined refused){return false;}
        finally{
            ACTIVE.remove();
            if(!f.done)for(var p:f.shots){SHOTS.remove(p);p.discard();}
        }
    }
    public static boolean noHold(LivingEntity actor,ManasSkill k,int mode){
        var f=ACTIVE.get();return f!=null&&f.a==actor&&f.i.getSkill()==k&&f.route.input==mode;
    }
    public static Object selection(LivingEntity actor,ManasSkillInstance original,Object selected){
        var f=ACTIVE.get();if(f==null||f.a!=actor)return selected;
        if(f.selected||original!=f.i||selected!=original||!f.bound())throw new Declined();
        f.selected=true;return selected;
    }
    public static void enter(Object provider,ManasSkillInstance i,LivingEntity a,int key,int mode){
        var f=ACTIVE.get();if(f==null||a!=f.a)return;
        if(!f.selected||f.entered||f.i!=i||provider!=i.getSkill()||mode!=f.route.input||key!=f.slot||!f.bound()
            ||!f.route.start(f.a,f.t,i))throw new Declined();
        f.entered=true;
    }
    public static boolean pay(LivingEntity a,double ap,double mp,ManasSkillInstance i,BooleanSupplier stock){
        var f=ACTIVE.get();if(f==null||f.a!=a)return stock.getAsBoolean();
        if(f.attempted||!f.entered||i!=f.i||mp!=f.route.cost(i)||ap!=0D||!f.bound()||!f.route.start(f.a,f.t,i))throw new Declined();
        f.attempted=true;var ep=TensuraStorages.getExistenceFrom(a);
        double before=ep.getMagicule(),aura=ep.getAura();
        if(stock.getAsBoolean())return true;
        f.paid=ep==TensuraStorages.getExistenceFrom(a)&&ep.getMagicule()==before-mp&&ep.getAura()==aura;
        return !f.paid;
    }
    private boolean payload(StoneShotProjectile p,ManasSkillInstance i){
        var copy=p.getSkill();
        return copy!=null&&copy.getSkill()==i.getSkill()&&p.getMode()==input&&p.getDamage()==power*(evolved(i)?3F:1F)
            &&p.getSpeed()==speed&&p.getMpCost()==cost(i)&&p.getApCost()==0&&p.isNoGravity()&&p.getHitRadius()<=0;
    }
    public static boolean insert(ServerLevel w,Entity e,ManasSkillInstance i,LivingEntity a,BooleanSupplier stock){
        var f=ACTIVE.get();if(f==null||a!=f.a)return stock.getAsBoolean();
        if(!f.entered||!f.paid||i!=f.i||f.w!=w||!f.bound()||f.shots.size()>=f.route.count(i)
            ||!(e instanceof StoneShotProjectile p)||p.getClass()!=StoneShotProjectile.class||p.getOwner()!=a||p.level()!=w
            ||SHOTS.containsKey(p)||!f.route.payload(p,i)||p.getDelayTick()!=(f.route==JET?0:12+2*f.shots.size()))throw new Declined();
        p.getPersistentData().putBoolean(MARK,true);f.shots.add(p);SHOTS.put(p,new Flight(f));
        if(!stock.getAsBoolean()||p.isRemoved()||!f.bound())throw new Declined();
        return true;
    }
    public static boolean marked(Entity p){
        return p instanceof StoneShotProjectile&&p.level() instanceof ServerLevel&&p.getPersistentData().getBoolean(MARK);
    }
    public static boolean allow(Entity e,Entity target){
        if(!marked(e))return true;
        var f=SHOTS.get(e);
        if(f==null||!f.committed||e.isRemoved()||e.level().getGameTime()>=f.expires)return false;
        var a=f.caster.get();var t=f.foe.get();var i=f.learned.get();
        if(a==null||t==null||i==null||e.level()!=a.level()||target!=null&&target!=t||!pair(a,t,i))return false;
        var p=(StoneShotProjectile)e;
        if(p.getOwner()!=a||!f.route.payload(p,i)||p.distanceToSqr(a)>625||p.getDelayTick()>0&&!facing(a,t))return false;
        Vec3 v=p.getDeltaMovement();
        return Double.isFinite(v.lengthSqr())&&v.lengthSqr()<=16D&&clear((ServerLevel)a.level(),p.getBoundingBox().expandTowards(v).inflate(.6D),a,t);
    }
    public static void contact(Entity p,Entity t,Runnable stock){
        var f=SHOTS.get(p);
        if(f==null||f.contact||f.spent||!allow(p,t)){p.discard();return;}
        f.contact=true;
        try{stock.run();}finally{f.contact=false;SHOTS.remove(p);p.discard();}
    }
    public static boolean damage(Entity p,Entity t,DamageSource d,float amount){
        if(!marked(p))return true;
        var f=SHOTS.get(p);
        var learned=f==null?null:f.learned.get();
        if(learned==null||!f.contact||f.spent||!allow(p,t)||!(d instanceof TensuraDamageSource td)||
            td.tensura$getAbilityInstance()==null||td.tensura$getAbilityInstance().getSkill()!=learned.getSkill()||
            td.tensura$getAbilityMode()!=f.route.input||d.getDirectEntity()!=p||d.getEntity()!=f.caster.get()||
            !d.is(TensuraDamageTypes.EARTH_ELEMENTAL)||!Float.isFinite(amount)||amount<=0F)return false;
        f.spent=true;
        return true;
    }
    static void retarget(net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent e){
        if(e.isCanceled()||!(e.getEntity().level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        var who=e.getEntity();var next=e.getNewAboutToBeSetTarget();
        var cast=ACTIVE.get();
        if(cast!=null&&((who==cast.a&&next!=cast.t)||(who==cast.t&&next!=cast.a)))cast.revoked=true;
        for(var f:SHOTS.values())if((who==f.caster.get()&&next!=f.foe.get())||(who==f.foe.get()&&next!=f.caster.get()))f.committed=false;
    }
}

