package dev.tensura.aci;

import dev.tensura.aci.mixin.ScopedFireWallConfig;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.ability.magic.Magic;
import io.github.manasmods.tensura.entity.magic.spike.*;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.*;
import java.lang.ref.WeakReference;
import java.util.*;
import java.util.function.BooleanSupplier;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;

/** Two native placed pillar walls using one exact transactional release and original-foe group scope. */
public enum ScopedFireWalls implements AciApi.Adapter {
    FIRE("fire_wall",5000), ILLUSION("flame_wall",1000);
    public static final String FIRE_CLASS="io.github.manasmods.tensura.ability.magic.aspectual.fire.FireWallMagic";
    public static final String ILLUSION_CLASS="io.github.manasmods.tensura.ability.magic.aspectual.illusion.FlameWallMagic";
    private static final String OWNED="tensura_aci_native_fire_wall";
    private static final int CAST=60,LIFE=200,SIDE=4,COUNT=9;
    private final ResourceLocation id;private final double mp;
    ScopedFireWalls(String path,double mp){this.id=ResourceLocation.parse("tensura:"+path);this.mp=mp;}
    private record Plan(BlockPos center,Direction face,List<BlockPos> blocks){}
    private static final class Group{
        final WeakReference<Mob> a,t;final WeakReference<ManasSkillInstance> i;
        final ScopedFireWalls rule;final long start;final Plan plan;final ServerLevel w;final int key;
        final Set<BlockPos> accepted=new HashSet<>();
        final ArrayList<WeakReference<FirePillarEntity>> bodies=new ArrayList<>(COUNT);
        boolean paid,billing,dispatch,revoked;
        Group(ScopedFireWalls rule,Mob a,Mob t,ManasSkillInstance i,int key,Plan plan){
            this.rule=rule;this.a=new WeakReference<>(a);this.t=new WeakReference<>(t);this.i=new WeakReference<>(i);
            this.w=(ServerLevel)a.level();this.start=w.getGameTime();this.plan=plan;this.key=key;
        }
    }
    private static final ThreadLocal<Group> ACTIVE=new ThreadLocal<>();
    private static final ThreadLocal<SpikeEntity> CONTACT=new ThreadLocal<>();
    private static final WeakHashMap<Entity,Group> BODIES=new WeakHashMap<>();
    private static final WeakHashMap<Mob,Group> GROUPS=new WeakHashMap<>();
    private static final WeakHashMap<Mob,Long> NEXT=new WeakHashMap<>();
    static ScopedFireWalls adapter(ManasSkillInstance i){
        if(!Settings.enabled||!Settings.verifiedDefaults||Settings.legacyNativeAdapters||!Settings.fireWallPillars
            ||!VerifiedLanes.resistanceProfile()||i==null||i.getModes()!=1||!(i.getSkill() instanceof Magic))return null;
        String type=i.getSkill().getClass().getName();
        return FIRE.id.equals(i.getSkillId())&&FIRE_CLASS.equals(type)?FIRE:
            ILLUSION.id.equals(i.getSkillId())&&ILLUSION_CLASS.equals(type)?ILLUSION:null;
    }
    private boolean config(Mob a,ManasSkillInstance i){
        var m=(Magic)i.getSkill();
        if(m.getCastingTime(i,a)!=CAST||m.getMagiculeCost(a,i,0)!=mp||m.getAuraCost(a,i,0)!=0)return false;
        if(this==FIRE){var c=ScopedFireWallConfig.Fire.aci$config();return c.castTime==CAST&&c.magiculeCost==mp&&c.range==10&&c.width==SIDE&&c.height==8
            &&c.magicDamage==30&&c.fireDamage==10&&c.damageInterval==10&&c.knockback==.5f&&c.wallDuration==LIFE;}
        var c=ScopedFireWallConfig.Illusion.aci$config();
        var x=a.getAttribute(TensuraAttributes.ILLUSION_BOOST);
        return c.castTime==CAST&&c.magiculeCost==mp&&c.range==10&&c.width==SIDE&&c.height==8
            &&c.magicDamage==1&&c.damageInterval==10&&c.knockback==.1f&&c.wallDuration==LIFE&&(x==null||x.getValue()==1);
    }
    private static boolean same(ScopedFireWalls rule,Mob a,Mob t,ManasSkillInstance i){
        if(rule==null||adapter(i)!=rule||a==null||t==null||a.getClass()!=GoblinEntity.class||t.getClass()!=Zombie.class
            ||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()||t.level()!=w
            ||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t||a.getTarget()!=t||t.getTarget()!=a
            ||!a.isAlive()||!t.isAlive()||a.isRemoved()||t.isRemoved()||!a.canAttack(t)||!t.canAttack(a)
            ||a.isBaby()||t.isBaby()||a.isNoAi()||t.isNoAi()||a.isPassenger()||t.isPassenger()||a.isVehicle()||t.isVehicle()
            ||a.isSleeping()||a.isUsingItem()||a.isShiftKeyDown()||t.isInvulnerable()
            ||!Combat.eligibleBaseDelayedAttack(a,t)||StockCastOwnership.blocksAci(a)||NativeOrigins.changing(a)
            ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)||!NativeOwnership.singleOwnerLane(a,t,null)
            ||SerpentLance.summoned(a)||SerpentLance.summoned(t)||w.getNearestPlayer(a,64)!=null||w.getNearestPlayer(t,64)!=null
            ||i.isTemporarySkill()||i.isSubInstance()||i.shouldRemove()||i.isToggled()||i.getMastery()<0||!i.canInteractSkill(a))return false;
        var api=SkillAPI.getSkillsFrom(a);return api!=null&&api.getSkill(rule.id).orElse(null)==i;
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        var v=adapter(i);if(v==null||!(a.getTarget() instanceof Mob t)||!same(v,a,t,i)||busy(a)||i.isMastered(a)||!v.config(a,i)
            ||!a.onGround()||!t.onGround()||a.isInLiquid()||t.isInLiquid()||!a.hasLineOfSight(t)||a.distanceToSqr(t)<16||a.distanceToSqr(t)>81
            ||i.onCoolDown(0)||!i.canActivateSkill(a,0)||a.level().getGameTime()<NEXT.getOrDefault(a,0L))return false;
        var data=TensuraStorages.getExistenceFrom(a);
        double max=EnergyHelper.getMaxMagicule(a);
        return data!=null&&Double.isFinite(max)&&max>0&&Double.isFinite(data.getMagicule())&&data.getMagicule()>=v.mp+Math.max(1,max*.1);
    }
    public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    public int mode(){return 0;}
    public double priority(){return this==FIRE?67:62;}
    public double range(Mob a,ManasSkillInstance i){return 9;}
    public int castTicks(Mob a,ManasSkillInstance i){return CAST;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return a.getTarget()==t&&candidate(a,i);}
    private static Plan plan(Mob a,Mob t,boolean face){
        var w=(ServerLevel)a.level();var ground=t.getOnPos();
        if(!w.hasChunkAt(ground))return null;
        if(face){
            Vec3 aim=Vec3.atCenterOf(ground).add(0,.47,0);
            a.lookAt(Anchor.EYES,aim);a.setYHeadRot(a.getYRot());
        }
        var hit=ObjectSelectionHelper.getPlayerPOVHitResult(w,a,ClipContext.Fluid.NONE,10);
        if(hit.getType()!=HitResult.Type.BLOCK||!hit.getBlockPos().equals(ground)||hit.getDirection()!=Direction.UP
            ||ground.getY()>a.getOnPos().getY()+1)return null;
        var f=a.getDirection();var right=f.getClockWise();var cells=new ArrayList<BlockPos>(COUNT);
        for(int n=-SIDE;n<=SIDE;n++)cells.add(ground.relative(right,n));
        var ends=new AABB(Vec3.atLowerCornerOf(cells.getFirst()),Vec3.atLowerCornerOf(cells.getLast()));
        var all=ends.inflate(2,1,2).expandTowards(0,10,0);
        if(!w.getWorldBorder().isWithinBounds(all)||!w.hasChunksAt(BlockPos.containing(all.minX,all.minY,all.minZ),BlockPos.containing(all.maxX,all.maxY,all.maxZ))
            ||!w.getEntitiesOfClass(PillarEntity.class,all).isEmpty()
            ||!w.getEntitiesOfClass(LivingEntity.class,all,e->e!=t).isEmpty())return null;
        for(var p:cells){
            if(!w.getBlockState(p).isCollisionShapeFullBlock(w,p)||!w.getFluidState(p).isEmpty())return null;
            for(int y=1;y<=8;y++)if(!w.getBlockState(p.above(y)).isAir()||!w.getFluidState(p.above(y)).isEmpty())return null;
        }
        return new Plan(ground,f,List.copyOf(cells));
    }
    static boolean aim(Mob a,LivingEntity target,ManasSkillInstance i){
        return target instanceof Mob t&&a.getTarget()==t&&candidate(a,i)&&plan(a,t,true)!=null;
    }
    static boolean busy(Mob a){
        var g=GROUPS.get(a);
        return g!=null&&!g.revoked&&a.level()==g.w&&g.w.getGameTime()-g.start<=LIFE+2;
    }
    private static boolean committed(Group g,boolean payable){
        var a=g.a.get();var t=g.t.get();var i=g.i.get();
        if(!same(g.rule,a,t,i)||a.level()!=g.w||g.revoked||a.getDirection()!=g.plan.face||!a.hasLineOfSight(t))return false;
        var slot=TensuraStorages.getAbilityFrom(a);
        return slot!=null&&slot.isAbilityInActivePreset(g.key,i.getSkill(),0)
            &&(!payable||candidate(a,i)&&g.plan.equals(plan(a,t,false)));
    }
    static boolean release(Mob a,LivingEntity target,ManasSkillInstance i,int slot,Runnable original){
        if(ACTIVE.get()!=null||!(target instanceof Mob t)||!aim(a,target,i))return false;
        var staged=plan(a,t,false);if(staged==null)return false;
        var g=new Group(adapter(i),a,t,i,slot,staged);
        if(!committed(g,true))return false;
        ACTIVE.set(g);boolean complete=false;
        try{
            original.run();
            complete=g.paid&&g.accepted.size()==COUNT&&committed(g,false);
            if(complete)GROUPS.put(a,g);
            return complete;
        }finally{
            ACTIVE.remove();
            if(!complete){g.revoked=true;for(var p:g.bodies){var b=p.get();if(b!=null&&!b.isRemoved())b.discard();}}
            if(g.paid)NEXT.put(a,g.start+(complete?LIFE+20:40));
        }
    }
    public static boolean payment(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier nativeDebit){
        var f=ACTIVE.get();if(f==null||f.a.get()!=a)return nativeDebit.getAsBoolean();
        if(f.i.get()!=i||mode!=0||f.paid||f.billing||!committed(f,true))return true;
        f.billing=true;try{f.paid=!nativeDebit.getAsBoolean();return !f.paid;}finally{f.billing=false;}
    }
    public static boolean insert(Level world,Entity e,LivingEntity a,ManasSkillInstance i,BlockPos floor,BooleanSupplier source){
        var f=ACTIVE.get();if(f==null||f.a.get()!=a)return source.getAsBoolean();
        if(!f.paid||f.i.get()!=i||f.dispatch||world!=f.w||!(e instanceof FirePillarEntity p)||p.level()!=world
            ||!committed(f,false)||!f.plan.blocks.contains(floor)||f.accepted.contains(floor)
            ||p.getOwner()!=a||p.getSkill()==null||!f.rule.id.equals(p.getSkill().getSkillId())||p.getAoeDamage()!=0||p.getLife()!=LIFE||p.getHeight()!=8||p.getExtendingTick()!=20||p.isIllusion()!=(f.rule==ILLUSION)
            ||!Vec3.atLowerCornerOf(floor.above()).add(.5,0,.5).equals(p.position())
            ||!world.getBlockState(floor).isCollisionShapeFullBlock(world,floor))return false;
        for(int y=1;y<=8;y++)if(!world.getBlockState(floor.above(y)).isAir())return false;
        f.dispatch=true;
        p.getPersistentData().putBoolean(OWNED,true);BODIES.put(p,f);boolean ok=false;
        try{ok=source.getAsBoolean()&&f.w.getEntity(p.getUUID())==p&&!p.isRemoved();}
        finally{f.dispatch=false;if(!ok){BODIES.remove(p);p.discard();}}
        if(ok){f.accepted.add(floor);f.bodies.add(new WeakReference<>(p));}
        return ok;
    }
    public static boolean marked(Entity p){return p.level() instanceof ServerLevel&&p.getPersistentData().getBoolean(OWNED);}
    public static boolean live(Entity p){
        if(!marked(p))return true;
        var g=BODIES.get(p);if(g==null||g.revoked||g.w!=p.level()||p.isRemoved()||g.w.getEntity(p.getUUID())!=p
            ||g.w.getGameTime()-g.start>LIFE+2)return false;
        var a=g.a.get();var t=g.t.get();var i=g.i.get();
        if(a==null||t==null||i==null||GROUPS.get(a)!=g||!(p instanceof SpikeEntity spike)||spike.getOwner()!=a
            ||spike.getSkill()==null||!g.rule.id.equals(spike.getSkill().getSkillId())
            ||!same(g.rule,a,t,i)||a.distanceToSqr(t)>196||!a.hasLineOfSight(t)){
            g.revoked=true;return false;
        }
        return true;
    }
    public static boolean allow(Entity p,Entity t){
        if(!marked(p))return true;
        var g=BODIES.get(p);return g!=null&&t==g.t.get()&&live(p);
    }
    public static List<Entity> filter(Entity p,List<Entity> raw){
        return marked(p)?raw.stream().filter(t->allow(p,t)).toList():raw;
    }
    public static boolean contact(SpikeEntity p,Entity t,BooleanSupplier stock){
        if(!marked(p))return stock.getAsBoolean();
        if(CONTACT.get()!=null||!allow(p,t))return false;
        CONTACT.set(p);try{return stock.getAsBoolean();}finally{CONTACT.remove();}
    }
    public static boolean splitNext(Entity t,DamageSource a,DamageSource b){
        var p=CONTACT.get();return p==null||a.getDirectEntity()!=p&&b.getDirectEntity()!=p||allow(p,t);
    }
    static void target(net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent e){
        if(e.isCanceled())return;
        Group curr=ACTIVE.get();
        if(curr!=null&&changed(curr,e))curr.revoked=true;
        for(var g:GROUPS.values())if(changed(g,e))g.revoked=true;
    }
    private static boolean changed(Group g,net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent e){
        var a=g.a.get();var t=g.t.get();
        return e.getEntity()==a&&e.getNewAboutToBeSetTarget()!=t||e.getEntity()==t&&e.getNewAboutToBeSetTarget()!=a;
    }
    static void leave(net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent e){
        var entity=e.getEntity();BODIES.remove(entity);
        if(entity instanceof Mob a){
            var g=GROUPS.remove(a);if(g!=null)g.revoked=true;
            for(var v:GROUPS.values())if(v.t.get()==a)v.revoked=true;
        }
    }
}
