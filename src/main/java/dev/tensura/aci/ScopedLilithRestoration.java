package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.ability.TensuraSkill;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.EnergyHelper;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Zombie;

/** One provider-owned restoration press. Never changes the learned selector or writes barrier points. */
public enum ScopedLilithRestoration implements AciApi.Adapter {
    HEALTH, MAGICULE;
    public interface Woven {}
    public static final String TYPE="com.github.hvnbael.trnightmare.ability.skill.ultimate.LilithSkill";
    private static final ResourceLocation ID=ResourceLocation.parse("trnightmare:lilith");
    private static final String POINTS="trnightmare_lilith_barrier_points", SELECT="trnightmare_lilith_recovery_mode";
    private static final WeakHashMap<Mob,Long> NEXT=new WeakHashMap<>();
    private static final ThreadLocal<Attempt> RUN=new ThreadLocal<>();
    private static final class Attempt {
        final Mob actor;final LivingEntity foe;final ManasSkillInstance i;final int key;
        final ScopedLilithRestoration route;boolean checking,entered;
        Attempt(Mob a,LivingEntity t,ManasSkillInstance i,int k,ScopedLilithRestoration r){
            actor=a;foe=t;this.i=i;key=k;route=r;
        }
    }
    static ScopedLilithRestoration adapter(ManasSkillInstance i){
        if(!Settings.scopedLilithRestoration||!Settings.enabled||!Settings.verifiedDefaults||Settings.legacyNativeAdapters||
            i==null||!ID.equals(i.getSkillId())||!(i.getSkill() instanceof Woven)||!TYPE.equals(i.getSkill().getClass().getName())||
            !VerifiedLanes.pinnedCore()||!StockCastOwnership.pinnedPair()||!OfflinePackProjectileProfile.matches())return null;
        var tag=i.getTag();
        if(tag==null||!tag.contains(POINTS,Tag.TAG_DOUBLE)||tag.contains(SELECT)&&!tag.contains(SELECT,Tag.TAG_INT))return null;
        return switch(tag.getInt(SELECT)){case 0->HEALTH;case 1->MAGICULE;default->null;};
    }
    private boolean legal(Mob a,LivingEntity enemy,ManasSkillInstance i){
        if(adapter(i)!=this||a.getClass()!=GoblinEntity.class||!(enemy instanceof Zombie t)||t.getClass()!=Zombie.class||
            !(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t||
            a.isBaby()||t.isBaby()||a.isShiftKeyDown()||a.isSleeping()||a.isUsingItem()||a.isPassenger()||a.isVehicle()||
            t.isPassenger()||t.isVehicle()||a.isInvulnerable()||t.isInvulnerable()||a.distanceToSqr(t)>100||!a.hasLineOfSight(t)||
            w.getNearestPlayer(a,64)!=null||w.getNearestPlayer(t,64)!=null||SpellcraftPriority.blocks(a)||
            !ScopedNightmareSlotReactions.ordinary(a,t)||!Combat.eligibleBaseDelayedAttack(a,t)||
            !i.isToggled()||i.isTemporarySkill()||i.isSubInstance()||i.shouldRemove()||!Double.isFinite(i.getMastery())||
            i.getMastery()<0||i.getModes()!=2||i.onCoolDown(0)||i.onCoolDown(1)||!i.canInteractSkill(a)||!i.canActivateSkill(a,0)||
            !(i.getSkill() instanceof TensuraSkill k)||k.getMagiculeCost(a,i,0)!=0||k.getAuraCost(a,i,0)!=0)return false;
        var bag=SkillAPI.getSkillsFrom(a);var ep=TensuraStorages.getExistenceFrom(a);var fx=TensuraStorages.getEffectFrom(a);
        if(bag==null||bag.getSkill(ID).orElse(null)!=i||ep==null||fx==null||fx.getSeveranceAmount()!=0||
            !Double.isFinite(ep.getMagicule())||ep.getMagicule()<0||!Double.isFinite(ep.getAura())||
            i.getTag()==null||i.getTag().getLong("tk_lilith_broken_until")>w.getGameTime())return false;
        double points=i.getTag().getDouble(POINTS),hp=a.getHealth(),max=a.getMaxHealth();
        if(!Double.isFinite(points)||!Double.isFinite(max)||!(hp>0&&hp<=max)||points<1||points>6*max)return false;
        if(this==HEALTH)return hp<max*.75&&max-hp>=1;
        double capacity=EnergyHelper.getMaxMagicule(a);
        return Double.isFinite(capacity)&&capacity>=1&&ep.getMagicule()<=capacity*.5&&points>=5*max;
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        var r=adapter(i);
        return r!=null&&a.level().getGameTime()>=NEXT.getOrDefault(a,0L)&&r.legal(a,a.getTarget(),i);
    }
    public AciApi.Role role(){return this==HEALTH?AciApi.Role.HEAL:AciApi.Role.BUFF;}
    public int mode(){return 0;}
    public boolean pressed(){return true;}
    public boolean selfOnly(){return true;}
    public int castTicks(Mob a,ManasSkillInstance i){return 0;}
    public double range(Mob a,ManasSkillInstance i){return 1;}
    public double priority(){return this==HEALTH?94:60;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a;}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return t==a&&adapter(i)==this&&candidate(a,i);}
    boolean press(Mob a,LivingEntity enemy,ManasSkillInstance i,int key,BooleanSupplier press){
        if(RUN.get()!=null||enemy!=a.getTarget()||!eligible(a,a,i))return false;
        var f=new Attempt(a,enemy,i,key,this);
        double before=i.getTag().getDouble(POINTS);
        RUN.set(f);
        try{
            return press.getAsBoolean()&&f.entered&&i.getTag()!=null&&i.getTag().getDouble(POINTS)<before;
        }finally{
            RUN.remove();
            if(f.entered)NEXT.put(a,a.level().getGameTime()+40);
        }
    }
    public static boolean enter(LivingEntity a,ManasSkillInstance i,int key,int mode){
        var f=RUN.get();
        if(f==null||a!=f.actor)return true;
        if(f.checking||f.entered||i!=f.i||mode!=0||key!=f.key)return false;
        f.checking=true;
        var bar=TensuraStorages.getAbilityFrom(a);
        if(bar==null||!bar.isAbilityInActivePreset(key,i.getSkill(),0)||!f.route.legal(f.actor,f.foe,i))return false;
        f.entered=true;
        return true;
    }
}
