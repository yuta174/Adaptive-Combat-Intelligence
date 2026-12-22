package dev.tensura.aci;

import com.github.hvnbael.trnightmare.ability.battlewill.ArtSupport;
import com.github.hvnbael.trnightmare.ability.battlewill.BattlewillHelper;
import com.github.hvnbael.trnightmare.config.ability.battlewill.NightmareBattlewillConfig;
import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.battlewill.Battlewill;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.damage.TensuraDamageTypes;
import io.github.manasmods.tensura.data.TensuraBlockTags;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.EnergyHelper;
import java.util.*;
import java.util.function.*;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.*;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Exact learned native Nightmare Blade callbacks, one original and no persistent borrowed charge/mark. */
public enum ScopedMoonNightBlade implements AciApi.Adapter {
    MOON("moonless_draw",ScopedMoonNightBlade.MOON_CLASS,8,30),
    NIGHT("night_strike",ScopedMoonNightBlade.NIGHT_CLASS,16,0);
    private static final String PKG="com.github.hvnbael.trnightmare.ability.battlewill.";
    public static final String MOON_CLASS=PKG+"MoonlessDrawSkill", NIGHT_CLASS=PKG+"NightStrikeSkill";
    public interface Hook {}
    private static final String MARK="NightStrikeTarget", CHARGE="MoonlessCharging", LAST="MoonlessLastHeld";
    private static final ResourceLocation SLOW=ResourceLocation.parse("trnightmare:moonless_draw_slow");
    private static final double NIGHT_PART=12500D, NIGHT_PRESS=2D*NIGHT_PART, MOON_COST=8000D;
    private final ResourceLocation id;
    private final String type;
    private final int reach, windup;
    ScopedMoonNightBlade(String path,String name,int reach,int windup){
        id=ResourceLocation.parse("trnightmare:"+path);type=name;this.reach=reach;this.windup=windup;
    }
    private static final class Profile {static final boolean EXACT=OfflinePackProjectileProfile.matches();}
    private static final Map<Mob,F> MOONS=new IdentityHashMap<>();
    private static final Map<Mob,F> NIGHTS=new IdentityHashMap<>();
    private static final ThreadLocal<F> INPUT=new ThreadLocal<>();
    private static final class Declined extends RuntimeException{Declined(){super(null,null,false,false);}}
    private static final class F {
        final ScopedMoonNightBlade lane;final Mob a,t;final ManasSkillInstance i;final int key;final ServerLevel w;
        final CompoundTag state;final boolean detonate;final long born;
        int tick=-1, fees;
        boolean started, held, release, released, watched, paying, query, selected, moved, spin, marked, reset, frames, hit, accepted, healed, cd, revoked;
        AttributeModifier slow;Vec3 from,end,look;float raw;
        F(ScopedMoonNightBlade r,Mob a,Mob t,ManasSkillInstance i,int key,F old){
            lane=r;this.a=a;this.t=t;this.i=i;this.key=key;w=(ServerLevel)a.level();
            state=old==null?new CompoundTag():old.state;detonate=old!=null;born=w.getGameTime();
        }
    }
    static ScopedMoonNightBlade adapter(ManasSkillInstance i){
        if(i==null||!(i.getSkill() instanceof Hook)||i.getModes()!=1||!Settings.experimentalMoonNightBlade
            ||!Settings.enabled||!Settings.verifiedDefaults||!Settings.nightmaresMagic||Settings.legacyNativeAdapters
            ||!Profile.EXACT||!VerifiedLanes.pinnedCore()||!StockCastOwnership.pinnedPair())return null;
        for(var r:values())if(r.id.equals(i.getSkillId())&&r.type.equals(i.getSkill().getClass().getName()))return r;
        return null;
    }
    private static boolean tuned(ScopedMoonNightBlade r,Mob a,ManasSkillInstance i){
        if(!(i.getSkill() instanceof Battlewill b))return false;
        if(r==MOON){
            var c=ArtSupport.cfg().MoonlessDraw;
            return c!=null&&c.auraCost==MOON_COST&&c.maxChargeTicks==30&&c.chargeSlow==.6D&&c.dashRange==8D
                &&c.hitRadius==1.4D&&c.baseDamage==80D&&c.attackMultiplier==1.5D&&c.minChargeFraction==.4D
                &&c.fullChargeCrit==1.5D&&c.counterMultiplier==1.3D&&c.cooldownSeconds==8
                &&b.getAuraCost(a,i,0)==MOON_COST&&b.getMagiculeCost(a,i,0)==0D;
        }
        var root=ConfigRegistry.getConfig(NightmareBattlewillConfig.class);
        var c=root==null?null:root.NightStrike;
        return c!=null&&c.auraCost==NIGHT_PART&&c.range==16D&&c.strikeMultiplier==2D&&c.detonationMultiplier==10D&&c.cooldownSeconds==15
            &&b.getAuraCost(a,i,0)==NIGHT_PART&&b.getMagiculeCost(a,i,0)==NIGHT_PART;
    }
    private static boolean ownActualTag(ScopedMoonNightBlade r,ManasSkillInstance i){
        var n=i.getTag();return n==null||(r==NIGHT?!n.contains(MARK):!n.getBoolean(CHARGE));
    }
    private static boolean actor(ScopedMoonNightBlade r,Mob a,ManasSkillInstance i){
        if(r==null||adapter(i)!=r||a.getClass()!=GoblinEntity.class||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()
            ||w.getEntity(a.getUUID())!=a||!a.isAlive()||a.isRemoved()||a.isNoAi()||a.isBaby()||a.isPassenger()||a.isVehicle()
            ||a.isInLiquid()||a.isUsingItem()||a.isSleeping()||a.isShiftKeyDown()||ArtSupport.noForcedMove(a)
            ||StockCastOwnership.blocksAci(a)||NativeOrigins.changing(a)||!NativeOwnership.confirmedUnowned(a)||SerpentLance.summoned(a)
            ||w.getNearestPlayer(a,64)!=null||i.shouldRemove()||i.isTemporarySkill()||i.isSubInstance()||i.isToggled()
            ||!Double.isFinite(i.getMastery())||i.getMastery()<0||!i.canInteractSkill(a)||!ownActualTag(r,i)||!tuned(r,a,i))return false;
        var b=SkillAPI.getSkillsFrom(a);
        return b!=null&&b.getSkill(r.id).orElse(null)==i&&a.getAttributes().hasAttribute(Attributes.ATTACK_DAMAGE)
            &&a.getAttributes().hasAttribute(Attributes.MOVEMENT_SPEED);
    }
    private static boolean pair(ScopedMoonNightBlade r,Mob a,Mob t,ManasSkillInstance i){
        if(!actor(r,a,i)||t.getClass()!=Zombie.class||t.level()!=a.level()||a.getTarget()!=t||t.getTarget()!=a
            ||!t.isAlive()||t.isRemoved()||t.isNoAi()||t.isBaby()||t.isInvulnerable()||!t.isPickable()||t.isPassenger()||t.isVehicle()
            ||!t.onGround()||t.isInLiquid()||Math.abs(a.getY()-t.getY())>.05D||!a.hasLineOfSight(t)||!ArtSupport.validTarget(a,t)
            ||!Combat.eligibleBaseDelayedAttack(a,t)||!NativeOwnership.confirmedUnowned(t)||!NativeOwnership.singleOwnerLane(a,t,null)
            ||StockCastOwnership.blocksAci(t)||NativeOrigins.changing(t)||SerpentLance.summoned(t))return false;
        var w=(ServerLevel)a.level();double dmg=a.getAttributeValue(Attributes.ATTACK_DAMAGE);
        return w.getEntity(t.getUUID())==t&&w.getNearestPlayer(t,64)==null&&Double.isFinite(dmg)&&dmg>0D&&dmg<=30D
            &&a.distanceToSqr(t)<=r.reach*r.reach;
    }
    private static boolean funds(F f,int stages){
        var s=TensuraStorages.getExistenceFrom(f.a);
        double aura=f.lane==MOON?MOON_COST:NIGHT_PRESS*stages, mp=f.lane==MOON?0D:aura;
        double max=EnergyHelper.getMaxAura(f.a);
        return s!=null&&Double.isFinite(max)&&max>0D&&Double.isFinite(s.getAura())&&Double.isFinite(s.getMagicule())
            &&s.getAura()>=aura+Math.max(1D,max*.1D)&&s.getMagicule()>=mp;
    }
    private static boolean slot(F f){
        var s=TensuraStorages.getAbilityFrom(f.a);
        return s!=null&&s.isAbilityInActivePreset(f.key,f.i.getSkill(),0);
    }
    private static boolean armed(F f){
        return !f.revoked&&slot(f)&&pair(f.lane,f.a,f.t,f.i)&&f.i.canActivateSkill(f.a,0)&&!f.i.onCoolDown(0)
            &&(f.lane==MOON||Combat.authorizesDirectPress(f.a,f.t,f.i,0));
    }
    private static boolean aliveActor(F f){
        return slot(f)&&actor(f.lane,f.a,f.i)&&f.a.level()==f.w;
    }
    private static boolean loaded(ServerLevel w,AABB b){
        return w.getWorldBorder().isWithinBounds(b)&&w.hasChunksAt(BlockPos.containing(b.minX,b.minY,b.minZ),
            BlockPos.containing(b.maxX,b.maxY,b.maxZ));
    }
    private static boolean safe(F f,Vec3 from,Vec3 end){
        var delta=end.subtract(from);double length=delta.length();
        if(!Double.isFinite(length)||length<1.0D||length>17D||Math.abs(delta.y)>.05D)return false;
        AABB feet=f.a.getBoundingBox().move(from.subtract(f.a.position())),finish=feet.move(delta);
        var env=feet.minmax(finish).inflate(.25D,.2D,.25D);
        if(!loaded(f.w,env)||finish.inflate(.08D).intersects(f.t.getBoundingBox())
            ||!f.w.getEntities(f.a,env,e->e!=f.t&&e.isAlive()&&e.isPickable()).isEmpty())return false;
        int steps=(int)Math.ceil(length*4D);
        for(int n=0;n<=steps;n++){
            var body=feet.move(delta.scale((double)n/steps));var p=BlockPos.containing(body.minX,body.minY-.05D,body.minZ);
            if(f.w.getBlockCollisions(f.a,body.deflate(.001D)).iterator().hasNext())return false;
            int x2=BlockPos.containing(body.maxX,0,0).getX(),z2=BlockPos.containing(0,0,body.maxZ).getZ();
            for(int x=p.getX();x<=x2;x++)for(int z=p.getZ();z<=z2;z++){
                var floor=new BlockPos(x,p.getY(),z);
                if(!f.w.getBlockState(floor).isFaceSturdy(f.w,floor,Direction.UP))return false;
                for(int y=floor.getY();y<=BlockPos.containing(0,body.maxY,0).getY();y++){
                    var q=new BlockPos(x,y,z);var s=f.w.getBlockState(q);
                    if(!f.w.getFluidState(q).isEmpty()||s.is(TensuraBlockTags.SKILL_NOT_TELEPORTABLE))return false;
                }
            }
        }
        return f.w.noCollision(f.a,finish.deflate(.001D));
    }
    private static double lineDistance(Vec3 from,Vec3 to,Vec3 point){
        var d=to.subtract(from);double q=Math.max(0D,Math.min(1D,point.subtract(from).dot(d)/d.lengthSqr()));
        return from.add(d.scale(q)).distanceTo(point);
    }
    private static boolean plan(F f){
        var a=f.a;var t=f.t;f.from=a.position();f.look=a.getLookAngle().normalize();
        if(f.lane==NIGHT){
            if(f.detonate)return f.state.hasUUID(MARK)&&f.state.getUUID(MARK).equals(t.getUUID());
            var e=a.getEyePosition();
            if(!loaded(f.w,new AABB(e,e.add(f.look.scale(16D))).inflate(2D))||BattlewillHelper.getTarget(a,16D)!=t)return false;
            var dest=t.position().subtract(t.getLookAngle().scale(1.5D));
            f.end=new Vec3(dest.x,t.getY(),dest.z);
        }else{
            if(Math.abs(f.look.y)>1e-6D)return false;
            f.end=f.from.add(f.look.scale(8D));
            if(!loaded(f.w,new AABB(f.from,f.end).inflate(2D)))return false;
            for(double y:new double[]{.3D,a.getBbHeight()*.9D}){
                var s=f.from.add(0,y,0);
                if(f.w.clip(new ClipContext(s,s.add(f.look.scale(8D)),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,a))
                     .getType()!=HitResult.Type.MISS)return false;
            }
            var offset=new Vec3(0,a.getBbHeight()*.55D,0);
            var start=f.from.add(offset);var end=f.end.add(offset);
            var middle=t.position().add(0,t.getBbHeight()*.5D,0);
            var box=new AABB(start,end).inflate(1.4D);
            if(!box.intersects(t.getBoundingBox())||lineDistance(start,end,middle)>1.4D+t.getBbWidth()*.5D
                ||!f.w.getEntitiesOfClass(LivingEntity.class,box,x->x!=t&&ArtSupport.validTarget(a,x)).isEmpty())return false;
        }
        return safe(f,f.from,f.end);
    }
    private static AttributeModifier slow(Mob a){
        var attr=a.getAttribute(Attributes.MOVEMENT_SPEED);return attr==null?null:attr.getModifier(SLOW);
    }
    private static F pending(Mob a){
        var f=NIGHTS.get(a);return f!=null&&!f.revoked&&f.w.getGameTime()-f.born<=120L?f:null;
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        var r=adapter(i);if(r==null||!(a.getTarget() instanceof Mob t)||!pair(r,a,t,i)||!a.onGround()
            ||i.onCoolDown(0)||!i.canActivateSkill(a,0))return false;
        var f=r==NIGHT?pending(a):null;
        if(f!=null&&(f.i!=i||f.t!=t||f.w.getGameTime()==f.born))return false;
        if(r==MOON){
            var active=MOONS.get(a);
            return active==null?a.distanceToSqr(t)>=4D&&slow(a)==null&&funds(new F(r,a,t,i,-1,null),1)
                :active.i==i&&active.t==t&&!active.revoked;
        }
        return f!=null?funds(f,1):a.distanceToSqr(t)>=4D&&t.getHealth()>2D*a.getAttributeValue(Attributes.ATTACK_DAMAGE)
            &&funds(new F(r,a,t,i,-1,null),2);
    }
    static boolean aim(Mob a,LivingEntity x,ManasSkillInstance i){
        if(x!=a.getTarget()||!(x instanceof Mob t)||!candidate(a,i))return false;
        var r=adapter(i);
        var point=r==MOON?new Vec3(t.getX(),a.getEyeY(),t.getZ()):t.getBoundingBox().getCenter();
        a.lookAt(Anchor.EYES,point);a.setYHeadRot(a.getYRot());
        return plan(new F(r,a,t,i,-1,r==NIGHT?pending(a):null));
    }
    @Override public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    @Override public int mode(){return 0;}
    @Override public boolean pressed(){return this==NIGHT;}
    @Override public double range(Mob a,ManasSkillInstance i){return reach;}
    @Override public int castTicks(Mob a,ManasSkillInstance i){return windup;}
    @Override public double priority(){return this==NIGHT?88D:73D;}
    @Override public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    @Override public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return t==a.getTarget()&&candidate(a,i);}
    @Override public double estimatedMagiculeCost(Mob a,LivingEntity t,ManasSkillInstance i,double advertised){
        return this==NIGHT?NIGHT_PRESS*(pending(a)==null?2:1):0D;
    }
    static boolean press(Mob a,LivingEntity target,ManasSkillInstance i,int key,BooleanSupplier stock){
        if(INPUT.get()!=null||!aim(a,target,i)||!(target instanceof Mob t)||MOONS.containsKey(a))return false;
        var r=adapter(i);var old=r==NIGHT?pending(a):null;if(old!=null&&old.key!=key)return false;
        var f=new F(r,a,t,i,key,old);
        if(!armed(f)||!plan(f))return false;
        INPUT.set(f);
        try{
            if(!stock.getAsBoolean()||!f.started)return false;
            if(r==MOON){
                if(!f.state.getBoolean(CHARGE)||f.slow==null||f.slow.amount()!=-.6D
                    ||f.slow.operation()!=AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL)return false;
                MOONS.put(a,f);return true;
            }
            if(f.fees!=2||!f.hit)return false;
            if(f.detonate)return !f.state.contains(MARK)&&f.cd;
            if(!f.moved||!f.state.hasUUID(MARK)||!f.state.getUUID(MARK).equals(t.getUUID()))return false;
            if(pair(r,a,t,i))NIGHTS.put(a,f);
            return true;
        }catch(Declined no){return false;}
        finally{
            INPUT.remove();
            if(old!=null)NIGHTS.remove(a,old);
            if(r==MOON&&MOONS.get(a)!=f&&f.started)abandon(f);
        }
    }
    static boolean drive(Mob a,LivingEntity target,ManasSkillInstance i,int key,int tick,BooleanSupplier hold,Runnable release){
        var f=MOONS.get(a);
        if(f==null||INPUT.get()!=null||f.t!=target||f.i!=i||f.key!=key||tick!=f.tick+1||tick>30
            ||slow(a)!=f.slow||!armed(f)||!aim(a,target,i)||!plan(f)||!funds(f,1))return false;
        f.tick=tick;f.held=false;INPUT.set(f);
        try{
            // Stock also receives the genuine hold tick at full charge and can play its full-charge cue.
            if(!hold.getAsBoolean()||!f.held||!f.state.getBoolean(CHARGE)||f.state.getLong(LAST)!=f.w.getGameTime())return false;
            if(tick<30)return armed(f)&&slow(a)==f.slow;
            f.release=true;release.run();
            if(f.fees==1&&f.moved&&f.hit&&f.cd)Combat.directOutcome(a,f.t,f.lane.id,f.accepted);
            return false;
        }catch(Declined no){return false;}
        finally{INPUT.remove();}
    }
    private static void foreign(F f,Runnable stock){
        if(f==null){stock.run();return;}
        INPUT.remove();try{stock.run();}finally{INPUT.set(f);}
    }
    public static void slowApply(LivingEntity a,net.minecraft.core.Holder<Attribute> field,ResourceLocation id,double amount,
                                 AttributeModifier.Operation op,Runnable stock){
        var f=INPUT.get();if(f==null){stock.run();return;}
        if(f.lane!=MOON||f.a!=a||!f.started||f.slow!=null||!armed(f)||field!=Attributes.MOVEMENT_SPEED
            ||!SLOW.equals(id)||amount!=-.6D||op!=AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL||slow(f.a)!=null)throw new Declined();
        stock.run();f.slow=slow(f.a);
        if(f.slow==null||f.slow.amount()!=amount||f.slow.operation()!=op)throw new Declined();
    }
    public static void slowCleanup(LivingEntity a,net.minecraft.core.Holder<Attribute> field,ResourceLocation id,Runnable stock){
        var f=INPUT.get();if(f==null){stock.run();return;}
        if(f.lane==MOON&&f.a==a&&field==Attributes.MOVEMENT_SPEED&&SLOW.equals(id)&&f.slow!=null&&slow(f.a)==f.slow)stock.run();
    }
    public static void pressBody(ScopedMoonNightBlade r,LivingEntity a,ManasSkillInstance i,int key,int mode,Runnable stock){
        var f=INPUT.get();
        if(f==null||f.a!=a||f.i!=i||f.lane!=r){
            if(!(r==MOON&&a instanceof Mob m&&MOONS.get(m)!=null&&MOONS.get(m).i==i))foreign(f,stock);
            return;
        }
        if(f.started)return; // same actor and same borrowed input may appear in nested native callbacks
        if(f.key!=key||mode!=0||!armed(f))throw new Declined();
        f.started=true;stock.run();
    }
    public static boolean held(LivingEntity a,ManasSkillInstance i,int tick,int mode,BooleanSupplier stock){
        var f=INPUT.get();
        if(f==null||f.a!=a||f.i!=i||f.lane!=MOON){
            if(a instanceof Mob m&&MOONS.get(m)!=null&&MOONS.get(m).i==i)return false;
            if(f==null)return stock.getAsBoolean();
            INPUT.remove();try{return stock.getAsBoolean();}finally{INPUT.set(f);}
        }
        if(f.held||f.release||f.tick!=tick||mode!=0||!armed(f))return false;
        f.held=true;return stock.getAsBoolean();
    }
    public static void releaseBody(LivingEntity a,ManasSkillInstance i,int tick,int key,int mode,Runnable stock){
        var f=INPUT.get();
        if(f==null||f.a!=a||f.i!=i||f.lane!=MOON){
            if(!(a instanceof Mob m&&MOONS.get(m)!=null&&MOONS.get(m).i==i))foreign(f,stock);
            return;
        }
        if(f.released)return;
        if(f.key!=key||mode!=0||tick!=30||f.tick!=30||!f.release||!armed(f))throw new Declined();
        f.released=true;stock.run();
    }
    public static void watch(LivingEntity a,ManasSkillInstance i,Runnable stock){
        var f=a instanceof Mob m?MOONS.get(m):null;
        if(f==null||f.i!=i){foreign(INPUT.get(),stock);return;}
        if(INPUT.get()!=null)return;
        if(f.revoked||!pair(f.lane,f.a,f.t,f.i)||f.w.getGameTime()-f.born>33L||slow(f.a)!=f.slow){
            finish(f.a,f.i);return;
        }
        INPUT.set(f);f.watched=true;
        try{stock.run();}finally{f.watched=false;INPUT.remove();}
    }
    public static CompoundTag state(ManasSkillInstance i,Supplier<CompoundTag> stock){
        var f=INPUT.get();return f!=null&&f.i==i?f.state:stock.get();
    }
    public static boolean debit(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier stock){
        var f=INPUT.get();if(f==null||f.a!=a)return stock.getAsBoolean();
        if(f.lane!=NIGHT||f.i!=i||mode!=0||!f.started||f.fees!=0||!armed(f)
            ||!funds(f,f.detonate?1:2)||!plan(f))return true;
        return charge(f,NIGHT_PART,NIGHT_PART,stock);
    }
    public static boolean flat(LivingEntity a,double aura,double magic,BooleanSupplier stock){
        var f=INPUT.get();if(f==null||f.a!=a)return stock.getAsBoolean();
        if(!armed(f)||f.paying)return true;
        if(f.lane==MOON){
            if(!f.released||f.fees!=0||f.state.getBoolean(CHARGE)||aura!=MOON_COST||magic!=0D
                ||!funds(f,1)||!plan(f))return true;
            return charge(f,aura,magic,stock);
        }
        // Native captured-target branch consumes the record before its second independent fee.
        if(f.fees!=1||aura!=NIGHT_PART||magic!=NIGHT_PART||!f.selected
            ||(f.detonate?f.state.contains(MARK):f.end==null||f.from==null||a.position().distanceToSqr(f.from)>1e-12D
                ||!safe(f,f.from,f.end)))return true;
        return charge(f,aura,magic,stock);
    }
    private static boolean charge(F f,double aura,double magic,BooleanSupplier stock){
        if(f.paying)return true;
        var s=TensuraStorages.getExistenceFrom(f.a);if(s==null)return true;
        double ap=s.getAura(),mp=s.getMagicule();f.paying=true;
        try{
            if(stock.getAsBoolean()||TensuraStorages.getExistenceFrom(f.a)!=s
                ||Math.abs(ap-s.getAura()-aura)>1e-6D||Math.abs(mp-s.getMagicule()-magic)>1e-6D)return true;
            f.fees++;return !armed(f);
        }finally{f.paying=false;}
    }
    public static LivingEntity ray(LivingEntity a,double range,Supplier<LivingEntity> stock){
        var f=INPUT.get();if(f==null||f.a!=a)return stock.get();
        if(f.lane!=NIGHT||f.detonate||range!=16D||f.fees!=1||f.query||!armed(f)||!plan(f))return null;
        f.query=true;
        return stock.get()==f.t&&(f.selected=true)?f.t:null;
    }
    public static Entity cached(ServerLevel w,UUID id,Supplier<Entity> stock){
        var f=INPUT.get();if(f==null)return stock.get();
        if(f.lane!=NIGHT||!f.detonate||f.fees!=1||f.query||!armed(f)||w!=f.w||!id.equals(f.t.getUUID())||f.state.contains(MARK))return null;
        f.query=true;
        return stock.get()==f.t&&(f.selected=true)?f.t:null;
    }
    public static <T extends LivingEntity> List<T> sweep(Level w,Class<T> c,AABB box,Predicate<? super T> nativeTest,Function<Predicate<? super T>,List<T>> stock){
        var f=INPUT.get();if(f==null)return stock.apply(nativeTest);
        if(f.lane!=MOON||!f.released||f.fees!=1||w!=f.w||!c.equals(LivingEntity.class)||f.query||!armed(f)||!loaded(f.w,box))throw new Declined();
        f.query=true;var out=stock.apply(e->e==f.t&&nativeTest.test(e));
        if(out.size()!=1||out.getFirst()!=f.t)throw new Declined();
        f.selected=true;return out;
    }
    public static void move(LivingEntity a,double x,double y,double z,Runnable stock){
        var f=INPUT.get();if(f==null){stock.run();return;}
        Vec3 end=new Vec3(x,y,z);
        if(a!=f.a||f.detonate||!f.selected||f.moved||!armed(f)||f.fees!=(f.lane==MOON?1:2)
            ||f.end==null||f.end.distanceToSqr(end)>1e-12D||a.position().distanceToSqr(f.from)>1e-12D||!safe(f,f.from,end))throw new Declined();
        stock.run();f.moved=a.position().distanceToSqr(end)<=1e-12D;
        if(!f.moved||!aliveActor(f))throw new Declined();
    }
    public static void velocity(LivingEntity a,Vec3 impulse,Runnable stock){
        var f=INPUT.get();if(f==null){stock.run();return;}
        if(f.lane!=MOON||a!=f.a||!f.moved||f.spin||!armed(f)||impulse.distanceToSqr(f.look.scale(.25D))>1e-12D)throw new Declined();
        f.spin=true;stock.run();
    }
    public static void motionMarker(LivingEntity a,boolean b,Runnable stock){
        var f=INPUT.get();if(f==null){stock.run();return;}
        if(f.lane!=MOON||a!=f.a||!f.spin||f.marked||!b||!armed(f))throw new Declined();
        f.marked=true;stock.run();
    }
    public static void fall(LivingEntity a,Runnable stock){
        var f=INPUT.get();if(f==null){stock.run();return;}
        if(f.lane!=MOON||a!=f.a||!f.marked||f.reset||!armed(f))throw new Declined();
        f.reset=true;stock.run();
    }
    public static void resetFrames(LivingEntity t,int count,Runnable stock){
        var f=INPUT.get();if(f==null){stock.run();return;}
        if(t!=f.t||count!=0||f.frames||!armed(f)||!f.selected||(f.lane==MOON?!f.reset||f.fees!=1:f.fees!=2||!f.detonate&&!f.moved))throw new Declined();
        double attack=f.a.getAttributeValue(Attributes.ATTACK_DAMAGE);
        f.raw=f.lane==MOON?(float)(80D+1.5D*ArtSupport.attack(f.a))*1.5F:(float)(attack*(f.detonate?10D:2D));
        if(f.lane==MOON&&(t.swingTime>0||t.isUsingItem()))f.raw*=1.3F;
        if(!Float.isFinite(f.raw)||f.raw<=0F)throw new Declined();
        f.frames=true;stock.run();
    }
    public static boolean hit(LivingEntity t,DamageSource d,float raw,BooleanSupplier stock){
        var f=INPUT.get();if(f==null)return stock.getAsBoolean();
        if(t!=f.t||!armed(f)||!f.frames||f.hit||raw!=f.raw||d.getEntity()!=f.a||d.getDirectEntity()!=f.a
            ||!d.is(f.lane==MOON?TensuraDamageTypes.AURA_SLASH:DamageTypes.MOB_ATTACK)||!(d instanceof TensuraDamageSource ts)
            ||ts.tensura$getAbilityInstance()!=f.i||ts.tensura$getAbilityMode()!=0)throw new Declined();
        f.hit=true;return f.accepted=stock.getAsBoolean();
    }
    public static void heal(LivingEntity a,float raw,Runnable stock){
        var f=INPUT.get();if(f==null){stock.run();return;}
        if(f.lane==NIGHT&&a==f.a&&f.accepted&&!f.healed&&raw==f.raw&&aliveActor(f)){f.healed=true;stock.run();}
    }
    public static void mark(CompoundTag n,String key,UUID id,Runnable stock){
        var f=INPUT.get();if(f==null){stock.run();return;}
        if(f.lane!=NIGHT||f.detonate||f.state!=n||!MARK.equals(key)||!id.equals(f.t.getUUID())
            ||!f.hit||!f.moved||f.state.contains(MARK))throw new Declined();
        stock.run();
    }
    public static void cooldown(ManasSkillInstance i,int sec,int mode,Runnable stock){
        var f=INPUT.get();if(f==null){stock.run();return;}
        if(i!=f.i||mode!=0||f.cd||!f.hit||!aliveActor(f)||(f.lane==MOON?sec!=8||!f.moved:sec!=15||!f.detonate))return;
        stock.run();f.cd=i.getCoolDown(0)==sec;
    }
    private static void abandon(F f){
        f.revoked=true;
        var attr=f.a.getAttribute(Attributes.MOVEMENT_SPEED);
        if(f.slow!=null&&attr!=null&&attr.getModifier(SLOW)==f.slow)attr.removeModifier(SLOW);
        if(!f.released&&f.started&&f.a.isAlive()&&!f.a.isRemoved()&&f.a.level()==f.w)ArtSupport.stopClip(f.a,"moonless_draw_sheath");
    }
    static void finish(Mob a,ManasSkillInstance i){
        var f=MOONS.get(a);if(f!=null&&f.i==i){MOONS.remove(a,f);abandon(f);}
    }
    private static List<F> records(){var out=new ArrayList<F>(MOONS.values());out.addAll(NIGHTS.values());return out;}
    private static void remove(F f){if(f.lane==MOON)finish(f.a,f.i);else{f.revoked=true;NIGHTS.remove(f.a,f);}}
    private static boolean changed(F f,LivingEntity e,LivingEntity next){return e==f.a&&next!=f.t||e==f.t&&next!=f.a;}
    static void targetChange(LivingChangeTargetEvent e){
        if(e.isCanceled()||!(e.getEntity().level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        var in=INPUT.get();if(in!=null&&changed(in,e.getEntity(),e.getNewAboutToBeSetTarget()))in.revoked=true;
        for(var f:records())if(f!=in&&f.w==w&&changed(f,e.getEntity(),e.getNewAboutToBeSetTarget()))remove(f);
    }
    static void leave(EntityLeaveLevelEvent e){
        if(!(e.getLevel() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        var in=INPUT.get();if(in!=null&&(e.getEntity()==in.a||e.getEntity()==in.t))in.revoked=true;
        for(var f:records())if(f!=in&&f.w==w&&(e.getEntity()==f.a||e.getEntity()==f.t))remove(f);
    }
    static void tick(ServerTickEvent.Post e){
        for(var f:records())if(f.w.getServer()==e.getServer()&&(f.revoked||f.w.getGameTime()-f.born>(f.lane==MOON?33:120)
            ||!pair(f.lane,f.a,f.t,f.i)))remove(f);
    }
    static void stopped(ServerStoppedEvent e){for(var f:records())if(f.w.getServer()==e.getServer())remove(f);}
}
