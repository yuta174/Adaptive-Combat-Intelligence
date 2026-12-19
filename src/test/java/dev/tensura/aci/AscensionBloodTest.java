package dev.tensura.aci;
public final class AscensionBloodTest {
    private static int count;
    private static void check(boolean ok){if(!ok)throw new AssertionError(count+1);count++;}
    public static void main(String[] ignored) {
        var p="com.simplygray.tensuraaddon.magic.";
        check(AscensionBlood.matches("ascension:blood_curdle",p+"BloodCurdleMagic",1));
        check(AscensionBlood.matches("ascension:blood_tendril",p+"BloodTendrilMagic",1));
        check(!AscensionBlood.matches("ascension:blood_curdle",p+"BloodTendrilMagic",1));
        check(!AscensionBlood.matches("ascension:blood_curdle",p+"BloodCurdleMagic",2));
        check(!AscensionBlood.matches("alternate:blood_curdle",p+"BloodCurdleMagic",1));
        check(!AscensionBlood.matches("ascension:blood_wave",p+"BloodWaveMagic",1));
        check(!AscensionBlood.matches("ascension:blood_zone",p+"BloodZoneMagic",1));
        check(AscensionBlood.bounded(18,4));
        check(AscensionBlood.bounded(60,12));
        check(!AscensionBlood.bounded(128.01,4));
        check(!AscensionBlood.bounded(18,0));
        check(!AscensionBlood.bounded(Double.NaN,4));
        System.out.println("Ascension blood identity and native config checks: "+count);
    }
}
