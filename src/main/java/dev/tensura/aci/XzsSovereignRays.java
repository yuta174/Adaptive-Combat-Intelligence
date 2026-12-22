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

/** Mode zero only: paid native press, minimum native autonomous release, owned short-lived Fx. */
public final class XzsSovereignRays {
    public interface ScopedSkill {}
    public interface ScopedFx {}
    private static final ResourceLocation ID=ResourceLocation.parse("tensuraxzs:flame_sovereign");
    private static final String PKG="com.maxime.infernoskills.";
    private static final String FX=PKG+"server.SovereignRaysServer";
    private static final String SHA="2b1953c83fcacdd9da0b468d766b08d577e56d840fd37bce823cb88895bbe6ea";
    private static final int RANGE=16, TTL=65, BACKOFF=120;
    static final AciApi.Adapter INPUT=new StandardCast.Profile(AciApi.Role.DAMAGE,0,63,false,false,
        (a,i)->RANGE,(a,i,r)->Combat.currentHostile(a),
        (a,t,i)->t==Combat.currentHostile(a)&&candidate(a,i),t->null,true);
    private record Access(Field user,Field level,Field instance,Field mode,Field kind,
                          Method wards,Method broken,Method transformed,Method cancel) {}
    private static final class Stack {
        static final Access ABI=resolve();
        private static Access resolve(){
            try{
                if(!OfflinePackProjectileProfile.matches()||!StockCastOwnership.pinnedPair()
                    ||!NightmareDiscovery.hasDigest("tensuraxzs",SHA))return null;
                var f=Class.forName(PKG+"server.ServerFx",false,XzsSovereignRays.class.getClassLoader());
                var a=Class.forName(PKG+"architect.ArchitectServer",false,XzsSovereignRays.class.getClassLoader());
                var d=Class.forName(PKG+"server.DragonForms",false,XzsSovereignRays.class.getClassLoader());
                var r=Class.forName(FX,false,XzsSovereignRays.class.getClassLoader());
                return new Access(field(f,"user"),field(f,"level"),field(f,"instance"),field(f,"mode"),field(f,"kind"),
                    method(a,"wardsIn",Level.class),method(a,"brokenNow",Level.class),method(d,"isTransformed",LivingEntity.class),
                    method(r,"onCancel"));
            }catch(ReflectiveOperationException|java.io.IOException|java.security.GeneralSecurityException|RuntimeException|LinkageError unavailable){return null;}
        }
        private static Field field(Class<?> c,String name)throws ReflectiveOperationException{
            var f=c.getDeclaredField(name);if(!f.trySetAccessible())throw new IllegalAccessException(name);return f;
        }
        private static Method method(Class<?> c,String name,Class<?>... types)throws ReflectiveOperationException{
            var m=c.getDeclaredMethod(name,types);if(!m.trySetAccessible())throw new IllegalAccessException(name);return m;
        }
    }
    private static final class Begin{
        final Mob actor,foe;final ManasSkillInstance skill;final double quote;final int key;
        boolean entered,charged,paid,revoked;
        Object fx;
        Begin(Mob a,Mob t,ManasSkillInstance i,double q,int key){actor=a;foe=t;skill=i;quote=q;this.key=key;}
    }
    private static final class Lease{
        final WeakReference<Mob> actor,foe;final WeakReference<ManasSkillInstance> skill;
        final WeakReference<Object> fx;final ServerLevel world;final long born;
        boolean committed,released,revoked;
        Lease(Begin b,Object fx){
            actor=new WeakReference<>(b.actor);foe=new WeakReference<>(b.foe);skill=new WeakReference<>(b.skill);
            this.fx=new WeakReference<>(fx);world=(ServerLevel)b.actor.level();born=world.getGameTime();
        }
    }
    private static final class Decline extends RuntimeException{Decline(){super(null,null,false,false);}}
    private static final ThreadLocal<Begin> START=new ThreadLocal<>();
    private static final ThreadLocal<Lease> TICK=new ThreadLocal<>();
    private static final Map<Object,Lease> FX_LEASES=new WeakHashMap<>();
    private static final Map<Mob,WeakReference<Lease>> BY_ACTOR=new WeakHashMap<>();
    private static final Map<Mob,Long> LAST=new WeakHashMap<>();
    static boolean matches(ManasSkillInstance i){
        return Settings.enabled&&Settings.verifiedDefaults&&Settings.xzsSovereignRays&&!Settings.legacyNativeAdapters
            &&i!=null&&ID.equals(i.getSkillId())&&i.getModes()==8&&i.getSkill() instanceof ScopedSkill
            &&i.getSkill() instanceof TensuraSkill s&&s.getClass().getName().equals(PKG+"skill.FlameSovereignSkill")
            &&"sovereign_rays".equals(s.getModeId(i,0))&&Stack.ABI!=null;
    }
    static boolean clearWardState(ServerLevel w,LivingEntity a){
        var abi=Stack.ABI;
        if(abi==null)return false;
        try{return abi.wards.invoke(null,w) instanceof List<?> active&&active.isEmpty()
            &&abi.broken.invoke(null,w) instanceof List<?> broken&&broken.isEmpty()
            &&Boolean.FALSE.equals(abi.transformed.invoke(null,a));}
        catch(ReflectiveOperationException|RuntimeException|LinkageError unavailable){return false;}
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
            ||i.isToggled()||!i.canInteractSkill(a)||AddonPressLanes.opponent(a,i)!=t||!clearWardState(w,a))return false;
        var store=SkillAPI.getSkillsFrom(a);
        return store!=null&&store.getSkill(ID).orElse(null)==i;
    }
    private static double quote(Mob a,ManasSkillInstance i){
        if(!(i.getSkill() instanceof TensuraSkill s)||s.getAuraCost(a,i,0)!=0)return Double.NaN;
        double mp=s.getMagiculeCost(a,i,0);
        return Double.isFinite(mp)&&mp>=16_799.999&&mp<=24_000?mp:Double.NaN;
    }
    private static Lease pending(Mob a){var v=BY_ACTOR.get(a);return v==null?null:v.get();}
    private static boolean reserve(Mob a,double cost){
        var x=TensuraStorages.getExistenceFrom(a);
        if(x==null||!a.getAttributes().hasAttribute(TensuraAttributes.MAX_MAGICULE))return false;
        double cap=a.getAttributeValue(TensuraAttributes.MAX_MAGICULE);
        return Double.isFinite(cost)&&Double.isFinite(cap)&&cap>0&&Double.isFinite(x.getMagicule())&&Double.isFinite(x.getAura())
            &&x.getMagicule()>=cost+Math.max(1D,cap*.10);
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        return a.getTarget() instanceof Mob t&&live(a,t,i)&&pending(a)==null&&a.level().getGameTime()>=LAST.getOrDefault(a,0L)
            &&!i.onCoolDown(0)&&i.canActivateSkill(a,0)&&reserve(a,quote(a,i));
    }
    static boolean press(Mob a,LivingEntity target,ManasSkillInstance i,int key,BooleanSupplier original){
        if(START.get()!=null||target!=a.getTarget()||!(target instanceof Mob t)||!candidate(a,i))return false;
        var b=new Begin(a,t,i,quote(a,i),key);
        if(!stillAuthorized(b))return false;
        START.set(b);
        boolean ok=false;
        try{
            ok=original.getAsBoolean()&&b.entered&&b.paid&&b.fx!=null;
            var lease=b.fx==null?null:FX_LEASES.get(b.fx);
            if(lease==null||!stillAuthorized(b))ok=false;
            if(ok)lease.committed=true;
            return ok;
        }catch(Decline denied){return false;}
        finally{if(!ok&&b.fx!=null)revoke(FX_LEASES.get(b.fx));START.remove();}
    }
    private static boolean stillAuthorized(Begin b){
        var slots=TensuraStorages.getAbilityFrom(b.actor);
        return !b.revoked&&slots!=null&&slots.isAbilityInActivePreset(b.key,b.skill.getSkill(),0)
            &&Combat.authorizesDirectPress(b.actor,b.foe,b.skill,0)&&live(b.actor,b.foe,b.skill);
    }
    public static boolean enter(ManasSkillInstance i,LivingEntity a,int key,int mode){
        var b=START.get();
        if(b==null||b.actor!=a)return !(mode==0&&a instanceof Mob mob&&pending(mob)!=null);
        if(b.entered||b.skill!=i||b.key!=key||mode!=0||!stillAuthorized(b))return false;
        b.entered=true;return true;
    }
    public static boolean hold(LivingEntity a,int mode){return !(mode==0&&a instanceof Mob mob&&pending(mob)!=null);}
    public static boolean payment(LivingEntity a,double amount,BooleanSupplier original){
        var b=START.get();
        if(b==null||b.actor!=a)return original.getAsBoolean();
        if(!b.entered||b.charged||amount!=b.quote||!stillAuthorized(b)||!reserve(b.actor,amount))return false;
        b.charged=true;LAST.put(b.actor,a.level().getGameTime()+BACKOFF);
        var x=TensuraStorages.getExistenceFrom(a);double mp=x.getMagicule(),ap=x.getAura();
        if(!original.getAsBoolean())return false;
        b.paid=Math.abs(mp-x.getMagicule()-b.quote)<1.e-5&&x.getAura()==ap;
        return b.paid;
    }
    private static boolean exact(Object o,LivingEntity a,ManasSkillInstance i,Level w){
        var abi=Stack.ABI;
        if(abi==null||!(o instanceof ScopedFx)||!o.getClass().getName().equals(FX))return false;
        try{return abi.user.get(o)==a&&abi.level.get(o)==w&&abi.instance.get(o)==i
            &&abi.mode.getInt(o)==0&&abi.kind.getByte(o)==27;}
        catch(ReflectiveOperationException|RuntimeException|LinkageError unavailable){return false;}
    }
    public static boolean enqueue(Object o,BooleanSupplier original){
        var b=START.get();
        if(b==null)return original.getAsBoolean();
        try{if(Stack.ABI.user.get(o)!=b.actor)return original.getAsBoolean();}
        catch(ReflectiveOperationException|RuntimeException denied){throw new Decline();}
        if(!b.entered||!b.paid||b.fx!=null||!exact(o,b.actor,b.skill,b.actor.level())||!stillAuthorized(b))throw new Decline();
        b.fx=o;
        var l=new Lease(b,o);FX_LEASES.put(o,l);BY_ACTOR.put(b.actor,new WeakReference<>(l));
        if(!original.getAsBoolean()){revoke(l);throw new Decline();}
        return true;
    }
    private static boolean valid(Lease l){
        if(l==null||!l.committed||l.revoked)return false;
        var a=l.actor.get();var t=l.foe.get();var i=l.skill.get();var body=l.fx.get();
        long age=l.world.getGameTime()-l.born;
        return a!=null&&age>=0&&age<TTL&&pending(a)==l&&exact(body,a,i,l.world)&&live(a,t,i);
    }
    private static void revoke(Lease l){
        if(l==null)return;l.revoked=true;
        var a=l.actor.get();if(a!=null&&pending(a)==l)BY_ACTOR.remove(a);
    }
    private static void cancel(Object o,Lease l){
        revoke(l);try{Stack.ABI.cancel.invoke(o);}catch(ReflectiveOperationException|RuntimeException|LinkageError unavailable){}
    }
    public static boolean tick(Object o,BooleanSupplier original){
        var l=FX_LEASES.get(o);if(l==null)return original.getAsBoolean();
        if(TICK.get()!=null||!valid(l)){cancel(o,l);return true;}
        var a=l.actor.get();var t=l.foe.get();if(a==null||t==null){cancel(o,l);return true;}
        float x=a.getXRot(),y=a.getYRot(),head=a.getYHeadRot();
        TICK.set(l);
        try{
            if(!l.released){a.lookAt(Anchor.EYES,t.getBoundingBox().getCenter());a.setYHeadRot(a.getYRot());}
            boolean done=original.getAsBoolean();if(done)revoke(l);
            return done;
        }catch(Decline denied){cancel(o,l);return true;}
        finally{a.setXRot(x);a.setYRot(y);a.setYHeadRot(head);TICK.remove();}
    }
    public static void release(Object o,Runnable original){
        var l=FX_LEASES.get(o);if(l==null){original.run();return;}
        if(TICK.get()!=l||l.released||!valid(l))return;
        original.run();l.released=true;
    }
    public static BlockHitResult clip(Object o,ServerLevel w,ClipContext trace,Supplier<BlockHitResult> original){
        var l=FX_LEASES.get(o);if(l==null)return original.get();
        if(TICK.get()!=l||w!=l.world||!valid(l))throw new Decline();
        var from=trace.getFrom();var to=trace.getTo();
        if(!Double.isFinite(from.x)||!Double.isFinite(from.z)||!Double.isFinite(to.x)||!Double.isFinite(to.z)
            ||from.distanceToSqr(to)>128D*128D)throw new Decline();
        int x0=BlockPos.containing(Math.min(from.x,to.x)-2,0,0).getX()>>4;
        int x1=BlockPos.containing(Math.max(from.x,to.x)+2,0,0).getX()>>4;
        int z0=BlockPos.containing(0,0,Math.min(from.z,to.z)-2).getZ()>>4;
        int z1=BlockPos.containing(0,0,Math.max(from.z,to.z)+2).getZ()>>4;
        int y=w.getMinBuildHeight();
        for(int x=x0;x<=x1;x++)for(int z=z0;z<=z1;z++)
            if(!w.hasChunkAt(new BlockPos(x<<4,y,z<<4)))throw new Decline();
        return original.get();
    }
    public static List<LivingEntity> select(Object o,List<LivingEntity> offered){
        var l=FX_LEASES.get(o);if(l==null)return offered;
        var t=l.foe.get();
        if(TICK.get()!=l||t==null||!valid(l))return List.of();
        return offered.stream().anyMatch(e->e==t)?List.of(t):List.of();
    }
    public static boolean allowed(Object o,Entity t){
        var l=FX_LEASES.get(o);return l==null||TICK.get()==l&&l.released&&t==l.foe.get()&&valid(l);
    }
    public static boolean damage(Object o,LivingEntity t,DamageSource source,float amount){
        var l=FX_LEASES.get(o);
        return l==null||source.getEntity()==l.actor.get()&&Float.isFinite(amount)&&amount>=0&&amount<=30&&allowed(o,t);
    }
    public static boolean wardWrite(Object o){return !FX_LEASES.containsKey(o);}
    private static boolean retarget(Mob a,Mob t,net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent e){
        return e.getEntity()==a&&e.getNewAboutToBeSetTarget()!=t||e.getEntity()==t&&e.getNewAboutToBeSetTarget()!=a;
    }
    static void target(net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent e){
        if(e.isCanceled())return;
        var b=START.get();if(b!=null&&retarget(b.actor,b.foe,e))b.revoked=true;
        for(var l:FX_LEASES.values())if(retarget(l.actor.get(),l.foe.get(),e))l.revoked=true;
    }
    static void leave(net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent e){
        var t=e.getEntity();var b=START.get();
        if(b!=null&&(t==b.actor||t==b.foe))b.revoked=true;
        for(var l:FX_LEASES.values())if(t==l.actor.get()||t==l.foe.get())l.revoked=true;
    }
    private XzsSovereignRays(){}
}
