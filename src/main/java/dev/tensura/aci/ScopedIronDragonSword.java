package dev.tensura.aci;

import com.github.hvnbael.trnightmare.ability.magic.earth.steel.SteelMagic;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmareSteelMagicConfig;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.manascore.skill.impl.SkillStorage;
import io.github.manasmods.manascore.skill.impl.TickingSkill;
import net.minecraft.world.entity.Mob;
import io.github.manasmods.tensura.ability.magic.Magic;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.entity.human.DwarfEntity;
import io.github.manasmods.tensura.entity.monster.BladeTigerEntity;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.storage.ability.AbilitySlot;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import dev.tensura.aci.mixin.ScopedIronDragonSwordAccess;
import dev.tensura.aci.mixin.ScopedNativePegasusContactFrame;

/** Real one-tick Iron Dragon Sword and its subsequent original unarmed native hit. */
public final class ScopedIronDragonSword {
    public static final String PKG="com.github.hvnbael.trnightmare.ability.magic.earth.steel.",
        IMPL=PKG+"IronDragonSwordMagic", STEEL=PKG+"SteelMagic";
    private static final ResourceLocation ID=ResourceLocation.parse("trnightmare:iron_dragon_sword");
    private static final double BILL=10000D;
    private static final class Pins {
        static final boolean OK=VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()
            &&OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11);
    }
    public interface Sword {
        LivingEntity aci$swordActor();
        ManasSkillInstance aci$swordSkill();
        int aci$swordMode();
        long aci$swordUntil();
        double aci$swordMultiplier();
    }
    private static final class Lease {
        final BladeTigerEntity actor;final DwarfEntity target;final ManasSkillInstance i;final ServerLevel w;
        final Object row;final long until;final double scale;
        boolean revoked;
        Lease(Cast c,Object row,Sword sword){
            actor=c.a;target=c.t;i=c.i;w=(ServerLevel)actor.level();this.row=row;
            until=sword.aci$swordUntil();scale=sword.aci$swordMultiplier();
        }
    }
    private static final class Cast {
        final BladeTigerEntity a;final DwarfEntity t;final ManasSkillInstance i;
        final SkillStorage b;final int key,preset;final TickingSkill held;
        final AbilitySlot installed;boolean released,paid;
        Cast(BladeTigerEntity a,DwarfEntity t,ManasSkillInstance i,SkillStorage b,int key,int preset,AbilitySlot installed,TickingSkill held){
            this.a=a;this.t=t;this.i=i;this.b=b;this.key=key;this.preset=preset;this.installed=installed;this.held=held;
        }
    }
    private static final class Hit {
        final Lease l;final DamageSource source;boolean selected,wrote,barrier;
        Hit(Lease l,DamageSource source){this.l=l;this.source=source;}
    }
    private static final ThreadLocal<Cast> CAST=new ThreadLocal<>();
    private static final ThreadLocal<Hit> HIT=new ThreadLocal<>();
    // Stock retains the exact row until native expiry/cooldown. This ledger never replaces stock rows.
    private static final Map<Entity,Lease> OWNED=new WeakHashMap<>();
    private static final class Decline extends RuntimeException {Decline(){super(null,null,false,false);}}
    private static boolean enabled(){
        return Settings.enabled&&Settings.verifiedDefaults&&Settings.nightmaresMagic&&Settings.scopedIronDragonSword
            &&!Settings.legacyNativeAdapters&&Pins.OK;
    }
    private static Map<UUID,Object> swords(){return ScopedIronDragonSwordAccess.aci$swords();}
    private static boolean learned(BladeTigerEntity a,ManasSkillInstance i){
        if(i==null||!ID.equals(i.getSkillId())||i.getModes()!=1||!IMPL.equals(i.getSkill().getClass().getName())
            ||!(i.getSkill() instanceof Magic m)||m.getCastingTime(i,a)!=1||m.getMagiculeCost(a,i,0)!=BILL
            ||m.getAuraCost(a,i,0)!=0D||!m.canLearnSkill(i,a)||i.isTemporarySkill()||i.isSubInstance()||i.shouldRemove()
            ||i.isToggled()||!Double.isFinite(i.getMastery())||i.getMastery()<0D||!i.canInteractSkill(a))return false;
        var s=SkillAPI.getSkillsFrom(a);var cfg=NightmareSteelMagicConfig.get().IronDragonSword;
        return s!=null&&s.getSkill(ID).orElse(null)==i&&cfg.castTicks==0&&cfg.magiculeCost==BILL&&cfg.cooldown==20
            &&cfg.durationSeconds==15&&cfg.extraReach==2D&&cfg.damageMultiplier==1.4D&&cfg.masteredDamageMultiplier==1.6D
            &&cfg.barrierBypass==1F;
    }
    private static boolean pair(BladeTigerEntity a,DwarfEntity t,ManasSkillInstance i){
        return enabled()&&a.getClass()==BladeTigerEntity.class&&t.getClass()==DwarfEntity.class
            &&a.level() instanceof ServerLevel w&&w.getServer().isSameThread()&&t.level()==w
            &&w.getEntity(a.getUUID())==a&&w.getEntity(t.getUUID())==t&&a.isAlive()&&t.isAlive()&&!t.isInvulnerable()
            &&a.getTarget()==t&&t.getTarget()==a&&a.canAttack(t)&&t.canAttack(a)&&a.hasLineOfSight(t)&&a.distanceToSqr(t)<=25D
            &&!a.isTame()&&!a.isBaby()&&!t.isBaby()&&!a.isNoAi()&&!t.isNoAi()&&!a.isPassenger()&&!t.isPassenger()
            &&!a.isVehicle()&&!t.isVehicle()&&!a.isSleeping()&&!a.isUsingItem()&&!a.hasInfiniteMaterials()
            &&a.getMainHandItem().isEmpty()&&a.getAttribute(Attributes.ENTITY_INTERACTION_RANGE)==null
            &&!NativeOrigins.changing(a)&&!NativeOrigins.changing(t)&&!StockCastOwnership.blocksAci(a)
            &&NativeOwnership.confirmedUnowned(a)&&NativeOwnership.confirmedUnowned(t)&&SteelMagic.enemy(a,t)&&learned(a,i);
    }
    private static boolean melee(BladeTigerEntity a,DamageSource d){
        return d!=null&&d.is(DamageTypes.MOB_ATTACK)&&d.getEntity()==a&&d.getDirectEntity()==a;
    }
    private static Lease owned(Entity a){
        var l=OWNED.get(a);if(l!=null&&swords().get(a.getUUID())!=l.row){OWNED.remove(a,l);return null;}
        return l;
    }
    private static boolean live(Lease l){
        return l!=null&&!l.revoked&&owned(l.actor)==l&&l.w==l.actor.level()&&l.w.getGameTime()<l.until
            &&pair(l.actor,l.target,l.i);
    }
    private static boolean slot(Cast c){
        var s=TensuraStorages.getAbilityFrom(c.a);
        if(s==null||s.getActivePreset()!=c.preset||!pair(c.a,c.t,c.i))return false;
        var p=s.getAbilitySlots(c.preset);
        return c.key<p.size()&&p.get(c.key)==c.installed
            &&s.isAbilityInActivePreset(c.key,c.i.getSkill(),0);
    }
    private static TickingSkill held(SkillStorage b,ManasSkillInstance i,int key){
        var all=b.getHeldSkills();
        if(all.size()!=1)return null;
        return all.stream().filter(h->h.matches(i.getSkill(),0,key)&&h.getDuration()==1).findFirst().orElse(null);
    }
    public enum Input implements AciApi.Adapter {
        INPUT;
        public AciApi.Role role(){return AciApi.Role.DAMAGE;}
        public int mode(){return 0;}
        public double priority(){return 79;}
        public int castTicks(Mob a,ManasSkillInstance i){return 1;}
        public double range(Mob a,ManasSkillInstance i){return 5;}
        public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
        public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){
            if(!(a instanceof BladeTigerEntity tiger)||!(t instanceof DwarfEntity dwarf)||!pair(tiger,dwarf,i)
                ||swords().get(a.getUUID())!=null)return false;
            var ep=TensuraStorages.getExistenceFrom(a);
            return ep!=null&&Double.isFinite(ep.getMagicule())&&ep.getMagicule()>=BILL;
        }
    }
    static boolean matches(ManasSkillInstance i){
        return enabled()&&i!=null&&ID.equals(i.getSkillId())&&i.getModes()==1&&IMPL.equals(i.getSkill().getClass().getName());
    }
    static boolean release(Mob a,LivingEntity t,ManasSkillInstance i,int key,Runnable nativeRelease){
        if(CAST.get()!=null||!Input.INPUT.eligible(a,t,i))return false;
        var b=SkillAPI.getSkillsFrom(a);var s=TensuraStorages.getAbilityFrom(a);
        var input=b==null?null:held(b,i,key);
        if(input==null||s==null||key<0)return false;
        var list=s.getAbilitySlots(s.getActivePreset());
        if(key>=list.size())return false;
        var c=new Cast((BladeTigerEntity)a,(DwarfEntity)t,i,b,key,s.getActivePreset(),list.get(key),input);
        if(!slot(c))return false;
        CAST.set(c);
        try{nativeRelease.run();return c.paid&&owned(a)!=null;}
        catch(Decline ignored){return false;}
        finally{CAST.remove();}
    }
    public static boolean actualHit(Entity a,Entity t,DamageSource d,float raw,BooleanSupplier nativeHit){
        if(!enabled()||!(a instanceof BladeTigerEntity tiger)||tiger.getClass()!=BladeTigerEntity.class
            ||!(t instanceof DwarfEntity dwarf)||dwarf.getClass()!=DwarfEntity.class||!melee(tiger,d)
            ||!Float.isFinite(raw)||raw<=0F||!(dwarf.getHealth()>raw)||CAST.get()!=null||HIT.get()!=null)
            return nativeHit.getAsBoolean();
        var l=owned(tiger);if(!live(l)||l.target!=t||!ScopedNuclearProtection.clear(dwarf))return nativeHit.getAsBoolean();
        var h=new Hit(l,d);
        HIT.set(h);
        try{return ScopedNativePegasusContactFrame.external(dwarf,d,tiger,raw,()->authority(h),nativeHit);}
        finally{HIT.remove();}
    }
    private static boolean authority(Hit h){
        return HIT.get()==h&&melee(h.l.actor,h.source)&&live(h.l)&&ScopedNuclearProtection.clear(h.l.target);
    }
    static boolean blocked(DamageSource source){
        var h=HIT.get();
        return h!=null&&h.source==source&&!authority(h);
    }
    public static void actualRelease(ManasSkillInstance i,LivingEntity a,int duration,int key,int mode){
        var c=CAST.get();
        if(c==null||c.a!=a)return;
        if(c.released||c.i!=i||mode!=0||key!=c.key||duration!=1||!slot(c)
            ||held(c.b,c.i,c.key)!=c.held)throw new Decline();
        c.released=true;
    }
    public static boolean debit(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier stock){
        var c=CAST.get();if(c==null||c.a!=a)return stock.getAsBoolean();
        if(!c.released||c.paid||c.i!=i||mode!=0||held(c.b,c.i,c.key)!=c.held||!slot(c)||swords().get(a.getUUID())!=null)return true;
        var ep=TensuraStorages.getExistenceFrom(a);
        if(ep==null||!Double.isFinite(ep.getMagicule())||ep.getMagicule()<BILL||!Double.isFinite(ep.getAura()))return true;
        double mp=ep.getMagicule(),ap=ep.getAura();
        boolean declined=stock.getAsBoolean();
        c.paid=!declined&&ep==TensuraStorages.getExistenceFrom(a)&&ep.getMagicule()==mp-BILL&&ep.getAura()==ap
            &&slot(c)&&held(c.b,c.i,c.key)==c.held;
        return !c.paid;
    }
    public static Object put(Map<?,?> map,Object key,Object value,Supplier<Object> stock){
        var c=CAST.get();if(c==null||!c.a.getUUID().equals(key))return stock.get();
        if(!c.released||!c.paid||map!=swords()||map.get(key)!=null||!slot(c)||held(c.b,c.i,c.key)!=c.held
            ||!(value instanceof Sword s)||s.aci$swordActor()!=c.a||s.aci$swordSkill()!=c.i||s.aci$swordMode()!=0
            ||s.aci$swordUntil()!=c.a.level().getGameTime()+300L
            ||s.aci$swordMultiplier()!=(c.i.isMastered(c.a)?1.6D:1.4D))throw new Decline();
        Object prior=stock.get();
        if(prior!=null||map.get(key)!=value)throw new Decline();
        OWNED.put(c.a,new Lease(c,value,s));return prior;
    }
    public static Double nativeRead(LivingEntity a,LivingIncomingDamageEvent e,Supplier<Double> stock){
        var l=owned(a);if(l==null)return stock.get();
        var h=HIT.get();
        if(h==null||h.l!=l||h.selected||e.getEntity()!=l.target||e.getSource()!=h.source||!authority(h))return null;
        var n=stock.get();h.selected=n!=null&&n.doubleValue()==l.scale;
        return h.selected?n:null;
    }
    public static boolean allowScalar(LivingIncomingDamageEvent e,float result){
        var h=HIT.get();
        if(h==null||e.getSource()!=h.source||e.getEntity()!=h.l.target)return true;
        if(!h.selected||h.wrote||!authority(h)||!Float.isFinite(e.getAmount())||e.getAmount()<=0F
            ||result!=(float)(e.getAmount()*h.l.scale))return false;
        h.wrote=true;return true;
    }
    public static boolean allowBarrier(TensuraDamageSource d,float next){
        var h=HIT.get();
        if(h==null||h.source!=d)return true;
        if(!h.wrote||h.barrier||!authority(h)||next!=Math.max(d.tensura$getBarrierBypassLevel(),1F))return false;
        h.barrier=true;return true;
    }
    public static boolean allowOtherMode(LivingEntity a){
        return owned(a)==null; // do not lend an ACI sword to the independent Dual Dragon reader
    }
    public static boolean allowReach(LivingEntity a){
        return owned(a)==null||a.getAttribute(Attributes.ENTITY_INTERACTION_RANGE)==null;
    }
    private static void revoke(Entity e,LivingEntity next,boolean left){
        if(OWNED.isEmpty())return;
        for(var l:new java.util.ArrayList<>(OWNED.values()))
            if(e==l.actor&&(left||next!=l.target)||e==l.target&&(left||next!=l.actor))l.revoked=true;
    }
    static void target(LivingChangeTargetEvent e){
        if(!e.isCanceled()&&e.getEntity().level() instanceof ServerLevel w&&w.getServer().isSameThread())
            revoke(e.getEntity(),e.getNewAboutToBeSetTarget(),false);
    }
    static void leave(EntityLeaveLevelEvent e){
        if(e.getLevel() instanceof ServerLevel w&&w.getServer().isSameThread())revoke(e.getEntity(),null,true);
    }
    static void prune(net.neoforged.neoforge.event.tick.ServerTickEvent.Post e){
        if(OWNED.isEmpty())return;
        OWNED.entrySet().removeIf(x->x.getValue().w.getServer()==e.getServer()&&swords().get(x.getKey().getUUID())!=x.getValue().row);
    }
    private ScopedIronDragonSword(){}
}
