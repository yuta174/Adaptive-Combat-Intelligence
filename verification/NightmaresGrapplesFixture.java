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
public final class NightmaresGrapplesFixture {
    static final boolean ACTIVE="nightmares-grapples".equals(System.getProperty("aci.scenario"));
    private static final String[] ELEMENTS={"blood","crystal","gold","ice","sand","shadow","steel","wood"};
    private record Trial(Mob caster,Mob foe,ManasSkillInstance spell){}
    private static final Map<Mob,Mob> targets=new IdentityHashMap<>();
    private static final Map<Mob,Integer> presses=new IdentityHashMap<>();
    private static final Set<Trial> attached=Collections.newSetFromMap(new IdentityHashMap<>());
    private static final Set<Trial> moved=Collections.newSetFromMap(new IdentityHashMap<>());
    private static final List<Trial> trials=new ArrayList<>();
    private static Map<?,?> hooks,fall;
    private static Method grabbed,nativeHook;
    private static Trial wall,gap,friend,manual;
    private static ServerLevel level;
    private static int start=-1,allySince=-1;
    private static boolean allyExpired,manualImpulse,done;

    @SubscribeEvent public static void begin(ServerStartedEvent e){
        if(!ACTIVE)return;
        level=e.getServer().overworld();level.setDayTime(18000);
        for(int x=0;x<=13;x++)level.setChunkForced(x,0,true);
        SkillEvents.ACTIVATE_SKILL.register((skill,e1,key,mode)->{
            if(e1 instanceof Mob m&&targets.containsKey(m))presses.merge(m,1,Integer::sum);
            return EventResult.pass();
        });
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST)public static void target(EntityTickEvent.Post e){
        if(!ACTIVE||done||!(e.getEntity() instanceof Mob m)||!targets.containsKey(m))return;
        var foe=targets.get(m);m.setTarget(foe);m.lookAt(Anchor.EYES,foe.getEyePosition());
    }
    @SubscribeEvent public static void update(ServerTickEvent.Post e){
        if(!ACTIVE||done||level==null||e.getServer().getTickCount()<105)return;
        int t=e.getServer().getTickCount();
        try{
            if(start<0){setup(t);return;}
            if(t-start>190)throw new AssertionError("hook timeout: attached="+attached.size()+", moved="+moved.size()+", sample="+Combat.status(trials.getFirst().caster)+", ally="+allySince);
            if(t==start+45){
                check(presses.isEmpty()&&hooks.isEmpty(),"Grappling Hook requires the Nightmares magic opt-in");
                Settings.nightmaresMagic=true;
                startManual();
                var created=hooks.get(manual.caster.getUUID());
                check(created!=null&&grabbed.invoke(created)==null,"an untracked manual hook still latches its solid block");
            }
            if(t<=start+45)return;
            if(hooks.containsKey(manual.caster.getUUID())&&manual.caster.getDeltaMovement().z>.15)
                manualImpulse=true;
            for(var sample:trials){
                Object state=hooks.get(sample.caster.getUUID());
                if(state!=null&&attached.add(sample)){
                    check(grabbed.invoke(state)==sample.foe&&sample.foe.getHealth()<sample.foe.getMaxHealth(),
                        "the native hook grabbed and dealt damage only to the original target for "+sample.spell.getSkillId());
                    check(presses.getOrDefault(sample.caster,0)==1&&sample.spell.onCoolDown(0),"native activation and cooldown were preserved");
                }
                if(sample.caster.getZ()>5&&attached.contains(sample)&&moved.add(sample))
                    check(sample.caster.getY()>=99.9&&sample.caster.getY()<101,
                        "native pull safely advanced an ordinary caster along its flat route");
            }
            if(allySince<0&&hooks.containsKey(friend.caster.getUUID())){
                var b=level.getScoreboard();var team=b.addPlayerTeam("aci_hook_ally");
                b.addPlayerToTeam(friend.caster.getScoreboardName(),team);b.addPlayerToTeam(friend.foe.getScoreboardName(),team);
                allySince=t;
            }
            if(hooks.containsKey(wall.caster.getUUID())||hooks.containsKey(gap.caster.getUUID()))
                throw new AssertionError("an unsafe route created a native hook");
            if(allySince>=0&&!allyExpired&&t>=allySince+3){
                check(!hooks.containsKey(friend.caster.getUUID()),"an ally change promptly cleans up the exact tracked hook");
                allyExpired=true;
            }
            if(t>=start+110&&moved.size()==8&&allyExpired){
                check(!hooks.containsKey(wall.caster.getUUID())&&wall.foe.getHealth()==wall.foe.getMaxHealth()
                    &&!fall.containsKey(wall.caster.getUUID()),"blocked aim never latches a block or grants ACI fall grace");
                check(!hooks.containsKey(gap.caster.getUUID())&&presses.getOrDefault(gap.caster,0)==0,
                    "a gap under the route prevents starting the pull");
                check(manualImpulse&&manual.caster.getZ()>4.2,"manual block grapple retains native movement");
                var reg=SkillAPI.getSkillRegistry();var ids=new ArrayList<>(reg.getIds());
                ids.sort(Comparator.comparing(ResourceLocation::toString));
                for(var id:ids){
                    var kind=reg.get(id);var row=AbilityCoverage.of(kind.createDefaultInstance());
                    System.out.printf("ACI-COVERAGE %s\t%s\t%d\t%s\t%s%n",id,kind.getClass().getName(),row.declaredModes(),row.nativeModes(),row.category());
                }
                done=true;System.out.println("ACI-FIXTURE-DONE");
            }
        }catch(ReflectiveOperationException|RuntimeException|LinkageError|AssertionError err){
            done=true;System.err.println("ACI-FIXTURE-FAIL "+err);err.printStackTrace();
        }
    }
    private static void setup(int t)throws ReflectiveOperationException{
        Settings.interval=10;Settings.nightmaresMagic=false;
        var forms=Class.forName(NightmaresGeysers.FORMS);
        var h=forms.getDeclaredField("HOOKS");h.setAccessible(true);hooks=(Map<?,?>)h.get(null);
        var f=forms.getDeclaredField("FALL_GRACE");f.setAccessible(true);fall=(Map<?,?>)f.get(null);
        var rec=Class.forName(NightmaresGeysers.FORMS+"$Hook");
        grabbed=rec.getDeclaredMethod("grabbed");grabbed.setAccessible(true);
        var element=Class.forName("com.github.hvnbael.trnightmare.ability.magic.maker.MakeElement");
        nativeHook=forms.getMethod("fireHook",ServerLevel.class,LivingEntity.class,element,DamageSource.class,float.class);
        for(int i=0;i<ELEMENTS.length;i++)trials.add(pair(4.5+16*i,ELEMENTS[i],true,false,false));
        wall=pair(134.5,"ice",true,true,false);gap=pair(151.5,"steel",true,false,true);
        friend=pair(167.5,"gold",true,false,false);manual=pair(183.5,"wood",false,true,false);
        start=t;
    }
    @SuppressWarnings({"unchecked","rawtypes"})
    private static void startManual()throws ReflectiveOperationException{
        var element=Class.forName("com.github.hvnbael.trnightmare.ability.magic.maker.MakeElement");
        manual.caster.setNoAi(false);
        manual.caster.lookAt(Anchor.EYES,manual.foe.getEyePosition());
        check((boolean)nativeHook.invoke(null,level,manual.caster,Enum.valueOf((Class)element,"WOOD"),
                    level.damageSources().mobAttack(manual.caster),22f),"manual hook call succeeded");
    }
    private static Trial pair(double x,String element,boolean automatic,boolean barrier,boolean hole){
        for(int z=1;z<=15;z++)for(int i=-2;i<=2;i++)
            if(!hole||z<6||z>7)level.setBlockAndUpdate(new BlockPos((int)x+i,99,z),Blocks.STONE.defaultBlockState());
        if(barrier)for(int y=100;y<=103;y++)
            level.setBlockAndUpdate(new BlockPos((int)x,y,8),Blocks.STONE.defaultBlockState());
        var caster=spawn(EntityType.ZOMBIE,x,3.5,automatic);var foe=spawn(EntityType.COW,x,11.5,false);
        var id=ResourceLocation.parse("trnightmare:"+element+"_make_grappling_hook");
        var skill=Objects.requireNonNull(SkillAPI.getSkillRegistry().get(id)).createDefaultInstance();
        skill.setMastery(skill.getMaxMastery());SkillAPI.getSkillsFrom(caster).updateSkill(skill,true);
        if(automatic)targets.put(caster,foe);
        check(AciApi.supportedModes(skill).equals(List.of(0)),"exact grappling mode available for "+id);
        return new Trial(caster,foe,skill);
    }
    private static Mob spawn(EntityType<? extends Mob> type,double x,double z,boolean ai){
        var m=Objects.requireNonNull(type.create(level));m.moveTo(x,100,z);m.setNoAi(!ai);m.setPersistenceRequired();
        m.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
        m.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);m.setHealth(m.getMaxHealth());
        m.getAttribute(TensuraAttributes.MAX_MAGICULE).setBaseValue(1_000_000);
        if(!level.addFreshEntity(m))throw new AssertionError("spawn failed");
        TensuraStorages.getExistenceFrom(m).setMagicule(700_000);return m;
    }
    private static void check(boolean ok,String text){if(!ok)throw new AssertionError(text);System.out.println("ACI-PASS "+text);}
}
