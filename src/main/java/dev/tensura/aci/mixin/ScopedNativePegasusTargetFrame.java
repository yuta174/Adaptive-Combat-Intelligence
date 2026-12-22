package dev.tensura.aci.mixin;

import dev.tensura.aci.ScopedNativeSummons;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.tslat.smartbrainlib.util.BrainUtils;

public final class ScopedNativePegasusTargetFrame {
    public static final ThreadLocal<ScopedNativePegasusTargetFrame> CURRENT=new ThreadLocal<>();
    public final LivingEntity body,target,priorBrain;
    public LivingEntity priorVanilla;
    public boolean enteredVanilla,vanillaWritten,brainWritten;

    public ScopedNativePegasusTargetFrame(LivingEntity body,LivingEntity target){
        this.body=body;this.target=target;
        priorBrain=BrainUtils.getMemory(body,MemoryModuleType.ATTACK_TARGET);
    }

    public static boolean marked(LivingEntity body){
        return ScopedNativeSummons.marked(body);
    }

    public boolean ready(){
        return marked(body)&&ScopedNativeSummons.allowTarget(body,target)
            &&BrainUtils.getMemory(body,MemoryModuleType.ATTACK_TARGET)==priorBrain;
    }
}
