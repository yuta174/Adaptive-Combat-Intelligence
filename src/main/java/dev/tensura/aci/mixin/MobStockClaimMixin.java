package dev.tensura.aci.mixin;

import dev.tensura.aci.StockClaimMemory;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(Mob.class)
abstract class MobStockClaimMixin implements StockClaimMemory {
    @Unique private boolean aci$seenStockClaim;
    @Override public boolean aci$hasSeenStockClaim(){return aci$seenStockClaim;}
    @Override public void aci$rememberStockClaim(){aci$seenStockClaim=true;}
}
