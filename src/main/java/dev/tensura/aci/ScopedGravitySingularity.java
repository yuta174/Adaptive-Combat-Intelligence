package dev.tensura.aci;

import com.github.hvnbael.trnightmare.ability.magic.DragonSlayerKit;
import com.github.hvnbael.trnightmare.ability.magic.slayer.*;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmareSlayerArtsMagicConfig.ShotArt;
import com.github.hvnbael.trnightmare.feature.dragonslayer.ArcaneSlayerElement;
import com.github.hvnbael.trnightmare.registry.NightmareMobEffects;
import dev.tensura.aci.mixin.ScopedGravitySingularityQueues;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import java.util.*;
import java.util.function.BooleanSupplier;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/** One exact native Gravity ShotArt, with live original-target pull, impact and status ownership. */
public enum ScopedGravitySingularity implements AciApi.Adapter {
    INPUT;
    private static final ResourceLocation ID=ResourceLocation.parse("trnightmare:gravity_god_singularity");
    private static final class Native {static final ArcaneSpell SPELL=ArcaneSpell.GRAVITY_GOD_SINGULARITY;}
    private static final String NATIVE="com.github.hvnbael.trnightmare.ability.magic.slayer.ArcaneSlayerSpellMagic";
    private static final double MP=20000D,SPEED=.7D,FLIGHT_RANGE=30D,HIT_RADIUS=.9D,BLAST_RADIUS=5D,PULL_RADIUS=7D,PULL_POWER=.08D;
    private static final float DIRECT=280f,BLAST=110f,STATUS=4f;
    private static final int CAST=20,COOLDOWN=14,TICKS=44,STATUS_LIFE=81;
    public interface Shot {
        ServerLevel aci$world();
        SlayerArts.Striker aci$striker();
        ShotArt aci$art();
        Vec3 aci$point();
        Vec3 aci$dir();
        double aci$travel();
        int aci$generation();
        float aci$power();
        boolean aci$unpierced();
    }
    private static final class Profile {
        static final boolean MATCH=OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11)&&VerifiedLanes.pinnedCore();
    }
    private static final class Declined extends RuntimeException {Declined(){super(null,null,false,false);}}
    private static final ThreadLocal<Run> START=new ThreadLocal<>(),PULL=new ThreadLocal<>(),HIT=new ThreadLocal<>(),TOUCH=new ThreadLocal<>();
    private static final Map<Object,Run> BODIES=new IdentityHashMap<>();
    private static final Set<Run> STATUSES=Collections.newSetFromMap(new IdentityHashMap<>());
    private static final Set<Mob> BAD_PAY=Collections.newSetFromMap(new WeakHashMap<>());
    private static final class Run {
        final Mob a,t;final ManasSkillInstance i;final int key;final ServerLevel w;final ShotArt art;
        final long born;final Vec3 dir,origin;
        SlayerArts.Striker striker;
        Shot body;List<?> queue;
        boolean dispatch,entered,attemptedPay,paid,committed,revoked,impact,direct,pushed;
        long statusUntil=-1;
        Run(Mob a,Mob t,ManasSkillInstance i,int key,ShotArt art){
            this.a=a;this.t=t;this.i=i;this.key=key;this.art=art;w=(ServerLevel)a.level();born=w.getGameTime();
            dir=a.getLookAngle().normalize();origin=a.getEyePosition().add(dir).add(0,-.1,0);
        }
    }
    static ScopedGravitySingularity adapter(ManasSkillInstance i){
        if(i==null||i.getModes()!=1||!i.getSkill().getClass().getName().equals(NATIVE)||!Settings.scopedGravitySingularity
            ||!Settings.enabled||!Settings.verifiedDefaults||!Settings.nightmaresMagic||Settings.legacyNativeAdapters
            ||!Profile.MATCH||!StockCastOwnership.pinnedPair())return null;
        return ID.equals(i.getSkillId())?INPUT:null;
    }
    static boolean chargeId(ManasSkillInstance i){return i!=null&&ID.equals(i.getSkillId());}
    static boolean chargeAuthority(Mob a,LivingEntity t,ManasSkillInstance i){
        return pair(a,t,i,shape(a,i))&&a.hasLineOfSight(t)&&a.distanceToSqr(t)>=36&&a.distanceToSqr(t)<=484;
    }
    private static ShotArt shape(Mob a,ManasSkillInstance i){
        if(adapter(i)==null)return null;
        try{
            var m=(ArcaneSlayerSpellMagic)i.getSkill();var config=SlayerForms.art(Native.SPELL);
            if(m.spell()!=Native.SPELL||m.element()!=ArcaneSlayerElement.GRAVITY_GOD||!SchoolSlayerArts.canStart(a,Native.SPELL)
                ||!(config instanceof ShotArt c)||c.getClass()!=ShotArt.class
                ||m.getMagiculeCost(a,i,0)!=MP||m.getAuraCost(a,i,0)!=0||m.getCastingTime(i,a)!=CAST
                ||c.castTicks!=CAST||c.magiculeCost!=MP||c.cooldown!=COOLDOWN||c.shots!=1||c.fanDegrees!=0
                ||c.speed!=SPEED||c.range!=FLIGHT_RANGE||c.hitRadius!=HIT_RADIUS||c.damage!=DIRECT||c.pierce
                ||c.blastRadius!=BLAST_RADIUS||c.blastDamage!=BLAST||c.pullRadius!=PULL_RADIUS||c.pull!=PULL_POWER
                ||c.effectSeconds!=STATUS)return null;
            return c;
        }catch(RuntimeException|LinkageError unavailable){return null;}
    }
    private static boolean pair(Mob a,LivingEntity t,ManasSkillInstance i,ShotArt art){
        if(art==null||a.getClass()!=GoblinEntity.class||!(t instanceof Mob foe)||t.getClass()!=Zombie.class
            ||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()||t.level()!=w
            ||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t||a.getTarget()!=t||foe.getTarget()!=a
            ||!Combat.eligibleBaseDelayedAttack(a,t)||!Combat.ordinaryMovementMob(a)||a.isBaby()||foe.isBaby()
            ||a.isNoAi()||foe.isNoAi()||!t.isPickable()||t.isInvulnerable()||t.isPassenger()||t.isVehicle()
            ||a.isUsingItem()||a.isShiftKeyDown()||a.isSleeping()||a.isInLiquid()||foe.isInLiquid()
            ||!a.hasLineOfSight(t)||a.distanceToSqr(t)>576||Math.abs(a.getY()-t.getY())>2
            ||w.getNearestPlayer(a,48)!=null||w.getNearestPlayer(t,48)!=null
            ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(foe)||!NativeOwnership.singleOwnerLane(a,foe,null)
            ||StockCastOwnership.blocksAci(a)||NativeOrigins.changing(a)||NativeOrigins.changing(foe)
            ||SerpentLance.summoned(a)||SerpentLance.summoned(foe)||DragonForceModes.carrying(a)||DemonChannels.busy(a)
            ||SlayerHolds.busy(a)||i.isTemporarySkill()||i.isSubInstance()||i.shouldRemove()||i.isToggled()
            ||i.getMastery()<0||!i.canInteractSkill(a)||shape(a,i)!=art)return false;
        var book=SkillAPI.getSkillsFrom(a);return book!=null&&book.getSkill(i.getSkillId()).orElse(null)==i;
    }
    private static boolean budget(Mob a,ManasSkillInstance i){
        if(BAD_PAY.contains(a)||i.isMastered(a)||i.onCoolDown(0)||!i.canActivateSkill(a,0)||!a.getAttributes().hasAttribute(TensuraAttributes.MAX_MAGICULE))return false;
        var data=TensuraStorages.getExistenceFrom(a);double max=a.getAttributeValue(TensuraAttributes.MAX_MAGICULE);
        return data!=null&&Double.isFinite(max)&&max>0&&Double.isFinite(data.getMagicule())&&Double.isFinite(data.getAura())
            &&data.getMagicule()>=MP+.1*max;
    }
    private static boolean area(ServerLevel w,AABB b){
        return w.getWorldBorder().isWithinBounds(b)&&w.hasChunksAt(
            BlockPos.containing(b.minX,b.minY,b.minZ),BlockPos.containing(b.maxX,b.maxY,b.maxZ));
    }
    private static boolean corridor(ServerLevel w,Vec3 from,Vec3 dir){
        return area(w,new AABB(from,from.add(dir.scale(SPEED))).inflate(PULL_RADIUS+2));
    }
    private static boolean queueClear(List<?> queue,Mob a){
        return queue.stream().noneMatch(body->!(body instanceof Shot q)||q.aci$striker().caster()==a);
    }
    static boolean busy(Mob a){return BODIES.values().stream().anyMatch(q->q.a==a);}
    private static boolean clear(Mob a){
        try{return !busy(a)&&queueClear(ScopedGravitySingularityQueues.aci$shots(),a)&&queueClear(ScopedGravitySingularityQueues.aci$splits(),a);}
        catch(RuntimeException|LinkageError unavailable){return false;}
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        var t=a.getTarget();var art=shape(a,i);
        return pair(a,t,i,art)&&a.onGround()&&t.onGround()&&DragonDashes.floorPose(a)
            &&a.distanceToSqr(t)>=36&&a.distanceToSqr(t)<=484&&budget(a,i)&&clear(a)&&ScopedGoldDevilCharge.ready(a,i);
    }
    private static boolean picked(Run f){
        return area(f.w,new AABB(f.a.getEyePosition(),f.t.getBoundingBox().getCenter()).inflate(1))
            &&corridor(f.w,f.origin,f.dir)&&DragonSlayerKit.lookTarget(f.a,FLIGHT_RANGE)==f.t
            &&DragonDashes.same(f.a.getLookAngle().normalize(),f.dir);
    }
    static boolean aim(Mob a,LivingEntity t,ManasSkillInstance i){
        if(!(t instanceof Mob foe)||a.getTarget()!=t||!candidate(a,i))return false;
        a.lookAt(Anchor.EYES,t.getBoundingBox().getCenter());a.setYHeadRot(a.getYRot());
        return picked(new Run(a,foe,i,-1,shape(a,i)));
    }
    public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    public int mode(){return 0;}
    public int castTicks(Mob a,ManasSkillInstance i){return CAST;}
    public double range(Mob a,ManasSkillInstance i){return 22;}
    public double priority(){return 85;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return a.getTarget()==t&&candidate(a,i);}
    static boolean release(Mob a,LivingEntity t,ManasSkillInstance i,int key,Runnable nativeRelease){
        if(START.get()!=null||!(t instanceof Mob foe)||!aim(a,t,i))return false;
        var f=new Run(a,foe,i,key,shape(a,i));START.set(f);
        try{
            boolean stopped=ScopedGoldDevilCharge.release(a,t,i,key,nativeRelease);
            f.committed=stopped&&!f.revoked&&f.paid&&f.body!=null&&i.getCoolDown(0)==COOLDOWN&&authority(f);
            return f.committed;
        }catch(Declined declined){return false;}
        finally{
            START.remove();
            if(!f.committed&&f.body!=null){f.queue.removeIf(q->q==f.body);BODIES.remove(f.body);}
        }
    }
    private static boolean authority(Run f){return !f.revoked&&f.a.level()==f.w&&pair(f.a,f.t,f.i,f.art);}
    private static boolean armed(Run f){
        var slot=TensuraStorages.getAbilityFrom(f.a);
        return slot!=null&&slot.isAbilityInActivePreset(f.key,f.i.getSkill(),0)&&authority(f)&&picked(f)&&clear(f.a);
    }
    public static boolean scoped(LivingEntity a){var f=START.get();return f!=null&&f.a==a;}
    public static void dispatch(LivingEntity a,ManasSkillInstance i,int ticks,int key,int mode,Runnable stock){
        var f=START.get();
        if(f==null||f.a!=a||f.i!=i||f.key!=key||mode!=0||ticks!=CAST||f.dispatch||f.entered||!armed(f)||!budget(f.a,i))throw new Declined();
        f.dispatch=true;try{stock.run();}finally{f.dispatch=false;}
    }
    public static void enter(LivingEntity a,ManasSkillInstance i,int ticks,int key,int mode,Runnable stock){
        var f=START.get();if(f==null||f.a!=a){stock.run();return;}
        if(!f.dispatch||f.entered||f.i!=i||f.key!=key||mode!=0||ticks!=CAST)return;
        f.entered=true;stock.run();
    }
    public static boolean debit(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier stock){
        var f=START.get();if(f==null||f.a!=a)return stock.getAsBoolean();
        if(!f.dispatch||!f.entered||f.attemptedPay||f.i!=i||mode!=0||!ScopedGoldDevilCharge.released(a)||!budget(f.a,i)||!armed(f))return true;
        var data=TensuraStorages.getExistenceFrom(a);double mp=data.getMagicule(),ap=data.getAura();f.attemptedPay=true;
        boolean fail=stock.getAsBoolean();
        f.paid=!fail&&data==TensuraStorages.getExistenceFrom(a)&&Math.abs(mp-data.getMagicule()-MP)<1e-5&&ap==data.getAura();
        if(!f.paid&&(!fail||mp!=data.getMagicule()||ap!=data.getAura()))BAD_PAY.add(f.a);
        return !f.paid;
    }
    public static boolean cast(SlayerArts.Striker k,BooleanSupplier stock){
        var f=START.get();if(f==null||f.a!=k.caster())return stock.getAsBoolean();
        if(!f.paid||!f.dispatch||!f.entered||f.striker!=null||k.instance()!=f.i||k.magic()!=f.i.getSkill()||k.mode()!=0
            ||k.spell()!=Native.SPELL||k.element()!=ArcaneSlayerElement.GRAVITY_GOD||!Float.isFinite(k.scale())||k.scale()<=.25f||k.scale()>4||!armed(f))return false;
        f.striker=k;return stock.getAsBoolean()&&f.body!=null;
    }
    public static boolean enqueue(List<?> q,Object o,SlayerArts.Striker k,ShotArt art,BooleanSupplier stock){
        var f=START.get();if(f==null||f.a!=k.caster())return stock.getAsBoolean();
        if(!(o instanceof Shot b)||f.art!=art||b.aci$art()!=art||b.aci$world()!=f.w||b.aci$striker()!=k||f.striker!=k||!f.paid
            ||!f.dispatch||f.body!=null||!armed(f)||q!=ScopedGravitySingularityQueues.aci$shots()
            ||!DragonDashes.same(f.origin,b.aci$point())||!DragonDashes.same(f.dir,b.aci$dir())||b.aci$travel()!=0
            ||b.aci$generation()!=0||b.aci$power()!=1f||!b.aci$unpierced())throw new Declined();
        if(!stock.getAsBoolean())throw new Declined();
        f.body=b;f.queue=q;BODIES.put(o,f);return true;
    }
    private static boolean valid(Run f){
        var b=f.body;long age=f.w.getGameTime()-f.born;
        return f.committed&&authority(f)&&b!=null&&b.aci$world()==f.w&&b.aci$striker()==f.striker&&b.aci$art()==f.art
            &&b.aci$generation()==0&&b.aci$power()==1f&&age>=0&&age<=TICKS&&b.aci$travel()>=0&&b.aci$travel()<=FLIGHT_RANGE+SPEED
            &&DragonDashes.same(b.aci$dir(),f.dir)&&corridor(f.w,b.aci$point(),f.dir);
    }
    public static void sweep(List<?> nativeShots,MinecraftServer server){
        if(!server.isSameThread())return;
        var it=BODIES.entrySet().iterator();
        while(it.hasNext()){
            var e=it.next();var f=e.getValue();Object o=e.getKey();
            if(f.w.getServer()!=server||f.queue!=nativeShots)continue;
            if(!authority(f)){revoke(f);nativeShots.removeIf(v->v==o);it.remove();continue;}
            if(!valid(f)||nativeShots.stream().noneMatch(v->v==o)){nativeShots.removeIf(v->v==o);it.remove();}
        }
        for(var f:List.copyOf(STATUSES))if(f.w.getServer()==server&&(!authority(f)||f.w.getGameTime()>=f.statusUntil)){
            ScopedNightmareHybridStatus.revoke(f);STATUSES.remove(f);
        }
    }
    private static List<LivingEntity> original(Run x,List<LivingEntity> found){
        return valid(x)&&!x.impact&&found.stream().anyMatch(t->t==x.t)?List.of(x.t):List.of();
    }
    public static List<LivingEntity> roster(Object body,List<LivingEntity> found){
        var f=BODIES.get(body);return f==null?found:original(f,found);
    }
    public static void pull(Object body,ServerLevel w,LivingEntity caster,Vec3 center,double range,double power,Runnable call){
        var f=BODIES.get(body);
        if(f==null){
            var outer=PULL.get();PULL.remove();
            try{call.run();}finally{if(outer!=null)PULL.set(outer);}
            return;
        }
        if(PULL.get()!=null||!valid(f)||w!=f.w||caster!=f.a||range!=PULL_RADIUS||power!=PULL_POWER||!DragonDashes.same(center,f.body.aci$point()))return;
        PULL.set(f);try{call.run();}finally{PULL.remove();}
    }
    public static List<LivingEntity> pullRoster(List<LivingEntity> found){
        var f=PULL.get();return f==null?found:original(f,found);
    }
    public static boolean pullWrite(LivingEntity t,double x,double y,double z){
        var f=PULL.get();
        return f==null||t==f.t&&valid(f)&&Double.isFinite(x)&&Double.isFinite(y)&&Double.isFinite(z)
            &&x*x+y*y+z*z<=PULL_POWER*PULL_POWER+1e-8;
    }
    public static void finish(Object body,Vec3 at,LivingEntity direct,Runnable call){
        var f=BODIES.get(body);
        if(f==null){call.run();return;}
        if(valid(f)&&(direct==null||direct==f.t&&f.direct)&&area(f.w,new AABB(at,at).inflate(BLAST_RADIUS+2)))call.run();
    }
    public static void hit(Object body,SlayerArts.Striker k,LivingEntity t,float hp,float seconds,boolean direct,Runnable call){
        var f=BODIES.get(body);
        if(f==null){
            var outer=HIT.get();HIT.remove();
            try{call.run();}finally{if(outer!=null)HIT.set(outer);}
            return;
        }
        if(HIT.get()!=null||!valid(f)||f.impact||k!=f.striker||t!=f.t||hp!=(direct?DIRECT:BLAST)||seconds!=STATUS)return;
        f.impact=true;f.direct=direct;HIT.set(f);
        try{call.run();}finally{HIT.remove();}
    }
    public static boolean push(Object body,LivingEntity t,Vec3 direction,double power){
        var f=BODIES.get(body);if(f==null)return true;
        if(f.pushed||!f.direct||!f.impact||t!=f.t||power!=.3D||!DragonDashes.same(direction,f.dir)||!valid(f))return false;
        f.pushed=true;return true;
    }
    public static void touch(SlayerArts.Striker k,LivingEntity t,float seconds,Runnable call){
        var f=HIT.get();
        if(f==null||k!=f.striker){
            var outer=TOUCH.get();TOUCH.remove();
            try{call.run();}finally{if(outer!=null)TOUCH.set(outer);}
            return;
        }
        if(t!=f.t||!valid(f)||TOUCH.get()!=null||seconds!=STATUS)return;
        TOUCH.set(f);try{call.run();}finally{TOUCH.remove();}
    }
    public static void effect(LivingEntity t,Holder<MobEffect> kind,float seconds,int amp,Runnable nativeEffect){
        var f=TOUCH.get();if(f==null){nativeEffect.run();return;}
        if(t!=f.t||!kind.equals(NightmareMobEffects.HEAVY_GRAVITY)||seconds!=STATUS||amp!=0||!valid(f))return;
        f.statusUntil=f.w.getGameTime()+STATUS_LIFE;STATUSES.add(f);
        ScopedNightmareHybridStatus.run(f,t,kind,seconds,amp,()->authority(f)&&f.w.getGameTime()<f.statusUntil,nativeEffect);
    }
    private static void revoke(Run f){f.revoked=true;ScopedNightmareHybridStatus.revoke(f);}
    private static boolean changed(Run f,LivingChangeTargetEvent event){
        var who=event.getEntity();var next=event.getNewAboutToBeSetTarget();
        return who==f.a&&next!=f.t||who==f.t&&next!=f.a;
    }
    static void target(LivingChangeTargetEvent e){
        if(e.isCanceled()||!(e.getEntity().level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        var f=START.get();if(f!=null&&changed(f,e))revoke(f);
        for(var x:List.copyOf(BODIES.values()))if(x.w==w&&changed(x,e))revoke(x);
        for(var x:List.copyOf(STATUSES))if(x.w==w&&changed(x,e))revoke(x);
    }
    static void leave(EntityLeaveLevelEvent e){
        if(!(e.getLevel() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        var f=START.get();if(f!=null&&(e.getEntity()==f.a||e.getEntity()==f.t))revoke(f);
        for(var x:List.copyOf(BODIES.values()))if(x.w==w&&(e.getEntity()==x.a||e.getEntity()==x.t))revoke(x);
        for(var x:List.copyOf(STATUSES))if(x.w==w&&(e.getEntity()==x.a||e.getEntity()==x.t))revoke(x);
    }
    static void stopped(ServerStoppedEvent e){
        for(var f:List.copyOf(BODIES.values()))if(f.w.getServer()==e.getServer()){
            f.revoked=true;f.queue.removeIf(o->o==f.body);BODIES.remove(f.body);ScopedNightmareHybridStatus.forget(f);
        }
        for(var f:List.copyOf(STATUSES))if(f.w.getServer()==e.getServer()){
            f.revoked=true;STATUSES.remove(f);ScopedNightmareHybridStatus.forget(f);
        }
    }
}
