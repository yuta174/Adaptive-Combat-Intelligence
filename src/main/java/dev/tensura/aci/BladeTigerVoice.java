package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.skill.common.VoiceCannonSkill;
import io.github.manasmods.tensura.entity.monster.BladeTigerEntity;
import io.github.manasmods.tensura.race.RaceUtils;
import io.github.manasmods.tensura.storage.TensuraStorages;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.monster.Zombie;
import net.tslat.smartbrainlib.registry.SBLMemoryTypes;

/** A single close self-defence response in the observed native physical tail-swing recovery. */
public final class BladeTigerVoice {
    private static final ResourceLocation TIGER=ResourceLocation.parse("tensura:blade_tiger");
    private static final double MIN=2.25, MAX=4.25;
    private static final WeakHashMap<Mob,Window> WINDOWS=new WeakHashMap<>();
    private static final class Window {
        final UUID target;
        final long afterSwing;
        boolean spent;
        Window(UUID target,long afterSwing){this.target=target;this.afterSwing=afterSwing;}
    }
    private BladeTigerVoice(){}
    private static boolean enabled(){
        return Settings.bladeTigerVoice&&Settings.enabled&&Settings.verifiedDefaults&&!Settings.legacyNativeAdapters;
    }
    private static boolean tiger(Mob a){
        return a.getClass()==BladeTigerEntity.class&&TIGER.equals(BuiltInRegistries.ENTITY_TYPE.getKey(a.getType()));
    }
    private static boolean pair(Mob a,LivingEntity t){
        if(!enabled()||!tiger(a)||!(a.level() instanceof ServerLevel l)||!l.getServer().isSameThread()
                ||t==null||t.getClass()!=Zombie.class||!OfflinePackProjectileProfile.matches()||!VerifiedLanes.pinnedCore())return false;
        var b=(Mob)t;
        double d=a.distanceToSqr(b);
        return d>=MIN*MIN&&d<=MAX*MAX&&idle(l,a)&&idle(l,b)&&!a.isShiftKeyDown()&&!b.isInvulnerable()
            &&!RaceUtils.isSpiritual(b)&&VerifiedLanes.fieldOpponent(a,b)&&Combat.currentHostile(a)==b
            &&a.hasLineOfSight(b)&&l.players().stream().noneMatch(p->p.distanceToSqr(a)<256||p.distanceToSqr(b)<256);
    }
    private static boolean idle(ServerLevel l,Mob a){
        return a.level()==l&&l.getEntity(a.getUUID())==a&&a.isAlive()&&!a.isRemoved()&&!a.isNoAi()&&!a.isBaby()
            &&!a.isSleeping()&&!a.isPassenger()&&!a.isVehicle()&&!a.isUsingItem()&&!a.isInWaterOrBubble()
            &&!Combat.operatorDisabled(a)&&!Settings.blocked.contains(BuiltInRegistries.ENTITY_TYPE.getKey(a.getType()).toString())
            &&NativeOwnership.confirmedUnowned(a)&&!SerpentLance.summoned(a)&&!StockCastOwnership.blocksAci(a);
    }
    /** Observation at the exact original AI branch; no stock action is affected. */
    public static void afterTailSwing(BladeTigerEntity a,LivingEntity target){
        if(pair(a,target))WINDOWS.put(a,new Window(target.getUUID(),a.level().getGameTime()));
        else if(enabled()&&!a.level().isClientSide)WINDOWS.remove(a);
    }
    public static void stockVoice(BladeTigerEntity a){
        if(enabled()&&!a.level().isClientSide)WINDOWS.remove(a);
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        return ready(a,Combat.currentHostile(a),i,true,false);
    }
    static boolean ready(Mob a,LivingEntity t,ManasSkillInstance i,boolean beforePayment,boolean permitSpent){
        if(!pair(a,t)||i==null||!DirectVoiceCannon.ID.equals(i.getSkillId())||i.getSkill().getClass()!=VoiceCannonSkill.class
                ||i.getModes()!=1||i.isToggled()||i.isTemporarySkill()||i.shouldRemove()
                ||!Double.isFinite(i.getMastery())||i.getMastery()<0||beforePayment&&i.isMastered(a)||!i.canInteractSkill(a))return false;
        var w=WINDOWS.get(a);
        if(w==null||w.spent&&!permitSpent||!w.target.equals(t.getUUID()))return false;
        long age=a.level().getGameTime()-w.afterSwing;
        int injury=a.tickCount-a.getLastHurtByMobTimestamp();
        if(age<12||age>36||a.getLastHurtByMob()!=t||injury<0||injury>52
                ||!a.getBrain().hasMemoryValue(SBLMemoryTypes.SPECIAL_ATTACK_COOLDOWN.get())
                ||a.getBrain().hasMemoryValue(MemoryModuleType.ATTACK_COOLING_DOWN))return false;
        var storage=SkillAPI.getSkillsFrom(a);
        var data=TensuraStorages.getExistenceFrom(a);
        var spell=(VoiceCannonSkill)i.getSkill();
        return storage!=null&&storage.getSkill(DirectVoiceCannon.ID).orElse(null)==i
            &&data!=null&&spell.getMagiculeCost(a,i,0)==500&&spell.getAuraCost(a,i,0)==0
            &&(!beforePayment||(!i.onCoolDown(0)&&Double.isFinite(data.getMagicule())&&data.getMagicule()>=500));
    }
    static void spent(Mob a){
        var w=WINDOWS.get(a);if(w!=null)w.spent=true;
    }
}
