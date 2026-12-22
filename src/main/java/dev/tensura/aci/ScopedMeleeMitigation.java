package dev.tensura.aci;

import com.github.hvnbael.trnightmare.config.ability.skill.NightmareIntrinsicSkillConfig;
import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.race.api.RaceAPI;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.manascore.skill.api.SkillEvents;
import io.github.manasmods.manascore.skill.impl.SkillStorage;
import io.github.manasmods.tensura.damage.TensuraDamageHelper;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.storage.ability.AbilitySlot;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Zombie;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

/** Borrows the NPC's own native toggle for one genuinely dispatched melee mitigation callback.
 * No ACI damage amount, skill grant, resource, item, cooldown, cast mode, or persistent state. */
public final class ScopedMeleeMitigation {
    public static final String AZATHOTH="com.foxablazeultimate.ability.skill.azathoth.AzathothSkill";
    public static final String EYE="com.github.hvnbael.trnightmare.ability.skill.intrinsic.MagicalEyeSkill";
    public static final String FORTITUDE="com.github.hvnbael.trnightmare.ability.skill.laguna.FortitudeBlessingSkill";
    private static final ResourceLocation EARTH=ResourceLocation.parse("trnightmare:god_of_earth");
    private static final ResourceLocation SEER=ResourceLocation.parse("trnightmare:one_eyed_god");
    private enum Route {
        AZATHOTH("foxablazeultimate:azathoth",ScopedMeleeMitigation.AZATHOTH,6),
        EYE("trnightmare:magical_eye",ScopedMeleeMitigation.EYE,1),
        FORTITUDE("trnightmare:fortitude_blessing",ScopedMeleeMitigation.FORTITUDE,1);
        final ResourceLocation id;final String type;final int modes;
        Route(String id,String type,int modes){this.id=ResourceLocation.parse(id);this.type=type;this.modes=modes;}
        boolean enabled(){return switch(this){
            case AZATHOTH -> Settings.scopedAzathothMitigation&&Pins.FOX;
            case EYE -> Settings.scopedMagicalEyeMitigation&&Pins.EYE;
            case FORTITUDE -> Settings.scopedFortitudeBlessing&&Pins.EYE;
        };}
        boolean shape(ManasSkillInstance i){
            return i!=null&&id.equals(i.getSkillId())&&i.getModes()==modes&&type.equals(i.getSkill().getClass().getName())
                &&(switch(this){
                    case AZATHOTH -> i.getSkill() instanceof AzathothWoven;
                    case EYE -> i.getSkill() instanceof EyeWoven;
                    case FORTITUDE -> i.getSkill() instanceof FortitudeWoven;
                });
        }
        float factor(LivingEntity d,ManasSkillInstance i){
            if(this==AZATHOTH)return FoxConfig.nativeFactor();
            if(this==FORTITUDE)return .5F;
            var cfg=ConfigRegistry.getConfig(NightmareIntrinsicSkillConfig.class);
            var x=cfg==null?null:cfg.MagicalEye;
            return x==null||x.takenDamageMultiplierNormal!=.70F||x.takenDamageMultiplierMastered!=.50F
                ?Float.NaN:i.isMastered(d)?.50F:.70F;
        }
    }
    public interface AzathothWoven {}
    public interface EyeWoven {}
    public interface FortitudeWoven {}
    public interface BitWoven {}
    private ScopedMeleeMitigation(){}

    private static final class Pins {
        static final boolean BASE=VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair();
        static final boolean FOX=BASE&&fox();
        static final boolean EYE=BASE&&OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11);
        private static boolean fox(){
            try{return OfflinePackProjectileProfile.matches()&&NightmareDiscovery.hasDigest("foxablazeultimate",
                "90cab0f9274f804e2e6eafac15dd1521385d317a563a0583661e089d911e5472");}
            catch(java.io.IOException|java.security.GeneralSecurityException|RuntimeException|LinkageError unavailable){return false;}
        }
    }
    private static final class FoxConfig {
        static float nativeFactor(){
            var cfg=com.foxablazeultimate.config.AzathothConfig.settings();
            return cfg!=null&&cfg.physicalDamageReduction==.70D?(float)(1D-.70D):Float.NaN;
        }
    }
    private static boolean enabled(){
        return Settings.enabled&&Settings.verifiedDefaults&&!Settings.legacyNativeAdapters
            &&(Route.AZATHOTH.enabled()||Route.EYE.enabled()||Route.FORTITUDE.enabled());
    }
    private static boolean ordinaryEyeRace(LivingEntity a){
        var store=RaceAPI.getRaceFrom(a);var r=store==null?null:store.getRace().orElse(null);
        return r==null||!EARTH.equals(r.getRaceId())&&!SEER.equals(r.getRaceId());
    }
    private static final class Melee {
        final Mob a,d; final DamageSource source; final ServerLevel w;
        Changeable<Float> box;
        boolean preSeen,proposed;
        Melee(Mob a,Mob d,DamageSource source){this.a=a;this.d=d;this.source=source;w=(ServerLevel)a.level();}
    }
    private record SlotReceipt(NativeSlot slot,AbilitySlot real){}
    private static final class Lease {
        final Melee m; final SkillStorage book; final ManasSkillInstance i; final Changeable<Float> box;
        final Route route;final SlotReceipt slot;
        final float before,expected;
        volatile boolean owns,foreign;
        int armed;
        boolean provider,entered,wrote,sound;
        Lease(Melee m,SkillStorage book,ManasSkillInstance i,Changeable<Float> box,float before,Route route,float factor,SlotReceipt slot){
            this.m=m;this.book=book;this.i=i;this.box=box;this.before=before;this.route=route;this.slot=slot;expected=before*factor;
        }
    }
    private static final ThreadLocal<Melee> CONTACT=new ThreadLocal<>();
    private static final ThreadLocal<Lease> LEASE=new ThreadLocal<>();
    // Serializer may snapshot on a different thread; keyed by instance identity, never ID or entity UUID.
    private static final Map<ManasSkillInstance,Lease> BORROWED=Collections.synchronizedMap(new IdentityHashMap<>());

    private static boolean source(Mob a,DamageSource s){
        return s!=null&&s.is(DamageTypes.MOB_ATTACK)&&s.isDirect()&&s.getEntity()==a&&s.getDirectEntity()==a
            &&!s.is(DamageTypeTags.IS_PROJECTILE)&&!s.is(DamageTypeTags.BYPASSES_INVULNERABILITY)
            &&s instanceof TensuraDamageSource t&&t.tensura$getAbilityInstance()==null&&TensuraDamageHelper.isPhysicalAttack(s)
            &&!TensuraDamageHelper.isTensuraMagic(s)
            &&t.tensura$getSkillType()!=io.github.manasmods.tensura.ability.skill.Skill.SkillType.ULTIMATE;
    }
    private static boolean paired(Mob a,Mob d,ServerLevel w){
        if(a.getClass()!=Zombie.class||d.getClass()!=GoblinEntity.class||a.level()!=w||d.level()!=w
            ||!w.getServer().isSameThread()||w.getEntity(a.getUUID())!=a||w.getEntity(d.getUUID())!=d
            ||a.getTarget()!=d||d.getTarget()!=a||!a.isAlive()||!d.isAlive()||a.isRemoved()||d.isRemoved()
            ||a.isBaby()||d.isBaby()||a.isNoAi()||d.isNoAi()||a.isInvulnerable()||d.isInvulnerable()
            ||!a.onGround()||!d.onGround()||a.isInLiquid()||d.isInLiquid()||a.isUsingItem()||d.isUsingItem()
            ||a.isSleeping()||d.isSleeping()||a.isShiftKeyDown()||d.isShiftKeyDown()
            ||a.isPassenger()||a.isVehicle()||d.isPassenger()||d.isVehicle()||!a.getMainHandItem().isEmpty()
            ||!a.getOffhandItem().isEmpty()||a.distanceToSqr(d)>16D||!a.hasLineOfSight(d)
            ||!a.canAttack(d)||!d.canAttack(a)||Combat.friendly(d,a)||Combat.operatorDisabled(d)
            ||!Combat.eligibleBaseDelayedAttack(d,a)||!Combat.ordinaryMovementMob(d)
            ||StockCastOwnership.blocksAci(d)||NativeOrigins.changing(a)||NativeOrigins.changing(d)
            ||SerpentLance.summoned(a)||SerpentLance.summoned(d)
            ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(d)
            ||!NativeOwnership.singleOwnerLane(a,d,null))return false;
        return w.getNearestPlayer(d,48)==null&&w.getNearestPlayer(a,48)==null;
    }
    private static boolean onlyOwnRoute(SkillStorage book,Route route){
        for(var other:Route.values())if(other!=route&&book.getSkill(other.id).isPresent())return false;
        return true;
    }
    private static boolean exactSlot(Melee m,ManasSkillInstance i,SlotReceipt receipt){
        if(receipt==null)return false;
        var s=TensuraStorages.getAbilityFrom(m.d);
        if(s==null||s.getActivePreset()!=receipt.slot.preset())return false;
        var l=s.getAbilitySlots(s.getActivePreset());int k=receipt.slot.index();
        return k>=0&&k<l.size()&&l.get(k)==receipt.real&&s.isAbilityInActivePreset(k,i.getSkill(),0);
    }
    private static boolean ready(Melee m,SkillStorage book,ManasSkillInstance i,Route route,boolean on,SlotReceipt slot){
        return enabled()&&route.enabled()&&CONTACT.get()==m&&m.box!=null&&source(m.a,m.source)&&paired(m.a,m.d,m.w)&&book!=null
            &&book==SkillAPI.getSkillsFrom(m.d)&&book.getOwner()==m.d&&book.getHeldSkills().isEmpty()
            &&i instanceof BitWoven&&route.shape(i)&&book.getSkill(route.id).orElse(null)==i
            &&onlyOwnRoute(book,route)
            &&(route!=Route.FORTITUDE||i.getParentSkill()==null&&(slot==null&&!on||exactSlot(m,i,slot)))
            &&Float.isFinite(route.factor(m.d,i))&&(route!=Route.EYE||ordinaryEyeRace(m.d))
            &&!i.isTemporarySkill()&&!i.isSubInstance()&&!i.shouldRemove()&&Double.isFinite(i.getMastery())&&i.getMastery()>=0D
            &&i.isToggled()==on&&i.canBeToggled(m.d)&&i.canInteractSkill(m.d)&&i.isToggled()==on
            &&SkillAPI.getSkillsFrom(m.d)==book&&book.getSkill(route.id).orElse(null)==i;
    }
    private static boolean original(Lease f,LivingEntity d,DamageSource s,Changeable<?> box){
        return LEASE.get()==f&&f.owns&&!f.foreign&&BORROWED.get(f.i)==f&&f.m.d==d&&f.m.source==s&&f.box==box
            &&f.m.box==box&&ready(f.m,f.book,f.i,f.route,true,f.slot)&&f.owns&&!f.foreign;
    }

    public static boolean melee(Mob a,Entity raw,DamageSource s,float amount,BooleanSupplier stock){
        return ScopedAxoDragonArmor.melee(a,raw,s,amount,()->ScopedSpiritSorcerer.contact(a,raw,s,amount,()->
            ScopedElegyRefinement.contact(a,raw,s,amount,()->
            ScopedAbnormallyLucky.contact(a,raw,s,amount,()->
            ScopedSoulPlunderer.contact(a,raw,s,amount,()->
            ScopedAssaultMode.melee(a,raw,s,amount,()->
            ScopedSteelAxoHaki.melee(a,raw,s,amount,()->
            ScopedBoundlessNeverZero.melee(a,raw,s,amount,()->
            ScopedAscensionVenom.melee(a,raw,s,amount,()->ScopedShapeForgotten.melee(a,raw,s,amount,()->baseMelee(a,raw,s,amount,stock)))))))))));
    }
    private static boolean baseMelee(Mob a,Entity raw,DamageSource s,float amount,BooleanSupplier stock){
        if(!enabled()||a.getClass()!=Zombie.class||raw==null||raw.getClass()!=GoblinEntity.class
            ||!(raw instanceof Mob d)||!(a.level() instanceof ServerLevel w)||!Float.isFinite(amount)||amount<=0F
            ||!source(a,s)||!paired(a,d,w)||CONTACT.get()!=null)return stock.getAsBoolean();
        var m=new Melee(a,d,s);
        CONTACT.set(m);
        try{return stock.getAsBoolean();}finally{CONTACT.remove();}
    }
    public static <T> T pre(LivingDamageEvent.Pre e,LivingEntity d,DamageSource s,Changeable<Float> box,Supplier<T> stock){
        return ScopedSteelAxoHaki.pressure(e,d,s,box,()->ScopedStripesObject.pre(e,d,s,box,()->ScopedShapeForgotten.pre(e,d,s,box,()->basePre(e,d,s,box,stock))));
    }
    private static <T> T basePre(LivingDamageEvent.Pre e,LivingEntity d,DamageSource s,Changeable<Float> box,Supplier<T> stock){
        var m=CONTACT.get();
        if(m==null||m.preSeen||m.d!=d||m.source!=s||e.getEntity()!=d||e.getSource()!=s
            ||box==null||box.get()==null||box.get().floatValue()!=e.getNewDamage()||!source(m.a,s))
            return stock.get();
        m.preSeen=true;m.box=box;
        try{return stock.get();}finally{m.box=null;}
    }
    public static boolean incoming(ManasSkillInstance i,LivingEntity d,DamageSource s,Changeable<Float> box,BooleanSupplier stock){
        return ScopedStripesObject.incoming(i,d,s,box,()->ScopedShapeForgotten.incoming(i,d,s,box,()->baseIncoming(i,d,s,box,stock)));
    }
    private static boolean baseIncoming(ManasSkillInstance i,LivingEntity d,DamageSource s,Changeable<Float> box,BooleanSupplier stock){
        var m=CONTACT.get();
        if(m==null||m.proposed||m.d!=d||m.source!=s||m.box==null||m.box!=box
            ||i==null||LEASE.get()!=null)return stock.getAsBoolean();
        var route=Route.AZATHOTH.shape(i)?Route.AZATHOTH:Route.EYE.shape(i)?Route.EYE:Route.FORTITUDE.shape(i)?Route.FORTITUDE:null;
        if(route==null||!route.enabled())return stock.getAsBoolean();
        var book=SkillAPI.getSkillsFrom(d);
        Float initial=box.get();
        if(initial==null||!Float.isFinite(initial)||initial<=0F||initial>16F||!ready(m,book,i,route,false,null))
            return stock.getAsBoolean();
        if(route!=Route.FORTITUDE)return borrow(m,book,i,d,s,box,initial,route,null,stock);
        if(TensuraStorages.getAbilityFrom(m.d)==null)return stock.getAsBoolean();
        var slot=NativeSlot.choose(m.d,i,0,true);
        if(slot==null||!slot.temporary()||slot.original().getSkill()!=null)return stock.getAsBoolean();
        boolean[] called={false};
        boolean value=slot.perform(m.d,i,0,()->{
            var b=TensuraStorages.getAbilityFrom(m.d);
            int key=slot.index();
            if(b==null||b.getActivePreset()!=slot.preset()||key<0)return false;
            var slots=b.getAbilitySlots(slot.preset());
            if(key>=slots.size())return false;
            var receipt=new SlotReceipt(slot,slots.get(key));
            if(!exactSlot(m,i,receipt)||!ready(m,book,i,route,false,receipt))return false;
            called[0]=true;return borrow(m,book,i,d,s,box,initial,route,receipt,stock);
        });
        return called[0]?value:stock.getAsBoolean();
    }
    private static boolean borrow(Melee m,SkillStorage book,ManasSkillInstance i,LivingEntity d,DamageSource s,
                                  Changeable<Float> box,float initial,Route route,SlotReceipt receipt,BooleanSupplier stock){
        m.proposed=true;
        var choice=Changeable.of(i);
        if(SkillEvents.TOGGLE_SKILL.invoker().toggleSkill(choice,d).isFalse()||choice.get()!=i
            ||!ready(m,book,i,route,false,receipt)||box.get()==null||box.get().floatValue()!=initial
            ||BORROWED.containsKey(i))return stock.getAsBoolean();
        float factor=route.factor(d,i);
        if(!Float.isFinite(factor)||factor<=0F||factor>=1F)return stock.getAsBoolean();
        var f=new Lease(m,book,i,box,initial,route,factor,receipt);
        BORROWED.put(i,f);LEASE.set(f);
        try{
            try{
                writeBit(f,true);
                if(f.owns&&!f.foreign&&i.isToggled()&&(route!=Route.EYE||ordinaryEyeRace(d)))i.onToggleOn(d);
            }catch(RuntimeException|LinkageError unavailable){
                // The native hit must still proceed; do not call a provider from a failed activation.
            }
            if(!original(f,d,s,box)||box.get()==null||box.get().floatValue()!=f.before){
                close(f);
                return stock.getAsBoolean();
            }
            return stock.getAsBoolean();
        }finally{
            // Never call stock twice, even if it threw. No bit persists beyond this exact callback.
            try{close(f);}finally{if(LEASE.get()==f)LEASE.remove();}
        }
    }
    private static void writeBit(Lease f,boolean value){
        f.armed=value?1:2;
        try{f.i.setToggled(value);}finally{f.armed=0;}
    }
    private static void close(Lease f){
        if(BORROWED.get(f.i)!=f)return;
        try{
            if(f.owns&&!f.foreign&&f.i.isToggled()){
                boolean off=false;
                try{
                    var choose=Changeable.of(f.i);
                    off=!SkillEvents.TOGGLE_SKILL.invoker().toggleSkill(choose,f.m.d).isFalse()&&choose.get()==f.i;
                }finally{
                    // Even a vetoed off cannot leave an ACI borrowed bit behind. Do not run provider OFF on a veto.
                    if(f.owns&&!f.foreign&&f.i.isToggled()){
                        writeBit(f,false);
                        if(off&&!f.foreign&&!f.i.isToggled()&&(f.route!=Route.EYE||ordinaryEyeRace(f.m.d)))f.i.onToggleOff(f.m.d);
                    }
                }
            }
        }finally{BORROWED.remove(f.i,f);}
    }
    public static void nativeBit(ManasSkillInstance i,boolean value,boolean setter,Runnable stock){
        NightmareElementRelease.bit(i,value,setter,()->priorNativeBit(i,value,setter,stock));
    }
    private static void priorNativeBit(ManasSkillInstance i,boolean value,boolean setter,Runnable stock){
        ScopedAxoDragonArmor.bit(i,value,setter,()->ScopedFourthWall.bit(i,value,setter,()->ScopedCriticalBlessing.bit(i,value,setter,()->ScopedMysticSpark.nativeBit(i,value,setter,()->ScopedConcentrator.bit(i,value,setter,()->ScopedCurrentUnbroken.nativeBit(i,value,setter,()->ScopedSpiritSorcerer.nativeBit(i,value,setter,()->ScopedPhotonBlade.nativeBit(i,value,setter,()->ScopedAscensionBloodAmplifier.nativeBit(i,value,setter,()->ScopedAbnormallyLucky.nativeBit(i,value,setter,()->ScopedSoulPlunderer.nativeBit(i,value,setter,()->ScopedAscensionPrickly.nativeBit(i,value,setter,()->ScopedAscensionVenom.nativeBit(i,value,setter,()->ScopedAscensionContact.nativeBit(i,value,setter,()->ScopedShapeForgotten.nativeBit(i,value,setter,()->baseNativeBit(i,value,setter,stock))))))))))))))));
    }
    private static void baseNativeBit(ManasSkillInstance i,boolean value,boolean setter,Runnable stock){
        var f=BORROWED.get(i);
        if(f==null){stock.run();return;}
        if(setter&&f==LEASE.get()&&!f.foreign&&f.armed==(value?1:2)){
            f.armed=0;
            if(value){
                if(i.isToggled()){f.foreign=true;f.owns=false;return;}
                f.owns=true;stock.run();
            }else if(f.owns&&i.isToggled()){
                stock.run();f.owns=false;
            }
            return;
        }
        // Another setter or a direct native deserialization owns the value now.
        f.foreign=true;f.owns=false;stock.run();
    }
    public static boolean saveBit(ManasSkillInstance i,String key,boolean value){
        return NightmareElementRelease.saveBit(i,key,priorSaveBit(i,key,value));
    }
    private static boolean priorSaveBit(ManasSkillInstance i,String key,boolean value){
        var f=BORROWED.get(i);
        return ScopedAxoDragonArmor.saveBit(i,key,ScopedFourthWall.saveBit(i,key,ScopedCriticalBlessing.saveBit(i,key,ScopedMysticSpark.saveBit(i,key,ScopedConcentrator.saveBit(i,key,ScopedCurrentUnbroken.saveBit(i,key,ScopedSpiritSorcerer.saveBit(i,key,ScopedPhotonBlade.saveBit(i,key,ScopedAscensionBloodAmplifier.saveBit(i,key,ScopedAbnormallyLucky.saveBit(i,key,ScopedSoulPlunderer.saveBit(i,key,ScopedAscensionPrickly.saveBit(i,key,ScopedAscensionVenom.saveBit(i,key,ScopedAscensionContact.saveBit(i,key,ScopedShapeForgotten.saveBit(i,key,"Toggled".equals(key)&&f!=null&&f.owns&&!f.foreign?false:value)))))))))))))));
    }
    public static boolean provider(ManasSkillInstance i,LivingEntity d,DamageSource s,Changeable<Float> box,BooleanSupplier stock){
        var f=LEASE.get();
        if(f==null||f.i!=i||f.foreign||!f.owns)return stock.getAsBoolean();
        if(f.entered||!original(f,d,s,box)||box.get()==null||box.get().floatValue()!=f.before)return true;
        f.entered=true;f.provider=true;
        try{return stock.getAsBoolean();}finally{f.provider=false;}
    }
    public static boolean scalar(ManasSkillInstance i,LivingEntity d,DamageSource s,Changeable<?> box,Object next){
        var f=LEASE.get();
        if(f==null||f.i!=i||f.foreign||!f.owns)return true;
        if(!f.provider||f.wrote||!(next instanceof Float value)||value.floatValue()!=f.expected
            ||!original(f,d,s,box)||f.box.get()==null||f.box.get().floatValue()!=f.before)return false;
        f.wrote=true;return true;
    }
    public static boolean eyeSound(ManasSkillInstance i,LivingEntity d,DamageSource s,Changeable<?> box){
        var f=LEASE.get();
        if(f==null||f.i!=i||f.foreign||!f.owns)return true;
        if(f.route!=Route.EYE||!f.provider||!f.wrote||f.sound||!original(f,d,s,box)
            ||!(box.get() instanceof Float now)||now.floatValue()!=f.expected)return false;
        f.sound=true;return true;
    }
}
