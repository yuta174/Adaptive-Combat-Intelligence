package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.ability.skill.unique.SpearheadSkill;
import io.github.manasmods.tensura.entity.human.FalmuthKnightEntity;
import io.github.manasmods.tensura.entity.human.FolgenEntity;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import io.github.manasmods.tensura.storage.TensuraStorages;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import java.util.*;
import java.util.function.*;

/** Native passive support, not an active cast or NPC command. A private temporary
 * empty slot exists only inside the scoped native callback; native stock/manual support is untouched. */
public final class FolgenSpearhead {
    static final ResourceLocation ID=ResourceLocation.parse("tensura:spearhead");
    private static final double RADIUS=10;
    private static final ThreadLocal<Frame> FRAME=new ThreadLocal<>();
    private record Frame(ServerLevel level,Mob actor,Mob foe,ManasSkillInstance learned,List<Mob> troops) {}
    private FolgenSpearhead(){}
    static void tick(EntityTickEvent.Post e) {
        if(Settings.folgenSpearhead && e.getEntity() instanceof FolgenEntity a && (a.tickCount & 15)==0) support(a);
    }
    private static boolean available(Mob m,ServerLevel l) {
        return m.isAlive()&&!m.isRemoved()&&!m.isNoAi()&&!m.isBaby()&&!m.isPassenger()&&!m.isVehicle()
            &&!m.isSleeping()&&!m.isUsingItem()&&!m.isShiftKeyDown()&&!m.isInWaterOrBubble()
            &&l.getEntity(m.getUUID())==m&&!SerpentLance.summoned(m)&&NativeOwnership.confirmedUnowned(m)
            &&!StockCastOwnership.blocksAci(m)
            &&!Combat.operatorDisabled(m)&&!Settings.blocked.contains(BuiltInRegistries.ENTITY_TYPE.getKey(m.getType()).toString())
            &&!(m instanceof TamableAnimal tame&&tame.isOrderedToSit());
    }
    static void support(Mob a) {
        if(!Settings.enabled||!Settings.verifiedDefaults||!Settings.folgenSpearhead||Settings.legacyNativeAdapters
            ||a.getClass()!=FolgenEntity.class||!BuiltInRegistries.ENTITY_TYPE.getKey(a.getType()).toString().equals("tensura:folgen")
            ||!(a.level() instanceof ServerLevel l)||!l.getServer().isSameThread()||!OfflinePackProjectileProfile.matches()
            ||FRAME.get()!=null||a.getTeam()==null||!available(a,l)
            ||!Settings.namespaces.contains("tensura")&&!Settings.entities.contains("tensura:folgen")
            ||!(a.getTarget() instanceof Mob foe)||Combat.currentHostile(a)!=foe||!available(foe,l)
            ||!BuiltInRegistries.ENTITY_TYPE.getKey(foe.getType()).getNamespace().equals("minecraft")
            ||!VerifiedLanes.pinnedCore()||!VerifiedLanes.fieldOpponent(a,foe)
            ||a.distanceToSqr(foe)>RADIUS*RADIUS||!a.hasLineOfSight(foe))return;
        var learned=SkillAPI.getSkillsFrom(a).getSkill(ID).orElse(null);
        var cfg=SpearheadSkill.CONFIG;
        if(learned==null||learned.getSkill().getClass()!=SpearheadSkill.class||learned.isTemporarySkill()
            ||learned.shouldRemove()||learned.getMastery()<0||learned.isMastered(a)||learned.isToggled()
            ||learned.onCoolDown(0)||!learned.canInteractSkill(a)||!learned.canActivateSkill(a,0)
            ||!Double.isFinite(learned.getMastery())||learned.getModes()!=1||cfg==null||cfg.allyRadius!=20||cfg.allyAttack!=10||cfg.allyArmor!=5
            ||cfg.allySpeed!=.02||((SpearheadSkill)learned.getSkill()).canTick(learned,a))return;
        var slot=NativeSlot.choose(a,learned,0,true);
        if(slot==null||!slot.temporary())return;
        var knights=l.getEntitiesOfClass(FalmuthKnightEntity.class,a.getBoundingBox().inflate(RADIUS),
            k->recipient(a,foe,k,l)).stream().limit(6).map(k->(Mob)k).toList();
        if(knights.isEmpty())return;
        var f=new Frame(l,a,foe,learned,knights);
        var skill=(SpearheadSkill)learned.getSkill();
        slot.perform(a,learned,0,()->{
            if(!skill.canTick(learned,a))return false;
            FRAME.set(f);
            try{skill.onTick(learned,a);return true;}
            finally{FRAME.remove();}
        });
    }
    private static boolean recipient(Mob a,Mob foe,Mob k,ServerLevel l) {
        return k.getClass()==FalmuthKnightEntity.class
            &&BuiltInRegistries.ENTITY_TYPE.getKey(k.getType()).toString().equals("tensura:falmuth_knight")
            &&a.getTeam()!=null&&k.getTeam()==a.getTeam()&&k.isAlliedTo(a)&&a.isAlliedTo(k)
            &&k.getTarget()==foe&&!k.isAlliedTo(foe)&&!foe.isAlliedTo(k)
            &&a.distanceToSqr(k)<=RADIUS*RADIUS&&a.hasLineOfSight(k)&&available(k,l)
            &&!TensuraStorages.getEffectFrom(k).isMeatShield()
            &&!k.hasEffect(TensuraMobEffects.getReference(TensuraMobEffects.SPEARHEAD));
    }
    static boolean scoped(){return FRAME.get()!=null;}
    public static boolean apply(LivingEntity recipient,net.minecraft.world.effect.MobEffectInstance effect,Entity source,
            BooleanSupplier stock) {
        var f=FRAME.get();
        if(f==null||f.actor!=source)return stock.getAsBoolean();
        if(!(recipient instanceof Mob k)||!f.troops.contains(k)||f.actor.getTarget()!=f.foe
            ||Combat.currentHostile(f.actor)!=f.foe||!available(f.actor,f.level)||!available(f.foe,f.level)
            ||!VerifiedLanes.fieldOpponent(f.actor,f.foe)||!recipient(f.actor,f.foe,k,f.level)||!effect.is(TensuraMobEffects.getReference(TensuraMobEffects.SPEARHEAD))
            ||effect.getDuration()!=240||effect.getAmplifier()!=0)return false;
        return stock.getAsBoolean();
    }
    public static List<LivingEntity> allies(Level level,Class<LivingEntity> type,AABB area,Predicate<LivingEntity> nativeEligible,
            ManasSkillInstance learned,LivingEntity a,Supplier<List<LivingEntity>> stock){
        var f=FRAME.get();
        if(f==null||f.actor!=a||f.learned!=learned)return stock.get();
        if(type!=LivingEntity.class||f.level!=level||!level.getServer().isSameThread()
            ||f.actor.getTarget()!=f.foe||Combat.currentHostile(f.actor)!=f.foe||!available(f.actor,f.level)||!available(f.foe,f.level))return List.of();
        return f.troops.stream().filter(k->k.getBoundingBox().intersects(area)&&recipient(f.actor,f.foe,k,f.level)
            &&nativeEligible.test(k)).map(k->(LivingEntity)k).toList();
    }
}
