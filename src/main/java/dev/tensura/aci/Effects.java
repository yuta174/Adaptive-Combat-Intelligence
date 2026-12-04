package dev.tensura.aci;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
final class Effects {
    @SuppressWarnings("unchecked") static Holder<MobEffect> resolve(String id) throws ReflectiveOperationException {
        if(id==null)return null;
        String[] s=id.split(":",2);
        if(s[0].equals("vanilla"))return (Holder<MobEffect>)Class.forName("net.minecraft.world.effect.MobEffects").getField(s[1]).get(null);
        Class<?> c=Class.forName("io.github.manasmods.tensura.registry.effect.TensuraMobEffects");
        var f=c.getField(s[1]);return (Holder<MobEffect>)c.getMethod("getReference",f.getType()).invoke(null,f.get(null));
    }
}
