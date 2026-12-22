package dev.tensura.aci;

import com.mojang.datafixers.util.Pair;
import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.manascore.skill.impl.TickingSkill;
import io.github.manasmods.tensura.ability.SkillUtils;
import io.github.manasmods.tensura.ability.magic.aspectual.space.EscapeMagic;
import io.github.manasmods.tensura.config.ability.magic.AspectualMagicConfig;
import io.github.manasmods.tensura.data.TensuraBlockTags;
import io.github.manasmods.tensura.entity.magic.MagicCircle;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.entity.variant.MagicCircleVariant;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.EnergyHelper;
import java.lang.ref.WeakReference;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;

/** Native Escape: paid anchor, then native charged return to the exact original anchor. */
public enum ScopedEscapeAnchor implements AciApi.Adapter {
    INPUT;
    public static final String IMPL="io.github.manasmods.tensura.ability.magic.aspectual.space.EscapeMagic";
    public interface Hook {}
    private static final ResourceLocation ID=ResourceLocation.parse("tensura:escape");
    private static final String X="circleX",Y="circleY",Z="circleZ",D="dimension",CIRCLE="MagicCircleID";
    private static final int CAST=100,LIFE=25,LEASE=600;
    private static final double COST=800D,RANGE=18D;
    private static final class Profile{
        static final boolean PIN=VerifiedLanes.pinnedCore()&&OfflinePackProjectileProfile.matchesManifest("/aci/profiles/skeleton-250.sha256",68);
    }
    private static final WeakHashMap<Mob,Anchor> ANCHORS=new WeakHashMap<>();
    private static final WeakHashMap<Mob,Hold> HOLDS=new WeakHashMap<>();
    private static final WeakHashMap<Mob,Long> RETRY=new WeakHashMap<>();
    private static final WeakHashMap<MagicCircle,Boolean> CIRCLES=new WeakHashMap<>();
    private static final ThreadLocal<Frame> SCOPE=new ThreadLocal<>();
    private record Anchor(WeakReference<ServerLevel> world,WeakReference<Mob> target,WeakReference<ManasSkillInstance> skill,
                          CompoundTag nativeData,Vec3 pos,int floorTop,long expires){}
    private static final class Hold{
        final WeakReference<Mob> t; final WeakReference<ManasSkillInstance> i;final Anchor anchor;
        final int key; final long born; TickingSkill held;
        Hold(Mob t,ManasSkillInstance i,Anchor anchor,int key,long born){
            this.t=new WeakReference<>(t);this.i=new WeakReference<>(i);this.anchor=anchor;this.key=key;this.born=born;
        }
    }
    private static final class Frame{
        final Mob a,t;final ManasSkillInstance i;final Hold hold;final ServerLevel w;
        final CompoundTag working;final Vec3 origin;final int floorTop;
        boolean entered,paying,attempted,paid,spawn,moved,revoked;MagicCircle visual;
        Frame(Mob a,Mob t,ManasSkillInstance i,Hold h){
            this.a=a;this.t=t;this.i=i;this.hold=h;this.w=(ServerLevel)a.level();origin=a.position();
            floorTop=h.anchor==null?floorTop(a):h.anchor.floorTop;
            working=h.anchor==null?new CompoundTag():h.anchor.nativeData.copy();
        }
    }
    private static final class Decline extends RuntimeException{Decline(){super(null,null,false,false);}}
    private static boolean shape(ManasSkillInstance i){
        return i!=null&&ID.equals(i.getSkillId())&&i.getModes()==1&&i.getSkill() instanceof Hook
            &&i.getSkill().getClass()==EscapeMagic.class;
    }
    static AciApi.Adapter adapter(ManasSkillInstance i){
        return Settings.enabled&&Settings.verifiedDefaults&&Settings.scopedEscapeAnchor&&!Settings.legacyNativeAdapters
            &&Profile.PIN&&StockCastOwnership.pinnedPair()&&shape(i)?INPUT:null;
    }
    private static boolean config(Mob a,ManasSkillInstance i){
        var root=ConfigRegistry.getConfig(AspectualMagicConfig.class);var c=root==null?null:root.Escape;
        var m=(EscapeMagic)i.getSkill();
        return c!=null&&c.castTime==CAST&&c.warpChargeTick==CAST&&c.magiculeCost==COST&&c.maxRange==500&&c.cooldown==10
            &&m.getDefaultCastTime()==CAST&&m.getCastingTime(i,a)==CAST&&m.getMagiculeCost(a,i,0)==COST&&m.getAuraCost(a,i,0)==0D;
    }
    private static boolean dataOwned(CompoundTag n){
        return n.contains(X)||n.contains(Y)||n.contains(Z)||n.contains(D)||n.getInt(CIRCLE)!=0;
    }
    private static boolean finite(Vec3 p){
        return Double.isFinite(p.x)&&Double.isFinite(p.y)&&Double.isFinite(p.z);
    }
    private static int floorTop(Mob a){return BlockPos.containing(a.position().add(0,-.22,0)).getY()+1;}
    private static boolean landing(Mob a,Vec3 p,int feetY){
        if(!(a.level() instanceof ServerLevel w)||!finite(p)||p.distanceToSqr(a.position())>400D)return false;
        // The provider records the circle at eye height, not the floor. Match its exact destination.
        if(p.y<feetY||p.y-feetY>2D||feetY<=w.getMinBuildHeight()||p.y+a.getBbHeight()>=w.getMaxBuildHeight())return false;
        AABB box=a.getBoundingBox().move(p.subtract(a.position())).inflate(.03,0,.03);
        AABB swept=new AABB(box.minX,feetY,box.minZ,box.maxX,box.maxY,box.maxZ);
        BlockPos low=BlockPos.containing(swept.minX,feetY-1,swept.minZ),high=BlockPos.containing(swept.maxX,swept.maxY,swept.maxZ);
        if(!w.getWorldBorder().isWithinBounds(swept)||!w.hasChunksAt(low,high)
           ||!w.noCollision(a,swept)||!w.getEntities(a,swept,e->e instanceof LivingEntity l&&l.isAlive()).isEmpty()
           ||w.players().stream().anyMatch(s->s.distanceToSqr(p)<48D*48D))return false;
        for(int x=low.getX();x<=high.getX();x++)for(int z=low.getZ();z<=high.getZ();z++){
            var floor=new BlockPos(x,feetY-1,z);var soil=w.getBlockState(floor);
            if(!soil.isFaceSturdy(w,floor,Direction.UP)||soil.is(TensuraBlockTags.SKILL_NOT_TELEPORTABLE)
                ||soil.is(Blocks.MAGMA_BLOCK)||soil.is(Blocks.CAMPFIRE)||soil.is(Blocks.SOUL_CAMPFIRE)
                ||!w.getFluidState(floor).isEmpty())return false;
            for(int y=feetY;y<=high.getY();y++){
                var volume=new BlockPos(x,y,z);
                if(!w.getBlockState(volume).isAir()||!w.getFluidState(volume).isEmpty())return false;
            }
        }
        return true;
    }
    private static boolean live(Mob a,Mob t,ManasSkillInstance i){
        if(adapter(i)==null||a.getClass()!=GoblinEntity.class||t.getClass()!=Zombie.class
            ||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()||t.level()!=w
            ||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t||a.getTarget()!=t||t.getTarget()!=a
            ||!a.isAlive()||!t.isAlive()||a.isBaby()||t.isBaby()||a.isNoAi()||t.isNoAi()||t.isInvulnerable()
            ||a.isPassenger()||a.isVehicle()||a.isSleeping()||a.isUsingItem()||a.isShiftKeyDown()||a.isInLiquid()
            ||a.distanceToSqr(t)>RANGE*RANGE||!a.hasLineOfSight(t)||!DragonDashes.floorPose(a)
            ||!Combat.eligibleBaseDelayedAttack(a,t)||!Combat.ordinaryMovementMob(a)||StockCastOwnership.blocksAci(a)||StockCastOwnership.blocksAci(t)
            ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)||!NativeOwnership.singleOwnerLane(a,t,null)
            ||NativeOrigins.changing(a)||NativeOrigins.changing(t)||SerpentLance.summoned(a)||SerpentLance.summoned(t)
            ||w.getNearestPlayer(a,48)!=null||w.getNearestPlayer(t,48)!=null||SkillUtils.shouldCancelTeleportation(a)
            ||i.isTemporarySkill()||i.isSubInstance()||i.shouldRemove()||i.isToggled()||i.isMastered(a)
            ||!Double.isFinite(i.getMastery())||i.getMastery()<0||!i.canInteractSkill(a)||i.onCoolDown(0)||!i.canActivateSkill(a,0)
            ||dataOwned(i.getOrCreateTag())||!config(a,i))return false;
        var book=SkillAPI.getSkillsFrom(a);return book!=null&&book.getSkill(ID).orElse(null)==i;
    }
    private static boolean reserve(Mob a){
        var ep=TensuraStorages.getExistenceFrom(a);double max=EnergyHelper.getMaxMagicule(a);
        return ep!=null&&Double.isFinite(max)&&max>0D&&Double.isFinite(ep.getMagicule())&&Double.isFinite(ep.getAura())
            &&ep.getMagicule()>=COST+Math.max(1D,max*.1);
    }
    private static Anchor anchor(Mob a){
        var k=ANCHORS.get(a);
        if(k!=null&&(k.world.get()!=a.level()||a.level().getGameTime()>k.expires||k.target.get()!=a.getTarget()||k.skill.get()==null)){
            ANCHORS.remove(a,k);return null;
        }
        return k;
    }
    private static boolean phase(Mob a,Mob t,ManasSkillInstance i,Anchor k,boolean budget){
        if(!live(a,t,i)||k!=anchor(a))return false;
        if(k==null)return a.getHealth()>=a.getMaxHealth()*.55F&&a.distanceToSqr(t)>=16D
            &&(!budget||reserve(a))&&Math.abs(a.getY()-floorTop(a))<.01D&&landing(a,a.getEyePosition(),floorTop(a));
        if(k.skill.get()!=i||a.getHealth()>a.getMaxHealth()*.55F||a.distanceToSqr(k.pos)<16D)return false;
        return Math.sqrt(t.distanceToSqr(k.pos.x,k.pos.y,k.pos.z))>=a.distanceTo(t)+3D&&landing(a,k.pos,k.floorTop);
    }
    private static Hold liveHold(Mob a){
        var h=HOLDS.get(a);if(h==null)return null;
        var s=SkillAPI.getSkillsFrom(a);
        if(s==null||h.held==null||!s.getHeldSkills().contains(h.held)||a.level().getGameTime()-h.born>110){
            HOLDS.remove(a,h);return null;
        }
        return h;
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        if(!(a.getTarget() instanceof Mob t))return false;
        var h=liveHold(a);
        if(h!=null)return h.t.get()==t&&h.i.get()==i&&phase(a,t,i,h.anchor,true);
        return a.level().getGameTime()>=RETRY.getOrDefault(a,0L)&&phase(a,t,i,anchor(a),true);
    }
    @Override public AciApi.Role role(){return AciApi.Role.CONTROL;}
    @Override public boolean defensive(){return true;}
    @Override public int mode(){return 0;}
    @Override public int castTicks(Mob a,ManasSkillInstance i){return CAST;}
    @Override public double range(Mob a,ManasSkillInstance i){return RANGE;}
    @Override public double priority(){return 84D;}
    @Override public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    @Override public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return a.getTarget()==t&&candidate(a,i);}
    @Override public double estimatedMagiculeCost(Mob a,LivingEntity t,ManasSkillInstance i,double base){return anchor(a)==null?COST:0D;}
    static boolean press(Mob a,LivingEntity t,ManasSkillInstance i,int key,BooleanSupplier original){
        var book=SkillAPI.getSkillsFrom(a);if(book==null||!book.getHeldSkills().isEmpty()||!(t instanceof Mob foe)
            ||a.getTarget()!=t||!candidate(a,i))return false;
        var h=new Hold(foe,i,anchor(a),key,a.level().getGameTime());
        if(!original.getAsBoolean())return false;
        var matches=book.getHeldSkills().stream().filter(p->p.matches(i.getSkill(),0,key)).toList();
        if(matches.size()!=1)return false;
        h.held=matches.get(0);HOLDS.put(a,h);return true;
    }
    static void finish(Mob a,ManasSkillInstance i){
        var h=HOLDS.get(a);if(h!=null&&h.i.get()==i)HOLDS.remove(a,h);
    }
    static boolean release(Mob a,LivingEntity t,ManasSkillInstance i,int key,Runnable original){
        var h=liveHold(a);
        if(SCOPE.get()!=null||h==null||!(t instanceof Mob foe)||h.t.get()!=foe||h.i.get()!=i||h.key!=key
            ||h.held.getDuration()!=CAST||a.level().getGameTime()-h.born<CAST-1||!phase(a,foe,i,h.anchor,true))return false;
        var f=new Frame(a,foe,i,h);SCOPE.set(f);
        boolean success=false;
        try{
            original.run();
            if(h.anchor!=null){
                success=f.moved&&i.getCoolDown(0)==10&&!f.working.contains(X);
                if(f.moved)ANCHORS.remove(a,h.anchor);
                return success;
            }
            if(!f.paid||f.visual==null||!f.spawn||!f.working.contains(X)||!f.working.contains(Y)||!f.working.contains(Z)
                ||f.visual.isFollowingPosition()||!f.w.dimension().location().toString().equals(f.working.getString(D))
                ||f.working.getInt(CIRCLE)!=f.visual.getId())return false;
            var p=new Vec3(f.working.getDouble(X),f.working.getDouble(Y),f.working.getDouble(Z));
            if(!p.equals(f.visual.position())||!p.equals(a.getEyePosition())||!landing(a,p,f.floorTop))return false;
            ANCHORS.put(a,new Anchor(new WeakReference<>(f.w),new WeakReference<>(foe),new WeakReference<>(i),f.working,p,f.floorTop,f.w.getGameTime()+LEASE));
            success=true;return true;
        }catch(Decline declined){return false;}
        finally{
            SCOPE.remove();HOLDS.remove(a,h);
            if(f.entered)RETRY.put(a,f.w.getGameTime()+(!success&&f.attempted?300:40));
            if(!success&&f.visual!=null&&f.visual.getOwner()==a)f.visual.discard();
        }
    }
    private static Frame frame(LivingEntity a){
        var f=SCOPE.get();return f!=null&&f.a==a?f:null;
    }
    private static boolean authority(Frame f,boolean budget){
        var slots=TensuraStorages.getAbilityFrom(f.a);
        return !f.revoked&&f.a.level()==f.w&&f.a.position().equals(f.origin)&&phase(f.a,f.t,f.i,f.hold.anchor,budget)
            &&slots!=null&&slots.isAbilityInActivePreset(f.hold.key,f.i.getSkill(),0);
    }
    public static boolean claim(ManasSkillInstance i,LivingEntity a,int ticks,int key,int mode){
        var f=frame(a);if(f==null)return true;
        if(f.entered||f.i!=i||ticks!=CAST||key!=f.hold.key||mode!=0||!authority(f,true))return false;
        f.entered=true;return true;
    }
    public static void nativeRelease(ManasSkillInstance i,LivingEntity a,int ticks,int key,int mode,Runnable original){
        if(!claim(i,a,ticks,key,mode))return;
        try{original.run();}catch(Decline declined){
            // Abort within the native skill body, so ManasCore STILL clears held modifiers.
        }
    }
    public static CompoundTag nativeData(ManasSkillInstance i,Supplier<CompoundTag> original){
        var f=SCOPE.get();return f!=null&&f.entered&&f.i==i?f.working:original.get();
    }
    public static boolean debit(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier original){
        var f=frame(a);if(f==null)return original.getAsBoolean();
        if(f.i!=i||mode!=0||!f.entered||f.hold.anchor!=null||f.paying||f.attempted||!authority(f,true))return true;
        f.paying=f.attempted=true;
        try{
            var ep=TensuraStorages.getExistenceFrom(a);if(ep==null)return true;
            double mp=ep.getMagicule(),ap=ep.getAura();
            if(!Double.isFinite(mp)||!Double.isFinite(ap)||original.getAsBoolean())return true;
            f.paid=TensuraStorages.getExistenceFrom(a)==ep&&Double.isFinite(ep.getMagicule())
                &&Math.abs(mp-ep.getMagicule()-COST)<1e-5&&ep.getAura()==ap;
            return !f.paid;
        }finally{f.paying=false;}
    }
    public static MagicCircle visual(LivingEntity a,ManasSkillInstance i,CompoundTag tag,MagicCircleVariant variant,boolean spinning,int mode,
                                     float size,float look,Vec3 offset,Pair<Double,Double> costs,int life,Supplier<MagicCircle> original){
        var f=frame(a);if(f==null)return original.get();
        if(!f.entered||!f.paid||f.spawn||f.hold.anchor!=null||f.i!=i||f.working!=tag||dataOwned(tag)||mode!=0||life!=LIFE
            ||variant!=MagicCircleVariant.SPACE||!spinning||size!=a.getBbWidth()*2||look!=0F||!Vec3.ZERO.equals(offset)
            ||costs.getFirst()!=0D||costs.getSecond()!=COST||!authority(f,false))throw new Decline();
        f.spawn=true;
        var v=original.get();f.visual=v;
        if(v==null||v.getOwner()!=a||v.level()!=f.w||f.w.getEntity(v.getUUID())!=v||!a.getEyePosition().equals(v.position()))throw new Decline();
        return v;
    }
    public static boolean insert(LivingEntity a,CompoundTag tag,Entity e,BooleanSupplier original){
        var f=frame(a);if(f==null||f.working!=tag)return original.getAsBoolean();
        if(!f.spawn||!(e instanceof MagicCircle v)||v.getOwner()!=a||!a.getEyePosition().equals(v.position())||!authority(f,false))return false;
        f.visual=v;CIRCLES.put(v,Boolean.TRUE);
        return original.getAsBoolean();
    }
    public static boolean noSave(Entity e){return e instanceof MagicCircle m&&CIRCLES.containsKey(m);}
    public static Object destination(Object destination,LivingEntity actor){
        var f=frame(actor);if(f==null)return destination;
        if(!f.entered||f.hold.anchor==null||!f.hold.anchor.pos.equals(destination)||!authority(f,false))throw new Decline();
        return destination;
    }
    public static void move(LivingEntity a,double x,double y,double z,Runnable original){
        var f=frame(a);if(f==null){original.run();return;}
        var p=new Vec3(x,y,z);
        if(!f.entered||f.moved||f.hold.anchor==null||!f.hold.anchor.pos.equals(p)||!authority(f,false))throw new Decline();
        original.run();
        if(!a.position().equals(p))throw new Decline();
        f.moved=true;
    }
    static void leave(EntityLeaveLevelEvent e){
        if(e.getEntity() instanceof Mob a)revoke(a);
        // Retain the weak no-save mark while any vanilla callback still holds the visual.
    }
    static void target(LivingChangeTargetEvent e){
        if(!e.isCanceled()&&e.getEntity() instanceof Mob a&&e.getNewAboutToBeSetTarget()!=a.getTarget())revoke(a);
        var f=SCOPE.get();
        if(f!=null&&!e.isCanceled()&&e.getEntity()==f.t&&e.getNewAboutToBeSetTarget()!=f.a)f.revoked=true;
    }
    private static void revoke(Mob a){
        ANCHORS.remove(a);HOLDS.remove(a); var f=frame(a);if(f!=null)f.revoked=true;
    }
}
