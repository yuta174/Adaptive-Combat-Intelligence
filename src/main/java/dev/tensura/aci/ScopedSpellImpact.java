package dev.tensura.aci;

import com.github.hvnbael.trnightmare.config.ability.skill.NightmareUniqueSkillConfig;
import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.manascore.skill.impl.SkillStorage;
import io.github.manasmods.tensura.ability.magic.Magic;
import io.github.manasmods.tensura.damage.TensuraDamageHelper;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import java.util.function.BooleanSupplier;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.*;
import net.minecraft.world.entity.projectile.Projectile;
import static dev.tensura.aci.ScopedFortunePurge.RUN;

/** Scope the provider's original outgoing modifier to a single real attributed spell contact. */
public final class ScopedSpellImpact {
    private ScopedSpellImpact(){}
    private static final ResourceLocation WATER=ResourceLocation.parse("trnightmare:livyatan"),
        MAGIC=ResourceLocation.parse("trnightmare:infinity");
    private static final String AUTH="trnightmare_livyatan_water_authority";
    private static boolean pinnedInfinity(){
        var cfg=(NightmareUniqueSkillConfig)ConfigRegistry.getConfig(NightmareUniqueSkillConfig.class);
        return cfg!=null&&cfg.infinitySettings!=null&&cfg.infinitySettings.tensuraMagicFlatBonus==20;
    }
    private static final class Impact extends ScopedFortunePurge.Lease {
        final DamageSource damage;
        final Changeable<Float> amount;
        final ManasSkillInstance spell;
        final int mode;
        final Projectile projectile;
        final boolean water;
        Impact(ManasSkillInstance i,GoblinEntity a,Mob t,ServerLevel w,SkillStorage book,DamageSource d,
               Changeable<Float> amount,TensuraDamageSource trace,Projectile p){
            super(i,a,t,w,book);
            damage=d;this.amount=amount;spell=trace.tensura$getAbilityInstance();
            mode=trace.tensura$getAbilityMode();projectile=p;water=WATER.equals(id);
        }
        boolean valid(){
            if(foreign||!Settings.scopedSpellImpact||!Settings.enabled||!Settings.verifiedDefaults
                ||Settings.legacyNativeAdapters||!VerifiedLanes.pinnedCore()||!StockCastOwnership.pinnedPair()
                ||!OfflinePackProjectileProfile.matches()||level.getGameTime()!=tick||a.level()!=level
                ||level.getEntity(a.getUUID())!=a||level.getEntity(t.getUUID())!=t||a.isBaby()||t.isBaby()
                ||a.isVehicle()||a.isPassenger()||t.isVehicle()||t.isPassenger()||a.isSleeping()
                ||a.isInvulnerable()||t.isInvulnerable()||level.getNearestPlayer(a,64)!=null||level.getNearestPlayer(t,64)!=null
                ||!ScopedNightmareSlotReactions.ordinary(a,t)||!Combat.eligibleBaseDelayedAttack(a,t)
                ||!a.hasLineOfSight(t)||a.distanceToSqr(t)>576||!current()||book.getSkill(water?MAGIC:WATER).isPresent()
                ||!book.getHeldSkills().isEmpty()||book.getLearnedSkills().stream().anyMatch(x->x!=i&&x.isToggled())
                ||i.isTemporarySkill()||i.isSubInstance()||i.shouldRemove()||i.getModes()!=(water?6:2)
                ||!Double.isFinite(i.getMastery())||i.getMastery()<0||!i.canInteractSkill(a)||!i.canBeToggled(a)
                ||!amount.isPresent()||!Float.isFinite(amount.get())||amount.get()<=0||amount.get()>Float.MAX_VALUE/8
                ||damage.getEntity()!=a||damage.getDirectEntity()!=projectile||projectile.getOwner()!=a||projectile.level()!=level
                ||!(damage instanceof TensuraDamageSource trace)||trace.tensura$getAbilityInstance()!=spell
                ||trace.tensura$getAbilityMode()!=mode||spell==null||spell.isTemporarySkill()||spell.isSubInstance()
                ||spell.shouldRemove()||!(spell.getSkill() instanceof Magic)||mode<0||mode>=spell.getModes()
                ||!"tensura".equals(spell.getSkillId().getNamespace())||book.getSkill(spell.getSkillId()).orElse(null)!=spell
                ||!spell.canInteractSkill(a))return false;
            for(int n=0;n<i.getModes();n++)if(i.onCoolDown(n))return false;
            if(!water)return TensuraDamageHelper.isTensuraMagic(damage)&&pinnedInfinity();
            var tag=i.getTag();
            return trace.tensura$getElement()==io.github.manasmods.tensura.ability.magic.Element.WATER
                &&(borrowed?tag!=null&&tag.getBoolean(AUTH):tag==null||!tag.contains(AUTH));
        }
    }
    public static boolean apply(Object provider,ManasSkillInstance i,LivingEntity actor,LivingEntity other,
                                DamageSource d,Changeable<Float> amount,BooleanSupplier stock){
        var active=RUN.get();
        if(active!=null)return active.i==i&&!active.foreign||stock.getAsBoolean();
        if(!Settings.scopedSpellImpact||!(actor instanceof GoblinEntity a)||a.getClass()!=GoblinEntity.class
            ||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()||!(other instanceof Mob t)
            ||(t.getClass()!=Zombie.class&&t.getClass()!=Skeleton.class)||!(d instanceof TensuraDamageSource trace)
            ||!(d.getDirectEntity() instanceof Projectile p)||amount==null||i==null||i.isToggled()
            ||provider!=i.getSkill()||(!WATER.equals(i.getSkillId())&&!MAGIC.equals(i.getSkillId())))return stock.getAsBoolean();
        var book=SkillAPI.getSkillsFrom(a);
        if(book==null)return stock.getAsBoolean();
        var hit=new Impact(i,a,t,w,book,d,amount,trace,p);
        RUN.set(hit);
        try{
            if(!hit.valid()||!ExtraToggles.change(a,book,i,true,()->{
                if(i.isToggled()||!hit.valid())return false;
                hit.expect=true;return true;
            }))return stock.getAsBoolean();
            if(hit.foreign)return stock.getAsBoolean();
            return !hit.owns()||!hit.valid()||stock.getAsBoolean();
        }finally{try{hit.retire();}finally{RUN.remove();}}
    }
}
