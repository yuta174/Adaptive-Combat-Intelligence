package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.magic.Element;
import io.github.manasmods.tensura.ability.skill.MagicElementalTransformSkill;
import io.github.manasmods.tensura.effect.template.TensuraMobEffectInstance;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import java.lang.ref.WeakReference;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;

/** Family-specific checks for the shared native self-effect transaction. */
public final class ElementalForms {
    private static final String CLASS="io.github.manasmods.tensura.ability.skill.extra.Magic";
    private static final String MARK="tensura_aci_elemental_form_v1";
    private static final Map<Mob,Lease> LEASES=new WeakHashMap<>();
    private record Lease(WeakReference<LivingEntity> target,WeakReference<ManasSkillInstance> skill,
                         WeakReference<MobEffectInstance> effect,UUID owner) {}

    static Holder<MobEffect> effect(){return TensuraMobEffects.getReference(TensuraMobEffects.MAGIC_ELEMENTAL_TRANSFORMATION);}

    static String element(String id,String implementation,int modes) {
        if(modes!=1||id==null||!id.startsWith("tensura:magic_")||!id.endsWith("_transform"))return null;
        var name=id.substring("tensura:magic_".length(),id.length()-"_transform".length());
        if(name.isEmpty()||!(CLASS+Character.toUpperCase(name.charAt(0))+name.substring(1)+"TransformSkill").equals(implementation))return null;
        return switch(name){
            case "darkness" -> "DARKNESS";
            case "earth" -> "EARTH";
            case "flame" -> "FLAME";
            case "light" -> "LIGHT";
            case "space" -> "SPACE";
            case "water" -> "WATER";
            case "wind" -> "WIND";
            default -> null;
        };
    }

    static String element(ManasSkillInstance skill){
        return skill!=null&&skill.getSkillId()!=null&&skill.getSkill() instanceof MagicElementalTransformSkill
            ?element(skill.getSkillId().toString(),skill.getSkill().getClass().getName(),skill.getModes()):null;
    }

    static boolean bounded(double cost,int duration,int mastered,int cooldown,float boost) {
        return Double.isFinite(cost)&&cost>0&&cost<=1_000_000&&duration>0&&duration<=7200
            &&mastered>0&&mastered<=7200&&cooldown>0&&cooldown<=3600&&boost>=1&&boost<=2;
    }

    static boolean eligible(Mob actor,LivingEntity enemy,ManasSkillInstance skill) {
        var cfg=MagicElementalTransformSkill.CONFIG;
        return Settings.elementalForms&&!Settings.legacyNativeAdapters&&element(skill)!=null
            && enemy!=null && actor.getTarget()==enemy && actor.distanceToSqr(enemy)<=16
            &&VerifiedLanes.extendedActor(actor,skill)
            &&bounded(cfg.magiculeCost,cfg.transformationDuration,cfg.transformationDurationMastered,cfg.cooldown,cfg.transformBoost)
            &&!actor.hasEffect(TensuraMobEffects.getReference(TensuraMobEffects.MAGIC_INTERFERENCE));
    }

    static boolean stamp(Mob actor,LivingEntity enemy,ManasSkillInstance skill,MobEffectInstance effect) {
        var element=element(skill);
        if(element==null||!(effect instanceof TensuraMobEffectInstance meta))return false;
        var data=meta.tensura$getTag();
        if(data==null||!data.contains("elemental",net.minecraft.nbt.Tag.TAG_INT)
            ||data.getInt("elemental")!=Element.valueOf(element).getId())return false;
        data.putBoolean(MARK,true);
        LEASES.put(actor,new Lease(new WeakReference<>(enemy),new WeakReference<>(skill),
            new WeakReference<>(effect),Combat.owner(actor)));
        return true;
    }

    /** Native transformations keep their ordinary behavior. Only ACI-installed forms are scoped. */
    public static boolean outgoingAllowed(LivingEntity entity,LivingEntity target) {
        var effect=entity.getEffect(effect());
        if(!(effect instanceof TensuraMobEffectInstance meta))return true;
        var data=meta.tensura$getTag();
        if(data==null||!data.getBoolean(MARK))return true;
        if(!(entity instanceof Mob actor)||!Settings.enabled||!Settings.elementalForms
            ||!(target instanceof Mob)||target!=Combat.currentHostile(actor)||actor.getTarget()!=target
            ||!Combat.eligibleBaseDelayedAttack(actor,target)||StockCastOwnership.blocksAci(actor))return false;
        var lease=LEASES.get(actor);
        if(lease==null||lease.effect.get()!=effect||lease.target.get()!=target
            ||!Objects.equals(lease.owner,Combat.owner(actor))
            ||!NativeOwnership.singleOwnerLane(actor,target,lease.owner))return false;
        var skill=lease.skill.get();var store=SkillAPI.getSkillsFrom(actor);
        return element(skill)!=null&&!skill.shouldRemove()&&store!=null
            &&store.getSkill(skill.getSkillId()).orElse(null)==skill;
    }
    private ElementalForms(){}
}
