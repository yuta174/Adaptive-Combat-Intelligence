package dev.tensura.aci;

public final class AscensionLightTest {
    public static void main(String[] ignored){
        String type="com.simplygray.tensuraaddon.skill.LightBeamSkill";
        check(AscensionLight.shape("ascension:light_beam",type,1));
        check(!AscensionLight.shape("ascension:judgement_pulse",type,1));
        check(!AscensionLight.shape("ascension:light_beam",type,2));
        check(!AscensionLight.shape("ascension:light_beam","other.LightBeam",1));
        check(AscensionLight.bounded(24,6,2));
        check(AscensionLight.bounded(64,128,1));
        check(!AscensionLight.bounded(0,6,1));
        check(!AscensionLight.bounded(65,6,1));
        check(!AscensionLight.bounded(Double.NaN,6,1));
        check(!AscensionLight.bounded(24,Double.POSITIVE_INFINITY,1));
        check(!AscensionLight.bounded(24,0,1));
        check(!AscensionLight.bounded(24,129,1));
        check(!AscensionLight.bounded(24,6,0));
        System.out.println("AscensionLightTest: 13 assertions passed");
    }
    private static void check(boolean expected){if(!expected)throw new AssertionError();}
}
