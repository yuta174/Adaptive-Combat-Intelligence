package net.minecraft.nbt;
public class CompoundTag implements Tag {
 private final java.util.Map<String,Object> values=new java.util.HashMap<>();
 public void remove(String k){values.remove(k);}
 public void putString(String k,String v){values.put(k,v);} public String getString(String k){return values.get(k) instanceof String s?s:"";}
 public CompoundTag getCompound(String k){return values.get(k) instanceof CompoundTag c?c:new CompoundTag();}
 public java.util.Set<String> getAllKeys(){return values.keySet();} public boolean contains(String k){return values.containsKey(k);}
 public int getInt(String k){return values.get(k) instanceof Number n?n.intValue():0;} public void putInt(String k,int n){values.put(k,n);}
 public boolean getBoolean(String k){return getInt(k)!=0;} public Tag put(String k,Tag t){Object old=values.put(k,t);return old instanceof Tag tag?tag:null;}
}
