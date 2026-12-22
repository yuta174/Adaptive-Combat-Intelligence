package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.ability.skill.Skill;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.storage.TensuraStorages;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Zombie;
import java.util.function.BooleanSupplier;

import java.util.List;
import net.minecraft.world.phys.Vec3;
import java.util.concurrent.ConcurrentMap;
import com.google.common.collect.MapMaker;

/** One unshifted press on the learned attack mode. Every provider-created origin belongs to one delayed
 * beam and retains native timing, block clipping, damage and mastery. */
public enum ScopedBlasterPress implements AciApi.Adapter {
    KARMA("karma","unique.KarmaSkill",4,1,4,"karma.blaster"),
    MAAT("maat","ultimate.MaatSkill",5,1,4,"maat.blaster_storm"),
    CHROMAS("chromas","unique.ChromasSkill",5,1,4,"chromas.gaster_blaster"),
    PELIOS("pelios","ultimate.PeliosSkill",7,3,6,"pelios.void_blaster");
    public static final String PKG="com.github.hvnbael.trnightmare.ability.skill.";
    public interface Woven {}
    public interface QueueHook {}
    final ResourceLocation id;
    final String type,label;
    final int modes,beams,seconds;
    ScopedBlasterPress(String key,String provider,int n,int count,int cooldown,String name){
        id=ResourceLocation.parse("trnightmare:"+key);
        type=PKG+provider;modes=n;beams=count;seconds=cooldown;label=name;
    }
    static ScopedBlasterPress adapter(ManasSkillInstance i){
        if(!Settings.enabled||!Settings.verifiedDefaults||Settings.legacyNativeAdapters||!Settings.nightmaresMagic||
            !Settings.nativeSpellcraftPriority||!Settings.scopedBlasterPress||i==null||!(i.getSkill() instanceof Woven))return null;
        var r=CHROMAS.id.equals(i.getSkillId())?CHROMAS:PELIOS.id.equals(i.getSkillId())?PELIOS:
            KARMA.id.equals(i.getSkillId())?KARMA:MAAT.id.equals(i.getSkillId())?MAAT:null;
        return r!=null&&i.getModes()==r.modes&&r.type.equals(i.getSkill().getClass().getName())&&
            VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()&&OfflinePackProjectileProfile.matches()?r:null;
    }
    private static final class Native {
        static boolean exact(ScopedBlasterPress r,Mob a,ManasSkillInstance i){
            if(!QueueHook.class.isAssignableFrom(com.github.hvnbael.trnightmare.ability.skill.unique.karma.GasterBlasters.class)||
                com.github.hvnbael.trnightmare.ability.skill.ultimate.pelios.PeliosCombat.inDomain(a))return false;
            var n=i.getTag();
            if(n!=null&&(n.getLong("ChromasDualityUntil")>0||n.getLong("ChromasPolyUntil")>0||
                n.getLong("PeliosFollowersUntil")>0||n.getBoolean("ChromasMonotone")))return false;
            if(r==KARMA||r==MAAT){
                if(n!=null&&n.getBoolean("KarmaBadTime"))return false;
                var k=com.github.hvnbael.trnightmare.config.ability.skill.KarmaConfig.get();
                if(k==null||k.blasterDamage!=25||k.blasterScale!=1||k.blasterRange!=40||
                    k.blasterBeamRadius!=.9D||k.blasterChargeTicks!=16||k.blasterBeamTicks!=14||
                    k.blasterCooldownSeconds!=4)return false;
                if(com.github.hvnbael.trnightmare.ability.skill.unique.KarmaSkill.has(a,i,
                    com.github.hvnbael.trnightmare.ability.skill.unique.KarmaSkill.Upgrade.BIG_BLASTER)||
                    com.github.hvnbael.trnightmare.ability.skill.unique.KarmaSkill.has(a,i,
                    com.github.hvnbael.trnightmare.ability.skill.unique.KarmaSkill.Upgrade.KARMIC_RETRIBUTION))return false;
                return r==KARMA||!com.github.hvnbael.trnightmare.ability.skill.ultimate.maat.MaatCore.drowsy(i)&&
                    com.github.hvnbael.trnightmare.ability.skill.ultimate.maat.MaatCore.chargeMultiplier(i,a)==1D;
            }
            if(r==CHROMAS){
                var c=com.github.hvnbael.trnightmare.config.ability.skill.ChromasConfig.get();
                return c!=null&&c.blasterDamage==30&&c.blasterCooldownSeconds==4&&c.blasterRange==40&&
                    c.blasterScale==1&&c.blasterChargeTicks==16&&c.blasterBeamTicks==14&&
                    com.github.hvnbael.trnightmare.ability.skill.unique.ChromasSkill.available(a,i,0);
            }
            var c=com.github.hvnbael.trnightmare.config.ability.skill.PeliosConfig.get();
            return c!=null&&c.voidBlasterRange==40&&c.voidBlasterCount==3&&c.voidBlasterDamage==60&&
                c.voidBlasterScale==1.2&&c.voidBlasterRadius==6&&c.voidBlasterHeight==3&&
                c.voidBlasterChargeTicks==16&&c.voidBlasterBeamTicks==14&&c.voidBlasterStagger==2&&
                c.voidBlasterCooldownSeconds==6&&
                com.github.hvnbael.trnightmare.ability.skill.ultimate.PeliosSkill.available(a,i,0)&&
                !com.github.hvnbael.trnightmare.ability.skill.ultimate.PeliosSkill.has(a,i,
                    com.github.hvnbael.trnightmare.ability.skill.ultimate.PeliosSkill.Upgrade.VOID_RING);
        }
    }
    private boolean permitted(Mob a,ManasSkillInstance i){
        if(adapter(i)!=this||i.isTemporarySkill()||i.isSubInstance()||i.shouldRemove()||
            !Double.isFinite(i.getMastery())||i.getMastery()<0||!(i.getSkill() instanceof Skill s)||
            !s.canLearnSkill(i,a)||!label.equals(s.getModeId(i,mode()))||s.getMagiculeCost(a,i,mode())!=0||s.getAuraCost(a,i,mode())!=0)return false;
        var b=SkillAPI.getSkillsFrom(a);
        if(b==null||b.getSkill(id).orElse(null)!=i||!b.getHeldSkills().isEmpty())return false;
        // Both Ultimate providers require the learned precursor via canLearnSkill.
        // Dispatch the higher tier only. Never fall back to its base during cooldown.
        if(this==KARMA||this==CHROMAS)return b.getSkill(this==KARMA?MAAT.id:PELIOS.id).isEmpty();
        var earlier=b.getSkill(this==MAAT?KARMA.id:CHROMAS.id).orElse(null);
        return earlier!=null&&earlier.getOwningStorage()==b&&!earlier.shouldRemove()&&!earlier.isTemporarySkill()&&
            !earlier.isSubInstance()&&earlier.getParentSkill()==null&&!earlier.isToggled()&&
            Double.isFinite(earlier.getMastery())&&earlier.getMastery()>=0&&
            (this==MAAT?KARMA.type:CHROMAS.type).equals(earlier.getSkill().getClass().getName())&&
            !earlier.onCoolDown(this==MAAT?1:0)&&earlier.canInteractSkill(a);

    }
    private boolean live(Mob a,Mob t,ManasSkillInstance i){
        if(t==null||t.getClass()!=Zombie.class||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()||
            !w.players().isEmpty()||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t||
            !permitted(a,i)||!ScopedNightmareSlotReactions.ordinary(a,t)||StockCastOwnership.blocksAci(t)||
            !Combat.ordinaryMovementMob(a)||Combat.operatorDisabled(a)||!Combat.eligibleBaseDelayedAttack(a,t)||
            (a.getClass()!=GoblinEntity.class&&!VerifiedLanes.fieldInput(a,t,i))||SpellcraftPriority.blocks(a)||
            a.getPersistentData().contains("trnightmare_taught_spells")||a.isBaby()||t.isBaby()||t.hasCustomName()||
            a.isSleeping()||a.isUsingItem()||a.isShiftKeyDown()||a.isPassenger()||a.isVehicle()||t.isVehicle()||
            t.isPassenger()||a.isInvulnerable()||a.hasInfiniteMaterials()||t.isInvulnerable()||!t.isPickable()||
            !a.hasLineOfSight(t)||a.distanceToSqr(t)>400||i.isToggled()||i.getParentSkill()!=null||
            !a.getMainHandItem().isEmpty()||!a.getOffhandItem().isEmpty()||!Native.exact(this,a,i))return false;
        var b=SkillAPI.getSkillsFrom(a);
        return b!=null&&b.getOwner()==a&&b==i.getOwningStorage()&&i.canInteractSkill(a)&&
            b.getLearnedSkills().stream().noneMatch(x->x!=i&&x.isToggled());
    }
    private boolean ready(Mob a,Mob t,ManasSkillInstance i){
        return live(a,t,i)&&a.onGround()&&a.distanceToSqr(t)>=16&&a.distanceToSqr(t)<=196&&
            !i.onCoolDown(mode())&&i.canActivateSkill(a,mode())&&
            a.level().getEntitiesOfClass(LivingEntity.class,a.getBoundingBox().minmax(t.getBoundingBox()).inflate(3),
                e->e!=a&&e!=t&&e.isAlive()).isEmpty();
    }
    private boolean ray(Mob a,Mob t){
        var eye=a.getEyePosition();
        var path=new net.minecraft.world.phys.AABB(eye,eye.add(a.getLookAngle().scale(40))).inflate(2);
        if(!(a.level() instanceof ServerLevel w)||!w.getWorldBorder().isWithinBounds(path)||
            !w.hasChunksAt(net.minecraft.core.BlockPos.containing(path.minX,path.minY,path.minZ),
                net.minecraft.core.BlockPos.containing(path.maxX,path.maxY,path.maxZ)))return false;
        if(this==KARMA||this==MAAT)
            return com.github.hvnbael.trnightmare.ability.skill.unique.karma.KarmaCombat.pick(a,40D)==t;
        return com.github.hvnbael.trnightmare.ability.skill.unique.chromas.ChromasCombat.pick(a,40D)==t;
    }
    public int mode(){return this==KARMA?1:0;}
    public boolean pressed(){return true;}
    public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    public double priority(){return 76D;}
    public double range(Mob a,ManasSkillInstance i){return 14;}
    public int castTicks(Mob a,ManasSkillInstance i){return 0;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return t instanceof Mob m&&m==a.getTarget()&&ready(a,m,i);}
    static boolean candidate(Mob a,ManasSkillInstance i){
        var r=adapter(i);return r!=null&&r.eligible(a,a.getTarget(),i);
    }
    boolean aim(Mob a,LivingEntity t,ManasSkillInstance i){
        if(!(t instanceof Mob m)||!ready(a,m,i))return false;
        if(ACTIVE.get()==null){
            a.lookAt(Anchor.EYES,t.getBoundingBox().getCenter());a.setYHeadRot(a.getYRot());
        }
        return ray(a,m);
    }
    private static final class Claim {
        final ScopedBlasterPress r;final Mob a,t;final ManasSkillInstance i;final int key;
        final ServerLevel w;final long now;
        int queued;boolean selected,entered,revoked,complete;
        Claim(ScopedBlasterPress r,Mob a,Mob t,ManasSkillInstance i,int key){
            this.r=r;this.a=a;this.t=t;this.i=i;this.key=key;w=(ServerLevel)a.level();now=w.getGameTime();
        }
        boolean same(){
            var bar=TensuraStorages.getAbilityFrom(a);
            return !revoked&&a.level()==w&&w.getGameTime()==now&&bar!=null&&bar.isAbilityInActivePreset(key,i.getSkill(),r.mode())&&
                r.ready(a,t,i)&&r.ray(a,t);
        }
    }
    private static final ThreadLocal<Claim> ACTIVE=new ThreadLocal<>();
    private static final class Decline extends RuntimeException {Decline(){super(null,null,false,false);}}
    boolean press(Mob a,LivingEntity t,ManasSkillInstance i,int key,BooleanSupplier input){
        // Distinct registered attack families still share one actor and one pending volley.
        for(var p:PENDING.values())if(p.c.a==a&&!p.resolved&&p.at>=a.level().getGameTime())return false;
        if(ACTIVE.get()!=null||!(t instanceof Mob foe)||!aim(a,t,i))return false;
        var c=new Claim(this,a,foe,i,key);ACTIVE.set(c);
        try{
            c.complete=input.getAsBoolean()&&c.entered&&!c.revoked&&c.queued==beams&&
                i.getCoolDown(mode())==seconds&&live(a,foe,i);
            return c.complete;
        }catch(Decline denied){return false;}
        finally{ACTIVE.remove();}
    }
    public static boolean noHold(LivingEntity a,ManasSkill k,int mode){
        var c=ACTIVE.get();return c!=null&&c.a==a&&c.i.getSkill()==k&&mode==c.r.mode();
    }
    public static Object selection(LivingEntity a,ManasSkillInstance i,Object result){
        var c=ACTIVE.get();if(c==null||c.a!=a)return result;
        if(c.i!=i||i!=result||c.selected||!c.same())throw new Decline();
        c.selected=true;return result;
    }
    public static void enter(Object provider,ManasSkillInstance i,LivingEntity a,int key,int mode){
        var c=ACTIVE.get();if(c==null||c.a!=a)return;
        if(!c.selected||c.entered||c.i!=i||mode!=c.r.mode()||key!=c.key||i.getSkill()!=provider||!c.same())throw new Decline();
        c.entered=true;
    }
    // The native Pending record holds the exact origin through fire(). Weak
    // identity keys cannot conflate equal coordinates or keep cancelled beams.
    private static final ConcurrentMap<Vec3,Beam> PENDING=new MapMaker().weakKeys().makeMap();
    private static final class Beam {
        final Claim c;final long at;
        boolean resolved;
        Beam(Claim c,int delay){this.c=c;this.at=c.now+delay;}
    }
    public static void queued(LivingEntity a,Object skill,ManasSkillInstance i,int mode,Vec3 origin,LivingEntity t,int delay){
        var c=ACTIVE.get();if(c==null||c.a!=a)return;
        if(!c.entered||c.i!=i||skill!=i.getSkill()||mode!=c.r.mode()||c.t!=t||origin==null||!c.same()||
            c.queued>=c.r.beams||delay!=16+2*c.queued||PENDING.putIfAbsent(origin,new Beam(c,delay))!=null)throw new Decline();
        ++c.queued;
    }
    public static <T extends Entity> List<T> roster(ServerLevel w,LivingEntity a,Object skill,ManasSkillInstance i,
                                                    int mode,Vec3 origin,LivingEntity t,List<T> hits){
        var b=PENDING.get(origin);if(b==null)return hits;
        var c=b.c;
        if(b.resolved)return List.of();
        b.resolved=true;
        return c.complete&&!c.revoked&&w==c.w&&a==c.a&&skill==c.i.getSkill()&&i==c.i&&mode==c.r.mode()&&t==c.t&&
            w.getGameTime()==b.at&&c.r.live(c.a,c.t,c.i)&&hits.size()==1&&hits.getFirst()==t?hits:List.of();
    }
    static void retarget(net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent event){
        if(event.isCanceled()||!(event.getEntity().level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        var who=event.getEntity();var next=event.getNewAboutToBeSetTarget();var c=ACTIVE.get();
        if(c!=null&&(who==c.a&&next!=c.t||who==c.t&&next!=c.a))c.revoked=true;
        for(var beam:PENDING.values()){
            var k=beam.c;
            if(who==k.a&&next!=k.t||who==k.t&&next!=k.a)k.revoked=true;
        }
    }
}
