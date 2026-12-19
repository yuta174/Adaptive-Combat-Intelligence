package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.ability.TensuraSkill;
import io.github.manasmods.tensura.damage.*;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.EnergyHelper;
import io.github.manasmods.tensura.world.TensuraGameRules;
import java.lang.ref.WeakReference;
import java.lang.reflect.*;
import java.util.*;
import java.util.function.*;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;

/** Exact paid native forward records. No substitute hit, scheduling loop or terrain edit. */
public enum ScopedGraceZones implements AciApi.Adapter {
    CRESCENT("grace_tornado","GraceTornadoSkill","tornado","Crescent",0,0,50000,48,24,650),
    HELIOS("grace_sunshine","GraceSunshineSkill","sunshine","FistTorrent",1,15,60000,24,20,2800);
    public static final String PREFIX=ScopedGracePulses.ROOT;
    public static final String TOR=PREFIX+"GraceTornadoSkill",SUN=PREFIX+"GraceSunshineSkill",ZONES=PREFIX+"GraceZones";
    private final ResourceLocation id;
    private final String skill,group,body;
    private final int mode,ticks,mp,reach,maxAge,cap;
    ScopedGraceZones(String id,String skill,String group,String body,int mode,int ticks,int mp,int reach,int maxAge,int cap){
        this.id=ResourceLocation.parse("trnightmare:"+id);this.skill=PREFIX+skill;this.group=group;this.body=ZONES+"$"+body;
        this.mode=mode;this.ticks=ticks;this.mp=mp;this.reach=reach;this.maxAge=maxAge;this.cap=cap;
    }
    public interface Input {}
    public interface Mark { Object aci$graceTag(); void aci$graceTag(Object f); }
    private record Provider(Method get,Field config,Field[] exact,Field active,Field pending,Field owner,Field layer,Field learned,Field mode,Field start,Field end,Field center){}
    private static Field field(Class<?> c,String n)throws ReflectiveOperationException{
        var f=c.getDeclaredField(n);if(!f.trySetAccessible())throw new IllegalAccessException(n);return f;
    }
    private static final ClassValue<Optional<Provider>> NATIVE=new ClassValue<>(){
        protected Optional<Provider> computeValue(Class<?> k){
            ScopedGraceZones r=null;for(var x:values())if(k.getName().equals(x.skill))r=x;
            if(r==null)return Optional.empty();
            try {
                var cfg=Class.forName("com.github.hvnbael.trnightmare.config.ability.skill.GraceConfig",false,k.getClassLoader());
                var cf=cfg.getField(r.group);
                String[] n=r==CRESCENT?new String[]{"kamakazeCost","kamakazeCooldown","kamakazeRange","kamakazeSpeed","kamakazeHeight","kamakazeWidth","kamakazeDamage"}:
                    new String[]{"heliosCost","heliosCooldown","heliosChargeTicks","heliosRange","heliosWidth","heliosSpeed","heliosDamage","heliosPush","nightPower","noonPower","unholyMultiplier"};
                var f=new Field[n.length];for(int j=0;j<n.length;j++)f[j]=cf.getType().getField(n[j]);
                var zones=Class.forName(ZONES,false,k.getClassLoader());var z=Class.forName(ZONES+"$Zone",false,k.getClassLoader());
                return Optional.of(new Provider(cfg.getMethod("get"),cf,f,field(zones,"ZONES"),field(zones,"PENDING"),
                    field(z,"owner"),field(z,"level"),field(z,"instance"),field(z,"mode"),field(z,"start"),field(z,"end"),field(z,"center")));
            }catch(ReflectiveOperationException|RuntimeException|LinkageError bad){return Optional.empty();}
        }
    };
    private Provider provider(ManasSkillInstance i){return NATIVE.get(i.getSkill().getClass()).orElse(null);}
    private boolean config(ManasSkillInstance i){
        try{
            var p=provider(i);if(p==null)return false;
            var c=p.config.get(p.get.invoke(null));if(c==null)return false;
            double[] e=this==CRESCENT?new double[]{50000,8,48,2.5,14,1.5,650}:new double[]{60000,8,15,24,2.5,2,700,2,.5,2,2};
            for(int j=0;j<e.length;j++)if(!(p.exact[j].get(c) instanceof Number n)||n.doubleValue()!=e[j])return false;
            return true;
        }catch(ReflectiveOperationException|RuntimeException|LinkageError bad){return false;}
    }
    private boolean available(Mob a,ManasSkillInstance i,Object only){
        try{
            var p=provider(i);if(p==null)return false;
            for(var f:new Field[]{p.active,p.pending}){
                if(!(f.get(null) instanceof List<?> l))return false;
                for(var z:l)if(z!=only&&p.owner.get(z)==a)return false;
            }
            return true;
        }catch(ReflectiveOperationException|RuntimeException|LinkageError bad){return false;}
    }
    static ScopedGraceZones adapter(ManasSkillInstance i){
        if(!Settings.enabled||!Settings.verifiedDefaults||Settings.legacyNativeAdapters||!Settings.scopedGraceZones
            ||!OfflinePackProjectileProfile.matches()||!VerifiedLanes.pinnedCore()||!StockCastOwnership.pinnedPair()
            ||i==null||i.getModes()!=4||!(i.getSkill() instanceof Input))return null;
        for(var r:values())if(r.id.equals(i.getSkillId())&&r.skill.equals(i.getSkill().getClass().getName())&&r.config(i))return r;
        return null;
    }
    static boolean candidate(Mob a,ManasSkillInstance i){var r=adapter(i);return r!=null&&r.eligible(a,a.getTarget(),i);}
    public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    public double priority(){return 65;}
    public boolean pressed(){return this==CRESCENT;}
    public int mode(){return mode;}
    public int castTicks(Mob a,ManasSkillInstance i){return ticks;}
    public double range(Mob a,ManasSkillInstance i){return this==CRESCENT?26:20;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public double estimatedMagiculeCost(Mob a,LivingEntity t,ManasSkillInstance i,double n){return mp;}
    private static boolean loaded(ServerLevel w,AABB b){
        return w.getWorldBorder().isWithinBounds(b)&&w.hasChunksAt(BlockPos.containing(b.minX,b.minY,b.minZ),BlockPos.containing(b.maxX,b.maxY,b.maxZ));
    }
    private boolean pair(Mob a,LivingEntity t,ManasSkillInstance i){
        if(adapter(i)!=this||a.getClass()!=GoblinEntity.class||t==null||t.getClass()!=Zombie.class||a.getTarget()!=t||((Mob)t).getTarget()!=a
            ||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()||t.level()!=w||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t
            ||!a.isAlive()||!t.isAlive()||t.isInvulnerable()||a.isBaby()||t.isBaby()||a.isNoAi()||((Mob)t).isNoAi()
            ||a.isPassenger()||a.isVehicle()||t.isPassenger()||t.isVehicle()||StockCastOwnership.blocksAci(a)
            ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)||!NativeOwnership.singleOwnerLane(a,t,null)
            ||SerpentLance.summoned(a)||SerpentLance.summoned((Mob)t)||!Combat.eligibleBaseDelayedAttack(a,t)||!a.hasLineOfSight(t)
            ||w.getNearestPlayer(a,72)!=null||w.getNearestPlayer(t,72)!=null||this==CRESCENT&&TensuraGameRules.canSkillGrief(w)
            ||!Double.isFinite(i.getMastery())||i.getMastery()<0||i.isMastered(a)||i.isTemporarySkill()||i.isSubInstance()||i.shouldRemove()
            ||!i.canInteractSkill(a)||!(i.getSkill() instanceof TensuraSkill sk)||sk.getMagiculeCost(a,i,mode)!=0||sk.getAuraCost(a,i,mode)!=0)return false;
        var bag=SkillAPI.getSkillsFrom(a);return bag!=null&&bag.getSkill(id).orElse(null)==i;
    }
    private static final WeakHashMap<Mob,WeakReference<Frame>> PENDING=new WeakHashMap<>();
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){
        if(!pair(a,t,i)||a.distanceToSqr(t)<9||a.distanceToSqr(t)>range(a,i)*range(a,i)||i.onCoolDown(mode)||!i.canActivateSkill(a,mode)||!available(a,i,null))return false;
        var previous=PENDING.get(a);if(previous!=null&&previous.get()!=null&&!previous.get().revoked&&previous.get().armed&&a.level().getGameTime()<=previous.get().born+maxAge+1)return false;
        var e=TensuraStorages.getExistenceFrom(a);double max=EnergyHelper.getMaxMagicule(a);
        return e!=null&&Double.isFinite(e.getMagicule())&&Double.isFinite(e.getAura())&&Double.isFinite(max)&&max>0&&e.getMagicule()>=mp+Math.max(1D,max*.10);
    }
    private Vec3 center(Mob a,Vec3 d){
        return this==CRESCENT?a.position().add(0,a.getBbHeight()*.5D,0).add(d.scale(1D)):a.getEyePosition().add(0,-.4,0).add(d.scale(.8));
    }
    // Width declaration also covers the native query before its later exact prism tests.
    private AABB footprint(Vec3 p,Vec3 d){return new AABB(p,p.add(d.scale(reach))).inflate(this==CRESCENT?17:5);}
    boolean aim(Mob a,LivingEntity t,ManasSkillInstance i){
        if(!eligible(a,t,i))return false;
        a.lookAt(Anchor.EYES,t.getBoundingBox().getCenter());a.setYHeadRot(a.getYRot());
        Vec3 d=a.getLookAngle().normalize();
        return Double.isFinite(d.x)&&Double.isFinite(d.y)&&Double.isFinite(d.z)&&d.lengthSqr()>.99
            &&loaded((ServerLevel)a.level(),footprint(center(a,d),d));
    }
    private static final class Frame{
        final ScopedGraceZones r;final Mob a;final LivingEntity t;final ManasSkillInstance i;final int slot;
        final ServerLevel w;final long born;final Vec3 dir;
        Object body;Vec3 origin;boolean entered,attempted,paid,inserted,armed,revoked,struck,ignited,pushed;
        Frame(ScopedGraceZones r,Mob a,LivingEntity t,ManasSkillInstance i,int slot){
            this.r=r;this.a=a;this.t=t;this.i=i;this.slot=slot;w=(ServerLevel)a.level();born=w.getGameTime();dir=a.getLookAngle().normalize();
        }
        boolean slot(){var s=TensuraStorages.getAbilityFrom(a);return s!=null&&s.isAbilityInActivePreset(slot,i.getSkill(),r.mode);}
        boolean live(){return !revoked&&r.pair(a,t,i)&&a.level()==w&&r.available(a,i,body);}
    }
    private static final ThreadLocal<Frame> INPUT=new ThreadLocal<>(),IMPACT=new ThreadLocal<>();
    static boolean cast(ScopedGraceZones r,Mob a,LivingEntity t,ManasSkillInstance i,int slot,BooleanSupplier nativeInput){
        if(INPUT.get()!=null||IMPACT.get()!=null||!r.aim(a,t,i))return false;
        var f=new Frame(r,a,t,i,slot);if(!f.live()||!f.slot())return false;
        INPUT.set(f);
        try{
            boolean ok=nativeInput.getAsBoolean()&&f.paid&&f.inserted&&f.body!=null&&f.live()&&i.getCoolDown(r.mode)==8;
            if(ok){f.armed=true;PENDING.put(a,new WeakReference<>(f));}return ok;
        }finally{if(!f.armed)f.revoked=true;INPUT.remove();}
    }
    public static boolean enter(ScopedGraceZones route,ManasSkillInstance i,LivingEntity a,int slot,int mode,int held) {
        var f=INPUT.get();if(f==null||f.a!=a)return true;
        if(f.r!=route||f.entered||i!=f.i||slot!=f.slot||held!=f.r.ticks||mode!=f.r.mode||!f.slot()||!f.live())return false;
        return f.entered=true;
    }
    public static boolean debit(LivingEntity a,double aura,double mp,BooleanSupplier outOfEnergy){
        var f=INPUT.get();if(f==null||f.a!=a)return outOfEnergy.getAsBoolean();
        if(!f.entered||f.attempted||aura!=0||mp!=f.r.mp||!f.slot()||!f.live()||!f.r.eligible(f.a,f.t,f.i))return true;
        f.attempted=true;var e=TensuraStorages.getExistenceFrom(a);double before=e.getMagicule(),ap=e.getAura();
        if(outOfEnergy.getAsBoolean())return true;
        f.paid=TensuraStorages.getExistenceFrom(a)==e&&Math.abs(before-e.getMagicule()-mp)<1e-6&&e.getAura()==ap;return !f.paid;
    }
    public static boolean enqueue(Object body,BooleanSupplier stock){
        var f=INPUT.get();if(f==null)return stock.getAsBoolean();
        try{
            var p=f.r.provider(f.i);if(p==null)return false;
            if(p.owner.get(body)!=f.a)return stock.getAsBoolean();
            if(!f.paid||f.body!=null||!(body instanceof Mark m)||m.aci$graceTag()!=null||!body.getClass().getName().equals(f.r.body)
                ||!f.live()||!f.slot()||p.layer.get(body)!=f.w||p.learned.get(body)!=f.i||p.mode.getInt(body)!=f.r.mode
                ||p.start.getLong(body)!=f.born||p.end.getLong(body)-f.born<1||p.end.getLong(body)-f.born>f.r.maxAge
                ||!(p.center.get(body) instanceof Vec3 q)||q.distanceToSqr(f.r.center(f.a,f.dir))>1e-8
                ||!loaded(f.w,f.r.footprint(q,f.dir)))return false;
            f.body=body;f.origin=q;m.aci$graceTag(f);return f.inserted=stock.getAsBoolean();
        }catch(ReflectiveOperationException|RuntimeException|LinkageError bad){return false;}
    }
    public static boolean tick(Object body,long now,BooleanSupplier stock) {
        if(!(body instanceof Mark m)||m.aci$graceTag()==null)return stock.getAsBoolean();
        if(!(m.aci$graceTag() instanceof Frame f)||!f.armed||f.body!=body||!f.live()||now-f.born<0||now-f.born>f.r.maxAge
            ||IMPACT.get()!=null||!loaded(f.w,f.r.footprint(f.origin,f.dir)))return false;
        IMPACT.set(f);try{return stock.getAsBoolean();}finally{IMPACT.remove();}
    }
    public static <T extends Entity> List<T> targets(Object body,ServerLevel w,Class<T> e,AABB box,
         Predicate<? super T> p,Function<Predicate<? super T>,List<T>> stock){
        var f=IMPACT.get();if(f==null||f.body!=body)return stock.apply(p);
        if(!f.live()||w!=f.w||!loaded(w,box)||!e.equals(LivingEntity.class))return List.of();
        return stock.apply(t->t==f.t&&p.test(t));
    }
    public static boolean strike(LivingEntity t,DamageSource source,double amount){
        var f=IMPACT.get();if(f==null||source.getEntity()!=f.a)return true;
        if(f.struck||t!=f.t||!f.live()||!Double.isFinite(amount)||amount<=0||amount>f.r.cap
           ||!(source instanceof TensuraDamageSource ds)||ds.tensura$getAbilityInstance()!=f.i||ds.tensura$getAbilityMode()!=f.r.mode
           ||!source.is(f.r==CRESCENT?TensuraDamageTypes.WIND_ELEMENTAL:TensuraDamageTypes.FIRE_ELEMENTAL))return false;
        return f.struck=true;
    }
    public static boolean ignite(Object b,LivingEntity t,float seconds){
        var f=IMPACT.get();if(f==null||f.body!=b)return true;
        if(f.r!=HELIOS||!f.struck||f.ignited||f.t!=t||seconds!=6F||!f.live())return false;
        return f.ignited=true;
    }
    public static boolean push(Object b,LivingEntity t,Vec3 d){
        var f=IMPACT.get();if(f==null||f.body!=b)return true;
        if(f.r!=HELIOS||!f.struck||f.pushed||t!=f.t||!f.live()||!Double.isFinite(d.lengthSqr())||d.lengthSqr()>16)return false;
        return f.pushed=true;
    }
    public static boolean mark(Object b,LivingEntity t){
        var f=IMPACT.get();return f==null||f.body!=b||f.r==HELIOS&&f.t==t&&f.pushed&&f.live();
    }
    public static boolean terrain(Object b){var f=IMPACT.get();return f==null||f.body!=b;}
    public static void target(LivingChangeTargetEvent e){
        if(e.isCanceled()||!(e.getEntity() instanceof Mob a))return;
        Frame f=INPUT.get();revoke(f,e);
        f=IMPACT.get();revoke(f,e);
        var own=PENDING.get(a);
        if(own!=null)revoke(own.get(),e);
        if(a.getTarget() instanceof Mob previous){
            var rival=PENDING.get(previous);if(rival!=null)revoke(rival.get(),e);
        }
    }
    private static void revoke(Frame f,LivingChangeTargetEvent e){
        if(f!=null&&((e.getEntity()==f.a&&e.getNewAboutToBeSetTarget()!=f.t)||(e.getEntity()==f.t&&e.getNewAboutToBeSetTarget()!=f.a)))f.revoked=true;
    }
}
