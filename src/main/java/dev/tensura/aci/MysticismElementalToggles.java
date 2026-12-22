package dev.tensura.aci;

import dev.architectury.event.EventResult;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.manascore.skill.impl.SkillStorage;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.entity.monster.*;
import io.github.manasmods.tensura.registry.attribute.TensuraGlobalAttributeIds;
import java.lang.ref.WeakReference;
import java.util.*;
import net.minecraft.core.Holder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.monster.Zombie;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/** UNVERIFIED draft. Shared base + addon native elemental stance leases; toggle only, no active modes. */
public final class MysticismElementalToggles {
    private static final String TAG="tensura_aci_native_element_lease";
    private static final String MOD="io.github.Memoires.mysticism.";
    private static final String BASE="io.github.manasmods.tensura.registry.attribute.TensuraAttributes";
    private static final String ADDON=MOD+"registry.attributes.MysticismAttributes";
    private static final int WINDOW=60,SPACING=160;
    private enum Group {
        COLD(ADDON,"COLD","ice_breath"), LIGHT(BASE,"LIGHT","light_transform"), DARKNESS(BASE,"DARKNESS","darkness_transform"),
        EARTH(BASE,"EARTH","earth_transform","earth_jail"), LIGHTNING(BASE,"LIGHTNING","thunder_lance","thunder_breath"),
        WATER(BASE,"WATER","water_cutter","water_cutter_aspectual","water_transform"), WIND(BASE,"WIND","wind_cutter","wind_blade","wind_transform"),
        SPACE(BASE,"SPACE","space_transform");
        final String attrs,stem;final List<ResourceLocation> attacks;
        Group(String attrs,String stem,String... attacks){
            this.attrs=attrs;this.stem=stem;
            this.attacks=Arrays.stream(attacks).map(a->ResourceLocation.parse("tensura:"+a)).toList();
        }
    }
    private enum Route {
        ICE("ice_manipulation","IceManipulationSkill",Group.COLD,false),
        LIGHT("light_manipulation","LightManipulationSkill",Group.LIGHT,false),
        DARK_DOM("darkness_domination","DarknessDominationSkill",Group.DARKNESS,true),
        ICE_DOM("ice_domination","IceDominationSkill",Group.COLD,true),
        LIGHT_DOM("light_domination","LightDominationSkill",Group.LIGHT,true),
        EARTH_DOM("earth_domination","EarthDominationSkill",Group.EARTH,true,3),
        EARTH("earth_manipulation","EarthManipulationSkill",Group.EARTH,false,3),
        LIGHTNING_DOM("lightning_domination","LightningDominationSkill",Group.LIGHTNING,true,1),
        LIGHTNING("lightning_manipulation","LightningManipulationSkill",Group.LIGHTNING,false,1),
        WATER_DOM("water_domination","WaterDominationSkill",Group.WATER,true,1),
        WIND_DOM("wind_domination","WindDominationSkill",Group.WIND,true,1),
        SPACE("spatial_manipulation","SpatialManipulationSkill",Group.SPACE,false,1);
        final ResourceLocation id;final String impl;final Group group;final boolean dom,base;final int modes;
        Route(String path,String impl,Group group,boolean dom){this(path,impl,group,dom,1,false);}
        Route(String path,String impl,Group group,boolean dom,int modes){this(path,impl,group,dom,modes,true);}
        Route(String path,String impl,Group group,boolean dom,int modes,boolean base){
            this.base=base;this.modes=modes;this.id=ResourceLocation.parse((base?"tensura:":"mysticism:")+path);
            this.impl=(base?"io.github.manasmods.tensura.":MOD)+"ability.skill.extra."+impl;this.group=group;this.dom=dom;
        }
    }
    private record Bind(Holder<Attribute> boost,Holder<Attribute> degradation){}
    private record Attrs(AttributeInstance boost,AttributeInstance degradation){
        AttributeModifier boostMod(){return boost.getModifier(TensuraGlobalAttributeIds.ELEMENTAL_BOOST);}
        AttributeModifier degradationMod(){return degradation.getModifier(TensuraGlobalAttributeIds.DOMINATION_DEGRADATION);}
    }
    private static final class Profile {
        static final boolean DIGEST=exact();
        static final boolean CORE=VerifiedLanes.pinnedCore();
        static final boolean EXACT=CORE&&OfflinePackProjectileProfile.matchesManifest("/aci/profiles/skeleton-250.sha256",68);
        static final Map<Group,Bind> BINDS=bindings();
        private static boolean exact(){
            try{return NightmareDiscovery.hasDigest("mysticism","61e98fe4666cb2baa35396dca7d4e1bb7e41069f2ddfc4af9799b2bb5eb442d3");}
            catch(java.io.IOException|java.security.GeneralSecurityException|RuntimeException e){return false;}
        }
        private static Map<Group,Bind> bindings(){
            if(!CORE)return Map.of();
            var out=new EnumMap<Group,Bind>(Group.class);
            for(var g:Group.values())try{
                if(g==Group.COLD&&!DIGEST)continue;
                var cls=Class.forName(g.attrs,false,MysticismElementalToggles.class.getClassLoader());
                var boost=cls.getField(g.stem+"_BOOST").get(null);var degradation=cls.getField(g.stem+"_RESIST_DEGRADATION").get(null);
                if(boost instanceof Holder<?> b&&degradation instanceof Holder<?> d&&b.value() instanceof Attribute&&d.value() instanceof Attribute)
                    out.put(g,bind(b,d));
            }catch(ReflectiveOperationException|LinkageError|RuntimeException unavailable){}
            return Map.copyOf(out);
        }
        @SuppressWarnings("unchecked") private static Bind bind(Holder<?> b,Holder<?> d){return new Bind((Holder<Attribute>)b,(Holder<Attribute>)d);}
    }
    private static final class Lease {
        final Route route;final WeakReference<Mob> foe;final WeakReference<ManasSkillInstance> skill;final long expires;
        AttributeModifier boost,degradation;
        boolean captured,foreign;
        Lease(Route route,Mob foe,ManasSkillInstance skill,long expires){
            this.route=route;this.foe=new WeakReference<>(foe);this.skill=new WeakReference<>(skill);this.expires=expires;
        }
    }
    private static final Map<Mob,Lease> ACTIVE=new WeakHashMap<>();
    private static final Map<Mob,Long> LAST=new WeakHashMap<>();
    private static final Map<ManasSkillInstance,Lease> OBSERVED=new WeakHashMap<>();
    private static final ThreadLocal<ManasSkillInstance> OUR_SET=new ThreadLocal<>();
    private static boolean trusted(Route r){return r!=null&&(r.base?Profile.CORE:Profile.DIGEST);}
    private static boolean enabled(Route r){return Settings.enabled&&Settings.verifiedDefaults&&!Settings.legacyNativeAdapters
        &&trusted(r)&&(r.base?Settings.baseElementalToggles:Settings.mysticismElementalToggles)
        &&Profile.EXACT&&StockCastOwnership.pinnedPair();}
    private static Route route(ManasSkillInstance i){
        if(i==null||i.getSkillId()==null)return null;
        for(Route r:Route.values())if(i.getModes()==r.modes&&r.id.equals(i.getSkillId())&&r.impl.equals(i.getSkill().getClass().getName()))return r;
        return null;
    }
    private static Group group(ManasSkillInstance i){
        var r=route(i);if(r!=null)return r.group;
        var id=i.getSkillId();if(id==null)return null;
        return switch(id.toString()){
            case "mysticism:darkness_manipulation"->Group.DARKNESS;
            case "mysticism:cryogenic_cessation"->Group.COLD;
            case "mysticism:profaned_prominence"->Group.LIGHT;
            case "tensura:water_manipulation"->Group.WATER;
            case "tensura:wind_manipulation"->Group.WIND;
            case "tensura:spatial_domination","tensura:sniper","tensura:traveler"->Group.SPACE;
            default->null;
        };
    }
    private static Attrs attrs(Mob a,Route r){
        var b=Profile.BINDS.get(r.group);if(b==null)return null;
        var boost=a.getAttribute(b.boost);var degradation=a.getAttribute(b.degradation);
        return boost==null||degradation==null?null:new Attrs(boost,degradation);
    }
    private static boolean foreign(SkillStorage b,ManasSkillInstance i,Group g){
        return b.getLearnedSkills().size()>128||b.getLearnedSkills().stream().anyMatch(s->s!=i&&s.isToggled()&&group(s)==g);
    }
    private static boolean caster(Mob a,Route r){
        var c=a.getClass();if(c==GoblinEntity.class)return true;
        if(!r.base)return false;
        return switch(r.group){
            case EARTH -> c==BeastGnomeEntity.class||c==WarGnomeEntity.class;
            case WIND -> c==FeatheredSerpentEntity.class;
            case WATER -> c==AquaFrogEntity.class;
            case SPACE -> c==WingedCatEntity.class;
            default -> false;
        };
    }
    private static boolean same(Mob a,Mob t,SkillStorage b,ManasSkillInstance i,Route r){
        return enabled(r)&&caster(a,r)&&t!=null&&t.getClass()==Zombie.class
            &&!a.isBaby()&&!t.isBaby()&&!t.isNoAi()&&!t.isInvulnerable()&&a.getTarget()==t&&t.getTarget()==a
            &&a.level() instanceof ServerLevel l&&l.getServer().isSameThread()&&t.level()==l
            &&l.getEntity(a.getUUID())==a&&l.getEntity(t.getUUID())==t&&l.getNearestPlayer(a,48)==null
            &&Combat.eligibleBaseDelayedAttack(a,t)&&Combat.ordinaryMovementMob(a)&&!StockCastOwnership.blocksAci(a)&&!NativeOrigins.changing(a)&&!a.isSleeping()&&!a.isUsingItem()
            &&!a.isShiftKeyDown()&&!a.isPassenger()&&!a.isVehicle()&&a.hasLineOfSight(t)&&a.distanceToSqr(t)<=144
            &&NativeOwnership.confirmedUnowned(a)&&NativeOwnership.confirmedUnowned(t)&&NativeOwnership.singleOwnerLane(a,t,null)
            &&b.getSkill(r.id).orElse(null)==i&&route(i)==r&&!i.isTemporarySkill()&&!i.shouldRemove()
            &&i.getMastery()>=0&&!foreign(b,i,r.group);
    }
    private static boolean nextAttack(Mob a,Mob t,SkillStorage b,Route r){
        for(var id:r.group.attacks){
            var i=b.getSkill(id).orElse(null);
            if(i==null||i.isTemporarySkill()||i.shouldRemove())continue;
            if(AciApi.adapters(i).stream().anyMatch(x->x.role()==AciApi.Role.DAMAGE
                &&x.mode()>=0&&x.mode()<i.getModes()&&!i.onCoolDown(x.mode())&&i.canActivateSkill(a,x.mode())
                &&(!r.base||VerifiedLanes.allows(a,i,x))&&x.eligible(a,t,i)))return true;
        }
        return false;
    }
    private static boolean canStart(Mob a,Mob t,SkillStorage b,ManasSkillInstance i,Route r){
        if(a.getPersistentData().contains(TAG)||DragonForceModes.carrying(a)||!same(a,t,b,i,r)||!b.getHeldSkills().isEmpty()
            ||i.isToggled()||i.onCoolDown(0)||!i.canActivateSkill(a,0)||!i.canInteractSkill(a)||!i.canBeToggled(a))return false;
        var at=attrs(a,r);
        return at!=null&&at.boostMod()==null&&at.degradationMod()==null&&nextAttack(a,t,b,r);
    }
    static boolean start(Mob a,LivingEntity target,SkillStorage b){
        if(!Settings.baseElementalToggles&&!Settings.mysticismElementalToggles||!(target instanceof Mob t)||OUR_SET.get()!=null
            ||a.getPersistentData().contains(TAG)||ACTIVE.containsKey(a)||a.level().getGameTime()<LAST.getOrDefault(a,0L))return false;
        for(var r:Route.values()){
            if(!enabled(r))continue;
            var i=b.getSkill(r.id).orElse(null);if(i==null||MysticismBreathRoutes.match(i)!=null||!canStart(a,t,b,i,r))continue;
            long now=a.level().getGameTime();LAST.put(a,now+SPACING);
            try{
                return ExtraToggles.change(a,b,i,true,()->{
                    if(!canStart(a,t,b,i,r))return false;
                    var data=new CompoundTag();data.putString("id",r.id.toString());
                    a.getPersistentData().put(TAG,data);i.getOrCreateTag().putUUID(TAG,a.getUUID());
                    var lease=new Lease(r,t,i,now+WINDOW);ACTIVE.put(a,lease);
                    for(var learned:b.getLearnedSkills())if(group(learned)==r.group)OBSERVED.put(learned,lease);
                    OUR_SET.set(i);return true;
                });
            }catch(RuntimeException|LinkageError unavailable){return false;}
            finally{
                OUR_SET.remove();var lease=ACTIVE.get(a);
                if(lease!=null&&lease.skill.get()==i){
                    var at=attrs(a,r);
                    if(at!=null&&!lease.foreign&&i.isToggled()&&!foreign(b,i,r.group)){
                        lease.boost=at.boostMod();lease.degradation=at.degradationMod();lease.captured=true;
                        var data=a.getPersistentData().getCompound(TAG);data.putBoolean("captured",true);
                        writeSig(data,"boost",lease.boost);writeSig(data,"degradation",lease.degradation);
                        a.getPersistentData().put(TAG,data);
                    }
                    if(!lease.captured||lease.boost==null)retire(a,b,i,lease);
                }
            }
        }
        return false;
    }
    private static void writeSig(CompoundTag data,String key,AttributeModifier v){
        data.putBoolean(key+"Set",v!=null);
        if(v!=null){data.putDouble(key+"Amount",v.amount());data.putString(key+"Operation",v.operation().name());}
    }
    private static boolean matches(CompoundTag data,String key,AttributeModifier current){
        if(current==null)return !data.getBoolean(key+"Set");
        return data.getBoolean(key+"Set")&&Double.doubleToLongBits(current.amount())==Double.doubleToLongBits(data.getDouble(key+"Amount"))
            &&current.operation().name().equals(data.getString(key+"Operation"));
    }
    private static boolean marked(Mob a,ManasSkillInstance i,Route r){
        var s=i==null?null:i.getTag();
        return r!=null&&s!=null&&s.hasUUID(TAG)&&a.getUUID().equals(s.getUUID(TAG))
            &&a.getPersistentData().getCompound(TAG).getString("id").equals(r.id.toString());
    }
    private static boolean own(Mob a,SkillStorage b,ManasSkillInstance i,Route r,Lease lease){
        if(!trusted(r)||!marked(a,i,r)||b.getSkill(r.id).orElse(null)!=i||foreign(b,i,r.group))return false;
        var at=attrs(a,r);if(at==null)return false;
        if(lease!=null)return lease.captured&&!lease.foreign&&lease.skill.get()==i&&lease.route==r
            &&at.boostMod()==lease.boost&&at.degradationMod()==lease.degradation;
        var data=a.getPersistentData().getCompound(TAG);
        return data.getBoolean("captured")&&matches(data,"boost",at.boostMod())&&matches(data,"degradation",at.degradationMod());
    }
    private static void retire(Mob a,SkillStorage b,ManasSkillInstance i,Lease lease){
        var r=route(i);
        var saved=ResourceLocation.tryParse(a.getPersistentData().getCompound(TAG).getString("id"));
        var expected=Arrays.stream(Route.values()).filter(x->x.id.equals(saved)).findFirst().orElse(null);
        if(expected!=null&&!trusted(expected))return; // preserve provenance if provider disappears
        boolean marked=marked(a,i,r),ours=marked&&own(a,b,i,r,lease);
        ACTIVE.remove(a);if(lease!=null)OBSERVED.entrySet().removeIf(e->e.getValue()==lease);
        a.getPersistentData().remove(TAG);
        if(marked)i.getOrCreateTag().remove(TAG);
        if(!ours||!i.isToggled())return;
        OUR_SET.set(i);
        try{
            // Safe same-instance cleanup cannot be trapped by silence, a target change or low energy.
            // It calls only the provider's own off callback; no direct modifier writes.
            i.setToggled(false);i.onToggleOff(a);b.checkAndMarkDirty(i);
        }finally{OUR_SET.remove();}
    }
    public static void noticeSetter(ManasSkillInstance i,boolean on){
        if(OUR_SET.get()==i)return;
        var lease=OBSERVED.get(i);if(lease!=null)lease.foreign=true;
        var tag=i.getTag();if(tag!=null&&tag.hasUUID(TAG))tag.remove(TAG);
    }
    private static void review(Mob a,boolean force){
        if(!a.getPersistentData().contains(TAG)||!(a.level() instanceof ServerLevel l)||!l.getServer().isSameThread())return;
        var b=SkillAPI.getSkillsFrom(a);if(b==null)return;
        var id=ResourceLocation.tryParse(a.getPersistentData().getCompound(TAG).getString("id"));
        var i=id==null?null:b.getSkill(id).orElse(null);var r=route(i);var lease=ACTIVE.get(a);
        if(force||lease==null||i==null||r==null||l.getGameTime()>=lease.expires||!i.isToggled()
            ||!own(a,b,i,r,lease)||!same(a,lease.foe.get(),b,i,r))retire(a,b,i,lease);
    }
    static void pre(EntityTickEvent.Pre e){if(e.getEntity() instanceof Mob a)review(a,false);}
    static void join(EntityJoinLevelEvent e){if(e.getEntity() instanceof Mob a)review(a,true);}
    static void leave(EntityLeaveLevelEvent e){
        if(e.getEntity() instanceof Mob a)review(a,true);
        for(var v:new ArrayList<>(ACTIVE.entrySet()))
            if(v.getKey()!=null&&e.getEntity()==v.getValue().foe.get())review(v.getKey(),true);
    }
    static void target(LivingChangeTargetEvent e){
        if(e.isCanceled()||!(e.getEntity().level() instanceof ServerLevel l)||!l.getServer().isSameThread()||ACTIVE.isEmpty())return;
        for(var v:new ArrayList<>(ACTIVE.entrySet())){
            var a=v.getKey();var t=v.getValue().foe.get();
            if(a!=null&&(e.getEntity()==a&&e.getNewAboutToBeSetTarget()!=t||e.getEntity()==t&&e.getNewAboutToBeSetTarget()!=a))review(a,true);
        }
    }
    static void register(){
        SkillEvents.REMOVE_SKILL.register((i,e,m)->{
            if(e instanceof Mob a&&marked(a,i,route(i)))review(a,true);
            return EventResult.pass();
        });
    }
    private MysticismElementalToggles(){}
}
