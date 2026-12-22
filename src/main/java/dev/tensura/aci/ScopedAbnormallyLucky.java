package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.manascore.skill.impl.SkillStorage;
import io.github.manasmods.tensura.damage.*;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.storage.TensuraStorages;
import java.util.*;
import java.util.function.*;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.*;
import net.minecraft.resources.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.monster.Zombie;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/** Authored Abnormally Lucky probability, sampled for one real Apothic incoming-melee roll. */
public final class ScopedAbnormallyLucky {
    public interface Woven {}
    public static final String IMPL="com.github.propheticeclipse.tensurastarlight.ability.skill.extra.abnormallyLuckySkill";
    private static final ResourceLocation ID=ResourceLocation.parse("trstarlight:abnormally_lucky");
    private static final ResourceKey<Attribute> CRIT=ResourceKey.create(Registries.ATTRIBUTE,ResourceLocation.parse("apothic_attributes:crit_chance")),
        CRIT_DAMAGE=ResourceKey.create(Registries.ATTRIBUTE,ResourceLocation.parse("apothic_attributes:crit_damage"));
    private static final ThreadLocal<Contact> CONTACT=new ThreadLocal<>();
    private static final ThreadLocal<Frame> RUN=new ThreadLocal<>();
    private static final Map<ManasSkillInstance,Frame> FLAGS=Collections.synchronizedMap(new IdentityHashMap<>());
    private static final class Pin {
        static final boolean OK=VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()
            &&OfflinePackProjectileProfile.matchesManifest("/aci/profiles/skeleton-250.sha256",68)&&addons();
        static boolean addons(){
            try{return NightmareDiscovery.hasDigest("trstarlight","7dd4342d931daeec3befcc0cdfdf354bdc4b7b73171b124d7b0196d8e055fdee")
                &&NightmareDiscovery.hasDigest("apothic_attributes","7f84ee803e9d4fef2858db28f552724dc0ea6c3943db111cc947d70aa2c9c159")
                &&NightmareDiscovery.hasDigest("ars_nouveau","45c1b6022d8e63464177c1f822bda22c3d6fb66970857fd7677e4e3ccffd259f");}
            catch(java.io.IOException|java.security.GeneralSecurityException|RuntimeException|LinkageError absent){return false;}
        }
    }
    private static final class Ars {
        static final Holder<Attribute> DRY=dry();
        @SuppressWarnings("unchecked")
        private static Holder<Attribute> dry(){
            try{
                var c=Class.forName("com.hollingsworth.arsnouveau.api.perk.PerkAttributes");
                Object x=c.getField("DRYGMY").get(null);
                return x instanceof Holder<?> h&&h.value() instanceof Attribute?(Holder<Attribute>)h:null;
            }catch(ReflectiveOperationException|RuntimeException|LinkageError absent){return null;}
        }
    }
    private static final class Contact {
        final GoblinEntity a;final Zombie t;final DamageSource s;final ServerLevel w;
        boolean tried;
        Contact(GoblinEntity a,Zombie t,DamageSource s,ServerLevel w){this.a=a;this.t=t;this.s=s;this.w=w;}
    }
    private static final class Stat {
        final AttributeInstance at;final double expected,base;final AttributeModifier.Operation op;
        volatile AttributeModifier owned;
        Stat(AttributeInstance a,double exp,AttributeModifier.Operation op){at=a;expected=exp;base=a.getValue();this.op=op;}
        boolean hasOwn(){return owned!=null&&at.getModifier(ID)==owned;}
    }
    private static final class Frame {
        final Contact c;final LivingIncomingDamageEvent e;final SkillStorage b;final ManasSkillInstance i;
        final Stat chance;final List<Stat> stats;final double criticalDamage;final float amount;
        volatile boolean bit,foreign;
        int write;
        boolean closing;
        Frame(Contact c,LivingIncomingDamageEvent e,SkillStorage b,ManasSkillInstance i,Stat chance,List<Stat> stats,double damage){
            this.c=c;this.e=e;this.b=b;this.i=i;this.chance=chance;this.stats=stats;criticalDamage=damage;amount=e.getAmount();
        }
        boolean identity(){return SkillAPI.getSkillsFrom(c.a)==b&&b.getSkill(ID).orElse(null)==i;}
        boolean ownBit(){return FLAGS.get(i)==this&&bit&&!foreign&&identity()&&i.isToggled();}
        boolean live(){
            if(RUN.get()!=this||!enabled()||CONTACT.get()!=c||!identity()||!shape(c.a,i,b)||e.isCanceled()
                ||e.getEntity()!=c.t||e.getSource()!=c.s||e.getAmount()!=amount||!pair(c.a,c.t,c.w)||!source(c.a,c.s))return false;
            var damage=net.minecraft.core.registries.BuiltInRegistries.ATTRIBUTE.getHolder(CRIT_DAMAGE).orElse(null);
            return damage!=null&&c.a.getAttribute(damage)!=null&&c.a.getAttributeValue(damage)==criticalDamage;
        }
        boolean clean(){return stats.stream().allMatch(st->st.at.getModifier(ID)==null&&st.at.getValue()==st.base);}
    }
    private static boolean enabled(){
        return Settings.enabled&&Settings.verifiedDefaults&&!Settings.legacyNativeAdapters&&Settings.scopedAbnormallyLucky&&Pin.OK;
    }
    private static boolean source(GoblinEntity a,DamageSource s){
        return s!=null&&s.is(DamageTypes.MOB_ATTACK)&&s.isDirect()&&s.getEntity()==a&&s.getDirectEntity()==a
            &&!s.is(DamageTypeTags.IS_PROJECTILE)&&!s.is(DamageTypeTags.BYPASSES_INVULNERABILITY)
            &&s instanceof TensuraDamageSource t&&t.tensura$getAbilityInstance()==null
            &&TensuraDamageHelper.isPhysicalAttack(s)&&!TensuraDamageHelper.isTensuraMagic(s);
    }
    private static boolean pair(GoblinEntity a,Zombie t,ServerLevel w){
        return a.getClass()==GoblinEntity.class&&t.getClass()==Zombie.class&&w.getServer().isSameThread()
            &&t.level()==w&&a.level()==w&&w.getEntity(a.getUUID())==a&&w.getEntity(t.getUUID())==t
            &&a.isAlive()&&t.isAlive()&&!a.isRemoved()&&!t.isRemoved()&&!a.isNoAi()&&!t.isNoAi()&&!a.isBaby()&&!t.isBaby()
            &&!a.isPassenger()&&!t.isPassenger()&&!a.isVehicle()&&!t.isVehicle()&&!a.hasInfiniteMaterials()
            &&a.getMainHandItem().isEmpty()&&a.getOffhandItem().isEmpty()
            &&!a.isUsingItem()&&!a.isSleeping()&&!a.isShiftKeyDown()&&a.onGround()&&t.onGround()
            &&!a.isInLiquid()&&!t.isInLiquid()&&a.getTarget()==t&&t.getTarget()==a&&a.canAttack(t)&&t.canAttack(a)
            &&a.hasLineOfSight(t)&&a.distanceToSqr(t)<=16D&&Combat.eligibleBaseDelayedAttack(a,t)
            &&Combat.ordinaryMovementMob(a)&&!Combat.operatorDisabled(a)&&!StockCastOwnership.blocksAci(a)
            &&!NativeOrigins.changing(a)&&!NativeOrigins.changing(t)&&!SerpentLance.summoned(a)&&!SerpentLance.summoned(t)
            &&NativeOwnership.confirmedUnowned(a)&&NativeOwnership.confirmedUnowned(t)&&NativeOwnership.singleOwnerLane(a,t,null)
            &&w.getNearestPlayer(a,48)==null&&w.getNearestPlayer(t,48)==null;
    }
    private static boolean shape(GoblinEntity a,ManasSkillInstance i,SkillStorage b){
        if(i==null||b==null||b.getOwner()!=a||b.getSkill(ID).orElse(null)!=i||!ID.equals(i.getSkillId())||i.getModes()!=1
            ||!IMPL.equals(i.getSkill().getClass().getName())||!(i.getSkill() instanceof Woven)
            ||!(i instanceof ScopedMeleeMitigation.BitWoven)||i.isTemporarySkill()||i.isSubInstance()||i.shouldRemove()
            ||!Double.isFinite(i.getMastery())||i.getMastery()<0D||i.isMastered(a)||!i.canInteractSkill(a)||!i.canBeToggled(a)
            ||i.onCoolDown(0)||!b.getHeldSkills().isEmpty()||b.getLearnedSkills().size()>128
            ||b.getLearnedSkills().stream().anyMatch(other->other!=i&&other.isToggled()))return false;
        var slots=TensuraStorages.getAbilityFrom(a);
        if(slots==null||slots.isAbilityInActivePreset(i.getSkill()))return false;
        try{
            var f=i.getSkill().getClass().getDeclaredField("CONFIG");if(!f.trySetAccessible())return false;
            var c=f.get(null);if(c==null)return false;var cl=c.getClass();
            return cl.getField("luckBonusUnmastered").getDouble(c)==.05D&&cl.getField("lootingBonusUnmastered").getInt(c)==1
                &&cl.getField("critChanceBonusUnmastered").getDouble(c)==.05D;
        }catch(ReflectiveOperationException|RuntimeException no){return false;}
    }
    public static boolean contact(Mob actor,Entity target,DamageSource s,float raw,BooleanSupplier stock){
        if(!enabled()||CONTACT.get()!=null||RUN.get()!=null||actor.getClass()!=GoblinEntity.class
            ||target==null||target.getClass()!=Zombie.class||!(actor instanceof GoblinEntity a)||!(target instanceof Zombie t)
            ||!(a.level() instanceof ServerLevel w)||!Float.isFinite(raw)||raw<=0F||raw>16F
            ||!source(a,s)||!pair(a,t,w))return stock.getAsBoolean();
        CONTACT.set(new Contact(a,t,s,w));
        try{return stock.getAsBoolean();}finally{CONTACT.remove();}
    }
    public static double chanceRead(LivingEntity a,Holder<Attribute> key,LivingIncomingDamageEvent e,DoubleSupplier stock){
        if(!key.is(CRIT))return stock.getAsDouble();
        var outer=RUN.get();
        if(outer!=null){
            if(outer.c.a!=a||!outer.chance.hasOwn())return stock.getAsDouble();
            // A foreign/reentrant roll gets a genuine vanilla calculation without only this borrowed key.
            var anAttribute=new AttributeInstance(key,unused->{});
            anAttribute.replaceFrom(outer.chance.at);anAttribute.removeModifier(ID);return anAttribute.getValue();
        }
        var c=CONTACT.get();
        if(c==null||c.tried||c.a!=a||e.getEntity()!=c.t||e.getSource()!=c.s||e.isCanceled()
            ||!Float.isFinite(e.getAmount())||e.getAmount()<=0F||e.getAmount()>16F||!pair(c.a,c.t,c.w))
            return stock.getAsDouble();
        var b=SkillAPI.getSkillsFrom(a);var i=b==null?null:b.getSkill(ID).orElse(null);
        var crit=a.getAttribute(key);
        var damage=net.minecraft.core.registries.BuiltInRegistries.ATTRIBUTE.getHolder(CRIT_DAMAGE).orElse(null);
        if(!shape(c.a,i,b)||i.isToggled()||crit==null||damage==null||a.getAttribute(damage)==null||Ars.DRY==null)
            return stock.getAsDouble();
        var nativeBefore=stock.getAsDouble();var magnitude=a.getAttributeValue(damage);
        if(!Double.isFinite(nativeBefore)||nativeBefore<=0D||nativeBefore>=.75D
            ||!Double.isFinite(magnitude)||magnitude<=1D||magnitude>3D)return nativeBefore;
        var chance=new Stat(crit,.05D,AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        var stats=new ArrayList<Stat>();stats.add(chance);
        var luck=a.getAttribute(Attributes.LUCK);var dry=a.getAttribute(Ars.DRY);
        if(luck!=null)stats.add(new Stat(luck,.05D,AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        if(dry!=null)stats.add(new Stat(dry,1D,AttributeModifier.Operation.ADD_VALUE));
        if(chance.base!=nativeBefore||stats.stream().anyMatch(st->!Double.isFinite(st.base)||st.at.getModifier(ID)!=null))
            return nativeBefore;
        var f=new Frame(c,e,b,i,chance,List.copyOf(stats),magnitude);c.tried=true;RUN.set(f);
        double sampled=nativeBefore;
        try{
            if(ExtraToggles.change(c.a,b,i,true,()->{
                if(!f.live()||i.isToggled()||!f.clean()||FLAGS.containsKey(i))return false;
                FLAGS.put(i,f);f.write=1;return true;
            })&&f.ownBit()&&f.stats.stream().allMatch(Stat::hasOwn)&&f.live()){
                sampled=stock.getAsDouble();
            }
        }finally{
            try{close(f);}finally{RUN.remove();}
        }
        // Readiness is checked again after any real OFF listener, without re-running any crit logic.
        if(!f.foreign&&f.identity()&&!i.isToggled()&&f.clean()&&pair(c.a,c.t,c.w)
            &&!e.isCanceled()&&e.getEntity()==c.t&&e.getSource()==c.s&&e.getAmount()==f.amount
            &&a.getAttributeValue(damage)==magnitude&&Double.isFinite(sampled)&&sampled>nativeBefore&&sampled<1D
            &&Math.abs(sampled-nativeBefore*1.05D)<1e-12D)return sampled;
        return stock.getAsDouble();
    }
    public static void put(LivingEntity a,ManasSkillInstance i,AttributeInstance at,AttributeModifier mod,Runnable stock){
        var f=RUN.get();
        if(f==null||f.c.a!=a||f.i!=i){stock.run();return;}
        if(f.closing||!f.ownBit()||!f.live()||mod==null||!ID.equals(mod.id())||at.getModifier(ID)!=null)return;
        for(var st:f.stats){
            if(st.at!=at||st.owned!=null||mod.amount()!=st.expected||mod.operation()!=st.op)continue;
            st.owned=mod;stock.run();return;
        }
    }
    public static boolean remove(LivingEntity a,ManasSkillInstance i,AttributeInstance at,ResourceLocation id,BooleanSupplier stock){
        var f=RUN.get();
        if(f==null||f.c.a!=a||f.i!=i)return stock.getAsBoolean();
        return f.closing&&!f.foreign&&f.identity()&&ID.equals(id)
            &&f.stats.stream().anyMatch(st->st.at==at&&st.hasOwn())&&stock.getAsBoolean();
    }
    private static void close(Frame f){
        if(FLAGS.get(f.i)!=f)return;f.closing=true;
        try{
            // No Drygmy, Luck, or critical modifier is present when an OFF listener
            // executes: a synchronous third-party kill cannot inherit this sample.
            for(var st:f.stats)if(st.hasOwn())st.at.removeModifier(ID);
            if(f.ownBit()&&!ExtraToggles.change(f.c.a,f.b,f.i,false,()->{
                if(!f.ownBit())return false;
                f.write=2;return true;
            })&&f.ownBit()){
                f.write=2;f.i.setToggled(false);f.b.checkAndMarkDirty(f.i);
            }
        }finally{
            try{for(var st:f.stats)if(st.hasOwn())st.at.removeModifier(ID);}
            finally{FLAGS.remove(f.i,f);}
        }
    }
    public static void nativeBit(ManasSkillInstance i,boolean value,boolean setter,Runnable stock){
        var f=FLAGS.get(i);if(f==null){stock.run();return;}
        if(setter&&RUN.get()==f&&!f.foreign&&f.write==(value?1:2)){
            f.write=0;
            if(value&&!i.isToggled()){f.bit=true;stock.run();return;}
            if(!value&&f.bit&&i.isToggled()){stock.run();f.bit=false;return;}
        }
        f.foreign=true;f.bit=false;stock.run();
    }
    public static void nativeTick(ManasSkillInstance i,LivingEntity a,Runnable stock){
        var f=FLAGS.get(i);if(f==null||f.c.a!=a||!f.bit||f.foreign)stock.run();
    }
    public static boolean saveBit(ManasSkillInstance i,String key,boolean raw){
        var f=FLAGS.get(i);return raw&&(f==null||!f.bit||f.foreign||!"Toggled".equals(key));
    }
    public static ListTag saveAttrs(LivingEntity a,ListTag out){
        Frame f=null;
        synchronized(FLAGS){for(var item:FLAGS.values())if(item.c.a==a){f=item;break;}}
        if(f==null)return out;
        for(var st:f.stats){
            var m=st.owned;var k=st.at.getAttribute().unwrapKey().orElse(null);
            if(m==null||k==null||st.at.getModifier(ID)!=m)continue;
            var tag=m.save();
            for(int n=0;n<out.size();n++){
                var row=out.getCompound(n);
                if(!row.getString("id").equals(k.location().toString()))continue;
                var mods=row.getList("modifiers",Tag.TAG_COMPOUND);
                for(int j=mods.size()-1;j>=0;j--)if(tag.equals(mods.getCompound(j)))mods.remove(j);
            }
        }
        return out;
    }
    private ScopedAbnormallyLucky(){}
}

