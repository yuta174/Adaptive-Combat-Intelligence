package dev.tensura.aci;

import com.github.hvnbael.trnightmare.ability.magic.water.HealingWatersMagic;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmareWaterMagicConfig;
import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.BooleanSupplier;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;

/** Single-recipient authority for an audited, synchronous native held recovery callback. */
public enum NativeRecoveryPulses implements AciApi.Adapter {
    WATERS;
    private static final ResourceLocation WATER_ID=ResourceLocation.parse("trnightmare:healing_waters");
    private static final String WATER_CLASS="com.github.hvnbael.trnightmare.ability.magic.water.HealingWatersMagic";
    static final int LIMIT=10;
    private static final class Install {
        static final boolean MATCH=OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11);
    }
    private static final ThreadLocal<Pulse> ACTIVE=new ThreadLocal<>();
    private static final class Pulse {
        final NativeRecoveryPulses route;final Mob actor;final LivingEntity recipient,foe;
        final ManasSkillInstance skill;final int key;boolean selected,paid;
        Pulse(NativeRecoveryPulses route,Mob actor,LivingEntity recipient,LivingEntity foe,ManasSkillInstance skill,int key) {
            this.route=route;this.actor=actor;this.recipient=recipient;this.foe=foe;this.skill=skill;this.key=key;
        }
    }
    static NativeRecoveryPulses adapter(ManasSkillInstance i) {
        if(!Settings.enabled||!Settings.recoveryPulses||!Settings.verifiedDefaults||!Settings.nightmaresMagic
           ||Settings.legacyNativeAdapters||!WATER_ID.equals(i.getSkillId())||!Install.MATCH||!StockCastOwnership.pinnedPair())return null;
        return i.getModes()==1&&i.getSkill().getClass().getName().equals(WATER_CLASS)?WATERS:null;
    }
    private static boolean ordinary(LivingEntity e) {
        return e!=null && e.getClass()==GoblinEntity.class && e.isAlive() && !e.isBaby()
            && !e.isPassenger() && !e.isVehicle() && !NativeOrigins.changing((Mob)e)
            && NativeOwnership.confirmedUnowned(e);
    }
    private static boolean waterProfile(Mob a){
        try{
            var cfg=ConfigRegistry.getConfig(NightmareWaterMagicConfig.class).HealingWaters;
            return cfg.spellRadius==12 && cfg.healthPerMagicule==5 && cfg.maxHealthPerSecond==100
              && !a.isInWater() && HealingWatersMagic.waterBoost(a)==1;
        }catch(RuntimeException|LinkageError absent){return false;}
    }
    static boolean candidate(Mob a,ManasSkillInstance i) {
        if(adapter(i)!=WATERS||!ordinary(a)||!(a.level() instanceof ServerLevel l)||!l.getServer().isSameThread()
           ||a.isNoAi()||a.isSleeping()||a.isShiftKeyDown()||a.isUsingItem()||((GoblinEntity)a).isOrderedToSit()
           ||Combat.operatorDisabled(a)||StockCastOwnership.blocksAci(a)
           ||i.isTemporarySkill()||i.isToggled()||i.shouldRemove()||i.getMastery()<0||i.onCoolDown(0)
           ||!waterProfile(a)) return false;
        var store=SkillAPI.getSkillsFrom(a);
        return store!=null&&store.getSkill(WATER_ID).orElse(null)==i;
    }
    private static boolean teamCombat(Mob a,LivingEntity foe) {
        return foe!=null&&foe.getClass()==Zombie.class&&!foe.isBaby()&&foe.isAlive()
          &&Combat.currentHostile(a)==foe&&a.getTarget()==foe
          &&a.distanceToSqr(foe)<=144 &&NativeOwnership.confirmedUnowned(foe);
    }
    private static boolean untouchedMaxima(LivingEntity r) {
        for(var key:List.of(Attributes.MAX_HEALTH,TensuraAttributes.MAX_SPIRITUAL_HEALTH)) {
            var att=r.getAttribute(key);
            if(att!=null&&att.getModifiers().stream().anyMatch(m->m.amount()<0))return false;
        }
        return true; // native cleanup is deliberately a no-op in the qualified lane
    }
    private static double pulseMana(LivingEntity r){
        return r==null?Double.POSITIVE_INFINITY:Math.min(5,r.getMaxHealth()-r.getHealth())/5.0;
    }
    private static boolean recipient(Mob a,LivingEntity r,LivingEntity foe) {
        if(!ordinary(r)||r.level()!=a.level()||!(((ServerLevel)a.level()).getEntity(r.getUUID())==r)
            ||r.getHealth()>=r.getMaxHealth()*.75f||!untouchedMaxima(r))return false;
        if(r!=a&&(a.getTeam()==null||r.getTeam()!=a.getTeam()||!a.isAlliedTo(r)||!r.isAlliedTo(a)
          ||Combat.operatorDisabled((Mob)r)||StockCastOwnership.blocksAci((Mob)r)
          ||a.distanceToSqr(r)>36||!a.hasLineOfSight(r)||!teamCombat(a,foe)))return false;
        var x=TensuraStorages.getExistenceFrom(a);
        return x!=null&&Double.isFinite(x.getMagicule())&&pulseMana(r)>0&&x.getMagicule()>=pulseMana(r);
    }
    LivingEntity pick(Mob a,ManasSkillInstance i){
        if(!candidate(a,i))return null;
        final var foe=Combat.currentHostile(a);
        if(recipient(a,a,foe))return a;
        if(a.getTeam()==null||!teamCombat(a,foe))return null;
        return a.level().getEntitiesOfClass(GoblinEntity.class,a.getBoundingBox().inflate(6),r->r!=a&&recipient(a,r,foe))
                .stream().min(Comparator.comparingDouble((LivingEntity r)->r.getHealth()/r.getMaxHealth())
                    .thenComparingInt(LivingEntity::getId)).orElse(null);
    }
    public AciApi.Role role(){return AciApi.Role.HEAL;}
    public int mode(){return 0;}
    public boolean defensive(){return true;}
    public double priority(){return 90;}
    public double range(Mob a,ManasSkillInstance i){return 6;}
    public int castTicks(Mob a,ManasSkillInstance i){return 0;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return null;}
    public double estimatedMagiculeCost(Mob a,LivingEntity r,ManasSkillInstance i,double nativeCost){return pulseMana(r);}
    public boolean eligible(Mob a,LivingEntity r,ManasSkillInstance i){
        return candidate(a,i)&&recipient(a,r,Combat.currentHostile(a));
    }

    boolean hold(Mob a,LivingEntity r,LivingEntity foe,ManasSkillInstance i,int key,int duration,BooleanSupplier nativeHeld){
        if(duration<0||duration>=LIMIT||ACTIVE.get()!=null)return false;
        var p=new Pulse(this,a,r,foe,i,key);
        if(!authorized(p))return false;
        ACTIVE.set(p);
        try{
            boolean nativeKeeps=nativeHeld.getAsBoolean();
            return nativeKeeps&&p.selected&&p.paid&&duration+1<LIMIT&&authorized(p);
        }finally{ACTIVE.remove();}
    }
    private static boolean authorized(Pulse p){
        if(!candidate(p.actor,p.skill)||!recipient(p.actor,p.recipient,p.foe))return false;
        var slots=TensuraStorages.getAbilityFrom(p.actor);
        return slots!=null&&slots.isAbilityInActivePreset(p.key,p.skill.getSkill(),0);
    }
    /** Do not add a recipient to the provider's collection: it must have admitted the exact same object. */
    public static List<LivingEntity> restrict(NativeRecoveryPulses route,List<LivingEntity> nativeList,LivingEntity actor,ManasSkillInstance i,int mode){
        var p=ACTIVE.get();if(p==null||p.route!=route||p.actor!=actor||p.skill!=i||mode!=0)return nativeList;
        var one=new ArrayList<LivingEntity>(1);
        if(!p.selected&&authorized(p)&&nativeList.stream().anyMatch(r->r==p.recipient)) {
            p.selected=true;one.add(p.recipient);
        }
        return one; // native Waters sorts and removes elements before its own heal/debit
    }
    /** No ACI resource writes. The original native call retains final payment authority. */
    public static boolean outOfEnergy(NativeRecoveryPulses route,LivingEntity actor,ManasSkillInstance i,double ap,double mp,BooleanSupplier nativeCost){
        var p=ACTIVE.get();if(p==null||p.route!=route||p.actor!=actor||p.skill!=i)return nativeCost.getAsBoolean();
        if(!p.selected||p.paid||!authorized(p)||ap!=0||Double.compare(mp,pulseMana(p.recipient))!=0)return true;
        boolean exhausted=nativeCost.getAsBoolean();p.paid=!exhausted;return exhausted;
    }
}
