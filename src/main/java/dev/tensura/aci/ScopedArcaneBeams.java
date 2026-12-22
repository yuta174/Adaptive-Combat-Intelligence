package dev.tensura.aci;

import com.github.hvnbael.trnightmare.ability.magic.DragonSlayerKit;
import com.github.hvnbael.trnightmare.ability.magic.slayer.*;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmareSlayerArtsMagicConfig.BeamArt;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmareSlayerArtsMagicConfig.ConeArt;
import com.github.hvnbael.trnightmare.event.TimestopHandler;
import com.github.hvnbael.trnightmare.feature.dragonslayer.ArcaneDragon;
import dev.tensura.aci.mixin.ScopedArcaneBeamQueue;
import io.github.manasmods.manascore.skill.api.*;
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
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;

/** Exact native single-foe BeamArt. Requiem here is the native ordinary, uncharged branch only. */
public enum ScopedArcaneBeams implements AciApi.Adapter {
    INPUT;
    private enum Row {
        BELLOW("nuclear_god_bellow",ArcaneSpell.NUCLEAR_GOD_BELLOW,12,14000,10,28,1.4,12,260,5),
        REQUIEM("arcane_dragon_requiem",ArcaneSpell.ARCANE_DRAGON_REQUIEM,30,120000,120,48,3,30,1200,4),
        STAR_REACH("star_devil_rage",ArcaneSpell.STAR_DEVIL_RAGE,12,14000,10,13,2,20,66,2);
        final String id;final ArcaneSpell spell;final int cast,cd,life;final double mp,length,radius;final float raw,seconds;
        Row(String id,ArcaneSpell spell,int cast,double mp,int cd,double length,double radius,int life,float raw,float seconds){
            this.id=id;this.spell=spell;this.cast=cast;this.mp=mp;this.cd=cd;this.length=length;this.radius=radius;this.life=life;this.raw=raw;this.seconds=seconds;
        }
        boolean cone(){return this==STAR_REACH;}
        boolean shape(Object config){
            if(cone())return config instanceof ConeArt c&&c.getClass()==ConeArt.class&&c.castTicks==cast&&c.magiculeCost==mp
                &&c.cooldown==cd&&c.length==length&&c.coneDegrees==36&&c.pulses==4&&c.pulseTicks==5
                &&c.pulseDamage==raw&&c.pull==0D&&c.effectSeconds==seconds;
            return config instanceof BeamArt c&&c.getClass()==BeamArt.class&&c.castTicks==cast&&c.magiculeCost==mp
                &&c.cooldown==cd&&c.length==length&&c.radius==radius&&c.durationTicks==life&&c.damage==raw&&c.effectSeconds==seconds;
        }
    }
    private static final class Exact {static final boolean OK=VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()
        &&OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11);}
    public interface Beam {
        ServerLevel aci$world();SlayerArts.Striker aci$striker();BeamArt aci$shape();
        long aci$start();Set<Integer> aci$struck();Lease aci$lease();void aci$lease(Lease s);
    }
    public interface Cone extends Beam{
        ConeArt aci$coneShape();
        @Override default BeamArt aci$shape(){return null;}
    }
    private static Object art(Beam b){return b instanceof Cone c?c.aci$coneShape():b.aci$shape();}
    private static List<?> queue(Row r){return r.cone()?ScopedArcaneBeamQueue.aci$cones():ScopedArcaneBeamQueue.aci$beams();}

    private static final class Cast {
        final Mob a,t;final ManasSkillInstance i;final int key;final Row r;final ServerLevel w;
        boolean dispatch,entry,tried,paid;SlayerArts.Striker striker;Beam beam;
        Cast(Mob a,Mob t,ManasSkillInstance i,int key,Row r){this.a=a;this.t=t;this.i=i;this.key=key;this.r=r;w=(ServerLevel)a.level();}
    }
    public static final class Lease {
        final Cast c;final long expires;boolean revoked,attempted;long lastImpact=Long.MIN_VALUE;
        Lease(Cast c,long start){this.c=c;expires=start+c.r.life+42;}
    }
    private static final Set<Lease> LIVE=Collections.newSetFromMap(new IdentityHashMap<>());
    private static final ThreadLocal<Cast> RELEASE=new ThreadLocal<>();
    private static final ThreadLocal<Beam> TICK=new ThreadLocal<>();
    private static final ThreadLocal<Lease> HIT=new ThreadLocal<>();
    private static final class Declined extends RuntimeException {Declined(){super(null,null,false,false);}}
    private static boolean flag(){return Settings.enabled&&Settings.verifiedDefaults&&Settings.nightmaresMagic
        &&!Settings.legacyNativeAdapters&&(Settings.scopedArcaneBeams||Settings.scopedStarRageCone);}
    private static Row row(ManasSkillInstance i){
        if(!flag()||i==null||i.getSkillId()==null||i.getModes()!=1||!"trnightmare".equals(i.getSkillId().getNamespace())
            ||!(i.getSkill() instanceof ArcaneSlayerSpellMagic m)||m.getClass()!=ArcaneSlayerSpellMagic.class)return null;
        for(var r:Row.values())if((r.cone()?Settings.scopedStarRageCone:Settings.scopedArcaneBeams)&&r.spell==m.spell()&&r.id.equals(i.getSkillId().getPath())
            &&i.getSkillId().equals(r.spell.location())&&Exact.OK)return r;
        return null;
    }
    static ScopedArcaneBeams adapter(ManasSkillInstance i){return row(i)!=null?INPUT:null;}
    static boolean charge(ManasSkillInstance i){return row(i)!=null;}
    static int castTime(ManasSkillInstance i){var r=row(i);return r==null?-1:r.cast;}
    static double fee(ManasSkillInstance i){var r=row(i);return r==null?Double.NaN:r.mp;}
    static long bit(ManasSkillInstance i){var r=row(i);return r==null?0:SlayerForms.chargeBit(r.spell);}
    private static boolean config(Mob a,ManasSkillInstance i,Row r){
        if(row(i)!=r||!(i.getSkill() instanceof ArcaneSlayerSpellMagic m)
            ||m.getCastingTime(i,a)!=r.cast||m.getMagiculeCost(a,i,0)!=r.mp||m.getAuraCost(a,i,0)!=0D
            ||!SchoolSlayerArts.canStart(a,r.spell)||SchoolSlayerArts.cooldown(r.spell)!=r.cd)return false;
        var cfg=SlayerArts.cfg();
        var live=SlayerForms.art(r.spell);if(!r.shape(live))return false;
        return switch(r){
            case BELLOW -> live==cfg.NuclearGodBellow&&ScopedSlayerHazards.configured(r.spell);
            case REQUIEM -> live==cfg.ArcaneDragonRequiem&&cfg.ArcaneTuning!=null&&cfg.ArcaneTuning.requiemChargeBonus==.2;
            case STAR_REACH -> live==cfg.StarRage&&ScopedSlayerHazards.configured(r.spell);
        };
    }
    private static boolean optical(ServerLevel w,AABB b){return w.getWorldBorder().isWithinBounds(b)
        &&w.hasChunksAt(BlockPos.containing(b.minX,b.minY,b.minZ),BlockPos.containing(b.maxX,b.maxY,b.maxZ));}
    private static Holder<MobEffect> fear(){return TensuraMobEffects.getReference(TensuraMobEffects.FEAR);}
    private static boolean branch(Mob a,LivingEntity t,Row r){return r!=Row.REQUIEM
        ?!SlayerArts.toggled(a,ArcaneSpell.NUCLEAR_GOD_CRITICAL_MASS)
        :!ArcaneDragon.stoppedRequiem(a)&&ArcaneDragon.charges(a)==0&&!TimestopHandler.isFrozen(a)&&!TimestopHandler.isFrozen(t);}
    private static boolean authority(Mob a,LivingEntity t,ManasSkillInstance i,Row r){
        if(r==null||a.getClass()!=GoblinEntity.class||!(t instanceof Mob m)||t.getClass()!=Zombie.class
            ||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()||t.level()!=w
            ||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t||a.getTarget()!=t||m.getTarget()!=a
            ||!a.isAlive()||!t.isAlive()||t.isInvulnerable()||!t.isPickable()||a.isBaby()||m.isBaby()||m.isNoAi()
            ||!Combat.eligibleBaseDelayedAttack(a,t)||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(m)
            ||!NativeOwnership.singleOwnerLane(a,t,null)||StockCastOwnership.blocksAci(a)||StockCastOwnership.blocksAci(m)
            ||NativeOrigins.changing(a)||NativeOrigins.changing(m)||SerpentLance.summoned(a)||SerpentLance.summoned(m)
            ||w.getNearestPlayer(a,56)!=null||w.getNearestPlayer(t,56)!=null||i.isSubInstance()||i.isTemporarySkill()||i.shouldRemove()
            ||!config(a,i,r)||!branch(a,t,r))return false;
        var book=SkillAPI.getSkillsFrom(a);return book!=null&&book.getSkill(i.getSkillId()).orElse(null)==i;
    }
    private static boolean funds(Mob a,ManasSkillInstance i,Row r){
        if(!a.getAttributes().hasAttribute(TensuraAttributes.MAX_MAGICULE)||i.onCoolDown(0)||!i.canActivateSkill(a,0))return false;
        var ep=TensuraStorages.getExistenceFrom(a);double max=a.getAttributeValue(TensuraAttributes.MAX_MAGICULE);
        return ep!=null&&Double.isFinite(max)&&max>0&&Double.isFinite(ep.getMagicule())&&Double.isFinite(ep.getAura())
            &&ep.getMagicule()>=r.mp+Math.max(1D,.10D*max);
    }
    private static boolean free(Mob a,Mob t,Row r){
        if(LIVE.size()>=32||queue(r).stream().anyMatch(o->!(o instanceof Beam b)||b.aci$striker().caster()==a))return false;
        for(var live:LIVE)if(!live.revoked&&(live.c.a==a||live.c.t==t))return false;
        return r!=Row.REQUIEM?ScopedSlayerHazards.pre(a,t,r.spell):!t.hasEffect(fear());
    }
    private static boolean opportunity(Mob a,LivingEntity t,Row r){
        if(!(a.level() instanceof ServerLevel w)||t.level()!=w||!a.hasLineOfSight(t)||!DragonDashes.floorPose(a)
            ||a.isPassenger()||a.isVehicle()||t.isPassenger()||t.isVehicle()||a.distanceToSqr(t)<16
            ||a.distanceToSqr(t)>(r.length-1)*(r.length-1))return false;
        return optical(w,new AABB(a.getEyePosition(),t.getEyePosition()).inflate(r.radius+1));
    }
    static boolean chargeAuthority(Mob a,LivingEntity t,ManasSkillInstance i){
        var r=row(i);
        return authority(a,t,i,r)&&opportunity(a,t,r)&&i.getMastery()>=0&&!i.isMastered(a)&&i.canInteractSkill(a)
            &&funds(a,i,r)&&free(a,(Mob)t,r);
    }
    static boolean candidate(Mob a,ManasSkillInstance i){return chargeAuthority(a,a.getTarget(),i)&&ScopedGoldDevilCharge.ready(a,i);}
    static boolean aim(Mob a,LivingEntity t,ManasSkillInstance i){
        if(t!=a.getTarget()||!candidate(a,i))return false;
        a.lookAt(Anchor.EYES,t.getBoundingBox().getCenter());a.setYHeadRot(a.getYRot());
        return ray((ServerLevel)a.level(),a,t,row(i));
    }
    private static boolean ray(ServerLevel w,Mob a,LivingEntity t,Row r){
        if(r.cone()){
            var from=a.getEyePosition().add(0,-.15,0);
            return optical(w,new AABB(from,from).inflate(r.length+2))
                &&DragonSlayerKit.enemy(a,t)&&DragonSlayerKit.inCone(t,from,a.getLookAngle().normalize(),r.length,DragonSlayerKit.clampCone(36));
        }
        var eye=a.getEyePosition();var to=eye.add(a.getLookAngle().normalize().scale(r.length));
        if(!optical(w,new AABB(eye,to).inflate(r.radius+1)))return false;
        var impact=w.clip(new ClipContext(eye,to,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,a));
        var end=impact.getType()==HitResult.Type.MISS?to:impact.getLocation();
        return DragonSlayerKit.along(w,a,eye,end,r.radius).stream().anyMatch(e->e==t);
    }
    public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    public int mode(){return 0;}
    public int castTicks(Mob a,ManasSkillInstance i){return castTime(i);}
    public double range(Mob a,ManasSkillInstance i){var r=row(i);return r==null?0:r.length-1;}
    public double priority(){return 63;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return t==a.getTarget()&&candidate(a,i);}
    static boolean release(Mob a,LivingEntity t,ManasSkillInstance i,int key,Runnable stock){
        if(RELEASE.get()!=null||!aim(a,t,i))return false;
        var c=new Cast(a,(Mob)t,i,key,row(i));RELEASE.set(c);
        boolean accepted=false;
        try{accepted=ScopedGoldDevilCharge.release(a,t,i,key,stock)&&c.paid&&c.beam!=null&&i.getCoolDown(0)==c.r.cd;return accepted;}
        catch(Declined no){return false;}
        finally{if(!accepted&&c.beam!=null)revoke(c.beam.aci$lease());RELEASE.remove();}
    }
    private static Cast castFor(LivingEntity a){var c=RELEASE.get();return c!=null&&c.a==a?c:null;}
    public static boolean scoped(LivingEntity a){return castFor(a)!=null;}
    private static boolean armed(Cast c){
        var slots=TensuraStorages.getAbilityFrom(c.a);
        return slots!=null&&slots.isAbilityInActivePreset(c.key,c.i.getSkill(),0)
            &&authority(c.a,c.t,c.i,c.r)&&opportunity(c.a,c.t,c.r)&&ray(c.w,c.a,c.t,c.r);
    }
    public static void dispatch(LivingEntity a,ManasSkillInstance i,int key,int mode,Runnable stock){
        var c=castFor(a);if(c==null||c.i!=i||c.key!=key||mode!=0||c.dispatch||c.entry||!armed(c))throw new Declined();
        c.dispatch=true;try{stock.run();}finally{c.dispatch=false;}
    }
    public static void enter(LivingEntity a,ManasSkillInstance i,int mode,Runnable stock){
        var c=castFor(a);if(c==null){stock.run();return;}
        if(!c.dispatch||c.entry||c.i!=i||mode!=0||!armed(c))throw new Declined();
        c.entry=true;stock.run();
    }
    public static boolean debit(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier stock){
        var c=castFor(a);if(c==null)return stock.getAsBoolean();
        if(!c.dispatch||!c.entry||c.tried||c.i!=i||mode!=0||!ScopedGoldDevilCharge.released(a)
            ||!armed(c)||!free(c.a,c.t,c.r)||!funds(c.a,i,c.r))return true;
        c.tried=true;
        var ep=TensuraStorages.getExistenceFrom(a);double mp=ep.getMagicule(),ap=ep.getAura();
        c.paid=!stock.getAsBoolean()&&TensuraStorages.getExistenceFrom(a)==ep
            &&Math.abs(mp-ep.getMagicule()-c.r.mp)<1e-5&&ep.getAura()==ap;
        return !c.paid;
    }
    public static boolean execute(SlayerArts.Striker k,BooleanSupplier stock){
        var c=castFor(k.caster());if(c==null)return stock.getAsBoolean();
        if(!c.dispatch||!c.entry||!c.paid||c.striker!=null||k.mode()!=0||c.i!=k.instance()||c.i.getSkill()!=k.magic()
            ||k.spell()!=c.r.spell||!Float.isFinite(k.scale())||k.scale()<.25F||k.scale()>4F||!armed(c)||!free(c.a,c.t,c.r))return false;
        c.striker=k;
        if(c.r!=Row.REQUIEM)return ScopedSlayerHazards.cast(k,c.a,c.t,c.r.life,()->stock.getAsBoolean()&&c.beam!=null);
        try{return stock.getAsBoolean()&&c.beam!=null;}catch(Declined no){return false;}
    }
    public static boolean preserve(List<?> q,SlayerArts.Striker k,BooleanSupplier original){
        var c=castFor(k.caster());if(c==null)return original.getAsBoolean();
        if(c.striker!=k||q!=queue(c.r)||!armed(c)
            ||q.stream().anyMatch(o->!(o instanceof Beam b)||b.aci$striker().caster()==c.a))throw new Declined();
        return original.getAsBoolean();
    }
    public static SlayerArts.Striker ordinary(SlayerArts.Striker k,Supplier<SlayerArts.Striker> original){
        var c=castFor(k.caster());if(c==null)return original.get();
        if(c.striker!=k||c.r!=Row.REQUIEM||!armed(c)||!branch(c.a,c.t,c.r))throw new Declined();
        var returned=original.get();if(returned!=k)throw new Declined();return returned;
    }
    public static boolean append(List<?> q,Object body,ServerLevel w,SlayerArts.Striker k,Object art,BooleanSupplier original){
        var c=castFor(k.caster());if(c==null)return original.getAsBoolean();
        if(c.striker!=k||c.beam!=null||w!=c.w||q!=queue(c.r)||!armed(c)
            ||q.stream().anyMatch(o->!(o instanceof Beam b)||b.aci$striker().caster()==c.a)
            ||!(body instanceof Beam b)||b.aci$lease()!=null||b.aci$world()!=w||b.aci$striker()!=k||art(b)!=art||((b instanceof Cone)!=c.r.cone())
            ||!c.r.shape(art)||b.aci$start()!=w.getGameTime()||!b.aci$struck().isEmpty()||LIVE.size()>=32)throw new Declined();
        var l=new Lease(c,b.aci$start());b.aci$lease(l);
        if(!original.getAsBoolean())throw new Declined();
        c.beam=b;LIVE.add(l);return true;
    }
    private static boolean live(Lease l){
        var c=l.c;
        return !l.revoked&&LIVE.contains(l)&&c.w.getGameTime()<=l.expires&&authority(c.a,c.t,c.i,c.r);
    }
    private static boolean body(Beam b,Lease l){
        var c=l.c;
        return live(l)&&b==c.beam&&b.aci$striker()==c.striker&&b.aci$world()==c.w&&c.r.shape(art(b))
            &&c.w.getGameTime()-b.aci$start()<c.r.life;
    }
    private static Lease active(){var b=TICK.get();return b==null?null:b.aci$lease();}
    private static void revoke(Lease l){if(l!=null&&!l.revoked){l.revoked=true;ScopedNightmareHybridStatus.revoke(l);}}
    public static void tick(MinecraftServer s,Runnable nativeTick){
        if(TICK.get()!=null)return;
        for(var l:List.copyOf(LIVE))if(l.c.w.getServer()==s&&!live(l)){revoke(l);LIVE.remove(l);}
        try{nativeTick.run();}finally{TICK.remove();}
    }
    public static Object record(Object o){if(o instanceof Beam b)TICK.set(b);else TICK.remove();return o;}
    public static boolean gone(LivingEntity a,ServerLevel w,BooleanSupplier stock){
        var b=TICK.get();var l=active();
        return l!=null&&(l.c.a!=a||l.c.w!=w||!body(b,l))||stock.getAsBoolean();
    }
    public static List<LivingEntity> targets(ServerLevel w,LivingEntity a,Vec3 from,Vec3 end,double radius,Supplier<List<LivingEntity>> stock){
        var b=TICK.get();var l=active();if(l==null)return stock.get();
        var c=l.c;
        if(c.w!=w||c.a!=a||!body(b,l)||radius!=c.r.radius||l.attempted
            ||!optical(w,new AABB(from,end).inflate(radius+1)))return List.of();
        var real=stock.get();return real.stream().anyMatch(e->e==c.t)&&body(b,l)?List.of(c.t):List.of();
    }
    public static Vec3 beamEnd(ServerLevel w,LivingEntity a,double length,Supplier<Vec3> stock){
        var l=active();if(l==null)return stock.get();
        var c=l.c;var from=a.getEyePosition();var end=from.add(a.getLookAngle().normalize().scale(length));
        if(c.a==a&&c.w==w&&length==c.r.length&&optical(w,new AABB(from,end).inflate(c.r.radius+1)))return stock.get();
        revoke(l);return from;
    }
    public static void strike(SlayerArts.Striker k,LivingEntity t,float damage,float seconds,Runnable stock){
        var b=TICK.get();var l=active();
        if(l==null){var old=HIT.get();HIT.remove();try{stock.run();}finally{if(old!=null)HIT.set(old);}return;}
        var c=l.c;
        long now=c.w.getGameTime(),age=now-b.aci$start();
        if(HIT.get()!=null||k!=c.striker||t!=c.t||damage!=c.r.raw||seconds!=c.r.seconds||!body(b,l)
            ||(c.r.cone()?l.lastImpact==now||age<0||age%5!=0||age>=20:l.attempted))return;
        if(!c.r.cone())l.attempted=true;
        l.lastImpact=now;HIT.set(l);try{stock.run();}finally{HIT.remove();}
    }
    public static boolean late(SlayerArts.Striker k,LivingEntity t){
        var l=HIT.get();return l==null||k!=l.c.striker||t==l.c.t&&live(l);
    }
    public static boolean write(Entity t,DamageSource source){
        var l=HIT.get();if(l==null||source==null||source.getEntity()!=l.c.a
            ||!(source instanceof TensuraDamageSource d)||d.tensura$getAbilityInstance()!=l.c.i)return true;
        return t==l.c.t&&d.tensura$getAbilityMode()==0&&live(l);
    }
    public static void effect(SlayerArts.Striker k,LivingEntity t,Holder<MobEffect> kind,float seconds,int amp,Runnable stock){
        var l=HIT.get();
        if(l==null||k!=l.c.striker||l.c.r!=Row.REQUIEM){stock.run();return;}
        if(t==l.c.t&&kind.equals(fear())&&seconds==2F&&amp==0&&live(l))
            ScopedNightmareHybridStatus.run(l,t,kind,seconds,amp,()->live(l),stock);
    }
    public static boolean freeze(LivingEntity a){var l=active();return l==null||l.c.a!=a;}
    public static <T extends LivingEntity> List<T> coneTargets(ServerLevel w,Class<T> type,AABB nativeBounds,
                      Predicate<? super T> nativeEligible,Function<Predicate<? super T>,List<T>> stock){
        var b=TICK.get();var l=active();if(l==null)return stock.apply(nativeEligible);
        var c=l.c;
        if(!c.r.cone()||c.w!=w||!type.equals(LivingEntity.class)||!body(b,l)||!optical(w,nativeBounds)
            ||!nativeBounds.intersects(c.t.getBoundingBox())||!c.a.hasLineOfSight(c.t))return List.of();
        return stock.apply(e->e==c.t&&body(b,l)&&nativeEligible.test(e));
    }
    public static boolean coneMotion(LivingEntity target){return active()==null;} // exact Star cone native pull is 0

    private static void invalidate(Entity e,Entity newTarget){
        for(var l:List.copyOf(LIVE))if(l.c.a==e&&newTarget!=l.c.t||l.c.t==e&&newTarget!=l.c.a)revoke(l);
    }
    static void target(net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent ev){
        if(!ev.isCanceled())invalidate(ev.getEntity(),ev.getNewAboutToBeSetTarget());
    }
    static void leave(net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent ev){invalidate(ev.getEntity(),null);}
    static void stopped(net.neoforged.neoforge.event.server.ServerStoppedEvent ev){
        for(var l:List.copyOf(LIVE))if(l.c.w.getServer()==ev.getServer()){revoke(l);LIVE.remove(l);}
    }
}

