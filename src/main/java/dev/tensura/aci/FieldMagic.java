package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.magic.Magic;
import io.github.manasmods.tensura.ability.magic.aspectual.earth.EarthLockMagic;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import java.lang.reflect.Method;
import java.lang.reflect.Field;

/** Ordinary synchronous releases. Only native selectors and native spell effects. */
enum FieldMagic implements AciApi.Adapter {
    ANCHOR, CLOAK, BRACE, JAIL;
    private static final String PREFIX="com.github.hvnbael.trnightmare.ability.magic.";
    static FieldMagic adapter(ManasSkillInstance i){
        if(!Settings.fieldMagic || Settings.legacyNativeAdapters || i.getSkillId()==null
                || !(i.getSkill() instanceof Magic) || !StockCastOwnership.pinnedPair()
                || !NightmaresSupport.matched())return null;
        var type=i.getSkill().getClass();
        return switch(i.getSkillId().toString()){
            case "trnightmare:spatial_anchor" -> Settings.nightmaresMagic && i.getModes()==1
                && type.getName().equals(PREFIX+"grimoire.GrimoireSpells$SpatialAnchor") ? ANCHOR:null;
            case "trnightmare:night_cloak" -> Settings.nightmaresMagic && i.getModes()==1
                && type.getName().equals(PREFIX+"dark.NightCloakMagic") ? CLOAK:null;
            case "tensura:earth_jail" -> type==io.github.manasmods.tensura.ability.magic.spiritual.earth.EarthJailMagic.class
                && i.getModes()==1 ? JAIL:null;
            case "tensura:earth_lock" -> type==EarthLockMagic.class && i.getModes()==2
                && "earth_lock.self".equals(((EarthLockMagic)i.getSkill()).getModeId(i,1)) ? BRACE:null;
            default -> null;
        };
    }
    static boolean candidate(Mob actor,ManasSkillInstance i){
        var route=adapter(i);
        if(route==null || !VerifiedLanes.extendedActor(actor,i))return false;
        Mob foe=actor.getTarget() instanceof Mob m?m:null;
        if(foe==null)return false;
        double d=actor.distanceToSqr(foe);
        return switch(route){
            case JAIL -> {
                if(GnomeEarthJail.shape(i)&&actor.getClass()==io.github.manasmods.tensura.entity.monster.WarGnomeEntity.class
                    &&OfflinePackProjectileProfile.matches())yield false;
                var spirit=io.github.manasmods.tensura.storage.TensuraStorages.getSpiritFrom(actor);
                var level=spirit==null?null:spirit.getSpiritLevel(io.github.manasmods.tensura.ability.magic.Element.EARTH);
                var magic=(io.github.manasmods.tensura.ability.magic.spiritual.earth.EarthJailMagic)i.getSkill();
                yield level!=null && level.compareTo(magic.getLevel())>=0 && foe.onGround()
                    && !foe.hasEffect(TensuraMobEffects.getReference(TensuraMobEffects.MOVEMENT_INTERFERENCE))
                    && NativeAdapters.get(i)!=null;
            }
            case ANCHOR -> d>16 && !foe.hasEffect(TensuraMobEffects.getReference(TensuraMobEffects.SPATIAL_BLOCKADE))
                && AnchorAccess.range()>0;
            case CLOAK -> d>16 && !actor.hasEffect(MobEffects.INVISIBILITY)
                && !actor.hasEffect(MobEffects.MOVEMENT_SPEED)
                && !actor.hasEffect(TensuraMobEffects.getReference(TensuraMobEffects.PRESENCE_CONCEALMENT))
                && ((Magic)i.getSkill()).getMagiculeCost(actor,i,0)==15000;
            case BRACE -> d<=16 && actor.onGround() && i.isMastered(actor)
                && EarthLockMagic.CONFIG.knockbackResistance>0 && Float.isFinite(EarthLockMagic.CONFIG.knockbackResistance)
                && EarthLockMagic.CONFIG.knockbackResistanceDuration>0
                && !actor.hasEffect(TensuraMobEffects.getReference(TensuraMobEffects.EARTH_LOCK));
        };
    }
    AciApi.Adapter input(ManasSkillInstance i){return this==JAIL?NativeAdapters.get(i):this;}
    public AciApi.Role role(){return this==ANCHOR?AciApi.Role.CONTROL:AciApi.Role.BUFF;}
    public int mode(){return this==BRACE?1:0;}
    public boolean selfOnly(){return this!=ANCHOR;}
    public boolean defensive(){return this==BRACE;}
    public double priority(){return this==BRACE?71:61;}
    public int castTicks(Mob a,ManasSkillInstance i){return ((Magic)i.getSkill()).getCastingTime(i,a);}
    public double range(Mob a,ManasSkillInstance i){return this==ANCHOR?AnchorAccess.range():1;}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){
        return t==(this==ANCHOR?a.getTarget():a) && adapter(i)==this && candidate(a,i);
    }
    public LivingEntity select(Mob a,ManasSkillInstance i){
        if(this!=ANCHOR)return null;
        try{
            double r=AnchorAccess.range();
            return r>0?(LivingEntity)AnchorAccess.API.aim.invoke(null,a,r):null;
        }catch(ReflectiveOperationException|RuntimeException|LinkageError unavailable){return null;}
    }
    public Boolean observedControl(LivingEntity target){
        if(this!=ANCHOR)return null;
        return target.hasEffect(TensuraMobEffects.getReference(TensuraMobEffects.SPATIAL_BLOCKADE));
    }
    private record AnchorAccess(Method aim,Method config,Field section,Field reach,Field duration,Field cooldown){
        static final AnchorAccess API=bind();
        static AnchorAccess bind(){
            try{
                var loader=FieldMagic.class.getClassLoader();
                var selector=Class.forName(PREFIX+"misc.MiscSpellTargets",false,loader);
                var config=Class.forName("com.github.hvnbael.trnightmare.config.ability.magic.NightmareGrimoireMagicConfig",false,loader);
                Field section=config.getField("SpatialAnchor");
                var type=section.getType();
                return new AnchorAccess(selector.getMethod("aimedEnemy",LivingEntity.class,double.class),
                    config.getMethod("get"),section,type.getField("range"),type.getField("durationTicks"),type.getField("cooldown"));
            }catch(ReflectiveOperationException|RuntimeException|LinkageError unavailable){return null;}
        }
        static double range(){
            if(API==null)return 0;
            try{
                Object cfg=API.section.get(API.config.invoke(null));
                double value=API.reach.getDouble(cfg);
                return value>0 && value<=64 && API.duration.getInt(cfg)>0 && API.cooldown.getInt(cfg)>0 ? value:0;
            }catch(ReflectiveOperationException|RuntimeException|LinkageError unavailable){return 0;}
        }
    }
}
