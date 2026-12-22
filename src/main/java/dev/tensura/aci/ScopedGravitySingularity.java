package dev.tensura.aci;

import com.github.hvnbael.trnightmare.ability.magic.DragonSlayerKit;
import com.github.hvnbael.trnightmare.ability.magic.slayer.*;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmareSlayerArtsMagicConfig.ShotArt;
import com.github.hvnbael.trnightmare.feature.dragonslayer.ArcaneSlayerElement;
import com.github.hvnbael.trnightmare.registry.NightmareMobEffects;
import dev.tensura.aci.mixin.ScopedGravitySingularityQueues;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import java.util.*;
import java.util.function.BooleanSupplier;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/** Shared exact native ShotArt input, live flight and original-target impact custody. */
public enum ScopedGravitySingularity implements AciApi.Adapter {
    INPUT;
    private static final String NATIVE="com.github.hvnbael.trnightmare.ability.magic.slayer.ArcaneSlayerSpellMagic";
    private enum Row{
        SINGULARITY("gravity_god_singularity",ArcaneSpell.GRAVITY_GOD_SINGULARITY,ArcaneSlayerElement.GRAVITY_GOD,
            20,20000,14,.7,30,280,false,5,110,7,.08,4,44,22),
        NUCLEAR("nuclear_god_lance",ArcaneSpell.NUCLEAR_GOD_LANCE,ArcaneSlayerElement.NUCLEAR_GOD,
            14,16000,12,3.6,52,240,true,0,0,0,0,5,16,30),
        STAR("star_devil_lance",ArcaneSpell.STAR_DEVIL_LANCE,ArcaneSlayerElement.STAR_DEVIL,
            16,17000,12,3.8,54,260,true,0,0,0,0,4,16,30),
        ATOM("nuclear_god_atom_splitter",ArcaneSpell.NUCLEAR_GOD_ATOM_SPLITTER,ArcaneSlayerElement.NUCLEAR_GOD,
            20,26000,20,1.8,18,160,false,3,90,0,0,4,12,16);
        final ResourceLocation id;final ArcaneSpell spell;final ArcaneSlayerElement element;
        final int cast,cooldown,ticks;final float raw,blastRaw,seconds;
        final double fee,speed,distance,blast,pullRadius,pull,reach;final boolean pierce;
        Row(String id,ArcaneSpell spell,ArcaneSlayerElement element,int cast,double fee,int cd,double speed,
            double distance,float raw,boolean pierce,double blast,float blastRaw,double pullRadius,double pull,
            float seconds,int ticks,double reach){
            this.id=ResourceLocation.parse("trnightmare:"+id);this.spell=spell;this.element=element;this.cast=cast;this.fee=fee;
            cooldown=cd;this.speed=speed;this.distance=distance;this.raw=raw;this.pierce=pierce;this.blast=blast;
            this.blastRaw=blastRaw;this.pullRadius=pullRadius;this.pull=pull;this.seconds=seconds;this.ticks=ticks;this.reach=reach;
        }
        boolean hazardous(){return this!=SINGULARITY;}
        boolean branches(){return this==ATOM;}
        boolean configured(){return hazardous()?Settings.scopedHazardLances&&ScopedSlayerHazards.configured(spell):Settings.scopedGravitySingularity;}
        boolean tuning(ShotArt c){return c!=null&&c.getClass()==ShotArt.class&&c.castTicks==cast&&c.magiculeCost==fee&&c.cooldown==cooldown
            &&c.shots==1&&c.fanDegrees==0&&c.speed==speed&&c.range==distance&&c.hitRadius==.9&&c.damage==raw&&c.pierce==pierce
            &&c.blastRadius==blast&&c.blastDamage==blastRaw&&c.pullRadius==pullRadius&&c.pull==pull&&c.effectSeconds==seconds
            &&(!branches()||atomTuning());}
        private static boolean atomTuning(){
            var c=SlayerArts.cfg().SplitTuning;
            return c!=null&&c.generations==3&&c.falloff==.7&&c.seekRange==12;
        }
    }
    private static final ResourceLocation GRAVITY_ID=ResourceLocation.parse("trnightmare:gravity_god_singularity");
    private static final int GRAVITY_STATUS_LIFE=81;
    public interface Shot {
        ServerLevel aci$world();
        SlayerArts.Striker aci$striker();
        ShotArt aci$art();
        Vec3 aci$point();
        Vec3 aci$dir();
        double aci$travel();
        int aci$generation();
        float aci$power();
        boolean aci$unpierced();
    }
    private static final class Profile {
        static final boolean MATCH=OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11)&&VerifiedLanes.pinnedCore();
    }
    private static final class Declined extends RuntimeException {Declined(){super(null,null,false,false);}}
    private static final ThreadLocal<Run> START=new ThreadLocal<>(),PULL=new ThreadLocal<>(),HIT=new ThreadLocal<>(),TOUCH=new ThreadLocal<>();
    private static final Map<Object,Run> BODIES=new IdentityHashMap<>();
    private static final ThreadLocal<Offspring> SPLITTING=new ThreadLocal<>();
    private static final int MAX_GENERATION=3,MAX_CHILDREN=14;
    private static final class Offspring{
        final Run parent;final Vec3 center;final ArrayList<Shot> inserted=new ArrayList<>(2);
        boolean denied,roster;
        Offspring(Run p,Vec3 at){parent=p;center=at;}
    }
    private static final Set<Run> STATUSES=Collections.newSetFromMap(new IdentityHashMap<>());
    private static final Set<Mob> BAD_PAY=Collections.newSetFromMap(new WeakHashMap<>());
    private static final class Run {
        final Mob a,t;final ManasSkillInstance i;final int key;final ServerLevel w;final ShotArt art;final Row r;
        final long born;final Vec3 dir,origin;
        final Run root;final int generation;final float power;
        int children;boolean branched;
        SlayerArts.Striker striker;
        Shot body;List<?> queue;
        boolean dispatch,entered,attemptedPay,paid,committed,revoked,impact,direct,pushed;
        long statusUntil=-1;
        Run(Mob a,Mob t,ManasSkillInstance i,int key,ShotArt art){
            this.a=a;this.t=t;this.i=i;this.key=key;this.art=art;r=row(i);w=(ServerLevel)a.level();born=w.getGameTime();
            dir=a.getLookAngle().normalize();origin=a.getEyePosition().add(dir).add(0,-.1,0);
            root=this;generation=0;power=1;
        }
        Run(Run parent,Shot child,List<?> q){
            root=parent.root;a=root.a;t=root.t;i=root.i;key=root.key;art=root.art;r=root.r;w=root.w;
            born=w.getGameTime();dir=child.aci$dir();origin=child.aci$point();generation=child.aci$generation();power=child.aci$power();
            striker=root.striker;body=child;queue=q;
        }
    }
    private static Row row(ManasSkillInstance i){
        if(i==null||i.getSkillId()==null||!"trnightmare".equals(i.getSkillId().getNamespace())
            ||!i.getSkill().getClass().getName().equals(NATIVE)||i.getModes()!=1)return null;
        for(var r:Row.values())if(r.id.equals(i.getSkillId()))return r;
        return null;
    }
    static ScopedGravitySingularity adapter(ManasSkillInstance i){
        if(!Settings.enabled||!Settings.verifiedDefaults||!Settings.nightmaresMagic||Settings.legacyNativeAdapters
            ||!Profile.MATCH||!StockCastOwnership.pinnedPair())return null;
        var r=row(i);return r!=null&&r.configured()?INPUT:null;
    }
    static boolean chargeId(ManasSkillInstance i){
        return i!=null&&(GRAVITY_ID.equals(i.getSkillId())||Settings.scopedHazardLances&&adapter(i)!=null);
    }
    static boolean zeroChargeVisual(ManasSkillInstance i){
        var r=row(i);return (r==Row.NUCLEAR||r==Row.STAR)&&adapter(i)!=null&&SlayerForms.chargeBit(r.spell)==0;
    }
    static int windup(ManasSkillInstance i){var r=row(i);return r==null?-1:r.cast;}
    static long chargeBit(ManasSkillInstance i){var r=row(i);return r==null?Long.MIN_VALUE:SlayerForms.chargeBit(r.spell);}
    static double fee(ManasSkillInstance i){var r=row(i);return r==null?Double.NaN:r.fee;}
    static boolean chargeAuthority(Mob a,LivingEntity t,ManasSkillInstance i){
        var art=shape(a,i);var r=row(i);return art!=null&&pair(a,t,i,art)&&window(a,t,r)
            &&(!r.hazardous()||ScopedSlayerHazards.pre(a,t,r.spell));
    }
    private static ShotArt shape(Mob a,ManasSkillInstance i){
        if(adapter(i)==null)return null;
        try{
            var r=row(i);var m=(ArcaneSlayerSpellMagic)i.getSkill();var config=SlayerForms.art(r.spell);
            if(m.spell()!=r.spell||m.element()!=r.element||!SchoolSlayerArts.canStart(a,r.spell)
                ||!(config instanceof ShotArt c)||!r.tuning(c)||m.getMagiculeCost(a,i,0)!=r.fee
                ||m.getAuraCost(a,i,0)!=0||m.getCastingTime(i,a)!=r.cast)return null;
            return c;
        }catch(RuntimeException|LinkageError unavailable){return null;}
    }
    private static boolean window(Mob a,LivingEntity t,Row r){
        return r!=null&&a.hasLineOfSight(t)&&a.distanceToSqr(t)>=36&&a.distanceToSqr(t)<=r.reach*r.reach;
    }
    private static boolean pair(Mob a,LivingEntity t,ManasSkillInstance i,ShotArt art){
        var r=row(i);
        if(art==null||r==null||a.getClass()!=GoblinEntity.class||!(t instanceof Mob foe)||t.getClass()!=Zombie.class
            ||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()||t.level()!=w
            ||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t||a.getTarget()!=t||foe.getTarget()!=a
            ||!Combat.eligibleBaseDelayedAttack(a,t)||!Combat.ordinaryMovementMob(a)||a.isBaby()||foe.isBaby()
            ||a.isNoAi()||foe.isNoAi()||!t.isPickable()||t.isInvulnerable()||t.isPassenger()||t.isVehicle()
            ||a.isUsingItem()||a.isShiftKeyDown()||a.isSleeping()||a.isInLiquid()||foe.isInLiquid()
            ||!a.hasLineOfSight(t)||a.distanceToSqr(t)>Math.max(576,r.reach*r.reach)||Math.abs(a.getY()-t.getY())>2
            ||w.getNearestPlayer(a,48)!=null||w.getNearestPlayer(t,48)!=null
            ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(foe)||!NativeOwnership.singleOwnerLane(a,foe,null)
            ||StockCastOwnership.blocksAci(a)||NativeOrigins.changing(a)||NativeOrigins.changing(foe)
            ||SerpentLance.summoned(a)||SerpentLance.summoned(foe)||DragonForceModes.carrying(a)||DemonChannels.busy(a)
            ||SlayerHolds.busy(a)||i.isTemporarySkill()||i.isSubInstance()||i.shouldRemove()||i.isToggled()
            ||i.getMastery()<0||!i.canInteractSkill(a)||shape(a,i)!=art
            ||r.hazardous()&&(w.getDifficulty()==net.minecraft.world.Difficulty.HARD||i.isMastered(a)
                ||SlayerArts.toggled(a,ArcaneSpell.NUCLEAR_GOD_CRITICAL_MASS)))return false;
        var book=SkillAPI.getSkillsFrom(a);return book!=null&&book.getSkill(i.getSkillId()).orElse(null)==i;
    }
    private static boolean budget(Mob a,ManasSkillInstance i){
        if(BAD_PAY.contains(a)||i.isMastered(a)||i.onCoolDown(0)||!i.canActivateSkill(a,0)||!a.getAttributes().hasAttribute(TensuraAttributes.MAX_MAGICULE))return false;
        var data=TensuraStorages.getExistenceFrom(a);double max=a.getAttributeValue(TensuraAttributes.MAX_MAGICULE);
        return data!=null&&Double.isFinite(max)&&max>0&&Double.isFinite(data.getMagicule())&&Double.isFinite(data.getAura())
            &&data.getMagicule()>=fee(i)+.1*max;
    }
    private static boolean area(ServerLevel w,AABB b){
        return w.getWorldBorder().isWithinBounds(b)&&w.hasChunksAt(
            BlockPos.containing(b.minX,b.minY,b.minZ),BlockPos.containing(b.maxX,b.maxY,b.maxZ));
    }
    private static boolean corridor(ServerLevel w,Vec3 from,Vec3 dir,Row r){
        return Double.isFinite(from.lengthSqr())&&Double.isFinite(dir.lengthSqr())
            &&area(w,new AABB(from,from.add(dir.scale(r.speed))).inflate(r.pullRadius+2));
    }
    private static boolean queueClear(List<?> queue,Mob a){
        return queue.stream().noneMatch(body->!(body instanceof Shot q)||q.aci$striker().caster()==a);
    }
    static boolean busy(Mob a){return BODIES.values().stream().anyMatch(q->q.a==a);}
    private static boolean clear(Mob a){
        try{return !busy(a)&&queueClear(ScopedGravitySingularityQueues.aci$shots(),a)&&queueClear(ScopedGravitySingularityQueues.aci$splits(),a);}
        catch(RuntimeException|LinkageError unavailable){return false;}
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        var t=a.getTarget();var art=shape(a,i);
        return art!=null&&chargeAuthority(a,t,i)&&a.onGround()&&t.onGround()&&DragonDashes.floorPose(a)
            &&budget(a,i)&&clear(a)&&ScopedGoldDevilCharge.ready(a,i);
    }
    private static boolean picked(Run f){
        return area(f.w,new AABB(f.a.getEyePosition(),f.t.getBoundingBox().getCenter()).inflate(1))
            &&corridor(f.w,f.origin,f.dir,f.r)&&DragonSlayerKit.lookTarget(f.a,f.r.distance)==f.t
            &&DragonDashes.same(f.a.getLookAngle().normalize(),f.dir);
    }
    static boolean aim(Mob a,LivingEntity t,ManasSkillInstance i){
        if(!(t instanceof Mob foe)||a.getTarget()!=t||!candidate(a,i))return false;
        a.lookAt(Anchor.EYES,t.getBoundingBox().getCenter());a.setYHeadRot(a.getYRot());
        return picked(new Run(a,foe,i,-1,shape(a,i)));
    }
    public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    public int mode(){return 0;}
    public int castTicks(Mob a,ManasSkillInstance i){return windup(i);}
    public double range(Mob a,ManasSkillInstance i){var r=row(i);return r==null?0:r.reach;}
    public double priority(){return 85;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return a.getTarget()==t&&candidate(a,i);}
    static boolean release(Mob a,LivingEntity t,ManasSkillInstance i,int key,Runnable nativeRelease){
        if(START.get()!=null||!(t instanceof Mob foe)||!aim(a,t,i))return false;
        var f=new Run(a,foe,i,key,shape(a,i));START.set(f);
        try{
            boolean stopped=ScopedGoldDevilCharge.release(a,t,i,key,nativeRelease);
            f.committed=stopped&&!f.revoked&&f.paid&&f.body!=null&&i.getCoolDown(0)==f.r.cooldown&&authority(f);
            return f.committed;
        }catch(Declined declined){return false;}
        finally{
            START.remove();
            if(!f.committed){
                revoke(f);
                if(f.body!=null){f.queue.removeIf(q->q==f.body);BODIES.remove(f.body);}
            }
        }
    }
    private static boolean authority(Run f){return !f.revoked&&!f.root.revoked&&f.a.level()==f.w&&pair(f.a,f.t,f.i,f.art);}
    private static boolean armed(Run f){
        var slot=TensuraStorages.getAbilityFrom(f.a);
        return slot!=null&&slot.isAbilityInActivePreset(f.key,f.i.getSkill(),0)&&authority(f)&&picked(f)&&clear(f.a);
    }
    public static boolean scoped(LivingEntity a){var f=START.get();return f!=null&&f.a==a;}
    public static void dispatch(LivingEntity a,ManasSkillInstance i,int ticks,int key,int mode,Runnable stock){
        var f=START.get();
        if(f==null||f.a!=a||f.i!=i||f.key!=key||mode!=0||ticks!=f.r.cast||f.dispatch||f.entered||!armed(f)||!budget(f.a,i))throw new Declined();
        f.dispatch=true;try{stock.run();}finally{f.dispatch=false;}
    }
    public static void enter(LivingEntity a,ManasSkillInstance i,int ticks,int key,int mode,Runnable stock){
        var f=START.get();if(f==null||f.a!=a){stock.run();return;}
        if(!f.dispatch||f.entered||f.i!=i||f.key!=key||mode!=0||ticks!=f.r.cast)return;
        f.entered=true;stock.run();
    }
    public static boolean debit(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier stock){
        var f=START.get();if(f==null||f.a!=a)return stock.getAsBoolean();
        if(!f.dispatch||!f.entered||f.attemptedPay||f.i!=i||mode!=0||!ScopedGoldDevilCharge.released(a)||!budget(f.a,i)||!armed(f)
            ||f.r.hazardous()&&!ScopedSlayerHazards.pre(f.a,f.t,f.r.spell))return true;
        var data=TensuraStorages.getExistenceFrom(a);double mp=data.getMagicule(),ap=data.getAura();f.attemptedPay=true;
        boolean fail=stock.getAsBoolean();
        f.paid=!fail&&data==TensuraStorages.getExistenceFrom(a)&&Math.abs(mp-data.getMagicule()-f.r.fee)<1e-5&&ap==data.getAura();
        if(!f.paid&&(!fail||mp!=data.getMagicule()||ap!=data.getAura()))BAD_PAY.add(f.a);
        return !f.paid;
    }
    public static boolean cast(SlayerArts.Striker k,BooleanSupplier stock){
        var f=START.get();if(f==null||f.a!=k.caster())return stock.getAsBoolean();
        if(!f.paid||!f.dispatch||!f.entered||f.striker!=null||k.instance()!=f.i||k.magic()!=f.i.getSkill()||k.mode()!=0
            ||k.spell()!=f.r.spell||k.element()!=f.r.element||!Float.isFinite(k.scale())||k.scale()<=.25f||k.scale()>4||!armed(f))return false;
        f.striker=k;
        BooleanSupplier nativeShot=()->stock.getAsBoolean()&&f.body!=null;
        return f.r.hazardous()?ScopedSlayerHazards.cast(k,f.a,f.t,f.r.ticks*(f.r.branches()?MAX_GENERATION+1:1),()->authority(f),nativeShot):nativeShot.getAsBoolean();
    }
    public static boolean enqueue(List<?> q,Object o,SlayerArts.Striker k,ShotArt art,BooleanSupplier stock){
        var f=START.get();if(f==null||f.a!=k.caster())return stock.getAsBoolean();
        if(!(o instanceof Shot b)||f.art!=art||b.aci$art()!=art||b.aci$world()!=f.w||b.aci$striker()!=k||f.striker!=k||!f.paid
            ||!f.dispatch||f.body!=null||!armed(f)||q!=ScopedGravitySingularityQueues.aci$shots()
            ||!DragonDashes.same(f.origin,b.aci$point())||!DragonDashes.same(f.dir,b.aci$dir())||b.aci$travel()!=0
            ||b.aci$generation()!=0||b.aci$power()!=1f||!b.aci$unpierced())throw new Declined();
        if(!stock.getAsBoolean())throw new Declined();
        f.body=b;f.queue=q;BODIES.put(o,f);return true;
    }
    private static boolean valid(Run f){
        var b=f.body;long age=f.w.getGameTime()-f.born;
        return f.root.committed&&authority(f)&&b!=null&&b.aci$world()==f.w&&b.aci$striker()==f.striker&&b.aci$art()==f.art
            &&b.aci$generation()==f.generation&&b.aci$power()==f.power&&age>=0&&age<=f.r.ticks&&b.aci$travel()>=0&&b.aci$travel()<=f.r.distance+f.r.speed
            &&DragonDashes.same(b.aci$dir(),f.dir)&&corridor(f.w,b.aci$point(),f.dir,f.r);
    }
    public static void sweep(List<?> nativeShots,MinecraftServer server){
        if(!server.isSameThread())return;
        var waiting=ScopedGravitySingularityQueues.aci$splits();
        var it=BODIES.entrySet().iterator();
        while(it.hasNext()){
            var e=it.next();var f=e.getValue();Object o=e.getKey();
            if(f.w.getServer()!=server)continue;
            if(!authority(f))revoke(f);
            if(!valid(f)||nativeShots.stream().noneMatch(v->v==o)&&(!f.r.branches()||waiting.stream().noneMatch(v->v==o))){
                nativeShots.removeIf(v->v==o);
                if(f.r.branches())waiting.removeIf(v->v==o);
                it.remove();
            }
        }
        for(var f:List.copyOf(STATUSES))if(f.w.getServer()==server&&(!authority(f)||f.w.getGameTime()>=f.statusUntil)){
            ScopedNightmareHybridStatus.revoke(f);STATUSES.remove(f);
        }
    }
    private static List<LivingEntity> original(Run x,List<LivingEntity> found){
        return valid(x)&&!x.impact&&found.stream().anyMatch(t->t==x.t)?List.of(x.t):List.of();
    }
    public static List<LivingEntity> roster(Object body,List<LivingEntity> found){

        var f=BODIES.get(body);
        if(f==null)return found;
        // A different living hit would stop the nonpiercing native body; do not
        // allow it through to our foe or synthesize the foreign strike. Revoke this cast.
        if(f.r.branches()&&!f.impact&&!found.isEmpty()&&found.getFirst()!=f.t){f.revoked=true;return List.of();}
        return original(f,found);
    }
    public static List<LivingEntity> blastRoster(Object body,List<LivingEntity> found){
        var f=BODIES.get(body);return f==null?found:original(f,found);
    }
    public static void split(Object body,Vec3 center,LivingEntity direct,Runnable stock){
        var p=BODIES.get(body);
        if(p==null){
            var prev=SPLITTING.get();SPLITTING.remove();
            try{stock.run();}finally{if(prev!=null)SPLITTING.set(prev);}return;
        }
        if(!p.r.branches()||!valid(p)||p.branched||SPLITTING.get()!=null||!Double.isFinite(center.lengthSqr())
                ||direct!=null&&(direct!=p.t||!p.direct)||!area(p.w,new AABB(center,center).inflate(13)))return;
        p.branched=true;
        if(p.generation>=MAX_GENERATION){stock.run();return;} // native final cue; its own generation check returns before the query
        var scope=new Offspring(p,center);
        SPLITTING.set(scope);
        try{stock.run();}
        finally{
            SPLITTING.remove();
            if(scope.denied||scope.inserted.size()!=2||!valid(p)){
                for(var child:scope.inserted){
                    ScopedGravitySingularityQueues.aci$splits().removeIf(v->v==child);BODIES.remove(child);
                }
            }else p.root.children+=2;
        }
    }
    public static <T extends LivingEntity> List<T> splitRoster(ServerLevel w,Class<T> type,AABB box,
            java.util.function.Supplier<List<T>> stock){
        var x=SPLITTING.get();if(x==null)return stock.get();
        if(x.roster||!valid(x.parent)||w!=x.parent.w||!LivingEntity.class.equals(type)||!area(w,box)
            ||!box.equals(new AABB(x.center,x.center).inflate(12))){
            x.denied=true;return List.of();
        }
        x.roster=true;
        var original=stock.get();
        // The native caster predicate excludes a directly hit victim. Keep its actual
        // candidate list or deterministic no-candidate branches; no secondary redirect.
        if(original.size()>1||original.stream().anyMatch(t->t!=x.parent.t)){x.denied=true;return List.of();}
        return original;
    }
    public static boolean child(List<?> q,Object obj,BooleanSupplier stock){
        var x=SPLITTING.get();if(x==null)return stock.getAsBoolean();
        var p=x.parent;
        if(x.denied||!x.roster||!valid(p)||p.root.children+x.inserted.size()>=MAX_CHILDREN||x.inserted.size()>=2
            ||q!=ScopedGravitySingularityQueues.aci$splits()||!(obj instanceof Shot b)||BODIES.containsKey(obj)
            ||b.aci$world()!=p.w||b.aci$striker()!=p.striker||b.aci$art()!=p.art||b.aci$generation()!=p.generation+1
            ||b.aci$power()!=p.power*.7f||b.aci$travel()!=0||!b.aci$unpierced()||Math.abs(b.aci$dir().lengthSqr()-1)>1e-5
            ||!corridor(p.w,b.aci$point(),b.aci$dir(),p.r)
            ||!DragonDashes.same(b.aci$point(),x.center.add(b.aci$dir().scale(.6)).add(0,.2,0))){
            x.denied=true;return false;
        }
        if(!stock.getAsBoolean()){x.denied=true;return false;}
        x.inserted.add(b);BODIES.put(b,new Run(p,b,q));return true;
    }
    public static void pull(Object body,ServerLevel w,LivingEntity caster,Vec3 center,double range,double power,Runnable call){
        var f=BODIES.get(body);
        if(f==null){
            var outer=PULL.get();PULL.remove();
            try{call.run();}finally{if(outer!=null)PULL.set(outer);}
            return;
        }
        if(PULL.get()!=null||!valid(f)||w!=f.w||caster!=f.a||range!=f.r.pullRadius||power!=f.r.pull||!DragonDashes.same(center,f.body.aci$point()))return;
        PULL.set(f);try{call.run();}finally{PULL.remove();}
    }
    public static List<LivingEntity> pullRoster(List<LivingEntity> found){
        var f=PULL.get();return f==null?found:original(f,found);
    }
    public static boolean pullWrite(LivingEntity t,double x,double y,double z){
        var f=PULL.get();
        return f==null||t==f.t&&valid(f)&&Double.isFinite(x)&&Double.isFinite(y)&&Double.isFinite(z)
            &&x*x+y*y+z*z<=f.r.pull*f.r.pull+1e-8;
    }
    public static void finish(Object body,Vec3 at,LivingEntity direct,Runnable call){
        var f=BODIES.get(body);
        if(f==null){call.run();return;}
        if(valid(f)&&(direct==null||direct==f.t&&f.direct)&&area(f.w,new AABB(at,at).inflate(f.r.blast+2)))call.run();
    }
    public static void hit(Object body,SlayerArts.Striker k,LivingEntity t,float hp,float seconds,boolean direct,Runnable call){
        var f=BODIES.get(body);
        if(f==null){
            var outer=HIT.get();HIT.remove();
            try{call.run();}finally{if(outer!=null)HIT.set(outer);}
            return;
        }
        if(HIT.get()!=null||!valid(f)||f.impact||k!=f.striker||t!=f.t||hp!=(direct?f.r.raw:f.r.blastRaw)*f.power||seconds!=f.r.seconds||!direct&&f.r.blast==0)return;
        f.impact=true;f.direct=direct;HIT.set(f);
        try{call.run();}finally{HIT.remove();}
    }
    public static boolean push(Object body,LivingEntity t,Vec3 direction,double power){
        var f=BODIES.get(body);if(f==null)return true;
        if(f.pushed||!f.direct||!f.impact||t!=f.t||power!=.3D||!DragonDashes.same(direction,f.dir)||!valid(f))return false;
        f.pushed=true;return true;
    }
    public static void touch(SlayerArts.Striker k,LivingEntity t,float seconds,Runnable call){
        var f=HIT.get();
        if(f==null||k!=f.striker){
            var outer=TOUCH.get();TOUCH.remove();
            try{call.run();}finally{if(outer!=null)TOUCH.set(outer);}
            return;
        }
        if(t!=f.t||!valid(f)||TOUCH.get()!=null||seconds!=f.r.seconds)return;
        // Hazard shapes use the common native touch custody, not the Gravity-only effect.
        if(f.r.hazardous()){call.run();return;}
        TOUCH.set(f);try{call.run();}finally{TOUCH.remove();}
    }
    public static void effect(LivingEntity t,Holder<MobEffect> kind,float seconds,int amp,Runnable nativeEffect){
        var f=TOUCH.get();if(f==null){nativeEffect.run();return;}
        if(t!=f.t||!kind.equals(NightmareMobEffects.HEAVY_GRAVITY)||seconds!=f.r.seconds||amp!=0||!valid(f))return;
        f.statusUntil=f.w.getGameTime()+GRAVITY_STATUS_LIFE;STATUSES.add(f);
        ScopedNightmareHybridStatus.run(f,t,kind,seconds,amp,()->authority(f)&&f.w.getGameTime()<f.statusUntil,nativeEffect);
    }
    private static void revoke(Run f){f.revoked=true;f.root.revoked=true;ScopedNightmareHybridStatus.revoke(f.root);}
    private static boolean changed(Run f,LivingChangeTargetEvent event){
        var who=event.getEntity();var next=event.getNewAboutToBeSetTarget();
        return who==f.a&&next!=f.t||who==f.t&&next!=f.a;
    }
    static void target(LivingChangeTargetEvent e){
        if(e.isCanceled()||!(e.getEntity().level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        var f=START.get();if(f!=null&&changed(f,e))revoke(f);
        for(var x:List.copyOf(BODIES.values()))if(x.w==w&&changed(x,e))revoke(x);
        for(var x:List.copyOf(STATUSES))if(x.w==w&&changed(x,e))revoke(x);
    }
    static void leave(EntityLeaveLevelEvent e){
        if(!(e.getLevel() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        var f=START.get();if(f!=null&&(e.getEntity()==f.a||e.getEntity()==f.t))revoke(f);
        for(var x:List.copyOf(BODIES.values()))if(x.w==w&&(e.getEntity()==x.a||e.getEntity()==x.t))revoke(x);
        for(var x:List.copyOf(STATUSES))if(x.w==w&&(e.getEntity()==x.a||e.getEntity()==x.t))revoke(x);
    }
    static void stopped(ServerStoppedEvent e){
        for(var f:List.copyOf(BODIES.values()))if(f.w.getServer()==e.getServer()){
            f.revoked=true;f.root.revoked=true;
            // Native tick migrates actual offspring from SPLITS into SHOTS.
            f.queue.removeIf(o->o==f.body);ScopedGravitySingularityQueues.aci$shots().removeIf(o->o==f.body);
            BODIES.remove(f.body);ScopedNightmareHybridStatus.forget(f.root);
        }
        for(var f:List.copyOf(STATUSES))if(f.w.getServer()==e.getServer()){
            f.revoked=true;STATUSES.remove(f);ScopedNightmareHybridStatus.forget(f);
        }
    }
}
