package dev.tensura.aci;

import dev.architectury.event.EventResult;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.manascore.skill.api.SkillEvents;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.lang.reflect.Method;
import java.util.*;

@EventBusSubscriber(modid="aci_fixture")
public final class NightmaresFloorsFixture {
    static final boolean DAMAGING="nightmares-floor-damage".equals(System.getProperty("aci.scenario"));
    static final boolean ACTIVE=DAMAGING||"nightmares-floors".equals(System.getProperty("aci.scenario"));
    private static final String[] ELEMENTS={"blood","crystal","gold","ice","sand","shadow","steel","wood"};
    private record Test(Mob caster,Mob target,ManasSkillInstance skill){}
    private static final List<Test> variants=new ArrayList<>();
    private static final Map<Mob,Mob> targets=new IdentityHashMap<>();
    private static final Map<Mob,Integer> presses=new IdentityHashMap<>();
    private static Test switching,alliance,manual,dodging,replacing;
    private static Mob other, bystander, manualBystander;
    private static ServerLevel level;
    private static List<?> nativeFloors;
    private static Method floorCaster,floorCenter;
    private static int start=-1, flipped=-1;
    private static boolean turned,allied,dodged,done;
    private static int familyPass;
    private static boolean nativeSlow,manualArea,dodgingChecked,instanceReplaced;
    private static float alliedHealth;
    private static double allianceScore;
    private static final Map<Test,Double> firstScores=new IdentityHashMap<>();
    private static final Set<Test> hit=Collections.newSetFromMap(new IdentityHashMap<>());

    @SubscribeEvent
    public static void start(ServerStartedEvent event){
        if(!ACTIVE)return;
        level=event.getServer().overworld();
        level.setDayTime(18000);
        for(int x=0;x<=10;x++)for(int z=0;z<=1;z++)level.setChunkForced(x,z,true);
        SkillEvents.ACTIVATE_SKILL.register((skill,caster,key,mode)->{
            if(caster instanceof Mob m)presses.merge(m,1,Integer::sum);
            return EventResult.pass();
        });
    }

    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void targets(EntityTickEvent.Post event){
        if(!ACTIVE||done||!(event.getEntity() instanceof Mob actor))return;
        var target=targets.get(actor);
        if(target!=null){
            actor.setTarget(target);
            actor.lookAt(Anchor.EYES,target.getEyePosition());
        }
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event){
        if(!ACTIVE||done||level==null||event.getServer().getTickCount()<105)return;
        try{
            int t=event.getServer().getTickCount();
            if(start<0){setup(t);return;}
            if(t-start>330)throw new AssertionError("family timeout; hits="+familyPass+", switched="+turned
                +", allied="+allied+", manual="+manual.target.getHealth()+", survivor="+switching.target.getHealth()
                +", queued="+nativeFloors.size()+", sample "+Combat.status(variants.getFirst().caster));
            if(t==start+45){
                check(presses.isEmpty()&&nativeFloors.isEmpty(),"Make Floor family does not cast without Nightmares opt-in");
                Settings.nightmaresMagic=true;
                startManual();
            }
            if(t<=start+45)return;
            if(!turned && queued(switching)){
                check(switching.target.getHealth()==switching.target.getMaxHealth(),"the switch case begins without pulse damage");
                targets.put(switching.caster,other);
                turned=true;
            }
            if(!allied && affected(alliance.target)&&score(alliance,alliance.target)>0){
                alliedHealth=alliance.target.getHealth();
                allianceScore=score(alliance,alliance.target);
                alliance.target.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
                alliance.target.setTicksFrozen(0);
                var board=level.getScoreboard();
                var team=board.addPlayerTeam("aci_lance_fixture");
                board.addPlayerToTeam(alliance.caster.getScoreboardName(),team);
                board.addPlayerToTeam(alliance.target.getScoreboardName(),team);
                allied=true;flipped=t;
            }
            if(!dodged && queued(dodging)){
                // Move immediately after creation. The native field stays centered at release.
                dodging.target.moveTo(160.5,100,24.5);
                dodged=true;
            }
            if(!instanceReplaced&&queued(replacing)){
                var replacement=replacing.skill.getSkill().createDefaultInstance();
                replacement.setCoolDown(3600,0);
                var store=SkillAPI.getSkillsFrom(replacing.caster);
                store.updateSkill(replacement,true);
                check(store.getSkill(replacing.skill.getSkillId()).orElse(null)==replacement,
                    "fixture replaced the learned instance of an already placed floor");
                instanceReplaced=true;
            }
            if(affected(manualBystander))manualArea=true;
            if(dodged && !nativeFloors.isEmpty() && affected(dodging.target))dodgingChecked=true;
            if(allied && t>flipped)checkQuiet(!alliance.target.hasEffect(MobEffects.MOVEMENT_SLOWDOWN)&&alliance.target.getHealth()==alliedHealth,"new ally must not receive another pulse");
            if(instanceReplaced)checkQuiet(!affected(replacing.target)&&score(replacing,replacing.target)==0,"old learned instance had a late impact after replacement");
            checkQuiet(!bystander.hasEffect(MobEffects.MOVEMENT_SLOWDOWN)&&bystander.getTicksFrozen()==0,"bystander must not receive field effects");
            for(var v:variants){
                if(v.skill.getSkillId().getPath().equals("ice_make_floor")&&v.target.hasEffect(MobEffects.MOVEMENT_SLOWDOWN))
                    nativeSlow=true;
                if(!hit.contains(v)&&affected(v.target)&&score(v,v.target)>0){
                    hit.add(v);familyPass++;firstScores.put(v,score(v,v.target));
                    check(presses.getOrDefault(v.caster,0)==1,(DAMAGING?"native pulse damage":"native control")+" and positive target history from "+v.skill.getSkillId());
                }
            }
            if(familyPass==8&&turned&&allied&&dodged&&instanceReplaced&&t>=flipped+48&&manualArea
                &&score(switching,switching.target)>0&&nativeFloors.isEmpty()){
                check(other.getHealth()==other.getMaxHealth()&&score(switching,other)==0&&!other.hasEffect(MobEffects.MOVEMENT_SLOWDOWN),
                    "a replacement target inside the field is not affected or credited");
                check(bystander.getHealth()==bystander.getMaxHealth()&&!bystander.hasEffect(MobEffects.MOVEMENT_SLOWDOWN)&&bystander.getTicksFrozen()==0,
                    "bystander in the ice field receives no effects");
                check(!dodgingChecked&&dodging.target.getHealth()==dodging.target.getMaxHealth()&&score(dodging,dodging.target)==0,
                    "the original target can leave the fixed field before its first pulse");
                check(score(alliance,alliance.target)==allianceScore&&!alliance.target.hasEffect(MobEffects.MOVEMENT_SLOWDOWN),
                    "alliance change prevents every later pulse");
                if(!DAMAGING)check(nativeSlow,"the Ice Make Floor applies native control to its enemy");
                check(!affected(replacing.target)&&score(replacing,replacing.target)==0,"a replaced learned instance cannot apply later effects or accrue history");
                for(var v:variants)checkQuiet(score(v,v.target)==firstScores.get(v),"pulse inflated history for "+v.skill.getSkillId()+": "+firstScores.get(v)+" -> "+score(v,v.target));
                check(true,"continued native pulses never increase the per-field history more than once");
                var blood=variants.getFirst();
                if(DAMAGING)check(blood.target.getHealth()<blood.target.getMaxHealth()&&score(blood,blood.target)>0&&!blood.target.hasEffect(MobEffects.MOVEMENT_SLOWDOWN),
                    "configured native pulse damage records history even with slowness disabled");
                else check(blood.target.getHealth()==blood.target.getMaxHealth()&&score(blood,blood.target)>0,
                    "zero pulse damage still records confirmed control");
                check(presses.getOrDefault(manual.caster,0)==0&&score(manual,manual.target)==0,
                    "manual native casts keep multi-target control with no ACI history");
                var registry=SkillAPI.getSkillRegistry();
                var ids=new ArrayList<>(registry.getIds());
                ids.sort(Comparator.comparing(ResourceLocation::toString));
                for(var id:ids){
                    var type=registry.get(id);var row=AbilityCoverage.of(type.createDefaultInstance());
                    System.out.printf("ACI-COVERAGE %s\t%s\t%d\t%s\t%s%n",id,type.getClass().getName(),
                        row.declaredModes(),row.nativeModes(),row.category());
                }
                done=true;System.out.println("ACI-FIXTURE-DONE");
            }
        }catch(ReflectiveOperationException|RuntimeException|LinkageError|AssertionError error){
            done=true;System.err.println("ACI-FIXTURE-FAIL "+error);error.printStackTrace();
        }
    }

    private static boolean affected(Mob target){
        return DAMAGING?target.getHealth()<target.getMaxHealth():target.hasEffect(MobEffects.MOVEMENT_SLOWDOWN);
    }

    private static boolean queued(Test test)throws ReflectiveOperationException{
        for(Object s:nativeFloors)if(floorCaster.invoke(s)==test.caster){
            check(test.target.position().equals(floorCenter.invoke(s)),"native floor anchored to original target at release");
            return true;
        }
        return false;
    }
    private static double score(Test test,Mob target){
        return CombatMemory.read(test.caster,target.getUUID(),test.skill.getSkillId()+"/mode/0");
    }
    private static void setup(int t)throws ReflectiveOperationException{
        Settings.interval=10;
        Settings.nightmaresMagic=false;
        Class<?> maker=Class.forName(NightmaresLances.MAKER);
        var shots=maker.getDeclaredField("FLOORS");
        shots.setAccessible(true);
        nativeFloors=(List<?>)shots.get(null);
        Class<?> shot=Class.forName(NightmaresLances.MAKER+"$Floor");
        floorCaster=shot.getDeclaredMethod("caster");floorCaster.setAccessible(true);
        floorCenter=shot.getDeclaredMethod("center");floorCenter.setAccessible(true);
        var cfg=maker.getDeclaredMethod("cfg");cfg.setAccessible(true);
        var config=cfg.invoke(null);
        var floor=config.getClass().getField("Floor").get(config);
        floor.getClass().getField("durationTicks").setInt(floor,70);
        if(DAMAGING){
            floor.getClass().getField("slownessAmplifier").setInt(floor,-1);
            floor.getClass().getField("pulseDamage").setFloat(floor,20f);
        }
        var ice=config.getClass().getField("IceMake").get(config);
        ice.getClass().getField("slownessTicks").setInt(ice,120);
        for(int i=0;i<ELEMENTS.length;i++)variants.add(pair(5.5+14*i,ELEMENTS[i],true));
        switching=pair(117.5,"steel",true);
        other=spawn(EntityType.COW,119.5,11.5,false);
        alliance=pair(131.5,"ice",true);
        manual=pair(145.5,"wood",false);
        dodging=pair(160.5,"blood",true);
        replacing=pair(168.5,"gold",true);
        bystander=spawn(EntityType.COW,49.5,11.5,false);
        manualBystander=spawn(EntityType.COW,147.5,11.5,false);
        start=t;
    }
    @SuppressWarnings({"unchecked","rawtypes"})
    private static void startManual()throws ReflectiveOperationException{
        Class<?> element=Class.forName("com.github.hvnbael.trnightmare.ability.magic.maker.MakeElement");
        var method=Class.forName(NightmaresLances.MAKER).getMethod("startFloor",ServerLevel.class,LivingEntity.class,
            element,DamageSource.class,Vec3.class,int.class);
        manual.caster.lookAt(Anchor.EYES,manual.target.getEyePosition());
        method.invoke(null,level,manual.caster,Enum.valueOf((Class)element,"WOOD"),level.damageSources().mobAttack(manual.caster),manual.target.position(),70);
    }
    private static Test pair(double x,String element,boolean ai){
        var actor=spawn(EntityType.ZOMBIE,x,3.5,ai);
        var target=spawn(EntityType.COW,x,11.5,false);
        var skill=Objects.requireNonNull(SkillAPI.getSkillRegistry().get(ResourceLocation.parse("trnightmare:"+element+"_make_floor")));
        var instance=skill.createDefaultInstance();instance.setMastery(instance.getMaxMastery());
        SkillAPI.getSkillsFrom(actor).updateSkill(instance,true);
        if(ai)targets.put(actor,target);
        check(AciApi.supportedModes(instance).equals(List.of(0)),"audited mode zero available for "+instance.getSkillId());
        return new Test(actor,target,instance);
    }
    private static Mob spawn(EntityType<? extends Mob> type,double x,double z,boolean active){
        var mob=Objects.requireNonNull(type.create(level));
        mob.moveTo(x,100,z);mob.setNoGravity(true);mob.setNoAi(!active);mob.setPersistenceRequired();
        mob.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
        mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);mob.setHealth(mob.getMaxHealth());
        mob.getAttribute(TensuraAttributes.MAX_MAGICULE).setBaseValue(1_000_000);
        if(!level.addFreshEntity(mob))throw new AssertionError("fixture spawn rejected");
        TensuraStorages.getExistenceFrom(mob).setMagicule(500_000);
        return mob;
    }
    private static void checkQuiet(boolean ok,String name){if(!ok)throw new AssertionError(name);}
    private static void check(boolean ok,String name){
        if(!ok)throw new AssertionError(name);
        System.out.println("ACI-PASS "+name);
    }
}
