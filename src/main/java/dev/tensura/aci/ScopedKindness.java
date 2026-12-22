package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.manascore.skill.impl.TickingSkill;
import io.github.manasmods.tensura.ability.TensuraSkill;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.EnergyHelper;
import java.lang.ref.WeakReference;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.projectile.Projectile;

/** A single learned Kindness key-down. Only our shield carries a lease.
 * The provider owns generation, repulsion, impact payments, refresh and shatter. */
public enum ScopedKindness implements AciApi.Adapter {
    INPUT;
    public static final String SKILL="com.github.hvnbael.trnightmare.ability.skill.intrinsic.humansoul.KindnessSoulSkill";
    public static final String BODY="com.github.hvnbael.trnightmare.entity.soul.KindnessShieldEntity";
    private static final ResourceLocation ID=ResourceLocation.parse("trnightmare:soul_kindness");
    public interface Hook {}
    public interface Body {
        Cycle aci$kindness();
        void aci$kindness(Cycle f);
    }
    public static final class Cycle {
        final Mob a,t; final ManasSkillInstance i; final ServerLevel w; final int key; final long born;
        Entity shield; TickingSkill held; boolean entered,selected,live,closed; int last=-1;
        Cycle(Mob a,Mob t,ManasSkillInstance i,int key){
            this.a=a;this.t=t;this.i=i;this.key=key;w=(ServerLevel)a.level();born=w.getGameTime();
        }
        boolean slot(){
            var b=TensuraStorages.getAbilityFrom(a);
            return b!=null&&b.isAbilityInActivePreset(key,i.getSkill(),0);
        }
        boolean identity(){
            var book=SkillAPI.getSkillsFrom(a);
            return !closed&&live&&a.level()==w&&book!=null&&book.getHeldSkills().size()==1
                &&book.getHeldSkills().getFirst()==held&&held.matches(i.getSkill(),0,key)
                &&book==i.getOwningStorage()&&book.getOwner()==a&&permitted(a,i);
        }
        boolean valid(){
            long age=w.getGameTime()-born;
            return identity()&&age>=0&&age<=41&&age<=last+3&&shield!=null&&shield.isAlive()
                &&shield.level()==w&&Native.mine(a)==shield&&ordinary(a,t,i,shield);
        }
        void close(boolean defer){
            closed=true;
            if(!defer&&shield!=null&&shield.isAlive())Native.dismiss(shield);
        }
    }
    private static final ThreadLocal<Cycle> PRESS=new ThreadLocal<>();
    private static final WeakHashMap<TickingSkill,WeakReference<Cycle>> HOLDS=new WeakHashMap<>();
    private static final WeakHashMap<Mob,Long> NEXT=new WeakHashMap<>();
    private static final class Stop extends RuntimeException {Stop(){super(null,null,false,false);}}

    // Keep all optional vendor types behind the profile and Human Soul gates.
    private static final class Native {
        static boolean shape(Mob a,Mob t){
            var cfg=com.github.hvnbael.trnightmare.ability.skill.intrinsic.humansoul.KindnessSoulSkill.CONFIG;
            return cfg!=null&&cfg.shieldSize==3&&cfg.shieldDrainPerSecond==.01D&&cfg.shieldBreakCooldown==5
                &&cfg.mpPerDamage==25&&cfg.mpPerSpiritualDamage==100
                &&!com.github.hvnbael.trnightmare.ability.skill.intrinsic.humansoul.SoulAllies.isAlly(a,t);
        }
        static Entity mine(Mob a){return com.github.hvnbael.trnightmare.entity.soul.KindnessShieldEntity.findOwned(a);}
        static void dismiss(Entity e){((com.github.hvnbael.trnightmare.entity.soul.KindnessShieldEntity)e).dismiss();}
        static boolean exact(Entity e,Mob a){
            return e instanceof com.github.hvnbael.trnightmare.entity.soul.KindnessShieldEntity b&&b.getOwner()==a&&b.getSize()==3F;
        }
    }
    static boolean matches(ManasSkillInstance i){
        return Settings.enabled&&Settings.verifiedDefaults&&!Settings.legacyNativeAdapters&&Settings.nightmaresMagic
            &&Settings.scopedKindnessShield&&i!=null&&ID.equals(i.getSkillId())&&i.getModes()==1
            &&i.getSkill() instanceof Hook&&i.getSkill() instanceof TensuraSkill s&&SKILL.equals(s.getClass().getName())
            &&"soul_kindness.shield".equals(s.getModeId(i,0))&&VerifiedLanes.pinnedCore()
            &&StockCastOwnership.pinnedPair()&&OfflinePackProjectileProfile.matches();
    }
    static boolean permitted(Mob a,ManasSkillInstance i){
        return matches(i)&&a.getClass()==GoblinEntity.class&&i.getParentSkill()==null&&!i.isToggled()
            &&ScopedHumanSoulOwnership.genuine(a,i,ID);
    }
    private static boolean ordinary(Mob a,Mob t,ManasSkillInstance i,Entity ourShield){
        if(!permitted(a,i)||t==null||t.getClass()!=Zombie.class||!ScopedNightmareSlotReactions.ordinary(a,t)
            ||!(a.level() instanceof ServerLevel w)||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t
            ||a.isBaby()||t.isBaby()||a.hasCustomName()||t.hasCustomName()||Combat.operatorDisabled(a)
            ||!Combat.eligibleBaseDelayedAttack(a,t)||StockCastOwnership.blocksAci(t)||SpellcraftPriority.blocks(a)
            ||!a.hasLineOfSight(t)||a.distanceToSqr(t)>64||a.isPassenger()||t.isPassenger()||a.isVehicle()||t.isVehicle()
            ||a.hasInfiniteMaterials()||a.isInvulnerable()||t.isInvulnerable()||a.isSleeping()||a.isShiftKeyDown()
            ||a.isUsingItem()||a.isInLiquid()||t.isInLiquid()||a.isBlocking()||t.isBlocking()
            ||!t.getMainHandItem().isEmpty()||!t.getOffhandItem().isEmpty()
            ||w.players().stream().anyMatch(p->p.distanceToSqr(a)<=4096||p.distanceToSqr(t)<=4096)
            ||!Native.shape(a,t)||i.onCoolDown(0)||!i.canInteractSkill(a))return false;
        var box=a.getBoundingBox().minmax(t.getBoundingBox()).inflate(6);
        return w.getWorldBorder().isWithinBounds(box)&&w.hasChunksAt(BlockPos.containing(box.minX,box.minY,box.minZ),
            BlockPos.containing(box.maxX,box.maxY,box.maxZ))&&w.getEntities(a,box,e->e!=t&&e!=ourShield
              &&(e instanceof LivingEntity||e instanceof Projectile||e instanceof Body)).isEmpty();
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        if(!(a.getTarget() instanceof Mob t)||!ordinary(a,t,i,null)||a.distanceToSqr(t)>16||Native.mine(a)!=null
            ||a.level().getGameTime()<NEXT.getOrDefault(a,0L)||!i.canActivateSkill(a,0)
            ||!(i.getSkill() instanceof TensuraSkill s)||s.getMagiculeCost(a,i,0)!=0||s.getAuraCost(a,i,0)!=0)return false;
        var book=SkillAPI.getSkillsFrom(a);var ep=TensuraStorages.getExistenceFrom(a);double max=EnergyHelper.getMaxMagicule(a);
        return book!=null&&book==i.getOwningStorage()&&book.getOwner()==a&&book.getHeldSkills().isEmpty()
            &&book.getLearnedSkills().stream().noneMatch(x->x.isToggled())
            &&ep!=null&&Double.isFinite(max)&&max>=100&&Double.isFinite(ep.getMagicule())&&Double.isFinite(ep.getAura())
            &&ep.getMagicule()>=max*.12D+100;
    }
    public AciApi.Role role(){return AciApi.Role.CONTROL;}
    public boolean defensive(){return true;}
    public int mode(){return 0;}
    public double range(Mob a,ManasSkillInstance i){return 4;}
    public double priority(){return 78;}
    public int castTicks(Mob a,ManasSkillInstance i){return 41;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return t==a.getTarget()&&candidate(a,i);}
    public double estimatedMagiculeCost(Mob a,LivingEntity t,ManasSkillInstance i,double ignored){return EnergyHelper.getMaxMagicule(a)*.02D;}
    static boolean press(Mob a,LivingEntity t,ManasSkillInstance i,int key,BooleanSupplier stock){
        if(PRESS.get()!=null||!(t instanceof Mob m)||a.getTarget()!=t||!candidate(a,i))return false;
        var f=new Cycle(a,m,i,key);if(!f.slot())return false;
        PRESS.set(f);
        try{
            if(!stock.getAsBoolean()||!f.entered||f.shield==null)return false;
            var book=SkillAPI.getSkillsFrom(a);
            if(book==null||book.getHeldSkills().size()!=1)return false;
            f.held=book.getHeldSkills().getFirst();
            if(f.held.getDuration()!=0||!f.held.matches(i.getSkill(),0,key)||!f.slot()||Native.mine(a)!=f.shield
                ||!ordinary(a,m,i,f.shield))return false;
            HOLDS.put(f.held,new WeakReference<>(f));
            f.live=true;return true;
        }catch(Stop refused){return false;}
        finally{
            PRESS.remove();
            if(f.entered)NEXT.put(a,f.born+200);
            if(!f.live)f.close(false);
        }
    }
    public static Object selection(LivingEntity a,ManasSkillInstance i,Object result){
        var f=PRESS.get();if(f==null||f.a!=a)return result;
        if(f.selected||i!=f.i||i!=result||!f.slot()||!INPUT.eligible(f.a,f.t,i))throw new Stop();
        f.selected=true;return result;
    }
    public static void enter(Object skill,ManasSkillInstance i,LivingEntity a,int key,int mode){
        var f=PRESS.get();if(f==null||f.a!=a)return;
        if(!f.selected||f.entered||f.i!=i||skill!=i.getSkill()||key!=f.key||mode!=0||!f.slot()
            ||!INPUT.eligible(f.a,f.t,i))throw new Stop();
        f.entered=true;
    }
    public static boolean insert(Entity e,LivingEntity a,BooleanSupplier original){
        var f=PRESS.get();if(f==null||f.a!=a)return original.getAsBoolean();
        if(!f.entered||f.shield!=null||!f.slot()||!INPUT.eligible(f.a,f.t,f.i)||e.level()!=f.w
            ||!(e instanceof Body b)||b.aci$kindness()!=null||!Native.exact(e,f.a))throw new Stop();
        f.shield=e;b.aci$kindness(f);
        return original.getAsBoolean();
    }
    public static boolean authorize(Cycle f,Object body,LivingEntity user){
        return f==null||f.shield==body&&user==f.a&&f.valid();
    }
    public static boolean tick(Cycle f,Object body){
        if(f==null)return true;
        if(f.shield==body&&f.valid())return true;
        f.close(false);return false;
    }
    static boolean hold(Mob a,LivingEntity t,ManasSkillInstance i,TickingSkill h,int key,
                        BooleanSupplier original,Runnable release){
        var link=HOLDS.get(h);var f=link==null?null:link.get();
        int n=h.getDuration();
        if(f==null||f.a!=a||f.i!=i||f.held!=h||f.t!=t||key!=f.key||!f.identity()||!f.slot()
            ||n!=f.last+1||n<0||n>40||f.w.getGameTime()-f.born>41)return false;
        // A broken shield is absent. Let the provider handle its own missing-shield cooldown.
        if(!f.shield.isAlive()&&Native.mine(a)==null&&!i.onCoolDown(0)){
            original.getAsBoolean();return false;
        }
        if(!f.valid())return false;
        f.last=n;
        if(!original.getAsBoolean()||!f.valid())return false;
        if(n<40)return true;
        if(f.slot()&&Native.mine(a)==f.shield)release.run();
        return false;
    }
    static void end(TickingSkill h,boolean leaving){
        var link=HOLDS.remove(h);var f=link==null?null:link.get();
        if(f!=null&&f.held==h)f.close(leaving);
    }
}
