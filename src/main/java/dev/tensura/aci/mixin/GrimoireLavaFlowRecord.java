package dev.tensura.aci.mixin;
import com.github.hvnbael.trnightmare.ability.magic.fire.lava.LavaMagic;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import dev.tensura.aci.GrimoireBursts;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.*;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Pseudo @Mixin(targets=GrimoireBursts.LAVA+"LavaMagic$Flow",remap=false)
public abstract class GrimoireLavaFlowRecord implements GrimoireBursts.LavaRecord {
    @Shadow @Final private LavaMagic.Striker striker;
    @Shadow @Final private ServerLevel level;
    @Shadow @Final private long start;
    @Shadow @Final private Vec3 origin;
    @Unique private GrimoireBursts.Frame aci$scoped;
    public GrimoireBursts.Frame aci$lavaFrame(){return aci$scoped;}
    public void aci$lavaFrame(GrimoireBursts.Frame f){aci$scoped=f;}
    public LavaMagic.Striker aci$lavaStriker(){return striker;}
    public ServerLevel aci$lavaWorld(){return level;}
    public long aci$lavaStart(){return start;}
    public Vec3 aci$lavaSpot(){return origin;}
}
