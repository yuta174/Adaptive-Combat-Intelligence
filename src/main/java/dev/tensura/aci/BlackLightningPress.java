package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.skill.extra.BlackLightningSkill;
import io.github.manasmods.tensura.entity.magic.lightning.BlackLightningBolt;
import io.github.manasmods.tensura.entity.magic.lightning.TensuraLightningBolt;
import io.github.manasmods.tensura.entity.monster.DirewolfEntity;
import io.github.manasmods.tensura.entity.variant.DirewolfVariant;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.ObjectSelectionHelper;
import java.util.*;
import java.util.function.*;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;

public final class BlackLightningPress {
    static final ResourceLocation ID=ResourceLocation.parse("tensura:black_lightning");
    private static final double RANGE=24, NATIVE_RAY=60;
    private static final int LIFE=26, LIVE_LIMIT=32;
    private static final ThreadLocal<Cast> ACTIVE=new ThreadLocal<>();
    // Keys and expiration ticks only: no value can keep an unloaded level alive.
    private static final Map<ServerLevel,Map<UUID,Long>> LEASES=new WeakHashMap<>();
    private static final StandardCast.Profile ADAPTER=new StandardCast.Profile(AciApi.Role.DAMAGE,0,72,false,false,
        (actor,skill)->RANGE,(actor,skill,range)->ray(actor),BlackLightningPress::eligible,target->null,true);
    private record Tuning(double mp,double ap,float radius,float primary,float secondary,int cooldown){}
    private static final class Cast {
        final Combat.FieldInput input; final int key; final Tuning tuning; final ServerLevel level;
        boolean storing,dispatching,entered,debitTried,debited,selected,insertionTried,inserted;
        Cast(Combat.FieldInput input,int key,Tuning tuning,ServerLevel level){
            this.input=input;this.key=key;this.tuning=tuning;this.level=level;
        }
    }
    public static final class Mark {
        final Combat.FieldInput input; final Tuning tuning; final ServerLevel level; final Vec3 origin; final long born;
        boolean armed,hitting,hurting,attempted,observed;
        Mark(Cast c,Vec3 origin){input=c.input;tuning=c.tuning;level=c.level;this.origin=origin;born=level.getGameTime();}
    }
    public interface Carrier {
        Mark aci$blackLightningMark();
        void aci$blackLightningMark(Mark mark);
        boolean aci$blackLightningOrphan();
    }
    private static final class Declined extends RuntimeException {
        Declined(){super(null,null,false,false);}
    }
    static AciApi.Adapter adapter(ManasSkillInstance skill){return exact(skill)?ADAPTER:null;}
    static boolean tracked(AciApi.Adapter a){return a==ADAPTER;}
    // Discovery scans learned instances again after insertion. Never grant a variant's skill.
    static boolean wolfCandidate(Mob actor, ManasSkillInstance skill) {
        return Settings.tempestStarLightning && ID.equals(skill.getSkillId())
            && actor.getClass() == DirewolfEntity.class && wildStar((DirewolfEntity) actor);
    }

    private static boolean wildStar(DirewolfEntity wolf) {
        return wolf.isStar() && wolf.getVariant() == DirewolfVariant.TEMPEST_STAR_WOLF
            && !wolf.isBaby() && !wolf.isVehicle() && !wolf.isPassenger()
            && Combat.owner(wolf) == null;
    }

    static boolean enabled(Mob actor, ManasSkillInstance skill) {
        if (Settings.tempestStarLightning && actor instanceof DirewolfEntity)
            return wolfCandidate(actor, skill);
        return Settings.legacyNativeAdapters && Settings.blackLightning;
    }

    private static boolean exact(ManasSkillInstance skill){
        return NativeOwnership.matched()&&ScopedFields.baseVersion()&&ID.equals(skill.getSkillId())
            &&skill.getSkill().getClass()==BlackLightningSkill.class&&skill.getModes()==5;
    }
    private static Tuning tuning(Mob actor,ManasSkillInstance skill){
        var c=BlackLightningSkill.CONFIG;
        if(c==null)return null;
        double mp=c.magiculeCost,ap=((BlackLightningSkill)skill.getSkill()).getAuraCost(actor,skill,0);
        if(!Double.isFinite(mp)||mp<=0||mp>10_000||!Double.isFinite(ap)||ap<0||ap>10_000
            ||!Float.isFinite(c.defaultRange)||c.defaultRange<=0||c.defaultRange>8
            ||!Float.isFinite(c.defaultLightningDamage)||c.defaultLightningDamage<=0||c.defaultLightningDamage>100
            ||!Float.isFinite(c.defaultMagicDamage)||c.defaultMagicDamage<=0||c.defaultMagicDamage>100
            ||c.defaultCooldown<1||c.defaultCooldown>600)return null;
        return new Tuning(mp,ap,c.defaultRange,c.defaultLightningDamage,c.defaultMagicDamage,c.defaultCooldown);
    }
    private static LivingEntity ray(LivingEntity actor){return ObjectSelectionHelper.getTargetingEntity(actor,NATIVE_RAY,false,false);}
    private static boolean dry(ServerLevel level,BlockPos pos){return level.hasChunkAt(pos)&&level.getFluidState(pos).isEmpty();}
    private static boolean authority(ServerLevel level,Combat.FieldInput input){
        var actor=input.actor();var target=input.target();var skill=input.skill();
        if(!level.getServer().isSameThread()||!enabled(actor,skill)||!exact(skill)||actor.level()!=level||target.level()!=level
            ||level.getEntity(actor.getUUID())!=actor||level.getEntity(target.getUUID())!=target
            ||!Objects.equals(input.owner(),Combat.owner(actor))||!Combat.ordinaryMovementMob(actor)
            ||!Combat.eligibleBaseDelayedAttack(actor,target)||!skill.canInteractSkill(actor)||skill.shouldRemove()
            ||actor.isShiftKeyDown()||actor.isPassenger()||actor.isInWaterOrBubble()||target.isInWaterOrBubble()
            ||!dry(level,target.blockPosition())
            ||NightmaresOgres.matches(actor)&&!NightmaresOgres.ownsSkillLane(ID))return false;
        // Also checked on marked bolt ticks and at impact. Never switch recipients.
        if (Settings.tempestStarLightning && actor instanceof DirewolfEntity
                && (!(target instanceof Mob) || !Combat.stillTargets(actor,target))) return false;
        // A disconnected/dead owner is not equivalent to an unowned mob.
        if(input.owner()!=null&&!(level.getEntity(input.owner()) instanceof LivingEntity owner&&owner.isAlive()&&!owner.isRemoved()))return false;
        var s=SkillAPI.getSkillsFrom(actor);
        return s!=null&&s.getSkill(ID).orElse(null)==skill&&NativeOwnership.singleOwnerLane(input);
    }
    private static boolean eligible(Mob actor,LivingEntity target,ManasSkillInstance skill){
        return target!=null&&actor.level() instanceof ServerLevel level
            &&authority(level,new Combat.FieldInput(actor,target,skill,Combat.owner(actor)))
            &&actor.distanceToSqr(target)<=RANGE*RANGE&&tuning(actor,skill)!=null;
    }
    private static Map<UUID,Long> leases(ServerLevel level){
        var leases=LEASES.computeIfAbsent(level,ignored->new HashMap<>());
        long now=level.getGameTime();
        leases.values().removeIf(end->end<=now||end-now>LIFE);
        return leases;
    }
    static boolean press(Mob actor,LivingEntity target,ManasSkillInstance skill,int key,BooleanSupplier nativePress){
        if(ACTIVE.get()!=null||!eligible(actor,target,skill)||!(actor.level() instanceof ServerLevel level))return false;
        var input=Combat.activeBlackLightning(actor,target,skill,key);var tuning=tuning(actor,skill);
        if(input==null||tuning==null)return false;
        var leases=leases(level);
        if(leases.size()>=LIVE_LIMIT||leases.containsKey(actor.getUUID()))return false;
        var c=new Cast(input,key,tuning,level);ACTIVE.set(c);
        try{nativePress.getAsBoolean();return c.inserted;}
        catch(Declined ignored){return false;}
        finally{ACTIVE.remove();}
    }
    private static Cast scope(LivingEntity actor){var c=ACTIVE.get();return c!=null&&c.input.actor()==actor?c:null;}
    public static boolean scoped(LivingEntity actor){return scope(actor)!=null;}
    private static boolean live(Cast c,ManasSkillInstance skill,int key,int mode){
        var actor=c.input.actor();var target=c.input.target();
        return c.input.skill()==skill&&c.key==key&&mode==0&&authority(c.level,c.input)
            &&actor.distanceToSqr(target)<=RANGE*RANGE
            &&c.tuning.equals(tuning(actor,skill))&&Combat.activeBlackLightning(actor,target,skill,key)!=null;
    }
    public static boolean storageCall(LivingEntity actor,ManasSkillInstance skill,int key,int mode,BooleanSupplier original){
        var c=scope(actor);
        if(c==null)return original.getAsBoolean();
        if(c.storing||c.input.skill()!=skill||c.key!=key||mode!=0)return false;
        c.storing=true;
        try{return original.getAsBoolean();}
        finally{c.storing=false;}
    }
    public static void nativeDispatch(LivingEntity actor,ManasSkillInstance skill,int key,int mode,Runnable original){
        var c=scope(actor);if(c==null){original.run();return;}
        if(!c.storing||c.dispatching||!live(c,skill,key,mode))return;
        c.dispatching=true;
        try{original.run();}finally{c.dispatching=false;}
    }
    public static boolean claim(LivingEntity actor,ManasSkillInstance skill,int key,int mode){
        var c=scope(actor);if(c==null)return true;
        if(!c.dispatching||c.entered||skill.onCoolDown(mode)||!live(c,skill,key,mode))return false;
        c.entered=true;return true;
    }
    public static boolean debit(LivingEntity actor,ManasSkillInstance skill,int key,int mode,BooleanSupplier original){
        var c=scope(actor);if(c==null)return original.getAsBoolean();
        if(!c.entered||c.debitTried||!live(c,skill,key,mode)||ray(actor)!=c.input.target())return true;
        c.debitTried=true;var exhausted=original.getAsBoolean();c.debited=!exhausted;return exhausted;
    }
    public static LivingEntity select(LivingEntity actor,ManasSkillInstance skill,int key,int mode,double range,
                                      boolean first,boolean second,Supplier<LivingEntity> original){
        var c=scope(actor);if(c==null)return original.get();
        if(!c.debited||c.selected||range!=NATIVE_RAY||first||second||!live(c,skill,key,mode))throw new Declined();
        var selected=original.get();
        if(selected!=c.input.target()||!live(c,skill,key,mode))throw new Declined();
        c.selected=true;return selected;
    }
    private static boolean shape(TensuraLightningBolt bolt,Mark m){
        var t=m.tuning;
        return bolt.getClass()==BlackLightningBolt.class&&bolt.level()==m.level&&bolt.getOwner()==m.input.actor()
            &&bolt.getMode()==0&&bolt.getSkill()==m.input.skill()&&bolt.position().equals(m.origin)
            &&bolt.getRadius()==t.radius&&bolt.getTensuraDamage()==t.primary&&bolt.getSecondaryDamage()==t.secondary
            &&bolt.getMpCost()==t.mp&&bolt.getApCost()==t.ap&&bolt.getAdditionalVisual()==5
            &&!bolt.isInWaterOrBubble()&&!bolt.isElementalAttack()&&bolt.getElement()==null
            &&dry(m.level,bolt.blockPosition());
    }
    public static boolean spawn(Level level,Entity entity,LivingEntity actor,ManasSkillInstance skill,int key,int mode,BooleanSupplier add){
        var c=scope(actor);if(c==null)return add.getAsBoolean();
        if(c.insertionTried||!c.selected||c.level!=level||!live(c,skill,key,mode)||skill.getCoolDown(0)!=c.tuning.cooldown
            ||!(entity instanceof BlackLightningBolt bolt))return false;
        c.insertionTried=true;
        var mark=new Mark(c,c.input.target().position());
        if(!shape(bolt,mark)||ray(actor)!=c.input.target())return false;
        var leases=leases(c.level);
        if(leases.size()>=LIVE_LIMIT||leases.putIfAbsent(actor.getUUID(),mark.born+LIFE)!=null)return false;
        ((Carrier)bolt).aci$blackLightningMark(mark);
        try{
            if(!add.getAsBoolean()||c.level.getEntity(bolt.getUUID())!=bolt||!shape(bolt,mark)||!live(c,skill,key,mode))return false;
            mark.armed=true;c.inserted=true;return true;
        }finally{
            if(!mark.armed){leases.remove(actor.getUUID(),mark.born+LIFE);bolt.discard();}
        }
    }
    public static boolean cue(LivingEntity actor){var c=scope(actor);return c==null||c.inserted;}
    private static Mark mark(TensuraLightningBolt bolt){return ((Carrier)bolt).aci$blackLightningMark();}
    public static boolean marked(TensuraLightningBolt bolt){
        return mark(bolt)!=null||((Carrier)bolt).aci$blackLightningOrphan();
    }
    public static boolean skipTick(TensuraLightningBolt bolt,int nativeLife){
        var m=mark(bolt);
        if(m==null){
            if(!marked(bolt))return false;
            bolt.discard();return true;
        }
        if(!m.armed)return true;
        long age=m.level.getGameTime()-m.born;
        if(nativeLife<=2){
            if(!m.observed&&m.attempted&&recipient(bolt,m.input.target()))
                Combat.blackLightningOutcome(m.input.actor(),m.input.target(),m.input.skill(),false);
            bolt.discard();return true;
        }
        if(age<0||age>=LIFE||bolt.isRemoved()||!shape(bolt,m)||!authority(m.level,m.input)
            ||!m.tuning.equals(tuning(m.input.actor(),m.input.skill()))){
            bolt.discard();return true;
        }
        // Visual-only blocks vanilla hits and fire. Stopping before life=2 also blocks rod,
        // copper and strike game events, which ignore that flag.
        bolt.setVisualOnly(true);
        return false;
    }
    private static boolean recipient(TensuraLightningBolt bolt,Entity target){
        var m=mark(bolt);
        return m!=null&&m.armed&&!bolt.isRemoved()&&target==m.input.target()
            &&target.distanceToSqr(bolt)<m.tuning.radius*m.tuning.radius
            &&m.input.actor().distanceToSqr(target)<=RANGE*RANGE&&shape(bolt,m)&&authority(m.level,m.input)
            &&m.tuning.equals(tuning(m.input.actor(),m.input.skill()));
    }
    public static <T extends LivingEntity> List<T> recipients(TensuraLightningBolt bolt,Class<T> type,AABB box,Predicate<? super T> nativeTest){
        var m=mark(bolt);
        if(m==null||!type.isInstance(m.input.target()))return List.of();
        T target=type.cast(m.input.target());
        return box.intersects(target.getBoundingBox())&&recipient(bolt,target)&&nativeTest.test(target)?List.of(target):List.of();
    }
    public static boolean impactCue(TensuraLightningBolt bolt,int life){
        if(!marked(bolt))return true;
        var m=mark(bolt);
        return life==19&&m!=null&&recipient(bolt,m.input.target());
    }
    public static boolean damage(TensuraLightningBolt bolt,Entity target,BooleanSupplier original){
        if(!marked(bolt))return original.getAsBoolean();
        var m=mark(bolt);
        if(m==null||m.hitting||!recipient(bolt,target))return false;
        m.hitting=true;
        try{return original.getAsBoolean();}
        finally{m.hitting=false;}
    }
    public static boolean allowHurt(Entity target,DamageSource source){
        if(!(source.getDirectEntity() instanceof TensuraLightningBolt bolt)||!marked(bolt))return true;
        var m=mark(bolt);
        return m!=null&&m.hitting&&!m.hurting&&source.getEntity()==m.input.actor()&&recipient(bolt,target);
    }
    private static double spirit(LivingEntity target){
        var x=TensuraStorages.getExistenceFrom(target);
        return x==null?0:x.getSpiritualHealth();
    }
    public static boolean hurt(Entity target,DamageSource source,BooleanSupplier original){
        if(!(source.getDirectEntity() instanceof TensuraLightningBolt bolt)||!marked(bolt))return original.getAsBoolean();
        if(!allowHurt(target,source))return false;
        var m=mark(bolt);var living=m.input.target();
        float health=living.getHealth(),absorption=living.getAbsorptionAmount();double spirit=spirit(living);
        m.hurting=true;m.attempted=true;
        boolean result;
        try{result=original.getAsBoolean();}finally{m.hurting=false;}
        if(!m.observed&&(living.getHealth()<health||living.getAbsorptionAmount()<absorption||spirit(living)<spirit||!living.isAlive())){
            m.observed=true;
            Combat.blackLightningOutcome(m.input.actor(),living,m.input.skill(),true);
        }
        return result;
    }
    private BlackLightningPress(){}
}
