package dev.tensura.aci.mixin;
import com.github.hvnbael.trnightmare.ability.magic.shadow.ShadowMagic;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedShadowSacredGrief;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Pseudo @Mixin(targets=ScopedShadowSacredGriefNativeState.CLONE,remap=false)
abstract class ScopedShadowSacredGriefPuppetMixin implements ScopedShadowSacredGrief.Puppet {
    @Unique private ScopedShadowSacredGrief.Lease aci$lease;
    @Shadow private ShadowMagic.Hit hit;
    @Shadow private int lifetime;
    @Shadow private boolean dissolved;
    public ScopedShadowSacredGrief.Lease aci$grief(){return aci$lease;}
    public void aci$grief(ScopedShadowSacredGrief.Lease l){aci$lease=l;}
    public ShadowMagic.Hit aci$hit(){return hit;}
    public int aci$lifetime(){return lifetime;}
    public boolean aci$dissolved(){return dissolved;}
    @Inject(method="doHurtTarget",at=@At("HEAD"),cancellable=true)
    private void aci$puppetOnly(Entity e,CallbackInfoReturnable<Boolean> ci){if(aci$lease!=null)ci.setReturnValue(false);}
    @WrapOperation(method="puppet",at=@At(value="INVOKE",target="Ljava/util/List;add(Ljava/lang/Object;)Z"))
    private static boolean aci$exactActive(List<Object> r,Object e,Operation<Boolean> stock,ShadowMagic.Hit h,Vec3 p,float y,int ticks){
        return ScopedShadowSacredGrief.activeAdd(r,e,h,()->stock.call(r,e));
    }
    @WrapOperation(method="puppet",at=@At(value="INVOKE",
        target="Lnet/minecraft/server/level/ServerLevel;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private static boolean aci$verifiedJoin(ServerLevel w,Entity e,Operation<Boolean> stock,ShadowMagic.Hit h,Vec3 p,float y,int ticks){
        return ScopedShadowSacredGrief.insert(w,e,h,()->stock.call(w,e));
    }
}
