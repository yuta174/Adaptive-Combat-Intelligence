package dev.tensura.aci;

import dev.tensura.aci.mixin.ScopedNativePegasusContactFrame;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.manascore.skill.api.SkillEvents;
import io.github.manasmods.manascore.skill.impl.SkillStorage;
import io.github.manasmods.tensura.damage.TensuraDamageHelper;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.warden.Warden;

/** One real native Toxic Skin retaliation against an original, poison-susceptible Warden. */
public final class ScopedAscensionVenom {
    public static final String TYPE="com.simplygray.tensuraaddon.skill.ToxicSkinSkill";
    private static final ResourceLocation ID=ResourceLocation.parse("ascension:toxic_skin");
    public interface ProviderWoven {}
    private ScopedAscensionVenom(){}

    private static final class Pin {
        static final boolean OK=exact();
        static boolean exact(){
            try{return OfflinePackProjectileProfile.matches()&&StockCastOwnership.pinnedPair()&&VerifiedLanes.pinnedCore()
                &&NightmareDiscovery.hasDigest("ascension","e60daf54c5728a900c65a49bb34723f7b20b4b3efb856a25bae44714cebb35b6")
                &&NightmareDiscovery.hasDigest("trnightmare","46b7164fdbbc01e3261d85f8fd967133ae0f9ac3aa4bb1e479c797ae85db0fd0");}
            catch(java.io.IOException|java.security.GeneralSecurityException|RuntimeException|LinkageError unavailable){return false;}
        }
    }
    private static boolean enabled(){
        return Settings.enabled&&Settings.verifiedDefaults&&!Settings.legacyNativeAdapters&&Settings.scopedAscensionToxicSkin&&Pin.OK;
    }
    private static final class Melee {
        final Mob warden,goblin;final ServerLevel world;final DamageSource source;
        boolean opened,window,attempt;
        float raw;
        Melee(Mob warden,Mob goblin,ServerLevel world,DamageSource source){
            this.warden=warden;this.goblin=goblin;this.world=world;this.source=source;
        }
    }
    private record Residue(Mob actor,Mob original,ServerLevel world,ManasSkillInstance skill){}
    private static final class Borrow {
        final Melee melee;final SkillStorage book;final ManasSkillInstance skill;final float raw;
        final int duration,amp;final Residue residue;
        int armed;
        volatile boolean bit,foreign;
        boolean entered,inProvider,tried,added,mastery;
        Borrow(Melee m,SkillStorage b,ManasSkillInstance i,float raw,int amp){
            melee=m;book=b;skill=i;this.raw=raw;duration=amp==0?100:200;this.amp=amp;
            residue=new Residue(m.goblin,m.warden,m.world,i);
        }
    }
    private static final ThreadLocal<Melee> MELEE=new ThreadLocal<>();
    private static final ThreadLocal<Borrow> LIVE=new ThreadLocal<>();
    private record Pulse(LivingEntity target,DamageSource source,ScopedNightmareHybridStatus.Mark mark){}
    private static final ThreadLocal<Pulse> DOT=new ThreadLocal<>();
    private static final Map<ManasSkillInstance,Borrow> BITS=Collections.synchronizedMap(new IdentityHashMap<>());
    private static boolean source(Mob attacker,DamageSource s){
        return s!=null&&s.is(DamageTypes.MOB_ATTACK)&&s.isDirect()&&s.getEntity()==attacker&&s.getDirectEntity()==attacker
            &&!s.is(DamageTypeTags.IS_PROJECTILE)&&!s.is(DamageTypeTags.BYPASSES_INVULNERABILITY)
            &&s instanceof TensuraDamageSource x&&x.tensura$getAbilityInstance()==null
            &&TensuraDamageHelper.isPhysicalAttack(s)&&!TensuraDamageHelper.isTensuraMagic(s)
            &&x.tensura$getSkillType()!=io.github.manasmods.tensura.ability.skill.Skill.SkillType.ULTIMATE;
    }
    private static boolean pair(Mob actor,Mob original,ServerLevel w){
        return actor.getClass()==GoblinEntity.class&&original.getClass()==Warden.class
            &&w.getServer().isSameThread()&&actor.level()==w&&original.level()==w
            &&w.getEntity(actor.getUUID())==actor&&w.getEntity(original.getUUID())==original
            &&actor.isAlive()&&original.isAlive()&&!actor.isRemoved()&&!original.isRemoved()
            &&!actor.isBaby()&&!actor.isNoAi()&&!original.isNoAi()&&!actor.isInvulnerable()&&!original.isInvulnerable()
            &&!actor.isPassenger()&&!actor.isVehicle()&&!original.isPassenger()&&!original.isVehicle()
            &&actor.getTarget()==original&&original.getTarget()==actor&&actor.canAttack(original)&&original.canAttack(actor)
            &&!Combat.friendly(actor,original)&&!Combat.operatorDisabled(actor)&&!StockCastOwnership.blocksAci(actor)
            &&!NativeOrigins.changing(actor)&&!NativeOrigins.changing(original)&&!SerpentLance.summoned(actor)&&!SerpentLance.summoned(original)
            &&Combat.eligibleBaseDelayedAttack(actor,original)&&Combat.ordinaryMovementMob(actor)
            &&NativeOwnership.confirmedUnowned(actor)&&NativeOwnership.confirmedUnowned(original)
            &&NativeOwnership.singleOwnerLane(actor,original,null)&&!original.getType().is(EntityTypeTags.IGNORES_POISON_AND_REGEN)
            &&w.getNearestPlayer(actor,48)==null&&w.getNearestPlayer(original,48)==null;
    }
    private static boolean melee(Melee m,float raw){
        var a=m.warden;var d=m.goblin;
        return enabled()&&source(a,m.source)&&pair(d,a,m.world)&&a.onGround()&&d.onGround()&&!a.isInLiquid()&&!d.isInLiquid()
            &&!d.isSleeping()&&!d.isUsingItem()&&!d.isShiftKeyDown()&&a.getMainHandItem().isEmpty()&&a.getOffhandItem().isEmpty()
            &&a.distanceToSqr(d)<=25D&&a.hasLineOfSight(d)&&finiteRaw(raw)&&d.getHealth()>raw
            &&a.getHealth()>1F&&ScopedNuclearProtection.clear(a);
    }
    private static boolean finiteRaw(float raw){return Float.isFinite(raw)&&raw>0F&&raw<=48F;}
    private static boolean learned(Mob a,SkillStorage book,ManasSkillInstance i){
        return book!=null&&book.getOwner()==a&&SkillAPI.getSkillsFrom(a)==book&&book.getHeldSkills().isEmpty()
            &&i instanceof ScopedMeleeMitigation.BitWoven&&i.getSkill() instanceof ProviderWoven
            &&TYPE.equals(i.getSkill().getClass().getName())&&ID.equals(i.getSkillId())&&i.getModes()==1
            &&book.getSkill(ID).orElse(null)==i&&!i.shouldRemove()&&!i.isTemporarySkill()&&!i.isSubInstance()
            &&Double.isFinite(i.getMastery())&&i.getMastery()>=0D&&i.canBeToggled(a)&&i.canInteractSkill(a)
            &&book.getSkill(ID).orElse(null)==i;
    }
    private static boolean configured(){
        try{
            var f=Config.FIELDS;
            return f!=null&&((net.neoforged.neoforge.common.ModConfigSpec.BooleanValue)f[0].get(null)).get()
                &&((net.neoforged.neoforge.common.ModConfigSpec.IntValue)f[1].get(null)).get()==5
                &&((net.neoforged.neoforge.common.ModConfigSpec.IntValue)f[2].get(null)).get()==10;
        }catch(ReflectiveOperationException|RuntimeException|LinkageError unavailable){return false;}
    }
    private static final class Config {
        static final java.lang.reflect.Field[] FIELDS=bind();
        private static java.lang.reflect.Field[] bind(){
            if(!Pin.OK)return null;
            try{
                var k=Class.forName("com.simplygray.tensuraaddon.AddonSkillConfig",false,ScopedAscensionVenom.class.getClassLoader());
                return new java.lang.reflect.Field[]{k.getField("TOXIC_SKIN_ENABLED"),
                    k.getField("TOXIC_SKIN_POISON_DURATION_SECONDS"),k.getField("TOXIC_SKIN_POISON_DURATION_SECONDS_M")};
            }catch(ReflectiveOperationException|RuntimeException|LinkageError unavailable){return null;}
        }
    }
    public static boolean melee(Mob a,Entity raw,DamageSource source,float amount,BooleanSupplier stock){
        if(!Settings.scopedAscensionToxicSkin||a.getClass()!=Warden.class||!(raw instanceof Mob d)||d.getClass()!=GoblinEntity.class
            ||!(a.level() instanceof ServerLevel w)||MELEE.get()!=null||!enabled())return stock.getAsBoolean();
        var m=new Melee(a,d,w,source);if(!melee(m,amount))return stock.getAsBoolean();
        MELEE.set(m);
        try{return stock.getAsBoolean();}finally{MELEE.remove();}
    }
    public static <T> T window(LivingEntity a,DamageSource s,float amount,Supplier<T> stock){
        var m=MELEE.get();
        if(m==null||m.opened||m.goblin!=a||m.source!=s||!melee(m,amount))return stock.get();
        m.raw=amount;m.window=true;m.opened=true;
        try{return stock.get();}finally{m.window=false;}
    }
    private static boolean original(Borrow f,LivingEntity a,DamageSource s,float raw){
        var m=f.melee;
        return LIVE.get()==f&&BITS.get(f.skill)==f&&f.bit&&!f.foreign&&f.skill.isToggled()&&MELEE.get()==m&&m.window
            &&m.goblin==a&&m.source==s&&m.raw==raw&&f.raw==raw&&melee(m,raw)&&learned(m.goblin,f.book,f.skill)
            &&f.skill.isToggled()&&f.bit&&!f.foreign&&configured();
    }
    public static boolean learned(ManasSkillInstance i,LivingEntity a,DamageSource s,float raw,BooleanSupplier stock){
        var m=MELEE.get();
        if(m==null||m.attempt||!m.window||m.goblin!=a||m.source!=s||m.raw!=raw||i==null||!ID.equals(i.getSkillId())
            ||LIVE.get()!=null||!melee(m,raw)||!configured()||m.warden.hasEffect(MobEffects.POISON))return stock.getAsBoolean();
        var book=SkillAPI.getSkillsFrom(a);
        if(i.isToggled()||!learned(m.goblin,book,i))return stock.getAsBoolean();
        m.attempt=true;
        boolean accept=false;
        try{var x=Changeable.of(i);accept=!SkillEvents.TOGGLE_SKILL.invoker().toggleSkill(x,a).isFalse()&&x.get()==i;}
        catch(RuntimeException|LinkageError unavailable){}
        if(!accept||i.isToggled()||!melee(m,raw)||!learned(m.goblin,book,i)||!configured()
            ||m.warden.hasEffect(MobEffects.POISON)||BITS.containsKey(i))return stock.getAsBoolean();
        var f=new Borrow(m,book,i,raw,i.isMastered(a)?1:0);
        BITS.put(i,f);LIVE.set(f);
        try{
            try{write(f,true);if(f.bit&&!f.foreign&&i.isToggled())i.onToggleOn(a);}
            catch(RuntimeException|LinkageError unavailable){close(f);return stock.getAsBoolean();}
            if(!original(f,a,s,raw))close(f);
            return stock.getAsBoolean();
        }finally{try{close(f);}finally{if(LIVE.get()==f)LIVE.remove();}}
    }
    private static void write(Borrow f,boolean on){
        f.armed=on?1:2;try{f.skill.setToggled(on);}finally{f.armed=0;}
    }
    private static void close(Borrow f){
        if(BITS.get(f.skill)!=f)return;
        try{
            if(f.bit&&!f.foreign&&f.skill.isToggled()){
                boolean off=false;
                try{var x=Changeable.of(f.skill);off=!SkillEvents.TOGGLE_SKILL.invoker().toggleSkill(x,f.melee.goblin).isFalse()&&x.get()==f.skill;}
                catch(RuntimeException|LinkageError unavailable){}
                finally{if(f.bit&&!f.foreign&&f.skill.isToggled()){
                    write(f,false);
                    if(off&&!f.foreign&&!f.skill.isToggled())f.skill.onToggleOff(f.melee.goblin);
                }}
            }
        }finally{BITS.remove(f.skill,f);}
    }
    public static void nativeBit(ManasSkillInstance i,boolean value,boolean setter,Runnable stock){
        var f=BITS.get(i);if(f==null){stock.run();return;}
        if(setter&&LIVE.get()==f&&!f.foreign&&f.armed==(value?1:2)){
            f.armed=0;
            if(value){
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
    public static boolean provider(ManasSkillInstance i,LivingEntity a,DamageSource s,float raw,BooleanSupplier stock){
        var f=LIVE.get();if(f==null||f.skill!=i||f.foreign||!f.bit)return stock.getAsBoolean();
        if(f.entered||!original(f,a,s,raw))return true;
        f.entered=true;f.inProvider=true;
        try{return stock.getAsBoolean();}finally{f.inProvider=false;}
    }
    public static boolean install(LivingEntity target,MobEffectInstance effect,ManasSkillInstance i,LivingEntity a,
                                  DamageSource s,float raw,BooleanSupplier stock){
        var f=LIVE.get();
        if(f==null||f.skill!=i||f.foreign||!f.bit)return stock.getAsBoolean();
        if(!f.inProvider||f.tried||target!=f.melee.warden||!original(f,a,s,raw)||effect==null
            ||!effect.is(MobEffects.POISON)||effect.getDuration()!=f.duration||effect.getAmplifier()!=f.amp
            ||effect.isAmbient()||!effect.isVisible()||!effect.showIcon()||target.hasEffect(MobEffects.POISON))return false;
        f.tried=true;
        f.added=ScopedNightmareHybridStatus.ascensionToxicPoison(f.residue,target,effect,f.duration,f.amp,
            ()->valid(f.residue)&&(!f.inProvider||original(f,a,s,raw)),stock)&&target.getEffect(MobEffects.POISON)==effect;
        return f.added;
    }
    public static boolean mastery(ManasSkillInstance i,LivingEntity a){
        var f=LIVE.get();if(f==null||f.skill!=i||f.foreign||!f.bit)return true;
        if(!f.inProvider||!f.added||f.mastery||!original(f,a,f.melee.source,f.raw))return false;
        f.mastery=true;return true;
    }
    private static boolean valid(Residue r){
        return enabled()&&configured()&&pair(r.actor,r.original,r.world)&&r.actor.distanceToSqr(r.original)<=64D
            &&learned(r.actor,SkillAPI.getSkillsFrom(r.actor),r.skill)&&ScopedNuclearProtection.clear(r.original);
    }
    public static boolean owns(Object owner){return owner instanceof Residue;}
    public static boolean blocked(LivingEntity target,DamageSource raw){
        var f=DOT.get();return f!=null&&raw!=null&&f.target==target&&f.source==raw;
    }
    public static boolean pulse(LivingEntity target,DamageSource raw,float amount,BooleanSupplier stock){
        var status=target.getEffect(MobEffects.POISON);
        var mark=ScopedNightmareHybridStatus.capture(target,status);
        if(!ScopedNightmareHybridStatus.isAscensionToxicPoison(mark))return stock.getAsBoolean();
        if(DOT.get()!=null||raw==null||raw!=target.damageSources().magic()||raw.getEntity()!=null||raw.getDirectEntity()!=null
            ||amount!=1F||target.getHealth()<=1F||!ScopedNightmareHybridStatus.mayTick(mark,target))return false;
        var frame=new Pulse(target,raw,mark);DOT.set(frame);
        try{return ScopedNativePegasusContactFrame.actorlessNonlethal(target,raw,amount,
            ()->DOT.get()==frame&&frame.mark==mark&&ScopedNightmareHybridStatus.mayTick(mark,target),stock);}
        finally{DOT.remove();}
    }
}
