package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.skill.unique.ReflectorSkill;
import io.github.manasmods.tensura.config.ability.skill.UniqueSkillConfig;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.damage.TensuraDamageTypes;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.entity.projectile.magic.ReflectorEchoProjectile;
import io.github.manasmods.tensura.storage.TensuraStorages;
import java.lang.ref.WeakReference;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Zombie;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

public final class ReflectorEchoRoutes {
    static final String IMPL="io.github.manasmods.tensura.ability.skill.unique.ReflectorSkill";
    private static final ResourceLocation ID=ResourceLocation.parse("tensura:reflector");
    public interface Hook {UniqueSkillConfig.Reflector aci$reflectorConfig();}
    private record Wound(WeakReference<LivingEntity> source,WeakReference<ManasSkillInstance> instance,
                         WeakReference<DamageSource> nativeSource,float points,long observed,boolean confirmed){}
    private record Post(WeakReference<DamageSource> source,long at){}
    private static final WeakHashMap<Mob,Wound> WOUNDS=new WeakHashMap<>();
    private static final WeakHashMap<Mob,Post> POSTS=new WeakHashMap<>();
    private static final WeakHashMap<Mob,Long> NEXT=new WeakHashMap<>();
    private static boolean exact(ManasSkillInstance i) {
        return i!=null&&ID.equals(i.getSkillId())&&i.getSkill().getClass()==ReflectorSkill.class&&i.getSkill() instanceof Hook
            &&i.getModes()==2&&"reflector.reflection".equals(((ReflectorSkill)i.getSkill()).getModeId(i,0));
    }
    static boolean enabled(){
        return Settings.enabled&&Settings.verifiedDefaults&&!Settings.legacyNativeAdapters&&Settings.scopedReflectorEcho
            &&OfflinePackProjectileProfile.matches()&&VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair();
    }
    static boolean matches(ManasSkillInstance i){return exact(i)&&enabled();}
    private static UniqueSkillConfig.Reflector config(ManasSkillInstance i){return i.getSkill() instanceof Hook h?h.aci$reflectorConfig():null;}
    static boolean tune(Mob a,ManasSkillInstance i){
        var q=config(i);
        return q!=null&&q.maximumPoint==100&&q.bonusPointMultiplier==.001&&q.reflectionDamageMultiplier==3F
            &&q.reflectionDamageMultiplierMastered==5F&&((ReflectorSkill)i.getSkill()).getMagiculeCost(a,i,0)==0D
            &&((ReflectorSkill)i.getSkill()).getAuraCost(a,i,0)==0D;
    }
    private static float points(ManasSkillInstance i){return i.getTag()==null?0F:i.getTag().getFloat("echo");}
    private static boolean defaultScale(ManasSkillInstance i){
        double scale=i.getTag()==null?0D:i.getTag().getDouble("scale");
        return scale==0D||scale==1D;
    }
    private static boolean pair(Mob a,LivingEntity t,ManasSkillInstance i){
        if(!matches(i)||a.getClass()!=GoblinEntity.class||t==null||t.getClass()!=Zombie.class||!(t instanceof Mob mob)
            ||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()||t.level()!=w
            ||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t||a.getTarget()!=t||mob.getTarget()!=a
            ||!a.isAlive()||!t.isAlive()||a.isRemoved()||t.isRemoved()||a.isBaby()||mob.isBaby()
            ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(mob)
            ||!NativeOwnership.singleOwnerLane(a,t,null)||StockCastOwnership.blocksAci(a)||NativeOrigins.changing(a)
            ||SerpentLance.summoned(a)||SerpentLance.summoned(mob)||i.shouldRemove()||i.isTemporarySkill()||i.isSubInstance()
            ||!i.canInteractSkill(a)||!Double.isFinite(i.getMastery())||i.getMastery()<0||i.isToggled()
            ||w.getNearestPlayer(a,48)!=null||w.getNearestPlayer(t,48)!=null||!tune(a,i))return false;
        var b=SkillAPI.getSkillsFrom(a);
        return b!=null&&b.getSkill(ID).orElse(null)==i;
    }
    private static boolean source(Mob a,LivingEntity t,DamageSource d){
        return d!=null&&t!=null&&t!=a&&d.is(DamageTypes.MOB_ATTACK)&&d.getEntity()==t&&d.getDirectEntity()==t;
    }

    public static boolean incoming(LivingEntity a,ManasSkillInstance i,DamageSource d,float nativeRise,BooleanSupplier stock){
        if(!(a instanceof GoblinEntity g)||!matches(i)||!(g.level() instanceof ServerLevel w)||!w.getServer().isSameThread())
            return stock.getAsBoolean();
        float old=points(i);var previous=WOUNDS.get(g);
        boolean result=stock.getAsBoolean();float after=points(i);
        var t=g.getTarget();var known=POSTS.remove(g);var raw=TensuraStorages.getExistenceFrom(g);
        // Native snapshot has no attacker identity. Nothing stale, restored from disk, or mixed is adopted.
        if(!result||!pair(g,t,i)||!source(g,t,d)||raw==null||!Float.isFinite(nativeRise)||nativeRise<=0F
            ||!Double.isFinite(raw.getEP())||raw.getEP()<0D
            ||old!=0F&&(previous==null||!previous.confirmed||previous.instance.get()!=i||previous.source.get()!=t
                ||previous.points!=old||w.getGameTime()-previous.observed>100)
            ||after!=Math.min((float)(100+(int)(raw.getEP()*.001)),old+nativeRise)||after<=old||after>24F){
            WOUNDS.remove(g);return result;
        }
        WOUNDS.put(g,new Wound(new WeakReference<>(t),new WeakReference<>(i),new WeakReference<>(d),after,w.getGameTime(),
            known!=null&&known.at()==w.getGameTime()&&known.source().get()==d));
        return result;
    }
    static void damage(LivingDamageEvent.Post e){
        if(!(e.getEntity() instanceof GoblinEntity a)||!enabled()||!(a.level() instanceof ServerLevel w)
            ||!w.getServer().isSameThread()||!Float.isFinite(e.getNewDamage())||e.getNewDamage()<=0F)return;
        long now=w.getGameTime();var d=e.getSource();var old=WOUNDS.get(a);
        if(old!=null&&!old.confirmed&&old.observed==now&&old.nativeSource.get()==d){
            var i=old.instance.get();
            if(pair(a,old.source.get(),i)&&source(a,old.source.get(),d)&&points(i)==old.points)
                WOUNDS.put(a,new Wound(old.source,old.instance,old.nativeSource,old.points,old.observed,true));
            else WOUNDS.remove(a);
        }else if(source(a,a.getTarget(),d))POSTS.put(a,new Post(new WeakReference<>(d),now));
    }
    static float available(Mob a,Mob t,ManasSkillInstance i){
        if(!pair(a,t,i)||!defaultScale(i)||a.level().getGameTime()<NEXT.getOrDefault(a,0L))return 0F;
        var proof=WOUNDS.get(a);
        return proof!=null&&proof.confirmed&&proof.source.get()==t&&proof.instance.get()==i&&points(i)==proof.points
            &&a.level().getGameTime()-proof.observed<=100?proof.points:0F;
    }
    static void spent(Mob a){WOUNDS.remove(a);POSTS.remove(a);NEXT.put(a,a.level().getGameTime()+40);}
    static boolean paid(ManasSkillInstance i,float before){return before>0F&&points(i)==0F&&defaultScale(i);}
    static boolean exactBody(Entity e,Mob a,ManasSkillInstance i,float quoted){
        return e.getClass()==ReflectorEchoProjectile.class&&e instanceof ReflectorEchoProjectile b&&b.getOwner()==a
            &&b.getMode()==0&&b.getSpeed()==1.5F&&b.isNoGravity()&&b.isPiercingEntity()&&b.getMpCost()==0D&&b.getApCost()==0D
            &&b.getDamage()==quoted*(i.isMastered(a)?5F:3F)&&b.getSecondaryDamage()==0F&&b.getBurnTicks()==0;
    }
    static boolean pairing(Entity b,Entity t,DamageSource source){
        if(!ProjectileSpells.echoShot(b))return true;
        if(b.getClass()!=ReflectorEchoProjectile.class||!ScopedCutShots.live(b,t)
            ||source.getEntity()!=((ReflectorEchoProjectile)b).getOwner()||!(source instanceof TensuraDamageSource s)
            ||s.tensura$getAbilityMode()!=0||!source.is(TensuraDamageTypes.REFLECTED))return false;
        return exact(s.tensura$getAbilityInstance());
    }
    public static boolean damageWrite(Entity t,DamageSource d){
        var b=d.getDirectEntity();return b==null||pairing(b,t,d);
    }
    static void target(LivingChangeTargetEvent e){
        if(e.isCanceled()||!(e.getEntity().level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        var a=e.getEntity();var t=e.getNewAboutToBeSetTarget();
        WOUNDS.entrySet().removeIf(x->a==x.getKey()&&t!=x.getValue().source.get()||a==x.getValue().source.get()&&t!=x.getKey());
        ScopedCutShots.revokeEcho(a,t,false);
    }
    static void leave(EntityLeaveLevelEvent e){
        if(!(e.getLevel() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        var a=e.getEntity();
        WOUNDS.entrySet().removeIf(x->a==x.getKey()||a==x.getValue().source.get());
        if(a instanceof Mob m){POSTS.remove(m);NEXT.remove(m);}
        ScopedCutShots.revokeEcho(a,null,true);
    }
}
