package dev.tensura.aci;

import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.magic.Element;
import io.github.manasmods.tensura.ability.magic.spiritual.fire.FireBreathMagic;
import io.github.manasmods.tensura.config.ability.magic.SpiritualMagicConfig;
import io.github.manasmods.tensura.data.TensuraEntityTags;
import io.github.manasmods.tensura.entity.monster.SalamanderEntity;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;

/** Medium Flame's independent spiritual Fire Breath, not the intrinsic fire trail or ordinary bolts. */
final class SalamanderFireBreath {
    static final ResourceLocation ID=ResourceLocation.parse("tensura:fire_breath");
    static final int LIMIT=18;
    static final double RANGE=5.8;
    static final Map<Mob,Long> LAST_METER=new WeakHashMap<>();
    private SalamanderFireBreath(){}
    static boolean shape(ManasSkillInstance i){
        return Settings.salamanderFireBreath&&i!=null&&ID.equals(i.getSkillId())&&i.getModes()==1
            &&i.getSkill().getClass()==FireBreathMagic.class;
    }
    static boolean ready(Mob a,ManasSkillInstance i){
        if(!(a.getTarget() instanceof Mob t)||!eligible(a,t,i)||i.onCoolDown(0)||!FlameBreathChannel.starting(a,i))return false;
        var ep=TensuraStorages.getExistenceFrom(a);double max=a.getAttributeValue(TensuraAttributes.MAX_MAGICULE);
        return ep!=null&&Double.isFinite(max)&&ep.getMagicule()>=400+Math.max(1,max*.10)
            &&a.level().getGameTime()-LAST_METER.getOrDefault(a,-1000L)>=100;
    }
    static boolean clear(Mob a, Mob t){
        if(!(a.level() instanceof ServerLevel level))return false;
        var start=a.getEyePosition();var end=t.getBoundingBox().getCenter();
        if(!DirectVoiceCannon.loaded(level,start,end)||!DirectVoiceCannon.clear(level,a,start,end))return false;
        return level.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class,new AABB(start,end).inflate(.3),
            e->e!=a&&e!=t&&e.isAlive()&&e.getBoundingBox().inflate(.15).clip(start,end).isPresent()).isEmpty();
    }
    static boolean eligible(Mob a,Mob t,ManasSkillInstance i){
        if(!shape(i)||!Settings.enabled||!Settings.verifiedDefaults||Settings.legacyNativeAdapters||!OfflinePackProjectileProfile.matches()
            ||a.getClass()!=SalamanderEntity.class||!(a.level() instanceof ServerLevel level)||!level.getServer().isSameThread()
            ||a.getTarget()!=t||t.level()!=level||!VerifiedLanes.fieldOpponent(a,t)||!Combat.eligibleBaseDelayedAttack(a,t)
            ||a.isBaby()||a.isPassenger()||a.isVehicle()||a.isSleeping()||a.isUsingItem()||a.isShiftKeyDown()
            ||a.isInWaterOrRain()||t.isInWaterOrRain()||a.distanceToSqr(t)<9||a.distanceToSqr(t)>RANGE*RANGE
            ||!BuiltInRegistries.ENTITY_TYPE.getKey(t.getType()).getNamespace().equals("minecraft")
            ||t instanceof net.minecraft.world.entity.monster.Creeper||t.getType().is(TensuraEntityTags.NO_FORCED_MOVE)
            ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)||SerpentLance.summoned(a)||SerpentLance.summoned(t)
            ||i.isTemporarySkill()||i.shouldRemove()||i.isToggled()||i.getMastery()<0||i.isMastered(a)
            ||level.players().stream().anyMatch(p->p.distanceToSqr(a)<256||p.distanceToSqr(t)<256)||!clear(a,t))return false;
        var spell=(FireBreathMagic)i.getSkill();
        var spirit=(SalamanderEntity)a;var spirits=TensuraStorages.getSpiritFrom(a);
        var grade=spirits==null?null:spirits.getSpiritLevel(Element.FLAME);var storage=SkillAPI.getSkillsFrom(a);
        var cfg=ConfigRegistry.getConfig(SpiritualMagicConfig.class).FireBreath;
        return spirit.getElemental()==Element.FLAME&&spirit.getSpiritLevel().compareTo(spell.getLevel())>=0
            &&(grade==null||grade.compareTo(spell.getLevel())>=0)
            &&storage!=null&&storage.getSkill(ID).orElse(null)==i
            &&spell.getAuraCost(a,i,0)==0&&spell.getMagiculeCost(a,i,0)==200&&cfg.damage==15
            &&spell.getDefaultCastTime()==10&&spell.getCastingTime(i,a)==10;
    }
}
