package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.manascore.skill.impl.TickingSkill;
import io.github.manasmods.tensura.ability.TensuraSkill;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.ObjectSelectionHelper;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;

/** Stock Banishment shared by Summoner and Synthetic Mammon. Only hostile NPC summons qualify. */
enum NightmareBanishmentChannels implements AciApi.Adapter {
    SUMMONER("summoner","unique.SummonerSkill",1,2), MAMMON("synthetic_mammon","ultimate.SyntheticMammonSkill",4,5);
    final ResourceLocation id;
    final String provider;
    final int mode,count;
    NightmareBanishmentChannels(String path,String type,int mode,int count){
        this.id=ResourceLocation.fromNamespaceAndPath("trnightmare",path);
        this.provider="com.github.hvnbael.trnightmare.ability.skill."+type;this.mode=mode;this.count=count;
    }
    private static final class Pin{
        static final boolean OK=match();
        static boolean match(){try{return VerifiedLanes.pinnedCore()&&NightmareDiscovery.hasDigest("trnightmare",
                "46b7164fdbbc01e3261d85f8fd967133ae0f9ac3aa4bb1e479c797ae85db0fd0");}
            catch(java.io.IOException|java.security.GeneralSecurityException|RuntimeException|LinkageError e){return false;}}
    }
    static NightmareBanishmentChannels adapter(ManasSkillInstance i){
        if(!Settings.enabled||!Settings.verifiedDefaults||Settings.legacyNativeAdapters||!Settings.nightmareBanishmentChannels||
            i==null||i.getSkillId()==null||!"trnightmare".equals(i.getSkillId().getNamespace())||!Pin.OK)return null;
        for(var l:values())if(l.id.equals(i.getSkillId())&&l.count==i.getModes()&&l.provider.equals(i.getSkill().getClass().getName()))return l;
        return null;
    }
    public AciApi.Role role(){return AciApi.Role.CONTROL;}
    public int mode(){return mode;}
    public int castTicks(Mob a,ManasSkillInstance i){return 30;}
    public double range(Mob a,ManasSkillInstance i){return 24.0;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    private static UUID summoner(Mob a,Mob t,ServerLevel w){
        var victim=TensuraStorages.getExistenceFrom(t);
        if(victim==null||victim.getSummoner()==null)return null;
        UUID id=victim.getSummoner();
        if(!(w.getEntity(id) instanceof Mob source)||source==t||source==a||!source.isAlive()||
            source.isRemoved()||source.getTarget()!=a||source.isVehicle()||source.isPassenger()||
            source.hasCustomName()||Combat.owner(source)!=null||Combat.friendly(a,source))return null;
        var sourceInfo=TensuraStorages.getExistenceFrom(source);
        if(sourceInfo==null||sourceInfo.getSummoner()!=null)return null;
        // An entity may also list the actual NPC summoner as temporary owner. A different
        // owner, or a permanent bond, is not the temporary hostile summon this lane supports.
        var other=Combat.owner(t);
        return victim.getPermanentOwner()==null && (other==null||id.equals(other))?id:null;
    }
    public boolean eligible(Mob a,LivingEntity target,ManasSkillInstance i){
        if(adapter(i)!=this||!(target instanceof Mob t)||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()||
            a.getTarget()!=t||t.getTarget()!=a||t.level()!=w||w.getEntity(t.getUUID())!=t||w.getEntity(a.getUUID())!=a||
            !a.isAlive()||!t.isAlive()||a.isRemoved()||t.isRemoved()||a.isNoAi()||t.isNoAi()||a.isPassenger()||a.isVehicle()||
            t.isPassenger()||t.isVehicle()||t.hasCustomName()||t.isInvulnerable()||
            Combat.operatorDisabled(a)||StockCastOwnership.blocksAci(a)||!Combat.ordinaryMovementMob(a)||
            !a.canAttack(t)||Combat.friendly(a,t)||!a.hasLineOfSight(t)||a.distanceToSqr(t)>576D||summoner(a,t,w)==null||
            i.isSubInstance()||i.getParentSkill()!=null||i.isTemporarySkill()||i.shouldRemove()||
            !i.canInteractSkill(a)||!i.canActivateSkill(a,mode)||i.onCoolDown(mode))return false;
        var storage=SkillAPI.getSkillsFrom(a);
        // The original Banishment path has no energy withdrawal. Withhold any nonzero
        // advertised cost rather than letting a later provider/config grant a free cast.
        return storage!=null&&storage==i.getOwningStorage()&&storage.getSkill(id).orElse(null)==i&&
            i.getSkill() instanceof TensuraSkill s && s.getAuraCost(a,i,mode)==0.0 && s.getMagiculeCost(a,i,mode)==0.0;
    }
    private record Lease(UUID actor,UUID target,UUID summoner,long last,int next){}
    private static final WeakHashMap<TickingSkill,Lease> held=new WeakHashMap<>();
    boolean advance(Mob a,LivingEntity target,ManasSkillInstance i,TickingSkill input,BooleanSupplier nativeHeld){
        Lease prev=held.remove(input);
        int n=input.getDuration();
        if(n<0||n>30||input.getMode()!=mode||!eligible(a,target,i))return false;
        var t=(Mob)target;var w=(ServerLevel)a.level();UUID owner=summoner(a,t,w);
        long now=w.getGameTime();
        if(owner==null||(n==0?prev!=null:prev==null||prev.next()!=n||now!=prev.last()+1||
            !prev.actor().equals(a.getUUID())||!prev.target().equals(t.getUUID())||!prev.summoner().equals(owner)))return false;
        if(n==30&&ObjectSelectionHelper.getTargetingEntity(a,24D,false)!=t)return false;
        boolean keep=nativeHeld.getAsBoolean();
        if(n>=30||!keep)return false; // Native terminal hold already applied banish/cooldown; never release twice.
        held.put(input,new Lease(a.getUUID(),t.getUUID(),owner,now,n+1));return true;
    }
}
