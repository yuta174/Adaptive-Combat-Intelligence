package dev.tensura.aci;

import io.github.manasmods.tensura.damage.TensuraDamageSource;

import dev.tensura.aci.mixin.ScopedNativePegasusContactFrame;
import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.manascore.skill.impl.SkillStorage;
import io.github.manasmods.tensura.ability.TensuraSkill;
import io.github.manasmods.tensura.ability.skill.unique.StarvedSkill;
import io.github.manasmods.tensura.config.ability.AbilityConfig;
import io.github.manasmods.tensura.damage.TensuraDamageTypes;
import io.github.manasmods.tensura.entity.monster.OrcLordEntity;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.DoubleSupplier;
import net.minecraft.core.Holder;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.monster.warden.Warden;
import net.neoforged.neoforge.common.damagesource.DamageContainer;

/** The native fourth-wall mastery gain read on an already real first accepted Starved pulse. */
public final class ScopedFourthWall {
    public interface Woven {}
    public static final String IMPL="io.github.Memoires.mysticism.ability.skill.unique.FourthWallSkill";
    private static final ResourceLocation ID=ResourceLocation.parse("mysticism:fourth_wall"), STARVED=ResourceLocation.parse("tensura:starved");
    private static final double BASE=3D, BONUS=4D;
    private static final int FACTOR=2;
    private static final ThreadLocal<Hit> HIT=new ThreadLocal<>();
    private static final Map<ManasSkillInstance,Lease> BITS=Collections.synchronizedMap(new IdentityHashMap<>());
    private static final class Pin {
        static final boolean OK=VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()
            &&OfflinePackProjectileProfile.matchesManifest("/aci/profiles/skeleton-250.sha256",68)&&mysticism();
        static boolean mysticism(){
            try{return NightmareDiscovery.hasDigest("mysticism","61e98fe4666cb2baa35396dca7d4e1bb7e41069f2ddfc4af9799b2bb5eb442d3");}
            catch(java.io.IOException|java.security.GeneralSecurityException|RuntimeException|LinkageError x){return false;}
        }
    }
    private static final class Hit {
        final OrcLordEntity a;final Warden t;final ServerLevel w;
        final ManasSkillInstance casting;final SkillStorage book;final DamageSource source;
        final double startMastery;final float hp;
        DamageContainer post;
        float after,amount;
        int reads;
        Lease f;
        boolean hinted,awardEntered,awarded;
        Hit(OrcLordEntity a,Warden t,ServerLevel w,ManasSkillInstance casting,SkillStorage book,DamageSource source){
            this.a=a;this.t=t;this.w=w;this.casting=casting;this.book=book;this.source=source;startMastery=casting.getMastery();
            hp=t.getHealth();
        }
        boolean exact(){
            var nativeImpact=ScopedNativePegasusContactFrame.IMPACT.get();
            return HIT.get()==this&&nativeImpact!=null&&nativeImpact.external()&&nativeImpact.body==a
                &&nativeImpact.exact(t,source)&&nativeImpact.live()&&post==nativeImpact.container&&post!=null
                &&post.getSource()==source&&t.getHealth()==after&&amount==post.getNewDamage()&&after>0F&&after==hp-amount
                &&pair(a,t,w)&&ready(a,t,casting,book,source);
        }
    }
    private record Stat(Holder<Attribute> key,AttributeInstance at){
        boolean empty(){return at.getModifiers().isEmpty()&&at.getModifier(ID)==null&&at.getValue()==BASE;}
        boolean has(AttributeModifier own){return own!=null&&at.getModifier(ID)==own;}
        boolean only(AttributeModifier own){return has(own)&&at.getModifiers().size()==1;}
    }
    private static final class Lease {
        final Hit h;final ManasSkillInstance i;final Stat learn,master;
        volatile boolean bit,foreign;volatile AttributeModifier l,m;
        int arm,phase;
        boolean allowance,used;
        Lease(Hit h,ManasSkillInstance i,Stat learn,Stat master){this.h=h;this.i=i;this.learn=learn;this.master=master;}
        boolean identity(){return SkillAPI.getSkillsFrom(h.a)==h.book&&h.book.getSkill(ID).orElse(null)==i;}
        boolean owns(){return BITS.get(i)==this&&bit&&!foreign&&identity()&&i.isToggled();}
        boolean clean(){return learn.empty()&&master.empty();}
        boolean live(){
            return h.exact()&&identity()&&i.getOwningStorage()==h.book&&learn.at==h.a.getAttribute(learn.key)
                &&master.at==h.a.getAttribute(master.key)&&eligible(h,i);
        }
    }
    private static boolean enabled(){
        return Settings.enabled&&Settings.verifiedDefaults&&!Settings.legacyNativeAdapters&&Settings.scopedFourthWall&&Pin.OK;
    }
    private static boolean pair(OrcLordEntity a,Warden t,ServerLevel w){
        return enabled()&&a.level()==w&&t.level()==w&&w.getServer().isSameThread()&&w.getEntity(a.getUUID())==a&&w.getEntity(t.getUUID())==t
            &&a.getTarget()==t&&t.getTarget()==a&&a.isAlive()&&t.isAlive()&&t.getAbsorptionAmount()==0F
            &&!a.isRemoved()&&!t.isRemoved()&&NativeOwnership.confirmedUnowned(a)&&NativeOwnership.confirmedUnowned(t)
            &&NativeOwnership.singleOwnerLane(a,t,null)&&w.getNearestPlayer(a,64)==null&&w.getNearestPlayer(t,64)==null;
    }
    private static boolean ready(LivingEntity a,LivingEntity t,ManasSkillInstance i,SkillStorage b,DamageSource d){
        return b!=null&&i!=null&&i.getOwningStorage()==b&&SkillAPI.getSkillsFrom(a)==b&&b.getSkill(STARVED).orElse(null)==i
            &&b.getOwner()==a&&STARVED.equals(i.getSkillId())&&i.getSkill().getClass()==StarvedSkill.class
            &&i.getSkill() instanceof ScopedStarvedCorrosion.Woven&&!i.isMastered(a)&&!i.isTemporarySkill()
            &&!i.isSubInstance()&&!i.shouldRemove()&&Double.isFinite(i.getMastery())&&i.getMastery()>=0D
            &&i.getMastery()+14D<i.getMaxMastery()&&a!=t&&d!=null&&d.getDirectEntity()==a&&d.getEntity()==a
            &&d.is(TensuraDamageTypes.CORROSION)&&d instanceof TensuraDamageSource source&&source.tensura$isDodgeBypass()&&source.tensura$getAbilityMode()==0
            &&source.tensura$getAbilityInstance()==i&&source.tensura$getMagiculeCost()==0D&&source.tensura$getAuraCost()==0D;
    }
    private static boolean eligible(Hit h,ManasSkillInstance i){
        var config=ConfigRegistry.getConfig(AbilityConfig.class);
        return config!=null&&config.Mastery.masteryHitMultiplier==FACTOR&&i!=null&&i.getOwningStorage()==h.book
            &&h.book.getSkill(ID).orElse(null)==i&&ID.equals(i.getSkillId())&&i.getParentSkill()==null
            &&i.getModes()==1&&i.getSkill() instanceof Woven&&IMPL.equals(i.getSkill().getClass().getName())&&i instanceof ScopedMeleeMitigation.BitWoven
            &&i.getSkill() instanceof TensuraSkill k&&!i.isTemporarySkill()&&!i.isSubInstance()&&!i.shouldRemove()
            &&Double.isFinite(i.getMastery())&&i.getMastery()>=0D&&!i.onCoolDown(0)&&i.canBeToggled(h.a)&&i.canInteractSkill(h.a)
            &&k.getMagiculeCost(h.a,i,0)==0D&&k.getAuraCost(h.a,i,0)==0D;
    }
    public static boolean pulse(ManasSkillInstance i,LivingEntity owner,LivingEntity recipient,DamageSource d,
                                float amount,int elapsed,int mode,BooleanSupplier stock){
        if(!enabled()||HIT.get()!=null||elapsed!=0||mode!=0||amount!=5F||owner.getClass()!=OrcLordEntity.class
            ||recipient.getClass()!=Warden.class||!(owner instanceof OrcLordEntity a)||!(recipient instanceof Warden t)
            ||!(a.level() instanceof ServerLevel w)||!pair(a,t,w)||!Float.isFinite(t.getHealth())||t.getHealth()<=20F)
            return stock.getAsBoolean();
        var b=SkillAPI.getSkillsFrom(a);var passive=b==null?null:b.getSkill(ID).orElse(null);
        if(passive==null||passive.isToggled()||!ready(a,t,i,b,d))return stock.getAsBoolean();
        HIT.set(new Hit(a,t,w,i,b,d));
        try{return stock.getAsBoolean();}finally{HIT.remove();}
    }
    public static void post(LivingEntity t,DamageContainer d,Runnable stock){
        var h=HIT.get();var parent=ScopedNativePegasusContactFrame.IMPACT.get();
        if(h==null||h.t!=t||d.getSource()!=h.source||h.post!=null||parent==null||parent.container!=d
            ||!parent.external()||parent.body!=h.a||!parent.exact(t,h.source)||!parent.live()){
            stock.run();return;
        }
        float damage=d.getNewDamage(),health=t.getHealth();
        if(t.isAlive()&&Float.isFinite(damage)&&damage>0F&&damage<=5F&&health>0F&&health==h.hp-damage){
            h.post=d;h.after=health;h.amount=damage;
        }
        try{stock.run();}finally{h.post=null;}
    }
    public static double mastery(LivingEntity a,Holder<Attribute> key,LivingEntity t,DamageSource d,float amount,DoubleSupplier stock){
        var h=HIT.get();double base=stock.getAsDouble();
        if(h==null||h.a!=a||h.t!=t||h.source!=d||!key.equals(TensuraAttributes.ABILITY_MASTERY_GAIN)||amount!=h.amount
            ||h.reads!=0||!h.exact()||h.casting.getMastery()!=h.startMastery||base!=BASE)return base;
        h.reads++;
        var i=h.book.getSkill(ID).orElse(null);
        var l=a.getAttribute(TensuraAttributes.ABILITY_LEARNING_GAIN);var m=a.getAttribute(key);
        if(!eligible(h,i)||i.isToggled()||l==null||m==null)return base;
        var f=new Lease(h,i,new Stat(TensuraAttributes.ABILITY_LEARNING_GAIN,l),new Stat(key,m));
        if(!f.clean())return base;
        h.f=f;double sampled=Double.NaN;
        try{
            boolean on=ExtraToggles.change(h.a,h.book,i,true,()->{
                if(!f.live()||i.isToggled()||!f.clean()||BITS.containsKey(i))return false;
                BITS.put(i,f);f.arm=1;return true;
            });
            if(on&&f.owns()&&f.live()&&f.learn.only(f.l)&&f.master.only(f.m)){
                f.allowance=true;
                try{double nativeValue=stock.getAsDouble();if(f.used)sampled=nativeValue;}
                finally{f.allowance=false;}
            }
        }catch(RuntimeException|LinkageError declined){sampled=Double.NaN;}
        finally{
            try{close(f);}catch(RuntimeException|LinkageError declined){sampled=Double.NaN;}
        }
        if(sampled==BASE+BONUS&&!f.foreign&&!i.isToggled()&&f.live()&&f.clean()&&h.casting.getMastery()==h.startMastery){
            h.hinted=true;return sampled;
        }
        return base;
    }
    public static void award(ManasSkillInstance recipient,LivingEntity a,double offered,LivingEntity t,DamageSource d,float amount,
                             java.util.function.DoubleConsumer stock){
        var h=HIT.get();
        if(h==null||!h.hinted||h.a!=a||h.t!=t||h.source!=d||amount!=h.amount||recipient!=h.casting||h.awardEntered){
            stock.accept(offered);return;
        }
        h.awardEntered=true;
        if(!h.exact()||offered!=(BASE+BONUS)*FACTOR||recipient.getMastery()!=h.startMastery){
            stock.accept(offered==(BASE+BONUS)*FACTOR?BASE*FACTOR:offered);
            return;
        }
        // Same stock instance and native SkillEvents.SKILL_MASTERY permission/writes.
        stock.accept(offered);
        double written=recipient.getMastery();
        h.awarded=Double.isFinite(written)&&written>h.startMastery+BASE*FACTOR&&written<=h.startMastery+offered;
    }
    public static double protectedRead(LivingEntity a,Holder<Attribute> key,DoubleSupplier stock){
        var h=HIT.get();var f=h==null?null:h.f;
        if(f==null||h.a!=a)return stock.getAsDouble();
        Stat target;AttributeModifier held;
        if(f.master.key.equals(key)){target=f.master;held=f.m;}
        else if(f.learn.key.equals(key)){target=f.learn;held=f.l;}
        else return stock.getAsDouble();
        if(!target.has(held))return stock.getAsDouble();
        if(f.allowance&&!f.used&&target==f.master&&f.owns()){f.used=true;return stock.getAsDouble();}
        var view=new AttributeInstance(key,unused->{});
        view.replaceFrom(target.at);view.removeModifier(ID);
        return view.getValue();
    }
    private static Lease lease(LivingEntity a,ManasSkillInstance i){
        var f=BITS.get(i);return f!=null&&f.h.a==a?f:null;
    }
    public static void toggle(ManasSkillInstance i,LivingEntity a,boolean on,Runnable stock){
        var f=lease(a,i);if(f==null||f.foreign){stock.run();return;}
        if(HIT.get()!=f.h||f.phase!=0||(on?!f.owns():f.bit||i.isToggled()))return;
        f.phase=on?1:2;
        try{stock.run();}finally{f.phase=0;}
    }
    public static void put(LivingEntity a,ManasSkillInstance i,AttributeInstance stat,AttributeModifier mod,Runnable stock){
        var f=lease(a,i);if(f==null||f.foreign){stock.run();return;}
        if(f.phase!=1||!f.owns()||!f.live()||mod==null||!ID.equals(mod.id())||mod.amount()!=BONUS
            ||mod.operation()!=AttributeModifier.Operation.ADD_VALUE||stat.getModifier(ID)!=null)return;
        if(stat==f.learn.at&&f.l==null&&f.learn.empty())f.l=mod;
        else if(stat==f.master.at&&f.m==null&&f.master.empty())f.m=mod;
        else return;
        stock.run();
    }
    public static boolean remove(LivingEntity a,ManasSkillInstance i,AttributeInstance stat,ResourceLocation id,BooleanSupplier stock){
        var f=lease(a,i);if(f==null||f.foreign)return stock.getAsBoolean();
        return f.phase==2&&ID.equals(id)&&((stat==f.learn.at&&f.learn.has(f.l))||(stat==f.master.at&&f.master.has(f.m)))
            &&stock.getAsBoolean();
    }
    private static void retire(Lease f){
        if(f.learn.has(f.l))f.learn.at.removeModifier(ID);
        if(f.master.has(f.m))f.master.at.removeModifier(ID);
    }
    private static void close(Lease f){
        if(BITS.get(f.i)!=f)return;
        try{
            retire(f);
            try{
                if(f.owns()&&!ExtraToggles.change(f.h.a,f.h.book,f.i,false,()->{
                    if(!f.owns())return false;f.arm=2;return true;
                })&&f.owns()){f.arm=2;f.i.setToggled(false);f.h.book.checkAndMarkDirty(f.i);}
            }finally{
                if(f.owns()){f.arm=2;f.i.setToggled(false);f.h.book.checkAndMarkDirty(f.i);}
            }
        }finally{
            try{retire(f);}finally{BITS.remove(f.i,f);}
        }
    }
    public static void bit(ManasSkillInstance i,boolean on,boolean setter,Runnable stock){
        var f=BITS.get(i);if(f==null){stock.run();return;}
        if(setter&&HIT.get()==f.h&&!f.foreign&&f.arm==(on?1:2)){
            f.arm=0;
            if(on){if(i.isToggled()){f.foreign=true;f.bit=false;return;}f.bit=true;}
            stock.run();if(!on)f.bit=false;return;
        }
        f.foreign=true;f.bit=false;stock.run();
    }
    public static boolean saveBit(ManasSkillInstance i,String k,boolean raw){
        var f=BITS.get(i);
        return "Toggled".equals(k)&&f!=null&&f.bit&&!f.foreign?false:raw;
    }
    public static ListTag saveAttrs(LivingEntity a,ListTag out){
        Lease f=null;
        synchronized(BITS){for(var x:BITS.values())if(x.h.a==a){f=x;break;}}
        if(f==null)return out;
        drop(f.learn,f.l,out);drop(f.master,f.m,out);return out;
    }
    private static void drop(Stat s,AttributeModifier owned,ListTag out){
        var key=s.key.unwrapKey().orElse(null);
        if(key==null||!s.has(owned))return;
        var exact=owned.save();
        for(int n=0;n<out.size();n++){
            var attr=out.getCompound(n);
            if(!key.location().toString().equals(attr.getString("id")))continue;
            var mods=attr.getList("modifiers",Tag.TAG_COMPOUND);
            for(int k=mods.size()-1;k>=0;k--)if(exact.equals(mods.getCompound(k)))mods.remove(k);
        }
    }
    private ScopedFourthWall(){}
}
