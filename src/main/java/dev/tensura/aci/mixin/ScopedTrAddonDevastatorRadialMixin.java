package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedAddonRadial;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Pseudo @Mixin(targets="com.github.dominickwd04.traddon.ability.skill.unique.DevastatorSkill",remap=false)
abstract class ScopedTrAddonDevastatorRadialMixin implements ScopedAddonRadial.Hook {
    @Inject(method="onPressed",at=@At("HEAD"),cancellable=true,require=1)
    private void aci$enter(ManasSkillInstance i,LivingEntity a,int k,int m,CallbackInfo cb){
        if(!ScopedAddonRadial.enter(ScopedAddonRadial.DEVASTATOR,i,a,k,m))cb.cancel();
    }
    @WrapOperation(method="castEndOfDays",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private <T extends Entity> List<T> aci$roster(Level w,Class<T> type,AABB box,Predicate<? super T> p,Operation<List<T>> original,ManasSkillInstance i,LivingEntity a){
        return ScopedAddonRadial.roster(ScopedAddonRadial.DEVASTATOR,a,type,box,p,test->original.call(w,type,box,test));
    }
    @WrapOperation(method="castEndOfDays",require=3,at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/damage/TensuraDamageHelper;directSpiritualHurt(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/Entity;F)Z"))
    private boolean aci$spirit(LivingEntity t,Entity a,float n,Operation<Boolean> original){
        return ScopedAddonRadial.spiritual(t,a,n,()->original.call(t,a,n));
    }
}
