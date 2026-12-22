package dev.tensura.aci;

import com.github.hvnbael.trnightmare.registry.NightmareMobEffects;
import com.github.hvnbael.trnightmare.ability.magic.water.bubble.BubbleMagic;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Real unmastered Void Zero Gravity. The provider owns its roster, lift and finite effect. */
public final class ScopedZeroGravity {
    private static final ResourceLocation STANCE=ResourceLocation.parse("trnightmare:effect.weightless");
    private static final String SLAM="trnightmareZeroGravitySlam",BY="trnightmareZeroGravityBy";
    private static final ThreadLocal<Lift> INSTALL=new ThreadLocal<>(),NATIVE=new ThreadLocal<>(),MOTION=new ThreadLocal<>(),ATTR=new ThreadLocal<>();
    private static final Map<MobEffectInstance,Lift> EFFECTS=new IdentityHashMap<>();
    static final class Lift {
        final Mob a,t;final ManasSkillInstance i;final ServerLevel w;final Vec3 center;final long until;
        final BooleanSupplier first;
        final Map<AttributeInstance,AttributeModifier> modifiers=new IdentityHashMap<>();
        MobEffectInstance effect;boolean selected,applied,impulse,placed,authority,motionCommitted;
        Lift(Mob a,Mob t,ManasSkillInstance i,ServerLevel w,Vec3 center,BooleanSupplier first){
            this.a=a;this.t=t;this.i=i;this.w=w;this.center=center;this.first=first;until=w.getGameTime()+62L;
        }
    }
    private static boolean finite(Vec3 p){return p!=null&&Double.isFinite(p.x)&&Double.isFinite(p.y)&&Double.isFinite(p.z);}
    private static boolean loaded(ServerLevel w,AABB b){
        return w.getWorldBorder().isWithinBounds(b)&&w.hasChunksAt(BlockPos.containing(b.minX,b.minY,b.minZ),BlockPos.containing(b.maxX,b.maxY,b.maxZ));
    }
    private static boolean empty(ServerLevel w,Mob t,AABB b){
        return loaded(w,b)&&w.noCollision(t,b)&&!w.containsAnyLiquid(b)
            &&w.getEntitiesOfClass(LivingEntity.class,b,e->e!=t&&e.isAlive()).isEmpty();
    }
    private static boolean cleanTags(LivingEntity t){var a=t.getPersistentData();return !a.contains(SLAM)&&!a.contains(BY);}
    private static boolean noModifiers(Mob t){
        var x=t.getAttribute(Attributes.GRAVITY);var y=t.getAttribute(Attributes.MOVEMENT_SPEED);
        return x!=null&&y!=null&&x.getModifier(STANCE)==null&&y.getModifier(STANCE)==null;
    }
    static boolean ready(ServerLevel w,Mob a,Mob t){
        if(!Settings.scopedZeroGravity||a.level()!=w||t.level()!=w||t.getClass()!=Zombie.class||!a.onGround()||!t.onGround()
            ||a.distanceToSqr(t)<4D||a.distanceToSqr(t)>64D||Math.abs(a.getY()-t.getY())>.5D
            ||a.isInWaterOrBubble()||a.isInLava()||t.isInWaterOrBubble()||t.isInLava()||t.isNoGravity()
            ||t.isPassenger()||t.isVehicle()||!cleanTags(t)||t.hasEffect(NightmareMobEffects.WEIGHTLESS)
            ||t.hasEffect(NightmareMobEffects.HEAVY_GRAVITY)||BubbleMagic.imprisoned(t)||!noModifiers(t)
            ||w.getNearestPlayer(t,64)!=null||w.getNearestPlayer(a,64)!=null||!a.hasLineOfSight(t)
            ||!empty(w,t,t.getBoundingBox().expandTowards(0D,14D,0D).inflate(.2D,0D,.2D)))return false;
        var ground=BlockPos.containing(a.position().subtract(0D,.2D,0D));
        return w.hasChunkAt(ground)&&w.getBlockState(ground).isCollisionShapeFullBlock(w,ground)
            &&Math.abs(ground.getY()+1D-a.getY())<.001D;
    }
    private static boolean live(Lift f){
        if(!Settings.scopedZeroGravity||!f.w.getServer().isSameThread()||f.w.getGameTime()>=f.until
            ||f.a.level()!=f.w||f.t.level()!=f.w||f.w.getEntity(f.a.getUUID())!=f.a||f.w.getEntity(f.t.getUUID())!=f.t
            ||!f.a.isAlive()||!f.t.isAlive()||f.a.getTarget()!=f.t||f.t.getTarget()!=f.a||f.a.isAlliedTo(f.t)||f.t.isAlliedTo(f.a)
            ||!NativeOwnership.confirmedUnowned(f.a)||!NativeOwnership.confirmedUnowned(f.t)||f.t.isPassenger()||f.t.isVehicle()
            ||f.t.isInWaterOrBubble()||f.t.isInLava()||f.t.isNoGravity()||!cleanTags(f.t)||BubbleMagic.imprisoned(f.t)
            ||!finite(f.t.position())||f.t.position().subtract(f.center).horizontalDistanceSqr()>121D
            ||f.t.getY()-f.center.y>13.9D||f.w.getNearestPlayer(f.t,32)!=null)return false;
        var b=SkillAPI.getSkillsFrom(f.a);
        if(b==null||b.getSkill(f.i.getSkillId()).orElse(null)!=f.i||f.i.isTemporarySkill()||f.i.isSubInstance()||f.i.shouldRemove())return false;
        return f.authority||f.first.getAsBoolean();
    }
    static Lift begin(ServerLevel w,Mob a,Mob t,ManasSkillInstance i,Vec3 center,float radius,int duration,float slam,
                      BooleanSupplier authority,Runnable stock){
        if(NATIVE.get()!=null||radius!=10F||duration!=60||slam!=0F||!finite(center)||!ready(w,a,t)
            ||!authority.getAsBoolean()||!center.closerThan(a.position(),.002D))return null;
        var f=new Lift(a,t,i,w,center,authority);
        NATIVE.set(f);
        try{stock.run();return f.selected&&f.applied&&f.impulse&&f.placed&&live(f)?f:null;}
        finally{try{if(!(f.selected&&f.applied&&f.impulse&&f.placed&&live(f)))ScopedNightmareHybridStatus.revoke(f);}
            finally{NATIVE.remove();}}
    }
    static void unmarked(Runnable stock){
        var saved=NATIVE.get();NATIVE.remove();
        try{stock.run();}finally{if(saved!=null)NATIVE.set(saved);}
    }
    static void end(Lift f,boolean accepted){
        if(f==null)return;
        f.authority=accepted;
        if(accepted&&live(f))return;
        f.authority=false;ScopedNightmareHybridStatus.revoke(f);
    }
    public static List<LivingEntity> roster(ServerLevel w,LivingEntity a,Entity skipped,Vec3 center,double radius,
                                          Supplier<List<LivingEntity>> stock){
        var f=NATIVE.get();
        if(f==null||f.a!=a)return stock.get();
        if(f.selected||w!=f.w||skipped!=a||radius!=10D||!center.equals(f.center.add(0D,1D,0D))||!live(f))return List.of();
        var targets=stock.get();if(targets.stream().noneMatch(e->e==f.t))return List.of();
        f.selected=true;return List.of(f.t);
    }
    public static boolean status(LivingEntity t,MobEffectInstance e,Entity a,BooleanSupplier stock){
        var f=NATIVE.get();if(f==null||f.a!=a)return stock.getAsBoolean();
        if(!f.selected||f.applied||t!=f.t||e==null||!e.is(NightmareMobEffects.WEIGHTLESS)||!live(f)||!noModifiers(f.t)
            ||t.hasEffect(e.getEffect()))return false;
        f.effect=e;EFFECTS.put(e,f);INSTALL.set(f);
        try{
            boolean result=ScopedNightmareHybridStatus.plainRefresh(f,t,e,60,0,()->live(f),stock);
            f.applied=result&&f.modifiers.size()==2&&t.getEffect(e.getEffect())==e;
            return f.applied;
        }finally{
            try{if(!f.applied){ScopedNightmareHybridStatus.revoke(f);if(t.getEffect(e.getEffect())!=e)EFFECTS.remove(e,f);}}finally{INSTALL.remove();}
        }
    }
    private static boolean safeMotion(Lift f,Vec3 v){
        return live(f)&&finite(v)&&Math.abs(v.x)<=.8D&&Math.abs(v.z)<=.8D&&v.y>=-.4D&&v.y<=1D
            &&empty(f.w,f.t,f.t.getBoundingBox().expandTowards(v).inflate(.12D,0D,.12D));
    }
    public static void impulse(LivingEntity t,Vec3 v,Runnable stock){
        var f=NATIVE.get();if(f==null){stock.run();return;}
        if(t!=f.t||!f.applied||f.impulse||!v.equals(t.getDeltaMovement().add(0D,.5D,0D))||!safeMotion(f,v))return;
        stock.run();f.impulse=t.getDeltaMovement().equals(v);
    }
    public static boolean marked(LivingEntity t){
        var f=NATIVE.get();return f==null||t==f.t&&f.applied&&f.impulse&&live(f);
    }
    public static boolean tag(CompoundTag tag,String key){
        var f=NATIVE.get();return f==null||tag==f.t.getPersistentData()&&cleanTags(f.t)&&(key.equals(SLAM)||key.equals(BY));
    }
    public static boolean visualization(ServerLevel w,int kind,Vec3 a,Vec3 b,float radius,int duration){
        var f=NATIVE.get();if(f==null)return true;
        return (f.placed=f.impulse&&live(f)&&w==f.w&&kind==5&&a.equals(f.center)&&b.equals(f.center)&&radius==10F&&duration==60);
    }
    public static boolean naturalExpiry(LivingEntity t,MobEffectInstance e){
        var f=EFFECTS.get(e);return f==null||f.t!=t||!ScopedNightmareHybridStatus.ownsCarrier(e);
    }
    public static boolean statusTick(LivingEntity t,int amp,BooleanSupplier stock){
        var e=t.getEffect(NightmareMobEffects.WEIGHTLESS);var f=EFFECTS.get(e);var before=MOTION.get();
        if(f==null||f.t!=t||!ScopedNightmareHybridStatus.ownsCarrier(e)){
            MOTION.remove();try{return stock.getAsBoolean();}finally{if(before!=null)MOTION.set(before);}
        }
        if(amp!=0||!f.applied||!f.authority||!live(f))return true;
        MOTION.set(f);f.motionCommitted=false;
        try{return stock.getAsBoolean();}finally{if(before==null)MOTION.remove();else MOTION.set(before);}
    }
    public static void tickMotion(LivingEntity t,double x,double y,double z,Runnable stock){
        var f=MOTION.get();if(f==null){stock.run();return;}
        var v=new Vec3(x,y,z);
        if(f.t!=t||!safeMotion(f,v))return;
        stock.run();f.motionCommitted=t.getDeltaMovement().equals(v);
    }
    public static boolean motionCommitted(LivingEntity t){
        var f=MOTION.get();return f==null||f.t==t&&f.motionCommitted&&live(f);
    }
    public static void stockAttrs(LivingEntity t,MobEffectInstance e,Runnable stock){
        var f=INSTALL.get();
        if(f==null||e!=f.effect||t!=f.t){stock.run();return;}
        if(!live(f)||t.getEffect(e.getEffect())!=e||!noModifiers(f.t))return;
        ATTR.set(f);try{stock.run();}finally{ATTR.remove();}
    }
    public static boolean removeAttr(AttributeInstance a,ResourceLocation id,BooleanSupplier stock){
        var f=ATTR.get();
        if(f==null||!STANCE.equals(id))return stock.getAsBoolean();
        return a.getModifier(id)==null&&stock.getAsBoolean(); // never displace another system's modifier.
    }
    public static void addAttr(AttributeInstance a,AttributeModifier m,Runnable stock){
        var f=ATTR.get();
        if(f==null||!STANCE.equals(m.id())){stock.run();return;}
        if(!live(f)||!m.id().equals(STANCE)||a.getModifier(STANCE)!=null||
            m.operation()!=AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL||
            !(a==f.t.getAttribute(Attributes.GRAVITY)&&m.amount()==-1D
             ||a==f.t.getAttribute(Attributes.MOVEMENT_SPEED)&&m.amount()==-.6D))return;
        a.addTransientModifier(m);
        if(a.getModifier(STANCE)==m)f.modifiers.put(a,m);
    }
    public static void removeAttrs(LivingEntity t,MobEffectInstance e,Runnable stock){
        var f=EFFECTS.get(e);
        if(f==null||f.t!=t){stock.run();return;}
        EFFECTS.remove(e,f);
        for(var row:f.modifiers.entrySet())if(row.getKey().getModifier(STANCE)==row.getValue())row.getKey().removeModifier(STANCE);
        f.modifiers.clear();
    }
    private ScopedZeroGravity(){}
}
