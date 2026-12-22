package dev.tensura.aci;

import com.github.hvnbael.trnightmare.config.ability.battlewill.NightmareBattlewillConfig;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmareTrueDragonMagicConfig;
import com.github.hvnbael.trnightmare.registry.NightmareMobEffects;
import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.manascore.skill.impl.TickingSkill;
import io.github.manasmods.tensura.ability.magic.Magic;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.ObjectSelectionHelper;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;

/** One original learned hold, one original Manas release. No simulated key repeats, debits, attack or cooldown. */
enum NightmareChargedReleases implements AciApi.Adapter {
    PYRE("oni_pyre","battlewill.OniPyreSkill"),
    METEOR("meteor_drop","magic.truedragon.earthstar.MeteorDropMagic"),
    BANISH("nihilistic_banish","magic.nihile.NihilisticBanishMagic");

    final ResourceLocation id;
    final String provider;
    NightmareChargedReleases(String path,String suffix){
        id=ResourceLocation.fromNamespaceAndPath("trnightmare",path);
        provider="com.github.hvnbael.trnightmare.ability."+suffix;
    }
    private static final class Pin {
        static final boolean OK=match();
        static boolean match(){
            try{return VerifiedLanes.pinnedCore()&&NightmareDiscovery.hasDigest("trnightmare",
                    "46b7164fdbbc01e3261d85f8fd967133ae0f9ac3aa4bb1e479c797ae85db0fd0");}
            catch(java.io.IOException|java.security.GeneralSecurityException|RuntimeException|LinkageError ex){return false;}
        }
    }

    static NightmareChargedReleases adapter(ManasSkillInstance i){
        if(!Settings.enabled||!Settings.verifiedDefaults||Settings.legacyNativeAdapters||!Settings.nightmareChargedReleases||
            i==null||i.getSkillId()==null||!i.getSkillId().getNamespace().equals("trnightmare")||
            i.getModes()!=1||!Pin.OK)return null;
        for(var route:values())if(route.id.equals(i.getSkillId())&&route.provider.equals(i.getSkill().getClass().getName()))return route;
        return null;
    }
    @Override public int mode(){return 0;}
    @Override public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    @Override public LivingEntity select(Mob who,ManasSkillInstance i){return who.getTarget();}
    @Override public double range(Mob a,ManasSkillInstance i){
        double nativeRange=nativeRange();
        return Double.isFinite(nativeRange)?Math.max(0D,Math.min(24D,nativeRange)):0D;
    }
    private double nativeRange(){return switch(this){
        case PYRE -> ConfigRegistry.getConfig(NightmareBattlewillConfig.class).OniPyre.range;
        case METEOR -> ConfigRegistry.getConfig(NightmareTrueDragonMagicConfig.class).Earthstar.MeteorDrop.aimRange;
        case BANISH -> 30D;
    };}
    @Override public int castTicks(Mob a,ManasSkillInstance i){
        if(adapter(i)!=this)return -1;
        int ticks=this==PYRE?ConfigRegistry.getConfig(NightmareBattlewillConfig.class).OniPyre.chargeTimeTicks:
            ((Magic)i.getSkill()).getCastingTime(i,a);
        return ticks>0 && ticks<=200?ticks:-1;
    }
    @Override public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){
        if(adapter(i)!=this||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()||
            !(t instanceof Mob)||w.getEntity(t.getUUID())!=t||w.getEntity(a.getUUID())!=a||
            !t.isAlive()||!a.isAlive()||a.isRemoved()||t.isRemoved()||a.isNoAi()||a.getTarget()!=t||
            Combat.operatorDisabled(a)||StockCastOwnership.blocksAci(a)||!Combat.ordinaryMovementMob(a)||
            a.isPassenger()||a.isVehicle()||t.level()!=w||Combat.friendly(a,t)||!a.canAttack(t)||!a.hasLineOfSight(t)||
            !i.canInteractSkill(a)||!i.canActivateSkill(a,0)||i.onCoolDown(0)||i.isTemporarySkill()||
            i.isSubInstance()||i.getParentSkill()!=null||i.shouldRemove()||castTicks(a,i)<0)return false;
        var book=SkillAPI.getSkillsFrom(a);double r=range(a,i);
        return book!=null&&book==i.getOwningStorage()&&book.getSkill(id).orElse(null)==i&&r>0&&a.distanceToSqr(t)<=r*r;
    }
    private boolean targetAtRelease(Mob a,LivingEntity t){
        double r=nativeRange();
        if(!(r>0)||r>96||!Double.isFinite(r))return false;
        if(this==PYRE){
            // Stock collects *all* live non-allies, charges AP per pillar and falls back to a block if empty.
            // Admit only a single exact original target; never let an empty or expanded roster substitute.
            var roster=a.level().getEntitiesOfClass(LivingEntity.class,a.getBoundingBox().inflate(r),
                    e->e!=a&&e.isAlive()&&!e.isAlliedTo(a));
            if(roster.size()!=1||roster.getFirst()!=t)return false;
            double ap=ConfigRegistry.getConfig(NightmareBattlewillConfig.class).OniPyre.auraCostPerPillar;
            var ep=TensuraStorages.getExistenceFrom(a);
            return ep!=null&&Double.isFinite(ap)&&ap>=0&&Double.isFinite(ep.getAura())&&ep.getAura()>=ap;
        }
        // Same aiming args as both providers. If the native ray misses, both fall back to Mob.getTarget().
        var ray=ObjectSelectionHelper.getTargetingEntity(LivingEntity.class,a,r,1.5D,true,true,true);
        return (ray==null?a.getTarget():ray)==t;
    }
    private MobEffectInstance transientChant(Mob a){return switch(this){
        case METEOR -> a.getEffect(NightmareMobEffects.EARTHSTAR_CHANT);
        case BANISH -> a.getEffect(TensuraMobEffects.getReference(TensuraMobEffects.MOVEMENT_INTERFERENCE));
        case PYRE -> null;
    };}
    // A weak-key native handle is not retained after cancellation; the two native chant indicators expire
    // naturally in at most 6/2 ticks. Never remove an effect belonging to another caster or unrelated ability.
    private record Hold(int next,int duration,MobEffectInstance indicator,int amplifier){}
    private static final WeakHashMap<TickingSkill,Hold> LEASES=new WeakHashMap<>();
    boolean advance(Mob a,LivingEntity t,ManasSkillInstance i,TickingSkill key,BooleanSupplier hold,Runnable release){
        int age=key.getDuration(),end=castTicks(a,i);var previous=LEASES.remove(key);
        var before=transientChant(a);
        if(age<0||end<1||age>end||!eligible(a,t,i))return false;
        if(age==0){if(previous!=null||before!=null)return false;}
        else if(previous==null||previous.next()!=age||previous.duration()!=end||
                before!=null&&(before!=previous.indicator()||before.getAmplifier()!=previous.amplifier()))return false;
        if(age==end){
            if(!targetAtRelease(a,t))return false;
            // Marks/removes exactly the one matching native input and re-checks canActivateSkill in Manas.
            release.run();
            return false;
        }
        if(!hold.getAsBoolean())return false;
        var after=transientChant(a);
        LEASES.put(key,new Hold(age+1,end,after,after==null?-1:after.getAmplifier()));
        return true;
    }
}
