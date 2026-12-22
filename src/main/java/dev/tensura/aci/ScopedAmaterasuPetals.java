package dev.tensura.aci;

import com.github.hvnbael.trnightmare.ability.magic.grimoire.Grimoire;
import com.github.hvnbael.trnightmare.ability.skill.ultimate.AmaterasuSkill;
import dev.tensura.aci.mixin.ScopedNativePegasusContactFrame;
import dev.tensura.aci.mixin.ScopedTruthDuelMixins;
import io.github.manasmods.manascore.attribute.api.ManasCoreAttributes;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.ability.SkillUtils;
import io.github.manasmods.tensura.ability.magic.Element;
import io.github.manasmods.tensura.ability.skill.Skill;
import io.github.manasmods.tensura.damage.*;
import io.github.manasmods.tensura.data.TensuraBlockTags;
import io.github.manasmods.tensura.entity.human.DwarfEntity;
import io.github.manasmods.tensura.registry.battlewill.UtilityArts;
import io.github.manasmods.tensura.registry.entity.HumanEntityTypes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.storage.ability.AbilitySlot;
import io.github.manasmods.tensura.util.*;
import java.util.*;
import java.util.function.*;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.*;
import net.minecraft.world.phys.*;

/** Genuine Amaterasu mode 3 only: real funded Dwarf Haze rush, every native teleport and its native final landing. */
public final class ScopedAmaterasuPetals {
    private ScopedAmaterasuPetals(){}
    public static final String TYPE="com.github.hvnbael.trnightmare.ability.skill.ultimate.AmaterasuSkill";
    private static final ResourceLocation ID=ResourceLocation.parse("trnightmare:amaterasu");
    private static final int MODE=3;
    private static final double MP=150_000D, AP=150_000D,RAY=30D;
    public interface Woven {}
    private static final class Pin{static final boolean OK=VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()
        &&OfflinePackProjectileProfile.matchesManifest("/aci/profiles/skeleton-250.sha256",68);}
    private static final class Declined extends RuntimeException{Declined(){super(null,null,false,false);}}
    private record Plan(Vec3 start,Vec3 end,BlockPos hit,Vec3 hitPoint,List<Vec3> steps,int originalAt){}
    private static final class Run {
        final DwarfEntity a;final Zombie t;final ServerLevel w;final ManasSkillInstance i;final AbilitySlot slot;
        final NativeSlot lease;final Plan plan;final long born;
        int moved,scanned;
        DamageSource raw,struck;
        boolean authorized,entered,paid,traced,attempted,landed,killed,reset,unride,finalMove,weapon,post;
        Run(DwarfEntity a,Zombie t,ManasSkillInstance i,NativeSlot k,AbilitySlot s,Plan plan){
            this.a=a;this.t=t;this.i=i;lease=k;slot=s;this.plan=plan;w=(ServerLevel)a.level();born=w.getGameTime();
        }
    }
    private static final ThreadLocal<Run> INPUT=new ThreadLocal<>();
    private static final Map<Mob,Long> RETRY=new WeakHashMap<>();
    private static boolean readySkill(ManasSkillInstance i,DwarfEntity a){
        return Settings.enabled&&Settings.verifiedDefaults&&Settings.nightmaresMagic&&Settings.scopedAmaterasuPetals
            &&!Settings.legacyNativeAdapters&&Pin.OK&&i!=null&&ID.equals(i.getSkillId())&&i.getModes()==5
            &&i.getSkill() instanceof AmaterasuSkill k&&i.getSkill() instanceof Woven&&i.getSkill().getClass().getName().equals(TYPE)
            &&!i.shouldRemove()&&!i.isTemporarySkill()&&!i.isSubInstance()&&i.getParentSkill()==null&&!i.isToggled()
            &&Double.isFinite(i.getMastery())&&i.getMastery()>=0D&&i.canInteractSkill(a)
            &&k.canLearnSkill(i,a)&&k.getMagiculeCost(a,i,MODE)==MP&&k.getAuraCost(a,i,MODE)==AP
            &&AmaterasuSkill.CONFIG.petalMultiplier==3F
            &&SkillUtils.hasSkill(a,UtilityArts.HAZE.get());
    }
    private static boolean resident(ServerLevel w,LivingEntity e){
        return !e.isRemoved()&&e.level()==w&&w.getEntity(e.getId())==e&&w.getEntity(e.getUUID())==e&&w.hasChunkAt(e.blockPosition());
    }
    private static boolean quietMob(Mob m){
        if(m.isNoAi()||m.isBaby()||m.isInvulnerable()||m.isInLiquid()||m.isPassenger()||m.isVehicle()
            ||m.isOnFire()||NativeOrigins.changing(m)||!NativeOwnership.confirmedUnowned(m)||SerpentLance.summoned(m)
            ||Grimoire.isThrall(m)||!m.getMainHandItem().isEmpty()||!m.getOffhandItem().isEmpty())return false;
        for(ItemStack item:m.getArmorSlots())if(!item.isEmpty())return false;
        return true;
    }
    private static boolean pair(DwarfEntity a,Zombie t,ManasSkillInstance i,ServerLevel w,boolean killed){
        if(a.getClass()!=DwarfEntity.class||a.getType()!=HumanEntityTypes.DWARF.get()||t.getClass()!=Zombie.class
            ||t.getType()!=EntityType.ZOMBIE||w.getDifficulty()==Difficulty.HARD||!w.getServer().isSameThread()||!resident(w,a)||!resident(w,t)
            ||!a.isAlive()||!quietMob(a)||!quietMob(t)||a.isSleeping()||a.isUsingItem()||a.isShiftKeyDown()||a.hasInfiniteMaterials()
            ||!a.shouldDoGuarding()||!a.getAttributes().hasAttribute(ManasCoreAttributes.CRITICAL_DAMAGE_MULTIPLIER)
            ||!a.getAttributes().hasAttribute(Attributes.ENTITY_INTERACTION_RANGE)||a.getAttributeValue(Attributes.ENTITY_INTERACTION_RANGE)!=2D
            ||!a.getAttributes().hasAttribute(Attributes.ATTACK_DAMAGE)||!NativeOwnership.singleOwnerLane(a,t,null)
            ||StockCastOwnership.blocksAci(a)||Combat.operatorDisabled(a)||SpellcraftPriority.blocks(a)
            ||Settings.blocked.contains(BuiltInRegistries.ENTITY_TYPE.getKey(a.getType()).toString())
            ||w.getNearestPlayer(a,48D)!=null||w.getNearestPlayer(t,48D)!=null
            ||ScopedTruthDuelMixins.Maps.aci$truthBonds().containsKey(t.getUUID())
            ||ScopedTruthDuelMixins.Maps.aci$truthQuestions().containsKey(t.getUUID())
            ||a.distanceToSqr(t)>144D||!readySkill(i,a))return false;
        if(!killed&&(!t.isAlive()||!t.isPickable()||a.getTarget()!=t||t.getTarget()!=null&&t.getTarget()!=a
            ||!a.canAttack(t)||!t.canAttack(a)||Combat.friendly(a,t)||t.getAbsorptionAmount()!=0F||!ScopedNuclearProtection.clear(t)))return false;
        if(killed&&(t.isAlive()||a.getTarget()!=t&&a.getTarget()!=null))return false;
        var b=SkillAPI.getSkillsFrom(a);return b!=null&&b.getOwner()==a&&b.getSkill(ID).orElse(null)==i&&b.getHeldSkills().isEmpty();
    }
    private static boolean budget(DwarfEntity a){
        var e=TensuraStorages.getExistenceFrom(a);
        double max=EnergyHelper.getMaxMagicule(a), cap=EnergyHelper.getMaxAura(a);
        return e!=null&&Double.isFinite(e.getMagicule())&&Double.isFinite(e.getAura())
            &&Double.isFinite(max)&&Double.isFinite(cap)&&max>0&&cap>0
            &&e.getMagicule()>=MP+Math.max(1D,max*.1D)&&e.getAura()>=AP+Math.max(1D,cap*.1D);
    }
    private static float raw(DwarfEntity a,ManasSkillInstance i){
        float p=(float)(a.getAttributeValue(Attributes.ATTACK_DAMAGE)*a.getAttributeValue(ManasCoreAttributes.CRITICAL_DAMAGE_MULTIPLIER)
            *(double)AmaterasuSkill.CONFIG.petalMultiplier);
        boolean mastered=i.isMastered(a);
        return p*(mastered?2F:1F)+(mastered?350F:150F);
    }
    private static boolean finite(Vec3 p){return Double.isFinite(p.x)&&Double.isFinite(p.y)&&Double.isFinite(p.z);}
    private static boolean same(Vec3 a,Vec3 b){return finite(a)&&finite(b)&&a.distanceToSqr(b)<1e-12;}
    private static boolean loaded(ServerLevel w,AABB b){
        return b.minY>=w.getMinBuildHeight()&&b.maxY<w.getMaxBuildHeight()&&w.getWorldBorder().isWithinBounds(b)
            &&w.hasChunksAt(BlockPos.containing(b.minX,b.minY,b.minZ),BlockPos.containing(b.maxX,b.maxY,b.maxZ));
    }
    private static boolean legal(DwarfEntity a,ServerLevel w,Vec3 pos){
        if(!finite(pos))return false;
        var b=a.getBoundingBox().move(pos.subtract(a.position()));
        if(!loaded(w,b.inflate(.05D,.5D,.05D))||!w.noCollision(a,b))return false;
        var feet=BlockPos.containing(pos);var floor=w.getBlockState(feet.below());
        return floor.isFaceSturdy(w,feet.below(),Direction.UP)&&!floor.is(TensuraBlockTags.SKILL_NOT_TELEPORTABLE)
            &&!w.getBlockState(feet).is(TensuraBlockTags.SKILL_NOT_TELEPORTABLE)
            &&w.getFluidState(feet).isEmpty()&&w.getFluidState(feet.above()).isEmpty();
    }
    private static AABB range(Vec3 pos){return new AABB(ObjectSelectionHelper.getBlockPos(pos)).inflate(2D);}
    private static boolean path(DwarfEntity a,ServerLevel w,Vec3 from,Vec3 to){
        var sweep=a.getBoundingBox().move(from.subtract(a.position())).expandTowards(to.subtract(from));
        return loaded(w,sweep.inflate(.05D,0D,.05D))&&w.noCollision(a,sweep);
    }
    private static Plan actualPlan(DwarfEntity a,Zombie t,ServerLevel w){
        var start=a.position();var eye=a.getEyePosition();var look=a.getLookAngle();
        if(!finite(start)||!finite(eye)||!finite(look)||!loaded(w,new AABB(eye,eye.add(look.scale(RAY))).inflate(2D)))return null;
        var hit=ObjectSelectionHelper.getPlayerPOVHitResult(w,a,ClipContext.Fluid.NONE,RAY);
        if(hit.getType()!=HitResult.Type.BLOCK||hit.getDirection()!=Direction.UP)return null;
        var step=hit.getBlockPos().relative(hit.getDirection());
        var end=ObjectSelectionHelper.getFloorPos(w.getBlockState(step).canBeReplaced()?step:step.above());
        // Pinned stock samples from half the real body height, but lands on unshifted floor Y.
        var raised=start.add(0D,(double)(a.getBbHeight()/2F),0D);
        var delta=end.subtract(raised);int count=Mth.floor(delta.length());
        if(!finite(delta)||Math.abs(end.y-start.y)>.001D||count<5||count>12||!legal(a,w,end))return null;
        var dir=delta.normalize();var steps=new ArrayList<Vec3>();int found=-1;var last=start;
        for(int k=1;k<count;k++){
            var p=raised.add(dir.scale(k));var roi=range(p);
            if(!loaded(w,roi)||!legal(a,w,p)||!path(a,w,last,p))return null;
            var nativeSet=w.getEntitiesOfClass(LivingEntity.class,roi,e->!e.is(a)&&!e.isAlliedTo(a));
            if(!nativeSet.isEmpty()&&(nativeSet.size()!=1||nativeSet.getFirst()!=t))return null;
            if(!nativeSet.isEmpty()&&found<0)found=k;
            steps.add(p);last=p;
        }
        if(found<0||!path(a,w,last,end))return null;
        return new Plan(start,end,hit.getBlockPos(),hit.getLocation(),List.copyOf(steps),found);
    }
    private static Plan choose(DwarfEntity a,Zombie t,ServerLevel w){
        var dir=t.position().subtract(a.position()).multiply(1D,0D,1D);
        if(dir.lengthSqr()<16D||dir.lengthSqr()>64D||Math.abs(t.getY()-a.getY())>.01D)return null;
        dir=dir.normalize();var side=new Vec3(-dir.z,0,dir.x);int y=Mth.floor(a.getY());
        for(double along:new double[]{2D,3D,4D})for(double gap:new double[]{1.35D,-1.35D,1.85D,-1.85D}){
            var h=t.position().add(dir.scale(along)).add(side.scale(gap));
            var aim=new Vec3(h.x,y-.02D,h.z);
            a.lookAt(Anchor.EYES,aim);a.setYHeadRot(a.getYRot());
            var p=actualPlan(a,t,w);if(p!=null)return p;
        }
        return null;
    }
    private static boolean slot(Run q){
        var b=TensuraStorages.getAbilityFrom(q.a);
        if(b==null||b.getActivePreset()!=q.lease.preset())return false;
        var slots=b.getAbilitySlots(q.lease.preset());int k=q.lease.index();
        return k>=0&&k<slots.size()&&slots.get(k)==q.slot&&ScopedActionSlotMask.stillPrivate(q.slot)&&b.isAbilityInActivePreset(k,q.i.getSkill(),MODE);
    }
    private static boolean live(Run q){return INPUT.get()==q&&q.w.getGameTime()==q.born&&slot(q)&&pair(q.a,q.t,q.i,q.w,q.killed);}
    static void tick(Mob a){
        if(a.getClass()!=DwarfEntity.class||!Settings.enabled||!Settings.scopedAmaterasuPetals||INPUT.get()!=null
            ||!(a instanceof DwarfEntity d)||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()
            ||(a.tickCount+a.getId())%20!=0||w.getGameTime()<RETRY.getOrDefault(a,Long.MIN_VALUE)
            ||!(a.getTarget() instanceof Zombie t)||t.getClass()!=Zombie.class||!a.onGround()||!t.onGround())return;
        var b=SkillAPI.getSkillsFrom(a);var i=b==null?null:b.getSkill(ID).orElse(null);
        if(!readySkill(i,d)||!pair(d,t,i,w,false)||!i.canActivateSkill(a,MODE)||i.onCoolDown(MODE)||!budget(d)
            ||!Float.isFinite(raw(d,i))||raw(d,i)>1024F)return;
        var lease=NativeSlot.choose(a,i,MODE,true);if(lease==null||!lease.temporary())return;
        float yaw=a.getYRot(), pitch=a.getXRot(),head=a.getYHeadRot();
        try{
            var plan=choose(d,t,w);if(plan==null)return;
            lease.perform(a,i,MODE,()->{
                var x=TensuraStorages.getAbilityFrom(a);int k=lease.index();
                if(x==null||k>=x.getAbilitySlots(lease.preset()).size())return false;
                var q=new Run(d,t,i,lease,x.getAbilitySlots(lease.preset()).get(k),plan);INPUT.set(q);
                try{
                    if(!live(q)||!plan.equals(actualPlan(d,t,w))||!budget(d))return false;
                    var chosen=Changeable.of(i);
                    if(SkillEvents.ACTIVATE_SKILL.invoker().activateSkill(chosen,a,k,MODE).isFalse()||chosen.get()!=i
                        ||!live(q)||!plan.equals(actualPlan(d,t,w))||!budget(d)||!a.onGround()||!i.canActivateSkill(a,MODE)||i.onCoolDown(MODE))return false;
                    q.authorized=true;i.onPressed(a,k,MODE);
                    if(q.paid&&q.landed&&q.finalMove&&q.moved==plan.steps.size()&&q.scanned==q.moved&&q.weapon&&q.post)
                        Combat.directOutcome(a,t,ID,true);
                    return q.finalMove;
                }catch(Declined invalid){return false;}
                finally{INPUT.remove();if(q.paid)RETRY.put(a,w.getGameTime()+60L);}
            });
        }finally{a.setYRot(yaw);a.setXRot(pitch);a.setYHeadRot(head);}
    }
    public static void body(LivingEntity a,ManasSkillInstance i,int mode,Runnable stock){
        var q=INPUT.get();if(q==null||q.a!=a){stock.run();return;}
        if(!q.authorized||q.entered||i!=q.i||mode!=MODE||!live(q)||!a.onGround()||!budget(q.a))throw new Declined();
        q.entered=true;stock.run();
    }
    public static boolean pay(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier stock){
        var q=INPUT.get();if(q==null||q.a!=a)return stock.getAsBoolean();
        if(!q.entered||q.paid||i!=q.i||mode!=MODE||!a.onGround()||!live(q)||!budget(q.a)||!q.plan.equals(actualPlan(q.a,q.t,q.w)))return true;
        var e=TensuraStorages.getExistenceFrom(a);if(e==null)return true;
        double mp=e.getMagicule(),ap=e.getAura();
        q.paid=!stock.getAsBoolean()&&TensuraStorages.getExistenceFrom(a)==e&&Math.abs(mp-e.getMagicule()-MP)<1e-6
            &&Math.abs(ap-e.getAura()-AP)<1e-6;
        return !q.paid;
    }
    public static BlockHitResult trace(Level w,Entity a,ClipContext.Fluid fluid,double r,Supplier<BlockHitResult> stock){
        var q=INPUT.get();if(q==null||q.a!=a)return stock.get();
        if(!q.entered||!q.paid||q.traced||!live(q)||w!=q.w||r!=RAY||fluid!=ClipContext.Fluid.NONE)throw new Declined();
        var b=stock.get();
        if(b.getType()!=HitResult.Type.BLOCK||b.getDirection()!=Direction.UP||!b.getBlockPos().equals(q.plan.hit)
            ||!same(b.getLocation(),q.plan.hitPoint))throw new Declined();
        q.traced=true;return b;
    }
    public static void step(LivingEntity a,double x,double y,double z,boolean last,Runnable stock){
        var q=INPUT.get();if(q==null||q.a!=a){stock.run();return;}
        if(!q.paid||!q.entered||!q.traced||!live(q)||q.finalMove||q.scanned!=q.moved
            ||last&&(q.moved!=q.plan.steps.size()||!q.reset||!q.unride)
            ||!last&&(q.moved>=q.plan.steps.size()||q.reset||q.unride))throw new Declined();
        var p=new Vec3(x,y,z);Vec3 expected=last?q.plan.end:q.plan.steps.get(q.moved);
        var prev=q.moved==0?q.plan.start:q.plan.steps.get(q.moved-1);
        if(!same(p,expected)||!same(a.position(),prev)||!legal(q.a,q.w,p)||!path(q.a,q.w,prev,p))throw new Declined();
        stock.run();if(!same(a.position(),expected)||!live(q))throw new Declined();
        if(last)q.finalMove=true;else q.moved++;
    }
    public static <E extends Entity> List<E> roster(LivingEntity a,ServerLevel w,Class<E> c,AABB b,Supplier<List<E>> stock){
        var q=INPUT.get();if(q==null||a!=q.a)return stock.get();
        if(!live(q)||w!=q.w||c!=LivingEntity.class||q.moved!=q.scanned+1||q.finalMove
            ||!b.equals(range(q.plan.steps.get(q.moved-1)))||!loaded(w,b))throw new Declined();
        var list=stock.get();q.scanned++;
        if(q.attempted||q.moved!=q.plan.originalAt){if(!list.isEmpty())throw new Declined();}
        else if(list.size()!=1||list.getFirst()!=q.t)throw new Declined();
        return list;
    }
    private static boolean rawLive(Run q){return q.paid&&q.attempted&&q.raw!=null&&q.scanned==q.moved&&live(q)&&q.moved==q.plan.originalAt;}
    public static boolean hurt(LivingEntity owner,LivingEntity t,DamageSource d,float n,BooleanSupplier stock){
        var q=INPUT.get();if(q==null||owner!=q.a)return stock.getAsBoolean();
        if(!q.paid||q.attempted||q.scanned!=q.moved||q.moved!=q.plan.originalAt||!live(q)||t!=q.t
            ||!(d instanceof TensuraDamageSource source)||!d.is(TensuraDamageTypes.MAGIC_GENERIC)
            ||source.tensura$getAbilityInstance()!=q.i||source.tensura$getAbilityMode()!=MODE
            ||source.tensura$getSkillType()!=Skill.SkillType.ULTIMATE||source.tensura$getElement()!=Element.FLAME
            ||d.getDirectEntity()!=q.a||d.getEntity()!=q.a||!Float.isFinite(n)||n!=raw(q.a,q.i)||n<=0||n>1024)return false;
        q.attempted=true;q.raw=d;q.struck=d;float before=t.getHealth();
        try{
            boolean ok=ScopedNativePegasusContactFrame.external(t,d,q.a,n,()->q.raw==d&&rawLive(q),stock);
            q.landed=ok&&t.getHealth()<before;q.killed=q.landed&&!t.isAlive();return ok;
        }finally{q.raw=null;}
    }
    public static boolean blocked(LivingEntity t,DamageSource d){var q=INPUT.get();return q!=null&&d!=null&&q.raw==d&&(t!=q.t||!rawLive(q));}
    public static boolean item(LivingEntity a,LivingEntity t,ItemStack item,BooleanSupplier stock){
        var q=INPUT.get();if(q==null||q.a!=a)return stock.getAsBoolean();
        if(t!=q.t||!q.attempted||q.weapon||!item.isEmpty()||!live(q))throw new Declined();
        q.weapon=true;return stock.getAsBoolean();
    }
    public static void post(ServerLevel w,Entity t,DamageSource d,ItemStack item,Runnable stock){
        var q=INPUT.get();if(q==null||d.getEntity()!=q.a){stock.run();return;}
        if(w!=q.w||t!=q.t||d!=q.struck||!q.weapon||q.post||!item.isEmpty()||!live(q))throw new Declined();
        q.post=true;stock.run();
    }
    public static void actorTail(LivingEntity a,boolean unride,Runnable stock){
        var q=INPUT.get();if(q==null||q.a!=a){stock.run();return;}
        if(!live(q)||q.moved!=q.plan.steps.size()||q.scanned!=q.moved||q.finalMove
            ||(unride?!q.reset||q.unride:q.reset))throw new Declined();
        stock.run();if(unride)q.unride=true;else q.reset=true;
    }
}
