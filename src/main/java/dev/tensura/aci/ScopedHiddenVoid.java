package dev.tensura.aci;

import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.ability.skill.Skill;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.EnergyHelper;
import java.lang.ref.WeakReference;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Zombie;

/** One real first held frame. Never synthesize a duration or directly clear a target. */
public enum ScopedHiddenVoid implements AciApi.Adapter {
    INPUT;
    public interface PaymentHook {}
    public interface SweepHook {}
    public static final String TYPE="com.github.hvnbael.trnightmare.ability.skill.intrinsic.HiddenVoid";
    private static final ResourceLocation ID=ResourceLocation.parse("trnightmare:hidden_void");
    private record Hold(WeakReference<Zombie> foe,WeakReference<Object> active){}
    private record Applied(WeakReference<Zombie> foe,WeakReference<MobEffectInstance> effect,
                           WeakReference<ManasSkillInstance> learned,long created){}
    private static final WeakHashMap<Mob,Hold> HOLDS=new WeakHashMap<>();
    private static final WeakHashMap<Mob,Applied> APPLIED=new WeakHashMap<>();
    private static final WeakHashMap<Mob,Long> NEXT=new WeakHashMap<>();
    private static final class Frame {
        final Mob actor; final Zombie foe; final ManasSkillInstance learned;
        boolean entered,attempted;
        Frame(Mob a,Zombie t,ManasSkillInstance i){actor=a;foe=t;learned=i;}
    }
    private static final ThreadLocal<Frame> CURRENT=new ThreadLocal<>();
    private static final class Rates {
        static boolean exact(){
            var root=ConfigRegistry.getConfig(com.github.hvnbael.trnightmare.config.ability.skill.NightmareIntrinsicSkillConfig.class);
            if(root==null||root.HiddenVoid==null)return false;
            var cfg=root.HiddenVoid;
            return cfg.heldMagiculeCheckInterval==20&&cfg.magiculeCostPerCheck==100&&
                cfg.concealmentDurationTicks==5&&cfg.concealmentAmplifier==1;
        }
    }
    static boolean matches(ManasSkillInstance i){
        return Settings.scopedHiddenVoid&&Settings.enabled&&Settings.verifiedDefaults&&!Settings.legacyNativeAdapters&&
            i!=null&&ID.equals(i.getSkillId())&&i.getSkill() instanceof PaymentHook&&TYPE.equals(i.getSkill().getClass().getName())&&
            VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()&&OfflinePackProjectileProfile.matches()&&
            TensuraMobEffects.getReference(TensuraMobEffects.PRESENCE_CONCEALMENT).value() instanceof SweepHook&&Rates.exact();
    }
    private static boolean isolated(ServerLevel w,Mob a,Zombie t){
        return t!=null&&t.getClass()==Zombie.class&&w.getEntity(a.getUUID())==a&&w.getEntity(t.getUUID())==t&&
            (a.getClass()==GoblinEntity.class||VerifiedLanes.fieldResponseFighter(a,t))&&
            !a.isBaby()&&!t.isBaby()&&!a.isInvulnerable()&&!t.isInvulnerable()&&!a.isShiftKeyDown()&&
            !a.isUsingItem()&&!a.isSleeping()&&!a.isPassenger()&&!a.isVehicle()&&!t.isPassenger()&&!t.isVehicle()&&
            a.distanceToSqr(t)<=100&&a.hasLineOfSight(t)&&!SpellcraftPriority.blocks(a)&&
            !StockCastOwnership.blocksAci(t)&&ScopedNightmareSlotReactions.ordinary(a,t)&&
            Combat.eligibleBaseDelayedAttack(a,t)&&w.players().stream().noneMatch(p->p.distanceToSqr(a)<=4096||p.distanceToSqr(t)<=4096)&&
            w.getEntitiesOfClass(Mob.class,a.getBoundingBox().inflate(41),m->m!=a&&m!=t).isEmpty();
    }
    private static boolean legal(Mob a,Zombie t,ManasSkillInstance i){
        if(!matches(i)||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()||
            w.getGameTime()<NEXT.getOrDefault(a,0L)||a.hasInfiniteMaterials()||!(a.getHealth()>0&&a.getHealth()<=a.getMaxHealth()*.40F)||
            i.isTemporarySkill()||i.isToggled()||i.isSubInstance()||i.shouldRemove()||i.getModes()!=1||
            !Double.isFinite(i.getMastery())||i.getMastery()<0||i.onCoolDown(0)||
            !i.canInteractSkill(a)||!i.canActivateSkill(a,0)||!(i.getSkill() instanceof Skill s)||
            s.getMagiculeCost(a,i,0)!=100||s.getAuraCost(a,i,0)!=0||
            a.hasEffect(TensuraMobEffects.getReference(TensuraMobEffects.PRESENCE_CONCEALMENT))||
            a.getAttribute(TensuraAttributes.PRESENCE_CONCEALMENT)==null||!isolated(w,a,t))return false;
        var bag=SkillAPI.getSkillsFrom(a);
        var ep=TensuraStorages.getExistenceFrom(a);
        double max=EnergyHelper.getMaxMagicule(a);
        double hidden=a.getAttributeValue(TensuraAttributes.PRESENCE_CONCEALMENT);
        double sense=t.getAttributeValue(TensuraAttributes.PRESENCE_SENSE);
        return bag!=null&&bag.getOwner()==a&&bag.getSkill(ID).orElse(null)==i&&bag.getLearnedSkills().size()<=128&&
            bag.getLearnedSkills().stream().noneMatch(x->x.isToggled())&&ep!=null&&Double.isFinite(ep.getMagicule())&&
            Double.isFinite(max)&&max>0&&ep.getMagicule()>=100+Math.max(1,max*.1)&&
            Double.isFinite(hidden)&&hidden>=0&&hidden<1&&Double.isFinite(sense)&&sense<=hidden+2;
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        return a.getTarget() instanceof Zombie t&&legal(a,t,i);
    }
    public AciApi.Role role(){return AciApi.Role.BUFF;}
    public int mode(){return 0;}
    public boolean selfOnly(){return true;}
    public int castTicks(Mob a,ManasSkillInstance i){return 1;}
    public double range(Mob a,ManasSkillInstance i){return 1;}
    public double priority(){return 71;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a;}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return t==a&&candidate(a,i);}
    static boolean start(Mob a,LivingEntity enemy,ManasSkillInstance i,int key,BooleanSupplier press){
        var bar=TensuraStorages.getAbilityFrom(a);
        if(!(enemy instanceof Zombie t)||bar==null||!bar.isAbilityInActivePreset(key,i.getSkill(),0)||
            !legal(a,t,i)||!press.getAsBoolean())return false;
        var book=SkillAPI.getSkillsFrom(a);
        if(book==null||book.getHeldSkills().size()!=1||!legal(a,t,i))return false;
        var h=book.getHeldSkills().iterator().next();
        if(!h.matches(i.getSkill(),0,key)||h.getDuration()!=0)return false;
        HOLDS.put(a,new Hold(new WeakReference<>(t),new WeakReference<>(h)));
        return true;
    }
    static void finish(Mob a){HOLDS.remove(a);}
    static boolean pulse(Mob a,ManasSkillInstance i,Object h,int key,int age,BooleanSupplier stock,Runnable release){
        var hold=HOLDS.remove(a);
        var bar=TensuraStorages.getAbilityFrom(a);
        var book=SkillAPI.getSkillsFrom(a);
        if(CURRENT.get()!=null||hold==null||hold.active.get()!=h||age!=0||bar==null||
            !bar.isAbilityInActivePreset(key,i.getSkill(),0)||book==null||book.getHeldSkills().size()!=1||
            book.getHeldSkills().iterator().next()!=h)return false;
        var foe=hold.foe.get();
        if(!legal(a,foe,i))return false;
        var f=new Frame(a,foe,i);
        CURRENT.set(f);
        try{stock.getAsBoolean();}
        finally{
            CURRENT.remove();
            if(f.entered)NEXT.put(a,a.level().getGameTime()+100);
            if(book.getSkill(ID).orElse(null)==i&&book.getHeldSkills().stream().anyMatch(x->x==h))release.run();
        }
        return false;
    }
    public static boolean enter(ManasSkillInstance i,LivingEntity actor,int age,int mode){
        var f=CURRENT.get();
        if(f==null||actor!=f.actor)return true;
        if(f.entered||age!=0||mode!=0||i!=f.learned)return false;
        f.entered=true;
        return legal(f.actor,f.foe,i);
    }
    public static boolean install(LivingEntity a,MobEffectInstance effect,BooleanSupplier nativeInstall){
        var f=CURRENT.get();
        if(f==null||f.actor!=a)return nativeInstall.getAsBoolean();
        if(!f.entered||f.attempted)return false;
        f.attempted=true;
        if(effect==null||effect.getDuration()!=5||effect.getAmplifier()!=1||
            !effect.is(TensuraMobEffects.getReference(TensuraMobEffects.PRESENCE_CONCEALMENT))||
            !(a.level() instanceof ServerLevel w)||!isolated(w,f.actor,f.foe)||a.hasEffect(effect.getEffect()))return false;
        boolean added=nativeInstall.getAsBoolean();
        if(added&&a.getEffect(effect.getEffect())==effect)
            APPLIED.put(f.actor,new Applied(new WeakReference<>(f.foe),new WeakReference<>(effect),new WeakReference<>(f.learned),w.getGameTime()));
        return added;
    }
    public static boolean allowSweep(LivingEntity actor,double radius){
        if(!(actor instanceof Mob a)||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread())return true;
        var p=APPLIED.remove(a);
        if(p==null)return true;
        var current=a.getEffect(TensuraMobEffects.getReference(TensuraMobEffects.PRESENCE_CONCEALMENT));
        if(current==null||p.effect.get()!=current||current.getAmplifier()!=1||current.getDuration()!=5)return true;
        var bag=SkillAPI.getSkillsFrom(a);
        var learned=p.learned.get();
        return radius==40&&w.getGameTime()>=p.created&&w.getGameTime()-p.created<=2&&
            matches(learned)&&bag!=null&&bag.getSkill(ID).orElse(null)==learned&&isolated(w,a,p.foe.get());
    }
}

