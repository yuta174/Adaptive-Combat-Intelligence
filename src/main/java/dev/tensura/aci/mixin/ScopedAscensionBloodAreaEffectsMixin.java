package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.AscensionBlood;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;

@Pseudo @Mixin(targets="com.simplygray.tensuraaddon.entity.BloodSpellEntity",remap=false)
public abstract class ScopedAscensionBloodAreaEffectsMixin extends Entity {
    private static final String BODY="Lcom/simplygray/tensuraaddon/entity/BloodSpellEntity;";
    protected ScopedAscensionBloodAreaEffectsMixin(EntityType<?> type,Level level){super(type,level);}
    @WrapOperation(method="cast",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private static boolean aci$scopedSpawn(Level level,Entity body,Operation<Boolean> stock,@Coerce Object kind,
        LivingEntity actor,LivingEntity target,DamageSource d,float size,float size2,float damage,float heal){
        return AscensionBlood.areaSpawn(level,body,actor,d,damage,heal,()->stock.call(level,body));
    }
    @WrapOperation(method={"tickWave","tickZone"},at=@At(value="INVOKE",
        target="Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private <T extends Entity> List<T> aci$originalOnly(ServerLevel w,Class<T> type,AABB box,Predicate<? super T> filter,Operation<List<T>> stock){
        return AscensionBlood.areaTargets(this,()->stock.call(w,type,box,filter));
    }
    @WrapOperation(method={"tickWave","tickZone"},at=@At(value="INVOKE",target=BODY+"hurt(Lnet/minecraft/world/entity/LivingEntity;F)F"))
    private float aci$contact(@Coerce Object body,LivingEntity t,float damage,Operation<Float> stock){
        return AscensionBlood.areaWrite(this,t)?stock.call(body,t,damage):0f;
    }
    @WrapOperation(method="tickWave",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;push(DDD)V"))
    private void aci$wavePush(LivingEntity t,double x,double y,double z,Operation<Void> stock){
        if(AscensionBlood.areaWrite(this,t))stock.call(t,x,y,z);
    }
    @WrapOperation(method="tickZone",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;heal(F)V"))
    private void aci$lifeSteal(LivingEntity a,float amount,Operation<Void> stock){
        if(AscensionBlood.areaHeal(this,a,amount))stock.call(a,amount);
    }
    @Override public boolean shouldBeSaved(){return !AscensionBlood.areaNoSave(this)&&super.shouldBeSaved();}
    @Override public boolean saveAsPassenger(CompoundTag tag){return !AscensionBlood.areaNoSave(this)&&super.saveAsPassenger(tag);}
}
