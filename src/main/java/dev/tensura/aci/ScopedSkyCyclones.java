package dev.tensura.aci;

import com.github.hvnbael.trnightmare.ability.magic.DragonTornadoMagic;
import com.github.hvnbael.trnightmare.ability.magic.slayer.*;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmareSlayerArtsMagicConfig.TornadoArt;
import dev.tensura.aci.mixin.ScopedSkyCycloneAccess;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.ability.TensuraSkill;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import io.github.manasmods.tensura.storage.TensuraStorages;
import java.util.*;
import java.util.function.*;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;

/** The two genuine cast families share exactly one native Twister lifecycle and recipient fence. */
public enum ScopedSkyCyclones implements AciApi.Adapter {
    INPUT;
    public static final String DRAGON="com.github.hvnbael.trnightmare.ability.magic.DragonTornadoMagic";
    private static final String GOD_ID="sky_god_cyclone", DRAGON_ID="sky_dragon_cyclone";
    private static final int HOLD=12, LIFE=140, PULSE=10, CD=20;
    private static final double MP=22000D, RADIUS=3D, SPEED=.22D, PUSH=.12D, REACH=18D;
    private static final float RAW=45F;
    private static final class Pin{
        static final boolean OK=OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11)
            &&VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair();
    }
    public interface DragonHook {}
    public interface Twister {
        LivingEntity aci$caster();ServerLevel aci$world();TornadoArt aci$art();Vec3 aci$pos();Vec3 aci$dir();long aci$born();
        SlayerTornadoes.Hitter aci$hitter();Lease aci$lease();void aci$lease(Lease s);
    }
    private static final class Cast{
        final Mob a,t;final ServerLevel w;final ManasSkillInstance i;final int key;final boolean god;
        boolean dispatch,entered,attempted,paid,factory;
        SlayerArts.Striker arcane;SlayerTornadoes.Hitter hitter;Twister record;
        Cast(Mob a,Mob t,ManasSkillInstance i,int key){this.a=a;this.t=t;this.i=i;this.key=key;w=(ServerLevel)a.level();god=god(i);}
    }
    public static final class Lease{
        final Cast c;final long until;boolean revoked;long hit=Long.MIN_VALUE,motion=Long.MIN_VALUE;
        Lease(Cast c){this.c=c;until=c.w.getGameTime()+LIFE+42;}
    }
    private record Warm(Mob actor,Mob foe,ManasSkillInstance skill,int key){}
    private static final ThreadLocal<Warm> VISUAL=new ThreadLocal<>();
    private static final ThreadLocal<Cast> RELEASE=new ThreadLocal<>();
    private static final ThreadLocal<Twister> TICK=new ThreadLocal<>();
    private static final ThreadLocal<Lease> HIT=new ThreadLocal<>(),STATUS=new ThreadLocal<>();
    private static final Set<Lease> LIVE=Collections.newSetFromMap(new IdentityHashMap<>());
    private static final class Declined extends RuntimeException{Declined(){super(null,null,false,false);}}
    private static boolean enabled(){return Settings.enabled&&Settings.verifiedDefaults&&Settings.nightmaresMagic
        &&!Settings.legacyNativeAdapters&&Settings.scopedSkyCyclones;}
    private static boolean has(ManasSkillInstance i,String id){return i!=null&&i.getSkillId()!=null&&i.getModes()==1
        &&"trnightmare".equals(i.getSkillId().getNamespace())&&id.equals(i.getSkillId().getPath());}
    static boolean god(ManasSkillInstance i){return enabled()&&has(i,GOD_ID)&&i.getSkill() instanceof ArcaneSlayerSpellMagic m
        &&m.getClass()==ArcaneSlayerSpellMagic.class&&m.spell()==ArcaneSpell.SKY_GOD_CYCLONE&&i.getSkillId().equals(m.spell().location())&&Pin.OK;}
    static boolean dragon(ManasSkillInstance i){return enabled()&&has(i,DRAGON_ID)&&i.getSkill() instanceof DragonHook&&i.getSkill().getClass()==DragonTornadoMagic.class&&Pin.OK;}
    static ScopedSkyCyclones adapter(ManasSkillInstance i){return god(i)||dragon(i)?INPUT:null;}
    static long bit(ManasSkillInstance i){return god(i)?SlayerForms.chargeBit(ArcaneSpell.SKY_GOD_CYCLONE):Long.MIN_VALUE;}
    static int windup(){return HOLD;}
    static double fee(){return MP;}
    private static TornadoArt nativeArt(boolean god){var c=SlayerArts.cfg();return god?c.SkyGodCyclone:c.SkyDragonCyclone;}
    private static boolean art(TornadoArt t){return t!=null&&t.getClass()==TornadoArt.class&&t.castTicks==HOLD&&t.magiculeCost==MP
        &&t.cooldown==CD&&t.durationTicks==LIFE&&t.speed==SPEED&&t.radius==RADIUS&&t.pulseTicks==PULSE&&t.damage==RAW
        &&t.pull==PUSH&&t.lift==PUSH&&t.effectSeconds==2F;}
    private static boolean config(Mob a,ManasSkillInstance i){
        if(adapter(i)==null||!(i.getSkill() instanceof TensuraSkill s)||!art(nativeArt(god(i)))
            ||s.getMagiculeCost(a,i,0)!=MP||s.getAuraCost(a,i,0)!=0D)return false;
        if(god(i)){
            var m=(ArcaneSlayerSpellMagic)s;
            return m.getCastingTime(i,a)==HOLD&&SlayerForms.art(m.spell())==nativeArt(true)
                &&SchoolSlayerArts.canStart(a,m.spell())&&SchoolSlayerArts.cooldown(m.spell())==CD;
        }
        var m=(DragonTornadoMagic)s;
        return m.getCastingTime(i,a)==HOLD&&m.getDefaultCastTime()==HOLD;
    }
    private static boolean loaded(ServerLevel w,AABB b){return w.getWorldBorder().isWithinBounds(b)
        &&w.hasChunksAt(BlockPos.containing(b.minX,b.minY,b.minZ),BlockPos.containing(b.maxX,b.maxY,b.maxZ));}
    private static boolean actor(Mob a,LivingEntity t,ManasSkillInstance i){
        if(a.getClass()!=GoblinEntity.class||!(t instanceof Mob m)||t.getClass()!=Zombie.class||!(a.level() instanceof ServerLevel w)
            ||!w.getServer().isSameThread()||t.level()!=w||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t||a.getTarget()!=t||m.getTarget()!=a
            ||!a.isAlive()||!t.isAlive()||a.isBaby()||t.isBaby()||m.isNoAi()||t.isInvulnerable()||!t.isPickable()
            ||a.isPassenger()||a.isVehicle()||m.isPassenger()||m.isVehicle()||t.isInWaterOrBubble()||t.isInLava()
            ||!Combat.eligibleBaseDelayedAttack(a,t)||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(m)
            ||!NativeOwnership.singleOwnerLane(a,t,null)||StockCastOwnership.blocksAci(a)||StockCastOwnership.blocksAci(m)
            ||NativeOrigins.changing(a)||NativeOrigins.changing(m)||SerpentLance.summoned(a)||SerpentLance.summoned(m)
            ||w.getNearestPlayer(a,56)!=null||w.getNearestPlayer(t,56)!=null||i.isSubInstance()||i.isTemporarySkill()
            ||i.shouldRemove()||i.getMastery()<0||i.isToggled()||!config(a,i))return false;
        var b=SkillAPI.getSkillsFrom(a);return b!=null&&b.getSkill(i.getSkillId()).orElse(null)==i;
    }
    private static boolean budget(Mob a,ManasSkillInstance i){
        if(i.isMastered(a)||!i.canInteractSkill(a)||!i.canActivateSkill(a,0)||i.onCoolDown(0)
            ||!a.getAttributes().hasAttribute(TensuraAttributes.MAX_MAGICULE))return false;
        var ep=TensuraStorages.getExistenceFrom(a);double max=a.getAttributeValue(TensuraAttributes.MAX_MAGICULE);
        return ep!=null&&Double.isFinite(ep.getMagicule())&&Double.isFinite(ep.getAura())&&Double.isFinite(max)&&max>0
            &&ep.getMagicule()>=MP+Math.max(1,max*.10);
    }
    private static boolean space(Mob a,LivingEntity t){
        if(!(a.level() instanceof ServerLevel w)||!DragonDashes.floorPose(a)||!a.hasLineOfSight(t)||a.distanceToSqr(t)<16
            ||a.distanceToSqr(t)>REACH*REACH||Math.abs(a.getY()-t.getY())>1D)return false;
        var b=new AABB(a.position(),t.position()).inflate(5D,5D,5D);
        return loaded(w,b)&&w.getNearestPlayer(a,56)==null;
    }
    private static boolean vacant(Mob a){return LIVE.size()<32&&ScopedSkyCycloneAccess.aci$twisters().stream()
        .noneMatch(x->!(x instanceof Twister b)||b.aci$caster()==a);}
    static boolean chargeAuthority(Mob a,LivingEntity t,ManasSkillInstance i){return actor(a,t,i)&&space(a,t)&&budget(a,i)&&vacant(a);}
    static boolean candidate(Mob a,ManasSkillInstance i){
        return chargeAuthority(a,a.getTarget(),i)
            &&(god(i)?ScopedGoldDevilCharge.ready(a,i):i.getOrCreateTag().getInt("MagicCircleID")==0);
    }
    private static Vec3 horizontal(Vec3 v){return new Vec3(v.x,0,v.z).normalize();}
    private static boolean direction(Cast c){
        var dir=horizontal(c.a.getLookAngle());var off=c.t.position().subtract(c.a.position());
        return dir.lengthSqr()>.99&&dir.dot(horizontal(off))>=.995&&off.dot(dir)>=3.8;
    }
    static boolean aim(Mob a,LivingEntity t,ManasSkillInstance i){
        if(t!=a.getTarget()||!candidate(a,i))return false;
        a.lookAt(Anchor.EYES,t.getBoundingBox().getCenter());a.setYHeadRot(a.getYRot());
        return direction(new Cast(a,(Mob)t,i,-1));
    }
    public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    public int mode(){return 0;}
    public int castTicks(Mob a,ManasSkillInstance i){return HOLD;}
    public double range(Mob a,ManasSkillInstance i){return REACH;}
    public double priority(){return 65;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return t==a.getTarget()&&candidate(a,i);}
    private static boolean pinnedSlot(Mob a,ManasSkillInstance i,int key){
        var slots=TensuraStorages.getAbilityFrom(a);return slots!=null&&slots.isAbilityInActivePreset(key,i.getSkill(),0);
    }
    static boolean holdDragon(Mob a,LivingEntity original,ManasSkillInstance i,int key,int tick,BooleanSupplier stock){
        if(VISUAL.get()!=null||!dragon(i)||!(original instanceof Mob t)||tick<0||tick>=HOLD||!candidate(a,i)||!pinnedSlot(a,i,key))return false;
        var w=new Warm(a,t,i,key);VISUAL.set(w);
        try{return stock.getAsBoolean()&&candidate(a,i)&&pinnedSlot(a,i,key);}
        finally{VISUAL.remove();}
    }
    public static void dragonVisual(LivingEntity a,ManasSkillInstance i,int mode,Runnable stock){
        var w=VISUAL.get();
        if(w==null||w.actor!=a){stock.run();return;}
        // This provider does not consume its cosmetic chant circle on release. Leave foreign circles untouched.
        if(i!=w.skill||mode!=0||!pinnedSlot(w.actor,w.skill,w.key)||!chargeAuthority(w.actor,w.foe,w.skill))return;
    }
    static boolean release(Mob a,LivingEntity t,ManasSkillInstance i,int key,Runnable stock){
        if(RELEASE.get()!=null||!aim(a,t,i))return false;
        var c=new Cast(a,(Mob)t,i,key);RELEASE.set(c);boolean success=false;
        try{
            if(c.god&&!ScopedGoldDevilCharge.release(a,t,i,key,stock))return false;
            if(!c.god)stock.run();
            success=c.record!=null&&c.paid&&i.getCoolDown(0)==CD;
            return success;
        }catch(Declined no){return false;}
        finally{if(!success&&c.record!=null)revoke(c.record.aci$lease());RELEASE.remove();}
    }
    private static Cast scopedCast(LivingEntity a){var c=RELEASE.get();return c!=null&&c.a==a?c:null;}
    public static boolean scoped(LivingEntity a){return scopedCast(a)!=null;}
    private static boolean valid(Cast c){return actor(c.a,c.t,c.i)&&space(c.a,c.t)&&pinnedSlot(c.a,c.i,c.key)&&direction(c);}
    public static void dispatch(LivingEntity a,ManasSkillInstance i,int key,int mode,Runnable stock){
        var c=scopedCast(a);if(c==null||c.i!=i||c.key!=key||mode!=0||c.dispatch||c.entered||!valid(c))throw new Declined();
        c.dispatch=true;try{stock.run();}finally{c.dispatch=false;}
    }
    public static void enter(LivingEntity a,ManasSkillInstance i,int ticks,int key,int mode,boolean god,Runnable stock){
        var c=scopedCast(a);if(c==null){stock.run();return;}
        if(c.god!=god||!c.dispatch||c.entered||c.i!=i||ticks!=HOLD||c.key!=key||mode!=0||!valid(c))return;
        c.entered=true;try{stock.run();}catch(Declined no){/* Leave actual ManasCore release bookkeeping intact. */}
    }
    public static boolean debit(LivingEntity a,ManasSkillInstance i,int mode,boolean god,BooleanSupplier stock){
        var c=scopedCast(a);if(c==null)return stock.getAsBoolean();
        if(c.god!=god||!c.entered||!c.dispatch||c.i!=i||c.attempted||mode!=0
            ||god&&!ScopedGoldDevilCharge.released(a)||!valid(c)||!budget(c.a,i)||!vacant(c.a))return true;
        c.attempted=true;
        var ep=TensuraStorages.getExistenceFrom(a);double mp=ep.getMagicule(),ap=ep.getAura();
        c.paid=!stock.getAsBoolean()&&TensuraStorages.getExistenceFrom(a)==ep&&Math.abs(mp-ep.getMagicule()-MP)<1e-5&&ep.getAura()==ap;
        return !c.paid;
    }
    public static boolean arcane(SlayerArts.Striker k,BooleanSupplier stock){
        var c=scopedCast(k.caster());if(c==null)return stock.getAsBoolean();
        if(!c.god||!c.paid||c.arcane!=null||c.i!=k.instance()||c.i.getSkill()!=k.magic()||k.mode()!=0
            ||k.spell()!=ArcaneSpell.SKY_GOD_CYCLONE||!valid(c)||!Float.isFinite(k.scale())||k.scale()<.25F||k.scale()>4F)return false;
        c.arcane=k;return stock.getAsBoolean()&&c.record!=null;
    }
    public static void launch(ServerLevel w,LivingEntity a,SlayerTornadoes.Hitter h,TornadoArt art,int school,Runnable stock){
        var c=scopedCast(a);if(c==null){stock.run();return;}
        if(!c.paid||!c.dispatch||c.factory||c.record!=null||c.god&&c.arcane==null||w!=c.w||!valid(c)||!vacant(c.a)
            ||h==null||school!=(c.god?com.github.hvnbael.trnightmare.network.play2client.ArcaneSlayerFxPacket.schoolOfOrdinal(c.arcane.element().ordinal()):17)||!art(art)||art!=nativeArt(c.god))throw new Declined();
        c.hitter=h;c.factory=true;
        try{stock.run();if(c.record==null)throw new Declined();}finally{c.factory=false;}
    }
    public static boolean append(List<?> list,Object o,LivingEntity a,SlayerTornadoes.Hitter h,BooleanSupplier stock){
        var c=scopedCast(a);if(c==null)return stock.getAsBoolean();
        if(!c.factory||c.hitter!=h||c.record!=null||list!=ScopedSkyCycloneAccess.aci$twisters()||!vacant(c.a)
            ||!(o instanceof Twister b)||b.aci$lease()!=null||b.aci$hitter()!=h||b.aci$caster()!=a||b.aci$world()!=c.w
            ||b.aci$art()!=nativeArt(c.god)||b.aci$born()!=c.w.getGameTime()||!valid(c)
            ||b.aci$dir().distanceToSqr(horizontal(a.getLookAngle()))>1e-8
            ||!loaded(c.w,new AABB(b.aci$pos(),b.aci$pos()).inflate(5)))throw new Declined();
        var l=new Lease(c);b.aci$lease(l);
        if(!stock.getAsBoolean())throw new Declined();
        c.record=b;LIVE.add(l);return true;
    }
    private static boolean authority(Lease l){var c=l.c;return !l.revoked&&LIVE.contains(l)
        &&c.w.getGameTime()<l.until&&actor(c.a,c.t,c.i)&&c.a.distanceToSqr(c.t)<=42*42;}
    private static boolean body(Twister b){var l=b.aci$lease();return l!=null&&authority(l)&&b==l.c.record&&b.aci$hitter()==l.c.hitter
        &&b.aci$world()==l.c.w&&b.aci$art()==nativeArt(l.c.god)&&b.aci$world().getGameTime()-b.aci$born()<LIFE;}
    private static void revoke(Lease l){if(l!=null&&!l.revoked){l.revoked=true;ScopedNightmareHybridStatus.revoke(l);}}
    public static void tick(MinecraftServer server,List<?> list,Runnable stock){
        if(TICK.get()!=null)return;
        for(var l:List.copyOf(LIVE))if(l.c.w.getServer()==server&&!authority(l)){revoke(l);LIVE.remove(l);}
        list.removeIf(e->e instanceof Twister b&&b.aci$lease()!=null&&b.aci$world().getServer()==server&&!body(b));
        try{stock.run();}finally{TICK.remove();}
    }
    public static Object select(Object o){if(o instanceof Twister b)TICK.set(b);else TICK.remove();return o;}
    private static Twister marked(){var b=TICK.get();return b!=null&&b.aci$lease()!=null?b:null;}
    public static boolean step(Object o,Vec3 next){
        var b=marked();if(b==null||b!=o)return true;
        var p=b.aci$pos();var world=b.aci$world();
        if(body(b)&&p.add(b.aci$dir().scale(SPEED)).distanceToSqr(next)<1e-10
            &&loaded(world,new AABB(p,next).inflate(RADIUS+1D))
            &&world.clip(new ClipContext(p.add(0,1,0),next.add(0,1,0),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,b.aci$caster())).getType()==HitResult.Type.MISS)
            return true;
        revoke(b.aci$lease());return false;
    }
    public static <T extends LivingEntity> List<T> original(ServerLevel w,Class<T> type,AABB box,Predicate<? super T> each,
            Function<Predicate<? super T>,List<T>> stock){
        var b=marked();if(b==null)return stock.apply(each);
        var t=b.aci$lease().c.t;
        if(b.aci$world()!=w||!type.equals(LivingEntity.class)||!body(b)||!loaded(w,box)||!box.intersects(t.getBoundingBox()))return List.of();
        return stock.apply(e->e==t&&body(b)&&each.test(e));
    }
    private static boolean validTarget(Twister b,LivingEntity t){
        return t==b.aci$lease().c.t&&body(b)&&Math.abs(t.getY()-b.aci$pos().y)<=5
            &&t.position().subtract(b.aci$pos()).horizontalDistanceSqr()<=RADIUS*RADIUS;
    }
    public static boolean move(LivingEntity t,double x,double y,double z){
        var b=marked();if(b==null)return true;
        if(!validTarget(b,t)||!Double.isFinite(x)||!Double.isFinite(y)||!Double.isFinite(z)||Math.abs(x)>2||Math.abs(z)>2||Math.abs(y)>2)return false;
        var aabb=t.getBoundingBox().expandTowards(x,y,z).inflate(.03D,0D,.03D);
        return loaded(b.aci$world(),aabb)&&b.aci$world().noCollision(t,aabb);
    }
    public static void moved(LivingEntity t){
        var b=marked();if(b!=null&&validTarget(b,t))b.aci$lease().motion=b.aci$world().getGameTime();
    }
    public static boolean motionWrite(LivingEntity t){
        var b=marked();return b==null||validTarget(b,t)&&b.aci$lease().motion==b.aci$world().getGameTime();
    }
    public static boolean hit(SlayerTornadoes.Hitter h,LivingEntity t,float raw,BooleanSupplier stock){
        var b=marked();if(b==null)return stock.getAsBoolean();
        var l=b.aci$lease();long now=b.aci$world().getGameTime(),age=now-b.aci$born();
        if(!validTarget(b,t)||h!=b.aci$hitter()||raw!=RAW||age<0||age>=LIFE||age%PULSE!=0||l.hit==now||HIT.get()!=null)return false;
        l.hit=now;HIT.set(l);try{return stock.getAsBoolean();}finally{HIT.remove();}
    }
    public static boolean write(Entity t,DamageSource source){
        var l=HIT.get();if(l==null||source==null||source.getEntity()!=l.c.a
            ||!(source instanceof TensuraDamageSource s)||s.tensura$getAbilityInstance()!=l.c.i)return true;
        return t==l.c.t&&s.tensura$getAbilityMode()==0&&authority(l);
    }
    public static boolean late(SlayerArts.Striker k,LivingEntity t){
        var l=HIT.get();return l==null||k!=l.c.arcane||t==l.c.t&&authority(l);
    }
    public static void effect(SlayerArts.Striker k,LivingEntity t,Holder<MobEffect> holder,float seconds,int amp,Runnable stock){
        var l=HIT.get();if(l==null||k!=l.c.arcane){stock.run();return;}
        if(!l.c.god||STATUS.get()!=null||t!=l.c.t||!authority(l)||seconds!=2F||amp!=2
            ||!holder.equals(TensuraMobEffects.getReference(TensuraMobEffects.MOVEMENT_INTERFERENCE)))return;
        STATUS.set(l);try{stock.run();}finally{STATUS.remove();}
    }
    public static boolean status(LivingEntity t,MobEffectInstance e,BooleanSupplier stock){
        var l=STATUS.get();if(l==null)return stock.getAsBoolean();
        return t==l.c.t&&e.is(TensuraMobEffects.getReference(TensuraMobEffects.MOVEMENT_INTERFERENCE))
            &&e.getAmplifier()==2&&e.getDuration()==40&&authority(l)
            &&ScopedNightmareHybridStatus.hazardRefresh(l,t,e,()->authority(l),stock);
    }
    private static void changed(Entity who,Entity next){
        for(var l:List.copyOf(LIVE))if(l.c.a==who&&l.c.t!=next||l.c.t==who&&l.c.a!=next)revoke(l);
    }
    static void target(net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent ev){
        if(!ev.isCanceled()&&ev.getEntity().level() instanceof ServerLevel l&&l.getServer().isSameThread())
            changed(ev.getEntity(),ev.getNewAboutToBeSetTarget());
    }
    static void leave(net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent ev){
        if(ev.getLevel() instanceof ServerLevel w&&w.getServer().isSameThread())changed(ev.getEntity(),null);
    }
    static void stopped(net.neoforged.neoforge.event.server.ServerStoppedEvent ev){
        for(var l:List.copyOf(LIVE))if(l.c.w.getServer()==ev.getServer()){revoke(l);LIVE.remove(l);}
    }
}

