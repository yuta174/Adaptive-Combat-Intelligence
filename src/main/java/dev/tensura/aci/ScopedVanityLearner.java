package dev.tensura.aci;

import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.manascore.skill.impl.SkillStorage;
import io.github.manasmods.tensura.ability.skill.Skill;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import java.util.Set;
import java.util.function.BooleanSupplier;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.*;
import net.minecraft.world.entity.projectile.Projectile;
import static dev.tensura.aci.ScopedFortunePurge.RUN;

/** No extra damage event or learning call. The provider decides what, if anything, is learned. */
public final class ScopedVanityLearner {
    private ScopedVanityLearner(){}
    private static final Set<ResourceLocation> IDS=Set.of(ResourceLocation.parse("trnightmare:vanity"),
        ResourceLocation.parse("trnightmare:vainglory"),ResourceLocation.parse("trnightmare:luzbel"));
    private static final class Hit extends ScopedFortunePurge.Lease {
        final Changeable<Float> amount;
        final DamageSource damage;
        final ManasSkillInstance source;
        final int mode;
        boolean checked;
        Hit(ManasSkillInstance i,GoblinEntity a,Mob t,ServerLevel w,SkillStorage book,DamageSource d,
            Changeable<Float> amount,TensuraDamageSource trace){
            super(i,a,t,w,book);
            this.amount=amount;damage=d;source=trace.tensura$getAbilityInstance();mode=trace.tensura$getAbilityMode();
        }
        boolean valid(){
            if(foreign||!Settings.scopedVanityLearner||!Settings.enabled||!Settings.verifiedDefaults
                ||Settings.legacyNativeAdapters||!VerifiedLanes.pinnedCore()||!StockCastOwnership.pinnedPair()
                ||!OfflinePackProjectileProfile.matches()||level.getGameTime()!=tick||a.level()!=level
                ||level.getEntity(a.getUUID())!=a||level.getEntity(t.getUUID())!=t||a.isBaby()||t.isBaby()
                ||a.isVehicle()||a.isPassenger()||t.isVehicle()||t.isPassenger()||a.isSleeping()
                ||a.isInvulnerable()||t.isInvulnerable()||level.getNearestPlayer(a,64)!=null||level.getNearestPlayer(t,64)!=null
                ||!ScopedNightmareSlotReactions.ordinary(a,t)||!Combat.eligibleBaseDelayedAttack(a,t)
                ||!a.hasLineOfSight(t)||a.distanceToSqr(t)>144||!current()||!book.getHeldSkills().isEmpty()
                ||book.getLearnedSkills().stream().anyMatch(x->x!=i&&(x.isToggled()||IDS.contains(x.getSkillId())))
                ||i.isTemporarySkill()||i.isSubInstance()||i.shouldRemove()||i.getModes()<3
                ||!Double.isFinite(i.getMastery())||i.getMastery()<0||!i.canInteractSkill(a)||!i.canBeToggled(a)
                ||!amount.isPresent()||!Float.isFinite(amount.get())||amount.get()<=0||damage.getEntity()!=t
                ||!(damage instanceof TensuraDamageSource trace)||trace.tensura$getAbilityInstance()!=source
                ||trace.tensura$getAbilityMode()!=mode||source==null||source==i||source.isTemporarySkill()
                ||source.isSubInstance()||source.shouldRemove()||!(source.getSkill() instanceof Skill)
                ||!"tensura".equals(source.getSkillId().getNamespace())||mode<0||mode>=source.getModes())return false;
            var direct=damage.getDirectEntity();
            if(direct!=t&&(!(direct instanceof Projectile p)||p.getOwner()!=t))return false;
            var other=SkillAPI.getSkillsFrom(t);
            if(other==null||other.getSkill(source.getSkillId()).orElse(null)!=source)return false;
            int modes=i.getModes();
            for(int n=0;n<modes;n++)if(i.onCoolDown(n))return false;
            return true;
        }
    }
    public static boolean damage(Object provider,ManasSkillInstance i,LivingEntity actor,DamageSource d,
                                 Changeable<Float> amount,BooleanSupplier body){
        if(!Settings.scopedVanityLearner||RUN.get()!=null||!(actor instanceof GoblinEntity a)
            ||a.getClass()!=GoblinEntity.class||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()
            ||!(d instanceof TensuraDamageSource trace)||!(d.getEntity() instanceof Mob t)
            ||(t.getClass()!=Zombie.class&&t.getClass()!=Skeleton.class)||amount==null||i==null||i.isToggled()
            ||provider!=i.getSkill()||!IDS.contains(i.getSkillId()))return body.getAsBoolean();
        var book=SkillAPI.getSkillsFrom(a);
        if(book==null)return body.getAsBoolean();
        var h=new Hit(i,a,t,w,book,d,amount,trace);
        RUN.set(h);
        try{return body.getAsBoolean();}
        finally{try{h.retire();}finally{RUN.remove();}}
    }
    public static boolean gate(ManasSkillInstance i,DamageSource d,BooleanSupplier stock){
        if(!(RUN.get() instanceof Hit h)||h.i!=i||h.foreign)return stock.getAsBoolean();
        if(h.damage!=d||h.checked)return !h.borrowed&&stock.getAsBoolean();
        h.checked=true;
        if(i.isToggled()||!h.valid())return stock.getAsBoolean();
        if(!ExtraToggles.change(h.a,h.book,i,true,()->{
            if(i.isToggled()||!h.valid())return false;
            h.expect=true;return true;
        }))return stock.getAsBoolean();
        return h.owns()&&h.valid()&&stock.getAsBoolean();
    }
    public static void after(ManasSkillInstance i,DamageSource d){
        if(RUN.get() instanceof Hit h&&h.i==i&&h.damage==d)h.retire();
    }
    public static boolean effectGate(ManasSkillInstance i,BooleanSupplier stock){
        return !(RUN.get() instanceof Hit h&&h.i==i&&h.borrowed&&!h.foreign)&&stock.getAsBoolean();
    }
}
