package dev.tensura.aci;

import dev.architectury.event.EventResult;
import io.github.manasmods.manascore.attribute.api.ManasCoreAttributes;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.manascore.skill.impl.SkillStorage;
import io.github.manasmods.tensura.ability.TensuraSkill;
import io.github.manasmods.tensura.damage.TensuraDamageHelper;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.storage.ability.AbilitySlot;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.function.BooleanSupplier;
import java.util.function.DoubleSupplier;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.monster.Zombie;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/** Samples stock, direct-NPC Manas critical mechanics from two short-lived native Laguna modifiers. */
public final class ScopedCriticalBlessing {
    public interface Woven {}
    public static final String TYPE="com.github.hvnbael.trnightmare.ability.skill.laguna.CriticalBlessingSkill";
    private static final ResourceLocation ID=ResourceLocation.parse("trnightmare:critical_blessing"),
        CHANCE=ResourceLocation.parse("trnightmare:critical_blessing/chance"),
        MULT=ResourceLocation.parse("trnightmare:critical_blessing/multiplier");
    private static final double BASE_MULT=1.5D,BASE_CHANCE=0D;
    private static final ThreadLocal<Contact> CONTACT=new ThreadLocal<>();
    private static final ThreadLocal<Roll> ROLL=new ThreadLocal<>();
    private static final Map<ManasSkillInstance,Roll> BITS=Collections.synchronizedMap(new IdentityHashMap<>());
    private static final class Pins{
        static final boolean OK=VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()
            &&OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11)&&nativeJar();
        static boolean nativeJar(){
            try{return NightmareDiscovery.hasDigest("trnightmare","46b7164fdbbc01e3261d85f8fd967133ae0f9ac3aa4bb1e479c797ae85db0fd0");}
            catch(java.io.IOException|java.security.GeneralSecurityException|RuntimeException|LinkageError x){return false;}
        }
    }
    private record Slot(int preset,int index,AbilitySlot exact){}
    private static final class Contact{
        final GoblinEntity a;final Zombie t;final ServerLevel w;final DamageSource d;final float raw;
        boolean tried;
        Contact(GoblinEntity a,Zombie t,ServerLevel w,DamageSource d,float raw){this.a=a;this.t=t;this.w=w;this.d=d;this.raw=raw;}
    }
    private record Stat(AttributeInstance at,ResourceLocation id,double base,double delta){
        boolean clean(){return at.getModifier(id)==null&&at.getModifiers().isEmpty()&&at.getValue()==base;}
        boolean holds(AttributeModifier m){return m!=null&&at.getModifier(id)==m&&at.getModifiers().size()==1;}
        boolean mine(AttributeModifier m){return m!=null&&at.getModifier(id)==m;}
    }
    private static final class Roll{
        final Contact c;final LivingIncomingDamageEvent e;final SkillStorage b;final ManasSkillInstance i;final Slot slot;
        final Stat mult,chance;final float amount;
        DoubleSupplier stockMult;
        AttributeModifier multMod,chanceMod;
        Changeable<Float> baseMult,realMult;
        Changeable<Double> baseChance,realChance;
        float sampledMult;double sampledChance;
        volatile boolean bit,foreign;
        int arm,phase,read; // read 1=mult, 2=chance; exact generic getter allowance consumed once
        boolean readUsed,attempted,accepted,handed;
        Roll(Contact c,LivingIncomingDamageEvent e,SkillStorage b,ManasSkillInstance i,Slot slot,Stat mult,Stat chance){
            this.c=c;this.e=e;this.b=b;this.i=i;this.slot=slot;this.mult=mult;this.chance=chance;amount=e.getAmount();
        }
        boolean identity(){return SkillAPI.getSkillsFrom(c.a)==b&&b.getSkill(ID).orElse(null)==i;}
        boolean owns(){return BITS.get(i)==this&&bit&&!foreign&&identity()&&i.isToggled();}
        boolean live(){
            return ROLL.get()==this&&CONTACT.get()==c&&identity()&&pair(c.a,c.t,c.w)&&source(c.a,c.d)
                &&!e.isCanceled()&&e.getEntity()==c.t&&e.getSource()==c.d&&e.getAmount()==amount
                &&eligible(c.a,b,i)&&inSlot(c.a,i,slot)
                &&c.a.getAttribute(ManasCoreAttributes.CRITICAL_DAMAGE_MULTIPLIER)==mult.at
                &&c.a.getAttribute(ManasCoreAttributes.CRITICAL_ATTACK_CHANCE)==chance.at;
        }
        boolean quiet(){return mult.clean()&&chance.clean();}
        boolean stats(){return mult.holds(multMod)&&chance.holds(chanceMod);}
    }
    private static boolean enabled(){
        return Settings.enabled&&Settings.verifiedDefaults&&!Settings.legacyNativeAdapters&&Settings.scopedCriticalBlessing&&Pins.OK;
    }
    private static boolean source(GoblinEntity a,DamageSource d){
        return d!=null&&d.isDirect()&&d.getDirectEntity()==a&&d.getEntity()==a&&d.is(DamageTypes.MOB_ATTACK)
            &&!d.is(DamageTypeTags.IS_PROJECTILE)&&!d.is(DamageTypeTags.BYPASSES_INVULNERABILITY)
            &&d instanceof TensuraDamageSource t&&t.tensura$getAbilityInstance()==null
            &&TensuraDamageHelper.isPhysicalAttack(d)&&!TensuraDamageHelper.isTensuraMagic(d);
    }
    private static boolean pair(GoblinEntity a,Zombie t,ServerLevel w){
        return enabled()&&w.getServer().isSameThread()&&a.level()==w&&t.level()==w
            &&w.getEntity(a.getUUID())==a&&w.getEntity(t.getUUID())==t&&a.isAlive()&&t.isAlive()
            &&!a.isRemoved()&&!t.isRemoved()&&!a.isNoAi()&&!t.isNoAi()&&!a.isBaby()&&!t.isBaby()
            &&!a.isUsingItem()&&!a.isSleeping()&&!a.isShiftKeyDown()&&a.onGround()&&t.onGround()
            &&!a.isInLiquid()&&!t.isInLiquid()&&!a.isPassenger()&&!t.isPassenger()&&!a.isVehicle()&&!t.isVehicle()
            &&!a.isInvulnerable()&&!t.isInvulnerable()&&a.getMainHandItem().isEmpty()&&a.getOffhandItem().isEmpty()
            &&a.getTarget()==t&&t.getTarget()==a&&a.canAttack(t)&&t.canAttack(a)&&a.distanceToSqr(t)<=16D
            &&Combat.eligibleBaseDelayedAttack(a,t)&&Combat.ordinaryMovementMob(a)&&!Combat.operatorDisabled(a)
            &&!StockCastOwnership.blocksAci(a)&&!NativeOrigins.changing(a)&&!NativeOrigins.changing(t)
            &&!SerpentLance.summoned(a)&&!SerpentLance.summoned(t)&&NativeOwnership.confirmedUnowned(a)
            &&NativeOwnership.confirmedUnowned(t)&&NativeOwnership.singleOwnerLane(a,t,null)
            &&w.getNearestPlayer(a,48)==null&&w.getNearestPlayer(t,48)==null;
    }
    private static boolean eligible(GoblinEntity a,SkillStorage b,ManasSkillInstance i){
        return b!=null&&b.getOwner()==a&&i!=null&&b.getSkill(ID).orElse(null)==i&&i.getOwningStorage()==b
            &&ID.equals(i.getSkillId())&&i.getModes()==1&&i.getParentSkill()==null&&i instanceof ScopedMeleeMitigation.BitWoven
            &&i.getSkill() instanceof Woven&&TYPE.equals(i.getSkill().getClass().getName())&&i.getSkill() instanceof TensuraSkill k
            &&!i.isTemporarySkill()&&!i.isSubInstance()&&!i.shouldRemove()&&Double.isFinite(i.getMastery())&&i.getMastery()>=0D
            &&i.canInteractSkill(a)&&i.canBeToggled(a)&&!i.onCoolDown(0)&&b.getHeldSkills().isEmpty()
            &&k.getMagiculeCost(a,i,0)==0D&&k.getAuraCost(a,i,0)==0D;
    }
    private static Slot slot(GoblinEntity a,ManasSkillInstance i){
        var s=TensuraStorages.getAbilityFrom(a);
        var holds=SkillAPI.getSkillsFrom(a);
        if(s==null||holds==null||!holds.getHeldSkills().isEmpty()||!s.isAbilityInActivePreset(i.getSkill(),0))return null;
        int preset=s.getActivePreset();var list=s.getAbilitySlots(preset);Slot picked=null;
        for(int j=0;j<list.size();j++){
            var x=list.get(j);if(x==null||x.isEmpty()||x.getSkill()!=i.getSkill())continue;
            if(picked!=null||!s.isAbilityInActivePreset(j,i.getSkill(),0))return null;
            picked=new Slot(preset,j,x);
        }
        return picked;
    }
    private static boolean inSlot(GoblinEntity a,ManasSkillInstance i,Slot picked){
        var q=slot(a,i);return q!=null&&q.preset==picked.preset&&q.index==picked.index&&q.exact==picked.exact;
    }
    public static boolean contact(Mob actor,Entity target,DamageSource d,float raw,BooleanSupplier stock){
        if(!enabled()||CONTACT.get()!=null||actor.getClass()!=GoblinEntity.class||target==null||target.getClass()!=Zombie.class
            ||!(actor instanceof GoblinEntity a)||!(target instanceof Zombie t)||!(a.level() instanceof ServerLevel w)
            ||!Float.isFinite(raw)||raw<=0F||raw>8F||!source(a,d)||!pair(a,t,w))return stock.getAsBoolean();
        CONTACT.set(new Contact(a,t,w,d,raw));
        try{return stock.getAsBoolean();}finally{CONTACT.remove();}
    }
    public static void roll(LivingIncomingDamageEvent e,Runnable stock){
        var c=CONTACT.get();
        if(c==null||c.tried||ROLL.get()!=null||e.getSource()!=c.d||e.getEntity()!=c.t||e.isCanceled()
            ||!Float.isFinite(e.getAmount())||e.getAmount()<=0F||e.getAmount()>c.raw||!pair(c.a,c.t,c.w)){
            stock.run();return;
        }
        var b=SkillAPI.getSkillsFrom(c.a);var i=b==null?null:b.getSkill(ID).orElse(null);
        if(!eligible(c.a,b,i)||i.isToggled()){stock.run();return;}
        var x=slot(c.a,i);var mm=c.a.getAttribute(ManasCoreAttributes.CRITICAL_DAMAGE_MULTIPLIER);
        var cc=c.a.getAttribute(ManasCoreAttributes.CRITICAL_ATTACK_CHANCE);
        if(x==null||mm==null||cc==null){stock.run();return;}
        var r=new Roll(c,e,b,i,x,new Stat(mm,MULT,BASE_MULT,2D),new Stat(cc,CHANCE,BASE_CHANCE,50D));
        if(!r.quiet()){stock.run();return;}
        c.tried=true;ROLL.set(r);
        try{stock.run();}finally{ROLL.remove();}
    }
    public static double authoredRead(LivingEntity a,Holder<Attribute> key,LivingIncomingDamageEvent e,DoubleSupplier stock){
        var r=ROLL.get();double unmodified=stock.getAsDouble();
        if(r==null||r.e!=e||r.c.a!=a||r.attempted)return unmodified;
        if(key.equals(ManasCoreAttributes.CRITICAL_DAMAGE_MULTIPLIER)){
            if(r.stockMult==null&&unmodified==BASE_MULT)r.stockMult=stock;
            return unmodified;
        }
        if(!key.equals(ManasCoreAttributes.CRITICAL_ATTACK_CHANCE)||unmodified!=BASE_CHANCE||r.stockMult==null)return unmodified;
        r.attempted=true;
        double m=Double.NaN,q=Double.NaN;
        try{
            boolean on=ExtraToggles.change(r.c.a,r.b,r.i,true,()->{
                if(!r.live()||r.i.isToggled()||!r.quiet()||BITS.containsKey(r.i))return false;
                BITS.put(r.i,r);r.arm=1;return true;
            });
            if(on&&r.owns()&&r.live()&&r.stats()){
                m=read(r,1,r.stockMult);
                if(r.owns()&&r.live()&&r.stats())q=read(r,2,stock);
            }
        }finally{
            try{close(r);}finally{r.stockMult=null;}
        }
        if(!r.foreign&&!r.i.isToggled()&&r.live()&&r.quiet()&&m==BASE_MULT+r.mult.delta&&q==BASE_CHANCE+r.chance.delta){
            r.sampledMult=(float)m;r.sampledChance=q/100D;r.accepted=true;
        }
        return unmodified;
    }
    private static double read(Roll r,int key,DoubleSupplier stock){
        r.read=key;r.readUsed=false;
        try{double value=stock.getAsDouble();return r.readUsed?value:Double.NaN;}
        finally{r.read=0;r.readUsed=false;}
    }
    // Even a reentrant read during a toggle notification cannot see the temporary crit modifiers.
    public static double protectedRead(LivingEntity a,Holder<Attribute> k,DoubleSupplier stock){
        var r=ROLL.get(); if(r==null||r.c.a!=a)return stock.getAsDouble();
        Stat s;AttributeModifier m;int key;
        if(k.equals(ManasCoreAttributes.CRITICAL_DAMAGE_MULTIPLIER)){s=r.mult;m=r.multMod;key=1;}
        else if(k.equals(ManasCoreAttributes.CRITICAL_ATTACK_CHANCE)){s=r.chance;m=r.chanceMod;key=2;}
        else return stock.getAsDouble();
        if(!s.mine(m))return stock.getAsDouble();
        if(r.read==key&&!r.readUsed&&r.owns()){r.readUsed=true;return stock.getAsDouble();}
        var check=new AttributeInstance(k,unused->{});
        check.replaceFrom(s.at);check.removeModifier(s.id);
        return check.getValue();
    }
    public static EventResult event(LivingIncomingDamageEvent e,LivingEntity a,Entity t,float criticalDistance,
            Changeable<Float> m,Changeable<Double> q,BiFunction<Changeable<Float>,Changeable<Double>,EventResult> stock){
        var r=ROLL.get();
        if(r==null||r.e!=e||!r.accepted||r.handed||r.c.a!=a||r.c.t!=t||criticalDistance!=1F||r.foreign
            ||!r.live()||!r.quiet()||r.i.isToggled()||m==null||q==null||m.get()==null||q.get()==null
            ||m.hasChanged()||q.hasChanged()||m.get().floatValue()!=(float)BASE_MULT||q.get().doubleValue()!=BASE_CHANCE)
            return stock.apply(m,q);
        r.handed=true;r.baseMult=m;r.baseChance=q;
        r.realMult=Changeable.of(r.sampledMult);r.realChance=Changeable.of(r.sampledChance);
        return stock.apply(r.realMult,r.realChance);
    }
    public static Changeable<?> value(LivingIncomingDamageEvent e,Changeable<?> actual){
        var r=ROLL.get();
        if(r==null||r.e!=e||!r.handed)return actual;
        return actual==r.baseChance?r.realChance:actual==r.baseMult?r.realMult:actual;
    }
    public static void provider(ManasSkillInstance i,LivingEntity a,boolean on,Runnable stock){
        var r=BITS.get(i);
        if(r==null||r.c.a!=a||r.foreign){stock.run();return;}
        if(ROLL.get()!=r||r.phase!=0||(on?!r.owns():r.bit||i.isToggled()))return;
        r.phase=on?1:2;
        try{stock.run();}finally{r.phase=0;}
    }
    public static void put(LivingEntity a,AttributeInstance stat,AttributeModifier mod,Runnable stock){
        var r=ROLL.get();if(r==null||r.c.a!=a||r.phase!=1){stock.run();return;}
        if(!r.owns()||!r.live()||mod==null||mod.operation()!=AttributeModifier.Operation.ADD_VALUE)return;
        if(stat==r.chance.at&&r.chanceMod==null&&r.chance.clean()&&CHANCE.equals(mod.id())&&mod.amount()==r.chance.delta)
            r.chanceMod=mod;
        else if(stat==r.mult.at&&r.multMod==null&&r.mult.clean()&&MULT.equals(mod.id())&&mod.amount()==r.mult.delta)
            r.multMod=mod;
        else return;
        stock.run();
    }
    public static boolean remove(LivingEntity a,AttributeInstance stat,ResourceLocation id,BooleanSupplier stock){
        var r=ROLL.get();if(r==null||r.c.a!=a||r.phase==0)return stock.getAsBoolean();
        return r.phase==2&&((stat==r.chance.at&&CHANCE.equals(id)&&r.chance.mine(r.chanceMod))
            ||(stat==r.mult.at&&MULT.equals(id)&&r.mult.mine(r.multMod)))&&stock.getAsBoolean();
    }
    public static void tick(ManasSkillInstance i,LivingEntity a,Runnable stock){
        var r=BITS.get(i);if(r==null||r.c.a!=a||!r.owns())stock.run();
    }
    private static void retire(Roll r){
        if(r.mult.mine(r.multMod))r.mult.at.removeModifier(MULT);
        if(r.chance.mine(r.chanceMod))r.chance.at.removeModifier(CHANCE);
    }
    private static void close(Roll r){
        if(BITS.get(r.i)!=r)return;
        try{
            retire(r);
            try{
                if(r.owns()&&!ExtraToggles.change(r.c.a,r.b,r.i,false,()->{
                    if(!r.owns())return false;r.arm=2;return true;
                })&&r.owns()){r.arm=2;r.i.setToggled(false);r.b.checkAndMarkDirty(r.i);}
            }finally{
                if(r.owns()){r.arm=2;r.i.setToggled(false);r.b.checkAndMarkDirty(r.i);}
            }
        }finally{
            try{retire(r);}finally{BITS.remove(r.i,r);}
        }
    }
    public static void bit(ManasSkillInstance i,boolean on,boolean setter,Runnable stock){
        var r=BITS.get(i);if(r==null){stock.run();return;}
        if(setter&&ROLL.get()==r&&!r.foreign&&r.arm==(on?1:2)){
            r.arm=0;
            if(on){if(i.isToggled()){r.foreign=true;r.bit=false;return;}r.bit=true;}
            stock.run();if(!on)r.bit=false;return;
        }
        r.foreign=true;r.bit=false;stock.run();
    }
    public static boolean saveBit(ManasSkillInstance i,String key,boolean value){
        var r=BITS.get(i);
        return "Toggled".equals(key)&&r!=null&&r.bit&&!r.foreign?false:value;
    }
    private ScopedCriticalBlessing(){}
}
