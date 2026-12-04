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
public final class NightmaresUnlimitedFixture {
    private static final boolean CAP="nightmares-unlimited-cap".equals(System.getProperty("aci.scenario"));
    static final boolean ACTIVE=CAP||"nightmares-unlimited".equals(System.getProperty("aci.scenario"));
    private static final String[] ELEMENTS={"blood","crystal","gold","ice","sand","shadow","steel","wood"};
    private record Test(Mob caster,Mob target,ManasSkillInstance spell){}
    private static final List<Test> variants=new ArrayList<>();
    private static final Map<Mob,Mob> targets=new IdentityHashMap<>();
    private static final Map<Mob,Integer> presses=new IdentityHashMap<>();
    private static final Map<Test,Float> firstHp=new IdentityHashMap<>();
    private static final Map<Test,Double> firstScore=new IdentityHashMap<>();
    private static final Set<Test> sawTail=Collections.newSetFromMap(new IdentityHashMap<>());
    private static Map<?,?> active;
    private static List<?> strikes;
    private static Method queuedCaster,queuedTarget;
    private static ServerLevel level;
    private static Test switching,allied,replaced,dodging,manual;
    private static Mob next,bystander;
    private static int start=-1,peak=0;
    private static final Set<UUID> everActive=new HashSet<>();
    private static float expiredHp=-1;
    private static boolean turned,team,swapped,dodged,done;
    private static int lastInvalidation=-1;

    @SubscribeEvent public static void begin(ServerStartedEvent e){
        if(!ACTIVE)return;
        level=e.getServer().overworld();level.setDayTime(18000);
        for(int x=0;x<=13;x++)for(int z=0;z<=2;z++)level.setChunkForced(x,z,true);
        SkillEvents.ACTIVATE_SKILL.register((skill,caster,key,mode)->{
            if(caster instanceof Mob actor&&targets.containsKey(actor))presses.merge(actor,1,Integer::sum);
            return EventResult.pass();
        });
    }

    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void aim(EntityTickEvent.Post e){
        if(!ACTIVE||done||!(e.getEntity() instanceof Mob actor)||!targets.containsKey(actor))return;
        var foe=targets.get(actor);actor.setTarget(foe);actor.lookAt(Anchor.EYES,foe.getEyePosition());
    }

    @SubscribeEvent public static void update(ServerTickEvent.Post e){
        if(!ACTIVE||level==null||done||e.getServer().getTickCount()<105)return;
        int t=e.getServer().getTickCount();
        try{
            if(start<0){setup(t);return;}
            if(CAP){cap(t);return;}
            if(t-start>300)throw new AssertionError("timeout: verified="+firstHp.size()+", manual="+manual.target.getHealth()+", turned="+turned+", team="+team+", swapped="+swapped+", dodged="+dodged+", tails="+sawTail.size());
            if(t==start+45){
                check(presses.isEmpty()&&strikes.isEmpty()&&active.isEmpty(),"Unlimited is inactive without the opt-in");
                Settings.nightmaresMagic=true;startManual();
                manual.caster.setNoAi(false);targets.put(manual.caster,manual.target);
            }
            if(t<=start+45)return;
            if(t==start+125){targets.remove(manual.caster);manual.caster.setNoAi(true);}
            if(!turned&&queued(switching)){
                targets.put(switching.caster,next);turned=true;
            }
            if(!team&&queued(allied)){
                var board=level.getScoreboard();var side=board.addPlayerTeam("aci_ult_fixture");
                board.addPlayerToTeam(allied.caster.getScoreboardName(),side);
                board.addPlayerToTeam(allied.target.getScoreboardName(),side);
                team=true;lastInvalidation=t;
            }
            if(!swapped&&queued(replaced)){
                var old=replaced.spell;var fresh=old.getSkill().createDefaultInstance();fresh.setCoolDown(3600,0);
                var store=SkillAPI.getSkillsFrom(replaced.caster);store.updateSkill(fresh,true);
                check(store.getSkill(old.getSkillId()).orElse(null)==fresh,"replaced the exact learned spell after launching a strike");
                swapped=true;lastInvalidation=t;
            }
            if(!dodged&&queued(dodging)){
                dodging.target.moveTo(dodging.target.getX(),100,31.5);
                dodged=true;lastInvalidation=t;
            }
            for(var v:variants){
                float hp=v.target.getHealth();double n=score(v,v.target);
                if(!firstHp.containsKey(v)&&hp<v.target.getMaxHealth()&&n>0){
                    check(presses.getOrDefault(v.caster,0)==1&&v.spell.onCoolDown(0),
                        "native damage, cooldown and learned observation for "+v.spell.getSkillId());
                    firstHp.put(v,hp);firstScore.put(v,n);
                }
                if(firstHp.containsKey(v)&&hp<firstHp.get(v))sawTail.add(v);
            }
            if(turned&&!active.containsKey(switching.caster.getUUID())&&expiredHp<0)
                expiredHp=switching.target.getHealth();
            if(firstHp.size()==8&&sawTail.size()==8&&turned&&team&&swapped&&dodged&&expiredHp>=0
                &&t>=lastInvalidation+15&&active.isEmpty()&&strikes.isEmpty()
                &&manual.target.getHealth()<manual.target.getMaxHealth()){
                for(var v:variants)check(score(v,v.target)==firstScore.get(v),"several native shots award at most one observation for "+v.spell.getSkillId());
                check(switching.target.getHealth()<switching.target.getMaxHealth()&&score(switching,switching.target)>0
                    &&next.getHealth()==next.getMaxHealth()&&score(switching,next)==0,"retargeting never redirects emitted or later attacks");
                check(switching.target.getHealth()==expiredHp,"queued strikes do not apply after form expiry");
                check(bystander.getHealth()==bystander.getMaxHealth(),"nearby bystander is ignored");
                for(var v:List.of(allied,replaced,dodging))
                    check(v.target.getHealth()==v.target.getMaxHealth()&&score(v,v.target)==0,
                        "an invalidated form and its already emitted strike deal no damage or award history");
                check(score(manual,manual.target)==0,"manual Unlimited still deals native damage without ACI history");
                check(presses.getOrDefault(manual.caster,0)==0,"ACI does not overwrite a running manual form");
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

    private static void cap(int now){
        if(now==start+45){
            check(active.isEmpty()&&presses.isEmpty(),"parallel Unlimited forms still require the opt-in");
            Settings.nightmaresMagic=true;
        }
        for(Object key:active.keySet())if(key instanceof UUID uid)everActive.add(uid);
        peak=Math.max(peak,active.size());
        if(peak>12||now>start+290)
            throw new AssertionError("unexpected cast capacity: peak="+peak+", admitted="+everActive.size());
        if(everActive.size()==13&&active.isEmpty()&&strikes.isEmpty()){
            check(peak==12,"thirteen competing casters never exceed twelve simultaneous native forms");
            check(everActive.size()==13,"the deferred thirteenth caster can start after a slot frees");
            done=true;System.out.println("ACI-FIXTURE-DONE");
        }
    }

    private static double score(Test v,Mob victim){
        return CombatMemory.read(v.caster,victim.getUUID(),v.spell.getSkillId()+"/mode/0");
    }

    private static boolean queued(Test v)throws ReflectiveOperationException{
        for(Object shot:strikes)if(queuedCaster.invoke(shot)==v.caster){
            check(queuedTarget.invoke(shot)==v.target,"native launch uses the learned cast's original target");return true;
        }
        return false;
    }

    private static void setup(int t)throws ReflectiveOperationException{
        Settings.interval=10;Settings.nightmaresMagic=false;
        var forms=Class.forName(NightmaresGeysers.FORMS);
        var a=forms.getDeclaredField("UNLIMITED");a.setAccessible(true);active=(Map<?,?>)a.get(null);
        var q=forms.getDeclaredField("STRIKES");q.setAccessible(true);strikes=(List<?>)q.get(null);
        var record=Class.forName(NightmaresGeysers.FORMS+"$Strike");
        queuedCaster=record.getDeclaredMethod("caster");queuedCaster.setAccessible(true);
        queuedTarget=record.getDeclaredMethod("target");queuedTarget.setAccessible(true);
        var cfg=forms.getDeclaredMethod("cfg");cfg.setAccessible(true);
        var holder=cfg.invoke(null);
        var s=holder.getClass().getField("Unlimited").get(holder);var c=s.getClass();
        c.getField("castTicks").setInt(s,22);c.getField("cooldown").setInt(s,500);
        c.getField("durationTicks").setInt(s,85);c.getField("shotIntervalTicks").setInt(s,7);
        c.getField("range").setDouble(s,12);
        if(CAP){
            for(int i=0;i<13;i++)variants.add(pair(4.5+16*i,ELEMENTS[i%ELEMENTS.length],true));
            start=t;
            return;
        }
        for(int i=0;i<ELEMENTS.length;i++)variants.add(pair(4.5+16*i,ELEMENTS[i],true));
        switching=pair(132.5,"steel",true);next=spawn(EntityType.SKELETON,135.5,11.5,false);
        allied=pair(148.5,"ice",true);replaced=pair(164.5,"gold",true);dodging=pair(180.5,"blood",true);
        manual=pair(198.5,"wood",false);bystander=spawn(EntityType.SKELETON,8.5,11.5,false);
        start=t;
    }

    @SuppressWarnings({"unchecked","rawtypes"})
    private static void startManual()throws ReflectiveOperationException{
        var e=Class.forName("com.github.hvnbael.trnightmare.ability.magic.maker.MakeElement");
        var m=Class.forName(NightmaresGeysers.FORMS).getMethod("startUnlimited",ServerLevel.class,LivingEntity.class,e,DamageSource.class,float.class);
        check((boolean)m.invoke(null,level,manual.caster,Enum.valueOf((Class)e,"WOOD"),level.damageSources().mobAttack(manual.caster),50f),"manual native form started");
    }

    private static Test pair(double x,String key,boolean direct){
        var caster=spawn(EntityType.ZOMBIE,x,3.5,direct);var target=spawn(EntityType.SKELETON,x,11.5,false);
        var spell=Objects.requireNonNull(SkillAPI.getSkillRegistry().get(ResourceLocation.parse("trnightmare:"+key+"_make_unlimited"))).createDefaultInstance();
        spell.setMastery(spell.getMaxMastery());SkillAPI.getSkillsFrom(caster).updateSkill(spell,true);
        check(AciApi.supportedModes(spell).equals(List.of(0)),"exact registry adapter for "+spell.getSkillId());
        if(direct)targets.put(caster,target);
        return new Test(caster,target,spell);
    }

    private static Mob spawn(EntityType<? extends Mob> type,double x,double z,boolean direct){
        var m=Objects.requireNonNull(type.create(level));
        m.moveTo(x,100,z);m.setNoGravity(true);m.setNoAi(!direct);m.setPersistenceRequired();
        m.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
        m.getAttribute(Attributes.MAX_HEALTH).setBaseValue(5000);m.setHealth(m.getMaxHealth());
        m.getAttribute(TensuraAttributes.MAX_MAGICULE).setBaseValue(1_000_000);
        if(!level.addFreshEntity(m))throw new AssertionError("spawn failed");
        TensuraStorages.getExistenceFrom(m).setMagicule(700_000);
        return m;
    }

    private static void check(boolean ok,String message){
        if(!ok)throw new AssertionError(message);System.out.println("ACI-PASS "+message);
    }
}
