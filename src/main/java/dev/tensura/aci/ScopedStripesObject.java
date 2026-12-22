package dev.tensura.aci;

import com.github.hvnbael.trnightmare.config.ability.skill.NightmareUniqueSkillConfig;
import com.github.hvnbael.trnightmare.main.ultimates.AstralLightHelper;
import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.manascore.skill.api.SkillEvents;
import io.github.manasmods.tensura.ability.SkillUtils;
import io.github.manasmods.tensura.ability.TensuraSkill;
import io.github.manasmods.tensura.damage.TensuraDamageHelper;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.entity.human.DwarfEntity;
import io.github.manasmods.tensura.entity.monster.BladeTigerEntity;
import io.github.manasmods.tensura.registry.skill.ResistanceSkills;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.storage.ability.AbilitySlot;
import io.github.manasmods.tensura.storage.ep.IExistence;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

/** Real paid Stripes Object press and one native defensive reaction. No Force or free mitigation. */
public final class ScopedStripesObject {
    public static final String IMPL="com.github.hvnbael.trnightmare.ability.skill.unique.StripesSkill";
    private static final ResourceLocation ID=ResourceLocation.parse("trnightmare:stripes");
    private static final String KEY="Object", OTHER="Force";
    private static final int MODE=1,SECONDS=10;
    private static final double COST=2000D;
    private static final float FACTOR=.5F;
    private static final class Pins {
        static final boolean EXACT=VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()
            &&OfflinePackProjectileProfile.matchesManifest("/aci/profiles/skeleton-250.sha256",68);
    }
    private static final class Decline extends RuntimeException{Decline(){super(null,null,false,false);}}
    private static final class Contact {
        final DwarfEntity a;final BladeTigerEntity d;final DamageSource s;final ServerLevel w;final long tick;
        LivingDamageEvent.Pre event;Changeable<Float> amount;
        boolean attempted;
        Contact(DwarfEntity a,BladeTigerEntity d,DamageSource s){
            this.a=a;this.d=d;this.s=s;w=(ServerLevel)a.level();tick=w.getGameTime();
        }
    }
    private static final class Lease {
        final Contact origin;final ManasSkillInstance i;final NativeSlot slot;final AbilitySlot placed;final Changeable<Float> amount;
        final IExistence existence;final double beforeMP,beforeAura;final float before;final boolean tagWasAbsent;
        CompoundTag tag;Runnable nativeMastery;
        boolean pressing,entered,offered,costing,auraWrite,paid,cooldown,calling,wrote,owned,foreign;
        Lease(Contact origin,ManasSkillInstance i,NativeSlot slot,AbilitySlot placed,float before,IExistence e){
            this.origin=origin;this.i=i;this.slot=slot;this.placed=placed;amount=origin.amount;this.before=before;existence=e;
            beforeMP=e.getMagicule();beforeAura=e.getAura();tagWasAbsent=i.getTag()==null;
        }
    }
    private static final ThreadLocal<Contact> CONTACT=new ThreadLocal<>();
    private static final ThreadLocal<Lease> ACTIVE=new ThreadLocal<>();
    private static final Map<ManasSkillInstance,Lease> OPEN=Collections.synchronizedMap(new IdentityHashMap<>());
    private static boolean enabled(){
        return Settings.enabled&&Settings.verifiedDefaults&&Settings.scopedStripesObject&&!Settings.legacyNativeAdapters&&Pins.EXACT;
    }
    private static boolean configured(){
        var r=(NightmareUniqueSkillConfig)ConfigRegistry.getConfig(NightmareUniqueSkillConfig.class);
        var c=r==null||r.Stripes==null?new NightmareUniqueSkillConfig.Stripes():r.Stripes;
        return c.magiculeCostObject==COST&&c.objectCooldown==SECONDS&&c.objectBlockPercentage==50F;
    }
    private static boolean source(DwarfEntity a,DamageSource s){
        return s!=null&&s.is(DamageTypes.MOB_ATTACK)&&s.isDirect()&&s.getEntity()==a&&s.getDirectEntity()==a
            &&s instanceof TensuraDamageSource t&&t.tensura$getAbilityInstance()==null&&TensuraDamageHelper.isPhysicalAttack(s)
            &&!TensuraDamageHelper.isTensuraMagic(s);
    }
    private static boolean paired(DwarfEntity a,BladeTigerEntity d,ServerLevel w){
        return enabled()&&w.getServer().isSameThread()&&a.getClass()==DwarfEntity.class&&d.getClass()==BladeTigerEntity.class
            &&a.level()==w&&d.level()==w&&w.getEntity(a.getUUID())==a&&w.getEntity(d.getUUID())==d
            &&a.isAlive()&&d.isAlive()&&!a.isInvulnerable()&&!d.isInvulnerable()&&a.getTarget()==d&&d.getTarget()==a
            &&a.canAttack(d)&&d.canAttack(a)&&!a.isAlliedTo(d)&&!d.isAlliedTo(a)&&a.distanceToSqr(d)<=16D&&a.hasLineOfSight(d)
            &&!a.isBaby()&&!d.isBaby()&&!a.isNoAi()&&!d.isNoAi()&&!a.isPassenger()&&!d.isPassenger()&&!a.isVehicle()&&!d.isVehicle()
            &&!a.isSleeping()&&!d.isSleeping()&&!a.isUsingItem()&&!d.isUsingItem()&&a.getMainHandItem().isEmpty()
            &&!a.isTame()&&!d.isTame()&&!d.hasInfiniteMaterials()&&!Combat.operatorDisabled(d)
            &&!NativeOrigins.changing(a)&&!NativeOrigins.changing(d)&&!StockCastOwnership.blocksAci(a)&&!StockCastOwnership.blocksAci(d)
            &&NativeOwnership.confirmedUnowned(a)&&NativeOwnership.confirmedUnowned(d)
            &&!AstralLightHelper.hasDirectiveImprint(d)&&!AstralLightHelper.hasDeepStorage(d)&&AstralLightHelper.getDirectiveSlot(d)==null;
    }
    private static boolean current(Contact m){
        return CONTACT.get()==m&&m.tick==m.w.getGameTime()&&source(m.a,m.s)&&paired(m.a,m.d,m.w)&&configured();
    }
    private static boolean noBits(ManasSkillInstance i){
        var n=i.getTag();return n==null||!n.contains(KEY)&&!n.getBoolean(OTHER);
    }
    private static boolean knows(Contact m,ManasSkillInstance i){
        if(i==null||!ID.equals(i.getSkillId())||i.getModes()!=2||!IMPL.equals(i.getSkill().getClass().getName())
            ||!(i.getSkill() instanceof TensuraSkill sk)||i.shouldRemove()||i.isTemporarySkill()||i.isSubInstance()||i.getParentSkill()!=null
            ||i.isToggled()||!Double.isFinite(i.getMastery())||i.getMastery()<0D||!i.canInteractSkill(m.d)||!i.canActivateSkill(m.d,MODE)
            ||!sk.canLearnSkill(i,m.d)||sk.getMagiculeCost(m.d,i,MODE)!=COST||sk.getAuraCost(m.d,i,MODE)!=0D
            ||SkillUtils.isSkillToggled(m.d,ResistanceSkills.PHYSICAL_ATTACK_RESISTANCE.get()))return false;
        var b=SkillAPI.getSkillsFrom(m.d);
        return b!=null&&b.getOwner()==m.d&&b.getSkill(ID).orElse(null)==i&&b.getHeldSkills().isEmpty();
    }
    private static boolean slot(Lease f){
        var s=TensuraStorages.getAbilityFrom(f.origin.d);
        if(s==null||s.getActivePreset()!=f.slot.preset())return false;
        var p=s.getAbilitySlots(f.slot.preset());
        return f.slot.index()>=0&&f.slot.index()<p.size()&&p.get(f.slot.index())==f.placed
            &&s.isAbilityInActivePreset(f.slot.index(),f.i.getSkill(),MODE);
    }
    private static boolean live(Lease f){
        return ACTIVE.get()==f&&!f.foreign&&current(f.origin)&&f.origin.amount==f.amount
            &&knows(f.origin,f.i)&&slot(f)&&TensuraStorages.getExistenceFrom(f.origin.d)==f.existence;
    }
    private static boolean before(Lease f){
        return live(f)&&f.amount.get()!=null&&f.amount.get().floatValue()==f.before;
    }
    private static boolean owned(Lease f){
        return f.owned&&!f.foreign&&f.tag!=null&&f.i.getTag()==f.tag&&f.tag.getBoolean(KEY)&&!f.tag.getBoolean(OTHER);
    }
    public static boolean melee(Entity actor,Entity target,DamageSource s,float amount,BooleanSupplier stock){
        if(CONTACT.get()!=null||ACTIVE.get()!=null||!enabled()||!(actor instanceof DwarfEntity a)||!(target instanceof BladeTigerEntity d)
            ||!Float.isFinite(amount)||amount<=0F||!(a.level() instanceof ServerLevel w)||!source(a,s)||!paired(a,d,w)
            ||!configured())return stock.getAsBoolean();
        var b=SkillAPI.getSkillsFrom(d);
        var i=b==null?null:b.getSkill(ID).orElse(null);
        if(i==null||!noBits(i)||i.onCoolDown(MODE))return stock.getAsBoolean();
        CONTACT.set(new Contact(a,d,s));
        try{return stock.getAsBoolean();}finally{CONTACT.remove();}
    }
    public static <T> T pre(LivingDamageEvent.Pre e,LivingEntity d,DamageSource s,Changeable<Float> amount,Supplier<T> stock){
        var m=CONTACT.get();
        if(m==null||m.attempted||m.amount!=null||m.d!=d||m.s!=s||e.getEntity()!=d||e.getSource()!=s
            ||amount==null||amount.get()==null||amount.get().floatValue()!=e.getNewDamage()||!current(m))return stock.get();
        m.amount=amount;m.event=e;
        try{return stock.get();}finally{m.event=null;m.amount=null;}
    }
    public static boolean incoming(ManasSkillInstance i,LivingEntity d,DamageSource s,Changeable<Float> amount,BooleanSupplier stock){
        var m=CONTACT.get();
        if(m==null||m.attempted||ACTIVE.get()!=null||m.d!=d||m.s!=s||m.amount==null||m.amount!=amount
            ||m.event==null||m.event.getEntity()!=d||m.event.getSource()!=s||!current(m)||!knows(m,i)||!noBits(i)||i.onCoolDown(MODE))
            return stock.getAsBoolean();
        Float n=amount.get();if(n==null||!Float.isFinite(n)||n<=0F||n>=d.getHealth())return stock.getAsBoolean();
        var ability=TensuraStorages.getAbilityFrom(d);
        if(ability==null||ability.isAbilityInActivePreset(i.getSkill()))return stock.getAsBoolean();
        var plan=NativeSlot.choose(m.d,i,MODE,true);
        if(plan==null||!plan.temporary()||plan.original().getSkill()!=null)return stock.getAsBoolean();
        m.attempted=true;
        boolean[] called={false}, result={true};
        plan.perform(m.d,i,MODE,()->{
            var book=TensuraStorages.getAbilityFrom(d);var e=TensuraStorages.getExistenceFrom(d);int key=plan.index();
            if(book==null||!current(m)||!knows(m,i)||!noBits(i)||i.onCoolDown(MODE)||book.getActivePreset()!=plan.preset()
                ||e==null||!Double.isFinite(e.getMagicule())||e.getMagicule()<COST||!Double.isFinite(e.getAura()))return false;
            var slots=book.getAbilitySlots(plan.preset());if(key<0||key>=slots.size())return false;
            var f=new Lease(m,i,plan,slots.get(key),n,e);
            ACTIVE.set(f);
            try{
                if(!before(f))return false;
                var token=Changeable.of(i);
                if(SkillEvents.ACTIVATE_SKILL.invoker().activateSkill(token,d,key,MODE).isFalse()||token.get()!=i
                    ||!before(f)||!noBits(i)||i.onCoolDown(MODE)||e.getMagicule()!=f.beforeMP||e.getAura()!=f.beforeAura)return false;
                f.pressing=true;
                try{i.onPressed(d,key,MODE);}catch(Decline ignored){return false;}finally{f.pressing=false;}
                if(!before(f)||!f.paid||!f.cooldown||!owned(f))return false;
                f.calling=true;called[0]=true;
                try{result[0]=stock.getAsBoolean();}finally{f.calling=false;}
                if(f.wrote&&f.nativeMastery!=null&&live(f)&&owned(f))f.nativeMastery.run();
                return result[0];
            }finally{try{close(f);}finally{ACTIVE.remove();}}
        });
        return called[0]?result[0]:stock.getAsBoolean();
    }
    private static void close(Lease f){
        synchronized(OPEN){
            if(OPEN.get(f.i)!=f)return;
            try{
                if(owned(f)){f.tag.remove(KEY);f.i.markDirty();}
                f.owned=false;
            }finally{OPEN.remove(f.i,f);}
        }
    }
    public static void press(ManasSkillInstance i,LivingEntity d,int key,int mode,Runnable stock){
        var f=ACTIVE.get();
        if(f==null||f.i!=i||f.origin.d!=d){stock.run();return;}
        if(!f.pressing||f.entered){
            close(f);f.foreign=true;stock.run();return;
        }
        if(key!=f.slot.index()||mode!=MODE||!before(f)||!noBits(i)||i.onCoolDown(MODE))throw new Decline();
        f.entered=true;stock.run();
    }
    public static boolean energy(LivingEntity d,ManasSkillInstance i,int mode,BooleanSupplier stock){
        var f=ACTIVE.get();if(f==null||f.i!=i||f.origin.d!=d||f.foreign)return stock.getAsBoolean();
        if(!f.pressing||!f.entered||f.offered||mode!=MODE||!before(f)||!noBits(i)
            ||f.existence.getMagicule()!=f.beforeMP||f.existence.getAura()!=f.beforeAura)throw new Decline();
        f.offered=true;f.costing=true;
        try{
            boolean denied=stock.getAsBoolean();
            return denied||!f.paid||f.existence.getMagicule()!=f.beforeMP-COST||f.existence.getAura()!=f.beforeAura;
        }finally{f.costing=false;}
    }
    public static void debit(LivingEntity d,IExistence e,double after,boolean mp,double aura,double magicule,Runnable stock){
        var f=ACTIVE.get();
        if(f==null||!f.costing||f.origin.d!=d||f.foreign){stock.run();return;}
        if(!before(f)||!f.pressing||!f.entered||e!=f.existence||aura!=0D||magicule!=COST||!noBits(f.i)
            ||e.getAura()!=f.beforeAura||e.getMagicule()!=f.beforeMP)throw new Decline();
        if(mp){
            if(f.paid||!f.auraWrite||after!=f.beforeMP-COST)throw new Decline();
            stock.run();f.paid=e.getMagicule()==after;
        }else{
            if(f.auraWrite||after!=f.beforeAura)throw new Decline();
            stock.run();f.auraWrite=true;
        }
    }
    public static void marker(ManasSkillInstance i,LivingEntity d,CompoundTag tag,String key,boolean on,Runnable stock){
        var f=ACTIVE.get();if(f==null||f.i!=i||f.origin.d!=d||f.foreign){stock.run();return;}
        if(!f.pressing||!f.entered||!f.paid||f.owned||!before(f)||!noBits(i)||tag!=i.getTag()||!KEY.equals(key)||!on)
            throw new Decline();
        synchronized(OPEN){
            if(OPEN.containsKey(i))throw new Decline();
            f.tag=tag;OPEN.put(i,f);
            // The stock CompoundTag writes the true bit. Only this new owned key is transient.
            stock.run();f.owned=tag.getBoolean(KEY);
        }
    }
    public static void cooldown(ManasSkillInstance i,LivingEntity d,int seconds,int mode,Runnable stock){
        var f=ACTIVE.get();if(f==null||f.i!=i||f.origin.d!=d||f.foreign){stock.run();return;}
        if(!f.pressing||!f.paid||f.cooldown||!before(f)||!owned(f)||seconds!=SECONDS||mode!=MODE||i.onCoolDown(MODE))
            throw new Decline();
        stock.run();f.cooldown=i.onCoolDown(MODE);
    }
    public static void mastery(ManasSkillInstance i,LivingEntity d,Runnable stock){
        var f=ACTIVE.get();if(f==null||f.i!=i||f.origin.d!=d||f.foreign){stock.run();return;}
        if(f.pressing&&f.paid&&before(f)&&f.nativeMastery==null)f.nativeMastery=stock;
    }
    public static boolean visible(ManasSkillInstance i,LivingEntity d,DamageSource s,Changeable<Float> amount,
            CompoundTag tag,String key,boolean stock){
        var f=OPEN.get(i);
        if(f==null||!KEY.equals(key)||tag!=f.tag||f.foreign)return stock;
        return stock&&f.origin.d==d&&f.origin.s==s&&f.amount==amount&&f.calling&&f.paid&&f.cooldown
            &&!f.wrote&&owned(f)&&before(f);
    }
    public static void scalar(ManasSkillInstance i,LivingEntity d,DamageSource s,Changeable<?> box,Object n,Runnable stock){
        var f=OPEN.get(i);if(f==null||f.foreign){stock.run();return;}
        if(f.origin.d!=d||f.origin.s!=s||f.amount!=box||!f.calling||!f.paid||!f.cooldown||f.wrote||!owned(f)||!before(f)
            ||!(n instanceof Float result)||result!=f.before*FACTOR)return;
        stock.run();f.wrote=true;
    }
    public static CompoundTag saved(ManasSkillInstance i,CompoundTag original,Supplier<CompoundTag> copy){
        synchronized(OPEN){
            var f=OPEN.get(i);var n=copy.get();
            if(f!=null&&f.tag==original&&owned(f))n.remove(KEY);
            return n;
        }
    }
    private ScopedStripesObject(){}
}
