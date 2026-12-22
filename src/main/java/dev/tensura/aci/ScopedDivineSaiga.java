package dev.tensura.aci;

import com.github.hvnbael.trnightmare.ability.skill.unique.DivineLightningSkill;
import com.github.hvnbael.trnightmare.ability.skill.unique.divinelightning.DivineLightningCombat;
import com.github.hvnbael.trnightmare.config.ability.skill.DivineLightningConfig;
import dev.tensura.aci.mixin.ScopedNativePegasusContactFrame;
import io.github.manasmods.manascore.skill.api.ManasSkill;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.damage.TensuraDamageTypes;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.entity.monster.OrcDisasterEntity;
import io.github.manasmods.tensura.entity.monster.OrcEntity;
import io.github.manasmods.tensura.registry.entity.MonsterEntityTypes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.EnergyHelper;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Exact ordinary not-equipped native Saiga press, both full provider recipient passes. */
public enum ScopedDivineSaiga implements AciApi.Adapter {
    INPUT;
    public static final String TYPE="com.github.hvnbael.trnightmare.ability.skill.unique.DivineLightningSkill";
    public static final String RUNTIME="com.github.hvnbael.trnightmare.ability.skill.unique.divinelightning.DivineLightningCombat";
    public interface Woven {}
    private static final ResourceLocation ID=ResourceLocation.parse("trnightmare:divine_lightning");
    private static final int MODE=1,CD=60,BLIND=40;
    private static final double MP=15000D,SPAN=40D,WIDTH=2.5D,FLASH=12D,ACI_RANGE=20D;
    private static final float RAW=250F;
    private static final ThreadLocal<Frame> ACTIVE=new ThreadLocal<>();
    private static final class Pin{static final boolean OK=VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()
        &&OfflinePackProjectileProfile.matchesManifest("/aci/profiles/skeleton-250.sha256",68);}
    private static final class Declined extends RuntimeException{Declined(){super(null,null,false,false);}}
    private record Beam(Vec3 from,Vec3 ends,AABB contact,AABB flash){}
    private static final class Frame {
        final GoblinEntity a;final OrcDisasterEntity t;final ServerLevel w;final ManasSkillInstance i;final int key;final long time;
        Beam shape;DamageSource raw;
        boolean press,body,attempted,paid,insideZap,reset,hurtInvoked,accepted,sawBlind,blinded,failed;
        int queries,oldTimer;
        Frame(GoblinEntity a,OrcDisasterEntity t,ManasSkillInstance i,int key){
            this.a=a;this.t=t;this.i=i;this.key=key;w=(ServerLevel)a.level();time=w.getGameTime();
        }
    }
    static ScopedDivineSaiga adapter(ManasSkillInstance i){
        return Settings.enabled&&Settings.verifiedDefaults&&Settings.nightmaresMagic&&Settings.scopedDivineSaiga
            &&!Settings.legacyNativeAdapters&&Pin.OK&&i!=null&&ID.equals(i.getSkillId())&&i.getModes()==4
            &&i.getSkill() instanceof DivineLightningSkill&&i.getSkill() instanceof Woven
            &&i.getSkill().getClass().getName().equals(TYPE)?INPUT:null;
    }
    private static boolean config(){
        var c=DivineLightningConfig.get();
        return c!=null&&c.maxMastery==1000&&c.saigaRange==SPAN&&c.saigaWidth==WIDTH&&c.saigaBlindRadius==FLASH
            &&c.saigaBlindSeconds==2D&&c.saigaDamage==RAW&&c.saigaMagiculeCost==MP&&c.saigaCooldownSeconds==CD;
    }
    private static boolean exact(ServerLevel w,LivingEntity e){
        return e.isAlive()&&!e.isRemoved()&&e.level()==w&&w.getEntity(e.getUUID())==e&&w.getEntity(e.getId())==e;
    }
    private static boolean bare(LivingEntity e){
        for(var k:EquipmentSlot.values())if(!e.getItemBySlot(k).isEmpty())return false;
        return true;
    }
    private static boolean pair(Frame f){
        var a=f.a;var t=f.t;var w=f.w;var i=f.i;
        if(!w.getServer().isSameThread()||adapter(i)==null||!config()||!exact(w,a)||!exact(w,t)
            ||a.getClass()!=GoblinEntity.class||a.getType()!=MonsterEntityTypes.GOBLIN.get()
            ||t.getClass()!=OrcDisasterEntity.class||t.getType()!=MonsterEntityTypes.ORC_DISASTER.get()||t.getMaxHealth()!=700F
            ||a.getTarget()!=t||t.getTarget()!=a||!a.canAttack(t)||!t.canAttack(a)||!DivineLightningCombat.valid(a,t)
            ||a.isAlliedTo(t)||t.isAlliedTo(a)||a.isNoAi()||t.isNoAi()||a.isBaby()||t.isBaby()||a.isPassenger()||a.isVehicle()
            ||t.isPassenger()||t.isVehicle()||a.isInLiquid()||t.isInLiquid()||a.isSleeping()||a.isShiftKeyDown()||a.isUsingItem()
            ||a.isInvulnerable()||t.isInvulnerable()||a.hasInfiniteMaterials()||!bare(a)
            ||!Combat.eligibleBaseDelayedAttack(a,t)||!Combat.ordinaryMovementMob(a)||StockCastOwnership.blocksAci(a)
            ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)||!NativeOwnership.singleOwnerLane(a,t,null)
            ||NativeOrigins.changing(a)||NativeOrigins.changing(t)||SerpentLance.summoned(a)||SerpentLance.summoned(t)
            ||w.players().stream().anyMatch(p->p.distanceToSqr(a)<4096D||p.distanceToSqr(t)<4096D)
            ||i.isTemporarySkill()||i.isSubInstance()||i.shouldRemove()||i.isToggled()||!i.canInteractSkill(a)
            ||!Double.isFinite(i.getMastery())||!i.isMastered(a)
            ||i.getTag()!=null&&(i.getTag().getBoolean("DivineLightningEquip")||i.getTag().getBoolean("DivineLightningScales")))return false;
        var b=SkillAPI.getSkillsFrom(a);
        return b!=null&&b.getSkill(ID).orElse(null)==i;
    }
    private static boolean funds(Frame f){
        var ep=TensuraStorages.getExistenceFrom(f.a);double cap=EnergyHelper.getMaxMagicule(f.a);
        return ep!=null&&Double.isFinite(cap)&&cap>0&&Double.isFinite(ep.getMagicule())&&Double.isFinite(ep.getAura())
            &&ep.getMagicule()>=MP+Math.max(1D,cap*.1D)&&!f.i.onCoolDown(MODE)&&f.i.canActivateSkill(f.a,MODE);
    }
    private static boolean slot(Frame f){
        var q=TensuraStorages.getAbilityFrom(f.a);
        return q!=null&&q.isAbilityInActivePreset(f.key,f.i.getSkill(),MODE);
    }
    private static boolean loaded(ServerLevel w,AABB b){
        return b.minY>=w.getMinBuildHeight()&&b.maxY<w.getMaxBuildHeight()&&w.getWorldBorder().isWithinBounds(b)
            &&w.hasChunksAt(BlockPos.containing(b.minX,b.minY,b.minZ),BlockPos.containing(b.maxX,b.maxY,b.maxZ));
    }
    private static boolean alliesClear(Frame f){
        var b=f.t.getBoundingBox().inflate(32D);
        return loaded(f.w,b)&&f.w.getEntitiesOfClass(OrcEntity.class,b,e->e.isAlive()&&e!=f.t).isEmpty();
    }
    private static boolean clear(Frame f){
        return f.t.getHealth()>RAW+8F&&f.t.getAbsorptionAmount()==0F&&ScopedNuclearProtection.clear(f.t)&&alliesClear(f);
    }
    private static boolean finite(Vec3 p){return Double.isFinite(p.x)&&Double.isFinite(p.y)&&Double.isFinite(p.z);}
    private static double dist(Vec3 p,Vec3 a,Vec3 b){
        var ab=b.subtract(a);double len=ab.lengthSqr();if(len<1E-6)return p.distanceTo(a);
        double part=net.minecraft.util.Mth.clamp(p.subtract(a).dot(ab)/len,0D,1D);
        return p.distanceTo(a.add(ab.scale(part)));
    }
    private static Beam shape(Frame f){
        var a=f.a;var t=f.t;var w=f.w;
        var v=a.getViewVector(1F);if(!finite(v)||v.lengthSqr()<.999D||v.lengthSqr()>1.001D)return null;
        var start=a.getEyePosition().add(v.scale(.8D)).subtract(0,.25D,0);
        var full=start.add(v.scale(SPAN));
        if(!finite(start)||!finite(full)||!loaded(w,new AABB(start,full).inflate(.3D)))return null;
        var hit=w.clip(new ClipContext(start,full,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,a));
        var end=hit.getType()==HitResult.Type.MISS?full:hit.getLocation();
        var line=new AABB(start,end);var contact=line.inflate(WIDTH+2D);var flash=line.inflate(FLASH);
        var center=t.getBoundingBox().getCenter();
        if(!loaded(w,flash)||!contact.intersects(t.getBoundingBox())||!flash.intersects(t.getBoundingBox())
            ||center.subtract(start).dot(v)<.6D||center.subtract(start).dot(v)>start.distanceTo(end)-.2D
            ||dist(center,start,end)>WIDTH+t.getBbWidth()*.5D||dist(t.getEyePosition(),start,end)>FLASH)return null;
        if(!w.getEntitiesOfClass(LivingEntity.class,flash,e->e.isAlive()&&e!=a&&e!=t).isEmpty())return null;
        return new Beam(start,end,contact,flash);
    }
    private static boolean sameBox(AABB x,AABB y){
        return Math.abs(x.minX-y.minX)<1E-8&&Math.abs(x.minY-y.minY)<1E-8&&Math.abs(x.minZ-y.minZ)<1E-8
            &&Math.abs(x.maxX-y.maxX)<1E-8&&Math.abs(x.maxY-y.maxY)<1E-8&&Math.abs(x.maxZ-y.maxZ)<1E-8;
    }
    private static boolean current(Frame f){
        if(!pair(f)||!slot(f)||f.shape==null||f.w.getGameTime()!=f.time)return false;
        var n=shape(f);return n!=null&&f.shape.from.distanceToSqr(n.from)<1E-12&&f.shape.ends.distanceToSqr(n.ends)<1E-12;
    }
    private static Frame make(Mob a,LivingEntity t,ManasSkillInstance i,int key){
        return a instanceof GoblinEntity g&&t instanceof OrcDisasterEntity o&&a.level() instanceof ServerLevel?new Frame(g,o,i,key):null;
    }
    private static boolean opportunity(Frame f){
        return f!=null&&pair(f)&&funds(f)&&clear(f)&&f.a.onGround()&&!f.t.hasEffect(MobEffects.BLINDNESS)
            &&f.a.distanceToSqr(f.t)>=16D&&f.a.distanceToSqr(f.t)<=ACI_RANGE*ACI_RANGE;
    }
    static boolean candidate(Mob a,ManasSkillInstance i){return opportunity(make(a,a.getTarget(),i,-1));}
    static boolean aim(Mob a,LivingEntity t,ManasSkillInstance i){
        var f=make(a,t,i,-1);if(!opportunity(f))return false;
        a.lookAt(Anchor.EYES,t.getBoundingBox().getCenter());a.setYHeadRot(a.getYRot());
        return shape(f)!=null;
    }
    public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    public int mode(){return MODE;}
    public double range(Mob a,ManasSkillInstance i){return ACI_RANGE;}
    public double priority(){return 80D;}
    public int castTicks(Mob a,ManasSkillInstance i){return 0;}
    public boolean pressed(){return true;}
    public double estimatedMagiculeCost(Mob a,LivingEntity t,ManasSkillInstance i,double ignored){return MP;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return t==a.getTarget()&&candidate(a,i);}
    static boolean press(Mob a,LivingEntity t,ManasSkillInstance i,int key,BooleanSupplier stock){
        var f=make(a,t,i,key);if(ACTIVE.get()!=null||f==null||!slot(f)||!aim(a,t,i))return false;
        f.shape=shape(f);if(f.shape==null)return false;ACTIVE.set(f);
        try{return stock.getAsBoolean()&&f.paid&&f.hurtInvoked&&f.accepted&&f.blinded&&!f.failed&&f.i.getCoolDown(MODE)==CD;}
        catch(Declined no){return false;}finally{ACTIVE.remove();}
    }
    public static boolean noHold(LivingEntity a,ManasSkill skill,int mode){
        var f=ACTIVE.get();return f!=null&&a==f.a&&skill==f.i.getSkill()&&mode==MODE;
    }
    public static boolean entered(LivingEntity a,ManasSkillInstance i,int key,int mode){
        var f=ACTIVE.get();if(f==null||a!=f.a)return true;
        if(f.press||i!=f.i||key!=f.key||mode!=MODE||!current(f)||!opportunity(f))throw new Declined();
        f.press=true;return true;
    }
    public static void body(DivineLightningSkill skill,ManasSkillInstance i,LivingEntity a,Runnable stock){
        var f=ACTIVE.get();if(f==null||a!=f.a){stock.run();return;}
        if(f.body||!f.press||skill!=i.getSkill()||i!=f.i||!current(f)||!opportunity(f))throw new Declined();
        f.body=true;stock.run();
    }
    public static boolean debit(LivingEntity a,double aura,double mp,BooleanSupplier stock){
        var f=ACTIVE.get();if(f==null||a!=f.a)return stock.getAsBoolean();
        if(!f.body||f.attempted||aura!=0D||mp!=MP||!current(f)||!opportunity(f))return true;
        f.attempted=true;var ep=TensuraStorages.getExistenceFrom(a);double before=ep.getMagicule(),ap=ep.getAura();
        if(stock.getAsBoolean())return true;
        f.paid=TensuraStorages.getExistenceFrom(a)==ep&&Math.abs(before-ep.getMagicule()-MP)<1E-6&&ep.getAura()==ap;
        return !f.paid;
    }
    public static <T extends Entity> List<T> targets(LivingEntity a,Level w,Class<T> type,AABB box,Supplier<List<T>> stock){
        var f=ACTIVE.get();if(f==null||a!=f.a)return stock.get();
        int scan=f.queries++;
        if(!f.paid||f.failed||!current(f)||w!=f.w||type!=LivingEntity.class||scan>1
            ||!sameBox(box,scan==0?f.shape.contact:f.shape.flash)||scan==1&&!f.hurtInvoked){
            f.failed=true;return List.of();
        }
        var actual=stock.get();
        if(actual.size()!=1||actual.getFirst()!=f.t){f.failed=true;return List.of();}
        return actual;
    }
    private static boolean raw(Frame f,DamageSource d,float n){
        return d!=null&&n==RAW&&d.is(TensuraDamageTypes.LIGHTNING_ELEMENTAL)&&d.getEntity()==f.a&&d.getDirectEntity()==f.a
            &&d instanceof TensuraDamageSource t&&t.tensura$getAbilityInstance()==f.i&&t.tensura$getAbilityMode()==MODE;
    }
    public static void zap(LivingEntity a,LivingEntity t,DamageSource d,float n,Runnable stock){
        var f=ACTIVE.get();if(f==null||a!=f.a){stock.run();return;}
        if(f.insideZap||f.raw!=null||f.failed||!f.paid||f.queries!=1||t!=f.t||!raw(f,d,n)
            ||!current(f)||!clear(f)||t.isInvulnerableTo(d)){f.failed=true;return;}
        f.raw=d;f.insideZap=true;f.oldTimer=t.invulnerableTime;
        try{stock.run();}
        finally{
            f.insideZap=false;
            if(f.reset&&!f.hurtInvoked&&t.invulnerableTime==0&&exact(f.w,t))t.invulnerableTime=f.oldTimer;
        }
    }
    public static void reset(LivingEntity t,int n,DamageSource d,Runnable stock){
        var f=ACTIVE.get();if(f==null||!f.insideZap||f.raw!=d){stock.run();return;}
        if(f.t!=t||f.reset||f.failed||n!=0||!current(f)||!clear(f)){f.failed=true;return;}
        f.reset=true;stock.run();
    }
    private static boolean hitAuthority(Frame f){
        return f.insideZap&&f.paid&&f.reset&&!f.failed&&f.queries==1&&current(f)&&ScopedNuclearProtection.clear(f.t)&&alliesClear(f);
    }
    public static boolean hurt(LivingEntity t,DamageSource d,float n,BooleanSupplier stock){
        var f=ACTIVE.get();
        if(f==null||!f.insideZap||d!=f.raw)return stock.getAsBoolean();
        if(f.hurtInvoked||t!=f.t||!raw(f,d,n)||!hitAuthority(f)){f.failed=true;return false;}
        f.accepted=ScopedNativePegasusContactFrame.externalNonlethal(t,d,f.a,n,()->hitAuthority(f),
            ()->{f.hurtInvoked=true;return stock.getAsBoolean();});
        return f.accepted;
    }
    public static boolean blocked(LivingEntity t,DamageSource d){
        var f=ACTIVE.get();
        return f!=null&&f.insideZap&&f.raw==d&&(f.t!=t||!hitAuthority(f));
    }
    public static boolean blind(LivingEntity a,LivingEntity t,MobEffectInstance e,Entity from,BooleanSupplier stock){
        var f=ACTIVE.get();if(f==null||a!=f.a)return stock.getAsBoolean();
        if(f.failed||f.sawBlind||!f.paid||f.queries!=2||!f.hurtInvoked||t!=f.t||from!=f.a||e==null
            ||!e.is(MobEffects.BLINDNESS)||e.getDuration()!=BLIND||e.getAmplifier()!=0
            ||e.isAmbient()||e.isVisible()||!e.showIcon()||t.hasEffect(MobEffects.BLINDNESS)||!current(f))return false;
        f.sawBlind=true;
        f.blinded=ScopedNightmareHybridStatus.plainRefresh(f,t,e,BLIND,0,
            ()->f.w.getGameTime()<f.time+BLIND+1&&pair(f),stock);
        return f.blinded;
    }
}
