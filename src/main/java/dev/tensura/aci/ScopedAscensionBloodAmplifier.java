package dev.tensura.aci;

import dev.tensura.aci.mixin.ScopedNativePegasusContactFrame;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.manascore.skill.api.SkillEvents;
import io.github.manasmods.manascore.skill.api.Skills;
import io.github.manasmods.manascore.skill.impl.SkillStorage;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.damage.TensuraDamageTypes;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Zombie;

/** Already learned Ascension Blood Manipulation: only the still-live original native Piercing Blood split component. */
public final class ScopedAscensionBloodAmplifier {
    public static final String TYPE="com.simplygray.tensuraaddon.skill.BloodManipulationSkill";
    private static final ResourceLocation ID=ResourceLocation.parse("ascension:blood_manipulation");
    private static final ResourceLocation DOMINATION=ResourceLocation.parse("ascension:blood_domination");
    private static final String TICKS="ticks_toggled";
    private static final double MULTIPLIER=1.5D;
    public interface ProviderWoven {}
    private ScopedAscensionBloodAmplifier(){}

    private static final class Pin {
        static final boolean EXACT=verify();
        private static boolean verify(){
            try{return OfflinePackProjectileProfile.matches()&&VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()
                &&NightmareDiscovery.hasDigest("ascension","e60daf54c5728a900c65a49bb34723f7b20b4b3efb856a25bae44714cebb35b6")
                &&NightmareDiscovery.hasDigest("trnightmare","46b7164fdbbc01e3261d85f8fd967133ae0f9ac3aa4bb1e479c797ae85db0fd0");}
            catch(java.io.IOException|java.security.GeneralSecurityException|RuntimeException|LinkageError unavailable){return false;}
        }
    }
    private static boolean enabled(){
        return Settings.scopedAscensionBloodManipulation&&Settings.enabled&&Settings.verifiedDefaults
            &&Settings.scopedPiercingBlood&&!Settings.legacyNativeAdapters&&Pin.EXACT;
    }
    private static final class Config {
        static final java.lang.reflect.Field[] FIELDS=bind();
        static final java.lang.reflect.Method SPIRIT=spirit();
        private static java.lang.reflect.Method spirit(){
            if(!Pin.EXACT)return null;
            try{return Class.forName("com.simplygray.tensuraaddon.util.BloodSpirit",false,
                ScopedAscensionBloodAmplifier.class.getClassLoader()).getMethod("levelId",LivingEntity.class);}
            catch(ReflectiveOperationException|RuntimeException|LinkageError unavailable){return null;}
        }
        private static java.lang.reflect.Field[] bind(){
            if(!Pin.EXACT)return null;
            try{
                var k=Class.forName("com.simplygray.tensuraaddon.AddonSkillConfig",false,ScopedAscensionBloodAmplifier.class.getClassLoader());
                return new java.lang.reflect.Field[]{k.getField("BLOOD_MANIPULATION_ENABLED"),k.getField("BLOOD_MANIPULATION_BONUS"),
                    k.getField("BLOOD_MANIPULATION_BONUS_M")};
            }catch(ReflectiveOperationException|RuntimeException|LinkageError unavailable){return null;}
        }
    }
    private static boolean stockConfig(){
        try{
            var f=Config.FIELDS;
            return f!=null&&((net.neoforged.neoforge.common.ModConfigSpec.BooleanValue)f[0].get(null)).get()
                &&((net.neoforged.neoforge.common.ModConfigSpec.DoubleValue)f[1].get(null)).get()==MULTIPLIER
                &&((net.neoforged.neoforge.common.ModConfigSpec.DoubleValue)f[2].get(null)).get()==MULTIPLIER;
        }catch(ReflectiveOperationException|RuntimeException|LinkageError unavailable){return false;}
    }
    private static final class Hit {
        final Mob a,t;final DamageSource source;final SkillStorage book;final ManasSkillInstance i;
        boolean pre,proposed;
        Changeable<Float> box;
        Hit(Mob a,Mob t,DamageSource source,SkillStorage book,ManasSkillInstance i){
            this.a=a;this.t=t;this.source=source;this.book=book;this.i=i;
        }
    }
    private static final class Borrow {
        final Hit hit;final Changeable<Float> box;final float before,expected;
        final CompoundTag originalTag, scratch;
        volatile boolean bit,foreign;
        int armed;
        boolean expectOn,onBody,scratchRead,ticker,entered,provider,wrote;
        Borrow(Hit hit,Changeable<Float> box,float before){
            this.hit=hit;this.box=box;this.before=before;expected=(float)((double)before*MULTIPLIER);
            originalTag=hit.i.getTag();scratch=originalTag==null?new CompoundTag():originalTag.copy();
        }
    }
    private static final ThreadLocal<Hit> HIT=new ThreadLocal<>();
    private static final ThreadLocal<Borrow> LIVE=new ThreadLocal<>();
    private static final Map<ManasSkillInstance,Borrow> BITS=Collections.synchronizedMap(new IdentityHashMap<>());

    private static boolean realBloodSpirit(LivingEntity a){
        try{return Config.SPIRIT!=null&&Config.SPIRIT.invoke(null,a) instanceof Integer level&&level>=1;}
        catch(ReflectiveOperationException|RuntimeException|LinkageError unavailable){return false;}
    }
    private static boolean known(Hit h){
        var a=h.a;var i=h.i;var b=h.book;
        return realBloodSpirit(a)&&b!=null&&b.getOwner()==a&&b==SkillAPI.getSkillsFrom(a)
            &&i instanceof ScopedMeleeMitigation.BitWoven&&i.getSkill() instanceof ProviderWoven&&ID.equals(i.getSkillId())
            &&TYPE.equals(i.getSkill().getClass().getName())&&i.getModes()==1&&b.getSkill(ID).orElse(null)==i
            &&!i.shouldRemove()&&!i.isTemporarySkill()&&!i.isSubInstance()&&Double.isFinite(i.getMastery())&&i.getMastery()>=0
            &&!b.getSkill(DOMINATION).filter(ManasSkillInstance::isToggled).isPresent()
            &&i.canBeToggled(a)&&i.canInteractSkill(a)&&b.getSkill(ID).orElse(null)==i;
    }
    private static boolean original(Hit h){
        return HIT.get()==h&&enabled()&&stockConfig()&&ScopedPiercingBlood.exactAmplifiableBlood(h.a,h.t,h.source)
            &&known(h)&&ScopedNuclearProtection.clear(h.t);
    }
    private static boolean original(Borrow f,ManasSkillInstance i,LivingEntity a,LivingEntity t,DamageSource source,Changeable<?> box){
        var h=f.hit;
        return LIVE.get()==f&&BITS.get(i)==f&&h.i==i&&h.a==a&&h.t==t&&h.source==source&&h.box==box&&f.box==box
            &&f.bit&&!f.foreign&&i.isToggled()&&i.getTag()==f.originalTag&&original(h)&&i.isToggled()&&f.bit&&!f.foreign;
    }
    public static boolean component(Entity victim,DamageSource source,float amount,BooleanSupplier stock){
        if(!Settings.scopedAscensionBloodManipulation||HIT.get()!=null||!(victim instanceof Mob t)||t.getClass()!=Zombie.class
            ||source==null||!(source.getEntity() instanceof Mob a)||a.getClass()!=GoblinEntity.class||source.getDirectEntity()!=a
            ||!source.is(TensuraDamageTypes.BLOOD_RAY)||!(source instanceof TensuraDamageSource)
            ||!Float.isFinite(amount)||amount<=0F||amount>30F||t.getHealth()<=amount*1.5F
            ||!enabled()||!stockConfig()||!ScopedPiercingBlood.exactAmplifiableBlood(a,t,source)||!ScopedNuclearProtection.clear(t))
            return stock.getAsBoolean();
        var b=SkillAPI.getSkillsFrom(a);var i=b==null?null:b.getSkill(ID).orElse(null);
        if(i==null||i.isToggled())return stock.getAsBoolean(); // genuine already-native ON is not ours
        var h=new Hit(a,t,source,b,i);
        if(!known(h)||i.isToggled())return stock.getAsBoolean();
        HIT.set(h);
        try{return ScopedNativePegasusContactFrame.externalNonlethal(t,source,a,amount,()->original(h),stock);}
        finally{HIT.remove();}
    }
    public static <T>T pre(Skills receiver,LivingEntity t,DamageSource source,Changeable<Float> box,Supplier<T> stock){
        var h=HIT.get();
        if(h==null||h.pre||h.t!=t||h.source!=source||box==null||receiver!=SkillAPI.getSkillsFrom(t)||!original(h))return stock.get();
        h.pre=true;h.box=box;
        try{return stock.get();}finally{h.box=null;}
    }
    public static boolean learned(ManasSkillInstance i,LivingEntity a,LivingEntity t,DamageSource source,Changeable<Float> box,BooleanSupplier stock){
        var h=HIT.get();
        if(h==null||h.proposed||h.i!=i||h.a!=a||h.t!=t||h.source!=source||h.box!=box||box==null
            ||LIVE.get()!=null||i.isToggled()||!original(h))return stock.getAsBoolean();
        Float before=box.get();
        if(before==null||!Float.isFinite(before)||before<=0F||before>30F||t.getHealth()<=before*1.5F)return stock.getAsBoolean();
        h.proposed=true;
        boolean choice=false;
        try{var v=Changeable.of(i);choice=!SkillEvents.TOGGLE_SKILL.invoker().toggleSkill(v,a).isFalse()&&v.get()==i;}
        catch(RuntimeException|LinkageError unavailable){}
        if(!choice||i.isToggled()||BITS.containsKey(i)||!original(h)||box.get()==null||box.get().floatValue()!=before)
            return stock.getAsBoolean();
        var f=new Borrow(h,box,before);
        BITS.put(i,f);LIVE.set(f);
        try{
            try{
                bit(f,true);
                if(f.bit&&!f.foreign&&i.isToggled()){
                    f.expectOn=true;try{i.onToggleOn(a);}finally{f.expectOn=false;}
                }
            }catch(RuntimeException|LinkageError unavailable){close(f);return stock.getAsBoolean();}
            if(!f.ticker||!original(f,i,a,t,source,box))close(f);
            return stock.getAsBoolean();
        }finally{try{close(f);}finally{if(LIVE.get()==f)LIVE.remove();}}
    }
    private static void bit(Borrow f,boolean on){
        f.armed=on?1:2;try{f.hit.i.setToggled(on);}finally{f.armed=0;}
    }
    private static void close(Borrow f){
        var i=f.hit.i;
        if(BITS.get(i)!=f)return;
        try{
            if(f.bit&&!f.foreign&&i.isToggled()){
                boolean off=false;
                try{var x=Changeable.of(i);off=!SkillEvents.TOGGLE_SKILL.invoker().toggleSkill(x,f.hit.a).isFalse()&&x.get()==i;}
                catch(RuntimeException|LinkageError unavailable){}
                finally{if(f.bit&&!f.foreign&&i.isToggled()){
                    bit(f,false);
                    if(off&&!f.foreign&&!i.isToggled())i.onToggleOff(f.hit.a);
                }}
            }
        }finally{BITS.remove(i,f);}
    }
    public static void nativeBit(ManasSkillInstance i,boolean on,boolean setter,Runnable stock){
        var f=BITS.get(i);if(f==null){stock.run();return;}
        if(setter&&LIVE.get()==f&&!f.foreign&&f.armed==(on?1:2)){
            f.armed=0;
            if(on){
                if(i.isToggled()){f.foreign=true;f.bit=false;return;}
                f.bit=true;stock.run();
            }else if(f.bit&&i.isToggled()){stock.run();f.bit=false;}
            return;
        }
        f.foreign=true;f.bit=false;stock.run();
    }
    public static boolean saveBit(ManasSkillInstance i,String key,boolean value){
        var f=BITS.get(i);return "Toggled".equals(key)&&f!=null&&f.bit&&!f.foreign?false:value;
    }

    public static void onToggle(ManasSkillInstance i,LivingEntity a,Runnable stock){
        var f=LIVE.get();
        if(f==null||f.hit.i!=i||f.foreign||!f.bit){stock.run();return;}
        if(!f.expectOn||f.onBody||a!=f.hit.a||!i.isToggled()){
            // A separate authentic on() callback now owns behavior; do not reset its own tag or true bit.
            f.foreign=true;f.bit=false;stock.run();return;
        }
        f.expectOn=false;f.onBody=true;
        try{stock.run();}finally{f.onBody=false;}
    }
    public static CompoundTag tickerTag(ManasSkillInstance i,Supplier<CompoundTag> stock){
        var f=LIVE.get();
        if(f==null||!f.onBody||f.hit.i!=i||f.foreign||!f.bit)return stock.get();
        f.scratchRead=true;return f.scratch;
    }
    public static void tickerWrite(CompoundTag tag,String key,int value,Runnable stock){
        var f=LIVE.get();
        if(f==null||tag!=f.scratch){stock.run();return;}
        if(!f.onBody||!f.scratchRead||f.ticker||!TICKS.equals(key)||value!=0)return;
        stock.run();f.ticker=tag.contains(TICKS,net.minecraft.nbt.Tag.TAG_INT)&&tag.getInt(TICKS)==0;
    }
    public static boolean canRunTick(ManasSkillInstance i,LivingEntity a){
        var f=LIVE.get();
        return f==null||f.hit.i!=i||f.hit.a!=a||!f.bit||f.foreign;
    }
    public static boolean provider(ManasSkillInstance i,LivingEntity a,LivingEntity t,DamageSource source,
                                   Changeable<Float> box,BooleanSupplier stock){
        var f=LIVE.get();if(f==null||f.hit.i!=i||f.foreign||!f.bit)return stock.getAsBoolean();
        if(f.entered||!f.ticker||!original(f,i,a,t,source,box)||box.get()==null||box.get().floatValue()!=f.before)return true;
        f.entered=true;f.provider=true;
        try{return stock.getAsBoolean();}finally{f.provider=false;}
    }
    public static boolean scalar(ManasSkillInstance i,LivingEntity a,LivingEntity t,DamageSource source,Changeable<?> box,Object value){
        var f=LIVE.get();if(f==null||f.hit.i!=i||f.foreign||!f.bit)return true;
        if(!f.provider||f.wrote||!(value instanceof Float result)||result.floatValue()!=f.expected
            ||!original(f,i,a,t,source,box)||f.box.get()==null||f.box.get().floatValue()!=f.before)return false;
        f.wrote=true;return true;
    }
    public static boolean blocked(LivingEntity t,DamageSource source){
        var h=HIT.get();return h!=null&&h.t==t&&h.source==source;
    }
}
