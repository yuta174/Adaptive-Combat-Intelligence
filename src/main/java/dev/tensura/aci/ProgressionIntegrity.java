package dev.tensura.aci;

import dev.tensura.aci.mixin.TamableOwnershipAccessor;
import io.github.manasmods.manascore.race.api.*;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.entity.template.TensuraTamableEntity;
import io.github.manasmods.tensura.entity.template.subclass.ISubordinate;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.storage.ep.IExistence;
import java.lang.reflect.Method;
import net.neoforged.fml.ModList;
import java.util.*;
import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.item.ItemStack;

/** Fail-closed guard for stock, in-place progression. Never rewrites native state. */
final class ProgressionIntegrity {
    private static final String QUARANTINE="tensura_aci_progression_quarantined_v1";
    private static final Set<Mob> ACTIVE=Collections.newSetFromMap(new IdentityHashMap<>());
    private static final System.Logger LOG=System.getLogger("TensuraACI");
    private record Custody(UUID ownable, UUID permanent, UUID temporary, UUID reportedOwner, UUID summoner,
        boolean tamable, boolean tamed, boolean reportedTame, boolean orderedToSit, boolean sitting,
        Commands commands, String name, String customName,
        boolean shown, Set<UUID> neutralTargets, int bodyState, AddonOwners addon) {
        Custody withBody(int value){
            return new Custody(ownable,permanent,temporary,reportedOwner,summoner,tamable,tamed,reportedTame,
                orderedToSit,sitting,commands,name,customName,shown,neutralTargets,value,addon);
        }
        boolean consistent(){
            if(temporary!=null||summoner!=null||!addon.temporary().isEmpty()||tamable&&tamed!=(ownable!=null))return false;
            var all=new HashSet<UUID>(addon.permanent());
            if(ownable!=null)all.add(ownable);
            if(permanent!=null)all.add(permanent);
            if(reportedOwner!=null)all.add(reportedOwner);
            return all.size()<=1;
        }
        UUID owner(){return ownable!=null?ownable:permanent!=null?permanent:addon.permanent().stream().findFirst().orElse(null);}
    }
    private record AddonOwners(List<UUID> permanent,List<UUID> temporary,UUID lineage){}
    /** A second permanent owner can be invisible behind the same native primary UUID. */
    private static final class OwnershipExtension {
        static final boolean INSTALLED=ModList.get().isLoaded("nightmareutils");
        static final Method[] METHODS=resolve();
        static Method[] resolve(){
            if(!INSTALLED||!StockCastOwnership.pinnedPair())return null;
            try{
                var api=Class.forName("dev.shadowako.nightmareutils.api.ownership.MultiOwnerExistenceAccess",false,
                    ProgressionIntegrity.class.getClassLoader());
                return new Method[]{api.getMethod("nightmareutils$getPermanentOwners"),
                    api.getMethod("nightmareutils$getTemporaryOwners"),api.getMethod("nightmareutils$lineageId")};
            }catch(ReflectiveOperationException|RuntimeException|LinkageError error){return null;}
        }
        static AddonOwners capture(IExistence nativeData){
            if(!INSTALLED)return new AddonOwners(List.of(),List.of(),null);
            if(METHODS==null||!METHODS[0].getDeclaringClass().isInstance(nativeData))return null;
            try{
                var p=uuidList(METHODS[0].invoke(nativeData));var t=uuidList(METHODS[1].invoke(nativeData));
                var lineage=METHODS[2].invoke(nativeData);
                return p==null||t==null||lineage!=null&&!(lineage instanceof UUID)?null:new AddonOwners(p,t,(UUID)lineage);
            }catch(ReflectiveOperationException|RuntimeException|LinkageError error){return null;}
        }
        static List<UUID> uuidList(Object value){
            if(!(value instanceof List<?> list))return null;
            var ids=new ArrayList<UUID>(list.size());
            for(var x:list){if(!(x instanceof UUID id))return null;ids.add(id);}
            return List.copyOf(ids);
        }
    }
    private record Commands(int command, int behaviour, boolean wandering, BlockPos wanderPos){}
    private record KnownSkill(ManasSkill skill, double mastery, boolean toggled, boolean temporary,
                              int modes, List<Integer> cooldowns){}
    private record Memory(Object value,long ttl){}
    static final class Snapshot {
        final Custody custody;
        final Map<ResourceLocation,KnownSkill> known;
        final Map<EquipmentSlot,ItemStack> gear;
        final Map<MemoryModuleType<?>,Memory> memories;
        Snapshot(Custody custody,Map<ResourceLocation,KnownSkill> known,Map<EquipmentSlot,ItemStack> gear,
                 Map<MemoryModuleType<?>,Memory> memories){this.custody=custody;this.known=known;this.gear=gear;this.memories=memories;}
        UUID owner(){return custody.owner();}
        boolean matches(Snapshot later, boolean allowNewSkills){
            return matches(later,allowNewSkills,custody.bodyState());
        }
        boolean matches(Snapshot later, boolean allowNewSkills,int expectedBody){
            if(later==null||!custody.withBody(expectedBody).equals(later.custody)||!memories.equals(later.memories)
                    ||!allowNewSkills&&known.size()!=later.known.size()||!later.known.entrySet().containsAll(known.entrySet()))return false;
            return gear.entrySet().stream().allMatch(e->ItemStack.matches(e.getValue(),later.gear.get(e.getKey())));
        }
    }
    private ProgressionIntegrity(){}
    static boolean quarantined(Mob a){return a.getPersistentData().getBoolean(QUARANTINE);}

    private static boolean ready(Mob a,Races races){
        if(quarantined(a)||!(a.level() instanceof ServerLevel server)||!server.getServer().isSameThread()
                ||!a.isAlive()||a.isRemoved()||server.getEntity(a.getUUID())!=a||races==null||RaceAPI.getRaceFrom(a)!=races
                ||races.hasHeldAbility()||Combat.progressionBusy(a))return false;
        var skills=SkillAPI.getSkillsFrom(a);
        return skills!=null&&skills.getHeldSkills().isEmpty();
    }
    private static Snapshot capture(Mob a){
        var data=TensuraStorages.getExistenceFrom(a);
        var skills=SkillAPI.getSkillsFrom(a);
        if(data==null||skills==null)return null;
        var extension=OwnershipExtension.capture(data);
        if(extension==null)return null;
        UUID reported=a instanceof OwnableEntity o?o.getOwnerUUID():null;
        UUID ownable=reported;
        boolean tamable=a instanceof TamableAnimal||a instanceof ISubordinate;
        boolean tamed=false,reportedTame=false,ordered=false,sitting=false;
        if(a instanceof TamableAnimal t){
            // Tensura's public getters substitute the existence owner and derive isTame from it.
            // Read the two Vanilla tracked values without writing them or calling an alternate owner setter.
            ownable=t.getEntityData().get(TamableOwnershipAccessor.aci$ownerUuid()).orElse(null);
            tamed=(t.getEntityData().get(TamableOwnershipAccessor.aci$tameFlags())&4)!=0;
            reportedTame=t.isTame();ordered=t.isOrderedToSit();sitting=t.isInSittingPose();
        }else if(a instanceof ISubordinate t){tamed=reportedTame=t.isTame();ordered=t.isOrderedToSit();sitting=t.isInSittingPose();}
        Commands cmds=null;
        if(a instanceof TensuraTamableEntity t)cmds=new Commands(t.getOwnerCommand(),t.getBehaviour(),t.isWandering(),t.getWanderPos());
        else if(a instanceof ISubordinate t)cmds=new Commands(t.getOwnerCommand(),t.getBehaviour(),t.isWandering(),t.getWanderPos());
        var title=a.getCustomName();
        var custody=new Custody(ownable,data.getPermanentOwner(),data.getTemporaryOwner(),reported,data.getSummoner(),
            tamable,tamed,reportedTame,ordered,sitting,cmds,data.getName(),
            title==null?null:Component.Serializer.toJson(title,a.registryAccess()),a.isCustomNameVisible(),
            Set.copyOf(data.getTargetNeutralList()),NativeRacialForms.bodyState(a),extension);
        if(!custody.consistent())return null;
        var known=new HashMap<ResourceLocation,KnownSkill>();
        for(var i:skills.getLearnedSkills()){
            var cooldowns=new ArrayList<Integer>();
            for(int m=0;m<i.getModes();m++)cooldowns.add(i.getCoolDown(m));
            if(i.getSkillId()==null||known.put(i.getSkillId(),new KnownSkill(i.getSkill(),i.getMastery(),i.isToggled(),
                    i.isTemporarySkill(),i.getModes(),List.copyOf(cooldowns)))!=null)return null;
        }
        var gear=new EnumMap<EquipmentSlot,ItemStack>(EquipmentSlot.class);
        for(var slot:EquipmentSlot.values())gear.put(slot,a.getItemBySlot(slot).copy());
        var memories=new HashMap<MemoryModuleType<?>,Memory>();
        a.getBrain().getMemories().forEach((type,v)->v.ifPresent(m ->
            memories.put(type,new Memory(memoryValue(m.getValue()),m.getTimeToLive()))));
        return new Snapshot(custody,known,gear,memories);
    }
    private static Object memoryValue(Object value){
        if(value instanceof List<?> l)return List.copyOf(l);
        if(value instanceof Set<?> s)return Set.copyOf(s);
        if(value instanceof Map<?,?> m)return Map.copyOf(m);
        return value;
    }
    static Snapshot snapshot(Mob a){
        try{return ready(a,RaceAPI.getRaceFrom(a))&&!ACTIVE.contains(a)?capture(a):null;}
        catch(RuntimeException|LinkageError error){return null;}
    }
    private static boolean quarantine(Mob a,String reason){
        a.getPersistentData().putBoolean(QUARANTINE,true);
        LOG.log(System.Logger.Level.WARNING,"ACI halted native progression for "+a.getStringUUID()+": "+reason);
        return false;
    }
    static boolean mutate(Mob a,Races races,ManasRaceInstance prior,ResourceLocation expected,Snapshot before,
                          BooleanSupplier nativeMutation){
        return checkedMutation(a,races,prior,expected,before,nativeMutation,false,0);
    }
    // Only the explicit form command can allow the exact 0 -> 1 same-entity transition.
    static boolean mutateForm(Mob a,Races races,ManasRaceInstance prior,ResourceLocation expected,Snapshot before,
                              BooleanSupplier nativeMutation){
        if(before==null || before.custody.bodyState()!=0 || !NativeRacialForms.matchesTarget(a,expected))return false;
        return checkedMutation(a,races,prior,expected,before,nativeMutation,true,1);
    }
    static boolean mutateWolf(io.github.manasmods.tensura.entity.monster.DirewolfEntity a,Races races,ManasRaceInstance prior,
            ResourceLocation expected,Snapshot before,int after,BooleanSupplier operation){
        if(a.getClass()!=io.github.manasmods.tensura.entity.monster.DirewolfEntity.class||before==null||prior==null
                ||before.custody.bodyState()!=NativeRacialForms.bodyState(a)||NativeWolfForms.nextState(a,expected)!=after
                ||after<0||prior.getRaceId().equals(expected))return false;
        return checkedMutation(a,races,prior,expected,before,operation,true,after);
    }
    private static boolean checkedMutation(Mob a,Races races,ManasRaceInstance prior,ResourceLocation expected,
            Snapshot before,BooleanSupplier nativeMutation,boolean changingBody,int expectedAfter){
        if(before==null||expected==null||!ready(a,races)||races.getRace().orElse(null)!=prior
                ||!before.matches(snapshot(a),false)||!ACTIVE.add(a))return false;
        try{
            final boolean claimed;
            try{claimed=nativeMutation.getAsBoolean();}
            catch(RuntimeException|LinkageError error){return quarantine(a,"native mutation threw "+error.getClass().getSimpleName());}
            try{
                var actual=races.getRace().orElse(null);
                var after=capture(a);
                int expectedBody=changingBody&&claimed?expectedAfter:before.custody.bodyState();
                if(!ready(a,races)||!before.matches(after,true,expectedBody))return quarantine(a,"protected native state changed");
                if(!claimed && actual==prior)return false;
                if(!claimed||actual==null||(actual==prior&&!(changingBody&&expected.equals(prior.getRaceId())))||!expected.equals(actual.getRaceId()))
                    return quarantine(a,"native transition result did not match requested race");
                return true;
            }catch(RuntimeException|LinkageError error){return quarantine(a,"native postcondition unreadable");}
        }finally{ACTIVE.remove(a);}
    }
}
