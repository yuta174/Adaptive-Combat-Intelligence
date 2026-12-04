package dev.tensura.aci;
/** Pure decision policies. No changes to native stats or casting speed. */
final class TacticalPolicy {
    static Policy.Profile raceProfile(boolean enabled,String race,Policy.Profile fallback){return enabled&&"trnightmare:manas".equals(race)?Policy.Profile.MANAS:fallback;}
    static double healthLoss(double previous,double current){return Double.isFinite(previous)&&Double.isFinite(current)?Math.clamp(previous-current,0,1):0;}
    static double defenseBonus(boolean enabled,AciApi.Role role,boolean defensive,double selfHealth,double recentLoss,Policy.Profile profile){
        if(!enabled||!Double.isFinite(selfHealth)||!Double.isFinite(recentLoss))return 0;
        double threat=Math.clamp(recentLoss*3+Math.max(0,.55-selfHealth),0,1);
        double base=role==AciApi.Role.HEAL?30:role==AciApi.Role.BUFF&&defensive?23:role==AciApi.Role.CONTROL?9:0;
        return base*threat*(profile==Policy.Profile.INSTINCTIVE?.6:1);
    }
    static boolean canApproach(boolean enabled,boolean owned,boolean boss,boolean hostile,boolean idleNavigation,boolean candidate,boolean chosen,Policy.Profile profile,double health,double distance){
        return enabled&&owned&&!boss&&hostile&&idleNavigation&&candidate&&!chosen&&profile!=Policy.Profile.INSTINCTIVE&&Double.isFinite(health)&&health>=.65&&Double.isFinite(distance)&&distance>4&&distance<=24;
    }
    static boolean affordable(double mp,double ap,double availableMp,double availableAp){return Double.isFinite(mp)&&Double.isFinite(ap)&&Double.isFinite(availableMp)&&Double.isFinite(availableAp)&&mp>=0&&ap>=0&&mp<=availableMp&&ap<=availableAp;}
}
