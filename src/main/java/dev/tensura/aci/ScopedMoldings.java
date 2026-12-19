package dev.tensura.aci;

import com.github.hvnbael.trnightmare.ability.magic.maker.MakeMagic;
import com.github.hvnbael.trnightmare.ability.magic.maker.MakerMagic;
import com.github.hvnbael.trnightmare.ability.magic.maker.MoldTechnique;
import com.github.hvnbael.trnightmare.entity.maker.MoldBeastEntity;
import com.github.hvnbael.trnightmare.entity.maker.MoldBeastEntity.Species;
import dev.tensura.aci.mixin.MoldingNativeAccess;
import dev.tensura.aci.mixin.MoldingThornState;
import com.github.hvnbael.trnightmare.ability.magic.earth.wood.WoodBinds;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import java.util.function.IntSupplier;
import java.util.function.Supplier;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.data.TensuraBlockTags;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import java.util.*;
import java.util.function.BooleanSupplier;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;

/** Restricts only ACI-owned native MoldBeasts. The provider creates, moves, fights and expires them. */
public enum ScopedMoldings implements AciApi.Adapter {
    INPUT;
    private record Lane(String species, int ticks, double mp, int cd, float width, float height,
                        double hp,double armor,double speed,float melee,float special,int interval,int effectTicks,int life,int count){
        Lane(String species,int ticks,double mp,int cd,float width,float height,double hp,double armor,double speed,
             float melee,float special,int interval,int effectTicks){this(species,ticks,mp,cd,width,height,hp,armor,speed,melee,special,interval,effectTicks,400,1);}
        boolean expanded(){return count>1||species.equals("KNIGHT")||species.equals("WYRM")||species.equals("THORN_SERPENT");}
    }
    private static final Map<String,Lane> LANES=Map.of(
        "ice_molding_ape",new Lane("APE",30,22000,45,1.3f,2,90,6,.30,24,70,90,0),
        "wood_molding_stag",new Lane("STAG",25,18000,40,1.0f,2,60,3,.38,18,60,80,0),
        "sand_molding_scorpion",new Lane("SCORPION",25,18000,40,1.4f,.9f,70,8,.30,18,50,70,30),
        "gold_molding_lion",new Lane("LION",30,26000,50,1.2f,1.5f,110,8,.34,22,75,70,0),
        "steel_molding_wolf_pack",new Lane("WOLF",30,24000,50,.8f,.9f,36,4,.36,12,28,70,0,400,3),
        "steel_molding_iron_knight",new Lane("KNIGHT",40,30000,60,.8f,2.3f,140,14,.3,26,50,60,0,600,1),
        "sand_molding_wyrm",new Lane("WYRM",50,50000,80,1.4f,2.4f,160,8,0,30,110,60,0,320,1),
        "wood_molding_thorn_serpent",new Lane("THORN_SERPENT",25,16000,40,.9f,.8f,50,2,.32,16,35,70,40,400,1));
    private static final Set<Block> DRY=Set.of(Blocks.STONE,Blocks.COBBLESTONE,Blocks.DEEPSLATE,
        Blocks.COBBLED_DEEPSLATE,Blocks.DIRT,Blocks.GRASS_BLOCK,Blocks.ANDESITE,Blocks.GRANITE,Blocks.DIORITE);
    private static final class Install {static final boolean MATCH=OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11);}
    private static final String TYPE="com.github.hvnbael.trnightmare.ability.magic.maker.MoldTechnique";
    private static final ThreadLocal<Frame> ACTIVE=new ThreadLocal<>();
    private static final Map<Entity,Lease> LEASES=new IdentityHashMap<>();
    private static final Map<Mob,Long> RETRY=new WeakHashMap<>();
    private static final Map<Object,Root> ROOTS=new IdentityHashMap<>();
    private static final ThreadLocal<RootInput> ROOT_INPUT=new ThreadLocal<>();
    private static final class RootInput {
        final Lease lease;final LivingEntity by,target;Object record;
        RootInput(Lease lease,LivingEntity by,LivingEntity target){this.lease=lease;this.by=by;this.target=target;}
    }
    private record Root(Lease lease,LivingEntity target,long until,AttributeModifier speed,AttributeModifier jump){}

    private static final class Frame {
        final Mob a,t;final ServerLevel l;final ManasSkillInstance i;final Lane lane;final int key;final List<Vec3> spots;
        final List<MoldBeastEntity> beasts=new ArrayList<>(3);
        boolean dispatch,entered,paying,paid,invoked;
        Frame(Mob a,Mob t,ManasSkillInstance i,Lane lane,int key,List<Vec3> spots){
            this.a=a;this.t=t;this.i=i;this.lane=lane;this.key=key;this.spots=spots;l=(ServerLevel)a.level();
        }
    }
    private static final class Lease {
        final Frame f;final MoldBeastEntity beast;final long born;boolean revoked;
        Lease(Frame f,MoldBeastEntity b){this.f=f;beast=b;born=f.l.getGameTime();}
    }
    private static final class Declined extends RuntimeException {Declined(){super(null,null,false,false);}}
    public static Set<String> ids(){return LANES.keySet();}
    private static boolean enabled(Lane lane){return lane!=null&&Settings.enabled&&Settings.verifiedDefaults&&Settings.nightmaresMagic
        &&(lane.expanded()?Settings.scopedMoldConstructs:Settings.scopedMoldings)&&!Settings.legacyNativeAdapters
        &&Install.MATCH&&StockCastOwnership.pinnedPair();}
    static ScopedMoldings adapter(ManasSkillInstance i){
        var id=i==null?null:i.getSkillId();
        return id!=null&&"trnightmare".equals(id.getNamespace())&&enabled(LANES.get(id.getPath()))
            &&i.getModes()==1&&i.getSkill().getClass().getName().equals(TYPE)?INPUT:null;
    }
    private static Lane shape(Mob a,ManasSkillInstance i){
        if(adapter(i)!=INPUT)return null;
        try {
            var s=(MoldTechnique)i.getSkill();var f=LANES.get(i.getSkillId().getPath());var species=s.species();var c=species.cfg();
            return species.name().equals(f.species)&&species.count()==f.count&&s.spellId().equals(i.getSkillId().getPath())
                &&s.getDefaultCastTime()==f.ticks&&s.getCastingTime(i,a)==f.ticks&&s.getMagiculeCost(a,i,0)==f.mp
                &&c.castTicks==f.ticks&&c.magiculeCost==f.mp&&c.cooldown==f.cd&&c.lifetimeTicks==f.life
                &&c.maxHealth==f.hp&&c.armor==f.armor&&c.speed==f.speed&&c.meleeDamage==f.melee
                &&c.specialDamage==f.special&&c.specialIntervalTicks==f.interval&&c.specialEffectTicks==f.effectTicks?f:null;
        }catch(RuntimeException|LinkageError incompatible){return null;}
    }
    private static boolean occupied(Mob a,Frame author){
        try {
            var prior=MoldingNativeAccess.aci$nativeMolds();
            return prior==null||prior.values().stream().flatMap(Collection::stream).anyMatch(b->b.level()==a.level()&&!b.isRemoved()&&a.getUUID().equals(b.getOwnerUUID())&&(author==null||!author.beasts.contains(b)))
                ||LEASES.values().stream().anyMatch(p->p.f.a==a&&p.f!=author&&!p.beast.isRemoved());
        } catch(RuntimeException|LinkageError absent){return true;}
    }
    private static boolean live(Mob a,LivingEntity t,ManasSkillInstance i,Lane f,Frame summoner){
        if(f==null||a.getClass()!=GoblinEntity.class||!(a.level() instanceof ServerLevel l)||!l.getServer().isSameThread()
            ||t==null||t.getClass()!=Zombie.class||t.level()!=l||l.getEntity(a.getUUID())!=a||l.getEntity(t.getUUID())!=t
            ||a.getTarget()!=t||((Mob)t).isNoAi()||t.isInvulnerable()||!t.isPickable()
            ||!Combat.eligibleBaseDelayedAttack(a,t)||!Combat.ordinaryMovementMob(a)||a.isBaby()||t.isBaby()
            ||!DragonDashes.floorPose(a)||t.isPassenger()||t.isVehicle()||t.isInWaterOrBubble()||t.isInLava()
            ||!a.hasLineOfSight(t)||a.distanceToSqr(t)>144||Math.abs(a.getY()-t.getY())>2
            ||a.isShiftKeyDown()||a.isUsingItem()||a.isSleeping()||l.getNearestPlayer(a,32)!=null
            ||NativeOrigins.changing(a)||DragonForceModes.carrying(a)||DemonChannels.busy(a)||SlayerHolds.busy(a)
            ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)||!NativeOwnership.singleOwnerLane(a,t,null)
            ||i.isTemporarySkill()||i.shouldRemove()||i.isToggled()||i.getMastery()<0||i.isMastered(a)||!i.canInteractSkill(a)
            ||shape(a,i)!=f)return false;
        var defending=((Mob)t).getTarget();
        if(defending!=a&&!ownedSibling(summoner,defending))return false;
        var b=SkillAPI.getSkillsFrom(a);return b!=null&&b.getSkill(i.getSkillId()).orElse(null)==i;
    }
    private static boolean ownedSibling(Frame f,LivingEntity other){
        if(f==null||!(other instanceof MoldBeastEntity b)||b.isRemoved()||!b.isAlive())return false;
        var lease=LEASES.get(b);return lease!=null&&lease.f==f&&!lease.revoked&&f.beasts.contains(b);
    }
    private static boolean affordable(Mob a,ManasSkillInstance i,Lane f){
        var mp=TensuraStorages.getExistenceFrom(a);double max=a.getAttributeValue(TensuraAttributes.MAX_MAGICULE);
        return mp!=null&&Double.isFinite(max)&&max>0&&Double.isFinite(mp.getMagicule())&&mp.getMagicule()>=f.mp+.1*max
            &&!i.onCoolDown(0)&&i.canActivateSkill(a,0);
    }
    private static boolean before(Mob a,LivingEntity t,ManasSkillInstance i,Lane f,Frame author){
        return live(a,t,i,f,author)&&DragonDashes.floorPose(t)&&a.getY()==Math.rint(a.getY())&&Math.abs(a.getY()-t.getY())<=.25
            &&a.distanceToSqr(t)>=25&&a.level().getGameTime()>=RETRY.getOrDefault(a,0L)&&!occupied(a,author);
    }
    private static List<Vec3> desired(Mob a,Lane f){
        Vec3 forward=MakerMagic.flatForward(a),side=new Vec3(-forward.z,0,forward.x);
        var first=a.position().add(forward.scale(2.5));var out=new ArrayList<Vec3>(f.count);
        for(int j=0;j<f.count;j++){
            var p=BlockPos.containing(first.add(side.scale((j-(f.count-1)*.5)*1.6)));
            out.add(new Vec3(p.getX()+.5,a.getY(),p.getZ()+.5));
        }
        return out;
    }
    private static boolean separated(List<Vec3> spots,Lane lane){
        for(int i=0;i<spots.size();i++)for(int j=0;j<i;j++)
            if(box(spots.get(i),lane).inflate(.05).intersects(box(spots.get(j),lane).inflate(.05)))return false;
        return true;
    }
    private static AABB box(Vec3 spot,Lane f){double r=.5*f.width;return new AABB(spot.x-r,spot.y,spot.z-r,spot.x+r,spot.y+f.height,spot.z+r);}
    private static boolean nativeDryFloor(Block block,Lane lane){
        return DRY.contains(block)||lane.species.equals("WYRM")&&(block==Blocks.SAND||block==Blocks.RED_SAND);
    }
    private static boolean safe(ServerLevel l,Entity actor,Vec3 spot,Lane lane){
        if(spot.y!=Math.rint(spot.y)||!Double.isFinite(spot.x+spot.y+spot.z))return false;
        AABB b=box(spot,lane).inflate(.05,0,.05);
        AABB guard=b.inflate(2.4,4,2.4); // native preflight may examine nearby fallback blocks; never allow an unloaded read
        if(!l.getWorldBorder().isWithinBounds(guard)||!l.hasChunksAt(BlockPos.containing(guard.minX,guard.minY,guard.minZ),
            BlockPos.containing(guard.maxX,guard.maxY,guard.maxZ)))return false;
        for(int x=Mth.floor(b.minX);x<=Mth.floor(b.maxX-1e-6);x++)
            for(int z=Mth.floor(b.minZ);z<=Mth.floor(b.maxZ-1e-6);z++){
                var floor=new BlockPos(x,Mth.floor(spot.y)-1,z);var state=l.getBlockState(floor);
                if(!nativeDryFloor(state.getBlock(),lane)||!state.isFaceSturdy(l,floor,Direction.UP)
                    ||state.is(TensuraBlockTags.SKILL_NOT_TELEPORTABLE)||!state.getFluidState().isEmpty())return false;
                // Certify the native first column will not select an overhead floor or blocked volume.
                for(int y=Mth.floor(spot.y);y<=Mth.ceil(spot.y+Math.max(5,lane.height));y++){
                    var p=l.getBlockState(new BlockPos(x,y,z));
                    if(!p.isAir()||!p.getFluidState().isEmpty()||p.is(TensuraBlockTags.SKILL_NOT_TELEPORTABLE))return false;
                }
            }
        return l.noCollision(actor,b)&&l.getEntities(actor,b,e->e.isAlive()&&!e.isSpectator()&&(e instanceof LivingEntity||e.canBeCollidedWith())).isEmpty();
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        if(!Settings.scopedMoldings&&!Settings.scopedMoldConstructs)return false;
        var f=shape(a,i);return before(a,a.getTarget(),i,f,null)&&affordable(a,i,f);
    }
    static boolean aim(Mob a,LivingEntity t,ManasSkillInstance i){
        var f=shape(a,i);if(!before(a,t,i,f,null)||!affordable(a,i,f))return false;
        a.lookAt(Anchor.EYES,t.getBoundingBox().getCenter());a.setYHeadRot(a.getYRot());
        var spots=desired(a,f);
        return separated(spots,f)&&spots.stream().allMatch(s->safe((ServerLevel)a.level(),a,s,f));
    }
    public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    public int mode(){return 0;}
    public double priority(){return 86;}
    public double range(Mob a,ManasSkillInstance i){return 12;}
    public int castTicks(Mob a,ManasSkillInstance i){return ((MoldTechnique)i.getSkill()).getCastingTime(i,a);}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return a.getTarget()==t&&candidate(a,i);}
    static boolean release(Mob a,LivingEntity t,ManasSkillInstance i,int key,Runnable stock){
        if(ACTIVE.get()!=null||!aim(a,t,i))return false;
        var lane=shape(a,i);if(lane==null)return false;
        var x=new Frame(a,(Mob)t,i,lane,key,desired(a,lane));ACTIVE.set(x);
        boolean complete=false;
        try{
            stock.run();
            return complete=x.paid&&x.beasts.size()==x.lane.count&&x.beasts.stream().allMatch(b->!b.isRemoved())&&i.onCoolDown(0);
        }
        catch(Declined stopped){return false;}
        finally{
            ACTIVE.remove();
            if(!complete){
                // Never leave a partial ACI group, never remove another controller's constructs, and never re-bill a native veto.
                for(var b:x.beasts){var own=LEASES.get(b);if(own!=null&&own.f==x){own.revoked=true;if(!b.isRemoved())b.shatter();}}
                if(x.paid)RETRY.put(a,x.l.getGameTime()+20L*x.lane.cd);
            }
        }
    }
    private static boolean armed(Frame x){
        var slots=TensuraStorages.getAbilityFrom(x.a);
        return before(x.a,x.t,x.i,x.lane,x)&&slots!=null&&slots.isAbilityInActivePreset(x.key,x.i.getSkill(),0)
            &&x.spots.equals(desired(x.a,x.lane))&&separated(x.spots,x.lane)
            &&x.spots.subList(x.beasts.size(),x.spots.size()).stream().allMatch(s->safe(x.l,x.a,s,x.lane));
    }
    public static boolean scoped(LivingEntity a){var x=ACTIVE.get();return x!=null&&x.a==a;}
    public static void dispatch(LivingEntity a,ManasSkillInstance i,int key,int mode,Runnable stock){
        var x=ACTIVE.get();
        if(x==null||x.a!=a||x.i!=i||x.key!=key||mode!=0||x.dispatch||x.entered||!armed(x)||!affordable(x.a,x.i,x.lane))throw new Declined();
        x.dispatch=true;try{stock.run();}finally{x.dispatch=false;}
    }
    public static void enter(MakeMagic m,LivingEntity a,ManasSkillInstance i,int mode,Runnable stock){
        var x=ACTIVE.get();if(x==null||x.a!=a){stock.run();return;}
        if(!x.dispatch||x.entered||x.i!=i||x.i.getSkill()!=m||mode!=0)return;
        x.entered=true;stock.run();
    }
    public static boolean debit(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier stock){
        var x=ACTIVE.get();if(x==null||x.a!=a)return stock.getAsBoolean();
        if(!x.entered||!x.dispatch||x.i!=i||mode!=0||x.paying||x.paid||!armed(x)||!affordable(x.a,x.i,x.lane))return true;
        x.paying=true;
        try{boolean failed=stock.getAsBoolean();x.paid=!failed;return failed;}finally{x.paying=false;}
    }
    public static boolean summon(LivingEntity a,Species species,DamageSource source,BooleanSupplier stock){
        var x=ACTIVE.get();if(x==null||x.a!=a)return stock.getAsBoolean();
        if(!x.paid||!x.entered||!x.dispatch||x.invoked||!x.lane.species.equals(species.name())
            ||!(source instanceof TensuraDamageSource nativeSource)||nativeSource.tensura$getAbilityInstance()!=x.i
            ||source.getEntity()!=x.a||!armed(x))return false;
        x.invoked=true;return stock.getAsBoolean()&&x.beasts.size()==x.lane.count;
    }
    public static boolean spawn(ServerLevel l,Entity entity,LivingEntity creator,BooleanSupplier stock){
        var x=ACTIVE.get();
        if(x==null||x.a!=creator)return stock.getAsBoolean();
        int next=x.beasts.size();
        if(!x.invoked||!x.paid||next>=x.lane.count||x.l!=l||!(entity instanceof MoldBeastEntity b)
            ||!x.lane.species.equals(b.species().name())||!x.a.getUUID().equals(b.getOwnerUUID())||b.shouldBeSaved()||LEASES.containsKey(b)
            ||!DragonDashes.same(x.spots.get(next),b.position())||b.getBbWidth()!=x.lane.width||b.getBbHeight()!=x.lane.height||!armed(x))return false;
        var p=new Lease(x,b);LEASES.put(b,p);
        boolean success=false;
        try{
            success=stock.getAsBoolean();
            if(success)x.beasts.add(b);
            return success;
        }finally{if(!success)LEASES.remove(b);}
    }
    private static boolean valid(Lease p){
        var b=p.beast;var x=p.f;
        return !p.revoked&&!b.isRemoved()&&b.isAlive()&&b.level()==x.l&&b.getOwner()==x.a&&x.a.getUUID().equals(b.getOwnerUUID())
            &&x.l.getEntity(b.getUUID())==b&&x.l.getGameTime()>=p.born&&x.l.getGameTime()-p.born<=x.lane.life
            &&b.distanceToSqr(x.a)<=225&&b.distanceToSqr(x.t)<=196&&!b.isInLava()&&!b.isInWaterOrBubble()
            &&x.l.getNearestPlayer(b,24)==null&&live(x.a,x.t,x.i,x.lane,x);
    }
    public static boolean retire(MoldBeastEntity b){
        var p=LEASES.get(b);if(p==null)return false;
        if(valid(p)&&(b.getTarget()==null||b.getTarget()==p.f.t))return false;
        p.revoked=true;b.shatter();return true;
    }
    public static boolean permit(MoldBeastEntity b,Entity t){
        var p=LEASES.get(b);
        return p==null||t==p.f.t&&valid(p)&&b.hasLineOfSight(p.f.t);
    }
    public static LivingEntity focus(MoldBeastEntity b,LivingEntity stock){
        return stock!=null&&permit(b,stock)?stock:null;
    }
    public static List<LivingEntity> recipients(MoldBeastEntity b,List<LivingEntity> stock){
        var p=LEASES.get(b);
        return p==null?stock:permit(b,p.f.t)&&stock.stream().anyMatch(t->t==p.f.t)?List.of(p.f.t):List.of();
    }
    private static boolean loadedMold(ServerLevel w,Vec3 p,int margin){
        if(p==null||!Double.isFinite(p.lengthSqr()))return false;
        var area=new AABB(p,p).inflate(margin,6,margin);
        return w.getWorldBorder().isWithinBounds(area)
            &&w.hasChunksAt(BlockPos.containing(area.minX,area.minY,area.minZ),BlockPos.containing(area.maxX,area.maxY,area.maxZ));
    }
    private static boolean sandLanding(MoldBeastEntity b,Lease p,Vec3 at){
        if(at==null||!valid(p)||!loadedMold(p.f.l,at,4)||at.distanceToSqr(p.f.t.position())>12.25
            ||at.distanceToSqr(b.position())>144||Math.abs(at.y-p.f.t.getY())>1.05||at.y!=Math.rint(at.y))return false;
        var w=p.f.l;var b0=box(at,p.f.lane).inflate(.025,0,.025);
        if(w.getBlockCollisions(b,b0).iterator().hasNext())return false;
        for(int x=Mth.floor(b0.minX);x<=Mth.floor(b0.maxX-1e-6);x++)
            for(int z=Mth.floor(b0.minZ);z<=Mth.floor(b0.maxZ-1e-6);z++){
                var floor=new BlockPos(x,Mth.floor(at.y)-1,z);var state=w.getBlockState(floor);
                if(!nativeDryFloor(state.getBlock(),p.f.lane)||!state.isFaceSturdy(w,floor,Direction.UP)
                    ||state.is(TensuraBlockTags.SKILL_NOT_TELEPORTABLE)||!state.getFluidState().isEmpty())return false;
                for(int y=Mth.floor(at.y);y<=Mth.floor(b0.maxY-1e-6);y++)
                    if(!w.getBlockState(new BlockPos(x,y,z)).isAir())return false;
            }
        return w.getEntities(b,b0,e->e!=p.f.t&&!e.isSpectator()&&e.isAlive()&&(e instanceof LivingEntity||e.canBeCollidedWith())).isEmpty();
    }
    public static Vec3 wyrmGround(MoldBeastEntity beast,LivingEntity a,Vec3 source,Supplier<Vec3> nativeGround){
        var p=LEASES.get(beast);if(p==null||!p.f.lane.species.equals("WYRM"))return nativeGround.get();
        if(a!=p.f.a||!valid(p)||beast.getTarget()!=p.f.t||!source.equals(p.f.t.position())||!loadedMold(p.f.l,source,5)){
            p.revoked=true;return beast.position();
        }
        var spot=nativeGround.get();
        if(!sandLanding(beast,p,spot)){p.revoked=true;return beast.position();}
        return spot;
    }
    public static boolean wyrmWarp(MoldBeastEntity beast,Vec3 at){
        var p=LEASES.get(beast);if(p==null||!p.f.lane.species.equals("WYRM"))return true;
        if(beast.getTarget()==p.f.t&&sandLanding(beast,p,at))return true;
        p.revoked=true;return false;
    }
    private static AttributeModifier rootModifier(LivingEntity target,boolean jump){
        var a=target.getAttribute(jump?Attributes.JUMP_STRENGTH:Attributes.MOVEMENT_SPEED);
        return a==null?null:a.getModifier(MoldingThornState.aci$rootId());
    }
    public static int thornBind(MoldBeastEntity b,LivingEntity by,LivingEntity t,int ticks,boolean fire,boolean movable,IntSupplier stock){
        var p=LEASES.get(b);if(p==null)return stock.getAsInt();
        if(!p.f.lane.species.equals("THORN_SERPENT")||!permit(b,t)||by!=p.f.a&&by!=b
            ||ticks!=40||!fire||!movable||!t.onGround()||t.isPassenger()||t.isVehicle()||ROOT_INPUT.get()!=null
            ||MoldingThornState.aci$binds().containsKey(t.getUUID())||rootModifier(t,false)!=null||rootModifier(t,true)!=null)return 0;
        var input=new RootInput(p,by,t);ROOT_INPUT.set(input);
        try{
            int time=stock.getAsInt();
            if(input.record!=null&&MoldingThornState.aci$binds().get(t.getUUID())==input.record&&time>0&&time<=40){
                ROOTS.put(input.record,new Root(p,t,p.f.l.getGameTime()+time,rootModifier(t,false),rootModifier(t,true)));
            }
            return time;
        }catch(Declined refused){return 0;}finally{ROOT_INPUT.remove();}
    }
    public static void nativeRootTouch(LivingEntity a,LivingEntity t){
        var now=ROOT_INPUT.get();
        if(now!=null&&now.by==a&&now.target==t&&now.record==null)return;
        var old=MoldingThornState.aci$binds().get(t.getUUID());
        if(old!=null){
            ROOTS.remove(old); // native application takes over this exact UUID slot
            if(now!=null&&old==now.record)now.record=null;
        }
    }
    public static Object rootInserted(Map<?,?> list,Object key,Object value,Supplier<Object> stock){
        var now=ROOT_INPUT.get();
        if(now==null||list!=MoldingThornState.aci$binds()||!now.target.getUUID().equals(key)||now.record!=null)return stock.get();
        if(list.containsKey(key)||!permit(now.lease.beast,now.target))throw new Declined();
        Object result=stock.get();
        if(result==null&&list.get(key)==value)now.record=value;
        return result;
    }
    public static void rootRelease(Object record){ROOTS.remove(record);}
    public static boolean rootHold(Object record){
        var r=ROOTS.get(record);return r==null||r.lease.f.l.getGameTime()<r.until&&permit(r.lease.beast,r.target);
    }
    public static void pruneRoots(net.minecraft.server.MinecraftServer server){
        if(!server.isSameThread())return;
        for(var key:new ArrayList<>(ROOTS.keySet())){
            var r=ROOTS.get(key);if(r==null||r.lease.f.l.getServer()!=server||rootHold(key))continue;
            ROOTS.remove(key);
            var list=MoldingThornState.aci$binds();
            if(list.get(r.target.getUUID())!=key)continue;
            if(rootModifier(r.target,false)==r.speed&&rootModifier(r.target,true)==r.jump){WoodBinds.free(r.target);continue;}
            // A different producer replaced a shared native root modifier: preserve it, remove only our own exact leftovers.
            list.remove(r.target.getUUID(),key);
            var speed=r.target.getAttribute(Attributes.MOVEMENT_SPEED);var jump=r.target.getAttribute(Attributes.JUMP_STRENGTH);
            var id=MoldingThornState.aci$rootId();
            if(speed!=null&&r.speed!=null&&speed.getModifier(id)==r.speed)speed.removeModifier(id);
            if(jump!=null&&r.jump!=null&&jump.getModifier(id)==r.jump)jump.removeModifier(id);
        }
    }
    public static List<Mob> tauntTargets(MoldBeastEntity beast,List<Mob> stock){
        var p=LEASES.get(beast);
        return p==null?stock:taunt(beast,p.f.t,beast)?stock.stream().filter(t->t==p.f.t).toList():List.of();
    }
    public static boolean taunt(MoldBeastEntity beast,Mob acting,LivingEntity next){
        var p=LEASES.get(beast);
        return p==null||next==beast&&acting==p.f.t&&acting.getTarget()==p.f.a
            &&p.f.lane.species.equals("KNIGHT")&&permit(beast,acting);
    }
    public static boolean collision(Entity a,Entity b){
        if(LEASES.isEmpty())return false;
        var x=LEASES.get(a);var y=LEASES.get(b);
        return x!=null&&b!=x.f.t||y!=null&&a!=y.f.t;
    }
    public static void target(LivingChangeTargetEvent e){
        if(e.isCanceled()||LEASES.isEmpty()||!(e.getEntity().level() instanceof ServerLevel l)||!l.getServer().isSameThread())return;
        for(var p:LEASES.values()){
            var x=p.f;var t=e.getNewAboutToBeSetTarget();
            if(e.getEntity()==x.a&&t!=x.t||e.getEntity()==x.t&&t!=x.a&&!ownedSibling(x,t))p.revoked=true;
            if(e.getEntity()==p.beast&&t!=null&&t!=x.t)e.setCanceled(true);
        }
    }
    public static void leave(EntityLeaveLevelEvent e){
        if(LEASES.isEmpty()||!(e.getLevel() instanceof ServerLevel l)||!l.getServer().isSameThread())return;
        for(var p:LEASES.values())if(e.getEntity()==p.f.a||e.getEntity()==p.f.t)p.revoked=true;
        LEASES.remove(e.getEntity());if(e.getEntity() instanceof Mob a)RETRY.remove(a);
    }
    public static void serverStopped(net.neoforged.neoforge.event.server.ServerStoppedEvent e){
        for(var r:ROOTS.values())if(r.lease.f.l.getServer()==e.getServer())r.lease.revoked=true;
        pruneRoots(e.getServer());ROOTS.clear();LEASES.clear();RETRY.clear();
    }
}
