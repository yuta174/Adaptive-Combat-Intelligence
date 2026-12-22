package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.ability.skill.Skill;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.storage.TensuraStorages;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Zombie;
import java.util.function.BooleanSupplier;

import io.github.manasmods.tensura.util.EnergyHelper;
import io.github.manasmods.tensura.util.ObjectSelectionHelper;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.WeakHashMap;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.core.BlockPos;

/** Selected Human Soul attacks. No trait assignment, item generation or warp input. */
public enum ScopedSoulAttacks implements AciApi.Adapter {
    BRAVERY("bravery","BraverySoulSkill",1,400D), JUSTICE("justice","JusticeSoulSkill",2,100D);
    public static final String PKG="com.github.hvnbael.trnightmare.ability.skill.intrinsic.humansoul.";
    public static final String FIST="com.github.hvnbael.trnightmare.entity.humansoul.BraveryFistEntity";
    private static final String MARK="tensura_aci_bravery_fist";
    public interface Woven {}
    public interface BodyHook {}
    final ResourceLocation id;
    final String type;final int modes;final double cost;
    ScopedSoulAttacks(String key,String type,int modes,double cost){
        id=ResourceLocation.parse("trnightmare:soul_"+key);this.type=PKG+type;this.modes=modes;this.cost=cost;
    }
    static ScopedSoulAttacks adapter(ManasSkillInstance i){
        if(!Settings.enabled||!Settings.verifiedDefaults||Settings.legacyNativeAdapters||!Settings.nightmaresMagic||
            !Settings.nativeSpellcraftPriority||!Settings.scopedSoulAttacks||i==null||!(i.getSkill() instanceof Woven))return null;
        var r=JUSTICE.id.equals(i.getSkillId())?JUSTICE:BRAVERY.id.equals(i.getSkillId())?BRAVERY:null;
        return r!=null&&i.getModes()==r.modes&&r.type.equals(i.getSkill().getClass().getName())&&VerifiedLanes.pinnedCore()
            &&StockCastOwnership.pinnedPair()&&OfflinePackProjectileProfile.matches()?r:null;
    }
    private static final class Native {
        static boolean exact(ScopedSoulAttacks r,Mob a,Mob t){
            if(com.github.hvnbael.trnightmare.ability.skill.intrinsic.humansoul.SoulAllies.isAlly(a,t))return false;
            if(r==BRAVERY){
                var c=com.github.hvnbael.trnightmare.ability.skill.intrinsic.humansoul.BraverySoulSkill.cfg();
                var state=TensuraStorages.getExistenceFrom(t);
                double boost=a.getAttributeValue(com.github.hvnbael.trnightmare.registry.NeoNightmareAttributes.SPIRITUAL_BOOST);
                return c!=null&&c.barragePunches==20&&c.punchIntervalTicks==2&&c.punchSpiritualDamage==20F&&
                    c.punchSpeed==1.6D&&c.targetRange==40&&c.antiHealTicks==200&&c.barrageMagiculeCost==400D&&
                    c.barrageCooldownSeconds==10&&state!=null&&Double.isFinite(boost)&&boost>0&&
                    Double.isFinite(state.getSpiritualHealth())&&state.getSpiritualHealth()>0&&
                    BodyHook.class.isAssignableFrom(com.github.hvnbael.trnightmare.entity.humansoul.BraveryFistEntity.class);
            }
            var c=com.github.hvnbael.trnightmare.ability.skill.intrinsic.humansoul.JusticeSoulSkill.CONFIG;
            return c!=null&&c.magiculeCostWeapon==100D&&c.verdictCooldown==2&&c.verdictCooldownMastered==1&&
                c.verdictTargetRange==48&&c.verdictBurstRadius==6&&c.beamRange==64&&c.verdictMagicDamage==200F&&
                c.spatialDamage==50F&&a.getAttributeValue(TensuraAttributes.WARP_SHOT)==0D;
        }
    }
    boolean permitted(Mob a,ManasSkillInstance i){
        return adapter(i)==this&&ScopedHumanSoulOwnership.genuine(a,i,id);
    }
    private boolean live(Mob a,Mob t,ManasSkillInstance i){
        if(t==null||t.getClass()!=Zombie.class||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()||
            !w.players().isEmpty()||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t||
            !permitted(a,i)||!ScopedNightmareSlotReactions.ordinary(a,t)||StockCastOwnership.blocksAci(t)||
            !Combat.ordinaryMovementMob(a)||Combat.operatorDisabled(a)||!Combat.eligibleBaseDelayedAttack(a,t)||
            (a.getClass()!=GoblinEntity.class&&!VerifiedLanes.fieldInput(a,t,i))||SpellcraftPriority.blocks(a)||
            a.getPersistentData().contains("trnightmare_taught_spells")||a.isBaby()||t.isBaby()||t.hasCustomName()||
            a.isSleeping()||a.isUsingItem()||a.isShiftKeyDown()||a.isPassenger()||a.isVehicle()||t.isVehicle()||
            t.isPassenger()||a.isInvulnerable()||a.hasInfiniteMaterials()||t.isInvulnerable()||!t.isPickable()||
            !a.hasLineOfSight(t)||a.distanceToSqr(t)>400||i.isToggled()||i.getParentSkill()!=null||
            !a.getMainHandItem().isEmpty()||!a.getOffhandItem().isEmpty()||!Native.exact(this,a,t))return false;
        var b=SkillAPI.getSkillsFrom(a);
        return b!=null&&b.getOwner()==a&&b==i.getOwningStorage()&&i.canInteractSkill(a)&&
            b.getLearnedSkills().stream().noneMatch(x->x!=i&&x.isToggled());
    }
    private boolean ready(Mob a,Mob t,ManasSkillInstance i){
        if(!live(a,t,i)||!a.onGround()||a.distanceToSqr(t)<16||a.distanceToSqr(t)>196||
            i.onCoolDown(0)||!i.canActivateSkill(a,0)||!(i.getSkill() instanceof Skill s)||
            !s.canLearnSkill(i,a)||s.getMagiculeCost(a,i,0)!=cost||s.getAuraCost(a,i,0)!=0||
            !(this==BRAVERY?"soul_bravery.barrage":"soul_justice.revolver").equals(s.getModeId(i,0))||
            !SkillAPI.getSkillsFrom(a).getHeldSkills().isEmpty())return false;
        var x=TensuraStorages.getExistenceFrom(a);double max=EnergyHelper.getMaxMagicule(a);
        return x!=null&&Double.isFinite(x.getMagicule())&&Double.isFinite(max)&&max>0&&Double.isFinite(x.getAura())&&
            x.getMagicule()>=cost+Math.max(1,max*.1)&&a.level().getEntitiesOfClass(LivingEntity.class,
            a.getBoundingBox().minmax(t.getBoundingBox()).inflate(3),e->e!=a&&e!=t&&e.isAlive()).isEmpty();
    }
    private boolean ray(Mob a,Mob t){
        if(this==BRAVERY)return ObjectSelectionHelper.getTargetingEntity(LivingEntity.class,a,40D,1D,false,true,false)==t;
        if(ObjectSelectionHelper.getTargetingEntity(a,48D,0D,false,false)!=t)return false;
        var w=(ServerLevel)a.level();var eye=a.getEyePosition();
        var far=eye.add(a.getViewVector(1F).scale(64));
        var area=new AABB(eye,far).inflate(7);
        if(!w.getWorldBorder().isWithinBounds(area)||!w.hasChunksAt(BlockPos.containing(area.minX,area.minY,area.minZ),
            BlockPos.containing(area.maxX,area.maxY,area.maxZ)))return false;
        var end=w.clip(new ClipContext(eye,far,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,a)).getLocation();
        return t.getBoundingBox().inflate(.3D).clip(eye,end).isPresent()&&w.getEntitiesOfClass(LivingEntity.class,
            new AABB(eye,end).inflate(7),x->x!=a&&x!=t&&x.isAlive()).isEmpty();
    }
    public int mode(){return 0;}
    public boolean pressed(){return true;}
    public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    public double priority(){return 76D;}
    public double range(Mob a,ManasSkillInstance i){return 14;}
    public int castTicks(Mob a,ManasSkillInstance i){return 0;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return t instanceof Mob m&&m==a.getTarget()&&ready(a,m,i);}
    static boolean candidate(Mob a,ManasSkillInstance i){
        var r=adapter(i);return r!=null&&r.eligible(a,a.getTarget(),i);
    }
    boolean aim(Mob a,LivingEntity t,ManasSkillInstance i){
        if(!(t instanceof Mob m)||!ready(a,m,i))return false;
        if(ACTIVE.get()==null){
            a.lookAt(Anchor.EYES,t.getBoundingBox().getCenter());a.setYHeadRot(a.getYRot());
        }
        return ray(a,m);
    }
    private static final class Claim {
        final ScopedSoulAttacks r;
        final Mob a,t;final ManasSkillInstance i;
        final int key;final ServerLevel w;final long now;
        final ArrayList<Entity> bodies=new ArrayList<>();
        boolean selected,entered,picked,attempted,paid,struck,complete,revoked;
        Claim(ScopedSoulAttacks r,Mob a,Mob t,ManasSkillInstance i,int key){
            this.r=r;this.a=a;this.t=t;this.i=i;this.key=key;w=(ServerLevel)a.level();now=w.getGameTime();
        }
        boolean same(){
            var bar=TensuraStorages.getAbilityFrom(a);
            return !revoked&&a.level()==w&&w.getGameTime()==now&&bar!=null&&bar.isAbilityInActivePreset(key,i.getSkill(),0)&&
                (paid?r.live(a,t,i):r.ready(a,t,i))&&r.ray(a,t);
        }
    }
    private static final ThreadLocal<Claim> ACTIVE=new ThreadLocal<>();
    private static final class Decline extends RuntimeException {Decline(){super(null,null,false,false);}}
    boolean press(Mob a,LivingEntity t,ManasSkillInstance i,int key,BooleanSupplier input){
        if(ACTIVE.get()!=null||!(t instanceof Mob foe)||!aim(a,t,i))return false;
        var c=new Claim(this,a,foe,i,key);ACTIVE.set(c);
        try{
            if(!input.getAsBoolean()||!c.paid||!c.picked||!SkillAPI.getSkillsFrom(a).getHeldSkills().isEmpty())return false;
            if(this==JUSTICE)return c.struck&&i.getCoolDown(0)==(i.isMastered(a)?1:2);
            if(c.revoked||c.bodies.size()!=20||i.getCoolDown(0)!=10||!c.same())return false;
            for(var p:c.bodies)if(p.isRemoved()||c.w.getEntity(p.getUUID())!=p||FISTS.get(p)==null)return false;
            for(var p:c.bodies)FISTS.get(p).live=true;
            return c.complete=true;
        }catch(Decline refused){return false;}
        finally{
            ACTIVE.remove();
            if(!c.complete)for(var p:c.bodies){FISTS.remove(p);p.discard();}
        }
    }
    public static boolean noHold(LivingEntity a,ManasSkill k,int mode){
        var c=ACTIVE.get();return c!=null&&c.a==a&&c.i.getSkill()==k&&mode==0;
    }
    public static Object selection(LivingEntity a,ManasSkillInstance i,Object result){
        var c=ACTIVE.get();if(c==null||c.a!=a)return result;
        if(c.i!=i||i!=result||c.selected||!c.same())throw new Decline();
        c.selected=true;return result;
    }
    public static void enter(Object provider,ManasSkillInstance i,LivingEntity a,int key,int mode){
        var c=ACTIVE.get();if(c==null||c.a!=a)return;
        if(!c.selected||c.entered||c.i!=i||mode!=0||key!=c.key||i.getSkill()!=provider||!c.same())throw new Decline();
        c.entered=true;
    }
    public static Entity pick(LivingEntity a,Entity t,boolean barrage){
        var c=ACTIVE.get();if(c==null||c.a!=a)return t;
        if(!c.entered||c.picked||barrage!=(c.r==BRAVERY)||c.paid==barrage||c.t!=t||!c.same())throw new Decline();
        c.picked=true;return t;
    }
    public static boolean pay(LivingEntity a,ManasSkillInstance i,int m,BooleanSupplier stock){
        var c=ACTIVE.get();if(c==null||c.a!=a)return stock.getAsBoolean();
        if(!c.entered||c.i!=i||c.attempted||m!=0||c.picked!=(c.r==BRAVERY)||!c.same())return true;
        c.attempted=true;var x=TensuraStorages.getExistenceFrom(a);
        double mp=x.getMagicule(),ap=x.getAura();
        if(stock.getAsBoolean())return true;
        c.paid=x==TensuraStorages.getExistenceFrom(a)&&Math.abs(mp-x.getMagicule()-c.r.cost)<=1e-6&&x.getAura()==ap;
        return !c.paid||!c.same();
    }
    public static boolean verdict(ManasSkillInstance i,LivingEntity a,LivingEntity t,float amount,int mode){
        var c=ACTIVE.get();if(c==null||c.a!=a)return true;
        if(c.i!=i||c.r!=JUSTICE||c.t!=t||mode!=0||amount!=200F||!c.paid||!c.picked||c.struck||!c.same())return false;
        return c.struck=true;
    }
    private static final class Fist {
        final WeakReference<Mob> a,t;final WeakReference<ManasSkillInstance> i;
        final long start,deadline;
        boolean live,spent;
        Fist(Claim c,int delay){
            a=new WeakReference<>(c.a);t=new WeakReference<>(c.t);i=new WeakReference<>(c.i);
            start=c.now;deadline=c.now+delay+40;
        }
        boolean bound(Entity e){
            var actor=a.get();var foe=t.get();var skill=i.get();
            return live&&!spent&&actor!=null&&foe!=null&&skill!=null&&e.level()==actor.level()&&
                e.level().getGameTime()>=start&&e.level().getGameTime()<=deadline&&
                BRAVERY.live(actor,foe,skill)&&actor.distanceToSqr(e)<=900&&foe.distanceToSqr(e)<=900;
        }
    }
    private static final WeakHashMap<Entity,Fist> FISTS=new WeakHashMap<>();
    public static boolean insert(LivingEntity a,LivingEntity t,int delay,double speed,Level w,Entity e,BooleanSupplier stock){
        var c=ACTIVE.get();if(c==null||a!=c.a)return stock.getAsBoolean();
        if(!c.paid||c.r!=BRAVERY||c.t!=t||w!=c.w||w!=e.level()||!(e instanceof BodyHook)||
            !FIST.equals(e.getClass().getName())||speed!=1.6D||delay!=4+c.bodies.size()*2||c.bodies.size()>=20||
            c.bodies.contains(e)||e.isRemoved()||!c.same())throw new Decline();
        c.bodies.add(e);
        FISTS.put(e,new Fist(c,delay));e.getPersistentData().putBoolean(MARK,true);
        if(!stock.getAsBoolean()||e.isRemoved()||!c.same())throw new Decline();
        return true;
    }
    public static boolean tick(Entity e){
        if(e.level().isClientSide())return true;
        var b=FISTS.get(e);
        if(b==null&&!e.getPersistentData().contains(MARK))return true;
        if(b!=null&&b.bound(e))return true;
        FISTS.remove(e);e.discard();return false;
    }
    public static boolean hit(Entity e,ServerLevel world,LivingEntity victim,LivingEntity source){
        var b=FISTS.get(e);
        if(b==null)return !e.getPersistentData().contains(MARK);
        if(world!=e.level()||b.t.get()!=victim||b.a.get()!=source||!b.bound(e)||
            victim.getBoundingBox().getCenter().distanceToSqr(e.position())>9)return false;
        return b.spent=true;
    }
    static void retarget(net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent event){
        if(event.isCanceled()||!(event.getEntity().level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        var who=event.getEntity();var next=event.getNewAboutToBeSetTarget();var c=ACTIVE.get();
        if(c!=null&&(who==c.a&&next!=c.t||who==c.t&&next!=c.a))c.revoked=true;
        for(var b:FISTS.values()){
            if(who==b.a.get()&&next!=b.t.get()||who==b.t.get()&&next!=b.a.get())b.live=false;
        }
    }
}
