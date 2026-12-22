package dev.tensura.aci;

import com.github.hvnbael.trnightmare.config.ability.skill.NightmareUltSkillConfig;
import com.github.hvnbael.trnightmare.config.ability.skill.NightmareUniqueSkillConfig;
import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.manascore.skill.impl.SkillStorage;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.EnergyHelper;
import java.util.function.BooleanSupplier;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.*;

/** Borrow ON only inside the already-dispatched provider callback for a fresh hostile debuff. */
public final class ScopedFortunePurge {
    private ScopedFortunePurge(){}
    private static final ResourceLocation SHRINE=ResourceLocation.parse("trnightmare:soul_shrine"), SEA=ResourceLocation.parse("trnightmare:leviathan"),
        ABYSS=ResourceLocation.parse("trnightmare:cthulhu");
    static final ThreadLocal<Lease> RUN=new ThreadLocal<>();
    private static boolean enabled(boolean shrine){
        return (shrine?Settings.scopedShrineImmunity:Settings.scopedFortunePurge)&&Settings.enabled&&Settings.verifiedDefaults&&!Settings.legacyNativeAdapters
            &&VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()&&OfflinePackProjectileProfile.matches();
    }
    private static boolean configured(boolean sea,String id){
        var cfg=(NightmareUltSkillConfig)ConfigRegistry.getConfig(NightmareUltSkillConfig.class);
        if(cfg==null)return false;
        if(sea){
            var c=cfg.Leviathan;
            return c!=null&&c.fortunePurgeCost==1000D&&c.LeviathanEffectPurge!=null&&c.LeviathanEffectPurge.contains(id);
        }
        var c=cfg.Cthulhu;
        return c!=null&&c.fortunePurgeCost==1000D&&c.CthulhuEffectPurge!=null&&c.CthulhuEffectPurge.contains(id);
    }
    static abstract class Lease {
        final ManasSkillInstance i;
        final GoblinEntity a;
        final Mob t;
        final ResourceLocation id;
        final SkillStorage book;
        final ServerLevel level;
        final long tick;

        Boolean expect;
        boolean borrowed,foreign;
        Lease(ManasSkillInstance i,GoblinEntity a,Mob t,ServerLevel level,SkillStorage book){
            this.i=i;this.a=a;this.t=t;id=i.getSkillId();this.level=level;this.book=book;
            tick=level.getGameTime();
        }
        boolean current(){
            return SkillAPI.getSkillsFrom(a)==book&&book.getSkill(id).orElse(null)==i;
        }
        boolean owns(){return RUN.get()==this&&borrowed&&!foreign&&i.isToggled()&&current();}
        void retire(){
            if(!owns())return;
            try{
                ExtraToggles.change(a,book,i,false,()->{if(!owns())return false;expect=false;return true;});
            }finally{
                if(owns()){
                    expect=false;i.setToggled(false);i.onToggleOff(a);book.checkAndMarkDirty(i);
                }
            }
        }
    }
    private static final class Frame extends Lease {
        final Changeable<MobEffectInstance> incoming;
        final MobEffectInstance original;
        final boolean sea;
        boolean inside,attempted;
        Frame(ManasSkillInstance i,GoblinEntity a,Mob t,Changeable<MobEffectInstance> p,ServerLevel level,SkillStorage book){
            super(i,a,t,level,book);incoming=p;original=p.get();sea=SEA.equals(id);
        }
        boolean eligible(){
            boolean shrine=SHRINE.equals(id);
            if(foreign||!enabled(shrine)||a.level()!=level||level.getGameTime()!=tick||!level.getServer().isSameThread()
                ||level.getEntity(a.getUUID())!=a||level.getEntity(t.getUUID())!=t||a.isBaby()||t.isBaby()
                ||a.isPassenger()||a.isVehicle()||t.isPassenger()||t.isVehicle()||a.isSleeping()||a.isInvulnerable()
                ||t.isInvulnerable()||level.getNearestPlayer(a,64)!=null||level.getNearestPlayer(t,64)!=null
                ||!ScopedNightmareSlotReactions.ordinary(a,t)||!Combat.eligibleBaseDelayedAttack(a,t)
                ||!a.hasLineOfSight(t)||a.distanceToSqr(t)>144||!current()||book.getSkill(sea?ABYSS:SEA).isPresent()
                ||!book.getHeldSkills().isEmpty()||book.getLearnedSkills().stream().anyMatch(x->x!=i&&x.isToggled())
                ||i.isTemporarySkill()||i.isSubInstance()||i.shouldRemove()||i.getModes()!=(shrine?2:sea?5:3)
                ||!Double.isFinite(i.getMastery())||i.getMastery()<0||!i.canInteractSkill(a)||!i.canBeToggled(a)
                ||a.getPersistentData().getBoolean(sea?"leviathan_crushing_on":"cthulhu_crushing_on")
                ||!incoming.isPresent()||incoming.get()!=original||original.getDuration()<=0||original.getAmplifier()<0)return false;
            for(int m=0;m<i.getModes();m++)if(i.onCoolDown(m))return false;
            var type=original.getEffect();
            if(shrine){
                if(book.getSkill(ABYSS).isPresent()||a.hasEffect(type)||!t.isAlive())return false;
                if(!i.getSkill().getClass().getName().equals("com.github.hvnbael.trnightmare.ability.skill.unique.SoulShrineSkill"))return false;
                String name=type.unwrapKey().map(key->key.location().toString()).orElse("");
                if(!"tensura:black_burn".equals(name)&&!"tensura:spatial_blockade".equals(name)
                    &&!"tensura:soul_drain".equals(name))return false;
                var cfg=(NightmareUniqueSkillConfig)ConfigRegistry.getConfig(NightmareUniqueSkillConfig.class);
                return cfg!=null&&cfg.SoulShrine!=null&&cfg.SoulShrine.effectImmunities!=null
                    &&cfg.SoulShrine.effectImmunities.contains(name);
            }
            if(a.hasEffect(type)||!((t.getClass()==CaveSpider.class&&type.is(MobEffects.POISON))
                ||(t.getClass()==WitherSkeleton.class&&type.is(MobEffects.WITHER))
                ||(t.getClass()==Husk.class&&type.is(MobEffects.HUNGER))
                ||(t.getClass()==Stray.class&&type.is(MobEffects.MOVEMENT_SLOWDOWN))))return false;
            var ep=TensuraStorages.getExistenceFrom(a);
            return ep!=null&&Double.isFinite(ep.getMagicule())&&ep.getMagicule()>=1000D
                &&type.unwrapKey().map(key->configured(sea,key.location().toString())).orElse(false);
        }
    }
    public static boolean response(Object provider,ManasSkillInstance i,LivingEntity actor,Entity source,
                                   Changeable<MobEffectInstance> p,BooleanSupplier nativeCall){
        var running=RUN.get();
        if(running!=null)return running.i==i&&!running.foreign||nativeCall.getAsBoolean();
        boolean shrine=i!=null&&SHRINE.equals(i.getSkillId());
        if(!(shrine?Settings.scopedShrineImmunity:Settings.scopedFortunePurge)||!(actor instanceof GoblinEntity a)||a.getClass()!=GoblinEntity.class
            ||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()||!(source instanceof Mob t)
            ||i==null||i.isToggled()||p==null||!p.isPresent()||provider!=i.getSkill()
            ||(!shrine&&!SEA.equals(i.getSkillId())&&!ABYSS.equals(i.getSkillId())))return nativeCall.getAsBoolean();
        var book=SkillAPI.getSkillsFrom(a);
        if(book==null)return nativeCall.getAsBoolean();
        var f=new Frame(i,a,t,p,w,book);
        RUN.set(f);
        try{
            if(f.eligible()&&ExtraToggles.change(a,book,i,true,()->{
                if(i.isToggled()||!f.eligible())return false;
                f.expect=true;return true;
            })&&f.owns()){
                if(!f.eligible())return true;
                f.inside=true;
            }
            try{return nativeCall.getAsBoolean();}finally{f.inside=false;}
        }finally{try{f.retire();}finally{RUN.remove();}}
    }
    public static boolean payment(LivingEntity a,Entity recipient,double amount,boolean simulate,
                                  EnergyHelper.DrainType drain,EnergyHelper.GainType gain,BooleanSupplier original){
        if(!(RUN.get() instanceof Frame f)||f.a!=a||f.foreign||!f.borrowed)return original.getAsBoolean();
        if(!f.inside||f.attempted||!f.owns()||recipient!=null||amount!=1000D||simulate
            ||drain!=EnergyHelper.DrainType.MAGICULE||gain!=EnergyHelper.GainType.NONE||!f.eligible())return false;
        f.attempted=true;
        return original.getAsBoolean();
    }
    public static void setter(ManasSkillInstance i,boolean on){
        var f=RUN.get();if(f==null||f.i!=i)return;
        if(!f.foreign&&f.expect!=null&&f.expect==on){f.expect=null;f.borrowed=on;return;}
        restored(i);
    }
    public static void restored(ManasSkillInstance i){
        var f=RUN.get();if(f!=null&&f.i==i){f.expect=null;f.foreign=true;f.borrowed=false;}
    }
    public static boolean serialized(ManasSkillInstance i,String key,boolean value){
        var f=RUN.get();return value&&(f==null||f.i!=i||!f.borrowed||f.foreign||!"Toggled".equals(key));
    }
}
