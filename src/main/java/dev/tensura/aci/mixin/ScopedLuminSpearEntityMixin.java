package dev.tensura.aci.mixin;
import com.github.hvnbael.trnightmare.ability.magic.light.AbstractLuminMagic;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedLumin;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
@Pseudo
@Mixin(targets=ScopedLumin.SPEAR,remap=false)
public abstract class ScopedLuminSpearEntityMixin {
    @WrapOperation(method="fire",at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private static boolean aci$commit(ServerLevel w,Entity projectile,Operation<Boolean> stock,ServerLevel world,
        LivingEntity caster,ManasSkillInstance skill,AbstractLuminMagic magic,int mode,float hit,float burst,double radius,
        double knockback,Vec3 position,Vec3 direction,double speed,double range){
        return w==world&&ScopedLumin.spearSpawn(w,projectile,caster,skill,magic,mode,hit,burst,radius,knockback,
            position,direction,speed,range,()->stock.call(w,projectile));
    }
    @WrapMethod(method="strike")
    private void aci$nativeOnlyFirstFoe(ServerLevel world,LivingEntity caster,LivingEntity victim,Vec3 point,Vec3 direction,
                                       Operation<Void> stock){
        ScopedLumin.spearStrike((Entity)(Object)this,caster,victim,()->stock.call(world,caster,victim,point,direction));
    }
    @WrapOperation(method="strike",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/SplitMagicDamage;hurt(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;FZ)Z"))
    private boolean aci$guardContact(LivingEntity t,DamageSource d,float damage,boolean mode,Operation<Boolean> stock){
        return ScopedLumin.spearDamage((Entity)(Object)this,t,d,damage,()->stock.call(t,d,damage,mode));
    }
}
