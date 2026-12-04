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
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.lang.reflect.Method;
import java.util.*;

@EventBusSubscriber(modid="aci_fixture")
public final class NightmaresRampartsFixture {
    static final boolean ACTIVE="nightmares-ramparts".equals(System.getProperty("aci.scenario"));
    private static final String[] ELEMENTS={"blood","crystal","gold","ice","sand","shadow","steel","wood"};
    private record Trial(Mob caster,Mob opponent,ManasSkillInstance spell){}
    private record Shot(Arrow arrow,int fired){}
    private static final Map<Mob,Mob> TARGETS=new IdentityHashMap<>();
    private static final Map<Mob,Integer> PRESSES=new IdentityHashMap<>();
    private static final List<Trial> variants=new ArrayList<>();
    private static final Map<Trial,Shot> shots=new IdentityHashMap<>();
    private static final Set<Trial> blocked=Collections.newSetFromMap(new IdentityHashMap<>());
    private static ServerLevel level;
    private static Method caster,center,normal,nativeStart;
    private static List<?> walls;
    private static Trial manual,competing,melee;
    private static Shot ownerless,unrelated,manualShot,expiredShot;
    private static Mob bystander;
    private static Vec3 bystanderPos;
    private static Object competingWall,retired;
    private static int start=-1, competingReady=-1;
    private static boolean protectedOthers,teamInvalid,done;

    @SubscribeEvent public static void setupWorld(ServerStartedEvent e){
        if(!ACTIVE)return;
        level=e.getServer().overworld();level.setDayTime(18000);
        for(int x=0;x<=12;x++)level.setChunkForced(x,0,true);
        SkillEvents.ACTIVATE_SKILL.register((skill,caster,key,mode)->{
            if(caster instanceof Mob m&&TARGETS.containsKey(m))PRESSES.merge(m,1,Integer::sum);
            return EventResult.pass();
        });
    }

    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void fixTargets(EntityTickEvent.Post e){
        if(!ACTIVE||done||!(e.getEntity() instanceof Mob a)||!TARGETS.containsKey(a))return;
        LivingEntity b=TARGETS.get(a);a.setTarget(b);a.lookAt(Anchor.EYES,b.getEyePosition());
    }

    @SubscribeEvent public static void tick(ServerTickEvent.Post e){
        if(!ACTIVE||level==null||done||e.getServer().getTickCount()<105)return;
        int now=e.getServer().getTickCount();
        try{
            if(start<0){setup(now);return;}
            if(now-start>230)throw new AssertionError("rampart timeout: blocked="+blocked.size()+", other="+protectedOthers+", manual="+(manualShot!=null&&manualShot.arrow.isRemoved())+", invalidated="+teamInvalid+", competing="+competingReady);
            if(now==start+45){
                check(PRESSES.isEmpty()&&walls.isEmpty(),"Ramparts remain off without the Nightmares opt-in");
                Settings.nightmaresMagic=true;startManual();
                var wall=wallFor(manual.caster);
                check(wall!=null,"manual Rampart created its native wall");
                manualShot=fire(wall,null,0,now);
            }
            if(now<=start+45)return;
            for(Trial t:variants){
                var wall=wallFor(t.caster);
                if(wall==null||shots.containsKey(t))continue;
                check(PRESSES.getOrDefault(t.caster,0)==1&&t.spell.onCoolDown(0),
                    "native Rampart released with a cooldown for "+t.spell.getSkillId());
                Vec3 f=(Vec3)normal.invoke(wall);
                check(f.dot(t.opponent.position().subtract(t.caster.position()).normalize())>.9,
                    "wall faces the original ranged opponent");
                shots.put(t,fire(wall,t.opponent,0,now));
                if(t==variants.getFirst()){
                    ownerless=fire(wall,null,-2,now);
                    unrelated=fire(wall,variants.get(1).opponent,2,now);
                    Vec3 c=(Vec3)center.invoke(wall);
                    bystander=spawn(EntityType.COW,c.x+4,c.z+.2,false);
                    bystander.moveTo(c.x+4,c.y+.05,c.z+.2);bystanderPos=bystander.position();
                }
            }
            for(var ent:shots.entrySet())if(!blocked.contains(ent.getKey())&&now>=ent.getValue().fired+4){
                check(ent.getValue().arrow.isRemoved(),"native wall blocked its ranged opponent's arrow");
                blocked.add(ent.getKey());
            }
            if(!protectedOthers&&ownerless!=null&&now>=ownerless.fired+5){
                check(!ownerless.arrow.isRemoved(),"ACI wall leaves ownerless projectiles alone");
                check(!unrelated.arrow.isRemoved(),"ACI wall leaves unrelated projectiles alone");
                check(bystander.position().distanceToSqr(bystanderPos)<.03,"ACI wall does not push living bystanders");
                protectedOthers=true;
            }
            if(protectedOthers&&retired==null){
                var t=variants.getFirst();retired=wallFor(t.caster);
                check(retired!=null,"the tested wall is still active before the alliance change");
                var board=level.getScoreboard();var team=board.addPlayerTeam("aci_rampart_test");
                board.addPlayerToTeam(t.caster.getScoreboardName(),team);
                board.addPlayerToTeam(t.opponent.getScoreboardName(),team);
                expiredShot=fire(retired,t.opponent,-2,now);
            }
            if(expiredShot!=null&&!teamInvalid&&now>=expiredShot.fired+5){
                check(!walls.contains(retired)&&!expiredShot.arrow.isRemoved(),"becoming allied expires the exact ACI wall without deleting the arrow");
                teamInvalid=true;
            }
            if(competingReady<0){
                competingWall=wallFor(competing.caster);
                if(competingWall!=null)competingReady=now;
            }
            if(blocked.size()==8&&teamInvalid&&competingReady>=0&&now>=competingReady+43){
                check(wallFor(competing.caster)==competingWall&&PRESSES.getOrDefault(competing.caster,0)==1,
                    "a second element cannot stack another ACI Rampart during the active wall");
                check(manualShot.arrow.isRemoved(),"manual native wall can still block an ownerless arrow");
                check(PRESSES.getOrDefault(melee.caster,0)==0,"a melee-only opponent does not trigger an ACI Rampart");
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

    private static Shot fire(Object wall,LivingEntity attacker,double side,int now)throws ReflectiveOperationException{
        Vec3 c=(Vec3)center.invoke(wall),n=(Vec3)normal.invoke(wall);
        Vec3 s=new Vec3(n.z,0,-n.x);
        Vec3 born=c.add(n.scale(1.4)).add(s.scale(side)).add(0,1.4,0);
        Arrow a=new Arrow(EntityType.ARROW,level);
        if(attacker!=null)a.setOwner(attacker);
        a.setNoGravity(true);a.moveTo(born.x,born.y,born.z);a.setDeltaMovement(n.scale(-.85));
        if(!level.addFreshEntity(a))throw new AssertionError("fixture arrow spawn failed");
        return new Shot(a,now);
    }

    private static Object wallFor(Mob mob)throws ReflectiveOperationException{
        for(Object wall:walls)if(caster.invoke(wall)==mob)return wall;
        return null;
    }

    private static void setup(int now)throws ReflectiveOperationException{
        Settings.interval=10;Settings.nightmaresMagic=false;
        var type=Class.forName(NightmaresGeysers.FORMS);
        var f=type.getDeclaredField("RAMPARTS");f.setAccessible(true);walls=(List<?>)f.get(null);
        var rec=Class.forName(NightmaresGeysers.FORMS+"$Rampart");
        caster=rec.getDeclaredMethod("caster");caster.setAccessible(true);
        center=rec.getDeclaredMethod("center");center.setAccessible(true);
        normal=rec.getDeclaredMethod("normal");normal.setAccessible(true);
        var cfg=type.getDeclaredMethod("cfg");cfg.setAccessible(true);
        var c=cfg.invoke(null);var section=c.getClass().getField("Rampart").get(c);
        section.getClass().getField("durationTicks").setInt(section,100);
        var element=Class.forName("com.github.hvnbael.trnightmare.ability.magic.maker.MakeElement");
        nativeStart=type.getMethod("startRampart",ServerLevel.class,LivingEntity.class,element);
        for(int i=0;i<ELEMENTS.length;i++)variants.add(trial(4.5+i*16,ELEMENTS[i],true,true));
        competing=trial(134.5,"ice",true,true);learn(competing.caster,"sand");
        manual=trial(151.5,"wood",false,true);
        melee=trial(169.5,"steel",true,false);
        start=now;
    }

    @SuppressWarnings({"unchecked","rawtypes"})
    private static void startManual()throws ReflectiveOperationException{
        var element=Class.forName("com.github.hvnbael.trnightmare.ability.magic.maker.MakeElement");
        manual.caster.lookAt(Anchor.EYES,manual.opponent.getEyePosition());
        check((boolean)nativeStart.invoke(null,level,manual.caster,Enum.valueOf((Class)element,"WOOD")),
            "native manual Rampart activated");
    }

    private static Trial trial(double x,String element,boolean automated,boolean ranged){
        for(int z=3;z<=12;z++)for(int i=-3;i<=3;i++)level.setBlockAndUpdate(new BlockPos((int)x+i,99,z),Blocks.STONE.defaultBlockState());
        var mob=spawn(EntityType.ZOMBIE,x,3.5,automated);
        var enemy=spawn(ranged?EntityType.SKELETON:EntityType.COW,x,11.5,false);
        if(automated)TARGETS.put(mob,enemy);
        return new Trial(mob,enemy,learn(mob,element));
    }

    private static ManasSkillInstance learn(Mob c,String element){
        var id=ResourceLocation.parse("trnightmare:"+element+"_make_rampart");
        var skill=Objects.requireNonNull(SkillAPI.getSkillRegistry().get(id)).createDefaultInstance();
        skill.setMastery(skill.getMaxMastery());SkillAPI.getSkillsFrom(c).updateSkill(skill,true);
        check(AciApi.supportedModes(skill).equals(List.of(0)),"audited defensive mode available for "+id);
        return skill;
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

    private static void check(boolean b,String text){
        if(!b)throw new AssertionError(text);
        System.out.println("ACI-PASS "+text);
    }
}
