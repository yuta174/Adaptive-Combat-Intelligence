package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.magic.Element;
import io.github.manasmods.tensura.ability.magic.spiritual.SpiritualMagic.SpiritLevel;
import io.github.manasmods.tensura.entity.projectile.magic.LightningLanceProjectile;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.phys.Vec3;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = "aci_fixture")
public final class KijinFixture {
    static final boolean ACTIVE = "kijin".equals(System.getProperty("aci.scenario"));
    private static final ResourceLocation LANCE=ResourceLocation.parse("tensura:lightning_lance");
    private static final ResourceLocation HEAL=ResourceLocation.parse("tensura:healer");
    private static ServerLevel level;
    private static Mob kijin, wild, ogre, goblin, target, wildTarget, owner;
    private static ManasSkillInstance lance, wildLance, ogreHeal, goblinHeal;
    private static int phase, start, marked, wildMarked;
    private static boolean done, ogreCooled, goblinCooled;

    @SubscribeEvent
    public static void start(ServerStartedEvent event) {
        if (!ACTIVE) return;
        level=event.getServer().overworld();
        for (int x=0; x<4; x++) level.setChunkForced(x, 0, true);
        level.setDayTime(18000);
    }

    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void target(EntityTickEvent.Post event) {
        if (!ACTIVE || done) return;
        if (kijin != null && event.getEntity()==kijin) fixAim(kijin,target,5);
        if (wild != null && event.getEntity()==wild) fixAim(wild,wildTarget,21);
    }


    private static void fixAim(Mob actor, Mob foe, double x) {
        actor.setPos(x+.5,100,4.5);
        actor.setDeltaMovement(Vec3.ZERO);
        if (foe == null) return;
        foe.setPos(x+.5,100,12.5);
        foe.setDeltaMovement(Vec3.ZERO);
        actor.setTarget(foe);
        actor.lookAt(Anchor.EYES,foe.getEyePosition());
    }

    @SubscribeEvent
    public static void projectile(EntityJoinLevelEvent event){
        if(ACTIVE && !done && event.getEntity() instanceof LightningLanceProjectile shot
            && ProjectileSpells.marked(shot)){
            if(shot.getOwner()==kijin) marked++;
            if(shot.getOwner()==wild) wildMarked++;
        }
    }

    @SubscribeEvent
    public static void death(LivingDeathEvent event) {
        if (ACTIVE && !done && (event.getEntity()==kijin || event.getEntity()==ogre || event.getEntity()==target))
            System.out.println("ACI-KIJIN-DEATH "+event.getEntity().getType()+" source="+event.getSource());
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        int now=event.getServer().getTickCount();
        if (!ACTIVE || done || level==null || now<65) return;
        try {
            if (phase==0) {
                start=now;
                kijin=spawn("trnightmare:kijin",5,4);
                wild=spawn("trnightmare:kijin",21,4);
                ogre=spawn("trnightmare:ogre",37,4);
                goblin=spawn("tensura:goblin",53,4);
                target=spawn("minecraft:cow",5,12);
                wildTarget=spawn("minecraft:cow",21,12);
                owner=spawn("minecraft:cow",37,12);
                phase++;
                return;
            }
            if (phase==1 && now-start>=25) {
                check(NightmaresSupport.matched() && Settings.nightmaresSubordinates
                    && NightmaresOgres.matches(kijin)&&NightmaresOgres.matches(ogre),
                    "registered Nightmares Kijin and Ogre match the opt-in exact-version gate");
                check(NightmaresOgres.ownsSkillLane(LANCE)&&NightmaresOgres.ownsSkillLane(HEAL)
                    && !NightmaresOgres.ownsSkillLane(ResourceLocation.parse("tensura:fire_bolt")),
                    "NightmareUtils keeps allowed spells while ACI handles denied spells");
                own(kijin); own(ogre); own(goblin);
                lance=learn(kijin,LANCE); wildLance=learn(wild,LANCE);
                ogreHeal=learn(ogre,HEAL); goblinHeal=learn(goblin,HEAL);
                for (var actor : new Mob[]{kijin,wild,ogre,goblin}) {
                    if (actor != wild) io.github.manasmods.tensura.util.SubordinateHelper.setProtect(actor);
                    for (String fieldName : java.util.List.of("goalSelector","targetSelector")) {
                        var field=Mob.class.getDeclaredField(fieldName);
                        if (!field.trySetAccessible()) throw new IllegalStateException("Fixture cannot isolate "+fieldName);
                        ((GoalSelector)field.get(actor)).removeAllGoals(goal -> true);
                    }
                    actor.setInvulnerable(true);
                    actor.setNoAi(false);
                }
                ogre.setHealth(8); goblin.setHealth(8);
                phase++;
                return;
            }
            if (now-start>340) throw new AssertionError("kijin fixture timeout: "+Combat.status(kijin)
                +" / "+Combat.status(ogre)+" / "+Combat.status(goblin)+" hp="+ogre.getHealth()+"/"+goblin.getHealth()
                +" / lance="+lance.getMastery()+" marked="+marked+" target="+target.getHealth());
            if (phase==2) {
                if ((now-start)%10==0 && now-start<125) {
                    var existence=TensuraStorages.getExistenceFrom(kijin);
                    System.out.println("ACI-KIJIN-TRACE tick="+(now-start)+" hp="+kijin.getHealth()+"/"+ogre.getHealth()
                        +" owner="+Combat.owner(kijin)+" mp="+existence.getMagicule()+" held="+
                        SkillAPI.getSkillsFrom(kijin).getHeldSkills().stream().map(h->""+h.getDuration()).toList()
                        +" target="+(kijin.getTarget()==target)+" line="+kijin.hasLineOfSight(target)+" pos="+kijin.position());
                }
                ogreCooled |= ogreHeal.onCoolDown(0);
                goblinCooled |= goblinHeal.onCoolDown(0);
            }
            if (phase!=2 || now-start<100 || lance.getMastery()<=0
                || CombatMemory.read(kijin,target.getUUID(),LANCE+"/mode/0")<=0
                || !ogreCooled || !goblinCooled) return;
            check(marked>0 && target.getHealth()<target.getMaxHealth(),
                "owned Kijin casts an unslotted zero-mastery Lightning Lance and lands native damage");
            check(ogre.getHealth()>8 && goblin.getHealth()>8,
                "owned Nightmare Ogre and base Tensura Goblin both cast their learned native self-heal");
            check(wildMarked==0 && wildLance.getMastery()==0 && wildTarget.getHealth()==wildTarget.getMaxHealth(),
                "wild Kijin stays outside ACI even when it has the same skill and target");
            check(Combat.owner(kijin).equals(owner.getUUID()) && Combat.owner(wild)==null,
                "ACI leaves ownership unchanged");
            done=true;
            System.out.println("ACI-FIXTURE-DONE");
        } catch(ReflectiveOperationException | RuntimeException | LinkageError | AssertionError error) {
            done=true;
            System.err.println("ACI-FIXTURE-FAIL "+error);
            error.printStackTrace();
        }
    }

    private static void own(Mob actor) {
        TensuraStorages.getExistenceFrom(actor).setPermanentOwner(owner.getUUID());
    }

    private static ManasSkillInstance learn(Mob actor, ResourceLocation id) {
        actor.getAttribute(TensuraAttributes.MAX_MAGICULE).setBaseValue(1_000_000);
        TensuraStorages.getExistenceFrom(actor).setMagicule(500_000);
        var spiritual = actor.getAttribute(TensuraAttributes.MAX_SPIRITUAL_HEALTH);
        if (spiritual != null) {
            spiritual.setBaseValue(5_000);
            TensuraStorages.getExistenceFrom(actor).setSpiritualHealth(5_000);
        }
        TensuraStorages.getSpiritFrom(actor).setSpiritLevel(Element.WIND,SpiritLevel.MEDIUM);
        var skill=SkillAPI.getSkillRegistry().get(id).createDefaultInstance();
        skill.setMastery(0);
        SkillAPI.getSkillsFrom(actor).updateSkill(skill,true);
        check(AciApi.supportedModes(skill).contains(0),"adapter available for "+id+" on "+actor.getType());
        return skill;
    }

    private static Mob spawn(String id, double x, double z) {
        EntityType<?> type=BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse(id));
        var raw=type.create(level);
        if (!(raw instanceof Mob actor)) throw new AssertionError("Missing mob "+id);
        actor.moveTo(x+.5,100,z+.5);
        actor.setNoAi(true);
        actor.setNoGravity(true);
        actor.setPersistenceRequired();
        actor.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
        actor.getAttribute(Attributes.MAX_HEALTH).setBaseValue(500);
        actor.setHealth(actor.getMaxHealth());
        level.addFreshEntity(actor);
        return actor;
    }

    private static void check(boolean condition,String label) {
        if(!condition) throw new AssertionError(label);
        System.out.println("ACI-PASS "+label);
    }
}
