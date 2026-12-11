package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import java.io.IOException;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.util.Collection;
import java.util.HexFormat;
import java.util.List;
import java.util.Set;
import java.util.TreeMap;
import java.util.HashSet;
import java.util.function.Predicate;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.neoforged.fml.ModList;

/** Operator-only pilot. Uses public discovery callbacks, never enrollment or cast callbacks. */
final class NightmareDiscovery {
    private static final String UTILS_DIGEST = "1355bcb85cf7d74994910ab507ead0f87e97975f4146bd0231f06b1cef743b85";
    private static final String NIGHTMARE_DIGEST = "46b7164fdbbc01e3261d85f8fd967133ae0f9ac3aa4bb1e479c797ae85db0fd0";
    private static final int MAX_CANDIDATES = 8192;
    private static final String ADAPTER_API = "dev.shadowako.nightmareutils.api.MobSkillAdapter";
    private static final String DISCOVERY_IMPL =
        "dev.shadowako.nightmareutils.integration.ReflectiveManascoreMobSkillAdapter";
    private static LoadResult cached;

    record Report(String status, List<Row> learned, int shared, int providerOnly) {}
    record Row(ResourceLocation id, boolean inProvider, AbilityCoverage.Row coverage) {}
    private record Bindings(java.lang.reflect.Constructor<?> create, Method discover, Method forget) {}
    private record LoadResult(String status, Bindings bindings) {}

    static Report report(Mob mob) {
        if (mob.level().isClientSide() || !mob.isAlive()) {
            return new Report("a live server mob is required", List.of(), 0, 0);
        }
        var api = load();
        if (api.bindings() == null) return new Report(api.status(), List.of(), 0, 0);

        var storage = SkillAPI.getSkillsFrom(mob);
        if (storage == null) return new Report("no ManasCore skill storage", List.of(), 0, 0);
        var instances = new TreeMap<ResourceLocation, ManasSkillInstance>(java.util.Comparator.comparing(ResourceLocation::toString));
        for (var skill : storage.getLearnedSkills()) {
            var id = skill.getSkillId();
            if (id != null) instances.putIfAbsent(id, skill);
        }
        Set<ResourceLocation> candidates;
        try {
            candidates = discover(api.bindings(), mob);
        } catch (ReflectiveOperationException | LinkageError | RuntimeException unavailable) {
            System.getLogger("TensuraACI").log(System.Logger.Level.WARNING,
                "NightmareUtils discovery pilot failed; did not report partial coverage", unavailable);
            return new Report("public discovery failed; no comparison available", List.of(), 0, 0);
        }
        int shared = (int) candidates.stream().filter(instances::containsKey).count();
        var rows = instances.entrySet().stream().limit(64).map(entry ->
            new Row(entry.getKey(), candidates.contains(entry.getKey()), AbilityCoverage.of(entry.getValue())))
            .toList();
        return new Report("audit only; learned total " + instances.size() + ", provider candidates "
            + candidates.size() + ", cast ownership unverified", rows, shared, candidates.size() - shared);
    }

    private static Set<ResourceLocation> discover(Bindings api, Mob mob) throws ReflectiveOperationException {
        // A fresh adapter is isolated from any stock registration or cache.
        Predicate<LivingEntity> actorOnly = caster -> caster == mob;
        Predicate<ResourceLocation> include = id -> id != null;
        var adapter = api.create().newInstance(actorOnly, include);
        try {
            var value = api.discover().invoke(adapter, mob);
            if (!(value instanceof Collection<?> output) || output.size() > MAX_CANDIDATES) {
                throw new IllegalStateException("unexpected NightmareUtils discovery result");
            }
            var ids = new HashSet<ResourceLocation>();
            int inspected = 0;
            for (var candidate : output) {
                if (++inspected > MAX_CANDIDATES || !(candidate instanceof ResourceLocation id)) {
                    throw new IllegalStateException("unexpected NightmareUtils candidate");
                }
                ids.add(id);
            }
            return ids;
        } finally {
            api.forget().invoke(adapter, mob);
        }
    }

    private static synchronized LoadResult load() {
        if (cached != null) return cached;
        try {
            if (!ModList.get().isLoaded("nightmareutils") || !ModList.get().isLoaded("trnightmare")) {
                return cached = disabled("pinned NightmareUtils and TR Nightmare are not both installed");
            }
            if (!hasDigest("nightmareutils", UTILS_DIGEST) || !hasDigest("trnightmare", NIGHTMARE_DIGEST)) {
                return cached = disabled("the installed Nightmare JARs do not match the audited pair");
            }
            var loader = NightmareDiscovery.class.getClassLoader();
            var adapterApi = Class.forName(ADAPTER_API, false, loader);
            var discoveryType = Class.forName(DISCOVERY_IMPL, false, loader);
            var discover = adapterApi.getMethod("knownSkills", LivingEntity.class);
            var forget = adapterApi.getMethod("forget", LivingEntity.class);
            if (!adapterApi.isAssignableFrom(discoveryType)
                    || !Collection.class.isAssignableFrom(discover.getReturnType())
                    || forget.getReturnType() != void.class) {
                return cached = disabled("the public discovery API signatures did not match");
            }
            return cached = new LoadResult("ready",
                new Bindings(discoveryType.getConstructor(Predicate.class, Predicate.class), discover, forget));
        } catch (IOException | java.security.GeneralSecurityException | ReflectiveOperationException
                | LinkageError | RuntimeException unavailable) {
            return cached = disabled("unable to verify the audited Nightmare API: " + unavailable.getClass().getSimpleName());
        }
    }

    private static LoadResult disabled(String reason) {
        return new LoadResult(reason + "; existing ACI adapters unchanged", null);
    }

    static boolean hasDigest(String modId, String expected)
            throws IOException, java.security.GeneralSecurityException {
        var info = ModList.get().getModFileById(modId);
        if (info == null) return false;
        var path = info.getFile().getFilePath();
        if (!Files.isRegularFile(path) || Files.size(path) > 128L * 1024 * 1024) return false;
        var digest = MessageDigest.getInstance("SHA-256");
        try (var input = new java.security.DigestInputStream(Files.newInputStream(path), digest)) {
            input.transferTo(java.io.OutputStream.nullOutputStream());
        }
        return expected.equals(HexFormat.of().formatHex(digest.digest()));
    }

    private NightmareDiscovery() {}
}
