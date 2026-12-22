package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.ManasSkill;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.manascore.skill.impl.SkillStorage;
import io.github.manasmods.manascore.skill.impl.TickingSkill;
import io.github.manasmods.tensura.ability.TensuraSkill;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.EnergyHelper;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;

/** Actual provider tick zero plus its held-slot cooldown-only release; no repeat ticks or alternate Kyurem bodies. */
public enum ScopedKyuremPulse implements AciApi.Adapter {
    GLACIATE(0,"kyurem.glaciate",900,13,10),
    FREEZE_DRY(2,"kyurem.freeze_dry",800,4.75,20);
    public static final String SKILL="io.github.Memoires.mysticism.ability.skill.unique.KyuremSkill";
    private static final ResourceLocation ID=ResourceLocation.parse("mysticism:kyurem");
    public interface Hook {}
    private final int mode;
    private final String name;
    private final double cost,range;
    private final float damage;
    ScopedKyuremPulse(int n,String s,double cost,double range,float damage){
        mode=n;name=s;this.cost=cost;this.range=range;this.damage=damage;
    }
    private static final class Pin{
        static final boolean EXACT=OfflinePackProjectileProfile.matches()&&VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair();
    }
    private static final ThreadLocal<Frame> INPUT=new ThreadLocal<>();
    private static final Map<Mob,EnumSet<ScopedKyuremPulse>> LOOSE_RELEASE=new WeakHashMap<>();
    private static final class Frame{
        final ScopedKyuremPulse route;final Mob a,t;final ManasSkillInstance i;
        final SkillStorage book;final TickingSkill hold;final int key;final ServerLevel w;final long tick;
        final int cooldown;
        boolean entered,attempted,nativeCharged,paid,selected,releasing,releaseEntered,hit,slow,stun;
        MobEffectInstance first;
        Frame(ScopedKyuremPulse r,Mob a,Mob t,ManasSkillInstance i,SkillStorage book,TickingSkill h,int k){
            this.route=r;this.a=a;this.t=t;this.i=i;this.book=book;hold=h;key=k;w=(ServerLevel)a.level();tick=w.getGameTime();
            cooldown=r==GLACIATE?30:i.isMastered(a)?10:20;
        }
        boolean committed(){
            return w.getGameTime()==tick&&a.level()==w&&w.getEntity(a.getUUID())==a&&a.isAlive()&&w.getServer().isSameThread()
                &&binding(a,i,key,route)&&SkillAPI.getSkillsFrom(a)==book&&hold.matches(i.getSkill(),route.mode,key)
                &&hold.getDuration()==0&&book.getHeldSkills().stream().anyMatch(h->h==hold);
        }
        boolean live(){return committed()&&!releasing&&route.live(a,t,i);}
    }
    private static boolean routed(ManasSkillInstance i){
        return Settings.enabled&&Settings.verifiedDefaults&&Settings.scopedKyuremPulses&&!Settings.legacyNativeAdapters
            &&Pin.EXACT&&i!=null&&ID.equals(i.getSkillId())&&i.getModes()==4
            &&i.getSkill() instanceof Hook&&i.getSkill().getClass().getName().equals(SKILL);
    }
    static List<AciApi.Adapter> adapters(ManasSkillInstance i){return routed(i)?List.of(FREEZE_DRY,GLACIATE):List.of();}
    static boolean supported(Mob a,ManasSkillInstance i){
        return routed(i)&&(FREEZE_DRY.candidate(a,i)||GLACIATE.candidate(a,i));
    }
    private int expectedCooldown(Mob a,ManasSkillInstance i){return this==GLACIATE?30:i.isMastered(a)?10:20;}
    private boolean tuning(Mob a,ManasSkillInstance i){
        if(!(i.getSkill() instanceof TensuraSkill s)||!name.equals(s.getModeId(i,mode))||s.getMagiculeCost(a,i,mode)!=cost
            ||s.getAuraCost(a,i,mode)!=0D)return false;
        try{
            var f=s.getClass().getDeclaredField("CONFIG");if(!f.trySetAccessible())return false;
            var cfg=f.get(null);if(cfg==null)return false;var c=cfg.getClass();
            return this==GLACIATE?c.getField("glaciateRange").getInt(cfg)==15&&c.getField("glaciateDamageIncrement").getInt(cfg)==10
                &&c.getField("glaciateMaxDamage").getInt(cfg)==100&&c.getField("glaciateMaxDamageMastered").getInt(cfg)==200
                &&c.getField("glaciateCooldown").getInt(cfg)==expectedCooldown(a,i)
                :c.getField("freezeDryDamage").getFloat(cfg)==20F&&c.getField(i.isMastered(a)?"freezeDryCooldownMastered":"freezeDryCooldown")
                    .getInt(cfg)==expectedCooldown(a,i);
        }catch(ReflectiveOperationException|RuntimeException e){return false;}
    }
    private static boolean loaded(ServerLevel w,AABB b){
        return w.getWorldBorder().isWithinBounds(b)
            &&w.hasChunksAt(BlockPos.containing(b.minX,b.minY,b.minZ),BlockPos.containing(b.maxX,b.maxY,b.maxZ));
    }
    private boolean live(Mob a,Mob t,ManasSkillInstance i){
        if(!routed(i)||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()
            ||t.level()!=w||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t||!a.isAlive()||!t.isAlive()
            ||a.getTarget()!=t||t.getTarget()!=a||!a.hasLineOfSight(t)||a.distanceToSqr(t)>range*range
            ||!Combat.eligibleBaseDelayedAttack(a,t)||!Combat.ordinaryMovementMob(a)||StockCastOwnership.blocksAci(a)
            ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)||!NativeOwnership.singleOwnerLane(a,t,null)
            ||NativeOrigins.changing(a)||NativeOrigins.changing(t)||SerpentLance.summoned(a)||SerpentLance.summoned(t)
            ||a.isBaby()||t.isBaby()||a.isNoAi()||t.isNoAi()||a.isPassenger()||a.isVehicle()||a.isSleeping()||a.isUsingItem()
            ||a.isShiftKeyDown()||!a.onGround()||t.isInvulnerable()||!t.isPickable()
            ||w.getNearestPlayer(a,48)!=null||w.getNearestPlayer(t,48)!=null
            ||i.shouldRemove()||i.isTemporarySkill()||i.isSubInstance()||i.isToggled()||!Double.isFinite(i.getMastery())||i.getMastery()<0
            ||!i.canInteractSkill(a)||!tuning(a,i))return false;
        if(!loaded(w,this==GLACIATE?a.getBoundingBox().inflate(15D):new AABB(a.getEyePosition(),t.getEyePosition()).inflate(2D)))return false;
        var b=SkillAPI.getSkillsFrom(a);return b!=null&&b.getSkill(ID).orElse(null)==i;
    }
    private boolean budget(Mob a){
        var e=TensuraStorages.getExistenceFrom(a);double max=EnergyHelper.getMaxMagicule(a);
        return e!=null&&Double.isFinite(e.getAura())&&Double.isFinite(e.getMagicule())&&Double.isFinite(max)
            &&max>0&&e.getMagicule()>=cost+Math.max(1D,max*.10D);
    }
    boolean candidate(Mob a,ManasSkillInstance i){
        var withheld=LOOSE_RELEASE.get(a);
        return (withheld==null||!withheld.contains(this))&&i instanceof ScopedHeroHakiInput.BoundInstance stored
            &&stored.aci$heroCooldowns().size()>mode&&a.getTarget() instanceof Mob t&&live(a,t,i)
            &&!t.hasEffect(MobEffects.MOVEMENT_SLOWDOWN)&&!i.onCoolDown(mode)&&i.canActivateSkill(a,mode)&&budget(a);
    }
    private static boolean binding(Mob a,ManasSkillInstance i,int key,ScopedKyuremPulse r){
        var book=SkillAPI.getSkillsFrom(a);var slots=TensuraStorages.getAbilityFrom(a);
        return book!=null&&book.getSkill(ID).orElse(null)==i&&slots!=null
            &&slots.isAbilityInActivePreset(key,i.getSkill(),r.mode)&&!i.shouldRemove()&&!i.isTemporarySkill()&&!i.isSubInstance();
    }
    public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    public int mode(){return mode;}
    public double priority(){return this==FREEZE_DRY?71:69;}
    public int castTicks(Mob a,ManasSkillInstance i){return 1;}
    public double range(Mob a,ManasSkillInstance i){return range;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return t==a.getTarget()&&candidate(a,i);}
    static boolean start(ScopedKyuremPulse r,Mob a,LivingEntity t,ManasSkillInstance i,SkillStorage book,int key,BooleanSupplier nativePress){
        if(t!=a.getTarget()||!r.candidate(a,i)||!book.getHeldSkills().isEmpty()||!binding(a,i,key,r))return false;
        return nativePress.getAsBoolean()&&book.getHeldSkills().size()==1&&book.getHeldSkills().getFirst().matches(i.getSkill(),r.mode,key)
            &&book.getHeldSkills().getFirst().getDuration()==0;
    }
    static boolean pulse(ScopedKyuremPulse r,Mob a, LivingEntity target,ManasSkillInstance i,SkillStorage book,TickingSkill h,int key){
        if(INPUT.get()!=null||!(target instanceof Mob t)||t!=a.getTarget()||!r.candidate(a,i)||h.getDuration()!=0
            ||!h.matches(i.getSkill(),r.mode,key)||!binding(a,i,key,r))return false;
        var f=new Frame(r,a,t,i,book,h,key);if(!f.live())return false;
        if(r==FREEZE_DRY){a.lookAt(Anchor.EYES,t.getBoundingBox().getCenter());a.setYHeadRot(a.getYRot());}
        INPUT.set(f);
        try{
            try{i.onHeld(a,0,r.mode);}
            finally{
                // A real successful debit commits the native cooldown, even if the foe died or slipped the native ray.
                if(f.nativeCharged&&f.committed()){
                    f.releasing=true;try{book.handleSkillRelease(i,key,r.mode,true);}finally{f.releasing=false;}
                }
            }
            return f.paid&&f.hit&&f.releaseEntered&&i.getCoolDown(r.mode)==f.cooldown;
        }finally{
            INPUT.remove();
            if(f.nativeCharged&&(!f.releaseEntered||i.getCoolDown(r.mode)!=f.cooldown))
                LOOSE_RELEASE.computeIfAbsent(a,unused->EnumSet.noneOf(ScopedKyuremPulse.class)).add(r);
        }
    }
    private static Frame frame(LivingEntity a){var f=INPUT.get();return f!=null&&f.a==a?f:null;}
    public static boolean hold(LivingEntity a,ManasSkillInstance i,int tick,int mode,BooleanSupplier nativeHold){
        var f=frame(a);if(f==null)return nativeHold.getAsBoolean();
        if(f.entered||tick!=0||mode!=f.route.mode||i!=f.i||!f.live())return false;
        f.entered=true;return nativeHold.getAsBoolean();
    }
    public static void release(LivingEntity a,ManasSkillInstance i,int tick,int key,int mode,Runnable nativeRelease){
        var f=frame(a);if(f==null){nativeRelease.run();return;}
        if(!f.releasing||!f.nativeCharged||!f.entered||f.releaseEntered||mode!=f.route.mode||key!=f.key
            ||tick!=0||i!=f.i||!f.committed())return;
        f.releaseEntered=true;nativeRelease.run();
    }
    public static boolean pay(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier nativeDebit){
        var f=frame(a);if(f==null)return nativeDebit.getAsBoolean();
        if(!f.entered||f.attempted||mode!=f.route.mode||i!=f.i||!f.live()||!f.route.budget(f.a))return true;
        f.attempted=true;var e=TensuraStorages.getExistenceFrom(a);
        if(e==null)return true;
        double mp=e.getMagicule(),ap=e.getAura();if(nativeDebit.getAsBoolean())return true;
        f.nativeCharged=true;
        f.paid=TensuraStorages.getExistenceFrom(a)==e&&Math.abs(mp-e.getMagicule()-f.route.cost)<1e-5&&e.getAura()==ap;
        return !f.paid||!f.live();
    }
    public static <T extends Entity> List<T> roster(LivingEntity a,Class<T> k,AABB b,Predicate<? super T> pred,
            Function<Predicate<? super T>,List<T>> stock){
        var f=frame(a);if(f==null)return stock.apply(pred);
        if(f.route!=GLACIATE||!f.paid||f.selected||!f.live()||!LivingEntity.class.equals(k)||!k.isInstance(f.t)
            ||!a.getBoundingBox().inflate(15D).equals(b))return List.of();
        var target=k.cast(f.t);var actual=stock.apply(t->t==target&&pred.test(t)&&f.live());
        if(actual.size()!=1||actual.getFirst()!=target||!f.live())return List.of();
        f.selected=true;return actual;
    }
    public static LivingEntity ray(LivingEntity a,double range,Supplier<LivingEntity> stock){
        var f=frame(a);if(f==null)return stock.get();
        if(f.route!=FREEZE_DRY||!f.paid||f.selected||range!=5D||!f.live())return null;
        var t=stock.get();if(t!=f.t||!f.live())return null;
        f.selected=true;return t;
    }
    public static boolean damage(LivingEntity a,LivingEntity t,DamageSource d,float n,BooleanSupplier stock){
        var f=frame(a);if(f==null)return stock.getAsBoolean();
        if(f.hit||!f.paid||!f.selected||!f.live()||t!=f.t||n!=f.route.damage||d.getEntity()!=a||!d.is(DamageTypes.FREEZE)
            ||!(d instanceof TensuraDamageSource ts)||ts.tensura$getAbilityInstance()!=f.i||ts.tensura$getAbilityMode()!=f.route.mode)return false;
        f.hit=true;return stock.getAsBoolean();
    }
    public static boolean effect(LivingEntity t,MobEffectInstance e,Entity source,ManasSkill op,int mode,BooleanSupplier stock){
        if(!(source instanceof LivingEntity a))return stock.getAsBoolean();
        var f=frame(a);if(f==null)return stock.getAsBoolean();
        if(!f.paid||!f.selected||!f.live()||t!=f.t||op!=f.i.getSkill()||mode!=f.route.mode||!e.is(MobEffects.MOVEMENT_SLOWDOWN))return false;
        var old=t.getEffect(MobEffects.MOVEMENT_SLOWDOWN);
        if(!f.slow&&old==null&&e.getDuration()==100&&e.getAmplifier()==0){
            f.slow=true;
            boolean b=stock.getAsBoolean();if(b&&t.getEffect(MobEffects.MOVEMENT_SLOWDOWN)==e)f.first=e;
            return b;
        }
        if(f.route!=FREEZE_DRY||!f.slow||f.stun||!f.hit||old!=null&&old!=f.first||e.getAmplifier()!=5
            ||e.getDuration()!=15&&e.getDuration()!=30)return false;
        f.stun=true;return stock.getAsBoolean();
    }
}
