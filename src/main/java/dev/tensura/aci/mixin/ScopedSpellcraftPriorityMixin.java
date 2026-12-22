package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.tensura.aci.SpellcraftPriority;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.Coerce;

@Pseudo @Mixin(targets=SpellcraftPriority.PROVIDER,remap=false)
abstract class ScopedSpellcraftPriorityMixin {
    @WrapMethod(method="chant")
    private static void aci$stockChantOwner(ServerLevel level,Mob actor,@Coerce Object row,Operation<Void> stock){
        SpellcraftPriority.chant(level,actor,row,()->stock.call(level,actor,row));
    }
}
