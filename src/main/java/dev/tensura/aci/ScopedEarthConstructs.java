package dev.tensura.aci;

import com.github.hvnbael.trnightmare.ability.magic.misc.AnimateEarthMagic;
import com.github.hvnbael.trnightmare.ability.magic.misc.CoreOverchargeMagic;
import com.github.hvnbael.trnightmare.config.ability.magic.GolemancyConfig;
import com.github.hvnbael.trnightmare.feature.golemancy.*;
import com.github.hvnbael.trnightmare.registry.GolemancyRegistry;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.manascore.skill.impl.TickingSkill;
import io.github.manasmods.tensura.ability.magic.Magic;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import io.github.manasmods.tensura.util.EnergyHelper;
import java.lang.ref.WeakReference;
import java.util.*;
import java.util.function.*;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/** Native no-slot Earth summon and the same native-owned construct's genuine temporary overcharge. */
public enum ScopedEarthConstructs implements AciApi.Adapter {
    EARTH("animate_earth","com.github.hvnbael.trnightmare.ability.magic.misc.AnimateEarthMagic",20,600D,4),
    OVERCHARGE("core_overcharge","com.github.hvnbael.trnightmare.ability.magic.misc.CoreOverchargeMagic",1,500D,30),
    COMMAND("command_golem","com.github.hvnbael.trnightmare.ability.magic.misc.CommandGolemMagic",1,20D,1);
    public interface EarthSpot {BlockPos aci$earthSpot(ServerLevel w,LivingEntity a);}
    private static final String MARK="tensura_aci_scoped_earth_construct";
    private static final ResourceLocation SPEED=ResourceLocation.parse("trnightmare:golem_overcharge_speed"),
        DAMAGE=ResourceLocation.parse("trnightmare:golem_overcharge_damage");
    private static final double RANGE=24D,COMMAND_RANGE=32D;
    private static final int LIFE=1200,ASSEMBLE=40,BOOST=300;
    private static final class Profile {
        static final boolean PIN=VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()
            &&OfflinePackProjectileProfile.matchesManifest("/aci/profiles/skeleton-250.sha256",68);
    }
    private static final class Declined extends RuntimeException{Declined(){super(null,null,false,false);}}
    private static final class Body {
        final WeakReference<Mob> actor,foe;final WeakReference<ManasSkillInstance> source;final ServerLevel w;
        final long created;final UUID ownerId;
        boolean armed,spent,boosted,ordered;
        WeakReference<ManasSkillInstance> commandSkill;
        long nativeStallAt=-1;
        AttributeModifier speed,damage;
        Body(Frame f){
            actor=new WeakReference<>(f.a);foe=new WeakReference<>(f.t);source=new WeakReference<>(f.i);w=f.w;
            created=w.getGameTime();ownerId=f.a.getUUID();
        }
    }
    private static final class Hold {
        final WeakReference<Mob> t;final WeakReference<ManasSkillInstance> i;final int key;final ScopedEarthConstructs r;
        final TickingSkill h;int n=-1;long when=-1;
        Hold(Mob t,ManasSkillInstance i,int key,ScopedEarthConstructs r,TickingSkill h){
            this.t=new WeakReference<>(t);this.i=new WeakReference<>(i);this.key=key;this.r=r;this.h=h;
        }
    }
    private static final class Frame {
        final ScopedEarthConstructs r;final Mob a,t;final ManasSkillInstance i;final ServerLevel w;
        final int key,tick;
        BlockPos spot;
        EarthGolemEntity golem;
        Body body;
        boolean entered,attempted,paid,performed,completion,overcharge,issuing,commandInProgress,targetAccepted;
        Frame(ScopedEarthConstructs r,Mob a,Mob t,ManasSkillInstance i,int key,int tick){
            this.r=r;this.a=a;this.t=t;this.i=i;this.key=key;this.tick=tick;w=(ServerLevel)a.level();
        }
        boolean slot(){var s=TensuraStorages.getAbilityFrom(a);return s!=null&&s.isAbilityInActivePreset(key,i.getSkill(),r.mode());}
    }
    private static final ThreadLocal<Frame> INPUT=new ThreadLocal<>();
    private static final WeakHashMap<Mob,Hold> HOLDS=new WeakHashMap<>();
    private static final WeakHashMap<Mob,Long> NEXT=new WeakHashMap<>();
    private static final WeakHashMap<EarthGolemEntity,Body> BODIES=new WeakHashMap<>();
    private final ResourceLocation id;private final String type;private final int ticks,cd;private final double price;
    ScopedEarthConstructs(String name,String type,int ticks,double price,int cd){
        id=ResourceLocation.fromNamespaceAndPath("trnightmare",name);this.type=type;this.ticks=ticks;this.price=price;this.cd=cd;
    }

    static ScopedEarthConstructs adapter(ManasSkillInstance i){
        if(i==null||!Settings.enabled||!Settings.verifiedDefaults||!Settings.nightmaresMagic||!Settings.scopedEarthConstructs||Settings.legacyNativeAdapters
            ||!Profile.PIN)return null;
        for(var r:values())if(r.id.equals(i.getSkillId())&&r.type.equals(i.getSkill().getClass().getName())&&i.getModes()==(r==COMMAND?5:1))return r;
        return null;
    }
    private static boolean config(){
        var c=GolemancyConfig.get();
        return c.animateEarthCastSeconds==1&&c.animateEarthCooldownSeconds==4&&c.animateEarthCost==600D&&c.animateEarthLifeSeconds==60
            &&c.animateEarthRange==RANGE&&c.animateEarthMax==2&&c.followDistance==6D&&c.teleportDistance==32D
            &&c.commandRange==COMMAND_RANGE&&c.overchargeCost==500D&&c.overchargeCooldownSeconds==30&&c.overchargeSeconds==15
            &&c.overchargeStallSeconds==10D&&c.overchargeSpeedBonus==.5D&&c.overchargeDamageBonus==.75D;
    }
    private static boolean finite(Vec3 p){return Double.isFinite(p.x)&&Double.isFinite(p.y)&&Double.isFinite(p.z);}
    private static boolean loaded(ServerLevel w,AABB b){
        return finite(new Vec3(b.minX,b.minY,b.minZ))&&finite(new Vec3(b.maxX,b.maxY,b.maxZ))
            &&b.minY>=w.getMinBuildHeight()&&b.maxY<w.getMaxBuildHeight()&&w.getWorldBorder().isWithinBounds(b)
            &&w.hasChunksAt(BlockPos.containing(b.minX,b.minY,b.minZ),BlockPos.containing(b.maxX,b.maxY,b.maxZ));
    }
    private static boolean encounter(Mob a,Mob t,ServerLevel w){
        return a.getClass()==GoblinEntity.class&&t.getClass()==Zombie.class&&a.level()==w&&t.level()==w&&w.getServer().isSameThread()
            &&w.getEntity(a.getUUID())==a&&w.getEntity(t.getUUID())==t&&a.isAlive()&&t.isAlive()&&!a.isBaby()&&!t.isBaby()
            &&!a.isNoAi()&&!t.isNoAi()&&!a.isPassenger()&&!a.isVehicle()&&!t.isPassenger()&&!t.isVehicle()
            &&!a.isInLiquid()&&!t.isInLiquid()&&!t.isInvulnerable()&&!a.hasInfiniteMaterials()&&w.getDifficulty()!=Difficulty.HARD
            &&a.getTarget()==t&&t.getTarget()==a&&a.canAttack(t)&&t.canAttack(a)&&Combat.eligibleBaseDelayedAttack(a,t)
            &&NativeOwnership.confirmedUnowned(a)&&NativeOwnership.confirmedUnowned(t)&&NativeOwnership.singleOwnerLane(a,t,null)
            &&!SerpentLance.summoned(a)&&!SerpentLance.summoned(t)&&!NativeOrigins.changing(a)&&!NativeOrigins.changing(t)
            &&w.getNearestPlayer(a,48)==null&&w.getNearestPlayer(t,48)==null
            &&loaded(w,new AABB(a.getEyePosition(),t.getEyePosition()).inflate(2D));
    }
    private static boolean nativeMemory(Mob a,Mob t){
        return (a.getLastHurtByMob()==t&&a.getLastHurtByMobTimestamp()>0&&a.tickCount-a.getLastHurtByMobTimestamp()<=80)
            ||(a.getLastHurtMob()==t&&a.getLastHurtMobTimestamp()>0&&a.tickCount-a.getLastHurtMobTimestamp()<=80);
    }
    private static boolean learned(Mob a,ManasSkillInstance i,ScopedEarthConstructs r){
        var book=SkillAPI.getSkillsFrom(a);
        return adapter(i)==r&&book!=null&&book.getSkill(r.id).orElse(null)==i
            &&!i.isTemporarySkill()&&!i.isSubInstance()&&!i.shouldRemove()&&!i.isToggled()&&Double.isFinite(i.getMastery())&&i.getMastery()>=0D;
    }
    private static boolean ready(ScopedEarthConstructs r,Mob a,Mob t,ManasSkillInstance i){
        if(!(a.level() instanceof ServerLevel w)||!encounter(a,t,w)||!learned(a,i,r)||!config()||a.isSleeping()||a.isUsingItem()
            ||a.isShiftKeyDown()||StockCastOwnership.blocksAci(a)||i.isMastered(a)||i.onCoolDown(r.mode())||!i.canInteractSkill(a)||!i.canActivateSkill(a,r.mode())
            ||a.distanceToSqr(t)<4D||a.distanceToSqr(t)>16D*16D||!a.hasLineOfSight(t))return false;
        var m=(Magic)i.getSkill();
        return a.getUseItem().isEmpty()&&a.getAttributes().hasAttribute(TensuraAttributes.MAGIC_COST_MULTIPLIER)
            &&a.getAttributeValue(TensuraAttributes.MAGIC_COST_MULTIPLIER)==1D&&m.getCastingTime(i,a)==r.ticks&&m.getMagiculeCost(a,i,r.mode())==r.price&&m.getAuraCost(a,i,r.mode())==0D;
    }
    private static boolean funds(Mob a,ScopedEarthConstructs r){
        var x=TensuraStorages.getExistenceFrom(a);double max=EnergyHelper.getMaxMagicule(a);
        return x!=null&&Double.isFinite(max)&&max>0D&&Double.isFinite(x.getMagicule())&&Double.isFinite(x.getAura())
            &&x.getMagicule()>=r.price+Math.max(1D,max*.10D);
    }
    private static List<EarthGolemEntity> stockEarths(ServerLevel w,Mob a){
        return w.getEntitiesOfClass(EarthGolemEntity.class,a.getBoundingBox().inflate(128D),p->p.isAlive()&&p.isOwnedBy(a));
    }
    private static boolean same(EarthGolemEntity p,Body b){
        var a=b.actor.get();var i=b.source.get();var x=TensuraStorages.getExistenceFrom(p);
        return a!=null&&i!=null&&learned(a,i,EARTH)&&a.isAlive()&&a.level()==b.w&&b.w.getEntity(a.getUUID())==a
            &&p.getClass()==EarthGolemEntity.class&&p.level()==b.w&&p.isAlive()&&!p.isRemoved()&&b.w.getEntity(p.getUUID())==p
            &&p.owner()==a&&p.isOwnedBy(a)&&a.getUUID().equals(p.ownerId())&&x!=null&&a.getUUID().equals(x.getPermanentOwner())
            &&x.getTemporaryOwner()==null&&x.getSummoner()==null&&!p.isAwakened()&&!p.isSplit()&&!p.isPuppet()&&!p.usesSlot()
            &&ownOrder(p,b)&&p.tier()==GolemCoreTier.byTier(1)
            &&p.life()>=0&&p.life()<LIFE&&loaded(b.w,p.getBoundingBox().inflate(2D));
    }
    private static EarthGolemEntity ownedBody(Mob a,Mob t,ScopedEarthConstructs r){
        EarthGolemEntity found=null;
        for(var entry:BODIES.entrySet()){
            var p=entry.getKey();var b=entry.getValue();
            if(p!=null&&b.armed&&!b.spent&&b.actor.get()==a&&b.foe.get()==t&&same(p,b)){
                if(found!=null)return null;found=p;
            }
        }
        if(found==null||r!=OVERCHARGE)return found;
        var b=BODIES.get(found);
        return !b.boosted&&found.getTarget()==t&&found.wantsToAttack(t)&&found.assembleTicks()==0&&!found.isDormant()
            &&!found.isStalled()&&!found.isOvercharged()&&found.life()<=LIFE-BOOST-200&&a.distanceToSqr(found)<10D*10D
            &&found.distanceToSqr(t)<8D*8D&&modifier(found,SPEED)==null&&modifier(found,DAMAGE)==null?found:null;
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        var r=adapter(i);
        if(r==null||!(a.getTarget() instanceof Mob t)||!ready(r,a,t,i)||!funds(a,r)
            ||a.level().getGameTime()<NEXT.getOrDefault(a,0L))return false;
        if(r==OVERCHARGE)return ownedBody(a,t,r)!=null;
        if(r==COMMAND)return commandBody(a,t,(ServerLevel)a.level())!=null;
        return i.getSkill() instanceof EarthSpot&&nativeMemory(a,t)&&stockEarths((ServerLevel)a.level(),a).isEmpty();
    }
    static boolean aim(Mob a,LivingEntity target,ManasSkillInstance i){
        var r=adapter(i);if(r==null||!(target instanceof Mob t)||a.getTarget()!=t||!candidate(a,i))return false;
        if(r==EARTH){
            var delta=t.position().subtract(a.position());var anchor=a.position().add(delta.x*.53D,-.12D,delta.z*.53D);
            a.lookAt(Anchor.EYES,anchor);
        }else if(r==COMMAND){
            a.lookAt(Anchor.EYES,t.getBoundingBox().getCenter());
        }else{
            var p=ownedBody(a,t,r);if(p==null)return false;
            a.lookAt(Anchor.EYES,p.getBoundingBox().getCenter());
        }
        a.setYHeadRot(a.getYRot());return plan(r,a,t,i)!=null;
    }
    private static Vec3 center(BlockPos b){return Vec3.atBottomCenterOf(b);}
    private static boolean floor(ServerLevel w,Mob a,Mob t,BlockPos b){
        if(b==null||b.equals(a.blockPosition())||center(b).distanceToSqr(a.position())<1D||center(b).distanceToSqr(t.position())>10D*10D)
            return false;
        var p=center(b);var box=GolemancyRegistry.EARTH_GOLEM.get().getDimensions().makeBoundingBox(p.x,p.y,p.z);
        if(!loaded(w,box.inflate(.35D))||!w.noCollision(box)||!w.getEntitiesOfClass(Entity.class,box.inflate(.15D)).isEmpty())return false;
        var below=b.below();return w.getFluidState(below).isEmpty()&&w.getFluidState(b).isEmpty()
            &&w.getBlockState(below).isFaceSturdy(w,below,Direction.UP);
    }
    private static Object plan(ScopedEarthConstructs r,Mob a,Mob t,ManasSkillInstance i){
        var w=(ServerLevel)a.level();var eye=a.getEyePosition();
        if(!loaded(w,new AABB(eye,eye.add(a.getViewVector(1F).scale(r==EARTH?RANGE:COMMAND_RANGE))).inflate(4D)))return null;
        if(r==EARTH){
            if(!(i.getSkill() instanceof EarthSpot access)||!stockEarths(w,a).isEmpty())return null;
            var b=access.aci$earthSpot(w,a);return floor(w,a,t,b)?b:null;
        }
        if(r==COMMAND){
            var p=commandBody(a,t,w);
            return p!=null&&GolemCommands.lookedAtTarget(a,COMMAND_RANGE)==t?p:null;
        }
        var p=ownedBody(a,t,r);
        return p!=null&&GolemCommands.lookedAtConstruct(a,COMMAND_RANGE)==p?p:null;
    }
    @Override public AciApi.Role role(){return AciApi.Role.CONTROL;}
    @Override public int mode(){return this==COMMAND?2:0;}
    private int terminal(){return this==COMMAND?0:ticks;} // Command has an explicit tick-zero-only stock implementation.
    @Override public int castTicks(Mob a,ManasSkillInstance i){return ticks;}
    @Override public double range(Mob a,ManasSkillInstance i){return 16D;}
    @Override public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    @Override public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return a.getTarget()==t&&candidate(a,i);}
    @Override public double priority(){return this==COMMAND?75D:this==EARTH?73D:74D;}

    static boolean press(Mob a,LivingEntity target,ManasSkillInstance i,int key,BooleanSupplier stock){
        var r=adapter(i);
        if(r==null||INPUT.get()!=null||HOLDS.containsKey(a)||!(target instanceof Mob t)||!aim(a,t,i))return false;
        var book=SkillAPI.getSkillsFrom(a);if(book==null||!book.getHeldSkills().isEmpty()||!stock.getAsBoolean())return false;
        var held=book.getHeldSkills().stream().filter(h->h.matches(i.getSkill(),r.mode(),key)&&h.getDuration()==0).toList();
        if(held.size()!=1||book.getHeldSkills().size()!=1||!candidate(a,i))return false;
        HOLDS.put(a,new Hold(t,i,key,r,held.getFirst()));return true;
    }
    static boolean hold(Mob a,LivingEntity target,ManasSkillInstance i,int key,int n,BooleanSupplier stock){
        var h=HOLDS.get(a);
        if(INPUT.get()!=null||h==null||h.t.get()!=target||h.i.get()!=i||h.n+1!=n||n>h.r.terminal()||h.key!=key
            ||h.h.getDuration()!=n||h.when>=a.level().getGameTime()||!(target instanceof Mob t)||!aim(a,t,i))return false;
        var book=SkillAPI.getSkillsFrom(a);
        if(book==null||book.getHeldSkills().size()!=1||!book.getHeldSkills().contains(h.h))return false;
        var f=new Frame(h.r,a,t,i,key,n);if(!f.slot())return false;var plan=plan(h.r,a,t,i);if(plan==null)return false;
        if(plan instanceof BlockPos p)f.spot=p;else f.golem=(EarthGolemEntity)plan;
        INPUT.set(f);
        try{
            boolean keep=stock.getAsBoolean();
            if(n<h.r.terminal()){if(keep&&f.entered){h.n=n;h.when=f.w.getGameTime();return true;}return false;}
            if(!keep&&f.completion&&f.paid&&f.performed&&i.onCoolDown(f.r.mode())){
                if(f.r==EARTH&&f.body!=null&&same(f.golem,f.body))f.body.armed=true;
            }
            return false; // Native effects execute only in terminal onHeld. Never redispatch release.
        }catch(Declined refused){return false;}finally{
            INPUT.remove();
            if(f.attempted)NEXT.put(a,f.w.getGameTime()+20L);
            if(f.r==COMMAND&&f.performed&&!f.completion&&f.golem!=null){
                var owned=BODIES.get(f.golem);if(owned!=null)owned.spent=true;
            }
            if(f.r==EARTH&&f.body!=null&&!f.body.armed&&!f.golem.isRemoved())f.golem.discard();
        }
    }
    static void finish(Mob a,ManasSkillInstance i){var h=HOLDS.get(a);if(h!=null&&(i==null||h.i.get()==i))HOLDS.remove(a,h);}
    private static Frame frame(LivingEntity a){var f=INPUT.get();return f!=null&&f.a==a?f:null;}
    public static boolean nativeHold(ManasSkillInstance i,LivingEntity a,int n,int m,BooleanSupplier stock){
        var f=frame(a);
        if(f==null)return !(a instanceof Mob mob&&HOLDS.containsKey(mob))&&stock.getAsBoolean();
        if(f.entered||f.i!=i||m!=f.r.mode()||f.tick!=n||!f.slot()||!ready(f.r,f.a,f.t,i))return false;
        f.entered=true;return stock.getAsBoolean();
    }
    public static boolean cosmetic(LivingEntity a){return frame(a)!=null;}
    public static boolean debit(LivingEntity a,ManasSkillInstance i,int m,BooleanSupplier stock){
        var f=frame(a);if(f==null)return stock.getAsBoolean();
        if(!f.entered||f.attempted||f.tick!=f.r.terminal()||i!=f.i||m!=f.r.mode()||!f.slot()||!ready(f.r,f.a,f.t,i)||!funds(f.a,f.r))return true;
        var plan=plan(f.r,f.a,f.t,i);
        if(plan==null||(f.r==EARTH?!Objects.equals(f.spot,plan):f.golem!=plan))return true;
        f.attempted=true;
        var e=TensuraStorages.getExistenceFrom(a);double mp=e.getMagicule(),ap=e.getAura();
        if(stock.getAsBoolean())return true;
        f.paid=TensuraStorages.getExistenceFrom(a)==e&&Double.isFinite(e.getMagicule())&&Double.isFinite(e.getAura())
            &&Math.abs(mp-e.getMagicule()-f.r.price)<=1.e-6&&e.getAura()==ap;return !f.paid;
    }
    public static Component observed(LivingEntity a,ManasSkillInstance i,Supplier<Component> stock){
        var f=frame(a);if(f==null)return stock.get();
        if(!f.paid||f.performed||i!=f.i||!f.slot()||!ready(f.r,f.a,f.t,i))throw new Declined();
        var r=stock.get();f.performed=r!=null&&
            (f.r==EARTH?f.body!=null&&same(f.golem,f.body):f.overcharge);
        if(!f.performed)throw new Declined();
        return r;
    }
    public static void cooldown(ManasSkillInstance i,int seconds,int m,Runnable stock){
        var f=INPUT.get();if(f==null||f.i!=i){stock.run();return;}
        if(!f.paid||!f.performed||f.completion||seconds!=f.r.cd||m!=f.r.mode()||!f.slot())throw new Declined();
        stock.run();f.completion=i.onCoolDown(f.r.mode());
    }
    public static BlockPos selected(ServerLevel w,LivingEntity a,Supplier<BlockPos> stock){
        var f=frame(a);if(f==null)return stock.get();
        if(f.r!=EARTH||f.w!=w||!f.slot()||!ready(EARTH,f.a,f.t,f.i))throw new Declined();
        var p=stock.get();return Objects.equals(p,f.spot)&&floor(w,f.a,f.t,p)?p:null;
    }
    public static <T extends Entity> List<T> roster(ServerLevel w,Supplier<List<T>> stock){
        var f=INPUT.get();if(f==null||f.r!=EARTH||f.w!=w)return stock.get();
        var actual=stock.get();if(!f.paid||!actual.isEmpty())throw new Declined();return actual;
    }
    public static void crumbleResident(EarthGolemEntity p,ServerLevel w,Runnable stock){
        var f=INPUT.get();if(f!=null&&f.r==EARTH&&f.w==w)throw new Declined();
        stock.run();
    }
    public static boolean insertion(ServerLevel w,Entity p,BooleanSupplier stock){
        var f=INPUT.get();if(f==null||f.r!=EARTH)return stock.getAsBoolean();
        if(!f.paid||f.body!=null||w!=f.w||!(p instanceof EarthGolemEntity body)||body.getClass()!=EarthGolemEntity.class
            ||!ready(EARTH,f.a,f.t,f.i)||!f.slot()||!nativeMemory(f.a,f.t)||!stockEarths(w,f.a).isEmpty()
            ||!floor(w,f.a,f.t,f.spot)||!body.position().equals(center(f.spot))||body.owner()!=f.a||!body.isOwnedBy(f.a)
            ||body.assembleTicks()!=ASSEMBLE||body.life()!=0||body.getTarget()!=null||body.usesSlot()||body.canSplit())throw new Declined();
        body.getPersistentData().putBoolean(MARK,true);f.golem=body;f.body=new Body(f);BODIES.put(body,f.body);
        if(!stock.getAsBoolean()||!same(body,f.body)||stockEarths(w,f.a).stream().anyMatch(q->q!=body))throw new Declined();
        return true;
    }
    public static AbstractConstructEntity chooseBoost(LivingEntity a,double reach,Supplier<AbstractConstructEntity> stock){
        var f=frame(a);if(f==null)return stock.get();
        if(f.r!=OVERCHARGE||reach!=COMMAND_RANGE||f.golem!=ownedBody(f.a,f.t,OVERCHARGE))return null;
        var got=stock.get();return got==f.golem?got:null;
    }
    private static AttributeModifier modifier(EarthGolemEntity p,ResourceLocation id){
        var a=p.getAttribute(SPEED.equals(id)?Attributes.MOVEMENT_SPEED:Attributes.ATTACK_DAMAGE);
        return a==null?null:a.getModifier(id);
    }
    private static boolean precise(AttributeModifier mod,double expected){
        return mod!=null&&mod.amount()==expected&&mod.operation()==AttributeModifier.Operation.ADD_MULTIPLIED_BASE;
    }
    public static boolean boost(AbstractConstructEntity body,int duration,BooleanSupplier stock){
        var f=INPUT.get();if(f==null)return stock.getAsBoolean();
        if(!f.paid||f.r!=OVERCHARGE||f.overcharge||body!=f.golem||duration!=BOOST||!f.slot()||!ready(f.r,f.a,f.t,f.i)
            ||ownedBody(f.a,f.t,OVERCHARGE)!=body)return false;
        var p=f.golem;var b=BODIES.get(p);double m=GolemancyHooks.stallMultiplier(p);
        if(!Double.isFinite(m)||m<0D||m>1D)return false;
        if(!stock.getAsBoolean())return false;
        b.boosted=true;b.speed=modifier(p,SPEED);b.damage=modifier(p,DAMAGE);
        f.overcharge=same(p,b)&&p.overchargeTicks()==BOOST&&p.stallTicks()==0&&precise(b.speed,.5D)&&precise(b.damage,.75D);
        return f.overcharge;
    }
    public static void modifiers(AbstractConstructEntity x,AttributeInstance attr,ResourceLocation id,double amount,Runnable stock){
        if(!(x instanceof EarthGolemEntity p)||!marked(p)){stock.run();return;}
        var b=BODIES.get(p);if(b==null||!SPEED.equals(id)&&!DAMAGE.equals(id)||attr==null)return;
        var old=attr.getModifier(id);var owned=SPEED.equals(id)?b.speed:b.damage;
        if(old!=null&&old!=owned)return; // Never remove any other provenance's modifier on native expiry.
        if(amount==0D){stock.run();return;}
        var f=INPUT.get();
        if(!b.boosted&&(f==null||!f.paid||f.r!=OVERCHARGE||f.golem!=p)||amount!=(SPEED.equals(id)?.5D:.75D))return;
        stock.run();
        var next=attr.getModifier(id);
        if(SPEED.equals(id))b.speed=next;else b.damage=next;
    }

    public static boolean marked(Entity p){return p!=null&&p.level() instanceof ServerLevel&&p.getPersistentData().getBoolean(MARK)
        &&p.getClass().getName().equals("com.github.hvnbael.trnightmare.feature.golemancy.EarthGolemEntity");}
    public static boolean physical(EarthGolemEntity p){
        if(!marked(p))return true;
        var b=BODIES.get(p);
        if(b==null){p.discard();return false;}
        var data=TensuraStorages.getExistenceFrom(p);
        if(data!=null&&(!b.ownerId.equals(p.ownerId())||!b.ownerId.equals(data.getPermanentOwner())
            ||data.getTemporaryOwner()!=null||data.getSummoner()!=null)){
            BODIES.remove(p,b);p.getPersistentData().remove(MARK);return true;
        }
        if(!b.armed)return false;
        var a=b.actor.get();var t=b.foe.get();var motion=p.getDeltaMovement();
        var envelope=p.getBoundingBox().expandTowards(motion).inflate(2D);
        if(b.spent||a==null||t==null||!same(p,b)||!encounter(a,t,b.w)||p.isPassenger()||p.isVehicle()
            ||!finite(motion)||motion.lengthSqr()>4D||!loaded(b.w,envelope)||p.hasWork()
            ||!p.getMainHandItem().isEmpty()||!p.getOffhandItem().isEmpty()||!ordinaryFootprint(b.w,p.getBoundingBox().expandTowards(motion.x,0D,motion.z).inflate(.25D,0D,.25D))
            ||!b.w.getEntitiesOfClass(LivingEntity.class,envelope,e->e!=a&&e!=t&&e!=p&&e.isAlive()).isEmpty()){
            b.spent=true;p.discard();return false;
        }
        return true;
    }
    private static boolean ordinaryFootprint(ServerLevel w,AABB b){
        if(!loaded(w,b))return false;
        var start=BlockPos.containing(b.minX,b.minY,b.minZ);
        var end=BlockPos.containing(b.maxX,b.maxY,b.maxZ);
        for(var p:BlockPos.betweenClosed(start,end)){
            var st=w.getBlockState(p);
            if(!st.isAir()||!st.getFluidState().isEmpty())return false;
        }
        return true; // No doors, crops, tripwire, pressure plates or inside-block interactions.
    }
    public static boolean originalMelee(Entity x,Entity t,DamageSource source,float raw){
        return !marked(x)||x instanceof AbstractConstructEntity p&&source!=null&&source.getEntity()==x&&source.getDirectEntity()==x
            &&source.is(DamageTypes.MOB_ATTACK)&&Float.isFinite(raw)&&raw>0F&&attack(p,t,true);
    }
    public static boolean originalKnockback(Entity x,LivingEntity t){
        return !marked(x)||x instanceof AbstractConstructEntity p&&attack(p,t,true);
    }
    public static boolean teleport(AbstractConstructEntity p){return !marked(p);} // No long-distance catch-up teleport in this profile.
    public static boolean attack(AbstractConstructEntity x,Entity target,boolean contact){
        if(!marked(x))return true;
        var p=(EarthGolemEntity)x;var b=BODIES.get(p);if(b==null||!b.armed||b.spent||!same(p,b))return false;
        var a=b.actor.get();var t=b.foe.get();
        return a!=null&&t!=null&&target==t&&encounter(a,t,b.w)&&p.wantsToAttack(t)
            &&!p.isDormant()&&(!contact||!p.isStalled()&&p.assembleTicks()==0)&&p.distanceToSqr(t)<=256D
            &&loaded(b.w,new AABB(p.getEyePosition(),t.getEyePosition()).inflate(.6D))&&p.hasLineOfSight(t);
    }
    public static boolean stillBound(AbstractConstructEntity x){
        if(!marked(x))return true;var p=(EarthGolemEntity)x;var b=BODIES.get(p);
        return b!=null&&b.armed&&same(p,b);
    }
    public static void nativeStall(AbstractConstructEntity x,Object amount,Runnable stock){
        if(!marked(x)){stock.run();return;}
        var b=BODIES.get((EarthGolemEntity)x);
        if(b==null||!b.boosted||!stillBound(x)||!(amount instanceof Integer ticks)||ticks<=0||ticks>200
            ||x.overchargeTicks()!=0||x.stallTicks()!=0)return;
        stock.run();if(x.stallTicks()==ticks)b.nativeStallAt=b.w.getGameTime();
    }
    public static boolean stallTarget(AbstractConstructEntity x,LivingEntity resulting){
        if(!marked(x))return true;
        var b=BODIES.get((EarthGolemEntity)x);
        return b!=null&&b.boosted&&stillBound(x)&&b.nativeStallAt==b.w.getGameTime()
            &&resulting==null&&(x.getTarget()==null||x.getTarget()==b.foe.get());
    }

    private static boolean commandConfig(){
        var c=GolemancyConfig.get();
        return c.commandRadius==COMMAND_RANGE&&c.commandCost==20D;
    }
    private static boolean ownOrder(EarthGolemEntity p,Body b){
        if(p.mode()==GolemMode.FOLLOW&&p.commandedTarget()==null)return true;
        var a=b.actor.get();var t=b.foe.get();var i=b.commandSkill==null?null:b.commandSkill.get();
        if(a==null||t==null||p.mode()!=GolemMode.ATTACK||p.commandedTarget()!=t)return false;
        var f=INPUT.get();
        return b.ordered&&i!=null&&learned(a,i,COMMAND)
            ||f!=null&&f.commandInProgress&&f.r==COMMAND&&f.golem==p&&f.a==a&&f.t==t;
    }
    private static EarthGolemEntity commandBody(Mob a,Mob t,ServerLevel w){
        var p=ownedBody(a,t,COMMAND);
        if(p==null||!commandConfig()||p.mode()!=GolemMode.FOLLOW||p.commandedTarget()!=null||p.hasWork()
            ||p.assembleTicks()!=0||p.isDormant()||p.isStalled()||(p.getTarget()!=null&&p.getTarget()!=t)
            ||!p.wantsToAttack(t)||!p.canAttack(t)||p.distanceToSqr(t)>12D*12D||a.distanceToSqr(p)>12D*12D
            ||!p.hasLineOfSight(t))return null;
        var actual=GolemCommands.owned(a,COMMAND_RANGE);
        return actual.size()==1&&actual.getFirst()==p&&!BODIES.get(p).ordered?p:null;
    }
    public static int commandIssue(LivingEntity a,Collection<AbstractConstructEntity> stockRoster,GolemMode mode,double range,IntSupplier stock){
        var f=frame(a);if(f==null)return stock.getAsInt();
        if(f.r!=COMMAND||!f.entered||!f.paid||f.issuing||f.performed||!f.slot()||!ready(COMMAND,f.a,f.t,f.i)
            ||mode!=GolemMode.ATTACK||range!=COMMAND_RANGE||stockRoster.size()!=1||stockRoster.iterator().next()!=f.golem
            ||plan(COMMAND,f.a,f.t,f.i)!=f.golem)throw new Declined();
        f.issuing=true;
        int count;
        try{count=stock.getAsInt();}finally{f.issuing=false;}
        if(count==0&&!f.performed)return 0; // Native resolve/refusal: no synthetic mastery/cooldown, refund, or retry.
        if(count!=1||!f.performed)throw new Declined();
        return count;
    }
    public static void commandTarget(AbstractConstructEntity p,LivingEntity t,Runnable stock){
        var f=INPUT.get();
        if(f==null||f.r!=COMMAND){stock.run();return;}
        if(!f.issuing||f.commandInProgress||f.performed||f.golem!=p||f.t!=t||!f.slot()||!ready(COMMAND,f.a,f.t,f.i)
            ||plan(COMMAND,f.a,f.t,f.i)!=p)throw new Declined();
        var body=BODIES.get(f.golem);
        if(body==null||body.ordered)throw new Declined();
        f.commandInProgress=true;
        try{
            stock.run(); // The only writer of order, mode, resume mode, target and acknowledgement is stock.
            if(!f.targetAccepted||p.mode()!=GolemMode.ATTACK||p.commandedTarget()!=t||p.getTarget()!=t
                ||!same(f.golem,body)||!encounter(f.a,f.t,f.w)||!f.slot())throw new Declined();
            body.commandSkill=new WeakReference<>(f.i);body.ordered=true;f.performed=true;
        }finally{
            f.commandInProgress=false;
            if(!f.performed)body.spent=true; // No retry as a way around a denied/redirected target.
        }
    }
    public static LivingEntity finalTarget(Mob p,LivingEntity next){
        if(!marked(p))return next;
        var f=INPUT.get();
        if(next==null)return null;
        boolean allowed=p instanceof AbstractConstructEntity q&&attack(q,next,false);
        if(f!=null&&f.r==COMMAND&&f.golem==p&&f.commandInProgress){
            if(allowed&&next==f.t&&f.slot()&&ready(COMMAND,f.a,f.t,f.i))f.targetAccepted=true;
            else allowed=false;
        }
        return allowed?next:p.getTarget(); // Preserve rather than overwrite an unrelated live target.
    }

    static void target(LivingChangeTargetEvent e){
        if(e.isCanceled()||!(e.getEntity().level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        var a=e.getEntity();var next=e.getNewAboutToBeSetTarget();
        if(a instanceof EarthGolemEntity p&&marked(p)&&next!=null&&!attack(p,next,false)){e.setCanceled(true);return;}
        for(var b:BODIES.values())if(a==b.actor.get()&&next!=b.foe.get()||a==b.foe.get()&&next!=b.actor.get())b.spent=true;
    }
    static void leave(EntityLeaveLevelEvent e){
        if(!(e.getLevel() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        var x=e.getEntity();
        if(x instanceof EarthGolemEntity p){BODIES.remove(p);return;}
        if(x instanceof Mob a){finish(a,null);for(var b:BODIES.values())if(x==b.actor.get()||x==b.foe.get())b.spent=true;}
    }
    static void stopped(ServerStoppedEvent e){HOLDS.clear();NEXT.clear();BODIES.clear();}
}
