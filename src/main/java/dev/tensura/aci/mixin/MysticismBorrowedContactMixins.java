package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.MysticismBorrowedContact;
import dev.tensura.aci.MysticismBorrowedContact.Branch;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import java.util.concurrent.CompletableFuture;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

public final class MysticismBorrowedContactMixins {
    @Pseudo @Mixin(targets="io.github.Memoires.mysticism.ability.skill.intrinsic.LethalPoisonSkill",remap=false)
    public abstract static class Lethal {
        @WrapMethod(method="onTouchEntity")
        private boolean aci$touch(ManasSkillInstance i,LivingEntity a,LivingEntity t,DamageSource d,Changeable<Float> hit,Operation<Boolean> orig){
            return MysticismBorrowedContact.contact(Branch.LETHAL,this,i,a,t,d,hit==null?null:hit.get(),()->orig.call(i,a,t,d,hit));}
    }
    @Pseudo @Mixin(targets="io.github.Memoires.mysticism.ability.skill.unique.SchrodingerSkill",remap=false)
    public abstract static class Schrodinger {
        @WrapMethod(method="onTouchEntity")
        private boolean aci$touch(ManasSkillInstance i,LivingEntity a,LivingEntity t,DamageSource d,Changeable<Float> hit,Operation<Boolean> orig){
            return MysticismBorrowedContact.contact(Branch.SCHRODINGER,this,i,a,t,d,hit==null?null:hit.get(),()->orig.call(i,a,t,d,hit));}
    }
    @Pseudo @Mixin(targets="io.github.Memoires.mysticism.ability.skill.intrinsic.BulletPunchSkill",remap=false)
    public abstract static class Bullet {
        @WrapMethod(method="onDamageEntity")
        private boolean aci$hit(ManasSkillInstance i,LivingEntity a,LivingEntity t,DamageSource d,Changeable<Float> hit,Operation<Boolean> orig){
            return MysticismBorrowedContact.contact(Branch.BULLET,this,i,a,t,d,hit==null?null:hit.get(),()->orig.call(i,a,t,d,hit));}
        @WrapOperation(method="onDamageEntity",at=@At(value="INVOKE",target="Lnet/minecraft/server/MinecraftServer;submit(Ljava/lang/Runnable;)Ljava/util/concurrent/CompletableFuture;"))
        private CompletableFuture<Void> aci$guardCast(MinecraftServer server,Runnable r,Operation<CompletableFuture<Void>> orig){
            return orig.call(server,MysticismBorrowedContact.guardRepeats(r));}
    }
    private MysticismBorrowedContactMixins(){}
}
