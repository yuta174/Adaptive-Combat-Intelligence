package dev.tensura.aci;

import com.github.hvnbael.trnightmare.config.mob.LightDarkSpiritConfig;
import com.github.hvnbael.trnightmare.entity.spirit.SpiritStagEntity;
import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.magic.Element;
import io.github.manasmods.tensura.ability.magic.spiritual.light.SolarWaveMagic;
import io.github.manasmods.tensura.config.ability.magic.SpiritualMagicConfig;
import io.github.manasmods.tensura.entity.projectile.magic.SolarGrenadeProjectile;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import java.lang.ref.WeakReference;
import java.util.List;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

/** Solar Wave only: do not claim the Stag's shorter stock attack or any other TR Nightmare mob. */
public final class SpiritStagSolarWave implements AciApi.Adapter {
    static final SpiritStagSolarWave INPUT=new SpiritStagSolarWave();
    static final ResourceLocation ID=ResourceLocation.parse("tensura:solar_wave");
    private static final ResourceLocation STAG=ResourceLocation.parse("trnightmare:spirit_stag");
    private static final String MARK="aci_178_solar_wave";
    private static final double MIN=17, MAX=20;
    private static final int WINDUP=60, LEASE=32, RETRY=120;
    private static final ThreadLocal<Attempt> FRAME=new ThreadLocal<>();
    private static final WeakHashMap<Mob,Long> LAST=new WeakHashMap<>();
    private static final WeakHashMap<SolarGrenadeProjectile,Lease> LEASES=new WeakHashMap<>();
    private static final class Attempt {
        final Mob a,t; final ManasSkillInstance i; boolean entered,offered,spawned;
        Attempt(Mob a,Mob t,ManasSkillInstance i){this.a=a;this.t=t;this.i=i;}
    }
    private static final class Lease {
        final WeakReference<Mob> a,t;
        final WeakReference<ManasSkillInstance> i;
        final long until;
        boolean impacting;
        Lease(Attempt f,long until){a=new WeakReference<>(f.a);t=new WeakReference<>(f.t);i=new WeakReference<>(f.i);this.until=until;}
    }
    private SpiritStagSolarWave(){}
    static boolean shape(ManasSkillInstance i){return i!=null&&ID.equals(i.getSkillId())&&i.getModes()==1&&i.getSkill().getClass()==SolarWaveMagic.class;}
    static boolean actor(Mob a){return Settings.spiritStagSolarWave&&wild(a);}
    static boolean wild(Mob a){
        if(!Settings.enabled||!Settings.verifiedDefaults||Settings.legacyNativeAdapters
          ||a==null||!STAG.equals(BuiltInRegistries.ENTITY_TYPE.getKey(a.getType()))||!OfflinePackProjectileProfile.matches()
          ||!(a.level() instanceof ServerLevel l)||!l.getServer().isSameThread()||a.getClass()!=SpiritStagEntity.class
          ||Settings.blocked.contains(STAG.toString())||Combat.operatorDisabled(a)||StockCastOwnership.blocksAci(a)||!a.isAlive()||a.isRemoved()
          ||a.isNoAi()||a.isBaby()||a.isPassenger()||a.isVehicle()||a.isSleeping()||a.isUsingItem()||a.isShiftKeyDown()
          ||!NativeOwnership.confirmedUnowned(a)||SerpentLance.summoned(a)||a.getAttributeValue(TensuraAttributes.WARP_SHOT)!=0)return false;
        var stag=(SpiritStagEntity)a;
        return !stag.isTame()&&stag.shouldBeSaved()&&!stag.isOrderedToSit()&&LightDarkSpiritConfig.get().mediumSpecialRange==16;
    }
    static boolean candidate(Mob a,ManasSkillInstance i){return a!=null&&a.getTarget() instanceof Mob t&&qualified(a,t,i,true);}
    private static boolean qualified(Mob a,Mob t,ManasSkillInstance i,boolean pay){
        if(!shape(i)||!actor(a)||t==null||t.level()!=a.level()||a.getTarget()!=t
          ||!ResourceLocation.DEFAULT_NAMESPACE.equals(BuiltInRegistries.ENTITY_TYPE.getKey(t.getType()).getNamespace())
          ||!VerifiedLanes.fieldOpponent(a,t)||!NativeOwnership.confirmedUnowned(t)||SerpentLance.summoned(t)
          ||t.isInvulnerable()||i.isTemporarySkill()||i.shouldRemove()||i.isToggled()||i.getMastery()<0||i.isMastered(a)
          ||a.distanceToSqr(t)<MIN*MIN||a.distanceToSqr(t)>MAX*MAX)return false;
        var l=(ServerLevel)a.level();var eye=a.getEyePosition();var end=t.getEyePosition();
        if(!DirectVoiceCannon.loaded(l,eye,end)||!DirectVoiceCannon.clear(l,a,eye,end)
           ||l.players().stream().anyMatch(p->new AABB(eye,end).inflate(12).intersects(p.getBoundingBox())))return false;
        var spell=(SolarWaveMagic)i.getSkill();var spirit=(SpiritStagEntity)a;
        var store=TensuraStorages.getSpiritFrom(a);var grade=store==null?null:store.getSpiritLevel(Element.LIGHT);
        var known=SkillAPI.getSkillsFrom(a);var existence=TensuraStorages.getExistenceFrom(a);
        var c=ConfigRegistry.getConfig(SpiritualMagicConfig.class).SolarWave;
        double maxMp=a.getAttributeValue(TensuraAttributes.MAX_MAGICULE);
        return known!=null&&known.getSkill(ID).orElse(null)==i&&existence!=null
          &&existence.getHarvestTick()<=0&&existence.getHarvestGiftTick()<=0
          &&spirit.getElemental()==Element.LIGHT&&spirit.getSpiritLevel().compareTo(spell.getLevel())>=0
          &&(grade==null||grade.compareTo(spell.getLevel())>=0)&&spell.getDefaultCastTime()==WINDUP
          &&c.waveDamage==30&&c.waveRadius==4&&c.blindnessDuration==300&&c.blindnessLevel==1
          &&spell.getMagiculeCost(a,i,0)==1000&&spell.getAuraCost(a,i,0)==0
          &&(!pay||!i.onCoolDown(0)&&i.canInteractSkill(a)&&i.canActivateSkill(a,0)&&Double.isFinite(maxMp)
              &&existence.getMagicule()>=1000+Math.max(1,maxMp*.1)&&l.getGameTime()-LAST.getOrDefault(a,-RETRY*3L)>=RETRY);
    }
    public AciApi.Role role(){return AciApi.Role.CONTROL;}
    public int mode(){return 0;}
    public double priority(){return 60;}
    public int castTicks(Mob a,ManasSkillInstance i){return ((SolarWaveMagic)i.getSkill()).getCastingTime(i,a);}
    public double range(Mob a,ManasSkillInstance i){return MAX;}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return t instanceof Mob foe&&qualified(a,foe,i,true);}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget() instanceof Mob t&&qualified(a,t,i,true)?t:null;}
    // Pinned flying-projectile motion: one forward spawn offset, speed 1, then
    // -0.05 vertical velocity after each step. Keep the native projectile physics.
    private static Vec3 launch(Mob a,LivingEntity t){
        var base=a.getEyePosition().add(0,-.25,0);
        var v=t.getBoundingBox().getCenter().subtract(base);
        double flat=v.horizontalDistance();
        if(flat<MIN-.25||flat>MAX||Math.abs(v.y)>2.5)return null;
        double minError=.20;Vec3 chosen=null;
        for(double degrees=15;degrees<=50;degrees+=.25){
            double angle=Math.toRadians(degrees),cos=Math.cos(angle),sin=Math.sin(angle);
            double n=flat/cos-1;int step=(int)n;
            if(step>=LEASE-2)continue;
            double fall=.05*(step*(step-1)*.5+step*(n-step));
            double err=Math.abs((n+1)*sin-fall-v.y);
            if(err<minError){minError=err;chosen=new Vec3(cos*v.x/flat,sin,cos*v.z/flat);}
        }
        return chosen;
    }
    static boolean aim(Mob a,LivingEntity t,ManasSkillInstance i){
        if(!(t instanceof Mob foe)||!qualified(a,foe,i,true))return false;
        var dir=launch(a,t);if(dir==null)return false;
        a.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES,a.getEyePosition().add(dir));
        a.setYHeadRot(a.getYRot());
        return true;
    }
    private static boolean arcClear(Mob a,LivingEntity t){
        var direction=launch(a,t);
        if(direction==null||a.getLookAngle().dot(direction)<.9999)return false;
        var world=(ServerLevel)a.level();
        var start=a.getEyePosition().add(0,-.25,0).add(direction);
        var delta=direction;
        for(int step=0;step<LEASE-1;step++){
            var end=start.add(delta);
            if(!DirectVoiceCannon.loaded(world,start,end)||!DirectVoiceCannon.clear(world,a,start,end)
                ||!entitiesClear(world,a,a,t,start,end))return false;
            if(t.getBoundingBox().inflate(.10).clip(start,end).isPresent())return true;
            start=end;delta=delta.add(0,-.05,0);
        }
        return false;
    }
    static boolean release(Mob a,LivingEntity target,ManasSkillInstance i,Runnable nativeRelease){
        if(FRAME.get()!=null||!(target instanceof Mob foe)||!qualified(a,foe,i,true))return false;
        var f=new Attempt(a,foe,i);FRAME.set(f);
        try{nativeRelease.run();return f.spawned;}
        finally{FRAME.remove();}
    }
    public static boolean enter(ManasSkillInstance i,LivingEntity a,int duration,int mode){
        var f=FRAME.get();
        if(f==null)return true;
        if(f.entered||f.a!=a||f.i!=i||mode!=0||duration!=WINDUP||!qualified(f.a,f.t,i,true))return false;
        f.entered=true;return true;
    }
    public static boolean beforeDebit(LivingEntity a,ManasSkillInstance i,int m){
        var f=FRAME.get();
        if(f==null)return true;
        if(!f.entered||f.a!=a||f.i!=i||m!=0||!qualified(f.a,f.t,i,true)||!arcClear(f.a,f.t))return false;
        // Native doesn't set a cooldown for this spell. Do not modify its slot/cooldown;
        // reserve the isolated adapter's interval before the paid attempt, even if spawn is vetoed.
        LAST.put(f.a,a.level().getGameTime());
        return true;
    }
    public static boolean spawn(Level l,Entity entity,BooleanSupplier original){
        var f=FRAME.get();if(f==null)return original.getAsBoolean();
        if(f.offered||!(entity instanceof SolarGrenadeProjectile p)||p.getClass()!=SolarGrenadeProjectile.class||l!=f.a.level()
           ||p.getOwner()!=f.a||!payload(p)||!qualified(f.a,f.t,f.i,false))return false;
        f.offered=true;p.getPersistentData().putBoolean(MARK,true);
        LEASES.put(p,new Lease(f,l.getGameTime()+LEASE));
        f.spawned=original.getAsBoolean();
        if(!f.spawned){LEASES.remove(p);p.discard();}
        return f.spawned;
    }
    private static boolean payload(SolarGrenadeProjectile p){
        var i=p.getSkill();var effect=p.getMobEffect();
        return shape(i)&&p.getMode()==0&&p.getExplosionRadius()==0&&p.getHitRadius()==0
           &&!p.isPiercingBlock()&&!p.isPiercingEntity()&&p.getHomingTarget()==null&&!p.isNoGravity()&&p.getSpeed()==1&&p.getLookDistance()<=0&&p.getDelayTick()==0&&p.getEffectRange()==4&&p.getDamage()==30
           &&effect!=null&&effect.is(MobEffects.BLINDNESS)&&effect.getAmplifier()==0&&effect.getDuration()==300;
    }
    public static boolean marked(Entity p){return p.level() instanceof ServerLevel&&p.getPersistentData().getBoolean(MARK);}
    public static boolean flight(Entity e){
        if(!marked(e))return true;
        if(!(e instanceof SolarGrenadeProjectile p)||p.getClass()!=SolarGrenadeProjectile.class)return false;
        var f=LEASES.get(p);
        if(f==null||e.isRemoved()||e.isPassenger()||e.level().getGameTime()>=f.until||!payload(p))return false;
        Mob a=f.a.get(), t=f.t.get();
        if(a==null||t==null||e.level()!=a.level()||p.getOwner()!=a||!qualified(a,t,f.i.get(),false))return false;
        var l=(ServerLevel)e.level();var start=e.position();
        return DirectVoiceCannon.clear(l,a,start,t.getEyePosition())
            &&(f.impacting||safeSweep(l,e,a,t,start));
    }
    private static boolean safeSweep(ServerLevel l,Entity shot,Mob a,Mob t,Vec3 start){
        var delta=shot.getDeltaMovement();
        var end=start.add(delta).add(delta.normalize());
        // The native broad phase projects ahead of its current one-tick step.
        return DirectVoiceCannon.loaded(l,start,end)&&DirectVoiceCannon.clear(l,a,start,end)
          &&entitiesClear(l,shot,a,t,start,end);
    }
    private static boolean entitiesClear(ServerLevel l,Entity query,Entity a,Entity t,Vec3 start,Vec3 end){
        return l.getEntities(query,new AABB(start,end).inflate(.5),q->q!=a&&q!=t&&q.isAlive()
          &&(q instanceof LivingEntity||q.isPickable()||q.canBeCollidedWith())
          &&q.getBoundingBox().inflate(.18).clip(start,end).isPresent()).isEmpty();
    }
    public static boolean contact(Entity e,Entity t){
        if(!marked(e))return true;
        if(!(e instanceof SolarGrenadeProjectile p))return false;
        var f=LEASES.get(p);return f!=null&&f.t.get()==t&&flight(e);
    }
    public static boolean startImpact(Entity e,Entity t){
        if(!marked(e))return true;
        if(!contact(e,t))return false;
        var f=LEASES.get(e);if(f==null||f.impacting)return false;
        f.impacting=true;return true;
    }
    public static boolean splash(Entity e){
        var f=LEASES.get(e);
        return !marked(e)||f!=null&&f.impacting&&flight(e);
    }
    public static List<?> onlyOriginal(Entity e,List<?> found){
        if(!marked(e))return found;
        var f=LEASES.get(e);return f==null||!f.impacting?List.of():found.stream().filter(t->t==f.t.get()&&contact(e,(Entity)t)).toList();
    }
    static void join(EntityJoinLevelEvent event){
        if(event.loadedFromDisk()&&event.getEntity() instanceof SolarGrenadeProjectile p&&marked(p))event.setCanceled(true);
    }
}
