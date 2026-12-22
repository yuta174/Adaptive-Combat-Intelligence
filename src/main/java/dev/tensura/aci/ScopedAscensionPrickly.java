package dev.tensura.aci;

import dev.tensura.aci.mixin.ScopedNativePegasusContactFrame;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.manascore.skill.api.SkillEvents;
import io.github.manasmods.manascore.skill.impl.SkillStorage;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.damage.TensuraDamageTypes;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.IntSupplier;
import java.util.function.Supplier;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Zombie;

/** Stock Prickly Hands over the original exact Ascension contact, including native authored Bleeding ticks. */
public final class ScopedAscensionPrickly {
    public static final String PRICKLY="com.simplygray.tensuraaddon.skill.PricklyHandsSkill";
    public static final String BLEED="com.simplygray.tensuraaddon.effect.BleedingEffect";
    private static final ResourceLocation ID=ResourceLocation.parse("ascension:prickly_hands");
    private static final ResourceLocation EFFECT=ResourceLocation.parse("ascension:bleeding");
    public interface ProviderWoven {}
    public interface BleedWoven {}
    public interface IframeWoven {}
    private ScopedAscensionPrickly(){}

    private static final class Pin {
        static final boolean EXACT=verify();
        private static boolean verify(){
            try{return OfflinePackProjectileProfile.matches()&&VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()
                &&NightmareDiscovery.hasDigest("ascension","e60daf54c5728a900c65a49bb34723f7b20b4b3efb856a25bae44714cebb35b6")
                &&NightmareDiscovery.hasDigest("trnightmare","46b7164fdbbc01e3261d85f8fd967133ae0f9ac3aa4bb1e479c797ae85db0fd0");}
            catch(java.io.IOException|java.security.GeneralSecurityException|RuntimeException|LinkageError unavailable){return false;}
        }
    }
    public static boolean enabled(){
        return Settings.enabled&&Settings.verifiedDefaults&&!Settings.legacyNativeAdapters&&Settings.scopedAscensionPricklyHands&&Pin.EXACT;
    }
    private static final class Config {
        static final java.lang.reflect.Field[] FIELDS=bind();
        private static java.lang.reflect.Field[] bind(){
            if(!Pin.EXACT)return null;
            try{
                var k=Class.forName("com.simplygray.tensuraaddon.AddonSkillConfig",false,ScopedAscensionPrickly.class.getClassLoader());
                return new java.lang.reflect.Field[]{k.getField("PRICKLY_HANDS_ENABLED"),k.getField("PRICKLY_HANDS_TIER"),
                    k.getField("PRICKLY_HANDS_TIER_M"),k.getField("PRICKLY_HANDS_DURATION_SECONDS"),
                    k.getField("PRICKLY_HANDS_DURATION_SECONDS_M")};
            }catch(ReflectiveOperationException|RuntimeException|LinkageError unavailable){return null;}
        }
        private static int num(int k)throws IllegalAccessException{
            return ((net.neoforged.neoforge.common.ModConfigSpec.IntValue)FIELDS[k].get(null)).get();
        }
    }
    private static boolean stockConfig(){
        try{return Config.FIELDS!=null&&((net.neoforged.neoforge.common.ModConfigSpec.BooleanValue)Config.FIELDS[0].get(null)).get()
            &&Config.num(1)==1&&Config.num(2)==2&&Config.num(3)==5&&Config.num(4)==10;}
        catch(ReflectiveOperationException|RuntimeException|LinkageError unavailable){return false;}
    }
    private static Holder<MobEffect> kind(){
        var actual=BuiltInRegistries.MOB_EFFECT.get(EFFECT);
        return actual instanceof BleedWoven&&BLEED.equals(actual.getClass().getName())?BuiltInRegistries.MOB_EFFECT.wrapAsHolder(actual):null;
    }
    private static final class Residue {
        final Mob a,t;final ServerLevel w;final ManasSkillInstance i;
        final Holder<MobEffect> kind;final int duration,amp;
        long lastPulse=Long.MIN_VALUE;
        Residue(Mob a,Mob t,ServerLevel w,ManasSkillInstance i,Holder<MobEffect> kind,boolean mastered){
            this.a=a;this.t=t;this.w=w;this.i=i;this.kind=kind;duration=mastered?200:100;amp=mastered?1:0;
        }
    }
    private static final class Borrow {
        final Residue residue;final SkillStorage book;final DamageSource source;final Changeable<Float> box;final float before;
        volatile boolean bit,foreign;
        int armed;
        boolean entered,provider,tried,installed,mastery;
        Borrow(Residue r,SkillStorage book,DamageSource source,Changeable<Float> box,float before){
            residue=r;this.book=book;this.source=source;this.box=box;this.before=before;
        }
    }
    private static final class Pulse {
        final Residue r;final ScopedNightmareHybridStatus.Mark mark;final MobEffectInstance effect;
        final int duration,amp;
        DamageSource raw;
        Runnable nativeReset;
        int beforeReset;
        boolean resetCommitted,tagged,allocated,hurt,read;
        Pulse(Residue r,ScopedNightmareHybridStatus.Mark mark,MobEffectInstance effect,int duration,int amp){
            this.r=r;this.mark=mark;this.effect=effect;this.duration=duration;this.amp=amp;
        }
    }
    private static final ThreadLocal<Borrow> LIVE=new ThreadLocal<>();
    private static final ThreadLocal<Pulse> DOT=new ThreadLocal<>();
    private static final Map<ManasSkillInstance,Borrow> BITS=Collections.synchronizedMap(new IdentityHashMap<>());

    private static boolean known(Mob a,SkillStorage book,ManasSkillInstance i){
        return book!=null&&book==SkillAPI.getSkillsFrom(a)&&book.getOwner()==a&&book.getHeldSkills().isEmpty()
            &&i instanceof ScopedMeleeMitigation.BitWoven&&i.getSkill() instanceof ProviderWoven&&ID.equals(i.getSkillId())
            &&PRICKLY.equals(i.getSkill().getClass().getName())&&i.getModes()==1&&book.getSkill(ID).orElse(null)==i
            &&!i.isTemporarySkill()&&!i.isSubInstance()&&!i.shouldRemove()&&Double.isFinite(i.getMastery())&&i.getMastery()>=0
            &&i.canBeToggled(a)&&i.canInteractSkill(a)&&book.getSkill(ID).orElse(null)==i;
    }
    private static boolean remains(Residue r){
        var a=r.a;var t=r.t;var w=r.w;
        return enabled()&&stockConfig()&&kind()!=null&&r.kind.equals(kind())&&w.getServer().isSameThread()
            &&w.getDifficulty()!=Difficulty.HARD&&a.level()==w&&t.level()==w&&w.getEntity(a.getUUID())==a
            &&w.getEntity(t.getUUID())==t&&a.isAlive()&&t.isAlive()&&!a.isRemoved()&&!t.isRemoved()
            &&a.getTarget()==t&&t.getTarget()==a&&a.canAttack(t)&&t.canAttack(a)&&a.distanceToSqr(t)<=64D
            &&!a.isNoAi()&&!t.isNoAi()&&!t.isInvulnerable()&&!Combat.friendly(a,t)&&!Combat.operatorDisabled(a)
            &&!StockCastOwnership.blocksAci(a)&&!NativeOrigins.changing(a)&&!NativeOrigins.changing(t)
            &&!SerpentLance.summoned(a)&&!SerpentLance.summoned(t)&&NativeOwnership.confirmedUnowned(a)&&NativeOwnership.confirmedUnowned(t)
            &&NativeOwnership.singleOwnerLane(a,t,null)&&w.getNearestPlayer(a,48)==null&&w.getNearestPlayer(t,48)==null
            &&known(a,SkillAPI.getSkillsFrom(a),r.i)&&ScopedNuclearProtection.clear(t);
    }
    private static boolean stage(Borrow f,LivingEntity a,LivingEntity t,DamageSource src,Changeable<?> box){
        var r=f.residue;
        return LIVE.get()==f&&BITS.get(r.i)==f&&f.bit&&!f.foreign&&r.i.isToggled()&&r.a==a&&r.t==t&&f.source==src&&f.box==box
            &&ScopedAscensionContact.originalTouch(a,t,src,box)&&known(r.a,f.book,r.i)&&remains(r)
            &&r.i.isToggled()&&f.bit&&!f.foreign;
    }
    public static boolean learned(ManasSkillInstance i,LivingEntity owner,LivingEntity recipient,DamageSource source,
                                  Changeable<Float> box,BooleanSupplier stock){
        if(!Settings.scopedAscensionPricklyHands||i==null||!ID.equals(i.getSkillId())||i.isToggled()||LIVE.get()!=null
            ||!(owner instanceof Mob a)||a.getClass()!=GoblinEntity.class||!(recipient instanceof Mob t)||t.getClass()!=Zombie.class
            ||!(a.level() instanceof ServerLevel w)||!(recipient instanceof IframeWoven)
            ||!enabled()||!ScopedAscensionContact.originalTouch(a,t,source,box)||!stockConfig())return stock.getAsBoolean();
        var k=kind();Float amount=box==null?null:box.get();
        var book=SkillAPI.getSkillsFrom(a);
        if(k==null||t.hasEffect(k)||amount==null||!Float.isFinite(amount)||amount<=0F||amount>16F
            ||!known(a,book,i)||i.isToggled())return stock.getAsBoolean();
        var r=new Residue(a,t,w,i,k,i.isMastered(a));
        if(!remains(r)||!ScopedAscensionContact.claimAscensionTouch(a,t,source,box))return stock.getAsBoolean();
        boolean accepted=false;
        try{var p=Changeable.of(i);accepted=!SkillEvents.TOGGLE_SKILL.invoker().toggleSkill(p,a).isFalse()&&p.get()==i;}
        catch(RuntimeException|LinkageError unavailable){}
        if(!accepted||BITS.containsKey(i)||i.isToggled()||t.hasEffect(k)||!known(a,book,i)||!remains(r)
            ||!ScopedAscensionContact.originalTouch(a,t,source,box)||box.get()==null||box.get().floatValue()!=amount
            ||i.isMastered(a)!=(r.amp==1))return stock.getAsBoolean();
        var f=new Borrow(r,book,source,box,amount);
        BITS.put(i,f);LIVE.set(f);
        try{
            try{write(f,true);if(f.bit&&!f.foreign&&i.isToggled())i.onToggleOn(a);}
            catch(RuntimeException|LinkageError unavailable){close(f);return stock.getAsBoolean();}
            if(!stage(f,a,t,source,box))close(f);
            return stock.getAsBoolean();
        }finally{try{close(f);}finally{if(LIVE.get()==f)LIVE.remove();}}
    }
    private static void write(Borrow f,boolean on){
        f.armed=on?1:2;try{f.residue.i.setToggled(on);}finally{f.armed=0;}
    }
    private static void close(Borrow f){
        var i=f.residue.i;
        if(BITS.get(i)!=f)return;
        try{
            if(f.bit&&!f.foreign&&i.isToggled()){
                boolean off=false;
                try{var x=Changeable.of(i);off=!SkillEvents.TOGGLE_SKILL.invoker().toggleSkill(x,f.residue.a).isFalse()&&x.get()==i;}
                catch(RuntimeException|LinkageError unavailable){}
                finally{if(f.bit&&!f.foreign&&i.isToggled()){
                    write(f,false);
                    if(off&&!f.foreign&&!i.isToggled())i.onToggleOff(f.residue.a);
                }}
            }
        }finally{BITS.remove(i,f);}
    }
    public static void nativeBit(ManasSkillInstance i,boolean on,boolean setter,Runnable stock){
        var f=BITS.get(i);
        if(f==null){stock.run();return;}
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
    public static boolean provider(ManasSkillInstance i,LivingEntity a,LivingEntity t,DamageSource source,
                                   Changeable<Float> box,BooleanSupplier stock){
        var f=LIVE.get();if(f==null||f.residue.i!=i||f.foreign||!f.bit)return stock.getAsBoolean();
        if(f.entered||!stage(f,a,t,source,box)||box.get()==null||box.get().floatValue()!=f.before)return true;
        f.entered=true;f.provider=true;
        try{return stock.getAsBoolean();}finally{f.provider=false;}
    }
    public static boolean install(LivingEntity target,MobEffectInstance effect,ManasSkillInstance i,LivingEntity a,
                                  LivingEntity t,DamageSource src,Changeable<?> box,BooleanSupplier stock){
        var f=LIVE.get();if(f==null||f.residue.i!=i||f.foreign||!f.bit)return stock.getAsBoolean();
        var r=f.residue;
        if(!f.provider||f.tried||target!=r.t||!stage(f,a,t,src,box)||effect==null
            ||!effect.is(r.kind)||effect.getDuration()!=r.duration||effect.getAmplifier()!=r.amp||effect.isAmbient()
            ||!effect.isVisible()||!effect.showIcon()||r.t.hasEffect(r.kind)||i.isMastered(a)!=(r.amp==1))return false;
        f.tried=true;
        f.installed=ScopedNightmareHybridStatus.ascensionPricklyBleed(r,target,effect,r.duration,r.amp,
            ()->remains(r)&&(!f.provider||stage(f,a,t,src,box)),stock)&&target.getEffect(r.kind)==effect;
        return f.installed;
    }
    public static boolean mastery(ManasSkillInstance i,LivingEntity a){
        var f=LIVE.get();if(f==null||f.residue.i!=i||f.foreign||!f.bit)return true;
        if(!f.provider||!f.installed||f.mastery||!stage(f,a,f.residue.t,f.source,f.box))return false;
        f.mastery=true;return true;
    }
    public static boolean owns(Object owner){return owner instanceof Residue;}
    private static boolean live(Pulse f,LivingEntity t){
        return f!=null&&DOT.get()==f&&t==f.r.t&&t.getEffect(f.r.kind)==f.effect&&f.duration==f.effect.getDuration()
            &&f.duration>0&&f.duration%20==0&&f.amp==f.r.amp&&f.amp==f.effect.getAmplifier()
            &&ScopedNightmareHybridStatus.mayTick(f.mark,t);
    }
    public static boolean tick(LivingEntity t,int amp,BooleanSupplier stock){
        var k=kind();var e=k==null?null:t.getEffect(k);var mark=ScopedNightmareHybridStatus.capture(t,e);
        if(!(ScopedNightmareHybridStatus.ascensionPricklyOwner(mark) instanceof Residue r))return stock.getAsBoolean();
        if(DOT.get()!=null||r.t!=t||r.lastPulse==r.w.getGameTime()||amp!=r.amp||e==null
            ||e.getDuration()<=0||e.getDuration()%20!=0||!ScopedNightmareHybridStatus.mayTick(mark,t))return true;
        var f=new Pulse(r,mark,e,e.getDuration(),amp);
        DOT.set(f);r.lastPulse=r.w.getGameTime();
        try{return stock.getAsBoolean();}finally{DOT.remove();}
    }
    private static boolean actorless(DamageSource s){
        return s!=null&&s.is(TensuraDamageTypes.BLOOD_DRAIN)&&s.getDirectEntity()==null&&s.getEntity()==null
            &&s instanceof TensuraDamageSource x&&x.tensura$getAbilityInstance()==null;
    }
    private static boolean blood(DamageSource s){
        if(!actorless(s))return false;
        var element=((TensuraDamageSource)s).tensura$getElement();
        return element!=null&&"BLOOD".equals(element.name());
    }
    public static DamageSource allocate(LivingEntity t,ResourceLocation kind,Supplier<DamageSource> stock){
        var f=DOT.get();if(f==null||f.r.t!=t)return stock.get();
        if(!live(f,t)||f.allocated||!TensuraDamageTypes.BLOOD_DRAIN.location().equals(kind))return null;
        var s=stock.get();if(!actorless(s))return null;
        f.allocated=true;f.raw=s;return s;
    }
    public static DamageSource tag(LivingEntity t,DamageSource s,Supplier<DamageSource> stock){
        var f=DOT.get();if(f==null||f.r.t!=t)return stock.get();
        if(!live(f,t)||f.tagged||!f.allocated||s==null||s!=f.raw||!actorless(s))return s;
        var actual=stock.get();f.tagged=actual==s&&blood(s);return actual;
    }
    public static void escrowReset(LivingEntity t,int value,Runnable stock){
        var f=DOT.get();if(f==null||f.r.t!=t){stock.run();return;}
        if(!live(f,t)||!f.tagged||f.nativeReset!=null||value!=0||!blood(f.raw))return;
        f.beforeReset=t.invulnerableTime;f.nativeReset=stock;
    }
    public static boolean hurt(LivingEntity t,DamageSource s,float amount,BooleanSupplier stock){
        var f=DOT.get();if(f==null||f.r.t!=t)return stock.getAsBoolean();
        if(!live(f,t)||f.hurt||!f.tagged||f.raw!=s||!blood(s)||f.nativeReset==null||amount!=.5F*(f.amp+1F))return false;
        f.hurt=true;
        return ScopedNativePegasusContactFrame.actorless(t,s,amount,()->live(f,t)&&blood(s),stock);
    }
    public static int iframeRead(LivingEntity t,DamageSource raw,IntSupplier nativeRead){
        var f=DOT.get();if(f==null||!f.hurt||f.raw!=raw||f.r.t!=t)return nativeRead.getAsInt();
        var damage=ScopedNativePegasusContactFrame.IMPACT.get();
        int actual=t.invulnerableTime;
        if(damage==null||!damage.exact(t,raw)||!damage.entered||damage.container==null)return nativeRead.getAsInt();
        if(f.read||f.nativeReset==null||actual!=f.beforeReset||!blood(raw)||!live(f,t))throw damage.declined;
        f.read=true;
        // This is the captured stock PUTFIELD; only its actual native pre-iFrame predicate is delayed until incoming accepts.
        f.nativeReset.run();f.resetCommitted=true;
        return nativeRead.getAsInt();
    }
    public static boolean mayCommit(LivingEntity t,DamageSource raw){
        var f=DOT.get();
        return f==null||!f.hurt||f.r.t!=t||f.raw!=raw||f.resetCommitted&&f.read&&blood(raw)&&live(f,t);
    }
    public static boolean blocked(LivingEntity t,DamageSource raw){
        var f=DOT.get();return f!=null&&f.hurt&&f.r.t==t&&f.raw==raw;
    }
}
