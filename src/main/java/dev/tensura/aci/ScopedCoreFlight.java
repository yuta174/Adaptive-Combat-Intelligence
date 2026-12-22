package dev.tensura.aci;

import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.manascore.skill.impl.SkillStorage;
import io.github.manasmods.tensura.ability.TensuraSkill;
import io.github.manasmods.tensura.config.ability.BattlewillConfig;
import io.github.manasmods.tensura.config.ability.skill.CommonSkillConfig;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.EnergyHelper;
import java.util.WeakHashMap;
import java.util.function.*;
import net.minecraft.core.BlockPos;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;

/** One paid native flight pulse to arrest an actual fall. Not indefinite levitation or pathfinding. */
public enum ScopedCoreFlight implements AciApi.Adapter {
    GRAVITY("gravity_flight","io.github.manasmods.tensura.ability.skill.common.GravityFlightSkill",5D,0D),
    AIR("air_flight","io.github.manasmods.tensura.ability.battlewill.utility.AirFlightArt",15D,15D);
    public static final String G="io.github.manasmods.tensura.ability.skill.common.GravityFlightSkill",
        A="io.github.manasmods.tensura.ability.battlewill.utility.AirFlightArt";
    public interface Hook {}
    private final ResourceLocation id;private final String exactClass;private final double mp,ap;
    ScopedCoreFlight(String path,String type,double mp,double ap){id=ResourceLocation.parse("tensura:"+path);exactClass=type;this.mp=mp;this.ap=ap;}
    private static final class Stack {
        static final boolean EXACT=OfflinePackProjectileProfile.matches()&&VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair();
    }
    private static final ThreadLocal<Pulse> IN=new ThreadLocal<>();
    private static final WeakHashMap<Mob,Long> NEXT=new WeakHashMap<>();
    private static final class Pulse {
        final ScopedCoreFlight lane;final Mob actor,foe;final ManasSkillInstance i;final int slot;final ServerLevel world;
        boolean opened,entered,attempted,paid,revoked,moved,reset,ownGravity,writingGravity,allowRelease,pushing,storing,dispatched,released;
        Pulse(ScopedCoreFlight lane,Mob a,Mob t,ManasSkillInstance i,int slot){
            this.lane=lane;this.actor=a;this.foe=t;this.i=i;this.slot=slot;world=(ServerLevel)a.level();
        }
        boolean still(){
            var slots=TensuraStorages.getAbilityFrom(actor);
            return !revoked&&actor.level()==world&&same(lane,actor,foe,i)&&slots!=null
                &&slots.isAbilityInActivePreset(slot,i.getSkill(),0);
        }
    }
    static ScopedCoreFlight adapter(ManasSkillInstance i){
        if(!Settings.enabled||!Settings.verifiedDefaults||!Settings.coreFlightPulses||Settings.legacyNativeAdapters
            ||!Stack.EXACT||i==null||i.getModes()!=1||!(i.getSkill() instanceof TensuraSkill s)||!(s instanceof Hook))return null;
        for(var r:values())if(r.id.equals(i.getSkillId())&&r.exactClass.equals(s.getClass().getName()))return r;
        return null;
    }
    private static boolean same(ScopedCoreFlight r,Mob a,Mob t,ManasSkillInstance i){
        if(adapter(i)!=r||a.getClass()!=GoblinEntity.class||t.getClass()!=Zombie.class
           ||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()||t.level()!=w
           ||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t||a.getTarget()!=t||t.getTarget()!=a
           ||!a.isAlive()||!t.isAlive()||a.isBaby()||t.isBaby()||a.isNoAi()||t.isNoAi()
           ||a.isPassenger()||a.isVehicle()||a.isInLiquid()||a.isSleeping()||a.isUsingItem()||a.isShiftKeyDown()
           ||!a.canAttack(t)||!t.canAttack(a)||!Combat.eligibleBaseDelayedAttack(a,t)||StockCastOwnership.blocksAci(a)
           ||NativeOrigins.changing(a)||NativeOrigins.changing(t)||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)
           ||!NativeOwnership.singleOwnerLane(a,t,null)||SerpentLance.summoned(a)||SerpentLance.summoned(t)
           ||w.getNearestPlayer(a,64)!=null||w.getNearestPlayer(t,64)!=null||a.distanceToSqr(t)>144||!a.hasLineOfSight(t)
           ||a.hasEffect(TensuraMobEffects.getReference(TensuraMobEffects.MAGIC_INTERFERENCE))
           ||a.getAttributeValue(Attributes.MOVEMENT_SPEED)<=0D||i.isTemporarySkill()||i.isSubInstance()
           ||i.shouldRemove()||i.isToggled()||i.getMastery()<0||i.isMastered(a)||!i.canInteractSkill(a)
           ||!i.canActivateSkill(a,0)||i.onCoolDown(0))return false;
        var book=SkillAPI.getSkillsFrom(a);if(book==null||book.getSkill(r.id).orElse(null)!=i)return false;
        return exact(r,a,i);
    }
    private static boolean exact(ScopedCoreFlight r,Mob a,ManasSkillInstance i){
        var s=(TensuraSkill)i.getSkill();
        if(s.getMagiculeCost(a,i,0)!=r.mp||s.getAuraCost(a,i,0)!=r.ap)return false;
        if(r==GRAVITY){var c=ConfigRegistry.getConfig(CommonSkillConfig.class).GravityFlight;return c!=null&&c.magiculeCost==5D&&c.upMultiplier==1;}
        var c=ConfigRegistry.getConfig(BattlewillConfig.class).AirFlight;
        return c!=null&&c.magiculeCost==15D&&c.auraCost==15D&&c.forwardBoost==.20F&&c.forwardBoostMastered==.40F;
    }
    private static boolean danger(Mob a){
        var v=a.getDeltaMovement();
        return !a.onGround()&&!a.isFallFlying()&&Float.isFinite(a.fallDistance)&&a.fallDistance>=4F&&a.fallDistance<=24F
            &&Double.isFinite(v.y)&&v.y<=-.22D&&v.y>=-2.5D&&Double.isFinite(v.x)&&Double.isFinite(v.z);
    }
    private static boolean resources(ScopedCoreFlight r,Mob a){
        var e=TensuraStorages.getExistenceFrom(a);
        if(e==null||a.getAttribute(TensuraAttributes.MAX_MAGICULE)==null||a.getAttribute(TensuraAttributes.MAGIC_COST_MULTIPLIER)==null
            ||a.getAttributeValue(TensuraAttributes.MAGIC_COST_MULTIPLIER)!=1D)return false;
        double m=EnergyHelper.getMaxMagicule(a);
        if(!Double.isFinite(m)||m<=0D||!Double.isFinite(e.getMagicule())||e.getMagicule()<r.mp+Math.max(1D,m*.1D)
            ||!Double.isFinite(e.getAura())||e.getAura()<0D)return false;
        if(r.ap==0D)return true;
        double aura=EnergyHelper.getMaxAura(a);
        return Double.isFinite(aura)&&aura>0&&e.getAura()>=r.ap+Math.max(1D,aura*.1D);
    }
    private static boolean room(Pulse p,Vec3 travel){
        var a=p.actor;var w=p.world;
        if(!Double.isFinite(travel.x)||!Double.isFinite(travel.y)||!Double.isFinite(travel.z))return false;
        AABB swept=a.getBoundingBox().expandTowards(travel).inflate(.05D);
        return w.getWorldBorder().isWithinBounds(swept)&&swept.minY>=w.getMinBuildHeight()&&swept.maxY<w.getMaxBuildHeight()
            &&w.hasChunksAt(BlockPos.containing(swept.minX,swept.minY,swept.minZ),BlockPos.containing(swept.maxX,swept.maxY,swept.maxZ))
            &&w.noCollision(a,swept)&&w.getEntitiesOfClass(LivingEntity.class,swept,e->e!=a&&e.isAlive()).isEmpty();
    }
    private static Pulse forActor(LivingEntity a){var f=IN.get();return f!=null&&f.actor==a?f:null;}
    static boolean candidate(Mob a,ManasSkillInstance i){
        var r=adapter(i);
        if(r==null||!(a.getTarget() instanceof Mob foe)||!same(r,a,foe,i))return false;
        var f=forActor(a);
        return f!=null&&f.allowRelease&&f.i==i&&f.still()||!a.isNoGravity()&&danger(a)&&resources(r,a)
            &&a.level().getGameTime()>=NEXT.getOrDefault(a,0L);
    }
    public AciApi.Role role(){return AciApi.Role.CONTROL;}
    public boolean defensive(){return true;}
    public boolean pressed(){return true;}
    public double priority(){return 106;}
    public int mode(){return 0;}
    public int castTicks(Mob a,ManasSkillInstance i){return 0;}
    public double range(Mob a,ManasSkillInstance i){return 12;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return a.getTarget()==t&&this==adapter(i)&&candidate(a,i);}
    static boolean pulse(ScopedCoreFlight lane,Mob a,LivingEntity target,ManasSkillInstance i,int slot,SkillStorage book,
                         BooleanSupplier press,Runnable release){
        if(IN.get()!=null||!(target instanceof Mob t)||!lane.eligible(a,target,i)||!book.getHeldSkills().isEmpty())return false;
        var f=new Pulse(lane,a,t,i,slot);if(!f.still())return false;
        Vec3 proposed;
        if(lane==GRAVITY){var v=a.getDeltaMovement();proposed=new Vec3(v.x,.12F,v.z);}
        else {a.lookAt(Anchor.EYES,t.getEyePosition());a.setYHeadRot(a.getYRot());a.setXRot(-24F);proposed=a.getLookAngle().scale(.90D);}
        if(!room(f,proposed))return false;
        IN.set(f);
        try {
            if(!press.getAsBoolean()||!f.dispatched||!f.still()||book.getHeldSkills().size()!=1
                ||book.getHeldSkills().stream().noneMatch(h->h.matches(i.getSkill(),0,slot)&&h.getDuration()==0)
                ||lane==AIR&&(!f.ownGravity||!a.isNoGravity()))return false;
            f.opened=true;
            i.onHeld(a,0,0); // The actual enabled native hold, with its authentic tick-zero fee.
            if(f.paid&&f.entered){f.allowRelease=true;if(f.still())release.run();}
            return f.paid&&f.moved&&f.reset;
        }finally {
            try{
                // Native release leaves NoGravity true for airborne glide. This ACI admission is intentionally a
                // momentary fall-arrest pulse. Surrender only the bit this exact synchronous press still owns.
                if(f.ownGravity&&a.isNoGravity()){
                    f.writingGravity=true;
                    try{a.setNoGravity(false);}finally{f.writingGravity=false;}
                }
            }finally{IN.remove();}
        }
    }
    public static boolean scoped(LivingEntity a){return forActor(a)!=null;}
    public static boolean store(LivingEntity a,ManasSkillInstance i,int k,int mode,BooleanSupplier nativeStart){
        var f=forActor(a);
        if(f==null||f.storing||f.dispatched||f.i!=i||f.slot!=k||mode!=0||!f.still())return false;
        f.storing=true;try{return nativeStart.getAsBoolean();}finally{f.storing=false;}
    }
    public static void dispatch(LivingEntity a,ManasSkillInstance i,int k,int mode,Runnable original){
        var f=forActor(a);
        if(f==null||!f.storing||f.dispatched||f.i!=i||f.slot!=k||mode!=0||!f.still())return;
        f.dispatched=true;original.run();
    }
    public static void finish(LivingEntity a,ManasSkillInstance i,int held,int k,int mode,Runnable original){
        var f=forActor(a);
        if(f==null||!f.allowRelease||f.released||!f.paid||f.i!=i||held!=0||f.slot!=k||mode!=0||!f.still())return;
        f.released=true;original.run();
    }
    public static boolean enter(LivingEntity a,ManasSkillInstance i,int tick,int mode){
        var f=forActor(a);if(f==null)return true;
        if(f.entered||!f.opened||f.i!=i||tick!=0||mode!=0||!f.still()||!danger(f.actor))return false;
        f.entered=true;return true;
    }
    public static boolean debit(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier original){
        var f=forActor(a);if(f==null)return original.getAsBoolean();
        if(!f.entered||f.attempted||f.i!=i||mode!=0||!f.still()||!danger(f.actor)||!resources(f.lane,f.actor))return true;
        var data=TensuraStorages.getExistenceFrom(a);double mp=data.getMagicule(),ap=data.getAura();
        f.attempted=true;NEXT.put(f.actor,f.world.getGameTime()+60L);
        f.paid=!original.getAsBoolean()&&data==TensuraStorages.getExistenceFrom(a)
            &&Math.abs(mp-data.getMagicule()-f.lane.mp)<1e-6&&Math.abs(ap-data.getAura()-f.lane.ap)<1e-6;
        return !f.paid;
    }
    public static void gravity(LivingEntity a,boolean value,Runnable stock){
        var f=forActor(a);if(f==null){stock.run();return;}
        if(f.lane!=AIR||value&&(!f.dispatched||f.opened||f.ownGravity||a.isNoGravity()||!f.still())||!value&&!f.ownGravity)return;
        f.writingGravity=true;
        try{stock.run();f.ownGravity=value&&a.isNoGravity();}finally{f.writingGravity=false;}
    }
    public static void foreign(Entity target){
        if(!(target instanceof LivingEntity a))return;
        var f=forActor(a);if(f!=null&&!f.writingGravity){f.ownGravity=false;f.revoked=true;}
    }
    public static void airPush(LivingEntity a,float force,Runnable stock){
        var f=forActor(a);if(f==null){stock.run();return;}
        if(f.lane!=AIR||f.pushing||f.moved||!f.paid||!f.still()||force!=.20F)return;
        f.pushing=true;try{stock.run();}finally{f.pushing=false;}
    }
    public static void move(LivingEntity a,double x,double y,double z,Runnable stock){
        var f=forActor(a);if(f==null){stock.run();return;}
        if(f.moved||!f.paid||!f.still()||!room(f,new Vec3(x,y,z)))return;
        if(f.lane==GRAVITY){var v=a.getDeltaMovement();if(x!=v.x||z!=v.z||y!=.12F)return;}
        else if(!f.pushing||!a.isNoGravity()||!f.ownGravity||y<.20D||y>.45D||x*x+y*y+z*z>.83D)return;
        stock.run();f.moved=true;
    }
    public static void fall(LivingEntity a,Runnable stock){
        var f=forActor(a);if(f==null){stock.run();return;}
        // Gravity Flight resets before its move; battlewill resets after the exact native push.
        if(f.reset||!f.paid||!f.still()||f.lane==AIR&&!f.moved)return;
        if(f.lane==GRAVITY){var v=a.getDeltaMovement();if(!room(f,new Vec3(v.x,.12F,v.z)))return;}
        stock.run();f.reset=true;
    }
    static void target(LivingChangeTargetEvent e){
        var f=IN.get();if(f!=null&&!e.isCanceled()&&(e.getEntity()==f.actor&&e.getNewAboutToBeSetTarget()!=f.foe
            ||e.getEntity()==f.foe&&e.getNewAboutToBeSetTarget()!=f.actor))f.revoked=true;
    }
    static void leave(EntityLeaveLevelEvent e){
        var f=IN.get();if(f!=null&&(e.getEntity()==f.actor||e.getEntity()==f.foe))f.revoked=true;
    }
}
