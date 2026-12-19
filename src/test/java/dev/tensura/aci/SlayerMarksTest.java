package dev.tensura.aci;

/** Standalone admission policy checks, not a simulated cast. */
public final class SlayerMarksTest {
    private static int count;
    private static void check(boolean value){if(!value)throw new AssertionError("Slayer mark "+(count+1));count++;}
    public static void main(String[] args){
        String type="com.github.hvnbael.trnightmare.ability.magic.slayer.ArcaneSlayerSpellMagic";
        check(SlayerMarks.matches("trnightmare:gold_devil_verdict",type,1));
        check(SlayerMarks.matches("trnightmare:gravity_dragon_meteor",type,1));
        check(SlayerMarks.matches("trnightmare:space_devil_cut",type,1));
        check(!SlayerMarks.matches("trnightmare:star_devil_constellation",type,1));
        check(!SlayerMarks.matches("trnightmare:fire_god_brand",type,1));
        check(!SlayerMarks.matches("trnightmare:lightning_god_conductor",type,1));
        check(!SlayerMarks.matches("trnightmare:nuclear_god_chain_reaction",type,1));
        check(!SlayerMarks.matches("other:gold_devil_verdict",type,1));
        check(!SlayerMarks.matches("trnightmare:gold_devil_verdict",type+"Other",1));
        check(!SlayerMarks.matches("trnightmare:gold_devil_verdict",type,2));
        check(SlayerMarks.safeTuning(32,2.5,20000,16,20,14,300,5));
        check(!SlayerMarks.safeTuning(49,2.5,20000,16,20,14,300,5));
        check(!SlayerMarks.safeTuning(32,9,20000,16,20,14,300,5));
        check(!SlayerMarks.safeTuning(32,2.5,Double.POSITIVE_INFINITY,16,20,14,300,5));
        check(!SlayerMarks.safeTuning(32,2.5,20000,16,81,14,300,5));
        check(!SlayerMarks.safeTuning(32,2.5,20000,16,20,0,300,5));
        check(!SlayerMarks.safeDamage(Float.NaN,5));
        check(!SlayerMarks.safeDamage(300,61));
        System.out.println("Slayer mark admission checks: "+count);
    }
}
