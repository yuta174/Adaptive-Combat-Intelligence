package dev.tensura.aci.mixin;

import java.util.Optional;
import java.util.UUID;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.world.entity.TamableAnimal;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Read original tracked owner and tame flags; effective getters are modified by Tensura. */
@Mixin(TamableAnimal.class)
public interface TamableOwnershipAccessor {
    @Accessor("DATA_OWNERUUID_ID") static EntityDataAccessor<Optional<UUID>> aci$ownerUuid(){throw new AssertionError();}
    @Accessor("DATA_FLAGS_ID") static EntityDataAccessor<Byte> aci$tameFlags(){throw new AssertionError();}
}
