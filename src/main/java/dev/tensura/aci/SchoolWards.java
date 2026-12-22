package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.LivingEntity;
import java.lang.reflect.Field;
import java.lang.reflect.Method;

/** Use the provider's public spell and art metadata, never infer targeting from an ID. */
final class SchoolWards {
    private static final String PREFIX="com.github.hvnbael.trnightmare.ability.magic.slayer.";
    private record Access(Method spell, Method art, Method canStart, Class<?> shield,
                          Field reduction, Field thorns, Field duration, Field cooldown, Field cost) {
        static final Access INSTANCE=bind();
        static Access bind() {
            try {
                var loader=SchoolWards.class.getClassLoader();
                var magic=Class.forName(PREFIX+"ArcaneSlayerSpellMagic",false,loader);
                var forms=Class.forName(PREFIX+"SlayerForms",false,loader);
                var spell=magic.getMethod("spell");
                var shield=Class.forName("com.github.hvnbael.trnightmare.config.ability.magic.NightmareSlayerArtsMagicConfig$ShieldArt",false,loader);
                return new Access(spell, forms.getMethod("art",spell.getReturnType()),
                    forms.getMethod("canStart",LivingEntity.class,spell.getReturnType()),shield,
                    shield.getField("damageReduction"),shield.getField("thornShare"),
                    shield.getField("durationSeconds"),shield.getField("cooldown"),shield.getField("magiculeCost"));
            } catch (ReflectiveOperationException|RuntimeException|LinkageError ex) {return null;}
        }
    }

    static boolean enabled(){return Settings.schoolWards||Settings.fieldWards;}

    static boolean isShield(ManasSkillInstance i) {
        if (!StockCastOwnership.pinnedPair()) return false;
        try {
            var access=Access.INSTANCE;
            return access!=null && access.shield.isInstance(access.art.invoke(null,access.spell.invoke(i.getSkill())));
        } catch(ReflectiveOperationException|RuntimeException|LinkageError ex){return false;}
    }
    static boolean candidate(Mob actor, ManasSkillInstance i) {
        if (!enabled() || !Settings.nightmaresMagic || Settings.legacyNativeAdapters
                || i.getSkillId()==null || !"trnightmare".equals(i.getSkillId().getNamespace())
                || !i.getSkill().getClass().getName().equals(PREFIX+"ArcaneSlayerSpellMagic")
                || !NightmaresSupport.matched() || !StockCastOwnership.pinnedPair()
                || i.getModes()!=1) return false;
        boolean established=Settings.schoolWards && VerifiedLanes.companionFighter(actor,i);
        if(!established && !(Settings.fieldWards && VerifiedLanes.extendedActor(actor,i)
                && actor.distanceToSqr(actor.getTarget())<=16))return false;
        try {
            var access=Access.INSTANCE;
            if(access==null)return false;
            var spell=access.spell.invoke(i.getSkill());
            var config=access.art.invoke(null,spell);
            if(config==null || config.getClass()!=access.shield)return false;
            double reduction=access.reduction.getDouble(config);
            int seconds=access.duration.getInt(config);
            double cost=access.cost.getDouble(config);
            // Nonzero thorns can queue hits on unrelated melee attackers.
            return access.thorns.getDouble(config)==0.0
                && reduction>0 && reduction<=1 && seconds>0 && access.cooldown.getInt(config)>0
                && (established || seconds<=60 && Double.isFinite(cost) && cost>0)
                && Boolean.TRUE.equals(access.canStart.invoke(null,actor,spell));
        } catch(ReflectiveOperationException|RuntimeException|LinkageError ex){return false;}
    }
}
