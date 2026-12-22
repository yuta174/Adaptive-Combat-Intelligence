package dev.tensura.aci;

import com.github.hvnbael.trnightmare.ability.magic.blood.ConvergenceMagic;
import com.github.hvnbael.trnightmare.ability.magic.blood.PiercingBloodMagic;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmareBloodMagicConfig;
import com.github.hvnbael.trnightmare.entity.blood.PiercingBloodEntity;
import com.github.hvnbael.trnightmare.registry.NightmareMobEffects;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.damage.TensuraDamageTypes;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.EnergyHelper;
import java.lang.ref.WeakReference;
import java.util.*;
import java.util.function.*;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;

/** One genuinely paid pulse of the provider's held Piercing Blood plus exact native bleed. */
public enum ScopedPiercingBlood implements AciApi.Adapter {
    INPUT;
    public interface Woven {}
    public static final String SKILL="com.github.hvnbael.trnightmare.ability.magic.blood.PiercingBloodMagic";
    public static final String BODY="com.github.hvnbael.trnightmare.entity.blood.PiercingBloodEntity";
    static final ResourceLocation ID=ResourceLocation.parse("trnightmare:piercing_blood");
    private static final String BEAM="PiercingBloodBeam", COUNT="PiercingBloodConverged", MARK="aci_piercing_blood_owned";
    private static final int COOLDOWN=8, MIN_CAST=1, MAX_CAST=90;
    private static final double MP=45000D*(double)(4F/20F), RANGE=14D;
    private static final float HP=10F;
    private static final class Stack {
        static final boolean MATCH=OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11)
            &&StockCastOwnership.pinnedPair()&&VerifiedLanes.pinnedCore();
    }
    private enum Phase { PRESS,HOLD,RELEASE }
    private record Dispatch(Lease lease,Phase phase,int tick){}
    private record Split(Lease f,Entity target,DamageSource a,DamageSource b){}
    static boolean exactAmplifiableBlood(LivingEntity a,LivingEntity t,DamageSource source){
        var q=SPLIT.get();
        var f=PULSE.get();
        return q!=null&&f!=null&&q.f==f&&q.target==t&&q.a==source&&f.foe.get()==t&&f.actor.get()==a
            &&f.damageTried&&f.magicPaid&&f.hpPaid&&pulse(f)&&sourceOf(f,source)&&source.is(TensuraDamageTypes.BLOOD_RAY);
    }
    private static final ThreadLocal<Dispatch> ACTIVE=new ThreadLocal<>();
    private static final ThreadLocal<Lease> PULSE=new ThreadLocal<>();
    private static final ThreadLocal<Split> SPLIT=new ThreadLocal<>();
    private static final Map<Mob,Lease> INPUTS=new WeakHashMap<>();
    private static final Map<Mob,Long> NEXT=new WeakHashMap<>();
    private static final Map<PiercingBloodEntity,Lease> BODIES=new WeakHashMap<>();
    private static final ResourceLocation QUARANTINE=ResourceLocation.parse("tensura_aci:piercing_blood_failed_finish");
    private static final class Declined extends RuntimeException {Declined(){super(null,null,false,false);}}
    private static final class Lease {
        final WeakReference<Mob> actor,foe; final WeakReference<ManasSkillInstance> skill;
        final WeakReference<ServerLevel> world; final int key,cast,charges; final long started;final UUID token=UUID.randomUUID();
        WeakReference<PiercingBloodEntity> body=new WeakReference<>(null);
        WeakReference<CompoundTag> nativeTag=new WeakReference<>(null);
        int next,iframes; long until;
        boolean chargeRead,energyTried,magicPaid,reset,hpTried,hpPaid,pierced,damageTried,hit,bleedTried,released,revoked,closed;
        Vec3 origin,end; DamageSource source;
        Lease(Mob a,Mob t,ManasSkillInstance i,int key,int cast,int charges){
            actor=new WeakReference<>(a);foe=new WeakReference<>(t);skill=new WeakReference<>(i);world=new WeakReference<>((ServerLevel)a.level());
            this.key=key;this.cast=cast;this.charges=charges;started=a.level().getGameTime();
        }
        double nativeRange(){return 48D*(1D+charges*.25D);}
        float nativeDamage(){return (float)(70F*(1D+charges*.4D));}
    }
    static ScopedPiercingBlood adapter(ManasSkillInstance i){
        return Settings.enabled&&Settings.verifiedDefaults&&Settings.nightmaresMagic&&Settings.scopedPiercingBlood&&!Settings.legacyNativeAdapters
            &&Stack.MATCH&&i!=null&&ID.equals(i.getSkillId())&&i.getSkill() instanceof Woven
            &&i.getSkill().getClass().getName().equals(SKILL)&&i.getModes()==1?INPUT:null;
    }
    private static boolean config(){
        var all=NightmareBloodMagicConfig.get();if(all==null||all.PiercingBlood==null||all.BloodArmory==null)return false;
        var c=all.PiercingBlood;
        return c.castTime==3&&c.castTimeMastered==1&&c.magiculePerSecond==45000D&&c.selfDamagePerSecond==50F&&!c.selfDamageCanKill
            &&c.damagePerSecond==350F&&c.hitInterval==4&&c.range==48D&&c.radius==.8D&&c.bleedSeconds==4&&c.cooldown==COOLDOWN
            &&all.BloodArmory.bleedDamage==4F&&ConvergenceMagic.piercingDamage(0)==1D&&ConvergenceMagic.piercingDamage(1)==1.4D
            &&ConvergenceMagic.piercingRange(0)==1D&&ConvergenceMagic.piercingRange(1)==1.25D;
    }
    private static int casting(Mob a,ManasSkillInstance i){
        return ((PiercingBloodMagic)i.getSkill()).getCastingTime(i,a);
    }
    private static boolean pair(Mob a,Mob t,ManasSkillInstance i){
        if(a==null||t==null||adapter(i)==null||a.getClass()!=GoblinEntity.class||t.getClass()!=Zombie.class
            ||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()||t.level()!=w
            ||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t||a.getTarget()!=t||t.getTarget()!=a
            ||!a.isAlive()||!t.isAlive()||a.isRemoved()||t.isRemoved()||a.isBaby()||t.isBaby()||a.isNoAi()||t.isNoAi()
            ||a.isPassenger()||a.isVehicle()||t.isPassenger()||t.isVehicle()||!t.isPickable()||t.isInvulnerable()
            ||a.isUsingItem()||a.isSleeping()||a.isShiftKeyDown()||a.isInLiquid()||t.isInLiquid()||a.isAlliedTo(t)||t.isAlliedTo(a)
            ||a.distanceToSqr(t)<4D||a.distanceToSqr(t)>RANGE*RANGE||!a.hasLineOfSight(t)
            ||StockCastOwnership.blocksAci(a)||NativeOrigins.changing(a)||NativeOrigins.changing(t)
            ||!Combat.eligibleBaseDelayedAttack(a,t)||!Combat.ordinaryMovementMob(a)||!NativeOwnership.confirmedUnowned(a)
            ||!NativeOwnership.confirmedUnowned(t)||!NativeOwnership.singleOwnerLane(a,t,null)||SerpentLance.summoned(a)||SerpentLance.summoned(t)
            ||w.getNearestPlayer(a,64)!=null||w.getNearestPlayer(t,64)!=null||a.getPersistentData().getBoolean(QUARANTINE.toString())
            ||i.isTemporarySkill()||i.isSubInstance()||i.shouldRemove()||i.isMastered(a)||i.isToggled()
            ||!Double.isFinite(i.getMastery())||i.getMastery()<0||!i.canInteractSkill(a))return false;
        var book=SkillAPI.getSkillsFrom(a);
        return book!=null&&book.getSkill(ID).orElse(null)==i;
    }
    private static boolean resources(Mob a,ManasSkillInstance i,double reserve){
        var ep=TensuraStorages.getExistenceFrom(a);double max=EnergyHelper.getMaxMagicule(a);
        var magic=(PiercingBloodMagic)i.getSkill();
        return ep!=null&&Double.isFinite(max)&&max>0D&&Double.isFinite(ep.getMagicule())&&Double.isFinite(ep.getAura())
            &&ep.getMagicule()>=MP+reserve+Math.max(1D,max*.1D)&&Float.isFinite(a.getHealth())
            &&a.getHealth()>HP+1F&&a.getHealth()-HP>=a.getMaxHealth()*.35F
            &&magic.getMagiculeCost(a,i,0)==45000D&&magic.getAuraCost(a,i,0)==0D
            &&!magic.isCastingBlocked(i,a)&&!i.onCoolDown(0)&&i.canActivateSkill(a,0);
    }
    private static boolean emptyTag(ManasSkillInstance i){var n=i.getTag();return n==null||!n.contains(BEAM)&&!n.contains(COUNT);}
    private static boolean ownedChargeTag(Lease f,ManasSkillInstance i){
        var n=i==null?null:i.getTag();return f.chargeRead&&n!=null&&f.nativeTag.get()==n&&!n.contains(BEAM)&&n.contains(COUNT)&&n.getInt(COUNT)==f.charges;
    }
    private static boolean finite(Vec3 v){return v!=null&&Double.isFinite(v.lengthSqr());}
    private static boolean loaded(ServerLevel w,AABB x){
        return w.getWorldBorder().isWithinBounds(x)&&w.hasChunksAt(BlockPos.containing(x.minX,x.minY,x.minZ),BlockPos.containing(x.maxX,x.maxY,x.maxZ));
    }
    private static boolean ray(Mob a,Mob t,double range){
        var w=(ServerLevel)a.level();var start=PiercingBloodEntity.origin(a,1F);var look=a.getViewVector(1F);
        if(!finite(start)||!finite(look)||Math.abs(look.lengthSqr()-1D)>.005D||!loaded(w,new AABB(start,start.add(look.scale(range))).inflate(1.8D)))return false;
        var end=PiercingBloodEntity.end(a,1F,range);
        return finite(end)&&t.getBoundingBox().inflate(.8D).clip(start,end).isPresent()
            &&!t.getBoundingBox().inflate(.8D).contains(start);
    }
    private static boolean base(Mob a,Mob t,ManasSkillInstance i,double reserve){
        if(!pair(a,t,i)||!config()||!resources(a,i,reserve)||t.hasEffect(NightmareMobEffects.BLEEDING))return false;
        int z=casting(a,i);return z>=MIN_CAST&&z<=MAX_CAST;
    }
    static boolean canPrepareConvergence(Mob a,LivingEntity foe,ManasSkillInstance i){
        return foe instanceof Mob t&&base(a,t,i,500D)&&emptyTag(i)&&INPUTS.get(a)==null
            &&a.level().getGameTime()>=NEXT.getOrDefault(a,0L)&&ray(a,t,60D);
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        if(!(a.getTarget() instanceof Mob t)||!base(a,t,i,0D)||!emptyTag(i)||INPUTS.get(a)!=null
            ||a.level().getGameTime()<NEXT.getOrDefault(a,0L))return false;
        int ch=ScopedBloodTechniques.piercingCharges(a,t,i);return ch>=0&&ch<=1;
    }
    static boolean aim(Mob a,LivingEntity t,ManasSkillInstance i){
        if(t!=a.getTarget()||!candidate(a,i)||!(t instanceof Mob m))return false;
        int ch=ScopedBloodTechniques.piercingCharges(a,t,i);
        if(ch<0||ch>1)return false;
        a.lookAt(Anchor.EYES,t.getBoundingBox().getCenter());a.setYHeadRot(a.getYRot());
        return ray(a,m,48D*(1D+ch*.25D));
    }
    public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    public int mode(){return 0;}
    public double priority(){return 72D;}
    public double range(Mob a,ManasSkillInstance i){return RANGE;}
    public int castTicks(Mob a,ManasSkillInstance i){return adapter(i)==null?-1:casting(a,i)+1;}
    public double estimatedMagiculeCost(Mob a,LivingEntity t,ManasSkillInstance i,double nativeCost){return MP;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return t==a.getTarget()&&candidate(a,i);}
    private static boolean slot(Lease f){
        var a=f.actor.get();var i=f.skill.get();var slots=a==null?null:TensuraStorages.getAbilityFrom(a);
        return slots!=null&&i!=null&&slots.isAbilityInActivePreset(f.key,i.getSkill(),0);
    }
    private static boolean identity(Lease f){
        var a=f.actor.get();var i=f.skill.get();var w=f.world.get();
        var b=a==null?null:SkillAPI.getSkillsFrom(a);
        return a!=null&&a.isAlive()&&!a.isRemoved()&&i!=null&&w!=null&&w.getServer().isSameThread()
            &&a.level()==w&&w.getEntity(a.getUUID())==a&&b!=null&&b.getSkill(ID).orElse(null)==i
            &&INPUTS.get(a)==f&&w.getGameTime()>=f.started&&w.getGameTime()-f.started<=f.cast+12;
    }
    private static boolean before(Lease f){
        var a=f.actor.get();var t=f.foe.get();var i=f.skill.get();
        return !f.revoked&&!f.closed&&identity(f)&&pair(a,t,i)&&slot(f)&&config()&&f.cast==casting(a,i);
    }
    private static boolean body(Lease f,boolean attached){
        var e=f.body.get();var w=f.world.get();var a=f.actor.get();var i=f.skill.get();
        if(e==null||w==null||a==null||i==null||e.level()!=w||w.getEntity(e.getUUID())!=e||e.isRemoved()||e.ending()
            ||e.owner()!=a||BODIES.get(e)!=f||e.range()!=f.nativeRange()||!e.getPersistentData().hasUUID(MARK)
            ||!f.token.equals(e.getPersistentData().getUUID(MARK)))return false;
        if(!attached)return true;
        var n=i.getTag();
        return n!=null&&f.nativeTag.get()==n&&n.hasUUID(BEAM)&&e.getUUID().equals(n.getUUID(BEAM))&&n.getInt(COUNT)==f.charges;
    }
    static boolean press(Mob a,LivingEntity target,ManasSkillInstance i,int key,BooleanSupplier stock){
        if(ACTIVE.get()!=null||!(target instanceof Mob t)||!aim(a,target,i))return false;
        int ch=ScopedBloodTechniques.piercingCharges(a,t,i);
        if(ch<0||ch>1)return false;
        var f=new Lease(a,t,i,key,casting(a,i),ch);
        INPUTS.put(a,f);ACTIVE.set(new Dispatch(f,Phase.PRESS,-1));
        boolean ok=false;
        try{ok=stock.getAsBoolean()&&before(f)&&emptyTag(i);return ok;}
        catch(Declined x){return false;}
        finally{ACTIVE.remove();if(!ok)INPUTS.remove(a,f);}
    }
    static boolean held(Mob a,LivingEntity target,ManasSkillInstance i,int key,int tick,BooleanSupplier nativeHeld,Runnable nativeRelease){
        var f=INPUTS.get(a);
        if(ACTIVE.get()!=null||f==null||f.closed||f.foe.get()!=target||f.skill.get()!=i||f.key!=key||f.next!=tick)return false;
        if(tick==f.cast+1){
            release(f,tick,nativeRelease);
            return false;
        }
        if(tick>f.cast||!before(f)||!emptyTag(i)||!resources(a,i,0D)
            ||ScopedBloodTechniques.piercingCharges(a,target,i)!=f.charges){
            release(f,tick,nativeRelease);return false;
        }
        if(tick==f.cast){
            a.lookAt(Anchor.EYES,target.getBoundingBox().getCenter());a.setYHeadRot(a.getYRot());
            if(!ray(a,f.foe.get(),f.nativeRange())||target.hasEffect(NightmareMobEffects.BLEEDING)){
                release(f,tick,nativeRelease);return false;
            }
        }
        ACTIVE.set(new Dispatch(f,Phase.HOLD,tick));
        boolean keep=false;
        try{
            keep=nativeHeld.getAsBoolean()&&before(f)&&(tick<f.cast?emptyTag(i):f.magicPaid&&f.hpPaid&&f.pierced&&body(f,true));
            if(keep)f.next++;
        }catch(Declined x){keep=false;}
        finally{ACTIVE.remove();}
        if(!keep)release(f,tick,nativeRelease);
        return keep;
    }
    private static void release(Lease f,int tick,Runnable stock){
        if(f.closed)return;
        var a=f.actor.get();var i=f.skill.get();boolean hasBody=body(f,true);
        if(!identity(f)||!slot(f)||!hasBody&&!emptyTag(i)&&!ownedChargeTag(f,i)){finish(a,i);return;}
        ACTIVE.set(new Dispatch(f,Phase.RELEASE,tick));
        try{
            stock.run();
            var e=f.body.get();
            f.released=emptyTag(i)&&(!hasBody||e!=null&&e.ending()&&i.getCoolDown(0)==COOLDOWN);
        }catch(Declined ignored){}finally{ACTIVE.remove();finish(a,i);}
    }
    // Classification when ManasCore invokes a native interrupt after our held callback has returned.
    public static boolean nativeRelease(LivingEntity a,ManasSkillInstance i,int tick,int key,int mode){
        if(!(a instanceof Mob m))return true;
        var f=INPUTS.get(m); if(f==null||f.skill.get()!=i||key!=f.key||mode!=0)return true;
        var d=ACTIVE.get();return d!=null&&d.lease==f&&d.phase==Phase.RELEASE&&d.tick==tick;
    }
    public static boolean nativeHold(LivingEntity a,ManasSkillInstance i,int tick,int mode,BooleanSupplier stock){
        if(!(a instanceof Mob m))return stock.getAsBoolean();
        var f=INPUTS.get(m);if(f==null||f.skill.get()!=i||mode!=0)return stock.getAsBoolean();
        var d=ACTIVE.get();
        return d!=null&&d.lease==f&&d.phase==Phase.HOLD&&d.tick==tick&&before(f)&&stock.getAsBoolean();
    }
    private static Dispatch active(LivingEntity a){
        var d=ACTIVE.get();return d!=null&&d.lease.actor.get()==a?d:null;
    }
    private static Lease threshold(Dispatch d){
        if(d==null)return null;var f=d.lease;
        return d.phase==Phase.HOLD&&d.tick==f.cast&&before(f)?f:null;
    }
    public static int charges(LivingEntity a,IntSupplier stock){
        var d=active(a);if(d==null)return stock.getAsInt();
        var f=threshold(d);
        if(f==null||f.chargeRead||!emptyTag(f.skill.get()))throw new Declined();
        int count=ScopedBloodTechniques.consumePiercing(a,f.foe.get(),f.skill.get(),stock);
        if(count!=f.charges||count<0||count>1)throw new Declined();
        var i=f.skill.get();var n=i==null?null:i.getTag();if(n==null||!emptyTag(i))throw new Declined();
        f.nativeTag=new WeakReference<>(n);f.chargeRead=true;return count;
    }
    public static boolean spawn(ServerLevel w,Entity body,LivingEntity a,double range,BooleanSupplier stock){
        var d=active(a);if(d==null)return stock.getAsBoolean();
        var f=threshold(d);
        if(f==null||!f.chargeRead||f.body.get()!=null||!(body instanceof PiercingBloodEntity e)||e.getClass()!=PiercingBloodEntity.class
            ||w!=f.world.get()||e.level()!=w||e.owner()!=a||range!=f.nativeRange()||e.range()!=range
            ||e.ending()||!e.position().equals(a.getEyePosition())||e.getPersistentData().contains(MARK)
            ||!ray(f.actor.get(),f.foe.get(),range))throw new Declined();
        f.body=new WeakReference<>(e); BODIES.put(e,f);e.getPersistentData().putUUID(MARK,f.token);
        if(!stock.getAsBoolean()||w.getEntity(e.getUUID())!=e)throw new Declined();
        return true;
    }
    public static boolean debit(LivingEntity a,double aura,double mp,BooleanSupplier stock){
        var d=active(a);if(d==null)return stock.getAsBoolean();
        var f=threshold(d);
        if(f==null||f.energyTried||!body(f,true)||aura!=0D||mp!=MP||!resources(f.actor.get(),f.skill.get(),0D)
            ||!ray(f.actor.get(),f.foe.get(),f.nativeRange()))throw new Declined();
        var x=TensuraStorages.getExistenceFrom(a); double before=x.getMagicule(),oldAura=x.getAura();f.energyTried=true;
        f.magicPaid=!stock.getAsBoolean()&&x==TensuraStorages.getExistenceFrom(a)
            &&Math.abs(before-x.getMagicule()-MP)<1e-6D&&x.getAura()==oldAura;
        if(!f.magicPaid)throw new Declined();return false;
    }
    public static boolean reset(LivingEntity a,int value){
        var d=active(a);if(d==null)return true;
        var f=threshold(d);
        if(f==null||!f.magicPaid||f.reset||value!=0||!body(f,true))throw new Declined();
        f.reset=true;f.iframes=a.invulnerableTime;return true;
    }
    public static boolean hp(LivingEntity a,DamageSource source,float amount,BooleanSupplier stock){
        var d=active(a);if(d==null)return stock.getAsBoolean();
        var f=threshold(d);
        if(f==null||!f.reset||!f.magicPaid||f.hpTried||amount!=HP||!body(f,true)||a.getHealth()<=HP+1F
            ||source==null||!source.is(TensuraDamageTypes.BLOOD_DRAIN)||source.getEntity()!=null||source.getDirectEntity()!=null)throw new Declined();
        float old=a.getHealth();f.hpTried=true;
        f.hpPaid=stock.getAsBoolean()&&a.isAlive()&&Math.abs(old-a.getHealth()-HP)<.001F;
        if(!f.hpPaid){if(a.isAlive()&&a.getHealth()==old)a.invulnerableTime=f.iframes;throw new Declined();}
        return true;
    }
    public static void pierce(ServerLevel w,ManasSkillInstance i,LivingEntity a,int mode,float damage,double range,Runnable stock){
        var d=active(a);if(d==null){stock.run();return;}
        var f=threshold(d);
        if(f==null||PULSE.get()!=null||!f.hpPaid||!f.magicPaid||f.pierced||w!=f.world.get()||i!=f.skill.get()
            ||mode!=0||damage!=f.nativeDamage()||range!=f.nativeRange()||!body(f,true)||!ray(f.actor.get(),f.foe.get(),range))throw new Declined();
        f.origin=PiercingBloodEntity.origin(a,1F);f.end=PiercingBloodEntity.end(a,1F,range);
        f.pierced=true;f.until=w.getGameTime()+80L;
        PULSE.set(f);try{stock.run();}finally{PULSE.remove();}
    }
    private static boolean pulse(Lease f){return before(f)&&f.hpPaid&&f.pierced&&body(f,true);}
    public static List<LivingEntity> query(ServerLevel w,AABB area,Predicate<? super LivingEntity> pred){
        var f=PULSE.get();if(f==null)return null;
        var t=f.foe.get();return w==f.world.get()&&pulse(f)&&area.equals(new AABB(f.origin,f.end).inflate(1.8D))
            &&area.intersects(t.getBoundingBox())&&pred.test(t)?List.of(t):List.of();
    }
    private static boolean sourceOf(Lease f,DamageSource src){
        var a=f.actor.get();
        return src!=null&&src.getEntity()==a&&src.getDirectEntity()==a&&src instanceof TensuraDamageSource d
            &&d.tensura$getAbilityInstance()==f.skill.get()&&d.tensura$getAbilityMode()==0;
    }
    public static boolean damage(LivingEntity t,DamageSource source,float damage,boolean reset,BooleanSupplier stock){
        var f=PULSE.get();if(f==null)return stock.getAsBoolean();
        if(!pulse(f)||f.damageTried||t!=f.foe.get()||!sourceOf(f,source)||!source.is(TensuraDamageTypes.BLOOD_RAY)
            ||damage!=f.nativeDamage()||!reset)return false;
        f.source=source;f.damageTried=true;f.hit=stock.getAsBoolean();
        Combat.projectileOutcome(f.actor.get(),t,ID,f.hit);return f.hit;
    }
    public static boolean split(Entity t,DamageSource element,float e,DamageSource arcane,float a,BooleanSupplier stock){
        var f=PULSE.get();if(f==null||f.source==null||!sourceOf(f,element)||!sourceOf(f,arcane))return stock.getAsBoolean();
        if(!pulse(f)||t!=f.foe.get()||SPLIT.get()!=null||!element.is(TensuraDamageTypes.BLOOD_RAY)||!arcane.is(TensuraDamageTypes.MAGIC_GENERIC)
            ||e!=f.nativeDamage()*.3F||a!=f.nativeDamage()-e)return false;
        SPLIT.set(new Split(f,t,element,arcane));
        try{return stock.getAsBoolean();}finally{SPLIT.remove();}
    }
    public static boolean splitNext(Entity t,DamageSource a,DamageSource b){
        var q=SPLIT.get();return q==null||q.target!=t||q.a!=a||q.b!=b||pulse(q.f);
    }
    public static boolean bleed(LivingEntity t,MobEffectInstance e,Entity source,BooleanSupplier stock){
        var f=PULSE.get();if(f==null)return stock.getAsBoolean();
        if(!pulse(f)||!f.hit||f.bleedTried||t!=f.foe.get()||source!=f.actor.get()||!e.is(NightmareMobEffects.BLEEDING)
            ||e.getDuration()!=80||e.getAmplifier()!=1||t.hasEffect(NightmareMobEffects.BLEEDING))return false;
        f.bleedTried=true;return ScopedNightmareHybridStatus.plainRefresh(f,t,e,80,1,()->residue(f),stock);
    }
    static boolean ownsBleed(Object owner){return owner instanceof Lease f&&f.bleedTried;}
    private static boolean residue(Lease f){
        var w=f.world.get();
        return !f.revoked&&f.hit&&f.until>0&&w!=null&&w.getGameTime()<f.until&&pair(f.actor.get(),f.foe.get(),f.skill.get())
            &&NightmareBloodMagicConfig.get().BloodArmory.bleedDamage==4F;
    }
    static void finish(Mob a,ManasSkillInstance i){
        if(a==null)return;var f=INPUTS.get(a);
        if(f==null||i!=null&&f.skill.get()!=i)return;
        if(!f.closed){f.closed=true;var e=f.body.get();var live=f.skill.get();
            if(f.energyTried)NEXT.put(a,a.level().getGameTime()+160L);
            if(e!=null&&!f.released){
                var n=live==null?null:live.getTag();
                if(e.owner()==a&&BODIES.get(e)==f&&!e.isRemoved())e.end();
                if(n!=null&&f.nativeTag.get()==n&&n.hasUUID(BEAM)&&e.getUUID().equals(n.getUUID(BEAM))){
                    n.remove(BEAM);if(n.getInt(COUNT)==f.charges)n.remove(COUNT);live.markDirty();
                }else if(n!=null&&ownedChargeTag(f,live)){n.remove(COUNT);live.markDirty();}
                a.getPersistentData().putBoolean(QUARANTINE.toString(),true);
                f.revoked=true;
            }else if(e==null&&ownedChargeTag(f,live)){
                live.getTag().remove(COUNT);live.markDirty();
            }
            if(f.revoked)ScopedNightmareHybridStatus.revoke(f);
        }
        // Keep a closed input only through the immediate ManasCore interruption callback.
        if(a.level() instanceof ServerLevel w&&w.getGameTime()-f.started>f.cast+12L)INPUTS.remove(a,f);
    }
    static void target(LivingChangeTargetEvent event){
        if(event.isCanceled()||!(event.getEntity() instanceof Mob m)||!(m.level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        ScopedNightmareHybridStatus.revokeIf(x->x instanceof Lease f&&(f.actor.get()==m&&f.foe.get()!=event.getNewAboutToBeSetTarget()
            ||f.foe.get()==m&&f.actor.get()!=event.getNewAboutToBeSetTarget()));
        for(var f:new ArrayList<>(INPUTS.values()))
            if(f.actor.get()==m&&f.foe.get()!=event.getNewAboutToBeSetTarget()
                ||f.foe.get()==m&&f.actor.get()!=event.getNewAboutToBeSetTarget())f.revoked=true;
    }
    static void leave(EntityLeaveLevelEvent event){
        if(!(event.getLevel() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        var e=event.getEntity();
        if(e instanceof PiercingBloodEntity b){var f=BODIES.remove(b);if(f!=null&&!f.closed&&!f.released)f.revoked=true;}
        if(e instanceof Mob m){var f=INPUTS.remove(m);if(f!=null)f.revoked=true;
            ScopedNightmareHybridStatus.revokeIf(x->x instanceof Lease h&&(h.actor.get()==m||h.foe.get()==m));}
    }
    static void post(net.neoforged.neoforge.event.tick.ServerTickEvent.Post e){
        if(INPUTS.isEmpty())return;
        for(var a:new ArrayList<>(INPUTS.keySet())){
            var f=INPUTS.get(a);var w=f==null?null:f.world.get();
            if(f!=null&&(w==null||w.getGameTime()-f.started>f.cast+12L||f.closed&&w.getGameTime()>f.started+f.next+2)){
                finish(a,f.skill.get());INPUTS.remove(a,f);
            }
        }
    }
}
