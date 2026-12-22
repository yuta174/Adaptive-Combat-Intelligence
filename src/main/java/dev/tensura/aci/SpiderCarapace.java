package dev.tensura.aci;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.ability.skill.Skill;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Mob;
import io.github.manasmods.manascore.skill.impl.TickingSkill;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.world.entity.ai.attributes.Attributes;
import io.github.manasmods.tensura.entity.monster.ArmyWaspEntity;
import io.github.manasmods.tensura.entity.monster.BlackSpiderEntity;
import io.github.manasmods.tensura.entity.monster.KnightSpiderEntity;

/** A defensive held window, not a permanent toggle or a new attribute implementation. */
final class SpiderCarapace {
    static final ResourceLocation ID=ResourceLocation.parse("mysticism:exoskeleton"),
        DRAGON=ResourceLocation.parse("tensura:dragon_skin");
    static final AciApi.Adapter INPUT=new StandardCast.Profile(AciApi.Role.BUFF,0,76,false,true,
        (a,i)->1,(a,i,r)->null,(a,t,i)->a==t&&candidate(a,i),t->null,false,28);
    static boolean matches(ManasSkillInstance i){
        return Settings.enabled&&Settings.spiderCarapace&&Settings.verifiedDefaults&&!Settings.legacyNativeAdapters
            &&i!=null&&ID.equals(i.getSkillId())&&i.getModes()==1&&i.getSkill() instanceof Skill
            &&i.getSkill().getClass().getName().equals("io.github.Memoires.mysticism.ability.skill.intrinsic.ExoskeletonSkill");
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        if(!matches(i)||(a.getClass()!=ArmyWaspEntity.class&&a.getClass()!=BlackSpiderEntity.class&&a.getClass()!=KnightSpiderEntity.class)
                ||!OfflinePackProjectileProfile.matches()||a.isBaby()||a.isVehicle()||a.isPassenger()||a.isSleeping()
                ||a.isNoAi()||a.isUsingItem()||Combat.owner(a)!=null||StockCastOwnership.blocksAci(a)
                ||i.isTemporarySkill()||i.shouldRemove()||i.isToggled()||!(i.getMastery()>=0)||i.isMastered(a)||i.onCoolDown(0))return false;
        var store=SkillAPI.getSkillsFrom(a);
        if(store==null||store.getSkill(ID).orElse(null)!=i||store.getSkill(DRAGON).map(ManasSkillInstance::isToggled).orElse(false)
                ||!(Combat.currentHostile(a) instanceof Mob t)||a.getLastHurtByMob()!=t||a.getLastDamageSource()==null
                ||a.getLastDamageSource().getEntity()!=t||!Combat.ordinaryMovementMob(t)||Combat.owner(t)!=null
                ||!Combat.eligibleBaseDelayedAttack(a,t)||!Combat.stillTargets(a,t)||a.distanceToSqr(t)>64
                ||!NativeOwnership.matched()||!NativeOwnership.singleOwnerLane(a,t,null))return false;
        var armor=a.getAttribute(Attributes.ARMOR);var toughness=a.getAttribute(Attributes.ARMOR_TOUGHNESS);
        if(armor==null||toughness==null)return false;
        var nativeSkill=(Skill)i.getSkill();if(nativeSkill.getMagiculeCost(a,i,0)!=0||nativeSkill.getAuraCost(a,i,0)!=0)return false;
        int age=a.tickCount-a.getLastHurtByMobTimestamp();
        if(Combat.holdsSpiderCarapace(a,i))return age>=0&&age<=60;
        return age>=0&&age<=28&&(i.getTag()==null||!i.getTag().getBoolean("IsHeld"))
            &&armor.getModifier(ID)==null&&toughness.getModifier(ID)==null&&store.getHeldSkills().isEmpty();
    }
    // Attribute keys are shared with the stock skill. Release only this input's exact native results.
    private record Contribution(ManasSkillInstance instance,AttributeModifier armor,AttributeModifier toughness){}
    private static final Map<TickingSkill,Contribution> contributions=new WeakHashMap<>();
    static boolean hold(Mob actor,ManasSkillInstance i,TickingSkill h){
        var armor=actor.getAttribute(Attributes.ARMOR);var tough=actor.getAttribute(Attributes.ARMOR_TOUGHNESS);
        if(armor==null||tough==null)return false;
        var previous=contributions.get(h);
        if(previous==null){
            if(h.getDuration()!=0||armor.getModifier(ID)!=null||tough.getModifier(ID)!=null)return false;
        }else if(previous.instance()!=i||previous.armor()!=armor.getModifier(ID)||previous.toughness()!=tough.getModifier(ID))return false;
        boolean keep=i.onHeld(actor,h.getDuration(),0);
        if(previous==null&&i.getTag()!=null&&i.getTag().getBoolean("IsHeld")&&armor.getModifier(ID)!=null)
            contributions.put(h,new Contribution(i,armor.getModifier(ID),tough.getModifier(ID)));
        return keep;
    }
    static void finish(Mob actor,ManasSkillInstance i,TickingSkill h){
        var applied=contributions.remove(h);
        if(applied==null||applied.instance()!=i||i.isToggled()||i.isMastered(actor)
                ||i.getTag()==null||!i.getTag().getBoolean("IsHeld"))return;
        var armor=actor.getAttribute(Attributes.ARMOR);var tough=actor.getAttribute(Attributes.ARMOR_TOUGHNESS);
        var store=SkillAPI.getSkillsFrom(actor);
        if(armor==null||tough==null||armor.getModifier(ID)!=applied.armor()||tough.getModifier(ID)!=applied.toughness()
                ||store==null||store.getSkill(ID).orElse(null)!=i
                ||store.getHeldSkills().stream().anyMatch(x->x!=h&&x.getSkill()==i.getSkill()))return;
        i.onRelease(actor,h.getDuration(),h.getKeyNumber(),0);
    }
    private SpiderCarapace(){}
}
