package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.ability.skill.Skill;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.EnergyHelper;
import io.github.manasmods.tensura.util.ObjectSelectionHelper;
import java.lang.reflect.Field;
import java.util.function.*;
import java.util.*;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Skeleton;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/** Exact native extra Halo presses. Provisional source only. No substitute hit, target, fee or recovery. */
public enum ScopedAscensionHalo implements AciApi.Adapter {
 PULSE("judgement_pulse","JudgementPulseSkill","PULSE",5000,120,40,8,24),
 RAY("judgement_ray","JudgementRaySkill","RAY",8000,180,48,12,7);
 private final ResourceLocation id;
 private final String type, config;
 private final int mp, damage, ray, seconds, delay;
 ScopedAscensionHalo(String id,String type,String config,int mp,int damage,int ray,int seconds,int delay){
  this.id=ResourceLocation.parse("ascension:"+id);this.type="com.simplygray.tensuraaddon.skill."+type;this.config=config;
  this.mp=mp;this.damage=damage;this.ray=ray;this.seconds=seconds;this.delay=delay;
 }
 private record Config(Field enabled,Field mp,Field damage,Field ray,Field seconds){}
 private static final class Provider{
  static final EnumMap<ScopedAscensionHalo,Config> CFG=read();
  static EnumMap<ScopedAscensionHalo,Config> read(){
   var result=new EnumMap<ScopedAscensionHalo,Config>(ScopedAscensionHalo.class);
   try {
    if (!NightmareDiscovery.hasDigest("ascension","e60daf54c5728a900c65a49bb34723f7b20b4b3efb856a25bae44714cebb35b6"))return result;
    var k=Class.forName("com.simplygray.tensuraaddon.AddonSkillConfig",false,ScopedAscensionHalo.class.getClassLoader());
    var on=k.getField("HALO_SKILLS_ENABLED");
    for(var r:values()){var p=r.config;result.put(r,new Config(on,k.getField(p+"_MP"),k.getField(p+"_DAMAGE"),k.getField(p+"_RANGE"),k.getField(p+"_COOLDOWN")));}
   }catch(ReflectiveOperationException|java.io.IOException|java.security.GeneralSecurityException|RuntimeException|LinkageError bad){result.clear();}
   return result;
  }
 }
 private boolean cfg(){
  if(!Settings.enabled||!Settings.verifiedDefaults||Settings.legacyNativeAdapters||!Settings.scopedAscensionHalo
    ||!OfflinePackProjectileProfile.matches())return false;
  var c=Provider.CFG.get(this);if(c==null)return false;
  try {
   return ((ModConfigSpec.BooleanValue)c.enabled.get(null)).get()
     &&((ModConfigSpec.DoubleValue)c.mp.get(null)).get()==mp&&((ModConfigSpec.DoubleValue)c.damage.get(null)).get()==damage
     &&((ModConfigSpec.DoubleValue)c.ray.get(null)).get()==ray&&((ModConfigSpec.IntValue)c.seconds.get(null)).get()==seconds;
  }catch(ReflectiveOperationException|RuntimeException|LinkageError bad){return false;}
 }
 public static ScopedAscensionHalo adapter(ManasSkillInstance i){
  if(i==null||!(i.getSkill() instanceof Skill sk)||i.getModes()!=1)return null;
  for(var r:values())if(r.id.equals(i.getSkillId())&&r.type.equals(sk.getClass().getName())&&r.cfg())return r;return null;
 }
 private static boolean loaded(ServerLevel w,AABB a){
  return w.getWorldBorder().isWithinBounds(a)&&w.hasChunksAt(BlockPos.containing(a.minX,a.minY,a.minZ),BlockPos.containing(a.maxX,a.maxY,a.maxZ));
 }
 private boolean pair(Mob a,LivingEntity t,ManasSkillInstance i){
  if(adapter(i)!=this||a.getClass()!=Zombie.class||t==null||t.getClass()!=Skeleton.class||!(a.level() instanceof ServerLevel w)
   ||!w.getServer().isSameThread()||t.level()!=w||a.isRemoved()||!a.isAlive()||t.isRemoved()||!t.isAlive()||t.isInvulnerable()
   ||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t||a.getTarget()!=t||((Mob)t).getTarget()!=a
   ||a.isBaby()||t.isBaby()||a.isNoAi()||((Mob)t).isNoAi()||a.isPassenger()||t.isPassenger()||a.isVehicle()||t.isVehicle()
   ||a.isSleeping()||a.isUsingItem()||StockCastOwnership.blocksAci(a)||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)
   ||!NativeOwnership.singleOwnerLane(a,t,null)||!Combat.eligibleBaseDelayedAttack(a,t)||!a.hasLineOfSight(t)
   ||w.getNearestPlayer(a,64)!=null||w.getNearestPlayer(t,64)!=null||a.distanceToSqr(t)>256||!loaded(w,new AABB(a.position(),t.position()).inflate(4))
   ||i.getMastery()<0||i.isToggled()||i.isTemporarySkill()||i.shouldRemove()||i.isSubInstance()||!i.canInteractSkill(a)
   ||((Skill)i.getSkill()).getMagiculeCost(a,i,0)!=mp||((Skill)i.getSkill()).getAuraCost(a,i,0)!=0)return false;
  var bag=SkillAPI.getSkillsFrom(a);return bag!=null&&bag.getSkill(i.getSkillId()).orElse(null)==i;
 }
 private static boolean funds(Mob a,int cost){
  var x=TensuraStorages.getExistenceFrom(a);double max=EnergyHelper.getMaxMagicule(a);
  return x!=null&&Double.isFinite(max)&&max>0&&Double.isFinite(x.getMagicule())&&x.getMagicule()>=cost+Math.max(1,max*.1);
 }
 public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return pair(a,t,i)&&!i.isMastered(a)&&!i.onCoolDown(0)&&i.canActivateSkill(a,0)&&funds(a,mp)
   &&a.level().getGameTime()>=RETRY.getOrDefault(a,0L);}
 public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
 public AciApi.Role role(){return AciApi.Role.DAMAGE;} public double priority(){return 63;}
 public int mode(){return 0;} public boolean pressed(){return true;}
 public double range(Mob a,ManasSkillInstance i){return 16;} public int castTicks(Mob a,ManasSkillInstance i){return 0;}
 static boolean aim(Mob a,LivingEntity t,ManasSkillInstance i){
  var r=adapter(i);if(r==null||!r.eligible(a,t,i))return false;
  a.lookAt(Anchor.EYES,t.getBoundingBox().getCenter());a.setYHeadRot(a.getYRot());return ObjectSelectionHelper.getTargetingEntity(a,r.ray,false)==t;
 }
 private static final ThreadLocal<F> INPUT=new ThreadLocal<>(),IMPACT=new ThreadLocal<>();
 private static final Map<Mob,F> PENDING=new IdentityHashMap<>();
 private static final Map<Mob,Long> RETRY=new WeakHashMap<>();
 private static final class F{
  final ScopedAscensionHalo r;final Mob a;final LivingEntity t;final ManasSkillInstance i;final int key;final ServerLevel w;
  final long started; final Vec3 center;boolean attempted,paid,accepted,fired,revoked;Entity fx;
  F(ScopedAscensionHalo r,Mob a,LivingEntity t,ManasSkillInstance i,int k){
   this.r=r;this.a=a;this.t=t;this.i=i;key=k;w=(ServerLevel)a.level();started=w.getGameTime();
   center=r==RAY?t.position().add(0,t.getBbHeight()*.5,0):t.position();
  }
 }
 public static boolean press(Mob a,LivingEntity t,ManasSkillInstance i,int key,BooleanSupplier original){
  if(INPUT.get()!=null||PENDING.containsKey(a)||!aim(a,t,i))return false;
  var f=new F(adapter(i),a,t,i,key); INPUT.set(f);
  try { f.accepted=original.getAsBoolean()&&f.paid&&f.fx!=null&&i.onCoolDown(0);if(f.accepted&&!f.revoked)PENDING.put(a,f);return f.accepted&&!f.revoked; }
  finally{INPUT.remove();if(f.paid&&!f.accepted)RETRY.put(a,f.started+20L*f.r.seconds);}
 }
 /** Call after ordinary Combat.validateNativeInput, immediately before native instance.onPressed (no second debit). */
 public static boolean pay(Mob a,ManasSkillInstance i,int key,int mode){
  var f=INPUT.get(); var abilities=TensuraStorages.getAbilityFrom(a);
  if(f==null||f.revoked||f.a!=a||key!=f.key||mode!=0||f.i!=i||f.attempted||abilities==null
   ||!abilities.isAbilityInActivePreset(key,i.getSkill(),0)||!aim(a,f.t,i))return false;
  f.attempted=true;f.paid=!EnergyHelper.isOutOfEnergy(a,i,mode);return f.paid;
 }
 public static Runnable bind(ScopedAscensionHalo rule,LivingEntity caster,LivingEntity selected,float damage,Entity body,Entity owner,Entity fxTarget,Vec3 point,String kind,int delay,Runnable raw){
  var f=INPUT.get();if(f==null||f.a!=caster)return raw;
  if(rule!=f.r||owner!=f.a||selected!=f.t||damage!=f.r.damage||!Objects.equals(kind,f.r==PULSE?"HALO_PULSE":"JUDGEMENT_RAY"))return ()->{};
  if(f.revoked||!f.paid||f.fx!=null||raw==null||body.level()!=f.w||body.isRemoved()||f.w.getEntity(body.getUUID())!=body
   ||fxTarget!=(f.r==PULSE?f.t:null)||point==null||point.distanceToSqr(f.center)>0.001||f.r.delay!=delay
   ||!f.r.pair(f.a,f.t,f.i))return ()->{};
  f.fx=body;
  return ()->{
    if(!PENDING.remove(f.a,f))return;
    long age=f.w.getGameTime()-f.started;
    if(!f.accepted||f.revoked||f.fired||IMPACT.get()!=null||age<0||age>delay+2||f.fx!=body||body.tickCount!=delay
     ||body.isRemoved()||f.w.getEntity(body.getUUID())!=body||!f.r.pair(f.a,f.t,f.i)
     ||!loaded(f.w,new AABB(f.center,f.center).inflate(4)))return;
    f.fired=true;IMPACT.set(f);try{raw.run();}finally{IMPACT.remove();}
  };
 }
 public static <T extends Entity> List<T> targets(LivingEntity caster,Supplier<List<T>> stock){
  var f=IMPACT.get();if(f==null||caster!=f.a)return stock.get();if(f.revoked||f.r==PULSE||!f.r.pair(f.a,f.t,f.i))return List.of();
  return stock.get().stream().filter(x->x==f.t).toList();
 }
 public static boolean mayHit(LivingEntity caster,LivingEntity victim){
  var f=IMPACT.get();return f==null||f.a!=caster||!f.revoked&&victim==f.t&&f.r.pair(f.a,f.t,f.i);
 }
 private static boolean changed(F f,LivingChangeTargetEvent e){
  return f!=null&&((e.getEntity()==f.a&&e.getNewAboutToBeSetTarget()!=f.t)||(e.getEntity()==f.t&&e.getNewAboutToBeSetTarget()!=f.a));
 }
 public static void target(LivingChangeTargetEvent e){
  if(e.isCanceled()||!(e.getEntity().level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
  var active=INPUT.get();if(changed(active,e))active.revoked=true;active=IMPACT.get();if(changed(active,e))active.revoked=true;
  PENDING.values().removeIf(f->{if(!changed(f,e))return false;f.revoked=true;return true;});
 }
 private static boolean leaving(F f,Entity e){return f!=null&&(f.a==e||f.t==e||f.fx==e);}
 public static void leave(EntityLeaveLevelEvent e){
  if(!(e.getLevel() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
  Entity gone=e.getEntity();F active=INPUT.get();if(leaving(active,gone))active.revoked=true;
  active=IMPACT.get();if(leaving(active,gone))active.revoked=true;
  PENDING.values().removeIf(f->{if(!leaving(f,gone))return false;f.revoked=true;return true;});
 }
 public static void stopped(ServerStoppedEvent e){
  PENDING.values().removeIf(f->{if(f.w.getServer()!=e.getServer())return false;f.revoked=true;return true;});
  RETRY.keySet().removeIf(m->m.level() instanceof ServerLevel w&&w.getServer()==e.getServer());
 }
}
