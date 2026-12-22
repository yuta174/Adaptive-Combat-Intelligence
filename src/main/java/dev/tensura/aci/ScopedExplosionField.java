package dev.tensura.aci;

import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.manascore.skill.impl.TickingSkill;
import io.github.manasmods.tensura.ability.magic.aspectual.explosion.ExplosionMagic;
import io.github.manasmods.tensura.config.ability.magic.AspectualMagicConfig;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.entity.magic.field.MagicExplosion;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.EnergyHelper;
import io.github.manasmods.tensura.util.ObjectSelectionHelper;
import java.util.*;
import java.util.function.*;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;

public enum ScopedExplosionField implements AciApi.Adapter {
    INPUT;
    public static final String SKILL="io.github.manasmods.tensura.ability.magic.aspectual.explosion.ExplosionMagic";
    public interface SkillHook {}
    public interface BodyHook {}
    private static final ResourceLocation ID=ResourceLocation.parse("tensura:explosion");
    private static final String MARK="tensura_aci_scoped_explosion_field_v1";
    private static final String[] CIRCLES={"MagicCircleID","MagicCircleID2","MagicCircleID3"};
    private static final int HOLD=201, TIER=4, LIFE=85;
    private static final double COST=100000D, NATIVE_RAY=64D, MAX_REACH=28D;
    private static final float SIZE=9F, SECONDARY=104F;
    private static final class Pin{
        static final boolean EXACT=VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()
            &&OfflinePackProjectileProfile.matchesManifest("/aci/profiles/skeleton-250.sha256",68);
    }
    private static final class Declined extends RuntimeException{Declined(){super(null,null,false,false);}}
    private enum Phase{PRESS,HOLD,RELEASE}
    private static final class Lease {
        final Mob actor,foe;final ManasSkillInstance skill;final ServerLevel world;final int key;final long since;
        final CompoundTag state=new CompoundTag();
        TickingSkill held;MagicExplosion body;Vec3 mark;long spawned=-1;int clock=-1;
        boolean revoked,paid,armed,committed;
        Lease(Mob a,Mob t,ManasSkillInstance i,int key){
            actor=a;foe=t;skill=i;this.key=key;world=(ServerLevel)a.level();since=world.getGameTime();
        }
    }
    private static final class Input {
        final Lease lease;final Phase step;final int tick;
        boolean entered,selected,attempted,inserted;
        Input(Lease f,Phase p,int t){lease=f;step=p;tick=t;}
    }
    private static final ThreadLocal<Input> SCOPED=new ThreadLocal<>();
    private static final Map<Mob,Lease> STARTED=new WeakHashMap<>();
    private static final Map<MagicExplosion,Lease> BODIES=new WeakHashMap<>();
    private static final Map<Mob,Long> NEXT=new WeakHashMap<>();
    static ScopedExplosionField adapter(ManasSkillInstance i){
        return i!=null&&Settings.enabled&&Settings.verifiedDefaults&&Settings.scopedExplosionField&&!Settings.legacyNativeAdapters
            &&Pin.EXACT&&ID.equals(i.getSkillId())&&i.getSkill() instanceof SkillHook&&i.getSkill().getClass()==ExplosionMagic.class
            &&i.getModes()==2&&"explosion.default".equals(((ExplosionMagic)i.getSkill()).getModeId(i,0))?INPUT:null;
    }
    private static boolean actualConfig(Mob a,ManasSkillInstance i){
        var root=ConfigRegistry.getConfig(AspectualMagicConfig.class);var c=root==null?null:root.Explosion;
        var spell=(ExplosionMagic)i.getSkill();
        return c!=null&&c.castTimeLevel==50&&c.magiculeCost==10000&&c.range==NATIVE_RAY&&c.blastRadius==5F&&c.magicDamage==100F
            &&c.minLevel==3&&c.maxLevel==5&&c.maxLevelMastered==10&&spell.getMagiculeCost(a,i,0)==10000
            &&spell.getAuraCost(a,i,0)==0D&&!a.hasInfiniteMaterials();
    }
    private static Vec3 anchor(CompoundTag n){return new Vec3(n.getDouble("circleX"),n.getDouble("circleY"),n.getDouble("circleZ"));}
    private static boolean stateVacant(ManasSkillInstance i){
        var n=i.getTag();if(n==null)return true;
        if(n.getInt("PowerScale")!=0||!anchor(n).equals(Vec3.ZERO))return false;
        for(var k:CIRCLES)if(n.getInt(k)!=0)return false;
        return true;
    }
    private static boolean loaded(ServerLevel w,AABB b){
        return w.getWorldBorder().isWithinBounds(b)&&w.hasChunksAt(BlockPos.containing(b.minX,b.minY,b.minZ),BlockPos.containing(b.maxX,b.maxY,b.maxZ));
    }
    private static boolean finite(Vec3 p){return p!=null&&Double.isFinite(p.x)&&Double.isFinite(p.y)&&Double.isFinite(p.z);}
    private static boolean room(ServerLevel w,Mob a,Mob t,Vec3 center){
        if(!finite(center)||center.equals(Vec3.ZERO)||t.position().distanceToSqr(center)>36D)return false;
        var b=new AABB(center,center).inflate(20D,20D,20D);
        if(!loaded(w,b)||!w.canSeeSky(BlockPos.containing(center).above()))return false;
        for(var p:w.players())if(p.distanceToSqr(center)<64D*64D||p.distanceToSqr(a)<64D*64D)return false;
        return w.getEntitiesOfClass(LivingEntity.class,b,e->e!=a&&e!=t&&e.isAlive()&&!e.isAlliedTo(a)&&!a.isAlliedTo(e)).isEmpty();
    }
    private static boolean live(Mob a,LivingEntity target,ManasSkillInstance i){
        if(adapter(i)==null||a.getClass()!=GoblinEntity.class||!(target instanceof Mob t)||t.getClass()!=Zombie.class
            ||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()||t.level()!=w||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t
            ||a.getTarget()!=t||t.getTarget()!=a||!a.isAlive()||!t.isAlive()||a.isBaby()||t.isBaby()||a.isNoAi()||t.isNoAi()
            ||a.isPassenger()||a.isVehicle()||t.isPassenger()||t.isVehicle()||a.isInLiquid()||t.isInLiquid()
            ||a.isSleeping()||a.isUsingItem()||a.isShiftKeyDown()||t.isInvulnerable()||!t.isPickable()
            ||a.distanceToSqr(t)>MAX_REACH*MAX_REACH||!a.hasLineOfSight(t)||!a.canAttack(t)||a.isAlliedTo(t)||t.isAlliedTo(a)
            ||w.getDifficulty()==Difficulty.HARD||w.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)
            ||!Combat.eligibleBaseDelayedAttack(a,t)||StockCastOwnership.blocksAci(a)||StockCastOwnership.blocksAci(t)
            ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)||!NativeOwnership.singleOwnerLane(a,t,null)
            ||NativeOrigins.changing(a)||NativeOrigins.changing(t)||SerpentLance.summoned(a)||SerpentLance.summoned(t)
            ||i.isTemporarySkill()||i.isSubInstance()||i.shouldRemove()||i.isToggled()||i.isMastered(a)||!Double.isFinite(i.getMastery())
            ||i.getMastery()<0D||!i.canInteractSkill(a)||!i.canActivateSkill(a,0)||i.onCoolDown(0)||!actualConfig(a,i))return false;
        var book=SkillAPI.getSkillsFrom(a);return book!=null&&book.getSkill(ID).orElse(null)==i;
    }
    private static boolean funds(Mob a){
        var e=TensuraStorages.getExistenceFrom(a);double max=EnergyHelper.getMaxMagicule(a);
        return e!=null&&Double.isFinite(max)&&max>0D&&Double.isFinite(e.getMagicule())&&Double.isFinite(e.getAura())
            &&e.getMagicule()>=COST+Math.max(1D,max*.1D);
    }
    private static boolean ray(Mob a,Mob t){
        if(!(a.level() instanceof ServerLevel w))return false;
        var eye=a.getEyePosition();
        return loaded(w,new AABB(eye,eye.add(a.getViewVector(1F).scale(NATIVE_RAY))).inflate(2D))
            &&ObjectSelectionHelper.getTargetingEntity(a,NATIVE_RAY,false,true)==t;
    }
    private static boolean authority(Lease f){return !f.revoked&&live(f.actor,f.foe,f.skill)&&f.mark!=null&&room(f.world,f.actor,f.foe,f.mark);}
    private static boolean slot(Lease f){
        var v=TensuraStorages.getAbilityFrom(f.actor);return v!=null&&v.isAbilityInActivePreset(f.key,f.skill.getSkill(),0);
    }
    private static boolean held(Lease f){
        var b=SkillAPI.getSkillsFrom(f.actor);return b!=null&&f.held!=null&&b.getHeldSkills().size()==1&&b.getHeldSkills().contains(f.held)
            &&f.held.matches(f.skill.getSkill(),0,f.key);
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        if(!(a.getTarget() instanceof Mob t)||!live(a,t,i))return false;
        var f=STARTED.get(a);
        return f!=null?f.skill==i&&f.foe==t&&authority(f)&&funds(a)
            :a.level().getGameTime()>=NEXT.getOrDefault(a,0L)&&stateVacant(i)&&funds(a)&&room((ServerLevel)a.level(),a,t,t.position());
    }
    static boolean aim(Mob a,LivingEntity t,ManasSkillInstance i){
        if(t!=a.getTarget()||!(t instanceof Mob foe)||!candidate(a,i))return false;
        if(STARTED.containsKey(a))return true;
        a.lookAt(Anchor.EYES,t.getBoundingBox().getCenter());a.setYHeadRot(a.getYRot());return ray(a,foe);
    }
    public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    public int mode(){return 0;}
    public int castTicks(Mob a,ManasSkillInstance i){return HOLD;}
    public double priority(){return 64D;}
    public double range(Mob a,ManasSkillInstance i){return MAX_REACH;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return t==a.getTarget()&&candidate(a,i);}
    public double estimatedMagiculeCost(Mob a,LivingEntity t,ManasSkillInstance i,double ignored){return COST;}
    static boolean extended(AciApi.Adapter a,int ticks){return a==INPUT&&ticks==HOLD;}
    private static boolean correct(Input x,Phase p,ManasSkillInstance i,LivingEntity a,int mode){
        var f=x.lease;
        return !x.entered&&x.step==p&&f.actor==a&&f.skill==i&&mode==0&&slot(f)
           &&!f.revoked&&f.world.getGameTime()-f.since<=206L&&live(f.actor,f.foe,i);
    }
    static boolean press(Mob a,LivingEntity t,ManasSkillInstance i,int key,BooleanSupplier stock){
        if(SCOPED.get()!=null||STARTED.containsKey(a)||!(t instanceof Mob foe)||!aim(a,t,i))return false;
        var book=SkillAPI.getSkillsFrom(a);
        if(book==null||!book.getHeldSkills().isEmpty()||STARTED.size()>=24)return false;
        var f=new Lease(a,foe,i,key);var x=new Input(f,Phase.PRESS,0);
        SCOPED.set(x);
        try{
            if(!stock.getAsBoolean()||!x.entered||!x.selected||!authority(f)||!anchor(f.state).equals(f.mark)||f.state.getInt("PowerScale")!=0)return false;
            var nativeHeld=book.getHeldSkills().stream().filter(h->h.matches(i.getSkill(),0,key)&&h.getDuration()==0).toList();
            if(book.getHeldSkills().size()!=1||nativeHeld.size()!=1)return false;
            f.held=nativeHeld.getFirst();STARTED.put(a,f);return true;
        }catch(Declined fail){return false;}finally{SCOPED.remove();}
    }
    static boolean hold(Mob a,LivingEntity t,ManasSkillInstance i,int key,int ticks,BooleanSupplier stock){
        var f=STARTED.get(a);
        if(SCOPED.get()!=null||f==null||f.foe!=t||f.skill!=i||f.key!=key||ticks!=f.clock+1||ticks>=HOLD
            ||!held(f)||!slot(f)||f.held.getDuration()!=ticks||!authority(f)||f.state.getInt("PowerScale")!=Math.max(0,ticks-1)/5)return false;
        var x=new Input(f,Phase.HOLD,ticks);SCOPED.set(x);
        try{
            boolean ok=stock.getAsBoolean()&&x.entered&&authority(f)&&f.state.getInt("PowerScale")==ticks/5&&anchor(f.state).equals(f.mark);
            if(ok)f.clock=ticks;return ok;
        }catch(Declined fail){return false;}finally{SCOPED.remove();}
    }
    static boolean release(Mob a,LivingEntity t,ManasSkillInstance i,int key,Runnable stock){
        var f=STARTED.get(a);
        if(SCOPED.get()!=null||f==null||f.foe!=t||f.skill!=i||f.key!=key||f.clock!=HOLD-1||!held(f)||!slot(f)
            ||f.held.getDuration()!=HOLD||!authority(f)||f.state.getInt("PowerScale")!=40||!funds(a)||BODIES.size()>=24)return false;
        var x=new Input(f,Phase.RELEASE,HOLD);SCOPED.set(x);
        try{
            stock.run();
            f.committed=x.entered&&f.paid&&x.inserted&&f.body!=null&&authority(f)&&payload(f.body,f)&&anchor(f.state).equals(Vec3.ZERO)&&f.state.getInt("PowerScale")==0;
            f.armed=f.committed;return f.committed;
        }catch(Declined fail){return false;}finally{SCOPED.remove();}
    }
    static void finish(Mob a,ManasSkillInstance i){
        var f=STARTED.get(a);
        if(f!=null&&(i==null||f.skill==i)&&STARTED.remove(a,f)){
            if(f.paid)NEXT.put(a,a.level().getGameTime()+100L);
            if(!f.committed){f.revoked=true;if(f.body!=null){BODIES.remove(f.body,f);if(!f.body.isRemoved())f.body.discard();}}
        }
    }
    private static Input active(LivingEntity a){var x=SCOPED.get();return x!=null&&x.lease.actor==a?x:null;}
    public static void nativePress(ManasSkillInstance i,LivingEntity a,int key,int m,Runnable stock){
        var x=active(a);if(x==null){stock.run();return;}
        if(!correct(x,Phase.PRESS,i,a,m)||x.lease.key!=key||!ray(x.lease.actor,x.lease.foe))throw new Declined();
        x.entered=true;stock.run();
    }
    public static boolean nativeHold(ManasSkillInstance i,LivingEntity a,int ticks,int m,BooleanSupplier stock){
        var x=active(a);if(x==null)return stock.getAsBoolean();
        if(!correct(x,Phase.HOLD,i,a,m)||x.tick!=ticks||!authority(x.lease))return false;
        x.entered=true;return stock.getAsBoolean();
    }
    public static void nativeRelease(ManasSkillInstance i,LivingEntity a,int ticks,int key,int m,Runnable stock){
        var x=active(a);if(x==null){stock.run();return;}
        if(!correct(x,Phase.RELEASE,i,a,m)||x.tick!=ticks||x.lease.key!=key||!authority(x.lease))throw new Declined();
        x.entered=true;stock.run();
    }
    public static CompoundTag state(ManasSkillInstance i,Supplier<CompoundTag> stock){
        var x=SCOPED.get();if(x==null||x.lease.skill!=i)return stock.get();
        if(!x.entered||x.lease.revoked)throw new Declined();return x.lease.state;
    }
    public static void dirty(ManasSkillInstance i,Runnable stock){
        var x=SCOPED.get();if(x==null||x.lease.skill!=i)stock.run();
    }
    public static boolean cosmetic(LivingEntity a,CompoundTag n){
        var x=active(a);return x!=null&&x.entered&&x.step==Phase.HOLD&&n==x.lease.state;
    }
    public static LivingEntity target(LivingEntity a,double range,boolean first,boolean second,Supplier<LivingEntity> stock){
        var x=active(a);if(x==null)return stock.get();
        var f=x.lease;var chosen=stock.get();
        if(!x.entered||x.step!=Phase.PRESS||x.selected||range!=NATIVE_RAY||first||!second||chosen!=f.foe
            ||!room(f.world,f.actor,f.foe,chosen.position()))throw new Declined();
        f.mark=chosen.position();x.selected=true;return chosen;
    }
    public static boolean debit(LivingEntity a,ManasSkillInstance i,int mode,float factor,BooleanSupplier stock){
        var x=active(a);if(x==null)return stock.getAsBoolean();
        var f=x.lease;
        if(!x.entered||x.step!=Phase.RELEASE||x.attempted||f.skill!=i||mode!=0||factor!=10F
            ||!authority(f)||!slot(f)||!funds(f.actor)||!anchor(f.state).equals(f.mark)||f.state.getInt("PowerScale")!=TIER*10)return true;
        x.attempted=true;
        var e=TensuraStorages.getExistenceFrom(a);double mp=e.getMagicule(),ap=e.getAura();
        f.paid=!stock.getAsBoolean()&&TensuraStorages.getExistenceFrom(a)==e&&Math.abs(mp-e.getMagicule()-COST)<1e-6&&e.getAura()==ap;
        return !f.paid||!authority(f);
    }
    private static boolean payload(MagicExplosion e,Lease f){
        var tagSkill=e.getSkill();
        return (Object)e instanceof BodyHook&&e.getClass()==MagicExplosion.class&&e.getOwner()==f.actor&&e.level()==f.world
            &&!e.isVisualOnly()&&e.isElementalAttack()&&e.getMode()==0&&e.getSize()==SIZE&&e.getLife()==LIFE&&e.getTickEachHit()==10
            &&e.getDamage()==0F&&e.getSecondaryDamage()==SECONDARY&&e.getMpCost()==COST&&e.getApCost()==0D
            &&tagSkill!=null&&ID.equals(tagSkill.getSkillId())&&tagSkill.getSkill()==f.skill.getSkill()
            &&e.position().equals(f.mark.add(0,.2D,0));
    }
    public static boolean spawn(Level w,Entity e,BooleanSupplier stock){
        var x=SCOPED.get();if(x==null)return stock.getAsBoolean();
        var f=x.lease;
        if(!x.entered||x.step!=Phase.RELEASE||!f.paid||x.inserted||f.body!=null||!(e instanceof MagicExplosion body)
            ||w!=f.world||!authority(f)||!slot(f)||!payload(body,f)||body.getAge()!=0)throw new Declined();
        body.getPersistentData().putBoolean(MARK,true);f.body=body;f.spawned=w.getGameTime();BODIES.put(body,f);
        if(!stock.getAsBoolean()||f.world.getEntity(e.getUUID())!=e||e.isRemoved()||!authority(f)||!payload(body,f))throw new Declined();
        x.inserted=true;return true;
    }
    public static boolean marked(Entity e){return e instanceof MagicExplosion&&e.level() instanceof ServerLevel&&e.getPersistentData().getBoolean(MARK);}
    public static boolean valid(MagicExplosion e){
        if(!marked(e))return true;
        var f=BODIES.get(e);
        return f!=null&&f.armed&&f.body==e&&f.world.getEntity(e.getUUID())==e&&f.world.getGameTime()-f.spawned<=LIFE+1L
            &&e.getAge()>=0&&e.getAge()<=LIFE&&authority(f)&&payload(e,f)&&loaded(f.world,e.getBoundingBox().inflate(SIZE));
    }
    public static boolean allowed(MagicExplosion e,Entity target){
        if(!marked(e))return true;
        var f=BODIES.get(e);return f!=null&&f.foe==target&&valid(e);
    }
    public static <T extends Entity> List<T> roster(MagicExplosion e,List<T> found){
        if(!marked(e))return found;
        var f=BODIES.get(e);if(f==null||!valid(e))return List.of();
        return found.stream().filter(t->t==f.foe).limit(1).toList();
    }
    public static boolean damage(Entity t,DamageSource d){
        if(d==null||!(d.getDirectEntity() instanceof MagicExplosion p)||!marked(p))return true;
        var f=BODIES.get(p);
        return f!=null&&allowed(p,t)&&d.getEntity()==f.actor&&d.is(DamageTypes.EXPLOSION)
            &&d instanceof TensuraDamageSource s&&s.tensura$getAbilityInstance()!=null
            &&s.tensura$getAbilityInstance().getSkill()==f.skill.getSkill()&&s.tensura$getAbilityMode()==0;
    }
    private static Set<Lease> active(){var set=new HashSet<Lease>();set.addAll(STARTED.values());set.addAll(BODIES.values());return set;}
    static void targetChanged(net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent e){
        if(!e.isCanceled()&&e.getEntity().level() instanceof ServerLevel w&&w.getServer().isSameThread())for(var f:active())if(e.getEntity()==f.actor&&e.getNewAboutToBeSetTarget()!=f.foe
            ||e.getEntity()==f.foe&&e.getNewAboutToBeSetTarget()!=f.actor)f.revoked=true;
    }
    static void leave(net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent e){
        var who=e.getEntity();
        if(!(who.level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        if(who instanceof MagicExplosion b){BODIES.remove(b);return;}
        for(var f:active())if(who==f.actor||who==f.foe)f.revoked=true;
        if(who instanceof Mob a)finish(a,null);
    }
    static void stopped(net.neoforged.neoforge.event.server.ServerStoppedEvent e){STARTED.clear();BODIES.clear();NEXT.clear();}
}

