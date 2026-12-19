package dev.tensura.aci;

import com.github.hvnbael.trnightmare.ability.skill.unique.ProcessorSkill;
import com.github.hvnbael.trnightmare.config.ability.skill.NightmareUniqueSkillConfig;
import com.github.hvnbael.trnightmare.registry.NightmareMobEffects;
import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.SkillUtils;
import io.github.manasmods.tensura.registry.skill.ResistanceSkills;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Mob;

/** Only the native Heat Nullification branch; never forces a resistance toggle or uses Allocation. */
final class ProcessorOverclock {
    private static final ResourceLocation ID=ResourceLocation.parse("trnightmare:processor");
    private static final int MODE=1;
    private static final AciApi.Adapter INPUT=new StandardCast.Profile(AciApi.Role.BUFF,MODE,71,false,true,
        (a,i)->1,(a,i,r)->null,(a,t,i)->t==a&&candidate(a,i),t->null,true);
    private static final class Install{
        static final boolean MATCH=matches();
        private static boolean matches(){
            try{return NightmareDiscovery.hasDigest("trnightmare","46b7164fdbbc01e3261d85f8fd967133ae0f9ac3aa4bb1e479c797ae85db0fd0");}
            catch(java.io.IOException|java.security.GeneralSecurityException|RuntimeException|LinkageError ex){return false;}
        }
    }
    static AciApi.Adapter adapter(ManasSkillInstance i){
        return Settings.enabled&&Settings.processorOverclock&&Settings.verifiedDefaults&&!Settings.legacyNativeAdapters
            &&i!=null&&ID.equals(i.getSkillId())&&Install.MATCH&&i.getSkill().getClass()==ProcessorSkill.class
            &&i.getModes()==2&&"processor.overclock".equals(((ProcessorSkill)i.getSkill()).getModeId(i,MODE))?INPUT:null;
    }
    static boolean routed(AciApi.Adapter a){return a==INPUT;}
    static boolean candidate(Mob a,ManasSkillInstance i){
        if(adapter(i)==null||!i.isMastered(a)||a.isShiftKeyDown()||a.hasEffect(NightmareMobEffects.OVERCLOCK))return false;
        var foe=AddonPressLanes.opponent(a,i);
        if(foe==null||a.distanceToSqr(foe)>64||i.getOrCreateTag().getDouble("Burnout")!=0)return false;
        var shell=SkillAPI.getSkillsFrom(a).getSkill(ResistanceSkills.HEAT_NULLIFICATION.getId()).orElse(null);
        if(shell==null||shell.shouldRemove()||shell.isTemporarySkill()||!shell.isToggled()
                ||!SkillUtils.isSkillToggled(a,ResistanceSkills.HEAT_NULLIFICATION.get()))return false;
        var config=ConfigRegistry.getConfig(NightmareUniqueSkillConfig.class).Processor;
        return config!=null&&config.clockBuffTime>0&&config.clockBuffTime<=120
            &&config.clockCooldown>0&&config.clockCooldown<=1200&&config.clockBuffPerc>0&&config.clockBuffPerc<=100
            &&Double.isFinite(config.magiculeCostClock)&&config.magiculeCostClock>0;
    }
    private ProcessorOverclock(){}
}
