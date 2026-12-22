package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedZinthosMeditation;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.storage.ep.IExistence;
import java.util.Map;
import net.minecraft.world.entity.LivingEntity;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.injection.At;

public final class ScopedZinthosMeditationMixins {
    private static final String I="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;",
        L="Lnet/minecraft/world/entity/LivingEntity;",B="Lcom/github/hvnbael/trnightmare/ability/skill/unique/zinthos/ZinthosCombat;";
    private static final String HOLD="meditateHeld("+I+L+"I)Z",REL="meditateRelease("+I+L+")V";
    @Pseudo @Mixin(targets=ScopedZinthosMeditation.TYPE,remap=false)
    abstract static class Skill implements ScopedZinthosMeditation.Woven {}
    @Pseudo @Mixin(targets=ScopedZinthosMeditation.BODY+"$Meditation",remap=false)
    interface Row extends ScopedZinthosMeditation.NativeRow {
        @Accessor("y") double aci$y();
        @Accessor("start") long aci$start();
    }
    @Pseudo @Mixin(targets=ScopedZinthosMeditation.BODY,remap=false)
    abstract static class Body {
        @WrapOperation(method=HOLD,require=1,at=@At(value="INVOKE",target="Ljava/util/Map;put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;"))
        private static Object aci$actualOriginalMeditation(Map<?,?> map,Object id,Object row,Operation<Object> stock,
                    ManasSkillInstance i,LivingEntity a,int age){
            return ScopedZinthosMeditation.startMeditation(map,id,row,i,a,age,()->stock.call(map,id,row));
        }
        @WrapOperation(method=HOLD,require=1,at=@At(value="INVOKE",target=L+"setDeltaMovement(DDD)V"))
        private static void aci$realLoadedNativeMeditationHover(LivingEntity a,double x,double y,double z,Operation<Void> stock){
            ScopedZinthosMeditation.move(a,x,y,z,()->stock.call(a,x,y,z));
        }
        @WrapOperation(method=HOLD,require=1,at=@At(value="FIELD",opcode=Opcodes.PUTFIELD,target=L+"hurtMarked:Z"))
        private static void aci$onlyOwnOriginalMotionSync(LivingEntity a,boolean v,Operation<Void> stock){
            if(ScopedZinthosMeditation.afterMove(a))stock.call(a,v);
        }
        @WrapOperation(method=HOLD,require=1,at=@At(value="FIELD",opcode=Opcodes.PUTFIELD,target=L+"fallDistance:F"))
        private static void aci$onlyOwnOriginalNativeReset(LivingEntity a,float v,Operation<Void> stock){
            if(ScopedZinthosMeditation.afterMove(a))stock.call(a,v);
        }
        @WrapOperation(method=HOLD,require=1,at=@At(value="INVOKE",target=B+"setComposure("+I+"D)V"))
        private static void aci$nativeComposureRecovery(ManasSkillInstance own,double plus,Operation<Void> stock,
                    ManasSkillInstance i,LivingEntity a){
            ScopedZinthosMeditation.composure(own,plus,a,()->stock.call(own,plus));
        }
        @WrapOperation(method=HOLD,require=1,at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/storage/ep/IExistence;setMagicule(D)V"))
        private static void aci$oneNativeMagiculeCreditPerPeriod(IExistence e,double value,Operation<Void> stock,
                    ManasSkillInstance i,LivingEntity a){
            ScopedZinthosMeditation.credit(e,value,()->stock.call(e,value),a);
        }
        @WrapOperation(method=REL,require=1,at=@At(value="INVOKE",target="Ljava/util/Map;remove(Ljava/lang/Object;)Ljava/lang/Object;"))
        private static Object aci$onlyNativeExactMeditationRelease(Map<?,?> map,Object key,Operation<Object> stock,
                    ManasSkillInstance i,LivingEntity a){
            return ScopedZinthosMeditation.remove(map,key,i,a,()->stock.call(map,key));
        }
        @WrapOperation(method=REL,require=1,at=@At(value="INVOKE",target=I+"setCoolDown(II)V"))
        private static void aci$actualNativeMeditationCooldown(ManasSkillInstance i,int cd,int mode,Operation<Void> stock,
                    ManasSkillInstance input,LivingEntity a){
            ScopedZinthosMeditation.cooldown(i,cd,mode,()->stock.call(i,cd,mode),a);
        }
    }
    private ScopedZinthosMeditationMixins(){}
}
