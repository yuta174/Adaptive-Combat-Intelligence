package dev.tensura.aci;

import com.github.hvnbael.trnightmare.ability.magic.slayer.*;
import com.github.hvnbael.trnightmare.feature.dragonslayer.ArcaneSlayerElement;
import com.github.hvnbael.trnightmare.registry.NightmareMobEffects;
import dev.tensura.aci.mixin.ScopedSlayerHazardQueue;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import java.util.*;
import java.util.function.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/** Shared school aftermath for genuine native queued Arcane casts. Never author a damage or status instance. */
public final class ScopedSlayerHazards {
    private static final class Exact{
        static final boolean MATCH=VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()
            &&OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11);
    }
    public interface Patch{
        ServerLevel aci$world();Vec3 aci$point();double aci$radius();boolean aci$radiation();UUID aci$caster();
        long aci$until();Lease aci$lease();void aci$lease(Lease f);
    }
    public static final class Lease{
        final SlayerArts.Striker key;final Mob a,t;final ServerLevel w;final long born,until;
        final boolean radiation;final Map<UUID,Object> doses=new HashMap<>();
        final BooleanSupplier guard;
        boolean revoked,fallout;
        Lease(SlayerArts.Striker k,Mob a,Mob t,int bound,BooleanSupplier guard){
            this.guard=guard;
            key=k;this.a=a;this.t=t;w=(ServerLevel)a.level();born=w.getGameTime();until=born+bound;
            radiation=k.element()==ArcaneSlayerElement.NUCLEAR_GOD;
        }
    }
    private static final int MAX_PATCHES=24;
    private static final Map<SlayerArts.Striker,Lease> CASTS=new IdentityHashMap<>();
    private static final ThreadLocal<Lease> CONTEXT=new ThreadLocal<>(),ADDING=new ThreadLocal<>(),AFFLICT=new ThreadLocal<>(),RADIATION=new ThreadLocal<>();
    private static final ThreadLocal<Patch> TICK=new ThreadLocal<>();
    private static final ThreadLocal<Lease> HITTING=new ThreadLocal<>();
    private static final class Refused extends RuntimeException{Refused(){super(null,null,false,false);}}
    private ScopedSlayerHazards(){}
    static boolean configured(){return settings(Settings.scopedSlayerHazards);}
    private static boolean coating(ArcaneSpell spell){return spell==ArcaneSpell.NUCLEAR_GOD_HALF_LIFE||spell==ArcaneSpell.STAR_DEVIL_FISTS;}
    private static boolean mushroom(ArcaneSpell spell){return spell==ArcaneSpell.NUCLEAR_GOD_MUSHROOM_CLOUD;}
    static boolean ownedMushroom(SlayerArts.Striker k){
        return k!=null&&mushroom(k.spell())&&CASTS.containsKey(k);
    }
    static boolean reserveFallout(SlayerArts.Striker k){
        var f=CASTS.get(k);
        if(f==null||!mushroom(k.spell())||!authority(f)||f.fallout||f.w.getGameTime()-f.born!=50)return false;
        f.fallout=true;return true;
    }
    static void cancelFallout(SlayerArts.Striker k){var f=CASTS.get(k);if(f!=null)f.fallout=false;}

    static boolean configured(ArcaneSpell spell){if(ScopedSlayerFireBrand.brand(spell))return Settings.enabled&&Settings.nightmaresMagic&&Exact.MATCH&&ScopedSlayerFireBrand.settings();return settings(lance(spell)?Settings.scopedHazardLances:mushroom(spell)?Settings.scopedMushroomCloud:spell==ArcaneSpell.STAR_DEVIL_RAGE?Settings.scopedStarRageCone:coating(spell)?Settings.scopedHazardCoatings:(spell==ArcaneSpell.NUCLEAR_GOD_CRITICAL_CHARGE||spell==ArcaneSpell.STAR_DEVIL_RUSH)?Settings.scopedHazardRushes:spell==ArcaneSpell.NUCLEAR_GOD_BELLOW?Settings.scopedArcaneBeams:spell==ArcaneSpell.NUCLEAR_GOD_FISSION?Settings.scopedNuclearFission:strike(spell)?Settings.scopedSlayerStrikeMarks:Settings.scopedSlayerHazards);}
    private static boolean lance(ArcaneSpell spell){
        return spell==ArcaneSpell.NUCLEAR_GOD_LANCE||spell==ArcaneSpell.STAR_DEVIL_LANCE||spell==ArcaneSpell.NUCLEAR_GOD_ATOM_SPLITTER;
    }
    private static boolean strike(ArcaneSpell spell){return spell==ArcaneSpell.NUCLEAR_GOD_CHAIN_REACTION||spell==ArcaneSpell.STAR_DEVIL_CONSTELLATION;}
    private static boolean settings(boolean lane){
        if(!lane||!Settings.enabled||!Settings.nightmaresMagic||!Exact.MATCH)return false;
        var cfg=SlayerArts.cfg();if(cfg==null||cfg.Hazards==null||cfg.NuclearTraits==null)return false;
        var c=cfg.Hazards;var n=cfg.NuclearTraits;
        return c.starburnDamage==8&&c.starburnHealthShare==.005&&c.hitPatchRadius==1.8&&c.hitPatchTicks==100
            &&c.burstLingerTicks==200&&c.zoneLingerTicks==100&&c.groundTicks==60&&c.hitSeconds==4
            &&c.maxLevel==3&&c.radiationDamage==6&&c.radiationHealthShare==.006
            &&c.radiationHealCut==.15&&n.meltdownStacks==10&&n.decaySeconds==10&&n.meltdownDamage==160
            &&n.meltdownRadius==4.0&&n.secretArtRangePerMillionEp==4.0&&n.secretArtMaxRange==72.0&&n.spreadStacks==4;
    }
    static boolean known(ArcaneSpell spell){
        return switch(spell){
            case STAR_DEVIL_STARFALL,STAR_DEVIL_SUPERNOVA,NUCLEAR_GOD_FALLOUT,NUCLEAR_GOD_FUSION_STAR,
                 NUCLEAR_GOD_REACTOR_COLLAPSE,NUCLEAR_GOD_CHAIN_REACTION,STAR_DEVIL_CONSTELLATION,NUCLEAR_GOD_FISSION,NUCLEAR_GOD_BELLOW,NUCLEAR_GOD_CRITICAL_CHARGE,STAR_DEVIL_RUSH,NUCLEAR_GOD_HALF_LIFE,STAR_DEVIL_FISTS,STAR_DEVIL_RAGE,NUCLEAR_GOD_MUSHROOM_CLOUD,NUCLEAR_GOD_LANCE,STAR_DEVIL_LANCE,NUCLEAR_GOD_ATOM_SPLITTER,FIRE_GOD_BRAND -> true;
            default -> false;
        };
    }
    static boolean pre(Mob a,LivingEntity t){return pre(a,t,null);}
    static boolean pre(Mob a,LivingEntity t,ArcaneSpell spell){
        if(!configured(spell)||!(t instanceof Mob f)||CASTS.size()>=MAX_PATCHES
            ||t.hasEffect(NightmareMobEffects.RADIATION)||t.hasEffect(NightmareMobEffects.STARBURN)
            ||t.hasEffect(TensuraMobEffects.getReference(TensuraMobEffects.MAGIC_INTERFERENCE))
            ||t.hasEffect(TensuraMobEffects.getReference(TensuraMobEffects.SPATIAL_BLOCKADE))
            ||t.hasEffect(TensuraMobEffects.getReference(TensuraMobEffects.MAGICULE_POISON))
            ||SlayerArts.toggled(a,ArcaneSpell.NUCLEAR_GOD_CRITICAL_MASS))return false;
        for(var p:CASTS.values())if(!p.revoked&&(p.a==a||p.t==f))return false;
        return true;
    }
    static boolean cast(SlayerArts.Striker key,Mob a,Mob t,int castLife,BooleanSupplier stock){
        return cast(key,a,t,castLife,()->true,stock);
    }
    static boolean cast(SlayerArts.Striker key,Mob a,Mob t,int castLife,BooleanSupplier guard,BooleanSupplier stock){
        if(!known(key.spell()))return stock.getAsBoolean();
        if(!configured(key.spell())||CONTEXT.get()!=null||!pre(a,t,key.spell())||castLife<1||castLife>(mushroom(key.spell())?650:coating(key.spell())?300:240))return false;
        var f=new Lease(key,a,t,castLife+405,guard);CASTS.put(key,f);boolean ok=false;
        CONTEXT.set(f);
        try{ok=authority(f)&&stock.getAsBoolean()&&authority(f);return ok;}
        catch(Refused no){return false;}
        finally{CONTEXT.remove();if(!ok)revoke(f);}
    }
    static boolean inlineFission(SlayerArts.Striker key,Mob a,Mob t,BooleanSupplier nativeSlam){
        if(key.spell()!=ArcaneSpell.NUCLEAR_GOD_FISSION||CONTEXT.get()!=null||!pre(a,t,key.spell()))return false;
        var f=new Lease(key,a,t,405,()->true);CASTS.put(key,f);CONTEXT.set(f);
        try{return authority(f)&&nativeSlam.getAsBoolean();}
        catch(Refused no){return false;}
        finally{
            CONTEXT.remove();
            if(!authority(f))revoke(f);
        }
    }
    private static boolean authority(Lease f){
        return !f.revoked&&configured(f.key.spell())&&CASTS.get(f.key)==f&&f.w.getServer().isSameThread()&&f.w.getGameTime()<f.until
            &&f.a.level()==f.w&&f.t.level()==f.w&&f.w.getEntity(f.a.getUUID())==f.a&&f.w.getEntity(f.t.getUUID())==f.t
            &&f.a.isAlive()&&f.t.isAlive()&&f.a.getTarget()==f.t&&f.t.getTarget()==f.a
            &&NativeOwnership.confirmedUnowned(f.a)&&NativeOwnership.confirmedUnowned(f.t)&&NativeOwnership.singleOwnerLane(f.a,f.t,null)
            &&Combat.eligibleBaseDelayedAttack(f.a,f.t)&&!f.t.isInvulnerable()&&!StockCastOwnership.blocksAci(f.a)
            &&!StockCastOwnership.blocksAci(f.t)&&f.w.getNearestPlayer(f.a,48)==null&&f.w.getNearestPlayer(f.t,48)==null
            &&!f.key.instance().shouldRemove()&&!f.key.instance().isSubInstance()&&!f.key.instance().isTemporarySkill()
            &&SkillAPI.getSkillsFrom(f.a)!=null&&SkillAPI.getSkillsFrom(f.a).getSkill(f.key.spell().location()).orElse(null)==f.key.instance()&&f.guard.getAsBoolean();
    }
    private static void with(ThreadLocal<Lease> place,Lease f,Runnable nativeCall){
        var prior=place.get();if(f==null)place.remove();else place.set(f);
        try{nativeCall.run();}finally{if(prior==null)place.remove();else place.set(prior);}
    }
    public static void touch(SlayerArts.Striker k,LivingEntity t,Runnable stock){
        var f=CASTS.get(k);
        if(f!=null&&(f.t!=t||!authority(f)))return;
        with(CONTEXT,f,stock);
    }
    static boolean owns(SlayerArts.Striker k,Mob a,LivingEntity t){var f=CASTS.get(k);return f!=null&&f.a==a&&f.t==t&&authority(f);}
    public static boolean late(SlayerArts.Striker k,LivingEntity t){
        var f=CASTS.get(k);return f==null||f.t==t&&authority(f);
    }
    private static boolean space(Lease f,Vec3 p,double r){
        var b=new AABB(p,p).inflate(r+1,12,r+1);
        return Double.isFinite(r)&&r>0&&r<=16&&Double.isFinite(p.lengthSqr())&&b.minY>=f.w.getMinBuildHeight()
            &&b.maxY<f.w.getMaxBuildHeight()&&f.w.getWorldBorder().isWithinBounds(b)
            &&f.w.hasChunksAt(BlockPos.containing(b.minX,b.minY,b.minZ),BlockPos.containing(b.maxX,b.maxY,b.maxZ));
    }
    private static boolean patchLive(Patch p,Lease f){
        return authority(f)&&p.aci$world()==f.w&&p.aci$radiation()==f.radiation&&f.a.getUUID().equals(p.aci$caster())
            &&p.aci$until()>f.w.getGameTime()&&p.aci$until()<=f.until&&space(f,p.aci$point(),p.aci$radius());
    }
    public static void linger(SlayerArts.Striker k,ServerLevel w,LivingEntity a,ArcaneSlayerElement school,Vec3 p,double size,int life,Runnable stock){
        var f=CASTS.get(k);if(f==null){with(ADDING,null,stock);return;}
        if(!authority(f)||a!=f.a||school!=k.element()||w!=f.w||life<1||life>340&&(!mushroom(k.spell())||!f.fallout||life!=700)||w.getGameTime()+life>f.until
            ||!space(f,p,size))return;
        with(ADDING,f,stock);
    }
    public static void touchLinger(ServerLevel w,LivingEntity a,ArcaneSlayerElement school,Vec3 p,double size,int life,Runnable stock){
        var f=CONTEXT.get();if(f==null){with(ADDING,null,stock);return;}
        linger(f.key,w,a,school,p,size,life,stock);
    }
    public static Iterator<?> compatiblePatches(List<?> nativeRows){
        var f=ADDING.get();
        return nativeRows.stream().filter(o->!(o instanceof Patch p)?f==null:p.aci$lease()==f).iterator();
    }
    public static boolean patchAdd(List<?> q,Object o,BooleanSupplier stock){
        var f=ADDING.get();if(f==null)return stock.getAsBoolean();
        if(q!=ScopedSlayerHazardQueue.aci$hazards()||!(o instanceof Patch b)||b.aci$lease()!=null||!patchLive(b,f)
            ||q.stream().filter(p->p instanceof Patch x&&x.aci$lease()==f).count()>=MAX_PATCHES)throw new Refused();
        b.aci$lease(f);return stock.getAsBoolean();
    }
    public static void tick(List<?> nativeRows,MinecraftServer s,Runnable stock){
        if(TICK.get()!=null)return;
        nativeRows.removeIf(o->o instanceof Patch p&&p.aci$lease()!=null&&p.aci$world().getServer()==s&&!patchLive(p,p.aci$lease()));
        for(var p:new ArrayList<>(CASTS.values()))if(p.w.getServer()==s&&!authority(p)){
            revoke(p);
            if(p.w.getGameTime()>=p.until)CASTS.remove(p.key,p);
        }
        try{stock.run();}finally{TICK.remove();}
    }
    public static Object next(Object o){if(o instanceof Patch p)TICK.set(p);else TICK.remove();return o;}
    public static boolean filter(LivingEntity t){
        var b=TICK.get();var f=b==null?null:b.aci$lease();
        return f==null||f.t==t&&patchLive(b,f);
    }
    public static void patchAfflict(LivingEntity t,LivingEntity a,boolean r,int duration,boolean stack,Runnable stock){
        var b=TICK.get();var f=b==null?null:b.aci$lease();
        if(f!=null&&(t!=f.t||a!=f.a||r!=f.radiation||stack||!patchLive(b,f)))return;
        with(AFFLICT,f,stock);
    }
    public static void touchAfflict(LivingEntity t,LivingEntity a,boolean r,int duration,Runnable stock){
        var f=CONTEXT.get();
        if(f!=null&&(t!=f.t||a!=f.a||r!=f.radiation||!authority(f)))return;
        with(AFFLICT,f,stock);
    }
    public static boolean burnInstall(LivingEntity t,MobEffectInstance e,Entity a,BooleanSupplier stock){
        var f=AFFLICT.get();if(f==null)return stock.getAsBoolean();
        return t==f.t&&a==f.a&&e.is(f.radiation?NightmareMobEffects.RADIATION:NightmareMobEffects.STARBURN)
            &&ScopedNightmareHybridStatus.hazardRefresh(f,t,e,()->authority(f),stock);
    }
    public static boolean effect(LivingEntity t,MobEffectInstance e,BooleanSupplier stock){
        var f=CONTEXT.get();if(f==null)return stock.getAsBoolean();
        if(t!=f.t||!authority(f))return false;
        var k=e.getEffect();
        boolean match=f.radiation?k.equals(TensuraMobEffects.getReference(TensuraMobEffects.MAGICULE_POISON))
            :k.equals(TensuraMobEffects.getReference(TensuraMobEffects.MAGIC_INTERFERENCE))
                ||k.equals(TensuraMobEffects.getReference(TensuraMobEffects.SPATIAL_BLOCKADE));
        return match&&ScopedNightmareHybridStatus.hazardRefresh(f,t,e,()->authority(f),stock);
    }
    public static void dose(SlayerArts.Striker k,LivingEntity t,int add,Runnable stock){
        var f=CASTS.get(k);
        if(f!=null&&(CONTEXT.get()!=f||t!=f.t||!f.radiation||add!=1||!authority(f)
            ||SlayerArts.toggled(f.a,ArcaneSpell.NUCLEAR_GOD_CRITICAL_MASS)))return;
        with(RADIATION,f,stock);
    }
    @SuppressWarnings("unchecked")
    public static Map<UUID,Object> doseMap(Map<UUID,Object> nativeRows){
        var f=RADIATION.get();return f==null?nativeRows:f.doses;
    }
    public static boolean meltdownTarget(LivingEntity t){
        // Pinned native predicate itself excludes the triggering target. No eligible
        // secondary target exists in this original-only lane. Keep native dose and cue.
        return RADIATION.get()==null;
    }
    public static boolean burnTick(LivingEntity t,boolean radiation){
        var i=t.getEffect(radiation?NightmareMobEffects.RADIATION:NightmareMobEffects.STARBURN);
        if(i==null)return true;
        return ScopedNightmareHybridStatus.mayTick(ScopedNightmareHybridStatus.capture(t,i),t);
    }
    public static boolean healing(LivingEntity t){
        var i=t.getEffect(NightmareMobEffects.RADIATION);
        return i==null||ScopedNightmareHybridStatus.mayTick(ScopedNightmareHybridStatus.capture(t,i),t);
    }

    public static void hit(SlayerArts.Striker k,LivingEntity t,Runnable stock){
        var f=CASTS.get(k);if(f!=null&&(f.t!=t||!authority(f)))return;
        with(HITTING,f,stock);
    }
    public static boolean reset(SlayerArts.Striker k,LivingEntity t){return late(k,t)&&ScopedMushroomFallout.late(k,t);}
    static boolean pendingHit(SlayerArts.Striker k,LivingEntity t,BooleanSupplier stock){
        var f=CASTS.get(k);
        if(f==null||!coating(k.spell())||f.t!=t||!authority(f))return false;
        var prior=HITTING.get();
        HITTING.set(f);
        try{return stock.getAsBoolean();}
        finally{if(prior==null)HITTING.remove();else HITTING.set(prior);}
    }
    public static boolean damage(Entity t,DamageSource source){
        var f=HITTING.get();
        if(f==null||source==null||source.getEntity()!=f.a
            ||!(source instanceof io.github.manasmods.tensura.damage.TensuraDamageSource ds)
            ||ds.tensura$getAbilityInstance()!=f.key.instance())return true;
        return t==f.t&&authority(f)&&ScopedMushroomFallout.late(f.key,f.t);
    }
    static boolean route(ManasSkillInstance i){return chargeTicks(i)>0&&i.getSkill() instanceof ArcaneSlayerSpellMagic m&&configured(m.spell());}
    static int chargeTicks(ManasSkillInstance i){
        if(i==null||i.getSkillId()==null||!i.getSkillId().getNamespace().equals("trnightmare"))return -1;
        return switch(i.getSkillId().getPath()){
            case "star_devil_starfall" -> 24;
            case "nuclear_god_fallout" -> 16;
            case "nuclear_god_chain_reaction" -> 16;
            case "fire_god_brand" -> 14;
            case "star_devil_constellation" -> 18;
            case "nuclear_god_fusion_star","star_devil_supernova","nuclear_god_reactor_collapse","nuclear_god_mushroom_cloud" -> 30;
            default -> -1;
        };
    }
    static double fee(ManasSkillInstance i){return switch(i.getSkillId().getPath()){
        case "star_devil_starfall" -> 32000D;
        case "nuclear_god_fallout" -> 16000D;
        case "nuclear_god_chain_reaction" -> 20000D;
        case "fire_god_brand" -> 16000D;
        case "star_devil_constellation" -> 22000D;
        case "nuclear_god_fusion_star" -> 70000D;
        case "star_devil_supernova" -> 110000D;
        case "nuclear_god_reactor_collapse" -> 80000D;
        case "nuclear_god_mushroom_cloud" -> 120000D;
        default -> -1D;
    };}
    static boolean chargeAuthority(Mob a,LivingEntity t,ManasSkillInstance i){
        return route(i)&&(SlayerZones.hazardAuthority(a,t,i)||SlayerBursts.hazardAuthority(a,t,i)||ScopedSlayerStrikeMarks.chargeAuthority(a,t,i));
    }
    static long chargeBit(ManasSkillInstance i){
        return i.getSkill() instanceof ArcaneSlayerSpellMagic m&&known(m.spell())
            ?SlayerForms.chargeBit(m.spell()):Long.MIN_VALUE;
    }
    private static void revoke(Lease f){
        if(!f.revoked){f.revoked=true;f.doses.clear();ScopedNightmareHybridStatus.revoke(f);}
    }
    private static void change(Entity e,Entity next,boolean unload){
        for(var f:new ArrayList<>(CASTS.values()))if(e==f.a&&(unload||next!=f.t)||e==f.t&&(unload||next!=f.a))revoke(f);
    }
    static void target(LivingChangeTargetEvent ev){
        if(!ev.isCanceled()&&ev.getEntity().level() instanceof ServerLevel w&&w.getServer().isSameThread())
            change(ev.getEntity(),ev.getNewAboutToBeSetTarget(),false);
    }
    static void leave(EntityLeaveLevelEvent ev){
        if(ev.getLevel() instanceof ServerLevel w&&w.getServer().isSameThread())change(ev.getEntity(),null,true);
    }
    static void stopped(ServerStoppedEvent ev){
        for(var f:new ArrayList<>(CASTS.values()))if(f.w.getServer()==ev.getServer()){
            f.revoked=true;f.doses.clear();ScopedNightmareHybridStatus.forget(f);CASTS.remove(f.key);
        }
    }
}
