package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.magic.Magic;
import io.github.manasmods.tensura.util.ObjectSelectionHelper;
import java.util.*;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;

/** Trusted mod interoperability only. Built-in profiles keep precedence. No dependencies loaded on demand. */
final class AddonBindings {
    private record Binding(Class<?> type, AciApi.Adapter adapter) {}
    private static final Map<ResourceLocation, NavigableMap<Integer, Binding>> PENDING = new HashMap<>();
    private static volatile Map<ResourceLocation, List<Binding>> published;

    static synchronized boolean register(int apiVersion, String modId, String exactVersion,
            ResourceLocation id, Class<? extends Magic> type, int mode, AciApi.AddonCastFamily family, double range) {
        if (published != null || apiVersion != AciApi.ADDON_BINDING_VERSION || id == null
                || type == null || !Magic.class.isAssignableFrom(type)
                || modId == null || exactVersion == null || exactVersion.isBlank()
                || family == null || mode < 0 || mode > 127 || !Double.isFinite(range) || range <= 0 || range > 64
                || ModList.get().getModContainerById(modId)
                    .filter(mod -> exactVersion.equals(mod.getModInfo().getVersion().toString())).isEmpty()) return false;
        var modes = PENDING.computeIfAbsent(id, key -> new TreeMap<>());
        if (modes.containsKey(mode)) return false;
        boolean heal = family == AciApi.AddonCastFamily.SELF_HEAL;
        var profile = new StandardCast.Profile(heal ? AciApi.Role.HEAL : AciApi.Role.DAMAGE, mode, 60, false, false,
            (caster, skill) -> range,
            (caster, skill, reach) -> heal ? null : ObjectSelectionHelper.getTargetingEntity(caster, reach, false, true),
            (caster, target, skill) -> !heal || caster == target, target -> null);
        modes.put(mode, new Binding(type, profile));
        return true;
    }

    // Provider-owned effect reference. Resolve only after registries are available.
    static synchronized boolean registerStatus(int version,String modId,String exactVersion,
            ResourceLocation id,Class<? extends Magic> type,int mode,AciApi.StatusFamily family,
            double range,ResourceLocation effect,AciApi.NativeModeGuard guard) {
        if (published!=null || version!=AciApi.ADDON_BINDING_VERSION || id==null
                || !id.getNamespace().equals(modId) || type==null || !Magic.class.isAssignableFrom(type)
                || exactVersion==null || exactVersion.isBlank() || guard==null || effect==null || family==null
                || mode<0 || mode>127 || !(range>0 && range<=64)
                || ModList.get().getModContainerById(modId)
                    .filter(mod->exactVersion.equals(mod.getModInfo().getVersion().toString())).isEmpty())return false;
        var modes=PENDING.computeIfAbsent(id,key->new TreeMap<>());
        if (modes.containsKey(mode))return false;
        boolean ward=family==AciApi.StatusFamily.SELF_WARD;
        var profile=new StandardCast.Profile(ward?AciApi.Role.BUFF:AciApi.Role.CONTROL,mode,60,false,ward,
            (caster,skill)->ward?1:range,
            (caster,skill,reach)->ward?null:ObjectSelectionHelper.getTargetingEntity(caster,reach,false,true),
            (caster,target,skill)->{
                if (target==null || (ward ? target!=caster : target!=Combat.currentHostile(caster)))return false;
                var status=net.minecraft.core.registries.BuiltInRegistries.MOB_EFFECT.getHolder(effect).orElse(null);
                if (status==null || target.hasEffect(status))return false;
                try{return guard.permits(caster,target,skill,mode);}
                catch(RuntimeException|LinkageError unavailable){return false;}
            },target->net.minecraft.core.registries.BuiltInRegistries.MOB_EFFECT.getHolder(effect)
                .map(holder->target.hasEffect(holder)).orElse(false));
        modes.put(mode,new Binding(type,profile));
        return true;
    }

    static synchronized void beforeServer(ServerAboutToStartEvent event) {
        if (published != null) return;
        var snapshot = new HashMap<ResourceLocation, List<Binding>>();
        PENDING.forEach((id, modes) -> snapshot.put(id, List.copyOf(modes.values())));
        published = Map.copyOf(snapshot);
        PENDING.clear();
    }

    static List<AciApi.Adapter> adapters(ManasSkillInstance instance) {
        var snapshot = published;
        var id = instance.getSkillId();
        if (!Settings.addonSkillBindings || snapshot == null || id == null) return List.of();
        var bindings = snapshot.get(id);
        if (bindings == null) return List.of();
        var exactClass = instance.getSkill().getClass();
        int count = instance.getModes();
        return bindings.stream().filter(b -> b.type() == exactClass && b.adapter().mode() < count)
            .map(Binding::adapter).toList();
    }

    // Exact provider profile identity matters. Built-ins and third-party overrides
    // cannot inherit the permission of a different profile with the same skill ID.
    static boolean candidate(net.minecraft.world.entity.Mob mob, ManasSkillInstance i) {
        if (!Settings.addonSkillBindings || Settings.legacyNativeAdapters || i.getSkillId()==null
                || i.isTemporarySkill() || i.shouldRemove() || i.isToggled() || !(i.getMastery()>=0)
                || mob.isBaby() || mob.isPassenger() || mob.isVehicle() || mob.isUsingItem()
                || mob.isShiftKeyDown() || mob.isSleeping() || mob.isNoAi()
                || StockCastOwnership.blocksAci(mob) || !Combat.ordinaryMovementMob(mob)
                || adapters(i).isEmpty()) return false;
        var binding=AddonEntities.get(mob);
        if (binding!=null) return Settings.addonEntityBindings && Combat.owner(mob)!=null;
        return VerifiedLanes.registeredFighter(mob,i);
    }

    static boolean allows(net.minecraft.world.entity.Mob mob, ManasSkillInstance i,AciApi.Adapter mode) {
        if (!candidate(mob,i) || adapters(i).stream().noneMatch(a->a==mode)) return false;
        if (mode.role()==AciApi.Role.HEAL) return mob.getHealth()<mob.getMaxHealth()*.75f;
        return (mode.role()==AciApi.Role.DAMAGE || mode.role()==AciApi.Role.CONTROL || mode.role()==AciApi.Role.BUFF)
            && Combat.currentHostile(mob) instanceof net.minecraft.world.entity.Mob foe
            && VerifiedLanes.fieldOpponent(mob,foe);
    }
    private AddonBindings() {}
}
