package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.manascore.skill.impl.SkillStorage;
import io.github.manasmods.tensura.damage.*;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import java.util.*;
import java.util.function.*;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.TagKey;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.minecraft.world.damagesource.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

/** Starlight's actual Spirit Sorcerer ON/OFF passives sampled by Malum's native, already charged Soul Ward. */
public final class ScopedSpiritSorcerer {
    public interface Woven {}
    public static final String TYPE="com.github.propheticeclipse.tensurastarlight.ability.skill.extra.malum.spiritSorcererSkill";
    private static final String DATA="com.sammy.malum.common.data.attachment.SoulWardData";
    private static final String EVENT="com.sammy.malum.core.systems.events.ModifySoulWardPropertiesEvent";
    private static final String ARMOR="com.sammy.malum.common.item.curiosities.armor.SoulStainedSteelArmorItem";
    private static final ResourceLocation ID=ResourceLocation.parse("trstarlight:spirit_sorcerer");
    private static final ResourceKey<Attribute> CAP=key("soul_ward_capacity"),INTEGRITY=key("soul_ward_integrity");
    private static final float PHYSICAL=.70F;
    private static final TagKey<DamageType> MALUM_MAGIC=TagKey.create(Registries.DAMAGE_TYPE,ResourceLocation.parse("c:is_magic"));
    private static final TagKey<DamageType> MALUM_BYPASS=TagKey.create(Registries.DAMAGE_TYPE,ResourceLocation.parse("malum:bypasses_soul_ward"));
    private static final EquipmentSlot[] EQUIPMENT={EquipmentSlot.HEAD,EquipmentSlot.CHEST,EquipmentSlot.LEGS,EquipmentSlot.FEET};
    private static final String[] ITEMS={"soul_stained_steel_helmet","soul_stained_steel_chestplate","soul_stained_steel_leggings","soul_stained_steel_boots"};
    private static final Map<ManasSkillInstance,Borrow> BITS=Collections.synchronizedMap(new IdentityHashMap<>());
    private record Charged(Object data,ItemStack[] armor,double quantity){}
    private static final Map<GoblinEntity,Charged> CHARGED=new WeakHashMap<>();
    private static final ThreadLocal<Contact> CONTACT=new ThreadLocal<>();
    private static final ThreadLocal<WardHit> WARD=new ThreadLocal<>();
    private static final ThreadLocal<Borrow> MODS=new ThreadLocal<>();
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
    private static ResourceKey<Attribute> key(String id){return ResourceKey.create(Registries.ATTRIBUTE,ResourceLocation.fromNamespaceAndPath("malum",id));}
    private static boolean enabled(){return Settings.enabled&&Settings.verifiedDefaults&&!Settings.legacyNativeAdapters&&Settings.scopedSpiritSorcerer&&Pin.OK;}
    private static class Contact {
        final Zombie a;final GoblinEntity d;final DamageSource s;final ServerLevel w;final ItemStack[] armor;
        boolean invoked;WardHit witness;
        Contact(Zombie a,GoblinEntity d,DamageSource s,ServerLevel w,ItemStack[] armor){this.a=a;this.d=d;this.s=s;this.w=w;this.armor=armor;}
    }
    private static class WardHit {
        final Contact c;final LivingDamageEvent.Pre e;final Object existing;final float raw;
        Object nativeData;double initial,base,next,nativeAbsorption=Double.NaN;
        boolean sampled,passed,debit,damage,late,responders,proposed;
        WardHit(Contact c,LivingDamageEvent.Pre e,Object existing){this.c=c;this.e=e;this.existing=existing;raw=e.getNewDamage();}
        boolean exact(){return CONTACT.get()==c&&WARD.get()==this&&e.getEntity()==c.d&&e.getSource()==c.s&&source(c.a,c.s)&&pair(c.a,c.d,c.w)&&sameArmor(c);}
    }
    private static class Borrow {
        final WardHit hit;final ManasSkillInstance i;final SkillStorage b;final AttributeInstance cap,integrity;
        AttributeModifier capacityMark,integrityMark;
        volatile boolean bit,foreign;int arm;
        Borrow(WardHit h,ManasSkillInstance i,SkillStorage b,AttributeInstance cap,AttributeInstance integrity){
            hit=h;this.i=i;this.b=b;this.cap=cap;this.integrity=integrity;
        }
        boolean identity(){var d=hit.c.d;return b==SkillAPI.getSkillsFrom(d)&&b.getSkill(ID).orElse(null)==i;}
        boolean owns(){return identity()&&BITS.get(i)==this&&bit&&!foreign&&i.isToggled();}
    }
    private static boolean source(Zombie a,DamageSource s){
        return s!=null&&s.is(DamageTypes.MOB_ATTACK)&&s.isDirect()&&s.getEntity()==a&&s.getDirectEntity()==a
            &&!s.is(DamageTypeTags.IS_PROJECTILE)&&!s.is(DamageTypeTags.BYPASSES_INVULNERABILITY)&&!s.is(MALUM_MAGIC)&&!s.is(MALUM_BYPASS)
            &&s instanceof TensuraDamageSource t&&t.tensura$getAbilityInstance()==null
            &&TensuraDamageHelper.isPhysicalAttack(s)&&!TensuraDamageHelper.isTensuraMagic(s);
    }
    private static boolean pair(Zombie a,GoblinEntity d,ServerLevel w){
        return w.getServer().isSameThread()&&a.level()==w&&d.level()==w&&w.getEntity(a.getUUID())==a&&w.getEntity(d.getUUID())==d
            &&a.getTarget()==d&&d.getTarget()==a&&a.isAlive()&&d.isAlive()&&!a.isRemoved()&&!d.isRemoved()
            &&!a.isBaby()&&!d.isBaby()&&!a.isNoAi()&&!d.isNoAi()&&!d.isInvulnerable()&&!d.isTame()
            &&!a.isPassenger()&&!a.isVehicle()&&!d.isPassenger()&&!d.isVehicle()&&!d.isSleeping()&&!d.isUsingItem()
            &&!d.isShiftKeyDown()&&!a.isInLiquid()&&!d.isInLiquid()&&!a.hasInfiniteMaterials()&&!d.hasInfiniteMaterials()
            &&a.getMainHandItem().isEmpty()&&a.getOffhandItem().isEmpty()&&d.getMainHandItem().isEmpty()&&d.getOffhandItem().isEmpty()
            &&a.distanceToSqr(d)<=16D&&a.hasLineOfSight(d)&&a.canAttack(d)&&d.canAttack(a)&&!Combat.friendly(d,a)
            &&Combat.eligibleBaseDelayedAttack(d,a)&&Combat.ordinaryMovementMob(d)&&!Combat.operatorDisabled(a)
            &&!StockCastOwnership.blocksAci(d)&&!NativeOrigins.changing(a)&&!NativeOrigins.changing(d)
            &&!SerpentLance.summoned(a)&&!SerpentLance.summoned(d)&&NativeOwnership.confirmedUnowned(a)
            &&NativeOwnership.confirmedUnowned(d)&&NativeOwnership.singleOwnerLane(a,d,null)
            &&w.getNearestPlayer(a,48)==null&&w.getNearestPlayer(d,48)==null;
    }
    private static boolean plainGear(ItemStack i,int slot){
        return i.isEmpty()||i.getCount()==1&&i.getItem().getClass().getName().equals(ARMOR)
            &&BuiltInRegistries.ITEM.getKey(i.getItem()).equals(ResourceLocation.fromNamespaceAndPath("malum",ITEMS[slot]));
    }
    private static ItemStack[] armor(GoblinEntity d){
        var gear=new ItemStack[EQUIPMENT.length];boolean one=false;
        for(int n=0;n<gear.length;n++){
            gear[n]=d.getItemBySlot(EQUIPMENT[n]);if(!plainGear(gear[n],n))return null;one|=!gear[n].isEmpty();
        }
        return one?gear:null;
    }
    private static boolean sameArmor(Contact c){
        for(int n=0;n<c.armor.length;n++)if(c.armor[n]!=c.d.getItemBySlot(EQUIPMENT[n])||!plainGear(c.armor[n],n))return false;
        return true;
    }
    private static boolean sameOriginalGear(ItemStack[] first,ItemStack[] second){
        if(first==null||second==null||first.length!=second.length)return false;
        for(int n=0;n<first.length;n++)if(first[n]!=second[n])return false;
        return true;
    }
    public static boolean contact(Mob a,Entity raw,DamageSource s,float amount,BooleanSupplier stock){
        var prior=CONTACT.get();
        if(prior!=null){CONTACT.remove();try{return stock.getAsBoolean();}finally{CONTACT.set(prior);}}
        if(!enabled()||a.getClass()!=Zombie.class||raw==null||raw.getClass()!=GoblinEntity.class||!(a instanceof Zombie z)
            ||!(raw instanceof GoblinEntity d)||!(z.level() instanceof ServerLevel w)||!source(z,s)||!pair(z,d,w)
            ||!Float.isFinite(amount)||amount<=0F||amount>=d.getHealth()||WARD.get()!=null||MODS.get()!=null)return stock.getAsBoolean();
        var gear=armor(d);
        if(gear==null)return stock.getAsBoolean();
        CONTACT.set(new Contact(z,d,s,w,gear));
        try{return stock.getAsBoolean();}finally{CONTACT.remove();}
    }
    private static final class OptionalMalum {
        static final Supplier<AttachmentType<Object>> DATA_KEY=attachment();
        @SuppressWarnings("unchecked") private static Supplier<AttachmentType<Object>> attachment(){
            try{return (Supplier<AttachmentType<Object>>) Class.forName("com.sammy.malum.registry.common.MalumAttachmentTypes").getField("SOUL_WARD").get(null);}
            catch(ReflectiveOperationException|RuntimeException|LinkageError absent){return null;}
        }
        static final ClassValue<java.lang.reflect.Method> AMOUNT=new ClassValue<>(){
            protected java.lang.reflect.Method computeValue(Class<?> c){
                try{return c.getName().equals(DATA)?c.getMethod("getSoulWard"):null;}
                catch(ReflectiveOperationException|RuntimeException absent){return null;}
            }
        };
        static Object existing(LivingEntity a){
            var key=DATA_KEY;if(key==null||!a.hasData(key))return null;
            return a.getData(key);
        }
        static double amount(Object data){
            try{var access=data==null?null:AMOUNT.get(data.getClass());return access==null?Double.NaN:((Number)access.invoke(data)).doubleValue();}
            catch(ReflectiveOperationException|RuntimeException no){return Double.NaN;}
        }
        static boolean cleanResponders(LivingEntity a){
            try{
                var lookup=Class.forName("team.lodestar.lodestone.handlers.ItemEventHandler");
                return emptyLookups((List<?>)lookup.getMethod("getEventResponders",LivingEntity.class).invoke(null,a));
            }catch(ReflectiveOperationException|RuntimeException|LinkageError absent){return false;}
        }
        static boolean emptyLookups(List<?> list){
            try{
                if(list==null)return false;
                for(var x:list)if(x==null||!(x.getClass().getMethod("result").invoke(x) instanceof Collection<?> entries)||!entries.isEmpty())return false;
                return true;
            }catch(ReflectiveOperationException|RuntimeException absent){return false;}
        }
    }
    public static void nativeRecharge(Object data,LivingEntity a,Runnable stock){
        if(!enabled()||a.getClass()!=GoblinEntity.class||!(a instanceof GoblinEntity d)
            ||!(d.level() instanceof ServerLevel w)||!w.getServer().isSameThread()||OptionalMalum.existing(d)!=data){
            stock.run();return;
        }
        var gear=armor(d);double before=OptionalMalum.amount(data);
        stock.run(); // stock tick, cooldown, actual charge, clamp, sync are wholly native
        double after=OptionalMalum.amount(data);
        if(gear!=null&&Double.isFinite(before)&&Double.isFinite(after)&&after>before&&OptionalMalum.existing(d)==data
            &&sameOriginalGear(gear,armor(d)))CHARGED.put(d,new Charged(data,gear,after));
    }
    public static void nativeHandler(LivingDamageEvent.Pre e,Runnable stock){
        var c=CONTACT.get();
        if(c==null||c.invoked||e.getEntity()!=c.d||e.getSource()!=c.s||WARD.get()!=null
            ||!pair(c.a,c.d,c.w)||!sameArmor(c)||!Float.isFinite(e.getNewDamage())||e.getNewDamage()<=0F){stock.run();return;}
        var data=OptionalMalum.existing(c.d);double ward=OptionalMalum.amount(data);
        var charged=CHARGED.get(c.d);
        if(charged==null||charged.data()!=data||!sameOriginalGear(charged.armor(),c.armor)||ward>charged.quantity()
            ||!Double.isFinite(ward)||ward<e.getNewDamage()*PHYSICAL||!OptionalMalum.cleanResponders(c.d)){stock.run();return;}
        var f=new WardHit(c,e,data);c.invoked=true;WARD.set(f);
        try{stock.run();}finally{WARD.remove();}
    }
    public static Object actualData(LivingEntity d,Supplier<?> key,Supplier<Object> stock){
        var out=stock.get();var f=WARD.get();
        if(f!=null&&f.c.d==d&&f.exact()&&key==OptionalMalum.DATA_KEY&&out==f.existing)f.nativeData=out;
        return out;
    }
    private static boolean skill(Borrow f,boolean on){
        var d=f.hit.c.d;var i=f.i;
        if(!f.identity()||f.b.getOwner()!=d||!(i instanceof ScopedMeleeMitigation.BitWoven)||!(i.getSkill() instanceof Woven)
            ||!i.getSkill().getClass().getName().equals(TYPE)||i.getModes()!=1||i.isToggled()!=on||i.getParentSkill()!=null
            ||i.isTemporarySkill()||i.isSubInstance()||i.shouldRemove()||!Double.isFinite(i.getMastery())||i.getMastery()<0D
            ||i.isMastered(d)||!i.canInteractSkill(d)||!i.canBeToggled(d)||!f.b.getHeldSkills().isEmpty()
            ||f.b.getLearnedSkills().stream().noneMatch(x->x==i)||!f.hit.exact())return false;
        try{
            var field=i.getSkill().getClass().getDeclaredField("CONFIG");if(!field.trySetAccessible())return false;
            var cfg=field.get(null);return cfg!=null&&cfg.getClass().getField("soulWardMultiUnmastered").getDouble(cfg)==.25D
                &&cfg.getClass().getField("soulWardIntegrityBonusUnmastered").getDouble(cfg)==1D;
        }catch(ReflectiveOperationException|RuntimeException|LinkageError absent){return false;}
    }
    private static boolean ready(Borrow f){
        var h=f.hit;var d=h.c.d;
        return h.exact()&&skill(f,false)&&!f.i.onCoolDown(0)&&f.cap.getModifier(ID)==null&&f.integrity.getModifier(ID)==null
            &&f.integrity.getValue()==h.base&&OptionalMalum.existing(d)==h.existing&&h.nativeData==h.existing
            &&OptionalMalum.amount(h.existing)==h.initial&&f.cap.getValue()>=h.initial&&h.initial>=h.raw*PHYSICAL;
    }
    public static double integrity(LivingEntity d,Holder<Attribute> attr,DoubleSupplier stock){
        var h=WARD.get();
        if(h==null||h.c.d!=d||!attr.is(INTEGRITY)||h.sampled||h.nativeData!=h.existing||MODS.get()!=null||!h.exact())return stock.getAsDouble();
        var cap=BuiltInRegistries.ATTRIBUTE.getHolder(CAP).orElse(null);
        var ca=cap==null?null:d.getAttribute(cap);var at=d.getAttribute(attr);
        var b=SkillAPI.getSkillsFrom(d);var i=b==null?null:b.getSkill(ID).orElse(null);
        if(i==null||ca==null||at==null)return stock.getAsDouble();
        h.base=at.getValue();h.initial=OptionalMalum.amount(h.nativeData);
        if(h.base!=1D)return stock.getAsDouble();
        var f=new Borrow(h,i,b,ca,at);
        if(!ready(f))return stock.getAsDouble();
        MODS.set(f);
        try{
            if(ExtraToggles.change(h.c.d,b,i,true,()->{
                if(!ready(f)||BITS.containsKey(i))return false;
                BITS.put(i,f);f.arm=1;return true;
            })&&f.owns()&&skill(f,true)&&f.capacityMark!=null&&f.integrityMark!=null
                &&ca.getModifier(ID)==f.capacityMark&&at.getModifier(ID)==f.integrityMark
                &&OptionalMalum.existing(d)==h.existing&&OptionalMalum.amount(h.existing)==h.initial){
                h.next=stock.getAsDouble();
                if(h.next==2D&&h.exact()){h.sampled=true;return h.next;}
            }
        }finally{try{close(f);}finally{MODS.remove();}}
        return stock.getAsDouble();
    }
    public static List<?> responders(LivingEntity d,Supplier<List<?>> stock){
        var out=stock.get();var h=WARD.get();
        if(h!=null&&h.c.d==d&&h.sampled)h.responders=OptionalMalum.emptyLookups(out);
        return out;
    }
    public static double physicalAbsorption(Object nativeEvent,DoubleSupplier stock){
        double x=stock.getAsDouble();var h=WARD.get();
        if(h!=null&&h.sampled&&nativeEvent!=null&&nativeEvent.getClass().getName().equals(EVENT))h.nativeAbsorption=x;
        return x; // Never replace the provider's own damage absorption.
    }
    public static double actualIntegrity(Object nativeEvent,DoubleSupplier stock){
        double amount=stock.getAsDouble();var h=WARD.get();
        if(h==null||!h.sampled||h.proposed||nativeEvent==null||!nativeEvent.getClass().getName().equals(EVENT)||amount!=h.next)
            return amount;
        h.proposed=true;
        if(!h.responders||h.nativeAbsorption!=(double)PHYSICAL||!h.exact()||OptionalMalum.existing(h.c.d)!=h.existing
            ||OptionalMalum.amount(h.existing)!=h.initial)return h.base;
        h.passed=true;return amount;
    }
    public static void realDebit(Object nativeData,double charge,Runnable stock){
        var h=WARD.get();double current=OptionalMalum.amount(nativeData);
        stock.run(); // Native Malum alone changes charge, even if this contact cannot be credited.
        if(h!=null&&h.passed&&h.nativeData==nativeData&&h.exact()&&current==h.initial&&charge>0D
            &&charge==h.raw*(double)PHYSICAL/h.next&&OptionalMalum.amount(nativeData)==h.initial-charge)h.debit=true;
    }
    public static void nativeDamage(LivingDamageEvent.Pre e,float amount,Runnable stock){
        var h=WARD.get();stock.run();
        if(h!=null&&h.e==e&&h.debit&&h.exact()&&amount>0F&&amount==(float)(h.raw-h.raw*(double)PHYSICAL)&&e.getNewDamage()==amount){
            h.damage=true;h.c.witness=h;
        }
    }
    static void late(LivingDamageEvent.Post e){
        var c=CONTACT.get();var h=c==null?null:c.witness;
        if(h!=null&&e.getEntity()==c.d&&e.getSource()==c.s&&Float.isFinite(e.getNewDamage())
            &&e.getNewDamage()>0F&&e.getNewDamage()<h.raw&&sameArmor(c))h.late=true;
    }
    private static void clear(AttributeInstance a,AttributeModifier m){if(m!=null&&a.getModifier(ID)==m)a.removeModifier(ID);}
    private static void close(Borrow f){
        // Retire both owned actual attributes before publishing the native OFF toggle event.
        clear(f.cap,f.capacityMark);clear(f.integrity,f.integrityMark);
        try{
            if(f.owns()&&!ExtraToggles.change(f.hit.c.d,f.b,f.i,false,()->{
                if(!f.owns())return false;f.arm=2;return true;
            })&&f.owns()){
                f.arm=2;f.i.setToggled(false);f.b.checkAndMarkDirty(f.i);
            }
        }finally{BITS.remove(f.i,f);}
    }
    public static void nativeBit(ManasSkillInstance i,boolean on,boolean setter,Runnable stock){
        var f=BITS.get(i);
        if(f==null){stock.run();return;}
        if(setter&&MODS.get()==f&&!f.foreign&&f.arm==(on?1:2)){
            f.arm=0;
            if(on){if(i.isToggled()){f.foreign=true;f.bit=false;return;}f.bit=true;}
            stock.run();if(!on)f.bit=false;return;
        }
        f.foreign=true;f.bit=false;stock.run();
    }
    public static boolean saveBit(ManasSkillInstance i,String k,boolean value){
        var f=BITS.get(i);return "Toggled".equals(k)&&f!=null&&f.bit&&!f.foreign?false:value;
    }
    public static void add(ManasSkillInstance i,LivingEntity a,AttributeInstance attr,AttributeModifier mod,Runnable stock){
        var f=MODS.get();
        if(f==null||f.i!=i||f.hit.c.d!=a||f.foreign){stock.run();return;}
        if(!f.owns()||!f.hit.exact()||!ID.equals(mod.id())||attr.getModifier(ID)!=null)return;
        if(attr==f.cap&&f.capacityMark==null&&mod.amount()==.25D&&mod.operation()==AttributeModifier.Operation.ADD_MULTIPLIED_BASE){
            stock.run();if(attr.getModifier(ID)==mod)f.capacityMark=mod;
        }else if(attr==f.integrity&&f.integrityMark==null&&mod.amount()==1D&&mod.operation()==AttributeModifier.Operation.ADD_VALUE){
            stock.run();if(attr.getModifier(ID)==mod)f.integrityMark=mod;
        }
    }
    public static boolean remove(ManasSkillInstance i,LivingEntity a,AttributeInstance attr,ResourceLocation id,BooleanSupplier stock){
        var f=MODS.get();
        if(f==null||f.i!=i||f.hit.c.d!=a||f.foreign||!ID.equals(id))return stock.getAsBoolean();
        return (attr==f.cap&&f.capacityMark!=null&&attr.getModifier(id)==f.capacityMark
            ||attr==f.integrity&&f.integrityMark!=null&&attr.getModifier(id)==f.integrityMark)&&stock.getAsBoolean();
    }
    public static ListTag saveAttrs(LivingEntity d,ListTag list){
        var f=MODS.get();if(f==null||f.hit.c.d!=d)return list;
        omit(list,f.cap,f.capacityMark);omit(list,f.integrity,f.integrityMark);return list;
    }
    private static void omit(ListTag list,AttributeInstance attr,AttributeModifier mark){
        if(mark==null||attr.getModifier(ID)!=mark)return;
        var type=attr.getAttribute().unwrapKey().orElse(null);if(type==null)return;
        for(int k=0;k<list.size();k++){
            var line=list.getCompound(k);if(!line.getString("id").equals(type.location().toString()))continue;
            var mods=line.getList("modifiers",Tag.TAG_COMPOUND);
            for(int n=mods.size()-1;n>=0;n--)if(mark.save().equals(mods.getCompound(n)))mods.remove(n);
        }
    }
    private ScopedSpiritSorcerer(){}
}
