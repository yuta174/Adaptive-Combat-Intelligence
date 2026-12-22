package dev.tensura.aci;

import net.minecraft.resources.ResourceLocation;

import com.github.hvnbael.trnightmare.ability.magic.fire.explosion.*;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmareExplosionMagicConfig;
import com.github.hvnbael.trnightmare.util.damage.NightmareDamageTypes;
import dev.tensura.aci.mixin.ScopedNativePegasusContactFrame;
import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.EnergyHelper;
import io.github.manasmods.tensura.world.TensuraGameRules;
import java.util.*;
import java.util.function.*;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** A complete, independently paid three-press native blast chain. */
public enum ScopedBlastStep implements AciApi.Adapter {
    INPUT;
    public static final String TYPE="com.github.hvnbael.trnightmare.ability.magic.fire.explosion.BlastStepMagic";
    public static final String BLASTS="com.github.hvnbael.trnightmare.ability.magic.fire.explosion.ExplosionBlasts";
    static final ResourceLocation ID=ResourceLocation.parse("trnightmare:blast_step");
    private static final double CONE=4D,COS=Math.cos(Math.toRadians(35D)),SPIN=3D,SPEED=.8D,LIFT=.25D,COST=300D;
    private static final int GAP=4,WINDOW=40,FALL_TICKS=40,READY_TICKS=30;
    private static final class Pin {static final boolean OK=VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()
        &&OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11);}
    private static final class Denied extends RuntimeException {private Denied(){super(null,null,false,false);}}
    public interface Hook {}
    public interface Chain {
        ServerLevel aci$level();ManasSkillInstance aci$instance();int aci$mode();long aci$started();long aci$last();int aci$count();
    }
    private record NativeMaps(Map<UUID,Object> chain,Map<UUID,Long> ready,Map<UUID,Long> fall) {}
    private static NativeMaps maps;
    public static void bind(Map<UUID,Object> chain,Map<UUID,Long> ready,Map<UUID,Long> fall){
        if(maps==null)maps=new NativeMaps(chain,ready,fall);
    }
    private static final Map<Mob,Run> PENDING=new IdentityHashMap<>();
    private static final Map<UUID,Run> FALL=new HashMap<>();
    private static final ThreadLocal<Press> INPUT_SCOPE=new ThreadLocal<>();
    private static final class Run {
        final GoblinEntity a;final Warden t;final ManasSkillInstance i;final ServerLevel w;final long started;
        Object chain;Long fall;int count;long last;boolean revoked,moved,air;
        Vec3 prior;
        Run(GoblinEntity a,Warden t,ManasSkillInstance i){this.a=a;this.t=t;this.i=i;w=(ServerLevel)a.level();started=w.getGameTime();}
    }
    private static final class Press {
        final Run f;final int key;final long now;final int step;
        boolean entered,paid,launched,cone,spin,finished;int zone,damage,tried,pushes;
        Vec3 base,dir,impulse;DamageSource raw;
        Press(Run f,int key){this.f=f;this.key=key;now=f.w.getGameTime();step=f.count+1;}
    }
    private static boolean selected(){return Settings.enabled&&Settings.verifiedDefaults&&Settings.experimentalBlastStep
        &&Settings.nightmaresMagic&&!Settings.legacyNativeAdapters&&Pin.OK;}
    static ScopedBlastStep adapter(ManasSkillInstance i){
        return selected()&&i!=null&&ID.equals(i.getSkillId())&&i.getSkill() instanceof BlastStepMagic
            &&i.getSkill() instanceof Hook&&i.getSkill().getClass().getName().equals(TYPE)&&i.getModes()==1?INPUT:null;
    }
    private static NightmareExplosionMagicConfig.BlastStep profile(){
        var c=ConfigRegistry.getConfig(NightmareExplosionMagicConfig.class);
        return c==null?null:c.BlastStep;
    }
    private static boolean profile(NightmareExplosionMagicConfig.BlastStep c){
        return c!=null&&c.magiculeCost==COST&&c.cooldownTicks==READY_TICKS&&c.launchSpeed==SPEED&&c.groundLift==LIFT
            &&c.damage==25F&&c.coneLength==CONE&&c.coneAngle==35D&&c.chainLength==3&&c.chainGapTicks==GAP
            &&c.chainWindowTicks==WINDOW&&c.spinDamage==50F&&c.spinRadius==SPIN&&c.fallImmunityTicks==FALL_TICKS;
    }
    private static boolean exact(ServerLevel w,LivingEntity x){
        return x.level()==w&&x.isAlive()&&!x.isRemoved()&&w.getEntity(x.getUUID())==x&&w.getEntity(x.getId())==x;
    }
    private static boolean finite(Vec3 v){return v!=null&&Double.isFinite(v.x)&&Double.isFinite(v.y)&&Double.isFinite(v.z);}
    private static boolean same(Vec3 a,Vec3 b){return finite(a)&&finite(b)&&a.distanceToSqr(b)<1e-10;}
    private static Vec3 origin(Run f){return f.a.position().add(0D,((double)f.a.getBbHeight())*.5D,0D);}
    private static boolean loaded(ServerLevel w,AABB b){
        return b.minY>=w.getMinBuildHeight()&&b.maxY<w.getMaxBuildHeight()&&w.getWorldBorder().isWithinBounds(b)
            &&w.hasChunksAt(BlockPos.containing(b.minX,b.minY,b.minZ),BlockPos.containing(b.maxX,b.maxY,b.maxZ));
    }
    private static boolean pair(Run f){
        var a=f.a;var t=f.t;var b=SkillAPI.getSkillsFrom(a);var w=f.w;
        return adapter(f.i)!=null&&maps!=null&&profile(profile())&&w.getServer().isSameThread()
            &&!w.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)&&!TensuraGameRules.canSkillGrief(w)
            &&a.getClass()==GoblinEntity.class&&t.getClass()==Warden.class&&t.getType()==EntityType.WARDEN&&t.getMaxHealth()==500F
            &&exact(w,a)&&exact(w,t)&&a.getTarget()==t&&t.getTarget()==a&&a.canAttack(t)&&t.canTargetEntity(a)
            &&!a.isNoAi()&&!a.isBaby()&&!t.isNoAi()&&!a.isPassenger()&&!t.isPassenger()&&!a.isVehicle()&&!t.isVehicle()
            &&!a.isInLiquid()&&!t.isInLiquid()&&!a.isSleeping()&&!a.isUsingItem()&&!a.isShiftKeyDown()&&!a.onClimbable()
            &&!a.isFallFlying()&&!a.isInvulnerable()&&!t.isInvulnerable()&&t.isPickable()&&t.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE)==1D
            &&!a.isAlliedTo(t)&&!t.isAlliedTo(a)&&Combat.eligibleBaseDelayedAttack(a,t)&&Combat.ordinaryMovementMob(a)
            &&!StockCastOwnership.blocksAci(a)&&!StockCastOwnership.blocksAci(t)&&!NativeOrigins.changing(a)&&!NativeOrigins.changing(t)
            &&NativeOwnership.confirmedUnowned(a)&&NativeOwnership.confirmedUnowned(t)&&NativeOwnership.singleOwnerLane(a,t,null)
            &&!SerpentLance.summoned(a)&&!SerpentLance.summoned(t)&&w.players().stream().noneMatch(p->p.distanceToSqr(a)<4096D||p.distanceToSqr(t)<4096D)
            &&b!=null&&b.getSkill(ID).orElse(null)==f.i&&!f.i.isTemporarySkill()&&!f.i.isSubInstance()&&!f.i.shouldRemove()&&!f.i.isToggled()
            &&!f.i.isMastered(a)&&f.i.canInteractSkill(a)&&ScopedNuclearProtection.clear(t);
    }
    private static boolean funds(Run f){
        var i=f.i;var a=f.a;var skill=(BlastStepMagic)i.getSkill();var x=TensuraStorages.getExistenceFrom(a);var cap=EnergyHelper.getMaxMagicule(a);
        double gain=a.getAttributeValue(TensuraAttributes.ABILITY_MASTERY_GAIN);
        return x!=null&&!a.hasInfiniteMaterials()&&Double.isFinite(cap)&&cap>0D&&Double.isFinite(x.getMagicule())&&Double.isFinite(x.getAura())
            &&x.getMagicule()>=(3-f.count)*COST+Math.max(1D,cap*.1D)&&Double.isFinite(i.getMastery())&&i.getMastery()>=0D
            &&Double.isFinite(gain)&&gain>=0D&&i.getMastery()+(3-f.count)*gain<i.getMaxMastery()
            &&!i.onCoolDown(0)&&i.canActivateSkill(a,0)&&!skill.isCastingBlocked(i,a)&&skill.isInstantCast(i,a)
            &&skill.getDefaultCastTime()==0&&skill.getCastingTime(i,a)==1&&skill.getMagiculeCost(a,i,0)==COST&&skill.getAuraCost(a,i,0)==0D;
    }
    private static boolean canBegin(Run f){
        return pair(f)&&funds(f)&&f.a.onGround()&&f.t.getHealth()>125F&&
            !FALL.containsKey(f.a.getUUID())&&maps.chain().get(f.a.getUUID())==null&&maps.fall().get(f.a.getUUID())==null
            &&maps.ready().getOrDefault(f.a.getUUID(),Long.MIN_VALUE)<=f.started;
    }
    private static boolean row(Run f,int count,long last){
        return f.chain instanceof Chain c&&maps.chain().get(f.a.getUUID())==f.chain&&c.aci$level()==f.w
            &&c.aci$instance()==f.i&&c.aci$mode()==0&&c.aci$started()==f.started&&c.aci$count()==count&&c.aci$last()==last;
    }
    private static boolean ready(Run f){
        long now=f.w.getGameTime();
        return f.count==0?canBegin(f):PENDING.get(f.a)==f&&!f.revoked&&pair(f)&&funds(f)&&row(f,f.count,f.last)
            &&maps.fall().get(f.a.getUUID())==f.fall&&now-f.last>=GAP&&now-f.started<=WINDOW-(2-f.count)*GAP&&f.moved&&f.air;
    }
    private static boolean slot(Press p){
        var b=TensuraStorages.getAbilityFrom(p.f.a);
        return b!=null&&b.isAbilityInActivePreset(p.key,p.f.i.getSkill(),0);
    }
    private static boolean contact(Run f,Vec3 center,Vec3 dir,int phase){
        if(phase==2)return ExplosionBlasts.inside(f.t,center,SPIN);
        var dr=f.t.getBoundingBox().getCenter().subtract(center);double len=dr.length();
        return len<=CONE+f.t.getBbWidth()*.5D&&(len<=.75D||dr.scale(1D/len).dot(dir.scale(-1D))>=COS);
    }
    private static boolean room(Run f,Vec3 o){
        var b=new AABB(o,o).inflate(5D);
        return loaded(f.w,b)&&f.w.getEntities(f.a,b,e->e!=f.t&&e.isAlive()&&!e.isSpectator()).isEmpty();
    }
    private static Vec3 velocity(Run f,Vec3 dir){
        var v=dir.scale(SPEED);
        return f.a.onGround()&&v.y<LIFT?new Vec3(v.x,Math.max(v.y,0D)+LIFT,v.z):v;
    }
    private static boolean safe(Run f,Vec3 v){
        if(!finite(v)||v.lengthSqr()<.55D||v.lengthSqr()>1.1D)return false;
        var me=f.a.getBoundingBox();var zone=me.minmax(me.move(v.scale(1.1D))).inflate(.03D);
        if(!loaded(f.w,zone)||zone.intersects(f.t.getBoundingBox())
            ||!f.w.getEntities(f.a,zone,e->e!=f.t&&e.isAlive()&&e.isPickable()).isEmpty())return false;
        for(int x=1;x<=4;x++)if(!f.w.noCollision(f.a,me.move(v.scale(x*.25D))))return false;
        return true;
    }
    private static boolean shape(Run f,boolean turn){
        if(!ready(f)||!f.a.hasLineOfSight(f.t)||f.t.getHealth()<=(3-f.count)*25F+50F||!ExplosionBlasts.enemy(f.a,f.t))return false;
        Vec3 o=origin(f),toward=f.t.getBoundingBox().getCenter().subtract(o);
        if(!finite(o)||!finite(toward)||toward.lengthSqr()<.09D||!room(f,o))return false;
        if(turn){f.a.lookAt(Anchor.EYES,f.a.getEyePosition().subtract(toward));f.a.setYHeadRot(f.a.getYRot());}
        Vec3 d=f.a.getLookAngle();
        return contact(f,o,d,1)&&(f.count<2||contact(f,o,d,2))&&safe(f,velocity(f,d));
    }
    private static Run real(Mob a,LivingEntity t,ManasSkillInstance i){
        if(!(a instanceof GoblinEntity g)||!(t instanceof Warden n)||!(a.level() instanceof ServerLevel))return null;
        var old=PENDING.get(a);
        return old==null?new Run(g,n,i):old.t==t&&old.i==i?old:null;
    }
    static boolean prioritized(Mob a){return PENDING.containsKey(a);}
    static boolean candidate(Mob a,ManasSkillInstance i){
        var f=real(a,a.getTarget(),i);return f!=null&&ready(f)&&f.t.getHealth()>(3-f.count)*25F+50F;
    }
    static boolean aim(Mob a,LivingEntity t,ManasSkillInstance i){var f=real(a,t,i);return f!=null&&shape(f,true);}
    public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    public int mode(){return 0;}
    public boolean pressed(){return true;}
    public int castTicks(Mob a,ManasSkillInstance i){return 0;}
    public double range(Mob a,ManasSkillInstance i){return 4.5D;}
    public double priority(){return 76D;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return t==a.getTarget()&&candidate(a,i);}

    static boolean press(Mob a,LivingEntity t,ManasSkillInstance i,int k,BooleanSupplier stock){
        var f=real(a,t,i);var book=SkillAPI.getSkillsFrom(a);
        if(f==null||book==null||!book.getHeldSkills().isEmpty()||INPUT_SCOPE.get()!=null||PENDING.size()>=16&&f.count==0
            ||FALL.size()>=64&&f.count==0||!shape(f,true))return false;
        var p=new Press(f,k);if(!slot(p))return false;
        INPUT_SCOPE.set(p);
        try{
            boolean dispatch=stock.getAsBoolean();
            boolean handled=p.entered&&p.paid&&p.launched&&p.cone&&p.damage==(p.step==3?2:1)&&p.tried==p.damage
                &&p.pushes==p.tried&&p.f.w.getGameTime()==p.now&&f.fall!=null&&f.fall.longValue()==p.now+FALL_TICKS&&maps.fall().get(a.getUUID())==f.fall
                &&(p.step<3?!p.spin&&!p.finished&&row(f,p.step,p.now):p.spin&&p.finished&&maps.chain().get(a.getUUID())==null
                    &&Long.valueOf(p.now+READY_TICKS).equals(maps.ready().get(a.getUUID()))&&i.getCoolDown(0)==1);
            if(!dispatch||!handled||!book.getHeldSkills().isEmpty()){f.revoked=true;return false;}
            f.count=p.step;f.last=p.now;f.prior=a.position();f.air=!a.onGround();f.moved=false;
            if(f.count<3)PENDING.put(a,f);else {PENDING.remove(a,f);Combat.directOutcome(a,t,ID,true);}
            return true;
        }catch(Denied ex){f.revoked=true;return false;}
        finally{INPUT_SCOPE.remove();}
    }
    public static void input(LivingEntity a,ManasSkillInstance i,int k,int m,Runnable stock){
        var p=INPUT_SCOPE.get();
        if(p==null||p.f.a!=a||p.f.i!=i){stock.run();return;}
        if(p.entered||p.key!=k||m!=0||!shape(p.f,false)||!slot(p))throw new Denied();
        p.entered=true;stock.run();
    }
    public static void body(LivingEntity a,ManasSkillInstance i,int k,int m,Runnable stock){
        var p=INPUT_SCOPE.get();
        if(p!=null&&p.f.a==a&&p.f.i==i){if(p.entered&&k==p.key&&m==0)stock.run();return;}
        if(a instanceof Mob mob){var run=PENDING.get(mob);if(run==null)run=FALL.get(mob.getUUID());
            if(run!=null&&run.a==a&&run.i==i&&run.chain!=null&&maps.chain().get(a.getUUID())==run.chain)return;}
        stock.run();
    }
    public static boolean omit(LivingEntity a,ManasSkill s,int m){
        var p=INPUT_SCOPE.get();return p!=null&&p.f.a==a&&p.f.i.getSkill()==s&&m==0&&p.entered;
    }
    public static boolean pay(LivingEntity a,ManasSkillInstance i,int m,BooleanSupplier stock){
        var p=INPUT_SCOPE.get();if(p==null||p.f.a!=a||p.f.i!=i)return stock.getAsBoolean();var f=p.f;
        if(m!=0||p.paid||!p.entered||!shape(f,false)||!slot(p))return true;
        var x=TensuraStorages.getExistenceFrom(a);double before=x.getMagicule(),aura=x.getAura();
        if(stock.getAsBoolean())return true;
        p.paid=x==TensuraStorages.getExistenceFrom(a)&&Math.abs((before-x.getMagicule())-COST)<1e-7&&x.getAura()==aura;
        return !p.paid||!authority(p);
    }
    private static boolean authority(Press p){
        return !p.f.revoked&&pair(p.f)&&slot(p)&&p.now==p.f.w.getGameTime()&&p.f.t.getHealth()>0F;
    }
    public static void launch(LivingEntity a,Vec3 dir,NightmareExplosionMagicConfig.BlastStep cfg,Runnable stock){
        var p=INPUT_SCOPE.get();if(p==null||p.f.a!=a){stock.run();return;}var f=p.f;
        if(!p.paid||p.launched||!authority(p)||!profile(cfg)||!same(dir,a.getLookAngle()))throw new Denied();
        if(p.step==1)f.chain=maps.chain().get(a.getUUID());
        if(!row(f,p.step,p.now))throw new Denied();
        p.base=origin(f);p.dir=dir;p.impulse=velocity(f,dir);
        if(!safe(f,p.impulse)||!room(f,p.base)||!contact(f,p.base,dir,1)||p.step==3&&!contact(f,p.base,dir,2))throw new Denied();
        stock.run();
        p.launched=same(a.getDeltaMovement(),p.impulse)&&a.fallDistance==0F&&a.hasImpulse&&a.hurtMarked;
        f.fall=maps.fall().get(a.getUUID());
        if(f.fall!=null&&f.fall.longValue()==p.now+FALL_TICKS)FALL.put(a.getUUID(),f);
        if(!p.launched||!authority(p)||f.fall==null||f.fall.longValue()!=p.now+FALL_TICKS)throw new Denied();
    }
    private static boolean source(Press p,DamageSource d){
        return d!=null&&d.getEntity()==p.f.a&&d.getDirectEntity()==p.f.a&&d.is(NightmareDamageTypes.BLAST)
            &&d instanceof TensuraDamageSource s&&s.tensura$getAbilityInstance()==p.f.i&&s.tensura$getAbilityMode()==0
            &&s.tensura$getMagiculeCost()==COST&&s.tensura$getAuraCost()==0D;
    }
    private static boolean effect(Press p){
        return p.launched&&authority(p)&&row(p.f,p.step,p.now)&&room(p.f,p.base)&&same(p.base,origin(p.f))
            &&contact(p.f,p.base,p.dir,p.zone)&&ExplosionBlasts.enemy(p.f.a,p.f.t);
    }
    public static void area(ServerLevel w,LivingEntity a,float n,DamageSource d,NightmareExplosionMagicConfig.BlastStep cfg,int zone,Runnable stock){
        var p=INPUT_SCOPE.get();if(p==null||p.f.a!=a){stock.run();return;}var f=p.f;
        if(w!=f.w||p.zone!=0||!profile(cfg)||!source(p,d)||zone==1&&(p.cone||n!=25F)
            ||zone==2&&(!p.cone||p.spin||p.step!=3||n!=50F||p.raw!=d))throw new Denied();
        p.zone=zone;p.raw=d;
        try{if(!effect(p))throw new Denied();stock.run();if(zone==1)p.cone=true;else p.spin=true;}
        finally{p.zone=0;}
    }
    public static boolean hit(LivingEntity t,DamageSource d,float n,BooleanSupplier stock){
        var p=INPUT_SCOPE.get();if(p==null||p.zone==0||p.raw!=d)return stock.getAsBoolean();var f=p.f;
        if(t!=f.t||p.tried!=p.zone-1||n!=(p.zone==1?25F:50F)||t.getHealth()<=n||!effect(p))return false;
        p.tried++;int old=t.invulnerableTime;boolean ok=false;
        try{ok=ScopedNativePegasusContactFrame.externalNonlethal(t,d,f.a,n,()->effect(p)&&source(p,d),stock);if(ok)p.damage++;return ok;}
        finally{if(!ok&&exact(f.w,t)&&t.invulnerableTime==0)t.invulnerableTime=old;}
    }
    public static void push(LivingEntity t,Vec3 center,double force,Runnable stock){
        var p=INPUT_SCOPE.get();if(p==null||p.zone==0||!same(center,p.base)){stock.run();return;}var f=p.f;
        if(t==f.t&&p.pushes==p.zone-1&&p.tried==p.zone&&force==(p.zone==1?.6D:.9D)&&effect(p)
            &&t.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE)==1D){p.pushes++;stock.run();}
    }
    public static void finish(UUID id,Object chain,Runnable stock){
        var p=INPUT_SCOPE.get();if(p==null||!p.f.a.getUUID().equals(id)){stock.run();return;}
        if(p.step!=3||!p.cone||!p.spin||p.zone!=0||chain!=p.f.chain||!row(p.f,3,p.now))throw new Denied();
        stock.run();p.finished=true;
    }
    public static boolean blocked(DamageSource d){
        var p=INPUT_SCOPE.get();return p!=null&&p.raw==d&&p.zone!=0&&(!effect(p)||!source(p,d));
    }
    private static boolean safeFall(Run f){
        return f.w.getServer().isSameThread()&&exact(f.w,f.a)&&!Combat.operatorDisabled(f.a)&&NativeOwnership.confirmedUnowned(f.a)
            &&f.fall!=null&&maps.fall().get(f.a.getUUID())==f.fall&&f.w.getGameTime()<=f.fall.longValue();
    }
    public static boolean readFall(LivingEntity a,BooleanSupplier stock){
        var f=FALL.get(a.getUUID());
        return f==null?stock.getAsBoolean():a==f.a&&safeFall(f)&&stock.getAsBoolean();
    }
    private static void retireFall(Run f){
        if(FALL.remove(f.a.getUUID(),f)&&f.fall!=null)maps.fall().remove(f.a.getUUID(),f.fall);
    }
    static void tick(ServerTickEvent.Post e){
        for(var f:List.copyOf(FALL.values()))if(f.w.getServer()==e.getServer()&&!safeFall(f))retireFall(f);
        for(var f:List.copyOf(PENDING.values()))if(f.w.getServer()==e.getServer()){
            long now=f.w.getGameTime();
            if(f.revoked||!pair(f)||!row(f,f.count,f.last)||now-f.started>WINDOW-(2-f.count)*GAP){PENDING.remove(f.a,f);continue;}
            f.moved|=f.a.position().distanceToSqr(f.prior)>.04D;f.air|=!f.a.onGround();
            if(now-f.last>=GAP&&f.moved&&f.air)Combat.continueBlastStep(f.a,f.t,f.i);
        }
    }
    static void leave(EntityLeaveLevelEvent e){
        if(!(e.getEntity().level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        for(var f:List.copyOf(PENDING.values()))if(e.getEntity()==f.a||e.getEntity()==f.t)f.revoked=true;
        var f=FALL.get(e.getEntity().getUUID());if(f!=null&&e.getEntity()==f.a)retireFall(f);
    }
    static void target(LivingChangeTargetEvent e){
        if(e.isCanceled()||!(e.getEntity().level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        for(var f:PENDING.values())if(e.getEntity()==f.a&&e.getNewAboutToBeSetTarget()!=f.t||e.getEntity()==f.t&&e.getNewAboutToBeSetTarget()!=f.a)f.revoked=true;
    }
    static void stop(ServerStoppedEvent e){
        PENDING.values().removeIf(f->f.w.getServer()==e.getServer());
        for(var f:List.copyOf(FALL.values()))if(f.w.getServer()==e.getServer())retireFall(f);
    }
}
