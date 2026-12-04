package dev.tensura.aci;
import java.util.UUID;
import java.util.HashMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Mob;
/** Tests storage algorithm with a fake entity and compile-only NBT implementation, not Minecraft. */
public class MemoryTest {
 static int passed;
 static class Fake extends Mob {final CompoundTag tag;Fake(CompoundTag data){tag=data;} @Override public CompoundTag getPersistentData(){return tag;}}
 static void check(boolean ok){if(!ok)throw new AssertionError("memory test "+(passed+1));passed++;}
 public static void main(String[] args){
  Settings.persistentMemory=true;UUID target=new UUID(1,2);UUID other=new UUID(1,3);CompoundTag tag=new CompoundTag();Fake a=new Fake(tag);
  check(CombatMemory.read(a,target,"foo/0")==0);
  CombatMemory.write(a,target,"foo/0",-17.6);check(CombatMemory.read(a,target,"foo/0")==-17.6);
  check(CombatMemory.read(new Fake(tag),target,"foo/0")==-17.6);
  check(CombatMemory.read(a,other,"foo/0")==0);check(CombatMemory.read(a,target,"foo/1")==0);
  String collision=null;for(int i=0;i<10000;i++){String s="collision"+i;if(CombatMemory.slot(CombatMemory.key(target,s))==CombatMemory.slot(CombatMemory.key(target,"foo/0"))){collision=s;break;}}
  check(collision!=null);CombatMemory.write(a,target,collision,10);check(CombatMemory.read(a,target,"foo/0")==-17.6);check(CombatMemory.read(a,target,collision)==10);
  CombatMemory.write(a,target,collision,11);check(CombatMemory.read(a,target,collision)==11);
  var crowded=new java.util.ArrayList<String>();
  for(int i=0;crowded.size()<3;i++){String k="crowd/"+i;if(CombatMemory.slot(CombatMemory.key(target,k))==CombatMemory.slot(CombatMemory.key(target,"foo/0")))crowded.add(k);}
  for(String k:crowded)CombatMemory.write(a,target,k,9);
  check(CombatMemory.read(a,target,"foo/0")==0);
  check(CombatMemory.read(a,target,collision)==11 && CombatMemory.read(a,target,crowded.get(2))==9);
  for(int i=0;i<10000;i++)CombatMemory.write(a,target,"test"+i,5);check(tag.getAllKeys().size()<=128);
  Settings.persistentMemory=false;check(CombatMemory.read(a,target,collision)==0);int size=tag.getAllKeys().size();CombatMemory.write(a,target,"blocked",10);check(tag.getAllKeys().size()==size);
  tag.putString("other_mod_data","keep");
  check(!CombatMemory.saved(a).isEmpty());
  CombatMemory.clear(a);
  check(CombatMemory.saved(a).isEmpty() && "keep".equals(tag.getString("other_mod_data")));
  Settings.persistentMemory=true;
  var encounter=new HashMap<String,Double>();
  check(CombatMemory.record(a,other,encounter,other,"fire/0",true,Policy.Profile.TACTICAL));
  check(encounter.get("fire/0")==8);
  check(CombatMemory.record(a,other,encounter,target,"fire/0",false,Policy.Profile.TACTICAL));
  check(encounter.get("fire/0")==8 && CombatMemory.read(a,other,"fire/0")==8);
  check(CombatMemory.read(a,target,"fire/0")==-8);
  check(CombatMemory.record(a,other,encounter,target,"fire/0",true,Policy.Profile.TACTICAL));
  check(CombatMemory.read(a,target,"fire/0")==0 && encounter.get("fire/0")==8);
  Settings.persistentMemory=false;
  check(!CombatMemory.record(a,other,encounter,target,"fire/0",true,Policy.Profile.TACTICAL));
  check(encounter.get("fire/0")==8);
  check(CombatMemory.record(a,other,encounter,other,"fire/0",false,Policy.Profile.TACTICAL));
  check(encounter.get("fire/0")==0);
  check(!CombatMemory.record(a,other,encounter,null,"fire/0",true,Policy.Profile.TACTICAL));
  System.out.println("Memory assertions passed (stub NBT): "+passed);
 }
}
