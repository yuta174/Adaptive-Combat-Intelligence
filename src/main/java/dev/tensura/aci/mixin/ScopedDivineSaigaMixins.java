package dev.tensura.aci.mixin;

import com.github.hvnbael.trnightmare.ability.skill.unique.DivineLightningSkill;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedDivineSaiga;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

public final class ScopedDivineSaigaMixins {
    private static final String L="Lnet/minecraft/world/entity/LivingEntity;", I="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;",
        DS="Lnet/minecraft/world/damagesource/DamageSource;", E="Lnet/minecraft/world/entity/Entity;",
        TYPE="Lcom/github/hvnbael/trnightmare/ability/skill/unique/DivineLightningSkill;",
        CORE="Lcom/github/hvnbael/trnightmare/ability/skill/unique/divinelightning/DivineLightningCombat;",
        PRESS="onPressed("+I+L+"II)V", SAIGA="saiga("+TYPE+I+L+")V", ZAP="zap("+L+DS+"F)V";

    @Pseudo @Mixin(targets=ScopedDivineSaiga.TYPE,remap=false)
    abstract static class Skill implements ScopedDivineSaiga.Woven {
        @WrapOperation(method=PRESS,require=1,at=@At(value="INVOKE",target=CORE+SAIGA))
        private void aci$exactSaiga(DivineLightningSkill skill,ManasSkillInstance i,LivingEntity a,Operation<Void> stock,
                                   ManasSkillInstance original,LivingEntity caster,int key,int mode){
            if(ScopedDivineSaiga.entered(caster,original,key,mode))
                ScopedDivineSaiga.body(skill,i,a,()->stock.call(skill,i,a));
        }
    }

    @Pseudo @Mixin(targets=ScopedDivineSaiga.RUNTIME,remap=false)
    abstract static class Combat {
        @WrapOperation(method=SAIGA,require=1,at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy("+L+"DD)Z"))
        private static boolean aci$exactActualFee(LivingEntity a,double aura,double mp,Operation<Boolean> stock){
            return ScopedDivineSaiga.debit(a,aura,mp,()->stock.call(a,aura,mp));
        }
        @WrapOperation(method=SAIGA,require=2,at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
        private static <T extends Entity> List<T> aci$exactStockDamageAndFlashSets(Level w,Class<T> type,AABB b,Predicate<? super T> p,Operation<List<T>> stock,
                                DivineLightningSkill skill,ManasSkillInstance i,LivingEntity a){
            return ScopedDivineSaiga.targets(a,w,type,b,()->stock.call(w,type,b,p));
        }
        @WrapOperation(method=SAIGA,require=1,at=@At(value="INVOKE",target=CORE+ZAP))
        private static void aci$exactOriginalZap(LivingEntity t,DamageSource d,float n,Operation<Void> stock,
                                 DivineLightningSkill skill,ManasSkillInstance i,LivingEntity a){
            ScopedDivineSaiga.zap(a,t,d,n,()->stock.call(t,d,n));
        }
        @WrapOperation(method=ZAP,require=1,at=@At(value="FIELD",target=L+"invulnerableTime:I",opcode=Opcodes.PUTFIELD))
        private static void aci$originalTimer(LivingEntity t,int n,Operation<Void> stock,LivingEntity original,DamageSource d,float raw){
            ScopedDivineSaiga.reset(t,n,d,()->stock.call(t,n));
        }
        @WrapOperation(method=ZAP,require=1,at=@At(value="INVOKE",target=L+"hurt("+DS+"F)Z"))
        private static boolean aci$originalHurt(LivingEntity t,DamageSource d,float n,Operation<Boolean> stock){
            return ScopedDivineSaiga.hurt(t,d,n,()->stock.call(t,d,n));
        }
        @WrapOperation(method=SAIGA,require=1,at=@At(value="INVOKE",target=L+"addEffect(Lnet/minecraft/world/effect/MobEffectInstance;"+E+")Z"))
        private static boolean aci$realOriginalBlind(LivingEntity t,MobEffectInstance e,Entity from,Operation<Boolean> stock,
                                 DivineLightningSkill skill,ManasSkillInstance i,LivingEntity a){
            return ScopedDivineSaiga.blind(a,t,e,from,()->stock.call(t,e,from));
        }
    }
}
