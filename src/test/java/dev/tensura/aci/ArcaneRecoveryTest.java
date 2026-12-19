package dev.tensura.aci;

public final class ArcaneRecoveryTest {
    private static int checked;
    private static void check(boolean ok){if(!ok)throw new AssertionError(checked+1);checked++;}
    public static void main(String[] ignored) {
        String p="org.adiris.trarcane.ability.skill.extra.";
        check(ArcaneRecovery.shape("trarcane:replenish",p+"ReplenishSkill",1)==1);
        check(ArcaneRecovery.shape("trarcane:rest",p+"RestSkill",1)==2);
        check(ArcaneRecovery.shape("trarcane:rest",p+"ReplenishSkill",1)==0);
        check(ArcaneRecovery.shape("trarcane:replenish",p+"ReplenishSkill",2)==0);
        check(ArcaneRecovery.shape("other:rest",p+"RestSkill",1)==0);
        check(ArcaneRecovery.depleted(0,100));
        check(ArcaneRecovery.depleted(25,100));
        check(!ArcaneRecovery.depleted(25.01,100));
        check(!ArcaneRecovery.depleted(100,100));
        check(!ArcaneRecovery.depleted(0,0));
        check(!ArcaneRecovery.depleted(Double.NaN,100));
        check(!ArcaneRecovery.depleted(10,Double.POSITIVE_INFINITY));
        check(!ArcaneRecovery.depleted(-1,100));
        System.out.println("TR Arcane identity and resource boundary checks: "+checked);
    }
}
