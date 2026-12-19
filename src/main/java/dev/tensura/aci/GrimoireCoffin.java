package dev.tensura.aci;

import com.github.hvnbael.trnightmare.ability.magic.fire.explosion.ExplosionBlasts;
import com.github.hvnbael.trnightmare.ability.magic.grimoire.Grimoire;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import io.github.manasmods.tensura.util.ObjectSelectionHelper;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Zombie;

/** Native Grimoire emergency self-stasis, never control against a hostile. */
public final class GrimoireCoffin {
    private record Observation(int started,int duration){
        boolean live(int now){return Integer.toUnsignedLong(now-started)<=duration+2L;}
    }
    private static final Map<MinecraftServer,Map<UUID,Observation>> SEALS = new WeakHashMap<>();

    private static final class Install {
        static final boolean EXACT=OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11);
    }
    static boolean enabled(){
        return Settings.enabled && Settings.glacialCoffin && Settings.nightmaresMagic
            && !Settings.legacyNativeAdapters && Install.EXACT;
    }

    static LivingEntity threat(Mob caster){
        if(caster.getClass()!=GoblinEntity.class || !(caster.level() instanceof ServerLevel level)
                || !level.getServer().isSameThread() || caster.getHealth()>caster.getMaxHealth()*.30f
                || level.getNearestPlayer(caster,32)!=null || !NativeOwnership.confirmedUnowned(caster)
                || Grimoire.isThrall(caster)
                || caster.hasEffect(TensuraMobEffects.getReference(TensuraMobEffects.PARALYSIS))
                || caster.hasEffect(TensuraMobEffects.getReference(TensuraMobEffects.SILENCE)))return null;
        var source=caster.getLastDamageSource();
        if(source==null || !source.is(DamageTypes.MOB_ATTACK) || source.getDirectEntity()!=source.getEntity()
                || !(source.getEntity() instanceof Zombie target) || target.getClass()!=Zombie.class
                || caster.getLastHurtByMob()!=target || caster.tickCount-caster.getLastHurtByMobTimestamp()>36
                || caster.getTarget()!=target || target.getTarget()!=caster || target.level()!=level
                || !target.isAlive() || target.isRemoved() || target.isInvulnerable() || target.isBaby()
                || target.isNoAi() || target.isPassenger() || target.isVehicle()
                || !NativeOwnership.confirmedUnowned(target) || Grimoire.isThrall(target)
                || !ExplosionBlasts.enemy(caster,target) || caster.distanceToSqr(target)>49
                || !caster.hasLineOfSight(target) || existing(level.getServer(),caster)!=null)return null;
        return target;
    }

    private static Observation existing(MinecraftServer server,LivingEntity target){
        var observed=SEALS.get(server);
        if(observed==null)return null;
        var entry=observed.get(target.getUUID());
        if(entry!=null && !entry.live(server.getTickCount())){observed.remove(target.getUUID());return null;}
        return entry;
    }

    static boolean aligned(Mob caster,LivingEntity foe,double range){
        return range>0 && foe!=null && nativeSelection(caster,range)==foe;
    }
    private static LivingEntity nativeSelection(Mob caster,double range){
        var seen=ObjectSelectionHelper.getTargetingEntity(caster,range,false);
        // Native branch seals an ally if selected; an enemy selects the caster.
        return seen!=null && ExplosionBlasts.enemy(caster,seen)?seen:null;
    }

    // Called after native seal() across stock and ACI; native entries are never read or modified.
    public static void observe(ServerLevel level,LivingEntity recipient,int duration){
        if(recipient.getClass()!=GoblinEntity.class || !level.getServer().isSameThread()
                || recipient.level()!=level || duration<=0 || !enabled())return;
        var server=level.getServer();
        var observed=SEALS.computeIfAbsent(server,ignored->new HashMap<>());
        int now=server.getTickCount();
        observed.entrySet().removeIf(e->!e.getValue().live(now));
        observed.put(recipient.getUUID(),new Observation(now,duration));
    }

    public static boolean debit(LivingEntity caster,ManasSkillInstance skill,int mode,BooleanSupplier stock){
        var input=Combat.activeCoffin(caster,skill,mode);
        if(input==null)return stock.getAsBoolean();
        if(!current(input) || !aligned(input.actor(),input.foe(),NativeRestraint.COFFIN.range(input.actor(),skill)))
            return true; // Native no-cost/no-cooldown cancellation.
        return stock.getAsBoolean();
    }

    public static LivingEntity selected(LivingEntity caster,ManasSkillInstance skill,int mode,
                                        Supplier<LivingEntity> nativeRay){
        var input=Combat.activeCoffin(caster,skill,mode);
        LivingEntity selected=nativeRay.get();
        if(input!=null && (selected!=input.foe() || !current(input)))
            throw new Combat.InputDeclined(); // Never allow a non-hostile selection to seal somebody else.
        return selected;
    }

    private static boolean current(Combat.CoffinInput input){
        var actor=input.actor();var i=input.skill();var storage=SkillAPI.getSkillsFrom(actor);
        // Deliberately do not re-require pre-debit resources at the effect site.
        return enabled() && input.foe()!=null && threat(actor)==input.foe()
            && !StockCastOwnership.blocksAci(actor) && !actor.isUsingItem() && !actor.isNoAi() && !actor.isSleeping()
            && storage!=null && storage.getSkill(i.getSkillId()).orElse(null)==i && !i.shouldRemove()
            && !i.isTemporarySkill() && NativeRestraint.COFFIN.safeCoffinDuration();
    }

    static boolean release(Mob caster,LivingEntity foe,ManasSkillInstance i,Runnable stock){
        if(!(caster.level() instanceof ServerLevel l)||threat(caster)!=foe || foe==null)return false;
        var server=l.getServer();
        Observation before=existing(server,caster);
        stock.run();
        Observation after=existing(server,caster);
        return after!=null && before!=after && i.onCoolDown(0) && after.started()==server.getTickCount();
    }

    private GrimoireCoffin(){}
}
