package dev.tensura.aci;

import dev.tensura.aci.mixin.ScopedCoreRadialConfigs;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.magic.Magic;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.damage.TensuraDamageTypes;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.EnergyHelper;
import io.github.manasmods.tensura.util.ObjectSelectionHelper;
import java.util.List;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;

/** Shared synchronous native release. Source-only, intentionally no new skill grants or aura accounting. */
public enum ScopedCoreRadial implements AciApi.Adapter {
    DARK("darkness","spiritual.darkness.DarknessMagic",40,100,0,7.5),
    BLADE("aerial_blade","spiritual.wind.AerialBladeMagic",100,35000,10,3),
    FLARE("solar_flare","spiritual.light.SolarFlareMagic",120,35000,20,12),
    CONFUSION("confusion","aspectual.illusion.ConfusionMagic",100,2000,0,9);
    public interface DarkRelease {}
    public interface DarkEffect {}
    public static final String PREFIX="io.github.manasmods.tensura.ability.magic.";
    final ResourceLocation id;final String type;final int cast,cooldown;final double cost,range;
    ScopedCoreRadial(String id,String type,int cast,double cost,int cooldown,double range){
        this.id=ResourceLocation.parse("tensura:"+id);this.type=PREFIX+type;this.cast=cast;this.cost=cost;this.cooldown=cooldown;this.range=range;
    }
    private static final class Profile {
        static final boolean EXACT=OfflinePackProjectileProfile.matches()
            ||OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11);
    }
    private static final class Frame{
        final ScopedCoreRadial lane;final Mob actor,foe;final ManasSkillInstance skill;final ServerLevel world;final int slot;
        boolean paid,paying,damage,push,landed;int effects,scans;
        Frame(ScopedCoreRadial lane,Mob a,Mob t,ManasSkillInstance i,int slot){
            this.lane=lane;actor=a;foe=t;skill=i;this.slot=slot;world=(ServerLevel)a.level();
        }
    }
    private static final ThreadLocal<Frame> ACTIVE=new ThreadLocal<>();
    private static final WeakHashMap<Mob,Long> RETRY=new WeakHashMap<>();
    static ScopedCoreRadial adapter(ManasSkillInstance i){
        if(i==null||!Settings.enabled||!Settings.verifiedDefaults||(!Settings.scopedCoreRadial&&!Settings.scopedSpiritDarkness)||Settings.legacyNativeAdapters
            ||!Profile.EXACT||!StockCastOwnership.pinnedPair()||i.getModes()!=1)return null;
        for(var r:values())if(r.id.equals(i.getSkillId())&&i.getSkill().getClass().getName().equals(r.type)){
            if(r==DARK)return Settings.scopedSpiritDarkness&&i.getSkill() instanceof DarkRelease&&
                    i.getSkill() instanceof DarkEffect&&VerifiedLanes.pinnedCore()?r:null;
            return Settings.scopedCoreRadial?r:null;
        }
        return null;
    }
    private boolean pinned(){
        return switch(this){
            case DARK -> {var q=ScopedCoreRadialConfigs.Dark.aci$config();
                yield q.castTime==40&&q.magiculeCost==100D&&q.radius==7.5D&&q.darknessDuration==1800&&q.darknessLevel==5;}
            case BLADE -> {var q=ScopedCoreRadialConfigs.Aerial.aci$config();
                yield q.castTime==100&&q.magiculeCost==35000&&q.range==3&&q.damage==200&&q.cooldown==10;}
            case FLARE -> {var q=ScopedCoreRadialConfigs.Flare.aci$config();
                yield q.castTime==120&&q.magiculeCost==35000&&q.radius==15&&q.flareDamage==200&&q.flareDuration==300
                    &&q.flareBlindness==2&&q.flareNausea==1&&q.flareSlowness==1&&q.cooldown==20;}
            case CONFUSION -> {var q=ScopedCoreRadialConfigs.Confuse.aci$config();
                yield q.castTime==100&&q.magiculeCost==2000&&q.radius==10&&q.confusionDuration==300
                    &&q.confusionLevel==1&&q.confusionMaxLevel==3&&q.bypassEP==1.5;}
        };
    }
    private static boolean nearChunks(ServerLevel w,Mob a,Mob t,double radius){
        return w.hasChunksAt(BlockPos.containing(a.getX()-radius,a.getY()-radius,a.getZ()-radius),
            BlockPos.containing(a.getX()+radius,a.getY()+radius,a.getZ()+radius))
            &&w.getWorldBorder().isWithinBounds(new AABB(a.position(),t.position()).inflate(radius));
    }
    private static boolean live(ScopedCoreRadial r,Mob a,Mob t,ManasSkillInstance i){
        if(r==null||adapter(i)!=r||!r.pinned()||t.getClass()!=Zombie.class
            ||(a.getClass()!=GoblinEntity.class&&(r==DARK?!VerifiedLanes.fieldResponseFighter(a,t):!VerifiedLanes.fieldInput(a,t,i)))
            ||(r==DARK&&(StockCastOwnership.blocksAci(t)||SpellcraftPriority.blocks(a)||a.hasInfiniteMaterials()
                ||i.getParentSkill()!=null||!Double.isFinite(i.getMastery())||i.getOwningStorage()!=SkillAPI.getSkillsFrom(a)))
            ||!(a.level() instanceof ServerLevel w)||t.level()!=w||!w.getServer().isSameThread()
            ||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t||a.getTarget()!=t||t.getTarget()!=a
            ||!a.isAlive()||!t.isAlive()||a.isRemoved()||t.isRemoved()||a.isBaby()||t.isBaby()||t.isNoAi()
            ||t.isInvulnerable()||!t.isPickable()||a.isPassenger()||a.isVehicle()||t.isPassenger()||t.isVehicle()
            ||a.isSleeping()||a.isShiftKeyDown()||a.isUsingItem()||NativeOrigins.changing(a)
            ||!Combat.eligibleBaseDelayedAttack(a,t)||!a.hasLineOfSight(t)||StockCastOwnership.blocksAci(a)
            ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)||!NativeOwnership.singleOwnerLane(a,t,null)
            ||SerpentLance.summoned(a)||SerpentLance.summoned(t)||a.distanceToSqr(t)>r.range*r.range
            ||w.getNearestPlayer(a,64)!=null||w.getNearestPlayer(t,64)!=null
            ||i.isTemporarySkill()||i.shouldRemove()||i.isSubInstance()||i.getMastery()<0||i.isToggled()||i.isMastered(a)
            ||!i.canInteractSkill(a)||!nearChunks(w,a,t,r==FLARE?17:r==BLADE?7:12))return false;
        if(i.getSkill() instanceof io.github.manasmods.tensura.ability.magic.spiritual.SpiritualMagic spell){
            var spirit=TensuraStorages.getSpiritFrom(a);
            var grade=spirit==null?null:spirit.getSpiritLevel(spell.getElemental());
            if(grade==null||grade.compareTo(spell.getLevel())<0)return false;
        }
        var s=SkillAPI.getSkillsFrom(a);return s!=null&&s.getSkill(i.getSkillId()).orElse(null)==i;
    }
    private static boolean useful(ScopedCoreRadial r,Mob a,Mob t){
        return switch(r){
            case DARK -> !t.hasEffect(MobEffects.DARKNESS)&&a.getBoundingBox().inflate(r.range).intersects(t.getBoundingBox())
                &&a.level().getEntitiesOfClass(LivingEntity.class,a.getBoundingBox().inflate(r.range+1),e->e!=a&&e!=t&&e.isAlive()).isEmpty();
            case BLADE -> a.onGround()&&t.onGround()&&!t.isInLiquid()&&a.getBoundingBox().inflate(3).intersects(t.getBoundingBox());
            case FLARE -> a.getBoundingBox().inflate(15).intersects(t.getBoundingBox())&&!t.hasEffect(TensuraMobEffects.getReference(TensuraMobEffects.FLASHED_BLINDNESS));
            case CONFUSION -> {
                var attr=a.getAttribute(TensuraAttributes.ILLUSION_BOOST);
                var factor=attr==null?1:attr.getValue();double ap=EnergyHelper.getMaxEP(a),tp=EnergyHelper.getMaxEP(t);
                yield t.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED)!=null
                    &&a.getBoundingBox().inflate(10).intersects(t.getBoundingBox())&&ap>0&&tp>0&&Double.isFinite(ap)&&Double.isFinite(tp)
                    &&tp/ap<=1.5&&Double.isFinite(factor)&&factor>=.25&&factor<=2
                    &&!t.hasEffect(TensuraMobEffects.getReference(TensuraMobEffects.CONFUSION));
            }
        };
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        var r=adapter(i);
        if(r==null||!(a.getTarget() instanceof Mob t)||!live(r,a,t,i)||!useful(r,a,t)||i.onCoolDown(0)||!i.canActivateSkill(a,0)
            ||!(i.getSkill() instanceof Magic m)||m.getCastingTime(i,a)!=r.cast||m.getMagiculeCost(a,i,0)!=r.cost||m.getAuraCost(a,i,0)!=0
            ||a.level().getGameTime()<RETRY.getOrDefault(a,0L))return false;
        var ep=TensuraStorages.getExistenceFrom(a);double max=a.getAttributeValue(TensuraAttributes.MAX_MAGICULE);
        return ep!=null&&Double.isFinite(max)&&max>0&&Double.isFinite(ep.getMagicule())&&ep.getMagicule()>=r.cost+Math.max(1,max*.1);
    }
    @Override public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    @Override public int mode(){return 0;}
    @Override public double priority(){return 73;}
    @Override public double range(Mob a,ManasSkillInstance i){return range;}
    @Override public int castTicks(Mob a,ManasSkillInstance i){return cast;}
    @Override public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    @Override public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return t==a.getTarget()&&candidate(a,i);}
    static boolean aim(Mob a,LivingEntity t,ManasSkillInstance i){
        if(a.getTarget()!=t||!candidate(a,i))return false;
        a.lookAt(Anchor.EYES,t.getBoundingBox().getCenter());a.setYHeadRot(a.getYRot());
        return adapter(i)!=BLADE||ObjectSelectionHelper.getPlayerPOVHitResult(a.level(),a,ClipContext.Fluid.NONE,3).getType()==HitResult.Type.MISS;
    }
    private static boolean owns(Frame f){
        var s=TensuraStorages.getAbilityFrom(f.actor);
        return live(f.lane,f.actor,f.foe,f.skill)&&s!=null&&s.isAbilityInActivePreset(f.slot,f.skill.getSkill(),0);
    }
    static boolean release(Mob a,LivingEntity t,ManasSkillInstance i,int slot,Runnable original){
        if(ACTIVE.get()!=null||!(t instanceof Mob foe)||!aim(a,t,i))return false;
        var f=new Frame(adapter(i),a,foe,i,slot);if(!owns(f))return false;
        ACTIVE.set(f);
        try{original.run();return f.paid&&((f.lane==CONFUSION||f.lane==DARK)?f.landed:f.damage&&i.onCoolDown(0));}
        finally{
            ACTIVE.remove();
            if(f.paid)RETRY.put(a,f.world.getGameTime()+Math.max(100,20L*f.lane.cooldown));
        }
    }
    public static boolean debit(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier actual){
        var f=ACTIVE.get();if(f==null||a!=f.actor)return actual.getAsBoolean();
        if(i!=f.skill||mode!=0||f.paid||f.paying||!owns(f)||!aim(f.actor,f.foe,i))return true;
        f.paying=true;try{boolean miss=actual.getAsBoolean();f.paid=!miss;return miss;}finally{f.paying=false;}
    }
    private static boolean write(Frame f,LivingEntity t){
        return f.paid&&t==f.foe&&owns(f);
    }
    public static <E extends Entity> List<E> targets(Level level,AABB bounds,LivingEntity actor,Supplier<List<E>> actual){
        var f=ACTIVE.get();if(f==null||f.actor!=actor)return actual.get();
        if(level!=f.world||!write(f,f.foe)||!bounds.intersects(f.foe.getBoundingBox())
            ||++f.scans>(f.lane==BLADE?2:1))return List.of();
        return actual.get().stream().filter(e->e==f.foe).toList();
    }
    public static boolean move(LivingEntity t,Vec3 delta,LivingEntity m){
        var f=ACTIVE.get();if(f==null||m!=f.actor)return true;
        return f.lane==BLADE&&!f.push&&write(f,t)&&delta!=null&&Double.isFinite(delta.lengthSqr())
            &&delta.lengthSqr()<=4.00001&&(f.push=true);
    }
    public static boolean hurt(LivingEntity t,DamageSource d,float n,LivingEntity m,BooleanSupplier actual){
        var f=ACTIVE.get();if(f==null||m!=f.actor)return actual.getAsBoolean();
        if(f.lane==DARK||f.lane==CONFUSION||f.damage||!write(f,t)||d.getEntity()!=m||n!=200f||!(d instanceof TensuraDamageSource s)
            ||s.tensura$getAbilityInstance()!=f.skill||s.tensura$getAbilityMode()!=0
            ||!d.is(f.lane==BLADE?TensuraDamageTypes.WIND_ELEMENTAL:TensuraDamageTypes.LIGHT_ELEMENTAL))return false;
        f.damage=true;return actual.getAsBoolean();
    }
    public static boolean effect(LivingEntity t,MobEffectInstance e,LivingEntity m,BooleanSupplier actual){
        var f=ACTIVE.get();if(f==null||m!=f.actor)return actual.getAsBoolean();
        if(!write(f,t)||t.hasEffect(e.getEffect()))return false;
        if(f.lane==DARK){
            if(f.scans!=1||f.effects!=0||!e.is(MobEffects.DARKNESS)||e.getDuration()!=1800||
                e.getAmplifier()!=4||!useful(DARK,f.actor,f.foe))return false;
            f.effects++;
            boolean ok=actual.getAsBoolean();
            var applied=t.getEffect(MobEffects.DARKNESS);
            f.landed=ok&&applied!=null&&applied.getDuration()==1800&&applied.getAmplifier()==4;
            return ok;
        }else if(f.lane==CONFUSION){
            if(f.effects!=0||!e.is(TensuraMobEffects.getReference(TensuraMobEffects.CONFUSION))
                ||e.getDuration()<75||e.getDuration()>600||e.getAmplifier()<0||e.getAmplifier()>2)return false;
        }else if(f.lane==FLARE){
            if(!f.damage||f.effects>=3||!(e.is(TensuraMobEffects.getReference(TensuraMobEffects.FLASHED_BLINDNESS))
                ||e.is(MobEffects.CONFUSION)||e.is(MobEffects.MOVEMENT_SLOWDOWN))||e.getAmplifier()!=255||e.getDuration()<0||e.getDuration()>1)return false;
        }else return false;
        f.effects++;boolean applied=actual.getAsBoolean();f.landed|=applied;return applied;
    }
}
