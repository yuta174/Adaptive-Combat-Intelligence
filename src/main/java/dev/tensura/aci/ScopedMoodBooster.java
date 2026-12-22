package dev.tensura.aci;

import com.github.hvnbael.trnightmare.config.ability.skill.NightmareUltSkillConfig;
import com.github.hvnbael.trnightmare.registry.NightmareMobEffects;
import io.github.manasmods.manascore.attribute.api.ManasCoreAttributes;
import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.manascore.skill.impl.SkillStorage;
import io.github.manasmods.tensura.ability.TensuraSkill;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.storage.ability.AbilitySlot;
import java.util.*;
import java.util.function.*;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.*;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.monster.Zombie;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Real Mood Booster mode 1, with its stock multiplier published only into native Manas's exact original crit sample. */
public final class ScopedMoodBooster {
    public interface Woven{}
    public static final String TYPE="com.github.hvnbael.trnightmare.ability.skill.ultimate.MoodMakerSkill";
    static final ResourceLocation ID=ResourceLocation.parse("trnightmare:mood_maker");
    static final ResourceLocation POWER=ResourceLocation.parse("trnightmare:mood_crit");
    static final ResourceLocation LUCK=ResourceLocation.parse("trnightmare:mood_luck");
    private static final int MODE=1, LENGTH=600, CD=60;
    private static final class Pin {
        static final boolean EXACT=VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()
            &&OfflinePackProjectileProfile.matchesManifest("/aci/profiles/skeleton-250.sha256",68);
    }
    private static final Map<GoblinEntity,Lease> ACTIVE=new IdentityHashMap<>();
    private static final Map<AttributeInstance,Lease> MOTOR=Collections.synchronizedMap(new IdentityHashMap<>());
    private static final ThreadLocal<Contact> ROOT=new ThreadLocal<>();
    private static final ThreadLocal<Press> PRESS=new ThreadLocal<>();
    private static final ThreadLocal<Crit> CRIT=new ThreadLocal<>(), SAMPLE=new ThreadLocal<>();
    private static final class Lease {
        final GoblinEntity a;final Zombie foe;final ServerLevel w;final SkillStorage book;final ManasSkillInstance i;
        final AttributeInstance motor;final int preset;final BooleanSupplier valid=this::live;
        MobEffectInstance effect;boolean muted;
        Lease(GoblinEntity a,Zombie foe,SkillStorage book,ManasSkillInstance i,AttributeInstance motor,int preset){
            this.a=a;this.foe=foe;this.book=book;this.i=i;this.motor=motor;this.preset=preset;w=(ServerLevel)a.level();
        }
        boolean live(){return !muted&&ACTIVE.get(a)==this&&pair(a,foe,w)&&learned(a,i,book,preset)&&a.getAttribute(ManasCoreAttributes.CRITICAL_DAMAGE_MULTIPLIER)==motor;}
        boolean current(){return live()&&effect!=null&&a.getEffect(effect.getEffect())==effect&&ScopedNativeFrost.owns(this,a,effect);}
    }
    private static final class Contact {
        final GoblinEntity a;final Zombie foe;final ServerLevel w;final DamageSource raw;final float life;
        boolean post;
        Contact(GoblinEntity a,Zombie foe,DamageSource raw,ServerLevel w){this.a=a;this.foe=foe;this.raw=raw;this.w=w;life=foe.getHealth();}
    }
    private static final class Press {
        final Contact c;final Lease l;final int key;final AbilitySlot nativeSlot;
        boolean entered,authorized,applied,cooldown;
        Press(Contact c,Lease l,int key,AbilitySlot s){this.c=c;this.l=l;this.key=key;nativeSlot=s;}
    }
    private static final class Crit {
        final Contact c;final Lease l;final LivingIncomingDamageEvent event;
        float plain,boost,amount;
        boolean attempted,approved,writing;
        Changeable<Float> scalar;
        Crit(Contact c,Lease l,LivingIncomingDamageEvent event){this.c=c;this.l=l;this.event=event;}
        boolean sound(){
            return CRIT.get()==this&&ROOT.get()==c&&l.current()&&!event.isCanceled()&&event.getEntity()==c.foe&&event.getSource()==c.raw;
        }
    }
    private static boolean enabled(){
        return Settings.enabled&&Settings.verifiedDefaults&&Settings.scopedMoodBooster&&!Settings.legacyNativeAdapters&&Pin.EXACT;
    }
    private static boolean config(){
        var cfg=(NightmareUltSkillConfig)ConfigRegistry.getConfig(NightmareUltSkillConfig.class);
        return cfg!=null&&cfg.MoodMaker!=null&&cfg.MoodMaker.moodBoosterCooldown==CD
            &&cfg.MoodMaker.moodBoosterDuration==LENGTH&&cfg.MoodMaker.moodBoosterMaxStacks==5;
    }
    static boolean ownCarrier(Object claim,MobEffectInstance e){
        return claim instanceof Lease&&e!=null&&e.is(NightmareMobEffects.MOOD)&&e.getAmplifier()==0;
    }
    private static boolean pair(GoblinEntity a,Zombie t,ServerLevel w){
        return enabled()&&config()&&w.getServer().isSameThread()&&a.getClass()==GoblinEntity.class&&t.getClass()==Zombie.class
            &&a.level()==w&&t.level()==w&&w.getEntity(a.getUUID())==a&&w.getEntity(t.getUUID())==t&&a.isAlive()&&t.isAlive()
            &&!a.isRemoved()&&!t.isRemoved()&&!a.isBaby()&&!t.isBaby()&&!a.isNoAi()&&!t.isNoAi()
            &&a.getTarget()==t&&t.getTarget()==a&&a.canAttack(t)&&t.canAttack(a)&&a.distanceToSqr(t)<=16D&&!Combat.friendly(a,t)
            &&!a.isPassenger()&&!a.isVehicle()&&!t.isPassenger()&&!t.isVehicle()&&a.onGround()&&t.onGround()&&!a.isInLiquid()&&!t.isInLiquid()
            &&a.getMainHandItem().isEmpty()&&a.getOffhandItem().isEmpty()&&a.getAttribute(Attributes.LUCK)==null
            &&!a.isUsingItem()&&!a.isSleeping()&&!a.isShiftKeyDown()&&!a.hasInfiniteMaterials()
            &&!NativeOrigins.changing(a)&&!NativeOrigins.changing(t)&&Combat.eligibleBaseDelayedAttack(a,t)&&Combat.ordinaryMovementMob(a)
            &&!Combat.operatorDisabled(a)&&!StockCastOwnership.blocksAci(a)&&!SpellcraftPriority.blocks(a)
            &&NativeOwnership.confirmedUnowned(a)&&NativeOwnership.confirmedUnowned(t)&&NativeOwnership.singleOwnerLane(a,t,null)
            &&w.getNearestPlayer(a,48D)==null&&w.getNearestPlayer(t,48D)==null;
    }
    private static boolean learned(GoblinEntity a,ManasSkillInstance i,SkillStorage b,int preset){
        if(i==null||!(i.getSkill() instanceof TensuraSkill s)||!(s instanceof Woven)||!s.getClass().getName().equals(TYPE)
            ||!ID.equals(i.getSkillId())||i.getModes()!=2||i.getParentSkill()!=null||i.isTemporarySkill()||i.isSubInstance()||i.shouldRemove()
            ||i.isToggled()||i.isMastered(a)||i.getMastery()<0D||!Double.isFinite(i.getMastery())||!i.canInteractSkill(a)
            ||s.getMagiculeCost(a,i,MODE)!=0D||s.getAuraCost(a,i,MODE)!=0D||b==null||b.getOwner()!=a
            ||SkillAPI.getSkillsFrom(a)!=b||b.getSkill(ID).orElse(null)!=i||!b.getHeldSkills().isEmpty())return false;
        var slots=TensuraStorages.getAbilityFrom(a);return slots!=null&&slots.getActivePreset()==preset;
    }
    private static boolean plain(GoblinEntity a,DamageSource d){
        return d!=null&&d.isDirect()&&d.is(DamageTypes.MOB_ATTACK)&&d.getEntity()==a&&d.getDirectEntity()==a
            &&d instanceof TensuraDamageSource src&&src.tensura$getAbilityInstance()==null;
    }
    public static boolean contact(Mob x,Entity y,DamageSource d,float amount,BooleanSupplier stock){
        if(!enabled()||ROOT.get()!=null||!(x instanceof GoblinEntity a)||!(y instanceof Zombie t)||!(a.level() instanceof ServerLevel w)
            ||!Float.isFinite(amount)||amount<=0F||!plain(a,d)||!pair(a,t,w)||t.getHealth()<=amount||t.getAbsorptionAmount()!=0F)return stock.getAsBoolean();
        var c=new Contact(a,t,d,w);ROOT.set(c);
        try{
            boolean actual=stock.getAsBoolean();
            if(actual&&c.post&&t.getHealth()<c.life&&!ACTIVE.containsKey(a)&&pair(a,t,w))open(c);
            return actual;
        }finally{ROOT.remove();}
    }
    static void post(LivingDamageEvent.Post e){
        var c=ROOT.get();if(c!=null&&c.foe==e.getEntity()&&c.raw==e.getSource()&&Float.isFinite(e.getNewDamage())&&e.getNewDamage()>0F
            &&c.foe.getHealth()<c.life&&c.foe.getHealth()>0F)c.post=true;
    }
    private static AbilitySlot actual(Lease l,int index){
        var p=TensuraStorages.getAbilityFrom(l.a);
        if(p==null||p.getActivePreset()!=l.preset)return null;
        var all=p.getAbilitySlots(l.preset);
        return index>=0&&index<all.size()&&p.isAbilityInActivePreset(index,l.i.getSkill(),MODE)?all.get(index):null;
    }
    private static boolean pressing(Press f){
        return ROOT.get()==f.c&&PRESS.get()==f&&f.l.live()&&actual(f.l,f.key)==f.nativeSlot;
    }
    private static void open(Contact c){
        var a=c.a;var b=SkillAPI.getSkillsFrom(a);var p=TensuraStorages.getAbilityFrom(a);
        if(PRESS.get()!=null||ACTIVE.size()>=8||b==null||p==null||a.hasEffect(NightmareMobEffects.MOOD))return;
        var i=b.getSkill(ID).orElse(null);int preset=p.getActivePreset();
        if(!learned(a,i,b,preset)||p.isAbilityInActivePreset(i.getSkill())||i.onCoolDown(MODE)||!i.canActivateSkill(a,MODE))return;
        var stat=a.getAttribute(ManasCoreAttributes.CRITICAL_DAMAGE_MULTIPLIER);var chance=a.getAttribute(ManasCoreAttributes.CRITICAL_ATTACK_CHANCE);
        if(stat==null||chance==null||!Double.isFinite(stat.getValue())||stat.getValue()<1D||stat.getValue()>4D
            ||!Double.isFinite(chance.getValue())||chance.getValue()<=0D||chance.getValue()>100D||stat.getModifier(POWER)!=null||MOTOR.containsKey(stat))return;
        var slot=NativeSlot.choose(a,i,MODE,true);if(slot==null||!slot.temporary()||slot.original().getSkill()!=null)return;
        var l=new Lease(a,c.foe,b,i,stat,preset);
        slot.perform(a,i,MODE,()->{
            var real=actual(l,slot.index());if(real==null||a.hasEffect(NightmareMobEffects.MOOD)||ACTIVE.containsKey(a))return false;
            var q=new Press(c,l,slot.index(),real);ACTIVE.put(a,l);MOTOR.put(stat,l);PRESS.set(q);
            boolean ok=false;
            try{
                var token=Changeable.of(i);
                if(!pressing(q)||SkillEvents.ACTIVATE_SKILL.invoker().activateSkill(token,a,q.key,MODE).isFalse()
                    ||token.get()!=i||!pressing(q)||i.onCoolDown(MODE)||!i.canActivateSkill(a,MODE)||a.hasEffect(NightmareMobEffects.MOOD))return false;
                q.authorized=true;i.onPressed(a,q.key,MODE);
                return ok=q.entered&&q.applied&&q.cooldown&&l.current();
            }finally{PRESS.remove();if(!ok)close(l);}
        });
    }
    public static void press(ManasSkillInstance i,LivingEntity a,int key,int mode,Runnable stock){
        var f=PRESS.get();if(f==null||f.l.a!=a||f.l.i!=i){stock.run();return;}
        if(f.entered||!f.authorized||f.key!=key||mode!=MODE||!pressing(f))return;
        f.entered=true;stock.run();
    }
    public static boolean add(LivingEntity a,MobEffectInstance e,ManasSkillInstance i,BooleanSupplier stock){
        var f=PRESS.get();if(f==null||f.l.a!=a||f.l.i!=i)return stock.getAsBoolean();
        var l=f.l;
        if(!f.entered||!pressing(f)||l.effect!=null||a.hasEffect(NightmareMobEffects.MOOD)||!ownCarrier(l,e)
            ||!e.isAmbient()||e.isVisible()||e.showIcon()||e.getDuration()!=LENGTH)return false;
        l.effect=e;f.applied=ScopedNativeFrost.install(l,l.a,l.foe,a,e,null,LENGTH,false,l.valid,stock)&&l.current();
        return f.applied;
    }
    public static void cooldown(ManasSkillInstance i,int units,int mode,LivingEntity a,Runnable stock){
        var q=PRESS.get();if(q==null||q.l.i!=i||q.l.a!=a){stock.run();return;}
        if(!q.entered||!pressing(q)||q.cooldown||units!=CD||mode!=MODE||i.onCoolDown(MODE))return;
        stock.run();q.cooldown=i.getCoolDown(MODE)==CD; // Preserve authored cooldown even after a real status-veto.
    }
    public static void crit(LivingIncomingDamageEvent event,Runnable stock){
        var c=ROOT.get();var outer=CRIT.get();
        if(outer!=null)CRIT.remove();
        try{
            if(c==null||outer!=null||event.isCanceled()||event.getSource()!=c.raw||event.getEntity()!=c.foe){stock.run();return;}
            var l=ACTIVE.get(c.a);if(l==null||l.foe!=c.foe||!l.current()){stock.run();return;}
            var f=new Crit(c,l,event);CRIT.set(f);
            try{stock.run();}finally{CRIT.remove();}
        }finally{if(outer!=null)CRIT.set(outer);}
    }
    public static double magnitude(LivingEntity a,Holder<Attribute> key,LivingIncomingDamageEvent e,DoubleSupplier stock){
        var f=CRIT.get();
        double base=stock.getAsDouble(); // Ordinary native attribute view, excludes only this carrier's captured modifier.
        if(f==null||f.c.a!=a||f.event!=e||!f.sound()||f.attempted||key!=ManasCoreAttributes.CRITICAL_DAMAGE_MULTIPLIER
            ||!Double.isFinite(base)||base<1D||base>4D||!Float.isFinite(e.getAmount())||e.getAmount()<=0F
            ||(e.getAmount()*base*1.1D)>=f.c.foe.getHealth()||SAMPLE.get()!=null)return base;
        f.attempted=true;f.plain=(float)base;f.amount=e.getAmount();SAMPLE.set(f);
        try{
            double value=stock.getAsDouble();
            if(f.sound()&&Double.isFinite(value)&&Math.abs(value-base*1.1D)<1e-10D){
                f.boost=(float)value;f.approved=true;return value;
            }
            return base;
        }finally{SAMPLE.remove();}
    }
    public static double view(AttributeInstance at,DoubleSupplier stock){
        var l=MOTOR.get(at);
        if(l==null)return stock.getAsDouble();
        var own=at.getModifier(POWER);
        if(own==null||l.effect==null||!ScopedNativeFrost.modifierOwned(l,l.a,l.effect,at,POWER))return stock.getAsDouble();
        var f=SAMPLE.get();
        if(f!=null&&f.l==l&&f.sound())return stock.getAsDouble();
        // Preserve all independent native state and computation without temporarily mutating the actual attribute.
        var isolated=new AttributeInstance(at.getAttribute(),ignored->{});
        isolated.setBaseValue(at.getBaseValue());
        for(var m:at.getModifiers())if(m!=own)isolated.addTransientModifier(m);
        return isolated.getValue();
    }
    public static void offered(LivingIncomingDamageEvent e,Changeable<Float> scalar){
        var f=CRIT.get();
        if(f!=null&&f.event==e&&f.approved&&f.scalar==null&&scalar!=null
            &&!scalar.hasChanged()&&scalar.get()!=null&&scalar.get()==f.boost)f.scalar=scalar;
    }
    public static void amount(LivingIncomingDamageEvent e,float next,DoubleConsumer stock){
        var f=CRIT.get();
        if(f==null||f.event!=e||!f.approved||f.writing){stock.accept(next);return;}
        f.writing=true;
        float before=e.getAmount();
        if(f.scalar!=null&&!f.scalar.hasChanged()&&f.scalar.get()!=null&&f.scalar.get()==f.boost&&next==before*f.boost
            &&(!f.sound()||next>=f.c.foe.getHealth()))stock.accept(before*f.plain);
        else stock.accept(next); // External event multiplier changes remain external.
    }
    static void sweep(ServerTickEvent.Post e){
        for(var l:List.copyOf(ACTIVE.values()))if(l.w.getServer()==e.getServer()&&!l.current())close(l);
    }
    static void stop(ServerStoppedEvent e){
        for(var l:List.copyOf(ACTIVE.values()))if(l.w.getServer()==e.getServer())close(l);
    }
    private static void close(Lease l){
        l.muted=true;ACTIVE.remove(l.a,l);
        try{if(l.effect!=null)ScopedNativeFrost.retireExact(l,l.a,l.effect);}
        finally{MOTOR.remove(l.motor,l);}
    }
    private ScopedMoodBooster(){}
}
