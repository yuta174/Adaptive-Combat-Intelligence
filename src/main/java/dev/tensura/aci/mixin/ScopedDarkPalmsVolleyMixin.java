package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedNativeAuraVolleys;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
@Mixin(targets=ScopedNativeAuraVolleys.DRK,remap=false)
abstract class ScopedDarkPalmsVolleyMixin implements ScopedNativeAuraVolleys.DarkHook {
    @WrapOperation(method={"onPressed","onHeld","onRelease"},require=3,at=@At(value="INVOKE",target="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;getOrCreateTag()Lnet/minecraft/nbt/CompoundTag;"))
    private CompoundTag aci$ownedWindup(ManasSkillInstance i,Operation<CompoundTag> stock){
        return ScopedNativeAuraVolleys.charge(i,()->stock.call(i));
    }
    @WrapMethod(method="onRelease")
    private void aci$exactRelease(ManasSkillInstance i,LivingEntity a,int ticks,int key,int mode,Operation<Void> stock){
        ScopedNativeAuraVolleys.nativeRelease(i,a,ticks,key,mode,()->stock.call(i,a,ticks,key,mode));
    }
    @WrapOperation(method="onRelease",require=1,at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;IF)Z"))
    private boolean aci$payNativeTier(LivingEntity a,ManasSkillInstance i,int mode,float tier,Operation<Boolean> stock){
        return ScopedNativeAuraVolleys.debit(a,i,mode,tier,()->stock.call(a,i,mode,tier));
    }
    @WrapOperation(method="spawnAuraBullets",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean aci$actualPalmsRoster(Level w,Entity body,Operation<Boolean> stock,ManasSkillInstance i,LivingEntity a,Vec3 point,int count,int mode){
        return ScopedNativeAuraVolleys.place(w,body,i,a,point,count,mode,()->stock.call(w,body));
    }
}
