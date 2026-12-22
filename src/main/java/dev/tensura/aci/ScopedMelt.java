package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.skill.Skill;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.storage.TensuraStorages;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Ravager;

/** Only the equipped Melt reaction, never a press, charge, coat or spiritron-funded branch. */
enum ScopedMelt {
    SAINT("saint","unique.SaintSkill",2,75F),
    METATRON("metatron","ultimate.MetatronSkill",3,90F),
    SURYA("surya","ultimate.SuryaSkill",3,90F);

    private final ResourceLocation id;
    private final String provider;
    private final int modes;
    final float raw;
    ScopedMelt(String name,String type,int modes,float raw){
        this.id=ResourceLocation.fromNamespaceAndPath("trnightmare",name);
        this.provider="com.github.hvnbael.trnightmare.ability.skill."+type;
        this.modes=modes;this.raw=raw;
    }

    // Resolve addon symbols only after the exact manifest and skill class have matched.
    private static final class Native {
        static boolean ordinary(ScopedMelt r,Mob a,ManasSkillInstance i,Skill skill){
            if(!(skill instanceof com.github.hvnbael.trnightmare.ability.api.ISpiritronAbility sp)
                ||sp.getSpiritronCost(i,a,1)!=0
                ||com.github.hvnbael.trnightmare.util.SpiritronHelper.currentSpiritrons(a)!=0
                ||com.github.hvnbael.trnightmare.feature.ego.personalities.NunEgo.hasNunStage(a,4))return false;
            // Zero stock spiritrons and strictly positive thresholds keep Purify, the direct
            // health writers, the extra spiritual hit and the execution paths unreachable.
            return switch(r){
                case SAINT -> {
                    var c=com.github.hvnbael.trnightmare.ability.skill.unique.SaintSkill.CONFIG;
                    yield c!=null&&c.spPurifyRequirement==50&&c.meltDamage==r.raw&&c.meltCooldown==1;
                }
                case METATRON -> {
                    var c=com.github.hvnbael.trnightmare.ability.skill.ultimate.MetatronSkill.CONFIG;
                    yield c!=null&&c.spPurifyRequirement==80&&c.spPurifyRequirementMagic==200
                        &&c.spMaxMastered==500&&c.meltDamage==r.raw&&c.meltCooldown==1;
                }
                case SURYA -> {
                    var c=com.github.hvnbael.trnightmare.ability.skill.ultimate.SuryaSkill.CONFIG;
                    yield c!=null&&c.spPurifyRequirement==60&&c.spPurifyRequirementMagic==150
                        &&c.disCoatReq==400&&c.spMax==500&&c.meltDamage==r.raw&&c.meltCooldown==1;
                }
            };
        }
    }
    boolean learned(Mob a,Ravager t,ManasSkillInstance i){
        if(!Settings.scopedMeltContact||!Settings.enabled||!Settings.verifiedDefaults||Settings.legacyNativeAdapters
            ||i==null||!id.equals(i.getSkillId())||i.getModes()!=modes||!(i.getSkill() instanceof Skill k)
            ||!(k instanceof ScopedArcaneHolyHit.Woven)||!provider.equals(k.getClass().getName())
            ||i.isTemporarySkill()||i.isSubInstance()||i.getParentSkill()!=null||i.shouldRemove()||i.isToggled()
            ||!Double.isFinite(i.getMastery())||i.getMastery()<0||!i.canInteractSkill(a)
            ||!Combat.eligibleBaseDelayedAttack(a,t)||SpellcraftPriority.blocks(a)||a.isInvulnerable()
            ||a.isShiftKeyDown()||!a.isWithinMeleeAttackRange(t))return false;
        var bag=SkillAPI.getSkillsFrom(a);var bar=TensuraStorages.getAbilityFrom(a);
        if(bag==null||bar==null||bag!=i.getOwningStorage()||bag.getOwner()!=a||bag.getSkill(id).orElse(null)!=i
            ||!bag.getHeldSkills().isEmpty()||bag.getLearnedSkills().size()>128
            ||bag.getLearnedSkills().stream().anyMatch(s->s.isToggled()))return false;
        for(var other:values())if(other!=this&&bag.getSkill(other.id).isPresent())return false;
        for(int mode=0;mode<modes;mode++)if(i.onCoolDown(mode))return false;
        return k.getMagiculeCost(a,i,1)==0D&&k.getAuraCost(a,i,1)==0D&&Native.ordinary(this,a,i,k);
    }
    record Offer(ScopedMelt route,ManasSkillInstance learned){}
    static Offer choose(Mob a,Ravager t,DamageSource d,float amount){
        if(!(d instanceof TensuraDamageSource td)||td.tensura$getAbilityInstance()!=null)return null;
        var bag=SkillAPI.getSkillsFrom(a);
        if(bag==null)return null;
        for(var r:values()){
            var i=bag.getSkill(r.id).orElse(null);
            if(i!=null&&t.getHealth()>r.raw+amount&&r.learned(a,t,i)&&i.canActivateSkill(a,1))return new Offer(r,i);
        }
        return null;
    }
}
