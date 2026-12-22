package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedAddonRadial;
import io.github.manasmods.manascore.skill.api.ManasSkill;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Pseudo @Mixin(targets="io.github.Memoires.mysticism.ability.skill.unique.MelancholySkill",remap=false)
abstract class ScopedMysticGriefRadialMixin implements ScopedAddonRadial.Hook {
    @Inject(method="onPressed",at=@At("HEAD"),cancellable=true,require=1)
    private void aci$enter(ManasSkillInstance i,LivingEntity a,int k,int m,CallbackInfo cb){
        if(!ScopedAddonRadial.enter(ScopedAddonRadial.GRIEF,i,a,k,m))cb.cancel();
    }
    @WrapOperation(method="onPressed",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private <T extends Entity> List<T> aci$roster(Level w,Class<T> type,AABB b,Predicate<? super T> p,Operation<List<T>> original,ManasSkillInstance i,LivingEntity a,int k,int m){
        return ScopedAddonRadial.roster(ScopedAddonRadial.GRIEF,a,type,b,p,test->original.call(w,type,b,test));
    }
    @WrapOperation(method="onPressed",require=1,at=@At(value="INVOKE",ordinal=1,target="Lnet/minecraft/world/entity/LivingEntity;setDeltaMovement(Lnet/minecraft/world/phys/Vec3;)V"))
    private void aci$motion(LivingEntity t,Vec3 v,Operation<Void> original,ManasSkillInstance i,LivingEntity a,int k,int m){
        ScopedAddonRadial.griefMotion(a,t,v,()->original.call(t,v));
    }
    @WrapOperation(method="onPressed",require=2,at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/effect/template/TensuraMobEffect;addEffect(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;Lio/github/manasmods/manascore/skill/api/ManasSkill;I)Z"))
    private boolean aci$effect(LivingEntity t,MobEffectInstance e,Entity a,ManasSkill s,int m,Operation<Boolean> original){
        return ScopedAddonRadial.griefEffect(t,e,a,s,m,()->original.call(t,e,a,s,m));
    }
}
