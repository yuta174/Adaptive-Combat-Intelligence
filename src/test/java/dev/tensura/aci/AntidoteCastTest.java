package dev.tensura.aci;

public final class AntidoteCastTest {
    public static void main(String[] ignored){
        check(AntidoteCast.bounded(6,2500,120));
        check(AntidoteCast.bounded(16,2500,200));
        check(!AntidoteCast.bounded(0,2500,120));
        check(!AntidoteCast.bounded(16.01,2500,120));
        check(!AntidoteCast.bounded(6,0,120));
        check(!AntidoteCast.bounded(6,Double.NaN,120));
        check(!AntidoteCast.bounded(6,2500,0));
        check(!AntidoteCast.bounded(6,2500,201));
        System.out.println("AntidoteCastTest: 8 assertions passed");
    }
    private static void check(boolean value){if(!value)throw new AssertionError();}
}
