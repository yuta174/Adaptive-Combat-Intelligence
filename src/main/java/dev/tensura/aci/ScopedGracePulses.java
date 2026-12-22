package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.ability.TensuraSkill;
import io.github.manasmods.tensura.damage.*;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.EnergyHelper;
import java.lang.reflect.*;
import java.util.*;
import java.util.function.*;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.phys.AABB;

/** Exact native paid Flash pulses, not mobility, Sanctuary, passive dodge or a simulated hit. */
public enum ScopedGracePulses implements AciApi.Adapter {
    GOLDEN(1,45000,12,420,8), RUBY(2,30000,10,90,14);
    public static final String ROOT="com.github.hvnbael.trnightmare.ability.skill.ultimate.grace.";
    public static final String FLASH=ROOT+"GraceFlashSkill";
    public static final String COMMON=ROOT+"GraceSkill";
    public interface Hook {}
    private static final ResourceLocation ID=ResourceLocation.parse("trnightmare:grace_flash");
    private final int mode,mp,radius,damage,cooldown;
    ScopedGracePulses(int mode,int mp,int radius,int damage,int cooldown) {
        this.mode=mode;this.mp=mp;this.radius=radius;this.damage=damage;this.cooldown=cooldown;
    }
    private record Config(Method get,Field flash,Field[] fields) {}
    private static final ClassValue<Optional<Config>> CONFIG=new ClassValue<>(){
        protected Optional<Config> computeValue(Class<?> sk){
            try {
                Class<?> c=Class.forName("com.github.hvnbael.trnightmare.config.ability.skill.GraceConfig",false,sk.getClassLoader());
                var f=c.getField("flash");
                var v=f.getType();
                String[] keys={"goldenCost","goldenRadius","goldenDamage","goldenCooldown","goldenUnholyMultiplier","rubyCost","rubyRadius","rubyDamage","rubyCooldown","rubyBlindTicks"};
                var fields=new Field[keys.length];for(int j=0;j<keys.length;j++)fields[j]=v.getField(keys[j]);
                return Optional.of(new Config(c.getMethod("get"),f,fields));
            }catch(ReflectiveOperationException|RuntimeException|LinkageError bad){return Optional.empty();}
        }
    };
    private static boolean configured(ManasSkillInstance i) {
        try {
            var c=CONFIG.get(i.getSkill().getClass()).orElse(null);if(c==null)return false;
            var f=c.flash.get(c.get.invoke(null));if(f==null)return false;
            double[] expected={45000,12,420,8,1.5,30000,10,90,14,120};
            for(int j=0;j<expected.length;j++)if(!(c.fields[j].get(f) instanceof Number n)||n.doubleValue()!=expected[j])return false;
            return true;
        }catch(ReflectiveOperationException|RuntimeException|LinkageError bad){return false;}
    }
    static boolean shape(ManasSkillInstance i) {
        return Settings.enabled&&Settings.verifiedDefaults&&Settings.scopedGracePulses&&!Settings.legacyNativeAdapters
            &&OfflinePackProjectileProfile.matches()&&VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()
            &&i!=null&&ID.equals(i.getSkillId())&&i.getModes()==4&&i.getSkill() instanceof Hook
            &&i.getSkill().getClass().getName().equals(FLASH)&&configured(i);
    }
    static boolean candidate(Mob a,ManasSkillInstance i){return GOLDEN.eligible(a,a.getTarget(),i)||RUBY.eligible(a,a.getTarget(),i);}
    public AciApi.Role role(){return this==RUBY?AciApi.Role.CONTROL:AciApi.Role.DAMAGE;}
    public double priority(){return this==RUBY?63:65;}
    public int mode(){return mode;}
    public boolean pressed(){return true;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public int castTicks(Mob a,ManasSkillInstance i){return 0;}
    public double range(Mob a,ManasSkillInstance i){return radius;}
    public double estimatedMagiculeCost(Mob a,LivingEntity t,ManasSkillInstance i,double advertised){return mp;}
    private static boolean loaded(ServerLevel w,AABB b){
        return w.getWorldBorder().isWithinBounds(b)&&w.hasChunksAt(BlockPos.containing(b.minX,b.minY,b.minZ),BlockPos.containing(b.maxX,b.maxY,b.maxZ));
    }
    private boolean live(Mob a,LivingEntity t,ManasSkillInstance i) {
        if(!shape(i)||a.getClass()!=GoblinEntity.class||t==null||t.getClass()!=Zombie.class||a.getTarget()!=t
          ||((Mob)t).getTarget()!=a||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()||t.level()!=w
          ||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t||!a.isAlive()||!t.isAlive()||t.isInvulnerable()
          ||a.isBaby()||t.isBaby()||a.isNoAi()||((Mob)t).isNoAi()||a.isPassenger()||a.isVehicle()||t.isPassenger()||t.isVehicle()
          ||StockCastOwnership.blocksAci(a)||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)
          ||!NativeOwnership.singleOwnerLane(a,t,null)||SerpentLance.summoned(a)||SerpentLance.summoned((Mob)t)
          ||!Combat.eligibleBaseDelayedAttack(a,t)||!a.hasLineOfSight(t)||a.distanceToSqr(t)>radius*radius
          ||w.getNearestPlayer(a,64)!=null||w.getNearestPlayer(t,64)!=null||!loaded(w,a.getBoundingBox().inflate(radius))
          ||!Double.isFinite(i.getMastery())||i.getMastery()<0||i.isMastered(a)||i.isTemporarySkill()||i.isSubInstance()||i.shouldRemove()
          ||!i.canInteractSkill(a)||!(i.getSkill() instanceof TensuraSkill sk)||sk.getMagiculeCost(a,i,mode)!=0||sk.getAuraCost(a,i,mode)!=0)return false;
        var bag=SkillAPI.getSkillsFrom(a);return bag!=null&&bag.getSkill(ID).orElse(null)==i;
    }
    private static boolean clear(LivingEntity t) {
        return !t.hasEffect(MobEffects.BLINDNESS)&&!t.hasEffect(TensuraMobEffects.getReference(TensuraMobEffects.TRUE_BLINDNESS));
    }
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i) {
        if(!live(a,t,i)||i.onCoolDown(mode)||!i.canActivateSkill(a,mode)||this==RUBY&&!clear(t))return false;
        var e=TensuraStorages.getExistenceFrom(a);double max=EnergyHelper.getMaxMagicule(a);
        return e!=null&&Double.isFinite(e.getAura())&&Double.isFinite(e.getMagicule())&&Double.isFinite(max)&&max>0
           &&e.getMagicule()>=mp+Math.max(1D,max*.10);
    }
    private static final ThreadLocal<Frame> ACTIVE=new ThreadLocal<>();
    private static final class Frame {
        final ScopedGracePulses r;final Mob a;final LivingEntity t;final ManasSkillInstance i;final int slot;
        boolean entered,attempted,paid,selected,struck,pushed,dark,stopped,cleared,revoked;
        Frame(ScopedGracePulses r,Mob a,LivingEntity t,ManasSkillInstance i,int s){this.r=r;this.a=a;this.t=t;this.i=i;this.slot=s;}
        boolean live(){var s=TensuraStorages.getAbilityFrom(a);return !revoked&&s!=null&&s.isAbilityInActivePreset(slot,i.getSkill(),r.mode)&&r.live(a,t,i);}
    }
    static boolean press(ScopedGracePulses r,Mob a,LivingEntity t,ManasSkillInstance i,int slot,BooleanSupplier stock) {
        if(ACTIVE.get()!=null||!r.eligible(a,t,i))return false;
        var f=new Frame(r,a,t,i,slot);if(!f.live())return false;
        ACTIVE.set(f);
        try {return stock.getAsBoolean()&&f.paid&&f.struck&&i.getCoolDown(r.mode)==r.cooldown;}
        finally {ACTIVE.remove();}
    }
    public static boolean enter(ManasSkillInstance i,LivingEntity a,int slot,int mode) {
        var f=ACTIVE.get();if(f==null||f.a!=a)return true;
        if(f.entered||i!=f.i||slot!=f.slot||mode!=f.r.mode||!f.live())return false;
        return f.entered=true;
    }
    public static boolean debit(LivingEntity a,double aura,double mp,BooleanSupplier outOfEnergy) {
        var f=ACTIVE.get();if(f==null||f.a!=a)return outOfEnergy.getAsBoolean();
        if(!f.entered||f.attempted||aura!=0||mp!=f.r.mp||!f.live()||!f.r.eligible(f.a,f.t,f.i))return true;
        f.attempted=true;var e=TensuraStorages.getExistenceFrom(a);double before=e.getMagicule(),ap=e.getAura();
        if(outOfEnergy.getAsBoolean())return true;
        f.paid=TensuraStorages.getExistenceFrom(a)==e&&Math.abs(before-e.getMagicule()-mp)<1e-6&&e.getAura()==ap;
        return !f.paid;
    }
    public static <T extends Entity> List<T> targets(LivingEntity a,ServerLevel w,Class<T> type,AABB box,
             Predicate<? super T> rule,Function<Predicate<? super T>,List<T>> stock) {
        var f=ACTIVE.get();if(f==null||f.a!=a)return stock.apply(rule);
        if(!f.paid||f.selected||!f.live()||w!=a.level()||!type.equals(LivingEntity.class)||!box.equals(a.getBoundingBox().inflate(f.r.radius)))return List.of();
        var result=stock.apply(x->x==f.t&&rule.test(x));
        f.selected=result.size()==1&&result.getFirst()==f.t&&f.live();return f.selected?result:List.of();
    }
    public static boolean strike(LivingEntity t,DamageSource s,double damage) {
        var f=ACTIVE.get();if(f==null||s.getEntity()!=f.a)return true;
        if(!f.paid||!f.selected||f.struck||f.t!=t||!f.live()||!(s instanceof TensuraDamageSource ds)
          ||ds.tensura$getAbilityInstance()!=f.i||ds.tensura$getAbilityMode()!=f.r.mode||!s.is(TensuraDamageTypes.LIGHT_ELEMENTAL)
          ||(damage!=f.r.damage&&(f.r!=GOLDEN||damage!=630)))return false;
        return f.struck=true;
    }
    public static boolean push(LivingEntity a,LivingEntity t,double x,double y,double z) {
        var f=ACTIVE.get();if(f==null||f.a!=a)return true;
        if(f.r!=GOLDEN||!f.struck||f.pushed||f.t!=t||!f.live()||!Double.isFinite(x)||!Double.isFinite(z)
          ||Math.abs(x)>1.2||Math.abs(z)>1.2||y!=.45D)return false;
        return f.pushed=true;
    }
    public static boolean mark(LivingEntity a,LivingEntity t) {
        var f=ACTIVE.get();return f==null||f.a!=a||f.r==GOLDEN&&f.t==t&&f.pushed&&f.live();
    }
    public static boolean effect(LivingEntity a,LivingEntity t,MobEffectInstance e) {
        var f=ACTIVE.get();if(f==null||f.a!=a)return true;
        if(f.r!=RUBY||!f.struck||f.t!=t||!f.live()||e.getDuration()!=120||e.getAmplifier()!=0||t.hasEffect(e.getEffect()))return false;
        if(e.is(MobEffects.BLINDNESS)&&!f.dark)return f.dark=true;
        if(e.is(TensuraMobEffects.getReference(TensuraMobEffects.TRUE_BLINDNESS))&&!f.stopped)return f.stopped=true;
        return false;
    }
    public static boolean clearTarget(LivingEntity a,Mob t,LivingEntity next) {
        var f=ACTIVE.get();if(f==null||f.a!=a)return true;
        if(f.r!=RUBY||!f.struck||f.cleared||f.t!=t||next!=null||!f.live())return false;
        return f.cleared=true;
    }
    public static void target(net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent e) {
        var f=ACTIVE.get();if(f==null||e.isCanceled())return;
        if(e.getEntity()==f.a&&e.getNewAboutToBeSetTarget()!=f.t||e.getEntity()==f.t&&e.getNewAboutToBeSetTarget()!=f.a)f.revoked=true;
    }
}
