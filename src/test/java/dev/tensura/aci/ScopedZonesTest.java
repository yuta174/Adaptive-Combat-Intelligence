package dev.tensura.aci;

public final class ScopedZonesTest {
    private static int count;
    private static void check(boolean b){if(!b)throw new AssertionError("Scoped field "+(count+1));count++;}
    public static void main(String[] args){
        check(ScopedFields.shadowBounds(10,200,10,.01f,10,2));
        check(!ScopedFields.shadowBounds(Double.NaN,200,10,.01f,10,2));
        check(!ScopedFields.shadowBounds(25,200,10,.01f,10,2));
        check(!ScopedFields.shadowBounds(10,301,10,.01f,10,2));
        check(!ScopedFields.shadowBounds(10,200,151,.01f,10,2));
        check(!ScopedFields.shadowBounds(10,200,10,Float.NaN,10,2));
        check(!ScopedFields.shadowBounds(10,200,10,.021f,10,2));
        check(!ScopedFields.shadowBounds(10,200,10,.01f,11,2));
        check(!ScopedFields.shadowBounds(10,200,10,.01f,1,2));
        System.out.println("Scoped shadow field policy checks: "+count);
    }
}
