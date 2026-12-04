package dev.tensura.aci;
final class Policy {
    enum Profile { INSTINCTIVE(0.55,0.4), TACTICAL(1,1), ANALYTICAL(1.35,1.5), MANAS(1.65,1.75); final double learning,efficiency; Profile(double l,double e){learning=l;efficiency=e;} }
    /** Unmarked projectiles are always left to the original mod; marked living hits fail closed. */
    static boolean projectileAllowed(boolean marked,boolean casterValid,boolean targetValid,boolean intended,boolean friendly){return !marked||(casterValid&&targetValid&&intended&&!friendly);}
    static double resistancePenalty(double evidence,boolean resistance,boolean nullification){if(!Double.isFinite(evidence)||evidence>=0)return 0;return Math.min(24,-evidence*.45)+(nullification?30:resistance?10:0);}
    static double score(double priority,int castTicks,double experience,double missingHealth){return priority-castTicks*.08+experience+30*Math.clamp(missingHealth,0.0,1.0);}
    static double update(double current,boolean effective){return update(current,effective,Profile.TACTICAL);}
    static double update(double current,boolean effective,Profile profile){return Math.clamp(current+(effective?8:-8)*profile.learning,-36.0,20.0);}
    static double resourcePressure(double mp,double ap,double availableMp,double availableAp){return fraction(mp,availableMp)+fraction(ap,availableAp);}
    private static double fraction(double cost,double available){if(cost==0)return 0;if(!Double.isFinite(cost)||!Double.isFinite(available)||cost<0||available<=0)return 1;return Math.clamp(cost/available,0.0,1.0);}
    static double utility(double priority,int castTicks,double memory,double missingHealth,double pressure,Profile profile,boolean emergency){return score(priority,castTicks,memory,missingHealth)-pressure*25*profile.efficiency*(emergency?.15:1);}
}
