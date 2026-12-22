package dev.tensura.aci;

import dev.architectury.event.EventResult;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.manascore.skill.impl.SkillStorage;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;


import java.lang.ref.WeakReference;
import java.util.*;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.monster.Zombie;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/** Source draft: only the provider's learned self-study toggle. Never issue
 * analysis, tome, appraisal, book, item, copy, or other player actions. */
public final class AddonStudyToggles {
    private static final String TAG="tensura_aci_addon_study_lease";
    private static final int WINDOW=60, SPACING=120;
    private enum Route {
        EYE("ascension:eye_of_mind","com.simplygray.tensuraaddon.skill.EyeOfMindSkill",4,"ascension:eye_of_mind_passive"),
        MAGE("ascension:great_mage","com.simplygray.tensuraaddon.skill.GreatMageSkill",3,"ascension:great_mage_passive"),
        SCHOLAR("mysticism:scholar","io.github.Memoires.mysticism.ability.skill.unique.ScholarSkill",1,"mysticism:scholar");
        final ResourceLocation id,modifier;final String impl;final int modes;
        Route(String id,String impl,int modes,String modifier){
            this.id=ResourceLocation.parse(id);this.impl=impl;this.modes=modes;
            this.modifier=ResourceLocation.parse(modifier);
        }
    }
    private record Attrs(AttributeInstance learning,AttributeInstance mastery,ResourceLocation id){
        AttributeModifier learningMod(){return learning.getModifier(id);}
        AttributeModifier masteryMod(){return mastery.getModifier(id);}
    }
    private static Attrs attrs(Mob a,Route r){
        var learning=a.getAttribute(TensuraAttributes.ABILITY_LEARNING_GAIN);
        var mastery=a.getAttribute(TensuraAttributes.ABILITY_MASTERY_GAIN);
        return learning==null||mastery==null?null:new Attrs(learning,mastery,r.modifier);
    }
    private static boolean trusted(Route r){return r!=null&&OfflinePackProjectileProfile.matches();}
    private static boolean enabled(Route r){
        return Settings.enabled&&Settings.verifiedDefaults&&Settings.addonStudyToggles
            &&!Settings.legacyNativeAdapters&&trusted(r)&&StockCastOwnership.pinnedPair();
    }
    private static boolean worthwhile(AttributeModifier mod){
        return mod!=null&&mod.operation()==AttributeModifier.Operation.ADD_VALUE&&Double.isFinite(mod.amount())&&mod.amount()>0;
    }
    private static boolean practice(Mob a,SkillStorage b,ManasSkillInstance study){
        if(b.getLearnedSkills().size()>128)return false;
        boolean other=false;
        for(var s:b.getLearnedSkills()){
            if(s==study)continue;
            if(route(s)!=null&&s.isToggled())return false;
            if(!s.isTemporarySkill()&&!s.isSubInstance()&&!s.shouldRemove()&&s.getSkillId()!=null
                &&"tensura".equals(s.getSkillId().getNamespace())&&s.getMastery()>=0
                &&s.getMastery()<s.getMaxMastery()&&!s.isMastered(a))other=true;
        }
        return other;
    }
    private static final class Lease {
        final Route route;final WeakReference<Mob> foe;final WeakReference<ManasSkillInstance> skill;final long expires;
        AttributeModifier learning,mastery;
        boolean captured,foreign;
        Lease(Route route,Mob foe,ManasSkillInstance skill,long expires){
            this.route=route;this.foe=new WeakReference<>(foe);this.skill=new WeakReference<>(skill);this.expires=expires;
        }
    }
    private static final Map<Mob,Lease> ACTIVE=new WeakHashMap<>();
    private static final Map<Mob,Long> LAST=new WeakHashMap<>();
    private static final Map<ManasSkillInstance,Lease> OBSERVED=new WeakHashMap<>();
    private static final ThreadLocal<ManasSkillInstance> OUR_SET=new ThreadLocal<>();
    private static Route route(ManasSkillInstance i){
        if(i==null||i.getSkillId()==null)return null;
        for(Route r:Route.values())if(i.getModes()==r.modes&&r.id.equals(i.getSkillId())&&r.impl.equals(i.getSkill().getClass().getName()))return r;
        return null;
    }
    private static boolean same(Mob a,Mob t,SkillStorage b,ManasSkillInstance i,Route r){
        return Settings.enabled&&Settings.verifiedDefaults&&Settings.addonStudyToggles&&!Settings.legacyNativeAdapters
            &&OfflinePackProjectileProfile.matches()&&StockCastOwnership.pinnedPair()
            &&a.getClass()==GoblinEntity.class&&t!=null&&t.getClass()==Zombie.class
            &&a.level() instanceof ServerLevel l&&t.level()==l&&l.getServer().isSameThread()
            &&l.getEntity(a.getUUID())==a&&l.getEntity(t.getUUID())==t
            &&a.getTarget()==t&&t.getTarget()==a&&a.isAlive()&&t.isAlive()&&!a.isBaby()&&!t.isBaby()
            &&!a.isNoAi()&&!t.isNoAi()&&!a.isSleeping()&&!a.isUsingItem()&&!a.isShiftKeyDown()
            &&!a.isPassenger()&&!a.isVehicle()&&!t.isPassenger()&&!t.isVehicle()
            &&l.getNearestPlayer(a,48)==null&&a.hasLineOfSight(t)&&a.distanceToSqr(t)<=144
            &&Combat.eligibleBaseDelayedAttack(a,t)&&Combat.ordinaryMovementMob(a)
            &&!NativeOrigins.changing(a)&&!StockCastOwnership.blocksAci(a)
            &&!SerpentLance.summoned(a)&&!SerpentLance.summoned(t)
            &&NativeOwnership.confirmedUnowned(a)&&NativeOwnership.confirmedUnowned(t)
            &&NativeOwnership.singleOwnerLane(a,t,null)&&SkillAPI.getSkillsFrom(a)==b
            &&b.getSkill(r.id).orElse(null)==i&&route(i)==r&&!i.shouldRemove()&&!i.isTemporarySkill()&&!i.isSubInstance()
            &&i.getMastery()>=0&&b.getHeldSkills().isEmpty()&&!DragonForceModes.carrying(a)
            &&i.canBeToggled(a)&&i.canInteractSkill(a);
    }


    private static boolean canStart(Mob a,Mob t,SkillStorage b,ManasSkillInstance i,Route r){
        if(a.getPersistentData().contains(TAG)||!same(a,t,b,i,r)||i.isToggled()
            ||i.onCoolDown(0)||!i.canActivateSkill(a,0)||!practice(a,b,i)
            ||i.getTag()!=null&&(i.getTag().contains(TAG)||r==Route.EYE&&i.getTag().getBoolean("appraisal_on")))return false;
        var at=attrs(a,r);
        return at!=null&&at.learningMod()==null&&at.masteryMod()==null;
    }
    static boolean start(Mob a,LivingEntity target,SkillStorage b){
        if(!Settings.addonStudyToggles||a.getClass()!=GoblinEntity.class||!(target instanceof Mob t)||OUR_SET.get()!=null
            ||a.getPersistentData().contains(TAG)||ACTIVE.containsKey(a)||a.level().getGameTime()<LAST.getOrDefault(a,0L))return false;
        for(var r:Route.values()){
            if(!enabled(r))continue;
            var i=b.getSkill(r.id).orElse(null);if(i==null||!canStart(a,t,b,i,r))continue;
            long now=a.level().getGameTime();LAST.put(a,now+SPACING);
            try{
                return ExtraToggles.change(a,b,i,true,()->{
                    if(!canStart(a,t,b,i,r))return false;
                    var data=new CompoundTag();data.putString("id",r.id.toString());
                    a.getPersistentData().put(TAG,data);i.getOrCreateTag().putUUID(TAG,a.getUUID());
                    var lease=new Lease(r,t,i,now+WINDOW);ACTIVE.put(a,lease);
                    OBSERVED.put(i,lease);
                    OUR_SET.set(i);return true;
                });
            }catch(RuntimeException|LinkageError unavailable){return false;}
            finally{
                OUR_SET.remove();var lease=ACTIVE.get(a);
                if(lease!=null&&lease.skill.get()==i){
                    var at=attrs(a,r);
                    if(at!=null&&!lease.foreign&&i.isToggled()){
                        lease.learning=at.learningMod();lease.mastery=at.masteryMod();lease.captured=true;
                        var data=a.getPersistentData().getCompound(TAG);data.putBoolean("captured",true);
                        writeSig(data,"learning",lease.learning);writeSig(data,"mastery",lease.mastery);
                        a.getPersistentData().put(TAG,data);
                    }
                    if(!lease.captured||!worthwhile(lease.learning)||!worthwhile(lease.mastery))retire(a,b,i,lease);
                }
            }
        }
        return false;
    }
    private static void writeSig(CompoundTag data,String key,AttributeModifier v){
        data.putBoolean(key+"Set",v!=null);
        if(v!=null){data.putDouble(key+"Amount",v.amount());data.putString(key+"Operation",v.operation().name());}
    }
    private static boolean matches(CompoundTag data,String key,AttributeModifier current){
        if(current==null)return !data.getBoolean(key+"Set");
        return data.getBoolean(key+"Set")&&Double.doubleToLongBits(current.amount())==Double.doubleToLongBits(data.getDouble(key+"Amount"))
            &&current.operation().name().equals(data.getString(key+"Operation"));
    }
    private static boolean marked(Mob a,ManasSkillInstance i,Route r){
        var s=i==null?null:i.getTag();
        return r!=null&&s!=null&&s.hasUUID(TAG)&&a.getUUID().equals(s.getUUID(TAG))
            &&a.getPersistentData().getCompound(TAG).getString("id").equals(r.id.toString());
    }
    private static boolean own(Mob a,SkillStorage b,ManasSkillInstance i,Route r,Lease lease){
        if(!trusted(r)||!marked(a,i,r)||b.getSkill(r.id).orElse(null)!=i)return false;
        var at=attrs(a,r);if(at==null)return false;
        if(lease!=null)return lease.captured&&!lease.foreign&&lease.skill.get()==i&&lease.route==r
            &&at.learningMod()==lease.learning&&at.masteryMod()==lease.mastery;
        var data=a.getPersistentData().getCompound(TAG);
        return data.getBoolean("captured")&&matches(data,"learning",at.learningMod())&&matches(data,"mastery",at.masteryMod());
    }
    private static void retire(Mob a,SkillStorage b,ManasSkillInstance i,Lease lease){
        var r=route(i);
        var saved=ResourceLocation.tryParse(a.getPersistentData().getCompound(TAG).getString("id"));
        var expected=Arrays.stream(Route.values()).filter(x->x.id.equals(saved)).findFirst().orElse(null);
        if(expected!=null&&!trusted(expected))return; // preserve provenance if provider disappears
        boolean marked=marked(a,i,r),ours=marked&&own(a,b,i,r,lease);
        ACTIVE.remove(a);if(lease!=null)OBSERVED.entrySet().removeIf(e->e.getValue()==lease);
        a.getPersistentData().remove(TAG);
        if(marked)i.getOrCreateTag().remove(TAG);
        if(!ours||!i.isToggled())return;
        OUR_SET.set(i);
        try{
            // Safe same-instance cleanup cannot be trapped by silence, a target change or low energy.
            // It calls only the provider's own off callback; no direct modifier writes.
            i.setToggled(false);i.onToggleOff(a);b.checkAndMarkDirty(i);
        }finally{OUR_SET.remove();}
    }
    public static void noticeSetter(ManasSkillInstance i,boolean on){
        if(OUR_SET.get()==i){OUR_SET.remove();return;}
        var lease=OBSERVED.get(i);if(lease!=null)lease.foreign=true;
        var tag=i.getTag();if(tag!=null&&tag.hasUUID(TAG))tag.remove(TAG);
    }
    private static void review(Mob a,boolean force){
        if(!a.getPersistentData().contains(TAG)||!(a.level() instanceof ServerLevel l)||!l.getServer().isSameThread())return;
        var b=SkillAPI.getSkillsFrom(a);if(b==null)return;
        var id=ResourceLocation.tryParse(a.getPersistentData().getCompound(TAG).getString("id"));
        var i=id==null?null:b.getSkill(id).orElse(null);var r=route(i);var lease=ACTIVE.get(a);
        if(force||lease==null||i==null||r==null||l.getGameTime()>=lease.expires||!i.isToggled()
            ||!own(a,b,i,r,lease)||!same(a,lease.foe.get(),b,i,r))retire(a,b,i,lease);
    }
    static void pre(EntityTickEvent.Pre e){if(e.getEntity() instanceof Mob a)review(a,false);}
    static void join(EntityJoinLevelEvent e){if(e.getEntity() instanceof Mob a)review(a,true);}
    static void leave(EntityLeaveLevelEvent e){
        if(e.getEntity() instanceof Mob a)review(a,true);
        for(var v:new ArrayList<>(ACTIVE.entrySet()))
            if(v.getKey()!=null&&e.getEntity()==v.getValue().foe.get())review(v.getKey(),true);
    }
    static void target(LivingChangeTargetEvent e){
        if(e.isCanceled()||!(e.getEntity().level() instanceof ServerLevel l)||!l.getServer().isSameThread()||ACTIVE.isEmpty())return;
        for(var v:new ArrayList<>(ACTIVE.entrySet())){
            var a=v.getKey();var t=v.getValue().foe.get();
            if(a!=null&&(e.getEntity()==a&&e.getNewAboutToBeSetTarget()!=t||e.getEntity()==t&&e.getNewAboutToBeSetTarget()!=a))review(a,true);
        }
    }
    static void register(){
        SkillEvents.REMOVE_SKILL.register((i,e,m)->{
            if(e instanceof Mob a&&marked(a,i,route(i)))review(a,true);
            return EventResult.pass();
        });
    }
    private AddonStudyToggles(){}
}
