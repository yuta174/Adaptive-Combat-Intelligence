package dev.tensura.aci;

import com.github.hvnbael.trnightmare.ability.magic.blood.BloodRite;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.manascore.skill.impl.SkillStorage;
import io.github.manasmods.tensura.ability.TensuraSkill;
import io.github.manasmods.tensura.ability.SkillUtils;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.storage.effect.EffectStorage;
import io.github.manasmods.tensura.storage.ep.ExistenceStorage;
import io.github.manasmods.tensura.storage.ep.IExistence;
import java.lang.ref.WeakReference;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/** Exact unmastered Starlight Life Returns, one real Manas healing pulse; no revival. */
public final class ScopedLifeReturns {
    public interface Provider {}
    public static final String IMPL="com.github.propheticeclipse.tensurastarlight.ability.skill.unique.LifeReturnsSkill";
    private static final String PIN="7dd4342d931daeec3befcc0cdfdf354bdc4b7b73171b124d7b0196d8e055fdee";
    private static final ResourceLocation ID=ResourceLocation.parse("trstarlight:life_returns");
    private static final double MP=100D, SHP=1D;
    private static final float HP=5F;
    private static final class Pinned {
        static final boolean OK=VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()
            &&OfflinePackProjectileProfile.matchesManifest("/aci/profiles/skeleton-250.sha256",68)&&addons();
        static boolean addons(){
            try{return NightmareDiscovery.hasDigest("trstarlight",PIN)
                &&NightmareDiscovery.hasDigest("trnightmare","46b7164fdbbc01e3261d85f8fd967133ae0f9ac3aa4bb1e479c797ae85db0fd0");}
            catch(java.io.IOException|java.security.GeneralSecurityException|RuntimeException|LinkageError absent){return false;}
        }
    }
    private static final Map<GoblinEntity,Wound> WOUNDS=new WeakHashMap<>();
    private record Wound(WeakReference<Zombie> foe,ServerLevel world,long at) {}
    private record Pass(GoblinEntity a,SkillStorage b) {}
    private static final ThreadLocal<Pass> PASS=new ThreadLocal<>();
    private static final ThreadLocal<Frame> RUN=new ThreadLocal<>();
    private static final ThreadLocal<Frame> HEAL=new ThreadLocal<>();
    private static final class Declined extends RuntimeException {
        Declined(){super(null,null,false,false);}
    }
    private static final class Frame {
        final GoblinEntity a;final Zombie t;final Wound w;final ManasSkillInstance i;final SkillStorage b;
        final IExistence ep;final float before,max,severance;
        final double spirit,spiritMax,magic,aura;
        Boolean expect;
        boolean borrowed,foreign,revoked,body,inside,charging,paid,nativeOut,healCall,entered,event,writes,mastery;
        float approved,value;
        Runnable lateHp;
        Frame(GoblinEntity a,Zombie t,Wound w,ManasSkillInstance i,SkillStorage b,IExistence ep){
            this.a=a;this.t=t;this.w=w;this.i=i;this.b=b;this.ep=ep;
            before=a.getHealth();max=a.getMaxHealth();severance=EffectStorage.getSeveranceMaxHealth(a);
            spirit=ep.getSpiritualHealth();spiritMax=a.getAttributeValue(TensuraAttributes.MAX_SPIRITUAL_HEALTH);
            magic=ep.getMagicule();aura=ep.getAura();
        }
        boolean exact(){return SkillAPI.getSkillsFrom(a)==b&&b.getSkill(ID).orElse(null)==i;}
        boolean owns(){return RUN.get()==this&&borrowed&&!foreign&&exact()&&i.isToggled();}
        boolean health(){
            return a.getHealth()==before&&a.getMaxHealth()==max&&EffectStorage.getSeveranceMaxHealth(a)==severance
                &&TensuraStorages.getExistenceFrom(a)==ep&&ep.getSpiritualHealth()==spirit
                &&a.getAttributeValue(TensuraAttributes.MAX_SPIRITUAL_HEALTH)==spiritMax;
        }
        boolean context(){
            return !revoked&&!foreign&&WOUNDS.get(a)==w&&scope(a,t,w,i,b)&&health()&&ep.getAura()==aura;
        }
        boolean beforePay(){return context()&&ep.getMagicule()==magic;}
        boolean afterPay(){return paid&&owns()&&context()&&ep.getMagicule()==magic-MP;}
    }
    private static boolean enabled(){
        return Settings.enabled&&Settings.verifiedDefaults&&!Settings.legacyNativeAdapters&&Settings.scopedLifeReturns&&Pinned.OK;
    }
    private static boolean shape(GoblinEntity a,ManasSkillInstance i,SkillStorage b){
        if(i==null||!ID.equals(i.getSkillId())||i.getModes()!=1||!IMPL.equals(i.getSkill().getClass().getName())
            ||!(i.getSkill() instanceof TensuraSkill k)||!(k instanceof Provider)||i.isTemporarySkill()||i.isSubInstance()
            ||i.shouldRemove()||!Double.isFinite(i.getMastery())||i.getMastery()<0D||i.isMastered(a)
            ||!i.canInteractSkill(a)||!i.canBeToggled(a)||!i.canActivateSkill(a,0)||i.getCoolDown(0)>1000
            ||k.getAuraCost(a,i,0)!=0D||k.getMagiculeCost(a,i,0)!=MP||!b.getHeldSkills().isEmpty()
            ||b.getLearnedSkills().stream().anyMatch(x->x!=i&&x.isToggled()))return false;
        try{
            var field=k.getClass().getDeclaredField("CONFIG");if(!field.trySetAccessible())return false;
            var c=field.get(null);if(c==null)return false;var cl=c.getClass();
            return cl.getField("regenMPCostUnmastered").getInt(c)==(int)MP
                &&cl.getField("regenHPAmountUnmastered").getInt(c)==(int)HP
                &&cl.getField("regenSHPAmountUnmastered").getInt(c)==(int)SHP;
        }catch(ReflectiveOperationException|RuntimeException denied){return false;}
    }
    private static boolean scope(GoblinEntity a,Zombie t,Wound rec,ManasSkillInstance i,SkillStorage b){
        var w=rec.world();
        if(!enabled()||a.getClass()!=GoblinEntity.class||t.getClass()!=Zombie.class||!w.getServer().isSameThread()
            ||a.level()!=w||t.level()!=w||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t
            ||!a.isAlive()||!t.isAlive()||a.isRemoved()||t.isRemoved()||a.isBaby()||t.isBaby()||a.isNoAi()||t.isNoAi()
            ||a.isVehicle()||t.isVehicle()||a.isPassenger()||t.isPassenger()||a.hasInfiniteMaterials()
            ||a.isShiftKeyDown()||a.isUsingItem()||a.isSleeping()||a.isInLiquid()||t.isInLiquid()||!a.onGround()||!t.onGround()
            ||a.getTarget()!=t||t.getTarget()!=a||a.distanceToSqr(t)>36D||!a.hasLineOfSight(t)
            ||!Combat.eligibleBaseDelayedAttack(a,t)||!Combat.ordinaryMovementMob(a)
            ||w.getNearestPlayer(a,48)!=null||w.getNearestPlayer(t,48)!=null
            ||NativeOrigins.changing(a)||NativeOrigins.changing(t)||SerpentLance.summoned(a)||SerpentLance.summoned(t)
            ||StockCastOwnership.blocksAci(a)||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)
            ||!NativeOwnership.singleOwnerLane(a,t,null)||!a.getActiveEffects().isEmpty()
            ||SkillUtils.shouldCancelHealing(a)||BloodRite.pacted(a)
            ||w.getGameTime()<rec.at()||w.getGameTime()-rec.at()>100L||SkillAPI.getSkillsFrom(a)!=b
            ||b.getSkill(ID).orElse(null)!=i||!shape(a,i,b))return false;
        var slots=TensuraStorages.getAbilityFrom(a);
        return slots!=null&&b.getHeldSkills().isEmpty()&&!slots.isAbilityInActivePreset(i.getSkill());
    }
    private static boolean headroom(Frame f){
        return Float.isFinite(f.before)&&Float.isFinite(f.max)&&Float.isFinite(f.severance)&&f.before>0F
            &&f.before<f.max&&f.max==f.severance&&Double.isFinite(f.spirit)&&Double.isFinite(f.spiritMax)
            &&f.spirit>=0D&&f.spirit+SHP>f.spirit&&f.spirit+SHP<=f.spiritMax
            &&Double.isFinite(f.magic)&&Double.isFinite(f.aura)&&f.magic>=MP&&f.magic-MP<f.magic&&f.aura>=0D;
    }
    static void wound(LivingDamageEvent.Post e){
        if(!enabled()||!(e.getEntity() instanceof GoblinEntity a)||a.getClass()!=GoblinEntity.class
            ||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()
            ||!(e.getSource().getEntity() instanceof Zombie t)||t.getClass()!=Zombie.class||e.getSource().getDirectEntity()!=t
            ||!e.getSource().is(DamageTypes.MOB_ATTACK)||!Float.isFinite(e.getNewDamage())||e.getNewDamage()<=0F
            ||e.getNewDamage()>12F||!a.isAlive()||a.getTarget()!=t||t.getTarget()!=a)return;
        var b=SkillAPI.getSkillsFrom(a);
        var i=b==null?null:b.getSkill(ID).orElse(null);
        if(i!=null&&!i.isToggled())WOUNDS.put(a,new Wound(new WeakReference<>(t),w,w.getGameTime()));
        var run=RUN.get();if(run!=null&&run.a==a)run.revoked=true;
    }
    static void target(LivingChangeTargetEvent e){
        if(e.isCanceled()||!(e.getEntity().level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        WOUNDS.entrySet().removeIf(x->x.getValue().world()==w&&
            (e.getEntity()==x.getKey()&&e.getNewAboutToBeSetTarget()!=x.getValue().foe().get()
             ||e.getEntity()==x.getValue().foe().get()&&e.getNewAboutToBeSetTarget()!=x.getKey()));
    }
    static void leave(EntityLeaveLevelEvent e){
        if(!(e.getLevel() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        WOUNDS.entrySet().removeIf(x->x.getValue().world()==w&&(e.getEntity()==x.getKey()||e.getEntity()==x.getValue().foe().get()));
    }
    static void stopped(ServerStoppedEvent e){WOUNDS.entrySet().removeIf(x->x.getValue().world().getServer()==e.getServer());}
    public static void cycle(LivingEntity ent,Skills storage,Runnable stock){
        var enclosing=PASS.get();
        if(enclosing!=null){if(enclosing.a()!=ent)stock.run();return;}
        if(!enabled()||!(ent instanceof GoblinEntity a)||a.getClass()!=GoblinEntity.class
            ||!(storage instanceof SkillStorage b)||!(a.level() instanceof ServerLevel w)
            ||!w.getServer().isSameThread()||w.getServer().getTickCount()%100!=0||!WOUNDS.containsKey(a)){
            stock.run();return;
        }
        PASS.set(new Pass(a,b));
        try{stock.run();}
        finally{
            try{
                // canTick or genuine SKILL_PRE_TICK can reject the candidate before onTick.
                var f=RUN.get();if(f!=null&&f.a==a)finish(f);
            }finally{PASS.remove();}
        }
    }
    public static boolean canTick(ManasSkillInstance i,LivingEntity ent,BooleanSupplier stock){
        var pass=PASS.get();
        if(pass==null||pass.a()!=ent||RUN.get()!=null||!ID.equals(i.getSkillId())||i.isToggled())
            return stock.getAsBoolean();
        var a=pass.a();var b=pass.b();
        var rec=WOUNDS.get(a);var t=rec==null?null:rec.foe().get();
        if(t==null||!scope(a,t,rec,i,b))return stock.getAsBoolean();
        var ep=TensuraStorages.getExistenceFrom(a);
        if(ep==null||ep.getClass()!=ExistenceStorage.class)return stock.getAsBoolean();
        var f=new Frame(a,t,rec,i,b,ep);
        if(!headroom(f)||!f.beforePay())return stock.getAsBoolean();
        // Stock filters through this exact canTick check before posting the ordinary PRE callback.
        // Arm only here so LifeReturns.canTick sees an actual native toggle, not a forged result.
        RUN.set(f);boolean keep=false;
        try{
            if(ExtraToggles.change(a,b,i,true,()->{
                if(!f.beforePay()||i.isToggled())return false;
                f.expect=true;return true;
            })&&f.owns()&&f.beforePay()){
                keep=stock.getAsBoolean();
                return keep;
            }
        }finally{if(!keep)finish(f);}
        return stock.getAsBoolean(); // Unrelated existing native/manual state may still qualify.
    }
    public static void scheduled(ManasSkillInstance i,LivingEntity ent,Runnable stock){
        var f=RUN.get();
        if(f==null||f.i!=i||f.a!=ent){stock.run();return;}
        if(f.body||f.inside)return;
        try{
            if(f.owns()&&f.beforePay()){
                f.body=true;
                stock.run();
            }
        }catch(Declined ignored){/* A cancelled scope must not enter the native low-resource path. */}
        finally{
            if(f.body)WOUNDS.remove(f.a,f.w);
            finish(f);
        }
    }
    public static void nativeBody(ManasSkillInstance i,LivingEntity ent,Runnable stock){
        var f=RUN.get();
        if(f==null||f.i!=i||f.a!=ent){stock.run();return;}
        if(!f.body||f.inside||!f.owns()||!f.beforePay())return;
        f.inside=true;
        try{stock.run();}finally{f.inside=false;}
    }
    private static void finish(Frame f){
        try{off(f);}finally{if(RUN.get()==f)RUN.remove();}
    }
    private static void off(Frame f){
        if(!f.owns())return;
        if(!ExtraToggles.change(f.a,f.b,f.i,false,()->{
            if(!f.owns())return false;f.expect=false;return true;
        })&&f.owns()){
            // ON was borrowed for this callback only. A reentrant external write invalidates owns().
            f.expect=false;f.i.setToggled(false);f.b.checkAndMarkDirty(f.i);
        }
    }
    public static void setter(ManasSkillInstance i,boolean desired){
        var f=RUN.get();if(f==null||f.i!=i)return;
        if(!f.foreign&&f.expect!=null&&f.expect==desired){f.expect=null;f.borrowed=desired;return;}
        f.expect=null;f.borrowed=false;f.foreign=true;
    }
    public static void restored(ManasSkillInstance i){
        var f=RUN.get();if(f!=null&&f.i==i){f.expect=null;f.borrowed=false;f.foreign=true;}
    }
    public static boolean serialized(ManasSkillInstance i,String key,boolean b){
        var f=RUN.get();
        return b&&(f==null||f.i!=i||!f.borrowed||f.foreign||!"Toggled".equals(key));
    }
    public static boolean cost(LivingEntity a,ManasSkillInstance i,int mode,float scale,BooleanSupplier stock){
        var f=RUN.get();if(f==null||f.i!=i||f.a!=a)return stock.getAsBoolean();
        if(!f.owns()||!f.beforePay()||f.charging||mode!=0||scale!=1F)throw new Declined();
        f.charging=true;
        f.nativeOut=stock.getAsBoolean();
        if(f.nativeOut)return true; // Preserve the provider's real automatic OFF.
        f.paid=true;
        if(!f.afterPay())throw new Declined();
        return false;
    }
    public static void nativeOff(ManasSkillInstance i,boolean desired,Runnable stock){
        var f=RUN.get();if(f==null||f.i!=i){stock.run();return;}
        if(desired||!f.nativeOut||!f.owns())throw new Declined();
        f.expect=false;stock.run();
    }
    public static void providerHeal(LivingEntity a,float amount,Runnable stock){
        var f=RUN.get();if(f==null||f.a!=a){stock.run();return;}
        if(f.healCall||HEAL.get()!=null||!f.afterPay()||amount!=HP)return;
        f.healCall=true;HEAL.set(f);
        try{stock.run();}finally{HEAL.remove();}
    }
    public static void enterHeal(LivingEntity a,float amount,Runnable stock){
        var f=HEAL.get();if(f==null||f.a!=a){stock.run();return;}
        if(f.entered){HEAL.remove();try{stock.run();}finally{HEAL.set(f);}return;}
        if(amount!=HP||!f.afterPay())return;
        f.entered=true;stock.run();
    }
    public static float event(LivingEntity a,float amount,Supplier<Float> stock){
        var f=HEAL.get();if(f==null||f.a!=a)return stock.get();
        if(!f.entered||f.event||amount!=HP||!f.afterPay())return 0F;
        f.event=true;float approved=stock.get();
        f.approved=f.afterPay()&&Float.isFinite(approved)&&approved>0F&&approved<=HP?approved:0F;
        return f.approved;
    }
    public static boolean mayShareNativeHeal(LivingEntity a){
        var f=HEAL.get();
        return f==null||f.a!=a||f.afterPay(); // After a listener pacts this actor the pinned foreign share is not ours.
    }
    public static void lateHp(LivingEntity a,float value,Runnable stock){
        var f=HEAL.get();if(f==null||f.a!=a){stock.run();return;}
        if(!f.entered||!f.event||f.lateHp!=null||f.approved<=0F||!f.afterPay()
            ||!Float.isFinite(value)||value!=f.before+f.approved||Math.min(value,f.max)<=f.before)return;
        // Capture the actual native LivingEntity.setHealth operation. The next exact provider SHP
        // site is in this same synchronous onTick; commit the pair there, never a substitute heal.
        f.value=value;f.lateHp=stock;
    }
    public static void spirit(LivingEntity a,IExistence holder,double value,Runnable stock){
        var f=RUN.get();if(f==null||f.a!=a){stock.run();return;}
        if(f.writes||f.lateHp==null||!f.afterPay()||holder!=f.ep||value!=f.spirit+SHP
            ||value<=f.spirit||value>f.spiritMax)return;
        var hp=f.lateHp;f.lateHp=null;hp.run(); // Original setter, including stock maximum clamp.
        if(a.getHealth()!=Math.min(f.value,f.max)||a.getHealth()<=f.before)return;
        // v224 pin: inherited HP accessor data update has no dependent callback for exact Goblin;
        // ExistenceStorage.setSpiritualHealth is a plain field assignment with no subscribers.
        stock.run();
        f.writes=holder.getSpiritualHealth()==value;
    }
    public static void mastery(LivingEntity a,ManasSkillInstance i,Runnable stock){
        var f=RUN.get();if(f==null||f.a!=a||f.i!=i){stock.run();return;}
        if(f.writes&&!f.mastery&&f.owns()){f.mastery=true;stock.run();}
    }
    private ScopedLifeReturns(){}
}

