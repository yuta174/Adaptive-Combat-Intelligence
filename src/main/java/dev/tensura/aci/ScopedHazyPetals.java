package dev.tensura.aci;

import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.ability.TensuraSkill;
import io.github.manasmods.tensura.config.ability.BattlewillConfig;
import io.github.manasmods.tensura.entity.magic.misc.HazyBlossomEntity;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.EnergyHelper;
import java.util.*;
import java.util.function.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;

public enum ScopedHazyPetals implements AciApi.Adapter {
    FIVE("five_petals_thrust","FivePetalsThrustArt",5,8000,100,15),
    EIGHT("eight_petals_flash","EightPetalsFlashArt",8,10000,200,20);
    public static final String PREFIX="io.github.manasmods.tensura.ability.battlewill.melee.";
    private static final String NATIVE="FlowerID", MARK="tensura_aci_hazy_petal_lease";
    private static final int CHARGE=80, PREPARED_LIFE=110, LIFE=1200;
    public interface Woven {}
    public interface Carrier{
        Flower aci$flower();
        boolean aci$flower(Flower body);
    }
    private final ResourceLocation id;private final String clazz;private final int petals,cost,base,reach;
    ScopedHazyPetals(String id,String clazz,int petals,int cost,int base,int reach){
        this.id=ResourceLocation.parse("tensura:"+id);this.clazz=PREFIX+clazz;this.petals=petals;this.cost=cost;this.base=base;this.reach=reach;
    }
    public static final class Flower{
        final ScopedHazyPetals lane;final Mob a,t;final ServerLevel w;final ManasSkillInstance i;final long start;final int key;
        long armedAt;int clock=-1;boolean revoked,opened,closed,paid,refresh;
        net.minecraft.nbt.CompoundTag projection;
        HazyBlossomEntity body;
        Flower(ScopedHazyPetals lane,Mob a,Mob t,ManasSkillInstance i,int key){
            this.lane=lane;this.a=a;this.t=t;this.i=i;this.key=key;w=(ServerLevel)a.level();start=w.getGameTime();
        }
    }
    private static final class Decline extends RuntimeException{Decline(){super(null,null,false,false);}}
    private static final class Profile{static final boolean MATCH=OfflinePackProjectileProfile.matches();}
    private static final Map<Mob,Flower> OWNED=new WeakHashMap<>();
    private static final Map<Mob,Long> NEXT=new WeakHashMap<>();
    private static final ThreadLocal<Flower> INPUT=new ThreadLocal<>();

    static ScopedHazyPetals adapter(ManasSkillInstance i){
        if(i==null||i.getModes()!=1||!Settings.enabled||!Settings.verifiedDefaults||!Settings.coreHazyPetals
            ||Settings.legacyNativeAdapters||!Profile.MATCH||!VerifiedLanes.pinnedCore()||!StockCastOwnership.pinnedPair()
            ||!(i.getSkill() instanceof Woven))return null;
        for(var lane:values())if(lane.id.equals(i.getSkillId())&&i.getSkill().getClass().getName().equals(lane.clazz))return lane;
        return null;
    }
    private static boolean profiles(ScopedHazyPetals r,Mob a,ManasSkillInstance i){
        if(!(i.getSkill() instanceof TensuraSkill s)||s.getMagiculeCost(a,i,0)!=0D||s.getAuraCost(a,i,0)!=r.cost)return false;
        var c=ConfigRegistry.getConfig(BattlewillConfig.class);
        if(r==FIVE){
            var x=c.FivePetalsThrust;
            return x!=null&&x.auraCost==r.cost&&x.chargeTick==CHARGE&&x.chargingSpeed==.25
                &&x.blossomPetal==r.petals&&x.blossomDuration==LIFE&&x.dashDistance==r.reach&&x.dashDamage==r.base;
        }
        var x=c.EightPetalsFlash;
        return x!=null&&x.auraCost==r.cost&&x.chargeTick==CHARGE&&x.chargingSpeed==.25&&x.blossomPetal==r.petals
            &&x.blossomDuration==LIFE&&x.dashDistance==r.reach&&x.dashDamage==r.base&&x.dashPetal==4;
    }
    private static boolean live(ScopedHazyPetals r,Mob a,Mob t,ManasSkillInstance i){
        if(r==null||adapter(i)!=r||a.getClass()!=GoblinEntity.class||t.getClass()!=Zombie.class
            ||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()||t.level()!=w
            ||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t||!a.isAlive()||!t.isAlive()||a.isRemoved()||t.isRemoved()
            ||a.isBaby()||t.isBaby()||a.isNoAi()||t.isNoAi()||a.isPassenger()||a.isVehicle()||t.isPassenger()||t.isVehicle()
            ||a.isInLiquid()||t.isInLiquid()||a.isUsingItem()||a.isSleeping()||a.isShiftKeyDown()||!t.isPickable()||t.isInvulnerable()
            ||a.getTarget()!=t||t.getTarget()!=a||!a.hasLineOfSight(t)||a.distanceToSqr(t)>144D||!Combat.eligibleBaseDelayedAttack(a,t)
            ||StockCastOwnership.blocksAci(a)||NativeOrigins.changing(a)||NativeOrigins.changing(t)||SerpentLance.summoned(a)||SerpentLance.summoned(t)
            ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)||!NativeOwnership.singleOwnerLane(a,t,null)
            ||w.getNearestPlayer(a,64)!=null||w.getNearestPlayer(t,64)!=null||i.isTemporarySkill()||i.isSubInstance()||i.shouldRemove()
            ||i.isToggled()||i.isMastered(a)||i.getMastery()<0||i.onCoolDown(0)||!i.canActivateSkill(a,0)||!i.canInteractSkill(a)
            ||!ScopedNativeBladeDashes.sword(a)||!a.getMainHandItem().is(ItemTags.SHARP_WEAPON_ENCHANTABLE)||!profiles(r,a,i))return false;
        var store=SkillAPI.getSkillsFrom(a);
        return store!=null&&store.getSkill(r.id).orElse(null)==i;
    }
    private static boolean budget(ScopedHazyPetals r,Mob a){
        var x=TensuraStorages.getExistenceFrom(a);double max=EnergyHelper.getMaxAura(a);
        return x!=null&&Double.isFinite(x.getAura())&&Double.isFinite(x.getMagicule())&&Double.isFinite(max)
            &&max>0&&x.getAura()>=r.cost+Math.max(1D,max*.1);
    }
    private static int id(ManasSkillInstance i){return i.getTag()==null?0:i.getTag().getInt(NATIVE);}
    private static boolean empty(ManasSkillInstance i){
        var t=i.getTag();
        return t==null||!t.contains(NATIVE)||t.contains(NATIVE,net.minecraft.nbt.Tag.TAG_INT)&&t.getInt(NATIVE)==0;
    }
    private static boolean noForeign(ServerLevel w,Mob a,HazyBlossomEntity own){
        var b=a.getBoundingBox().inflate(2);
        return DirectVoiceCannon.loaded(w,new net.minecraft.world.phys.Vec3(b.minX,b.minY,b.minZ),new net.minecraft.world.phys.Vec3(b.maxX,b.maxY,b.maxZ))
            &&w.getEntitiesOfClass(HazyBlossomEntity.class,b,x->x!=own&&x.getOwner()==a&&!x.isRemoved()).isEmpty();
    }
    private static boolean selected(ScopedHazyPetals r,Mob a,Mob t,ManasSkillInstance i){
        if(!live(r,a,t,i)||!a.onGround()||!t.onGround()||a.distanceToSqr(t)<9||a.distanceToSqr(t)>81
            ||!a.getAttributes().hasAttribute(Attributes.ENTITY_INTERACTION_RANGE)||!budget(r,a))return false;
        var f=OWNED.get(a);
        return f==null?empty(i)&&a.level().getGameTime()>=NEXT.getOrDefault(a,0L)&&noForeign((ServerLevel)a.level(),a,null)
            :!f.revoked&&!f.closed&&!f.opened&&f.i==i&&f.t==t&&body(f,false);
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        var r=adapter(i);
        if(!(a.getTarget() instanceof Mob t)||!selected(r,a,t,i))return false;
        var yaw=a.getYRot();var pitch=a.getXRot();var head=a.getYHeadRot();
        try{return ScopedNativeBladeDashes.aimPlan(a,t,r.reach)!=null;}
        finally{a.setYRot(yaw);a.setXRot(pitch);a.setYHeadRot(head);}
    }
    static boolean aim(Mob a,LivingEntity target,ManasSkillInstance i){
        var r=adapter(i);return target instanceof Mob t&&selected(r,a,t,i)&&ScopedNativeBladeDashes.aimPlan(a,t,r.reach)!=null;
    }
    public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    public int mode(){return 0;}
    public double priority(){return 73;}
    public double range(Mob a,ManasSkillInstance i){return 9;}
    public int castTicks(Mob a,ManasSkillInstance i){return CHARGE;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return a.getTarget()==t&&candidate(a,i);}
    private static boolean body(Flower f,boolean charged){
        var b=f.body;
        return b!=null&&!b.isRemoved()&&b.isAlive()&&b.getOwner()==f.a&&ProjectedNativeSkill.matches(b,f.i,f.projection)&&b.getMode()==0
            &&b.level()==f.w&&f.w.getEntity(b.getUUID())==b&&id(f.i)==b.getId()&&b.isFollowOwner()
            &&b.getMpCost()==0&&b.getApCost()==f.lane.cost&&b.getLife()==(charged?LIFE:PREPARED_LIFE)
            &&(charged?b.getPetals()>0&&b.getPetals()<=f.lane.petals&&b.getDamage()==f.lane.base
                        :b.getDamage()==0F&&b.getPetals()==f.lane.petals)&&noForeign(f.w,f.a,b);
    }
    private static boolean legalHold(Flower f){
        var s=TensuraStorages.getAbilityFrom(f.a);
        return !f.revoked&&!f.closed&&!f.opened&&f.w.getGameTime()-f.start<=CHARGE+3L&&OWNED.get(f.a)==f
            &&s!=null&&s.isAbilityInActivePreset(f.key,f.i.getSkill(),0)&&live(f.lane,f.a,f.t,f.i);
    }
    static boolean hold(ScopedHazyPetals r,Mob a,LivingEntity target,ManasSkillInstance i,int key,int clock,BooleanSupplier nativeHold){
        if(INPUT.get()!=null||!(target instanceof Mob t)||r!=adapter(i)||!aim(a,t,i)||clock<0||clock>=CHARGE)return false;
        var f=OWNED.get(a);
        if(f==null){
            if(clock!=0)return false;
            f=new Flower(r,a,t,i,key);OWNED.put(a,f);
        }
        if(f.i!=i||f.t!=t||f.key!=key||f.clock+1!=clock||!legalHold(f))return false;
        f.clock=clock;INPUT.set(f);
        try{return nativeHold.getAsBoolean()&&!f.revoked&&body(f,false);}
        catch(Decline stop){return false;}
        finally{INPUT.remove();}
    }
    public static boolean insert(Level w,Entity x,BooleanSupplier nativeInsert){
        var f=INPUT.get();
        if(f==null||!(x instanceof HazyBlossomEntity b)||b.getOwner()!=f.a)return nativeInsert.getAsBoolean();
        if(f.clock!=0||f.body!=null||w!=f.w||!legalHold(f)||!noForeign(f.w,f.a,null)||!empty(f.i)
            ||b.getClass()!=HazyBlossomEntity.class||b.getLife()!=PREPARED_LIFE||b.getPetals()!=f.lane.petals
            ||b.getDamage()!=0F||!b.isInvisible()||!b.isFollowOwner()||b.getMode()!=0
            ||b.getMpCost()!=0||b.getApCost()!=f.lane.cost||!(b instanceof Carrier c)||!c.aci$flower(f))throw new Decline();
        f.projection=ProjectedNativeSkill.seal(b,f.i);if(f.projection==null)throw new Decline();
        f.body=b;b.getPersistentData().putBoolean(MARK,true);
        if(!nativeInsert.getAsBoolean()||b.isRemoved()||f.w.getEntity(b.getUUID())!=b)throw new Decline();
        return true;
    }
    static boolean release(ScopedHazyPetals r,Mob a,LivingEntity target,ManasSkillInstance i,int key,Runnable nativeRelease){
        var f=OWNED.get(a);
        if(f==null||f.lane!=r||f.t!=target||f.i!=i||f.key!=key||f.clock!=CHARGE-1||INPUT.get()!=null
            ||!legalHold(f)||!body(f,false)||f.body.getAge()>10)return false;
        var plan=ScopedNativeBladeDashes.aimPlan(a,f.t,r.reach);
        if(plan==null)return false;
        float amount=r.base+(float)a.getAttributeValue(Attributes.ATTACK_DAMAGE);
        if(!Float.isFinite(amount)||amount<=r.base||amount>256F)return false;
        INPUT.set(f);
        try{
            boolean accepted=ScopedNativeBladeDashes.petalRelease(a,f.t,i,key,plan,r.reach,amount,()->legalHold(f)&&f.body!=null,
                nativeRelease);
            f.opened=accepted&&f.refresh&&!f.revoked&&body(f,true)&&live(r,a,f.t,i);
            if(f.opened){f.armedAt=f.w.getGameTime();NEXT.put(a,f.armedAt+120L);}
            return f.opened;
        }catch(Decline stop){return false;}
        finally{INPUT.remove();}
    }
    public static void refreshProjectedSkill(HazyBlossomEntity b,ManasSkillInstance i,Runnable nativeWrite){
        var f=INPUT.get();
        if(f==null||b.getOwner()!=f.a){nativeWrite.run();return;}
        if(f.body!=b||f.i!=i||f.refresh||!f.paid||f.clock!=CHARGE-1||!legalHold(f)
            ||!ProjectedNativeSkill.matches(b,f.i,f.projection))throw new Decline();
        // Native onRelease intentionally refreshes the blossom after mastery and arming.
        nativeWrite.run();
        f.projection=ProjectedNativeSkill.seal(b,f.i);if(f.projection==null)throw new Decline();
        f.refresh=true;
    }
    public static boolean pay(LivingEntity a,double ap,double mp,BooleanSupplier original){
        var f=INPUT.get();if(f==null||f.a!=a)return original.getAsBoolean();
        if(f.clock!=CHARGE-1||!legalHold(f)||!body(f,false))return true;
        NEXT.put(f.a,f.w.getGameTime()+120L);
        var refused=ScopedNativeBladeDashes.petalDebit(a,ap,mp,f.lane.cost,original);f.paid=!refused;return refused;
    }
    static void finish(Mob a,ManasSkillInstance i){
        var f=OWNED.get(a);
        if(f!=null&&f.i==i&&!f.opened)retire(f,true);
    }
    private static Flower marker(Entity x){return x instanceof Carrier c?c.aci$flower():null;}
    public static boolean marked(Entity e){return e instanceof HazyBlossomEntity&&e.level() instanceof ServerLevel&&e.getPersistentData().getBoolean(MARK);}
    private static boolean persists(Flower f){
        return f!=null&&f.opened&&!f.revoked&&!f.closed&&OWNED.get(f.a)==f&&f.w.getGameTime()-f.armedAt<LIFE+2L
            &&body(f,true)&&live(f.lane,f.a,f.t,f.i);
    }
    public static boolean tick(HazyBlossomEntity b){
        if(!marked(b))return true;
        var f=marker(b);
        if(f==null){b.discard();return false;}
        boolean ok=f.opened?persists(f):!f.closed&&!f.revoked&&OWNED.get(f.a)==f&&f.w.getGameTime()-f.start<=CHARGE+3L
            &&body(f,false)&&live(f.lane,f.a,f.t,f.i);
        if(!ok)retire(f,true);
        return ok;
    }
    public static boolean shield(Entity candidate,LivingEntity a,ManasSkillInstance i,DamageSource source){
        if(!marked(candidate))return true;
        var f=marker(candidate);
        return f!=null&&candidate==f.body&&a==f.a&&i==f.i&&source!=null&&source.getEntity()==f.t
            &&source.getDirectEntity()==f.t&&source.is(DamageTypes.MOB_ATTACK)&&persists(f);
    }
    private static void retire(Flower f,boolean discard){
        if(f.closed)return;
        f.closed=true;f.revoked=true;OWNED.remove(f.a,f);
        if(f.body!=null&&id(f.i)==f.body.getId()){
            var pointed=f.w.getEntity(f.body.getId());
            if(pointed==null||pointed==f.body){f.i.getTag().remove(NATIVE);f.i.markDirty();}
        }
        if(discard&&f.body!=null&&!f.body.isRemoved())f.body.discard();
    }
    static void target(LivingChangeTargetEvent e){
        if(e.isCanceled())return;
        for(var f:OWNED.values())if(e.getEntity()==f.a&&e.getNewAboutToBeSetTarget()!=f.t
            ||e.getEntity()==f.t&&e.getNewAboutToBeSetTarget()!=f.a)f.revoked=true;
    }
    static void leave(EntityLeaveLevelEvent e){
        var ent=e.getEntity();
        for(var f:List.copyOf(OWNED.values())){
            if(ent==f.body)retire(f,false);
            else if(ent==f.a||ent==f.t)f.revoked=true;
        }
    }
}
