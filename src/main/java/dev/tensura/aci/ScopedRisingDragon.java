package dev.tensura.aci;

import com.github.hvnbael.trnightmare.ability.battlewill.ArtSupport;
import com.github.hvnbael.trnightmare.ability.battlewill.BattlewillHelper;
import dev.tensura.aci.mixin.ScopedRisingDragonAccess;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.battlewill.Battlewill;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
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
import net.minecraft.world.damagesource.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.monster.Ravager;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/** Native paid queued Rising strike and actual same-pair later melee callback. */
public enum ScopedRisingDragon implements AciApi.Adapter {
    INPUT;
    public static final String P="com.github.hvnbael.trnightmare.ability.battlewill.",
        TYPE=P+"RisingDragonSkill", TICKER=P+"ArtServerTicker", TASK=TICKER+"$Task";
    private static final ResourceLocation ID=ResourceLocation.parse("trnightmare:rising_dragon");
    private static final int WINDUP=4,CD=6,JUGGLE=30;
    private static final double AURA=5000D,REACH=4.5D;
    private static final class Pin {
        static final boolean OK=OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11)
            &&VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair();
    }
    public interface Woven {}
    public interface NativeTask {ServerLevel aci$risingLevel(); long aci$risingAt(); Runnable aci$risingAction();}
    private static final class Declined extends RuntimeException{Declined(){super(null,null,false,false);}}
    private static final Map<Object,F> TASKS=new IdentityHashMap<>();
    private static final Map<Mob,F> MARKS=new IdentityHashMap<>();
    private static final ThreadLocal<F> START=new ThreadLocal<>(), DUE=new ThreadLocal<>(), GRANT=new ThreadLocal<>();
    private static final ThreadLocal<Melee> MELEE=new ThreadLocal<>(), FOLLOW=new ThreadLocal<>();
    private static final class F {
        final Mob a,t;final ManasSkillInstance i;final ServerLevel w;final int key;
        long due; Runnable action; Object task;
        Long stamp;Map<UUID,Long> ownMap;
        boolean entered,tried,paid,cooled,armed,revoked,ran,iframe,hurt,moved,dirty;
        float expected;
        F(Mob a,Mob t,ManasSkillInstance i,int key){this.a=a;this.t=t;this.i=i;this.key=key;w=(ServerLevel)a.level();}
    }
    private static final class Melee {
        final F f;final DamageSource d;float expected;
        Changeable<?> damage;boolean entered,multiplied,lifted,dirty;
        Melee(F f,DamageSource d){this.f=f;this.d=d;}
    }
    static ScopedRisingDragon adapter(ManasSkillInstance i){
        return Settings.enabled&&Settings.verifiedDefaults&&Settings.nightmaresMagic&&Settings.scopedRisingDragon
            &&!Settings.legacyNativeAdapters&&Pin.OK&&i!=null&&ID.equals(i.getSkillId())&&i.getModes()==1
            &&i.getSkill() instanceof Woven&&i.getSkill() instanceof Battlewill&&TYPE.equals(i.getSkill().getClass().getName())?INPUT:null;
    }
    private static boolean config(Mob a,ManasSkillInstance i){
        var root=ArtSupport.cfg();if(root==null)return false;var c=root.RisingDragon;var m=(Battlewill)i.getSkill();
        return c!=null&&c.auraCost==AURA&&c.learningAuraCost==10000D&&c.cooldownSeconds==CD&&c.reach==REACH
            &&c.windupTicks==WINDUP&&c.baseDamage==60D&&c.attackMultiplier==1D&&c.launchVelocity==1.1D
            &&c.juggleTicks==JUGGLE&&c.juggleMultiplier==1.25D&&c.juggleLift==.3D
            &&m.getAuraCost(a,i,0)==AURA&&m.getMagiculeCost(a,i,0)==0D&&m.canLearnSkill(i,a);
    }
    private static boolean pair(Mob a,Mob t,ManasSkillInstance i){
        if(adapter(i)==null||a.getClass()!=GoblinEntity.class||t.getClass()!=Zombie.class&&t.getClass()!=Ravager.class
            ||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()||w.getDifficulty()==Difficulty.HARD||t.level()!=w
            ||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t||a.getTarget()!=t||t.getTarget()!=a
            ||!a.isAlive()||!t.isAlive()||a.isBaby()||t.isBaby()||a.isNoAi()||t.isNoAi()
            ||a.isInvulnerable()||t.isInvulnerable()||!t.isPickable()||a.isPassenger()||t.isPassenger()||a.isVehicle()||t.isVehicle()
            ||!a.canAttack(t)||!t.canAttack(a)||!ArtSupport.validTarget(a,t)||a.isSleeping()||a.isInLiquid()||t.isInLiquid()
            ||w.getNearestPlayer(a,40)!=null||w.getNearestPlayer(t,40)!=null||!Combat.eligibleBaseDelayedAttack(a,t)
            ||StockCastOwnership.blocksAci(a)||NativeOrigins.changing(a)||NativeOrigins.changing(t)
            ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)
            ||!NativeOwnership.singleOwnerLane(a,t,null)||SerpentLance.summoned(a)||SerpentLance.summoned(t)||DragonForceModes.carrying(a)
            ||i.isTemporarySkill()||i.isSubInstance()||i.shouldRemove()||i.isToggled()||!Double.isFinite(i.getMastery())
            ||i.getMastery()<0||!i.canInteractSkill(a)||!config(a,i))return false;
        var b=SkillAPI.getSkillsFrom(a);return b!=null&&b.getSkill(ID).orElse(null)==i;
    }
    private static Map<UUID,Long> side(Mob a){return ScopedRisingDragonAccess.aci$risingJuggles().get(a.getUUID());}
    private static boolean vacant(Mob a,Mob t){var x=side(a);return x==null||!x.containsKey(t.getUUID());}
    private static boolean loaded(ServerLevel w,AABB b){
        return w.getWorldBorder().isWithinBounds(b)&&w.hasChunksAt(BlockPos.containing(b.minX,b.minY,b.minZ),
            BlockPos.containing(b.maxX,b.maxY,b.maxZ));
    }
    private static boolean safeLift(Mob t,double x,double y,double z){
        if(!(t.level() instanceof ServerLevel w)||ArtSupport.isBoss(t)||ArtSupport.noForcedMove(t)||t.isNoGravity()
            ||t.getAttribute(Attributes.GRAVITY)==null||t.getAttributeValue(Attributes.GRAVITY)<.075D
            ||!Double.isFinite(x)||!Double.isFinite(z)||Math.abs(x)>.22D||Math.abs(z)>.22D)return false;
        // Conservative positive-gravity launch ceiling/corridor, not a substitute for native integration.
        var box=t.getBoundingBox().deflate(.001).expandTowards(x*(y>1?15:5),y>1?10:2,z*(y>1?15:5)).inflate(.20,0,.20);
        return loaded(w,box)&&!w.getBlockCollisions(t,box).iterator().hasNext();
    }
    private static boolean funded(Mob a,ManasSkillInstance i){
        var ep=TensuraStorages.getExistenceFrom(a);double max=EnergyHelper.getMaxAura(a);
        return !a.hasInfiniteMaterials()&&ep!=null&&Double.isFinite(max)&&max>0&&Double.isFinite(ep.getAura())
            &&Double.isFinite(ep.getMagicule())&&ep.getAura()>=AURA+Math.max(1D,max*.1D)
            &&!i.onCoolDown(0)&&i.canActivateSkill(a,0);
    }
    private static boolean canSurviveFirst(Mob a,Mob t){
        double attack=ArtSupport.attack(a);return Double.isFinite(attack)&&attack>0D&&t.getHealth()>60D+attack;
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        if(!(a.getTarget() instanceof Mob t)||!pair(a,t,i)||!funded(a,i)||!vacant(a,t)||!a.onGround()||!t.onGround()
            ||!canSurviveFirst(a,t)||!a.hasLineOfSight(t)||a.distanceToSqr(t)>REACH*REACH||a.isUsingItem()||a.isShiftKeyDown()
            ||TASKS.values().stream().anyMatch(f->f.a==a&&!f.revoked))return false;
        var v=t.getDeltaMovement();return safeLift(t,v.x*.3D,1.1D,v.z*.3D);
    }
    public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    public boolean pressed(){return true;}
    public int mode(){return 0;}
    public int castTicks(Mob a,ManasSkillInstance i){return 0;}
    public double range(Mob a,ManasSkillInstance i){return REACH;}
    public double priority(){return 77;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return t==a.getTarget()&&candidate(a,i);}
    static boolean aim(Mob a,LivingEntity t,ManasSkillInstance i){
        if(!INPUT.eligible(a,t,i))return false;
        a.lookAt(Anchor.EYES,t.getBoundingBox().getCenter());a.setYHeadRot(a.getYRot());var w=(ServerLevel)a.level();
        var eye=a.getEyePosition();
        return loaded(w,new AABB(eye,eye.add(a.getLookAngle().scale(REACH))).inflate(1.5D))
            &&BattlewillHelper.getTarget(a,REACH)==t;
    }
    private static boolean opening(F f){
        var s=TensuraStorages.getAbilityFrom(f.a);
        return !f.revoked&&f.a.level()==f.w&&pair(f.a,f.t,f.i)&&s!=null
            &&Combat.authorizesDirectPress(f.a,f.t,f.i,0)&&s.isAbilityInActivePreset(f.key,f.i.getSkill(),0)
            &&vacant(f.a,f.t);
    }
    static boolean press(Mob a,LivingEntity t,ManasSkillInstance i,int key,BooleanSupplier original){
        if(START.get()!=null||!(t instanceof Mob foe)||!aim(a,t,i))return false;
        var f=new F(a,foe,i,key);START.set(f);
        try{
            f.armed=ScopedHachimanAura.record(a,foe,i,key,()->original.getAsBoolean()&&f.entered&&f.paid&&f.cooled
                &&f.task!=null&&opening(f)&&i.getCoolDown(0)==CD&&ScopedRisingDragonAccess.aci$risingTasks().contains(f.task));
            return f.armed;
        }catch(Declined no){return false;}
        finally{if(!f.armed)f.revoked=true;START.remove();}
    }
    public static boolean enter(LivingEntity a,ManasSkillInstance i,int key,int mode){
        var f=START.get();return f==null||f.a!=a||f.i==i&&f.key==key&&mode==0&&!f.entered&&opening(f)&&(f.entered=true);
    }
    public static LivingEntity ray(LivingEntity a,double range,Supplier<LivingEntity> stock){
        var f=START.get();if(f==null||f.a!=a)return stock.get();
        return f.entered&&range==REACH&&opening(f)&&stock.get()==f.t?f.t:null;
    }
    public static boolean debit(LivingEntity a,double ap,double mp,BooleanSupplier stock){
        var f=START.get();if(f==null||f.a!=a)return stock.getAsBoolean();
        if(f.tried||!f.entered||!opening(f)||!candidate(f.a,f.i)||ap!=AURA||mp!=0D)return true;
        f.tried=true;var ep=TensuraStorages.getExistenceFrom(a);double x=ep.getAura(),y=ep.getMagicule();
        f.paid=!stock.getAsBoolean()&&ep==TensuraStorages.getExistenceFrom(a)&&Math.abs(x-ep.getAura()-AURA)<1e-6&&y==ep.getMagicule();
        return !f.paid||!opening(f);
    }
    public static void cooldown(LivingEntity a,ManasSkillInstance i,int cd,int mode,Runnable stock){
        var f=START.get();if(f==null||f.a!=a){stock.run();return;}
        if(f.cooled||!f.paid||f.i!=i||cd!=CD||mode!=0||!opening(f))throw new Declined();
        stock.run();f.cooled=i.getCoolDown(0)==CD;
    }
    public static void schedule(ServerLevel w,int delay,Runnable action,LivingEntity a,Runnable stock){
        var f=START.get();if(f==null||f.a!=a){stock.run();return;}
        if(!opening(f)||!f.paid||!f.cooled||w!=f.w||f.action!=null||action==null||delay!=WINDUP)throw new Declined();
        f.due=w.getGameTime()+WINDUP;f.action=action;stock.run();
    }
    public static boolean append(List<?> l,Object task,BooleanSupplier stock){
        var f=START.get();if(f==null||f.action==null)return stock.getAsBoolean();
        if(!(task instanceof NativeTask t)||l!=ScopedRisingDragonAccess.aci$risingTasks())throw new Declined();
        if(t.aci$risingAction()!=f.action)return stock.getAsBoolean();
        if(f.task!=null||!TASK.equals(task.getClass().getName())||t.aci$risingLevel()!=f.w||t.aci$risingAt()!=f.due
            ||!opening(f)||!f.paid||!f.cooled)throw new Declined();
        if(!stock.getAsBoolean()||!l.contains(task))throw new Declined();
        f.task=task;TASKS.put(task,f);return true;
    }
    private static boolean strikeNow(F f){
        double range=REACH+f.t.getBbWidth()*.5D+1D;var d=f.t.getDeltaMovement();
        return f.armed&&!f.revoked&&f.a.level()==f.w&&f.w.getGameTime()==f.due&&pair(f.a,f.t,f.i)&&f.a.hasLineOfSight(f.t)
            &&f.a.distanceToSqr(f.t)<=range*range&&vacant(f.a,f.t)&&safeLift(f.t,d.x*.3D,1.1D,d.z*.3D);
    }
    public static void runTask(Object task,Runnable action,MinecraftServer server,Runnable stock){
        var f=TASKS.remove(task);var old=DUE.get();DUE.remove();
        try{
            if(f==null){stock.run();return;}
            if(f.action!=action||f.w.getServer()!=server||!strikeNow(f)||!canSurviveFirst(f.a,f.t))return;
            f.expected=(float)(60D+ArtSupport.attack(f.a));if(!Float.isFinite(f.expected)||f.expected<=0)return;
            DUE.set(f);stock.run();
        }finally{if(old==null)DUE.remove();else DUE.set(old);}
    }
    public static boolean strike(LivingEntity a,LivingEntity t,ManasSkillInstance i,int mode){
        var f=DUE.get();return f==null||!f.ran&&f.a==a&&f.t==t&&f.i==i&&mode==0&&strikeNow(f)&&(f.ran=true);
    }
    public static boolean iframe(LivingEntity t,int value){
        var f=DUE.get();return f==null||f.ran&&f.t==t&&value==0&&!f.iframe&&strikeNow(f)&&canSurviveFirst(f.a,f.t)&&(f.iframe=true);
    }
    public static boolean hurt(LivingEntity t,DamageSource d,float n,BooleanSupplier stock){
        var f=DUE.get();if(f==null)return stock.getAsBoolean();
        if(!f.ran||!f.iframe||f.hurt||f.t!=t||!strikeNow(f)||!canSurviveFirst(f.a,f.t)||n!=f.expected||!raw(f,d)
            ||!(d instanceof TensuraDamageSource s)||s.tensura$getAbilityInstance()!=f.i||s.tensura$getAbilityMode()!=0)return false;
        f.hurt=true;return ScopedHachimanAura.damage(f.a,f.t,f.i,d,stock);
    }
    public static void launch(LivingEntity t,double x,double y,double z,Runnable stock){
        var f=DUE.get();if(f==null){stock.run();return;}
        var v=t.getDeltaMovement();
        if(f.hurt&&!f.moved&&f.t==t&&strikeNow(f)&&x==v.x*.3D&&y==1.1D&&z==v.z*.3D&&safeLift(f.t,x,y,z)){
            stock.run();f.moved=t.getDeltaMovement().equals(new Vec3(x,y,z));
        }
    }
    public static boolean dirty(LivingEntity t,boolean value){
        var f=DUE.get();return f==null||f.moved&&!f.dirty&&f.t==t&&value&&strikeNow(f)&&(f.dirty=true);
    }
    public static void juggle(LivingEntity a,LivingEntity t,int ticks,Runnable stock){
        var f=DUE.get();if(f==null){stock.run();return;}
        if(!f.moved||!f.dirty||f.a!=a||f.t!=t||ticks!=JUGGLE||!strikeNow(f)||f.stamp!=null||GRANT.get()!=null)return;
        GRANT.set(f);try{stock.run();}finally{GRANT.remove();}
    }
    @SuppressWarnings("unchecked")
    public static Object put(Map<?,?> map,Object key,Object value,LivingEntity a,LivingEntity t,int ticks,Supplier<Object> stock){
        var f=GRANT.get();
        if(f==null){
            if(a instanceof Mob mob){var old=MARKS.get(mob);
                if(old!=null&&t==old.t&&map==old.ownMap&&t.getUUID().equals(key)){old.revoked=true;MARKS.remove(mob,old);}
            }
            return stock.get();
        }
        if(f.a!=a||f.t!=t||ticks!=JUGGLE||!t.getUUID().equals(key)||map!=side(f.a)||map.containsKey(key)
            ||!(value instanceof Long until)||until!=f.due+JUGGLE||f.stamp!=null||!strikeNow(f))return null;
        var previous=stock.get();if(previous!=null||map.get(key)!=value)return previous;
        f.stamp=until;f.ownMap=(Map<UUID,Long>)map;MARKS.put(f.a,f);return null;
    }
    private static boolean owns(F f){
        return f!=null&&f.stamp!=null&&f.ownMap==side(f.a)&&f.ownMap.get(f.t.getUUID())==f.stamp;
    }
    private static boolean live(F f){return owns(f)&&!f.revoked&&f.a.level()==f.w&&f.w.getGameTime()<=f.stamp
        &&pair(f.a,f.t,f.i)&&!ArtSupport.isBoss(f.t)&&!ArtSupport.noForcedMove(f.t);}
    private static boolean raw(F f,DamageSource d){return d!=null&&d.getEntity()==f.a&&d.getDirectEntity()==f.a&&d.is(DamageTypes.MOB_ATTACK);}
    public static boolean melee(LivingEntity a,Entity t,DamageSource d,BooleanSupplier stock){
        var old=MELEE.get();MELEE.remove();
        try{
            if(a instanceof Mob mob){var f=MARKS.get(mob);
                if(live(f)&&f.t==t&&raw(f,d))MELEE.set(new Melee(f,d));
            }
            return stock.getAsBoolean();
        }finally{if(old==null)MELEE.remove();else MELEE.set(old);}
    }
    public static boolean follow(ManasSkillInstance i,LivingEntity a,LivingEntity t,DamageSource d,Changeable<?> amount,BooleanSupplier stock){
        var old=FOLLOW.get();FOLLOW.remove();
        try{
            var f=a instanceof Mob mob?MARKS.get(mob):null;
            if(f==null||f.t!=t||!owns(f))return stock.getAsBoolean();
            var m=MELEE.get();
            if(m==null||m.f!=f||m.d!=d||m.entered||f.i!=i||!live(f)||!raw(f,d)
                ||!(amount.get() instanceof Float n)||!Float.isFinite(n)||n<=0)return true;
            var v=t.getDeltaMovement();if(!safeLift(f.t,v.x*.5D,.3D,v.z*.5D))return true;
            m.entered=true;m.damage=amount;m.expected=n*1.25F;FOLLOW.set(m);return stock.getAsBoolean();
        }finally{if(old==null)FOLLOW.remove();else FOLLOW.set(old);}
    }
    private static boolean next(Melee m){return live(m.f)&&raw(m.f,m.d);}
    public static boolean amount(Changeable<?> c,Object number){
        var m=FOLLOW.get();return m==null||!m.multiplied&&m.damage==c&&number instanceof Float n&&n==m.expected
            &&Float.isFinite(n)&&next(m)&&(m.multiplied=true);
    }
    public static void lift(LivingEntity t,double x,double y,double z,Runnable stock){
        var m=FOLLOW.get();if(m==null){stock.run();return;}
        var v=t.getDeltaMovement();
        if(m.multiplied&&!m.lifted&&m.f.t==t&&next(m)&&x==v.x*.5D&&y==.3D&&z==v.z*.5D&&safeLift(m.f.t,x,y,z)){
            stock.run();m.lifted=t.getDeltaMovement().equals(new Vec3(x,y,z));
        }
    }
    public static boolean followDirty(LivingEntity t,boolean value){
        var m=FOLLOW.get();return m==null||m.lifted&&!m.dirty&&m.f.t==t&&value&&next(m)&&(m.dirty=true);
    }
    private static void unmark(F f){
        f.revoked=true;if(owns(f))f.ownMap.remove(f.t.getUUID());MARKS.remove(f.a,f);
    }
    public static void cleanup(MinecraftServer s){
        if(!MARKS.isEmpty())for(var f:List.copyOf(MARKS.values()))if(f.w.getServer()==s&&!live(f))unmark(f);
    }
    private static void invalidate(Predicate<F> rule){
        F f=START.get();if(f!=null&&rule.test(f))f.revoked=true;
        f=DUE.get();if(f!=null&&rule.test(f))f.revoked=true;
        for(var q:TASKS.values())if(rule.test(q))q.revoked=true;
        for(var q:List.copyOf(MARKS.values()))if(rule.test(q))unmark(q);
    }
    static void target(LivingChangeTargetEvent e){
        if(e.isCanceled()||!(e.getEntity().level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        invalidate(f->f.w==w&&(e.getEntity()==f.a&&e.getNewAboutToBeSetTarget()!=f.t
            ||e.getEntity()==f.t&&e.getNewAboutToBeSetTarget()!=f.a));
    }
    static void leave(EntityLeaveLevelEvent e){
        if(!(e.getLevel() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        invalidate(f->f.w==w&&(e.getEntity()==f.a||e.getEntity()==f.t));
    }
    static void stop(ServerStoppedEvent e){
        for(var f:List.copyOf(MARKS.values()))if(f.w.getServer()==e.getServer())unmark(f);
        TASKS.entrySet().removeIf(q->{var f=q.getValue();if(f.w.getServer()!=e.getServer())return false;
            ScopedRisingDragonAccess.aci$risingTasks().remove(q.getKey());return true;});
    }
}
