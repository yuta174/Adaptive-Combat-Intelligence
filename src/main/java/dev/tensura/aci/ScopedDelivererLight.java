package dev.tensura.aci;

import com.github.hvnbael.trnightmare.config.ability.skill.DelivererConfig;
import com.github.hvnbael.trnightmare.main.ultimates.AstralLightHelper;
import dev.tensura.aci.mixin.ScopedNativePegasusContactFrame;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.manascore.skill.api.SkillEvents;
import io.github.manasmods.tensura.ability.skill.Skill;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.entity.monster.OrcLordEntity;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.storage.ability.AbilitySlot;
import io.github.manasmods.tensura.storage.ep.IExistence;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

/** Exact untransformed Light across the three Deliverer tiers, including the real attributed hit and native progress. */
public final class ScopedDelivererLight {
    public static final String IMPL="com.github.hvnbael.trnightmare.ability.skill.unique.DelivererSkill";
    private static final ResourceLocation ID=ResourceLocation.parse("trnightmare:deliverer");
    private static final String ULT="com.github.hvnbael.trnightmare.ability.skill.ultimate.";
    public static final String PHAETHON_TYPE=ULT+"PhaethonSkill",PROMETHEUS_TYPE=ULT+"PrometheusSkill";
    private static final ResourceLocation PHAETHON=ResourceLocation.parse("trnightmare:phaethon"),
        PROMETHEUS=ResourceLocation.parse("trnightmare:prometheus");
    private static final double EVOLVED=1.25D;
    private static final String CORE="DelivererCoreflame", COMBAT="DelivererCombatAt";
    private static final int MODE=0, CD=8, CORE_GAIN=2, CAP=15;
    private static final double MP=2000D, RANGE=6D, SPLASH=3.5D;
    public interface Woven {}
    public interface Geometry {
        List<LivingEntity> apply(LivingEntity a,double range);
    }
    private static final class Pins {
        static final boolean EXACT=VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()
            &&OfflinePackProjectileProfile.matchesManifest("/aci/profiles/skeleton-250.sha256",68);
    }
    private static final class Decline extends RuntimeException{Decline(){super(null,null,false,false);}}
    private static final class Frame{
        final OrcLordEntity a;final Warden t;final ServerLevel w;final ManasSkillInstance i;final long at;
        final NativeSlot slot;final AbilitySlot placed;final IExistence energy;final double beforeMP,beforeAura,raw;
        final int core;final Geometry geometry;
        boolean authorized,entered,asking,asked,auraNeutral,paid,cd,cleaving,roster,primary,mark,hitting,reset,called,landed,complete,splash,progress,mastery;
        DamageSource source;
        Frame(OrcLordEntity a,Warden t,ManasSkillInstance i,NativeSlot slot,AbilitySlot placed,IExistence x,Geometry g){
            this.a=a;this.t=t;this.i=i;this.slot=slot;this.placed=placed;energy=x;geometry=g;
            w=(ServerLevel)a.level();at=w.getGameTime();beforeMP=x.getMagicule();beforeAura=x.getAura();
            core=core(i);raw=amount(a,i);
        }
    }
    private static final ThreadLocal<Frame> ACTIVE=new ThreadLocal<>();
    static boolean enabled(){return Settings.enabled&&Settings.verifiedDefaults&&(Settings.scopedDelivererLight||Settings.scopedEvolvedLight)&&!Settings.legacyNativeAdapters&&Pins.EXACT;}
    private static boolean config(){
        var c=DelivererConfig.get();
        return c!=null&&c.lightCost==MP&&c.lightCooldownSeconds==CD&&c.lightMainMin==1.5D&&c.lightMainMax==3.3D
            &&c.lightNearMin==.6D&&c.lightNearMax==1.32D&&c.lightCoreflame==CORE_GAIN&&c.coreflameNeeded==12
            &&c.coreflameOverflow==3&&c.cleaveRange==RANGE&&c.cleaveSplash==SPLASH;
    }
    private static boolean loaded(ServerLevel w,AABB box){
        return w.getWorldBorder().isWithinBounds(box)&&box.minY>=w.getMinBuildHeight()&&box.maxY<w.getMaxBuildHeight()
            &&w.hasChunksAt(BlockPos.containing(box.minX,box.minY,box.minZ),BlockPos.containing(box.maxX,box.maxY,box.maxZ));
    }
    private static boolean room(OrcLordEntity a,Warden t,ServerLevel w){
        var box=a.getBoundingBox().inflate(RANGE).minmax(t.getBoundingBox().inflate(SPLASH)).inflate(.35D);
        return loaded(w,box)&&w.getEntitiesOfClass(LivingEntity.class,box,e->e!=a&&e!=t&&e.isAlive()).isEmpty();
    }
    private static boolean pair(OrcLordEntity a,Warden t,ServerLevel w){
        if(!enabled()||a.getClass()!=OrcLordEntity.class||t.getClass()!=Warden.class||!w.getServer().isSameThread()
            ||a.level()!=w||t.level()!=w||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t
            ||!ScopedNightmareSlotReactions.ordinary(a,t)||!Combat.ordinaryMovementMob(a)||!Combat.eligibleBaseDelayedAttack(a,t)
            ||!a.onGround()||!t.onGround()||a.getPose()!=Pose.STANDING||t.getPose()!=Pose.STANDING||a.isBaby()||t.isBaby()
            ||a.isInLiquid()||t.isInLiquid()||a.isPassenger()||t.isPassenger()||a.isVehicle()||t.isVehicle()
            ||a.isSleeping()||a.isUsingItem()||t.isUsingItem()||a.isShiftKeyDown()||a.hasInfiniteMaterials()||t.hasInfiniteMaterials()
            ||a.isInvulnerable()||t.isInvulnerable()||Combat.operatorDisabled(a)||SpellcraftPriority.blocks(a)||!a.hasLineOfSight(t)
            ||a.distanceToSqr(t)<9D||a.distanceToSqr(t)>25D||a.isWithinMeleeAttackRange(t)
            ||t.getMaxHealth()!=500F||t.getAbsorptionAmount()!=0F||!t.getActiveEffects().isEmpty()
            ||!ScopedNuclearProtection.clear(t)||w.getNearestPlayer(a,64D)!=null||w.getNearestPlayer(t,64D)!=null
            ||AstralLightHelper.hasDirectiveImprint(a)||AstralLightHelper.hasDeepStorage(a)||AstralLightHelper.getDirectiveSlot(a)!=null)return false;
        for(var s:EquipmentSlot.values())if(!t.getItemBySlot(s).isEmpty())return false;
        return true;
    }
    private static int core(ManasSkillInstance i){var n=i.getTag();return n==null?0:n.getInt(CORE);}
    private static boolean base(ManasSkillInstance i){
        var n=i.getTag();return n==null||!n.getBoolean("DelivererFormOn");
    }
    // Select one genuine learned tier. No rolling down to another tier after a rejection.
    private static ManasSkillInstance selected(OrcLordEntity a){
        var b=SkillAPI.getSkillsFrom(a);
        if(b==null||b.getOwner()!=a)return null;
        if(Settings.scopedEvolvedLight){
            var last=b.getSkill(PROMETHEUS).orElse(null);
            if(last!=null)return last;
            var middle=b.getSkill(PHAETHON).orElse(null);
            if(middle!=null)return middle;
        }
        return Settings.scopedDelivererLight?b.getSkill(ID).orElse(null):null;
    }
    private static boolean variant(ManasSkillInstance i,Skill skill){
        String type=skill.getClass().getName();
        if(ID.equals(i.getSkillId()))
            return Settings.scopedDelivererLight&&IMPL.equals(type)&&i.getModes()==3&&skill.getType()==Skill.SkillType.UNIQUE;
        if(!Settings.scopedEvolvedLight||skill.getType()!=Skill.SkillType.ULTIMATE||
                DelivererConfig.get().evolvedDamageMultiplier!=EVOLVED)return false;
        return (PHAETHON.equals(i.getSkillId())&&PHAETHON_TYPE.equals(type)&&i.getModes()==4)
            ||(PROMETHEUS.equals(i.getSkillId())&&PROMETHEUS_TYPE.equals(type)&&i.getModes()==6);
    }
    // DelivererCombat.hit scales after cleave selection, immediately before ChromasCombat.hit.
    private static double damage(ManasSkillInstance i,double raw){return ID.equals(i.getSkillId())?raw:raw*EVOLVED;}
    private static boolean learned(OrcLordEntity a,ManasSkillInstance i){
        if(i==null||!(i.getSkill() instanceof Woven)
            ||!(i.getSkill() instanceof Skill s)||!variant(i,s)||!base(i)||i.isToggled()||i.isTemporarySkill()||i.isSubInstance()
            ||i.getParentSkill()!=null||i.shouldRemove()||!Double.isFinite(i.getMastery())||i.getMastery()<0D||!i.canInteractSkill(a)
            ||!s.canLearnSkill(i,a)||s.getMagiculeCost(a,i,MODE)!=MP||s.getAuraCost(a,i,MODE)!=0D)return false;
        var b=SkillAPI.getSkillsFrom(a);
        return b!=null&&b==i.getOwningStorage()&&b.getOwner()==a&&selected(a)==i&&b.getSkill(i.getSkillId()).orElse(null)==i&&b.getHeldSkills().isEmpty();
    }
    private static double amount(OrcLordEntity a,ManasSkillInstance i){
        double scale=i.isMastered(a)?3.3D:1.5D+(3.3D-1.5D)*Math.max(0D,Math.min(1D,i.getMastery()/Math.max(1,i.getMaxMastery())));
        return a.getAttributeValue(Attributes.ATTACK_DAMAGE)*scale;
    }
    private static boolean exactRoster(OrcLordEntity a,Warden t,Geometry nativeGeometry){
        var list=nativeGeometry.apply(a,RANGE);return list.size()==1&&list.getFirst()==t;
    }
    private static boolean ready(Frame f){
        return live(f)&&!f.i.onCoolDown(MODE)&&f.i.canActivateSkill(f.a,MODE)&&f.t.invulnerableTime==0
            &&room(f.a,f.t,f.w)&&exactRoster(f.a,f.t,f.geometry)&&f.energy.getMagicule()==f.beforeMP
            &&f.energy.getAura()==f.beforeAura&&core(f.i)==f.core&&amount(f.a,f.i)==f.raw;
    }
    private static boolean slot(Frame f){
        var s=TensuraStorages.getAbilityFrom(f.a);
        if(s==null||s.getActivePreset()!=f.slot.preset())return false;
        var p=s.getAbilitySlots(f.slot.preset());int k=f.slot.index();
        return k>=0&&k<p.size()&&p.get(k)==f.placed&&s.isAbilityInActivePreset(k,f.i.getSkill(),MODE);
    }
    private static boolean live(Frame f){
        return ACTIVE.get()==f&&f.w.getGameTime()==f.at&&slot(f)&&pair(f.a,f.t,f.w)&&config()
            &&learned(f.a,f.i)&&TensuraStorages.getExistenceFrom(f.a)==f.energy;
    }
    static void tick(Mob actor,Geometry nativeGeometry){
        if(!enabled()||ACTIVE.get()!=null||!(actor instanceof OrcLordEntity a)||!(a.level() instanceof ServerLevel w)
            ||!w.getServer().isSameThread()||!(a.getTarget() instanceof Warden t)||(a.tickCount+a.getId())%13!=0
            ||!pair(a,t,w)||!config()||t.invulnerableTime!=0)return;
        var i=selected(a);
        var s=TensuraStorages.getAbilityFrom(a);var e=TensuraStorages.getExistenceFrom(a);
        if(!learned(a,i)||i.onCoolDown(MODE)||!i.canActivateSkill(a,MODE)||s==null||s.isAbilityInActivePreset(i.getSkill())
            ||e==null||!Double.isFinite(e.getMagicule())||e.getMagicule()<MP||!Double.isFinite(e.getAura())||e.getAura()<0D
            ||core(i)<0||core(i)>CAP||!room(a,t,w))return;
        double raw=damage(i,amount(a,i));
        if(!Double.isFinite(raw)||raw<=0D||raw>160D||!Float.isFinite(t.getHealth())||t.getHealth()<=raw+1D)return;
        var plan=NativeSlot.choose(a,i,MODE,true);
        if(plan==null||!plan.temporary()||plan.original().getSkill()!=null)return;
        a.lookAt(Anchor.EYES,t.getBoundingBox().getCenter());a.setYHeadRot(a.getYRot());
        try{
            plan.perform(a,i,MODE,()->{
                var now=TensuraStorages.getAbilityFrom(a);int key=plan.index();
                if(now==null||now.getActivePreset()!=plan.preset())return false;
                var p=now.getAbilitySlots(plan.preset());if(key<0||key>=p.size())return false;
                var f=new Frame(a,t,i,plan,p.get(key),e,nativeGeometry);ACTIVE.set(f);
                try{
                    if(damage(i,f.raw)!=raw||!ready(f))return false;
                    var q=Changeable.of(i);
                    if(SkillEvents.ACTIVATE_SKILL.invoker().activateSkill(q,a,key,MODE).isFalse()||q.get()!=i||!ready(f))return false;
                    f.authorized=true;i.onPressed(a,key,MODE);
                    boolean complete=f.paid&&f.cd&&f.roster&&f.primary&&f.mark&&f.reset&&f.called&&f.landed&&f.splash
                        &&f.complete&&f.progress&&f.mastery&&f.i.getCoolDown(MODE)==CD&&core(i)==Math.min(CAP,f.core+CORE_GAIN);
                    if(complete)Combat.directOutcome(a,t,i.getSkillId(),true);
                    return complete;
                }finally{ACTIVE.remove();}
            });
        }catch(Decline retained){/* Native payment/cooldown already written is retained. */}
    }
    private static Frame frame(LivingEntity a){var f=ACTIVE.get();return f!=null&&a==f.a?f:null;}
    private static Frame frame(ManasSkillInstance i,LivingEntity a){var f=frame(a);return f!=null&&i==f.i?f:null;}
    public static void press(ManasSkillInstance i,LivingEntity a,int key,int mode,Runnable stock){
        var f=frame(i,a);if(f==null){stock.run();return;}
        if(f.authorized&&!f.entered&&mode==MODE&&key==f.slot.index()&&ready(f)){f.entered=true;stock.run();}
    }
    public static boolean charge(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier stock){
        var f=frame(i,a);if(f==null)return stock.getAsBoolean();
        if(!f.entered||f.asked||mode!=MODE||!ready(f))return true;
        f.asked=true;f.asking=true;
        try{return stock.getAsBoolean()||!f.paid||f.energy.getMagicule()!=f.beforeMP-MP||f.energy.getAura()!=f.beforeAura;}
        catch(Decline refused){return true;}
        finally{f.asking=false;}
    }
    public static void debit(LivingEntity a,IExistence e,double value,boolean mp,double aura,double cost,Runnable stock){
        var f=frame(a);if(f==null||!f.asking){stock.run();return;}
        if(!ready(f)||e!=f.energy||cost!=MP||aura!=0D)throw new Decline();
        if(mp){
            if(f.paid||!f.auraNeutral||value!=f.beforeMP-MP)throw new Decline();
            stock.run();f.paid=e.getMagicule()==value;
        }else{
            if(f.auraNeutral||value!=f.beforeAura)throw new Decline();
            stock.run();f.auraNeutral=e.getAura()==value;
        }
    }
    public static void cooldown(ManasSkillInstance i,int seconds,int mode,LivingEntity a,Runnable stock){
        var f=frame(i,a);if(f==null){stock.run();return;}
        if(!f.paid||f.cd||mode!=MODE||seconds!=CD||!live(f))throw new Decline();
        stock.run();f.cd=i.getCoolDown(mode)==CD;
    }
    public static boolean cleave(ManasSkillInstance i,LivingEntity a,double main,double near,int mode,BooleanSupplier stock){
        var f=frame(i,a);if(f==null)return stock.getAsBoolean();
        if(!f.paid||!f.cd||mode!=MODE||f.cleaving||!live(f)||!room(f.a,f.t,f.w)||main*f.a.getAttributeValue(Attributes.ATTACK_DAMAGE)!=f.raw
            ||!Double.isFinite(near)||near<.6D||near>1.32D||!exactRoster(f.a,f.t,f.geometry))return false;
        f.cleaving=true;
        try{
            boolean done=stock.getAsBoolean();
            f.complete=done&&f.landed&&f.splash;
            return done&&f.landed; // The original landed hit still earns stock progress if a foreign entity appeared after it.
        }finally{f.cleaving=false;}
    }
    public static List<LivingEntity> roster(LivingEntity a,double range,Supplier<List<LivingEntity>> stock){
        var f=frame(a);var list=stock.get();if(f==null||!f.cleaving)return list;
        if(range!=RANGE||f.roster||!live(f)||list.size()!=1||list.getFirst()!=f.t||!room(f.a,f.t,f.w))return List.of();
        f.roster=true;return list;
    }
    public static <T> List<T> splash(Level level,AABB b,LivingEntity a,Supplier<List<T>> stock){
        var f=frame(a);var list=stock.get();if(f==null||!f.cleaving)return list;
        if(level==f.w&&f.primary&&f.called&&list.isEmpty())f.splash=true;
        return List.of(); // A late foreign arrival is never attacked by this exact single-original scope.
    }
    public static boolean first(ManasSkillInstance i,LivingEntity a,LivingEntity t,double d,int mode,BooleanSupplier stock){
        var f=frame(i,a);if(f==null)return stock.getAsBoolean();
        if(!f.paid||!f.cd||!f.cleaving||!f.roster||f.primary||mode!=MODE||t!=f.t||d!=f.raw||!live(f)
            ||!exactRoster(f.a,f.t,f.geometry)||!room(f.a,f.t,f.w)||f.t.invulnerableTime!=0)return false;
        f.primary=true;return stock.getAsBoolean();
    }
    public static void mark(CompoundTag tag,String name,long now,ManasSkillInstance i,LivingEntity a,Runnable stock){
        var f=frame(i,a);if(f==null){stock.run();return;}
        if(!f.primary||!f.paid||f.mark||!live(f)||tag!=i.getTag()||!COMBAT.equals(name)||now!=f.at)throw new Decline();
        stock.run();f.mark=tag.getLong(name)==now;
    }
    public static boolean shared(ManasSkillInstance i,LivingEntity a,LivingEntity t,ResourceKey<DamageType> id,double d,double sp,int m,BooleanSupplier stock){
        var f=frame(i,a);if(f==null)return stock.getAsBoolean();
        if(!f.primary||!f.mark||f.hitting||f.reset||t!=f.t||id!=DamageTypes.MOB_ATTACK||d!=damage(i,f.raw)||sp!=0D||m!=MODE||!live(f))return false;
        f.hitting=true;
        try{return stock.getAsBoolean();}finally{f.hitting=false;}
    }
    public static void iframe(LivingEntity t,int v,ManasSkillInstance i,LivingEntity a,Runnable stock){
        var f=frame(i,a);if(f==null){stock.run();return;}
        if(!f.hitting||f.reset||t!=f.t||v!=0||t.invulnerableTime!=0||!live(f))throw new Decline();
        stock.run();f.reset=true;
    }
    private static boolean source(Frame f,DamageSource s){
        return s instanceof TensuraDamageSource d&&s.is(DamageTypes.MOB_ATTACK)&&s.getEntity()==f.a&&s.getDirectEntity()==f.a
            &&d.tensura$getAbilityInstance()==f.i&&d.tensura$getAbilityMode()==MODE&&d.tensura$getSkillType()==(ID.equals(f.i.getSkillId())?Skill.SkillType.UNIQUE:Skill.SkillType.ULTIMATE);
    }
    private static boolean commit(Frame f,DamageSource d){
        return f.hitting&&f.source==d&&f.mark&&f.paid&&f.cd&&source(f,d)&&live(f);
    }
    public static boolean hurt(LivingEntity t,DamageSource d,float n,ManasSkillInstance i,LivingEntity a,BooleanSupplier stock){
        var f=frame(i,a);if(f==null)return stock.getAsBoolean();
        if(!f.hitting||!f.reset||f.called||t!=f.t||n!=(float)damage(i,f.raw)||!source(f,d)||!live(f)||t.getHealth()<=n+1F)return false;
        f.called=true;f.source=d;float hp=t.getHealth();
        try{
            boolean took=ScopedNativePegasusContactFrame.externalNonlethal(t,d,a,n,()->commit(f,d),stock);
            f.landed=took&&t.getHealth()<hp;
            return took;
        }finally{f.source=null;}
    }
    public static void progress(ManasSkillInstance i,LivingEntity a,int add,Runnable stock){
        var f=frame(i,a);if(f==null){stock.run();return;}
        if(!f.landed||f.progress||!f.mark||add!=CORE_GAIN||core(i)!=f.core||!live(f))throw new Decline();
        stock.run();f.progress=core(i)==Math.min(CAP,f.core+add);
    }
    public static void mastery(ManasSkillInstance i,LivingEntity a,Runnable stock){
        var f=frame(i,a);if(f==null){stock.run();return;}
        if(!f.landed||!f.progress||f.mastery||!live(f))return;
        stock.run();f.mastery=true;
    }
    public static boolean blocked(LivingEntity t,DamageSource d){
        var f=ACTIVE.get();return f!=null&&d!=null&&f.source==d&&(f.t!=t||!commit(f,d));
    }
    private ScopedDelivererLight(){}
}
