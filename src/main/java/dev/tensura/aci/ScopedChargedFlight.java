package dev.tensura.aci;

import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.magic.Magic;
import io.github.manasmods.tensura.config.ability.magic.AspectualMagicConfig;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.EnergyHelper;
import java.util.*;
import java.util.function.*;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Bounded retreat using the base native FlightMagic channel and actual periodic native fees. */
public final class ScopedChargedFlight implements AciApi.Adapter {
    public static final String NATIVE="io.github.manasmods.tensura.ability.magic.aspectual.misc.FlightMagic";
    private static final ResourceLocation ID=ResourceLocation.parse("tensura:flight");
    public interface Hook {}
    static final ScopedChargedFlight INPUT=new ScopedChargedFlight();
    private static final int WINDUP=60,LAST=62;
    private static final double FEE=500D;
    private static final float FORCE=.05F,BACK_PITCH=-22F;
    private static final float SPEED=3F*((1F+FORCE)/4F);
    private static final ThreadLocal<Active> ACTIVE=new ThreadLocal<>();
    private static final Map<Mob,Run> HELD=new IdentityHashMap<>();
    private static final Set<Run> RESIDUE=Collections.newSetFromMap(new IdentityHashMap<>());
    private static final Map<Mob,Long> NEXT=new WeakHashMap<>();
    private static final class Exact {
        static final boolean PROFILE=OfflinePackProjectileProfile.matches()&&VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair();
    }
    private static final class Run {
        final Mob a,t;final ManasSkillInstance i;final int key;final ServerLevel w;final long birth;
        int next,fees;long last,until;boolean revoked,ended;
        Run(Mob a,Mob t,ManasSkillInstance i,int key){this.a=a;this.t=t;this.i=i;this.key=key;w=(ServerLevel)a.level();birth=w.getGameTime();last=birth;}
        boolean live(){return !revoked&&!ended&&HELD.get(a)==this&&w.getGameTime()<=birth+66
            &&w.getGameTime()<=last+2&&same(a,t,i,196D);}
        boolean armed(){var s=TensuraStorages.getAbilityFrom(a);return live()&&s!=null&&s.isAbilityInActivePreset(key,i.getSkill(),0);}
        boolean retains(){return !revoked&&w.getGameTime()<=until&&same(a,t,i,324D);}
    }
    private static final class Active {
        final Run r;final int tick;final Vec3 travel;boolean entered,attempted,charged,pushing,wrote,slow;
        Active(Run r,int tick,Vec3 travel){this.r=r;this.tick=tick;this.travel=travel;}
        boolean paid(){return tick%10==0?charged:r.fees==(tick/10)+1;}
    }
    static boolean matches(ManasSkillInstance i){
        return Settings.enabled&&Settings.verifiedDefaults&&Settings.scopedChargedFlight&&!Settings.legacyNativeAdapters
            &&Exact.PROFILE&&i!=null&&ID.equals(i.getSkillId())&&i.getModes()==1&&i.getSkill() instanceof Hook
            &&NATIVE.equals(i.getSkill().getClass().getName());
    }
    private static boolean same(Mob a,Mob t,ManasSkillInstance i,double maxDistanceSq){
        if(!matches(i)||a.getClass()!=GoblinEntity.class||t.getClass()!=Zombie.class||!(a.level() instanceof ServerLevel w)
           ||!w.getServer().isSameThread()||t.level()!=w||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t
           ||a.getTarget()!=t||t.getTarget()!=a||!a.isAlive()||!t.isAlive()||a.isBaby()||t.isBaby()||a.isNoAi()||t.isNoAi()
           ||a.isPassenger()||a.isVehicle()||a.isInLiquid()||a.isNoGravity()||a.isFallFlying()||a.isSleeping()||a.isUsingItem()
           ||a.isShiftKeyDown()||!a.canAttack(t)||!t.canAttack(a)||!Combat.eligibleBaseDelayedAttack(a,t)
           ||StockCastOwnership.blocksAci(a)||NativeOrigins.changing(a)||NativeOrigins.changing(t)
           ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)||!NativeOwnership.singleOwnerLane(a,t,null)
           ||SerpentLance.summoned(a)||SerpentLance.summoned(t)||w.getNearestPlayer(a,64)!=null||w.getNearestPlayer(t,64)!=null
           ||!a.hasLineOfSight(t)||a.distanceToSqr(t)>maxDistanceSq||a.distanceToSqr(t)<9D
           ||a.hasEffect(TensuraMobEffects.getReference(TensuraMobEffects.MAGIC_INTERFERENCE))
           ||a.getAttributeValue(Attributes.MOVEMENT_SPEED)<=0D||i.isTemporarySkill()||i.isSubInstance()||i.shouldRemove()
           ||i.isToggled()||i.getMastery()<0||!i.canInteractSkill(a)||!(i.getSkill() instanceof Magic m)
           ||m.getMagiculeCost(a,i,0)!=FEE||m.getAuraCost(a,i,0)!=0D)return false;
        var conf=ConfigRegistry.getConfig(AspectualMagicConfig.class).Flight;
        var store=SkillAPI.getSkillsFrom(a);
        return conf!=null&&conf.castTime==WINDUP&&conf.magiculeCost==FEE&&conf.pushForce==FORCE
            &&conf.flightDuration==200&&conf.flightDurationMastered==300&&store!=null&&store.getSkill(ID).orElse(null)==i;
    }
    private static boolean budget(Mob a,int certainFees){
        var ep=TensuraStorages.getExistenceFrom(a);
        if(ep==null||a.getAttribute(TensuraAttributes.MAX_MAGICULE)==null||a.getAttribute(TensuraAttributes.MAGIC_COST_MULTIPLIER)==null
            ||a.getAttributeValue(TensuraAttributes.MAGIC_COST_MULTIPLIER)!=1D)return false;
        double max=EnergyHelper.getMaxMagicule(a);
        return Double.isFinite(max)&&max>0&&Double.isFinite(ep.getMagicule())&&Double.isFinite(ep.getAura())&&ep.getAura()>=0
            &&ep.getMagicule()>=certainFees*FEE+Math.max(1D,max*.1D);
    }
    private static boolean eligibleNow(Mob a,Mob t,ManasSkillInstance i){
        return same(a,t,i,196D)&&i.getSkill() instanceof Magic m&&m.getCastingTime(i,a)==WINDUP
            &&!i.onCoolDown(0)&&i.canActivateSkill(a,0)&&a.getHealth()>0F&&a.getHealth()<=a.getMaxHealth()*.55F;
    }
    private static float yaw(Mob a,Mob t){
        double x=a.getX()-t.getX(),z=a.getZ()-t.getZ();
        return (float)Math.toDegrees(Math.atan2(-x,z));
    }
    private static Vec3 retreat(Mob a,Mob t){
        float yaw=yaw(a,t)*((float)Math.PI/180F),pitch=BACK_PITCH*((float)Math.PI/180F);
        float cx=net.minecraft.util.Mth.cos(pitch);
        float x=-net.minecraft.util.Mth.sin(yaw)*cx,y=-net.minecraft.util.Mth.sin(pitch),z=net.minecraft.util.Mth.cos(yaw)*cx;
        float len=net.minecraft.util.Mth.sqrt(x*x+y*y+z*z);
        return new Vec3(x*SPEED/len,y*SPEED/len,z*SPEED/len);
    }
    private static boolean room(Mob a,Vec3 movement){
        var w=(ServerLevel)a.level();
        if(!Double.isFinite(movement.x)||!Double.isFinite(movement.y)||!Double.isFinite(movement.z)||movement.y<=0
            ||movement.lengthSqr()>.64)return false;
        // Keep the floor under a grounded actor outside the sweep. Include the following inertial step.
        var b=a.getBoundingBox().expandTowards(movement.scale(2.05D)).inflate(.075D,0,.075D);
        if(!w.getWorldBorder().isWithinBounds(b)||b.minY<w.getMinBuildHeight()||b.maxY>=w.getMaxBuildHeight()
            ||!w.hasChunksAt(BlockPos.containing(b.minX,b.minY,b.minZ),BlockPos.containing(b.maxX,b.maxY,b.maxZ))
            ||!w.noCollision(a,b)||!w.getEntitiesOfClass(LivingEntity.class,b,e->e!=a&&e.isAlive()).isEmpty())return false;
        var endpoint=a.position().add(movement.scale(2D));
        // Only a loaded lower recovery surface, not a launch into a void or uncontrolled drop.
        var feet=BlockPos.containing(endpoint.x,a.getY(),endpoint.z);
        if(!w.hasChunkAt(feet))return false;
        for(int drop=1;drop<=5;drop++){
            var below=feet.below(drop);if(w.getBlockState(below).isSolidRender(w,below))return true;
        }
        return false;
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        if(!(a.getTarget() instanceof Mob t)||!eligibleNow(a,t,i)||!budget(a,7))return false;
        return !HELD.containsKey(a)&&!a.hasEffect(MobEffects.SLOW_FALLING)&&a.onGround()
            &&a.level().getGameTime()>=NEXT.getOrDefault(a,0L)&&HELD.size()<16&&RESIDUE.size()<32&&room(a,retreat(a,t));
    }
    @Override public AciApi.Role role(){return AciApi.Role.CONTROL;}
    @Override public int mode(){return 0;}
    @Override public double range(Mob a,ManasSkillInstance i){return 14D;}
    @Override public double priority(){return 70D;}
    @Override public int castTicks(Mob a,ManasSkillInstance i){return WINDUP;}
    @Override public double estimatedMagiculeCost(Mob a,LivingEntity foe,ManasSkillInstance i,double ignored){return 7D*FEE;}
    @Override public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    @Override public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return t==a.getTarget()&&candidate(a,i);}
    static boolean hold(Mob a,LivingEntity target,ManasSkillInstance i,int key,int tick,BooleanSupplier invoke){
        if(ACTIVE.get()!=null||!(target instanceof Mob t)||tick<0||tick>LAST)return false;
        var r=HELD.get(a);
        if(tick==0){
            if(r!=null||!candidate(a,i))return false;
            r=new Run(a,t,i,key);HELD.put(a,r);
            NEXT.put(a,r.birth+100); // ACI planning backoff, not native cooldown or skill storage.
        }
        if(r==null||r.t!=t||r.i!=i||r.key!=key||r.next!=tick||!r.armed()||!eligibleNow(a,t,i)
            ||r.fees!=(tick+9)/10||!ScopedNightmareHybridStatus.availablePlain(r,a,MobEffects.SLOW_FALLING)
            ||!budget(a,7-r.fees))return false;
        Vec3 movement=null;
        if(tick>=WINDUP){
            movement=retreat(a,t);if(!room(a,movement))return false;
            a.setYRot(yaw(a,t));a.setYHeadRot(a.getYRot());a.setXRot(BACK_PITCH);
        }
        r.last=r.w.getGameTime();
        var q=new Active(r,tick,movement);ACTIVE.set(q);
        try{
            boolean continues=invoke.getAsBoolean();
            if(!q.entered||!q.paid()||tick>=WINDUP&&(!q.wrote||!q.slow)||!r.armed())return false;
            r.next++;
            return continues&&tick<LAST;
        }finally{ACTIVE.remove();}
    }
    static void finish(Mob a){
        var r=HELD.remove(a);if(r==null)return;
        r.ended=true; // normal/native early termination preserves only already committed valid Slow Falling.
        if(!r.retains())ScopedNightmareHybridStatus.revoke(r);
    }
    private static Active match(LivingEntity a){var q=ACTIVE.get();return q!=null&&q.r.a==a?q:null;}
    public static boolean enter(LivingEntity a,ManasSkillInstance i,int tick,int mode){
        var q=match(a);if(q==null)return true;
        if(q.entered||i!=q.r.i||tick!=q.tick||mode!=0||!q.r.armed())return false;
        q.entered=true;return true;
    }
    public static boolean debit(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier pay){
        var q=match(a);if(q==null)return pay.getAsBoolean();
        var r=q.r;
        if(!q.entered||q.attempted||q.tick%10!=0||i!=r.i||mode!=0||!r.armed()||!budget(r.a,7-r.fees)
            ||q.travel!=null&&!room(r.a,q.travel))return true;
        q.attempted=true;
        var e=TensuraStorages.getExistenceFrom(a);double mp=e.getMagicule(),ap=e.getAura();
        q.charged=!pay.getAsBoolean()&&TensuraStorages.getExistenceFrom(a)==e&&Math.abs(mp-e.getMagicule()-FEE)<1e-6
            &&e.getAura()==ap&&r.armed();
        if(q.charged)r.fees++;
        return !q.charged;
    }
    public static void push(LivingEntity a,float force,Runnable original){
        var q=match(a);if(q==null){original.run();return;}
        if(q.travel==null||!q.entered||!q.paid()||q.pushing||q.wrote||force!=FORCE||!q.r.armed()||!room(q.r.a,q.travel))return;
        q.pushing=true;try{original.run();}finally{q.pushing=false;}
    }
    public static boolean move(LivingEntity a,double x,double y,double z){
        var q=match(a);if(q==null||!q.pushing)return true;
        var actual=new Vec3(x,y,z);
        if(q.wrote||!q.r.armed()||!q.paid()||!Double.isFinite(actual.lengthSqr())||actual.distanceToSqr(q.travel)>.000001||!room(q.r.a,actual))return false;
        q.wrote=true;return true;
    }
    public static boolean slow(LivingEntity a,MobEffectInstance e,BooleanSupplier original){
        var q=match(a);if(q==null)return original.getAsBoolean();
        var r=q.r;
        if(!q.wrote||q.slow||a.getDeltaMovement().distanceToSqr(q.travel)>.000001||!q.paid()||!r.armed()||!e.is(MobEffects.SLOW_FALLING)||!e.isAmbient()||e.isVisible()||!e.showIcon())return false;
        // The status is owned by the exact run, not its current input slot, and can outlive normal release.
        long prev=r.until;r.until=r.w.getGameTime()+41;
        q.slow=ScopedNightmareHybridStatus.plainRefresh(r,a,e,40,0,r::retains,original);
        if(q.slow)RESIDUE.add(r);else r.until=prev;
        return q.slow;
    }
    static void target(net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent e){
        if(!e.isCanceled())invalidate(e.getEntity(),e.getNewAboutToBeSetTarget(),false);
    }
    static void leave(net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent e){invalidate(e.getEntity(),null,true);}
    private static void invalidate(Entity who,Entity next,boolean leave){
        if(!(who.level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        for(var r:HELD.values())if(w==r.w&&(who==r.a&&(leave||next!=r.t)||who==r.t&&(leave||next!=r.a)))r.revoked=true;
        for(var r:RESIDUE)if(w==r.w&&(who==r.a&&(leave||next!=r.t)||who==r.t&&(leave||next!=r.a)))r.revoked=true;
    }
    static void tick(net.neoforged.neoforge.event.tick.ServerTickEvent.Post e){
        var server=e.getServer();
        for(var r:List.copyOf(HELD.values()))if(r.w.getServer()==server&&!r.live()){r.revoked=true;finish(r.a);}
        for(var r:List.copyOf(RESIDUE))if(r.w.getServer()==server&&!r.retains()&&RESIDUE.remove(r))ScopedNightmareHybridStatus.revoke(r);
    }
    static void stop(net.neoforged.neoforge.event.server.ServerStoppedEvent e){
        MinecraftServer server=e.getServer();
        for(var r:List.copyOf(HELD.values()))if(r.w.getServer()==server){r.revoked=true;HELD.remove(r.a,r);}
        for(var r:List.copyOf(RESIDUE))if(r.w.getServer()==server&&RESIDUE.remove(r)){r.revoked=true;ScopedNightmareHybridStatus.dropIf(o->o==r);}
    }
    private ScopedChargedFlight(){}
}
