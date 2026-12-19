package dev.tensura.aci;

import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.ability.magic.spiritual.SpiritualMagic;
import io.github.manasmods.tensura.config.ability.magic.SpiritualMagicConfig;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.damage.TensuraDamageTypes;
import io.github.manasmods.tensura.entity.magic.barrier.DarkCubeEntity;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.EnergyHelper;
import io.github.manasmods.tensura.util.ObjectSelectionHelper;
import java.lang.ref.WeakReference;
import java.util.WeakHashMap;
import java.util.function.*;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;

/** Paid native base Dark Cube, not the Mysticism press or maintained True Darkness. */
public enum ScopedCoreCube implements AciApi.Adapter {
    INPUT;
    private static final ResourceLocation ID=ResourceLocation.parse("tensura:dark_cube");
    public static final String SKILL="io.github.manasmods.tensura.ability.magic.spiritual.darkness.DarkCubeMagic";
    public interface Hook {}
    private static final String TAG="tensura_aci_native_base_cube";
    private static final int WINDUP=60,CADENCE=20,LIFE=600,CD=4;
    private static final double RAY=15D,MP=2000D;
    private static final float SIZE=5F,HIT=10F;
    private static final class Profile {
        static final boolean MATCH=OfflinePackProjectileProfile.matches()&&VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair();
    }
    private static final class Declined extends RuntimeException {Declined(){super(null,null,false,false);}}
    private static final ThreadLocal<Frame> IN=new ThreadLocal<>();
    private static final ThreadLocal<Impact> IMPACT=new ThreadLocal<>();
    private static final WeakHashMap<DarkCubeEntity,Lease> BODIES=new WeakHashMap<>();
    private static final WeakHashMap<Mob,Long> NEXT=new WeakHashMap<>();
    private static final class Frame {
        final Mob a,t;
        final ManasSkillInstance i;
        final ServerLevel world;
        final int slot;
        final boolean releasing;
        boolean entered,attempted,paid,selected,revoked;
        DarkCubeEntity body;
        Lease lease;
        Frame(Mob a,Mob t,ManasSkillInstance i,int slot,boolean r){
            this.a=a;this.t=t;this.i=i;this.slot=slot;world=(ServerLevel)a.level();releasing=r;
        }
    }
    private static final class Lease {
        final WeakReference<Mob> actor,foe;
        final WeakReference<ManasSkillInstance> skill;
        final ServerLevel world;
        final Vec3 pos;
        final long born;
        boolean armed,revoked;
        int last=-1;
        Lease(Frame f,DarkCubeEntity q){
            actor=new WeakReference<>(f.a);foe=new WeakReference<>(f.t);skill=new WeakReference<>(f.i);
            world=f.world;pos=q.position();born=world.getGameTime();
        }
    }
    private static final class Impact {
        final DarkCubeEntity body;final LivingEntity victim;
        boolean striking,write,hit,effect;
        Impact(DarkCubeEntity q,LivingEntity e){body=q;victim=e;}
    }
    static ScopedCoreCube adapter(ManasSkillInstance i){
        return Settings.enabled&&Settings.verifiedDefaults&&Settings.coreDarkCube&&!Settings.legacyNativeAdapters&&Profile.MATCH
            &&i!=null&&ID.equals(i.getSkillId())&&i.getModes()==1&&i.getSkill() instanceof Hook
            &&SKILL.equals(i.getSkill().getClass().getName())?INPUT:null;
    }
    private static boolean exact(Mob a,ManasSkillInstance i){
        var spell=(SpiritualMagic)i.getSkill();var c=ConfigRegistry.getConfig(SpiritualMagicConfig.class).DarkCube;
        var spirit=TensuraStorages.getSpiritFrom(a);var grade=spirit==null?null:spirit.getSpiritLevel(spell.getElemental());
        // SpiritualMagic permits a real qualifying Darkness spirit, never an ACI grant.
        return grade!=null&&grade.compareTo(spell.getLevel())>=0&&c!=null
            &&c.castTime==WINDUP&&c.castTimeMastered==WINDUP&&c.magiculeCost==MP&&c.range==RAY&&c.rangeMastered==20D
            &&c.cubeDamage==HIT&&c.cubeDamageMastered==20F&&c.cubeDuration==LIFE&&c.cubeRadius==SIZE&&c.cubeSpeed==5
            &&c.cooldown==CD&&c.cooldownMastered==2&&spell.getCastingTime(i,a)==WINDUP
            &&spell.getMagiculeCost(a,i,0)==MP&&spell.getAuraCost(a,i,0)==0D;
    }
    private static boolean pair(Mob a,Mob t,ManasSkillInstance i){
        if(a==null||t==null||adapter(i)!=INPUT||a.getClass()!=GoblinEntity.class||t.getClass()!=Zombie.class
            ||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()||w!=t.level()
            ||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t||a.getTarget()!=t||t.getTarget()!=a
            ||!a.isAlive()||!t.isAlive()||a.isBaby()||t.isBaby()||a.isNoAi()||t.isNoAi()||!a.canAttack(t)||!t.canAttack(a)
            ||a.isPassenger()||a.isVehicle()||t.isPassenger()||t.isVehicle()||a.isSleeping()||a.isUsingItem()||a.isShiftKeyDown()
            ||a.isInLiquid()||t.isInLiquid()||t.isInvulnerable()||!t.isPickable()||!a.hasLineOfSight(t)
            ||w.getNearestPlayer(a,64)!=null||w.getNearestPlayer(t,64)!=null||a.distanceToSqr(t)<9||a.distanceToSqr(t)>144
            ||!Combat.eligibleBaseDelayedAttack(a,t)||StockCastOwnership.blocksAci(a)||NativeOrigins.changing(a)||NativeOrigins.changing(t)
            ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)||!NativeOwnership.singleOwnerLane(a,t,null)
            ||SerpentLance.summoned(a)||SerpentLance.summoned(t)
            ||i.isTemporarySkill()||i.isSubInstance()||i.shouldRemove()||i.isToggled()||i.getMastery()<0||!Double.isFinite(i.getMastery())||i.isMastered(a)
            ||!i.canInteractSkill(a)||!exact(a,i))return false;
        var storage=SkillAPI.getSkillsFrom(a);return storage!=null&&storage.getSkill(ID).orElse(null)==i;
    }
    private static boolean loaded(ServerLevel w,AABB box){
        return w.getWorldBorder().isWithinBounds(box)&&w.hasChunksAt(BlockPos.containing(box.minX,box.minY,box.minZ),
            BlockPos.containing(box.maxX,box.maxY,box.maxZ));
    }
    private static boolean footprint(Mob a,Mob t,boolean ray){
        var w=(ServerLevel)a.level();var start=a.getEyePosition();
        Vec3 end=ray?start.add(a.getLookAngle().scale(RAY)):t.getEyePosition();
        return loaded(w,new AABB(start,end).inflate(SIZE+1D))
            &&loaded(w,t.getBoundingBox().inflate(SIZE+1D))&&DirectVoiceCannon.clear(w,a,start,t.getBoundingBox().getCenter());
    }
    private static boolean empty(Mob a,Mob t){
        var w=(ServerLevel)a.level();var box=new AABB(a.position(),t.position()).inflate(RAY+SIZE);
        return loaded(w,box)&&w.getEntities(a,box,e->e instanceof DarkCubeEntity q&&q.isAlive()&&q.getOwner()==a).isEmpty();
    }
    private static boolean budget(Mob a){
        var x=TensuraStorages.getExistenceFrom(a);double max=EnergyHelper.getMaxMagicule(a);
        return x!=null&&Double.isFinite(max)&&max>0&&Double.isFinite(x.getMagicule())&&Double.isFinite(x.getAura())
            &&x.getMagicule()>=MP+Math.max(1D,max*.1D);
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        return a.getTarget() instanceof Mob t&&pair(a,t,i)&&footprint(a,t,false)&&empty(a,t)
            &&masteryReserve(a,i)&&budget(a)&&!i.onCoolDown(0)&&i.canActivateSkill(a,0)&&a.level().getGameTime()>=NEXT.getOrDefault(a,0L);
    }
    private static boolean masteryReserve(Mob a,ManasSkillInstance i){
        if(a.getAttribute(TensuraAttributes.ABILITY_MASTERY_GAIN)==null)return false;
        double gain=a.getAttributeValue(TensuraAttributes.ABILITY_MASTERY_GAIN);
        return Double.isFinite(gain)&&gain>=0&&gain<=4D&&i.getMastery()+4D<i.getMaxMastery();
    }
    private static LivingEntity ray(Mob a){return ObjectSelectionHelper.getTargetingEntity(a,RAY,false,true);}
    static boolean aim(Mob a,LivingEntity t,ManasSkillInstance i){
        if(!INPUT.eligible(a,t,i))return false;
        a.lookAt(Anchor.EYES,t.getBoundingBox().getCenter());a.setYHeadRot(a.getYRot());
        return footprint(a,(Mob)t,true)&&ray(a)==t;
    }
    public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    public double priority(){return 71;}
    public int mode(){return 0;}
    public int castTicks(Mob a,ManasSkillInstance i){return WINDUP;}
    public double range(Mob a,ManasSkillInstance i){return 12;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return t==a.getTarget()&&candidate(a,i);}
    private static boolean frameLive(Frame f){
        var b=TensuraStorages.getAbilityFrom(f.a);
        return !f.revoked&&f.a.level()==f.world&&pair(f.a,f.t,f.i)&&footprint(f.a,f.t,true)&&b!=null
            &&b.isAbilityInActivePreset(f.slot,f.i.getSkill(),0);
    }
    static boolean press(Mob a,LivingEntity t,ManasSkillInstance i,int key,BooleanSupplier stock){
        if(IN.get()!=null||!(t instanceof Mob m)||!aim(a,t,i))return false;
        var f=new Frame(a,m,i,key,false);if(!frameLive(f))return false;
        IN.set(f);
        try{return stock.getAsBoolean()&&f.entered&&!f.revoked;}
        catch(Declined ignored){return false;}
        finally{IN.remove();}
    }
    static boolean release(Mob a,LivingEntity t,ManasSkillInstance i,int key,Runnable stock){
        if(IN.get()!=null||!(t instanceof Mob m)||!aim(a,t,i))return false;
        var f=new Frame(a,m,i,key,true);if(!frameLive(f))return false;
        IN.set(f);
        try{
            stock.run();
            if(f.lease==null||!f.paid||!f.selected||!i.onCoolDown(0)||!frameLive(f))return false;
            f.lease.armed=true;return true;
        }catch(Declined ignored){return false;}
        finally{IN.remove();if(f.body!=null&&!f.lease.armed){BODIES.remove(f.body);f.body.discard();}}
    }
    private static Frame at(LivingEntity a){var f=IN.get();return f!=null&&f.a==a?f:null;}
    public static boolean entry(LivingEntity a,ManasSkillInstance i,int ticks,int key,int mode,boolean release){
        var f=at(a);if(f==null)return true;
        if(f.entered||f.i!=i||f.slot!=key||mode!=0||f.releasing!=release||release&&ticks!=WINDUP||!frameLive(f))
            throw new Declined();
        f.entered=true;return true;
    }
    public static boolean debit(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier original){
        var f=at(a);if(f==null)return original.getAsBoolean();
        if(!f.entered||!f.releasing||f.attempted||f.i!=i||mode!=0||!frameLive(f)||ray(f.a)!=f.t||!empty(f.a,f.t)||!masteryReserve(f.a,i)||!budget(f.a))return true;
        var x=TensuraStorages.getExistenceFrom(a);double mp=x.getMagicule(),ap=x.getAura();
        f.attempted=true;NEXT.put(f.a,f.world.getGameTime()+20L*CD);
        f.paid=!original.getAsBoolean()&&TensuraStorages.getExistenceFrom(a)==x&&Math.abs(mp-x.getMagicule()-MP)<1e-6&&ap==x.getAura();
        return !f.paid;
    }
    public static LivingEntity select(LivingEntity a,double range,boolean allies,boolean los,Supplier<LivingEntity> original){
        var f=at(a);if(f==null)return original.get();
        if(!f.paid||f.selected||range!=RAY||allies||!los||!frameLive(f))throw new Declined();
        var actual=original.get();if(actual!=f.t)throw new Declined(); // Never fall back to a block position after a veto.
        f.selected=true;return actual;
    }
    private static boolean shape(DarkCubeEntity q,ManasSkillInstance i){
        return q.getClass()==DarkCubeEntity.class&&!q.isTrueDarkness()&&q.isElementalAttack()&&!q.isFollowOwner()
            &&q.getSize()==SIZE&&q.getDamage()==HIT&&q.getSecondaryDamage()==0&&q.getLife()==LIFE&&q.getTickEachHit()==CADENCE
            &&q.canWalkThrough()&&!q.blockBuilding()&&q.getMode()==0&&q.getSkill()!=null&&q.getSkill().getSkill()==i.getSkill();
    }
    public static boolean body(Level w,Entity e,LivingEntity a,BooleanSupplier stock){
        var f=at(a);if(f==null)return stock.getAsBoolean();
        if(!f.paid||!f.selected||f.body!=null||w!=f.world||!(e instanceof DarkCubeEntity q)||q.getOwner()!=a||q.getAge()!=0
            ||!shape(q,f.i)||!q.position().equals(f.t.position())||!frameLive(f))throw new Declined();
        q.getPersistentData().putBoolean(TAG,true);
        f.body=q;f.lease=new Lease(f,q);
        BODIES.put(q,f.lease);
        if(!stock.getAsBoolean()||f.world.getEntity(q.getUUID())!=q||q.isRemoved())throw new Declined();
        return true;
    }
    public static boolean marked(Entity q){return q instanceof DarkCubeEntity&&q.level() instanceof ServerLevel&&q.getPersistentData().getBoolean(TAG);}
    public static boolean valid(DarkCubeEntity q){
        if(!marked(q))return true;
        var lease=BODIES.get(q);if(lease==null||!lease.armed||lease.revoked||q.isRemoved())return false;
        var a=lease.actor.get();var t=lease.foe.get();var i=lease.skill.get();
        return q.level()==lease.world&&lease.world.getEntity(q.getUUID())==q&&q.getOwner()==a&&q.position().equals(lease.pos)
            &&q.getAge()>=0&&q.getAge()<=LIFE&&lease.world.getGameTime()<lease.born+LIFE+2
            &&pair(a,t,i)&&shape(q,i)&&footprint(a,t,false)&&t.distanceToSqr(lease.pos.x,lease.pos.y,lease.pos.z)<=SIZE*SIZE;
    }
    public static boolean target(DarkCubeEntity q,Entity e){
        if(!marked(q))return true;
        var l=BODIES.get(q);
        return l!=null&&l.foe.get()==e&&q.getAge()>0&&q.getAge()%CADENCE==0&&valid(q);
    }
    public static void impact(DarkCubeEntity q,LivingEntity e,Runnable stock){
        if(!marked(q)){stock.run();return;}
        var l=BODIES.get(q);int n=q.getAge();
        if(IMPACT.get()!=null||!target(q,e)||l.last==n)return;
        l.last=n;IMPACT.set(new Impact(q,e));
        try{stock.run();}finally{IMPACT.remove();}
    }
    public static boolean deal(DarkCubeEntity q,Entity t,BooleanSupplier stock){
        if(!marked(q))return stock.getAsBoolean();
        var f=IMPACT.get();if(f==null||f.body!=q||f.victim!=t||f.striking||!target(q,t))return false;
        f.striking=true;try{f.hit=stock.getAsBoolean();return f.hit;}finally{f.striking=false;}
    }
    public static boolean damage(Entity body,Entity t,DamageSource src,float amount,BooleanSupplier stock){
        if(!marked(body))return stock.getAsBoolean();
        var f=IMPACT.get();if(f==null||f.body!=body||f.victim!=t||!f.striking||f.write||amount!=HIT||!target(f.body,t))return false;
        var l=BODIES.get(f.body);var i=l.skill.get();
        if(src.getEntity()!=l.actor.get()||src.getDirectEntity()!=body||!src.is(TensuraDamageTypes.DARKNESS_ELEMENTAL)
            ||!(src instanceof TensuraDamageSource d)||d.tensura$getAbilityInstance()==null
            ||d.tensura$getAbilityInstance().getSkill()!=i.getSkill()||d.tensura$getAbilityMode()!=0)return false;
        f.write=true;return stock.getAsBoolean();
    }
    public static boolean effect(DarkCubeEntity q,LivingEntity t,MobEffectInstance e,BooleanSupplier stock){
        if(!marked(q))return stock.getAsBoolean();
        var f=IMPACT.get();
        if(f==null||f.body!=q||f.victim!=t||!f.hit||!f.write||f.effect||!target(q,t)||e.getDuration()!=20||e.getAmplifier()!=4
            ||!e.is(TensuraMobEffects.getReference(TensuraMobEffects.MOVEMENT_INTERFERENCE)))return false;
        f.effect=true;return stock.getAsBoolean();
    }
    static void target(LivingChangeTargetEvent e){
        if(e.isCanceled())return;
        var f=IN.get();if(f!=null&&(e.getEntity()==f.a&&e.getNewAboutToBeSetTarget()!=f.t||e.getEntity()==f.t&&e.getNewAboutToBeSetTarget()!=f.a))f.revoked=true;
        for(var l:BODIES.values()){
            var a=l.actor.get();var t=l.foe.get();
            if(e.getEntity()==a&&e.getNewAboutToBeSetTarget()!=t||e.getEntity()==t&&e.getNewAboutToBeSetTarget()!=a)l.revoked=true;
        }
    }
    static void leave(EntityLeaveLevelEvent e){
        var x=e.getEntity();var f=IN.get();if(f!=null&&(x==f.a||x==f.t))f.revoked=true;
        if(x instanceof DarkCubeEntity q)BODIES.remove(q);
        for(var l:BODIES.values())if(x==l.actor.get()||x==l.foe.get())l.revoked=true;
    }
    static void join(EntityJoinLevelEvent e){if(e.loadedFromDisk()&&marked(e.getEntity()))e.setCanceled(true);}
}
