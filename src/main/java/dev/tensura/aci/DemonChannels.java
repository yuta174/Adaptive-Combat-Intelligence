package dev.tensura.aci;

import com.github.hvnbael.trnightmare.ability.magic.demon.DemonArt;
import com.github.hvnbael.trnightmare.ability.magic.demon.DemonArtMagic;
import com.github.hvnbael.trnightmare.ability.magic.demon.DemonArts;
import com.github.hvnbael.trnightmare.config.mob.BarujaConfig;
import com.github.hvnbael.trnightmare.config.mob.HendricksonConfig;
import com.github.hvnbael.trnightmare.config.mob.GreyDemonConfig;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import com.github.hvnbael.trnightmare.config.mob.RedDemonConfig;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import java.lang.ref.WeakReference;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;

/** One original-opponent lease on the exact native DemonArts scheduled Task object. */
public enum DemonChannels implements AciApi.Adapter {
    INPUT;
    private static final String CLASS="com.github.hvnbael.trnightmare.ability.magic.demon.DemonArtMagic";
    private enum Lane {
        BREATH("infernal_breath",3000,10,8,40,14),
        BURN("dark_burn",4000,10,9,24,10),
        VOID("void_ray",8000,30,20,46,64),
        GREY("grey_ray",3500,20,8,1,48),
        SNOW("dark_snow",4000,18,12,160,10),
        NEBULA("dark_nebula",6000,30,18,40,10),
        GOK("gokuencho",15000,24,25,163,64);
        boolean greyField(){return this==SNOW||this==NEBULA;}
        boolean fullRay(){return this==VOID||this==GREY;}
        final String id;final double cost,reach;final int cast,cd,ticks;
        Lane(String id,double cost,int cast,int cd,int ticks,double reach){
            this.id=id;this.cost=cost;this.cast=cast;this.cd=cd;this.ticks=ticks;this.reach=reach;
        }
    }
    private static final Map<String,Lane> LANES=Map.of("infernal_breath",Lane.BREATH,"dark_burn",Lane.BURN,"void_ray",Lane.VOID,
        "grey_ray",Lane.GREY,"dark_snow",Lane.SNOW,"dark_nebula",Lane.NEBULA,"gokuencho",Lane.GOK);
    public static final String GOK_BODY="com.github.hvnbael.trnightmare.entity.demon.GokuenchoEntity";
    private static final String GOK_TAG="tensura_aci_native_gokuencho_v1";
    public interface GokBody {
        ManasSkillInstance aci$gokSkill();
        int aci$gokTarget();
        boolean aci$gokLanded();
    }
    private record GokEntry(Lease cast,Entity body){}
    private static final Map<Entity,Lease> GOK_FIELDS=new WeakHashMap<>();
    private static final Map<Mob,GokPrep> GOK_PREP=new WeakHashMap<>();
    private static final class GokPrep {
        final WeakReference<Mob> original;
        final ManasSkillInstance skill; final int key; final long born;
        io.github.manasmods.manascore.skill.impl.TickingSkill held; boolean revoked;
        GokPrep(Mob a,Mob t,ManasSkillInstance i,int key){original=new WeakReference<>(t);skill=i;this.key=key;born=a.level().getGameTime();}
    }
    private static final String GREY_BODY="com.github.hvnbael.trnightmare.entity.demon.GreyDemonSpellEntity";
    private static final String GREY_TAG="tensura_aci_exact_grey_field";
    private static final Map<Entity,Lease> GREY_FIELDS=new WeakHashMap<>();
    private static final WeakHashMap<Mob,Long> GREY_TIME=new WeakHashMap<>();
    private static final class Profile {
        static final boolean MATCH=OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11);
    }
    private static final class Lease {
        final WeakReference<Mob> actor,foe;final WeakReference<ManasSkillInstance> skill;final ServerLevel level;
        final Lane lane;final long started;
        boolean revoked;long currentTick=Long.MIN_VALUE;int lastAge=-1;
        Lease(Mob a,Mob t,ManasSkillInstance i,Lane lane){
            actor=new WeakReference<>(a);foe=new WeakReference<>(t);skill=new WeakReference<>(i);
            level=(ServerLevel)a.level();this.lane=lane;started=level.getGameTime();
        }
    }
    private static final class Begin {
        final Mob a,t;final ManasSkillInstance i;final Lane lane;final int key;
        boolean dispatch,entered,paid,paying,performing,enqueued,greyRaySeen,bodyAttempt;
        GokEntry gok; boolean accepted;
        Begin(Mob a,Mob t,ManasSkillInstance i,Lane lane,int key){this.a=a;this.t=t;this.i=i;this.lane=lane;this.key=key;}
    }
    private static final class Stop extends RuntimeException {Stop(){super(null,null,false,false);}}
    private record Tag(WeakReference<Mob> actor,Lease lease,long started){}
    private static final Map<Object,Tag> TASKS=new WeakHashMap<>();
    private static final Map<Mob,Lease> BUSY=new WeakHashMap<>();
    private static final ThreadLocal<Begin> START=new ThreadLocal<>();
    private static final ThreadLocal<Lease> PULSE=new ThreadLocal<>();
    public static Set<String> ids(){return LANES.keySet();}
    static boolean enabled(){
        return Settings.enabled&&Settings.verifiedDefaults&&(Settings.demonChannels||Settings.scopedDemonFlame)&&Settings.nightmaresMagic
            &&!Settings.legacyNativeAdapters&&Profile.MATCH&&StockCastOwnership.pinnedPair();
    }
    static DemonChannels adapter(ManasSkillInstance i){
        var id=i.getSkillId();
        return id!=null&&id.getNamespace().equals("trnightmare")&&LANES.containsKey(id.getPath())
            &&(id.getPath().equals("gokuencho")?Settings.scopedDemonFlame:Settings.demonChannels)&&enabled()&&i.getModes()==1&&i.getSkill().getClass().getName().equals(CLASS)?INPUT:null;
    }
    private static Lane shape(Mob a,ManasSkillInstance i){
        if(adapter(i)!=INPUT)return null;
        try {
            Lane f=LANES.get(i.getSkillId().getPath());
            var s=(DemonArtMagic)i.getSkill();
            if(!s.art().id().equals(f.id)||s.art().cast()!=f.cast||s.art().cooldown()!=f.cd
                ||s.getMagiculeCost(a,i,0)!=f.cost||s.getCastingTime(i,a)!=f.cast)return null;
            boolean accepted=switch(f){
                case BREATH -> {var c=RedDemonConfig.get();yield c.breathRange==14&&c.breathPulseDamage==35
                    &&c.breathPulseInterval==10&&c.breathAngle==18&&c.breathBurnSeconds==6&&!c.breathIgnitesBlocks;}
                case BURN -> {var c=HendricksonConfig.get();yield c.hellblazeRange==10&&c.hellblazeDamage==70&&c.hellblazeBurnLevel==1;}
                case VOID -> {var c=BarujaConfig.get();yield c.beamRange==64&&c.beamDamage==400&&c.beamExplosion==2;}
                case GREY -> {var c=GreyDemonConfig.get();yield c.beamRange==48&&c.beamDamage==100&&c.beamExplosion==3;}
                // Never silently change a lethal provider configuration into the ordinary body.
                case SNOW -> {var c=GreyDemonConfig.get();yield !c.darkSnowLethal&&c.darkSnowRadius==14
                    &&c.darkSnowDuration==140&&c.darkSnowFlakes==160&&c.darkSnowDamage==300;}
                case NEBULA -> {var c=GreyDemonConfig.get();yield c.darkNebulaRadius==12&&c.darkNebulaDamage==220
                    &&c.darkNebulaParalysisSeconds==6&&c.darkNebulaBreaksBlocks;}
                case GOK -> {var c=com.github.hvnbael.trnightmare.config.ability.magic.HellfireArtsConfig.get();
                    yield c.gokuenchoRange==64D&&c.gokuenchoDamage==650D&&c.gokuenchoPathDamage==180D
                        &&c.gokuenchoRadius==6D&&c.gokuenchoSpeed==2.6D&&c.gokuenchoLife==120&&c.gokuenchoBlast==3D
                        &&c.gokuenchoTrailFire&&s.getAuraCost(a,i,0)==0D;
                }
            };
            return accepted?f:null;
        }catch(RuntimeException|LinkageError wrong){return null;}
    }
    private static boolean live(Mob a,LivingEntity target,ManasSkillInstance i,Lane f){
        if(a==null||target==null||i==null||a.getClass()!=GoblinEntity.class||target.getClass()!=Zombie.class
            ||f==null||!(a.level() instanceof ServerLevel l)||!l.getServer().isSameThread()
            ||target.isBaby()||a.isBaby()||target.isInvulnerable()||!target.isPickable()
            ||a.getTarget()!=target||((Mob)target).getTarget()!=a||((Mob)target).isNoAi()
            ||target.level()!=l||l.getEntity(a.getUUID())!=a||l.getEntity(target.getUUID())!=target
            ||!Combat.eligibleBaseDelayedAttack(a,target)||!Combat.ordinaryMovementMob(a)
            ||a.isSleeping()||a.isUsingItem()||a.isShiftKeyDown()||a.isPassenger()||a.isVehicle()
            ||target.isPassenger()||target.isVehicle()||NativeOrigins.changing(a)
            ||DragonForceModes.carrying(a)||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(target)
            ||!NativeOwnership.singleOwnerLane(a,target,null)||!DemonArts.hostile(a,target)
            ||l.getNearestPlayer(a,32)!=null||a.distanceToSqr(target)<16
            ||a.distanceToSqr(target)>Math.min(f.reach,24)*Math.min(f.reach,24)
            ||i.isTemporarySkill()||i.isSubInstance()||i.shouldRemove()||i.isToggled()||i.getMastery()<0||i.isMastered(a)
            ||!i.canInteractSkill(a)||shape(a,i)!=f)return false;
        if((f==Lane.GREY||f.greyField())&&(l.getNearestPlayer(target,64)!=null||l.getNearestPlayer(a,64)!=null||!a.hasLineOfSight(target)))return false;
        if(f==Lane.GOK&&(!gokRules(l)||!a.isAlive()||!target.isAlive()||a.isNoAi()||a.isInLiquid()||target.isInLiquid()
            ||target.fireImmune()||l.getNearestPlayer(a,72)!=null||l.getNearestPlayer(target,64)!=null||!a.hasLineOfSight(target)
            ||StockCastOwnership.blocksAci(a)||StockCastOwnership.blocksAci((Mob)target)||NativeOrigins.changing((Mob)target)
            ||SerpentLance.summoned(a)||SerpentLance.summoned((Mob)target)))return false;
        var b=SkillAPI.getSkillsFrom(a);
        return b!=null&&b.getSkill(i.getSkillId()).orElse(null)==i;
    }
    static boolean busy(Mob a){
        var p=BUSY.get(a);return p!=null&&!p.revoked&&a.level()==p.level&&p.level.getGameTime()-p.started<=p.lane.ticks+2;
    }
    private static boolean occupied(Mob a,Lease self){
        long now=a.level().getGameTime();
        for(var e:TASKS.values())if(e.actor.get()==a&&e.lease!=self&&now-e.started<=64)return true;
        // Foreign entries have a null lease, so an unowned query also checks those.
        if(self==null)for(var e:TASKS.values())if(e.actor.get()==a&&now-e.started<=64)return true;
        return false;
    }
    private static boolean budget(Mob a,ManasSkillInstance i,Lane f){
        var v=TensuraStorages.getExistenceFrom(a);double max=a.getAttributeValue(TensuraAttributes.MAX_MAGICULE);
        return v!=null&&Double.isFinite(max)&&max>0&&Double.isFinite(v.getMagicule())&&v.getMagicule()>=f.cost+.1*max
            &&i.canActivateSkill(a,0)&&!i.onCoolDown(0);
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        if(!enabled()||a.getClass()!=GoblinEntity.class||busy(a))return false;
        Lane f=shape(a,i);
        var prep=GOK_PREP.get(a);
        return live(a,a.getTarget(),i,f)&&!occupied(a,null)&&budget(a,i,f)
            &&(f!=Lane.GOK||(prep==null||!prep.revoked&&prep.skill==i&&prep.original.get()==a.getTarget())
                &&ScopedFlameBurn.vacant(a.getTarget())&&i.getMastery()+8D<i.getMaxMastery())
            &&(f!=Lane.GREY&&!f.greyField()||a.level().getGameTime()>=GREY_TIME.getOrDefault(a,0L));
    }
    public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    public int mode(){return 0;}
    public double priority(){return 89;}
    public double range(Mob a,ManasSkillInstance i){var f=LANES.get(i.getSkillId().getPath());return f==null?0:Math.min(f.reach,24);}
    public int castTicks(Mob a,ManasSkillInstance i){var f=shape(a,i);return f==null?-1:f.cast;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return a.getTarget()==t&&candidate(a,i);}

    private static boolean aimSpace(Mob a,Mob t,Lane f){
        var l=(ServerLevel)a.level();
        if(f.fullRay()) {
            // Same mouth height as the native beam. Keeping the admitted beam horizontal
            // allows a complete non-blasting path, rather than letting the far ray strike the ground.
            a.lookAt(Anchor.EYES,new Vec3(t.getX(),a.getEyeY(),t.getZ()));
            a.setXRot(0);
        }else a.lookAt(Anchor.EYES,t.getBoundingBox().getCenter());
        a.setYHeadRot(a.getYRot());
        Vec3 look=a.getLookAngle();
        Vec3 from=a.getEyePosition().add(look.scale(.6)).add(0,-.2,0);
        Vec3 end=from.add(look.scale(f.reach));
        if(!l.hasChunksAt(BlockPos.containing(Math.min(from.x,end.x)-8,Math.min(from.y,end.y),Math.min(from.z,end.z)-8),
                         BlockPos.containing(Math.max(from.x,end.x)+8,Math.max(from.y,end.y),Math.max(from.z,end.z)+8)))return false;
        if(f.fullRay()){
            if(l.players().stream().anyMatch(p->p.distanceToSqr(a)<72*72))return false;
            return l.clip(new ClipContext(from,end,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,a)).getType()==HitResult.Type.MISS;
        }
        if(f==Lane.GOK)return gokRules(l)&&gokLoaded(l,new AABB(from,end).inflate(3D))
            &&dev.tensura.aci.mixin.ScopedGokuenchoAimInvoker.aci$lockGok(l,a,64D)==t;
        return true;
    }
    static boolean aim(Mob a,LivingEntity t,ManasSkillInstance i){
        var f=shape(a,i);
        return t instanceof Mob m&&live(a,t,i,f)&&budget(a,i,f)&&!occupied(a,null)&&aimSpace(a,m,f);
    }
    static boolean release(Mob a,LivingEntity t,ManasSkillInstance i,int key,Runnable nativeRelease){
        var f=shape(a,i);
        if(START.get()!=null||PULSE.get()!=null||!(t instanceof Mob foe)||!live(a,t,i,f)||!budget(a,i,f)
            ||occupied(a,null)||!aimSpace(a,foe,f))return false;
        GokPrep prep=f==Lane.GOK?GOK_PREP.get(a):null;
        if(f==Lane.GOK){
            var storage=SkillAPI.getSkillsFrom(a);
            if(prep==null||prep.revoked||prep.original.get()!=foe||prep.skill!=i||prep.key!=key
                ||prep.held==null||prep.held.getDuration()!=f.cast||storage==null||!storage.getHeldSkills().contains(prep.held)
                ||a.level().getGameTime()-prep.born>f.cast+4||!ScopedFlameBurn.vacant(t))return false;
        }
        var start=new Begin(a,foe,i,f,key);START.set(start);
        try{
            nativeRelease.run();
            if(f!=Lane.GOK)return start.paid&&start.enqueued;
            if(!start.paid||!start.enqueued||start.gok==null||i.getCoolDown(0)!=f.cd
                ||start.gok.cast.revoked||!authorized(start,false)||start.gok.body.isRemoved())return false;
            BUSY.put(a,start.gok.cast);
            return start.accepted=true;
        }catch(Stop aborted){return false;}
        finally{
            START.remove();
            if(prep!=null)GOK_PREP.remove(a,prep);
            if(start.gok!=null&&!start.accepted)gokRetire(start.gok.body,start.gok.cast);
        }
    }
    private static boolean authorized(Begin f,boolean payable){
        var slots=TensuraStorages.getAbilityFrom(f.a);
        return live(f.a,f.t,f.i,f.lane)&&!occupied(f.a,null)&&slots!=null
            &&slots.isAbilityInActivePreset(f.key,f.i.getSkill(),0)&&(!payable||budget(f.a,f.i,f.lane))
            &&aimSpace(f.a,f.t,f.lane);
    }
    public static boolean scoped(LivingEntity actor){var f=START.get();return f!=null&&f.a==actor;}
    public static void dispatch(LivingEntity actor,ManasSkillInstance i,int key,int mode,Runnable nativeRelease){
        var f=START.get();
        if(f==null||f.a!=actor||f.i!=i||f.key!=key||mode!=0||f.dispatch||f.entered||!authorized(f,true))throw new Stop();
        f.dispatch=true;try{nativeRelease.run();}finally{f.dispatch=false;}
    }
    public static void enter(LivingEntity actor,ManasSkillInstance i,int mode,Runnable nativeRelease){
        var f=START.get();if(f==null||f.a!=actor){
            var prep=actor instanceof Mob m?GOK_PREP.get(m):null;
            if(prep==null||prep.skill!=i||mode!=0)nativeRelease.run();
            return;
        }
        if(!f.dispatch||f.entered||f.i!=i||mode!=0)return;
        f.entered=true;nativeRelease.run();
    }
    public static boolean debit(LivingEntity actor,ManasSkillInstance i,int mode,BooleanSupplier cost){
        var f=START.get();if(f==null||f.a!=actor)return cost.getAsBoolean();
        if(!f.dispatch||!f.entered||f.i!=i||mode!=0||f.paid||f.paying||!authorized(f,true))return true;
        f.paying=true;
        try{
            if(f.lane!=Lane.GOK){boolean denied=cost.getAsBoolean();f.paid=!denied;return denied;}
            var store=TensuraStorages.getExistenceFrom(f.a);
            if(store==null||!Double.isFinite(store.getMagicule())||!Double.isFinite(store.getAura())||!ScopedFlameBurn.vacant(f.t))return true;
            double before=store.getMagicule(),ap=store.getAura();
            boolean denied=cost.getAsBoolean();
            f.paid=!denied&&store==TensuraStorages.getExistenceFrom(f.a)&&Math.abs(before-store.getMagicule()-f.lane.cost)<1e-6
                &&ap==store.getAura();
            return !f.paid;
        }
        finally{f.paying=false;}
    }
    public static boolean perform(DemonArt art,LivingEntity actor,ManasSkillInstance i,BooleanSupplier stock){
        var f=START.get();if(f==null||f.a!=actor)return stock.getAsBoolean();
        if(!f.dispatch||!f.entered||!f.paid||f.performing||f.enqueued||f.i!=i
            ||!f.lane.id.equals(art.id())||!authorized(f,false))return false;
        f.performing=true;
        try{
            boolean nativeResult=stock.getAsBoolean();
            if(f.lane==Lane.GREY&&nativeResult&&f.greyRaySeen){
                f.enqueued=true;GREY_TIME.put(f.a,f.a.level().getGameTime()+40);
            }
            return nativeResult&&f.enqueued;
        }finally{f.performing=false;}
    }
    public static boolean enqueue(Object task,LivingEntity actor,BooleanSupplier nativeAdd){
        if(!(actor instanceof Mob a)||a.getClass()!=GoblinEntity.class||!enabled()
            ||!(a.level() instanceof ServerLevel l)||!l.getServer().isSameThread())return nativeAdd.getAsBoolean();
        var f=START.get();boolean owned=f!=null&&f.a==actor;
        if(owned&&(!f.performing||!f.paid||f.enqueued||!authorized(f,false)))return false;
        if(!nativeAdd.getAsBoolean())return false;
        Lease p=owned?new Lease(a,f.t,f.i,f.lane):null;
        TASKS.put(task,new Tag(new WeakReference<>(a),p,l.getGameTime()));
        if(owned){f.enqueued=true;BUSY.put(a,p);}
        return true;
    }
    private static void finish(Object task,Tag tag){
        TASKS.remove(task);Lease l=tag.lease();Mob a=tag.actor().get();
        if(l!=null){l.revoked=true;if(a!=null)BUSY.remove(a,l);}
    }
    private static boolean current(Lease p){
        var a=p.actor.get();var t=p.foe.get();var i=p.skill.get();
        return !p.revoked&&a!=null&&t!=null&&i!=null&&a.level()==p.level&&BUSY.get(a)==p
            &&p.level.getGameTime()-p.started<=p.lane.ticks+2&&live(a,t,i,p.lane)&&!occupied(a,p);
    }
    public static boolean step(Object task,int age,BooleanSupplier stock){
        var tag=TASKS.get(task);
        if(tag==null)return stock.getAsBoolean();
        var p=tag.lease();
        if(p==null){boolean keeps=stock.getAsBoolean();if(!keeps)finish(task,tag);return keeps;}
        boolean keeps=false;
        if(PULSE.get()!=null||age<0||age>=p.lane.ticks||age<=p.lastAge||!current(p)){
            finish(task,tag);return false;
        }
        var a=p.actor.get();var t=p.foe.get();if(a==null||t==null){finish(task,tag);return false;}
        float yaw=a.getYRot(),pitch=a.getXRot(),head=a.getYHeadRot();
        try{
            if(p.currentTick==p.level.getGameTime()||!aimSpace(a,t,p.lane))return false;
            p.currentTick=p.level.getGameTime();p.lastAge=age;
            PULSE.set(p);keeps=stock.getAsBoolean()&&current(p);return keeps;
        }catch(Stop aborted){return false;}
        finally{
            PULSE.remove();a.setYRot(yaw);a.setXRot(pitch);a.setYHeadRot(head);
            if(!keeps)finish(task,tag);
        }
    }
    private static Begin greyRay(){
        var f=START.get();return f!=null&&f.lane==Lane.GREY&&f.performing?f:null;
    }
    public static List<Entity> recipients(LivingEntity a,List<Entity> raw){
        var g=greyRay();
        if(g!=null&&g.a==a)return g.greyRaySeen&&authorized(g,false)&&raw.stream().anyMatch(x->x==g.t)?List.of(g.t):List.of();
        var p=PULSE.get();if(p==null||p.actor.get()!=a)return raw;
        if(!current(p))return List.of();
        var t=p.foe.get();return raw.stream().anyMatch(e->e==t)?List.of(t):List.of();
    }
    public static boolean effect(LivingEntity t){
        var g=greyRay();
        if(g!=null)return g.greyRaySeen&&t==g.t&&authorized(g,false);
        var p=PULSE.get();return p==null||t==p.foe.get()&&current(p);
    }
    public static void rayEndpoint(LivingEntity a,Vec3 from,Vec3 endpoint,double range){
        var g=greyRay();
        if(g!=null&&g.a==a){
            if(g.greyRaySeen||range!=g.lane.reach||from.distanceTo(endpoint)<range-.002||!authorized(g,false))throw new Stop();
            g.greyRaySeen=true;return;
        }
        var p=PULSE.get();
        if(p!=null&&p.actor.get()==a&&p.lane==Lane.VOID
            &&(range!=p.lane.reach||from.distanceTo(endpoint)<range-.002||!current(p)))throw new Stop();
    }
    public static boolean unscopedTerrain(){return PULSE.get()==null&&greyRay()==null;}
    private static boolean fieldChunks(ServerLevel l,Vec3 pos,Lane lane){
        int radius=lane==Lane.SNOW?17:15;
        var a=new AABB(pos,pos).inflate(radius,18,radius);
        return l.getWorldBorder().isWithinBounds(a)&&l.hasChunksAt(BlockPos.containing(a.minX,a.minY,a.minZ),BlockPos.containing(a.maxX,a.maxY,a.maxZ));
    }
    public static boolean greyInsert(Level w,Entity body,LivingEntity a,Vec3 origin,ManasSkillInstance i,boolean snow,BooleanSupplier stock){
        var f=START.get();if(f==null||f.a!=a)return stock.getAsBoolean();
        var lane=snow?Lane.SNOW:Lane.NEBULA;
        if(w!=a.level()||!(w instanceof ServerLevel l)||f.lane!=lane||!f.performing||!f.paid
            ||f.bodyAttempt||f.i!=i||f.enqueued||!authorized(f,false)||body.level()!=w
            ||!body.getClass().getName().equals(GREY_BODY)||!origin.equals(body.position())
            ||origin.distanceToSqr(a.position().add(0,a.getBbHeight()*(snow?.95:.6),0))>.000001
            ||!fieldChunks(l,origin,lane))return false;
        f.bodyAttempt=true;
        var lease=new Lease(f.a,f.t,i,lane);
        body.getPersistentData().putBoolean(GREY_TAG,true);
        GREY_FIELDS.put(body,lease);
        boolean ok=false;
        try{ok=stock.getAsBoolean()&&l.getEntity(body.getUUID())==body&&!body.isRemoved();}
        finally{if(!ok){GREY_FIELDS.remove(body);body.discard();lease.revoked=true;}}
        if(ok){BUSY.put(f.a,lease);f.enqueued=true;GREY_TIME.put(f.a,l.getGameTime()+lane.ticks+40);}
        return ok;
    }
    public static boolean greyMarked(Entity body){return body.level() instanceof ServerLevel&&body.getPersistentData().getBoolean(GREY_TAG);}
    public static boolean greyLive(Entity body){
        if(!greyMarked(body))return true;
        var p=GREY_FIELDS.get(body);
        if(p!=null&&p.level==body.level()&&!body.isRemoved()&&p.level.getEntity(body.getUUID())==body
            &&p.level.getGameTime()-p.started<=p.lane.ticks&&current(p)&&fieldChunks(p.level,body.position(),p.lane))return true;
        if(p!=null){var a=p.actor.get();if(a!=null)BUSY.remove(a,p);p.revoked=true;}
        return false;
    }
    public static boolean greyVictim(Entity body,LivingEntity victim){
        if(!greyMarked(body))return true;
        var p=GREY_FIELDS.get(body);
        return p!=null&&victim==p.foe.get()&&greyLive(body);
    }
    static boolean isGok(ManasSkillInstance i){
        var id=i==null?null:i.getSkillId();
        return id!=null&&"trnightmare:gokuencho".equals(id.toString())&&adapter(i)==INPUT;
    }
    static boolean gokPress(Mob a,LivingEntity target,ManasSkillInstance i,int key,BooleanSupplier original){
        var slots=TensuraStorages.getAbilityFrom(a);
        var book=SkillAPI.getSkillsFrom(a);
        if(!(target instanceof Mob t)||!isGok(i)||!candidate(a,i)||GOK_PREP.containsKey(a)
            ||slots==null||book==null||!book.getHeldSkills().isEmpty()||!slots.isAbilityInActivePreset(key,i.getSkill(),0)
            ||!aim(a,t,i))return false;
        var p=new GokPrep(a,t,i,key);GOK_PREP.put(a,p);
        boolean ok=false;
        try{
            if(!original.getAsBoolean()||p.revoked||!live(a,t,i,Lane.GOK))return false;
            for(var h:book.getHeldSkills())if(h.getKeyNumber()==key&&h.getMode()==0&&h.getSkill()==i.getSkill()){
                if(p.held!=null)return false;
                p.held=h;
            }
            return ok=p.held!=null;
        }finally{if(!ok)GOK_PREP.remove(a,p);}
    }
    static void finishGok(Mob a,ManasSkillInstance i){
        var p=GOK_PREP.get(a);if(p!=null&&p.skill==i)GOK_PREP.remove(a,p);
    }
    static void gokTick(net.neoforged.neoforge.event.tick.ServerTickEvent.Post e){
        GOK_PREP.entrySet().removeIf(it->it.getKey().level().getServer()==e.getServer()
            &&(it.getKey().isRemoved()||it.getKey().level().getGameTime()-it.getValue().born>30));
    }
    private static boolean gokRules(ServerLevel w){
        return !io.github.manasmods.tensura.world.TensuraGameRules.canSkillGrief(w)
            &&!w.getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_MOBGRIEFING);
    }
    private static boolean gokLoaded(ServerLevel w,AABB b){
        return Double.isFinite(b.minX)&&Double.isFinite(b.minY)&&Double.isFinite(b.minZ)
            &&Double.isFinite(b.maxX)&&Double.isFinite(b.maxY)&&Double.isFinite(b.maxZ)
            &&w.getWorldBorder().isWithinBounds(b)&&w.hasChunksAt(BlockPos.containing(b.minX,b.minY,b.minZ),BlockPos.containing(b.maxX,b.maxY,b.maxZ));
    }
    public static boolean gokMarked(Entity b){
        return b!=null&&b.level() instanceof ServerLevel&&GOK_BODY.equals(b.getClass().getName())&&b.getPersistentData().getBoolean(GOK_TAG);
    }
    public static boolean gokInsert(Level world,Entity body,LivingEntity actor,LivingEntity originalFoe,ManasSkillInstance i,BooleanSupplier nativeAdd){
        var f=START.get();if(f==null||f.a!=actor)return nativeAdd.getAsBoolean();
        if(f.lane!=Lane.GOK||!f.performing||!f.paid||f.i!=i||f.bodyAttempt||f.enqueued||f.gok!=null
            ||!(world instanceof ServerLevel w)||body.level()!=w||world!=actor.level()||originalFoe!=f.t
            ||!(body instanceof net.minecraft.world.entity.projectile.Projectile p)||!(body instanceof GokBody hook)||p.getOwner()!=actor
            ||!GOK_BODY.equals(body.getClass().getName())||hook.aci$gokSkill()!=i||hook.aci$gokTarget()!=f.t.getId()
            ||hook.aci$gokLanded()||!authorized(f,false)||!ScopedFlameBurn.vacant(f.t)
            ||!gokLoaded(w,body.getBoundingBox().inflate(7D))||body.position().distanceToSqr(actor.position())>9D)throw new Stop();
        f.bodyAttempt=true;
        var lease=new Lease(f.a,f.t,i,Lane.GOK);
        body.getPersistentData().putBoolean(GOK_TAG,true);GOK_FIELDS.put(body,lease);f.gok=new GokEntry(lease,body);
        if(!nativeAdd.getAsBoolean()||lease.revoked||body.isRemoved()||w.getEntity(body.getUUID())!=body||!authorized(f,false))throw new Stop();
        return f.enqueued=true;
    }
    private static void gokRetire(Entity body,Lease l){
        if(l!=null){
            l.revoked=true;
            var a=l.actor.get();if(a!=null)BUSY.remove(a,l);
        }
        ScopedFlameBurn.revokeByBody(body);
        if(!body.isRemoved())body.discard();
    }
    public static boolean gokBody(Entity b){
        if(!gokMarked(b))return true;
        var l=GOK_FIELDS.get(b);
        if(l==null||b.level()!=l.level||b.isRemoved()||l.level.getEntity(b.getUUID())!=b
            ||!current(l)||!(b instanceof GokBody hook)||hook.aci$gokSkill()!=l.skill.get()
            ||!(b instanceof net.minecraft.world.entity.projectile.Projectile p)||p.getOwner()!=l.actor.get()
            ||l.foe.get()==null||hook.aci$gokTarget()!=l.foe.get().getId()||b.isInLiquid())return false;
        var center=b.getBoundingBox().getCenter();var velocity=b.getDeltaMovement();
        return Double.isFinite(velocity.lengthSqr())&&velocity.lengthSqr()<=9D
            &&gokLoaded(l.level,new AABB(center,center.add(velocity)).inflate(8D));
    }
    public static boolean gokStep(Entity b){
        if(gokBody(b))return true;
        gokRetire(b,GOK_FIELDS.get(b));return false;
    }
    public static Entity gokReadTarget(Entity b,Entity nativePick){
        if(!gokMarked(b))return nativePick;
        var l=GOK_FIELDS.get(b);
        return l!=null&&nativePick==l.foe.get()&&gokBody(b)?nativePick:null;
    }
    public static boolean gokAllow(Entity body,LivingEntity t){
        if(!gokMarked(body))return true;
        var l=GOK_FIELDS.get(body);
        if(l==null||t!=l.foe.get()||!gokBody(body)||!ScopedFlameBurn.permitsCounter(body,t))return false;
        var from=body.getBoundingBox().getCenter();var to=t.getEyePosition();
        return gokLoaded(l.level,new AABB(from,to).inflate(1D))
            &&l.level.clip(new ClipContext(from,to,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,body)).getType()==HitResult.Type.MISS;
    }
    public static boolean gokHurt(Entity body,LivingEntity t,DamageSource src,float amount){
        if(!gokMarked(body))return true;
        var l=GOK_FIELDS.get(body);
        // Pinned DemonArt source unusually supplies (projectile,owner) to the core helper;
        // its ordinary native causing entity is the exact body, and its direct entity is the owner.
        return l!=null&&gokAllow(body,t)&&src!=null&&src.getEntity()==body&&src.getDirectEntity()==l.actor.get()
            &&src.is(io.github.manasmods.tensura.damage.TensuraDamageTypes.FIRE_ELEMENTAL)&&Float.isFinite(amount)&&amount>0F&&amount<=650F;
    }
    public static void gokIgnite(Entity body,LivingEntity t,float seconds,Runnable original){
        if(!gokMarked(body)){original.run();return;}
        var l=GOK_FIELDS.get(body);
        if(l==null||!gokAllow(body,t)||seconds!=6F&&seconds!=10F)return;
        ScopedFlameBurn.nativeIgnition(body,t,(int)(seconds*20F),()->{
            var a=l.actor.get();var i=l.skill.get();
            return !l.revoked&&a!=null&&t==l.foe.get()&&i!=null&&l.level.getGameTime()-l.started<=l.lane.ticks+202
                &&live(a,t,i,l.lane)&&!occupied(a,l);
        },original);
    }
    static void target(LivingChangeTargetEvent e){
        if(!e.isCanceled()){
            for(var it:List.copyOf(GOK_PREP.entrySet())){
                var p=it.getValue();
                if(e.getEntity()==it.getKey()&&e.getNewAboutToBeSetTarget()!=p.original.get()
                    ||e.getEntity()==p.original.get()&&e.getNewAboutToBeSetTarget()!=it.getKey())p.revoked=true;
            }
            for(var it:List.copyOf(GOK_FIELDS.entrySet())){
                var p=it.getValue();
                if(e.getEntity()==p.actor.get()&&e.getNewAboutToBeSetTarget()!=p.foe.get()
                    ||e.getEntity()==p.foe.get()&&e.getNewAboutToBeSetTarget()!=p.actor.get()){
                    p.revoked=true; if(it.getKey()!=null)ScopedFlameBurn.revokeByBody(it.getKey());
                }
            }
        }
        if(e.getEntity() instanceof Mob a){var p=BUSY.get(a);
            if(p!=null&&e.getNewAboutToBeSetTarget()!=p.foe.get())p.revoked=true;}
        if(!e.isCanceled())for(var p:GREY_FIELDS.values())
            if(e.getEntity()==p.foe.get()&&e.getNewAboutToBeSetTarget()!=p.actor.get())p.revoked=true;
    }
    static void leave(EntityLeaveLevelEvent e){
        var ent=e.getEntity();var g=GOK_FIELDS.get(ent);
        if(g!=null){
            var a=g.actor.get();if(a!=null)BUSY.remove(a,g);
            if(!(ent instanceof GokBody b)||!b.aci$gokLanded()){g.revoked=true;ScopedFlameBurn.revokeByBody(ent);}
        }
        for(var it:List.copyOf(GOK_FIELDS.entrySet())){
            var p=it.getValue();
            if(ent==p.actor.get()||ent==p.foe.get()){p.revoked=true;if(it.getKey()!=null)ScopedFlameBurn.revokeByBody(it.getKey());}
        }
        for(var it:List.copyOf(GOK_PREP.entrySet()))if(ent==it.getKey()||ent==it.getValue().original.get())it.getValue().revoked=true;
        var gone=GREY_FIELDS.remove(e.getEntity());
        if(gone!=null){var a=gone.actor.get();gone.revoked=true;if(a!=null)BUSY.remove(a,gone);}
        if(e.getEntity() instanceof Mob a){
            for(var p:GREY_FIELDS.values())if(p.foe.get()==a)p.revoked=true;
            var p=BUSY.remove(a);if(p!=null)p.revoked=true;
            for(var t:TASKS.values())if(t.lease!=null&&t.lease.foe.get()==a)t.lease.revoked=true;
        }
    }
}
