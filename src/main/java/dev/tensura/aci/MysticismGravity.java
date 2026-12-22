package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.skill.Skill;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import io.github.manasmods.tensura.util.ObjectSelectionHelper;
import java.lang.reflect.Field;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Zombie;

/** Exact Mysticism 2.2.1 Gravity Flux. Routes only the mode exposed by the live Manas instance. */
final class MysticismGravity {
    private static final String ID="mysticism:gravity_flux";
    private static final String TYPE="io.github.Memoires.mysticism.ability.skill.extra.GravityFluxSkill";
    private static final ResourceLocation GRAVITY=ResourceLocation.parse("mysticism:gravity_fluctuation");
    private record Parameters(double reach,double duration,int potency,double secondaryDuration,int secondaryPotency){}
    private record Config(Object object,Field[] base,Field[] mastered){}
    private static final class Provider {
        static final Config CONFIG=resolve();
        private static Config resolve(){
            try {
                if(!NightmareDiscovery.hasDigest("mysticism","61e98fe4666cb2baa35396dca7d4e1bb7e41069f2ddfc4af9799b2bb5eb442d3"))return null;
                var field=Class.forName(TYPE,false,MysticismGravity.class.getClassLoader()).getDeclaredField("CONFIG");
                if(!field.trySetAccessible())return null;
                var c=field.getType();
                var keys=new String[]{"range","gravityDuration","gravityLevel","nauseaDuration","nauseaLevel"};
                var a=new Field[keys.length];var b=new Field[keys.length];
                for(int n=0;n<keys.length;n++){a[n]=c.getField(keys[n]);b[n]=c.getField(keys[n]+"Mastered");}
                return new Config(field.get(null),a,b);
            }catch(ReflectiveOperationException|java.io.IOException|java.security.GeneralSecurityException|RuntimeException|LinkageError ex){return null;}
        }
    }
    static boolean bounded(double reach,double duration,int level){
        return Double.isFinite(reach)&&reach>0&&reach<=24&&Double.isFinite(duration)&&duration>=1&&duration<=600
            &&level>=1&&level<=4;
    }
    private static Parameters parameters(Mob actor,ManasSkillInstance i){
        var c=Provider.CONFIG;if(c==null||c.object==null)return null;
        var f=i.isMastered(actor)?c.mastered:c.base;
        try{
            double reach=f[0].getDouble(c.object),duration=f[1].getDouble(c.object);
            int potency=f[2].getInt(c.object);
            double secondary=f[3].getDouble(c.object);
            int secondaryLevel=f[4].getInt(c.object);
            return bounded(reach,duration,potency)&&bounded(reach,secondary,secondaryLevel)
                ?new Parameters(reach,duration,potency,secondary,secondaryLevel):null;
        }catch(IllegalAccessException|RuntimeException ex){return null;}
    }
    private static final AciApi.Adapter FLUCTUATE=new StandardCast.Profile(AciApi.Role.CONTROL,0,64,false,false,
        (a,i)->{var p=parameters(a,i);return p==null?0:Math.min(p.reach,16);},
        (a,i,range)->{var p=parameters(a,i);return p==null?null:ObjectSelectionHelper.getTargetingEntity(a,p.reach,false,true);},
        (a,t,i)->t==Combat.currentHostile(a)&&candidate(a,i),MysticismGravity::hasGravity,true);
    private static Holder<MobEffect> burden(){return TensuraMobEffects.getReference(TensuraMobEffects.BURDEN);}
    private static Holder<MobEffect> gravity(){return BuiltInRegistries.MOB_EFFECT.getHolder(GRAVITY).orElse(null);}
    private static boolean hasGravity(LivingEntity victim){var h=gravity();return h!=null&&victim.hasEffect(h);}
    static boolean routed(AciApi.Adapter a){return a==FLUCTUATE;}
    static List<AciApi.Adapter> adapters(ManasSkillInstance i){
        if(!Settings.enabled||!Settings.mysticismGravity||!Settings.verifiedDefaults||Settings.legacyNativeAdapters
                ||i==null||i.getSkillId()==null||!(i.getSkill() instanceof Skill s)
                ||!ID.equals(i.getSkillId().toString())||!TYPE.equals(s.getClass().getName())||i.getModes()!=1
                ||!"gravity_flux.fluctuate".equals(s.getModeId(i,0))
                ||Provider.CONFIG==null)return List.of();
        return List.of(FLUCTUATE);
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        if(adapters(i).isEmpty()||!OfflinePackProjectileProfile.matches()||a.isBaby()||a.isPassenger()
                ||a.isVehicle()||a.isSleeping()||a.isUsingItem()||a.isNoAi()||Combat.owner(a)!=null
                ||StockCastOwnership.blocksAci(a)||i.shouldRemove()||i.isTemporarySkill()||i.isToggled()
                ||!(i.getMastery()>=0))return false;
        if(a.getClass()!=Zombie.class&&!VerifiedLanes.extendedActor(a,i))return false;
        var st=SkillAPI.getSkillsFrom(a);
        if(st==null||st.getSkill(i.getSkillId()).orElse(null)!=i)return false;
        if(!(Combat.currentHostile(a) instanceof Mob t)||!Combat.ordinaryMovementMob(t)||Combat.owner(t)!=null
                ||t.isPassenger()||t.isVehicle()||!Combat.eligibleBaseDelayedAttack(a,t)||!Combat.stillTargets(a,t)
                ||!NativeOwnership.singleOwnerLane(a,t,null)||gravity()==null||hasGravity(t)
                ||t.hasEffect(burden())||t.hasEffect(MobEffects.CONFUSION))return false;
        double d=a.distanceToSqr(t);
        var p=parameters(a,i);
        if(p==null||d>Math.pow(Math.min(p.reach,16),2))return false;
        // These audited native modes are free. If the provider ever reports payment, fail closed.
        var s=(Skill)i.getSkill();
        return s.getMagiculeCost(a,i,0)==0&&s.getAuraCost(a,i,0)==0;
    }
    private MysticismGravity(){}
}
