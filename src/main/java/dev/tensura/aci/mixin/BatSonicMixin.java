package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.BatSonicPress;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.skill.intrinsic.UltrasonicWavesSkill;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(value=UltrasonicWavesSkill.class,remap=false)
abstract class BatSonicMixin {
 @Inject(method="onPressed",at=@At("HEAD"),cancellable=true)
 private void aci$scopeStart(ManasSkillInstance i,LivingEntity a,int key,int mode,CallbackInfo c){if(!BatSonicPress.enter(a,i,key,mode))c.cancel();}
 @WrapOperation(method="onPressed",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
 private boolean aci$cost(LivingEntity a,ManasSkillInstance i,int mode,Operation<Boolean> original){
  return BatSonicPress.debit(a,i,mode,()->original.call(a,i,mode));
 }
 @WrapOperation(method="onPressed",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
 private <T extends LivingEntity> List<T> aci$foeOnly(Level l,Class<T> c,AABB box,Predicate<? super T> filter,Operation<List<T>> nativeScan,
  ManasSkillInstance i,LivingEntity actor,int key,int mode){
  return BatSonicPress.recipients(actor,l,c,box,filter,()->nativeScan.call(l,c,box,filter));
 }
 @WrapOperation(method="onPressed",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
 private boolean aci$oneHit(LivingEntity target,DamageSource source,float amount,Operation<Boolean> base,
  ManasSkillInstance i,LivingEntity actor,int key,int mode){
  return BatSonicPress.damage(actor,target,source,amount,()->base.call(target,source,amount));
 }
}
