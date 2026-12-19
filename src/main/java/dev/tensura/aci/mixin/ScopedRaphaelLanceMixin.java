package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ProjectileSpells;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.injection.At;
import dev.tensura.aci.RaphaelBodies;
import io.github.manasmods.tensura.entity.projectile.TensuraFlyingProjectile;
import io.github.manasmods.tensura.entity.projectile.magic.LightningLanceProjectile;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value=LightningLanceProjectile.class,remap=false)
abstract class ScopedRaphaelLanceMixin extends TensuraFlyingProjectile {
    ScopedRaphaelLanceMixin(EntityType<? extends Projectile> type,Level level){super(type,level);}
    @Override public boolean shouldBeSaved(){return !RaphaelBodies.marked(this)&&super.shouldBeSaved();}
    @Override public boolean saveAsPassenger(CompoundTag tag){return !RaphaelBodies.marked(this)&&super.saveAsPassenger(tag);}
    @WrapMethod(method="tick")
    private void aci$recheckLinkIncludingPassenger(Operation<Void> original){
        if(!RaphaelBodies.flight(this)||!ProjectileSpells.expandedLanceFlight(this)){discard();return;}
        original.call();
    }
    @WrapOperation(method="tick",at=@At(value="INVOKE",
        target="Lio/github/manasmods/tensura/entity/projectile/magic/LightningLanceProjectile;dealDamage(Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean aci$verifyAttachedDamage(LightningLanceProjectile shot,Entity target,Operation<Boolean> original) {
        return ProjectileSpells.expandedLanceContact(shot,target)&&original.call(shot,target);
    }
}
