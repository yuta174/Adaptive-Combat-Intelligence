package dev.tensura.aci.mixin;

import com.github.hvnbael.trnightmare.config.ability.skill.TruthConfig;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedTruthDuel;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.injection.At;

public final class ScopedTruthDuelMixins {
    private static final String H="Lcom/github/hvnbael/trnightmare/ability/skill/unique/TruthHelper;";
    private static final String L="Lnet/minecraft/world/entity/LivingEntity;";
    private static final String M="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;";
    private static final String CFG="Lcom/github/hvnbael/trnightmare/config/ability/skill/TruthConfig;";
    private static final String PRESS="onPressed("+M+L+"II)V";
    private static final String SET="setTarget("+L+")V";
    @Pseudo @Mixin(targets=ScopedTruthDuel.HELP,remap=false)
    public interface Maps {
        @Accessor("BONDS") static Map<UUID,?> aci$truthBonds(){throw new AssertionError();}
        @Accessor("QUESTIONS") static Map<UUID,?> aci$truthQuestions(){throw new AssertionError();}
    }
    @Pseudo @Mixin(targets=ScopedTruthDuel.HELP+"$Bond",remap=false)
    interface Bond extends ScopedTruthDuel.BondRead {
        @Override @Accessor("holder") UUID aci$holder();
        @Override @Accessor("duel") boolean aci$duel();
        @Override @Accessor("until") long aci$until();
    }
    @Pseudo @Mixin(targets=ScopedTruthDuel.SKILL,remap=false)
    static abstract class Skill {
        @WrapOperation(method=PRESS,require=1,at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy("+L+M+"I)Z"))
        private boolean aci$actualZeroNativeTruthQuote(LivingEntity a,ManasSkillInstance i,int mode,Operation<Boolean> stock){
            return ScopedTruthDuel.nativeCost(a,i,mode,()->stock.call(a,i,mode));
        }
        @WrapOperation(method=PRESS,require=1,at=@At(value="INVOKE",target=M+"setCoolDown(II)V"))
        private void aci$actualTruthDuelCooldown(ManasSkillInstance i,int seconds,int mode,Operation<Void> stock,ManasSkillInstance input,LivingEntity a){
            ScopedTruthDuel.cooldown(i,a,seconds,mode,()->stock.call(i,seconds,mode));
        }
        @WrapOperation(method=PRESS,require=1,at=@At(value="INVOKE",target=M+"addMasteryPoint("+L+")V"))
        private void aci$realDuelMastery(ManasSkillInstance i,LivingEntity a,Operation<Void> stock){
            if(ScopedTruthDuel.mastery(i,a))stock.call(i,a);
        }
    }
    @Pseudo @Mixin(targets=ScopedTruthDuel.HELP,remap=false)
    static abstract class Truth {
        @WrapMethod(method="ask")
        private static boolean aci$actualNativeAsk(LivingEntity a,Operation<Boolean> stock){
            return ScopedTruthDuel.ask(a,()->stock.call(a));
        }
        @WrapOperation(method="ask",require=1,at=@At(value="INVOKE",
            target="Lio/github/manasmods/tensura/util/ObjectSelectionHelper;getTargetingEntity("+L+"DZ)"+L))
        private static LivingEntity aci$visibleOriginalDuelRay(LivingEntity a,double r,boolean b,Operation<LivingEntity> stock){
            return ScopedTruthDuel.originalRay(a,r,b,()->stock.call(a,r,b));
        }
        @WrapOperation(method="bind",require=1,at=@At(value="INVOKE",target="Ljava/util/Map;put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;"))
        private static Object aci$onlyNewNativeDuelRecord(Map<?,?> map,Object k,Object rec,Operation<Object> stock,
                            ServerLevel w,LivingEntity a,LivingEntity t,boolean duel){
            return ScopedTruthDuel.put(map,k,rec,w,a,t,duel,()->stock.call(map,k,rec));
        }
        @WrapOperation(method="bind",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/Mob;"+SET))
        private static void aci$actualNativeDuelTarget(Mob t,LivingEntity a,Operation<Void> stock){
            ScopedTruthDuel.assign(t,a,()->stock.call(t,a));
        }
        @WrapMethod(method="onServerTick")
        private static void aci$existingDuelMaintenance(ServerTickEvent.Post e,Operation<Void> stock){
            ScopedTruthDuel.nativeTick(e.getServer(),()->stock.call(e));
        }
        @WrapOperation(method="onServerTick",require=1,at=@At(value="INVOKE",ordinal=1,target="Ljava/util/Iterator;next()Ljava/lang/Object;"))
        private static Object aci$observedNativeBondEntry(Iterator<?> it,Operation<Object> stock){
            return ScopedTruthDuel.nativeEntry(stock.call(it));
        }
        @WrapOperation(method="onServerTick",require=1,at=@At(value="INVOKE",target=H+"judge("+L+L+"Ljava/lang/String;"+CFG+")V"))
        private static void aci$judgeOnlyExactOwnedFlee(LivingEntity a,LivingEntity t,String why,TruthConfig config,Operation<Void> stock){
            ScopedTruthDuel.judge(a,t,why,config,()->stock.call(a,t,why,config));
        }
        @WrapOperation(method="petrify",require=1,at=@At(value="INVOKE",target=L+"addEffect(Lnet/minecraft/world/effect/MobEffectInstance;)Z"))
        private static boolean aci$actualDuelPetrification(LivingEntity t,MobEffectInstance e,Operation<Boolean> stock){
            return ScopedTruthDuel.petrify(t,e,()->stock.call(t,e));
        }
    }
    @Mixin(value=Mob.class,remap=false)
    static abstract class Egress {
        @WrapMethod(method=SET)
        private void aci$observedRealSkeletonTargetScope(LivingEntity target,Operation<Void> stock){
            ScopedTruthDuel.setter((Mob)(Object)this,target,()->stock.call(target));
        }
        @WrapOperation(method=SET,require=1,at=@At(value="FIELD",opcode=Opcodes.PUTFIELD,target="Lnet/minecraft/world/entity/Mob;target:"+L))
        private void aci$afterRealNeoForgeTargetVeto(Mob t,LivingEntity actual,Operation<Void> stock,LivingEntity requested){
            ScopedTruthDuel.targetWrite(t,requested,actual,()->stock.call(t,actual));
        }
    }
    private ScopedTruthDuelMixins(){}
}
