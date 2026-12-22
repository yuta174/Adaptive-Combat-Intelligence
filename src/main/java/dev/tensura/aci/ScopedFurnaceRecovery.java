package dev.tensura.aci;

import com.github.hvnbael.trnightmare.config.ability.skill.*;
import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.ability.TensuraSkill;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.EnergyHelper;
import java.lang.ref.WeakReference;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Zombie;

/** One actual mode-2 hold through the first native recovery pulse. No synthesized input duration. */
public enum ScopedFurnaceRecovery implements AciApi.Adapter {
    HAND("hand_of_creation","extra.HandOfCreationSkill",3),
    DESIGNER("designer","unique.DesignerSkill",5),
    ASTARTE("astarte","ultimate.AstarteSkill",5);
    private final ResourceLocation id;
    private final String type;
    private final int modes;
    ScopedFurnaceRecovery(String key,String suffix,int modes){
        id=ResourceLocation.fromNamespaceAndPath("trnightmare",key);
        type="com.github.hvnbael.trnightmare.ability.skill."+suffix;
        this.modes=modes;
    }
    private static final class Pins {
        static final boolean EXACT=VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()&&
            OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11);
    }
    // Keep references to the optional provider behind the exact profile gate.
    private static final class Rates {
        static boolean pinned(ScopedFurnaceRecovery form){
            switch(form){
                case HAND:{
                    var config=ConfigRegistry.getConfig(NightmareExtraSkillConfig.class);if(config==null)return false;
                    var c=config.HandOfCreation;
                    return c!=null&&c.furnaceMaxMpPercent==2.5&&c.furnaceRestorePercent==.05&&c.furnaceRestorePercentMastered==.07;
                }
                case DESIGNER:{
                    var config=ConfigRegistry.getConfig(NightmareUniqueSkillConfig.class);if(config==null)return false;
                    var c=config.Designer;
                    return c!=null&&c.furnaceMaxMpPercent==2.25&&c.furnaceRestorePercent==.03&&c.furnaceRestorePercentMastered==.05;
                }
                case ASTARTE:{
                    var config=ConfigRegistry.getConfig(NightmareUltSkillConfig.class);if(config==null)return false;
                    var c=config.Astarte;
                    return c!=null&&c.furnaceMaxMpPercent==2.5&&c.furnaceRestorePercent==.05&&c.furnaceRestorePercentMastered==.07;
                }
                default:return false;
            }
        }
    }
    private static final class Channel {
        final WeakReference<LivingEntity> foe;
        final WeakReference<Object> hold;
        int next;
        Channel(LivingEntity t,Object h){foe=new WeakReference<>(t);hold=new WeakReference<>(h);}
    }
    private static final WeakHashMap<Mob,Channel> RUN=new WeakHashMap<>();
    static ScopedFurnaceRecovery adapter(ManasSkillInstance i){
        if(!Settings.scopedFurnaceRecovery||!Settings.enabled||!Settings.verifiedDefaults||Settings.legacyNativeAdapters||
            i==null||i.getSkillId()==null||i.getSkill()==null)return null;
        for(var r:values())if(r.id.equals(i.getSkillId())&&r.type.equals(i.getSkill().getClass().getName())
            &&i.getModes()==r.modes&&Pins.EXACT&&Rates.pinned(r))return r;
        return null;
    }
    private boolean legal(Mob a,LivingEntity enemy,ManasSkillInstance i){
        if(adapter(i)!=this||a.getClass()!=GoblinEntity.class||!(enemy instanceof Zombie t)||t.getClass()!=Zombie.class||
            !(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t||
            a.isBaby()||t.isBaby()||a.isShiftKeyDown()||a.isUsingItem()||a.isSleeping()||a.isInvulnerable()||t.isInvulnerable()||
            a.isPassenger()||a.isVehicle()||t.isPassenger()||t.isVehicle()||a.distanceToSqr(t)>100||!a.hasLineOfSight(t)||
            w.getNearestPlayer(a,64)!=null||w.getNearestPlayer(t,64)!=null||SpellcraftPriority.blocks(a)||
            !ScopedNightmareSlotReactions.ordinary(a,t)||!Combat.eligibleBaseDelayedAttack(a,t)||
            i.isTemporarySkill()||i.isSubInstance()||i.isToggled()||i.shouldRemove()||!Double.isFinite(i.getMastery())||i.getMastery()<0||
            i.onCoolDown(2)||!i.canInteractSkill(a)||!i.canActivateSkill(a,2)||!(i.getSkill() instanceof TensuraSkill k)||
            k.getMagiculeCost(a,i,2)!=0||k.getAuraCost(a,i,2)!=0)return false;
        var book=SkillAPI.getSkillsFrom(a);var ep=TensuraStorages.getExistenceFrom(a);
        if(book==null||book.getSkill(id).orElse(null)!=i||ep==null||!Double.isFinite(ep.getAura()))return false;
        for(var other:values())if(other!=this&&book.getSkill(other.id).isPresent())return false;
        double mp=ep.getMagicule(),max=EnergyHelper.getMaxMagicule(a);
        return Double.isFinite(max)&&max>=1&&Double.isFinite(mp)&&mp>=0&&mp<=max*.40;
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        var form=adapter(i);
        return form!=null&&form.legal(a,a.getTarget(),i);
    }
    public AciApi.Role role(){return AciApi.Role.BUFF;}
    public int mode(){return 2;}
    public boolean selfOnly(){return true;}
    public int castTicks(Mob a,ManasSkillInstance i){return 21;}
    public double range(Mob a,ManasSkillInstance i){return 1;}
    public double priority(){return 57;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a;}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return t==a&&legal(a,a.getTarget(),i);}
    boolean begin(Mob a,LivingEntity foe,ManasSkillInstance i,int key,BooleanSupplier start){
        var bar=TensuraStorages.getAbilityFrom(a);
        if(!legal(a,foe,i)||bar==null||!bar.isAbilityInActivePreset(key,i.getSkill(),2)||!start.getAsBoolean())return false;
        var book=SkillAPI.getSkillsFrom(a);
        if(book==null||book.getHeldSkills().size()!=1||!legal(a,foe,i))return false;
        var h=book.getHeldSkills().iterator().next();
        if(!h.matches(i.getSkill(),2,key)||h.getDuration()!=0)return false;
        RUN.put(a,new Channel(foe,h));
        return true;
    }
    boolean pulse(Mob a,ManasSkillInstance i,Object h,int key,int age,BooleanSupplier tick,Runnable release){
        var f=RUN.get(a);var bar=TensuraStorages.getAbilityFrom(a);var book=SkillAPI.getSkillsFrom(a);
        if(f==null||f.hold.get()!=h||age!=f.next||age<0||age>20||bar==null||!bar.isAbilityInActivePreset(key,i.getSkill(),2)||
            book==null||book.getHeldSkills().size()!=1||book.getHeldSkills().iterator().next()!=h||!legal(a,f.foe.get(),i))return false;
        f.next++;
        if(!tick.getAsBoolean()||age==20){
            if(RUN.get(a)==f&&book.getSkill(id).orElse(null)==i&&book.getHeldSkills().stream().anyMatch(v->v==h))release.run();
            return false;
        }
        return true;
    }
    static void finish(Mob a){RUN.remove(a);}
}
