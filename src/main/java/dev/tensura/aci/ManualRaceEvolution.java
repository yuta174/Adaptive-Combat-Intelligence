package dev.tensura.aci;

import dev.tensura.nef.EvolutionApi;
import io.github.manasmods.manascore.race.api.*;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.race.RaceHelper;
import io.github.manasmods.tensura.race.TensuraRace;
import io.github.manasmods.tensura.race.template.EvolutionRequirement;
import io.github.manasmods.tensura.util.EnergyHelper;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.neoforged.fml.ModList;

/** One explicit, existing native normal branch. No spawning, body replacement, tick or new progression currency. */
final class ManualRaceEvolution {
    private static final System.Logger LOG=System.getLogger("TensuraACI");
    private static int rej(CommandSourceStack s,String why){s.sendFailure(Component.literal(why));return 0;}
    private static int ok(CommandSourceStack s,String what){s.sendSystemMessage(Component.literal(what));return 1;}
    private static boolean hasNef(){return ModList.get().isLoaded("tensura_nef");}
    private static boolean context(Mob a){
        return Settings.enabled && VerifiedLanes.pinnedCore() && !Combat.operatorDisabled(a)
            && !ProgressionIntegrity.quarantined(a) && !NativeOrigins.changing(a) && NormalBranches.idle(a)
            && Combat.ordinaryMovementMob(a) && !Settings.blocked.contains(BuiltInRegistries.ENTITY_TYPE.getKey(a.getType()).toString())
            && (!(a instanceof TamableAnimal t)||!t.isOrderedToSit())
            && (!(ModList.get().isLoaded("trnightmare")||ModList.get().isLoaded("nightmareutils"))||StockCastOwnership.pinnedPair())
            && (!hasNef()||Nef.PINNED);
    }
    private static boolean permitted(ManasRace r){
        if(r==null||r.getRegistryName()==null||RaceAPI.getRaceRegistry().get(r.getRegistryName())!=r)return false;
        return BranchProfiles.permits(r,true)||ManualRaceProfiles.permits(r);
    }
    static String describe(Mob actor,ManasRaceInstance current,ManasRace dest){
        try{String fail=reason(actor,current,dest);return fail==null?"requirements met":fail;}
        catch(RuntimeException|LinkageError error){return "provider could not inspect this NPC";}
    }
    private static String reason(Mob a,ManasRaceInstance cur,ManasRace dest){
        if(cur==null||!context(a))return "requires an idle, healthy, eligible NPC and pinned providers";
        return reason(a,cur,dest,cur.getNextEvolutions(a),null);
    }
    private static String reason(Mob a,ManasRaceInstance cur,ManasRace dest,java.util.List<ManasRace> next,
                                 java.util.Set<ResourceLocation> readyNef){

        if(cur==null||!permitted(cur.getRace())||!(dest instanceof TensuraRace tr)||!permitted(dest))
            return "unqualified race provider or addon branches disabled";
        if(cur.getRaceId().equals(dest.getRegistryName()))return "already this race";
        if("ascension".equals(tr.getRegistryName().getNamespace()) && !AscensionNpcLifecycle.safeTarget(tr))
            return "Ascension disables this branch or its configured onRaceSet would overwrite this NPC's EP";
        if(next==null||next.stream().noneMatch(r->r==dest))return "not a current native next branch";
        var rules=tr.getEvolutionRequirements(cur,a);
        if(rules==null||rules.isEmpty())return "no verifiable normal prerequisites";
        boolean nef=hasNef();
        boolean usingNpcHistory=false;
        for(var entry:rules.entrySet()){
            var r=entry.getKey();
            if(r==null||entry.getValue()==null||!Float.isFinite(entry.getValue())||entry.getValue()<0)return "invalid native requirement";
            // Exact stock classes only; never assume a provider subclass's real logic is equivalent.
            if(r.getClass()==EvolutionRequirement.EPRequirement.class){
                double need=((EvolutionRequirement.EPRequirement)r).getRequirement(),actual=EnergyHelper.getBaseMaxEP(a);
                if(!Double.isFinite(need)||need<0||!Double.isFinite(actual)||actual<need)return "base maximum EP requirement not met";
            }else if(r.getClass()==EvolutionRequirement.AbilityRequirement.class){
                var rule=(EvolutionRequirement.AbilityRequirement)r;var req=rule.getRequirementAbility();var skills=SkillAPI.getSkillsFrom(a);
                var i=req==null||skills==null?null:skills.getSkill(req).orElse(null);
                if(i==null||i.getSkill()!=req||i.shouldRemove()||i.isTemporarySkill()||rule.isMastered()&&!i.isMastered(a))
                    return "required permanent skill or mastery not met";
            }else if(r.getClass()==EvolutionRequirement.AwakenRequirement.class){
                // The native rule below requires an already earned True Hero or True Demon Lord state.
            }else if(r.getClass()==EvolutionRequirement.ItemConsumeRequirement.class){
                if(!nef)return "item-use history needs the pinned NPC evolution provider";
                var rule=(EvolutionRequirement.ItemConsumeRequirement)r;var item=rule.getRequirementItem();int need=rule.getRequirement();
                if(item==null||need<=0||a.getPersistentData().getCompound("tensura_nef_items").getInt(
                    BuiltInRegistries.ITEM.getKey(item).toString())<need)return "NPC has not used the required items";
                usingNpcHistory=true;continue;
            }else if(r.getClass()==EvolutionRequirement.BossRequirement.class){
                if(!nef)return "boss history needs the pinned NPC evolution provider";
                int need=((EvolutionRequirement.BossRequirement)r).getRequirement();
                if(need<=0||a.getPersistentData().getCompound("tensura_nef_bosses").getAllKeys().size()<need)
                    return "NPC has not defeated enough distinct qualifying bosses";
                usingNpcHistory=true;continue;
            }else if(r.getClass()==EvolutionRequirement.ItemCarryingRequirement.class){
                if(!nef)return "item-carrying requirements need the pinned NPC evolution provider";
                var rule=(EvolutionRequirement.ItemCarryingRequirement)r;long count=0;
                if(rule.getRequirementItem()==null||rule.getRequirement()<=0)return "invalid carried-item rule";
                for(var stack:a.getAllSlots())if(stack.is(rule.getRequirementItem()))count+=stack.getCount();
                if(count<rule.getRequirement())return "NPC is not carrying the required items";
                usingNpcHistory=true;continue;
            }else if(nativeSpecial(tr,r)){
                // These exact pinned implementations query existing actor evidence; never create a contract, kill, or item.
            }else if(r.getClass()!=EvolutionRequirement.PhysicalBodyRequirement.class&&r.getClass()!=EvolutionRequirement.NamedRequirement.class)
                return "NPC requirement not qualified: "+r.getClass().getSimpleName();
            float f=r.getProgress(cur,a);
            if(!Float.isFinite(f)||f<1f)return "unmet "+r.getClass().getSimpleName();
        }
        if(!usingNpcHistory){
            float p=cur.getEvolutionProgress(a,dest);
            if(!Float.isFinite(p)||p<100f)return "native progress below 100%";
        }
        if(nef&&!(readyNef==null?Nef.ready(a,tr.getRegistryName()):readyNef.contains(tr.getRegistryName())))return "NPC provider does not consider this exact path ready";
        return null;
    }
    private static boolean nativeSpecial(TensuraRace target,EvolutionRequirement r){
        String id=target.getRegistryName().toString(),n=r.getClass().getName();
        if(id.equals("tensura:ogre"))return n.equals("io.github.manasmods.tensura.race.ogre.OgreRace$1");
        if(id.equals("tensura:human"))return n.equals("io.github.manasmods.tensura.race.human.HumanRace$1");
        if(!"ascension".equals(target.getRegistryName().getNamespace()))return false;
        return switch(n){
            case "com.simplygray.tensuraaddon.race.dragonewt.EnderDragonewtRace$InTheEndRequirement" -> id.equals("ascension:ender_dragonewt");
            case "com.simplygray.tensuraaddon.race.angel.SeraphimRace$HeroRequirement" -> id.equals("ascension:seraphim");
            case "com.simplygray.tensuraaddon.race.wight.CursedMarinerRace$DemonLordRequirement" -> id.equals("ascension:cursed_mariner");
            case "com.simplygray.tensuraaddon.race.wight.CursedMarinerRace$HeartOfTheSeaRequirement" -> id.equals("ascension:cursed_mariner");
            case "com.simplygray.tensuraaddon.race.corrupteddragon.DemonLordOnlyRequirement" -> true;
            default -> false;
        };
    }
    static int request(CommandSourceStack s,Mob a,ResourceLocation requested){
        try{
            if(!context(a))return rej(s,"Requires an idle, healthy, eligible adult NPC, enabled ACI and the pinned providers.");
            var storage=RaceAPI.getRaceFrom(a);var snap=ProgressionIntegrity.snapshot(a);
            if(storage==null||snap==null)return rej(s,"Native race storage, custody, or active-cast state is not ready.");
            var current=storage.getRace().orElse(null);var target=RaceAPI.getRaceRegistry().get(requested);
            if(!(target instanceof TensuraRace tr)||!permitted(target))return rej(s,"No qualified registered NPC race for "+requested+".");
            if(current==null){
                var id=originFor(a);
                if(id==null)return rej(s,"No verified starting race for this NPC. No arbitrary race was assigned.");
                boolean bound=bindOrigin(a,storage,id,snap);
                return bound?ok(s,"Initialized existing native race "+id+". No evolution yet; inspect /aci evolution-paths, then repeat."):
                    rej(s,"Native starting race could not be bound; no evolution was requested.");
            }
            var fail=reason(a,current,tr);
            if(fail!=null)return rej(s,"Cannot evolve "+current.getRaceId()+" to "+requested+": "+fail+".");
            boolean changed=commitNormal(a,storage,current,tr,snap);
            return changed?ok(s,"NPC evolved from "+current.getRaceId()+" to "+requested+" with native race rewards. No entity replacement."):
                rej(s,"Native evolution failed or protected state changed; inspect the NPC before retrying.");
        }catch(RuntimeException|LinkageError e){
            LOG.log(System.Logger.Level.WARNING,"ACI native race request "+requested+" for "+a.getUUID()+" failed",e);
            return rej(s,"The race provider could not handle this NPC; check its current race before retrying.");
        }
    }
    private static ResourceLocation originFor(Mob a){
        var id=hasNef()?Nef.origin(a):null;
        return id!=null?id:NativeOrigins.manualOrigin(a);
    }
    private static boolean bindOrigin(Mob a,Races storage,ResourceLocation id,ProgressionIntegrity.Snapshot snap){
        if(id==null||snap==null||a.tickCount<200||!permitted(RaceAPI.getRaceRegistry().get(id))||
                storage.getRace().isPresent()||!context(a))return false;
        var data=io.github.manasmods.tensura.storage.TensuraStorages.getExistenceFrom(a);
        if(data==null||data.isTrueHero()||data.isTrueDemonLord()||data.getTemporaryOwner()!=null)return false;
        if(snap.owner()!=null&&(!(a instanceof TamableAnimal tame)||tame.getOwner()==null||!tame.getOwner().isAlive()||
                tame.getOwner().isRemoved()||tame.getOwner().level()!=a.level()||tame.getOwner().isSpectator()||
                !snap.owner().equals(tame.getOwnerUUID())))return false;
        if(hasNef()&&id.equals(Nef.origin(a)))
            return ProgressionIntegrity.mutate(a,storage,null,id,snap,()->id.equals(Nef.origin(a))&&Nef.bind(a));
        return NativeOrigins.bindCurrentForm(a,storage,id);
    }
    private static boolean commitNormal(Mob a,Races storage,ManasRaceInstance current,TensuraRace to,ProgressionIntegrity.Snapshot snap){
        var id=to.getRegistryName();
        return ProgressionIntegrity.mutate(a,storage,current,id,snap,()->{
            if(reason(a,current,to)!=null)return false;
            // No explicit branch-bypass overload. A provider veto may otherwise be reported as true by stock RaceHelper.
            boolean claimed=hasNef()?Nef.commit(a,id):RaceHelper.evolveRace(a,to,true);
            return claimed&&storage.getRace().map(r->r.getRace()==to).orElse(false);
        });
    }
    /** One natural step for the already-selected real NPC. Caller runs on the server tick. */
    static boolean naturalStep(Mob a){
        if(!Settings.naturalNpcRaceEvolution||!NaturalNpcEvolution.activeFor(a)||!context(a))return false;
        var skills=SkillAPI.getSkillsFrom(a);
        if(skills==null||!skills.getHeldSkills().isEmpty()||
                skills.getLearnedSkills().stream().anyMatch(i->i.isTemporarySkill()||i.shouldRemove()))return false;
        var storage=RaceAPI.getRaceFrom(a);if(storage==null||storage.hasHeldAbility())return false;
        var current=storage.getRace().orElse(null);
        if(current==null){
            var id=originFor(a);
            return id!=null&&bindOrigin(a,storage,id,ProgressionIntegrity.snapshot(a));
        }
        if(!permitted(current.getRace()))return false;
        var next=current.getNextEvolutions(a);
        if(next==null||next.isEmpty())return false;
        // The pinned provider may query every next branch. Evaluate its list just once per scan.
        var nefReady=hasNef()?Nef.readyIds(a):null;
        if(nefReady!=null&&nefReady.isEmpty())return false;
        var ready=new java.util.LinkedHashSet<TensuraRace>();
        for(var r:next){
            if(!(r instanceof TensuraRace tr)||ready.contains(tr))continue;
            try{if(reason(a,current,tr,next,nefReady)==null)ready.add(tr);}
            catch(RuntimeException|LinkageError e){/* One malformed optional destination does not admit it or mask other branches. */}
        }
        if(ready.isEmpty())return false;
        var chosen=ready.size()==1?ready.getFirst():current.getDefaultEvolution(a);
        if(!(chosen instanceof TensuraRace to)||!ready.contains(to))return false;
        return commitNormal(a,storage,current,to,ProgressionIntegrity.snapshot(a));
    }
    private static final class Nef {
        static final boolean PINNED=pin();
        private static boolean pin(){try{return NightmareDiscovery.hasDigest("tensura_nef","f59610d74a2c9b4810164902c571442d78d85c3a2bd52f083c6bee8465d09af8");}
            catch(Exception|LinkageError unavailable){return false;}}
        static ResourceLocation origin(Mob a){return EvolutionApi.suggestedNativeRace(a).orElse(null);}
        static boolean bind(Mob a){return EvolutionApi.bindNativeRace(a);}
        static java.util.Set<ResourceLocation> readyIds(Mob a){
            var ids=new java.util.HashSet<ResourceLocation>();
            for(var p:EvolutionApi.paths(a))if(p.ready()&&p.id()!=null)ids.add(p.id());
            return ids;
        }
        static boolean ready(Mob a,ResourceLocation id){return EvolutionApi.paths(a).stream().anyMatch(p->id.equals(p.id())&&p.ready());}
        static boolean commit(Mob a,ResourceLocation id){return EvolutionApi.evolve(a,id);}
    }
    private ManualRaceEvolution(){}
}
