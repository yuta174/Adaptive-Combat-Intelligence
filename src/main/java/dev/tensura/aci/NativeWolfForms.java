package dev.tensura.aci;

import com.github.hvnbael.trnightmare.ability.skill.unique.LordOfMagewolvesHelper;
import dev.shadowako.nightmareutils.morph.variant.MimicVariantRegistry;
import dev.tensura.nef.EvolutionApi;
import io.github.Memoires.mysticism.storage.MysticismStorages;
import io.github.manasmods.manascore.race.api.*;
import io.github.manasmods.tensura.ability.magic.Element;
import io.github.manasmods.tensura.entity.monster.DirewolfEntity;
import io.github.manasmods.tensura.entity.variant.DirewolfVariant;
import io.github.manasmods.tensura.race.RaceHelper;
import io.github.manasmods.tensura.race.TensuraRace;
import io.github.manasmods.tensura.race.template.EvolutionRequirement;
import io.github.manasmods.tensura.util.EnergyHelper;
import io.github.manasmods.tensura.storage.TensuraStorages;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.ModList;

/** Exact stage/variant pairs only. A mimicry mapping proves variant identity, never transition permission. */
final class NativeWolfForms {
    private record Pair(DirewolfVariant from,DirewolfVariant to,String source,String dest,String folder,String srcClass,
            String dstClass,Element element) {
        String fq(String simple){return "io.github.Memoires.mysticism.race.direwolf."+folder+"."+simple+"Race";}
        ResourceLocation src(){return ResourceLocation.fromNamespaceAndPath("mysticism",source);}
        ResourceLocation dst(){return ResourceLocation.fromNamespaceAndPath("mysticism",dest);}
    }
    private static final Pair[] FORMS={
        row(DirewolfVariant.RED_FANG,DirewolfVariant.MYSTIC_FIRE_WOLF,"red","Red",Element.FLAME),
        row(DirewolfVariant.GREEN_FANG,DirewolfVariant.MYSTIC_WIND_WOLF,"green","Green",Element.WIND),
        row(DirewolfVariant.BLUE_FANG,DirewolfVariant.MYSTIC_WATER_WOLF,"blue","Blue",Element.WATER),
        row(DirewolfVariant.BROWN_FANG,DirewolfVariant.MYSTIC_EARTH_WOLF,"brown","Brown",Element.EARTH),
        row(DirewolfVariant.PURPLE_FANG,DirewolfVariant.MYSTIC_SPACE_WOLF,"purple","Purple",Element.SPACE),
        row(DirewolfVariant.BLACK_FANG,DirewolfVariant.MYSTIC_WOLF,"black","Black",null),
        new Pair(DirewolfVariant.STAR_WOLF,DirewolfVariant.TEMPEST_STAR_WOLF,"star_wolf","tempest_star_wolf","tempest","StarWolf","TempestStarWolf",null)
    };
    private static Pair row(DirewolfVariant a,DirewolfVariant b,String k,String name,Element element){
        return new Pair(a,b,k+"_fang","mystical_"+k+"_fang",k,name+"Fang","Mystical"+name+"Fang",element);
    }
    private static class Pins {
        static final boolean MATCH=match();
        static boolean match(){try{return NightmareDiscovery.hasDigest("mysticism","61e98fe4666cb2baa35396dca7d4e1bb7e41069f2ddfc4af9799b2bb5eb442d3")
            &&NightmareDiscovery.hasDigest("nightmareutils","1355bcb85cf7d74994910ab507ead0f87e97975f4146bd0231f06b1cef743b85")&&StockCastOwnership.pinnedPair();}
            catch(Exception|LinkageError e){return false;}}
    }
    private static final ResourceLocation WOLF=ResourceLocation.parse("tensura:direwolf");
    private static Pair route(DirewolfEntity w){for(var p:FORMS)if(w.getVariant()==p.from)return p;return null;}
    static int nextState(DirewolfEntity w,ResourceLocation to){
        var p=route(w);int s=w.getCurrentEvolutionState();
        if(p==null||!p.dst().equals(to)||s<0||s>=3||w.getMaxEvolutionState()!=3)return -1;
        return ((s+1)<<5)|p.to.getId();
    }
    private static boolean maps(DirewolfEntity w,ResourceLocation r){
        // The pinned provider's public resolve() returns early for entities absent from its generic map;
        // its independently audited DIREWOLF_VARIANT_RACES table still provides these exact IDs.
        // Require both the native getter and the provider-specific variant reader to agree.
        var v=w.getVariant();
        if(MimicVariantRegistry.readVariantIndex(w)!=v.getId())return false;
        for(var p:FORMS)if((v==p.from&&r.equals(p.src()))||(v==p.to&&r.equals(p.dst())))return true;
        return false;
    }
    private static boolean elementOk(DirewolfEntity w,Pair p,boolean origin){
        if(p.element==null)return true;
        var extension=MysticismStorages.getElementFrom(w);
        if(extension==null)return false;
        var e=extension.getElement();
        return e==p.element || (origin&&(e==null||e==Element.UNIDENTIFIED));
    }
    private static boolean eligible(DirewolfEntity w,Pair p,ManasRaceInstance cur,TensuraRace target){
        if(w.getVariant()!=p.from||!maps(w,p.src())||nextState(w,p.dst())<0
            ||!p.src().equals(cur.getRaceId())||!p.fq(p.srcClass).equals(cur.getRace().getClass().getName())
            ||!p.fq(p.dstClass).equals(target.getClass().getName())||!p.dst().equals(target.getRegistryName())
            ||!elementOk(w,p,false)||LordOfMagewolvesHelper.isPackWolf(w,null)
            ||!cur.getNextEvolutions(w).contains(target))return false;
        var rules=target.getEvolutionRequirements(cur,w);
        if(rules==null||rules.isEmpty())return false;
        boolean ep=false,ability=false;
        for(var rule:rules.keySet()){
            if(rule!=null&&rule.getClass()==EvolutionRequirement.EPRequirement.class){
                var r=(EvolutionRequirement.EPRequirement)rule;double cost=r.getRequirement(),v=EnergyHelper.getBaseMaxEP(w);
                if(!Double.isFinite(cost)||cost<=0||!Double.isFinite(v)||v<cost)return false;ep=true;
            }else if(rule!=null&&rule.getClass()==EvolutionRequirement.AbilityRequirement.class)ability=true;
            else return false;
        }
        return ep&&ability&&NormalBranches.complete(w,cur,target);
    }
    static int request(CommandSourceStack s,DirewolfEntity w){
        if(!Pins.MATCH||!Settings.manualNpcRaceAccess||!WOLF.equals(BuiltInRegistries.ENTITY_TYPE.getKey(w.getType()))||
            !NormalBranches.idle(w)||!Combat.ordinaryMovementMob(w)||w.isOrderedToSit()||LordOfMagewolvesHelper.isPackWolf(w,null))
            return fail(s,"Wolf route requires pinned addon branches and an idle, non-pack Direwolf.");
        var p=route(w);
        if(p==null||nextState(w,p.dst())<0)return fail(s,"No deterministic provider-backed next race/body pair for this variant or stage.");
        if(!maps(w,p.src()))return fail(s,"Native wolf variant and the provider's race map disagree.");
        var storage=RaceAPI.getRaceFrom(w);var snap=ProgressionIntegrity.snapshot(w);
        var src=RaceAPI.getRaceRegistry().get(p.src());var dest=RaceAPI.getRaceRegistry().get(p.dst());
        if(storage==null||snap==null||src==null||!(dest instanceof TensuraRace target)
                ||!p.src().equals(src.getRegistryName())||!p.fq(p.srcClass).equals(src.getClass().getName())
                ||!p.fq(p.dstClass).equals(target.getClass().getName()))
            return fail(s,"Exact native wolf race classes or protected entity state are unavailable.");
        var cur=storage.getRace().orElse(null);boolean nef=ModList.get().isLoaded("tensura_nef");
        if(cur==null){
            var data=TensuraStorages.getExistenceFrom(w);
            var owner=snap.owner();
            if(w.tickCount<200||!elementOk(w,p,true)||data==null||data.isTrueHero()||data.isTrueDemonLord()||
               owner!=null&&(w.getOwner()==null||!w.getOwner().isAlive()||w.getOwner().isRemoved()||w.getOwner().isSpectator()||w.getOwner().level()!=w.level()||!owner.equals(w.getOwner().getUUID())))
                return fail(s,"Verified wolf origin prerequisites are not met.");
            // Never override an installed provider which proposes a different origin.
            var offered=nef?NefBridge.suggested(w):null;
            if(offered!=null&&!p.src().equals(offered))return fail(s,"The installed origin provider proposes a different race.");
            if(!ProgressionIntegrity.mutate(w,storage,null,p.src(),snap,()->maps(w,p.src())&&w.getVariant()==p.from&&
                (offered!=null?NefBridge.bind(w):storage.setRace(p.src(),false))))
                return fail(s,"Could not bind the existing native wolf body safely.");
            return ok(s,"Bound this existing "+p.from+" body to "+p.src()+". Run again to request the next stage.");
        }
        if(cur.getRace()!=src||!eligible(w,p,cur,target)||(nef&&!NefBridge.ready(w,p.dst())))
            return fail(s,"Existing race, native EP, required learned skill/mastery or provider readiness does not permit this stage.");
        int before=NativeRacialForms.bodyState(w),after=nextState(w,p.dst());
        boolean changed=ProgressionIntegrity.mutateWolf(w,storage,cur,p.dst(),snap,after,()->{
            if(!eligible(w,p,cur,target)||(nef?!NefBridge.evolve(w,p.dst()):!RaceHelper.evolveRace(w,target,true)))return false;
            var actual=storage.getRace().orElse(null);
            if(actual==null||actual.getRace()!=target||!p.dst().equals(actual.getRaceId()))return false;
            int now=NativeRacialForms.bodyState(w);
            if(now==before)w.evolve(); // native variant, size, mode-specific skills, movement etc.; exactly once, never at cap
            return NativeRacialForms.bodyState(w)==after&&w.getVariant()==p.to&&maps(w,p.dst())&&elementOk(w,p,false);
        });
        return changed?ok(s,"Native race and physical wolf form advanced to "+p.dst()+"."):
            fail(s,"Wolf race/body transition refused or quarantined; inspect before retrying.");
    }
    private static class NefBridge{
        static ResourceLocation suggested(DirewolfEntity w){return EvolutionApi.suggestedNativeRace(w).orElse(null);}
        static boolean bind(DirewolfEntity w){return EvolutionApi.bindNativeRace(w);}
        static boolean ready(DirewolfEntity w,ResourceLocation to){return EvolutionApi.paths(w).stream().anyMatch(x->x.ready()&&to.equals(x.id()));}
        static boolean evolve(DirewolfEntity w,ResourceLocation to){return ready(w,to)&&EvolutionApi.evolve(w,to);}
    }
    static int fail(CommandSourceStack s,String message){s.sendFailure(Component.literal(message));return 0;}
    static int ok(CommandSourceStack s,String message){s.sendSystemMessage(Component.literal(message));return 1;}
}
