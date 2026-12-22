package dev.tensura.aci;

import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.skill.api.ManasSkill;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.manascore.skill.impl.SkillStorage;
import io.github.manasmods.tensura.ability.skill.Skill;
import io.github.manasmods.tensura.ability.skill.resist.PhysicalAttackResistance;
import io.github.manasmods.tensura.ability.skill.resist.ResistSkill;
import io.github.manasmods.tensura.config.ability.skill.ResistanceConfig;
import io.github.manasmods.tensura.damage.TensuraDamageHelper;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.effect.template.TensuraMobEffectInstance;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.entity.monster.MetalSlimeEntity;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import java.util.*;
import java.util.function.*;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/** Exact optional TR Addon Photon Blade physical coat. No light hit, cast replay, skill/slot write, or fee substitute. */
public final class ScopedPhotonBlade {
    public interface Woven {}
    public static final String TYPE="com.github.dominickwd04.traddon.ability.skill.intrinsic.PhotonBladeSkill";
    private static final String EFFECT="com.github.dominickwd04.traddon.effect.PhotonBladeEffect";
    private static final ResourceLocation ID=ResourceLocation.parse("traddon:photon_blade");
    private static final ResourceLocation RESIST=ResourceLocation.parse("tensura:physical_attack_resistance");
    private static final ResourceKey<MobEffect> CARRIER=ResourceKey.create(Registries.MOB_EFFECT,ID);
    // The provider deliberately uses the core namespace for this specific modifier.
    static final ResourceLocation MOD=ResourceLocation.parse("tensura:photon_blade");
    private static final int DURATION=2400;
    private static final class Pin {
        static final boolean OK=exact();
        private static boolean exact(){
            try{return VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()
                &&OfflinePackProjectileProfile.matches()
                &&NightmareDiscovery.hasDigest("traddon","38def0f47748e11a5d153a9dde57892c53f396a78dff97c9aaebf3ba631ece83");}
            catch(java.io.IOException|java.security.GeneralSecurityException|RuntimeException|LinkageError absent){return false;}
        }
    }
    private static final Map<GoblinEntity,Flow> LIVE=new IdentityHashMap<>();
    private static final Map<GoblinEntity,Long> NEXT=new WeakHashMap<>();
    private static final Map<ManasSkillInstance,Flow> BITS=Collections.synchronizedMap(new IdentityHashMap<>());
    private static final ThreadLocal<Flow> BIT_FRAME=new ThreadLocal<>(), COAT=new ThreadLocal<>(), OFF=new ThreadLocal<>();
    private static final ThreadLocal<Contact> CONTACT=new ThreadLocal<>(), SAMPLE=new ThreadLocal<>(), TOUCH=new ThreadLocal<>(), DEFEND=new ThreadLocal<>();
    private static final class Flow {
        final GoblinEntity a;final MetalSlimeEntity d;final ServerLevel w;final ManasSkillInstance i,r;final SkillStorage b,rb;final NativeSlot slot;
        final AttributeInstance attr;final Holder<MobEffect> carrier;
        final BooleanSupplier allowed=this::permit;
        MobEffectInstance effect;
        volatile boolean ownBit,foreign;
        boolean revoked,closing;
        int arm;
        Flow(GoblinEntity a,MetalSlimeEntity d,ManasSkillInstance i,ManasSkillInstance r,SkillStorage b,SkillStorage rb,NativeSlot slot,
                AttributeInstance attr,Holder<MobEffect> carrier){
            this.a=a;this.d=d;this.i=i;this.r=r;this.b=b;this.rb=rb;this.slot=slot;this.attr=attr;this.carrier=carrier;w=(ServerLevel)a.level();
        }
        boolean permit(){return !revoked&&!closing&&!foreign&&ownBit&&i.isToggled()&&LIVE.get(a)==this&&valid(this);}
        boolean coated(){
            if(effect==null||!permit()||a.getEffect(carrier)!=effect||!ScopedNativeFrost.owns(this,a,effect))return false;
            var mod=attr.getModifier(MOD);
            return mod!=null&&mod.amount()==1D&&mod.operation()==AttributeModifier.Operation.ADD_VALUE&&attributed(this,effect);
        }
    }
    private static final class Contact {
        final Flow f;final DamageSource s;final AttributeModifier mod;
        boolean sampled,caused,read,charged;
        Contact(Flow f,DamageSource s){this.f=f;this.s=s;mod=f.attr.getModifier(MOD);}
    }
    static boolean carrierType(MobEffectInstance e){return e!=null&&e.getEffect().is(CARRIER);}
    private static boolean enabled(){return Settings.enabled&&Settings.verifiedDefaults&&Settings.scopedPhotonBlade&&!Settings.legacyNativeAdapters&&Pin.OK;}
    private static boolean shape(ManasSkillInstance i){
        return i!=null&&ID.equals(i.getSkillId())&&i.getSkill() instanceof Woven&&i instanceof ScopedMeleeMitigation.BitWoven
            &&i.getSkill() instanceof Skill p&&p.getClass().getName().equals(TYPE)&&i.getModes()==1&&"default".equals(p.getModeId(i,0));
    }
    private static boolean config(ManasSkillInstance i){
        try{var field=i.getSkill().getClass().getDeclaredField("CONFIG");if(!field.trySetAccessible())return false;
            var cfg=field.get(null);return cfg!=null&&cfg.getClass().getField("physicalResist").getBoolean(cfg);
        }catch(ReflectiveOperationException|RuntimeException|LinkageError absent){return false;}
    }
    private static boolean stockLearned(LivingEntity a,SkillStorage b,ManasSkillInstance i,ResourceLocation id){
        return b!=null&&i!=null&&b==SkillAPI.getSkillsFrom(a)&&b.getOwner()==a&&b.getSkill(id).orElse(null)==i
            &&b.getLearnedSkills().stream().anyMatch(x->x==i)&&!i.isTemporarySkill()&&!i.isSubInstance()&&!i.shouldRemove()
            &&i.getParentSkill()==null&&Double.isFinite(i.getMastery())&&i.getMastery()>=0&&i.canInteractSkill(a);
    }
    private static boolean pair(GoblinEntity a,MetalSlimeEntity d){
        return a.getClass()==GoblinEntity.class&&d.getClass()==MetalSlimeEntity.class
            &&a.level() instanceof ServerLevel w&&d.level()==w&&w.getServer().isSameThread()
            &&w.getEntity(a.getUUID())==a&&w.getEntity(d.getUUID())==d&&a.getTarget()==d&&d.getTarget()==a
            &&a.isAlive()&&d.isAlive()&&!a.isRemoved()&&!d.isRemoved()&&!a.isBaby()&&!d.isBaby()
            &&!a.isNoAi()&&!d.isNoAi()&&!a.isInvulnerable()&&!d.isInvulnerable()&&!a.isTame()&&!d.isTame()
            &&!a.isPassenger()&&!a.isVehicle()&&!d.isPassenger()&&!d.isVehicle()&&!a.isSleeping()&&!a.isUsingItem()
            &&!a.isShiftKeyDown()&&!a.isInLiquid()&&!d.isInLiquid()&&!a.hasInfiniteMaterials()&&!d.hasInfiniteMaterials()
            &&a.getMainHandItem().isEmpty()&&a.getOffhandItem().isEmpty()&&a.distanceToSqr(d)<=16D&&a.hasLineOfSight(d)
            &&a.canAttack(d)&&d.canAttack(a)&&!Combat.friendly(a,d)&&Combat.ordinaryMovementMob(a)&&Combat.ordinaryMovementMob(d)
            &&Combat.eligibleBaseDelayedAttack(a,d)&&!Combat.operatorDisabled(d)
            &&!StockCastOwnership.blocksAci(d)&&!NativeOrigins.changing(a)&&!NativeOrigins.changing(d)
            &&!SerpentLance.summoned(a)&&!SerpentLance.summoned(d)&&NativeOwnership.confirmedUnowned(a)
            &&NativeOwnership.confirmedUnowned(d)&&NativeOwnership.singleOwnerLane(a,d,null)
            &&w.getNearestPlayer(a,48)==null&&w.getNearestPlayer(d,48)==null;
    }
    private static boolean slot(Flow f){
        var s=TensuraStorages.getAbilityFrom(f.a);
        if(s==null||f.slot.temporary()||s.getActivePreset()!=f.slot.preset())return false;
        var list=s.getAbilitySlots(f.slot.preset());int k=f.slot.index();
        return k>=0&&k<list.size()&&list.get(k)==f.slot.original()&&s.isAbilityInActivePreset(k,f.i.getSkill(),0);
    }
    private static boolean valid(Flow f){
        return enabled()&&pair(f.a,f.d)&&shape(f.i)&&config(f.i)&&stockLearned(f.a,f.b,f.i,ID)
            &&f.r.getSkill().getClass()==PhysicalAttackResistance.class&&f.r.isToggled()
            &&stockLearned(f.d,f.rb,f.r,RESIST)&&f.b.getHeldSkills().isEmpty()&&slot(f)
            &&f.a.getAttribute(TensuraAttributes.PHYSICAL_RESIST_DEGRADATION)==f.attr;
    }
    private static boolean ready(Flow f){
        return !f.i.isToggled()&&!f.i.onCoolDown(0)&&f.i.canBeToggled(f.a)&&!f.a.hasEffect(f.carrier)
            &&f.attr.getModifier(MOD)==null&&Double.isFinite(f.attr.getValue())&&f.attr.getValue()<1D&&valid(f);
    }
    static void tick(EntityTickEvent.Post e){
        if(!(e.getEntity() instanceof GoblinEntity a)||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        var f=LIVE.get(a);
        if(f!=null){if(!f.coated())close(f);return;}
        if(!enabled())return;
        long now=w.getGameTime();
        if((now+a.getId())%10!=0||now<NEXT.getOrDefault(a,0L)||LIVE.size()>=12||BIT_FRAME.get()!=null
            ||!(a.getTarget() instanceof MetalSlimeEntity d)||!pair(a,d))return;
        var b=SkillAPI.getSkillsFrom(a);var rb=SkillAPI.getSkillsFrom(d);
        if(b==null||rb==null||TensuraStorages.getAbilityFrom(a)==null)return;
        var i=b.getSkill(ID).orElse(null);var r=rb.getSkill(RESIST).orElse(null);
        if(!shape(i)||r==null||!r.isToggled()||r.getSkill().getClass()!=PhysicalAttackResistance.class)return;
        var slot=NativeSlot.choose(a,i,0,false);
        var attr=a.getAttribute(TensuraAttributes.PHYSICAL_RESIST_DEGRADATION);
        var carrier=a.level().registryAccess().registryOrThrow(Registries.MOB_EFFECT).getHolder(CARRIER).orElse(null);
        if(slot==null||attr==null||carrier==null||!carrier.value().getClass().getName().equals(EFFECT))return;
        var q=new Flow(a,d,i,r,b,rb,slot,attr,carrier);
        if(!ready(q))return;
        NEXT.put(a,now+60);
        boolean opened=false;
        try{
            opened=ExtraToggles.change(a,b,i,true,()->{
                if(!ready(q)||LIVE.containsKey(a)||BITS.containsKey(i))return false;
                LIVE.put(a,q);BITS.put(i,q);q.arm=1;BIT_FRAME.set(q);return true;
            })&&q.coated();
        }finally{BIT_FRAME.remove();if(!opened)close(q);}
    }
    private static Flow flow(LivingEntity a,ManasSkillInstance i){
        var f=a instanceof GoblinEntity g?LIVE.get(g):null;return f!=null&&f.i==i?f:null;
    }
    private static void close(Flow f){
        if(f.closing)return;f.closing=true;f.revoked=true;
        try{
            if(f.ownBit&&!f.foreign&&BITS.get(f.i)==f&&f.i.isToggled()&&SkillAPI.getSkillsFrom(f.a)==f.b
                &&f.b.getSkill(ID).orElse(null)==f.i&&BIT_FRAME.get()==null){
                boolean off=ExtraToggles.change(f.a,f.b,f.i,false,()->{
                    if(BITS.get(f.i)!=f||!f.ownBit||f.foreign)return false;
                    f.arm=2;BIT_FRAME.set(f);OFF.set(f);return true;
                });
                // Unwind only the unchanged borrowed generation on an OFF veto. No foreign state,
                // native cooldown or additional provider callback is written; the bit originally was false.
                if(!off&&BITS.get(f.i)==f&&f.ownBit&&!f.foreign&&f.i.isToggled()){
                    f.arm=2;BIT_FRAME.set(f);f.i.setToggled(false);f.b.checkAndMarkDirty(f.i);
                }
            }
            LIVE.remove(f.a,f);BITS.remove(f.i,f);
        }finally{
            if(BIT_FRAME.get()==f)BIT_FRAME.remove();
            if(OFF.get()==f)OFF.remove();
            if(f.effect!=null)ScopedNativeFrost.retireExact(f,f.a,f.effect);
            f.closing=false;
        }
    }
    public static void nativeBit(ManasSkillInstance i,boolean on,boolean setter,Runnable stock){
        var f=BITS.get(i);
        if(f==null){stock.run();return;}
        if(setter&&f==BIT_FRAME.get()&&!f.foreign&&f.arm==(on?1:2)){
            f.arm=0;
            if(on){if(i.isToggled()){f.foreign=true;f.ownBit=false;return;}f.ownBit=true;}
            stock.run();
            if(!on)f.ownBit=false;
            return;
        }
        f.foreign=true;f.revoked=true;f.ownBit=false;stock.run();
    }
    public static boolean saveBit(ManasSkillInstance i,String k,boolean value){
        var f=BITS.get(i);return "Toggled".equals(k)&&f!=null&&f.ownBit&&!f.foreign?false:value;
    }
    private static boolean attributed(Flow f,MobEffectInstance e){
        var meta=(TensuraMobEffectInstance)(Object)e;var slot=meta.tensura$getSourceAbility();
        return f.a.getUUID().equals(meta.tensura$getSource())&&slot!=null&&slot.getSkill()==f.i.getSkill()&&slot.getMode()==0;
    }
    public static void provider(ManasSkillInstance i,LivingEntity a,Runnable stock){
        var f=flow(a,i);
        if(f==null||f.foreign||!f.ownBit){stock.run();return;}
        if(!f.permit()||COAT.get()!=null)return;
        COAT.set(f);try{stock.run();}finally{COAT.remove();}
    }
    public static boolean add(LivingEntity a,MobEffectInstance e,Entity source,ManasSkill skill,BooleanSupplier stock){
        var f=COAT.get();
        if(f==null||f.a!=a||f.i.getSkill()!=skill)return stock.getAsBoolean();
        if(!f.permit()||!e.is(f.carrier)||source!=a||e.getDuration()!=DURATION||e.getAmplifier()!=0||e.isAmbient()||e.isVisible()||e.showIcon())
            return false;
        if(f.effect==null)f.effect=e;
        return ScopedNativeFrost.install(f,f.a,f.d,a,e,source,DURATION,false,f.allowed,stock)
            &&a.getEffect(f.carrier)==f.effect&&attributed(f,f.effect);
    }
    public static boolean remove(LivingEntity a,Holder<MobEffect> h,BooleanSupplier stock){
        var f=OFF.get();
        return f==null||f.a!=a||!h.equals(f.carrier)?stock.getAsBoolean():f.effect!=null&&ScopedNativeFrost.retireExact(f,a,f.effect);
    }
    private static TensuraDamageSource ext(DamageSource s){return (TensuraDamageSource)(Object)s;}
    private static boolean source(Flow f,DamageSource s){
        return s!=null&&s.getEntity()==f.a&&s.getDirectEntity()==f.a&&s.isDirect()&&s.is(DamageTypes.MOB_ATTACK)
            &&ext(s).tensura$getAbilityInstance()==null&&TensuraDamageHelper.isPhysicalAttack(s)&&!TensuraDamageHelper.isTensuraMagic(s);
    }
    private static boolean physicallyResisted(Flow f,float amount){
        var cfg=ConfigRegistry.getConfig(ResistanceConfig.class);
        return cfg!=null&&cfg.hpDamageBypassResistance==.5D&&cfg.resistanceDamageMultiplier==.5D
            &&Float.isFinite(amount)&&amount>0F&&amount<f.d.getHealth()*.5F;
    }
    public static boolean melee(Mob a,Entity d,DamageSource s,float amount,BooleanSupplier stock){
        var previous=CONTACT.get();
        if(previous!=null){CONTACT.remove();try{return stock.getAsBoolean();}finally{CONTACT.set(previous);}}
        var f=a instanceof GoblinEntity g?LIVE.get(g):null;
        if(f==null||d!=f.d||!f.coated()||f.i.onCoolDown(0)||!physicallyResisted(f,amount)
            ||!source(f,s)||ext(s).tensura$getResistanceBypassLevel()>=2F)
            return stock.getAsBoolean();
        var c=new Contact(f,s);CONTACT.set(c);
        try{return stock.getAsBoolean();}finally{CONTACT.remove();}
    }
    private static boolean exact(Contact c,LivingEntity target,DamageSource s){
        return c!=null&&c.f.d==target&&c.s==s&&source(c.f,s)&&c.f.coated()&&c.f.attr.getModifier(MOD)==c.mod;
    }
    private static double without(Flow f,DoubleSupplier stock){
        if(f==null||f.effect==null||f.attr.getModifier(MOD)==null||!ScopedNativeFrost.modifierOwned(f,f.a,f.effect,f.attr,MOD))return stock.getAsDouble();
        var real=new AttributeInstance(TensuraAttributes.PHYSICAL_RESIST_DEGRADATION,ignored->{});
        real.replaceFrom(f.attr);real.removeModifier(MOD);return real.getValue();
    }
    public static double generalStat(LivingEntity a,Holder<Attribute> attr,DoubleSupplier stock){
        if(!attr.equals(TensuraAttributes.PHYSICAL_RESIST_DEGRADATION)||!(a instanceof GoblinEntity g))return stock.getAsDouble();
        var f=LIVE.get(g);var c=SAMPLE.get();
        return f!=null&&c!=null&&c.f==f?stock.getAsDouble():without(f,stock);
    }
    public static double physicalRead(LivingEntity a,Holder<Attribute> attr,LivingEntity d,DamageSource s,DoubleSupplier stock){
        var c=CONTACT.get();
        if(c==null||c.f.a!=a||!attr.equals(TensuraAttributes.PHYSICAL_RESIST_DEGRADATION)||c.sampled
            ||!exact(c,d,s)||SAMPLE.get()!=null||((ResistSkill)c.f.r.getSkill()).isResistanceBypass(s))return stock.getAsDouble();
        double before=without(c.f,stock);
        if(!Double.isFinite(before)||before>=1D)return stock.getAsDouble();
        SAMPLE.set(c);double actual;
        try{actual=stock.getAsDouble();}finally{SAMPLE.remove();}
        if(Double.isFinite(actual)&&actual>=1D&&actual>before&&exact(c,d,s)){c.sampled=true;return actual;}
        return before;
    }
    public static DamageSource nativeBypass(DamageSource s,float value,LivingEntity d,Supplier<DamageSource> stock){
        var c=CONTACT.get();
        if(c!=null&&c.sampled&&!c.caused&&c.s==s&&c.f.d==d&&value==2F&&exact(c,d,s)
            &&ext(s).tensura$getResistanceBypassLevel()<2F){
            var out=stock.get();c.caused=out==s&&ext(s).tensura$getResistanceBypassLevel()==2F;return out;
        }
        // For unscoped or foreign attribute rolls native writes are unchanged; a sampled then stale
        // original lease cannot commit its proposed write onto a now-unrelated damage.
        return c!=null&&c.sampled&&c.s==s&&c.f.d==d&&!c.caused?s:stock.get();
    }
    public static boolean learnedDefense(ManasSkillInstance i,LivingEntity d,DamageSource s,Changeable<Float> box,BooleanSupplier stock){
        var c=CONTACT.get();
        if(c==null||!c.caused||c.read||c.f.r!=i||!exact(c,d,s)||DEFEND.get()!=null
            ||box==null||box.get()==null||!physicallyResisted(c.f,box.get()))return stock.getAsBoolean();
        DEFEND.set(c);try{return stock.getAsBoolean();}finally{DEFEND.remove();}
    }
    public static boolean resistanceRead(ResistSkill r,DamageSource s,BooleanSupplier stock){
        boolean out=stock.getAsBoolean();var c=DEFEND.get();
        if(c!=null&&out&&c.s==s&&c.f.r.getSkill()==r&&ext(s).tensura$getResistanceBypassLevel()==2F)c.read=true;
        return out;
    }
    public static boolean touch(ManasSkillInstance i,LivingEntity a,LivingEntity d,DamageSource s,Changeable<Float> box,BooleanSupplier stock){
        var f=flow(a,i);
        if(f==null||f.foreign||!f.ownBit)return stock.getAsBoolean();
        var c=CONTACT.get();
        if(c==null||c.f!=f||c.charged||!exact(c,d,s)||!c.caused||TOUCH.get()!=null||box==null||i.onCoolDown(0))return true;
        TOUCH.set(c);try{return stock.getAsBoolean();}finally{TOUCH.remove();}
    }
    public static void cooldown(ManasSkillInstance i,int duration,int mode,Runnable stock){
        var c=TOUCH.get();
        if(c==null){stock.run();return;}
        if(c.f.i!=i||duration!=1||mode!=0||i.onCoolDown(0)||c.charged||!exact(c,c.f.d,c.s))return;
        stock.run();c.charged=i.onCoolDown(0);
    }
    static void target(LivingChangeTargetEvent e){
        if(e.isCanceled()||!(e.getEntity().level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        for(var f:List.copyOf(LIVE.values()))if(e.getEntity()==f.a&&e.getNewAboutToBeSetTarget()!=f.d||e.getEntity()==f.d&&e.getNewAboutToBeSetTarget()!=f.a){f.revoked=true;close(f);}
    }
    static void leave(EntityLeaveLevelEvent e){
        if(!(e.getLevel() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        for(var f:List.copyOf(LIVE.values()))if(e.getEntity()==f.a||e.getEntity()==f.d){f.revoked=true;close(f);}
    }
    static void stop(ServerStoppedEvent e){
        for(var f:List.copyOf(LIVE.values()))if(f.w.getServer()==e.getServer()){LIVE.remove(f.a,f);BITS.remove(f.i,f);}
        NEXT.clear();
    }
    private ScopedPhotonBlade(){}
}
