package dev.tensura.aci;

import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.ability.TensuraSkill;
import io.github.manasmods.tensura.ability.magic.Magic;
import io.github.manasmods.tensura.config.ability.BattlewillConfig;
import io.github.manasmods.tensura.config.ability.magic.AspectualMagicConfig;
import io.github.manasmods.tensura.entity.magic.shield.MagicShieldEntity;
import io.github.manasmods.tensura.entity.magic.shield.ShieldEntity;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.registry.entity.MiscEntityTypes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.EnergyHelper;
import java.util.*;
import java.util.function.BooleanSupplier;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;

/** Native ShieldEntity family, one paid deploy and authority confined to the original hostile mob. */
public enum ScopedNativeShields implements AciApi.Adapter {
    MAGIC("magic_wall","io.github.manasmods.tensura.ability.magic.aspectual.barrier.MagicWallMagic",120,200,400,0),
    AURA("aura_shield","io.github.manasmods.tensura.ability.battlewill.utility.AuraShieldArt",0,40,0,1000);
    public static final String WALL="io.github.manasmods.tensura.ability.magic.aspectual.barrier.MagicWallMagic";
    public static final String ART="io.github.manasmods.tensura.ability.battlewill.utility.AuraShieldArt";
    private static final String MARK="tensura_aci_native_shield";
    private static final String NATIVE_TAG="ShieldEntity";
    public interface Hook {}
    public interface Body {
        Cast aci$shield();
        boolean aci$shield(Cast value);
    }
    private final ResourceLocation id;
    private final String name;
    private final int cast,life,mp,ap;
    ScopedNativeShields(String id,String name,int cast,int life,int mp,int ap){
        this.id=ResourceLocation.parse("tensura:"+id);this.name=name;this.cast=cast;this.life=life;this.mp=mp;this.ap=ap;
    }
    private static final class Profile {
        static final boolean MATCH=OfflinePackProjectileProfile.matches();
    }
    public static final class Cast {
        final ScopedNativeShields lane;final Mob a,t;final ManasSkillInstance i;final ServerLevel world;
        final long start;final Vec3 origin;final int slot;final float hp;
        boolean entered,tried,paid,armed,revoked;
        ShieldEntity body;
        net.minecraft.nbt.CompoundTag projection;
        Cast(ScopedNativeShields r,Mob a,Mob t,ManasSkillInstance i,int key){
            lane=r;this.a=a;this.t=t;this.i=i;slot=key;world=(ServerLevel)a.level();start=world.getGameTime();
            hp=a.getHealth();origin=expected(r,a);
        }
    }
    private static final class Declined extends RuntimeException{Declined(){super(null,null,false,false);}}
    private static final ThreadLocal<Cast> ACTIVE=new ThreadLocal<>();
    private static final Map<Mob,Cast> BODIES=new WeakHashMap<>();
    private static final Map<Mob,Long> NEXT=new WeakHashMap<>();

    static ScopedNativeShields adapter(ManasSkillInstance i){
        if(i==null||i.getModes()!=1||!Settings.enabled||!Settings.verifiedDefaults||!Settings.coreNativeShields
            ||Settings.legacyNativeAdapters||!Profile.MATCH||!VerifiedLanes.pinnedCore()||!StockCastOwnership.pinnedPair()
            ||!(i.getSkill() instanceof Hook))return null;
        for(var r:values())if(r.id.equals(i.getSkillId())&&i.getSkill().getClass().getName().equals(r.name))return r;
        return null;
    }
    private boolean config(Mob a,ManasSkillInstance i){
        if(!(i.getSkill() instanceof TensuraSkill nativeSkill)||nativeSkill.getMagiculeCost(a,i,0)!=mp
            ||nativeSkill.getAuraCost(a,i,0)!=ap)return false;
        if(this==AURA){
            var x=ConfigRegistry.getConfig(BattlewillConfig.class).AuraShield;
            return x!=null&&x.auraCost==ap&&x.health==100&&x.size==3F&&x.cooldown==5&&x.cooldownMastered==3;
        }
        var x=ConfigRegistry.getConfig(AspectualMagicConfig.class).MagicWall;
        return x!=null&&x.magiculeCost==mp&&x.castTime==cast&&x.castTimeMastered==100
            &&x.distance==4D&&x.width==4&&x.wallDuration==life&&x.wallDurationMastered==500
            &&x.speedMultiplier==.5F&&x.magicProjectileReduction==30F&&x.magicProjectileReductionMastered==50F
            &&nativeSkill instanceof Magic magic&&magic.getCastingTime(i,a)==cast;
    }
    private static boolean common(ScopedNativeShields r,Mob a,Mob t,ManasSkillInstance i){
        if(adapter(i)!=r||r==null||a.getClass()!=GoblinEntity.class||t.getClass()!=Zombie.class
            ||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()||t.level()!=w
            ||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t||!a.isAlive()||!t.isAlive()||a.isRemoved()||t.isRemoved()
            ||a.isBaby()||t.isBaby()||a.isNoAi()||t.isNoAi()||t.isInvulnerable()||!t.isPickable()||!Combat.eligibleBaseDelayedAttack(a,t)
            ||a.isPassenger()||a.isVehicle()||t.isPassenger()||t.isVehicle()||a.isInLiquid()||t.isInLiquid()
            ||a.isUsingItem()||a.isSleeping()||a.isShiftKeyDown()||a.getTarget()!=t||t.getTarget()!=a||!a.hasLineOfSight(t)
            ||StockCastOwnership.blocksAci(a)||NativeOrigins.changing(a)||NativeOrigins.changing(t)
            ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)||!NativeOwnership.singleOwnerLane(a,t,null)
            ||SerpentLance.summoned(a)||SerpentLance.summoned(t)||w.getNearestPlayer(a,64)!=null||w.getNearestPlayer(t,64)!=null
            ||a.distanceToSqr(t)>144D||i.isTemporarySkill()||i.isSubInstance()||i.isToggled()||i.shouldRemove()
            ||i.getMastery()<0||!i.canInteractSkill(a)||!r.config(a,i))return false;
        var book=SkillAPI.getSkillsFrom(a);
        return book!=null&&book.getSkill(r.id).orElse(null)==i;
    }
    private static boolean loaded(ServerLevel w,Vec3 p){
        var box=new AABB(p,p).inflate(4);
        return w.getWorldBorder().isWithinBounds(box)&&DirectVoiceCannon.loaded(w,
            new Vec3(box.minX,box.minY,box.minZ),new Vec3(box.maxX,box.maxY,box.maxZ));
    }
    private static boolean budget(ScopedNativeShields r,Mob a){
        var x=TensuraStorages.getExistenceFrom(a);
        double m=EnergyHelper.getMaxMagicule(a),p=EnergyHelper.getMaxAura(a);
        return x!=null&&Double.isFinite(m)&&Double.isFinite(p)&&Double.isFinite(x.getMagicule())&&Double.isFinite(x.getAura())
            &&x.getMagicule()>=r.mp+(r.mp>0?Math.max(1D,m*.1):0D)
            &&x.getAura()>=r.ap+(r.ap>0?Math.max(1D,p*.1):0D);
    }
    private static boolean tagFree(ManasSkillInstance i){
        var tag=i.getTag();
        return tag==null||!tag.contains(NATIVE_TAG)||tag.contains(NATIVE_TAG,net.minecraft.nbt.Tag.TAG_INT)&&tag.getInt(NATIVE_TAG)==0;
    }
    private static Vec3 expected(ScopedNativeShields r,Mob a){return a.getEyePosition().add(a.getLookAngle().normalize().scale(r==AURA?3D:4D));}
    static boolean candidate(Mob a,ManasSkillInstance i){
        var r=adapter(i);if(r==null||!(a.getTarget() instanceof Mob t)||!common(r,a,t,i)
            ||a.getHealth()>=a.getMaxHealth()*.9F||i.isMastered(a)||i.onCoolDown(0)||!i.canActivateSkill(a,0)
            ||a.level().getGameTime()<NEXT.getOrDefault(a,0L)||BODIES.containsKey(a)||r==AURA&&!tagFree(i)||!budget(r,a))return false;
        double dist=a.distanceToSqr(t);
        if(dist<(r==AURA?9D:16D)||dist>(r==AURA?36D:81D))return false;
        var w=(ServerLevel)a.level();var p=a.getEyePosition();
        var end=p.add(t.getBoundingBox().getCenter().subtract(p).normalize().scale(r==AURA?3D:4D));
        return loaded(w,end)&&DirectVoiceCannon.clear(w,a,p,end);
    }
    static boolean aim(Mob a,LivingEntity t,ManasSkillInstance i){
        if(t==null||t!=a.getTarget()||!candidate(a,i))return false;
        a.lookAt(Anchor.EYES,t.getBoundingBox().getCenter());a.setYHeadRot(a.getYRot());
        return DirectVoiceCannon.clear((ServerLevel)a.level(),a,a.getEyePosition(),expected(adapter(i),a));
    }
    public AciApi.Role role(){return AciApi.Role.CONTROL;}
    public int mode(){return 0;}
    public double priority(){return 69;}
    public double range(Mob a,ManasSkillInstance i){return this==AURA?6:9;}
    public int castTicks(Mob a,ManasSkillInstance i){return cast;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return a.getTarget()==t&&candidate(a,i);}

    static boolean deploy(ScopedNativeShields r,Mob a,LivingEntity target,ManasSkillInstance i,int slot,Runnable original){
        if(ACTIVE.get()!=null||!(target instanceof Mob t)||r!=adapter(i)||!aim(a,t,i))return false;
        var f=new Cast(r,a,t,i,slot);
        ACTIVE.set(f);
        try{
            original.run();
            f.armed=f.paid&&f.body!=null&&!f.revoked&&common(r,a,t,i)&&!f.body.isRemoved()
                &&f.world.getEntity(f.body.getUUID())==f.body;
            if(f.armed)BODIES.put(a,f);
            return f.armed;
        }catch(Declined e){return false;}
        finally{
            if(f.body!=null&&r==AURA&&i.getTag()!=null&&i.getTag().getInt(NATIVE_TAG)==f.body.getId()){
                i.getTag().remove(NATIVE_TAG);i.markDirty();
            }
            if(f.body!=null&&!f.armed)f.body.discard();
            ACTIVE.remove();
        }
    }
    private static boolean ready(Cast f){
        var slots=TensuraStorages.getAbilityFrom(f.a);
        return !f.revoked&&slots!=null&&slots.isAbilityInActivePreset(f.slot,f.i.getSkill(),0)&&candidate(f.a,f.i)
            &&f.a.getTarget()==f.t&&f.origin.distanceToSqr(expected(f.lane,f.a))<1e-8;
    }
    private static Cast active(LivingEntity a){var f=ACTIVE.get();return f!=null&&f.a==a?f:null;}
    public static boolean entry(ScopedNativeShields r,LivingEntity a,ManasSkillInstance i,int held,int mode){
        var f=active(a);if(f==null)return true;
        if(f.entered||r!=f.lane||i!=f.i||held!=r.cast||mode!=0||!ready(f))return false;
        f.entered=true;return true;
    }
    public static boolean debit(ScopedNativeShields r,LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier original){
        var f=active(a);if(f==null)return original.getAsBoolean();
        if(!f.entered||f.tried||f.lane!=r||f.i!=i||mode!=0||!ready(f))return true;
        f.tried=true;
        var x=TensuraStorages.getExistenceFrom(a);double mp=x.getMagicule(),ap=x.getAura();
        boolean rejected=original.getAsBoolean();
        f.paid=!rejected&&TensuraStorages.getExistenceFrom(a)==x&&Math.abs(mp-x.getMagicule()-r.mp)<1e-6
            &&Math.abs(ap-x.getAura()-r.ap)<1e-6;
        NEXT.put(f.a,f.world.getGameTime()+r.life+20L);
        return !f.paid;
    }
    private static boolean bodyShape(Cast f,ShieldEntity b){
        return b.getOwner()==f.a&&b.getMode()==0&&b.getLife()==f.lane.life
            &&b.getMpCost()==f.lane.mp&&b.getApCost()==f.lane.ap&&b.getDamage()==0F
            &&(f.lane==AURA?b.getType()==MiscEntityTypes.AURA_SHIELD.get()&&b.getSize()==3F
                       &&b.getDistanceFromOwner()==3F&&b.getContactInterval()==20
                :b.getClass()==MagicShieldEntity.class&&b.getSize()==4F&&b.getDistanceFromOwner()==0F&&b.getContactInterval()==0
                 &&((MagicShieldEntity)b).getContactSpeedMultiplier()==.5F&&((MagicShieldEntity)b).getProjectileMagicReduction()==30F);
    }
    public static boolean insert(ScopedNativeShields r,Level world,Entity entity,BooleanSupplier original){
        var f=ACTIVE.get();
        if(f==null||!(entity instanceof ShieldEntity b)||b.getOwner()!=f.a)return original.getAsBoolean();
        if(r!=f.lane||!f.paid||f.revoked||f.body!=null||world!=f.world||!common(r,f.a,f.t,f.i)
            ||!bodyShape(f,b)||b.getHealth()!=(r==AURA?100F:f.hp)||b.position().distanceToSqr(f.origin)>1e-7
            ||!loaded(f.world,b.position())||!(b instanceof Body carrier)||!carrier.aci$shield(f))throw new Declined();
        f.projection=ProjectedNativeSkill.seal(b,f.i);if(f.projection==null)throw new Declined();
        f.body=b;b.getPersistentData().putBoolean(MARK,true);
        if(!original.getAsBoolean()||b.isRemoved()||f.world.getEntity(b.getUUID())!=b)throw new Declined();
        return true;
    }
    public static boolean marked(Entity b){
        return b instanceof ShieldEntity&&b.level() instanceof ServerLevel&&b.getPersistentData().getBoolean(MARK);
    }
    private static Cast cast(Entity b){return b instanceof Body body?body.aci$shield():null;}
    public static boolean valid(ShieldEntity b){
        if(!marked(b))return true;
        var f=cast(b);
        return f!=null&&f.armed&&!f.revoked&&BODIES.get(f.a)==f&&b==f.body&&f.world==b.level()
            &&f.world.getEntity(b.getUUID())==b&&!b.isRemoved()&&f.world.getGameTime()-f.start<=f.lane.life+2L
            &&bodyShape(f,b)&&ProjectedNativeSkill.matches(b,f.i,f.projection)&&common(f.lane,f.a,f.t,f.i)&&loaded(f.world,b.position())
            &&(f.lane==AURA?b.position().distanceToSqr(f.a.getEyePosition())<16D:b.position().distanceToSqr(f.origin)<1e-7
                &&f.a.position().distanceToSqr(f.origin)<225D);
    }
    public static boolean allows(ShieldEntity b,Entity target){
        if(!marked(b))return true;
        var f=cast(b);return f!=null&&target==f.t&&valid(b);
    }
    public static boolean damage(ShieldEntity b,DamageSource source){
        return !marked(b)||source!=null&&source.getEntity()==source.getDirectEntity()&&source.is(DamageTypes.MOB_ATTACK)
            &&allows(b,source.getEntity());
    }
    static void target(LivingChangeTargetEvent e){
        if(e.isCanceled())return;
        var f=ACTIVE.get();if(f!=null&&changes(f,e))f.revoked=true;
        for(var b:BODIES.values())if(changes(b,e))b.revoked=true;
    }
    private static boolean changes(Cast f,LivingChangeTargetEvent e){
        return e.getEntity()==f.a&&e.getNewAboutToBeSetTarget()!=f.t||e.getEntity()==f.t&&e.getNewAboutToBeSetTarget()!=f.a;
    }
    static void leave(EntityLeaveLevelEvent e){
        var ent=e.getEntity();var f=ACTIVE.get();if(f!=null&&(ent==f.a||ent==f.t||ent==f.body))f.revoked=true;
        BODIES.entrySet().removeIf(x->{
            var b=x.getValue();
            if(ent!=b.a&&ent!=b.t&&ent!=b.body)return false;
            b.revoked=true;return true;
        });
    }
    static void stopped(net.neoforged.neoforge.event.server.ServerStoppedEvent e){
        BODIES.values().removeIf(b->b.world.getServer()==e.getServer());
        NEXT.keySet().removeIf(a->a.level() instanceof ServerLevel w&&w.getServer()==e.getServer());
    }
}
