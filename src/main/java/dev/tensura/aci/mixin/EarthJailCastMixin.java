package dev.tensura.aci.mixin;
import dev.tensura.aci.GnomeEarthJail;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.magic.spiritual.earth.EarthJailMagic;
import io.github.manasmods.tensura.util.EnergyHelper;
import io.github.manasmods.tensura.util.ObjectSelectionHelper;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value=EarthJailMagic.class,remap=false)
abstract class EarthJailCastMixin {
    @Redirect(method="onRelease",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
    private boolean aci$debit(LivingEntity a,ManasSkillInstance i,int mode){
        return GnomeEarthJail.debit(a,i,mode,()->EnergyHelper.isOutOfEnergy(a,i,mode));
    }
    @Redirect(method="onRelease",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/ObjectSelectionHelper;getTargetingEntity(Lnet/minecraft/world/entity/LivingEntity;DZZ)Lnet/minecraft/world/entity/LivingEntity;"))
    private LivingEntity aci$select(LivingEntity a,double r,boolean x,boolean y){
        return GnomeEarthJail.select(a,ObjectSelectionHelper.getTargetingEntity(a,r,x,y));
    }
    @Redirect(method="onRelease",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private boolean aci$damage(LivingEntity t,DamageSource src,float amount,ManasSkillInstance i,LivingEntity a,int ticks,int key,int mode){
        return GnomeEarthJail.damage(a,t,src,amount,()->t.hurt(src,amount));
    }
    @Redirect(method="onRelease",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;)Z"))
    private boolean aci$effect(LivingEntity t,MobEffectInstance e,ManasSkillInstance i,LivingEntity a,int ticks,int key,int mode){
        return GnomeEarthJail.effect(a,t,e,()->t.addEffect(e));
    }
}
