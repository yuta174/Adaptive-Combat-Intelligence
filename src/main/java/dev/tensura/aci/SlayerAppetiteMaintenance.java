package dev.tensura.aci;

import com.github.hvnbael.trnightmare.ability.magic.SlayerAppetite;
import com.github.hvnbael.trnightmare.ability.magic.fire.firedragon.FireDragonAppetiteMagic;
import com.github.hvnbael.trnightmare.ability.magic.slayer.ArcaneSlayerAppetiteMagic;
import com.github.hvnbael.trnightmare.ability.magic.slayer.SlayerArts;
import com.github.hvnbael.trnightmare.ability.magic.slayer.SlayerForms;
import com.github.hvnbael.trnightmare.feature.dragonslayer.ArcaneSlayerElement;
import com.github.hvnbael.trnightmare.registry.NightmareMobEffects;
import dev.tensura.aci.mixin.AppetiteCleanseInvoker;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.impl.SkillStorage;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Zombie;
import static com.github.hvnbael.trnightmare.feature.dragonslayer.ArcaneSlayerElement.*;

/** A bounded NPC dispatch for the native, non-feeding self-maintenance phase. */
final class SlayerAppetiteMaintenance {
    private static final List<ArcaneSlayerElement> LL=List.of(FIRE_GOD,ICE_DEVIL,HOLY_DEVIL,CRYSTAL_DEVIL,
        GRAVITY_DRAGON,GRAVITY_GOD,BLOOD_DEVIL,SAND_DEVIL,GOLD_DEVIL,SPACE_DEVIL,STAR_DEVIL,WOOD_DRAGON);
    private static final ThreadLocal<Boolean> RUNNING=new ThreadLocal<>();
    private static final class Profile {
        static final boolean EXACT=OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11);
    }
    static boolean enabled(){
        return Settings.enabled&&Settings.verifiedDefaults&&Settings.nightmaresMagic&&Settings.slayerMaintenance
            &&!Settings.legacyNativeAdapters&&StockCastOwnership.pinnedPair()&&Profile.EXACT;
    }
    private static Holder<MobEffect> effect(ArcaneSlayerElement lane){
        return switch(lane){
            case ICE_DEVIL -> TensuraMobEffects.getReference(TensuraMobEffects.CHILL);
            case HOLY_DEVIL -> TensuraMobEffects.getReference(TensuraMobEffects.HOLY_DAMAGE);
            case CRYSTAL_DEVIL,SAND_DEVIL,GOLD_DEVIL -> TensuraMobEffects.getReference(TensuraMobEffects.PETRIFICATION);
            case GRAVITY_DRAGON,GRAVITY_GOD -> NightmareMobEffects.HEAVY_GRAVITY;
            case BLOOD_DEVIL -> NightmareMobEffects.BLEEDING;
            case SPACE_DEVIL -> TensuraMobEffects.getReference(TensuraMobEffects.SPATIAL_BLOCKADE);
            case STAR_DEVIL -> TensuraMobEffects.getReference(TensuraMobEffects.MAGIC_INTERFERENCE);
            case WOOD_DRAGON -> NightmareMobEffects.VINE_ROOTED;
            default -> null;
        };
    }
    private static boolean configured(ArcaneSlayerElement e){
        var c=SlayerArts.cfg();
        return switch(e){
            case FIRE_GOD -> c.FireAppetite.enabled&&c.FireAppetite.fireImmunity;
            case ICE_DEVIL -> c.IceAppetite.enabled&&c.IceAppetite.coldImmunity;
            case HOLY_DEVIL -> c.HolyAppetite.enabled&&c.HolyAppetite.holyImmunity;
            case CRYSTAL_DEVIL -> c.CrystalAppetite.enabled&&c.CrystalAppetite.earthImmunity;
            default -> {var s=SlayerForms.appetite(e);yield s!=null&&s.enabled&&s.immunity;}
        };
    }
    private static boolean afflicted(Mob a,ArcaneSlayerElement e){
        if(e==FIRE_GOD)return a.isOnFire()&&!FireDragonAppetiteMagic.inFire(a);
        if(e==ICE_DEVIL&&(a.getTicksFrozen()>0||a.hasEffect(TensuraMobEffects.getReference(TensuraMobEffects.FROST))))return true;
        var f=effect(e);return f!=null&&a.hasEffect(f);
    }
    private static boolean entry(Mob a,LivingEntity t,ServerLevel l,SkillStorage book){
        return a.getClass()==GoblinEntity.class&&t!=null&&t.getClass()==Zombie.class
            &&a.getTarget()==t&&((Mob)t).getTarget()==a&&l.getEntity(a.getUUID())==a&&l.getEntity(t.getUUID())==t
            &&!a.isBaby()&&!t.isBaby()&&!a.isSleeping()&&!a.isUsingItem()&&!a.isShiftKeyDown()
            &&!a.isVehicle()&&!a.isPassenger()&&!t.isVehicle()&&!t.isPassenger()
            &&!NativeOrigins.changing(a)&&Combat.eligibleBaseDelayedAttack(a,t)
            &&!DragonForceModes.carrying(a)&&!DemonChannels.busy(a)&&book.getHeldSkills().isEmpty()
            &&NativeOwnership.confirmedUnowned(a)&&NativeOwnership.confirmedUnowned(t)&&NativeOwnership.singleOwnerLane(a,t,null)
            &&l.getNearestPlayer(a,32)==null&&a.distanceToSqr(t)<=144;
    }
    private static boolean authentic(Mob a,SkillStorage book,ManasSkillInstance i,ArcaneSlayerElement e){
        if(i==null||i.isTemporarySkill()||i.shouldRemove()||i.getModes()!=1
            ||i.getSkill().getClass()!=ArcaneSlayerAppetiteMagic.class||i.canTick(a)||!SlayerAppetite.active(a,i))return false;
        var skill=(ArcaneSlayerAppetiteMagic)i.getSkill();
        return skill.element()==e&&("trnightmare:"+skill.spell().id()).equals(e.appetite().toString())
            &&i.getSkillId().equals(e.appetite())&&book.getSkill(e.appetite()).orElse(null)==i;
    }
    static boolean act(Mob a,LivingEntity t,SkillStorage book){
        if(!Settings.slayerMaintenance||a.getClass()!=GoblinEntity.class||RUNNING.get()!=null
            ||!(a.level() instanceof ServerLevel l)||!l.getServer().isSameThread()||!enabled())return false;
        if(!entry(a,t,l,book))return false;
        for(ArcaneSlayerElement e:LL){
            var i=book.getSkill(e.appetite()).orElse(null);
            if(!authentic(a,book,i,e)||!afflicted(a,e)||!configured(e))continue;
            if(!(i.getSkill() instanceof AppetiteCleanseInvoker nativePhase))return false;
            RUNNING.set(true);
            try{
                // Native passive branch: no slot, skill press, resource write or mutation of toggle/cooldown.
                // false is the *original* non-feeding cadence; keep it so no terrain-linked free MP is added.
                nativePhase.aci$selfMaintenance(l,a,5,false);
                if(Settings.debug&&!afflicted(a,e))System.getLogger("TensuraACI").log(System.Logger.Level.INFO,
                    "ACI appetite self-maintenance: "+e.appetite()+" "+a.getUUID());
                return true;
            }finally{RUNNING.remove();}
        }
        return false;
    }
}
