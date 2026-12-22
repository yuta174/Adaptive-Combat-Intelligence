package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.architectury.event.EventResult;
import dev.tensura.aci.ScopedMeleeMitigation;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.EntityEvents;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

public final class ScopedMeleeMitigationMixins {
    private static final String M="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;";
    private static final String L="Lnet/minecraft/world/entity/LivingEntity;";
    private static final String D="Lnet/minecraft/world/damagesource/DamageSource;";
    private static final String C="Lio/github/manasmods/manascore/network/api/util/Changeable;";
    private static final String S="Lio/github/manasmods/manascore/skill/api/EntityEvents$LivingDamageEvent;";
    private static final String E="Ldev/architectury/event/EventResult;";
    private static final String PRE="Lnet/neoforged/neoforge/event/entity/living/LivingDamageEvent$Pre;";
    private static final String FIELD=M+"toggled:Z";
    private static final String REACT="onTakenDamage("+M+L+D+C+")Z";
    private ScopedMeleeMitigationMixins(){}

    @Mixin(value=Mob.class,remap=false)
    abstract static class Contact {
        @WrapOperation(method="doHurtTarget(Lnet/minecraft/world/entity/Entity;)Z",require=1,
            at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/Entity;hurt("+D+"F)Z"))
        private boolean aci$nativeMelee(Entity recipient,DamageSource source,float raw,Operation<Boolean> stock){
            return ScopedMeleeMitigation.melee((Mob)(Object)this,recipient,source,raw,()->stock.call(recipient,source,raw));
        }
    }

    @Mixin(targets="io.github.manasmods.manascore.skill.neoforge.NeoForgeCommonEventInvoker",remap=false)
    abstract static class NativeEvent {
        @WrapOperation(method="onLivingDamage("+PRE+")V",require=1,
            at=@At(value="INVOKE",target=S+"damage("+L+D+C+")"+E))
        private static EventResult aci$actualManasPreBox(EntityEvents.LivingDamageEvent invoker,LivingEntity d,DamageSource s,
                Changeable<Float> box,Operation<EventResult> stock,LivingDamageEvent.Pre pre){
            return ScopedMeleeMitigation.pre(pre,d,s,box,()->stock.call(invoker,d,s,box));
        }
    }

    @Mixin(targets="io.github.manasmods.manascore.skill.impl.SkillRegistry",remap=false)
    abstract static class Learned {
        @WrapOperation(method="lambda$init$5("+L+D+C+")"+E,require=1,
            at=@At(value="INVOKE",target=M+"onTakenDamage("+L+D+C+")Z"))
        private static boolean aci$onlyCurrentLearnedNativeCallback(ManasSkillInstance i,LivingEntity d,DamageSource s,
                Changeable<Float> box,Operation<Boolean> stock){
            return ScopedMeleeMitigation.incoming(i,d,s,box,()->stock.call(i,d,s,box));
        }
    }

    @Mixin(value=ManasSkillInstance.class,remap=false)
    abstract static class NativeBit implements ScopedMeleeMitigation.BitWoven {
        @WrapOperation(method="setToggled(Z)V",require=1,at=@At(value="FIELD",opcode=Opcodes.PUTFIELD,target=FIELD))
        private void aci$authenticNativeBit(ManasSkillInstance i,boolean on,Operation<Void> stock){
            ScopedMeleeMitigation.nativeBit(i,on,true,()->stock.call(i,on));
        }
        @WrapOperation(method="deserialize(Lnet/minecraft/nbt/CompoundTag;)V",require=1,
            at=@At(value="FIELD",opcode=Opcodes.PUTFIELD,target=FIELD))
        private void aci$foreignDeserializationOwnsBit(ManasSkillInstance i,boolean on,Operation<Void> stock){
            ScopedMeleeMitigation.nativeBit(i,on,false,()->stock.call(i,on));
        }
        @WrapOperation(method="serialize(Lnet/minecraft/nbt/CompoundTag;)Lnet/minecraft/nbt/CompoundTag;",require=1,
            at=@At(value="INVOKE",target="Lnet/minecraft/nbt/CompoundTag;putBoolean(Ljava/lang/String;Z)V"))
        private void aci$saveOnlyThePreexistingFalseBit(CompoundTag tag,String key,boolean value,Operation<Void> stock){
            stock.call(tag,key,ScopedMeleeMitigation.saveBit((ManasSkillInstance)(Object)this,key,value));
        }
    }

    @Pseudo @Mixin(targets=ScopedMeleeMitigation.AZATHOTH,remap=false)
    abstract static class Azathoth implements ScopedMeleeMitigation.AzathothWoven {
        @WrapMethod(method=REACT)
        private boolean aci$actualAzathothDefense(ManasSkillInstance i,LivingEntity d,DamageSource s,
                Changeable<Float> box,Operation<Boolean> stock){
            return ScopedMeleeMitigation.provider(i,d,s,box,()->stock.call(i,d,s,box));
        }
        @WrapOperation(method=REACT,require=1,at=@At(value="INVOKE",target=C+"set(Ljava/lang/Object;)V"))
        private void aci$onlyNativeOriginalDamageResult(Changeable<?> box,Object value,Operation<Void> stock,
                ManasSkillInstance i,LivingEntity d,DamageSource s){
            if(ScopedMeleeMitigation.scalar(i,d,s,box,value))stock.call(box,value);
        }
    }
    @Pseudo @Mixin(targets=ScopedMeleeMitigation.EYE,remap=false)
    abstract static class Eye implements ScopedMeleeMitigation.EyeWoven {
        @WrapMethod(method=REACT)
        private boolean aci$actualEyeDefense(ManasSkillInstance i,LivingEntity d,DamageSource s,Changeable<Float> box,Operation<Boolean> stock){
            return ScopedMeleeMitigation.provider(i,d,s,box,()->stock.call(i,d,s,box));
        }
        @WrapOperation(method=REACT,require=1,at=@At(value="INVOKE",target=C+"set(Ljava/lang/Object;)V"))
        private void aci$onlyNativeOriginalEyeResult(Changeable<?> box,Object value,Operation<Void> stock,
                ManasSkillInstance i,LivingEntity d,DamageSource s){
            if(ScopedMeleeMitigation.scalar(i,d,s,box,value))stock.call(box,value);
        }
        @WrapOperation(method=REACT,require=1,at=@At(value="INVOKE",target=
            "Lnet/minecraft/world/level/Level;playSound(Lnet/minecraft/world/entity/player/Player;DDDLnet/minecraft/sounds/SoundEvent;Lnet/minecraft/sounds/SoundSource;FF)V"))
        private void aci$onlyNativeAcceptedEyeSound(Level w,Player excluded,double x,double y,double z,SoundEvent snd,SoundSource src,
                float volume,float pitch,Operation<Void> stock,ManasSkillInstance i,LivingEntity d,DamageSource s,Changeable<Float> box){
            if(ScopedMeleeMitigation.eyeSound(i,d,s,box))stock.call(w,excluded,x,y,z,snd,src,volume,pitch);
        }
    }
    @Pseudo @Mixin(targets=ScopedMeleeMitigation.FORTITUDE,remap=false)
    abstract static class Fortitude implements ScopedMeleeMitigation.FortitudeWoven {
        @WrapMethod(method=REACT)
        private boolean aci$authenticStandaloneFortitude(ManasSkillInstance i,LivingEntity d,DamageSource s,
                Changeable<Float> box,Operation<Boolean> stock){
            return ScopedMeleeMitigation.provider(i,d,s,box,()->stock.call(i,d,s,box));
        }
        @WrapOperation(method=REACT,require=1,at=@At(value="INVOKE",target=C+"set(Ljava/lang/Object;)V"))
        private void aci$originalPhysicalFortitudeResult(Changeable<?> box,Object amount,Operation<Void> stock,
                ManasSkillInstance i,LivingEntity d,DamageSource s){
            if(ScopedMeleeMitigation.scalar(i,d,s,box,amount))stock.call(box,amount);
        }
    }
}
