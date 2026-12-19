package dev.tensura.aci;

import com.github.hvnbael.trnightmare.ability.magic.maker.MakeMagic;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.damage.*;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.EnergyHelper;
import java.lang.ref.WeakReference;
import java.util.*;
import java.util.function.*;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;

/** Legacy Ice Dragon native ownership, trajectory, targeted breath and bite. Not the unrelated Dragon Factor. */
public enum ScopedLegacyIceDragon implements AciApi.Adapter {
    INPUT("ice_molding_dragon",60,63000,300,90,24,60F,100F),
    TIGER("ice_molding_tiger",30,20000,400,40,13,45.31F,21.75F);
    public static final String TIGER_SKILL="com.github.hvnbael.trnightmare.ability.magic.maker.IceMoldTiger";
    public static final String TIGER_BODY="com.github.hvnbael.trnightmare.entity.maker.IceTigerEntity";
    public static final String SKILL="com.github.hvnbael.trnightmare.ability.magic.maker.IceMoldDragon";
    public static final String BODY="com.github.hvnbael.trnightmare.entity.maker.IceDragonEntity";
    private final ResourceLocation id;
    private final int windup,cost,life,cd;
    private final double range;
    private final float area,melee;
    ScopedLegacyIceDragon(String id,int windup,int cost,int life,int cd,double range,float area,float melee){
        this.id=ResourceLocation.parse("trnightmare:"+id);this.windup=windup;this.cost=cost;this.life=life;this.cd=cd;this.range=range;this.area=area;this.melee=melee;
    }
    public interface Hook {}
    public interface Mark {
        Object aci$iceDragon();void aci$iceDragon(Object lease);
        UUID aci$iceOwner();LivingEntity aci$iceFocus();DamageSource aci$iceSource();
    }
    private record Provider(java.lang.reflect.Method cfg,java.lang.reflect.Field active,java.lang.reflect.Field[] fields){}
    private static final ClassValue<Optional<Provider>> PROV=new ClassValue<>(){
        protected Optional<Provider> computeValue(Class<?> c){
            try{
                var m=c.getDeclaredMethod("cfg");
                boolean tiger=c.getName().equals(TIGER_SKILL);
                var n=Class.forName(tiger?TIGER_BODY:BODY,false,c.getClassLoader());var a=n.getDeclaredField("ACTIVE");
                if(!m.trySetAccessible()||!a.trySetAccessible())return Optional.empty();
                String[] keys=tiger?new String[]{"castTicks","magiculeCost","cooldown","lifetimeTicks","maxHealth","armor","speed","biteDamage","pounceDamage","pounceIntervalTicks","pounceMinRange","pounceMaxRange"}:
                    new String[]{"castTicks","magiculeCost","cooldown","lifetimeTicks","aimRange","circleRadius","circleHeight","flightSpeed",
                    "breathIntervalTicks","breathPulses","breathPulseTicks","breathLength","breathDegrees","breathDamage","breathFreezeTicks","diveDamage","diveSpeed"};
                var fs=new java.lang.reflect.Field[keys.length];
                for(int j=0;j<fs.length;j++)fs[j]=m.getReturnType().getField(keys[j]);
                return Optional.of(new Provider(m,a,fs));
            }catch(ReflectiveOperationException|RuntimeException|LinkageError bad){return Optional.empty();}
        }
    };
    private static Provider provider(ManasSkillInstance i){return PROV.get(i.getSkill().getClass()).orElse(null);}
    private static Map<?,?> active(ManasSkillInstance i){
        try{var p=provider(i);return p!=null&&p.active.get(null) instanceof Map<?,?> m?m:null;}
        catch(ReflectiveOperationException|RuntimeException|LinkageError bad){return null;}
    }
    private static boolean config(ManasSkillInstance i){
        try{
            var p=provider(i);if(p==null)return false;var c=p.cfg.invoke(null);if(c==null)return false;
            double[] e=i.getSkill().getClass().getName().equals(TIGER_SKILL)?new double[]{30,20000,40,400,60,4,.34,21.75F,45.31F,80,3,10}:
                new double[]{60,63000,90,300,40,7,6,.7,60,4,5,8,35,60,60,100,1.1};
            for(int j=0;j<e.length;j++)if(!(p.fields[j].get(c) instanceof Number n)||n.doubleValue()!=e[j])return false;
            return true;
        }catch(ReflectiveOperationException|RuntimeException|LinkageError bad){return false;}
    }
    static ScopedLegacyIceDragon adapter(ManasSkillInstance i){
        if(!Settings.enabled||!Settings.verifiedDefaults||Settings.legacyNativeAdapters||!OfflinePackProjectileProfile.matches()
            ||!VerifiedLanes.pinnedCore()||!StockCastOwnership.pinnedPair()||i==null||i.getModes()!=1||!(i.getSkill() instanceof Hook))return null;
        String raw=i.getSkill().getClass().getName();
        if(INPUT.id.equals(i.getSkillId())&&raw.equals(SKILL)&&Settings.legacyIceDragon&&config(i))return INPUT;
        if(TIGER.id.equals(i.getSkillId())&&raw.equals(TIGER_SKILL)&&Settings.legacyIceTiger&&config(i))return TIGER;
        return null;
    }
    public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    public int mode(){return 0;}
    public double priority(){return 74;}
    public double range(Mob a,ManasSkillInstance i){return range;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public int castTicks(Mob a,ManasSkillInstance i){return i.getSkill() instanceof MakeMagic m?m.getCastingTime(i,a):-1;}
    static boolean candidate(Mob a,ManasSkillInstance i){var g=adapter(i);return g!=null&&g.eligible(a,a.getTarget(),i);}
    private static boolean loaded(ServerLevel w,AABB box){return w.getWorldBorder().isWithinBounds(box)
        &&w.hasChunksAt(BlockPos.containing(box.minX,box.minY,box.minZ),BlockPos.containing(box.maxX,box.maxY,box.maxZ));}
    private boolean pair(Mob a,LivingEntity t,ManasSkillInstance i){
        if(adapter(i)!=this||a.getClass()!=GoblinEntity.class||t==null||t.getClass()!=Zombie.class||a.getTarget()!=t||((Mob)t).getTarget()!=a
            ||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()||t.level()!=w||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t
            ||!a.isAlive()||!t.isAlive()||t.isInvulnerable()||a.isBaby()||t.isBaby()||a.isNoAi()||((Mob)t).isNoAi()
            ||a.isPassenger()||a.isVehicle()||t.isPassenger()||t.isVehicle()||StockCastOwnership.blocksAci(a)
            ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)||!NativeOwnership.singleOwnerLane(a,t,null)
            ||SerpentLance.summoned(a)||SerpentLance.summoned((Mob)t)||!Combat.eligibleBaseDelayedAttack(a,t)||!a.hasLineOfSight(t)
            ||w.getNearestPlayer(a,72)!=null||w.getNearestPlayer(t,72)!=null||a.distanceToSqr(t)>range*range
            ||!loaded(w,new AABB(a.getEyePosition(),t.getEyePosition()).inflate(18))
            ||!Double.isFinite(i.getMastery())||i.getMastery()<0||i.isMastered(a)||i.isTemporarySkill()||i.isSubInstance()||i.shouldRemove()
            ||!i.canInteractSkill(a)||!(i.getSkill() instanceof MakeMagic m)||m.getMagiculeCost(a,i,0)!=cost||m.getAuraCost(a,i,0)!=0)return false;
        var bag=SkillAPI.getSkillsFrom(a);return bag!=null&&bag.getSkill(id).orElse(null)==i;
    }
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){
        if(!pair(a,t,i)||a.distanceToSqr(t)<25||i.onCoolDown(0)||!i.canActivateSkill(a,0)||castTicks(a,i)<1||castTicks(a,i)>windup)return false;
        var m=active(i);if(m==null||m.containsKey(a.getUUID()))return false;
        var e=TensuraStorages.getExistenceFrom(a);double max=EnergyHelper.getMaxMagicule(a);
        return e!=null&&Double.isFinite(max)&&max>0&&Double.isFinite(e.getAura())&&Double.isFinite(e.getMagicule())&&e.getMagicule()>=cost+Math.max(1,max*.10);
    }
    static boolean aim(Mob a,LivingEntity t,ManasSkillInstance i){
        var r=adapter(i);if(r==null||!r.eligible(a,t,i))return false;
        a.lookAt(Anchor.EYES,t.getBoundingBox().getCenter());a.setYHeadRot(a.getYRot());return true;
    }
    private static final class Frame {
        final ScopedLegacyIceDragon route;final Mob a;final LivingEntity t;final ManasSkillInstance i;final int key;final ServerLevel w;final long born;
        Entity body;Map<?,?> active;boolean entered,attempted,paid,inserted,armed,revoked;
        Frame(Mob a,LivingEntity t,ManasSkillInstance i,int key){route=adapter(i);this.a=a;this.t=t;this.i=i;this.key=key;w=(ServerLevel)a.level();born=w.getGameTime();}
        boolean pair(){return !revoked&&route!=null&&route.pair(a,t,i);}
        boolean slot(){var s=TensuraStorages.getAbilityFrom(a);return s!=null&&s.isAbilityInActivePreset(key,i.getSkill(),0);}
        boolean owns(){return active!=null&&active(i)==active&&body!=null&&active.get(a.getUUID())==body;}
        boolean tick(){
            if(!armed||!pair()||!owns()||!inserted||body.level()!=w||body.isRemoved()||w.getEntity(body.getUUID())!=body
                ||!a.getUUID().equals(((Mark)body).aci$iceOwner())||((Mark)body).aci$iceFocus()!=t||w.getGameTime()-born<0
                ||w.getGameTime()-born>route.life||body.position().distanceToSqr(a.position())>38*38)return false;
            return loaded(w,new AABB(body.position(),t.position()).inflate(12));
        }
    }
    private static final WeakHashMap<Mob,WeakReference<Frame>> CASTS=new WeakHashMap<>();
    private static final ThreadLocal<Frame> INPUT_SCOPE=new ThreadLocal<>(),TICK=new ThreadLocal<>();
    private static final class Strike {
        final Frame f;final DamageSource nativeSource;final boolean bite;DamageSource first,second;
        Strike(Frame f,DamageSource s,boolean bite){this.f=f;this.nativeSource=s;this.bite=bite;}
    }
    private static final ThreadLocal<Strike> DAMAGE=new ThreadLocal<>();
    private static final class Declined extends RuntimeException {Declined(){super(null,null,false,false);}}
    private static Frame frame(Object o){return o instanceof Mark m&&m.aci$iceDragon() instanceof Frame f?f:null;}
    static boolean release(Mob a,LivingEntity t,ManasSkillInstance i,int key,Runnable stock){
        if(INPUT_SCOPE.get()!=null||!aim(a,t,i))return false;
        var f=new Frame(a,t,i,key);if(!f.slot()||!f.pair())return false;
        INPUT_SCOPE.set(f);
        try{
            stock.run();
            if(!f.paid||!f.inserted||!f.owns()||!f.slot()||!f.pair()||i.getCoolDown(0)!=f.route.cd||((Mark)f.body).aci$iceFocus()!=t)return false;
            f.armed=true;CASTS.put(a,new WeakReference<>(f));return true;
        }catch(Declined e){return false;}
        finally{
            INPUT_SCOPE.remove();
            if(!f.armed){f.revoked=true;if(f.body!=null&&frame(f.body)==f&&!f.body.isRemoved())f.body.discard();
                if(f.active!=null&&f.body!=null)f.active.remove(a.getUUID(),f.body);}
        }
    }
    public static void enter(MakeMagic m,LivingEntity a,ManasSkillInstance i,int held,int key,int mode,Runnable stock){
        var f=INPUT_SCOPE.get();if(f==null||f.a!=a){stock.run();return;}
        if(f.entered||f.i!=i||i.getSkill()!=m||key!=f.key||mode!=0||held!=f.route.castTicks(f.a,i)||!f.slot()||!f.pair())return;
        f.entered=true;stock.run();
    }
    public static boolean debit(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier stock){
        var f=INPUT_SCOPE.get();if(f==null||f.a!=a)return stock.getAsBoolean();
        if(!f.entered||f.attempted||i!=f.i||mode!=0||!f.slot()||!f.pair()||!candidate(f.a,i))return true;
        f.attempted=true;var e=TensuraStorages.getExistenceFrom(a);double mp=e.getMagicule(),ap=e.getAura();
        if(stock.getAsBoolean())return true;
        f.paid=TensuraStorages.getExistenceFrom(a)==e&&Math.abs(mp-e.getMagicule()-f.route.cost)<1e-6&&e.getAura()==ap;return !f.paid;
    }
    private static boolean source(Frame f,DamageSource s){
        return s!=null&&s.getEntity()==f.a&&s instanceof TensuraDamageSource ds&&ds.tensura$getAbilityInstance()==f.i&&ds.tensura$getAbilityMode()==0;
    }
    public static Object claim(Map<?,?> m,Object key,Object body,LivingEntity a,DamageSource s,float breath,float dive,Supplier<Object> stock){
        var f=INPUT_SCOPE.get();if(f==null||f.a!=a)return stock.get();
        if(!f.paid||f.body!=null||m==null||m!=active(f.i)||!f.a.getUUID().equals(key)||m.containsKey(key)
            ||!(body instanceof Entity e)||!(body instanceof Mark tag)||!e.getClass().getName().equals(f.route==TIGER?TIGER_BODY:BODY)||e.shouldBeSaved()
            ||tag.aci$iceDragon()!=null||tag.aci$iceFocus()!=(f.route==TIGER?null:f.t)||!a.getUUID().equals(tag.aci$iceOwner())||tag.aci$iceSource()!=s
            ||!source(f,s)||breath!=f.route.area||dive!=f.route.melee||!f.slot()||!f.pair()
            ||e.level()!=f.w||e.position().distanceToSqr(a.position())>64||!loaded(f.w,e.getBoundingBox().inflate(9)))throw new Declined();
        f.body=e;f.active=m;tag.aci$iceDragon(f);
        Object result=stock.get();
        if(result!=null||!f.owns())throw new Declined();
        return result;
    }
    public static boolean spawn(ServerLevel w,Entity e,LivingEntity a,BooleanSupplier stock){
        var f=INPUT_SCOPE.get();if(f==null||f.a!=a)return stock.getAsBoolean();
        if(f.body!=e||frame(e)!=f||f.w!=w||f.inserted||!f.owns()||!f.slot()||!f.pair())throw new Declined();
        if(!stock.getAsBoolean()||w.getEntity(e.getUUID())!=e||!f.owns())throw new Declined();
        return f.inserted=true;
    }
    public static void tick(Entity e,Runnable stock){
        var f=frame(e);if(f==null||e.level().isClientSide()){stock.run();return;}
        if(!f.tick()||TICK.get()!=null){if(!e.isRemoved())e.discard();return;}
        TICK.set(f);try{stock.run();}finally{TICK.remove();}
    }
    public static LivingEntity focus(Object body,LivingEntity wanted){
        var f=frame(body);if(f==null)return wanted;
        if(TICK.get()==f&&wanted==f.t&&f.tick())return wanted;
        f.revoked=true;return null;
    }
    public static <T extends Entity> List<T> targets(Object body,ServerLevel w,Class<T> type,AABB b,Predicate<? super T> p,Function<Predicate<? super T>,List<T>> stock){
        var f=frame(body);if(f==null)return stock.apply(p);
        if(TICK.get()!=f||!f.tick()||w!=f.w||!loaded(w,b)||!type.equals(LivingEntity.class))return List.of();
        return stock.apply(t->t==f.t&&p.test(t));
    }
    public static boolean hit(Object body,LivingEntity t,DamageSource s,float amount,boolean bite,BooleanSupplier stock){
        var f=frame(body);if(f==null)return stock.getAsBoolean();
        if(TICK.get()!=f||DAMAGE.get()!=null||!f.tick()||t!=f.t||!source(f,s)||s!=((Mark)body).aci$iceSource()||amount!=(bite?f.route.melee:f.route.area))return false;
        var d=new Strike(f,s,bite);DAMAGE.set(d);
        try{return stock.getAsBoolean();}finally{DAMAGE.remove();}
    }
    public static boolean direct(LivingEntity t,DamageSource s,DamageSource entry){
        var d=DAMAGE.get();return d==null||d.nativeSource!=entry||d.f.tick()&&d.f.t==t&&source(d.f,s);
    }
    public static boolean split(Entity t,DamageSource first,DamageSource second,DamageSource entry,BooleanSupplier stock){
        var d=DAMAGE.get();if(d==null||d.nativeSource!=entry)return stock.getAsBoolean();
        if(d.first!=null||d.f.t!=t||!d.f.tick()||!source(d.f,first)||!source(d.f,second))return false;
        d.first=first;d.second=second;
        try{return stock.getAsBoolean();}finally{d.first=d.second=null;}
    }
    public static boolean splitNext(Entity t,DamageSource first,DamageSource second){
        var d=DAMAGE.get();if(d==null||d.first==null||!(first==d.first&&second==d.second||first==d.second&&second==d.first))return true;
        return d.f.tick()&&t==d.f.t;
    }
    public static boolean ice(Object body,LivingEntity a,LivingEntity t){
        var f=frame(body);return f==null||TICK.get()==f&&a==f.a&&t==f.t&&f.tick();
    }
    public static boolean frost(LivingEntity t,int ticks){
        var f=TICK.get();return f==null||f.tick()&&t==f.t&&(ticks==60||ticks==70);
    }
    public static boolean status(LivingEntity t,net.minecraft.world.effect.MobEffectInstance e,Entity owner){
        var f=TICK.get();return f==null||f.tick()&&f.t==t&&f.a==owner&&e.getDuration()==60&&e.getAmplifier()==0
          &&e.is(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN)&&!t.hasEffect(e.getEffect());
    }
    public static boolean targetBody(Mob m,LivingEntity next){
        var f=frame(m);if(f==null||f.route!=TIGER)return true;
        if(next==null){if(f.armed)f.revoked=true;return true;}
        if(f.body==m&&next==f.t&&f.owns()&&f.pair())return true;
        f.revoked=true;return false;
    }
    public static boolean canBite(Mob m,Entity t){
        var f=frame(m);return f==null||f.route==TIGER&&TICK.get()==f&&f.tick()&&t==f.t;
    }
    public static boolean collision(Entity a,Entity b){return frame(a)!=null||frame(b)!=null;}
    public static void target(LivingChangeTargetEvent e){
        if(e.isCanceled()||!(e.getEntity() instanceof Mob a))return;
        revoke(INPUT_SCOPE.get(),e);revoke(TICK.get(),e);
        var f=CASTS.get(a);if(f!=null)revoke(f.get(),e);
        if(a.getTarget() instanceof Mob old){var v=CASTS.get(old);if(v!=null)revoke(v.get(),e);}
    }
    private static void revoke(Frame f,LivingChangeTargetEvent e){
        if(f!=null&&((e.getEntity()==f.a&&e.getNewAboutToBeSetTarget()!=f.t)||(e.getEntity()==f.t&&e.getNewAboutToBeSetTarget()!=f.a)))f.revoked=true;
    }
}
