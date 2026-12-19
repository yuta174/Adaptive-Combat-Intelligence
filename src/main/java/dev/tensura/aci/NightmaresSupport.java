package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.magic.Magic;
import io.github.manasmods.tensura.storage.TensuraStorages;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.neoforged.fml.ModList;
import java.lang.reflect.Method;
import java.lang.reflect.Field;
import java.util.List;
import java.util.Set;

/** Exact-version, audited Nightmares support modes. This class never calls cast handlers directly. */
final class NightmaresSupport {
    private static final String PREFIX = "com.github.hvnbael.trnightmare.ability.magic.";
    private static final String SHIELD = PREFIX+"maker.MakeShield";
    private static final String ARCANE = PREFIX+"slayer.ArcaneSlayerSpellMagic";
    private static final String WATERS=PREFIX+"water.HealingWatersMagic";
    static final int WATERS_PULSE_LIMIT=40;
    private static final Set<String> SHIELDS = Set.of("blood_make_shield","crystal_make_shield","gold_make_shield",
        "ice_make_shield","sand_make_shield","shadow_make_shield","steel_make_shield","wood_make_shield");
    private static final class Baseline {
        static final boolean MATCHED = ModList.get().getModContainerById("trnightmare")
            .map(mod -> mod.getModInfo().getVersion().toString().equals("1.0.6.6-neoforge-1.21.1")).orElse(false);
    }
    private static final class Maker {
        static final List<AciApi.Adapter> ADAPTER = shield(PREFIX+"maker.MakerMagic","shielded",true);
    }
    private static final class Crystal {
        static final List<AciApi.Adapter> ADAPTER = shield(PREFIX+"slayer.SchoolSlayerArts","carapaced",false);
    }
    private static final class Wards {
        static final List<AciApi.Adapter> ADAPTER = shield(PREFIX+"slayer.SlayerForms","shieldSchool",false,true);
    }
    private static final class Sky {
        static final List<AciApi.Adapter> ADAPTER = restoration();
    }

    private static final class Waters {
        static final List<AciApi.Adapter> ADAPTER=healingWaters();
    }

    private static final class SlayerConfig {
        static final Method CONFIG=lookup();
        static Method lookup(){
            try{return Class.forName(PREFIX+"slayer.SlayerArts",false,
                    NightmaresSupport.class.getClassLoader()).getMethod("cfg");}
            catch(ReflectiveOperationException|LinkageError|RuntimeException error){return null;}
        }
    }
    static boolean fieldSupport(Mob actor, ManasSkillInstance i) {
        if (!Settings.nightmaresMagic || Settings.legacyNativeAdapters
                || i.getSkillId()==null || !i.getSkill().getClass().getName().equals(ARCANE)
                || !(i.getSkill() instanceof Magic) || i.getModes()!=1
                || !"trnightmare".equals(i.getSkillId().getNamespace()) || !matched()) return false;
        boolean sky=i.getSkillId().getPath().equals("sky_god_restoration");
        if (!sky && !i.getSkillId().getPath().equals("crystal_devil_carapace")) return false;
        boolean established=Settings.slayerSupport && VerifiedLanes.packFighter(actor,i);
        boolean extended=!established && (sky?Settings.fieldSupport:Settings.fieldWards);
        if (!established) {
            if (!extended || !VerifiedLanes.extendedActor(actor,i)
                    || !(Combat.currentHostile(actor) instanceof Mob foe)
                    || actor.distanceToSqr(foe)>(sky?64:16)) return false;
        }
        if (sky && !(actor.getHealth()<actor.getMaxHealth()*.75f)) return false;
        try {
            if (SlayerConfig.CONFIG==null) return false;
            Object root=SlayerConfig.CONFIG.invoke(null);
            Object cfg=root.getClass().getField(sky?"SkyRestoration":"CrystalCarapace").get(root);
            var type=cfg.getClass();
            double cost=type.getField("magiculeCost").getDouble(cfg);
            if (!Double.isFinite(cost) || cost<0 || type.getField("cooldown").getInt(cfg)<=0
                    || sky && type.getField("castTicks").getInt(cfg)<0) return false;
            if (sky) {
                double heal=type.getField("healShare").getDouble(cfg);
                double reach=type.getField("range").getDouble(cfg);
                return heal>0 && heal<=1 && reach>0 && reach<=64 && !Sky.ADAPTER.isEmpty()
                    && (!extended || cost>0 && reach<=16
                        && type.getField("castTicks").getInt(cfg)<=100);
            }
            double reduction=type.getField("damageReduction").getDouble(cfg);
            return !Crystal.ADAPTER.isEmpty() && type.getField("thornShare").getDouble(cfg)==0
                && reduction>0 && reduction<=1 && type.getField("durationSeconds").getInt(cfg)>0
                && (!extended || boundedCarapace(cost,reduction,type.getField("durationSeconds").getInt(cfg)));
        } catch (ReflectiveOperationException|RuntimeException|LinkageError error){return false;}
    }
    static boolean boundedCarapace(double cost,double reduction,int seconds) {
        return Double.isFinite(cost) && cost>0 && reduction>0 && reduction<=.75 && seconds>0 && seconds<=60;
    }
    static boolean allowsSupport(Mob actor,ManasSkillInstance i,AciApi.Adapter a){
        return fieldSupport(actor,i) && get(i).stream().anyMatch(mode->mode==a);
    }
    static boolean channelHeal(AciApi.Adapter adapter){return adapter instanceof HealingWaters;}

    static boolean makerShield(AciApi.Adapter a){return Maker.ADAPTER.contains(a);}
    static boolean schoolAdapter(AciApi.Adapter adapter){return Wards.ADAPTER.contains(adapter);}
    static boolean matched(){return Baseline.MATCHED;}

    static List<AciApi.Adapter> get(ManasSkillInstance instance) {
        var id = instance.getSkillId();
        if (id == null || !id.getNamespace().equals("trnightmare") || !matched()) return List.of();
        var type = instance.getSkill().getClass().getName();
        if (type.equals(SHIELD) && SHIELDS.contains(id.getPath())) return Maker.ADAPTER;
        if (type.equals(WATERS) && id.getPath().equals("healing_waters")) return Waters.ADAPTER;
        if (type.equals(ARCANE)){
            return switch(id.getPath()){
                case "crystal_devil_carapace" -> Crystal.ADAPTER;
                case "sky_god_restoration" -> Sky.ADAPTER;
                case "fire_god_pyre_ward","sky_god_gale_wall" -> Wards.ADAPTER;
                default -> SchoolWards.enabled() && !Settings.legacyNativeAdapters
                    && SchoolWards.isShield(instance) ? Wards.ADAPTER : List.of();
            };
        }
        return List.of();
    }
    private static List<AciApi.Adapter> shield(String runtime, String state, boolean maker) {
        return shield(runtime,state,maker,false);
    }
    private static List<AciApi.Adapter> shield(String runtime, String state, boolean maker, boolean usesSchool) {
        try {
            Method active = Class.forName(runtime).getMethod(state,LivingEntity.class);
            if(active.getReturnType()!=(usesSchool?int.class:boolean.class))return List.of();
            return List.of(new AciApi.Adapter() {
                public AciApi.Role role(){return AciApi.Role.BUFF;}
                public int mode(){return 0;}
                public double priority(){return 75;}
                public double range(Mob actor, ManasSkillInstance skill){return 1;}
                public int castTicks(Mob actor, ManasSkillInstance skill){return ((Magic)skill.getSkill()).getCastingTime(skill,actor);}
                public LivingEntity select(Mob actor, ManasSkillInstance skill){return null;}
                public boolean faceFoeForSelf(){return maker;}
                public boolean selfOnly(){return true;}
                public boolean defensive(){return true;}
                public boolean eligible(Mob actor, LivingEntity target, ManasSkillInstance skill){
                    if(!Settings.nightmaresMagic || actor != target)return false;
                    try {
                        Object value=active.invoke(null,actor);
                        return usesSchool ? Integer.valueOf(-1).equals(value) : Boolean.FALSE.equals(value);
                    }
                    catch(ReflectiveOperationException|RuntimeException|LinkageError error){return false;}
                }
            });
        } catch(ReflectiveOperationException|RuntimeException|LinkageError error){return List.of();}
    }
    private static List<AciApi.Adapter> restoration() {
        try {
            Class<?> arts=Class.forName(PREFIX+"slayer.GodSlayerArts");
            Method selector=arts.getDeclaredMethod("supportTarget",LivingEntity.class,double.class);
            Method config=arts.getDeclaredMethod("cfg");
            if(!selector.trySetAccessible() || !config.trySetAccessible())return List.of();
            Object settings=config.invoke(null);
            Field section=settings.getClass().getField("SkyRestoration");
            Field range=section.getType().getField("range");
            return List.of(new AciApi.Adapter() {
                public AciApi.Role role(){return AciApi.Role.HEAL;}
                public int mode(){return 0;}
                public double priority(){return 96;}
                public boolean selfOnly(){return !Settings.legacyNativeAdapters;}
                public double range(Mob actor, ManasSkillInstance skill){
                    try {return range.getDouble(section.get(config.invoke(null)));}
                    catch(ReflectiveOperationException|RuntimeException|LinkageError error){return 0;}
                }
                public int castTicks(Mob actor, ManasSkillInstance skill){return ((Magic)skill.getSkill()).getCastingTime(skill,actor);}
                public LivingEntity select(Mob actor, ManasSkillInstance skill){
                    try {
                        var actual=(LivingEntity)selector.invoke(null,actor,range(actor,skill));
                        return actual == actor ? null : actual == null ? actor : actual;
                    } catch(ReflectiveOperationException|RuntimeException|LinkageError error){
                        // Null is the success sentinel for self. Report a non-null mismatch on error.
                        return actor;
                    }
                }
                public boolean eligible(Mob actor, LivingEntity target, ManasSkillInstance skill){
                    return Settings.nightmaresMagic && (target == actor || Settings.legacyNativeAdapters && actor.hasLineOfSight(target));
                }
                public boolean defensive(){return true;}
            });
        } catch(ReflectiveOperationException|RuntimeException|LinkageError error){return List.of();}
    }
    private static List<AciApi.Adapter> healingWaters(){
        try{
            Method config=Class.forName(WATERS).getDeclaredMethod("cfg");
            if(!config.trySetAccessible())return List.of();
            Field radius=config.getReturnType().getField("spellRadius");
            Field rate=config.getReturnType().getField("maxHealthPerSecond");
            Field efficiency=config.getReturnType().getField("healthPerMagicule");
            Method ally=Class.forName("com.github.hvnbael.trnightmare.ability.skill.intrinsic.humansoul.SoulAllies")
                .getMethod("isAlly",LivingEntity.class,LivingEntity.class);
            return List.of(new HealingWaters(config,radius,rate,efficiency,ally));
        }catch(ReflectiveOperationException|RuntimeException|LinkageError error){return List.of();}
    }
    private record HealingWaters(Method config,Field radius,Field rate,Field efficiency,Method ally) implements AciApi.Adapter {
        public AciApi.Role role(){return AciApi.Role.HEAL;}
        public int mode(){return 0;}
        public double priority(){return 84;}
        public boolean defensive(){return true;}
        public int castTicks(Mob actor,ManasSkillInstance skill){return 0;}
        public double range(Mob actor,ManasSkillInstance skill){
            try{
                Object settings=config.invoke(null);
                double configured=radius.getDouble(settings);
                double pulseRate=rate.getDouble(settings);
                double magiculeEfficiency=efficiency.getDouble(settings);
                // Fail closed rather than turn an oversized native area scan into a mob workload.
                return Double.isFinite(configured)&&configured>0&&configured<=16
                    &&Double.isFinite(pulseRate)&&pulseRate>0
                    &&Double.isFinite(magiculeEfficiency)&&magiculeEfficiency>0?configured:0;
            }catch(ReflectiveOperationException|RuntimeException|LinkageError error){return 0;}
        }
        // This native area pulse has no ray target. Only Combat's self/owner anchor can start it.
        public LivingEntity select(Mob actor,ManasSkillInstance skill){return null;}
        public boolean eligible(Mob actor,LivingEntity target,ManasSkillInstance skill){
            if(!Settings.nightmaresMagic || (target!=actor&&!actor.hasLineOfSight(target))
                || !(TensuraStorages.getExistenceFrom(actor).getMagicule()>0))return false;
            try{return Boolean.TRUE.equals(ally.invoke(null,actor,target));}
            catch(ReflectiveOperationException|RuntimeException|LinkageError error){return false;}
        }
    }

    private NightmaresSupport(){}
}
