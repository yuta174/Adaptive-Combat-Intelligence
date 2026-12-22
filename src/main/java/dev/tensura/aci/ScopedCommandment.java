package dev.tensura.aci;
import com.github.hvnbael.trnightmare.config.ability.skill.FaithConfig;
import com.github.hvnbael.trnightmare.config.ability.skill.PurityConfig;
import com.github.hvnbael.trnightmare.registry.NightmareMobEffects;
import dev.tensura.aci.mixin.*;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.ability.TensuraSkill;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import java.util.*;
import java.util.function.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.*;

public enum ScopedCommandment implements AciApi.Adapter {
    INPUT,SILENCE;
    public static final String PKG="com.github.hvnbael.trnightmare.ability.skill.unique.commandment.";
    public static final String FAITH=PKG+"CommandmentFaithSkill", PURITY=PKG+"CommandmentPuritySkill";
    public static final String LOVE=PKG+"CommandmentLoveSkill";
    public interface EmbraceWindow {double aci$reduction();long aci$until();}
    public static final String RETICENCE=PKG+"CommandmentReticenceSkill";
    public interface NativeShape {}
    public interface NativeSilenceField{
        java.util.UUID aci$owner();
        net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> aci$level();
        net.minecraft.world.phys.Vec3 aci$center();
        double aci$radius();
        long aci$until();
    }
    private static final class Install {static final boolean PIN=OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11);}
    private enum Lane {
        FAITH("faith",ScopedCommandment.FAITH), PURITY("purity",ScopedCommandment.PURITY),
        RETICENCE("reticence",ScopedCommandment.RETICENCE), LOVE("love",ScopedCommandment.LOVE);
        final ResourceLocation id;final String cls;
        Lane(String path,String name){id=ResourceLocation.fromNamespaceAndPath("trnightmare",path);cls=name;}
    }
    private static final double COST=50000D;
    private static final int CD=60;
    private static final double SILENCE_COST=80000D, SILENCE_RADIUS=16D;
    private static final int SILENCE_CD=90, SILENCE_LIFE=160;
    private static final java.util.List<ResourceLocation> THREATS=java.util.List.of(
        ResourceLocation.parse("tensura:fire_bolt"),ResourceLocation.parse("tensura:water_cutter"),
        ResourceLocation.parse("tensura:acid_shell"));
    private static double cost(Lane lane){return lane==Lane.RETICENCE?SILENCE_COST:COST;}
    private static int cooldown(Lane lane){return lane==Lane.RETICENCE?SILENCE_CD:CD;}
    private static final ThreadLocal<Cast> ACTIVE=new ThreadLocal<>();
    private static final Map<Mob,Cast> OWN=new IdentityHashMap<>();
    private static final Map<Object,Cast> FIELDS=new IdentityHashMap<>();
    private static final class Declined extends RuntimeException{Declined(){super(null,null,false,false);}}
    private static final class Cast{
        final Mob a,t;final ManasSkillInstance i; final Lane lane;final ServerLevel w;final int slot;final long started;
        boolean releaseStarted,payTried,paid,effect,done,revoked;
        boolean scanned; Object embrace;
        Long nativeExpiry;
        Object nativeField;
        Cast(Mob a,Mob t,ManasSkillInstance i,Lane lane,int k){
            this.a=a;this.t=t;this.i=i;this.lane=lane;w=(ServerLevel)a.level();slot=k;started=w.getGameTime();
        }
        boolean input(){
            var slots=TensuraStorages.getAbilityFrom(a);
            return !revoked&&live(a,t,i,lane)&&w.getGameTime()==started&&slots!=null&&slots.isAbilityInActivePreset(slot,i.getSkill(),0);
        }
    }
    private static boolean enabled(){
        return Settings.enabled&&Settings.verifiedDefaults&&Settings.nightmaresMagic&&(Settings.scopedCommandment||Settings.scopedReticence||Settings.scopedEmbrace)&&Install.PIN
            &&!Settings.legacyNativeAdapters&&VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair();
    }
    private static Lane shape(ManasSkillInstance i){
        if(!enabled()||i==null||i.getModes()!=1||!(i.getSkill() instanceof NativeShape))return null;
        for(var r:Lane.values())if(r.id.equals(i.getSkillId())&&r.cls.equals(i.getSkill().getClass().getName())
            &&(r==Lane.LOVE?Settings.scopedEmbrace:r==Lane.RETICENCE?Settings.scopedReticence:Settings.scopedCommandment))return r;
        return null;
    }
    private static boolean config(Mob a,ManasSkillInstance i,Lane r){
        if(!(i.getSkill() instanceof TensuraSkill nativeSkill)||nativeSkill.getMagiculeCost(a,i,0)!=cost(r)||nativeSkill.getAuraCost(a,i,0)!=0)return false;
        try{
            if(r==Lane.LOVE){
                var c=com.github.hvnbael.trnightmare.config.ability.skill.LoveConfig.get();
                return c!=null&&c.tenCommandmentOnly&&c.embraceCost==COST&&c.embraceCooldown==CD&&
                    c.embraceSeconds==15&&c.embraceRadius==16D&&c.embraceMaxReduction==.3D&&c.embraceReductionPerTarget==.05D;
            }
            if(r==Lane.FAITH){
                var c=FaithConfig.get();
                return c!=null&&c.tenCommandmentOnly&&c.unwaveringCost==COST&&c.unwaveringSeconds==15
                    &&c.unwaveringRestore==.05D&&c.unwaveringRestoreIntervalTicks==20&&c.unwaveringCooldown==CD;
            }
            if(r==Lane.RETICENCE){
                var c=com.github.hvnbael.trnightmare.config.ability.skill.ReticenceConfig.get();
                return c!=null&&c.tenCommandmentOnly&&c.silenceCost==SILENCE_COST&&c.silenceCooldown==SILENCE_CD
                    &&c.silenceRadius==SILENCE_RADIUS&&c.silenceSeconds*20==SILENCE_LIFE;
            }
            var c=PurityConfig.get();
            return c!=null&&c.tenCommandmentOnly&&c.purificationCost==COST&&c.purificationCooldown==CD
                &&c.purificationSeconds==5&&c.purificationRestore==.05D;
        }catch(RuntimeException|LinkageError unavailable){return false;}
    }
    private static boolean live(Mob a,LivingEntity t,ManasSkillInstance i,Lane r){
        if(r==null||shape(i)!=r||!(t instanceof Mob foe)||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()
            ||a.getTarget()!=t||foe.getTarget()!=a||w.getEntity(a.getUUID())!=a||w.getEntity(foe.getUUID())!=foe
            ||!Combat.eligibleBaseDelayedAttack(a,t)||!Combat.ordinaryMovementMob(a)||StockCastOwnership.blocksAci(a)
            ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(foe)||!NativeOwnership.singleOwnerLane(a,t,null)
            ||SerpentLance.summoned(a)||SerpentLance.summoned(foe)||a.isBaby()||a.isNoAi()||a.isSleeping()||a.isPassenger()||a.isVehicle()
            ||a.isUsingItem()||a.isShiftKeyDown()||a.isInWaterOrBubble()||!a.hasLineOfSight(t)||a.distanceToSqr(t)>14*14
            ||w.getNearestPlayer(a,48)!=null||w.getNearestPlayer(t,48)!=null||!ScopedCommandmentCommon.aci$ten(a)
            ||i.isTemporarySkill()||i.shouldRemove()||i.isToggled()||i.getMastery()<0||!Double.isFinite(i.getMastery())||!i.canInteractSkill(a)
            ||!config(a,i,r))return false;
        if(r==Lane.LOVE&&(!ScopedNightmareSlotReactions.ordinary(a,foe)||SpellcraftPriority.blocks(a)||
            i.getParentSkill()!=null||a.hasInfiniteMaterials()||a.isInvulnerable()||i.getOwningStorage()!=SkillAPI.getSkillsFrom(a)))return false;
        if((r==Lane.RETICENCE||r==Lane.LOVE)&&(foe.getClass()!=net.minecraft.world.entity.monster.Zombie.class
            ||!a.isAlive()||!foe.isAlive()||foe.isBaby()||foe.isNoAi()||foe.isPassenger()||foe.isVehicle()||foe.isInvulnerable()
            ||a.isAlliedTo(t)||StockCastOwnership.blocksAci(foe)||NativeOrigins.changing(a)||NativeOrigins.changing(foe)
            ||i.isSubInstance()||i.isMastered(a)||i.getMastery()+8D>=i.getMaxMastery()
            ||!loaded(w,a.position(),18D)))return false;
        var b=SkillAPI.getSkillsFrom(a);return b!=null&&b.getSkill(r.id).orElse(null)==i;
    }
    private static boolean loaded(ServerLevel w,net.minecraft.world.phys.Vec3 pos,double radius){
        var bounds=new net.minecraft.world.phys.AABB(pos,pos).inflate(radius);
        return Double.isFinite(pos.lengthSqr())&&w.getWorldBorder().isWithinBounds(bounds)
            &&w.hasChunksAt(net.minecraft.core.BlockPos.containing(bounds.minX,bounds.minY,bounds.minZ),
                net.minecraft.core.BlockPos.containing(bounds.maxX,bounds.maxY,bounds.maxZ));
    }
    private static boolean castOpportunity(Mob foe){
        var book=SkillAPI.getSkillsFrom(foe);
        var ep=TensuraStorages.getExistenceFrom(foe);
        if(book==null||ep==null||!Double.isFinite(ep.getMagicule())||!Double.isFinite(ep.getAura()))return false;
        for(var id:THREATS){
            var i=book.getSkill(id).orElse(null);
            if(i==null||i.shouldRemove()||i.isTemporarySkill()||i.isSubInstance()||i.getMastery()<0
                ||!(i.getSkill() instanceof io.github.manasmods.tensura.ability.magic.Magic owned)||owned.isInstantCast(i,foe)
                ||!i.canInteractSkill(foe)||!i.canActivateSkill(foe,0))continue;
            double mp=owned.getMagiculeCost(foe,i,0),ap=owned.getAuraCost(foe,i,0);
            if(Double.isFinite(mp)&&mp>=0D&&Double.isFinite(ap)&&ap>=0D&&ep.getMagicule()>=mp&&ep.getAura()>=ap
                &&!dev.tensura.aci.mixin.ScopedReticenceDomainState.aci$alreadySilenced(foe,i))return true;
        }
        return false;
    }
    // One unbuffed original enemy. The native skill still creates its self-protection,
    // without clearing effects from third parties or consuming a different mob's buff.
    private static boolean embraceReady(Mob a){
        if(!(a.getTarget() instanceof Mob t)||!(a.level() instanceof ServerLevel w)||
            !(a.getHealth()>0&&a.getHealth()<=a.getMaxHealth()*.5F)||!t.getActiveEffects().isEmpty()||
            ScopedCommandmentLoveState.aci$windows().containsKey(a.getUUID()))return false;
        return w.getEntitiesOfClass(LivingEntity.class,a.getBoundingBox().inflate(17D),
            e->e!=a&&e!=t&&e.isAlive()).isEmpty();
    }
    public static List<LivingEntity> embraceRoster(LivingEntity a,ServerLevel w,Supplier<List<LivingEntity>> stock){
        var x=ACTIVE.get();if(x==null||x.a!=a||x.lane!=Lane.LOVE)return stock.get();
        if(x.scanned||!x.paid||x.w!=w||!x.input()||!embraceReady(x.a))throw new Declined();
        x.scanned=true;
        var list=stock.get();
        if(list.size()!=1||list.getFirst()!=x.t||!x.input()||!embraceReady(x.a))throw new Declined();
        return list;
    }
    public static Object embraceWrite(LivingEntity a,Map<?,?> map,Object key,Object record,Supplier<Object> stock){
        var x=ACTIVE.get();if(x==null||x.a!=a||x.lane!=Lane.LOVE)return stock.get();
        if(!x.scanned||!x.paid||x.effect||!x.input()||!embraceReady(x.a)||
            map!=ScopedCommandmentLoveState.aci$windows()||!a.getUUID().equals(key)||
            !(record instanceof EmbraceWindow b)||b.aci$until()!=x.started+300||b.aci$reduction()!=.05D)throw new Declined();
        var previous=stock.get();
        if(previous!=null||map.get(key)!=record)throw new Declined();
        x.embrace=record;x.effect=true;
        return previous;
    }
    private static boolean condition(Mob a,Lane r){
        if(r==Lane.LOVE)return embraceReady(a);
        if(r==Lane.RETICENCE){
            if(!(a.getTarget() instanceof Mob t)||FIELDS.size()>=8||!castOpportunity(t))return false;
            var nativeFields=dev.tensura.aci.mixin.ScopedReticenceDomainState.aci$fields();
            for(var f:nativeFields)if(!(f instanceof NativeSilenceField field)||a.getUUID().equals(field.aci$owner()))return false;
            return true;
        }
        if(r==Lane.FAITH)return !OWN.containsKey(a)&&!ScopedCommandmentFaithState.aci$windows().containsKey(a.getUUID())
            &&(a.hasEffect(TensuraMobEffects.getReference(TensuraMobEffects.FEAR))
                ||a.hasEffect(TensuraMobEffects.getReference(TensuraMobEffects.MIND_CONTROL))
                ||a.hasEffect(TensuraMobEffects.getReference(TensuraMobEffects.CONFUSION)));
        var active=a.getActiveEffects();
        return !ScopedCommandmentPurityState.aci$domains().contains(a.getUUID())
            &&!ScopedCommandmentPurityState.aci$baseline().containsKey(a.getUUID())
            &&!active.isEmpty()&&active.stream().allMatch(e->e.is(MobEffects.POISON)||e.is(MobEffects.WITHER));
    }
    private static boolean budget(Mob a,ManasSkillInstance i,Lane lane){
        var x=TensuraStorages.getExistenceFrom(a);if(x==null||!a.getAttributes().hasAttribute(TensuraAttributes.MAX_MAGICULE))return false;
        double max=a.getAttributeValue(TensuraAttributes.MAX_MAGICULE);
        return Double.isFinite(max)&&max>0&&Double.isFinite(x.getAura())&&Double.isFinite(x.getMagicule())
            &&x.getMagicule()>=cost(lane)+Math.max(1D,.1D*max)&&!i.onCoolDown(0)&&i.canActivateSkill(a,0);
    }
    static ScopedCommandment adapter(ManasSkillInstance i){var r=shape(i);return r==null?null:r==Lane.RETICENCE?SILENCE:INPUT;}
    static boolean candidate(Mob a,ManasSkillInstance i){
        var r=shape(i);return live(a,a.getTarget(),i,r)&&condition(a,r)&&budget(a,i,r);
    }
    public AciApi.Role role(){return this==SILENCE?AciApi.Role.CONTROL:AciApi.Role.BUFF;}
    public int mode(){return 0;}
    public int castTicks(Mob a,ManasSkillInstance i){return 0;}
    public double priority(){return this==SILENCE?79:95;}
    public double range(Mob a,ManasSkillInstance i){return this==SILENCE?14:1;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return this==SILENCE?a.getTarget():null;}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return (this==SILENCE?t==a.getTarget():t==a)&&adapter(i)==this&&candidate(a,i);}
    public boolean pressed(){return true;}
    public boolean defensive(){return this!=SILENCE;}
    static boolean press(Mob a,ManasSkillInstance i,int slot,BooleanSupplier nativePress){
        var r=shape(i);if(ACTIVE.get()!=null||!(a.getTarget() instanceof Mob t)||!candidate(a,i))return false;
        var x=new Cast(a,t,i,r,slot);if(!x.input())return false;
        ACTIVE.set(x);
        try{
            x.done=nativePress.getAsBoolean()&&x.paid&&x.effect&&!x.revoked&&i.getCoolDown(0)==cooldown(r)
                &&(r!=Lane.LOVE||x.embrace!=null&&ScopedCommandmentLoveState.aci$windows().get(a.getUUID())==x.embrace&&x.input())
                &&(r!=Lane.RETICENCE||x.nativeField!=null&&fieldPresent(x)&&x.input());
            return x.done;
        }
        catch(Declined denied){return false;}finally{if(!x.done)cancel(x);ACTIVE.remove();}
    }
    public static boolean enter(LivingEntity a,ManasSkillInstance i,int slot,int mode){
        var x=ACTIVE.get();if(x==null||x.a!=a)return true;
        if(x.releaseStarted||x.i!=i||x.slot!=slot||mode!=0||!x.input()||!condition(x.a,x.lane))return false;
        x.releaseStarted=true;return true;
    }
    public static boolean debit(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier original){
        var x=ACTIVE.get();if(x==null||x.a!=a)return original.getAsBoolean();
        if(x.payTried||!x.releaseStarted||x.i!=i||mode!=0||!x.input()||!condition(x.a,x.lane)||!budget(x.a,i,x.lane))return true;
        x.payTried=true;var ep=TensuraStorages.getExistenceFrom(a);double before=ep.getMagicule(),ap=ep.getAura();
        if(original.getAsBoolean())return true;
        x.paid=TensuraStorages.getExistenceFrom(a)==ep&&Math.abs(before-ep.getMagicule()-cost(x.lane))<1e-6&&ap==ep.getAura();return !x.paid;
    }
    public static void effect(LivingEntity a,boolean faith,Runnable original){
        var x=ACTIVE.get();if(x==null||x.a!=a){original.run();return;}
        if(x.lane!=(faith?Lane.FAITH:Lane.PURITY)||x.effect||!x.paid||!x.input()||!condition(x.a,x.lane))throw new Declined();
        original.run();
        x.effect=faith?x.nativeExpiry!=null&&!x.revoked&&ScopedCommandmentFaithState.aci$windows().get(a.getUUID())==x.nativeExpiry:
            !a.hasEffect(MobEffects.POISON)&&!a.hasEffect(MobEffects.WITHER)&&a.hasEffect(NightmareMobEffects.PURIFIED);
        if(!x.effect)throw new Declined();
    }
    public static Object window(LivingEntity a, Map<?,?> map,Object key,Object val,Supplier<Object> original){
        var x=ACTIVE.get();if(x==null||x.a!=a)return original.get();
        if(x.lane!=Lane.FAITH||!x.paid||x.nativeExpiry!=null||!x.input()||map!=(Object)ScopedCommandmentFaithState.aci$windows()
            ||!a.getUUID().equals(key)||!(val instanceof Long l)||l!=x.started+300||map.containsKey(key)||OWN.containsKey(x.a))throw new Declined();
        Object old=original.get();if(old!=null||map.get(key)!=l)throw new Declined();
        x.nativeExpiry=l;OWN.put(x.a,x);return old;
    }
    private static boolean fieldPresent(Cast x){
        return x.nativeField!=null&&dev.tensura.aci.mixin.ScopedReticenceDomainState.aci$fields().stream().anyMatch(e->e==x.nativeField);
    }
    public static boolean storeSilence(LivingEntity a,java.util.List<?> list,Object field,BooleanSupplier original){
        var x=ACTIVE.get();if(x==null||x.a!=a)return original.getAsBoolean();
        if(x.lane!=Lane.RETICENCE||!x.paid||!x.input()||x.effect||x.nativeField!=null||!condition(x.a,x.lane)
            ||list!=dev.tensura.aci.mixin.ScopedReticenceDomainState.aci$fields()||!(field instanceof NativeSilenceField exact)
            ||!a.getUUID().equals(exact.aci$owner())||!x.w.dimension().equals(exact.aci$level())||!a.position().equals(exact.aci$center())
            ||exact.aci$radius()!=SILENCE_RADIUS||exact.aci$until()!=x.started+SILENCE_LIFE)throw new Declined();
        x.nativeField=field;FIELDS.put(field,x);
        if(!original.getAsBoolean()||!fieldPresent(x)||x.revoked)throw new Declined();
        return x.effect=true;
    }
    private static boolean maintainSilence(Cast x){
        if(!(x.nativeField instanceof NativeSilenceField f)||!x.done||x.revoked||x.lane!=Lane.RETICENCE
            ||!x.w.getServer().isSameThread()||x.w.getGameTime()<x.started||x.w.getGameTime()>=f.aci$until()
            ||!fieldPresent(x)||!loaded(x.w,f.aci$center(),18D))return false;
        return live(x.a,x.t,x.i,x.lane);
    }
    public static boolean scanSilence(Object field,ManasSkillInstance requested,LivingEntity checking,BooleanSupplier nativeRequiresCast){
        var x=FIELDS.get(field);if(x==null)return nativeRequiresCast.getAsBoolean();
        if(checking!=x.t||requested==null||!maintainSilence(x)||requested.getSkillId()==null
            ||requested.isTemporarySkill()||requested.isSubInstance()||requested.shouldRemove()||requested.getMastery()<0)return false;
        var b=SkillAPI.getSkillsFrom(checking);
        return b!=null&&b.getSkill(requested.getSkillId()).orElse(null)==requested&&nativeRequiresCast.getAsBoolean();
    }
    public static boolean nativeWindow(LivingEntity a,BooleanSupplier original){
        var x=OWN.get(a);if(x==null)return original.getAsBoolean();
        if(ScopedCommandmentFaithState.aci$windows().get(a.getUUID())!=x.nativeExpiry){OWN.remove(a);return original.getAsBoolean();}
        if(ACTIVE.get()==x&&x.paid&&x.input())return original.getAsBoolean();
        if(!x.done||!maintain(x)){cancel(x);return false;}
        return original.getAsBoolean();
    }
    private static boolean maintain(Cast x){
        long now=x.w.getGameTime();
        return !x.revoked&&x.done&&x.nativeExpiry!=null&&now>=x.started&&now<x.nativeExpiry&&live(x.a,x.t,x.i,x.lane);
    }
    private static void cancel(Cast x){
        x.revoked=true;
        if(x.nativeField!=null){
            dev.tensura.aci.mixin.ScopedReticenceDomainState.aci$fields().removeIf(f->f==x.nativeField);
            FIELDS.remove(x.nativeField,x);
        }
        if(x.nativeExpiry==null)return;
        var map=ScopedCommandmentFaithState.aci$windows();
        if(map.get(x.a.getUUID())==x.nativeExpiry)map.remove(x.a.getUUID());
        OWN.remove(x.a,x);
    }
    static void tick(net.neoforged.neoforge.event.tick.ServerTickEvent.Post e){
        for(var x:new ArrayList<>(FIELDS.values()))if(x.w.getServer()==e.getServer()&&!maintainSilence(x))cancel(x);
        for(var x:new ArrayList<>(OWN.values()))if(x.w.getServer()==e.getServer()&&(!maintain(x)
            ||ScopedCommandmentFaithState.aci$windows().get(x.a.getUUID())!=x.nativeExpiry))cancel(x);
    }
    private static void revoke(Entity a,Predicate<Cast> predicate){
        if(!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        for(var x:new ArrayList<>(OWN.values()))if(x.w==w&&predicate.test(x))cancel(x);
        // Native ACTIVATE_SKILL may currently be traversing requiresCasting for one field.
        // Revoke immediately; defer removal to server-post rather than changing that iterator.
        for(var x:new ArrayList<>(FIELDS.values()))if(x.w==w&&predicate.test(x))x.revoked=true;
        var x=ACTIVE.get();if(x!=null&&x.w==w&&predicate.test(x)){if(x.lane==Lane.RETICENCE)x.revoked=true;else cancel(x);}
    }
    static void target(net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent e){
        if(e.isCanceled())return;
        var a=e.getEntity();var t=e.getNewAboutToBeSetTarget();revoke(a,x->a==x.a&&t!=x.t||a==x.t&&t!=x.a);
    }
    static void leave(net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent e){
        var a=e.getEntity();revoke(a,x->a==x.a||a==x.t);
    }
    static void stopped(net.neoforged.neoforge.event.server.ServerStoppedEvent e){
        for(var x:new ArrayList<>(OWN.values()))if(x.w.getServer()==e.getServer())cancel(x);
        for(var x:new ArrayList<>(FIELDS.values()))if(x.w.getServer()==e.getServer())cancel(x);
    }
}
