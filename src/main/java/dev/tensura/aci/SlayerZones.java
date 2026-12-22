package dev.tensura.aci;

import com.github.hvnbael.trnightmare.ability.magic.DragonSlayerKit;
import com.github.hvnbael.trnightmare.ability.magic.slayer.*;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmareSlayerArtsMagicConfig.ZoneArt;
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

/** Exact native ZoneArt; scope pulses, pull and freeze to the original foe and optional healing to the caster. */
public enum SlayerZones implements AciApi.Adapter {
    INPUT;
    private static final String TYPE="com.github.hvnbael.trnightmare.ability.magic.slayer.ArcaneSlayerSpellMagic";
    private record Lane(double cost,int cd,int windup,double range,double radius,int duration,int pulses,
                        float damage,double pull,float afflict,double healShare,boolean extended) {
        Lane(double cost,int cd,int windup,double range,double radius,int duration,int pulses,float damage,double pull,float afflict){
            this(cost,cd,windup,range,radius,duration,pulses,damage,pull,afflict,0,false);
        }
        boolean selfCentered(){return range==0;}
        double selectionRange(){return selfCentered()?radius-.5:healShare>0?radius-1:range;}
        double minimumRange(){return extended?(selfCentered()?2.5:healShare>0?5:12):12;}
    }
    private static final Map<String,Lane> LANES=Map.of(
        "sand_devil_quicksand",new Lane(15000,16,14,24,6,80,4,240,.09,2),
        "sand_devil_great_storm",new Lane(78000,60,30,32,12,80,8,770,.06,3),
        "gravity_dragon_collapse",new Lane(80000,60,30,32,11,70,7,780,.08,4),
        "dark_god_eclipse",new Lane(16000,18,16,24,7,80,4,240,.04,3),
        "space_devil_pocket",new Lane(16000,18,16,24,6,80,4,240,.07,3),
        "gravity_god_well",new Lane(15000,20,10,24,4.5,200,10,200,.12,3),
        "gravity_god_accretion",new Lane(70000,60,30,28,9,120,12,700,.14,4));
    // Exact pinned defaults in NightmareSlayerArtsMagicConfig; Changed values fail closed.
    private static final Map<String,Lane> EXTENDED=Map.of(
        "blood_devil_red_moon",new Lane(80000,60,30,32,10,70,7,780,.03,4,.02,true),
        "light_god_midday_halo",new Lane(16000,18,16,0,6,60,4,260,0,2,0,true),
        "wood_dragon_grove",new Lane(16000,20,16,0,7,100,5,200,0,1,.03,true),
        "ice_devil_frozen_floor",new Lane(16000,20,15,24,6.5,120,6,260,0,3,0,true));
    private static final Map<String,Lane> HAZARDS=Map.of(
        "star_devil_starfall",new Lane(32000,30,24,28,8,100,10,560,0,3,0,true),
        "nuclear_god_fallout",new Lane(16000,18,16,24,6.5,100,5,260,0,6,0,true),
        "nuclear_god_fusion_star",new Lane(70000,60,30,28,12,160,16,720,0,6,0,true));
    private static final Lane GOLD_HOARD=new Lane(16000,18,16,24,6.5,60,6,270,0,0,0,true);
    private static final Lane QUIET_RODS=new Lane(16000,20,14,24,6,120,6,320,0,.5f,0,true);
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
        final Frame frame; final QueueOwner world; final SlayerArts.Striker key; boolean revoked; long lastPulse=Long.MIN_VALUE;
        Lease(Frame f,ServerLevel l,int travel){frame=f;key=f.striker;world=new QueueOwner(l,l.getGameTime(),travel);}
    }
    private record QueueOwner(ServerLevel l,long born,int travel){}
    private static final class Declined extends RuntimeException {Declined(){super(null,null,false,false);}}
    public static Set<String> ids(){return LANES.keySet();}
    private static boolean flags(){return Settings.scopedSlayerZones||Settings.scopedExtendedSlayerZones||Settings.scopedQuietWardStrikes||Settings.scopedGoldDevil||Settings.scopedSlayerHazards;}
    private static boolean enabled(){return Settings.enabled&&Settings.verifiedDefaults&&flags()
        &&Settings.nightmaresMagic&&!Settings.legacyNativeAdapters&&Profile.MATCH&&StockCastOwnership.pinnedPair();}
    private static Lane lane(String id){
        if(HAZARDS.containsKey(id))return ScopedSlayerHazards.configured()?HAZARDS.get(id):null;
        if(id.equals(ScopedGoldDevil.HOARD))return Settings.scopedGoldDevil?GOLD_HOARD:null;
        if(Settings.scopedQuietWardStrikes&&id.equals("lightning_god_rods"))return QUIET_RODS;
        var f=Settings.scopedSlayerZones?LANES.get(id):null;
        return f==null&&Settings.scopedExtendedSlayerZones?EXTENDED.get(id):f;
    }
    static SlayerZones adapter(ManasSkillInstance i){
        var id=i.getSkillId();
        return id!=null&&id.getNamespace().equals("trnightmare")&&lane(id.getPath())!=null&&enabled()
            &&i.getModes()==1&&i.getSkill().getClass().getName().equals(TYPE)?INPUT:null;
    }
    private static Lane shape(Mob a,ManasSkillInstance i){
        if(adapter(i)==null)return null;
        try{
            var magic=(ArcaneSlayerSpellMagic)i.getSkill();var f=lane(i.getSkillId().getPath());
            if(!i.getSkillId().equals(magic.spell().location())||!(SlayerForms.art(magic.spell()) instanceof ZoneArt c)||c.getClass()!=ZoneArt.class)return null;
            if(f.extended&&(c.castTicks!=f.windup||SlayerHazards.school(magic.spell().element())&&!hazard(i)))return null;
            if(f==GOLD_HOARD&&!ScopedGoldDevil.config())return null;
            if(f==QUIET_RODS&&!SlayerQuietWards.clear(magic.spell().element()))return null;
            if(f.extended&&magic.spell()==ArcaneSpell.BLOOD_DEVIL_RED_MOON&&SlayerArts.cfg().SchoolTuning.bloodLifesteal!=.1)return null;
            if(f.extended&&magic.spell()==ArcaneSpell.ICE_DEVIL_FROZEN_FLOOR
                &&(SlayerArts.cfg().WardTuning.floorFreezePulses!=3||SlayerArts.cfg().WardTuning.floorFreezeTicks!=40))return null;
            return c.magiculeCost==f.cost&&c.cooldown==f.cd&&c.range==f.range&&c.radius==f.radius&&c.durationTicks==f.duration&&c.pulses==f.pulses&&c.healShare==f.healShare
                &&c.damage==f.damage&&c.pull==f.pull&&c.effectSeconds==f.afflict
                &&magic.getMagiculeCost(a,i,0)==f.cost&&magic.getCastingTime(i,a)==f.windup&&SchoolSlayerArts.canStart(a,magic.spell())&&SchoolSlayerArts.cooldown(magic.spell())==f.cd?f:null;
        }catch(RuntimeException|LinkageError unavailable){return null;}
    }
    private static boolean live(Mob a,LivingEntity t,ManasSkillInstance i,Lane f){
        if(f==null||a.getClass()!=GoblinEntity.class||!(a.level() instanceof ServerLevel l)||!l.getServer().isSameThread()
            ||t==null||t.getClass()!=Zombie.class||t.level()!=l||l.getEntity(a.getUUID())!=a||l.getEntity(t.getUUID())!=t
            ||a.getTarget()!=t||((Mob)t).getTarget()!=a||((Mob)t).isNoAi()||t.isInvulnerable()||!t.isPickable()
            ||!Combat.eligibleBaseDelayedAttack(a,t)||!Combat.ordinaryMovementMob(a)||a.isBaby()||t.isBaby()
            ||!DragonDashes.floorPose(a)||t.isPassenger()||t.isVehicle()||!a.hasLineOfSight(t)
            ||a.distanceToSqr(t)<f.minimumRange()*f.minimumRange()||a.distanceToSqr(t)>f.selectionRange()*f.selectionRange()||Math.abs(a.getY()-t.getY())>.6
            ||f.extended&&(StockCastOwnership.blocksAci(a)||t.isInWaterOrBubble()||t.isInLava())
            ||a.isShiftKeyDown()||a.isUsingItem()||a.isSleeping()||l.getNearestPlayer(a,32)!=null
            ||NativeOrigins.changing(a)||DragonForceModes.carrying(a)||DemonChannels.busy(a)||SlayerHolds.busy(a)
            ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)||!NativeOwnership.singleOwnerLane(a,t,null)
            ||i.isTemporarySkill()||i.shouldRemove()||i.isToggled()||i.getMastery()<0||i.isMastered(a)||!i.canInteractSkill(a)
            ||shape(a,i)!=f)return false;
        var b=SkillAPI.getSkillsFrom(a);return b!=null&&b.getSkill(i.getSkillId()).orElse(null)==i;
    }
    static boolean hazard(ManasSkillInstance i){return i!=null&&i.getSkillId()!=null&&HAZARDS.containsKey(i.getSkillId().getPath());}
    static boolean hazardAuthority(Mob a,LivingEntity t,ManasSkillInstance i){
        if(!hazard(i))return false;var f=shape(a,i);
        return live(a,t,i,f)&&budget(a,i,f)&&ScopedSlayerHazards.pre(a,t);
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
    private static Vec3 center(Mob a,LivingEntity t,Lane f){return f.selfCentered()?a.position():t.position();}
    private static boolean picking(Mob a,LivingEntity t,Vec3 center,Lane f){
        if(f==null)return false;
        var l=(ServerLevel)a.level();
        var end=f.selfCentered()?t.position():center;
        for(int j=0;j<=16;j++)if(!l.hasChunkAt(BlockPos.containing(a.position().lerp(end,j/16.))))return false;
        if(DragonSlayerKit.lookTarget(a,f.selfCentered()?f.radius:f.range)!=t
            ||f.healShare>0&&!DragonSlayerKit.inside(a,center,f.radius))return false;
        if(f.selfCentered())return DragonDashes.same(a.position(),center)&&DragonSlayerKit.inside(t,center,f.radius);
        return DragonDashes.same(SlayerArts.aimPoint(l,a,f.range),center)&&DragonDashes.same(t.position(),center);
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        if(!flags()||busy(a))return false;var f=shape(a,i);
        return live(a,a.getTarget(),i,f)&&(!hazard(i)||ScopedSlayerHazards.pre(a,a.getTarget())&&ScopedGoldDevilCharge.ready(a,i))&&(f!=GOLD_HOARD||ScopedGoldDevilCharge.ready(a,i)&&ScopedGoldDevil.clean(a,a.getTarget(),i))&&(f.healShare<=0||a.getHealth()<a.getMaxHealth()*.9f)&&budget(a,i,f);
    }
    static boolean aim(Mob a,LivingEntity t,ManasSkillInstance i){
        if(!candidate(a,i)||a.getTarget()!=t||!t.onGround())return false;
        a.lookAt(Anchor.EYES,t.getBoundingBox().getCenter());a.setYHeadRot(a.getYRot());
        var f=shape(a,i);return f!=null&&picking(a,t,center(a,t,f),f);
    }
    public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    public int mode(){return 0;}
    public double priority(){return 86;}
    public double range(Mob a,ManasSkillInstance i){var f=shape(a,i);return f==null?0:f.selectionRange();}
    public int castTicks(Mob a,ManasSkillInstance i){return ((ArcaneSlayerSpellMagic)i.getSkill()).getCastingTime(i,a);}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return a.getTarget()==t&&candidate(a,i);}

    static boolean release(Mob a,LivingEntity t,ManasSkillInstance i,int key,Runnable stock){
        if(ACTIVE.get()!=null||!aim(a,t,i)||!(t instanceof Mob foe))return false;
        var f=shape(a,i);if(f==null)return false;
        var x=new Frame(a,foe,i,f,key,center(a,t,f));ACTIVE.set(x);
        try{
            if(x.f==GOLD_HOARD||hazard(i))return ScopedGoldDevilCharge.release(a,t,i,key,stock)&&x.paid&&x.queued;
            stock.run();return x.paid&&x.queued;
        }
        catch(Declined stopped){return false;}
        finally{ACTIVE.remove();}
    }
    private static boolean armed(Frame x){
        var slots=TensuraStorages.getAbilityFrom(x.a);
        if(busy(x.a)||!live(x.a,x.t,x.i,x.f)||slots==null||!slots.isAbilityInActivePreset(x.key,x.i.getSkill(),0))return false;
        return (!hazard(x.i)||x.queued||ScopedSlayerHazards.pre(x.a,x.t)||ScopedSlayerHazards.owns(x.striker,x.a,x.t))&&(x.f!=GOLD_HOARD||ScopedGoldDevil.clean(x.a,x.t,x.i))&&picking(x.a,x.t,x.center,x.f);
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
            if(x.f!=GOLD_HOARD&&!hazard(i)){boolean failed=stock.getAsBoolean();x.paid=!failed;return failed;}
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
        x.striker=k;try{return ScopedSlayerHazards.cast(k,x.a,x.t,x.f.duration,()->stock.getAsBoolean()&&x.queued);}finally{x.striker=null;}
    }
    public static boolean enqueue(SlayerArts.Striker k,Object task,Vec3 center,int travel,BooleanSupplier stock){
        if(!flags()||!(k.caster() instanceof Mob a)||a.getClass()!=GoblinEntity.class
            ||!(a.level() instanceof ServerLevel l)||!l.getServer().isSameThread()||!enabled())return stock.getAsBoolean();
        var x=ACTIVE.get();boolean ours=x!=null&&x.a==a;Lease lease=null;
        if(ours){
            if(!x.paid||x.striker!=k||x.queued||!armed(x)||!task.getClass().getName().equals(TYPE.replace("ArcaneSlayerSpellMagic","SlayerForms$Zone"))
                ||!DragonDashes.same(x.center,center)||travel!=x.f.duration)throw new Declined();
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
        return !p.revoked&&(!hazard(f.i)||ScopedSlayerHazards.late(p.key,f.t))&&f.a.level()==p.world.l&&age>=0&&age<p.world.travel&&live(f.a,f.t,f.i,f.f)
            &&p.world.l.hasChunkAt(BlockPos.containing(f.center))
            &&DragonSlayerKit.inside(f.t,f.center,f.f.radius);
    }
    public static void sweep(List<?> nativeLines,MinecraftServer server){
        if(QUEUES.isEmpty()||!server.isSameThread())return;
        var it=QUEUES.entrySet().iterator();
        while(it.hasNext()){
            var e=it.next();var q=e.getValue();
            if(q.l.getServer()!=server)continue;
            boolean present=nativeLines.stream().anyMatch(x->x==e.getKey());
            if(!present||q.lease!=null&&(!valid(q.lease))){
                if(present)nativeLines.removeIf(x->x==e.getKey());
                LEASES.remove(q.k);it.remove();
            }
        }
    }
        public static void pull(Object key,Runnable stock){
        var p=LEASES.get(key);
        if(p==null){stock.run();return;}
        if(PULL.get()!=null||!valid(p))return;
        PULL.set(p);try{stock.run();}finally{PULL.remove();}
    }
    public static List<LivingEntity> pulled(List<LivingEntity> nativeList){
        var p=PULL.get();
        return p==null?nativeList:valid(p)&&nativeList.stream().anyMatch(e->e==p.frame.t)?List.of(p.frame.t):List.of();
    }
    public static List<LivingEntity> recipients(Object key,List<LivingEntity> nativeList){
        var p=LEASES.get(key);if(p==null)return nativeList;
        return valid(p)&&nativeList.stream().anyMatch(e->e==p.frame.t)?List.of(p.frame.t):List.of();
    }
    /** The second query belongs solely to native healShare; never add a caster absent from the native list. */
    public static List<LivingEntity> healed(Object key,List<LivingEntity> nativeList){
        var p=LEASES.get(key);if(p==null||!p.frame.f.extended)return nativeList;
        var a=p.frame.a;
        return valid(p)&&p.frame.f.healShare>0&&a.getHealth()<a.getMaxHealth()
            &&nativeList.stream().anyMatch(e->e==a)?List.of(a):List.of();
    }
    /** Frozen Floor's independent post-damage freeze call does not pass through strike. */
    public static boolean freeze(Object key,LivingEntity t,int ticks){
        var p=LEASES.get(key);if(p==null||!p.frame.f.extended)return true;
        return t==p.frame.t&&ticks==40&&p.frame.i.getSkillId().getPath().equals("ice_devil_frozen_floor")
            &&p.lastPulse==p.world.l.getGameTime()&&valid(p);
    }
    public static boolean quietWardHit(SlayerArts.Striker k,LivingEntity t){
        var p=LEASES.get(k);
        return p==null||p.frame.f!=QUIET_RODS||p.frame.t==t&&valid(p)&&SlayerQuietWards.clear(k.element());
    }
    public static void goldStrike(SlayerArts.Striker k,LivingEntity t,float damage,float seconds,Runnable stock){
        var p=LEASES.get(k);
        if(p==null||p.frame.f!=GOLD_HOARD){stock.run();return;}
        long age=p.world.l.getGameTime()-p.world.born;
        if(t!=p.frame.t||!valid(p)||age<0||age>=60||age%10!=0)return;
        ScopedGoldDevil.contact(k,t,damage,seconds,()->valid(p)&&p.frame.t==t,stock);
    }
    public static boolean strike(SlayerArts.Striker k,LivingEntity t,BooleanSupplier stock){
        var p=LEASES.get(k);if(p==null)return stock.getAsBoolean();
        if(p.frame.t!=t||!valid(p))return false;
        long tick=p.world.l.getGameTime();
        if(tick<=p.lastPulse)return false;
        p.lastPulse=tick;
        return stock.getAsBoolean()&&valid(p);
    }
    public static void target(LivingChangeTargetEvent event){
        if(!event.isCanceled()&&event.getEntity().level() instanceof ServerLevel w&&w.getServer().isSameThread())
            ScopedGoldDevil.target(event.getEntity(),event.getNewAboutToBeSetTarget(),false);
        if(event.isCanceled()||LEASES.isEmpty()||!(event.getEntity().level() instanceof ServerLevel l)||!l.getServer().isSameThread())return;
        for(var p:LEASES.values()){
            var x=p.frame;
            if(event.getEntity()==x.a&&event.getNewAboutToBeSetTarget()!=x.t||event.getEntity()==x.t&&event.getNewAboutToBeSetTarget()!=x.a)p.revoked=true;
        }
    }
    public static void leave(EntityLeaveLevelEvent event){
        if(event.getLevel() instanceof ServerLevel w&&w.getServer().isSameThread())ScopedGoldDevil.target(event.getEntity(),null,true);
        if(LEASES.isEmpty()||!(event.getLevel() instanceof ServerLevel l)||!l.getServer().isSameThread())return;
        for(var p:LEASES.values())if(p.frame.a==event.getEntity()||p.frame.t==event.getEntity())p.revoked=true;
    }
    public static void serverStopped(net.neoforged.neoforge.event.server.ServerStoppedEvent event){
        ScopedGoldDevil.stopped(event.getServer());
        QUEUES.entrySet().removeIf(e->e.getValue().l.getServer()==event.getServer());
        LEASES.entrySet().removeIf(e->e.getValue().world.l.getServer()==event.getServer());
    }
}
