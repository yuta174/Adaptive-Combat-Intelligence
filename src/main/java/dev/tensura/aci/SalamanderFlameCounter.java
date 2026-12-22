package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.magic.Element;
import io.github.manasmods.tensura.ability.skill.extra.FlameManipulationSkill;
import io.github.manasmods.tensura.entity.magic.breath.BreathEntity;
import io.github.manasmods.tensura.entity.magic.breath.BlackFlameBreathProjectile;
import io.github.manasmods.tensura.entity.monster.SalamanderEntity;
import io.github.manasmods.tensura.entity.projectile.magic.FireBoltProjectile;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import io.github.manasmods.tensura.storage.TensuraStorages;
import java.lang.ref.WeakReference;
import java.util.WeakHashMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.tslat.smartbrainlib.registry.SBLMemoryTypes;

/** Native Extra Flame Manipulation (not Spiritual Fire Breath, intrinsic Flame Breath, nor stock Flame Coating). */
final class SalamanderFlameCounter {
    static final ResourceLocation ID=ResourceLocation.parse("tensura:flame_manipulation");
    static final int TICKS=8;
    static final double RANGE=4.3;
    private record Hurt(WeakReference<Mob> foe,long tick) {}
    private static final WeakHashMap<Mob,Hurt> HURTS=new WeakHashMap<>();
    private static final WeakHashMap<Mob,Long> BOLTS=new WeakHashMap<>(),ATTEMPTS=new WeakHashMap<>();
    private SalamanderFlameCounter(){}
    private static boolean enabled(){return Settings.salamanderFlameCounter&&Settings.enabled&&Settings.verifiedDefaults&&!Settings.legacyNativeAdapters;}
    static boolean exact(ManasSkillInstance i){
        return i!=null&&ID.equals(i.getSkillId())&&i.getSkill().getClass()==FlameManipulationSkill.class&&i.getModes()==1;
    }
    static boolean shape(ManasSkillInstance i){return enabled()&&exact(i);}
    private static boolean live(Mob a,ServerLevel l){
        var key=BuiltInRegistries.ENTITY_TYPE.getKey(a.getType());
        return a.level()==l&&l.getEntity(a.getUUID())==a&&a.isAlive()&&!a.isRemoved()&&!a.isNoAi()&&!a.isBaby()
            &&!a.isSleeping()&&!a.isPassenger()&&!a.isVehicle()&&!Combat.operatorDisabled(a)
            &&!Settings.blocked.contains(key.toString())&&!StockCastOwnership.blocksAci(a)
            &&NativeOwnership.confirmedUnowned(a)&&!SerpentLance.summoned(a);
    }
    static void join(EntityJoinLevelEvent e){
        if(e.getEntity() instanceof BreathEntity b&&e.loadedFromDisk()&&FlameBreathChannel.scoped(b)){e.setCanceled(true);return;}
        if(enabled()&&!e.isCanceled()&&!e.loadedFromDisk()&&e.getLevel() instanceof ServerLevel l&&l.getServer().isSameThread()
            &&e.getEntity() instanceof FireBoltProjectile p&&p.getOwner() instanceof SalamanderEntity a
            &&a.getClass()==SalamanderEntity.class&&!ProjectileSpells.marked(p))BOLTS.put(a,l.getGameTime());
    }
    static void damaged(LivingDamageEvent.Post e){
        if(!enabled()||!(e.getEntity() instanceof SalamanderEntity a)||a.getClass()!=SalamanderEntity.class
            ||!(a.level() instanceof ServerLevel l)||!l.getServer().isSameThread()
            ||!Float.isFinite(e.getNewDamage())||e.getNewDamage()<=0)return;
        var s=e.getSource();
        if(s.getEntity() instanceof Mob t&&s.getDirectEntity()==t&&s.is(DamageTypes.MOB_ATTACK)
            &&t.getClass()==Zombie.class&&a.getTarget()==t&&live(a,l)&&live(t,l)&&VerifiedLanes.fieldOpponent(a,t)
            &&Combat.currentHostile(a)==t)
            HURTS.put(a,new Hurt(new WeakReference<>(t),l.getGameTime()));
    }
    static long stockRest(Mob a){
        var b=a.getBrain();var mem=SBLMemoryTypes.SPECIAL_ATTACK_COOLDOWN.get();
        if(b.hasMemoryValue(MemoryModuleType.ATTACK_COOLING_DOWN))return 0L;
        return b.hasMemoryValue(mem)?b.getTimeUntilExpiry(mem):0L;
    }
    static boolean primed(Mob a){
        return a.hasEffect(TensuraMobEffects.getReference(TensuraMobEffects.BLACK_BURN))
            &&FlameManipulationSkill.canUseFire(a);
    }
    static boolean ready(Mob a,ManasSkillInstance i){
        return shape(i)&&primed(a)&&a.getTarget() instanceof Mob t&&stable(a,t,i)&&stockRest(a)>=TICKS+3
            &&a.level().getGameTime()-ATTEMPTS.getOrDefault(a,-1000L)>=140
            &&FlameBreathChannel.starting(a,i)&&!i.onCoolDown(0)&&i.canInteractSkill(a)&&i.canActivateSkill(a,0);
    }
    static boolean stable(Mob a,Mob t,ManasSkillInstance i){
        if(!shape(i)||a.getClass()!=SalamanderEntity.class||t.getClass()!=Zombie.class
            ||!(a.level() instanceof ServerLevel l)||!l.getServer().isSameThread()
            ||!VerifiedLanes.pinnedCore()||!OfflinePackProjectileProfile.matches()
            ||!live(a,l)||!live(t,l)||a.getTarget()!=t||!VerifiedLanes.fieldOpponent(a,t)
            ||!Combat.eligibleBaseDelayedAttack(a,t)||Combat.currentHostile(a)!=t
            ||t.isInvulnerable()||t.fireImmune()||t.isInWaterOrRain()||a.isInWaterOrRain()
            ||a.isShiftKeyDown()||a.isUsingItem()||!a.onGround()||!t.onGround()
            // Flight intent flips on a normal OrbitAttack tick before the body lifts.
            // Actual on-ground, dry, near-level geometry is rechecked on every impact.
            ||((SalamanderEntity)a).canSelfDestruct()
            ||a.getHealth()<=a.getMaxHealth()*.20F||a.getHealth()>a.getMaxHealth()*.70F
            ||Math.abs(a.getY()-t.getY())>.45||a.distanceToSqr(t)<9||a.distanceToSqr(t)>RANGE*RANGE
            ||!SalamanderFireBreath.clear(a,t)||stockRest(a)<2
            ||l.players().stream().anyMatch(p->p.distanceToSqr(a)<256||p.distanceToSqr(t)<256)
            ||i.isTemporarySkill()||i.shouldRemove()||i.getMastery()<0||!Double.isFinite(i.getMastery())||i.isMastered(a))return false;
        long now=l.getGameTime(),dt=now-BOLTS.getOrDefault(a,-1000L);
        var h=HURTS.get(a);var book=SkillAPI.getSkillsFrom(a);var spell=(FlameManipulationSkill)i.getSkill();
        return h!=null&&h.foe.get()==t&&now-h.tick>=0&&now-h.tick<=70&&dt>=4&&dt<=45
            &&book!=null&&book.getSkill(ID).orElse(null)==i&&((SalamanderEntity)a).getElemental()==Element.FLAME
            &&spell.getMagiculeCost(a,i,0)==0D&&spell.getAuraCost(a,i,0)==0D
            &&FlameManipulationSkill.CONFIG.breathDamage==8
            &&l.getEntities(a,new AABB(a.position(),t.position()).inflate(5),
                e->e instanceof FireBoltProjectile p&&p.getOwner()==a&&p.isAlive()).isEmpty();
    }
    static boolean accepts(BreathEntity b,Mob a,int tick){
        return tick==0&&primed(a)&&b.getClass()==BlackFlameBreathProjectile.class&&b.getOwner()==a&&b.getMode()==0
            &&b.getDamage()==8F&&b.getApCost()==0D&&b.getMpCost()==0D;
    }
    static void attempted(Mob a){ATTEMPTS.put(a,a.level().getGameTime());}
}
