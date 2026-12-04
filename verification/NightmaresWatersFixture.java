package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import java.lang.reflect.Field;
import java.util.List;
import java.util.Objects;

@EventBusSubscriber(modid="aci_fixture")
public final class NightmaresWatersFixture {
    static final boolean ACTIVE="nightmares-waters".equals(System.getProperty("aci.scenario"));
    private static final ResourceLocation ID=ResourceLocation.parse("trnightmare:healing_waters");
    private static ServerLevel level;
    private static Mob helper,owner,neutral,self,ally,bounded;
    private static List<?> preset;
    private static Field radius,rate;
    private static Object config;
    private static double startingEnergy;
    private static float ownerAfterMove,neutralStart;
    private static int start=-1,switched=-1,began=-1,peak;
    private static boolean done,selfPassed,capPassed;

    @SubscribeEvent
    public static void start(ServerStartedEvent event){
        if(!ACTIVE)return;
        level=event.getServer().overworld();
        level.setDayTime(18000);
        for(int x=0;x<=4;x++)for(int z=0;z<=1;z++)level.setChunkForced(x,z,true);
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event){
        if(!ACTIVE||done||level==null||event.getServer().getTickCount()<100)return;
        try{
            int t=event.getServer().getTickCount();
            if(start<0){setup(t);return;}
            if(t-start>320)throw new AssertionError("waters timeout: owner="+owner.getHealth()
                +", self="+self.getHealth()+", ally="+ally.getHealth()+", bounded="+bounded.getHealth()
                +", peak="+peak+", active="+duration(bounded));
            if(t==start+36){
                check(owner.getHealth()==5 && duration(helper)<0,"area heal is off without the Nightmares magic opt-in");
                Settings.nightmaresMagic=true;
                radius.setDouble(config,80);
            }
            if(t==start+72){
                check(owner.getHealth()==5 && duration(helper)<0,"oversized native radius is rejected");
                radius.setDouble(config,12);
                startingEnergy=energy(helper);
            }
            if(t<=start+72)return;
            int d=duration(bounded);
            if(d>=0){
                if(began<0)began=t;
                peak=Math.max(peak,d);
            }else if(began>=0&&!capPassed){
                check(peak==40 && t-began>=40 && bounded.getHealth()>10 && bounded.getHealth()<100,
                    "held channel ends after forty native pulses while still injured");
                capPassed=true;
            }
            if(!selfPassed&&self.getHealth()>10&&ally.getHealth()>5){
                check(neutral.getHealth()==neutralStart,"native area pulses heal self and native allies but not a neutral mob");
                selfPassed=true;
            }
            if(switched<0&&owner.getHealth()>=12&&duration(helper)>=4){
                check(energy(helper)<startingEnergy, "injured owner benefited and native healing consumed magicules");
                check(neutral.getHealth()==neutralStart,"healthy caster leaves an injured neutral spectator unhealed");
                ownerAfterMove=owner.getHealth();
                owner.setPos(3.5,100,25.5);
                switched=t;
            }
            if(switched>=0&&t>=switched+6&&selfPassed&&capPassed){
                check(owner.getHealth()==ownerAfterMove&&duration(helper)<0,"owner leaving the native radius cancels the channel");
                check(preset.equals(TensuraStorages.getAbilityFrom(helper).getAbilitySlots()),"channel cancellation restores the native preset");
                done=true;
                System.out.println("ACI-FIXTURE-DONE");
            }
        }catch(ReflectiveOperationException|RuntimeException|LinkageError|AssertionError error){
            done=true;
            System.err.println("ACI-FIXTURE-FAIL "+error);
            error.printStackTrace();
        }
    }

    private static void setup(int t)throws ReflectiveOperationException{
        Settings.interval=10;
        Settings.nightmaresMagic=false;
        helper=spawn(EntityType.ZOMBIE,3.5,3.5,true,100);
        owner=spawn(EntityType.COW,3.5,8.5,false,5);
        neutral=spawn(EntityType.COW,6.5,7.5,false,1);
        neutralStart=neutral.getHealth();
        self=spawn(EntityType.ZOMBIE,33.5,3.5,true,10);
        ally=spawn(EntityType.COW,36.5,5.5,false,5);
        bounded=spawn(EntityType.ZOMBIE,63.5,3.5,true,10);
        team("aci_waters_owner",helper,owner);
        team("aci_waters_self",self,ally);
        TensuraStorages.getExistenceFrom(helper).setPermanentOwner(owner.getUUID());
        for(var caster:List.of(helper,self,bounded)){
            var skill=Objects.requireNonNull(SkillAPI.getSkillRegistry().get(ID));
            var i=skill.createDefaultInstance();
            i.setMastery(i.getMaxMastery());
            SkillAPI.getSkillsFrom(caster).updateSkill(i,true);
            check(AciApi.supportedModes(i).equals(List.of(0)),"Healing Waters recognized on the live mob skill");
        }
        preset=List.copyOf(TensuraStorages.getAbilityFrom(helper).getAbilitySlots());
        var method=Class.forName("com.github.hvnbael.trnightmare.ability.magic.water.HealingWatersMagic").getDeclaredMethod("cfg");
        if(!method.trySetAccessible())throw new AssertionError("fixture config unavailable");
        config=method.invoke(null);
        radius=config.getClass().getField("spellRadius");
        rate=config.getClass().getField("maxHealthPerSecond");
        // Use a deliberately slow native pulse to make the channel cap and cancellation observable.
        rate.setDouble(config,20);
        start=t;
    }
    private static int duration(Mob mob){
        return SkillAPI.getSkillsFrom(mob).getHeldSkills().stream().mapToInt(s->s.getDuration()).max().orElse(-1);
    }
    private static double energy(Mob mob){return TensuraStorages.getExistenceFrom(mob).getMagicule();}
    private static void team(String name,Mob first,Mob second){
        var board=level.getScoreboard();
        var team=board.addPlayerTeam(name);
        board.addPlayerToTeam(first.getScoreboardName(),team);
        board.addPlayerToTeam(second.getScoreboardName(),team);
    }
    private static Mob spawn(EntityType<? extends Mob> type,double x,double z,boolean active,float hp){
        var mob=Objects.requireNonNull(type.create(level));
        mob.moveTo(x,100,z);mob.setNoGravity(true);mob.setNoAi(!active);mob.setPersistenceRequired();
        mob.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
        mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);
        mob.getAttribute(TensuraAttributes.MAX_MAGICULE).setBaseValue(100_000);
        mob.setHealth(hp);
        if(!level.addFreshEntity(mob))throw new AssertionError("fixture spawn rejected");
        TensuraStorages.getExistenceFrom(mob).setMagicule(90_000);
        return mob;
    }
    private static void check(boolean ok,String name){
        if(!ok)throw new AssertionError(name);
        System.out.println("ACI-PASS "+name);
    }
}
