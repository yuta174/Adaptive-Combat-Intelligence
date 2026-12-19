package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.ability.skill.common.SelfRegenerationSkill;
import io.github.manasmods.tensura.ability.skill.extra.UltraspeedRegenerationSkill;
import io.github.manasmods.tensura.ability.skill.intrinsic.*;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;

/** Inspect data the native mod already manages. Do not invoke any skill, tick, event, debit or toggle. */
final class NativePassiveView {
    enum Family { SELF, ULTRA, BREATH, ARMOR, HEAT }
    record State(Family family,boolean toggled,boolean marker) {
        String description(){
            return "native passive ("+(toggled?"ON":"OFF")+"; "+(family==Family.ARMOR?"native armor modifier":family==Family.HEAT?"native heat-radius modifier":"matching status")+
                    (marker?" present":" not present")+"; no ACI cast)";
        }
    }
    static State state(Mob mob,ManasSkillInstance skill){
        if(mob==null||skill==null||skill.getSkillId()==null||!ScopedFields.baseVersion()||skill.isTemporarySkill()||skill.shouldRemove())return null;
        var s=SkillAPI.getSkillsFrom(mob);if(s==null||s.getSkill(skill.getSkillId()).orElse(null)!=skill)return null;
        var type=skill.getSkill().getClass();var id=skill.getSkillId();
        if(!id.getNamespace().equals("tensura"))return null;
        Family family=switch(id.getPath()){
            case "self_regeneration" -> type==SelfRegenerationSkill.class?Family.SELF:null;
            case "ultraspeed_regeneration" -> type==UltraspeedRegenerationSkill.class?Family.ULTRA:null;
            case "water_breathing" -> type==WaterBreathingSkill.class?Family.BREATH:null;
            case "sense_heat_source" -> type==io.github.manasmods.tensura.ability.skill.extra.SenseHeatSourceSkill.class?Family.HEAT:null;
            case "scale_armor" -> type==ScaleArmorSkill.class?Family.ARMOR:null;
            default -> null;
        };if(family==null)return null;
        boolean marker=switch(family){
            case SELF -> mob.hasEffect(TensuraMobEffects.getReference(TensuraMobEffects.SELF_REGENERATION));
            case ULTRA -> mob.hasEffect(TensuraMobEffects.getReference(TensuraMobEffects.INSTANT_REGENERATION));
            case BREATH -> mob.hasEffect(MobEffects.WATER_BREATHING);
            case HEAT -> {var attr=mob.getAttribute(io.github.manasmods.tensura.registry.attribute.TensuraAttributes.HEAT_SENSE_RADIUS);
                var m=attr==null?null:attr.getModifier(io.github.manasmods.tensura.ability.skill.extra.SenseHeatSourceSkill.HEAT_SENSE);
                yield m!=null&&m.amount()>0&&Double.isFinite(m.amount())&&m.operation()==net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE;}
            case ARMOR -> {var attr=mob.getAttribute(Attributes.ARMOR);yield attr!=null&&attr.getModifier(id)!=null;}
        };
        return new State(family,skill.isToggled(),marker);
    }
    static String describe(Mob mob,ManasSkillInstance skill){
        var state=state(mob,skill);if(state!=null)return state.description();
        if(TouchContact.stockVenom(mob,skill))return "native venomous melee; ACI does not borrow a slot for Poison";
        var pulse=SpiritPulse.naturalOwnershipStatus(mob,skill);return pulse==null?AbilityCoverage.of(skill).describe():pulse;
    }
    private NativePassiveView(){}
}
