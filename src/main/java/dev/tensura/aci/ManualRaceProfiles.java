package dev.tensura.aci;
import io.github.manasmods.manascore.race.api.ManasRace;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.resources.ResourceLocation;

/** Exact additional provider classes qualified for prerequisite-checked race progression, not arbitrary grants. */
final class ManualRaceProfiles {
    private record Rule(String impl,String owner,String digest){}
    private static final Map<ResourceLocation,Rule> RULES=load();
    private static Map<ResourceLocation,Rule> load(){
        try(var in=ManualRaceProfiles.class.getResourceAsStream("/aci/profiles/manual-races.tsv")){
            if(in==null)return Map.of();
            var rows=new HashMap<ResourceLocation,Rule>();
            try(var reader=new BufferedReader(new InputStreamReader(in,StandardCharsets.UTF_8))){
                for(String line;(line=reader.readLine())!=null;){
                    if(line.isBlank()||line.startsWith("#"))continue;
                    String[] v=line.split("\\t",-1);
                    if(v.length!=4||!v[3].matches("[a-f0-9]{64}")||rows.put(ResourceLocation.parse(v[0]),new Rule(v[1],v[2],v[3]))!=null)
                        return Map.of();
                }
            }
            return Map.copyOf(rows);
        }catch(IOException|RuntimeException e){return Map.of();}
    }
    private static final Map<String,Boolean> SHA=new ConcurrentHashMap<>();
    static boolean permits(ManasRace r){
        if(r==null||r.getRegistryName()==null)return false;
        var row=RULES.get(r.getRegistryName());
        return row!=null&&r.getClass().getName().equals(row.impl)&&SHA.computeIfAbsent(row.owner+"/"+row.digest,k->{
            try{return NightmareDiscovery.hasDigest(row.owner,row.digest);}
            catch(Exception|LinkageError e){return false;}
        });
    }
    private ManualRaceProfiles(){}
}
