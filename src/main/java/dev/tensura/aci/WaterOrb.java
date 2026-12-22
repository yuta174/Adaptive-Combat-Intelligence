package dev.tensura.aci;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.ability.skill.extra.WaterManipulationSkill;
import io.github.manasmods.tensura.entity.monster.*;
import io.github.manasmods.tensura.entity.projectile.magic.WaterBallProjectile;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.ObjectSelectionHelper;
import java.lang.ref.WeakReference;
import java.util.*;
import java.util.function.BooleanSupplier;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.projectile.Projectile;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

/** Native crouch-tap only, with physical water and a proven gap after native frog spit; never synthesize a reserve or interfere with a stock shot. */
public final class WaterOrb {
    static final String CLASS="io.github.manasmods.tensura.ability.skill.extra.WaterManipulationSkill";
    static final ResourceLocation ID=ResourceLocation.parse("tensura:water_manipulation");
    static final AciApi.Adapter INPUT=new StandardCast.Profile(AciApi.Role.DAMAGE,0,69,true,false,(a,i)->12,
        (a,i,r)->ObjectSelectionHelper.getTargetingEntity(a,r,false,true),(a,t,i)->t==Combat.currentHostile(a)&&candidate(a,i),t->null,true);
    private static final String LEASE="tensura_aci_water_orb_v1";
    private static final Map<Mob,Long> LAST=new WeakHashMap<>(), STOCK=new WeakHashMap<>(), NATIVE_SPIT=new WeakHashMap<>();
    private record Flight(WeakReference<Mob> a,WeakReference<Mob> t,WeakReference<ManasSkillInstance> i,long until){}
    private static final Map<Entity,Flight> FLIGHTS=new WeakHashMap<>();
    private static final class Cast{final Mob a,t;final ManasSkillInstance i;final int k;boolean admitted,joined;Cast(Mob a,Mob t,ManasSkillInstance i,int k){this.a=a;this.t=t;this.i=i;this.k=k;}}
    private static final ThreadLocal<Cast> ACTIVE=new ThreadLocal<>();
    static boolean matches(ManasSkillInstance i){return Settings.enabled&&Settings.waterOrb&&Settings.verifiedDefaults&&!Settings.legacyNativeAdapters&&i!=null&&ID.equals(i.getSkillId())&&i.getSkill().getClass()==WaterManipulationSkill.class&&i.getModes()==1;}
    private static boolean species(Mob a){return a.getClass()==AquaFrogEntity.class;}
    private static boolean recent(Map<Mob,Long> m,Mob a,int ticks){var v=m.get(a);return v!=null&&a.level().getGameTime()-v>=0&&a.level().getGameTime()-v<ticks;}
    private static boolean link(Mob a,Mob t,ManasSkillInstance i){
        if(!matches(i)||!species(a)||!OfflinePackProjectileProfile.matches()||!NativeOwnership.matched()||a.isBaby()||a.isPassenger()||a.isVehicle()||a.isSleeping()||a.isUsingItem()||a.isNoAi()
            ||Combat.owner(a)!=null||StockCastOwnership.blocksAci(a)||!Combat.ordinaryMovementMob(a)||i.isTemporarySkill()||i.shouldRemove()||!(i.getMastery()>=0)
            ||!VerifiedLanes.fieldOpponent(a,t)||!Combat.eligibleBaseDelayedAttack(a,t)||!a.hasLineOfSight(t)||!NativeOwnership.singleOwnerLane(a,t,null)||recent(STOCK,a,15))return false;
        var s=SkillAPI.getSkillsFrom(a);var x=TensuraStorages.getExistenceFrom(a);
        return x!=null&&x.getPermanentOwner()==null&&x.getTemporaryOwner()==null&&s!=null&&s.getSkill(ID).orElse(null)==i&&a.getAttributeValue(TensuraAttributes.WARP_SHOT)==0;
    }
    private static boolean availableWater(Mob a){
        return a.isInWaterRainOrBubble()&&WaterManipulationSkill.hasWater(a);
    }
    private static boolean stockWindow(Mob a){
        // Let the frog take the first shot. Only use the stock brain's own recovery
        // window; do not write memories or postpone/cancel a native attack.
        return recent(NATIVE_SPIT,a,90)&&a.getBrain().getTimeUntilExpiry(net.tslat.smartbrainlib.registry.SBLMemoryTypes.SPECIAL_ATTACK_COOLDOWN.get())>=18;
    }
    static final ResourceLocation CUTTER=ResourceLocation.parse("tensura:water_cutter");
    static boolean cutterSpecies(Mob a,ManasSkillInstance i){
        return species(a)&&i!=null&&CUTTER.equals(i.getSkillId())&&i.getModes()==1
            &&i.getSkill().getClass()==io.github.manasmods.tensura.ability.magic.spiritual.water.WaterCutterMagic.class;
    }
    static boolean cutterContact(Mob a,Mob t,ManasSkillInstance i){
        if(!Settings.enabled||!Settings.faunaCutter||!Settings.verifiedDefaults||Settings.legacyNativeAdapters||!cutterSpecies(a,i)
           ||!OfflinePackProjectileProfile.matches()||a.isBaby()||a.isPassenger()||a.isVehicle()||a.isSleeping()||a.isUsingItem()||a.isNoAi()||a.isShiftKeyDown()
           ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)||StockCastOwnership.blocksAci(a)
           ||!Combat.ordinaryMovementMob(a)||!VerifiedLanes.fieldOpponent(a,t)||!Combat.eligibleBaseDelayedAttack(a,t)
           ||!a.hasLineOfSight(t)||a.distanceToSqr(t)>196||a.getAttributeValue(TensuraAttributes.WARP_SHOT)!=0
           ||i.isTemporarySkill()||i.shouldRemove()||i.isToggled()||!(i.getMastery()>=0)||i.isMastered(a))return false;
        var s=SkillAPI.getSkillsFrom(a);var sp=TensuraStorages.getSpiritFrom(a);var spell=(io.github.manasmods.tensura.ability.magic.spiritual.water.WaterCutterMagic)i.getSkill();
        var grade=sp==null?null:sp.getSpiritLevel(io.github.manasmods.tensura.ability.magic.Element.WATER);
        return s!=null&&s.getSkill(CUTTER).orElse(null)==i&&grade!=null&&grade.compareTo(spell.getLevel())>=0
                &&spell.getMagiculeCost(a,i,0)==500&&spell.getAuraCost(a,i,0)==0&&spell.getDefaultCastTime()==30;
    }
    static boolean cutterReady(Mob a,ManasSkillInstance i){
        if(!(Combat.currentHostile(a) instanceof Mob t)||!cutterContact(a,t,i)||a.distanceToSqr(t)<25||a.distanceToSqr(t)>144
                ||!stockWindow(a)||recent(STOCK,a,15)||recent(LAST,a,60)||i.onCoolDown(0))return false;
        var x=TensuraStorages.getExistenceFrom(a);return x!=null&&x.getMagicule()>=500+Math.max(1,a.getAttributeValue(TensuraAttributes.MAX_MAGICULE)*.10);
    }
    static void cutterLaunched(Mob a){ LAST.put(a,a.level().getGameTime()); }
    static boolean candidate(Mob a,ManasSkillInstance i){
        var active=ACTIVE.get();boolean held=active!=null&&active.a==a&&active.i==i;
        if(!(Combat.currentHostile(a) instanceof Mob t)||!link(a,t,i)||a.isShiftKeyDown()!=held||i.onCoolDown(0)||i.getTag()!=null&&i.getTag().getInt("BreathEntity")>0
            ||a.distanceToSqr(t)<25||a.distanceToSqr(t)>144||!availableWater(a)||a.level().dimensionType().ultraWarm()
            ||!stockWindow(a)||recent(LAST,a,60)||TensuraStorages.getExistenceFrom(a).getMagicule()<100+Math.max(1,a.getAttributeValue(TensuraAttributes.MAX_MAGICULE)*.10))return false;
        var cfg=WaterManipulationSkill.CONFIG;return cfg.magiculeCostBall==100&&cfg.ballDamage==12&&((WaterManipulationSkill)i.getSkill()).getAuraCost(a,i,0)==0;
    }
    static boolean press(Mob a,LivingEntity target,ManasSkillInstance i,int k,BooleanSupplier run){
        if(ACTIVE.get()!=null||!(target instanceof Mob t)||!candidate(a,i))return false;
        var c=new Cast(a,t,i,k);var ok=new boolean[]{false};ACTIVE.set(c);a.setShiftKeyDown(true);
        try{ProjectileSpells.release(a,t,i,0,()->ok[0]=run.getAsBoolean());return ok[0]&&c.joined;}
        finally{if(c.joined)LAST.put(a,a.level().getGameTime());a.setShiftKeyDown(false);ACTIVE.remove();}
    }
    public static boolean admit(LivingEntity e,ManasSkillInstance i,int k,int mode){
        var c=ACTIVE.get();if(c==null||c.a!=e)return true;
        if(c.admitted||i!=c.i||c.k!=k||mode!=0||Combat.currentHostile(c.a)!=c.t||!candidate(c.a,i))return false;c.admitted=true;return true;
    }
    static void join(EntityJoinLevelEvent ev){
        if(!Settings.enabled||!(Settings.waterOrb||Settings.faunaCutter)||!(ev.getLevel() instanceof ServerLevel l)||!(ev.getEntity() instanceof Projectile p)||!(p.getOwner() instanceof Mob a)||!species(a))return;
        var c=ACTIVE.get();if(c!=null&&c.a==a&&p.getClass()==WaterBallProjectile.class){
            if(!c.admitted||c.joined||ev.loadedFromDisk()||!ProjectileSpells.marked(p)||!link(a,c.t,c.i)){ev.setCanceled(true);return;}
            p.getPersistentData().putBoolean(LEASE,true);FLIGHTS.put(p,new Flight(new WeakReference<>(a),new WeakReference<>(c.t),new WeakReference<>(c.i),l.getGameTime()+25));c.joined=true;
        }else if(!ev.loadedFromDisk()&&!ProjectileSpells.marked(p)){STOCK.put(a,l.getGameTime());if(p.getClass().getName().equals("io.github.manasmods.tensura.entity.projectile.magic.PoisonBallProjectile"))NATIVE_SPIT.put(a,l.getGameTime());}
    }
    static boolean flight(Entity p){return p instanceof WaterBallProjectile&&p.getPersistentData().getBoolean(LEASE);}
    public static boolean validFlight(Entity p){if(!flight(p))return true;var f=FLIGHTS.get(p);var t=f==null?null:f.t.get();return t!=null&&allow(p,t);}
    static boolean allow(Entity p,Entity tgt){var f=FLIGHTS.get(p);if(f==null||!(p instanceof Projectile orb)||!(orb.getOwner() instanceof Mob a)||a!=f.a.get()||p.level().getGameTime()>f.until)return false;
        var t=f.t.get();var i=f.i.get();if(t==null||i==null||!link(a,t,i)||a.distanceToSqr(t)>196)return false;
        return tgt==t||!(tgt instanceof LivingEntity)&&tgt.getClass().getName().equals("io.github.manasmods.tensura.entity.magic.barrier.BarrierPart");}
    private WaterOrb(){}
}
