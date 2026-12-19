package dev.tensura.aci;

import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.manascore.skill.impl.SkillStorage;
import io.github.manasmods.tensura.ability.SkillUtils;
import io.github.manasmods.tensura.ability.skill.extra.SpatialMotionSkill;
import io.github.manasmods.tensura.config.ability.skill.ExtraSkillConfig;
import io.github.manasmods.tensura.config.ability.skill.UniqueSkillConfig;
import io.github.manasmods.tensura.ability.skill.unique.TravelerSkill;

import io.github.manasmods.tensura.data.TensuraBlockTags;
import io.github.manasmods.tensura.entity.human.MaiFurukiEntity;
import io.github.manasmods.tensura.registry.item.TensuraToolItems;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.ObjectSelectionHelper;
import java.lang.ref.WeakReference;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/** Shared native landing, custody and debit checks for Mai's two independent grounded retreat reactions. */
public final class MaiSpatialBlink {
    static final ResourceLocation ID=ResourceLocation.parse("tensura:spatial_motion");
    static final ResourceLocation TRAVELER=ResourceLocation.parse("tensura:traveler");
    private static final ResourceLocation MAI=ResourceLocation.parse("tensura:mai_furuki");
    private static final ThreadLocal<Frame> FRAME=new ThreadLocal<>();
    private static final WeakHashMap<Mob,Hurt> HURTS=new WeakHashMap<>();
    private static final WeakHashMap<Mob,Long> SPENT=new WeakHashMap<>();
    private record Hurt(WeakReference<Mob> foe,Vec3 impact,long instant,boolean traveler){}
    private static final class Frame {
        final Mob actor,foe; final ManasSkillInstance skill; final SkillStorage book;
        final NativeSlot slot; final Hurt hurt; final BlockPos feet;
        boolean store, dispatch, read, debit, warp, moved;
        Frame(Mob a,Mob t,ManasSkillInstance i,SkillStorage b,NativeSlot s,Hurt h,BlockPos p){
            actor=a;foe=t;skill=i;book=b;slot=s;hurt=h;feet=p;
        }
    }
    public static final class Declined extends RuntimeException {Declined(){super(null,null,false,false);}}
    private MaiSpatialBlink(){}
    private static ResourceLocation id(Entity e){return BuiltInRegistries.ENTITY_TYPE.getKey(e.getType());}
    private static boolean enabled(){return (Settings.maiBlink||Settings.maiTraveler)&&Settings.enabled&&Settings.verifiedDefaults&&!Settings.legacyNativeAdapters;}
    private static boolean live(Mob a,ServerLevel l){
        return a.level()==l&&l.getEntity(a.getUUID())==a&&a.isAlive()&&!a.isRemoved()
            &&!a.isNoAi()&&!a.isBaby()&&!a.isPassenger()&&!a.isVehicle()&&!a.isSleeping()
            &&!Combat.operatorDisabled(a)&&!Settings.blocked.contains(id(a).toString())
            &&NativeOwnership.confirmedUnowned(a)&&!StockCastOwnership.blocksAci(a)&&!SerpentLance.summoned(a);
    }
    private static boolean originalFoe(Mob a,Mob t,ServerLevel l){
        return a.getTarget()==t&&id(t).getNamespace().equals("minecraft")&&live(t,l)
            &&VerifiedLanes.fieldOpponent(a,t)&&Combat.currentHostile(a)==t;
    }
    static void damaged(LivingDamageEvent.Post e){
        if(!enabled()||!(e.getEntity() instanceof MaiFurukiEntity a)||a.getClass()!=MaiFurukiEntity.class
            ||!(a.level() instanceof ServerLevel l)||!l.getServer().isSameThread()
            ||!Float.isFinite(e.getNewDamage())||e.getNewDamage()<=0)return;
        HURTS.remove(a);
        var s=e.getSource();
        if(!(s.getEntity() instanceof Mob t)||!OfflinePackProjectileProfile.matches()||!VerifiedLanes.pinnedCore()
            ||!live(a,l)||!originalFoe(a,t,l))return;
        // Mai's native Traveler actively reroutes ordinary incoming projectiles; do not compete.
        if(s.getDirectEntity()!=t||!s.is(DamageTypes.MOB_ATTACK))return;
        boolean traveler=Settings.maiTraveler&&a.getHealth()>a.getMaxHealth()*.45F;
        if(traveler||Settings.maiBlink)
            HURTS.put(a,new Hurt(new WeakReference<>(t),a.position(),l.getGameTime(),traveler));
    }
    private static boolean candidate(Mob a,Mob t,ManasSkillInstance i,Hurt h,boolean energy){
        if(!enabled()||a.getClass()!=MaiFurukiEntity.class||!MAI.equals(id(a))
            ||!(a.level() instanceof ServerLevel l)||!l.getServer().isSameThread()
            ||!OfflinePackProjectileProfile.matches()||!VerifiedLanes.pinnedCore()
            ||!(Settings.namespaces.contains("tensura")||Settings.entities.contains(MAI.toString()))
            ||!live(a,l)||!originalFoe(a,t,l)||!a.onGround()||a.isInWaterOrBubble()||a.isShiftKeyDown()
            ||a.isUsingItem()||!a.getMainHandItem().is(TensuraToolItems.LONG_SPIDER_BOW.get())
            ||SkillUtils.shouldCancelTeleportation(a)||h==null||HURTS.get(a)!=h||h.foe.get()!=t
            ||l.getGameTime()-h.instant<1||l.getGameTime()-h.instant>(h.traveler?26:55)||a.position().distanceToSqr(h.impact)>2.25
            ||i==null||i.isTemporarySkill()||i.shouldRemove()
            ||!Double.isFinite(i.getMastery())||i.getMastery()<0||i.isMastered(a)
            ||i.onCoolDown(0)||!i.canInteractSkill(a)||!i.canActivateSkill(a,0))return false;
        var b=SkillAPI.getSkillsFrom(a);
        if(b==null||b.getSkill(h.traveler?TRAVELER:ID).orElse(null)!=i)return false;
        double gap=a.distanceToSqr(t);
        if(h.traveler){
            var cfg=ConfigRegistry.getConfig(UniqueSkillConfig.class).Traveler;
            if(!Settings.maiTraveler||gap<1||gap>12.25||!a.hasLineOfSight(t)
                ||a.getHealth()<=a.getMaxHealth()*.45F||a.getHealth()>a.getMaxHealth()*.80F||!TRAVELER.equals(i.getSkillId())||i.getSkill().getClass()!=TravelerSkill.class
                ||i.getModes()!=5||!i.isToggled()||cfg.motionRange!=200||cfg.motionCooldown!=5||cfg.magiculeCostMotion!=5)return false;
        }else{
            var cfg=ConfigRegistry.getConfig(ExtraSkillConfig.class).SpatialMotion;
            if(!Settings.maiBlink||gap<1||gap>12.25||a.getHealth()>a.getMaxHealth()*.45F||!ID.equals(i.getSkillId())
                ||i.getSkill().getClass()!=SpatialMotionSkill.class||i.getModes()!=2||i.isToggled()
                ||cfg.blinkRange!=30||cfg.blinkCooldown!=5||cfg.magiculeCost!=10
                ||((SpatialMotionSkill)i.getSkill()).getAuraCost(a,i,0)!=0)return false;
        }
        return !energy||l.getGameTime()-SPENT.getOrDefault(a,-1000L)>=100;
    }
    private static Vec3 landing(BlockPos p){return new Vec3(p.getX()+.5,p.getY(),p.getZ()+.5);}
    private static Vec3 aim(BlockPos p){return landing(p).add(0,-.025,0);}
    private static float distance(Mob a,BlockPos p){return (float)Math.sqrt(a.distanceToSqr(p.getX(),p.getY(),p.getZ()));}
    private static boolean match(BlockPos p,BlockHitResult r){
        return r!=null&&r.getType()==HitResult.Type.BLOCK&&r.getDirection()==Direction.UP&&r.getBlockPos().equals(p.below());
    }
    private static double price(Mob a,BlockPos p,boolean traveler){
        return traveler?5.0*Math.sqrt(a.distanceToSqr(p.getX(),p.getY(),p.getZ())):distance(a,p)*10.0;
    }
    private static boolean safe(Mob a,Mob t,BlockPos p,boolean traveler){
        if(!(a.level() instanceof ServerLevel l)||p.getY()!=a.blockPosition().getY()||!l.getWorldBorder().isWithinBounds(p)
            ||!l.hasChunksAt(p.offset(-1,-1,-1),p.offset(1,2,1)))return false;
        var dst=landing(p);double away=t.distanceToSqr(dst),move=a.distanceToSqr(dst);
        if(move<(traveler?16:9)||move>37||away<a.distanceToSqr(t)+16||away>90
            ||l.players().stream().anyMatch(x->x.distanceToSqr(dst)<256||x.distanceToSqr(a)<256))return false;
        var below=l.getBlockState(p.below());
        if(!below.isFaceSturdy(l,p.below(),Direction.UP)||!below.getFluidState().isEmpty()
            ||below.is(TensuraBlockTags.LABYRINTH_BLOCKS)||below.is(TensuraBlockTags.SKILL_NOT_TELEPORTABLE))return false;
        for(int y=0;y<2;y++)if(!l.getBlockState(p.above(y)).isAir())return false;
        var box=a.getBoundingBox().move(dst.subtract(a.position())).inflate(.06,0,.06);
        return l.noCollision(a,box)&&l.getEntities(a,box,e->e.isAlive()&&!e.isSpectator()).isEmpty()
            &&match(p,l.clip(new ClipContext(a.getEyePosition(),aim(p),ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,a)));
    }
    private static BlockPos choose(Mob a,Mob t,boolean traveler){
        var away=a.position().subtract(t.position()).multiply(1,0,1).normalize();
        var across=new Vec3(-away.z,0,away.x);
        for(int d:new int[]{5,4,3})for(int n:new int[]{0,-1,1}){
            var p=BlockPos.containing(a.position().add(away.scale(d)).add(across.scale(n)));
            if(safe(a,t,p,traveler))return p;
        }
        return null;
    }
    private static boolean ready(Frame f,boolean energy){
        var a=f.actor;
        if(!candidate(a,f.foe,f.skill,f.hurt,energy)||!safe(a,f.foe,f.feet,f.hurt.traveler))return false;
        var ab=TensuraStorages.getAbilityFrom(a);
        if(ab==null||ab.getActivePreset()!=f.slot.preset()||!ab.isAbilityInActivePreset(f.slot.index(),f.skill.getSkill(),0))return false;
        if(!energy)return true;
        var x=TensuraStorages.getExistenceFrom(a);
        return x!=null&&Double.isFinite(x.getMagicule())&&x.getMagicule()>=price(a,f.feet,f.hurt.traveler);
    }
    static void tick(EntityTickEvent.Post e){
        if(!enabled()||FRAME.get()!=null||!(e.getEntity() instanceof MaiFurukiEntity a)
            ||(a.tickCount&7)!=0||!(a.getTarget() instanceof Mob t))return;
        var h=HURTS.get(a);
        if(h==null)return;
        var b=SkillAPI.getSkillsFrom(a);var i=b==null?null:b.getSkill(h.traveler?TRAVELER:ID).orElse(null);
        if(!candidate(a,t,i,h,true)||!b.getHeldSkills().isEmpty())return;
        var ab=TensuraStorages.getAbilityFrom(a);
        if(ab==null||ab.getAbilitySlots(ab.getActivePreset()).stream().anyMatch(v->v.getSkill()==i.getSkill()))return;
        var p=choose(a,t,h.traveler);var slot=NativeSlot.choose(a,i,0,true);
        if(p==null||slot==null||!slot.temporary())return;
        var frame=new Frame(a,t,i,b,slot,h,p);
        float yaw=a.getYRot(),pitch=a.getXRot(),head=a.getYHeadRot();
        a.lookAt(EntityAnchorArgument.Anchor.EYES,aim(p));a.setYHeadRot(a.getYRot());
        float aimedY=a.getYRot(),aimedX=a.getXRot(),aimedHead=a.getYHeadRot();
        FRAME.set(frame);
        try{slot.perform(a,i,0,()->ready(frame,true)&&b.startHoldSkill(i,slot.index(),0));}
        finally {
            FRAME.remove();
            if(frame.debit)HURTS.remove(a,h);
            if(a.getYRot()==aimedY&&a.getXRot()==aimedX&&a.getYHeadRot()==aimedHead){
                a.setYRot(yaw);a.setXRot(pitch);a.setYHeadRot(head);
            }
            var held=b.getHeldSkills().iterator();
            while(held.hasNext())if(held.next().matches(i.getSkill(),0,slot.index())){
                held.remove();i.getSkill().removeAttributeModifiers(i,a,0);
            }
        }
    }
    private static Frame scope(LivingEntity a){var f=FRAME.get();return f!=null&&f.actor==a?f:null;}
    public static boolean scoped(LivingEntity a){return scope(a)!=null;}
    public static boolean store(LivingEntity a,ManasSkillInstance i,int key,int mode,BooleanSupplier nativeStore){
        var f=scope(a);
        if(f==null||f.store||f.skill!=i||f.slot.index()!=key||mode!=0)return false;
        f.store=true;
        try{return nativeStore.getAsBoolean()&&f.moved;}
        catch(Declined rejected){return false;}
    }
    public static void press(LivingEntity a,ManasSkillInstance i,int key,int mode,Runnable nativePress){
        var f=scope(a);
        if(f==null||!f.store||f.dispatch||f.skill!=i||f.slot.index()!=key||mode!=0
            ||!ready(f,true)||!match(f.feet,ObjectSelectionHelper.getPlayerPOVHitResult(a.level(),a,ClipContext.Fluid.NONE,f.hurt.traveler?200D:30D)))throw new Declined();
        f.dispatch=true;nativePress.run();
    }
    public static BlockHitResult nativeHit(Entity a,double range,BlockHitResult nativeResult){
        var f=FRAME.get();
        if(f!=null&&f.actor==a){
            if(!f.dispatch||f.read||range!=(f.hurt.traveler?200:30)||!match(f.feet,nativeResult)||!ready(f,true))throw new Declined();
            f.read=true;
        }
        return nativeResult;
    }
    public static boolean debit(LivingEntity a,ManasSkillInstance i,int mode,float scale,BooleanSupplier nativeDebit){
        var f=scope(a);
        if(f==null)return nativeDebit.getAsBoolean();
        if(f.hurt.traveler||!f.dispatch||!f.read||f.debit||f.skill!=i||mode!=0||scale!=distance(f.actor,f.feet)||!ready(f,true))return true;
        var x=TensuraStorages.getExistenceFrom(a);double mp=x.getMagicule(),ap=x.getAura();
        if(nativeDebit.getAsBoolean())return true;
        double used=mp-x.getMagicule();
        f.debit=used>0; // budget spacing even if a native plugin changed the cost
        if(f.debit)SPENT.put(f.actor,a.level().getGameTime());
        return Math.abs(used-scale*10.0)>.0001||Math.abs(ap-x.getAura())>.0001;
    }
    public static boolean debitTraveler(LivingEntity a,double aura,double mp,BooleanSupplier nativeDebit){
        var f=scope(a);if(f==null)return nativeDebit.getAsBoolean();
        if(!f.hurt.traveler||!f.dispatch||!f.read||f.debit||aura!=0
            ||Math.abs(mp-price(f.actor,f.feet,true))>1e-8||!ready(f,true))return true;
        var x=TensuraStorages.getExistenceFrom(a);double before=x.getMagicule(),ap=x.getAura();
        if(nativeDebit.getAsBoolean())return true;
        double used=before-x.getMagicule();f.debit=used>0;
        if(f.debit)SPENT.put(f.actor,a.level().getGameTime());
        return Math.abs(used-mp)>.0001||Math.abs(ap-x.getAura())>.0001;
    }
    public static boolean authorizeDestination(LivingEntity a,double x,double y,double z){
        var f=scope(a);return f==null||f.warp&&!f.moved&&new Vec3(x,y,z).equals(landing(f.feet))&&ready(f,false);
    }
    public static void warp(LivingEntity a,double x,double y,double z,Runnable nativeWarp){
        var f=scope(a);
        if(f==null){nativeWarp.run();return;}
        if(!f.debit||f.warp||!new Vec3(x,y,z).equals(landing(f.feet))||!ready(f,false))throw new Declined();
        f.warp=true; nativeWarp.run();
        if(f.actor.position().distanceToSqr(landing(f.feet))>.0001)throw new Declined();
        f.moved=true;
    }
}
