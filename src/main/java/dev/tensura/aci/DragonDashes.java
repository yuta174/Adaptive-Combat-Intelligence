package dev.tensura.aci;

import com.github.hvnbael.trnightmare.ability.magic.DragonDashMagic;
import com.github.hvnbael.trnightmare.ability.magic.DragonSlayerKit;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmareSlayerArtsMagicConfig;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.data.TensuraBlockTags;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import java.util.List;
import java.util.Set;
import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Physical safety and a single original-foe lease around exact native Dragon Dash releases. */
public enum DragonDashes implements AciApi.Adapter {
    INPUT;
    private static final String TYPE="com.github.hvnbael.trnightmare.ability.magic.DragonDashMagic";
    private static final Set<String> IDS=Set.of("iron_dragon_charge","poison_dragon_venom_dash","sky_dragon_gust_step","white_dragon_flash");
    private static final Set<Block> FLOOR=Set.of(Blocks.STONE,Blocks.COBBLESTONE,Blocks.DEEPSLATE,Blocks.COBBLED_DEEPSLATE,
        Blocks.DIRT,Blocks.GRASS_BLOCK,Blocks.ANDESITE,Blocks.GRANITE,Blocks.DIORITE);
    private static final double LENGTH=12, COST=1500, RADIUS=1.5, TOLERANCE=1e-7;
    private static final ThreadLocal<Frame> ACTIVE=new ThreadLocal<>();
    private static final class Profile {
        static final boolean MATCH=OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11);
    }
    record Plan(Vec3 begin,Vec3 facing,Vec3 end,float yaw){}
    private static final class Frame {
        final Mob a,t;final ManasSkillInstance i;final ServerLevel l;final Plan p;final int key;
        boolean dispatch,entered,paying,paid,reached,ranDamage,hit;
        Frame(Mob a,Mob t,ManasSkillInstance i,Plan p,int key){
            this.a=a;this.t=t;this.i=i;this.p=p;this.key=key;this.l=(ServerLevel)a.level();
        }
    }
    private static final class Declined extends RuntimeException {
        Declined(String stage){super(stage,null,false,false);}
    }
    public static Set<String> ids(){return IDS;}
    static DragonDashes adapter(ManasSkillInstance i) {
        var id=i.getSkillId();
        return id!=null&&"trnightmare".equals(id.getNamespace())&&IDS.contains(id.getPath())
            &&Settings.enabled&&Settings.verifiedDefaults&&Settings.dragonDashes&&Settings.nightmaresMagic
            &&!Settings.legacyNativeAdapters&&Profile.MATCH&&StockCastOwnership.pinnedPair()
            &&i.getModes()==1&&i.getSkill().getClass().getName().equals(TYPE)?INPUT:null;
    }
    private static boolean exactConfig(Mob a,ManasSkillInstance i) {
        try {
            var all=NightmareSlayerArtsMagicConfig.get();
            var c=switch(i.getSkillId().getPath()){
                case "iron_dragon_charge" -> all.IronDragonDash;
                case "poison_dragon_venom_dash" -> all.PoisonDragonDash;
                case "sky_dragon_gust_step" -> all.SkyDragonDash;
                case "white_dragon_flash" -> all.WhiteDragonDash;
                default -> null;
            };
            return c!=null&&c.magiculeCost==COST&&c.distance==LENGTH&&c.radius==RADIUS&&c.cooldown==6
                &&c.damage==110&&c.knockback==.5&&c.effectSeconds==2
                &&i.getSkill() instanceof DragonDashMagic spell&&spell.getMagiculeCost(a,i,0)==COST
                &&spell.getDefaultCastTime()==0;
        }catch(RuntimeException|LinkageError unavailable){return false;}
    }
    private static boolean base(Mob a,LivingEntity t,ManasSkillInstance i){
        if(adapter(i)!=INPUT||a.getClass()!=GoblinEntity.class||!(a.level() instanceof ServerLevel l)
            ||!l.getServer().isSameThread()||t==null||t.getClass()!=Zombie.class||t.level()!=l
            ||l.getEntity(a.getUUID())!=a||l.getEntity(t.getUUID())!=t||a.getTarget()!=t||((Mob)t).getTarget()!=a
            ||!Combat.eligibleBaseDelayedAttack(a,t)||!Combat.ordinaryMovementMob(a)||a.isBaby()||t.isBaby()
            ||((Mob)t).isNoAi()||t.isInvulnerable()||!t.isPickable()||!floorPose(a)||!floorPose(t)
            ||Math.abs(a.getY()-t.getY())>.001||a.getY()!=Math.rint(a.getY())
            ||a.distanceToSqr(t)<25||a.distanceToSqr(t)>100||a.isShiftKeyDown()||a.isUsingItem()||a.isSleeping()
            ||NativeOrigins.changing(a)||DragonForceModes.carrying(a)||!NativeOwnership.confirmedUnowned(a)
            ||!NativeOwnership.confirmedUnowned(t)||!NativeOwnership.singleOwnerLane(a,t,null)
            ||i.isTemporarySkill()||i.shouldRemove()||i.isToggled()||i.getMastery()<0||i.isMastered(a)
            ||i.onCoolDown(0)||!i.canInteractSkill(a)||!exactConfig(a,i))return false;
        var book=SkillAPI.getSkillsFrom(a);
        return book!=null&&book.getSkill(i.getSkillId()).orElse(null)==i;
    }
    static boolean floorPose(LivingEntity a){
        return a.onGround()&&!a.isInWater()&&!a.isInLava()&&!a.isPassenger()&&!a.isVehicle()&&!a.isFallFlying();
    }
    private static boolean budget(Mob a,ManasSkillInstance i){
        var state=TensuraStorages.getExistenceFrom(a);double max=a.getAttributeValue(TensuraAttributes.MAX_MAGICULE);
        return state!=null&&Double.isFinite(max)&&max>0&&Double.isFinite(state.getMagicule())
            &&state.getMagicule()>=COST+.1*max&&i.canActivateSkill(a,0);
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        var t=a.getTarget();return base(a,t,i)&&budget(a,i);
    }
    public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    public int mode(){return 0;}
    public double priority(){return 86;}
    public double range(Mob a,ManasSkillInstance i){return 10;}
    public int castTicks(Mob a,ManasSkillInstance i){return 0;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return base(a,t,i)&&budget(a,i);}

    static boolean same(Vec3 a,Vec3 b){return a.distanceToSqr(b)<TOLERANCE;}
    private static boolean chunkAndBorder(ServerLevel l,AABB box){
        return l.getWorldBorder().isWithinBounds(box)
            &&l.hasChunksAt(BlockPos.containing(box.minX-1,box.minY-1,box.minZ-1),
                BlockPos.containing(box.maxX+1,box.maxY+1,box.maxZ+1));
    }
    private static boolean dryFloor(ServerLevel l,AABB b,int floorY){
        for(int x=Mth.floor(b.minX);x<=Mth.floor(b.maxX-1e-6);x++)
            for(int z=Mth.floor(b.minZ);z<=Mth.floor(b.maxZ-1e-6);z++){
                var floor=new BlockPos(x,floorY,z);var state=l.getBlockState(floor);
                if(!FLOOR.contains(state.getBlock())||!state.isFaceSturdy(l,floor,Direction.UP)
                    ||state.is(TensuraBlockTags.SKILL_NOT_TELEPORTABLE)||!state.getFluidState().isEmpty())return false;
                for(int y=Mth.floor(b.minY+1e-6);y<=Mth.floor(b.maxY-1e-6);y++){
                    var air=l.getBlockState(new BlockPos(x,y,z));
                    if(!air.isAir()||!air.getFluidState().isEmpty()||air.is(TensuraBlockTags.SKILL_NOT_TELEPORTABLE))return false;
                }
            }
        return true;
    }
    private static boolean obstructs(Entity e){return e.isAlive()&&!e.isSpectator()&&(e instanceof LivingEntity||e.canBeCollidedWith());}
    static boolean clear(ServerLevel l,Mob a,Mob t,Plan p,boolean checkNative) {
        if(!same(a.position(),p.begin)||!a.level().equals(l)||l.getNearestPlayer(a,24)!=null)return false;
        AABB box=a.getBoundingBox().inflate(.08,0,.08),sweep=box.expandTowards(p.end.subtract(p.begin));
        var guard=sweep.inflate(2,0,2);
        if(!chunkAndBorder(l,guard)||l.players().stream().anyMatch(q->q.getBoundingBox().intersects(sweep.inflate(16))))return false;
        var crowd=l.getEntities(a,sweep,DragonDashes::obstructs);
        if(crowd.size()>32)return false;
        for(int k=0;k<=48;k++){
            var slice=box.move(p.facing.scale(k*.25));
            if(!dryFloor(l,slice,Mth.floor(p.begin.y)-1))return false;
            for(Entity other:crowd)if(other.getBoundingBox().intersects(slice))return false;
        }
        // The provider's knockback also needs solid dry space just ahead of the intended foe.
        var push=t.getBoundingBox().inflate(.12,0,.12).expandTowards(p.facing.scale(2));
        if(!chunkAndBorder(l,push)||!dryFloor(l,push,Mth.floor(p.begin.y)-1))return false;
        if(!checkNative)return true;
        var stockEnd=DragonSlayerKit.dashEnd(l,a,p.facing,LENGTH);
        if(!same(stockEnd,p.end))return false;
        double height=a.getBbHeight()*.5;
        return DragonSlayerKit.along(l,a,p.begin.add(0,height,0),stockEnd.add(0,height,0),RADIUS+a.getBbWidth()*.5)
            .stream().anyMatch(e->e==t);
    }
    /** Read-only, level, dry-foot and living-entity-clear corridor for stock steps.
     * Distinct from the previous fixed-length plan; does not alter its native reach/radius checks.
     */
    static boolean safeLevelPath(ServerLevel level,Mob actor,Vec3 end){
        Vec3 travel=end.subtract(actor.position());
        if(!Double.isFinite(travel.lengthSqr())||travel.lengthSqr()<1||travel.lengthSqr()>144.000001
            ||Math.abs(travel.y)>1e-6||actor.getY()!=Math.rint(actor.getY())||level.getNearestPlayer(actor,24)!=null)return false;
        AABB box=actor.getBoundingBox().inflate(.08,0,.08),sweep=box.expandTowards(travel);
        if(!chunkAndBorder(level,sweep.inflate(2,0,2))
            ||level.players().stream().anyMatch(p->p.getBoundingBox().intersects(sweep.inflate(16))))return false;
        var crowd=level.getEntities(actor,sweep,DragonDashes::obstructs);
        if(crowd.size()>32)return false;
        // Continuous horizontal swept-body intersection (not only discrete floor samples).
        for(Entity other:crowd){
            var obstacle=other.getBoundingBox();
            if(obstacle.minY>=box.maxY||obstacle.maxY<=box.minY)continue;
            var contact=obstacle.inflate(box.getXsize()*.5,0,box.getZsize()*.5);
            double plane=obstacle.getCenter().y;
            var from=new Vec3(actor.getX(),plane,actor.getZ());
            var to=new Vec3(end.x,plane,end.z);
            if(contact.contains(from)||contact.contains(to)||contact.clip(from,to).isPresent())return false;
        }
        int samples=(int)Math.ceil(travel.length()*4);
        for(int n=0;n<=samples;n++)if(!dryFloor(level,box.move(travel.scale(n/(double)samples)),Mth.floor(actor.getY())-1))return false;
        return true;
    }
    static Plan plan(Mob a,Mob t){
        var l=(ServerLevel)a.level();var origin=a.position();
        Vec3 forward=t.position().subtract(origin).multiply(1,0,1).normalize();
        Vec3 side=new Vec3(-forward.z,0,forward.x);
        for(double shift:new double[]{1.15,-1.15,1.45,-1.45}){
            Vec3 aim=t.position().subtract(origin).multiply(1,0,1).add(side.scale(shift)).normalize();
            // Use Minecraft's actual view-vector sampling (including its float trig table)
            // when certifying the path. Do not relax the endpoint test or change native movement.
            float yaw=(float)Math.toDegrees(Mth.atan2(-aim.x,aim.z));
            float oldYaw=a.getYRot(),oldPitch=a.getXRot();
            Vec3 facing;
            try{a.setYRot(yaw);a.setXRot(0);facing=a.getLookAngle().normalize();}
            finally{a.setYRot(oldYaw);a.setXRot(oldPitch);}
            Plan p=new Plan(origin,facing,origin.add(facing.scale(LENGTH)),yaw);
            if(clear(l,a,t,p,true))return p;
        }
        return null;
    }
    static void aimAlong(Mob a,Plan p){
        a.setYRot(p.yaw);a.setXRot(0);a.setYHeadRot(p.yaw);
    }
    static boolean aim(Mob a,LivingEntity t,ManasSkillInstance i) {
        if(!base(a,t,i)||!budget(a,i)||!(t instanceof Mob foe))return false;
        var active=ACTIVE.get();
        if(active!=null&&active.a==a){
            if(active.t!=foe||active.i!=i||!clear(active.l,a,foe,active.p,true))return false;
            aimAlong(a,active.p);return true;
        }
        var p=plan(a,foe);
        if(p==null)return false;
        aimAlong(a,p);return true;
    }
    static boolean release(Mob a,LivingEntity t,ManasSkillInstance i,int key,Runnable nativeRelease) {
        if(ACTIVE.get()!=null||!base(a,t,i)||!budget(a,i)||!(t instanceof Mob foe))return false;
        Plan p=plan(a,foe);if(p==null)return false;
        var frame=new Frame(a,foe,i,p,key);
        ACTIVE.set(frame);
        try{aimAlong(a,p);nativeRelease.run();return frame.paid&&(frame.hit||frame.reached);}
        catch(Declined aborted){if(Settings.debug)System.getLogger("TensuraACI").log(System.Logger.Level.INFO,"D235-DENIED "+i.getSkillId()+" "+aborted.getMessage());return false;}
        finally{ACTIVE.remove();}
    }
    private static boolean armed(Frame f,boolean recheckNative){
        var ability=TensuraStorages.getAbilityFrom(f.a);
        return base(f.a,f.t,f.i)&&ability!=null&&ability.isAbilityInActivePreset(f.key,f.i.getSkill(),0)
            &&same(f.a.getLookAngle().normalize(),f.p.facing)&&clear(f.l,f.a,f.t,f.p,recheckNative);
    }
    public static boolean scoped(LivingEntity actor){
        var f=ACTIVE.get();return f!=null&&f.a==actor;
    }
    public static void dispatch(LivingEntity actor,ManasSkillInstance i,int key,int mode,Runnable nativeRelease){
        var f=ACTIVE.get();
        if(f==null||f.a!=actor||f.i!=i||f.key!=key||mode!=0||f.dispatch||f.entered||!armed(f,true))throw new Declined("input");
        f.dispatch=true;
        try{nativeRelease.run();}finally{f.dispatch=false;}
    }
    public static void enter(LivingEntity actor,ManasSkillInstance i,int mode,Runnable nativeRelease){
        var f=ACTIVE.get();
        if(f==null||f.a!=actor){nativeRelease.run();return;}
        if(!f.dispatch||f.entered||f.i!=i||mode!=0)return;
        f.entered=true;nativeRelease.run();
    }
    public static boolean energy(LivingEntity actor,ManasSkillInstance i,int mode,BooleanSupplier nativeDebit){
        var f=ACTIVE.get();
        if(f==null||f.a!=actor)return nativeDebit.getAsBoolean();
        if(f.i!=i||mode!=0||!f.entered||!f.dispatch||f.paying||f.paid||!armed(f,true)||!budget(f.a,i))return true;
        f.paying=true;
        try{boolean denied=nativeDebit.getAsBoolean();f.paid=!denied;return denied;}
        finally{f.paying=false;}
    }
    public static void perform(LivingEntity actor,ManasSkillInstance i,int mode,Runnable nativeDash){
        var f=ACTIVE.get();
        if(f==null||f.a!=actor){nativeDash.run();return;}
        if(f.i!=i||mode!=0||!f.dispatch||!f.paid||!armed(f,true))throw new Declined("paid path authority changed");
        // If an actual native hit has already committed, retain the native cooldown/mastery
        // even if callbacks make the remaining movement unsafe. Never issue a refund or a second hit.
        try{nativeDash.run();}catch(Declined aborted){if(!f.hit&&!f.reached)throw aborted;}
    }
    public static Vec3 endpoint(LivingEntity actor,Vec3 nativeEnd){
        var f=ACTIVE.get();
        if(f==null||f.a!=actor)return nativeEnd;
        if(!same(nativeEnd,f.p.end)||!armed(f,false))throw new Declined("endpoint changed");
        return nativeEnd;
    }
    public static List<LivingEntity> recipients(LivingEntity actor,List<LivingEntity> nativeList){
        var f=ACTIVE.get();
        if(f==null||f.a!=actor)return nativeList;
        if(!armed(f,false)||nativeList.stream().noneMatch(e->e==f.t))throw new Declined("recipient candidates="+nativeList.size());
        return List.of(f.t);
    }
    public static boolean strike(LivingEntity actor,LivingEntity t,BooleanSupplier nativeHit){
        var f=ACTIVE.get();
        if(f==null||f.a!=actor)return nativeHit.getAsBoolean();
        if(f.ranDamage||f.t!=t||!armed(f,false))throw new Declined("target-at-hit");
        f.ranDamage=true;f.hit=nativeHit.getAsBoolean();return f.hit;
    }
    public static boolean allowAfterHit(LivingEntity actor,LivingEntity t){
        var f=ACTIVE.get();
        return f==null||f.a!=actor||f.t==t&&f.hit&&armed(f,false);
    }
    public static void move(LivingEntity actor,double x,double y,double z,Runnable nativeMove){
        var f=ACTIVE.get();
        if(f==null||f.a!=actor){nativeMove.run();return;}
        var end=new Vec3(x,y,z);
        if(!f.ranDamage||!same(end,f.p.end)||!armed(f,false)||!f.l.noCollision(actor,actor.getBoundingBox().move(end.subtract(actor.position()))))
            throw new Declined("move arrival");
        nativeMove.run();f.reached=same(actor.position(),end);
        if(!f.reached)throw new Declined("move provider");
    }
}
