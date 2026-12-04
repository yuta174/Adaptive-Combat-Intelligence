package dev.tensura.aci;
import static dev.tensura.aci.AciApi.Role.*;
import static dev.tensura.aci.Policy.Profile.*;
final class TacticalPolicyTest {
    static int n; static void check(boolean b){if(!b)throw new AssertionError("Tactical test "+(n+1));n++;}
    public static void main(String[] args){
        check(TacticalPolicy.raceProfile(true,"trnightmare:manas",INSTINCTIVE)==MANAS);
        check(TacticalPolicy.raceProfile(false,"trnightmare:manas",ANALYTICAL)==ANALYTICAL);
        check(TacticalPolicy.raceProfile(true,"trnightmare:body_double",TACTICAL)==TACTICAL);
        check(TacticalPolicy.raceProfile(true,null,INSTINCTIVE)==INSTINCTIVE);
        check(Policy.update(0,true,MANAS)>Policy.update(0,true,ANALYTICAL));
        check(Policy.update(0,false,MANAS)<Policy.update(0,false,ANALYTICAL));
        check(ComboPolicy.bonus(true,MANAS,DAMAGE,true,false,true,true)>ComboPolicy.bonus(true,ANALYTICAL,DAMAGE,true,false,true,true));
        check(TacticalPolicy.healthLoss(1,.5)==.5);
        check(TacticalPolicy.healthLoss(.5,1)==0);
        check(TacticalPolicy.healthLoss(Double.NaN,.5)==0);
        check(TacticalPolicy.healthLoss(5,-2)==1);
        check(TacticalPolicy.defenseBonus(false,HEAL,true,.2,.5,MANAS)==0);
        check(TacticalPolicy.defenseBonus(true,HEAL,true,1,0,MANAS)==0);
        check(TacticalPolicy.defenseBonus(true,HEAL,true,.2,.5,MANAS)>0);
        check(TacticalPolicy.defenseBonus(true,HEAL,true,.2,.5,MANAS)>TacticalPolicy.defenseBonus(true,HEAL,true,.2,.5,INSTINCTIVE));
        check(TacticalPolicy.defenseBonus(true,BUFF,false,.2,.5,MANAS)==0);
        check(TacticalPolicy.defenseBonus(true,BUFF,true,.2,.5,MANAS)>0);
        check(TacticalPolicy.defenseBonus(true,DAMAGE,true,.2,.5,MANAS)==0);
        check(TacticalPolicy.defenseBonus(true,CONTROL,false,.2,.5,MANAS)>0);
        check(TacticalPolicy.defenseBonus(true,HEAL,true,Double.NaN,.5,MANAS)==0);
        check(TacticalPolicy.canApproach(true,true,false,true,true,true,false,MANAS,.9,12));
        check(!TacticalPolicy.canApproach(false,true,false,true,true,true,false,MANAS,.9,12));
        check(!TacticalPolicy.canApproach(true,false,false,true,true,true,false,MANAS,.9,12));
        check(!TacticalPolicy.canApproach(true,true,true,true,true,true,false,MANAS,.9,12));
        check(!TacticalPolicy.canApproach(true,true,false,false,true,true,false,MANAS,.9,12));
        check(!TacticalPolicy.canApproach(true,true,false,true,false,true,false,MANAS,.9,12));
        check(!TacticalPolicy.canApproach(true,true,false,true,true,false,false,MANAS,.9,12));
        check(!TacticalPolicy.canApproach(true,true,false,true,true,true,true,MANAS,.9,12));
        check(!TacticalPolicy.canApproach(true,true,false,true,true,true,false,INSTINCTIVE,.9,12));
        check(!TacticalPolicy.canApproach(true,true,false,true,true,true,false,MANAS,.64,12));
        check(!TacticalPolicy.canApproach(true,true,false,true,true,true,false,MANAS,.9,25));
        check(!TacticalPolicy.canApproach(true,true,false,true,true,true,false,MANAS,.9,4));
        check(!TacticalPolicy.canApproach(true,true,false,true,true,true,false,MANAS,.9,Double.NaN));
        check(TacticalPolicy.affordable(0,0,0,0));
        check(TacticalPolicy.affordable(100,50,100,50));
        check(!TacticalPolicy.affordable(101,50,100,50));
        check(!TacticalPolicy.affordable(100,51,100,50));
        check(!TacticalPolicy.affordable(-1,0,100,50));
        check(!TacticalPolicy.affordable(Double.POSITIVE_INFINITY,0,100,50));
        check(!TacticalPolicy.affordable(1,0,Double.NaN,50));
        System.out.println("Tactical and resource policy assertions passed: "+n);
    }
}
