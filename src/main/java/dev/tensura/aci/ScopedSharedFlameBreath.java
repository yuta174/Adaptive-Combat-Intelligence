package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.TensuraSkill;
import io.github.manasmods.tensura.ability.skill.extra.FlameDominationSkill;
import io.github.manasmods.tensura.ability.skill.extra.FlameManipulationSkill;
import io.github.manasmods.tensura.entity.magic.breath.BreathEntity;
import io.github.manasmods.tensura.entity.magic.breath.FlameBreathProjectile;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import io.github.manasmods.tensura.storage.TensuraStorages;
import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;

/** Detached native plain-flame helper, not the existing Black Burn reaction. */
public final class ScopedSharedFlameBreath {
    public interface HeldHook {}
    static final AciApi.Adapter INPUT=new StandardCast.Profile(AciApi.Role.DAMAGE,0,69,false,false,
        (a,i)->5D,(a,i,r)->a.getTarget(),(a,t,i)->t instanceof Mob f&&stable(a,f,i),t->null,false,FlameBreathChannel.TICKS);
    private static boolean enabled(){
        return Settings.enabled&&Settings.verifiedDefaults&&Settings.scopedSharedFlameBreath&&!Settings.legacyNativeAdapters
            &&OfflinePackProjectileProfile.matches()&&VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair();
    }
    static boolean matches(ManasSkillInstance i){
        if(i==null||i.getSkillId()==null||i.getModes()!=1||!(i.getSkill() instanceof HeldHook)||!enabled())return false;
        var type=i.getSkill().getClass();
        return type==FlameDominationSkill.class&&"tensura:flame_domination".equals(i.getSkillId().toString());
    }
        private static boolean authority(Mob a,Mob t,ManasSkillInstance i,double reach){
        if(!matches(i)||a==null||t==null||a.getClass()!=GoblinEntity.class||t.getClass()!=Zombie.class
            ||a.level()!=t.level()||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()
            ||!a.isAlive()||!t.isAlive()||a.isRemoved()||t.isRemoved()||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t
            ||a.isInWaterOrBubble()||t.isInWaterOrBubble()||t.fireImmune()||t.isInvulnerable()
            ||!a.hasLineOfSight(t)||a.distanceToSqr(t)>reach*reach||a.isShiftKeyDown()
            ||!(t instanceof ScopedFlameBurn.CounterHook)||!(t instanceof ScopedFlameBurn.RelayHook)
            ||!VerifiedLanes.extendedActor(a,i)||a.getTarget()!=t||t.getTarget()!=a
            ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)
            ||!NativeOwnership.singleOwnerLane(a,t,null)||!VerifiedLanes.fieldOpponent(a,t)
            ||!Combat.eligibleBaseDelayedAttack(a,t)||SerpentLance.summoned(a)||SerpentLance.summoned(t)
            ||!i.canInteractSkill(a)||!Double.isFinite(i.getMastery())
            ||w.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)
            ||w.players().stream().anyMatch(p->p.distanceToSqr(a)<576||p.distanceToSqr(t)<576))return false;
        var b=SkillAPI.getSkillsFrom(a);
        if(b==null||b.getSkill(i.getSkillId()).orElse(null)!=i)return false;
        var v=new AABB(a.getEyePosition(),t.getEyePosition()).inflate(2);
        return w.getWorldBorder().isWithinBounds(v)
            &&w.hasChunksAt(BlockPos.containing(v.minX,v.minY,v.minZ),BlockPos.containing(v.maxX,v.maxY,v.maxZ));
    }
    static boolean stable(Mob a,Mob t,ManasSkillInstance i){
        if(!authority(a,t,i,5)||a.distanceToSqr(t)<4
            ||a.isOnFire()||a.getRemainingFireTicks()!=0
            ||a.hasEffect(TensuraMobEffects.getReference(TensuraMobEffects.BLACK_BURN))
            ||!FlameManipulationSkill.canUseFire(a)||!(i.getSkill() instanceof TensuraSkill magic)
            ||magic.getMagiculeCost(a,i,0)!=0||magic.getAuraCost(a,i,0)!=0)return false;
        var c=FlameManipulationSkill.CONFIG;
        var w=(ServerLevel)a.level();var box=a.getBoundingBox().inflate(13D);
        return c!=null&&c.breathDamage==8&&c.breathDamageMastered==20&&w.getWorldBorder().isWithinBounds(box)
            &&w.hasChunksAt(BlockPos.containing(box.minX,box.minY,box.minZ),BlockPos.containing(box.maxX,box.maxY,box.maxZ));
    }
    static boolean ready(Mob a,ManasSkillInstance i){
        if(!(a.getTarget() instanceof Mob t)||!stable(a,t,i)||!ScopedFlameBurn.vacant(t)
            ||i.onCoolDown(0)||!i.canInteractSkill(a)||!i.canActivateSkill(a,0)
            ||i.getTag()!=null&&i.getTag().getInt("BreathEntity")!=0)return false;
        var x=TensuraStorages.getExistenceFrom(a);if(x==null)return false;
        // This branch has no advertised or native fee. Do not turn projectile metadata into a debit.
        return Double.isFinite(x.getMagicule())&&Double.isFinite(x.getAura());
    }
    static boolean shape(BreathEntity body,Mob a,ManasSkillInstance i){
        if(!(a.getTarget() instanceof Mob t)||!stable(a,t,i))return false;
        return body.getClass()==FlameBreathProjectile.class&&body.getMode()==0&&body.getOwner()==a
            &&body.getDamage()==(i.isMastered(a)?20F:8F)&&body.getSecondaryDamage()==0F&&body.getKnockForce()==0F
            &&body.isElementalAttack()&&body.getLength()==10F&&body.getBurnTicks()==100&&body.getMpCost()==0D&&body.getApCost()==0D;
    }
    public static boolean marked(Entity e){
        return e instanceof BreathEntity&&e instanceof FlameBreathChannel.Carrier c
            &&c.aci$breathMark()!=null&&c.aci$breathMark().sharedFlame();
    }
    public static boolean allowBurn(Entity e,Entity target){
        return marked(e)&&FlameBreathChannel.contact((BreathEntity)e,target);
    }
    public static BooleanSupplier provenance(Entity e,LivingEntity t){
        if(!allowBurn(e,t))return ()->false;
        var m=FlameBreathChannel.mark((BreathEntity)e);
        return ()->m.actor().get() instanceof GoblinEntity a&&m.target().get()==t&&t instanceof Zombie z
            &&authority(a,z,m.skill().get(),12);
    }
    static void target(LivingChangeTargetEvent e){
        if(e.isCanceled()||!(e.getEntity().level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        Combat.revokeSharedFlameHold(e.getEntity(),e.getNewAboutToBeSetTarget());
        ScopedFlameBurn.revokeSharedBreath(e.getEntity(),e.getNewAboutToBeSetTarget());
    }
    static void leave(EntityLeaveLevelEvent e){
        if(e.getLevel() instanceof ServerLevel w&&w.getServer().isSameThread()){
            Combat.revokeSharedFlameHold(e.getEntity(),null);
            ScopedFlameBurn.revokeSharedBreath(e.getEntity(),null);
        }
    }
    private ScopedSharedFlameBreath(){}
}
