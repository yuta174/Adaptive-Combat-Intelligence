package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.ability.skill.common.CorrosionSkill;
import io.github.manasmods.tensura.damage.TensuraDamageHelper;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.race.RaceUtils;
import io.github.manasmods.tensura.storage.TensuraStorages;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.*;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Zombie;

/** Lease only the provider's contact slot read. Never run its meat conversion. */
public final class ScopedFieldCorrosion {
    private ScopedFieldCorrosion(){}
    private static final WeakHashMap<Mob,Long> OFFER=new WeakHashMap<>();
    private static final ThreadLocal<Hit> HIT=new ThreadLocal<>();
    private static final class Hit{
        final Mob a,t; final ManasSkillInstance i;
        boolean queried,loan,used;
        Hit(Mob a,Mob t,ManasSkillInstance i){this.a=a;this.t=t;this.i=i;}
        boolean ready(){
            var book=SkillAPI.getSkillsFrom(a);
            var bar=TensuraStorages.getAbilityFrom(a);
            return residue(a,t,i)&&!Combat.insideNativeInput()&&!SpellcraftPriority.blocks(a)
                &&!ScopedNightmareSlotReactions.occupied()&&a.isWithinMeleeAttackRange(t)&&!a.isUsingItem()
                &&!t.hasEffect(TouchStatusLease.Kind.CORROSION.type())&&!t.hasEffect(MobEffects.WITHER)
                &&book!=null&&book.getHeldSkills().isEmpty()&&book.getLearnedSkills().size()<=128
                &&book.getLearnedSkills().stream().noneMatch(x->x.isToggled())
                &&bar!=null&&!bar.isAbilityInActivePreset(i.getSkill())
                &&!i.onCoolDown(0)&&i.canActivateSkill(a,0);
        }
    }
    static boolean enabled(){
        return Settings.scopedFieldCorrosion&&Settings.enabled&&Settings.verifiedDefaults
            &&!Settings.legacyNativeAdapters&&!Settings.touchSkills&&VerifiedLanes.pinnedCore()
            &&StockCastOwnership.pinnedPair()&&OfflinePackProjectileProfile.matches();
    }
    static boolean residue(Mob a,LivingEntity victim,ManasSkillInstance i){
        if(!enabled()||!(victim instanceof Zombie t)||t.getClass()!=Zombie.class||
            !(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()||t.level()!=w||
            w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t||
            (a.getClass()!=GoblinEntity.class&&!VerifiedLanes.fieldResponseFighter(a,t))||
            a.isBaby()||t.isBaby()||a.isPassenger()||a.isVehicle()||t.isPassenger()||t.isVehicle()||
            a.isInvulnerable()||t.isInvulnerable()||t.hasCustomName()||RaceUtils.isSpiritual(t)||
            !ScopedNightmareSlotReactions.ordinary(a,t)||StockCastOwnership.blocksAci(t)||
            !Combat.eligibleTouch(a,t)||!a.hasLineOfSight(t)||a.distanceToSqr(t)>64||
            w.players().stream().anyMatch(p->p.distanceToSqr(a)<=4096||p.distanceToSqr(t)<=4096))return false;
        var book=SkillAPI.getSkillsFrom(a);
        return book!=null&&book.getOwner()==a&&book==i.getOwningStorage()
            &&TouchContact.CORROSION_ID.equals(i.getSkillId())&&book.getSkill(i.getSkillId()).orElse(null)==i
            &&i.getSkill() instanceof CorrosionSkill k&&k.getClass()==CorrosionSkill.class
            &&i.getModes()==1&&!i.isTemporarySkill()&&!i.isSubInstance()&&i.getParentSkill()==null
            &&!i.shouldRemove()&&!i.isToggled()&&Double.isFinite(i.getMastery())&&i.getMastery()>=0
            &&i.isMastered(a)&&i.canInteractSkill(a)&&k.getMagiculeCost(a,i,0)==0D&&k.getAuraCost(a,i,0)==0D;
    }
    public static boolean contact(Object skill,ManasSkillInstance i,LivingEntity actor,LivingEntity target,
                                  DamageSource d,Float amount,BooleanSupplier stock){
        var pending=HIT.get();
        if(pending!=null)return pending.a==actor&&pending.i==i||stock.getAsBoolean();
        if(!enabled()||i==null||i.getSkill()!=skill||!(actor instanceof Mob a)||
            !(target instanceof Zombie t)||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()||
            !(d instanceof TensuraDamageSource td)||td.tensura$getAbilityInstance()!=null||
            d.getEntity()!=a||d.getDirectEntity()!=a||!d.is(DamageTypes.MOB_ATTACK)||
            !TensuraDamageHelper.isPhysicalAttack(d)||amount==null||!Float.isFinite(amount)||amount<=0)
            return stock.getAsBoolean();
        long now=w.getGameTime();var last=OFFER.get(a);
        if(last!=null&&(now<last||now-last<20))return stock.getAsBoolean();
        var c=dev.tensura.aci.mixin.CorrosionConfigAccessor.aci$config();
        if(c==null||c.corrosionDuration<1||c.corrosionDuration>200||c.corrosionLevel<1||c.corrosionLevel>2)
            return stock.getAsBoolean();
        var x=new Hit(a,t,i);
        if(!x.ready())return stock.getAsBoolean();
        HIT.set(x);
        try{return stock.getAsBoolean();}finally{HIT.remove();}
    }
    public static boolean query(ManasSkillInstance i,LivingEntity a,BooleanSupplier stock){
        var x=HIT.get();
        if(x==null||x.i!=i||x.a!=a||x.queried||!x.ready())return stock.getAsBoolean();
        x.queried=true;
        var slot=NativeSlot.choose(x.a,i,0,true);
        if(slot==null||!slot.temporary())return stock.getAsBoolean();
        boolean[] entered={false};
        boolean ok=slot.perform(x.a,i,0,()->{entered[0]=true;return stock.getAsBoolean();});
        if(!entered[0])return stock.getAsBoolean();
        if(!ok||!x.ready())return false;
        OFFER.put(x.a,x.a.level().getGameTime());
        x.loan=true;return true;
    }
    public static boolean install(ManasSkillInstance i,LivingEntity t,ManasSkill source,java.util.UUID id,int mode,
                                  net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect> effect,int n,int amp,BooleanSupplier stock){
        var x=HIT.get();
        if(x==null||x.i!=i||!x.loan)return stock.getAsBoolean();
        var kind=TouchStatusLease.Kind.FIELD_CORROSION;
        if(x.used||t!=x.t||source!=i.getSkill()||!x.a.getUUID().equals(id)||!kind.type().equals(effect)||mode!=0)return false;
        x.used=true;
        return TouchStatusLease.install(kind,x.a,t,i,n,amp,null,x::ready,stock);
    }
}
