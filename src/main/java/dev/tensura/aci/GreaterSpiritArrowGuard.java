package dev.tensura.aci;

import java.lang.reflect.Method;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.phys.Vec3;

/** Only the two exact Nightmare greater spirits with locally audited, non-stock barrier input. */
final class GreaterSpiritArrowGuard {
    private static final String CLASS="com.github.hvnbael.trnightmare.entity.spirit.GreaterElementSpiritEntity";
    private static final ResourceLocation LIGHT=ResourceLocation.parse("trnightmare:greater_light_spirit");
    private static final ResourceLocation DARK=ResourceLocation.parse("trnightmare:greater_dark_spirit");
    private record Phase(Method action,Method age){}
    private static final ClassValue<Optional<Phase>> PHASE=new ClassValue<>(){
        @Override protected Optional<Phase> computeValue(Class<?> c){
            if(!CLASS.equals(c.getName()))return Optional.empty();
            try{
                var action=c.getDeclaredMethod("spiritAction");
                var age=c.getDeclaredMethod("spiritActionAge",float.class);
                return action.getReturnType()==int.class&&age.getReturnType()==float.class
                    ?Optional.of(new Phase(action,age)):Optional.empty();
            } catch(ReflectiveOperationException|RuntimeException|LinkageError invalid){return Optional.empty();}
        }
    };
    private GreaterSpiritArrowGuard(){}
    static boolean identified(Mob a){
        if(!Settings.greaterSpiritBarrier||!CLASS.equals(a.getClass().getName()))return false;
        var id=BuiltInRegistries.ENTITY_TYPE.getKey(a.getType());
        return LIGHT.equals(id)||DARK.equals(id);
    }
    static boolean resting(Mob a){
        if(!identified(a))return false;
        var phase=PHASE.get(a.getClass()).orElse(null);
        if(phase==null)return false;
        try {
            int act=(int)phase.action.invoke(a);
            float age=(float)phase.age.invoke(a,0F);
            if(!Float.isFinite(age)||age<0)return false;
            // Same pinned movement/cast phases as stock acting(). Unknown phases decline.
            return switch(act){
                case 0,1 -> true;
                case 2 -> age>=22;
                case 3 -> age>=(DARK.equals(BuiltInRegistries.ENTITY_TYPE.getKey(a.getType()))?50:30);
                case 4 -> age>=36;
                case 5 -> age>=16;
                default -> false;
            };
        }catch(ReflectiveOperationException|RuntimeException|LinkageError invalid){return false;}
    }
    static boolean pose(Mob a){
        return identified(a)&&!a.isInWaterOrBubble()&&!a.isInLava()&&Math.abs(a.getDeltaMovement().y)<.25
            &&resting(a)&&a.level() instanceof ServerLevel level
            &&footing(level,a.position())!=null;
    }
    static BlockPos footing(ServerLevel l,Vec3 center){
        var top=BlockPos.containing(center.add(0,-.02,0));
        for(int n=0;n<=1;n++){
            var p=top.below(n);
            if(!l.hasChunkAt(p)||!l.getWorldBorder().isWithinBounds(p))return null;
            var s=l.getBlockState(p);
            if(s.isAir())continue;
            // No slab, liquid, partial block or distant floor substitution.
            double gap=center.y-(p.getY()+1);
            return gap>=-.02&&gap<=1.05&&!(s.getBlock() instanceof SlabBlock)
                &&s.getFluidState().isEmpty()&&Block.isShapeFullBlock(s.getCollisionShape(l,p))?p:null;
        }
        return null;
    }
}
