package dev.tensura.aci;

import com.github.hvnbael.trnightmare.ability.skill.unique.PatienceSkill;
import com.github.hvnbael.trnightmare.config.ability.skill.PatienceConfig;
import dev.tensura.aci.mixin.ScopedPatienceFortitudeMixins.Access;
import io.github.manasmods.manascore.skill.api.ManasSkill;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.manascore.skill.impl.SkillStorage;
import io.github.manasmods.manascore.skill.impl.TickingSkill;
import io.github.manasmods.tensura.damage.TensuraDamageHelper;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.storage.ability.AbilitySlot;
import io.github.manasmods.tensura.storage.ep.IExistence;
import java.util.*;
import java.util.function.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/** Exact Nightmare Patience mode 0: actual rooted hold, original physical mitigation, and native Aura pulses. */
public enum ScopedPatienceFortitude implements AciApi.Adapter {
    INPUT;
    public static final String TYPE="com.github.hvnbael.trnightmare.ability.skill.unique.PatienceSkill";
    public static final String HELPER="com.github.hvnbael.trnightmare.ability.skill.unique.PatienceHelper";
    public interface Woven {}
    private static final ResourceLocation ID=ResourceLocation.parse("trnightmare:patience");
    private static final ResourceLocation ROOT=ResourceLocation.parse("trnightmare:patience_fortitude");
    private static final double CUT=.4D, RESTORE=.01D, DIST=4D;
    private static final int LAST=40;
    private static final IdentityHashMap<Mob,Run> RUNS=new IdentityHashMap<>();
    private static final ThreadLocal<Frame> INPUTS=new ThreadLocal<>();
    private static final Decline STOP=new Decline();
    private static final class Decline extends RuntimeException { Decline(){super(null,null,false,false);} }
    private static final class Pins {
        static final boolean EXACT=OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11);
    }
    private enum Phase { PRESS,HOLD,RELEASE }
    private static final class Run {
        final Mob a,t; final ManasSkillInstance i; final SkillStorage book;
        final ServerLevel w; final AttributeInstance speed,jump,maxAura;
        final int key,preset; final long start;
        TickingSkill held; Long expiry;
        AttributeModifier slow,low;
        int n=-1, pulses, hits; long last=-1L, hitTick=-1L;
        DamageSource hit; DamageContainer hitContainer; float health,reduced;
        boolean ended,hitAccepted;
        Run(Mob a,Mob t,ManasSkillInstance i,SkillStorage book,int key){
            this.a=a;this.t=t;this.i=i;this.book=book;this.key=key;
            w=(ServerLevel)a.level();start=w.getGameTime();preset=TensuraStorages.getAbilityFrom(a).getActivePreset();
            speed=a.getAttribute(Attributes.MOVEMENT_SPEED);jump=a.getAttribute(Attributes.JUMP_STRENGTH);
            maxAura=a.getAttribute(TensuraAttributes.MAX_AURA);
        }
        AbilitySlot slot(){
            var slots=TensuraStorages.getAbilityFrom(a);
            if(slots==null||slots.getActivePreset()!=preset||!slots.isAbilityInActivePreset(key,i.getSkill(),0))return null;
            var list=slots.getAbilitySlots(preset);return key>=0&&key<list.size()?list.get(key):null;
        }
        boolean haveHeld(){
            return held!=null&&book.getHeldSkills().size()==1&&book.getHeldSkills().getFirst()==held;
        }
        boolean ownsMap(){
            return expiry!=null&&Access.aci$fortitude().get(a.getUUID())==expiry;
        }
        boolean ownsRoots(){
            return slow!=null&&low!=null&&a.getAttribute(Attributes.MOVEMENT_SPEED)==speed
                &&a.getAttribute(Attributes.JUMP_STRENGTH)==jump&&speed.getModifier(ROOT)==slow&&jump.getModifier(ROOT)==low;
        }
    }
    private static final class Frame {
        final Run r; final Phase phase; final int tick; final AbilitySlot slot;
        boolean dispatched,selected,duration,entered,inHelper,published,motion,aura,mastery,removed;
        Frame(Run r,Phase phase,int tick){this.r=r;this.phase=phase;this.tick=tick;slot=r.slot();}
        boolean valid(){
            return slot!=null&&r.slot()==slot&&live(r)&&(phase==Phase.PRESS||r.haveHeld());
        }
    }
    static boolean matches(ManasSkillInstance i){
        if(!Settings.enabled||!Settings.verifiedDefaults||!Settings.nightmaresMagic||!Settings.scopedPatienceFortitude
            ||Settings.legacyNativeAdapters||!VerifiedLanes.pinnedCore()||!StockCastOwnership.pinnedPair()||!Pins.EXACT
            ||i==null||!ID.equals(i.getSkillId())||!(i.getSkill() instanceof Woven)||i.getSkill().getClass()!=PatienceSkill.class
            ||i.getModes()!=1)return false;
        var cfg=PatienceConfig.get();
        return cfg!=null&&cfg.tenCommandmentOnly&&cfg.fortitudeReduction==CUT&&cfg.fortitudeAuraPerSecond==RESTORE;
    }
    private static boolean pair(Mob a,Mob t,ManasSkillInstance i){
        if(a==null||t==null||a.getClass()!=GoblinEntity.class||t.getClass()!=Zombie.class||!matches(i)
            ||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()||w.getGameTime()<128L||t.level()!=w
            ||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t||a.isRemoved()||t.isRemoved()
            ||!ScopedNightmareSlotReactions.ordinary(a,t)||!Combat.eligibleBaseDelayedAttack(a,t)||!Combat.ordinaryMovementMob(a)
            ||Combat.operatorDisabled(a)||StockCastOwnership.blocksAci(t)||SpellcraftPriority.blocks(a)||a.isBaby()||t.isBaby()
            ||a.isInLiquid()||t.isInLiquid()||a.isPassenger()||a.isVehicle()||t.isPassenger()||t.isVehicle()
            ||a.isSleeping()||t.isSleeping()||a.isUsingItem()||t.isUsingItem()||a.isShiftKeyDown()||t.isShiftKeyDown()
            ||a.isInvulnerable()||t.isInvulnerable()||a.hasInfiniteMaterials()||t.hasInfiniteMaterials()
            ||a.distanceToSqr(t)>DIST*DIST||!a.hasLineOfSight(t)||!t.hasLineOfSight(a)
            ||w.getNearestPlayer(a,48D)!=null||w.getNearestPlayer(t,48D)!=null
            ||!io.github.manasmods.manascore.race.api.RaceAPI.getRaceFrom(a).getRace()
                .map(r->r.getRace()==com.github.hvnbael.trnightmare.registry.NeoNightmareRaces.TEN_COMMANDMENT.get()).orElse(false)||i.isToggled()||i.isSubInstance()||i.isTemporarySkill()||i.shouldRemove()
            ||!Double.isFinite(i.getMastery())||i.getMastery()<0D||i.isMastered(a)||i.getMastery()+8D>=i.getMaxMastery()
            ||i.onCoolDown(0)||!i.canInteractSkill(a)||!i.canActivateSkill(a,0))return false;
        for(var s:EquipmentSlot.values())if(!t.getItemBySlot(s).isEmpty())return false;
        var book=SkillAPI.getSkillsFrom(a);var skill=(PatienceSkill)i.getSkill();
        return book!=null&&i.getOwningStorage()==book&&book.getSkill(ID).orElse(null)==i
            &&skill.getMagiculeCost(a,i,0)==0D&&skill.getAuraCost(a,i,0)==0D
            &&!Access.aci$domains().contains(a.getUUID());
    }
    private static boolean start(Mob a,Mob t,ManasSkillInstance i){
        if(!pair(a,t,i)||!a.onGround()||!t.onGround()||!t.isWithinMeleeAttackRange(a)
            ||a.getHealth()<=6F||!Float.isFinite(a.getHealth())||a.getAbsorptionAmount()!=0F
            ||Access.aci$fortitude().containsKey(a.getUUID())||RUNS.size()>=12||RUNS.containsKey(a))return false;
        var speed=a.getAttribute(Attributes.MOVEMENT_SPEED);var jump=a.getAttribute(Attributes.JUMP_STRENGTH);
        var max=a.getAttribute(TensuraAttributes.MAX_AURA);var ep=TensuraStorages.getExistenceFrom(a);
        return speed!=null&&jump!=null&&speed.getModifier(ROOT)==null&&jump.getModifier(ROOT)==null&&max!=null
            &&Double.isFinite(max.getValue())&&max.getValue()>0D&&ep!=null&&Double.isFinite(ep.getAura())
            &&ep.getAura()>=0D&&ep.getAura()<=max.getValue()*.985D;
    }
    private static boolean live(Run r){
        return r!=null&&!r.ended&&RUNS.get(r.a)==r&&r.a.level()==r.w&&r.t.level()==r.w
            &&SkillAPI.getSkillsFrom(r.a)==r.book&&r.w.getGameTime()-r.start<=LAST+4L&&pair(r.a,r.t,r.i);
    }
    private static Frame frame(LivingEntity a){
        var f=INPUTS.get();return f!=null&&f.r.a==a?f:null;
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        var ongoing=RUNS.get(a);var pre=frame(a);
        if(ongoing!=null){
            return pre!=null&&pre.r==ongoing&&pre.phase==Phase.PRESS&&pre.dispatched&&pre.selected&&ongoing.i==i
                &&ongoing.held==null&&ongoing.book.getHeldSkills().isEmpty()&&pre.valid();
        }
        return a.getTarget() instanceof Mob t&&start(a,t,i);
    }
    @Override public AciApi.Role role(){return AciApi.Role.BUFF;}
    @Override public int mode(){return 0;}
    @Override public double priority(){return 72D;}
    @Override public int castTicks(Mob a,ManasSkillInstance i){return LAST+1;}
    @Override public double range(Mob a,ManasSkillInstance i){return DIST;}
    @Override public LivingEntity select(Mob a,ManasSkillInstance i){return a;}
    @Override public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return a==t&&candidate(a,i);}
    public static boolean canStart(Mob a,ManasSkillInstance i){return candidate(a,i);}

    static boolean press(Mob a,ManasSkillInstance i,int key,BooleanSupplier stock){
        if(INPUTS.get()!=null||!(a.getTarget() instanceof Mob t)||!start(a,t,i)||TensuraStorages.getAbilityFrom(a)==null)return false;
        var book=SkillAPI.getSkillsFrom(a);if(book==null||!book.getHeldSkills().isEmpty())return false;
        var r=new Run(a,t,i,book,key);var f=new Frame(r,Phase.PRESS,-1);if(f.slot==null)return false;
        RUNS.put(a,r);INPUTS.set(f);boolean activated=false;
        try{
            if(!stock.getAsBoolean()||!f.selected||!f.dispatched||!f.valid()||!r.haveHeld()||r.held.getDuration()!=0)return false;
            activated=true;return true;
        }catch(Decline denied){return false;}
        finally{
            INPUTS.remove();
            if(!activated){
                finish(r);
                if(r.held!=null)book.getHeldSkills().removeIf(h->h==r.held);
            }
        }
    }
    static boolean hold(Mob a,ManasSkillInstance i,TickingSkill h,int key,int n,BooleanSupplier stock,Runnable release){
        var r=RUNS.get(a);
        if(INPUTS.get()!=null||!live(r)||r.i!=i||r.held!=h||r.key!=key||!r.haveHeld()||n!=r.n+1||n>LAST
            ||r.last>=r.w.getGameTime()||n!=0&&(!r.ownsMap()||!r.ownsRoots()
            ||r.w.getGameTime()!=r.last+1L||r.w.getGameTime()>r.expiry))return false;
        var f=new Frame(r,Phase.HOLD,n);if(!f.valid())return false;
        INPUTS.set(f);
        try{
            if(!stock.getAsBoolean()||!f.entered||!f.valid()||!f.published||!f.motion||!r.ownsMap()||!r.ownsRoots()
                ||f.aura!=(n==20||n==LAST)||f.mastery!=(n==LAST))return false;
            r.n=n;r.last=r.w.getGameTime();
            if(n<LAST)return true;
            var close=new Frame(r,Phase.RELEASE,n);INPUTS.set(close);
            release.run();
            if(close.removed&&close.entered&&r.hits>0&&r.pulses==2&&r.expiry==null
                &&r.speed.getModifier(ROOT)!=r.slow&&r.jump.getModifier(ROOT)!=r.low)
                Combat.directControlOutcome(a,r.t,i,true);
            return false;
        }catch(Decline denied){return false;}
        finally{INPUTS.remove();}
    }
    private static void finish(Run r){
        if(r==null||r.ended)return;
        r.ended=true;RUNS.remove(r.a,r);
        if(r.expiry!=null){
            Long owned=r.expiry;
            Access.aci$fortitude().computeIfPresent(r.a.getUUID(),(k,cur)->cur==owned?null:cur);
        }
        if(r.slow!=null&&r.a.getAttribute(Attributes.MOVEMENT_SPEED)==r.speed&&r.speed.getModifier(ROOT)==r.slow)
            r.speed.removeModifier(ROOT);
        if(r.low!=null&&r.a.getAttribute(Attributes.JUMP_STRENGTH)==r.jump&&r.jump.getModifier(ROOT)==r.low)
            r.jump.removeModifier(ROOT);
        clearHit(r);
    }
    private static void clearHit(Run r){r.hit=null;r.hitContainer=null;r.hitAccepted=false;}
    static void finish(Mob a){finish(RUNS.get(a));}
    static void tick(EntityTickEvent.Post e){
        if(!(e.getEntity() instanceof Mob a)||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        var r=RUNS.get(a); if(r==null)return;
        if(!live(r)||!r.haveHeld()||r.expiry!=null&&(!r.ownsMap()||!r.ownsRoots()||w.getGameTime()>r.expiry))finish(r);
        if(r.hit!=null&&r.hitTick!=w.getGameTime())clearHit(r);
    }
    static void leave(EntityLeaveLevelEvent e){
        if(!(e.getLevel() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        for(var r:List.copyOf(RUNS.values()))if(e.getEntity()==r.a||e.getEntity()==r.t)finish(r);
    }
    static void stopped(ServerStoppedEvent e){
        for(var r:List.copyOf(RUNS.values()))if(r.w.getServer()==e.getServer())finish(r);
    }

    public static boolean dispatch(LivingEntity a,ManasSkillInstance i,int key,int mode,BooleanSupplier stock){
        var f=frame(a);
        if(f==null){
            if(a instanceof Mob m){var r=RUNS.get(m);if(r!=null&&r.i==i&&mode==0)return false;}
            return stock.getAsBoolean();
        }
        if(f.phase!=Phase.PRESS||f.dispatched||f.r.i!=i||f.r.key!=key||mode!=0||!f.valid())return false;
        f.dispatched=true;return stock.getAsBoolean();
    }
    public static void dispatchRelease(LivingEntity a,ManasSkillInstance i,int key,int mode,boolean interrupt,Runnable stock){
        var f=frame(a);
        if(f==null){stock.run();return;}
        if(f.phase!=Phase.RELEASE||f.dispatched||f.r.i!=i||f.r.key!=key||mode!=0||!interrupt
            ||!f.valid()||!f.r.ownsMap()||!f.r.ownsRoots())return;
        f.dispatched=true;stock.run();
    }
    public static Object selected(LivingEntity a,ManasSkillInstance requested,Object actual,boolean press){
        var f=frame(a);if(f==null)return actual;
        if(!f.dispatched||f.selected||requested!=f.r.i||actual!=requested
            ||f.phase!=(press?Phase.PRESS:Phase.RELEASE)||!f.valid())return null;
        f.selected=true;return actual;
    }
    public static Object releaseDuration(LivingEntity a,Object actual){
        var f=frame(a);if(f==null)return actual;
        if(f.phase!=Phase.RELEASE||!f.selected||f.duration||!(actual instanceof Integer k)||k!=f.tick||!f.valid())throw STOP;
        f.duration=true;return actual;
    }
    public static void createHeld(LivingEntity a,ManasSkill skill,int key,int mode,Runnable stock){
        var f=frame(a);if(f==null){stock.run();return;}var r=f.r;
        if(f.phase!=Phase.PRESS||!f.selected||!f.valid()||r.i.getSkill()!=skill||r.key!=key||mode!=0
            ||r.held!=null||!r.book.getHeldSkills().isEmpty())throw STOP;
        stock.run();
        if(r.book.getHeldSkills().size()!=1)throw STOP;
        var h=r.book.getHeldSkills().getFirst();
        if(h.getDuration()!=0||!h.matches(skill,0,key))throw STOP;
        r.held=h;
    }
    public static boolean nativeHeld(LivingEntity a,ManasSkillInstance i,int n,int m){
        var f=frame(a);
        if(f==null){
            if(a instanceof Mob x){var r=RUNS.get(x);if(r!=null&&r.i==i)finish(r);}
            return true;
        }
        if(f.phase!=Phase.HOLD||f.entered||f.r.i!=i||n!=f.tick||m!=0||!f.valid())return false;
        f.entered=true;return true;
    }
    public static boolean nativeRelease(LivingEntity a,ManasSkillInstance i,int n,int key,int m){
        var f=frame(a);if(f==null)return true;
        if(f.phase!=Phase.RELEASE||!f.duration||f.entered||f.r.i!=i||n!=f.tick||key!=f.r.key||m!=0||!f.valid())return false;
        f.entered=true;return true;
    }
    public static void enterHelper(LivingEntity a,int n,Runnable stock){
        var f=frame(a);
        if(f==null){if(a instanceof Mob x){var r=RUNS.get(x);if(r!=null)finish(r);}stock.run();return;}
        if(f.phase!=Phase.HOLD||!f.entered||f.inHelper||f.published||n!=f.tick||!f.valid())throw STOP;
        f.inHelper=true;try{stock.run();}finally{f.inHelper=false;}
    }
    public static void endHelper(LivingEntity a,Runnable stock){
        var f=frame(a);
        if(f==null){
            if(a instanceof Mob x){
                var r=RUNS.get(x);
                if(r!=null){
                    boolean ours=r.ownsMap()||r.expiry!=null&&!Access.aci$fortitude().containsKey(a.getUUID());
                    finish(r);
                    if(ours)return; // It is our interrupted lease; don't call native by-id root removal on a foreign replacement.
                }
            }
            stock.run();return;
        }
        if(f.phase!=Phase.RELEASE||!f.entered||f.inHelper||f.removed||!f.valid()||!f.r.ownsMap()||!f.r.ownsRoots())throw STOP;
        f.inHelper=true;try{stock.run();}finally{f.inHelper=false;}
    }
    public static void expiryRoot(LivingEntity a,boolean on,Map.Entry<?,?> expired,Runnable stock){
        if(!on&&a instanceof Mob x){
            var r=RUNS.get(x);
            // The pinned iterator has already removed this exact expired entry. The stored entry still carries its Long.
            if(r!=null&&expired!=null&&r.expiry!=null&&a.getUUID().equals(expired.getKey())&&expired.getValue()==r.expiry){
                finish(r);return;
            }
        }
        stock.run();
    }
    public static Object put(LivingEntity a,Map<?,?> map,Object key,Object value,Supplier<Object> stock){
        var f=frame(a);if(f==null)return stock.get();var r=f.r;
        if(f.phase!=Phase.HOLD||!f.inHelper||f.published||!f.valid()||map!=Access.aci$fortitude()||!r.a.getUUID().equals(key)
            ||!(value instanceof Long next)||next!=r.w.getGameTime()+3L||map.get(key)!=r.expiry)throw STOP;
        Object old=stock.get();
        if(old!=r.expiry||map.get(key)!=next)throw STOP;
        r.expiry=next;f.published=true;return old;
    }
    public static Object remove(LivingEntity a,Map<?,?> map,Object key,Supplier<Object> stock){
        var f=frame(a);if(f==null)return stock.get();var r=f.r;
        if(f.phase!=Phase.RELEASE||!f.inHelper||f.removed||!f.valid()||map!=Access.aci$fortitude()||!r.a.getUUID().equals(key)
            ||!r.ownsMap()||!r.ownsRoots())throw STOP;
        Object old=stock.get();if(old!=r.expiry||map.containsKey(key))throw STOP;
        r.expiry=null;f.removed=true;return old;
    }
    public static void addRoot(LivingEntity a,AttributeInstance attr,AttributeModifier m,Runnable stock){
        var f=frame(a);if(f==null){stock.run();return;}var r=f.r;
        if(f.phase!=Phase.HOLD||!f.inHelper||!f.published||!f.valid()||!r.ownsMap()||f.tick!=0
            ||!ROOT.equals(m.id())||m.amount()!=-1D||m.operation()!=AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL
            ||attr.getModifier(ROOT)!=null||!(attr==r.speed&&r.slow==null||attr==r.jump&&r.low==null))throw STOP;
        // Retain the exact constructor object before the write, so an interrupted call can remove only this one.
        if(attr==r.speed)r.slow=m;else r.low=m;
        stock.run();if(attr.getModifier(ROOT)!=m)throw STOP;
    }
    public static boolean removeRoot(LivingEntity a,AttributeInstance attr,ResourceLocation id,BooleanSupplier stock){
        var f=frame(a);if(f==null)return stock.getAsBoolean();var r=f.r;
        if(f.phase!=Phase.RELEASE||!f.inHelper||!f.removed||!f.valid()||!ROOT.equals(id))return false;
        var m=attr==r.speed?r.slow:attr==r.jump?r.low:null;
        return m!=null&&attr.getModifier(ROOT)==m&&stock.getAsBoolean();
    }
    public static void motion(LivingEntity a,double x,double y,double z,Runnable stock){
        var f=frame(a);if(f==null){stock.run();return;}
        if(f.phase!=Phase.HOLD||!f.inHelper||!f.published||f.motion||!f.valid()||!f.r.ownsMap()||!f.r.ownsRoots()
            ||x!=0D||z!=0D||!Double.isFinite(y)||y!=Math.min(0D,a.getDeltaMovement().y))throw STOP;
        stock.run();Vec3 after=a.getDeltaMovement();f.motion=after.x==x&&after.y==y&&after.z==z;
        if(!f.motion)throw STOP;
    }
    public static void aura(LivingEntity a,IExistence ep,double value,Runnable stock){
        var f=frame(a);if(f==null){stock.run();return;}var r=f.r;
        double prior=ep.getAura(),max=r.maxAura.getValue();
        if(f.phase!=Phase.HOLD||!f.inHelper||!f.motion||f.aura||!(f.tick==20||f.tick==LAST)||!f.valid()
            ||!r.ownsMap()||!r.ownsRoots()||TensuraStorages.getExistenceFrom(a)!=ep
            ||r.a.getAttribute(TensuraAttributes.MAX_AURA)!=r.maxAura||!Double.isFinite(prior)||!Double.isFinite(max)
            ||max<=0D||prior<0D||prior>max||value!=Math.min(max,prior+max*RESTORE))throw STOP;
        stock.run();if(ep.getAura()!=value)throw STOP;
        f.aura=true;r.pulses++;
    }
    public static void mastery(LivingEntity a,ManasSkillInstance i,Runnable stock){
        var f=frame(a);if(f==null){stock.run();return;}var r=f.r;
        if(f.phase!=Phase.HOLD||f.inHelper||!f.aura||f.mastery||f.tick!=LAST||r.i!=i||!f.valid()
            ||!r.ownsMap()||!r.ownsRoots())throw STOP;
        f.mastery=true;stock.run();
    }
    private static boolean original(Run r,DamageSource d){
        return d!=null&&d.is(DamageTypes.MOB_ATTACK)&&d.isDirect()&&d.getEntity()==r.t&&d.getDirectEntity()==r.t
            &&!d.is(DamageTypeTags.IS_PROJECTILE)&&!d.is(DamageTypeTags.BYPASSES_INVULNERABILITY)
            &&d instanceof TensuraDamageSource x&&x.tensura$getAbilityInstance()==null
            &&TensuraDamageHelper.isPhysicalAttack(d)&&!TensuraDamageHelper.isTensuraMagic(d);
    }
    public static void reduce(LivingIncomingDamageEvent e,float after,DoubleConsumer stock){
        if(!(e.getEntity() instanceof Mob a)){stock.accept(after);return;}
        var r=RUNS.get(a);
        if(r==null||!r.ownsMap()){stock.accept(after);return;} // a different native provider's lease is not ours
        float before=e.getAmount();var d=e.getSource();
        if(r.n<0||!live(r)||!r.ownsRoots()||!r.haveHeld()||r.w.getGameTime()>r.expiry||e.isCanceled()
            ||!original(r,d)||!Float.isFinite(before)||before<=0F||after!=(float)((double)before*(1D-CUT))
            ||!Float.isFinite(after)||after<=0F||after>=before)return;
        stock.accept(after);
        if(e.getAmount()==after&&!e.isCanceled()){
            r.hit=d;r.hitContainer=e.getContainer();r.hitTick=r.w.getGameTime();r.health=a.getHealth();
            r.reduced=after;r.hitAccepted=false;
        }
    }
    /** Called after the actual NeoForge incoming bus returns but before LivingEntity reads its container. */
    public static void incomingComplete(LivingEntity a,DamageContainer exact,boolean canceled){
        if(!(a instanceof Mob m))return;
        var r=RUNS.get(m);
        if(r==null||r.hit==null||r.hitContainer!=exact||r.hit!=exact.getSource()||r.hitTick!=r.w.getGameTime())return;
        if(canceled||exact.getNewDamage()!=r.reduced||!live(r)||!r.ownsMap()||!r.ownsRoots()){
            clearHit(r);return;
        }
        r.hitAccepted=true;
    }
    static void damage(LivingDamageEvent.Post e){
        if(!(e.getEntity() instanceof Mob a))return;
        var r=RUNS.get(a);
        if(r==null||r.hit==null||r.hit!=e.getSource()||r.hitTick!=r.w.getGameTime())return;
        boolean accepted=r.hitAccepted;clearHit(r);
        if(accepted&&live(r)&&r.ownsMap()&&r.ownsRoots()&&original(r,e.getSource())&&Float.isFinite(e.getNewDamage())
            &&e.getNewDamage()>0F&&a.getHealth()<r.health)r.hits++;
    }
}
