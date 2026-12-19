package dev.tensura.aci;

import com.github.hvnbael.trnightmare.feature.dragonslayer.ArcaneSlayerElement;
import dev.tensura.aci.mixin.SlayerWardStateAccessor;

/** Read-only, conservative: no marked cast while the relevant external cross-hit ward state exists. */
final class SlayerQuietWards {
    private SlayerQuietWards(){}
    static boolean clear(ArcaneSlayerElement element){
        try{
            return switch(element){
                case FIRE_GOD -> SlayerWardStateAccessor.aci$brands().isEmpty();
                case LIGHTNING_GOD -> SlayerWardStateAccessor.aci$conductors().isEmpty();
                default -> true;
            };
        }catch(RuntimeException|LinkageError unavailable){return false;}
    }
}
