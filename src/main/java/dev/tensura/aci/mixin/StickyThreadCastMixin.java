package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.StickyThreadPress;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.skill.extra.StickySteelThreadSkill;
import net.minecraft.sounds.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value=StickySteelThreadSkill.class,remap=false)
abstract class StickyThreadCastMixin {
    @Inject(method="onPressed",at=@At("HEAD"),cancellable=true)
    private void aci$claim(ManasSkillInstance skill,LivingEntity actor,int key,int mode,CallbackInfo ci){
        if(!StickyThreadPress.claim(actor,skill,key,mode))ci.cancel();
    }
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",
        target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
    private boolean aci$debit(LivingEntity caster,ManasSkillInstance instance,int requestedMode,Operation<Boolean> original,
                             ManasSkillInstance skill,LivingEntity actor,int key,int mode){
        if(StickyThreadPress.scoped(actor)&&(caster!=actor||instance!=skill||requestedMode!=mode))return true;
        return StickyThreadPress.debit(actor,skill,key,mode,()->original.call(caster,instance,requestedMode));
    }
    @WrapOperation(method="shootWebBullet",at=@At(value="INVOKE",
        target="Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean aci$stage(Level level,Entity shot,Operation<Boolean> original,LivingEntity actor,Level expected,ItemStack ammo){
        return StickyThreadPress.scoped(actor)?StickyThreadPress.stage(level,shot,actor,child->original.call(level,child))
            :original.call(level,shot);
    }
    @WrapOperation(method="shootWebBullet",at=@At(value="INVOKE",
        target="Lnet/minecraft/world/level/Level;playSound(Lnet/minecraft/world/entity/player/Player;DDDLnet/minecraft/sounds/SoundEvent;Lnet/minecraft/sounds/SoundSource;FF)V"))
    private void aci$cue(Level level,Player player,double x,double y,double z,SoundEvent sound,SoundSource source,float volume,float pitch,
                         Operation<Void> original,LivingEntity actor,Level expected,ItemStack ammo){
        StickyThreadPress.cue(actor,()->original.call(level,player,x,y,z,sound,source,volume,pitch));
    }
}
