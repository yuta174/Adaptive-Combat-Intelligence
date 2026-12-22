package dev.tensura.aci;

import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.TensuraSkill;
import io.github.manasmods.tensura.ability.skill.extra.SpatialDominationSkill;
import io.github.manasmods.tensura.config.ability.AbilityConfig;
import io.github.manasmods.tensura.storage.TensuraStorages;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;

/** No shift input, targeting other entities, learning mode, or partial-payment attempts. */
enum SpatialRecovery implements AciApi.Adapter {
    SPACE(1,"spatial_domination.spatial_cleanse"),
    TIME(3,"trnightmare.skill.spacetime_manipulation.mode.spacetime_cleanse");

    private final int index;
    private final String key;
    SpatialRecovery(int index,String key){this.index=index;this.key=key;}
    static SpatialRecovery adapter(ManasSkillInstance i){
        if(!Settings.spatialRecovery || Settings.legacyNativeAdapters || i.getSkillId()==null
            || !(i.getSkill() instanceof TensuraSkill skill) || !StockCastOwnership.pinnedPair())return null;
        var mode=switch(i.getSkillId().toString()){
            case "tensura:spatial_domination" -> skill.getClass()==SpatialDominationSkill.class?SPACE:null;
            case "trnightmare:spacetime_manipulation" -> Settings.nightmaresMagic && NightmaresSupport.matched()
                && skill.getClass().getName().equals("com.github.hvnbael.trnightmare.ability.skill.extra.SpacetimeManipulationSkill")?TIME:null;
            default -> null;
        };
        return mode!=null && i.getModes()==5 && mode.key.equals(skill.getModeId(i,mode.index))?mode:null;
    }
    private static final class OptionalConfig {
        static Object read() throws ReflectiveOperationException {
            var type=Class.forName("com.github.hvnbael.trnightmare.config.ability.skill.NightmareExtraSkillConfig",
                false,SpatialRecovery.class.getClassLoader());
            Object root=ConfigRegistry.class.getMethod("getConfig",Class.class).invoke(null,type);
            return type.getField("SpacetimeManipulation").get(root);
        }
    }
    private double charge(Mob actor,ManasSkillInstance i){
        if(actor.isShiftKeyDown() || i.getTag()==null || !i.getTag().contains(key,99))return Double.POSITIVE_INFINITY;
        try {
            var effects=TensuraStorages.getEffectFrom(actor);
            if(effects==null)return Double.POSITIVE_INFINITY;
            double unit;
            int cooldown;
            if(this==SPACE){
                var cfg=SpatialDominationSkill.CONFIG;
                unit=cfg.magiculeCostCleanse;
                cooldown=cfg.cleanseCooldown;
            } else {
                var cfg=OptionalConfig.read();
                unit=cfg.getClass().getField("magiculeCostCleansePerSeverance").getDouble(cfg);
                cooldown=cfg.getClass().getField("cleanseCooldown").getInt(cfg);
            }
            return RecoveryBudget.required(i.getTag().getDouble(key),
                ConfigRegistry.getConfig(AbilityConfig.class).Learning.learningPointRequirement,
                effects.getSeveranceAmount(),unit,cooldown);
        } catch(ReflectiveOperationException|RuntimeException|LinkageError missing){return Double.POSITIVE_INFINITY;}
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        var mode=adapter(i);
        if(mode==null || !VerifiedLanes.extendedActor(a,i))return false;
        var data=TensuraStorages.getExistenceFrom(a);
        return data!=null && RecoveryBudget.affordable(mode.charge(a,i),data.getMagicule());
    }
    public AciApi.Role role(){return AciApi.Role.BUFF;}
    public int mode(){return index;}
    public boolean pressed(){return true;}
    public boolean selfOnly(){return true;}
    public boolean defensive(){return true;}
    public double priority(){return 94;}
    public int castTicks(Mob a,ManasSkillInstance i){return 0;}
    public double range(Mob a,ManasSkillInstance i){return 1;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return null;}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return a==t && adapter(i)==this && candidate(a,i);}
    public double estimatedMagiculeCost(Mob a,LivingEntity t,ManasSkillInstance i,double base){return Math.max(base,charge(a,i));}
}
