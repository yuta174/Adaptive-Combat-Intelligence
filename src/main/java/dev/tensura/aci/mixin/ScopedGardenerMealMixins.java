package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import com.llamalad7.mixinextras.sugar.Local;
import dev.tensura.aci.ScopedGardenerMeal;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.entity.template.TensuraHumanoidEntity;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.*;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

public final class ScopedGardenerMealMixins {
    private static final String L="Lnet/minecraft/world/entity/LivingEntity;";
    private static final String S="Lnet/minecraft/world/item/ItemStack;";
    private static final String W="Lnet/minecraft/world/level/Level;";
    private static final String H="Lio/github/manasmods/tensura/entity/template/TensuraHumanoidEntity;";
    private static final String F="Lnet/minecraft/world/food/FoodProperties;";
    private static final String D="Lnet/minecraft/core/component/DataComponentType;";
    private static final String E="Lnet/minecraft/world/effect/MobEffectInstance;";
    private static final String I="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;";
    private static final String BIND="getDelayTime("+H+")I";
    private static final String EAT="eat("+W+S+F+")"+S;
    private static final String NEO_ADD="addEffect("+E+"Lnet/minecraft/world/entity/Entity;)Z";
    private static final String EXACT_SET=S+"set("+D+"Ljava/lang/Object;)Ljava/lang/Object;";

    @Pseudo @Mixin(targets=ScopedGardenerMeal.IMPL,remap=false)
    static abstract class Gardener implements ScopedGardenerMeal.Woven {
        @WrapOperation(method="blessing",require=1,at=@At(value="INVOKE",target=
            "Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy("+L+"DD)Z"))
        private boolean aci$gardenerPaidBread(LivingEntity a,double aura,double mp,Operation<Boolean> op){
            return ScopedGardenerMeal.debit(a,aura,mp,()->op.call(a,aura,mp));
        }
        @WrapOperation(method="blessing",require=5,at=@At(value="INVOKE",target=
            "Lio/github/Memoires/mysticism/util/ItemDataUtils;setFlag("+S+"Ljava/lang/String;Z)V"))
        private void aci$gardenerExactFlags(ItemStack s,String key,boolean v,Operation<Void> op,
            ManasSkillInstance root,LivingEntity a,int mode){
            ScopedGardenerMeal.flag(a,s,key,v,()->op.call(s,key,v));
        }
        @WrapOperation(method="blessing",require=3,at=@At(value="INVOKE",target=
            "Lio/github/Memoires/mysticism/util/ItemDataUtils;addLoreLine("+S+"Lnet/minecraft/network/chat/Component;)V"))
        private void aci$gardenerExactLore(ItemStack s,Component c,Operation<Void> op,
            ManasSkillInstance root,LivingEntity a,int mode){
            ScopedGardenerMeal.lore(a,s,c,()->op.call(s,c));
        }
        @WrapMethod(method="blessing("+I+L+"I)V")
        private void aci$gardenerExactNativeBlessingBody(ManasSkillInstance i,LivingEntity a,int mode,Operation<Void> op){
            ScopedGardenerMeal.blessingBody(i,a,mode,()->op.call(i,a,mode));
        }
        @WrapOperation(method="applyBlessingToFoodComponent",require=1,at=@At(value="INVOKE",target=EXACT_SET))
        private static Object aci$gardenerRealProviderFood(ItemStack s,DataComponentType<?> t,Object v,Operation<Object> op){
            return ScopedGardenerMeal.foodWrite(s,t,v,()->op.call(s,t,v));
        }
        @WrapOperation(method="blessing",require=1,at=@At(value="INVOKE",target=I+"setCoolDown(II)V"))
        private void aci$gardenerNativeCooldown(ManasSkillInstance i,int seconds,int mode,Operation<Void> op,
            ManasSkillInstance root,LivingEntity a,int requested){
            ScopedGardenerMeal.cooldown(i,seconds,mode,a,()->op.call(i,seconds,mode));
        }
    }
    @Mixin(targets="io.github.manasmods.tensura.entity.ai.behaviour.misc.HumanoidConsumeItem",remap=false)
    static abstract class SelectMeal {
        @WrapMethod(method=BIND)
        private int aci$gardenerNativeSelection(TensuraHumanoidEntity a,Operation<Integer> op){
            return ScopedGardenerMeal.select(this,a,()->op.call(a));
        }
        @WrapOperation(method=BIND,require=1,at=@At(value="INVOKE",target=S+"copy()"+S,ordinal=1))
        private ItemStack aci$gardenerBeforeChosenStockCopy(ItemStack s,Operation<ItemStack> op,
            @Local(argsOnly=true) TensuraHumanoidEntity a,@Local(index=5) int idx){
            return a instanceof GoblinEntity g?ScopedGardenerMeal.copy(this,g,idx,s,()->op.call(s)):op.call(s);
        }
        @WrapOperation(method=BIND,require=1,at=@At(value="INVOKE",target=H+"startUsingItem(Lnet/minecraft/world/InteractionHand;)V"))
        private void aci$gardenerNativeOffHand(TensuraHumanoidEntity a,InteractionHand h,Operation<Void> op){
            ScopedGardenerMeal.nativeStart(this,a,h,()->op.call(a,h));
        }
        @WrapOperation(method=BIND,require=1,at=@At(value="INVOKE",target=S+"copy()"+S,ordinal=2))
        private ItemStack aci$gardenerNativePrivateCopy(ItemStack s,Operation<ItemStack> op,@Local(argsOnly=true) TensuraHumanoidEntity a){
            return ScopedGardenerMeal.consumingCopy(this,a,s,()->op.call(s));
        }
        @WrapMethod(method="lambda$new$2("+H+")V")
        private void aci$gardenerNativeSaturationWindow(TensuraHumanoidEntity a,Operation<Void> op){
            ScopedGardenerMeal.delayed(this,a,()->op.call(a));
        }
        @WrapOperation(method="lambda$new$2("+H+")V",require=1,at=@At(value="INVOKE",target=S+"get("+D+")Ljava/lang/Object;"))
        private Object aci$gardenerNativeSaturationFood(ItemStack s,DataComponentType<?> t,Operation<Object> op){
            return ScopedGardenerMeal.delayedFood(s,t,()->op.call(s,t));
        }
    }
    @Mixin(value=Item.class,remap=false)
    static abstract class NativeFoodLookup {
        @WrapOperation(method="finishUsingItem("+S+W+L+")"+S,require=1,at=@At(value="INVOKE",target=S+"getFoodProperties("+L+")"+F))
        private FoodProperties aci$gardenerExactConsumedFood(ItemStack s,LivingEntity a,Operation<FoodProperties> op){
            return ScopedGardenerMeal.properties(s,a,()->op.call(s,a));
        }
    }
    @Mixin(value=LivingEntity.class,remap=false)
    static abstract class NativeMeal {
        @WrapMethod(method="completeUsingItem()V")
        private void aci$gardenerWaitForRealMealCompletion(Operation<Void> op){
            ScopedGardenerMeal.finish((LivingEntity)(Object)this,()->op.call());
        }
        @WrapOperation(method="completeUsingItem()V",require=1,at=@At(value="INVOKE",target=S+"finishUsingItem("+W+L+")"+S))
        private ItemStack aci$gardenerExactStockFinish(ItemStack s,Level w,LivingEntity a,Operation<ItemStack> op){
            return ScopedGardenerMeal.consume(s,w,a,()->op.call(s,w,a));
        }
        @WrapOperation(method=EAT,require=1,at=@At(value="INVOKE",target=L+"addEatEffect("+F+")V"))
        private void aci$gardenerOriginalFoodEffects(LivingEntity a,FoodProperties f,Operation<Void> op){
            ScopedGardenerMeal.eat(a,f,()->op.call(a,f));
        }
        @WrapOperation(method=EAT,require=1,at=@At(value="INVOKE",target=S+"consume(I"+L+")V"))
        private void aci$gardenerOriginalBreadSpend(ItemStack s,int n,LivingEntity a,Operation<Void> op){
            ScopedGardenerMeal.decrement(s,n,a,()->op.call(s,n,a));
        }
        @WrapOperation(method="addEatEffect("+F+")V",require=1,at=@At(value="INVOKE",target=L+"addEffect("+E+")Z"))
        private boolean aci$gardenerOfferNativeResistance(LivingEntity a,MobEffectInstance e,Operation<Boolean> op){
            return ScopedGardenerMeal.offer(a,e,()->op.call(a,e));
        }
        @Inject(method=NEO_ADD,at=@At("HEAD"),cancellable=true,require=1)
        private void aci$gardenerSingleNativeCarrier(MobEffectInstance e,Entity source,CallbackInfoReturnable<Boolean> cb){
            if(!ScopedGardenerMeal.beginStatus((LivingEntity)(Object)this,e,source))cb.setReturnValue(false);
        }
        @Inject(method=NEO_ADD,at=@At(value="INVOKE",target="Ljava/util/Map;put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;"),
            cancellable=true,require=1)
        private void aci$gardenerLateAuthenticAdmission(MobEffectInstance e,Entity source,CallbackInfoReturnable<Boolean> cb){
            if(!ScopedGardenerMeal.statusCommit((LivingEntity)(Object)this,e,source,true))cb.setReturnValue(false);
        }
        @Inject(method=NEO_ADD,at=@At(value="INVOKE",target=E+"update("+E+")Z"),cancellable=true,require=1)
        private void aci$gardenerNeverFoldForeign(MobEffectInstance e,Entity source,CallbackInfoReturnable<Boolean> cb){
            if(!ScopedGardenerMeal.statusCommit((LivingEntity)(Object)this,e,source,false))cb.setReturnValue(false);
        }
        @Inject(method="forceAddEffect",at=@At("HEAD"),cancellable=true,require=1)
        private void aci$gardenerNoCarrierReplay(MobEffectInstance e,Entity source,CallbackInfo cb){
            if(!ScopedGardenerMeal.forceStatus(e))cb.cancel();
        }
    }
    private ScopedGardenerMealMixins(){}
}
