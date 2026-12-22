package dev.tensura.aci;

import dev.tensura.aci.mixin.ScopedCoreCloudConfigs;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.magic.Magic;
import io.github.manasmods.tensura.ability.magic.spiritual.SpiritualMagic;
import io.github.manasmods.tensura.entity.TensuraProjectile;
import io.github.manasmods.tensura.entity.magic.barrier.HealingRainEntity;
import io.github.manasmods.tensura.entity.magic.field.cloud.MiasmicMistCloud;
import io.github.manasmods.tensura.entity.magic.field.cloud.SleepMistCloud;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import io.github.manasmods.tensura.effect.template.TensuraMobEffectInstance;
import net.minecraft.world.effect.MobEffectInstance;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.race.RaceUtils;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.EnergyHelper;
import java.lang.ref.WeakReference;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;

/** Exact native cloud bodies reuse transient press/release admission and ongoing recipient scope. */
public enum ScopedCoreClouds implements AciApi.Adapter {
    HEAL("healing_rain","aspectual.recovery.HealingRainMagic",100,5000,100,7.5,10),
    CURSE("curse","spiritual.necromancy.CurseMagic",120,10000,400,5,40),
    SLEEP("sleep_mist","aspectual.water.SleepMistMagic",100,5000,300,5,0),
    DUST("crystal_dust","",0,200,200,3,2),
    ANTI_MAGIC("anti_magic_area","aspectual.barrier.AntiMagicAreaMagic",220,20000,1200,10,0),
    ANTI_SHOCK("anti_shock_area","aspectual.barrier.AntiShockAreaMagic",220,15000,2400,7.5,0);
    public static final String DUST_SKILL="com.github.dominickwd04.traddon.ability.skill.intrinsic.CrystalDustSkill";
    public static final String DUST_CLOUD="com.github.dominickwd04.traddon.entity.magic.field.cloud.CrystalDustCloud";
    public interface DustHook {}
    public interface DustField {}
    public static final String RAIN="io.github.manasmods.tensura.ability.magic.aspectual.recovery.HealingRainMagic";
    public static final String MIST="io.github.manasmods.tensura.ability.magic.spiritual.necromancy.CurseMagic";
    public static final String SLEEP_MIST="io.github.manasmods.tensura.ability.magic.aspectual.water.SleepMistMagic";
    public static final String ANTIMAGIC="io.github.manasmods.tensura.ability.magic.aspectual.barrier.AntiMagicAreaMagic";
    public static final String ANTISHOCK="io.github.manasmods.tensura.ability.magic.aspectual.barrier.AntiShockAreaMagic";
    private static final String MARK="tensura_aci_native_core_cloud";
    private static final String ANTI_MARK="tensura_aci_native_anti_area";
    private static final ResourceLocation FIRE_BOLT=ResourceLocation.parse("tensura:fire_bolt");
    boolean antiArea(){return this==ANTI_MAGIC||this==ANTI_SHOCK;}
    static boolean extendedWindup(AciApi.Adapter a,int n){return a instanceof ScopedCoreClouds c&&c.antiArea()&&n==220;}
    private final ResourceLocation id;
    private final String className;
    private final int cast,cost,life;
    private final double radius,baseHit;
    ScopedCoreClouds(String path,String type,int cast,int cost,int life,double radius,double baseHit){
        this.id=ResourceLocation.parse(type.isEmpty()?"traddon:"+path:"tensura:"+path);
        className=type.isEmpty()?DUST_SKILL:"io.github.manasmods.tensura.ability.magic."+type;
        this.cast=cast;this.cost=cost;this.life=life;this.radius=radius;this.baseHit=baseHit;
    }
    private static final class Lease {
        final ScopedCoreClouds lane;
        final WeakReference<Mob> actor, foe;
        final WeakReference<ManasSkillInstance> skill;
        final ServerLevel w;
        final int key;
        final long born;
        WeakReference<TensuraProjectile> body;
        net.minecraft.nbt.CompoundTag sleepProjection;
        WeakReference<MobEffectInstance> ownParalysis;
        BlockPos dustGround;
        boolean pressed, attempted, paid, adding, armed, revoked;
        Lease(ScopedCoreClouds r,Mob a,Mob t,ManasSkillInstance i,int s){
            lane=r;actor=new WeakReference<>(a);foe=new WeakReference<>(t);skill=new WeakReference<>(i);
            w=(ServerLevel)a.level();key=s;born=w.getGameTime();
        }
    }
    private static final WeakHashMap<Mob,Lease> CASTS=new WeakHashMap<>();
    private static final WeakHashMap<Entity,Lease> BODIES=new WeakHashMap<>();
    private static final WeakHashMap<Mob,Long> NEXT=new WeakHashMap<>();
    private static final WeakHashMap<LivingEntity,WeakReference<Entity>> ANTI_RECIPIENTS=new WeakHashMap<>();
    private record AntiWindup(WeakReference<Mob> foe,WeakReference<ManasSkillInstance> slot,long until){}
    private static final WeakHashMap<Mob,AntiWindup> ANTI_WINDUP=new WeakHashMap<>();
    private static final ThreadLocal<Lease> DISPATCH=new ThreadLocal<>();
    private record Antiwriting(Entity body,LivingEntity target,MobEffectInstance instance,Entity actor){}
    private static final ThreadLocal<Antiwriting> ANTI_WRITE=new ThreadLocal<>();
    private static final class DustConfig {
        static final java.lang.reflect.Field MEMORY=resolve();
        private static java.lang.reflect.Field resolve(){
            try{
                if(!NightmareDiscovery.hasDigest("traddon","38def0f47748e11a5d153a9dde57892c53f396a78dff97c9aaebf3ba631ece83"))return null;
                var k=Class.forName(DUST_SKILL,false,ScopedCoreClouds.class.getClassLoader());var f=k.getDeclaredField("CONFIG");
                return f.trySetAccessible()?f:null;
            }catch(ReflectiveOperationException|java.io.IOException|java.security.GeneralSecurityException|RuntimeException|LinkageError no){return null;}
        }
        static boolean exact(){
            try{
                if(MEMORY==null)return false;
                var v=MEMORY.get(null);var k=v.getClass();
                return k.getField("magiculeCost").getDouble(v)==200D&&k.getField("dustRange").getInt(v)==4
                    &&k.getField("dustDamage").getInt(v)==2&&k.getField("dustRadius").getInt(v)==3&&k.getField("dustCooldown").getInt(v)==12;
            }catch(ReflectiveOperationException|RuntimeException|LinkageError no){return false;}
        }
    }
    static ScopedCoreClouds adapter(ManasSkillInstance i){
        if(!Settings.enabled||!Settings.verifiedDefaults||Settings.legacyNativeAdapters
            ||!VerifiedLanes.resistanceProfile()||i==null||i.getModes()!=1)return null;
        for(var r:values())if(r.id.equals(i.getSkillId())&&r.className.equals(i.getSkill().getClass().getName())){
            if(r==DUST)return Settings.crystalDustCloud&&OfflinePackProjectileProfile.matches()&&VerifiedLanes.pinnedCore()
                &&StockCastOwnership.pinnedPair()&&i.getSkill() instanceof DustHook&&DustConfig.MEMORY!=null?r:null;
            if(!(i.getSkill() instanceof Magic))return null;
            if(r.antiArea())return Settings.coreAntiAreas&&OfflinePackProjectileProfile.matches()&&VerifiedLanes.pinnedCore()
                &&StockCastOwnership.pinnedPair()?r:null;
            if(r==SLEEP)return Settings.coreSleepMist&&OfflinePackProjectileProfile.matches()&&VerifiedLanes.pinnedCore()
                &&StockCastOwnership.pinnedPair()?r:null;
            return Settings.scopedCoreClouds?r:null;
        }
        return null;
    }
    private boolean exact(Mob a,ManasSkillInstance i){
        if(this==DUST)return i.getSkill() instanceof io.github.manasmods.tensura.ability.TensuraSkill skill
            &&skill.getMagiculeCost(a,i,0)==200D&&skill.getAuraCost(a,i,0)==0D&&DustConfig.exact();
        if(!(i.getSkill() instanceof Magic m)||m.getCastingTime(i,a)!=cast||m.getMagiculeCost(a,i,0)!=cost||m.getAuraCost(a,i,0)!=0)return false;
        if(this==ANTI_MAGIC){
            var c=ScopedCoreCloudConfigs.AntiMagic.aci$config();
            return c!=null&&c.castTime==cast&&c.magiculeCost==cost&&c.radius==radius&&c.radiusMastered==25
                &&c.duration==life&&c.cooldown==5&&c.cooldownMastered==3;
        }
        if(this==ANTI_SHOCK){
            var c=ScopedCoreCloudConfigs.AntiShock.aci$config();
            return c!=null&&c.castTime==cast&&c.magiculeCost==cost&&c.radius==radius&&c.radiusMastered==15
                &&c.duration==life&&c.durationMastered==3600&&c.antiShockDamage==1F&&c.cooldown==5&&c.cooldownMastered==3;
        }
        if(this==HEAL){
            var c=ScopedCoreCloudConfigs.Rain.aci$config();
            return c.castTime==cast&&c.magiculeCost==cost&&c.radius==radius&&c.hpHeal==baseHit&&c.hpHealMastered==20
                &&c.hpHealPercentage==.05f&&c.duration==life&&c.cooldown==5&&c.cooldownMastered==3;
        }
        if(this==SLEEP){
            var c=ScopedCoreCloudConfigs.Sleep.aci$config();
            return c.castTime==cast&&c.magiculeCost==cost&&c.mistRadius==radius&&c.mistDuration==life
                &&c.mistDurationMastered==500&&c.mistLevel==2;
        }
        var c=ScopedCoreCloudConfigs.Mist.aci$config();
        if(!(m instanceof SpiritualMagic sp))return false;
        var spirit=TensuraStorages.getSpiritFrom(a);
        var grade=spirit==null?null:spirit.getSpiritLevel(sp.getElemental());
        return grade!=null&&grade.compareTo(sp.getLevel())>=0&&c.castTime==cast&&c.magiculeCost==cost
            &&c.mistRadius==radius&&c.mistInterval==40&&c.mistDamage==baseHit&&c.mistDamageMastered==60
            &&c.curseLevel==1&&c.curseLevelMastered==2&&c.curseDuration==600&&c.mistDuration==life;
    }
    private static boolean live(ScopedCoreClouds r,Mob a,Mob t,ManasSkillInstance i){
        if(r==null||a==null||t==null||adapter(i)!=r
            ||!(r==HEAL||r==SLEEP||r==DUST||r.antiArea()?a.getClass()==GoblinEntity.class&&t.getClass()==Zombie.class
                :a.getClass()==Zombie.class&&t.getClass()==GoblinEntity.class&&!RaceUtils.isUndead(t))
            ||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()||t.level()!=w
            ||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t||a.getTarget()!=t||t.getTarget()!=a
            ||!a.isAlive()||!t.isAlive()||a.isRemoved()||t.isRemoved()||!a.canAttack(t)||!t.canAttack(a)
            ||a.isBaby()||t.isBaby()||a.isNoAi()||t.isNoAi()||a.isPassenger()||t.isPassenger()||a.isVehicle()||t.isVehicle()
            ||a.isUsingItem()||a.isSleeping()||a.isShiftKeyDown()||a.isInLiquid()||t.isInLiquid()
            ||!Combat.eligibleBaseDelayedAttack(a,t)||StockCastOwnership.blocksAci(a)||NativeOrigins.changing(a)||NativeOrigins.changing(t)
            ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)||!NativeOwnership.singleOwnerLane(a,t,null)
            ||SerpentLance.summoned(a)||SerpentLance.summoned(t)||w.getNearestPlayer(a,64)!=null||w.getNearestPlayer(t,64)!=null
            ||!a.hasLineOfSight(t)||a.distanceToSqr(t)>10*10||t.isInvulnerable()
            ||i.isTemporarySkill()||i.isSubInstance()||i.shouldRemove()||i.isToggled()||i.getMastery()<0||i.isMastered(a)
            ||!i.canInteractSkill(a)||!r.exact(a,i))return false;
        var book=SkillAPI.getSkillsFrom(a);
        return book!=null&&book.getSkill(r.id).orElse(null)==i;
    }
    private static boolean area(ServerLevel w,Entity source,double r){
        AABB b=source.getBoundingBox().inflate(r+1);
        return w.getWorldBorder().isWithinBounds(b)&&w.hasChunksAt(BlockPos.containing(b.minX,b.minY,b.minZ),BlockPos.containing(b.maxX,b.maxY,b.maxZ));
    }
    private static boolean reserve(Mob a,ScopedCoreClouds r){
        var x=TensuraStorages.getExistenceFrom(a);double max=EnergyHelper.getMaxMagicule(a);
        return x!=null&&Double.isFinite(max)&&max>0&&Double.isFinite(x.getMagicule())&&Double.isFinite(x.getAura())
            &&x.getMagicule()>=r.cost+Math.max(1,max*.1)&&x.getAura()>=0;
    }
    private boolean useful(Mob a,Mob t){
        if(!area((ServerLevel)a.level(),a,radius)||!a.onGround()||!t.onGround())return false;
        if(this==HEAL)return a.getHealth()>1&&a.getHealth()<a.getMaxHealth()*.65f;
        if(this==ANTI_MAGIC){
            var s=SkillAPI.getSkillsFrom(t);var bolt=s==null?null:s.getSkill(FIRE_BOLT).orElse(null);
            return bolt!=null&&bolt.getSkill() instanceof io.github.manasmods.tensura.ability.magic.aspectual.AspectualMagic
                &&!bolt.isMastered(t)&&!bolt.shouldRemove()&&t.getEffect(antiType(this))==null
                &&a.distanceToSqr(t)<=64;
        }
        if(this==ANTI_SHOCK)return a.getHealth()>.25F*a.getMaxHealth()&&a.getHealth()<=.85F*a.getMaxHealth()
            &&a.getEffect(antiType(this))==null&&a.distanceToSqr(t)<=36;
        if(this==DUST)return a.distanceToSqr(t)<=12.25D&&Math.abs(a.getY()-t.getY())<.6D
            &&!RaceUtils.isSpiritual(t)&&!t.hasEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN);
        if(this==SLEEP&&t.hasEffect(TensuraMobEffects.getReference(TensuraMobEffects.PARALYSIS)))return false;
        return t.distanceToSqr(a.getX(),a.getY()+1,a.getZ())<16&&Math.abs(a.getY()-t.getY())<.6;
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        var r=adapter(i);
        if(r==null||!(a.getTarget() instanceof Mob t)||!live(r,a,t,i)||!r.useful(a,t)||CASTS.containsKey(a)
            ||a.level().getGameTime()<NEXT.getOrDefault(a,0L)||i.onCoolDown(0)||!i.canActivateSkill(a,0)||!reserve(a,r))return false;
        var w=(ServerLevel)a.level();
        return w.getEntitiesOfClass(TensuraProjectile.class,a.getBoundingBox().inflate(20),
            p->p.getOwner()==a&&(p instanceof HealingRainEntity||p instanceof MiasmicMistCloud||r==SLEEP&&p instanceof SleepMistCloud||r==DUST&&p instanceof DustField||r.antiArea()&&antiClass(p))).isEmpty();
    }
    public AciApi.Role role(){return this==HEAL?AciApi.Role.HEAL:this==ANTI_SHOCK?AciApi.Role.BUFF:this==SLEEP||this==DUST||this==ANTI_MAGIC?AciApi.Role.CONTROL:AciApi.Role.DAMAGE;}
    public int mode(){return 0;}
    public double priority(){return this==HEAL?72:62;}
    public double range(Mob a,ManasSkillInstance i){return this==HEAL?10:this==ANTI_MAGIC?8:this==ANTI_SHOCK?6:4;}
    public boolean pressed(){return this==DUST;}
    public boolean defensive(){return this==ANTI_SHOCK;}
    public int castTicks(Mob a,ManasSkillInstance i){return cast;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return this==HEAL||this==ANTI_SHOCK?a:a.getTarget();}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return select(a,i)==t&&candidate(a,i);}
    static boolean aim(Mob a,LivingEntity t,ManasSkillInstance i){
        var r=adapter(i);if(r==null||!r.eligible(a,t,i))return false;
        if(r!=DUST)return true;
        var b=ground(a,(Mob)t);if(b==null)return false;
        a.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES,net.minecraft.world.phys.Vec3.atCenterOf(b).add(0,.495,0));
        a.setYHeadRot(a.getYRot());return dustRay(a,b);
    }
    private static BlockPos ground(Mob a,Mob t){
        if(!(a.level() instanceof ServerLevel w))return null;
        var b=t.blockPosition().below();
        return w.hasChunkAt(b)&&w.getFluidState(b).isEmpty()&&w.getFluidState(b.above()).isEmpty()
            &&w.getBlockState(b).isFaceSturdy(w,b,net.minecraft.core.Direction.UP)
            &&w.getBlockState(b.above()).isAir()?b:null;
    }
    private static boolean dustRay(LivingEntity a,BlockPos expected){
        if(!(a.level() instanceof ServerLevel w))return false;
        var start=a.getEyePosition();var end=start.add(a.getViewVector(1F).scale(4D));
        if(!w.hasChunksAt(BlockPos.containing(Math.min(start.x,end.x),Math.min(start.y,end.y),Math.min(start.z,end.z)),
                          BlockPos.containing(Math.max(start.x,end.x),Math.max(start.y,end.y),Math.max(start.z,end.z))))return false;
        var result=io.github.manasmods.tensura.util.ObjectSelectionHelper.getPlayerPOVHitResult(w,a,net.minecraft.world.level.ClipContext.Fluid.NONE,4D);
        return result.getType()==net.minecraft.world.phys.HitResult.Type.BLOCK&&result.getBlockPos().equals(expected);
    }
    static boolean pressDust(Mob a,LivingEntity target,ManasSkillInstance i,int key,BooleanSupplier original){
        if(DISPATCH.get()!=null||adapter(i)!=DUST||!(target instanceof Mob foe)||!aim(a,target,i))return false;
        var d=new Lease(DUST,a,foe,i,key);d.dustGround=ground(a,foe);if(!canCommit(d,true)||d.dustGround==null)return false;
        DISPATCH.set(d);boolean ok=false;
        try{
            var result=original.getAsBoolean();var b=d.body==null?null:d.body.get();
            ok=result&&d.paid&&d.pressed&&!d.revoked&&b!=null&&!b.isRemoved()&&deref(d,b)&&i.getCoolDown(0)==12&&live(DUST,a,foe,i);
            if(ok){d.armed=true;CASTS.put(a,d);}
            return ok;
        }catch(Declined stopped){return false;}finally{
            DISPATCH.remove();if(d.paid)NEXT.put(a,d.born+(ok?d.lane.life+20:60));
            if(!ok){d.revoked=true;var b=d.body==null?null:d.body.get();if(b!=null)b.discard();}
        }
    }
    private static final class Declined extends RuntimeException{Declined(){super(null,null,false,false);}}
    public static boolean dustEntry(LivingEntity a,ManasSkillInstance i,int key,int mode){
        var d=DISPATCH.get();if(d==null||d.actor.get()!=a)return true;
        if(d.lane!=DUST||d.skill.get()!=i||d.key!=key||mode!=0||d.pressed||!canCommit(d,true)||!dustRay(a,d.dustGround))return false;
        d.pressed=true;return true;
    }
    public static net.minecraft.world.phys.BlockHitResult dustPick(Level w,Entity e,double reach,
            net.minecraft.world.level.ClipContext.Fluid fluid,net.minecraft.world.phys.BlockHitResult picked){
        var d=DISPATCH.get();if(d==null||d.actor.get()!=e)return picked;
        var a=d.actor.get();var i=d.skill.get();
        if(d.lane!=DUST||w!=d.w||reach!=4D||fluid!=net.minecraft.world.level.ClipContext.Fluid.NONE
            ||!d.pressed||d.attempted||picked.getType()!=net.minecraft.world.phys.HitResult.Type.BLOCK
            ||!picked.getBlockPos().equals(d.dustGround)||!canCommit(d,true))throw new Declined();
        d.attempted=true;var ep=TensuraStorages.getExistenceFrom(a);double before=ep.getMagicule(),ap=ep.getAura();
        // This pinned press has advertised cost but no provider debit. Invoke the real compatibility helper exactly once.
        if(EnergyHelper.isOutOfEnergy(a,i,0))throw new Declined();
        d.paid=ep==TensuraStorages.getExistenceFrom(a)&&Math.abs(before-ep.getMagicule()-200D)<=1e-5&&ep.getAura()==ap;
        if(!d.paid||!canCommit(d,false))throw new Declined();
        return picked;
    }
    private static boolean canCommit(Lease d,boolean payable){
        var a=d.actor.get();var t=d.foe.get();var i=d.skill.get();
        if(d.revoked||!live(d.lane,a,t,i)||a.level()!=d.w||!d.lane.useful(a,t)||!antiWindupCurrent(a,i,d.lane))return false;
        if(payable&&d.lane.antiArea()&&i.getSkill() instanceof io.github.manasmods.tensura.ability.magic.aspectual.AspectualMagic nativeSpell
            &&nativeSpell.isCastingBlocked(i,a))return false;
        var slots=TensuraStorages.getAbilityFrom(a);
        return slots!=null&&slots.isAbilityInActivePreset(d.key,i.getSkill(),0)&&(!payable||candidate(a,i));
    }
    static void antiWindup(Mob a,LivingEntity enemy,ManasSkillInstance i,AciApi.Adapter route){
        if(route instanceof ScopedCoreClouds ro&&ro.antiArea()&&enemy instanceof Mob foe&&a.getTarget()==foe&&foe.getTarget()==a)
            ANTI_WINDUP.put(a,new AntiWindup(new WeakReference<>(foe),new WeakReference<>(i),a.level().getGameTime()+224));
    }
    static boolean antiWindupCurrent(Mob a,ManasSkillInstance i,AciApi.Adapter route){
        if(!(route instanceof ScopedCoreClouds ro)||!ro.antiArea())return true;
        var match=ANTI_WINDUP.get(a);var foe=match==null?null:match.foe().get();
        return foe!=null&&a.getTarget()==foe&&foe.getTarget()==a&&match.slot().get()==i&&a.level().getGameTime()<=match.until();
    }
    static void finishAntiWindup(Mob a,AciApi.Adapter route){
        if(route instanceof ScopedCoreClouds ro&&ro.antiArea())ANTI_WINDUP.remove(a);
    }
    static boolean release(Mob a,LivingEntity target,ManasSkillInstance i,int key,Runnable original){
        if(DISPATCH.get()!=null||adapter(i)==DUST||!aim(a,target,i)||!(a.getTarget() instanceof Mob t))return false;
        var l=new Lease(adapter(i),a,t,i,key);
        if(!canCommit(l,true))return false;
        DISPATCH.set(l);boolean ok=false;
        try{
            original.run();
            var b=l.body==null?null:l.body.get();
            ok=l.pressed&&l.paid&&!l.revoked&&b!=null&&!b.isRemoved()&&deref(l,b)&&live(l.lane,a,t,i)&&(!l.lane.antiArea()||i.getCoolDown(0)==5);
            if(ok){l.armed=true;CASTS.put(a,l);}
            return ok;
        }catch(Declined stopped){if(l.lane.antiArea())return false;throw stopped;}finally{
            DISPATCH.remove();
            if(l.paid)NEXT.put(a,l.born+(ok?l.lane.life+20:60));
            if(!ok){l.revoked=true;var b=l.body==null?null:l.body.get();if(b!=null)b.discard();}
        }
    }
    public static boolean entry(LivingEntity a,ManasSkillInstance i,int held,int key,int mode){
        var d=DISPATCH.get();
        if(d==null||d.actor.get()!=a)return true;
        if(d.pressed||d.skill.get()!=i||d.key!=key||mode!=0||held<d.lane.cast||held>d.lane.cast+2||!canCommit(d,true))return false;
        d.pressed=true;
        if(d.lane==SLEEP)return true; // This sibling already pays inside its native release.
        var x=TensuraStorages.getExistenceFrom(a);
        double before=x.getMagicule(),aura=x.getAura();
        // Exact native release/field/hit never collects the configured fee. Pay once using the real helper.
        if(EnergyHelper.isOutOfEnergy(a,i,mode))return false;
        d.paid=true;
        return x==TensuraStorages.getExistenceFrom(a)&&Math.abs(before-x.getMagicule()-d.lane.cost)<=1.e-5&&aura==x.getAura()&&canCommit(d,false);
    }
    public static boolean sleepPayment(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier original){
        var d=DISPATCH.get();if(d==null||d.actor.get()!=a)return original.getAsBoolean();
        if(d.lane!=SLEEP||!d.pressed||d.attempted||d.skill.get()!=i||mode!=0||!canCommit(d,true))return true;
        var ep=TensuraStorages.getExistenceFrom(a);d.attempted=true;
        double mp=ep.getMagicule(),ap=ep.getAura();
        if(original.getAsBoolean())return true;
        d.paid=ep==TensuraStorages.getExistenceFrom(a)&&Math.abs(mp-ep.getMagicule()-d.lane.cost)<=1e-5&&ap==ep.getAura();
        return !d.paid||!canCommit(d,false);
    }
    public static boolean weave(Entity e,Level w,LivingEntity a,ManasSkillInstance i,BooleanSupplier original){
        var d=DISPATCH.get();if(d==null||d.actor.get()!=a)return original.getAsBoolean();
        if(!d.paid||d.adding||d.body!=null||w!=d.w||d.skill.get()!=i||!canCommit(d,false)
            ||!(e instanceof TensuraProjectile b)||b.getOwner()!=a||!ProjectedNativeSkill.definition(b.getSkill(),i)
            ||b.getMode()!=0||b.getLife()!=d.lane.life||b.getSize()!=d.lane.radius||b.getDamage()!=d.lane.baseHit
            ||b.getMpCost()!=d.lane.cost||b.getApCost()!=0||b.getSecondaryDamage()!=0||b.getBurnTicks()!=0
            ||!(d.lane==HEAL?b.getClass()==HealingRainEntity.class&&((HealingRainEntity)b).getPercentageHeal()==0
               :d.lane==DUST?dustBody(b,d)
               :d.lane.antiArea()?a instanceof Mob actor&&antiBody(b,d,actor,tgt(d))
               :d.lane==SLEEP?b.getClass()==SleepMistCloud.class&&((SleepMistCloud)b).getHeight()==1
                    &&((SleepMistCloud)b).getTickEachHit()==20&&b.getMobEffect()!=null
                    &&b.getMobEffect().is(TensuraMobEffects.getReference(TensuraMobEffects.PARALYSIS))
                    &&b.getMobEffect().getDuration()==300&&b.getMobEffect().getAmplifier()==2
               :b.getClass()==MiasmicMistCloud.class&&((MiasmicMistCloud)b).getHeight()==1&&((MiasmicMistCloud)b).getTickEachHit()==40
                    &&b.getMobEffect()!=null&&b.getMobEffect().getDuration()==600&&b.getMobEffect().getAmplifier()==0)
            ||!area(d.w,e,d.lane.radius))return false;
        if(d.lane==SLEEP&&(d.sleepProjection=ProjectedNativeSkill.seal(b,i))==null)return false;
        b.getPersistentData().putBoolean(MARK,true);d.body=new WeakReference<>(b);d.adding=true;BODIES.put(b,d);
        boolean ok=false;
        try{ok=original.getAsBoolean()&&deref(d,b)&&!b.isRemoved();return ok;}
        finally{d.adding=false;if(!ok){d.revoked=true;BODIES.remove(b);b.discard();}}
    }
    public static boolean dustSpawn(Entity e,Level w,LivingEntity a,ManasSkillInstance i,BooleanSupplier original){
        var d=DISPATCH.get();if(d==null||d.actor.get()!=a)return original.getAsBoolean();
        if(d.lane!=DUST||!weave(e,w,a,i,original))throw new Declined();
        return true;
    }
    private static boolean dustBody(TensuraProjectile e,Lease d){
        return e instanceof DustField&&DUST_CLOUD.equals(e.getClass().getName())
            &&e instanceof io.github.manasmods.tensura.entity.magic.field.cloud.AreaCloud field
            &&field.getHeight()==1&&field.getTickEachHit()==20&&e.getMobEffect()==null
            &&e.position().equals(net.minecraft.world.phys.Vec3.atBottomCenterOf(d.dustGround.above()))
            &&e.getBoundingBox().intersects(d.foe.get().getBoundingBox());
    }
    private static Mob tgt(Lease d){return d.foe.get();}
    public static boolean antiClass(Entity b){
        return b.getClass()==io.github.manasmods.tensura.entity.magic.barrier.AntiMagicAreaEntity.class
            ||b.getClass()==io.github.manasmods.tensura.entity.magic.barrier.AntiShockAreaEntity.class;
    }
    public static boolean markedAnti(Entity b){return marked(b)&&antiClass(b);}
    private static boolean antiBody(TensuraProjectile b,Lease d,Mob a,Mob foe){
        var expected=d.lane==ANTI_MAGIC?io.github.manasmods.tensura.entity.magic.barrier.AntiMagicAreaEntity.class
            :io.github.manasmods.tensura.entity.magic.barrier.AntiShockAreaEntity.class;
        return b.getClass()==expected&&b instanceof io.github.manasmods.tensura.entity.magic.barrier.BarrierEntity barrier
            &&barrier.getTickEachHit()==20&&!barrier.isFollowOwner()
            &&b.getMobEffect()==null&&b.getAge()==0
            &&b.position().equals(new net.minecraft.world.phys.Vec3(a.getX(),a.getY()-d.lane.radius,a.getZ()))
            &&foe!=null&&b.getBoundingBox().intersects((d.lane==ANTI_MAGIC?foe:a).getBoundingBox());
    }
    public static boolean antiWeave(Entity b,Level w,LivingEntity a,ManasSkillInstance i,BooleanSupplier original){
        var d=DISPATCH.get();
        if(d==null||d.actor.get()!=a)return original.getAsBoolean();
        if(!d.lane.antiArea()||!weave(b,w,a,i,original))throw new Declined();
        return true;
    }
    private static net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect> antiType(ScopedCoreClouds r){
        return TensuraMobEffects.getReference(r==ANTI_MAGIC?TensuraMobEffects.ANTI_MAGIC:TensuraMobEffects.ANTI_SHOCK);
    }
    private static TensuraMobEffectInstance nativeStatus(MobEffectInstance e){return (TensuraMobEffectInstance)(Object)e;}
    private static boolean antiMarked(MobEffectInstance e){
        return e!=null&&nativeStatus(e).tensura$getTag()!=null&&nativeStatus(e).tensura$getTag().hasUUID(ANTI_MARK);
    }
    public static boolean antiStatus(Entity b,LivingEntity target,MobEffectInstance effect,Entity owner,BooleanSupplier original){
        if(!markedAnti(b))return original.getAsBoolean();
        var d=BODIES.get(b);if(d==null||!d.lane.antiArea()||!allow(b,target)||owner!=d.actor.get()
            ||!effect.is(antiType(d.lane))||effect.getAmplifier()!=0||effect.getDuration()!=25
            ||!b.getBoundingBox().intersects(target.getBoundingBox()))return false;
        var old=target.getEffect(antiType(d.lane));
        if(old!=null&&(!antiMarked(old)||!nativeStatus(old).tensura$getTag().getUUID(ANTI_MARK).equals(b.getUUID())
            ||d.ownParalysis==null||d.ownParalysis.get()!=old))return false;
        if(ANTI_WRITE.get()!=null)return false;
        nativeStatus(effect).tensura$getOrCreateTag().putUUID(ANTI_MARK,b.getUUID());
        // Prebind the exact recipient before dispatch so reentrant native checks never see an unscoped effect.
        ANTI_RECIPIENTS.put(target,new WeakReference<>(b));
        boolean ok;ANTI_WRITE.set(new Antiwriting(b,target,effect,owner));
        try{ok=original.getAsBoolean();}finally{ANTI_WRITE.remove();}
        var current=target.getEffect(antiType(d.lane));
        if(antiMarked(current)&&nativeStatus(current).tensura$getTag().getUUID(ANTI_MARK).equals(b.getUUID()))
            d.ownParalysis=new WeakReference<>(current);
        return ok;
    }
    public static boolean antiWrite(LivingEntity target,MobEffectInstance effect,Entity source){
        if(!antiMarked(effect))return true;
        var live=ANTI_WRITE.get();
        return live!=null&&live.target()==target&&live.instance()==effect&&live.actor()==source&&allow(live.body(),target)
            &&live.body().getBoundingBox().intersects(target.getBoundingBox());
    }
    public static boolean antiNativeMagic(LivingEntity target,MobEffectInstance effect){
        return !antiMarked(effect)||!effect.is(antiType(ANTI_MAGIC))||antiEffectAuthority(target,effect,null);
    }
    public record AntiMerge(java.util.UUID previous,int duration,int amp){}
    public static AntiMerge antiBeforeMerge(MobEffectInstance current){
        return antiMarked(current)?new AntiMerge(nativeStatus(current).tensura$getTag().getUUID(ANTI_MARK),current.getDuration(),current.getAmplifier()):null;
    }
    public static void antiAfterMerge(MobEffectInstance current,MobEffectInstance incoming,AntiMerge before){
        if(before==null||!current.getEffect().equals(incoming.getEffect()))return;
        var isVisible=incoming.getAmplifier()>before.amp()
            ||incoming.getAmplifier()==before.amp()&&(incoming.isInfiniteDuration()||incoming.getDuration()>before.duration());
        var tag=nativeStatus(current).tensura$getTag();
        var copy=tag==null?new net.minecraft.nbt.CompoundTag():tag.copy();
        var next=antiMarked(incoming)?nativeStatus(incoming).tensura$getTag().getUUID(ANTI_MARK):null;
        if(isVisible){if(next==null)copy.remove(ANTI_MARK);else copy.putUUID(ANTI_MARK,next);}
        else copy.putUUID(ANTI_MARK,before.previous());
        nativeStatus(current).tensura$setTag(copy);
    }
    public static boolean antiEffectAuthority(LivingEntity recipient,MobEffectInstance effect,
            net.minecraft.world.damagesource.DamageSource source){
        if(!antiMarked(effect))return true;
        var ref=ANTI_RECIPIENTS.get(recipient);var b=ref==null?null:ref.get();
        var d=b==null?null:BODIES.get(b);
        if(d==null||!d.lane.antiArea()||!effect.is(antiType(d.lane))
            ||!nativeStatus(effect).tensura$getTag().getUUID(ANTI_MARK).equals(b.getUUID())
            ||effect.getAmplifier()!=0||effect.getDuration()>25
            ||!b.getBoundingBox().intersects(recipient.getBoundingBox())||!allow(b,recipient))return false;
        if(d.lane==ANTI_MAGIC)return source==null;
        var t=d.foe.get();
        return source!=null&&source.getEntity()==t&&source.getDirectEntity()==t
            &&source.is(net.minecraft.world.damagesource.DamageTypes.MOB_ATTACK);
    }
    private static boolean deref(Lease d,Entity b){return b.level()==d.w&&d.w.getEntity(b.getUUID())==b;}
    public static boolean marked(Entity b){return b instanceof TensuraProjectile&&b.level() instanceof ServerLevel&&b.getPersistentData().getBoolean(MARK);}
    public static boolean behavior(Entity b){
        if(!marked(b))return true;
        var d=BODIES.get(b);if(d==null||d.revoked||!d.armed||!deref(d,b)||b.isRemoved())return false;
        var a=d.actor.get();var t=d.foe.get();var i=d.skill.get();
        if(a==null||t==null||CASTS.get(a)!=d||((TensuraProjectile)b).getOwner()!=a||d.w.getGameTime()-d.born>d.lane.life+1
            ||!live(d.lane,a,t,i)||!area(d.w,b,d.lane.radius)
            ||d.lane==SLEEP&&!ProjectedNativeSkill.matches((TensuraProjectile)b,i,d.sleepProjection)){d.revoked=true;return false;}
        return true;
    }
    public static boolean allow(Entity b,Entity target){
        if(!marked(b))return true;
        var d=BODIES.get(b);
        return d!=null&&target==(d.lane==HEAL||d.lane==ANTI_SHOCK?d.actor.get():d.foe.get())&&behavior(b);
    }
    public static boolean sleepStatus(Entity b,LivingEntity target,BooleanSupplier original){
        if(!marked(b)||!(b instanceof SleepMistCloud))return original.getAsBoolean();
        var d=BODIES.get(b);if(d==null||d.lane!=SLEEP||!allow(b,target))return false;
        var type=TensuraMobEffects.getReference(TensuraMobEffects.PARALYSIS);
        var prior=target.getEffect(type);
        if(prior!=null&&(d.ownParalysis==null||d.ownParalysis.get()!=prior||!ownParalysis(d,prior)))return false;
        boolean ok=original.getAsBoolean();
        var now=target.getEffect(type);
        if(ok&&now!=null&&ownParalysis(d,now))d.ownParalysis=new WeakReference<>(now);
        return ok;
    }
    private static boolean ownParalysis(Lease d,MobEffectInstance e){
        var source=(TensuraMobEffectInstance)(Object)e;var slot=source.tensura$getSourceAbility();var i=d.skill.get();var a=d.actor.get();
        return slot!=null&&i!=null&&a!=null&&slot.getSkill()==i.getSkill()&&slot.getMode()==0
            &&e.getAmplifier()==2&&e.getDuration()<=300&&a.getUUID().equals(source.tensura$getSource());
    }
    public static boolean dustSlow(Entity b,LivingEntity t,MobEffectInstance effect,Entity a,BooleanSupplier original){
        if(!marked(b))return original.getAsBoolean();
        var d=BODIES.get(b);var type=net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN;
        if(d==null||d.lane!=DUST||a!=d.actor.get()||!allow(b,t)||!effect.is(type)||effect.getAmplifier()!=0||effect.getDuration()!=300)return false;
        // Vanilla Slowness has no durable contributor lease; never refresh or overwrite another visible instance.
        return t.getEffect(type)==null&&original.getAsBoolean();
    }
    private static boolean changes(Lease d,LivingChangeTargetEvent e){
        var a=d.actor.get();var t=d.foe.get();
        return e.getEntity()==a&&e.getNewAboutToBeSetTarget()!=t||e.getEntity()==t&&e.getNewAboutToBeSetTarget()!=a;
    }
    static void target(LivingChangeTargetEvent e){
        if(e.isCanceled())return;
        var d=DISPATCH.get();if(d!=null&&changes(d,e))d.revoked=true;
        for(var q:CASTS.values())if(changes(q,e))q.revoked=true;
        ANTI_WINDUP.entrySet().removeIf(entry->{
            var caster=entry.getKey();var foe=entry.getValue().foe().get();
            return caster==null||foe==null||e.getEntity()==caster&&e.getNewAboutToBeSetTarget()!=foe
                ||e.getEntity()==foe&&e.getNewAboutToBeSetTarget()!=caster;
        });
    }
    static void leave(EntityLeaveLevelEvent e){
        var entity=e.getEntity();var b=BODIES.remove(entity);
        if(b!=null){
            if(b.lane.antiArea()){
                var recipient=b.lane==ANTI_SHOCK?b.actor.get():b.foe.get();
                var bound=recipient==null?null:ANTI_RECIPIENTS.get(recipient);
                if(bound!=null&&bound.get()==entity)ANTI_RECIPIENTS.remove(recipient);
            }
            b.revoked=true;var a=b.actor.get();
            if(a!=null&&CASTS.get(a)==b)CASTS.remove(a);
        }else if(entity instanceof Mob m){
            ANTI_WINDUP.entrySet().removeIf(e2->e2.getKey()==m||e2.getValue().foe().get()==m);
            var own=CASTS.remove(m);if(own!=null)own.revoked=true;
            for(var q:CASTS.values())if(q.foe.get()==m)q.revoked=true;
        }
    }
}
