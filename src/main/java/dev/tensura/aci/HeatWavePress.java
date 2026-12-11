package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.EntityEvents.ProjectileHitResult;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.skill.extra.HeatWaveSkill;
import io.github.manasmods.tensura.entity.projectile.magic.HeatSphereProjectile;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.ObjectSelectionHelper;
import java.util.*;
import java.util.function.*;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.*;
import net.minecraft.world.phys.*;

public final class HeatWavePress {
    static final ResourceLocation ID=ResourceLocation.parse("tensura:heat_wave");
    private static final int LIFE=28,CAP=32;
    private static final double RANGE=16;
    private static final ThreadLocal<Cast> ACTIVE=new ThreadLocal<>();
    private static final Map<ServerLevel,Map<UUID,Long>> LEASES=new WeakHashMap<>();
    private static final StandardCast.Profile ADAPTER=new StandardCast.Profile(AciApi.Role.DAMAGE,0,70,false,false,
        (actor,skill)->RANGE,(actor,skill,range)->ray(actor),HeatWavePress::eligible,target->null,true);
    private record Tuning(double mp,double ap,int primary,int burn,int cooldown,int masteredCooldown){}
    private static final class Cast {
        final Combat.FieldInput input; final int key; final Tuning tuning; final ServerLevel level;
        boolean storing,dispatching,entered,debitTried,debited,insertionTried,inserted;
        Cast(Combat.FieldInput input,int key,Tuning tuning,ServerLevel level){
            this.input=input;this.key=key;this.tuning=tuning;this.level=level;
        }
    }
    public static final class Mark {
        final Combat.FieldInput input; final Tuning tuning; final ServerLevel level; final Vec3 origin; final long born;
        boolean armed,ticking,hurting,observed,allowBurn;
        int branch; Entity directTarget;
        Mark(Cast c,Vec3 origin){input=c.input;tuning=c.tuning;level=c.level;this.origin=origin;born=level.getGameTime();}
    }
    public interface Carrier {
        Mark aci$heatMark();
        void aci$heatMark(Mark mark);
        boolean aci$heatOrphan();
    }
    static boolean tracked(AciApi.Adapter a){return a==ADAPTER;}
    static AciApi.Adapter adapter(ManasSkillInstance skill){return exact(skill)?ADAPTER:null;}
    private static boolean exact(ManasSkillInstance skill){
        return NativeOwnership.matched()&&ScopedFields.baseVersion()&&ID.equals(skill.getSkillId())
            &&skill.getSkill().getClass()==HeatWaveSkill.class&&skill.getModes()==2;
    }
    private static Tuning tuning(Mob actor,ManasSkillInstance skill){
        var c=HeatWaveSkill.CONFIG;
        if(c==null)return null;
        double mp=c.magiculeCostSphere,ap=((HeatWaveSkill)skill.getSkill()).getAuraCost(actor,skill,0);
        if(!Double.isFinite(mp)||mp<=0||mp>1000||!Double.isFinite(ap)||ap<0||ap>1000||c.sphereDamage<1||c.sphereDamage>120
            ||c.sphereBurnTick<0||c.sphereBurnTick>40||c.sphereCooldown<1||c.sphereCooldown>120
            ||c.sphereCooldownMastered<1||c.sphereCooldownMastered>120)return null;
        return new Tuning(mp,ap,c.sphereDamage,c.sphereBurnTick,c.sphereCooldown,c.sphereCooldownMastered);
    }
    private static LivingEntity ray(LivingEntity actor){return ObjectSelectionHelper.getTargetingEntity(actor,RANGE,false,true);}
    private static boolean dry(ServerLevel level,BlockPos pos){return level.hasChunkAt(pos)&&level.getFluidState(pos).isEmpty();}
    private static boolean clear(ServerLevel level,Entity source,Vec3 from,Vec3 to,boolean fluids){
        return level.hasChunksAt(BlockPos.containing(from),BlockPos.containing(to))&&
            level.clip(new ClipContext(from,to,ClipContext.Block.COLLIDER,fluids?ClipContext.Fluid.ANY:ClipContext.Fluid.NONE,source))
                .getType()==HitResult.Type.MISS;
    }
    private static boolean authority(ServerLevel level,Combat.FieldInput input){
        var actor=input.actor();var target=input.target();var skill=input.skill();
        if(!level.getServer().isSameThread()||!Settings.heatWave||!exact(skill)||actor.level()!=level||target.level()!=level
            ||level.getEntity(actor.getUUID())!=actor||level.getEntity(target.getUUID())!=target
            ||!Objects.equals(input.owner(),Combat.owner(actor))||!Combat.ordinaryMovementMob(actor)
            ||!Combat.eligibleBaseDelayedAttack(actor,target)||!skill.canInteractSkill(actor)||skill.shouldRemove()
            ||actor.isShiftKeyDown()||actor.isPassenger()||!dry(level,actor.blockPosition())||!dry(level,target.blockPosition())
            ||NightmaresOgres.matches(actor)&&!NightmaresOgres.ownsSkillLane(ID))return false;
        if(input.owner()!=null&&!(level.getEntity(input.owner()) instanceof LivingEntity owner&&owner.isAlive()&&!owner.isRemoved()))return false;
        var s=SkillAPI.getSkillsFrom(actor);
        return s!=null&&s.getSkill(ID).orElse(null)==skill&&NativeOwnership.singleOwnerLane(input);
    }
    private static boolean eligible(Mob actor,LivingEntity target,ManasSkillInstance skill){
        return Settings.heatWave&&target!=null&&actor.level() instanceof ServerLevel level
            &&actor.distanceToSqr(target)<=RANGE*RANGE
            &&authority(level,new Combat.FieldInput(actor,target,skill,Combat.owner(actor)))&&tuning(actor,skill)!=null;
    }
    private static Map<UUID,Long> leases(ServerLevel level){
        var leases=LEASES.computeIfAbsent(level,ignored->new HashMap<>());
        long now=level.getGameTime();leases.values().removeIf(end->end<=now||end-now>LIFE);return leases;
    }
    static boolean press(Mob actor,LivingEntity target,ManasSkillInstance skill,int key,BooleanSupplier nativePress){
        if(ACTIVE.get()!=null||!eligible(actor,target,skill)||!(actor.level() instanceof ServerLevel level))return false;
        var input=Combat.activeHeatWave(actor,target,skill,key);var tuning=tuning(actor,skill);
        if(input==null||tuning==null)return false;
        var leases=leases(level);if(leases.size()>=CAP||leases.containsKey(actor.getUUID()))return false;
        var c=new Cast(input,key,tuning,level);ACTIVE.set(c);
        try{nativePress.getAsBoolean();return c.inserted;}finally{ACTIVE.remove();}
    }
    private static Cast scope(LivingEntity actor){var c=ACTIVE.get();return c!=null&&c.input.actor()==actor?c:null;}
    public static boolean scoped(LivingEntity actor){return scope(actor)!=null;}
    private static boolean live(Cast c,ManasSkillInstance skill,int key,int mode){
        var actor=c.input.actor();var target=c.input.target();
        return c.input.skill()==skill&&c.key==key&&mode==0&&actor.distanceToSqr(target)<=RANGE*RANGE
            &&authority(c.level,c.input)&&c.tuning.equals(tuning(actor,skill))&&Combat.activeHeatWave(actor,target,skill,key)!=null;
    }
    public static boolean storageCall(LivingEntity actor,ManasSkillInstance skill,int key,int mode,BooleanSupplier original){
        var c=scope(actor);if(c==null)return original.getAsBoolean();
        if(c.storing||c.input.skill()!=skill||c.key!=key||mode!=0)return false;
        c.storing=true;try{return original.getAsBoolean();}finally{c.storing=false;}
    }
    public static void nativeDispatch(LivingEntity actor,ManasSkillInstance skill,int key,int mode,Runnable original){
        var c=scope(actor);if(c==null){original.run();return;}
        if(!c.storing||c.dispatching||!live(c,skill,key,mode))return;
        c.dispatching=true;try{original.run();}finally{c.dispatching=false;}
    }
    public static boolean claim(LivingEntity actor,ManasSkillInstance skill,int key,int mode){
        var c=scope(actor);if(c==null)return true;
        if(!c.dispatching||c.entered||skill.onCoolDown(mode)||!live(c,skill,key,mode))return false;
        c.entered=true;return true;
    }
    public static boolean debit(LivingEntity actor,ManasSkillInstance skill,int key,int mode,BooleanSupplier original){
        var c=scope(actor);if(c==null)return original.getAsBoolean();
        if(!c.entered||c.debitTried||!live(c,skill,key,mode)||ray(actor)!=c.input.target()
            ||!clear(c.level,actor,actor.getEyePosition(),c.input.target().getEyePosition(),true))return true;
        c.debitTried=true;var exhausted=original.getAsBoolean();c.debited=!exhausted;return exhausted;
    }
    private static boolean shape(HeatSphereProjectile shot,Mark m){
        var t=m.tuning;var v=shot.getDeltaMovement();var copy=shot.getSkill();
        return shot.getClass()==HeatSphereProjectile.class&&shot.level()==m.level&&shot.getOwner()==m.input.actor()
            &&shot.getMode()==0&&copy!=null&&copy.getSkill()==m.input.skill().getSkill()&&ID.equals(copy.getSkillId())
            &&shot.getSpeed()==1&&shot.getEffectRange()==2.5f&&shot.isPiercingEntity()&&!shot.isPiercingBlock()
            &&shot.getDamage()==t.primary&&shot.getBurnTicks()==t.burn&&shot.getSecondaryDamage()==0
            &&shot.getMpCost()==t.mp&&shot.getApCost()==t.ap&&shot.getHitRadius()==0&&shot.getExplosionRadius()==0
            &&shot.getKnockForce()==0&&shot.getMobEffect()==null&&shot.getArmorHurt()==0&&!shot.isIgnoreInvulnerabilityOnHit()
            &&!shot.isElementalAttack()&&shot.getElement()==null&&shot.isNoGravity()&&!shot.noPhysics&&shot.getDelayTick()==0
            &&shot.getSize()>0&&shot.getSize()<=2&&Double.isFinite(v.lengthSqr())&&v.lengthSqr()>0.000001&&v.lengthSqr()<=4
            &&m.origin.distanceToSqr(shot.position())<=24*24&&dry(m.level,shot.blockPosition());
    }
    private static boolean launch(HeatSphereProjectile shot,Mark mark){
        var actor=mark.input.actor();var foe=mark.input.target();
        var p=shot.position();var direction=shot.getDeltaMovement().normalize();
        var aimed=foe.getBoundingBox().inflate(0.15).clip(p,p.add(direction.scale(RANGE+1)));
        return shape(shot,mark)&&shot.getAge()==0&&p.distanceToSqr(actor.getEyePosition())<0.05
            &&aimed.isPresent()&&clear(mark.level,shot,p,aimed.get(),true);
    }
    public static boolean spawn(Level level,Entity entity,LivingEntity actor,ManasSkillInstance skill,int key,int mode,BooleanSupplier add){
        var c=scope(actor);if(c==null)return add.getAsBoolean();
        if(c.insertionTried||!c.debited||level!=c.level||!live(c,skill,key,mode)||ray(actor)!=c.input.target()
            ||!(entity instanceof HeatSphereProjectile shot))return false;
        c.insertionTried=true;
        var mark=new Mark(c,shot.position());
        if(skill.getCoolDown(0)!=(skill.isMastered(actor)?c.tuning.masteredCooldown:c.tuning.cooldown)||!launch(shot,mark))return false;
        var leases=leases(c.level);if(leases.size()>=CAP||leases.putIfAbsent(actor.getUUID(),mark.born+LIFE)!=null)return false;
        ((Carrier)shot).aci$heatMark(mark);
        try{
            if(!add.getAsBoolean()||c.level.getEntity(shot.getUUID())!=shot||!launch(shot,mark)||!live(c,skill,key,mode))return false;
            mark.armed=true;c.inserted=true;return true;
        }finally{
            if(!mark.armed){leases.remove(actor.getUUID(),mark.born+LIFE);shot.discard();}
        }
    }
    public static boolean cue(LivingEntity actor){var c=scope(actor);return c==null||c.inserted;}
    private static Mark mark(Entity shot){return shot instanceof Carrier c?c.aci$heatMark():null;}
    public static boolean marked(Entity shot){return shot instanceof Carrier c&&(c.aci$heatMark()!=null||c.aci$heatOrphan());}
    private static boolean liveShot(HeatSphereProjectile shot,Mark m){
        return m.armed&&!shot.isRemoved()&&m.level.getGameTime()>=m.born&&m.level.getGameTime()-m.born<LIFE
            &&shape(shot,m)&&authority(m.level,m.input)&&m.tuning.equals(tuning(m.input.actor(),m.input.skill()));
    }
    public static void tick(HeatSphereProjectile shot,Runnable nativeTick){
        var m=mark(shot);
        if(m==null){if(marked(shot))shot.discard();else nativeTick.run();return;}
        if(!m.armed||m.ticking)return;
        if(!liveShot(shot,m)||!clear(m.level,shot,shot.position(),shot.position().add(shot.getDeltaMovement()),true)){
            shot.discard();return;
        }
        m.ticking=true;
        try{nativeTick.run();}finally{m.ticking=false;}
    }
    public static boolean mayRunFlight(Entity entity){
        if(!marked(entity))return true;
        var m=mark(entity);
        return entity instanceof HeatSphereProjectile shot&&m!=null&&m.ticking&&liveShot(shot,m);
    }
    private static boolean barrier(Entity target){
        return target.getClass().getName().equals("io.github.manasmods.tensura.entity.magic.barrier.BarrierPart");
    }
    private static boolean geometry(HeatSphereProjectile shot,Entity target){
        var m=mark(shot);
        return m!=null&&m.ticking&&liveShot(shot,m)&&(target==m.input.target()||barrier(target))
            &&clear(m.level,shot,shot.getBoundingBox().getCenter(),target.getBoundingBox().getCenter(),true);
    }
    public static boolean collision(Entity entity,Entity target){
        if(!marked(entity))return true;
        return entity instanceof HeatSphereProjectile shot&&geometry(shot,target);
    }
    public static void direct(Entity entity,Entity target,ProjectileHitResult result,Runnable original){
        if(!marked(entity)){original.run();return;}
        var m=mark(entity);
        if(m==null||m.branch!=0||m.hurting||result==ProjectileHitResult.PASS||!collision(entity,target))return;
        m.branch=1;m.directTarget=target;m.allowBurn=result!=ProjectileHitResult.HIT_NO_DAMAGE;
        try{original.run();}finally{m.branch=0;m.directTarget=null;m.allowBurn=false;}
    }
    public static boolean burn(Entity projectile,Entity target){
        if(!marked(projectile))return true;
        var m=mark(projectile);
        return m!=null&&m.branch==1&&m.allowBurn&&!m.hurting&&target==m.input.target()&&target==m.directTarget
            &&target.getRemainingFireTicks()<m.tuning.burn&&collision(projectile,target);
    }
    public static <T extends LivingEntity> List<T> recipients(HeatSphereProjectile shot,Class<T> type,AABB box,Predicate<? super T> nativeTest){
        var m=mark(shot);
        if(m==null||m.branch!=0||!type.isInstance(m.input.target()))return List.of();
        T target=type.cast(m.input.target());
        return box.intersects(target.getBoundingBox())&&geometry(shot,target)&&nativeTest.test(target)?List.of(target):List.of();
    }
    public static boolean aura(HeatSphereProjectile shot,Entity target,BooleanSupplier original){
        if(!marked(shot))return original.getAsBoolean();
        var m=mark(shot);
        if(m==null||m.branch!=0||target!=m.input.target()||!shot.getBoundingBox().inflate(2.5).intersects(target.getBoundingBox())
            ||!geometry(shot,target))return false;
        m.branch=2;try{return original.getAsBoolean();}finally{m.branch=0;}
    }
    private static double spirit(LivingEntity target){
        var x=TensuraStorages.getExistenceFrom(target);return x==null?0:x.getSpiritualHealth();
    }
    public static boolean hurt(Entity shot,Entity target,DamageSource source,float amount,BooleanSupplier original){
        if(!marked(shot))return original.getAsBoolean();
        var m=mark(shot);
        if(m==null||m.hurting||source.getDirectEntity()!=shot||source.getEntity()!=m.input.actor()||!collision(shot,target))return false;
        if(m.branch==1){
            if(target!=m.directTarget||amount!=m.tuning.primary)return false;
            if(barrier(target)){
                m.hurting=true;try{return original.getAsBoolean();}finally{m.hurting=false;}
            }
        }else if(m.branch!=2||target!=m.input.target()||amount!=m.tuning.primary/6f
                ||!shot.getBoundingBox().inflate(2.5).intersects(target.getBoundingBox()))return false;
        if(target!=m.input.target())return false;
        var living=m.input.target();float health=living.getHealth(),absorption=living.getAbsorptionAmount();double before=spirit(living);
        m.hurting=true;boolean result;
        try{result=original.getAsBoolean();}finally{m.hurting=false;}
        if(!m.observed&&(living.getHealth()<health||living.getAbsorptionAmount()<absorption||spirit(living)<before||!living.isAlive())){
            m.observed=true;
            Combat.projectileOutcome(m.input.actor(),living,ID,true);
        }
        return result;
    }
    private HeatWavePress(){}
}
