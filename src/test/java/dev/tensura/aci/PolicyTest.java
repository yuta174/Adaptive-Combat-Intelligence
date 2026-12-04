package dev.tensura.aci;
public final class PolicyTest {
    private static int passed;
    static void check(boolean b){if(!b)throw new AssertionError("test "+(passed+1));passed++;}
    public static void main(String[] args){
        check(Policy.score(50,20,0,0)>Policy.score(50,60,0,0));
        check(Policy.score(50,20,0,.8)>Policy.score(50,20,0,.2));
        check(Policy.score(50,20,-32,0)<Policy.score(40,20,0,0));
        check(Policy.update(0,true)==8);check(Policy.update(0,false)==-8);
        double n=0;for(int i=0;i<1000;i++)n=Policy.update(n,false);check(n==-36);
        for(int i=0;i<1000;i++)n=Policy.update(n,true);check(n==20);
        check(Policy.score(50,0,0,2)==80);check(Policy.score(50,0,0,-2)==50);
        check(Policy.resourcePressure(0,0,0,0)==0);
        check(Policy.resourcePressure(50,0,100,0)==.5);
        check(Policy.resourcePressure(50,25,100,100)==.75);
        check(Policy.resourcePressure(100,0,10,0)==1);
        check(Policy.resourcePressure(1,0,0,0)==1);
        check(Policy.resourcePressure(Double.NaN,0,100,0)==1);
        check(Policy.utility(70,20,0,0,.8,Policy.Profile.ANALYTICAL,false)<Policy.utility(70,20,0,0,.1,Policy.Profile.ANALYTICAL,false));
        check(Policy.utility(70,20,0,.9,.8,Policy.Profile.ANALYTICAL,true)>Policy.utility(70,20,0,.9,.8,Policy.Profile.ANALYTICAL,false));
        check(Policy.utility(70,20,0,0,.8,Policy.Profile.ANALYTICAL,false)<Policy.utility(70,20,0,0,.8,Policy.Profile.INSTINCTIVE,false));
        check(Policy.update(0,false,Policy.Profile.ANALYTICAL)<Policy.update(0,false,Policy.Profile.INSTINCTIVE));
        check(Policy.update(19,true,Policy.Profile.ANALYTICAL)==20);
        check(Policy.update(-35,false,Policy.Profile.ANALYTICAL)==-36);
        check(Policy.projectileAllowed(false,false,false,false,true));
        check(Policy.projectileAllowed(true,true,true,true,false));
        check(!Policy.projectileAllowed(true,false,true,true,false));
        check(!Policy.projectileAllowed(true,true,false,true,false));
        check(!Policy.projectileAllowed(true,true,true,false,false));
        check(!Policy.projectileAllowed(true,true,true,true,true));
        check(Policy.resistancePenalty(0,true,true)==0);
        check(Policy.resistancePenalty(-20,false,false)==9);
        check(Policy.resistancePenalty(-20,true,false)==19);
        check(Policy.resistancePenalty(-20,false,true)==39);
        check(Policy.resistancePenalty(Double.NaN,true,true)==0);
        check(CombatMemory.pack(100)==200);check(CombatMemory.pack(-100)==-360);
        check(CombatMemory.pack(Double.NaN)==0);check(CombatMemory.unpack(1000)==20);
        check(CombatMemory.unpack(-1000)==-36);check(CombatMemory.unpack(CombatMemory.pack(7.3))==7.3);
        var u=java.util.UUID.fromString("00000000-0000-0000-0000-000000000001");
        var v=java.util.UUID.fromString("00000000-0000-0000-0000-000000000002");
        check(!CombatMemory.key(u,"x/0").equals(CombatMemory.key(u,"x/1")));
        check(!CombatMemory.key(u,"x/0").equals(CombatMemory.key(v,"x/0")));
        for(int i=0;i<1000;i++){int slot=CombatMemory.slot(CombatMemory.key(u,"x/"+i));if(slot<0||slot>=64)throw new AssertionError("memory slot");}check(true);
        System.out.println("Policy assertions passed: "+passed);
    }
}
