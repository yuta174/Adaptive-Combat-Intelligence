package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.skill.Skill;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Zombie;

/** Origins 2.0.5 press mode one only. Holding periodically charges, release is mode zero only. */
final class OriginsSpiritCoat {
    private OriginsSpiritCoat(){}
    private static final ResourceLocation ID=ResourceLocation.parse("trorigins:dragon_spirit_haki");
    private static final ResourceLocation COAT=ResourceLocation.parse("trorigins:dragon_spirit_coat");
    private static final ResourceLocation FORM=ResourceLocation.parse("trorigins:dragon_transformation");
    static final StandardCast.Profile INPUT=new StandardCast.Profile(AciApi.Role.BUFF,1,68,false,true,
        (a,i)->1,(a,i,r)->null,(a,t,i)->t==a&&ready(a,i),t->null,true);

    static boolean matches(ManasSkillInstance i){
        return Settings.originsSpiritCoat&&Settings.enabled&&Settings.verifiedDefaults&&!Settings.legacyNativeAdapters
            &&i!=null&&ID.equals(i.getSkillId())&&OfflinePackProjectileProfile.matches()&&StockCastOwnership.pinnedPair()
            &&i.getSkill() instanceof Skill skill&&i.getModes()==3
            &&skill.getClass().getName().equals("io.github.dranyas.trorigins.ability.extra.DragonSpiritHakiSkill")
            &&"haki.coat".equals(skill.getModeId(i,1));
    }
    static boolean ready(Mob a,ManasSkillInstance i){
        if(!matches(i)||a.getClass()!=GoblinEntity.class||!(a.level() instanceof ServerLevel l)
            ||!l.getServer().isSameThread()||!(Combat.currentHostile(a) instanceof Zombie t)||t.getClass()!=Zombie.class
            ||a.getTarget()!=t||t.getTarget()!=a||t.level()!=l||l.getEntity(a.getUUID())!=a||l.getEntity(t.getUUID())!=t
            ||a.isBaby()||t.isBaby()||a.isNoAi()||t.isNoAi()||a.isVehicle()||t.isVehicle()||a.isPassenger()||t.isPassenger()
            ||a.isUsingItem()||a.isSleeping()||a.isShiftKeyDown()||a.distanceToSqr(t)>16||!a.hasLineOfSight(t)
            ||l.getNearestPlayer(a,48)!=null||!Combat.eligibleBaseDelayedAttack(a,t)||StockCastOwnership.blocksAci(a)
            ||NativeOrigins.changing(a)||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)
            ||!NativeOwnership.singleOwnerLane(a,t,null)||SerpentLance.summoned(a)||SerpentLance.summoned(t)
            ||i.isSubInstance()||i.isTemporarySkill()||i.shouldRemove()||!(i.getMastery()>=0)||i.isMastered(a)
            ||i.isToggled()||i.onCoolDown(1)||!i.canInteractSkill(a)||!i.canActivateSkill(a,1))return false;
        var book=SkillAPI.getSkillsFrom(a);
        if(book==null||book.getSkill(ID).orElse(null)!=i)return false;
        var effect=BuiltInRegistries.MOB_EFFECT.getHolder(COAT).orElse(null);
        var form=BuiltInRegistries.MOB_EFFECT.getHolder(FORM).orElse(null);
        var skill=(Skill)i.getSkill();
        double mp=skill.getMagiculeCost(a,i,1);
        return effect!=null&&form!=null&&!a.hasEffect(effect)&&!a.hasEffect(form)
            &&Double.isFinite(mp)&&mp>0&&skill.getAuraCost(a,i,1)==0;
    }
}
