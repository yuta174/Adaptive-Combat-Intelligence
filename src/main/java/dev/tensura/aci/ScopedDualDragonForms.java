package dev.tensura.aci;

import com.github.hvnbael.trnightmare.ability.magic.DragonSlayerKit;
import com.github.hvnbael.trnightmare.ability.magic.dualdragon.DualDragon;
import com.github.hvnbael.trnightmare.ability.magic.dualdragon.DualDragonModeMagic;
import com.github.hvnbael.trnightmare.ability.magic.dualdragon.HybridDragon;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmareDualDragonMagicConfig;
import dev.tensura.aci.mixin.ScopedDualDragonState;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import java.lang.ref.WeakReference;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/** Native first-release stance ownership. No recast/finisher or generated provider state. */
public enum ScopedDualDragonForms implements AciApi.Adapter {
    LIGHTNING_FLAME("lightning_flame","LightningFlame"),IRON_SHADOW("iron_shadow","IronShadow");
    public static final String DUO="com.github.hvnbael.trnightmare.ability.magic.dualdragon.";
    static final double FEE=40000D;
    static final int LIFE=600;
    private static final ResourceLocation FIRE=ResourceLocation.parse("trnightmare:fire_dragon_roar");
    private static final ResourceLocation LIGHTNING=ResourceLocation.parse("trnightmare:lightning_dragon_roar");
    private final ResourceLocation id;
    private final String className;
    ScopedDualDragonForms(String name,String type){
        id=ResourceLocation.parse("trnightmare:"+name+"_dragon_mode");className=DUO+type+"DragonModeMagic";
    }
    private static final class Profile {
        static final boolean MATCH=OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11)&&VerifiedLanes.pinnedCore();
    }
    private static final class Lease {
        final ScopedDualDragonForms lane;
        final WeakReference<Mob> actor,foe;
        final WeakReference<ManasSkillInstance> slot;
        final ServerLevel world;
        final int key;
        final long born;
        Object nativeState;
        net.minecraft.world.entity.ai.attributes.AttributeModifier reach;
        boolean enter,attempted,paid,ready,revoked;
        Lease(ScopedDualDragonForms lane,Mob a,Mob t,ManasSkillInstance i,int key){
            this.lane=lane;actor=new WeakReference<>(a);foe=new WeakReference<>(t);slot=new WeakReference<>(i);
            world=(ServerLevel)a.level();this.key=key;born=world.getGameTime();
        }
    }
    private static final Map<Mob,Lease> STANCES=new WeakHashMap<>();
    private static final Map<Mob,Long> NEXT=new WeakHashMap<>();
    private static final ThreadLocal<Lease> CAST=new ThreadLocal<>();
    private static final ThreadLocal<Lease> SPIKE=new ThreadLocal<>();
    private static final class Declined extends RuntimeException{Declined(){super(null,null,false,false);}}
    static ScopedDualDragonForms adapter(ManasSkillInstance i){
        if(!Settings.dualDragonFirstForms||!Settings.enabled||!Settings.verifiedDefaults||!Settings.nightmaresMagic
            ||Settings.legacyNativeAdapters||i==null||!Profile.MATCH||!StockCastOwnership.pinnedPair()||i.getModes()!=1)return null;
        for(var r:values())if(r.id.equals(i.getSkillId())&&r.className.equals(i.getSkill().getClass().getName()))return r;
        return null;
    }
    private static boolean tuning(ScopedDualDragonForms r){
        var q=NightmareDualDragonMagicConfig.get();
        if(r==LIGHTNING_FLAME){
            var c=q.LightningFlame;
            return c.magiculeCost==FEE&&c.durationSeconds==30&&c.cooldown==120&&c.damageMultiplier==1.15f
                &&c.arcShare==.35F&&c.arcRange==6&&c.arcFallbackToTarget&&c.igniteSeconds==4;
        }
        var c=q.IronShadow;
        return c.magiculeCost==FEE&&c.durationSeconds==30&&c.cooldown==120&&c.extraReach==3D
            &&c.damageReduction==.25f&&c.spikeChance==.25f&&c.spikeDamage==60&&c.spikeDelayTicks==4;
    }
    private static boolean permanent(ManasSkillInstance i){
        return i!=null&&!i.isTemporarySkill()&&!i.isSubInstance()&&!i.shouldRemove()&&!i.isToggled()&&i.getMastery()>=0;
    }
    private static boolean pair(ScopedDualDragonForms r,Mob a,Mob foe,ManasSkillInstance i){
        if(r==null||a==null||foe==null||adapter(i)!=r||!(i.getSkill() instanceof DualDragonModeMagic m)
            ||a.getClass()!=GoblinEntity.class||foe.getClass()!=Zombie.class||!(a.level() instanceof ServerLevel w)
            ||!w.getServer().isSameThread()||foe.level()!=w||w.getEntity(a.getUUID())!=a||w.getEntity(foe.getUUID())!=foe
            ||a.getTarget()!=foe||foe.getTarget()!=a||!a.isAlive()||!foe.isAlive()||a.isRemoved()||foe.isRemoved()
            ||a.isBaby()||foe.isBaby()||a.isNoAi()||foe.isNoAi()||a.isPassenger()||foe.isPassenger()||a.isVehicle()||foe.isVehicle()
            ||a.isUsingItem()||a.isSleeping()||a.isShiftKeyDown()||a.isInLiquid()||foe.isInLiquid()
            ||!Combat.eligibleBaseDelayedAttack(a,foe)||!a.hasLineOfSight(foe)||a.distanceToSqr(foe)>144
            ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(foe)||!NativeOwnership.singleOwnerLane(a,foe,null)
            ||StockCastOwnership.blocksAci(a)||NativeOrigins.changing(a)||NativeOrigins.changing(foe)
            ||SerpentLance.summoned(a)||SerpentLance.summoned(foe)||DragonForceModes.carrying(a)||SlayerModes.pending(a)
            ||w.getNearestPlayer(a,40)!=null||w.getNearestPlayer(foe,40)!=null||!permanent(i)||i.isMastered(a)
            ||!i.canInteractSkill(a)||!m.kind().name().equals(r.name())||!tuning(r)||!DualDragon.knowsBoth(a,m.kind()))return false;
        var book=SkillAPI.getSkillsFrom(a);
        var bound=a.getBoundingBox().minmax(foe.getBoundingBox()).inflate(2);
        return book!=null&&book.getSkill(r.id).orElse(null)==i&&w.getWorldBorder().isWithinBounds(bound)
            &&w.hasChunksAt(BlockPos.containing(bound.minX,bound.minY,bound.minZ),BlockPos.containing(bound.maxX,bound.maxY,bound.maxZ));
    }
    private static boolean useful(ScopedDualDragonForms r,Mob a,Mob t){
        if(r==IRON_SHADOW){
            var h=a.getLastDamageSource();int since=a.tickCount-a.getLastHurtByMobTimestamp();
            return a.getHealth()>a.getMaxHealth()*.25F&&a.getHealth()<=a.getMaxHealth()*.85F
                &&a.getLastHurtByMob()==t&&since>=0&&since<=35&&h!=null&&melee(h,t)
                &&a.distanceToSqr(t)<=25;
        }
        var g=SkillAPI.getSkillsFrom(a);if(g==null)return false;
        var fire=g.getSkill(FIRE).orElse(null);var lightning=g.getSkill(LIGHTNING).orElse(null);
        return a.distanceToSqr(t)>=9&&a.distanceToSqr(t)<=81&&permanent(fire)&&permanent(lightning)
            &&(!fire.onCoolDown(0)&&fire.canActivateSkill(a,0)&&!GrimoireBursts.adapters(fire).isEmpty()
               ||!lightning.onCoolDown(0)&&lightning.canActivateSkill(a,0)&&!GrimoireBursts.adapters(lightning).isEmpty());
    }
    private static boolean ready(ScopedDualDragonForms r,Mob a,Mob t,ManasSkillInstance i){
        if(!pair(r,a,t,i)||!useful(r,a,t)||a.level().getGameTime()<NEXT.getOrDefault(a,0L)
            ||i.onCoolDown(0)||!i.canActivateSkill(a,0)||ScopedDualDragonState.aci$records().containsKey(a.getUUID())
            ||HybridDragon.active(a)!=null||DualDragon.onCooldown(a,((DualDragonModeMagic)i.getSkill()).kind()))return false;
        var nativeSkill=(DualDragonModeMagic)i.getSkill();
        if(!a.getAttributes().hasAttribute(TensuraAttributes.MAX_MAGICULE))return false;
        var e=TensuraStorages.getExistenceFrom(a);double max=a.getAttributeValue(TensuraAttributes.MAX_MAGICULE);
        var range=a.getAttribute(Attributes.ENTITY_INTERACTION_RANGE);
        return nativeSkill.getDefaultCastTime()==0&&nativeSkill.getMagiculeCost(a,i,0)==FEE&&nativeSkill.getAuraCost(a,i,0)==0
            &&(range==null||range.getModifier(ScopedDualDragonState.aci$reachId())==null)
            &&e!=null&&Double.isFinite(max)&&max>0&&Double.isFinite(e.getMagicule())&&Double.isFinite(e.getAura())
            &&e.getMagicule()>=FEE+(r==LIGHTNING_FLAME?14000:0)+max*.10;
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        return a.getTarget() instanceof Mob foe&&ready(adapter(i),a,foe,i);
    }
    public AciApi.Role role(){return AciApi.Role.BUFF;}
    public int mode(){return 0;}
    public boolean selfOnly(){return true;}
    public boolean defensive(){return this==IRON_SHADOW;}
    public int castTicks(Mob a,ManasSkillInstance i){return 1;}
    public double priority(){return 91;}
    public double range(Mob a,ManasSkillInstance i){return 1;}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return t==a&&adapter(i)==this&&candidate(a,i);}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a;}
    private static boolean exactSlot(Lease f,ManasSkillInstance i){
        var a=f.actor.get();var slots=a==null?null:TensuraStorages.getAbilityFrom(a);
        return i!=null&&f.slot.get()==i&&slots!=null&&slots.isAbilityInActivePreset(f.key,i.getSkill(),0);
    }
    static boolean release(Mob a,LivingEntity foe,ManasSkillInstance i,int key,Runnable original){
        var r=adapter(i);if(CAST.get()!=null||!(foe instanceof Mob t)||!ready(r,a,t,i))return false;
        var f=new Lease(r,a,t,i,key);if(!exactSlot(f,i))return false;
        CAST.set(f);try{
            original.run();f.ready=f.nativeState!=null&&f.paid&&!f.revoked&&nowOwns(f)&&pair(r,a,t,i);
            return f.ready;
        }catch(Declined declined){return false;}
        finally{
            CAST.remove();
            if(f.attempted)NEXT.put(a,f.born+40);
            if(!f.ready&&f.nativeState!=null)retire(a,f);
        }
    }
    public static boolean entry(ManasSkillInstance i,LivingEntity actor,int held,int key,int mode){
        var f=CAST.get();
        if(f==null||f.actor.get()!=actor)return state(actor)==null;
        if(f.enter||f.key!=key||f.slot.get()!=i||mode!=0||held>2||held<0||!exactSlot(f,i)||!ready(f.lane,f.actor.get(),f.foe.get(),i))return false;
        f.enter=true;return true;
    }
    public static boolean pay(LivingEntity actor,ManasSkillInstance i,int mode,BooleanSupplier original){
        var f=CAST.get();if(f==null||f.actor.get()!=actor)return original.getAsBoolean();
        var a=f.actor.get();if(!f.enter||f.attempted||mode!=0||!exactSlot(f,i)||!ready(f.lane,a,f.foe.get(),i))return true;
        f.attempted=true;
        var ep=TensuraStorages.getExistenceFrom(a);double before=ep.getMagicule(),ap=ep.getAura();
        if(original.getAsBoolean())return true;
        f.paid=ep==TensuraStorages.getExistenceFrom(a)&&Math.abs(before-ep.getMagicule()-FEE)<1.e-5&&ep.getAura()==ap;
        return !f.paid||!pair(f.lane,a,f.foe.get(),i);
    }
    public static boolean start(LivingEntity actor,DualDragon.Mode mode,int life,ManasSkillInstance i){
        var f=CAST.get();if(f==null||f.actor.get()!=actor)return true;
        if(!f.paid||f.revoked||life!=LIFE||mode==null||!mode.name().equals(f.lane.name())||f.nativeState!=null
            ||ScopedDualDragonState.aci$records().containsKey(actor.getUUID())||HybridDragon.active(actor)!=null
            ||!exactSlot(f,i)||!pair(f.lane,f.actor.get(),f.foe.get(),i))throw new Declined();
        return true;
    }
    public static Object put(Map<UUID,Object> map,UUID id,Object value,LivingEntity actor,Supplier<Object> original){
        var f=CAST.get();if(f==null||f.actor.get()!=actor)return original.get();
        if(map!=ScopedDualDragonState.aci$records()||value==null||!actor.getUUID().equals(id)||map.containsKey(id)
            ||!f.paid||f.revoked||f.nativeState!=null||!exactSlot(f,f.slot.get())||!pair(f.lane,f.actor.get(),f.foe.get(),f.slot.get()))throw new Declined();
        f.nativeState=value;STANCES.put(f.actor.get(),f);
        var prior=original.get();
        if(prior!=null||map.get(id)!=value)throw new Declined();
        return prior;
    }
    private static boolean nowOwns(Lease f){
        var a=f.actor.get();
        return a!=null&&f.nativeState!=null&&ScopedDualDragonState.aci$records().get(a.getUUID())==f.nativeState;
    }
    private static Lease state(LivingEntity a){
        if(!(a instanceof Mob m)||!(a.level() instanceof ServerLevel)||STANCES.isEmpty())return null;
        var f=STANCES.get(m);return f!=null&&nowOwns(f)?f:null;
    }
    private static boolean hasAuthority(Lease f,LivingEntity t){
        return f!=null&&f.ready&&!f.revoked&&t==f.foe.get()&&f.world.getGameTime()-f.born<LIFE
            &&nowOwns(f)&&pair(f.lane,f.actor.get(),f.foe.get(),f.slot.get());
    }
    private static boolean melee(DamageSource s,LivingEntity from){
        return s!=null&&s.is(DamageTypes.MOB_ATTACK)&&s.getEntity()==from&&s.getDirectEntity()==from;
    }
    public static boolean outgoing(DragonSlayerKit.Striker s,LivingEntity target){
        var f=state(s.caster());if(f==null||f.lane!=LIGHTNING_FLAME)return true;
        if(s.instance()==null||s.mode()!=0||!(FIRE.equals(s.instance().getSkillId())||LIGHTNING.equals(s.instance().getSkillId()))
            ||!hasAuthority(f,target))return false;
        var book=SkillAPI.getSkillsFrom(s.caster());
        return book!=null&&book.getSkill(s.instance().getSkillId()).orElse(null)==s.instance();
    }
    static boolean lightningOriginal(LivingEntity a,LivingEntity tseen){
        var f=state(a);return f!=null&&f.lane==LIGHTNING_FLAME&&hasAuthority(f,tseen);
    }
    public static boolean candidateArc(LivingEntity actor,LivingEntity primary,LivingEntity candidate){
        var f=state(actor);
        // Preserve the original native fallback. It will occur only if the real scan found no other allowed foe.
        return f==null||f.lane!=LIGHTNING_FLAME||hasAuthority(f,primary)&&candidate==primary;
    }
    public static boolean originalArcWrite(LivingEntity a,Entity t){
        var f=state(a);return f==null||f.lane!=LIGHTNING_FLAME||t==f.foe.get()&&hasAuthority(f,(LivingEntity)t);
    }
    public static boolean innateControl(LivingEntity a){return state(a)==null;}
    public static boolean incoming(LivingEntity a,DamageSource source){
        var f=state(a);return f==null||f.lane!=IRON_SHADOW||melee(source,f.foe.get())&&hasAuthority(f,f.foe.get());
    }
    public static boolean originalMelee(LivingEntity a,LivingEntity t,DamageSource source){
        var f=state(a);return f==null||f.lane!=IRON_SHADOW||melee(source,a)&&hasAuthority(f,t);
    }
    public static Runnable spikeTask(LivingEntity a,LivingEntity t,ServerLevel w,int wait,Runnable task){
        var f=state(a);if(f==null)return task;
        return ()->{
            if(f.lane!=IRON_SHADOW||f.world!=w||wait!=4||!hasAuthority(f,t)||SPIKE.get()!=null)return;
            SPIKE.set(f);try{task.run();}finally{SPIKE.remove();}
        };
    }
    public static boolean spikeWrite(LivingEntity t){var f=SPIKE.get();return f==null||hasAuthority(f,t);}
    public static void addReach(LivingEntity a,net.minecraft.world.entity.ai.attributes.AttributeInstance attr,
            net.minecraft.world.entity.ai.attributes.AttributeModifier modifier,Runnable original){
        var f=state(a);if(f==null){original.run();return;}
        if(f.lane!=IRON_SHADOW||!hasAuthority(f,f.foe.get())||f.reach!=null
            ||attr.getModifier(ScopedDualDragonState.aci$reachId())!=null)return;
        original.run();if(attr.getModifier(ScopedDualDragonState.aci$reachId())==modifier)f.reach=modifier;
    }
    public static boolean removeReach(LivingEntity a,net.minecraft.world.entity.ai.attributes.AttributeInstance attr,
            ResourceLocation id,BooleanSupplier original){
        var f=a instanceof Mob m?STANCES.get(m):null;
        if(f==null)return original.getAsBoolean();
        var current=ScopedDualDragonState.aci$records().get(a.getUUID());
        if(current!=null&&current!=f.nativeState)return original.getAsBoolean();
        if(f.reach==null||attr.getModifier(id)!=f.reach)return false;
        boolean ok=original.getAsBoolean();if(ok)f.reach=null;return ok;
    }
    private static void revoke(Lease f){
        f.revoked=true;
        var a=f.actor.get();
        if(a==null||!f.world.getServer().isSameThread()||f.reach==null)return;
        var attr=a.getAttribute(Attributes.ENTITY_INTERACTION_RANGE);
        var id=ScopedDualDragonState.aci$reachId();
        if(attr!=null&&attr.getModifier(id)==f.reach)attr.removeModifier(id);
        f.reach=null;
    }
    private static void retire(Mob a,Lease f){
        revoke(f);
        if(nowOwns(f))DualDragon.end(a,true);
        STANCES.remove(a,f);
    }
    static void tick(EntityTickEvent.Post e){
        if(!(e.getEntity() instanceof Mob a)||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        var f=STANCES.get(a);
        if(f!=null&&!hasAuthority(f,f.foe.get()))retire(a,f);
    }
    private static boolean changed(Lease f,LivingChangeTargetEvent e){
        var a=f.actor.get();var t=f.foe.get();
        return e.getEntity()==a&&e.getNewAboutToBeSetTarget()!=t||e.getEntity()==t&&e.getNewAboutToBeSetTarget()!=a;
    }
    static void target(LivingChangeTargetEvent e){
        if(e.isCanceled())return;
        var f=CAST.get();if(f!=null&&changed(f,e))revoke(f);
        for(var x:STANCES.values())if(changed(x,e))revoke(x);
    }
    static void leave(EntityLeaveLevelEvent e){
        if(!(e.getLevel() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        for(var f:STANCES.values())if(e.getEntity()==f.actor.get()||e.getEntity()==f.foe.get())revoke(f);
    }
    static void stopped(ServerStoppedEvent e){
        STANCES.entrySet().removeIf(x->x.getValue().world.getServer()==e.getServer());
        NEXT.keySet().removeIf(a->a==null||a.level().getServer()==e.getServer());
    }
}
