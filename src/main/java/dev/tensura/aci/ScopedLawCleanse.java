package dev.tensura.aci;

import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.ability.TensuraSkill;
import io.github.manasmods.tensura.config.ability.skill.ExtraSkillConfig;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import io.github.manasmods.tensura.storage.TensuraStorages;
import java.util.*;
import java.util.function.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;

/** Native base/Add-on self-cleanses only; neither can dispel a foe or tamper with other effects. */
public enum ScopedLawCleanse implements AciApi.Adapter {
    CORE("tensura:law_manipulation","io.github.manasmods.tensura.ability.skill.extra.LawManipulationSkill",2,0),
    NIGHT("trnightmare:law_domination","com.github.hvnbael.trnightmare.ability.skill.extra.LawDominationSkill",4,1);
    public static final String CORE_CLASS="io.github.manasmods.tensura.ability.skill.extra.LawManipulationSkill";
    public static final String NIGHT_CLASS="com.github.hvnbael.trnightmare.ability.skill.extra.LawDominationSkill";
    public interface CoreHook {}
    public interface NightHook {}
    private static final ResourceLocation COOK=ResourceLocation.parse("tensura:cook");
    final ResourceLocation id;final String impl;final int modes,mode;
    ScopedLawCleanse(String id,String impl,int modes,int mode){this.id=ResourceLocation.parse(id);this.impl=impl;this.modes=modes;this.mode=mode;}
    private static final class Trust {
        static final boolean NIGHT_PIN=check();
        private static boolean check(){
            try{return NightmareDiscovery.hasDigest("trnightmare","46b7164fdbbc01e3261d85f8fd967133ae0f9ac3aa4bb1e479c797ae85db0fd0");}
            catch(java.io.IOException|java.security.GeneralSecurityException|RuntimeException|LinkageError unavailable){return false;}
        }
    }
    private static final ThreadLocal<Frame> ACTIVE=new ThreadLocal<>();
    private static final Map<Mob,Long> NEXT=new WeakHashMap<>();
    private record Ailment(Holder<MobEffect> kind,MobEffectInstance instance){}
    private static final class Frame{
        final ScopedLawCleanse rule;final Mob actor,foe;final ManasSkillInstance i;final int key;final Ailment ailment;
        boolean entered,nightEntry,predicateEntered,cleaned;
        Frame(ScopedLawCleanse rule,Mob a,Mob t,ManasSkillInstance i,int key,Ailment ailment){
            this.rule=rule;actor=a;foe=t;this.i=i;this.key=key;this.ailment=ailment;
        }
    }
    static ScopedLawCleanse adapter(ManasSkillInstance i){
        if(i==null||!(i.getSkill() instanceof CoreHook)||!Settings.scopedLawCleanse||!Settings.enabled||!Settings.verifiedDefaults
          ||Settings.legacyNativeAdapters||!OfflinePackProjectileProfile.matches()||!StockCastOwnership.pinnedPair()||!VerifiedLanes.pinnedCore())return null;
        for(var q:values())if(q.id.equals(i.getSkillId())&&q.impl.equals(i.getSkill().getClass().getName())&&q.modes==i.getModes()
            &&(q==CORE||Trust.NIGHT_PIN&&i.getSkill() instanceof NightHook))return q;
        return null;
    }
    private static Ailment ailment(Mob a){
        for(var type:List.of(TensuraMobEffects.getReference(TensuraMobEffects.MAGIC_INTERFERENCE),MobEffects.POISON,MobEffects.WEAKNESS)){
            var e=a.getEffect(type);
            if(e!=null&&e.getDuration()>=20&&!e.isInfiniteDuration()&&type.value().getCategory()==MobEffectCategory.HARMFUL)
                return new Ailment(type,e);
        }
        return null;
    }
    private static boolean legal(ScopedLawCleanse r,Mob a,Mob t,ManasSkillInstance i){
        if(r==null||adapter(i)!=r||a.getClass()!=GoblinEntity.class||t==null||t.getClass()!=Zombie.class
            ||a.getTarget()!=t||t.getTarget()!=a||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()
            ||t.level()!=w||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t||!a.isAlive()||!t.isAlive()
            ||a.isBaby()||t.isBaby()||a.isNoAi()||t.isNoAi()||a.isUsingItem()||a.isSleeping()||a.isShiftKeyDown()
            ||a.isPassenger()||a.isVehicle()||a.distanceToSqr(t)>100||!a.hasLineOfSight(t)
            ||!Combat.eligibleBaseDelayedAttack(a,t)||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)
            ||!NativeOwnership.singleOwnerLane(a,t,null)||StockCastOwnership.blocksAci(a)||NativeOrigins.changing(a)
            ||SerpentLance.summoned(a)||SerpentLance.summoned(t)||w.getNearestPlayer(a,64)!=null||w.getNearestPlayer(t,64)!=null
            ||i.isTemporarySkill()||i.isSubInstance()||i.isToggled()||i.shouldRemove()||i.getMastery()<0||!Double.isFinite(i.getMastery())||!i.canInteractSkill(a)
            ||!(i.getSkill() instanceof TensuraSkill k)||k.getMagiculeCost(a,i,r.mode)!=0||k.getAuraCost(a,i,r.mode)!=0)return false;
        var bag=SkillAPI.getSkillsFrom(a);
        var fx=TensuraStorages.getEffectFrom(a);
        var health=a.getAttribute(Attributes.MAX_HEALTH);
        var nativeCfg=ConfigRegistry.getConfig(ExtraSkillConfig.class).LawManipulation;
        if(bag==null||bag.getSkill(r.id).orElse(null)!=i||fx==null||fx.getSeveranceAmount()!=0||health==null
            ||health.getModifier(COOK)!=null||nativeCfg==null||!Double.isFinite(nativeCfg.cleanseRange)||nativeCfg.cleanseRange<1||nativeCfg.cleanseRange>24)return false;
        var p=a.getEyePosition();
        return w.hasChunksAt(BlockPos.containing(p.subtract(nativeCfg.cleanseRange+1,1,nativeCfg.cleanseRange+1)),
            BlockPos.containing(p.add(nativeCfg.cleanseRange+1,1,nativeCfg.cleanseRange+1)));
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        var r=adapter(i);
        return r!=null&&a.getTarget() instanceof Mob t&&legal(r,a,t,i)&&!i.onCoolDown(r.mode)&&i.canActivateSkill(a,r.mode)
         &&ailment(a)!=null&&a.level().getGameTime()>=NEXT.getOrDefault(a,0L);
    }
    @Override public AciApi.Role role(){return AciApi.Role.BUFF;}
    @Override public int mode(){return mode;}
    @Override public boolean pressed(){return true;}
    @Override public boolean selfOnly(){return true;}
    @Override public int castTicks(Mob a,ManasSkillInstance i){return 0;}
    @Override public double range(Mob a,ManasSkillInstance i){return 1;}
    @Override public double priority(){return 92;}
    @Override public LivingEntity select(Mob a,ManasSkillInstance i){return a;}
    @Override public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return a==t&&candidate(a,i);}
    static boolean press(Mob a,ManasSkillInstance i,int key,BooleanSupplier nativePress){
        var r=adapter(i);
        if(ACTIVE.get()!=null||r==null||!(a.getTarget() instanceof Mob t)||!candidate(a,i))return false;
        var ailment=ailment(a);if(ailment==null)return false;
        var f=new Frame(r,a,t,i,key,ailment);if(!slot(f))return false;
        var ep=TensuraStorages.getExistenceFrom(a);if(ep==null||!Double.isFinite(ep.getMagicule())||!Double.isFinite(ep.getAura()))return false;
        double before=ep.getMagicule(),ap=ep.getAura();int cd=i.getCoolDown(r.mode);
        NEXT.put(a,a.level().getGameTime()+40);
        ACTIVE.set(f);
        try{
            boolean did=nativePress.getAsBoolean();
            return did&&f.cleaned&&a.getEffect(ailment.kind)!=ailment.instance
                &&ep==TensuraStorages.getExistenceFrom(a)&&ep.getMagicule()==before&&ep.getAura()==ap&&cd==i.getCoolDown(r.mode);
        }finally{ACTIVE.remove();}
    }
    private static Frame frame(LivingEntity a){var f=ACTIVE.get();return f!=null&&f.actor==a?f:null;}
    private static boolean slot(Frame f){var b=TensuraStorages.getAbilityFrom(f.actor);return b!=null&&b.isAbilityInActivePreset(f.key,f.i.getSkill(),f.rule.mode);}
    private static boolean valid(Frame f){return legal(f.rule,f.actor,f.foe,f.i)&&slot(f)&&f.actor.getEffect(f.ailment.kind)==f.ailment.instance;}
    public static boolean enterNight(LivingEntity a,ManasSkillInstance i,int key,int mode){
        var f=frame(a);if(f==null||f.i!=i)return true;
        if(f.rule!=NIGHT||f.nightEntry||key!=f.key||mode!=1||!valid(f))return false;
        f.nightEntry=true;return true;
    }
    public static boolean enterBase(LivingEntity a,ManasSkillInstance i,int key,int mode){
        var f=frame(a);if(f==null||f.i!=i)return true;
        if(f.entered||f.rule==NIGHT&&!f.nightEntry||key!=f.key||mode!=0||!valid(f))return false;
        f.entered=true;return true;
    }
    public static boolean special(LivingEntity actor,ManasSkillInstance i){
        var f=frame(actor);
        // These independent branches touch severance or Cook health state. Never admit them in this lane.
        return f==null||f.i!=i||!f.entered;
    }
    public static boolean effect(LivingEntity a,ManasSkillInstance i,LivingEntity t,Predicate<Holder<MobEffect>> filter,Function<Predicate<Holder<MobEffect>>,Boolean> original){
        var f=frame(a);if(f==null||f.i!=i||!f.entered)return original.apply(filter);
        if(f.predicateEntered||t!=f.actor||!valid(f))return false;
        f.predicateEntered=true;
        boolean did=original.apply(h->h.equals(f.ailment.kind)&&valid(f)&&filter.test(h));
        f.cleaned=did&&t.getEffect(f.ailment.kind)!=f.ailment.instance;
        return f.cleaned;
    }
    public static boolean researched(LivingEntity actor){return frame(actor)==null;}
}