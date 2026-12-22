package dev.tensura.aci;

import com.github.hvnbael.trnightmare.config.ability.magic.NightmareSummoningMagicConfig;
import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.manascore.skill.impl.TickingSkill;
import io.github.manasmods.tensura.ability.magic.Magic;
import io.github.manasmods.tensura.config.ability.magic.SummoningMagicConfig;
import io.github.manasmods.tensura.entity.monster.BasiliskEntity;
import io.github.manasmods.tensura.entity.human.undead.ZombieHumanoidEntity;
import io.github.manasmods.tensura.entity.monster.GreaterDaemonEntity;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.entity.monster.HoundDogEntity;
import io.github.manasmods.tensura.entity.monster.PegasusEntity;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.EnergyHelper;
import io.github.manasmods.tensura.util.ObjectSelectionHelper;
import io.github.manasmods.tensura.util.SubordinateHelper;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/** Native two-phase SummoningMagic. Pegasus is the first exact NPC-owned branch. */
public final class ScopedNativeSummons implements AciApi.Adapter {
    public interface Woven {}
    public static final String PEGASUS="com.github.hvnbael.trnightmare.ability.magic.summoning.SummonPegasusMagic";
    public static final String BASILISK_SKILL="io.github.manasmods.tensura.ability.magic.summon.SummonBasiliskMagic";
    public static final String AQUA_FROG_SKILL=ScopedNativeAquaFrog.SKILL;
    public static final String HOUND_SKILL="io.github.manasmods.tensura.ability.magic.summon.SummonHoundDogMagic";
    static final ScopedNativeSummons INPUT=new ScopedNativeSummons("trnightmare:summon_pegasus",PEGASUS,PegasusEntity.class,50D,1.15D,2.6D);
    static final ScopedNativeSummons BASILISK=new ScopedNativeSummons("tensura:summon_basilisk",BASILISK_SKILL,BasiliskEntity.class,500D,1.25D,2.75D);
    static final ScopedNativeSummons HOUND=new ScopedNativeSummons("tensura:summon_hound_dog",HOUND_SKILL,HoundDogEntity.class,50D,1.15D,2.6D);
    static final ScopedNativeSummons AQUA_FROG=new ScopedNativeSummons("tensura:summon_medium_elemental",AQUA_FROG_SKILL,io.github.manasmods.tensura.entity.monster.AquaFrogEntity.class,500D,1.35D,2.8D);
    static final ScopedNativeSummons LESSER_UNDEAD=new ScopedNativeSummons("tensura:create_lesser_undead",ScopedNativeUndead.LESSER,ZombieHumanoidEntity.class,800D,.301D,1.801D);
    static final ScopedNativeSummons GREATER_UNDEAD=new ScopedNativeSummons("tensura:create_greater_undead",ScopedNativeUndead.GREATER,ZombieHumanoidEntity.class,8000D,.301D,1.801D);
    private static final String MARK="tensura_aci_scoped_native_pegasus", UUID_KEY="SummonUUID";
    private final ResourceLocation id;
    private final String provider;
    private final Class<? extends TamableAnimal> bodyKind;
    private final double fee,width,height;
    private static final int WINDUP=100,END=WINDUP+40,DURATION=600,CD=600,MASTERED_CD=300;
    private boolean undead(){return this==LESSER_UNDEAD||this==GREATER_UNDEAD;}
    private int windup(){return this==LESSER_UNDEAD?80:this==GREATER_UNDEAD?120:WINDUP;}
    private int end(){return windup()+40;}
    private int lifetime(){return undead()?300:DURATION;}
    private int cooldown(boolean mastered){return undead()?(mastered?5:10):(mastered?MASTERED_CD:CD);}
    static int maxHoldTicks(AciApi.Adapter a){return ((ScopedNativeSummons)a).end()+4;}
    private static final Map<Mob,Cast> CASTS=new WeakHashMap<>();
    private static final Map<TamableAnimal,Cast> BODIES=new WeakHashMap<>();
    private static final Map<Mob,Long> NEXT=new WeakHashMap<>();
    private static final ThreadLocal<Cast> CURRENT=new ThreadLocal<>();
    private static final class Declined extends RuntimeException {Declined(){super(null,null,false,false);}}
    private static final class Profile {
        static final boolean MATCH=OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11);
    }
    private static final class Cast {
        final Mob a,t;final ManasSkillInstance i;final ServerLevel w;final int key,preset;
        final ScopedNativeSummons lane;
        io.github.manasmods.tensura.storage.ability.AbilitySlot carrier;
        final Vec3 origin;final CompoundTag tag=new CompoundTag();final long started;
        TickingSkill held;TamableAnimal body;int step=-1,rises;
        boolean entered,plan,attempted,paid,enabled,cooldown,armed,retired,nativeContact,undeadPost,swordBroken;
        ZombieHumanoidEntity swordBody;
        ItemStack sword;
        long swordContact=-1L;
        Cast(Mob a,Mob t,ManasSkillInstance i,int key,Vec3 p,ServerLevel w,ScopedNativeSummons lane){
            this.a=a;this.t=t;this.i=i;this.key=key;this.w=w;this.origin=p;this.lane=lane;started=w.getGameTime();
            var s=TensuraStorages.getAbilityFrom(a);preset=s.getActivePreset();carrier=s.getAbilitySlots(preset()).get(key);
        }
        int preset(){return preset;}
    }
    private boolean configured(){
        if(undead())return ScopedNativeUndead.configured(this==GREATER_UNDEAD);
        if(this==INPUT){
            var x=ConfigRegistry.getConfig(NightmareSummoningMagicConfig.class);var p=x==null?null:x.Pegasus;
            return p!=null&&p.castTime==WINDUP&&p.castTimeMastered==60&&p.magiculeCost==fee&&p.magiculeCostSecond==10D
                &&p.summonDuration==DURATION&&p.cooldown==CD&&p.cooldownMastered==MASTERED_CD;
        }
        var x=ConfigRegistry.getConfig(SummoningMagicConfig.class);
        if(this==AQUA_FROG){
            var p=x==null?null:x.SummonMediumElemental;
            return p!=null&&p.castTime==WINDUP&&p.castTimeMastered==60&&p.magiculeCost==fee&&p.magiculeCostSecond==50D
                &&p.spiritDuration==DURATION&&p.cooldown==CD&&p.cooldownMastered==MASTERED_CD;
        }
        if(this==HOUND){
            var p=x==null?null:x.SummonHoundDog;
            return p!=null&&p.castTime==WINDUP&&p.castTimeMastered==60&&p.magiculeCost==fee&&p.magiculeCostSecond==10D
                &&p.summonDuration==DURATION&&p.cooldown==CD&&p.cooldownMastered==MASTERED_CD;
        }
        var p=x==null?null:x.SummonBasilisk;
        return p!=null&&p.castTime==WINDUP&&p.castTimeMastered==60&&p.magiculeCost==fee&&p.magiculeCostSecond==100D
            &&p.summonDuration==DURATION&&p.cooldown==CD&&p.cooldownMastered==MASTERED_CD;
    }
    static boolean owns(AciApi.Adapter a){return a instanceof ScopedNativeSummons;}
    static ScopedNativeSummons adapter(ManasSkillInstance i){
        if(!Settings.enabled||!Settings.verifiedDefaults||Settings.legacyNativeAdapters||!Profile.MATCH
            ||!VerifiedLanes.pinnedCore()||!StockCastOwnership.pinnedPair()||i==null||!(i.getSkill() instanceof Woven))return null;
        var lane=INPUT.id.equals(i.getSkillId())&&Settings.nightmaresMagic&&Settings.scopedNativePegasus?INPUT:
            BASILISK.id.equals(i.getSkillId())&&Settings.scopedNativeBasilisk?BASILISK:
            HOUND.id.equals(i.getSkillId())&&Settings.scopedNativeHound?HOUND:
            AQUA_FROG.id.equals(i.getSkillId())&&Settings.scopedNativeAquaFrog?AQUA_FROG:
            LESSER_UNDEAD.id.equals(i.getSkillId())&&Settings.scopedNativeUndead?LESSER_UNDEAD:
            GREATER_UNDEAD.id.equals(i.getSkillId())&&Settings.scopedNativeUndead?GREATER_UNDEAD:null;
        return lane!=null&&i.getModes()==(lane.undead()?3:lane==AQUA_FROG?5:1)&&lane.provider.equals(i.getSkill().getClass().getName())?lane:null;
    }
    private static boolean finite(Vec3 p){return p!=null&&Double.isFinite(p.x)&&Double.isFinite(p.y)&&Double.isFinite(p.z);}
    private static boolean loaded(ServerLevel w,AABB b){
        return w.getWorldBorder().isWithinBounds(b)&&w.hasChunksAt(BlockPos.containing(b.minX,b.minY,b.minZ),BlockPos.containing(b.maxX,b.maxY,b.maxZ));
    }
    private static boolean pair(Mob a,Mob t,ManasSkillInstance i){return pair(a,t,i,null);}
    private static boolean pair(Mob a,Mob t,ManasSkillInstance i,Cast owned){
        var b=SkillAPI.getSkillsFrom(a);var lane=adapter(i);
        // A true native retaliator may defend against this very body after surviving its actual hit.
        // The original and its own learned caster never change; no target, aggro, or damage is written here.
        boolean retaliation=(lane==BASILISK||lane==HOUND||lane==AQUA_FROG||lane!=null&&lane.undead())&&owned!=null&&owned.armed&&owned.nativeContact&&owned.body!=null
            &&t.getTarget()==owned.body&&t.getLastHurtByMob()==owned.body&&a.canAttack(t)&&t.canAttack(owned.body)
            &&a.isAlive()&&t.isAlive()&&!a.isNoAi()&&!t.isNoAi()&&!a.isAlliedTo(t)&&!t.isAlliedTo(a)
            &&NativeOwnership.confirmedUnowned(a)&&NativeOwnership.confirmedUnowned(t)
            &&NativeOwnership.singleOwnerLane(a,t,null);
        return lane!=null&&lane.configured()&&b!=null&&b.getSkill(lane.id).orElse(null)==i&&!i.isTemporarySkill()&&!i.isSubInstance()
            &&!i.shouldRemove()&&!i.isToggled()&&Double.isFinite(i.getMastery())&&i.getMastery()>=0D
            &&(lane.undead()?ScopedNativeUndead.caster(a,lane==GREATER_UNDEAD)&&ScopedNativeUndead.cleanTag(i):lane==AQUA_FROG?ScopedNativeAquaFrog.qualified(a,i):a.getClass()==GoblinEntity.class)
            &&t.getClass()==Zombie.class&&a.level() instanceof ServerLevel w&&t.level()==w
            &&w.getDifficulty()!=Difficulty.HARD&&w.getServer().isSameThread()&&w.getEntity(a.getUUID())==a&&w.getEntity(t.getUUID())==t
            &&(ScopedNightmareSlotReactions.ordinary(a,t)||retaliation)&&Combat.eligibleBaseDelayedAttack(a,t)&&a.getTarget()==t
            &&!a.isPassenger()&&!a.isVehicle()&&!t.isPassenger()&&!t.isVehicle()&&!a.isBaby()&&!t.isBaby()
            &&!a.isUsingItem()&&!a.isSleeping()&&!a.isShiftKeyDown()&&!a.isInLiquid()&&!t.isInLiquid()
            &&a.hasLineOfSight(t)&&a.distanceToSqr(t)<=18D*18D&&w.getNearestPlayer(a,64)==null&&w.getNearestPlayer(t,64)==null
            &&!StockCastOwnership.blocksAci(a)&&!NativeOrigins.changing(a)&&!NativeOrigins.changing(t)
            &&!SerpentLance.summoned(a)&&!SerpentLance.summoned(t)&&i.canInteractSkill(a);
    }
    private static boolean funds(Mob a,ManasSkillInstance i){
        var e=TensuraStorages.getExistenceFrom(a);double max=EnergyHelper.getMaxMagicule(a);
        var m=(Magic)i.getSkill();var lane=adapter(i);if(lane==null)return false;
        return !a.hasInfiniteMaterials()&&e!=null&&Double.isFinite(max)&&max>0D&&Double.isFinite(e.getMagicule())
            &&Double.isFinite(e.getAura())&&e.getMagicule()>=lane.fee+Math.max(1D,.1D*max)&&!i.isMastered(a)
            &&m.getCastingTime(i,a)==lane.windup()&&m.getMagiculeCost(a,i,lane.mode())==lane.fee&&m.getAuraCost(a,i,lane.mode())==0D
            &&!i.onCoolDown(lane.mode())&&i.canActivateSkill(a,lane.mode());
    }
    private static boolean vacant(ServerLevel w,Mob a){
        return CASTS.size()<16&&BODIES.size()<24&&w.getEntitiesOfClass(TamableAnimal.class,a.getBoundingBox().inflate(24D),p->{
            if(p.getClass()!=PegasusEntity.class&&p.getClass()!=BasiliskEntity.class&&p.getClass()!=HoundDogEntity.class&&p.getClass()!=AQUA_FROG.bodyKind&&p.getClass()!=ZombieHumanoidEntity.class)return false;
            var x=TensuraStorages.getExistenceFrom(p);
            return x!=null&&a.getUUID().equals(x.getSummoner());
        }).isEmpty();
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        if(!(a.getTarget() instanceof Mob t)||!pair(a,t,i)||!a.onGround()&&!(adapter(i).undead()&&a.getClass()==GreaterDaemonEntity.class)||!t.onGround()||!funds(a,i)
            ||a.distanceToSqr(t)<9D||a.distanceToSqr(t)>64D||CASTS.containsKey(a)
            ||a.level().getGameTime()<NEXT.getOrDefault(a,0L))return false;
        var tag=i.getTag();var w=(ServerLevel)a.level();
        return (tag==null||!tag.contains(UUID_KEY)&&!tag.contains("circleX")&&!tag.contains("circleY")&&!tag.contains("circleZ"))
            &&loaded(w,a.getBoundingBox().inflate(12D))&&vacant(w,a);
    }
    private static boolean footprint(ServerLevel w,Mob a,Mob t,Vec3 p,ScopedNativeSummons lane){
        if(lane==null||!finite(p)||Math.abs(p.y-a.getY())>1D||p.distanceToSqr(a.position())<2.25D||p.distanceToSqr(a.position())>70D
            ||p.distanceToSqr(t.position())<2.25D||p.distanceToSqr(t.position())>100D)return false;
        var anchor=ObjectSelectionHelper.getBlockPos(p);
        var above=new AABB(p.x-lane.width,p.y,p.z-lane.width,p.x+lane.width,p.y+lane.height,p.z+lane.width);
        return loaded(w,above.inflate(.2D,4D,.2D))&&w.getBlockState(anchor.below()).isSolid()&&w.getBlockState(anchor.below(2)).isSolid()
            &&(!lane.undead()||ScopedNativeUndead.safe(w,above,p.y+1.62D))&&!w.getBlockCollisions(a,above).iterator().hasNext()&&!w.containsAnyLiquid(above)
            &&w.getEntitiesOfClass(LivingEntity.class,above,e->e.isAlive()&&(CASTS.get(a)==null||e!=CASTS.get(a).body)).isEmpty();
    }
    private static Vec3 ray(Mob a,Mob foe,ServerLevel w,ScopedNativeSummons lane){
        var h=ObjectSelectionHelper.getPlayerPOVHitResult(w,a,ClipContext.Fluid.NONE,10D);
        return h!=null&&h.getType()==HitResult.Type.BLOCK&&h.getDirection()==Direction.UP&&footprint(w,a,foe,h.getLocation(),lane)?h.getLocation():null;
    }
    static boolean aim(Mob a,LivingEntity original,ManasSkillInstance i){
        if(!(original instanceof Mob t)||a.getTarget()!=t||!candidate(a,i))return false;
        var w=(ServerLevel)a.level();var lane=adapter(i);var dir=t.position().subtract(a.position()).multiply(1D,0D,1D).normalize();
        var side=new Vec3(-dir.z,0D,dir.x);
        for(double sign:new double[]{1D,-1D}){
            var wish=a.position().lerp(t.position(),.5D).add(side.scale(sign*(lane==HOUND||lane==AQUA_FROG?3.25D:2D)));
            var floor=BlockPos.containing(wish.subtract(0D,.12D,0D));
            if(!w.hasChunkAt(floor))continue;
            var point=Vec3.atBottomCenterOf(floor.above());
            if(!footprint(w,a,t,point,lane))continue;
            a.lookAt(Anchor.EYES,point.subtract(0D,.02D,0D));a.setYHeadRot(a.getYRot());
            if(ray(a,t,w,lane)!=null)return true;
        }
        return false;
    }
    @Override public AciApi.Role role(){return AciApi.Role.CONTROL;}
    @Override public double priority(){return 82;}
    @Override public int mode(){return this==AQUA_FROG?ScopedNativeAquaFrog.WATER:0;}
    @Override public double range(Mob a,ManasSkillInstance i){return 8D;}
    @Override public int castTicks(Mob a,ManasSkillInstance i){return windup();}
    @Override public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    @Override public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return a.getTarget()==t&&adapter(i)==this&&candidate(a,i);}
    private static boolean chosen(Cast f){
        var b=TensuraStorages.getAbilityFrom(f.a);if(b==null||b.getActivePreset()!=f.preset)return false;
        var s=b.getAbilitySlots(f.preset);
        return f.key>=0&&f.key<s.size()&&s.get(f.key)==f.carrier&&b.isAbilityInActivePreset(f.key,f.i.getSkill(),f.lane.mode())&&pair(f.a,f.t,f.i);
    }
    static boolean press(Mob a,LivingEntity original,ManasSkillInstance i,int key,BooleanSupplier stock){
        if(CURRENT.get()!=null||!(original instanceof Mob t)||!candidate(a,i))return false;
        var w=(ServerLevel)a.level();var lane=adapter(i);var p=ray(a,t,w,lane);var b=TensuraStorages.getAbilityFrom(a);
        if(p==null||b==null||key<0||key>=b.getAbilitySlots(b.getActivePreset()).size())return false;
        var f=new Cast(a,t,i,key,p,w,lane);if(!chosen(f))return false;
        CURRENT.set(f);
        try{
            if(!stock.getAsBoolean()||!f.entered||!f.plan)return false;
            CASTS.put(a,f);return true;
        }catch(Declined declined){return false;}finally{CURRENT.remove();}
    }
    private static Cast frame(LivingEntity a){var f=CURRENT.get();return f!=null&&f.a==a?f:null;}
    public static CompoundTag tag(ManasSkillInstance i,Supplier<CompoundTag> stock){
        var f=CURRENT.get();return f!=null&&f.i==i?f.tag:stock.get();
    }
    public static BlockHitResult nativePoint(Level w,Entity a,ClipContext.Fluid fluid,double distance,ManasSkillInstance i,Supplier<BlockHitResult> stock){
        var f=CURRENT.get();if(f==null||f.a!=a||f.i!=i)return stock.get();
        if(f.entered||f.step!=-1||!chosen(f)||f.w!=w||fluid!=ClipContext.Fluid.NONE||distance!=10D||!funds(f.a,f.i))throw new Declined();
        var r=stock.get();
        if(r==null||r.getType()!=HitResult.Type.BLOCK||r.getDirection()!=Direction.UP||!r.getLocation().equals(f.origin)
            ||!footprint(f.w,f.a,f.t,f.origin,f.lane))throw new Declined();
        f.entered=true;return r;
    }
    public static void markPlan(ManasSkillInstance i,Runnable stock){
        var f=CURRENT.get();if(f==null||f.i!=i){stock.run();return;}
        if(!f.entered||f.plan||f.step!=-1||!chosen(f)||f.tag.contains(UUID_KEY)
            ||f.tag.getDouble("circleX")!=f.origin.x||f.tag.getDouble("circleY")!=f.origin.y||f.tag.getDouble("circleZ")!=f.origin.z)
            throw new Declined();
        stock.run();f.plan=true;
    }
    public static boolean showCircle(LivingEntity a){return frame(a)==null;}
    public static int undeadCount(ManasSkillInstance i,LivingEntity a,int mode,int count){
        var f=frame(a);
        if(f!=null&&f.i==i&&f.lane.undead()&&(mode!=0||count!=1))throw new Declined();
        return count;
    }
    public static void undeadSword(Mob p,EquipmentSlot slot,ItemStack sword,ManasSkillInstance i,LivingEntity a,
                                    Mob original,int mode,Runnable stock){
        var f=frame(a);
        if(f==null||f.i!=i||f.lane!=GREATER_UNDEAD){stock.run();return;}
        if(mode!=0||p!=original||p.getClass()!=ZombieHumanoidEntity.class||f.step!=f.lane.windup()+1
            ||f.body!=null||f.sword!=null||slot!=EquipmentSlot.MAINHAND||!p.getMainHandItem().isEmpty()
            ||!ScopedNativeUndead.sword(sword)||!chosen(f))throw new Declined();
        stock.run();
        if(p.getMainHandItem()!=sword||!ScopedNativeUndead.sword(sword))throw new Declined();
        f.sword=sword;f.swordBody=(ZombieHumanoidEntity)p;
    }
    public static void undeadFailure(ManasSkillInstance i,LivingEntity a,Entity p,Runnable stock){
        var f=frame(a);
        if(f==null||f.i!=i||!f.lane.undead()){stock.run();return;}
        if(p!=f.body||f.body==null||!f.body.isNoAi()||!summoned(f,f.body))throw new Declined();
        stock.run();
    }
    public static void undeadPost(ManasSkillInstance i,LivingEntity a,Mob p,int mode,Runnable stock){
        var f=frame(a);
        if(f==null||f.i!=i||!f.lane.undead()){stock.run();return;}
        if(p!=f.body||mode!=0||f.step!=f.lane.end()||!f.paid||!f.enabled||f.undeadPost||!chosen(f)
            ||!summoned(f,f.body)||!undeadGear(f.body,f)||!ScopedNativeUndead.post(p,f.lane==GREATER_UNDEAD,stock)
            ||!chosen(f)||!summoned(f,f.body)||!undeadGear(f.body,f))throw new Declined();
        f.undeadPost=true;
    }
    private static boolean undeadGear(Mob p,Cast f){
        return (!f.lane.undead()||ScopedNativeUndead.body(p,f.lane==GREATER_UNDEAD,f.sword,f.swordBroken))
            &&(f.lane!=GREATER_UNDEAD||f.swordBody==p&&f.sword!=null);
    }
    public static boolean inserted(Level w,Entity entity,ManasSkillInstance i,LivingEntity a,BooleanSupplier stock){
        var f=frame(a);if(f==null||f.i!=i)return stock.getAsBoolean();
        if(w!=f.w||entity==null||entity.getClass()!=f.lane.bodyKind||f.step!=f.lane.windup()+1||f.body!=null||!chosen(f)||!funds(f.a,f.i)
            ||!vacantAfterOwnPreparation(f)||!footprint(f.w,f.a,f.t,f.origin,f.lane))throw new Declined();
        var p=(TamableAnimal)entity;
        if(!summoned(f,p)||!undeadGear(p,f)||f.lane==LESSER_UNDEAD&&!ScopedNativeUndead.stats(p,false)||(f.lane==BASILISK&&!ScopedNativeBasilisk.correctBodyFootprint(p))||(p instanceof PegasusEntity pe&&pe.isBlack())||(f.lane==HOUND&&!ScopedNativeHound.correctBodyFootprint(p))||f.lane==AQUA_FROG&&!ScopedNativeAquaFrog.bodyShape(p)||p.getBbWidth()>2D*f.lane.width||p.getBbHeight()>f.lane.height||!p.isNoAi()||!p.noPhysics||p.isPassenger()||p.isVehicle()
            ||!p.position().closerThan(f.origin.add(0D,-1.5D*p.getBbHeight(),0D),1.e-5D)||
            !loaded(f.w,p.getBoundingBox().inflate(.1D)))throw new Declined();
        f.body=p;BODIES.put(p,f);p.getPersistentData().putBoolean(MARK,true);
        if(!stock.getAsBoolean()||f.w.getEntity(p.getUUID())!=p||!summoned(f,p)||!undeadGear(p,f)||f.lane==AQUA_FROG&&!ScopedNativeAquaFrog.nativeBody(p))throw new Declined();
        return true;
    }
    private static boolean vacantAfterOwnPreparation(Cast f){
        return BODIES.size()<24&&f.w.getEntitiesOfClass(TamableAnimal.class,f.a.getBoundingBox().inflate(24D),p->{
            if(p.getClass()!=PegasusEntity.class&&p.getClass()!=BasiliskEntity.class&&p.getClass()!=HoundDogEntity.class&&p.getClass()!=AQUA_FROG.bodyKind&&p.getClass()!=ZombieHumanoidEntity.class)return false;
            var x=TensuraStorages.getExistenceFrom(p);return x!=null&&f.a.getUUID().equals(x.getSummoner());
        }).isEmpty();
    }
    private static boolean summoned(Cast f,TamableAnimal p){
        var x=TensuraStorages.getExistenceFrom(p);var slot=x==null?null:x.getSummonedAbility();
        return x!=null&&f.a.getUUID().equals(x.getSummoner())&&x.getTemporaryOwner()==null&&x.getPermanentOwner()==null
            &&x.getSummonedSecond()>0&&x.getSummonedSecond()<=f.lane.lifetime()&&slot!=null&&slot.getSkill()==f.i.getSkill()&&slot.getMode()==f.lane.mode();
    }
    public static void rise(Entity e,Vec3 to,ManasSkillInstance i,LivingEntity a,Runnable stock){
        var f=frame(a);if(f==null||f.i!=i){stock.run();return;}
        if(e!=f.body||f.step<f.lane.windup()+1||f.step>f.lane.end()||f.rises!=f.step-f.lane.windup()-1||!chosen(f)||!summoned(f,f.body)||!undeadGear(f.body,f)
            ||!f.body.isNoAi()||!f.body.noPhysics||!f.tag.hasUUID(UUID_KEY)||!f.body.getUUID().equals(f.tag.getUUID(UUID_KEY))
            ||f.lane.undead()&&!e.position().closerThan(f.origin.add(0D,(f.rises-39D)*((double)e.getBbHeight()*1.5D/39D),0D),1.e-5D)
            ||!to.equals(e.position().add(0D,(double)e.getBbHeight()*1.5D/39D,0D))
            ||!footprint(f.w,f.a,f.t,f.origin,f.lane)||!loaded(f.w,e.getBoundingBox().move(to.subtract(e.position()))))throw new Declined();
        stock.run();
        if(!e.position().equals(to))throw new Declined();
        f.rises++;
    }
    public static boolean debit(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier stock){
        var f=frame(a);if(f==null)return stock.getAsBoolean();
        if(f.step!=f.lane.end()||f.i!=i||mode!=f.lane.mode()||f.attempted||f.body==null||f.rises!=40||!chosen(f)||!summoned(f,f.body)||!undeadGear(f.body,f)
            ||!funds(f.a,i)||!footprint(f.w,f.a,f.t,f.origin,f.lane)||!f.w.noCollision(f.body,f.body.getBoundingBox()))return true;
        f.attempted=true;
        var e=TensuraStorages.getExistenceFrom(a);double mp=e.getMagicule(),ap=e.getAura();
        if(stock.getAsBoolean())return true;
        f.paid=chosen(f)&&TensuraStorages.getExistenceFrom(a)==e&&Math.abs(mp-e.getMagicule()-f.lane.fee)<=1.e-6D&&e.getAura()==ap;
        return !f.paid;
    }
    public static void activateBody(Mob p,boolean noAI,ManasSkillInstance i,LivingEntity a,Runnable stock){
        var f=frame(a);if(f==null||f.i!=i){stock.run();return;}
        if(p!=f.body||noAI||!f.paid||f.enabled||!chosen(f)||!summoned(f,f.body)||p.noPhysics||!p.isNoAi())throw new Declined();
        stock.run();
        f.enabled=!p.isNoAi();if(!f.enabled)throw new Declined();
    }
    public static void nativeCooldown(ManasSkillInstance i,int value,Runnable stock){
        var f=CURRENT.get();if(f==null||f.i!=i){stock.run();return;}
        if(!f.enabled||f.cooldown||value!=f.lane.cooldown(i.isMastered(f.a))||!chosen(f)||!summoned(f,f.body))throw new Declined();
        stock.run();f.cooldown=i.getCoolDown(f.lane.mode())==value;
    }
    static boolean hold(Mob a,LivingEntity original,ManasSkillInstance i,TickingSkill held,int key,int n,BooleanSupplier stock,Runnable release){
        var f=CASTS.get(a);
        if(f==null)return false;
        var b=TensuraStorages.getAbilityFrom(a);
        if(b==null||b.getActivePreset()!=f.preset||key!=f.key||key<0||key>=b.getAbilitySlots(f.preset).size()
            ||!b.isAbilityInActivePreset(key,i.getSkill(),f.lane.mode())){finish(a);return false;}
        f.carrier=b.getAbilitySlots(f.preset).get(key);
        if(CURRENT.get()!=null||f.retired||f.t!=original||f.i!=i||f.key!=key||f.held!=null&&f.held!=held||n!=f.step+1||n>f.lane.end()
            ||f.w.getGameTime()-f.started>f.lane.end()+4L||!chosen(f)||!footprint(f.w,a,f.t,f.origin,f.lane)){
            finish(a);return false;
        }
        f.held=held;f.step=n;CURRENT.set(f);
        try{
            boolean keep=stock.getAsBoolean();
            if(n<f.lane.end()){if(!keep)throw new Declined();return true;}
            if(keep==f.lane.undead())throw new Declined(); // CreateUndeadMagic naturally returns false on tick 40.
            if(!f.paid||!f.enabled||!f.cooldown||f.lane.undead()&&!f.undeadPost||f.rises!=40
                ||f.body==null||!summoned(f,f.body)||!undeadGear(f.body,f)
                ||SubordinateHelper.getSubordinateOwner(f.body)!=a)throw new Declined();
            release.run();
            if(f.lane==AQUA_FROG&&(!pair(f.a,f.t,f.i)||!summoned(f,f.body)||!ScopedNativeAquaFrog.nativeBody(f.body)
                ||SubordinateHelper.getSubordinateOwner(f.body)!=a||f.body.isNoAi()||f.body.noPhysics))throw new Declined();
            f.armed=true;return false;
        }catch(Declined declined){return false;}
        finally{
            CURRENT.remove();
            if(n==f.lane.end()||f.retired)finish(a);
            else if(!f.armed&&f.body!=null&&f.body.isRemoved())finish(a);
        }
    }
    static void finish(Mob a){
        var f=CASTS.remove(a);if(f==null)return;
        NEXT.put(a,a.level().getGameTime()+60L);
        if(!f.armed&&f.body!=null){
            f.retired=true;
            if(summoned(f,f.body)&&!f.body.isRemoved())f.body.discard();
        }
    }
    public static boolean marked(Entity p){
        return p!=null&&p.level() instanceof ServerLevel&&(p.getClass()==PegasusEntity.class||p.getClass()==BasiliskEntity.class||p.getClass()==HoundDogEntity.class||p.getClass()==AQUA_FROG.bodyKind||p.getClass()==ZombieHumanoidEntity.class)
            &&p.getPersistentData().getBoolean(MARK);
    }
    public static boolean markedUndead(Entity p){return marked(p)&&p.getClass()==ZombieHumanoidEntity.class;}
    private static Cast body(Entity p){return p instanceof TamableAnimal pe?BODIES.get(pe):null;}
    private static boolean custody(TamableAnimal p,Cast f){
        return f!=null&&!f.retired&&p.level()==f.w&&p.isAlive()&&!p.isRemoved()&&f.w.getEntity(p.getUUID())==p&&summoned(f,p)
            &&f.a.getUUID().equals(p.getOwnerUUID())&&SubordinateHelper.getSubordinateOwner(p)==f.a&&pair(f.a,f.t,f.i,f)&&!p.isPassenger()&&!p.isVehicle()
            &&!p.isOrderedToSit()&&!p.isInLiquid()&&p.distanceToSqr(f.a)<=100D
            &&(f.lane!=BASILISK||ScopedNativeBasilisk.correctBodyFootprint(p))
            &&(f.lane!=HOUND||ScopedNativeHound.correctBodyFootprint(p))
            &&(f.lane!=AQUA_FROG||ScopedNativeAquaFrog.nativeBody(p))
            &&(f.lane.undead()?undeadGear(p,f):p.getMainHandItem().isEmpty()&&p.getOffhandItem().isEmpty());
    }
    public static boolean bodyTick(TamableAnimal p){
        if(!marked(p))return true;
        var f=body(p);
        if(f!=null&&(!summoned(f,p)||p.getOwnerUUID()!=null&&!f.a.getUUID().equals(p.getOwnerUUID()))){
            var actual=TensuraStorages.getExistenceFrom(p);
            if(p.getOwnerUUID()!=null&&!f.a.getUUID().equals(p.getOwnerUUID())||actual!=null&&(actual.getTemporaryOwner()!=null||actual.getPermanentOwner()!=null
                ||actual.getSummoner()!=null&&!f.a.getUUID().equals(actual.getSummoner()))){
                if(f.lane==GREATER_UNDEAD&&f.swordBody==p&&f.sword!=null&&p.getMainHandItem()==f.sword)
                    p.setItemSlot(EquipmentSlot.MAINHAND,ItemStack.EMPTY); // Only our identity-proven native fake sword is retired.
                BODIES.remove(p,f);p.getPersistentData().remove(MARK);return true;
            }
            f.retired=true;p.discard();return false; // Native zero or a vetoed native expiry must not leave a free summon.
        }
        if(f!=null&&!f.retired&&!f.armed&&f.body==p&&CASTS.get(f.a)==f&&p.isNoAi()&&p.noPhysics)return pair(f.a,f.t,f.i)&&undeadGear(p,f);
        var m=p.getDeltaMovement();var bb=p.getBoundingBox().expandTowards(m).inflate(1D);
        if(!custody(p,f)||!finite(m)||m.lengthSqr()>4D||!loaded(f.w,bb)
            ||f.lane.undead()&&!ScopedNativeUndead.bodyPath(f.w,p,m)
            ||f.w.getEntitiesOfClass(LivingEntity.class,bb,x->x!=f.a&&x!=f.t&&x!=p&&x.isAlive()).size()>0){
            if(f!=null)f.retired=true;p.discard();return false;
        }
        return true;
    }
    public static boolean allowTarget(Entity p,LivingEntity t){
        if(!marked(p))return true;
        var f=body(p);
        return p instanceof TamableAnimal pe&&f!=null&&f.armed&&t==f.t&&custody(pe,f)&&pe.hasLineOfSight(t)
            &&(!f.lane.undead()||loaded(f.w,pe.getBoundingBox().inflate(.5D))&&ScopedNativeUndead.bodyPath(f.w,pe,Vec3.ZERO));
    }
    public static boolean ownsBrainTarget(Entity p){
        return !marked(p)||p instanceof TamableAnimal pe&&(pe.getTarget()==null||allowTarget(p,pe.getTarget()));
    }
    public static boolean allowMelee(Entity p,Entity t,DamageSource d,float amount){
        return !marked(p)||t instanceof LivingEntity lt&&allowTarget(p,lt)&&d!=null&&d.getEntity()==p&&d.getDirectEntity()==p
            &&d.is(DamageTypes.MOB_ATTACK)&&Float.isFinite(amount)&&amount>0F&&amount<=32F
            &&((TamableAnimal)p).getTarget()==t&&loaded((ServerLevel)p.level(),new AABB(p.getEyePosition(),t.getEyePosition()).inflate(.5D));
    }
    public static boolean liveContact(Entity p,LivingEntity t){return marked(p)&&allowTarget(p,t)&&((TamableAnimal)p).getTarget()==t;}
    public static void observeNativeContact(Entity p,LivingEntity t,float before){
        var f=body(p);
        if(f!=null&&(f.lane==BASILISK||f.lane==HOUND||f.lane==AQUA_FROG||f.lane.undead())&&!f.retired&&f.armed&&f.body==p&&f.t==t&&t.level()==f.w&&t.isAlive()
            &&Float.isFinite(before)&&t.getHealth()<before)f.nativeContact=true;
        if(f!=null&&f.lane==GREATER_UNDEAD&&f.armed&&!f.retired&&f.t==t&&t.level()==f.w&&Float.isFinite(before)
            &&t.getHealth()<before)f.swordContact=f.w.getGameTime();
    }
    static LivingEntity frogOriginal(Entity p){
        var f=body(p);return f!=null&&f.lane==AQUA_FROG&&f.armed&&!f.retired&&f.body==p?f.t:null;
    }
    static BooleanSupplier frogTerminal(Entity p,LivingEntity t,boolean expiry){
        var f=body(p);
        if(f==null||f.lane!=AQUA_FROG||!f.armed||f.retired||f.body!=p||f.t!=t||p.level()!=f.w
            ||f.w.getEntity(p.getUUID())!=p||!(p instanceof TamableAnimal nativeFrog)||!nativeFrog.isAlive()
            ||nativeFrog.getOwnerUUID()==null||!nativeFrog.getOwnerUUID().equals(f.a.getUUID())||!pair(f.a,f.t,f.i,f))return null;
        var ep=TensuraStorages.getExistenceFrom(nativeFrog);var slot=ep==null?null:ep.getSummonedAbility();
        if(ep==null||!f.a.getUUID().equals(ep.getSummoner())||ep.getTemporaryOwner()!=null||ep.getPermanentOwner()!=null
            ||slot==null||slot.getSkill()!=f.i.getSkill()||slot.getMode()!=f.lane.mode()
            ||(expiry?ep.getSummonedSecond()!=0:ep.getSummonedSecond()<=0))return null;
        long tick=f.w.getGameTime();float prior=nativeFrog.getHealth();
        return ()->f.w.getServer().isSameThread()&&prior>0F&&nativeFrog.isDeadOrDying()&&nativeFrog.getHealth()<=0F
            &&f.w.getGameTime()<=tick+201L&&TensuraStorages.getExistenceFrom(nativeFrog)==ep
            &&ep.getTemporaryOwner()==null&&ep.getPermanentOwner()==null&&(ep.getSummoner()==null||f.a.getUUID().equals(ep.getSummoner()))
            &&t.level()==f.w&&f.w.getEntity(t.getUUID())==t&&t.isAlive()&&!t.isRemoved()&&!t.isInLiquid()&&!t.isOnFire()
            &&NativeOwnership.confirmedUnowned(t)&&!t.isInvulnerable()&&ScopedNuclearProtection.clear(t)
            &&!t.isPassenger()&&!t.isVehicle()&&f.w.getNearestPlayer(t,64D)==null
            &&f.a.level()==f.w&&f.w.getEntity(f.a.getUUID())==f.a&&f.a.isAlive()&&!f.a.isRemoved()
            &&NativeOwnership.confirmedUnowned(f.a)&&!f.a.isAlliedTo(t)&&!t.isAlliedTo(f.a)
            &&!NativeOrigins.changing(f.a)&&!NativeOrigins.changing(f.t)&&!StockCastOwnership.blocksAci(f.a)
            &&SkillAPI.getSkillsFrom(f.a)!=null&&SkillAPI.getSkillsFrom(f.a).getSkill(f.lane.id).orElse(null)==f.i&&ScopedNativeAquaFrog.qualified(f.a,f.i)
            &&(f.w.getEntity(nativeFrog.getUUID())==nativeFrog||nativeFrog.isRemoved()&&f.w.getEntity(nativeFrog.getUUID())==null);
    }
    public static void observeNativeFrogAggro(Entity p,LivingEntity t){
        var f=body(p);
        if(f!=null&&f.lane==AQUA_FROG&&f.armed&&!f.retired&&f.body==p&&f.t==t&&t.level()==f.w
            &&t.isAlive()&&t.getLastHurtByMob()==p)f.nativeContact=true;
    }
    /** The attested native Greater sword may wear on its own original, including a true lethal stock hit. */
    public static boolean nativeSwordHurt(LivingEntity p,LivingEntity t,Item item,ItemStack stack,BooleanSupplier stock){
        var f=body(p);
        if(f==null||f.lane!=GREATER_UNDEAD||!markedUndead(p))return false;
        if(t!=f.t||p!=f.body||!f.armed||f.retired||f.swordBroken||stack!=f.sword||stack!=p.getMainHandItem()
            ||item!=stack.getItem()||!ScopedNativeUndead.sword(stack)||f.swordContact!=f.w.getGameTime()
            ||!f.w.getServer().isSameThread()||p.level()!=f.w||t.level()!=f.w||f.a.level()!=f.w||!p.isAlive()
            ||f.w.getEntity(p.getUUID())!=p||f.w.getEntity(t.getUUID())!=t||f.w.getEntity(f.a.getUUID())!=f.a
            ||!summoned(f,f.body)||SubordinateHelper.getSubordinateOwner(p)!=f.a||p.getMainHandItem()!=stack
            ||t.isAlive()&&!liveContact(p,t)||!t.isAlive()&&(!t.isDeadOrDying()||t.getHealth()>0F||t.isRemoved()))return false;
        var b=SkillAPI.getSkillsFrom(f.a);
        if(b==null||b.getSkill(f.lane.id).orElse(null)!=f.i||adapter(f.i)!=f.lane
            ||!f.i.canInteractSkill(f.a)||!ScopedNativeUndead.caster(f.a,true)||!NativeOwnership.confirmedUnowned(f.a)
            ||!NativeOwnership.confirmedUnowned(t)||NativeOrigins.changing(f.a)||NativeOrigins.changing(f.t)
            ||StockCastOwnership.blocksAci(f.a))return false;
        f.swordContact=-1L;
        boolean result=stock.getAsBoolean();
        f.swordBroken=stack.isEmpty()&&p.getMainHandItem().isEmpty();
        return result;
    }
    /** Follow-through for this exact Hound's verified same-tick lethal stock bite; only the agent's receipt may invoke it. */
    public static boolean allowOriginalFinalHeal(Entity p,LivingEntity t){
        var f=body(p);
        if(t==null||!marked(p)||f==null||f.lane!=HOUND||f.retired||!f.armed||f.body!=p||f.t!=t
            ||t.getHealth()>0F||!t.isDeadOrDying()||t.isRemoved()||t.level()!=f.w||p.level()!=f.w||f.a.level()!=f.w
            ||!f.w.getServer().isSameThread()||f.w.getEntity(t.getUUID())!=t||f.w.getEntity(p.getUUID())!=p
            ||f.w.getEntity(f.a.getUUID())!=f.a||!p.isAlive()||p.isRemoved()||p.isVehicle()||p.isPassenger()
            ||!f.a.isAlive()||f.a.isRemoved()||f.a.isVehicle()||f.a.isPassenger()
            ||NativeOrigins.changing(f.a)||NativeOrigins.changing(f.t)||StockCastOwnership.blocksAci(f.a))return false;
        var b=SkillAPI.getSkillsFrom(f.a);
        return b!=null&&b.getSkill(f.lane.id).orElse(null)==f.i&&adapter(f.i)==HOUND&&f.i.canInteractSkill(f.a)
            &&NativeOwnership.confirmedUnowned(f.a)&&NativeOwnership.confirmedUnowned(t)
            &&NativeOwnership.singleOwnerLane(f.a,t,null)&&summoned(f,f.body)
            &&f.a.getUUID().equals(f.body.getOwnerUUID())&&SubordinateHelper.getSubordinateOwner(f.body)==f.a;
    }
    public static boolean allowKnock(Entity p,LivingEntity t){return !marked(p)||liveContact(p,t);}
    public static boolean suppressAlert(Entity p){return marked(p);}
    static void tick(EntityTickEvent.Post e){
        if(!(e.getEntity() instanceof Mob a)||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        var f=CASTS.get(a);if(f==null)return;
        var book=SkillAPI.getSkillsFrom(a);
        if(!pair(f.a,f.t,f.i)||book==null||f.held!=null&&book.getHeldSkills().stream().noneMatch(h->h==f.held)
            ||w.getGameTime()-f.started>f.lane.end()+4L)finish(a);
    }
    static void leave(EntityLeaveLevelEvent e){
        if(!(e.getLevel() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        var ent=e.getEntity();
        if(ent instanceof TamableAnimal p){
            var f=BODIES.remove(p);
            if(f!=null)f.retired=true;
        }
        for(var f:java.util.List.copyOf(CASTS.values()))if(ent==f.a||ent==f.t)f.retired=true;
        for(var f:java.util.List.copyOf(BODIES.values()))if(ent==f.a||ent==f.t)f.retired=true;
    }
    static void stopped(ServerStoppedEvent e){
        CASTS.values().removeIf(f->f.w.getServer()==e.getServer());
        BODIES.values().removeIf(f->f.w.getServer()==e.getServer());
        NEXT.keySet().removeIf(a->a.level().getServer()==e.getServer());
    }
    private ScopedNativeSummons(String id,String provider,Class<? extends TamableAnimal> bodyKind,double fee,double width,double height){
        this.id=ResourceLocation.parse(id);this.provider=provider;this.bodyKind=bodyKind;this.fee=fee;this.width=width;this.height=height;
    }
}
