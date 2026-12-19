package dev.tensura.aci;

import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.ability.magic.Element;
import io.github.manasmods.tensura.ability.magic.spiritual.water.AcidRainMagic;
import io.github.manasmods.tensura.config.ability.magic.SpiritualMagicConfig;
import io.github.manasmods.tensura.entity.magic.barrier.AcidRainEntity;
import io.github.manasmods.tensura.entity.monster.AquaFrogEntity;
import io.github.manasmods.tensura.storage.TensuraStorages;
import java.lang.ref.WeakReference;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

/** One native, paid pulse with the original opponent, not a persistent or free rain ability. */
public final class AquaFrogRain {
    static final ResourceLocation ID=ResourceLocation.parse("tensura:acid_rain");
    private static final String MARK="aci_177_scoped_aqua_frog_rain",BARRIER="BarrierID";
    private static final int NATIVE_LIFE=220,HIT_TICK=20,LEASE_TICKS=23,ATTEMPT_GAP=240;
    private static final double REACH=4.75; // Stock Poison Spit begins at five blocks.
    private static final ThreadLocal<Frame> CURRENT=new ThreadLocal<>();
    private static final WeakHashMap<AcidRainEntity,Lease> LEASES=new WeakHashMap<>();
    private static final WeakHashMap<Mob,Long> LAST=new WeakHashMap<>();
    private record Tuning(int cast,float radius,float damage,double cost,int cooldown){}
    private static final class Frame {
        final Mob a,t;final ManasSkillInstance i;final Tuning v;final int tick;
        AcidRainEntity body;
        boolean entered,spawned,releasing,released;
        Frame(Mob a,Mob t,ManasSkillInstance i,Tuning v,int tick){this.a=a;this.t=t;this.i=i;this.v=v;this.tick=tick;}
    }
    private static final class Lease {
        final WeakReference<Mob> a,t; final WeakReference<ManasSkillInstance> i;
        final Tuning v;final Vec3 pos;final long expires; boolean delivering,spent;
        Lease(Frame f,Vec3 pos,long time){
            a=new WeakReference<>(f.a);t=new WeakReference<>(f.t);i=new WeakReference<>(f.i);
            v=f.v;this.pos=pos;expires=time+LEASE_TICKS;
        }
    }
    private static final class Reject extends RuntimeException{Reject(){super(null,null,false,false);}}
    static final AciApi.Adapter INPUT=new StandardCast.Profile(AciApi.Role.DAMAGE,0,69,false,false,
        (a,i)->REACH,(a,i,r)->a.getTarget(),(a,t,i)->t instanceof Mob foe&&ready(a,foe,i),t->null);

    static boolean shape(ManasSkillInstance i){
        return Settings.aquaFrogRain&&!Settings.legacyNativeAdapters&&i!=null&&ID.equals(i.getSkillId())
            &&i.getModes()==1&&i.getSkill().getClass()==AcidRainMagic.class;
    }
    static boolean candidate(Mob a,ManasSkillInstance i){return a.getTarget() instanceof Mob t&&ready(a,t,i);}
    private static Tuning tune(Mob a,ManasSkillInstance i){
        var c=ConfigRegistry.getConfig(SpiritualMagicConfig.class).AcidRain;var s=(AcidRainMagic)i.getSkill();
        int cast=s.getCastingTime(i,a);double cost=s.getMagiculeCost(a,i,0);
        return cast>=60&&cast<=100&&c.rainRadius>=6.75f&&c.rainRadius<=8&&c.rainDamage>0&&c.rainDamage<=45
            &&Double.isFinite(cost)&&cost>=100&&cost<=5000&&s.getAuraCost(a,i,0)==0&&c.cooldown>=2&&c.cooldown<=20
            ?new Tuning(cast,c.rainRadius,c.rainDamage,cost,c.cooldown):null;
    }
    private static boolean common(Mob a,Mob t,ManasSkillInstance i){
        if(!shape(i)||!Settings.enabled||!Settings.verifiedDefaults||!OfflinePackProjectileProfile.matches()
                ||a.getClass()!=AquaFrogEntity.class||!(a.level() instanceof ServerLevel l)||!l.getServer().isSameThread()
                ||a.isBaby()||a.isPassenger()||a.isVehicle()||a.isSleeping()||a.isUsingItem()||a.isShiftKeyDown()
                ||!supported(l,a)||!supported(l,t)||a.isInWaterOrBubble()||t.isInWaterOrBubble()||a.getTarget()!=t
                ||a.distanceToSqr(t)<6.25||a.distanceToSqr(t)>REACH*REACH||Math.abs(a.getY()-t.getY())>1
                ||!BuiltInRegistries.ENTITY_TYPE.getKey(t.getType()).getNamespace().equals("minecraft")
                ||!VerifiedLanes.fieldOpponent(a,t)||!Combat.eligibleBaseDelayedAttack(a,t)
                ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)
                ||SerpentLance.summoned(a)||SerpentLance.summoned(t)||i.shouldRemove()||i.isTemporarySkill()||i.isToggled()
                ||i.isMastered(a)||i.getMastery()<0||l.getEntity(a.getUUID())!=a||l.getEntity(t.getUUID())!=t
                ||l.players().stream().anyMatch(p->p.distanceToSqr(a)<324||p.distanceToSqr(t)<324)
                ||l.dimensionType().ultraWarm())return false;
        var book=SkillAPI.getSkillsFrom(a);var spirit=TensuraStorages.getSpiritFrom(a);
        var rank=spirit==null?null:spirit.getSpiritLevel(Element.WATER);var s=(AcidRainMagic)i.getSkill();
        return book!=null&&book.getSkill(ID).orElse(null)==i&&i.canInteractSkill(a)
            &&((AquaFrogEntity)a).getSpiritLevel().compareTo(s.getLevel())>=0
            &&(rank==null||rank.compareTo(s.getLevel())>=0);
    }
    private static boolean supported(ServerLevel l,Mob e){
        var p=BlockPos.containing(e.getX(),e.getY()-.75,e.getZ());
        return Math.abs(e.getY()-(p.getY()+1))<=.75&&l.hasChunkAt(p)&&l.getFluidState(p).isEmpty()
            &&l.getBlockState(p).isFaceSturdy(l,p,net.minecraft.core.Direction.UP);
    }
    private static boolean open(ServerLevel l,Mob a,Mob t,float r){
        int top=(int)Math.ceil(2*r)+1;
        for(int h=2;h<=top;h++){
            BlockPos p=a.blockPosition().above(h),q=t.blockPosition().above(h);
            if(!l.hasChunkAt(p)||!l.hasChunkAt(q)||!l.getBlockState(p).isAir()||!l.getBlockState(q).isAir()
                    ||!l.getFluidState(p).isEmpty()||!l.getFluidState(q).isEmpty())return false;
        }
        return true;
    }
    private static boolean ready(Mob a,Mob t,ManasSkillInstance i){
        if(!common(a,t,i)||i.onCoolDown(0)||!i.canActivateSkill(a,0)||i.getTag()!=null&&i.getTag().getInt(BARRIER)!=0
                ||a.level().getGameTime()-LAST.getOrDefault(a,-1000L)<ATTEMPT_GAP)return false;
        var v=tune(a,i);var ex=TensuraStorages.getExistenceFrom(a);
        double max=a.getAttributeValue(io.github.manasmods.tensura.registry.attribute.TensuraAttributes.MAX_MAGICULE);
        // A just-funded native attempt spends down to zero, disabling the caster before the pulse.
        // Keep a reserve without modifying either debit or cooldown.
        return v!=null&&ex!=null&&Double.isFinite(max)&&max>0&&Double.isFinite(ex.getMagicule())
            &&ex.getMagicule()>=v.cost+.1*max&&open((ServerLevel)a.level(),a,t,v.radius);
    }
    static boolean pulse(Mob a,Mob t,ManasSkillInstance i,int tick,BooleanSupplier held,Runnable release){
        if(CURRENT.get()!=null||!ready(a,t,i))return false;
        var v=tune(a,i);if(v==null||tick<0||tick>v.cast)return false;
        var f=new Frame(a,t,i,v,tick);CURRENT.set(f);
        try{
            boolean keep=held.getAsBoolean();
            if(tick<v.cast)return keep&&f.entered;
            if(f.body!=null){
                f.releasing=true;release.run();
                if(!f.spawned||!f.released||i.getCoolDown(0)!=v.cooldown||f.body.isFollowOwner())throw new Reject();
            }
            return false;
        }catch(Reject declined){
            if(f.body!=null&&!f.body.isRemoved())f.body.discard();
            return false;
        }finally{
            if(tick==v.cast)LAST.put(a,a.level().getGameTime());
            if(f.body!=null){
                var tag=i.getTag();
                if(tag!=null&&tag.getInt(BARRIER)==f.body.getId()){tag.remove(BARRIER);i.markDirty();}
                if(!f.released&&!f.body.isRemoved())f.body.discard();
            }
            CURRENT.remove();
        }
    }
    public static boolean enterHeld(LivingEntity a,ManasSkillInstance i,int tick,int mode){
        var f=CURRENT.get(); if(f==null||f.a!=a)return !Combat.rainBusy(a);
        if(f.entered||f.i!=i||f.tick!=tick||mode!=0||!ready(f.a,f.t,i))return false;
        f.entered=true;return true;
    }
    public static boolean enterRelease(LivingEntity a,ManasSkillInstance i,int mode){
        var f=CURRENT.get();if(f==null||f.a!=a)return !Combat.rainBusy(a);
        if(!f.releasing||f.released||f.i!=i||f.body==null||mode!=0||i.getTag()==null
                ||i.getTag().getInt(BARRIER)!=f.body.getId())return false;
        f.released=true;return true;
    }
    public static boolean spawn(Level l,Entity e,LivingEntity source,ManasSkillInstance i,BooleanSupplier old){
        var f=CURRENT.get();if(f==null||f.a!=source)return old.getAsBoolean();
        if(!f.entered||f.tick!=f.v.cast||f.body!=null||f.i!=i||!common(f.a,f.t,i)
                ||!f.v.equals(tune(f.a,i))||!open((ServerLevel)l,f.a,f.t,f.v.radius)
                ||e.getClass()!=AcidRainEntity.class||l!=source.level()||!(e instanceof AcidRainEntity rain)
                ||rain.getOwner()!=source||rain.getMode()!=0||!carrier(rain,i)||rain.getSize()!=f.v.radius
                ||rain.getDamage()!=f.v.damage||rain.getMpCost()!=f.v.cost||rain.getLife()!=NATIVE_LIFE
                ||rain.getTickEachHit()!=HIT_TICK||rain.shouldCreateParts()||rain.blockBuilding()||!rain.canWalkThrough()
                ||rain.getAge()!=0||!rain.position().equals(source.position().add(0,2*f.v.radius,0)))throw new Reject();
        f.body=rain;
        e.getPersistentData().putBoolean(MARK,true);
        LEASES.put(rain,new Lease(f,e.position(),l.getGameTime()));
        f.spawned=old.getAsBoolean();
        return f.spawned;
    }
    private static boolean carrier(AcidRainEntity r,ManasSkillInstance i){
        var carried=r.getSkill();
        return i!=null&&carried!=null&&carried.getSkill()==i.getSkill()&&ID.equals(carried.getSkillId())&&r.getTarget()==null;
    }
    public static boolean marked(Entity e){return e.level() instanceof ServerLevel&&e.getPersistentData().getBoolean(MARK);}
    public static boolean valid(AcidRainEntity rain){
        if(!marked(rain))return true;
        var x=LEASES.get(rain);
        if(x==null||x.spent||rain.level().getGameTime()>=x.expires||rain.isFollowOwner()||rain.getTickEachHit()!=HIT_TICK
                ||rain.getMode()!=0||rain.getSize()!=x.v.radius||rain.getDamage()!=x.v.damage||!rain.position().equals(x.pos))return false;
        var a=x.a.get();var t=x.t.get();var learned=x.i.get();
        return a!=null&&t!=null&&rain.getOwner()==a&&carrier(rain,learned)&&common(a,t,learned)&&open((ServerLevel)a.level(),a,t,x.v.radius)
            &&t.position().distanceToSqr(new Vec3(x.pos.x,a.getY(),x.pos.z))<=REACH*REACH;
    }
    public static boolean hit(AcidRainEntity rain,Entity e){
        if(!marked(rain))return true;
        var x=LEASES.get(rain);return x!=null&&x.t.get()==e&&rain.getAge()==HIT_TICK&&valid(rain);
    }
    public static void effect(AcidRainEntity rain,LivingEntity e,Runnable old){
        if(!marked(rain)){old.run();return;}
        if(!hit(rain,e))return;
        var x=LEASES.get(rain);if(x==null||x.delivering)return;
        x.delivering=true;
        try{old.run();}
        finally{x.spent=true;rain.discard();}
    }
    static void join(EntityJoinLevelEvent e){if(e.loadedFromDisk()&&e.getEntity() instanceof AcidRainEntity&&marked(e.getEntity()))e.setCanceled(true);}
    private AquaFrogRain(){}
}
