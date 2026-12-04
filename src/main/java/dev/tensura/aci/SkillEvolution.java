package dev.tensura.aci;
import io.github.manasmods.manascore.skill.impl.SkillStorage;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Mob;
import java.util.*;
/** No built-in player-only evolution bypass. Addon adapters own native costs, conditions and atomicity. */
final class SkillEvolution {
    private record Route(ResourceLocation source,ResourceLocation target,AciApi.EvolutionAdapter adapter){}
    private static final List<Route> ROUTES=new ArrayList<>();
    static synchronized boolean register(ResourceLocation source,ResourceLocation target,AciApi.EvolutionAdapter adapter){Objects.requireNonNull(source);Objects.requireNonNull(target);Objects.requireNonNull(adapter);if(source.equals(target)||ROUTES.size()>=128||ROUTES.stream().anyMatch(r->r.source.equals(source)&&r.target.equals(target)))return false;return ROUTES.add(new Route(source,target,adapter));}
    static synchronized List<Route> snapshot(){return List.copyOf(ROUTES);}
    static boolean gate(boolean enabled,boolean mastered,boolean temporary,boolean hasTarget,boolean held){return enabled&&mastered&&!temporary&&!hasTarget&&!held;}
    static boolean attempt(Mob e,SkillStorage storage){if(!Settings.skillEvolution||!storage.getHeldSkills().isEmpty())return false;for(Route r:snapshot()){var i=storage.getSkill(r.source).orElse(null);if(i==null||!gate(true,i.isMastered(e),i.isTemporarySkill(),storage.getSkill(r.target).isPresent(),!storage.getHeldSkills().isEmpty()))continue;if(!r.adapter.eligible(e,i,r.target))continue;if(storage.getSkill(r.source).orElse(null)!=i||storage.getSkill(r.target).isPresent()||!storage.getHeldSkills().isEmpty())return false;return r.adapter.evolve(e,i,r.target);}return false;}
}
