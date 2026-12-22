package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.manascore.skill.impl.SkillStorage;
import io.github.manasmods.tensura.ability.TensuraSkill;
import io.github.manasmods.tensura.effect.template.TensuraMobEffectInstance;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.storage.ability.AbilitySlot;
import io.github.manasmods.tensura.storage.effect.EffectStorage;
import io.github.manasmods.tensura.util.EnergyHelper;
import java.util.*;
import java.util.function.*;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.*;
import net.minecraft.resources.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.monster.Zombie;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/** Two native self-defensive toggle branches; actual learned instance only. */
public final class ScopedMysticDefenses {
    public interface Magisteel {}
    public interface Tenacity {}
    public static final String MAG="io.github.Memoires.mysticism.ability.skill.intrinsic.MagisteelBodySkill",
        TEN="io.github.Memoires.mysticism.ability.skill.intrinsic.TenacitySkill";
    private static final ResourceLocation MAG_ID=id("magisteel_body"),TEN_ID=id("tenacity");
    private static final ResourceLocation ULTRA=ResourceLocation.parse("tensura:ultraspeed_regeneration"),
        INF=ResourceLocation.parse("tensura:infinite_regeneration");
    private static final ResourceKey<MobEffect> AURA=ResourceKey.create(Registries.MOB_EFFECT,id("aura_healing"));
    private static final int WINDOW=240,SPACING=160;
    private static final double RATE=100D,RESERVE=10D;
    private static final class Pin {
        static final boolean CORE=VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()
            &&OfflinePackProjectileProfile.matchesManifest("/aci/profiles/skeleton-250.sha256",68);
        static final boolean OK=CORE&&mysticism();
        private static boolean mysticism(){
            try{return NightmareDiscovery.hasDigest("mysticism","61e98fe4666cb2baa35396dca7d4e1bb7e41069f2ddfc4af9799b2bb5eb442d3")
                &&NightmareDiscovery.hasDigest("trnightmare","46b7164fdbbc01e3261d85f8fd967133ae0f9ac3aa4bb1e479c797ae85db0fd0");}
            catch(java.io.IOException|java.security.GeneralSecurityException|RuntimeException|LinkageError no){return false;}
        }
    }
    private enum Route {BODY,HEAL}
    private enum Stage {ON,TICK,OFF}
    private static final Map<Mob,Lease> ACTIVE=new IdentityHashMap<>();
    private static final Map<ManasSkillInstance,Lease> INSTANCES=new IdentityHashMap<>();
    private static final Map<Mob,Long> NEXT=new WeakHashMap<>();
    private record Recent(Zombie foe,ServerLevel world,long at) {}
    private static final Map<Mob,Recent> WOUNDS=new WeakHashMap<>();
    private static final ThreadLocal<Input> INPUT=new ThreadLocal<>();
    private static final ThreadLocal<Pulse> PULSE=new ThreadLocal<>();
    private static final ThreadLocal<Heal> HEAL=new ThreadLocal<>();
    private static final class Lease {
        final Route route;final Mob a;final Zombie t;final ManasSkillInstance i;final SkillStorage b;final ServerLevel w;
        final long until;final BooleanSupplier permit=this::permission;
        final double baseArmor;MobEffectInstance e;AbilitySlot source;
        AttributeModifier armor,toughness;
        int lastNativeTick=Integer.MIN_VALUE;
        long lastEffect=Long.MIN_VALUE;
        long foreignGeneration;
        boolean stop,closing,foreign,borrowed;
        Lease(Route r,Mob a,Zombie t,ManasSkillInstance i,SkillStorage b){
            route=r;this.a=a;this.t=t;this.i=i;this.b=b;w=(ServerLevel)a.level();
            until=w.getGameTime()+WINDOW;baseArmor=a.getAttributeValue(Attributes.ARMOR);
        }
        boolean permission(){return !stop&&!closing&&!foreign&&w.getGameTime()<until&&i.isToggled()&&same(route,a,t,i,b);}
        boolean effects(){
            return route==Route.BODY?armor!=null&&toughness!=null
                &&mod(a,Attributes.ARMOR)==armor&&mod(a,Attributes.ARMOR_TOUGHNESS)==toughness
                :e!=null&&source!=null&&ScopedNativeFrost.owns(this,a,e)&&meta(this,e,source);
        }
    }
    private static final class Input{
        final Lease l;final Stage stage;boolean wrote,armedSetter;
        Input(Lease l,Stage s){this.l=l;stage=s;}
    }
    private static final class Pulse {
        final Lease l;final MobEffectInstance carrier;
        float missing,expectedHeal;boolean billed,attemptedHeal,healed,rejected;
        Pulse(Lease l,MobEffectInstance e){this.l=l;carrier=e;}
    }
    private static final class Heal {
        final Pulse pulse;
        final float before,maximum,severance,requested;
        float approved;
        boolean entered,event,committed,stored;
        Heal(Pulse p,float n){
            pulse=p;var a=p.l.a;requested=n;before=a.getHealth();
            maximum=a.getMaxHealth();severance=EffectStorage.getSeveranceMaxHealth(a);
        }
        boolean live(){
            var l=pulse.l;var a=l.a;
            return PULSE.get()==pulse&&ACTIVE.get(a)==l&&INSTANCES.get(l.i)==l&&l.e==pulse.carrier
                &&pulse.billed&&!pulse.rejected&&l.permission()&&l.effects()
                &&Float.isFinite(before)&&before>0F&&Float.isFinite(maximum)&&maximum>before
                &&Float.isFinite(severance)&&a.getHealth()==before&&a.getMaxHealth()==maximum
                &&EffectStorage.getSeveranceMaxHealth(a)==severance;
        }
    }
    private static ResourceLocation id(String s){return ResourceLocation.fromNamespaceAndPath("mysticism",s);}
    public static boolean auraEffect(MobEffectInstance e){return e!=null&&e.getEffect().is(AURA);}
    private static MobEffectInstance aura(LivingEntity a){return a.getActiveEffects().stream().filter(ScopedMysticDefenses::auraEffect).findFirst().orElse(null);}
    private static ResourceLocation id(Route r){return r==Route.BODY?MAG_ID:TEN_ID;}
    private static boolean enabled(){
        return Settings.enabled&&Settings.verifiedDefaults&&Settings.scopedMysticDefenses&&!Settings.legacyNativeAdapters&&Pin.OK;
    }
    private static boolean shape(Route r,ManasSkillInstance i,Mob a){
        if(i==null||!id(r).equals(i.getSkillId())||i.getModes()!=1||!(i.getSkill() instanceof TensuraSkill k)||!i.getSkill().getClass().getName().equals(r==Route.BODY?MAG:TEN)
            ||(r==Route.BODY?!(k instanceof Magisteel):!(k instanceof Tenacity))
            ||k.getMagiculeCost(a,i,0)!=0D||k.getAuraCost(a,i,0)!=0D)return false;
        try{
            var f=k.getClass().getDeclaredField("CONFIG");if(!f.trySetAccessible())return false;
            var c=f.get(null);if(c==null)return false;var cl=c.getClass();
            if(r==Route.HEAL)return cl.getField("auraCost").getDouble(c)==RATE;
            return cl.getField("highMagisteelEP").getDouble(c)==50000D&&cl.getField("pureMagisteelEP").getDouble(c)==100000D
                &&cl.getField("adamantiteEP").getDouble(c)==500000D&&cl.getField("hihiirokaneEP").getDouble(c)==1000000D;
        }catch(ReflectiveOperationException|RuntimeException no){return false;}
    }
    private static boolean toggled(SkillStorage b,ResourceLocation id){var i=b.getSkill(id).orElse(null);return i!=null&&i.isToggled();}
    private static boolean same(Route r,Mob a,Zombie t,ManasSkillInstance i,SkillStorage b){
        return enabled()&&a.getClass()==GoblinEntity.class&&t.getClass()==Zombie.class&&a.level() instanceof ServerLevel w&&w.getServer().isSameThread()
            &&t.level()==w&&w.getEntity(a.getUUID())==a&&w.getEntity(t.getUUID())==t&&a.isAlive()&&t.isAlive()&&!a.isRemoved()&&!t.isRemoved()
            &&a.getTarget()==t&&t.getTarget()==a&&a.hasLineOfSight(t)&&a.distanceToSqr(t)<=36D&&a.onGround()&&t.onGround()
            &&!a.isInLiquid()&&!t.isInLiquid()&&!a.isNoAi()&&!t.isNoAi()&&!a.isBaby()&&!t.isBaby()
            &&!a.isPassenger()&&!a.isVehicle()&&!t.isPassenger()&&!t.isVehicle()&&!a.hasInfiniteMaterials()&&!a.isUsingItem()&&!a.isSleeping()
            &&w.getNearestPlayer(a,48)==null&&w.getNearestPlayer(t,48)==null&&Combat.eligibleBaseDelayedAttack(a,t)&&Combat.ordinaryMovementMob(a)
            &&!StockCastOwnership.blocksAci(a)&&!NativeOrigins.changing(a)&&!NativeOrigins.changing(t)&&!SerpentLance.summoned(a)&&!SerpentLance.summoned(t)
            &&NativeOwnership.confirmedUnowned(a)&&NativeOwnership.confirmedUnowned(t)&&NativeOwnership.singleOwnerLane(a,t,null)
            &&SkillAPI.getSkillsFrom(a)==b&&b.getSkill(id(r)).orElse(null)==i&&shape(r,i,a)
            &&!i.isTemporarySkill()&&!i.isSubInstance()&&!i.shouldRemove()&&Double.isFinite(i.getMastery())&&i.getMastery()>=0D
            &&i.canInteractSkill(a)&&i.canBeToggled(a)&&!a.isShiftKeyDown()
            &&(r==Route.BODY||!i.isMastered(a)&&!toggled(b,ULTRA)&&!toggled(b,INF)
                &&!com.github.hvnbael.trnightmare.ability.magic.blood.BloodRite.pacted(a));
    }
    private static AttributeModifier mod(LivingEntity a,Holder<Attribute> h){
        var x=a.getAttribute(h);return x==null?null:x.getModifier(MAG_ID);
    }
    private static float gap(LivingEntity a){return EffectStorage.getSeveranceMaxHealth(a)-a.getHealth();}
    private static boolean vacancy(Route r,Mob a){
        if(!a.getActiveEffects().isEmpty())return false;
        if(r==Route.HEAL){
            var d=TensuraStorages.getExistenceFrom(a);float diff=gap(a);
            return aura(a)==null&&d!=null&&Float.isFinite(diff)&&diff>=2F&&Float.isFinite(a.getHealth())
                &&Double.isFinite(d.getAura())&&d.getAura()>=RESERVE+RATE&&Double.isFinite(d.getMagicule());
        }
        var ep=EnergyHelper.getMaxEP(a);
        return Double.isFinite(ep)&&ep>=0D&&ep<50000D&&a.getAttribute(Attributes.ARMOR)!=null&&a.getAttribute(Attributes.ARMOR_TOUGHNESS)!=null
            &&Double.isFinite(a.getAttributeValue(Attributes.ARMOR))&&a.getAttributeValue(Attributes.ARMOR)<=4D
            &&mod(a,Attributes.ARMOR)==null&&mod(a,Attributes.ARMOR_TOUGHNESS)==null;
    }
    private static boolean ready(Route r,Mob a,Zombie t,ManasSkillInstance i,SkillStorage b){
        if(!same(r,a,t,i,b)||i.isToggled()||i.onCoolDown(0)||!i.canActivateSkill(a,0)||!b.getHeldSkills().isEmpty()
            ||!vacancy(r,a)||b.getLearnedSkills().stream().anyMatch(x->x!=i&&x.isToggled()))return false;
        var wound=WOUNDS.get(a);return wound!=null&&wound.foe==t&&wound.world==a.level()
            &&wound.world.getGameTime()-wound.at<=40L;
    }
    static boolean start(Mob a,LivingEntity t,SkillStorage b){
        if(!enabled()||a.getClass()!=GoblinEntity.class||!(t instanceof Zombie z)||z.getClass()!=Zombie.class||INPUT.get()!=null
            ||ACTIVE.containsKey(a)||ACTIVE.size()>=12||a.level().getGameTime()<NEXT.getOrDefault(a,0L))return false;
        for(var r:List.of(Route.HEAL,Route.BODY)){
            var i=b.getSkill(id(r)).orElse(null);if(i==null||!ready(r,a,z,i,b))continue;
            var l=new Lease(r,a,z,i,b);var in=new Input(l,Stage.ON);NEXT.put(a,l.w.getGameTime()+SPACING);
            boolean okay=false;
            try{
                okay=ExtraToggles.change(a,b,i,true,()->{
                    if(!ready(r,a,z,i,b))return false;
                    ACTIVE.put(a,l);INSTANCES.put(i,l);in.armedSetter=true;INPUT.set(in);return true;
                })&&l.permission()&&l.effects()&&(r!=Route.BODY||a.getAttributeValue(Attributes.ARMOR)>l.baseArmor);
                return okay;
            }finally{if(INPUT.get()==in)INPUT.remove();if(!okay&&ACTIVE.get(a)==l)close(l,false);}
        }
        return false;
    }
    public static void arm(LivingEntity a,AttributeInstance attr,AttributeModifier x,Runnable stock){
        var in=INPUT.get();
        if(in==null||in.l.a!=a){stock.run();return;}var l=in.l;
        if(in.stage!=Stage.ON||l.route!=Route.BODY||!l.permission()||!MAG_ID.equals(x.id())||attr.getModifier(MAG_ID)!=null
            ||x.operation()!=AttributeModifier.Operation.ADD_VALUE||!Double.isFinite(x.amount())||x.amount()<0D||x.amount()>64D)return;
        if(attr==a.getAttribute(Attributes.ARMOR)&&x.amount()>0D&&l.armor==null)l.armor=x;
        else if(attr==a.getAttribute(Attributes.ARMOR_TOUGHNESS)&&l.toughness==null)l.toughness=x;
        else return;
        stock.run();
        if(attr.getModifier(MAG_ID)!=x)l.stop=true;
    }
    public static boolean offArmor(LivingEntity a,AttributeInstance attr,ResourceLocation key,BooleanSupplier stock){
        var in=INPUT.get();
        if(in==null||in.l.a!=a)return stock.getAsBoolean();
        var l=in.l;if(in.stage!=Stage.OFF||l.route!=Route.BODY||!MAG_ID.equals(key))return false;
        var want=attr==a.getAttribute(Attributes.ARMOR)?l.armor:attr==a.getAttribute(Attributes.ARMOR_TOUGHNESS)?l.toughness:null;
        return want!=null&&attr.getModifier(key)==want&&stock.getAsBoolean();
    }
    private static boolean meta(Lease l,MobEffectInstance e,AbilitySlot expected){
        var m=(TensuraMobEffectInstance)(Object)e;var s=m.tensura$getSourceAbility();
        return auraEffect(e)&&m.tensura$hasSource()&&l.a.getUUID().equals(m.tensura$getSource())&&s!=null
            &&(expected==null||s==expected)&&s.getSkill()==l.i.getSkill()&&s.getMode()==0;
    }
    public static boolean auraOn(LivingEntity a,MobEffectInstance e,Entity source,ManasSkill skill,BooleanSupplier stock){
        var in=INPUT.get();if(in==null||in.l.a!=a)return stock.getAsBoolean();var l=in.l;
        if(in.wrote||in.stage==Stage.OFF||l.route!=Route.HEAL||source!=a||skill!=l.i.getSkill()||!l.permission()
            ||!auraEffect(e)||e.getDuration()!=240||e.getAmplifier()!=0||e.isAmbient()||e.isVisible()||e.showIcon()
            ||l.e!=null&&(aura(a)!=l.e||!meta(l,l.e,l.source)))return false;
        in.wrote=true;
        if(!ScopedNativeFrost.install(l,l.a,l.t,a,e,a,240,false,l.permit,stock)){l.stop=true;return false;}
        var live=aura(a);var incoming=((TensuraMobEffectInstance)(Object)e).tensura$getSourceAbility();
        if(live==null||!meta(l,e,incoming)||!ScopedNativeFrost.owns(l,a,live)||!meta(l,live,null)){
            if(live!=null)ScopedNativeFrost.retireExact(l,a,live);l.stop=true;return false;
        }
        var offered=((TensuraMobEffectInstance)(Object)live).tensura$getSourceAbility();
        if(live!=e&&offered!=l.source&&offered!=incoming){ScopedNativeFrost.retireExact(l,a,live);l.stop=true;return false;}
        l.e=live;l.source=offered;return true;
    }
    public static boolean auraOff(LivingEntity a,Holder<MobEffect> h,BooleanSupplier stock){
        var in=INPUT.get();if(in==null||in.l.a!=a)return stock.getAsBoolean();var l=in.l;
        return in.stage==Stage.OFF&&l.route==Route.HEAL&&h.is(AURA)&&l.e!=null&&ScopedNativeFrost.retireExact(l,a,l.e);
    }
    public static void scheduled(ManasSkillInstance i,LivingEntity a,Runnable stock){
        var l=INSTANCES.get(i);
        if(l==null||a!=l.a||l.route!=Route.HEAL){stock.run();return;}
        int n=l.w.getServer().getTickCount();
        if(!l.permission()||!l.effects()||n%100!=0||n==l.lastNativeTick||INPUT.get()!=null)return;
        l.lastNativeTick=n;var in=new Input(l,Stage.TICK);INPUT.set(in);
        try{stock.run();}finally{INPUT.remove();if(!in.wrote||!l.permission()||!l.effects())l.stop=true;}
    }
    static boolean carrier(Object token,LivingEntity a,MobEffectInstance e,BooleanSupplier stock){
        if(!(token instanceof Lease l)||l.route!=Route.HEAL||!auraEffect(e))return stock.getAsBoolean();
        if(a!=l.a||e!=l.e||!l.permission()||!l.effects()||e.getDuration()%16!=0||PULSE.get()!=null)return true;
        if(l.lastEffect==l.w.getGameTime())return true;
        var d=TensuraStorages.getExistenceFrom(a);
        if(d==null||!Double.isFinite(d.getAura())||d.getAura()<RESERVE){l.stop=true;return true;}
        l.lastEffect=l.w.getGameTime();var f=new Pulse(l,e);PULSE.set(f);
        try{
            boolean out=stock.getAsBoolean();
            if(!out||f.rejected||f.billed&&!f.healed)l.stop=true;
            return out||aura(a)!=e;
        }
        finally{PULSE.remove();}
    }
    public static boolean healingBody(LivingEntity a,BooleanSupplier stock){
        var p=PULSE.get();if(p==null){
            var l=a instanceof Mob m?ACTIVE.get(m):null;
            return l!=null&&l.route==Route.HEAL&&l.e!=null&&aura(a)==l.e||stock.getAsBoolean();
        }
        if(p.l.a==a)return p.l.permission()&&p.carrier==aura(a)?stock.getAsBoolean():true;
        PULSE.remove();try{return stock.getAsBoolean();}finally{PULSE.set(p);}
    }
    public static double pay(LivingEntity a,double amount,double floor,DoubleSupplier stock){
        var f=PULSE.get();if(f==null)return stock.getAsDouble();var l=f.l;
        float missing=gap(a);
        var d=TensuraStorages.getExistenceFrom(a);
        if(f.billed||a!=l.a||!l.permission()||!l.effects()||d==null||!Float.isFinite(missing)||missing<=0F
            ||amount!=(double)missing*RATE||floor!=RESERVE||!Double.isFinite(d.getAura())||d.getAura()<RESERVE){
            f.rejected=true;return Math.max(0D,amount);
        }
        var prior=d.getAura();var mp=d.getMagicule();var shp=d.getSpiritualHealth();
        f.billed=true;f.missing=missing;
        double shortfall=stock.getAsDouble();
        f.rejected=TensuraStorages.getExistenceFrom(a)!=d||!Double.isFinite(shortfall)||d.getMagicule()!=mp||d.getSpiritualHealth()!=shp
            ||Math.abs(d.getAura()-Math.max(RESERVE,prior-amount))>1e-5
            ||Math.abs(shortfall-Math.max(0D,amount-(prior-RESERVE)))>1e-5;
        f.expectedHeal=(float)(missing-(double)(float)shortfall/RATE);
        return shortfall;
    }
    public static void heal(LivingEntity a,float amount,Runnable stock){
        var f=PULSE.get();if(f==null){stock.run();return;}
        if(f.l.a!=a){stock.run();return;}
        if(f.attemptedHeal||HEAL.get()!=null||!Float.isFinite(amount)||amount<=0F||amount>f.missing
            ||Math.abs(amount-f.expectedHeal)>=1e-4F)return;
        var h=new Heal(f,amount);if(!h.live())return;
        f.attemptedHeal=true;HEAL.set(h);
        try{stock.run();f.healed=h.stored&&a.getHealth()>h.before&&a.getHealth()<=h.maximum;}
        finally{HEAL.remove();}
    }
    public static void enterHeal(LivingEntity a,float amount,Runnable stock){
        var h=HEAL.get();if(h==null||h.pulse.l.a!=a){stock.run();return;}
        if(h.entered){
            // A listener's independent heal, even on this entity, is not our provider invocation.
            HEAL.remove();try{stock.run();}finally{HEAL.set(h);}
            return;
        }
        if(amount!=h.requested||!h.live())return;
        h.entered=true;stock.run();
    }
    public static float healEvent(LivingEntity a,float requested,Supplier<Float> stock){
        var h=HEAL.get();if(h==null||h.pulse.l.a!=a)return stock.get();
        if(!h.entered||h.event||requested!=h.requested||!h.live())return 0F;
        h.event=true;float approved=stock.get();
        h.approved=h.live()&&Float.isFinite(approved)&&approved>0F&&approved<=requested?approved:0F;
        return h.approved;
    }
    public static void healCommit(LivingEntity a,float value,Runnable stock){
        var h=HEAL.get();if(h==null||h.pulse.l.a!=a){stock.run();return;}
        if(!h.entered||!h.event||h.committed||h.approved<=0F||!h.live()||!Float.isFinite(value)
            ||value!=h.before+h.approved)return;
        h.committed=true;stock.run(); // Exactly stock setHealth, including its normal max-health clamp.
        h.stored=a.getHealth()>h.before&&a.getHealth()==Math.min(value,h.maximum);
    }
    public static boolean mayShareNativeHeal(LivingEntity a){
        var h=HEAL.get();return h==null||h.pulse.l.a!=a||h.live();
    }
    private static void clearArmor(Lease l){
        var a=l.a.getAttribute(Attributes.ARMOR);var t=l.a.getAttribute(Attributes.ARMOR_TOUGHNESS);
        if(a!=null&&l.armor!=null&&a.getModifier(MAG_ID)==l.armor)a.removeModifier(MAG_ID);
        if(t!=null&&l.toughness!=null&&t.getModifier(MAG_ID)==l.toughness)t.removeModifier(MAG_ID);
    }
    private static boolean ownBit(Lease l,long generation){
        return l.borrowed&&!l.foreign&&l.foreignGeneration==generation&&INSTANCES.get(l.i)==l&&ACTIVE.get(l.a)==l
            &&SkillAPI.getSkillsFrom(l.a)==l.b&&l.b.getSkill(id(l.route)).orElse(null)==l.i&&l.i.isToggled();
    }
    private static void close(Lease l,boolean foreign){
        if(l.closing)return;
        if(INPUT.get()!=null&&INPUT.get().l==l){l.stop=true;l.foreign|=foreign;return;}
        l.closing=true;l.foreign|=foreign;
        var outer=INPUT.get();var in=new Input(l,Stage.OFF);long generation=l.foreignGeneration;
        try{
            if(ownBit(l,generation)){
                // OFF listeners run without an armed input; any setter/reload there is foreign.
                boolean off=ExtraToggles.change(l.a,l.b,l.i,false,()->{
                    if(!ownBit(l,generation))return false;
                    in.armedSetter=true;INPUT.set(in);return true;
                });
                if(!off&&ownBit(l,generation)){
                    // Roll back only the originally borrowed bit, never an externally rewritten one.
                    in.armedSetter=true;INPUT.set(in);l.i.setToggled(false);l.b.checkAndMarkDirty(l.i);
                }
            }
        }finally{
            if(INPUT.get()==in){if(outer==null)INPUT.remove();else INPUT.set(outer);}
            clearArmor(l);
            if(l.e!=null)ScopedNativeFrost.retireExact(l,l.a,l.e);
            ACTIVE.remove(l.a,l);INSTANCES.remove(l.i,l);
        }
    }
    public static boolean serialized(ManasSkillInstance i,String key,boolean stock){
        var l=INSTANCES.get(i);return stock&&(l==null||!l.borrowed||l.foreign||!"Toggled".equals(key));
    }
    public static void setter(ManasSkillInstance i,boolean desired){
        var l=INSTANCES.get(i);if(l==null)return;
        var f=INPUT.get();
        if(f!=null&&f.l==l&&f.armedSetter&&!l.foreign&&f.stage==(desired?Stage.ON:Stage.OFF)){
            f.armedSetter=false;l.borrowed=desired;return;
        }
        foreignState(i);
    }
    public static void foreignState(ManasSkillInstance i){
        var l=INSTANCES.get(i);if(l==null)return;
        l.foreignGeneration++;l.foreign=true;l.borrowed=false;
        close(l,true);
    }
    public static ListTag saveArmor(LivingEntity t,ListTag list){
        if(!(t instanceof Mob a)||!(t.level() instanceof ServerLevel w)||!w.getServer().isSameThread())return list;
        var l=ACTIVE.get(a);if(l==null||l.route!=Route.BODY)return list;
        for(var h:List.of(Attributes.ARMOR,Attributes.ARMOR_TOUGHNESS)){
            var x=h.equals(Attributes.ARMOR)?l.armor:l.toughness;var name=h.unwrapKey().orElse(null);
            if(x==null||name==null||mod(t,h)!=x)continue;
            var encoded=x.save();
            for(int n=0;n<list.size();n++){
                var item=list.getCompound(n);if(!item.getString("id").equals(name.location().toString()))continue;
                var values=item.getList("modifiers",Tag.TAG_COMPOUND);
                for(int j=values.size()-1;j>=0;j--)if(encoded.equals(values.getCompound(j)))values.remove(j);
            }
        }
        return list;
    }
    static void wound(LivingDamageEvent.Post e){
        if(!enabled()||!(e.getEntity() instanceof Mob a)||a.getClass()!=GoblinEntity.class||!(a.level() instanceof ServerLevel w)
            ||!w.getServer().isSameThread()||!(e.getSource().getEntity() instanceof Zombie t)||t.getClass()!=Zombie.class
            ||e.getSource().getDirectEntity()!=t||!e.getSource().is(DamageTypes.MOB_ATTACK)||!(e.getNewDamage()>0F)
            ||e.getNewDamage()>12F||a.getTarget()!=t||t.getTarget()!=a)return;
        WOUNDS.put(a,new Recent(t,w,w.getGameTime()));
    }
    static void incoming(LivingIncomingDamageEvent e){
        if(!(e.getEntity() instanceof Mob a)||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        var l=ACTIVE.get(a);
        if(l!=null&&(e.getSource().getEntity()!=l.t||e.getSource().getDirectEntity()!=l.t||!e.getSource().is(DamageTypes.MOB_ATTACK)
            ||!l.permission()||!l.effects()))close(l,false);
    }
    static void pre(EntityTickEvent.Pre e){
        if(!(e.getEntity() instanceof Mob a)||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        var l=ACTIVE.get(a);if(l!=null&&(!l.permission()||!l.effects()))close(l,false);
    }
    static void target(LivingChangeTargetEvent e){
        if(e.isCanceled()||!(e.getEntity().level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        for(var l:List.copyOf(ACTIVE.values()))if(e.getEntity()==l.a&&e.getNewAboutToBeSetTarget()!=l.t
            ||e.getEntity()==l.t&&e.getNewAboutToBeSetTarget()!=l.a)close(l,false);
    }
    static void leave(EntityLeaveLevelEvent e){
        if(!(e.getLevel() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        for(var l:List.copyOf(ACTIVE.values()))if(e.getEntity()==l.a||e.getEntity()==l.t)close(l,false);
    }
    static void stopped(ServerStoppedEvent e){
        for(var l:List.copyOf(ACTIVE.values()))if(l.w.getServer()==e.getServer()){ACTIVE.remove(l.a,l);INSTANCES.remove(l.i,l);}
    }
    private ScopedMysticDefenses(){}
}
