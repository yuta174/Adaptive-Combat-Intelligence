package dev.tensura.aci;

import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.manascore.skill.api.SkillEvents;
import io.github.manasmods.manascore.skill.api.Skills;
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
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Zombie;

/** Real Ascension physical contact, including stock Sharpened Claws only on a useful bare melee hit. */
public final class ScopedAscensionContact {
    public static final String CLAWS="com.simplygray.tensuraaddon.skill.SharpenedClawsSkill";
    private static final ResourceLocation ID=ResourceLocation.parse("ascension:sharpened_claws");
    public interface ProviderWoven {}
    private ScopedAscensionContact(){}

    private static final class Pin {
        static final boolean EXACT=check();
        private static boolean check(){
            try{return VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()&&OfflinePackProjectileProfile.matches()
                &&NightmareDiscovery.hasDigest("ascension","e60daf54c5728a900c65a49bb34723f7b20b4b3efb856a25bae44714cebb35b6");}
            catch(java.io.IOException|java.security.GeneralSecurityException|RuntimeException|LinkageError unavailable){return false;}
        }
    }
    private static boolean enabled(){
        return Settings.scopedSharpenedClaws&&Settings.enabled&&Settings.verifiedDefaults&&!Settings.legacyNativeAdapters&&Pin.EXACT;
    }
    private static final class Contact {
        final Mob attacker,target;final ServerLevel world;final DamageSource raw;
        Changeable<Float> box;boolean post,proposed;
        Contact(Mob attacker,Mob target,ServerLevel world,DamageSource raw){
            this.attacker=attacker;this.target=target;this.world=world;this.raw=raw;
        }
    }
    private static final class Lease {
        final Contact contact; final SkillStorage book; final ManasSkillInstance skill;final Changeable<Float> box;
        final float before,expected;
        int armed;boolean provider,entered,wrote,mastery;
        volatile boolean held,foreign;
        Lease(Contact contact,SkillStorage book,ManasSkillInstance skill,Changeable<Float> box,float before,float expected){
            this.contact=contact;this.book=book;this.skill=skill;this.box=box;this.before=before;this.expected=expected;
        }
    }
    private static final ThreadLocal<Contact> CONTACT=new ThreadLocal<>();
    private static final ThreadLocal<Lease> ACTIVE=new ThreadLocal<>();
    private static final Map<ManasSkillInstance,Lease> BITS=Collections.synchronizedMap(new IdentityHashMap<>());

    private static boolean exactSource(Mob a,DamageSource raw){
        return raw!=null&&raw.is(DamageTypes.MOB_ATTACK)&&raw.isDirect()&&raw.getEntity()==a&&raw.getDirectEntity()==a
            &&!raw.is(DamageTypeTags.IS_PROJECTILE)&&!raw.is(DamageTypeTags.BYPASSES_INVULNERABILITY)
            &&raw instanceof TensuraDamageSource x&&x.tensura$getAbilityInstance()==null
            &&TensuraDamageHelper.isPhysicalAttack(raw)&&!TensuraDamageHelper.isTensuraMagic(raw)
            &&x.tensura$getSkillType()!=io.github.manasmods.tensura.ability.skill.Skill.SkillType.ULTIMATE;
    }
    private static boolean pair(Mob a,Mob d,ServerLevel w){
        if(a.getClass()!=GoblinEntity.class||d.getClass()!=Zombie.class||!w.getServer().isSameThread()
            ||a.level()!=w||d.level()!=w||w.getEntity(a.getUUID())!=a||w.getEntity(d.getUUID())!=d
            ||w.getDifficulty()==Difficulty.HARD||a.getTarget()!=d||d.getTarget()!=a
            ||!a.isAlive()||!d.isAlive()||a.isRemoved()||d.isRemoved()||a.isBaby()||d.isBaby()
            ||a.isNoAi()||d.isNoAi()||a.isInvulnerable()||d.isInvulnerable()
            ||!a.onGround()||!d.onGround()||a.isInLiquid()||d.isInLiquid()
            ||a.isUsingItem()||d.isUsingItem()||a.isSleeping()||d.isSleeping()||a.isShiftKeyDown()||d.isShiftKeyDown()
            ||a.isPassenger()||a.isVehicle()||d.isPassenger()||d.isVehicle()
            ||!a.getMainHandItem().isEmpty()||!a.getOffhandItem().isEmpty()||a.distanceToSqr(d)>16D
            ||!a.hasLineOfSight(d)||!a.canAttack(d)||!d.canAttack(a)||Combat.friendly(a,d)||Combat.operatorDisabled(a)
            ||!Combat.eligibleBaseDelayedAttack(a,d)||!Combat.ordinaryMovementMob(a)||StockCastOwnership.blocksAci(a)
            ||NativeOrigins.changing(a)||NativeOrigins.changing(d)||SerpentLance.summoned(a)||SerpentLance.summoned(d)
            ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(d)
            ||!NativeOwnership.singleOwnerLane(a,d,null))return false;
        return w.getNearestPlayer(a,48)==null&&w.getNearestPlayer(d,48)==null;
    }
    private static float nativeQuote(Mob actor,ManasSkillInstance i){
        try{return Config.quoted(actor,i);}
        catch(RuntimeException|LinkageError unavailable){return Float.NaN;}
    }
    private static final class Config {
        static final java.lang.reflect.Field[] FIELDS=bind();
        private static java.lang.reflect.Field[] bind(){
            if(!Pin.EXACT)return null;
            try{
                var k=Class.forName("com.simplygray.tensuraaddon.AddonSkillConfig",false,ScopedAscensionContact.class.getClassLoader());
                return new java.lang.reflect.Field[]{k.getField("SHARPENED_CLAWS_ENABLED"),k.getField("SHARPENED_CLAWS_DAMAGE"),k.getField("SHARPENED_CLAWS_DAMAGE_MASTERED")};
            }catch(ReflectiveOperationException|RuntimeException|LinkageError unavailable){return null;}
        }
        static float quoted(Mob actor,ManasSkillInstance i){
            try{
                if(FIELDS==null||!((net.neoforged.neoforge.common.ModConfigSpec.BooleanValue)FIELDS[0].get(null)).get())return Float.NaN;
                double ordinary=((net.neoforged.neoforge.common.ModConfigSpec.DoubleValue)FIELDS[1].get(null)).get();
                double mastered=((net.neoforged.neoforge.common.ModConfigSpec.DoubleValue)FIELDS[2].get(null)).get();
                return ordinary==10D&&mastered==15D?(i.isMastered(actor)?15F:10F):Float.NaN;
            }catch(ReflectiveOperationException|RuntimeException|LinkageError unavailable){return Float.NaN;}
        }
    }
    private static boolean ready(Contact c,SkillStorage book,ManasSkillInstance i,boolean on){
        return enabled()&&CONTACT.get()==c&&c.box!=null&&pair(c.attacker,c.target,c.world)&&exactSource(c.attacker,c.raw)
            &&book!=null&&book.getOwner()==c.attacker&&book==SkillAPI.getSkillsFrom(c.attacker)&&book.getHeldSkills().isEmpty()
            &&i instanceof ScopedMeleeMitigation.BitWoven&&i.getSkill() instanceof ProviderWoven
            &&CLAWS.equals(i.getSkill().getClass().getName())&&ID.equals(i.getSkillId())&&i.getModes()==1
            &&book.getSkill(ID).orElse(null)==i&&!i.isTemporarySkill()&&!i.isSubInstance()&&!i.shouldRemove()
            &&Double.isFinite(i.getMastery())&&i.getMastery()>=0D&&i.isToggled()==on
            &&i.canBeToggled(c.attacker)&&i.canInteractSkill(c.attacker)&&i.isToggled()==on
            &&SkillAPI.getSkillsFrom(c.attacker)==book&&book.getSkill(ID).orElse(null)==i;
    }
    private static boolean original(Lease f,LivingEntity a,LivingEntity d,DamageSource raw,Changeable<?> box){
        return ACTIVE.get()==f&&BITS.get(f.skill)==f&&f.held&&!f.foreign&&a==f.contact.attacker&&d==f.contact.target
            &&raw==f.contact.raw&&box==f.box&&box==f.contact.box&&ready(f.contact,f.book,f.skill,true)&&f.held&&!f.foreign;
    }

    public static boolean contact(Mob a,Entity victim,DamageSource raw,float amount,BooleanSupplier stock){
        if(a.getClass()!=GoblinEntity.class||!(victim instanceof Mob d)||d.getClass()!=Zombie.class
            ||!(a.level() instanceof ServerLevel w)||!Float.isFinite(amount)||amount<=0F||CONTACT.get()!=null
            ||!(enabled()||ScopedAscensionPrickly.enabled()||ScopedCookTouch.enabled())||!exactSource(a,raw)||!pair(a,d,w))return stock.getAsBoolean();
        var c=new Contact(a,d,w,raw);
        CONTACT.set(c);
        try{return ScopedCookTouch.envelope(a,d,w,raw,stock);}finally{CONTACT.remove();}
    }
    public static <T> T post(Skills receiver,LivingEntity d,DamageSource raw,Changeable<Float> box,Supplier<T> stock){
        var c=CONTACT.get();
        if(c==null||c.post||c.target!=d||c.raw!=raw||box==null||receiver==null||receiver!=SkillAPI.getSkillsFrom(d)
            ||!exactSource(c.attacker,raw))return stock.get();
        c.post=true;c.box=box;
        try{return stock.get();}finally{c.box=null;}
    }
    static boolean originalTouch(LivingEntity a,LivingEntity t,DamageSource s,Changeable<?> box){
        var c=CONTACT.get();
        return c!=null&&c.attacker==a&&c.target==t&&c.raw==s&&box!=null&&c.box==box
            &&exactSource(c.attacker,s)&&pair(c.attacker,c.target,c.world);
    }
    static boolean claimAscensionTouch(LivingEntity a,LivingEntity t,DamageSource s,Changeable<?> box){
        var c=CONTACT.get();
        if(c==null||c.proposed||!originalTouch(a,t,s,box))return false;
        c.proposed=true;return true;
    }
    public static boolean learned(ManasSkillInstance i,LivingEntity a,LivingEntity d,DamageSource raw,Changeable<Float> box,BooleanSupplier stock){
        return ScopedCookTouch.learnedTouch(i,a,d,raw,box,()->ScopedAscensionPrickly.learned(i,a,d,raw,box,()->baseLearned(i,a,d,raw,box,stock)));
    }
    private static boolean baseLearned(ManasSkillInstance i,LivingEntity a,LivingEntity d,DamageSource raw,Changeable<Float> box,BooleanSupplier stock){
        var c=CONTACT.get();
        if(c==null||c.proposed||c.attacker!=a||c.target!=d||c.raw!=raw||c.box!=box
            ||box==null||i==null||!ID.equals(i.getSkillId())||ACTIVE.get()!=null)return stock.getAsBoolean();
        var book=SkillAPI.getSkillsFrom(a);
        Float initial=box.get();
        if(initial==null||!Float.isFinite(initial)||initial<=0F||!ready(c,book,i,false))return stock.getAsBoolean();
        float quote=nativeQuote(c.attacker,i);
        if(!Float.isFinite(quote)||initial>=quote)return stock.getAsBoolean();
        c.proposed=true;
        var choice=Changeable.of(i);
        boolean granted;
        try{granted=!SkillEvents.TOGGLE_SKILL.invoker().toggleSkill(choice,a).isFalse()&&choice.get()==i;}
        catch(RuntimeException|LinkageError unavailable){granted=false;}
        if(!granted||!ready(c,book,i,false)||box.get()==null||box.get().floatValue()!=initial
            ||nativeQuote(c.attacker,i)!=quote||BITS.containsKey(i))return stock.getAsBoolean();
        var f=new Lease(c,book,i,box,initial,quote);
        BITS.put(i,f);ACTIVE.set(f);
        try{
            write(f,true);
            if(f.held&&!f.foreign&&i.isToggled())i.onToggleOn(a);
            if(!original(f,a,d,raw,box)||box.get()==null||box.get().floatValue()!=f.before)close(f);
            return stock.getAsBoolean();
        }finally{
            try{close(f);}finally{if(ACTIVE.get()==f)ACTIVE.remove();}
        }
    }
    private static void write(Lease f,boolean value){
        f.armed=value?1:2;
        try{f.skill.setToggled(value);}finally{f.armed=0;}
    }
    private static void close(Lease f){
        if(BITS.get(f.skill)!=f)return;
        try{
            if(f.held&&!f.foreign&&f.skill.isToggled()){
                boolean off=false;
                try{
                    var choice=Changeable.of(f.skill);
                    off=!SkillEvents.TOGGLE_SKILL.invoker().toggleSkill(choice,f.contact.attacker).isFalse()&&choice.get()==f.skill;
                }catch(RuntimeException|LinkageError unavailable){}
                finally{
                    if(f.held&&!f.foreign&&f.skill.isToggled()){
                        write(f,false);
                        if(off&&!f.foreign&&!f.skill.isToggled())f.skill.onToggleOff(f.contact.attacker);
                    }
                }
            }
        }finally{BITS.remove(f.skill,f);}
    }
    // Compose at existing ScopedMeleeMitigation native setter/serializer; no second vanilla bit mixin.
    public static void nativeBit(ManasSkillInstance i,boolean value,boolean setter,Runnable stock){
        var f=BITS.get(i);
        if(f==null){stock.run();return;}
        if(setter&&f==ACTIVE.get()&&!f.foreign&&f.armed==(value?1:2)){
            f.armed=0;
            if(value){
                if(i.isToggled()){f.foreign=true;f.held=false;return;}
                f.held=true;stock.run();
            }else if(f.held&&i.isToggled()){
                stock.run();f.held=false;
            }
            return;
        }
        f.foreign=true;f.held=false;stock.run(); // foreign write or deserialize: do not restore stale state
    }
    public static boolean saveBit(ManasSkillInstance i,String key,boolean value){
        var f=BITS.get(i);
        return "Toggled".equals(key)&&f!=null&&f.held&&!f.foreign?false:value;
    }

    public static boolean provider(ManasSkillInstance i,LivingEntity a,LivingEntity d,DamageSource raw,Changeable<Float> box,BooleanSupplier stock){
        var f=ACTIVE.get();
        if(f==null||f.skill!=i||f.foreign||!f.held)return stock.getAsBoolean();
        if(f.entered||!original(f,a,d,raw,box)||box.get()==null||box.get().floatValue()!=f.before)return true;
        f.entered=true;f.provider=true;
        try{return stock.getAsBoolean();}finally{f.provider=false;}
    }
    public static boolean scalar(ManasSkillInstance i,LivingEntity a,LivingEntity d,DamageSource raw,Changeable<?> box,Object result){
        var f=ACTIVE.get();
        if(f==null||f.skill!=i||f.foreign||!f.held)return true;
        if(!f.provider||f.wrote||!(result instanceof Float value)||value.floatValue()!=f.expected
            ||!original(f,a,d,raw,box)||f.box.get()==null||f.box.get().floatValue()!=f.before
            ||nativeQuote(f.contact.attacker,i)!=f.expected)return false;
        f.wrote=true;return true;
    }
    public static boolean mastery(ManasSkillInstance i,LivingEntity a){
        var f=ACTIVE.get();
        if(f==null||f.skill!=i||f.foreign||!f.held)return true;
        if(!f.provider||!f.wrote||f.mastery||f.box.get()==null||f.box.get().floatValue()!=f.expected
            ||!original(f,a,f.contact.target,f.contact.raw,f.box))return false;
        f.mastery=true;return true;
    }
}
