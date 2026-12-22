package dev.tensura.aci;

import dev.architectury.event.EventResult;
import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.manascore.skill.impl.SkillStorage;
import io.github.manasmods.tensura.ability.skill.extra.MolecularManipulationSkill;
import io.github.manasmods.tensura.config.ability.skill.ExtraSkillConfig;
import io.github.manasmods.tensura.data.TensuraEntityTags;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.ObjectSelectionHelper;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;

/** Native ENTITY mode: one stock movement pulse; no block branch, stored target, cooldown or charge. */
public enum ScopedMolecularControl implements AciApi.Adapter {
    INPUT;
    public static final String TYPE="io.github.manasmods.tensura.ability.skill.extra.MolecularManipulationSkill";
    public interface Hook {}
    private static final ResourceLocation ID=ResourceLocation.parse("tensura:molecular_manipulation");
    private static final int MODE=1;
    private static final double RAY=30D, REACH=8D;
    private static final ThreadLocal<Pulse> SCOPE=new ThreadLocal<>();
    private static final WeakHashMap<Mob,Long> NEXT=new WeakHashMap<>();
    private static final class Pack {
        static final boolean PIN=VerifiedLanes.pinnedCore()&&OfflinePackProjectileProfile.matchesManifest("/aci/profiles/skeleton-250.sha256",68)&&StockCastOwnership.pinnedPair();
    }
    private static final class Deny extends RuntimeException{
        Deny(){super(null,null,false,false);}
    }
    private static final class Pulse{
        final Mob a,t;final ManasSkillInstance i;final SkillStorage book;final ServerLevel w;final int key;
        final CompoundTag original,work;
        final Vec3 origin,foeOrigin;
        final double range,mp,ap;
        boolean storing,dispatch,pressing,pressRan,ray,opening,holding,moved,fall,marked,eventSeen,eventAllowed,
            releasing,releaseDispatch,releaseRan,cancelled;
        Pulse(Mob a,Mob t,ManasSkillInstance i,SkillStorage b,int key,double mp,double ap){
            this.a=a;this.t=t;this.i=i;book=b;this.key=key;this.mp=mp;this.ap=ap;w=(ServerLevel)a.level();
            original=i.getOrCreateTag();work=original.copy();origin=a.position();foeOrigin=t.position();
            range=(int)Math.min(RAY,t.position().subtract(a.getEyePosition()).length());
        }
        boolean still(){
            var slots=TensuraStorages.getAbilityFrom(a);
            var budget=TensuraStorages.getExistenceFrom(a);
            return !cancelled&&a.level()==w&&a.position().equals(origin)&&t.position().equals(foeOrigin)
                &&live(a,t,i)&&SkillAPI.getSkillsFrom(a)==book&&i.getOrCreateTag()==original
                &&budget!=null&&budget.getMagicule()==mp&&budget.getAura()==ap&&slots!=null
                &&slots.isAbilityInActivePreset(key,i.getSkill(),MODE);
        }
        boolean held(){
            return book.getHeldSkills().size()==1&&book.getHeldSkills().stream()
                .anyMatch(h->h.matches(i.getSkill(),MODE,key)&&h.getDuration()==0);
        }
        boolean locked(){
            return work.hasUUID("target")&&work.getUUID("target").equals(t.getUUID())&&work.getDouble("range")==range;
        }
        Vec3 stockVector(){
            var look=a.getViewVector(1F).scale(range);
            return new Vec3(a.getX()+look.x,a.getEyeY()+look.y,a.getZ()+look.z).subtract(t.position()).normalize().scale(.5D);
        }
    }
    static ScopedMolecularControl adapter(ManasSkillInstance i){
        if(i==null||!Settings.enabled||!Settings.verifiedDefaults||!Settings.scopedMolecularControl
            ||Settings.legacyNativeAdapters||!Pack.PIN||!ID.equals(i.getSkillId())||i.getModes()!=2||!(i.getSkill() instanceof Hook)
            ||i.getSkill().getClass()!=MolecularManipulationSkill.class
            ||!"molecular_manipulation.entity".equals(((MolecularManipulationSkill)i.getSkill()).getModeId(i,MODE)))return null;
        return INPUT;
    }
    private static boolean cfg(Mob a,ManasSkillInstance i){
        var cfg=ConfigRegistry.getConfig(ExtraSkillConfig.class);
        var c=cfg==null?null:cfg.MolecularManipulation;
        var m=(MolecularManipulationSkill)i.getSkill();
        return c!=null&&c.magiculeCost==5D&&c.maxRange==RAY&&c.maxSize==1D&&c.maxSizeMastered==2D
            &&m.getMagiculeCost(a,i,MODE)==5D&&m.getAuraCost(a,i,MODE)==0D;
    }
    private static boolean live(Mob a,Mob t,ManasSkillInstance i){
        if(adapter(i)==null||a.getClass()!=GoblinEntity.class||t.getClass()!=Zombie.class
            ||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()||t.level()!=w
            ||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t||a.getTarget()!=t||t.getTarget()!=a
            ||!a.isAlive()||!t.isAlive()||a.isBaby()||t.isBaby()||a.isNoAi()||t.isNoAi()
            ||a.isPassenger()||a.isVehicle()||a.isUsingItem()||a.isShiftKeyDown()||a.isSleeping()||a.isInLiquid()
            ||t.isPassenger()||t.isVehicle()||t.isInvulnerable()||!t.isPickable()||t.isInLiquid()||t.isNoGravity()||!t.onGround()
            ||t.getType().is(TensuraEntityTags.NO_FORCED_MOVE)||t.getType().is(TensuraEntityTags.FULL_GRAVITY_CONTROL)
            ||!a.canAttack(t)||a.isAlliedTo(t)||t.isAlliedTo(a)||!a.hasLineOfSight(t)||!a.onGround()
            ||a.distanceToSqr(t)<9D||a.distanceToSqr(t)>REACH*REACH||Math.abs(a.getY()-t.getY())>.12
            ||!Combat.eligibleBaseDelayedAttack(a,t)||!Combat.ordinaryMovementMob(a)||StockCastOwnership.blocksAci(a)
            ||NativeOrigins.changing(a)||NativeOrigins.changing(t)||SerpentLance.summoned(a)||SerpentLance.summoned(t)
            ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)||!NativeOwnership.singleOwnerLane(a,t,null)
            ||w.getNearestPlayer(a,48)!=null||w.getNearestPlayer(t,48)!=null||i.isTemporarySkill()||i.isSubInstance()
            ||i.shouldRemove()||i.isToggled()||!i.isMastered(a)||!Double.isFinite(i.getMastery())||i.getMastery()<0
            ||i.getOrCreateTag().contains("target")||!i.canInteractSkill(a)||i.onCoolDown(MODE)||!i.canActivateSkill(a,MODE))return false;
        var b=SkillAPI.getSkillsFrom(a);
        double size=t.getBoundingBox().getSize();
        return b!=null&&b.getSkill(ID).orElse(null)==i&&Double.isFinite(size)&&size>0D&&size<=2D&&cfg(a,i);
    }
    private static boolean room(Mob t){
        var w=(ServerLevel)t.level();var box=t.getBoundingBox();
        // Envelope exceeds a single .5 lift impulse: dry full floor and three blocks of headroom.
        AABB all=new AABB(box.minX-1.5D,box.minY+.03D,box.minZ-1.5D,box.maxX+1.5D,box.maxY+3D,box.maxZ+1.5D);
        var l=BlockPos.containing(all.minX,all.minY,all.minZ);var h=BlockPos.containing(all.maxX,all.maxY,all.maxZ);
        if(l.getY()<=w.getMinBuildHeight()||h.getY()>=w.getMaxBuildHeight()||!w.getWorldBorder().isWithinBounds(all)
            ||!w.hasChunksAt(l,h)||!w.noCollision(t,all)||!w.getEntitiesOfClass(LivingEntity.class,all,e->e!=t&&e.isAlive()).isEmpty())return false;
        for(int x=l.getX();x<=h.getX();x++)for(int z=l.getZ();z<=h.getZ();z++){
            var floor=new BlockPos(x,l.getY()-1,z);var f=w.getBlockState(floor);
            if(!f.isFaceSturdy(w,floor,Direction.UP)||!w.getFluidState(floor).isEmpty()
                ||!(f.is(Blocks.STONE)||f.is(Blocks.COBBLESTONE)||f.is(Blocks.DEEPSLATE)||f.is(Blocks.GRASS_BLOCK)||f.is(Blocks.DIRT)))return false;
            for(int y=l.getY();y<=h.getY();y++)if(!w.getBlockState(new BlockPos(x,y,z)).isAir())return false;
        }
        return true;
    }
    private static boolean safe(Vec3 v){
        return v!=null&&Double.isFinite(v.x)&&Double.isFinite(v.y)&&Double.isFinite(v.z)&&v.y>=.35D
            &&v.lengthSqr()<=.251D&&v.horizontalDistanceSqr()<=.075D;
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        var p=scope(a);
        if(!(a.getTarget() instanceof Mob t)||!live(a,t,i)||!room(t))return false;
        var b=TensuraStorages.getExistenceFrom(a);
        return b!=null&&Double.isFinite(b.getMagicule())&&Double.isFinite(b.getAura())
            &&(p!=null&&p.i==i&&p.t==t||a.level().getGameTime()>=NEXT.getOrDefault(a,0L));
    }
    @Override public AciApi.Role role(){return AciApi.Role.CONTROL;}
    @Override public boolean pressed(){return true;}
    @Override public int mode(){return MODE;}
    @Override public int castTicks(Mob a,ManasSkillInstance i){return 0;}
    @Override public double priority(){return 68D;}
    @Override public double range(Mob a,ManasSkillInstance i){return REACH;}
    @Override public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    @Override public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return a.getTarget()==t&&candidate(a,i);}
    @Override public double estimatedMagiculeCost(Mob a,LivingEntity t,ManasSkillInstance i,double ignored){return 0D;}

    static boolean cast(Mob a,LivingEntity t,ManasSkillInstance i,int key,SkillStorage b,
                        BooleanSupplier press,Runnable release){
        if(SCOPE.get()!=null||!(t instanceof Mob foe)||!candidate(a,i)||a.getTarget()!=t||!b.getHeldSkills().isEmpty())return false;
        var ap=TensuraStorages.getExistenceFrom(a);
        var p=new Pulse(a,foe,i,b,key,ap.getMagicule(),ap.getAura());
        if(p.range<3D||p.range>9D||!p.still())return false;
        var box=t.getBoundingBox();
        a.lookAt(Anchor.EYES,new Vec3(t.getX(),box.minY+.80D*(box.maxY-box.minY),t.getZ()));a.setYHeadRot(a.getYRot());
        if(!safe(p.stockVector())||ObjectSelectionHelper.getTargetingEntity(a,RAY,0D,false,true,true)!=t)return false;
        SCOPE.set(p);
        try{
            if(!press.getAsBoolean()||!p.pressRan||!p.ray||!p.held()||!p.locked()||!p.still())return false;
            p.opening=true;
            i.onHeld(a,0,MODE);
            p.opening=false;
            if(p.still()&&p.held()){
                p.releasing=true;
                release.run();
            }
            return p.moved&&p.fall&&p.marked&&p.releaseRan&&!p.work.contains("target")&&p.still();
        }catch(Deny decline){return false;}
        finally{
            SCOPE.remove();
            if(p.pressRan)NEXT.put(a,p.w.getGameTime()+(p.moved?100L:40L));
        }
    }
    private static Pulse scope(LivingEntity a){var p=SCOPE.get();return p!=null&&p.a==a?p:null;}
    public static boolean scoped(LivingEntity a){return scope(a)!=null;}
    public static boolean store(LivingEntity a,ManasSkillInstance i,int key,int m,BooleanSupplier stock){
        var p=scope(a);
        if(p==null||p.storing||p.dispatch||p.i!=i||p.key!=key||m!=MODE||!p.still())return false;
        p.storing=true;try{return stock.getAsBoolean();}finally{p.storing=false;}
    }
    public static void dispatch(LivingEntity a,ManasSkillInstance i,int key,int m,Runnable stock){
        var p=scope(a);
        if(p==null||!p.storing||p.dispatch||p.i!=i||p.key!=key||m!=MODE||!p.still())return;
        p.dispatch=true;stock.run();
    }
    public static void press(ManasSkillInstance i,LivingEntity a,int key,int m,Runnable stock){
        var p=scope(a);if(p==null){stock.run();return;}
        if(!p.storing||!p.dispatch||p.pressRan||p.i!=i||p.key!=key||m!=MODE||!p.still())return;
        p.pressRan=true;p.pressing=true;try{stock.run();}finally{p.pressing=false;}
    }
    public static boolean held(ManasSkillInstance i,LivingEntity a,int d,int m,BooleanSupplier stock){
        var p=scope(a);if(p==null)return stock.getAsBoolean();
        if(!p.opening||p.holding||p.eventSeen||p.i!=i||d!=0||m!=MODE||!p.still()||!p.held()||!p.locked()||!room(p.t))return false;
        p.holding=true;try{return stock.getAsBoolean();}finally{p.holding=false;}
    }
    public static void releaseDispatch(LivingEntity a,ManasSkillInstance i,int d,int k,int m,Runnable stock){
        var p=scope(a);
        if(p==null||!p.releasing||p.releaseDispatch||p.i!=i||d!=0||k!=p.key||m!=MODE||!p.still()||!p.held())return;
        p.releaseDispatch=true;stock.run();
    }
    public static void release(ManasSkillInstance i,LivingEntity a,int d,int key,int m,Runnable stock){
        var p=scope(a);if(p==null){stock.run();return;}
        if(!p.releasing||!p.releaseDispatch||p.releaseRan||p.i!=i||p.key!=key||d!=0||m!=MODE||!p.still()||!p.locked())return;
        p.releaseRan=true;stock.run();
    }
    public static CompoundTag tag(ManasSkillInstance i,Supplier<CompoundTag> stock){
        var p=SCOPE.get();
        if(p==null||p.i!=i)return stock.get();
        if(!(p.pressing||p.holding||p.releaseRan)||!p.still())throw new Deny();
        return p.work;
    }
    public static Entity target(LivingEntity a,double max,double extra,boolean x,boolean y,boolean z,Supplier<Entity> stock){
        var p=scope(a);if(p==null)return stock.get();
        if(!p.pressing||p.ray||max!=RAY||extra!=0D||x||!y||!z||!p.still())throw new Deny();
        Entity found=stock.get();
        if(found!=p.t||!p.still())throw new Deny();p.ray=true;return found;
    }
    public static EventResult movement(Entity t,Entity a,ManasSkillInstance i,Changeable<Vec3> v,Supplier<EventResult> stock){
        var p=SCOPE.get();if(p==null)return stock.get();
        if(!p.holding||p.eventSeen||p.i!=i||p.a!=a||p.t!=t||!p.still()||!p.locked()
            ||!safe(v.get())||!p.stockVector().equals(v.get())||!room(p.t))throw new Deny();
        p.eventSeen=true;
        var result=stock.get();
        if(result==null||result.isFalse())return result==null?EventResult.interruptFalse():result;
        if(!p.still()||!safe(v.get())||!p.stockVector().equals(v.get())||!room(p.t))throw new Deny();
        p.eventAllowed=true;return result;
    }
    public static void velocity(Entity t,Vec3 v,Runnable stock){
        var p=SCOPE.get();if(p==null){stock.run();return;}
        if(!p.holding||!p.eventAllowed||p.moved||p.t!=t||!p.still()||!p.locked()
            ||!safe(v)||!p.stockVector().equals(v)||!room(p.t))throw new Deny();
        stock.run();p.moved=t.getDeltaMovement().equals(v);if(!p.moved)throw new Deny();
    }
    public static void fall(Entity t,Runnable stock){
        var p=SCOPE.get();if(p==null){stock.run();return;}
        if(!p.holding||!p.moved||p.fall||p.t!=t||!p.still())throw new Deny();
        stock.run();p.fall=t.fallDistance==0F;
    }
    public static void mark(Entity t,boolean value,Runnable stock){
        var p=SCOPE.get();if(p==null){stock.run();return;}
        if(!p.holding||!p.moved||!p.fall||p.marked||p.t!=t||!value||!p.still())throw new Deny();
        stock.run();p.marked=t.hurtMarked;
    }
    public static void dirty(ManasSkillInstance i,Runnable stock){
        var p=SCOPE.get();if(p==null||p.i!=i)stock.run();
        // Scoped release only drops the private transient target; never mark the player's real RANGE/target NBT.
    }
    static void targetChanged(LivingChangeTargetEvent e){
        var p=SCOPE.get();
        if(p!=null&&!e.isCanceled()&&(e.getEntity()==p.a&&e.getNewAboutToBeSetTarget()!=p.t
            ||e.getEntity()==p.t&&e.getNewAboutToBeSetTarget()!=p.a))p.cancelled=true;
    }
    static void leave(EntityLeaveLevelEvent e){
        var p=SCOPE.get();if(p!=null&&(e.getEntity()==p.a||e.getEntity()==p.t))p.cancelled=true;
    }
}
