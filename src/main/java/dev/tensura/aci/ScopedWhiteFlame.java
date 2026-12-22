package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.ability.skill.Skill;
import io.github.manasmods.tensura.ability.magic.Magic;
import io.github.manasmods.tensura.damage.*;
import io.github.manasmods.tensura.effect.template.TensuraMobEffectInstance;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.storage.ability.AbilitySlot;
import java.util.*;
import java.util.function.*;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.monster.warden.Warden;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Real White Flame mode-1 press, original physical contact, and exact native attributed Burn/Frost. */
public enum ScopedWhiteFlame implements AciApi.Adapter {
    INPUT;
    public interface Woven {}
    public static final String TYPE="com.github.hvnbael.trnightmare.ability.skill.unique.FreezingFlameSkill";
    private static final ResourceLocation ID=id("freezing_flame"),BELIAL=id("belial"),COATING=id("freezing_flame_coating");
    private static final ResourceKey<MobEffect> WHITE=ResourceKey.create(Registries.MOB_EFFECT,id("white_flame"));
    private static final ResourceKey<MobEffect> BURN=ResourceKey.create(Registries.MOB_EFFECT,id("freezing_burn"));
    private static final String KEY="white_flame_active", IMMUNE="trnightmare.freezing_burn_immune_until";
    private static final int WHITE_TICKS=300,BURN_TICKS=200,FROST_TICKS=40,IMMUNITY=1200;
    private static final class Pin {static final boolean OK=VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()
        &&OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11);}
    private static final Map<Mob,Flow> COATS=new IdentityHashMap<>();
    private static final Map<LivingEntity,Flow> BURNS=new IdentityHashMap<>();
    private static final ThreadLocal<Press> PRESS=new ThreadLocal<>();
    private static final ThreadLocal<Contact> MELEE=new ThreadLocal<>(),TOUCH=new ThreadLocal<>();
    private static final ThreadLocal<Pulse> PULSE=new ThreadLocal<>(), PARTS=new ThreadLocal<>();
    private static final class Flow {
        final Mob a;final Warden t;final ManasSkillInstance i;final ServerLevel w;final CompoundTag local=new CompoundTag();
        final BooleanSupplier permitCoat=this::coatPermit,permitBurn=this::burnPermit;
        final long start;MobEffectInstance coat,burn;AbilitySlot sourceSlot;AttributeModifier attack;
        long lastPulse=Long.MIN_VALUE,bornBurn=Long.MIN_VALUE;
        boolean revoked,closed,closing,armed;
        Flow(Mob a,Warden t,ManasSkillInstance i){this.a=a;this.t=t;this.i=i;w=(ServerLevel)a.level();start=w.getGameTime();}
        boolean original(){return !revoked&&pair(a,t,i);}
        boolean coatPermit(){return !closed&&original()&&local.getBoolean(KEY)&&w.getGameTime()-start<=WHITE_TICKS+1;}
        boolean coatLive(){
            var attr=a.getAttribute(Attributes.ATTACK_DAMAGE);
            return armed&&coat!=null&&attr!=null&&attack!=null&&attr.getModifier(COATING)==attack
                &&coatPermit()&&ScopedNativeFrost.owns(this,a,coat);
        }
        boolean burnPermit(){
            var c=TOUCH.get();
            return original()&&bornBurn!=Long.MIN_VALUE&&w.getGameTime()-bornBurn<=BURN_TICKS+FROST_TICKS+1
                &&(c!=null&&c.f==this&&c.offered!=null&&!c.marked||t.getPersistentData().getLong(IMMUNE)==bornBurn+IMMUNITY);
        }
        boolean burnLive(){
            return burn!=null&&sourceSlot!=null&&burnPermit()&&ScopedNativeFrost.owns(this,t,burn)&&source(this,burn,sourceSlot);
        }
    }
    private static final class Press {
        final Flow f;final int key,preset;final AbilitySlot object;final boolean off;boolean stored,entered,paid;
        Press(Flow f,int k,boolean off){
            this.f=f;key=k;this.off=off;
            var slots=TensuraStorages.getAbilityFrom(f.a);preset=slots==null?-1:slots.getActivePreset();
            var list=slots==null?null:slots.getAbilitySlots(preset);
            object=list==null||k<0||k>=list.size()?null:list.get(k);
        }
    }
    private static final class Contact {
        final Flow f;final DamageSource d;boolean touched,burned,marked;
        MobEffectInstance offered;long prior;
        Contact(Flow f,DamageSource d){this.f=f;this.d=d;}
    }
    private static final class Pulse {
        final Flow f;final MobEffectInstance nativeCarrier;int side,count,spiritual,aspectual;
        boolean enteredSplit;DamageSource first,copy,activeHurt;MobEffectInstance offeredFrost;
        Pulse(Flow f,MobEffectInstance c){this.f=f;nativeCarrier=c;}
    }
    private static ResourceLocation id(String p){return ResourceLocation.fromNamespaceAndPath("trnightmare",p);}
    static boolean isWhite(MobEffectInstance e){return e!=null&&e.getEffect().is(WHITE);}
    static boolean isBurn(MobEffectInstance e){return e!=null&&e.getEffect().is(BURN);}
    private static Holder<MobEffect> holder(LivingEntity t,ResourceKey<MobEffect> key){
        return t.level().registryAccess().registryOrThrow(Registries.MOB_EFFECT).getHolder(key).orElse(null);
    }
    private static boolean noEffect(LivingEntity t,ResourceKey<MobEffect> key){
        return t.getActiveEffects().stream().noneMatch(e->e.getEffect().is(key));
    }
    static boolean matches(ManasSkillInstance i){
        return Settings.enabled&&Settings.verifiedDefaults&&Settings.nightmaresMagic&&Settings.scopedWhiteFlame
            &&!Settings.legacyNativeAdapters&&Pin.OK&&i!=null&&ID.equals(i.getSkillId())&&i.getModes()==2
            &&i.getSkill() instanceof Woven&&i.getSkill() instanceof Skill s&&s.getClass().getName().equals(TYPE)
            &&"freezing_flame.white_flame".equals(s.getModeId(i,1));
    }
    private static boolean exactConfig(Mob a,ManasSkillInstance i){
        try{
            var s=(Skill)i.getSkill();var m=s.getClass().getDeclaredMethod("cfg");
            if(!m.trySetAccessible())return false;
            var c=m.invoke(null);return c!=null&&s.getMagiculeCost(a,i,1)==0D&&s.getAuraCost(a,i,1)==0D
                &&c.getClass().getField("magiculeCostWhiteFlame").getDouble(c)==0D
                &&c.getClass().getField("coatingDamage").getDouble(c)==50D
                &&c.getClass().getField("coatingDamageMastered").getDouble(c)==100D;
        }catch(ReflectiveOperationException|RuntimeException ex){return false;}
    }
    private static boolean registered(Mob a,ManasSkillInstance i){
        var book=SkillAPI.getSkillsFrom(a);return book!=null&&book.getSkill(ID).orElse(null)==i;
    }
    private static boolean foreignMarker(ManasSkillInstance i){var t=i.getTag();return t!=null&&t.contains(KEY)&&t.getBoolean(KEY);}
    private static boolean ordinary(Mob a,ManasSkillInstance i){
        if(!matches(i)||a.getClass()!=GoblinEntity.class||!a.isAlive()||a.isRemoved()
            ||a.isNoAi()||a.isBaby()||a.isPassenger()||a.isVehicle()||a.isSleeping()||a.isUsingItem()||a.isShiftKeyDown()
            ||a.hasInfiniteMaterials()||StockCastOwnership.blocksAci(a)||NativeOrigins.changing(a)
            ||SerpentLance.summoned(a)||!NativeOwnership.confirmedUnowned(a)||!a.getMainHandItem().isEmpty()
            ||!a.getOffhandItem().isEmpty()||i.isTemporarySkill()||i.isSubInstance()||i.shouldRemove()||i.isToggled()
            ||!Double.isFinite(i.getMastery())||i.getMastery()<0D||i.isMastered(a)||!i.canInteractSkill(a)
            ||!registered(a,i)||foreignMarker(i))return false;
        var belial=SkillAPI.getSkillsFrom(a).getSkill(BELIAL).orElse(null);
        return belial==null||!belial.isToggled();
    }
    private static boolean pair(Mob a,Warden t,ManasSkillInstance i){
        return ordinary(a,i)&&t.getClass()==Warden.class&&t.getType()==EntityType.WARDEN
            &&a.level() instanceof ServerLevel w&&w.getServer().isSameThread()&&t.level()==w
            &&w.getEntity(a.getUUID())==a&&w.getEntity(t.getUUID())==t&&t.isAlive()&&!t.isRemoved()&&!t.isNoAi()
            &&!t.isPassenger()&&!t.isVehicle()&&!t.isInvulnerable()&&t.isPickable()&&t.getMaxHealth()==500F
            &&a.getTarget()==t&&t.getTarget()==a&&a.hasLineOfSight(t)&&t.canTargetEntity(a)&&!a.isAlliedTo(t)&&!t.isAlliedTo(a)
            &&a.distanceToSqr(t)<=36D&&w.getNearestPlayer(a,48)==null&&w.getNearestPlayer(t,48)==null
            &&Combat.eligibleBaseDelayedAttack(a,t)&&Combat.ordinaryMovementMob(a)&&!StockCastOwnership.blocksAci(t)
            &&!NativeOrigins.changing(t)&&!SerpentLance.summoned(t)&&NativeOwnership.confirmedUnowned(t)
            &&NativeOwnership.singleOwnerLane(a,t,null);
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        if(!(a.getTarget() instanceof Warden t)||!pair(a,t,i)||!exactConfig(a,i)
            ||!i.canActivateSkill(a,1)||i.onCoolDown(1)||t.getHealth()<=90F||COATS.containsKey(a)||COATS.size()>=12
            ||BURNS.containsKey(t)||t.getPersistentData().getLong(IMMUNE)>t.level().getGameTime()
            ||!a.getActiveEffects().isEmpty()||!t.getActiveEffects().isEmpty()||!ScopedNativeFrost.vacant(t))return false;
        var h=holder(a,WHITE);var b=holder(t,BURN);
        return h!=null&&b!=null&&a.getAttribute(Attributes.ATTACK_DAMAGE)!=null
            &&ScopedNativeFrost.vacant(a,h,true)&&ScopedNativeFrost.vacant(t,b,false)&&zeroBudget(a);
    }
    private static boolean zeroBudget(Mob a){
        var e=TensuraStorages.getExistenceFrom(a);return e!=null&&Double.isFinite(e.getAura())&&Double.isFinite(e.getMagicule())
            &&e.getAura()>=0D&&e.getMagicule()>=0D;
    }
    @Override public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    @Override public boolean pressed(){return true;}
    @Override public int mode(){return 1;}
    @Override public int castTicks(Mob a,ManasSkillInstance i){return 0;}
    @Override public double range(Mob a,ManasSkillInstance i){return 4D;}
    @Override public double priority(){return 75;}
    @Override public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    @Override public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return t==a.getTarget()&&candidate(a,i);}
    static boolean press(Mob a,LivingEntity t,ManasSkillInstance i,int key,BooleanSupplier stock){
        if(PRESS.get()!=null||t!=a.getTarget()||!(t instanceof Warden w)||!candidate(a,i)
            ||!Combat.authorizesDirectPress(a,t,i,1))return false;
        var f=new Flow(a,w,i);var p=new Press(f,key,false);
        PRESS.set(p);
        boolean ok=false;
        try{
            ok=stock.getAsBoolean()&&p.entered&&p.paid&&f.armed&&f.coatLive();
            if(ok)COATS.put(a,f);return ok;
        }finally{PRESS.remove();if(!ok)close(f,false);}
    }
    private static boolean slot(Press p){
        var a=p.f.a;var slots=TensuraStorages.getAbilityFrom(a);
        if(slots==null||p.object==null||slots.getActivePreset()!=p.preset||!registered(a,p.f.i))return false;
        var list=slots.getAbilitySlots(p.preset);
        return p.key>=0&&p.key<list.size()&&list.get(p.key)==p.object&&slots.isAbilityInActivePreset(p.key,p.f.i.getSkill(),1);
    }
    private static Press frame(LivingEntity a){var p=PRESS.get();return p!=null&&p.f.a==a?p:null;}
    public static boolean scoped(LivingEntity a){return frame(a)!=null;}
    public static boolean store(LivingEntity a,ManasSkillInstance i,int k,int m,BooleanSupplier stock){
        var p=frame(a);if(p==null)return stock.getAsBoolean();
        if(p.stored||!slot(p)||p.f.i!=i||p.key!=k||m!=1)return false;p.stored=true;return stock.getAsBoolean();
    }
    public static boolean noHold(LivingEntity a,ManasSkill skill,int m){
        var p=frame(a);return p!=null&&p.stored&&p.f.i.getSkill()==skill&&m==1;
    }
    public static boolean enter(LivingEntity a,ManasSkillInstance i,int k,int m){
        var p=frame(a);
        if(p==null){
            var old=a instanceof Mob mob?COATS.get(mob):null;
            if(old!=null&&i==old.i&&m==1)close(old,false); // foreign independent native input wins
            return true;
        }
        if(!p.stored||p.entered||p.f.i!=i||p.key!=k||m!=1||!slot(p)||!exactConfig(p.f.a,i)
            ||(!p.off&&(!candidate(p.f.a,i)||!Combat.authorizesDirectPress(p.f.a,p.f.t,i,1))))return false;
        p.entered=true;return true;
    }
    public static boolean pay(LivingEntity a,ManasSkillInstance i,int m,BooleanSupplier stock){
        var p=frame(a);if(p==null)return stock.getAsBoolean();
        if(!p.entered||p.paid||p.f.i!=i||m!=1||!slot(p)||!zeroBudget(p.f.a))return true;
        var e=TensuraStorages.getExistenceFrom(a);double mp=e.getMagicule(),ap=e.getAura();
        if(stock.getAsBoolean())return true;
        p.paid=TensuraStorages.getExistenceFrom(a)==e&&mp==e.getMagicule()&&ap==e.getAura();
        return !p.paid||!slot(p);
    }
    public static CompoundTag state(LivingEntity a,ManasSkillInstance i,Supplier<CompoundTag> stock){
        var p=frame(a);return p!=null&&p.entered&&p.paid&&p.f.i==i?p.f.local:stock.get();
    }
    public static boolean addCoat(LivingEntity a,MobEffectInstance e,BooleanSupplier stock){
        var p=frame(a);if(p==null)return stock.getAsBoolean();var f=p.f;
        if(p.off||!p.paid||!slot(p)||f.coat!=null||!isWhite(e)||e.getDuration()!=WHITE_TICKS||e.getAmplifier()!=0
            ||!e.isAmbient()||e.isVisible()||e.showIcon()||!f.coatPermit())return false;
        f.coat=e;return ScopedNativeFrost.install(f,f.a,f.t,a,e,null,WHITE_TICKS,false,f.permitCoat,stock);
    }
    public static void addAttack(LivingEntity a,AttributeInstance i,AttributeModifier mod,Runnable stock){
        var p=frame(a);if(p==null){stock.run();return;}var f=p.f;
        if(!p.off&&p.paid&&slot(p)&&f.coat!=null&&ScopedNativeFrost.coating(f,a,f.coat,i,mod,stock)){
            f.attack=mod;f.armed=true;
        }
    }
    public static boolean removeCoat(LivingEntity a,Holder<MobEffect> h,BooleanSupplier stock){
        var p=frame(a);if(p==null)return stock.getAsBoolean();var f=p.f;
        return p.off&&p.paid&&h.is(WHITE)&&f.coat!=null&&ScopedNativeFrost.retireExact(f,a,f.coat);
    }
    public static boolean removeAttack(LivingEntity a,BooleanSupplier stock){return frame(a)==null&&stock.getAsBoolean();}
    public static void forgotten(LivingEntity a,ManasSkillInstance i,Runnable stock){
        var f=a instanceof Mob m?COATS.get(m):null;
        if(f!=null&&f.i==i)close(f,false);else stock.run();
    }
    private static void close(Flow f,boolean nativeOff){
        if(f.closed||f.closing)return;f.closing=true;
        try{
            if(nativeOff&&PRESS.get()==null&&f.local.getBoolean(KEY)&&f.a.isAlive()&&f.a.level()==f.w&&registered(f.a,f.i)
                &&matches(f.i)&&exactConfig(f.a,f.i)&&!foreignMarker(f.i)&&f.i.canActivateSkill(f.a,1)&&!f.i.onCoolDown(1)){
                var b=SkillAPI.getSkillsFrom(f.a);var slot=NativeSlot.choose(f.a,f.i,1,true);
                if(b!=null&&b.getHeldSkills().isEmpty()&&slot!=null&&slot.temporary()){
                    slot.perform(f.a,f.i,1,()->{
                        var p=new Press(f,slot.index(),true);PRESS.set(p);
                        try{return b.startHoldSkill(f.i,p.key,1);}finally{PRESS.remove();}
                    });
                }
            }
        }catch(RuntimeException|LinkageError veto){/* retire only owned carrier and exact modifier objects */}
        finally{
            f.closed=true;f.local.remove(KEY);COATS.remove(f.a,f);
            if(f.coat!=null)ScopedNativeFrost.retireExact(f,f.a,f.coat);
        }
    }
    public static boolean beforeMelee(Mob a,Entity t){
        var f=COATS.get(a);if(f!=null&&(t!=f.t||!f.coatLive()))close(f,true);
        return true;
    }
    public static boolean melee(Mob a,Entity t,DamageSource d,float raw,BooleanSupplier stock){
        var f=COATS.get(a);
        if(f==null||t!=f.t||!f.coatLive()||MELEE.get()!=null||d.getEntity()!=a||d.getDirectEntity()!=a
            ||!d.is(DamageTypes.MOB_ATTACK)||!Float.isFinite(raw)||raw<50F||raw>80F
            ||!TensuraDamageHelper.isPhysicalAttack(d))return stock.getAsBoolean();
        var c=new Contact(f,d);MELEE.set(c);
        try{return stock.getAsBoolean();}finally{MELEE.remove();}
    }
    public static boolean touch(ManasSkillInstance i,LivingEntity a,LivingEntity t,DamageSource d,BooleanSupplier stock){
        var c=MELEE.get();
        if(!(a instanceof Mob m))return unrelatedTouch(stock);
        var f=COATS.get(m);if(f==null||i!=f.i)return unrelatedTouch(stock);
        if(c==null||c.f!=f||c.touched||c.d!=d||t!=f.t||TOUCH.get()!=null||!f.coatLive()
            ||!t.isAlive()||t.getHealth()<=90F||BURNS.containsKey(t)||!noEffect(t,BURN)
            ||!ScopedNativeFrost.vacant(t)||t.getPersistentData().getLong(IMMUNE)>f.w.getGameTime())return true;
        c.touched=true;c.prior=t.getPersistentData().getLong(IMMUNE);TOUCH.set(c);
        try{return stock.getAsBoolean();}
        finally{
            TOUCH.remove();
            if(c.burned&&!c.marked){ScopedNativeFrost.retireExact(f,t,f.burn);BURNS.remove(t,f);}
        }
    }
    private static boolean unrelatedTouch(BooleanSupplier stock){
        var old=TOUCH.get();if(old==null)return stock.getAsBoolean();
        TOUCH.remove();try{return stock.getAsBoolean();}finally{TOUCH.set(old);}
    }
    public static CompoundTag touchTag(ManasSkillInstance i,LivingEntity a,Supplier<CompoundTag> stock){
        var c=TOUCH.get();return c!=null&&i==c.f.i&&a==c.f.a?c.f.local:stock.get();
    }
    private static boolean source(Flow f,MobEffectInstance e,AbilitySlot slot){
        var t=(TensuraMobEffectInstance)(Object)e;var exact=t.tensura$getSourceAbility();
        return isBurn(e)&&t.tensura$hasSource()&&f.a.getUUID().equals(t.tensura$getSource())&&exact!=null
            &&(slot==null||exact==slot)&&exact.getSkill()==f.i.getSkill()&&exact.getMode()==0;
    }
    public static boolean burn(LivingEntity target,MobEffectInstance e,Entity a,ManasSkill k,int mode,BooleanSupplier stock){
        var c=TOUCH.get();if(c==null)return stock.getAsBoolean();var f=c.f;
        if(c.offered!=null||a!=f.a||target!=f.t||k!=f.i.getSkill()||mode!=0||!f.coatLive()||!isBurn(e)
            ||e.getDuration()!=BURN_TICKS||e.getAmplifier()!=0||e.isAmbient()||e.isVisible()||e.showIcon()
            ||f.t.getPersistentData().getLong(IMMUNE)!=c.prior||!noEffect(f.t,BURN))return false;
        c.offered=e;f.bornBurn=f.w.getGameTime();
        if(!ScopedNativeFrost.install(f,f.a,f.t,target,e,a,BURN_TICKS,false,f.permitBurn,stock)||!source(f,e,null)){
            ScopedNativeFrost.retireExact(f,target,e);return false;
        }
        f.burn=e;f.sourceSlot=((TensuraMobEffectInstance)(Object)e).tensura$getSourceAbility();
        if(!f.burnLive()){ScopedNativeFrost.retireExact(f,target,e);return false;}
        BURNS.put(target,f);c.burned=true;return true;
    }
    public static void mark(LivingEntity t,Runnable stock){
        var c=TOUCH.get();if(c==null){stock.run();return;}var f=c.f;
        if(t!=f.t||!c.burned||c.marked||!f.burnLive()||t.getPersistentData().getLong(IMMUNE)!=c.prior)return;
        stock.run();c.marked=t.getPersistentData().getLong(IMMUNE)==f.w.getGameTime()+IMMUNITY;
        if(!c.marked){ScopedNativeFrost.retireExact(f,t,f.burn);BURNS.remove(t,f);c.burned=false;}
    }
    public static boolean contactFire(LivingEntity t,int ticks){
        var c=TOUCH.get();return c==null||t==c.f.t&&ticks==0&&c.burned&&c.marked&&c.f.burnLive();
    }
    public static boolean fallback(LivingEntity t,LivingEntity a){
        var c=TOUCH.get();return c==null||t==c.f.t&&a==c.f.a&&c.burned&&c.marked&&c.f.burnLive();
    }
    public static boolean startFire(LivingEntity t,int ticks){
        var c=TOUCH.get();
        if(c==null||t!=c.f.t||c.offered==null||t.getEffect(c.offered.getEffect())!=c.offered)return true;
        return ticks==0&&ScopedNativeFrost.owns(c.f,t,c.offered)&&source(c.f,c.offered,null);
    }
    public static boolean addedFire(LivingEntity t,MobEffectInstance incoming,int ticks){
        var p=PULSE.get();return p==null||p.offeredFrost!=incoming||t==p.f.t&&ticks==0&&p.f.burnLive();
    }
    static boolean claimedCarrier(Object token,LivingEntity t,MobEffectInstance e,BooleanSupplier stock){
        if(!isBurn(e)||!(token instanceof Flow f))return stock.getAsBoolean();
        if(t!=f.t||f.burn!=e||!f.burnLive()||PULSE.get()!=null||!cohort(f))return true;
        if(e.getDuration()%20!=0)return stock.getAsBoolean();
        if(f.lastPulse==f.w.getGameTime())return true;
        f.lastPulse=f.w.getGameTime();var pulse=new Pulse(f,e);PULSE.set(pulse);
        try{return stock.getAsBoolean();}finally{PULSE.remove();}
    }
    public static boolean burnBody(LivingEntity t,BooleanSupplier stock){
        var f=BURNS.get(t);var p=PULSE.get();var parts=PARTS.get();
        if(f!=null&&f.burn!=null&&t.getEffect(f.burn.getEffect())==f.burn)
            return p==null||p.f!=f||p.nativeCarrier!=f.burn||stock.getAsBoolean();
        if(p==null)return stock.getAsBoolean();
        PULSE.remove();PARTS.remove();try{return stock.getAsBoolean();}
        finally{PULSE.set(p);if(parts!=null)PARTS.set(parts);}
    }
    private static boolean cohort(Flow f){
        return BURNS.get(f.t)==f&&f.t.getPersistentData().getLong(IMMUNE)==f.bornBurn+IMMUNITY;
    }
    public static boolean pulseFire(LivingEntity t,int ticks){
        var p=PULSE.get();return p==null||t==p.f.t&&ticks==0&&p.f.burnLive()&&cohort(p.f);
    }
    public static boolean childFrost(LivingEntity t,MobEffectInstance e,BooleanSupplier stock){
        var p=PULSE.get();if(p==null)return stock.getAsBoolean();var f=p.f;
        if(p.offeredFrost!=null||t!=f.t||!f.burnLive()||!cohort(f)||!ScopedNativeFrost.isFrost(e)
            ||e.getDuration()!=FROST_TICKS||e.getAmplifier()!=0||e.isAmbient()||e.isVisible()||!e.showIcon())return false;
        p.offeredFrost=e;return ScopedNativeFrost.install(f,f.a,f.t,t,e,null,FROST_TICKS,true,f.permitBurn,stock);
    }
    public static boolean split(Entity t,DamageSource d,float ratio,float amount,BooleanSupplier stock){
        var p=PULSE.get();if(p==null)return stock.getAsBoolean();var f=p.f;
        if(t!=f.t||!f.burnLive()||!cohort(f)||p.first!=null||ratio!=.9F||amount!=10F||p.side>=2)return false;
        int next=p.side+1;boolean ice=d.is(TensuraDamageTypes.ICE_ELEMENTAL), flame=d.is(TensuraDamageTypes.FLAME_BREATH);
        if(next==1&&!ice||next==2&&!flame||d.getEntity()!=f.a||d.getDirectEntity()!=f.a
            ||!(d instanceof TensuraDamageSource s)||s.tensura$getAbilityMode()!=0
            ||s.tensura$getAbilityInstance()==null||s.tensura$getAbilityInstance().getSkill()!=f.i.getSkill()
            ||(flame&&s.tensura$getElement()!=io.github.manasmods.tensura.ability.magic.Element.FLAME))return false;
        p.first=d;p.side=next;p.enteredSplit=false;p.count=p.spiritual=p.aspectual=0;
        try{return stock.getAsBoolean();}finally{p.first=p.copy=null;}
    }
    public static DamageSource copy(DamageSource d,Supplier<DamageSource> stock){
        var p=PULSE.get();var out=stock.get();
        if(p!=null&&p.first==d&&p.copy==null)p.copy=out;
        return out;
    }
    public static boolean nativeSplit(Entity t,DamageSource one,DamageSource two,BooleanSupplier stock){
        var p=PULSE.get();var old=PARTS.get();
        boolean exact=p!=null&&p.first!=null&&t==p.f.t&&p.copy!=null
            &&(one==p.first&&two==p.copy||one==p.copy&&two==p.first);
        if(exact&&p.enteredSplit)return false;
        if(exact){p.enteredSplit=true;PARTS.set(p);}else PARTS.remove();
        try{return stock.getAsBoolean();}
        finally{if(old==null)PARTS.remove();else PARTS.set(old);}
    }
    public static boolean part(Entity t,DamageSource d,float raw,BooleanSupplier stock){
        var p=PARTS.get();if(p==null||p.first==null)return stock.getAsBoolean();
        if(t!=p.f.t||!p.f.burnLive()||!cohort(p.f)||p.activeHurt!=null||p.count>=2||d!=p.first&&d!=p.copy
            ||!(d instanceof TensuraDamageSource s)||!Float.isFinite(raw)||s.tensura$getAbilityMode()!=0)return false;
        var k=s.tensura$getMagicType();
        if(k==Magic.MagicType.SPIRITUAL){if(p.spiritual!=0||Math.abs(raw-9F)>1e-4)return false;p.spiritual++;}
        else if(k==Magic.MagicType.ASPECTUAL){if(p.aspectual!=0||Math.abs(raw-1F)>1e-4)return false;p.aspectual++;}
        else return false;
        p.activeHurt=d;p.count++;try{return stock.getAsBoolean();}finally{p.activeHurt=null;}
    }
    public static boolean iframes(Entity target,int n){
        var p=PARTS.get();if(p==null||p.first==null)return true;
        return target==p.f.t&&p.f.burnLive()&&cohort(p.f)&&(n==0||n==20)&&p.count>=1;
    }
    public static void damage(LivingDamageEvent.Pre e){
        var p=PULSE.get();if(p==null||p.activeHurt!=e.getSource()||e.getEntity()!=p.f.t)return;
        var cap=((TensuraDamageSource)e.getSource()).tensura$getMagicType()==Magic.MagicType.SPIRITUAL?9.0001F:1.0001F;
        if(!p.f.burnLive()||!cohort(p.f)||!Float.isFinite(e.getNewDamage())||e.getNewDamage()>cap)e.setNewDamage(0F);
    }
    public static void tick(ServerTickEvent.Post e){
        for(var f:List.copyOf(COATS.values()))if(f.w.getServer()==e.getServer()&&!f.coatLive())close(f,true);
        for(var f:List.copyOf(BURNS.values()))if(f.w.getServer()==e.getServer()&&!f.burnLive())BURNS.remove(f.t,f);
    }
    public static void changed(LivingChangeTargetEvent e){
        if(e.isCanceled()||e.getEntity().level().isClientSide())return;
        for(var f:flows())if(e.getEntity()==f.a&&e.getNewAboutToBeSetTarget()!=f.t||e.getEntity()==f.t&&e.getNewAboutToBeSetTarget()!=f.a){
            f.revoked=true;close(f,true);
        }
    }
    private static Set<Flow> flows(){
        var ret=Collections.newSetFromMap(new IdentityHashMap<Flow,Boolean>());ret.addAll(COATS.values());ret.addAll(BURNS.values());
        var p=PRESS.get();if(p!=null)ret.add(p.f);return ret;
    }
    public static void leave(EntityLeaveLevelEvent e){
        if(e.getLevel().isClientSide())return;
        for(var f:flows())if(e.getEntity()==f.a||e.getEntity()==f.t){f.revoked=true;close(f,false);}
    }
    public static void stop(ServerStoppedEvent e){
        COATS.entrySet().removeIf(x->x.getValue().w.getServer()==e.getServer());
        BURNS.entrySet().removeIf(x->x.getValue().w.getServer()==e.getServer());
    }
}
