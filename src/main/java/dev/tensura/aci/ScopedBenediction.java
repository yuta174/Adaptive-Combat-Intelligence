package dev.tensura.aci;

import com.github.hvnbael.trnightmare.ability.skill.unique.triskelion.TriskelionGrace;
import com.github.hvnbael.trnightmare.config.ability.skill.TriskelionConfig;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.TensuraSkill;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.EnergyHelper;
import io.github.manasmods.tensura.util.ObjectSelectionHelper;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;
import java.util.function.IntSupplier;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/** Genuine Triskelion held self recovery. Never creates an ally, an extra input, or a spiritron account. */
public enum ScopedBenediction implements AciApi.Adapter {
    INPUT;
    public static final String TYPE="com.github.hvnbael.trnightmare.ability.skill.unique.triskelion.TriskelionSkill";
    private static final ResourceLocation ID=ResourceLocation.parse("trnightmare:triskelion");
    private static final int END=60, CD=2;
    private static final double RAY=16D, PULSE=200D;
    public interface Hook {}
    private static final class Trust {static final boolean EXACT=OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11);}
    private static final class Declined extends RuntimeException{Declined(){super(null,null,false,false);}}
    private static final ThreadLocal<Frame> ACTIVE=new ThreadLocal<>();
    private static final Map<Mob,Frame> HOLDS=new WeakHashMap<>();
    private static final Map<Mob,Long> NEXT=new WeakHashMap<>();
    private static final class Frame{
        final Mob a,t;final ServerLevel w;final ManasSkillInstance i;final int key;
        int clock=-1,bills;boolean holding,entered,selection,attempted,paid,heal,cleanse,release,released;
        Frame(Mob a,Mob t,ManasSkillInstance i,int k){this.a=a;this.t=t;this.i=i;key=k;w=(ServerLevel)a.level();}
        boolean slot(){
            var b=TensuraStorages.getAbilityFrom(a);return b!=null&&b.isAbilityInActivePreset(key,i.getSkill(),0);
        }
    }
    public static ScopedBenediction adapter(ManasSkillInstance i){
        return Settings.enabled&&Settings.verifiedDefaults&&Settings.nightmaresMagic&&Settings.scopedBenediction&&!Settings.legacyNativeAdapters
            &&i!=null&&ID.equals(i.getSkillId())&&i.getSkill() instanceof Hook&&TYPE.equals(i.getSkill().getClass().getName())&&i.getModes()==4
            &&Trust.EXACT&&VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()?INPUT:null;
    }
    private static boolean configs(Mob a,ManasSkillInstance i){
        if(!(i.getSkill() instanceof TensuraSkill s)||s.getMagiculeCost(a,i,0)!=400D||s.getAuraCost(a,i,0)!=0D)return false;
        var c=TriskelionConfig.get();return c!=null&&c.benediction!=null&&c.benediction.costPerSecond==400D
            &&c.benediction.range==RAY&&c.benediction.healShare==.04D&&c.benediction.rampBonus==3D
            &&c.benediction.rampSeconds==5&&c.benediction.cooldownSeconds==CD&&Double.isFinite(c.masteredPower)&&c.masteredPower>=1D&&c.masteredPower<=4D;
    }
    private static boolean noAilment(Mob a){
        return !a.isOnFire()&&a.getActiveEffects().stream().noneMatch(e->e.getEffect().value().getCategory()==MobEffectCategory.HARMFUL);
    }
    static boolean pair(Mob a,Mob t,ManasSkillInstance i){
        if(adapter(i)==null||a.getClass()!=GoblinEntity.class||t.getClass()!=Zombie.class
            ||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()||t.level()!=w
            ||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t||!a.isAlive()||!t.isAlive()||a.isRemoved()||t.isRemoved()
            ||a.isBaby()||t.isBaby()||a.isNoAi()||t.isNoAi()||a.getTarget()!=t||t.getTarget()!=a
            ||a.isPassenger()||a.isVehicle()||a.isUsingItem()||a.isSleeping()||a.isShiftKeyDown()
            ||a.distanceToSqr(t)>100D||!a.hasLineOfSight(t)||a.hasInfiniteMaterials()||!Combat.eligibleBaseDelayedAttack(a,t)
            ||StockCastOwnership.blocksAci(a)||StockCastOwnership.blocksAci(t)||NativeOrigins.changing(a)||NativeOrigins.changing(t)
            ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)||!NativeOwnership.singleOwnerLane(a,t,null)
            ||SerpentLance.summoned(a)||SerpentLance.summoned(t)||w.getNearestPlayer(a,64D)!=null
            ||i.isToggled()||i.shouldRemove()||i.isTemporarySkill()||i.isSubInstance()||!Double.isFinite(i.getMastery())
            ||i.getMastery()<0D||!i.canInteractSkill(a)||!configs(a,i))return false;
        var b=SkillAPI.getSkillsFrom(a);return b!=null&&b.getSkill(ID).orElse(null)==i;
    }
    private static boolean room(Mob a){
        var w=(ServerLevel)a.level();var p=a.getEyePosition();var p2=p.add(a.getViewVector(1F).scale(RAY));
        var box=new AABB(p,p2).inflate(2D);
        return w.getWorldBorder().isWithinBounds(box)&&w.hasChunksAt(BlockPos.containing(box.minX,box.minY,box.minZ),BlockPos.containing(box.maxX,box.maxY,box.maxZ));
    }
    private static boolean budget(Mob a,int pulses){
        var ep=TensuraStorages.getExistenceFrom(a);double top=EnergyHelper.getMaxMagicule(a);
        return ep!=null&&Double.isFinite(top)&&top>0D&&Double.isFinite(ep.getMagicule())&&Double.isFinite(ep.getAura())
            &&ep.getMagicule()>=PULSE*pulses+Math.max(1D,top*.10D);
    }
    private static boolean existingRayAllowsSelf(Mob a,Mob t){
        if(!room(a))return false;
        var existing=ObjectSelectionHelper.getTargetingEntity(a,RAY,false);
        return existing==null||existing==t&&!TriskelionGrace.ally(a,t);
    }
    private static boolean active(Frame f){
        return HOLDS.get(f.a)==f&&f.a.level()==f.w&&pair(f.a,f.t,f.i)&&f.slot()&&!f.i.onCoolDown(0)&&f.i.canActivateSkill(f.a,0);
    }
    private static boolean spendReady(Frame f){
        return active(f)&&noAilment(f.a)&&f.a.getHealth()<f.a.getMaxHealth()&&existingRayAllowsSelf(f.a,f.t)&&budget(f.a,1);
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        var f=HOLDS.get(a);
        return a.getTarget() instanceof Mob t&&pair(a,t,i)&&!i.onCoolDown(0)&&i.canActivateSkill(a,0)
            &&a.level().getGameTime()>=NEXT.getOrDefault(a,0L)&&noAilment(a)
            &&(f==null?a.getHealth()<a.getMaxHealth()*.75F&&budget(a,END/10+1):f.i==i&&f.t==t)
            &&existingRayAllowsSelf(a,t);
    }
    @Override public AciApi.Role role(){return AciApi.Role.HEAL;}
    @Override public int mode(){return 0;}
    @Override public boolean defensive(){return true;}
    @Override public boolean selfOnly(){return true;}
    @Override public double range(Mob a,ManasSkillInstance i){return 1D;}
    @Override public double priority(){return 88D;}
    @Override public int castTicks(Mob a,ManasSkillInstance i){return END;}
    @Override public LivingEntity select(Mob a,ManasSkillInstance i){return a;}
    @Override public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return t==a&&candidate(a,i);}
    @Override public double estimatedMagiculeCost(Mob a,LivingEntity t,ManasSkillInstance i,double quoted){return PULSE*(END/10+1);}

    static boolean start(Mob a,LivingEntity t,ManasSkillInstance i,int key,BooleanSupplier nativePress){
        if(t!=a||ACTIVE.get()!=null||HOLDS.containsKey(a)||!candidate(a,i)||!(a.getTarget() instanceof Mob foe))return false;
        var f=new Frame(a,foe,i,key);
        if(!f.slot()||!nativePress.getAsBoolean()||!pair(a,foe,i))return false;
        HOLDS.put(a,f);return true;
    }
    static boolean drive(Mob a,LivingEntity recipient,ManasSkillInstance i,int key,int n,BooleanSupplier hold,Runnable release){
        var f=HOLDS.get(a);
        if(f==null||f.i!=i||f.key!=key||recipient!=a||n<0||n>END||n!=f.clock+1||ACTIVE.get()!=null||!active(f))return false;
        f.clock=n;ACTIVE.set(f);
        try{
            if(spendReady(f)){
                f.holding=true;f.entered=f.selection=f.attempted=f.paid=f.heal=f.cleanse=false;
                boolean ran=hold.getAsBoolean();
                if(ran&&f.entered&&(n%10!=0||f.paid&&f.heal)&&n<END)return true;
            }
            if(n>=10&&f.bills>0&&active(f)){f.holding=false;f.release=true;release.run();}
            return false;
        }catch(Declined ignored){return false;}finally{ACTIVE.remove();f.holding=false;}
    }
    static void finish(Mob a,ManasSkillInstance i){
        var f=HOLDS.get(a);
        if(f!=null&&f.i==i&&HOLDS.remove(a,f)&&f.bills>0)NEXT.put(a,f.w.getGameTime()+CD*20L);
    }
    public static boolean held(ManasSkillInstance i,LivingEntity a,int n,int m,BooleanSupplier stock){
        var f=ACTIVE.get();
        if(f==null||f.a!=a||f.i!=i){
            if(a instanceof Mob mob&&HOLDS.get(mob)!=null&&HOLDS.get(mob).i==i)return false;
            if(f==null)return stock.getAsBoolean();ACTIVE.remove();
            try{return stock.getAsBoolean();}finally{ACTIVE.set(f);}
        }
        if(!f.holding||f.entered||n!=f.clock||m!=0||!spendReady(f))return false;
        f.entered=true;return stock.getAsBoolean();
    }
    public static void ended(ManasSkillInstance i,LivingEntity a,int n,int key,int m,Runnable stock){
        var f=ACTIVE.get();
        if(f==null||f.a!=a||f.i!=i){
            if(a instanceof Mob mob&&HOLDS.get(mob)!=null&&HOLDS.get(mob).i==i)return;
            if(f==null){stock.run();return;}ACTIVE.remove();
            try{stock.run();}finally{ACTIVE.set(f);}
        }else if(f.release&&!f.released&&f.clock==n&&n>=10&&m==0&&key==f.key&&active(f)){
            f.released=true;stock.run();
        }
    }
    public static LivingEntity selectNative(LivingEntity a,double range,boolean allies,Supplier<LivingEntity> stock){
        var f=ACTIVE.get();if(f==null||f.a!=a)return stock.get();
        if(f.selection||!f.entered||f.clock%5!=0||range!=RAY||allies||!spendReady(f))throw new Declined();
        var nativeRecipient=stock.get();
        if(nativeRecipient!=null&&(nativeRecipient!=f.t||TriskelionGrace.ally(a,nativeRecipient)))throw new Declined();
        f.selection=true;return nativeRecipient;
    }
    public static boolean debit(LivingEntity a,double ap,double mp,BooleanSupplier stock){
        var f=ACTIVE.get();if(f==null||f.a!=a)return stock.getAsBoolean();
        if(!f.selection||f.attempted||f.clock%10!=0||ap!=0D||mp!=PULSE||!spendReady(f))return true;
        var ep=TensuraStorages.getExistenceFrom(a);if(ep==null)return true;double m=ep.getMagicule(),p=ep.getAura();
        f.attempted=true;
        f.paid=!stock.getAsBoolean()&&TensuraStorages.getExistenceFrom(a)==ep&&Math.abs((m-ep.getMagicule())-mp)<1e-6D&&ep.getAura()==p;
        if(f.paid)f.bills++;
        return !f.paid||!active(f);
    }
    public static void heal(LivingEntity t,double shares,Runnable stock){
        var f=ACTIVE.get();if(f==null){stock.run();return;}
        double ramp=Math.min(1F,f.clock/Math.max(20,5*20F));
        double quoted=.04D*.5D*(1D+3D*ramp)*TriskelionGrace.power(f.i,f.a);
        if(t!=f.a||!f.paid||f.heal||!active(f)||!noAilment(f.a)||!Double.isFinite(shares)
            ||Math.abs(shares-quoted)>1e-8D||shares<=0D||shares>.5D)throw new Declined();
        f.heal=true;stock.run();
    }
    static void leave(EntityLeaveLevelEvent e){
        if(!(e.getLevel() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        var x=e.getEntity();
        var old=HOLDS.values().stream().filter(f->f.w==w&&(x==f.a||x==f.t)).toList();
        for(var f:old)finish(f.a,f.i);
    }
    static void stopped(ServerStoppedEvent e){
        HOLDS.values().removeIf(f->f.w.getServer()==e.getServer());
        NEXT.keySet().removeIf(m->m.level() instanceof ServerLevel w&&w.getServer()==e.getServer());
    }
    public static int cleanse(LivingEntity t,IntSupplier stock){
        var f=ACTIVE.get();if(f==null)return stock.getAsInt();
        if(t!=f.a||!f.paid||!f.heal||f.cleanse||!active(f)||!noAilment(f.a)||f.clock%20!=0)return 0;
        f.cleanse=true;return stock.getAsInt(); // owned self; native work is a no-op without ailments
    }
}

