package dev.tensura.aci;

import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.manascore.skill.impl.SkillStorage;
import io.github.manasmods.tensura.ability.TensuraSkill;
import io.github.manasmods.tensura.ability.skill.Skill;
import io.github.manasmods.tensura.damage.TensuraDamageHelper;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.storage.ep.IExistence;
import java.util.*;
import java.util.function.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.monster.Ravager;
import net.minecraft.world.entity.monster.warden.Warden;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

/** Shape Forgotten secondary mitigation only; the stock armor writer/pools are never replayed or replaced. */
public final class ScopedShapeForgotten {
    public interface Woven {}
    public static final String IMPL="com.github.propheticeclipse.tensurastarlight.ability.skill.unique.ShapeForgottenSkill";
    private static final String EFFECT="com.github.propheticeclipse.tensurastarlight.effect.buff.ShapeForgottenArmorEffect";
    private static final String PIN="7dd4342d931daeec3befcc0cdfdf354bdc4b7b73171b124d7b0196d8e055fdee";
    private static final ResourceLocation ID=ResourceLocation.parse("trstarlight:shape_forgotten");
    private static final ResourceLocation ARMOR_ID=ResourceLocation.parse("trstarlight:shape_forgotten_armor");
    private static final ResourceKey<MobEffect> ARMOR_KEY=ResourceKey.create(Registries.MOB_EFFECT,ARMOR_ID);
    private static final Map<Warden,Receipt> ARMOR=new WeakHashMap<>();
    private static final Map<ManasSkillInstance,Frame> BORROWED=Collections.synchronizedMap(new IdentityHashMap<>());
    private static final ThreadLocal<Contact> CONTACT=new ThreadLocal<>();
    private static final ThreadLocal<Frame> RUN=new ThreadLocal<>();
    private static final ThreadLocal<Frame> NESTED=new ThreadLocal<>();
    private static final class Pin {
        static final boolean OK=VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()
            &&OfflinePackProjectileProfile.matchesManifest("/aci/profiles/skeleton-250.sha256",68)&&starlight();
        static boolean starlight(){
            try{return NightmareDiscovery.hasDigest("trstarlight",PIN);}
            catch(java.io.IOException|java.security.GeneralSecurityException|RuntimeException|LinkageError absent){return false;}
        }
    }
    private static final class Contact {
        final Ravager a;final Warden d;final DamageSource s;final ServerLevel w;
        Changeable<Float> box;
        boolean visited;
        Contact(Ravager a,Warden d,DamageSource s,ServerLevel w){this.a=a;this.d=d;this.s=s;this.w=w;}
    }
    private record Receipt(MobEffectInstance e,AttributeModifier mod,int duration,int amp,long at) {}
    private static final class Frame {
        final Contact c;final ManasSkillInstance i;final SkillStorage b;final IExistence ep;
        final float raw;final double magic,aura;final MobEffectInstance old;
        final int oldD,oldAmp,amp,duration;
        final Receipt prior;
        Receipt after;
        int armed;
        volatile boolean owned,foreign;
        boolean entered,proposing,paySeen,paid,armorSeen,borrowedRead,wrote;
        Frame(Contact c,ManasSkillInstance i,SkillStorage b,IExistence ep,float raw,MobEffectInstance old){
            this.c=c;this.i=i;this.b=b;this.ep=ep;this.raw=raw;this.old=old;
            oldD=old==null?0:old.getDuration();oldAmp=old==null?-1:old.getAmplifier();
            duration=old==null?100:oldD+50;amp=Math.max(0,Math.min(9,(duration-100)/300));
            prior=ARMOR.get(c.d);magic=ep.getMagicule();aura=ep.getAura();
        }
        boolean shape(){return CONTACT.get()==c&&RUN.get()==this&&c.box!=null&&pair(c.a,c.d,c.w)&&source(c.a,c.s)
            &&learned(c.d,i,b)&&Float.isFinite(c.d.getHealth())&&c.d.getHealth()>raw
            &&c.box.get()!=null&&raw==c.box.get()&&TensuraStorages.getExistenceFrom(c.d)==ep&&ep.getAura()==aura;}
        boolean own(){return BORROWED.get(i)==this&&owned&&!foreign&&i.isToggled()&&SkillAPI.getSkillsFrom(c.d)==b
            &&b.getSkill(ID).orElse(null)==i;}
    }
    private static boolean enabled(){return Settings.enabled&&Settings.verifiedDefaults&&!Settings.legacyNativeAdapters
        &&Settings.scopedShapeForgotten&&Pin.OK;}
    private static boolean source(Ravager a,DamageSource s){
        return s!=null&&s.is(DamageTypes.MOB_ATTACK)&&s.isDirect()&&s.getEntity()==a&&s.getDirectEntity()==a
            &&!s.is(DamageTypeTags.IS_PROJECTILE)&&!s.is(DamageTypeTags.BYPASSES_INVULNERABILITY)
            &&s instanceof TensuraDamageSource t&&t.tensura$getAbilityInstance()==null
            &&TensuraDamageHelper.isPhysicalAttack(s)&&!TensuraDamageHelper.isTensuraMagic(s)
            &&t.tensura$getSkillType()!=Skill.SkillType.ULTIMATE;
    }
    private static boolean pair(Ravager a,Warden d,ServerLevel w){
        return a.getClass()==Ravager.class&&d.getClass()==Warden.class&&a.level()==w&&d.level()==w&&w.getServer().isSameThread()
            &&w.getEntity(a.getUUID())==a&&w.getEntity(d.getUUID())==d&&a.isAlive()&&d.isAlive()&&!a.isRemoved()&&!d.isRemoved()
            &&a.getTarget()==d&&d.getTarget()==a&&a.canAttack(d)&&d.canAttack(a)&&!Combat.friendly(d,a)
            &&!a.isInvulnerable()&&!d.isInvulnerable()&&!a.isNoAi()&&!d.isNoAi()&&!a.isPassenger()&&!d.isPassenger()
            &&!a.isVehicle()&&!d.isVehicle()&&a.onGround()&&d.onGround()&&!a.isInLiquid()&&!d.isInLiquid()
            &&!a.isUsingItem()&&!d.isUsingItem()&&!d.hasInfiniteMaterials()&&!d.isShiftKeyDown()
            &&a.getMainHandItem().isEmpty()&&a.getOffhandItem().isEmpty()&&a.distanceToSqr(d)<=36D&&a.hasLineOfSight(d)
            &&d.hasLineOfSight(a)&&Combat.eligibleBaseDelayedAttack(d,a)&&Combat.ordinaryMovementMob(d)
            &&!StockCastOwnership.blocksAci(d)&&!NativeOrigins.changing(a)&&!NativeOrigins.changing(d)
            &&!SerpentLance.summoned(d)&&!SerpentLance.summoned(a)&&NativeOwnership.confirmedUnowned(d)
            &&NativeOwnership.confirmedUnowned(a)&&NativeOwnership.singleOwnerLane(d,a,null)
            &&w.getNearestPlayer(d,48)==null&&w.getNearestPlayer(a,48)==null;
    }
    private static boolean learned(Warden d,ManasSkillInstance i,SkillStorage b){
        if(b==null||i==null||b.getOwner()!=d||SkillAPI.getSkillsFrom(d)!=b||b.getSkill(ID).orElse(null)!=i
            ||!ID.equals(i.getSkillId())||i.getModes()!=2||!IMPL.equals(i.getSkill().getClass().getName())||!(i.getSkill() instanceof Woven)
            ||!(i.getSkill() instanceof TensuraSkill k)||i.isTemporarySkill()||i.isSubInstance()||i.shouldRemove()
            ||!Double.isFinite(i.getMastery())||i.getMastery()<0D||i.isMastered(d)||!i.canInteractSkill(d)||!i.canBeToggled(d)
            ||!b.getHeldSkills().isEmpty()||k.getAuraCost(d,i,1)!=0D||k.getMagiculeCost(d,i,1)!=200D)return false;
        if(b.getLearnedSkills().stream().anyMatch(x->x!=i&&x.isToggled()))return false;
        var slots=TensuraStorages.getAbilityFrom(d);
        if(slots==null||slots.isAbilityInActivePreset(i.getSkill()))return false;
        try{
            var f=k.getClass().getDeclaredField("CONFIG");if(!f.trySetAccessible())return false;
            var c=f.get(null);if(c==null)return false;var cl=c.getClass();
            return cl.getField("shiftingArmorDamageTrigger").getInt(c)==10
                &&cl.getField("shiftingArmorDurationFirstHit").getInt(c)==100
                &&cl.getField("shiftingArmorDurationConsecutiveHit").getInt(c)==50
                &&cl.getField("shiftingArmorAmpliDurationScaling").getInt(c)==300
                &&cl.getField("armorBuffMaxAmplifier").getInt(c)==9
                &&cl.getField("damageNegationUnmastered").getDouble(c)==2D
                &&cl.getField("damageNegationLowHPUnmastered").getDouble(c)==3D
                &&cl.getField("damageNegationLowHPThresh").getDouble(c)==.4D;
        }catch(ReflectiveOperationException|RuntimeException denied){return false;}
    }
    private static MobEffectInstance armor(LivingEntity d){
        return d.getActiveEffects().stream().filter(e->e.getEffect().is(ARMOR_KEY)
            &&EFFECT.equals(e.getEffect().value().getClass().getName())).findFirst().orElse(null);
    }
    private static AttributeModifier modifier(LivingEntity d){
        var at=d.getAttribute(Attributes.ARMOR);return at==null?null:at.getModifier(ARMOR_ID);
    }
    private static boolean profile(MobEffectInstance e,int amp,int duration){
        return e!=null&&e.getEffect().is(ARMOR_KEY)&&EFFECT.equals(e.getEffect().value().getClass().getName())
            &&e.getAmplifier()==amp&&e.getDuration()==duration&&!e.isAmbient()&&!e.isVisible()&&!e.showIcon();
    }
    private static boolean receipt(Frame f){
        var r=f.prior;
        if(r==null||r.e()!=f.old||r.mod()!=modifier(f.c.d)||r.amp()!=f.oldAmp||f.oldD<=0||f.oldD>r.duration())return false;
        long elapsed=f.c.w.getGameTime()-r.at();
        return elapsed>=0&&elapsed<=r.duration()&&Math.abs((r.duration()-f.oldD)-elapsed)<=1L;
    }
    public static boolean melee(Mob a,Entity raw,DamageSource s,float amount,BooleanSupplier stock){
        if(!enabled()||CONTACT.get()!=null||a.getClass()!=Ravager.class||raw==null||raw.getClass()!=Warden.class
            ||!(a instanceof Ravager ra)||!(raw instanceof Warden d)||!(a.level() instanceof ServerLevel w)
            ||!Float.isFinite(amount)||amount<10F||amount>24F||!source(ra,s)||!pair(ra,d,w))return stock.getAsBoolean();
        CONTACT.set(new Contact(ra,d,s,w));
        try{return stock.getAsBoolean();}finally{CONTACT.remove();}
    }
    public static <T>T pre(LivingDamageEvent.Pre e,LivingEntity d,DamageSource s,Changeable<Float> box,Supplier<T> stock){
        var c=CONTACT.get();
        if(c==null||c.visited||c.d!=d||c.s!=s||e.getEntity()!=d||e.getSource()!=s||box==null
            ||box.get()==null||box.get().floatValue()!=e.getNewDamage()||!source(c.a,s))return stock.get();
        c.visited=true;c.box=box;
        try{return stock.get();}finally{c.box=null;}
    }
    public static boolean incoming(ManasSkillInstance i,LivingEntity d,DamageSource s,Changeable<Float> box,BooleanSupplier stock){
        var c=CONTACT.get();
        if(c==null||c.d!=d||c.s!=s||c.box!=box||i==null||!(i instanceof ScopedMeleeMitigation.BitWoven)||RUN.get()!=null)
            return stock.getAsBoolean();
        Float raw=box.get();if(raw==null||!Float.isFinite(raw)||raw<10F||raw>24F||d.getHealth()<=raw||!pair(c.a,c.d,c.w))
            return stock.getAsBoolean();
        var b=SkillAPI.getSkillsFrom(d);if(!learned(c.d,i,b)||i.isToggled())return stock.getAsBoolean();
        var ep=TensuraStorages.getExistenceFrom(d);
        if(ep==null||!Double.isFinite(ep.getMagicule())||!Double.isFinite(ep.getAura()))return stock.getAsBoolean();
        var f=new Frame(c,i,b,ep,raw,armor(d));
        if(f.old!=null&&(f.oldD>398||!receipt(f))){
            ARMOR.remove(c.d);return stock.getAsBoolean(); // Existing unknown armor is wholly stock.
        }
        // First activation uses stock zero fee; observe only for provenance of later buildup.
        if(f.duration>448||f.amp>1)return stock.getAsBoolean();
        RUN.set(f);
        try{return stock.getAsBoolean();}
        finally{try{close(f);}finally{RUN.remove();}}
    }
    public static boolean provider(ManasSkillInstance i,LivingEntity d,DamageSource s,Changeable<?> box,BooleanSupplier stock){
        var f=RUN.get();
        if(f==null||f.i!=i||f.c.d!=d)return stock.getAsBoolean();
        if(f.entered||f.c.s!=s||f.c.box!=box){
            // A different native hit may reenter through a Neo effect or toggle listener. It
            // keeps all ordinary stock writes, without inheriting the exact temporary toggle.
            var before=NESTED.get();NESTED.set(f);
            try{return stock.getAsBoolean();}
            finally{if(before==null)NESTED.remove();else NESTED.set(before);}
        }
        f.entered=true;return stock.getAsBoolean();
    }
    public static boolean pay(LivingEntity d,ManasSkillInstance i,int mode,float factor,BooleanSupplier stock){
        var f=RUN.get();
        if(f==null||NESTED.get()==f||f.i!=i||f.c.d!=d)return stock.getAsBoolean();
        boolean exact=!f.paySeen&&f.shape()&&mode==1&&factor==(float)f.amp&&f.ep.getMagicule()==f.magic;
        f.paySeen=true;boolean out=stock.getAsBoolean(); // Never alter stock debit or low-resource behavior.
        f.paid=exact&&!out&&f.ep.getMagicule()==f.magic-200D*f.amp&&f.ep.getAura()==f.aura;
        return out;
    }
    public static boolean install(LivingEntity d,MobEffectInstance e,BooleanSupplier stock){
        var f=RUN.get();
        if(f==null||NESTED.get()==f||f.c.d!=d)return stock.getAsBoolean();
        boolean exact=!f.armorSeen&&f.paid&&f.shape()&&profile(e,f.amp,f.duration)&&armor(d)==f.old
            &&(f.old!=null?receipt(f):modifier(d)==null);
        f.armorSeen=true;
        boolean ret=stock.getAsBoolean(); // Preserve native stacking, modifier registration/removal and NeoForge veto.
        if(exact&&ret){
            var live=armor(d);var mod=modifier(d);
            if(live==(f.old==null?e:f.old)&&profile(live,f.amp,f.duration)&&mod!=null
                &&mod.amount()==5D*(f.amp+1)&&mod.operation()==AttributeModifier.Operation.ADD_VALUE){
                f.after=new Receipt(live,mod,f.duration,f.amp,f.c.w.getGameTime());
                ARMOR.put(f.c.d,f.after);
            }
        }
        return ret;
    }
    private static boolean coherent(Frame f){
        return f.shape()&&f.old!=null&&f.oldAmp==0&&f.amp==1&&f.paid&&f.magic>=200D&&f.magic-200D<f.magic
            &&f.ep.getMagicule()==f.magic-200D&&f.after!=null&&ARMOR.get(f.c.d)==f.after
            &&f.after.e()==f.old&&armor(f.c.d)==f.old&&modifier(f.c.d)==f.after.mod()&&profile(f.old,1,f.duration);
    }
    public static boolean toggled(ManasSkillInstance i,BooleanSupplier stock){
        var f=RUN.get();
        if(f==null||f.i!=i)return stock.getAsBoolean();
        if(NESTED.get()==f)return stock.getAsBoolean()&&!f.own();
        if(f.proposing||i.isToggled()||!coherent(f)||BORROWED.containsKey(i))return stock.getAsBoolean();
        f.proposing=true;boolean on;
        try{
            on=ExtraToggles.change(f.c.d,f.b,i,true,()->{
                if(i.isToggled()||!coherent(f)||BORROWED.containsKey(i))return false;
                BORROWED.put(i,f);f.armed=1;return true;
            });
        }finally{f.proposing=false;}
        boolean value=stock.getAsBoolean();f.borrowedRead=on&&value&&f.own();
        return value;
    }
    public static boolean scalar(ManasSkillInstance i,LivingEntity d,DamageSource s,Changeable<?> box,Object value){
        var f=RUN.get();if(f==null||NESTED.get()==f||f.i!=i||!f.borrowedRead)return true;
        if(f.wrote||!f.own()||f.c.d!=d||f.c.s!=s||box!=f.c.box||!coherent(f)||!(value instanceof Float next))return false;
        double each=(double)d.getHealth()<=(double)d.getMaxHealth()*.4D?3D:2D;
        float expected=(float)((double)f.raw-each*(f.old.getAmplifier()+1));
        if(expected<=0F||expected>=f.raw||next.floatValue()!=expected)return false;
        f.wrote=true;return true;
    }
    private static void close(Frame f){
        if(BORROWED.get(f.i)!=f)return;
        try{
            if(!f.own())return;
            if(!ExtraToggles.change(f.c.d,f.b,f.i,false,()->{
                if(!f.own())return false;f.armed=2;return true;
            })&&f.own()){
                f.armed=2;f.i.setToggled(false);f.b.checkAndMarkDirty(f.i);
            }
        }finally{BORROWED.remove(f.i,f);}
    }
    public static void nativeBit(ManasSkillInstance i,boolean on,boolean setter,Runnable stock){
        var f=BORROWED.get(i);if(f==null){stock.run();return;}
        if(setter&&f==RUN.get()&&!f.foreign&&f.armed==(on?1:2)){
            f.armed=0;
            if(on&&!i.isToggled()){f.owned=true;stock.run();}
            else if(!on&&f.owned&&i.isToggled()){stock.run();f.owned=false;}
            else{f.foreign=true;f.owned=false;}
        }else{f.foreign=true;f.owned=false;stock.run();}
    }
    public static boolean saveBit(ManasSkillInstance i,String key,boolean b){
        var f=BORROWED.get(i);return b&&(f==null||!f.owned||f.foreign||!"Toggled".equals(key));
    }
    private ScopedShapeForgotten(){}
}

