package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.manascore.skill.impl.SkillStorage;
import io.github.manasmods.tensura.ability.skill.extra.HeatWaveSkill;
import io.github.manasmods.tensura.entity.TensuraProjectile;
import io.github.manasmods.tensura.entity.human.ShizuEntity;
import io.github.manasmods.tensura.entity.magic.barrier.HeatStormEntity;
import io.github.manasmods.tensura.storage.TensuraStorages;
import java.lang.ref.WeakReference;
import java.util.*;
import java.util.function.BooleanSupplier;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/** One native Heat Storm held pulse on a separate stock-safe PvE lane; never sustained. */
public final class ShizuHeatStorm {
 static final ResourceLocation ID=ResourceLocation.parse("tensura:heat_wave");
 private static final String OWN="aci_shizu_heat_storm_v1",OWN_ID="AciHeatStormId";
 private static final int MODE=1,LIFE=30;
 private static final double MP=20;
 private static final ThreadLocal<Frame> ACTIVE=new ThreadLocal<>();
 private static final Map<Mob,Threat> THREATS=new WeakHashMap<>();
 private static final Map<Mob,Long> STOCK=new WeakHashMap<>(), SPACING=new WeakHashMap<>();
 private static final Map<HeatStormEntity,Lease> FIELDS=new WeakHashMap<>();
 private static final Map<Mob,WeakReference<HeatStormEntity>> ACTORS=new WeakHashMap<>();
 private record Threat(WeakReference<Mob> foe,long tick){}
 private record Lease(WeakReference<Mob> actor,WeakReference<Mob> target,WeakReference<ManasSkillInstance> skill,long born){}
 private static final class Frame {
  final Mob a,t;final ManasSkillInstance i;final ServerLevel l;final SkillStorage b;final NativeSlot slot;
  boolean storing,pressed,held,tried,paid,helper,inserted;HeatStormEntity field;
  Frame(Mob a,Mob t,ManasSkillInstance i,SkillStorage b,NativeSlot slot,ServerLevel l){this.a=a;this.t=t;this.i=i;this.b=b;this.slot=slot;this.l=l;}
 }
 private static final class Decline extends RuntimeException {Decline(){super(null,null,false,false);}}
 private static boolean allowed(Mob a){
  return Settings.shizuHeatStorm&&Settings.enabled&&Settings.verifiedDefaults&&!Settings.legacyNativeAdapters
   &&a.getClass()==ShizuEntity.class&&BuiltInRegistries.ENTITY_TYPE.getKey(a.getType()).toString().equals("tensura:shizu");
 }
 private static boolean live(Mob a,ServerLevel l){
  return l.getEntity(a.getUUID())==a&&a.level()==l&&a.isAlive()&&!a.isRemoved()&&!a.isNoAi()&&!a.isBaby()
   &&!a.isPassenger()&&!a.isVehicle()&&!a.isSleeping()&&!a.isInWaterOrRain()
   &&NativeOwnership.confirmedUnowned(a)&&!SerpentLance.summoned(a)&&!StockCastOwnership.blocksAci(a)
   &&!Combat.operatorDisabled(a)&&!Settings.blocked.contains(BuiltInRegistries.ENTITY_TYPE.getKey(a.getType()).toString());
 }
 private static boolean context(Mob a,Mob t,ManasSkillInstance i,ServerLevel l){
  if(!allowed(a)||!l.getServer().isSameThread()||!OfflinePackProjectileProfile.matches()||!VerifiedLanes.pinnedCore()
   ||!live(a,l)||!live(t,l)||!a.onGround()||!t.onGround()||a.isShiftKeyDown()||a.isUsingItem()
   ||Combat.progressionBusy(a)||a.getTarget()!=t||t.getTarget()!=a||!VerifiedLanes.fieldOpponent(a,t)||!a.hasLineOfSight(t)
   ||!BuiltInRegistries.ENTITY_TYPE.getKey(t.getType()).getNamespace().equals("minecraft")
   ||t instanceof Creeper||t.fireImmune()||a.distanceToSqr(t)<6.25||a.distanceToSqr(t)>20.25
   ||Math.abs(a.getY()-t.getY())>.85||i==null||!ID.equals(i.getSkillId())||i.getSkill().getClass()!=HeatWaveSkill.class
   ||i.isTemporarySkill()||i.shouldRemove()||i.isToggled()||i.isMastered(a)||!Double.isFinite(i.getMastery())
   ||i.getMastery()<0||i.getModes()!=2||!i.canInteractSkill(a)
   ||l.players().stream().anyMatch(p->p.distanceToSqr(a)<256||p.distanceToSqr(t)<256))return false;
  var c=HeatWaveSkill.CONFIG;var b=SkillAPI.getSkillsFrom(a);
  return c!=null&&c.magiculeCostStorm==MP&&c.stormDamage==5&&c.stormRadius==5&&c.stormBurnTick==200
   &&((HeatWaveSkill)i.getSkill()).getAuraCost(a,i,MODE)==0
   &&b!=null&&b.getSkill(ID).orElse(null)==i&&DirectVoiceCannon.loaded(l,a.getEyePosition(),t.getEyePosition())
   &&DirectVoiceCannon.clear(l,a,a.getEyePosition(),t.getEyePosition());
 }
 private static boolean quiet(Mob a,ServerLevel l){
  return l.getGameTime()-STOCK.getOrDefault(a,-200L)>=16
   &&l.getEntities(a,a.getBoundingBox().inflate(11),e->e instanceof TensuraProjectile p&&p.isAlive()
       &&p.getOwner()==a&&!marked(e)).isEmpty();
 }
 private static int slotTag(ManasSkillInstance i){return i.getTag()==null?0:i.getTag().getInt("BarrierID");}
 private static boolean ready(Frame f,boolean resource){
  var a=f.a;var i=f.i;var l=f.l;
  if(!context(a,f.t,i,l)||!(a.level() instanceof ServerLevel)||i.onCoolDown(MODE)||!i.canActivateSkill(a,MODE)||slotTag(i)!=0
   ||!quiet(a,l)||f.b!=SkillAPI.getSkillsFrom(a))return false;
  var t=THREATS.get(a);long now=l.getGameTime();
  if(t==null||t.foe.get()!=f.t||now-t.tick<1||now-t.tick>38||f.t.getRemainingFireTicks()>0)return false;
  var s=TensuraStorages.getAbilityFrom(a);
  if(s==null||s.getActivePreset()!=f.slot.preset()||!s.isAbilityInActivePreset(f.slot.index(),i.getSkill(),MODE))return false;
  var e=TensuraStorages.getExistenceFrom(a);double cap=io.github.manasmods.tensura.util.EnergyHelper.getMaxMagicule(a);
  return !resource||e!=null&&Double.isFinite(e.getMagicule())&&Double.isFinite(e.getAura())&&Double.isFinite(cap)&&cap>0&&e.getMagicule()>=2*MP+Math.max(1,cap*.10);
 }
 static void hurt(LivingDamageEvent.Post e){
  if(!(e.getEntity() instanceof Mob a)||!allowed(a)||!(a.level() instanceof ServerLevel l)||!l.getServer().isSameThread()
   ||!Float.isFinite(e.getNewDamage())||e.getNewDamage()<=0)return;
  var s=e.getSource();
  if(s.getEntity() instanceof Mob t&&s.getDirectEntity()==t&&s.is(DamageTypes.MOB_ATTACK)&&a.getTarget()==t&&t.getTarget()==a)
   THREATS.put(a,new Threat(new WeakReference<>(t),l.getGameTime()));
  else THREATS.remove(a);
 }
 static void stockDamage(LivingIncomingDamageEvent e){
  if(e.getSource().getEntity() instanceof Mob a&&allowed(a)&&!marked(e.getSource().getDirectEntity())
   &&a.level() instanceof ServerLevel l&&l.getServer().isSameThread())stock(a,l);
 }
 static void join(EntityJoinLevelEvent e){
  if(!(e.getLevel() instanceof ServerLevel l)||!(e.getEntity() instanceof TensuraProjectile p))return;
  if(marked(p)){
   if(e.loadedFromDisk()||!(p instanceof HeatStormEntity h)||!FIELDS.containsKey(h)){e.setCanceled(true);p.discard();}
   return;
  }
  if(!e.loadedFromDisk()&&p.getOwner() instanceof Mob a&&allowed(a))stock(a,l);
 }
 private static void stock(Mob a,ServerLevel l){
  STOCK.put(a,l.getGameTime());
  var ref=ACTORS.get(a);var f=ref==null?null:ref.get();if(f!=null)finish(f);
 }
 private static void cleanTag(ManasSkillInstance i,int id){
  var t=i==null?null:i.getTag();
  if(t!=null&&t.getInt(OWN_ID)==id&&id!=0){
   if(t.getInt("BarrierID")==id)t.remove("BarrierID");
   t.remove(OWN_ID);i.markDirty();
  }
 }
 static void tick(EntityTickEvent.Post e){
  if(!(e.getEntity() instanceof Mob a)||!allowed(a)||a.tickCount%4!=0||ACTIVE.get()!=null
   ||!(a.level() instanceof ServerLevel l)||!l.getServer().isSameThread()||!(a.getTarget() instanceof Mob t)||THREATS.get(a)==null
   ||l.getGameTime()-SPACING.getOrDefault(a,-200L)<110||ACTORS.containsKey(a))return;
  var b=SkillAPI.getSkillsFrom(a);var i=b==null?null:b.getSkill(ID).orElse(null);
  if(!context(a,t,i,l)||!b.getHeldSkills().isEmpty()||!quiet(a,l))return;
  var tag=i.getTag();if(tag!=null&&tag.getInt(OWN_ID)!=0&&l.getEntity(tag.getInt(OWN_ID))==null)cleanTag(i,tag.getInt(OWN_ID));
  if(slotTag(i)!=0||TensuraStorages.getAbilityFrom(a)==null)return;
  var s=NativeSlot.choose(a,i,MODE,true);if(s==null||!s.temporary())return;
  var f=new Frame(a,t,i,b,s,l);ACTIVE.set(f);
  try{s.perform(a,i,MODE,()->{
   if(!ready(f,true)||!b.startHoldSkill(i,s.index(),MODE)||!f.pressed
    ||b.getHeldSkills().stream().noneMatch(x->x.matches(i.getSkill(),MODE,s.index()))||!ready(f,true))return false;
   return i.onHeld(a,0,MODE)&&f.inserted;
  });}catch(Decline expected){}finally{
   ACTIVE.remove();if(f.tried)THREATS.remove(a);if(f.paid)SPACING.put(a,l.getGameTime());
   if(f.field!=null&&slotTag(i)==f.field.getId()){
    i.getOrCreateTag().putInt(OWN_ID,f.field.getId());i.markDirty();
   }
   if(f.field!=null&&!f.inserted)finish(f.field);
   var it=b.getHeldSkills().iterator();
   while(it.hasNext())if(it.next().matches(i.getSkill(),MODE,s.index())){it.remove();i.getSkill().removeAttributeModifiers(i,a,MODE);}
  }
 }
 private static Frame scope(LivingEntity a){var f=ACTIVE.get();return f!=null&&f.a==a?f:null;}
 public static boolean scoped(LivingEntity a){return scope(a)!=null;}
 public static boolean store(LivingEntity a,ManasSkillInstance i,int key,int mode,BooleanSupplier orig){
  var f=scope(a);if(f==null||f.storing||i!=f.i||key!=f.slot.index()||mode!=MODE)return false;
  f.storing=true;return orig.getAsBoolean()&&f.pressed;
 }
 public static void press(LivingEntity a,ManasSkillInstance i,int key,int mode,Runnable orig){
  var f=scope(a);
  if(f==null||!f.storing||f.pressed||i!=f.i||key!=f.slot.index()||mode!=MODE||!ready(f,true))throw new Decline();
  f.pressed=true;orig.run();
 }
 public static boolean hold(LivingEntity a,ManasSkillInstance i,int tick,int mode){
  var f=scope(a);if(f==null)return true;
  if(!f.pressed||f.held||i!=f.i||tick!=0||mode!=MODE||!ready(f,true))return false;
  f.held=true;return true;
 }
 public static boolean debit(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier orig){
  var f=scope(a);if(f==null)return orig.getAsBoolean();
  if(!f.held||f.tried||i!=f.i||mode!=MODE||!ready(f,true))return true;
  f.tried=true;var x=TensuraStorages.getExistenceFrom(a);double prev=x.getMagicule(),ap=x.getAura();
  if(orig.getAsBoolean())return true;
  f.paid=TensuraStorages.getExistenceFrom(a)==x&&Math.abs(prev-x.getMagicule()-MP)<1e-6&&ap==x.getAura();
  return !f.paid;
 }
 public static boolean helper(LivingEntity a,double ap,double mp,BooleanSupplier orig){
  var f=scope(a);if(f==null)return orig.getAsBoolean();
  if(!f.paid||f.helper||ap!=0||mp!=MP||!ready(f,false))return true;
  f.helper=true;var x=TensuraStorages.getExistenceFrom(a);double before=x.getMagicule(),aura=x.getAura();
  return orig.getAsBoolean()||TensuraStorages.getExistenceFrom(a)!=x||Math.abs(before-x.getMagicule()-MP)>1e-6||aura!=x.getAura();
 }
 public static boolean spawn(Level l,Entity e,BooleanSupplier orig){
  var f=ACTIVE.get();if(f==null||!(e instanceof HeatStormEntity field))return orig.getAsBoolean();
  if(!f.paid||!f.helper||f.field!=null||l!=f.l||field.getOwner()!=f.a||!ready(f,false)||field.getSkill()==null
   ||field.getSkill().getSkill()!=f.i.getSkill()||field.getMode()!=MODE||field.getDamage()!=5
   ||field.getSize()!=5||field.getHeight()!=0||field.getLife()!=LIFE||field.getTickEachHit()!=20||field.getMpCost()!=MP
   ||field.getApCost()!=0||field.getAge()!=0||!field.isFollowOwner()||field.getBurnTicks()!=200
   ||field.position().distanceToSqr(f.a.position().add(0,f.a.getBbHeight()/2-5,0))>1e-8)throw new Decline();
  f.field=field;
  field.getPersistentData().putBoolean(OWN,true);field.blocksBuilding=false;
  var rec=new Lease(new WeakReference<>(f.a),new WeakReference<>(f.t),new WeakReference<>(f.i),f.l.getGameTime());
  FIELDS.put(field,rec);ACTORS.put(f.a,new WeakReference<>(field));
  f.inserted=orig.getAsBoolean()&&f.l.getEntity(field.getUUID())==field;
  if(!f.inserted)throw new Decline(); // Factory ignores a false add result before writing BarrierID.
  return true;
 }
 public static boolean marked(Entity e){return e instanceof HeatStormEntity&&e.getPersistentData().getBoolean(OWN);}
 private static boolean active(HeatStormEntity f,Lease m){
  var a=m.actor.get();var t=m.target.get();var i=m.skill.get();
  return a!=null&&t!=null&&i!=null&&f.getOwner()==a&&!f.isRemoved()&&f.level() instanceof ServerLevel l
   &&l.getEntity(f.getUUID())==f&&l.getGameTime()>=m.born&&l.getGameTime()-m.born<=LIFE
   &&slotTag(i)==f.getId()&&context(a,t,i,l);
 }
 public static void fieldTick(HeatStormEntity f,Runnable orig){
  if(!marked(f)){orig.run();return;}
  var m=FIELDS.get(f);if(m==null||!active(f,m)){finish(f);return;}
  try{orig.run();}finally{if(f.isRemoved()||!active(f,m))finish(f);}
 }
 public static List<LivingEntity> recipients(HeatStormEntity f){
  var m=FIELDS.get(f);if(m==null||!active(f,m))return List.of();
  var t=m.target.get();return t!=null&&f.getBoundingBox().intersects(t.getBoundingBox())?List.of(t):List.of();
 }
 public static boolean mayContact(HeatStormEntity f,LivingEntity t){
  var m=FIELDS.get(f);return m!=null&&m.target.get()==t&&active(f,m)&&f.getBoundingBox().intersects(t.getBoundingBox());
 }
 public static boolean allow(Entity projectile,Entity target){
  return !marked(projectile)||projectile instanceof HeatStormEntity f&&target instanceof LivingEntity t&&mayContact(f,t);
 }
 private static void finish(HeatStormEntity f){
  var m=FIELDS.remove(f);
  if(m!=null){
   var a=m.actor.get();var ref=a==null?null:ACTORS.get(a);if(ref!=null&&ref.get()==f)ACTORS.remove(a);
   cleanTag(m.skill.get(),f.getId());
  }
  if(!f.isRemoved())f.discard();
 }
 static void target(LivingChangeTargetEvent e){
  if(e.isCanceled())return;
  for(var rec:List.copyOf(FIELDS.entrySet())){
   var lease=rec.getValue();
   var a=lease.actor.get();var t=lease.target.get();var f=rec.getKey();
   if(f!=null&&(e.getEntity()==a&&e.getNewAboutToBeSetTarget()!=t||e.getEntity()==t&&e.getNewAboutToBeSetTarget()!=a))finish(f);
  }
 }
 static void leave(net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent e){
  var entity=e.getEntity();
  for(var rec:List.copyOf(FIELDS.entrySet())){
   var f=rec.getKey();var l=rec.getValue();
   if(f!=null&&(entity==f||entity==l.actor.get()||entity==l.target.get()))finish(f);
  }
 }
 private ShizuHeatStorm(){}
}
