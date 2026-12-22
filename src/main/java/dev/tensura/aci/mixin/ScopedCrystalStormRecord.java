package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.GrimoireBursts;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;
import java.util.List;
import java.util.function.Predicate;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.gen.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Pseudo
@Mixin(targets=GrimoireBursts.CRYSTAL+"CrystalMagic$Storm",remap=false)
public abstract class ScopedCrystalStormRecord implements GrimoireBursts.StellarRecord {
    @Shadow @Final private LivingEntity caster;
    @Shadow @Final private ServerLevel level;
    @Shadow @Final private DamageSource source;
    @Unique private GrimoireBursts.Frame aci$burstFrame;
    public GrimoireBursts.Frame aci$stars(){return aci$burstFrame;}
    public void aci$stars(GrimoireBursts.Frame value){aci$burstFrame=value;}
    public LivingEntity aci$stellarOwner(){return caster;}
    public ServerLevel aci$stellarLevel(){return level;}
    public DamageSource aci$stellarDamage(){return source;}
}
