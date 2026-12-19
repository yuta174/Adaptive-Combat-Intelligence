package dev.tensura.aci;
public final class SpatialRecoveryTest {
    static int checks;
    static void check(boolean ok){if(!ok)throw new AssertionError(checks);checks++;}
    public static void main(String[] args){
        double quote=RecoveryBudget.required(100,100,2.75f,10,5);
        check(quote==27);
        check(RecoveryBudget.affordable(quote,27));
        check(!RecoveryBudget.affordable(quote,26.99));
        check(!RecoveryBudget.affordable(quote,Double.POSITIVE_INFINITY));
        for(double points:new double[]{99,-1,Double.NaN,Double.POSITIVE_INFINITY})
            check(!Double.isFinite(RecoveryBudget.required(points,100,1,10,5)));
        for(float wound:new float[]{0,-1,Float.NaN,Float.POSITIVE_INFINITY,Float.MAX_VALUE,.01f})
            check(!Double.isFinite(RecoveryBudget.required(100,100,wound,10,5)));
        for(double unit:new double[]{0,-1,Double.NaN,Double.POSITIVE_INFINITY})
            check(!Double.isFinite(RecoveryBudget.required(100,100,1,unit,5)));
        check(!Double.isFinite(RecoveryBudget.required(100,100,1,10,0)));
        System.out.println(checks+" recovery gate checks passed");
    }
}
