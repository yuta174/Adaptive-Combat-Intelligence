package dev.tensura.aci.mixin;

import com.github.hvnbael.trnightmare.ability.magic.dualdragon.HybridDragon;
import com.github.hvnbael.trnightmare.ability.magic.dualdragon.HybridModeMagic;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.tensura.aci.ScopedNightmareHybrids;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.*;

@Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.dualdragon.HybridDragon$Active",remap=false)
abstract class ScopedNightmareHybridActiveMixin implements ScopedNightmareHybrids.ActiveRecord {
    @Shadow @Final LivingEntity entity;
    @Shadow @Final HybridDragon.Hybrid hybrid;
    @Shadow @Final long until;
    @Shadow @Final HybridModeMagic magic;
    @Shadow @Final ManasSkillInstance instance;
    @Override public LivingEntity aci$owner(){return entity;}
    @Override public HybridDragon.Hybrid aci$hybrid(){return hybrid;}
    @Override public long aci$until(){return until;}
    @Override public HybridModeMagic aci$magic(){return magic;}
    @Override public ManasSkillInstance aci$instance(){return instance;}
    @WrapMethod(method="hurt")
    private boolean aci$originalOnly(LivingEntity t,float damage,Operation<Boolean> stock){
        return ScopedNightmareHybrids.hurt(this,t,damage,()->stock.call(t,damage));
    }
}
