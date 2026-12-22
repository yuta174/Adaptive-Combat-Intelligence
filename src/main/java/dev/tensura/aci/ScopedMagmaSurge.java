package dev.tensura.aci;

import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.ability.magic.Element;
import io.github.manasmods.tensura.ability.magic.spiritual.earth.MagmaSurgeMagic;
import io.github.manasmods.tensura.config.ability.magic.SpiritualMagicConfig;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.damage.TensuraDamageTypes;
import io.github.manasmods.tensura.entity.projectile.magic.MagmaShotProjectile;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.EnergyHelper;
import java.util.*;
import java.util.function.BooleanSupplier;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.*;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;

/** Exact four native unmastered MagmaShot bodies, only where native NPC terrain edits are off. */
public enum ScopedMagmaSurge implements AciApi.Adapter {
    INPUT;
    public static final String TYPE="io.github.manasmods.tensura.ability.magic.spiritual.earth.MagmaSurgeMagic";
    public interface SkillHook {}
    public interface BodyHook {}
    private static final ResourceLocation ID=ResourceLocation.parse("tensura:magma_surge");
    private static final String MARK="tensura_aci_magma_surge";
    private static final int CHARGE=80,COOL=10,COUNT=4,LEASE=18;
    private static final double MP=40000D,REACH=12D;
    private static final class Profile{
        static final boolean PIN=VerifiedLanes.pinnedCore()&&OfflinePackProjectileProfile.matchesManifest("/aci/profiles/skeleton-250.sha256",68)&&StockCastOwnership.pinnedPair();
    }
    private static final class Rejected extends RuntimeException{Rejected(){super(null,null,false,false);}}
    private static final class Batch{
        final Mob a,t;final ManasSkillInstance i;final ServerLevel w;final int slot;
        final long born;final Vec3 eye;
        final ArrayList<MagmaShotProjectile> pending=new ArrayList<>(COUNT);
        CompoundTag snapshot;
        boolean entered,attempted,paid,armed,revoked;
        Batch(Mob a,Mob t,ManasSkillInstance i,int slot){
            this.a=a;this.t=t;this.i=i;this.slot=slot;w=(ServerLevel)a.level();born=w.getGameTime();eye=a.getEyePosition();
        }
    }
    private static final class Bolt{
        final Batch b;boolean opened,direct;
        Bolt(Batch b){this.b=b;}
    }
    private static final ThreadLocal<Batch> INPUT_SCOPE=new ThreadLocal<>();
    private static final ThreadLocal<MagmaShotProjectile> IMPACT=new ThreadLocal<>();
    private static final WeakHashMap<MagmaShotProjectile,Bolt> BODIES=new WeakHashMap<>();
    private static final WeakHashMap<Mob,Long> RETRY=new WeakHashMap<>();
    private static final Map<Batch,Long> FIRE_RESIDUE=new IdentityHashMap<>();

    static ScopedMagmaSurge adapter(ManasSkillInstance i){
        if(i==null||!Settings.enabled||!Settings.verifiedDefaults||!Settings.scopedMagmaSurge||Settings.legacyNativeAdapters
            ||!Profile.PIN||!ID.equals(i.getSkillId())||i.getModes()!=1||i.getSkill().getClass()!=MagmaSurgeMagic.class
            ||!(i.getSkill() instanceof SkillHook))return null;
        return INPUT;
    }
    private static boolean live(Mob a,Mob t,ManasSkillInstance i){
        if(adapter(i)==null||a.getClass()!=GoblinEntity.class||t.getClass()!=Zombie.class||!(a.level() instanceof ServerLevel w)
            ||!w.getServer().isSameThread()||t.level()!=w||w.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)
            ||w.getDifficulty()==Difficulty.HARD||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t
            ||a.getTarget()!=t||t.getTarget()!=a||!a.isAlive()||!t.isAlive()||a.isBaby()||t.isBaby()||a.isNoAi()||t.isNoAi()
            ||a.isPassenger()||a.isVehicle()||t.isPassenger()||t.isVehicle()||a.isInLiquid()||t.isInLiquid()
            ||a.isSleeping()||a.isShiftKeyDown()||a.isUsingItem()||t.isInvulnerable()||!t.isPickable()
            ||!a.canAttack(t)||!t.canAttack(a)||a.isAlliedTo(t)||t.isAlliedTo(a)||StockCastOwnership.blocksAci(a)
            ||!Combat.eligibleBaseDelayedAttack(a,t)||NativeOrigins.changing(a)||NativeOrigins.changing(t)
            ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)||!NativeOwnership.singleOwnerLane(a,t,null)
            ||SerpentLance.summoned(a)||SerpentLance.summoned(t)||w.getNearestPlayer(a,48)!=null||w.getNearestPlayer(t,48)!=null
            ||a.distanceToSqr(t)>REACH*REACH||a.distanceToSqr(t)<16D||!a.hasLineOfSight(t)
            ||i.isTemporarySkill()||i.isSubInstance()||i.getRemoveTime()==-3||i.shouldRemove()||i.isToggled()||!Double.isFinite(i.getMastery())
            ||i.getMastery()<0D||i.isMastered(a)||!i.canInteractSkill(a))return false;
        var book=SkillAPI.getSkillsFrom(a);
        var mag=(MagmaSurgeMagic)i.getSkill();
        var spirit=TensuraStorages.getSpiritFrom(a);
        var grade=spirit==null?null:spirit.getSpiritLevel(mag.getElemental());
        var cfg=ConfigRegistry.getConfig(SpiritualMagicConfig.class);
        var c=cfg==null?null:cfg.MagmaSurge;
        return book!=null&&book.getSkill(ID).orElse(null)==i&&grade!=null&&grade.compareTo(mag.getLevel())>=0&&c!=null
            &&c.castTime==CHARGE&&c.magiculeCost==MP&&c.cooldown==COOL&&c.magmaDamage==200F
            &&mag.getElemental()==Element.EARTH&&mag.getCastingTime(i,a)==CHARGE
            &&mag.getMagiculeCost(a,i,0)==MP&&mag.getAuraCost(a,i,0)==0D;
    }
    private static boolean funds(Mob a){
        var e=TensuraStorages.getExistenceFrom(a);double max=EnergyHelper.getMaxMagicule(a);
        return a.getAttribute(TensuraAttributes.MAGIC_COST_MULTIPLIER)!=null
            &&a.getAttributeValue(TensuraAttributes.MAGIC_COST_MULTIPLIER)==1D&&!a.hasInfiniteMaterials()&&a.getUseItem().isEmpty()&&e!=null&&Double.isFinite(max)&&max>0D&&Double.isFinite(e.getMagicule())&&Double.isFinite(e.getAura())
            &&e.getMagicule()>=MP+Math.max(1D,max*.1D)&&e.getAura()>=0D;
    }
    private static boolean finite(Vec3 p){return Double.isFinite(p.x)&&Double.isFinite(p.y)&&Double.isFinite(p.z);}
    private static boolean contained(ServerLevel w,AABB box){
        return w.getWorldBorder().isWithinBounds(box)&&box.minY>=w.getMinBuildHeight()&&box.maxY<w.getMaxBuildHeight()
            &&w.hasChunksAt(BlockPos.containing(box.minX,box.minY,box.minZ),BlockPos.containing(box.maxX,box.maxY,box.maxZ));
    }
    private static boolean clear(ServerLevel w,Entity cast,Vec3 a,Vec3 b){
        return finite(a)&&finite(b)&&DirectVoiceCannon.loaded(w,a,b)
            &&w.clip(new ClipContext(a,b,ClipContext.Block.COLLIDER,ClipContext.Fluid.ANY,cast)).getType()==HitResult.Type.MISS;
    }
    private static boolean lane(Mob a,Mob t){
        var w=(ServerLevel)a.level();var p=a.getEyePosition();var q=t.getBoundingBox().getCenter();
        return clear(w,a,p,q)&&w.getEntities(a,new AABB(p,q).inflate(1D),e->e!=t&&e.isAlive()&&e.isPickable()).isEmpty();
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        return a.getTarget() instanceof Mob t&&live(a,t,i)&&!i.onCoolDown(0)&&i.canActivateSkill(a,0)&&funds(a)&&lane(a,t)
            &&a.level().getGameTime()>=RETRY.getOrDefault(a,0L);
    }
    @Override public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    @Override public int mode(){return 0;}
    @Override public int castTicks(Mob a,ManasSkillInstance i){return CHARGE;}
    @Override public double priority(){return 66D;}
    @Override public double range(Mob a,ManasSkillInstance i){return REACH;}
    @Override public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    @Override public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return a.getTarget()==t&&candidate(a,i);}
    static boolean aim(Mob a,LivingEntity t,ManasSkillInstance i){
        if(t!=a.getTarget()||!candidate(a,i))return false;
        a.lookAt(Anchor.EYES,t.getBoundingBox().getCenter());a.setYHeadRot(a.getYRot());return true;
    }
    private static boolean launch(Batch f){
        var ab=TensuraStorages.getAbilityFrom(f.a);
        return !f.revoked&&f.a.getEyePosition().equals(f.eye)&&live(f.a,f.t,f.i)&&lane(f.a,f.t)&&ab!=null
            &&ab.isAbilityInActivePreset(f.slot,f.i.getSkill(),0)&&f.i.canActivateSkill(f.a,0);
    }
    static boolean release(Mob a,LivingEntity t,ManasSkillInstance i,int slot,Runnable stock){
        if(INPUT_SCOPE.get()!=null||!(t instanceof Mob foe)||!aim(a,t,i))return false;
        var f=new Batch(a,foe,i,slot);
        var book=SkillAPI.getSkillsFrom(a);
        if(!launch(f)||book==null||book.getHeldSkills().size()!=1||book.getHeldSkills().stream()
            .noneMatch(h->h.matches(i.getSkill(),0,slot)&&h.getDuration()==CHARGE))return false;
        INPUT_SCOPE.set(f);
        try{
            stock.run();
            f.armed=f.entered&&f.paid&&!f.revoked&&f.pending.size()==COUNT&&f.i.getCoolDown(0)==COOL
                &&f.pending.stream().allMatch(p->f.w.getEntity(p.getUUID())==p&&!p.isRemoved());
            return f.armed;
        }catch(Rejected stopped){return false;}
        finally{
            INPUT_SCOPE.remove();
            if(f.attempted&&!f.armed)RETRY.put(a,f.w.getGameTime()+120);
            if(!f.armed)for(var p:f.pending)p.discard();
            f.pending.clear();
        }
    }
    public static void nativeRelease(ManasSkillInstance i,LivingEntity a,int ticks,int key,int mode,Runnable stock){
        var f=INPUT_SCOPE.get();
        if(f==null||f.a!=a){stock.run();return;}
        if(f.entered||f.i!=i||f.slot!=key||mode!=0||ticks!=CHARGE||!launch(f)||i.onCoolDown(0))return;
        f.entered=true;stock.run();
    }
    public static boolean debit(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier stock){
        var f=INPUT_SCOPE.get();if(f==null||f.a!=a)return stock.getAsBoolean();
        if(!f.entered||f.attempted||f.i!=i||mode!=0||!launch(f)||!funds(f.a))return true;
        f.attempted=true;
        var e=TensuraStorages.getExistenceFrom(a);double mp=e.getMagicule(),ap=e.getAura();
        if(stock.getAsBoolean())return true;
        f.paid=TensuraStorages.getExistenceFrom(a)==e&&Double.isFinite(e.getMagicule())&&e.getAura()==ap
            &&Math.abs(mp-e.getMagicule()-MP)<=1e-6;
        return !f.paid;
    }
    private static boolean sameSnapshot(Batch f,ManasSkillInstance found){
        return found!=null&&f.snapshot!=null&&found.getSkill()==f.i.getSkill()&&ID.equals(found.getSkillId())&&f.snapshot.equals(found.toNBT());
    }
    private static boolean payload(Batch f,MagmaShotProjectile p){
        return (Object)p instanceof BodyHook&&p.getClass()==MagmaShotProjectile.class&&p.getOwner()==f.a&&sameSnapshot(f,p.getSkill())
            &&p.getMode()==0&&p.getElement()==Element.EARTH&&p.isElementalAttack()&&p.getLife()==100
            &&p.getMpCost()==MP&&p.getApCost()==0D&&p.getDamage()==200F&&p.getSecondaryDamage()==0F&&p.getBurnTicks()==10
            &&p.getSize()==1F&&p.getSpeed()==1F&&p.getDelayTick()==0&&p.getHomingTarget()==null&&!p.isPiercingBlock()&&!p.isPiercingEntity()
            &&p.getExplosionRadius()==0F&&p.getHitRadius()==0F&&p.getEffectRange()==0F&&p.getMobEffect()==null&&p.getArmorHurt()==0
            &&p.getKnockForce()==0F&&!p.isIgnoreInvulnerabilityOnHit();
    }
    public static boolean spawn(Level w,Entity body,BooleanSupplier stock){
        var f=INPUT_SCOPE.get();if(f==null)return stock.getAsBoolean();
        if(!f.entered||!f.paid||f.pending.size()>=COUNT||w!=f.w||!(body instanceof MagmaShotProjectile p))throw new Rejected();
        if(f.snapshot==null){
            var roundTripped=ManasSkillInstance.fromNBT(f.i.toNBT());
            if(roundTripped==null||roundTripped.getSkill()!=f.i.getSkill()||!ID.equals(roundTripped.getSkillId()))throw new Rejected();
            f.snapshot=roundTripped.toNBT().copy();
        }
        if(!payload(f,p)||!launch(f)||!finite(p.position())||!finite(p.getDeltaMovement())
            ||p.position().distanceToSqr(f.eye)>3D||p.getDeltaMovement().lengthSqr()<.9D||p.getDeltaMovement().lengthSqr()>1.1D
            ||p.getDeltaMovement().normalize().dot(f.t.getBoundingBox().getCenter().subtract(f.eye).normalize())<.95D
            ||!contained(f.w,p.getBoundingBox()))throw new Rejected();
        p.getPersistentData().putBoolean(MARK,true);
        f.pending.add(p);BODIES.put(p,new Bolt(f));
        if(!stock.getAsBoolean()||f.w.getEntity(p.getUUID())!=p||p.isRemoved()||!launch(f))throw new Rejected();
        return true;
    }
    public static boolean marked(Entity e){
        return e instanceof MagmaShotProjectile&&e.level() instanceof ServerLevel&&e.getPersistentData().getBoolean(MARK);
    }
    private static Bolt bolt(Entity p){return p instanceof MagmaShotProjectile m?BODIES.get(m):null;}
    private static boolean body(MagmaShotProjectile p,Bolt b){
        if(b==null||!b.b.armed||b.b.revoked||p.isRemoved())return false;
        var f=b.b;var pos=p.position();
        return p.level()==f.w&&f.w.getEntity(p.getUUID())==p&&f.w.getGameTime()-f.born<=LEASE
            &&pos.distanceToSqr(f.eye)<=256D&&finite(pos)&&finite(p.getDeltaMovement())
            &&p.getDeltaMovement().lengthSqr()>.2D&&p.getDeltaMovement().lengthSqr()<2D&&payload(f,p)
            &&live(f.a,f.t,f.i);
    }
    public static boolean flight(Entity e){
        if(!marked(e))return true;
        var p=(MagmaShotProjectile)e;var b=bolt(e);
        if(!body(p,b)||b.opened)return false;
        var pos=p.position();var v=p.getDeltaMovement();var w=b.b.w;
        AABB swept=p.getBoundingBox().expandTowards(v.add(v.normalize())).inflate(.10D);
        return contained(w,swept)&&clear(w,p,pos,pos.add(v))&&w.getEntities(p,swept,q->q!=b.b.a&&q!=b.b.t
            &&q.isAlive()&&q.isPickable()&&!(q instanceof MagmaShotProjectile m&&bolt(m)!=null&&bolt(m).b==b.b)).isEmpty();
    }
    public static boolean contact(Entity e,Entity t){
        if(!marked(e))return true;
        var p=(MagmaShotProjectile)e;var b=bolt(e);
        return body(p,b)&&b.b.t==t&&(!b.opened||IMPACT.get()==p);
    }
    public static void impact(Entity e,Entity t,Runnable stock){
        if(!marked(e)){stock.run();return;}
        var p=(MagmaShotProjectile)e;var b=bolt(e);
        if(b!=null&&IMPACT.get()==null&&!b.opened&&flight(e)&&contact(e,t)){
            b.opened=true;IMPACT.set(p);
            try{stock.run();}finally{IMPACT.remove();if(!p.isRemoved())p.discard();}
        }else p.discard();
    }
    public static boolean write(Entity e,Entity t){
        return !marked(e)||e==IMPACT.get()&&contact(e,t);
    }
    public static boolean damage(Entity e,Entity t,DamageSource source,float raw){
        if(!marked(e))return true;
        var b=bolt(e);
        if(!write(e,t)||b==null||b.direct||raw!=200F||!source.is(TensuraDamageTypes.EARTH_ELEMENTAL)
            ||source.getDirectEntity()!=e||source.getEntity()!=b.b.a||!(source instanceof TensuraDamageSource d)
            ||!sameSnapshot(b.b,d.tensura$getAbilityInstance())||d.tensura$getAbilityMode()!=0)return false;
        b.direct=true;return true;
    }
    public static void fire(Entity e,Entity t,int ticks,Runnable nativeSetter){
        if(!(e instanceof MagmaShotProjectile p)||!(t instanceof LivingEntity victim)||ticks!=10||!write(e,t))return;
        var b=bolt(e);if(b==null||!ScopedFlameBurn.permitsCounter(p,t))return;
        var f=b.b;long end=f.w.getGameTime()+ticks;
        FIRE_RESIDUE.merge(f,end,Math::max);
        ScopedFlameBurn.nativeIgnition(p,victim,ticks,()->!f.revoked&&f.w.getGameTime()<end&&live(f.a,f.t,f.i),nativeSetter);
    }
    static void fireTick(net.minecraft.server.MinecraftServer server){
        FIRE_RESIDUE.entrySet().removeIf(e->e.getKey().w.getServer()==server&&(e.getKey().revoked||e.getKey().w.getGameTime()>=e.getValue()));
    }
    static void fireStopped(net.minecraft.server.MinecraftServer server){
        FIRE_RESIDUE.keySet().removeIf(f->f.w.getServer()==server);
    }
    static void target(LivingChangeTargetEvent event){
        if(event.isCanceled())return;
        var f=INPUT_SCOPE.get();
        if(f!=null&&(event.getEntity()==f.a&&event.getNewAboutToBeSetTarget()!=f.t
            ||event.getEntity()==f.t&&event.getNewAboutToBeSetTarget()!=f.a))f.revoked=true;
        for(var b:BODIES.values())if(event.getEntity()==b.b.a&&event.getNewAboutToBeSetTarget()!=b.b.t
            ||event.getEntity()==b.b.t&&event.getNewAboutToBeSetTarget()!=b.b.a)b.b.revoked=true;
        for(var r:FIRE_RESIDUE.keySet())if(event.getEntity()==r.a&&event.getNewAboutToBeSetTarget()!=r.t
            ||event.getEntity()==r.t&&event.getNewAboutToBeSetTarget()!=r.a)r.revoked=true;
    }
    static void leave(EntityLeaveLevelEvent ev){
        var x=ev.getEntity();var f=INPUT_SCOPE.get();
        if(f!=null&&(x==f.a||x==f.t))f.revoked=true;
        for(var r:FIRE_RESIDUE.keySet())if(x==r.a||x==r.t)r.revoked=true;
        if(x instanceof MagmaShotProjectile b)BODIES.remove(b);
        else for(var b:BODIES.values())if(x==b.b.a||x==b.b.t)b.b.revoked=true;
    }
}
