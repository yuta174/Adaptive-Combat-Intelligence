package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.magic.Magic;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Skeleton;
import net.minecraft.world.entity.monster.Zombie;
import java.lang.reflect.Method;
import java.util.Map;
import java.util.Set;
import static dev.tensura.aci.SlayerArms.*;

/** Public DragonSlayerKit target-selection families. Native release owns all effects. */
enum DragonContact implements AciApi.Adapter {
    HOLD, STRIKE, SLAM;
    static final Set<String> SLAMS=Set.of("blood_devil_reap","arcane_dragon_fist");
    static final Set<String> HOLDS=Set.of("blood_devil_hemorrhage","sand_devil_coffin",
        "wood_dragon_bind","sky_god_tempest_cage","ice_devil_zeroth_prison");
    record Hit(String path,String school,String section,String radius){}
    static final Map<String,Hit> HITS=Map.of(
        "lightning_dragon_jaw",new Hit("lightning.lightningdragon.LightningDragonJawMagic","Lightning","Jaw",null),
        "sky_dragon_claw",new Hit("wind.skydragon.SkyDragonClawMagic","Sky","Claw","gustRadius"),
        "sky_dragon_crushing_fang",new Hit("wind.skydragon.SkyDragonCrushingFangMagic","Sky","CrushingFang","arcRadius"),
        "fire_dragon_iron_fist",new Hit("fire.firedragon.FireDragonIronFistMagic","Fire","IronFist","burstRadius"));
    static final String API_ROOT=ROOT+"ability.magic.", CONFIG=ROOT+"config.ability.magic.Nightmare";
    private record Access(Method pick,Method spell,Method location,Method art,Method ready,Class<?> hold){
        static final Access API=load();
        static Access load(){
            try{
                var spell=type(PREFIX+"ArcaneSpell");
                var forms=type(PREFIX+"SlayerForms");
                return new Access(type(API_ROOT+"DragonSlayerKit").getMethod("lookTarget",LivingEntity.class,double.class),
                    type(PREFIX+"ArcaneSlayerSpellMagic").getMethod("spell"),spell.getMethod("location"),
                    forms.getMethod("art",spell),forms.getMethod("canStart",LivingEntity.class,spell),
                    type(CONFIG+"SlayerArtsMagicConfig$HoldArt"));
            }catch(ReflectiveOperationException|RuntimeException|LinkageError absent){return null;}
        }
    }
    static DragonContact adapter(ManasSkillInstance i){
        if((!Settings.dragonContact && !Settings.slayerSlam) || !Settings.nightmaresMagic || Settings.legacyNativeAdapters)return null;
        var id=i.getSkillId();
        if(id==null || !"trnightmare".equals(id.getNamespace()) || !(i.getSkill() instanceof Magic))return null;
        var hit=HITS.get(id.getPath());
        boolean slam=SLAMS.contains(id.getPath());
        if(slam?!Settings.slayerSlam:(!Settings.dragonContact || hit==null && !HOLDS.contains(id.getPath())))return null;
        String exact=hit==null?PREFIX+"ArcaneSlayerSpellMagic":API_ROOT+hit.path;
        return i.getModes()==1 && exact.equals(i.getSkill().getClass().getName())
            && StockCastOwnership.pinnedPair() && Access.API!=null?(slam?SLAM:hit==null?HOLD:STRIKE):null;
    }
    public double range(Mob a,ManasSkillInstance i){
        try{
            if(this==HOLD || this==SLAM){
                var api=Access.API;
                var spell=api.spell.invoke(i.getSkill());
                if(!i.getSkillId().equals(api.location.invoke(spell)))return 0;
                var art=api.art.invoke(null,spell);
                if(this==SLAM){
                    var shape=type(CONFIG+"SlayerArtsMagicConfig$SlamArt");
                    if(art==null || art.getClass()!=shape || !Boolean.TRUE.equals(api.ready.invoke(null,a,spell)))return 0;
                    double radius=shape.getField("radius").getDouble(art);
                    double damage=shape.getField("damage").getDouble(art);
                    // Stay inside the native sphere even with a modest vertical offset.
                    return radius>1 && radius<=6 && damage>0 && Double.isFinite(damage)
                        && shape.getField("cooldown").getInt(art)>0?radius-0.75:0;
                }
                var c=api.hold;
                if(art==null || art.getClass()!=c || !Boolean.TRUE.equals(api.ready.invoke(null,a,spell)))return 0;
                int ticks=c.getField("durationTicks").getInt(art),pulses=c.getField("pulses").getInt(art);
                double range=c.getField("range").getDouble(art);
                return range>0 && range<=64 && ticks>0 && ticks<=120 && pulses>0 && pulses<=ticks
                    && c.getField("cooldown").getInt(art)>0 && c.getField("damage").getFloat(art)>0?range:0;
            }
            var h=HITS.get(i.getSkillId().getPath());
            var root=type(CONFIG+h.school+"DragonMagicConfig");
            var cfg=root.getField(h.section).get(root.getMethod("get").invoke(null));
            var c=cfg.getClass();
            double reach=c.getField("reach").getDouble(cfg);
            double radius=h.radius==null?0:c.getField(h.radius).getDouble(cfg);
            return reach>0 && reach<=5 && radius>=0 && radius<=5 && c.getField("cooldown").getInt(cfg)>0?reach:0;
        }catch(ReflectiveOperationException|RuntimeException|LinkageError unavailable){return 0;}
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        var route=adapter(i);
        if(route==null || !VerifiedLanes.extendedActor(a,i))return false;
        var t=a.getTarget();
        if(t==null || (t.getClass()!=Zombie.class && t.getClass()!=Skeleton.class) || t.isBaby()
            || !t.onGround() || !NativeOwnership.confirmedUnowned(t))return false;
        double d=a.distanceToSqr(t),reach=route.range(a,i),cost=((Magic)i.getSkill()).getMagiculeCost(a,i,0);
        if(!(cost>0 && Double.isFinite(cost) && reach>0 && d<=reach*reach))return false;
        if(route==SLAM && Math.abs(a.getY()-t.getY())>0.5)return false;
        if(route==HOLD && (d<=16 || t.hasEffect(TensuraMobEffects.getReference(TensuraMobEffects.MOVEMENT_INTERFERENCE))))return false;
        // lookTarget can fall back to the mob's current target. Reject occupied lanes even
        // if that fallback returns the intended enemy. Include both ends of the sweep.
        var area=a.getBoundingBox().minmax(t.getBoundingBox()).inflate(route==HOLD?2:12);
        return a.level().getEntitiesOfClass(LivingEntity.class,area,e->e!=a && e!=t).isEmpty();
    }
    public AciApi.Role role(){return this==HOLD?AciApi.Role.CONTROL:AciApi.Role.DAMAGE;}
    public int mode(){return 0;}
    public double priority(){return 66;}
    public int castTicks(Mob a,ManasSkillInstance i){return ((Magic)i.getSkill()).getCastingTime(i,a);}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return t==a.getTarget() && adapter(i)==this && candidate(a,i);}
    public LivingEntity select(Mob a,ManasSkillInstance i){
        if(adapter(i)!=this || !candidate(a,i))return null;
        try{
            double reach=range(a,i);
            return reach>0?(LivingEntity)Access.API.pick.invoke(null,a,reach):null;
        }catch(ReflectiveOperationException|RuntimeException|LinkageError absent){return null;}
    }
}
