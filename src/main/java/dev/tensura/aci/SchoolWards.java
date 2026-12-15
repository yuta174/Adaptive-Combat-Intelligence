package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.LivingEntity;
import java.lang.reflect.Method;

/** Use the provider's public spell and art metadata, never infer targeting from an ID. */
final class SchoolWards {
    private static final String PREFIX="com.github.hvnbael.trnightmare.ability.magic.slayer.";
    private record Access(Method spell, Method art, Method canStart, Class<?> shield) {
        static final Access INSTANCE=bind();
        static Access bind() {
            try {
                var loader=SchoolWards.class.getClassLoader();
                var magic=Class.forName(PREFIX+"ArcaneSlayerSpellMagic",false,loader);
                var forms=Class.forName(PREFIX+"SlayerForms",false,loader);
                var spell=magic.getMethod("spell");
                var shield=Class.forName("com.github.hvnbael.trnightmare.config.ability.magic.NightmareSlayerArtsMagicConfig$ShieldArt",false,loader);
                return new Access(spell, forms.getMethod("art",spell.getReturnType()),
                    forms.getMethod("canStart",LivingEntity.class,spell.getReturnType()),shield);
            } catch (ReflectiveOperationException|RuntimeException|LinkageError ex) {return null;}
        }
    }

    static boolean isShield(ManasSkillInstance i) {
        if (!StockCastOwnership.pinnedPair()) return false;
        try {
            var access=Access.INSTANCE;
            return access!=null && access.shield.isInstance(access.art.invoke(null,access.spell.invoke(i.getSkill())));
        } catch(ReflectiveOperationException|RuntimeException|LinkageError ex){return false;}
    }
    static boolean candidate(Mob actor, ManasSkillInstance i) {
        if (!Settings.schoolWards || !Settings.nightmaresMagic || Settings.legacyNativeAdapters
                || i.getSkillId()==null || !"trnightmare".equals(i.getSkillId().getNamespace())
                || !i.getSkill().getClass().getName().equals(PREFIX+"ArcaneSlayerSpellMagic")
                || !NightmaresSupport.matched() || !StockCastOwnership.pinnedPair()
                || !VerifiedLanes.companionFighter(actor,i)) return false;
        try {
            var access=Access.INSTANCE;
            if(access==null)return false;
            var spell=access.spell.invoke(i.getSkill());
            var config=access.art.invoke(null,spell);
            if(config==null || config.getClass()!=access.shield)return false;
            var type=access.shield;
            double reduction=type.getField("damageReduction").getDouble(config);
            // Nonzero thorns can queue hits on unrelated melee attackers.
            return type.getField("thornShare").getDouble(config)==0.0
                && reduction>0 && reduction<=1 && type.getField("durationSeconds").getInt(config)>0
                && type.getField("cooldown").getInt(config)>0
                && Boolean.TRUE.equals(access.canStart.invoke(null,actor,spell));
        } catch(ReflectiveOperationException|RuntimeException|LinkageError ex){return false;}
    }
}
