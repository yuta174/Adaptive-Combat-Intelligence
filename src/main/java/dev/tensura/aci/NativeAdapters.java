package dev.tensura.aci;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.util.ObjectSelectionHelper;
import io.github.manasmods.tensura.ability.magic.aspectual.barrier.BarrierMagic;
import io.github.manasmods.tensura.ability.magic.aspectual.barrier.MagicBarrierMagic;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import io.github.manasmods.tensura.entity.monster.GreaterDaemonEntity;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.*;
import java.lang.reflect.Field;
import java.util.*;
import static dev.tensura.aci.AciApi.Role.*;
final class NativeAdapters {
    private record Spec(AciApi.Role role,double priority,boolean grounded,boolean masteredRange,String effect,int mode,boolean self,boolean masteredOnly){
        Spec(AciApi.Role role,double priority,boolean grounded,boolean masteredRange){this(role,priority,grounded,masteredRange,null,0,false,false);}
        Spec(AciApi.Role role,double priority,boolean grounded,boolean masteredRange,String effect){this(role,priority,grounded,masteredRange,effect,0,false,false);}
    }
    private static final String P="io.github.manasmods.tensura.ability.magic.";
    private static final Map<String,Spec> SPECS=Map.ofEntries(
        Map.entry(P+"aspectual.mental.MentalCrushMagic",new Spec(DAMAGE,65,false,false)),
        Map.entry(P+"aspectual.mental.HypnosMagic",new Spec(CONTROL,55,false,false,"tensura:SLEEP")),
        Map.entry(P+"spiritual.darkness.ShadowBindMagic",new Spec(CONTROL,52,true,false,"tensura:MOVEMENT_INTERFERENCE")),
        Map.entry(P+"spiritual.earth.EarthJailMagic",new Spec(DAMAGE,58,false,true)),
        Map.entry(P+"aspectual.recovery.HealingMagic",new Spec(HEAL,80,false,false)),
        Map.entry(P+"aspectual.recovery.RecoveryMagic",new Spec(HEAL,86,false,false)),
        Map.entry(P+"aspectual.recovery.FullRecoveryMagic",new Spec(HEAL,92,false,false)),
        Map.entry(P+"aspectual.enhancement.StrengthMagic",new Spec(BUFF,78,false,false,"vanilla:DAMAGE_BOOST")),
        Map.entry(P+"aspectual.enhancement.AgilityMagic",new Spec(BUFF,69,false,false,"vanilla:MOVEMENT_SPEED")),
        Map.entry(P+"aspectual.enhancement.ProtectionMagic",new Spec(BUFF,84,false,false,"tensura:PROTECTION")),
        Map.entry(P+"aspectual.enhancement.ReinforcementMagic",new Spec(BUFF,80,false,false,"tensura:REINFORCEMENT")),
        Map.entry(P+"aspectual.earth.EarthLockMagic",new Spec(BUFF,67,false,false,"tensura:EARTH_LOCK",1,true,true)),
        Map.entry(P+"aspectual.gravity.LightenMagic",new Spec(BUFF,66,false,false,"vanilla:MOVEMENT_SPEED",0,true,false)),
        Map.entry(P+"aspectual.illusion.InvisibleMagic",new Spec(BUFF,61,false,false,"vanilla:INVISIBILITY",0,true,false)),
        Map.entry(P+"aspectual.misc.HealthcareMagic",new Spec(BUFF,72,false,false,"tensura:HEALTHCARE",0,true,false)),
        Map.entry(P+"aspectual.wind.WindProtectionMagic",new Spec(BUFF,73,false,false,"tensura:WIND_PROTECTION",0,true,false)),
        Map.entry(P+"aspectual.recovery.AntidoteMagic",new Spec(BUFF,94,false,false,null,0,false,false)));
    private static final Map<Class<?>,Optional<AciApi.Adapter>> CACHE=new HashMap<>();
    static AciApi.Adapter get(ManasSkillInstance i){if(barrierSkill(i))return BARRIER;
        if (SpiritPulse.matches(i)) return SpiritPulse.INPUT;
        var art = NativeCombatArts.adapter(i);
        if (art != null) return art;
        Class<?> c=i.getSkill().getClass(); Spec s=SPECS.get(c.getName()); if(s==null)return ProjectileSpells.adapter(i);return CACHE.computeIfAbsent(c,k->create(k,s)).orElse(null);}
    private static final StandardCast.Profile BARRIER = new StandardCast.Profile(BUFF, 0, 72, false, true,
        (actor, skill) -> 1, (actor, skill, range) -> null,
        (actor, target, skill) -> actor == target && Combat.currentHostile(actor) != null
            && (!VerifiedLanes.barrierCaster(actor) || VerifiedLanes.barrier(actor,skill,0))
            && !actor.hasEffect(TensuraMobEffects.getReference(TensuraMobEffects.PHYSICAL_BARRIER))
            && !actor.hasEffect(TensuraMobEffects.getReference(TensuraMobEffects.MAGIC_BARRIER)),
        target -> null);

    private static final ResourceLocation GREATER_DAEMON=ResourceLocation.parse("tensura:greater_daemon");
    private static final ResourceLocation MAGIC_BARRIER=ResourceLocation.parse("tensura:magic_barrier");

    // The exact stock Greater Daemon owns this pair even before it is wounded:
    // its later charge can overwrite the generic barrier and add its native heal.
    // No other Greater Daemon skill or another actor's barriers are vetoed.
    static boolean stockOwnsMagicBarrier(Mob actor,ManasSkillInstance skill){
        return actor.getClass()==GreaterDaemonEntity.class&&MAGIC_BARRIER.equals(skill.getSkillId())
            &&skill.getSkill().getClass()==MagicBarrierMagic.class&&skill.getModes()==1
            &&GREATER_DAEMON.equals(BuiltInRegistries.ENTITY_TYPE.getKey(actor.getType()))
            &&VerifiedLanes.pinnedCore();
    }

    static boolean barrierSkill(ManasSkillInstance skill) {
        if (skill.getSkillId() == null) return false;
        var type = skill.getSkill().getClass();
        if (type != BarrierMagic.class && type != MagicBarrierMagic.class) return false;
        if (skill.getModes() != 1) return false;
        return switch (skill.getSkillId().toString()) {
            case "tensura:barrier" -> type == BarrierMagic.class;
            case "tensura:magic_barrier" -> type == MagicBarrierMagic.class;
            default -> false;
        };
    }

    static boolean barrier(AciApi.Adapter adapter) {
        return adapter == BARRIER;
    }

    private static Optional<AciApi.Adapter> create(Class<?> c,Spec s){
        try {var effect=Effects.resolve(s.effect); if(s.effect!=null&&effect==null)return Optional.empty(); boolean invisible=c.getSimpleName().equals("InvisibleMagic"),lighten=c.getSimpleName().equals("LightenMagic"); var conceal=invisible?Effects.resolve("tensura:PRESENCE_CONCEALMENT"):null; boolean antidote=c.getSimpleName().equals("AntidoteMagic"); boolean support=antidote||c.getSimpleName().equals("HealthcareMagic")||c.getSimpleName().equals("WindProtectionMagic"); var jump=lighten?Effects.resolve("vanilla:JUMP"):null; if(invisible&&conceal==null||lighten&&jump==null)return Optional.empty(); Field config=c.getDeclaredField("CONFIG");if(!config.trySetAccessible())return Optional.empty(); Object cfg=config.get(null);Field range=s.self?null:cfg.getClass().getField("range");Field mastered=s.masteredRange?cfg.getClass().getField("rangeMastered"):range;
            return Optional.of(new StandardCast.Profile(s.role, s.mode, s.priority, false,
                support||invisible||lighten||c.getSimpleName().equals("ProtectionMagic")||c.getSimpleName().equals("ReinforcementMagic")||c.getSimpleName().equals("EarthLockMagic"),
                (e,i)->{try{if(s.self)return 1;return (s.masteredRange&&i.isMastered(e)?mastered:range).getDouble(cfg);}catch(ReflectiveOperationException ex){return 0;}},
                (e,i,r)->antidote?ObjectSelectionHelper.getTargetingEntity(e,r,false):s.role==BUFF&&!e.isShiftKeyDown()?null:s.role==HEAL?ObjectSelectionHelper.getTargetingEntity(e,r,false):ObjectSelectionHelper.getTargetingEntity(e,r,false,true),
                (e,t,i)->t!=null&&(!(invisible||lighten||support)||Settings.expandedBuffs)&&(!antidote||(e.hasEffect(net.minecraft.world.effect.MobEffects.POISON)||e.hasEffect(net.minecraft.world.effect.MobEffects.WEAKNESS)||e.hasEffect(net.minecraft.world.effect.MobEffects.CONFUSION)))&&(!invisible||!e.hasEffect(conceal))&&(!lighten||!e.hasEffect(jump))&&(!s.masteredOnly||i.isMastered(e))&&(!s.grounded||t.onGround())&&(s.role!=BUFF||t==e&&!e.isShiftKeyDown())&&(effect==null||!t.hasEffect(effect)),
                t->s.role==CONTROL&&effect!=null?t.hasEffect(effect):null));
        }catch(ReflectiveOperationException|RuntimeException ex){System.getLogger("TensuraACI").log(System.Logger.Level.WARNING,"Adapter unavailable: "+c.getName(),ex);return Optional.empty();}
    }
}
