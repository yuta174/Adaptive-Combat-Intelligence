package dev.tensura.aci;

import io.github.manasmods.manascore.race.api.ManasRace;
import net.minecraft.resources.ResourceLocation;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Only the captured addon classes whose hierarchy reached native DefaultRace. */
final class BranchProfiles {
    private record Rule(String type,String hash) {}
    private static final Map<ResourceLocation,Rule> RULES=read();
    private static final Map<String,Boolean> MATCHES=new java.util.concurrent.ConcurrentHashMap<>();

    private static Map<ResourceLocation,Rule> read(){
        try(var stream=BranchProfiles.class.getResourceAsStream("/aci/profiles/normal-races.tsv")){
            if(stream==null)return Map.of();
            var result=new HashMap<ResourceLocation,Rule>();
            try(var reader=new BufferedReader(new InputStreamReader(stream,StandardCharsets.UTF_8))){
                for(String line;(line=reader.readLine())!=null;){
                    String[] values=line.split("\t",-1);
                    if(values.length!=3||values[2].length()!=64)return Map.of();
                    if(result.put(ResourceLocation.parse(values[0]),new Rule(values[1],values[2]))!=null)return Map.of();
                }
            }
            return Map.copyOf(result);
        }catch(IOException|RuntimeException error){return Map.of();}
    }

    static boolean permits(ManasRace race){return permits(race,Settings.addonBranches);}
    static boolean permits(ManasRace race,boolean allowAddon){
        if(race==null||race.getRegistryName()==null)return false;
        var id=race.getRegistryName();
        if("tensura".equals(id.getNamespace()))
            return race.getClass().getName().startsWith("io.github.manasmods.tensura.race.");
        if(!allowAddon)return false;
        var rule=RULES.get(id);
        if(rule==null||!race.getClass().getName().equals(rule.type()))return false;
        return MATCHES.computeIfAbsent(id.getNamespace()+"/"+rule.hash(),key->{
            try{return NightmareDiscovery.hasDigest(id.getNamespace(),rule.hash());}
            catch(Exception|LinkageError unavailable){return false;}
        });
    }
}
