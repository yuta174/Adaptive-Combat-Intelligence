package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.skill.common.HydraulicPropulsionSkill;
import io.github.manasmods.tensura.util.ObjectSelectionHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Dolphin;
import net.minecraft.world.entity.LivingEntity;
import java.util.*;
import java.util.function.BooleanSupplier;
import net.minecraft.world.entity.monster.Drowned;
import net.minecraft.world.phys.Vec3;

/** Native riptide approach for an aquatic caster. No player spin attack is synthesized. */
public final class HydraulicCast {
    private static final ResourceLocation ID=ResourceLocation.parse("tensura:hydraulic_propulsion");
    private static final AciApi.Adapter INPUT=new StandardCast.Profile(AciApi.Role.CONTROL,0,62,false,false,
        (a,i)->9,(a,i,r)->ObjectSelectionHelper.getTargetingEntity(a,r,false),
        (a,t,i)->t==Combat.currentHostile(a)&&candidate(a,i),t->null,true);

    private static final class NativeConfig {
        static final io.github.manasmods.tensura.config.ability.skill.CommonSkillConfig.HydraulicPropulsion VALUE=load();
        private static io.github.manasmods.tensura.config.ability.skill.CommonSkillConfig.HydraulicPropulsion load(){
            try{
                var f=HydraulicPropulsionSkill.class.getDeclaredField("CONFIG");
                return f.trySetAccessible()?(io.github.manasmods.tensura.config.ability.skill.CommonSkillConfig.HydraulicPropulsion)f.get(null):null;
            }catch(ReflectiveOperationException|RuntimeException|LinkageError ex){return null;}
        }
    }

    static AciApi.Adapter adapter(ManasSkillInstance i){
        return Settings.enabled&&(Settings.aquaticMobility||Settings.dolphinPropulsion)&&Settings.verifiedDefaults&&!Settings.legacyNativeAdapters
            &&i!=null&&ID.equals(i.getSkillId())&&i.getSkill().getClass()==HydraulicPropulsionSkill.class
            &&i.getModes()==1?INPUT:null;
    }
    static boolean routed(AciApi.Adapter a){return a==INPUT;}

    static boolean candidate(Mob a,ManasSkillInstance i){
        boolean dolphin=a.getClass()==Dolphin.class;
        if(adapter(i)==null||!(a.getClass()==Drowned.class&&Settings.aquaticMobility||dolphin&&Settings.dolphinPropulsion)||!OfflinePackProjectileProfile.matches()
                ||a.isBaby()||a.isNoAi()||a.isSleeping()||a.isUsingItem()||a.isPassenger()||a.isVehicle()
                ||a.isAutoSpinAttack()||!a.isInWater()||a.getDeltaMovement().lengthSqr()>.25
                ||Combat.owner(a)!=null||StockCastOwnership.blocksAci(a)
                ||i.shouldRemove()||i.isTemporarySkill()||i.isToggled()||!(i.getMastery()>=0))return false;
        var storage=SkillAPI.getSkillsFrom(a);
        if(storage==null||storage.getSkill(ID).orElse(null)!=i)return false;
        if(!(Combat.currentHostile(a) instanceof Mob t)||!Combat.ordinaryMovementMob(t)||Combat.owner(t)!=null
                ||t.isPassenger()||t.isVehicle()||!t.isInWater()||!Combat.eligibleBaseDelayedAttack(a,t)
                ||!Combat.stillTargets(a,t)||!NativeOwnership.singleOwnerLane(a,t,null))return false;
        if(dolphin&&!dolphinReady((Dolphin)a,t,i))return false;
        var config=NativeConfig.VALUE;
        if(config==null||config.riptideLevel<1||config.riptideLevel>3
                ||!Double.isFinite(config.magiculeCost)||config.magiculeCost<=0)return false;
        Vec3 delta=t.getEyePosition().subtract(a.getEyePosition());
        return delta.lengthSqr()>25&&delta.lengthSqr()<=81&&Math.abs(delta.y)<=1&&waterCorridor(a,delta.normalize());
    }
    private static final Map<Mob,Long> LAST=new WeakHashMap<>();
    private static final class Input {final Dolphin a;final LivingEntity t;final ManasSkillInstance i;final int key;boolean admitted;Input(Dolphin a,LivingEntity t,ManasSkillInstance i,int key){this.a=a;this.t=t;this.i=i;this.key=key;}}
    private static final ThreadLocal<Input> ACTIVE=new ThreadLocal<>();
    private static boolean dolphinReady(Dolphin d,Mob target,ManasSkillInstance skill){
        if(!Settings.dolphinPropulsion||!NativeOwnership.matched()||!VerifiedLanes.fieldOpponent(d,target)||d.gotFish()||d.isLeashed()
                ||!d.getMainHandItem().isEmpty()||!d.getOffhandItem().isEmpty()||d.getAirSupply()<d.getMaxAirSupply()/2
                ||d.getMoistnessLevel()<1200||d.level().getNearestPlayer(d,10)!=null||!d.isInWater()||!target.isInWater()
                ||d.isShiftKeyDown()||skill.onCoolDown(0))return false;
        // Dolphins avoid guardians: never use the dash to overrule that retreat.
        if(target instanceof net.minecraft.world.entity.monster.Guardian||!d.level().getEntitiesOfClass(net.minecraft.world.entity.monster.Guardian.class,d.getBoundingBox().inflate(8),LivingEntity::isAlive).isEmpty())return false;
        var v=LAST.get(d);if(v!=null&&d.level().getGameTime()-v>=0&&d.level().getGameTime()-v<80)return false;
        var nativeSkill=(HydraulicPropulsionSkill)skill.getSkill();
        if(nativeSkill.getMagiculeCost(d,skill,0)!=2||nativeSkill.getAuraCost(d,skill,0)!=0
                ||io.github.manasmods.tensura.storage.TensuraStorages.getExistenceFrom(d).getMagicule()<4)return false;
        Vec3 direction=target.getEyePosition().subtract(d.getEyePosition()).normalize();
        // Occupied water starts count too, not only solid blocks: don't dash through a bystander.
        var swept=d.getBoundingBox().expandTowards(direction.scale(3.5)).inflate(.12);
        return d.level().getEntitiesOfClass(LivingEntity.class,swept,e->e!=d&&e!=target&&e.isAlive()&&!e.isSpectator()).isEmpty();
    }
    static boolean pressDolphin(Mob mob,LivingEntity target,ManasSkillInstance skill,int key,BooleanSupplier run){
        if(!(mob instanceof Dolphin d)||ACTIVE.get()!=null||Combat.currentHostile(d)!=target||!candidate(d,skill))return false;
        var ctx=new Input(d,target,skill,key);ACTIVE.set(ctx);
        try{boolean ok=run.getAsBoolean();if(ctx.admitted&&ok&&d.getDeltaMovement().lengthSqr()>.36){LAST.put(d,d.level().getGameTime());return true;}return false;}
        finally{ACTIVE.remove();}
    }
    public static boolean admit(LivingEntity entity,ManasSkillInstance i,int k,int mode){
        var c=ACTIVE.get();if(c==null||c.a!=entity)return true;
        if(c.admitted||c.i!=i||c.key!=k||mode!=0||Combat.currentHostile(c.a)!=c.t||!candidate(c.a,i))return false;
        c.admitted=true;return true;
    }
    private static boolean waterCorridor(Mob a,Vec3 direction){
        // At most 3 blocks/tick from the native push, plus the permitted pre-cast speed.
        var level=a.level();
        for(int i=1;i<=7;i++){
            Vec3 step=direction.scale(.5*i);
            var at=a.position().add(step);
            var block=BlockPos.containing(at.x,at.y+.4,at.z);
            if(!level.hasChunkAt(block)||!level.getFluidState(block).is(FluidTags.WATER)
                    ||!level.noCollision(a,a.getBoundingBox().move(step)))return false;
        }
        return true;
    }
    private HydraulicCast(){}
}
