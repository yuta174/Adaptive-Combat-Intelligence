package dev.tensura.aci;

import net.minecraft.world.entity.Entity;

import io.github.manasmods.manascore.skill.api.ManasSkill;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.manascore.skill.impl.SkillStorage;
import io.github.manasmods.manascore.skill.impl.TickingSkill;
import io.github.manasmods.tensura.ability.TensuraSkill;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.storage.TensuraStorages;
import java.lang.ref.WeakReference;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/** Native Malleable mode 1 on a recently and genuinely wounded NPC; no ability input substituted. */
public enum ScopedMysticHarden implements AciApi.Adapter {
    INPUT;
    public interface Woven {}
    public static final String IMPL="io.github.Memoires.mysticism.ability.skill.unique.MalleableSkill";
    private static final ResourceLocation ID=ResourceLocation.parse("mysticism:malleable");
    private static final int MODE=1,DURATION=200,MAX_ACTIVE=12;
    private static final ThreadLocal<Flow> FRAME=new ThreadLocal<>();
    private static final ThreadLocal<Removing> REMOVING=new ThreadLocal<>();
    private static final IdentityHashMap<Mob,Flow> FLOWS=new IdentityHashMap<>();
    private static final WeakHashMap<TickingSkill,Boolean> OWNED_HELD=new WeakHashMap<>();
    private static final WeakHashMap<Mob,Wound> WOUNDS=new WeakHashMap<>();
    private record Wound(WeakReference<Mob> foe,ServerLevel level,float damage,long tick){}
    private record Removing(LivingEntity a,MobEffectInstance effect,Flow owner){}
    private static final class Declined extends RuntimeException{
        static final Declined ONLY=new Declined();
        private Declined(){super(null,null,false,false);}
    }
    private static final class Pin{
        static final boolean EXACT=pinned();
        private static boolean pinned(){
            try{return OfflinePackProjectileProfile.matches()&&VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()
                &&NightmareDiscovery.hasDigest("mysticism","61e98fe4666cb2baa35396dca7d4e1bb7e41069f2ddfc4af9799b2bb5eb442d3");}
            catch(java.io.IOException|java.security.GeneralSecurityException|RuntimeException|LinkageError x){return false;}
        }
    }
    private static final class Flow{
        final Mob a,t;final ServerLevel w;final ManasSkillInstance i;final SkillStorage book;final NativeSlot slot;
        final long born;final double armorBefore;
        final AttributeInstance atk,move,armor;
        final IdentityHashMap<AttributeInstance,AttributeModifier> mods=new IdentityHashMap<>();
        MobEffectInstance regen,resist;TickingSkill h;
        io.github.manasmods.tensura.storage.ability.AbilitySlot borrowed;
        int tick=-1;
        boolean stored,entered,armed,held,ending,release,releaseStoreEntered,releaseEntered,released,revoked,cooldown;
        Flow(Mob a,Mob t,ManasSkillInstance i,SkillStorage book,NativeSlot slot){
            this.a=a;this.t=t;this.i=i;this.book=book;this.slot=slot;w=(ServerLevel)a.level();born=w.getGameTime();
            atk=a.getAttribute(Attributes.ATTACK_DAMAGE);move=a.getAttribute(Attributes.MOVEMENT_SPEED);
            armor=a.getAttribute(Attributes.ARMOR);armorBefore=armor.getValue();
        }
        boolean storage(){
            return a.level()==w&&w.getServer().isSameThread()&&w.getEntity(a.getUUID())==a&&a.isAlive()&&!a.isRemoved()
                &&SkillAPI.getSkillsFrom(a)==book&&book.getSkill(ID).orElse(null)==i&&i.getOwningStorage()==book;
        }
        boolean inSlot(){
            var s=TensuraStorages.getAbilityFrom(a);
            if(!storage()||s==null||s.getActivePreset()!=slot.preset()||!s.isAbilityInActivePreset(slot.index(),i.getSkill(),MODE))return false;
            var slots=s.getAbilitySlots(slot.preset());
            return slot.index()>=0&&slot.index()<slots.size()&&(borrowed==null||slots.get(slot.index())==borrowed);
        }
        boolean window(){
            if(borrowed!=null||!inSlot())return false;
            borrowed=TensuraStorages.getAbilityFrom(a).getAbilitySlots(slot.preset()).get(slot.index());
            return borrowed!=null;
        }
        boolean ownH(){return h!=null&&book.getHeldSkills().stream().anyMatch(x->x==h)&&h.matches(i.getSkill(),MODE,slot.index());}
        boolean hasMods(){
            return mods.size()==3&&mods.keySet().stream().allMatch(x->x.getModifier(ID)==mods.get(x))
                &&a.getAttribute(Attributes.ATTACK_DAMAGE)==atk&&a.getAttribute(Attributes.MOVEMENT_SPEED)==move
                &&a.getAttribute(Attributes.ARMOR)==armor&&atk.getValue()==0D&&move.getValue()==0D
                &&Math.abs(armor.getValue()-armorBefore-10D)<1e-6D;
        }
    }
    private static boolean enabled(){
        return Settings.enabled&&Settings.verifiedDefaults&&!Settings.legacyNativeAdapters&&Settings.scopedMysticHarden&&Pin.EXACT;
    }
    static ScopedMysticHarden adapter(ManasSkillInstance i){
        return enabled()&&i!=null&&ID.equals(i.getSkillId())&&i.getModes()==3&&i.getSkill() instanceof Woven
            &&i.getSkill() instanceof TensuraSkill k&&IMPL.equals(k.getClass().getName())&&"malleable.harden".equals(k.getModeId(i,MODE))?INPUT:null;
    }
    private static boolean tune(Mob a,ManasSkillInstance i){
        if(!(i.getSkill() instanceof TensuraSkill k)||k.getMagiculeCost(a,i,MODE)!=0D||k.getAuraCost(a,i,MODE)!=0D)return false;
        try{
            var c=k.getClass().getField("CONFIG").get(null);if(c==null)return false;var z=c.getClass();
            return z.getField("maximumHardenDuration").getInt(c)==DURATION&&z.getField("maximumHardenDurationMastery").getInt(c)==300
                &&z.getField("regenerationLevel").getInt(c)==5&&z.getField("resistanceLevel").getInt(c)==2
                &&z.getField("hardenShouldDisableAttack").getBoolean(c)&&z.getField("hardenShouldDisableMovement").getBoolean(c)
                &&z.getField("hardenArmorPoints").getInt(c)==10&&z.getField("hardenCooldown").getInt(c)==120
                &&z.getField("hardenCooldownMastered").getInt(c)==60;
        }catch(ReflectiveOperationException|RuntimeException|LinkageError x){return false;}
    }
    private static Mob foe(Mob a){return a.getTarget() instanceof Mob t?t:null;}
    private static boolean pair(Mob a,Mob t){
        return a!=null&&t!=null&&a.getClass()==GoblinEntity.class&&t.getClass()==Zombie.class
            &&a.level() instanceof ServerLevel w&&w.getServer().isSameThread()&&t.level()==w
            &&w.getEntity(a.getUUID())==a&&w.getEntity(t.getUUID())==t&&a.isAlive()&&t.isAlive()&&!a.isRemoved()&&!t.isRemoved()
            &&a.getTarget()==t&&t.getTarget()==a&&a.canAttack(t)&&t.canAttack(a)&&a.hasLineOfSight(t)
            &&a.distanceToSqr(t)<=16D&&a.onGround()&&t.onGround()&&!a.isBaby()&&!t.isBaby()&&!a.isNoAi()&&!t.isNoAi()
            &&!a.isPassenger()&&!a.isVehicle()&&!t.isPassenger()&&!t.isVehicle()&&!a.isShiftKeyDown()&&!a.isSleeping()&&!a.isUsingItem()
            &&!a.isInLiquid()&&!t.isInLiquid()&&!t.isInvulnerable()&&t.getActiveEffects().isEmpty()
            &&!StockCastOwnership.blocksAci(a)&&NativeOwnership.confirmedUnowned(a)&&NativeOwnership.confirmedUnowned(t)
            &&NativeOwnership.singleOwnerLane(a,t,null)&&!NativeOrigins.changing(a)&&!NativeOrigins.changing(t)
            &&!SerpentLance.summoned(a)&&!SerpentLance.summoned(t)&&Combat.ordinaryMovementMob(a)
            &&Combat.eligibleBaseDelayedAttack(a,t)&&w.getNearestPlayer(a,64)==null&&w.getNearestPlayer(t,64)==null;
    }
    private static boolean learned(Mob a,ManasSkillInstance i){
        if(adapter(i)==null||i.isTemporarySkill()||i.isSubInstance()||i.shouldRemove()||i.isToggled()||!i.canInteractSkill(a)
            ||!Double.isFinite(i.getMastery())||i.getMastery()<0D||i.getTag()!=null&&i.getTag().getBoolean("AlchemyActive")||!tune(a,i))return false;
        var book=SkillAPI.getSkillsFrom(a);
        return book!=null&&i.getOwningStorage()==book&&book.getSkill(ID).orElse(null)==i;
    }
    private static boolean source(Mob t,DamageSource d){
        return t!=null&&d!=null&&d.is(DamageTypes.MOB_ATTACK)&&d.getEntity()==t&&d.getDirectEntity()==t;
    }
    private static boolean clean(Holder<net.minecraft.world.entity.ai.attributes.Attribute> h,Mob a){
        var x=a.getAttribute(h);return x!=null&&Double.isFinite(x.getValue())&&x.getModifier(ID)==null;
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        var f=FLOWS.get(a);
        if(f!=null)return FRAME.get()==f&&!f.entered&&committing(f);
        Mob t=foe(a);
        if(FLOWS.size()>=MAX_ACTIVE||!pair(a,t)||!learned(a,i)||i.isMastered(a)||!i.canActivateSkill(a,MODE)||i.onCoolDown(MODE)
            ||a.getHealth()<=3F||a.getHealth()>a.getMaxHealth()*.85F||!a.getActiveEffects().isEmpty()||a.getAbsorptionAmount()!=0F
            ||!clean(Attributes.ARMOR,a)||!clean(Attributes.ATTACK_DAMAGE,a)||!clean(Attributes.MOVEMENT_SPEED,a)
            ||a.getAttributeValue(Attributes.ARMOR)>4D||a.getAttributeValue(Attributes.ATTACK_DAMAGE)<=0D
            ||a.getAttributeValue(Attributes.MOVEMENT_SPEED)<=0D)return false;
        var saved=WOUNDS.get(a);
        return saved!=null&&saved.level==a.level()&&saved.foe.get()==t&&saved.damage>0&&saved.damage<=12F
            &&a.level().getGameTime()-saved.tick<=40;
    }
    public AciApi.Role role(){return AciApi.Role.BUFF;}
    public int mode(){return MODE;}
    public int castTicks(Mob a,ManasSkillInstance i){return DURATION;}
    public double priority(){return 75D;}
    public double range(Mob a,ManasSkillInstance i){return 4D;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a;}
    public boolean selfOnly(){return true;}
    public boolean defensive(){return true;}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return t==a&&candidate(a,i);}
    static boolean aim(Mob a,LivingEntity t,ManasSkillInstance i){return t==a&&candidate(a,i);}
    private static boolean scene(Flow f){
        return !f.revoked&&!f.ending&&FLOWS.get(f.a)==f&&pair(f.a,f.t)&&learned(f.a,f.i)&&!f.i.isMastered(f.a)
            &&f.w.getGameTime()-f.born<=DURATION+4L&&f.a.getAbsorptionAmount()==0F
            &&f.a.getActiveEffects().stream().allMatch(e->e==f.regen||e==f.resist);
    }
    private static boolean committing(Flow f){return scene(f)&&f.inSlot()&&f.w.getGameTime()==f.born;}
    private static Flow frame(LivingEntity a){var f=FRAME.get();return f!=null&&f.a==a?f:null;}
    public static boolean scoped(LivingEntity a){return frame(a)!=null;}
    public static boolean managed(LivingEntity a){return scoped(a)||FLOWS.containsKey(a);}
    static boolean owner(Object owner){return owner instanceof Flow;}
    private static boolean owns(Flow f,MobEffectInstance effect){
        return effect!=null&&f.a.getEffect(effect.getEffect())==effect&&ScopedNightmareHybridStatus.hardenOwned(f,effect);
    }
    private static boolean wantsHold(Flow f,int age){
        if(!scene(f)||!f.ownH()||f.book.getHeldSkills().size()!=1||!f.hasMods()||f.i.onCoolDown(MODE))return false;
        if(age>=DURATION)return true; // already naturally expired on this entity tick ordering
        return owns(f,f.regen)&&owns(f,f.resist);
    }
    static boolean press(Mob a,LivingEntity target,ManasSkillInstance i,SkillStorage book,NativeSlot slot,BooleanSupplier stock){
        if(FRAME.get()!=null||target!=a||!slot.temporary()||!candidate(a,i)||!book.getHeldSkills().isEmpty())return false;
        var f=new Flow(a,foe(a),i,book,slot);
        FLOWS.put(a,f);FRAME.set(f);
        boolean keep=false;
        try{
            if(!f.window()||!stock.getAsBoolean()||!f.entered||!f.ownH()||f.h.getDuration()!=0
                ||!committing(f)||!f.hasMods()||!owns(f,f.regen)||!owns(f,f.resist))return false;
            WOUNDS.remove(a);return keep=f.armed=true;
        }catch(Declined bad){return false;}
        finally{
            if(!keep){finishHere(f);retire(f);}
            f.borrowed=null;FRAME.remove();
        }
    }
    public static boolean storage(LivingEntity a,ManasSkillInstance i,int key,int mode,BooleanSupplier stock){
        var f=frame(a);
        if(f==null){
            var active=FLOWS.get(a);return (active==null||active.i.getSkill()!=i.getSkill())&&stock.getAsBoolean();
        }
        if(f.stored||f.i!=i||key!=f.slot.index()||mode!=MODE||!committing(f)||!f.book.getHeldSkills().isEmpty())return false;
        f.stored=true;return stock.getAsBoolean();
    }
    public static void pressBody(LivingEntity a,ManasSkillInstance i,int key,int mode,Runnable stock){
        var f=frame(a);if(f==null){stock.run();return;}
        if(!f.stored||f.entered||f.i!=i||key!=f.slot.index()||mode!=MODE||!committing(f))throw Declined.ONLY;
        f.entered=true;stock.run();
    }
    public static boolean status(LivingEntity a,LivingEntity t,MobEffectInstance e,Entity source,ManasSkill skill,int mode,BooleanSupplier stock){
        var f=frame(a);if(f==null)return stock.getAsBoolean();
        boolean regen=e.is(MobEffects.REGENERATION),resist=e.is(MobEffects.DAMAGE_RESISTANCE);
        if(!f.entered||f.armed||f.i.getSkill()!=skill||mode!=MODE||t!=a||source!=a||!committing(f)
            ||e.getDuration()!=DURATION||e.isAmbient()||!e.isVisible()||!e.showIcon()
            ||!regen&&!resist||regen&&(f.regen!=null||e.getAmplifier()!=4)||resist&&(f.resist!=null||e.getAmplifier()!=1)
            ||a.hasEffect(e.getEffect()))return false;
        if(regen)f.regen=e;else f.resist=e;
        boolean placed=ScopedNightmareHybridStatus.harden(f,a,e,skill,()->scene(f)&&(!f.armed||f.ownH()),stock);
        if(!placed){if(regen)f.regen=null;else f.resist=null;}
        return placed;
    }
    public static void heldEntry(LivingEntity a,ManasSkill skill,int key,int mode,Runnable stock){
        var f=frame(a);if(f==null){stock.run();return;}
        if(!f.entered||f.armed||f.h!=null||f.i.getSkill()!=skill||key!=f.slot.index()||mode!=MODE||!committing(f)
            ||!owns(f,f.regen)||!owns(f,f.resist)||!f.hasMods()||!f.book.getHeldSkills().isEmpty())throw Declined.ONLY;
        stock.run();
        if(f.book.getHeldSkills().size()!=1)throw Declined.ONLY;
        var h=f.book.getHeldSkills().getFirst();
        if(!h.matches(skill,MODE,key)||h.getDuration()!=0)throw Declined.ONLY;
        f.h=h;OWNED_HELD.put(h,true);
    }
    public static boolean attributeRemove(LivingEntity a,ManasSkillInstance i,int mode,AttributeInstance attr,
            ResourceLocation key,boolean adding,BooleanSupplier stock){
        var f=frame(a);if(f==null)return stock.getAsBoolean();
        if(f.i!=i||mode!=MODE||!ID.equals(key)||attr!=f.atk&&attr!=f.move&&attr!=f.armor)throw Declined.ONLY;
        if(adding){
            if(!committing(f)||attr.getModifier(ID)!=null)throw Declined.ONLY;
            return false; // do not remove anything to create the lease
        }
        return f.release&&f.mods.get(attr)!=null&&attr.getModifier(ID)==f.mods.get(attr)&&stock.getAsBoolean();
    }
    public static void attributeAdd(LivingEntity a,ManasSkillInstance i,int mode,AttributeInstance attr,AttributeModifier m,Runnable stock){
        var f=frame(a);if(f==null){stock.run();return;}
        if(!f.entered||f.armed||f.i!=i||mode!=MODE||!committing(f)||m==null||!ID.equals(m.id())
            ||attr.getModifier(ID)!=null||f.mods.containsKey(attr)||attr!=f.atk&&attr!=f.move&&attr!=f.armor
            ||attr==f.armor&&(m.amount()!=10D||m.operation()!=AttributeModifier.Operation.ADD_VALUE)
            ||attr!=f.armor&&(m.amount()!=-1D||m.operation()!=AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL))throw Declined.ONLY;
        f.mods.put(attr,m);stock.run();
    }
    static boolean held(Mob a,ManasSkillInstance i,SkillStorage book,TickingSkill h,int age){
        var f=FLOWS.get(a);
        if(FRAME.get()!=null||f==null||f.i!=i||f.book!=book||f.h!=h||age!=f.tick+1||age<0||age>DURATION||!f.window())return false;
        FRAME.set(f);
        boolean keep=false;
        try{
            if(!wantsHold(f,age))return false;
            f.tick=age;f.held=true;
            boolean nativeKeep;
            try{nativeKeep=i.onHeld(a,age,MODE);}finally{f.held=false;}
            return keep=nativeKeep&&age<DURATION&&wantsHold(f,age);
        }catch(Declined x){return false;}
        finally{
            if(!keep){finishHere(f);retire(f);}
            f.borrowed=null;FRAME.remove();
        }
    }
    public static boolean heldBody(LivingEntity a,ManasSkillInstance i,int age,int mode,BooleanSupplier stock){
        var f=frame(a);if(f==null){var existing=FLOWS.get(a);return existing!=null&&existing.i==i&&mode==MODE?false:stock.getAsBoolean();}
        return f.held&&f.i==i&&f.tick==age&&mode==MODE&&!f.ending&&f.ownH()&&f.inSlot()&&stock.getAsBoolean();
    }
    private static void finishHere(Flow f){
        if(f.ending||!f.armed||!f.ownH()||!f.inSlot()||!learned(f.a,f.i))return;
        f.ending=true;f.release=true;
        try{f.book.handleSkillRelease(f.i,f.slot.index(),MODE,true);}
        catch(Declined ignored){}finally{f.release=false;}
    }
    static void finish(Mob a){
        var f=FLOWS.get(a);if(f==null)return;
        if(FRAME.get()!=null){if(FRAME.get()==f){finishHere(f);retire(f);}return;}
        try{
            if(f.storage()&&f.ownH()&&learned(a,f.i)&&!StockCastOwnership.blocksAci(a)){
                f.slot.perform(a,f.i,MODE,()->{
                    if(!f.window())return false;
                    FRAME.set(f);try{finishHere(f);return f.released&&f.cooldown;}finally{f.borrowed=null;FRAME.remove();}
                });
            }
        }finally{retire(f);}
    }
    private static void retire(Flow f){
        FLOWS.remove(f.a,f);f.ending=true;f.revoked=true;
        if(f.h!=null)f.book.getHeldSkills().removeIf(h->h==f.h);
        f.mods.forEach((attr,m)->{if(attr.getModifier(ID)==m)attr.removeModifier(ID);});
        ScopedNightmareHybridStatus.revoke(f);
    }
    public static void nativeCleanup(TickingSkill h,LivingEntity a,Runnable stock){
        if(!OWNED_HELD.containsKey(h)){stock.run();return;}
        if(a instanceof Mob m){var f=FLOWS.get(m);if(f!=null&&f.h==h)finish(m);}
    }
    public static void releaseStore(LivingEntity a,ManasSkillInstance i,int key,int mode,Runnable stock){
        var f=frame(a);
        if(f==null){
            var active=FLOWS.get(a);
            if(active!=null&&i!=null&&active.i.getSkill()==i.getSkill()){
                if(a==active.a&&mode==MODE)finish(active.a); // stock external release requests terminate our exact lease
                return;
            }
            stock.run();return;
        }
        if(f.release&&!f.releaseStoreEntered&&f.i==i&&key==f.slot.index()&&mode==MODE&&f.inSlot()&&f.ownH()){
            f.releaseStoreEntered=true;stock.run();
        }
    }
    public static boolean guardAttributeCleanup(LivingEntity a,ManasSkillInstance i,ResourceLocation key){
        var active=FLOWS.get(a);
        if(frame(a)!=null||active==null||i==null||active.i.getSkill()!=i.getSkill()||!ID.equals(key))return false;
        active.revoked=true;return true;
    }
    public static void releaseInput(LivingEntity a,ManasSkillInstance i,int age,int key,int mode,Runnable stock){
        var f=frame(a);if(f==null){stock.run();return;}
        if(!f.release||f.releaseEntered||f.i!=i||key!=f.slot.index()||mode!=MODE||!f.ownH()||!f.inSlot()
            ||age!=f.h.getDuration())throw Declined.ONLY;
        f.releaseEntered=true;stock.run();
    }
    public static void releaseBody(LivingEntity a,ManasSkillInstance i,int age,int key,int mode,Runnable stock){
        var f=frame(a);
        if(f==null){var active=FLOWS.get(a);if(active==null||mode!=MODE||active.i!=i)stock.run();return;}
        if(!f.releaseEntered||!f.release||f.released||f.i!=i||mode!=MODE||key!=f.slot.index()||!f.inSlot()
            ||!f.ownH()||age!=f.h.getDuration())throw Declined.ONLY;
        f.released=true;stock.run();
    }
    public static boolean remove(LivingEntity a,Holder<MobEffect> k,BooleanSupplier stock){
        var f=frame(a);if(f==null)return stock.getAsBoolean();
        var expected=k.equals(MobEffects.REGENERATION)?f.regen:k.equals(MobEffects.DAMAGE_RESISTANCE)?f.resist:null;
        if(!f.release||!f.released||!owns(f,expected)||REMOVING.get()!=null)return false;
        REMOVING.set(new Removing(a,expected,f));
        try{return stock.getAsBoolean();}finally{REMOVING.remove();}
    }
    public static boolean allowRemoval(LivingEntity a,Holder<MobEffect> k){
        var r=REMOVING.get();
        return r==null||r.a!=a||!r.effect.is(k)||owns(r.owner,r.effect);
    }
    public static void cooldown(LivingEntity a,ManasSkillInstance i,int seconds,int mode,Runnable stock){
        var f=frame(a);if(f==null){stock.run();return;}
        if(!f.release||!f.released||f.cooldown||f.i!=i||mode!=MODE||!f.ownH()||!f.inSlot()||i.onCoolDown(MODE)
            ||seconds!=(i.isMastered(a)?60:120))throw Declined.ONLY;
        stock.run();f.cooldown=i.getCoolDown(MODE)==seconds;
    }
    static void damaged(LivingDamageEvent.Post e){
        if(!enabled()||!(e.getEntity() instanceof GoblinEntity a)||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        var t=foe(a);float damage=e.getNewDamage();
        if(!FLOWS.containsKey(a)&&pair(a,t)&&source(t,e.getSource())&&Float.isFinite(damage)&&damage>0F&&damage<=12F
            &&a.getHealth()<a.getMaxHealth())WOUNDS.put(a,new Wound(new WeakReference<>(t),w,damage,w.getGameTime()));
    }
    static void incoming(LivingIncomingDamageEvent e){
        if(!(e.getEntity() instanceof Mob a)||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        var f=FLOWS.get(a);
        if(f!=null&&!source(f.t,e.getSource())){
            f.revoked=true;
            if(FRAME.get()!=f)finish(a);
            else{
                // Cancel scope effects immediately even if a foreign damage callback re-enters during native press.
                f.mods.forEach((attr,m)->{if(attr.getModifier(ID)==m)attr.removeModifier(ID);});
                ScopedNightmareHybridStatus.revoke(f);
            }
        }
    }
    static void target(LivingChangeTargetEvent e){
        if(e.isCanceled()||!(e.getEntity().level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        var a=e.getEntity();var t=e.getNewAboutToBeSetTarget();
        for(var f:List.copyOf(FLOWS.values()))if(a==f.a&&t!=f.t||a==f.t&&t!=f.a){
            f.revoked=true;if(FRAME.get()!=f)finish(f.a);
        }
        WOUNDS.entrySet().removeIf(x->a==x.getKey()&&t!=x.getValue().foe.get()||a==x.getValue().foe.get()&&t!=x.getKey());
    }
    static void leave(EntityLeaveLevelEvent e){
        if(!(e.getLevel() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        for(var f:List.copyOf(FLOWS.values()))if(e.getEntity()==f.a||e.getEntity()==f.t){
            f.revoked=true;if(FRAME.get()!=f)finish(f.a);
        }
        WOUNDS.entrySet().removeIf(x->e.getEntity()==x.getKey()||e.getEntity()==x.getValue().foe.get());
    }
    static void stopped(ServerStoppedEvent e){
        for(var f:List.copyOf(FLOWS.values()))if(f.w.getServer()==e.getServer())retire(f);
        WOUNDS.entrySet().removeIf(x->x.getValue().level.getServer()==e.getServer());
    }
}
