package dev.tensura.aci;

import dev.tensura.nef.EvolutionApi;
import io.github.manasmods.manascore.race.api.RaceAPI;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.entity.monster.LizardmanEntity;
import io.github.manasmods.tensura.race.RaceHelper;
import io.github.manasmods.tensura.race.TensuraRace;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Mob;
import net.neoforged.fml.ModList;

/** Source/target IDs are paired with exact native entity and registry identities, not guessed from names. */
final class NativeRacialForms {
    private static final ResourceLocation G=ResourceLocation.parse("tensura:goblin"),H=ResourceLocation.parse("tensura:hobgoblin"),
        L=ResourceLocation.parse("tensura:lizardman"),D=ResourceLocation.parse("tensura:dragonewt");
    static int bodyState(Mob a){
        if(a.getClass()==io.github.manasmods.tensura.entity.monster.DirewolfEntity.class){
            var w=(io.github.manasmods.tensura.entity.monster.DirewolfEntity)a;
            return (w.getCurrentEvolutionState()<<5)|w.getVariant().getId();
        }
        if(a instanceof GoblinEntity g)return g.getCurrentEvolutionState();
        if(a instanceof LizardmanEntity l)return l.getCurrentEvolutionState();
        return -1;
    }
    static boolean matchesTarget(Mob a,ResourceLocation id){
        var e=BuiltInRegistries.ENTITY_TYPE.getKey(a.getType());
        return a.getClass()==GoblinEntity.class&&G.equals(e)&&H.equals(id)
            || a.getClass()==LizardmanEntity.class&&L.equals(e)&&D.equals(id);
    }
    private static int fail(CommandSourceStack s,String m){s.sendFailure(Component.literal(m));return 0;}
    private static int ok(CommandSourceStack s,String m){s.sendSystemMessage(Component.literal(m));return 1;}
    static int request(CommandSourceStack s,Mob a){
        try {return attempt(s,a);}catch(RuntimeException|LinkageError e){return fail(s,"Native form provider unavailable; check server log and saved race before retrying.");}
    }
    private static int attempt(CommandSourceStack s,Mob a){
        if(!Settings.enabled||!VerifiedLanes.pinnedCore()||Combat.operatorDisabled(a)||ProgressionIntegrity.quarantined(a))
            return fail(s,"ACI disabled, incompatible, or the individual is blocked.");
        if((ModList.get().isLoaded("nightmareutils")||ModList.get().isLoaded("trnightmare"))&&!StockCastOwnership.pinnedPair())
            return fail(s,"Nightmare ownership provider is not pinned.");
        if(a.getClass()==io.github.manasmods.tensura.entity.monster.DirewolfEntity.class){
            if(!ModList.get().isLoaded("mysticism")||!ModList.get().isLoaded("nightmareutils")||!StockCastOwnership.pinnedPair())
                return fail(s,"This wolf bridge needs the pinned Mysticism and Nightmare pair.");
            return NativeWolfForms.request(s,(io.github.manasmods.tensura.entity.monster.DirewolfEntity)a);
        }
        var to=a.getClass()==GoblinEntity.class?H:D; var from=to.equals(H)?G:L;
        if(!matchesTarget(a,to))return fail(s,"This body has no explicit same-entity form path in this build.");
        if(!NormalBranches.idle(a)||NativeOrigins.changing(a))return fail(s,"Wait for an idle, healthy adult outside battle, naming or festival.");
        var storage=RaceAPI.getRaceFrom(a);var snap=ProgressionIntegrity.snapshot(a);
        if(storage==null||snap==null)return fail(s,"Native race storage, ownership, or cast state is not ready.");
        var current=storage.getRace().orElse(null);
        if(current==null){
            var origin=NativeOrigins.origin(a);
            boolean bound;
            if(ModList.get().isLoaded("tensura_nef")){
                if(a.tickCount<200||origin==null||!origin.equals(Nef.suggested(a)))
                    return fail(s,"The installed native provider does not recognize this origin.");
                bound=ProgressionIntegrity.mutate(a,storage,null,origin,snap,()->Nef.bind(a));
            }else bound=NativeOrigins.bindCurrentForm(a,storage,origin);
            if(!bound)return fail(s,"Could not bind the existing body safely.");
            return ok(s,"Bound the existing physical race "+origin+". No evolution was granted. Run again to request the next form.");
        }
        var id=current.getRaceId();
        if(!from.equals(id)&&!to.equals(id))return fail(s,"Bound race "+id+" does not match this body's supported lineage.");
        var sourceRace=RaceAPI.getRaceRegistry().get(id);
        var target=RaceAPI.getRaceRegistry().get(to);
        if(current.getRace()!=sourceRace||!BranchProfiles.permits(sourceRace)||!(target instanceof TensuraRace tr)
                ||!BranchProfiles.permits(tr))return fail(s,"Native race implementation unavailable.");
        if(bodyState(a)==1&&to.equals(id))return ok(s,"Already in physical form "+to+"; nothing was charged or awarded.");
        if(bodyState(a)!=0)return fail(s,"Physical body already advanced; will not replay naming or bypass a remaining race requirement.");
        boolean reconcile=to.equals(id);
        boolean nef=ModList.get().isLoaded("tensura_nef");
        if(!reconcile){
            var next=current.getNextEvolutions(a);
            if(next==null||!next.contains(target)||!NormalBranches.accepts(current,a,target))
                return fail(s,"Native race requirements are unmet or player-only. Stock naming remains available.");
            if(nef&&!Nef.ready(a,to))return fail(s,"The native evolution provider does not report this branch ready.");
        }
        boolean changed=ProgressionIntegrity.mutateForm(a,storage,current,to,snap,()->{
            if(!reconcile){
                if(!current.getNextEvolutions(a).contains(target)||!NormalBranches.accepts(current,a,target)
                    ||!(nef?Nef.commit(a,to):RaceHelper.evolveRace(a,tr,true)))return false;
            }
            var acquired=storage.getRace().orElse(null);
            if(acquired==null||!to.equals(acquired.getRaceId())||acquired.getRace()!=target)return false;
            // A provider may already have advanced the physical body. Never double-grant its rewards.
            if(bodyState(a)==1)return true;
            if(bodyState(a)!=0)return false;
            if(reconcile){
                // Existing valid race: repair only the tracked model. Old builds may have already paid/awarded.
                if(a instanceof GoblinEntity g)g.setCurrentEvolutionState(1);
                else {var l=(LizardmanEntity)a;l.setCurrentEvolutionState(1);l.switchNavigator(l,l.isInWaterOrBubble(),false);}
            }else if(a instanceof GoblinEntity g)g.evolve();else ((LizardmanEntity)a).evolve();
            a.refreshDimensions();
            return bodyState(a)==1;
        });
        return changed?ok(s,reconcile?"Restored physical "+to+" to match the already bound race (no additional rewards).":
            "Native race and physical form are now "+to+"."):
            fail(s,"Native transition refused or its protected state changed; inspect /aci evolution-paths before retrying.");
    }
    // Avoid loading the optional NEF class when absent.
    private static final class Nef {
        static ResourceLocation suggested(Mob a){return EvolutionApi.suggestedNativeRace(a).orElse(null);}
        static boolean bind(Mob a){return EvolutionApi.bindNativeRace(a);}
        static boolean ready(Mob a,ResourceLocation to){return EvolutionApi.paths(a).stream().anyMatch(p->p.ready()&&to.equals(p.id()));}
        static boolean commit(Mob a,ResourceLocation to){return ready(a,to)&&EvolutionApi.evolve(a,to);}
    }
}
