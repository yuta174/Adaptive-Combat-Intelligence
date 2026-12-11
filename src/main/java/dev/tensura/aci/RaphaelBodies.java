package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.ability.magic.spiritual.wind.LightningLanceMagic;
import io.github.manasmods.tensura.entity.human.CloneEntity;
import io.github.manasmods.tensura.entity.magic.barrier.BarrierPart;
import io.github.manasmods.tensura.entity.projectile.magic.LightningLanceProjectile;
import java.lang.reflect.Method;
import java.util.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;

/** Exact entity handoff for an existing native Ciel/Wisdom link, not clone creation or copied execution code. */
public final class RaphaelBodies {
    private static final ResourceLocation BODY=ResourceLocation.parse("tensura:clone"), WISDOM=ResourceLocation.parse("trnightmare:raphael_wisdom");
    static final ResourceLocation LANCE=ResourceLocation.parse("tensura:lightning_lance");
    static final String SHOT_LINK="tensura_aci:raphael_link";
    private static final String SHOT_DEADLINE="tensura_aci:raphael_deadline", LINK="raphael_integration_uuid", LINK_OWNER="trnightmare_raphael_integration_owner";
    private static final String WISDOM_TYPE="com.github.hvnbael.trnightmare.ability.skill.ultimate.RaphaelWisdomSkill";
    private record Named(Method getData,Method getEgo,Method name){}
    private static final class Bridge {
        static final Named ACCESS=read();
        private static Named read(){
            if(!NightmaresSupport.matched()||!NativeOwnership.matched())return null;
            try{
                var api=Class.forName("com.github.hvnbael.trnightmare.feature.ego.api.EgoAPI");
                var get=api.getMethod("getFrom",LivingEntity.class);
                var ego=Class.forName("com.github.hvnbael.trnightmare.feature.ego.api.EgoInstance");
                return new Named(get,get.getReturnType().getMethod("getEgo",ManasSkillInstance.class),ego.getMethod("getName"));
            }catch(ReflectiveOperationException|RuntimeException|LinkageError failure){return null;}
        }
    }
    static boolean matches(Mob actor){return actor.getClass()==CloneEntity.class&&BODY.equals(BuiltInRegistries.ENTITY_TYPE.getKey(actor.getType()));}
    static boolean selected(Mob actor){return Settings.raphaelBodies&&matches(actor);}
    private static boolean named(ServerPlayer owner,ManasSkillInstance wisdom){
        var access=Bridge.ACCESS;
        if(access==null)return false;
        try{
            if(!(access.getEgo.invoke(access.getData.invoke(null,owner),wisdom) instanceof Optional<?> ego)||ego.isEmpty())return false;
            return access.name.invoke(ego.get()) instanceof String name&&!name.isBlank()&&!name.equalsIgnoreCase("none");
        }catch(ReflectiveOperationException|RuntimeException|LinkageError failure){return false;}
    }
    static UUID link(Mob mob){
        if(!Settings.enabled||!selected(mob)||Combat.operatorDisabled(mob)||Settings.blocked.contains(BODY.toString())||!ScopedFields.baseVersion()
            ||!NightmaresOgres.exclusiveAutocastOff()||!(mob.level() instanceof ServerLevel level)
            ||!level.getServer().isSameThread()||!mob.isAlive()||mob.isRemoved()||mob.isNoAi()
            ||level.getEntity(mob.getUUID())!=mob)return null;
        var body=(CloneEntity)mob;var data=body.getPersistentData();var uuid=body.getOwnerUUID();
        if(uuid==null||!data.getBoolean("ego_body")||data.getBoolean("alternative_parallel_clone")
            ||!data.hasUUID(LINK)||!data.hasUUID(LINK_OWNER)||!uuid.equals(data.getUUID(LINK_OWNER)))return null;
        var owner=level.getServer().getPlayerList().getPlayer(uuid);
        if(owner==null||!owner.isAlive()||owner.isRemoved()||owner.level()!=level||owner.connection==null||!body.isOwnedBy(owner)
            ||owner.distanceToSqr(body)>32*32||!NativeOwnership.tamedLane(body,null,uuid))return null;
        var storage=SkillAPI.getSkillsFrom(owner);
        var wisdom=storage==null?null:storage.getSkill(WISDOM).orElse(null);var link=data.getUUID(LINK);
        if(wisdom==null||wisdom.shouldRemove()||!wisdom.getSkill().getClass().getName().equals(WISDOM_TYPE)||!named(owner,wisdom))return null;
        var tags=wisdom.getTag();
        return tags!=null&&tags.getBoolean("RaphaelInside")&&tags.hasUUID("RaphaelBodyDouble")
            &&body.getUUID().equals(tags.getUUID("RaphaelBodyDouble"))&&tags.hasUUID("RaphaelIntegrationUUID")
            &&link.equals(tags.getUUID("RaphaelIntegrationUUID"))?link:null;
    }
    static boolean candidate(ManasSkillInstance skill,AciApi.Adapter adapter){
        return exact(skill)&&adapter.mode()==0&&adapter.projectile()&&!adapter.pressed()&&adapter instanceof StandardCast.Profile;
    }
    private static boolean exact(ManasSkillInstance skill){
        return skill!=null&&LANCE.equals(skill.getSkillId())&&skill.getSkill().getClass()==LightningLanceMagic.class
            &&skill.getModes()==1&&!skill.shouldRemove()&&skill.getMastery()>=0;
    }
    static boolean authorized(Mob body,LivingEntity target,ManasSkillInstance skill,UUID session){
        return session!=null&&session.equals(link(body))&&exact(skill)
            &&SkillAPI.getSkillsFrom(body).getSkill(LANCE).orElse(null)==skill
            &&target!=null&&target.level()==body.level()&&target.isAlive()&&!target.isRemoved()
            &&body.distanceToSqr(target)<=20*20&&Combat.stillTargets(body,target)
            &&NativeOwnership.tamedLane(body,target,Combat.owner(body))&&!Combat.friendly(body,target);
    }
    static void mark(Entity shot,Mob actor,ManasSkillInstance skill,LivingEntity target){
        var session=link(actor);
        if(!authorized(actor,target,skill,session)||shot.getClass()!=LightningLanceProjectile.class){
            shot.discard();return;
        }
        shot.getPersistentData().putUUID(SHOT_LINK,session);
        shot.getPersistentData().putLong(SHOT_DEADLINE,actor.level().getGameTime()+221);
    }
    public static boolean marked(Entity shot){return shot.getPersistentData().hasUUID(SHOT_LINK);}
    public static boolean live(Entity shot,Entity target){
        if(!marked(shot))return true;
        if(!(shot instanceof LightningLanceProjectile p)||!(shot.level() instanceof ServerLevel level)
            ||!(p.getOwner() instanceof Mob caster)||shot.isRemoved())return false;
        var t=ProjectileSpells.markedTarget(shot,level);var skills=SkillAPI.getSkillsFrom(caster);var tags=shot.getPersistentData();
        long remaining=tags.getLong(SHOT_DEADLINE)-level.getGameTime();
        return remaining>0&&remaining<=221&&(target==null||target==t)&&level.getEntity(caster.getUUID())==caster
            &&skills!=null&&authorized(caster,t,skills.getSkill(LANCE).orElse(null),tags.getUUID(SHOT_LINK))
            &&p.getSkill()!=null&&LANCE.equals(p.getSkill().getSkillId())&&p.getMode()==0
            &&(p.getEffectRange()==-1||p.getEffectRange()==-2)&&p.getExplosionRadius()==0&&p.getHitRadius()==0
            &&p.getArmorHurt()==0&&p.getMobEffect()==null&&!p.isPiercingBlock()&&p.getSecondaryDamage()==0&&p.getBurnTicks()==0
            &&p.isElementalAttack()&&p.getElement()==io.github.manasmods.tensura.ability.magic.Element.WIND;
    }
    /** Let the original collision predicate decide which multipart barriers really block
     * the shot. If intercepted, retire it instead of damaging an unaudited barrier. */
    public static boolean scopedBarrier(Entity shot,Entity target){
        return marked(shot)&&target instanceof BarrierPart;
    }
    public static boolean barrierIntercept(Entity shot,Entity target){
        return scopedBarrier(shot,target)&&target.level()==shot.level()&&!target.isRemoved()
            &&!shot.noPhysics&&hasReleasedLance(shot)&&live(shot,null);
    }
    private static boolean hasReleasedLance(Entity shot){
        return shot instanceof LightningLanceProjectile p&&p.getEffectRange()==-1&&p.getDelayTick()==0
            &&ProjectileSpells.hasDelayedLaunchLock(shot);
    }
    public static boolean clearContact(Entity shot,Entity target){
        if(!marked(shot))return true;
        if(!live(shot,target)||target==null)return false;
        var level=(ServerLevel)shot.level();var from=shot.getBoundingBox().getCenter();var to=target.getBoundingBox().getCenter();
        return from.distanceToSqr(to)<=16&&clear(level,shot,from,to);
    }
    private static boolean clear(ServerLevel level,Entity caster,Vec3 from,Vec3 to){
        return level.hasChunksAt(BlockPos.containing(from),BlockPos.containing(to))&&level.clip(
            new ClipContext(from,to,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,caster)).getType()==HitResult.Type.MISS;
    }
    public static boolean flight(Entity shot){
        if(!marked(shot))return true;
        if(!live(shot,null))return false;
        var l=(ServerLevel)shot.level();var p=(LightningLanceProjectile)shot;
        if(p.getEffectRange()==-2)return p.getVehicle()!=null&&clearContact(p,p.getVehicle());
        if(p.noPhysics)return true;
        if(p.getDelayTick()>0)return ProjectileSpells.safeSingleLanceLaunch(p);
        var v=p.getDeltaMovement();var from=p.getBoundingBox().getCenter();var to=from.add(v).add(v.normalize());
        return Double.isFinite(v.lengthSqr())&&v.lengthSqr()<=6.25&&clear(l,p,from,to);
    }
    private RaphaelBodies(){}
}
