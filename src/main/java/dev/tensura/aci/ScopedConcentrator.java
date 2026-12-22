package dev.tensura.aci;

import com.github.hvnbael.trnightmare.config.ability.skill.NightmareExtraSkillConfig;
import com.github.hvnbael.trnightmare.util.TRNHelper;
import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.manascore.skill.impl.SkillStorage;
import io.github.manasmods.tensura.ability.TensuraSkill;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.storage.ep.IExistence;
import io.github.manasmods.tensura.util.EnergyHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Zombie;
import java.util.function.Supplier;

/** Native Concentrator reserve pulse only on an already scheduled original combat cycle. */
public final class ScopedConcentrator {
    public static final String TYPE="com.github.hvnbael.trnightmare.ability.skill.extra.ConcentratorSkill";
    private static final ResourceLocation ID=ResourceLocation.parse("trnightmare:concentrator");
    public interface Woven{}
    private static final class Pin {
        static final boolean OK=VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()
            &&OfflinePackProjectileProfile.matchesManifest("/aci/profiles/skeleton-250.sha256",68);
    }
    private static final class Call {
        final GoblinEntity a;final Zombie foe;final ManasSkillInstance i;final SkillStorage book;
        final ServerLevel world;final IExistence ep;final double magic,aura,base,max,after;
        final CompoundTag original,empty=new CompoundTag();Boolean arm;
        boolean owns,foreign,authorized,entered,written;
        Call(GoblinEntity a,Zombie foe,ManasSkillInstance i,SkillStorage book,IExistence ep){
            this.a=a;this.foe=foe;this.i=i;this.book=book;this.ep=ep;
            world=(ServerLevel)a.level();magic=ep.getMagicule();aura=ep.getAura();base=TRNHelper.getBaseMaxMagicule(a);
            max=EnergyHelper.getMaxMagicule(a);after=Math.min(base,magic+max*(.5D/100D));original=i.getTag();
        }
    }
    private static final ThreadLocal<Call> FLOW=new ThreadLocal<>();
    private static boolean enabled(){
        return Settings.enabled&&Settings.verifiedDefaults&&Settings.scopedConcentrator&&!Settings.legacyNativeAdapters&&Pin.OK;
    }
    private static boolean config(){
        var c=(NightmareExtraSkillConfig)ConfigRegistry.getConfig(NightmareExtraSkillConfig.class);
        return c!=null&&c.Concentrator!=null&&c.Concentrator.magiculeRegenPercent==.5D;
    }
    private static boolean exact(Call f){
        return SkillAPI.getSkillsFrom(f.a)==f.book&&f.book.getSkill(ID).orElse(null)==f.i;
    }
    private static boolean original(Call f){
        var a=f.a;var t=f.foe;var w=f.world;var i=f.i;
        return enabled()&&config()&&w.getServer().isSameThread()&&a.getClass()==GoblinEntity.class&&t.getClass()==Zombie.class
            &&a.level()==w&&t.level()==w&&w.getEntity(a.getUUID())==a&&w.getEntity(t.getUUID())==t&&a.isAlive()&&t.isAlive()
            &&!a.isRemoved()&&!t.isRemoved()&&!a.isNoAi()&&!t.isNoAi()&&!a.isBaby()&&!t.isBaby()
            &&!a.isVehicle()&&!t.isVehicle()&&!a.isPassenger()&&!t.isPassenger()&&a.onGround()&&t.onGround()
            &&!a.isInLiquid()&&!t.isInLiquid()&&!a.isSleeping()&&!a.isUsingItem()&&!a.isShiftKeyDown()&&!a.hasInfiniteMaterials()
            &&a.getTarget()==t&&t.getTarget()==a&&a.canAttack(t)&&t.canAttack(a)&&a.distanceToSqr(t)<=36D&&a.hasLineOfSight(t)
            &&w.getNearestPlayer(a,48D)==null&&w.getNearestPlayer(t,48D)==null&&Combat.ordinaryMovementMob(a)&&!Combat.operatorDisabled(a)
            &&!StockCastOwnership.blocksAci(a)&&!SpellcraftPriority.blocks(a)&&!NativeOrigins.changing(a)&&!NativeOrigins.changing(t)
            &&NativeOwnership.confirmedUnowned(a)&&NativeOwnership.confirmedUnowned(t)&&NativeOwnership.singleOwnerLane(a,t,null)
            &&!SerpentLance.summoned(a)&&!SerpentLance.summoned(t)&&exact(f)&&f.book.getHeldSkills().isEmpty()
            &&!i.shouldRemove()&&!i.isTemporarySkill()&&!i.isSubInstance()&&i.getParentSkill()==null&&!i.onCoolDown(0)&&i.canInteractSkill(a)
            &&Double.isFinite(i.getMastery())&&i.getMastery()>=0D&&TensuraStorages.getExistenceFrom(a)==f.ep
            &&i.getTag()==f.original&&(f.original==null||!f.original.getBoolean("Handled"))
            &&Double.isFinite(f.magic)&&Double.isFinite(f.aura)&&Double.isFinite(f.base)&&Double.isFinite(f.max)
            &&f.magic>=0D&&f.aura>=0D&&f.base>0D&&f.max>0D&&f.after>f.magic;
    }
    private static boolean clean(Call f){
        return original(f)&&f.ep.getMagicule()==f.magic&&f.ep.getAura()==f.aura&&
            TRNHelper.getBaseMaxMagicule(f.a)==f.base&&EnergyHelper.getMaxMagicule(f.a)==f.max;
    }
    private static boolean owns(Call f){return FLOW.get()==f&&f.owns&&!f.foreign&&exact(f)&&f.i.isToggled();}
    public static void nativeTick(ManasSkillInstance i,LivingEntity a,Runnable stock){
        if(!enabled()||FLOW.get()!=null||i==null||!ID.equals(i.getSkillId())||i.isToggled()||i.getModes()!=1
            ||!(i instanceof ScopedMeleeMitigation.BitWoven)||!(i.getSkill() instanceof Woven)||!TYPE.equals(i.getSkill().getClass().getName())
            ||!(i.getSkill() instanceof TensuraSkill k)||k.getMagiculeCost(a,i,0)!=0D||k.getAuraCost(a,i,0)!=0D
            ||!(a instanceof GoblinEntity g)||!(g.getTarget() instanceof Zombie t)||!(a.level() instanceof ServerLevel w)
            ||w.getServer().getTickCount()%100!=0){stock.run();return;}
        var b=SkillAPI.getSkillsFrom(a);var ep=TensuraStorages.getExistenceFrom(a);
        if(b==null||ep==null){stock.run();return;}
        var f=new Call(g,t,i,b,ep);if(!clean(f)){stock.run();return;}
        FLOW.set(f);
        try{
            if(ExtraToggles.change(g,b,i,true,()->{if(!clean(f)||i.isToggled()||f.foreign)return false;f.arm=true;return true;})
                &&owns(f)&&clean(f)){
                f.authorized=true;stock.run();
            }
        }finally{
            try{
                if(owns(f)&&!ExtraToggles.change(g,b,i,false,()->{if(!owns(f))return false;f.arm=false;return true;})&&owns(f)){
                    f.arm=false;i.setToggled(false);b.checkAndMarkDirty(i);
                }
            }finally{
                try{
                    if(owns(f)){f.arm=false;i.setToggled(false);b.checkAndMarkDirty(i);}
                }finally{FLOW.remove();}
            }
        }
    }
    public static void body(ManasSkillInstance i,LivingEntity a,Runnable stock){
        var f=FLOW.get();if(f==null||f.a!=a||f.i!=i){stock.run();return;}
        if(!f.entered&&f.authorized&&owns(f)&&clean(f)){f.entered=true;stock.run();}
    }
    public static CompoundTag handled(ManasSkillInstance i,Supplier<CompoundTag> stock){
        var f=FLOW.get();return f==null||f.i!=i||!f.entered?stock.get():f.original==null?f.empty:stock.get();
    }
    public static void credit(IExistence ep,double value,ManasSkillInstance i,LivingEntity a,boolean handled,Runnable stock){
        var f=FLOW.get();if(f==null||f.a!=a||f.i!=i){stock.run();return;}
        if(handled||!f.entered||f.written||!owns(f)||ep!=f.ep||!clean(f)||!Double.isFinite(value)||value!=f.after)return;
        f.written=true;stock.run();
    }
    public static void dirty(IExistence ep,ManasSkillInstance i,LivingEntity a,Runnable stock){
        var f=FLOW.get();if(f==null||f.a!=a||f.i!=i||f.written&&f.ep==ep)stock.run();
    }
    public static void bit(ManasSkillInstance i,boolean value,boolean setter,Runnable stock){
        var f=FLOW.get();
        if(f!=null&&f.i==i){
            if(!f.foreign&&setter&&f.arm!=null&&f.arm==value){f.owns=value;f.arm=null;}
            else{f.foreign=true;f.owns=false;f.arm=null;}
        }
        stock.run();
    }
    public static boolean saveBit(ManasSkillInstance i,String key,boolean value){
        var f=FLOW.get();return value&&(f==null||f.i!=i||!f.owns||f.foreign||!"Toggled".equals(key));
    }
    private ScopedConcentrator(){}
}
