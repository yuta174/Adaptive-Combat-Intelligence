package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedHatefulShiver;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.entity.magic.MagicCircle;
import io.github.manasmods.tensura.entity.variant.MagicCircleVariant;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.injection.At;
import java.util.Iterator;
import java.util.List;
import com.mojang.datafixers.util.Pair;

public final class ScopedHatefulShiverMixins {
    private static final String I="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;",
        L="Lnet/minecraft/world/entity/LivingEntity;",D="Lnet/minecraft/world/damagesource/DamageSource;",
        N="Lnet/minecraft/nbt/CompoundTag;",W="Lnet/minecraft/server/level/ServerLevel;";
    private static final String C="Lio/github/manasmods/tensura/entity/magic/MagicCircle;";
    private static final String HELD="onHeld("+I+L+"II)Z",LAUNCH="launch("+W+L+I+L+"I)V",TICK="tickAll(Lnet/minecraft/server/MinecraftServer;)V";
    private ScopedHatefulShiverMixins(){}
    @Pseudo @Mixin(targets=ScopedHatefulShiver.TYPE+"$Shiver",remap=false)
    interface Row extends ScopedHatefulShiver.NativeRow {
        @Accessor("level") ServerLevel aci$shiverWorld();
        @Accessor("target") LivingEntity aci$shiverTarget();
        @Accessor("source") DamageSource aci$shiverSource();
        @Accessor("damage") float aci$shiverRaw();
        @Accessor("encase") int aci$shiverIce();
        @Accessor("lands") long aci$shiverLands();
    }
    @Pseudo @Mixin(targets=ScopedHatefulShiver.TYPE,remap=false)
    abstract static class Spell implements ScopedHatefulShiver.Woven {
        @WrapOperation(method=HELD,require=1,at=@At(value="INVOKE",target=I+"getOrCreateTag()"+N))
        private CompoundTag aci$noGlobalNpcCircleTag(ManasSkillInstance i,Operation<CompoundTag> stock){
            return ScopedHatefulShiver.cueTag(i,()->stock.call(i));
        }
        @WrapOperation(method=HELD,require=1,at=@At(value="INVOKE",target=C+"castMagicCircle("
             +"FILio/github/manasmods/tensura/entity/variant/MagicCircleVariant;"+L+N+"FLnet/minecraft/world/phys/Vec3;"
             +I+"ILcom/mojang/datafixers/util/Pair;)"+C))
        private MagicCircle aci$noLooseNpcCastPresentation(float size,int life,MagicCircleVariant mode,LivingEntity a,CompoundTag n,
             float alpha,Vec3 off,ManasSkillInstance i,int skill,Pair<?,?> cost,Operation<MagicCircle> stock){
            return ScopedHatefulShiver.cue(a,i)?stock.call(size,life,mode,a,n,alpha,off,i,skill,cost):null;
        }
        @WrapOperation(method=HELD,require=1,at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy("+L+I+"I)Z"))
        private boolean aci$oneNativeShiverDebit(LivingEntity a,ManasSkillInstance i,int mode,Operation<Boolean> stock){
            return ScopedHatefulShiver.debit(a,i,mode,()->stock.call(a,i,mode));
        }
        @WrapOperation(method=LAUNCH,require=1,at=@At(value="INVOKE",target="Ljava/util/List;add(Ljava/lang/Object;)Z"))
        private boolean aci$onlyActualNativeDelayedRow(List<?> list,Object row,Operation<Boolean> stock,
            ServerLevel w,LivingEntity a,ManasSkillInstance i,LivingEntity t,int mode){
            return ScopedHatefulShiver.queue(list,row,w,a,i,t,mode,()->stock.call(list,row));
        }
        @WrapOperation(method=LAUNCH,require=1,at=@At(value="INVOKE",target=I+"addMasteryPoint("+L+")V"))
        private void aci$masteryOnlyForRealQueuedBody(ManasSkillInstance i,LivingEntity a,Operation<Void> stock){
            if(ScopedHatefulShiver.output(a,i))stock.call(i,a);
        }
        @WrapOperation(method=LAUNCH,require=1,at=@At(value="INVOKE",target=I+"setCoolDown(II)V"))
        private void aci$genuineShiverCooldown(ManasSkillInstance i,int cd,int mode,Operation<Void> stock){
            ScopedHatefulShiver.cooldown(i,cd,mode,()->stock.call(i,cd,mode));
        }
        @WrapMethod(method=TICK)
        private static void aci$realNativePendingShivers(MinecraftServer s,Operation<Void> stock){
            ScopedHatefulShiver.tickRows(s,()->stock.call(s));
        }
        @WrapOperation(method=TICK,require=1,at=@At(value="INVOKE",target="Ljava/util/Iterator;next()Ljava/lang/Object;"))
        private static Object aci$observeExactStockShiver(Iterator<?> it,Operation<Object> stock){
            return ScopedHatefulShiver.observe(stock.call(it));
        }
        @WrapOperation(method=TICK,require=1,at=@At(value="FIELD",opcode=Opcodes.PUTFIELD,target=L+"invulnerableTime:I"))
        private static void aci$stageActualNativeShiverZero(LivingEntity t,int n,Operation<Void> stock){
            ScopedHatefulShiver.iframeOffer(t,n,()->stock.call(t,n));
        }
        @WrapOperation(method=TICK,require=1,at=@At(value="INVOKE",target=L+"hurt("+D+"F)Z"))
        private static boolean aci$onlyNativeSameShiverDamage(LivingEntity t,DamageSource d,float n,Operation<Boolean> stock){
            return ScopedHatefulShiver.damage(t,d,n,()->stock.call(t,d,n));
        }
        @WrapOperation(method=TICK,require=1,at=@At(value="INVOKE",target=L+"addEffect(Lnet/minecraft/world/effect/MobEffectInstance;)Z"))
        private static boolean aci$actualOriginalIceEncased(LivingEntity t,MobEffectInstance e,Operation<Boolean> stock){
            return ScopedHatefulShiver.encase(t,e,()->stock.call(t,e));
        }
    }
}
