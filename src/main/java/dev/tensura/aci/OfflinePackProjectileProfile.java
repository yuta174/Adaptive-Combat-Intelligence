package dev.tensura.aci;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HashMap;
import java.util.HexFormat;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLPaths;

/** Exact, private pack fingerprint; each allowed skill lane is checked separately. */
final class OfflinePackProjectileProfile {
    private static final class Installed { static final boolean MATCH=read(); }
    static boolean matches(){return Installed.MATCH;}
    static void preflight(net.neoforged.neoforge.event.server.ServerStartingEvent ignored){
        if (!Settings.verifiedDefaults || !ScopedFields.baseVersion()
                || !ModList.get().isLoaded("tensura_better_subs") || !ModList.get().isLoaded("trnightmare")) return;
        System.getLogger("TensuraACI").log(System.Logger.Level.INFO,
            "Exact .250 compatibility profile matched: "+matches());
    }
    private static boolean read(){return matchesManifest("/aci/profiles/skeleton-250.sha256",68);}
    static boolean matchesManifest(String resource,int expectedCount){
        var list=ModList.get();
        if(!ScopedFields.baseVersion()||list.getMods().stream().noneMatch(m->m.getModId().equals("neoforge")
            &&m.getVersion().toString().equals("21.1.250")))return false;
        var mods=FMLPaths.GAMEDIR.get().resolve("mods");
        try(var manifest=OfflinePackProjectileProfile.class.getResourceAsStream(resource)){
            if(manifest==null)return false;
            var hashes=new HashMap<String,String>();
            try(var reader=new BufferedReader(new InputStreamReader(manifest,StandardCharsets.UTF_8))){
                for(String line;(line=reader.readLine())!=null;){
                    var pair=line.split("  ",2);
                    if(pair.length!=2||!pair[0].matches("[a-f0-9]{64}")||hashes.putIfAbsent(pair[1],pair[0])!=null)return false;
                }
            }
            if(hashes.size()!=expectedCount)return false;
            Path own=list.getModFileById("tensura_aci").getFile().getFilePath();
            try(var paths=Files.list(mods)){
                var received=paths.filter(p->p.getFileName().toString().endsWith(".jar")).toList();
                if(received.size()!=hashes.size()+1)return false;
                for(var p:received){
                    if(Files.isSameFile(p,own))continue;
                    // Compare exact UTF-8 filenames without packaging a plaintext inventory.
                    var key=MessageDigest.getInstance("SHA-256").digest(p.getFileName().toString().getBytes(StandardCharsets.UTF_8));
                    var expected=hashes.remove(HexFormat.of().formatHex(key));
                    if(expected==null||!Files.isRegularFile(p))return false;
                    var digest=MessageDigest.getInstance("SHA-256");
                    byte[] bytes=new byte[8192];
                    try(var source=Files.newInputStream(p)){
                        for(int n;(n=source.read(bytes))!=-1;)digest.update(bytes,0,n);
                    }
                    if(!expected.equals(HexFormat.of().formatHex(digest.digest())))return false;
                }
            }
            return hashes.isEmpty();
        }catch(java.io.IOException|java.security.GeneralSecurityException|RuntimeException|LinkageError e){return false;}
    }
    private OfflinePackProjectileProfile(){}
}
