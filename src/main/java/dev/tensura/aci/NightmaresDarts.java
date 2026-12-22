package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.magic.Magic;
import io.github.manasmods.tensura.util.ObjectSelectionHelper;
import java.lang.ref.WeakReference;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/** Only the exact learned Venom Dart mode. The add-on still owns damage, status, cost, timing and effects. */
public final class NightmaresDarts {
    public static final String POISON="com.github.hvnbael.trnightmare.ability.magic.water.poison.PoisonMagic";
    private static final String TYPE="com.github.hvnbael.trnightmare.ability.magic.water.poison.VenomDartMagic";
    static final ResourceLocation ID=ResourceLocation.parse("trnightmare:venom_dart");
    private static final WeakHashMap<Mob,Long> NO_OVERLAP=new WeakHashMap<>();
    private static final class Binding {static final List<AciApi.Adapter> ADAPTER=find();}

    static List<AciApi.Adapter> get(ManasSkillInstance skill){
        return ID.equals(skill.getSkillId())&&NightmaresSupport.matched()
            &&TYPE.equals(skill.getSkill().getClass().getName())?Binding.ADAPTER:List.of();
    }
    static boolean enabled(Mob actor,ManasSkillInstance skill){
        return Settings.projectiles || ID.equals(skill.getSkillId()) && LearnedFamilies.fieldControl(actor,skill);
    }
    static boolean delayed(AciApi.Adapter a){return a instanceof Profile;}

    public interface DartAccess {
        LivingEntity aci$target();
        Commit aci$commit();
        void aci$commit(Commit commit);
    }

    public record Commit(WeakReference<Mob> caster,WeakReference<LivingEntity> target,
                         WeakReference<ManasSkillInstance> skill,UUID owner,double range,long lands) {
        public boolean allows(LivingEntity recipient) {
            var actor=caster.get();
            var ability=skill.get();
            if(actor==null||recipient==null||recipient!=target.get()||ability==null
                ||!(actor.level() instanceof ServerLevel level)||recipient.level()!=level
                ||!level.getServer().isSameThread()||level.getGameTime()!=lands
                ||!Objects.equals(owner,Combat.owner(actor))||!enabled(actor,ability) || !Settings.legacyNativeAdapters && Settings.fieldControl
                    && (actor.getTarget()!=recipient || !LearnedFamilies.fieldControl(actor,ability))
                ||actor.distanceToSqr(recipient)>range*range
                ||SkillAPI.getSkillsFrom(actor).getSkill(ID).orElse(null)!=ability
                ||NightmaresOgres.matches(actor)&&!NightmaresOgres.ownsSkillLane(ID))return false;
            return loadedLine(level,actor.getEyePosition(),recipient.getEyePosition())
                &&Combat.eligibleDelayedAttack(actor,recipient);
        }
        public void outcome(LivingEntity recipient){
            var actor=caster.get();
            if(actor!=null)Combat.projectileOutcome(actor,recipient,ID,true);
        }
    }

    // Check the chunks the bounded native eye-to-eye guard may touch before raycasting.
    private static boolean loadedLine(ServerLevel level,Vec3 from,Vec3 to){
        var a=BlockPos.containing(from);
        var b=BlockPos.containing(to);
        for(int x=Math.min(a.getX(),b.getX())>>4;x<=(Math.max(a.getX(),b.getX())>>4);x++)
            for(int z=Math.min(a.getZ(),b.getZ())>>4;z<=(Math.max(a.getZ(),b.getZ())>>4);z++)
                if(!level.hasChunk(x,z))return false;
        return true;
    }

    // Called at the exact native queue insertion. A non-ACI cast passes through untouched.
    public static boolean admit(DartAccess dart,ServerLevel level,LivingEntity caster,LivingEntity nativeTarget,int delay){
        var input=Combat.activeDart(caster);
        if(input==null)return true;
        Mob actor=(Mob)caster;
        var skill=input.skill();
        var profile=(Profile)input.adapter();
        double range=profile.range(actor,skill);
        long now=level.getGameTime();
        if(actor.level()!=level||nativeTarget==null||nativeTarget!=input.target()
            ||nativeTarget!=dart.aci$target()||delay<1||delay>20||range<=0
            ||actor.distanceToSqr(nativeTarget)>range*range
            ||!loadedLine(level,actor.getEyePosition(),nativeTarget.getEyePosition())
            ||!Objects.equals(input.owner(),Combat.owner(actor))
            ||!Combat.eligibleDelayedAttack(actor,nativeTarget)||!profile.eligible(actor,nativeTarget,skill))return false;
        dart.aci$commit(new Commit(new WeakReference<>(actor),new WeakReference<>(nativeTarget),
            new WeakReference<>(skill),input.owner(),range,now+delay));
        NO_OVERLAP.put(actor,now+delay+1);
        return true;
    }

    private static List<AciApi.Adapter> find(){
        try{
            Method cfg=Class.forName(POISON).getDeclaredMethod("cfg");
            if(!cfg.trySetAccessible())return List.of();
            return List.of(new Profile(cfg));
        }catch(ReflectiveOperationException|RuntimeException|LinkageError error){return List.of();}
    }

    private record Profile(Method cfg) implements AciApi.Adapter {
        public AciApi.Role role(){return AciApi.Role.DAMAGE;}
        public int mode(){return 0;}
        public double priority(){return 65;}
        public boolean projectile(){return true;}
        public int castTicks(Mob actor,ManasSkillInstance skill){return ((Magic)skill.getSkill()).getCastingTime(skill,actor);}
        public double range(Mob actor,ManasSkillInstance skill){
            try{
                var root=(com.github.hvnbael.trnightmare.config.ability.magic.NightmarePoisonMagicConfig)cfg.invoke(null);
                var c=root.VenomDart;
                var t=root.Toxins;
                if(!Double.isFinite(c.range)||c.range<=0||c.range>48||!Double.isFinite(c.speed)
                    ||c.speed<.1||Math.ceil(c.range/c.speed)>20||c.castTicks<0||c.castTicks>100
                    ||!Double.isFinite(c.magiculeCost)||c.magiculeCost<0||c.cooldown<0
                    ||!Float.isFinite(c.damage)||c.damage<=0||!Float.isFinite(c.masteredDamage)||c.masteredDamage<=0
                    ||t.poisonSeconds<1||t.poisonSeconds>30||t.maxPoisonAmplifier<0||t.maxPoisonAmplifier>3)return 0;
                return Math.min(24,c.range);
            }catch(ReflectiveOperationException|RuntimeException|LinkageError error){return 0;}
        }
        public LivingEntity select(Mob actor,ManasSkillInstance skill){
            // This is only an aim check. The native block clip and hitbox ray are authoritative.
            return ObjectSelectionHelper.getTargetingEntity(actor,range(actor,skill),false,true);
        }
        public boolean eligible(Mob actor,LivingEntity target,ManasSkillInstance skill){
            return Settings.nightmaresMagic&&enabled(actor,skill)
                &&actor.level().getGameTime()>=NO_OVERLAP.getOrDefault(actor,Long.MIN_VALUE);
        }
    }
    private NightmaresDarts(){}
}
