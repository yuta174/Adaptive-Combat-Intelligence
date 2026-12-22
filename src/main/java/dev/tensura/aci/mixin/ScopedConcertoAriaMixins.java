package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedConcertoAria;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.storage.ep.IExistence;
import io.github.manasmods.tensura.util.EnergyHelper;
import java.util.List;
import java.util.Map;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

public final class ScopedConcertoAriaMixins {
    private static final String L="Lnet/minecraft/world/entity/LivingEntity;",
        D="Lnet/minecraft/world/damagesource/DamageSource;",
        W="Lnet/minecraft/server/level/ServerLevel;",
        K="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;",
        INC="Lnet/neoforged/neoforge/event/entity/living/LivingIncomingDamageEvent;",
        COST="isOutOfEnergy("+L+"DD)Z", ENERGY="Lio/github/manasmods/tensura/util/EnergyHelper;",
        P=ScopedConcertoAria.PREFIX,
        S="Lcom/github/hvnbael/trnightmare/ability/skill/unique/concerto/ConcertoSongs;",
        B="Lcom/github/hvnbael/trnightmare/ability/skill/unique/concerto/ConcertoSongs$Buff;",
        R="Lcom/github/hvnbael/trnightmare/ability/skill/unique/concerto/ConcertoSongs$Singer;",
        PRESS="onPressed("+K+L+"II)V", MODE="aria("+K+L+W+")Z", ARIA="aria("+L+W+")I",
        E="onIncomingDamage("+INC+")V";

    @Pseudo @Mixin(targets="io.github.manasmods.tensura.entity.template.TensuraTamableEntity",remap=false)
    static abstract class Melee {
        @WrapOperation(method="doHurtTarget(Lnet/minecraft/world/entity/Entity;F)Z",at=@At(value="INVOKE",
            target="Lnet/minecraft/world/entity/Entity;hurt("+D+"F)Z"),require=1)
        private boolean aci$concertoNativeContact(Entity t,DamageSource d,float n,Operation<Boolean> stock){
            return ScopedConcertoAria.melee((Entity)(Object)this,t,d,n,()->stock.call(t,d,n));
        }
    }
    @Pseudo @Mixin(targets=ScopedConcertoAria.SONGS,remap=false)
    public interface Stages {
        @Accessor("STAGES") static Map<?,?> aci$stages(){throw new AssertionError();}
    }
    @Pseudo @Mixin(targets=ScopedConcertoAria.SONGS+"$Stage",remap=false)
    public interface Stage extends ScopedConcertoAria.BattleStage {
        @Accessor("entity") LivingEntity aci$performer();
        @Accessor("lastCombat") long aci$lastCombat();
        @Accessor("fever") boolean aci$fever();
    }
    @Pseudo @Mixin(targets={P+"ConcertoSkill",ScopedConcertoAria.ULTIMATE},remap=false)
    static abstract class Skill implements ScopedConcertoAria.Woven {
        @WrapMethod(method=PRESS)
        private void aci$onlyApprovedNativeAria(ManasSkillInstance i,LivingEntity a,int key,int mode,Operation<Void> stock){
            ScopedConcertoAria.press(i,a,key,mode,()->stock.call(i,a,key,mode));
        }
    }
    @Pseudo @Mixin(targets=P+"ConcertoSongs",remap=false)
    public interface Maps {
        @Accessor("BUFFS") static Map<?,?> aci$ariaBuffs(){throw new AssertionError();}
        @Accessor("SINGERS") static Map<?,?> aci$ariaSingers(){throw new AssertionError();}
        @Invoker("allies") static List<LivingEntity> aci$originalAllies(LivingEntity a){throw new AssertionError();}
    }
    @Pseudo @Mixin(targets=P+"ConcertoModes",remap=false)
    static abstract class Modes {
        @WrapMethod(method=MODE)
        private static boolean aci$ownNativeAriaMode(ManasSkillInstance i,LivingEntity a,ServerLevel w,Operation<Boolean> stock){
            return ScopedConcertoAria.mode(i,a,w,()->stock.call(i,a,w));
        }
        @WrapOperation(method=MODE,at=@At(value="INVOKE",target=ENERGY+COST),require=1)
        private static boolean aci$realPaidAria(LivingEntity a,double aura,double mp,Operation<Boolean> stock){
            return ScopedConcertoAria.charge(a,aura,mp,()->Maps.aci$originalAllies(a),Maps.aci$ariaBuffs(),Maps.aci$ariaSingers(),
                ()->stock.call(a,aura,mp));
        }
        @WrapOperation(method=MODE,at=@At(value="INVOKE",target=S+ARIA),require=1)
        private static int aci$exactAriaOutput(LivingEntity a,ServerLevel w,Operation<Integer> stock){
            return ScopedConcertoAria.authorizedSong(a,w,()->stock.call(a,w));
        }
        @WrapOperation(method=MODE,at=@At(value="INVOKE",target=K+"setCoolDown(II)V"),require=1)
        private static void aci$exactNativeAriaCooldown(ManasSkillInstance receiver,int seconds,int mode,Operation<Void> stock,
                                                        ManasSkillInstance i,LivingEntity a){
            ScopedConcertoAria.cooldown(receiver,seconds,mode,()->stock.call(receiver,seconds,mode),a);
        }
    }
    @Pseudo @Mixin(targets=P+"ConcertoSongs$Buff",remap=false)
    static abstract class Buff implements ScopedConcertoAria.Buff {
        @Override @Accessor("entity") public abstract LivingEntity aci$body();
        @Override @Accessor("ariaUntil") public abstract long aci$ariaUntil();
        @Override @Accessor("ariaBonus") public abstract double aci$ariaBonus();
        @Override @Accessor("ariaUntil") public abstract void aci$ariaUntil(long v);
        @Override @Accessor("ariaBonus") public abstract void aci$ariaBonus(double v);
    }
    @Pseudo @Mixin(targets=P+"ConcertoSongs$Singer",remap=false)
    static abstract class Singer implements ScopedConcertoAria.Singer {
        @Override @Accessor("entity") public abstract LivingEntity aci$body();
        @Override @Accessor("singUntil") public abstract long aci$singUntil();
        @Override @Accessor("concertoUntil") public abstract long aci$concertoUntil();
        @Override @Accessor("toggled") public abstract boolean aci$toggled();
        @Override @Accessor("singUntil") public abstract void aci$singUntil(long v);
    }
    @Pseudo @Mixin(targets=P+"ConcertoSongs",remap=false)
    static abstract class Songs {
        @WrapMethod(method=ARIA)
        private static int aci$originalSong(LivingEntity a,ServerLevel w,Operation<Integer> stock){
            return ScopedConcertoAria.song(a,w,()->stock.call(a,w));
        }
        @WrapOperation(method=ARIA,at=@At(value="INVOKE",target=S+"allies("+L+")Ljava/util/List;"),require=1)
        private static List<LivingEntity> aci$realOnlySelfRoster(LivingEntity a,Operation<List<LivingEntity>> stock){
            return ScopedConcertoAria.allies(a,()->stock.call(a));
        }
        @WrapOperation(method=ARIA,at=@At(value="FIELD",opcode=Opcodes.GETFIELD,ordinal=0,target=B+"ariaUntil:J"),require=1)
        private static long aci$scopeExactAriaRead(@Coerce Object b,Operation<Long> stock,LivingEntity a){
            return ScopedConcertoAria.readDeadline(b,a,()->stock.call(b));
        }
        @WrapOperation(method=ARIA,at=@At(value="FIELD",opcode=Opcodes.PUTFIELD,target=B+"ariaBonus:D"),require=1)
        private static void aci$trueNativeBonus(@Coerce Object b,double n,Operation<Void> stock,LivingEntity a){
            ScopedConcertoAria.bonus(b,n,()->stock.call(b,n),a);
        }
        @WrapOperation(method=ARIA,at=@At(value="FIELD",opcode=Opcodes.PUTFIELD,target=B+"ariaUntil:J"),require=1)
        private static void aci$trueNativeDeadline(@Coerce Object b,long n,Operation<Void> stock,LivingEntity a){
            ScopedConcertoAria.deadline(b,n,()->stock.call(b,n),a);
        }
        @WrapOperation(method=ARIA,at=@At(value="FIELD",opcode=Opcodes.PUTFIELD,target=R+"singUntil:J"),require=1)
        private static void aci$realSingerDeadline(@Coerce Object singer,long n,Operation<Void> stock,LivingEntity a){
            ScopedConcertoAria.sing(singer,n,()->stock.call(singer,n),a);
        }
        @WrapMethod(method=E)
        private static void aci$providerEvent(LivingIncomingDamageEvent e,Operation<Void> stock){
            ScopedConcertoAria.incoming(e,()->stock.call(e));
        }
        @WrapOperation(method=E,at=@At(value="INVOKE",ordinal=1,target="Ljava/util/Map;get(Ljava/lang/Object;)Ljava/lang/Object;"),require=1)
        private static Object aci$outgoingNativeAriaRead(Map<?,?> m,Object key,Operation<Object> stock,LivingIncomingDamageEvent e){
            return ScopedConcertoAria.read(m,key,e,()->stock.call(m,key));
        }
        @WrapOperation(method=E,at=@At(value="INVOKE",ordinal=1,target=INC+"setAmount(F)V"),require=1)
        private static void aci$outgoingNativeAriaTerminal(LivingIncomingDamageEvent e,float n,Operation<Void> stock){
            ScopedConcertoAria.scalar(e,n,()->stock.call(e,n));
        }
    }
    @Mixin(value=EnergyHelper.class,remap=false)
    static abstract class Energy {
        private static final String I="Lio/github/manasmods/tensura/storage/ep/IExistence;";
        @WrapOperation(method=COST,at=@At(value="INVOKE",target=I+"setAura(D)V"),require=1)
        private static void aci$noAriaAuraSpend(IExistence e,double next,Operation<Void> stock,LivingEntity a,double aura,double mp){
            ScopedConcertoAria.debit(a,e,next,false,aura,mp,()->stock.call(e,next));
        }
        @WrapOperation(method=COST,at=@At(value="INVOKE",target=I+"setMagicule(D)V"),require=1)
        private static void aci$realAriaMpSpend(IExistence e,double next,Operation<Void> stock,LivingEntity a,double aura,double mp){
            ScopedConcertoAria.debit(a,e,next,true,aura,mp,()->stock.call(e,next));
        }
    }
    private ScopedConcertoAriaMixins(){}
}
