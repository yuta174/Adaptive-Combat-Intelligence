package dev.tensura.aci.mixin;
import dev.tensura.aci.SlimeDigestion;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.skill.intrinsic.AbsorbDissolveSkill;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(value=AbsorbDissolveSkill.class,remap=false) abstract class SlimeDigestionMixin {
    @com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation(method="onPressed",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;getMainHandItem()Lnet/minecraft/world/item/ItemStack;"))
    private net.minecraft.world.item.ItemStack aci$chosenFood(LivingEntity actor,com.llamalad7.mixinextras.injector.wrapoperation.Operation<net.minecraft.world.item.ItemStack> original){
        return SlimeDigestion.scoped(actor)?SlimeDigestion.nativeFood(actor):original.call(actor);
    }
    @Inject(method="onPressed",at=@At("HEAD"),cancellable=true)
    private void aci$guardFood(ManasSkillInstance i,LivingEntity a,int k,int m,CallbackInfo ci){
        if(!SlimeDigestion.admit(a,i,k,m))ci.cancel();
    }
}
