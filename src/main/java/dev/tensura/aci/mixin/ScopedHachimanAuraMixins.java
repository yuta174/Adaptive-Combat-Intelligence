package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedHachimanAura;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;

public final class ScopedHachimanAuraMixins {
    private static final String L="Lnet/minecraft/world/entity/LivingEntity;",
        D="Lnet/minecraft/world/damagesource/DamageSource;",I="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;",
        H="Lnet/neoforged/neoforge/registries/DeferredHolder;",R="Lnet/minecraft/resources/ResourceLocation;",
        C="Lcom/github/hvnbael/trnightmare/ability/skill/ultimate/hachiman/HachimanCore;",
        SLOT=C+"slotted("+L+H+")"+I;
    @Pseudo @Mixin(targets=ScopedHachimanAura.PKG+"HachimanAuraSkill",remap=false)
    abstract static class Child implements ScopedHachimanAura.Woven {}
    @Pseudo @Mixin(targets=ScopedHachimanAura.PKG+"HachimanEvents",remap=false)
    abstract static class Events {
        @WrapOperation(method="onActivate",at=@At(value="INVOKE",target=SLOT),require=1)
        private static ManasSkillInstance aci$readActivationSlot(LivingEntity a,DeferredHolder<?,?> h,
            Operation<ManasSkillInstance> stock,ManasSkillInstance art,LivingEntity original,int mode){
            return ScopedHachimanAura.onActivateSlot(a,h,art,mode,()->stock.call(a,h));
        }
        @WrapOperation(method="onActivate",at=@At(value="INVOKE",target=C+"recordUse("+L+R+")V"),require=1)
        private static void aci$observeNativeUse(LivingEntity a,ResourceLocation id,Operation<Void> stock){
            ScopedHachimanAura.requested(a,id,()->stock.call(a,id));
        }
        @WrapOperation(method="onStrike",at=@At(value="INVOKE",target=C+"amplify("+L+D+"F)F"),require=1)
        private static float aci$realIncoming(LivingEntity a,DamageSource d,float n,Operation<Float> stock,LivingIncomingDamageEvent e){
            return ScopedHachimanAura.amplify(a,d,n,e,()->stock.call(a,d,n));
        }
    }
    @Pseudo @Mixin(targets=ScopedHachimanAura.PKG+"HachimanCore",remap=false)
    abstract static class Core {
        @WrapOperation(method="recordUse",at=@At(value="INVOKE",target="Ljava/util/Map;computeIfAbsent(Ljava/lang/Object;Ljava/util/function/Function;)Ljava/lang/Object;"),require=1)
        private static Object aci$nativeMap(Map<?,?> map,Object key,Function<?,?> make,Operation<Object> stock,LivingEntity a,ResourceLocation id){
            return ScopedHachimanAura.nativeMap(map,key,a,id,m->stock.call(m,key,make));
        }
        @WrapOperation(method="amplify",at=@At(value="INVOKE",target=SLOT),require=1)
        private static ManasSkillInstance aci$readHitSlot(LivingEntity a,DeferredHolder<?,?> h,Operation<ManasSkillInstance> stock,
            LivingEntity original,DamageSource d,float n){
            return ScopedHachimanAura.amplifierSlot(a,h,d,()->stock.call(a,h));
        }
        @WrapOperation(method="stacks",at=@At(value="INVOKE",target="Ljava/util/Map;get(Ljava/lang/Object;)Ljava/lang/Object;"),require=1)
        private static Object aci$originalRead(Map<?,?> map,Object id,Operation<Object> stock,LivingEntity a){
            return ScopedHachimanAura.nativeRead(map,id,a,()->stock.call(map,id));
        }
    }
    private ScopedHachimanAuraMixins(){}
}
