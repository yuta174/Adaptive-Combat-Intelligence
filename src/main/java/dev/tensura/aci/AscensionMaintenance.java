package dev.tensura.aci;

import dev.architectury.event.EventResult;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.manascore.skill.impl.SkillStorage;
import io.github.manasmods.tensura.ability.skill.Skill;
import io.github.manasmods.tensura.entity.monster.OrcLordEntity;
import io.github.manasmods.tensura.entity.monster.SalamanderEntity;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.storage.AreaMagiculeHelper;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.EnergyHelper;
import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.util.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.monster.Zombie;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/** Source-only. Four existing native Ascension self-stances; no synthetic MP gain,
 * no forced learning, no projected Player-specific secondary callbacks. */
public final class AscensionMaintenance {
    private static final String TAG="tensura_aci_ascension_maintenance";
    private static final ResourceLocation PRACTICE=ResourceLocation.parse("tensura:strength");
    private static final Set<String> MASTERY_STANCES=Set.of("ascension:eye_of_mind","ascension:great_mage",
        "mysticism:scholar","tensura:sage","tensura:great_sage","tensura:raphael","tensura:analyst",
        "tensura:cook","tensura:mathematician","tensura:fighter");
    private enum Rule{
        DOMINION("magicule_dominion","MagiculeDominionSkill",1,.25,.5),
        RESONANCE("magicule_resonance","MagiculeResonanceSkill",1,.1,.2),
        ATTUNE("magicule_attunement","MagiculeAttunementSkill",1,.05,.1),
        TIMELESS("timeless_mage","TimelessMageSkill",3,29,29);
        final ResourceLocation id,mod;final String type,stem;final int modes;final double basic,mastered;
        Rule(String path,String cls,int modes,double basic,double mastered){
            id=ResourceLocation.parse("ascension:"+path);mod=ResourceLocation.parse("ascension:"+path+"_passive");
            type="com.simplygray.tensuraaddon.skill."+cls;stem=path.toUpperCase(Locale.ROOT);
            this.modes=modes;this.basic=basic;this.mastered=mastered;
        }
        AttributeInstance attr(Mob a){return a.getAttribute(this==TIMELESS?TensuraAttributes.ABILITY_MASTERY_GAIN:TensuraAttributes.MAGICULE_REGENERATION_MULTIPLIER);}
        AttributeModifier.Operation operation(){return this==TIMELESS?AttributeModifier.Operation.ADD_VALUE:AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL;}
        double amount(Mob a,ManasSkillInstance i){return i.isMastered(a)?mastered:basic;}
    }
    private record Config(Field enabled,Field basic,Field mastered){}
    private static final class Profile {
        static final boolean TRUSTED=exact();
        static final Map<Rule,Config> CONFIG=bind();
        private static boolean exact(){
            try{return OfflinePackProjectileProfile.matches()&&StockCastOwnership.pinnedPair()
                &&NightmareDiscovery.hasDigest("ascension","e60daf54c5728a900c65a49bb34723f7b20b4b3efb856a25bae44714cebb35b6");}
            catch(java.io.IOException|java.security.GeneralSecurityException|RuntimeException|LinkageError e){return false;}
        }
        private static Map<Rule,Config> bind(){
            if(!TRUSTED)return Map.of();
            var rs=new EnumMap<Rule,Config>(Rule.class);
            try{
                var c=Class.forName("com.simplygray.tensuraaddon.AddonSkillConfig",false,AscensionMaintenance.class.getClassLoader());
                for(var r:Rule.values()){
                    var f=c.getField(r.stem+(r==Rule.TIMELESS?"_PASSIVE_BONUS":"_BONUS"));
                    rs.put(r,new Config(c.getField(r.stem+"_ENABLED"),f,r==Rule.TIMELESS?f:c.getField(r.stem+"_BONUS_M")));
                }
            }catch(ReflectiveOperationException|RuntimeException|LinkageError e){return Map.of();}
            return Map.copyOf(rs);
        }
    }
    private static boolean config(Rule r){
        var c=Profile.CONFIG.get(r);if(c==null)return false;
        try{return ((ModConfigSpec.BooleanValue)c.enabled.get(null)).get()
            &&((ModConfigSpec.DoubleValue)c.basic.get(null)).get()==r.basic&&((ModConfigSpec.DoubleValue)c.mastered.get(null)).get()==r.mastered;}
        catch(ReflectiveOperationException|RuntimeException|LinkageError e){return false;}
    }
    private static Rule rule(ManasSkillInstance i){
        if(i==null||!(i.getSkill() instanceof Skill k))return null;
        for(var r:Rule.values())if(r.id.equals(i.getSkillId())&&r.type.equals(k.getClass().getName())&&i.getModes()==r.modes)return r;
        return null;
    }
    private static final class Lease{
        final Rule r;final WeakReference<Mob> a,t;final WeakReference<ManasSkillInstance> i;final long until;final double amount;
        AttributeModifier mod;boolean captured,retireAfterCallback;
        Lease(Rule r,Mob a,Mob t,ManasSkillInstance i,long until){
            this.r=r;this.a=new WeakReference<>(a);this.t=new WeakReference<>(t);this.i=new WeakReference<>(i);this.until=until;
            amount=r.amount(a,i);
        }
    }
    private static final Map<Mob,Lease> LIVE=new WeakHashMap<>();
    private static final Map<Mob,Long> NEXT=new WeakHashMap<>();
    private static final Map<ManasSkillInstance,Lease> SEEN=new WeakHashMap<>();
    private static final ThreadLocal<Lease> OWN=new ThreadLocal<>();
    private static boolean valid(Mob a,Mob t,SkillStorage b,ManasSkillInstance i,Rule r){
        if(!Settings.enabled||!Settings.verifiedDefaults||Settings.legacyNativeAdapters||!Settings.ascensionMaintenance||!config(r)
            ||a.getClass()!=(r==Rule.TIMELESS?OrcLordEntity.class:SalamanderEntity.class)||t==null||t.getClass()!=Zombie.class
            ||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()||t.level()!=w
            ||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t||w.getNearestPlayer(a,64)!=null||w.getNearestPlayer(t,64)!=null
            ||a.getTarget()!=t||t.getTarget()!=a||!a.isAlive()||!t.isAlive()||a.isBaby()||t.isBaby()||a.isNoAi()||t.isNoAi()
            ||a.isPassenger()||a.isVehicle()||t.isPassenger()||t.isVehicle()||a.isUsingItem()||a.isShiftKeyDown()
            ||a.isSleeping()||a.distanceToSqr(t)>144||!a.hasLineOfSight(t)||!NativeOwnership.confirmedUnowned(a)
            ||!NativeOwnership.confirmedUnowned(t)||!NativeOwnership.singleOwnerLane(a,t,null)||SerpentLance.summoned(a)||SerpentLance.summoned(t)
            ||!Combat.eligibleBaseDelayedAttack(a,t)||!Combat.ordinaryMovementMob(a)||StockCastOwnership.blocksAci(a)||NativeOrigins.changing(a)
            ||rule(i)!=r||i.shouldRemove()||i.isTemporarySkill()||i.isSubInstance()||i.getMastery()<0||!i.canBeToggled(a)
            ||!i.canInteractSkill(a)||SkillAPI.getSkillsFrom(a)!=b||b.getSkill(r.id).orElse(null)!=i)return false;
        if(r==Rule.TIMELESS){
            var p=b.getSkill(PRACTICE).orElse(null);return p!=null&&StrengthPress.exact(p)&&StrengthPress.enabled(a,p)&&!p.isTemporarySkill()
                &&!p.isSubInstance()&&!p.shouldRemove()&&p.getMastery()>=0&&!p.isMastered(a);
        }
        var x=TensuraStorages.getExistenceFrom(a);double cap=EnergyHelper.getMaxMagicule(a);
        return x!=null&&x.getSleepModeTime()<=0&&!x.isSpiritualForm()&&Double.isFinite(cap)&&cap>0
            &&Double.isFinite(x.getEP())&&x.getEP()>=0&&Double.isFinite(x.getMagicule())&&x.getMagicule()>=cap*.20&&x.getMagicule()<cap*.8;
    }
    private static boolean canStart(Mob a,Mob t,SkillStorage b,ManasSkillInstance i,Rule r){
        if(!valid(a,t,b,i,r)||a.getPersistentData().contains(TAG)||i.isToggled()||i.onCoolDown(0)||!i.canActivateSkill(a,0)
            ||DragonForceModes.carrying(a)||!b.getHeldSkills().isEmpty()||b.getLearnedSkills().size()>128)return false;
        var target=r.attr(a);if(target==null||target.getModifier(r.mod)!=null||target.getValue()<=0||!Double.isFinite(target.getValue()))return false;
        for(var known:b.getLearnedSkills()){
            if(!known.isToggled())continue;
            if(rule(known)!=null||r==Rule.TIMELESS&&known.getSkillId()!=null&&MASTERY_STANCES.contains(known.getSkillId().toString()))return false;
        }
        if(r==Rule.TIMELESS)return true;
        for(var s:Rule.values())if(s!=Rule.TIMELESS&&target.getModifier(s.mod)!=null)return false;
        var data=i.getTag();if(data!=null&&(data.contains("applied_bonus")||data.contains("ticks_toggled")))return false;
        // Pure admission check. The core regen listener applies stock ambient value and caps on its own schedule.
        var area=AreaMagiculeHelper.getMagicule(a,true);
        return Double.isFinite(area)&&area>0&&Double.isFinite(EnergyHelper.CONFIG.areaMagiculeRegen)&&EnergyHelper.CONFIG.areaMagiculeRegen>0;
    }
    static boolean start(Mob a,LivingEntity target,SkillStorage b){
        if(!Settings.ascensionMaintenance||!(target instanceof Mob t)||OWN.get()!=null||LIVE.containsKey(a)
            ||a.level().getGameTime()<NEXT.getOrDefault(a,0L))return false;
        boolean practice=a.getClass()==OrcLordEntity.class;if(!practice&&a.getClass()!=SalamanderEntity.class)return false;
        for(var r:Rule.values()){
            if(practice!=(r==Rule.TIMELESS))continue;
            var i=b.getSkill(r.id).orElse(null);if(i==null||!canStart(a,t,b,i,r))continue;
            long now=a.level().getGameTime();var f=new Lease(r,a,t,i,now+80);NEXT.put(a,now+160);
            boolean ok=false;
            try{
                ok=ExtraToggles.change(a,b,i,true,()->{
                    if(!canStart(a,t,b,i,r))return false;
                    var mark=new CompoundTag();mark.putString("route",r.id.toString());mark.putDouble("amount",f.amount);
                    a.getPersistentData().put(TAG,mark);i.getOrCreateTag().putUUID(TAG,a.getUUID());
                    LIVE.put(a,f);SEEN.put(i,f);OWN.set(f);return true;
                });
            }catch(RuntimeException|LinkageError ignored){}
            finally{
                if(OWN.get()==f){
                    var stat=r.attr(a);f.mod=stat==null?null:stat.getModifier(r.mod);
                    f.captured=shape(f.mod,r,f.amount);
                    var mark=a.getPersistentData().getCompound(TAG);mark.putBoolean("captured",f.captured);a.getPersistentData().put(TAG,mark);
                    OWN.remove();
                    if(!ok||!f.captured||f.retireAfterCallback||!i.isToggled())end(a);
                }
            }
            return ok&&LIVE.get(a)==f;
        }
        return false;
    }
    private static boolean shape(AttributeModifier m,Rule r,double amount){
        return m!=null&&m.operation()==r.operation()&&Double.isFinite(amount)&&m.amount()==amount&&(amount==r.mastered||amount==r.basic);
    }
    private static void end(Mob a){
        if(!a.getPersistentData().contains(TAG)||!Profile.TRUSTED||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        var f=LIVE.get(a);if(f!=null&&OWN.get()==f){f.retireAfterCallback=true;return;}
        var b=SkillAPI.getSkillsFrom(a);if(b==null)return;
        var saved=a.getPersistentData().getCompound(TAG);var id=ResourceLocation.tryParse(saved.getString("route"));
        var i=id==null?null:b.getSkill(id).orElse(null);var r=rule(i);
        if(f!=null){LIVE.remove(a,f);SEEN.values().removeIf(k->k==f);}
        a.getPersistentData().remove(TAG);
        if(r==null||i.getTag()==null||!i.getTag().hasUUID(TAG)||!a.getUUID().equals(i.getTag().getUUID(TAG))
            ||f!=null&&f.i.get()!=i)return;
        i.getTag().remove(TAG);
        var attrib=r.attr(a);var mod=attrib==null?null:attrib.getModifier(r.mod);
        boolean own=saved.getBoolean("captured")&&shape(mod,r,saved.getDouble("amount"))&&(f==null||f.captured&&f.mod==mod);
        if(!i.isToggled())return;
        if(!own&&mod!=null)return; // A foreign record with the same key takes precedence; do not delete it.
        var mark=f==null?new Lease(r,a,null,i,w.getGameTime()):f;OWN.set(mark);
        try{i.setToggled(false);i.onToggleOff(a);b.checkAndMarkDirty(i);}
        finally{OWN.remove();}
    }
    public static void setter(ManasSkillInstance i){
        var f=SEEN.get(i);if(f==null||OWN.get()==f)return;
        var a=f.a.get();if(a!=null)end(a);
    }
    private static void check(Mob a,boolean force){
        if(!a.getPersistentData().contains(TAG)||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        var f=LIVE.get(a);var i=f==null?null:f.i.get();var b=SkillAPI.getSkillsFrom(a);
        if(force||f==null||i==null||b==null||!i.isToggled()||w.getGameTime()>=f.until||!valid(a,f.t.get(),b,i,f.r)
            ||f.r.attr(a)==null||f.r.attr(a).getModifier(f.r.mod)!=f.mod)end(a);
    }
    static void pre(EntityTickEvent.Pre e){if(e.getEntity() instanceof Mob a)check(a,false);}
    static void join(EntityJoinLevelEvent e){if(e.getEntity() instanceof Mob a)check(a,true);}
    static void leave(EntityLeaveLevelEvent e){
        for(var f:new ArrayList<>(LIVE.values())){
            var a=f.a.get();if(a!=null&&(a==e.getEntity()||f.t.get()==e.getEntity()))check(a,true);
        }
    }
    static void target(LivingChangeTargetEvent e){
        if(e.isCanceled()||!(e.getEntity().level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        for(var f:new ArrayList<>(LIVE.values())){
            var a=f.a.get();var t=f.t.get();
            if(a!=null&&(a==e.getEntity()&&t!=e.getNewAboutToBeSetTarget()||t==e.getEntity()&&a!=e.getNewAboutToBeSetTarget()))check(a,true);
        }
    }
    static void register(){
        SkillEvents.REMOVE_SKILL.register((i,e,msg)->{
            if(e instanceof Mob a&&rule(i)!=null)check(a,true);
            return EventResult.pass();
        });
    }
    private AscensionMaintenance(){}
}
