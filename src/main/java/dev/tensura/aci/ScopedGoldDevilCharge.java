package dev.tensura.aci;

import com.github.hvnbael.trnightmare.ability.magic.slayer.*;
import dev.tensura.aci.mixin.ScopedGoldDevilChargeAccess;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.entity.magic.MagicCircle;
import net.minecraft.world.level.Level;
import java.util.*;
import java.util.function.BooleanSupplier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;

public final class ScopedGoldDevilCharge {
    private static final long BIT=1L<<42, GRAVITY_BIT=1L<<43;
    private static final Map<Mob,Charge> CHARGES=new IdentityHashMap<>();
    private static final ThreadLocal<Charge> HOLD=new ThreadLocal<>();
    private static final ThreadLocal<Charge> CIRCLE=new ThreadLocal<>();
    private static final Set<MagicCircle> CIRCLE_MARKS=Collections.synchronizedSet(Collections.newSetFromMap(new WeakHashMap<>()));
    private static final String CIRCLE_TAG="MagicCircleID";
    private static final class Declined extends RuntimeException { Declined(){super(null,null,false,false);} }
    private static final ThreadLocal<Release> RELEASE=new ThreadLocal<>();
    private static final class Charge{
        final Mob a,t; final ManasSkillInstance i; final int slot; final ServerLevel w; final long start;
        int prior=-1;long time;long[] value;boolean observed,foreign,circleCalled; MagicCircle circle;
        Charge(Mob a,Mob t,ManasSkillInstance i,int slot){
            this.a=a;this.t=t;this.i=i;this.slot=slot;w=(ServerLevel)a.level();start=w.getGameTime();
        }
    }
    private static final class Release {
        final Mob actor;final Charge charge;final ManasSkillInstance instance;final int slot;final BooleanSupplier quiet;
        boolean stopped,entered;
        Release(Mob actor,Charge charge,ManasSkillInstance i,int key,BooleanSupplier quiet){
            this.actor=actor;this.charge=charge;instance=i;slot=key;this.quiet=quiet;
        }
    }
    public static boolean route(ManasSkillInstance i){
        return i!=null&&i.getSkillId()!=null&&i.getSkillId().getNamespace().equals("trnightmare")
            &&(charged(i)||i.getSkillId().getPath().equals(ScopedGoldDevil.RUSH));
    }
    public static boolean charged(ManasSkillInstance i){
        if(i==null||i.getSkillId()==null||!"trnightmare".equals(i.getSkillId().getNamespace()))return false;
        var path=i.getSkillId().getPath();return path.equals(ScopedGoldDevil.HOARD)||path.equals(ScopedGoldDevil.MIDAS)||ScopedDevilZeroth.chargeId(i)||ScopedGravitySingularity.chargeId(i)||ScopedSlayerHazards.route(i)||ScopedArcaneBeams.charge(i)||ScopedSkyCyclones.god(i)||boundedOneTick(i);
    }
    private static boolean boundedOneTick(ManasSkillInstance i){
        return SlayerCoatings.hazard(i)||SlayerRushes.hazard(i)||SlayerSlams.nativeFission(i)||i!=null&&ScopedGravityGodOrbit.adapter(i)!=null;
    }
    private static int windup(ManasSkillInstance i){return ScopedDevilZeroth.chargeId(i)?ScopedDevilZeroth.chargeTicks(i):ScopedSkyCyclones.god(i)?ScopedSkyCyclones.windup():ScopedArcaneBeams.charge(i)?ScopedArcaneBeams.castTime(i):boundedOneTick(i)?1:ScopedSlayerHazards.route(i)?ScopedSlayerHazards.chargeTicks(i):ScopedGravitySingularity.chargeId(i)?ScopedGravitySingularity.windup(i):i.getSkillId().getPath().equals(ScopedGoldDevil.HOARD)?16:30;}
    private static long bit(ManasSkillInstance i){return ScopedDevilZeroth.chargeId(i)?ScopedDevilZeroth.chargeBit(i):ScopedSkyCyclones.god(i)?ScopedSkyCyclones.bit(i):SlayerCoatings.hazard(i)?SlayerCoatings.chargeBit(i):SlayerRushes.hazard(i)?SlayerRushes.hazardBit(i):ScopedArcaneBeams.charge(i)?ScopedArcaneBeams.bit(i):boundedOneTick(i)&&i.getSkill() instanceof ArcaneSlayerSpellMagic m?SlayerForms.chargeBit(m.spell()):ScopedSlayerHazards.route(i)?ScopedSlayerHazards.chargeBit(i):ScopedGravitySingularity.chargeId(i)?ScopedGravitySingularity.chargeBit(i):BIT;}
    private static double circleMP(ManasSkillInstance i){return ScopedDevilZeroth.chargeId(i)?ScopedDevilZeroth.fee(i):ScopedSkyCyclones.god(i)?ScopedSkyCyclones.fee():SlayerCoatings.hazard(i)?SlayerCoatings.fee(i):SlayerRushes.hazard(i)?SlayerRushes.hazardFee(i):ScopedArcaneBeams.charge(i)?ScopedArcaneBeams.fee(i):boundedOneTick(i)?SlayerSlams.nativeFission(i)?1300D:18000D:ScopedSlayerHazards.route(i)?ScopedSlayerHazards.fee(i):ScopedGravitySingularity.chargeId(i)?ScopedGravitySingularity.fee(i):i.getSkillId().getPath().equals(ScopedGoldDevil.HOARD)?16000D:80000D;}
    private static boolean sourceClean(Mob a,LivingEntity t,ManasSkillInstance i){
        return ScopedDevilZeroth.chargeId(i)?ScopedDevilZeroth.chargeAuthority(a,t,i):ScopedSkyCyclones.god(i)?ScopedSkyCyclones.chargeAuthority(a,t,i):SlayerCoatings.hazard(i)?SlayerCoatings.hazardAuthority(a,t,i):SlayerRushes.hazard(i)?SlayerRushes.hazardAuthority(a,t,i):ScopedArcaneBeams.charge(i)?ScopedArcaneBeams.chargeAuthority(a,t,i):boundedOneTick(i)?SlayerSlams.nativeFission(i)?SlayerSlams.fissionAuthority(a,t,i):ScopedGravityGodOrbit.chargeAuthority(a,t,i):ScopedSlayerHazards.route(i)?ScopedSlayerHazards.chargeAuthority(a,t,i):ScopedGravitySingularity.chargeId(i)?ScopedGravitySingularity.chargeAuthority(a,t,i):ScopedGoldDevil.clean(a,t,i);
    }
    public static boolean quietReady(Mob a){
        try{return CHARGES.get(a)==null&&!ScopedGoldDevilChargeAccess.aci$arcaneCharges().containsKey(a.getUUID());}
        catch(RuntimeException|LinkageError unavailable){return false;}
    }
    public static boolean ready(Mob a,ManasSkillInstance i){
        if(!route(i))return false;
        var raw=ScopedGoldDevilChargeAccess.aci$arcaneCharges().get(a.getUUID());var q=CHARGES.get(a);
        return raw==null&&q==null&&(!charged(i)||i.getOrCreateTag().getInt(CIRCLE_TAG)==0)
            ||charged(i)&&q!=null&&q.i==i&&owns(q)&&ownCircle(q);
    }
    private static boolean visualOnly(ManasSkillInstance i){
        return ScopedDevilZeroth.chargeId(i)&&ScopedDevilZeroth.chargeBit(i)==0||ScopedGravitySingularity.zeroChargeVisual(i)
            ||ScopedSlayerStrikeMarks.visualOnly(i);
    }
    private static boolean owns(Charge q){
        if(visualOnly(q.i))return !q.foreign&&q.value==null
            &&!ScopedGoldDevilChargeAccess.aci$arcaneCharges().containsKey(q.a.getUUID());
        return !q.foreign&&q.value!=null&&q.value.length==2&&q.value[0]==bit(q.i)&&q.value[1]==q.time
            &&ScopedGoldDevilChargeAccess.aci$arcaneCharges().get(q.a.getUUID())==q.value;
    }
    private static boolean valid(Charge q) {
        var slots=TensuraStorages.getAbilityFrom(q.a);
        return q.w.getGameTime()-q.start<=windup(q.i)+3&&slots!=null&&slots.isAbilityInActivePreset(q.slot,q.i.getSkill(),0)
            &&sourceClean(q.a,q.t,q.i);
    }
    public static boolean hold(Mob a,LivingEntity original,ManasSkillInstance i,int slot,int tick,BooleanSupplier stock){
        if(HOLD.get()!=null||!charged(i)||!(original instanceof Mob t)||!(a.level() instanceof ServerLevel w)
            ||!w.getServer().isSameThread()||tick<0||tick>=windup(i)||!sourceClean(a,t,i)
            ||!(i.getSkill() instanceof ArcaneSlayerSpellMagic m)||(ScopedDevilZeroth.chargeId(i)?!ScopedDevilZeroth.nativeChargeMatches(i):SlayerForms.chargeBit(m.spell())!=bit(i)))return false;
        var q=CHARGES.get(a);
        if(q==null){
            if(tick!=0||CHARGES.size()>=64||i.getOrCreateTag().getInt(CIRCLE_TAG)!=0
                ||ScopedGoldDevilChargeAccess.aci$arcaneCharges().containsKey(a.getUUID()))return false;
            q=new Charge(a,t,i,slot);CHARGES.put(a,q);
        }else if(q.i!=i||q.t!=t||q.slot!=slot||q.prior+1!=tick||!owns(q)||!ownCircle(q)){return false;}
        if(!valid(q))return false;
        q.observed=false;q.circleCalled=false;HOLD.set(q);
        try{
            if(!stock.getAsBoolean()||!q.observed&&!visualOnly(i)||!q.circleCalled||!owns(q)||!ownCircle(q)||!valid(q)||CHARGES.get(a)!=q)return false;
            q.prior=tick;return true;
        }catch(Declined ignored){return false;}
        finally{HOLD.remove();}
    }
    public static boolean release(Mob a,LivingEntity t,ManasSkillInstance i,int slot,Runnable stock){
        if(RELEASE.get()!=null||HOLD.get()!=null||!ready(a,i)||!sourceClean(a,t,i))return false;
        var q=CHARGES.get(a);
        if(charged(i)&&(q==null||q.i!=i||q.t!=t||q.slot!=slot||q.prior!=windup(i)-1||!owns(q)||!valid(q)))return false;
        var r=new Release(a,q,i,slot,null);RELEASE.set(r);
        try{stock.run();return r.stopped;}finally{RELEASE.remove();}
    }
    // A source-specific zero-cast lane. It can prove an empty native row; it cannot own or stop an existing charge.
    static boolean releaseQuiet(Mob a,ManasSkillInstance i,int slot,BooleanSupplier authority,Runnable stock){
        if(RELEASE.get()!=null||HOLD.get()!=null||ScopedGravityGodOrbit.adapter(i)==null||!quietReady(a)
            ||!authority.getAsBoolean())return false;
        var r=new Release(a,null,i,slot,authority);RELEASE.set(r);
        try{stock.run();return r.stopped;}finally{RELEASE.remove();}
    }
    public static boolean enterRelease(LivingEntity a,ManasSkillInstance i,int ticks,int key,int mode){
        var r=RELEASE.get();if(r==null||r.actor!=a)return true;
        if(r.entered||r.instance!=i||r.slot!=key||mode!=0||r.quiet!=null&&!r.quiet.getAsBoolean()
            ||(r.charge==null?ticks<0||ticks>1:ticks!=windup(i)))return false;
        r.entered=true;return true;
    }
    private static boolean circleSkill(Charge q,MagicCircle body){
        // Native projectile setSkill stores NBT; getSkill reconstructs a copy, never instance identity.
        var i=body.getSkill();
        return i!=null&&i.getSkill()==q.i.getSkill()&&q.i.getSkillId().equals(i.getSkillId());
    }
    private static boolean ownCircle(Charge q){
        var b=q.circle;
        return b!=null&&!b.isRemoved()&&b.getOwner()==q.a&&circleSkill(q,b)&&b.getMode()==0
            &&q.w.getEntity(b.getUUID())==b&&q.i.getOrCreateTag().getInt(CIRCLE_TAG)==b.getId();
    }
    public static boolean circleMarked(Entity e){
        return e instanceof MagicCircle b&&CIRCLE_MARKS.contains(b);
    }
    public static boolean circleExpired(Entity e){
        if(!circleMarked(e))return false;
        var b=(MagicCircle)e;
        var q=CHARGES.get(b.getOwner());
        if(q!=null&&q.circle==b&&valid(q)&&ownCircle(q))return false;
        if(q!=null&&q.circle==b)finish(q.a,q.i);else b.discard();
        return true;
    }
    private static void retireCircle(Charge q){
        var b=q.circle;if(b==null)return;
        q.circle=null;
        // The marker is retained as a weak tombstone. Only remove the exact tag we acquired.
        var tag=q.i.getOrCreateTag();
        if(b.getOwner()==q.a&&circleSkill(q,b)&&tag.getInt(CIRCLE_TAG)==b.getId()
            &&(q.w.getEntity(b.getId())==b||q.w.getEntity(b.getId())==null)){
            tag.remove(CIRCLE_TAG);q.i.markDirty();
        }
        if(CIRCLE_MARKS.contains(b))b.discard();
    }
    public static void castCircle(LivingEntity a,ManasSkillInstance i,int mode,Runnable stock){
        var q=CHARGES.get(a);var h=HOLD.get();
        if(h==null||h.a!=a||h.i!=i){
            if(q!=null)foreign(a,q);
            stock.run();return;
        }
        if(q!=h||q.circleCalled||mode!=0||CIRCLE.get()!=null||!valid(q)
            ||(q.circle==null?q.i.getOrCreateTag().getInt(CIRCLE_TAG)!=0:!ownCircle(q)))throw new Declined();
        q.circleCalled=true;CIRCLE.set(q);
        try{stock.run();if(CHARGES.get(a)!=q||!valid(q)||!ownCircle(q))throw new Declined();}
        finally{CIRCLE.remove();}
    }
    public static boolean addCircle(Level w,Entity entity,BooleanSupplier stock){
        var q=CIRCLE.get();
        if(q==null||!(entity instanceof MagicCircle b)||b.getOwner()!=q.a||!circleSkill(q,b))return stock.getAsBoolean();
        if(w!=q.w||b.getClass()!=MagicCircle.class||q.circle!=null
            ||CHARGES.get(q.a)!=q||!valid(q)||!q.w.hasChunkAt(b.blockPosition())
            ||b.getMode()!=0||b.getLife()!=25||b.getApCost()!=0D
            ||b.getMpCost()!=circleMP(q.i)
            ||q.i.getOrCreateTag().getInt(CIRCLE_TAG)!=0)throw new Declined();
        q.circle=b;CIRCLE_MARKS.add(b);
        boolean accepted=false;
        try{
            accepted=stock.getAsBoolean()&&CHARGES.get(q.a)==q&&q.w.getEntity(b.getUUID())==b
                &&!b.isRemoved()&&valid(q);
            if(!accepted)throw new Declined();
            return true;
        }finally{if(!accepted)retireCircle(q);}
    }
    public static boolean released(LivingEntity a){var r=RELEASE.get();return r!=null&&r.actor==a&&r.stopped;}
    public static void nativeCharge(LivingEntity a,long bit,Runnable stock){
        var q=CHARGES.get(a);var h=HOLD.get();
        if(q==null||h!=q||q.a!=a){
            foreign(a,q);stock.run();return;
        }
        var map=ScopedGoldDevilChargeAccess.aci$arcaneCharges();
        if(q.observed||bit==0||bit!=bit(q.i)||!valid(q)||q.value==null&&map.containsKey(a.getUUID())||q.value!=null&&!owns(q))return;
        stock.run();
        var raw=map.get(a.getUUID());long time=q.w.getGameTime();
        if(raw instanceof long[] x&&x.length==2&&x[0]==bit(q.i)&&x[1]==time&&(q.value==null||q.value==x)){
            if(CHARGES.get(a)==q&&!q.foreign){q.value=x;q.time=time;q.observed=true;}
            else if(!q.foreign)map.remove(a.getUUID(),x);
        }
    }
    public static void nativeStop(LivingEntity a,Runnable stock){
        var q=CHARGES.get(a);var r=RELEASE.get();
        if(r==null||r.actor!=a){foreign(a,q);stock.run();return;}
        var ledger=ScopedGoldDevilChargeAccess.aci$arcaneCharges();
        if(!r.entered||r.stopped||r.quiet!=null&&!r.quiet.getAsBoolean()||q!=r.charge||q!=null&&(!owns(q)||!ownCircle(q))
            ||q==null&&ledger.containsKey(a.getUUID()))return;
        stock.run();
        if(!ledger.containsKey(a.getUUID())){
            r.stopped=true;if(q!=null){CHARGES.remove(q.a,q);retireCircle(q);}
        }
    }
    private static void foreign(LivingEntity a,Charge q){
        if(!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        if(q!=null){q.foreign=true;CHARGES.remove(q.a,q);retireCircle(q);}
        ScopedGoldDevil.foreign(a);
    }
    public static void finish(Mob a,ManasSkillInstance i){
        var q=CHARGES.get(a);if(q==null||q.i!=i)return;
        CHARGES.remove(a,q);retireCircle(q);
        if(q.value!=null&&owns(q))ScopedGoldDevilChargeAccess.aci$arcaneCharges().remove(a.getUUID(),q.value);
    }
    static void target(Entity e,Entity next,boolean unload){
        for(var q:new ArrayList<>(CHARGES.values()))if(e.level()==q.w
            &&(e==q.a&&(unload||next!=q.t)||e==q.t&&(unload||next!=q.a)))finish(q.a,q.i);
    }
    static void post(MinecraftServer s){
        for(var q:new ArrayList<>(CHARGES.values()))if(q.w.getServer()==s&&(!valid(q)||!owns(q)||!ownCircle(q)))finish(q.a,q.i);
    }
    static void stopped(MinecraftServer s){
        for(var q:new ArrayList<>(CHARGES.values()))if(q.w.getServer()==s)finish(q.a,q.i);
    }
    private ScopedGoldDevilCharge(){}
}
