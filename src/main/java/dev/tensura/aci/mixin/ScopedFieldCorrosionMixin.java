package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedFieldCorrosion;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.ability.skill.common.CorrosionSkill;
import net.minecraft.core.Holder;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value=CorrosionSkill.class,remap=false)
abstract class ScopedFieldCorrosionMixin{
    @WrapMethod(method="onTouchEntity")
    private boolean aci$fieldHit(ManasSkillInstance i,LivingEntity a,LivingEntity t,DamageSource d,
                                 Changeable<Float> amount,Operation<Boolean> stock){
        return ScopedFieldCorrosion.contact(this,i,a,t,d,amount==null?null:amount.get(),()->stock.call(i,a,t,d,amount));
    }
    @WrapOperation(method="onTouchEntity",require=1,at=@At(value="INVOKE",target=
        "Lio/github/manasmods/tensura/ability/skill/common/CorrosionSkill;isInSlot(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;)Z"))
    private boolean aci$fieldQuery(CorrosionSkill k,LivingEntity a,ManasSkillInstance i,Operation<Boolean> stock){
        return ScopedFieldCorrosion.query(i,a,()->stock.call(k,a,i));
    }
    @WrapOperation(method="onTouchEntity",require=1,at=@At(value="INVOKE",target=
        "Lio/github/manasmods/tensura/effect/template/TensuraMobEffect;addEffect(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/core/Holder;IIZZZLjava/util/UUID;Lio/github/manasmods/manascore/skill/api/ManasSkill;I)Z"))
    private boolean aci$fieldStatus(LivingEntity t,Holder<MobEffect> effect,int n,int amp,boolean ambient,boolean visible,
            boolean icon,java.util.UUID id,ManasSkill source,int mode,Operation<Boolean> stock,ManasSkillInstance i){
        return ScopedFieldCorrosion.install(i,t,source,id,mode,effect,n,amp,
            ()->stock.call(t,effect,n,amp,ambient,visible,icon,id,source,mode));
    }
}
