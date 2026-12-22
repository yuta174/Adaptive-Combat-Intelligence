package dev.tensura.aci;

import com.github.hvnbael.trnightmare.ability.battlewill.ArtSupport;
import com.github.hvnbael.trnightmare.ability.skill.ultimate.hachiman.*;
import com.github.hvnbael.trnightmare.registry.ExtraSkills;
import dev.tensura.aci.mixin.ScopedHachimanAuraState;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.ability.TensuraSkill;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.storage.TensuraStorages;
import java.util.*;
import java.util.function.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Ravager;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/** Native Hachiman stack recording and aura for an unslotted child during an exact paid Rising Dragon. */
public final class ScopedHachimanAura {
    public static final String PKG="com.github.hvnbael.trnightmare.ability.skill.ultimate.hachiman.";
    private static final ResourceLocation PARENT=ResourceLocation.parse("trnightmare:hachiman"),
        AURA=ResourceLocation.parse("trnightmare:hachiman_aura_amplification"), RISING=ResourceLocation.parse("trnightmare:rising_dragon");
    private static final int WINDOW=600,LIMIT=32;
    public interface Woven {}
    private static final class Pin {
        static final boolean OK=VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()
            &&OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11);
    }
    private static final class Lease {
        final Mob a,t;final ManasSkillInstance parent,aura,art;final ServerLevel w;final HachimanBanner banner;
        final Map<UUID,Map<ResourceLocation,Long>> uses=new HashMap<>();
        Lease(Mob a,Mob t,ManasSkillInstance p,ManasSkillInstance u,ManasSkillInstance i){
            this.a=a;this.t=t;parent=p;aura=u;art=i;w=(ServerLevel)a.level();banner=HachimanCore.banner(a);
        }
        Map<ResourceLocation,Long> side(){return uses.get(a.getUUID());}
    }
    private static final class Offer {
        final Lease f;final int key;final long tick;
        boolean approved,observed,wrote;
        Offer(Lease f,int key){this.f=f;this.key=key;tick=f.w.getGameTime();}
    }
    private static final class Strike {
        final Lease f;final DamageSource source;boolean consumed;
        Strike(Lease f,DamageSource source){this.f=f;this.source=source;}
    }
    private static final class Read {
        final Strike s;boolean approved,read;
        Read(Strike s){this.s=s;}
    }
    private static final Map<Mob,Lease> OWNED=new IdentityHashMap<>();
    private static final ThreadLocal<Offer> ACTIVATING=new ThreadLocal<>(),COMMITTING=new ThreadLocal<>();
    private static final ThreadLocal<Strike> STRIKING=new ThreadLocal<>();
    private static final ThreadLocal<Read> READING=new ThreadLocal<>();
    private static final ThreadLocal<Boolean> BORROWING=new ThreadLocal<>();

    private static boolean enabled(){
        return Settings.enabled&&Settings.verifiedDefaults&&Settings.nightmaresMagic&&Settings.scopedHachimanAura
            &&!Settings.legacyNativeAdapters&&Pin.OK;
    }
    private static boolean learned(ManasSkillInstance i,ResourceLocation id,String type){
        return i!=null&&id.equals(i.getSkillId())&&i.getSkill().getClass().getName().equals(type)
            &&Double.isFinite(i.getMastery())&&i.getMastery()>=0&&!i.isTemporarySkill()&&!i.isSubInstance()&&!i.shouldRemove();
    }
    private static boolean config(){
        var c=HachimanCore.cfg();
        return c.auraWindowSeconds==30&&c.auraDamagePercentPerStack==6D&&c.auraBattlewillPercentPerStack==8D
            &&c.auraMaxStacks==10&&c.auraBannerWeight==2D&&c.bannerFamilyBonusPercent==15D;
    }
    private static boolean pair(Mob a,Mob t,ServerLevel w){
        return w.getServer().isSameThread()&&a.getClass()==GoblinEntity.class&&t.getClass()==Ravager.class
            &&a.level()==w&&t.level()==w&&w.getEntity(a.getUUID())==a&&w.getEntity(t.getUUID())==t
            &&a.getTarget()==t&&t.getTarget()==a&&a.isAlive()&&t.isAlive()&&!a.isRemoved()&&!t.isRemoved()
            &&!a.isNoAi()&&!t.isNoAi()&&!a.isPassenger()&&!t.isPassenger()&&!a.isInLiquid()&&!t.isInLiquid()
            &&!t.isInvulnerable()&&t.isPickable()&&ArtSupport.validTarget(a,t)&&Combat.eligibleBaseDelayedAttack(a,t)
            &&!StockCastOwnership.blocksAci(a)&&!StockCastOwnership.blocksAci(t)&&!NativeOrigins.changing(a)&&!NativeOrigins.changing(t)
            &&!SerpentLance.summoned(a)&&!SerpentLance.summoned(t)&&NativeOwnership.confirmedUnowned(a)
            &&NativeOwnership.confirmedUnowned(t)&&NativeOwnership.singleOwnerLane(a,t,null)
            &&w.getNearestPlayer(a,40)==null&&w.getNearestPlayer(t,40)==null;
    }
    private static boolean foreign(Lease f){
        return HachimanCore.releasing()||HachimanCore.inDuel(f.a.getUUID())||HachimanCore.inDuel(f.t.getUUID())
            ||ScopedHachimanAuraState.uses().containsKey(f.a.getUUID())||ScopedHachimanAuraState.banks().containsKey(f.a.getUUID())
            ||ScopedHachimanAuraState.banks().containsKey(f.t.getUUID())||!ScopedHachimanAuraState.releases().isEmpty()
            ||HachimanCore.slotted(f.a,ExtraSkills.HACHIMAN_SHEATHE)!=null;
    }
    private static boolean valid(Lease f){
        if(!enabled()||!pair(f.a,f.t,f.w)||!config()||foreign(f)||HachimanCore.held(f.a)!=f.parent
            ||f.parent.getTag()==null||HachimanCore.banner(f.a)!=f.banner||f.parent.shouldRemove()||f.art.shouldRemove()||f.aura.shouldRemove()
            ||!f.aura.canInteractSkill(f.a)||!f.aura.canActivateSkill(f.a,0)||!f.art.canInteractSkill(f.a))return false;
        var b=SkillAPI.getSkillsFrom(f.a);var book=TensuraStorages.getAbilityFrom(f.a);
        return b!=null&&book!=null&&b.getSkill(PARENT).orElse(null)==f.parent&&b.getSkill(AURA).orElse(null)==f.aura
            &&b.getSkill(RISING).orElse(null)==f.art&&HachimanCore.slotted(f.a,ExtraSkills.HACHIMAN_AURA)==null
            &&!book.isAbilityInActivePreset(f.aura.getSkill());
    }
    private static Lease draft(Mob a,Mob t,ManasSkillInstance art){
        if(!enabled()||!(a.level() instanceof ServerLevel w)||!pair(a,t,w)||!RISING.equals(art.getSkillId())
            ||OWNED.size()>=LIMIT&&!OWNED.containsKey(a))return null;
        var b=SkillAPI.getSkillsFrom(a);if(b==null||b.getSkill(RISING).orElse(null)!=art)return null;
        var p=b.getSkill(PARENT).orElse(null);var u=b.getSkill(AURA).orElse(null);
        if(!learned(p,PARENT,PKG+"HachimanSkill")||p.getTag()==null||!learned(u,AURA,PKG+"HachimanAuraSkill")
            ||!(u.getSkill() instanceof Woven)||!(u.getSkill() instanceof TensuraSkill s)||u.getModes()!=1||u.getParentSkill()!=null
            ||u.getTag()==null||!u.getTag().getBoolean("CannotCopy")||u.isToggled()||u.onCoolDown(0)
            ||s.getAuraCost(a,u,0)!=0D||s.getMagiculeCost(a,u,0)!=0D||!s.canBeSlotted(u,a,0))return null;
        var old=OWNED.get(a);
        if(old!=null&&(old.t!=t||old.art!=art||old.parent!=p||old.aura!=u||!owns(old))){
            OWNED.remove(a,old);old=null;
        }
        var f=old==null?new Lease(a,t,p,u,art):old;
        double raw=60D+ArtSupport.attack(a);
        return valid(f)&&fits(f,(float)raw)?f:null;
    }
    private static float amplified(Lease f,float raw){
        boolean same=HachimanBanner.familyOf(RISING)==f.banner;
        int stacks=same?2:1; // exactly one distinct native move can write this slice
        double factor=1D+(stacks*6D)/100D;factor+=(stacks*8D)/100D;if(same)factor+=15D/100D;
        return (float)(raw*factor);
    }
    private static boolean fits(Lease f,float raw){
        float n=amplified(f,raw);
        return Float.isFinite(raw)&&raw>0F&&Float.isFinite(n)&&n>raw&&f.t.getHealth()>n;
    }
    private static boolean owns(Lease f){
        if(!valid(f))return false;
        var map=f.side();if(map==null||map.size()!=1)return false;
        var time=map.get(RISING);return time!=null&&time<=f.w.getGameTime()&&f.w.getGameTime()-time<=WINDOW;
    }
    static boolean record(Mob a,Mob t,ManasSkillInstance i,int key,BooleanSupplier nativePress){
        if(ACTIVATING.get()!=null||COMMITTING.get()!=null)return nativePress.getAsBoolean();
        var f=draft(a,t,i);if(f==null)return nativePress.getAsBoolean();
        var offer=new Offer(f,key);ACTIVATING.set(offer);
        boolean armed;
        try{armed=nativePress.getAsBoolean();}finally{ACTIVATING.remove();}
        if(!armed||!offer.observed||f.w.getGameTime()!=offer.tick||!valid(f)||!outer(offer))return armed;
        COMMITTING.set(offer);
        try{
            // The original activation called this exact native recorder. Only commit after paid/scheduled/armed.
            HachimanCore.recordUse(a,RISING);
            var values=f.side();
            if(offer.wrote&&values!=null&&values.size()==1&&Long.valueOf(offer.tick).equals(values.get(RISING)))OWNED.put(a,f);
        }finally{COMMITTING.remove();}
        return armed;
    }
    private static boolean outer(Offer x){
        var f=x.f;var book=TensuraStorages.getAbilityFrom(f.a);
        return book!=null&&x.key>=0&&book.isAbilityInActivePreset(x.key,f.art.getSkill(),0);
    }
    private static ManasSkillInstance borrow(Lease f,Offer outer,Supplier<ManasSkillInstance> nativeRead){
        if(BORROWING.get()!=null||!valid(f)||outer!=null&&!outer(outer))return nativeRead.get();
        var b=TensuraStorages.getAbilityFrom(f.a);var loan=NativeSlot.choose(f.a,f.aura,0,true);
        if(loan==null||!loan.temporary()||loan.original().getSkill()!=null||outer!=null&&loan.index()==outer.key)return nativeRead.get();
        var slots=b.getAbilitySlots(loan.preset());var savedOuter=outer==null?null:slots.get(outer.key);
        var answer=new ManasSkillInstance[1];BORROWING.set(Boolean.TRUE);
        try{
            boolean read=loan.perform(f.a,f.aura,0,()->{
                if(outer!=null&&slots.get(outer.key)!=savedOuter||!b.isAbilityInActivePreset(loan.index(),f.aura.getSkill(),0))return false;
                answer[0]=nativeRead.get();return true;
            });
            return read&&answer[0]==f.aura&&b==TensuraStorages.getAbilityFrom(f.a)&&b.getActivePreset()==loan.preset()
                &&slots==b.getAbilitySlots(loan.preset())&&slots.get(loan.index())==loan.original()
                &&(outer==null||slots.get(outer.key)==savedOuter&&outer(outer))&&valid(f)?f.aura:null;
        }finally{BORROWING.remove();}
    }
    public static ManasSkillInstance onActivateSlot(LivingEntity source,DeferredHolder<?,?> h,ManasSkillInstance i,int m,
        Supplier<ManasSkillInstance> stock){
        var q=ACTIVATING.get();
        if(q==null||h!=ExtraSkills.HACHIMAN_AURA||q.f.a!=source||q.f.art!=i||m!=0||q.approved
            ||q.f.w.getGameTime()!=q.tick||!outer(q)||!valid(q.f))return stock.get();
        var chosen=borrow(q.f,q,stock);q.approved=chosen==q.f.aura;return chosen;
    }
    public static void requested(LivingEntity a,ResourceLocation id,Runnable stock){
        var q=ACTIVATING.get();
        if(q==null||q.f.a!=a||!RISING.equals(id)||!q.approved){stock.run();return;}
        if(!q.observed&&q.f.w.getGameTime()==q.tick&&outer(q)&&valid(q.f))q.observed=true;
    }
    public static Object nativeMap(Map<?,?> map,Object key,LivingEntity a,ResourceLocation id,
        Function<Map<?,?>,Object> stock){
        var x=COMMITTING.get();if(x==null||x.f.a!=a||!RISING.equals(id))return stock.apply(map);
        if(x.wrote||map!=ScopedHachimanAuraState.uses()||!a.getUUID().equals(key)||!outer(x)||!valid(x.f)
            ||!x.observed||x.f.w.getGameTime()!=x.tick)return new HashMap<>(); // no visible global writer
        x.wrote=true;return stock.apply(x.f.uses);
    }
    static boolean damage(Mob a,Mob t,ManasSkillInstance i,DamageSource d,BooleanSupplier stock){
        if(OWNED.isEmpty()||STRIKING.get()!=null)return stock.getAsBoolean();
        var f=OWNED.get(a);if(f==null||f.t!=t||f.art!=i||!owns(f)||d.getEntity()!=a||d.getDirectEntity()!=a
            ||!d.is(DamageTypes.MOB_ATTACK)||!(d instanceof TensuraDamageSource tc)||tc.tensura$getAbilityInstance()!=i
            ||tc.tensura$getAbilityMode()!=0)return stock.getAsBoolean();
        STRIKING.set(new Strike(f,d));
        try{return stock.getAsBoolean();}finally{STRIKING.remove();}
    }
    public static float amplify(LivingEntity a,DamageSource d,float n,LivingIncomingDamageEvent e,Supplier<Float> stock){
        var s=STRIKING.get();
        if(s==null||s.consumed||READING.get()!=null||a!=s.f.a||d!=s.source||e.getEntity()!=s.f.t||e.getSource()!=d||e.isCanceled()
            ||!owns(s.f)||!fits(s.f,n))return stock.get();
        var q=new Read(s);READING.set(q);
        try{
            float changed=stock.get();
            if(!q.read)return changed;
            s.consumed=true;
            return !owns(s.f)||!q.approved||changed!=amplified(s.f,n)?n:changed;
        }finally{READING.remove();}
    }
    public static ManasSkillInstance amplifierSlot(LivingEntity a,DeferredHolder<?,?> h,DamageSource d,
        Supplier<ManasSkillInstance> stock){
        var q=READING.get();
        if(q==null||q.s.f.a!=a||q.s.source!=d||h!=ExtraSkills.HACHIMAN_AURA||q.approved||!owns(q.s.f))return stock.get();
        var answer=borrow(q.s.f,null,stock);q.approved=answer==q.s.f.aura;return answer;
    }
    public static Object nativeRead(Map<?,?> map,Object id,LivingEntity a,Supplier<Object> stock){
        var q=READING.get();
        if(q==null||!q.approved||q.read||a!=q.s.f.a||!a.getUUID().equals(id)||map!=ScopedHachimanAuraState.uses()||!owns(q.s.f))
            return stock.get();
        q.read=true;return q.s.f.side();
    }
    static void post(ServerTickEvent.Post e){
        if(OWNED.isEmpty())return;
        OWNED.entrySet().removeIf(row->row.getValue().w.getServer()==e.getServer()&&!owns(row.getValue()));
    }
    static void leave(EntityLeaveLevelEvent e){
        if(OWNED.isEmpty()||!(e.getLevel() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        OWNED.entrySet().removeIf(row->{var f=row.getValue();return f.w==w&&(e.getEntity()==f.a||e.getEntity()==f.t);});
    }
    static void stop(ServerStoppedEvent e){OWNED.entrySet().removeIf(row->row.getValue().w.getServer()==e.getServer());}
    private ScopedHachimanAura(){}
}
