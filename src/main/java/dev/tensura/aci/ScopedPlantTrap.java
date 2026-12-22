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

import io.github.manasmods.tensura.storage.Alignment;
import io.github.manasmods.tensura.util.EnergyHelper;
import io.github.manasmods.tensura.util.ObjectSelectionHelper;
import net.minecraft.core.BlockPos;

/** Only the Plant mode zero press. Payment, status resolution, damage,
 * visuals, mastery and cooldown belong to the native provider. */
public enum ScopedPlantTrap implements AciApi.Adapter {
    INPUT;
    public static final String PROVIDER="com.github.hvnbael.trnightmare.ability.skill.unique.PlantSkill";
    public interface Woven {}
    private static final ResourceLocation PLANT=ResourceLocation.parse("trnightmare:plant");
    private static final ResourceLocation ASRIEL=ResourceLocation.parse("trnightmare:asriel_dreemurr");
    private static final int VINE=0;
    private static final double MP=5000,REACH=32;
    static boolean matches(ManasSkillInstance i){
        return Settings.enabled&&Settings.verifiedDefaults&&!Settings.legacyNativeAdapters&&Settings.nightmaresMagic&&
            Settings.scopedVineTrap&&i!=null&&PLANT.equals(i.getSkillId())&&i.getSkill() instanceof Woven&&
            PROVIDER.equals(i.getSkill().getClass().getName())&&i.getModes()==2&&VerifiedLanes.pinnedCore()&&
            StockCastOwnership.pinnedPair()&&OfflinePackProjectileProfile.matches();
    }
    private static final class Native {
        static boolean clear(ServerLevel w,Mob t){
            var c=com.github.hvnbael.trnightmare.ability.skill.unique.PlantSkill.cfg();
            return c!=null&&c.vineTrapMagiculeCost==MP&&c.vineTrapCooldown==40&&c.vineTrapRange==REACH&&
                c.vineTrapSearchRadius==5&&c.vineTrapSearchDepth==10&&c.vineTrapMaxVines==5&&
                c.vineTrapRootSeconds==30&&c.vineTrapDamage==50F&&c.vineTrapPoisonSeconds==30&&
                c.lethalPoisonAmplifier==4&&w.getEntitiesOfClass(com.github.hvnbael.trnightmare.entity.plant.VineTrapEntity.class,
                    t.getBoundingBox().inflate(3)).isEmpty();
        }
    }
    static boolean candidate(Mob a,ManasSkillInstance i){return INPUT.eligible(a,a.getTarget(),i);}
    public int mode(){return VINE;}
    public boolean pressed(){return true;}
    public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    public double priority(){return 77;}
    public double range(Mob a,ManasSkillInstance i){return 16;}
    public int castTicks(Mob a,ManasSkillInstance i){return 0;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public boolean eligible(Mob a,LivingEntity enemy,ManasSkillInstance i){
        if(!matches(i)||!(enemy instanceof Mob t)||t.getClass()!=Zombie.class||!(a.level() instanceof ServerLevel w)||
            !w.getServer().isSameThread()||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t||
            !ScopedNightmareSlotReactions.ordinary(a,t)||(a.getClass()!=GoblinEntity.class&&!VerifiedLanes.fieldInput(a,t,i))||
            Combat.operatorDisabled(a)||!Combat.ordinaryMovementMob(a)||!Combat.eligibleBaseDelayedAttack(a,t)||
            StockCastOwnership.blocksAci(t)||SpellcraftPriority.blocks(a)||a.isBaby()||t.isBaby()||
            a.isShiftKeyDown()||a.isSleeping()||a.isUsingItem()||a.isPassenger()||a.isVehicle()||t.isPassenger()||t.isVehicle()||
            a.hasInfiniteMaterials()||!a.onGround()||!t.onGround()||a.isInLiquid()||t.isInLiquid()||
            a.isInvulnerable()||t.isInvulnerable()||!t.isPickable()||t.isBlocking()||t.hasCustomName()||
            !t.getActiveEffects().isEmpty()||a.distanceToSqr(t)<16||a.distanceToSqr(t)>256||!a.hasLineOfSight(t)||
            w.players().stream().anyMatch(p->p.distanceToSqr(a)<=4096||p.distanceToSqr(t)<=4096)||
            i.isTemporarySkill()||i.isSubInstance()||i.getParentSkill()!=null||i.isToggled()||i.shouldRemove()||
            !Double.isFinite(i.getMastery())||i.getMastery()<0||i.onCoolDown(VINE)||!i.canInteractSkill(a)||
            !(i.getSkill() instanceof Skill s)||!"plant.vine_trap".equals(s.getModeId(i,VINE))||
            !s.canLearnSkill(i,a)||!i.canActivateSkill(a,VINE)||s.getMagiculeCost(a,i,VINE)!=MP||
            s.getAuraCost(a,i,VINE)!=0)return false;
        var book=SkillAPI.getSkillsFrom(a);
        var tag=i.getTag();
        if(book==null||book!=i.getOwningStorage()||book.getOwner()!=a||book.getSkill(PLANT).orElse(null)!=i||
            !book.getHeldSkills().isEmpty()||book.getSkill(ASRIEL).isPresent()||tag!=null&&tag.contains("PlantSouls")||
            book.getLearnedSkills().stream().anyMatch(x->x!=i&&(x.isToggled()||x.getSkill().getClass().getName()
                .startsWith("com.github.hvnbael.trnightmare.ability.skill.intrinsic.humansoul."))))return false;
        var victim=TensuraStorages.getExistenceFrom(t);
        var ep=TensuraStorages.getExistenceFrom(a);
        double max=EnergyHelper.getMaxMagicule(a);
        if(victim==null||victim.getAlignment()!=Alignment.DEFAULT||ep==null||!Double.isFinite(max)||max<=0||
            !Double.isFinite(ep.getMagicule())||!Double.isFinite(ep.getAura())||ep.getMagicule()<MP+Math.max(1D,max*.1D))return false;
        var area=a.getBoundingBox().minmax(t.getBoundingBox()).inflate(6,11,6);
        return w.getWorldBorder().isWithinBounds(area)&&w.hasChunksAt(BlockPos.containing(area.minX,area.minY,area.minZ),
            BlockPos.containing(area.maxX,area.maxY,area.maxZ))&&
            w.getEntitiesOfClass(LivingEntity.class,area,e->e!=a&&e!=t&&e.isAlive()).isEmpty()&&Native.clear(w,t);
    }
    private static LivingEntity ray(Mob a){return ObjectSelectionHelper.getTargetingEntity(a,REACH,true,true);}
    boolean aim(Mob a,LivingEntity t,ManasSkillInstance i){
        var scope=ACTIVE.get();
        if(scope!=null)return scope.a==a&&scope.t==t&&scope.i==i&&scope.valid()&&ray(a)==t;
        if(!eligible(a,t,i))return false;
        a.lookAt(Anchor.EYES,t.getBoundingBox().getCenter());a.setYHeadRot(a.getYRot());
        return ray(a)==t;
    }
    private static final class Decline extends RuntimeException {Decline(){super(null,null,false,false);}}
    private static final class Frame {
        final Mob a;final LivingEntity t;final ManasSkillInstance i;final int slot;final long tick;final ServerLevel world;
        boolean selected,entered,picked,attempted,paid;
        Frame(Mob a,LivingEntity t,ManasSkillInstance i,int slot){
            this.a=a;this.t=t;this.i=i;this.slot=slot;world=(ServerLevel)a.level();tick=world.getGameTime();
        }
        boolean valid(){
            var bar=TensuraStorages.getAbilityFrom(a);
            return a.level()==world&&world.getGameTime()==tick&&bar!=null&&
                bar.isAbilityInActivePreset(slot,i.getSkill(),VINE)&&INPUT.eligible(a,t,i);
        }
    }
    private static final ThreadLocal<Frame> ACTIVE=new ThreadLocal<>();
    boolean press(Mob a,LivingEntity t,ManasSkillInstance i,int slot,BooleanSupplier input){
        if(ACTIVE.get()!=null||!aim(a,t,i))return false;
        var f=new Frame(a,t,i,slot);ACTIVE.set(f);
        try{
            return input.getAsBoolean()&&f.paid&&i.getCoolDown(VINE)==40&&SkillAPI.getSkillsFrom(a).getHeldSkills().isEmpty();
        }catch(Decline refused){return false;}
        finally{ACTIVE.remove();}
    }
    public static boolean noHold(LivingEntity a,ManasSkill k,int mode){
        var f=ACTIVE.get();return f!=null&&f.a==a&&f.i.getSkill()==k&&mode==VINE;
    }
    public static Object selection(LivingEntity a,ManasSkillInstance i,Object result){
        var f=ACTIVE.get();if(f==null||f.a!=a)return result;
        if(f.selected||f.i!=i||result!=i||!f.valid())throw new Decline();
        f.selected=true;return result;
    }
    public static void enter(Object provider,ManasSkillInstance i,LivingEntity a,int key,int mode){
        var f=ACTIVE.get();if(f==null||f.a!=a)return;
        if(f.entered||!f.selected||f.i!=i||provider!=i.getSkill()||mode!=VINE||key!=f.slot||!f.valid())throw new Decline();
        f.entered=true;
    }
    public static LivingEntity pick(LivingEntity a,double reach,boolean first,boolean second,LivingEntity selected){
        var f=ACTIVE.get();if(f==null||f.a!=a)return selected;
        if(!f.entered||f.picked||reach!=REACH||!first||!second||selected!=f.t||!f.valid())throw new Decline();
        f.picked=true;return selected;
    }
    public static boolean exhausted(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier original){
        var f=ACTIVE.get();if(f==null||f.a!=a)return original.getAsBoolean();
        if(!f.picked||f.attempted||f.i!=i||mode!=VINE||!f.valid()||ray(f.a)!=f.t)throw new Decline();
        f.attempted=true;
        boolean denied=original.getAsBoolean();f.paid=!denied;
        return denied;
    }
}
