package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.GrimoireBursts;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.*;
import java.util.List;
import java.util.function.Predicate;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Pseudo
@Mixin(targets={GrimoireBursts.STELLAR+"StellarMagic$BlackStar",GrimoireBursts.STELLAR+"StellarMagic$Meteor",
    GrimoireBursts.STELLAR+"StellarMagic$Judgement"},remap=false)
public abstract class ScopedStellarRecords implements GrimoireBursts.StellarRecord {
    @Shadow @Final private LivingEntity caster;
    @Shadow @Final private ServerLevel level;
    @Shadow @Final private DamageSource source;
    @Unique private GrimoireBursts.Frame aci$stellarFrame;
    public GrimoireBursts.Frame aci$stars(){return aci$stellarFrame;}
    public void aci$stars(GrimoireBursts.Frame value){aci$stellarFrame=value;}
    public LivingEntity aci$stellarOwner(){return caster;}
    public ServerLevel aci$stellarLevel(){return level;}
    public DamageSource aci$stellarDamage(){return source;}
}
