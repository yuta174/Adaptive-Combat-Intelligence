package dev.tensura.aci.mixin;
import dev.tensura.aci.ScopedHazyPetals;
import io.github.manasmods.tensura.entity.TensuraProjectile;
import io.github.manasmods.tensura.entity.magic.misc.HazyBlossomEntity;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(value=HazyBlossomEntity.class,remap=false)
abstract class ScopedHazyPetalBodyMixin extends TensuraProjectile implements ScopedHazyPetals.Carrier {
    @Unique private ScopedHazyPetals.Flower aci$lease;
    ScopedHazyPetalBodyMixin(EntityType<? extends Projectile> t,Level w){super(t,w);}
    public ScopedHazyPetals.Flower aci$flower(){return aci$lease;}
    public boolean aci$flower(ScopedHazyPetals.Flower f){if(aci$lease!=null)return false;aci$lease=f;return true;}
    @Override public boolean shouldBeSaved(){return !ScopedHazyPetals.marked(this)&&super.shouldBeSaved();}
    @Override public boolean saveAsPassenger(CompoundTag tag){return !ScopedHazyPetals.marked(this)&&super.saveAsPassenger(tag);}
    @Inject(method="tick",at=@At("HEAD"),cancellable=true)
    private void aci$leaseLife(CallbackInfo cb){if(!ScopedHazyPetals.tick((HazyBlossomEntity)(Object)this))cb.cancel();}
}
