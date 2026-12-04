package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.Projectile;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import java.util.*;

@EventBusSubscriber(modid = "aci_fixture")
public final class EnduranceFixture {
    private static final String SCENARIO = System.getProperty("aci.scenario");
    private static final boolean PACKED = "packed-endurance".equals(SCENARIO);
    private static final boolean CROWD = PACKED || "endurance".equals(SCENARIO);
    private static final boolean BOSS = "siege".equals(SCENARIO);
    static final boolean ACTIVE = CROWD || BOSS;
    private static final int MOB_COUNT = 128, WINDOW = 200, WAVES = 4, COMBAT_TICKS = 1200;
    private static final List<Mob> healers = new ArrayList<>();
    private static final int[] served = new int[MOB_COUNT];
    private static final long[] timings = new long[WINDOW];
    private static final Set<Integer> combatActions = new TreeSet<>(), phases = new TreeSet<>();
    private static ServerLevel level;
    private static long tickStart;
    private static int start = -1, shotCount, lastAction, actionStarts, bossHits, weakActorHeals, defeatedActors;
    private static Mob drago, opponent;
    private static boolean done;
    private static java.lang.reflect.Method action, phase, acting;

    @SubscribeEvent
    public static void start(ServerStartedEvent event) {
        if (!ACTIVE) return;
        level = event.getServer().overworld();
        for (int x=-1;x<=1;x++) for (int z=-1;z<=1;z++) level.setChunkForced(x,z,true);
        level.setDayTime(18000);
        level.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DAYLIGHT).set(false,event.getServer());
    }

    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void pre(ServerTickEvent.Pre event) { if (ACTIVE && !done) tickStart=System.nanoTime(); }

    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void actorTargets(EntityTickEvent.Post event) {
        if (!BOSS || done || opponent == null || drago == null) return;
        if (event.getEntity()==opponent) opponent.setTarget(drago);
        if (event.getEntity()==drago) drago.setTarget(opponent);
    }

    @SubscribeEvent
    public static void shot(EntityJoinLevelEvent event) {
        if (BOSS && !done && opponent != null && event.getEntity() instanceof Projectile shot
                && shot.getOwner()==opponent) shotCount++;
    }

    @SubscribeEvent
    public static void damage(LivingDamageEvent.Post event) {
        if (BOSS && !done && opponent != null && event.getEntity()==opponent
                && event.getSource().getEntity()==drago && event.getNewDamage()>0) bossHits++;
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        if (!ACTIVE || done || level==null || event.getServer().getTickCount()<80) return;
        int tick=event.getServer().getTickCount();
        try {
            if (CROWD) crowd(tick);
            else siege(tick);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError | AssertionError error) {
            done=true;
            System.err.println("ACI-FIXTURE-FAIL "+error);
            error.printStackTrace();
        }
    }

    private static void crowd(int tick) {
        if (start<0) {
            Settings.enabled=false;
            Settings.debug=false;
            Settings.interval=PACKED ? 20 : 10;
            Settings.budget=PACKED ? 32 : 2;
            Settings.uniqueSkills=true;
            for (int i=0;i<MOB_COUNT;i++) {
                var mob=EntityType.ZOMBIE.create(level);
                init(mob,1.5+(i%16)*1.75,1.5+(i/16)*1.75);
                mob.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
                power(mob);
                give(mob,"tensura:healer");
                healers.add(mob);
            }
            start=tick+60;
            return;
        }
        int elapsed=tick-start;
        if (elapsed<0) return;
        int phase=elapsed/(WINDOW+1);
        int step=elapsed%(WINDOW+1);
        if (step==0) {
            Settings.enabled=phase>0;
            for (Mob actor:healers) {
                checkAlive(actor);
                actor.setHealth(8);
                SkillAPI.getSkillsFrom(actor).getSkill(ResourceLocation.parse("tensura:healer")).orElseThrow().setCoolDown(0,0);
            }
            return;
        }
        timings[step-1]=System.nanoTime()-tickStart;
        if (step<WINDOW) return;
        var snapshot=Combat.stats(level);
        long[] sorted=timings.clone();
        Arrays.sort(sorted);
        int n=0;
        for (int i=0;i<healers.size();i++) {
            checkAlive(healers.get(i));
            if (healers.get(i).getHealth()>8) { n++; if (phase>0) served[i]++; }
        }
        System.out.printf(Locale.ROOT,
            "ACI-ENDURANCE wave=%d active=%b healed=%d/%d medianTickMs=%.4f p95TickMs=%.4f p99TickMs=%.4f worstTickMs=%.4f %s%n",
            phase,Settings.enabled,n,MOB_COUNT,sorted[99]/1e6,sorted[189]/1e6,sorted[197]/1e6,sorted[199]/1e6,snapshot.report());
        if (phase==0) check(n==0,"unassisted control crowd did not heal");
        else {
            check(n>=110,"wave "+phase+" served at least 110 of 128 injured mobs within 200 ticks");
            check(snapshot.peakDecisions()<=Settings.budget && (PACKED || snapshot.deferred()>0),
                "wave "+phase+" enforced the "+Settings.budget+"-decision ceiling");
        }
        if (phase==WAVES) {
            int min=Arrays.stream(served).min().orElseThrow();
            check(min>0,"every mob received service across the four consecutive injury waves");
            System.out.printf(Locale.ROOT,"ACI-ENDURANCE waveCount=%d totalHeals=%d minimumHealsPerMob=%d%n",
                WAVES,Arrays.stream(served).sum(),min);
            finish();
        }
    }

    private static void siege(int tick) throws ReflectiveOperationException {
        if (start<0) {
            Settings.debug=true;
            Settings.projectiles=true;
            Settings.bossAssist=false;
            drago=(Mob) BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse("trnightmare:drago_warden")).create(level);
            drago.moveTo(5.5,100,11.5);
            drago.finalizeSpawn(level,level.getCurrentDifficultyAt(drago.blockPosition()),MobSpawnType.COMMAND,null);
            init(drago,5.5,11.5);
            action=drago.getClass().getMethod("action");
            phase=drago.getClass().getMethod("phase");
            acting=drago.getClass().getMethod("acting");
            opponent=spawnOpponent();
            drago.setTarget(opponent);
            opponent.setTarget(drago);
            start=tick;
            check(Combat.status(drago).contains("disabled"),"ACI leaves the wild boss native controller in charge");
            return;
        }
        checkAlive(drago);
        if (opponent.isAlive() && !opponent.isRemoved() && Combat.status(opponent).contains("runtime error")) {
            throw new AssertionError("ACI combat controller disabled itself during the siege");
        }
        if (!opponent.isAlive() || opponent.isRemoved()) {
            if (++defeatedActors>24) throw new AssertionError("Too many combatant defeats");
            System.out.printf("ACI-SIEGE native boss defeated its fixture opponent at tick %d%n",tick-start);
            opponent=spawnOpponent();
            drago.setTarget(opponent);
            opponent.setTarget(drago);
        }
        int age=tick-start, p=(int)phase.invoke(drago), move=(int)action.invoke(drago);
        phases.add(p);
        // Keep the encounter centered when native knockback or teleport would leave the test arena.
        if (opponent.distanceToSqr(drago)>16*16 || opponent.getY()<95 || opponent.getY()>110) {
            opponent.setPos(drago.getX(),drago.getY(),drago.getZ()-7);
            opponent.setDeltaMovement(0,0,0);
        }
        if (opponent.getHealth()<205) {opponent.setHealth(opponent.getMaxHealth());weakActorHeals++;}
        if (move!=0 && move!=lastAction) {actionStarts++;combatActions.add(move);}
        lastAction=move;
        // Cross the native phase thresholds on schedule without invoking or replacing the boss AI.
        if ((age==350 && p==1 || age==750 && p==2) && !(boolean)acting.invoke(drago)) {
            drago.setHealth(drago.getMaxHealth()*.10f);
            TensuraStorages.getExistenceFrom(drago).setMagicule(0);
        }
        if ((age>=350 && age<=500 && p==1 || age>=750 && age<=1025 && p==2)
                && !(boolean)acting.invoke(drago) && drago.getHealth()>.20f*drago.getMaxHealth()) {
            drago.setHealth(drago.getMaxHealth()*.10f);
            TensuraStorages.getExistenceFrom(drago).setMagicule(0);
        }
        if (age%200==0) System.out.printf(Locale.ROOT,
            "ACI-SIEGE tick=%d phase=%d nativeActions=%d kinds=%s bossHits=%d aciProjectiles=%d actorHp=%.1f%n",
            age,p,actionStarts,combatActions,bossHits,shotCount,opponent.getHealth());
        if (age<COMBAT_TICKS) return;
        check(phases.containsAll(List.of(1,2,3)),"all three native Drago phases ran during one continuous encounter");
        check(actionStarts>=5 && combatActions.size()>=2,"native controller started multiple distinct actions during the siege");
        check(bossHits>0,"the native boss inflicted damage on its ACI opponent");
        check(shotCount>=2,"the ACI opponent fired repeated native projectiles at the boss");
        check(!Combat.status(opponent).contains("runtime error"),"ACI opponent remained functional during 1,200 combat ticks");
        System.out.printf("ACI-SIEGE actorHealthResets=%d opponentDefeats=%d phases=%s%n",weakActorHeals,defeatedActors,phases);
        finish();
    }

    private static Mob spawnOpponent() {
        var mob=EntityType.IRON_GOLEM.create(level);
        double angle=(defeatedActors%8)*Math.PI/4;
        init(mob,drago.getX()+Math.sin(angle)*7,drago.getZ()-Math.cos(angle)*7);
        mob.setPos(mob.getX(),drago.getY(),mob.getZ());
        mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1024);
        mob.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
        mob.setHealth(mob.getMaxHealth());
        power(mob);
        give(mob,"tensura:fire_aspectual");
        return mob;
    }

    private static void init(Mob actor,double x,double z) {
        actor.moveTo(x,100,z);
        actor.setNoGravity(true);
        actor.setPersistenceRequired();
        level.addFreshEntity(actor);
    }
    private static void power(Mob actor) {
        actor.getAttribute(TensuraAttributes.MAX_MAGICULE).setBaseValue(1_000_000);
        TensuraStorages.getExistenceFrom(actor).setMagicule(500_000);
    }
    private static void give(Mob actor,String id) {
        var instance=SkillAPI.getSkillRegistry().get(ResourceLocation.parse(id)).createDefaultInstance();
        instance.setMastery(instance.getMaxMastery());
        SkillAPI.getSkillsFrom(actor).updateSkill(instance,true);
    }
    private static void checkAlive(Mob actor) {
        if (!actor.isAlive() || actor.isRemoved()) throw new AssertionError("Unexpected fixture mob removal "+actor.getType());
    }
    private static void check(boolean condition,String message) {
        if (!condition) throw new AssertionError(message);
        System.out.println("ACI-PASS "+message);
    }
    private static void finish() {
        done=true;
        System.out.println("ACI-FIXTURE-DONE");
    }
}
