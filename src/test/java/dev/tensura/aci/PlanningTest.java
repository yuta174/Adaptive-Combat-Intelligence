package dev.tensura.aci;
import static dev.tensura.aci.AciApi.Role.*;
import static dev.tensura.aci.Policy.Profile.*;
final class PlanningTest {
    static int n; static void check(boolean b){if(!b)throw new AssertionError("Planning test "+(n+1));n++;}
    public static void main(String[] args){
        var p=new Planning<String>();check(p.choose(1)==null);p.offer(DAMAGE,"weak",5);p.offer(DAMAGE,"strong",100);p.offer(DAMAGE,"less",30);check(p.choose(1).equals("strong"));p.offer(HEAL,"heal",20);check(p.choose(.2).equals("heal"));check(p.choose(.5).equals("strong"));p.offer(BUFF,"bad",Double.NaN);p.offer(CONTROL,null,10000);check(p.choose(1).equals("strong"));check(Planning.enabled(true,MANAS,false));check(!Planning.enabled(true,ANALYTICAL,false));check(!Planning.enabled(true,MANAS,true));check(!Planning.enabled(false,MANAS,false));
        var s=new Specialization();check(s.bonus(true,DAMAGE,MANAS)==0);for(int i=0;i<100;i++)s.observe(DAMAGE,true);check(s.bonus(true,DAMAGE,MANAS)==6);check(s.bonus(true,CONTROL,MANAS)==0);check(s.bonus(false,DAMAGE,MANAS)==0);check(s.bonus(true,DAMAGE,INSTINCTIVE)==0);for(int i=0;i<100;i++)s.observe(DAMAGE,false);check(s.bonus(true,DAMAGE,MANAS)==-6);s.observe(DAMAGE,true);check(s.bonus(true,DAMAGE,MANAS)==-5.25);s.observe(HEAL,true);check(s.bonus(true,HEAL,MANAS)==0);
        check(SkillEvolution.gate(true,true,false,false,false));check(!SkillEvolution.gate(false,true,false,false,false));check(!SkillEvolution.gate(true,false,false,false,false));check(!SkillEvolution.gate(true,true,true,false,false));check(!SkillEvolution.gate(true,true,false,true,false));check(!SkillEvolution.gate(true,true,false,false,true));
        check(UltimateAdapters.barrierEmpty(0));check(UltimateAdapters.barrierEmpty(-1));check(!UltimateAdapters.barrierEmpty(1));check(!UltimateAdapters.barrierEmpty(Double.NaN));check(!UltimateAdapters.barrierEmpty(Double.NEGATIVE_INFINITY));
        System.out.println("Planning, specialization and evolution gate assertions passed: "+n);
    }
}
