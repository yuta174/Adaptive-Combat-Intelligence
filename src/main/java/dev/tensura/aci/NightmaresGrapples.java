package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.magic.Magic;
import io.github.manasmods.tensura.data.TensuraEntityTags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.*;

public final class NightmaresGrapples {
    private static final String SUFFIX="_make_grappling_hook";
    private static final Set<String> ELEMENTS=Set.of("blood","crystal","gold","ice","sand","shadow","steel","wood");
    private static final ThreadLocal<Pending> PENDING=new ThreadLocal<>();
    private static final Map<Object,Guard> STATES=Collections.synchronizedMap(new WeakHashMap<>());
    private static final Map<Mob,Long> NEXT=Collections.synchronizedMap(new WeakHashMap<>());
    private record Pending(Mob caster,LivingEntity foe,ManasSkillInstance skill,UUID owner){}
    private record Guard(WeakReference<ServerLevel> level,WeakReference<Mob> caster,WeakReference<LivingEntity> foe,
                         WeakReference<ManasSkillInstance> skill,ResourceLocation id,UUID owner){}
    private static final class Availability {static final List<AciApi.Adapter> ADAPTER=find();}

    static List<AciApi.Adapter> get(ManasSkillInstance skill){
        var id=skill.getSkillId();var path=id.getPath();
        if(!id.getNamespace().equals("trnightmare")||!path.endsWith(SUFFIX)
            ||!ELEMENTS.contains(path.substring(0,path.length()-SUFFIX.length()))||!NightmaresSupport.matched()
            ||!skill.getSkill().getClass().getName().equals(NightmaresGeysers.TYPE))return List.of();
        try{
            var k=skill.getSkill().getClass().getMethod("kind").invoke(skill.getSkill());
            return k instanceof Enum<?> v&&v.name().equals("GRAPPLING_HOOK")?Availability.ADAPTER:List.of();
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ex){return List.of();}
    }

    static boolean grapple(AciApi.Adapter a){return a instanceof HookAdapter;}
    static void release(Mob caster,LivingEntity foe,ManasSkillInstance skill,Runnable nativeRelease){
        if(PENDING.get()!=null||Availability.ADAPTER.isEmpty()||!(Availability.ADAPTER.getFirst() instanceof HookAdapter a)
            ||!a.eligible(caster,foe,skill))return;
        PENDING.set(new Pending(caster,foe,skill,Combat.owner(caster)));
        try{nativeRelease.run();}finally{PENDING.remove();}
    }

    public static boolean trackedLaunch(LivingEntity caster){
        var p=PENDING.get();return p!=null&&p.caster==caster;
    }

    public static boolean targetMatches(LivingEntity caster,LivingEntity grabbed){
        var p=PENDING.get();
        return p==null||p.caster!=caster||p.foe==grabbed&&valid(p.caster,grabbed)&&clearGround(p.caster,grabbed,12);
    }

    public static void attached(ServerLevel level,LivingEntity caster,Object nativeHook){
        var p=PENDING.get();
        if(p==null||p.caster!=caster)return;
        STATES.put(nativeHook,new Guard(new WeakReference<>(level),new WeakReference<>(p.caster),new WeakReference<>(p.foe),
            new WeakReference<>(p.skill),p.skill.getSkillId(),p.owner));
        NEXT.put(p.caster,level.getGameTime()+80);
    }

    public static boolean active(Object nativeHook){
        var g=STATES.get(nativeHook);if(g==null)return true;
        var caster=g.caster.get();var foe=g.foe.get();
        if(caster==null||caster.level()!=g.level.get()||!valid(caster,foe)||!Objects.equals(g.owner,Combat.owner(caster))
            ||!clearGround(caster,foe,3))return false;
        var expected=g.skill.get();var storage=SkillAPI.getSkillsFrom(caster);
        if(expected==null||storage==null||storage.getSkill(g.id).orElse(null)!=expected||Availability.ADAPTER.isEmpty())return false;
        double range=Availability.ADAPTER.getFirst().range(caster,expected);
        return range>0&&caster.distanceToSqr(foe)<=range*range;
    }

    private static boolean valid(Mob actor,LivingEntity foe){
        return foe instanceof Mob&&!actor.getType().is(TensuraEntityTags.NO_FORCED_MOVE)
            &&!actor.isPassenger()&&!actor.isInWater()&&!actor.isInLava()&&!actor.isNoGravity()
            &&Combat.ordinaryMovementMob(actor)&&Combat.eligibleDelayedAttack(actor,foe)
            &&actor.distanceToSqr(foe)<=144&&Math.abs(actor.getY()-foe.getY())<=.7;
    }

    private static boolean clearGround(Mob actor,LivingEntity foe,int maxCells){
        if(!(actor.level() instanceof ServerLevel level))return false;
        Vec3 origin=actor.position();
        Vec3 flat=new Vec3(foe.getX()-origin.x,0,foe.getZ()-origin.z);
        double d=flat.length();
        Vec3 step=flat.normalize();
        int n=(int)Math.min(maxCells,Math.ceil(Math.max(0,d-1.6)*2));
        // Sample the body corridor and footing before taking magnetic-pull velocity.
        for(int i=0;i<=n;i++){
            Vec3 delta=step.scale(Math.min(i*.5,Math.max(0,d-1.6)));
            Vec3 pos=origin.add(delta);
            BlockPos ground=BlockPos.containing(pos.x,pos.y-.8,pos.z);
            BlockPos feet=ground.above();
            var box=actor.getBoundingBox().move(delta);
            if(!level.hasChunkAt(ground)||!level.hasChunkAt(BlockPos.containing(box.minX,box.minY,box.minZ))
                ||!level.hasChunkAt(BlockPos.containing(box.maxX,box.maxY,box.maxZ))
                ||!level.hasChunkAt(BlockPos.containing(box.minX,box.minY,box.maxZ))
                ||!level.hasChunkAt(BlockPos.containing(box.maxX,box.minY,box.minZ))
                ||!level.getFluidState(feet).isEmpty()||!level.getFluidState(ground).isEmpty()
                ||!level.getBlockState(ground).isFaceSturdy(level,ground,Direction.UP)
                ||!level.noCollision(actor,box))return false;
            var base=level.getBlockState(ground);var at=level.getBlockState(feet);
            if(base.is(Blocks.MAGMA_BLOCK)||base.is(Blocks.CAMPFIRE)||base.is(Blocks.SOUL_CAMPFIRE)
                ||at.is(Blocks.POWDER_SNOW)||at.is(Blocks.FIRE)||at.is(Blocks.SOUL_FIRE)||at.is(Blocks.NETHER_PORTAL)
                ||at.is(Blocks.END_PORTAL)||at.is(Blocks.COBWEB)||at.is(Blocks.SWEET_BERRY_BUSH))return false;
        }
        return true;
    }

    private static List<AciApi.Adapter> find(){
        try{
            var forms=Class.forName(NightmaresGeysers.FORMS);var cfg=forms.getDeclaredMethod("cfg");
            if(!cfg.trySetAccessible())return List.of();
            var group=cfg.getReturnType().getField("GrapplingHook");var f=group.getType();
            var hooked=forms.getMethod("hooked",LivingEntity.class);
            return List.of(new HookAdapter(cfg,hooked,group,f.getField("range"),f.getField("pullSpeed"),f.getField("maxPullTicks"),f.getField("stopDistance")));
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ex){return List.of();}
    }

    private record HookAdapter(Method cfg,Method hooked,Field group,Field distance,Field speed,Field ticks,Field stop) implements AciApi.Adapter{
        public AciApi.Role role(){return AciApi.Role.DAMAGE;}
        public int mode(){return 0;}
        public double priority(){return 62;}
        public int castTicks(Mob e,ManasSkillInstance i){return ((Magic)i.getSkill()).getCastingTime(i,e);}
        public double range(Mob e,ManasSkillInstance i){
            try{
                var c=group.get(cfg.invoke(null));double r=distance.getDouble(c),v=speed.getDouble(c),s=stop.getDouble(c);
                int n=ticks.getInt(c);
                return r>0&&r<=32&&v>0&&v<=1.4&&s>=1.6&&s<=3&&n>0&&n<=40?Math.min(12,r):0;
            }catch(ReflectiveOperationException|RuntimeException|LinkageError ex){return 0;}
        }
        public LivingEntity select(Mob e,ManasSkillInstance i){return e.getTarget();}
        public boolean eligible(Mob actor,LivingEntity foe,ManasSkillInstance skill){
            if(!valid(actor,foe)||actor.distanceToSqr(foe)<16||actor.level().getGameTime()<NEXT.getOrDefault(actor,Long.MIN_VALUE)
                ||!clearGround(actor,foe,24))return false;
            try{return !Boolean.TRUE.equals(hooked.invoke(null,actor));}
            catch(ReflectiveOperationException|RuntimeException|LinkageError ex){return false;}
        }
    }
    private NightmaresGrapples(){}
}
