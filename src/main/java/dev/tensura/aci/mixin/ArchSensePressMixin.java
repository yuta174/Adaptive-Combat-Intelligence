package dev.tensura.aci.mixin;
import dev.tensura.aci.ArchMagicSense;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.skill.extra.MagicSenseSkill;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(value=MagicSenseSkill.class,remap=false)
abstract class ArchSensePressMixin {
 @Inject(method="onPressed",at=@At("HEAD"),cancellable=true)
 private void aci$guard(ManasSkillInstance i,LivingEntity e,int key,int mode,CallbackInfo c){if(!ArchMagicSense.allowPress(e,i,key,mode))c.cancel();}
 @Inject(method="onTick",at=@At("HEAD"),cancellable=true)
 private void aci$boundedTick(ManasSkillInstance i,LivingEntity e,CallbackInfo c){if(ArchMagicSense.nativeTick(e,i))c.cancel();}
}
