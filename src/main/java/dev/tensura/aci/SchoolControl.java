package dev.tensura.aci;

import com.github.hvnbael.trnightmare.ability.magic.DragonSlayerKit;
import com.github.hvnbael.trnightmare.ability.magic.fire.firedragon.FireDragonMagic;
import com.github.hvnbael.trnightmare.ability.magic.slayer.*;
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
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;

/** UNVERIFIED draft: a single native invocation/ownership guard for three school spell carriers. */
public enum SchoolControl implements AciApi.Adapter {
    INPUT;
    public enum Engine {
        CHAIN, MARK, SPINE, DANCE, BOREAS, FEATHER, THUNDER, SCYTHE, PILLAR, INVERT, WRATH, CALAMITY;
        boolean wind(){return this==DANCE||this==BOREAS||this==FEATHER;}
        boolean quiet(){return this==THUNDER||this==SCYTHE||this==PILLAR||this==WRATH||this==CALAMITY;}
        boolean ground(){return this==FEATHER||this==PILLAR||this==INVERT||this==CALAMITY;}
        boolean instant(){return this==CHAIN||this==DANCE||this==THUNDER;}
    }
    private static final String BASE="com.github.hvnbael.trnightmare.ability.magic.slayer.";
    private static final Map<String,Engine> IDS=Map.ofEntries(
        Map.entry("holy_devil_chains",Engine.CHAIN),Map.entry("light_god_judgement",Engine.MARK),
        Map.entry("crystal_devil_spine",Engine.SPINE),Map.entry("sky_god_dance",Engine.DANCE),
        Map.entry("sky_god_boreas",Engine.BOREAS),Map.entry("heavenly_feather_spiral",Engine.FEATHER),
        Map.entry("black_thunder_chain",Engine.THUNDER),Map.entry("fire_god_scythe",Engine.SCYTHE),
        Map.entry("flames_of_exploding_brilliance",Engine.PILLAR),Map.entry("gravity_god_invert",Engine.INVERT),
        Map.entry("lightning_god_wrath",Engine.WRATH),Map.entry("black_lightning_calamity",Engine.CALAMITY));
    private static final class Profile {
        static final boolean MATCH=OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11);
    }
    private record Tune(Engine engine,double mana,int cast,int cooldown,double reach,int ticks,double radius,float damage,
                        double motion,int effectTicks,int effectLevel){}
    private record Segment(Vec3 start,Vec3 end){}
    private static final class Frame {
        final Mob a,t;final ServerLevel l;final ManasSkillInstance i;final Tune tune;final int slot;
        final Segment line;boolean dispatch,entered,paying,paid,selected,hit,queued,invalid;
        SlayerArts.Striker striker;
        Frame(Mob a,Mob t,ManasSkillInstance i,Tune tune,int slot,Segment line){
            this.a=a;this.t=t;this.i=i;this.tune=tune;this.slot=slot;this.line=line;l=(ServerLevel)a.level();
        }
    }
    private static final class Lease {
        final Frame frame;final long born;
        boolean impacted;long lastHit=Long.MIN_VALUE;
        Lease(Frame f){frame=f;born=f.l.getGameTime();}
    }
    private record Pending(Engine engine,Mob actor,ServerLevel level,SlayerArts.Striker striker,long expires,Lease lease){}
    private static final ThreadLocal<Frame> ACTIVE=new ThreadLocal<>();
    private static final Map<Object,Pending> TASK=new IdentityHashMap<>();
    private static final Map<SlayerArts.Striker,Lease> LEASES=new IdentityHashMap<>();
    private static final Map<Mob,Long> RETRY=new WeakHashMap<>();
    private static final class Declined extends RuntimeException{Declined(){super(null,null,false,false);}}
    private static boolean enabled(Engine engine){
        return engine!=null&&(engine==Engine.INVERT?Settings.scopedGravityKinematics:engine.quiet()?Settings.scopedQuietWardStrikes:engine.wind()?Settings.scopedGodWind:Settings.scopedSchoolControl)
            &&Settings.enabled&&Settings.verifiedDefaults&&Settings.nightmaresMagic&&!Settings.legacyNativeAdapters
            &&Profile.MATCH&&StockCastOwnership.pinnedPair();
    }
    static SchoolControl adapter(ManasSkillInstance i){
        var k=i.getSkillId();
        return k!=null&&k.getNamespace().equals("trnightmare")&&enabled(IDS.get(k.getPath()))&&i.getModes()==1&&i.getSkill().getClass().getName().equals(BASE+"ArcaneSlayerSpellMagic")?INPUT:null;
    }
    private static boolean bounded(double n,double low,double high){return Double.isFinite(n)&&n>=low&&n<=high;}
    private static Tune tune(Mob a,ManasSkillInstance i){
        if(adapter(i)==null)return null;
        try{
            var m=(ArcaneSlayerSpellMagic)i.getSkill();var cfg=SlayerArts.cfg();var key=m.spell();
            if(!i.getSkillId().equals(key.location())||!SchoolSlayerArts.canStart(a,key))return null;
            var t=switch(key){
                case HOLY_DEVIL_CHAINS->{var c=cfg.HolyChains;yield new Tune(Engine.CHAIN,c.magiculeCost,SchoolSlayerArts.castTicks(key),c.cooldown,
                    c.range,0,0,c.damage,c.pull,c.bindTicks,c.slowLevel);}
                case LIGHT_GOD_JUDGEMENT->{var c=cfg.LightJudgement;yield new Tune(Engine.MARK,c.magiculeCost,c.castTicks,c.cooldown,
                    c.range,c.delayTicks,c.radius,c.damage,0,0,0);}
                case CRYSTAL_DEVIL_SPINE->{var c=cfg.CrystalSpine;yield new Tune(Engine.SPINE,c.magiculeCost,SchoolSlayerArts.castTicks(key),c.cooldown,
                    c.length,c.travelTicks,c.radius,c.damage,c.launch,0,0);}
                case BLACK_THUNDER_CHAIN->{var c=cfg.ThunderChain;yield c.magiculeCost==1500&&c.cooldown==4&&c.range==20
                    &&c.jumpRange==8&&c.maxTargets==4&&c.damage==90&&SlayerQuietWards.clear(key.element())?
                    new Tune(Engine.THUNDER,1500,0,4,20,0,0,90,0,0,0):null;}
                case LIGHTNING_GOD_WRATH->{var c=cfg.LightningWrath;yield c.magiculeCost==15000&&c.castTicks==10&&c.cooldown==12
                    &&c.range==32&&c.radius==1.5&&c.delayTicks==20&&c.damage==280&&SlayerQuietWards.clear(key.element())?
                    new Tune(Engine.WRATH,15000,10,12,32,20,1.5,280,0,0,0):null;}
                case BLACK_LIGHTNING_CALAMITY->{var c=cfg.LightningCalamity;yield c.magiculeCost==80000&&c.castTicks==30&&c.cooldown==60
                    &&c.range==32&&c.radius==8&&c.durationTicks==60&&c.strikeTicks==3&&c.strikeRadius==2.5
                    &&c.strikeDamage==90&&c.damageCap==750&&SlayerQuietWards.clear(key.element())?
                    new Tune(Engine.CALAMITY,80000,30,60,32,60,8,90,0,0,0):null;}
                case GRAVITY_GOD_INVERT->{var c=cfg.GravityGodInvert;yield c.magiculeCost==22000&&c.castTicks==20&&c.cooldown==18
                    &&c.range==28&&c.radius==7&&c.liftTicks==40&&c.liftSpeed==.35&&c.damage==320&&c.effectSeconds==4?
                    new Tune(Engine.INVERT,22000,20,18,28,40,7,320,.35,80,0):null;}
                case FIRE_GOD_SCYTHE->{var c=cfg.FireScythe;yield c.magiculeCost==1200&&c.cooldown==4&&c.reach==6
                    &&c.arcDegrees==220&&c.sweepTicks==6&&c.damage==110&&c.burnSeconds==3&&c.knockback==.6
                    &&SlayerQuietWards.clear(key.element())?new Tune(Engine.SCYTHE,1200,0,4,6,6,6,110,.6,60,0):null;}
                case FLAMES_OF_EXPLODING_BRILLIANCE->{var c=cfg.ExplodingBrilliance;yield c.magiculeCost==78000&&c.cooldown==60
                    &&c.castTicks==30&&c.range==32&&c.radius==4&&c.height==18&&c.delayTicks==20&&c.durationTicks==30&&c.damage==750
                    &&c.pulses==3&&c.burnSeconds==8&&SlayerQuietWards.clear(key.element())?
                    new Tune(Engine.PILLAR,78000,30,60,32,50,4,750,0,160,3):null;}
                case SKY_GOD_DANCE->{var c=cfg.SkyDance;yield c.magiculeCost==1200&&c.cooldown==5&&c.radius==6
                    &&c.damage==100&&c.knockback==1.4?new Tune(Engine.DANCE,1200,0,5,6,0,6,100,1.4,0,0):null;}
                case SKY_GOD_BOREAS->{var c=cfg.SkyBoreas;yield c.magiculeCost==16000&&c.castTicks==15&&c.cooldown==12
                    &&c.length==24&&c.radius==1.8&&c.travelTicks==10&&c.damage==230&&c.knockback==1?
                    new Tune(Engine.BOREAS,16000,15,12,24,10,1.8,230,1,0,0):null;}
                case HEAVENLY_FEATHER_SPIRAL->{var c=cfg.FeatherSpiral;yield c.magiculeCost==76000&&c.castTicks==30&&c.cooldown==60
                    &&c.range==32&&c.radius==10&&c.durationTicks==60&&c.pulses==6&&c.damage==750&&c.pull==.35?
                    new Tune(Engine.FEATHER,76000,30,60,32,60,10,750,.35,0,6):null;}
                default->null;
            };
            if(t==null||t.engine!=IDS.get(i.getSkillId().getPath())||m.getMagiculeCost(a,i,0)!=t.mana
                ||m.getCastingTime(i,a)!=t.cast||!t.engine.wind()&&!t.engine.quiet()&&SchoolSlayerArts.cooldown(key)!=t.cooldown
                ||!bounded(t.mana,1,200000)||!bounded(t.cast,t.engine==Engine.CHAIN||t.engine==Engine.SPINE||t.engine==Engine.DANCE||t.engine==Engine.THUNDER||t.engine==Engine.SCYTHE?0:1,80)||!bounded(t.cooldown,1,180)
                ||!bounded(t.reach,6,48)||!bounded(t.damage,1,1000))return null;
            return switch(t.engine){
                case CHAIN -> bounded(t.motion,0,2)&&bounded(t.effectTicks,1,200)&&bounded(t.effectLevel,0,8)?t:null;
                case MARK -> bounded(t.radius,0,8)&&bounded(t.ticks,1,100)?t:null;
                case SPINE -> bounded(t.radius,.1,3)&&bounded(t.ticks,1,80)&&bounded(t.motion,0,3)?t:null;
                case DANCE, BOREAS, FEATHER, THUNDER, SCYTHE, PILLAR, INVERT, WRATH, CALAMITY -> t;
            };
        }catch(RuntimeException|LinkageError unavailable){return null;}
    }
    private static double combatRange(Tune t){return Math.min(t.reach-(t.engine==Engine.SPINE||t.engine==Engine.BOREAS?.5:0),28);}
    private static boolean live(Frame x){return live(x.a,x.t,x.i,x.tune);}
    private static boolean live(Mob a,LivingEntity t,ManasSkillInstance i,Tune f){
        if(f==null||a.getClass()!=GoblinEntity.class||!(a.level() instanceof ServerLevel l)||!l.getServer().isSameThread()
            ||t==null||t.getClass()!=Zombie.class||t.level()!=l||l.getEntity(a.getUUID())!=a||l.getEntity(t.getUUID())!=t
            ||a.getTarget()!=t||((Mob)t).getTarget()!=a||((Mob)t).isNoAi()||t.isInvulnerable()||!t.isPickable()
            ||!Combat.eligibleBaseDelayedAttack(a,t)||!Combat.ordinaryMovementMob(a)||a.isBaby()||t.isBaby()
            ||!DragonDashes.floorPose(a)||t.isPassenger()||t.isVehicle()||t.isInWaterOrBubble()||t.isInLava()
            ||!a.hasLineOfSight(t)||a.distanceToSqr(t)<25||(f.engine==Engine.INVERT?horizontalSqr(a.position(),t.position()):a.distanceToSqr(t))>combatRange(f)*combatRange(f)
            ||Math.abs(a.getY()-t.getY())>(f.engine==Engine.INVERT?11.5:1)||a.isShiftKeyDown()||a.isUsingItem()||a.isSleeping()
            ||l.getNearestPlayer(a,40)!=null||(f.engine.wind()||f.engine.quiet()||f.engine==Engine.INVERT)&&StockCastOwnership.blocksAci(a)||NativeOrigins.changing(a)||DragonForceModes.carrying(a)||DemonChannels.busy(a)||SlayerHolds.busy(a)
            ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)||!NativeOwnership.singleOwnerLane(a,t,null)
            ||i.isTemporarySkill()||i.shouldRemove()||i.isToggled()||i.getMastery()<0||i.isMastered(a)||!i.canInteractSkill(a)
            ||!f.equals(tune(a,i)))return false;
        var b=SkillAPI.getSkillsFrom(a);return b!=null&&b.getSkill(i.getSkillId()).orElse(null)==i;
    }
    private static boolean otherRoutes(Mob a){return SlayerZones.busy(a)||SchoolZones.busy(a)||SchoolShots.busy(a)||SchoolBursts.busy(a);}
    static boolean busy(Mob a){
        return (Settings.scopedSchoolControl||Settings.scopedGodWind||Settings.scopedQuietWardStrikes||Settings.scopedGravityKinematics)&&TASK.values().stream().anyMatch(p->p.actor==a&&p.level==a.level()
            &&p.level.getGameTime()<=p.expires);
    }
    private static boolean budget(Mob a,ManasSkillInstance i,Tune f){
        var v=TensuraStorages.getExistenceFrom(a);double max=a.getAttributeValue(TensuraAttributes.MAX_MAGICULE);
        return v!=null&&Double.isFinite(max)&&max>0&&Double.isFinite(v.getMagicule())
            &&v.getMagicule()>=f.mana+.1*max&&!i.onCoolDown(0)&&i.canActivateSkill(a,0);
    }
    private static boolean loaded(ServerLevel l,Vec3 a,Vec3 b,double margin){
        if(!Double.isFinite(a.x+a.y+a.z+b.x+b.y+b.z))return false;
        var box=new AABB(a,b).inflate(margin+1);
        return l.getWorldBorder().isWithinBounds(box)&&l.hasChunksAt(BlockPos.containing(box.minX,box.minY,box.minZ),
            BlockPos.containing(box.maxX,box.maxY,box.maxZ));
    }
    private static boolean clear(ServerLevel l,Mob a,Segment s){
        return l.clip(new ClipContext(s.start,s.end,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,a)).getType()==HitResult.Type.MISS;
    }
    private static Segment geometry(Mob a,Mob t,Tune f){
        if(f.engine.ground())return new Segment(t.position(),t.position());
        if(f.engine==Engine.SCYTHE){
            var p=a.position();return new Segment(p,p.add(FireDragonMagic.flatForward(a).scale(f.reach)));
        }
        if(f.engine==Engine.SPINE){
            var dir=FireDragonMagic.flatForward(a);
            var start=a.position().add(dir.scale(.8)).add(0,.3,0);
            return new Segment(start,start.add(dir.scale(f.reach)));
        }
        if(f.engine==Engine.BOREAS){
            var dir=a.getLookAngle().normalize();
            var start=a.getEyePosition().add(dir.scale(.8)).add(0,-.2,0);
            return new Segment(start,start.add(dir.scale(f.reach)));
        }
        return null;
    }
    private static Vec3 danceCenter(Mob a){return a.position().add(0,a.getBbHeight()*.5,0);}
    private static double horizontalSqr(Vec3 a,Vec3 b){double x=a.x-b.x,z=a.z-b.z;return x*x+z*z;}
    private static boolean clearLift(ServerLevel l,Mob t,double dy){
        var box=t.getBoundingBox().expandTowards(0,dy,0);
        return l.getWorldBorder().isWithinBounds(box)&&l.noCollision(t,box);
    }
    private static boolean choose(Mob a,Mob t,Tune f,Segment s){
        var l=(ServerLevel)a.level();
        if(!loaded(l,a.getEyePosition(),a.getEyePosition().add(a.getLookAngle().normalize().scale(f.reach+1)),0)
            ||DragonSlayerKit.lookTarget(a,f.reach)!=t)return false;
        return switch(f.engine){
            case CHAIN -> DragonSlayerKit.carriable(t);
            case THUNDER -> true;
            case MARK, WRATH -> loaded(l,t.position(),t.position(),f.radius);
            case SPINE, BOREAS -> s!=null&&loaded(l,s.start,s.end,f.radius)&&clear(l,a,s)
                &&DragonSlayerKit.along(l,a,s.start,s.end,f.radius).stream().anyMatch(e->e==t);
            case DANCE -> loaded(l,danceCenter(a),danceCenter(a),f.radius)&&DragonSlayerKit.inside(t,danceCenter(a),f.radius);
            case SCYTHE -> s!=null&&loaded(l,s.start,s.end,f.radius)&&a.distanceToSqr(t)<=f.reach*f.reach;
            case INVERT -> s!=null&&loaded(l,s.start,s.end,f.radius)&&Math.abs(a.getY()-t.getY())<=1
                &&DragonSlayerKit.carriable(t)&&DragonDashes.floorPose(t)&&clearLift(l,t,10)
                &&DragonDashes.same(t.position(),s.start)&&DragonDashes.same(SlayerArts.aimPoint(l,a,f.reach),s.start);
            case FEATHER, PILLAR, CALAMITY -> s!=null&&loaded(l,s.start,s.end,f.radius)
                &&DragonDashes.same(t.position(),s.start)&&DragonDashes.same(SlayerArts.aimPoint(l,a,f.reach),s.start);
        };
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        if(!Settings.scopedSchoolControl&&!Settings.scopedGodWind&&!Settings.scopedQuietWardStrikes&&!Settings.scopedGravityKinematics||busy(a)||otherRoutes(a)||a.level().getGameTime()<RETRY.getOrDefault(a,0L))return false;
        var f=tune(a,i);var t=a.getTarget();return live(a,t,i,f)&&DragonDashes.floorPose(t)&&budget(a,i,f);
    }
    static boolean aim(Mob a,LivingEntity t,ManasSkillInstance i){
        if(!candidate(a,i)||a.getTarget()!=t||!(t instanceof Mob foe))return false;
        a.lookAt(Anchor.EYES,t.getBoundingBox().getCenter());a.setYHeadRot(a.getYRot());
        var f=tune(a,i);return f!=null&&choose(a,foe,f,geometry(a,foe,f));
    }
    public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    public int mode(){return 0;}
    public double priority(){return 86;}
    public double range(Mob a,ManasSkillInstance i){var f=tune(a,i);return f==null?0:combatRange(f);}
    public int castTicks(Mob a,ManasSkillInstance i){return ((ArcaneSlayerSpellMagic)i.getSkill()).getCastingTime(i,a);}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return a.getTarget()==t&&candidate(a,i);}
    static boolean release(Mob a,LivingEntity t,ManasSkillInstance i,int key,Runnable stock){
        if(ACTIVE.get()!=null||!aim(a,t,i)||!(t instanceof Mob foe))return false;
        var f=tune(a,i);if(f==null)return false;
        var x=new Frame(a,foe,i,f,key,geometry(a,foe,f));ACTIVE.set(x);
        boolean committed=false;
        try{
            stock.run();committed=x.paid&&!x.invalid&&(f.engine.instant()?x.hit:x.queued)&&i.onCoolDown(0);return committed;
        }catch(Declined decline){return false;}
        finally{
            if(!committed){x.invalid=true;if(x.paid)RETRY.put(a,x.l.getGameTime()+20L*f.cooldown);}
            ACTIVE.remove();
        }
    }
    private static boolean armed(Frame x){
        var b=TensuraStorages.getAbilityFrom(x.a);
        if(x.invalid||busy(x.a)||otherRoutes(x.a)||!live(x)||b==null||!b.isAbilityInActivePreset(x.slot,x.i.getSkill(),0))return false;
        if(x.line!=null){var s=geometry(x.a,x.t,x.tune);if(s==null||!DragonDashes.same(s.start,x.line.start)||!DragonDashes.same(s.end,x.line.end))return false;}
        return choose(x.a,x.t,x.tune,x.line);
    }
    public static boolean scoped(LivingEntity a){var x=ACTIVE.get();return x!=null&&x.a==a;}
    public static void dispatch(LivingEntity a,ManasSkillInstance i,int key,int mode,Runnable stock){
        var x=ACTIVE.get();
        if(x==null||x.a!=a||x.i!=i||x.slot!=key||mode!=0||x.dispatch||x.entered||!armed(x)||!budget(x.a,x.i,x.tune))throw new Declined();
        x.dispatch=true;try{stock.run();}finally{x.dispatch=false;}
    }
    public static void enter(LivingEntity a,ManasSkillInstance i,int mode,Runnable stock){
        var x=ACTIVE.get();if(x==null||x.a!=a){stock.run();return;}
        if(!x.dispatch||x.entered||x.i!=i||mode!=0)return;
        x.entered=true;stock.run();
    }
    public static boolean debit(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier stock){
        var x=ACTIVE.get();if(x==null||x.a!=a)return stock.getAsBoolean();
        if(!x.entered||!x.dispatch||x.i!=i||mode!=0||x.paying||x.paid||!armed(x)||!budget(x.a,x.i,x.tune))return true;
        x.paying=true;try{boolean failed=stock.getAsBoolean();x.paid=!failed;return failed;}finally{x.paying=false;}
    }
    public static boolean cast(SlayerArts.Striker k,BooleanSupplier stock){
        var x=ACTIVE.get();if(x==null||x.a!=k.caster())return stock.getAsBoolean();
        if(!x.paid||!x.entered||!x.dispatch||x.striker!=null||x.i!=k.instance()||x.i.getSkill()!=k.magic()
            ||k.mode()!=0||!x.i.getSkillId().equals(k.spell().location())||!bounded(k.scale(),.25,4)||!armed(x))return false;
        x.striker=k;try{return stock.getAsBoolean()&&(x.tune.engine.instant()?x.hit:x.queued);}finally{x.striker=null;}
    }
    public static LivingEntity pick(LivingEntity a,LivingEntity stock,Engine engine){
        var x=ACTIVE.get();if(x==null||x.a!=a)return stock;
        if(x.striker==null||x.tune.engine!=engine||!x.paid||x.selected||stock!=x.t||!armed(x))return null;
        x.selected=true;return stock;
    }
    public static boolean enqueue(SlayerArts.Striker k,Object task,Engine engine,LivingEntity chosen,Vec3 start,Vec3 end,int ticks,BooleanSupplier stock){
        if(!enabled(engine)||!(k.caster() instanceof Mob a)||a.getClass()!=GoblinEntity.class
            ||!(a.level() instanceof ServerLevel l)||!l.getServer().isSameThread())return stock.getAsBoolean();
        var x=ACTIVE.get();boolean ours=x!=null&&x.a==a;Lease lease=null;
        if(ours){
            if(!x.paid||x.striker!=k||x.queued||!armed(x)||x.tune.engine!=engine||ticks!=x.tune.ticks
                ||!task.getClass().getName().equals(BASE+taskType(engine)))throw new Declined();
            if(engine==Engine.MARK||engine==Engine.WRATH?(!x.selected||chosen!=x.t):
                (x.line==null||!DragonDashes.same(start,x.line.start)||!DragonDashes.same(end,x.line.end)))throw new Declined();
            lease=new Lease(x);
        }
        boolean ok=stock.getAsBoolean();
        if(ok){TASK.put(task,new Pending(engine,a,l,k,l.getGameTime()+Math.min(100,Math.max(1,ticks))+2,lease));if(ours){LEASES.put(k,lease);x.queued=true;}}
        else if(ours)throw new Declined();
        return ok;
    }
    private static String taskType(Engine kind){
        return switch(kind){
            case MARK -> "SchoolSlayerArts$Mark";
            case SPINE -> "SchoolSlayerArts$Spine";
            case BOREAS -> "GodSlayerArts$Spiral";
            case FEATHER -> "GodSlayerArts$Tornado";
            case SCYTHE -> "GodSlayerArts$Sweep";
            case PILLAR -> "GodSlayerArts$Pillar";
            case INVERT -> "SlayerForms$Invert";
            case WRATH -> "GodSlayerArts$Mark";
            case CALAMITY -> "GodSlayerArts$Storm";
            default -> "";
        };
    }
    private static boolean valid(Lease p){
        var x=p.frame;long age=x.l.getGameTime()-p.born;
        return !x.invalid&&x.queued&&age>=0&&age<=x.tune.ticks+1&&live(x)
            &&(x.line==null?loaded(x.l,x.t.position(),x.t.position(),x.tune.radius):
                loaded(x.l,x.line.start,x.line.end,x.tune.radius)
                    &&(x.tune.engine==Engine.INVERT?horizontalSqr(x.t.position(),x.line.start)<=x.tune.radius*x.tune.radius
                        &&x.t.getY()>=x.line.start.y-.5&&x.t.getY()<=x.line.start.y+10.5
                      :x.tune.engine.ground()?DragonSlayerKit.inside(x.t,x.line.start,x.tune.radius)
                        :x.tune.engine==Engine.SCYTHE?DragonDashes.same(x.a.position(),x.line.start):clear(x.l,x.a,x.line)));
    }
    public static void sweep(List<?> stock,MinecraftServer server,Engine engine){
        if(TASK.isEmpty()||!server.isSameThread())return;
        var it=TASK.entrySet().iterator();
        while(it.hasNext()){
            var e=it.next();var p=e.getValue();if(p.engine!=engine||p.level.getServer()!=server)continue;
            boolean present=stock.stream().anyMatch(t->t==e.getKey());
            if(!present||p.lease!=null&&!valid(p.lease)){
                if(present)stock.removeIf(t->t==e.getKey());
                LEASES.remove(p.striker);it.remove();
            }
        }
    }
    public static List<LivingEntity> markSplash(Object key,List<LivingEntity> stock){
        return LEASES.get(key)==null?stock:List.of(); // provider strikes marked target separately
    }
    public static List<LivingEntity> spineTargets(Object key,List<LivingEntity> stock){
        var p=LEASES.get(key);if(p==null)return stock;
        var foe=p.frame.t;
        return !p.impacted&&valid(p)&&stock.stream().anyMatch(t->t==foe)?List.of(foe):List.of();
    }
    public static boolean hit(SlayerArts.Striker k,LivingEntity t,float damage,BooleanSupplier stock){
        var x=ACTIVE.get();
        if(x!=null&&x.striker==k){
            if(x.tune.engine!=Engine.CHAIN||!x.selected||x.hit||t!=x.t||damage!=x.tune.damage||!live(x))return false;
            x.hit=true;return stock.getAsBoolean();
        }
        var p=LEASES.get(k);if(p==null)return stock.getAsBoolean();
        if(p.impacted||!valid(p)||t!=p.frame.t||damage!=p.frame.tune.damage
            ||p.frame.tune.engine==Engine.MARK&&p.frame.l.getGameTime()-p.born<p.frame.tune.ticks)return false;
        p.impacted=true;return stock.getAsBoolean();
    }
    public static List<LivingEntity> windTargets(Object key,Engine engine,List<LivingEntity> stock){
        var x=ACTIVE.get();
        if(engine==Engine.DANCE&&x!=null&&key==x.striker){
            return x.tune.engine==engine&&!x.hit&&live(x)&&stock.stream().anyMatch(t->t==x.t)?List.of(x.t):List.of();
        }
        var p=LEASES.get(key);if(p==null)return stock;
        return p.frame.tune.engine==engine&&valid(p)&&((engine!=Engine.BOREAS&&engine!=Engine.SCYTHE)||!p.impacted)
            &&stock.stream().anyMatch(t->t==p.frame.t)?List.of(p.frame.t):List.of();
    }
    public static boolean windHit(SlayerArts.Striker k,LivingEntity t,float damage,Engine engine,BooleanSupplier stock){
        var x=ACTIVE.get();
        if((engine==Engine.DANCE||engine==Engine.THUNDER)&&x!=null&&k==x.striker){
            if(x.tune.engine!=engine||x.hit||t!=x.t||damage!=x.tune.damage||!live(x)
                ||engine==Engine.THUNDER&&!x.selected)return false;
            x.hit=true;return stock.getAsBoolean();
        }
        var p=LEASES.get(k);if(p==null)return stock.getAsBoolean();
        long now=p.frame.l.getGameTime();
        if(p.frame.tune.engine!=engine||!valid(p)||t!=p.frame.t||p.lastHit==now
            ||(engine==Engine.BOREAS||engine==Engine.SCYTHE)&&(p.impacted||damage!=p.frame.tune.damage)
            ||(engine==Engine.FEATHER||engine==Engine.PILLAR)&&damage!=p.frame.tune.damage/p.frame.tune.effectLevel
            ||engine==Engine.WRATH&&(p.impacted||damage!=p.frame.tune.damage||now-p.born<p.frame.tune.ticks)
            ||engine==Engine.CALAMITY&&(!Float.isFinite(damage)||damage<=0||damage>p.frame.tune.damage))return false;
        p.lastHit=now;p.impacted=true;return stock.getAsBoolean();
    }
    public static List<LivingEntity> wrathExtras(Object key,List<LivingEntity> stock){
        var p=LEASES.get(key);
        return p==null||p.frame.tune.engine!=Engine.WRATH?stock:List.of();
    }
    public static List<LivingEntity> thunderBounces(Object key,List<LivingEntity> stock){
        var x=ACTIVE.get();
        return x!=null&&x.tune.engine==Engine.THUNDER&&key==x.striker?List.of():stock;
    }
    public static boolean quietWardHit(SlayerArts.Striker k,LivingEntity t){
        var x=ACTIVE.get();
        if(x!=null&&k==x.striker&&x.tune.engine==Engine.THUNDER)return t==x.t&&live(x)&&SlayerQuietWards.clear(k.element());
        var p=LEASES.get(k);
        return p==null||!p.frame.tune.engine.quiet()||t==p.frame.t&&valid(p)&&SlayerQuietWards.clear(k.element());
    }
    public static Iterator<LivingEntity> invertLandingTargets(Object key,Iterator<LivingEntity> stock){
        var p=LEASES.get(key);if(p==null)return stock;
        if(p.frame.tune.engine!=Engine.INVERT||!valid(p)||p.frame.l.getGameTime()-p.born<p.frame.tune.ticks)return Collections.emptyIterator();
        while(stock.hasNext())if(stock.next()==p.frame.t)return List.<LivingEntity>of(p.frame.t).iterator();
        return Collections.emptyIterator();
    }
    public static boolean invertMotion(Object key,LivingEntity t,double dy,boolean landing){
        var p=LEASES.get(key);if(p==null)return true;
        if(p.frame.tune.engine!=Engine.INVERT||!valid(p)||p.frame.t!=t||!Double.isFinite(dy))return false;
        long age=p.frame.l.getGameTime()-p.born;
        if(landing)return age>=p.frame.tune.ticks&&dy==-2.6;
        return age<p.frame.tune.ticks&&dy>=0&&dy<=p.frame.tune.motion+.03&&clearLift(p.frame.l,p.frame.t,dy);
    }
    public static boolean invertImpact(SlayerArts.Striker k,LivingEntity t,float damage,Runnable stock){
        var p=LEASES.get(k);
        if(p==null||p.frame.tune.engine!=Engine.INVERT){stock.run();return true;}
        if(!valid(p)||t!=p.frame.t||p.impacted||damage!=p.frame.tune.damage||p.frame.l.getGameTime()-p.born<p.frame.tune.ticks)return false;
        p.impacted=true;stock.run();return true;
    }
    public static boolean fireBurn(SlayerArts.Striker k,LivingEntity t,float seconds,Engine engine){
        var p=LEASES.get(k);
        return p==null||p.frame.tune.engine==engine&&p.lastHit==p.frame.l.getGameTime()&&t==p.frame.t&&valid(p)
            &&seconds==p.frame.tune.effectTicks/20f;
    }
    public static boolean windPush(Object key,LivingEntity t,Engine engine){
        var x=ACTIVE.get();
        if(engine==Engine.DANCE&&x!=null&&key==x.striker)return x.tune.engine==engine&&x.hit&&t==x.t&&live(x);
        var p=LEASES.get(key);
        return p==null||p.frame.tune.engine==engine&&p.lastHit==p.frame.l.getGameTime()&&t==p.frame.t&&valid(p);
    }
    public static boolean chainEffect(LivingEntity t,int ticks,int level){
        var x=ACTIVE.get();
        return x==null||x.tune.engine==Engine.CHAIN&&x.hit&&t==x.t&&live(x)&&ticks==x.tune.effectTicks&&level==x.tune.effectLevel;
    }
    public static boolean chainPull(LivingEntity t,double pull){
        var x=ACTIVE.get();
        return x==null||x.tune.engine==Engine.CHAIN&&x.hit&&t==x.t&&live(x)&&pull==x.tune.motion;
    }
    public static boolean spinePush(Object key,LivingEntity t,double x,double y,double z){
        var p=LEASES.get(key);
        return p==null||p.frame.tune.engine==Engine.SPINE&&p.impacted&&t==p.frame.t&&valid(p)&&x==0&&z==0&&y==Math.max(0,p.frame.tune.motion);
    }
    public static void target(LivingChangeTargetEvent e){
        if(e.isCanceled()||!(e.getEntity().level() instanceof ServerLevel l)||!l.getServer().isSameThread())return;
        var x=ACTIVE.get();if(x!=null)revoke(x,e);
        for(var p:LEASES.values())revoke(p.frame,e);
    }
    private static void revoke(Frame f,LivingChangeTargetEvent e){
        if(e.getEntity()==f.a&&e.getNewAboutToBeSetTarget()!=f.t||e.getEntity()==f.t&&e.getNewAboutToBeSetTarget()!=f.a)f.invalid=true;
    }
    public static void leave(EntityLeaveLevelEvent e){
        if(!(e.getLevel() instanceof ServerLevel l)||!l.getServer().isSameThread())return;
        for(var p:LEASES.values())if(e.getEntity()==p.frame.a||e.getEntity()==p.frame.t)p.frame.invalid=true;
    }
    public static void serverStopped(net.neoforged.neoforge.event.server.ServerStoppedEvent e){
        TASK.entrySet().removeIf(p->p.getValue().level.getServer()==e.getServer());
        LEASES.entrySet().removeIf(p->p.getValue().frame.l.getServer()==e.getServer());
        RETRY.entrySet().removeIf(p->p.getKey()==null||p.getKey().level().getServer()==e.getServer());
    }
}
