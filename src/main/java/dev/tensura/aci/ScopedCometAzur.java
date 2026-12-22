package dev.tensura.aci;

import com.github.hvnbael.trnightmare.ability.magic.grimoire.Grimoire;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmareGrimoireMagicConfig;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.ability.magic.Magic;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.damage.TensuraDamageTypes;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.EnergyHelper;
import java.util.*;
import java.util.function.*;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;

/** Real held native Grimoire channel. No synthetic beam, mastery, cooldown or resource change. */
public enum ScopedCometAzur implements AciApi.Adapter {
    INPUT;
    public static final String TYPE="com.github.hvnbael.trnightmare.ability.magic.grimoire.GrimoireSpells$CometAzur";
    public static final String SPELLS="com.github.hvnbael.trnightmare.ability.magic.grimoire.GrimoireSpells";
    private static final ResourceLocation ID=ResourceLocation.parse("trnightmare:comet_azur");
    private static final int WINDUP=40,OPEN=41,LAST=60,PULSE=4;
    private static final double START_COST=30000,PULSE_COST=3000,RANGE=48,WIDTH=1.2;
    public interface Woven {}
    private static final class Profile {
        static final boolean MATCH=OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11);
    }
    private static final class Flow {
        final Mob a,foe;final ServerLevel world;final ManasSkillInstance i;
        final int key;final long start;
        int last=-1; boolean opened,closed,revoked;
        MobEffectInstance slow;
        Flow(Mob a,Mob t,ManasSkillInstance i,int key){
            this.a=a;foe=t;this.i=i;this.key=key;world=(ServerLevel)a.level();start=world.getGameTime();
        }
    }
    private static final class Pulse {
        final Flow f; final int clock;
        boolean entered,attempted,paid,firing,selected,struck,beam,slowed;
        DamageSource source;
        Pulse(Flow f,int clock){this.f=f;this.clock=clock;}
    }
    private static final class Declined extends RuntimeException { Declined(){super(null,null,false,false);} }
    private static final Map<Mob,Flow> FLOWS=new WeakHashMap<>();
    private static final Map<Mob,Long> NEXT=new WeakHashMap<>();
    private static final ThreadLocal<Pulse> ACTIVE=new ThreadLocal<>();

    static boolean matches(ManasSkillInstance i){
        return Settings.enabled&&Settings.verifiedDefaults&&Settings.nightmaresMagic
            &&Settings.grimoireCometAzur&&!Settings.legacyNativeAdapters&&Profile.MATCH
            &&VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()&&i!=null&&ID.equals(i.getSkillId())
            &&i.getModes()==1&&i.getSkill() instanceof Woven&&i.getSkill().getClass().getName().equals(TYPE);
    }
    private static boolean numbers(Mob a,ManasSkillInstance i){
        if(!(i.getSkill() instanceof Magic nativeMagic))return false;
        var c=NightmareGrimoireMagicConfig.get().CometAzur;
        return c!=null&&c.castTicks==WINDUP&&c.magiculeCost==START_COST&&c.cooldown==45
            &&c.magiculePerSecond==15000D&&c.maxBeamTicks==200&&c.pulseTicks==PULSE
            &&c.range==RANGE&&c.width==WIDTH&&c.damagePerPulse==110F
            &&nativeMagic.getCastingTime(i,a)==WINDUP
            &&nativeMagic.getMagiculeCost(a,i,0)==START_COST&&nativeMagic.getAuraCost(a,i,0)==0;
    }
    private static boolean learned(Mob a,ManasSkillInstance i){
        var storage=SkillAPI.getSkillsFrom(a);
        return storage!=null&&storage.getSkill(ID).orElse(null)==i&&!i.shouldRemove();
    }
    private static boolean live(Mob a,Mob t,ManasSkillInstance i){
        return matches(i)&&a.getClass()==GoblinEntity.class&&t.getClass()==Zombie.class
            &&a.level() instanceof ServerLevel w&&w.getServer().isSameThread()&&t.level()==w
            &&w.getEntity(a.getUUID())==a&&w.getEntity(t.getUUID())==t&&a.isAlive()&&t.isAlive()
            &&!a.isRemoved()&&!t.isRemoved()&&!a.isBaby()&&!t.isBaby()&&!a.isNoAi()&&!t.isNoAi()
            &&!a.isPassenger()&&!a.isVehicle()&&!t.isPassenger()&&!t.isVehicle()&&!a.isSleeping()
            &&!a.isUsingItem()&&!a.isShiftKeyDown()&&!a.isInLiquid()&&!t.isInLiquid()&&!t.isInvulnerable()&&t.isPickable()
            &&a.getTarget()==t&&t.getTarget()==a&&Combat.eligibleBaseDelayedAttack(a,t)&&a.hasLineOfSight(t)
            &&!StockCastOwnership.blocksAci(a)&&!NativeOrigins.changing(a)&&!NativeOrigins.changing(t)
            &&NativeOwnership.confirmedUnowned(a)&&NativeOwnership.confirmedUnowned(t)&&NativeOwnership.singleOwnerLane(a,t,null)
            &&!Grimoire.isThrall(a)&&!Grimoire.isThrall(t)&&!SerpentLance.summoned(a)&&!SerpentLance.summoned(t)
            &&w.getNearestPlayer(a,64)==null&&w.getNearestPlayer(t,64)==null&&a.distanceToSqr(t)>=16
            &&a.distanceToSqr(t)<=44*44&&!i.isSubInstance()&&!i.isTemporarySkill()&&!i.isToggled()
            &&i.getMastery()>=0&&!i.isMastered(a)&&!i.onCoolDown(0)&&i.canInteractSkill(a)&&i.canActivateSkill(a,0)
            &&learned(a,i)&&numbers(a,i);
    }
    private static boolean budget(Mob a,double due){
        var x=TensuraStorages.getExistenceFrom(a);double max=EnergyHelper.getMaxMagicule(a);
        return x!=null&&Double.isFinite(max)&&max>0&&Double.isFinite(x.getMagicule())&&Double.isFinite(x.getAura())
            &&x.getAura()>=0&&x.getMagicule()>=due+Math.max(1D,max*.1);
    }
    private static Vec3 ownOrigin(Mob a){return a.getEyePosition().add(a.getLookAngle().scale(.7)).add(0,-.25,0);}
    private static boolean sight(Mob a,Mob t,Vec3 from,Vec3 to){
        if(!(a.level() instanceof ServerLevel w))return false;
        var b=new AABB(from,to).inflate(2D);
        if(!w.getWorldBorder().isWithinBounds(b)||!DirectVoiceCannon.loaded(w,
                new Vec3(b.minX,b.minY,b.minZ),new Vec3(b.maxX,b.maxY,b.maxZ)))return false;
        var impact=t.getBoundingBox().inflate(.1).clip(from,to);
        return impact.isPresent()&&DirectVoiceCannon.clear(w,a,from,impact.get());
    }
    private static boolean canAim(Mob a,Mob t){
        Vec3 p=a.getEyePosition(),d=t.getBoundingBox().getCenter().subtract(p).normalize(),o=p.add(d.scale(.7)).add(0,-.25,0);
        return sight(a,t,o,p.add(d.scale(RANGE)));
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        if(!(a.getTarget() instanceof Mob t)||!live(a,t,i)||!canAim(a,t))return false;
        var f=FLOWS.get(a);
        return f!=null?f.i==i&&f.foe==t&&!f.closed&&!f.revoked
            :a.level().getGameTime()>=NEXT.getOrDefault(a,0L)&&!a.hasEffect(MobEffects.MOVEMENT_SLOWDOWN)
             &&budget(a,START_COST+5*PULSE_COST);
    }
    static boolean aim(Mob a,LivingEntity t,ManasSkillInstance i){
        if(t==null||a.getTarget()!=t||!candidate(a,i))return false;
        a.lookAt(Anchor.EYES,t.getBoundingBox().getCenter());a.setYHeadRot(a.getYRot());
        return sight(a,(Mob)t,ownOrigin(a),a.getEyePosition().add(a.getLookAngle().scale(RANGE)));
    }
    public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    public int mode(){return 0;}
    public double priority(){return 62;}
    public double range(Mob a,ManasSkillInstance i){return 44;}
    public int castTicks(Mob a,ManasSkillInstance i){return WINDUP;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return a.getTarget()==t&&candidate(a,i);}

    private static boolean slotted(Flow f){
        var slots=TensuraStorages.getAbilityFrom(f.a);
        return slots!=null&&slots.isAbilityInActivePreset(f.key,f.i.getSkill(),0);
    }
    private static boolean current(Flow f){
        long age=f.world.getGameTime()-f.start;
        var slow=f.a.getEffect(MobEffects.MOVEMENT_SLOWDOWN);
        return age>=0&&age<=LAST+2&&!f.revoked&&!f.closed&&FLOWS.get(f.a)==f&&slotted(f)
            &&live(f.a,f.foe,f.i)&&(slow==null||slow==f.slow&&slow.getAmplifier()==3&&slow.getDuration()<=8);
    }
    static boolean held(Mob a,LivingEntity t,ManasSkillInstance i,int key,int clock,BooleanSupplier original){
        if(ACTIVE.get()!=null||!(t instanceof Mob foe)||clock<0||clock>LAST||!aim(a,t,i))return false;
        var f=FLOWS.get(a);
        if(f==null){
            if(clock!=0)return false;
            f=new Flow(a,foe,i,key);FLOWS.put(a,f);
        }
        if(f.foe!=foe||f.i!=i||f.key!=key||clock!=f.last+1||!current(f))return false;
        f.last=clock;
        var p=new Pulse(f,clock);
        ACTIVE.set(p);
        try{
            boolean keep=original.getAsBoolean();
            if(clock==OPEN&&!f.opened||pulse(clock)&&(!p.paid||!p.beam))return false;
            return keep&&clock<LAST&&!f.revoked;
        }catch(Declined stop){return false;}
        finally{ACTIVE.remove();}
    }
    /** Release does not apply a spell; in this pinned provider it only sets its native cooldown. */
    static boolean finish(Mob a,ManasSkillInstance i,int key,int clock,Runnable release){
        var f=FLOWS.remove(a);
        if(f==null||f.closed||f.i!=i||f.key!=key)return false;
        f.closed=true;
        if(f.opened&&clock>OPEN&&a.level()==f.world&&a.isAlive()&&f.world.getEntity(a.getUUID())==a
            &&f.world.getServer().isSameThread()&&learned(a,i)&&slotted(f)
            &&!StockCastOwnership.blocksAci(a)&&NativeOwnership.confirmedUnowned(a)
            &&i.getSkill() instanceof Woven&&numbers(a,i)&&!i.onCoolDown(0))release.run();
        return true;
    }
    static void abandon(LivingEntity a){
        if(a instanceof Mob m){var f=FLOWS.remove(m);if(f!=null)f.closed=true;}
    }
    static void target(LivingChangeTargetEvent e){
        if(e.isCanceled())return;
        for(var f:FLOWS.values())if(e.getEntity()==f.a&&e.getNewAboutToBeSetTarget()!=f.foe
            ||e.getEntity()==f.foe&&e.getNewAboutToBeSetTarget()!=f.a)f.revoked=true;
    }
    static void leave(EntityLeaveLevelEvent e){
        for(var f:FLOWS.values())if(e.getEntity()==f.a||e.getEntity()==f.foe)f.revoked=true;
        abandon(e.getEntity() instanceof LivingEntity living?living:null);
    }
    static void stopped(net.neoforged.neoforge.event.server.ServerStoppedEvent e){
        FLOWS.entrySet().removeIf(x->x.getValue().world.getServer()==e.getServer());
        NEXT.keySet().removeIf(x->x.level() instanceof ServerLevel w&&w.getServer()==e.getServer());
    }
    private static Pulse active(LivingEntity a){
        var p=ACTIVE.get();return p!=null&&p.f.a==a?p:null;
    }
    private static boolean pulse(int clock){return clock>OPEN&&(clock-WINDUP)%PULSE==0;}
    public static boolean entry(LivingEntity a,ManasSkillInstance i,int clock,int mode,BooleanSupplier original){
        var p=active(a);if(p==null)return original.getAsBoolean();
        if(p.entered||p.f.i!=i||p.clock!=clock||mode!=0||!current(p.f))return false;
        p.entered=true;return original.getAsBoolean();
    }
    private static boolean take(Pulse p,double due,BooleanSupplier original){
        if(!p.entered||p.attempted||!current(p.f)||!budget(p.f.a,due))return true;
        p.attempted=true;
        var a=p.f.a;var x=TensuraStorages.getExistenceFrom(a);double mp=x.getMagicule(),ap=x.getAura();
        if(original.getAsBoolean())return true;
        p.paid=TensuraStorages.getExistenceFrom(a)==x&&Math.abs(mp-x.getMagicule()-due)<1e-6&&x.getAura()==ap;
        return !p.paid;
    }
    public static boolean open(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier original){
        var p=active(a);if(p==null)return original.getAsBoolean();
        if(p.clock!=OPEN||p.f.i!=i||mode!=0||p.f.opened||!budget(p.f.a,START_COST+5*PULSE_COST))return true;
        if(!p.attempted)NEXT.put(p.f.a,p.f.world.getGameTime()+120);
        boolean rejected=take(p,START_COST,original);
        p.f.opened=!rejected;
        return rejected;
    }
    public static boolean upkeep(LivingEntity a,double ap,double mp,BooleanSupplier original){
        var p=active(a);if(p==null)return original.getAsBoolean();
        if(!p.f.opened||!pulse(p.clock)||ap!=0D||mp!=PULSE_COST
            ||!sight(p.f.a,p.f.foe,ownOrigin(p.f.a),p.f.a.getEyePosition().add(p.f.a.getLookAngle().scale(RANGE))))return true;
        return take(p,mp,original);
    }
    private static boolean source(Pulse p,DamageSource s){
        return s!=null&&s.getEntity()==p.f.a&&s.is(TensuraDamageTypes.MAGIC_GENERIC)
            &&s instanceof TensuraDamageSource source&&source.tensura$getAbilityInstance()==p.f.i&&source.tensura$getAbilityMode()==0;
    }
    public static void beam(ServerLevel w,LivingEntity a,Vec3 from,Vec3 to,double width,boolean pierce,
                            DamageSource d,float damage,Runnable original){
        var p=active(a);if(p==null){original.run();return;}
        if(!p.paid||!pulse(p.clock)||p.beam||p.firing||w!=p.f.world||!from.equals(ownOrigin(p.f.a))||to.distanceToSqr(from)>49*49
            ||width!=WIDTH||!pierce||damage!=110F||!source(p,d)||!current(p.f)||!sight(p.f.a,p.f.foe,from,to))throw new Declined();
        p.firing=true;p.source=d;
        try{original.run();p.beam=p.selected;}
        finally{p.firing=false;p.source=null;}
    }
    public static <T extends Entity> List<T> select(ServerLevel w,Class<T> actorType,Predicate<? super T> filter,
                       LivingEntity caster,DamageSource source,Function<Predicate<? super T>,List<T>> original){
        var p=ACTIVE.get();
        if(p==null||!p.firing||caster!=p.f.a||source!=p.source)return original.apply(filter);
        if(p.selected||w!=p.f.world||!actorType.isInstance(p.f.foe)||!current(p.f))return List.of();
        p.selected=true;
        return original.apply(e->e==p.f.foe&&filter.test(e));
    }
    public static void strike(LivingEntity t,DamageSource d,float damage,Runnable original){
        var p=ACTIVE.get();
        if(p==null||!p.firing||d!=p.source){original.run();return;}
        if(!p.selected||p.struck||t!=p.f.foe||damage!=110F||!source(p,d)||!current(p.f))return;
        p.struck=true;original.run();
    }
    public static boolean slow(LivingEntity a,MobEffectInstance status,BooleanSupplier original){
        var p=active(a);if(p==null)return original.getAsBoolean();
        if(!p.beam||p.slowed||!current(p.f)||!status.is(MobEffects.MOVEMENT_SLOWDOWN)
            ||status.getAmplifier()!=3||status.getDuration()!=8)return false;
        p.slowed=true;
        boolean result=original.getAsBoolean();
        if(result){
            var installed=a.getEffect(MobEffects.MOVEMENT_SLOWDOWN);
            if(installed==status||installed==p.f.slow)p.f.slow=installed;
        }
        return result;
    }
}
