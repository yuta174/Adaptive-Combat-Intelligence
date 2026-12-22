package dev.tensura.aci;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.magic.Element;
import io.github.manasmods.tensura.ability.magic.spiritual.earth.EarthStormMagic;
import io.github.manasmods.tensura.data.TensuraEntityTags;
import io.github.manasmods.tensura.entity.magic.barrier.EarthStormEntity;
import io.github.manasmods.tensura.entity.monster.WarGnomeEntity;
import io.github.manasmods.tensura.entity.projectile.magic.StoneShotProjectile;
import io.github.manasmods.tensura.entity.template.subclass.IElementalSpirit;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import java.lang.ref.WeakReference;
import java.util.*;
import java.util.function.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;

/** Opt-in native maintained Earth Storm, its exact field, and its native falling stones. */
public final class GnomeStorm implements AciApi.Adapter {
 static final GnomeStorm INPUT=new GnomeStorm();
 static final ResourceLocation ID=ResourceLocation.parse("tensura:earth_storm");
 static final int CHARGE=120,ACTIVE=300,END=CHARGE+ACTIVE;
 private static final String FIELD="tensura_aci_war_gnome_storm_204",SHOT="tensura_aci_war_gnome_stone_204";
 private static final Map<Mob,Long> NEXT=new WeakHashMap<>();
 private static final Map<EarthStormEntity,Channel> FIELDS=new WeakHashMap<>();
 private static final Map<StoneShotProjectile,Stone> STONES=new WeakHashMap<>();
 private static final ThreadLocal<Pulse> PULSE=new ThreadLocal<>();
 static final class Channel {
  final WeakReference<Mob> a,t;final WeakReference<ManasSkillInstance> i;
  final long born;long tick;boolean done,spawned;int barrierId;
  WeakReference<EarthStormEntity> field=new WeakReference<>(null);
  Channel(Mob a,Mob t,ManasSkillInstance i){this.a=new WeakReference<>(a);this.t=new WeakReference<>(t);this.i=new WeakReference<>(i);born=a.level().getGameTime();tick=born;}
  void end(boolean remove){
   if(done)return;done=true;
   var a=this.a.get();var s=i.get();var f=field.get();
   if(a!=null&&spawned)NEXT.put(a,a.level().getGameTime()+140);
   var tag=s==null?null:s.getTag();
   if(tag!=null&&barrierId!=0&&tag.getInt("BarrierID")==barrierId){tag.remove("BarrierID");s.markDirty();}
   if(remove&&f!=null&&!f.isRemoved())f.discard();
  }
 }
 private record Stone(Channel scope,long born){}
 private static final class Pulse{
  final Channel c;final int ticks;boolean nested,initial,offered,mainTried,helperTried,mainPaid,helperPaid;
  Pulse(Channel c,int ticks){this.c=c;this.ticks=ticks;}
 }
 private GnomeStorm(){}
 static boolean shape(ManasSkillInstance i){return Settings.gnomeStorm&&Settings.enabled&&Settings.verifiedDefaults&&!Settings.legacyNativeAdapters
  &&i!=null&&ID.equals(i.getSkillId())&&i.getSkill().getClass()==EarthStormMagic.class&&i.getModes()==1;}
 private static boolean tameSafe(Mob m,ServerLevel l){
  return l.getEntity(m.getUUID())==m&&m.isAlive()&&!m.isNoAi()&&!m.isRemoved()&&!m.isBaby()&&!m.isSleeping()
   &&!m.isPassenger()&&!m.isVehicle()&&!m.isUsingItem()&&!m.isInWaterOrBubble()&&!Combat.operatorDisabled(m)
   &&!Settings.blocked.contains(BuiltInRegistries.ENTITY_TYPE.getKey(m.getType()).toString())
   &&NativeOwnership.confirmedUnowned(m)&&!StockCastOwnership.blocksAci(m)&&!SerpentLance.summoned(m);
 }
 private static boolean tune(Mob a,ManasSkillInstance i){
  var cfg=EarthStormMagic.CONFIG;var n=(EarthStormMagic)i.getSkill();
  return cfg.castTime==CHARGE&&cfg.stormDuration==ACTIVE&&cfg.radius==5&&cfg.stormDamage==20&&cfg.levitationChance==.3F
   &&cfg.levitationLevel==1&&cfg.levitationDuration==40&&n.getCastingTime(i,a)==CHARGE
   &&n.getMagiculeCost(a,i,0)==5000&&n.getAuraCost(a,i,0)==0;
 }
 private static boolean safeSpace(ServerLevel l,Mob caster,Mob foe){
  if(!caster.hasLineOfSight(foe)||Math.abs(foe.getY()-caster.getY())>4)return false;
  var box=foe.getBoundingBox().expandTowards(0,8,0).inflate(.12,0,.12);
  var lo=BlockPos.containing(box.minX,box.minY-1,box.minZ);var hi=BlockPos.containing(box.maxX,box.maxY,box.maxZ);
  if(!l.hasChunksAt(lo,hi)||!l.getWorldBorder().isWithinBounds(box)||l.getBlockCollisions(foe,box).iterator().hasNext()
   ||l.clip(new ClipContext(foe.getEyePosition(),foe.getEyePosition().add(0,5,0),ClipContext.Block.COLLIDER,ClipContext.Fluid.ANY,foe)).getType()!=HitResult.Type.MISS)return false;
  if(!l.getEntitiesOfClass(LivingEntity.class,box,e->e!=caster&&e!=foe&&e.isAlive()&&!e.isSpectator()).isEmpty())return false;
  var floor=foe.blockPosition();boolean grounded=false;
  for(int j=1;j<=5;j++){
   var f=floor.below(j);var b=l.getBlockState(f);
   if(b.isAir())continue;
   grounded=b.isFaceSturdy(l,f,Direction.UP)&&b.getFluidState().isEmpty()&&!b.is(net.minecraft.world.level.block.Blocks.MAGMA_BLOCK)
     &&!b.is(net.minecraft.world.level.block.Blocks.CAMPFIRE);
   break;
  }
  return grounded;
 }
 private static boolean base(Mob a,Mob t,ManasSkillInstance i){
  if(!shape(i)||a==null||t==null||a.getClass()!=WarGnomeEntity.class||t.getClass()!=Zombie.class||!(a.level() instanceof ServerLevel l)
   ||!l.getServer().isSameThread()||!VerifiedLanes.pinnedCore()||!OfflinePackProjectileProfile.matches()||t.level()!=l
   ||!tameSafe(a,l)||!tameSafe(t,l)||a.isShiftKeyDown()||t.isInvulnerable()||!t.isPickable()
   ||t.getType().is(TensuraEntityTags.NO_FORCED_MOVE)||!VerifiedLanes.fieldOpponent(a,t)||Combat.currentHostile(a)!=t
   ||a.distanceToSqr(t)<4||a.distanceToSqr(t)>22.5625||l.players().stream().anyMatch(p->p.distanceToSqr(a)<256||p.distanceToSqr(t)<256)
   ||i.isTemporarySkill()||i.shouldRemove()||i.isToggled()||i.getMastery()<0||!Double.isFinite(i.getMastery())
   ||i.isMastered(a)||i.onCoolDown(0)||!i.canInteractSkill(a)||!i.canActivateSkill(a,0)||!tune(a,i))return false;
  var book=SkillAPI.getSkillsFrom(a);var spr=(IElementalSpirit)a;var storage=TensuraStorages.getSpiritFrom(a);
  var grade=storage==null?null:storage.getSpiritLevel(Element.EARTH);var min=((EarthStormMagic)i.getSkill()).getLevel();
  return book!=null&&book.getSkill(ID).orElse(null)==i&&spr.getElemental()==Element.EARTH
   &&spr.getSpiritLevel().compareTo(min)>=0&&(grade==null||grade.compareTo(min)>=0)&&safeSpace(l,a,t);
 }
 private static int id(ManasSkillInstance s){var tag=s.getTag();return tag==null?0:tag.getInt("BarrierID");}
 private static boolean reserve(Mob a,double threshold){
  var x=TensuraStorages.getExistenceFrom(a);return x!=null&&Double.isFinite(x.getMagicule())&&x.getMagicule()>=threshold;
 }
 static boolean starting(Mob a,ManasSkillInstance i){return a!=null&&a.getTarget() instanceof Mob t&&base(a,t,i)&&a.onGround()&&t.onGround()
  &&id(i)==0&&a.level().getGameTime()>=NEXT.getOrDefault(a,-1L)&&reserve(a,27000+Math.max(1,a.getAttributeValue(TensuraAttributes.MAX_MAGICULE)*.1));}
 static Channel open(Mob a,LivingEntity t,ManasSkillInstance i){return t instanceof Mob foe&&starting(a,i)?new Channel(a,foe,i):null;}
 @Override public AciApi.Role role(){return AciApi.Role.CONTROL;}
 @Override public int mode(){return 0;}
 @Override public int castTicks(Mob a,ManasSkillInstance i){return CHARGE;}
 @Override public double priority(){return 97;}
 @Override public double range(Mob a,ManasSkillInstance i){return 4.75;}
 @Override public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
 @Override public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return t==a.getTarget()&&starting(a,i);}
 private static boolean active(Channel c){
  var a=c.a.get();return a!=null&&base(a,c.t.get(),c.i.get())&&!c.done&&a.level().getGameTime()-c.tick<=2&&a.level().getGameTime()-c.born<=END+4;
 }
 static boolean hold(Channel c,Mob a,LivingEntity t,ManasSkillInstance i,int ticks,BooleanSupplier n){
  if(c==null||c.a.get()!=a||c.t.get()!=t||c.i.get()!=i||PULSE.get()!=null||!active(c)||ticks>END||ticks<0){
   debug("authorization expired before native tick",a,t,ticks);return false;
  }
  var f=c.field.get();boolean clean=ticks<CHARGE||f==null&&!c.spawned&&id(i)==0
   ||f!=null&&!f.isRemoved()&&f.getId()==id(i)&&marked(f)&&FIELDS.get(f)==c;
  if(!clean||ticks==CHARGE&&!reserve(a,5850)||ticks>CHARGE&&ticks%20==0&&!reserve(a,1340)){
   debug("barrier identity or reserve changed",a,t,ticks);return false;
  }
  c.tick=a.level().getGameTime();var q=new Pulse(c,ticks);PULSE.set(q);
  try{
   boolean keep=n.getAsBoolean(),inScope=active(c);
   if((!keep||!inScope||ticks>=CHARGE&&!c.spawned)&&ticks!=END)
    debug("native channel stopped: native="+keep+", active="+inScope+", field="+c.spawned,a,t,ticks);
   return keep&&(ticks<CHARGE||c.spawned)&&inScope;
  }finally{PULSE.remove();}
 }
 private static void debug(String why,Mob a,LivingEntity t,int tick){
  if(Settings.debug)System.getLogger("ACI/EarthStorm").log(System.Logger.Level.INFO,
    why+" at held tick "+tick+" for "+a.getUUID()+" foe="+(t==null?"none":t.getUUID()));
 }
 public static boolean scoped(LivingEntity a){var p=PULSE.get();return p!=null&&p.c.a.get()==a;}
 public static boolean fractionalCharge(LivingEntity a,ManasSkillInstance i,int mode,float scale,BooleanSupplier n){
  if(!scoped(a))return n.getAsBoolean();var p=PULSE.get();
  if(p.nested||p.mainTried||p.c.i.get()!=i||mode!=0||scale!=1F/6||p.ticks<CHARGE||p.ticks%20!=0||!active(p.c))return true;
  p.mainTried=true;p.mainPaid=!n.getAsBoolean();return !p.mainPaid;
 }
 public static void barrier(LivingEntity a,ManasSkillInstance i,int m,int ticks,Vec3 at,Runnable n){
  if(!scoped(a)){n.run();return;}var p=PULSE.get();var c=p.c;
  if(p.nested||p.ticks!=ticks||ticks<CHARGE||c.i.get()!=i||m!=0||!at.equals(a.position().add(0,a.getBbHeight()/2F-5,0))
   ||!active(c)||ticks%20==0&&!p.mainPaid||id(i)!=(c.spawned?c.barrierId:0))return;
  p.nested=true;p.initial=!c.spawned;
  try{n.run();}finally{p.nested=false;}
 }
 public static boolean upkeep(LivingEntity a,double ap,double mp,BooleanSupplier n){
  if(!scoped(a))return n.getAsBoolean();var p=PULSE.get();
  if(!p.nested||p.helperTried||ap!=0||mp!=(p.initial?5000D:500D)||!active(p.c)||!p.initial&&p.ticks%20!=0)return true;
  p.helperTried=true;p.helperPaid=!n.getAsBoolean();return !p.helperPaid;
 }
 public static boolean spawn(Level l,Entity e,BooleanSupplier n){
  var p=PULSE.get();if(p==null)return n.getAsBoolean();var c=p.c;var a=c.a.get();
  if(!(e instanceof EarthStormEntity f)||e.getClass()!=EarthStormEntity.class||!p.nested||!p.initial||p.offered||!p.helperPaid||c.spawned
   ||a==null||l!=a.level()||f.getOwner()!=a||f.getMode()!=0||f.getSize()!=5||f.getDamage()!=0||f.getLife()!=30||f.getTickEachHit()!=20
   ||f.getApCost()!=0||f.getMpCost()!=5000||!f.isFollowOwner()||!active(c)||f.getSkill()==null||!ID.equals(f.getSkill().getSkillId()))return false;
  p.offered=true;f.getPersistentData().putBoolean(FIELD,true);FIELDS.put(f,c);c.field=new WeakReference<>(f);c.barrierId=f.getId();
  if(n.getAsBoolean()&&!f.isRemoved()&&active(c)){c.spawned=true;return true;}
  FIELDS.remove(f);f.discard();return false;
 }
 public static boolean marked(Entity e){return e.level() instanceof ServerLevel&&((e instanceof EarthStormEntity&&e.getPersistentData().getBoolean(FIELD))||(e instanceof StoneShotProjectile&&e.getPersistentData().getBoolean(SHOT)));}
 public static boolean fieldTick(EarthStormEntity f){if(!marked(f))return true;var c=FIELDS.get(f);return c!=null&&c.field.get()==f&&c.spawned&&active(c)&&f.getOwner()==c.a.get();}
 public static boolean recipient(EarthStormEntity f,Entity x){return !marked(f)||fieldTick(f)&&FIELDS.get(f).t.get()==x&&f.getBoundingBox().intersects(x.getBoundingBox());}
 public static List<LivingEntity> fieldRecipients(EarthStormEntity f){
  var c=FIELDS.get(f);var x=c==null?null:c.t.get();return x!=null&&recipient(f,x)?List.of(x):List.of();
 }
 public static boolean stone(EarthStormEntity f,Level l,Entity e,LivingEntity foe,BooleanSupplier n){
  if(!marked(f))return n.getAsBoolean();
  if(!(e instanceof StoneShotProjectile s)||e.getClass()!=StoneShotProjectile.class||l!=f.level()||!recipient(f,foe))return false;
  var c=FIELDS.get(f);if(s.getOwner()!=c.a.get()||s.getDamage()!=20||s.getApCost()!=0||s.getMpCost()!=5000||s.getMode()!=0
   ||s.getHitRadius()!=0||s.getExplosionRadius()!=0||s.getKnockForce()!=0||s.getMobEffect()!=null
   ||s.getSkill()==null||!ID.equals(s.getSkill().getSkillId())||!s.position().equals(new Vec3(foe.getX(),foe.getEyeY()+4,foe.getZ())))return false;
  s.getPersistentData().putBoolean(SHOT,true);STONES.put(s,new Stone(c,l.getGameTime()));
  if(n.getAsBoolean()&&!s.isRemoved()&&recipient(f,foe))return true;
  STONES.remove(s);s.discard();return false;
 }
 private static Stone permittedStone(Entity s){
  if(!(s instanceof StoneShotProjectile shot))return null;var b=STONES.get(shot);if(b==null||!active(b.scope)||shot.getOwner()!=b.scope.a.get()
   ||shot.level().getGameTime()-b.born>32||shot.getDamage()!=20||shot.getExplosionRadius()!=0||shot.getHitRadius()!=0||shot.getMobEffect()!=null)return null;
  var t=b.scope.t.get();
  return t!=null&&shot.distanceToSqr(t)<64&&shot.level().clip(new ClipContext(shot.position(),t.getEyePosition(),ClipContext.Block.COLLIDER,ClipContext.Fluid.ANY,shot)).getType()==HitResult.Type.MISS?b:null;
 }
 public static boolean shotTick(Entity e){return !marked(e)||permittedStone(e)!=null;}
 public static boolean shotContact(Entity e,Entity x){if(!marked(e))return true;var b=permittedStone(e);return b!=null&&b.scope.t.get()==x;}
 static void join(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent e){
  if(!marked(e.getEntity()))return;var b=e.getEntity();
  if(e.loadedFromDisk()||!FIELDS.containsKey(b)&&!STONES.containsKey(b))e.setCanceled(true);
 }
}
