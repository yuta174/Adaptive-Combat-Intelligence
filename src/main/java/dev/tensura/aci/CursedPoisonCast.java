package dev.tensura.aci;

import com.github.hvnbael.trnightmare.ability.skill.unique.DeadlyPoisonSkill;
import com.github.hvnbael.trnightmare.config.ability.skill.NightmareUniqueSkillConfig;
import com.github.hvnbael.trnightmare.registry.NightmareMobEffects;
import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.util.ObjectSelectionHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Mob;

/** Native single-recipient Cursed Poison only. Does not learn modes or activate Deadly Domain. */
final class CursedPoisonCast {
    private static final ResourceLocation ID=ResourceLocation.parse("trnightmare:deadly_poison");
    private static final int MODE=3;
    private static final String KEY="deadly_poison.cursed_poison";
    private static final AciApi.Adapter INPUT=new StandardCast.Profile(AciApi.Role.CONTROL,MODE,67,false,false,
        (a,i)->config().cursedPoisonRange,(a,i,r)->ObjectSelectionHelper.getTargetingEntity(a,r,false),
        (a,t,i)->t==Combat.currentHostile(a)&&candidate(a,i),t->null,true);
    private static final class Install{
        static final boolean MATCH=matches();
        private static boolean matches(){
            try{return NightmareDiscovery.hasDigest("trnightmare","46b7164fdbbc01e3261d85f8fd967133ae0f9ac3aa4bb1e479c797ae85db0fd0");}
            catch(java.io.IOException|java.security.GeneralSecurityException|RuntimeException|LinkageError ex){return false;}
        }
    }
    static AciApi.Adapter adapter(ManasSkillInstance i){
        return Settings.enabled&&Settings.cursedPoison&&Settings.verifiedDefaults&&!Settings.legacyNativeAdapters
            &&i!=null&&ID.equals(i.getSkillId())&&Install.MATCH&&i.getSkill().getClass()==DeadlyPoisonSkill.class
            &&i.getModes()==4&&KEY.equals(((DeadlyPoisonSkill)i.getSkill()).getModeId(i,MODE))?INPUT:null;
    }
    static boolean routed(AciApi.Adapter a){return a==INPUT;}
    private static NightmareUniqueSkillConfig.DeadlyPoison config(){return ConfigRegistry.getConfig(NightmareUniqueSkillConfig.class).DeadlyPoison;}
    static boolean candidate(Mob a,ManasSkillInstance i){
        if(adapter(i)==null||!i.isMastered(a)||a.isShiftKeyDown())return false;
        var foe=AddonPressLanes.opponent(a,i);
        if(foe==null||foe.hasEffect(NightmareMobEffects.CURSED_POISON))return false;
        var s=(DeadlyPoisonSkill)i.getSkill();
        var c=config();
        if(c==null||!(c.cursedPoisonRange>0&&c.cursedPoisonRange<=8)
                ||c.cursedPoisonDurationTicks<=0||c.cursedPoisonDurationTicks>6000
                ||c.cursedPoisonCooldownSeconds<=0||c.cursedPoisonCooldownSeconds>300
                ||a.distanceToSqr(foe)>c.cursedPoisonRange*c.cursedPoisonRange)return false;
        double required=s.getLearningPointRequirement(i,a,MODE), points=i.getOrCreateTag().getDouble(KEY);
        return Double.isFinite(required)&&required>0&&Double.isFinite(points)&&points>=required
            &&s.getMagiculeCost(a,i,MODE)==0&&s.getAuraCost(a,i,MODE)==0;
    }
    private CursedPoisonCast(){}
}
