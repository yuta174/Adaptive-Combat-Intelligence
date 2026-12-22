package dev.tensura.aci.mixin;
import dev.tensura.aci.NightmareStatePress;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import java.util.List;

@Pseudo @Mixin(targets={
    "com.github.hvnbael.trnightmare.ability.skill.ultimate.ZehireteSkill",
    "com.github.hvnbael.trnightmare.ability.skill.ultimate.hachiman.HachimanSheatheSkill",
    "com.github.hvnbael.trnightmare.ability.battlewill.FightingStylesSkill",
    "com.github.hvnbael.trnightmare.ability.battlewill.GravityHammerSkill"},remap=false)
abstract class NightmarePressBatchMixin implements NightmareStatePress.Woven{
    @Inject(method="onPressed",at=@At("HEAD"),require=1,cancellable=true)
    private void aci$authorizeStatePressBatch(ManasSkillInstance i,LivingEntity actor,int key,int mode,CallbackInfo cb){
        if(!NightmareStatePress.enter(this,i,actor,key,mode))cb.cancel();
    }
}
@Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.ability.battlewill.GravityHammerSkill",remap=false)
abstract class NightmarePressBatchHammer{
    @ModifyExpressionValue(method="onPressed",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private List<LivingEntity> aci$singleAdmittedFoe(List<LivingEntity> stock,@Local(argsOnly=true) LivingEntity actor){
        return NightmareStatePress.hammerVictims(stock,actor);
    }
}
