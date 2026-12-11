package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedFields;
import io.github.manasmods.manascore.skill.api.ManasSkill;
import io.github.manasmods.tensura.entity.magic.field.CurseBindHands;
import java.util.List;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value=CurseBindHands.class,remap=false)
public abstract class CurseBindHandsMixin {
    @Inject(method="tick",at=@At("HEAD"),cancellable=true)
    private void aci$discardOrphan(CallbackInfo ci){
        if(ScopedFields.discardOrphan((CurseBindHands)(Object)this))ci.cancel();
    }
    @WrapOperation(method="tick",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;)Ljava/util/List;"))
    private <T extends Entity> List<T> aci$occupants(Level level,Class<T> type,AABB box,Operation<List<T>> original){
        List<T> targets=ScopedFields.occupants((CurseBindHands)(Object)this,type,box);
        return targets==null?original.call(level,type,box):targets;
    }
    @WrapOperation(method="tick",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/effect/template/TensuraMobEffect;addEffect(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;Lio/github/manasmods/manascore/skill/api/ManasSkill;I)Z"),require=2,allow=2)
    private boolean aci$apply(LivingEntity target,MobEffectInstance effect,Entity caster,ManasSkill skill,int mode,Operation<Boolean> original){
        var field=(CurseBindHands)(Object)this;
        if(!ScopedFields.allowStatus(field,target,effect))return false;
        var before=ScopedFields.before(field,target,effect);
        boolean result=original.call(target,effect,caster,skill,mode);
        ScopedFields.after(field,target,effect,before);
        return result;
    }
}
