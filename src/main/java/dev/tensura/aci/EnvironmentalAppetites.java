package dev.tensura.aci;

import com.github.hvnbael.trnightmare.ability.magic.SlayerAppetite;
import com.github.hvnbael.trnightmare.ability.magic.slayer.ArcaneSlayerAppetiteMagic;
import com.github.hvnbael.trnightmare.ability.magic.slayer.SlayerArts;
import com.github.hvnbael.trnightmare.feature.dragonslayer.ArcaneSlayerElement;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.manascore.skill.impl.SkillStorage;
import io.github.manasmods.manascore.skill.impl.TickingSkill;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import io.github.manasmods.tensura.ability.magic.Magic;
import com.github.hvnbael.trnightmare.ability.magic.fire.firedragon.FireDragonAppetiteMagic;
import com.github.hvnbael.trnightmare.ability.magic.light.dragon.WhiteDragonAppetiteMagic;
import com.github.hvnbael.trnightmare.ability.magic.shadow.dragon.ShadowDragonAppetiteMagic;
import com.github.hvnbael.trnightmare.ability.magic.wind.skydragon.SkyDragonAppetiteMagic;
import com.github.hvnbael.trnightmare.ability.magic.wind.skydragon.SkyDragonMagic;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmareFireDragonMagicConfig;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmareWhiteDragonMagicConfig;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmareShadowDragonMagicConfig;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmareSkyDragonMagicConfig;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Zombie;
import static com.github.hvnbael.trnightmare.feature.dragonslayer.ArcaneSlayerElement.*;

/**
 * The pinned EveryTickSkillEvents is ServerPlayer-only. Magic.canTick covers an active
 * cast's movement modifier, not ambient NPC appetite. Never compete with either tick path.
 * ArcaneSlayerAppetiteMagic.onTick has a dedicated non-player branch for five seconds
 * of ambient feeding. Dispatch at most one such callback per 100 loaded ticks across
 * all eligible elements, with no catch-up, toggle mutation, or direct resource writes.
 */
final class EnvironmentalAppetites {
    private EnvironmentalAppetites(){}
    private record Lane(ResourceLocation id,Class<?> type,ArcaneSlayerElement arcane){
        Lane(ArcaneSlayerElement e){this(e.appetite(),ArcaneSlayerAppetiteMagic.class,e);}
        Lane(String name,Class<?> type){this(ResourceLocation.parse("trnightmare:"+name+"_dragon_appetite"),type,null);}
        boolean accepts(Mob a,ServerLevel l,Magic skill){
            if(arcane!=null)return skill instanceof ArcaneSlayerAppetiteMagic spell&&spell.element()==arcane
                &&("trnightmare:"+spell.spell().id()).equals(id.toString())&&available(a,l,arcane);
            if(!Settings.dragonEnvironmentalAppetites)return false;
            if(type==FireDragonAppetiteMagic.class){
                var cfg=NightmareFireDragonMagicConfig.get().Appetite;
                return cfg.enabled&&positive(cfg.magiculePerSecondInFire)&&FireDragonAppetiteMagic.inFire(a);
            }
            if(type==SkyDragonAppetiteMagic.class){
                var cfg=NightmareSkyDragonMagicConfig.get().Appetite;
                return cfg.enabled&&positive(cfg.magiculePerSecond)&&Double.isFinite(cfg.airborneBonus)
                    &&cfg.airborneBonus>=0&&SkyDragonMagic.feeding(a);
            }
            var pos=BlockPos.containing(a.getEyePosition());
            if(type==ShadowDragonAppetiteMagic.class){
                var cfg=NightmareShadowDragonMagicConfig.get().Appetite;
                return cfg.enabled&&positive(cfg.magiculePerSecond)&&l.getMaxLocalRawBrightness(pos)<=cfg.maxLight;
            }
            if(type==WhiteDragonAppetiteMagic.class){
                var cfg=NightmareWhiteDragonMagicConfig.get().Appetite;
                return cfg.enabled&&positive(cfg.magiculePerSecond)&&l.dimensionType().hasSkyLight()
                    &&l.isDay()&&l.canSeeSky(pos)&&!l.isRainingAt(pos);
            }
            return false;
        }
    }
    private static final class Lanes {
        static final List<Lane> ORIGINAL=List.of(new Lane(DARK_GOD),new Lane(LIGHT_GOD),new Lane(SKY_GOD));
        static final class Dragons {
            static final List<Lane> ALL=List.of(ORIGINAL.get(0),ORIGINAL.get(1),ORIGINAL.get(2),
                new Lane("fire",FireDragonAppetiteMagic.class),new Lane("shadow",ShadowDragonAppetiteMagic.class),
                new Lane("white",WhiteDragonAppetiteMagic.class),new Lane("sky",SkyDragonAppetiteMagic.class));
        }
    }
    private static final WeakHashMap<Mob,Integer> LAST=new WeakHashMap<>();
    private static final ThreadLocal<Boolean> RUNNING=new ThreadLocal<>();
    private static final class Profile {
        static final boolean EXACT=OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11);
    }
    private static boolean positive(double rate){return Double.isFinite(rate)&&rate>0;}
    private static boolean available(Mob a,ServerLevel level,ArcaneSlayerElement element){
        var c=SlayerArts.cfg();
        return switch(element){
            case DARK_GOD -> c.DarkAppetite.enabled&&positive(c.DarkAppetite.magiculePerSecondInDark)
                &&level.getRawBrightness(a.blockPosition(),level.getSkyDarken())<=c.DarkAppetite.deepDark;
            case LIGHT_GOD -> c.LightAppetite.enabled&&positive(c.LightAppetite.magiculePerSecondInLight)
                &&((level.isDay()&&level.canSeeSky(a.blockPosition()))
                ||level.getRawBrightness(a.blockPosition(),level.getSkyDarken())>=c.LightAppetite.brightLight);
            case SKY_GOD -> c.SkyAppetite.enabled&&positive(c.SkyAppetite.magiculePerSecondAirborne)
                &&(ArcaneSlayerAppetiteMagic.airborne(a)||a.getY()>=c.SkyAppetite.highAltitude);
            default -> false;
        };
    }
    private static boolean valid(Mob a,Mob t,ServerLevel l,SkillStorage b,ManasSkillInstance i,Lane e){
        if(!Settings.enabled||!Settings.verifiedDefaults||!Settings.environmentalAppetites||!Settings.nightmaresMagic
            ||Settings.legacyNativeAdapters||!StockCastOwnership.pinnedPair()||StockCastOwnership.blocksAci(a)
            ||!Profile.EXACT||a.level()!=l||t.level()!=l||l.getEntity(a.getUUID())!=a||l.getEntity(t.getUUID())!=t
            ||a.getTarget()!=t||t.getTarget()!=a||a.isBaby()||t.isBaby()||a.isNoAi()||t.isNoAi()
            ||a.isSleeping()||a.isUsingItem()||a.isShiftKeyDown()||a.isPassenger()||a.isVehicle()
            ||t.isPassenger()||t.isVehicle()||a.distanceToSqr(t)>144||!a.hasLineOfSight(t)
            ||l.getNearestPlayer(a,48)!=null||NativeOrigins.changing(a)||!Combat.eligibleBaseDelayedAttack(a,t)
            ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)
            ||!NativeOwnership.singleOwnerLane(a,t,null)||SerpentLance.summoned(a)||SerpentLance.summoned(t)
            ||DragonForceModes.carrying(a)||DemonChannels.busy(a)||SkillAPI.getSkillsFrom(a)!=b
            ||!b.getHeldSkills().isEmpty()||b.getSkill(e.id).orElse(null)!=i
            ||!e.id.equals(i.getSkillId())||i.isTemporarySkill()||i.isSubInstance()
            ||i.shouldRemove()||!(i.getMastery()>=0)||i.getModes()!=1
            ||i.getSkill().getClass()!=e.type||i.onCoolDown(0)
            ||!i.canInteractSkill(a)||i.canTick(a)||TickingSkill.isTickingSkill(a,i.getSkill())
            ||!SlayerAppetite.active(a,i))return false;
        var skill=(Magic)i.getSkill();
        if(!e.accepts(a,l,skill)
            ||skill.getMagiculeCost(a,i,0)!=0||skill.getAuraCost(a,i,0)!=0)return false;
        var state=TensuraStorages.getExistenceFrom(a);
        double cap=a.getAttributeValue(TensuraAttributes.MAX_MAGICULE);
        return state!=null&&Double.isFinite(cap)&&cap>0&&state.getMagicule()>=0&&state.getMagicule()<cap;
    }
    static boolean act(Mob a,LivingEntity target,SkillStorage book){
        if(!Settings.environmentalAppetites||a.getClass()!=GoblinEntity.class||target==null||target.getClass()!=Zombie.class
            ||!(a.level() instanceof ServerLevel level)||!level.getServer().isSameThread()||RUNNING.get()!=null
            ||(long)a.tickCount-LAST.getOrDefault(a,0)<100)return false;
        var foe=(Mob)target;
        if(!Profile.EXACT)return false;
        for(var e:Settings.dragonEnvironmentalAppetites?Lanes.Dragons.ALL:Lanes.ORIGINAL){
            var i=book.getSkill(e.id).orElse(null);
            if(i==null||!valid(a,foe,level,book,i,e))continue;
            LAST.put(a,a.tickCount);
            RUNNING.set(true);
            try{
                if(SkillEvents.SKILL_PRE_TICK.invoker().tick(i,a).isFalse()||!valid(a,foe,level,book,i,e))return false;
                i.onTick(a);
                SkillEvents.SKILL_POST_TICK.invoker().tick(i,a);
                if(book.getSkill(e.id).orElse(null)==i)book.checkAndMarkDirty(i);
                return true;
            }finally{RUNNING.remove();}
        }
        return false;
    }
}
