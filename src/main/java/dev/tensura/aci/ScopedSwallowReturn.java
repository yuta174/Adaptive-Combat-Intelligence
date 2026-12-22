package dev.tensura.aci;

import com.github.hvnbael.trnightmare.ability.battlewill.ArtServerTicker;
import com.github.hvnbael.trnightmare.ability.battlewill.ArtSupport;
import dev.tensura.aci.mixin.ScopedSwallowTickerAccess;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.battlewill.Battlewill;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.damage.TensuraDamageTypes;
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
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/** Original pair on the provider's reversible Swallow Return flight, no generated projectiles. */
public enum ScopedSwallowReturn implements AciApi.Adapter {
    INPUT;
    public static final String PREFIX="com.github.hvnbael.trnightmare.ability.battlewill.",
        TYPE=PREFIX+"SwallowReturnSkill",TICKER=PREFIX+"ArtServerTicker",BLADE=TICKER+"$Blade";
    private static final ResourceLocation ID=ResourceLocation.parse("trnightmare:swallow_return");
    private static final int FLIGHT=32,CD=7;
    private static final double RANGE=14D,WIDTH=4D,RADIUS=1.2D,AURA=6000D;
    private static final Vec3 UP=new Vec3(0,1,0);
    private static final class Pin {
        static final boolean OK=OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11)
            &&VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair();
    }
    public interface Woven {}
    public interface NativeBlade {
        LivingEntity aci$swallowCaster(); ServerLevel aci$swallowLevel();
        Vec3 aci$swallowOrigin(); Vec3 aci$swallowForward(); Vec3 aci$swallowSide(); Vec3 aci$swallowLast();
        double aci$swallowRange(); double aci$swallowWidth(); double aci$swallowRadius();
        int aci$swallowFlight(); long aci$swallowStart(); float aci$swallowDamage();
        Supplier<?> aci$swallowSource(); Set<?> aci$swallowOut(); Set<?> aci$swallowBack();
    }
    private record Launch(Vec3 origin,Vec3 forward,Vec3 side){}
    private static final class F {
        final Mob a,t;final ManasSkillInstance i;final ServerLevel w;final int key;
        long born;Launch launch;float amount; Object blade;NativeBlade b;
        boolean entered,attempted,paid,armed,revoked,cooled;
        F(Mob a,Mob t,ManasSkillInstance i,int key){this.a=a;this.t=t;this.i=i;this.key=key;w=(ServerLevel)a.level();}
    }
    private static final class Step {
        final F f;final Vec3 from,to;final AABB volume;final boolean returning;
        boolean queried,selected,registered,reset,hit;
        Step(F f,Vec3 from,Vec3 to,boolean returning){
            this.f=f;this.from=from;this.to=to;this.returning=returning;volume=new AABB(from,to).inflate(RADIUS);
        }
    }
    private static final class Declined extends RuntimeException {Declined(){super(null,null,false,false);}}
    private static final ThreadLocal<F> START=new ThreadLocal<>();
    private static final ThreadLocal<Step> STEP=new ThreadLocal<>();
    private static final Map<Object,F> OWNED=new IdentityHashMap<>();
    static ScopedSwallowReturn adapter(ManasSkillInstance i){
        return Settings.enabled&&Settings.verifiedDefaults&&Settings.nightmaresMagic&&Settings.scopedSwallowReturn
            &&!Settings.legacyNativeAdapters&&Pin.OK&&i!=null&&ID.equals(i.getSkillId())&&i.getModes()==1
            &&i.getSkill() instanceof Battlewill&&i.getSkill() instanceof Woven&&TYPE.equals(i.getSkill().getClass().getName())?INPUT:null;
    }
    private static boolean config(Mob a,ManasSkillInstance i){
        var root=ArtSupport.cfg();if(root==null)return false;var c=root.SwallowReturn;var m=(Battlewill)i.getSkill();
        return c!=null&&c.learningAuraCost==10000D&&c.auraCost==AURA&&c.cooldownSeconds==CD
            &&c.range==RANGE&&c.arcWidth==WIDTH&&c.hitRadius==RADIUS&&c.flightTicks==FLIGHT
            &&c.baseDamage==45D&&c.attackMultiplier==1D&&m.getAuraCost(a,i,0)==AURA&&m.getMagiculeCost(a,i,0)==0D
            &&m.canLearnSkill(i,a);
    }
    private static boolean pair(Mob a,Mob t,ManasSkillInstance i,boolean ready){
        if(adapter(i)==null||a.getClass()!=GoblinEntity.class||t.getClass()!=Zombie.class
            ||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()||w.getDifficulty()==Difficulty.HARD||t.level()!=w
            ||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t||a.getTarget()!=t||t.getTarget()!=a
            ||!a.isAlive()||!t.isAlive()||a.isBaby()||t.isBaby()||a.isNoAi()||t.isNoAi()
            ||a.isInvulnerable()||t.isInvulnerable()||!t.isPickable()||a.isPassenger()||t.isPassenger()||a.isVehicle()||t.isVehicle()
            ||!a.canAttack(t)||!t.canAttack(a)||!ArtSupport.validTarget(a,t)||a.isSleeping()||a.isInLiquid()||t.isInLiquid()
            ||w.getNearestPlayer(a,40)!=null||w.getNearestPlayer(t,40)!=null||!Combat.eligibleBaseDelayedAttack(a,t)
            ||StockCastOwnership.blocksAci(a)||NativeOrigins.changing(a)||NativeOrigins.changing(t)
            ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)
            ||!NativeOwnership.singleOwnerLane(a,t,null)||SerpentLance.summoned(a)||SerpentLance.summoned(t)
            ||DragonForceModes.carrying(a)||i.isTemporarySkill()||i.isSubInstance()||i.shouldRemove()
            ||i.isToggled()||!Double.isFinite(i.getMastery())||i.getMastery()<0||!i.canInteractSkill(a)||!config(a,i))return false;
        var b=SkillAPI.getSkillsFrom(a);
        return b!=null&&b.getSkill(ID).orElse(null)==i&&(!ready||a.onGround()&&t.onGround()&&!a.isUsingItem()
            &&a.hasLineOfSight(t)&&a.distanceToSqr(t)>=4D&&a.distanceToSqr(t)<=RANGE*RANGE
            &&Double.isFinite(a.getAttributeValue(Attributes.ATTACK_DAMAGE))&&a.getAttributeValue(Attributes.ATTACK_DAMAGE)>0D
            &&a.getAttributeValue(Attributes.ATTACK_DAMAGE)<=96D);
    }
    private static boolean funded(Mob a,ManasSkillInstance i){
        var e=TensuraStorages.getExistenceFrom(a);double max=EnergyHelper.getMaxAura(a);
        return !a.hasInfiniteMaterials()&&e!=null&&Double.isFinite(max)&&max>0
            &&Double.isFinite(e.getMagicule())&&Double.isFinite(e.getAura())&&e.getAura()>=AURA+Math.max(1D,max*.1D)
            &&!i.onCoolDown(0)&&i.canActivateSkill(a,0);
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        return a.getTarget() instanceof Mob t&&pair(a,t,i,true)&&funded(a,i)
            &&OWNED.values().stream().noneMatch(f->f.a==a&&!f.revoked);
    }
    public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    public int mode(){return 0;}
    public boolean pressed(){return true;}
    public int castTicks(Mob a,ManasSkillInstance i){return 0;}
    public double priority(){return 73;}
    public double range(Mob a,ManasSkillInstance i){return RANGE;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return t==a.getTarget()&&candidate(a,i);}
    private static Vec3 hand(Mob a){return a.getEyePosition().add(0,-.3,0);}
    private static Launch launch(Mob a){
        var forward=a.getLookAngle().normalize();var side=forward.cross(UP);
        return new Launch(hand(a),forward,side.lengthSqr()<1e-4?new Vec3(1,0,0):side.normalize());
    }
    private static Vec3 point(Launch b,double p,Vec3 endpoint){
        return ArtServerTicker.swallowPoint(b.origin,b.forward,b.side,RANGE,WIDTH,p,endpoint);
    }
    private static boolean loaded(ServerLevel w,AABB b){
        return w.getWorldBorder().isWithinBounds(b)&&w.hasChunksAt(BlockPos.containing(b.minX,b.minY,b.minZ),
            BlockPos.containing(b.maxX,b.maxY,b.maxZ));
    }
    private static boolean open(ServerLevel w,Mob a,Vec3 from,Vec3 to){
        return w.clip(new ClipContext(from,to,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,a)).getType()==HitResult.Type.MISS;
    }
    private static Vec3 closest(Vec3 a,Vec3 b,Vec3 target){
        var v=b.subtract(a);double d=v.lengthSqr();
        return d<1e-9?a:a.add(v.scale(net.minecraft.util.Mth.clamp(target.subtract(a).dot(v)/d,0D,1D)));
    }
    private static boolean clearTarget(ServerLevel w,Mob a,Mob t,Vec3 from,Vec3 to){
        var aim=t.getBoundingBox().getCenter(); return new AABB(from,to).inflate(RADIUS).intersects(t.getBoundingBox())
            &&open(w,a,closest(from,to,aim),aim);
    }
    private static boolean opportunity(Mob a,Mob t,Launch b,boolean full){
        var w=(ServerLevel)a.level();var zones=new ArrayList<AABB>(FLIGHT);
        boolean going=false,returning=false;var prev=b.origin;
        AABB all=new AABB(prev,prev).inflate(RADIUS);
        for(int k=1;k<=FLIGHT;k++){
            var next=point(b,k/(double)FLIGHT,b.origin);
            var box=new AABB(prev,next).inflate(RADIUS);all=all.minmax(box);zones.add(box);prev=next;
        }
        if(!loaded(w,all))return false;
        prev=b.origin;
        for(int k=1;k<=FLIGHT;k++){
            var next=point(b,k/(double)FLIGHT,b.origin);
            if(full&&!open(w,a,prev,next))return false;
            if(zones.get(k-1).intersects(t.getBoundingBox())&&clearTarget(w,a,t,prev,next)){
                if(k<FLIGHT/2)going=true;else returning=true;
            }
            prev=next;
        }
        if(!going||!returning)return false;
        if(!full)return true;
        return w.getEntitiesOfClass(LivingEntity.class,all,
            e->e!=t&&ArtSupport.validTarget(a,e)&&zones.stream().anyMatch(zone->zone.intersects(e.getBoundingBox()))).isEmpty();
    }
    static boolean aim(Mob a,LivingEntity t,ManasSkillInstance i){
        if(!(t instanceof Mob foe)||!INPUT.eligible(a,t,i))return false;
        a.lookAt(Anchor.EYES,t.getBoundingBox().getCenter());a.setYHeadRot(a.getYRot());
        return opportunity(a,foe,launch(a),false);
    }
    private static boolean authority(F f){
        var slot=TensuraStorages.getAbilityFrom(f.a);
        return !f.revoked&&f.a.level()==f.w&&pair(f.a,f.t,f.i,true)
            &&Combat.authorizesDirectPress(f.a,f.t,f.i,0)&&slot!=null&&slot.isAbilityInActivePreset(f.key,f.i.getSkill(),0);
    }
    static boolean press(Mob a,LivingEntity t,ManasSkillInstance i,int key,BooleanSupplier original){
        if(START.get()!=null||!(t instanceof Mob foe)||!aim(a,t,i))return false;
        var f=new F(a,foe,i,key); START.set(f);
        try{
            f.armed=original.getAsBoolean()&&f.paid&&f.blade!=null&&f.cooled&&authority(f)
                &&ScopedSwallowTickerAccess.aci$swallowBlades().contains(f.blade)&&i.getCoolDown(0)==CD;
            return f.armed;
        }catch(Declined ignored){return false;}
        finally{if(!f.armed)f.revoked=true;START.remove();}
    }
    public static boolean enter(LivingEntity a,ManasSkillInstance i,int key,int mode){
        var f=START.get();if(f==null||f.a!=a)return true;
        return f.i==i&&f.key==key&&mode==0&&!f.entered&&authority(f)&&(f.entered=true);
    }
    public static boolean debit(LivingEntity a,double aura,double mp,BooleanSupplier original){
        var f=START.get();if(f==null||f.a!=a)return original.getAsBoolean();
        if(f.attempted||!f.entered||!authority(f)||!funded(f.a,f.i)||aura!=AURA||mp!=0D)return true;
        f.launch=launch(f.a);
        if(!opportunity(f.a,f.t,f.launch,true))return true;
        f.amount=(float)(45D+a.getAttributeValue(Attributes.ATTACK_DAMAGE));f.born=f.w.getGameTime();f.attempted=true;
        var e=TensuraStorages.getExistenceFrom(a);double m=e.getMagicule(),p=e.getAura();
        f.paid=!original.getAsBoolean()&&e==TensuraStorages.getExistenceFrom(a)&&m==e.getMagicule()&&Math.abs(p-e.getAura()-AURA)<1e-6;
        return !f.paid||!authority(f);
    }
    public static boolean admit(List<?> list,Object row,BooleanSupplier original){
        var f=START.get();
        if(f==null)return original.getAsBoolean();
        if(!(row instanceof NativeBlade b))throw new Declined();
        if(b.aci$swallowCaster()!=f.a)return original.getAsBoolean();
        if(!f.entered||!f.paid||f.blade!=null||!authority(f)||list!=ScopedSwallowTickerAccess.aci$swallowBlades()
            ||!BLADE.equals(row.getClass().getName())||b.aci$swallowLevel()!=f.w||b.aci$swallowStart()!=f.born
            ||!b.aci$swallowOrigin().equals(f.launch.origin)||!b.aci$swallowOrigin().equals(b.aci$swallowLast())
            ||!b.aci$swallowForward().equals(f.launch.forward)||!b.aci$swallowSide().equals(f.launch.side)
            ||b.aci$swallowFlight()!=FLIGHT||b.aci$swallowRange()!=RANGE||b.aci$swallowWidth()!=WIDTH||b.aci$swallowRadius()!=RADIUS
            ||b.aci$swallowDamage()!=f.amount||b.aci$swallowSource()==null||b.aci$swallowOut()==b.aci$swallowBack()
            ||!b.aci$swallowOut().isEmpty()||!b.aci$swallowBack().isEmpty())throw new Declined();
        if(!original.getAsBoolean()||!list.contains(row))throw new Declined();
        f.blade=row;f.b=b;OWNED.put(row,f);return true;
    }
    private static boolean live(F f){
        return f.armed&&!f.revoked&&f.a.level()==f.w&&f.w.getGameTime()>=f.born&&f.w.getGameTime()-f.born<FLIGHT
            &&ScopedSwallowTickerAccess.aci$swallowBlades().contains(f.blade)
            &&pair(f.a,f.t,f.i,false);
    }
    public static boolean mastery(LivingEntity a,ManasSkillInstance i){
        var f=START.get();return f==null||f.a!=a||f.i==i&&f.paid&&f.blade!=null&&authority(f);
    }
    public static void cooldown(ManasSkillInstance i,LivingEntity a,int cd,int mode,Runnable stock){
        var f=START.get();if(f==null||f.a!=a){stock.run();return;}
        if(f.i!=i||!f.paid||f.blade==null||f.cooled||cd!=CD||mode!=0||!authority(f))throw new Declined();
        stock.run();f.cooled=i.getCoolDown(0)==CD;
    }
    public static void tick(Runnable original){
        var prior=STEP.get();STEP.remove();
        try{original.run();}finally{
            if(prior==null)STEP.remove();else STEP.set(prior);
            if(!OWNED.isEmpty())OWNED.entrySet().removeIf(e->!ScopedSwallowTickerAccess.aci$swallowBlades().contains(e.getKey()));
        }
    }
    public static Object next(Object row){
        STEP.remove();var f=OWNED.get(row);if(f==null)return row;
        double p=Math.min(1D,(f.w.getGameTime()-f.born+1)/(double)FLIGHT);
        STEP.set(new Step(f,f.b.aci$swallowLast(),point(f.launch,p,hand(f.a)),p>=.5));return row;
    }
    public static <E extends Entity> List<E> query(ServerLevel w,Class<E> type,AABB b,Predicate<? super E> p,Supplier<List<E>> original){
        var q=STEP.get();if(q==null)return original.get();
        var f=q.f;
        if(q.queried||!live(f)||w!=f.w||!type.equals(LivingEntity.class)||!b.equals(q.volume)||!loaded(w,b)
            ||!open(w,f.a,q.from,q.to)||!clearTarget(w,f.a,f.t,q.from,q.to))return List.of();
        q.queried=true;
        List<E> result=original.get();E acquired=null;
        for(var e:result){
            if(e!=f.t)return List.of(); // Never create an isolated hit from crowded native contact.
            acquired=e;
        }
        if(acquired==null||!live(f))return List.of(); q.selected=true;return List.of(acquired);
    }
    private static boolean authority(Step q,LivingEntity t){
        return q.selected&&q.f.t==t&&live(q.f)&&loaded(q.f.w,q.volume)&&clearTarget(q.f.w,q.f.a,q.f.t,q.from,q.to);
    }
    public static boolean set(Set<?> marks,Object id,BooleanSupplier original){
        var q=STEP.get();if(q==null)return original.getAsBoolean();
        if(q.registered||!authority(q,q.f.t)||!q.f.t.getUUID().equals(id)
            ||marks!=(q.returning?q.f.b.aci$swallowBack():q.f.b.aci$swallowOut()))return false;
        q.registered=original.getAsBoolean();return q.registered;
    }
    public static boolean reset(LivingEntity t,int ticks){
        var q=STEP.get();return q==null||ticks==0&&q.registered&&!q.reset&&authority(q,t)&&(q.reset=true);
    }
    public static boolean hit(LivingEntity t,DamageSource d,float n,BooleanSupplier original){
        var q=STEP.get();if(q==null)return original.getAsBoolean();
        if(q.hit||!q.reset||!authority(q,t)||n!=q.f.amount||d.getEntity()!=q.f.a||d.getDirectEntity()!=q.f.a
            ||!d.is(TensuraDamageTypes.AURA_SLASH)||!(d instanceof TensuraDamageSource s)
            ||s.tensura$getAbilityInstance()!=q.f.i||s.tensura$getAbilityMode()!=0)return false;
        q.hit=true;return original.getAsBoolean();
    }
    static void target(LivingChangeTargetEvent e){
        if(e.isCanceled()||!(e.getEntity().level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        var f=START.get();if(f!=null&&(e.getEntity()==f.a&&e.getNewAboutToBeSetTarget()!=f.t
            ||e.getEntity()==f.t&&e.getNewAboutToBeSetTarget()!=f.a))f.revoked=true;
        for(var k:OWNED.values())if(k.w==w&&(e.getEntity()==k.a&&e.getNewAboutToBeSetTarget()!=k.t
            ||e.getEntity()==k.t&&e.getNewAboutToBeSetTarget()!=k.a))k.revoked=true;
    }
    static void leave(EntityLeaveLevelEvent e){
        if(!(e.getLevel() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        var f=START.get();if(f!=null&&(e.getEntity()==f.a||e.getEntity()==f.t))f.revoked=true;
        for(var k:OWNED.values())if(k.w==w&&(e.getEntity()==k.a||e.getEntity()==k.t))k.revoked=true;
    }
    static void stop(ServerStoppedEvent e){
        OWNED.entrySet().removeIf(q->{var f=q.getValue();if(f.w.getServer()!=e.getServer())return false;
            ScopedSwallowTickerAccess.aci$swallowBlades().remove(q.getKey());return true;});
    }
}
