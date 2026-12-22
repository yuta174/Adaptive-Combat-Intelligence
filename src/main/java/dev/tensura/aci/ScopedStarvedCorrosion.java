package dev.tensura.aci;

import dev.tensura.aci.mixin.ScopedNativePegasusContactFrame;
import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.skill.api.ManasSkill;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.manascore.skill.impl.SkillStorage;
import io.github.manasmods.manascore.skill.impl.TickingSkill;
import io.github.manasmods.tensura.ability.TensuraSkill;
import io.github.manasmods.tensura.ability.skill.unique.GourmetSkill;
import io.github.manasmods.tensura.ability.skill.unique.StarvedSkill;
import io.github.manasmods.tensura.config.ability.skill.UniqueSkillConfig;
import io.github.manasmods.tensura.damage.TensuraDamageTypes;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.entity.monster.OrcLordEntity;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.storage.ability.AbilitySlot;
import io.github.manasmods.tensura.util.EnergyHelper;
import java.util.*;
import java.util.function.*;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/** Native nonlethal Starved/Gourmet Corrosion; other modes and lethal plunder are not adapted. */
public enum ScopedStarvedCorrosion implements AciApi.Adapter {
    INPUT("starved",0,0D), GOURMET("gourmet",1,200D);
    public interface Woven {}
    public static final String TYPE="io.github.manasmods.tensura.ability.skill.unique.StarvedSkill";
    public static final String GOURMET_TYPE="io.github.manasmods.tensura.ability.skill.unique.GourmetSkill";
    private final ResourceLocation id;
    private final int mode;
    private final double mp;
    ScopedStarvedCorrosion(String name,int mode,double mp){
        this.id=ResourceLocation.fromNamespaceAndPath("tensura",name);this.mode=mode;this.mp=mp;
    }
    private static final int LAST=10;
    private static final double RADIUS=5D;
    private static final float DAMAGE=5F;
    private static final Map<Mob,Run> RUNS=new IdentityHashMap<>();
    private static final ThreadLocal<Frame> INPUTS=new ThreadLocal<>();
    private static final class Profile {
        static final boolean EXACT=OfflinePackProjectileProfile.matchesManifest("/aci/profiles/skeleton-250.sha256",68);
    }
    private static final Stop STOP=new Stop();
    private static final class Stop extends RuntimeException { Stop(){super(null,null,false,false);} }
    private enum Phase { START,HOLD,RELEASE }
    private static final class Run {
        final ScopedStarvedCorrosion lane;final Mob a,t;final ManasSkillInstance i;final SkillStorage book;
        final ServerLevel w;final AttributeInstance speed;final int key,preset;final boolean toggled;
        final long start;
        TickingSkill held;AttributeModifier own;boolean retired;int n=-1;long last=-1L;
        Run(ScopedStarvedCorrosion lane,Mob a,Mob t,ManasSkillInstance i,int key,SkillStorage book){
            this.lane=lane;this.a=a;this.t=t;this.i=i;this.key=key;this.book=book;w=(ServerLevel)a.level();start=w.getGameTime();
            speed=a.getAttribute(Attributes.MOVEMENT_SPEED);preset=TensuraStorages.getAbilityFrom(a).getActivePreset();toggled=i.isToggled();
        }
        boolean ownsSlow(){return own!=null&&a.getAttribute(Attributes.MOVEMENT_SPEED)==speed&&speed.getModifier(lane.id)==own;}
        void removeExact(){if(ownsSlow())speed.removeModifier(lane.id);}
        AbilitySlot slot(){
            var s=TensuraStorages.getAbilityFrom(a);
            if(s==null||s.getActivePreset()!=preset)return null;
            var slots=s.getAbilitySlots(preset);
            return key>=0&&key<slots.size()&&s.isAbilityInActivePreset(key,i.getSkill(),lane.mode)?slots.get(key):null;
        }
    }
    private static final class Frame {
        final Run r;final Phase phase;final AbilitySlot carrier;final int tick;
        boolean dispatched,selected,entered,debit,cleared,listed,damaged;
        Frame(Run r,Phase phase,int tick){this.r=r;this.phase=phase;this.tick=tick;carrier=r.slot();}
        boolean intact(){return carrier!=null&&r.slot()==carrier&&live(r);}
    }
    static ScopedStarvedCorrosion adapter(ManasSkillInstance i){
        if(!Settings.enabled||!Settings.verifiedDefaults||Settings.legacyNativeAdapters||i==null
            ||!VerifiedLanes.pinnedCore()||!StockCastOwnership.pinnedPair()||!Profile.EXACT
            ||i.getModes()!=5||!(i.getSkill() instanceof Woven))return null;
        var cfg=ConfigRegistry.getConfig(UniqueSkillConfig.class);
        if(cfg==null)return null;
        if(Settings.scopedStarvedCorrosion&&INPUT.id.equals(i.getSkillId())&&i.getSkill().getClass()==StarvedSkill.class){
            var s=cfg.Starved;
            return s!=null&&s.corrosionRadius==RADIUS&&s.corrosionDamage==DAMAGE&&s.corrosionSpeedMultiplier==.5D?INPUT:null;
        }
        if(Settings.scopedGourmetCorrosion&&GOURMET.id.equals(i.getSkillId())&&i.getSkill().getClass()==GourmetSkill.class){
            var s=cfg.Gourmet;
            return s!=null&&s.corrosionRadius==RADIUS&&s.corrosionDamage==DAMAGE&&s.corrosionSpeedMultiplier==.5D
                &&s.magiculeCostCorrosion==GOURMET.mp?GOURMET:null;
        }
        return null;
    }
    private static boolean funded(LivingEntity a,ScopedStarvedCorrosion lane){
        if(lane.mp==0D)return true;
        var e=TensuraStorages.getExistenceFrom(a);double max=EnergyHelper.getMaxMagicule(a);
        return e!=null&&Double.isFinite(e.getMagicule())&&Double.isFinite(e.getAura())&&Double.isFinite(max)&&max>0D
            &&e.getMagicule()>=lane.mp+Math.max(1D,max*.1D);
    }
    private static boolean ordinary(Mob a,Mob t,ManasSkillInstance i,ScopedStarvedCorrosion lane){
        if(a==null||t==null||a.getClass()!=OrcLordEntity.class||t.getClass()!=Warden.class||lane==null||adapter(i)!=lane
            ||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()||t.level()!=w
            ||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t||!ScopedNightmareSlotReactions.ordinary(a,t)
            ||!Combat.ordinaryMovementMob(a)||!Combat.eligibleBaseDelayedAttack(a,t)||a.isBaby()||t.isBaby()||!a.onGround()||!t.onGround()
            ||a.isInLiquid()||t.isInLiquid()||a.isPassenger()||a.isVehicle()||t.isPassenger()||t.isVehicle()
            ||a.isSleeping()||a.isUsingItem()||a.isShiftKeyDown()||a.hasInfiniteMaterials()||t.hasInfiniteMaterials()
            ||t.isInvulnerable()||t.isRemoved()||t.getMaxHealth()!=500F||!ScopedNuclearProtection.clear(t)||!t.getActiveEffects().isEmpty()
            ||!Float.isFinite(t.getHealth())||t.getHealth()<=20F||t.getAbsorptionAmount()!=0F||!a.hasLineOfSight(t)
            ||a.distanceToSqr(t)>RADIUS*RADIUS||a.distanceToSqr(t)<10D||a.isWithinMeleeAttackRange(t))return false;
        for(var s:EquipmentSlot.values())if(!t.getItemBySlot(s).isEmpty())return false;
        var book=SkillAPI.getSkillsFrom(a);var e=TensuraStorages.getExistenceFrom(a);var skill=(TensuraSkill)i.getSkill();
        var area=a.getBoundingBox().inflate(RADIUS);var pad=area.inflate(2D);
        return book!=null&&i.getOwningStorage()==book&&book.getSkill(lane.id).orElse(null)==i&&!i.isTemporarySkill()&&!i.isSubInstance()
            &&!i.shouldRemove()&&Double.isFinite(i.getMastery())&&i.getMastery()>=0D&&!i.onCoolDown(lane.mode)
            &&i.canInteractSkill(a)&&i.canActivateSkill(a,lane.mode)&&e!=null&&Double.isFinite(e.getMagicule())&&Double.isFinite(e.getAura())
            &&skill.getMagiculeCost(a,i,lane.mode)==lane.mp&&skill.getAuraCost(a,i,lane.mode)==0D
            &&area.intersects(t.getBoundingBox())&&w.getWorldBorder().isWithinBounds(pad)
            &&w.hasChunksAt(BlockPos.containing(pad.minX,pad.minY,pad.minZ),BlockPos.containing(pad.maxX,pad.maxY,pad.maxZ))
            &&w.getNearestPlayer(a,64D)==null&&w.getNearestPlayer(t,64D)==null
            &&w.getEntitiesOfClass(LivingEntity.class,pad,e2->e2.isAlive()&&e2!=a&&e2!=t).isEmpty();
    }
    private static boolean live(Run r){return r!=null&&!r.retired&&r.a.level()==r.w&&r.t.level()==r.w
        &&r.i.isToggled()==r.toggled&&SkillAPI.getSkillsFrom(r.a)==r.book&&ordinary(r.a,r.t,r.i,r.lane);}
    static boolean candidate(Mob a,ManasSkillInstance i){
        var lane=adapter(i);
        if(!(a.getTarget() instanceof Mob t)||!ordinary(a,t,i,lane)||!funded(a,lane))return false;
        var existing=RUNS.get(a);var f=INPUTS.get();var speed=a.getAttribute(Attributes.MOVEMENT_SPEED);
        return speed!=null&&speed.getModifier(lane.id)==null
            &&(existing==null?(RUNS.size()<12):f!=null&&f.r==existing&&f.phase==Phase.START&&f.dispatched&&!f.entered);
    }
    @Override public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    @Override public double priority(){return 74D;}
    @Override public int mode(){return mode;}
    @Override public int castTicks(Mob a,ManasSkillInstance i){return LAST;}
    @Override public double range(Mob a,ManasSkillInstance i){return RADIUS;}
    @Override public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    @Override public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return a.getTarget()==t&&adapter(i)==this&&candidate(a,i);}
    private static Frame frame(LivingEntity a){var f=INPUTS.get();return f!=null&&f.r.a==a?f:null;}
    private static boolean pulse(Frame f){return f.tick==0||f.tick==LAST;}
    static boolean press(Mob a,LivingEntity t,ManasSkillInstance i,int key,BooleanSupplier stock){
        var lane=adapter(i);
        if(INPUTS.get()!=null||lane==null||t!=a.getTarget()||!(t instanceof Mob foe)||!candidate(a,i)
            ||TensuraStorages.getAbilityFrom(a)==null)return false;
        var b=SkillAPI.getSkillsFrom(a);if(b==null||!b.getHeldSkills().isEmpty())return false;
        var r=new Run(lane,a,foe,i,key,b);var f=new Frame(r,Phase.START,-1);if(!f.intact())return false;
        RUNS.put(a,r);INPUTS.set(f);boolean success=false;
        try{
            if(!stock.getAsBoolean()||!f.entered||!r.ownsSlow()||!f.intact()||b.getHeldSkills().size()!=1
                ||r.held==null||b.getHeldSkills().getFirst()!=r.held||r.held.getDuration()!=0)return false;
            success=true;return true;
        }catch(Stop e){if(e!=STOP)throw e;return false;}
        finally {
            INPUTS.remove();
            if(!success){
                r.removeExact();r.retired=true;
                if(r.held!=null)b.getHeldSkills().removeIf(h->h==r.held);
                RUNS.remove(a,r);
            }
        }
    }
    static boolean hold(Mob a,LivingEntity t,ManasSkillInstance i,TickingSkill h,int key,int n,BooleanSupplier stock,Runnable release){
        var r=RUNS.get(a);
        if(INPUTS.get()!=null||!live(r)||r.i!=i||r.t!=t||r.held!=h||key!=r.key||n!=r.n+1||n>LAST
            ||r.w.getGameTime()-r.start>LAST+4L||r.last>=r.w.getGameTime()||!r.ownsSlow()
            ||r.book.getHeldSkills().size()!=1||r.book.getHeldSkills().getFirst()!=h)return false;
        var f=new Frame(r,Phase.HOLD,n);if(!f.intact())return false;
        INPUTS.set(f);
        try{
            if(!stock.getAsBoolean()||!f.entered||!f.intact()||!r.ownsSlow()
                ||pulse(f)&&(!f.listed||!f.damaged)||n==0&&!(f.debit&&f.cleared)||n!=0&&(f.debit||f.cleared))return false;
            r.n=n;r.last=r.w.getGameTime();
            if(n<LAST)return true;
            var out=new Frame(r,Phase.RELEASE,n);if(!out.intact())return false;
            INPUTS.set(out);release.run();return false;
        }catch(Stop e){if(e!=STOP)throw e;return false;}
        finally{INPUTS.remove();}
    }
    public static boolean dispatchPress(LivingEntity a,ManasSkillInstance i,int key,int mode,BooleanSupplier stock){
        var f=frame(a);
        if(f==null){
            if(a instanceof Mob m){var r=RUNS.get(m);if(r!=null&&r.i==i&&mode==r.lane.mode)return false;}
            return stock.getAsBoolean();
        }
        if(f.phase!=Phase.START||f.dispatched||f.r.i!=i||f.r.key!=key||mode!=f.r.lane.mode||!f.intact())return false;
        f.dispatched=true;return stock.getAsBoolean();
    }
    public static void createHold(LivingEntity a,ManasSkill nativeSkill,int key,int mode,Runnable stock){
        var f=frame(a);
        if(f==null){stock.run();return;}
        var r=f.r;
        if(f.phase!=Phase.START||!f.dispatched||!f.selected||!f.entered||r.i.getSkill()!=nativeSkill||key!=r.key
            ||mode!=r.lane.mode||r.held!=null||!r.book.getHeldSkills().isEmpty()||!r.ownsSlow()||!f.intact())throw STOP;
        stock.run(); // This exact native helper only constructs and appends its own TickingSkill.
        if(r.book.getHeldSkills().size()!=1)throw STOP;
        var h=r.book.getHeldSkills().getFirst();
        if(h.getDuration()!=0||!h.matches(nativeSkill,r.lane.mode,key))throw STOP;
        r.held=h;
    }
    public static void dispatchRelease(LivingEntity a,ManasSkillInstance i,int key,int mode,boolean skip,Runnable stock){
        var f=frame(a);
        if(f==null){
            if(a instanceof Mob m){
                var r=RUNS.get(m);
                // An independent native release is not allowed to restore/displace an ACI lease.
                if(r!=null&&r.i==i&&mode==r.lane.mode)r.retired=true;
            }
            stock.run();return;
        }
        if(f.phase!=Phase.RELEASE||f.dispatched||f.r.i!=i||f.r.key!=key||mode!=f.r.lane.mode||!skip||!f.intact())return;
        f.dispatched=true;stock.run();
    }
    public static Object selected(LivingEntity a,ManasSkillInstance requested,Object actual,boolean starting){
        var f=frame(a);if(f==null)return actual;
        if(!f.dispatched||f.selected||requested!=f.r.i||actual!=requested||starting!=(f.phase==Phase.START)||!f.intact())return null;
        f.selected=true;return actual;
    }
    public static void pressed(LivingEntity a,ManasSkillInstance i,int key,int mode){
        var f=frame(a);if(f==null)return;
        if(f.phase!=Phase.START||!f.selected||f.entered||f.r.i!=i||key!=f.r.key||mode!=f.r.lane.mode||!f.intact())throw STOP;
        f.entered=true;
    }
    public static boolean held(LivingEntity a,ManasSkillInstance i,int n,int mode){
        var f=frame(a);
        if(f==null){return !(a instanceof Mob m&&RUNS.get(m)!=null&&RUNS.get(m).i==i&&mode==RUNS.get(m).lane.mode);}
        if(f.phase!=Phase.HOLD||f.entered||f.r.i!=i||f.tick!=n||mode!=f.r.lane.mode||!f.intact()||!f.r.ownsSlow())return false;
        f.entered=true;return true;
    }
    public static boolean energyCheck(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier stock){
        var f=frame(a);if(f==null)return stock.getAsBoolean();
        if(f.phase!=Phase.HOLD||!f.entered||f.tick!=0||f.debit||f.r.i!=i||mode!=f.r.lane.mode||!f.intact()||!f.r.ownsSlow())return true;
        f.debit=true;if(!funded(a,f.r.lane))return true;
        var e=TensuraStorages.getExistenceFrom(a);if(e==null)return true;
        double mp=e.getMagicule(),ap=e.getAura();
        if(!Double.isFinite(mp)||!Double.isFinite(ap)||stock.getAsBoolean())return true;
        double now=e.getMagicule();
        f.cleared=TensuraStorages.getExistenceFrom(a)==e&&Double.isFinite(now)
            &&(f.r.lane.mp==0D?now==mp:Math.abs((mp-now)-f.r.lane.mp)<1.0E-6D)
            &&e.getAura()==ap&&f.intact();
        return !f.cleared;
    }
    public static <T extends Entity> List<T> roster(ManasSkillInstance i,LivingEntity a,Level w,Class<T> type,AABB box,Supplier<List<T>> stock){
        var f=frame(a);if(f==null)return stock.get();
        if(f.phase!=Phase.HOLD||!f.entered||!pulse(f)||f.listed||f.r.i!=i||w!=f.r.w||type!=LivingEntity.class
            ||!box.equals(a.getBoundingBox().inflate(RADIUS))||f.tick==0&&!f.cleared||!f.intact()||!f.r.ownsSlow())throw STOP;
        var actual=stock.get();
        if(actual.size()!=1||actual.getFirst()!=f.r.t||!f.intact())throw STOP;
        f.listed=true;return actual;
    }
    public static boolean damage(ManasSkillInstance i,LivingEntity a,LivingEntity t,DamageSource d,float amount,BooleanSupplier stock){
        var f=frame(a);if(f==null)return stock.getAsBoolean();
        if(f.phase!=Phase.HOLD||!f.entered||!pulse(f)||!f.listed||f.damaged||i!=f.r.i||t!=f.r.t||!f.intact()||!f.r.ownsSlow()
            ||!(d instanceof TensuraDamageSource meta)||d.getEntity()!=a||d.getDirectEntity()!=a||!d.is(TensuraDamageTypes.CORROSION)||!meta.tensura$isDodgeBypass()
            ||meta.tensura$getAbilityMode()!=f.r.lane.mode||meta.tensura$getAbilityInstance()!=i||meta.tensura$getMagiculeCost()!=f.r.lane.mp
            ||meta.tensura$getAuraCost()!=0D||amount!=DAMAGE)throw STOP;
        f.damaged=true;
        boolean actual=ScopedNativePegasusContactFrame.externalNonlethal(t,d,a,amount,
            ()->INPUTS.get()==f&&f.intact()&&f.r.ownsSlow()&&t==f.r.t,stock);
        // Never use a reentrant foreign death as the result of our actual nonlethal pulse.
        if(!t.isAlive()||t.isDeadOrDying())throw STOP;
        return actual;
    }
    public static boolean attrRemoveBefore(LivingEntity a,ManasSkillInstance i,int mode,AttributeInstance stat,
            ResourceLocation id,BooleanSupplier stock){
        var f=frame(a);if(f==null||f.r.i!=i&&!f.r.lane.id.equals(id))return stock.getAsBoolean();
        if(f.phase!=Phase.START||!f.entered||f.r.i!=i||mode!=f.r.lane.mode||!f.intact()||f.r.speed!=stat
            ||!f.r.lane.id.equals(id)||stat.getModifier(f.r.lane.id)!=null)throw STOP;
        return stock.getAsBoolean(); // Native empty-key removal; nothing else is touched.
    }
    public static void attrAdd(LivingEntity a,ManasSkillInstance i,int mode,AttributeInstance stat,AttributeModifier m,Runnable stock){
        var f=frame(a);if(f==null||f.r.i!=i&&!f.r.lane.id.equals(m.id())){stock.run();return;}
        if(f.phase!=Phase.START||!f.entered||f.r.i!=i||mode!=f.r.lane.mode||!f.intact()||f.r.speed!=stat||f.r.own!=null
            ||!f.r.lane.id.equals(m.id())||m.amount()!=-.5D||m.operation()!=AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL
            ||stat.getModifier(f.r.lane.id)!=null)throw STOP;
        f.r.own=m;stock.run();if(!f.r.ownsSlow())throw STOP;
    }
    public static boolean attrRelease(LivingEntity a,ManasSkillInstance i,int mode,AttributeInstance stat,ResourceLocation id,BooleanSupplier stock){
        if(!(a instanceof Mob m))return stock.getAsBoolean();
        var r=RUNS.get(m);
        if(r==null||r.i!=i||mode!=r.lane.mode||stat!=r.speed||!r.lane.id.equals(id))return stock.getAsBoolean();
        return r.ownsSlow()&&stock.getAsBoolean();
    }
    public static void cleanHeld(TickingSkill h,LivingEntity a,Runnable stock){
        if(a instanceof Mob m){
            var r=RUNS.get(m);
            if(r!=null&&r.held==h){
                try{if(r.ownsSlow())stock.run();}
                finally{r.removeExact();r.retired=true;RUNS.remove(m,r);}
                return;
            }
        }
        stock.run();
    }
    static void finish(Mob a){var r=RUNS.get(a);if(r!=null){r.retired=true;r.removeExact();}}
    static void tick(EntityTickEvent.Post e){
        if(!(e.getEntity() instanceof Mob a)||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        var r=RUNS.get(a);if(r==null)return;
        if(!live(r)||w.getGameTime()-r.start>LAST+4L||!r.ownsSlow())finish(a);
        if(r.held==null||r.book.getHeldSkills().stream().noneMatch(h->h==r.held)){
            r.removeExact();RUNS.remove(a,r);
        }
    }
    static void leave(EntityLeaveLevelEvent e){
        if(!(e.getLevel() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        for(var r:List.copyOf(RUNS.values()))if(e.getEntity()==r.a||e.getEntity()==r.t){
            finish(r.a);
            if(e.getEntity()==r.a){r.book.getHeldSkills().removeIf(h->h==r.held);RUNS.remove(r.a,r);}
        }
    }
    static void stopped(ServerStoppedEvent e){
        for(var r:List.copyOf(RUNS.values()))if(r.w.getServer()==e.getServer()){
            finish(r.a);RUNS.remove(r.a,r);
        }
    }
}
