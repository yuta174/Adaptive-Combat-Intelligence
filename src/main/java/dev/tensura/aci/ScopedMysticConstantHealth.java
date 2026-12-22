package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.manascore.skill.impl.*;
import io.github.manasmods.tensura.ability.TensuraSkill;
import io.github.manasmods.tensura.effect.template.TensuraMobEffectInstance;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.storage.ability.AbilitySlot;
import io.github.manasmods.tensura.storage.ep.*;
import java.util.*;
import java.util.function.*;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Zombie;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/** Exact native Constant Health only: real held lease, per-carrier stock baseline, nonlethal original hit. */
public enum ScopedMysticConstantHealth implements AciApi.Adapter {
    INPUT;
    public interface Woven {}
    public static final String IMPL="io.github.Memoires.mysticism.ability.skill.unique.ConstantSkill";
    private static final ResourceLocation ID=ResourceLocation.parse("mysticism:constant");
    private static final ResourceKey<MobEffect> HEALTH=ResourceKey.create(Registries.MOB_EFFECT,ResourceLocation.parse("mysticism:constant_health"));
    private static final int SPAN=300,CD=15,MODE=0;
    private static final double PRICE=1000D;
    private static final class Exact {
        static final boolean OK=VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()
            &&OfflinePackProjectileProfile.matchesManifest("/aci/profiles/skeleton-250.sha256",68)&&providers();
        static boolean providers(){
            try{return NightmareDiscovery.hasDigest("mysticism","61e98fe4666cb2baa35396dca7d4e1bb7e41069f2ddfc4af9799b2bb5eb442d3")
                &&NightmareDiscovery.hasDigest("trnightmare","46b7164fdbbc01e3261d85f8fd967133ae0f9ac3aa4bb1e479c797ae85db0fd0");}
            catch(java.io.IOException|java.security.GeneralSecurityException|RuntimeException|LinkageError no){return false;}
        }
    }
    private static final class Stop extends RuntimeException{
        static final Stop OWNED=new Stop();
        private Stop(){super(null,null,false,false);}
    }
    private static final Map<Mob,Flow> FLOWS=new IdentityHashMap<>();
    private static final Set<TickingSkill> OWNED=Collections.newSetFromMap(new WeakHashMap<>());
    private static final Map<Mob,Long> NEXT=new WeakHashMap<>();
    private static final ThreadLocal<Flow> CALL=new ThreadLocal<>(),VALUES=new ThreadLocal<>();
    private static final ThreadLocal<Post> POST=new ThreadLocal<>();
    private static final ThreadLocal<Restore> RESTORE=new ThreadLocal<>();
    private record Post(LivingEntity a,DamageSource d,float amount){}
    private static final class Flow {
        final Mob a;final Zombie t;final ManasSkillInstance i;final SkillStorage book;final NativeSlot slot;
        final ServerLevel w;final IExistence existence;final long born;
        final BooleanSupplier permission=this::permit;
        TickingSkill held;AbilitySlot borrowed,source;
        MobEffectInstance carrier;Object baseline;
        float hpBaseline;double shpBaseline;
        boolean stored,pressed,pressDebit,started,revoked,ending,holdCall,feeChecked,feeAccepted,
            releaseRequest,releaseEntered,bodyRelease,cooldown;
        int age=-1,writes=0;
        DamageSource lastDamage;
        Flow(Mob a,Zombie t,ManasSkillInstance i,SkillStorage book,NativeSlot slot){
            this.a=a;this.t=t;this.i=i;this.book=book;this.slot=slot;
            w=(ServerLevel)a.level();born=w.getGameTime();existence=TensuraStorages.getExistenceFrom(a);
        }
        boolean storage(){
            return a.level()==w&&w.getServer().isSameThread()&&w.getEntity(a.getUUID())==a&&a.isAlive()&&!a.isRemoved()
                &&SkillAPI.getSkillsFrom(a)==book&&book.getSkill(ID).orElse(null)==i&&i.getOwningStorage()==book;
        }
        boolean ownHold(){return held!=null&&book.getHeldSkills().stream().anyMatch(h->h==held)&&held.matches(i.getSkill(),MODE,slot.index());}
        boolean inSlot(){
            var s=TensuraStorages.getAbilityFrom(a);
            if(!storage()||s==null||s.getActivePreset()!=slot.preset()||!s.isAbilityInActivePreset(slot.index(),i.getSkill(),MODE))return false;
            var v=s.getAbilitySlots(slot.preset());return slot.index()>=0&&slot.index()<v.size()
                &&(borrowed==null||v.get(slot.index())==borrowed);
        }
        boolean bind(){
            if(borrowed!=null||!inSlot())return false;
            borrowed=TensuraStorages.getAbilityFrom(a).getAbilitySlots(slot.preset()).get(slot.index());
            return borrowed!=null&&i.getMaxHeldTime(a)>=SPAN;
        }
        boolean permit(){
            return FLOWS.get(a)==this&&!revoked&&!ending&&storage()&&fight(a,t)&&learned(a,i,book)
                &&TensuraStorages.getExistenceFrom(a)==existence&&w.getGameTime()-born<=SPAN+4L
                &&(!started||ownHold())&&a.getActiveEffects().stream().allMatch(e->e==carrier);
        }
        boolean exactCarrier(){
            if(carrier==null||source==null||!ScopedNativeFrost.owns(this,a,carrier)||a.getEffect(carrier.getEffect())!=carrier)return false;
            return metadata(this,carrier,source);
        }
    }
    private static final class Restore {
        final Flow f;final Post post;final float before,maximum;
        final double beforeShp;boolean body,read,both;Runnable writeHP;
        Restore(Flow f,Post post){
            this.f=f;this.post=post;before=f.a.getHealth();maximum=f.a.getMaxHealth();beforeShp=f.existence.getSpiritualHealth();
        }
        boolean same(){
            return POST.get()==post&&f.permit()&&f.started&&f.exactCarrier()&&f.writes==2&&f.baseline!=null
                &&post.a==f.a&&source(f.t,post.d)&&f.a.getMaxHealth()==maximum&&TensuraStorages.getExistenceFrom(f.a)==f.existence
                &&Float.isFinite(before)&&Float.isFinite(maximum)&&before>0F&&before<f.hpBaseline&&f.hpBaseline<=maximum
                &&Double.isFinite(beforeShp)&&beforeShp>0D&&beforeShp<=Math.max(f.shpBaseline,(double)(float)f.shpBaseline);
        }
        boolean viable(){return same()&&f.a.getHealth()==before&&f.existence.getSpiritualHealth()==beforeShp;}
    }
    private static boolean enabled(){return Settings.enabled&&Settings.verifiedDefaults&&Settings.scopedConstantHealth&&!Settings.legacyNativeAdapters&&Exact.OK;}
    public static boolean carrierType(MobEffectInstance e){return e!=null&&e.getEffect().is(HEALTH);}
    static boolean token(Object token){return token instanceof Flow;}
    static ScopedMysticConstantHealth adapter(ManasSkillInstance i){
        return enabled()&&i!=null&&ID.equals(i.getSkillId())&&i.getModes()==4&&i.getSkill() instanceof TensuraSkill k
            &&k instanceof Woven&&IMPL.equals(k.getClass().getName())&&"constant.health".equals(k.getModeId(i,MODE))?INPUT:null;
    }
    private static boolean tune(Mob a,ManasSkillInstance i){
        if(!(i.getSkill() instanceof TensuraSkill k)||k.getMagiculeCost(a,i,MODE)!=PRICE||k.getAuraCost(a,i,MODE)!=0D)return false;
        try{
            var field=k.getClass().getDeclaredField("CONFIG");if(!field.trySetAccessible())return false;
            var c=field.get(null);if(c==null)return false;var z=c.getClass();
            return z.getField("constantHealthCost").getDouble(c)==PRICE&&z.getField("constantHealthTickCost").getDouble(c)==PRICE
                &&z.getField("constantHealthHeldTicks").getInt(c)==SPAN&&z.getField("constantHealthHeldTicksMastered").getInt(c)==SPAN
                &&z.getField("constantHealthCooldown").getInt(c)==CD&&z.getField("constantHealthCooldownMastered").getInt(c)==CD;
        }catch(ReflectiveOperationException|RuntimeException|LinkageError no){return false;}
    }
    private static Zombie foe(Mob a){return a.getTarget() instanceof Zombie z&&z.getClass()==Zombie.class?z:null;}
    private static boolean fight(Mob a,Zombie t){
        return a.getClass()==GoblinEntity.class&&t!=null&&a.level() instanceof ServerLevel w&&w.getServer().isSameThread()
            &&t.level()==w&&w.getEntity(a.getUUID())==a&&w.getEntity(t.getUUID())==t&&a.isAlive()&&t.isAlive()&&!a.isRemoved()&&!t.isRemoved()
            &&a.getTarget()==t&&t.getTarget()==a&&a.canAttack(t)&&t.canAttack(a)&&a.hasLineOfSight(t)&&a.distanceToSqr(t)<=16D
            &&a.onGround()&&t.onGround()&&!a.isInLiquid()&&!t.isInLiquid()&&!a.isBaby()&&!t.isBaby()&&!a.isNoAi()&&!t.isNoAi()
            &&!a.isPassenger()&&!t.isPassenger()&&!a.isVehicle()&&!t.isVehicle()&&!a.isSleeping()&&!a.isUsingItem()&&!a.isShiftKeyDown()
            &&!a.hasInfiniteMaterials()&&!a.isInvulnerable()&&a.getAbsorptionAmount()==0F&&t.getActiveEffects().isEmpty()
            &&w.getNearestPlayer(a,48)==null&&w.getNearestPlayer(t,48)==null&&Combat.eligibleBaseDelayedAttack(a,t)&&Combat.ordinaryMovementMob(a)
            &&!StockCastOwnership.blocksAci(a)&&!NativeOrigins.changing(a)&&!NativeOrigins.changing(t)&&!SerpentLance.summoned(a)&&!SerpentLance.summoned(t)
            &&NativeOwnership.confirmedUnowned(a)&&NativeOwnership.confirmedUnowned(t)&&NativeOwnership.singleOwnerLane(a,t,null)
            &&ScopedCrimsonThorns.unbound(a,false)&&ScopedCrimsonThorns.unbound(t,false);
    }
    private static boolean learned(Mob a,ManasSkillInstance i,SkillStorage b){
        return b!=null&&adapter(i)!=null&&b.getSkill(ID).orElse(null)==i&&i.getOwningStorage()==b
            &&!i.isTemporarySkill()&&!i.isSubInstance()&&!i.shouldRemove()&&!i.isToggled()&&i.canInteractSkill(a)
            &&Double.isFinite(i.getMastery())&&i.getMastery()>=0D&&!i.isMastered(a)&&tune(a,i);
    }
    private static boolean finite(IExistence d){
        return d!=null&&d.getClass()==ExistenceStorage.class&&Double.isFinite(d.getMagicule())&&Double.isFinite(d.getAura())
            &&Double.isFinite(d.getSpiritualHealth())&&d.getSpiritualHealth()>0D;
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        var f=FLOWS.get(a);if(f!=null)return CALL.get()==f&&!f.pressed&&f.permit()&&f.inSlot();
        var b=SkillAPI.getSkillsFrom(a);var ex=TensuraStorages.getExistenceFrom(a);
        var t=foe(a);float hp=a.getHealth(),max=a.getMaxHealth();
        return enabled()&&FLOWS.size()<12&&fight(a,t)&&learned(a,i,b)&&!i.onCoolDown(MODE)&&i.canActivateSkill(a,MODE)
            &&b.getHeldSkills().isEmpty()&&a.getActiveEffects().isEmpty()&&a.level().getGameTime()>=NEXT.getOrDefault(a,0L)
            &&finite(ex)&&ex.getAura()>=0D&&ex.getMagicule()>=2D*PRICE
            &&Float.isFinite(hp)&&Float.isFinite(max)&&hp>=8F&&hp<=max&&Float.isFinite((float)ex.getSpiritualHealth());
    }
    public AciApi.Role role(){return AciApi.Role.BUFF;}
    public int mode(){return MODE;}
    public int castTicks(Mob a,ManasSkillInstance i){return SPAN;}
    public double priority(){return 73D;}
    public double range(Mob a,ManasSkillInstance i){return 4D;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a;}
    public boolean selfOnly(){return true;}
    public boolean defensive(){return true;}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return t==a&&candidate(a,i);}
    private static Flow call(LivingEntity a){var f=CALL.get();return f!=null&&f.a==a?f:null;}
    public static boolean scoped(LivingEntity a){return call(a)!=null;}
    public static boolean managed(LivingEntity a){return scoped(a)||FLOWS.containsKey(a);}
    static boolean press(Mob a,LivingEntity target,ManasSkillInstance i,SkillStorage b,NativeSlot slot,BooleanSupplier stock){
        if(target!=a||CALL.get()!=null||!slot.temporary()||!candidate(a,i))return false;
        var f=new Flow(a,foe(a),i,b,slot);FLOWS.put(a,f);NEXT.put(a,f.born+SPAN+20L);CALL.set(f);
        boolean keep=false;
        try{
            if(!f.bind()||!stock.getAsBoolean()||!f.pressed||!f.pressDebit||f.writes!=2||!f.ownHold()
                ||f.held.getDuration()!=0||!f.permit()||!f.inSlot()||!f.exactCarrier())return false;
            return keep=f.started=true;
        }catch(Stop no){return false;}
        finally{if(!keep){finishHere(f);retire(f);}f.borrowed=null;CALL.remove();}
    }
    public static boolean store(LivingEntity a,ManasSkillInstance i,int key,int mode,BooleanSupplier stock){
        var f=call(a);
        if(f==null){
            var live=FLOWS.get(a);return (live==null||i==null||live.i.getSkill()!=i.getSkill())&&stock.getAsBoolean();
        }
        if(f.stored||f.i!=i||key!=f.slot.index()||mode!=MODE||!f.inSlot()||!f.permit()||!f.book.getHeldSkills().isEmpty())return false;
        f.stored=true;return stock.getAsBoolean();
    }
    public static void pressBody(LivingEntity a,ManasSkillInstance i,int key,int mode,Runnable stock){
        var f=call(a);if(f==null){stock.run();return;}
        if(!f.stored||f.pressed||f.i!=i||mode!=MODE||key!=f.slot.index()||!f.inSlot()||!f.permit())throw Stop.OWNED;
        f.pressed=true;stock.run();
        if(!f.pressDebit||!f.exactCarrier()||f.writes!=2)throw Stop.OWNED;
    }
    public static void heldEntry(LivingEntity a,ManasSkill skill,int key,int mode,Runnable stock){
        var f=call(a);if(f==null){stock.run();return;}
        if(f.held!=null||!f.pressed||!f.pressDebit||f.writes!=2||skill!=f.i.getSkill()||key!=f.slot.index()||mode!=MODE
            ||!f.inSlot()||!f.permit()||!f.exactCarrier()||!f.book.getHeldSkills().isEmpty())throw Stop.OWNED;
        stock.run();
        if(f.book.getHeldSkills().size()!=1)throw Stop.OWNED;
        var h=f.book.getHeldSkills().getFirst();
        if(h.getDuration()!=0||!h.matches(skill,mode,key))throw Stop.OWNED;
        f.held=h;OWNED.add(h);
    }
    public static boolean debit(LivingEntity a,ManasSkillInstance i,int mode,boolean upkeep,BooleanSupplier stock){
        var f=call(a);if(f==null)return stock.getAsBoolean();
        if(f.i!=i||mode!=MODE||!f.permit()||!f.inSlot()||(upkeep
            ?!f.holdCall||f.feeChecked||f.age<=0||f.age>=SPAN||f.age%20!=0||!f.ownHold()||!f.exactCarrier()
            :!f.pressed||f.pressDebit||f.started||f.carrier!=null||!f.book.getHeldSkills().isEmpty()))throw Stop.OWNED;
        var d=TensuraStorages.getExistenceFrom(a);
        if(d!=f.existence||!finite(d)||d.getAura()<0D||d.getMagicule()<0D)throw Stop.OWNED;
        double mp=d.getMagicule(),ap=d.getAura(),shp=d.getSpiritualHealth();
        if(upkeep)f.feeChecked=true;
        boolean out=stock.getAsBoolean();
        if(TensuraStorages.getExistenceFrom(a)!=d||d.getAura()!=ap||d.getSpiritualHealth()!=shp
            ||out!=(mp<PRICE)||d.getMagicule()!=(out?mp:mp-PRICE))throw Stop.OWNED;
        if(upkeep)f.feeAccepted=!out;else f.pressDebit=!out;
        return out;
    }
    private static boolean metadata(Flow f,MobEffectInstance e,AbilitySlot wanted){
        var d=(TensuraMobEffectInstance)(Object)e;var s=d.tensura$getSourceAbility();
        return carrierType(e)&&d.tensura$hasSource()&&f.a.getUUID().equals(d.tensura$getSource())&&s!=null
            &&(wanted==null||s==wanted)&&s.getSkill()==f.i.getSkill()&&s.getMode()==MODE;
    }
    public static boolean install(LivingEntity a,MobEffectInstance e,Entity owner,ManasSkill skill,int mode,BooleanSupplier stock){
        var f=call(a);if(f==null)return stock.getAsBoolean();
        if(!f.pressed||!f.pressDebit||f.carrier!=null||owner!=a||skill!=f.i.getSkill()||mode!=MODE||!carrierType(e)
            ||e.getDuration()!=SPAN||e.getAmplifier()!=0||e.isAmbient()||e.isVisible()||e.showIcon()||!f.inSlot()||!f.permit())
            throw Stop.OWNED;
        f.carrier=e;
        if(!ScopedNativeFrost.install(f,a,f.t,a,e,owner,SPAN,false,f.permission,stock)||!metadata(f,e,null))throw Stop.OWNED;
        f.source=((TensuraMobEffectInstance)(Object)e).tensura$getSourceAbility();
        return true;
    }
    public static void baseline(LivingEntity a,Holder<MobEffect> h,String key,Object value,Runnable stock){
        var f=call(a);if(f==null){stock.run();return;}
        if(!f.pressed||!f.pressDebit||f.started||VALUES.get()!=null||!f.permit()||!f.inSlot()||!f.exactCarrier()||!f.carrier.is(h))
            throw Stop.OWNED;
        if(f.writes==0&&"health".equals(key)&&value instanceof Float hp&&Float.isFinite(hp)&&hp==a.getHealth()&&hp>=8F)f.hpBaseline=hp;
        else if(f.writes==1&&"shp".equals(key)&&value instanceof Double shp&&shp==f.existence.getSpiritualHealth()
            &&Double.isFinite(shp)&&shp>0D&&Float.isFinite(shp.floatValue()))f.shpBaseline=shp;
        else throw Stop.OWNED;
        VALUES.set(f);try{stock.run();if(f.baseline==null)throw Stop.OWNED;f.writes++;}
        finally{VALUES.remove();}
    }
    public static boolean writesBaseline(LivingEntity a,Holder<MobEffect> h){
        var f=VALUES.get();return f!=null&&f.a==a&&f.carrier!=null&&f.carrier.is(h);
    }
    public static Object baselineStore(LivingEntity a,Holder<MobEffect> h){
        var f=VALUES.get();
        if(f==null||!writesBaseline(a,h)||!f.permit()||!f.inSlot()||!f.exactCarrier())throw Stop.OWNED;
        if(f.baseline==null)try{
            var type=Class.forName("io.github.Memoires.mysticism.util.effect.EffectValuesData",true,f.i.getSkill().getClass().getClassLoader());
            f.baseline=type.getConstructor().newInstance();
        }catch(ReflectiveOperationException|RuntimeException|LinkageError no){throw Stop.OWNED;}
        return f.baseline;
    }
    static boolean held(Mob a,ManasSkillInstance i,SkillStorage b,TickingSkill h,int age){
        var f=FLOWS.get(a);if(f==null||f.i!=i||f.book!=b||f.held!=h||age!=f.age+1||age<0||age>SPAN||CALL.get()!=null||!f.bind())return false;
        CALL.set(f);boolean keep=false;
        try{
            if(!f.started||!f.permit()||!f.ownHold()||!i.canActivateSkill(a,MODE)||i.onCoolDown(MODE)
                ||age<SPAN&&!f.exactCarrier())return false;
            f.age=age;f.feeChecked=false;f.feeAccepted=false;f.holdCall=true;
            boolean nativeKeep;
            try{nativeKeep=i.onHeld(a,age,MODE);}finally{f.holdCall=false;}
            if(age==SPAN){if(!f.cooldown||nativeKeep)throw Stop.OWNED;return false;}
            if(age>0&&age%20==0&&(!f.feeChecked||nativeKeep!=f.feeAccepted))throw Stop.OWNED;
            return keep=nativeKeep&&f.permit()&&f.exactCarrier();
        }catch(Stop no){return false;}
        finally{if(!keep){finishHere(f);retire(f);}f.borrowed=null;CALL.remove();}
    }
    public static boolean heldBody(LivingEntity a,ManasSkillInstance i,int age,int mode,BooleanSupplier stock){
        var f=call(a);if(f==null){var live=FLOWS.get(a);return (live==null||live.i!=i||mode!=MODE)&&stock.getAsBoolean();}
        return f.i==i&&f.holdCall&&f.age==age&&mode==MODE&&f.ownHold()&&f.inSlot()&&stock.getAsBoolean();
    }
    private static void finishHere(Flow f){
        if(f.ending||f.cooldown||!f.ownHold()||!f.inSlot()||!learned(f.a,f.i,f.book))return;
        f.ending=true;f.releaseRequest=true;
        try{f.book.handleSkillRelease(f.i,f.slot.index(),MODE,true);}
        catch(Stop no){/* no invented native cooldown */}
        finally{f.releaseRequest=false;}
    }
    static void finish(Mob a){
        var f=FLOWS.get(a);if(f==null||f.ending)return;
        if(CALL.get()!=null){f.revoked=true;return;}
        try{
            if(f.storage()&&f.ownHold()&&learned(a,f.i,f.book)&&!StockCastOwnership.blocksAci(a))f.slot.perform(a,f.i,MODE,()->{
                if(!f.bind())return false;
                CALL.set(f);try{finishHere(f);return f.cooldown;}finally{f.borrowed=null;CALL.remove();}
            });
        }finally{retire(f);}
    }
    private static void retire(Flow f){
        f.revoked=true;f.ending=true;FLOWS.remove(f.a,f);
        if(f.carrier!=null)ScopedNativeFrost.retireExact(f,f.a,f.carrier);
        if(f.held!=null)f.book.getHeldSkills().removeIf(x->x==f.held);
        f.baseline=null;
    }
    public static void nativeCleanup(TickingSkill h,LivingEntity a,Runnable stock){
        if(!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()||!OWNED.contains(h)){stock.run();return;}
        if(a instanceof Mob m){var f=FLOWS.get(m);if(f!=null&&f.held==h)finish(m);}
    }
    public static void releaseStore(LivingEntity a,ManasSkillInstance i,int key,int mode,Runnable stock){
        var f=call(a);
        if(f==null){
            var live=FLOWS.get(a);
            if(live!=null&&i!=null&&live.i.getSkill()==i.getSkill()){if(mode==MODE)finish(live.a);return;}
            stock.run();return;
        }
        if(f.releaseRequest&&!f.releaseEntered&&f.i==i&&key==f.slot.index()&&mode==MODE&&f.inSlot()&&f.ownHold()){
            f.releaseEntered=true;stock.run();
        }
    }
    public static void releaseInput(LivingEntity a,ManasSkillInstance i,int age,int key,int mode,Runnable stock){
        var f=call(a);if(f==null){stock.run();return;}
        if(!f.releaseRequest||!f.releaseEntered||f.bodyRelease||f.i!=i||key!=f.slot.index()||mode!=MODE||!f.inSlot()||!f.ownHold()
            ||age!=f.held.getDuration())throw Stop.OWNED;
        stock.run();if(!f.bodyRelease)throw Stop.OWNED;
    }
    public static void releaseBody(LivingEntity a,ManasSkillInstance i,int age,int key,int mode,Runnable stock){
        var f=call(a);if(f==null){var live=FLOWS.get(a);if(live==null||live.i!=i||mode!=MODE)stock.run();return;}
        if(!f.releaseRequest||!f.releaseEntered||f.bodyRelease||f.i!=i||key!=f.slot.index()||mode!=MODE||!f.inSlot()||!f.ownHold()
            ||age!=f.held.getDuration())throw Stop.OWNED;
        f.bodyRelease=true;stock.run();
    }
    private static boolean ending(Flow f){return f.releaseRequest&&f.bodyRelease||f.holdCall&&f.age==SPAN;}
    public static boolean remove(LivingEntity a,Holder<MobEffect> h,BooleanSupplier stock){
        var f=call(a);if(f==null)return stock.getAsBoolean();
        return ending(f)&&h.is(HEALTH)&&f.carrier!=null&&ScopedNativeFrost.retireExact(f,a,f.carrier);
    }
    public static void cooldown(LivingEntity a,ManasSkillInstance i,int seconds,int mode,Runnable stock){
        var f=call(a);if(f==null){stock.run();return;}
        if(f.cooldown||!ending(f)||f.i!=i||seconds!=CD||mode!=MODE||!f.inSlot()||!f.ownHold()||i.onCoolDown(MODE))
            throw Stop.OWNED;
        stock.run();f.cooldown=i.getCoolDown(MODE)==CD;
    }
    private static boolean source(Zombie t,DamageSource d){return d!=null&&d.is(DamageTypes.MOB_ATTACK)&&d.getEntity()==t&&d.getDirectEntity()==t;}
    public static void post(LivingEntity a,DamageSource d,float amount,Runnable stock){
        var old=POST.get();
        if(old!=null){POST.remove();try{stock.run();}finally{POST.set(old);}return;}
        var f=FLOWS.get(a);
        if(f==null||!f.started||!source(f.t,d)||!Float.isFinite(amount)||amount<=0F||amount>12F||a.isDeadOrDying()){stock.run();return;}
        POST.set(new Post(a,d,amount));try{stock.run();}finally{POST.remove();}
    }
    public static void action(LivingEntity a,MobEffectInstance e,DamageSource d,float amount,Runnable stock){
        if(!carrierType(e)||!ScopedNativeFrost.claimedConstant(a,e)){stock.run();return;}
        var p=POST.get();var f=FLOWS.get(a);
        if(RESTORE.get()!=null||p==null||f==null||f.carrier!=e||d!=p.d||amount!=p.amount||f.lastDamage==d)return;
        var r=new Restore(f,p);if(!r.viable())return;
        f.lastDamage=d;RESTORE.set(r);
        try{stock.run();if(r.read&&!r.both)f.revoked=true;}
        finally{RESTORE.remove();}
    }
    public static boolean allowEffectBody(LivingEntity a,DamageSource d,float amount){
        var f=FLOWS.get(a);var r=RESTORE.get();
        var h=a.getActiveEffects().stream().filter(ScopedMysticConstantHealth::carrierType).findFirst().orElse(null);
        if(h==null||!ScopedNativeFrost.claimedConstant(a,h))return true;
        if(f==null||r==null||r.f!=f||r.f.carrier!=h||r.body||r.post.d!=d||r.post.amount!=amount||!r.viable())return false;
        return r.body=true;
    }
    public static boolean readsBaseline(LivingEntity a,Holder<MobEffect> h){
        var r=RESTORE.get();return r!=null&&r.f.a==a&&r.f.carrier.is(h);
    }
    public static Object reactionBaseline(LivingEntity a,Holder<MobEffect> h){
        var r=RESTORE.get();if(r==null||!r.body||!readsBaseline(a,h)||r.read||!r.viable())return null;
        r.read=true;return r.f.baseline;
    }
    public static void stageHP(LivingEntity a,float hp,Runnable stock){
        var r=RESTORE.get();if(r==null||r.f.a!=a){stock.run();return;}
        if(r.read&&r.writeHP==null&&!r.both&&hp==r.f.hpBaseline&&r.viable())r.writeHP=stock;
    }
    public static void commitSHP(LivingEntity a,IExistence d,double shp,Runnable stock){
        var r=RESTORE.get();if(r==null||r.f.a!=a){stock.run();return;}
        if(!r.read||r.writeHP==null||r.both||d!=r.f.existence||shp!=(double)(float)r.f.shpBaseline||!r.viable())return;
        // Exact Goblin DATA_HEALTH sync and ExistenceStorage setter have no arbitrary external callback.
        // Two original provider writes, only after both native input values and the post-hit provenance agree.
        r.writeHP.run();
        if(!r.same()||a.getHealth()!=r.f.hpBaseline||d.getSpiritualHealth()!=r.beforeShp)return;
        stock.run();r.both=a.getHealth()==r.f.hpBaseline&&d.getSpiritualHealth()==shp;
    }
    static void incoming(LivingIncomingDamageEvent e){
        var f=FLOWS.get(e.getEntity());if(f!=null&&!source(f.t,e.getSource())){f.revoked=true;if(CALL.get()==null)finish(f.a);}
    }
    static void target(LivingChangeTargetEvent e){
        if(e.isCanceled()||!(e.getEntity().level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        for(var f:List.copyOf(FLOWS.values()))if(e.getEntity()==f.a&&e.getNewAboutToBeSetTarget()!=f.t
            ||e.getEntity()==f.t&&e.getNewAboutToBeSetTarget()!=f.a){f.revoked=true;if(CALL.get()==null)finish(f.a);}
    }
    static void leave(EntityLeaveLevelEvent e){
        if(!(e.getLevel() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        for(var f:List.copyOf(FLOWS.values()))if(e.getEntity()==f.a||e.getEntity()==f.t){f.revoked=true;if(CALL.get()==null)finish(f.a);}
    }
    static void stopped(ServerStoppedEvent e){
        for(var f:List.copyOf(FLOWS.values()))if(f.w.getServer()==e.getServer())retire(f);
    }
}
