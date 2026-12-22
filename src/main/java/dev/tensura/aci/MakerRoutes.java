package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.entity.Mob;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;

/** Metadata only. The native spell retains its cast time, payment and damage computation. */
final class MakerRoutes {
    private record Access(Method id, Method config, Field general, Field multiplier) {
        static final Access API=bind();
        static Access bind(){
            try {
                var loader=MakerRoutes.class.getClassLoader();
                var magic=Class.forName("com.github.hvnbael.trnightmare.ability.magic.maker.MakeMagic",false,loader);
                var config=Class.forName("com.github.hvnbael.trnightmare.config.ability.magic.NightmareMakerMagicConfig",false,loader);
                Field general=config.getField("General");
                return new Access(magic.getMethod("spellId"), config.getMethod("get"), general,
                    general.getType().getField("masteredDamageMultiplier"));
            } catch(ReflectiveOperationException|LinkageError|RuntimeException unavailable){return null;}
        }
    }
    static boolean enabled(ManasSkillInstance i) {
        return Settings.extendedMaker && Settings.makerFamilies && Settings.nightmaresMagic
            && !Settings.legacyNativeAdapters && i.getSkillId()!=null
            && "trnightmare".equals(i.getSkillId().getNamespace())
            && i.getSkillId().getPath().contains("_make_")
            && StockCastOwnership.pinnedPair() && NightmaresSupport.matched();
    }
    static List<AciApi.Adapter> resolve(ManasSkillInstance i) {
        if(!enabled(i) || Access.API==null)return List.of();
        try {
            var skill=i.getSkill();
            var shape=MakerShape.resolve(i.getSkillId().getPath(),(String)Access.API.id.invoke(skill),
                    skill.getClass().getName());
            if(shape==null)return List.of();
            // Each adapter also checks its native kind and configuration independently.
            return switch(shape){
                case BOW -> NightmaresBows.get(i);
                case CANNON -> NightmaresCannons.get(i);
                case FLOOR -> NightmaresFloors.get(i);
                case GEYSER -> NightmaresGeysers.get(i);
                case GRAPPLING_HOOK -> NightmaresGrapples.get(i);
                case HAMMER -> NightmaresHammers.get(i);
                case LANCE -> NightmaresLances.get(i);
                case PRISON -> NightmaresPrisons.get(i);
                case RAMPART -> NightmaresRamparts.get(i);
                case SAUCER -> NightmaresSaucers.get(i);
                case SHIELD -> NightmaresSupport.get(i);
                case TWIN_BLADES -> NightmaresBlades.get(i);
                case UNLIMITED -> NightmaresUnlimited.get(i);
            };
        }catch(ReflectiveOperationException|LinkageError|RuntimeException unavailable){return List.of();}
    }
    static boolean accepts(Mob actor,ManasSkillInstance i) {
        if(!enabled(i) || !VerifiedLanes.makerActor(actor,i) || resolve(i).isEmpty())return false;
        if(!i.isMastered(actor))return true;
        try{
            var api=Access.API;
            var general=api.general.get(api.config.invoke(null));
            return MakerShape.validMultiplier(api.multiplier.getFloat(general));
        }catch(ReflectiveOperationException|LinkageError|RuntimeException unavailable){return false;}
    }
    private MakerRoutes(){}
}
