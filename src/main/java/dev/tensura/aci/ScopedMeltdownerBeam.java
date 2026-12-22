package dev.tensura.aci;

import com.github.hvnbael.trnightmare.ability.skill.unique.MeltdownerSkill;
import com.github.hvnbael.trnightmare.ability.skill.unique.meltdowner.MeltdownerCards;
import com.github.hvnbael.trnightmare.config.ability.skill.MeltdownerConfig;
import dev.tensura.aci.mixin.ScopedNativePegasusContactFrame;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.ability.skill.Skill;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.damage.TensuraDamageTypes;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.util.EnergyHelper;
import io.github.manasmods.tensura.world.TensuraGameRules;
import java.util.*;
import java.util.function.*;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.level.*;
import net.minecraft.world.phys.*;

/** Genuine base, unmastered mode-zero ordinary Beam Press; the NPC has no stream or Player upgrades. */
public enum ScopedMeltdownerBeam implements AciApi.Adapter {
    INPUT;
    public static final String SKILL="com.github.hvnbael.trnightmare.ability.skill.unique.MeltdownerSkill",
        FAMILY="com.github.hvnbael.trnightmare.ability.skill.unique.meltdowner.Meltdowner",
        BEAMS=FAMILY+"Beams";
    public static final String LEVEL_FIVE="com.github.hvnbael.trnightmare.ability.skill.ultimate.MeltdownerLevel5Skill";
    private static final ResourceLocation EVOLVED=ResourceLocation.parse("trnightmare:meltdowner_level_5");
    static final ResourceLocation ID=ResourceLocation.parse("trnightmare:meltdowner");
    public interface Woven {}
    public interface ShotState{
        double range();double damage();int pierce();int penetration();float width();int mode();boolean melt();int fx();
    }
    private static final double COST=1200D,HEAT=12D,STOCK_RANGE=48D,RANGE=18D,DAMAGE=90D,HALF=45D,RAY=.6D;
    private static final int CD=1;
    private static final String AMBIG="trnightmare_ambiguous_hit", ARM="MeltdownerArmed", STREAM="MeltdownerStream",
        HEAT_KEY="MeltdownerHeat", LOCK="MeltdownerLock", GRAND="MeltdownerGrand", HALBERD="MeltdownerHalberd";
    private static final class Pin {static final boolean OK=VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()
        &&OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11);}
    private static final class Denied extends RuntimeException {Denied(){super(null,null,false,false);}}
    private static final class Input{
        final GoblinEntity a;final Warden t;final ManasSkillInstance i;final ServerLevel w;final int key;
        final CompoundTag persistent;final Tag prior;final long now;final double heat;
        boolean entered,paid,query,clipped,strike,finished,nativeMark,markOwned,foreignMark,observed;
        int marks,resets,hits,oldTimer;
        DamageSource raw;
        Input(GoblinEntity a,Warden t,ManasSkillInstance i,int key){
            this.a=a;this.t=t;this.i=i;this.key=key;w=(ServerLevel)a.level();now=w.getGameTime();
            persistent=t.getPersistentData();var item=persistent.get(AMBIG);prior=item==null?null:item.copy();heat=heat(i);
        }
    }
    private static final ThreadLocal<Input> INPUT_SCOPE=new ThreadLocal<>();
    static ScopedMeltdownerBeam adapter(ManasSkillInstance i){
        if(i!=null&&EVOLVED.equals(i.getSkillId()))
            return Settings.enabled&&Settings.verifiedDefaults&&Settings.scopedLevelFiveBeam&&Settings.nightmaresMagic&&
                !Settings.legacyNativeAdapters&&Pin.OK&&i.getModes()==5&&i.getSkill() instanceof Woven&&
                LEVEL_FIVE.equals(i.getSkill().getClass().getName())?INPUT:null;
        return Settings.enabled&&Settings.verifiedDefaults&&Settings.experimentalMeltdownerBeam&&Settings.nightmaresMagic
            &&!Settings.legacyNativeAdapters&&Pin.OK&&i!=null&&ID.equals(i.getSkillId())&&i.getModes()>0
            &&i.getSkill() instanceof MeltdownerSkill&&i.getSkill() instanceof Woven&&i.getSkill().getClass().getName().equals(SKILL)?INPUT:null;
    }
    private static boolean cfg(){
        var c=MeltdownerConfig.get();
        return c!=null&&c.beamRange==STOCK_RANGE&&c.beamDamage==DAMAGE&&c.beamPierce==6&&c.beamPenetration==3
            &&c.beamHeat==HEAT&&c.beamMagiculeCost==COST&&c.beamCooldownSeconds==CD&&c.meltBlocks&&c.meltMaxHardness==1.5D
            &&c.heatMax==100D&&c.heatScatterShare==.8D&&c.disintegrationShare==.5D;
    }
    private static double heat(ManasSkillInstance i){var b=i.getTag();return b==null?0D:b.getDouble(HEAT_KEY);}
    private static boolean quiet(GoblinEntity a,ManasSkillInstance i){
        var b=i.getTag();long now=a.level().getGameTime();
        return (b==null||b.getLong(LOCK)<=now&&b.getLong(GRAND)<=now&&b.getLong(HALBERD)<=now&&b.getInt(STREAM)==0)
            &&MeltdownerCards.cards(a).isEmpty();
    }
    private static boolean id(ServerLevel w,LivingEntity x){
        return !x.isRemoved()&&x.isAlive()&&x.level()==w&&w.getEntity(x.getUUID())==x&&w.getEntity(x.getId())==x;
    }
    private static boolean finite(Vec3 x){return x!=null&&Double.isFinite(x.x)&&Double.isFinite(x.y)&&Double.isFinite(x.z);}
    private static boolean loaded(ServerLevel w,AABB b){
        return b.minY>=w.getMinBuildHeight()&&b.maxY<w.getMaxBuildHeight()&&w.getWorldBorder().isWithinBounds(b)
            &&w.hasChunksAt(BlockPos.containing(b.minX,b.minY,b.minZ),BlockPos.containing(b.maxX,b.maxY,b.maxZ));
    }
    private static boolean tier(GoblinEntity a,ManasSkillInstance i){
        var b=SkillAPI.getSkillsFrom(a);
        if(b==null)return false;
        if(!EVOLVED.equals(i.getSkillId()))return !Settings.scopedLevelFiveBeam||b.getSkill(EVOLVED).isEmpty();
        // Press zero only. Do not enable player upgrades, lance selection or auxiliary shots.
        var tag=i.getTag();
        return b==i.getOwningStorage()&&b.getOwner()==a&&i.getParentSkill()==null&&
            !SpellcraftPriority.blocks(a)&&MeltdownerConfig.get().ultHeatMultiplier==1.5D&&
            (tag==null||tag.getInt("MeltdownerUpgrades")==0)&&
            i.getSkill() instanceof io.github.manasmods.tensura.ability.skill.Skill skill&&skill.canLearnSkill(i,a)&&
            skill.getMagiculeCost(a,i,0)==0D&&skill.getAuraCost(a,i,0)==0D;
    }
    private static boolean pair(GoblinEntity a,Warden t,ManasSkillInstance i,ServerLevel w){
        var b=SkillAPI.getSkillsFrom(a);
        return adapter(i)!=null&&cfg()&&w.getServer().isSameThread()&&!w.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)
            &&!TensuraGameRules.canSkillGrief(w)&&a.getClass()==GoblinEntity.class&&t.getClass()==Warden.class&&t.getType()==EntityType.WARDEN
            &&t.getMaxHealth()==500F&&id(w,a)&&id(w,t)&&a.getTarget()==t&&t.getTarget()==a&&a.canAttack(t)&&t.canTargetEntity(a)
            &&!a.isNoAi()&&!a.isBaby()&&!t.isNoAi()&&!a.isPassenger()&&!t.isPassenger()&&!a.isVehicle()&&!t.isVehicle()
            &&!a.isInLiquid()&&!t.isInLiquid()&&!a.isSleeping()&&!a.isUsingItem()&&!a.isShiftKeyDown()&&!t.isInvulnerable()&&t.isPickable()
            &&!a.isAlliedTo(t)&&!t.isAlliedTo(a)&&Combat.eligibleBaseDelayedAttack(a,t)&&Combat.ordinaryMovementMob(a)
            &&!StockCastOwnership.blocksAci(a)&&!StockCastOwnership.blocksAci(t)&&!NativeOrigins.changing(a)&&!NativeOrigins.changing(t)
            &&NativeOwnership.confirmedUnowned(a)&&NativeOwnership.confirmedUnowned(t)&&NativeOwnership.singleOwnerLane(a,t,null)
            &&!SerpentLance.summoned(a)&&!SerpentLance.summoned(t)&&w.players().stream().noneMatch(p->p.distanceToSqr(a)<64D*64D||p.distanceToSqr(t)<64D*64D)
            &&b!=null&&b.getSkill(i.getSkillId()).orElse(null)==i&&tier(a,i)&&!i.isTemporarySkill()&&!i.isSubInstance()&&!i.shouldRemove()&&!i.isToggled()
            &&i.canInteractSkill(a)&&quiet(a,i)&&a.distanceToSqr(t)<=RANGE*RANGE&&ScopedNuclearProtection.clear(t);
    }
    private static boolean funded(GoblinEntity a,ManasSkillInstance i){
        var ep=TensuraStorages.getExistenceFrom(a);var h=heat(i);double max=EnergyHelper.getMaxMagicule(a);
        double gain=a.getAttributeValue(TensuraAttributes.ABILITY_MASTERY_GAIN);
        return ep!=null&&!a.hasInfiniteMaterials()&&Double.isFinite(ep.getMagicule())&&Double.isFinite(ep.getAura())&&Double.isFinite(max)
            &&max>0D&&ep.getMagicule()>=COST+Math.max(1D,max*.1D)&&Double.isFinite(i.getMastery())&&i.getMastery()>=0D
            &&Double.isFinite(gain)&&gain>=0D&&i.getMastery()+gain<i.getMaxMastery()
            &&!i.isMastered(a)&&!i.onCoolDown(0)&&Double.isFinite(h)&&h>=0D&&h+HEAT<80D&&i.canActivateSkill(a,0);
    }
    private static boolean slot(Input f){
        var b=TensuraStorages.getAbilityFrom(f.a);return b!=null&&b.isAbilityInActivePreset(f.key,f.i.getSkill(),0);
    }
    private static Vec3 hand(GoblinEntity a,Vec3 direction){
        Vec3 right=direction.cross(new Vec3(0,1,0));
        right=right.lengthSqr()<1e-6?new Vec3(1,0,0):right.normalize();
        return a.getEyePosition().add(direction.scale(.7D)).add(right.scale(.3D)).subtract(0,.3D,0);
    }
    private static boolean shape(Input f,boolean turn){
        var a=f.a;var t=f.t;var w=f.w;
        if(!pair(a,t,f.i,w)||t.getHealth()<=DAMAGE||a.distanceToSqr(t)<4D||!a.hasLineOfSight(t)
            ||f.persistent.getLong(AMBIG)==f.now||!funded(a,f.i))return false;
        if(turn){a.lookAt(Anchor.EYES,t.getBoundingBox().getCenter());a.setYHeadRot(a.getYRot());}
        var dir=a.getViewVector(1F);var from=hand(a,dir);var end=from.add(dir.normalize().scale(STOCK_RANGE));
        if(!finite(from)||!finite(end)||!loaded(w,new AABB(from,end).inflate(RAY+1D)))return false;
        var trace=w.clip(new ClipContext(from,end,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,a));
        Vec3 stop=trace.getType()==HitResult.Type.MISS?end:trace.getLocation();
        if(!finite(stop)||t.getBoundingBox().inflate(RAY).clip(from,stop).isEmpty())return false;
        return w.getEntitiesOfClass(LivingEntity.class,new AABB(from,stop).inflate(RAY+1D),
            x->x!=a&&x!=t&&x.isAlive()&&!x.isSpectator()&&x.getBoundingBox().inflate(RAY).clip(from,stop).isPresent()).isEmpty();
    }
    private static Input flow(Mob a,LivingEntity t,ManasSkillInstance i,int key){
        return a instanceof GoblinEntity g&&t instanceof Warden n&&a.level() instanceof ServerLevel?new Input(g,n,i,key):null;
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        if(!(a instanceof GoblinEntity g)||!(a.getTarget() instanceof Warden t)||!(a.level() instanceof ServerLevel w))return false;
        return pair(g,t,i,w)&&funded(g,i)&&t.getHealth()>DAMAGE;
    }
    static boolean aim(Mob a,LivingEntity t,ManasSkillInstance i){var f=flow(a,t,i,-1);return f!=null&&shape(f,true);}
    public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    public int mode(){return 0;}
    public boolean pressed(){return true;}
    public int castTicks(Mob a,ManasSkillInstance i){return 0;}
    public double range(Mob a,ManasSkillInstance i){return RANGE;}
    public double priority(){return 75D;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return t==a.getTarget()&&candidate(a,i);}
    public double estimatedMagiculeCost(Mob a,LivingEntity t,ManasSkillInstance i,double ignored){return COST;}

    static boolean press(Mob a,LivingEntity t,ManasSkillInstance i,int key,BooleanSupplier stock){
        var f=flow(a,t,i,key);var b=SkillAPI.getSkillsFrom(a);
        if(INPUT_SCOPE.get()!=null||f==null||b==null||!b.getHeldSkills().isEmpty()||!slot(f)||!shape(f,true))return false;
        INPUT_SCOPE.set(f);
        try{
            boolean accepted=stock.getAsBoolean()&&f.entered&&f.paid&&f.query&&f.strike&&f.finished&&f.hits==2
                &&f.i.onCoolDown(0)&&f.i.getCoolDown(0)==CD&&heat(f.i)==f.heat+HEAT&&!f.i.isMastered(a)&&slot(f)
                &&b.getHeldSkills().isEmpty()&&f.i.getTag()!=null&&f.i.getTag().getBoolean(ARM)&&b.getSkill(i.getSkillId()).orElse(null)==f.i;
            if(accepted&&f.observed)Combat.projectileOutcome(a,t,i.getSkillId(),true);
            return accepted;
        }catch(Denied denied){return false;}finally{
            if(f.markOwned&&!f.foreignMark&&f.t.getPersistentData()==f.persistent&&f.persistent.getLong(AMBIG)==f.now){
                if(f.prior==null)f.persistent.remove(AMBIG);else f.persistent.put(AMBIG,f.prior);
            }
            INPUT_SCOPE.remove();
        }
    }
    public static boolean omitHold(LivingEntity actor,ManasSkill skill,int mode){
        var f=INPUT_SCOPE.get();return f!=null&&f.a==actor&&skill==f.i.getSkill()&&mode==0&&f.entered
            &&actor.level()==f.w&&slot(f);
    }
    public static void actualPress(ManasSkillInstance i,LivingEntity a,int key,int mode,Runnable stock){
        var f=INPUT_SCOPE.get();if(f==null||f.a!=a){stock.run();return;}
        if(f.entered||i!=f.i||key!=f.key||mode!=0||!slot(f)||!shape(f,false))throw new Denied();
        f.entered=true;stock.run();
    }
    public static boolean pay(LivingEntity a,double cost,BooleanSupplier stock){
        var f=INPUT_SCOPE.get();if(f==null||a!=f.a)return stock.getAsBoolean();
        if(!f.entered||f.paid||cost!=COST||!slot(f)||!shape(f,false))return false;
        var ep=TensuraStorages.getExistenceFrom(a);double mp=ep.getMagicule(),ap=ep.getAura();
        f.paid=stock.getAsBoolean()&&ep==TensuraStorages.getExistenceFrom(a)&&Math.abs(mp-ep.getMagicule()-COST)<1e-6&&ap==ep.getAura();
        return f.paid&&live(f);
    }
    private static boolean live(Input f){
        return f.entered&&f.paid&&f.w.getGameTime()==f.now&&slot(f)&&pair(f.a,f.t,f.i,f.w);
    }
    public static BlockHitResult clip(ServerLevel w,Supplier<BlockHitResult> stock,Skill s,ManasSkillInstance i,LivingEntity a,Vec3 from,Vec3 dir,Object shot,boolean cards){
        var f=INPUT_SCOPE.get();if(f==null||f.a!=a||f.i!=i)return stock.get();
        if(w!=f.w||s!=i.getSkill()||!live(f)||!shapeShot(shot,cards)||!from.equals(hand(f.a,f.a.getViewVector(1F)))||!finite(dir)
            ||dir.distanceToSqr(f.a.getViewVector(1F))>1e-9||!loaded(w,new AABB(from,from.add(dir.normalize().scale(STOCK_RANGE))).inflate(RAY+1D)))
            throw new Denied();
        f.clipped=true;return stock.get();
    }
    private static boolean shapeShot(Object shot,boolean cards){
        return cards&&shot instanceof ShotState s&&s.range()==STOCK_RANGE&&s.damage()==DAMAGE&&s.pierce()==6
            &&s.penetration()==3&&s.width()==1F&&s.mode()==0&&s.melt()&&s.fx()==0;
    }
    public static <T extends LivingEntity> List<T> roster(ServerLevel w,AABB box,List<T> stock,Skill s,ManasSkillInstance i,
                                                         LivingEntity a,Object shot,boolean cards){
        var f=INPUT_SCOPE.get();if(f==null||f.a!=a||f.i!=i)return stock;
        if(w!=f.w||s!=i.getSkill()||f.query||!f.clipped||!live(f)||!shapeShot(shot,cards)
            ||!loaded(w,box)||stock.size()!=1||stock.getFirst()!=f.t)throw new Denied();
        f.query=true;return stock;
    }
    public static boolean strike(Skill s,ManasSkillInstance i,LivingEntity a,LivingEntity t,double power,int mode,boolean wall,BooleanSupplier stock){
        var f=INPUT_SCOPE.get();if(f==null||f.a!=a||f.i!=i)return stock.getAsBoolean();
        if(f.strike||!f.query||!live(f)||s!=i.getSkill()||t!=f.t||power!=DAMAGE||mode!=0||wall)throw new Denied();
        f.strike=true;try{
            boolean out=stock.getAsBoolean();
            f.finished=f.hits==2&&f.resets==2&&f.marks==2;return out;
        }finally{f.raw=null;}
    }
    public static void mark(LivingEntity t,Runnable stock,ManasSkillInstance i,LivingEntity a,int m){
        var f=INPUT_SCOPE.get();if(f==null||a!=f.a||i!=f.i){stock.run();return;}
        if(!f.strike||f.finished||f.marks>=2||f.hits!=f.marks||t!=f.t||m!=0||!live(f)
            ||f.foreignMark||f.persistent!=t.getPersistentData())throw new Denied();
        f.marks++;f.nativeMark=true;
        try {stock.run();f.markOwned=true;}
        finally{f.nativeMark=false;}
    }
    public static void markEntry(LivingEntity t,Runnable stock){
        var f=INPUT_SCOPE.get();
        if(f!=null&&t==f.t&&!f.nativeMark)f.foreignMark=true;
        stock.run();
    }
    public static boolean reset(LivingEntity t,int ticks,ManasSkillInstance i,LivingEntity a,int m){
        var f=INPUT_SCOPE.get();if(f==null||a!=f.a||i!=f.i)return true;
        if(!f.strike||f.finished||f.marks!=f.resets+1||f.hits!=f.resets||ticks!=0
            ||t!=f.t||m!=0||!live(f)||f.foreignMark)throw new Denied();
        f.oldTimer=t.invulnerableTime;f.resets++;return true;
    }
    public static boolean hurt(LivingEntity t,DamageSource d,float power,BooleanSupplier stock,ManasSkillInstance i,LivingEntity a,int m){
        var f=INPUT_SCOPE.get();if(f==null||a!=f.a||i!=f.i)return stock.getAsBoolean();
        boolean accepted=false;
        try{
            if(!f.strike||f.finished||f.hits>=2||f.resets!=f.hits+1||t!=f.t||m!=0||power!=(float)HALF||!live(f)
                ||f.foreignMark||d.getEntity()!=a||d.getDirectEntity()!=a||!(d instanceof TensuraDamageSource td)
                ||td.tensura$getAbilityInstance()!=f.i||td.tensura$getAbilityMode()!=0
                ||!d.is(f.hits==0?TensuraDamageTypes.LIGHT_ELEMENTAL:TensuraDamageTypes.DISINTEGRATION))throw new Denied();
            f.hits++;f.raw=d;
            accepted=ScopedNativePegasusContactFrame.externalNonlethal(t,d,a,power,
                ()->f.raw==d&&INPUT_SCOPE.get()==f&&live(f)&&!f.foreignMark,stock);
            if(accepted)f.observed=true;
            return accepted;
        } finally {
            f.raw=null;
            if(!accepted&&t==f.t&&id(f.w,t)&&t.invulnerableTime==0&&f.resets>0)t.invulnerableTime=f.oldTimer;
        }
    }
    public static boolean blocked(DamageSource d){
        var f=INPUT_SCOPE.get();return f!=null&&d!=null&&f.raw==d&&!ScopedNuclearProtection.clear(f.t);
    }
}
