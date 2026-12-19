package dev.tensura.aci;

public final class MysticismGravityTest {
    public static void main(String[] ignored){
        check(MysticismGravity.bounded(15,200,1));
        check(MysticismGravity.bounded(20,200,2));
        check(MysticismGravity.bounded(24,600,4));
        check(!MysticismGravity.bounded(24.01,200,1));
        check(!MysticismGravity.bounded(Double.NaN,200,1));
        check(!MysticismGravity.bounded(15,0,1));
        check(!MysticismGravity.bounded(15,601,1));
        check(!MysticismGravity.bounded(15,Double.POSITIVE_INFINITY,1));
        check(!MysticismGravity.bounded(15,200,0));
        check(!MysticismGravity.bounded(15,200,5));
        System.out.println("MysticismGravityTest: 10 assertions passed");
    }
    private static void check(boolean value){if(!value)throw new AssertionError();}
}
