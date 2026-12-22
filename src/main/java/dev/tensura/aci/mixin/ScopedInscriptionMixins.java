package dev.tensura.aci.mixin;

import com.github.hvnbael.trnightmare.feature.spellcraft.SpellContext;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedInscribedBursts;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.impl.SkillStorage;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

public final class ScopedInscriptionMixins {
    @Mixin(value=SkillStorage.class,remap=false)
    abstract static class Selection {
        @WrapOperation(method="startHoldSkill(Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;II)Z",
            at=@At(value="INVOKE",target="Lio/github/manasmods/manascore/network/api/util/Changeable;get()Ljava/lang/Object;"),require=1)
        private Object aci$inscription(Changeable<?> q,Operation<Object> stock,ManasSkillInstance i){
            return ScopedInscribedBursts.selected(((SkillStorage)(Object)this).getOwner(),i,stock.call(q));
        }
    }
    @Pseudo @Mixin(targets=ScopedInscribedBursts.ROOT+"CustomSpellMagic",remap=false)
    abstract static class MagicInput implements ScopedInscribedBursts.InputHook {
        @Inject(method="onHeld",at=@At("HEAD"),cancellable=true,require=1)
        private void aci$chant(ManasSkillInstance i,LivingEntity a,int ticks,int mode,CallbackInfoReturnable<Boolean> result){
            if(!ScopedInscribedBursts.hold(i,a,ticks,mode))result.setReturnValue(false);
        }
        @Inject(method="onRelease",at=@At("HEAD"),cancellable=true,require=1)
        private void aci$release(ManasSkillInstance i,LivingEntity a,int ticks,int key,int mode,CallbackInfo cb){
            if(!ScopedInscribedBursts.release(i,a,ticks,key,mode))cb.cancel();
        }
        @WrapOperation(method="onRelease",require=1,at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
        private boolean aci$cost(LivingEntity a,ManasSkillInstance i,int mode,Operation<Boolean> nativeSpend){
            return ScopedInscribedBursts.spend(a,i,mode,()->nativeSpend.call(a,i,mode));
        }
        @WrapOperation(method="onRelease",require=1,at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/feature/spellcraft/SpellExecutor;cast(Lcom/github/hvnbael/trnightmare/feature/spellcraft/SpellContext;)V"))
        private void aci$burst(SpellContext ctx,Operation<Void> original){
            ScopedInscribedBursts.invoke(ctx,ctx.caster,()->original.call(ctx));
        }
    }
    @Pseudo @Mixin(targets=ScopedInscribedBursts.ROOT+"SpellcraftProjectile",remap=false)
    abstract static class Body implements ScopedInscribedBursts.BodyHook {
        @WrapOperation(method="spawn",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
        private static boolean aci$launch(net.minecraft.server.level.ServerLevel w,net.minecraft.world.entity.Entity e,Operation<Boolean> stock,SpellContext ctx){
            return ScopedInscribedBursts.insert(ctx,w,e,()->stock.call(w,e));
        }
        @Inject(method="tick",at=@At("HEAD"),cancellable=true,require=1)
        private void aci$boundFlight(CallbackInfo cb){
            if(!ScopedInscribedBursts.advance((net.minecraft.world.entity.Entity)(Object)this))cb.cancel();
        }
        @WrapOperation(method="tick",require=1,at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/feature/spellcraft/SpellExecutor;strike(Lcom/github/hvnbael/trnightmare/feature/spellcraft/SpellContext;Lnet/minecraft/world/entity/LivingEntity;Ljava/util/Set;)V"))
        private void aci$oneStrike(SpellContext ctx,LivingEntity t,java.util.Set<?> hit,Operation<Void> original){
            ScopedInscribedBursts.strike((net.minecraft.world.entity.Entity)(Object)this,ctx,t,()->original.call(ctx,t,hit));
        }
    }
    @Pseudo @Mixin(targets=ScopedInscribedBursts.ROOT+"SpellExecutor",remap=false)
    abstract static class Effect {
        @Inject(method="affect",at=@At("HEAD"),cancellable=true,require=1)
        private static void aci$recipient(SpellContext ctx,LivingEntity target,float factor,CallbackInfoReturnable<Float> cir){
            if(!ScopedInscribedBursts.affect(ctx,target))cir.setReturnValue(0F);
        }
    }
}
