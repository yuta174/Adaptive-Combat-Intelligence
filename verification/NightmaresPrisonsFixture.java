package dev.tensura.aci;

import dev.architectury.event.EventResult;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.manascore.skill.api.SkillEvents;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.lang.reflect.Method;
import java.util.*;

@EventBusSubscriber(modid="aci_fixture")
public final class NightmaresPrisonsFixture {
    static final boolean ACTIVE="nightmares-prisons".equals(System.getProperty("aci.scenario"));
    private static final String[] ELEMENTS={"blood","crystal","gold","ice","sand","shadow","steel","wood"};
    private record Test(Mob caster,Mob target,ManasSkillInstance skill){}
    private static final Map<Mob,Mob> TARGETS=new IdentityHashMap<>();
    private static final Map<Mob,Integer> PRESSES=new IdentityHashMap<>();
    private static final Set<Mob> CASTERS=Collections.newSetFromMap(new IdentityHashMap<>());
    private static final Set<Test> proven=Collections.newSetFromMap(new IdentityHashMap<>());
    private static final List<Test> variants=new ArrayList<>();
    private static Test teamCase, replaced, manual, competitor;
    private static ServerLevel level;
    private static Method prisoned,nativeStart,recordVictim;
    private static List<?> records;
    private static int start=-1,firstShared=-1;
    private static float sharedHealth;
    private static boolean allied,substituted,moved,recentered,sharedGrace,done;

    @SubscribeEvent public static void start(ServerStartedEvent e){
        if(!ACTIVE)return;
        level=e.getServer().overworld();level.setDayTime(18000);
        for(int x=0;x<=12;x++)level.setChunkForced(x,0,true);
        SkillEvents.ACTIVATE_SKILL.register((skill,caster,key,mode)->{
            if(caster instanceof Mob mob&&CASTERS.contains(mob))PRESSES.merge(mob,1,Integer::sum);
            return EventResult.pass();
        });
    }

    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void aim(EntityTickEvent.Post e){
        if(!ACTIVE||done||!(e.getEntity() instanceof Mob actor)||!CASTERS.contains(actor))return;
        var foe=TARGETS.get(actor);
        actor.setTarget(foe);
        if(foe!=null)actor.lookAt(Anchor.EYES,foe.getEyePosition());
    }

    @SubscribeEvent public static void tick(ServerTickEvent.Post e){
        if(!ACTIVE||level==null||done||e.getServer().getTickCount()<105)return;
        int now=e.getServer().getTickCount();
        try{
            if(start<0){setup(now);return;}
            if(now-start>240)throw new AssertionError("fixture timeout: native="+proven.size()+" team="+allied+" replacement="+substituted+" grace="+sharedGrace+" move="+recentered);
            if(now==start+45){
                check(PRESSES.isEmpty()&&records.isEmpty(),"Make Prison is not activated without the Nightmares opt-in");
                Settings.nightmaresMagic=true;startManual();
                check(isPrisoned(manual.target)&&manual.target.getHealth()<manual.target.getMaxHealth(),"untracked manual prison retains native restraint and damage");
            }
            if(now<=start+45)return;
            for(Test t:variants)if(!proven.contains(t)&&isPrisoned(t.target)){
                check(t.target.getHealth()<t.target.getMaxHealth()&&t.skill.onCoolDown(0)&&score(t)>0,
                    "learned native prison applies control, damage, cooldown and one observation for "+t.skill.getSkillId());
                proven.add(t);
            }
            if(!allied&&isPrisoned(teamCase.target)){
                var board=level.getScoreboard();var team=board.addPlayerTeam("aci_prison_test");
                board.addPlayerToTeam(teamCase.caster.getScoreboardName(),team);
                board.addPlayerToTeam(teamCase.target.getScoreboardName(),team);
                check(!isPrisoned(teamCase.target),"team changes immediately clear the native prison query");
                allied=true;
            }
            if(!substituted&&isPrisoned(replaced.target)){
                var fresh=replaced.skill.getSkill().createDefaultInstance();fresh.setCoolDown(3600,0);
                var storage=SkillAPI.getSkillsFrom(replaced.caster);storage.updateSkill(fresh,true);
                check(storage.getSkill(replaced.skill.getSkillId()).orElse(null)==fresh&&!isPrisoned(replaced.target),
                    "exact learned skill replacement clears the native prison query");
                substituted=true;
            }
            Test first=variants.getFirst();
            if(!moved&&proven.contains(first)){
                first.target.moveTo(first.target.getX()+2,100,11.5);
                moved=true;
            }else if(moved&&!recentered&&Math.abs(first.target.getX()-first.caster.getX())<.7){
                check(isPrisoned(first.target),"the original hostile is repositioned by native restraint");
                recentered=true;
            }
            var shared=variants.get(1);
            if(firstShared<0&&proven.contains(shared)){
                firstShared=now;sharedHealth=shared.target.getHealth();
                TARGETS.remove(shared.caster);
                competitor.caster.moveTo(23.5,100,3.5);
                TARGETS.put(competitor.caster,shared.target);
            }
            if(firstShared>=0&&now==firstShared+70){
                check(!isPrisoned(shared.target)&&shared.target.getHealth()==sharedHealth&&PRESSES.getOrDefault(competitor.caster,0)==0,
                    "the expired target cannot be confined again by another caster during its grace period");
                sharedGrace=true;
            }
            if(proven.size()==8&&allied&&substituted&&recentered&&sharedGrace){
                check(records.stream().noneMatch(r->recordTarget(r)==teamCase.target||recordTarget(r)==replaced.target),
                    "stale native records expire through ordinary cleanup");
                check(PRESSES.getOrDefault(manual.caster,0)==0&&score(manual)==0,"manual casts do not create ACI observations");
                var registry=SkillAPI.getSkillRegistry();var ids=new ArrayList<>(registry.getIds());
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

    private static LivingEntity recordTarget(Object record){
        try{return (LivingEntity)recordVictim.invoke(record);}catch(ReflectiveOperationException ex){throw new IllegalStateException(ex);}
    }
    private static double score(Test t){return CombatMemory.read(t.caster,t.target.getUUID(),t.skill.getSkillId()+"/mode/0");}
    private static boolean isPrisoned(Mob mob)throws ReflectiveOperationException{return (boolean)prisoned.invoke(null,mob);}

    private static void setup(int now)throws ReflectiveOperationException{
        Settings.interval=10;Settings.nightmaresMagic=false;
        var forms=Class.forName(NightmaresGeysers.FORMS);
        var field=forms.getDeclaredField("PRISONS");field.setAccessible(true);records=(List<?>)field.get(null);
        var record=Class.forName(NightmaresGeysers.FORMS+"$Prison");
        recordVictim=record.getDeclaredMethod("target");recordVictim.setAccessible(true);
        prisoned=forms.getMethod("prisoned",LivingEntity.class);
        var element=Class.forName("com.github.hvnbael.trnightmare.ability.magic.maker.MakeElement");
        nativeStart=forms.getMethod("startPrison",ServerLevel.class,LivingEntity.class,element,DamageSource.class,float.class);
        var cfg=forms.getDeclaredMethod("cfg");cfg.setAccessible(true);
        var c=cfg.invoke(null);var p=c.getClass().getField("Prison").get(c);
        p.getClass().getField("durationTicks").setInt(p,32);
        for(int i=0;i<ELEMENTS.length;i++)variants.add(pair(4.5+16*i,ELEMENTS[i],true));
        teamCase=pair(134.5,"ice",true);replaced=pair(150.5,"gold",true);manual=pair(166.5,"wood",false);
        competitor=pair(186.5,"steel",true);
        TARGETS.remove(competitor.caster);
        start=now;
    }

    @SuppressWarnings({"unchecked","rawtypes"})
    private static void startManual()throws ReflectiveOperationException{
        var element=Class.forName("com.github.hvnbael.trnightmare.ability.magic.maker.MakeElement");
        manual.caster.lookAt(Anchor.EYES,manual.target.getEyePosition());
        check((boolean)nativeStart.invoke(null,level,manual.caster,Enum.valueOf((Class)element,"WOOD"),level.damageSources().mobAttack(manual.caster),40f),
            "manual prison cast succeeded");
    }

    private static Test pair(double x,String element,boolean ai){
        for(int z=3;z<=12;z++)for(int i=-2;i<=3;i++)level.setBlockAndUpdate(new BlockPos((int)x+i,99,z),Blocks.STONE.defaultBlockState());
        var a=spawn(EntityType.ZOMBIE,x,3.5,ai);var b=spawn(EntityType.COW,x,11.5,false);
        var type=Objects.requireNonNull(SkillAPI.getSkillRegistry().get(ResourceLocation.parse("trnightmare:"+element+"_make_prison")));
        var skill=type.createDefaultInstance();skill.setMastery(skill.getMaxMastery());
        SkillAPI.getSkillsFrom(a).updateSkill(skill,true);
        check(AciApi.supportedModes(skill).equals(List.of(0)),"audited mode available for "+skill.getSkillId());
        if(ai){CASTERS.add(a);TARGETS.put(a,b);}
        return new Test(a,b,skill);
    }

    private static Mob spawn(EntityType<? extends Mob> type,double x,double z,boolean active){
        var mob=Objects.requireNonNull(type.create(level));
        mob.moveTo(x,100,z);mob.setNoAi(!active);mob.setNoGravity(true);mob.setPersistenceRequired();
        mob.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
        mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);mob.setHealth(mob.getMaxHealth());
        mob.getAttribute(TensuraAttributes.MAX_MAGICULE).setBaseValue(1_000_000);
        if(!level.addFreshEntity(mob))throw new AssertionError("fixture spawn rejected");
        TensuraStorages.getExistenceFrom(mob).setMagicule(500_000);
        return mob;
    }

    private static void check(boolean condition,String message){
        if(!condition)throw new AssertionError(message);
        System.out.println("ACI-PASS "+message);
    }
}
