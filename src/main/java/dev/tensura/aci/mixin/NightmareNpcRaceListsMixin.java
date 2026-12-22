package dev.tensura.aci.mixin;
import dev.tensura.aci.NightmareNpcRaceLists;
import io.github.manasmods.manascore.race.api.ManasRace;
import io.github.manasmods.manascore.race.api.ManasRaceInstance;
import io.github.manasmods.manascore.skill.api.ManasSkill;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import java.util.List;

@Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.race.NightmareDefaultRace",remap=false)
abstract class NightmareNpcRaceListsMixin {
    @Inject(method="getNextEvolutions(Lio/github/manasmods/manascore/race/api/ManasRaceInstance;Lnet/minecraft/world/entity/LivingEntity;)Ljava/util/List;",at=@At("RETURN"),cancellable=true,require=1)
    private void aci$npcBranches(ManasRaceInstance i,LivingEntity e,CallbackInfoReturnable<List<ManasRace>> c){
        if(!(e instanceof Mob)||c.getReturnValue()==null||!c.getReturnValue().isEmpty())return;
        var out=NightmareNpcRaceLists.next(this,i,e);if(out!=null&&!out.isEmpty())c.setReturnValue(out);
    }
    @Inject(method="getIntrinsicSkills(Lio/github/manasmods/manascore/race/api/ManasRaceInstance;Lnet/minecraft/world/entity/LivingEntity;)Ljava/util/List;",at=@At("RETURN"),cancellable=true,require=1)
    private void aci$npcIntrinsics(ManasRaceInstance i,LivingEntity e,CallbackInfoReturnable<List<ManasSkill>> c){
        if(!(e instanceof Mob)||c.getReturnValue()==null||!c.getReturnValue().isEmpty())return;
        var out=NightmareNpcRaceLists.innate(this,i,e);if(out!=null&&!out.isEmpty())c.setReturnValue(out);
    }
}
