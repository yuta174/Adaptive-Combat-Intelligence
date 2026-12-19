package dev.tensura.aci.mixin;

import dev.tensura.aci.BladeTigerVoice;
import io.github.manasmods.tensura.entity.monster.BladeTigerEntity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value=BladeTigerEntity.class,remap=false)
abstract class BladeTigerVoiceMixin {
    @Inject(method="lambda$getFightTasks$10",at=@At("RETURN"))
    private static void aci$observeOriginalTailSwing(BladeTigerEntity tiger,LivingEntity foe,CallbackInfo c){
        BladeTigerVoice.afterTailSwing(tiger,foe);
    }

    @Inject(method="voiceCannon",at=@At("HEAD"))
    private void aci$deferToOriginalVoice(Vec3 until,CallbackInfo c){
        BladeTigerVoice.stockVoice((BladeTigerEntity)(Object)this);
    }
}
