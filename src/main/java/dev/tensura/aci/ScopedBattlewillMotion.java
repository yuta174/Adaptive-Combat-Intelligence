package dev.tensura.aci;

import com.github.hvnbael.trnightmare.ability.battlewill.BattlewillHelper;
import com.github.hvnbael.trnightmare.config.ability.battlewill.NightmareBattlewillConfig;
import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.battlewill.Battlewill;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.storage.TensuraStorages;
import java.util.*;
import java.util.function.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** One native unarmed Battlewill payment, original target, and physical write scope. */
public enum ScopedBattlewillMotion implements AciApi.Adapter {
    VORTEX("vortex_punch","com.github.hvnbael.trnightmare.ability.battlewill.VortexPunchSkill",0,400,8,12D),
    SPIRAL("spiral_penetrator","com.github.hvnbael.trnightmare.ability.battlewill.SpiralPenetratorSkill",11,25000,300,3.5D);
    public static final String VORTEX_TYPE="com.github.hvnbael.trnightmare.ability.battlewill.VortexPunchSkill",
        SPIRAL_TYPE="com.github.hvnbael.trnightmare.ability.battlewill.SpiralPenetratorSkill",
        HELPER="com.github.hvnbael.trnightmare.ability.battlewill.BattlewillHelper";
    public interface Hook {}
    private static final String SCALE="PowerScale";
    private final ResourceLocation id;
    private final String type;
    private final int windup,cd;
    private final double aura,reach;
    ScopedBattlewillMotion(String id,String type,int windup,double aura,int cd,double reach){
        this.id=ResourceLocation.fromNamespaceAndPath("trnightmare",id);this.type=type;this.windup=windup;this.aura=aura;this.cd=cd;this.reach=reach;
    }
    private static final class Decline extends RuntimeException {Decline(){super(null,null,false,false);}}
    private static final Map<Mob,F> ACTIVE=new IdentityHashMap<>();
    private static final Map<Mob,Long> NEXT=new WeakHashMap<>();
    private static final ThreadLocal<F> INPUT=new ThreadLocal<>();
    private static final class F {
        final ScopedBattlewillMotion r;final Mob a,t;final ManasSkillInstance i;final ServerLevel w;final int key;
        final CompoundTag state;final long born;
        int tick=-1,fees;
        boolean entered,store,dispatch,paying,selected,pulled,writing,zeroed,moved,frame,hit,ending,released,revoked;
        Vec3 destination;
        F(ScopedBattlewillMotion r,Mob a,Mob t,ManasSkillInstance i,int key){
            this.r=r;this.a=a;this.t=t;this.i=i;this.key=key;w=(ServerLevel)a.level();born=w.getGameTime();
            state=i.getTag()==null?new CompoundTag():i.getTag().copy();
        }
    }
    static ScopedBattlewillMotion adapter(ManasSkillInstance i){
        if(i==null||!(i.getSkill() instanceof Hook)||i.getModes()!=1||!Settings.scopedBattlewillMotion||!Settings.enabled||!Settings.verifiedDefaults
            ||Settings.legacyNativeAdapters||!OfflinePackProjectileProfile.matches()||!VerifiedLanes.pinnedCore()||!StockCastOwnership.pinnedPair())return null;
        for(var r:values())if(r.id.equals(i.getSkillId())&&r.type.equals(i.getSkill().getClass().getName()))return r;
        return null;
    }
    private boolean config(Mob a,ManasSkillInstance i){
        var root=ConfigRegistry.getConfig(NightmareBattlewillConfig.class);
        if(root==null||!(i.getSkill() instanceof Battlewill b)||b.getMagiculeCost(a,i,0)!=0D||b.getAuraCost(a,i,0)!=aura||!b.canLearnSkill(i,a))return false;
        var e=TensuraStorages.getExistenceFrom(a);
        if(e==null||!Double.isFinite(e.getEP())||e.getEP()<(this==VORTEX?400000D:750000D))return false;
        if(this==VORTEX){
            var c=root.VortexPunch;return c!=null&&c.auraCost==aura&&c.range==12D&&c.cooldownSeconds==cd
                &&c.baseDamageMultiplier==2.5D&&c.masteredDamageMultiplier==5D;
        }
        var c=root.SpiralPenetrator;return c!=null&&c.auraCostPerPowerScale==aura&&c.chargeStepTicks==10&&c.maxPowerScale==10
            &&c.damageMultiplierPerPowerScale==15F&&c.cooldownSeconds==cd;
    }
    private static boolean stable(ScopedBattlewillMotion r,Mob a,Mob t,ManasSkillInstance i){
        if(r==null||t==null||adapter(i)!=r||a.getClass()!=GoblinEntity.class||t.getClass()!=Zombie.class
            ||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()||w.getDifficulty()==Difficulty.HARD||t.level()!=w
            ||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t||!a.isAlive()||!t.isAlive()||a.getTarget()!=t||t.getTarget()!=a
            ||a.isBaby()||t.isBaby()||a.isNoAi()||t.isNoAi()||!t.isPickable()||t.isInvulnerable()||a.isPassenger()||a.isVehicle()
            ||t.isPassenger()||t.isVehicle()||a.isInLiquid()||t.isInLiquid()||a.isSleeping()||a.isShiftKeyDown()||a.isUsingItem()
            ||!a.onGround()||!t.onGround()||Math.abs(a.getY()-t.getY())>.125D||a.distanceToSqr(t)>144D||!a.hasLineOfSight(t)
            ||BattlewillHelper.hasWeaponInHand(a)||!a.getMainHandItem().isEmpty()||!a.getOffhandItem().isEmpty()
            ||w.getNearestPlayer(a,64)!=null||w.getNearestPlayer(t,64)!=null||!Combat.eligibleBaseDelayedAttack(a,t)
            ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)||!NativeOwnership.singleOwnerLane(a,t,null)
            ||StockCastOwnership.blocksAci(a)||NativeOrigins.changing(a)||NativeOrigins.changing(t)||SerpentLance.summoned(a)||SerpentLance.summoned(t)
            ||i.shouldRemove()||i.isTemporarySkill()||i.isSubInstance()||i.isToggled()||!Double.isFinite(i.getMastery())||i.getMastery()<0
            ||i.isMastered(a)||!i.canInteractSkill(a)||!i.canActivateSkill(a,0)||!r.config(a,i))return false;
        var book=SkillAPI.getSkillsFrom(a);return book!=null&&book.getSkill(r.id).orElse(null)==i
            &&(r!=SPIRAL||i.getTag()==null||i.getTag().getInt(SCALE)==0);
    }
    private static boolean slot(F f){
        var s=TensuraStorages.getAbilityFrom(f.a);
        return s!=null&&s.isAbilityInActivePreset(f.key,f.i.getSkill(),0);
    }
    private static boolean live(F f){return !f.revoked&&slot(f)&&stable(f.r,f.a,f.t,f.i);}
    private static boolean budget(Mob a,double amount){
        var e=TensuraStorages.getExistenceFrom(a);
        return e!=null&&Double.isFinite(e.getAura())&&Double.isFinite(e.getMagicule())&&e.getAura()>=amount;
    }
    private static boolean loaded(ServerLevel w,AABB b){
        return w.getWorldBorder().isWithinBounds(b)&&w.hasChunksAt(BlockPos.containing(b.minX,b.minY,b.minZ),BlockPos.containing(b.maxX,b.maxY,b.maxZ));
    }
    private static Vec3 expected(ScopedBattlewillMotion r,Mob a,Mob t){
        if(r==VORTEX){var facing=a.getLookAngle();return new Vec3(a.getX()+facing.x*1.5D,a.getY(),a.getZ()+facing.z*1.5D);}
        var facing=t.position().subtract(a.position()).multiply(1D,0D,1D);
        if(facing.lengthSqr()<1e-6)return null; // reject native arbitrary fallback direction
        var aim=t.position().subtract(facing.normalize().scale(1.1D));return new Vec3(aim.x,t.getY(),aim.z);
    }
    private static boolean safe(ScopedBattlewillMotion r,Mob a,Mob t,Vec3 at){
        if(at==null||!Double.isFinite(at.x)||!Double.isFinite(at.y)||!Double.isFinite(at.z)||!(a.level() instanceof ServerLevel w))return false;
        Mob mover=r==VORTEX?t:a, stationary=r==VORTEX?a:t;
        Vec3 delta=at.subtract(mover.position());
        if(Math.abs(delta.y)>.125D||delta.lengthSqr()<.0625D||delta.lengthSqr()>(r==VORTEX?81D:16D))return false;
        var from=mover.getBoundingBox();var end=from.move(delta);var space=from.minmax(end).inflate(.05D);
        if(!loaded(w,space)||end.inflate(.05D).intersects(stationary.getBoundingBox())
            ||!w.getEntities(mover,space,e->e!=stationary&&e.isAlive()&&e.isPickable()).isEmpty())return false;
        int samples=Math.max(1,(int)Math.ceil(delta.length()*4D));
        for(int n=1;n<=samples;n++){
            double k=(double)n/samples;var step=from.move(delta.scale(k));
            var floor=BlockPos.containing(step.getCenter().x,step.minY-.125D,step.getCenter().z);
            if(!w.noCollision(mover,step)||w.getBlockState(floor).getCollisionShape(w,floor).isEmpty()
                ||!w.getFluidState(BlockPos.containing(step.getCenter())).isEmpty())return false;
        }
        return true;
    }
    private static boolean selected(ScopedBattlewillMotion r,Mob a,Mob t){
        if(!(a.level() instanceof ServerLevel w))return false;
        var eye=a.getEyePosition();return loaded(w,new AABB(eye,eye.add(a.getViewVector(1F).scale(r.reach))).inflate(1D))
            &&BattlewillHelper.getTarget(a,r.reach)==t&&safe(r,a,t,expected(r,a,t));
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        var r=adapter(i);if(r==null||!(a.getTarget() instanceof Mob t)||!stable(r,a,t,i))return false;
        var f=ACTIVE.get(a);
        if(f!=null)return f.i==i&&f.t==t&&!f.revoked;
        return a.level().getGameTime()>=NEXT.getOrDefault(a,0L)&&!i.onCoolDown(0)
            &&a.distanceToSqr(t)<=r.reach*r.reach&&(r!=VORTEX||a.distanceToSqr(t)>4D)&&budget(a,r.aura*(r==SPIRAL?2D:1D));
    }
    public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    public int mode(){return 0;}
    public boolean pressed(){return this==VORTEX;}
    public int castTicks(Mob a,ManasSkillInstance i){return windup;}
    public double range(Mob a,ManasSkillInstance i){return reach;}
    public double priority(){return 65;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return t==a.getTarget()&&candidate(a,i);}
    static boolean aim(Mob a,LivingEntity t,ManasSkillInstance i){
        var r=adapter(i);return r!=null&&t==a.getTarget()&&t instanceof Mob m&&candidate(a,i)&&selected(r,a,m);
    }
    static boolean press(Mob a,LivingEntity t,ManasSkillInstance i,int key,BooleanSupplier stock){
        var r=adapter(i);
        if(r==null||!(t instanceof Mob foe)||INPUT.get()!=null||ACTIVE.containsKey(a)||!aim(a,t,i))return false;
        var f=new F(r,a,foe,i,key);
        if(!live(f))return false;
        INPUT.set(f);NEXT.put(a,f.born+80);
        try{
            if(!stock.getAsBoolean()||!f.entered)return false;
            if(r==VORTEX)return f.fees==1&&f.moved&&f.hit&&i.getCoolDown(0)==r.cd;
            if(f.revoked)return false;
            if(f.fees!=0||f.state.getInt(SCALE)!=0||!live(f))return false;
            ACTIVE.put(a,f);return true;
        }catch(Decline refused){return false;}
        finally{INPUT.remove();}
    }
    static boolean drive(Mob a,LivingEntity t,ManasSkillInstance i,int key,int tick,BooleanSupplier hold,Runnable release){
        var f=ACTIVE.get(a);
        if(f==null||INPUT.get()!=null||f.r!=SPIRAL||f.i!=i||f.t!=t||f.key!=key||tick!=f.tick+1||tick>11
            ||!live(f)||i.onCoolDown(0)||!selected(f.r,a,f.t))return false;
        f.tick=tick;f.paying=false;INPUT.set(f);
        try{
            if(tick==11){
                if(f.fees!=1||f.state.getInt(SCALE)!=1)return false;
                f.ending=true;release.run();
                return false;
            }
            return hold.getAsBoolean()&&live(f)&&f.fees==(tick==10?1:0)&&f.state.getInt(SCALE)==f.fees;
        }catch(Decline refused){return false;}
        finally{INPUT.remove();}
    }
    static void finish(Mob a,ManasSkillInstance i){var f=ACTIVE.get(a);if(f!=null&&f.i==i){f.revoked=true;ACTIVE.remove(a,f);}}
    public static boolean scoped(LivingEntity a){var f=INPUT.get();return f!=null&&f.a==a;}
    public static boolean inputStore(LivingEntity a,ManasSkillInstance i,int key,int mode,BooleanSupplier stock){
        var f=INPUT.get();if(f==null||f.a!=a)return stock.getAsBoolean();
        if(f.i!=i||f.key!=key||mode!=0||f.tick!=-1||f.store||!live(f))return false;
        f.store=true;return stock.getAsBoolean();
    }
    public static void dispatch(LivingEntity a,ManasSkillInstance i,int key,int mode,Runnable stock){
        var f=INPUT.get();if(f==null||f.a!=a){stock.run();return;}
        if(!f.store||f.i!=i||f.key!=key||mode!=0||f.dispatch||!live(f))throw new Decline();
        f.dispatch=true;stock.run();
    }
    public static void pressBody(LivingEntity a,ManasSkillInstance i,int key,int mode,Runnable stock){
        var f=INPUT.get();
        if(f==null){stock.run();return;}
        if(f.a!=a||f.i!=i){INPUT.remove();try{stock.run();}finally{INPUT.set(f);}return;}
        if(f.key==key&&mode==0&&f.dispatch&&!f.entered&&f.tick==-1&&live(f)){
            f.entered=true;stock.run();
        }
    }
    public static void nativeCooldown(ManasSkillInstance i,int seconds,int mode,Runnable stock){
        var f=INPUT.get();
        if(f==null||f.i!=i){stock.run();return;}
        var b=SkillAPI.getSkillsFrom(f.a);
        if(f.hit&&f.moved&&seconds==f.r.cd&&mode==0&&f.a.level()==f.w&&f.w.getEntity(f.a.getUUID())==f.a
            &&NativeOwnership.confirmedUnowned(f.a)&&b!=null&&b.getSkill(f.r.id).orElse(null)==i)
            stock.run();
    }
    public static boolean held(LivingEntity a,ManasSkillInstance i,int tick,int mode,BooleanSupplier stock){
        var f=INPUT.get();if(f==null||f.a!=a||f.i!=i){
            if(a instanceof Mob m&&ACTIVE.get(m)!=null&&ACTIVE.get(m).i==i)return false;
            if(f==null)return stock.getAsBoolean();
            INPUT.remove();try{return stock.getAsBoolean();}finally{INPUT.set(f);}
        }
        return f.r==SPIRAL&&!f.ending&&tick==f.tick&&mode==0&&live(f)&&stock.getAsBoolean();
    }
    public static void releaseBody(LivingEntity a,ManasSkillInstance i,int tick,int key,int mode,Runnable stock){
        var f=INPUT.get();if(f==null||f.a!=a||f.i!=i){
            if(a instanceof Mob m&&ACTIVE.get(m)!=null&&ACTIVE.get(m).i==i)return;
            if(f==null){stock.run();return;}
            INPUT.remove();try{stock.run();}finally{INPUT.set(f);}return;
        }
        if(f.r==SPIRAL&&f.ending&&!f.released&&f.key==key&&mode==0&&tick==11&&live(f)){
            f.released=true;stock.run();
        }
    }
    public static CompoundTag state(ManasSkillInstance i,Supplier<CompoundTag> stock){
        var f=INPUT.get();return f!=null&&f.i==i&&f.r==SPIRAL?f.state:stock.get();
    }
    public static boolean debit(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier stock){
        var f=INPUT.get();if(f==null||f.a!=a||f.i!=i)return stock.getAsBoolean();
        boolean expected=f.r==VORTEX?f.fees==0&&f.entered&&f.tick==-1:
            f.tick==10&&f.fees==0&&f.state.getInt(SCALE)==0||f.tick==11&&f.ending&&f.released&&f.fees==1&&f.state.getInt(SCALE)==0;
        if(mode!=0||f.paying||!expected||!live(f)||!selected(f.r,f.a,f.t)||!budget(f.a,f.r.aura))return true;
        var e=TensuraStorages.getExistenceFrom(a);double before=e.getAura(),mp=e.getMagicule();f.paying=true;
        if(stock.getAsBoolean())return true;
        if(e!=TensuraStorages.getExistenceFrom(a)||Math.abs(before-e.getAura()-f.r.aura)>1e-6||e.getMagicule()!=mp)return true;
        f.fees++;
        return !live(f)||!selected(f.r,f.a,f.t);
    }
    public static LivingEntity target(LivingEntity a,double range,Supplier<LivingEntity> stock){
        var f=INPUT.get();if(f==null||f.a!=a)return stock.get();
        if(!live(f)||f.selected||range!=f.r.reach||f.fees!=(f.r==VORTEX?1:2))throw new Decline();
        var t=stock.get();if(t!=f.t||!live(f))throw new Decline();
        f.destination=expected(f.r,f.a,f.t);
        if(!safe(f.r,f.a,f.t,f.destination))throw new Decline();
        f.selected=true;return t;
    }
    public static void pull(LivingEntity a,LivingEntity t,Runnable stock){
        var f=INPUT.get();if(f==null||f.a!=a){stock.run();return;}
        if(f.r!=VORTEX||t!=f.t||!live(f)||!f.selected||f.pulled||!safe(f.r,f.a,f.t,f.destination))throw new Decline();
        f.pulled=f.writing=true;
        try{stock.run();}finally{f.writing=false;}
    }
    public static void zeroVelocity(LivingEntity t,Vec3 v,Runnable stock){
        var f=INPUT.get();if(f==null||!f.writing){stock.run();return;}
        if(f.r!=VORTEX||t!=f.t||!v.equals(Vec3.ZERO)||f.zeroed||!live(f)||!safe(f.r,f.a,f.t,f.destination))throw new Decline();
        f.zeroed=true;stock.run();
    }
    public static void move(LivingEntity mover,double x,double y,double z,Runnable stock){
        var f=INPUT.get();
        if(f==null||f.r==VORTEX&&!f.writing){stock.run();return;}
        if(!live(f)||!f.selected||f.moved||f.r==VORTEX&&(!f.zeroed||mover!=f.t)||f.r==SPIRAL&&mover!=f.a
            ||f.destination==null||f.destination.distanceToSqr(new Vec3(x,y,z))>1e-10||!safe(f.r,f.a,f.t,f.destination))throw new Decline();
        stock.run();
        f.moved=mover.position().distanceToSqr(f.destination)<1e-10;
        if(!f.moved)throw new Decline();
    }
    public static void clearFrame(LivingEntity t,int n,IntConsumer stock){
        var f=INPUT.get();if(f==null){stock.accept(n);return;}
        if(n!=0||t!=f.t||!f.moved||f.frame||!live(f))throw new Decline();
        f.frame=true;stock.accept(n);
    }
    public static boolean damage(LivingEntity t,DamageSource d,float amount,BooleanSupplier stock){
        var f=INPUT.get();if(f==null)return stock.getAsBoolean();
        if(!f.frame||f.hit||t!=f.t||!live(f)||d.getEntity()!=f.a||d.getDirectEntity()!=f.a||!d.is(DamageTypes.MOB_ATTACK)
            ||!(d instanceof TensuraDamageSource ts)||ts.tensura$getAbilityInstance()!=f.i||ts.tensura$getAbilityMode()!=0)return false;
        double raw=f.a.getAttributeValue(Attributes.ATTACK_DAMAGE);
        float nativeDamage=(float)(raw*(f.r==VORTEX?2.5D*BattlewillHelper.windMultiplier(f.a):15D));
        if(!Float.isFinite(amount)||amount<=0F||amount!=nativeDamage)return false;
        f.hit=true;return stock.getAsBoolean();
    }
    static void targetChange(LivingChangeTargetEvent e){
        if(e.isCanceled()||!(e.getEntity().level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        var in=INPUT.get();if(in!=null&&(e.getEntity()==in.a&&e.getNewAboutToBeSetTarget()!=in.t||e.getEntity()==in.t&&e.getNewAboutToBeSetTarget()!=in.a))in.revoked=true;
        for(var f:List.copyOf(ACTIVE.values()))if(f.w==w&&(e.getEntity()==f.a&&e.getNewAboutToBeSetTarget()!=f.t||e.getEntity()==f.t&&e.getNewAboutToBeSetTarget()!=f.a))
            finish(f.a,f.i);
    }
    static void leave(EntityLeaveLevelEvent e){
        if(!(e.getLevel() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        var in=INPUT.get();if(in!=null&&(e.getEntity()==in.a||e.getEntity()==in.t))in.revoked=true;
        for(var f:List.copyOf(ACTIVE.values()))if(f.w==w&&(e.getEntity()==f.a||e.getEntity()==f.t))finish(f.a,f.i);
    }
    static void tick(ServerTickEvent.Post e){for(var f:List.copyOf(ACTIVE.values()))if(f.w.getServer()==e.getServer()&&f.w.getGameTime()-f.born>15)finish(f.a,f.i);}
    static void stopped(ServerStoppedEvent e){for(var f:List.copyOf(ACTIVE.values()))if(f.w.getServer()==e.getServer())finish(f.a,f.i);NEXT.clear();}
}
