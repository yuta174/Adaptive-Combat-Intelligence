package dev.tensura.aci;
/** Soft sequential priorities only; cannot trigger new casts, bypass cooldowns or create damage. */
final class ComboPolicy {
    static double bonus(boolean enabled,Policy.Profile profile,AciApi.Role role,boolean controlled,boolean sleeping,boolean recentBuff,boolean sameOpponent){
        if(!enabled||!sameOpponent||role!=AciApi.Role.DAMAGE)return 0;
        if(sleeping)return 0; // preserve sleep rather than automatically breaking it with a combo
        double base=(controlled?12:0)+(recentBuff?5:0);
        return base*(profile==Policy.Profile.INSTINCTIVE?.5:profile==Policy.Profile.MANAS?1.45:profile==Policy.Profile.ANALYTICAL?1.25:1);
    }
}
