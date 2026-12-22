package dev.tensura.aci;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.DoubleSupplier;
import java.util.function.BooleanSupplier;
import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.manascore.skill.impl.SkillStorage;
import io.github.manasmods.tensura.ability.skill.unique.BerserkerSkill;
import io.github.manasmods.tensura.ability.skill.unique.GourmandSkill;
import io.github.manasmods.tensura.config.ability.skill.UniqueSkillConfig;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.world.TensuraGameRules;
import net.minecraft.core.Holder;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import io.github.manasmods.tensura.storage.Alignment;
import io.github.manasmods.tensura.storage.ep.IExistence;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;

/** Authentic temporary native toggle for two stat reads in one real native mob death award. */
public final class ScopedDeathGain {
    public interface Hook {}
    public static final String JINCHURIKI="io.github.Memoires.mysticism.ability.skill.unique.JinchurikiSkill";
    private static final class MysticPin {
        static final boolean OK=digest();
        static boolean digest(){
            try{return NightmareDiscovery.hasDigest("mysticism","61e98fe4666cb2baa35396dca7d4e1bb7e41069f2ddfc4af9799b2bb5eb442d3");}
            catch(java.io.IOException|java.security.GeneralSecurityException|RuntimeException|LinkageError absent){return false;}
        }
    }
    private enum Lane {
        GOURMAND("tensura","gourmand",GourmandSkill.class.getName()),
        BERSERKER("tensura","berserker",BerserkerSkill.class.getName()),
        JIN("mysticism","jinchuriki",JINCHURIKI);
        final ResourceLocation id;
        final String type;
        Lane(String ns,String path,String type){id=ResourceLocation.fromNamespaceAndPath(ns,path);this.type=type;}
        boolean enabled(){return this==JIN?Settings.scopedJinchurikiGain&&MysticPin.OK:Settings.scopedDeathGain;}
        double amount(Mob actor,ManasSkillInstance i){return this==JIN?(i.isMastered(actor)?6D:3D)
            :this==BERSERKER?2D:i.isMastered(actor)?7.5D:3D;}
        boolean exactConfig(ManasSkillInstance i){
            if(this==JIN){
                if(i.getModes()!=2||!Double.isFinite(i.getMastery()))return false;
                try{
                    var f=i.getSkill().getClass().getDeclaredField("CONFIG");if(!f.trySetAccessible())return false;
                    var c=f.get(null);if(c==null)return false;
                    return c.getClass().getField("epGainIncrease").getInt(c)==6
                        &&c.getClass().getField("epGainIncreaseMastered").getInt(c)==11;
                }catch(ReflectiveOperationException|RuntimeException unavailable){return false;}
            }
            var c=ConfigRegistry.getConfig(UniqueSkillConfig.class);
            if(c==null)return false;
            return this==BERSERKER?c.Berserker!=null&&c.Berserker.auraPercentage==2D&&c.Berserker.magiculePercentage==2D:
                c.Gourmand!=null&&c.Gourmand.auraPercentage==3D&&c.Gourmand.magiculePercentage==3D
                &&c.Gourmand.auraPercentageMastered==7.5D&&c.Gourmand.magiculePercentageMastered==7.5D;
        }
    }
    private static final Set<LivingEntity> CREDITED=Collections.newSetFromMap(new WeakHashMap<>());
    private static final ThreadLocal<Call> PENDING=new ThreadLocal<>(), AWARD=new ThreadLocal<>();
    private static final ThreadLocal<Lease> OWNED=new ThreadLocal<>();
    private static final Map<ManasSkillInstance,Lease> JIN_FLAGS=Collections.synchronizedMap(new IdentityHashMap<>());
    private record Call(Mob a,Mob t,DamageSource fatal,double award) {}
    private static final class Lease {
        final Call call; final SkillStorage storage; final Lane lane; final ManasSkillInstance skill;
        final AttributeInstance aura,mp;
        final double expected, rawAura, rawMP;
        final Limits limits;
        volatile AttributeModifier auraMod,mpMod,auraOff,mpOff;
        volatile boolean jinBit,jinForeign;
        int jinWrite;
        boolean jinOff,armed,closing;
        Lease(Call c,SkillStorage s,Lane l,ManasSkillInstance i,AttributeInstance a,AttributeInstance m,double originalAura,double originalMP){
            call=c;storage=s;lane=l;skill=i;aura=a;mp=m;expected=l.amount(c.a,i);rawAura=originalAura;rawMP=originalMP;
            limits=l==Lane.JIN?Limits.capture(c.a):null;
        }
        boolean ownsBoth(){
            return auraMod!=null&&mpMod!=null&&aura.getModifier(lane.id)==auraMod&&mp.getModifier(lane.id)==mpMod
                &&aura.getModifiers().size()==1&&mp.getModifiers().size()==1;
        }
    }
    private static final class Samples {
        final Call call; boolean sampled, ready; double rawMP, mp;
        Samples(Call c){call=c;}
    }
    private static final ThreadLocal<Samples> READS=new ThreadLocal<>();

    private static boolean enabled(){
        return Settings.enabled&&Settings.verifiedDefaults&&!Settings.legacyNativeAdapters&&(Settings.scopedDeathGain||Settings.scopedJinchurikiGain&&MysticPin.OK)
            &&OfflinePackProjectileProfile.matches()&&VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair();
    }
    private static boolean eligible(Call c){
        Mob a=c.a,t=c.t;DamageSource fatal=c.fatal;
        if(!enabled()||a.getClass()!=GoblinEntity.class||t.getClass()!=Zombie.class
            ||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()||t.level()!=w
            ||!Double.isFinite(c.award)||c.award<=0D||c.award>50_000D
            ||!fatal.is(DamageTypes.MOB_ATTACK)||fatal.getDirectEntity()!=a||fatal.getEntity()!=a
            ||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t||t.isAlive()||t.isRemoved()||t.getHealth()!=0F
            ||!a.isAlive()||a.isNoAi()||a.isBaby()||t.isBaby()||a.isPassenger()||a.isVehicle()||t.isPassenger()||t.isVehicle()
            ||a.getTarget()!=t||t.getTarget()!=a||a.distanceToSqr(t)>16||a.isAlliedTo(t)||t.isAlliedTo(a)
            ||w.getNearestPlayer(a,64)!=null||w.getNearestPlayer(t,64)!=null
            ||a.isSleeping()||DragonForceModes.carrying(a)||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)||!NativeOwnership.singleOwnerLane(a,t,null)
            ||SerpentLance.summoned(a)||SerpentLance.summoned(t)||!Combat.ordinaryMovementMob(a)
            ||StockCastOwnership.blocksAci(a)||StockCastOwnership.blocksAci(t)||NativeOrigins.changing(a))return false;
        var x=TensuraStorages.getExistenceFrom(a);var y=TensuraStorages.getExistenceFrom(t);
        // Do not admit native soul, player-carer, or awakening branches. The real
        // max-MP/AP write and its gamerule clamps remain in DeathHandler.
        return x!=null&&y!=null&&!x.isDemonLordSeed()&&!x.isSpiritualForm()&&x.getSleepModeTime()<=0
            &&!y.isSkippingEPDrop()&&Double.isFinite(x.getEP())&&x.getEP()>0D
            &&a.getAttribute(TensuraAttributes.MAX_AURA)!=null&&a.getAttribute(TensuraAttributes.MAX_MAGICULE)!=null
            &&w.getGameRules().getInt(TensuraGameRules.MAX_AP_GAIN)>0&&w.getGameRules().getInt(TensuraGameRules.MAX_MP_GAIN)>0;
    }
    private static boolean sameSlot(Lease f){
        var a=f.call.a;
        return SkillAPI.getSkillsFrom(a)==f.storage&&f.storage.getSkill(f.lane.id).orElse(null)==f.skill;
    }
    private static boolean vacant(Lease f){
        if(!eligible(f.call)||!sameSlot(f)||!f.lane.exactConfig(f.skill)||f.skill.isToggled()
            ||f.lane==Lane.JIN&&(f.limits==null||!f.limits.same(f.call.a))
            ||f.skill.shouldRemove()||f.skill.isTemporarySkill()||f.skill.isSubInstance()||f.skill.getMastery()<0D
            ||f.skill.onCoolDown(0)||!f.skill.canActivateSkill(f.call.a,0)||!f.skill.canInteractSkill(f.call.a)||!f.skill.canBeToggled(f.call.a)
            ||!f.storage.getHeldSkills().isEmpty()
            ||f.aura.getModifiers().size()!=0||f.mp.getModifiers().size()!=0||f.expected!=f.lane.amount(f.call.a,f.skill))return false;
        var slots=TensuraStorages.getAbilityFrom(f.call.a);
        return slots!=null&&!slots.isAbilityInActivePreset(f.skill.getSkill())
            &&f.storage.getLearnedSkills().size()<=128
            &&f.storage.getLearnedSkills().stream().noneMatch(ManasSkillInstance::isToggled);
    }
    public static void fromDeath(LivingEntity a,LivingEntity t,double points,LivingEntity dying,DamageSource fatal,Runnable stock){
        if(PENDING.get()!=null||AWARD.get()!=null||a==null||t==null||fatal==null||t!=dying
            ||!(a instanceof Mob actor)||!(t instanceof Mob target)||!enabled()){stock.run();return;}
        var c=new Call(actor,target,fatal,points);if(!eligible(c)||CREDITED.contains(target)){stock.run();return;}
        PENDING.set(c);
        try{stock.run();}finally{PENDING.remove();}
    }
    public static void withNativeAward(LivingEntity a,LivingEntity t,double points,Runnable stock){
        Call prior=AWARD.get(),candidate=PENDING.get();
        if(prior==null&&candidate==null){stock.run();return;}
        var saved=READS.get();
        var exact=prior==null&&candidate!=null&&candidate.a==a&&candidate.t==t&&candidate.award==points?candidate:null;
        if(exact!=null)PENDING.remove(); // one genuine method entry: same-Goblin nested native awards never borrow it.
        AWARD.set(exact); READS.set(exact==null?null:new Samples(exact));
        try{stock.run();}
        finally{
            if(prior==null)AWARD.remove();else AWARD.set(prior);
            if(saved==null)READS.remove();else READS.set(saved);
        }
    }
    public static double readGain(LivingEntity actor,Holder<Attribute> key,DoubleSupplier stock){
        var arm=OWNED.get();
        if(arm!=null){
            // A callback cannot feed a nested, unmarked native award boosted reads
            // from the short physical attribute window of the original transaction.
            if(arm.call.a==actor&&key==TensuraAttributes.AURA_GAIN&&arm.auraMod!=null
                &&arm.aura.getModifier(arm.lane.id)==arm.auraMod)return arm.rawAura;
            if(arm.call.a==actor&&key==TensuraAttributes.MAGICULE_GAIN&&arm.mpMod!=null
                &&arm.mp.getModifier(arm.lane.id)==arm.mpMod)return arm.rawMP;
            return stock.getAsDouble();
        }
        var s=READS.get();
        if(s==null||s.call.a!=actor)return stock.getAsDouble();
        if(key==TensuraAttributes.MAGICULE_GAIN){
            double nativeRead=stock.getAsDouble();
            if(!s.ready||nativeRead!=s.rawMP)return nativeRead;
            s.ready=false;return s.mp;
        }
        if(key!=TensuraAttributes.AURA_GAIN||s.sampled)return stock.getAsDouble();
        s.sampled=true;
        double baseline=stock.getAsDouble();
        if(!eligible(s.call)||CREDITED.contains(s.call.t)||!Double.isFinite(baseline)||baseline<=0D)return baseline;
        var a=s.call.a;var storage=SkillAPI.getSkillsFrom(a);
        var aura=a.getAttribute(TensuraAttributes.AURA_GAIN);var mp=a.getAttribute(TensuraAttributes.MAGICULE_GAIN);
        if(storage==null||aura==null||mp==null)return baseline;
        final double rawMP=mp.getValue();
        if(!Double.isFinite(rawMP)||rawMP<=0D)return baseline;
        for(var l:Lane.values()){
            var i=storage.getSkill(l.id).orElse(null);
            if(!l.enabled()||i==null||!l.id.equals(i.getSkillId())||!i.getSkill().getClass().getName().equals(l.type)
                ||!(i.getSkill() instanceof Hook))continue;
            var f=new Lease(s.call,storage,l,i,aura,mp,baseline,rawMP);
            if(!vacant(f))continue;
            boolean accepted=false;double ag=Double.NaN,mg=Double.NaN;
            try{
                if(ExtraToggles.change(a,storage,i,true,()->{
                    if(!vacant(f)||aura.getValue()!=baseline||mp.getValue()!=rawMP)return false;
                    f.armed=true;OWNED.set(f);
                    if(l==Lane.JIN){JIN_FLAGS.put(i,f);f.jinWrite=1;}
                    return true;
                })&&f.ownsBoth()&&sameSlot(f)&&i.isToggled()&&eligible(s.call)
                    &&(l!=Lane.JIN||f.jinBit&&!f.jinForeign)){
                    // The native modifier callbacks set the values; read the vanilla
                    // stat algorithm (including clamps), never add a synthetic bonus.
                    ag=stock.getAsDouble();mg=a.getAttributeValue(TensuraAttributes.MAGICULE_GAIN);
                    accepted=Double.isFinite(ag)&&ag>=baseline&&Double.isFinite(mg)&&mg>=rawMP
                        &&(l!=Lane.JIN?ag>baseline||mg>rawMP:positiveNativePair(f,ag,mg));
                }
            }catch(RuntimeException|LinkageError rejected){accepted=false;}
            finally{
                if(f.armed&&!close(f))accepted=false;
            }
            if(accepted&&(l!=Lane.JIN||!f.jinForeign&&positiveNativePair(f,ag,mg))&&sameSlot(f)&&!i.isToggled()&&f.aura.getModifier(l.id)==null&&f.mp.getModifier(l.id)==null
                &&f.aura.getValue()==baseline&&f.mp.getValue()==rawMP&&eligible(s.call)&&CREDITED.add(s.call.t)){
                s.rawMP=rawMP;s.mp=mg;s.ready=true;return ag;
            }
            // If callbacks declined or changed custody, do not retry with another stance in this death.
            return stock.getAsDouble();
        }
        return baseline;
    }
    // For Jinchuriki require that BOTH authored gains survive the exact per-kill gamerule caps;
    // this is a proof/guard only. DeathHandler alone adds the real computed points to the maxima.
    private record Limits(IExistence ep,Alignment alignment,AttributeInstance aura,AttributeInstance mp,
                          double apBase,double mpBase,int apCap,int mpCap){
        static Limits capture(Mob a){
            var ep=TensuraStorages.getExistenceFrom(a);
            var aura=a.getAttribute(TensuraAttributes.MAX_AURA);var mp=a.getAttribute(TensuraAttributes.MAX_MAGICULE);
            if(!(a.level() instanceof ServerLevel w)||ep==null||ep.getAlignment()==null||aura==null||mp==null)return null;
            return new Limits(ep,ep.getAlignment(),aura,mp,aura.getBaseValue(),mp.getBaseValue(),
                w.getGameRules().getInt(TensuraGameRules.MAX_AP_GAIN),w.getGameRules().getInt(TensuraGameRules.MAX_MP_GAIN));
        }
        boolean same(Mob a){
            return a.level() instanceof ServerLevel w&&TensuraStorages.getExistenceFrom(a)==ep&&ep.getAlignment()==alignment
                &&a.getAttribute(TensuraAttributes.MAX_AURA)==aura&&a.getAttribute(TensuraAttributes.MAX_MAGICULE)==mp
                &&aura.getBaseValue()==apBase&&mp.getBaseValue()==mpBase
                &&w.getGameRules().getInt(TensuraGameRules.MAX_AP_GAIN)==apCap
                &&w.getGameRules().getInt(TensuraGameRules.MAX_MP_GAIN)==mpCap;
        }
    }
    private static boolean positiveNativePair(Lease f,double aura,double mp){
        var b=f.limits;
        return b!=null&&b.same(f.call.a)&&aura>f.rawAura&&mp>f.rawMP
            &&improving(f.call.award,f.rawAura,aura,b.alignment.getAuraGainMultiplier(),b.apBase,b.apCap)
            &&improving(f.call.award,f.rawMP,mp,b.alignment.getMagiculeGainMultiplier(),b.mpBase,b.mpCap);
    }
    private static boolean improving(double points,double baseline,double observed,double alignment,double base,double cap){
        if(!Double.isFinite(alignment)||alignment<=0D||!Double.isFinite(base)||base<0D||cap<=0D)return false;
        double ordinary=base+Math.min(cap,points*baseline/100D*alignment);
        double genuine=base+Math.min(cap,points*observed/100D*alignment);
        return Double.isFinite(ordinary)&&Double.isFinite(genuine)&&genuine>ordinary;
    }
    private static boolean ownsJinchurikiBit(Lease f){
        return f.lane==Lane.JIN&&JIN_FLAGS.get(f.skill)==f&&f.jinBit&&!f.jinForeign
            &&sameSlot(f)&&f.skill.isToggled();
    }
    private static void closeJinchuriki(Lease f){
        if(!ownsJinchurikiBit(f))return;
        if(!ExtraToggles.change(f.call.a,f.storage,f.skill,false,()->{
            if(!ownsJinchurikiBit(f))return false;
            f.jinWrite=2;return true;
        })&&ownsJinchurikiBit(f)){
            // Veto preserves all external state; roll back only a still-proven borrowed bit.
            f.jinWrite=2;f.skill.setToggled(false);f.storage.checkAndMarkDirty(f.skill);
        }
    }
    private static boolean close(Lease f){
        try{
            f.closing=true;
            if(f.lane==Lane.JIN)closeJinchuriki(f);
            else if(sameSlot(f)&&f.skill.isToggled()){
                f.skill.setToggled(false);f.skill.onToggleOff(f.call.a);f.storage.checkAndMarkDirty(f.skill);
            }
            return true;
        }catch(RuntimeException|LinkageError rejected){return false;}
        finally{
            try{
                if(ownsModifier(f.aura,f.lane.id,f.auraMod,f.auraOff))f.aura.removeModifier(f.lane.id);
            }finally{
                try{if(ownsModifier(f.mp,f.lane.id,f.mpMod,f.mpOff))f.mp.removeModifier(f.lane.id);}
                finally{if(f.lane==Lane.JIN)JIN_FLAGS.remove(f.skill,f);OWNED.remove();}
            }
        }
    }
    public static void add(LivingEntity a,ManasSkillInstance i,AttributeInstance stat,AttributeModifier mod,Runnable stock){
        var f=OWNED.get();
        if(f==null||f.call.a!=a||f.skill!=i){stock.run();return;}
        if(f.closing||mod==null||!f.lane.id.equals(mod.id())||mod.operation()!=AttributeModifier.Operation.ADD_VALUE
            ||mod.amount()!=f.expected||stat.getModifier(f.lane.id)!=null||!sameSlot(f)
            ||!eligible(f.call)||!i.isToggled())return;
        if(stat==f.aura&&f.auraMod==null)f.auraMod=mod;
        else if(stat==f.mp&&f.mpMod==null)f.mpMod=mod;
        else return;
        stock.run();
    }
    public static boolean remove(LivingEntity a,ManasSkillInstance i,AttributeInstance stat,ResourceLocation id,BooleanSupplier stock){
        var f=OWNED.get();
        if(f==null||f.call.a!=a||f.skill!=i)return stock.getAsBoolean();
        if(!f.closing||!f.lane.id.equals(id))return false;
        var our=stat==f.aura?f.auraMod:stat==f.mp?f.mpMod:null;
        return our!=null&&stat.getModifier(id)==our&&stock.getAsBoolean();
    }
    public static void jinWrite(ManasSkillInstance i,boolean on,boolean setter,Runnable stock){
        var f=JIN_FLAGS.get(i);
        if(f==null){stock.run();return;}
        if(setter&&OWNED.get()==f&&!f.jinForeign&&f.jinWrite==(on?1:2)){
            f.jinWrite=0;
            if(on&&!i.isToggled()){
                f.jinBit=true;stock.run();return;
            }
            if(!on&&f.jinBit&&i.isToggled()){
                stock.run();f.jinBit=false;f.jinOff=true;return;
            }
        }
        f.jinForeign=true;f.jinBit=false;stock.run();
    }
    public static boolean jinSaveBit(ManasSkillInstance i,String key,boolean raw){
        var f=JIN_FLAGS.get(i);
        return raw&&(f==null||!f.jinBit||f.jinForeign||!"Toggled".equals(key));
    }
    public static void jinOffAdd(LivingEntity actor,ManasSkillInstance i,AttributeInstance stat,AttributeModifier mod,Runnable stock){
        var f=OWNED.get();
        if(f==null||f.lane!=Lane.JIN||f.call.a!=actor||f.skill!=i){stock.run();return;}
        if(!f.closing||!f.jinOff||f.jinForeign||i.isToggled()||!sameSlot(f)||mod==null||!f.lane.id.equals(mod.id())
            ||mod.amount()!=f.expected||mod.operation()!=AttributeModifier.Operation.ADD_VALUE)return;
        // Mysticism 2.2.1 OFF replaces, rather than removes, its own two gain keys.
        // Accept only a replacement of our exact ON object, then retire the exact OFF result.
        var prior=stat==f.aura?f.auraMod:stat==f.mp?f.mpMod:null;
        if(prior==null||stat.getModifier(f.lane.id)!=prior)return;
        if(stat==f.aura)f.auraOff=mod;else f.mpOff=mod;
        stock.run();
    }
    public static ListTag jinSaveAttrs(LivingEntity a,ListTag list){
        Lease f=null;
        synchronized(JIN_FLAGS){for(var live:JIN_FLAGS.values())if(live.call.a==a){f=live;break;}}
        if(f==null)return list;
        clipSaved(list,TensuraAttributes.AURA_GAIN,f.aura,f.auraMod,f.lane.id);
        clipSaved(list,TensuraAttributes.AURA_GAIN,f.aura,f.auraOff,f.lane.id);
        clipSaved(list,TensuraAttributes.MAGICULE_GAIN,f.mp,f.mpMod,f.lane.id);
        clipSaved(list,TensuraAttributes.MAGICULE_GAIN,f.mp,f.mpOff,f.lane.id);
        return list;
    }
    private static boolean ownsModifier(AttributeInstance at,ResourceLocation id,AttributeModifier on,AttributeModifier off){
        var current=at.getModifier(id);return current!=null&&(current==on||current==off);
    }
    private static void clipSaved(ListTag list,Holder<Attribute> key,AttributeInstance at,AttributeModifier mod,ResourceLocation id){
        var r=key.unwrapKey().orElse(null);
        if(r==null||mod==null||at.getModifier(id)!=mod)return;
        var encoded=mod.save();
        for(int n=0;n<list.size();n++){
            var item=list.getCompound(n);
            if(!item.getString("id").equals(r.location().toString()))continue;
            var mods=item.getList("modifiers",Tag.TAG_COMPOUND);
            for(int m=mods.size()-1;m>=0;m--)if(encoded.equals(mods.getCompound(m)))mods.remove(m);
        }
    }
    private ScopedDeathGain(){}
}
