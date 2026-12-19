package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.magic.Magic;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;

/** Self-only native ward release. No synthesized effect, pop, deflection or resource debit. */
final class FieldWards {
    private static final String ID="trnightmare:bubble_shield";
    private static final String PREFIX="com.github.hvnbael.trnightmare.";
    private static final String TYPE=PREFIX+"ability.magic.water.bubble.BubbleShieldMagic";

    private static final AciApi.Adapter BUBBLE=new StandardCast.Profile(
        AciApi.Role.BUFF,0,75,false,true,(actor,skill)->1,(actor,skill,range)->null,
        (actor,target,skill)->actor==target && candidate(actor,skill),target->null);

    static AciApi.Adapter adapter(ManasSkillInstance skill) {
        if(!Settings.fieldWards || Settings.legacyNativeAdapters || !Settings.nightmaresMagic
            || skill.getSkillId()==null || !matches(skill.getSkillId().toString(),skill.getSkill().getClass().getName(),skill.getModes())
            || !(skill.getSkill() instanceof Magic) || !StockCastOwnership.pinnedPair())return null;
        return Access.BINDING==null?null:BUBBLE;
    }

    static boolean matches(String id,String type,int modes) {return ID.equals(id)&&TYPE.equals(type)&&modes==1;}

    static boolean candidate(Mob actor,ManasSkillInstance skill) {
        if(adapter(skill)==null || !VerifiedLanes.extendedActor(actor,skill)
            || actor.distanceToSqr(actor.getTarget())>16)return false;
        try {
            var a=Access.BINDING;
            Object cfg=a.section.get(a.config.invoke(null));
            if(cfg==null || !defensiveOnly(a.cost.getDouble(cfg),a.cooldown.getInt(cfg),
                a.duration.getInt(cfg),a.radius.getDouble(cfg),a.reduction.getFloat(cfg),
                a.deflect.getBoolean(cfg),a.deflectSpells.getBoolean(cfg),a.popDamage.getFloat(cfg),
                a.popKnockback.getDouble(cfg),a.popRadius.getDouble(cfg)))return false;
            return Boolean.FALSE.equals(a.active.invoke(null,actor));
        } catch(ReflectiveOperationException|RuntimeException|LinkageError unavailable){return false;}
    }

    static boolean defensiveOnly(double cost,int cooldown,int duration,double radius,float reduction,
            boolean deflect,boolean deflectSpells,float popDamage,double popKnockback,double popRadius) {
        return Double.isFinite(cost)&&cost>0&&cooldown>0&&duration>0&&duration<=1200
            &&radius>0&&radius<=4&&reduction>0&&reduction<=1
            &&!deflect&&!deflectSpells&&popDamage==0f&&popKnockback==0d&&popRadius>=0&&popRadius<=4;
    }

    private record Access(Method active,Method config,Field section,Field cost,Field cooldown,
            Field duration,Field radius,Field reduction,Field deflect,Field deflectSpells,
            Field popDamage,Field popKnockback,Field popRadius) {
        static final Access BINDING=bind();
        private static Access bind() {
            try {
                var loader=FieldWards.class.getClassLoader();
                var runtime=Class.forName(PREFIX+"ability.magic.water.bubble.BubbleMagic",false,loader);
                var config=Class.forName(PREFIX+"config.ability.magic.NightmareBubbleMagicConfig",false,loader);
                var active=runtime.getMethod("shielded",LivingEntity.class);
                var section=config.getField("BubbleShield");
                var type=section.getType();
                if(active.getReturnType()!=boolean.class)return null;
                return new Access(active,config.getMethod("get"),section,type.getField("magiculeCost"),
                    type.getField("cooldown"),type.getField("durationTicks"),type.getField("radius"),
                    type.getField("meleeReduction"),type.getField("deflectProjectiles"),type.getField("deflectSpells"),
                    type.getField("popDamage"),type.getField("popKnockback"),type.getField("popRadius"));
            } catch(ReflectiveOperationException|RuntimeException|LinkageError unavailable){return null;}
        }
    }
    private FieldWards(){}
}
