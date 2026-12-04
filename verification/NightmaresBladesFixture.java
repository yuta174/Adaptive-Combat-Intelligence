package dev.tensura.aci;

import dev.architectury.event.EventResult;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.manascore.skill.api.SkillEvents;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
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
import java.util.*;

@EventBusSubscriber(modid="aci_fixture")
public final class NightmaresBladesFixture {
    static final boolean ACTIVE="nightmares-blades".equals(System.getProperty("aci.scenario"));
    private static final String[] ELEMENTS={"blood","crystal","gold","ice","sand","shadow","steel","wood"};
    private record Pair(Mob caster,Mob foe,ManasSkillInstance skill){}
    private static final Map<Mob,Mob> targets=new IdentityHashMap<>();
    private static final Map<Mob,Integer> presses=new IdentityHashMap<>();
    private static final List<Pair> pairs=new ArrayList<>();
    private static Pair competing,substituted,manual;
    private static Mob friend;
    private static ServerLevel level;
    private static Map<?,?> states;
    private static Object originalState;
    private static Method active,bonus;
    private static int start=-1, equippedAt=-1;
    private static boolean noOverwrite,done;

    @SubscribeEvent
    public static void startup(ServerStartedEvent event){
        if(!ACTIVE)return;
        level=event.getServer().overworld();
        level.setDayTime(18000);
        for(int x=0;x<=10;x++)level.setChunkForced(x,0,true);
        SkillEvents.ACTIVATE_SKILL.register((skill,caster,key,mode)->{
            if(caster instanceof Mob actor&&targets.containsKey(actor))presses.merge(actor,1,Integer::sum);
            return EventResult.pass();
        });
    }

    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void keepTarget(EntityTickEvent.Post event){
        if(ACTIVE&&!done&&event.getEntity() instanceof Mob actor&&targets.containsKey(actor))
            actor.setTarget(targets.get(actor));
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post e){
        if(!ACTIVE||level==null||done||e.getServer().getTickCount()<105)return;
        int t=e.getServer().getTickCount();
        try{
            if(start<0){setup(t);return;}
            if(t>start+330)throw new AssertionError("blade timeout; equipped="+equippedAt+", states="+states.size()+", sample="+Combat.status(pairs.getFirst().caster));
            if(t==start+45){
                check(presses.isEmpty()&&pairs.stream().noneMatch(b->states.containsKey(b.caster.getUUID())),"make blades opt-in is required");
                check(nativeBonus(manual,manual.foe)>0,"manual blades are unaffected while the AI opt-in is disabled");
                Settings.nightmaresMagic=true;
            }
            if(t<=start+45)return;
            if(equippedAt<0&&pairs.stream().allMatch(p->states.containsKey(p.caster.getUUID()))
                &&states.containsKey(competing.caster.getUUID())&&states.containsKey(substituted.caster.getUUID())){
                for(Pair pair:pairs){
                    float hp=pair.foe.getHealth();
                    check((boolean)active.invoke(null,pair.caster)&&pair.caster.doHurtTarget(pair.foe)&&hp-pair.foe.getHealth()>8,
                        "learned native blade state adds melee damage for "+pair.skill.getSkillId());
                    check(presses.getOrDefault(pair.caster,0)==1&&pair.skill.onCoolDown(0),
                        "one native cast with normal cooldown for "+pair.skill.getSkillId());
                }
                Pair ice=pairs.get(3);
                check(ice.foe.hasEffect(MobEffects.MOVEMENT_SLOWDOWN),"a hostile hit gets the native Ice Blade secondary");
                float blocked=nativeBonus(ice,friend);
                check(blocked==0&&!friend.hasEffect(MobEffects.MOVEMENT_SLOWDOWN),"an ally receives no ACI Blade bonus or secondary");
                var replacement=substituted.skill.getSkill().createDefaultInstance();
                replacement.setCoolDown(3600,0);
                var storage=SkillAPI.getSkillsFrom(substituted.caster);
                storage.updateSkill(replacement,true);
                check(storage.getSkill(substituted.skill.getSkillId()).orElse(null)==replacement&&nativeBonus(substituted,substituted.foe)==0,
                    "a replaced learned instance cannot keep granting the old blade bonus");
                originalState=states.get(competing.caster.getUUID());
                for(var s:SkillAPI.getSkillsFrom(competing.caster).getLearnedSkills())if(s.onCoolDown(0))s.setCoolDown(3600,0);
                equippedAt=t;
            }
            if(equippedAt<0)return;
            if(!noOverwrite&&t>=equippedAt+40){
                check(states.get(competing.caster.getUUID())==originalState&&presses.getOrDefault(competing.caster,0)==1,
                    "a second available element cannot overwrite existing blades");
                noOverwrite=true;
            }
            if(noOverwrite&&t>=equippedAt+91&&states.get(competing.caster.getUUID())!=null
                &&states.get(competing.caster.getUUID())!=originalState){
                check(presses.getOrDefault(competing.caster,0)==2,"the second known blade variant equips after native expiration");
                var registry=SkillAPI.getSkillRegistry();
                var ids=new ArrayList<>(registry.getIds());
                ids.sort(Comparator.comparing(ResourceLocation::toString));
                for(var id:ids){
                    var type=registry.get(id);var row=AbilityCoverage.of(type.createDefaultInstance());
                    System.out.printf("ACI-COVERAGE %s\t%s\t%d\t%s\t%s%n",id,type.getClass().getName(),row.declaredModes(),row.nativeModes(),row.category());
                }
                done=true;System.out.println("ACI-FIXTURE-DONE");
            }
        }catch(ReflectiveOperationException|RuntimeException|LinkageError|AssertionError error){
            done=true;System.err.println("ACI-FIXTURE-FAIL "+error);error.printStackTrace();
        }
    }

    @SuppressWarnings({"unchecked","rawtypes"})
    private static void setup(int t)throws ReflectiveOperationException{
        Settings.interval=10;
        Settings.nightmaresMagic=false;
        Class<?> forms=Class.forName(NightmaresGeysers.FORMS);
        var field=forms.getDeclaredField("BLADES");field.setAccessible(true);
        states=(Map<?,?>)field.get(null);
        active=forms.getMethod("hasBlades",LivingEntity.class);
        bonus=forms.getMethod("bladeBonus",LivingEntity.class,DamageSource.class);
        var cfg=forms.getDeclaredMethod("cfg");cfg.setAccessible(true);
        var config=cfg.invoke(null);
        var blades=config.getClass().getField("TwinBlades").get(config);
        blades.getClass().getField("durationTicks").setInt(blades,104);
        for(int i=0;i<ELEMENTS.length;i++)pairs.add(pair(4.5+i*13,ELEMENTS[i],true));
        competing=pair(116.5,"blood",true);
        learn(competing.caster,"steel");
        substituted=pair(132.5,"gold",true);
        manual=pair(147.5,"wood",false);
        Class<?> element=Class.forName("com.github.hvnbael.trnightmare.ability.magic.maker.MakeElement");
        var begin=forms.getMethod("startBlades",ServerLevel.class,LivingEntity.class,element,float.class);
        begin.invoke(null,level,manual.caster,Enum.valueOf((Class)element,"WOOD"),25f);
        Pair ice=pairs.get(3);
        friend=spawn(EntityType.COW,ice.caster.getX()+1.0,3.5,false);
        var team=level.getScoreboard().addPlayerTeam("aci_blades");
        level.getScoreboard().addPlayerToTeam(ice.caster.getScoreboardName(),team);
        level.getScoreboard().addPlayerToTeam(friend.getScoreboardName(),team);
        start=t;
    }
    private static float nativeBonus(Pair pair,Mob victim)throws ReflectiveOperationException{
        return (Float)bonus.invoke(null,victim,level.damageSources().mobAttack(pair.caster));
    }
    private static Pair pair(double x,String element,boolean ai){
        var caster=spawn(EntityType.ZOMBIE,x,3.5,ai);
        var foe=spawn(EntityType.COW,x,6.6,false);
        if(ai)targets.put(caster,foe);
        return new Pair(caster,foe,learn(caster,element));
    }
    private static ManasSkillInstance learn(Mob mob,String element){
        var ability=Objects.requireNonNull(SkillAPI.getSkillRegistry().get(ResourceLocation.parse("trnightmare:"+element+"_make_twin_blades")));
        var skill=ability.createDefaultInstance();skill.setMastery(skill.getMaxMastery());
        SkillAPI.getSkillsFrom(mob).updateSkill(skill,true);
        check(AciApi.supportedModes(skill).equals(List.of(0)),"audited self buff is available for "+skill.getSkillId());
        return skill;
    }
    private static Mob spawn(EntityType<? extends Mob> type,double x,double z,boolean active){
        var m=Objects.requireNonNull(type.create(level));
        m.moveTo(x,100,z);m.setNoGravity(true);m.setNoAi(!active);m.setPersistenceRequired();
        m.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
        if(type==EntityType.ZOMBIE)m.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(4);
        m.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);m.setHealth(m.getMaxHealth());
        m.getAttribute(TensuraAttributes.MAX_MAGICULE).setBaseValue(1_000_000);
        if(!level.addFreshEntity(m))throw new AssertionError("fixture spawn rejected");
        TensuraStorages.getExistenceFrom(m).setMagicule(500_000);
        return m;
    }
    private static void check(boolean ok,String description){
        if(!ok)throw new AssertionError(description);
        System.out.println("ACI-PASS "+description);
    }
}
