package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.TensuraSkill;
import io.github.manasmods.tensura.entity.projectile.magic.WaterBladeProjectile;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import java.lang.ref.WeakReference;
import java.lang.reflect.Method;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/** Exact Ascension issuer, never touches the addon's separate close-range Wisp AI. */
public final class BloodWispBlade {
    static final ResourceLocation ID=ResourceLocation.parse("ascension:blood_blade");
    private static final ResourceLocation WISP=ResourceLocation.parse("ascension:blood_wisp");
    private static final String ADDON="com.simplygray.tensuraaddon.";
    private static final String MARK="aci_186_blood_wisp_blade";
    private static final double MIN=18,MAX=20,GRAVITY=.05000000074505806, VELOCITY=3;
    private static final int RETRY=160, LEASE=11;
    private static final WeakHashMap<Mob,Long> LAST=new WeakHashMap<>();
    private static final WeakHashMap<WaterBladeProjectile,Lease> LEASES=new WeakHashMap<>();
    private static final ThreadLocal<Attempt> PRESS=new ThreadLocal<>();
    private record Provider(Method bound,ModConfigSpec.BooleanValue enabled,ModConfigSpec.DoubleValue health,
                            ModConfigSpec.DoubleValue damage,ModConfigSpec.DoubleValue speed) {}
    private static final class Addon {
        static final Provider PROVIDER=load();
        private static Provider load(){
            try{
                if(!NightmareDiscovery.hasDigest("ascension","e60daf54c5728a900c65a49bb34723f7b20b4b3efb856a25bae44714cebb35b6"))return null;
                var cl=BloodWispBlade.class.getClassLoader();
                var cfg=Class.forName(ADDON+"AddonSkillConfig",false,cl);
                var spirit=Class.forName(ADDON+"util.BloodSpirit",false,cl);
                return new Provider(spirit.getMethod("has",LivingEntity.class),
                    (ModConfigSpec.BooleanValue)cfg.getField("BLOOD_BLADE_ENABLED").get(null),
                    (ModConfigSpec.DoubleValue)cfg.getField("BLOOD_BLADE_HEALTH_COST").get(null),
                    (ModConfigSpec.DoubleValue)cfg.getField("BLOOD_BLADE_DAMAGE").get(null),
                    (ModConfigSpec.DoubleValue)cfg.getField("BLOOD_BLADE_SPEED").get(null));
            }catch(ReflectiveOperationException|java.io.IOException|java.security.GeneralSecurityException|RuntimeException|LinkageError ex){return null;}
        }
    }
    private static final class Attempt {
        final Mob a,t; final ManasSkillInstance i; final double cost; final Vec3 dir; final int invuln;
        boolean entered,calledCost,paid,committed,offered;
        Attempt(Mob a,Mob t,ManasSkillInstance i,double cost,Vec3 dir){
            this.a=a;this.t=t;this.i=i;this.cost=cost;this.dir=dir;invuln=a.invulnerableTime;
        }
    }
    private static final class Lease {
        final WeakReference<Mob> a,t;
        final WeakReference<ManasSkillInstance> i;
        final long until;
        boolean impacting;
        Lease(Attempt f,long until){a=new WeakReference<>(f.a);t=new WeakReference<>(f.t);i=new WeakReference<>(f.i);this.until=until;}
    }
    private BloodWispBlade(){}
    private static boolean on(){return Settings.bloodWispBlade&&Settings.enabled&&Settings.verifiedDefaults&&!Settings.legacyNativeAdapters;}
    private static boolean shape(ManasSkillInstance i){
        return i!=null&&ID.equals(i.getSkillId())&&i.getModes()==1&&i.getSkill().getClass().getName().equals(ADDON+"skill.BloodBladeSkill");
    }
    private static double healthCost(Mob a){
        var p=Addon.PROVIDER;
        if(p==null)return -1;
        try{return p.enabled.get()&&p.health.get()==1&&p.damage.get()==10&&p.speed.get()==VELOCITY
            ? Boolean.TRUE.equals(p.bound.invoke(null,a))?0:p.health.get():-1;
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ex){return -1;}
    }
    private static boolean actor(Mob a){
        if(!on()||a==null||!a.getClass().getName().equals(ADDON+"entity.BloodWispEntity")
            ||!WISP.equals(BuiltInRegistries.ENTITY_TYPE.getKey(a.getType()))||!(a.level() instanceof ServerLevel l)
            ||!l.getServer().isSameThread()||l.getEntity(a.getUUID())!=a||Addon.PROVIDER==null
            ||!OfflinePackProjectileProfile.matches()||Settings.blocked.contains(WISP.toString())||Combat.operatorDisabled(a)
            ||!a.isAlive()||a.isRemoved()||a.isNoAi()||a.isSleeping()||a.isPassenger()||a.isVehicle()||a.isUsingItem()||a.isShiftKeyDown()
            ||a.hasCustomName()||StockCastOwnership.blocksAci(a)||!NativeOwnership.confirmedUnowned(a)||SerpentLance.summoned(a)
            ||a.getAttributeValue(TensuraAttributes.WARP_SHOT)!=0)return false;
        var ex=TensuraStorages.getExistenceFrom(a);
        return ex!=null&&ex.getPermanentOwner()==null&&ex.getTemporaryOwner()==null&&ex.getHarvestTick()<=0&&ex.getHarvestGiftTick()<=0;
    }
    private static boolean live(Mob a,Mob t,ManasSkillInstance i,boolean launch){
        if(!actor(a)||t==null||!shape(i)||a.level()!=t.level()||a.getTarget()!=t
            ||!ResourceLocation.DEFAULT_NAMESPACE.equals(BuiltInRegistries.ENTITY_TYPE.getKey(t.getType()).getNamespace())
            ||!VerifiedLanes.fieldOpponent(a,t)||!NativeOwnership.confirmedUnowned(t)||SerpentLance.summoned(t)||t.isInvulnerable()
            ||i.isTemporarySkill()||i.shouldRemove()||i.isToggled()||i.getMastery()<0||i.isMastered(a))return false;
        var l=(ServerLevel)a.level();double range=a.position().subtract(t.position()).horizontalDistanceSqr();
        var start=a.getEyePosition();var end=t.getEyePosition();
        var x=TensuraStorages.getExistenceFrom(t);var store=SkillAPI.getSkillsFrom(a);
        return l.getEntity(t.getUUID())==t&&x!=null&&x.getPermanentOwner()==null&&x.getTemporaryOwner()==null
            &&(launch?range>=MIN*MIN&&range<=MAX*MAX:range>=16.5*16.5&&range<=22*22)
            &&Math.abs(start.y-end.y)<=2.5&&store!=null&&store.getSkill(ID).orElse(null)==i&&DirectVoiceCannon.loaded(l,start,end)
            &&DirectVoiceCannon.clear(l,a,start,end)&&a.hasLineOfSight(t)
            &&l.players().stream().noneMatch(p->new AABB(start,end).inflate(8).intersects(p.getBoundingBox()));
    }
    private static boolean ready(Mob a,Mob t,ManasSkillInstance i,double cost){
        return live(a,t,i,true)&&healthCost(a)==cost&&cost>=0&&a.getHealth()>cost&&a.getAbsorptionAmount()==0
            &&!i.onCoolDown(0)&&i.canInteractSkill(a)&&i.canActivateSkill(a,0)
            &&i.getSkill() instanceof TensuraSkill nativeSkill&&nativeSkill.getMagiculeCost(a,i,0)==0&&nativeSkill.getAuraCost(a,i,0)==0;
    }
    static void tick(EntityTickEvent.Post e){
        if(!on()||!(e.getEntity() instanceof Mob a)||!WISP.equals(BuiltInRegistries.ENTITY_TYPE.getKey(a.getType()))
            ||!(a.level() instanceof ServerLevel l)||a.tickCount<5||a.tickCount%10!=0||PRESS.get()!=null
            ||l.getGameTime()-LAST.getOrDefault(a,-RETRY*2L)<RETRY||!(a.getTarget() instanceof Mob t)||Combat.progressionBusy(a)
            ||!actor(a))return;
        var storage=SkillAPI.getSkillsFrom(a); if(storage==null||!storage.getHeldSkills().isEmpty())return;
        var i=storage.getSkill(ID).orElse(null); double cost=healthCost(a);
        if(!ready(a,t,i,cost))return;
        var dir=aim(a,t); if(dir==null||!path(a,t,dir))return;
        var slot=NativeSlot.choose(a,i,0,true);
        // Ascension uses the input key as the projectile mode, even though the skill itself is mode 0.
        if(slot==null||slot.index()!=0)return;
        var f=new Attempt(a,t,i,cost,dir);
        float yaw=a.getYRot(),pitch=a.getXRot(),head=a.getYHeadRot();
        a.lookAt(EntityAnchorArgument.Anchor.EYES,a.getEyePosition().add(dir));
        a.setYHeadRot(a.getYRot());
        float castYaw=a.getYRot(),castPitch=a.getXRot(),castHead=a.getYHeadRot();
        LAST.put(a,l.getGameTime());
        PRESS.set(f);
        try{
            slot.perform(a,i,0,()->ready(a,t,i,cost)&&storage.startHoldSkill(i,0,0));
        }finally{
            PRESS.remove();
            if(a.getYRot()==castYaw&&a.getXRot()==castPitch&&a.getYHeadRot()==castHead){
                a.setYRot(yaw);a.setXRot(pitch);a.setYHeadRot(head);
            }
            var it=storage.getHeldSkills().iterator();
            while(it.hasNext()){
                var h=it.next();if(!h.matches(i.getSkill(),0,0))continue;
                it.remove();i.getSkill().removeAttributeModifiers(i,a,0);
            }
        }
    }
    private static Vec3 aim(Mob a,Mob t){
        var v=t.getBoundingBox().getCenter().subtract(a.getEyePosition()); double flat=v.horizontalDistance();
        if(flat<MIN-.25||flat>MAX||Math.abs(v.y)>2.5)return null;
        Vec3 best=null;double error=.10;
        for(double deg=-10;deg<=16;deg+=.20){
            double r=Math.toRadians(deg),s=Math.sin(r),c=Math.cos(r),n=(flat/c-1)/VELOCITY;
            int step=(int)n;
            double fall=GRAVITY*(step*(step-1)*.5+step*(n-step));
            double err=Math.abs((1+VELOCITY*n)*s-fall-v.y);
            if(err<error){error=err;best=new Vec3(c*v.x/flat,s,c*v.z/flat);}
        }
        return best;
    }
    private static boolean path(Mob a,Mob t,Vec3 dir){
        var l=(ServerLevel)a.level();var center=a.getEyePosition().add(dir);var delta=dir.scale(VELOCITY);
        for(int n=0;n<LEASE-1;n++){
            if(!sweep(l,a,a,t,center,delta))return false;
            if(t.getBoundingBox().intersects(new AABB(center,center.add(delta)).inflate(.15)))return true;
            center=center.add(delta);delta=delta.add(0,-GRAVITY,0);
        }
        return false;
    }
    private static boolean sweep(ServerLevel l,Entity query,Mob a,Mob t,Vec3 center,Vec3 delta){
        var stop=center.add(delta).add(delta.normalize());
        if(!DirectVoiceCannon.loaded(l,center,stop)||!DirectVoiceCannon.clear(l,a,center,stop))return false;
        // Actual stock broad phase translates one block before expanding by the current velocity.
        // Include the starting volume, with a conservative extra margin for moving bystanders.
        return l.getEntities(query,new AABB(center,stop).inflate(.55),
            q->q!=a&&q!=t&&q.isAlive()&&(q instanceof LivingEntity||q.isPickable()||q.canBeCollidedWith())).isEmpty();
    }
    public static boolean enter(ManasSkillInstance i,LivingEntity a,int key,int mode){
        var f=PRESS.get();
        if(f==null||a!=f.a)return true;
        if(f.entered||f.i!=i||key!=0||mode!=0||!ready(f.a,f.t,i,f.cost)||!a.isAlive()
            ||a.getLookAngle().dot(f.dir)<.9999||!path(f.a,f.t,f.dir))return false;
        f.entered=true;return true;
    }
    public static boolean pay(LivingEntity a,DamageSource source,float amount,BooleanSupplier original){
        var f=PRESS.get();
        if(f==null||f.a!=a)return original.getAsBoolean();
        if(!f.entered||f.calledCost)return false;
        f.calledCost=true;
        if(amount!=f.cost||f.cost<=0||source!=a.level().damageSources().magic()||!ready(f.a,f.t,f.i,f.cost)||!path(f.a,f.t,f.dir)){
            if(a.invulnerableTime==0)a.invulnerableTime=f.invuln;
            return false;
        }
        float before=a.getHealth();
        boolean accepted=original.getAsBoolean();
        f.paid=accepted&&a.isAlive()&&a.getHealth()<before;
        if(!f.paid&&a.invulnerableTime==0)a.invulnerableTime=f.invuln;
        return accepted;
    }
    public static boolean commit(ManasSkillInstance i,LivingEntity a){
        var f=PRESS.get();
        if(f==null||f.a!=a)return true;
        if(!f.entered||f.committed||f.i!=i||f.cost>0&&!f.paid||f.cost==0&&f.calledCost
            ||healthCost(f.a)!=f.cost||!live(f.a,f.t,i,true)||a.getLookAngle().dot(f.dir)<.9999||!path(f.a,f.t,f.dir))return false;
        f.committed=true;return true;
    }
    public static boolean spawn(Level l,Entity e,LivingEntity actor,BooleanSupplier original){
        var f=PRESS.get();
        if(f==null||actor!=f.a)return original.getAsBoolean();
        if(!f.committed||f.offered||l!=f.a.level()||!(e instanceof WaterBladeProjectile p)||p.getOwner()!=f.a
            ||!payload(p,f.i)||!live(f.a,f.t,f.i,true)||p.getDeltaMovement().normalize().dot(f.dir)<.9999)return false;
        var level=(ServerLevel)l;
        if(!sweep(level,p,f.a,f.t,p.getBoundingBox().getCenter(),p.getDeltaMovement()))return false;
        f.offered=true;p.getPersistentData().putBoolean(MARK,true);
        LEASES.put(p,new Lease(f,l.getGameTime()+LEASE));
        boolean admitted=original.getAsBoolean();
        if(!admitted){LEASES.remove(p);p.discard();}
        return admitted;
    }
    private static boolean payload(WaterBladeProjectile p,ManasSkillInstance i){
        var copied=p.getSkill();
        return i!=null&&p.getClass().getName().equals(ADDON+"entity.BloodBladeProjectile")&&shape(copied)
            &&copied.getSkill()==i.getSkill()&&p.getMode()==0&&p.getApCost()==0&&p.getMpCost()==0
            &&p.getDamage()==10&&p.getSpeed()==VELOCITY&&p.getSecondaryDamage()==0&&p.getKnockForce()==0&&p.getBurnTicks()==0
            &&p.getArmorHurt()==0&&p.getMobEffect()==null&&p.getEffectRange()==0&&p.getHitRadius()==0&&p.getExplosionRadius()==0
            &&p.getLookDistance()<=0&&p.getDelayTick()==0&&p.getHomingTarget()==null&&!p.isPiercingBlock()&&!p.isPiercingEntity()&&!p.isNoGravity();
    }
    public static boolean marked(Entity e){return e.level() instanceof ServerLevel&&e.getPersistentData().getBoolean(MARK);}
    public static boolean flight(Entity e){
        if(!marked(e))return true;
        if(!(e instanceof WaterBladeProjectile p))return false;
        var f=LEASES.get(p);
        if(f==null||e.isRemoved()||e.isPassenger()||e.level().getGameTime()>=f.until)return false;
        var a=f.a.get();var t=f.t.get();var i=f.i.get();
        if(a==null||t==null||p.getOwner()!=a||e.level()!=a.level()||!payload(p,i)||!live(a,t,i,false))return false;
        var l=(ServerLevel)e.level();var delta=p.getDeltaMovement();
        return p.distanceToSqr(a)<=23*23&&delta.lengthSqr()>1&&delta.lengthSqr()<12
            &&DirectVoiceCannon.clear(l,a,p.position(),p.position().add(delta).add(delta.normalize()))
            &&sweep(l,p,a,t,p.getBoundingBox().getCenter(),delta);
    }
    public static boolean contact(Entity e,Entity target){
        if(!marked(e))return true;
        var f=LEASES.get(e);return f!=null&&f.t.get()==target&&flight(e);
    }
    public static void impact(Entity e,Entity target,Runnable original){
        if(!contact(e,target))return;
        var f=LEASES.get(e);if(f==null||f.impacting)return;
        f.impacting=true;
        try{original.run();}finally{LEASES.remove(e);e.discard();}
    }
    static void join(EntityJoinLevelEvent e){
        if(e.loadedFromDisk()&&marked(e.getEntity()))e.setCanceled(true);
    }
}
