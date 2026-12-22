package dev.tensura.aci;

import java.util.Set;

/** Only geometry with a dedicated release/impact policy is admissible. */
enum MakerShape {
    BOW, CANNON, FLOOR, GEYSER, GRAPPLING_HOOK, HAMMER, LANCE, PRISON,
    RAMPART, SAUCER, SHIELD, TWIN_BLADES, UNLIMITED;

    private static final Set<String> ELEMENTS=Set.of("blood","crystal","gold","ice","sand","shadow","steel","wood");
    static MakerShape resolve(String path,String nativeId,String implementation) {
        if(path==null || !path.equals(nativeId))return null;
        int split=path.indexOf("_make_");
        if(split<=0 || !ELEMENTS.contains(path.substring(0,split)))return null;
        String form=path.substring(split+6);
        MakerShape shape=switch(form){
            case "bow" -> BOW;
            case "cannon" -> CANNON;
            case "floor" -> FLOOR;
            case "geyser" -> GEYSER;
            case "grappling_hook" -> GRAPPLING_HOOK;
            case "hammer" -> HAMMER;
            case "lance" -> LANCE;
            case "prison" -> PRISON;
            case "rampart" -> RAMPART;
            case "saucer" -> SAUCER;
            case "shield" -> SHIELD;
            case "twin_blades" -> TWIN_BLADES;
            case "unlimited" -> UNLIMITED;
            default -> null;
        };
        if(shape==null)return null;
        String suffix=switch(shape){
            case CANNON,FLOOR,HAMMER,LANCE,SHIELD -> Character.toUpperCase(form.charAt(0))+form.substring(1);
            default -> "Technique";
        };
        return ("com.github.hvnbael.trnightmare.ability.magic.maker.Make"+suffix).equals(implementation)?shape:null;
    }
    static boolean validMultiplier(float value){return Float.isFinite(value) && value>0;}
}
