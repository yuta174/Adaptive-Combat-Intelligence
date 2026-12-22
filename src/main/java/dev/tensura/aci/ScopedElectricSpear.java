package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.ManasSkill;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.skill.Skill;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.EnergyHelper;
import java.util.function.BooleanSupplier;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.phys.AABB;

/** Shared single-recipient mode 2. The installed combat helper owns energy, aim, damage and cooldown. */
public enum ScopedElectricSpear implements AciApi.Adapter {
    UNIQUE("electromaster","unique.ElectromasterSkill",4),
    ULTIMATE("railgun_level_5","ultimate.RailgunLevel5Skill",5);
    public interface Woven {}
    private static final int MODE=2;
    private static final double MP=1500;
    private final ResourceLocation id;
    private final String type;
    private final int modes;
    ScopedElectricSpear(String path,String impl,int modes){
        id=ResourceLocation.fromNamespaceAndPath("trnightmare",path);
        type="com.github.hvnbael.trnightmare.ability.skill."+impl;
        this.modes=modes;
    }
    private static final class Native {
        static boolean allowed(Mob a,ManasSkillInstance i){
            var c=com.github.hvnbael.trnightmare.config.ability.skill.ElectromasterConfig.get();
            return c!=null&&c.spearRange==32&&c.spearArcRadius==6&&c.spearArcs==2&&c.spearMagiculeCost==MP
                &&c.spearDamage==75&&c.spearArcDamage==40&&c.spearCooldownSeconds==6
                &&com.github.hvnbael.trnightmare.ability.skill.ultimate.railgun.RailgunUlt.power(i,a)==1f;
        }
        static boolean ray(Mob a,LivingEntity t){
            return com.github.hvnbael.trnightmare.feature.golemancy.GolemCommands.lookedAt(a,32,
                e->com.github.hvnbael.trnightmare.ability.skill.unique.electromaster.ElectromasterWorld.valid(a,e))==t;
        }
    }
    static ScopedElectricSpear adapter(ManasSkillInstance i){
        if(!Settings.scopedElectricSpear||!Settings.enabled||!Settings.verifiedDefaults||!Settings.nightmaresMagic||
            Settings.legacyNativeAdapters||i==null||!(i.getSkill() instanceof Woven))return null;
        for(var r:values())if(r.id.equals(i.getSkillId())&&i.getModes()==r.modes&&r.type.equals(i.getSkill().getClass().getName())
            &&VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()&&OfflinePackProjectileProfile.matches())return r;
        return null;
    }
    private static boolean clear(ServerLevel w,Mob a,LivingEntity t){
        // Include everyone in the first arc volume, even entities the provider treats as allies.
        AABB box=t.getBoundingBox().inflate(6.5).minmax(a.getBoundingBox().inflate(1));
        return box.minY>=w.getMinBuildHeight()&&box.maxY<w.getMaxBuildHeight()&&w.getWorldBorder().isWithinBounds(box)
            &&w.hasChunksAt(BlockPos.containing(box.minX,box.minY,box.minZ),BlockPos.containing(box.maxX,box.maxY,box.maxZ))
            &&w.getEntitiesOfClass(LivingEntity.class,box,e->e!=a&&e!=t).isEmpty();
    }
    private boolean legal(Mob a,LivingEntity enemy,ManasSkillInstance i,boolean beforeFee){
        if((a.getClass()!=GoblinEntity.class&&!VerifiedLanes.fieldInput(a,enemy,i))||!(enemy instanceof Zombie t)||t.getClass()!=Zombie.class||adapter(i)!=this||
            !(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t||
            !ScopedNightmareSlotReactions.ordinary(a,t)||!Combat.eligibleBaseDelayedAttack(a,t)||SpellcraftPriority.blocks(a)||
            !Combat.ordinaryMovementMob(a)||a.isBaby()||t.isBaby()||a.isShiftKeyDown()||a.isSleeping()||a.isUsingItem()||
            a.isPassenger()||t.isPassenger()||a.isVehicle()||t.isVehicle()||a.isInLiquid()||t.isInLiquid()||
            !a.onGround()||!t.onGround()||a.isInvulnerable()||t.isInvulnerable()||a.hasInfiniteMaterials()||
            t.invulnerableTime>0||a.distanceToSqr(t)<49||a.distanceToSqr(t)>196||!a.hasLineOfSight(t)||
            w.players().stream().anyMatch(p->p.distanceToSqr(a)<4096||p.distanceToSqr(t)<4096)||
            i.isToggled()||i.isTemporarySkill()||i.isSubInstance()||i.getParentSkill()!=null||i.shouldRemove()||
            !Double.isFinite(i.getMastery())||i.getMastery()<0||!i.canInteractSkill(a)||i.onCoolDown(MODE)||
            i.getTag()!=null&&i.getTag().getInt("ElectromasterVolley")!=0||
            !(i.getSkill() instanceof Skill skill)||skill.getMagiculeCost(a,i,MODE)!=0||skill.getAuraCost(a,i,MODE)!=0||
            !Native.allowed(a,i))return false;
        var bag=SkillAPI.getSkillsFrom(a);var bar=TensuraStorages.getAbilityFrom(a);
        if(bag==null||bag.getOwner()!=a||bag.getSkill(id).orElse(null)!=i||
            bag.getSkill(this==UNIQUE?ULTIMATE.id:UNIQUE.id).isPresent()||!bag.getHeldSkills().isEmpty()||
            bar==null||bag.getLearnedSkills().size()>128||
            bag.getLearnedSkills().stream().anyMatch(s->s.isToggled()))return false;
        int present=0;
        for(var s:bar.getAbilitySlots(bar.getActivePreset())){
            if(s.getSkill()==skill&&(s.getMode()!=MODE||++present>1))return false;
        }
        for(int m=0;m<modes;m++)if(i.onCoolDown(m))return false;
        if(beforeFee){
            var ep=TensuraStorages.getExistenceFrom(a);double max=EnergyHelper.getMaxMagicule(a);
            if(ep==null||!Double.isFinite(max)||max<=0||!Double.isFinite(ep.getMagicule())||!Double.isFinite(ep.getAura())
                ||ep.getMagicule()<MP+Math.max(1,max*.1)||!i.canActivateSkill(a,MODE))return false;
        }
        return clear(w,a,t);
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        var r=adapter(i);return r!=null&&r.legal(a,a.getTarget(),i,true);
    }
    boolean aim(Mob a,LivingEntity t,ManasSkillInstance i){
        if(!legal(a,t,i,true))return false;
        a.lookAt(Anchor.EYES,t.getBoundingBox().getCenter());a.setYHeadRot(a.getYRot());
        return Native.ray(a,t);
    }
    public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    public int mode(){return MODE;}
    public int castTicks(Mob a,ManasSkillInstance i){return 0;}
    public double range(Mob a,ManasSkillInstance i){return 14;}
    public double priority(){return 79;}
    public boolean pressed(){return true;}
    public double estimatedMagiculeCost(Mob a,LivingEntity t,ManasSkillInstance i,double ignored){return MP;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return t==a.getTarget()&&legal(a,t,i,true);}

    private static final class Frame {
        final ScopedElectricSpear route;final Mob a;final LivingEntity t;final ManasSkillInstance i;
        final int key;final long tick;
        boolean entered,attempted,paid,dispatched;
        Frame(ScopedElectricSpear r,Mob a,LivingEntity t,ManasSkillInstance i,int key){
            route=r;this.a=a;this.t=t;this.i=i;this.key=key;tick=a.level().getGameTime();
        }
        boolean current(){
            var bar=TensuraStorages.getAbilityFrom(a);
            return a.level().getGameTime()==tick&&bar!=null&&bar.isAbilityInActivePreset(key,i.getSkill(),MODE)
                &&route.legal(a,t,i,!paid)&&Native.ray(a,t);
        }
    }
    private static final ThreadLocal<Frame> RUN=new ThreadLocal<>();
    private static final class Declined extends RuntimeException {Declined(){super(null,null,false,false);}}
    boolean press(Mob a,LivingEntity t,ManasSkillInstance i,int key,BooleanSupplier stock){
        if(RUN.get()!=null||!aim(a,t,i))return false;
        var f=new Frame(this,a,t,i,key);RUN.set(f);
        try{return stock.getAsBoolean()&&f.paid&&f.dispatched&&i.onCoolDown(MODE);}
        catch(Declined ignored){return false;}
        finally{RUN.remove();}
    }
    public static boolean noHold(LivingEntity a,ManasSkill skill,int mode){
        var f=RUN.get();return f!=null&&a==f.a&&skill==f.i.getSkill()&&mode==MODE;
    }
    public static void enter(Skill skill,ManasSkillInstance i,LivingEntity a,int key,int mode,ManasSkillInstance actual,LivingEntity caster){
        var f=RUN.get();if(f==null||a!=f.a)return;
        if(f.entered||actual!=i||caster!=a||f.i!=i||i.getSkill()!=skill||f.key!=key||mode!=MODE||!f.current())throw new Declined();
        f.entered=true;
    }
    public static boolean fee(LivingEntity a,double aura,double mp,BooleanSupplier stock){
        var f=RUN.get();if(f==null||a!=f.a)return stock.getAsBoolean();
        if(f.attempted||!f.entered||aura!=0||mp!=MP||!f.current())throw new Declined();
        f.attempted=true;
        boolean refused=stock.getAsBoolean();
        f.paid=!refused;
        return refused;
    }
    public static void zap(Skill skill,ManasSkillInstance i,LivingEntity a,LivingEntity victim,float amount,int mode,Runnable stock){
        var f=RUN.get();if(f==null||a!=f.a){stock.run();return;}
        // Revalidate after native payment. Never admit a later arc, even on reentrant entity creation.
        // Let the original method finish its cooldown rather than retrying a paid miss.
        if(!f.paid||f.dispatched||f.i!=i||i.getSkill()!=skill||victim!=f.t||mode!=MODE||amount!=75f||!f.current())return;
        f.dispatched=true;stock.run();
    }
}
