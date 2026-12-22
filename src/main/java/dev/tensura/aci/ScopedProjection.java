package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.ability.skill.Skill;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.EnergyHelper;
import io.github.manasmods.tensura.util.ObjectSelectionHelper;
import java.util.function.BooleanSupplier;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.phys.AABB;

/** The provider sends non-player Sorcery users through one synchronous mob hit.
 * Never enter an afterimage session, toggle Frames, or use Breaker's explosion. */
public enum ScopedProjection implements AciApi.Adapter {
    BARRAGE(0,75,10), BLITZ(1,125,15);
    private static final ResourceLocation ID=ResourceLocation.parse("trnightmare:projection_sorcery");
    public static final String PROVIDER="com.github.hvnbael.trnightmare.ability.skill.unique.ProjectionSorcerySkill";
    public interface Woven {}
    private final int m,mp,cd;
    ScopedProjection(int mode,int mp,int cd){this.m=mode;this.mp=mp;this.cd=cd;}
    public int mode(){return m;}
    public int castTicks(Mob a,ManasSkillInstance i){return 0;}
    public double priority(){return this==BARRAGE?76:75;}
    public boolean pressed(){return true;}
    public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    public double range(Mob a,ManasSkillInstance i){return 18;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    static boolean matches(ManasSkillInstance i){
        return Settings.enabled&&Settings.verifiedDefaults&&!Settings.legacyNativeAdapters&&Settings.scopedProjection
            &&Settings.nightmaresMagic&&Settings.nativeSpellcraftPriority&&i!=null&&ID.equals(i.getSkillId())
            &&i.getSkill() instanceof Woven&&PROVIDER.equals(i.getSkill().getClass().getName())&&i.getModes()==3
            &&VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()&&OfflinePackProjectileProfile.matches();
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        return BARRAGE.eligible(a,a.getTarget(),i)||BLITZ.eligible(a,a.getTarget(),i);
    }
    private static final class Native {
        static boolean pinned(){
            var c=com.github.hvnbael.trnightmare.ability.skill.unique.ProjectionSorcerySkill.projCfg();
            return c!=null&&c.combatModeTargetRange==24&&c.meleePocketRange==2.5D&&c.magiculeCostBarrage==75
                &&c.magiculeCostSpeedBlitz==125&&c.barrageCooldownSeconds==10&&c.speedBlitzCooldownSeconds==15
                &&c.barrageDamageMultNormal==2.5F&&c.barrageDamageMultMastered==5F
                &&c.speedBlitzDamageMultNormal==4F&&c.speedBlitzDamageMultMastered==8F;
        }
    }
    private boolean original(Mob a,LivingEntity foe,ManasSkillInstance i){
        if(!matches(i)||!(foe instanceof Mob t)||t.getClass()!=Zombie.class||!(a.level() instanceof ServerLevel w)
            ||!w.getServer().isSameThread()||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t
            ||(a.getClass()!=GoblinEntity.class&&!VerifiedLanes.fieldInput(a,t,i))||!ScopedNightmareSlotReactions.ordinary(a,t)
            ||!Combat.eligibleBaseDelayedAttack(a,t)||!VerifiedLanes.fieldOpponent(a,t)||StockCastOwnership.blocksAci(t)
            ||SpellcraftPriority.blocks(a)||a.getPersistentData().contains("trnightmare_taught_spells")
            ||Combat.operatorDisabled(a)||!Combat.ordinaryMovementMob(a)||a.isBaby()||t.isBaby()
            ||a.isShiftKeyDown()||a.isUsingItem()||a.isSleeping()||a.isPassenger()||a.isVehicle()||!a.onGround()
            ||a.hasCustomName()||t.hasCustomName()||!a.getMainHandItem().isEmpty()||!a.getOffhandItem().isEmpty()
            ||a.hasInfiniteMaterials()||a.isInvulnerable()||t.isInvulnerable()||!t.isPickable()||t.isBlocking()
            ||t.invulnerableTime>0||t.hurtTime>0||!(t.getHealth()>0)||a.distanceToSqr(t)<16||a.distanceToSqr(t)>324
            ||w.players().stream().anyMatch(p->p.distanceToSqr(a)<=4096||p.distanceToSqr(t)<=4096)
            ||i.isToggled()||i.isTemporarySkill()||i.isSubInstance()||i.getParentSkill()!=null||i.shouldRemove()
            ||!Double.isFinite(i.getMastery())||i.getMastery()<0||i.onCoolDown(m)||!i.canInteractSkill(a)
            ||!(i.getSkill() instanceof Skill s)||!s.canLearnSkill(i,a)||s.getMagiculeCost(a,i,m)!=mp
            ||s.getAuraCost(a,i,m)!=0||!Native.pinned())return false;
        var b=SkillAPI.getSkillsFrom(a);
        double damage=a.getAttributeValue(Attributes.ATTACK_DAMAGE);
        return b!=null&&b.getOwner()==a&&b==i.getOwningStorage()&&b.getSkill(ID).orElse(null)==i
            &&b.getHeldSkills().isEmpty()&&b.getLearnedSkills().stream().noneMatch(x->x.isToggled())
            &&Double.isFinite(damage)&&damage>0&&Double.isFinite((float)(damage*8))
            &&w.getEntitiesOfClass(LivingEntity.class,a.getBoundingBox().minmax(t.getBoundingBox()).inflate(3),
                e->e!=a&&e!=t&&e.isAlive()).isEmpty();
    }
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){
        if(!original(a,t,i)||!i.canActivateSkill(a,m))return false;
        var ep=TensuraStorages.getExistenceFrom(a);double max=EnergyHelper.getMaxMagicule(a);
        return ep!=null&&Double.isFinite(ep.getMagicule())&&Double.isFinite(ep.getAura())&&Double.isFinite(max)
            &&max>0&&ep.getMagicule()>=mp+Math.max(1D,max*.1);
    }
    private static boolean ray(Mob a,LivingEntity t){
        var from=a.getEyePosition();
        var box=new AABB(from,from.add(a.getLookAngle().scale(24))).inflate(2);
        return a.level() instanceof ServerLevel w&&w.getWorldBorder().isWithinBounds(box)
            &&w.hasChunksAt(BlockPos.containing(box.minX,box.minY,box.minZ),BlockPos.containing(box.maxX,box.maxY,box.maxZ))
            &&ObjectSelectionHelper.getTargetingEntity(a,24D,true)==t;
    }
    boolean aim(Mob a,LivingEntity t,ManasSkillInstance i){
        if(!eligible(a,t,i))return false;
        a.lookAt(Anchor.EYES,t.getBoundingBox().getCenter());a.setYHeadRot(a.getYRot());
        return ray(a,t);
    }
    private static final class Refuse extends RuntimeException {Refuse(){super(null,null,false,false);}}
    private static final ThreadLocal<Frame> ACTIVE=new ThreadLocal<>();
    private static final class Frame {
        final ScopedProjection move;final Mob a;final LivingEntity foe;final ManasSkillInstance i;
        final int key;final ServerLevel w;final long now;boolean selected,entered,picked;
        Frame(ScopedProjection move,Mob a,LivingEntity t,ManasSkillInstance i,int key){
            this.move=move;this.a=a;this.foe=t;this.i=i;this.key=key;this.w=(ServerLevel)a.level();this.now=w.getGameTime();
        }
        boolean present(){
            var b=TensuraStorages.getAbilityFrom(a);
            return a.level()==w&&w.getGameTime()==now&&b!=null&&b.isAbilityInActivePreset(key,i.getSkill(),move.m);
        }
    }
    boolean press(Mob a,LivingEntity t,ManasSkillInstance i,int key,BooleanSupplier input){
        if(ACTIVE.get()!=null||!aim(a,t,i))return false;
        var f=new Frame(this,a,t,i,key);ACTIVE.set(f);
        try{
            return f.present()&&input.getAsBoolean()&&f.picked&&i.getCoolDown(m)==cd
                &&SkillAPI.getSkillsFrom(a).getHeldSkills().isEmpty();
        }catch(Refuse stop){return false;}finally{ACTIVE.remove();}
    }
    public static boolean noHold(LivingEntity a,ManasSkill k,int mode){
        var f=ACTIVE.get();return f!=null&&a==f.a&&k==f.i.getSkill()&&mode==f.move.m;
    }
    public static Object selection(LivingEntity a,ManasSkillInstance i,Object result){
        var f=ACTIVE.get();if(f==null||f.a!=a)return result;
        if(f.selected||i!=f.i||result!=i||!f.present()||!f.move.eligible(f.a,f.foe,i))throw new Refuse();
        f.selected=true;return result;
    }
    public static void enter(Object skill,ManasSkillInstance i,LivingEntity a,int key,int mode){
        var f=ACTIVE.get();if(f==null||f.a!=a)return;
        if(!f.selected||f.entered||key!=f.key||mode!=f.move.m||i!=f.i||skill!=i.getSkill()
            ||!f.present()||!f.move.eligible(f.a,f.foe,i)||!ray(f.a,f.foe))throw new Refuse();
        f.entered=true;
    }
    public static LivingEntity pick(LivingEntity a,double reach,LivingEntity target){
        // The native debit has already happened. Never re-charge, re-pick, or redirect a miss.
        var f=ACTIVE.get();if(f==null||f.a!=a)return target;
        if(!f.entered||f.picked||target!=f.foe||reach!=24D||!f.present()
            ||!f.move.original(f.a,target,f.i)||!ray(f.a,target))throw new Refuse();
        f.picked=true;return target;
    }
}
