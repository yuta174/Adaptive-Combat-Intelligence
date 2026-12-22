package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.ability.SkillUtils;
import io.github.manasmods.tensura.ability.TensuraSkill;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.EnergyHelper;
import java.util.List;
import java.util.WeakHashMap;
import java.util.function.*;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;

/** First exact source-only Tenno routes: one defensive instant shift or scoped native Black Rod. */
public enum ScopedTennoPress implements AciApi.Adapter {
    SHIFT("heavenly_shift","HeavenlyShiftSkill"), BLACK("black_arrow","BlackArrowSkill");
    public static final String SKILL_PKG="com.github.b4ndithelps.tennogamenolife.ability.skill.extra.";
    public static final String ROD="com.github.b4ndithelps.tennogamenolife.entity.projectile.BlackRodProjectile";
    private static final String MARK="tensura_aci_tenno_black_rod";
    private final ResourceLocation id;private final String type;
    ScopedTennoPress(String id,String type){this.id=ResourceLocation.parse("tennogamenolife:"+id);this.type=type;}
    private static final ThreadLocal<Frame> ACTIVE=new ThreadLocal<>();
    private record Split(Entity rod,LivingEntity victim,DamageSource first,DamageSource second){}
    private static final ThreadLocal<Split> STRIKE=new ThreadLocal<>();
    private static final WeakHashMap<Projectile,Frame> RODS=new WeakHashMap<>();
    private static final WeakHashMap<Mob,Long> NEXT=new WeakHashMap<>();
    private static final class Frame {
        final ScopedTennoPress rule;final Mob actor,foe;final ManasSkillInstance skill;final ServerLevel world;final int key;final long time;
        boolean entered,attempted,paid,landed,attached,impact,exploded,fuseHit;Vec3 landing;Projectile rod;
        Frame(ScopedTennoPress rule,Mob a,Mob t,ManasSkillInstance i,int k){
            this.rule=rule;actor=a;foe=t;skill=i;key=k;world=(ServerLevel)a.level();time=world.getGameTime();
        }
    }
    static ScopedTennoPress adapter(ManasSkillInstance i){
        if(i==null||!Settings.scopedTennoPress||!Settings.enabled||!Settings.verifiedDefaults||Settings.legacyNativeAdapters
            ||!OfflinePackProjectileProfile.matches()||!StockCastOwnership.pinnedPair())return null;
        for(var a:values())if(a.id.equals(i.getSkillId())&&i.getSkill().getClass().getName().equals(SKILL_PKG+a.type)
            &&i.getModes()==(a==SHIFT?2:1))return a;
        return null;
    }
    private static boolean live(ScopedTennoPress s,Mob a,LivingEntity t,ManasSkillInstance i){
        if(s==null||adapter(i)!=s||(a.getClass()!=GoblinEntity.class&&(s!=BLACK||!VerifiedLanes.fieldInput(a,t,i)))||t==null||t.getClass()!=Zombie.class
            ||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()||t.level()!=w
            ||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t||a.getTarget()!=t||((Mob)t).getTarget()!=a||((Mob)t).isNoAi()
            ||!a.isAlive()||!t.isAlive()||a.isBaby()||t.isBaby()||t.isInvulnerable()||!t.isPickable()
            ||a.isPassenger()||a.isVehicle()||a.isSleeping()||a.isUsingItem()||a.isShiftKeyDown()
            ||StockCastOwnership.blocksAci(a)||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)
            ||!NativeOwnership.singleOwnerLane(a,t,null)||NativeOrigins.changing(a)||SerpentLance.summoned(a)||SerpentLance.summoned((Mob)t)
            ||w.getNearestPlayer(a,64)!=null||w.getNearestPlayer(t,64)!=null||!Combat.eligibleBaseDelayedAttack(a,t)
            ||!a.hasLineOfSight(t)||a.distanceToSqr(t)<(s==SHIFT?4:16)||a.distanceToSqr(t)>s.distance()*s.distance()
            ||i.isTemporarySkill()||i.isSubInstance()||i.shouldRemove()||i.isToggled()||i.getMastery()<0||i.isMastered(a)
            ||!i.canInteractSkill(a)||!(i.getSkill() instanceof TensuraSkill k)||k.getAuraCost(a,i,0)!=0
            ||k.getMagiculeCost(a,i,0)!=(s==SHIFT?500:2000))return false;
        var b=SkillAPI.getSkillsFrom(a);return b!=null&&b.getSkill(i.getSkillId()).orElse(null)==i;
    }
    private double distance(){return this==SHIFT?8:16;}
    private static boolean funded(Mob a,double n){
        var ep=TensuraStorages.getExistenceFrom(a);
        var max=EnergyHelper.getMaxMagicule(a);
        return ep!=null&&Double.isFinite(max)&&max>0&&Double.isFinite(ep.getMagicule())&&Double.isFinite(n)&&n>0
            &&ep.getMagicule()>=n+Math.max(1,max*.1);
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        var s=adapter(i);var t=a.getTarget();
        if(s==null||!live(s,a,t,i)||i.onCoolDown(0)||!i.canActivateSkill(a,0)||a.level().getGameTime()<NEXT.getOrDefault(a,0L)
            ||!funded(a,s==SHIFT?950:2000))return false;
        if(s==SHIFT)return a.onGround()&&!a.isInLiquid()&&!SkillUtils.shouldCancelTeleportation(a)
            &&a.getLastHurtByMob()==t&&a.getHealth()>a.getMaxHealth()*.25&&a.getHealth()<=a.getMaxHealth()*.65
            &&safeShortRay(a,away(a,t));
        return RODS.values().stream().noneMatch(f->f.actor==a&&f.rod!=null&&!f.rod.isRemoved());
    }
    private static Vec3 away(Mob a,LivingEntity t){return a.position().subtract(t.position()).multiply(1,0,1).normalize();}
    private static boolean safeShortRay(Mob a,Vec3 direction){
        if(!(a.level() instanceof ServerLevel w)||direction.lengthSqr()<.99)return false;
        var eye=a.getEyePosition();var end=eye.add(direction.scale(10));
        if(!w.hasChunksAt(BlockPos.containing(eye),BlockPos.containing(end))
            ||!w.getWorldBorder().isWithinBounds(new AABB(eye,end).inflate(1)))return false;
        var hit=w.clip(new ClipContext(eye,end,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,a));
        double d=hit.getLocation().distanceTo(eye);
        return hit.getType()==HitResult.Type.BLOCK&&d>=4.75&&d<=9.75;
    }
    private static boolean landing(Frame f,Vec3 p){
        if(p==null||!Double.isFinite(p.x+p.y+p.z)||Math.abs(p.y-f.actor.getY())>.015)return false;
        var off=p.subtract(f.actor.position());double n=off.length();
        if(n<4||n>9||off.normalize().dot(away(f.actor,f.foe))<.98
            ||p.distanceToSqr(f.foe.position())<f.actor.distanceToSqr(f.foe)+16)return false;
        var feet=BlockPos.containing(p.add(0,-.04,0));
        var box=f.actor.getBoundingBox().move(off);
        return f.world.hasChunksAt(feet.offset(-1,-1,-1),feet.offset(1,3,1))
            &&f.world.getBlockState(feet).isFaceSturdy(f.world,feet,Direction.UP)&&f.world.getFluidState(feet).isEmpty()
            &&f.world.getWorldBorder().isWithinBounds(box)&&!f.world.containsAnyLiquid(box)
            &&f.world.noCollision(f.actor,box)&&f.world.getEntities(f.actor,box,e->e.isAlive()&&!e.isSpectator()).isEmpty();
    }
    public AciApi.Role role(){return this==SHIFT?AciApi.Role.CONTROL:AciApi.Role.DAMAGE;}
    public int mode(){return 0;}
    public boolean defensive(){return this==SHIFT;}
    public boolean pressed(){return true;}
    public double priority(){return this==SHIFT?88:68;}
    public int castTicks(Mob a,ManasSkillInstance i){return 0;}
    public double range(Mob a,ManasSkillInstance i){return distance();}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public double estimatedMagiculeCost(Mob a,LivingEntity t,ManasSkillInstance i,double n){return this==SHIFT?950:n;}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return a.getTarget()==t&&candidate(a,i);}
    static boolean aim(Mob a,LivingEntity t,ManasSkillInstance i){
        var s=adapter(i);if(s==null||a.getTarget()!=t||!candidate(a,i))return false;
        if(s==SHIFT){
            a.lookAt(Anchor.EYES,a.getEyePosition().add(away(a,t).scale(6)));
            a.setYHeadRot(a.getYRot());
            return safeShortRay(a,a.getViewVector(1).normalize());
        }
        a.lookAt(Anchor.EYES,t.getBoundingBox().getCenter());a.setYHeadRot(a.getYRot());return true;
    }
    static boolean press(Mob a,LivingEntity target,ManasSkillInstance i,int key,BooleanSupplier nativePress){
        if(ACTIVE.get()!=null||!(target instanceof Mob t)||!aim(a,target,i))return false;
        var rule=adapter(i);if(rule==null)return false;
        var f=new Frame(rule,a,t,i,key);ACTIVE.set(f);
        try{nativePress.getAsBoolean();return f.paid&&(f.rule==SHIFT?f.landed:f.rod!=null&&!f.rod.isRemoved());}
        finally{
            ACTIVE.remove();
            if(f.paid)NEXT.put(a,f.world.getGameTime()+40);
        }
    }
    private static Frame scope(LivingEntity a){var f=ACTIVE.get();return f!=null&&f.actor==a?f:null;}
    private static boolean binding(Frame f){
        var x=TensuraStorages.getAbilityFrom(f.actor);
        return live(f.rule,f.actor,f.foe,f.skill)&&Combat.authorizesDirectPress(f.actor,f.foe,f.skill,0)
            &&x!=null&&x.isAbilityInActivePreset(f.key,f.skill.getSkill(),0);
    }
    public static boolean enter(LivingEntity a,ManasSkillInstance i,int key,int mode,boolean shift){
        var f=scope(a);
        return f==null||f.skill==i&&f.key==key&&mode==0&&(f.rule==SHIFT)==shift&&!f.entered&&binding(f)&&(f.entered=true);
    }
    public static Vec3 destination(LivingEntity a,Supplier<Vec3> nativeLanding){
        var f=scope(a);if(f==null)return nativeLanding.get();
        if(f.rule!=SHIFT||!f.entered||!binding(f)||!safeShortRay(f.actor,f.actor.getViewVector(1).normalize()))return null;
        var p=nativeLanding.get();if(!landing(f,p))return null;
        f.landing=p;return p;
    }
    public static boolean pay(LivingEntity a,ManasSkillInstance i,int mode,double part,double mp,boolean shift,BooleanSupplier nativeDebit){
        var f=scope(a);if(f==null)return nativeDebit.getAsBoolean();
        double demand=shift&&f.landing!=null?500+a.position().distanceTo(f.landing)*50:2000;
        if(f.rule!=(shift?SHIFT:BLACK)||f.skill!=i||mode!=0||part!=(shift?0:1)||mp!=demand||f.attempted||!f.entered
            ||shift&&!landing(f,f.landing)||!binding(f)||!funded(f.actor,mp))return true;
        f.attempted=true;boolean out=nativeDebit.getAsBoolean();f.paid=!out;return out;
    }
    public static void warp(LivingEntity a,double x,double y,double z,Runnable nativeWarp){
        var f=scope(a);if(f==null){nativeWarp.run();return;}
        var dest=new Vec3(x,y,z);
        if(f.rule!=SHIFT||!f.paid||f.landed||!dest.equals(f.landing)||!binding(f)||!landing(f,dest)
            ||SkillUtils.shouldCancelTeleportation(a))return;
        nativeWarp.run();f.landed=a.position().distanceToSqr(dest)<.1&&a.level()==f.world;
    }
    public static boolean admit(ServerLevel w,Entity body,LivingEntity a,BooleanSupplier nativeAdd){
        var f=scope(a);if(f==null)return nativeAdd.getAsBoolean();
        if(f.rule!=BLACK||f.world!=w||f.rod!=null||!f.paid||!binding(f)||!(body instanceof Projectile p)
            ||!p.getClass().getName().equals(ROD)||p.getOwner()!=a||!p.position().equals(a.getEyePosition().add(a.getLookAngle().normalize().scale(2.25)))
            ||!Double.isFinite(p.getDeltaMovement().lengthSqr())||p.getDeltaMovement().lengthSqr()>16.001
            ||!w.hasChunkAt(p.blockPosition())||w.clip(new ClipContext(a.getEyePosition(),p.position(),
                ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,a)).getType()!=HitResult.Type.MISS)return false;
        p.getPersistentData().putBoolean(MARK,true);RODS.put(p,f);
        if(!nativeAdd.getAsBoolean()){RODS.remove(p);return false;}
        f.rod=p;return true;
    }
    public static boolean marked(Entity p){return p.level() instanceof ServerLevel&&p.getPersistentData().getBoolean(MARK);}
    private static Frame rod(Entity p){return p instanceof Projectile x?RODS.get(x):null;}
    public static boolean flight(Entity p){
        if(!marked(p))return true;
        var f=rod(p);
        return f!=null&&f.rod==p&&p instanceof Projectile projectile&&projectile.getOwner()==f.actor&&!p.isRemoved()
            &&p.level()==f.world&&f.world.getGameTime()-f.time<=100&&f.world.getGameTime()>=f.time
            &&p.distanceToSqr(f.actor)<1024&&f.world.hasChunksAt(BlockPos.containing(p.position()),BlockPos.containing(p.position().add(p.getDeltaMovement())))&&live(f.rule,f.actor,f.foe,f.skill);
    }
    public static boolean stick(Entity p,Entity target){
        if(!marked(p))return true;
        var f=rod(p);
        return f!=null&&!f.attached&&flight(p)&&target==f.foe;
    }
    public static void attached(Entity p){
        var f=rod(p);if(f!=null)f.attached=true;
    }
    public static boolean detonate(Entity p){
        if(!marked(p))return true;
        var f=rod(p);return f!=null&&f.attached&&!f.exploded&&flight(p)&&(f.exploded=true);
    }
    public static List<LivingEntity> blastTargets(Entity p,Supplier<List<LivingEntity>> nativeList){
        if(!marked(p))return nativeList.get();
        var f=rod(p);
        return f!=null&&flight(p)&&f.attached&&f.exploded?nativeList.get().stream().filter(t->t==f.foe).toList():List.of();
    }
    public static boolean split(Entity p,LivingEntity victim,DamageSource first,DamageSource second,BooleanSupplier nativeDamage){
        if(!marked(p))return nativeDamage.getAsBoolean();
        if(!damage(p,victim)||STRIKE.get()!=null)return false;
        STRIKE.set(new Split(p,victim,first,second));
        try{return nativeDamage.getAsBoolean();}finally{STRIKE.remove();}
    }
    public static boolean splitNext(Entity victim,DamageSource first,DamageSource second){
        var hit=STRIKE.get();
        return hit==null||hit.first!=first||hit.second!=second||hit.victim==victim&&flight(hit.rod);
    }
    private static boolean damage(Entity p,LivingEntity victim){
        if(!marked(p))return true;
        var f=rod(p);
        if(f==null||!flight(p)||victim!=f.foe||f.attached&&!f.exploded)return false;
        if(!f.attached){if(f.impact)return false;f.impact=true;}else{if(f.fuseHit)return false;f.fuseHit=true;}
        return true;
    }
    public static boolean complete(LivingEntity a,ManasSkillInstance i){
        var f=scope(a);return f==null||f.skill==i&&f.paid&&(f.rule==SHIFT?f.landed:f.rod!=null&&!f.rod.isRemoved());
    }
}
