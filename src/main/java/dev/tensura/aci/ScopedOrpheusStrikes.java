package dev.tensura.aci;

import com.github.hvnbael.trnightmare.config.ability.skill.NightmareUltSkillConfig;
import dev.tensura.aci.mixin.ScopedOrpheusGeometry;
import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.TensuraSkill;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.damage.TensuraDamageTypes;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Two original-foe manual modes of the same native Orpheus owner; not a kit/ultimate grant. */
public enum ScopedOrpheusStrikes implements AciApi.Adapter {
    SONIC(0,100,1,100F,18D,TensuraDamageTypes.SOUND_BLAST),
    REQUIEM(1,500,5,175F,7D,TensuraDamageTypes.MIND_REQUIEM);
    public static final String BASE="com.github.hvnbael.trnightmare.ability.skill.ultimate.orpheus.";
    public static final String SKILL=BASE+"OrpheusSkill",CORE=BASE+"OrpheusCore";
    private static final ResourceLocation ID=ResourceLocation.parse("trnightmare:orpheus");
    private final int mode,mp,cd;
    private final float hit;
    private final double reach;
    private final ResourceKey<DamageType> type;
    public interface NativeOwner {}
    ScopedOrpheusStrikes(int mode,int mp,int cd,float hit,double reach,ResourceKey<DamageType> type){
        this.mode=mode;this.mp=mp;this.cd=cd;this.hit=hit;this.reach=reach;this.type=type;
    }
    private static final class Profile{static final boolean EXACT=OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11);}
    private static final class Frame{
        final ScopedOrpheusStrikes lane;
        final Mob a,t;final ManasSkillInstance i;final ServerLevel w;final int key;
        boolean entered,billing,attempted,paid,picked,revoked,physicalFrames,physical,spiritFrames,spirit;
        Frame(ScopedOrpheusStrikes lane,Mob a,Mob t,ManasSkillInstance i,int key){
            this.lane=lane;this.a=a;this.t=t;this.i=i;this.key=key;this.w=(ServerLevel)a.level();
        }
        boolean safe(){
            var slots=TensuraStorages.getAbilityFrom(a);
            return !revoked&&a.level()==w&&live(lane,a,t,i)&&Combat.authorizesDirectPress(a,t,i,lane.mode)
                &&slots!=null&&slots.isAbilityInActivePreset(key,i.getSkill(),lane.mode);
        }
    }
    private static final ThreadLocal<Frame> ACTIVE=new ThreadLocal<>();
    static boolean matches(ManasSkillInstance i){
        return Settings.enabled&&Settings.verifiedDefaults&&Settings.nightmaresMagic&&Settings.orpheusStrikes
            &&!Settings.legacyNativeAdapters&&Profile.EXACT&&StockCastOwnership.pinnedPair()
            &&i!=null&&ID.equals(i.getSkillId())&&i.getModes()==4&&i.getSkill() instanceof NativeOwner&&SKILL.equals(i.getSkill().getClass().getName());
    }
    static List<AciApi.Adapter> adapters(ManasSkillInstance i){return matches(i)?List.of(SONIC,REQUIEM):List.of();}
    private static boolean config(ScopedOrpheusStrikes r,Mob a,ManasSkillInstance i){
        var config=ConfigRegistry.getConfig(NightmareUltSkillConfig.class);if(config==null)return false;
        var c=config.Orpheus;
        return c!=null&&(r==SONIC?c.blastCost==100D&&c.blastRange==20D&&c.blastCooldownSeconds==1&&c.blastDamage==100F:
            c.requiemCost==500D&&c.requiemArea==15D&&c.requiemCooldownSeconds==5&&c.requiemDamage==175F&&c.requiemSpiritualDamage==125F)
            &&i.getSkill() instanceof TensuraSkill s&&s.getMagiculeCost(a,i,r.mode)==r.mp&&s.getAuraCost(a,i,r.mode)==0D;
    }
    private static boolean live(ScopedOrpheusStrikes r,Mob a,Mob t,ManasSkillInstance i){
        if(!matches(i)||a.getClass()!=GoblinEntity.class||t.getClass()!=Zombie.class||!(a.level() instanceof ServerLevel w)
            ||!w.getServer().isSameThread()||t.level()!=w||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t
            ||a.getTarget()!=t||t.getTarget()!=a||!a.isAlive()||!t.isAlive()||a.isBaby()||t.isBaby()||a.isNoAi()||t.isNoAi()
            ||t.isInvulnerable()||!t.isPickable()||a.distanceToSqr(t)>r.reach*r.reach||!a.hasLineOfSight(t)
            ||!Combat.eligibleBaseDelayedAttack(a,t)||StockCastOwnership.blocksAci(a)||!Combat.ordinaryMovementMob(a)
            ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)||!NativeOwnership.singleOwnerLane(a,t,null)
            ||SerpentLance.summoned(a)||SerpentLance.summoned(t)||NativeOrigins.changing(a)||NativeOrigins.changing(t)||DragonForceModes.carrying(a)
            ||w.getNearestPlayer(a,48)!=null||w.getNearestPlayer(t,48)!=null||a.isShiftKeyDown()||a.isUsingItem()||a.isSleeping()
            ||i.isTemporarySkill()||i.isSubInstance()||i.shouldRemove()||i.isToggled()||i.getMastery()<0||i.isMastered(a)
            ||!i.canInteractSkill(a)||!config(r,a,i))return false;
        var book=SkillAPI.getSkillsFrom(a);return book!=null&&book.getSkill(ID).orElse(null)==i&&ScopedOrpheusGeometry.aci$enemy(a,t);
    }
    private static boolean energy(ScopedOrpheusStrikes r,Mob a,ManasSkillInstance i){
        var ep=TensuraStorages.getExistenceFrom(a);
        double cap=a.getAttributeValue(TensuraAttributes.MAX_MAGICULE);
        return ep!=null&&Double.isFinite(cap)&&cap>0&&Double.isFinite(ep.getMagicule())&&Double.isFinite(ep.getAura())
            &&ep.getMagicule()>=r.mp+Math.max(1D,cap*.1)&&!i.onCoolDown(r.mode)&&i.canActivateSkill(a,r.mode);
    }
    boolean candidate(Mob a,ManasSkillInstance i){
        return a.getTarget() instanceof Mob t&&a.distanceToSqr(t)>=1.5D&&live(this,a,t,i)&&energy(this,a,i);
    }
    static boolean possible(Mob a,ManasSkillInstance i){return SONIC.candidate(a,i)||REQUIEM.candidate(a,i);}
    private static boolean loaded(ServerLevel w,AABB b){
        return w.getWorldBorder().isWithinBounds(b)&&w.hasChunksAt(BlockPos.containing(b.minX,b.minY,b.minZ),BlockPos.containing(b.maxX,b.maxY,b.maxZ));
    }
    private boolean geometry(Mob a,Mob t){
        var w=(ServerLevel)a.level();
        if(this==REQUIEM){
            var box=AABB.ofSize(a.position().add(0,a.getBbHeight()*.5,0),15D,15D,15D);
            return loaded(w,box.inflate(1D))&&box.intersects(t.getBoundingBox());
        }
        var eye=a.getEyePosition();var far=eye.add(a.getLookAngle().scale(20D));
        if(!loaded(w,new AABB(eye,far).inflate(2D)))return false;
        Vec3 from=eye.subtract(0,.25,0),end=ScopedOrpheusGeometry.aci$end(a,20D);
        var body=t.getBoundingBox().inflate(.9);
        return body.clip(from,end).isPresent()||body.contains(from);
    }
    boolean aim(Mob a,LivingEntity t,ManasSkillInstance i){
        if(t!=a.getTarget()||!(t instanceof Mob foe)||!candidate(a,i))return false;
        a.lookAt(Anchor.EYES,t.getBoundingBox().getCenter());a.setYHeadRot(a.getYRot());
        return geometry(a,foe);
    }
    public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    public int mode(){return mode;}
    public boolean pressed(){return true;}
    public int castTicks(Mob a,ManasSkillInstance i){return 0;}
    public double priority(){return this==SONIC?70D:76D;}
    public double range(Mob a,ManasSkillInstance i){return reach;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return t==a.getTarget()&&candidate(a,i);}
    boolean press(Mob a,LivingEntity t,ManasSkillInstance i,int key,BooleanSupplier nativeAction){
        if(ACTIVE.get()!=null||!(t instanceof Mob foe)||!aim(a,t,i))return false;
        var f=new Frame(this,a,foe,i,key);ACTIVE.set(f);
        try{return nativeAction.getAsBoolean()&&f.paid&&f.physical&&i.getCoolDown(mode)==cd;}
        finally{ACTIVE.remove();}
    }
    private static Frame frame(LivingEntity a){var f=ACTIVE.get();return f!=null&&f.a==a?f:null;}
    public static boolean enter(LivingEntity a,ManasSkillInstance i,int key,int mode){
        var f=frame(a);if(f==null)return true;
        return !f.entered&&i==f.i&&key==f.key&&mode==f.lane.mode&&f.safe()&&(f.entered=true);
    }
    public static boolean pay(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier nativeFee){
        var f=frame(a);if(f==null)return nativeFee.getAsBoolean();
        if(!f.entered||f.billing||f.attempted||i!=f.i||mode!=f.lane.mode||!f.safe()||!energy(f.lane,f.a,i)||!f.lane.geometry(f.a,f.t))return true;
        var ep=TensuraStorages.getExistenceFrom(a);double before=ep.getMagicule(),aura=ep.getAura();f.attempted=true;f.billing=true;
        try{
            if(nativeFee.getAsBoolean())return true;
            f.paid=TensuraStorages.getExistenceFrom(a)==ep&&Math.abs(before-ep.getMagicule()-f.lane.mp)<1e-5&&aura==ep.getAura();
            return !f.paid||!f.safe();
        } finally{f.billing=false;}
    }
    public static List<LivingEntity> targets(ScopedOrpheusStrikes lane,LivingEntity actor,Supplier<List<LivingEntity>> nativeQuery){
        var f=frame(actor);if(f==null)return nativeQuery.get();
        if(f.lane!=lane||!f.paid||f.picked||!f.safe()||!lane.geometry(f.a,f.t))return List.of();
        for(var e:nativeQuery.get())if(e==f.t&&f.safe()){f.picked=true;return List.of(e);}
        return List.of();
    }
    public static boolean scoped(LivingEntity a){return frame(a)!=null;}
    public static boolean authorize(LivingEntity a,LivingEntity t,ManasSkillInstance i,ResourceKey<DamageType> kind,float n,int mode,boolean spirit){
        var f=frame(a);if(f==null)return true;
        return f.paid&&f.picked&&f.safe()&&f.t==t&&f.i==i&&kind.equals(f.lane.type)&&mode==f.lane.mode
            &&(spirit?f.lane==REQUIEM&&f.physical&&!f.spiritFrames&&!f.spirit&&n==125F:!f.physicalFrames&&!f.physical&&n==f.lane.hit);
    }
    public static void frames(LivingEntity a,LivingEntity t,int n,boolean spirit,Runnable nativeWrite){
        var f=frame(a);if(f==null){nativeWrite.run();return;}
        if(n!=0||!f.picked||!f.paid||!f.safe()||f.t!=t)return;
        if(spirit){if(f.lane!=REQUIEM||!f.physical||f.spiritFrames)return;f.spiritFrames=true;}
        else{if(f.physicalFrames)return;f.physicalFrames=true;}
        nativeWrite.run();
    }
    public static boolean hit(LivingEntity a,LivingEntity t,DamageSource src,float n,boolean spirit,BooleanSupplier original){
        var f=frame(a);if(f==null)return original.getAsBoolean();
        if(f.t!=t||!f.paid||!f.picked||!f.safe()||src==null||src.getEntity()!=a||!src.is(f.lane.type)
            ||!(src instanceof TensuraDamageSource ts)||ts.tensura$getAbilityInstance()!=f.i||ts.tensura$getAbilityMode()!=f.lane.mode)return false;
        if(spirit){if(f.lane!=REQUIEM||!f.physical||!f.spiritFrames||f.spirit||n!=125F)return false;f.spirit=true;}
        else{if(!f.physicalFrames||f.physical||n!=f.lane.hit)return false;f.physical=true;}
        return original.getAsBoolean();
    }
    static void target(net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent e){
        var f=ACTIVE.get();var a=e.getEntity();var next=e.getNewAboutToBeSetTarget();
        if(f!=null&&!e.isCanceled()&&(a==f.a&&next!=f.t||a==f.t&&next!=f.a))f.revoked=true;
    }
    static void leave(net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent e){
        var f=ACTIVE.get();Entity a=e.getEntity();if(f!=null&&(a==f.a||a==f.t))f.revoked=true;
    }
}
