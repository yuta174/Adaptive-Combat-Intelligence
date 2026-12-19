package dev.tensura.aci;
import java.util.Locale;

/** Standalone exact form mapping checks, not Minecraft effects. */
public final class SpiritPulseTest {
    private static int count;
    private static void check(boolean result){if(!result)throw new AssertionError("Spirit pulse "+(count+1));count++;}
    public static void main(String[] args){
        String root="io.github.manasmods.tensura.ability.skill.intrinsic.";
        for(String name:new String[]{"Wind","Water","Earth","Space","Darkness","Flame","Light"}){
            String id="tensura:"+name.toLowerCase(Locale.ROOT)+"_transform";
            String type=root+name+"TransformSkill";
            check(name.equals(SpiritPulse.variant(id,type,1)));
            check(SpiritPulse.variant(id,type+"Subclass",1)==null);
            check(SpiritPulse.variant(id,type,2)==null);
        }
        check(SpiritPulse.variant("tensura:magic_wind_transform",root+"WindTransformSkill",1)==null);
        check(SpiritPulse.variant("another:wind_transform",root+"WindTransformSkill",1)==null);
        check(SpiritPulse.variant("tensura:darkness_transform",root+"LightTransformSkill",1)==null);
        System.out.println("Spirit pulse matching checks: "+count);
    }
}
