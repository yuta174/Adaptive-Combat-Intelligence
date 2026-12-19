package dev.tensura.aci;

import dev.architectury.event.EventResult;
import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.ability.SkillUtils;
import io.github.manasmods.tensura.ability.skill.unique.ThrowerSkill;
import io.github.manasmods.tensura.config.ability.skill.UniqueSkillConfig;
import io.github.manasmods.tensura.data.TensuraEntityTags;
import io.github.manasmods.tensura.entity.human.MarkLaurenEntity;
import io.github.manasmods.tensura.registry.skill.ExtraSkills;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.ObjectSelectionHelper;
import java.util.WeakHashMap;
import java.util.function.*;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/** Scoped native close Thrower body branch; never takes or launches inventory. */
public final class MarkThrower {
    static final ResourceLocation ID=ResourceLocation.parse("tensura:thrower");
    private static final ResourceLocation MARK=ResourceLocation.parse("tensura:mark_lauren");
    private static final ThreadLocal<Input> ACTIVE=new ThreadLocal<>();
    private static final WeakHashMap<Mob,Long> PAID=new WeakHashMap<>();
    private static final int RUNWAY=38;
    private static final double COST=50, POWER=3;

    private static final class Input {
        final Mob a,t;
        final ManasSkillInstance i;
        final int key;
        final Vec3 v;
        boolean storing,dispatching,entered,bill,paid,picked,offered,approved,moved;
        Input(Mob a,Mob t,ManasSkillInstance i,int key,Vec3 v){this.a=a;this.t=t;this.i=i;this.key=key;this.v=v;}
    }
    private static final class Declined extends RuntimeException{
        Declined(){super(null,null,false,false);}
    }
    private MarkThrower(){}
    private static boolean enabled(){
        return Settings.markThrower&&Settings.enabled&&Settings.verifiedDefaults&&!Settings.legacyNativeAdapters;
    }
    private static boolean live(Mob a,ServerLevel l){
        return a.level()==l&&l.getEntity(a.getUUID())==a&&a.isAlive()&&!a.isRemoved()&&!a.isNoAi()&&!a.isBaby()
            &&!a.isPassenger()&&!a.isVehicle()&&!a.isUsingItem()&&!a.isSleeping()&&!a.isInWaterOrBubble()
            &&!Combat.operatorDisabled(a)&&!Settings.blocked.contains(BuiltInRegistries.ENTITY_TYPE.getKey(a.getType()).toString())
            &&NativeOwnership.confirmedUnowned(a)&&!StockCastOwnership.blocksAci(a)&&!SerpentLance.summoned(a);
    }
    private static boolean base(Mob a,Mob t,ManasSkillInstance i,boolean before){
        if(!enabled()||a.getClass()!=MarkLaurenEntity.class||!MARK.equals(BuiltInRegistries.ENTITY_TYPE.getKey(a.getType()))
            ||t==null||t.getClass()!=Zombie.class||!(a.level() instanceof ServerLevel l)||!l.getServer().isSameThread()
            ||!OfflinePackProjectileProfile.matches()||!VerifiedLanes.pinnedCore()||!live(a,l)||!live(t,l)
            ||a.getTarget()!=t||!VerifiedLanes.fieldOpponent(a,t)||!a.hasLineOfSight(t)||a.isShiftKeyDown()
            ||a.getMainHandItem().getItem() instanceof ProjectileWeaponItem||a.getOffhandItem().getItem() instanceof ProjectileWeaponItem
            ||!a.onGround()||!t.onGround()||t.getType().is(TensuraEntityTags.NO_FORCED_MOVE)||t.isInvulnerable()
            ||Math.abs(t.getY()-a.getY())>.22||a.distanceToSqr(t)<2.6*2.6||a.distanceToSqr(t)>3.9*3.9
            ||a.isWithinMeleeAttackRange(t)||SerpentWindRepel.rest(a)<3||Combat.progressionBusy(a)
            ||a.getHealth()>a.getMaxHealth()*.85||a.getLastHurtByMob()!=t||a.tickCount-a.getLastHurtByMobTimestamp()<0
            ||a.tickCount-a.getLastHurtByMobTimestamp()>48
            ||i==null||!ID.equals(i.getSkillId())||i.getSkill().getClass()!=ThrowerSkill.class||i.getModes()!=1
            ||i.isTemporarySkill()||i.shouldRemove()||!i.isToggled()||!Double.isFinite(i.getMastery())||i.getMastery()<0
            ||before&&(i.isMastered(a)||i.onCoolDown(0)||!i.canActivateSkill(a,0))||!i.canInteractSkill(a))return false;
        var s=SkillAPI.getSkillsFrom(a);var x=TensuraStorages.getExistenceFrom(a);var spell=(ThrowerSkill)i.getSkill();
        var cfg=ConfigRegistry.getConfig(UniqueSkillConfig.class).Thrower;
        return s!=null&&s.getSkill(ID).orElse(null)==i&&s.getHeldSkills().isEmpty()
            &&x!=null&&x.getHarvestTick()<=0&&x.getHarvestGiftTick()<=0
            &&(!before||Double.isFinite(x.getMagicule())&&x.getMagicule()>=COST)
            &&cfg.entityThrow==POWER&&spell.getMagiculeCost(a,i,0)==COST&&spell.getAuraCost(a,i,0)==0
            &&!SkillUtils.isSkillToggled(a,ExtraSkills.GRAVITY_MANIPULATION.get())&&!SkillUtils.isSkillToggled(a,ExtraSkills.GRAVITY_DOMINATION.get())
            &&l.players().stream().noneMatch(p->p.distanceToSqr(a)<48*48)
            &&l.getEntities(a,a.getBoundingBox().inflate(10),e->e instanceof Projectile p&&p.getOwner()==a&&p.isAlive()).isEmpty();
    }
    private static Vec3 impulse(Mob a,Mob t){
        return t.position().subtract(a.position()).add(0,.5,0).scale(1D/t.distanceTo(a)).normalize().scale(POWER);
    }
    private static boolean safe(ServerLevel l,Mob a,Mob t,Vec3 v){
        if(!Double.isFinite(v.lengthSqr())||Math.abs(v.length()-POWER)>.000001||v.y<0||v.y>.8
            ||t.getDeltaMovement().horizontalDistanceSqr()>.10)return false;
        Vec3 flat=v.multiply(1,0,1).normalize();
        AABB foot=t.getBoundingBox().inflate(.35,0,.35);
        AABB corridor=foot.expandTowards(flat.x*RUNWAY,7,flat.z*RUNWAY);
        if(!l.hasChunksAt(BlockPos.containing(corridor.minX,corridor.minY-1,corridor.minZ),
                        BlockPos.containing(corridor.maxX,corridor.maxY,corridor.maxZ))
                ||!l.getWorldBorder().isWithinBounds(corridor))return false;
        int y=t.blockPosition().getY()-1;
        for(int n=0;n<RUNWAY;n++){
            AABB span=foot.move(flat.scale(n)).expandTowards(flat.x,7,flat.z);
            if(!l.noCollision(t,span)||!l.getEntities(t,span,e->e!=a&&!e.isSpectator()&&e.isAlive()
                    &&(e instanceof LivingEntity||e.canBeCollidedWith())).isEmpty())return false;
            for(int x=(int)Math.floor(span.minX);x<=(int)Math.floor(span.maxX);x++)
                for(int z=(int)Math.floor(span.minZ);z<=(int)Math.floor(span.maxZ);z++){
                    var p=new BlockPos(x,y,z);var block=l.getBlockState(p);
                    if(!Block.isShapeFullBlock(block.getCollisionShape(l,p))||!l.getFluidState(p).isEmpty())return false;
                    for(int h=1;h<=7;h++)if(!l.getFluidState(p.above(h)).isEmpty())return false;
                }
        }
        return true;
    }
    private static boolean focus(Mob a,Mob t){return ObjectSelectionHelper.getTargetingEntity(a,4,false)==t;}
    static void tick(EntityTickEvent.Post e){
        if(!enabled()||e.getEntity().getClass()!=MarkLaurenEntity.class||!(e.getEntity() instanceof Mob a)
            ||!(a.level() instanceof ServerLevel l)||!l.getServer().isSameThread()||(a.tickCount&3)!=0||ACTIVE.get()!=null
            ||!(a.getTarget() instanceof Mob t)||l.getGameTime()-PAID.getOrDefault(a,-1000L)<80)return;
        var store=SkillAPI.getSkillsFrom(a);var i=store==null?null:store.getSkill(ID).orElse(null);
        if(!base(a,t,i,true))return;
        Vec3 v=impulse(a,t);if(!safe(l,a,t,v))return;
        var slot=NativeSlot.choose(a,i,0,true);if(slot==null||!slot.temporary())return;
        float yaw=a.getYRot(),pitch=a.getXRot(),head=a.getYHeadRot();
        try{
            a.lookAt(Anchor.EYES,t.getEyePosition());a.setYHeadRot(a.getYRot());
            if(!focus(a,t))return;
            slot.perform(a,i,0,()->{
                var f=new Input(a,t,i,slot.index(),v);
                ACTIVE.set(f);
                try{store.startHoldSkill(i,f.key,0);return f.moved;}
                catch(Declined ignored){return false;}
                finally{
                    ACTIVE.remove();
                    var it=store.getHeldSkills().iterator();
                    while(it.hasNext())if(it.next().matches(i.getSkill(),0,f.key)){
                        it.remove();i.getSkill().removeAttributeModifiers(i,a,0);
                    }
                }
            });
        }finally{a.setYRot(yaw);a.setXRot(pitch);a.setYHeadRot(head);}
    }
    private static Input scope(LivingEntity a){var f=ACTIVE.get();return f!=null&&f.a==a?f:null;}
    public static boolean scoped(LivingEntity a){return scope(a)!=null;}
    private static boolean check(Input f,ManasSkillInstance i,int mode,boolean before){
        var book=TensuraStorages.getAbilityFrom(f.a);
        return f.i==i&&mode==0&&base(f.a,f.t,i,before)&&book!=null&&book.isAbilityInActivePreset(f.key,i.getSkill(),0)
            &&f.v.distanceToSqr(impulse(f.a,f.t))<1e-9;
    }
    public static boolean store(LivingEntity a,ManasSkillInstance i,int key,int mode,BooleanSupplier original){
        var f=scope(a);
        if(f==null)return original.getAsBoolean();
        if(f.storing||f.i!=i||f.key!=key||mode!=0)return false;
        f.storing=true;try{return original.getAsBoolean();}finally{f.storing=false;}
    }
    public static void dispatch(LivingEntity a,ManasSkillInstance i,int key,int mode,Runnable original){
        var f=scope(a);if(f==null){original.run();return;}
        if(!f.storing||f.dispatching||f.key!=key||!check(f,i,mode,true)||!focus(f.a,f.t))return;
        f.dispatching=true;try{original.run();}finally{f.dispatching=false;}
    }
    public static boolean claim(LivingEntity a,ManasSkillInstance i,int key,int mode){
        var f=scope(a);if(f==null)return true;
        if(!f.dispatching||f.entered||f.key!=key||!check(f,i,mode,true)||!focus(f.a,f.t))return false;
        f.entered=true;return true;
    }
    public static boolean debit(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier original){
        var f=scope(a);if(f==null)return original.getAsBoolean();
        if(!f.entered||f.bill||!check(f,i,mode,true)||!focus(f.a,f.t)||!safe((ServerLevel)a.level(),f.a,f.t,f.v))return true;
        f.bill=true;
        var data=TensuraStorages.getExistenceFrom(a);
        double mp=data.getMagicule(),ap=data.getAura();
        if(original.getAsBoolean())return true;
        PAID.put(f.a,a.level().getGameTime());
        f.paid=Math.abs(mp-data.getMagicule()-COST)<1e-6&&ap==data.getAura();
        return !f.paid;
    }
    public static LivingEntity pick(LivingEntity actor,double range,boolean fluids,Supplier<LivingEntity> original){
        var f=scope(actor);if(f==null)return original.get();
        if(!f.paid||f.picked||range!=4||fluids||!check(f,f.i,0,false)||original.get()!=f.t)throw new Declined();
        f.picked=true;return f.t;
    }
    public static EventResult move(Entity t,Entity a,ManasSkillInstance i,Changeable<Vec3> request,Supplier<EventResult> original){
        var f=a instanceof LivingEntity actor?scope(actor):null;if(f==null)return original.get();
        if(!f.picked||f.offered||t!=f.t||!check(f,i,0,false)||request.get()==null
            ||request.get().distanceToSqr(f.v)>1e-9)return EventResult.interruptFalse();
        f.offered=true;
        var res=original.get();
        if(res.isFalse())return res;
        if(request.get()==null||request.get().distanceToSqr(f.v)>1e-9||!check(f,i,0,false)
                ||!focus(f.a,f.t)||!safe((ServerLevel)f.a.level(),f.a,f.t,f.v))return EventResult.interruptFalse();
        f.approved=true;return res;
    }
    public static void forbidItemBranch(LivingEntity a){if(scoped(a))throw new Declined();}
    public static boolean impulseAllowed(LivingEntity t,Vec3 v,LivingEntity a){
        var f=scope(a);if(f==null)return true;
        if(!f.approved||f.moved||f.t!=t||v==null||v.distanceToSqr(f.v)>1e-9||!check(f,f.i,0,false))throw new Declined();
        f.moved=true;return true;
    }
}
