package dev.tensura.aci;

import com.github.hvnbael.trnightmare.config.ability.skill.NightmareIntrinsicSkillConfig;
import com.github.hvnbael.trnightmare.registry.NeoNightmareRaces;
import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.race.api.RaceAPI;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.manascore.skill.api.SkillEvents;
import io.github.manasmods.manascore.skill.impl.SkillStorage;
import io.github.manasmods.tensura.ability.TensuraSkill;
import io.github.manasmods.tensura.damage.TensuraDamageHelper;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.IntSupplier;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.axolotl.Axolotl;
import net.minecraft.world.entity.monster.Drowned;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

/** Borrow exactly one real native armor stance around the two stock attribute reads of one native hit. */
public final class ScopedAxoDragonArmor {
    public static final String STEEL="com.github.hvnbael.trnightmare.ability.skill.intrinsic.axolotl.SteelDragonArmorSkill";
    public static final String WATER="com.github.hvnbael.trnightmare.ability.skill.intrinsic.axolotl.WaterDragonArmorSkill";
    public static final String FIRE="com.github.hvnbael.trnightmare.ability.skill.intrinsic.axolotl.FireDragonArmorSkill";
    public static final String POISON="com.github.hvnbael.trnightmare.ability.skill.intrinsic.axolotl.PoisonDragonArmorSkill";
    private static final ResourceLocation STEEL_ID=ResourceLocation.parse("trnightmare:steel_dragon_armor");
    private static final ResourceLocation WATER_ID=ResourceLocation.parse("trnightmare:water_dragon_armor");
    public interface Woven {}
    @FunctionalInterface public interface NativeMath {float run(float armor,float toughness);}
    private enum Route {
        STEEL(STEEL_ID,ScopedAxoDragonArmor.STEEL), WATER(WATER_ID,ScopedAxoDragonArmor.WATER),
        FIRE(ResourceLocation.parse("trnightmare:fire_dragon_armor"),ScopedAxoDragonArmor.FIRE),
        POISON(ResourceLocation.parse("trnightmare:poison_dragon_armor"),ScopedAxoDragonArmor.POISON);
        final ResourceLocation id;final String type;
        Route(ResourceLocation id,String type){this.id=id;this.type=type;}
        boolean enabled(){return switch(this){
            case STEEL -> Settings.scopedSteelDragonArmor;
            case WATER -> Settings.scopedWaterDragonArmor;
            case FIRE,POISON -> Settings.scopedSalamanderDragonArmor;
        };}
        boolean genuine(Mob a){
            var book=RaceAPI.getRaceFrom(a);var r=book==null?null:book.getRace().orElse(null);
            return r!=null&&r.getRace()==(switch(this){
                case STEEL -> NeoNightmareRaces.AXOLOTL_STEEL_DRAGON.get();
                case WATER -> NeoNightmareRaces.AXOLOTL_WATER_DRAGON.get();
                case FIRE -> NeoNightmareRaces.SALAMANDER_FIRE_DRAGON.get();
                case POISON -> NeoNightmareRaces.SALAMANDER_POISON_DRAGON.get();
            });
        }
        boolean config(){
            var c=ConfigRegistry.getConfig(NightmareIntrinsicSkillConfig.class);
            if(c==null)return false;
            if(this==STEEL){
                var b=c.SteelDragonArmor;return b!=null&&b.armorNormal==50&&b.armorMastered==100&&b.toughnessNormal==8F&&b.toughnessMastered==16F&&b.masteryTickInterval==10;
            }
            if(this==FIRE){
                var b=c.FireDragonArmor;return b!=null&&b.armorNormal==50&&b.armorMastered==100&&b.toughnessNormal==8F&&b.toughnessMastered==16F&&b.masteryTickInterval==10;
            }
            if(this==POISON){
                var b=c.PoisonDragonArmor;return b!=null&&b.armorNormal==50&&b.armorMastered==100&&b.toughnessNormal==8F&&b.toughnessMastered==16F&&b.masteryTickInterval==10;
            }
            var b=c.WaterDragonArmor;return b!=null&&b.armorNormal==50&&b.armorMastered==100&&b.toughnessNormal==8F&&b.toughnessMastered==16F&&b.masteryTickInterval==10;
        }
    }
    private static final class Pin {
        static final boolean EXACT=VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()
            &&OfflinePackProjectileProfile.matchesManifest("/aci/profiles/skeleton-250.sha256",68);
    }
    private static final ThreadLocal<Contact> ACTIVE=new ThreadLocal<>();
    private static final ThreadLocal<Borrow> PROVIDER=new ThreadLocal<>();
    private static final Map<ManasSkillInstance,Borrow> BITS=Collections.synchronizedMap(new IdentityHashMap<>());
    private static final Stop STOP=new Stop();
    private static final class Stop extends RuntimeException { Stop(){super(null,null,false,false);} }
    private static final class Contact {
        final Mob foe,a;final ServerLevel w;final DamageSource source;final float hp;
        Borrow b;boolean tried,read,math,credited;float raw,after;
        Contact(Mob foe,Mob a,ServerLevel w,DamageSource source){
            this.foe=foe;this.a=a;this.w=w;this.source=source;hp=a.getHealth();
        }
    }
    private static final class Borrow {
        final Contact c;final SkillStorage book;final ManasSkillInstance i;final Route route;
        final AttributeInstance armor,toughness;final boolean mastered;
        AttributeModifier a,t;int armed,phase;
        volatile boolean owns,foreign;
        boolean closed,closing,wore,onEntered,offEntered;
        Borrow(Contact c,SkillStorage book,ManasSkillInstance i,Route route){
            this.c=c;this.book=book;this.i=i;this.route=route;
            armor=c.a.getAttribute(Attributes.ARMOR);toughness=c.a.getAttribute(Attributes.ARMOR_TOUGHNESS);mastered=i.isMastered(c.a);
        }
        boolean modifiers(){
            return a!=null&&t!=null&&armor==c.a.getAttribute(Attributes.ARMOR)&&toughness==c.a.getAttribute(Attributes.ARMOR_TOUGHNESS)
                &&armor.getModifier(route.id)==a&&toughness.getModifier(route.id)==t;
        }
    }
    private static boolean enabled(){
        return Settings.enabled&&Settings.verifiedDefaults&&Settings.nightmaresMagic&&!Settings.legacyNativeAdapters
            &&(Settings.scopedSteelDragonArmor||Settings.scopedWaterDragonArmor||Settings.scopedSalamanderDragonArmor)&&Pin.EXACT;
    }
    private static boolean direct(Mob a,DamageSource d){
        var weapon=d==null?null:d.getWeaponItem();
        return d!=null&&(weapon==null||weapon.isEmpty())&&d.is(DamageTypes.MOB_ATTACK)&&d.isDirect()
            &&d.getEntity()==a&&d.getDirectEntity()==a&&!d.is(DamageTypeTags.IS_PROJECTILE)
            &&!d.is(DamageTypeTags.BYPASSES_INVULNERABILITY)&&!d.is(DamageTypeTags.BYPASSES_ARMOR)
            &&d instanceof TensuraDamageSource x&&x.tensura$getAbilityInstance()==null
            &&TensuraDamageHelper.isPhysicalAttack(d)&&!TensuraDamageHelper.isTensuraMagic(d);
    }
    private static boolean paired(Contact c){
        var a=c.a;var t=c.foe;var w=c.w;
        if(!enabled()||a.getClass()!=Axolotl.class||t.getClass()!=Drowned.class||a.level()!=w||t.level()!=w
            ||!w.getServer().isSameThread()||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t
            ||!ScopedNightmareSlotReactions.ordinary(a,t)||!Combat.eligibleBaseDelayedAttack(a,t)||!Combat.ordinaryMovementMob(a)
            ||SpellcraftPriority.blocks(a)||StockCastOwnership.blocksAci(t)||a.isRemoved()||t.isRemoved()||a.isBaby()||t.isBaby()
            ||!a.isInWater()||!t.isInWater()||a.isSleeping()||a.isUsingItem()||t.isUsingItem()
            ||a.isPassenger()||a.isVehicle()||t.isPassenger()||t.isVehicle()||a.hasInfiniteMaterials()||t.hasInfiniteMaterials()
            ||a.isInvulnerable()||t.isInvulnerable()||a.distanceToSqr(t)>16D||!t.hasLineOfSight(a)
            ||w.getNearestPlayer(a,32D)!=null||w.getNearestPlayer(t,32D)!=null||!direct(t,c.source))return false;
        for(var slot:EquipmentSlot.values())if(!a.getItemBySlot(slot).isEmpty()||!t.getItemBySlot(slot).isEmpty())return false;
        return true;
    }
    private static boolean owns(Borrow b,boolean on){
        var a=b.c.a;var i=b.i;
        return ACTIVE.get()==b.c&&paired(b.c)&&b.route.enabled()&&b.route.genuine(a)&&b.route.config()
            &&b.book==SkillAPI.getSkillsFrom(a)&&b.book.getOwner()==a&&b.book.getHeldSkills().isEmpty()
            &&b.book.getSkill(b.route.id).orElse(null)==i&&i.getOwningStorage()==b.book&&i.isToggled()==on
            &&i.canBeToggled(a)&&i.canInteractSkill(a)&&!i.onCoolDown(0)&&!i.isTemporarySkill()&&!i.isSubInstance()
            &&!i.shouldRemove()&&i.isMastered(a)==b.mastered&&Double.isFinite(i.getMastery())&&i.getMastery()>=0D;
    }
    public static boolean melee(Mob attacker,Entity raw,DamageSource d,float damage,BooleanSupplier stock){
        if(!enabled()||attacker.getClass()!=Drowned.class||!(raw instanceof Mob a)||a.getClass()!=Axolotl.class
            ||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()||!Float.isFinite(damage)||damage<=0F
            ||ACTIVE.get()!=null||!direct(attacker,d))return stock.getAsBoolean();
        var c=new Contact(attacker,a,w,d);if(!paired(c))return stock.getAsBoolean();
        ACTIVE.set(c);
        try{return stock.getAsBoolean();}
        finally{
            try{if(c.b!=null&&!c.b.closed)close(c.b,false);}
            finally{ACTIVE.remove();}
        }
    }
    public static int readArmor(LivingEntity receiver,DamageSource d,float raw,IntSupplier stock){
        var c=ACTIVE.get();
        if(c==null||c.a!=receiver)return stock.getAsInt();
        if(c.b!=null&&!c.b.closed&&(c.source!=d||c.tried)){
            close(c.b,false); // Unrelated/reentrant damage never gets a borrowed armor read.
            return stock.getAsInt();
        }
        if(c.tried||d!=c.source||!Float.isFinite(raw)||raw<=0F||raw>32F||!paired(c)
            ||c.a.getAbsorptionAmount()!=0F||c.a.getArmorValue()!=0||c.a.getAttributeValue(Attributes.ARMOR_TOUGHNESS)!=0D)
            return stock.getAsInt();
        c.tried=true;c.raw=raw;
        var book=SkillAPI.getSkillsFrom(c.a);
        if(book==null)return stock.getAsInt();
        Borrow open=null;
        for(var route:Route.values()){
            if(!route.enabled()||!route.genuine(c.a)||!route.config())continue;
            var i=book.getSkill(route.id).orElse(null);
            if(i==null||!(i.getSkill() instanceof Woven)||!(i instanceof ScopedMeleeMitigation.BitWoven)
                ||!(i.getSkill() instanceof TensuraSkill skill)||!route.type.equals(i.getSkill().getClass().getName())
                ||i.getModes()!=1||skill.getMagiculeCost(c.a,i,0)!=0D||skill.getAuraCost(c.a,i,0)!=0D)continue;
            var b=new Borrow(c,book,i,route);
            if(b.armor!=null&&b.toughness!=null&&b.armor.getModifier(route.id)==null&&b.toughness.getModifier(route.id)==null
                &&!BITS.containsKey(i)&&owns(b,false))open=b;
        }
        if(open!=null){
            var b=open;var choose=Changeable.of(b.i);
            if(!SkillEvents.TOGGLE_SKILL.invoker().toggleSkill(choose,c.a).isFalse()&&choose.get()==b.i&&owns(b,false)
                &&b.armor.getModifier(b.route.id)==null&&b.toughness.getModifier(b.route.id)==null){
                c.b=b;BITS.put(b.i,b);
                try{
                    write(b,true);
                    if(!b.owns||b.foreign||!owns(b,true))throw STOP;
                    b.phase=1;
                    try{b.i.onToggleOn(c.a);}finally{b.phase=0;}
                    if(b.closed||b.foreign||!b.owns||!b.modifiers()||!owns(b,true))throw STOP;
                    int actual=stock.getAsInt();
                    c.read=actual>0&&b.modifiers();return actual;
                }catch(Stop denied){close(b,false);}
            }
        }
        return stock.getAsInt();
    }
    public static float formula(LivingEntity t,DamageSource d,float raw,float armor,float toughness,NativeMath stock){
        var c=ACTIVE.get();
        if(c==null||c.a!=t||c.source!=d||c.b==null)return stock.run(armor,toughness);
        var b=c.b;
        // The vanilla armor/toughness values really came from the borrowed, native dual modifiers.
        boolean qualified=!b.closed&&!b.foreign&&b.owns&&b.modifiers()&&c.read&&raw==c.raw&&owns(b,true)
            &&armor==c.a.getArmorValue()&&toughness==(float)c.a.getAttributeValue(Attributes.ARMOR_TOUGHNESS)
            &&armor>0F&&toughness>0F;
        boolean nativeOff;
        try{nativeOff=close(b,qualified);}catch(Stop refused){nativeOff=false;}
        if(!qualified||!nativeOff||!paired(c)||!owns(b,false)){
            // Read the actual current native attributes after refusing or losing ownership; don't synthesize baseline math.
            return stock.run(c.a.getArmorValue(),(float)c.a.getAttributeValue(Attributes.ARMOR_TOUGHNESS));
        }
        // Only vanilla arithmetic consumes the two genuine values. The toggle and attributes are already off.
        float actual=stock.run(armor,toughness);
        c.math=Float.isFinite(actual)&&actual>0F&&actual<raw;
        if(c.math)c.after=actual;
        return actual;
    }
    private static void write(Borrow b,boolean v){
        b.armed=v?1:2;
        try{b.i.setToggled(v);}finally{b.armed=0;}
    }
    private static boolean close(Borrow b,boolean legal){
        if(b.closed)return false;
        if(b.closing){
            remove(b);
            if(!b.foreign&&b.owns&&b.i.isToggled())write(b,false);
            b.closed=true;BITS.remove(b.i,b);return false;
        }
        b.closing=true;
        boolean off=false;
        try{
            if(legal&&!b.foreign&&b.owns&&b.i.isToggled()){
                var choose=Changeable.of(b.i);
                off=!SkillEvents.TOGGLE_SKILL.invoker().toggleSkill(choose,b.c.a).isFalse()&&choose.get()==b.i;
            }
        }finally{
            try{
                if(!b.closed&&!b.foreign&&b.owns&&b.i.isToggled()){
                    write(b,false);
                    if(off&&!b.foreign&&!b.i.isToggled()&&b.modifiers()){
                        b.phase=2;try{b.i.onToggleOff(b.c.a);}finally{b.phase=0;}
                        b.wore=b.armor.getModifier(b.route.id)!=b.a&&b.toughness.getModifier(b.route.id)!=b.t;
                    }
                }
            }finally{b.closed=true;remove(b);BITS.remove(b.i,b);b.closing=false;}
        }
        return off&&!b.foreign&&b.wore;
    }
    private static void remove(Borrow b){
        if(b.a!=null&&b.armor==b.c.a.getAttribute(Attributes.ARMOR)&&b.armor.getModifier(b.route.id)==b.a)b.armor.removeModifier(b.route.id);
        if(b.t!=null&&b.toughness==b.c.a.getAttribute(Attributes.ARMOR_TOUGHNESS)&&b.toughness.getModifier(b.route.id)==b.t)b.toughness.removeModifier(b.route.id);
    }
    public static void bit(ManasSkillInstance i,boolean v,boolean setter,Runnable stock){
        var b=BITS.get(i);if(b==null){stock.run();return;}
        if(setter&&ACTIVE.get()==b.c&&!b.closed&&!b.foreign&&b.armed==(v?1:2)){
            b.armed=0;
            if(v&&!i.isToggled()){b.owns=true;stock.run();}
            else if(!v&&b.owns&&i.isToggled()){stock.run();b.owns=false;}
            return;
        }
        b.foreign=true;b.owns=false;remove(b);stock.run();
    }
    public static boolean saveBit(ManasSkillInstance i,String key,boolean v){
        var b=BITS.get(i);return "Toggled".equals(key)&&b!=null&&b.owns&&!b.foreign?false:v;
    }
    public static void provider(ManasSkillInstance i,LivingEntity a,boolean on,Runnable stock){
        var previous=PROVIDER.get();var b=BITS.get(i);
        boolean owned=b!=null&&b.c.a==a&&ACTIVE.get()==b.c&&!b.closed&&!b.foreign&&b.phase==(on?1:2);
        if(owned){
            if(on?b.onEntered:b.offEntered)throw STOP;
            if(on)b.onEntered=true;else b.offEntered=true;
            PROVIDER.set(b);
        }else PROVIDER.remove();
        try{stock.run();}finally{if(previous==null)PROVIDER.remove();else PROVIDER.set(previous);}
    }
    public static void add(ManasSkillInstance i,LivingEntity a,AttributeInstance at,AttributeModifier m,Runnable stock){
        var b=PROVIDER.get();
        if(b==null||b.i!=i||b.c.a!=a){stock.run();return;}
        boolean ar=at==b.armor,th=at==b.toughness;
        if(b.closed||b.phase!=1||!b.owns||b.foreign||!owns(b,true)||!b.route.id.equals(m.id())
            ||m.operation()!=AttributeModifier.Operation.ADD_VALUE||at.getModifier(m.id())!=null
            ||!(ar&&b.a==null&&m.amount()==(b.mastered?100D:50D)||th&&b.t==null&&m.amount()==(b.mastered?16D:8D)))throw STOP;
        if(ar)b.a=m;else b.t=m;
        stock.run();if(at.getModifier(m.id())!=m)throw STOP;
    }
    public static boolean removeProvider(ManasSkillInstance i,LivingEntity a,AttributeInstance at,ResourceLocation id,BooleanSupplier stock){
        var b=PROVIDER.get();if(b==null||b.i!=i||b.c.a!=a)return stock.getAsBoolean();
        var own=at==b.armor?b.a:at==b.toughness?b.t:null;
        return b.phase==2&&!b.foreign&&b.route.id.equals(id)&&own!=null&&at.getModifier(id)==own&&stock.getAsBoolean();
    }
    static void post(LivingDamageEvent.Post e){
        var c=ACTIVE.get();
        if(c==null||c.credited||!c.math||e.getEntity()!=c.a||e.getSource()!=c.source||c.b==null||!c.b.closed
            ||!Float.isFinite(e.getNewDamage())||e.getNewDamage()<=0F||e.getNewDamage()>c.after||c.a.getHealth()>=c.hp||!paired(c))return;
        c.credited=true;Combat.directControlOutcome(c.a,c.foe,c.b.i,true);
    }
    private ScopedAxoDragonArmor(){}
}
