package dev.tensura.aci;

import com.github.hvnbael.trnightmare.ability.magic.blood.BloodRite;
import com.github.hvnbael.trnightmare.compat.tensura.LegacySkillHelper;
import dev.tensura.aci.mixin.ScopedNativePegasusContactFrame;
import io.github.manasmods.manascore.skill.api.ManasSkill;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.magic.Magic;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.damage.TensuraDamageTypes;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;

/** Native bite and linked regeneration, excluding the separate lethal resistance-learning branch. */
public enum ScopedDevour implements AciApi.Adapter {
    INPUT;
    private static final String TYPE="com.github.hvnbael.trnightmare.ability.magic.blood.DevourMagic";
    private static final ResourceLocation ID=ResourceLocation.parse("trnightmare:devour");
    private static final int CAST=60,MP=20000,CD=10;
    private static final double REACH=6D;
    private static final float RAW=150F;
    private static final class Pin {static final boolean EXACT=OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11);}
    static ScopedDevour adapter(ManasSkillInstance i){
        return i!=null&&Settings.enabled&&Settings.verifiedDefaults&&Settings.nightmaresMagic&&Settings.scopedDevour
            &&!Settings.legacyNativeAdapters&&Pin.EXACT&&StockCastOwnership.pinnedPair()&&ID.equals(i.getSkillId())
            &&i.getModes()==1&&i.getSkill() instanceof Magic&&TYPE.equals(i.getSkill().getClass().getName())?INPUT:null;
    }
    private static boolean pair(Mob a,LivingEntity t,ManasSkillInstance i){
        if(adapter(i)!=INPUT||!ScopedHaemalCrown.actorShape(a)||t==null||t.getClass()!=Warden.class||!(t instanceof Warden target)
            ||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()||t.level()!=w||w.getEntity(a.getUUID())!=a
            ||w.getEntity(t.getUUID())!=t||a.getTarget()!=t||target.getTarget()!=a||a.isRemoved()||t.isRemoved()
            ||!a.isAlive()||!t.isAlive()||a.isNoAi()||target.isNoAi()||a.isBaby()||a.isUsingItem()||a.isSleeping()||a.isShiftKeyDown()
            ||a.isPassenger()||t.isPassenger()||a.isVehicle()||t.isVehicle()||a.isInvulnerable()||t.isInvulnerable()||!t.isPickable()
            ||a.isInWaterOrBubble()||t.isInWaterOrBubble()||a.isInLava()||t.isInLava()
            ||a.distanceToSqr(t)>REACH*REACH||a.getAbsorptionAmount()!=0F||t.getAbsorptionAmount()!=0F
            ||!a.getActiveEffects().isEmpty()||!t.getActiveEffects().isEmpty()||a.getHealth()<=4F
            ||!Float.isFinite(a.getHealth())||!Float.isFinite(a.getMaxHealth())||!Float.isFinite(t.getHealth())
            ||StockCastOwnership.blocksAci(a)||NativeOrigins.changing(a)||NativeOrigins.changing(target)||SerpentLance.summoned(a)||SerpentLance.summoned(target)
            ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)||!NativeOwnership.singleOwnerLane(a,t,null)
            ||!a.canAttack(t)||!target.canAttack(a)||!BloodRite.enemy(a,t)||!Combat.eligibleBaseDelayedAttack(a,t)
            ||!Combat.ordinaryMovementMob(a)||w.getNearestPlayer(a,48)!=null||w.getNearestPlayer(t,48)!=null
            ||!ScopedCrimsonThorns.unbound(a,false)||!ScopedCrimsonThorns.unbound(t,false)
            ||i.isTemporarySkill()||i.isSubInstance()||i.shouldRemove()||i.isToggled()||i.getMastery()<0D||!i.canInteractSkill(a))return false;
        var store=SkillAPI.getSkillsFrom(a);return store!=null&&store.getSkill(ID).orElse(null)==i;
    }
    private static boolean safeFootprint(Mob a,LivingEntity t){
        var w=(ServerLevel)a.level();var eye=a.getEyePosition();var end=eye.add(a.getLookAngle().scale(REACH));
        var box=new AABB(eye,end).minmax(t.getBoundingBox()).inflate(1D);
        return w.getWorldBorder().isWithinBounds(box)&&w.hasChunksAt(BlockPos.containing(box.minX,box.minY,box.minZ),
            BlockPos.containing(box.maxX,box.maxY,box.maxZ));
    }
    private static boolean budget(Mob a,LivingEntity t,ManasSkillInstance i){
        if(i.isMastered(a)||i.onCoolDown(0)||!i.canActivateSkill(a,0)||t.getHealth()<250F||a.getMaxHealth()-a.getHealth()<4F)return false;
        var m=(Magic)i.getSkill();var x=TensuraStorages.getExistenceFrom(a);
        return m.getCastingTime(i,a)==CAST&&m.getDefaultCastTime()==CAST&&m.getMagiculeCost(a,i,0)==MP&&m.getAuraCost(a,i,0)==0D
            &&a.getAttributeValue(TensuraAttributes.MAGIC_COST_MULTIPLIER)==1D&&x!=null
            &&Double.isFinite(x.getMagicule())&&x.getMagicule()>=MP&&Double.isFinite(x.getAura());
    }
    public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    public double priority(){return 78D;}
    public int mode(){return 0;}
    public int castTicks(Mob a,ManasSkillInstance i){return CAST;}
    public double range(Mob a,ManasSkillInstance i){return REACH;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return pair(a,t,i)&&budget(a,t,i);}
    static boolean aim(Mob a,LivingEntity t,ManasSkillInstance i){
        if(!INPUT.eligible(a,t,i))return false;
        a.lookAt(Anchor.EYES,t.getBoundingBox().getCenter());a.setYHeadRot(a.getYRot());
        return safeFootprint(a,t)&&LegacySkillHelper.getTargetingEntity(a,REACH,true)==t;
    }
    private static final class Frame {
        final Mob a;
        final LivingEntity t;
        final ManasSkillInstance i;
        final ServerLevel w;
        final int slot;
        boolean started,attempted,paid,read,tried,healing,healed,revoked;
        DamageSource raw;
        Frame(Mob a,LivingEntity t,ManasSkillInstance i,int slot){this.a=a;this.t=t;this.i=i;this.slot=slot;w=(ServerLevel)a.level();}
    }
    private static final class Heal {
        final Frame f;final float before,maximum,nativeAmount;
        boolean entered,stored;float approved;
        Heal(Frame f,float n){this.f=f;before=f.a.getHealth();maximum=f.a.getMaxHealth();nativeAmount=n;}
        boolean live(){return commit(f)&&f.a.getMaxHealth()==maximum&&f.a.getHealth()==before;}
    }
    private static final ThreadLocal<Frame> INPUT_FRAME=new ThreadLocal<>();
    private static final ThreadLocal<Heal> HEAL=new ThreadLocal<>();
    private static boolean commit(Frame f){
        var slots=TensuraStorages.getAbilityFrom(f.a);
        return !f.revoked&&f.a.level()==f.w&&pair(f.a,f.t,f.i)&&safeFootprint(f.a,f.t)
            &&slots!=null&&slots.isAbilityInActivePreset(f.slot,f.i.getSkill(),0);
    }
    static boolean release(Mob a,LivingEntity t,ManasSkillInstance i,int slot,Runnable stock){
        if(INPUT_FRAME.get()!=null||!aim(a,t,i))return false;
        var f=new Frame(a,t,i,slot);if(!commit(f))return false;
        INPUT_FRAME.set(f);
        try{stock.run();return f.paid&&f.tried&&f.healed&&i.getCoolDown(0)==CD;}
        finally{INPUT_FRAME.remove();}
    }
    public static boolean enter(LivingEntity a,ManasSkillInstance i,int age,int key,int mode){
        var f=INPUT_FRAME.get();if(f==null||f.a!=a)return true;
        if(f.i!=i||f.started||key!=f.slot||mode!=0||age<CAST||age>CAST+2||!commit(f)||!budget(f.a,f.t,i))return false;
        f.started=true;return true;
    }
    public static boolean debit(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier stock){
        var f=INPUT_FRAME.get();if(f==null||f.a!=a)return stock.getAsBoolean();
        if(f.i!=i||!f.started||f.attempted||mode!=0||!commit(f)||!budget(f.a,f.t,i)
            ||LegacySkillHelper.getTargetingEntity(a,REACH,true)!=f.t)return true;
        f.attempted=true;var x=TensuraStorages.getExistenceFrom(a);double mp=x.getMagicule(),ap=x.getAura();
        f.paid=!stock.getAsBoolean()&&commit(f)&&x==TensuraStorages.getExistenceFrom(a)&&mp-x.getMagicule()==MP&&ap==x.getAura();
        return !f.paid;
    }
    public static LivingEntity pick(LivingEntity a,double r,boolean allow,Supplier<LivingEntity> stock){
        var f=INPUT_FRAME.get();if(f==null||f.a!=a)return stock.get();
        if(!f.paid||f.read||r!=REACH||!allow||!commit(f))return null;
        var hit=stock.get();f.read=hit==f.t&&commit(f);return f.read?hit:null;
    }
    private static boolean exact(Frame f,LivingEntity t,DamageSource d){
        return t==f.t&&d!=null&&d.getEntity()==f.a&&d.getDirectEntity()==f.a&&d.is(TensuraDamageTypes.MAGIC_GENERIC)
            &&d instanceof TensuraDamageSource s&&s.tensura$getAbilityInstance()==f.i&&s.tensura$getAbilityMode()==0;
    }
    public static boolean damage(LivingEntity t,DamageSource d,float amount,BooleanSupplier stock){
        var f=INPUT_FRAME.get();
        if(f==null||d==null||d.getEntity()!=f.a)return stock.getAsBoolean();
        if(f.tried||!f.read||!f.paid||amount!=RAW||!exact(f,t,d)||!commit(f)||t.getHealth()<250F)return false;
        f.tried=true;f.raw=d;
        // Native healing is independent of whether this hurt was accepted; never simulate an accepted hurt.
        return ScopedNativePegasusContactFrame.externalNonlethal(t,d,f.a,amount,
            ()->INPUT_FRAME.get()==f&&commit(f)&&exact(f,t,d),stock);
    }
    public static void effect(LivingEntity t,int kind,float size,Runnable stock){
        var f=INPUT_FRAME.get();
        if(f==null||f.t!=t){stock.run();return;}
        if(f.tried&&kind==1&&size==1.2F&&commit(f))stock.run();
    }
    public static void heal(LivingEntity a,float amount,Runnable stock){
        var f=INPUT_FRAME.get();if(f==null||f.a!=a){stock.run();return;}
        if(f.healing||!f.tried||amount!=RAW||!commit(f)||HEAL.get()!=null)return;
        f.healing=true;var h=new Heal(f,amount);HEAL.set(h);
        try{stock.run();f.healed=h.stored&&a.getHealth()>h.before&&a.getHealth()<=h.maximum;}
        finally{HEAL.remove();}
    }
    public static void enterHeal(LivingEntity a,float amount,Runnable stock){
        var h=HEAL.get();if(h==null||h.f.a!=a){stock.run();return;}
        if(h.entered){
            HEAL.remove();
            try{stock.run();}finally{HEAL.set(h);}
            return;
        }
        if(!h.live()||amount!=h.nativeAmount)return;
        h.entered=true;stock.run();
    }
    public static float healEvent(LivingEntity a,float requested,Supplier<Float> stock){
        var h=HEAL.get();if(h==null||h.f.a!=a)return stock.get();
        if(!h.entered||requested!=h.nativeAmount||!h.live())return 0F;
        float approved=stock.get();
        h.approved=h.live()&&Float.isFinite(approved)&&approved>0F&&approved<=requested?approved:0F;
        return h.approved;
    }
    public static void healCommit(LivingEntity a,float v,Runnable stock){
        var h=HEAL.get();if(h==null||h.f.a!=a){stock.run();return;}
        if(h.entered&&!h.stored&&h.live()&&h.approved>0F&&Float.isFinite(v)&&v==h.before+h.approved){
            stock.run();h.stored=a.getHealth()==Math.min(v,h.maximum);
        }
    }
    public static boolean share(LivingEntity a){
        var h=HEAL.get();return h==null||h.f.a!=a||h.live(); // commit rejects any outside native pact
    }
    public static boolean learn(LivingEntity a,ManasSkill skill,BooleanSupplier stock){
        var f=INPUT_FRAME.get();return (f==null||f.a!=a)&&stock.getAsBoolean();
    }
    static void leave(EntityLeaveLevelEvent e){var f=INPUT_FRAME.get();if(f!=null&&(e.getEntity()==f.a||e.getEntity()==f.t))f.revoked=true;}
    static void target(LivingChangeTargetEvent e){
        var f=INPUT_FRAME.get();
        if(f!=null&&!e.isCanceled()&&(e.getEntity()==f.a&&e.getNewAboutToBeSetTarget()!=f.t||e.getEntity()==f.t&&e.getNewAboutToBeSetTarget()!=f.a))
            f.revoked=true;
    }
}

