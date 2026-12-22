package dev.tensura.aci;

import com.github.hvnbael.trnightmare.config.ability.magic.NightmareBloodTechniqueConfig;
import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.manascore.skill.impl.TickingSkill;
import io.github.manasmods.tensura.ability.magic.Magic;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.EnergyHelper;
import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.core.Holder;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/** Native ChantedBloodTechnique paid release and two owner-bound deferred record shapes. */
public enum ScopedBloodTechniques implements AciApi.Adapter {
    SHELL("coagulate","CoagulateMagic",1,12000,4,160,6),
    NOVA("supernova","SupernovaMagic",20,10000,6,20,9),
    DISCS("slicing_exorcism","SlicingExorcismMagic",10,800,3,26,14),
    METEOR("blood_meteorite","BloodMeteoriteMagic",50,42000,15,184,14),
    CONVERGENCE("convergence","ConvergenceMagic",10,500,2,1200,12);
    public enum Queue {
        DISC("Disc","DISCS"), FALL("Meteor","METEORS"), POOL("Pool","POOLS");
        final String type,store;
        Queue(String type,String store){this.type=type;this.store=store;}
    }
    private static final String PREFIX="com.github.hvnbael.trnightmare.ability.magic.blood.";
    private final ResourceLocation id;private final String type;
    private final int hold,cost,hp,life,range;
    ScopedBloodTechniques(String path,String cls,int hold,int cost,int hp,int life,int range){
        id=ResourceLocation.parse("trnightmare:"+path);type="com.github.hvnbael.trnightmare.ability.magic.blood."+cls;
        this.hold=hold;this.cost=cost;this.hp=hp;this.life=life;this.range=range;
    }
    private static final class Stack {
        static final boolean EXACT=OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11);
        static final Field SHELLS=field("SHELLS"),NOVAS=field("NOVAS"),CHARGES=field("CHARGES");
        static final Field DISCS=field("DISCS"),METEORS=field("METEORS"),POOLS=field("POOLS");
        static final Field DISC_ORIGIN=find(Queue.DISC,"origin"),D_CASTER=find(Queue.DISC,"caster"),
            M_CASTER=find(Queue.FALL,"caster"),P_CASTER=find(Queue.POOL,"caster");
        static Field find(Queue q,String f){
            if(!EXACT)return null;
            try{
                Class<?> c=Class.forName(PREFIX+"BloodTechnique$"+q.type,false,ScopedBloodTechniques.class.getClassLoader());
                var x=c.getDeclaredField(f);return x.trySetAccessible()?x:null;
            }catch(ReflectiveOperationException|RuntimeException|LinkageError unavailable){return null;}
        }
        static Field field(String f){
            if(!EXACT)return null;
            try{
                Class<?> c=Class.forName(PREFIX+"BloodTechnique",false,ScopedBloodTechniques.class.getClassLoader());
                var a=c.getDeclaredField(f);return a.trySetAccessible()?a:null;
            }catch(ReflectiveOperationException|RuntimeException|LinkageError unavailable){return null;}
        }
    }
    private static final class Lease{
        final ScopedBloodTechniques lane;
        final WeakReference<Mob> a,foe;
        final WeakReference<ManasSkillInstance> i;
        final ServerLevel world;final long born;final int key;
        boolean entered,paid,hpPaid,adding,armed,revoked;
        Object body;
        DamageSource source;
        final IdentityHashMap<Object,Deferred> children=new IdentityHashMap<>();
        Vec3 impact;
        boolean poolMade,landed;
        Lease(ScopedBloodTechniques lane,Mob a,Mob t,ManasSkillInstance i,int key){
            this.lane=lane;this.a=new WeakReference<>(a);foe=new WeakReference<>(t);this.i=new WeakReference<>(i);
            world=(ServerLevel)a.level();born=world.getGameTime();this.key=key;
        }
    }
    private static final class Declined extends RuntimeException {Declined(){super(null,null,false,false);}}
    private static final class Deferred{
        final Lease lease;final Queue queue;
        boolean revoked;Vec3 previous;
        Deferred(Lease l,Queue q,Vec3 p){lease=l;queue=q;previous=p;}
    }
    private static final class Iterate {
        final Queue queue;Object current;
        Iterate(Queue queue){this.queue=queue;}
    }
    private static final ThreadLocal<Iterate> ITERATE=new ThreadLocal<>();
    private static final ThreadLocal<Deferred> BLEED_FRAME=new ThreadLocal<>();
    private static final Map<Mob,Windup> WINDUPS=new IdentityHashMap<>();
    private static final class Windup{
        final Mob target;final ManasSkillInstance instance;final int key;final long born;
        TickingSkill held;boolean revoked;
        Windup(Mob a,Mob t,ManasSkillInstance i,int k){target=t;instance=i;key=k;born=a.level().getGameTime();}
    }
    private static final IdentityHashMap<Object,Deferred> DEFERRED=new IdentityHashMap<>();
    private static final java.util.Set<Lease> PROLONGED=java.util.Collections.newSetFromMap(new IdentityHashMap<>());
    private static final long BLEED_TAIL=80;
    boolean deferred(){return this==DISCS||this==METEOR;}
    private static final IdentityHashMap<Object,Lease> OWNED=new IdentityHashMap<>();
    private record Split(Lease l,net.minecraft.world.entity.Entity t,DamageSource a,DamageSource b) {}
    private static final ThreadLocal<Lease> INPUT=new ThreadLocal<>(),PULSE=new ThreadLocal<>(),CHARGE_DRAW=new ThreadLocal<>();
    public interface ChargeRecord {int aci$chargeCount();long aci$chargeExpiry();}
    private static final ResourceLocation PIERCING=ResourceLocation.parse("trnightmare:piercing_blood");
    private static final ThreadLocal<Split> SPLIT=new ThreadLocal<>();
    static ScopedBloodTechniques adapter(ManasSkillInstance i){
        if(i==null||!Settings.scopedBloodTechniques&&!Settings.scopedBloodDeferred&&!Settings.scopedConvergence||!Settings.enabled||!Settings.verifiedDefaults||!Settings.nightmaresMagic
            ||Settings.legacyNativeAdapters||!Stack.EXACT||Stack.SHELLS==null||Stack.NOVAS==null||!StockCastOwnership.pinnedPair()
            ||i.getModes()!=1||!(i.getSkill() instanceof Magic))return null;
        for(var r:values())if(r.id.equals(i.getSkillId())&&r.type.equals(i.getSkill().getClass().getName())
            &&(r==CONVERGENCE?Settings.scopedConvergence&&Stack.CHARGES!=null
                :r.deferred()?Settings.scopedBloodDeferred&&deferredAvailable():Settings.scopedBloodTechniques))return r;
        return null;
    }
    private static boolean deferredAvailable(){
        return Stack.DISCS!=null&&Stack.METEORS!=null&&Stack.POOLS!=null&&Stack.DISC_ORIGIN!=null
            &&Stack.D_CASTER!=null&&Stack.M_CASTER!=null&&Stack.P_CASTER!=null;
    }
    private static List<?> stock(Queue q){
        try{
            var f=switch(q){case DISC->Stack.DISCS;case FALL->Stack.METEORS;case POOL->Stack.POOLS;};
            return f!=null&&f.get(null) instanceof List<?> l?l:null;
        }catch(ReflectiveOperationException|RuntimeException|LinkageError e){return null;}
    }
    private static Object field(Field f,Object record){
        try{return f==null||record==null?null:f.get(record);}
        catch(ReflectiveOperationException|RuntimeException|LinkageError e){return null;}
    }
    private static Object caster(Queue q,Object record){
        return field(switch(q){case DISC->Stack.D_CASTER;case FALL->Stack.M_CASTER;case POOL->Stack.P_CASTER;},record);
    }
    private static boolean bodyOwnable(Queue q,Object record,LivingEntity expected){
        return record!=null&&record.getClass().getName().equals(PREFIX+"BloodTechnique$"+q.type)&&caster(q,record)==expected;
    }
    private static boolean contains(List<?> q,Object entry){return q!=null&&q.stream().anyMatch(x->x==entry);}
    private static Map<?,?> stock(ScopedBloodTechniques r){
        try{
            var a=r==SHELL?Stack.SHELLS:r==CONVERGENCE?Stack.CHARGES:Stack.NOVAS;
            return a!=null&&a.get(null) instanceof Map<?,?> m?m:null;
        }catch(IllegalAccessException|RuntimeException|LinkageError e){return null;}
    }
    private boolean exact(Mob a,ManasSkillInstance i){
        try{
            var c=ConfigRegistry.getConfig(NightmareBloodTechniqueConfig.class);var m=(Magic)i.getSkill();
            if(m.getCastingTime(i,a)!=hold||m.getMagiculeCost(a,i,0)!=cost||m.getAuraCost(a,i,0)!=0)return false;
            if(this==SHELL){
                if(m.getDefaultCastTime()!=0)return false;
                var q=c.Coagulate;return q.healthCost==hp&&q.magiculeCost==cost&&q.cooldown==25&&q.durationSeconds*20==life
                    &&q.absorbThreshold==10&&q.releaseMultiplier==1.5&&q.releaseCap==543.75f&&q.releaseRadius==range&&q.knockback==1.6;
            }
            if(this==DISCS){
                var q=c.SlicingExorcism;return q.castTicks==hold&&q.healthCost==hp&&q.magiculeCost==cost&&q.cooldown==4
                    &&q.distance==14D&&q.width==3.5D&&q.flightTicks==life&&q.damage==37.13F&&q.maxHitsPerTarget==2
                    &&q.rehitTicks==8&&q.hitRadius==1.2D&&q.bleedSeconds==4&&stableBleed();
            }
            if(this==METEOR){
                var q=c.BloodMeteorite;return q.castTicks==hold&&q.healthCost==hp&&q.magiculeCost==cost&&q.cooldown==60
                    &&q.range==40D&&q.fallTicks==24&&q.damage==500F&&q.radius==6D&&q.knockback==1.2D
                    &&q.poolRadius==6D&&q.poolSeconds==8&&q.poolSlownessAmplifier==1&&q.poolBleedSeconds==3&&stableBleed();
            }
            if(this==CONVERGENCE){
                var q=c.Convergence;return q.castTicks==hold&&q.healthCost==hp&&q.magiculeCost==cost&&q.cooldown==1
                    &&q.maxCharges==3&&q.chargeSeconds*20==life&&q.piercingDamagePerCharge==.4D&&q.piercingRangePerCharge==.25D;
            }
            var q=c.Supernova;return q.castTicks==hold&&q.healthCost==hp&&q.magiculeCost==cost&&q.cooldown==15
                &&q.droplets==12&&q.radius==4&&q.fuseTicks==life&&q.seekRange==10&&q.damage==54.38f&&q.bleedSeconds==4;
        }catch(RuntimeException|LinkageError unavailable){return false;}
    }
    private static boolean loaded(ServerLevel w,Mob a){return loaded(w,a.getBoundingBox().inflate(16D));}
    private static boolean loaded(ServerLevel w,AABB bounds){
        if(!Double.isFinite(bounds.minX)||!Double.isFinite(bounds.minY)||!Double.isFinite(bounds.minZ)
            ||!Double.isFinite(bounds.maxX)||!Double.isFinite(bounds.maxY)||!Double.isFinite(bounds.maxZ))return false;
        return w.getWorldBorder().isWithinBounds(bounds)
            &&w.hasChunksAt(BlockPos.containing(bounds.minX,bounds.minY,bounds.minZ),BlockPos.containing(bounds.maxX,bounds.maxY,bounds.maxZ));
    }
    private static boolean live(ScopedBloodTechniques r,Mob a,Mob foe,ManasSkillInstance i){
        if(r==null||a==null||foe==null||adapter(i)!=r||a.getClass()!=GoblinEntity.class||foe.getClass()!=Zombie.class
            ||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()||foe.level()!=w
            ||w.getEntity(a.getUUID())!=a||w.getEntity(foe.getUUID())!=foe||a.getTarget()!=foe||foe.getTarget()!=a
            ||!a.isAlive()||!foe.isAlive()||a.isRemoved()||foe.isRemoved()||!a.canAttack(foe)||!foe.canAttack(a)
            ||a.isBaby()||foe.isBaby()||a.isNoAi()||foe.isNoAi()||a.isUsingItem()||a.isSleeping()||a.isShiftKeyDown()
            ||a.isPassenger()||a.isVehicle()||foe.isPassenger()||foe.isVehicle()||foe.isInvulnerable()||!foe.isPickable()
            ||StockCastOwnership.blocksAci(a)||NativeOrigins.changing(a)||NativeOrigins.changing(foe)
            ||!Combat.eligibleBaseDelayedAttack(a,foe)||!Combat.ordinaryMovementMob(a)||a.distanceToSqr(foe)>r.range*r.range
            ||!a.hasLineOfSight(foe)||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(foe)
            ||!NativeOwnership.singleOwnerLane(a,foe,null)||SerpentLance.summoned(a)||SerpentLance.summoned(foe)
            ||w.getNearestPlayer(a,64)!=null||w.getNearestPlayer(foe,64)!=null||!loaded(w,a)
            ||r.deferred()&&(a.isInLiquid()||foe.isInLiquid()||a.isAlliedTo(foe)||StockCastOwnership.blocksAci(foe)||a.distanceToSqr(foe)<4D)
            ||i.isSubInstance()||i.isTemporarySkill()||i.shouldRemove()||i.isMastered(a)||i.getMastery()<0
            ||i.isToggled()||!i.canInteractSkill(a)||!r.exact(a,i))return false;
        var book=SkillAPI.getSkillsFrom(a);return book!=null&&book.getSkill(r.id).orElse(null)==i;
    }
    private static boolean budgets(Mob a,ScopedBloodTechniques r){
        double max=EnergyHelper.getMaxMagicule(a);
        var exist=TensuraStorages.getExistenceFrom(a);
        return exist!=null&&Double.isFinite(max)&&max>0&&Double.isFinite(exist.getMagicule())&&Double.isFinite(exist.getAura())
            &&exist.getMagicule()>=r.cost+Math.max(1,max*.1)&&a.getHealth()>=Math.max(2*r.hp+2,a.getMaxHealth()*.4);
    }
    private static boolean vacant(Mob a){
        var s=stock(SHELL);var n=stock(NOVA);var k=a.getUUID();
        return s!=null&&n!=null&&s.get(k)==null&&n.get(k)==null;
    }
    private static boolean stableBleed(){
        var q=com.github.hvnbael.trnightmare.config.ability.magic.NightmareBloodMagicConfig.get().BloodArmory;
        return q!=null&&q.bleedDamage==4F;
    }
    private static Holder<MobEffect> bleed(){
        return com.github.hvnbael.trnightmare.registry.NightmareMobEffects.BLEEDING;
    }
    private static boolean deferredVacant(Mob a,Lease permitted){
        if(!deferredAvailable())return false;
        for(var q:Queue.values()){
            var list=stock(q);if(list==null)return false;
            for(var it:list){
                var own=caster(q,it);
                if(own==null||own==a&&(permitted==null||DEFERRED.get(it)==null||DEFERRED.get(it).lease!=permitted))return false;
            }
        }
        return true;
    }
    private static boolean sight(ServerLevel l,LivingEntity caster,Vec3 from,Vec3 to){
        return loaded(l,new AABB(from,to).inflate(.35D))
            &&l.clip(new ClipContext(from,to,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,caster)).getType()==HitResult.Type.MISS;
    }
    private static boolean nativeAim(ScopedBloodTechniques r,Mob a,Mob t){
        if(!(a.level() instanceof ServerLevel w))return false;
        var from=a.getEyePosition();var dir=a.getViewVector(1F);var diff=t.getEyePosition().subtract(from);
        if(!sight(w,a,from,t.getEyePosition())||dir.dot(diff.normalize())<.98D)return false;
        if(r!=METEOR)return true;
        if(!loaded(w,new AABB(from,from.add(dir.scale(40D))).inflate(2D)))return false;
        var actual=io.github.manasmods.tensura.util.ObjectSelectionHelper.getTargetingEntity(
            LivingEntity.class,a,40D,1.5D,true,true,true);
        return t.onGround()&&loaded(w,t.getBoundingBox().inflate(8D))&&(actual==null||actual==t);
    }
    static boolean aim(Mob a,LivingEntity target,ManasSkillInstance i){
        var r=adapter(i);
        if(r==null||!r.eligible(a,target,i))return false;
        if(!r.deferred())return true;
        if(!(target instanceof Mob t))return false;
        a.lookAt(Anchor.EYES,t.getEyePosition());a.setYHeadRot(a.getYRot());
        return nativeAim(r,a,t);
    }
    static boolean preparedPress(Mob a,LivingEntity t,ManasSkillInstance i,int key,BooleanSupplier original){
        var r=adapter(i);var slots=TensuraStorages.getAbilityFrom(a);var holds=SkillAPI.getSkillsFrom(a);
        if(r==null||!r.deferred()||!(t instanceof Mob target)||WINDUPS.containsKey(a)||WINDUPS.size()>=8
            ||slots==null||holds==null||!holds.getHeldSkills().isEmpty()||!slots.isAbilityInActivePreset(key,i.getSkill(),0)||!aim(a,t,i))return false;
        var p=new Windup(a,target,i,key);WINDUPS.put(a,p);
        boolean ok=false;
        try{
            if(!original.getAsBoolean()||p.revoked||!live(r,a,target,i))return false;
            for(var h:holds.getHeldSkills())if(h.getKeyNumber()==key&&h.getMode()==0&&h.getSkill()==i.getSkill()){
                if(p.held!=null)return false;
                p.held=h;
            }
            return ok=p.held!=null;
        }finally{if(!ok)WINDUPS.remove(a,p);}
    }
    static void finishPreparation(Mob a,ManasSkillInstance i){
        var p=WINDUPS.get(a);if(p!=null&&p.instance==i)WINDUPS.remove(a,p);
    }
    public static boolean candidate(Mob a,ManasSkillInstance i){
        var r=adapter(i);
        if(r==null||!(a.getTarget() instanceof Mob t)||!live(r,a,t,i)||!vacant(a)||!budgets(a,r)
            ||i.onCoolDown(0)||!i.canActivateSkill(a,0)||i.getTag()!=null&&i.getTag().getBoolean("BloodTechniqueRepressed"))return false;
        var p=WINDUPS.get(a);
        if(r.deferred())return (p==null||!p.revoked&&p.target==t&&p.instance==i)
            &&PROLONGED.size()<8&&deferredVacant(a,null)&&!t.hasEffect(bleed())
            &&(r!=METEOR||t.onGround()&&!t.hasEffect(MobEffects.MOVEMENT_SLOWDOWN))
            &&i.getMastery()+8D<i.getMaxMastery();
        if(r==CONVERGENCE)return i.getMastery()+8D<i.getMaxMastery()&&converging(a,t,i);
        return r!=SHELL||a.getHealth()<a.getMaxHealth()*.85f;
    }
    private static boolean converging(Mob a,Mob t,ManasSkillInstance i){
        var map=stock(CONVERGENCE);var b=SkillAPI.getSkillsFrom(a);
        var pierce=b==null?null:b.getSkill(PIERCING).orElse(null);
        var x=TensuraStorages.getExistenceFrom(a);
        return map!=null&&map.get(a.getUUID())==null&&pierce!=null&&x!=null
            &&Double.isFinite(x.getMagicule())&&x.getMagicule()>=9502D&&a.getHealth()>14F&&a.getHealth()-12F>=a.getMaxHealth()*.35F
            &&ScopedPiercingBlood.canPrepareConvergence(a,t,pierce);
    }
    public AciApi.Role role(){return this==SHELL?AciApi.Role.BUFF:AciApi.Role.DAMAGE;}
    public int mode(){return 0;}
    public double priority(){return this==CONVERGENCE?85:this==SHELL?74:67;}
    public int castTicks(Mob a,ManasSkillInstance i){return hold;}
    public double range(Mob a,ManasSkillInstance i){return range;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return this==SHELL?a:a.getTarget();}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return select(a,i)==t&&candidate(a,i);}
    private static boolean commit(Lease l,boolean requireBudget){
        var a=l.a.get();var t=l.foe.get();var i=l.i.get();
        if(l.revoked||!live(l.lane,a,t,i)||a.level()!=l.world||!vacant(a))return false;
        if(l.lane==CONVERGENCE){
            var charges=stock(CONVERGENCE);
            if(charges==null||charges.get(a.getUUID())!=null||requireBudget&&!converging(a,t,i))return false;
        }
        if(l.lane.deferred()&&(!deferredVacant(a,l)||!nativeAim(l.lane,a,t)
            ||requireBudget&&(t.hasEffect(bleed())||l.lane==METEOR&&t.hasEffect(MobEffects.MOVEMENT_SLOWDOWN))))return false;
        var slots=TensuraStorages.getAbilityFrom(a);
        return slots!=null&&slots.isAbilityInActivePreset(l.key,i.getSkill(),0)&&(!requireBudget||budgets(a,l.lane)&&!i.onCoolDown(0)&&i.canActivateSkill(a,0));
    }
    static boolean release(ScopedBloodTechniques lane,Mob a,LivingEntity target,ManasSkillInstance i,int slot,Runnable original){
        if(INPUT.get()!=null||!lane.eligible(a,target,i)||!(a.getTarget() instanceof Mob t)
            ||lane.deferred()&&!aim(a,target,i))return false;
        var windup=lane.deferred()?WINDUPS.get(a):null;
        if(lane.deferred()){
            var book=SkillAPI.getSkillsFrom(a);
            if(windup==null||windup.revoked||windup.target!=t||windup.instance!=i||windup.key!=slot||windup.held==null
                ||windup.held.getDuration()!=lane.hold||a.level().getGameTime()-windup.born>lane.hold+4
                ||book==null||!book.getHeldSkills().contains(windup.held))return false;
        }
        var l=new Lease(lane,a,t,i,slot);
        if(!commit(l,true))return false;
        INPUT.set(l);boolean ok=false;
        try{
            original.run();var holder=lane.deferred()?null:stock(lane);
            boolean physical=lane.deferred()?l.children.size()==(lane==DISCS?2:1)&&l.children.entrySet().stream().allMatch(
                    entry->contains(stock(entry.getValue().queue),entry.getKey()))
                    &&i.getCoolDown(0)==(lane==DISCS?4:60)
                :l.body!=null&&holder!=null&&holder.get(a.getUUID())==l.body&&(lane!=CONVERGENCE||i.getCoolDown(0)==1);
            ok=l.hpPaid&&l.paid&&!l.revoked&&physical&&live(lane,a,t,i);
            if(ok){l.armed=true;if(lane.deferred())PROLONGED.add(l);}
            return ok;
        }catch(Declined refused){return false;}
        finally{INPUT.remove();if(windup!=null)WINDUPS.remove(a,windup);if(!ok){l.revoked=true;remove(l);}}
    }
    public static boolean enter(LivingEntity a,ManasSkillInstance i,int key,int held,int mode){
        var l=INPUT.get();
        if(l==null||l.a.get()!=a){
            var p=a instanceof Mob m?WINDUPS.get(m):null;
            return p==null||p.instance!=i||p.key!=key||mode!=0;
        }
        if(l.entered||l.i.get()!=i||l.key!=key||held<l.lane.hold||held>Math.max(1,l.lane.hold)+2||mode!=0||!commit(l,true))return false;
        l.entered=true;return true;
    }
    public static boolean debit(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier original){
        var l=INPUT.get();if(l==null||l.a.get()!=a)return original.getAsBoolean();
        if(!l.entered||l.paid||l.i.get()!=i||mode!=0||!commit(l,true))return true;
        var exist=TensuraStorages.getExistenceFrom(a);double mp=exist.getMagicule(),ap=exist.getAura();
        l.paid=!original.getAsBoolean()&&(!l.lane.deferred()||exist==TensuraStorages.getExistenceFrom(a))&&Math.abs(mp-exist.getMagicule()-l.lane.cost)<=1.e-5&&exist.getAura()==ap;
        return !l.paid;
    }
    public static boolean hp(LivingEntity a,float amount,BooleanSupplier original){
        var l=INPUT.get();if(l==null||l.a.get()!=a)return original.getAsBoolean();
        if(!l.paid||l.hpPaid||amount!=l.lane.hp||a.getHealth()<=2*amount||!commit(l,false))return false;
        float was=a.getHealth();
        l.hpPaid=original.getAsBoolean()&&was-a.getHealth()==amount&&a.isAlive();
        return l.hpPaid;
    }
    public static Object addCharge(Map<?,?> into,Object key,Object record,LivingEntity user,int limit,int duration,Supplier<Object> original){
        var l=INPUT.get();if(l==null||l.a.get()!=user)return original.get();
        if(l.lane!=CONVERGENCE||!l.hpPaid||!l.paid||l.body!=null||l.adding||!commit(l,false)
            ||into!=stock(CONVERGENCE)||into.get(key)!=null||!user.getUUID().equals(key)
            ||limit!=3||duration!=CONVERGENCE.life||!(record instanceof ChargeRecord charge)
            ||charge.aci$chargeCount()!=1||charge.aci$chargeExpiry()!=l.born+duration)throw new Declined();
        l.adding=true;l.body=record;OWNED.put(record,l);
        try{
            var previous=original.get();
            if(previous!=null||into.get(key)!=record||l.revoked)throw new Declined();
            return previous;
        }finally{l.adding=false;}
    }
    public static int piercingCharges(LivingEntity user,LivingEntity original,ManasSkillInstance piercing){
        if(!(user instanceof Mob a)||!(original instanceof Mob t)||piercing==null||!PIERCING.equals(piercing.getSkillId()))return -1;
        var b=SkillAPI.getSkillsFrom(a);
        if(b==null||b.getSkill(PIERCING).orElse(null)!=piercing)return -1;
        var map=stock(CONVERGENCE);if(map==null)return -1;
        var nativeRecord=map.get(a.getUUID());
        if(nativeRecord==null)return 0;
        var l=OWNED.get(nativeRecord);
        if(l==null||l.lane!=CONVERGENCE||l.a.get()!=a||l.foe.get()!=t||!active(l)
            ||!(nativeRecord instanceof ChargeRecord charge)||charge.aci$chargeCount()!=1||charge.aci$chargeExpiry()<=l.world.getGameTime())return -1;
        return 1;
    }
    public static int consumePiercing(LivingEntity actor,LivingEntity original,ManasSkillInstance piercing,java.util.function.IntSupplier stockUse){
        if(CHARGE_DRAW.get()!=null)return -1;
        int expected=piercingCharges(actor,original,piercing);
        if(expected<0)return -1;
        var map=stock(CONVERGENCE);var before=map.get(actor.getUUID());var lease=OWNED.get(before);
        if(expected==1&&lease==null)return -1;
        CHARGE_DRAW.set(lease);
        try{
            int n=stockUse.getAsInt();
            if(n!=expected||map.get(actor.getUUID())!=null)return -1;
            if(lease!=null){lease.revoked=true;OWNED.remove(before,lease);}
            return n;
        }finally{CHARGE_DRAW.remove();}
    }
    public static int nativeChargeConsume(LivingEntity actor,java.util.function.IntSupplier stock){
        var map=stock(CONVERGENCE);var l=map==null?null:OWNED.get(map.get(actor.getUUID()));
        return l!=null&&(CHARGE_DRAW.get()!=l||l.a.get()!=actor||!active(l))?0:stock.getAsInt();
    }
    public static Object store(Map<?,?> owner,Object key,Object record,ServerLevel w,LivingEntity user,
                               DamageSource source,ScopedBloodTechniques kind,Supplier<Object> original){
        var l=INPUT.get();if(l==null||l.a.get()!=user)return original.get();
        if(!l.hpPaid||!l.paid||l.body!=null||l.adding||l.lane!=kind||w!=l.world||!commit(l,false)
            ||owner!=stock(kind)||owner.get(key)!=null||!user.getUUID().equals(key)||source.getEntity()!=user
            ||!record.getClass().getName().equals(PREFIX+"BloodTechnique$"+(kind==SHELL?"Shell":"Nova")))throw new Declined();
        l.adding=true;l.body=record;l.source=source;OWNED.put(record,l);
        try{
            var old=original.get();
            if(old!=null||owner.get(key)!=record||l.revoked)throw new Declined();
            return old;
        }finally{l.adding=false;}
    }
    public static void iterate(Queue q,Runnable nativeTick){
        if(DEFERRED.isEmpty()&&ITERATE.get()==null){nativeTick.run();return;}
        var old=ITERATE.get();
        ITERATE.set(new Iterate(q));
        try{nativeTick.run();}finally{if(old==null)ITERATE.remove();else ITERATE.set(old);}
    }
    public static Object next(Queue q,Object nativeRecord){
        var f=ITERATE.get();if(f!=null&&f.queue==q)f.current=nativeRecord;
        return nativeRecord;
    }
    private static Deferred phase(){
        var f=ITERATE.get();
        return f==null?null:DEFERRED.get(f.current);
    }
    private static boolean usable(Deferred f){
        return f!=null&&!f.revoked&&active(f.lease);
    }
    public static boolean addDeferred(Queue q,List<?> list,Object body,ServerLevel w,LivingEntity a,
                                      DamageSource src,Vec3 point,BooleanSupplier original){
        var lease=INPUT.get();var phase=phase();
        if(q==Queue.POOL){
            if(phase==null)return original.getAsBoolean();
            if(phase.queue!=Queue.FALL||!usable(phase))return false;
            lease=phase.lease;
            if(lease.poolMade||!lease.landed||list!=stock(q)||!bodyOwnable(q,body,lease.a.get())||DEFERRED.containsKey(body))return false;
        }else{
            if(lease==null||lease.a.get()!=a)return original.getAsBoolean();
            if(!lease.lane.deferred()||!lease.paid||!lease.hpPaid||!commit(lease,false)
                ||q==Queue.DISC&&lease.lane!=DISCS||q==Queue.FALL&&lease.lane!=METEOR
                ||w!=lease.world||!sameSource(lease,src)||!src.is(io.github.manasmods.tensura.damage.TensuraDamageTypes.BLOOD_RAY)
                ||list!=stock(q)||DEFERRED.containsKey(body)||!bodyOwnable(q,body,a)
                ||lease.children.size()>=(q==Queue.DISC?2:1)||lease.source!=null&&lease.source!=src)throw new Declined();
            if(q==Queue.FALL){
                var t=lease.foe.get();
                if(point==null||t==null||Math.abs(point.y-t.getY())>2.5D
                    ||Math.abs(point.x-t.getX())>1.25D||Math.abs(point.z-t.getZ())>1.25D
                    ||!loaded(w,new AABB(point,point).inflate(8D)))throw new Declined();
                lease.impact=point;
            }
            lease.source=src;
        }
        var pos=q==Queue.DISC?field(Stack.DISC_ORIGIN,body):lease.impact;
        if(!(pos instanceof Vec3 origin)||!loaded(lease.world,new AABB(origin,origin).inflate(2D))){
            if(q==Queue.POOL)return false;throw new Declined();
        }
        var d=new Deferred(lease,q,origin);
        lease.children.put(body,d);DEFERRED.put(body,d);
        boolean ok=false;
        try{
            ok=original.getAsBoolean()&&contains(list,body)&&!lease.revoked;
            if(ok&&q==Queue.POOL)lease.poolMade=true;
            return ok;
        }finally{
            if(!ok){
                Object added=body;
                list.removeIf(x->x==added);
                lease.children.remove(body);DEFERRED.remove(body,d);
                if(q!=Queue.POOL)throw new Declined();
            }
        }
    }
    public static boolean landable(){
        var d=phase();
        if(d==null)return true;
        var l=d.lease;
        if(d.queue!=Queue.FALL||!usable(d)||l.impact==null||l.landed
            ||l.world.getGameTime()!=l.born+24||!loaded(l.world,new AABB(l.impact,l.impact).inflate(8D)))return false;
        l.landed=true;return true;
    }
    public static boolean sound(){
        var d=phase();
        return d==null||usable(d)&&d.lease.impact!=null
            &&loaded(d.lease.world,new AABB(d.lease.impact,d.lease.impact).inflate(8D));
    }
    public static List<LivingEntity> delayedTargets(ServerLevel w,AABB area,
            java.util.function.Predicate<LivingEntity> nativeSelection,
            java.util.function.Function<java.util.function.Predicate<LivingEntity>,List<LivingEntity>> original){
        var d=phase();
        if(d==null)return original.apply(nativeSelection);
        var l=d.lease;var a=l.a.get();var foe=l.foe.get();
        if(!usable(d)||a==null||foe==null||l.world!=w||!loaded(w,area))return java.util.List.of();
        Vec3 center=area.getCenter();
        if(d.queue==Queue.DISC){
            if(!sight(w,a,d.previous,center)){d.revoked=true;return java.util.List.of();}
            d.previous=center;
            if(!sight(w,a,center,foe.getEyePosition()))return java.util.List.of();
        }else if(!sight(w,a,l.impact.add(0D,.8D,0D),foe.getEyePosition()))return java.util.List.of();
        return original.apply(t->t==foe&&usable(d)&&nativeSelection.test(t));
    }
    public static boolean deferredHurt(LivingEntity t,DamageSource source,float damage,BooleanSupplier original){
        var d=phase();
        if(d==null)return original.getAsBoolean();
        var l=d.lease;var old=PULSE.get();
        if(old!=null||!usable(d)||d.queue==Queue.POOL||t!=l.foe.get()||l.source!=source
            ||damage!=(d.queue==Queue.FALL?500F:37.13F))return false;
        PULSE.set(l);try{return original.getAsBoolean();}finally{PULSE.remove();}
    }
    public static boolean deferredPush(LivingEntity t,Vec3 origin,double amount){
        var d=phase();
        return d==null||d.queue==Queue.FALL&&usable(d)&&t==d.lease.foe.get()&&amount==1.2D
            &&loaded(d.lease.world,t.getBoundingBox().inflate(2.5D))&&d.lease.impact!=null&&origin.distanceToSqr(d.lease.impact)<=1D;
    }
    public static void deferredBleedScope(LivingEntity t,LivingEntity a,int seconds,Runnable original){
        var d=phase();var old=BLEED_FRAME.get();
        if(d!=null&&(!usable(d)||d.queue==Queue.FALL||t!=d.lease.foe.get()||a!=d.lease.a.get()
            ||seconds!=(d.queue==Queue.DISC?4:3)))return;
        BLEED_FRAME.set(d);try{original.run();}finally{if(old==null)BLEED_FRAME.remove();else BLEED_FRAME.set(old);}
    }
    public static boolean deferredBleed(LivingEntity t,MobEffectInstance e,net.minecraft.world.entity.Entity src,BooleanSupplier original){
        var d=BLEED_FRAME.get();
        if(d==null)return original.getAsBoolean();
        var l=d.lease;
        if(l.foe.get()!=t||l.a.get()!=src)return original.getAsBoolean();
        if(!usable(d)||d.queue==Queue.FALL||!e.is(bleed()))return false;
        int duration=d.queue==Queue.DISC?80:60;
        return ScopedNightmareHybridStatus.plainRefresh(l,t,e,duration,0,()->residue(l),original);
    }
    public static boolean deferredSlow(LivingEntity t,MobEffectInstance e,net.minecraft.world.entity.Entity src,BooleanSupplier original){
        var d=phase();
        if(d==null)return original.getAsBoolean();
        var l=d.lease;
        if(!usable(d)||d.queue!=Queue.POOL||l.foe.get()!=t||l.a.get()!=src||!e.is(MobEffects.MOVEMENT_SLOWDOWN))return false;
        return ScopedNightmareHybridStatus.plainRefresh(l,t,e,30,1,()->residue(l),original);
    }
    static boolean busy(Mob a){
        for(var x:PROLONGED)if(x.a.get()==a&&active(x)
            &&x.children.entrySet().stream().anyMatch(e->!e.getValue().revoked&&contains(stock(e.getValue().queue),e.getKey())))return true;
        return false;
    }
    private static void remove(Lease l){
        if(l.lane.deferred()){
            l.revoked=true;
            for(var e:l.children.entrySet()){
                var list=stock(e.getValue().queue);Object entry=e.getKey();
                if(list!=null)list.removeIf(x->x==entry);
                DEFERRED.remove(entry,e.getValue());
            }
            PROLONGED.remove(l);ScopedNightmareHybridStatus.revoke(l);
            return;
        }
        if(l.body==null)return;
        var a=l.a.get();var m=stock(l.lane);
        if(a!=null&&m!=null&&m.get(a.getUUID())==l.body)m.remove(a.getUUID(),l.body);
        OWNED.remove(l.body);
    }
    private static boolean active(Lease l){
        long age=l.world.getGameTime()-l.born;
        var a=l.a.get();
        return l.armed&&!l.revoked&&age>=0&&age<=l.lane.life+2&&(a!=null&&a.level()==l.world)
            &&live(l.lane,a,l.foe.get(),l.i.get())&&(!l.lane.deferred()||vacant(a)&&deferredVacant(a,l));
    }
    private static boolean residue(Lease l){
        var a=l.a.get();long age=l.world.getGameTime()-l.born;
        return PROLONGED.contains(l)&&l.armed&&!l.revoked&&age>=0&&age<=l.lane.life+BLEED_TAIL+2
            &&a!=null&&live(l.lane,a,l.foe.get(),l.i.get())&&deferredVacant(a,l);
    }
    public static boolean absorb(LivingEntity user,DamageSource source){
        var s=stock(SHELL);if(s==null||OWNED.isEmpty())return true;
        var l=OWNED.get(s.get(user.getUUID()));
        return l==null||l.a.get()==user&&l.foe.get()==source.getEntity()&&active(l);
    }
    public static void resolve(Object record,ScopedBloodTechniques kind,Runnable original){
        var l=OWNED.get(record);if(l==null){original.run();return;}
        if(PULSE.get()!=null||l.lane!=kind||!active(l)){l.revoked=true;return;}
        PULSE.set(l);try{original.run();}finally{l.revoked=true;PULSE.remove();}
    }
    public static LivingEntity target(LivingEntity actor,LivingEntity nativePick){
        var l=PULSE.get();if(l==null||l.a.get()!=actor)return nativePick;
        return nativePick==l.foe.get()&&active(l)?nativePick:null;
    }
    public static List<LivingEntity> filter(List<LivingEntity> nativeList){
        var l=PULSE.get();if(l==null)return nativeList;
        return active(l)?new ArrayList<>(nativeList.stream().filter(v->v==l.foe.get()).toList()):new ArrayList<>();
    }
    public static boolean damage(LivingEntity t,DamageSource src,float damage){
        var l=PULSE.get();return l==null||l.source==src&&l.foe.get()==t&&active(l)&&Float.isFinite(damage)&&damage>=0
            &&damage<=(l.lane==SHELL?543.75F:l.lane==DISCS?37.13F:l.lane==METEOR?500F:54.38F);
    }
    private static boolean sameSource(Lease l,DamageSource src){
        return src!=null&&src.getEntity()==l.a.get()&&src instanceof io.github.manasmods.tensura.damage.TensuraDamageSource ts
            &&ts.tensura$getAbilityInstance()==l.i.get()&&ts.tensura$getAbilityMode()==0;
    }
    public static boolean split(net.minecraft.world.entity.Entity t,DamageSource a,DamageSource b,BooleanSupplier original){
        var l=PULSE.get();
        if(l==null||t!=l.foe.get()||!sameSource(l,a)||!sameSource(l,b))return original.getAsBoolean();
        if(!active(l))return false;
        var old=SPLIT.get();SPLIT.set(new Split(l,t,a,b));
        try{return original.getAsBoolean();}finally{if(old==null)SPLIT.remove();else SPLIT.set(old);}
    }
    public static boolean splitNext(net.minecraft.world.entity.Entity t,DamageSource a,DamageSource b){
        var s=SPLIT.get();return s==null||s.t!=t||s.a!=a||s.b!=b||active(s.l);
    }
    public static boolean other(LivingEntity t,LivingEntity actor){
        var l=PULSE.get();return l==null||actor==l.a.get()&&t==l.foe.get()&&active(l);
    }
    public static boolean push(LivingEntity t){
        var l=PULSE.get();return l==null||(l.lane==SHELL||l.lane==METEOR)&&t==l.foe.get()&&active(l);
    }
    static void target(LivingChangeTargetEvent e){
        if(e.isCanceled())return;
        var l=INPUT.get();if(l!=null&&change(l,e))l.revoked=true;
        for(var x:OWNED.values())if(change(x,e))x.revoked=true;
        for(var x:List.copyOf(PROLONGED))if(change(x,e))x.revoked=true;
        for(var x:List.copyOf(WINDUPS.entrySet())){
            var p=x.getValue();
            if(e.getEntity()==x.getKey()&&e.getNewAboutToBeSetTarget()!=p.target
                ||e.getEntity()==p.target&&e.getNewAboutToBeSetTarget()!=x.getKey())p.revoked=true;
        }
    }
    private static boolean change(Lease l,LivingChangeTargetEvent e){
        var a=l.a.get();var t=l.foe.get();
        return e.getEntity()==a&&e.getNewAboutToBeSetTarget()!=t||e.getEntity()==t&&e.getNewAboutToBeSetTarget()!=a;
    }
    static void leave(EntityLeaveLevelEvent e){
        var entity=e.getEntity();var l=INPUT.get();
        if(l!=null&&(entity==l.a.get()||entity==l.foe.get()))l.revoked=true;
        for(var x:OWNED.values())if(entity==x.a.get()||entity==x.foe.get())x.revoked=true;
        for(var x:List.copyOf(PROLONGED))if(entity==x.a.get()||entity==x.foe.get())x.revoked=true;
        for(var x:List.copyOf(WINDUPS.entrySet()))if(entity==x.getKey()||entity==x.getValue().target)x.getValue().revoked=true;
    }
    static void tick(net.neoforged.neoforge.event.tick.ServerTickEvent.Post e){
        WINDUPS.entrySet().removeIf(x->x.getKey().level().getServer()==e.getServer()
            &&(x.getKey().isRemoved()||x.getKey().level().getGameTime()-x.getValue().born>56));
        for(var x:List.copyOf(PROLONGED))if(x.world.getServer()==e.getServer()&&!residue(x))remove(x);
        if(OWNED.isEmpty())return;
        for(var x:List.copyOf(OWNED.values())){
            if(x.world.getServer()!=e.getServer())continue;
            var a=x.a.get();var charges=x.lane==CONVERGENCE?stock(CONVERGENCE):null;
            if(x.revoked||x.world.getGameTime()-x.born>x.lane.life+2
                ||x.lane==CONVERGENCE&&(!active(x)||a==null||charges==null||charges.get(a.getUUID())!=x.body))remove(x);
        }
    }
    static void stop(ServerStoppedEvent e){
        WINDUPS.keySet().removeIf(a->a.level().getServer()==e.getServer());
        for(var x:List.copyOf(OWNED.values()))if(x.world.getServer()==e.getServer())remove(x);
        for(var x:List.copyOf(PROLONGED))if(x.world.getServer()==e.getServer())remove(x);
    }
}
