package dev.tensura.aci;

/** Validate live provider defaults without linking an optional provider type. */
public final class ScopedMultidimensionalConfig {
    private static final ClassValue<java.util.Optional<java.lang.reflect.Field>> CONFIG=new ClassValue<>(){
        @Override protected java.util.Optional<java.lang.reflect.Field> computeValue(Class<?> type){
            try{
                var f=type.getDeclaredField("CONFIG");
                return f.trySetAccessible()?java.util.Optional.of(f):java.util.Optional.empty();
            }catch(ReflectiveOperationException|RuntimeException|LinkageError ex){return java.util.Optional.empty();}
        }
    };
    public static boolean pinned(Object skill){
        var f=CONFIG.get(skill.getClass()).orElse(null);
        if(f==null)return false;
        try{
            var config=f.get(null);if(config==null)return false;
            var k=config.getClass();
            return k.getField("mpCost").getDouble(config)==250D&&k.getField("cooldown").getInt(config)==10
                &&k.getField("pointMultiplier").getDouble(config)==1.5D&&k.getField("barrierEPThreshold").getDouble(config)==.5D
                &&k.getField("barrierNormal").getDouble(config)==1D&&k.getField("barrierMastered").getDouble(config)==1.5D;
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ex){return false;}
    }
    private ScopedMultidimensionalConfig(){}
}
