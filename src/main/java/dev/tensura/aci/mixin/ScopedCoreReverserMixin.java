package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.CoreReverserPulse;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import java.util.Collection;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo @Mixin(targets=CoreReverserPulse.SKILL,remap=false)
public abstract class ScopedCoreReverserMixin implements CoreReverserPulse.Hook {
    @Inject(method="applyDebuffReverse",at=@At("HEAD"),cancellable=true)
    private void aci$begin(LivingEntity actor,CallbackInfoReturnable<Boolean> cb){
        if(!CoreReverserPulse.enter(actor))cb.setReturnValue(false);
    }
    @Inject(method="onEffectAdded",at=@At("HEAD"),cancellable=true)
    private void aci$notContinuous(ManasSkillInstance i,LivingEntity actor,Entity src,Changeable<MobEffectInstance> effect,CallbackInfoReturnable<Boolean> cb){
        if(CoreReverserPulse.suppressIncoming(actor,i))cb.setReturnValue(true);
    }
    @WrapOperation(method="applyDebuffReverse",at=@At(value="INVOKE",target="Ljava/util/List;copyOf(Ljava/util/Collection;)Ljava/util/List;"))
    private List<MobEffectInstance> aci$original(Collection<MobEffectInstance> effects,Operation<List<MobEffectInstance>> stock,LivingEntity a){
        return CoreReverserPulse.scan(a,effects,e->stock.call(e));
    }
    @WrapOperation(method="applyDebuffReverse",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;)Z"))
    private boolean aci$convert(LivingEntity a,MobEffectInstance output,Operation<Boolean> stock){
        return CoreReverserPulse.install(a,output,()->stock.call(a,output));
    }
    @WrapOperation(method="applyDebuffReverse",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;removeEffect(Lnet/minecraft/core/Holder;)Z"))
    private boolean aci$remove(LivingEntity a,Holder<MobEffect> type,Operation<Boolean> stock){
        return CoreReverserPulse.remove(a,type,()->stock.call(a,type));
    }
}
