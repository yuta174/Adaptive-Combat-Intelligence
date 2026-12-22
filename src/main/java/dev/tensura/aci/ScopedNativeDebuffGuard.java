package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.skill.Skill;
import io.github.manasmods.tensura.data.TensuraTags;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import io.github.manasmods.tensura.storage.TensuraStorages;
import java.util.function.BooleanSupplier;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;

/** Only lend a slot at the installed skill's own incoming-effect check.
 * Never decide whether the effect is installed, never reapply it, never call a toggle. */
public final class ScopedNativeDebuffGuard {
    private ScopedNativeDebuffGuard(){}
    private static final ThreadLocal<Boolean> INSIDE=new ThreadLocal<>();
    private enum Guard {
        ANTI("tensura:anti_skill","io.github.manasmods.tensura.ability.skill.unique.AntiSkill",1),
        CORRODER("mysticism:corroder","io.github.Memoires.mysticism.ability.skill.unique.CorroderSkill",2),
        RESTRICTED("mysticism:restricted","io.github.Memoires.mysticism.ability.skill.unique.RestrictedSkill",2);
        final ResourceLocation id;
        final String type;
        final int modes;
        Guard(String key,String type,int modes){id=ResourceLocation.parse(key);this.type=type;this.modes=modes;}
        boolean relevant(MobEffectInstance incoming){
            return switch(this){
                case ANTI -> incoming.getEffect().is(TensuraTags.MobEffects.SKILL_DEBUFF);
                case CORRODER -> incoming.is(TensuraMobEffects.getReference(TensuraMobEffects.CORROSION));
                case RESTRICTED -> incoming.is(MobEffects.MOVEMENT_SLOWDOWN)||
                    incoming.is(TensuraMobEffects.getReference(TensuraMobEffects.FEAR))||
                    incoming.is(TensuraMobEffects.getReference(TensuraMobEffects.BURDEN));
            };
        }
    }
    private static boolean duel(Mob a,Mob t,ServerLevel w){
        return (a.getClass()==GoblinEntity.class||VerifiedLanes.fieldResponseFighter(a,t))&&
            w.getEntity(a.getUUID())==a&&w.getEntity(t.getUUID())==t&&a.level()==w&&t.level()==w&&
            !a.isBaby()&&!t.isBaby()&&!a.isSleeping()&&!a.isUsingItem()&&!a.isShiftKeyDown()&&
            !a.isInvulnerable()&&!t.isInvulnerable()&&!a.isPassenger()&&!a.isVehicle()&&
            a.distanceToSqr(t)<=100&&a.hasLineOfSight(t)&&VerifiedLanes.fieldOpponent(a,t)&&
            !StockCastOwnership.blocksAci(t)&&!SpellcraftPriority.blocks(a)&&
            !ScopedNightmareSlotReactions.occupied()&&ScopedNightmareSlotReactions.ordinary(a,t)&&
            Combat.eligibleBaseDelayedAttack(a,t)&&
            w.players().stream().noneMatch(p->p.distanceToSqr(a)<=4096||p.distanceToSqr(t)<=4096);
    }
    private static boolean legal(Guard g,ManasSkillInstance i,Mob a,Mob t,ServerLevel w,MobEffectInstance fx){
        if(!g.id.equals(i.getSkillId())||!(i.getSkill() instanceof Skill skill)||!g.type.equals(skill.getClass().getName())||
            !g.relevant(fx)||i.getModes()!=g.modes||i.isSubInstance()||i.getParentSkill()!=null||i.isTemporarySkill()||
            i.isToggled()||i.shouldRemove()||!Double.isFinite(i.getMastery())||i.getMastery()<0||
            !duel(a,t,w)||!i.canInteractSkill(a)||!i.canActivateSkill(a,0))return false;
        for(int m=0;m<g.modes;m++)if(i.onCoolDown(m))return false;
        var book=SkillAPI.getSkillsFrom(a);
        var bar=TensuraStorages.getAbilityFrom(a);
        if(book==null||book.getOwner()!=a||book.getSkill(g.id).orElse(null)!=i||book.getLearnedSkills().size()>128||
            !book.getHeldSkills().isEmpty()||bar==null||
            bar.isAbilityInActivePreset(skill)||book.getLearnedSkills().stream().anyMatch(s->s.isToggled()))return false;
        for(var other:Guard.values())if(other!=g&&other.relevant(fx)&&book.getSkill(other.id).isPresent())return false;
        return true;
    }
    public static boolean slot(Object provider,ManasSkillInstance i,LivingEntity actor,Entity from,
            MobEffectInstance fx,BooleanSupplier original){
        if(!Settings.scopedNativeDebuffGuard||!Settings.enabled||!Settings.verifiedDefaults||Settings.legacyNativeAdapters||
            !(actor instanceof Mob a)||!(from instanceof Mob t)||a.getTarget()!=t||
            !(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()||
            INSIDE.get()!=null||Combat.insideNativeInput()||i==null||i.getSkill()!=provider||fx==null||
            fx.getDuration()<=0||fx.getAmplifier()<0||fx.getEffect().value().getCategory()!=MobEffectCategory.HARMFUL||
            !VerifiedLanes.pinnedCore()||!StockCastOwnership.pinnedPair()||!OfflinePackProjectileProfile.matches())
            return original.getAsBoolean();
        INSIDE.set(true);
        try{
            for(var g:Guard.values()){
                if(!legal(g,i,a,t,w,fx))continue;
                var offered=NativeSlot.choose(a,i,0,true);
                if(offered==null||!offered.temporary())break;
                boolean[] entered={false};
                boolean equipped=offered.perform(a,i,0,()->{
                    entered[0]=true;
                    return original.getAsBoolean();
                });
                if(entered[0])return equipped&&legal(g,i,a,t,w,fx);
                break;
            }
            return original.getAsBoolean();
        }finally{INSIDE.remove();}
    }
}

