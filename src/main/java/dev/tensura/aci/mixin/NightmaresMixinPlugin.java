package dev.tensura.aci.mixin;

import net.neoforged.fml.loading.LoadingModList;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;
import java.util.List;
import java.util.Set;

public final class NightmaresMixinPlugin implements IMixinConfigPlugin {
    public void onLoad(String mixinPackage){}
    public String getRefMapperConfig(){return null;}
    public boolean shouldApplyMixin(String target,String mixin){
        var list=LoadingModList.get();
        if(mixin.endsWith(".FortunaCoatMixin") || mixin.endsWith(".ExcitationMixin")){
            var fox=list==null?null:list.getModFileById("foxablazeultimate");
            if(fox==null||fox.getMods().stream().noneMatch(i->i.getModId().equals("foxablazeultimate")&&i.getVersion().toString().equals("1.0.6.6")))return false;
            try {
                var path=fox.getFile().getFilePath();
                if(!java.nio.file.Files.isRegularFile(path)||java.nio.file.Files.size(path)>16_000_000)return false;
                var d=java.security.MessageDigest.getInstance("SHA-256");
                try(var in=new java.security.DigestInputStream(java.nio.file.Files.newInputStream(path),d)){
                    in.transferTo(java.io.OutputStream.nullOutputStream());
                }
                return java.util.HexFormat.of().formatHex(d.digest()).equals(
                    "90cab0f9274f804e2e6eafac15dd1521385d317a563a0583661e089d911e5472");
            }catch(java.io.IOException|java.security.GeneralSecurityException|RuntimeException e){return false;}
        }
        var mod=list==null?null:list.getModFileById("trnightmare");
        if(mixin.contains(".NightmaresSteel")||mixin.contains(".NightmaresMiasma")){
            var base=list==null?null:list.getModFileById("tensura");
            if(base==null||base.getMods().stream().noneMatch(i->i.getModId().equals("tensura")
                &&i.getVersion().toString().equals("2.0.1.5")))return false;
        }
        return mod!=null&&mod.getMods().stream().anyMatch(i->i.getModId().equals("trnightmare")
            &&i.getVersion().toString().equals("1.0.6.6-neoforge-1.21.1"));
    }
    public void acceptTargets(Set<String> mine,Set<String> others){}
    public List<String> getMixins(){return null;}
    public void preApply(String name,ClassNode target,String mixin,IMixinInfo info){}
    public void postApply(String name,ClassNode target,String mixin,IMixinInfo info){}
}
