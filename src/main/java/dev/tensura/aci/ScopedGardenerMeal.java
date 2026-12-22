package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.manascore.skill.impl.SkillStorage;
import io.github.manasmods.tensura.ability.TensuraSkill;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.storage.ability.AbilitySlot;
import java.util.*;
import java.util.function.*;
import net.minecraft.core.component.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.*;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/** One exact stock meal, never a deployable blessed item, generated status or replacement feed. */
public final class ScopedGardenerMeal {
    public interface Woven {}
    public static final String IMPL="io.github.Memoires.mysticism.ability.skill.unique.GardenerSkill";
    private static final ResourceLocation ID=ResourceLocation.parse("mysticism:gardener");
    private static final int MODE=0, DUR=32, RES=3600, CD=3;
    private static final double MP=250D;
    private static final class Pin {
        static final boolean OK=VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()
            &&OfflinePackProjectileProfile.matchesManifest("/aci/profiles/skeleton-250.sha256",68)&&mystic();
        private static boolean mystic(){
            try{return NightmareDiscovery.hasDigest("mysticism","61e98fe4666cb2baa35396dca7d4e1bb7e41069f2ddfc4af9799b2bb5eb442d3")
                &&NightmareDiscovery.hasDigest("trnightmare","46b7164fdbbc01e3261d85f8fd967133ae0f9ac3aa4bb1e479c797ae85db0fd0");}
            catch(java.io.IOException|java.security.GeneralSecurityException|RuntimeException|LinkageError no){return false;}
        }
    }
    private static final class Declined extends RuntimeException{
        static final Declined OWNED=new Declined();
        private Declined(){super(null,null,false,false);}
    }
    private static final Map<LivingEntity,Meal> ACTIVE=new IdentityHashMap<>(), COMPLETED=new IdentityHashMap<>();
    private static final ThreadLocal<Begin> SELECT=new ThreadLocal<>();
    private static final ThreadLocal<Press> INPUT=new ThreadLocal<>(), FOOD_WRITER=new ThreadLocal<>();
    private static final ThreadLocal<Meal> FINISH=new ThreadLocal<>(), SATURATION=new ThreadLocal<>();
    private static final ThreadLocal<Status> APPLY=new ThreadLocal<>();
    private record Begin(Object behavior,TensuraHumanoid aLink) {}
    // A wrapper records the native behavior instance, the only already selected meal, and start receipt.
    private static final class TensuraHumanoid {
        final GoblinEntity a;Meal r;boolean picked;
        TensuraHumanoid(GoblinEntity a){this.a=a;}
    }
    private static final class Meal{
        final Object behavior;final GoblinEntity a;final ItemStack source,off;
        final FoodProperties plain,blessed;final ManasSkillInstance i;final SkillStorage book;
        final ServerLevel w;final long born;
        ItemStack consumeCopy;boolean started,read,insideItem,insideEat,bite,decremented,used,accepted,saturationRead;
        MobEffectInstance offered;
        BooleanSupplier nativeApply;
        Meal(Object nativeBehavior,Press f,ItemStack off){
            behavior=nativeBehavior;a=f.a;source=f.source;this.off=off;plain=f.plain;blessed=f.blessed;i=f.i;book=f.book;
            w=(ServerLevel)a.level();born=w.getGameTime();
        }
        boolean attached(){return enabled()&&actor(a)&&a.level()==w&&SkillAPI.getSkillsFrom(a)==book&&book.getSkill(ID).orElse(null)==i;}
        boolean hands(){return a.getOffhandItem()==off&&a.getMainHandItem().isEmpty()&&backed(a,EquipmentSlot.OFFHAND,off);}
        boolean live(){return attached()&&hands()&&fresh(off,plain)&&a.isUsingItem()&&a.getUsedItemHand()==InteractionHand.OFF_HAND&&a.getUseItem()==off;}
        boolean ate(){
            return attached()&&w.getGameTime()==born+DUR&&used&&off.isEmpty()&&a.getOffhandItem()==off&&backed(a,EquipmentSlot.OFFHAND,off)
                &&a.getMainHandItem().isEmpty()&&!a.isUsingItem()&&!a.hasEffect(MobEffects.DAMAGE_RESISTANCE);
        }
    }
    private static final class Press {
        final GoblinEntity a;final ItemStack source;final FoodProperties plain;final SkillStorage book;
        final ManasSkillInstance i;final NativeSlot slot;
        AbilitySlot borrowed;
        final CustomData originalData;final ItemLore originalLore;
        CustomData ownedData;ItemLore ownedLore;FoodProperties blessed;
        boolean stored,entered,paid,restored,lore,food,successfulCD;int flags;
        Press(GoblinEntity a,ItemStack s,SkillStorage b,ManasSkillInstance i,NativeSlot slot){
            this.a=a;source=s;book=b;this.i=i;this.slot=slot;plain=s.get(DataComponents.FOOD);
            originalData=s.get(DataComponents.CUSTOM_DATA);originalLore=s.get(DataComponents.LORE);
        }
        boolean bound(){
            var abilities=TensuraStorages.getAbilityFrom(a);
            if(abilities==null||abilities.getActivePreset()!=slot.preset())return false;
            var slots=abilities.getAbilitySlots(slot.preset());return slot.index()>=0&&slot.index()<slots.size()
                &&slots.get(slot.index())==borrowed&&abilities.isAbilityInActivePreset(slot.index(),i.getSkill(),MODE);
        }
        boolean open(){
            return INPUT.get()==this&&actor(a)&&noon(a)&&bound()&&a.getMainHandItem()==source&&backed(a,EquipmentSlot.MAINHAND,source)
                &&a.getOffhandItem().isEmpty()&&source.is(Items.BREAD)&&source.getCount()==1&&learned(a,book,i);
        }
        boolean intact(){
            return source.get(DataComponents.CUSTOM_DATA)==(ownedData==null?originalData:ownedData)
                &&source.get(DataComponents.LORE)==(ownedLore==null?originalLore:ownedLore)
                &&source.get(DataComponents.FOOD)==(blessed==null?plain:blessed);
        }
        void restore(){
            if(restored)return;
            restored=true;
            rollback(source,DataComponents.FOOD,blessed,plain);
            rollback(source,DataComponents.LORE,ownedLore,originalLore);
            rollback(source,DataComponents.CUSTOM_DATA,ownedData,originalData);
        }
    }
    private static final class Status{
        final Meal meal;final MobEffectInstance e;boolean entered,put;
        Status(Meal f,MobEffectInstance e){meal=f;this.e=e;}
    }
    private static boolean enabled(){return Settings.enabled&&Settings.verifiedDefaults&&!Settings.legacyNativeAdapters&&Settings.scopedGardenerMeal&&Pin.OK;}
    private static boolean actor(GoblinEntity a){
        return a.getClass()==GoblinEntity.class&&a.level() instanceof ServerLevel w&&w.getServer().isSameThread()
            &&w.getEntity(a.getUUID())==a&&a.isAlive()&&!a.isRemoved()&&a.getTarget()==null&&!a.isBaby()&&!a.isNoAi()
            &&a.onGround()&&!a.isInLiquid()&&!a.isPassenger()&&!a.isVehicle()&&!a.isSleeping()&&!a.isShiftKeyDown()&&!a.hasInfiniteMaterials()
            &&w.getNearestPlayer(a,48)==null&&Combat.ordinaryMovementMob(a)&&!StockCastOwnership.blocksAci(a)&&!NativeOrigins.changing(a)
            &&!SerpentLance.summoned(a)&&NativeOwnership.confirmedUnowned(a)&&ScopedCrimsonThorns.unbound(a,false);
    }
    private static boolean noon(LivingEntity a){long x=a.level().getDayTime()%24000L;return x>=6000L&&x<12000L;}
    private static boolean backed(GoblinEntity a,EquipmentSlot slot,ItemStack expect){
        int i=a.getSlotId(slot);Container inv=a.inventory;
        return inv!=null&&i>=0&&i<inv.getContainerSize()&&inv.getItem(i)==expect;
    }
    private static boolean fresh(ItemStack s,FoodProperties plain){
        return s!=null&&plain!=null&&s.is(Items.BREAD)&&s.getCount()==1&&s.getComponentsPatch().isEmpty()&&s.get(DataComponents.FOOD)==plain
            &&plain.eatDurationTicks()==DUR&&plain.effects().isEmpty()&&plain.usingConvertsTo().isEmpty();
    }
    private static boolean learned(GoblinEntity a,SkillStorage b,ManasSkillInstance i){
        return i!=null&&b!=null&&SkillAPI.getSkillsFrom(a)==b&&b.getSkill(ID).orElse(null)==i&&i.getOwningStorage()==b
            &&i.getSkill() instanceof TensuraSkill k&&k instanceof Woven&&IMPL.equals(k.getClass().getName())
            &&ID.equals(i.getSkillId())&&i.getModes()==3&&"gardener.blessing".equals(k.getModeId(i,MODE))
            &&!i.isTemporarySkill()&&!i.isSubInstance()&&!i.shouldRemove()&&!i.isToggled()&&i.canInteractSkill(a);
    }
    private static boolean tune(ManasSkillInstance i){
        try{
            var x=i.getSkill().getClass().getDeclaredField("CONFIG");if(!x.trySetAccessible())return false;
            var cfg=x.get(null);if(cfg==null)return false;var c=cfg.getClass();
            return c.getField("blessingCost").getDouble(cfg)==MP&&c.getField("blessingCooldown").getInt(cfg)==CD
                &&c.getField("blessingCooldownMastered").getInt(cfg)==1&&c.getField("noonDuration").getInt(cfg)==RES
                &&c.getField("noonEffectLevel").getInt(cfg)==1&&"minecraft:resistance".equals(c.getField("noonBlessingEffect").get(cfg));
        }catch(ReflectiveOperationException|RuntimeException|LinkageError no){return false;}
    }
    private static <T> void rollback(ItemStack s,DataComponentType<T> key,T ours,T previous){
        if(ours==null||s.get(key)!=ours)return;
        if(previous==null)s.remove(key);else s.set(key,previous);
    }
    public static int select(Object behavior,LivingEntity actor,IntSupplier stock){
        if(!enabled()||actor.getClass()!=GoblinEntity.class||!(actor instanceof GoblinEntity a)||SELECT.get()!=null
            ||!actor(a)||!noon(a)||a.isUsingItem()||a.getHealth()>=a.getMaxHealth()||!a.getActiveEffects().isEmpty()
            ||ACTIVE.containsKey(a)||ACTIVE.size()>=12)return stock.getAsInt();
        var ctx=new TensuraHumanoid(a);var s=new Begin(behavior,ctx);SELECT.set(s);
        try{
            int ticks=stock.getAsInt();var r=ctx.r;
            if(ticks==DUR&&r!=null&&r.started&&r.consumeCopy!=null&&r.live())ACTIVE.put(a,r);
            return ticks;
        }finally{SELECT.remove();}
    }
    public static ItemStack copy(Object behavior,GoblinEntity a,int selected,ItemStack source,Supplier<ItemStack> stock){
        var b=SELECT.get();
        if(b==null||b.behavior!=behavior||b.aLink.a!=a||b.aLink.picked)return stock.get();
        b.aLink.picked=true;
        if(source!=a.getMainHandItem()||selected!=a.getSlotId(EquipmentSlot.MAINHAND)||!backed(a,EquipmentSlot.MAINHAND,source)
            ||!a.getOffhandItem().isEmpty()||!fresh(source,source.get(DataComponents.FOOD)))return stock.get();
        var book=SkillAPI.getSkillsFrom(a);var i=book==null?null:book.getSkill(ID).orElse(null);
        if(!learned(a,book,i)||!tune(i)||!book.getHeldSkills().isEmpty()||!Double.isFinite(i.getMastery())||i.getMastery()<0D
            ||i.isMastered(a)||i.onCoolDown(MODE))return stock.get();
        if(TensuraStorages.getAbilityFrom(a)==null)return stock.get();
        var s=NativeSlot.choose(a,i,MODE,true);if(s==null||!s.temporary())return stock.get();
        var f=new Press(a,source,book,i,s);boolean result=false;
        INPUT.set(f);
        try{
            result=s.perform(a,i,MODE,()->{
                var v=TensuraStorages.getAbilityFrom(a).getAbilitySlots(s.preset());
                f.borrowed=v.get(s.index());
                return f.open()&&i.canActivateSkill(a,MODE)&&book.startHoldSkill(i,s.index(),MODE)
                    &&f.paid&&f.restored&&f.food&&f.successfulCD&&book.getHeldSkills().isEmpty();
            });
        }catch(Declined refusal){/* genuine native veto: no rollback of authored MP or mastery */}
        finally{f.restore();INPUT.remove();}
        var c=stock.get();
        if(result&&fresh(source,f.plain)&&c!=source&&fresh(c,f.plain))b.aLink.r=new Meal(behavior,f,c);
        return c;
    }
    public static void nativeStart(Object behavior,LivingEntity a,InteractionHand h,Runnable stock){
        var b=SELECT.get();var r=b==null?null:b.aLink.r;
        boolean possible=r!=null&&r.behavior==behavior&&r.a==a&&h==InteractionHand.OFF_HAND&&r.hands()&&r.attached();
        stock.run();if(possible&&r.live()&&a.getUseItemRemainingTicks()==DUR)r.started=true;
    }
    public static ItemStack consumingCopy(Object behavior,LivingEntity a,ItemStack source,Supplier<ItemStack> stock){
        var c=stock.get();var b=SELECT.get();var r=b==null?null:b.aLink.r;
        if(r!=null&&r.started&&r.behavior==behavior&&r.a==a&&r.off==source&&c!=source&&fresh(c,r.plain))r.consumeCopy=c;
        return c;
    }
    public static boolean scoped(LivingEntity a){var f=INPUT.get();return f!=null&&f.a==a;}
    public static boolean store(LivingEntity a,ManasSkillInstance i,int k,int m,BooleanSupplier stock){
        var f=INPUT.get();if(f==null||f.a!=a)return stock.getAsBoolean();
        if(f.stored||f.i!=i||k!=f.slot.index()||m!=MODE||!f.open()||!f.book.getHeldSkills().isEmpty())return false;
        f.stored=true;return stock.getAsBoolean();
    }
    public static void press(LivingEntity a,ManasSkillInstance i,int k,int m,Runnable stock){
        var f=INPUT.get();if(f==null||f.a!=a){stock.run();return;}
        if(!f.stored||f.entered||f.i!=i||k!=f.slot.index()||m!=MODE||!f.open()||f.i.isMastered(a))throw Declined.OWNED;
        f.entered=true;stock.run();
        if(!f.restored||!f.successfulCD||!fresh(f.source,f.plain))throw Declined.OWNED;
    }
    public static boolean noHold(LivingEntity a,ManasSkill k,int m){
        var f=INPUT.get();return f!=null&&f.a==a&&f.i.getSkill()==k&&m==MODE;
    }
    public static boolean debit(LivingEntity a,double ap,double mp,BooleanSupplier stock){
        var f=INPUT.get();if(f==null||f.a!=a)return stock.getAsBoolean();
        if(!f.entered||f.paid||!f.open()||!fresh(f.source,f.plain)||f.i.isMastered(a)||ap!=0D||mp!=MP)throw Declined.OWNED;
        var ex=TensuraStorages.getExistenceFrom(a);if(ex==null)throw Declined.OWNED;
        double m=ex.getMagicule(),p=ex.getAura(),s=ex.getSpiritualHealth();
        if(!Double.isFinite(m)||!Double.isFinite(p)||!Double.isFinite(s)||p<0D||m<MP)throw Declined.OWNED;
        boolean out=stock.getAsBoolean();
        if(out||TensuraStorages.getExistenceFrom(a)!=ex||ex.getMagicule()!=m-MP||ex.getAura()!=p||ex.getSpiritualHealth()!=s)throw Declined.OWNED;
        f.paid=true;return false;
    }
    public static void flag(LivingEntity a,ItemStack s,String key,boolean v,Runnable stock){
        var f=INPUT.get();if(f==null||f.a!=a){stock.run();return;}
        String wanted=switch(f.flags){case 0->"GardenerBlessed";case 1->"GardenerMastery";case 2->"NoonBlessing";default->"";};
        if(!f.paid||!f.open()||!f.intact()||s!=f.source||!wanted.equals(key)||v!=(f.flags!=1)||f.lore)throw Declined.OWNED;
        var prior=s.get(DataComponents.CUSTOM_DATA);stock.run();var next=s.get(DataComponents.CUSTOM_DATA);
        if(next==null||next==prior)throw Declined.OWNED;
        f.ownedData=next;f.flags++;
        if(next.copyTag().getBoolean(key)!=v)throw Declined.OWNED;
    }
    public static void lore(LivingEntity a,ItemStack s,Component line,Runnable stock){
        var f=INPUT.get();if(f==null||f.a!=a){stock.run();return;}
        if(f.flags!=3||f.lore||s!=f.source||line==null||!f.open()||!f.intact())throw Declined.OWNED;
        stock.run();f.ownedLore=s.get(DataComponents.LORE);
        if(f.ownedLore==null||f.ownedLore==f.originalLore)throw Declined.OWNED;
        f.lore=true;
    }
    private static boolean exactResistance(MobEffectInstance e){
        return e!=null&&e.is(MobEffects.DAMAGE_RESISTANCE)&&e.getDuration()==RES&&e.getAmplifier()==0&&!e.isAmbient()&&e.isVisible()&&e.showIcon();
    }
    public static void blessingBody(ManasSkillInstance i,LivingEntity a,int mode,Runnable stock){
        var f=INPUT.get();var old=FOOD_WRITER.get();
        if(f==null||f.a!=a){
            if(old==null){stock.run();return;}
            FOOD_WRITER.remove();try{stock.run();}finally{FOOD_WRITER.set(old);}return;
        }
        if(!f.entered||f.i!=i||mode!=MODE||!f.open()||f.paid||f.i.isMastered(a)||old!=null)throw Declined.OWNED;
        FOOD_WRITER.set(f);try{stock.run();if(!f.food||!f.restored)throw Declined.OWNED;}
        finally{FOOD_WRITER.remove();}
    }
    public static Object foodWrite(ItemStack s,DataComponentType<?> t,Object v,Supplier<Object> stock){
        var f=FOOD_WRITER.get();if(f==null||f.source!=s)return stock.get();
        if(!f.open()||!f.intact()||!f.lore||f.flags!=3||f.food||s!=f.source||t!=DataComponents.FOOD||!(v instanceof FoodProperties b)
            ||b.nutrition()!=f.plain.nutrition()||b.eatDurationTicks()!=DUR||b.canAlwaysEat()!=f.plain.canAlwaysEat()
            ||!b.usingConvertsTo().isEmpty()||b.effects().size()!=1||b.effects().getFirst().probability()!=1F
            ||!exactResistance(b.effects().getFirst().effect()))throw Declined.OWNED;
        var old=stock.get();
        if(s.get(DataComponents.FOOD)==b)f.blessed=b;
        if(old!=f.plain||f.blessed!=b)throw Declined.OWNED;
        f.food=true;
        // Restore before the provider's subsequent native mastery callbacks, cooldown, swing and sound.
        f.restore();if(!fresh(s,f.plain))throw Declined.OWNED;
        return old;
    }
    public static void cooldown(ManasSkillInstance i,int seconds,int mode,LivingEntity a,Runnable stock){
        var f=INPUT.get();if(f==null||f.a!=a){stock.run();return;}
        if(f.i!=i||mode!=MODE||seconds!=(i.isMastered(a)?1:CD)||!f.bound()||!f.paid||!f.restored||!f.food||i.onCoolDown(MODE))
            throw Declined.OWNED;
        stock.run();f.successfulCD=seconds==CD&&i.getCoolDown(MODE)==CD;
    }
    public static void finish(LivingEntity a,Runnable stock){
        if(!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()||FINISH.get()!=null){stock.run();return;}
        var f=ACTIVE.remove(a);
        if(f==null||!f.live()||f.w.getGameTime()!=f.born+DUR||a.getUseItemRemainingTicks()!=0
            ||a.hasEffect(MobEffects.DAMAGE_RESISTANCE)){stock.run();return;}
        FINISH.set(f);
        try{
            stock.run();
            if(!f.ate()||f.nativeApply==null||f.off.getCount()!=0)return;
            var q=new Status(f,f.offered);APPLY.set(q);
            try{
                f.accepted=f.nativeApply.getAsBoolean()&&q.put&&a.getEffect(MobEffects.DAMAGE_RESISTANCE)==f.offered;
                // Usual brain delayed callback later this same tick receives the genuine native saturation too.
                COMPLETED.put(a,f);
            }finally{APPLY.remove();}
        }finally{FINISH.remove();}
    }
    public static ItemStack consume(ItemStack s,Level w,LivingEntity a,Supplier<ItemStack> stock){
        var f=FINISH.get();if(f==null||f.a!=a)return stock.get();
        if(s!=f.off||w!=f.w||!f.live()||f.insideItem||f.used)return stock.get();
        f.insideItem=true;
        try{
            var result=stock.get();
            f.used=f.read&&f.bite&&f.decremented&&f.nativeApply!=null&&result==s&&s.isEmpty();
            return result;
        }finally{f.insideItem=false;}
    }
    public static FoodProperties properties(ItemStack s,LivingEntity a,Supplier<FoodProperties> stock){
        var actual=stock.get();var f=FINISH.get();
        if(f==null||f.a!=a||s!=f.off||!f.insideItem||f.read||!f.live()||actual!=f.plain)return actual;
        f.read=true;return f.blessed;
    }
    public static void eat(LivingEntity a,FoodProperties food,Runnable stock){
        var f=FINISH.get();if(f==null||f.a!=a||food!=f.blessed){stock.run();return;}
        if(!f.insideItem||!f.read||f.bite||f.insideEat||!f.live())return;
        f.bite=true;f.insideEat=true;try{stock.run();}finally{f.insideEat=false;}
    }
    public static void decrement(ItemStack s,int count,LivingEntity a,Runnable stock){
        var f=FINISH.get();
        boolean own=f!=null&&a==f.a&&s==f.off&&count==1&&f.bite&&f.nativeApply!=null&&!f.decremented&&f.live();
        stock.run();
        if(own&&s.isEmpty()&&s.getCount()==0)f.decremented=true;
    }
    public static boolean offer(LivingEntity a,MobEffectInstance e,BooleanSupplier stock){
        var f=FINISH.get();if(f==null||f.a!=a||!f.insideEat)return stock.getAsBoolean();
        if(!f.live()||f.nativeApply!=null||!exactResistance(e)||a.hasEffect(MobEffects.DAMAGE_RESISTANCE))return false;
        f.offered=e;f.nativeApply=stock;return true;
    }
    public static boolean beginStatus(LivingEntity a,MobEffectInstance e,Entity src){
        var q=APPLY.get();if(q==null||q.e!=e)return true;
        if(q.meal.a!=a||q.entered||src!=null||!q.meal.ate()||!exactResistance(e))return false;
        return q.entered=true;
    }
    public static boolean statusCommit(LivingEntity a,MobEffectInstance e,Entity src,boolean putting){
        var q=APPLY.get();if(q==null||q.e!=e)return true;
        if(q.meal.a!=a||!putting||q.put||!q.entered||src!=null||!q.meal.ate()||!exactResistance(e))return false;
        return q.put=true;
    }
    public static boolean forceStatus(MobEffectInstance e){
        var q=APPLY.get();return q==null||q.e!=e;
    }
    public static void delayed(Object behavior,LivingEntity a,Runnable stock){
        if(SATURATION.get()!=null){stock.run();return;}
        var f=COMPLETED.get(a);
        if(f==null||f.behavior!=behavior||f.a!=a||f.w.getGameTime()!=f.born+DUR||!f.attached()){
            stock.run();return;
        }
        COMPLETED.remove(a,f);SATURATION.set(f);
        try{stock.run();}finally{SATURATION.remove();}
    }
    public static Object delayedFood(ItemStack s,DataComponentType<?> t,Supplier<Object> stock){
        var current=stock.get();var f=SATURATION.get();
        if(f==null||f.consumeCopy!=s||t!=DataComponents.FOOD||current!=f.plain||f.saturationRead||!f.attached())return current;
        f.saturationRead=true;return f.blessed;
    }
    static void pre(EntityTickEvent.Pre e){
        var a=e.getEntity();if(!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        var f=ACTIVE.get(a);if(f!=null&&(!f.live()||w.getGameTime()>f.born+DUR))ACTIVE.remove(a,f);
        var c=COMPLETED.get(a);if(c!=null&&w.getGameTime()>c.born+DUR)COMPLETED.remove(a,c);
    }
    static void leave(EntityLeaveLevelEvent e){
        if(!(e.getLevel() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        ACTIVE.remove(e.getEntity());COMPLETED.remove(e.getEntity());
    }
    static void stopped(ServerStoppedEvent e){
        ACTIVE.entrySet().removeIf(q->q.getValue().w.getServer()==e.getServer());COMPLETED.entrySet().removeIf(q->q.getValue().w.getServer()==e.getServer());
    }
    private ScopedGardenerMeal(){}
}
