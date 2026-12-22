package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.TensuraSkill;
import io.github.manasmods.tensura.ability.skill.intrinsic.*;
import io.github.manasmods.tensura.entity.magic.breath.*;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;

/** Opt-in single-mode native held input; never grants the skill or creates a projectile itself. */
final class IntrinsicBreaths {
    static final AciApi.Adapter INPUT = new StandardCast.Profile(AciApi.Role.DAMAGE,0,70,false,false,
        (a,s)->6,(a,s,r)->a.getTarget(),(a,t,s)->t instanceof Mob f&&stable(a,f,s),t->null,false,FlameBreathChannel.TICKS);
    private static Class<?> body(ManasSkillInstance s){
        if(!Settings.intrinsicBreathFamily||s==null||s.getSkillId()==null||s.getModes()!=1)return null;
        Class<?> k=s.getSkill().getClass();
        return switch(s.getSkillId().toString()){
            case "tensura:ice_breath" -> k==IceBreathSkill.class?IceBreathProjectile.class:null;
            case "tensura:thunder_breath" -> k==ThunderBreathSkill.class?ThunderBreathProjectile.class:null;
            case "tensura:paralysing_breath" -> k==ParalysingBreathSkill.class?ParalysingBreathProjectile.class:null;
            case "tensura:poisonous_breath" -> k==PoisonousBreathSkill.class?PoisonousBreathProjectile.class:null;
            default -> null;
        };
    }
    static boolean shape(ManasSkillInstance s){return body(s)!=null;}
    static boolean stable(Mob a,Mob f,ManasSkillInstance s){
        if(!shape(s)||!Settings.enabled||Settings.legacyNativeAdapters||!OfflinePackProjectileProfile.matches()
            ||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()||!VerifiedLanes.packFighter(a,s)
            ||a.getTarget()!=f||f.getTarget()!=a||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(f)||!VerifiedLanes.fieldOpponent(a,f)||!Combat.eligibleBaseDelayedAttack(a,f)
            ||f.level()!=w||a.distanceToSqr(f)<4||a.distanceToSqr(f)>36||!a.hasLineOfSight(f)
            ||!NativeOwnership.singleOwnerLane(a,f,Combat.owner(a))||SerpentLance.summoned(a)||SerpentLance.summoned(f)
            ||w.players().stream().anyMatch(p->p.distanceToSqr(a)<256||p.distanceToSqr(f)<256)
            ||!SalamanderFireBreath.clear(a,f))return false;
        var store=SkillAPI.getSkillsFrom(a);return store!=null&&store.getSkill(s.getSkillId()).orElse(null)==s;
    }
    static boolean ready(Mob a,ManasSkillInstance s){
        if(!(a.getTarget() instanceof Mob f)||!stable(a,f,s)||!FlameBreathChannel.starting(a,s)
            ||s.onCoolDown(0)||!s.canInteractSkill(a)||!s.canActivateSkill(a,0))return false;
        var nativeSkill=(TensuraSkill)s.getSkill();var data=TensuraStorages.getExistenceFrom(a);
        double cost=nativeSkill.getMagiculeCost(a,s,0),max=a.getAttributeValue(TensuraAttributes.MAX_MAGICULE);
        return data!=null && Double.isFinite(cost)&&cost>=0 && nativeSkill.getAuraCost(a,s,0)==0
            &&Double.isFinite(max)&&data.getMagicule()>=cost+Math.max(1,max*.10);
    }
    static boolean accepts(BreathEntity b,Mob a,ManasSkillInstance s,int tick){
        var nativeSkill=(TensuraSkill)s.getSkill();
        return tick==0 && b.getClass()==body(s) && b.getOwner()==a && b.getMode()==0
            &&Float.isFinite(b.getDamage()) && b.getDamage()>=0 && b.getApCost()==0
            && b.getMpCost()==nativeSkill.getMagiculeCost(a,s,0);
    }
    private IntrinsicBreaths(){}
}
