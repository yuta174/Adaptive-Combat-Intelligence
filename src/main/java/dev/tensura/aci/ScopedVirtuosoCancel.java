package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.manascore.skill.impl.SkillStorage;
import io.github.manasmods.tensura.ability.TensuraSkill;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.damage.TensuraDamageTypes;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.storage.ability.AbilitySlot;
import java.util.function.BooleanSupplier;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Zombie;

/** One original provider callback for old TR Virtuoso, with an actual paid Sonic Blast as provenance. */
public final class ScopedVirtuosoCancel {
    public static final String IMPL="com.github.lucifel.trvirtuoso.ability.skills.unique.LemegetonSkill";
    private static final ResourceLocation ID=ResourceLocation.parse("trvirtuoso:lemegeton");
    private static final ResourceLocation NIGHT=ResourceLocation.parse("trnightmare:lemegeton");
    private static final int MODE=2,SOURCE_MODES=3,FLOOR=300,RECHARGE=60;
    public interface Woven {}
    private static final ThreadLocal<Frame> ACTIVE=new ThreadLocal<>();
    private static final class Pin {
        static final boolean EXACT=matches();
        private static boolean matches(){
            try{return OfflinePackProjectileProfile.matches()&&VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()
                &&NightmareDiscovery.hasDigest("trvirtuoso","2b8f158f2fdb92c88436edd9ec03d156d5ff1d520d168660fa4ca270249d3bbb");}
            catch(java.io.IOException|java.security.GeneralSecurityException|RuntimeException|LinkageError missing){return false;}
        }
    }
    private static final class Frame {
        final Mob a,t;final SkillStorage mine,theirs;final ManasSkillInstance defense,incoming;final DamageSource d;
        final NativeSlot slot;final AbilitySlot lease;final int[] original=new int[SOURCE_MODES+1];
        final Runnable[] commits=new Runnable[SOURCE_MODES+1];
        int stages,committed;boolean entered,mastery,invalid,inCommit;
        Frame(Mob a,Mob t,SkillStorage mine,SkillStorage theirs,ManasSkillInstance defense,ManasSkillInstance incoming,DamageSource d,NativeSlot slot,AbilitySlot lease){
            this.a=a;this.t=t;this.mine=mine;this.theirs=theirs;this.defense=defense;this.incoming=incoming;this.d=d;this.slot=slot;this.lease=lease;
            for(int n=0;n<SOURCE_MODES;n++)original[n]=incoming.getCoolDown(n);
            original[SOURCE_MODES]=defense.getCoolDown(MODE);
        }
        boolean matchesCooldowns(){
            for(int n=0;n<SOURCE_MODES;n++)if(incoming.getCoolDown(n)!=(n<committed?Math.max(original[n],FLOOR):original[n]))return false;
            return defense.getCoolDown(MODE)==(committed>SOURCE_MODES?RECHARGE:original[SOURCE_MODES]);
        }
        boolean live(){
            var book=TensuraStorages.getAbilityFrom(a);
            if(book==null||book.getActivePreset()!=slot.preset())return false;
            var slots=book.getAbilitySlots(slot.preset());
            return slot.index()>=0&&slot.index()<slots.size()&&slots.get(slot.index())==lease
                &&book.isAbilityInActivePreset(slot.index(),defense.getSkill(),MODE)
                &&pair(a,t)&&learned(mine,a,defense,ID)&&learned(theirs,t,incoming,ScopedCoreMusician.ID)
                &&mine.getSkill(NIGHT).isEmpty()&&mine.getHeldSkills().isEmpty()&&theirs.getHeldSkills().isEmpty()
                &&defense.isMastered(a)&&!defense.isToggled()&&defense.canInteractSkill(a)
                &&ScopedCoreMusician.exactVirtuosoContact(a,t,incoming,d);
        }
    }
    private static boolean definition(ManasSkillInstance i){
        return i!=null&&ID.equals(i.getSkillId())&&i.getSkill() instanceof Woven&&i.getSkill() instanceof TensuraSkill
            &&i.getSkill().getClass().getName().equals(IMPL)&&i.getModes()==3;
    }
    private static boolean config(ManasSkillInstance i){
        try{
            var c=i.getSkill().getClass().getField("CONFIG").get(null);
            return c!=null&&c.getClass().getField("cancelCooldown").getInt(c)==RECHARGE
                &&c.getClass().getField("cancelDuration").getInt(c)==FLOOR;
        }catch(ReflectiveOperationException|RuntimeException|LinkageError missing){return false;}
    }
    private static boolean learned(SkillStorage b,Mob a,ManasSkillInstance i,ResourceLocation id){
        return b!=null&&i!=null&&id.equals(i.getSkillId())&&b==SkillAPI.getSkillsFrom(a)&&i.getOwningStorage()==b
            &&b.getSkill(id).orElse(null)==i&&Double.isFinite(i.getMastery())&&i.getMastery()>=0D
            &&!i.isTemporarySkill()&&!i.isSubInstance()&&!i.shouldRemove()&&i.getModes()==SOURCE_MODES;
    }
    private static boolean pair(Mob a,Mob t){
        return a.getClass()==Zombie.class&&t.getClass()==GoblinEntity.class&&ScopedNightmareSlotReactions.ordinary(a,t)
            &&a.level() instanceof ServerLevel w&&w.getEntity(a.getUUID())==a&&w.getEntity(t.getUUID())==t
            &&!a.isBaby()&&!t.isBaby()&&!a.isPassenger()&&!a.isVehicle()&&!a.isSleeping()&&!a.isUsingItem()
            &&!a.isShiftKeyDown()&&a.hasLineOfSight(t)&&a.distanceToSqr(t)>=1D&&a.distanceToSqr(t)<=64D
            &&w.getNearestPlayer(a,64)==null&&w.getNearestPlayer(t,64)==null;
    }
    private static boolean hasProviderSlot(AbilitySlot s){
        if(s==null||s.isEmpty()||s.getSkill()==null)return false;
        String k=s.getSkill().getClass().getName();
        return k.equals(IMPL)||k.equals("com.github.hvnbael.trnightmare.ability.skill.unique.LemegetonSkill");
    }
    public static boolean before(ManasSkillInstance i,LivingEntity actor,DamageSource d,float amount,BooleanSupplier stock){
        var nested=ACTIVE.get();
        // The native provider previously had no slot for this invocation; no nested replay borrows our slot.
        if(nested!=null)return nested.a==actor&&nested.defense==i||stock.getAsBoolean();
        if(!Settings.enabled||!Settings.verifiedDefaults||!Settings.scopedVirtuosoCancel||Settings.legacyNativeAdapters
            ||!definition(i)||ScopedNightmareSlotReactions.occupied()||!Pin.EXACT||!(actor instanceof Mob a)
            ||!Float.isFinite(amount)||amount<=0F||d==null||!(d.getEntity() instanceof Mob t)||d.getDirectEntity()!=t
            ||!d.is(TensuraDamageTypes.SOUND_BLAST)||!(d instanceof TensuraDamageSource s)||s.tensura$getAbilityMode()!=0
            ||!pair(a,t))return stock.getAsBoolean();
        var in=s.tensura$getAbilityInstance();
        var mine=SkillAPI.getSkillsFrom(a);var theirs=SkillAPI.getSkillsFrom(t);
        if(!learned(mine,a,i,ID)||!learned(theirs,t,in,ScopedCoreMusician.ID)||i.isToggled()
            ||!i.isMastered(a)||i.onCoolDown(MODE)||!i.canInteractSkill(a)||!i.canActivateSkill(a,MODE)||!config(i)
            ||in.getCoolDown(0)!=1||!mine.getHeldSkills().isEmpty()||!theirs.getHeldSkills().isEmpty()||mine.getSkill(NIGHT).isPresent()
            ||!ScopedCoreMusician.exactVirtuosoContact(a,t,in,d))return stock.getAsBoolean();
        var b=TensuraStorages.getAbilityFrom(a);
        if(b==null||b.getAbilitySlots(b.getActivePreset()).stream().anyMatch(ScopedVirtuosoCancel::hasProviderSlot))return stock.getAsBoolean();
        var slot=NativeSlot.choose(a,i,MODE,true);if(slot==null||!slot.temporary())return stock.getAsBoolean();
        boolean[] veto={false},invoked={false};
        boolean ran=slot.perform(a,i,MODE,()->{
            var slots=b.getAbilitySlots(slot.preset());if(slot.index()<0||slot.index()>=slots.size())return false;
            var f=new Frame(a,t,mine,theirs,i,in,d,slot,slots.get(slot.index()));
            if(!f.live()||!f.matchesCooldowns()||f.original[0]!=1||f.original[SOURCE_MODES]!=0)return false;
            ACTIVE.set(f);
            try{
                invoked[0]=true;
                boolean keepDamage=stock.getAsBoolean();
                if(keepDamage||f.invalid||!f.entered||!f.mastery||f.stages!=SOURCE_MODES+1||!f.live()||!f.matchesCooldowns())return true;
                // Stock Manas setter only changes the exact list, active-tick flag and dirty bit; no opaque replacement object.
                // Commit only after the provider's actual veto and all four real requested operations were seen.
                f.inCommit=true;
                for(var write:f.commits){
                    if(!f.live()||!f.matchesCooldowns())return true;
                    write.run();f.committed++;
                    if(!f.matchesCooldowns())return true; // never roll back another writer's foreign result
                }
                veto[0]=f.live()&&ScopedCoreMusician.receiveVirtuosoCancel(a,t,in,d,FLOOR);
                return true;
            }finally{ACTIVE.remove();}
        });
        return ran&&veto[0]?false:invoked[0]||stock.getAsBoolean();
    }
    public static boolean entered(ManasSkillInstance i,LivingEntity holder,DamageSource d){
        var f=ACTIVE.get();if(f==null||f.a!=holder||f.defense!=i)return true;
        if(f.entered||f.d!=d||!f.live()||!f.matchesCooldowns()){f.invalid=true;return false;}
        f.entered=true;return true;
    }
    public static void mastery(ManasSkillInstance i,LivingEntity a,Runnable stock){
        var f=ACTIVE.get();
        if(f==null||f.a!=a||f.defense!=i){stock.run();return;}
        if(!f.entered||f.mastery||f.invalid||!f.live()||!f.matchesCooldowns()){f.invalid=true;return;}
        f.mastery=true;stock.run();
        if(!f.live()||!f.matchesCooldowns())f.invalid=true;
    }
    public static void cooldown(ManasSkillInstance receiver,int seconds,int mode,ManasSkillInstance i,LivingEntity a,Runnable stock){
        var f=ACTIVE.get();
        if(f==null||f.a!=a||f.defense!=i){stock.run();return;}
        int n=f.stages;
        boolean expected=n<SOURCE_MODES?receiver==f.incoming&&mode==n&&seconds==Math.max(f.original[n],FLOOR)
            :n==SOURCE_MODES&&receiver==f.defense&&mode==MODE&&seconds==RECHARGE;
        if(!expected||f.inCommit||!f.entered||!f.mastery||f.invalid||!f.live()||!f.matchesCooldowns()){
            f.invalid=true;return;
        }
        f.commits[n]=stock;f.stages++;
    }
    private ScopedVirtuosoCancel(){}
}
