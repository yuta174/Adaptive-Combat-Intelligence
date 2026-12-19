package dev.tensura.aci;

import com.github.hvnbael.trnightmare.ability.magic.DragonSlayerKit;
import com.github.hvnbael.trnightmare.ability.magic.fire.firedragon.FireDragonMagic;
import com.github.hvnbael.trnightmare.ability.magic.slayer.*;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmareSlayerArtsMagicConfig.LineArt;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import java.util.*;
import java.util.function.BooleanSupplier;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;

/** Native delayed LineArt scoped by queue identity. Unmarked records are observed, never changed. */
public enum SlayerLines implements AciApi.Adapter {
    INPUT;
    private static final String TYPE="com.github.hvnbael.trnightmare.ability.magic.slayer.ArcaneSlayerSpellMagic";
    private record Lane(double cost,int cd,double len,double radius,int travel,float damage,double launch,float afflict){}
    private static final Lane EARTH=new Lane(1400,5,14,1.3,8,100,.5,2);
    private static final Map<String,Lane> LANES=Map.of(
        "gravity_dragon_wing",EARTH, "sand_devil_spears",EARTH, "space_devil_rift",EARTH, "wood_dragon_root_spear",EARTH,
        "gravity_god_fault_line",new Lane(16000,14,18,1.6,10,240,0,3),
        "crystal_devil_fault",new Lane(16000,14,18,1.6,10,240,.6,3),
        "arcane_dragon_wing",new Lane(1600,6,15,1.5,8,120,.5,4));
    private record Path(Vec3 start,Vec3 end){}
    private static final class Profile {
        static final boolean MATCH=OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11);
    }
    private static final ThreadLocal<Frame> ACTIVE=new ThreadLocal<>();
    private static final Map<Object,Queue> QUEUES=new IdentityHashMap<>();
    private static final Map<SlayerArts.Striker,Lease> LEASES=new IdentityHashMap<>();
    private static final class Frame {
        final Mob a,t;final ManasSkillInstance i;final Lane f;final int key;final Path path;
        SlayerArts.Striker striker;boolean dispatch,entered,paying,paid,queued;
        Frame(Mob a,Mob t,ManasSkillInstance i,Lane f,int key,Path path){this.a=a;this.t=t;this.i=i;this.f=f;this.key=key;this.path=path;}
    }
    private record Queue(Mob a,ServerLevel l,SlayerArts.Striker k,long born,int travel,Lease lease){}
    private static final class Lease {
        final Frame frame; final QueueOwner world; boolean revoked,attempted,hit;
        Lease(Frame f,ServerLevel l,int travel){frame=f;world=new QueueOwner(l,l.getGameTime(),travel);}
    }
    private record QueueOwner(ServerLevel l,long born,int travel){}
    private static final class Declined extends RuntimeException {Declined(){super(null,null,false,false);}}
    public static Set<String> ids(){return LANES.keySet();}
    private static boolean enabled(){return Settings.enabled&&Settings.verifiedDefaults&&Settings.scopedSlayerLines
        &&Settings.nightmaresMagic&&!Settings.legacyNativeAdapters&&Profile.MATCH&&StockCastOwnership.pinnedPair();}
    static SlayerLines adapter(ManasSkillInstance i){
        var id=i.getSkillId();
        return id!=null&&id.getNamespace().equals("trnightmare")&&LANES.containsKey(id.getPath())&&enabled()
            &&i.getModes()==1&&i.getSkill().getClass().getName().equals(TYPE)?INPUT:null;
    }
    private static Lane shape(Mob a,ManasSkillInstance i){
        if(adapter(i)==null)return null;
        try{
            var magic=(ArcaneSlayerSpellMagic)i.getSkill();var f=LANES.get(i.getSkillId().getPath());
            if(!i.getSkillId().equals(magic.spell().location())||!(SlayerForms.art(magic.spell()) instanceof LineArt c)||c.getClass()!=LineArt.class)return null;
            return c.magiculeCost==f.cost&&c.cooldown==f.cd&&c.length==f.len&&c.radius==f.radius&&c.travelTicks==f.travel
                &&c.damage==f.damage&&c.launch==f.launch&&c.effectSeconds==f.afflict
                &&magic.getMagiculeCost(a,i,0)==f.cost&&magic.getDefaultCastTime()==0&&magic.getCastingTime(i,a)>=0
                &&magic.getCastingTime(i,a)<=1&&SchoolSlayerArts.canStart(a,magic.spell())&&SchoolSlayerArts.cooldown(magic.spell())==f.cd?f:null;
        }catch(RuntimeException|LinkageError unavailable){return null;}
    }
    private static boolean live(Mob a,LivingEntity t,ManasSkillInstance i,Lane f){
        if(f==null||a.getClass()!=GoblinEntity.class||!(a.level() instanceof ServerLevel l)||!l.getServer().isSameThread()
            ||t==null||t.getClass()!=Zombie.class||t.level()!=l||l.getEntity(a.getUUID())!=a||l.getEntity(t.getUUID())!=t
            ||a.getTarget()!=t||((Mob)t).getTarget()!=a||((Mob)t).isNoAi()||t.isInvulnerable()||!t.isPickable()
            ||!Combat.eligibleBaseDelayedAttack(a,t)||!Combat.ordinaryMovementMob(a)||a.isBaby()||t.isBaby()
            ||!DragonDashes.floorPose(a)||t.isPassenger()||t.isVehicle()||!a.hasLineOfSight(t)
            ||a.distanceToSqr(t)<25||a.distanceToSqr(t)>(f.len-.5)*(f.len-.5)||Math.abs(a.getY()-t.getY())>.6
            ||a.isShiftKeyDown()||a.isUsingItem()||a.isSleeping()||l.getNearestPlayer(a,32)!=null
            ||NativeOrigins.changing(a)||DragonForceModes.carrying(a)||DemonChannels.busy(a)||SlayerHolds.busy(a)
            ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)||!NativeOwnership.singleOwnerLane(a,t,null)
            ||i.isTemporarySkill()||i.shouldRemove()||i.isToggled()||i.getMastery()<0||i.isMastered(a)||!i.canInteractSkill(a)
            ||shape(a,i)!=f)return false;
        var b=SkillAPI.getSkillsFrom(a);return b!=null&&b.getSkill(i.getSkillId()).orElse(null)==i;
    }
    private static boolean budget(Mob a,ManasSkillInstance i,Lane f){
        var v=TensuraStorages.getExistenceFrom(a);double max=a.getAttributeValue(TensuraAttributes.MAX_MAGICULE);
        return v!=null&&Double.isFinite(max)&&max>0&&Double.isFinite(v.getMagicule())
            &&v.getMagicule()>=f.cost+.1*max&&!i.onCoolDown(0)&&i.canActivateSkill(a,0);
    }
    static boolean busy(Mob a){
        if(!Settings.scopedSlayerLines||QUEUES.isEmpty())return false;
        return QUEUES.values().stream().anyMatch(q->q.a==a&&q.l==a.level()&&q.l.getGameTime()-q.born<=q.travel+2);
    }
    private static Path path(Mob a,Lane f){
        Vec3 axis=FireDragonMagic.flatForward(a);Vec3 start=a.position().add(axis.scale(.8)).add(0,.3,0);
        return new Path(start,start.add(axis.scale(f.len)));
    }
    private static boolean clear(Mob a,Path p){
        ServerLevel l=(ServerLevel)a.level();
        for(int j=0;j<=20;j++)if(!l.hasChunkAt(BlockPos.containing(p.start.lerp(p.end,j/20.))))return false;
        return l.clip(new ClipContext(p.start,p.end,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,a)).getType()==HitResult.Type.MISS;
    }
    private static boolean picking(Mob a,LivingEntity t,Lane f,Path p){
        return clear(a,p)&&DragonSlayerKit.along((ServerLevel)a.level(),a,p.start,p.end,f.radius).stream().anyMatch(e->e==t);
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        if(!Settings.scopedSlayerLines||busy(a))return false;var f=shape(a,i);
        return live(a,a.getTarget(),i,f)&&budget(a,i,f);
    }
    static boolean aim(Mob a,LivingEntity t,ManasSkillInstance i){
        if(!candidate(a,i)||a.getTarget()!=t||!t.onGround())return false;
        var f=shape(a,i);
        a.lookAt(Anchor.EYES,t.getBoundingBox().getCenter());a.setYHeadRot(a.getYRot());
        return picking(a,t,f,path(a,f));
    }
    public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    public int mode(){return 0;}
    public double priority(){return 86;}
    public double range(Mob a,ManasSkillInstance i){var f=shape(a,i);return f==null?0:f.len-.5;}
    public int castTicks(Mob a,ManasSkillInstance i){return ((ArcaneSlayerSpellMagic)i.getSkill()).getCastingTime(i,a);}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return a.getTarget()==t&&candidate(a,i);}

    static boolean release(Mob a,LivingEntity t,ManasSkillInstance i,int key,Runnable stock){
        if(ACTIVE.get()!=null||!aim(a,t,i)||!(t instanceof Mob foe))return false;
        var f=shape(a,i);var x=new Frame(a,foe,i,f,key,path(a,f));ACTIVE.set(x);
        try{stock.run();return x.paid&&x.queued;}
        catch(Declined stopped){return false;}
        finally{ACTIVE.remove();}
    }
    private static boolean armed(Frame x){
        var slots=TensuraStorages.getAbilityFrom(x.a);
        if(busy(x.a)||!live(x.a,x.t,x.i,x.f)||slots==null||!slots.isAbilityInActivePreset(x.key,x.i.getSkill(),0))return false;
        var actual=path(x.a,x.f);
        return DragonDashes.same(x.path.start,actual.start)&&DragonDashes.same(x.path.end,actual.end)&&picking(x.a,x.t,x.f,x.path);
    }
    public static boolean scoped(LivingEntity a){var x=ACTIVE.get();return x!=null&&x.a==a;}
    public static void dispatch(LivingEntity a,ManasSkillInstance i,int key,int mode,Runnable stock){
        var x=ACTIVE.get();
        if(x==null||x.a!=a||x.i!=i||x.key!=key||mode!=0||x.dispatch||x.entered||!armed(x)||!budget(x.a,x.i,x.f))throw new Declined();
        x.dispatch=true;try{stock.run();}finally{x.dispatch=false;}
    }
    public static void enter(LivingEntity a,ManasSkillInstance i,int mode,Runnable stock){
        var x=ACTIVE.get();if(x==null||x.a!=a){stock.run();return;}
        if(!x.dispatch||x.entered||x.i!=i||mode!=0)return;
        x.entered=true;stock.run();
    }
    public static boolean debit(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier stock){
        var x=ACTIVE.get();if(x==null||x.a!=a)return stock.getAsBoolean();
        if(!x.entered||!x.dispatch||x.i!=i||mode!=0||x.paying||x.paid||!armed(x)||!budget(x.a,x.i,x.f))return true;
        x.paying=true;
        try{boolean failed=stock.getAsBoolean();x.paid=!failed;return failed;}finally{x.paying=false;}
    }
    public static boolean cast(SlayerArts.Striker k,BooleanSupplier stock){
        var x=ACTIVE.get();if(x==null||x.a!=k.caster())return stock.getAsBoolean();
        if(!x.paid||!x.dispatch||!x.entered||x.striker!=null||x.i!=k.instance()||x.i.getSkill()!=k.magic()||k.mode()!=0
            ||!x.i.getSkillId().equals(k.spell().location())||!Float.isFinite(k.scale())||k.scale()<=.25f||k.scale()>4||!armed(x))return false;
        x.striker=k;try{return stock.getAsBoolean()&&x.queued;}finally{x.striker=null;}
    }
    public static boolean enqueue(SlayerArts.Striker k,Object task,Vec3 start,Vec3 end,int travel,BooleanSupplier stock){
        if(!Settings.scopedSlayerLines||!(k.caster() instanceof Mob a)||a.getClass()!=GoblinEntity.class
            ||!(a.level() instanceof ServerLevel l)||!l.getServer().isSameThread()||!enabled())return stock.getAsBoolean();
        var x=ACTIVE.get();boolean ours=x!=null&&x.a==a;Lease lease=null;
        if(ours){
            if(!x.paid||x.striker!=k||x.queued||!armed(x)||!task.getClass().getName().equals(TYPE.replace("ArcaneSlayerSpellMagic","SlayerForms$Line"))
                ||!DragonDashes.same(x.path.start,start)||!DragonDashes.same(x.path.end,end)
                ||travel!=Math.max(1,(int)Math.ceil(x.f.travel*start.distanceTo(end)/Math.max(.1,x.f.len)))
                ||travel<x.f.travel||travel>x.f.travel+1)throw new Declined();
            // A full-length endpoint's coordinate roundoff can add one native tick. Retain the actual bound.
            lease=new Lease(x,l,travel);
        }
        boolean ok=stock.getAsBoolean();
        if(ok){
            QUEUES.put(task,new Queue(a,l,k,l.getGameTime(),travel,lease));
            if(ours){LEASES.put(k,lease);x.queued=true;}
        }else if(ours)throw new Declined();
        return ok;
    }
    private static boolean valid(Lease p){
        Frame f=p.frame;long age=p.world.l.getGameTime()-p.world.born;
        return !p.revoked&&f.a.level()==p.world.l&&age>=0&&age<=p.world.travel&&live(f.a,f.t,f.i,f.f)&&clear(f.a,f.path);
    }
    public static void sweep(List<?> nativeLines,MinecraftServer server){
        if(QUEUES.isEmpty()||!server.isSameThread())return;
        var it=QUEUES.entrySet().iterator();
        while(it.hasNext()){
            var e=it.next();var q=e.getValue();
            if(q.l.getServer()!=server)continue;
            boolean present=nativeLines.stream().anyMatch(x->x==e.getKey());
            if(!present||q.lease!=null&&(q.lease.attempted||!valid(q.lease))){
                if(present)nativeLines.removeIf(x->x==e.getKey());
                LEASES.remove(q.k);it.remove();
            }
        }
    }
    public static List<LivingEntity> recipients(Object key,List<LivingEntity> nativeList){
        var p=LEASES.get(key);if(p==null)return nativeList;
        return !p.attempted&&valid(p)&&nativeList.stream().anyMatch(e->e==p.frame.t)?List.of(p.frame.t):List.of();
    }
    public static boolean strike(SlayerArts.Striker k,LivingEntity t,BooleanSupplier stock){
        var p=LEASES.get(k);if(p==null)return stock.getAsBoolean();
        if(p.attempted||p.frame.t!=t||!valid(p))return false;
        p.attempted=true;p.hit=stock.getAsBoolean();return p.hit&&valid(p);
    }
    public static boolean push(Object key,LivingEntity t){
        var p=LEASES.get(key);
        return p==null||p.attempted&&p.hit&&p.frame.t==t&&valid(p);
    }
    public static void target(LivingChangeTargetEvent event){
        if(event.isCanceled()||LEASES.isEmpty()||!(event.getEntity().level() instanceof ServerLevel l)||!l.getServer().isSameThread())return;
        for(var p:LEASES.values()){
            var x=p.frame;
            if(event.getEntity()==x.a&&event.getNewAboutToBeSetTarget()!=x.t||event.getEntity()==x.t&&event.getNewAboutToBeSetTarget()!=x.a)p.revoked=true;
        }
    }
    public static void leave(EntityLeaveLevelEvent event){
        if(LEASES.isEmpty()||!(event.getLevel() instanceof ServerLevel l)||!l.getServer().isSameThread())return;
        for(var p:LEASES.values())if(p.frame.a==event.getEntity()||p.frame.t==event.getEntity())p.revoked=true;
    }
    public static void serverStopped(net.neoforged.neoforge.event.server.ServerStoppedEvent event){
        QUEUES.entrySet().removeIf(e->e.getValue().l.getServer()==event.getServer());
        LEASES.entrySet().removeIf(e->e.getValue().world.l.getServer()==event.getServer());
    }
}
