package dev.tensura.aci;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.ability.skill.intrinsic.BodyArmorSkill;
import io.github.manasmods.tensura.entity.monster.ArmorsaurusEntity;
import io.github.manasmods.tensura.entity.monster.MetalSlimeEntity;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;

/** Use the native non-sneaking equipment press once. Never remove an equipped set or replace real gear. */
final class FaunaBodyArmor {
    static final ResourceLocation ID=ResourceLocation.parse("tensura:body_armor");
    static final AciApi.Adapter INPUT=new StandardCast.Profile(AciApi.Role.BUFF,0,68,false,true,
        (a,i)->1,(a,i,r)->null,(a,t,i)->a==t&&candidate(a,i),t->null,true);
    private static final EquipmentSlot[] ARMOR={EquipmentSlot.HEAD,EquipmentSlot.CHEST,EquipmentSlot.LEGS,EquipmentSlot.FEET};
    static boolean matches(ManasSkillInstance i){
        return Settings.enabled&&Settings.faunaArmor&&Settings.verifiedDefaults&&!Settings.legacyNativeAdapters&&i!=null
            &&ID.equals(i.getSkillId())&&i.getSkill().getClass()==BodyArmorSkill.class&&i.getModes()==1;
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        if(!matches(i)||(a.getClass()!=ArmorsaurusEntity.class&&a.getClass()!=MetalSlimeEntity.class)
                ||!OfflinePackProjectileProfile.matches()||a.isShiftKeyDown()||a.isBaby()||a.isPassenger()||a.isVehicle()
                ||a.isSleeping()||a.isUsingItem()||a.isNoAi()||Combat.owner(a)!=null||StockCastOwnership.blocksAci(a)
                ||i.isTemporarySkill()||i.shouldRemove()||i.isToggled()||i.onCoolDown(0)||!(i.getMastery()>=0))return false;
        var storage=SkillAPI.getSkillsFrom(a);
        if(storage==null||storage.getSkill(ID).orElse(null)!=i
                ||!(Combat.currentHostile(a) instanceof Mob t)||!Combat.ordinaryMovementMob(t)||Combat.owner(t)!=null
                ||!Combat.eligibleBaseDelayedAttack(a,t)||!Combat.stillTargets(a,t)||a.distanceToSqr(t)>144
                ||!NativeOwnership.matched()||!NativeOwnership.singleOwnerLane(a,t,null))return false;
        for(var slot:ARMOR)if(!a.getItemBySlot(slot).isEmpty())return false;
        var nativeSkill=(BodyArmorSkill)i.getSkill();
        double charge=nativeSkill.getMagiculeCost(a,i,0);
        return Double.isFinite(charge)&&charge>0&&nativeSkill.getAuraCost(a,i,0)==0;
    }
    private FaunaBodyArmor(){}
}
