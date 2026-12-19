package dev.tensura.aci;

import io.github.manasmods.manascore.attribute.api.ManasCoreAttributes;
import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.ability.TensuraSkill;
import io.github.manasmods.tensura.config.ability.skill.UniqueSkillConfig;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.data.TensuraBlockTags;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.EnergyHelper;
import io.github.manasmods.tensura.util.ObjectSelectionHelper;
import java.util.*;
import java.util.function.*;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;

public enum ScopedNativeBladeDashes implements AciApi.Adapter {
    MARTIAL("martial_master","MartialMasterSkill",1,15F),
    SHADOW("shadow_striker","ShadowStrikerSkill",3,0F);
    public static final String PACKAGE="io.github.manasmods.tensura.ability.skill.unique.";
    private static final int COST=100;
    public interface Hook {}
    private final ResourceLocation id;private final String nativeClass;private final int modes;private final float extra;
    ScopedNativeBladeDashes(String name,String nativeClass,int modes,float bonus){
        id=ResourceLocation.parse("tensura:"+name);this.nativeClass=PACKAGE+nativeClass;this.modes=modes;extra=bonus;
    }
    private static final class Profile {static final boolean MATCH=OfflinePackProjectileProfile.matches();}
    record Plan(Vec3 from,Vec3 end,Vec3 look,BlockPos hit){}
    private static final class Scope{
        final ScopedNativeBladeDashes lane;final Mob a,t;final ServerLevel w;final ManasSkillInstance i;final Plan p;final int key;
        final ItemStack sword;final float damage;final BooleanSupplier petalAuthority;
        final double rayReach;
        boolean entered,tried,paid,picked,hurt,hit,move,revoked;
        DamageSource source;
        Scope(ScopedNativeBladeDashes r,Mob a,Mob t,ManasSkillInstance i,int k,Plan p){
            this(r,a,t,i,k,p,15D,power(r,a),null);
        }
        Scope(ScopedNativeBladeDashes r,Mob a,Mob t,ManasSkillInstance i,int k,Plan p,double ray,float amount,BooleanSupplier v){
            lane=r;this.a=a;this.t=t;this.i=i;key=k;this.p=p;w=(ServerLevel)a.level();sword=a.getMainHandItem();
            damage=amount;rayReach=ray;petalAuthority=v;
        }
    }
    private static final ThreadLocal<Scope> ACTIVE=new ThreadLocal<>();
    private static final Map<Mob,Long> NEXT=new WeakHashMap<>();

    static ScopedNativeBladeDashes adapter(ManasSkillInstance i){
        if(i==null||!Settings.enabled||!Settings.verifiedDefaults||!Settings.coreBladeDashes||Settings.legacyNativeAdapters
            ||!Profile.MATCH||!VerifiedLanes.pinnedCore()||!StockCastOwnership.pinnedPair()||!(i.getSkill() instanceof Hook))return null;
        for(var r:values())if(r.modes==i.getModes()&&r.id.equals(i.getSkillId())&&i.getSkill().getClass().getName().equals(r.nativeClass))return r;
        return null;
    }
    private static boolean config(ScopedNativeBladeDashes r,Mob a,ManasSkillInstance i){
        if(!(i.getSkill() instanceof TensuraSkill s)||s.getMagiculeCost(a,i,0)!=0D||s.getAuraCost(a,i,0)!=COST)return false;
        var c=ConfigRegistry.getConfig(UniqueSkillConfig.class);
        if(r==MARTIAL)return c.MartialMaster!=null&&c.MartialMaster.auraCost==COST&&c.MartialMaster.ultraDistance==15D
            &&c.MartialMaster.ultraDistanceMastered==20D&&c.MartialMaster.ultraDamage==15F&&c.MartialMaster.ultraDamageMastered==75F;
        return c.ShadowStriker!=null&&c.ShadowStriker.auraCost==COST&&c.ShadowStriker.ultraDistance==15D
            &&c.ShadowStriker.ultraDistanceMastered==20D&&c.ShadowStriker.ultraDamage==0F&&c.ShadowStriker.ultraDamageMastered==70F;
    }
    private static float power(ScopedNativeBladeDashes r,Mob a){
        if(!a.getAttributes().hasAttribute(Attributes.ATTACK_DAMAGE)
            ||!a.getAttributes().hasAttribute(ManasCoreAttributes.CRITICAL_DAMAGE_MULTIPLIER))return Float.NaN;
        return r.extra+(float)(a.getAttributeValue(Attributes.ATTACK_DAMAGE)*a.getAttributeValue(ManasCoreAttributes.CRITICAL_DAMAGE_MULTIPLIER));
    }
    static boolean sword(Mob a){
        var stack=a.getMainHandItem();
        return stack.is(Items.IRON_SWORD)&&!stack.isEnchanted()&&!stack.isEmpty()&&a.getOffhandItem().isEmpty();
    }
    private static boolean live(ScopedNativeBladeDashes r,Mob a,Mob t,ManasSkillInstance i){
        if(r==null||adapter(i)!=r||a.getClass()!=GoblinEntity.class||t.getClass()!=Zombie.class
            ||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()||t.level()!=w
            ||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t||!a.isAlive()||!t.isAlive()
            ||a.isRemoved()||t.isRemoved()||a.isBaby()||t.isBaby()||a.isNoAi()||t.isNoAi()
            ||a.isPassenger()||a.isVehicle()||t.isPassenger()||t.isVehicle()||a.isInLiquid()||t.isInLiquid()
            ||a.isUsingItem()||a.isSleeping()||a.isShiftKeyDown()||a.getTarget()!=t||t.getTarget()!=a||!a.hasLineOfSight(t)
            ||t.isInvulnerable()||!t.isPickable()||!Combat.eligibleBaseDelayedAttack(a,t)||StockCastOwnership.blocksAci(a)
            ||NativeOrigins.changing(a)||NativeOrigins.changing(t)||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)
            ||!NativeOwnership.singleOwnerLane(a,t,null)||SerpentLance.summoned(a)||SerpentLance.summoned(t)
            ||w.getNearestPlayer(a,64)!=null||w.getNearestPlayer(t,64)!=null||a.distanceToSqr(t)>100D
            ||i.isTemporarySkill()||i.isSubInstance()||i.shouldRemove()||i.isToggled()||i.isMastered(a)||i.getMastery()<0
            ||!i.canInteractSkill(a)||!i.canActivateSkill(a,0)||i.onCoolDown(0)||!config(r,a,i)||!sword(a))return false;
        var skills=SkillAPI.getSkillsFrom(a);
        return skills!=null&&skills.getSkill(r.id).orElse(null)==i;
    }
    private static boolean budget(Mob a){
        var x=TensuraStorages.getExistenceFrom(a);double max=EnergyHelper.getMaxAura(a);
        return x!=null&&Double.isFinite(max)&&max>0&&Double.isFinite(x.getMagicule())&&Double.isFinite(x.getAura())
            &&x.getAura()>=COST+Math.max(1D,max*.1);
    }
    private static boolean loaded(ServerLevel w,AABB b){
        return w.getWorldBorder().isWithinBounds(b)&&DirectVoiceCannon.loaded(w,
            new Vec3(b.minX,b.minY,b.minZ),new Vec3(b.maxX,b.maxY,b.maxZ));
    }
    private static boolean floor(ServerLevel w,Mob a,Vec3 at){
        var p=BlockPos.containing(at.add(0,.01,0));var soil=p.below();
        var body=a.getBoundingBox().move(at.subtract(a.position()));
        if(!loaded(w,body.inflate(.05))||!w.getFluidState(p).isEmpty()||!w.getFluidState(soil).isEmpty()
            ||w.getBlockState(p).is(TensuraBlockTags.SKILL_NOT_TELEPORTABLE)
            ||w.getBlockState(soil).is(TensuraBlockTags.SKILL_NOT_TELEPORTABLE)
            ||!w.getBlockState(soil).isFaceSturdy(w,soil,Direction.UP))return false;
        return !w.getBlockCollisions(a,body.deflate(.001)).iterator().hasNext();
    }
    static boolean safe(ServerLevel w,Mob a,Mob foe,Plan p,boolean requireContact){
        Vec3 from=p.from,end=p.end;
        double length=from.distanceTo(end);if(!Double.isFinite(length)||length<3||length>13||Math.abs(end.y-from.y)>.10
            ||!loaded(w,new AABB(from,end).inflate(4D,3D,4D)))return false;
        if(!w.noCollision(a,a.getBoundingBox().move(end.subtract(from)))||!floor(w,a,end))return false;
        boolean reachable=false;
        double r=Math.max(2D,a.getAttributeValue(Attributes.ENTITY_INTERACTION_RANGE));
        if(!Double.isFinite(r)||r>3.5D)return false;
        for(int k=1;k<=Math.ceil(length*2D);k++)if(!floor(w,a,from.lerp(end,Math.min(1D,k/(length*2D)))))return false;
        Vec3 start=from.add(0,a.getBbHeight()/2F,0),v=end.subtract(start);
        for(int k=1;k<Math.floor(v.length());k++){
            var visit=start.add(v.normalize().scale(k));
            if(new AABB(ObjectSelectionHelper.getBlockPos(visit)).inflate(r).intersects(foe.getBoundingBox())){reachable=true;break;}
        }
        return !requireContact||reachable;
    }
    static Plan nativePlan(Mob a,Mob t,double reach){
        var w=(ServerLevel)a.level();Vec3 from=a.position(),eye=a.getEyePosition(),look=a.getLookAngle();
        if(!loaded(w,new AABB(eye,eye.add(look.scale(reach))).inflate(4D)))return null;
        var hit=ObjectSelectionHelper.getPlayerPOVHitResult(w,a,ClipContext.Fluid.NONE,ClipContext.Block.COLLIDER,reach);
        if(hit.getType()!=HitResult.Type.BLOCK||hit.getDirection()!=Direction.UP)return null;
        var q=hit.getBlockPos().relative(hit.getDirection());
        var p=new Plan(from,ObjectSelectionHelper.getFloorPos(w.getBlockState(q).canBeReplaced()?q:q.above()),look,hit.getBlockPos());
        return safe(w,a,t,p,true)?p:null;
    }
    private static boolean start(ScopedNativeBladeDashes r,Mob a,Mob t,ManasSkillInstance i){
        if(!live(r,a,t,i)||!a.onGround()||!t.onGround()||t.invulnerableTime>=40
            ||a.level().getGameTime()<NEXT.getOrDefault(a,0L)||!budget(a))return false;
        float d=power(r,a);
        if(!Float.isFinite(d)||d<=0F||d>128F||!a.getAttributes().hasAttribute(Attributes.ENTITY_INTERACTION_RANGE))return false;
        double dist=a.distanceToSqr(t);
        return dist>=9D&&dist<=81D&&Math.abs(a.getY()-t.getY())<.1;
    }
    static Plan aimPlan(Mob a,Mob t,double reach){
        var line=t.position().subtract(a.position()).normalize();var side=new Vec3(-line.z,0,line.x);
        for(double ahead:new double[]{3.1,4.1})for(double lateral:new double[]{.9,-.9,1.4,-1.4,0D}){
            var aim=t.position().add(line.scale(ahead)).add(side.scale(lateral)).add(0,-.02,0);
            a.lookAt(Anchor.EYES,aim);a.setYHeadRot(a.getYRot());
            var p=nativePlan(a,t,reach);if(p!=null)return p;
        }
        return null;
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        var r=adapter(i);if(!(a.getTarget() instanceof Mob t)||!start(r,a,t,i))return false;
        float yaw=a.getYRot(),pitch=a.getXRot(),head=a.getYHeadRot();
        try{return aimPlan(a,t,15D)!=null;}finally{a.setYRot(yaw);a.setXRot(pitch);a.setYHeadRot(head);}
    }
    static boolean aim(Mob a,LivingEntity t,ManasSkillInstance i){
        var r=adapter(i);return t instanceof Mob foe&&start(r,a,foe,i)&&aimPlan(a,foe,15D)!=null;
    }
    public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    public int mode(){return 0;}
    public double priority(){return 75;}
    public double range(Mob a,ManasSkillInstance i){return 9;}
    public int castTicks(Mob a,ManasSkillInstance i){return 0;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return a.getTarget()==t&&candidate(a,i);}
    public boolean pressed(){return true;}

    static boolean press(ScopedNativeBladeDashes r,Mob a,LivingEntity target,ManasSkillInstance i,int key,BooleanSupplier original){
        if(ACTIVE.get()!=null||!(target instanceof Mob t)||!start(r,a,t,i))return false;
        var plan=aimPlan(a,t,15D);if(plan==null)return false;
        var f=new Scope(r,a,t,i,key,plan);ACTIVE.set(f);
        try{
            boolean invoked=original.getAsBoolean();
            return invoked&&f.paid&&(f.hit||f.move);
        }finally{ACTIVE.remove();}
    }
    private static boolean current(Scope f){
        var slots=TensuraStorages.getAbilityFrom(f.a);
        return !f.revoked&&f.a.level()==f.w&&f.a.position().distanceToSqr(f.p.from)<1e-8
            &&f.a.getLookAngle().distanceToSqr(f.p.look)<1e-8&&slots!=null
            &&slots.isAbilityInActivePreset(f.key,f.i.getSkill(),0)&&f.a.getMainHandItem()==f.sword
            &&(f.petalAuthority!=null?f.petalAuthority.getAsBoolean():live(f.lane,f.a,f.t,f.i));
    }
    public static boolean entry(LivingEntity a,ManasSkillInstance i,int key,int mode){
        var f=ACTIVE.get();if(f==null||f.a!=a)return true;
        if(f.entered||i!=f.i||key!=f.key||mode!=0||!current(f))return false;
        f.entered=true;return true;
    }
    public static boolean debit(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier original){
        var f=ACTIVE.get();if(f==null||f.a!=a)return original.getAsBoolean();
        var p=f.entered&&!f.tried&&f.i==i&&mode==0&&current(f)&&f.petalAuthority==null&&budget(f.a)?nativePlan(f.a,f.t,f.rayReach):null;
        if(p==null||!p.equals(f.p))return true;
        f.tried=true;NEXT.put(f.a,f.w.getGameTime()+100L);
        var x=TensuraStorages.getExistenceFrom(a);double ap=x.getAura(),mp=x.getMagicule();
        boolean rejected=original.getAsBoolean();
        f.paid=!rejected&&TensuraStorages.getExistenceFrom(a)==x&&Math.abs(ap-x.getAura()-COST)<1e-6&&x.getMagicule()==mp;
        return !f.paid;
    }
    static boolean petalRelease(Mob a,Mob t,ManasSkillInstance i,int key,Plan plan,double reach,float damage,
                                BooleanSupplier authority,Runnable original){
        if(ACTIVE.get()!=null)return false;
        var f=new Scope(null,a,t,i,key,plan,reach,damage,authority);
        if(!current(f))return false;
        f.entered=true;ACTIVE.set(f);
        try{original.run();return f.paid&&f.hit;}
        finally{ACTIVE.remove();}
    }
    public static boolean petalDebit(LivingEntity a,double ap,double mp,double expected,BooleanSupplier original){
        var f=ACTIVE.get();if(f==null||f.a!=a)return original.getAsBoolean();
        if(f.petalAuthority==null||!f.entered||f.tried||mp!=0||ap!=expected||!current(f))return true;
        var fresh=nativePlan(f.a,f.t,f.rayReach);
        var x=TensuraStorages.getExistenceFrom(a);double max=EnergyHelper.getMaxAura(a);
        if(fresh==null||!fresh.equals(f.p)||x==null||!Double.isFinite(max)||max<=0
            ||!Double.isFinite(x.getMagicule())||!Double.isFinite(x.getAura())||x.getAura()<ap+Math.max(1D,max*.1))return true;
        f.tried=true;double aura=x.getAura(),magic=x.getMagicule();
        f.paid=!original.getAsBoolean()&&TensuraStorages.getExistenceFrom(a)==x
            &&Math.abs(aura-x.getAura()-ap)<1e-6&&magic==x.getMagicule();
        return !f.paid;
    }
    public static <T extends Entity> List<T> pick(Level w,Predicate<? super T> nativePredicate,Function<Predicate<? super T>,List<T>> original){
        var f=ACTIVE.get();if(f==null)return original.apply(nativePredicate);
        if(!f.paid||f.picked||w!=f.w||!current(f))return List.of();
        var opted=original.apply(t->t==f.t&&nativePredicate.test(t));
        if(!opted.isEmpty())f.picked=true;
        return opted;
    }
    private static boolean source(Scope f,DamageSource s){
        return s!=null&&s.getEntity()==f.a&&s.getDirectEntity()==f.a
            &&s.is(f.petalAuthority==null?DamageTypes.MOB_ATTACK:io.github.manasmods.tensura.damage.TensuraDamageTypes.HAZY_BLOSSOM_THRUST)
            &&s instanceof TensuraDamageSource d&&d.tensura$getAbilityInstance()==f.i&&d.tensura$getAbilityMode()==0;
    }
    public static boolean hurt(LivingEntity t,DamageSource d,float damage,BooleanSupplier original){
        var f=ACTIVE.get();if(f==null)return original.getAsBoolean();
        if(!f.paid||!f.picked||f.hurt||t!=f.t||!current(f)||!source(f,d)||damage!=f.damage||t.invulnerableTime>=40)return false;
        f.hurt=true;f.source=d;f.hit=original.getAsBoolean();return f.hit;
    }
    public static boolean wear(LivingEntity t,LivingEntity a,ItemStack sword){
        var f=ACTIVE.get();
        // Native sword wear remains payable if this exact admitted hit killed its foe.
        return f==null||f.hit&&t==f.t&&a==f.a&&sword==f.sword&&a.getMainHandItem()==sword
            &&a.isAlive()&&a.level()==f.w&&f.w.getEntity(a.getUUID())==a;
    }
    public static boolean after(Entity t,LivingEntity a,DamageSource source,ItemStack sword){
        var f=ACTIVE.get();
        return f==null||f.hit&&t==f.t&&(a==null||a==f.a)&&(source==null||source==f.source)
            &&sword==f.sword&&current(f);
    }
    public static boolean iframes(LivingEntity t,int ticks){
        var f=ACTIVE.get();
        return f==null||ticks==40&&f.hit&&t==f.t&&current(f);
    }
    public static boolean movement(LivingEntity a){
        var f=ACTIVE.get();
        return f==null||a!=f.a||f.paid&&f.hurt&&f.hit&&!f.move&&current(f)&&safe(f.w,f.a,f.t,f.p,false);
    }
    public static void move(LivingEntity a,Vec3 p,Runnable original){
        var f=ACTIVE.get();if(f==null||a!=f.a){original.run();return;}
        if(!f.p.end.equals(p)||!movement(a))return;
        f.move=true;original.run();
    }
    static void target(LivingChangeTargetEvent e){
        var f=ACTIVE.get();
        if(f!=null&&!e.isCanceled()&&(e.getEntity()==f.a&&e.getNewAboutToBeSetTarget()!=f.t
            ||e.getEntity()==f.t&&e.getNewAboutToBeSetTarget()!=f.a))f.revoked=true;
    }
    static void leave(net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent e){
        var f=ACTIVE.get();if(f!=null&&(e.getEntity()==f.a||e.getEntity()==f.t))f.revoked=true;
    }
}
