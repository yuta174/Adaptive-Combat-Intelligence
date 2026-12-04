package dev.tensura.aci;
import java.util.EnumMap;
/** Per-mob transient, bounded skill-role preferences based on native outcomes, never stats. */
final class Specialization {
    private final EnumMap<AciApi.Role,Integer> scores=new EnumMap<>(AciApi.Role.class);
    void observe(AciApi.Role role,boolean effective){if(role!=AciApi.Role.DAMAGE&&role!=AciApi.Role.CONTROL)return;scores.put(role,Math.clamp(scores.getOrDefault(role,0)+(effective?1:-1),-8,8));}
    double bonus(boolean enabled,AciApi.Role role,Policy.Profile profile){if(!enabled||profile==Policy.Profile.INSTINCTIVE)return 0;return scores.getOrDefault(role,0)*.75;}
}
