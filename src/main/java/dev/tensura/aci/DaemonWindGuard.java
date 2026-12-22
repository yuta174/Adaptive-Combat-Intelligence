package dev.tensura.aci;

import dev.architectury.event.EventResult;
import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.magic.aspectual.wind.WindGustMagic;
import io.github.manasmods.tensura.config.ability.magic.AspectualMagicConfig;
import io.github.manasmods.tensura.data.TensuraEntityTags;
import io.github.manasmods.tensura.entity.magic.breath.WindBreathProjectile;
import io.github.manasmods.tensura.entity.monster.LesserDaemonEntity;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import java.lang.ref.WeakReference;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

/** Native mastered Wind Gust mode only. The unmastered explosive projectile is not routed. */
public final class DaemonWindGuard {
    static final ResourceLocation ID=ResourceLocation.parse("tensura:wind_gust");
    static final int MODE=1, LIMIT=27;
    static final double RANGE=5.5;
    private record Threat(WeakReference<Mob> foe,long tick){}
    private static final Map<Mob,Threat> THREATS=new WeakHashMap<>();
    private static final Map<Mob,Long> ATTEMPTS=new WeakHashMap<>();
    private static final ThreadLocal<Move> MOVE=new ThreadLocal<>();
    private static final class Move {
        final WindBreathProjectile body; final Mob actor,target; final ManasSkillInstance skill;
        Vec3 permitted; boolean eventOffered, applied;
        Move(WindBreathProjectile b,Mob a,Mob t,ManasSkillInstance i){body=b;actor=a;target=t;skill=i;}
    }
    private DaemonWindGuard(){}
    static boolean shape(ManasSkillInstance s){
        return Settings.lesserDaemonWindGuard&&s!=null&&ID.equals(s.getSkillId())
            &&s.getSkill().getClass()==WindGustMagic.class&&s.getModes()==2;
    }
    static int windup(Mob a,ManasSkillInstance s){return ((WindGustMagic)s.getSkill()).getCastingTime(s,a);}
    static void damaged(LivingDamageEvent.Post event){
        if(Settings.lesserDaemonWindGuard&&event.getNewDamage()>0&&event.getEntity() instanceof LesserDaemonEntity a
            &&a.getClass()==LesserDaemonEntity.class&&a.level() instanceof ServerLevel l&&event.getSource().getEntity() instanceof Mob t
            &&a.getTarget()==t)THREATS.put(a,new Threat(new WeakReference<>(t),l.getGameTime()));
    }
    static boolean ready(Mob a,ManasSkillInstance s){
        return a.getTarget() instanceof Mob t&&eligible(a,t,s)&&!s.onCoolDown(MODE)&&FlameBreathChannel.starting(a,s)
            &&a.level().getGameTime()-ATTEMPTS.getOrDefault(a,-1000L)>=100;
    }
    static boolean eligible(Mob a,Mob t,ManasSkillInstance s){
        if(!shape(s)||!Settings.enabled||!Settings.verifiedDefaults||Settings.legacyNativeAdapters||!OfflinePackProjectileProfile.matches()
            ||a.getClass()!=LesserDaemonEntity.class||!(a.level() instanceof ServerLevel level)||!level.getServer().isSameThread()
            ||a.getTarget()!=t||t.level()!=level||!VerifiedLanes.fieldOpponent(a,t)||!Combat.eligibleBaseDelayedAttack(a,t)
            ||a.isBaby()||a.isPassenger()||a.isVehicle()||a.isSleeping()||a.isUsingItem()||a.isShiftKeyDown()
            ||a.isInWaterOrRain()||t.isInWaterOrRain()||!t.onGround()||a.distanceToSqr(t)<6.25||a.distanceToSqr(t)>RANGE*RANGE
            ||a.getHealth()<=0||a.getHealth()>a.getMaxHealth()*.65
            ||!BuiltInRegistries.ENTITY_TYPE.getKey(t.getType()).getNamespace().equals("minecraft")
            ||t instanceof net.minecraft.world.entity.monster.Creeper||t.getType().is(TensuraEntityTags.NO_FORCED_MOVE)
            ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)||SerpentLance.summoned(a)||SerpentLance.summoned(t)
            ||s.isTemporarySkill()||s.shouldRemove()||s.isToggled()||!s.isMastered(a)
            ||level.players().stream().anyMatch(p->p.distanceToSqr(a)<256||p.distanceToSqr(t)<256)
            ||!SalamanderFireBreath.clear(a,t))return false;
        var threat=THREATS.get(a);long now=level.getGameTime();
        if(threat==null||threat.foe.get()!=t||now-threat.tick<0||now-threat.tick>80)return false;
        var ray=t.position().subtract(a.position()).multiply(1,0,1).normalize();
        if(ray.lengthSqr()<.9||!floor(level,a,t,ray.scale(.65)))return false;
        var spell=(WindGustMagic)s.getSkill();var storage=SkillAPI.getSkillsFrom(a);
        var cfg=ConfigRegistry.getConfig(AspectualMagicConfig.class).WindGust;
        var ep=TensuraStorages.getExistenceFrom(a);double cap=a.getAttributeValue(TensuraAttributes.MAX_MAGICULE);
        return storage!=null&&storage.getSkill(ID).orElse(null)==s&&spell.nextMode(a,s,0,false)==MODE
            &&spell.getAuraCost(a,s,MODE)==0&&spell.getMagiculeCost(a,s,MODE)==100D&&cfg.castTime==20
            &&windup(a,s)>=1&&windup(a,s)<=20&&Double.isFinite(cap)&&ep!=null&&ep.getMagicule()>=100+Math.max(1,cap*.10);
    }
    private static boolean floor(ServerLevel l,Mob a,Mob t,Vec3 across){
        var swept=t.getBoundingBox().expandTowards(across.x,.35,across.z).inflate(.16,0,.16);
        if(!l.hasChunksAt(BlockPos.containing(swept.minX,swept.minY-1,swept.minZ),BlockPos.containing(swept.maxX,swept.maxY,swept.maxZ))
            ||!l.getWorldBorder().isWithinBounds(swept)||!l.noCollision(t,swept)
            ||!l.getEntities(t,swept,e->e!=a&&e.isAlive()&&!e.isSpectator()).isEmpty())return false;
        int y=t.blockPosition().getY()-1;
        for(int x=(int)Math.floor(swept.minX);x<=(int)Math.floor(swept.maxX);x++)
            for(int z=(int)Math.floor(swept.minZ);z<=(int)Math.floor(swept.maxZ);z++){
                var p=new BlockPos(x,y,z);var b=l.getBlockState(p);
                if(!b.isFaceSturdy(l,p,Direction.UP)||!l.getFluidState(p).isEmpty()||!l.getFluidState(p.above()).isEmpty())return false;
            }
        return true;
    }
    static void recordAttempt(Mob a){ATTEMPTS.put(a,a.level().getGameTime());}
    public static void push(WindBreathProjectile body,Entity victim,Runnable nativePush){
        if(!FlameBreathChannel.scoped(body)){nativePush.run();return;}
        var mark=FlameBreathChannel.mark(body);
        if(mark==null||mark.channel().motionOffered||MOVE.get()!=null||victim!=mark.target().get()||!(victim instanceof Mob t)
            ||!FlameBreathChannel.contact(body,victim))return;
        var a=mark.actor().get();var source=mark.skill().get();
        if(a==null||source==null||!shape(source)||!eligible(a,t,source))return;
        mark.channel().motionOffered=true;
        var p=new Move(body,a,t,source);MOVE.set(p);
        try{nativePush.run();}finally{MOVE.remove();}
    }
    private static boolean live(Move p,Entity target){
        return p.target==target&&FlameBreathChannel.contact(p.body,target)&&eligible(p.actor,p.target,p.skill);
    }
    public static EventResult movement(Entity target,Entity actor,ManasSkillInstance origin,Changeable<Vec3> request,Supplier<EventResult> nativeEvent){
        var p=MOVE.get();if(p==null)return nativeEvent.get();
        if(!live(p,target)||actor!=p.actor||origin==null||origin.getSkill()!=p.skill.getSkill()||p.eventOffered)
            return EventResult.interruptFalse();
        p.eventOffered=true;var wanted=request.get();var out=nativeEvent.get();
        if(out.isFalse())return out;
        if(wanted==null||!wanted.equals(request.get())||!allowedVector(p,wanted)||!live(p,target))return EventResult.interruptFalse();
        p.permitted=wanted;
        return out;
    }
    private static boolean allowedVector(Move p,Vec3 v){
        var diff=p.target.position().subtract(p.actor.position()).multiply(1,0,1).normalize();
        return Double.isFinite(v.lengthSqr())&&v.lengthSqr()<=.27D&&v.y<=.4&&v.y>=-.12
            &&v.horizontalDistanceSqr()<=.09&&diff.dot(v)>.025
            &&floor((ServerLevel)p.actor.level(),p.actor,p.target,new Vec3(v.x*4,0,v.z*4));
    }
    public static boolean mayMove(Entity target,Vec3 motion){
        var p=MOVE.get();if(p==null)return true;
        if(p.applied||p.permitted==null||!p.permitted.equals(motion)||!live(p,target)||!allowedVector(p,motion))return false;
        p.applied=true;return true;
    }
}
