package dev.tensura.aci;
import java.util.UUID;
import static dev.tensura.aci.AciApi.Role.*;
final class TeamPolicyTest {
    static int n;static void check(boolean x){if(!x)throw new AssertionError("team test "+(n+1));n++;}
    static UUID id(int i){return new UUID(0,i);}
    public static void main(String[] args){
        var b=new Coordination();var owner=id(1);var target=id(2);var caster=id(3);var ally=id(4);var other=id(5);
        check(b.penalty(owner,target,HEAL,ally,0,false)==0);
        b.reserve(owner,target,HEAL,caster,0,50);
        check(b.penalty(owner,target,HEAL,ally,1,false)==55);
        check(b.penalty(owner,target,HEAL,caster,1,false)==0);
        check(b.penalty(owner,target,HEAL,ally,1,true)==0);
        check(b.penalty(other,target,HEAL,ally,1,false)==0);
        check(b.penalty(owner,other,HEAL,ally,1,false)==0);
        check(b.penalty(owner,target,DAMAGE,ally,1,false)==0);
        b.reserve(owner,target,HEAL,ally,2,240);
        check(b.penalty(owner,target,HEAL,ally,3,false)==55);
        b.release(owner,target,HEAL,ally);check(b.penalty(owner,target,HEAL,ally,4,false)==55);
        check(b.penalty(owner,target,HEAL,ally,50,false)==0);
        b.reserve(owner,target,CONTROL,caster,50,20);check(b.penalty(owner,target,CONTROL,ally,51,false)==28);
        b.release(owner,target,CONTROL,caster);check(b.penalty(owner,target,CONTROL,ally,52,false)==0);
        b.reserve(null,target,HEAL,caster,52,100);check(b.size()==0);
        b.reserve(owner,target,DAMAGE,caster,52,100);check(b.size()==0);
        for(int j=100;j<1000;j++)b.reserve(owner,id(j),HEAL,caster,0,100);check(b.size()==256);
        check(b.penalty(owner,id(100),HEAL,ally,1,false)==0);check(b.penalty(owner,id(999),HEAL,ally,1,false)==55);
        b.reserve(owner,target,HEAL,caster,0,1000);check(b.penalty(owner,target,HEAL,ally,240,false)==0);
        var heals = new Coordination();
        var first = heals.reserveHealing(owner, caster, 100, 70);
        check(first != null);
        check(heals.healingReserved(owner, ally, 101, false));
        check(!heals.healingReserved(owner, ally, 101, true));
        check(heals.reserveHealing(owner, ally, 101, 70) == null);
        first.release();
        check(!heals.healingReserved(owner, ally, 102, false));
        var second = heals.reserveHealing(owner, ally, 102, 70);
        first.release();
        check(second != null && heals.healingReserved(owner, caster, 103, false));
        check(!heals.healingReserved(owner, caster, 172, false));
        var p=Policy.Profile.TACTICAL;check(ComboPolicy.bonus(true,p,DAMAGE,true,false,true,true)==17);
        check(ComboPolicy.bonus(false,p,DAMAGE,true,false,true,true)==0);
        check(ComboPolicy.bonus(true,p,DAMAGE,true,true,true,true)==0);
        check(ComboPolicy.bonus(true,p,DAMAGE,true,false,true,false)==0);
        check(ComboPolicy.bonus(true,p,HEAL,true,false,true,true)==0);
        check(ComboPolicy.bonus(true,Policy.Profile.ANALYTICAL,DAMAGE,true,false,true,true)>17);
        check(ComboPolicy.bonus(true,Policy.Profile.INSTINCTIVE,DAMAGE,true,false,true,true)<17);
        check(BossPolicy.allowed(true,true,true,false,false));
        check(!BossPolicy.allowed(false,true,true,false,false));check(!BossPolicy.allowed(true,false,true,false,false));
        check(!BossPolicy.allowed(true,true,false,false,false));check(!BossPolicy.allowed(true,true,true,true,false));
        check(!BossPolicy.allowed(true,true,true,false,true));check(!BossPolicy.roleAllowed(BUFF));check(BossPolicy.roleAllowed(HEAL));
        System.out.println("Team, combo and boss policy assertions passed: "+n);
    }
}
