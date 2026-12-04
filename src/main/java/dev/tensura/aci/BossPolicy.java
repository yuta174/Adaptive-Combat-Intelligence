package dev.tensura.aci;
import java.util.*;
final class BossPolicy {
    static boolean allowed(boolean enabled,boolean listed,boolean owned,boolean luminous,boolean blocked){return enabled&&listed&&owned&&!luminous&&!blocked;}
    static boolean roleAllowed(AciApi.Role role){return role==AciApi.Role.DAMAGE||role==AciApi.Role.CONTROL||role==AciApi.Role.HEAL;}
}
