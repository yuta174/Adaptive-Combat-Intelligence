package dev.tensura.aci;

import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.SkillUtils;
import io.github.manasmods.tensura.ability.skill.extra.ShadowMotionSkill;
import io.github.manasmods.tensura.config.ability.skill.ExtraSkillConfig;
import io.github.manasmods.tensura.data.TensuraBlockTags;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.EnergyHelper;
import io.github.manasmods.tensura.util.ObjectSelectionHelper;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.entity.monster.Endermite;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/** One legitimate mastered Shadow Step; never selects storage, grabs a bystander, or replaces vanilla teleport. */
public final class EndermanShadowStep {
    static final ResourceLocation ID=ResourceLocation.parse("tensura:shadow_motion");
    private static final int MODE=1, RETRY=18, SPACING=200;
    private static final double RANGE=20, COST=200;
    private static final ThreadLocal<Frame> CURRENT=new ThreadLocal<>();
    private static final WeakHashMap<EnderMan,Seen> SEEN=new WeakHashMap<>();
    private static final WeakHashMap<EnderMan,Long> RETRIED=new WeakHashMap<>(), PAID=new WeakHashMap<>();
    private record Seen(Vec3 pos,long tick,long jumped) {}
    private record Landing(BlockPos feet,Vec3 point) {}
    private static final class Frame {
        final EnderMan actor; final Endermite foe; final ManasSkillInstance i; final int slot; final Landing where;
        boolean entered,charged,selected,moved,scopedThreat;
        Frame(EnderMan a,Endermite t,ManasSkillInstance s,int key,Landing p){actor=a;foe=t;i=s;slot=key;where=p;}
    }
    private EndermanShadowStep(){}
    private static boolean on(){return Settings.endermanShadowStep&&Settings.enabled&&Settings.verifiedDefaults&&!Settings.legacyNativeAdapters;}
    static boolean free(Mob m){
        var x=TensuraStorages.getExistenceFrom(m);
        return x!=null&&NativeOwnership.confirmedUnowned(m)&&x.getPermanentOwner()==null&&x.getTemporaryOwner()==null
            &&x.getHarvestTick()<=0&&x.getHarvestGiftTick()<=0&&!SerpentLance.summoned(m);
    }
    private static boolean base(EnderMan a,Endermite t,ManasSkillInstance i,boolean mutual){
        if(!on()||a.getClass()!=EnderMan.class||a.getType()!=EntityType.ENDERMAN||t.getClass()!=Endermite.class
                ||t.getType()!=EntityType.ENDERMITE||a.level()!=t.level()||!(a.level() instanceof ServerLevel l)
                ||!l.getServer().isSameThread()||!OfflinePackProjectileProfile.matches()||!VerifiedLanes.pinnedCore()
                ||l.getEntity(a.getUUID())!=a||l.getEntity(t.getUUID())!=t||!a.isAlive()||!t.isAlive()
                ||a.isRemoved()||t.isRemoved()||a.isNoAi()||a.isPassenger()||a.isVehicle()||a.isSleeping()
                ||t.isPassenger()||t.isVehicle()||a.isUsingItem()||a.isShiftKeyDown()||a.isInWaterOrRain()
                ||a.getCarriedBlock()!=null||a.hasCustomName()||a.getTarget()!=t
                ||(mutual?t.getTarget()!=a||!VerifiedLanes.fieldOpponent(a,t):t.getTarget()!=null&&t.getTarget()!=a)
                ||a.hurtTime!=0||a.invulnerableTime>10||!free(a)||!free(t)||SkillUtils.shouldCancelTeleportation(a)
                ||t.isInvulnerable()||!a.hasLineOfSight(t)||a.isAlliedTo(t)||t.isAlliedTo(a)||!a.canAttack(t)
                ||Settings.blocked.contains("minecraft:enderman")||Combat.operatorDisabled(a)||StockCastOwnership.blocksAci(a)
                ||i==null||!ID.equals(i.getSkillId())||i.getSkill().getClass()!=ShadowMotionSkill.class
                ||i.getModes()!=3||!Double.isFinite(i.getMastery())||i.isTemporarySkill()||i.shouldRemove()
                ||!i.isMastered(a)||i.isToggled()||i.onCoolDown(MODE)||!i.canInteractSkill(a)||!i.canActivateSkill(a,MODE)
                ||a.hasEffect(TensuraMobEffects.getReference(TensuraMobEffects.MAGIC_INTERFERENCE))
                ||l.players().stream().anyMatch(p->p.distanceToSqr(a)<1600||p.distanceToSqr(t)<1600))return false;
        var data=SkillAPI.getSkillsFrom(a);var conf=ConfigRegistry.getConfig(ExtraSkillConfig.class).ShadowMotion;
        var spell=(ShadowMotionSkill)i.getSkill();
        return data!=null&&data.getSkill(ID).orElse(null)==i&&TensuraStorages.getAbilityFrom(a)!=null
            &&conf!=null&&conf.stepRange==RANGE&&conf.magiculeCostStep==COST
            &&spell.getMagiculeCost(a,i,MODE)==COST&&spell.getAuraCost(a,i,MODE)==0;
    }
    private static Landing nativeFeet(Endermite t){
        float y=0.017453292F*t.getYHeadRot();
        double x=-1.5F*Mth.sin((float)(Math.PI+(double)y));
        double z=-1.5F*Mth.cos(y);
        var at=new BlockPos((int)(t.getX()+x),(int)t.getY(),(int)(t.getZ()+z));
        var pos=new Vec3(at.getX(),at.getY(),at.getZ());
        var away=pos.subtract(t.position()).multiply(1,0,1);
        if(away.dot(new Vec3(x,0,z).normalize())<.9||away.lengthSqr()<1||away.lengthSqr()>6.25)return null;
        return new Landing(at,pos);
    }
    private static boolean safe(EnderMan a,Endermite t,Landing p){
        if(p==null||!p.equals(nativeFeet(t))||!(a.level() instanceof ServerLevel l)
                ||p.feet.getY()!=a.blockPosition().getY()||!l.getWorldBorder().isWithinBounds(p.feet)
                ||Math.abs(t.getY()-p.point.y)>.12||a.position().distanceToSqr(p.point)<16
                ||!l.hasChunksAt(p.feet.offset(-2,-1,-2),p.feet.offset(2,4,2)))return false;
        var area=a.getBoundingBox().move(p.point.subtract(a.position())).inflate(.035,0,.035);
        if(!l.noCollision(a,area)||!l.getEntities(a,area,e->e.isAlive()&&!e.isSpectator()).isEmpty())return false;
        for(int x=Mth.floor(area.minX);x<=Mth.floor(area.maxX);x++)
            for(int z=Mth.floor(area.minZ);z<=Mth.floor(area.maxZ);z++){
                var floor=new BlockPos(x,p.feet.getY()-1,z);var block=l.getBlockState(floor);
                if(!l.getWorldBorder().isWithinBounds(floor)||!block.isFaceSturdy(l,floor,Direction.UP)
                    ||block.is(TensuraBlockTags.SKILL_NOT_TELEPORTABLE)||!l.getFluidState(floor).isEmpty())return false;
                for(int y=p.feet.getY();y<=Mth.floor(area.maxY);y++){
                    var cell=new BlockPos(x,y,z);
                    if(!l.getBlockState(cell).isAir()||!l.getFluidState(cell).isEmpty())return false;
                }
            }
        return DirectVoiceCannon.loaded(l,a.getEyePosition(),t.getEyePosition())
            &&DirectVoiceCannon.clear(l,a,a.getEyePosition(),t.getEyePosition());
    }
    private static boolean ready(EnderMan a,Endermite t,ManasSkillInstance i,Landing p){
        if(!base(a,t,i,true)||a.distanceToSqr(t)<36||a.distanceToSqr(t)>144||!safe(a,t,p))return false;
        var x=TensuraStorages.getExistenceFrom(a);double max=EnergyHelper.getMaxMagicule(a);
        return Double.isFinite(x.getMagicule())&&Double.isFinite(max)&&x.getMagicule()>=COST+Math.max(1,max*.1);
    }
    static void tick(EntityTickEvent.Post e){
        if(!on()||!(e.getEntity() instanceof EnderMan a)||a.getClass()!=EnderMan.class
            ||!(a.level() instanceof ServerLevel l)||CURRENT.get()!=null)return;
        long now=l.getGameTime();var old=SEEN.get(a);
        long jump=old==null?now:old.tick!=now-1||old.pos.distanceToSqr(a.position())>9?now:old.jumped;
        SEEN.put(a,new Seen(a.position(),now,jump));
        if(now-jump<12||a.tickCount%5!=0||now-PAID.getOrDefault(a,-300L)<SPACING
                ||now-RETRIED.getOrDefault(a,-300L)<RETRY||!(a.getTarget() instanceof Endermite t)
                ||Combat.progressionBusy(a))return;
        var store=SkillAPI.getSkillsFrom(a);if(store==null||!store.getHeldSkills().isEmpty())return;
        var i=store.getSkill(ID).orElse(null);var where=nativeFeet(t);
        if(!ready(a,t,i,where))return;
        var slot=NativeSlot.choose(a,i,MODE,true);if(slot==null)return;
        a.lookAt(EntityAnchorArgument.Anchor.EYES,t.getBoundingBox().getCenter());a.setYHeadRot(a.getYRot());
        if(ObjectSelectionHelper.getTargetingEntity(a,RANGE,false)!=t)return;
        var frame=new Frame(a,t,i,slot.index(),where);
        RETRIED.put(a,now);CURRENT.set(frame);
        try{slot.perform(a,i,MODE,()->ready(a,t,i,where)&&store.startHoldSkill(i,frame.slot,MODE));}
        finally{
            CURRENT.remove();
            if(frame.charged)PAID.put(a,now);
            var it=store.getHeldSkills().iterator();
            while(it.hasNext()){
                var h=it.next();if(!h.matches(i.getSkill(),MODE,slot.index()))continue;
                it.remove();i.getSkill().removeAttributeModifiers(i,a,MODE);
            }
        }
    }
    public static boolean scoped(LivingEntity a){var f=CURRENT.get();return f!=null&&f.actor==a;}
    private static boolean slot(Frame f){return TensuraStorages.getAbilityFrom(f.actor).isAbilityInActivePreset(f.slot,f.i.getSkill(),MODE);}
    public static boolean enter(ManasSkillInstance i,LivingEntity a,int key,int mode){
        var f=CURRENT.get();if(f==null||f.actor!=a)return true;
        if(f.entered||f.i!=i||f.slot!=key||mode!=MODE||!ready(f.actor,f.foe,i,f.where)||!slot(f))return false;
        f.entered=true;return true;
    }
    public static boolean outOfEnergy(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier original){
        var f=CURRENT.get();if(f==null||f.actor!=a)return original.getAsBoolean();
        if(!f.entered||f.charged||i!=f.i||mode!=MODE||!slot(f)||!ready(f.actor,f.foe,i,f.where)
             ||ObjectSelectionHelper.getTargetingEntity(f.actor,RANGE,false)!=f.foe)return true;
        f.charged=!original.getAsBoolean();return !f.charged;
    }
    public static LivingEntity select(LivingEntity a,LivingEntity actual){
        var f=CURRENT.get();if(f==null||f.actor!=a)return actual;
        if(!f.charged||f.selected||actual!=f.foe||!base(f.actor,f.foe,f.i,true)||!safe(f.actor,f.foe,f.where))return null;
        f.selected=true;return f.foe;
    }
    public static Predicate<Mob> narrowThreats(Entity a,Predicate<Mob> nativeRule){
        var f=CURRENT.get();if(f==null||f.actor!=a)return nativeRule;
        return m->m==f.foe&&f.selected&&!f.scopedThreat&&base(f.actor,f.foe,f.i,true)
            &&safe(f.actor,f.foe,f.where)&&nativeRule.test(m)&&(f.scopedThreat=true);
    }
    public static boolean destination(LivingEntity a,double x,double y,double z){
        var f=CURRENT.get();if(f==null||f.actor!=a)return true;
        return f.selected&&!f.moved&&new Vec3(x,y,z).equals(f.where.point)
            &&base(f.actor,f.foe,f.i,!f.scopedThreat)&&safe(f.actor,f.foe,f.where);
    }
    public static void moved(LivingEntity a){
        var f=CURRENT.get();if(f!=null&&f.actor==a)f.moved=a.position().equals(f.where.point);
    }
}
