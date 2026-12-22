package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.magic.Magic;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import java.lang.reflect.Method;
import java.util.Set;

/** Only timed native melee coatings. Exclude rushes, patches, area and recoil variants. */
enum SlayerArms implements AciApi.Adapter {
    INPUT;
    static final Set<String> IDS=Set.of("light_god_radiant_fist","dark_god_nightfall_claws",
        "holy_devil_fists","crystal_devil_gauntlets","blood_devil_claw","sand_devil_fang",
        "gold_devil_knuckles","wood_dragon_fist","space_devil_void_edge","arcane_dragon_claw",
        "lightning_god_fists","sky_god_fists");
    static final String ROOT="com.github.hvnbael.trnightmare.";
    static final String PREFIX=ROOT+"ability.magic.slayer.";
    static Class<?> type(String name)throws ClassNotFoundException {
        return Class.forName(name,false,SlayerArms.class.getClassLoader());
    }
    private record Access(Method spell,Method location,Method art,Method ready,Method armed,Class<?> arms){
        static final Access API=load();
        static Access load(){
            try{
                var spell=type(PREFIX+"ArcaneSpell");
                var forms=type(PREFIX+"SlayerForms");
                return new Access(type(PREFIX+"ArcaneSlayerSpellMagic").getMethod("spell"),
                    spell.getMethod("location"),forms.getMethod("art",spell),
                    forms.getMethod("canStart",LivingEntity.class,spell),forms.getMethod("armed",LivingEntity.class),
                    type(ROOT+"config.ability.magic.NightmareSlayerArtsMagicConfig$ArmsArt"));
            }catch(ReflectiveOperationException|RuntimeException|LinkageError absent){return null;}
        }
    }
    static boolean matches(ManasSkillInstance i){
        var id=i.getSkillId();
        return Settings.slayerArms && Settings.nightmaresMagic && !Settings.legacyNativeAdapters &&
            id!=null && id.getNamespace().equals("trnightmare") && IDS.contains(id.getPath()) &&
            i.getSkill() instanceof Magic && i.getSkill().getClass().getName().equals(PREFIX+"ArcaneSlayerSpellMagic")
            && i.getModes()==1 && StockCastOwnership.pinnedPair() && Access.API!=null;
    }
    static boolean candidate(Mob actor,ManasSkillInstance i){
        if(!matches(i)||!VerifiedLanes.extendedActor(actor,i)||actor.distanceToSqr(actor.getTarget())>36)return false;
        try{
            var api=Access.API;
            var spell=api.spell.invoke(i.getSkill());
            if(!i.getSkillId().equals(api.location.invoke(spell))||!Boolean.FALSE.equals(api.armed.invoke(null,actor)))return false;
            var art=api.art.invoke(null,spell);
            if(art==null || art.getClass()!=api.arms)return false;
            int seconds=api.arms.getField("durationSeconds").getInt(art);
            double flat=api.arms.getField("bonusDamage").getDouble(art),share=api.arms.getField("bonusShare").getDouble(art);
            double cost=((Magic)i.getSkill()).getMagiculeCost(actor,i,0);
            return seconds>0 && seconds<=60 && api.arms.getField("cooldown").getInt(art)>0
                && flat>=0 && share>=0 && Double.isFinite(flat+share) && flat+share>0
                && Double.isFinite(cost) && cost>0 && Boolean.TRUE.equals(api.ready.invoke(null,actor,spell));
        }catch(ReflectiveOperationException|RuntimeException|LinkageError absent){return false;}
    }
    public AciApi.Role role(){return AciApi.Role.BUFF;}
    public int mode(){return 0;}
    public boolean selfOnly(){return true;}
    public double priority(){return 70;}
    public int castTicks(Mob a,ManasSkillInstance i){return ((Magic)i.getSkill()).getCastingTime(i,a);}
    public double range(Mob a,ManasSkillInstance i){return 1;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return null;}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return t==a && candidate(a,i);}
}
