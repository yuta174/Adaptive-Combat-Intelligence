package dev.tensura.aci;

import com.github.hvnbael.trnightmare.ability.magic.slayer.SlayerArts;
import dev.tensura.aci.mixin.ScopedDevilZerothDefenseAccess;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import java.util.*;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;

public final class ScopedDevilZerothDefenses{
    public interface Blade{LivingEntity aci$actor();SlayerArts.Striker aci$key();long aci$until();}
    public interface Pending{LivingEntity aci$target();SlayerArts.Striker aci$key();float aci$raw();float aci$burn();}
    public interface Wall{
        ServerLevel aci$world();LivingEntity aci$actor();Vec3 aci$center();Vec3 aci$normal();Vec3 aci$right();
        double aci$width();double aci$height();long aci$until();
    }
    private static final int CAP=24;
    private static final ThreadLocal<Lease> START=new ThreadLocal<>(),HITTING=new ThreadLocal<>();
    private record Split(Lease lease,DamageSource first,DamageSource second){}
    private static final ThreadLocal<Split> SPLIT=new ThreadLocal<>();
    private static final Map<LivingEntity,Lease> BLADES=new IdentityHashMap<>();
    private static final Map<Object,Lease> WALLS=new IdentityHashMap<>(),PENDING=new IdentityHashMap<>();
    private static final class Refuse extends RuntimeException{Refuse(){super(null,null,false,false);}}
    static final class Lease{
        final Mob a,t;final ManasSkillInstance i;final SlayerArts.Striker key;final boolean wall;
        final ServerLevel w;final long until;final BooleanSupplier nativeAuthority;
        final Vec3 center,normal,right;Object body;AttributeInstance reach;AttributeModifier added;
        boolean committed,revoked;long waitTick=Long.MIN_VALUE;
        Lease(Mob a,Mob t,ManasSkillInstance i,SlayerArts.Striker k,boolean wall,BooleanSupplier d){
            this.a=a;this.t=t;this.i=i;this.key=k;this.wall=wall;nativeAuthority=d;w=(ServerLevel)a.level();
            until=w.getGameTime()+(wall?120:300);
            var v=a.getLookAngle();normal=new Vec3(v.x,0,v.z).normalize();right=new Vec3(-normal.z,0,normal.x);
            center=a.position().add(normal.scale(2.5));
        }
        Object body(){return body;}
    }
    private ScopedDevilZerothDefenses(){}
    static boolean busy(Mob a){return BLADES.containsKey(a)||WALLS.values().stream().anyMatch(p->p.a==a);}
    static boolean pair(Mob a,Mob t,ManasSkillInstance i,boolean wall){
        if(a.getClass()!=GoblinEntity.class||t.getClass()!=Zombie.class||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()
            ||t.level()!=w||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t||a.getTarget()!=t||t.getTarget()!=a
            ||!a.isAlive()||!t.isAlive()||a.isBaby()||t.isBaby()||a.isNoAi()||t.isNoAi()||!a.canAttack(t)||t.isInvulnerable()||!t.isPickable()
            ||a.isPassenger()||a.isVehicle()||t.isPassenger()||t.isVehicle()||a.isInLiquid()||t.isInLiquid()||a.isUsingItem()
            ||a.isShiftKeyDown()||a.isSleeping()||!a.hasLineOfSight(t)||a.distanceToSqr(t)>(wall?144:64)
            ||!Combat.ordinaryMovementMob(a)||!Combat.eligibleBaseDelayedAttack(a,t)||NativeOrigins.changing(a)||NativeOrigins.changing(t)
            ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)||!NativeOwnership.singleOwnerLane(a,t,null)
            ||StockCastOwnership.blocksAci(a)||StockCastOwnership.blocksAci(t)||SerpentLance.summoned(a)||SerpentLance.summoned(t)
            ||DragonForceModes.carrying(a)||DemonChannels.busy(a)||SlayerHolds.busy(a)
            ||w.getNearestPlayer(a,64)!=null||w.getNearestPlayer(t,64)!=null
            ||w.getDifficulty()==net.minecraft.world.Difficulty.HARD||i.isTemporarySkill()||i.isSubInstance()
            ||i.shouldRemove()||i.isToggled()||i.getMastery()<0||i.isMastered(a)||!i.canInteractSkill(a))return false;
        var book=SkillAPI.getSkillsFrom(a);return book!=null&&book.getSkill(i.getSkillId()).orElse(null)==i;
    }
    private static boolean loaded(ServerLevel w,AABB b){
        return b.minY>=w.getMinBuildHeight()&&b.maxY<w.getMaxBuildHeight()&&w.getWorldBorder().isWithinBounds(b)
            &&w.hasChunksAt(BlockPos.containing(b.minX,b.minY,b.minZ),BlockPos.containing(b.maxX,b.maxY,b.maxZ));
    }
    private static boolean wallVolume(ServerLevel w,Vec3 c){
        return Double.isFinite(c.lengthSqr())&&loaded(w,new AABB(c,c).inflate(6,7,6));
    }
    private static boolean safePush(ServerLevel w,LivingEntity t,Vec3 dir){
        var v=t.getDeltaMovement();
        if(!Double.isFinite(v.lengthSqr())||v.lengthSqr()>.2||!t.onGround())return false;
        var next=v.add(dir.scale(.5)).add(0,.12,0);var volume=t.getBoundingBox().expandTowards(next).inflate(.05);
        return loaded(w,volume)&&w.noCollision(t,t.getBoundingBox().move(next))
            &&w.getBlockState(BlockPos.containing(t.position().add(next.x,-.2,next.z))).isFaceSturdy(w,BlockPos.containing(t.position().add(next.x,-.2,next.z)),net.minecraft.core.Direction.UP);
    }
    static boolean pre(Mob a,Mob t,boolean wall){
        if(!(a.level() instanceof ServerLevel w)||busy(a)||BLADES.size()+WALLS.size()>=CAP)return false;
        if(wall){
            if(a.distanceToSqr(t)<6.25||a.distanceToSqr(t)>15.21||!DragonDashes.floorPose(a)||!t.onGround()||Math.abs(a.getY()-t.getY())>.5)return false;
            if(ScopedDevilZerothDefenseAccess.Walls.aci$walls().stream().anyMatch(o->!(o instanceof Wall q)||q.aci$actor()==a))return false;
            var d=t.position().subtract(a.position());var toward=new Vec3(d.x,0,d.z).normalize();
            return toward.lengthSqr()>.99&&wallVolume(w,a.position().add(toward.scale(2.5)))&&safePush(w,t,toward);
        }
        if(a.distanceToSqr(t)>20.25||!a.onGround()||!t.onGround()||ScopedDevilZerothDefenseAccess.aci$blades().containsKey(a.getUUID()))return false;
        var slot=a.getAttribute(Attributes.ENTITY_INTERACTION_RANGE);
        return slot==null||slot.getModifier(ScopedDevilZerothDefenseAccess.aci$reachId())==null;
    }
    static boolean selected(Mob a,Mob t,boolean wall){
        if(!pre(a,t,wall))return false;
        if(!wall)return true;
        var v=a.getLookAngle();var n=new Vec3(v.x,0,v.z).normalize();var toward=t.position().subtract(a.position());
        return n.lengthSqr()>.99&&toward.dot(n)>0&&Math.abs(toward.dot(new Vec3(-n.z,0,n.x)))<=1
            &&wallVolume((ServerLevel)a.level(),a.position().add(n.scale(2.5)));
    }
    static Lease begin(Mob a,Mob t,ManasSkillInstance i,SlayerArts.Striker k,boolean wall,BooleanSupplier valid){
        if(START.get()!=null||!valid.getAsBoolean()||!selected(a,t,wall))return null;
        return new Lease(a,t,i,k,wall,valid);
    }
    static boolean cast(Lease x,BooleanSupplier stock){
        if(START.get()!=null)return false;
        START.set(x);
        try{return stock.getAsBoolean()&&x.body!=null&&!x.revoked&&x.nativeAuthority.getAsBoolean();}
        catch(Refuse canceled){return false;}
        finally{START.remove();}
    }
    static void finished(Lease x,boolean ok){
        x.committed=ok;
        if(!ok){revoke(x);if(x.wall){ScopedDevilZerothDefenseAccess.Walls.aci$walls().removeIf(o->o==x.body);WALLS.remove(x.body);}}
    }
    private static boolean authority(Lease x){
        return !x.revoked&&x.w.getGameTime()<=x.until&&x.nativeAuthority.getAsBoolean();
    }
    private static boolean live(Lease x){
        if(!x.committed||!authority(x))return false;
        if(x.wall)return wallVolume(x.w,x.center);
        return ScopedDevilZerothDefenseAccess.aci$blades().get(x.a.getUUID())==x.body
            &&BLADES.get(x.a)==x&&(x.added==null||x.reach.getModifier(ScopedDevilZerothDefenseAccess.aci$reachId())==x.added);
    }
    public static Object bladeAdd(Map<?,?> map,Object id,Object raw,SlayerArts.Striker k,Supplier<Object> stock){
        var x=START.get();
        if(x==null||x.a!=k.caster()){
            var old=BLADES.get(k.caster());if(old!=null)retireBlade(old,false);return stock.get();
        }
        if(x.wall||x.key!=k||x.body!=null||!authority(x)||!id.equals(x.a.getUUID())
            ||map!=ScopedDevilZerothDefenseAccess.aci$blades()||map.containsKey(id)
            ||!(raw instanceof Blade b)||b.aci$actor()!=x.a||b.aci$key()!=k||b.aci$until()!=x.until)throw new Refuse();
        var prior=stock.get();
        if(prior!=null||map.get(id)!=raw)throw new Refuse();
        x.body=raw;BLADES.put(x.a,x);return prior;
    }
    public static void nativeReach(LivingEntity actor,double amount,SlayerArts.Striker k,Runnable stock){
        var x=START.get();if(x==null||x.a!=actor){stock.run();return;}
        if(x.wall||x.key!=k||x.body==null||BLADES.get(actor)!=x||amount!=2||!authority(x))throw new Refuse();
        var attr=actor.getAttribute(Attributes.ENTITY_INTERACTION_RANGE);var id=ScopedDevilZerothDefenseAccess.aci$reachId();
        if(attr!=null&&attr.getModifier(id)!=null)throw new Refuse();
        stock.run();
        if(attr==null)return; // ordinary mobs need not expose the player interaction attribute
        var m=attr.getModifier(id);
        if(m==null||m.amount()!=2||m.operation()!=AttributeModifier.Operation.ADD_VALUE)throw new Refuse();
        x.reach=attr;x.added=m;
    }
    public static boolean nativePending(List<?> q,Object raw,LivingEntity actor,LivingEntity t,float original,BooleanSupplier stock){
        var x=BLADES.get(actor);
        if(x==null)return stock.getAsBoolean();
        if(q!=ScopedDevilZerothDefenseAccess.aci$pending()||!live(x)||t!=x.t||!Float.isFinite(original)||original<=0||original>1000
            ||x.waitTick==x.w.getGameTime()||PENDING.size()>=2*CAP||!(raw instanceof Pending p)||p.aci$target()!=t
            ||p.aci$key()!=x.key||p.aci$raw()!=(float)(original*.4D)||p.aci$burn()!=0)return false;
        if(!stock.getAsBoolean())return false;
        x.waitTick=x.w.getGameTime();PENDING.put(raw,x);return true;
    }
    public static boolean pendingHit(Object raw,SlayerArts.Striker k,LivingEntity t,float amount,BooleanSupplier stock){
        var x=PENDING.remove(raw);
        if(x==null){
            var prev=HITTING.get();HITTING.remove();
            try{return stock.getAsBoolean();}finally{if(prev!=null)HITTING.set(prev);}
        }
        if(!live(x)||k!=x.key||t!=x.t||!(raw instanceof Pending p)||p.aci$raw()!=amount||HITTING.get()!=null)return false;
        HITTING.set(x);try{return stock.getAsBoolean();}finally{HITTING.remove();}
    }
    public static boolean late(SlayerArts.Striker k,LivingEntity t){
        var x=HITTING.get();return x==null||x.key!=k||x.t==t&&live(x);
    }
    public static boolean lateRaw(Object striker,LivingEntity t,DamageSource d){
        var x=HITTING.get();
        return x==null||x.key!=striker||t==x.t&&live(x)&&d!=null&&d.getEntity()==x.a
            &&d instanceof TensuraDamageSource xsource&&xsource.tensura$getAbilityInstance()==x.i&&xsource.tensura$getAbilityMode()==0;
    }
    public static boolean split(Object k,Entity t,DamageSource a,DamageSource b,BooleanSupplier stock){
        var x=HITTING.get();if(x==null||x.key!=k)return stock.getAsBoolean();
        if(SPLIT.get()!=null||!(t instanceof LivingEntity to)||a==b||!lateRaw(k,to,a)||!lateRaw(k,to,b))return false;
        SPLIT.set(new Split(x,a,b));
        try{return stock.getAsBoolean();}finally{SPLIT.remove();}
    }
    public static boolean splitWrite(Entity t,DamageSource d){
        var x=SPLIT.get();return x==null||d!=x.first&&d!=x.second||t==x.lease.t&&live(x.lease);
    }
    public static boolean wallAdd(List<?> q,Object raw,SlayerArts.Striker k,BooleanSupplier stock){
        var x=START.get();if(x==null||x.a!=k.caster())return stock.getAsBoolean();
        if(!x.wall||x.key!=k||x.body!=null||!authority(x)||q!=ScopedDevilZerothDefenseAccess.Walls.aci$walls()
            ||!(raw instanceof Wall b)||b.aci$actor()!=x.a||b.aci$world()!=x.w||b.aci$until()!=x.until
            ||b.aci$width()!=6||b.aci$height()!=4||!DragonDashes.same(x.normal,b.aci$normal())
            ||!DragonDashes.same(x.right,b.aci$right())||!DragonDashes.same(x.center,b.aci$center())
            ||!wallVolume(x.w,x.center))throw new Refuse();
        if(!stock.getAsBoolean())throw new Refuse();
        x.body=raw;WALLS.put(raw,x);return true;
    }
    public static List<Entity> projectiles(Object raw,List<Entity> nativeList){
        // Exact qualified Goblin–Zombie melee counterpart has no ordinary ranged native attack.
        // Player/foreign projectiles must never be intercepted by this scoped wall.
        return WALLS.containsKey(raw)?List.of():nativeList;
    }
    public static boolean projectileWrite(Object raw){return !WALLS.containsKey(raw);}
    public static List<LivingEntity> recipients(Object raw,List<LivingEntity> stock){
        var x=WALLS.get(raw);
        return x==null?stock:live(x)&&stock.stream().anyMatch(t->t==x.t)?List.of(x.t):List.of();
    }
    public static boolean push(Object raw,LivingEntity t,Vec3 d,double force){
        var x=WALLS.get(raw);
        if(x==null)return true;
        if(t!=x.t)return false;
        var side=t.position().subtract(x.center).dot(x.normal);
        return t==x.t&&force==.5&&live(x)&&DragonDashes.same(d,x.normal.scale(side>=0?1:-1))&&safePush(x.w,t,d);
    }
    public static void tickPending(Runnable stock){
        if(PENDING.isEmpty()){stock.run();return;}
        var snapshot=List.copyOf(ScopedDevilZerothDefenseAccess.aci$pending());
        try{stock.run();}finally{for(var v:snapshot)PENDING.remove(v);}
    }
    private static void revoke(Lease x){
        x.revoked=true;
        if(!x.wall)retireBlade(x,true);
    }
    private static void retireBlade(Lease x,boolean remove){
        x.revoked=true;
        if(!x.wall){
            // An independent native blade/attribute may have taken over; never remove its identities.
            if(remove&&x.body!=null)ScopedDevilZerothDefenseAccess.aci$blades().remove(x.a.getUUID(),x.body);
            if(x.added!=null&&x.reach.getModifier(ScopedDevilZerothDefenseAccess.aci$reachId())==x.added)
                x.reach.removeModifier(ScopedDevilZerothDefenseAccess.aci$reachId());
            BLADES.remove(x.a,x);
        }
    }
    public static void bladeSweep(MinecraftServer s){
        for(var p:List.copyOf(BLADES.values()))if(p.w.getServer()==s&&(!live(p)||p.w.getGameTime()>=p.until))revoke(p);
        // Entries already copied into the provider's current native tick retain their exact pending marks
        // until their own callback. No removal restarts such a callback as foreign stock.
    }
    public static void wallSweep(List<?> rows,MinecraftServer s){
        var it=WALLS.entrySet().iterator();
        while(it.hasNext()){
            var e=it.next();var p=e.getValue();if(p.w.getServer()!=s)continue;
            if(!live(p)||rows.stream().noneMatch(v->v==e.getKey())){rows.removeIf(v->v==e.getKey());it.remove();}
        }
    }
    static void target(LivingChangeTargetEvent e){change(e.getEntity(),e.getNewAboutToBeSetTarget(),false);}
    static void leave(Entity who){change(who,null,true);}
    private static void change(Entity who,Entity now,boolean unloading){
        var x=START.get();if(x!=null&&changed(x,who,now,unloading))revoke(x);
        for(var p:List.copyOf(BLADES.values()))if(changed(p,who,now,unloading))revoke(p);
        for(var p:WALLS.values())if(changed(p,who,now,unloading))revoke(p);
    }
    private static boolean changed(Lease p,Entity source,Entity target,boolean unloading){
        return p.a==source&&(unloading||target!=p.t)||p.t==source&&(unloading||target!=p.a);
    }
    static void stopped(MinecraftServer s){
        for(var p:List.copyOf(BLADES.values()))if(p.w.getServer()==s)revoke(p);
        for(var p:WALLS.values())if(p.w.getServer()==s)revoke(p);
        wallSweep(ScopedDevilZerothDefenseAccess.Walls.aci$walls(),s);
        PENDING.entrySet().removeIf(e->e.getValue().w.getServer()==s);
    }
}

