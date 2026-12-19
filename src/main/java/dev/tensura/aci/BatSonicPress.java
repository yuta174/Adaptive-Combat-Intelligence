package dev.tensura.aci;
import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.skill.intrinsic.UltrasonicWavesSkill;
import io.github.manasmods.tensura.config.ability.skill.IntrinsicSkillConfig;
import io.github.manasmods.tensura.entity.monster.GiantBatEntity;
import io.github.manasmods.tensura.race.RaceUtils;
import io.github.manasmods.tensura.storage.TensuraStorages;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;

/** Exact historical Giant Bat Sonic Boom; preserves native beam geometry, debit and cooldown. */
public final class BatSonicPress implements AciApi.Adapter {
 static final BatSonicPress INPUT=new BatSonicPress();
 static final ResourceLocation ID=ResourceLocation.parse("tensura:ultrasonic_waves");
 private static final int MP=30, NATIVE_RANGE=8, COOLDOWN=3, DAMAGE=8;
 private static final double NEAR=4.5,FAR=6.5;
 private static final ThreadLocal<Frame> SCOPED=new ThreadLocal<>();
 private static final class Frame{
  final Mob a,t;final ManasSkillInstance i;final int key;
  boolean storing,entered,bill,paid,attacked;
  Frame(Mob a,Mob t,ManasSkillInstance i,int key){this.a=a;this.t=t;this.i=i;this.key=key;}
 }
 private BatSonicPress(){}
 private static boolean enabled(){return Settings.batSonic&&Settings.enabled&&Settings.verifiedDefaults&&!Settings.legacyNativeAdapters;}
 static boolean shape(ManasSkillInstance i){return enabled()&&i!=null&&ID.equals(i.getSkillId())&&i.getSkill().getClass()==UltrasonicWavesSkill.class&&i.getModes()==2;}
 private static boolean idle(Mob m,ServerLevel l){
  return m.level()==l&&l.getEntity(m.getUUID())==m&&m.isAlive()&&!m.isRemoved()&&!m.isNoAi()&&!m.isBaby()
   &&!m.isSleeping()&&!m.isPassenger()&&!m.isVehicle()&&!m.isUsingItem()&&!m.isInWaterOrBubble()&&!Combat.operatorDisabled(m)
   &&!Settings.blocked.contains(BuiltInRegistries.ENTITY_TYPE.getKey(m.getType()).toString())
   &&NativeOwnership.confirmedUnowned(m)&&!StockCastOwnership.blocksAci(m)&&!SerpentLance.summoned(m);
 }
 private static boolean base(Mob a,Mob t,ManasSkillInstance i,boolean beforePayment){
  if(!shape(i)||a==null||t==null||a.getClass()!=GiantBatEntity.class||t.getClass()!=Zombie.class
   ||!(a.level() instanceof ServerLevel l)||!l.getServer().isSameThread()||!OfflinePackProjectileProfile.matches()||!VerifiedLanes.pinnedCore()
   ||!idle(a,l)||!idle(t,l)||a.isShiftKeyDown()||t.isInvulnerable()||RaceUtils.isSpiritual(t)||!VerifiedLanes.fieldOpponent(a,t)
   ||Combat.currentHostile(a)!=t||a.isWithinMeleeAttackRange(t)||a.distanceToSqr(t)<NEAR*NEAR||a.distanceToSqr(t)>FAR*FAR
   ||!a.hasLineOfSight(t)||l.players().stream().anyMatch(p->p.distanceToSqr(a)<256||p.distanceToSqr(t)<256)
   ||i.isTemporarySkill()||i.shouldRemove()||i.isToggled()||i.getMastery()<0||!Double.isFinite(i.getMastery())||i.isMastered(a)
   ||!i.canInteractSkill(a)||beforePayment&&(i.onCoolDown(0)||!i.canActivateSkill(a,0)))return false;
  var storage=SkillAPI.getSkillsFrom(a);
  var cfg=ConfigRegistry.getConfig(IntrinsicSkillConfig.class).UltrasonicWaves;
  var nativeSkill=(UltrasonicWavesSkill)i.getSkill();
  if(storage==null||storage.getSkill(ID).orElse(null)!=i||cfg.sonicRange!=NATIVE_RANGE||cfg.sonicDamage!=DAMAGE
   ||cfg.sonicCooldown!=COOLDOWN||nativeSkill.getMagiculeCost(a,i,0)!=MP||nativeSkill.getAuraCost(a,i,0)!=0)return false;
  var x=TensuraStorages.getExistenceFrom(a);
  return x!=null&&(!beforePayment||Double.isFinite(x.getMagicule())&&x.getMagicule()>=MP)&&clear(l,a,t);
 }
 private static boolean clear(ServerLevel l,Mob a,Mob t){
  Vec3 o=a.getEyePosition(),e=t.getEyePosition();AABB v=new AABB(o,e).inflate(.3);
  if(!l.hasChunksAt(BlockPos.containing(v.minX,v.minY,v.minZ),BlockPos.containing(v.maxX,v.maxY,v.maxZ))
   ||l.clip(new ClipContext(o,e,ClipContext.Block.COLLIDER,ClipContext.Fluid.ANY,a)).getType()!=HitResult.Type.MISS)return false;
  for(var b:l.getEntitiesOfClass(LivingEntity.class,v,b->b!=a&&b!=t&&b.isAlive()&&!b.isSpectator())){
   var box=b.getBoundingBox().inflate(.2);
   if(box.contains(o)||box.clip(o,e).isPresent())return false;
  }
  return true;
 }
 static boolean candidate(Mob a,ManasSkillInstance i){return a!=null&&a.getTarget() instanceof Mob t&&base(a,t,i,true);}
 private static boolean aimed(Mob a,Mob t){
  Vec3 o=a.getEyePosition(),ee=t.getEyePosition(),dir=a.getLookAngle();
  if(dir.dot(ee.subtract(o).normalize())<.995)return false;
  Vec3 delta=a.position().add(dir.scale(NATIVE_RANGE)).subtract(o),normal=delta.normalize();
  for(int j=1;j<(int)Math.floor(delta.length());j++){
   Vec3 p=o.add(normal.scale(j));
   if(new AABB(new BlockPos((int)p.x,(int)p.y,(int)p.z)).inflate(2).intersects(t.getBoundingBox()))return true;
  }
  return false;
 }
 @Override public AciApi.Role role(){return AciApi.Role.DAMAGE;}
 @Override public boolean pressed(){return true;}
 @Override public int mode(){return 0;}
 @Override public double priority(){return 72;}
 @Override public int castTicks(Mob a,ManasSkillInstance i){return 0;}
 @Override public double range(Mob a,ManasSkillInstance i){return FAR;}
 @Override public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget() instanceof Mob t&&aimed(a,t)?t:null;}
 @Override public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return t instanceof Mob m&&base(a,m,i,true);}
 static boolean press(Mob a,LivingEntity t,ManasSkillInstance i,int key,BooleanSupplier n){
  if(SCOPED.get()!=null||!(t instanceof Mob foe)||!base(a,foe,i,true)||!aimed(a,foe)||!Combat.authorizesDirectPress(a,t,i,0))return false;
  var b=new Frame(a,foe,i,key);SCOPED.set(b);
  try{n.getAsBoolean();return b.paid&&b.attacked;}finally{SCOPED.remove();}
 }
 public static boolean scoped(LivingEntity a){var b=SCOPED.get();return b!=null&&b.a==a;}
 public static boolean store(LivingEntity a,ManasSkillInstance i,int key,int mode,BooleanSupplier n){
  if(!scoped(a))return n.getAsBoolean();var b=SCOPED.get();
  if(b.storing||b.i!=i||b.key!=key||mode!=0)return false;
  b.storing=true;try{return n.getAsBoolean();}finally{b.storing=false;}
 }
 public static boolean enter(LivingEntity a,ManasSkillInstance i,int key,int mode){
  if(!scoped(a))return true;var b=SCOPED.get();
  if(!b.storing||b.entered||b.i!=i||b.key!=key||mode!=0||!base(b.a,b.t,i,true)||!aimed(b.a,b.t)||!Combat.authorizesDirectPress(b.a,b.t,i,0))return false;
  b.entered=true;return true;
 }
 public static boolean debit(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier n){
  if(!scoped(a))return n.getAsBoolean();var b=SCOPED.get();
  if(!b.entered||b.bill||b.i!=i||mode!=0||!base(b.a,b.t,i,true)||!aimed(b.a,b.t))return true;
  b.bill=true;var x=TensuraStorages.getExistenceFrom(a);
  double mp=x.getMagicule(),aura=x.getAura();
  if(n.getAsBoolean())return true;
  b.paid=Math.abs(mp-x.getMagicule()-MP)<.0001&&x.getAura()==aura;return !b.paid;
 }
 private static boolean remains(Frame b,Level l){
  return b.entered&&b.paid&&b.a.level()==l&&b.i.getCoolDown(0)==COOLDOWN&&base(b.a,b.t,b.i,false)&&aimed(b.a,b.t);
 }
 public static <T extends LivingEntity> List<T> recipients(LivingEntity a,Level l,Class<T> c,AABB area,Predicate<? super T> filter,Supplier<List<T>> nativeScan){
  if(!scoped(a))return nativeScan.get();var b=SCOPED.get();
  if(b.attacked||!c.isInstance(b.t)||!remains(b,l)||!area.intersects(b.t.getBoundingBox()))return List.of();
  T only=c.cast(b.t);return filter.test(only)?List.of(only):List.of();
 }
 public static boolean damage(LivingEntity a,LivingEntity target,DamageSource source,float amount,BooleanSupplier nativeHurt){
  if(!scoped(a))return nativeHurt.getAsBoolean();var b=SCOPED.get();
  if(b.attacked||b.t!=target||amount!=DAMAGE||source.getEntity()!=a||source.getDirectEntity()!=a||!source.is(DamageTypes.SONIC_BOOM)||!remains(b,a.level()))return false;
  b.attacked=true;return nativeHurt.getAsBoolean();
 }
}
