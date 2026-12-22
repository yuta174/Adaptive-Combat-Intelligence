package dev.tensura.aci;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.ability.magic.Element;
import io.github.manasmods.tensura.ability.magic.spiritual.wind.LightningLanceMagic;
import io.github.manasmods.tensura.entity.monster.FeatheredSerpentEntity;
import io.github.manasmods.tensura.entity.projectile.magic.*;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import java.util.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.projectile.Projectile;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
/** Exact private .250 profile. One native Lightning Lance may follow, never preempt, the serpent's independent stock Wind Sphere. */
final class SerpentLance {
 static final ResourceLocation ID=ResourceLocation.parse("tensura:lightning_lance");
 static boolean shape(ManasSkillInstance i){return i!=null&&ID.equals(i.getSkillId())&&i.getSkill().getClass()==LightningLanceMagic.class&&i.getModes()==1;}
 static boolean species(Mob a,ManasSkillInstance i){return a!=null&&a.getClass()==FeatheredSerpentEntity.class&&shape(i);}
 private static final Map<Mob,Long> SPHERE=new WeakHashMap<>(),STOCK=new WeakHashMap<>(),USED=new WeakHashMap<>();
 private static final Map<Mob,UUID> SPHERE_TARGET=new WeakHashMap<>();
 static void join(EntityJoinLevelEvent e){if(!Settings.serpentLance||e.loadedFromDisk()||!(e.getLevel() instanceof ServerLevel l)||!(e.getEntity() instanceof Projectile p)
  ||!(p.getOwner() instanceof Mob a)||a.getClass()!=FeatheredSerpentEntity.class||ProjectileSpells.marked(p))return;
  STOCK.put(a,l.getGameTime());
  if(p.getClass()==WindSphereProjectile.class&&a.getTarget() instanceof Mob foe){
   var sphere=(WindSphereProjectile)p;
   if(sphere.getMode()==0&&sphere.isNoGravity()&&sphere.getKnockForce()==3F&&sphere.getBurnTicks()==-1){
    SPHERE_TARGET.put(a,foe.getUUID());SPHERE.put(a,l.getGameTime());
   }
  }}
 static Long opportunity(Mob a){return SPHERE.get(a);}
 static boolean summoned(Mob a){var x=TensuraStorages.getExistenceFrom(a);return x==null||x.getSummoner()!=null||x.getSummonedSecond()>0;}
 static void spent(Mob a){var x=SPHERE.get(a);if(x!=null)USED.put(a,x);}
 static boolean contact(Mob a,Mob t,ManasSkillInstance i){
  if(!Settings.enabled||!Settings.serpentLance||!Settings.verifiedDefaults||Settings.legacyNativeAdapters||!species(a,i)||!(a.level() instanceof ServerLevel l)||!l.getServer().isSameThread()||!OfflinePackProjectileProfile.matches()
   ||t==null||summoned(a)||summoned(t)||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)||StockCastOwnership.blocksAci(a)||Combat.operatorDisabled(a)||a.isBaby()||a.isPassenger()||a.isVehicle()||a.isNoAi()||a.isSleeping()||a.isUsingItem()
   ||a.isShiftKeyDown()||a.getTarget()!=t||!VerifiedLanes.fieldOpponent(a,t)||!Combat.eligibleBaseDelayedAttack(a,t)||!a.hasLineOfSight(t)||a.distanceToSqr(t)>256||a.getAttributeValue(TensuraAttributes.WARP_SHOT)!=0
   ||i.isTemporarySkill()||i.shouldRemove()||i.getMastery()<0||i.isMastered(a)||i.isToggled())return false;
  var s=SkillAPI.getSkillsFrom(a);var spirit=TensuraStorages.getSpiritFrom(a);var spell=(LightningLanceMagic)i.getSkill();var grade=spirit==null?null:spirit.getSpiritLevel(Element.WIND);
  return s!=null&&s.getSkill(ID).orElse(null)==i&&((FeatheredSerpentEntity)a).getElemental()==Element.WIND&&((FeatheredSerpentEntity)a).getSpiritLevel().compareTo(spell.getLevel())>=0&&(grade==null||grade.compareTo(spell.getLevel())>=0)&&spell.getMagiculeCost(a,i,0)==1000&&spell.getAuraCost(a,i,0)==0&&spell.getDefaultCastTime()==40;
 }
 static boolean ready(Mob a,ManasSkillInstance i){if(!(Combat.currentHostile(a) instanceof Mob t)||!contact(a,t,i)||a.distanceToSqr(t)<36||i.onCoolDown(0))return false;
  var proof=SPHERE.get(a);if(proof==null||!t.getUUID().equals(SPHERE_TARGET.get(a))||Objects.equals(USED.get(a),proof))return false;
  long now=a.level().getGameTime();if(now-proof<5||now-proof>96||now-STOCK.getOrDefault(a,now)<5)return false;
  var memory=a.getBrain();long remain=Math.max((memory.hasMemoryValue(MemoryModuleType.ATTACK_COOLING_DOWN)?memory.getTimeUntilExpiry(MemoryModuleType.ATTACK_COOLING_DOWN):0),(memory.hasMemoryValue(net.tslat.smartbrainlib.registry.SBLMemoryTypes.SPECIAL_ATTACK_COOLDOWN.get())?memory.getTimeUntilExpiry(net.tslat.smartbrainlib.registry.SBLMemoryTypes.SPECIAL_ATTACK_COOLDOWN.get()):0));
  var x=TensuraStorages.getExistenceFrom(a);return remain>=5&&x!=null&&x.getMagicule()>=1000+Math.max(1,a.getAttributeValue(TensuraAttributes.MAX_MAGICULE)*.10);}
 private SerpentLance(){}
}
