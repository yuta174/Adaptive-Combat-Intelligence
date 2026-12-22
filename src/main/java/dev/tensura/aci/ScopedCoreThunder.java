package dev.tensura.aci;

import com.mojang.datafixers.util.Pair;
import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.magic.aspectual.lightning.ThunderMagic;
import io.github.manasmods.tensura.config.ability.magic.AspectualMagicConfig;
import io.github.manasmods.tensura.entity.magic.lightning.TensuraLightningBolt;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.EnergyHelper;
import io.github.manasmods.tensura.util.ObjectSelectionHelper;
import java.lang.ref.WeakReference;
import java.util.*;
import java.util.function.*;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/** One real native held/released Thunder bolt, reusing the scoped normal-lightning family. */
public enum ScopedCoreThunder implements AciApi.Adapter {
    INPUT,PURPLE;
    public interface Woven {}
    static final ResourceLocation ID=ResourceLocation.parse("tensura:thunder");
    static final ResourceLocation PURPLE_ID=ResourceLocation.parse("ascension:purple_lightning");
    private static final String PURPLE_CLASS="com.simplygray.tensuraaddon.skill.PurpleLightningSkill";
    static final String PURPLE_BOLT="com.simplygray.tensuraaddon.entity.PurpleLightningBolt";
    static final net.minecraft.resources.ResourceKey<net.minecraft.world.damagesource.DamageType> PURPLE_DAMAGE=
        net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DAMAGE_TYPE,PURPLE_ID);
    private static final Map<Mob,Long> PURPLE_NEXT=new WeakHashMap<>();
    static final float RADIUS=3F, MAGIC_HIT=100F;
    static final double COST=30000D;
    private static final int WINDUP=20, COOLDOWN=3, CAPTURE_LIFE=26;
    private static final double NATIVE_RANGE=30D, RANGE=22D;
    private static final String SEAL="tensura_aci_thunder_point_v1";
    private static final class Profile {
        static final boolean MATCH=OfflinePackProjectileProfile.matches(), ASCENSION=ascension();
        private static boolean ascension(){
            try{return MATCH&&NightmareDiscovery.hasDigest("ascension","e60daf54c5728a900c65a49bb34723f7b20b4b3efb856a25bae44714cebb35b6");}
            catch(java.io.IOException|java.security.GeneralSecurityException|RuntimeException|LinkageError e){return false;}
        }
    }
    private enum Phase { PRESS,HOLD,RELEASE }
    private record Dispatch(Lease f,Phase phase){}
    private static final ThreadLocal<Dispatch> ACTIVE=new ThreadLocal<>();
    private static final Map<Mob,Lease> CHARGES=new WeakHashMap<>();
    private static final Map<TensuraLightningBolt,Lease> BOLTS=new WeakHashMap<>();
    static final class Lease {
        final WeakReference<Mob> actor,foe;final WeakReference<ManasSkillInstance> skill;
        final WeakReference<ServerLevel> world;final UUID token=UUID.randomUUID();final int key;final long born;
        WeakReference<TensuraLightningBolt> bolt;
        final boolean purple;
        boolean entered,pressCommitted,releaseEntered,tried,paid,revoked,armed,sidecar;
        int ticks;
        Vec3 picked;
        Lease(Mob a,Mob t,ManasSkillInstance i,int key){
            actor=new WeakReference<>(a);foe=new WeakReference<>(t);skill=new WeakReference<>(i);world=new WeakReference<>((ServerLevel)a.level());
            this.key=key;born=a.level().getGameTime();purple=PURPLE_ID.equals(i.getSkillId());
        }
        Vec3 boltPoint(){return picked==null?null:picked.add(0,.2F,0);}
    }
    private static final class Rejected extends RuntimeException { Rejected(){super(null,null,false,false);} }
    static boolean nativeShape(ManasSkillInstance i){
        return i!=null&&i.getSkill() instanceof Woven&&i.getModes()==1
            &&(ID.equals(i.getSkillId())&&i.getSkill().getClass()==ThunderMagic.class
                ||PURPLE_ID.equals(i.getSkillId())&&PURPLE_CLASS.equals(i.getSkill().getClass().getName()));
    }
    static ScopedCoreThunder adapter(ManasSkillInstance i){
        if(!nativeShape(i)||!Settings.enabled||!Settings.verifiedDefaults||Settings.legacyNativeAdapters
            ||!Profile.MATCH||!VerifiedLanes.pinnedCore()||!StockCastOwnership.pinnedPair())return null;
        if(PURPLE_ID.equals(i.getSkillId()))return Profile.ASCENSION&&Settings.purpleLightning?PURPLE:null;
        return Settings.coreThunder?INPUT:null;
    }
    static boolean matches(ManasSkillInstance i){return adapter(i)!=null;}
    static boolean tracked(AciApi.Adapter a){return a==INPUT||a==PURPLE;}
    private static boolean point(CompoundTag tag){
        return tag!=null&&tag.contains("circleX",Tag.TAG_DOUBLE)&&tag.contains("circleY",Tag.TAG_DOUBLE)&&tag.contains("circleZ",Tag.TAG_DOUBLE);
    }
    private static Vec3 pointFrom(CompoundTag tag){return point(tag)?new Vec3(tag.getDouble("circleX"),tag.getDouble("circleY"),tag.getDouble("circleZ")):null;}
    private static boolean empty(ManasSkillInstance i){
        var n=i.getTag();return n==null||!n.contains(SEAL)&&!n.contains("circleX")&&!n.contains("circleY")&&!n.contains("circleZ");
    }
    private static boolean seal(Lease f){
        var i=f.skill.get();var n=i==null?null:i.getTag();
        return n!=null&&n.contains(SEAL,Tag.TAG_COMPOUND)&&n.getCompound(SEAL).hasUUID("token")
            &&f.token.equals(n.getCompound(SEAL).getUUID("token"))&&f.picked!=null&&f.picked.equals(pointFrom(n));
    }
    private static void rememberPoint(Lease f){
        var a=f.actor.get();var i=f.skill.get();var n=i.getOrCreateTag();var own=new CompoundTag();
        own.putUUID("actor",a.getUUID());own.putUUID("token",f.token);
        own.putDouble("circleX",f.picked.x);own.putDouble("circleY",f.picked.y);own.putDouble("circleZ",f.picked.z);
        n.put(SEAL,own);i.markDirty();
    }
    private static void clearPoint(Mob a,ManasSkillInstance i,UUID token){
        var n=i==null?null:i.getTag();if(n==null||!n.contains(SEAL,Tag.TAG_COMPOUND))return;
        var own=n.getCompound(SEAL);
        if(!own.hasUUID("actor")||!a.getUUID().equals(own.getUUID("actor"))||!own.hasUUID("token")
            ||token!=null&&!token.equals(own.getUUID("token")))return;
        if(point(own)&&Objects.equals(pointFrom(n),pointFrom(own))){
            n.remove("circleX");n.remove("circleY");n.remove("circleZ");
        }
        n.remove(SEAL);i.markDirty();
    }
    private static boolean config(Mob a,ManasSkillInstance i){
        var c=ConfigRegistry.getConfig(AspectualMagicConfig.class).Thunder;var m=(io.github.manasmods.tensura.ability.magic.Magic)i.getSkill();
        return c!=null&&c.castTime==WINDUP&&c.range==NATIVE_RANGE&&c.blastRadius==RADIUS&&c.magicDamage==MAGIC_HIT
            &&c.blastRadiusMastered==5F&&c.magicDamageMastered==200F&&c.cooldown==COOLDOWN&&c.cooldownMastered==1
            &&m.getCastingTime(i,a)==WINDUP&&m.getMagiculeCost(a,i,0)==COST&&m.getAuraCost(a,i,0)==0D;
    }
    private static boolean common(Mob a,Mob t,ManasSkillInstance i){
        if(a==null||t==null||!matches(i)||a.getClass()!=GoblinEntity.class||t.getClass()!=Zombie.class
            ||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()||t.level()!=w
            ||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t||!a.isAlive()||!t.isAlive()
            ||a.getTarget()!=t||t.getTarget()!=a||!a.hasLineOfSight(t)||!t.isPickable()||t.isInvulnerable()
            ||a.isBaby()||t.isBaby()||a.isNoAi()||t.isNoAi()||a.isPassenger()||a.isVehicle()||t.isPassenger()||t.isVehicle()
            ||a.isUsingItem()||a.isShiftKeyDown()||a.isSleeping()||a.isInLiquid()||t.isInLiquid()||a.isAlliedTo(t)||t.isAlliedTo(a)
            ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)||!NativeOwnership.singleOwnerLane(a,t,null)
            ||!Combat.eligibleBaseDelayedAttack(a,t)||StockCastOwnership.blocksAci(a)||NativeOrigins.changing(a)||NativeOrigins.changing(t)
            ||SerpentLance.summoned(a)||SerpentLance.summoned(t)||w.getNearestPlayer(a,64)!=null||w.getNearestPlayer(t,64)!=null
            ||a.distanceToSqr(t)<9D||a.distanceToSqr(t)>RANGE*RANGE||i.isTemporarySkill()||i.isSubInstance()||i.shouldRemove()||i.isToggled()
            ||!Double.isFinite(i.getMastery())||i.getMastery()<0||i.isMastered(a)||!i.canInteractSkill(a)||!config(a,i))return false;
        var storage=SkillAPI.getSkillsFrom(a);
        return storage!=null&&storage.getSkill(i.getSkillId()).orElse(null)==i;
    }
    private static boolean pickedNear(Lease f){
        var w=f.world.get();var t=f.foe.get();var p=f.boltPoint();
        return w!=null&&t!=null&&p!=null&&t.distanceToSqr(p)<4D&&MysticLightningRoutes.loaded(w,new AABB(p,p).inflate(RADIUS+2D))
            &&w.getFluidState(net.minecraft.core.BlockPos.containing(p)).isEmpty();
    }
    static boolean bodyLive(Lease f){
        return f!=null&&f.armed&&!f.revoked&&common(f.actor.get(),f.foe.get(),f.skill.get())&&pickedNear(f);
    }
    private static boolean slot(Lease f){
        var a=f.actor.get();var i=f.skill.get();var b=a==null?null:TensuraStorages.getAbilityFrom(a);
        return i!=null&&b!=null&&b.isAbilityInActivePreset(f.key,i.getSkill(),0);
    }
    private static boolean prep(Lease f,boolean needsTag){
        var a=f.actor.get();var t=f.foe.get();var i=f.skill.get();
        return !f.revoked&&common(a,t,i)&&a.level()==f.world.get()&&a.level().getGameTime()-f.born<=CAPTURE_LIFE
            &&(!needsTag||seal(f)&&pickedNear(f));
    }
    private static boolean budget(Mob a,ManasSkillInstance i){
        var ep=TensuraStorages.getExistenceFrom(a);double max=EnergyHelper.getMaxMagicule(a);
        if(ep==null||!Double.isFinite(max)||max<=0||!Double.isFinite(ep.getMagicule())||!Double.isFinite(ep.getAura())
            ||ep.getMagicule()<COST+Math.max(1D,max*.1D)||!(i.getSkill() instanceof io.github.manasmods.tensura.ability.magic.Magic m)
            ||!a.getAttributes().hasAttribute(io.github.manasmods.tensura.registry.attribute.TensuraAttributes.ABILITY_MASTERY_GAIN)
            ||i.onCoolDown(0)||!i.canActivateSkill(a,0)||m.isCastingBlocked(i,a))return false;
        double gain=a.getAttributeValue(io.github.manasmods.tensura.registry.attribute.TensuraAttributes.ABILITY_MASTERY_GAIN);
        return Double.isFinite(gain)&&gain>=0&&i.getMastery()+gain<i.getMaxMastery();
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        if(!(a.getTarget() instanceof Mob t)||!common(a,t,i)||!budget(a,i))return false;
        if(PURPLE_ID.equals(i.getSkillId())&&a.level().getGameTime()<PURPLE_NEXT.getOrDefault(a,0L))return false;
        var f=CHARGES.get(a);
        return f==null?empty(i)&&BlackLightningPress.thunderRoom((ServerLevel)a.level(),a):f.foe.get()==t&&f.skill.get()==i&&prep(f,true);
    }
    private static boolean ray(Mob a,Mob t){
        var w=(ServerLevel)a.level();var start=a.getEyePosition();var end=start.add(a.getLookAngle().scale(NATIVE_RANGE));
        return MysticLightningRoutes.loaded(w,new AABB(start,end).inflate(1D))
            &&ObjectSelectionHelper.getTargetingEntity(a,NATIVE_RANGE,false,true)==t;
    }
    static boolean aim(Mob a,LivingEntity target,ManasSkillInstance i){
        if(!(target instanceof Mob t)||a.getTarget()!=t||!candidate(a,i))return false;
        a.lookAt(Anchor.EYES,t.getBoundingBox().getCenter());a.setYHeadRot(a.getYRot());return ray(a,t);
    }
    public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    public int mode(){return 0;}
    public double priority(){return 69;}
    public double range(Mob a,ManasSkillInstance i){return RANGE;}
    public int castTicks(Mob a,ManasSkillInstance i){return WINDUP;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public boolean eligible(Mob a,LivingEntity target,ManasSkillInstance i){return adapter(i)==this&&target==a.getTarget()&&candidate(a,i);}
    private static void cancel(Lease f){
        f.revoked=true;var a=f.actor.get();if(a!=null&&CHARGES.remove(a,f))clearPoint(a,f.skill.get(),f.token);
    }
    static boolean press(Mob a,LivingEntity target,ManasSkillInstance i,int key,BooleanSupplier original){
        if(ACTIVE.get()!=null||!(target instanceof Mob t)||CHARGES.containsKey(a)||!aim(a,t,i)||!empty(i))return false;
        var f=new Lease(a,t,i,key);if(!slot(f))return false;
        ACTIVE.set(new Dispatch(f,Phase.PRESS));boolean ok=false;
        try{
            if(!original.getAsBoolean()||!f.entered||!f.pressCommitted||!slot(f)||!prep(f,true))return false;
            CHARGES.put(a,f);ok=true;return true;
        }catch(Rejected ignored){return false;}
        finally{ACTIVE.remove();if(!ok)clearPoint(a,i,f.token);}
    }
    static boolean hold(Mob a,LivingEntity target,ManasSkillInstance i,int key,int duration,BooleanSupplier original){
        var f=CHARGES.get(a);if(ACTIVE.get()!=null||f==null||f.foe.get()!=target||f.skill.get()!=i||f.key!=key
            ||duration!=f.ticks||duration>=WINDUP||!slot(f)||!prep(f,true)||!budget(a,i))return false;
        ACTIVE.set(new Dispatch(f,Phase.HOLD));
        try{boolean ok=original.getAsBoolean()&&prep(f,true)&&slot(f);if(ok)f.ticks++;return ok;}
        finally{ACTIVE.remove();}
    }
    static boolean release(Mob a,LivingEntity target,ManasSkillInstance i,int key,Runnable original){
        var f=CHARGES.get(a);if(ACTIVE.get()!=null||f==null||f.foe.get()!=target||f.skill.get()!=i||f.key!=key
            ||f.ticks!=WINDUP||!slot(f)||!prep(f,true)||!budget(a,i)||!ray(a,f.foe.get()))return false;
        ACTIVE.set(new Dispatch(f,Phase.RELEASE));
        try{
            original.run();var b=f.bolt==null?null:f.bolt.get();
            if(!f.paid||b==null||!prep(f,true)||!slot(f)||(f.purple?!f.sidecar||i.onCoolDown(0):i.getCoolDown(0)!=COOLDOWN))return false;
            f.armed=true;if(!BlackLightningPress.armThunder(b,f)){f.armed=false;return false;}
            BOLTS.put(b,f);return true;
        }catch(Rejected rejected){return false;}
        finally{
            if(!f.armed){var failed=f.bolt==null?null:f.bolt.get();if(failed!=null)BlackLightningPress.abortThunder(failed,f);}
            // The pinned Purple provider never sets its Thunder cooldown on release. Keep its
            // native skill state; only space ACI's own already-paid attempts.
            if(f.purple&&f.tried)PURPLE_NEXT.put(a,a.level().getGameTime()+20L*COOLDOWN);
            ACTIVE.remove();
            CHARGES.remove(a,f);clearPoint(a,i,f.token);
        }
    }
    private static Dispatch active(LivingEntity a){var d=ACTIVE.get();return d!=null&&d.f.actor.get()==a?d:null;}
    public static void nativePress(LivingEntity actor,ManasSkillInstance i,int key,int mode,Runnable original){
        var d=active(actor);
        if(d==null){
            if(actor instanceof Mob a){var old=CHARGES.get(a);if(old!=null&&old.skill.get()==i)cancel(old);}
            original.run();return;
        }
        var f=d.f;
        if(d.phase!=Phase.PRESS||f.entered||f.skill.get()!=i||mode!=0||key!=f.key||!empty(i)||!slot(f)||!prep(f,false))throw new Rejected();
        f.entered=true;original.run();
        if(f.picked==null||!f.picked.equals(pointFrom(i.getTag())))throw new Rejected();
        rememberPoint(f);f.pressCommitted=true;
    }
    public static LivingEntity pick(LivingEntity a,double range,boolean one,boolean two,Supplier<LivingEntity> original){
        var d=active(a);if(d==null)return original.get();
        var f=d.f;if(d.phase!=Phase.PRESS||!f.entered||f.picked!=null||range!=NATIVE_RANGE||one||!two||!slot(f)||!prep(f,false))throw new Rejected();
        var t=original.get();
        if(t!=f.foe.get()||!prep(f,false)||!slot(f))throw new Rejected();
        f.picked=t.position();if(!pickedNear(f))throw new Rejected();
        return t;
    }
    public static boolean drawCircle(LivingEntity a,ManasSkillInstance i){
        var d=active(a);
        return d==null||d.phase!=Phase.HOLD||d.f.skill.get()!=i; // no unleased server circle; native hold visuals otherwise remain
    }
    public static void nativeRelease(LivingEntity actor,ManasSkillInstance i,int ticks,int key,int mode,Runnable original){
        var d=active(actor);
        if(d==null){
            if(actor instanceof Mob a){var old=CHARGES.get(a);if(old!=null&&old.skill.get()==i){cancel(old);return;}}
            original.run();return;
        }
        var f=d.f;
        if(d.phase!=Phase.RELEASE||f.releaseEntered||f.skill.get()!=i||mode!=0||key!=f.key||ticks!=WINDUP
            ||!slot(f)||!prep(f,true))throw new Rejected();
        f.releaseEntered=true;original.run();
    }
    public static boolean payment(LivingEntity actor,ManasSkillInstance i,int mode,BooleanSupplier original){
        var d=active(actor);if(d==null)return original.getAsBoolean();
        var f=d.f;var a=f.actor.get();
        if(d.phase!=Phase.RELEASE||!f.releaseEntered||f.tried||mode!=0||f.skill.get()!=i||!slot(f)
            ||!prep(f,true)||!budget(a,i)||!ray(a,f.foe.get())||!BlackLightningPress.thunderRoom(f.world.get(),a))return true;
        var ep=TensuraStorages.getExistenceFrom(a);double mp=ep.getMagicule(),ap=ep.getAura();f.tried=true;
        if(original.getAsBoolean())return true;
        f.paid=ep==TensuraStorages.getExistenceFrom(a)&&Math.abs(mp-ep.getMagicule()-COST)<1e-6&&ep.getAura()==ap;
        return !f.paid||!prep(f,true)||!slot(f);
    }
    public static boolean insert(Level level,Entity entity,LivingEntity actor,ManasSkillInstance i,int mode,BooleanSupplier original){
        var d=active(actor);if(d==null)return original.getAsBoolean();
        var f=d.f;if(d.phase!=Phase.RELEASE||mode!=0||f.skill.get()!=i||f.bolt!=null||!(entity instanceof TensuraLightningBolt b)
            ||!f.paid||f.world.get()!=level||!slot(f)||!prep(f,true)||!BlackLightningPress.admitThunder(f,b,original))throw new Rejected();
        f.bolt=new WeakReference<>(b);return true;
    }
    public static boolean purpleVisual(Level w,Vec3 p,float radius,boolean mastered,LivingEntity a,ManasSkillInstance i){
        var d=active(a);if(d==null)return true;
        var f=d.f;
        if(!f.purple||d.phase!=Phase.RELEASE||!f.paid||f.sidecar||f.bolt==null||f.bolt.get()==null||f.skill.get()!=i
            ||f.world.get()!=w||!Objects.equals(p,f.boltPoint())||radius!=RADIUS||mastered||!slot(f)||!prep(f,true))throw new Rejected();
        // This second entity is cosmetic and also places a persistent LIGHT block.
        // Keep the real primary Purple Lightning bolt and sounds, not its unsafe sidecar.
        f.sidecar=true;return false;
    }
    private static boolean unrelated(Lease f,LivingChangeTargetEvent e){
        var a=f.actor.get();var t=f.foe.get();
        return e.getEntity()==a&&e.getNewAboutToBeSetTarget()!=t||e.getEntity()==t&&e.getNewAboutToBeSetTarget()!=a;
    }
    static void target(LivingChangeTargetEvent e){
        if(e.isCanceled())return;
        var d=ACTIVE.get();if(d!=null&&unrelated(d.f,e))d.f.revoked=true;
        for(var f:new ArrayList<>(CHARGES.values()))if(unrelated(f,e))cancel(f);
        for(var f:BOLTS.values())if(unrelated(f,e))f.revoked=true;
    }
    static void pre(EntityTickEvent.Pre e){
        if(!(e.getEntity() instanceof Mob a))return;
        var f=CHARGES.get(a);if(f==null)return;
        var book=SkillAPI.getSkillsFrom(a);var i=f.skill.get();
        if(!prep(f,true)||book==null||i==null||book.getHeldSkills().stream().noneMatch(h->h.matches(i.getSkill(),0,f.key)))cancel(f);
    }
    static void leave(EntityLeaveLevelEvent event){
        var e=event.getEntity();
        if(e instanceof TensuraLightningBolt b)BOLTS.remove(b);
        for(var f:new ArrayList<>(CHARGES.values()))if(e==f.actor.get()||e==f.foe.get())cancel(f);
        for(var f:BOLTS.values())if(e==f.actor.get()||e==f.foe.get())f.revoked=true;
    }
    static void join(EntityJoinLevelEvent e){
        if(!(e.getEntity() instanceof GoblinEntity a)||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()||CHARGES.containsKey(a))return;
        var book=SkillAPI.getSkillsFrom(a);if(book==null)return;
        for(var id:List.of(ID,PURPLE_ID)){var i=book.getSkill(id).orElse(null);if(nativeShape(i))clearPoint(a,i,null);}

    }
}
