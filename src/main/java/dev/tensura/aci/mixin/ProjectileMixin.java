package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import dev.tensura.aci.ProjectileSpells;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.EntityEvents.ProjectileHitResult;
import io.github.manasmods.tensura.ability.TensuraSkill;
import net.minecraft.world.entity.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
@Mixin(targets="io.github.manasmods.tensura.entity.TensuraProjectile",remap=false)
public abstract class ProjectileMixin {
    @Inject(method="setSkill(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;Lio/github/manasmods/tensura/ability/TensuraSkill;I)V",at=@At("RETURN"),remap=false)
    private void aci$mark(LivingEntity caster,ManasSkillInstance instance,TensuraSkill skill,int mode,CallbackInfo ci){ProjectileSpells.mark((Entity)(Object)this,caster,instance,mode);}
    @Inject(method="shouldGrief",at=@At("HEAD"),cancellable=true,remap=false)
    private void aci$noGrief(CallbackInfoReturnable<Boolean> cir){if(ProjectileSpells.marked((Entity)(Object)this))cir.setReturnValue(false);}
    @Inject(method="hitEntity",at=@At("HEAD"),cancellable=true,remap=false)
    private void aci$guardHit(Entity target, ProjectileHitResult result, CallbackInfoReturnable<Boolean> cir,
                              @Share("aciImpact") LocalRef<ProjectileSpells.Impact> impact) {
        Entity projectile = (Entity)(Object)this;
        if (!ProjectileSpells.allow(projectile, target)) {
            cir.setReturnValue(false);
        } else if (result != ProjectileHitResult.PASS) {
            impact.set(ProjectileSpells.beforeHit(projectile, target));
        }
    }
    @Inject(method="hitEntity",at=@At("RETURN"),remap=false)
    private void aci$observe(Entity target, ProjectileHitResult result, CallbackInfoReturnable<Boolean> cir,
                             @Share("aciImpact") LocalRef<ProjectileSpells.Impact> impact) {
        ProjectileSpells.hit((Entity)(Object)this, target, impact.get());
    }
}
