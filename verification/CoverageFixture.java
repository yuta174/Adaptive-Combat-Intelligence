package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import java.util.*;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.entity.ai.goal.GoalSelector;

@EventBusSubscriber(modid="aci_fixture")
public final class CoverageFixture {
    static final boolean ACTIVE="coverage".equals(System.getProperty("aci.scenario"));
    private static final String[] BUFFS={"tensura:healthcare","tensura:wind_protection","tensura:antidote"};
    private static final String[] LANCES={"tensura:fire_lance","tensura:thunder_lance"};
    private static final String[] ADDONS={"trnightmare:lesser_angel","trnightmare:lesser_fallen","trnightmare:lesser_phantom",
        "trnightmare:greater_angel","trnightmare:greater_fallen","trnightmare:greater_phantom",
        "trnightmare:arch_angel","trnightmare:arch_fallen","trnightmare:arch_phantom"};
    private static final int END=6+ADDONS.length;
    private static ServerLevel level;
    private static Mob actor, enemy, owner;
    private static ManasSkillInstance instance;
    private static Entity projectile;
    private static int stage, age, added;
    private static boolean done, noTarget, cancelSeen,castSeen;

    @SubscribeEvent
    public static void start(ServerStartedEvent event) {
        if(!ACTIVE)return;
        level=event.getServer().overworld();
        level.setDayTime(18000);
        Settings.expandedBuffs=true;
        Settings.projectiles=true;
        Settings.nightmaresSubordinates=true;
        Settings.uniqueSkills=true;
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void target(EntityTickEvent.Post event) {
        if(ACTIVE&&!done&&actor!=null&&event.getEntity()==actor && stage<END){
            if(stage>=6&&enemy!=null){
                actor.setPos(5.5,100,4.5);
                actor.setDeltaMovement(Vec3.ZERO);
                enemy.setPos(5.5,100,12.5);
                enemy.setDeltaMovement(Vec3.ZERO);
            }
            actor.setTarget(noTarget?null:enemy);
            if(!noTarget&&enemy!=null)actor.lookAt(Anchor.EYES,enemy.getEyePosition());
        }
    }
    @SubscribeEvent
    public static void spawnProjectile(EntityJoinLevelEvent event) {
        if(!ACTIVE||done||actor==null||!(event.getEntity() instanceof Projectile p)||p.getOwner()!=actor)return;
        if(p.getClass().getSimpleName().equals("FireLanceProjectile")
            || p.getClass().getSimpleName().equals("ThunderLanceProjectile")){
            projectile=p;added++;
        }
    }
    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        if(!ACTIVE||done||level==null||event.getServer().getTickCount()<65)return;
        try{
            if(++age>270)throw new AssertionError("Timed out stage "+stage+" added="+added+" target="+(enemy==null?null:enemy.getHealth())
                +" prepare="+(projectile==null?null:projectile.isRemoved()+":"+projectile.noPhysics)
                +" actor="+(actor==null?null:Combat.status(actor)));
            if(actor==null){ setup();return; }
            if(stage<3) {
                boolean effect=switch(stage){
                    case 0 -> actor.hasEffect(Effects.resolve("tensura:HEALTHCARE"));
                    case 1 -> actor.hasEffect(Effects.resolve("tensura:WIND_PROTECTION"));
                    default -> !actor.hasEffect(MobEffects.WEAKNESS);
                };
                if(!effect)return;
                check(actor.getHealth()==actor.getMaxHealth() && enemy.getHealth()==enemy.getMaxHealth(),
                    BUFFS[stage]+" used its native self effect without damaging another entity");
                advance();
            } else if(stage==3) {
                if(projectile!=null&&!cancelSeen){
                    check(projectile.noPhysics && ProjectileSpells.marked(projectile),"Fire Lance preparation creates a guarded native projectile");
                    check(!ProjectileSpells.allow(projectile,enemy),"a prepared lance cannot hit while uncommitted");
                    var reload=new EntityJoinLevelEvent(projectile,level,true);
                    ProjectileSpells.rejectOrphanedPreparation(reload);
                    check(reload.isCanceled(),"an abandoned mid-cast lance is rejected on the disk-load event");
                    noTarget=true;cancelSeen=true;
                } else if(cancelSeen && projectile.isRemoved()
                        && SkillAPI.getSkillsFrom(actor).getHeldSkills().isEmpty()) {
                    check((instance.getTag()==null || instance.getTag().getInt("LanceID")==0)
                        && enemy.getHealth()==enemy.getMaxHealth(),"target loss discards only the prepared projectile and clears its native tag");
                    advance();
                }
            } else if(stage<=5) {
                if(enemy.getHealth()==enemy.getMaxHealth())return;
                check(added==1&&projectile!=null&&ProjectileSpells.marked(projectile),
                    LANCES[stage-4]+" fired exactly one guarded native projectile");
                check(CombatMemory.read(actor,enemy.getUUID(),instance.getSkillId()+"/mode/0")>0,
                    LANCES[stage-4]+" delivered native damage and recorded a positive hit");
                advance();
            } else if(stage<END) {
                castSeen|=SkillAPI.getSkillsFrom(actor).getHeldSkills().stream()
                    .anyMatch(h->h.getSkill()==instance.getSkill()&&h.getMode()==0);
                if(!actor.hasEffect(Effects.resolve("tensura:HEALTHCARE"))||!castSeen)return;
                check(!Combat.status(actor).contains("disabled"),
                    ADDONS[stage-6]+" completes a learned native Healthcare cast when owned");
                advance();
            } else {
                var registry=SkillAPI.getSkillRegistry();
                var ids=new ArrayList<>(registry.getIds());
                ids.sort(Comparator.comparing(ResourceLocation::toString));
                for(var id:ids) {
                    var skill=registry.get(id);
                    try {
                        var row=AbilityCoverage.of(skill.createDefaultInstance());
                        System.out.printf("ACI-COVERAGE %s\t%s\t%d\t%s\t%s%n",id,skill.getClass().getName(),row.declaredModes(),row.nativeModes(),row.category());
                    } catch(RuntimeException|LinkageError error) {
                        System.out.printf("ACI-COVERAGE %s\t%s\t-1\t[]\taudit error: %s%n",id,skill.getClass().getName(),error.getClass().getSimpleName());
                    }
                }
                done=true;
                System.out.println("ACI-FIXTURE-DONE");
            }
        }catch(ReflectiveOperationException|RuntimeException|LinkageError|AssertionError e){
            done=true;System.err.println("ACI-FIXTURE-FAIL "+e);e.printStackTrace();
        }
    }
    private static void setup() throws ReflectiveOperationException {
        if(stage==END)return;
        if(stage<6){
            actor=spawn(EntityType.ZOMBIE.create(level),4.5);
            enemy=spawn(EntityType.COW.create(level),12.5);
            power(actor);
            String id=stage<3?BUFFS[stage]:LANCES[Math.max(0,stage-4)];
            instance=give(actor,id);
            check(AbilityCoverage.of(instance).nativeModes().equals(List.of(0)),id+" advertises only audited mode zero");
            if(stage==2)actor.addEffect(new MobEffectInstance(MobEffects.WEAKNESS,600));
            actor.setNoAi(false);
            actor.setTarget(enemy);
        }else{
            var id=ResourceLocation.parse(ADDONS[stage-6]);
            var kind=BuiltInRegistries.ENTITY_TYPE.get(id);
            actor=spawn((Mob)kind.create(level),4.5);
            owner=spawn(EntityType.COW.create(level),-2.5);
            owner.moveTo(1.5,100,3.5);
            enemy=spawn(EntityType.COW.create(level),12.5);
            enemy.getAttribute(Attributes.MAX_HEALTH).setBaseValue(500);
            enemy.setHealth(500);
            power(actor);
            instance=give(actor,"tensura:healthcare");
            // Keep the real mob, ownership and learned storage, but isolate the cast from unrelated native goal races.
            for(String f:List.of("goalSelector","targetSelector")){
                var field=Mob.class.getDeclaredField(f);
                if(!field.trySetAccessible())throw new IllegalStateException("cannot isolate fixture goal "+f);
                ((GoalSelector)field.get(actor)).removeAllGoals(goal->true);
            }
            check(Combat.status(actor).contains("disabled"),id+" is not enabled for wild mobs");
            TensuraStorages.getExistenceFrom(actor).setPermanentOwner(owner.getUUID());
            Settings.nightmaresSubordinates=false;
            check(Combat.status(actor).contains("disabled"),id+" still requires explicit opt-in even when owned");
            Settings.nightmaresSubordinates=true;
            check(!Combat.status(actor).contains("disabled"),id+" enables only with its owner and opt-in enabled");
            actor.setNoAi(false);
            actor.setTarget(enemy);
        }
    }
    private static Mob spawn(Mob mob,double z){
        if(mob==null)throw new AssertionError("Fixture mob could not be created");
        mob.moveTo(5.5,100,z);
        mob.setNoAi(true);
        mob.setNoGravity(true);
        mob.setPersistenceRequired();
        mob.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
        if(!level.addFreshEntity(mob))throw new AssertionError("Fixture spawn rejected");
        return mob;
    }
    private static void power(Mob mob){
        mob.getAttribute(TensuraAttributes.MAX_MAGICULE).setBaseValue(1_000_000);
        TensuraStorages.getExistenceFrom(mob).setMagicule(500_000);
    }
    private static ManasSkillInstance give(Mob mob,String id){
        var type=SkillAPI.getSkillRegistry().get(ResourceLocation.parse(id));
        if(type==null)throw new AssertionError("Missing ability "+id);
        var s=type.createDefaultInstance();
        s.setMastery(s.getMaxMastery());
        SkillAPI.getSkillsFrom(mob).updateSkill(s,true);
        return s;
    }
    private static void advance(){
        actor.discard();actor=null;
        if(enemy!=null){enemy.discard();enemy=null;}
        if(owner!=null){owner.discard();owner=null;}
        if(projectile!=null)projectile.discard();
        projectile=null;added=0;noTarget=false;cancelSeen=false;castSeen=false;age=0;stage++;
        if(stage==END)actor=spawn(EntityType.COW.create(level),4.5);
    }
    private static void check(boolean ok,String label){
        if(!ok)throw new AssertionError(label);
        System.out.println("ACI-PASS "+label);
    }
}
