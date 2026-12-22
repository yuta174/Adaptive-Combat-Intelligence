package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.ability.magic.Element;
import io.github.manasmods.tensura.ability.magic.spiritual.wind.WindBladeMagic;
import io.github.manasmods.tensura.entity.monster.FeatheredSerpentEntity;
import io.github.manasmods.tensura.entity.projectile.magic.WindBladeProjectile;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.ObjectSelectionHelper;
import java.lang.ref.WeakReference;
import java.util.*;
import java.util.function.BooleanSupplier;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Native unassisted Wind Blade on Feathers, strictly beyond all stock ranged goals in the pinned stack. */
public final class SerpentWindBlade {
 static final ResourceLocation ID=ResourceLocation.parse("tensura:wind_blade");
 private static final ResourceLocation SERPENT=ResourceLocation.parse("tensura:feathered_serpent");
 private static final String MARK="aci_serpent_wind_blade_221";
 static final double RANGE=36, MIN=32.25;
 private static final int WINDUP=40, LEASE=33, GAP=100;
 private static final ThreadLocal<Frame> CURRENT=new ThreadLocal<>();
 private static final Map<WindBladeProjectile,Flight> FLIGHTS=new WeakHashMap<>();
 private static final Map<Mob,Long> SPENT=new WeakHashMap<>();
 private static final class Frame {
  final Mob a,t;final ManasSkillInstance i;boolean entered,tried,billed,spawned;WindBladeProjectile offered;
  Frame(Mob a,Mob t,ManasSkillInstance i){this.a=a;this.t=t;this.i=i;}
 }
 private static final class Flight {
  final WeakReference<Mob> a,t;final WeakReference<ManasSkillInstance> i;final Vec3 direction;final long deadline;
  boolean using,used;
  Flight(Frame f,WindBladeProjectile w){a=new WeakReference<>(f.a);t=new WeakReference<>(f.t);i=new WeakReference<>(f.i);
   direction=w.getDeltaMovement().normalize();deadline=w.level().getGameTime()+LEASE;}
 }
 private SerpentWindBlade(){}
 static boolean shape(ManasSkillInstance i){return i!=null&&ID.equals(i.getSkillId())&&i.getModes()==1&&i.getSkill().getClass()==WindBladeMagic.class;}
 static boolean species(Mob a,ManasSkillInstance i){
  return a!=null&&a.getClass()==FeatheredSerpentEntity.class&&SERPENT.equals(BuiltInRegistries.ENTITY_TYPE.getKey(a.getType()))&&shape(i);
 }
 static boolean lane(Mob a,ManasSkillInstance i){return Settings.serpentWindBlade&&species(a,i)&&OfflinePackProjectileProfile.matches();}
 static double range(Mob a,ManasSkillInstance i,double inherited){return lane(a,i)?RANGE:inherited;}
 static boolean candidate(Mob a,ManasSkillInstance i){return a!=null&&a.getTarget() instanceof Mob foe&&qualified(a,foe,i,true);}
 private static boolean qualified(Mob a,Mob t,ManasSkillInstance i,boolean before){
  if(!Settings.enabled||!Settings.serpentWindBlade||!Settings.verifiedDefaults||Settings.legacyNativeAdapters||!species(a,i)
    ||!(a.level() instanceof ServerLevel l)||!l.getServer().isSameThread()||!OfflinePackProjectileProfile.matches()
    ||l.getEntity(a.getUUID())!=a||t.level()!=l||l.getEntity(t.getUUID())!=t
    ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)||SerpentLance.summoned(a)||SerpentLance.summoned(t)
    ||!a.isAlive()||a.isRemoved()||a.isNoAi()||a.isBaby()||a.isPassenger()||a.isVehicle()||a.isSleeping()||a.isUsingItem()||a.isShiftKeyDown()
    ||a instanceof TamableAnimal pet&&(pet.isTame()||pet.isOrderedToSit())
    ||Combat.operatorDisabled(a)||StockCastOwnership.blocksAci(a)||Settings.blocked.contains(SERPENT.toString())
    ||!t.isAlive()||t.isRemoved()||t.isNoAi()||t.isInvulnerable()||!ResourceLocation.DEFAULT_NAMESPACE.equals(BuiltInRegistries.ENTITY_TYPE.getKey(t.getType()).getNamespace())
    ||a.getTarget()!=t||!VerifiedLanes.fieldOpponent(a,t)||!Combat.eligibleBaseDelayedAttack(a,t)
    ||a.distanceToSqr(t)<MIN*MIN||a.distanceToSqr(t)>RANGE*RANGE||!a.hasLineOfSight(t)||a.getAttributeValue(TensuraAttributes.WARP_SHOT)!=0
    ||i.isTemporarySkill()||i.shouldRemove()||i.isToggled()||!Double.isFinite(i.getMastery())||i.getMastery()<0||i.isMastered(a))return false;
  var start=a.getEyePosition();var end=t.getEyePosition();var around=new AABB(start,end).inflate(7);
  if(!DirectVoiceCannon.loaded(l,start,end)||!DirectVoiceCannon.clear(l,a,start,end)
    ||l.players().stream().anyMatch(p->around.inflate(4).intersects(p.getBoundingBox()))
    ||!l.getEntities(a,around,q->q instanceof Projectile p&&q.isAlive()&&p.getOwner()==a&&!marked(p)).isEmpty())return false;
  var blade=(WindBladeMagic)i.getSkill();var caster=(FeatheredSerpentEntity)a;
  var b=SkillAPI.getSkillsFrom(a);var x=TensuraStorages.getExistenceFrom(a);var spirits=TensuraStorages.getSpiritFrom(a);
  var grade=spirits==null?null:spirits.getSpiritLevel(Element.WIND);
  if(b==null||b.getSkill(ID).orElse(null)!=i||x==null||x.getHarvestTick()>0||x.getHarvestGiftTick()>0
    ||caster.getElemental()!=Element.WIND||caster.getSpiritLevel().compareTo(blade.getLevel())<0||(grade!=null&&grade.compareTo(blade.getLevel())<0)
    ||blade.getDefaultCastTime()!=WINDUP||blade.getCastingTime(i,a)!=WINDUP||blade.getMagiculeCost(a,i,0)!=500||blade.getAuraCost(a,i,0)!=0)return false;
  if(!before)return true;
  double mp=x.getMagicule(),max=a.getAttributeValue(TensuraAttributes.MAX_MAGICULE);
  return Double.isFinite(mp)&&Double.isFinite(max)&&mp>=500+Math.max(1,max*.1)
    &&!i.onCoolDown(0)&&i.canActivateSkill(a,0)&&i.canInteractSkill(a)&&l.getGameTime()-SPENT.getOrDefault(a,-3L*GAP)>=GAP
    &&i.getMastery()+4<i.getMaxMastery();
 }
 private static LivingEntity ray(Mob a){return ObjectSelectionHelper.getTargetingEntity(a,RANGE,false,true);}
 static boolean release(Mob a,LivingEntity target,ManasSkillInstance i,Runnable nativeRelease){
  if(CURRENT.get()!=null||!(target instanceof Mob t)||!qualified(a,t,i,true)||ray(a)!=t)return false;
  var f=new Frame(a,t,i);CURRENT.set(f);
  try{ProjectileSpells.release(a,t,i,0,nativeRelease);return f.spawned;}
  finally{if(f.billed)SPENT.put(a,a.level().getGameTime());CURRENT.remove();}
 }
 public static boolean scoped(LivingEntity a){var f=CURRENT.get();return f!=null&&f.a==a;}
 public static boolean enters(LivingEntity a,ManasSkillInstance i,int ticks,int mode){
  var f=CURRENT.get();if(f==null||f.a!=a)return true;
  if(f.entered||f.i!=i||ticks!=WINDUP||mode!=0||!qualified(f.a,f.t,i,true)||ray(f.a)!=f.t)return false;
  f.entered=true;return true;
 }
 public static boolean cost(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier original){
  var f=CURRENT.get();if(f==null||f.a!=a)return original.getAsBoolean();
  if(!f.entered||f.tried||f.i!=i||mode!=0||!qualified(f.a,f.t,i,true)||ray(f.a)!=f.t)return true;
  f.tried=true;var x=TensuraStorages.getExistenceFrom(a);double before=x.getMagicule(),aura=x.getAura();
  boolean reject=original.getAsBoolean();double mp=before-x.getMagicule();
  f.billed=mp>0;
  return reject||mp!=500||aura!=x.getAura();
 }
 private static boolean shapeFlight(WindBladeProjectile w){
  var v=w.getDeltaMovement();double speed=v.lengthSqr();
  return !w.noPhysics&&w.isNoGravity()&&Double.isFinite(speed)&&speed>=.01&&speed<=9&&w.getSpeed()==1.5
   &&w.getDamage()==20&&w.getKnockForce()==2&&w.getMode()==0&&w.getSecondaryDamage()==0&&w.getArmorHurt()==0
   &&w.getHitRadius()==0&&w.getEffectRange()==0&&w.getMobEffect()==null&&w.getExplosionRadius()==0&&w.getBurnTicks()==0
   &&!w.isPiercingBlock()&&!w.isPiercingEntity()&&!w.isIgnoreInvulnerabilityOnHit()&&w.getDelayTick()==0;
 }
 public static boolean spawn(Level l,Entity e,LivingEntity a,ManasSkillInstance i,BooleanSupplier original){
  var f=CURRENT.get();if(f==null||f.a!=a)return original.getAsBoolean();
  if(!f.billed||f.offered!=null||f.i!=i||l!=a.level()||!(e instanceof WindBladeProjectile w)||w.getClass()!=WindBladeProjectile.class
    ||w.getOwner()!=a||!ProjectileSpells.marked(w)||!qualified(f.a,f.t,i,false)||ray(f.a)!=f.t||!shapeFlight(w)
    ||w.getSkill()==null||w.getSkill().getSkill()!=i.getSkill())return false;
  var world=(ServerLevel)l;var eyes=a.getEyePosition();var from=w.getBoundingBox().getCenter();
  var impact=f.t.getBoundingBox().inflate(.16).clip(from,from.add(w.getDeltaMovement().normalize().scale(RANGE)));
  if(eyes.distanceToSqr(from)>4||impact.isEmpty()||!DirectVoiceCannon.clear(world,f.a,eyes,from)||!DirectVoiceCannon.clear(world,f.a,from,impact.get()))return false;
  f.offered=w;w.getPersistentData().putBoolean(MARK,true);FLIGHTS.put(w,new Flight(f,w));f.spawned=original.getAsBoolean();
  if(!f.spawned){FLIGHTS.remove(w);w.discard();}return f.spawned;
 }
 public static boolean marked(Entity e){return e instanceof WindBladeProjectile&&e.level() instanceof ServerLevel&&e.getPersistentData().getBoolean(MARK);}
 public static boolean flight(Entity e){
  if(!marked(e))return true;
  var w=(WindBladeProjectile)e;var l=(ServerLevel)e.level();var f=FLIGHTS.get(w);if(f==null||f.used||e.isRemoved()||e.isPassenger()||l.getGameTime()>=f.deadline||!shapeFlight(w))return false;
  var a=f.a.get();var t=f.t.get();var i=f.i.get();if(a==null||t==null||i==null||w.getOwner()!=a||!qualified(a,t,i,false))return false;
  var from=w.getBoundingBox().getCenter();var v=w.getDeltaMovement();
  return v.normalize().dot(f.direction)>.9995&&DirectVoiceCannon.loaded(l,from,from.add(v))&&DirectVoiceCannon.clear(l,a,from,from.add(v));
 }
 public static boolean contact(Entity e,Entity target){
  if(!marked(e))return true;var f=FLIGHTS.get(e);
  if(f==null||!flight(e))return false;
  // A real barrier may still intercept the native projectile. It never hits an unrelated living entity.
  if(target instanceof io.github.manasmods.tensura.entity.magic.barrier.BarrierPart)return true;
  var to=target.getBoundingBox().getCenter();var from=e.getBoundingBox().getCenter();
  return target==f.t.get()&&from.distanceToSqr(to)<=16&&DirectVoiceCannon.clear((ServerLevel)e.level(),f.a.get(),from,to);
 }
 public static void impact(WindBladeProjectile w,Entity target,Runnable original){
  if(!marked(w)){original.run();return;}
  if(!contact(w,target))return;var f=FLIGHTS.get(w);if(f.using)return;
  f.using=true;try{original.run();}finally{f.using=false;f.used=true;w.discard();}
 }
}
