package dev.tensura.aci;

import dev.architectury.event.EventResult;
import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.manascore.skill.impl.SkillStorage;
import io.github.manasmods.tensura.ability.magic.Magic;
import io.github.manasmods.tensura.ability.TensuraSkill;
import io.github.manasmods.tensura.ability.magic.aspectual.fire.FireMagic;
import io.github.manasmods.tensura.config.ability.skill.ExtraSkillConfig;
import io.github.manasmods.tensura.damage.*;
import io.github.manasmods.tensura.data.TensuraTags;
import io.github.manasmods.tensura.entity.TensuraProjectile;
import io.github.manasmods.tensura.entity.magic.barrier.RangedBarrierEntity;
import io.github.manasmods.tensura.entity.projectile.magic.FireBoltProjectile;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import java.util.*;
import java.util.function.*;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Native Current Unbroken incoming Aspectual branch and its original, stock-consumed barrier bank. */
public final class ScopedCurrentUnbroken {
    public interface Woven {}
    public static final String TYPE="com.github.propheticeclipse.tensurastarlight.ability.skill.unique.CurrentUnbrokenSkill";
    private static final ResourceLocation ID=ResourceLocation.parse("trstarlight:current_unbroken");
    private static final ResourceLocation FIRE=ResourceLocation.parse("tensura:fire_aspectual");
    private static final Map<Warden,Bank> BANKS=new WeakHashMap<>();
    private record Receipt(Zombie a,Warden d,ManasSkillInstance i,ServerLevel w){}
    private static final Map<TensuraProjectile,Receipt> SHOTS=new WeakHashMap<>();
    private static final ThreadLocal<Release> FIRE_RELEASE=new ThreadLocal<>();
    private static final class Release {
        final Receipt receipt;boolean paid,seen,shot;TensuraProjectile bound;
        Release(Receipt r){receipt=r;}
    }
    private static final Map<ManasSkillInstance,Guard> BITS=Collections.synchronizedMap(new IdentityHashMap<>());
    private static final ThreadLocal<Hit> CONTACT=new ThreadLocal<>();
    private static final ThreadLocal<Guard> GUARDED=new ThreadLocal<>();
    private static final ThreadLocal<Paid> CORE=new ThreadLocal<>();
    private static final class Pin {
        static final boolean OK=VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()
            &&OfflinePackProjectileProfile.matchesManifest("/aci/profiles/skeleton-250.sha256",68)&&addon();
        private static boolean addon(){
            try{return NightmareDiscovery.hasDigest("trstarlight","7dd4342d931daeec3befcc0cdfdf354bdc4b7b73171b124d7b0196d8e055fdee");}
            catch(java.io.IOException|java.security.GeneralSecurityException|RuntimeException|LinkageError absent){return false;}
        }
    }
    private record Bank(Warden d,Zombie a,ServerLevel w,ManasSkillInstance i,ManasSkillInstance fire,
                        AttributeInstance attr,AttributeModifier nativePoints,long until){}
    private static final class Hit {
        final Warden d;final Zombie a;final ServerLevel w;final DamageSource s;final TensuraProjectile p;final ManasSkillInstance fire;
        final Bank previous;
        Bank proposed;boolean generation,landed;
        Hit(Warden d,Zombie a,DamageSource s,TensuraProjectile p,ManasSkillInstance f){
            this.d=d;this.a=a;this.s=s;this.p=p;fire=f;w=(ServerLevel)d.level();
            var old=BANKS.get(d);previous=old!=null&&live(old)&&old.a==a&&old.fire==f?old:null;
        }
        boolean valid(){return CONTACT.get()==this&&pair(a,d,w)&&fire==fire(a,p,s)&&ProjectileSpells.allow(p,d);}
    }
    private static final class Guard {
        final Hit h;final SkillStorage b;final ManasSkillInstance i;final AttributeInstance attr;final Changeable<Float> box;
        final float raw,expected;final double prevented;
        AttributeModifier mark;int arm;
        volatile boolean bit,foreign;
        boolean running,changed;
        Guard(Hit h,SkillStorage b,ManasSkillInstance i,AttributeInstance attr,Changeable<Float> box,float raw){
            this.h=h;this.b=b;this.i=i;this.attr=attr;this.box=box;this.raw=raw;expected=(float)(raw*.8D);prevented=raw-raw*.8D;
        }
        boolean ready(){return GUARDED.get()==this&&h.valid()&&skill(h.d,b,i)&&h.d.getAttribute(TensuraAttributes.MULTILAYER_BARRIER)==attr
            &&box.get()!=null&&box.get()==raw&&raw<100F&&h.d.getHealth()>expected;}
        boolean owns(){return BITS.get(i)==this&&bit&&!foreign&&i.isToggled()&&b==SkillAPI.getSkillsFrom(h.d)&&b.getSkill(ID).orElse(null)==i;}
    }
    private static final class Paid {
        final Hit h;final Bank b;final Changeable<?> box;final float raw,remaining;final double fee;
        boolean read,tried,paid,committed,broke;
        Paid(Hit h,Bank b,Changeable<?> box,float raw){
            this.h=h;this.b=b;this.box=box;this.raw=raw;remaining=(float)Math.max((double)raw-b.nativePoints.amount(),0D);
            fee=(int)((raw-remaining)*5D);
        }
        boolean live(){return CORE.get()==this&&h.valid()&&liveIdentity(b)&&BANKS.get(h.d)==b&&box.get() instanceof Float curr&&curr==raw;}
        boolean owned(){return b.attr.getModifiers().size()==1&&b.attr.getModifier(ID)==b.nativePoints&&b.attr.getBaseValue()==0D;}
    }
    private static final class NoCommit extends RuntimeException{NoCommit(){super(null,null,false,false);}}
    private static boolean enabled(){return Settings.enabled&&Settings.verifiedDefaults&&Settings.scopedCurrentUnbroken&&!Settings.legacyNativeAdapters&&Pin.OK;}
    private static boolean pair(Zombie a,Warden d,ServerLevel w){
        return enabled()&&a.getClass()==Zombie.class&&d.getClass()==Warden.class&&d.getType()==EntityType.WARDEN
            &&a.level()==w&&d.level()==w&&w.getServer().isSameThread()&&w.getEntity(a.getUUID())==a&&w.getEntity(d.getUUID())==d
            &&a.getTarget()==d&&d.getTarget()==a&&a.isAlive()&&d.isAlive()&&!a.isRemoved()&&!d.isRemoved()
            &&!a.isBaby()&&!a.isNoAi()&&!d.isNoAi()&&!a.isInvulnerable()&&!d.isInvulnerable()
            &&!a.isPassenger()&&!a.isVehicle()&&!d.isPassenger()&&!d.isVehicle()&&!a.isSleeping()&&!a.isUsingItem()
            &&!a.isInLiquid()&&!d.isInLiquid()&&!a.hasInfiniteMaterials()&&!d.hasInfiniteMaterials()
            &&a.distanceToSqr(d)<=256D&&a.hasLineOfSight(d)&&a.canAttack(d)&&d.canTargetEntity(a)&&!Combat.friendly(a,d)
            &&Combat.eligibleBaseDelayedAttack(a,d)&&!Combat.operatorDisabled(d)&&!StockCastOwnership.blocksAci(d)
            &&!NativeOrigins.changing(a)&&!NativeOrigins.changing(d)&&!SerpentLance.summoned(a)&&!SerpentLance.summoned(d)
            &&NativeOwnership.confirmedUnowned(a)&&NativeOwnership.confirmedUnowned(d)&&NativeOwnership.singleOwnerLane(a,d,null)
            &&d.getMaxHealth()==500F&&w.getNearestPlayer(a,48)==null&&w.getNearestPlayer(d,48)==null;
    }
    private static ManasSkillInstance fire(Zombie a,TensuraProjectile p,DamageSource s){
        if(p.getClass()!=FireBoltProjectile.class||p.getOwner()!=a||!ProjectileSpells.marked(p)
            ||s.getDirectEntity()!=p||s.getEntity()!=a||!s.is(TensuraDamageTypes.FIRE_ELEMENTAL)
            ||s.is(TensuraTags.DamageTypes.BYPASS_BARRIER)||s.is(DamageTypeTags.BYPASSES_INVULNERABILITY)
            ||!(s instanceof TensuraDamageSource t)||t.tensura$getMagicType()!=Magic.MagicType.ASPECTUAL
            ||!TensuraDamageHelper.isTensuraMagic(s)||t.tensura$getBarrierBypassLevel()!=0F)return null;
        // Native getSkill and DamageSource attribution deserialize fresh snapshots, never the live book instance.
        // Join the snapshots by exact native skill identity and the same paid projectile's actual SET-SKILL witness.
        var receipt=SHOTS.get(p);var nativeSource=t.tensura$getAbilityInstance();
        if(receipt==null||receipt.a!=a||receipt.w!=a.level()||!launch(receipt)||p.getMode()!=0||t.tensura$getAbilityMode()!=0
            ||!sameSnapshot(receipt,p.getSkill())||!sameSnapshot(receipt,nativeSource))return null;
        return receipt.i;
    }
    private static boolean sameSnapshot(Receipt r,ManasSkillInstance stored){
        return stored!=null&&stored.getSkill()==r.i.getSkill()&&FIRE.equals(stored.getSkillId())&&stored.getModes()==1;
    }
    private static boolean launch(Receipt r){
        var book=SkillAPI.getSkillsFrom(r.a);
        return pair(r.a,r.d,r.w)&&book!=null&&book.getOwner()==r.a
            &&book.getSkill(FIRE).orElse(null)==r.i&&book.getLearnedSkills().stream().anyMatch(x->x==r.i)
            &&FIRE.equals(r.i.getSkillId())&&r.i.getSkill().getClass()==FireMagic.class&&r.i.getModes()==1
            &&!r.i.isTemporarySkill()&&!r.i.isSubInstance()&&!r.i.shouldRemove()
            &&Double.isFinite(r.i.getMastery())&&r.i.getMastery()>=0D&&!r.i.isMastered(r.a);
    }
    public static void release(ManasSkillInstance i,LivingEntity raw,int mode,Runnable stock){
        if(!enabled()||mode!=0||raw.getClass()!=Zombie.class||!(raw instanceof Zombie a)||!(a.getTarget() instanceof Warden d)
            ||!(a.level() instanceof ServerLevel w)||FIRE_RELEASE.get()!=null){stock.run();return;}
        var r=new Receipt(a,d,i,w);
        if(!launch(r)){stock.run();return;}
        FIRE_RELEASE.set(new Release(r));try{stock.run();}finally{FIRE_RELEASE.remove();}
    }
    public static boolean casterFee(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier stock){
        var f=FIRE_RELEASE.get();
        if(f==null||f.receipt.a!=a||f.receipt.i!=i||mode!=0||f.seen)return stock.getAsBoolean();
        f.seen=true;var e=TensuraStorages.getExistenceFrom(a);
        double before=e==null?Double.NaN:e.getMagicule(),aura=e==null?Double.NaN:e.getAura();
        boolean exhausted=stock.getAsBoolean();
        f.paid=!exhausted&&e!=null&&e==TensuraStorages.getExistenceFrom(a)&&Double.isFinite(before)&&Double.isFinite(aura)
            &&before-e.getMagicule()==150D&&e.getAura()==aura&&launch(f.receipt);
        return exhausted;
    }
    public static void bound(TensuraProjectile p,LivingEntity a,ManasSkillInstance i,TensuraSkill skill,int mode,Runnable stock){
        stock.run(); // the original helper creates its actual encoded snapshot first
        var f=FIRE_RELEASE.get();
        if(f!=null&&f.paid&&f.bound==null&&f.receipt.a==a&&f.receipt.i==i&&i.getSkill()==skill&&mode==0
            &&p.getOwner()==a&&p.getClass()==FireBoltProjectile.class&&p.getMode()==0&&sameSnapshot(f.receipt,p.getSkill()))f.bound=p;
    }
    public static boolean inserted(Level w,Entity entity,BooleanSupplier stock){
        boolean ok=stock.getAsBoolean();var f=FIRE_RELEASE.get();
        if(ok&&f!=null&&f.paid&&!f.shot&&w==f.receipt.w&&entity.getClass()==FireBoltProjectile.class
            &&entity instanceof TensuraProjectile p&&p==f.bound&&p.getOwner()==f.receipt.a&&sameSnapshot(f.receipt,p.getSkill())
            &&ProjectileSpells.marked(p)&&launch(f.receipt)&&ProjectileSpells.allow(p,f.receipt.d)){
            f.shot=true;SHOTS.put(p,f.receipt);
        }
        return ok; // current cannot alter the caster's native placement
    }
    private static boolean skill(Warden d,SkillStorage b,ManasSkillInstance i){
        if(i==null||b==null||b.getOwner()!=d||b!=SkillAPI.getSkillsFrom(d)||b.getSkill(ID).orElse(null)!=i
            ||!ID.equals(i.getSkillId())||!(i.getSkill() instanceof Woven)||!TYPE.equals(i.getSkill().getClass().getName())
            ||!(i instanceof ScopedMeleeMitigation.BitWoven)||i.getModes()!=1||!Double.isFinite(i.getMastery())||i.getMastery()<0D
            ||i.isMastered(d)||i.isTemporarySkill()||i.isSubInstance()||i.shouldRemove()||i.getParentSkill()!=null
            ||!i.canInteractSkill(d)||!i.canBeToggled(d)||b.getLearnedSkills().stream().noneMatch(x->x==i)||!b.getHeldSkills().isEmpty())return false;
        try{
            var f=i.getSkill().getClass().getDeclaredField("CONFIG");if(!f.trySetAccessible())return false;
            var cfg=f.get(null);return cfg!=null&&cfg.getClass().getField("magicDamageResistance").getDouble(cfg)==.8D
                &&cfg.getClass().getField("magicDamageResistCapUnmastered").getInt(cfg)==100;
        }catch(ReflectiveOperationException|RuntimeException|LinkageError absent){return false;}
    }
    private static boolean vacant(AttributeInstance a){return a!=null&&a.getBaseValue()==0D&&a.getValue()==0D&&a.getModifiers().isEmpty();}
    private static boolean liveIdentity(Bank b){
        var sb=SkillAPI.getSkillsFrom(b.d);var ab=SkillAPI.getSkillsFrom(b.a);
        return b.w.getGameTime()<b.until&&pair(b.a,b.d,b.w)&&skill(b.d,sb,b.i)&&!b.i.isToggled()
            &&ab!=null&&ab.getSkill(FIRE).orElse(null)==b.fire&&b.d.getAttribute(TensuraAttributes.MULTILAYER_BARRIER)==b.attr;
    }
    private static boolean live(Bank b){return liveIdentity(b)&&vacant(b.attr);}
    public static boolean projectile(Entity body,Entity target,DamageSource second,float amount,BooleanSupplier stock){
        var prior=CONTACT.get();
        if(prior!=null){CONTACT.remove();try{return stock.getAsBoolean();}finally{CONTACT.set(prior);}}
        if(!enabled()||!(body instanceof TensuraProjectile p)||!(target instanceof Warden d)||!(p.getOwner() instanceof Zombie a)
            ||!(d.level() instanceof ServerLevel w)||!pair(a,d,w)||!Float.isFinite(amount)||amount<=0F
            ||!ProjectileSpells.allow(p,d)||CORE.get()!=null||GUARDED.get()!=null)return stock.getAsBoolean();
        var i=fire(a,p,second);var paid=SHOTS.get(p);
        if(i==null||paid==null||paid.a!=a||paid.d!=d||paid.i!=i||paid.w!=w)return stock.getAsBoolean();
        var h=new Hit(d,a,second,p,i);CONTACT.set(h);
        try{
            boolean hit=stock.getAsBoolean();
            if(hit&&h.landed&&h.proposed!=null&&h.valid()&&live(h.proposed)&&BANKS.size()<16)BANKS.putIfAbsent(d,h.proposed);
            return hit;
        }finally{CONTACT.remove();}
    }
    public static boolean incoming(ManasSkillInstance i,LivingEntity d,DamageSource s,Changeable<Float> box,BooleanSupplier stock){
        var h=CONTACT.get();
        if(h==null||h.s!=s||h.d!=d||h.previous!=null||h.generation||GUARDED.get()!=null||!h.valid()
            ||box==null||box.get()==null||!Float.isFinite(box.get())||box.get()<=0F||box.get()*.8D>=d.getHealth()||box.get()>=100F
            ||BANKS.containsKey(h.d)||BANKS.size()>=16)return stock.getAsBoolean();
        var b=SkillAPI.getSkillsFrom(d);var attr=d.getAttribute(TensuraAttributes.MULTILAYER_BARRIER);
        if(!skill(h.d,b,i)||i.isToggled()||i.onCoolDown(0)||!vacant(attr))return stock.getAsBoolean();
        var f=new Guard(h,b,i,attr,box,box.get());h.generation=true;GUARDED.set(f);
        try{
            boolean toggled=ExtraToggles.change(h.d,b,i,true,()->{
                if(!f.ready()||i.isToggled()||!vacant(attr)||BITS.containsKey(i))return false;
                BITS.put(i,f);f.arm=1;return true;
            });
            if(!toggled||!f.owns()||!f.ready())return stock.getAsBoolean();
            f.running=true;boolean result=stock.getAsBoolean();f.running=false;
            if(result&&f.changed&&f.mark!=null&&attr.getModifier(ID)==f.mark&&h.valid())
                h.proposed=new Bank(h.d,h.a,h.w,i,h.fire,attr,f.mark,h.w.getGameTime()+240L);
            return result;
        }finally{
            f.running=false;
            if(f.mark!=null&&attr.getModifier(ID)==f.mark)attr.removeModifier(ID);
            try{
                if(f.owns()&&!ExtraToggles.change(h.d,b,i,false,()->{
                    if(!f.owns())return false;f.arm=2;return true;
                })&&f.owns()){f.arm=2;i.setToggled(false);b.checkAndMarkDirty(i);}
            }finally{BITS.remove(i,f);GUARDED.remove();}
        }
    }
    public static void nativeBit(ManasSkillInstance i,boolean on,boolean setter,Runnable stock){
        var f=BITS.get(i);if(f==null){stock.run();return;}
        if(setter&&GUARDED.get()==f&&!f.foreign&&f.arm==(on?1:2)){
            f.arm=0;
            if(on){if(i.isToggled()){f.foreign=true;f.bit=false;return;}f.bit=true;}
            stock.run();if(!on)f.bit=false;return;
        }
        f.foreign=true;f.bit=false;stock.run();
    }
    public static boolean saveBit(ManasSkillInstance i,String key,boolean value){
        var f=BITS.get(i);return "Toggled".equals(key)&&f!=null&&f.bit&&!f.foreign?false:value;
    }
    public static boolean points(LivingEntity d,Holder<Attribute> attr,ResourceLocation key,double amount,AttributeModifier.Operation op,
            ManasSkillInstance i,DamageSource s,Changeable<Float> box,BooleanSupplier stock){
        var f=GUARDED.get();
        if(f==null||f.i!=i||f.h.d!=d||f.foreign||!f.bit)return stock.getAsBoolean();
        if(!f.running||f.h.s!=s||f.box!=box||!f.owns()||!f.ready()||f.mark!=null||!vacant(f.attr)
            ||!ID.equals(key)||!attr.equals(TensuraAttributes.MULTILAYER_BARRIER)||op!=AttributeModifier.Operation.ADD_VALUE
            ||amount!=f.prevented||amount<=0D)return false;
        boolean added=stock.getAsBoolean();
        var got=f.attr.getModifier(ID);
        if(added&&got!=null&&got.amount()==amount&&got.operation()==op&&f.attr.getModifiers().size()==1)f.mark=got;
        return f.mark!=null;
    }
    public static void mitigate(Changeable<?> box,Object candidate,ManasSkillInstance i,LivingEntity d,DamageSource s,Runnable stock){
        var f=GUARDED.get();
        if(f==null||f.i!=i||f.h.d!=d||f.foreign||!f.bit){stock.run();return;}
        if(f.running&&f.owns()&&f.ready()&&f.h.s==s&&f.box==box&&f.mark!=null&&f.attr.getModifier(ID)==f.mark
            &&f.attr.getModifiers().size()==1&&!f.changed&&candidate instanceof Float next&&next==f.expected){
            stock.run();f.changed=box.get() instanceof Float now&&now==next;
        }
    }
    public static EventResult barrier(LivingEntity d,DamageSource s,Changeable<?> box,Supplier<EventResult> stock){
        var h=CONTACT.get();if(h==null||h.d!=d||h.s!=s||CORE.get()!=null||h.previous==null||!h.valid()
            ||box==null||!(box.get() instanceof Float raw)||!Float.isFinite(raw)||raw<=0F||!live(h.previous)
            ||BANKS.get(h.d)!=h.previous||RangedBarrierEntity.shouldInstaBreak(h.a,h.d))return stock.get();
        var cfg=ConfigRegistry.getConfig(ExtraSkillConfig.class);var energy=TensuraStorages.getExistenceFrom(d);
        var f=new Paid(h,h.previous,box,raw);
        if(cfg==null||cfg.MultilayerBarrier==null||cfg.MultilayerBarrier.magiculeCost!=5D||energy==null
            ||!Double.isFinite(energy.getMagicule())||!Double.isFinite(energy.getAura())||f.fee<=0D
            ||energy.getMagicule()<f.fee||d.getHealth()<=f.remaining)return stock.get();
        CORE.set(f);
        try{return stock.get();}catch(NoCommit cancelled){return EventResult.pass();}
        finally{
            if(f.b.attr.getModifier(ID)==f.b.nativePoints)f.b.attr.removeModifier(ID);
            if(f.broke||!live(f.b))BANKS.remove(h.d,f.b);
            CORE.remove();
        }
    }
    public static double pointsRead(AttributeInstance attr,DoubleSupplier stock){
        var f=CORE.get();
        if(f==null||attr!=f.b.attr||f.read||!f.live()||!vacant(attr))return stock.getAsDouble();
        attr.addTransientModifier(f.b.nativePoints);double exact=stock.getAsDouble();
        if(!f.owned()||exact!=f.b.nativePoints.amount())throw new NoCommit();
        f.read=true;return exact;
    }
    public static void coreBreak(AttributeInstance attr,Runnable stock){
        var f=CORE.get();
        if(f==null||attr!=f.b.attr||!f.read){stock.run();return;}
        if(f.broke||!f.live()||!f.owned())throw new NoCommit();
        stock.run();f.broke=attr.getModifier(ID)==null;
        if(!f.broke)throw new NoCommit();
    }
    public static double debit(LivingEntity d,double requested,DoubleSupplier stock){
        var f=CORE.get();if(f==null||f.h.d!=d||!f.read)return stock.getAsDouble();
        var e=TensuraStorages.getExistenceFrom(d);
        if(f.tried||!f.live()||!(f.owned()||f.broke&&vacant(f.b.attr))||e==null||requested!=f.fee
            ||!Double.isFinite(e.getMagicule())||!Double.isFinite(e.getAura())||e.getMagicule()<requested)throw new NoCommit();
        f.tried=true;double before=e.getMagicule(),aura=e.getAura(),left=stock.getAsDouble();
        f.paid=left==0D&&TensuraStorages.getExistenceFrom(d)==e&&e.getMagicule()==before-requested&&e.getAura()==aura;
        if(!f.paid)throw new NoCommit();return left;
    }
    public static void coreScalar(Changeable<?> box,Object value,Runnable stock){
        var f=CORE.get();if(f==null||f.box!=box||!f.read){stock.run();return;}
        if(!f.paid||f.committed||!f.live()||!(value instanceof Float remaining)||remaining!=f.remaining)throw new NoCommit();
        stock.run();f.committed=true;
    }
    static void landed(LivingDamageEvent.Post e){
        var h=CONTACT.get();
        if(h!=null&&h.d==e.getEntity()&&h.s==e.getSource()&&h.proposed!=null&&h.valid()&&Float.isFinite(e.getNewDamage())&&e.getNewDamage()>0F)h.landed=true;
    }
    static void leave(EntityLeaveLevelEvent e){if(e.getLevel() instanceof ServerLevel w&&w.getServer().isSameThread())
        {BANKS.values().removeIf(b->b.a==e.getEntity()||b.d==e.getEntity());
         SHOTS.entrySet().removeIf(x->x.getKey()==e.getEntity()||x.getValue().a==e.getEntity()||x.getValue().d==e.getEntity());}}
    static void target(LivingChangeTargetEvent e){if(!e.isCanceled()&&e.getEntity().level() instanceof ServerLevel w&&w.getServer().isSameThread())
        BANKS.values().removeIf(b->b.a==e.getEntity()&&b.d!=e.getNewAboutToBeSetTarget()||b.d==e.getEntity()&&b.a!=e.getNewAboutToBeSetTarget());}
    static void tick(ServerTickEvent.Post e){BANKS.values().removeIf(b->b.w.getServer()==e.getServer()&&!live(b));}
    static void stop(ServerStoppedEvent e){BANKS.values().removeIf(b->b.w.getServer()==e.getServer());SHOTS.values().removeIf(r->r.w.getServer()==e.getServer());}
    private ScopedCurrentUnbroken(){}
}
