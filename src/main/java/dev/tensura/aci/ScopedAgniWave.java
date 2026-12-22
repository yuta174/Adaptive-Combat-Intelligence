package dev.tensura.aci;

import dev.tensura.aci.mixin.ScopedNativePegasusContactFrame;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.manascore.skill.impl.SkillStorage;
import io.github.manasmods.manascore.skill.impl.TickingSkill;
import io.github.manasmods.tensura.ability.TensuraSkill;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.damage.TensuraDamageTypes;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.entity.monster.OrcDisasterEntity;
import io.github.manasmods.tensura.registry.entity.MonsterEntityTypes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.storage.ability.AbilitySlot;
import io.github.manasmods.tensura.storage.ep.IExistence;
import java.util.*;
import java.util.function.*;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/** Only genuine Agni Blaze Wave (mode 3); no Flame Authority, Blast Blow, charged movement, or kill branch. */
public enum ScopedAgniWave implements AciApi.Adapter {
    INPUT;
    public interface Woven{}
    public static final String TYPE="com.github.hvnbael.trnightmare.ability.skill.ultimate.AgniSkill";
    public static final String HELPER="com.github.hvnbael.trnightmare.ability.skill.ultimate.AgniHelper";
    private static final ResourceLocation ID=ResourceLocation.parse("trnightmare:agni");
    private static final int MODE=3,LAST=20;
    private static final double RADIUS=10D;
    private static final float RAW=50F;
    private static final Map<Mob,Run> RUNS=new IdentityHashMap<>();
    private static final Map<Mob,Long> RETRY=new WeakHashMap<>();
    private static final ThreadLocal<Input> FLOW=new ThreadLocal<>();
    private static final class Pin {
        static final boolean EXACT=VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()
            &&OfflinePackProjectileProfile.matchesManifest("/aci/profiles/skeleton-250.sha256",68);
    }
    private static final class Refuse extends RuntimeException{Refuse(){super(null,null,false,false);}}
    private enum Phase{PRESS,HOLD,RELEASE}
    private static final class Run {
        final Mob a,t;final ServerLevel w;final SkillStorage book;final ManasSkillInstance i;final IExistence ep;
        final int preset,key;final long born;
        TickingSkill held;long last=-1;int tick=-1,hits;boolean closed;
        Run(Mob a,Mob t,ManasSkillInstance i,SkillStorage book,IExistence ep,int preset,int key){
            this.a=a;this.t=t;this.i=i;this.book=book;this.ep=ep;this.preset=preset;this.key=key;w=(ServerLevel)a.level();born=w.getGameTime();
        }
    }
    private static final class Input {
        final Run f;final Phase phase;final int n;final AbilitySlot slot;
        DamageSource source;boolean selected,entered,roster,struck,pulse,releaseDuration;
        Input(Run f,Phase phase,int n){this.f=f;this.phase=phase;this.n=n;slot=slot(f);}
        boolean valid(){return FLOW.get()==this&&slot!=null&&slot(f)==slot&&live(f);}
    }
    static boolean matches(ManasSkillInstance i){
        return Settings.enabled&&Settings.verifiedDefaults&&Settings.nightmaresMagic&&Settings.scopedAgniWave
            &&!Settings.legacyNativeAdapters&&Pin.EXACT&&i!=null&&i.getSkill() instanceof Woven&&ID.equals(i.getSkillId())
            &&TYPE.equals(i.getSkill().getClass().getName())&&i.getModes()==4;
    }
    private static boolean loaded(ServerLevel w,AABB a){
        return a.minY>=w.getMinBuildHeight()&&a.maxY<w.getMaxBuildHeight()&&w.getWorldBorder().isWithinBounds(a)
            &&w.hasChunksAt(BlockPos.containing(a.minX,a.minY,a.minZ),BlockPos.containing(a.maxX,a.maxY,a.maxZ));
    }
    private static boolean pair(Mob a,Mob t,ManasSkillInstance i){
        if(!matches(i)||a.getClass()!=GoblinEntity.class||a.getType()!=MonsterEntityTypes.GOBLIN.get()
            ||t.getClass()!=OrcDisasterEntity.class||t.getType()!=MonsterEntityTypes.ORC_DISASTER.get()
            ||!(a.level() instanceof ServerLevel w)||t.level()!=w||!w.getServer().isSameThread()
            ||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t||!ScopedNightmareSlotReactions.ordinary(a,t)
            ||t.getTarget()!=a||!Combat.eligibleBaseDelayedAttack(a,t)||!Combat.ordinaryMovementMob(a)||Combat.operatorDisabled(a)
            ||StockCastOwnership.blocksAci(a)||SpellcraftPriority.blocks(a)||a.isBaby()||t.isBaby()||a.isInLiquid()||t.isInLiquid()
            ||a.isPassenger()||a.isVehicle()||t.isPassenger()||t.isVehicle()||a.isSleeping()||a.isUsingItem()
            ||a.isShiftKeyDown()||a.hasInfiniteMaterials()||t.isInvulnerable()||t.fireImmune()
            ||a.distanceToSqr(t)<9D||a.distanceToSqr(t)>RADIUS*RADIUS||!a.hasLineOfSight(t)||!ScopedNuclearProtection.clear(t)
            ||t.getMaxHealth()!=700F||!Float.isFinite(t.getHealth())||t.getHealth()<=RAW+1F||t.getAbsorptionAmount()!=0F
            ||w.getNearestPlayer(a,64D)!=null||w.getNearestPlayer(t,64D)!=null)return false;
        var b=SkillAPI.getSkillsFrom(a);var k=(TensuraSkill)i.getSkill();var box=a.getBoundingBox().inflate(RADIUS);
        return b!=null&&b.getOwner()==a&&b.getSkill(ID).orElse(null)==i&&i.getParentSkill()==null
            &&!i.isSubInstance()&&!i.isTemporarySkill()&&!i.shouldRemove()&&!i.isToggled()&&!i.onCoolDown(MODE)
            &&i.canInteractSkill(a)&&i.canActivateSkill(a,MODE)&&Double.isFinite(i.getMastery())&&i.getMastery()>=0D
            &&k.canLearnSkill(i,a)&&k.getMagiculeCost(a,i,MODE)==0D&&k.getAuraCost(a,i,MODE)==0D
            &&box.intersects(t.getBoundingBox())&&loaded(w,box)
            &&w.getEntitiesOfClass(LivingEntity.class,box,e->e!=a&&e!=t).isEmpty();
    }
    private static boolean live(Run f){
        return !f.closed&&RUNS.get(f.a)==f&&f.a.level()==f.w&&f.w.getGameTime()-f.born<=LAST+4L
            &&SkillAPI.getSkillsFrom(f.a)==f.book&&TensuraStorages.getExistenceFrom(f.a)==f.ep&&pair(f.a,f.t,f.i);
    }
    private static AbilitySlot slot(Run f){
        var b=TensuraStorages.getAbilityFrom(f.a);
        if(b==null||b.getActivePreset()!=f.preset)return null;
        var slots=b.getAbilitySlots(f.preset);
        if(f.key<0||f.key>=slots.size()||!b.isAbilityInActivePreset(f.key,f.i.getSkill(),MODE))return null;
        for(int k=0;k<slots.size();k++)if(k!=f.key&&slots.get(k).getSkill()==f.i.getSkill())return null;
        return slots.get(f.key);
    }
    private static boolean exactHeld(Run f){return f.held!=null&&f.book.getHeldSkills().size()==1&&f.book.getHeldSkills().getFirst()==f.held;}
    static boolean candidate(Mob a,ManasSkillInstance i){
        var ongoing=RUNS.get(a);var pre=own(a);
        if(ongoing!=null){
            return pre!=null&&pre.f==ongoing&&pre.phase==Phase.PRESS&&pre.selected&&ongoing.i==i
                &&ongoing.held==null&&ongoing.book.getHeldSkills().isEmpty()&&pre.valid();
        }
        return a.getTarget() instanceof Mob t&&pair(a,t,i)&&a.onGround()&&t.onGround()&&t.getHealth()>2F*RAW+1F
            &&RUNS.size()<12&&a.level().getGameTime()>=RETRY.getOrDefault(a,0L);
    }
    public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    public int mode(){return MODE;}
    public double range(Mob a,ManasSkillInstance i){return RADIUS;}
    public double priority(){return 73D;}
    public int castTicks(Mob a,ManasSkillInstance i){return LAST+1;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return a.getTarget()==t&&candidate(a,i);}
    static boolean press(Mob a,LivingEntity t,ManasSkillInstance i,int k,BooleanSupplier stock){
        var b=SkillAPI.getSkillsFrom(a);var s=TensuraStorages.getAbilityFrom(a);var e=TensuraStorages.getExistenceFrom(a);
        if(FLOW.get()!=null||t!=a.getTarget()||!(t instanceof Mob original)||!candidate(a,i)
            ||b==null||!b.getHeldSkills().isEmpty()||s==null||e==null||!Double.isFinite(e.getAura())||!Double.isFinite(e.getMagicule()))return false;
        var f=new Run(a,original,i,b,e,s.getActivePreset(),k);
        var p=new Input(f,Phase.PRESS,-1);if(p.slot==null)return false;
        RUNS.put(a,f);FLOW.set(p);boolean begun=false;
        try{begun=stock.getAsBoolean()&&p.selected&&p.valid()&&exactHeld(f)&&f.held.getDuration()==0;return begun;}
        catch(Refuse no){return false;}
        finally{
            FLOW.remove();
            if(!begun){if(f.held!=null)b.getHeldSkills().removeIf(h->h==f.held);finish(a);}
        }
    }
    static boolean hold(Mob a,LivingEntity t,ManasSkillInstance i,TickingSkill h,int k,int n,BooleanSupplier stock,Runnable release){
        var f=RUNS.get(a);
        if(FLOW.get()!=null||f==null||!live(f)||f.i!=i||f.t!=t||f.held!=h||f.key!=k||!exactHeld(f)
            ||n<0||n>LAST||f.tick+1!=n||n>0&&f.w.getGameTime()!=f.last+1L)return false;
        var p=new Input(f,Phase.HOLD,n);if(p.slot==null)return false;
        FLOW.set(p);
        try{
            if(!stock.getAsBoolean()||!p.entered||!p.valid()||!exactHeld(f)||n%20==0&&(!p.pulse||!p.roster||!p.struck))return false;
            f.tick=n;f.last=f.w.getGameTime();
            if(n==LAST){
                FLOW.set(new Input(f,Phase.RELEASE,n));release.run();
                if(f.hits>0)Combat.directOutcome(a,t,ID,true);
                return false;
            }
            return true;
        }catch(Refuse no){return false;}finally{FLOW.remove();}
    }
    static void finish(Mob a){var f=RUNS.remove(a);if(f!=null){f.closed=true;if(f.tick>=0)RETRY.put(a,f.w.getGameTime()+80L);}}
    static void leave(EntityLeaveLevelEvent e){
        if(!(e.getLevel() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        for(var f:List.copyOf(RUNS.values()))if(f.w==w&&(e.getEntity()==f.a||e.getEntity()==f.t))finish(f.a);
    }
    static void stop(ServerStoppedEvent e){
        for(var f:List.copyOf(RUNS.values()))if(f.w.getServer()==e.getServer())finish(f.a);
    }
    private static Input own(LivingEntity a){var p=FLOW.get();return p!=null&&p.f.a==a?p:null;}
    public static Object approved(LivingEntity a,ManasSkillInstance i,int k,int m,Object value,boolean start){
        var p=own(a);if(p==null)return value;
        if(p.selected||!p.valid()||p.f.i!=i||p.f.key!=k||m!=MODE||value!=i||p.phase!=(start?Phase.PRESS:Phase.RELEASE))return null;
        p.selected=true;return value;
    }
    public static Object duration(LivingEntity a,Object current){
        var p=own(a);if(p==null||p.phase!=Phase.RELEASE)return current;
        if(!p.selected||p.releaseDuration||!p.valid()||!(current instanceof Integer v)||v!=p.n)throw new Refuse();
        p.releaseDuration=true;return current;
    }
    public static void row(LivingEntity a,ManasSkill s,int m,int k,Runnable stock){
        var p=own(a);if(p==null){stock.run();return;}
        var f=p.f;
        if(p.phase!=Phase.PRESS||!p.selected||!p.valid()||m!=MODE||k!=f.key||s!=f.i.getSkill()||f.held!=null||!f.book.getHeldSkills().isEmpty())throw new Refuse();
        stock.run();
        if(f.book.getHeldSkills().size()!=1||!f.book.getHeldSkills().getFirst().matches(s,m,k))throw new Refuse();
        f.held=f.book.getHeldSkills().getFirst();
    }
    public static boolean held(ManasSkillInstance i,LivingEntity a,int n,int m,BooleanSupplier stock){
        var p=own(a);if(p==null)return stock.getAsBoolean();
        if(p.phase!=Phase.HOLD||p.entered||!p.valid()||m!=MODE||p.n!=n||p.f.i!=i||!exactHeld(p.f))return false;
        p.entered=true;return stock.getAsBoolean();
    }
    public static boolean wave(ManasSkillInstance i,LivingEntity a,int n,BooleanSupplier stock){
        var p=own(a);if(p==null)return stock.getAsBoolean();
        if(p.phase!=Phase.HOLD||!p.entered||p.pulse||!p.valid()||p.f.i!=i||p.n!=n)return false;
        if(n%20==0)p.pulse=true;
        return stock.getAsBoolean();
    }
    public static DamageSource source(Entity a,Supplier<DamageSource> stock){
        var d=stock.get();if(!(a instanceof LivingEntity owner))return d;
        var p=own(owner);if(p==null)return d;
        if(!p.pulse||p.source!=null||!p.valid()||d==null||!d.is(TensuraDamageTypes.HEAT_WAVE)||d.getEntity()!=a||d.getDirectEntity()!=a
            ||!(d instanceof TensuraDamageSource t)||t.tensura$getAbilityInstance()!=null)throw new Refuse();
        p.source=d;return d;
    }
    public static <E extends Entity> List<E> roster(Level w,Class<E> kind,AABB box,Supplier<List<E>> stock,LivingEntity a){
        var p=own(a);if(p==null)return stock.get();
        if(!p.pulse||p.roster||p.source==null||!p.valid()||w!=p.f.w||!kind.equals(LivingEntity.class)||!box.equals(a.getBoundingBox().inflate(RADIUS))
            ||!loaded(p.f.w,box))throw new Refuse();
        var result=stock.get();
        if(result.size()!=2||!((result.get(0)==a&&result.get(1)==p.f.t)||(result.get(1)==a&&result.get(0)==p.f.t))
            ||!p.valid())throw new Refuse();
        p.roster=true;return result;
    }
    public static boolean raw(LivingEntity t,DamageSource d,float n,LivingEntity a,BooleanSupplier stock){
        var p=own(a);if(p==null)return stock.getAsBoolean();
        if(!p.pulse||!p.roster||p.struck||p.source!=d||!p.valid()||p.f.t!=t||n!=RAW)throw new Refuse();
        p.struck=true;float hp=t.getHealth();
        boolean reached=ScopedNativePegasusContactFrame.externalNonlethal(t,d,a,n,
            ()->p.valid()&&p.source==d&&p.f.t==t&&p.roster,stock);
        if(reached&&t.getHealth()<hp&&t.getHealth()>0F)p.f.hits++;
        return reached;
    }
    public static boolean blocked(LivingEntity t,DamageSource d){
        var p=FLOW.get();return p!=null&&d!=null&&d==p.source&&(t!=p.f.t||!p.valid());
    }
}
