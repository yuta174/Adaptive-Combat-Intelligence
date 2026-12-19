package dev.tensura.aci;

import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.magic.Magic;
import io.github.manasmods.tensura.config.ability.magic.AspectualMagicConfig;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.damage.TensuraDamageTypes;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.entity.projectile.magic.IceLanceProjectile;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.world.TensuraGameRules;
import java.util.*;
import java.util.function.BooleanSupplier;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Native held-and-released lance bodies. No damage before the real native payment. */
public enum ScopedChargeLances implements AciApi.Adapter {
    BREAKER("ice_breaker","io.github.manasmods.tensura.ability.magic.aspectual.ice.IceBreakerMagic",1,100,1,70_000,100F,20F),
    RAIN("icicle_rain","io.github.manasmods.tensura.ability.magic.aspectual.ice.IcicleRainMagic",2,120,31,15_000,60F,40F);
    public static final String ICE="io.github.manasmods.tensura.ability.magic.aspectual.ice.IceBreakerMagic",
        ICICLES="io.github.manasmods.tensura.ability.magic.aspectual.ice.IcicleRainMagic";
    public interface SkillHook {}
    public interface BodyHook {}
    private final ResourceLocation id;
    private final String type;
    private final int modes,ticks,count;
    private final double cost;
    private final float raw,aim;
    ScopedChargeLances(String id,String type,int modes,int ticks,int count,double cost,float raw,float aim){
        this.id=ResourceLocation.fromNamespaceAndPath("tensura",id);this.type=type;
        this.modes=modes;this.ticks=ticks;this.count=count;this.cost=cost;this.raw=raw;this.aim=aim;
    }
    private static final ThreadLocal<Run> IN=new ThreadLocal<>();
    private static final ThreadLocal<IceLanceProjectile> HIT=new ThreadLocal<>();
    private static final Map<Mob,Run> ACTIVE=new IdentityHashMap<>();
    private static final Map<IceLanceProjectile,Run> BODIES=new IdentityHashMap<>();
    private static final Set<Entity> RETIRED=Collections.synchronizedSet(Collections.newSetFromMap(new WeakHashMap<>()));
    private static final Map<Mob,Long> NEXT=new WeakHashMap<>();
    private static final class Denied extends RuntimeException {Denied(){super(null,null,false,false);}}
    private static final class Run{
        final ScopedChargeLances r;final Mob a,t;final ManasSkillInstance i;final ServerLevel w;final int key;
        final long started;final List<IceLanceProjectile> body=new ArrayList<>();
        int heldTick=-1;long launched;boolean pressed,held,releasing,entered,attempted,paid,armed,revoked;
        Run(ScopedChargeLances r,Mob a,Mob t,ManasSkillInstance i,int key){
            this.r=r;this.a=a;this.t=t;this.i=i;this.key=key;w=(ServerLevel)a.level();started=w.getGameTime();
        }
        String tag(int n){return r==BREAKER?"LanceID":"LanceID_"+n;}
        boolean slot(){
            var s=TensuraStorages.getAbilityFrom(a);
            return s!=null&&s.isAbilityInActivePreset(key,i.getSkill(),0);
        }
        boolean anchored(boolean launching){
            if(revoked||!r.live(a,t,i,launching)||ACTIVE.get(a)!=this)return false;
            return !launching||slot();
        }
        boolean exactBody(IceLanceProjectile p){
            var source=p.getSkill();
            return p.getClass()==IceLanceProjectile.class&&p instanceof BodyHook&&p.level()==w&&p.getOwner()==a
                &&source!=null&&source.getSkill()==i.getSkill()&&r.id.equals(source.getSkillId())&&p.getMode()==0
                &&p.getMpCost()==r.cost&&p.getApCost()==0&&p.getLookDistance()==r.aim&&p.getSpeed()==1.75F
                &&p.getMagicCircle()==null&&p.getBurnTicks()==0&&p.getMobEffect()==null&&p.getEffectRange()==0F
                &&p.getDamage()==0F&&box(w,p.getBoundingBox().inflate(3D));
        }
        boolean ownedPrepared(){
            var n=i.getTag();if(body.size()!=r.count||n==null)return false;
            for(int j=0;j<body.size();j++){
                var p=body.get(j);
                if(n.getInt(tag(j))!=p.getId()||w.getEntity(p.getUUID())!=p||BODIES.get(p)!=this
                    ||p.isRemoved()||!p.noPhysics||p.getDelayTick()<=0||p.getSecondaryDamage()!=0F||!exactBody(p))return false;
            }
            return true;
        }
    }
    static ScopedChargeLances adapter(ManasSkillInstance i){
        if(!Settings.enabled||!Settings.verifiedDefaults||Settings.legacyNativeAdapters||!Settings.scopedChargeLances
            ||i==null||!(i.getSkill() instanceof SkillHook)||!OfflinePackProjectileProfile.matches()
            ||!VerifiedLanes.pinnedCore()||!StockCastOwnership.pinnedPair())return null;
        for(var r:values())if(r.id.equals(i.getSkillId())&&r.type.equals(i.getSkill().getClass().getName())&&r.modes==i.getModes())return r;
        return null;
    }
    private static boolean box(ServerLevel w,AABB b){
        return Double.isFinite(b.minX)&&Double.isFinite(b.minY)&&Double.isFinite(b.minZ)
            &&Double.isFinite(b.maxX)&&Double.isFinite(b.maxY)&&Double.isFinite(b.maxZ)&&w.getWorldBorder().isWithinBounds(b)
            &&w.hasChunksAt(BlockPos.containing(b.minX,b.minY,b.minZ),BlockPos.containing(b.maxX,b.maxY,b.maxZ));
    }
    private static boolean cold(LivingEntity t){
        return t.hasEffect(TensuraMobEffects.getReference(TensuraMobEffects.CHILL))
            ||t.hasEffect(TensuraMobEffects.getReference(TensuraMobEffects.FROST));
    }
    private boolean config(Mob a,ManasSkillInstance i){
        if(!(i.getSkill() instanceof Magic m)||m.isCastingBlocked(i,a)||m.getCastingTime(i,a)!=ticks
            ||m.getDefaultCastTime()!=ticks||m.getMagiculeCost(a,i,0)!=cost||m.getAuraCost(a,i,0)!=0D)return false;
        var c=ConfigRegistry.getConfig(AspectualMagicConfig.class);
        if(this==BREAKER){
            var x=c.IceBreaker;
            return x!=null&&x.castTime==ticks&&x.magiculeCost==cost&&x.magicDamage==raw&&x.frostDamage==100F
                &&x.chillDamage==25F&&x.impactRadius==4F&&x.cooldown==3;
        }
        var x=c.IcicleRain;
        return x!=null&&x.castTime==ticks&&x.magiculeCost==cost&&x.magicDamage==raw&&x.lanceNumber==count-1
            &&x.radius==15F&&x.cooldown==3;
    }
    private boolean live(Mob a,Mob t,ManasSkillInstance i,boolean casting){
        if(a.getClass()!=GoblinEntity.class||t==null||t.getClass()!=Zombie.class||adapter(i)!=this
            ||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()||t.level()!=w
            ||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t||!a.isAlive()||!t.isAlive()||a.isBaby()||t.isBaby()
            ||a.isNoAi()||t.isNoAi()||!t.isPickable()||t.isInvulnerable()||a.isPassenger()||a.isVehicle()||t.isVehicle()||t.isPassenger()
            ||a.isSleeping()||a.isUsingItem()||a.isShiftKeyDown()||a.isInLiquid()||t.isInLiquid()
            ||a.getTarget()!=t||t.getTarget()!=a||a.distanceToSqr(t)<16D||a.distanceToSqr(t)>144D||!a.hasLineOfSight(t)
            ||w.getNearestPlayer(a,64)!=null||w.getNearestPlayer(t,64)!=null||TensuraGameRules.canSkillGrief(w)
            ||!Combat.eligibleBaseDelayedAttack(a,t)||!Combat.ordinaryMovementMob(a)||StockCastOwnership.blocksAci(a)||StockCastOwnership.blocksAci(t)
            ||NativeOrigins.changing(a)||NativeOrigins.changing(t)||SerpentLance.summoned(a)||SerpentLance.summoned(t)
            ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)||!NativeOwnership.singleOwnerLane(a,t,null)
            ||this==BREAKER&&cold(t)||i.shouldRemove()||i.isTemporarySkill()||i.isSubInstance()||i.isToggled()
            ||!Double.isFinite(i.getMastery())||i.getMastery()<0D||i.isMastered(a)||i.getMastery()+8>=i.getMaxMastery()
            ||!i.canInteractSkill(a)||casting&&!config(a,i))return false;
        var b=SkillAPI.getSkillsFrom(a);
        return b!=null&&b.getSkill(id).orElse(null)==i&&box(w,new AABB(a.getEyePosition(),t.getEyePosition()).inflate(13D));
    }
    private boolean reserve(Mob a){
        var e=TensuraStorages.getExistenceFrom(a);
        double max=a.getAttributeValue(io.github.manasmods.tensura.registry.attribute.TensuraAttributes.MAX_MAGICULE);
        return e!=null&&Double.isFinite(max)&&max>0&&Double.isFinite(e.getAura())&&Double.isFinite(e.getMagicule())
            &&e.getMagicule()>=cost+Math.max(1D,max*.1D);
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        var r=adapter(i);if(r==null||!(a.getTarget() instanceof Mob t)||!r.live(a,t,i,true)||i.onCoolDown(0)||!i.canActivateSkill(a,0)||!r.reserve(a))return false;
        var old=ACTIVE.get(a);
        if(old!=null)return old.i==i&&old.t==t&&!old.revoked&&!old.armed;
        var tag=i.getTag();
        if(tag!=null&&tag.getAllKeys().stream().anyMatch(k->(k.equals("MagicCircleID")||k.startsWith("LanceID"))&&tag.getInt(k)!=0))return false;
        return BODIES.size()+r.count<=64&&a.level().getGameTime()>=NEXT.getOrDefault(a,0L);
    }
    @Override public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    @Override public int mode(){return 0;}
    @Override public int castTicks(Mob a,ManasSkillInstance i){return ticks;}
    @Override public double range(Mob a,ManasSkillInstance i){return 12D;}
    @Override public double priority(){return 69D;}
    @Override public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    @Override public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return a.getTarget()==t&&candidate(a,i);}
    static boolean aim(Mob a,LivingEntity t,ManasSkillInstance i){
        if(a.getTarget()!=t||!candidate(a,i))return false;
        a.lookAt(Anchor.EYES,t.getEyePosition());return true;
    }
    static boolean press(Mob a,LivingEntity target,ManasSkillInstance i,int key,BooleanSupplier stock){
        if(IN.get()!=null||ACTIVE.containsKey(a)||!(target instanceof Mob t)||!aim(a,t,i))return false;
        var f=new Run(adapter(i),a,t,i,key);
        ACTIVE.put(a,f);NEXT.put(a,f.started+180);
        if(!f.anchored(true)){end(f);return false;}
        IN.set(f);boolean ok=false;
        try{ok=stock.getAsBoolean()&&f.pressed&&f.anchored(true)&&f.ownedPrepared();return ok;}
        catch(Denied|Combat.InputDeclined failure){return false;}
        finally{IN.remove();if(!ok)end(f);}
    }
    static boolean hold(Mob a,LivingEntity target,ManasSkillInstance i,int key,int tick,BooleanSupplier stock,Runnable release){
        var f=ACTIVE.get(a);
        if(IN.get()!=null||f==null||f.armed||f.i!=i||f.t!=target||key!=f.key||tick!=f.heldTick+1||tick>f.r.ticks
            ||!f.anchored(true)||!candidate(a,i)||!f.ownedPrepared())return false;
        f.heldTick=tick;f.held=false;IN.set(f);boolean keep=false;
        try{
            if(tick<f.r.ticks){keep=stock.getAsBoolean()&&f.held&&f.anchored(true)&&f.ownedPrepared();return keep;}
            f.releasing=true;release.run();
            if(!f.revoked&&f.entered&&f.paid&&i.getCoolDown(0)==3&&f.anchored(true)&&f.body.stream().allMatch(p->
                f.w.getEntity(p.getUUID())==p&&BODIES.get(p)==f&&f.exactBody(p)&&!p.isRemoved()&&!p.noPhysics
                    &&p.getAge()==0&&p.getDelayTick()==5&&p.getSecondaryDamage()==f.r.raw&&p.isIceBreaker()==(f.r==BREAKER)
                    &&p.getHitRadius()==(f.r==BREAKER?4F:1.5F)&&p.isIgnoreInvulnerabilityOnHit()==(f.r==RAIN))){
                f.launched=f.w.getGameTime();f.armed=true;
                NEXT.put(a,f.launched+100);
            }
            return false;
        }catch(Denied|Combat.InputDeclined failure){return false;}
        finally{IN.remove();if(!keep&&!f.armed)end(f);}
    }
    public static void nativeInputIdentity(LivingEntity a,ManasSkillInstance i,int key,int mode,boolean release){
        var f=IN.get();if(f!=null&&a==f.a&&(i!=f.i||key!=f.key||mode!=0||release!=f.releasing))throw new Denied();
    }
    public static boolean nativePhase(LivingEntity a,ManasSkillInstance i,int tick,int key,int mode,int phase){
        var f=IN.get();
        if(f==null||a!=f.a){
            if(a instanceof Mob m&&ACTIVE.containsKey(m)){var old=ACTIVE.get(m);end(old);}
            return true;
        }
        if(f.i!=i||mode!=0||!f.anchored(true)||phase!=1&&key!=f.key)throw new Denied();
        if(phase==0){
            if(f.pressed||f.heldTick!=-1)throw new Denied();f.pressed=true;return true;
        }
        if(phase==1){
            if(f.held||f.releasing||tick!=f.heldTick||tick>=f.r.ticks)throw new Denied();f.held=true;return true;
        }
        if(!f.releasing||f.entered||tick!=f.r.ticks||!f.ownedPrepared())throw new Denied();
        f.entered=true;return true;
    }
    public static boolean ownedNewPosition(Entity e,boolean nativeNoPhysics){
        var f=IN.get();
        if(!nativeNoPhysics||f==null||!f.pressed||f.heldTick!=-1||!(e instanceof IceLanceProjectile p)
            ||p.getOwner()!=f.a||p.level()!=f.w||p.getMagicCircle()!=null||BODIES.containsKey(p))return nativeNoPhysics;
        // NPCs don't get the provider's Player-only circle. At the original
        // updateDelayPosition call before insertion, allow the existing native
        // owner-offset fallback; the field itself stays true and prevents hits.
        if(!f.anchored(true)||f.body.size()>=f.r.count||f.w.getEntity(e.getUUID())!=null)throw new Denied();
        return false;
    }
    public static boolean add(Level w,Entity e,LivingEntity a,ManasSkillInstance i,int key,int mode,BooleanSupplier stock){
        var f=IN.get();if(f==null||a!=f.a)return stock.getAsBoolean();
        if(f.i!=i||w!=f.w||f.heldTick!=-1||!f.pressed||mode!=0||key!=f.key||!f.anchored(true)
            ||!(e instanceof IceLanceProjectile p)||f.body.size()>=f.r.count||!p.noPhysics||!f.exactBody(p)
            ||!p.isNoGravity()||p.getDelayTick()!=10||p.position().distanceToSqr(f.a.position())>18D*18D||p.getSecondaryDamage()!=0F)throw new Denied();
        f.body.add(p);BODIES.put(p,f);
        if(!stock.getAsBoolean()||p.isRemoved()||!f.anchored(true))throw new Denied();
        return true;
    }
    public static boolean debit(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier stock){
        var f=IN.get();if(f==null||a!=f.a)return stock.getAsBoolean();
        if(f.i!=i||mode!=0||!f.releasing||!f.entered||f.attempted||!f.ownedPrepared()||!f.anchored(true)||!f.r.reserve(f.a))return true;
        f.attempted=true;
        var g=TensuraStorages.getExistenceFrom(a);double mp=g.getMagicule(),ap=g.getAura();
        if(stock.getAsBoolean())return true;
        f.paid=TensuraStorages.getExistenceFrom(a)==g&&Math.abs((mp-g.getMagicule())-f.r.cost)<1.e-5&&g.getAura()==ap;
        return !f.paid||!f.anchored(true);
    }
    public static boolean marked(Entity e){return RETIRED.contains(e)||e instanceof IceLanceProjectile p&&BODIES.containsKey(p);}
    private static boolean ready(Run f,IceLanceProjectile p){
        if(!f.armed||!f.anchored(false)||p.isRemoved()||p.noPhysics||!f.exactBody(p)||f.w.getEntity(p.getUUID())!=p
            ||f.w.getNearestPlayer(p,32)!=null||f.w.getGameTime()-f.launched>28||p.getSecondaryDamage()!=f.r.raw)return false;
        var next=p.getDeltaMovement();
        return Double.isFinite(next.lengthSqr())&&next.lengthSqr()<=9D&&box(f.w,p.getBoundingBox().expandTowards(next).inflate(2D));
    }
    public static boolean keep(IceLanceProjectile p){
        var f=BODIES.get(p);if(f==null)return !RETIRED.contains(p);
        if(f.armed?ready(f,p):!f.revoked&&p.noPhysics&&p.getDelayTick()>0&&f.exactBody(p)&&f.anchored(false)
            &&f.w.getGameTime()-f.started<=f.r.ticks+6)return true;
        if(f.armed)remove(f,p);else end(f);
        return false;
    }
    public static boolean allow(Entity e,Entity t){
        if(!marked(e))return true;
        if(!(e instanceof IceLanceProjectile p))return false;
        var f=BODIES.get(p);
        return f!=null&&t==f.t&&ready(f,p)&&p.getDelayTick()<=0
            &&box(f.w,new AABB(p.position(),f.t.getBoundingBox().getCenter()).inflate(1D))
            &&f.w.clip(new ClipContext(p.position(),f.t.getBoundingBox().getCenter(),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p)).getType()==HitResult.Type.MISS;
    }
    public static void impact(Entity p,Entity t,Runnable stock){
        if(!marked(p)){stock.run();return;}
        if(!(p instanceof IceLanceProjectile shot)||!allow(shot,t)||HIT.get()!=null)return;
        var f=BODIES.get(shot);
        HIT.set(shot);
        try{stock.run();}finally{HIT.remove();remove(f,shot);}
    }
    public static boolean write(Entity t,DamageSource s){
        if(s==null||!(s.getDirectEntity() instanceof IceLanceProjectile p)||!marked(p))return true;
        var f=BODIES.get(p);
        if(f==null||p!=HIT.get()||!allow(p,t)||s.getEntity()!=f.a||!s.is(TensuraDamageTypes.ICE_ELEMENTAL)
            ||!(s instanceof TensuraDamageSource ts)||ts.tensura$getAbilityMode()!=0)return false;
        var i=ts.tensura$getAbilityInstance();
        return i!=null&&i.getSkill()==f.i.getSkill()&&f.r.id.equals(i.getSkillId());
    }
    public static boolean effectRemoval(IceLanceProjectile p,LivingEntity t,Holder<MobEffect> effect,BooleanSupplier stock){
        // The admitted plain Ice Breaker has no prior Frost/Chill to consume.
        // Real stock effects re-entrantly applied during hurt must not be erased.
        return !marked(p)&&stock.getAsBoolean();
    }
    private static void remove(Run f,IceLanceProjectile p){
        if(!BODIES.remove(p,f))return;
        var tag=f.i.getTag();int n=f.body.indexOf(p);
        if(n>=0&&tag!=null&&tag.getInt(f.tag(n))==p.getId()){tag.remove(f.tag(n));f.i.markDirty();}
        RETIRED.add(p);if(!p.isRemoved())p.discard();
    }
    private static void end(Run f){
        f.revoked=true;ACTIVE.remove(f.a,f);
        for(var p:f.body)remove(f,p);
    }
    static boolean busy(Mob a){return ACTIVE.containsKey(a);}
    static void abandon(Mob a){var f=ACTIVE.get(a);if(f!=null&&!f.armed)end(f);}
    static void target(LivingChangeTargetEvent e){
        if(e.isCanceled()||!(e.getEntity().level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        for(var f:new ArrayList<>(ACTIVE.values()))if(e.getEntity()==f.a&&e.getNewAboutToBeSetTarget()!=f.t
            ||e.getEntity()==f.t&&e.getNewAboutToBeSetTarget()!=f.a)f.revoked=true;
    }
    static void leave(EntityLeaveLevelEvent e){
        if(!(e.getLevel() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        for(var f:new ArrayList<>(ACTIVE.values()))if(e.getEntity()==f.a||e.getEntity()==f.t)end(f);
        if(e.getEntity() instanceof IceLanceProjectile p){
            var f=BODIES.get(p);if(f!=null){if(!f.armed)end(f);else remove(f,p);}
        }
    }
    static void post(ServerTickEvent.Post e){
        for(var f:new ArrayList<>(ACTIVE.values()))if(f.w.getServer()==e.getServer()
            &&(f.revoked||!f.anchored(false)||f.armed&&(f.w.getGameTime()-f.launched>28||f.body.stream().noneMatch(BODIES::containsKey))
                ||!f.armed&&f.w.getGameTime()-f.started>f.r.ticks+6))end(f);
    }
    static void stopped(ServerStoppedEvent e){
        for(var f:new ArrayList<>(ACTIVE.values()))if(f.w.getServer()==e.getServer())end(f);
        NEXT.keySet().removeIf(a->a.level().getServer()==e.getServer());
    }
}
