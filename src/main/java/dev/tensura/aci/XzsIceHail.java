package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.TensuraSkill;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** NPC-only initial native Ice Hail, original-foe impact and separately owned native Frostbite. */
public final class XzsIceHail {
    public interface ScopedSkill {}
    public interface ScopedFx {}
    private static final String P="com.maxime.infernoskills.";
    private static final String FX=P+"server.IceHailServer", BITE=P+"server.Frostbite$Bite";
    private static final String SHA="2b1953c83fcacdd9da0b468d766b08d577e56d840fd37bce823cb88895bbe6ea";
    private static final ResourceLocation ID=ResourceLocation.parse("tensuraxzs:ice_hunter");
    private static final int MODE=4, RANGE=12, FX_TTL=79, BITE_TTL=60;
    static final AciApi.Adapter INPUT=new StandardCast.Profile(AciApi.Role.DAMAGE,MODE,65,false,false,
        (a,i)->RANGE,(a,i,r)->Combat.currentHostile(a),(a,t,i)->t==Combat.currentHostile(a)&&candidate(a,i),t->null,true);
    private record Abi(Field user,Field level,Field instance,Field mode,Field kind,Field aim,Field charge,
                       Field bites,Field source,Field dps,Field ticks,Field age,Method project,Method cancel) {}
    private static final class Stack {
        static final Abi ABI=bind();
        private static Abi bind(){
            try{
                if(!OfflinePackProjectileProfile.matches()||!StockCastOwnership.pinnedPair()
                    ||!NightmareDiscovery.hasDigest("tensuraxzs",SHA))return null;
                Class<?> f=type(P+"server.ServerFx"), hail=type(FX), frost=type(P+"server.Frostbite"), bite=type(BITE);
                return new Abi(field(f,"user"),field(f,"level"),field(f,"instance"),field(f,"mode"),field(f,"kind"),
                    field(hail,"target"),field(hail,"charge"),field(frost,"BITES"),field(bite,"source"),field(bite,"perSecond"),
                    field(bite,"ticksLeft"),field(bite,"age"),method(type(P+"fx.IceFx$Spear"),"aim",Level.class,Entity.class,float.class),
                    method(hail,"onCancel"));
            }catch(ReflectiveOperationException|java.io.IOException|java.security.GeneralSecurityException|RuntimeException|LinkageError unavailable){return null;}
        }
        private static Class<?> type(String s)throws ReflectiveOperationException{return Class.forName(s,false,XzsIceHail.class.getClassLoader());}
        private static Field field(Class<?> c,String s)throws ReflectiveOperationException{
            var f=c.getDeclaredField(s);if(!f.trySetAccessible())throw new IllegalAccessException(s);return f;
        }
        private static Method method(Class<?> c,String s,Class<?>... args)throws ReflectiveOperationException{
            var m=c.getDeclaredMethod(s,args);if(!m.trySetAccessible())throw new IllegalAccessException(s);return m;
        }
    }
    private static final class Start{
        final Mob a,t;final ManasSkillInstance i;final int slot;final double quote;
        boolean entered,attempted,paid,revoked;Object fx;
        Start(Mob a,Mob t,ManasSkillInstance i,int slot,double q){this.a=a;this.t=t;this.i=i;this.slot=slot;quote=q;}
    }
    private static final class Lease{
        final WeakReference<Mob> a,t;final WeakReference<ManasSkillInstance> i;final WeakReference<Object> fx;
        final ServerLevel level;final long born;
        boolean armed,done,revoked;
        Vec3 center;
        Lease(Start s,Object o){a=new WeakReference<>(s.a);t=new WeakReference<>(s.t);i=new WeakReference<>(s.i);
            fx=new WeakReference<>(o);level=(ServerLevel)s.a.level();born=level.getGameTime();}
    }
    private record Bit(Lease owner,DamageSource source,float dps,long until){}
    private record Apply(Lease owner,LivingEntity target,DamageSource source){}
    private static final ThreadLocal<Start> START=new ThreadLocal<>();
    private static final ThreadLocal<Lease> TICK=new ThreadLocal<>(), IMPACT=new ThreadLocal<>();
    private static final ThreadLocal<Apply> APPLY=new ThreadLocal<>();
    private static final Map<Object,Lease> POOLS=new WeakHashMap<>();
    private static final Map<Mob,WeakReference<Lease>> OWNERS=new WeakHashMap<>();
    private static final Map<Object,Bit> BIT_MARKS=new WeakHashMap<>();
    private static final Map<Mob,Long> LAST=new WeakHashMap<>();
    private static final class Decline extends RuntimeException {Decline(){super(null,null,false,false);}}

    static boolean matches(ManasSkillInstance i){
        return Settings.enabled&&Settings.verifiedDefaults&&Settings.xzsIceHail&&!Settings.legacyNativeAdapters
            &&i!=null&&ID.equals(i.getSkillId())&&i.getModes()==7&&i.getSkill() instanceof ScopedSkill
            &&i.getSkill() instanceof TensuraSkill s&&s.getClass().getName().equals(P+"skill.IceHunterSkill")
            &&"ice_hail".equals(s.getModeId(i,MODE))&&Stack.ABI!=null;
    }
    private static boolean live(Mob a,Mob t,ManasSkillInstance i){
        if(a==null||t==null||!matches(i)||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()
            ||t.level()!=w||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t||!a.isAlive()||!t.isAlive()
            ||a.isRemoved()||t.isRemoved()||a.getTarget()!=t||t.getTarget()!=a||a.distanceToSqr(t)>RANGE*RANGE
            ||!a.hasLineOfSight(t)||!a.canAttack(t)||t.isInvulnerable()||t.isNoAi()||t.isBaby()
            ||w.getNearestPlayer(a,48)!=null||w.getNearestPlayer(t,48)!=null||!Combat.eligibleBaseDelayedAttack(a,t)
            ||StockCastOwnership.blocksAci(a)||NativeOrigins.changing(a)||NativeOrigins.changing(t)
            ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)||!NativeOwnership.singleOwnerLane(a,t,null)
            ||SerpentLance.summoned(a)||SerpentLance.summoned(t)||i.isSubInstance()||i.shouldRemove()||i.isTemporarySkill()
            ||i.isToggled()||!i.canInteractSkill(a)||AddonPressLanes.opponent(a,i)!=t||!XzsSovereignRays.clearWardState(w,a))return false;
        var store=SkillAPI.getSkillsFrom(a);
        return store!=null&&store.getSkill(ID).orElse(null)==i;
    }
    private static double quote(Mob a,ManasSkillInstance i){
        if(!(i.getSkill() instanceof TensuraSkill s)||s.getAuraCost(a,i,MODE)!=0)return Double.NaN;
        double mp=s.getMagiculeCost(a,i,MODE);return Double.isFinite(mp)&&mp>=2099.999&&mp<=3000?mp:Double.NaN;
    }
    private static boolean reserve(Mob a,double cost){
        var e=TensuraStorages.getExistenceFrom(a);
        if(e==null||!a.getAttributes().hasAttribute(TensuraAttributes.MAX_MAGICULE))return false;
        double max=a.getAttributeValue(TensuraAttributes.MAX_MAGICULE);
        return Double.isFinite(cost)&&Double.isFinite(max)&&max>0&&Double.isFinite(e.getAura())&&Double.isFinite(e.getMagicule())
            &&e.getMagicule()>=cost+Math.max(1D,max*.10);
    }
    private static Lease pending(Mob a){var p=OWNERS.get(a);return p==null?null:p.get();}
    static boolean candidate(Mob a,ManasSkillInstance i){
        return a.getTarget() instanceof Mob t&&a.distanceToSqr(t)>=16&&live(a,t,i)&&pending(a)==null
            &&a.level().getGameTime()>=LAST.getOrDefault(a,0L)&&!i.onCoolDown(MODE)&&i.canActivateSkill(a,MODE)
            &&reserve(a,quote(a,i));
    }
    private static boolean inSlot(Mob a,ManasSkillInstance i,int slot){
        var b=TensuraStorages.getAbilityFrom(a);return b!=null&&b.isAbilityInActivePreset(slot,i.getSkill(),MODE);
    }
    private static boolean finite(Vec3 p){return p!=null&&Double.isFinite(p.x)&&Double.isFinite(p.y)&&Double.isFinite(p.z);}
    private static double horizontal(Vec3 a,Vec3 b){double x=a.x-b.x,z=a.z-b.z;return x*x+z*z;}
    private static boolean loaded(ServerLevel w,Vec3 a,Vec3 b,double margin){
        if(!finite(a)||!finite(b)||a.distanceToSqr(b)>128D*128D)return false;
        int x0=BlockPos.containing(Math.min(a.x,b.x)-margin,0,0).getX()>>4, x1=BlockPos.containing(Math.max(a.x,b.x)+margin,0,0).getX()>>4;
        int z0=BlockPos.containing(0,0,Math.min(a.z,b.z)-margin).getZ()>>4, z1=BlockPos.containing(0,0,Math.max(a.z,b.z)+margin).getZ()>>4;
        for(int x=x0;x<=x1;x++)for(int z=z0;z<=z1;z++)if(!w.hasChunkAt(new BlockPos(x<<4,w.getMinBuildHeight(),z<<4)))return false;
        return true;
    }
    private static boolean anchored(ServerLevel w,Vec3 center,Mob t){
        return finite(center)&&t!=null&&horizontal(center,t.position())<=9&&Math.abs(center.y-t.getY())<=3&&loaded(w,center,center,10);
    }
    private static void aim(Mob a,Mob t){a.lookAt(Anchor.EYES,t.position().add(0,-.35,0));a.setYHeadRot(a.getYRot());}
    static boolean press(Mob a,LivingEntity target,ManasSkillInstance i,int slot,BooleanSupplier original){
        if(START.get()!=null||target!=a.getTarget()||!(target instanceof Mob t)||!candidate(a,i)||!inSlot(a,i,slot))return false;
        var f=new Start(a,t,i,slot,quote(a,i));
        if(!authorized(f))return false;
        START.set(f);
        float x=a.getXRot(),y=a.getYRot(),h=a.getYHeadRot();
        boolean ok=false;
        try{
            if(rawBite(t)!=null)return false;
            aim(a,t);
            // Provider's current ground target; withhold rather than replace a bad/missing ray.
            var projected=Stack.ABI.project.invoke(null,a.level(),a,1f);
            if(!(projected instanceof Vec3 p)||!anchored((ServerLevel)a.level(),p,t))return false;
            if(!original.getAsBoolean()||!f.entered||!f.paid||f.fx==null)return false;
            var l=POOLS.get(f.fx);
            if(l==null||!authorized(f))return false;
            l.armed=true;ok=true;return true;
        }catch(Decline|ReflectiveOperationException unavailable){return false;}
        finally{if(!ok&&f.fx!=null)revoke(POOLS.get(f.fx));a.setXRot(x);a.setYRot(y);a.setYHeadRot(h);START.remove();}
    }
    private static boolean authorized(Start f){
        return !f.revoked&&live(f.a,f.t,f.i)&&inSlot(f.a,f.i,f.slot)&&Combat.authorizesDirectPress(f.a,f.t,f.i,MODE);
    }
    public static boolean enter(LivingEntity a,ManasSkillInstance i,int key,int mode){
        var f=START.get();
        if(f==null||a!=f.a)return !(mode==MODE&&a instanceof Mob m&&pending(m)!=null);
        if(f.entered||f.i!=i||key!=f.slot||mode!=MODE||!authorized(f))return false;
        f.entered=true;return true;
    }
    public static boolean keepInput(LivingEntity a,int mode){return !(mode==MODE&&a instanceof Mob m&&pending(m)!=null);}
    public static boolean pay(LivingEntity a,double amount,BooleanSupplier original){
        var f=START.get();
        if(f==null||f.a!=a)return original.getAsBoolean();
        if(!f.entered||f.attempted||amount!=f.quote||!authorized(f)||!reserve(f.a,amount))return false;
        f.attempted=true;LAST.put(f.a,a.level().getGameTime()+160);
        var d=TensuraStorages.getExistenceFrom(a);double mp=d.getMagicule(),ap=d.getAura();
        if(!original.getAsBoolean())return false;
        f.paid=Math.abs(mp-d.getMagicule()-amount)<1.e-5&&d.getAura()==ap;
        return f.paid;
    }
    private static boolean bound(Object o,Mob a,ManasSkillInstance i,ServerLevel w){
        var f=Stack.ABI;
        if(f==null||!(o instanceof ScopedFx)||!FX.equals(o.getClass().getName()))return false;
        try{return f.user.get(o)==a&&f.level.get(o)==w&&f.instance.get(o)==i&&f.mode.getInt(o)==MODE&&f.kind.getByte(o)==37
            &&f.charge.getDouble(o)==0D;}
        catch(ReflectiveOperationException|RuntimeException unavailable){return false;}
    }
    public static boolean enqueue(Object o,BooleanSupplier original){
        var f=START.get();if(f==null)return original.getAsBoolean();
        try{if(Stack.ABI.user.get(o)!=f.a)return original.getAsBoolean();}
        catch(ReflectiveOperationException|RuntimeException unavailable){throw new Decline();}
        if(!f.entered||!f.paid||f.fx!=null||!bound(o,f.a,f.i,(ServerLevel)f.a.level())||!authorized(f))throw new Decline();
        f.fx=o;var l=new Lease(f,o);POOLS.put(o,l);OWNERS.put(f.a,new WeakReference<>(l));
        if(!original.getAsBoolean()){revoke(l);throw new Decline();}
        return true;
    }
    private static boolean valid(Lease l){
        if(l==null||!l.armed||l.revoked||l.done)return false;
        var a=l.a.get();var t=l.t.get();var i=l.i.get();var o=l.fx.get();
        long age=l.level.getGameTime()-l.born;
        return a!=null&&age>=0&&age<FX_TTL&&pending(a)==l&&bound(o,a,i,l.level)&&live(a,t,i)
            &&(l.center==null||loaded(l.level,l.center,l.center,10));
    }
    private static void detach(Lease l){if(l==null)return;var a=l.a.get();if(a!=null&&pending(a)==l)OWNERS.remove(a);}
    private static void revoke(Lease l){if(l!=null){l.revoked=true;detach(l);}}
    private static void cancel(Object o,Lease l){
        revoke(l);try{Stack.ABI.cancel.invoke(o);}catch(ReflectiveOperationException|RuntimeException|LinkageError unavailable){}
    }
    public static boolean tick(Object o,BooleanSupplier original){
        var l=POOLS.get(o);if(l==null)return original.getAsBoolean();
        if(TICK.get()!=null||!valid(l)){cancel(o,l);return true;}
        var a=l.a.get();var t=l.t.get();if(a==null||t==null){cancel(o,l);return true;}
        float x=a.getXRot(),y=a.getYRot(),h=a.getYHeadRot();TICK.set(l);
        try{
            if(l.center==null)aim(a,t);
            boolean done=original.getAsBoolean();if(done){l.done=true;detach(l);}return done;
        }catch(Decline denied){cancel(o,l);return true;}
        finally{a.setXRot(x);a.setYRot(y);a.setYHeadRot(h);TICK.remove();}
    }
    public static BlockHitResult trace(Level level,Entity actor,ClipContext ctx,Supplier<BlockHitResult> original){
        var f=START.get();var l=TICK.get();
        boolean scoped=f!=null&&actor==f.a||l!=null&&actor==l.a.get();
        if(scoped&&(!(level instanceof ServerLevel w)||!loaded(w,ctx.getFrom(),ctx.getTo(),1)))throw new Decline();
        return original.get();
    }
    public static void rain(Object o,Runnable original){
        var l=POOLS.get(o);if(l==null){original.run();return;}
        if(TICK.get()!=l||!valid(l)||l.center!=null)throw new Decline();
        try{
            if(!(Stack.ABI.aim.get(o) instanceof Vec3 c)||!anchored(l.level,c,l.t.get()))throw new Decline();
            l.center=c;
        }catch(ReflectiveOperationException unavailable){throw new Decline();}
        original.run();
    }
    public static void impact(Object o,Vec3 position,Runnable original){
        var l=POOLS.get(o);if(l==null){original.run();return;}
        if(TICK.get()!=l||l.center==null||IMPACT.get()!=null||!valid(l)||!loaded(l.level,position,position,3))throw new Decline();
        IMPACT.set(l);try{original.run();}finally{IMPACT.remove();}
    }
    public static List<LivingEntity> targets(Object o,List<LivingEntity> nativeList){
        var l=POOLS.get(o);if(l==null)return nativeList;
        var t=l.t.get();return t!=null&&IMPACT.get()==l&&valid(l)&&nativeList.stream().anyMatch(x->x==t)?List.of(t):List.of();
    }
    public static boolean hit(Object o,Entity t){var l=POOLS.get(o);return l==null||IMPACT.get()==l&&t==l.t.get()&&valid(l);}
    public static boolean damage(Object o,LivingEntity t,DamageSource s,float n){
        var l=POOLS.get(o);
        return l==null||s.getEntity()==l.a.get()&&Float.isFinite(n)&&n>=0&&n<=10.401f&&hit(o,t);
    }

    private static Object rawBite(LivingEntity t)throws ReflectiveOperationException{
        return ((Map<?,?>)Stack.ABI.bites.get(null)).get(t);
    }
    private static boolean owns(Object o,Bit b){
        if(o==null||b==null||!BITE.equals(o.getClass().getName()))return false;
        try{return Stack.ABI.source.get(o)==b.source&&Stack.ABI.dps.getFloat(o)==b.dps;}
        catch(ReflectiveOperationException|RuntimeException unavailable){return false;}
    }
    private static boolean bitLive(Bit b,LivingEntity t){
        var l=b.owner;long now=l.level.getGameTime();
        return !l.revoked&&t==l.t.get()&&now<=b.until&&now-l.born<FX_TTL+BITE_TTL
            &&b.source.getEntity()==l.a.get()&&live(l.a.get(),l.t.get(),l.i.get());
    }
    /** The optional provider impact grants one callback authority; no synthetic Bite. */
    public static void bite(Object o,LivingEntity t,DamageSource s,float n,int seconds,Runnable original){
        var l=POOLS.get(o);if(l==null){original.run();return;}
        if(!hit(o,t)||seconds!=3||!(n>=1.5f&&n<=1.951f)||s.getEntity()!=l.a.get()||APPLY.get()!=null)return;
        APPLY.set(new Apply(l,t,s));try{original.run();}finally{APPLY.remove();}
    }
    private static void clearOwned(Object o,Bit b,boolean full)throws ReflectiveOperationException{
        if(!owns(o,b))return;
        Stack.ABI.ticks.setInt(o,0);
        if(full){Stack.ABI.source.set(o,null);Stack.ABI.dps.setFloat(o,0f);Stack.ABI.age.setInt(o,0);BIT_MARKS.remove(o);}
    }
    public static void apply(LivingEntity t,DamageSource s,float n,int seconds,Runnable original){
        var f=APPLY.get();
        if(f==null&&!Settings.xzsIceHail&&BIT_MARKS.isEmpty()){original.run();return;}
        Object before;
        try{before=rawBite(t);}catch(ReflectiveOperationException|RuntimeException unavailable){if(f==null)original.run();return;}
        var old=before==null?null:BIT_MARKS.get(before);
        if(f==null||f.target!=t||f.source!=s){
            if(old!=null)try{clearOwned(before,old,true);}catch(ReflectiveOperationException|RuntimeException ignore){}
            original.run();return;
        }
        if(IMPACT.get()!=f.owner||!valid(f.owner)||f.owner.t.get()!=t
            ||before!=null&&(old==null||old.owner!=f.owner||!owns(before,old)))return;
        original.run();
        try{
            Object after=rawBite(t);
            if(after==null||!BITE.equals(after.getClass().getName())||before!=null&&after!=before)return;
            var data=Stack.ABI;
            var src=data.source.get(after);float amt=data.dps.getFloat(after);int ticks=data.ticks.getInt(after);
            if((src!=s&&(old==null||src!=old.source))||!(src instanceof DamageSource source)
                ||source.getEntity()!=f.owner.a.get())return;
            if(!(amt>=1.5f&&amt<=1.951f)||ticks<=0||ticks>BITE_TTL){data.ticks.setInt(after,0);return;}
            BIT_MARKS.put(after,new Bit(f.owner,source,amt,f.owner.level.getGameTime()+BITE_TTL));
        }catch(ReflectiveOperationException|RuntimeException unavailable){/* A native candidate is never replayed. */}
    }
    /** Runs before the provider decrements time, freezes, changes iFrames or attacks. */
    public static Object beforeBiteTick(Map.Entry<?,?> entry,Object o){
        var b=BIT_MARKS.get(o);if(b==null||!(entry.getKey() instanceof LivingEntity t))return o;
        if(owns(o,b)&&!bitLive(b,t))try{clearOwned(o,b,false);}catch(ReflectiveOperationException|RuntimeException unavailable){}
        return o;
    }
    public static boolean freeze(LivingEntity t){
        if(BIT_MARKS.isEmpty())return true;
        try{
            Object o=rawBite(t);var b=BIT_MARKS.get(o);
            return b==null||!owns(o,b)||bitLive(b,t);
        }catch(ReflectiveOperationException|RuntimeException unavailable){return false;}
    }
    public static boolean biteDamage(Object o,LivingEntity t,DamageSource s,float d){
        var b=BIT_MARKS.get(o);return b==null||!owns(o,b)||s==b.source&&d==b.dps&&bitLive(b,t);
    }
    private static boolean retarget(Mob a,Mob t,net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent e){
        return e.getEntity()==a&&e.getNewAboutToBeSetTarget()!=t||e.getEntity()==t&&e.getNewAboutToBeSetTarget()!=a;
    }
    static void target(net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent e){
        if(e.isCanceled())return;
        var f=START.get();if(f!=null&&retarget(f.a,f.t,e))f.revoked=true;
        for(var l:POOLS.values())if(retarget(l.a.get(),l.t.get(),e))l.revoked=true;
        for(var b:BIT_MARKS.values()){var l=b.owner;if(retarget(l.a.get(),l.t.get(),e))l.revoked=true;}
    }
    static void leave(net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent e){
        var t=e.getEntity();var f=START.get();if(f!=null&&(t==f.a||t==f.t))f.revoked=true;
        for(var l:POOLS.values())if(t==l.a.get()||t==l.t.get())l.revoked=true;
        for(var b:BIT_MARKS.values()){var l=b.owner;if(t==l.a.get()||t==l.t.get())l.revoked=true;}
    }
    private XzsIceHail(){}
}
