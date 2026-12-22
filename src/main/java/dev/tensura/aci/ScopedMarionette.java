package dev.tensura.aci;

import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.manascore.skill.impl.TickingSkill;
import io.github.manasmods.tensura.ability.SkillUtils;
import io.github.manasmods.tensura.ability.magic.aspectual.mental.DemonMarionetteMagic;
import io.github.manasmods.tensura.config.ability.magic.AspectualMagicConfig;
import io.github.manasmods.tensura.effect.template.TensuraMobEffectInstance;
import io.github.manasmods.tensura.entity.magic.field.MarionetteLines;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.race.RaceUtils;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import io.github.manasmods.tensura.registry.magic.AspectualMagics;
import io.github.manasmods.tensura.registry.skill.ResistanceSkills;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.storage.ep.IExistence;
import io.github.manasmods.tensura.util.EnergyHelper;
import io.github.manasmods.tensura.util.ObjectSelectionHelper;
import io.github.manasmods.tensura.util.SubordinateHelper;
import java.lang.ref.WeakReference;
import java.util.*;
import java.util.function.*;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

public enum ScopedMarionette implements AciApi.Adapter {
    INPUT;
    public interface Hook {}
    private static final ResourceLocation ID=ResourceLocation.parse("tensura:demon_marionette"),DEMON=ResourceLocation.parse("tensura:demon_dominate");
    private static final String FIELD="FieldID",MARK="tensura_aci_native_marionette_v1";
    private static final int CAST=200,LIFE=25,BEAT=10,SLOW=15,AMP=4,CONTROL=12000;
    private static final double MP=100000D,RAY=20D,EP=400000D,RESISTED=100000D;
    private static final class Pack {
        static final boolean EXACT=VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()
            &&OfflinePackProjectileProfile.matchesManifest("/aci/profiles/skeleton-250.sha256",68);
    }
    private static final class Declined extends RuntimeException{Declined(){super(null,null,false,false);}}
    private enum Phase { PRESS,HOLD,RELEASE }
    private static final class Session {
        final WeakReference<Mob> a,t;
        final WeakReference<ManasSkillInstance> i;
        final ServerLevel w;
        final int key;
        final long started;
        final CompoundTag local=new CompoundTag();
        TickingSkill held;
        WeakReference<MarionetteLines> body;
        WeakReference<MobEffectInstance> slow,mind;
        Vec3 last;
        int clock=-1;
        long heldAt=-1,releasedAt=-1;
        boolean armed,revoked,committed;
        Session(Mob a,Mob t,ManasSkillInstance i,int key){
            this.a=new WeakReference<>(a);this.t=new WeakReference<>(t);this.i=new WeakReference<>(i);
            w=(ServerLevel)a.level();started=w.getGameTime();this.key=key;
        }
        MarionetteLines body(){return body==null?null:body.get();}
        MobEffectInstance mind(){return mind==null?null:mind.get();}
        boolean held(){
            var a=this.a.get();var i=this.i.get();var book=a==null?null:SkillAPI.getSkillsFrom(a);
            return i!=null&&held!=null&&book!=null&&book.getHeldSkills().size()==1&&book.getHeldSkills().contains(held)
                &&held.matches(i.getSkill(),0,key);
        }
        boolean slot(){
            var a=this.a.get();var i=this.i.get();var slots=a==null?null:TensuraStorages.getAbilityFrom(a);
            return i!=null&&slots!=null&&slots.isAbilityInActivePreset(key,i.getSkill(),0);
        }
        boolean engaged(){
            var a=this.a.get();var t=this.t.get();var i=this.i.get();
            return !revoked&&a!=null&&t!=null&&i!=null&&a.level()==w&&w.getGameTime()-started<=CAST+8
                &&hostile(a,t,i);
        }
        boolean custody(){
            var a=this.a.get();var t=this.t.get();var i=this.i.get();var e=t==null?null:TensuraStorages.getExistenceFrom(t);var effect=mind();
            return !revoked&&a!=null&&t!=null&&i!=null&&same(a,t,i,w)&&e!=null&&effect!=null&&t.getEffect(control())==effect
                &&attributed(effect,a,i.getSkill())&&e.getPermanentOwner()==null&&e.getSummoner()==null
                &&a.getUUID().equals(e.getTemporaryOwner())&&SubordinateHelper.isSubordinate(a,t);
        }
    }
    private static final class Frame {
        final Session s;final Phase phase;final int n;
        Vec3 anchor;
        boolean entered,factory,zeroFee,bound,snapped,synced,aged,dominate,attempted,paid,installed,owned,clearing,targetCleared;
        Frame(Session s,Phase p,int n){this.s=s;phase=p;this.n=n;}
    }
    private static final ThreadLocal<Frame> FRAME=new ThreadLocal<>();
    private static final WeakHashMap<Mob,Session> HOLDS=new WeakHashMap<>();
    private static final WeakHashMap<MarionetteLines,Session> FIELDS=new WeakHashMap<>();
    private static final WeakHashMap<Session,Boolean> RESIDUE=new WeakHashMap<>();
    private static final WeakHashMap<Mob,Long> NEXT=new WeakHashMap<>();

    static ScopedMarionette adapter(ManasSkillInstance i){
        return Settings.enabled&&Settings.verifiedDefaults&&Settings.scopedMarionette&&!Settings.legacyNativeAdapters&&Pack.EXACT
            &&i!=null&&ID.equals(i.getSkillId())&&i.getModes()==1&&i.getSkill().getClass()==DemonMarionetteMagic.class
            &&i.getSkill() instanceof Hook?INPUT:null;
    }
    private static Holder<MobEffect> slow(){return TensuraMobEffects.getReference(TensuraMobEffects.MOVEMENT_INTERFERENCE);}
    private static Holder<MobEffect> control(){return TensuraMobEffects.getReference(TensuraMobEffects.MIND_CONTROL);}
    private static boolean finite(Vec3 v){return Double.isFinite(v.x)&&Double.isFinite(v.y)&&Double.isFinite(v.z);}
    private static boolean finite(AABB b){return finite(new Vec3(b.minX,b.minY,b.minZ))&&finite(new Vec3(b.maxX,b.maxY,b.maxZ));}
    private static boolean loaded(ServerLevel w,AABB b){
        return finite(b)&&b.minY>=w.getMinBuildHeight()&&b.maxY<w.getMaxBuildHeight()&&w.getWorldBorder().isWithinBounds(b)
            &&w.hasChunksAt(BlockPos.containing(b.minX,b.minY,b.minZ),BlockPos.containing(b.maxX,b.maxY,b.maxZ));
    }
    private static boolean config(DemonMarionetteMagic m,Mob a,ManasSkillInstance i){
        var cfg=ConfigRegistry.getConfig(AspectualMagicConfig.class);var c=cfg==null?null:cfg.DemonMarionette;
        return c!=null&&c.castTime==CAST&&c.magiculeCost==MP&&c.range==RAY&&c.epRequirement==EP
            &&c.resistedRequirement==RESISTED&&c.slowLevel==AMP+1&&c.controlDuration==CONTROL&&c.controlDurationMastered==-1
            &&m.getCastingTime(i,a)==CAST&&m.getAuraCost(a,i,0)==0D&&m.getMagiculeCost(a,i,0)==MP;
    }
    private static boolean same(Mob a,Mob t,ManasSkillInstance i,ServerLevel w){
        if(adapter(i)==null||a.getClass()!=GoblinEntity.class||t.getClass()!=Zombie.class||a.level()!=w||t.level()!=w
            ||!w.getServer().isSameThread()||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t
            ||!a.isAlive()||!t.isAlive()||a.isBaby()||t.isBaby()||a.isNoAi()||t.isNoAi()||a.isPassenger()||a.isVehicle()
            ||t.isPassenger()||t.isVehicle()||a.isUsingItem()||a.isSleeping()||a.isShiftKeyDown()||a.isInLiquid()||t.isInLiquid()
            ||a.hasInfiniteMaterials()||t.isInvulnerable()||!t.isPickable()||RaceUtils.isSpiritual(t)||StockCastOwnership.blocksAci(a)
            ||NativeOrigins.changing(a)||NativeOrigins.changing(t)||SerpentLance.summoned(a)||SerpentLance.summoned(t)
            ||!NativeOwnership.confirmedUnowned(a)||w.getNearestPlayer(a,48)!=null||w.getNearestPlayer(t,48)!=null
            ||!loaded(w,new AABB(a.getEyePosition(),t.getEyePosition()).inflate(2D))
            ||i.isTemporarySkill()||i.isSubInstance()||i.shouldRemove()||!Double.isFinite(i.getMastery())||i.getMastery()<0)return false;
        var book=SkillAPI.getSkillsFrom(a);var prerequisite=AspectualMagics.DEMON_DOMINATE.get();
        var parent=book==null?null:book.getSkill(DEMON).orElse(null);
        return book!=null&&book.getSkill(ID).orElse(null)==i&&parent!=null&&parent.getSkill()==prerequisite
            &&!parent.isTemporarySkill()&&!parent.isSubInstance()&&!parent.shouldRemove()&&parent.isMastered(a);
    }
    private static double cap(Mob t){return SkillUtils.isSkillToggled(t,ResistanceSkills.SPIRITUAL_ATTACK_RESISTANCE.get())?RESISTED:EP;}
    private static boolean hostile(Mob a,Mob t,ManasSkillInstance i){
        if(!(a.level() instanceof ServerLevel w)||!same(a,t,i,w)||a.getTarget()!=t||t.getTarget()!=a
            ||!NativeOwnership.confirmedUnowned(t)||!NativeOwnership.singleOwnerLane(a,t,null)
            ||a.distanceToSqr(t)<4D||a.distanceToSqr(t)>RAY*RAY||!a.hasLineOfSight(t)||!a.canAttack(t)
            ||!Combat.eligibleBaseDelayedAttack(a,t)||i.isToggled()||i.isMastered(a)||i.onCoolDown(0)||!i.canInteractSkill(a)||!i.canActivateSkill(a,0)
            ||!config((DemonMarionetteMagic)i.getSkill(),a,i))return false;
        double ep=EnergyHelper.getMaxEP(t);
        return Double.isFinite(ep)&&ep>=0D&&ep<cap(t);
    }
    private static boolean funds(Mob a){
        var e=TensuraStorages.getExistenceFrom(a);double cap=EnergyHelper.getMaxMagicule(a);
        return e!=null&&Double.isFinite(cap)&&cap>0&&Double.isFinite(e.getAura())&&Double.isFinite(e.getMagicule())
            &&e.getMagicule()>=MP+Math.max(1D,cap*.1D);
    }
    private static boolean attributed(MobEffectInstance e,Mob a,ManasSkill k){
        var meta=(TensuraMobEffectInstance)(Object)e;var slot=meta.tensura$getSourceAbility();
        return a.getUUID().equals(meta.tensura$getSource())&&slot!=null&&slot.getSkill()==k&&slot.getMode()==0;
    }
    private static boolean slowSlot(Session s,Mob t){
        var e=t.getEffect(slow());var a=s.a.get();var i=s.i.get();
        return e==null||(a!=null&&i!=null&&s.slow!=null&&s.slow.get()==e&&e.getAmplifier()==AMP&&e.getDuration()<=SLOW
            &&ScopedNightmareHybridStatus.ownsCarrier(e)&&attributed(e,a,i.getSkill()));
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        if(i==null||!(a.getTarget() instanceof Mob t)||!hostile(a,t,i)||!funds(a)||t.hasEffect(control())
            ||i.getTag()!=null&&i.getTag().getInt(FIELD)!=0)return false;
        var s=HOLDS.get(a);
        if(s!=null)return s.i.get()==i&&s.t.get()==t&&s.engaged()&&field(s.body())&&t instanceof Mob m&&slowSlot(s,m);
        return !t.hasEffect(slow())&&a.level().getGameTime()>=NEXT.getOrDefault(a,0L);
    }
    private static boolean ray(Mob a,Mob t){return ObjectSelectionHelper.getTargetingEntity(a,RAY,false,false)==t;}
    static boolean aim(Mob a,LivingEntity target,ManasSkillInstance i){
        if(!(target instanceof Mob t)||a.getTarget()!=t||!candidate(a,i))return false;
        if(HOLDS.containsKey(a))return true; // Provider's established FieldID, not a fresh targeting ray.
        a.lookAt(Anchor.EYES,t.getBoundingBox().getCenter());a.setYHeadRot(a.getYRot());return ray(a,t);
    }
    @Override public AciApi.Role role(){return AciApi.Role.CONTROL;}
    @Override public int mode(){return 0;}
    @Override public int castTicks(Mob a,ManasSkillInstance i){return CAST;}
    @Override public double range(Mob a,ManasSkillInstance i){return RAY;}
    @Override public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    @Override public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return a.getTarget()==t&&candidate(a,i);}
    @Override public double priority(){return 72D;}

    private static Frame frame(LivingEntity a){var f=FRAME.get();return f!=null&&f.s.a.get()==a?f:null;}
    static boolean press(Mob a,LivingEntity target,ManasSkillInstance i,int key,BooleanSupplier stock){
        if(FRAME.get()!=null||HOLDS.containsKey(a)||!(target instanceof Mob t)||!aim(a,t,i))return false;
        var book=SkillAPI.getSkillsFrom(a);if(book==null||!book.getHeldSkills().isEmpty())return false;
        var s=new Session(a,t,i,key);var f=new Frame(s,Phase.PRESS,0);if(!s.slot())return false;
        FRAME.set(f);boolean accepted=false;
        try{
            if(!stock.getAsBoolean()||!f.entered||!f.bound||!f.snapped||!f.synced||!s.engaged()
                ||s.body()==null||s.local.getInt(FIELD)!=s.body().getId())return false;
            var h=book.getHeldSkills().stream().filter(y->y.matches(i.getSkill(),0,key)&&y.getDuration()==0).toList();
            if(h.size()!=1||book.getHeldSkills().size()!=1)return false;
            s.held=h.getFirst();s.armed=true;HOLDS.put(a,s);
            return accepted=field(s.body());
        }catch(Declined ignored){return false;}finally{FRAME.remove();if(!accepted){HOLDS.remove(a,s);abort(s);}}
    }
    static boolean hold(Mob a,LivingEntity t,ManasSkillInstance i,int key,int n,BooleanSupplier stock){
        var s=HOLDS.get(a);
        if(FRAME.get()!=null||s==null||s.i.get()!=i||s.t.get()!=t||s.key!=key||n!=s.clock+1||n<0||n>=CAST
            ||s.w.getGameTime()<=s.heldAt||!s.slot()||!s.held()||s.held.getDuration()!=n||!candidate(a,i))return false;
        var f=new Frame(s,Phase.HOLD,n);FRAME.set(f);
        try{
            if(!stock.getAsBoolean()||!f.entered||!f.aged||!field(s.body()))return false;
            s.clock=n;s.heldAt=s.w.getGameTime();return true;
        }catch(Declined ignored){return false;}finally{FRAME.remove();}
    }
    static boolean release(Mob a,LivingEntity t,ManasSkillInstance i,int key,Runnable stock){
        var s=HOLDS.get(a);
        if(FRAME.get()!=null||s==null||s.i.get()!=i||s.t.get()!=t||s.key!=key||s.clock!=CAST-1
            ||s.w.getGameTime()<=s.heldAt||!s.slot()||!s.held()||s.held.getDuration()!=CAST||!candidate(a,i))return false;
        var f=new Frame(s,Phase.RELEASE,CAST);FRAME.set(f);
        try{
            stock.run();
            if(!f.paid||!f.owned||!f.targetCleared||!s.custody())return false;
            s.releasedAt=s.w.getGameTime();s.committed=true;return true;
        }catch(Declined ignored){return false;}finally{
            FRAME.remove();
            if(f.attempted)NEXT.put(a,s.w.getGameTime()+160L);
            if(!s.committed&&s.mind()!=null&&t.getEffect(control())==s.mind()&&s.mind().getAmplifier()==0
                &&s.mind().getDuration()==CONTROL&&s.mind() instanceof ScopedNightmareHybridStatus.EffectBridge instance
                &&instance.aci$foreignHidden()==null&&attributed(s.mind(),a,i.getSkill()))
                t.removeEffect(control()); // Stock removal only clears a matching temporary owner; never write foreign custody.
        }
    }
    static void finish(Mob a,ManasSkillInstance i){
        var s=HOLDS.get(a);
        if(s!=null&&(i==null||s.i.get()==i)&&HOLDS.remove(a,s)&&!s.committed){
            NEXT.putIfAbsent(a,s.w.getGameTime()+40L);abort(s);
        }
    }
    private static void abort(Session s){
        s.revoked=true;var p=s.body();if(p!=null&&!p.isRemoved())p.discard();
        RESIDUE.remove(s);ScopedNightmareHybridStatus.revoke(s);
    }
    public static void nativePress(ManasSkillInstance i,LivingEntity a,int key,int m,Runnable stock){
        var f=frame(a);
        if(f==null){if(!(a instanceof Mob mob)||!HOLDS.containsKey(mob))stock.run();return;}
        if(f.phase!=Phase.PRESS||f.entered||f.s.i.get()!=i||f.s.key!=key||m!=0||!f.s.engaged()||!f.s.slot())return;
        f.entered=true;stock.run();
    }
    public static boolean nativeHold(ManasSkillInstance i,LivingEntity a,int n,int m,BooleanSupplier stock){
        var f=frame(a);
        if(f==null)return !(a instanceof Mob mob&&HOLDS.containsKey(mob))&&stock.getAsBoolean();
        if(f.phase!=Phase.HOLD||f.entered||f.s.i.get()!=i||f.n!=n||m!=0||!f.s.slot()||!field(f.s.body()))return false;
        f.entered=true;return stock.getAsBoolean();
    }
    public static void nativeRelease(ManasSkillInstance i,LivingEntity a,int n,int key,int m,Runnable stock){
        var f=frame(a);
        if(f==null){if(!(a instanceof Mob mob)||!HOLDS.containsKey(mob))stock.run();return;}
        if(f.phase!=Phase.RELEASE||f.entered||f.s.i.get()!=i||f.n!=n||f.s.key!=key||m!=0||!f.s.slot()||!field(f.s.body()))return;
        f.entered=true;stock.run();
    }
    public static CompoundTag state(ManasSkillInstance i,Supplier<CompoundTag> stock){
        var f=FRAME.get();if(f==null||f.s.i.get()!=i)return stock.get();
        if(!f.entered||!f.s.engaged())throw new Declined();return f.s.local;
    }
    public static void dirty(ManasSkillInstance i,Runnable stock){var f=FRAME.get();if(f==null||f.s.i.get()!=i)stock.run();}
    public static boolean presentation(LivingEntity a){return frame(a)!=null;}
    public static LivingEntity selectNative(LivingEntity a,double range,boolean a1,boolean a2,Supplier<LivingEntity> stock){
        var f=frame(a);if(f==null)return stock.get();
        if(!f.entered||f.phase!=Phase.PRESS||f.anchor!=null||range!=RAY||a1||a2||!f.s.engaged())throw new Declined();
        var target=stock.get();if(target==null||target!=f.s.t.get()||!f.s.engaged()||target.hasEffect(slow())||target.hasEffect(control()))
            throw new Declined();
        f.anchor=target.position();return target;
    }
    public static boolean factory(LivingEntity a,ManasSkillInstance i,float damage,float size,int life,int beat,MobEffectInstance e,
            Vec3 p,int m,double ap,double mp,double nextAp,double nextMp,int tick){
        var f=frame(a);if(f==null)return true;var t=f.s.t.get();
        if(!f.entered||f.phase!=Phase.PRESS||f.anchor==null||f.factory||t==null||i!=f.s.i.get()||!f.s.engaged()||!f.s.slot()
            ||damage!=0F||size!=t.getBbWidth()/.60F||life!=LIFE||beat!=BEAT||e==null||!e.is(slow())
            ||e.getDuration()!=SLOW||e.getAmplifier()!=AMP||ap!=0D||mp!=0D||nextAp!=0D||nextMp!=0D||tick!=0||m!=0
            ||!p.equals(f.anchor)||!p.equals(t.position())||f.s.local.getInt(FIELD)!=0)return false;
        f.factory=true;return true;
    }
    public static boolean factoryDebit(LivingEntity a,double ap,double mp,boolean initial,BooleanSupplier stock){
        var f=frame(a);if(f==null)return stock.getAsBoolean();
        if(!initial||f.phase!=Phase.PRESS||!f.factory||f.zeroFee||ap!=0D||mp!=0D||!f.s.engaged()||!f.s.slot())return true;
        var e=TensuraStorages.getExistenceFrom(a);if(e==null)return true;double beforeMP=e.getMagicule(),beforeAP=e.getAura();
        if(!Double.isFinite(beforeMP)||!Double.isFinite(beforeAP)||stock.getAsBoolean())return true;
        f.zeroFee=TensuraStorages.getExistenceFrom(a)==e&&e.getMagicule()==beforeMP&&e.getAura()==beforeAP;return !f.zeroFee;
    }
    private static boolean payload(MarionetteLines p,Session s){
        var a=s.a.get();var t=s.t.get();var i=s.i.get();var e=p.getMobEffect();var copy=p.getSkill();
        return a!=null&&t!=null&&i!=null&&p.getClass()==MarionetteLines.class&&p.getOwner()==a&&copy!=null&&copy.getSkill()==i.getSkill()
            &&ID.equals(copy.getSkillId())&&p.level()==s.w&&p.getMode()==0&&p.getDamage()==0F&&p.getSecondaryDamage()==0F
            &&p.getBurnTicks()==0&&p.getKnockForce()==0F&&p.getEffectRange()==0F&&p.getApCost()==0D&&p.getMpCost()==0D
            &&p.getLife()==LIFE&&p.getSize()==t.getBbWidth()/.60F&&p.getTickEachHit()==BEAT&&e!=null&&e.is(slow())
            &&e.getDuration()==SLOW&&e.getAmplifier()==AMP&&p.noPhysics;
    }
    public static boolean insert(Level w,Entity e,BooleanSupplier stock){
        var f=FRAME.get();if(f==null||!(e instanceof MarionetteLines p)||p.getOwner()!=f.s.a.get())return stock.getAsBoolean();
        var s=f.s;
        if(!f.factory||!f.zeroFee||s.body()!=null||w!=s.w||!s.engaged()||!s.slot()
            ||!p.position().equals(f.anchor)||p.getTarget()!=null||!payload(p,s)||!sweep(p,f.anchor))
            throw new Declined();
        p.getPersistentData().putBoolean(MARK,true);s.body=new WeakReference<>(p);s.last=p.position();FIELDS.put(p,s);
        if(!stock.getAsBoolean()||p.isRemoved()||s.w.getEntity(p.getUUID())!=p||!s.engaged()||!payload(p,s))throw new Declined();
        return true;
    }
    public static void bind(MarionetteLines p,Entity t,Runnable stock){
        var f=FRAME.get();if(f==null){stock.run();return;}var s=f.s;
        if(!f.factory||!f.zeroFee||f.bound||s.body()!=p||t!=s.t.get()||p.getTarget()!=null||!s.slot()||!s.engaged()
            ||!p.position().equals(f.anchor)||!t.position().equals(f.anchor)||!sweep(p,f.anchor))throw new Declined();
        stock.run();f.bound=p.getTarget()==t;if(!f.bound)throw new Declined();
    }
    public static void samePosition(LivingEntity t,Vec3 point,Runnable stock){
        var f=FRAME.get();if(f==null){stock.run();return;}var s=f.s;var p=s.body();
        if(!f.bound||f.snapped||t!=s.t.get()||p==null||!s.engaged()||!s.slot()
            ||!point.equals(f.anchor)||!point.equals(t.position())||!point.equals(p.position())||!sweep(p,point))throw new Declined();
        stock.run();f.snapped=t.position().equals(point);if(!f.snapped)throw new Declined();
    }
    public static void sync(LivingEntity t,boolean v,Runnable stock){
        var f=FRAME.get();if(f==null){stock.run();return;}
        if(!f.snapped||f.synced||!v||t!=f.s.t.get()||!f.s.engaged()||!f.s.slot())throw new Declined();
        stock.run();f.synced=t.hurtMarked;
    }
    public static void resetAge(MarionetteLines p,int age,Runnable stock){
        if(!marked(p)){stock.run();return;}var f=FRAME.get();var s=FIELDS.get(p);
        if(f==null||s==null||f.s!=s||f.phase!=Phase.HOLD||!f.entered||f.aged||age!=0||!s.slot()||!field(p))throw new Declined();
        stock.run();f.aged=p.getAge()==0;if(!f.aged)throw new Declined();
    }
    private static boolean sweep(MarionetteLines p,Vec3 point){
        if(!(p.level() instanceof ServerLevel w)||!finite(point)||!finite(p.position())||p.position().distanceToSqr(point)>4D)return false;
        var box=p.getBoundingBox();var span=box.minmax(box.move(point.subtract(p.position())));
        return loaded(w,span.inflate(.08D))&&w.noCollision(p,span.deflate(.02D));
    }
    public static boolean marked(Entity p){return p instanceof MarionetteLines&&p.level() instanceof ServerLevel&&p.getPersistentData().getBoolean(MARK);}
    private static boolean field(MarionetteLines p){
        if(p==null)return false;var s=FIELDS.get(p);var t=s==null?null:s.t.get();
        return t!=null&&s.armed&&!s.revoked&&s.body()==p&&!p.isRemoved()&&s.w.getEntity(p.getUUID())==p&&payload(p,s)
            &&p.getTarget()==t&&s.local.getInt(FIELD)==p.getId()&&p.getAge()>=0&&p.getAge()<=LIFE
            &&p.position().equals(s.last)&&sweep(p,t.position())
            &&(s.committed?s.custody()&&s.w.getGameTime()-s.releasedAt<=LIFE+2:s.engaged()&&s.held());
    }
    public static boolean tick(MarionetteLines p){return !marked(p)||field(p);}
    public static void follow(MarionetteLines p,Vec3 point,Runnable stock){
        if(!marked(p)){stock.run();return;}var s=FIELDS.get(p);var t=s==null?null:s.t.get();
        if(t==null||!field(p)||!point.equals(t.position())||!sweep(p,point)){p.discard();return;}
        stock.run();s.last=point;if(!p.position().equals(point))p.discard();
    }
    public static boolean contact(Entity p,LivingEntity t){
        if(!marked(p))return true;
        var b=(MarionetteLines)p;var s=FIELDS.get(b);
        return s!=null&&t==s.t.get()&&field(b)&&p.getBoundingBox().intersects(t.getBoundingBox())&&t instanceof Mob m&&slowSlot(s,m);
    }
    private static boolean residual(Session s){
        return !s.revoked&&(s.committed?s.custody()&&s.w.getGameTime()-s.releasedAt<=LIFE+SLOW+2:s.engaged()&&s.held());
    }
    public static boolean slowWrite(Entity b,LivingEntity t,MobEffectInstance e,Entity a,ManasSkill skill,int mode,BooleanSupplier stock){
        if(!marked(b))return stock.getAsBoolean();var p=(MarionetteLines)b;var s=FIELDS.get(p);var i=s==null?null:s.i.get();
        if(i==null||a!=s.a.get()||skill!=i.getSkill()||mode!=0||!contact(p,t)||!(a instanceof Mob owner)
            ||!e.is(slow())||e.getDuration()!=SLOW||e.getAmplifier()!=AMP)return false;
        RESIDUE.put(s,Boolean.TRUE);
        var before=t.getEffect(slow());
        boolean ok=ScopedNightmareHybridStatus.marionetteSlow(s,owner,t,skill,e,()->residual(s)&&(p.isRemoved()||field(p)&&p.getBoundingBox().intersects(t.getBoundingBox())),()->contact(p,t)&&stock.getAsBoolean());
        var after=t.getEffect(slow());
        if(ok&&after!=null&&(before==null?after==e:after==before)&&ScopedNightmareHybridStatus.ownsCarrier(after))s.slow=new WeakReference<>(after);
        return ok;
    }
    public static void nativeDominate(ManasSkillInstance i,LivingEntity a,int m,LivingEntity t,double ep,int duration,Runnable stock){
        var f=frame(a);if(f==null){stock.run();return;}
        if(!f.entered||f.phase!=Phase.RELEASE||f.dominate||i!=f.s.i.get()||t!=f.s.t.get()||m!=0||duration!=CONTROL
            ||!(t instanceof Mob foe)||ep!=cap(foe)||!f.s.slot()||!field(f.s.body())||t.hasEffect(control()))throw new Declined();
        f.dominate=true;stock.run();
    }
    public static boolean controlDebit(LivingEntity a,ManasSkillInstance i,int m,BooleanSupplier stock){
        var f=frame(a);if(f==null)return stock.getAsBoolean();var s=f.s;
        if(!f.dominate||f.attempted||m!=0||i!=s.i.get()||!s.engaged()||!s.slot()||!field(s.body())
            ||s.t.get().hasEffect(control())||!funds(s.a.get()))return true;
        f.attempted=true;var e=TensuraStorages.getExistenceFrom(a);double beforeMP=e.getMagicule(),beforeAP=e.getAura();
        if(stock.getAsBoolean())return true;
        f.paid=TensuraStorages.getExistenceFrom(a)==e&&Double.isFinite(e.getMagicule())&&Double.isFinite(e.getAura())
            &&e.getAura()==beforeAP&&Math.abs(beforeMP-e.getMagicule()-MP)<=1e-6;
        return !f.paid;
    }
    public static boolean mindWrite(LivingEntity t,MobEffectInstance e,Entity a,ManasSkill skill,int mode,BooleanSupplier stock){
        if(!(a instanceof LivingEntity actor))return stock.getAsBoolean();var f=frame(actor);
        if(f==null)return stock.getAsBoolean();var s=f.s;var i=s.i.get();
        if(!f.paid||f.installed||s.mind()!=null||t!=s.t.get()||i==null||skill!=i.getSkill()||mode!=0||!(a instanceof Mob owner)
            ||!e.is(control())||e.getAmplifier()!=0||e.getDuration()!=CONTROL||t.hasEffect(control())||!field(s.body())||!s.slot())return false;
        s.mind=new WeakReference<>(e);
        f.installed=ScopedNightmareHybridStatus.marionetteControl(s,owner,t,skill,e,
            ()->s.engaged()&&s.slot()&&field(s.body())&&(t.getEffect(control())==null||t.getEffect(control())==e),stock)
            &&t.getEffect(control())==e&&attributed(e,owner,skill);
        return f.installed;
    }
    public static void ownerWrite(IExistence data,UUID owner,ManasSkillInstance i,LivingEntity a,int mode,LivingEntity t,double ep,int duration,Runnable stock){
        var f=frame(a);if(f==null){stock.run();return;}var s=f.s;
        if(!f.paid||!f.installed||f.owned||i!=s.i.get()||t!=s.t.get()||mode!=0||duration!=CONTROL
            ||!a.getUUID().equals(owner)||data!=TensuraStorages.getExistenceFrom(t)||data.getTemporaryOwner()!=null
            ||data.getPermanentOwner()!=null||data.getSummoner()!=null||s.mind()==null||t.getEffect(control())!=s.mind()
            ||!field(s.body())||!s.slot())throw new Declined();
        stock.run();f.owned=s.custody();if(!f.owned)throw new Declined();
    }
    public static void clearFoe(LivingEntity a,Mob t,Runnable stock){
        var f=frame(a);if(f==null){stock.run();return;}
        if(!f.owned||f.clearing||t!=f.s.t.get()||!f.s.custody())throw new Declined();
        f.clearing=true;try{stock.run();f.targetCleared=t.getTarget()==null&&f.s.custody();}finally{f.clearing=false;}
    }
    private static Collection<Session> tracked(){
        var set=new HashSet<Session>(HOLDS.values());set.addAll(FIELDS.values());set.addAll(RESIDUE.keySet());
        var f=FRAME.get();if(f!=null)set.add(f.s);return set;
    }
    static void target(LivingChangeTargetEvent e){
        if(e.isCanceled()||!(e.getEntity().level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        var f=FRAME.get();
        for(var s:tracked()){
            var next=e.getNewAboutToBeSetTarget();var who=e.getEntity();
            if(f!=null&&f.s==s&&f.clearing&&who==s.t.get()&&next==null)continue;
            if(!s.committed&&(who==s.a.get()&&next!=s.t.get()||who==s.t.get()&&next!=s.a.get()))abort(s);
        }
    }
    static void leave(EntityLeaveLevelEvent e){
        if(!(e.getLevel() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        var x=e.getEntity();if(x instanceof MarionetteLines p){
            var s=FIELDS.remove(p);if(s!=null&&!s.committed)abort(s);return;
        }
        if(!(x instanceof Mob a))return;
        for(var s:tracked())if(x==s.a.get()||x==s.t.get())abort(s);
        finish(a,null);
    }
    static void stopped(ServerStoppedEvent e){
        ScopedNightmareHybridStatus.dropIf(v->v instanceof Session);
        HOLDS.clear();FIELDS.clear();RESIDUE.clear();NEXT.clear();
    }
}
