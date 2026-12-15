package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;

/** Non-toggled press only. Native code owns its active window and charge. */
enum DemonicPower implements AciApi.Adapter {
    INPUT;
    static boolean matches(ManasSkillInstance skill){
        return Settings.packCasting && !Settings.legacyNativeAdapters && skill.getSkillId()!=null
            && "trnightmare:demonic_power".equals(skill.getSkillId().toString())
            && skill.getSkill().getClass().getName().equals(
                "com.github.hvnbael.trnightmare.ability.skill.intrinsic.DemonicPowerSkill")
            && NightmaresSupport.matched() && StockCastOwnership.pinnedPair();
    }
    static boolean ready(Mob actor,ManasSkillInstance skill){
        if(!matches(skill)||!VerifiedLanes.packFighter(actor,skill)
                || actor.hasEffect(TensuraMobEffects.getReference(TensuraMobEffects.STRENGTHEN))
                || actor.getTarget()==null || actor.distanceToSqr(actor.getTarget())>36)return false;
        var tag=skill.getTag();
        return tag==null || tag.getLong("demonic_power_active_until")<=actor.level().getGameTime();
    }
    public AciApi.Role role(){return AciApi.Role.BUFF;}
    public int mode(){return 0;}
    public boolean pressed(){return true;}
    public boolean selfOnly(){return true;}
    public double priority(){return 72;}
    public int castTicks(Mob m,ManasSkillInstance i){return 0;}
    public double range(Mob m,ManasSkillInstance i){return 1;}
    public LivingEntity select(Mob m,ManasSkillInstance i){return null;}
    public boolean eligible(Mob m,LivingEntity t,ManasSkillInstance i){return m==t&&ready(m,i);}
}
