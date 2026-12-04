package dev.tensura.aci;

import dev.architectury.event.EventResult;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.manascore.skill.api.SkillEvents;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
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
import java.util.*;
import java.lang.reflect.Method;

@EventBusSubscriber(modid="aci_fixture")
public final class NightmaresFamilyFixture {
    static final boolean ACTIVE="nightmares-family".equals(System.getProperty("aci.scenario"));
    private static final String[] ELEMENTS={"blood","crystal","gold","ice","sand","shadow","steel","wood"};
    private static final String SKY="trnightmare:sky_god_restoration", CRYSTAL="trnightmare:crystal_devil_carapace";
    private static final String PYRE="trnightmare:fire_god_pyre_ward", GALE="trnightmare:sky_god_gale_wall";
    private static final Map<Mob,ManasSkillInstance> wards=new LinkedHashMap<>();
    private static final String BASE="com.github.hvnbael.trnightmare.ability.magic.";
    private static final Map<Mob,Mob> opponents=new IdentityHashMap<>();
    private static final Map<Mob,ManasSkillInstance> shields=new LinkedHashMap<>();
    private static final Map<Mob,Integer> presses=new IdentityHashMap<>();
    private static ServerLevel level;
    private static Method shielded,shieldMelee,carapaced,shieldSchool;
    private static Mob crystal,self,helper,owner,screen,lowEnergy;
    private static ManasSkillInstance lowSkill,replacement,wardReplacement;
    private static int wardBefore,wardSchool;
    private static int start=-1, holdStart=-1, before;
    private static boolean done;
    
    @SubscribeEvent
    public static void start(ServerStartedEvent event){
        if(!ACTIVE)return;
        level=event.getServer().overworld();
        for(int x=0;x<=3;x++)for(int z=0;z<=1;z++)level.setChunkForced(x,z,true);
        level.setDayTime(18000);
        SkillEvents.ACTIVATE_SKILL.register((skill,actor,key,mode)->{
            if(actor instanceof Mob m)presses.merge(m,1,Integer::sum);
            return EventResult.pass();
        });
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void target(EntityTickEvent.Post event){
        if(!ACTIVE||done||!(event.getEntity() instanceof Mob actor))return;
        var foe=opponents.get(actor);
        if(foe!=null){
            actor.setTarget(foe);
            actor.lookAt(Anchor.EYES,foe.getEyePosition());
        }
    }
    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event){
        if(!ACTIVE||done||level==null||event.getServer().getTickCount()<90)return;
        try{
            int t=event.getServer().getTickCount();
            if(start<0){ setup(t);return; }
            if(t-start>330)throw new AssertionError("family fixture timeout; shields="
                +shields.keySet().stream().filter(NightmaresFamilyFixture::shield).count()+", crystal="+state(carapaced,crystal)
                +", self="+self.getHealth()+", owner="+owner.getHealth()+", energy="+TensuraStorages.getExistenceFrom(lowEnergy).getMagicule());
            if(t==start+60){
                check(owner.getHealth()==10 && presses.getOrDefault(helper,0)==0,
                    "Sky God Restoration withheld when a neutral mob blocked the owner's ray");
                screen.discard();
            }
            if(t==start+85){
                check(presses.getOrDefault(lowEnergy,0)==0 && !shield(lowEnergy),"maker cast did not start with depleted magicules");
                lowEnergy.discard();
            }
            if(holdStart<0){
                if(t<start+85||!shields.keySet().stream().allMatch(NightmaresFamilyFixture::shield)
                    ||!wards.keySet().stream().allMatch(m->school(m)>=0)
                    || !state(carapaced,crystal)||self.getHealth()<=10||owner.getHealth()<=10)return;
                for(var e:shields.entrySet()){
                    check(e.getValue().onCoolDown(0),"native shield and cooldown active for "+e.getValue().getSkillId());
                }
                check(!self.hasEffect(MobEffects.WEAKNESS),"Sky God Restoration removed Weakness while healing its caster");
                check(!owner.hasEffect(MobEffects.WEAKNESS)&&helper.getHealth()==helper.getMaxHealth(),
                    "Sky God Restoration selected and cleansed the injured owner without affecting a healthy caster");
                check(state(carapaced,crystal),"Crystal Devil Carapace invoked the native protective state");
                var first=shields.keySet().iterator().next();
                var foe=opponents.get(first);
                first.lookAt(Anchor.EYES,foe.getEyePosition());
                float front=(float)shieldMelee.invoke(null,first,level.damageSources().mobAttack(foe));
                float back=(float)shieldMelee.invoke(null,first,level.damageSources().mobAttack(opponents.get(crystal)));
                check(front<1f && back==1f,"native directional protection reduced a frontal melee hit, not a rear hit");
                for(var ward:wards.entrySet()){
                    check(ward.getValue().onCoolDown(0),"native ward state and cooldown for "+ward.getValue().getSkillId());
                }
                var ward=wards.keySet().iterator().next();
                wardSchool=school(ward);
                check(wards.keySet().stream().map(NightmaresFamilyFixture::school).distinct().count()==2,
                    "Pyre Ward and Gale Wall retained their distinct native schools");
                wardReplacement=give(ward,GALE);
                wards.get(ward).setCoolDown(0,0);
                wardBefore=presses.getOrDefault(ward,0);
                replacement=give(first,"trnightmare:steel_make_shield");
                shields.get(first).setCoolDown(0,0);
                before=presses.getOrDefault(first,0);
                holdStart=t;
            }else if(t-holdStart>=36){
                var first=shields.keySet().iterator().next();
                check(shield(first)&&!replacement.onCoolDown(0)&&presses.getOrDefault(first,0)==before,
                    "an active Make Shield blocks recasting or replacing it with another learned element");
                var ward=wards.keySet().iterator().next();
                check(school(ward)==wardSchool&&!wardReplacement.onCoolDown(0)&&presses.getOrDefault(ward,0)==wardBefore,
                    "an active Pyre Ward was neither recast nor replaced by Gale Wall");
                var registry=SkillAPI.getSkillRegistry();
                var ids=new ArrayList<>(registry.getIds());
                ids.sort(Comparator.comparing(ResourceLocation::toString));
                for(var id:ids){
                    var nativeSkill=registry.get(id);
                    var row=AbilityCoverage.of(nativeSkill.createDefaultInstance());
                    System.out.printf("ACI-COVERAGE %s\t%s\t%d\t%s\t%s%n",id,
                        nativeSkill.getClass().getName(),row.declaredModes(),row.nativeModes(),row.category());
                }
                done=true;
                System.out.println("ACI-FIXTURE-DONE");
            }
        }catch(ReflectiveOperationException|RuntimeException|LinkageError|AssertionError error){
            done=true;System.err.println("ACI-FIXTURE-FAIL "+error);error.printStackTrace();
        }
    }
    private static void setup(int t)throws ReflectiveOperationException{
        check(NightmaresSupport.matched(),"exact optional Nightmares 1.0.6.6 baseline matched");
        Class<?> maker=Class.forName(BASE+"maker.MakerMagic");
        shielded=maker.getMethod("shielded",LivingEntity.class);
        shieldMelee=maker.getMethod("shieldMelee",LivingEntity.class,DamageSource.class);
        carapaced=Class.forName(BASE+"slayer.SchoolSlayerArts").getMethod("carapaced",LivingEntity.class);
        shieldSchool=Class.forName(BASE+"slayer.SlayerForms").getMethod("shieldSchool",LivingEntity.class);
        Settings.interval=10;
        Settings.nightmaresMagic=false;
        for(int i=0;i<ELEMENTS.length;i++){
            var m=pair(3.5+(i%4)*10, 3.5+(i/4)*16);
            var i0=give(m,"trnightmare:"+ELEMENTS[i]+"_make_shield");
            shields.put(m,i0);
            check(AciApi.supportedModes(i0).equals(List.of(0))&&!AciApi.adapters(i0).get(0).eligible(m,m,i0),
                i0.getSkillId()+" advertises mode zero but requires opt-in");
        }
        wards.put(pair(43.5,14.5),null);
        wards.put(pair(43.5,26.5),null);
        int wardIndex=0;
        for(var e:wards.entrySet()){
            var skill=give(e.getKey(),wardIndex++==0?PYRE:GALE);
            e.setValue(skill);
            check(AciApi.supportedModes(skill).equals(List.of(0))&&!AciApi.adapters(skill).get(0).eligible(e.getKey(),e.getKey(),skill),
                skill.getSkillId()+" is explicitly supported and requires opt-in");
        }
        crystal=pair(3.5,13.5);
        // Position the rear damage-source actor behind the first guardian.
        opponents.get(crystal).setPos(3.5,100,-1.5);
        give(crystal,CRYSTAL);
        self=spawn(EntityType.ZOMBIE,53.5,11.5,true);
        self.setHealth(10);self.addEffect(new MobEffectInstance(MobEffects.WEAKNESS,600));
        give(self,SKY);
        helper=spawn(EntityType.ZOMBIE,53.5,22.5,true);
        owner=spawn(EntityType.COW,53.5,27.5,false);
        screen=spawn(EntityType.COW,53.5,25.0,false);
        var board=level.getScoreboard();
        var team=board.addPlayerTeam("aci_sky_fixture");
        board.addPlayerToTeam(helper.getScoreboardName(),team);board.addPlayerToTeam(owner.getScoreboardName(),team);
        owner.setHealth(10);owner.addEffect(new MobEffectInstance(MobEffects.WEAKNESS,600));
        TensuraStorages.getExistenceFrom(helper).setPermanentOwner(owner.getUUID());
        give(helper,SKY);
        lowEnergy=pair(43.5,4.5);
        lowSkill=give(lowEnergy,"trnightmare:gold_make_shield");
        TensuraStorages.getExistenceFrom(lowEnergy).setMagicule(0);
        check(AciApi.supportedModes(give(owner,"trnightmare:sky_god_tempest_cage")).isEmpty()
            && AciApi.supportedModes(give(owner,"trnightmare:fire_god_bellow")).isEmpty(),
            "unrelated Arcane Tempest Cage and Bellow remain unhandled");
        Settings.nightmaresMagic=true;
        start=t;
    }
    private static Mob pair(double x,double z){
        var mob=spawn(EntityType.ZOMBIE,x,z,true);
        opponents.put(mob,spawn(EntityType.COW,x,z+6,false));
        return mob;
    }
    private static Mob spawn(EntityType<? extends Mob> type,double x,double z,boolean active){
        var mob=Objects.requireNonNull(type.create(level));
        mob.moveTo(x,100,z);mob.setNoGravity(true);mob.setNoAi(!active);mob.setPersistenceRequired();
        mob.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
        mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(80);mob.setHealth(mob.getMaxHealth());
        mob.getAttribute(TensuraAttributes.MAX_MAGICULE).setBaseValue(1_000_000);
        if(!level.addFreshEntity(mob))throw new AssertionError("fixture spawn rejected");
        TensuraStorages.getExistenceFrom(mob).setMagicule(500_000);
        return mob;
    }
    private static ManasSkillInstance give(Mob mob,String id){
        var skill=Objects.requireNonNull(SkillAPI.getSkillRegistry().get(ResourceLocation.parse(id)),id);
        var instance=skill.createDefaultInstance();
        instance.setMastery(instance.getMaxMastery());
        SkillAPI.getSkillsFrom(mob).updateSkill(instance,true);
        return instance;
    }
    private static int school(Mob actor){
        try{return (int)shieldSchool.invoke(null,actor);}
        catch(ReflectiveOperationException error){throw new AssertionError(error);}
    }
    private static boolean shield(Mob actor){return state(shielded,actor);}
    private static boolean state(Method method,Mob actor){
        try{return Boolean.TRUE.equals(method.invoke(null,actor));}
        catch(ReflectiveOperationException error){throw new AssertionError(error);}
    }
    private static void check(boolean ok,String name){
        if(!ok)throw new AssertionError(name);
        System.out.println("ACI-PASS "+name);
    }
}
