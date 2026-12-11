package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.storage.TensuraStorages;
import net.minecraft.world.entity.*;
import java.lang.reflect.*;
import java.util.*;

/** Optional, exact-version native Ultimate modes. Never grant, copy or invoke unaudited modes. */
final class UltimateAdapters {
    private static final String ASMODEUS="com.github.hvnbael.trnightmare.ability.skill.ultimate.AsmodeusSkill";
    private static final String URIEL="com.github.hvnbael.trnightmare.ability.skill.ultimate.UrielLordOfOathSkill";
    private static final Map<Class<?>,List<AciApi.Adapter>> CACHE=new HashMap<>();
    static List<AciApi.Adapter> get(ManasSkillInstance i){
        if(i.getSkillId()==null)return List.of();String id=i.getSkillId().toString(),type=i.getSkill().getClass().getName();
        if(id.equals("trnightmare:uriel_lord_of_oath")&&type.equals(URIEL))return CACHE.computeIfAbsent(i.getSkill().getClass(),UltimateAdapters::barrier);
        if(!id.equals("trnightmare:asmodeus")||!type.equals(ASMODEUS))return List.of();
        return CACHE.computeIfAbsent(i.getSkill().getClass(),UltimateAdapters::create);
    }
    static boolean barrierEmpty(double amount){return Double.isFinite(amount)&&amount<=0;}
    /** Native mode 1 toggles OFF an existing positive barrier. Never request it when present. */
    private static List<AciApi.Adapter> barrier(Class<?> c){try{
        var attribute=Class.forName("io.github.manasmods.tensura.registry.attribute.TensuraAttributes").getField("MULTILAYER_BARRIER");
        var get=LivingEntity.class.getMethod("getAttribute",net.minecraft.core.Holder.class);
        var modifier=Class.forName("net.minecraft.world.entity.ai.attributes.AttributeInstance").getMethod("getModifier",net.minecraft.resources.ResourceLocation.class);
        var amount=Class.forName("net.minecraft.world.entity.ai.attributes.AttributeModifier").getMethod("amount");
        var id=net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("trnightmare","uriel_multilayer_self");
        return List.of(new AciApi.Adapter(){
            public AciApi.Role role(){return AciApi.Role.BUFF;} public int mode(){return 1;} public boolean pressed(){return true;} public boolean selfOnly(){return true;} public boolean defensive(){return true;}
            public double priority(){return 88;} public int castTicks(Mob e,ManasSkillInstance i){return 0;} public double range(Mob e,ManasSkillInstance i){return 1;} public LivingEntity select(Mob e,ManasSkillInstance i){return null;}
            public boolean eligible(Mob e,LivingEntity t,ManasSkillInstance i){if(!Settings.ultimateSkills||!Settings.advancedUltimate||t!=e||e.isShiftKeyDown())return false;try{Object instance=get.invoke(e,attribute.get(null));if(instance==null)return false;Object active=modifier.invoke(instance,id);return active==null||barrierEmpty(((Number)amount.invoke(active)).doubleValue());}catch(ReflectiveOperationException|RuntimeException|LinkageError ex){return false;}}
        });
    }catch(ReflectiveOperationException|RuntimeException|LinkageError ex){return List.of();}}
    private static List<AciApi.Adapter> create(Class<?> c){try{
        Method config=c.getMethod("DefaultConfig");
        return List.of(new AciApi.Adapter(){
            public AciApi.Role role(){return AciApi.Role.HEAL;}
            public int mode(){return 3;}
            public boolean pressed(){return true;}
            public boolean selfOnly(){return true;}
            public int castTicks(Mob e,ManasSkillInstance i){return 0;}
            public double priority(){return 101;}
            public double range(Mob e,ManasSkillInstance i){return 1;}
            public LivingEntity select(Mob e,ManasSkillInstance i){return null;} // mode 3 without sneaking always selects self
            private double cost(Mob e,ManasSkillInstance i){try{Object cfg=config.invoke(i.getSkill());double v=cfg.getClass().getField(i.isMastered(e)?"magiculeCostArousalMastered":"magiculeCostArousal").getDouble(cfg);return Double.isFinite(v)&&v>0?v:Double.NaN;}catch(ReflectiveOperationException|RuntimeException ex){return Double.NaN;}}
            public double estimatedMagiculeCost(Mob e,LivingEntity t,ManasSkillInstance i,double nativeCost){return Math.max(nativeCost,Math.max(0,e.getMaxHealth()-e.getHealth())*cost(e,i));}
            public boolean eligible(Mob e,LivingEntity t,ManasSkillInstance i){var x=TensuraStorages.getExistenceFrom(e);double unit=cost(e,i);return (Settings.ultimateSkills||VerifiedLanes.asmodeus(e,i,3))&&t==e&&!e.isShiftKeyDown()&&e.getHealth()<e.getMaxHealth()*.55f&&Double.isFinite(unit)&&x!=null&&x.getMagicule()>=unit;}
        });
    }catch(ReflectiveOperationException|RuntimeException|LinkageError ex){return List.of();}}
}
