package dev.tensura.aci;

import com.github.hvnbael.trnightmare.config.ability.skill.WoeConfig;
import dev.tensura.aci.mixin.ScopedWoeRestAccess;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.TensuraSkill;
import io.github.manasmods.tensura.ability.magic.spiritual.space.TeleportMagic;
import io.github.manasmods.tensura.ability.skill.Skill;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.entity.monster.WingedCatEntity;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.EnergyHelper;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/** One actual base Woe Rest hold and its original mode-0 release; no bank or resource simulation. */
public enum ScopedWoeRest implements AciApi.Adapter {
    INPUT;
    public static final String NATIVE="com.github.hvnbael.trnightmare.ability.skill.unique.woe.AbstractWoeSkill";
    public static final String POWERS="com.github.hvnbael.trnightmare.ability.skill.unique.woe.WoePowers";
    private static final String TYPE="com.github.hvnbael.trnightmare.ability.skill.unique.WoeSkill",KEY="woe.stored";
    private static final ResourceLocation ID=ResourceLocation.parse("trnightmare:woe"),TELEPORT=ResourceLocation.parse("tensura:teleport");
    public interface Woven {}
    private static final int LAST=20;
    private static final class Pins {
        static final boolean EXACT=VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()&&
            OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11);
    }
    private static final IdentityHashMap<Mob,Flow> HELD=new IdentityHashMap<>();
    private static final IdentityHashMap<Object,Flow> RECORDS=new IdentityHashMap<>();
    private static final ThreadLocal<Flow> CURRENT=new ThreadLocal<>();
    private static final class Declined extends RuntimeException {Declined(){super(null,null,false,false);}}
    private static final class Flow {
        final Mob a,t;final ServerLevel w;final ManasSkillInstance i,foeSkill;final Object hold;final int slot;
        final long start;final double max;
        int tick=-1,published=-1;Object record;MobEffectInstance carrier;
        boolean release,releaseCommitted,retired,ended,deposit;boolean blockade;
        Flow(Mob a,Mob t,ManasSkillInstance i,ManasSkillInstance foeSkill,Object hold,int slot){
            this.a=a;this.t=t;this.i=i;this.foeSkill=foeSkill;this.hold=hold;this.slot=slot;
            w=(ServerLevel)a.level();start=w.getGameTime();max=EnergyHelper.getMaxMagicule(a);
        }
    }
    public AciApi.Role role(){return AciApi.Role.CONTROL;}
    public int mode(){return 0;}
    public int castTicks(Mob a,ManasSkillInstance i){return LAST+1;}
    public double range(Mob a,ManasSkillInstance i){return 8D;}
    public double priority(){return 54D;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return t==a.getTarget()&&candidate(a,i);}
    static ScopedWoeRest adapter(ManasSkillInstance i){
        return Settings.enabled&&Settings.verifiedDefaults&&Settings.scopedWoeRest&&!Settings.legacyNativeAdapters&&
            Pins.EXACT&&i!=null&&ID.equals(i.getSkillId())&&i.getSkill() instanceof Woven&&
            TYPE.equals(i.getSkill().getClass().getName())&&i.getModes()==2?INPUT:null;
    }
    private static ManasSkillInstance own(Mob m,ResourceLocation id){
        var storage=SkillAPI.getSkillsFrom(m);return storage==null?null:storage.getSkill(id).orElse(null);
    }
    private static boolean normal(ManasSkillInstance i){
        return i!=null&&!i.isTemporarySkill()&&!i.isSubInstance()&&!i.shouldRemove()&&!i.isToggled()&&
            Double.isFinite(i.getMastery())&&i.getMastery()>=0D;
    }
    private static ManasSkillInstance nativeMove(Mob t){
        var i=own(t,TELEPORT);return normal(i)&&i.getSkill().getClass()==TeleportMagic.class&&i.getModes()>0?i:null;
    }
    private static boolean hasUltimate(Mob t){
        var storage=SkillAPI.getSkillsFrom(t);
        return storage==null||storage.getLearnedSkills().stream().anyMatch(i->i.getMastery()>=0&&
            i.getSkill() instanceof Skill s&&s.getType()==Skill.SkillType.ULTIMATE);
    }
    private static boolean pair(Mob a,Mob t,ManasSkillInstance i,ManasSkillInstance foeSkill){
        return a.getClass()==GoblinEntity.class&&t.getClass()==WingedCatEntity.class&&adapter(i)==INPUT&&
            normal(i)&&own(a,ID)==i&&!i.isMastered(a)&&i.canActivateSkill(a,0)&&i.canInteractSkill(a)&&!i.onCoolDown(0)&&
            foeSkill!=null&&nativeMove(t)==foeSkill&&!hasUltimate(t)&&
            a.level() instanceof ServerLevel w&&w.getServer().isSameThread()&&t.level()==w&&
            w.getEntity(a.getUUID())==a&&w.getEntity(t.getUUID())==t&&a.isAlive()&&t.isAlive()&&!a.isRemoved()&&!t.isRemoved()&&
            a.getTarget()==t&&t.getTarget()==a&&a.canAttack(t)&&t.canAttack(a)&&!a.isAlliedTo(t)&&!t.isAlliedTo(a)&&
            a.hasLineOfSight(t)&&a.distanceToSqr(t)<=64D&&a.onGround()&&!a.isUsingItem()&&!a.isShiftKeyDown()&&
            !a.isBaby()&&!t.isBaby()&&!a.isNoAi()&&!t.isNoAi()&&!a.isPassenger()&&!a.isVehicle()&&!t.isPassenger()&&!t.isVehicle()&&
            !SerpentLance.summoned(a)&&!SerpentLance.summoned(t)&&!NativeOrigins.changing(a)&&!NativeOrigins.changing(t)&&
            NativeOwnership.confirmedUnowned(a)&&NativeOwnership.confirmedUnowned(t)&&NativeOwnership.singleOwnerLane(a,t,null)&&
            !StockCastOwnership.blocksAci(a);
    }
    private static boolean config(){
        var c=WoeConfig.get();return c!=null&&!c.affectAllies&&c.restCapShare==.5D&&c.restReleaseShare==.5D&&
            c.restFillPercentPerSecond==1D&&c.restFieldSize==32D&&c.masteredRestFieldSize==48D&&c.restMasterySeconds==10;
    }
    private static double bank(ManasSkillInstance i){var tag=i.getTag();return tag==null?0D:tag.getDouble(KEY);}
    private static boolean starting(Mob a,Mob t,ManasSkillInstance i){
        var p=TensuraStorages.getExistenceFrom(a);var max=EnergyHelper.getMaxMagicule(a);
        if(p==null||!Double.isFinite(p.getMagicule())||!Double.isFinite(max)||max<=0D||
            p.getMagicule()<0D||p.getMagicule()>max*.40D||bank(i)!=0D||t.hasEffect(blockadeKind())||
            ScopedWoeRestAccess.aci$resting().containsKey(a.getUUID()))return false;
        var skill=(TensuraSkill)i.getSkill();
        return skill.getMagiculeCost(a,i,0)==0D&&skill.getAuraCost(a,i,0)==0D;
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        if(!(a.getTarget() instanceof Mob t)||!config()||!pair(a,t,i,nativeMove(t)))return false;
        var f=HELD.get(a);
        return f==null?starting(a,t,i):f.a==a&&f.t==t&&f.i==i&&!f.retired;
    }
    private static net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect> blockadeKind(){
        return TensuraMobEffects.getReference(TensuraMobEffects.SPATIAL_BLOCKADE);
    }
    private static boolean scope(Flow f){
        return !f.retired&&f.a.level()==f.w&&config()&&pair(f.a,f.t,f.i,f.foeSkill);
    }
    private static boolean exact(Flow f){
        var b=TensuraStorages.getAbilityFrom(f.a);var store=SkillAPI.getSkillsFrom(f.a);
        return scope(f)&&!f.ended&&HELD.get(f.a)==f&&b!=null&&store!=null&&store.getHeldSkills().stream().anyMatch(nativeHold->nativeHold==f.hold)&&
            b.isAbilityInActivePreset(f.slot,f.i.getSkill(),0)&&f.w.getGameTime()-f.start<=LAST+2;
    }
    static boolean hold(Mob a,LivingEntity original,ManasSkillInstance i,Object holding,int slot,int elapsed,
            BooleanSupplier nativeHeld,Runnable nativeRelease){
        if(CURRENT.get()!=null||!(original instanceof Mob t)||elapsed<0||elapsed>LAST)return false;
        var f=HELD.get(a);
        if(f==null){
            if(elapsed!=0||!candidate(a,i))return false;
            f=new Flow(a,t,i,nativeMove(t),holding,slot);HELD.put(a,f);
        }
        if(f.t!=t||f.i!=i||f.hold!=holding||f.slot!=slot||f.tick+1!=elapsed||!exact(f)){
            end(f,false);return false;
        }
        f.tick=elapsed;CURRENT.set(f);
        try{
            if(!nativeHeld.getAsBoolean()||!exact(f)||f.record==null||ScopedWoeRestAccess.aci$resting().get(a.getUUID())!=f.record){
                end(f,false);return false;
            }
            if(elapsed<LAST)return true;
            if(!f.deposit||!f.blockade){end(f,false);return false;}
            f.release=true;nativeRelease.run();
            end(f,f.releaseCommitted);return false;
        }catch(Declined invalid){end(f,false);return false;}finally{CURRENT.remove();}
    }
    private static void end(Flow f,boolean completed){
        if(f.ended)return;
        f.ended=true;f.retired=!completed;HELD.remove(f.a,f);
        if(f.record!=null){
            ScopedWoeRestAccess.aci$resting().remove(f.a.getUUID(),f.record);RECORDS.remove(f.record);
            f.record=null;
        }
        if(!completed)ScopedNightmareHybridStatus.revoke(f);
    }
    static void finish(Mob a){var f=HELD.get(a);if(f!=null)end(f,false);}
    static void tick(EntityTickEvent.Post event){
        if(!(event.getEntity() instanceof Mob a)||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        var f=HELD.get(a);var store=SkillAPI.getSkillsFrom(a);
        if(f!=null&&(!scope(f)||store==null||!store.getHeldSkills().stream().anyMatch(nativeHold->nativeHold==f.hold)||w.getGameTime()-f.start>LAST+2))end(f,false);
    }
    static void leave(EntityLeaveLevelEvent event){
        if(!(event.getLevel() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        for(var f:List.copyOf(HELD.values()))if(event.getEntity()==f.a||event.getEntity()==f.t)end(f,false);
    }
    static void stopped(ServerStoppedEvent event){
        for(var f:List.copyOf(HELD.values()))if(f.w.getServer()==event.getServer())end(f,false);
    }
    public static Object publish(Map<?,?> map,Object key,Object value,Supplier<Object> stock){
        var f=CURRENT.get();Object old=map.get(key);
        if(f==null||f.release||!f.a.getUUID().equals(key)){
            Object out=stock.get();var foreign=RECORDS.remove(old);
            if(foreign!=null)end(foreign,false);
            return out;
        }
        if(f.release||f.published==f.tick||!exact(f)||map!=ScopedWoeRestAccess.aci$resting()||old!=f.record)throw new Declined();
        Object result=stock.get();
        if(map.get(key)!=value)throw new Declined();
        if(old!=null)RECORDS.remove(old);
        f.record=value;f.published=f.tick;RECORDS.put(value,f);return result;
    }
    public static Object retire(Map<?,?> map,Object key,Supplier<Object> stock){
        var f=CURRENT.get();
        if(f==null||!f.release||!f.a.getUUID().equals(key)){
            var live=map.get(key);Object result=stock.get();var previous=RECORDS.remove(live);
            if(previous!=null)end(previous,false);
            return result;
        }
        if(!f.release||f.record==null||map.get(key)!=f.record)return null;
        var out=stock.get();f.releaseCommitted=out==f.record;RECORDS.remove(f.record);f.record=null;return out;
    }
    public static boolean allowsNativeBlockade(Object record,Entity checked){
        var f=RECORDS.get(record);
        return f==null||f.t==checked&&scope(f)&&ScopedWoeRestAccess.aci$resting().get(f.a.getUUID())==record;
    }
    public static List<LivingEntity> roster(LivingEntity a,List<LivingEntity> found){
        var f=CURRENT.get();if(f==null||f.a!=a)return found;
        return exact(f)&&found.stream().anyMatch(t->t==f.t)?List.of(f.t):List.of();
    }
    public static boolean nativeBlockade(LivingEntity t,MobEffectInstance e,Entity source,BooleanSupplier stock){
        var f=CURRENT.get();
        if(f==null||source!=f.a)return stock.getAsBoolean();
        if(!exact(f)||t!=f.t||!e.is(blockadeKind())||e.getDuration()!=30||e.getAmplifier()!=0)return false;
        boolean placed=ScopedNightmareHybridStatus.plainRefresh(f,t,e,30,0,()->scope(f),stock);
        if(placed){f.blockade=true;f.carrier=f.t.getEffect(blockadeKind());}
        return placed;
    }
    public static void deposit(CompoundTag tag,String key,double after,Runnable stock){
        var f=CURRENT.get();
        if(f==null||tag!=f.i.getTag()||!KEY.equals(key)){stock.run();return;}
        if(f.tick!=LAST||f.release||f.deposit||!exact(f)||!f.blockade||f.carrier==null||f.t.getEffect(blockadeKind())!=f.carrier||
            ScopedNightmareHybridStatus.capture(f.t,f.carrier)==null||tag.getDouble(KEY)!=0D||!Double.isFinite(after)||
            Double.compare(f.max,EnergyHelper.getMaxMagicule(f.a))!=0||after!=f.max/100D)throw new Declined();
        stock.run();f.deposit=tag.getDouble(KEY)==after;
    }
}
