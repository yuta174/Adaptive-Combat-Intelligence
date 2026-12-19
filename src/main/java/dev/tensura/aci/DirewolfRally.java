package dev.tensura.aci;

import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.skill.common.ThoughtCommunicationSkill;
import io.github.manasmods.tensura.config.ability.skill.CommonSkillConfig;
import io.github.manasmods.tensura.entity.monster.DirewolfEntity;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.ObjectSelectionHelper;
import io.github.manasmods.tensura.util.SubordinateHelper;
import java.util.*;
import java.util.function.BooleanSupplier;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/** One scoped native mode-0 attack order; never creates a custody relationship or changes stay/wander policy. */
public final class DirewolfRally {
    static final ResourceLocation ID=ResourceLocation.parse("tensura:thought_communication");
    private static final ResourceLocation WOLF=ResourceLocation.parse("tensura:direwolf"),GOBLIN=ResourceLocation.parse("tensura:goblin");
    private static final double NATIVE_RANGE=30, FIGHT=9, FOLLOWER=5;
    private static final int SPACING=160;
    private static final Map<Mob,Long> LAST=new WeakHashMap<>();
    private static final ThreadLocal<Frame> ACTIVE=new ThreadLocal<>();
    private static final class Declined extends RuntimeException{Declined(){super(null,null,false,false);}}
    private static final class Frame{
        final DirewolfEntity a;final Mob t;final GoblinEntity f;final ManasSkillInstance i;final int key;
        boolean entered,ray,query,offered,applying,writeEntry,accepted,commanded;
        Frame(DirewolfEntity a,Mob t,GoblinEntity f,ManasSkillInstance i,int key){this.a=a;this.t=t;this.f=f;this.i=i;this.key=key;}
    }
    private DirewolfRally(){}
    static boolean exact(ManasSkillInstance i){
        return i!=null&&ID.equals(i.getSkillId())&&i.getModes()==5&&i.getSkill().getClass()==ThoughtCommunicationSkill.class&&"thought_communication.movement".equals(((ThoughtCommunicationSkill)i.getSkill()).getModeId(i,0));
    }
    private static boolean wolf(Mob a){
        return a!=null&&a.getClass()==DirewolfEntity.class&&WOLF.equals(BuiltInRegistries.ENTITY_TYPE.getKey(a.getType()));
    }
    private static boolean okay(Mob a,ServerLevel l){
        return a.level()==l&&l.getEntity(a.getUUID())==a&&a.isAlive()&&!a.isRemoved()&&!a.isNoAi()&&!a.isBaby()
            &&!a.isPassenger()&&!a.isVehicle()&&!a.isSleeping()&&!a.isUsingItem()
            &&!Combat.operatorDisabled(a)&&!StockCastOwnership.blocksAci(a)&&!SerpentLance.summoned(a)
            &&!Settings.blocked.contains(BuiltInRegistries.ENTITY_TYPE.getKey(a.getType()).toString());
    }
    private static boolean command(DirewolfEntity a,Mob t,ManasSkillInstance i){
        if(!Settings.enabled||!Settings.direwolfRally||!Settings.verifiedDefaults||Settings.legacyNativeAdapters||!wolf(a)
            ||!(a.level() instanceof ServerLevel l)||!l.getServer().isSameThread()||!OfflinePackProjectileProfile.matches()
            ||!okay(a,l)||a.getCurrentEvolutionState()!=0||a.isTame()||a.isShiftKeyDown()||a.isOrderedToSit()
            ||!NativeOwnership.confirmedUnowned(a)||!Combat.eligibleBaseDelayedAttack(a,t)||a.getTarget()!=t||!VerifiedLanes.fieldOpponent(a,t)
            ||!okay(t,l)||!NativeOwnership.confirmedUnowned(t)||t.isInvulnerable()
            ||!ResourceLocation.DEFAULT_NAMESPACE.equals(BuiltInRegistries.ENTITY_TYPE.getKey(t.getType()).getNamespace())
            ||a.distanceToSqr(t)<4||a.distanceToSqr(t)>FIGHT*FIGHT||!a.hasLineOfSight(t)
            ||!exact(i)||i.isTemporarySkill()||i.shouldRemove()||i.isToggled()||i.isMastered(a)||i.getMastery()<0
            ||!Double.isFinite(i.getMastery())||i.onCoolDown(0)||!i.canActivateSkill(a,0)||!i.canInteractSkill(a))return false;
        var book=SkillAPI.getSkillsFrom(a);var ex=TensuraStorages.getExistenceFrom(a);
        var s=(ThoughtCommunicationSkill)i.getSkill();var cfg=ConfigRegistry.getConfig(CommonSkillConfig.class).ThoughtCommunication;
        return book!=null&&book.getSkill(ID).orElse(null)==i&&ex!=null&&ex.getHarvestTick()<=0&&ex.getHarvestGiftTick()<=0
            &&s.getMagiculeCost(a,i,0)==0&&s.getAuraCost(a,i,0)==0&&cfg!=null&&cfg.telepathyRadius==NATIVE_RANGE
            &&DirectVoiceCannon.loaded(l,a.getEyePosition(),t.getEyePosition())&&DirectVoiceCannon.clear(l,a,a.getEyePosition(),t.getEyePosition())
            &&l.players().stream().noneMatch(p->new AABB(a.position(),t.position()).inflate(10).intersects(p.getBoundingBox()));
    }
    private static boolean follower(DirewolfEntity a,Mob t,GoblinEntity f,boolean committed){
        var l=(ServerLevel)a.level();if(f==null||f.getClass()!=GoblinEntity.class||!GOBLIN.equals(BuiltInRegistries.ENTITY_TYPE.getKey(f.getType()))
           ||!okay(f,l)||!f.isTame()||!a.getUUID().equals(f.getOwnerUUID())||f.isWandering()||f.isOrderedToSit()||f.isInSittingPose()
           ||f.getBehaviour()!=3||f.getTarget()!=(committed?t:null)||f==t||!f.canAttack(t)||!f.wantsToAttack(t,a)||!f.hasLineOfSight(t)||!a.hasLineOfSight(f)
           ||a.distanceToSqr(f)>FOLLOWER*FOLLOWER||f.distanceToSqr(t)>FIGHT*FIGHT
           ||!NativeOwnership.singleOwnerLane(f,t,a.getUUID()))return false;
        var x=TensuraStorages.getExistenceFrom(f);
        return x!=null&&a.getUUID().equals(x.getPermanentOwner())&&x.getTemporaryOwner()==null&&x.getSummoner()==null
            &&x.getHarvestTick()<=0&&x.getHarvestGiftTick()<=0&&SubordinateHelper.isSubordinate(a,f)
            &&DirectVoiceCannon.loaded(l,f.getEyePosition(),t.getEyePosition())&&DirectVoiceCannon.clear(l,f,f.getEyePosition(),t.getEyePosition());
    }
    static GoblinEntity choose(DirewolfEntity a,Mob t,ManasSkillInstance i){
        if(!command(a,t,i))return null;
        var fs=a.level().getEntitiesOfClass(GoblinEntity.class,a.getBoundingBox().inflate(FOLLOWER),f->follower(a,t,f,false));
        return fs.size()==1?fs.getFirst():null;
    }
    private static boolean authority(Frame q,boolean committed){
        return command(q.a,q.t,q.i)&&follower(q.a,q.t,q.f,committed);
    }
    private static LivingEntity ray(DirewolfEntity a){return ObjectSelectionHelper.getTargetingEntity(a,NATIVE_RANGE,false,false);}
    static void tick(EntityTickEvent.Post e){
        if(!Settings.direwolfRally||!(e.getEntity() instanceof DirewolfEntity a)||!wolf(a)||!(a.level() instanceof ServerLevel l)
            ||!l.getServer().isSameThread()||!(a.getTarget() instanceof Mob t)||ACTIVE.get()!=null||Combat.progressionBusy(a)
            ||l.getGameTime()<LAST.getOrDefault(a,-1L))return;
        var book=SkillAPI.getSkillsFrom(a);var i=book==null?null:book.getSkill(ID).orElse(null);
        if(!exact(i)||!book.getHeldSkills().isEmpty())return;
        var g=choose(a,t,i);if(g==null)return;
        var slot=NativeSlot.choose(a,i,0,true);if(slot==null||!slot.temporary())return;
        var q=new Frame(a,t,g,i,slot.index());
        float yaw=a.getYRot(),pitch=a.getXRot(),head=a.getYHeadRot();
        a.lookAt(Anchor.EYES,t.getEyePosition());a.setYHeadRot(a.getYRot());
        float scopedYaw=a.getYRot(),scopedPitch=a.getXRot(),scopedHead=a.getYHeadRot();
        ACTIVE.set(q);
        try{
            if(ray(a)!=t)return;
            LAST.put(a,l.getGameTime()+SPACING);
            slot.perform(a,i,0,()->authority(q,false)&&book.startHoldSkill(i,slot.index(),0));
        }finally{
            ACTIVE.remove();
            if(a.getYRot()==scopedYaw&&a.getXRot()==scopedPitch&&a.getYHeadRot()==scopedHead){a.setYRot(yaw);a.setXRot(pitch);a.setYHeadRot(head);}
            var held=book.getHeldSkills().iterator();
            while(held.hasNext())if(held.next().matches(i.getSkill(),0,slot.index())){held.remove();i.getSkill().removeAttributeModifiers(i,a,0);}
        }
    }
    public static boolean scoped(LivingEntity a){var q=ACTIVE.get();return q!=null&&q.a==a;}
    public static boolean press(LivingEntity a,ManasSkillInstance i,int key,int mode){
        var q=ACTIVE.get();if(q==null||q.a!=a)return true;
        if(q.entered||q.i!=i||q.key!=key||mode!=0||!authority(q,false)||ray(q.a)!=q.t)return false;
        q.entered=true;return true;
    }
    public static LivingEntity select(LivingEntity a,LivingEntity result){
        var q=ACTIVE.get();if(q==null||q.a!=a)return result;
        if(!q.entered||q.ray||result!=q.t||!authority(q,false))return null;
        q.ray=true;return q.t;
    }
    public static boolean nativeCommand(net.minecraft.world.entity.Entity center,LivingEntity a,LivingEntity t,double range,BooleanSupplier original){
        var q=ACTIVE.get();if(q==null||q.a!=a)return original.getAsBoolean();
        if(!q.ray||q.commanded||center!=a||q.t!=t||range!=NATIVE_RANGE||!authority(q,false))return false;
        q.commanded=true;
        try{return original.getAsBoolean()&&q.accepted&&q.f.getTarget()==q.t;}
        catch(Declined wait){return false;}
    }
    public static <T extends net.minecraft.world.entity.Entity> List<T> scopedList(Class<T> type,List<T> nativeList,LivingEntity a){
        var q=ACTIVE.get();if(q==null||q.a!=a)return nativeList;
        if(!q.commanded||q.query||!authority(q,false)||!type.isInstance(q.f)||!nativeList.contains(q.f))return List.of();
        q.query=true;return List.of(type.cast(q.f));
    }
    public static void assign(Mob follower,LivingEntity target,LivingEntity a,Runnable original){
        var q=ACTIVE.get();if(q==null||q.a!=a){original.run();return;}
        if(!q.query||q.offered||follower!=q.f||target!=q.t||!authority(q,false))throw new Declined();
        q.offered=true;q.applying=true;
        try{original.run();}finally{q.applying=false;}
        if(q.f.getTarget()!=q.t||!q.accepted)throw new Declined();
    }
    public static boolean entering(Mob a,LivingEntity incoming){
        var q=ACTIVE.get();if(q==null||q.f!=a||!q.applying)return true;
        if(q.writeEntry||incoming!=q.t||!authority(q,false))return false;
        q.writeEntry=true;return true;
    }
    public static LivingEntity filterResult(Mob a,LivingEntity proposed){
        var q=ACTIVE.get();if(q==null||q.f!=a||!q.applying)return proposed;
        if(!q.writeEntry||q.accepted||proposed!=q.t||!authority(q,false))return a.getTarget();
        q.accepted=true;return proposed;
    }
    public static void follow(Mob f,LivingEntity a,Runnable original){
        var q=ACTIVE.get();if(q==null||q.a!=a){original.run();return;}
        if(!q.accepted||q.f!=f||!authority(q,true))throw new Declined();
        original.run();
    }
}
