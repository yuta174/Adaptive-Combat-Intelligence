package dev.tensura.aci;

import com.github.hvnbael.trnightmare.config.ability.skill.ForestGuardianConfig;
import dev.tensura.aci.mixin.ScopedForestStampedeAccess;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.TensuraSkill;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.damage.TensuraDamageTypes;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.phys.AABB;

/** Actual Forest Guardian mode 2 only; uses its native cost, hit and push without acquiring a racial upgrade. */
public enum ScopedForestStampede implements AciApi.Adapter {
    INPUT;
    public static final String SKILL="com.github.hvnbael.trnightmare.ability.skill.unique.ForestGuardianSkill";
    public static final String COMBAT="com.github.hvnbael.trnightmare.ability.skill.unique.forestguardian.ForestGuardianCombat";
    private static final ResourceLocation ID=ResourceLocation.parse("trnightmare:forest_guardian");
    private static final double COST=1000;
    private static final int MODE=2, CD=10;
    public interface NativeOwner {}
    private static final class Profile {
        static final boolean EXACT=OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11);
    }
    private static final class Frame {
        final Mob a,t;final ManasSkillInstance i;final ServerLevel w;final int key;
        boolean entered,paying,attempted,paid,picked,struck,pushed,revoked;
        Frame(Mob a,Mob t,ManasSkillInstance i,int key){this.a=a;this.t=t;this.i=i;this.key=key;this.w=(ServerLevel)a.level();}
        boolean live(){
            var slots=TensuraStorages.getAbilityFrom(a);
            return !revoked&&a.level()==w&&a.getTarget()==t&&ScopedForestStampede.live(a,t,i)
                &&Combat.authorizesDirectPress(a,t,i,MODE)&&slots!=null&&slots.isAbilityInActivePreset(key,i.getSkill(),MODE);
        }
    }
    private static final ThreadLocal<Frame> ACTIVE=new ThreadLocal<>();
    static boolean matches(ManasSkillInstance i){
        return Settings.enabled&&Settings.verifiedDefaults&&Settings.nightmaresMagic&&Settings.forestStampede&&!Settings.legacyNativeAdapters
            &&Profile.EXACT&&StockCastOwnership.pinnedPair()&&i!=null&&ID.equals(i.getSkillId())&&i.getModes()==3
            &&i.getSkill() instanceof NativeOwner&&SKILL.equals(i.getSkill().getClass().getName());
    }
    private static boolean config(ManasSkillInstance i,Mob a){
        var c=ForestGuardianConfig.get();
        // Native action owns payment in the combat helper, not the informational Skill getter.
        return c!=null&&c.stampedeMagiculeCost==COST&&c.stampedeRadius==6&&c.stampedeDamage==75&&c.stampedeKnockUp==.7
            &&c.stampedePush==.5&&c.stampedeCooldownSeconds==CD&&i.getSkill() instanceof TensuraSkill s
            &&s.getMagiculeCost(a,i,MODE)==0&&s.getAuraCost(a,i,MODE)==0;
    }
    private static boolean live(Mob a,Mob t,ManasSkillInstance i){
        if(!matches(i)||a.getClass()!=GoblinEntity.class||t.getClass()!=Zombie.class||!(a.level() instanceof ServerLevel w)
            ||!w.getServer().isSameThread()||t.level()!=w||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t
            ||a.getTarget()!=t||t.getTarget()!=a||!a.isAlive()||!t.isAlive()||a.isBaby()||t.isBaby()||a.isNoAi()||t.isNoAi()
            ||a.isPassenger()||t.isPassenger()||a.isVehicle()||t.isVehicle()||a.isSleeping()||a.isUsingItem()
            ||t.isInvulnerable()||!t.isPickable()||!Combat.ordinaryMovementMob(a)||!Combat.eligibleBaseDelayedAttack(a,t)
            ||!a.hasLineOfSight(t)||a.distanceToSqr(t)>5.5*5.5||a.distanceToSqr(t)<1D||!config(i,a)
            ||StockCastOwnership.blocksAci(a)||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)
            ||!NativeOwnership.singleOwnerLane(a,t,null)||SerpentLance.summoned(a)||SerpentLance.summoned(t)
            ||NativeOrigins.changing(a)||NativeOrigins.changing(t)||w.getNearestPlayer(a,48)!=null||w.getNearestPlayer(t,48)!=null
            ||i.isTemporarySkill()||i.isSubInstance()||i.shouldRemove()||i.isToggled()||i.getMastery()<0
            ||i.isMastered(a)||!i.canInteractSkill(a)||i.getOrCreateTag().getBoolean("ForestGuardianSlam")
            ||i.getOrCreateTag().getBoolean("ForestGuardianCharging"))return false;
        var book=SkillAPI.getSkillsFrom(a);
        return book!=null&&book.getSkill(ID).orElse(null)==i&&ScopedForestStampedeAccess.aci$valid(a,t)&&bounds(a,t,w);
    }
    private static boolean bounds(Mob a,Mob t,ServerLevel w){
        AABB area=a.getBoundingBox().inflate(6,3,6);
        return area.intersects(t.getBoundingBox())&&Math.abs(a.getY()-t.getY())<=1.25&&w.getWorldBorder().isWithinBounds(area)
            &&w.hasChunksAt(BlockPos.containing(area.minX,area.minY,area.minZ),BlockPos.containing(area.maxX,area.maxY,area.maxZ));
    }
    private static boolean reserve(Mob a,ManasSkillInstance i){
        var ep=TensuraStorages.getExistenceFrom(a);
        if(ep==null||!a.getAttributes().hasAttribute(TensuraAttributes.MAX_MAGICULE))return false;
        var max=a.getAttributeValue(TensuraAttributes.MAX_MAGICULE);
        return Double.isFinite(max)&&max>0&&Double.isFinite(ep.getMagicule())&&Double.isFinite(ep.getAura())
            &&ep.getMagicule()>=COST+Math.max(1,max*.1)&&!i.onCoolDown(MODE)&&i.canActivateSkill(a,MODE);
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        return a.getTarget() instanceof Mob t&&a.onGround()&&t.onGround()&&!a.isInLiquid()&&!t.isInLiquid()
            &&t.hurtTime==0&&live(a,t,i)&&reserve(a,i);
    }
    public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    public int mode(){return MODE;}
    public boolean pressed(){return true;}
    public int castTicks(Mob a,ManasSkillInstance i){return 0;}
    public double priority(){return 74D;}
    public double range(Mob a,ManasSkillInstance i){return 5.5;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return t==a.getTarget()&&candidate(a,i);}
    static boolean press(Mob a,LivingEntity t,ManasSkillInstance i,int key,BooleanSupplier stock){
        if(ACTIVE.get()!=null||!(t instanceof Mob foe)||t!=a.getTarget()||!candidate(a,i))return false;
        var f=new Frame(a,foe,i,key);ACTIVE.set(f);
        try{return stock.getAsBoolean()&&f.paid&&f.struck&&i.getCoolDown(MODE)==CD;}
        finally{ACTIVE.remove();}
    }
    private static Frame frame(LivingEntity a){var f=ACTIVE.get();return f!=null&&f.a==a?f:null;}
    public static boolean enter(LivingEntity a,ManasSkillInstance i,int key,int mode){
        var f=frame(a);
        return f==null||!f.entered&&mode==MODE&&f.key==key&&f.i==i&&f.live()&&(f.entered=true);
    }
    public static boolean pay(LivingEntity a,double aura,double mp,ManasSkillInstance i,BooleanSupplier stock){
        var f=frame(a);if(f==null)return stock.getAsBoolean();
        if(!f.entered||f.attempted||f.paying||i!=f.i||aura!=0||mp!=COST||!f.live()||!candidate(f.a,i))return true;
        var ep=TensuraStorages.getExistenceFrom(a);double before=ep.getMagicule(),ap=ep.getAura();f.attempted=f.paying=true;
        try{
            f.paid=!stock.getAsBoolean()&&ep==TensuraStorages.getExistenceFrom(a)&&Math.abs(before-ep.getMagicule()-COST)<1.e-5&&ep.getAura()==ap;
            return !f.paid;
        }finally{f.paying=false;}
    }
    public static <T extends Entity> List<T> targets(LivingEntity a,Class<T> type,AABB area,ManasSkillInstance i,Supplier<List<T>> stock){
        var f=frame(a);if(f==null)return stock.get();
        if(f.picked||!f.paid||f.i!=i||type!=LivingEntity.class||!f.live()||!area.equals(a.getBoundingBox().inflate(6,3,6)))return List.of();
        var one=stock.get().stream().filter(x->x==f.t).toList();f.picked=one.size()==1;return one;
    }
    public static boolean frameWrite(LivingEntity a,LivingEntity t,int value){
        var f=frame(a);return f==null||f.picked&&value==0&&!f.struck&&t==f.t&&f.live();
    }
    public static boolean damage(LivingEntity a,LivingEntity t,DamageSource d,float amount,BooleanSupplier stock){
        var f=frame(a);if(f==null)return stock.getAsBoolean();
        if(!f.picked||!f.paid||f.struck||t!=f.t||amount!=75f||!f.live()||d.getEntity()!=a
            ||!d.is(TensuraDamageTypes.EARTH_ELEMENTAL)||!(d instanceof TensuraDamageSource source)
            ||source.tensura$getAbilityInstance()!=f.i||source.tensura$getAbilityMode()!=MODE)return false;
        f.struck=true;
        return stock.getAsBoolean();
    }
    public static boolean push(LivingEntity a,LivingEntity t,double x,double y,double z){
        var f=frame(a);return f==null||f.struck&&!f.pushed&&t==f.t&&f.live()&&y==.7
            &&Double.isFinite(x)&&Double.isFinite(z)&&x*x+z*z<=.250001&&(f.pushed=true);
    }
    public static boolean motionWrite(LivingEntity a,LivingEntity t,boolean marked){
        var f=frame(a);return f==null||f.pushed&&marked&&t==f.t&&f.live();
    }
    static void leave(net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent e){
        var f=ACTIVE.get();if(f!=null&&(f.a==e.getEntity()||f.t==e.getEntity()))f.revoked=true;
    }
    static void target(net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent e){
        var f=ACTIVE.get();if(f!=null&&!e.isCanceled()&&(f.a==e.getEntity()&&f.t!=e.getNewAboutToBeSetTarget()
            ||f.t==e.getEntity()&&f.a!=e.getNewAboutToBeSetTarget()))f.revoked=true;
    }
}
