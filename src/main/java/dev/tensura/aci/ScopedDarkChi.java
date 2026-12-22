package dev.tensura.aci;

import com.github.hvnbael.trnightmare.config.ability.skill.NightmareIntrinsicSkillConfig;
import com.github.hvnbael.trnightmare.util.TRNHelper;
import dev.tensura.aci.mixin.ScopedNativePegasusContactFrame;
import io.github.hvnbael.legacytensura.capability.ep.TensuraEPCapability;
import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.skill.api.ManasSkill;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.TensuraSkill;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.damage.TensuraDamageTypes;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import com.github.hvnbael.trnightmare.ability.skill.intrinsic.humansoul.KindnessGuard;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.storage.ability.AbilitySlot;
import io.github.manasmods.tensura.util.EnergyHelper;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;

/** Real paid racial Dark Chi Soul Strike (regular piercing branch only). */
public enum ScopedDarkChi implements AciApi.Adapter {
    INPUT;
    public static final String PROVIDER="com.github.hvnbael.trnightmare.ability.skill.intrinsic.DarkChiRelease";
    private static final ResourceLocation ID=ResourceLocation.parse("trnightmare:dark_chi");
    private static final double RANGE=8D,COST=2000D,THRESHOLD=.30D;
    private static final float FRACTION=1.2F;
    private static final class Pin {static final boolean EXACT=OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11);}
    public interface Woven {}
    static ScopedDarkChi adapter(ManasSkillInstance i){
        return i!=null&&Settings.enabled&&Settings.verifiedDefaults&&Settings.nightmaresMagic&&Settings.scopedDarkChi
            &&!Settings.legacyNativeAdapters&&Pin.EXACT&&StockCastOwnership.pinnedPair()&&ID.equals(i.getSkillId())
            &&i.getModes()==1&&i.getSkill() instanceof Woven&&i.getSkill() instanceof TensuraSkill
            &&PROVIDER.equals(i.getSkill().getClass().getName())?INPUT:null;
    }
    private static boolean quote(Mob a,ManasSkillInstance i){
        try{
            var c=ConfigRegistry.getConfig(NightmareIntrinsicSkillConfig.class).DarkChiRelease;var s=(TensuraSkill)i.getSkill();
            return c.soulStrikeRange==8F&&c.soulStrikeAuraCost==COST&&c.executeEpFraction==THRESHOLD&&c.pierceDamageHealthFraction==FRACTION
                &&c.cooldownTicksNormal==300&&c.cooldownTicksMastered==200&&s.getMagiculeCost(a,i,0)==0D&&s.getAuraCost(a,i,0)==COST;
        }catch(RuntimeException|LinkageError e){return false;}
    }
    private static boolean nonExecute(LivingEntity t){
        double ep=TensuraEPCapability.getEP(t),maximum=EnergyHelper.getMaxEP(t);
        return Double.isFinite(ep)&&Double.isFinite(maximum)&&maximum>0D&&ep>=maximum*THRESHOLD;
    }
    private static boolean pair(Mob a,LivingEntity foe,ManasSkillInstance i){
        if(adapter(i)!=INPUT||a.getClass()!=GoblinEntity.class||!(foe instanceof Warden t)||t.getClass()!=Warden.class
            ||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()||t.level()!=w||w.getEntity(a.getUUID())!=a
            ||w.getEntity(t.getUUID())!=t||!a.isAlive()||!t.isAlive()||a.isRemoved()||t.isRemoved()
            ||a.getTarget()!=t||t.getTarget()!=a||a.isBaby()||a.isNoAi()||t.isNoAi()||a.isInvulnerable()||t.isInvulnerable()
            ||a.isUsingItem()||a.isSleeping()||a.isShiftKeyDown()||a.isPassenger()||a.isVehicle()||t.isPassenger()||t.isVehicle()
            ||a.isInLiquid()||t.isInLiquid()||!a.onGround()||!t.onGround()||a.distanceToSqr(t)>RANGE*RANGE
            ||!a.canAttack(t)||!t.canAttack(a)||StockCastOwnership.blocksAci(a)||NativeOrigins.changing(a)||NativeOrigins.changing(t)
            ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)||!NativeOwnership.singleOwnerLane(a,t,null)
            ||SerpentLance.summoned(a)||SerpentLance.summoned(t)||!Combat.eligibleBaseDelayedAttack(a,t)||!Combat.ordinaryMovementMob(a)
            ||w.getNearestPlayer(a,48)!=null||w.getNearestPlayer(t,48)!=null||!ScopedNuclearProtection.clear(t)
            ||KindnessGuard.isGuarded(t)||!t.getActiveEffects().isEmpty()||t.getMaxHealth()!=500F||!nonExecute(t)
            ||i.isTemporarySkill()||i.isSubInstance()||i.shouldRemove()||i.isToggled()||!Double.isFinite(i.getMastery())
            ||i.getMastery()<0D||!i.canInteractSkill(a)||!i.canBeToggled(a)||!quote(a,i))return false;
        var b=SkillAPI.getSkillsFrom(a);return b!=null&&b.getSkill(ID).orElse(null)==i;
    }
    private static boolean loaded(Mob a,LivingEntity t){
        var w=(ServerLevel)a.level();var eye=a.getEyePosition();var box=new AABB(eye,eye.add(a.getLookAngle().scale(RANGE))).minmax(t.getBoundingBox()).inflate(1D);
        return w.getWorldBorder().isWithinBounds(box)&&w.hasChunksAt(BlockPos.containing(box.minX,box.minY,box.minZ),
            BlockPos.containing(box.maxX,box.maxY,box.maxZ));
    }
    private static boolean ready(Mob a,LivingEntity t,ManasSkillInstance i){
        if(!pair(a,t,i)||i.onCoolDown(0)||!i.canActivateSkill(a,0))return false;
        var v=TensuraStorages.getExistenceFrom(a);
        return v!=null&&Double.isFinite(v.getMagicule())&&Double.isFinite(v.getAura())&&v.getAura()>=COST;
    }
    static boolean aim(Mob a,LivingEntity t,ManasSkillInstance i){
        if(!ready(a,t,i))return false;
        a.lookAt(Anchor.EYES,t.getBoundingBox().getCenter());a.setYHeadRot(a.getYRot());
        return loaded(a,t)&&TRNHelper.getTargetingEntity(a,RANGE,false)==t;
    }
    public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    public int mode(){return 0;}
    public boolean pressed(){return true;}
    public int castTicks(Mob a,ManasSkillInstance i){return 0;}
    public double priority(){return 69D;}
    public double range(Mob a,ManasSkillInstance i){return RANGE;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return ready(a,t,i);}
    private static final class Input {
        final Mob a;
        final LivingEntity t;
        final ManasSkillInstance i;
        final ServerLevel w;
        final int key,preset;
        AbilitySlot slot;
        boolean stored,entered,read,attempted,paid,hurt,settled,revoked;
        DamageSource source;
        Input(Mob a,LivingEntity t,ManasSkillInstance i,int key,int preset){this.a=a;this.t=t;this.i=i;this.key=key;this.preset=preset;w=(ServerLevel)a.level();}
    }
    private static final ThreadLocal<Input> LIVE=new ThreadLocal<>();
    private static final class Declined extends RuntimeException{Declined(){super(null,null,false,false);}}
    private static Input frame(LivingEntity a){var f=LIVE.get();return f!=null&&f.a==a?f:null;}
    private static AbilitySlot slot(Input f){
        var a=TensuraStorages.getAbilityFrom(f.a);
        if(a==null||a.getActivePreset()!=f.preset||!a.isAbilityInActivePreset(f.key,f.i.getSkill(),0))return null;
        var slots=a.getAbilitySlots(f.preset);
        return f.key>=0&&f.key<slots.size()?slots.get(f.key):null;
    }
    private static boolean live(Input f){
        return f.slot!=null&&slot(f)==f.slot&&!f.revoked&&f.a.level()==f.w&&pair(f.a,f.t,f.i)&&loaded(f.a,f.t);
    }
    static boolean press(Mob a,LivingEntity t,ManasSkillInstance i,int key,BooleanSupplier stock){
        if(LIVE.get()!=null||!aim(a,t,i))return false;
        var b=SkillAPI.getSkillsFrom(a);var s=TensuraStorages.getAbilityFrom(a);
        if(b==null||s==null||!b.getHeldSkills().isEmpty())return false;
        var f=new Input(a,t,i,key,s.getActivePreset());f.slot=slot(f);
        if(!live(f))return false;
        LIVE.set(f);
        try{return stock.getAsBoolean()&&f.paid&&f.hurt&&f.settled&&b.getHeldSkills().isEmpty();}
        catch(Declined no){return false;}
        finally{LIVE.remove();}
    }
    public static boolean scoped(LivingEntity a){return frame(a)!=null;}
    public static boolean storage(LivingEntity a,ManasSkillInstance i,int key,int mode,BooleanSupplier stock){
        var f=frame(a);if(f==null)return stock.getAsBoolean();
        if(f.stored||i!=f.i||key!=f.key||mode!=0||!live(f))return false;
        f.stored=true;return stock.getAsBoolean();
    }
    public static boolean activation(ManasSkillInstance i,LivingEntity a,int mode,BooleanSupplier stock){
        var f=frame(a);return (f==null||f.stored&&f.i==i&&mode==0&&live(f))&&stock.getAsBoolean();
    }
    public static boolean omitHold(LivingEntity a,ManasSkill s,int mode){
        var f=frame(a);return f!=null&&f.stored&&f.i.getSkill()==s&&mode==0;
    }
    public static boolean enter(ManasSkillInstance i,LivingEntity a,int key,int mode){
        var f=frame(a);if(f==null)return true;
        if(f.entered||!f.stored||i!=f.i||key!=f.key||mode!=0||!live(f)||!ready(f.a,f.t,i)
            ||!Combat.authorizesDirectPress(f.a,f.t,i,0))return false;
        f.entered=true;return true;
    }
    public static LivingEntity select(LivingEntity a,double range,boolean fluids,Supplier<LivingEntity> stock){
        var f=frame(a);if(f==null)return stock.get();
        if(!f.entered||f.read||range!=RANGE||fluids||!live(f))return null;
        var t=stock.get();return (f.read=t==f.t&&live(f))?t:null;
    }
    public static boolean debit(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier stock){
        var f=frame(a);if(f==null)return stock.getAsBoolean();
        if(!f.read||f.attempted||f.i!=i||mode!=0||!live(f)||!ready(f.a,f.t,i))return true;
        f.attempted=true;var d=TensuraStorages.getExistenceFrom(a);double mp=d.getMagicule(),ap=d.getAura();
        f.paid=!stock.getAsBoolean()&&TensuraStorages.getExistenceFrom(a)==d&&mp==d.getMagicule()&&ap-d.getAura()==COST&&live(f);
        return !f.paid;
    }
    private static boolean validSource(Input f,DamageSource raw){
        return raw!=null&&raw.getEntity()==f.a&&raw.getDirectEntity()==f.a&&raw.is(TensuraDamageTypes.SOUL_CONSUMED)
            &&raw instanceof TensuraDamageSource s&&s.tensura$getAbilityInstance()==null&&s.tensura$getBarrierBypassLevel()==4F;
    }
    public static DamageSource nativeSource(Entity a,Supplier<DamageSource> stock){
        var f=a instanceof LivingEntity l?frame(l):null;
        if(f==null)return stock.get();
        if(!f.paid||f.source!=null||!live(f))throw new Declined();
        var d=stock.get();if(!validSource(f,d)||!live(f))throw new Declined();
        f.source=d;return d;
    }
    public static boolean executeBranch(LivingEntity t,DamageSource d,float amount,LivingEntity a,BooleanSupplier stock){
        if(frame(a)!=null)throw new Declined();
        return stock.getAsBoolean();
    }
    public static boolean hit(LivingEntity t,DamageSource d,float amount,LivingEntity a,BooleanSupplier stock){
        var f=frame(a);if(f==null)return stock.getAsBoolean();
        if(!f.paid||f.hurt||f.t!=t||d!=f.source||!validSource(f,d)||amount!=t.getMaxHealth()*FRACTION||!live(f))throw new Declined();
        f.hurt=true;
        return ScopedNativePegasusContactFrame.external(t,d,f.a,amount,()->LIVE.get()==f&&live(f)&&validSource(f,d),stock);
    }
    public static boolean blocked(DamageSource raw){
        var f=LIVE.get();
        if(f==null||!f.hurt||raw==null||raw!=f.source)return false;
        f.revoked=true;return true;
    }
    public static void cooldown(ManasSkillInstance i,int value,LivingEntity a,Runnable stock){
        var f=frame(a);if(f==null){stock.run();return;}
        if(!f.hurt||f.settled||f.i!=i||slot(f)!=f.slot||value!=(i.isMastered(a)?200:300))throw new Declined();
        // Stock settles a paid strike even when the already selected target genuinely died.
        stock.run();f.settled=i.getCoolDown(0)==value;
    }
    static void leave(EntityLeaveLevelEvent e){
        var f=LIVE.get();if(f!=null&&(e.getEntity()==f.a||e.getEntity()==f.t))f.revoked=true;
    }
    static void target(LivingChangeTargetEvent e){
        var f=LIVE.get();
        if(f!=null&&!e.isCanceled()&&(e.getEntity()==f.a&&e.getNewAboutToBeSetTarget()!=f.t||e.getEntity()==f.t&&e.getNewAboutToBeSetTarget()!=f.a))
            f.revoked=true;
    }
}

