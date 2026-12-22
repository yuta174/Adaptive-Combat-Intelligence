package dev.tensura.aci.mixin;
import dev.tensura.aci.NightmareStatePress;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Pseudo @Mixin(targets={
    "com.github.hvnbael.trnightmare.ability.skill.ultimate.AstraeaSkill",
    "com.github.hvnbael.trnightmare.ability.skill.ultimate.hachiman.HachimanSkill",
    "com.github.hvnbael.trnightmare.ability.skill.extra.HolyDemonicInversionSkill",
    "com.github.hvnbael.trnightmare.ability.skill.intrinsic.SizeCondenseSkill"},remap=false)
abstract class NightmareStatePressMixin implements NightmareStatePress.Woven {
    @Inject(method="onPressed",at=@At("HEAD"),cancellable=true,require=1)
    private void aci$approvedNativeMode(ManasSkillInstance i,LivingEntity a,int key,int mode,CallbackInfo ci){
        if(!NightmareStatePress.enter(this,i,a,key,mode))ci.cancel();
    }
}
