package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedMysticSpark;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.entity.template.TensuraTamableEntity;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

public final class ScopedMysticSparkMixins {
    private static final String L="Lnet/minecraft/world/entity/LivingEntity;",
        D="Lnet/minecraft/world/damagesource/DamageSource;",
        M="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;",
        C="Lio/github/manasmods/manascore/network/api/util/Changeable;",
        S="Lio/github/manasmods/manascore/skill/api/Skills;",
        EVENT="Ldev/architectury/event/EventResult;",
        CONTAINER="Lnet/neoforged/neoforge/common/damagesource/DamageContainer;",
        HOOK="Lnet/neoforged/neoforge/common/CommonHooks;",
        DAMAGE="onDamageEntity("+M+L+L+D+C+")Z";
    @Mixin(value=TensuraTamableEntity.class,remap=false)
    static abstract class Contact {
        @WrapOperation(method="doHurtTarget(Lnet/minecraft/world/entity/Entity;F)Z",require=1,
            at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/Entity;hurt("+D+"F)Z"))
        private boolean aci$sparkActualNativeMelee(Entity target,DamageSource source,float raw,Operation<Boolean> stock){
            return ScopedMysticSpark.contact((Mob)(Object)this,target,source,raw,()->stock.call(target,source,raw));
        }
    }
    @Mixin(value=LivingEntity.class,remap=false)
    static abstract class Boundary {
        @WrapOperation(method="actuallyHurt",require=1,
            at=@At(value="INVOKE",target=HOOK+"onLivingDamagePre("+L+CONTAINER+")F"))
        private float aci$sameSparkOriginalPre(LivingEntity t,DamageContainer d,Operation<Float> stock){
            return ScopedMysticSpark.pre(t,d,()->stock.call(t,d));
        }
        @WrapOperation(method="actuallyHurt",require=1,
            at=@At(value="INVOKE",target=HOOK+"onLivingDamagePost("+L+CONTAINER+")V"))
        private void aci$sameSparkPositivePost(LivingEntity t,DamageContainer d,Operation<Void> stock){
            ScopedMysticSpark.post(t,d,()->stock.call(t,d));
        }
    }
    @Mixin(targets="io.github.manasmods.manascore.skill.impl.SkillRegistry",remap=false)
    static abstract class Learned {
        @WrapOperation(method="lambda$init$3("+S+L+D+C+")"+EVENT,require=1,
            at=@At(value="INVOKE",target=M+"onDamageEntity("+L+L+D+C+")Z"))
        private static boolean aci$sparkActualLearned(ManasSkillInstance i,LivingEntity a,LivingEntity t,DamageSource d,
                Changeable<Float> box,Operation<Boolean> stock){
            return ScopedMysticSpark.learned(i,a,t,d,box,()->stock.call(i,a,t,d,box));
        }
    }
    @Pseudo @Mixin(targets=ScopedMysticSpark.TYPE,remap=false)
    static abstract class Provider implements ScopedMysticSpark.Woven {
        @WrapMethod(method=DAMAGE)
        private boolean aci$sparkKeepStock(ManasSkillInstance i,LivingEntity a,LivingEntity t,DamageSource d,
                Changeable<Float> box,Operation<Boolean> stock){
            return ScopedMysticSpark.provider(i,a,t,d,box,()->stock.call(i,a,t,d,box));
        }
        @WrapOperation(method=DAMAGE,require=1,at=@At(value="INVOKE",ordinal=0,target=L+"setRemainingFireTicks(I)V"))
        private void aci$onlyOriginalNativeMasteredOnSetter(LivingEntity actual,int ticks,Operation<Void> stock,
                ManasSkillInstance i,LivingEntity a,LivingEntity t,DamageSource d,Changeable<Float> box){
            // actual==t is the pinned native first call's receiver; explicit guard also handles future wrappers.
            if(actual==t)ScopedMysticSpark.fire(i,a,t,d,box,ticks,()->stock.call(actual,ticks));
            else ScopedMysticSpark.fire(i,a,actual,d,box,ticks,()->stock.call(actual,ticks));
        }
    }
    private ScopedMysticSparkMixins(){}
}
