package dev.tensura.aci;

import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.SkillUtils;
import io.github.manasmods.tensura.ability.magic.Element;
import io.github.manasmods.tensura.ability.magic.spiritual.space.TeleportMagic;
import io.github.manasmods.tensura.config.ability.magic.SpiritualMagicConfig;
import io.github.manasmods.tensura.data.TensuraBlockTags;
import io.github.manasmods.tensura.entity.monster.WingedCatEntity;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.ObjectSelectionHelper;
import java.lang.ref.WeakReference;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

/** Defensive native Teleport for one naturally capable wild mob, away from a recent nonplayer aggressor. */
public final class WingedCatBlink implements AciApi.Adapter {
    static final WingedCatBlink INPUT=new WingedCatBlink();
    static final ResourceLocation ID=ResourceLocation.parse("tensura:teleport");
    private static final Map<Mob,Threat> THREATS=new WeakHashMap<>();
    private static final Map<Mob,Long> PAID=new WeakHashMap<>();
    private static final Map<Mob,Plan> PLANS=new WeakHashMap<>();
    private static final ThreadLocal<Frame> ACTIVE=new ThreadLocal<>();
    private record Threat(WeakReference<Mob> foe,long at){}
    private record Plan(WeakReference<Mob> foe,WeakReference<ManasSkillInstance> skill,Vec3 start,BlockPos feet,long expires){}
    private static final class Frame {
        final Mob actor, foe;final ManasSkillInstance skill;final Plan plan;
        boolean entered, debit, warp, moved;
        Frame(Mob a,Mob t,ManasSkillInstance i,Plan p){actor=a;foe=t;skill=i;plan=p;}
    }
    private WingedCatBlink(){}
    static boolean shape(ManasSkillInstance i){return Settings.wingedCatBlink&&i!=null&&ID.equals(i.getSkillId())
        &&i.getSkill().getClass()==TeleportMagic.class&&i.getModes()==1;}
    static void damaged(LivingDamageEvent.Post event){
        if(Settings.wingedCatBlink&&event.getNewDamage()>0&&event.getEntity() instanceof WingedCatEntity a
            &&a.getClass()==WingedCatEntity.class&&a.level() instanceof ServerLevel l
            &&event.getSource().getEntity() instanceof Mob hostile&&hostile==a.getTarget())
            THREATS.put(a,new Threat(new WeakReference<>(hostile),l.getGameTime()));
    }
    public AciApi.Role role(){return AciApi.Role.CONTROL;}
    public boolean defensive(){return true;}
    public int mode(){return 0;}
    public double priority(){return 94;}
    public double range(Mob a,ManasSkillInstance i){return 8;}
    public int castTicks(Mob a,ManasSkillInstance i){return ((TeleportMagic)i.getSkill()).getCastingTime(i,a);}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return t instanceof Mob foe&&candidate(a,foe,i,true);}
    public double estimatedMagiculeCost(Mob a,LivingEntity t,ManasSkillInstance i,double base){return t instanceof Mob foe?Math.max(base,cost(a,plannedFeet(a,foe,i))):Double.POSITIVE_INFINITY;}
    private static double cost(Mob a,BlockPos p){
        return p==null?Double.POSITIVE_INFINITY:150D+10D*Math.sqrt(a.distanceToSqr(p.getX(),p.getY(),p.getZ()));
    }
    static boolean candidate(Mob a,ManasSkillInstance i){return a!=null&&a.getTarget() instanceof Mob foe&&candidate(a,foe,i,true);}
    private static boolean base(Mob a,Mob t,ManasSkillInstance i){
        if(!shape(i)||!Settings.enabled||!Settings.verifiedDefaults||Settings.legacyNativeAdapters||!OfflinePackProjectileProfile.matches()
            ||a==null||t==null||a.getClass()!=WingedCatEntity.class||!(a.level() instanceof ServerLevel l)||!l.getServer().isSameThread()
            ||a.getTarget()!=t||!nearFloor(a)||a.isInWaterOrRain()||a.isBaby()||a.isPassenger()||a.isVehicle()||a.isSleeping()||a.isUsingItem()||a.isShiftKeyDown()
            ||a.getHealth()<=0||a.getHealth()>a.getMaxHealth()*.45F||a.distanceToSqr(t)<4||a.distanceToSqr(t)>64||!a.hasLineOfSight(t)
            ||!VerifiedLanes.fieldOpponent(a,t)||!Combat.eligibleBaseDelayedAttack(a,t)||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)
            ||SerpentLance.summoned(a)||SerpentLance.summoned(t)||SkillUtils.shouldCancelTeleportation(a)
            ||i.isTemporarySkill()||i.shouldRemove()||i.isToggled()||i.getMastery()<0||i.isMastered(a))return false;
        var threat=THREATS.get(a);
        if(threat==null||threat.foe.get()!=t||l.getGameTime()-threat.at>80||l.getGameTime()<threat.at)return false;
        var spell=(TeleportMagic)i.getSkill();var spirit=(WingedCatEntity)a;
        var s=TensuraStorages.getSpiritFrom(a);var grade=s==null?null:s.getSpiritLevel(Element.SPACE);var storage=SkillAPI.getSkillsFrom(a);
        var config=ConfigRegistry.getConfig(SpiritualMagicConfig.class).Teleport;
        return storage!=null&&storage.getSkill(ID).orElse(null)==i&&spirit.getElemental()==Element.SPACE
            &&spirit.getSpiritLevel().compareTo(spell.getLevel())>=0&&(grade==null||grade.compareTo(spell.getLevel())>=0)
            &&config.range==30&&config.magiculeCost==150&&config.magiculeCostBlock==10&&config.cooldown==20
            &&spell.getDefaultCastTime()==5&&spell.getAuraCost(a,i,0)==0;
    }
    private static boolean candidate(Mob a,Mob t,ManasSkillInstance i,boolean budget){
        if(!base(a,t,i))return false;
        var landing=plannedFeet(a,t,i);
        if(landing==null)return false;
        if(!budget)return true;
        var x=TensuraStorages.getExistenceFrom(a);double max=a.getAttributeValue(TensuraAttributes.MAX_MAGICULE);
        return a.level().getGameTime()-PAID.getOrDefault(a,-1000L)>=400&&!i.onCoolDown(0)&&i.canInteractSkill(a)&&i.canActivateSkill(a,0)&&x!=null&&Double.isFinite(max)
            &&x.getMagicule()>=cost(a,landing)+Math.max(1,max*.1);
    }
    private static boolean nearFloor(Mob a){
        if(!(a.level() instanceof ServerLevel l))return false;
        BlockPos floor=BlockPos.containing(a.getX(),a.getY()-.22D,a.getZ());
        return l.hasChunkAt(floor)&&l.getBlockState(floor).isFaceSturdy(l,floor,Direction.UP)
            &&l.getFluidState(floor).isEmpty()&&a.getY()>=floor.getY()+.985&&a.getY()<=floor.getY()+1.22;
    }
    private static Vec3 landing(BlockPos p){return new Vec3(p.getX()+.5,p.getY(),p.getZ()+.5);}
    private static Vec3 surface(BlockPos p){return landing(p).add(0,-.02,0);}
    private static BlockPos plannedFeet(Mob a,Mob foe,ManasSkillInstance i){
        if(!(a.level() instanceof ServerLevel l))return null;
        var old=PLANS.get(a);
        if(old!=null&&l.getGameTime()<=old.expires&&old.foe.get()==foe&&old.skill.get()==i){
            return a.distanceToSqr(old.start)<=1.44&&safe(a,foe,old.feet)?old.feet:null;
        }
        Vec3 across=a.position().subtract(foe.position()).multiply(1,0,1).normalize();
        Vec3 side=new Vec3(-across.z,0,across.x);
        for(int d:new int[]{5,6,4})for(int n:new int[]{0,-1,1}){
            var p=BlockPos.containing(a.position().add(across.scale(d)).add(side.scale(n)));
            if(safe(a,foe,p))return p;
        }
        return null;
    }
    private static boolean safe(Mob a,Mob foe,BlockPos p){
        if(!(a.level() instanceof ServerLevel l)||p.getY()!=a.blockPosition().getY()||!l.getWorldBorder().isWithinBounds(p))return false;
        var dest=landing(p);
        if(a.distanceToSqr(dest)<12.25||a.distanceToSqr(dest)>49||foe.distanceToSqr(dest)<a.distanceToSqr(foe)+16
            ||l.players().stream().anyMatch(x->x.distanceToSqr(dest)<256||x.distanceToSqr(a)<256)
            ||!l.hasChunksAt(p.offset(-1,-1,-1),p.offset(1,2,1)))return false;
        var below=l.getBlockState(p.below());
        if(!below.isFaceSturdy(l,p.below(),Direction.UP)||below.is(TensuraBlockTags.SKILL_NOT_TELEPORTABLE)||!l.getFluidState(p.below()).isEmpty())return false;
        for(int y=0;y<2;y++)if(!l.getBlockState(p.above(y)).isAir()||l.getBlockState(p.above(y)).is(TensuraBlockTags.SKILL_NOT_TELEPORTABLE))return false;
        AABB box=a.getBoundingBox().move(dest.subtract(a.position())).inflate(.06,0,.06);
        if(!l.noCollision(a,box)||!l.getEntities(a,box,e->e.isAlive()&&!e.isSpectator()).isEmpty())return false;
        var hit=l.clip(new ClipContext(a.getEyePosition(),surface(p),ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,a));
        return hit.getType()==HitResult.Type.BLOCK&&hit.getDirection()==Direction.UP&&hit.getBlockPos().equals(p.below());
    }
    static boolean aim(Mob a,LivingEntity t,ManasSkillInstance i){
        if(!(t instanceof Mob foe)||!candidate(a,foe,i,true))return false;
        var p=plannedFeet(a,foe,i);if(p==null)return false;
        a.lookAt(EntityAnchorArgument.Anchor.EYES,surface(p));a.setYHeadRot(a.getYRot());
        var hit=ObjectSelectionHelper.getPlayerPOVHitResult(a.level(),a,ClipContext.Fluid.NONE,30D);
        return matchingHit(p,hit);
    }
    private static boolean matchingHit(BlockPos p,BlockHitResult hit){
        return hit.getType()==HitResult.Type.BLOCK&&hit.getDirection()==Direction.UP&&hit.getBlockPos().equals(p.below());
    }
    static boolean press(Mob a,LivingEntity target,ManasSkillInstance i,BooleanSupplier original){
        if(!(target instanceof Mob m)||!aim(a,m,i))return false;
        var p=plannedFeet(a,m,i);if(p==null)return false;
        var hold=new Plan(new WeakReference<>(m),new WeakReference<>(i),a.position(),p,a.level().getGameTime()+16);
        PLANS.put(a,hold);boolean ok=false;
        try{ok=original.getAsBoolean();return ok;}
        finally{if(!ok)PLANS.remove(a,hold);}
    }
    static boolean release(Mob a,LivingEntity target,ManasSkillInstance i,Runnable original){
        if(ACTIVE.get()!=null||!(target instanceof Mob m)||!aim(a,m,i))return false;
        var p=PLANS.get(a);if(p==null||a.level().getGameTime()>p.expires||p.foe.get()!=m||p.skill.get()!=i)return false;
        var f=new Frame(a,m,i,p);ACTIVE.set(f);
        var storage=TensuraStorages.getExistenceFrom(a);double before=storage.getMagicule();
        try{original.run();return f.moved;}
        finally{
            if(f.debit&&before-storage.getMagicule()>.01)PAID.put(a,a.level().getGameTime());
            ACTIVE.remove();PLANS.remove(a,p);
        }
    }
    public static boolean claim(ManasSkillInstance i,LivingEntity a,int mode){
        var f=ACTIVE.get();if(f==null)return true;
        if(f.entered||f.actor!=a||f.skill!=i||mode!=0||!aim(f.actor,f.foe,f.skill))return false;
        f.entered=true;return true;
    }
    public static boolean scoped(){return ACTIVE.get()!=null;}
    public static BlockHitResult hit(Entity a,BlockHitResult nativeHit){
        var f=ACTIVE.get();
        if(f!=null&&(!f.entered||a!=f.actor||!matchingHit(f.plan.feet,nativeHit)||!safe(f.actor,f.foe,f.plan.feet)))throw new Declined();
        return nativeHit;
    }
    public static boolean mayDebit(LivingEntity a,ManasSkillInstance i,double aura,double mp){
        var f=ACTIVE.get();if(f==null)return true;
        if(!f.entered||f.debit||a!=f.actor||i!=f.skill||aura!=0||Math.abs(mp-cost(f.actor,f.plan.feet))>1e-8||!candidate(f.actor,f.foe,i,true))return false;
        f.debit=true;return true;
    }
    public static boolean nativeWarp(LivingEntity a,double x,double y,double z){
        var f=ACTIVE.get();if(f==null)return true;
        if(!f.debit||f.warp||a!=f.actor||!new Vec3(x,y,z).equals(landing(f.plan.feet))||!candidate(f.actor,f.foe,f.skill,false))return false;
        f.warp=true;return true;
    }
    public static boolean authorizeDestination(LivingEntity a,double x,double y,double z){
        var f=ACTIVE.get();if(f==null)return true;
        return f.warp&&!f.moved&&a==f.actor&&new Vec3(x,y,z).equals(landing(f.plan.feet))
            &&candidate(f.actor,f.foe,f.skill,false)&&safe(f.actor,f.foe,f.plan.feet);
    }
    public static void moved(LivingEntity a){
        var f=ACTIVE.get();if(f!=null&&f.warp&&a==f.actor&&a.position().distanceToSqr(landing(f.plan.feet))<.001)f.moved=true;
    }
    public static final class Declined extends RuntimeException {public Declined(){super(null,null,false,false);}}
}
