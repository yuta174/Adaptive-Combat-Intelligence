package dev.tensura.aci;

import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.ability.TensuraSkill;
import io.github.manasmods.tensura.config.ability.skill.UniqueSkillConfig;
import io.github.manasmods.tensura.damage.*;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.entity.projectile.SevererBladeProjectile;
import io.github.manasmods.tensura.registry.item.TensuraToolItems;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.ObjectSelectionHelper;
import java.util.*;
import java.util.function.*;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

public enum ScopedNativeSevererBlade implements AciApi.Adapter {
    STORM("tensura:severer",1,3,2000D,3,5,12,20F), WARP("trnightmare:camael",0,5,20000D,8,1,12,0F);
    public static final String CAMAEL="com.github.hvnbael.trnightmare.ability.skill.ultimate.CamaelSkill";
    public static final String CAMAEL_COMBAT="com.github.hvnbael.trnightmare.ability.skill.ultimate.CamaelCombat";
    public static final String SEVERER="io.github.manasmods.tensura.ability.skill.unique.SevererSkill";
    public interface StormSkillHook {}
    public interface WarpSkillHook {}
    public interface ShapeHook {ItemStack aci$sourceItem();float aci$baseDamage();Vec3 aci$ownerOffset();}
    private final ResourceLocation id;
    private final int mode,modes,cooldown,count;
    private final double mp,range;
    private final float lock;
    ScopedNativeSevererBlade(String id,int mode,int modes,double mp,int cd,int count,double range,float lock){
        this.id=ResourceLocation.parse(id);this.mode=mode;this.modes=modes;this.mp=mp;cooldown=cd;this.count=count;this.range=range;this.lock=lock;
    }
    private static final String WARP_MARK="trnightmare.camael_warp";
    private static final class Decline extends RuntimeException{Decline(){super(null,null,false,false);}}
    private static final Map<Mob,Frame> ACTIVE=new IdentityHashMap<>();
    private static final Map<SevererBladeProjectile,Frame> OWNED=new IdentityHashMap<>();
    private static final Map<SevererBladeProjectile,Boolean> MARKS=new WeakHashMap<>();
    private static final Map<Mob,Long> NEXT=new WeakHashMap<>();
    private static final ThreadLocal<Frame> INPUT=new ThreadLocal<>();
    private static final ThreadLocal<SevererBladeProjectile> TICK=new ThreadLocal<>();
    private static final ThreadLocal<Commit> HIT=new ThreadLocal<>();
    private static final class Frame {
        final ScopedNativeSevererBlade route;final Mob a,t;final ManasSkillInstance i;final int key;
        final ServerLevel w;final long start;final ItemStack sword,stamp;final float raw;
        final Set<SevererBladeProjectile> children=Collections.newSetFromMap(new IdentityHashMap<>());
        final Set<SevererBladeProjectile> spent=Collections.newSetFromMap(new IdentityHashMap<>());
        boolean attempted,paid,arm,revoked;
        Frame(ScopedNativeSevererBlade route,Mob a,Mob t,ManasSkillInstance i,int key){
            this.route=route;this.a=a;this.t=t;this.i=i;this.key=key;w=(ServerLevel)a.level();start=w.getGameTime();
            sword=a.getMainHandItem();stamp=sword.copy();raw=route==STORM?3F:(float)(a.getAttributeValue(Attributes.ATTACK_DAMAGE)*1.5D);
        }
    }
    private record Commit(Frame frame,SevererBladeProjectile body,DamageSource source){}
    static ScopedNativeSevererBlade adapter(ManasSkillInstance i){
        if(i==null||i.getSkill()==null||!Settings.scopedNativeSevererBlades||!Settings.enabled||!Settings.verifiedDefaults
            ||Settings.legacyNativeAdapters||!OfflinePackProjectileProfile.matches()||!VerifiedLanes.pinnedCore()||!StockCastOwnership.pinnedPair())return null;
        if(STORM.id.equals(i.getSkillId())&&i.getModes()==STORM.modes&&i.getSkill() instanceof StormSkillHook&&SEVERER.equals(i.getSkill().getClass().getName()))return STORM;
        if(WARP.id.equals(i.getSkillId())&&i.getModes()==WARP.modes&&i.getSkill() instanceof WarpSkillHook&&CAMAEL.equals(i.getSkill().getClass().getName()))return WARP;
        return null;
    }
    private boolean config(Mob a,ManasSkillInstance i){
        if(!(i.getSkill() instanceof TensuraSkill skill)||skill.getMagiculeCost(a,i,mode)!=mp||skill.getAuraCost(a,i,mode)!=0D)return false;
        if(this==WARP)return a.getAttributes().hasAttribute(Attributes.ATTACK_DAMAGE)
            &&Double.isFinite(a.getAttributeValue(Attributes.ATTACK_DAMAGE))&&a.getAttributeValue(Attributes.ATTACK_DAMAGE)>0
            &&a.getAttributeValue(Attributes.ATTACK_DAMAGE)<=32D&&warpDefaults(i);
        var cfg=ConfigRegistry.getConfig(UniqueSkillConfig.class);
        return cfg!=null&&cfg.Severer.magiculeCostStorm==mp&&cfg.Severer.stormNumber==count&&cfg.Severer.stormCooldown==cooldown;
    }
    private static boolean loaded(ServerLevel w,AABB box){return w.getWorldBorder().isWithinBounds(box)&&w.hasChunksAt(
        BlockPos.containing(box.minX,box.minY,box.minZ),BlockPos.containing(box.maxX,box.maxY,box.maxZ));}
    private static boolean finite(Vec3 v){return Double.isFinite(v.x)&&Double.isFinite(v.y)&&Double.isFinite(v.z);}
    private static boolean clear(ServerLevel w,Entity self,Vec3 p,Vec3 q){
        return finite(p)&&finite(q)&&loaded(w,new AABB(p,q).inflate(1))
            &&w.clip(new ClipContext(p,q,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,self)).getType()==HitResult.Type.MISS;
    }
    private static boolean plain(ItemStack s){return !s.isEmpty()&&s.getCount()==1&&!s.isEnchanted();}
    private boolean gear(Mob a){
        var blade=a.getMainHandItem();
        return plain(blade)&&a.getOffhandItem().isEmpty()&&(this==STORM?blade.is(TensuraToolItems.SPATIAL_BLADE.get())
            :blade.is(ItemTags.SWORDS)||blade.getItem() instanceof SwordItem);
    }
    private boolean pair(Mob a,Mob t,ManasSkillInstance i){
        if(t==null||adapter(i)!=this||a.getClass()!=GoblinEntity.class||t.getClass()!=Zombie.class||!(a.level() instanceof ServerLevel w)
            ||w.getDifficulty()==Difficulty.HARD||!w.getServer().isSameThread()||!a.isAlive()||!t.isAlive()||a.isBaby()||t.isBaby()
            ||a.isNoAi()||t.isNoAi()||!t.isPickable()||t.isInvulnerable()||!a.onGround()||!t.onGround()
            ||w.getEntity(a.getUUID())!=a||t.level()!=w||w.getEntity(t.getUUID())!=t||a.getTarget()!=t||t.getTarget()!=a
            ||a.isPassenger()||a.isVehicle()||t.isPassenger()||t.isVehicle()||a.isInLiquid()||t.isInLiquid()
            ||a.isSleeping()||a.isUsingItem()||a.isShiftKeyDown()||a.distanceToSqr(t)>range*range||!a.hasLineOfSight(t)
            ||w.getNearestPlayer(a,48)!=null||w.getNearestPlayer(t,48)!=null||!Combat.eligibleBaseDelayedAttack(a,t)
            ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)||!NativeOwnership.singleOwnerLane(a,t,null)
            ||NativeOrigins.changing(a)||NativeOrigins.changing(t)||SerpentLance.summoned(a)||SerpentLance.summoned(t)
            ||i.shouldRemove()||i.isTemporarySkill()||i.isSubInstance()||i.isToggled()||i.isMastered(a)
            ||!Double.isFinite(i.getMastery())||i.getMastery()<0||!i.canInteractSkill(a)||!gear(a)||!config(a,i))return false;
        var skills=SkillAPI.getSkillsFrom(a);return skills!=null&&skills.getSkill(id).orElse(null)==i;
    }
    private static boolean fund(Mob a,double mp){var e=TensuraStorages.getExistenceFrom(a);
        return e!=null&&Double.isFinite(e.getAura())&&Double.isFinite(e.getMagicule())&&e.getMagicule()>=mp+1;
    }
    private static Vec3 behind(LivingEntity t){
        return t.position().subtract(Vec3.directionFromRotation(0F,t.getYRot()).scale(t.getBbWidth()*.5D+1.2D));
    }
    private static boolean landing(Frame f,Vec3 p){return landing(f.a,f.t,f.w,p);}
    private static boolean landing(Mob a,Mob t,ServerLevel w,Vec3 p){
        var body=a.getBoundingBox().move(p.subtract(a.position()));var floor=BlockPos.containing(p.add(0,-.15,0));
        return finite(p)&&p.equals(behind(t))&&loaded(w,body.inflate(.35))&&loaded(w,new AABB(floor))
            &&w.getBlockState(floor).isFaceSturdy(w,floor,net.minecraft.core.Direction.UP)&&w.getFluidState(floor.above()).isEmpty()
            &&w.noCollision(a,body)&&!body.intersects(t.getBoundingBox())&&w.getEntities(a,body.inflate(.1),e->e instanceof LivingEntity&&e!=a).isEmpty();
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        var r=adapter(i);return r!=null&&a.getTarget() instanceof Mob t&&r.pair(a,t,i)
            &&!i.onCoolDown(r.mode)&&i.canActivateSkill(a,r.mode)&&fund(a,r.mp)&&ACTIVE.get(a)==null
            &&a.level().getGameTime()>=NEXT.getOrDefault(a,0L)
            &&(r==STORM||landing(a,t,(ServerLevel)a.level(),behind(t)));
    }
    @Override public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    @Override public int mode(){return mode;}
    @Override public boolean pressed(){return true;}
    @Override public int castTicks(Mob a,ManasSkillInstance i){return 0;}
    @Override public double priority(){return 72;}
    @Override public double range(Mob a,ManasSkillInstance i){return range;}
    @Override public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    @Override public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return t==a.getTarget()&&adapter(i)==this&&candidate(a,i);}
    static boolean aim(ScopedNativeSevererBlade r,Mob a,LivingEntity t,ManasSkillInstance i){
        if(!r.eligible(a,t,i))return false;
        if(r==WARP)return clear((ServerLevel)a.level(),a,a.getEyePosition(),t.getEyePosition());
        var w=(ServerLevel)a.level();var p=a.getEyePosition();return loaded(w,new AABB(p,p.add(a.getViewVector(1F).scale(r.lock))).inflate(3))
            &&ObjectSelectionHelper.getTargetingEntity(a,(double)r.lock,false,true)==t;
    }
    private static boolean slot(Frame f){
        var book=TensuraStorages.getAbilityFrom(f.a);return book!=null&&book.isAbilityInActivePreset(f.key,f.i.getSkill(),f.route.mode);
    }
    private static boolean current(Frame f){
        return !f.revoked&&f.route.pair(f.a,f.t,f.i)&&f.a.getMainHandItem()==f.sword&&ItemStack.matches(f.sword,f.stamp)
            &&f.w.getGameTime()-f.start<=48L&&(f.route==STORM||landing(f,behind(f.t)));
    }
    static boolean press(ScopedNativeSevererBlade r,Mob a,LivingEntity t,ManasSkillInstance i,int key,BooleanSupplier stock){
        if(INPUT.get()!=null||!(t instanceof Mob foe)||!aim(r,a,t,i))return false;
        var f=new Frame(r,a,foe,i,key);if(!slot(f))return false;INPUT.set(f);
        try{
            if(!stock.getAsBoolean()||!f.paid||!current(f)||f.children.size()!=r.count||i.getCoolDown(r.mode)!=r.cooldown)return false;
            for(var child:f.children)if(f.w.getEntity(child.getUUID())!=child||!shape(f,child))return false;
            f.arm=true;ACTIVE.put(a,f);NEXT.put(a,f.start+36);return true;
        }catch(Decline no){return false;}finally{INPUT.remove();if(!f.arm)revoked(f,true);}
    }
    private static boolean warpDefaults(ManasSkillInstance i){
        try{
            var cfg=i.getSkill().getClass().getMethod("cfg").invoke(null);if(cfg==null)return false;
            var k=cfg.getClass();return k.getField("warpCost").getDouble(cfg)==WARP.mp
                &&k.getField("warpCooldown").getInt(cfg)==WARP.cooldown&&k.getField("warpDamage").getDouble(cfg)==1.5D
                &&k.getField("warpSpeed").getDouble(cfg)==2.5D;
        }catch(ReflectiveOperationException|RuntimeException|LinkageError nope){return false;}
    }
    public static boolean debit(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier stock){
        var f=INPUT.get();if(f==null||f.a!=a)return stock.getAsBoolean();
        if(i!=f.i||mode!=f.route.mode||f.attempted||!slot(f)||!current(f)||!aim(f.route,f.a,f.t,i)||!fund(f.a,f.route.mp))return true;
        f.attempted=true;var e=TensuraStorages.getExistenceFrom(a);double m=e.getMagicule(),ap=e.getAura();
        if(stock.getAsBoolean())return true;
        f.paid=e==TensuraStorages.getExistenceFrom(a)&&Math.abs(m-e.getMagicule()-f.route.mp)<1E-6&&ap==e.getAura()&&!f.revoked;
        return !f.paid;
    }
    private static boolean shape(Frame f,SevererBladeProjectile b){
        if(b.getClass()!=SevererBladeProjectile.class||!(b instanceof ShapeHook hook)||b.getOwner()!=f.a||b.getSkill()!=f.i
            ||b.level()!=f.w||b.getMode()!=f.route.mode||hook.aci$baseDamage()!=f.raw||!ItemStack.matches(hook.aci$sourceItem(),f.stamp))return false;
        return f.route==STORM?b.getDelayTick()>=0&&b.getDelayTick()<=20&&b.getLookDistance()==f.route.lock&&finite(hook.aci$ownerOffset())
            &&hook.aci$ownerOffset().lengthSqr()<=2D&&!b.getPersistentData().contains(WARP_MARK)
            :b.getDelayTick()==0&&b.getLookDistance()==0F&&hook.aci$ownerOffset().equals(Vec3.ZERO);
    }
    private static boolean staged(Frame f,SevererBladeProjectile b){
        if(!shape(f,b)||!loaded(f.w,b.getBoundingBox().inflate(1))||!f.w.noCollision(b,b.getBoundingBox())
            ||b.position().distanceToSqr(f.a.getEyePosition())>5D||!clear(f.w,b,b.position(),f.t.getBoundingBox().getCenter()))return false;
        return f.route==STORM||b.getPersistentData().getBoolean(WARP_MARK)&&b.getDeltaMovement().lengthSqr()>6.2D
            &&b.getDeltaMovement().lengthSqr()<6.3D;
    }
    public static boolean spawn(Level w,Entity e,LivingEntity a,ManasSkillInstance i,BooleanSupplier stock){
        var f=INPUT.get();if(f==null||f.a!=a)return stock.getAsBoolean();
        if(!(e instanceof SevererBladeProjectile b)||f.i!=i||f.w!=w||!f.paid||!slot(f)||!current(f)||!staged(f,b)
            ||f.children.size()>=f.route.count||MARKS.containsKey(b))throw new Decline();
        f.children.add(b);MARKS.put(b,Boolean.TRUE);OWNED.put(b,f);
        if(!stock.getAsBoolean()||f.w.getEntity(b.getUUID())!=b||!current(f))throw new Decline();
        return true;
    }
    public static boolean marked(Entity e){return e instanceof SevererBladeProjectile b&&MARKS.containsKey(b);}
    private static void revokeBody(SevererBladeProjectile b,boolean removeNow){
        var f=OWNED.remove(b);if(f!=null){f.children.remove(b);f.spent.remove(b);if(f.children.isEmpty())ACTIVE.remove(f.a,f);}
        if(removeNow&&!b.isRemoved())b.discard();
    }
    private static void revoked(Frame f,boolean removeNow){
        f.revoked=true;ACTIVE.remove(f.a,f);
        for(var b:List.copyOf(f.children))revokeBody(b,removeNow);
    }
    private static boolean body(SevererBladeProjectile b,Frame f){
        return f!=null&&f.arm&&ACTIVE.get(f.a)==f&&shape(f,b)&&f.w.getEntity(b.getUUID())==b
            &&f.children.contains(b)&&!b.isRemoved()&&current(f)&&b.distanceToSqr(f.a)<=24D*24D;
    }
    public static void tick(SevererBladeProjectile b,Runnable stock){
        if(!marked(b)){stock.run();return;}
        var f=OWNED.get(b);
        if(!body(b,f)||!finite(b.getDeltaMovement())||b.getDeltaMovement().lengthSqr()>7D
            ||!loaded(f.w,b.getBoundingBox().expandTowards(b.getDeltaMovement()).inflate(4))){revokeBody(b,true);return;}
        var before=TICK.get();TICK.set(b);
        try{stock.run();}catch(Decline no){revokeBody(b,true);}
        finally{if(before==null)TICK.remove();else TICK.set(before);}
    }
    public static LivingEntity homing(SevererBladeProjectile b,LivingEntity a,double range,boolean first,boolean second,Supplier<LivingEntity> stock){
        if(!marked(b))return stock.get();
        var f=OWNED.get(b);if(TICK.get()!=b||!body(b,f)||a!=f.a||f.route!=STORM||range!=f.route.lock||first||!second)throw new Decline();
        var eye=f.a.getEyePosition();
        if(!loaded(f.w,new AABB(eye,eye.add(a.getViewVector(1F).scale(range))).inflate(1)))throw new Decline();
        var target=stock.get();if(target!=f.t||!clear(f.w,b,b.position(),f.t.getBoundingBox().getCenter()))throw new Decline();
        return target;
    }
    public static boolean impact(SevererBladeProjectile b,HitResult hit){
        if(!marked(b))return true;
        var f=OWNED.get(b);if(TICK.get()!=b||!body(b,f))throw new Decline();
        if(hit instanceof EntityHitResult h&&(h.getEntity()!=f.t||f.spent.contains(b)))throw new Decline();
        return true;
    }
    public static boolean hurt(SevererBladeProjectile b,Entity target,DamageSource s,float amount,BooleanSupplier stock){
        if(!marked(b))return stock.getAsBoolean();
        var f=OWNED.get(b);
        if(TICK.get()!=b||!body(b,f)||f.spent.contains(b)||target!=f.t||!clear(f.w,b,b.position(),f.t.getBoundingBox().getCenter())
            ||s.getDirectEntity()!=b||s.getEntity()!=f.a||!s.is(TensuraDamageTypes.SEVERER_BLADE)
            ||!(s instanceof TensuraDamageSource source)||source.tensura$getAbilityInstance()!=f.i||source.tensura$getAbilityMode()!=f.route.mode
            ||amount!=f.raw*2F)return false;
        f.spent.add(b);var old=HIT.get();HIT.set(new Commit(f,b,s));
        try{return stock.getAsBoolean();}finally{if(old==null)HIT.remove();else HIT.set(old);}
    }
    public static boolean permittedHit(SevererBladeProjectile b,EntityHitResult h){
        if(!marked(b))return true;
        var f=OWNED.get(b);return TICK.get()==b&&body(b,f)&&h.getEntity()==f.t&&!f.spent.contains(b);
    }
    public static boolean allowWarp(DamageSource source,LivingEntity t){
        if(!marked(source.getDirectEntity()))return true;
        var hit=HIT.get();return hit!=null&&hit.source==source&&hit.body==source.getDirectEntity()&&hit.frame.t==t
            &&hit.frame.route==WARP&&body(hit.body,hit.frame)&&landing(hit.frame,behind(t));
    }
    public static void warp(DamageSource s,LivingEntity a,LivingEntity t,Runnable stock){
        if(!marked(s.getDirectEntity())){stock.run();return;}
        if(!allowWarp(s,t)||HIT.get().frame.a!=a)return;
        try{stock.run();}catch(Decline no){/* The native blocked fallback and subsequent rotations do not run. */}
    }
    public static void teleport(LivingEntity a,double x,double y,double z,Runnable stock){
        var hit=HIT.get();
        if(hit!=null&&hit.frame.a==a&&(hit.frame.route!=WARP||!body(hit.body,hit.frame)
            ||!landing(hit.frame,new Vec3(x,y,z))))throw new Decline();
        stock.run();
    }
    static void target(LivingChangeTargetEvent e){
        if(e.isCanceled()||!(e.getEntity().level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        for(var f:List.copyOf(ACTIVE.values()))if(f.w==w&&(e.getEntity()==f.a&&e.getNewAboutToBeSetTarget()!=f.t
            ||e.getEntity()==f.t&&e.getNewAboutToBeSetTarget()!=f.a))revoked(f,false);
    }
    static void leave(EntityLeaveLevelEvent e){
        if(!(e.getLevel() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        if(e.getEntity() instanceof SevererBladeProjectile b&&marked(b))revokeBody(b,false);
        for(var f:List.copyOf(ACTIVE.values()))if(f.w==w&&(e.getEntity()==f.a||e.getEntity()==f.t))revoked(f,false);
    }
    static void tick(ServerTickEvent.Post e){
        for(var f:List.copyOf(ACTIVE.values()))if(f.w.getServer()==e.getServer()&&!current(f))revoked(f,true);
    }
    static void stop(ServerStoppedEvent e){
        for(var f:List.copyOf(ACTIVE.values()))if(f.w.getServer()==e.getServer())revoked(f,false);
        NEXT.clear();
    }
}
