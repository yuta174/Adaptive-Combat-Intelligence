package dev.tensura.aci;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmareTrueDragonMagicConfig;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.ability.magic.Magic;
import io.github.manasmods.tensura.damage.*;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.world.TensuraGameRules;
import java.util.*;
import java.util.function.*;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.*;
import net.minecraft.world.phys.*;

public enum ScopedDragonLightning implements AciApi.Adapter {
    INPUT;
    public static final String DARK="com.github.hvnbael.trnightmare.ability.magic.truedragon.storm.DarkLightningMagic";
    public static final String CRIMSON="com.github.hvnbael.trnightmare.ability.magic.truedragon.headwind.CrimsonLightningMagic";
    public interface Hook {}
    private enum Lane {
        DARK_LIGHTNING("dark_lightning",DARK), CRIMSON_LIGHTNING("crimson_lightning",CRIMSON);
        final ResourceLocation id;final String type;
        Lane(String path,String type){this.id=ResourceLocation.fromNamespaceAndPath("trnightmare",path);this.type=type;}
    }
    private static final class Install {static final boolean PIN=OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11);}
    private static final ThreadLocal<Frame> ACTIVE=new ThreadLocal<>();
    private static final Map<Mob,Long> NEXT=new WeakHashMap<>();
    private static final class Declined extends RuntimeException{Declined(){super(null,null,false,false);}}
    private static final class Frame{
        final Mob a,t;final ServerLevel w;final ManasSkillInstance i;final int slot;final Lane r;final AABB area;
        boolean entered,tried,paid,selected,reset,hit;
        Frame(Mob a,Mob t,ManasSkillInstance i,Lane r,int slot,AABB area){
            this.a=a;this.t=t;this.i=i;this.r=r;this.slot=slot;w=(ServerLevel)a.level();this.area=area;
        }
        boolean live(){
            var slots=TensuraStorages.getAbilityFrom(a);
            return a.level()==w&&ScopedDragonLightning.live(a,t,i,r)&&slots!=null&&slots.isAbilityInActivePreset(slot,i.getSkill(),0);
        }
    }
    private static boolean enabled(){
        return Settings.enabled&&Settings.verifiedDefaults&&Settings.nightmaresMagic&&Settings.scopedDragonLightning
            &&!Settings.legacyNativeAdapters&&Install.PIN&&VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair();
    }
    private static Lane shape(ManasSkillInstance i){
        if(!enabled()||i==null||i.getModes()!=2||!(i.getSkill() instanceof Hook)||!(i.getSkill() instanceof Magic))return null;
        for(var r:Lane.values())if(r.id.equals(i.getSkillId())&&r.type.equals(i.getSkill().getClass().getName()))return r;
        return null;
    }
    private static boolean config(Mob a,ManasSkillInstance i,Lane r){
        if(!(i.getSkill() instanceof Magic m)||!m.canLearnSkill(i,a)||m.getMagiculeCost(a,i,0)!=500D||m.getAuraCost(a,i,0)!=0D)return false;
        var cfg=NightmareTrueDragonMagicConfig.get();if(cfg==null)return false;
        var c=r==Lane.DARK_LIGHTNING?(cfg.Storm==null?null:cfg.Storm.DarkLightning):(cfg.Headwind==null?null:cfg.Headwind.CrimsonLightning);
        return c!=null&&c.beamCost==500D&&c.beamRange==32D&&c.beamHitRadius==1.2D&&c.beamDamage==150f;
    }
    private static boolean noTerrain(Level w){return !w.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)&&!TensuraGameRules.canSkillGrief(w);}
    private static boolean live(Mob a,LivingEntity t,ManasSkillInstance i,Lane r){
        if(r==null||shape(i)!=r||t==null||t.getClass()!=Zombie.class||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()
            ||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t||t.level()!=w||!noTerrain(w)||a.getTarget()!=t||((Mob)t).getTarget()!=a
            ||!Combat.eligibleBaseDelayedAttack(a,t)||!Combat.ordinaryMovementMob(a)||StockCastOwnership.blocksAci(a)
            ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)||!NativeOwnership.singleOwnerLane(a,t,null)
            ||SerpentLance.summoned(a)||SerpentLance.summoned((Mob)t)||a.isBaby()||t.isBaby()||a.isNoAi()||((Mob)t).isNoAi()
            ||a.isSleeping()||a.isPassenger()||a.isVehicle()||a.isUsingItem()||a.isShiftKeyDown()||!a.onGround()||a.isInWaterOrBubble()
            ||t.isInvulnerable()||!t.isPickable()||a.distanceToSqr(t)<4||a.distanceToSqr(t)>576||!a.hasLineOfSight(t)
            ||w.getNearestPlayer(a,48)!=null||w.getNearestPlayer(t,48)!=null||i.isTemporarySkill()||i.isSubInstance()||i.shouldRemove()
            ||i.isToggled()||i.isMastered(a)||!Double.isFinite(i.getMastery())||i.getMastery()<0||!i.canInteractSkill(a)||!config(a,i,r))return false;
        var q=SkillAPI.getSkillsFrom(a);return q!=null&&q.getSkill(r.id).orElse(null)==i;
    }
    private static boolean budget(Mob a,ManasSkillInstance i){
        var x=TensuraStorages.getExistenceFrom(a);
        if(x==null||!a.getAttributes().hasAttribute(TensuraAttributes.MAX_MAGICULE)||i.onCoolDown(0)||!i.canActivateSkill(a,0))return false;
        double max=a.getAttributeValue(TensuraAttributes.MAX_MAGICULE);
        return Double.isFinite(max)&&max>0&&Double.isFinite(x.getMagicule())&&x.getMagicule()>=500D+Math.max(1D,max*.10D)&&Double.isFinite(x.getAura());
    }
    private static boolean loaded(ServerLevel w,AABB box){return w.getWorldBorder().isWithinBounds(box)
        &&w.hasChunksAt(BlockPos.containing(box.minX,box.minY,box.minZ),BlockPos.containing(box.maxX,box.maxY,box.maxZ));}
    private static AABB beam(Mob a,LivingEntity t){
        if(!(a.level() instanceof ServerLevel w))return null;
        var dir=a.getLookAngle().normalize();var start=a.getEyePosition().add(dir.scale(.6)).add(0,-.2,0);
        var end=start.add(dir.scale(32D));
        if(!Double.isFinite(dir.lengthSqr())||dir.lengthSqr()<.999||!loaded(w,new AABB(start,end).inflate(2.2D)))return null;
        var clip=w.clip(new ClipContext(start,end,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,a));
        if(clip.getType()!=HitResult.Type.MISS)end=clip.getLocation();
        var center=t.getBoundingBox().getCenter();var delta=center.subtract(start);double d=delta.dot(dir);
        if(d<.5||d>end.distanceTo(start)-.25||delta.subtract(dir.scale(d)).lengthSqr()>.81)return null;
        return new AABB(start,end).inflate(2.2D);
    }
    static ScopedDragonLightning adapter(ManasSkillInstance i){return shape(i)==null?null:INPUT;}
    static boolean candidate(Mob a,ManasSkillInstance i){
        var t=a.getTarget();return a.level().getGameTime()>=NEXT.getOrDefault(a,0L)&&live(a,t,i,shape(i))&&budget(a,i);
    }
    static boolean aim(Mob a,LivingEntity t,ManasSkillInstance i){
        if(a.getTarget()!=t||!candidate(a,i))return false;
        a.lookAt(Anchor.EYES,t.getBoundingBox().getCenter());a.setYHeadRot(a.getYRot());return beam(a,t)!=null;
    }
    public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    public int mode(){return 0;}
    public double range(Mob a,ManasSkillInstance i){return 24;}
    public double priority(){return 68;}
    public int castTicks(Mob a,ManasSkillInstance i){return 0;}
    public boolean pressed(){return true;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return a.getTarget()==t&&candidate(a,i);}
    static boolean press(Mob a,LivingEntity t,ManasSkillInstance i,int slot,BooleanSupplier nativePress){
        var r=shape(i);if(r==null||ACTIVE.get()!=null||!(t instanceof Mob foe)||!aim(a,t,i))return false;
        var box=beam(a,t);if(box==null)return false;
        var f=new Frame(a,foe,i,r,slot,box);if(!f.live())return false;ACTIVE.set(f);
        try{return nativePress.getAsBoolean()&&f.paid&&f.hit;}catch(Declined denied){return false;}
        finally{if(f.paid)NEXT.put(a,f.w.getGameTime()+100);ACTIVE.remove();}
    }
    public static boolean enter(LivingEntity a,ManasSkillInstance i,int k,int mode){
        var f=ACTIVE.get();if(f==null||f.a!=a)return true;
        if(f.entered||f.i!=i||f.slot!=k||mode!=0||!f.live())return false;
        f.entered=true;return true;
    }
    public static boolean debit(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier original){
        var f=ACTIVE.get();if(f==null||f.a!=a)return original.getAsBoolean();
        if(f.tried||!f.entered||f.i!=i||mode!=0||!f.live()||!budget(f.a,i)||!same(f.area,beam(f.a,f.t)))return true;
        f.tried=true;var ep=TensuraStorages.getExistenceFrom(a);double mp=ep.getMagicule(),ap=ep.getAura();
        if(original.getAsBoolean())return true;
        f.paid=TensuraStorages.getExistenceFrom(a)==ep&&Math.abs(mp-ep.getMagicule()-500D)<1e-6&&ap==ep.getAura();
        return !f.paid;
    }
    private static boolean same(AABB a,AABB b){return a!=null&&b!=null&&Math.abs(a.minX-b.minX)<1e-7&&Math.abs(a.minY-b.minY)<1e-7&&Math.abs(a.minZ-b.minZ)<1e-7
        &&Math.abs(a.maxX-b.maxX)<1e-7&&Math.abs(a.maxY-b.maxY)<1e-7&&Math.abs(a.maxZ-b.maxZ)<1e-7;}
    public static <T extends Entity> List<T> targets(ServerLevel w,LivingEntity a,AABB box,Class<T> type,Predicate<? super T> nativeTest,
                                                  Function<Predicate<? super T>,List<T>> original){
        var f=ACTIVE.get();if(f==null||f.a!=a)return original.apply(nativeTest);
        if(f.selected||!f.paid||!f.live()||f.w!=w||!same(f.area,box)||!type.isInstance(f.t)||!box.intersects(f.t.getBoundingBox()))throw new Declined();
        var t=type.cast(f.t);var list=original.apply(e->e==t&&f.live()&&nativeTest.test(e));
        if(list.size()!=1||list.getFirst()!=t||!f.live())throw new Declined();f.selected=true;return list;
    }
    public static void reset(LivingEntity a,LivingEntity t,int count,Runnable original){
        var f=ACTIVE.get();if(f==null||f.a!=a){original.run();return;}
        if(!f.paid||!f.selected||f.reset||!f.live()||t!=f.t||count!=0)throw new Declined();f.reset=true;original.run();
    }
    public static boolean damage(LivingEntity a,LivingEntity t,DamageSource d,float amt,BooleanSupplier original){
        var f=ACTIVE.get();if(f==null||f.a!=a)return original.getAsBoolean();
        if(!f.reset||f.hit||!f.paid||!f.selected||!f.live()||t!=f.t||amt!=150f||!d.is(TensuraDamageTypes.LIGHTNING_ELEMENTAL)
            ||d.getEntity()!=f.a||!(d instanceof TensuraDamageSource s)||s.tensura$getAbilityInstance()!=f.i||s.tensura$getAbilityMode()!=0)return false;
        f.hit=true;return original.getAsBoolean();
    }
    public static boolean terrain(LivingEntity a,Level w,BooleanSupplier original){
        var stock=original.getAsBoolean();var f=ACTIVE.get();
        if(f!=null&&f.a==a&&(stock||w!=f.w||!noTerrain(w)))throw new Declined();
        return stock;
    }
}
