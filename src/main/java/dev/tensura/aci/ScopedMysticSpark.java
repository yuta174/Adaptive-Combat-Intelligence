package dev.tensura.aci;

import io.github.Memoires.mysticism.config.ability.skill.IntrinsicMysticismSkillConfig;
import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.manascore.skill.impl.SkillStorage;
import io.github.manasmods.tensura.ability.TensuraSkill;
import io.github.manasmods.tensura.damage.TensuraDamageHelper;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.storage.TensuraStorages;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.GameRules;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;

/** The native zero-fee Spark ON write, only after its actual original, accepted NPC hit. */
public final class ScopedMysticSpark {
    public interface Woven {}
    public static final String TYPE="io.github.Memoires.mysticism.ability.skill.intrinsic.SparkSkill";
    private static final ResourceLocation ID=ResourceLocation.parse("mysticism:spark");
    private static final int FIRE=200;
    private static final ThreadLocal<Contact> ROOT=new ThreadLocal<>();
    private static final Map<ManasSkillInstance,Loan> BITS=Collections.synchronizedMap(new IdentityHashMap<>());

    private static final class Pins {
        static final boolean OK=VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()
            &&OfflinePackProjectileProfile.matchesManifest("/aci/profiles/skeleton-250.sha256",68)&&mystic();
        private static boolean mystic(){
            try{return NightmareDiscovery.hasDigest("mysticism","61e98fe4666cb2baa35396dca7d4e1bb7e41069f2ddfc4af9799b2bb5eb442d3");}
            catch(java.io.IOException|java.security.GeneralSecurityException|RuntimeException|LinkageError x){return false;}
        }
    }
    private static final class NativeConfig {
        static boolean exact(){
            var root=(IntrinsicMysticismSkillConfig)ConfigRegistry.getConfig(IntrinsicMysticismSkillConfig.class);
            return root!=null&&root.Spark!=null&&root.Spark.burnDurationMastered==FIRE;
        }
    }
    // This long-lived holder carries only the actual learned actor/recipient relation, never the damage frame or native setter.
    static record BurnOwner(GoblinEntity a,Zombie t,ServerLevel w,SkillStorage book,ManasSkillInstance i,int preset){
        boolean live(){
            return stable(a,t,w)&&identity()&&shape(a,book,i,preset)&&!i.isToggled()&&!t.hasEffect(MobEffects.FIRE_RESISTANCE);
        }
        boolean identity(){
            return SkillAPI.getSkillsFrom(a)==book&&book.getSkill(ID).orElse(null)==i;
        }
        boolean affected(Entity changed,Entity next){return changed==a&&next!=t||changed==t&&next!=a;}
    }
    private static final class Contact {
        final BurnOwner b;final DamageSource source;final float raw;
        DamageContainer d;
        float hp,approved,witness;
        boolean pre,posted,foreign,revoked,writing,writeWitness;
        Loan lease;
        Runnable nativeSetter;
        Contact(BurnOwner b,DamageSource source,float raw){this.b=b;this.source=source;this.raw=raw;}
        boolean untouched(){
            return ROOT.get()==this&&!foreign&&!revoked&&source(b.a,source)
                &&b.t.getRemainingFireTicks()==0&&ScopedFlameBurn.vacant(b.t);
        }
    }
    private static final class Loan {
        final Contact c;final Changeable<Float> amount;final float v;
        volatile boolean bit,foreign;
        int arm;
        boolean entered,running;
        Loan(Contact c,Changeable<Float> amount,float v){this.c=c;this.amount=amount;this.v=v;}
        boolean owns(){return BITS.get(c.b.i)==this&&c.b.identity()&&bit&&!foreign&&c.b.i.isToggled();}
    }
    private static boolean enabled(){
        return Settings.enabled&&Settings.verifiedDefaults&&!Settings.legacyNativeAdapters&&Settings.scopedMysticSpark&&Pins.OK;
    }
    private static boolean source(GoblinEntity a,DamageSource s){
        return s!=null&&s.isDirect()&&s.getEntity()==a&&s.getDirectEntity()==a&&s.is(DamageTypes.MOB_ATTACK)
            &&!s.is(DamageTypeTags.IS_PROJECTILE)&&!s.is(DamageTypeTags.BYPASSES_INVULNERABILITY)
            &&s instanceof TensuraDamageSource d&&d.tensura$getAbilityInstance()==null
            &&TensuraDamageHelper.isPhysicalAttack(s)&&!TensuraDamageHelper.isTensuraMagic(s);
    }
    private static boolean stable(GoblinEntity a,Zombie t,ServerLevel w){
        return enabled()&&w.getServer().isSameThread()&&a.level()==w&&t.level()==w
            &&w.getEntity(a.getUUID())==a&&w.getEntity(t.getUUID())==t
            &&a.isAlive()&&t.isAlive()&&!a.isRemoved()&&!t.isRemoved()&&!a.isBaby()&&!t.isBaby()&&!a.isNoAi()&&!t.isNoAi()
            &&!a.isPassenger()&&!t.isPassenger()&&!a.isVehicle()&&!t.isVehicle()&&!a.isInvulnerable()&&!t.isInvulnerable()
            &&a.getTarget()==t&&t.getTarget()==a&&a.canAttack(t)&&t.canAttack(a)&&!Combat.friendly(a,t)
            &&!Combat.operatorDisabled(a)&&Combat.ordinaryMovementMob(a)&&!StockCastOwnership.blocksAci(a)
            &&!NativeOrigins.changing(a)&&!NativeOrigins.changing(t)&&!SerpentLance.summoned(a)&&!SerpentLance.summoned(t)
            &&NativeOwnership.confirmedUnowned(a)&&NativeOwnership.confirmedUnowned(t)&&NativeOwnership.singleOwnerLane(a,t,null)
            &&!t.fireImmune()&&t instanceof ScopedFlameBurn.CounterHook&&t instanceof ScopedFlameBurn.RelayHook
            &&!w.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)&&w.getNearestPlayer(a,48)==null&&w.getNearestPlayer(t,48)==null;
    }
    private static boolean shape(GoblinEntity a,SkillStorage b,ManasSkillInstance i,int preset){
        if(b==null||b.getOwner()!=a||SkillAPI.getSkillsFrom(a)!=b||i==null||i.getOwningStorage()!=b||b.getSkill(ID).orElse(null)!=i
            ||!ID.equals(i.getSkillId())||i.getModes()!=1||i.getParentSkill()!=null||!(i instanceof ScopedMeleeMitigation.BitWoven)
            ||!(i.getSkill() instanceof Woven)||!TYPE.equals(i.getSkill().getClass().getName())||!(i.getSkill() instanceof TensuraSkill k)
            ||i.isTemporarySkill()||i.isSubInstance()||i.shouldRemove()||!Double.isFinite(i.getMastery())||i.getMastery()<0D
            ||!i.isMastered(a)||!i.canInteractSkill(a)||!i.canBeToggled(a)||i.onCoolDown(0)
            ||k.getMagiculeCost(a,i,0)!=0D||k.getAuraCost(a,i,0)!=0D||!b.getHeldSkills().isEmpty()||!NativeConfig.exact())return false;
        var s=TensuraStorages.getAbilityFrom(a);
        return s!=null&&s.getActivePreset()==preset&&!s.isAbilityInActivePreset(i.getSkill());
    }
    public static boolean contact(Mob actor,Entity target,DamageSource damage,float raw,BooleanSupplier stock){
        if(!enabled()||ROOT.get()!=null||actor.getClass()!=GoblinEntity.class||target==null||target.getClass()!=Zombie.class
            ||!(actor instanceof GoblinEntity a)||!(target instanceof Zombie t)||!(a.level() instanceof ServerLevel w)
            ||!Float.isFinite(raw)||raw<=0F||raw>16F||!source(a,damage)||!stable(a,t,w)||a.distanceToSqr(t)>16D
            ||!a.onGround()||!t.onGround()||a.isInLiquid()||t.isInLiquid()||a.isUsingItem()||a.isSleeping()||a.isShiftKeyDown()
            ||!a.getMainHandItem().isEmpty()||!a.getOffhandItem().isEmpty()||!Combat.eligibleBaseDelayedAttack(a,t)
            ||t.getAbsorptionAmount()!=0F||t.getHealth()<=raw||t.getRemainingFireTicks()!=0||!ScopedFlameBurn.vacant(t))
            return stock.getAsBoolean();
        var book=SkillAPI.getSkillsFrom(a);var s=TensuraStorages.getAbilityFrom(a);
        var i=book==null?null:book.getSkill(ID).orElse(null);
        if(s==null||i==null||i.isToggled())return stock.getAsBoolean();
        var b=new BurnOwner(a,t,w,book,i,s.getActivePreset());
        if(!b.live())return stock.getAsBoolean();
        var c=new Contact(b,damage,raw);ROOT.set(c);
        try{
            boolean hit=stock.getAsBoolean(); // the original engine call, never a replay
            if(hit&&c.posted&&c.nativeSetter!=null&&c.lease!=null&&!c.lease.foreign&&!c.lease.bit&&c.untouched()
                &&b.live()&&t.getHealth()==c.witness&&t.getAbsorptionAmount()==0F){
                var invoke=c.nativeSetter;c.nativeSetter=null;c.writing=true;
                try{ScopedFlameBurn.nativeIgnition(b,t,FIRE,b::live,invoke);}
                finally{c.writing=false;}
            }
            return hit;
        }finally{
            if(c.lease!=null)BITS.remove(i,c.lease);
            ROOT.remove();
        }
    }
    // Same container identity across NeoForge pre/post; only the original registry walk is inside this window.
    public static float pre(LivingEntity t,DamageContainer d,Supplier<Float> stock){
        var c=ROOT.get();
        if(c==null||c.b.t!=t||c.source!=d.getSource())return stock.get();
        if(c.d!=null){c.foreign=true;return stock.get();}
        c.d=d;c.hp=t.getHealth();c.pre=true;
        try{
            float answer=stock.get();
            if(c.hp==t.getHealth()&&Float.isFinite(answer)&&answer>0F&&answer<=c.raw&&answer<c.hp
                &&t.getAbsorptionAmount()==0F)c.approved=answer;
            return answer;
        }finally{c.pre=false;}
    }
    public static void post(LivingEntity t,DamageContainer d,Runnable stock){
        var c=ROOT.get();
        if(c==null||c.b.t!=t||c.d!=d||c.source!=d.getSource()){stock.run();return;}
        float hp=t.getHealth(),nativeDamage=d.getNewDamage();
        boolean actual=!c.posted&&c.approved>0F&&nativeDamage==c.approved&&hp==c.hp-nativeDamage&&hp>0F;
        stock.run();
        if(actual&&t.isAlive()&&t.getHealth()==hp&&t.getAbsorptionAmount()==0F&&c.untouched()){
            c.posted=true;c.witness=hp;
        }
    }
    public static boolean learned(ManasSkillInstance i,LivingEntity a,LivingEntity t,DamageSource d,Changeable<Float> box,BooleanSupplier stock){
        var c=ROOT.get();
        if(c==null||!c.pre||c.lease!=null||c.b.i!=i||c.b.a!=a||c.b.t!=t||c.source!=d
            ||box==null||box.get()==null||!Float.isFinite(box.get())||box.get()<=0F||box.get()>c.raw
            ||!c.untouched()||!c.b.live()||!i.canActivateSkill(a,0))return stock.getAsBoolean();
        var f=new Loan(c,box,box.get());c.lease=f;
        try{
            boolean accepted=ExtraToggles.change(c.b.a,c.b.book,i,true,()->{
                if(!c.pre||!c.untouched()||!c.b.live()||!i.canActivateSkill(a,0)
                    ||box.get()==null||box.get().floatValue()!=f.v||BITS.containsKey(i))return false;
                BITS.put(i,f);f.arm=1;return true;
            });
            if(!accepted||!f.owns()||!c.untouched())return stock.getAsBoolean();
            f.running=true;
            return stock.getAsBoolean(); // one stock learned callback, already invoked by Manas
        }finally{
            f.running=false;
            if(f.owns()&&!ExtraToggles.change(c.b.a,c.b.book,i,false,()->{
                if(!f.owns())return false;f.arm=2;return true;
            })&&f.owns()){
                // Spark's inherited OFF callback is empty. Restore only the unchanged exact field write we borrowed.
                f.arm=2;i.setToggled(false);c.b.book.checkAndMarkDirty(i);
            }
        }
    }
    public static boolean provider(ManasSkillInstance i,LivingEntity a,LivingEntity t,DamageSource d,Changeable<Float> box,BooleanSupplier stock){
        var f=BITS.get(i);
        if(f==null||!f.bit||f.foreign)return stock.getAsBoolean();
        var c=f.c;
        if(!f.running||f.entered||!f.owns()||!c.pre||!c.untouched()||c.b.a!=a||c.b.t!=t||c.source!=d
            ||f.amount!=box||box.get()==null||box.get().floatValue()!=f.v
            ||!stable(c.b.a,c.b.t,c.b.w)||!shape(c.b.a,c.b.book,i,c.b.preset))return true;
        f.entered=true;return stock.getAsBoolean();
    }
    public static void fire(ManasSkillInstance i,LivingEntity a,LivingEntity t,DamageSource d,Changeable<Float> box,int ticks,Runnable stock){
        var f=BITS.get(i);
        if(f==null||!f.bit||f.foreign){stock.run();return;}
        var c=f.c;
        if(!f.running||!f.entered||!f.owns()||!c.pre||!c.untouched()||c.b.a!=a||c.b.t!=t||c.source!=d
            ||f.amount!=box||box.get()==null||box.get().floatValue()!=f.v||ticks!=FIRE||c.nativeSetter!=null)return;
        c.nativeSetter=stock; // one original native setter, not a new ignition or re-execution of the provider
    }
    static void observeFire(Entity t,int ticks,boolean load){
        var c=ROOT.get();if(c==null||c.b.t!=t)return;
        if(c.writing&&!c.writeWitness&&!load&&ticks==FIRE){c.writeWitness=true;return;}
        c.foreign=true;
    }
    public static void nativeBit(ManasSkillInstance i,boolean on,boolean setter,Runnable stock){
        var f=BITS.get(i);if(f==null){stock.run();return;}
        if(setter&&ROOT.get()==f.c&&!f.foreign&&f.arm==(on?1:2)){
            f.arm=0;
            if(on){if(i.isToggled()){f.foreign=true;f.bit=false;return;}f.bit=true;}
            stock.run();if(!on)f.bit=false;return;
        }
        f.foreign=true;f.bit=false;stock.run();
    }
    public static boolean saveBit(ManasSkillInstance i,String k,boolean raw){
        var f=BITS.get(i);
        return "Toggled".equals(k)&&f!=null&&f.bit&&!f.foreign?false:raw;
    }
    static void target(LivingChangeTargetEvent e){
        if(e.isCanceled()||!(e.getEntity().level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        var c=ROOT.get();
        if(c!=null&&c.b.affected(e.getEntity(),e.getNewAboutToBeSetTarget()))c.revoked=true;
        ScopedFlameBurn.revokeSpark(e.getEntity(),e.getNewAboutToBeSetTarget());
    }
    static void leave(EntityLeaveLevelEvent e){
        if(!(e.getLevel() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        var c=ROOT.get();if(c!=null&&c.b.affected(e.getEntity(),null))c.revoked=true;
        ScopedFlameBurn.revokeSpark(e.getEntity(),null);
    }
    private ScopedMysticSpark(){}
}
