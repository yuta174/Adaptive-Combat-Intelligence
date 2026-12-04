package dev.tensura.aci;

public final class SpellDiscoveryTest {
    public static void main(String[] args) {
        var trial = new SpellDiscovery();
        check(trial.available("a",0));
        trial.attempt("a",0);
        check(!trial.available("b",159));
        check(trial.available("b",160));
        check(!trial.available("a",2000));
        for (int i=1;i<16;i++) {
            check(trial.available("spell"+i,160L*i));
            trial.attempt("spell"+i,160L*i);
        }
        check(!trial.available("extra",10000));
        System.out.println("Spell discovery assertions passed: 20");
    }

    private static void check(boolean condition) {
        if (!condition) throw new AssertionError("Spell discovery budget invariant failed");
    }
}
