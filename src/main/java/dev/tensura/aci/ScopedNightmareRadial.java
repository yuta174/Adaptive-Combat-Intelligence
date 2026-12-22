package dev.tensura.aci;
import dev.tensura.aci.mixin.ScopedNightmareRadialConfig;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.ability.TensuraSkill;
import io.github.manasmods.tensura.ability.magic.Magic;
import io.github.manasmods.tensura.damage.*;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.EnergyHelper;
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

public enum ScopedNightmareRadial implements AciApi.Adapter {
    TREMOUR("earth_tremour","com.github.hvnbael.trnightmare.ability.magic.earth.EarthTremourMagic",240,12,23000,0,10),
    PRESENCE("overwhelming_presence","com.github.hvnbael.trnightmare.ability.battlewill.OverwhelmingPresenceSkill",0,16,0,20000,30);
    private final ResourceLocation id; private final String clazz;
    private final int cast,radius,cooldown;private final double mp,ap;
    ScopedNightmareRadial(String id,String clazz,int cast,int radius,double mp,double ap,int cooldown){
        this.id=ResourceLocation.fromNamespaceAndPath("trnightmare",id);this.clazz=clazz;this.cast=cast;this.radius=radius;this.mp=mp;this.ap=ap;this.cooldown=cooldown;
    }
    public interface Hook {}
    private static final class Install {static final boolean PIN=OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11);}
    private static final ThreadLocal<Frame> ACTIVE=new ThreadLocal<>();
    private static final class Declined extends RuntimeException{Declined(){super(null,null,false,false);}}
    private static final class Frame{
        final Mob a,t; final ManasSkillInstance i; final ScopedNightmareRadial route; final ServerLevel w; final int key;
        boolean began,attempted,paid,selected,hit,weak,slow;
        Frame(Mob a,Mob t,ManasSkillInstance i,ScopedNightmareRadial r,int k){this.a=a;this.t=t;this.i=i;route=r;key=k;w=(ServerLevel)a.level();}
        boolean ready(){
            var slots=TensuraStorages.getAbilityFrom(a);return route.live(a,t,i)&&slots!=null&&slots.isAbilityInActivePreset(key,i.getSkill(),0);
        }
    }
    private static boolean enabled(){return Settings.enabled&&Settings.verifiedDefaults&&Settings.nightmaresMagic&&Settings.scopedNightmareRadial
        &&!Settings.legacyNativeAdapters&&Install.PIN&&VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair();}
    static ScopedNightmareRadial adapter(ManasSkillInstance i){
        if(!enabled()||i==null||i.getModes()!=1||!(i.getSkill() instanceof Hook))return null;
        for(var r:values())if(r.id.equals(i.getSkillId())&&r.clazz.equals(i.getSkill().getClass().getName()))return r;
        return null;
    }
    private boolean tuning(Mob a,ManasSkillInstance i){
        if(!(i.getSkill() instanceof TensuraSkill nativeSkill)||nativeSkill.getMagiculeCost(a,i,0)!=mp||nativeSkill.getAuraCost(a,i,0)!=ap)return false;
        if(this==TREMOUR)return nativeSkill instanceof Magic m&&m.getCastingTime(i,a)==240;
        var cfg=ScopedNightmareRadialConfig.aci$config();
        var c=cfg==null?null:cfg.OverwhelmingPresence;
        return c!=null&&c.radius==radius&&c.auraCost==ap&&c.fleeRatio==.3&&c.stunRatio==.1&&c.debuffTicks==100
            &&c.weaknessAmplifier==1&&c.slownessAmplifier==0&&c.cooldownSeconds==cooldown;
    }
    private boolean live(Mob a,LivingEntity t,ManasSkillInstance i){
        if(adapter(i)!=this||a.getClass()!=GoblinEntity.class||t==null||t.getClass()!=Zombie.class
            ||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t
            ||a.getTarget()!=t||((Mob)t).getTarget()!=a||!a.hasLineOfSight(t)||!a.onGround()||!t.onGround()
            ||!Combat.eligibleBaseDelayedAttack(a,t)||!Combat.ordinaryMovementMob(a)||StockCastOwnership.blocksAci(a)
            ||!NativeOwnership.singleOwnerLane(a,t,null)||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)
            ||SerpentLance.summoned(a)||(!(t instanceof net.minecraft.world.entity.Mob)||SerpentLance.summoned((net.minecraft.world.entity.Mob)t))||a.isBaby()||t.isBaby()||a.isNoAi()||((Mob)t).isNoAi()
            ||a.isSleeping()||a.isPassenger()||a.isVehicle()||a.isUsingItem()||a.isInWaterOrBubble()||a.isShiftKeyDown()
            ||t.isInvulnerable()||a.distanceToSqr(t)>(radius-2D)*(radius-2D)||w.getNearestPlayer(a,42)!=null||w.getNearestPlayer(t,42)!=null
            ||i.isToggled()||i.isTemporarySkill()||i.shouldRemove()||i.isMastered(a)||i.getMastery()<0||!Double.isFinite(i.getMastery())||!i.canInteractSkill(a)
            ||!tuning(a,i))return false;
        var box=a.getBoundingBox().inflate(radius);
        if(!box.intersects(t.getBoundingBox())||!w.getWorldBorder().isWithinBounds(box)
            ||!w.hasChunksAt(BlockPos.containing(box.minX,box.minY,box.minZ),BlockPos.containing(box.maxX,box.maxY,box.maxZ)))return false;
        if(this==PRESENCE){double own=EnergyHelper.getMaxEP(a),other=EnergyHelper.getMaxEP(t);
            if(!Double.isFinite(own)||!Double.isFinite(other)||own<1||other/own<=.3)return false;}
        var b=SkillAPI.getSkillsFrom(a);return b!=null&&b.getSkill(id).orElse(null)==i;
    }
    private boolean budget(Mob a,ManasSkillInstance i){
        var x=TensuraStorages.getExistenceFrom(a);
        if(x==null||!Double.isFinite(x.getAura())||!Double.isFinite(x.getMagicule())||i.onCoolDown(0)||!i.canActivateSkill(a,0))return false;
        if(this==PRESENCE)return x.getAura()>=ap+1;
        if(!a.getAttributes().hasAttribute(TensuraAttributes.MAX_MAGICULE))return false;
        double max=a.getAttributeValue(TensuraAttributes.MAX_MAGICULE);
        return Double.isFinite(max)&&max>0&&x.getMagicule()>=mp+Math.max(1D,max*.1D);
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        var r=adapter(i);var t=a.getTarget();
        return r!=null&&r.live(a,t,i)&&r.budget(a,i)&&(r!=PRESENCE||!t.hasEffect(MobEffects.MOVEMENT_SLOWDOWN)&&!t.hasEffect(MobEffects.WEAKNESS));
    }
    public AciApi.Role role(){return this==TREMOUR?AciApi.Role.DAMAGE:AciApi.Role.CONTROL;}
    public int mode(){return 0;}
    public double priority(){return this==TREMOUR?74:67;}
    public int castTicks(Mob a,ManasSkillInstance i){return this.cast;}
    public double range(Mob a,ManasSkillInstance i){return radius-2;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return a.getTarget()==t&&adapter(i)==this&&candidate(a,i);}
    public boolean pressed(){return this==PRESENCE;}
    public Boolean observedControl(LivingEntity t){return this==PRESENCE&&t.hasEffect(MobEffects.WEAKNESS)&&t.hasEffect(MobEffects.MOVEMENT_SLOWDOWN);}
    static boolean run(ScopedNightmareRadial r,Mob a,LivingEntity t,ManasSkillInstance i,int k,BooleanSupplier original){
        if(ACTIVE.get()!=null||!(t instanceof Mob foe)||r!=adapter(i)||a.getTarget()!=t||!candidate(a,i))return false;
        var f=new Frame(a,foe,i,r,k);if(!f.ready())return false;
        ACTIVE.set(f);
        try{return original.getAsBoolean()&&f.paid&&f.selected&&i.getCoolDown(0)==r.cooldown
            &&(r==TREMOUR?f.hit:f.weak&&f.slow);}
        catch(Declined denied){return false;}finally{ACTIVE.remove();}
    }
    public static boolean enter(LivingEntity a,ManasSkillInstance i,int key,int mode,boolean presence){
        var f=ACTIVE.get();if(f==null||f.a!=a)return true;
        if(f.began||f.i!=i||mode!=0||key!=f.key||f.route!=(presence?PRESENCE:TREMOUR)||!f.ready())return false;
        f.began=true;return true;
    }
    public static boolean debit(LivingEntity a,ManasSkillInstance i,int mode,boolean presence,double ap,double mp,BooleanSupplier original){
        var f=ACTIVE.get();if(f==null||f.a!=a)return original.getAsBoolean();
        if(!f.began||f.attempted||mode!=0||f.route!=(presence?PRESENCE:TREMOUR)
            ||presence&&(ap!=f.route.ap||mp!=0)||!presence&&i!=f.i||!f.ready()||!f.route.budget(f.a,f.i))return true;
        f.attempted=true;
        var x=TensuraStorages.getExistenceFrom(a);double magic=x.getMagicule(),aura=x.getAura();
        if(original.getAsBoolean())return true;
        f.paid=TensuraStorages.getExistenceFrom(a)==x&&Math.abs(magic-x.getMagicule()-f.route.mp)<1e-6&&Math.abs(aura-x.getAura()-f.route.ap)<1e-6;
        return !f.paid;
    }
    public static <T extends Entity> List<T> targets(LivingEntity a,AABB box,Class<T> type,Predicate<? super T> nativePred,
                                                    Function<Predicate<? super T>,List<T>> original){
        var f=ACTIVE.get();if(f==null||f.a!=a)return original.apply(nativePred);
        var b=a.getBoundingBox().inflate(f.route.radius);
        if(!f.paid||f.selected||!f.ready()||!LivingEntity.class.equals(type)||!type.isInstance(f.t)
            ||b.minX!=box.minX||b.minY!=box.minY||b.minZ!=box.minZ||b.maxX!=box.maxX||b.maxY!=box.maxY||b.maxZ!=box.maxZ)throw new Declined();
        var target=type.cast(f.t);var actual=original.apply(p->p==target&&nativePred.test(p)&&f.ready());
        if(actual.size()!=1||actual.getFirst()!=target||!f.ready())throw new Declined();
        f.selected=true;return actual;
    }
    public static boolean damage(LivingEntity t,DamageSource d,float n,BooleanSupplier original){
        var f=ACTIVE.get();if(f==null)return original.getAsBoolean();
        if(f.route!=TREMOUR||!f.paid||!f.selected||f.hit||!f.ready()||t!=f.t||n!=150f||d.getEntity()!=f.a
            ||!d.is(TensuraDamageTypes.MAGIC_GENERIC)||!(d instanceof TensuraDamageSource s)
            ||s.tensura$getAbilityInstance()!=f.i||s.tensura$getAbilityMode()!=0)return false;
        f.hit=true;return original.getAsBoolean();
    }
    public static boolean apply(LivingEntity t,MobEffectInstance e,Entity source,BooleanSupplier original){
        var f=ACTIVE.get();if(f==null)return original.getAsBoolean();
        if(f.route!=PRESENCE||!f.paid||!f.selected||!f.ready()||t!=f.t||source!=f.a||e.getDuration()!=100)return false;
        boolean weak=e.is(MobEffects.WEAKNESS)&&e.getAmplifier()==1&&!f.weak&&!t.hasEffect(MobEffects.WEAKNESS);
        boolean slow=e.is(MobEffects.MOVEMENT_SLOWDOWN)&&e.getAmplifier()==0&&!f.slow&&!t.hasEffect(MobEffects.MOVEMENT_SLOWDOWN);
        if(!weak&&!slow)return false;
        boolean applied=original.getAsBoolean();
        if(weak)f.weak=applied;if(slow)f.slow=applied;return applied;
    }
    public static void vetoLowRatio(LivingEntity a){var f=ACTIVE.get();if(f!=null&&f.a==a)throw new Declined();}
}
