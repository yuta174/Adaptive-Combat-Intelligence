package dev.tensura.aci;

import dev.architectury.event.EventResult;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.manascore.skill.api.SkillEvents;
import io.github.manasmods.manascore.skill.impl.TickingSkill;
import io.github.manasmods.manascore.skill.impl.SkillStorage;
import io.github.manasmods.tensura.ability.magic.spiritual.darkness.ShadowBindMagic;
import io.github.manasmods.tensura.ability.skill.Skill;
import io.github.manasmods.tensura.damage.TensuraDamageTypes;
import io.github.manasmods.tensura.entity.magic.field.ShadowBindHands;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.storage.ep.IExistence;
import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Map;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.monster.Zombie;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;

/** One stock Sealer passive against an already-started, same-original real Shadow Bind.
 * No ability acquisition, synthetic SHP writes, recipient substitutions, or interception of stock damage. */
public final class ScopedAscensionSealer {
    private static final ResourceLocation ID=ResourceLocation.parse("ascension:sealer");
    private static final ResourceLocation MODIFIER=ResourceLocation.parse("ascension:sealer_passive");
    public static final String TYPE="com.simplygray.tensuraaddon.skill.SealerSkill";
    public interface ProviderWoven{}
    public interface ManasWoven{}
    private static final class Declined extends RuntimeException{Declined(){super(null,null,false,false);}}
    private static final double BONUS=100D, REGEN=2D, FEE=1000D;
    private static final int WINDUP=40, LIFE=200, MIN_INTERVAL=440, MAX_ACTIVE=16;
    private record Config(Field enabled,Field amount){}
    private static final class Profile {
        static final boolean TRUSTED=exact();
        static final Config CONFIG=bind();
        private static boolean exact(){
            try{return OfflinePackProjectileProfile.matches()&&VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()
                &&NightmareDiscovery.hasDigest("ascension","e60daf54c5728a900c65a49bb34723f7b20b4b3efb856a25bae44714cebb35b6");}
            catch(java.io.IOException|java.security.GeneralSecurityException|RuntimeException|LinkageError ex){return false;}
        }
        private static Config bind(){
            if(!TRUSTED)return null;
            try{
                var k=Class.forName("com.simplygray.tensuraaddon.AddonSkillConfig",false,ScopedAscensionSealer.class.getClassLoader());
                return new Config(k.getField("SEALER_ENABLED"),k.getField("SEALER_PASSIVE_SPIRIT_HP"));
            }catch(ReflectiveOperationException|RuntimeException|LinkageError ex){return null;}
        }
    }
    private static boolean configured(){
        if(!Settings.enabled||!Settings.verifiedDefaults||Settings.legacyNativeAdapters
            ||!Settings.scopedAscensionSealer||!Settings.fieldZones)return false;
        var c=Profile.CONFIG;if(c==null)return false;
        try{return ((ModConfigSpec.BooleanValue)c.enabled.get(null)).get()
            &&((ModConfigSpec.DoubleValue)c.amount.get(null)).get()==BONUS;}
        catch(ReflectiveOperationException|RuntimeException|LinkageError ex){return false;}
    }
    private static final class Lease{
        final WeakReference<Mob> defender,attacker;
        final WeakReference<ManasSkillInstance> sealer,shadow;
        final WeakReference<TickingSkill> hold;
        final ServerLevel world;
        final AttributeInstance attribute;
        final double oldCap;
        long expires;
        WeakReference<ShadowBindHands> body;
        AttributeModifier mod;
        volatile boolean bitOwned; // Serialize may be invoked by a storage snapshot.
        boolean expectSet,expectBody,entered,inBody,closing,foreign,retire,accepted,observed;
        Lease(Mob a,Mob d,ManasSkillInstance s,ManasSkillInstance b,TickingSkill h,AttributeInstance attr,double cap,long clock){
            defender=new WeakReference<>(d);attacker=new WeakReference<>(a);sealer=new WeakReference<>(s);
            shadow=new WeakReference<>(b);hold=new WeakReference<>(h);attribute=attr;world=(ServerLevel)d.level();
            oldCap=cap;expires=clock+WINDUP+4;
        }
    }
    private static final Map<Mob,Lease> LIVE=new WeakHashMap<>();
    private static final Map<ManasSkillInstance,Lease> SEEN=Collections.synchronizedMap(new IdentityHashMap<>());
    private static final Map<Mob,Long> NEXT=new WeakHashMap<>();
    private static final ThreadLocal<Lease> OWN=new ThreadLocal<>();
    private static ServerLevel server(Entity e){
        return e!=null&&e.level() instanceof ServerLevel w&&w.getServer().isSameThread()?w:null;
    }
    private static boolean learned(ManasSkillInstance i){
        return i!=null&&!i.shouldRemove()&&!i.isTemporarySkill()&&!i.isSubInstance()
            &&Double.isFinite(i.getMastery())&&i.getMastery()>=0;
    }
    private static boolean exactSealer(ManasSkillInstance i){
        return i instanceof ManasWoven&&ID.equals(i.getSkillId())&&i.getSkill() instanceof Skill k&&k instanceof ProviderWoven
            &&TYPE.equals(k.getClass().getName())&&i.getModes()==3;
    }
    private static boolean exactShadow(Mob a,ManasSkillInstance i){
        if(!learned(i)||!ScopedFields.SHADOW_BIND.equals(i.getSkillId())||i.getSkill().getClass()!=ShadowBindMagic.class
            ||i.getModes()!=1||i.isToggled()||i.isMastered(a))return false;
        var c=ShadowBindMagic.CONFIG;var b=SkillAPI.getSkillsFrom(a);
        return c!=null&&c.magiculeCost==FEE&&c.bindDamage==10F&&c.bindDuration==LIFE&&c.cooldown==20
            &&b!=null&&b.getSkill(ScopedFields.SHADOW_BIND).orElse(null)==i&&ScopedFields.candidate(a,i);
    }
    private static boolean paired(Mob a,Mob d){
        if(a==null||d==null||a.getClass()!=GoblinEntity.class||d.getClass()!=Zombie.class||a==d)return false;
        var w=server(d);
        if(w==null||a.level()!=w||w.getEntity(d.getUUID())!=d||w.getEntity(a.getUUID())!=a
            ||!d.isAlive()||!a.isAlive()||d.isBaby()||a.isBaby()||d.isNoAi()||a.isNoAi()
            ||a.isVehicle()||d.isVehicle()||a.isPassenger()||d.isPassenger()||a.isSleeping()||d.isSleeping()
            ||d.isShiftKeyDown()||d.isUsingItem()||a.getTarget()!=d||d.getTarget()!=a||!d.onGround()
            ||!a.canAttack(d)||!d.canAttack(a)||!d.hasLineOfSight(a)||a.distanceToSqr(d)>144
            ||Combat.operatorDisabled(d)||StockCastOwnership.blocksAci(d)||!Combat.ordinaryMovementMob(d)
            ||!Combat.eligibleBaseDelayedAttack(a,d)||Combat.friendly(d,a)
            ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(d)
            ||!NativeOwnership.singleOwnerLane(a,d,null)||SerpentLance.summoned(a)||SerpentLance.summoned(d)
            ||NativeOrigins.changing(a)||NativeOrigins.changing(d)
            ||w.getNearestPlayer(d,64)!=null||w.getNearestPlayer(a,64)!=null)return false;
        var x=TensuraStorages.getExistenceFrom(d);
        return x!=null&&x.getSleepModeTime()<=0&&!x.isSpiritualForm()
            &&d.getAttribute(TensuraAttributes.SPIRITUAL_HEALTH_REGENERATION)!=null
            &&d.getAttributeValue(TensuraAttributes.SPIRITUAL_HEALTH_REGENERATION)==REGEN;
    }
    private static AttributeInstance pool(Mob d){return d.getAttribute(TensuraAttributes.MAX_SPIRITUAL_HEALTH);}
    private static boolean ownShape(AttributeModifier m){
        return m!=null&&m.operation()==AttributeModifier.Operation.ADD_VALUE&&m.amount()==BONUS;
    }
    private static boolean fullPool(Mob d,double cap){
        var attr=pool(d);var x=TensuraStorages.getExistenceFrom(d);
        return attr!=null&&attr.getModifier(MODIFIER)==null&&cap>=30&&cap<=120
            &&attr.getValue()==cap&&x!=null&&x.getSpiritualHealth()==cap;
    }
    private static boolean preparing(Mob a,Mob d,ManasSkillInstance b,TickingSkill h){
        var book=SkillAPI.getSkillsFrom(a);
        return exactShadow(a,b)&&b.getMastery()+3D<b.getMaxMastery()&&!b.onCoolDown(0)&&book!=null
            &&h!=null&&h.getSkill()==b.getSkill()&&h.getMode()==0&&book.getHeldSkills().contains(h)
            &&Combat.sealerShadowHeld(a,d,b,h);
    }
    private static boolean fresh(Mob a,Mob d,SkillStorage book,ManasSkillInstance i,ManasSkillInstance b,TickingSkill h,double cap){
        if(!configured()||!paired(a,d)||!preparing(a,d,b,h)||!fullPool(d,cap)||book==null||book!=SkillAPI.getSkillsFrom(d)
            ||!book.getHeldSkills().isEmpty()||!learned(i)||!exactSealer(i)||book.getSkill(ID).orElse(null)!=i
            ||i.isToggled()||!i.canBeToggled(d)||!i.canInteractSkill(d)||!i.canActivateSkill(d,0)||i.onCoolDown(0))return false;
        var x=TensuraStorages.getExistenceFrom(a);
        return x!=null&&Double.isFinite(x.getMagicule())&&x.getMagicule()>=FEE&&Double.isFinite(x.getAura());
    }
    static void start(Mob a,LivingEntity raw,ManasSkillInstance b,TickingSkill h){
        if(!Settings.scopedAscensionSealer||!(raw instanceof Mob d)||d.getClass()!=Zombie.class
            ||server(d)==null||a.getClass()!=GoblinEntity.class||LIVE.size()>=MAX_ACTIVE||LIVE.containsKey(d)
            ||OWN.get()!=null||h==null||h.getDuration()>1||b==null||!ScopedFields.SHADOW_BIND.equals(b.getSkillId()))return;
        long now=d.level().getGameTime();
        if(now<NEXT.getOrDefault(d,0L))return;
        var book=SkillAPI.getSkillsFrom(d);var attr=pool(d);
        if(book==null||attr==null)return;
        var i=book.getSkill(ID).orElse(null);double cap=attr.getValue();
        if(!fresh(a,d,book,i,b,h,cap)||seen(i)!=null)return;
        var f=new Lease(a,d,i,b,h,attr,cap,now);NEXT.put(d,now+MIN_INTERVAL);
        boolean kept=false;
        OWN.set(f);
        try{
            var requested=Changeable.of(i);
            if(SkillEvents.TOGGLE_SKILL.invoker().toggleSkill(requested,d).isFalse()||requested.get()!=i
                ||!fresh(a,d,book,i,b,h,cap)||pool(d)!=attr||LIVE.containsKey(d)||seen(i)!=null)return;
            LIVE.put(d,f);SEEN.put(i,f);
            f.expectSet=true;
            try{i.setToggled(true);}finally{f.expectSet=false;}
            if(!f.bitOwned||f.foreign||f.retire||seen(i)!=f||!i.isToggled())return;
            f.expectBody=true;
            try{i.onToggleOn(d);}finally{f.expectBody=false;}
            if(!f.entered||!ownsModifier(f)||!remains(d,f)||f.retire)return;
            book.checkAndMarkDirty(i);
            kept=remains(d,f)&&!f.retire;
        }catch(RuntimeException|LinkageError ignored){}
        finally{
            OWN.remove();
            if(!kept&&LIVE.get(d)==f)close(f,true);
        }
    }

    private static boolean remains(Mob d,Lease f){
        var a=f.attacker.get();var i=f.sealer.get();var b=f.shadow.get();var w=server(d);
        if(w==null||w!=f.world||f.foreign||f.retire||f.closing||!f.bitOwned||seen(i)!=f||w.getGameTime()>=f.expires||!configured()||!paired(a,d)||!learned(i)||!exactSealer(i)
            ||!i.isToggled()||!i.canBeToggled(d)||!i.canInteractSkill(d)||!exactShadow(a,b))return false;
        var book=SkillAPI.getSkillsFrom(d);var attr=pool(d);
        return book!=null&&book.getSkill(ID).orElse(null)==i&&attr==f.attribute&&ownsModifier(f)
            &&attr.getValue()==f.oldCap+BONUS;
    }
    private static boolean bodyExact(ShadowBindHands p,Mob a,Mob d){
        if(p==null||p.getClass()!=ShadowBindHands.class||p.isRemoved()||p.level()!=d.level()||p.getOwner()!=a||p.getTarget()!=d
            ||p.getDamage()!=10F||p.getLife()!=LIFE||p.getTickEachHit()!=20||p.getMode()!=0||!ScopedFields.marked(p)||!ScopedFields.allow(p,d))return false;
        var copy=p.getSkill();
        return copy!=null&&ScopedFields.SHADOW_BIND.equals(copy.getSkillId())&&copy.getSkill().getClass()==ShadowBindMagic.class;
    }
    static boolean release(Mob a,LivingEntity raw,ManasSkillInstance b,TickingSkill h,BooleanSupplier stock){
        if(!Settings.scopedAscensionSealer||!(raw instanceof Mob d)||server(d)==null)return stock.getAsBoolean();
        var f=LIVE.get(d);
        if(f==null||f.attacker.get()!=a||f.shadow.get()!=b||f.hold.get()!=h)return stock.getAsBoolean();
        var x=TensuraStorages.getExistenceFrom(a);var y=TensuraStorages.getExistenceFrom(d);
        if(h.getDuration()!=WINDUP||!remains(d,f)||!preparing(a,d,b,h)||x==null||!Double.isFinite(x.getMagicule())
            ||x.getMagicule()<FEE||!Double.isFinite(x.getAura())||y==null||y.getSpiritualHealth()<=f.oldCap
            ||y.getSpiritualHealth()>f.oldCap+3D*REGEN){
            end(d);return stock.getAsBoolean();
        }
        double mp=x.getMagicule(),ap=x.getAura();
        boolean released=false;
        try{released=stock.getAsBoolean();}
        finally{
            if(LIVE.get(d)==f){
                if(released&&remains(d,f)&&x==TensuraStorages.getExistenceFrom(a)&&x.getMagicule()==mp-FEE&&x.getAura()==ap
                    &&y==TensuraStorages.getExistenceFrom(d)&&y.getSpiritualHealth()>f.oldCap&&b.getCoolDown(0)==20){
                    var w=server(d);
                    var seen=w.getEntitiesOfClass(ShadowBindHands.class,d.getBoundingBox().inflate(1),
                        p->p.getAge()==0&&w.getEntity(p.getUUID())==p&&bodyExact(p,a,d));
                    if(seen.size()==1){f.body=new WeakReference<>(seen.getFirst());f.accepted=true;f.expires=w.getGameTime()+LIFE+1;}
                }
                if(!f.accepted)end(d);
            }
        }
        return released;
    }
    public static boolean observe(ShadowBindHands p,LivingEntity recipient,Entity attacker,DamageSource source,float raw,BooleanSupplier stock){
        if(!Settings.scopedAscensionSealer||!(recipient instanceof Mob d)||server(d)==null)return stock.getAsBoolean();
        var f=LIVE.get(d);
        if(f==null||!f.accepted||f.observed||f.body==null||f.body.get()!=p||f.attacker.get()!=attacker
            ||raw!=10F||source==null||!source.is(TensuraDamageTypes.DARKNESS_ELEMENTAL)
            ||source.getEntity()!=attacker||source.getDirectEntity()!=p||!remains(d,f))return stock.getAsBoolean();
        IExistence x=TensuraStorages.getExistenceFrom(d);double before=x==null?Double.NaN:x.getSpiritualHealth();
        boolean hit=stock.getAsBoolean();
        if(hit&&x!=null&&x==TensuraStorages.getExistenceFrom(d)&&before>f.oldCap&&x.getSpiritualHealth()<before){
            f.observed=true;
            if(Settings.debug)System.getLogger("TensuraACI").log(System.Logger.Level.DEBUG,
                "Native Sealer retained real overcap during same-original Shadow Bind; spiritual damage observed");
        }
        return hit;
    }
    private static Lease seen(ManasSkillInstance i){
        var f=SEEN.get(i);return f!=null&&f.sealer.get()==i?f:null;
    }
    private static boolean ownsModifier(Lease f){return f.mod!=null&&f.attribute.getModifier(MODIFIER)==f.mod;}
    private static void removeExact(Lease f){if(ownsModifier(f))f.attribute.removeModifier(MODIFIER);}
    private static void forget(Lease f){
        var d=f.defender.get();if(d!=null)LIVE.remove(d,f);
        var i=f.sealer.get();if(i!=null)SEEN.remove(i,f);
    }

    /** Runs immediately around the one pinned native field assignment, not around a guessed toggle. */
    public static void nativeBit(ManasSkillInstance i,boolean on,Runnable stock){
        var f=seen(i);if(f==null){stock.run();return;}
        if(OWN.get()==f&&f.expectSet&&on!=f.closing&&!f.foreign){
            f.expectSet=false;
            if(on)f.bitOwned=true;
            stock.run();
            if(!on)f.bitOwned=false;
            return;
        }
        // Independent setter took ownership of exactly this learned instance. Its ordinary write
        // must still happen even if this retired our ongoing field lease.
        boolean written=false;
        try{stock.run();written=true;}
        finally{
            if(written||!i.isToggled()){
                f.foreign=true;f.bitOwned=false;
                try{removeExact(f);}finally{forget(f);}
            }else{
                f.retire=true;removeExact(f); // keep the save mask until our incomplete write can be cleaned up
            }
        }
    }
    public static boolean serialized(ManasSkillInstance i,String key,boolean value){
        if(!value||!"Toggled".equals(key))return value;
        var f=seen(i);
        return f==null||!f.bitOwned; // Never mutate the actual value or suppress an independently set bit.
    }
    /** Native skill callbacks without our consumed one-use permit remain fully stock. */
    public static void nativeBody(LivingEntity raw,ManasSkillInstance i,boolean on,Runnable stock){
        if(!(raw instanceof Mob d)||server(d)==null){stock.run();return;}
        var f=LIVE.get(d);
        if(f==null){stock.run();return;}
        if(OWN.get()==f&&f.expectBody&&f.sealer.get()==i&&on!=f.closing&&!f.foreign){
            f.expectBody=false;f.entered=true;f.inBody=true;
            try{stock.run();}finally{f.inBody=false;}
            return;
        }
        // A direct provider callback can arrive without its own setter. Retire the previous ACI bit
        // and exact transient before this independently authorized stock callback proceeds.
        var previous=OWN.get();
        if(previous==f)OWN.remove();
        try{if(f.closing)removeExact(f);else close(f,false);stock.run();}
        finally{if(previous==f)OWN.set(f);}
    }
    /** Preserve the exact stock-created attribute template, but never put our instance on the disk. */
    public static void nativeWrite(LivingEntity raw,ManasSkillInstance i,AttributeInstance stat,AttributeModifier mod,Runnable stock){
        var f=OWN.get();
        if(f==null||!f.inBody||f.defender.get()!=raw||f.sealer.get()!=i){stock.run();return;}
        var d=f.defender.get();var a=f.attacker.get();var b=f.shadow.get();var h=f.hold.get();
        if(f.closing||f.retire||f.foreign||!f.bitOwned||!i.isToggled()||LIVE.get(d)!=f||seen(i)!=f
            ||stat!=f.attribute||pool(d)!=stat||f.mod!=null||!ownShape(mod)||!MODIFIER.equals(mod.id())
            ||!configured()||!paired(a,d)||!preparing(a,d,b,h)||!holds(d,i)||!fullPool(d,f.oldCap))throw new Declined();
        f.mod=mod; // identity is recorded before AttributeMap can observe the inserted transient
        stat.addTransientModifier(mod);
    }
    public static boolean nativeRemove(LivingEntity raw,ManasSkillInstance i,AttributeInstance stat,ResourceLocation id,BooleanSupplier stock){
        var f=OWN.get();
        if(f==null||!f.inBody||f.defender.get()!=raw||f.sealer.get()!=i)return stock.getAsBoolean();
        return f.closing&&!f.foreign&&id.equals(MODIFIER)&&stat==f.attribute&&ownsModifier(f)&&stock.getAsBoolean();
    }
    private static boolean holds(Mob d,ManasSkillInstance i){
        var book=SkillAPI.getSkillsFrom(d);
        return book!=null&&book.getSkill(ID).orElse(null)==i;
    }
    private static void close(Lease f,boolean useNativeOff){
        if(f.closing)return;
        var i=f.sealer.get();var d=f.defender.get();var previous=OWN.get();
        f.closing=true;OWN.set(f);
        try{
            if(i!=null&&f.bitOwned&&!f.foreign&&i.isToggled()){
                f.expectSet=true;
                try{i.setToggled(false);}finally{f.expectSet=false;}
                if(useNativeOff&&d!=null&&!f.foreign&&!i.isToggled()&&holds(d,i)&&pool(d)==f.attribute&&ownsModifier(f)){
                    f.expectBody=true;
                    try{i.onToggleOff(d);}finally{f.expectBody=false;}
                }
                if(d!=null&&holds(d,i))SkillAPI.getSkillsFrom(d).checkAndMarkDirty(i);
            }
        }catch(RuntimeException|LinkageError ignored){}
        finally{
            try{removeExact(f);}
            finally{
                if(i==null||!i.isToggled()||f.foreign)f.bitOwned=false;
                if(!f.bitOwned)forget(f); // if another wrapper failed before our unset, keep masking and retry
                f.closing=false;
                if(previous==null)OWN.remove();else OWN.set(previous);
            }
        }
        // The native ExistenceStorage still applies its normal next-tick/20t clamp, not this route.
    }
    private static void end(Mob d){
        if(server(d)==null)return;
        var f=LIVE.get(d);if(f==null)return;
        if(OWN.get()==f){f.retire=true;return;}
        close(f,true);
    }
    static void pre(EntityTickEvent.Pre e){
        if(!(e.getEntity() instanceof Mob d)||server(d)==null)return;
        var f=LIVE.get(d);if(f==null)return;
        if(!remains(d,f)){end(d);return;}
        if(f.accepted){
            var p=f.body==null?null:f.body.get();
            if(!bodyExact(p,f.attacker.get(),d)||!f.observed&&d.level().getGameTime()>f.expires-LIFE+3)end(d);
        }else if(!preparing(f.attacker.get(),d,f.shadow.get(),f.hold.get()))end(d);
    }
    static void leave(EntityLeaveLevelEvent e){
        if(server(e.getEntity())==null||LIVE.isEmpty())return;
        for(var f:new ArrayList<>(LIVE.values())){
            var d=f.defender.get();if(d==null)continue;
            if(e.getEntity()==d||e.getEntity()==f.attacker.get()||f.body!=null&&e.getEntity()==f.body.get())end(d);
        }
    }
    static void target(LivingChangeTargetEvent e){
        if(e.isCanceled()||server(e.getEntity())==null||LIVE.isEmpty())return;
        for(var f:new ArrayList<>(LIVE.values())){
            var d=f.defender.get();var a=f.attacker.get();
            if(d!=null&&(e.getEntity()==d&&e.getNewAboutToBeSetTarget()!=a||e.getEntity()==a&&e.getNewAboutToBeSetTarget()!=d))end(d);
        }
    }
    static void stopped(ServerStoppingEvent e){
        for(var f:new ArrayList<>(LIVE.values()))if(f.world.getServer()==e.getServer())close(f,true);
        NEXT.keySet().removeIf(m->m.level().getServer()==e.getServer());
    }
    static void register(){
        SkillEvents.REMOVE_SKILL.register((i,e,msg)->{
            if(e instanceof Mob d&&server(d)!=null){var f=LIVE.get(d);if(f!=null&&f.sealer.get()==i)end(d);}
            return EventResult.pass();
        });
    }

    private ScopedAscensionSealer(){}
}

