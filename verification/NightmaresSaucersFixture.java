package dev.tensura.aci;

import dev.architectury.event.EventResult;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.manascore.skill.api.SkillEvents;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.lang.reflect.Method;
import java.lang.reflect.Field;
import net.minecraft.world.phys.Vec3;
import java.util.*;

@EventBusSubscriber(modid="aci_fixture")
public final class NightmaresSaucersFixture {
    static final boolean ACTIVE="nightmares-saucers".equals(System.getProperty("aci.scenario"));
    private static final String[] ELEMENTS={"blood","crystal","gold","ice","sand","shadow","steel","wood"};
    private record Test(Mob caster,Mob target,ManasSkillInstance skill){}
    private static final List<Test> variants=new ArrayList<>();
    private static final Map<Mob,Mob> targets=new IdentityHashMap<>();
    private static final Map<Mob,Integer> presses=new IdentityHashMap<>();
    private static Test switching,alliance,manual,dodging,cover,replacing;
    private static Mob other, bystander, manualBystander;
    private static ServerLevel level;
    private static List<?> nativeSaucers;
    private static Field saucerCaster,saucerStart,saucerEnd;
    private static int start=-1, flipped=-1;
    private static boolean turned,allied,dodged,covered,replaced,done;
    private static int familyPass;
    private static boolean nativeSlow;
    private static final Map<Test,Float> firstHealth=new IdentityHashMap<>();
    private static final Map<Test,Double> firstScores=new IdentityHashMap<>();
    private static final Set<Test> hit=Collections.newSetFromMap(new IdentityHashMap<>());

    @SubscribeEvent
    public static void start(ServerStartedEvent event){
        if(!ACTIVE)return;
        level=event.getServer().overworld();
        level.setDayTime(18000);
        for(int x=0;x<=12;x++)for(int z=0;z<=1;z++)level.setChunkForced(x,z,true);
        SkillEvents.ACTIVATE_SKILL.register((skill,caster,key,mode)->{
            if(caster instanceof Mob m&&targets.containsKey(m))presses.merge(m,1,Integer::sum);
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
                +", queued="+nativeSaucers.size()+", sample "+Combat.status(variants.getFirst().caster));
            if(t==start+45){
                check(presses.isEmpty()&&nativeSaucers.isEmpty(),"Make Saucer family does not cast without Nightmares opt-in");
                Settings.nightmaresMagic=true;
                startManual();
            }
            if(t<=start+45)return;
            if(!turned && queued(switching)){
                check(switching.target.getHealth()==switching.target.getMaxHealth(),"the first switch-case saucer has not landed");
                targets.put(switching.caster,other);
                turned=true;
            }
            if(!allied && queued(alliance)){
                check(alliance.target.getHealth()==alliance.target.getMaxHealth(),"the alliance-case target changes team before impact");
                var board=level.getScoreboard();
                var team=board.addPlayerTeam("aci_lance_fixture");
                board.addPlayerToTeam(alliance.caster.getScoreboardName(),team);
                board.addPlayerToTeam(alliance.target.getScoreboardName(),team);
                allied=true;flipped=t;
            }
            if(!dodged && queued(dodging)){
                dodging.target.moveTo(160.5,140,11.5);
                dodged=true;
            }
            if(!covered && queued(cover)){
                for(int y=100;y<=103;y++)level.setBlockAndUpdate(new BlockPos(176,y,7),Blocks.OBSIDIAN.defaultBlockState());
                check(!cover.caster.hasLineOfSight(cover.target),"cover placed after native Saucer launch");
                covered=true;
            }
            if(!replaced && queued(replacing)){
                var replacement=replacing.skill.getSkill().createDefaultInstance();
                replacement.setCoolDown(3600,0);
                var storage=SkillAPI.getSkillsFrom(replacing.caster);
                storage.updateSkill(replacement,true);
                check(storage.getSkill(replacing.skill.getSkillId()).orElse(null)==replacement,
                    "learned Saucer instance replaced with a native strike already queued");
                replaced=true;
            }
            for(var v:variants){
                if(v.skill.getSkillId().getPath().equals("ice_make_saucer")&&v.target.hasEffect(MobEffects.MOVEMENT_SLOWDOWN))
                    nativeSlow=true;
                if(!hit.contains(v)&&v.target.getHealth()<v.target.getMaxHealth()&&score(v,v.target)>0){
                    hit.add(v);familyPass++;firstHealth.put(v,v.target.getHealth());firstScores.put(v,score(v,v.target));
                    check(presses.getOrDefault(v.caster,0)==1,"native damage and positive target history from "+v.skill.getSkillId());
                }
            }
            if(familyPass==8&&turned&&allied&&dodged&&covered&&replaced&&t>=flipped+24&&manual.target.getHealth()<manual.target.getMaxHealth()
                &&switching.target.getHealth()<switching.target.getMaxHealth()&&score(switching,switching.target)>0&&nativeSaucers.isEmpty()){
                check(other.getHealth()==other.getMaxHealth()&&score(switching,other)==0,
                    "a new enemy in the line of fire is not hit or credited");
                check(bystander.getHealth()==bystander.getMaxHealth()&&bystander.getY()==100
                        &&!bystander.hasEffect(MobEffects.MOVEMENT_SLOWDOWN)&&bystander.getTicksFrozen()==0,
                    "a bystander on the ice saucer firing line gets no damage, slow or freeze");
                check(dodging.target.getHealth()==dodging.target.getMaxHealth()&&score(dodging,dodging.target)==0,
                    "a locked target that moves out of range before impact is unaffected");
                check(cover.target.getHealth()==cover.target.getMaxHealth()&&score(cover,cover.target)==0,
                    "an opaque block placed after launch rejects the queued strike");
                check(replacing.target.getHealth()==replacing.target.getMaxHealth()&&score(replacing,replacing.target)==0,
                    "replacing the learned Saucer rejects the queued strike and history");
                check(manualBystander.getHealth()<manualBystander.getMaxHealth(),
                    "a manual native saucer retains multiple target hits");
                check(nativeSlow,"the unblocked Ice Make Saucer applies its native secondary slow");
                check(alliance.target.getHealth()==alliance.target.getMaxHealth()&&score(alliance,alliance.target)==0
                    &&!alliance.target.hasEffect(MobEffects.MOVEMENT_SLOWDOWN)&&alliance.target.getTicksFrozen()==0,
                    "becoming allied before impact blocks the native hit and all gated effects");
                check(presses.getOrDefault(manual.caster,0)==0&&score(manual,manual.target)==0,
                    "a non-ACI native saucer still hits without ACI history");
                check(variants.stream().anyMatch(v->v.target.getHealth()<firstHealth.get(v)),
                    "at least one target takes a separate native return-leg hit");
                check(variants.stream().allMatch(v->score(v,v.target)==firstScores.get(v)),
                    "native outbound and return contacts award only one observation per cast");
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

    private static boolean queued(Test test)throws ReflectiveOperationException{
        for(Object s:nativeSaucers)if(saucerCaster.get(s)==test.caster){
            Vec3 start=(Vec3)saucerStart.get(s),end=(Vec3)saucerEnd.get(s);
            check(start.z>test.caster.getZ()&&end.z>test.target.getZ()
                &&Math.abs(end.x-test.caster.getX())<1,"the native outbound flight points toward the original target");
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
        Class<?> maker=Class.forName(NightmaresGeysers.FORMS);
        var shots=maker.getDeclaredField("SAUCERS");
        shots.setAccessible(true);
        nativeSaucers=(List<?>)shots.get(null);
        Class<?> shot=Class.forName(NightmaresGeysers.FORMS+"$Saucer");
        saucerCaster=shot.getDeclaredField("caster");saucerCaster.setAccessible(true);
        saucerStart=shot.getDeclaredField("start");saucerStart.setAccessible(true);
        saucerEnd=shot.getDeclaredField("end");saucerEnd.setAccessible(true);
        var cfg=maker.getDeclaredMethod("cfg");cfg.setAccessible(true);
        var config=cfg.invoke(null);
        var saucer=config.getClass().getField("Saucer").get(config);
        saucer.getClass().getField("range").setDouble(saucer,16);
        saucer.getClass().getField("speed").setDouble(saucer,0.5);
        saucer.getClass().getField("radius").setDouble(saucer,1.2);
        saucer.getClass().getField("cooldown").setInt(saucer,600);
        var ice=config.getClass().getField("IceMake").get(config);
        ice.getClass().getField("slownessTicks").setInt(ice,120);
        for(int i=0;i<ELEMENTS.length;i++)variants.add(pair(5.5+14*i,ELEMENTS[i],true));
        switching=pair(117.5,"steel",true);
        other=spawn(EntityType.COW,117.5,15.5,false);
        alliance=pair(131.5,"ice",true);
        manual=pair(145.5,"wood",false);
        dodging=pair(160.5,"blood",true);
        cover=pair(176.5,"shadow",true);
        replacing=pair(190.5,"gold",true);
        bystander=spawn(EntityType.COW,47.5,7.5,false);
        manualBystander=spawn(EntityType.COW,145.5,15.5,false);
        start=t;
    }
    @SuppressWarnings({"unchecked","rawtypes"})
    private static void startManual()throws ReflectiveOperationException{
        Class<?> element=Class.forName("com.github.hvnbael.trnightmare.ability.magic.maker.MakeElement");
        var method=Class.forName(NightmaresGeysers.FORMS).getMethod("startSaucer",ServerLevel.class,LivingEntity.class,
            element,DamageSource.class,float.class);
        manual.caster.lookAt(Anchor.EYES,manual.target.getEyePosition());
        method.invoke(null,level,manual.caster,Enum.valueOf((Class)element,"WOOD"),level.damageSources().mobAttack(manual.caster),45f);
    }
    private static Test pair(double x,String element,boolean ai){
        var actor=spawn(EntityType.ZOMBIE,x,3.5,ai);
        var target=spawn(EntityType.COW,x,11.5,false);
        var skill=Objects.requireNonNull(SkillAPI.getSkillRegistry().get(ResourceLocation.parse("trnightmare:"+element+"_make_saucer")));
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
    private static void check(boolean ok,String name){
        if(!ok)throw new AssertionError(name);
        System.out.println("ACI-PASS "+name);
    }
}
