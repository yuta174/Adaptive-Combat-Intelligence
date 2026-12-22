package dev.tensura.aci.mixin;
import dev.tensura.aci.DragonForceModes;
import dev.tensura.aci.MysticismElementalToggles;
import dev.tensura.aci.TrAddonResistances;
import dev.tensura.aci.AddonStudyToggles;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(value=ManasSkillInstance.class,remap=false)
abstract class DragonForceSetterMixin {
    @Inject(method="setToggled",at=@At("HEAD"))
    private void aci$disownExternalToggle(boolean on,CallbackInfo ci){
        dev.tensura.aci.ScopedCorePaidDodge.set((ManasSkillInstance)(Object)this,on);
        dev.tensura.aci.ScopedGravitySmash.setter((ManasSkillInstance)(Object)this,on);
        dev.tensura.aci.ScopedCompanionDragonForce.setter((ManasSkillInstance)(Object)this,on);
        DragonForceModes.setter((ManasSkillInstance)(Object)this,on);
        MysticismElementalToggles.noticeSetter((ManasSkillInstance)(Object)this,on);
        TrAddonResistances.noticeSetter((ManasSkillInstance)(Object)this,on);
        dev.tensura.aci.CoreRegenerationStances.setter((ManasSkillInstance)(Object)this);
        dev.tensura.aci.StarlightNativeStances.noticeSetter((ManasSkillInstance)(Object)this,on);
        AddonStudyToggles.noticeSetter((ManasSkillInstance)(Object)this,on);
        dev.tensura.aci.NightmareDefenseStances.notice((ManasSkillInstance)(Object)this);
        dev.tensura.aci.FoxStances.setter((ManasSkillInstance)(Object)this);
        dev.tensura.aci.ArcaneSenseToggles.setter((ManasSkillInstance)(Object)this);
        dev.tensura.aci.CoreReverserPulse.setter((ManasSkillInstance)(Object)this);
        dev.tensura.aci.AscensionMaintenance.setter((ManasSkillInstance)(Object)this);
    }
}
