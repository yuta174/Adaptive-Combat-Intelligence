package dev.tensura.aci;

import com.github.hvnbael.trnightmare.ability.magic.DragonSlayerKit;
import com.github.hvnbael.trnightmare.ability.magic.slayer.*;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmareSlayerArtsMagicConfig.BurstArt;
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
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;

/** Native non-hazard BurstArt, with one original foe for the delayed pull and impact. */
public enum SlayerBursts implements AciApi.Adapter {
    INPUT;
    private static final String TYPE="com.github.hvnbael.trnightmare.ability.magic.slayer.ArcaneSlayerSpellMagic";
    private record Lane(double cost,int cd,double radius,int delay,float damage,double pull,float afflict){}
    private static final Map<String,Lane> LANES=Map.of(
        "space_devil_annihilation",new Lane(80000,60,10,18,820,.12,4),
        "gravity_god_event_horizon",new Lane(80000,60,11,40,780,.09,8),
        "gravity_god_moonfall",new Lane(90000,90,10,60,950,.06,6),
        "wood_dragon_world_tree",new Lane(80000,60,10,20,790,0,1.5f),
        "wood_dragon_verdant_serpent",new Lane(85000,90,9,45,900,0,3));
    private static final Map<String,Lane> HAZARDS=Map.of(
        "star_devil_supernova",new Lane(110000,110,13,50,1150,.10,6),
        "nuclear_god_reactor_collapse",new Lane(80000,60,11,30,790,0,10));
    private static final Lane MIDAS=new Lane(80000,60,9,16,800,0,0);
    private static final String MUSHROOM_ID="nuclear_god_mushroom_cloud";
    private static final Lane MUSHROOM=new Lane(120000,120,14,50,1100,.04,12);
    static boolean mushroom(ManasSkillInstance i){return i!=null&&i.getSkillId()!=null&&"trnightmare".equals(i.getSkillId().getNamespace())
        &&MUSHROOM_ID.equals(i.getSkillId().getPath());}
    private static boolean hazardPre(Mob a,LivingEntity t,ManasSkillInstance i){
        return mushroom(i)?ScopedSlayerHazards.pre(a,t,ArcaneSpell.NUCLEAR_GOD_MUSHROOM_CLOUD):ScopedSlayerHazards.pre(a,t);
    }

    private static Lane lane(String path){
        if(MUSHROOM_ID.equals(path))return Settings.scopedMushroomCloud&&ScopedSlayerHazards.configured(ArcaneSpell.NUCLEAR_GOD_MUSHROOM_CLOUD)?MUSHROOM:null;
        if(HAZARDS.containsKey(path))return ScopedSlayerHazards.configured()?HAZARDS.get(path):null;
        return path.equals(ScopedGoldDevil.MIDAS)?(Settings.scopedGoldDevil?MIDAS:null)
            :(Settings.scopedSlayerBursts?LANES.get(path):null);
    }
    private static boolean flags(){return Settings.scopedSlayerBursts||Settings.scopedGoldDevil||Settings.scopedSlayerHazards||Settings.scopedMushroomCloud;}
    private static final int WINDUP=30;
    private static final double RANGE=32;
    private static final class Profile {
        static final boolean MATCH=OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11);
    }
    private static final ThreadLocal<Frame> ACTIVE=new ThreadLocal<>();
    private static final ThreadLocal<Lease> PULL=new ThreadLocal<>();
    private static final Map<Object,Queue> QUEUES=new IdentityHashMap<>();
    private static final Map<SlayerArts.Striker,Lease> LEASES=new IdentityHashMap<>();
    private static final class Frame {
        final Mob a,t;final ManasSkillInstance i;final Lane f;final int key;final Vec3 center;
        SlayerArts.Striker striker;boolean dispatch,entered,paying,paid,queued;
        Frame(Mob a,Mob t,ManasSkillInstance i,Lane f,int key,Vec3 center){this.a=a;this.t=t;this.i=i;this.f=f;this.key=key;this.center=center;}
    }
    private record Queue(Mob a,ServerLevel l,SlayerArts.Striker k,long born,int travel,Lease lease){}
    private static final class Lease {
        final Frame frame; final QueueOwner world; final SlayerArts.Striker key; boolean revoked,attempted,hit;
        Lease(Frame f,ServerLevel l,int travel){frame=f;key=f.striker;world=new QueueOwner(l,l.getGameTime(),travel);}
    }
    private record QueueOwner(ServerLevel l,long born,int travel){}
    private static final class Declined extends RuntimeException {Declined(){super(null,null,false,false);}}
    public static Set<String> ids(){return LANES.keySet();}
    private static boolean enabled(){return Settings.enabled&&Settings.verifiedDefaults&&flags()
        &&Settings.nightmaresMagic&&!Settings.legacyNativeAdapters&&Profile.MATCH&&StockCastOwnership.pinnedPair();}
    static SlayerBursts adapter(ManasSkillInstance i){
        var id=i.getSkillId();
        return id!=null&&id.getNamespace().equals("trnightmare")&&lane(id.getPath())!=null&&enabled()
            &&i.getModes()==1&&i.getSkill().getClass().getName().equals(TYPE)?INPUT:null;
    }
    private static Lane shape(Mob a,ManasSkillInstance i){
        if(adapter(i)==null)return null;
        try{
            var magic=(ArcaneSlayerSpellMagic)i.getSkill();var f=lane(i.getSkillId().getPath());
            if(!i.getSkillId().equals(magic.spell().location())||!(SlayerForms.art(magic.spell()) instanceof BurstArt c)||c.getClass()!=BurstArt.class)return null;
            if(f==MIDAS&&!ScopedGoldDevil.config())return null;
            if(f==MUSHROOM&&(!VerifiedLanes.pinnedCore()||c!=SlayerArts.cfg().NuclearGodMushroomCloud||c.castTicks!=30
                ||magic.getAuraCost(a,i,0)!=0D||!ScopedMushroomFallout.shape()))return null;
            return c.magiculeCost==f.cost&&c.cooldown==f.cd&&c.range==RANGE&&c.radius==f.radius&&c.delayTicks==f.delay
                &&c.damage==f.damage&&c.pull==f.pull&&c.effectSeconds==f.afflict
                &&magic.getMagiculeCost(a,i,0)==f.cost&&magic.getCastingTime(i,a)==WINDUP&&SchoolSlayerArts.canStart(a,magic.spell())&&SchoolSlayerArts.cooldown(magic.spell())==f.cd?f:null;
        }catch(RuntimeException|LinkageError unavailable){return null;}
    }
    private static boolean live(Mob a,LivingEntity t,ManasSkillInstance i,Lane f){
        if(f==null||a.getClass()!=GoblinEntity.class||!(a.level() instanceof ServerLevel l)||!l.getServer().isSameThread()
            ||t==null||t.getClass()!=Zombie.class||t.level()!=l||l.getEntity(a.getUUID())!=a||l.getEntity(t.getUUID())!=t
            ||a.getTarget()!=t||((Mob)t).getTarget()!=a||((Mob)t).isNoAi()||t.isInvulnerable()||!t.isPickable()
            ||f==MUSHROOM&&(i.isSubInstance()||StockCastOwnership.blocksAci(a)||StockCastOwnership.blocksAci((Mob)t)
                ||SerpentLance.summoned(a)||SerpentLance.summoned((Mob)t)||l.getNearestPlayer(a,48)!=null||l.getNearestPlayer(t,48)!=null
                ||!ScopedMushroomFallout.loaded(l,t.position(),16))
            ||!Combat.eligibleBaseDelayedAttack(a,t)||!Combat.ordinaryMovementMob(a)||a.isBaby()||t.isBaby()
            ||!DragonDashes.floorPose(a)||t.isPassenger()||t.isVehicle()||!a.hasLineOfSight(t)
            ||a.distanceToSqr(t)<144||a.distanceToSqr(t)>RANGE*RANGE||Math.abs(a.getY()-t.getY())>.6
            ||a.isShiftKeyDown()||a.isUsingItem()||a.isSleeping()||l.getNearestPlayer(a,32)!=null
            ||NativeOrigins.changing(a)||DragonForceModes.carrying(a)||DemonChannels.busy(a)||SlayerHolds.busy(a)
            ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)||!NativeOwnership.singleOwnerLane(a,t,null)
            ||i.isTemporarySkill()||i.shouldRemove()||i.isToggled()||i.getMastery()<0||i.isMastered(a)||!i.canInteractSkill(a)
            ||shape(a,i)!=f)return false;
        var b=SkillAPI.getSkillsFrom(a);return b!=null&&b.getSkill(i.getSkillId()).orElse(null)==i;
    }
    static boolean hazard(ManasSkillInstance i){return i!=null&&i.getSkillId()!=null&&(HAZARDS.containsKey(i.getSkillId().getPath())||Settings.scopedMushroomCloud&&mushroom(i));}
    static boolean hazardAuthority(Mob a,LivingEntity t,ManasSkillInstance i){
        if(!hazard(i))return false;var f=shape(a,i);
        return live(a,t,i,f)&&budget(a,i,f)&&hazardPre(a,t,i);
    }
    private static boolean budget(Mob a,ManasSkillInstance i,Lane f){
        var v=TensuraStorages.getExistenceFrom(a);double max=a.getAttributeValue(TensuraAttributes.MAX_MAGICULE);
        return v!=null&&Double.isFinite(max)&&max>0&&Double.isFinite(v.getMagicule())
            &&v.getMagicule()>=f.cost+.1*max&&!i.onCoolDown(0)&&i.canActivateSkill(a,0);
    }
    static boolean busy(Mob a){
        if(!flags()||QUEUES.isEmpty())return false;
        return QUEUES.values().stream().anyMatch(q->q.a==a&&q.l==a.level()&&q.l.getGameTime()-q.born<=q.travel+2);
    }
    private static boolean picking(Mob a,LivingEntity t,Vec3 center,ManasSkillInstance i){
        var l=(ServerLevel)a.level();
        if(mushroom(i)&&!ScopedMushroomFallout.loaded(l,center,16))return false;
        for(int j=0;j<=16;j++)if(!l.hasChunkAt(BlockPos.containing(a.position().lerp(center,j/16.))))return false;
        boolean cloud=mushroom(i);
        double nativeRange=RANGE;
        if(cloud){
            var existence=TensuraStorages.getExistenceFrom(a);
            if(existence==null||!Double.isFinite(existence.getEP())||existence.getEP()<0)return false;
            var cfg=SlayerArts.cfg().NuclearTraits;
            // Pinned SlayerForms.burstRange special case (Mushroom/Reactors); preserve the native aim search radius.
            nativeRange=Math.max(RANGE,Math.min(Math.max(RANGE,cfg.secretArtMaxRange),RANGE+Math.max(0D,cfg.secretArtRangePerMillionEp)*existence.getEP()/1_000_000D));
        }
        var heading=a.getLookAngle();var end=a.getEyePosition().add(heading.scale(cloud?nativeRange:72D));
        var whole=new net.minecraft.world.phys.AABB(a.getEyePosition(),end);
        return (!cloud&&!"nuclear_god_reactor_collapse".equals(i.getSkillId().getPath())||ScopedMushroomFallout.loadedRay(l,whole))
            &&DragonSlayerKit.lookTarget(a,nativeRange)==t
            &&DragonDashes.same(SlayerArts.aimPoint(l,a,nativeRange),center)
            &&DragonDashes.same(t.position(),center);
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        if(!flags()||busy(a))return false;var f=shape(a,i);
        return live(a,a.getTarget(),i,f)&&(!hazard(i)||hazardPre(a,a.getTarget(),i)&&ScopedGoldDevilCharge.ready(a,i))&&(f!=MIDAS||ScopedGoldDevilCharge.ready(a,i)&&ScopedGoldDevil.clean(a,a.getTarget(),i))&&budget(a,i,f);
    }
    static boolean aim(Mob a,LivingEntity t,ManasSkillInstance i){
        if(!candidate(a,i)||a.getTarget()!=t||!t.onGround())return false;
        a.lookAt(Anchor.EYES,t.getBoundingBox().getCenter());a.setYHeadRot(a.getYRot());
        return picking(a,t,t.position(),i);
    }
    public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    public int mode(){return 0;}
    public double priority(){return 86;}
    public double range(Mob a,ManasSkillInstance i){var f=shape(a,i);return f==null?0:RANGE;}
    public int castTicks(Mob a,ManasSkillInstance i){return ((ArcaneSlayerSpellMagic)i.getSkill()).getCastingTime(i,a);}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return a.getTarget()==t&&candidate(a,i);}

    static boolean release(Mob a,LivingEntity t,ManasSkillInstance i,int key,Runnable stock){
        if(ACTIVE.get()!=null||!aim(a,t,i)||!(t instanceof Mob foe))return false;
        var f=shape(a,i);var x=new Frame(a,foe,i,f,key,t.position());ACTIVE.set(x);
        try{
            if(x.f==MIDAS||hazard(i))return ScopedGoldDevilCharge.release(a,t,i,key,stock)&&x.paid&&x.queued;
            stock.run();return x.paid&&x.queued;
        }
        catch(Declined stopped){return false;}
        finally{ACTIVE.remove();}
    }
    private static boolean armed(Frame x){
        var slots=TensuraStorages.getAbilityFrom(x.a);
        if(busy(x.a)||!live(x.a,x.t,x.i,x.f)||slots==null||!slots.isAbilityInActivePreset(x.key,x.i.getSkill(),0))return false;
        return (!hazard(x.i)||x.queued||hazardPre(x.a,x.t,x.i)||ScopedSlayerHazards.owns(x.striker,x.a,x.t))&&(x.f!=MIDAS||ScopedGoldDevil.clean(x.a,x.t,x.i))&&picking(x.a,x.t,x.center,x.i);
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
        try{
            if(x.f!=MIDAS&&!hazard(i)){boolean failed=stock.getAsBoolean();x.paid=!failed;return failed;}
            if(!ScopedGoldDevilCharge.released(a))return true;
            var ep=TensuraStorages.getExistenceFrom(a);if(ep==null||!Double.isFinite(ep.getAura())||!Double.isFinite(ep.getMagicule()))return true;
            double mp=ep.getMagicule(),ap=ep.getAura();
            x.paid=!stock.getAsBoolean()&&ep==TensuraStorages.getExistenceFrom(a)&&Math.abs(mp-ep.getMagicule()-x.f.cost)<1.e-5&&ap==ep.getAura();
            return !x.paid;
        }finally{x.paying=false;}
    }
    public static boolean cast(SlayerArts.Striker k,BooleanSupplier stock){
        var x=ACTIVE.get();if(x==null||x.a!=k.caster())return stock.getAsBoolean();
        if(!x.paid||!x.dispatch||!x.entered||x.striker!=null||x.i!=k.instance()||x.i.getSkill()!=k.magic()||k.mode()!=0||SlayerHazards.school(k.element())&&!hazard(x.i)
            ||!x.i.getSkillId().equals(k.spell().location())||!Float.isFinite(k.scale())||k.scale()<=.25f||k.scale()>4||!armed(x))return false;
        x.striker=k;try{return ScopedSlayerHazards.cast(k,x.a,x.t,x.f==MUSHROOM?650:x.f.delay,()->stock.getAsBoolean()&&x.queued);}finally{x.striker=null;}
    }
    public static boolean enqueue(SlayerArts.Striker k,Object task,Vec3 center,int travel,BooleanSupplier stock){
        if(!flags()||!(k.caster() instanceof Mob a)||a.getClass()!=GoblinEntity.class
            ||!(a.level() instanceof ServerLevel l)||!l.getServer().isSameThread()||!enabled())return stock.getAsBoolean();
        var x=ACTIVE.get();boolean ours=x!=null&&x.a==a;Lease lease=null;
        if(ours){
            if(!x.paid||x.striker!=k||x.queued||!armed(x)||!task.getClass().getName().equals(TYPE.replace("ArcaneSlayerSpellMagic","SlayerForms$Burst"))
                ||!DragonDashes.same(x.center,center)||travel!=x.f.delay)throw new Declined();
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
        return !p.revoked&&(!hazard(f.i)||ScopedSlayerHazards.late(p.key,f.t))&&f.a.level()==p.world.l&&age>=0&&age<=p.world.travel&&live(f.a,f.t,f.i,f.f)
            &&p.world.l.hasChunkAt(BlockPos.containing(f.center))
            &&DragonSlayerKit.inside(f.t,f.center.add(0,1,0),f.f.radius);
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
        public static void pull(Object key,Runnable stock){
        var p=LEASES.get(key);
        if(p==null){stock.run();return;}
        if(PULL.get()!=null||p.attempted||!valid(p))return;
        PULL.set(p);try{stock.run();}finally{PULL.remove();}
    }
    public static List<LivingEntity> pulled(List<LivingEntity> nativeList){
        var p=PULL.get();
        return p==null?nativeList:valid(p)&&nativeList.stream().anyMatch(e->e==p.frame.t)?List.of(p.frame.t):List.of();
    }
    public static List<LivingEntity> recipients(Object key,List<LivingEntity> nativeList){
        var p=LEASES.get(key);if(p==null)return nativeList;
        return !p.attempted&&valid(p)&&(p.frame.f!=MIDAS||ScopedGoldDevil.clean(p.frame.a,p.frame.t,p.frame.i))&&nativeList.stream().anyMatch(e->e==p.frame.t)?List.of(p.frame.t):List.of();
    }
    public static void goldStrike(SlayerArts.Striker k,LivingEntity t,float damage,float seconds,Runnable stock){
        var p=LEASES.get(k);
        if(p==null||p.frame.f!=MIDAS){stock.run();return;}
        if(!valid(p)||t!=p.frame.t||p.attempted||p.world.l.getGameTime()-p.world.born!=16)return;
        ScopedGoldDevil.contact(k,t,damage,seconds,()->valid(p)&&t==p.frame.t,stock);
    }
    public static void goldEncase(SlayerArts.Striker k,LivingEntity t,int ticks,Runnable stock){
        var p=LEASES.get(k);
        if(p==null||p.frame.f!=MIDAS){stock.run();return;}
        if(p.attempted&&t==p.frame.t&&valid(p))
            ScopedGoldDevil.midas(k,t,ticks,()->p.attempted&&t==p.frame.t&&valid(p),stock);
    }
    public static LivingEntity mushroomSeed(SlayerArts.Striker k,Vec3 p){
        var l=LEASES.get(k);
        return l!=null&&l.frame.f==MUSHROOM&&l.frame.striker==k&&l.attempted&&valid(l)
            &&l.world.l.getGameTime()-l.world.born==50&&DragonDashes.same(l.frame.center,p)
            &&ScopedMushroomFallout.loaded(l.world.l,p,16)?l.frame.t:null;
    }
    public static boolean strike(SlayerArts.Striker k,LivingEntity t,BooleanSupplier stock){
        if(ScopedMushroomFallout.isChildStrike(k))return ScopedMushroomFallout.late(k,t)&&stock.getAsBoolean();
        var p=LEASES.get(k);if(p==null)return stock.getAsBoolean();
        if(p.attempted||p.frame.t!=t||!valid(p))return false;
        p.attempted=true;p.hit=stock.getAsBoolean();return p.hit&&valid(p);
    }
    public static boolean push(Object key,LivingEntity t){
        var p=LEASES.get(key);
        return p==null||p.attempted&&(p.hit||p.frame.f==MIDAS)&&p.frame.t==t&&valid(p);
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
