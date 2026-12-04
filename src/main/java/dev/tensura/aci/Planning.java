package dev.tensura.aci;
import java.util.EnumMap;
/** Independent bounded role lanes, evaluated on the server thread. Not concurrent world access. */
final class Planning<T> {
    private record Rated<T>(T value,double score){}
    private final EnumMap<AciApi.Role,Rated<T>> lanes=new EnumMap<>(AciApi.Role.class);
    void offer(AciApi.Role role,T value,double score){if(!Double.isFinite(score)||value==null)return;var old=lanes.get(role);if(old==null||score>old.score)lanes.put(role,new Rated<>(value,score));}
    T choose(double health){var heal=lanes.get(AciApi.Role.HEAL);if(Double.isFinite(health)&&health<.30&&heal!=null)return heal.value;Rated<T> best=null;for(var r:lanes.values())if(best==null||r.score>best.score)best=r;return best==null?null:best.value;}
    static boolean enabled(boolean config,Policy.Profile profile,boolean boss){return config&&profile==Policy.Profile.MANAS&&!boss;}
}
