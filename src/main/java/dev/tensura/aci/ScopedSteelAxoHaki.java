package dev.tensura.aci;

import com.github.hvnbael.trnightmare.ability.skill.intrinsic.axolotl.AxoHakiSkill;
import com.github.hvnbael.trnightmare.registry.NeoNightmareRaces;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.race.api.RaceAPI;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.manascore.skill.impl.*;
import io.github.manasmods.tensura.damage.TensuraDamageHelper;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.storage.ability.AbilitySlot;
import io.github.manasmods.tensura.util.EnergyHelper;
import java.util.*;
import java.util.function.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.animal.axolotl.Axolotl;
import net.minecraft.world.entity.monster.Drowned;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/** One actual t20 Steel Dragon Haki Fragility application and its exact native damage reader. */
public enum ScopedSteelAxoHaki implements AciApi.Adapter {
    INPUT;
    public static final String TYPE="com.github.hvnbael.trnightmare.ability.skill.intrinsic.axolotl.AxoHakiSkill";
    public static final String FRAGILITY="io.github.manasmods.tensura.effect.FragilityEffect";
    public interface Woven{}
    private static final ResourceLocation ID=ResourceLocation.parse("trnightmare:axolotl_haki");
    private static final int LAST=20,LIFE=60;
    private static final double R=5D;
    private static final Map<Mob,Run> HOLDS=new IdentityHashMap<>(),LEASES=new IdentityHashMap<>();
    private static final Map<MobEffectInstance,Run> CARRIERS=new IdentityHashMap<>();
    private static final ThreadLocal<Frame> ACTIVE=new ThreadLocal<>();
    private static final class NativeMelee {
        final Run run;final DamageSource source;
        DamageContainer container;Changeable<Float> box;
        int depth;boolean received,scope,canceled;
        NativeMelee(Run run,DamageSource source){this.run=run;this.source=source;}
    }
    private static final ThreadLocal<NativeMelee> MELEE=new ThreadLocal<>();
    private static final class Pin{static final boolean EXACT=OfflinePackProjectileProfile.matchesManifest("/aci/profiles/skeleton-250.sha256",68);}
    private static final Decline NO=new Decline();
    private static final class Decline extends RuntimeException {Decline(){super(null,null,false,false);}}
    private enum Stage { PRESS,HOLD,RELEASE }
    private static final class Run {
        final Mob a,t;final ManasSkillInstance i;final SkillStorage store;final ServerLevel w;final int key,preset;final long start;
        TickingSkill h;MobEffectInstance effect;ScopedNightmareHybridStatus.Mark mark;
        int n=-1,amp=-1;long prior=-1L,end=-1L,damageTick=-1L;
        boolean delivered,finished,reported,writing;
        DamageSource hit;float hp;
        Run(Mob a,Mob t,ManasSkillInstance i,SkillStorage store,int key){
            this.a=a;this.t=t;this.i=i;this.store=store;this.key=key;w=(ServerLevel)a.level();start=w.getGameTime();
            preset=TensuraStorages.getAbilityFrom(a).getActivePreset();
        }
        AbilitySlot slot(){
            var v=TensuraStorages.getAbilityFrom(a);
            if(v==null||v.getActivePreset()!=preset||!v.isAbilityInActivePreset(key,i.getSkill(),0))return null;
            var l=v.getAbilitySlots(preset);return key>=0&&key<l.size()&&ScopedActionSlotMask.stillPrivate(l.get(key))?l.get(key):null;
        }
        boolean owningHold(){return h!=null&&store.getHeldSkills().size()==1&&store.getHeldSkills().getFirst()==h;}
    }
    private static final class Frame{
        final Run r;final Stage stage;final int age;final AbilitySlot slot;
        boolean entered,selected,body,free,mastery,listed,applied,duration;
        Frame(Run r,Stage stage,int age){this.r=r;this.stage=stage;this.age=age;slot=r.slot();}
        boolean valid(){
            return slot!=null&&r.slot()==slot&&continuing(r)&&(stage==Stage.PRESS||r.owningHold());
        }
    }
    static boolean matches(ManasSkillInstance i){
        return Settings.enabled&&Settings.verifiedDefaults&&Settings.nightmaresMagic&&Settings.scopedSteelAxoHaki
            &&!Settings.legacyNativeAdapters&&VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()&&Pin.EXACT
            &&i!=null&&ID.equals(i.getSkillId())&&i.getSkill() instanceof Woven&&i.getSkill().getClass()==AxoHakiSkill.class
            &&i.getModes()==1;
    }
    private static Holder<MobEffect> fragility(){return TensuraMobEffects.getReference(TensuraMobEffects.FRAGILITY);}
    private static boolean pair(Mob a,Mob t,ManasSkillInstance i){
        if(a==null||t==null||a.getClass()!=Axolotl.class||t.getClass()!=Drowned.class||!matches(i)
            ||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()||t.level()!=w
            ||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t||a.isRemoved()||t.isRemoved()
            ||!ScopedNightmareSlotReactions.ordinary(a,t)||!Combat.ordinaryMovementMob(a)||!Combat.eligibleBaseDelayedAttack(a,t)
            ||Combat.operatorDisabled(a)||SpellcraftPriority.blocks(a)||StockCastOwnership.blocksAci(t)||a.isBaby()||t.isBaby()
            ||!a.isInWater()||!t.isInWater()||a.isSleeping()||a.isPassenger()||a.isVehicle()||t.isPassenger()||t.isVehicle()
            ||a.isUsingItem()||t.isUsingItem()||a.isShiftKeyDown()||a.hasInfiniteMaterials()||t.hasInfiniteMaterials()
            ||a.isInvulnerable()||t.isInvulnerable()||!t.hasLineOfSight(a)||a.distanceToSqr(t)>R*R
            ||w.getNearestPlayer(a,32D)!=null||w.getNearestPlayer(t,32D)!=null
            ||i.isSubInstance()||i.isTemporarySkill()||i.isToggled()||i.shouldRemove()||i.onCoolDown(0)
            ||!i.canInteractSkill(a)||!i.canActivateSkill(a,0)||!Double.isFinite(i.getMastery())||i.getMastery()<0D)return false;
        for(var slot:EquipmentSlot.values())if(!a.getItemBySlot(slot).isEmpty()||!t.getItemBySlot(slot).isEmpty())return false;
        var race=RaceAPI.getRaceFrom(a);var instance=race==null?null:race.getRace().orElse(null);
        var s=SkillAPI.getSkillsFrom(a);var skill=(AxoHakiSkill)i.getSkill();
        return instance!=null&&instance.getRace()==NeoNightmareRaces.AXOLOTL_STEEL_DRAGON.get()
            &&s!=null&&s.getSkill(ID).orElse(null)==i&&i.getOwningStorage()==s
            &&skill.getMagiculeCost(a,i,0)==0D&&skill.getAuraCost(a,i,0)==0D;
    }
    private static int nativeAmp(Mob a,Mob t){
        double m=EnergyHelper.getMaxEP(a),q=EnergyHelper.getMaxEP(t),ratio=m/q;
        if(!Double.isFinite(m)||!Double.isFinite(q)||!Double.isFinite(ratio)||m<=0D||q<=0D)return -1;
        return (int)Math.min(3L,Math.round(ratio)-1L);
    }
    private static boolean bounds(Mob a,Mob t){
        var w=(ServerLevel)a.level();var b=a.getBoundingBox().inflate(R);
        return b.intersects(t.getBoundingBox())&&w.getWorldBorder().isWithinBounds(b)
            &&w.hasChunksAt(BlockPos.containing(b.minX,b.minY,b.minZ),BlockPos.containing(b.maxX,b.maxY,b.maxZ));
    }
    private static boolean canStart(Mob a,Mob t,ManasSkillInstance i){
        return pair(a,t,i)&&bounds(a,t)&&nativeAmp(a,t)>=0&&!t.hasEffect(fragility())
            &&isolated(a,t)
            &&!HOLDS.containsKey(a)&&!LEASES.containsKey(a)&&HOLDS.size()+LEASES.size()<16
            &&(i.isMastered(a)||i.getMastery()+8D<i.getMaxMastery());
    }
    private static boolean isolated(Mob a,Mob t){
        var w=(ServerLevel)a.level();
        var l=w.getEntitiesOfClass(LivingEntity.class,a.getBoundingBox().inflate(R),
            e->!e.is(a)&&e.isAlive()&&!e.isAlliedTo(a));
        return l.size()==1&&l.getFirst()==t;
    }
    private static boolean continuing(Run r){
        return !r.finished&&r.w.getGameTime()-r.start<=LAST+4L&&pair(r.a,r.t,r.i)&&bounds(r.a,r.t);
    }
    private static boolean leasePair(Run r){
        return !r.finished&&r.end>=0&&r.w.getGameTime()<r.end&&pair(r.a,r.t,r.i);
    }
    private static Frame frame(LivingEntity a){var f=ACTIVE.get();return f!=null&&f.r.a==a?f:null;}
    static boolean candidate(Mob a,ManasSkillInstance i){
        return a.getTarget() instanceof Mob t&&canStart(a,t,i);
    }
    @Override public AciApi.Role role(){return AciApi.Role.CONTROL;}
    @Override public int mode(){return 0;}
    @Override public double priority(){return 67D;}
    @Override public int castTicks(Mob a,ManasSkillInstance i){return LAST+1;}
    @Override public double range(Mob a,ManasSkillInstance i){return R;}
    @Override public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    @Override public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return a.getTarget()==t&&candidate(a,i);}
    static boolean press(Mob a,LivingEntity t,ManasSkillInstance i,int key,BooleanSupplier stock){
        if(ACTIVE.get()!=null||a.getTarget()!=t||!(t instanceof Mob foe)||!canStart(a,foe,i)
            ||TensuraStorages.getAbilityFrom(a)==null)return false;
        var s=SkillAPI.getSkillsFrom(a);if(s==null||!s.getHeldSkills().isEmpty())return false;
        var r=new Run(a,foe,i,s,key);var f=new Frame(r,Stage.PRESS,-1);
        if(f.slot==null)return false;
        ACTIVE.set(f);
        try{
            if(!stock.getAsBoolean()||!f.entered||!f.selected||!r.owningHold()||r.h.getDuration()!=0||!f.valid())return false;
            HOLDS.put(a,r);return true;
        }catch(Decline no){return false;}
        finally{ACTIVE.remove();if(HOLDS.get(a)!=r&&r.h!=null)s.getHeldSkills().removeIf(h->h==r.h);}
    }
    static boolean hold(Mob a,LivingEntity t,ManasSkillInstance i,TickingSkill h,int key,int n,BooleanSupplier stock,Runnable release){
        var r=HOLDS.get(a);
        if(ACTIVE.get()!=null||r==null||!continuing(r)||r.t!=t||r.i!=i||r.h!=h||r.key!=key||n!=r.n+1||n>LAST
            ||!r.owningHold()||n>0&&r.w.getGameTime()!=r.prior+1L||t.hasEffect(fragility()))return false;
        var f=new Frame(r,Stage.HOLD,n);
        if(!f.valid())return false;
        ACTIVE.set(f);
        try{
            if(!stock.getAsBoolean()||!f.body||!f.valid()||f.free!=(n==0||n==LAST)||f.mastery!=(n==LAST))return false;
            r.n=n;r.prior=r.w.getGameTime();
            if(n<LAST)return true;
            if(!f.listed||!f.applied||r.effect==null||r.mark==null||!ScopedNightmareHybridStatus.mayTick(r.mark,r.t))return false;
            r.delivered=true;LEASES.put(a,r);
            ACTIVE.set(new Frame(r,Stage.RELEASE,n));
            release.run(); // Inherited provider onRelease is empty; native event remains vetoable.
            return false;
        }catch(Decline no){return false;}
        finally{ACTIVE.remove();}
    }
    static void finish(Mob a){
        var r=HOLDS.remove(a);if(r!=null&&!r.delivered)retire(r);
    }
    private static void retire(Run r){
        if(r.finished)return;
        r.finished=true;HOLDS.remove(r.a,r);LEASES.remove(r.a,r);
        if(r.effect!=null){
            ScopedNightmareHybridStatus.revoke(r);
            // Preserve the read guard until shared deferred retirement actually removes the native carrier.
            if(r.t.getEffect(r.effect.getEffect())!=r.effect)CARRIERS.remove(r.effect,r);
        }
        r.hit=null;
    }
    static void leave(EntityLeaveLevelEvent e){
        if(!(e.getLevel() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        for(var r:List.copyOf(HOLDS.values()))if(e.getEntity()==r.a||e.getEntity()==r.t)retire(r);
        for(var r:List.copyOf(LEASES.values()))if(e.getEntity()==r.a||e.getEntity()==r.t)retire(r);
        // An unloaded carrier cannot be ticked again; native persist is already masked by the shared lease.
        CARRIERS.entrySet().removeIf(x->x.getValue().t==e.getEntity());
    }
    static void tick(EntityTickEvent.Post e){
        if(!(e.getEntity() instanceof Mob a)||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        var r=HOLDS.get(a);if(r!=null&&(!continuing(r)||!r.owningHold()))retire(r);
        r=LEASES.get(a);if(r!=null&&(!leasePair(r)||r.effect!=r.t.getEffect(fragility())
            ||ScopedNightmareHybridStatus.capture(r.t,r.effect)!=r.mark))retire(r);
        if(a.getClass()==Axolotl.class||a.getClass()==Drowned.class)
            CARRIERS.entrySet().removeIf(x->x.getValue().finished&&x.getValue().t.getEffect(x.getKey().getEffect())!=x.getKey());
    }
    static void stopped(ServerStoppedEvent e){
        for(var r:List.copyOf(HOLDS.values()))if(r.w.getServer()==e.getServer())retire(r);
        for(var r:List.copyOf(LEASES.values()))if(r.w.getServer()==e.getServer())retire(r);
        CARRIERS.entrySet().removeIf(x->x.getValue().w.getServer()==e.getServer());
    }
    public static boolean begin(LivingEntity a,ManasSkillInstance i,int key,int mode,BooleanSupplier stock){
        var f=frame(a);if(f==null){
            if(a instanceof Mob m){var r=HOLDS.get(m);if(r!=null&&r.i==i&&mode==0)return false;}
            return stock.getAsBoolean();
        }
        if(f.stage!=Stage.PRESS||f.entered||f.r.i!=i||f.r.key!=key||mode!=0||!f.valid())return false;
        f.entered=true;return stock.getAsBoolean();
    }
    public static void beginRelease(LivingEntity a,ManasSkillInstance i,int key,int mode,boolean interrupt,Runnable stock){
        var f=frame(a);if(f==null){stock.run();return;}
        if(f.stage==Stage.RELEASE&&!f.entered&&f.r.i==i&&f.r.key==key&&mode==0&&interrupt&&f.valid()){
            f.entered=true;stock.run();
        }
    }
    public static Object selected(LivingEntity a,ManasSkillInstance i,Object actual,boolean press){
        var f=frame(a);if(f==null)return actual;
        if(f.stage!=(press?Stage.PRESS:Stage.RELEASE)||!f.entered||f.selected||i!=f.r.i||actual!=i||!f.valid())return null;
        f.selected=true;return actual;
    }
    public static Object releaseAge(LivingEntity a,Object actual){
        var f=frame(a);if(f==null)return actual;
        if(f.stage!=Stage.RELEASE||!f.selected||f.duration||!(actual instanceof Integer n)||n!=LAST||!f.valid())throw NO;
        f.duration=true;return actual;
    }
    public static void enroll(LivingEntity a,ManasSkill skill,int mode,int key,Runnable stock){
        var f=frame(a);if(f==null){stock.run();return;}var r=f.r;
        if(f.stage!=Stage.PRESS||!f.selected||!f.valid()||r.i.getSkill()!=skill||r.key!=key||mode!=0
            ||r.h!=null||!r.store.getHeldSkills().isEmpty())throw NO;
        stock.run();
        if(r.store.getHeldSkills().size()!=1)throw NO;
        var h=r.store.getHeldSkills().getFirst();
        if(!h.matches(skill,0,key)||h.getDuration()!=0)throw NO;
        r.h=h;
    }
    public static boolean body(LivingEntity a,ManasSkillInstance i,int n,int mode){
        var f=frame(a);
        if(f==null){
            var r=a instanceof Mob m?HOLDS.get(m):null;
            if(r!=null&&r.i==i)retire(r); // independently native body owns its own subsequent record
            return true;
        }
        if(f.stage!=Stage.HOLD||f.body||f.r.i!=i||n!=f.age||mode!=0||!f.valid())return false;
        f.body=true;return true;
    }
    public static boolean noFee(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier stock){
        var f=frame(a);if(f==null)return stock.getAsBoolean();
        if(f.stage!=Stage.HOLD||!f.body||f.free||f.r.i!=i||mode!=0||!(f.age==0||f.age==LAST)||!f.valid())throw NO;
        var ep=TensuraStorages.getExistenceFrom(a);
        if(ep==null)throw NO;
        double mp=ep.getMagicule(),ap=ep.getAura();
        if(!Double.isFinite(mp)||!Double.isFinite(ap)||mp<0D||ap<0D||stock.getAsBoolean()
            ||TensuraStorages.getExistenceFrom(a)!=ep||ep.getMagicule()!=mp||ep.getAura()!=ap||!f.valid())throw NO;
        f.free=true;return false;
    }
    public static void mastery(LivingEntity a,ManasSkill skill,ManasSkillInstance i,Runnable stock){
        var f=frame(a);if(f==null){stock.run();return;}
        if(f.stage!=Stage.HOLD||!f.body||!f.free||f.mastery||f.age!=LAST||f.r.i!=i||i.getSkill()!=skill||!f.valid())throw NO;
        f.mastery=true;stock.run();
    }
    public static <T extends Entity> List<T> roster(LivingEntity a,Level world,Class<T> cls,AABB bounds,Supplier<List<T>> stock){
        var f=frame(a);if(f==null)return stock.get();var r=f.r;
        if(f.stage!=Stage.HOLD||f.age!=LAST||!f.mastery||f.listed||world!=r.w||!LivingEntity.class.equals(cls)
            ||!a.getBoundingBox().inflate(R).equals(bounds)||!f.valid())throw NO;
        f.listed=true;
        var found=stock.get();
        if(found.size()!=1||found.getFirst()!=r.t)throw NO;
        return found;
    }
    public static boolean apply(LivingEntity t,MobEffectInstance e,Entity source,ManasSkill skill,int mode,BooleanSupplier stock){
        if(!(source instanceof LivingEntity a))return stock.getAsBoolean();
        var f=frame(a);if(f==null)return stock.getAsBoolean();var r=f.r;
        if(f.stage!=Stage.HOLD||f.age!=LAST||!f.free||!f.mastery||!f.listed||f.applied||t!=r.t
            ||skill!=r.i.getSkill()||mode!=0||!f.valid()||!e.is(fragility())||e.getDuration()!=LIFE
            ||t.hasEffect(fragility())||e.getAmplifier()!=nativeAmp(r.a,r.t)||e.getAmplifier()<0||e.getAmplifier()>3
            ||r.effect!=null)return false;
        r.amp=e.getAmplifier();r.effect=e;r.end=r.w.getGameTime()+LIFE+1L;
        CARRIERS.put(e,r);
        try{
            f.applied=ScopedNightmareHybridStatus.runSourcedTyped(r,a,t,skill,0,e,LIFE,3,()->leasePair(r),stock);
            r.mark=ScopedNightmareHybridStatus.capture(t,e);
            return f.applied&&r.mark!=null&&t.getEffect(fragility())==e;
        }finally{if(!f.applied&&t.getEffect(fragility())!=e)CARRIERS.remove(e,r);}
    }
    private static boolean original(Run r,DamageSource d){
        return d!=null&&d.is(DamageTypes.MOB_ATTACK)&&d.isDirect()&&d.getEntity()==r.a&&d.getDirectEntity()==r.a
            &&!d.is(DamageTypeTags.IS_PROJECTILE)&&!d.is(DamageTypeTags.BYPASSES_INVULNERABILITY)
            &&d instanceof TensuraDamageSource x&&x.tensura$getAbilityInstance()==null
            &&TensuraDamageHelper.isPhysicalAttack(d)&&!TensuraDamageHelper.isTensuraMagic(d);
    }
    public static boolean melee(Mob a,Entity receiver,DamageSource d,float raw,BooleanSupplier stock){
        if(CARRIERS.isEmpty()||a.getClass()!=Axolotl.class||receiver==null||receiver.getClass()!=Drowned.class
            ||MELEE.get()!=null||!Float.isFinite(raw)||raw<=0F)return stock.getAsBoolean();
        var t=(Drowned)receiver;var effect=t.getEffect(fragility());var r=CARRIERS.get(effect);
        if(r==null||r.a!=a||r.t!=t||!r.delivered||r.mark==null||!leasePair(r)||!original(r,d))return stock.getAsBoolean();
        MELEE.set(new NativeMelee(r,d));
        try{return stock.getAsBoolean();}finally{MELEE.remove();}
    }
    public static boolean incoming(LivingEntity t,DamageContainer container,BooleanSupplier stock){
        var m=MELEE.get();
        if(m==null)return stock.getAsBoolean();
        boolean first=m.container==null&&m.depth==0&&container!=null&&m.run.t==t&&m.source==container.getSource();
        if(first)m.container=container;
        ++m.depth;
        try{
            boolean canceled=stock.getAsBoolean();
            if(first)m.canceled=canceled;
            return canceled;
        }finally{--m.depth;}
    }
    public static <T> T pressure(LivingDamageEvent.Pre pre,LivingEntity t,DamageSource d,Changeable<Float> b,Supplier<T> stock){
        var m=MELEE.get();
        if(m==null||m.scope||m.received||m.canceled||m.depth!=0||m.container==null||pre.getContainer()!=m.container
            ||pre.getEntity()!=t||m.run.t!=t||m.source!=d||pre.getSource()!=d||b==null
            ||b.get()==null||b.get().floatValue()!=pre.getNewDamage())return stock.get();
        m.received=true;m.scope=true;m.box=b;
        try{return stock.get();}finally{m.scope=false;m.box=null;}
    }
    /** Only the exact native Fragility amount writer is scoped; foreign effects and all unrelated damage are untouched. */
    public static void amplify(LivingEntity t,DamageSource d,Changeable<?> amount,Object after,Runnable stock){
        if(CARRIERS.isEmpty()){stock.run();return;}
        var e=t.getEffect(fragility());var r=CARRIERS.get(e);
        if(r==null||r.t!=t){stock.run();return;}
        var nativeMark=ScopedNightmareHybridStatus.capture(t,e);
        if(r.mark!=null&&nativeMark==null){
            // Shared native merge adopted a genuine foreign replacement in this same instance identity.
            CARRIERS.remove(e,r);stock.run();return;
        }
        var m=MELEE.get();
        if(m==null||m.run!=r||m.source!=d||!m.scope||m.box!=amount||!r.delivered||r.mark==null||nativeMark!=r.mark||!leasePair(r)||!ScopedNightmareHybridStatus.mayTick(r.mark,t)
            ||r.writing||!original(r,d)||!(amount.get() instanceof Float raw)||!(after instanceof Float out)
            ||!Float.isFinite(raw)||!Float.isFinite(out)||raw<=0F||out!=raw*(1F+.2F*(r.amp+1))||out<=raw||t.getHealth()<=out)return;
        r.writing=true;
        try{
            stock.run();if(Objects.equals(amount.get(),out)){r.hit=d;r.damageTick=r.w.getGameTime();r.hp=t.getHealth();}
        }finally{r.writing=false;}
    }
    static void damage(LivingDamageEvent.Post e){
        if(CARRIERS.isEmpty())return;
        var t=e.getEntity();var effect=t.getEffect(fragility());var r=CARRIERS.get(effect);
        var frame=MELEE.get();
        if(r==null||frame==null||!frame.received||frame.canceled||frame.run!=r||frame.source!=e.getSource()||r.t!=t||r.hit!=e.getSource()||r.damageTick!=r.w.getGameTime())return;
        r.hit=null;
        if(!r.reported&&leasePair(r)&&ScopedNightmareHybridStatus.capture(t,effect)==r.mark
            &&Float.isFinite(e.getNewDamage())&&e.getNewDamage()>0F&&t.getHealth()<r.hp){
            r.reported=true;Combat.directControlOutcome(r.a,r.t,r.i,true);
        }
    }
}
