package dev.tensura.aci.mixin;

import dev.tensura.aci.GrimoireBursts;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.*;

@Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.grimoire.GrimoireRains$Rain",remap=false)
abstract class GrimoireWeatherRainRecord implements GrimoireBursts.RainRecord {
    @Shadow @Final private ServerLevel level;
    @Shadow @Final private LivingEntity caster;
    @Shadow @Final private DamageSource source;
    @Shadow @Final private int weight;
    @Shadow @Final private int duration;
    @Unique private GrimoireBursts.Frame aci$rain;
    public GrimoireBursts.Frame aci$rain(){return aci$rain;}
    public void aci$rain(GrimoireBursts.Frame f){aci$rain=f;}
    public ServerLevel aci$rainWorld(){return level;}
    public LivingEntity aci$rainCaster(){return caster;}
    public DamageSource aci$rainDamage(){return source;}
    public int aci$rainWeight(){return weight;}
    public int aci$rainLife(){return duration;}
}
