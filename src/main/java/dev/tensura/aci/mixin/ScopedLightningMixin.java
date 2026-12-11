package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.BlackLightningPress;
import io.github.manasmods.tensura.entity.magic.lightning.TensuraLightningBolt;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.sounds.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value=TensuraLightningBolt.class,remap=false)
abstract class ScopedLightningMixin extends LightningBolt implements BlackLightningPress.Carrier {
    @Unique private static final String ACI_LIGHTNING_ORPHAN="tensura_aci:scoped_black_lightning";
    @Unique private BlackLightningPress.Mark aci$mark;
    @Unique private boolean aci$orphan;
    ScopedLightningMixin(EntityType<? extends LightningBolt> type,Level level){super(type,level);}
    @Override public BlackLightningPress.Mark aci$blackLightningMark(){return aci$mark;}
    @Override public void aci$blackLightningMark(BlackLightningPress.Mark mark){if(aci$mark==null)aci$mark=mark;}
    @Override public boolean aci$blackLightningOrphan(){return aci$orphan;}
    @Unique private TensuraLightningBolt aci$bolt(){return (TensuraLightningBolt)(Object)this;}

    @Override public boolean shouldBeSaved(){return !BlackLightningPress.marked(aci$bolt())&&super.shouldBeSaved();}
    @Override public boolean saveAsPassenger(CompoundTag tag){return !BlackLightningPress.marked(aci$bolt())&&super.saveAsPassenger(tag);}
    @Inject(method="addAdditionalSaveData",at=@At("TAIL"))
    private void aci$forcedSerializationTombstone(CompoundTag tag,CallbackInfo ci){
        if(BlackLightningPress.marked(aci$bolt()))tag.putBoolean(ACI_LIGHTNING_ORPHAN,true);
    }
    @Inject(method="readAdditionalSaveData",at=@At("HEAD"))
    private void aci$loadTombstone(CompoundTag tag,CallbackInfo ci){
        if(tag.getBoolean(ACI_LIGHTNING_ORPHAN))aci$orphan=true;
    }
    @Unique private int aci$life(){return ((VanillaLightningLifeAccessor)(Object)this).aci$vanillaLightningLife();}
    @Inject(method="tick",at=@At("HEAD"),cancellable=true)
    private void aci$abortOrphan(CallbackInfo ci){if(BlackLightningPress.skipTick(aci$bolt(),aci$life()))ci.cancel();}

    @WrapOperation(method="tick",at=@At(value="INVOKE",
        target="Lnet/minecraft/world/level/Level;playSound(Lnet/minecraft/world/entity/player/Player;DDDLnet/minecraft/sounds/SoundEvent;Lnet/minecraft/sounds/SoundSource;FF)V"),require=2)
    private void aci$singleImpactSound(Level level,Player player,double x,double y,double z,SoundEvent sound,SoundSource source,
                                       float volume,float pitch,Operation<Void> original){
        if(BlackLightningPress.impactCue(aci$bolt(),aci$life()))original.call(level,player,x,y,z,sound,source,volume,pitch);
    }
    @WrapOperation(method="tick",at=@At(value="INVOKE",
        target="Lio/github/manasmods/tensura/entity/magic/lightning/TensuraLightningBolt;spawnImpactParticles()V"))
    private void aci$singleImpactVisual(TensuraLightningBolt bolt,Operation<Void> original){
        if(BlackLightningPress.impactCue(bolt,aci$life()))original.call(bolt);
    }
    @WrapOperation(method="doAoEDamage",at=@At(value="INVOKE",
        target="Lio/github/manasmods/tensura/particle/TensuraParticleHelper;addServerParticlesAroundSelf(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/core/particles/ParticleOptions;D)V"))
    private void aci$singleRecipientVisual(Entity recipient,ParticleOptions effect,double extent,Operation<Void> original){
        if(BlackLightningPress.impactCue(aci$bolt(),aci$life()))original.call(recipient,effect,extent);
    }
    @WrapOperation(method="doAoEDamage",at=@At(value="INVOKE",
        target="Lnet/minecraft/world/level/Level;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private <T extends LivingEntity> List<T> aci$onlyCommittedTarget(Level level,Class<T> type,AABB bounds,Predicate<? super T> vanilla,Operation<List<T>> original){
        return BlackLightningPress.marked(aci$bolt())?BlackLightningPress.recipients(aci$bolt(),type,bounds,vanilla)
            :original.call(level,type,bounds,vanilla);
    }
    @WrapOperation(method="doAoEDamage",at=@At(value="INVOKE",
        target="Lio/github/manasmods/tensura/entity/magic/lightning/TensuraLightningBolt;dealDamage(Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean aci$nativeDamage(TensuraLightningBolt bolt,Entity target,Operation<Boolean> original){
        return BlackLightningPress.damage(bolt,target,()->original.call(bolt,target));
    }
    @WrapOperation(method="dealDamage(Lnet/minecraft/world/entity/Entity;FF)Z",at=@At(value="INVOKE",
        target="Lnet/minecraft/world/entity/Entity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private boolean aci$nativeSingleFallback(Entity target,DamageSource source,float damage,Operation<Boolean> original){
        return BlackLightningPress.hurt(target,source,()->original.call(target,source,damage));
    }
    @WrapOperation(method="doAoEDamage",at=@At(value="INVOKE",
        target="Lnet/minecraft/world/entity/Entity;thunderHit(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LightningBolt;)V"))
    private void aci$noIgnitionOrTransformation(Entity target,ServerLevel level,LightningBolt bolt,Operation<Void> original){
        if(!BlackLightningPress.marked(aci$bolt()))original.call(target,level,bolt);
    }
    @Inject(method="placeFireAndMeltGlass",at=@At("HEAD"),cancellable=true)
    private void aci$noTerrainMutation(Vec3 at,int radius,CallbackInfo ci){if(BlackLightningPress.marked(aci$bolt()))ci.cancel();}
}
