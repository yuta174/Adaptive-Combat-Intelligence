package dev.tensura.aci;

import io.github.manasmods.manascore.race.api.*;
import io.github.manasmods.manascore.skill.api.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Read-only equivalent of audited provider registry lookups for genuine NPCs. Does not mutate races or grant skills. */
public final class NightmareNpcRaceLists {
    private record Row(String type,List<ResourceLocation> edges,List<ResourceLocation> innate){}
    private static final Map<ResourceLocation,Row> TABLE=read();
    private static List<ResourceLocation> ids(String s){
        return s.isEmpty()?List.of():Arrays.stream(s.split(",",-1)).map(ResourceLocation::parse).toList();
    }
    private static Map<ResourceLocation,Row> read(){
        try(var in=NightmareNpcRaceLists.class.getResourceAsStream("/aci/profiles/nightmare-npc-pure-lists.tsv")){
            if(in==null)return Map.of();
            var result=new HashMap<ResourceLocation,Row>();
            try(var br=new BufferedReader(new InputStreamReader(in,StandardCharsets.UTF_8))){
                for(String line;(line=br.readLine())!=null;){
                    String[] v=line.split("\\t",-1);if(v.length!=4)return Map.of();
                    if(result.put(ResourceLocation.parse(v[0]),new Row(v[1],ids(v[2]),ids(v[3])))!=null)return Map.of();
                }
            }
            return result.size()==54?Map.copyOf(result):Map.of();
        }catch(IOException|RuntimeException e){return Map.of();}
    }
    private static Row row(Object provider,ManasRaceInstance i,LivingEntity entity){
        if(!Settings.enabled||!(entity instanceof Mob a)||
            (!(Settings.addonBranches&&Settings.nightmareNpcRaceLists)&&!NaturalNpcEvolution.activeFor(a))||
            !(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()||!a.isAlive()||a.isRemoved()||
            Combat.operatorDisabled(a)||ProgressionIntegrity.quarantined(a)||!Combat.ordinaryMovementMob(a)||
            !VerifiedLanes.pinnedCore()||i==null||i.getRace()!=provider||i.getRaceId()==null||
            RaceAPI.getRaceRegistry().get(i.getRaceId())!=provider)return null;
        Row row=TABLE.get(i.getRaceId());
        return row!=null&&provider.getClass().getName().equals(row.type())?row:null;
    }
    public static List<ManasRace> next(Object p,ManasRaceInstance i,LivingEntity e){
        try{
            var r=row(p,i,e);if(r==null||RaceAPI.getRaceFrom(e).getRace().orElse(null)!=i)return null;
            var result=new ArrayList<ManasRace>();
            for(var id:r.edges()){
                if(!RaceAPI.getRaceRegistry().contains(id))continue; // Original wrapper strips missing candidates.
                var race=RaceAPI.getRaceRegistry().get(id);if(race!=null&&id.equals(race.getRegistryName()))result.add(race);
            }
            return List.copyOf(result);
        }catch(RuntimeException|LinkageError unavailable){return null;}
    }
    public static List<ManasSkill> innate(Object p,ManasRaceInstance i,LivingEntity e){
        try{
            var r=row(p,i,e);if(r==null)return null;
            // Manas calls learnIntrinsicSkills on the NEW race instance before assigning it to storage.
            // Require the exact incoming provider+instance pair; a current-storage check here would suppress the real grant.
            var registry=SkillAPI.getSkillRegistry();var result=new ArrayList<ManasSkill>();
            for(var id:r.innate()){
                if(!registry.contains(id))return null;
                var skill=registry.get(id);if(skill==null)return null;
                result.add(skill);
            }
            return List.copyOf(result);
        }catch(RuntimeException|LinkageError unavailable){return null;}
    }
    private NightmareNpcRaceLists(){}
}
