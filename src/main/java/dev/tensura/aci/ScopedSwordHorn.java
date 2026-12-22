package dev.tensura.aci;

import com.github.hvnbael.trnightmare.ability.magic.DragonSlayerKit;
import com.github.hvnbael.trnightmare.ability.magic.dualdragon.DualDragon;
import com.github.hvnbael.trnightmare.ability.magic.fire.firedragon.FireDragonMagic;
import com.github.hvnbael.trnightmare.ability.magic.water.bubble.BubbleMagic;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmareFireDragonMagicConfig;
import dev.tensura.aci.mixin.ScopedElementalDragonKitState;
import dev.tensura.aci.mixin.ScopedSwordHornAccess;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.ability.magic.Magic;
import io.github.manasmods.tensura.damage.*;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.EnergyHelper;
import java.util.*;
import java.util.function.*;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/** Exact paid Fire Dragon Horn: original Goblin, original durable Warden, native move/carry/burn. */
public enum ScopedSwordHorn implements AciApi.Adapter {
    INPUT;
    public static final String PKG="com.github.hvnbael.trnightmare.ability.magic.fire.firedragon.",
        TYPE=PKG+"FireDragonSwordHornMagic", CORE=PKG+"FireDragonMagic";
    private static final ResourceLocation ID=ResourceLocation.parse("trnightmare:fire_dragon_sword_horn");
    private static final double MP=10000D,RANGE=8D;
    private static final int TIME=6,CD=8;
    private static final class Pin {static final boolean OK=VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()
        &&OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11);}
    public interface Woven {}
    public interface Horn {
        ServerLevel aci$world();DragonSlayerKit.Striker aci$striker();Vec3 aci$from();Vec3 aci$to();Vec3 aci$dir();
        Vec3 aci$last();long aci$start();int aci$ticks();LivingEntity aci$carried();boolean aci$struck();
    }
    private record Plan(Vec3 from,Vec3 to,Vec3 dir,AABB corridor) {}
    private static final class Cast {
        final GoblinEntity a; final Warden t; final ManasSkillInstance i;final ServerLevel w;final Plan p;final int key;
        final Map<UUID,Long> fall=new HashMap<>();final long born;
        Horn row;boolean attempted,paid,begun,cooled,armed,revoked,ended;long previous=Long.MIN_VALUE;
        Cast(GoblinEntity a,Warden t,ManasSkillInstance i,int key,Plan p){
            this.a=a;this.t=t;this.i=i;this.key=key;this.p=p;w=(ServerLevel)a.level();born=w.getGameTime();
        }
    }
    private static final class Step {
        final Cast f; final Vec3 next;
        Vec3 carry;DamageSource first,second;
        int hitParts,reset;
        boolean moved,zeroA,offered,hit,burn,carriable,movedT,zeroT,release;
        Step(Cast f,Vec3 next){this.f=f;this.next=next;}
    }
    private record Fall(Cast f,LivingEntity e,int ticks,boolean[] written) {}
    private static final class Declined extends RuntimeException {Declined(){super(null,null,false,false);}}
    private static final Map<Horn,Cast> ACTIVE=new IdentityHashMap<>();
    private static final Map<LivingEntity,Cast> FALL=new IdentityHashMap<>();
    private static final ThreadLocal<Cast> INPUT_FRAME=new ThreadLocal<>(),HOLD=new ThreadLocal<>();
    private static final ThreadLocal<Step> TICK=new ThreadLocal<>(),HURT=new ThreadLocal<>();
    private static final ThreadLocal<Fall> ADD_FALL=new ThreadLocal<>();

    static ScopedSwordHorn adapter(ManasSkillInstance i){
        return Settings.enabled&&Settings.verifiedDefaults&&Settings.nightmaresMagic&&Settings.experimentalSwordHorn
            &&!Settings.legacyNativeAdapters&&Pin.OK&&i!=null&&ID.equals(i.getSkillId())&&i.getModes()==1
            &&i.getSkill() instanceof Woven&&i.getSkill() instanceof Magic&&i.getSkill().getClass().getName().equals(TYPE)?INPUT:null;
    }
    private static boolean config(GoblinEntity a,ManasSkillInstance i){
        var c=NightmareFireDragonMagicConfig.get().SwordHorn;var k=(Magic)i.getSkill();
        return c.magiculeCost==MP&&c.cooldown==CD&&c.distance==RANGE&&c.dashTicks==TIME&&c.hitRadius==.9D
            &&c.damage==180F&&c.burnSeconds==4F&&c.releaseKnockback==1.2D&&k.getDefaultCastTime()==0
            &&k.getMagiculeCost(a,i,0)==MP&&k.getAuraCost(a,i,0)==0D;
    }
    private static boolean dry(LivingEntity e){
        return e.getPose()==Pose.STANDING&&!e.isPassenger()&&!e.isVehicle()&&!e.isInLiquid()&&!e.isNoGravity()
            &&!e.isFallFlying()&&!e.onClimbable()&&!e.hasEffect(MobEffects.LEVITATION)&&!e.hasEffect(MobEffects.SLOW_FALLING)
            &&!BubbleMagic.imprisoned(e);
    }
    private static boolean identity(ServerLevel w,LivingEntity x){return x.level()==w&&w.getEntity(x.getUUID())==x&&x.isAlive()&&!x.isRemoved();}
    private static boolean pair(GoblinEntity a,Warden t,ManasSkillInstance i,ServerLevel w){
        if(!w.getServer().isSameThread()||w.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING))return false;
        if(adapter(i)==null||!identity(w,a)||!identity(w,t)||a.getTarget()!=t||t.getTarget()!=a||a.isBaby()||a.isNoAi()||t.isNoAi()
            ||a.isSleeping()||a.isUsingItem()||a.isShiftKeyDown()||!dry(a)||!dry(t)||t.isInvulnerable()||!t.isPickable()
            ||!t.canTargetEntity(a)||!DragonSlayerKit.carriable(t)||!DragonSlayerKit.enemy(a,t)
            ||!Combat.eligibleBaseDelayedAttack(a,t)||!Combat.ordinaryMovementMob(a)||StockCastOwnership.blocksAci(a)
            ||StockCastOwnership.blocksAci(t)||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)
            ||!NativeOwnership.singleOwnerLane(a,t,null)||SerpentLance.summoned(a)||SerpentLance.summoned(t)
            ||NativeOrigins.changing(a)||NativeOrigins.changing(t)||DragonForceModes.carrying(a)||GrimoireBursts.darkCrashBusy(a)
            ||DemonChannels.busy(a)||SlayerHolds.busy(a)||w.getNearestPlayer(a,48)!=null||w.getNearestPlayer(t,48)!=null
            ||i.isTemporarySkill()||i.isSubInstance()||i.shouldRemove()||i.isToggled()||!i.canInteractSkill(a)||!config(a,i))return false;
        var b=SkillAPI.getSkillsFrom(a);return b!=null&&b.getSkill(ID).orElse(null)==i;
    }
    private static boolean quiet(Cast f){
        return !FireDragonMagic.forced(f.a)&&DualDragon.active(f.a)==null
            &&!ScopedElementalDragonKitState.aci$charges().containsKey(f.a.getUUID());
    }
    private static boolean budget(Cast f){
        var a=f.a;var i=f.i;var e=TensuraStorages.getExistenceFrom(a);double max=EnergyHelper.getMaxMagicule(a);
        return !a.hasInfiniteMaterials()&&Double.isFinite(i.getMastery())&&i.getMastery()>=0D&&!i.isMastered(a)
            &&((Magic)i.getSkill()).getCastingTime(i,a)==1&&e!=null&&Double.isFinite(max)&&max>0D&&Double.isFinite(e.getMagicule())
            &&Double.isFinite(e.getAura())&&e.getMagicule()>=MP+Math.max(1D,max*.10)&&!i.onCoolDown(0)&&i.canActivateSkill(a,0);
    }
    private static boolean flat(Vec3 p){return p!=null&&Double.isFinite(p.lengthSqr())&&Math.abs(p.y)<1e-7&&Math.abs(p.lengthSqr()-1D)<1e-6;}
    private static boolean same(Vec3 a,Vec3 b){return a!=null&&b!=null&&a.distanceToSqr(b)<1e-10;}
    private static boolean loaded(ServerLevel w,AABB b){
        return w.getWorldBorder().isWithinBounds(b)&&w.hasChunksAt(BlockPos.containing(b.minX-1,b.minY-1,b.minZ-1),
            BlockPos.containing(b.maxX+1,b.maxY+1,b.maxZ+1));
    }
    private static boolean floor(ServerLevel w,Vec3 p){
        if(Math.abs(p.y-Math.rint(p.y))>1e-5)return false;
        var b=BlockPos.containing(p.x,p.y-.01,p.z);
        return w.getBlockState(b).isCollisionShapeFullBlock(w,b);
    }
    private static boolean clear(Cast f){
        return loaded(f.w,f.p.corridor)&&f.w.getEntities(f.a,f.p.corridor,e->e!=f.t&&e.isAlive()&&!e.isSpectator()).isEmpty();
    }
    private static double spacing(Cast f){return (f.a.getBbWidth()+f.t.getBbWidth())*.5D+.35D;}
    private static boolean path(ServerLevel w,LivingEntity e,Vec3 to){
        return w.noCollision(e,e.getBoundingBox().move(to.subtract(e.position())))&&floor(w,to);
    }
    private static boolean sweepPath(ServerLevel w,LivingEntity e,Vec3 to){
        Vec3 before=e.position();if(!Double.isFinite(to.lengthSqr())||before.distanceToSqr(to)>100D)return false;
        int steps=Math.max(1,(int)Math.ceil(before.distanceTo(to)*8D));
        for(int n=0;n<=steps;n++)if(!path(w,e,before.lerp(to,(double)n/steps)))return false;
        return true;
    }
    private static boolean available(Cast f){
        if(ACTIVE.size()>=16||FALL.containsKey(f.a)||FALL.containsKey(f.t))return false;
        for(Object x:ScopedSwordHornAccess.horns()){
            if(!(x instanceof Horn h))return false;
            if(h.aci$world()==f.w&&(h.aci$striker().caster()==f.a||h.aci$striker().caster()==f.t||h.aci$carried()==f.a
                ||h.aci$carried()==f.t||f.p.corridor.intersects(new AABB(h.aci$from(),h.aci$to()).inflate(4D))))return false;
        }
        return true;
    }
    private static boolean geometry(Cast f,boolean aimed){
        if(!clear(f)||!f.a.onGround()||!f.t.onGround()||f.t.getHealth()<=180F||f.t.fireImmune()
            ||!(((LivingEntity)f.t) instanceof ScopedFlameBurn.CounterHook)||!ScopedFlameBurn.vacant(f.t)
            ||!same(f.a.position(),f.p.from)||Math.abs(f.t.getY()-f.p.from.y)>1e-6D
            ||(aimed&&!same(f.a.getLookAngle().normalize(),f.p.dir))||!available(f)
            ||!sweepPath(f.w,f.a,f.p.to)||!same(DragonSlayerKit.dashEnd(f.w,f.a,f.p.dir,RANGE),f.p.to))return false;
        var last=f.p.from;
        double middle=f.a.getBbHeight()*.5D,front=f.a.getBbWidth()*.5D;
        // Preserve native first candidate, including a natural early contact (time remains to carry).
        for(int n=1;n<=TIME;n++){
            var step=f.p.from.lerp(f.p.to,(double)n/TIME);
            var a=last.add(0,middle,0);var b=step.add(0,middle,0).add(f.p.dir.scale(front));
            var roster=DragonSlayerKit.along(f.w,f.a,a,b,.9D+front);
            if(!roster.isEmpty()){
                if(n>3||roster.get(0)!=f.t)return false;
                return sweepPath(f.w,f.t,step.add(f.p.dir.scale(spacing(f))))
                    &&sweepPath(f.w,f.t,f.p.to.add(f.p.dir.scale(spacing(f))));
            }
            last=step;
        }
        return false;
    }
    private static Cast draft(Mob actor,LivingEntity target,ManasSkillInstance i,int key){
        if(actor.getClass()!=GoblinEntity.class||target==null||target.getClass()!=Warden.class||!(actor.level() instanceof ServerLevel w))return null;
        var a=(GoblinEntity)actor;var t=(Warden)target;if(!pair(a,t,i,w))return null;
        Vec3 from=a.position(),raw=t.position().subtract(from);
        if(raw.lengthSqr()<4D||raw.lengthSqr()>16D)return null;
        Vec3 d=new Vec3(raw.x,0,raw.z).normalize();if(!flat(d))return null;
        Vec3 to=from.add(d.scale(RANGE));
        var box=new AABB(from,to.add(d.scale(3D))).inflate(3D,0D,3D).expandTowards(0,5D,0);
        var f=new Cast(a,t,i,key,new Plan(from,to,d,box));
        return quiet(f)&&budget(f)&&geometry(f,false)?f:null;
    }
    static boolean aim(Mob a,LivingEntity t,ManasSkillInstance i){
        var f=draft(a,t,i,-1);if(f==null)return false;
        a.lookAt(Anchor.EYES,a.getEyePosition().add(f.p.dir));a.setYHeadRot(a.getYRot());
        return geometry(f,true);
    }
    private static boolean slot(Cast f){
        var b=TensuraStorages.getAbilityFrom(f.a);
        return b!=null&&f.key>=0&&b.isAbilityInActivePreset(f.key,f.i.getSkill(),0);
    }
    static boolean candidate(Mob a,ManasSkillInstance i){return draft(a,a.getTarget(),i,-1)!=null;}
    public AciApi.Role role(){return AciApi.Role.CONTROL;}
    public int mode(){return 0;}
    public int castTicks(Mob a,ManasSkillInstance i){return 1;}
    public double range(Mob a,ManasSkillInstance i){return RANGE;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public double priority(){return 78D;}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return draft(a,t,i,-1)!=null;}
    static boolean busy(LivingEntity a){return !ACTIVE.isEmpty()&&ACTIVE.values().stream().anyMatch(f->f.a==a||f.t==a);}
    static boolean hold(Mob a,LivingEntity t,ManasSkillInstance i,int key,int ticks,BooleanSupplier stock){
        if(ticks<0||ticks>1||HOLD.get()!=null||!aim(a,t,i))return false;
        var f=draft(a,t,i,key);if(f==null||!slot(f))return false;
        HOLD.set(f);try{return stock.getAsBoolean()&&slot(f);}finally{HOLD.remove();}
    }
    public static boolean holdVisual(LivingEntity a,ManasSkillInstance i){var f=HOLD.get();return f==null||f.a!=a||f.i!=i;}
    static boolean release(Mob a,LivingEntity t,ManasSkillInstance i,int key,Runnable stock){
        if(INPUT_FRAME.get()!=null||!aim(a,t,i))return false;
        var f=draft(a,t,i,key);if(f==null||!slot(f))return false;
        INPUT_FRAME.set(f);
        try{stock.run();f.armed=f.paid&&f.cooled&&f.row!=null&&pair(f.a,f.t,f.i,f.w)&&quiet(f);return f.armed;}
        catch(Declined no){return false;}
        finally{INPUT_FRAME.remove();if(!f.armed)revoke(f);}
    }
    public static boolean stopCharge(LivingEntity a){var f=INPUT_FRAME.get();return f==null||f.a!=a;}
    public static boolean pay(LivingEntity a,ManasSkillInstance i,int m,BooleanSupplier stock){
        var f=INPUT_FRAME.get();if(f==null||f.a!=a)return stock.getAsBoolean();
        if(f.i!=i||m!=0||f.attempted||!slot(f)||!pair(f.a,f.t,i,f.w)||!quiet(f)||!budget(f)||!geometry(f,true))return true;
        f.attempted=true;var e=TensuraStorages.getExistenceFrom(a);double mp=e.getMagicule(),ap=e.getAura();
        f.paid=!stock.getAsBoolean()&&e==TensuraStorages.getExistenceFrom(a)&&Math.abs(mp-e.getMagicule()-MP)<1e-6&&e.getAura()==ap;
        return !f.paid;
    }
    public static void start(ServerLevel w,DragonSlayerKit.Striker s,Runnable stock){
        var f=INPUT_FRAME.get();if(f==null||s.caster()!=f.a){stock.run();return;}
        if(f.begun||!f.paid||w!=f.w||!pair(f.a,f.t,f.i,w)||!slot(f)||!quiet(f)||!geometry(f,true)
            ||s.instance()!=f.i||s.magic()!=f.i.getSkill()||s.mode()!=0||s.element()!=TensuraDamageTypes.FIRE_ELEMENTAL||s.scale()!=1F)
            throw new Declined();
        f.begun=true;stock.run();if(f.row==null)throw new Declined();
    }
    public static boolean add(List<?> q,Object x,BooleanSupplier stock){
        var f=INPUT_FRAME.get();if(f==null)return stock.getAsBoolean();
        if(!f.begun||f.row!=null||q!=ScopedSwordHornAccess.horns()||!(x instanceof Horn h)||h.aci$world()!=f.w
            ||h.aci$striker().caster()!=f.a||h.aci$striker().instance()!=f.i||h.aci$ticks()!=TIME||h.aci$start()!=f.born
            ||!same(h.aci$from(),f.p.from)||!same(h.aci$to(),f.p.to)||!same(h.aci$dir(),f.p.dir)
            ||!same(h.aci$last(),f.p.from)||h.aci$carried()!=null||h.aci$struck())throw new Declined();
        if(!stock.getAsBoolean()||!q.contains(x))throw new Declined();
        f.row=h;ACTIVE.put(h,f);return true;
    }
    public static void cooldown(ManasSkillInstance i,int seconds,int mode,Runnable stock){
        var f=INPUT_FRAME.get();if(f==null||f.i!=i){stock.run();return;}
        if(!f.paid||f.row==null||f.cooled||seconds!=CD||mode!=0)throw new Declined();
        stock.run();f.cooled=i.onCoolDown(0);
    }
    private static boolean live(Cast f){
        return f!=null&&f.armed&&!f.revoked&&pair(f.a,f.t,f.i,f.w)&&quiet(f)&&clear(f);
    }
    private static boolean motion(Step s){
        return s!=null&&live(s.f)&&ACTIVE.get(s.f.row)==s.f&&s.f.w.getGameTime()==s.f.previous;
    }
    private static void invalidate(Cast f){
        f.revoked=true;
        if(FALL.get(f.a)==f)FALL.remove(f.a);
        if(FALL.get(f.t)==f)FALL.remove(f.t);
        ScopedFlameBurn.revokeByBody(f);
    }
    private static void revoke(Cast f){
        invalidate(f);
        if(f.row!=null){
            ACTIVE.remove(f.row);
            ScopedSwordHornAccess.horns().removeIf(r->r==f.row);
        }
    }
    public static void tick(MinecraftServer server,Runnable stock){
        if(!server.isSameThread()){stock.run();return;}
        if(TICK.get()!=null)return;
        FALL.entrySet().removeIf(e->e.getValue().w.getServer()==server&&!fallLive(e.getKey(),e.getValue()));
        for(var f:new ArrayList<>(ACTIVE.values()))
            if(f.w.getServer()==server&&(!live(f)||f.w.getGameTime()-f.born>=TIME))revoke(f);
        try{stock.run();}finally{TICK.remove();}
        for(var f:new ArrayList<>(ACTIVE.values()))
            if(f.w.getServer()==server&&(f.revoked||f.ended||f.row!=null&&!ScopedSwordHornAccess.horns().contains(f.row))){
                if(!f.ended)revoke(f);else ACTIVE.remove(f.row);
            }
    }
    public static Object next(MinecraftServer server,Object o){
        var f=o instanceof Horn h?ACTIVE.get(h):null;
        if(f==null||f.w.getServer()!=server){TICK.remove();return o;}
        long n=f.w.getGameTime(),age=n-f.born;
        var to=f.p.from.lerp(f.p.to,(age+1D)/TIME);
        if(age<0||age>=TIME||n<=f.previous||!live(f)||!sweepPath(f.w,f.a,to))invalidate(f);
        f.previous=n;TICK.set(new Step(f,to));return o;
    }
    public static void move(LivingEntity e,double x,double y,double z,boolean carried,Runnable stock){
        var s=TICK.get();if(s==null){stock.run();return;}
        var f=s.f;var v=new Vec3(x,y,z);
        if(!motion(s)||e!=(carried?f.t:f.a)||(!carried&&s.moved)
            ||(carried&&(!s.moved||s.movedT||f.row.aci$carried()!=f.t||s.carry==null))
            ||!same(v,carried?s.carry:s.next)||!sweepPath(f.w,e,v)){invalidate(f);return;}
        stock.run();
        if(!same(e.position(),v)||!motion(s)){invalidate(f);return;}
        if(carried)s.movedT=true;else s.moved=true;
    }
    public static boolean velocity(LivingEntity e,Vec3 v,boolean carried){
        var s=TICK.get();if(s==null)return true;
        return motion(s)&&v.equals(Vec3.ZERO)&&e==(carried?s.f.t:s.f.a)&&(carried?(s.zeroT=s.movedT):(s.zeroA=s.moved));
    }
    public static boolean fallWrite(LivingEntity e,float value,boolean carried){
        var s=TICK.get();return s==null||motion(s)&&value==0F&&e==(carried?s.f.t:s.f.a)&&(carried?s.zeroT:s.zeroA);
    }
    public static List<LivingEntity> along(ServerLevel w,LivingEntity a,Vec3 from,Vec3 to,double r,Supplier<List<LivingEntity>> stock){
        var s=TICK.get();if(s==null)return stock.get();
        var f=s.f;double middle=a.getBbHeight()*.5D,front=a.getBbWidth()*.5D;
        if(!motion(s)||!s.moved||w!=f.w||a!=f.a||s.offered||r!=.9D+front
            ||!same(from,f.row.aci$last().add(0,middle,0))||!same(to,s.next.add(0,middle,0).add(f.p.dir.scale(front))))return List.of();
        var roster=stock.get();if(roster.isEmpty())return roster;
        if(roster.get(0)!=f.t){invalidate(f);return List.of();}
        s.offered=true;return List.of(f.t);
    }
    public static boolean hit(DragonSlayerKit.Striker k,LivingEntity t,float n,BooleanSupplier stock){
        var s=TICK.get();if(s==null)return stock.getAsBoolean();
        if(!motion(s)||!s.offered||s.hit||t!=s.f.t||t.getHealth()<=180F||!ScopedFlameBurn.vacant(t)||n!=180F||k!=s.f.row.aci$striker()||HURT.get()!=null){
            invalidate(s.f);return false;
        }
        s.hit=true;HURT.set(s);try{return stock.getAsBoolean();}finally{HURT.remove();}
    }
    private static boolean source(Step s,DamageSource d){
        return d!=null&&d.getEntity()==s.f.a&&d.getDirectEntity()==s.f.a&&d instanceof TensuraDamageSource t
            &&t.tensura$getAbilityInstance()==s.f.i&&t.tensura$getAbilityMode()==0;
    }
    public static boolean split(Entity t,DamageSource a,float x,DamageSource b,float y,BooleanSupplier stock){
        var s=HURT.get();if(s==null||!source(s,a)&&!source(s,b))return stock.getAsBoolean();
        if(!motion(s)||t!=s.f.t||!source(s,a)||!source(s,b)||s.first!=null||!a.is(TensuraDamageTypes.FIRE_ELEMENTAL)
            ||!b.is(TensuraDamageTypes.MAGIC_GENERIC)||Math.abs(x-54F)>.0001F||Math.abs(y-126F)>.0001F)return false;
        s.first=b;s.second=a;return stock.getAsBoolean();
    }
    public static boolean half(Entity t,DamageSource d,float n,BooleanSupplier stock){
        var s=HURT.get();if(s==null||!source(s,d))return stock.getAsBoolean();
        int index=s.hitParts;
        if(!motion(s)||t!=s.f.t||index>=2||d!=(index==0?s.first:s.second)||Math.abs(n-(index==0?126F:54F))>.0001F)return false;
        s.hitParts++;return stock.getAsBoolean();
    }
    public static boolean frames(Entity t,int v,DamageSource a,DamageSource b){
        var s=HURT.get();if(s==null||!source(s,a)&&!source(s,b))return true;
        if(!motion(s)||t!=s.f.t||s.first!=b||s.second!=a)return false;
        if(v==0&&s.hitParts==1&&s.reset==0){s.reset=1;return true;}
        if(v==20&&s.hitParts==2&&s.reset==1){s.reset=2;return true;}
        return false;
    }
    public static void burn(LivingEntity t,float seconds,Runnable stock){
        var s=TICK.get();if(s==null){stock.run();return;}
        if(!motion(s)||!s.hit||s.burn||seconds!=4F||t!=s.f.t)return;
        s.burn=true;ScopedFlameBurn.nativeIgnition(s.f,t,80,()->live(s.f),stock);
    }
    static boolean ownBurn(Object body,Entity t){return body instanceof Cast f&&t==f.t&&live(f);}
    public static boolean carriable(LivingEntity t,BooleanSupplier stock){
        var s=TICK.get();if(s==null)return stock.getAsBoolean();
        return motion(s)&&s.hit&&t==s.f.t&&(s.carriable=stock.getAsBoolean());
    }
    public static Vec3 carry(ServerLevel w,LivingEntity t,Vec3 dir,double len,Supplier<Vec3> stock){
        var s=TICK.get();if(s==null)return stock.get();
        var f=s.f;var goal=s.next.add(f.p.dir.scale(spacing(f)));
        if(!motion(s)||w!=f.w||t!=f.t||f.row.aci$carried()!=t||!same(dir,goal.subtract(t.position()))
            ||Math.abs(len-t.position().distanceTo(goal))>1e-5||!sweepPath(w,t,goal)){invalidate(f);return t.position();}
        var expected=stock.get();
        if(!same(expected,goal)){invalidate(f);return t.position();}
        s.carry=expected;return expected;
    }
    public static void push(LivingEntity t,Vec3 dir,double n,Runnable stock){
        var s=TICK.get();if(s==null){stock.run();return;}
        var f=s.f;if(motion(s)&&s.movedT&&s.zeroT&&!s.release&&t==f.t&&f.row.aci$carried()==t&&same(s.next,f.p.to)
            &&same(dir,f.p.dir)&&n==1.2D){s.release=true;stock.run();}
    }
    public static void noFall(LivingEntity t,int n,boolean finish,Runnable stock){
        Cast f;var s=TICK.get();
        if(finish){
            if(s==null){stock.run();return;}f=s.f;
            if(!motion(s)||!same(f.p.to,s.next)||!s.moved||t!=f.a||n!=20)return;
            // Native grants this at end to the caster, not to the carried row.
            f.ended=s.movedT&&s.release;
            if(!f.ended){invalidate(f);return;}
        }else{
            f=INPUT_FRAME.get();if(f==null||f.a!=t){stock.run();return;}
            if(!f.paid||f.row==null||n!=TIME+20||!pair(f.a,f.t,f.i,f.w))throw new Declined();
        }
        if(ADD_FALL.get()!=null)return;
        var x=new Fall(f,t,n,new boolean[1]);ADD_FALL.set(x);
        try{
            stock.run();
            if(x.written[0]&&Long.valueOf(f.w.getGameTime()+n).equals(f.fall.get(t.getUUID())))FALL.put(t,f);
        }finally{ADD_FALL.remove();}
    }
    public static Object merge(Map<?,?> map,Object id,Object n,BiFunction<?,?,?> combine,LivingEntity t,int ticks,
        BiFunction<Map<?,?>,Object,Object> stock){
        var x=ADD_FALL.get();if(x==null||x.e!=t)return stock.apply(map,combine);
        if(x.ticks!=ticks||x.written[0]||!t.getUUID().equals(id)||!Long.valueOf(x.f.w.getGameTime()+ticks).equals(n))return null;
        x.written[0]=true;return stock.apply(x.f.fall,combine);
    }
    public static boolean nativeFallReset(LivingEntity e,float d){var h=ADD_FALL.get();return h==null||h.e!=e||h.written[0]&&d==0F;}
    private static boolean fallLive(LivingEntity t,Cast f){
        var end=f.fall.get(t.getUUID());return f.w.getServer().isSameThread()&&t==f.a&&f.armed&&!f.revoked
            &&end!=null&&end>=f.w.getGameTime()&&identity(f.w,t)&&dry(t)&&f.p.corridor.contains(t.position())
            &&pair(f.a,f.t,f.i,f.w)&&quiet(f);
    }
    public static Object fallRead(LivingEntity t,Object id,Supplier<Object> stock){
        Object v=stock.get();var f=FALL.get(t);
        if(f==null||!t.getUUID().equals(id)||!fallLive(t,f))return v;
        long truth=f.fall.get(t.getUUID());return v instanceof Long n&&n>=truth?v:Long.valueOf(truth);
    }
    private static void changed(ServerLevel w,Entity e,LivingEntity next,boolean left){
        if(!w.getServer().isSameThread())return;
        for(var f:new ArrayList<>(ACTIVE.values()))
            if(f.w==w&&(e==f.a&&(left||next!=f.t)||e==f.t&&(left||next!=f.a)))invalidate(f);
        for(var f:new ArrayList<>(FALL.values()))
            if(f.w==w&&(e==f.a&&(left||next!=f.t)||e==f.t&&(left||next!=f.a)))invalidate(f);
    }
    static void leave(EntityLeaveLevelEvent e){
        if(e.getLevel() instanceof ServerLevel w)changed(w,e.getEntity(),null,true);
    }
    static void target(LivingChangeTargetEvent e){
        if(!e.isCanceled()&&e.getEntity().level() instanceof ServerLevel w)
            changed(w,e.getEntity(),e.getNewAboutToBeSetTarget(),false);
    }
    static void stop(ServerStoppedEvent e){stopped(e.getServer());}
    public static void stopped(MinecraftServer server){
        for(var f:new ArrayList<>(ACTIVE.values()))if(f.w.getServer()==server)revoke(f);
        FALL.entrySet().removeIf(e->e.getValue().w.getServer()==server);
    }
}
