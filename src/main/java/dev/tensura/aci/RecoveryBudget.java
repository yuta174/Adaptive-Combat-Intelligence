package dev.tensura.aci;

final class RecoveryBudget {
    static double required(double points,int threshold,float wound,double unit,int cooldown){
        double cost=wound*unit;
        if(!Double.isFinite(points) || threshold<0 || points<threshold || cooldown<=0 || !(wound>0)
            || !(unit>0) || !(cost>=1 && cost<=Integer.MAX_VALUE))return Double.POSITIVE_INFINITY;
        // Both native callbacks narrow to int. Never perform a debit here.
        return (int)cost;
    }
    static boolean affordable(double cost,double balance){
        return Double.isFinite(balance) && cost>0 && balance>=cost;
    }
    private RecoveryBudget(){}
}
