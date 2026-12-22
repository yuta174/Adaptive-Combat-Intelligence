package dev.tensura.aci;

/** Standalone policy checks. No simulated Minecraft cast or provider verification claimed. */
public final class FieldWardsTest {
    private static int passed;
    private static void check(boolean value) {
        if(!value)throw new AssertionError("Field ward check "+(passed+1));
        passed++;
    }

    public static void main(String[] args) {
        String type="com.github.hvnbael.trnightmare.ability.magic.water.bubble.BubbleShieldMagic";
        check(FieldWards.matches("trnightmare:bubble_shield",type,1));
        check(!FieldWards.matches("another:bubble_shield",type,1));
        check(!FieldWards.matches("trnightmare:bubble_shield",type+"Subclass",1));
        check(!FieldWards.matches("trnightmare:bubble_shield",type,2));
        check(FieldWards.defensiveOnly(100,20,40,2,.5f,false,false,0,0,2));
        check(!FieldWards.defensiveOnly(Double.NaN,20,40,2,.5f,false,false,0,0,2));
        check(!FieldWards.defensiveOnly(0,20,40,2,.5f,false,false,0,0,2));
        check(!FieldWards.defensiveOnly(100,0,40,2,.5f,false,false,0,0,2));
        check(!FieldWards.defensiveOnly(100,20,1201,2,.5f,false,false,0,0,2));
        check(!FieldWards.defensiveOnly(100,20,40,5,.5f,false,false,0,0,2));
        check(!FieldWards.defensiveOnly(100,20,40,2,Float.NaN,false,false,0,0,2));
        check(!FieldWards.defensiveOnly(100,20,40,2,.5f,true,false,0,0,2));
        check(!FieldWards.defensiveOnly(100,20,40,2,.5f,false,true,0,0,2));
        check(!FieldWards.defensiveOnly(100,20,40,2,.5f,false,false,.01f,0,2));
        check(!FieldWards.defensiveOnly(100,20,40,2,.5f,false,false,0,.01,2));
        check(!FieldWards.defensiveOnly(100,20,40,2,.5f,false,false,0,0,Double.NaN));
        check(NightmaresSupport.boundedCarapace(12000,.35,12));
        check(NightmaresSupport.boundedCarapace(12000,.75,60));
        check(!NightmaresSupport.boundedCarapace(12000,.751,60));
        check(!NightmaresSupport.boundedCarapace(12000,.75,61));
        check(!NightmaresSupport.boundedCarapace(Double.NaN,.35,12));
        check(!NightmaresSupport.boundedCarapace(0,.35,12));
        check(!NightmaresSupport.boundedCarapace(12000,Double.NaN,12));
        System.out.println("Field ward policy checks: "+passed);
    }
}
