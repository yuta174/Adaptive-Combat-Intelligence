package dev.tensura.aci;

import java.lang.reflect.Method;
import java.util.*;
import net.minecraft.world.entity.LivingEntity;

/** Exact optional owner graph, fail closed if the installed integration is unverified. */
final class NativeOwnership {
    private static final class Stack {
        static final boolean UTILS=net.neoforged.fml.ModList.get().isLoaded("nightmareutils");
        static final Method EFFECTIVE_OWNERS=ownersMethod();
        static final boolean MATCH=(!net.neoforged.fml.ModList.get().isLoaded("trnightmare")||NightmaresSupport.matched())
            &&(!UTILS||EFFECTIVE_OWNERS!=null);
        static Method ownersMethod(){
            if(!UTILS||net.neoforged.fml.ModList.get().getModContainerById("nightmareutils")
                .filter(mod->"0.1.0".equals(mod.getModInfo().getVersion().toString())).isEmpty())return null;
            try{
                return Class.forName("dev.shadowako.nightmareutils.service.ownership.OwnerGraph",false,BlackLightningPress.class.getClassLoader())
                    .getMethod("effectiveOwners",LivingEntity.class);
            }catch(ReflectiveOperationException|LinkageError|RuntimeException failure){return null;}
        }
    }
    static boolean singleOwnerLane(Combat.FieldInput input){
        return singleOwnerLane(input.actor(),input.target(),input.owner());
    }
    static boolean singleOwnerLane(LivingEntity actor,LivingEntity target,UUID owner){
        if(!Stack.UTILS)return true;
        // NightmareUtils appends co-owners without changing Tensura's exposed primary UUID.
        // Use its effective graph while supporting only unowned and single-owner casters.
        var method=Stack.EFFECTIVE_OWNERS;
        if(method==null)return false;
        try{
            if(!(method.invoke(null,actor) instanceof Set<?> actorOwners)
                ||!(method.invoke(null,target) instanceof Set<?> targetOwners))return false;
            return (owner==null?actorOwners.isEmpty():actorOwners.size()==1&&actorOwners.contains(owner))
                &&!actorOwners.contains(target.getUUID())&&!targetOwners.contains(actor.getUUID())
                &&(owner==null||!targetOwners.contains(owner));
        }catch(ReflectiveOperationException|LinkageError|RuntimeException failure){return false;}
    }
    // A lane that promises two unowned mobs must reject even an unrelated owner's
    // target. singleOwnerLane intentionally permits that case for other combat policies.
    static boolean confirmedUnowned(LivingEntity e){
        if(e==null||!Stack.MATCH)return false;
        try{
            var x=io.github.manasmods.tensura.storage.TensuraStorages.getExistenceFrom(e);
            if(x==null||Combat.owner(e)!=null||io.github.manasmods.tensura.util.SubordinateHelper.getSubordinateOwnerUUID(e)!=null
                    ||e instanceof net.minecraft.world.entity.TamableAnimal tame&&tame.isTame())return false;
            if(!Stack.UTILS)return true;
            var method=Stack.EFFECTIVE_OWNERS;
            return method!=null&&method.invoke(null,e) instanceof Set<?> owners&&owners.isEmpty();
        }catch(ReflectiveOperationException|LinkageError|RuntimeException ex){return false;}
    }
    /** A stock tamed clone has its own owner field. A separate existence graph may not override it. */
    static boolean tamedLane(LivingEntity actor,LivingEntity target,UUID tameOwner){
        var method=Stack.EFFECTIVE_OWNERS;
        if(tameOwner==null||method==null)return false;
        try{
            if(!(method.invoke(null,actor) instanceof Set<?> owners)
                ||!owners.isEmpty()&&(owners.size()!=1||!owners.contains(tameOwner)))return false;
            if(target==null)return true;
            if(target.getUUID().equals(tameOwner)||owners.contains(target.getUUID()))return false;
            return method.invoke(null,target) instanceof Set<?> targetOwners
                &&!targetOwners.contains(tameOwner)&&!targetOwners.contains(actor.getUUID());
        }catch(ReflectiveOperationException|LinkageError|RuntimeException failure){return false;}
    }
    static boolean matched(){return Stack.MATCH;}
    private NativeOwnership(){}
}
