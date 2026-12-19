package dev.tensura.aci.mixin;

import dev.tensura.aci.ScopedLumin;
import dev.tensura.aci.ScopedLuminSword;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.*;

public final class ScopedLuminSwordRecords {
    @Pseudo @Mixin(targets=ScopedLumin.LUMIN+"$Sword",remap=false)
    public abstract static class SwordRecord implements ScopedLuminSword.Sword {
        @Unique private ScopedLumin.Lease aci$scope;
        @Shadow @Final LivingEntity entity;
        @Shadow @Final ManasSkillInstance instance;
        @Shadow @Final int mode;
        @Shadow @Final long until;
        public LivingEntity aci$swordActor(){return entity;}
        public ManasSkillInstance aci$swordSkill(){return instance;}
        public int aci$swordMode(){return mode;}
        public long aci$swordUntil(){return until;}
        public ScopedLumin.Lease aci$swordScope(){return aci$scope;}
        public void aci$swordScope(ScopedLumin.Lease l){aci$scope=l;}
    }
    @Pseudo @Mixin(targets=ScopedLumin.LUMIN+"$Strike",remap=false)
    public abstract static class StrikeRecord implements ScopedLuminSword.Strike {
        @Unique private ScopedLuminSword.Sword aci$owner;
        @Shadow @Final LivingEntity target;
        @Shadow @Final ServerLevel level;
        @Shadow @Final float amount;
        public LivingEntity aci$strikeFoe(){return target;}
        public ServerLevel aci$strikeWorld(){return level;}
        public float aci$strikeAmount(){return amount;}
        public ScopedLuminSword.Sword aci$strikeSword(){return aci$owner;}
        public void aci$strikeSword(ScopedLuminSword.Sword s){aci$owner=s;}
    }
    private ScopedLuminSwordRecords(){}
}
