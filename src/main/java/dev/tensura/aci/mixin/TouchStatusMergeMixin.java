package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.tensura.aci.TouchStatusLease;
import net.minecraft.world.effect.MobEffectInstance;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value=MobEffectInstance.class,remap=false)
abstract class TouchStatusMergeMixin {
    @WrapMethod(method="update")
    private boolean aci$retainNativeVisibility(MobEffectInstance incoming,Operation<Boolean> original){
        var current=(MobEffectInstance)(Object)this;
        dev.tensura.aci.CoreRegenerationStances.merge(current,incoming);
        var hybrid=dev.tensura.aci.ScopedNightmareHybridStatus.merge(current,incoming);
        if(hybrid!=null)return hybrid;
        if(dev.tensura.aci.CoreReverserPulse.blockMerge(current,incoming))return false;
        dev.tensura.aci.NightmaresQueuedFields.foreignEffectMerge(current,incoming);
        var before=TouchStatusLease.beforeMerge(current,incoming);
        var anti=dev.tensura.aci.ScopedCoreClouds.antiBeforeMerge(current);
        var counterLease=dev.tensura.aci.ScopedMysticCounter.beforeMerge(current);
        var fixation=dev.tensura.aci.ScopedMysticFixation.beforeMerge(current);
        var recovery=dev.tensura.aci.ScopedBreakLease.capture(current);
        var timed=dev.tensura.aci.ScopedTimedControl.beforeMerge(current);
        int beforeAmp=current.getAmplifier(),beforeDuration=current.getDuration();
        boolean changed=original.call(incoming);
        dev.tensura.aci.ScopedTimedControl.afterMerge(current,incoming,timed,beforeAmp,beforeDuration);
        dev.tensura.aci.ScopedBreakLease.merged(current,incoming,recovery);
        dev.tensura.aci.ScopedMysticCounter.afterMerge(current,incoming,counterLease);
        dev.tensura.aci.ScopedMysticFixation.afterMerge(current,incoming,fixation);
        dev.tensura.aci.ScopedCoreClouds.antiAfterMerge(current,incoming,anti);
        TouchStatusLease.afterMerge(current,incoming,before);
        return changed;
    }
}
