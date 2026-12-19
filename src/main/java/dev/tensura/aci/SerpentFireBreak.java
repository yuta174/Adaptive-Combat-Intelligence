package dev.tensura.aci;

import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.ability.skill.extra.WindManipulationSkill;
import io.github.manasmods.tensura.config.ability.skill.ExtraSkillConfig;
import io.github.manasmods.tensura.entity.magic.breath.*;
import io.github.manasmods.tensura.entity.monster.FeatheredSerpentEntity;
import io.github.manasmods.tensura.storage.TensuraStorages;
import java.util.WeakHashMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.AABB;

/** The native nonsneaking Wind Manipulation pulse can extinguish its own grounded caster. */
final class SerpentFireBreak {
    static final ResourceLocation ID=ResourceLocation.parse("tensura:wind_manipulation");
    static final int LIMIT=8;
    static final double RANGE=4.0, MP=20;
    private static final WeakHashMap<Mob,Long> PAID=new WeakHashMap<>();
    private SerpentFireBreak(){}
    static boolean shape(ManasSkillInstance i){
        return Settings.serpentFireBreak&&Settings.enabled&&Settings.verifiedDefaults&&!Settings.legacyNativeAdapters
            &&i!=null&&ID.equals(i.getSkillId())&&i.getModes()==1&&i.getSkill().getClass()==WindManipulationSkill.class;
    }
    private static boolean live(Mob a,ServerLevel l){
        return a.level()==l&&l.getEntity(a.getUUID())==a&&a.isAlive()&&!a.isRemoved()&&!a.isNoAi()&&!a.isBaby()
            &&!a.isSleeping()&&!a.isPassenger()&&!a.isVehicle()&&!a.isUsingItem()&&!Combat.operatorDisabled(a)
            &&!Settings.blocked.contains(BuiltInRegistries.ENTITY_TYPE.getKey(a.getType()).toString())
            &&NativeOwnership.confirmedUnowned(a)&&!StockCastOwnership.blocksAci(a)&&!SerpentLance.summoned(a);
    }
    static boolean burning(Mob a){return a.isOnFire()&&a.getRemainingFireTicks()>=40;}
    static boolean stable(Mob a,Mob t,ManasSkillInstance i){
        if(!shape(i)||a.getClass()!=FeatheredSerpentEntity.class||t.getClass()!=Zombie.class
            ||!(a.level() instanceof ServerLevel l)||!l.getServer().isSameThread()
            ||!OfflinePackProjectileProfile.matches()||!VerifiedLanes.pinnedCore()||!live(a,l)||!live(t,l)
            ||a.getTarget()!=t||!VerifiedLanes.fieldOpponent(a,t)||!Combat.eligibleBaseDelayedAttack(a,t)||Combat.currentHostile(a)!=t
            ||a.isShiftKeyDown()||a.isInWaterOrRain()||t.isInWaterOrRain()||t.isInvulnerable()
            ||!a.onGround()||((FeatheredSerpentEntity)a).isFlying()||!t.onGround()
            ||Math.abs(a.getY()-t.getY())>.4||a.distanceToSqr(t)<2.5*2.5||a.distanceToSqr(t)>RANGE*RANGE
            ||SerpentWindRepel.rest(a)<2||!a.hasLineOfSight(t)||!SalamanderFireBreath.clear(a,t)
            ||l.players().stream().anyMatch(p->p.distanceToSqr(a)<256||p.distanceToSqr(t)<256)
            ||i.isTemporarySkill()||i.shouldRemove()||!i.isToggled()||!Double.isFinite(i.getMastery())||i.getMastery()<0||i.isMastered(a)
            ||!i.canInteractSkill(a))return false;
        int sinceHurt=a.tickCount-a.getLastHurtByMobTimestamp();
        var book=SkillAPI.getSkillsFrom(a);
        var tune=ConfigRegistry.getConfig(ExtraSkillConfig.class).WindManipulation;
        var nativeSkill=(WindManipulationSkill)i.getSkill();
        return a.getLastHurtByMob()==t&&sinceHurt>=0&&sinceHurt<=65
            &&book!=null&&book.getSkill(ID).orElse(null)==i
            &&TensuraStorages.getExistenceFrom(a)!=null&&tune.breathDamage==8F
            &&nativeSkill.getMagiculeCost(a,i,0)==MP&&nativeSkill.getAuraCost(a,i,0)==0
            &&l.getEntities(a,new AABB(a.position(),t.position()).inflate(7),
                e->e instanceof Projectile p&&!(e instanceof BreathEntity)&&p.getOwner()==a&&p.isAlive()).isEmpty();
    }
    static boolean ready(Mob a,ManasSkillInstance i){
        if(!(a.getTarget() instanceof Mob t)||!burning(a)||!stable(a,t,i)||SerpentWindRepel.rest(a)<LIMIT+3
            ||!FlameBreathChannel.starting(a,i)||i.onCoolDown(0)||!i.canActivateSkill(a,0)
            ||a.level().getGameTime()-PAID.getOrDefault(a,-1000L)<80)return false;
        double balance=TensuraStorages.getExistenceFrom(a).getMagicule();
        return Double.isFinite(balance)&&balance>=MP;
    }
    static boolean accepts(BreathEntity b,Mob a,int tick){
        return tick==0&&burning(a)&&b.getClass()==WindBreathProjectile.class&&b.getOwner()==a&&b.getMode()==0
            &&b.getDamage()==8F&&b.getApCost()==0D&&b.getMpCost()==MP;
    }
    static void paid(Mob a){PAID.put(a,a.level().getGameTime());}
}
