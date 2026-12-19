package dev.tensura.aci;

public final class ElementalFormsTest {
    private static int count;
    private static void check(boolean b){if(!b)throw new AssertionError("Elemental forms "+(count+1));count++;}
    public static void main(String[] args){
        String root="io.github.manasmods.tensura.ability.skill.extra.Magic";
        for(String name:new String[]{"darkness","earth","flame","light","space","water","wind"}){
            String type=root+Character.toUpperCase(name.charAt(0))+name.substring(1)+"TransformSkill";
            check(ElementalForms.element("tensura:magic_"+name+"_transform",type,1)!=null);
            check(ElementalForms.element("other:magic_"+name+"_transform",type,1)==null);
            check(ElementalForms.element("tensura:magic_"+name+"_transform",type,2)==null);
        }
        check(ElementalForms.element("tensura:magic_earth_transform",root+"WaterTransformSkill",1)==null);
        check(ElementalForms.element("tensura:magic_holy_transform",root+"HolyTransformSkill",1)==null);
        check(ElementalForms.bounded(10000,3600,7200,600,1.2f));
        check(!ElementalForms.bounded(Double.NaN,3600,7200,600,1.2f));
        check(!ElementalForms.bounded(10000,0,7200,600,1.2f));
        check(!ElementalForms.bounded(10000,3600,7201,600,1.2f));
        check(!ElementalForms.bounded(10000,3600,7200,0,1.2f));
        check(!ElementalForms.bounded(10000,3600,7200,600,Float.NaN));
        System.out.println("Elemental form policy checks: "+count);
    }
}
