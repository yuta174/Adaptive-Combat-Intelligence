package dev.tensura.aci;

import java.util.Set;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Mob;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.server.ServerStartingEvent;

/** The independent, exact 68-file historical pack plus one verified Reflection RC7. */
final class CombinedReflectionProfile {
    private static final Set<ResourceLocation> ZOMBIE_LANES=Set.of(
        ResourceLocation.parse("tensura:fire_bolt"),
        ResourceLocation.parse("tensura:water_cutter"),
        ResourceLocation.parse("tensura:healer"));
    private static final String ID="tensura_another", VERSION="0.1.37-rc7-neo250";
    private static final String SHA256="d0437fc48c50abece65172b3c8c1eda0062b8a066949b0f5ced5105c99f99825";
    private static final class Installed {
        static final boolean MATCH=read();
        private static boolean read(){
            var list=ModList.get();
            if(list.getMods().stream().noneMatch(m->ID.equals(m.getModId())&&VERSION.equals(m.getVersion().toString())))return false;
            try{
                // Verify the file associated with the registered mod too, rather
                // than accepting an identically named sidecar not used by FML.
                return NightmareDiscovery.hasDigest(ID,SHA256)
                    &&OfflinePackProjectileProfile.matchesManifest("/aci/profiles/rc7-combined-250.sha256",69);
            }catch(java.io.IOException|java.security.GeneralSecurityException|RuntimeException|LinkageError e){return false;}
        }
    }
    static boolean matches(){return Installed.MATCH;}
    static boolean enablesExactZombieLane(Mob actor,ManasSkillInstance skill){
        var id=skill.getSkillId();
        return Settings.combinedReflection250&&id!=null&&ZOMBIE_LANES.contains(id)
            &&NativeOwnership.confirmedUnowned(actor)&&matches();
    }
    static void preflight(ServerStartingEvent ignored){
        if(!ModList.get().isLoaded(ID)&&!Settings.combinedReflection250)return;
        System.getLogger("TensuraACI").log(System.Logger.Level.INFO,
            "Exact .250 Reflection RC7 profile matched: "+matches()+"; experimentalCombinedReflection250="+Settings.combinedReflection250);
    }
    private CombinedReflectionProfile(){}
}
