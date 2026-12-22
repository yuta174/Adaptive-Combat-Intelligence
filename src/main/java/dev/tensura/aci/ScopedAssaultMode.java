package dev.tensura.aci;

import com.github.hvnbael.trnightmare.config.ability.skill.NightmareIntrinsicSkillConfig;
import com.github.hvnbael.trnightmare.registry.NightmareMobEffects;
import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.race.api.ManasRaceInstance;
import io.github.manasmods.manascore.race.api.RaceAPI;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.manascore.skill.api.SkillEvents;
import io.github.manasmods.manascore.skill.impl.SkillStorage;
import io.github.manasmods.tensura.ability.TensuraSkill;
import io.github.manasmods.tensura.damage.TensuraDamageHelper;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.storage.ability.AbilitySlot;
import io.github.manasmods.tensura.storage.ep.IExistence;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

/** Fresh native Assault Mode award. After commit stock owns the entire transformation and its real consequences. */
public final class ScopedAssaultMode {
    public static final String IMPL="com.github.hvnbael.trnightmare.ability.skill.intrinsic.AssaultModeSkill";
    public interface Woven {}
    private static final ResourceLocation ID=ResourceLocation.parse("trnightmare:assault_mode");
    private static final String EP="trnightmare.assault_ep";
    private static final int NORMAL=3600, MASTERED=7200, COOLDOWN=1200;
    private static final class Pins{
        static final boolean EXACT=VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()
            &&OfflinePackProjectileProfile.matchesManifest("/aci/profiles/skeleton-250.sha256",68);
    }
    private record Stat(Holder<Attribute> key,double amount,AttributeModifier.Operation operation){}
    private static final List<Stat> STATS=List.of(
        new Stat(Attributes.ATTACK_DAMAGE,12D,AttributeModifier.Operation.ADD_VALUE),
        new Stat(Attributes.ARMOR,20D,AttributeModifier.Operation.ADD_VALUE),
        new Stat(Attributes.MOVEMENT_SPEED,(double).05F,AttributeModifier.Operation.ADD_VALUE),
        new Stat(TensuraAttributes.MAX_MAGICULE,1D,AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL),
        new Stat(TensuraAttributes.MAX_AURA,1D,AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL),
        new Stat(TensuraAttributes.LIMITED_SPIRITUAL_MAX_MAGICULE,1D,AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL),
        new Stat(TensuraAttributes.LIMITED_SPIRITUAL_MAX_AURA,1D,AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    private static final class Melee{
        final GoblinEntity a;final Zombie t;final ServerLevel w;final long when;final float before;
        final DamageSource s;final SkillStorage b;final ManasSkillInstance i;final ManasRaceInstance race;
        DamageContainer container;int depth;boolean denied,post;
        Melee(GoblinEntity a,Zombie t,ServerLevel w,DamageSource s,SkillStorage b,ManasSkillInstance i,ManasRaceInstance race){
            this.a=a;this.t=t;this.w=w;this.s=s;this.b=b;this.i=i;this.race=race;when=w.getGameTime();before=a.getHealth();
        }
    }
    private static final class Cast{
        final Melee h;final NativeSlot slot;final AbilitySlot placed;final IExistence ex;final double mp,ap;
        boolean allow,entered,cool,tried,enteredAdd,insideAdd,inserted,awarded;
        MobEffectInstance offer;
        Cast(Melee h,NativeSlot slot,AbilitySlot placed,IExistence ex){
            this.h=h;this.slot=slot;this.placed=placed;this.ex=ex;mp=ex.getMagicule();ap=ex.getAura();
        }
    }
    private static final class Decline extends RuntimeException{Decline(){super(null,null,false,false);}}
    private static final ThreadLocal<Melee> HIT=new ThreadLocal<>();
    private static final ThreadLocal<Cast> ACTIVE=new ThreadLocal<>();
    private ScopedAssaultMode(){}
    private static boolean enabled(){
        return Settings.enabled&&Settings.verifiedDefaults&&Settings.scopedAssaultMode&&!Settings.legacyNativeAdapters&&Pins.EXACT;
    }
    private static ManasRaceInstance race(LivingEntity a){
        var x=RaceAPI.getRaceFrom(a);return x==null?null:x.getRace().orElse(null);
    }
    private static boolean stockConfig(){
        var x=(NightmareIntrinsicSkillConfig)ConfigRegistry.getConfig(NightmareIntrinsicSkillConfig.class);var c=x==null?null:x.AssaultMode;
        return c!=null&&c.effectDurationTicks==NORMAL&&c.effectDurationMasteredTicks==MASTERED&&c.effectAmplifier==0
            &&c.applyCooldownTicks==COOLDOWN&&c.masteryPointEveryTicks==6;
    }
    private static boolean changedAttrs(LivingEntity a,boolean installed){
        for(var expect:STATS){
            var s=a.getAttribute(expect.key);if(s==null||!Double.isFinite(s.getValue()))return false;
            var m=s.getModifier(ID);
            if(installed?(m==null||m.amount()!=expect.amount||m.operation()!=expect.operation):m!=null)return false;
        }
        return true;
    }
    private static boolean displaced(Melee f){
        var a=f.a;return !a.hasEffect(NightmareMobEffects.ASSAULT_MODE)&&!a.getPersistentData().contains(EP)&&changedAttrs(a,false)
            &&!a.hasEffect(TensuraMobEffects.getReference(TensuraMobEffects.MAGIC_INTERFERENCE));
    }
    private static boolean source(Zombie a,DamageSource s){
        return s!=null&&s.is(DamageTypes.MOB_ATTACK)&&s.getEntity()==a&&s.getDirectEntity()==a
            &&!s.is(DamageTypeTags.IS_PROJECTILE)&&!s.is(DamageTypeTags.BYPASSES_INVULNERABILITY)
            &&s instanceof TensuraDamageSource x&&x.tensura$getAbilityInstance()==null
            &&TensuraDamageHelper.isPhysicalAttack(s)&&!TensuraDamageHelper.isTensuraMagic(s);
    }
    private static boolean live(Melee f){
        var a=f.a;var t=f.t;var w=f.w;var i=f.i;
        return enabled()&&stockConfig()&&a.getClass()==GoblinEntity.class&&t.getClass()==Zombie.class&&w.getServer().isSameThread()
            &&a.level()==w&&t.level()==w&&w.getGameTime()==f.when&&w.getEntity(a.getUUID())==a&&w.getEntity(t.getUUID())==t
            &&!a.isRemoved()&&!t.isRemoved()&&ScopedNightmareSlotReactions.ordinary(a,t)&&Combat.ordinaryMovementMob(a)&&Combat.eligibleBaseDelayedAttack(a,t)
            &&!Combat.operatorDisabled(a)&&!SpellcraftPriority.blocks(a)&&!a.isInvulnerable()&&!t.isInvulnerable()
            &&!a.isSleeping()&&!a.isShiftKeyDown()&&!a.isUsingItem()&&!a.isInLiquid()&&!t.isInLiquid()&&a.onGround()&&t.onGround()
            &&!a.isBaby()&&!t.isBaby()&&!a.isPassenger()&&!a.isVehicle()&&!t.isPassenger()&&!t.isVehicle()
            &&t.getMainHandItem().isEmpty()&&t.getOffhandItem().isEmpty()&&!t.isOnFire()&&t.distanceToSqr(a)<=16D&&t.hasLineOfSight(a)
            &&a.getAbsorptionAmount()==0F&&w.getNearestPlayer(a,48D)==null&&w.getNearestPlayer(t,48D)==null
            &&f.race!=null&&f.race==race(a)&&"com.github.hvnbael.trnightmare.race.nanatsuraces.demonclan.royal.RoyalDemonRace".equals(f.race.getRace().getClass().getName())
            &&f.b==SkillAPI.getSkillsFrom(a)&&f.b.getOwner()==a&&f.b.getSkill(ID).orElse(null)==i&&i.getOwningStorage()==f.b
            &&i.getSkill() instanceof TensuraSkill sk&&sk instanceof Woven&&IMPL.equals(sk.getClass().getName())
            &&i.getModes()==1&&!i.shouldRemove()&&!i.isTemporarySkill()&&!i.isSubInstance()&&i.getParentSkill()==null&&!i.isToggled()
            &&Double.isFinite(i.getMastery())&&i.getMastery()>=0D&&f.b.getHeldSkills().isEmpty()
            &&sk.getMagiculeCost(a,i,0)==0D&&sk.getAuraCost(a,i,0)==0D&&i.canInteractSkill(a)
            &&source(t,f.s);
    }
    public static boolean melee(Mob attacker,Entity target,DamageSource s,float raw,BooleanSupplier stock){
        if(!enabled()||attacker.getClass()!=Zombie.class||target==null||target.getClass()!=GoblinEntity.class
            ||!(attacker.level() instanceof ServerLevel w)||HIT.get()!=null||ACTIVE.get()!=null||!Float.isFinite(raw)||raw<=0F||raw>16F)
            return stock.getAsBoolean();
        var a=(GoblinEntity)target;var t=(Zombie)attacker;
        var b=SkillAPI.getSkillsFrom(a);var i=b==null?null:b.getSkill(ID).orElse(null);
        if(i==null||a.getHealth()<=raw+2F||a.invulnerableTime>0)return stock.getAsBoolean();
        var f=new Melee(a,t,w,s,b,i,race(a));
        if(!live(f)||!displaced(f)||i.onCoolDown(0))return stock.getAsBoolean();
        HIT.set(f);
        try{
            boolean r=stock.getAsBoolean();
            if(r&&f.post&&!f.denied&&a.getHealth()<f.before&&live(f)&&displaced(f))cast(f);
            return r;
        }finally{HIT.remove();}
    }
    public static boolean incoming(LivingEntity t,DamageContainer c,BooleanSupplier stock){
        var f=HIT.get();if(f==null)return stock.getAsBoolean();
        boolean first=f.container==null&&f.depth==0&&f.a==t&&c.getSource()==f.s;
        if(first)f.container=c;
        ++f.depth;
        try{boolean r=stock.getAsBoolean();if(first)f.denied=r;return r;}finally{--f.depth;}
    }
    static void post(LivingDamageEvent.Post e){
        var f=HIT.get();
        if(f==null||f.denied||f.depth!=0||f.container==null||f.a!=e.getEntity()||f.s!=e.getSource()
            ||!Float.isFinite(e.getNewDamage())||e.getNewDamage()<=0F||f.a.getHealth()>=f.before||!live(f))return;
        f.post=true;
    }
    private static boolean castLive(Cast x){
        var f=x.h;var bar=TensuraStorages.getAbilityFrom(f.a);
        if(ACTIVE.get()!=x||HIT.get()!=f||!f.post||f.denied||!live(f)||!displaced(f)||bar==null||bar.getActivePreset()!=x.slot.preset()
            ||TensuraStorages.getExistenceFrom(f.a)!=x.ex||x.ex.getMagicule()!=x.mp||x.ex.getAura()!=x.ap)return false;
        int k=x.slot.index();var p=bar.getAbilitySlots(x.slot.preset());
        return k>=0&&k<p.size()&&p.get(k)==x.placed&&ScopedActionSlotMask.stillPrivate(x.placed)&&bar.isAbilityInActivePreset(k,f.i.getSkill(),0);
    }
    private static void cast(Melee f){
        var a=f.a;var i=f.i;var bar=TensuraStorages.getAbilityFrom(a);var ex=TensuraStorages.getExistenceFrom(a);
        if(bar==null||ex==null||!Double.isFinite(ex.getMagicule())||ex.getMagicule()<10D||!Double.isFinite(ex.getAura())||ex.getAura()<0D
           ||bar.isAbilityInActivePreset(i.getSkill())||!i.canActivateSkill(a,0)||i.onCoolDown(0))return;
        var p=NativeSlot.choose(a,i,0,true);
        if(p==null||!p.temporary()||p.original().getSkill()!=null)return;
        p.perform(a,i,0,()->{
            var slots=bar.getAbilitySlots(p.preset());int k=p.index();
            var x=new Cast(f,p,slots.get(k),ex);ACTIVE.set(x);
            try{
                if(!castLive(x)||i.onCoolDown(0)||!i.canActivateSkill(a,0))return false;
                var choice=Changeable.of(i);
                if(SkillEvents.ACTIVATE_SKILL.invoker().activateSkill(choice,a,k,0).isFalse()||choice.get()!=i||!castLive(x)
                    ||i.onCoolDown(0)||!i.canActivateSkill(a,0))return false;
                x.allow=true;i.onPressed(a,k,0);
                if(x.awarded&&x.cool&&i.getCoolDown(0)==COOLDOWN&&a.getEffect(NightmareMobEffects.ASSAULT_MODE)==x.offer
                    &&changedAttrs(a,true)&&ex.getMagicule()==x.mp&&ex.getAura()==x.ap)Combat.directOutcome(a,f.t,ID,true);
                return x.awarded;
            }catch(Decline refused){return false;}finally{ACTIVE.remove();}
        });
    }
    public static void body(ManasSkillInstance i,LivingEntity a,int k,int mode,Runnable stock){
        var x=ACTIVE.get();if(x==null||x.h.a!=a||x.h.i!=i){stock.run();return;}
        if(!x.allow||x.entered||k!=x.slot.index()||mode!=0||!castLive(x)||i.onCoolDown(0))throw new Decline();
        x.entered=true;stock.run();
    }
    public static void cooldown(ManasSkillInstance i,int raw,LivingEntity a,Runnable stock){
        var x=ACTIVE.get();if(x==null||x.h.a!=a||x.h.i!=i){stock.run();return;}
        if(!x.entered||x.cool||!castLive(x)||i.onCoolDown(0)||raw!=COOLDOWN)throw new Decline();
        stock.run();x.cool=i.getCoolDown(0)==COOLDOWN;
    }
    private static boolean expect(Cast x){
        var a=x.h.a;var e=x.offer;
        return x.entered&&x.cool&&castLive(x)&&e!=null&&e.is(NightmareMobEffects.ASSAULT_MODE)&&e.getAmplifier()==0
            &&e.getDuration()==(x.h.i.isMastered(a)?MASTERED:NORMAL)&&!e.isAmbient()&&!e.isVisible()&&!e.showIcon();
    }
    public static boolean award(ManasSkillInstance i,LivingEntity a,MobEffectInstance offered,BooleanSupplier stock){
        var x=ACTIVE.get();if(x==null||x.h.a!=a||x.h.i!=i)return stock.getAsBoolean();
        if(x.tried)return false;
        x.tried=true;x.offer=offered;
        if(!expect(x))return false;
        try{
            x.awarded=stock.getAsBoolean()&&x.inserted&&a.getEffect(NightmareMobEffects.ASSAULT_MODE)==offered;
            return x.awarded;
        }catch(Decline veto){return false;}
    }
    public static boolean add(LivingEntity a,MobEffectInstance e,Entity from,BooleanSupplier stock){
        var x=ACTIVE.get();if(x==null||e!=x.offer||e==null)return stock.getAsBoolean();
        if(a!=x.h.a||from!=null||x.enteredAdd||!expect(x))return false;
        x.enteredAdd=true;x.insideAdd=true;
        try{return stock.getAsBoolean();}finally{x.insideAdd=false;}
    }
    public static Object put(LivingEntity a,Map<?,?> map,Object k,Object value,Supplier<Object> stock){
        var x=ACTIVE.get();if(x==null||value!=x.offer||value==null)return stock.get();
        if(a!=x.h.a||!x.insideAdd||x.inserted||!expect(x)||!x.offer.getEffect().equals(k)||map.get(k)!=null)throw new Decline();
        Object old=stock.get();x.inserted=old==null&&map.get(k)==value;return old;
    }
    public static boolean update(MobEffectInstance e,BooleanSupplier stock){
        var x=ACTIVE.get();if(x!=null&&e!=null&&e==x.offer)throw new Decline();
        return stock.getAsBoolean();
    }
}
