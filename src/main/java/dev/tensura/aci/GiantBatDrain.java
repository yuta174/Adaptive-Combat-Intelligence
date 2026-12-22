package dev.tensura.aci;
import dev.tensura.aci.mixin.DrainConfigAccessor;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.ability.skill.intrinsic.DrainSkill;
import io.github.manasmods.tensura.entity.monster.GiantBatEntity;
import io.github.manasmods.tensura.race.RaceUtils;
import io.github.manasmods.tensura.util.ObjectSelectionHelper;
import java.util.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.AABB;

/** Only the addon's synchronous Drain input; do not reproduce damage, healing, temporary learning, or native cooldown. */
public final class GiantBatDrain {
    static final ResourceLocation ID=ResourceLocation.parse("tensura:drain");
    static final StandardCast.Profile INPUT=new StandardCast.Profile(AciApi.Role.DAMAGE,0,78,false,false,
        (a,i)->range(),(a,i,r)->ObjectSelectionHelper.getTargetingEntity(a,r,false),(a,t,i)->target(a,i,t),t->null,true);
    private static final Map<Mob,Long> next=new WeakHashMap<>();
    static boolean matches(ManasSkillInstance i){return Settings.enabled&&Settings.verifiedDefaults&&!Settings.legacyNativeAdapters&&Settings.batDrain&&i!=null&&ID.equals(i.getSkillId())&&i.getSkill().getClass()==DrainSkill.class&&i.getModes()==1;}
    static double range(){double r=DrainConfigAccessor.aci$config().range;return r>0&&r<=8?r:0;}
    static boolean eligible(Mob a,ManasSkillInstance i){
        if(!matches(i)||a.getClass()!=GiantBatEntity.class||!OfflinePackProjectileProfile.matches()||a.isBaby()||a.isVehicle()||a.isPassenger()||a.isSleeping()||a.isUsingItem()||a.isNoAi()||Combat.owner(a)!=null||StockCastOwnership.blocksAci(a)
             ||i.isTemporarySkill()||i.shouldRemove()||i.isToggled()||!(i.getMastery()>=0)||i.onCoolDown(0)
             ||next.getOrDefault(a,Long.MIN_VALUE)>a.level().getGameTime()||a.getHealth()>=a.getMaxHealth()||!NativeOwnership.matched())return false;
        var store=SkillAPI.getSkillsFrom(a);var sk=(DrainSkill)i.getSkill();
        return store!=null&&store.getSkill(ID).orElse(null)==i&&sk.getMagiculeCost(a,i,0)==0&&sk.getAuraCost(a,i,0)==0;
    }
    static boolean target(Mob a,ManasSkillInstance i,LivingEntity t){
        double r=range();float hurt=DrainConfigAccessor.aci$config().drainAmount;
        if(!(t instanceof Mob foe)||!(r>0)||!(hurt>0&&hurt<=64)||!eligible(a,i)||a.getMaxHealth()-a.getHealth()<hurt
            ||t!=Combat.currentHostile(a)||!Combat.stillTargets(a,t)||Combat.owner(foe)!=null||!Combat.ordinaryMovementMob(foe)
            ||a.isWithinMeleeAttackRange(foe)||foe.invulnerableTime>0||RaceUtils.isBloodless(foe)||!a.hasLineOfSight(t)||a.distanceToSqr(t)>r*r
            ||!Combat.eligibleBaseDelayedAttack(a,t)||!NativeOwnership.singleOwnerLane(a,t,null))return false;
        var from=a.getEyePosition();var to=t.getEyePosition();var path=new AABB(from,to).inflate(.35);
        for(var by:a.level().getEntitiesOfClass(LivingEntity.class,path,x->x!=a&&x!=t&&x.isAlive()&&!x.isSpectator())){
            var box=by.getBoundingBox().inflate(.25);if(box.contains(from)||box.clip(from,to).isPresent())return false;
        }
        return true;
    }
    public static LivingEntity authorize(LivingEntity selected,ManasSkillInstance i,LivingEntity actor,int mode){
        if(!Combat.aciBatDrain(actor,i))return selected;
        if(!(actor instanceof Mob a)||mode!=0||selected==null||!Combat.authorizesDirectPress(a,selected,i,mode)||!target(a,i,selected))return null;
        // Native Drain can legitimately have zero cooldown when it does not borrow a skill. Pace AI attempts without altering that cooldown.
        next.put(a,a.level().getGameTime()+100);return selected;
    }
    private GiantBatDrain(){}
}
