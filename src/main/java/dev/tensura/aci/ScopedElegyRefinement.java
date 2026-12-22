package dev.tensura.aci;

import com.github.hvnbael.trnightmare.config.ability.skill.NightmareUniqueSkillConfig;
import dev.architectury.event.EventResult;
import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.config.ability.skill.ExtraSkillConfig;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.ability.skill.extra.MultilayerBarrierSkill;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import io.github.manasmods.tensura.entity.magic.barrier.RangedBarrierEntity;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import java.util.*;
import java.util.function.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.monster.warden.Warden;

/** Borrow the actual passive Refinement only in native cadence/one original barrier sample. */
public final class ScopedElegyRefinement {
    public static final String TYPE="com.github.hvnbael.trnightmare.ability.skill.unique.ElegySkill";
    private static final ResourceLocation ID=ResourceLocation.parse("trnightmare:elegy");
    private static final ResourceLocation OWN=ResourceLocation.parse("tensura:multilayer_barrier");
    private static final ResourceLocation REFINE=ResourceLocation.parse("trnightmare:elegy_barrier");
    private static final class Pin {static final boolean OK=VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()
        &&OfflinePackProjectileProfile.matchesManifest("/aci/profiles/skeleton-250.sha256",68);}
    public interface Woven{}
    private static final class Lease{
        final GoblinEntity t;final Warden a;final ServerLevel w;final ManasSkillInstance skill;
        final AttributeInstance stat;final AttributeModifier base;final long expire;
        AttributeModifier refine;boolean captured;
        Lease(GoblinEntity t,Warden a,ServerLevel w,ManasSkillInstance skill,AttributeInstance stat,AttributeModifier base){
            this.t=t;this.a=a;this.w=w;this.skill=skill;this.stat=stat;this.base=base;expire=w.getGameTime()+100;
        }
    }
    private static final class Contact{
        final Lease l;final DamageSource s;Changeable<?> box;
        boolean entered,sampled,quoted,paid,committed,reading;
        float raw;
        Contact(Lease l,DamageSource s){this.l=l;this.s=s;}
    }
    private static final class Stop extends RuntimeException {Stop(){super(null,null,false,false);}}
    private static final Map<GoblinEntity,Lease> LEASES=new WeakHashMap<>();
    private static final ThreadLocal<Lease> NATURAL=new ThreadLocal<>();
    private static final ThreadLocal<Contact> CONTACT=new ThreadLocal<>();
    private static boolean enabled(){
        return Settings.enabled&&Settings.verifiedDefaults&&Settings.nightmaresMagic&&Settings.scopedElegyRefinement
            &&!Settings.legacyNativeAdapters&&Pin.OK;
    }
    private static boolean config(){
        var c=ConfigRegistry.getConfig(NightmareUniqueSkillConfig.class);var b=ConfigRegistry.getConfig(ExtraSkillConfig.class);
        return c!=null&&c.Elegy!=null&&c.Elegy.refinementMultiplier==2D&&b!=null&&b.MultilayerBarrier!=null
            &&b.MultilayerBarrier.pointMultiplier==1.5D&&b.MultilayerBarrier.magiculeCost==5D;
    }
    private static boolean own(GoblinEntity t,ManasSkillInstance i){
        var b=SkillAPI.getSkillsFrom(t);
        var learned=b==null?null:b.getSkill(OWN).orElse(null);
        return learned!=null&&learned.getSkill().getClass()==MultilayerBarrierSkill.class&&learned.getMastery()>=0D
            &&!learned.isTemporarySkill()&&!learned.isSubInstance()&&!learned.shouldRemove()
            &&i!=null&&b!=null&&b.getOwner()==t&&b.getSkill(ID).orElse(null)==i&&ID.equals(i.getSkillId())
            &&i.getSkill() instanceof Woven&&TYPE.equals(i.getSkill().getClass().getName())&&i.getModes()==3
            &&i.getParentSkill()==null&&!i.isTemporarySkill()&&!i.isSubInstance()&&!i.shouldRemove()
            &&Double.isFinite(i.getMastery())&&i.getMastery()>=0D&&i.canInteractSkill(t)
            &&b.getHeldSkills().isEmpty();
    }
    private static boolean pair(GoblinEntity t,Warden a,ServerLevel w){
        return enabled()&&t.getClass()==GoblinEntity.class&&a.getClass()==Warden.class&&w.getServer().isSameThread()
            &&t.level()==w&&a.level()==w&&w.getEntity(t.getUUID())==t&&w.getEntity(a.getUUID())==a
            &&t.getTarget()==a&&a.getTarget()==t&&t.canAttack(a)&&a.canAttack(t)&&t.isAlive()&&a.isAlive()&&!t.isRemoved()&&!a.isRemoved()
            &&!t.isNoAi()&&!a.isNoAi()&&!t.isBaby()&&!t.isInvulnerable()&&!t.isUsingItem()&&!t.isSleeping()
            &&!a.isPassenger()&&!t.isPassenger()&&!a.isVehicle()&&!t.isVehicle()&&a.onGround()&&t.onGround()&&!a.isInLiquid()&&!t.isInLiquid()
            &&t.getMainHandItem().isEmpty()&&t.getOffhandItem().isEmpty()&&a.getMainHandItem().isEmpty()&&a.getOffhandItem().isEmpty()
            &&!t.hasInfiniteMaterials()&&a.hasLineOfSight(t)&&a.distanceToSqr(t)<=36D&&Combat.ordinaryMovementMob(t)
            &&!Combat.operatorDisabled(t)&&!StockCastOwnership.blocksAci(t)&&!SpellcraftPriority.blocks(t)&&!NativeOrigins.changing(t)
            &&!NativeOrigins.changing(a)&&!SerpentLance.summoned(t)&&!SerpentLance.summoned(a)&&NativeOwnership.confirmedUnowned(t)
            &&NativeOwnership.confirmedUnowned(a)&&NativeOwnership.singleOwnerLane(t,a,null)&&w.getNearestPlayer(t,48D)==null&&w.getNearestPlayer(a,48D)==null;
    }
    private static boolean base(Lease l){
        return l.t.getAttribute(TensuraAttributes.MULTILAYER_BARRIER)==l.stat&&l.stat.getBaseValue()==0D
            &&l.stat.getModifier(OWN)==l.base&&l.base.operation()==AttributeModifier.Operation.ADD_VALUE
            &&l.base.amount()==l.t.getMaxHealth()*1.5D&&l.base.amount()>0&&l.stat.getModifiers().size()==1;
    }
    private static boolean live(Lease l){
        var s=TensuraStorages.getAbilityFrom(l.t);
        return LEASES.get(l.t)==l&&l.w.getGameTime()<l.expire&&l.refine!=null&&base(l)&&pair(l.t,l.a,l.w)&&own(l.t,l.skill)
            &&config()&&s!=null&&!s.isAbilityInActivePreset(l.skill.getSkill());
    }
    public static void natural(ManasSkillInstance i,LivingEntity raw,Runnable stock){
        if(!enabled()||NATURAL.get()!=null||!(raw instanceof GoblinEntity t)||!(t.getTarget() instanceof Warden a)
            ||!(t.level() instanceof ServerLevel w)||!pair(t,a,w)||!own(t,i)||!config()){stock.run();return;}
        LEASES.remove(t);
        var at=t.getAttribute(TensuraAttributes.MULTILAYER_BARRIER);var preset=TensuraStorages.getAbilityFrom(t);
        var own=at==null?null:at.getModifier(OWN);
        if(own==null||preset==null||preset.isAbilityInActivePreset(i.getSkill())){stock.run();return;}
        var l=new Lease(t,a,w,i,at,own);
        var slot=NativeSlot.choose(t,i,0,true);
        if(!base(l)||slot==null||!slot.temporary()||slot.original().getSkill()!=null){stock.run();return;}
        boolean[] ran={false};
        NATURAL.set(l);
        try{
            slot.perform(t,i,0,()->{
                if(!pair(t,a,w)||!base(l)||!own(t,i)||!preset.isAbilityInActivePreset(slot.index(),i.getSkill(),0))return false;
                ran[0]=true;stock.run();return true;
            });
        }finally{NATURAL.remove();}
        if(!ran[0]){stock.run();return;}
        if(LEASES.size()<24&&l.captured&&base(l)&&pair(t,a,w)&&own(t,i)&&!preset.isAbilityInActivePreset(i.getSkill()))LEASES.put(t,l);
    }
    public static void capture(LivingEntity t,ManasSkillInstance i,AttributeInstance at,AttributeModifier m,Runnable stock){
        var l=NATURAL.get();if(l==null||t!=l.t||i!=l.skill){stock.run();return;}
        if(!l.captured&&at==l.stat&&base(l)&&m!=null&&REFINE.equals(m.id())
            &&m.amount()==1D&&m.operation()==AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL&&at.getModifier(m.id())==null){
            try{stock.run();if(at.getModifier(m.id())==m&&at.getValue()==l.base.amount()*2D){l.refine=m;l.captured=true;}}
            finally{if(at.getModifier(m.id())==m)at.removeModifier(m.id());}
        }
    }
    private static boolean source(Warden a,DamageSource d){
        return d!=null&&d.is(DamageTypes.MOB_ATTACK)&&d.getEntity()==a&&d.getDirectEntity()==a
            &&d instanceof TensuraDamageSource x&&x.tensura$getAbilityInstance()==null&&x.tensura$getBarrierBypassLevel()==0F;
    }
    public static boolean contact(Mob a,Entity t,DamageSource s,float raw,BooleanSupplier stock){
        if(!enabled()||CONTACT.get()!=null||!(a instanceof Warden w)||!(t instanceof GoblinEntity g)||!source(w,s)
            ||!Float.isFinite(raw)||raw<=0F)return stock.getAsBoolean();
        var l=LEASES.get(g);if(l==null||l.a!=w||!live(l))return stock.getAsBoolean();
        CONTACT.set(new Contact(l,s));try{return stock.getAsBoolean();}finally{CONTACT.remove();}
    }
    public static EventResult reader(LivingEntity t,DamageSource d,Changeable<?> box,Supplier<EventResult> stock){
        var c=CONTACT.get();if(c==null||box==null||t!=c.l.t||d!=c.s||c.entered||!live(c.l)
            ||!(box.get() instanceof Float damage)||!Float.isFinite(damage)||!source(c.l.a,d))return stock.get();
        var l=c.l;var ep=TensuraStorages.getExistenceFrom(t);double capacity=l.base.amount();
        if(damage<=capacity||damage>capacity*2D||!Float.isFinite(t.getHealth())||t.getHealth()<=0F
            ||ep==null||!Double.isFinite(ep.getMagicule())||ep.getMagicule()<((int)(damage*5D))+1D
            ||RangedBarrierEntity.shouldInstaBreak(l.a,t))return stock.get();
        c.entered=true;c.box=box;c.raw=damage;try{return stock.get();}
        catch(Stop noCommit){return EventResult.pass();}
        finally{c.box=null;}
    }
    public static double value(AttributeInstance stat,LivingEntity t,DamageSource s,Changeable<?> box,DoubleSupplier stock){
        var c=CONTACT.get();if(c==null||c.box!=box||t!=c.l.t||s!=c.s)return stock.getAsDouble();
        var l=c.l;if(c.reading||c.sampled||stat!=l.stat||!live(l)||stat.getModifier(l.refine.id())!=null)return stock.getAsDouble();
        c.reading=true;stat.addTransientModifier(l.refine);
        try{
            var n=stock.getAsDouble();
            if(n==l.base.amount()*2D&&stat.getModifier(l.refine.id())==l.refine){c.sampled=true;return n;}
        }finally{if(stat.getModifier(l.refine.id())==l.refine)stat.removeModifier(l.refine.id());c.reading=false;}
        return stock.getAsDouble();
    }
    public static double quote(LivingEntity t,double ask,DamageSource source,Changeable<?> box,DoubleSupplier stock){
        var c=CONTACT.get();if(c==null||c.box==null||t!=c.l.t||!c.sampled)return stock.getAsDouble();
        var e=TensuraStorages.getExistenceFrom(t);
        if(c.quoted||e==null||ask!=(int)(c.raw*5D)||c.s!=source||c.box!=box||!source(c.l.a,source)||!live(c.l)||RangedBarrierEntity.shouldInstaBreak(c.l.a,t)
            ||!(c.box.get() instanceof Float old)||old!=c.raw)throw new Stop();
        double m=e.getMagicule(),ap=e.getAura();if(!Double.isFinite(m)||!Double.isFinite(ap)||m<ask)throw new Stop();
        c.quoted=true;double remain=stock.getAsDouble();
        c.paid=remain==0D&&TensuraStorages.getExistenceFrom(t)==e&&e.getMagicule()==m-ask&&e.getAura()==ap;
        if(!c.paid)throw new Stop();
        return remain;
    }
    public static void scalar(Changeable<?> box,Object value,Runnable stock){
        var c=CONTACT.get();if(c==null||c.box!=box||!c.sampled){stock.run();return;}
        if(c.committed||!c.paid||!live(c.l)||!(value instanceof Float f)||f!=0F||!(box.get() instanceof Float prior)||prior!=c.raw)throw new Stop();
        c.committed=true;stock.run();
    }
    public static void barrierBreak(AttributeInstance a,Runnable stock){
        var c=CONTACT.get();if(c!=null&&c.box!=null&&c.sampled&&c.l.stat==a)throw new Stop();
        stock.run();
    }
    static void sweep(ServerTickEvent.Post e){LEASES.values().removeIf(l->l.w.getServer()==e.getServer()&&!live(l));}
    static void stop(ServerStoppedEvent e){LEASES.values().removeIf(l->l.w.getServer()==e.getServer());}
    private ScopedElegyRefinement(){}
}
