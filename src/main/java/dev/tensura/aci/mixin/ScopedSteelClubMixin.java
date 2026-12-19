package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedChantedSteel;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
@Pseudo
@Mixin(targets=ScopedChantedSteel.CLUB,remap=false)
public abstract class ScopedSteelClubMixin {
    private static final String ROOT="Lcom/github/hvnbael/trnightmare/ability/magic/earth/steel/SteelMagic;";
    @WrapOperation(method="cast",at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private <T extends Entity> List<T> aci$targets(ServerLevel l,Class<T> type,AABB b,Predicate<? super T> predicate,
             Operation<List<T>> call,ServerLevel in,ManasSkillInstance i,LivingEntity caster,int mode){
        return ScopedChantedSteel.filter(ScopedChantedSteel.club(caster,i,mode),call.call(l,type,b,predicate));
    }
    @WrapOperation(method="cast",at=@At(value="INVOKE",target=ROOT+"hurt(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private boolean aci$hurt(LivingEntity t,DamageSource d,float amount,Operation<Boolean> call,
                            ServerLevel l,ManasSkillInstance i,LivingEntity caster,int mode){
        return ScopedChantedSteel.damage(ScopedChantedSteel.club(caster,i,mode),t,d,amount,()->call.call(t,d,amount));
    }
    @WrapOperation(method="cast",at=@At(value="INVOKE",target=ROOT+"pushAlong(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/phys/Vec3;D)V"))
    private void aci$push(LivingEntity t,Vec3 dir,double strength,Operation<Void> call,
                          ServerLevel l,ManasSkillInstance i,LivingEntity caster,int mode){
        if(ScopedChantedSteel.clubPush(ScopedChantedSteel.club(caster,i,mode),t))call.call(t,dir,strength);
    }
}
