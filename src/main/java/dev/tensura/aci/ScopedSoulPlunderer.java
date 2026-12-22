package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.manascore.skill.impl.SkillStorage;
import io.github.manasmods.tensura.damage.*;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.storage.TensuraStorages;
import java.lang.ref.WeakReference;
import java.util.*;
import java.util.function.*;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.*;
import net.minecraft.nbt.*;
import net.minecraft.resources.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.entity.living.*;

public final class ScopedSoulPlunderer {
    public interface Woven {}
    public static final String IMPL="com.github.propheticeclipse.tensurastarlight.ability.skill.intrinsic.malum.soulPlundererSkill";
    private static final ResourceLocation ID=ResourceLocation.parse("trstarlight:soul_plunderer");
    private static final ResourceLocation SCYTHE=ResourceLocation.parse("malum:crude_scythe"),
        WICKED=ResourceLocation.parse("malum:wicked_spirit"), EARTHEN=ResourceLocation.parse("malum:earthen_spirit");
    private static final ResourceKey<Attribute> SPOILS=ResourceKey.create(Registries.ATTRIBUTE,ResourceLocation.parse("malum:spirit_spoils"));
    private static final String DATA="com.sammy.malum.core.systems.spirit.EntitySpiritDropData";
    private static final Map<Zombie,Exposure> EXPOSED=new WeakHashMap<>();
    private static final Map<ManasSkillInstance,Award> BORROWED=Collections.synchronizedMap(new IdentityHashMap<>());
    private static final ThreadLocal<Contact> CONTACT=new ThreadLocal<>();
    private static final ThreadLocal<Award> AWARD=new ThreadLocal<>();
    private static final class Pin {
        static final boolean OK=VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()
            &&OfflinePackProjectileProfile.matchesManifest("/aci/profiles/skeleton-250.sha256",68)&&addons();
        static boolean addons(){
            try{return NightmareDiscovery.hasDigest("trstarlight","7dd4342d931daeec3befcc0cdfdf354bdc4b7b73171b124d7b0196d8e055fdee")
                &&NightmareDiscovery.hasDigest("malum","38f4fa53e8da9e3d67aa5f54f98fd7c83cb342f0463ce5c63a6864229c88efa8")
                &&NightmareDiscovery.hasDigest("lodestone","cc961af6a77391628378c1c838e521415fa895062b13def493d27234ca527f3e");}
            catch(java.io.IOException|java.security.GeneralSecurityException|RuntimeException|LinkageError absent){return false;}
        }
    }
    private record Exposure(WeakReference<GoblinEntity> host,WeakReference<ItemStack> item,
                              WeakReference<Object> soul,ServerLevel world,long at){}
    private static final class Contact {
        final GoblinEntity a;final Zombie t;final DamageSource s;final ServerLevel w;final ItemStack item;
        Exposure verified;
        boolean claimed;
        Contact(GoblinEntity a,Zombie t,DamageSource s,ServerLevel w){this.a=a;this.t=t;this.s=s;this.w=w;item=a.getMainHandItem();}
    }
    private static final class Award {
        final Contact c;final ManasSkillInstance i;final SkillStorage b;final AttributeInstance spoils;
        volatile AttributeModifier owned;
        volatile boolean bit,foreign;
        int pending;
        boolean directSpawn,studied,closing;
        Object data;
        Award(Contact c,ManasSkillInstance i,SkillStorage b,AttributeInstance spoils){this.c=c;this.i=i;this.b=b;this.spoils=spoils;}
        boolean identity(){return SkillAPI.getSkillsFrom(c.a)==b&&b.getSkill(ID).orElse(null)==i;}
        boolean ownBit(){return BORROWED.get(i)==this&&bit&&!foreign&&i.isToggled()&&identity();}
        boolean ownsMod(){return owned!=null&&spoils.getModifier(ID)==owned;}
        boolean correct(){return CONTACT.get()==c&&AWARD.get()==this&&c.claimed&&marked(c,c.verified)
            &&pair(c.a,c.t,c.w,c.item,true)&&source(c.a,c.s)&&identity()&&shape(c.a,i,b);}
    }
    private static boolean enabled(){
        return Settings.enabled&&Settings.verifiedDefaults&&!Settings.legacyNativeAdapters&&Settings.scopedSoulPlunderer&&Pin.OK;
    }
    private static boolean source(GoblinEntity a,DamageSource s){
        return s!=null&&s.is(DamageTypes.MOB_ATTACK)&&s.isDirect()&&s.getEntity()==a&&s.getDirectEntity()==a
            &&!s.is(DamageTypeTags.IS_PROJECTILE)&&!s.is(DamageTypeTags.BYPASSES_INVULNERABILITY)
            &&s instanceof TensuraDamageSource t&&t.tensura$getAbilityInstance()==null
            &&TensuraDamageHelper.isPhysicalAttack(s)&&!TensuraDamageHelper.isTensuraMagic(s);
    }
    private static boolean weapon(ItemStack i){
        return !i.isEmpty()&&i.getCount()==1&&SCYTHE.equals(BuiltInRegistries.ITEM.getKey(i.getItem()));
    }
    private static boolean pair(GoblinEntity a,Zombie t,ServerLevel w,ItemStack held,boolean dead){
        return w.getServer().isSameThread()&&a.getClass()==GoblinEntity.class&&t.getClass()==Zombie.class
            &&a.level()==w&&t.level()==w&&w.getEntity(a.getUUID())==a&&w.getEntity(t.getUUID())==t
            &&a.isAlive()&&!a.isRemoved()&&t.isAlive()!=dead&&!t.isRemoved()&&(!dead||t.getHealth()==0F)
            &&!a.isBaby()&&!t.isBaby()&&!a.isNoAi()&&!t.isNoAi()&&!a.isPassenger()&&!t.isPassenger()&&!a.isVehicle()&&!t.isVehicle()
            &&!a.isUsingItem()&&!a.isShiftKeyDown()&&!a.isSleeping()&&!a.hasInfiniteMaterials()&&!a.isInLiquid()&&!t.isInLiquid()
            &&a.getMainHandItem()==held&&weapon(held)&&a.getOffhandItem().isEmpty()&&a.getTarget()==t&&t.getTarget()==a
            &&a.distanceToSqr(t)<=16D&&a.hasLineOfSight(t)&&!Combat.friendly(a,t)&&!Combat.operatorDisabled(a)
            &&!StockCastOwnership.blocksAci(a)&&!StockCastOwnership.blocksAci(t)&&Combat.ordinaryMovementMob(a)
            &&NativeOwnership.confirmedUnowned(a)&&NativeOwnership.confirmedUnowned(t)&&NativeOwnership.singleOwnerLane(a,t,null)
            &&!NativeOrigins.changing(a)&&!NativeOrigins.changing(t)&&!SerpentLance.summoned(a)&&!SerpentLance.summoned(t)
            &&w.getNearestPlayer(a,48)==null&&w.getNearestPlayer(t,48)==null;
    }
    private static boolean shape(GoblinEntity a,ManasSkillInstance i,SkillStorage b){
        if(i==null||b==null||b.getOwner()!=a||!ID.equals(i.getSkillId())||i.getModes()!=1||!IMPL.equals(i.getSkill().getClass().getName())
            ||!(i.getSkill() instanceof Woven)||!(i instanceof ScopedMeleeMitigation.BitWoven)||i.isTemporarySkill()||i.isSubInstance()
            ||i.shouldRemove()||!Double.isFinite(i.getMastery())||i.getMastery()<0D||i.isMastered(a)
            ||!i.canInteractSkill(a)||!i.canBeToggled(a)||!b.getHeldSkills().isEmpty()||b.getLearnedSkills().size()>128
            ||b.getLearnedSkills().stream().anyMatch(other->other!=i&&other.isToggled()))return false;
        var slots=TensuraStorages.getAbilityFrom(a);
        if(slots==null||slots.isAbilityInActivePreset(i.getSkill()))return false;
        try{
            var f=i.getSkill().getClass().getDeclaredField("CONFIG");if(!f.trySetAccessible())return false;
            var c=f.get(null);
            return c!=null&&c.getClass().getField("spiritSpoilsBonusUnmastered").getDouble(c)==1D
                &&c.getClass().getField("spiritSpoilsBonusMastered").getDouble(c)==2D;
        }catch(ReflectiveOperationException|RuntimeException no){return false;}
    }
    private static boolean marked(Contact c,Exposure e){
        if(e==null||e.world()!=c.w||e.host().get()!=c.a||e.item().get()!=c.item||e.soul().get()==null||EXPOSED.get(c.t)!=e)return false;
        long dt=c.w.getGameTime()-e.at();return dt>=0L&&dt<=60L;
    }
    public static boolean contact(Mob a,Entity raw,DamageSource s,float amount,BooleanSupplier stock){
        if(!enabled()||CONTACT.get()!=null||AWARD.get()!=null||a.getClass()!=GoblinEntity.class||raw==null||raw.getClass()!=Zombie.class
            ||!(a instanceof GoblinEntity g)||!(raw instanceof Zombie z)||!(a.level() instanceof ServerLevel w)
            ||!Float.isFinite(amount)||amount<=0F||amount>32F||!source(g,s)||!pair(g,z,w,g.getMainHandItem(),false))
            return stock.getAsBoolean();
        var b=SkillAPI.getSkillsFrom(a);var i=b==null?null:b.getSkill(ID).orElse(null);
        if(!shape(g,i,b)||i.isToggled())return stock.getAsBoolean();
        CONTACT.set(new Contact(g,z,s,w));
        try{return stock.getAsBoolean();}finally{CONTACT.remove();}
    }
    public static void exposure(Object soul,LivingDamageEvent.Post e,boolean weaponBranch,Runnable stock){
        stock.run(); // Malum alone decides whether to expose a soul and writes its own duration.
        if(!enabled()||!(e.getEntity() instanceof Zombie t)||!(t.level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        var c=CONTACT.get();
        if(!weaponBranch||c==null||c.t!=t||c.s!=e.getSource()||!Float.isFinite(e.getNewDamage())||e.getNewDamage()<=0F
            ||!pair(c.a,t,w,c.item,false)){
            if(c==null||c.t!=t||c.s!=e.getSource()||t.isAlive())EXPOSED.remove(t);
            return; // The fatal Post never manufactures the qualifying earlier exposure.
        }
        EXPOSED.put(t,new Exposure(new WeakReference<>(c.a),new WeakReference<>(c.item),new WeakReference<>(soul),w,w.getGameTime()));
    }
    public static boolean actualExposure(Object soul,LivingDeathEvent e,BooleanSupplier stock){
        boolean yes=stock.getAsBoolean();
        var c=CONTACT.get();
        if(yes&&c!=null&&!e.isCanceled()&&e.getEntity()==c.t&&e.getSource()==c.s&&pair(c.a,c.t,c.w,c.item,true)){
            var candidate=EXPOSED.get(c.t);
            if(marked(c,candidate)&&candidate.soul().get()==soul)c.verified=candidate;
        }
        return yes; // Malum's native shouldDropSpirits remains authoritative.
    }
    public static void harvest(LivingEntity victim,LivingEntity collector,LivingDeathEvent e,Runnable stock){
        var c=CONTACT.get();
        if(c==null||c.claimed||AWARD.get()!=null||victim!=c.t||collector!=c.a||e.isCanceled()
            ||e.getSource()!=c.s||e.getEntity()!=c.t||!marked(c,c.verified)||!pair(c.a,c.t,c.w,c.item,true)){
            stock.run();return;
        }
        var b=SkillAPI.getSkillsFrom(c.a);var i=b==null?null:b.getSkill(ID).orElse(null);
        var holder=BuiltInRegistries.ATTRIBUTE.getHolder(SPOILS).orElse(null);
        var at=holder==null?null:c.a.getAttribute(holder);
        if(!shape(c.a,i,b)||i.isToggled()||at==null||!at.getModifiers().isEmpty()||at.getValue()!=0D){
            stock.run();return;
        }
        c.claimed=true;var f=new Award(c,i,b,at);
        AWARD.set(f);
        try{stock.run();}
        finally{try{close(f);}finally{EXPOSED.remove(c.t,c.verified);AWARD.remove();}}
    }
    public static void genuineSpawn(LivingEntity t,LivingEntity a,Level level,Runnable stock){
        var f=AWARD.get();
        if(f==null||f.c.t!=t||f.c.a!=a||level!=f.c.w||f.directSpawn||!f.correct()){stock.run();return;}
        f.directSpawn=true; // Reached only the stock uncached branch; never the catalyst/cached-drop branch.
        try{stock.run();}finally{f.directSpawn=false;}
    }
    private static boolean vanillaTable(Object data,List<ItemStack> entries){
        if(data==null||!DATA.equals(data.getClass().getName())||entries==null||entries.size()!=2)return false;
        try{
            if(data.getClass().getMethod("getItemAsSoul").invoke(data)!=null)return false;
            if(!(data.getClass().getMethod("getTotalSpirits").invoke(data) instanceof Integer n)||n!=2)return false;
        }catch(ReflectiveOperationException|RuntimeException unusable){return false;}
        var x=entries.get(0);var y=entries.get(1);
        if(x==y||x.getCount()!=1||y.getCount()!=1)return false;
        var k=BuiltInRegistries.ITEM.getKey(x.getItem());var l=BuiltInRegistries.ITEM.getKey(y.getItem());
        return WICKED.equals(k)&&EARTHEN.equals(l)||EARTHEN.equals(k)&&WICKED.equals(l);
    }
    public static double read(LivingEntity receiver,Holder<Attribute> attribute,Object data,
            LivingEntity victim,LivingEntity collector,List<ItemStack> entries,DoubleSupplier stock){
        var f=AWARD.get();
        if(f==null||receiver!=f.c.a||!attribute.is(SPOILS))return stock.getAsDouble();
        if(f.ownsMod()){
            // Use vanilla's real value calculation on an unattached copy, preserving any
            // unrelated modifier a nested callback installed while this one bit was borrowed.
            var nativeView=new AttributeInstance(attribute,unused->{});
            nativeView.replaceFrom(f.spoils);nativeView.removeModifier(ID);return nativeView.getValue();
        }
        double prior=stock.getAsDouble();
        if(f.studied||!f.directSpawn||victim!=f.c.t||collector!=f.c.a||!f.correct()||f.i.isToggled()
            ||prior!=0D||!f.spoils.getModifiers().isEmpty()||!vanillaTable(data,entries))return prior;
        f.studied=true;f.data=data;
        double observed=prior;boolean good=false;
        try{
            if(ExtraToggles.change(f.c.a,f.b,f.i,true,()->{
                if(!f.correct()||f.i.isToggled()||f.spoils.getValue()!=prior||!f.spoils.getModifiers().isEmpty()
                    ||!vanillaTable(data,entries))return false;
                BORROWED.put(f.i,f);f.pending=1;return true;
            })&&f.ownBit()&&f.ownsMod()&&f.spoils.getModifiers().size()==1&&f.correct()){
                observed=stock.getAsDouble();good=observed==1D;
            }
        }finally{close(f);}
        return good&&!f.foreign&&f.correct()&&!f.i.isToggled()&&f.spoils.getModifiers().isEmpty()
            &&f.spoils.getValue()==prior&&f.data==data&&vanillaTable(data,entries)?observed:prior;
        // Malum, after this return, runs the original floor, event, RNG and native spawning.
    }
    public static void add(LivingEntity a,ManasSkillInstance i,AttributeInstance stat,AttributeModifier m,Runnable stock){
        var f=AWARD.get();if(f==null||f.i!=i||f.c.a!=a){stock.run();return;}
        if(f.closing||!f.correct()||!f.ownBit()||stat!=f.spoils||!f.spoils.getModifiers().isEmpty()
            ||f.owned!=null||!ID.equals(m.id())||m.amount()!=1D||m.operation()!=AttributeModifier.Operation.ADD_VALUE)return;
        f.owned=m;stock.run();
    }
    public static boolean offRemove(LivingEntity a,ManasSkillInstance i,AttributeInstance stat,ResourceLocation id,BooleanSupplier stock){
        var f=AWARD.get();
        if(f==null||f.i!=i||f.c.a!=a)return stock.getAsBoolean();
        // The pinned provider OFF targets Ward capacity, not Spoils. This borrowed invocation
        // never removes a foreign Ward key, and the exact Spoils modifier is cleaned below.
        return false;
    }
    private static void close(Award f){
        if(BORROWED.get(f.i)!=f)return;
        f.closing=true;
        try{
            if(f.ownBit()&&!ExtraToggles.change(f.c.a,f.b,f.i,false,()->{
                if(!f.ownBit())return false;f.pending=2;return true;
            })&&f.ownBit()){
                f.pending=2;f.i.setToggled(false);f.b.checkAndMarkDirty(f.i);
            }
        }finally{
            try{if(f.ownsMod())f.spoils.removeModifier(ID);}
            finally{BORROWED.remove(f.i,f);}
        }
    }
    public static void nativeBit(ManasSkillInstance i,boolean on,boolean setter,Runnable stock){
        var f=BORROWED.get(i);if(f==null){stock.run();return;}
        if(setter&&AWARD.get()==f&&!f.foreign&&f.pending==(on?1:2)){
            f.pending=0;
            if(on&&!i.isToggled()){f.bit=true;stock.run();return;}
            if(!on&&f.bit&&i.isToggled()){stock.run();f.bit=false;return;}
        }
        f.foreign=true;f.bit=false;stock.run();
    }
    public static boolean saveBit(ManasSkillInstance i,String key,boolean raw){
        var f=BORROWED.get(i);return raw&&(f==null||!f.bit||f.foreign||!"Toggled".equals(key));
    }
    public static ListTag saveAttrs(LivingEntity a,ListTag out){
        Award f=null;
        synchronized(BORROWED){for(var item:BORROWED.values())if(item.c.a==a){f=item;break;}}
        if(f==null)return out;
        var mod=f.owned;
        if(mod==null||f.spoils.getModifier(ID)!=mod)return out;
        var tag=mod.save();
        for(int n=0;n<out.size();n++){
            var holder=out.getCompound(n);
            if(!holder.getString("id").equals(SPOILS.location().toString()))continue;
            var mods=holder.getList("modifiers",Tag.TAG_COMPOUND);
            for(int j=mods.size()-1;j>=0;j--)if(tag.equals(mods.getCompound(j)))mods.remove(j);
        }
        return out;
    }
    private ScopedSoulPlunderer(){}
}

