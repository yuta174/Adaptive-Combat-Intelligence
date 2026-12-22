package dev.tensura.aci;

import dev.architectury.event.EventResult;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.manascore.skill.impl.SkillStorage;



import java.lang.ref.WeakReference;
import java.util.*;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.world.item.BowItem;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.*;

import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/** Draft native, provider-owned Starlight attribute stances. No synthetic effects, attributes or players. */
public final class StarlightNativeStances {
    private static final String TAG="aci_starlight_stance_v1";
    private static final int WINDOW=60, SPACING=120;
    private enum Route {
        AVALON("trvirtuoso:avalon","com.github.lucifel.trvirtuoso.ability.skills.intrinsic.AvalonSkill","AVALON",
            "io.github.manasmods.tensura.registry.attribute.TensuraAttributes.AUTO_MELEE_DODGE_CHANCE","io.github.manasmods.tensura.registry.attribute.TensuraAttributes.AUTO_PROJECTILE_DODGE_CHANCE"),
        IDEAL("trvirtuoso:ideal","com.github.lucifel.trvirtuoso.ability.skills.intrinsic.IdealSkill","IDEAL","io.github.manasmods.manascore.attribute.api.ManasCoreAttributes.CRITICAL_ATTACK_CHANCE"),
        CONCENTRATOR("trvirtuoso:concentrator","com.github.lucifel.trvirtuoso.ability.skills.extra.ConcentratorSkill",""),
        ADMINISTRATIVE_AUTHORITY("trorigins:administrative_authority","io.github.dranyas.trorigins.ability.extra.AdministrativeAuthoritySkill","LAW_MANIPULATION",
            "io.github.manasmods.tensura.registry.attribute.TensuraAttributes.LAW_DEGRADATION"),
        CELESTIAL_EYE("trarcane:celestial_eye","org.adiris.trarcane.ability.skill.extra.CelestialEyeSkill","PRESENCE_SENSE",
            "io.github.manasmods.tensura.registry.attribute.TensuraAttributes.PRESENCE_SENSE"),
        AMETHYST_GOLEM_GENETICS("trstarlight:amethyst_golem_genetics", "com.github.propheticeclipse.tensurastarlight.ability.skill.intrinsic.arsnoveau.amethystGolemGeneticsSkill", "AMETHYST_GOLEM_GENETICS", "net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE"),
        HYPER_METABOLISTIC("trstarlight:hyper_metabolistic", "com.github.propheticeclipse.tensurastarlight.ability.skill.extra.arsnouveau.hyperMetabolisticSkill", "HYPER_METABOLISTIC", "com.hollingsworth.arsnouveau.api.perk.PerkAttributes.WHIRLIESPRIG", "com.hollingsworth.arsnouveau.api.perk.PerkAttributes.WIXIE", "dev.shadowsoffire.apothic_attributes.api.ALObjects$Attributes.HEALING_RECEIVED"),
        MALIGNANT_BODY("trstarlight:malignant_body", "com.github.propheticeclipse.tensurastarlight.ability.skill.intrinsic.malum.malignantBodySkill", "MALIGNANT_BODY", "team.lodestar.lodestone.registry.common.LodestoneAttributes.MAGIC_RESISTANCE", "com.sammy.malum.registry.common.MalumAttributes.MALIGNANT_CONVERSION"),
        STARBUNCLE_GENETICS("trstarlight:starbuncle_genetics", "com.github.propheticeclipse.tensurastarlight.ability.skill.intrinsic.arsnoveau.starbuncleGeneticsSkill", "STARBUNCLE_GENETICS", "net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED"),
        WILDEN_GUARDIAN_GENETICS("trstarlight:wilden_guardian_genetics", "com.github.propheticeclipse.tensurastarlight.ability.skill.intrinsic.arsnoveau.wildenGuardianGeneticsSkill", "WILDEN_GUARDIAN_GENETICS", "net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH"),
        WILDEN_HUNTER_GENETICS("trstarlight:wilden_hunter_genetics", "com.github.propheticeclipse.tensurastarlight.ability.skill.intrinsic.arsnoveau.wildenHunterGeneticsSkill", "WILDEN_HUNTER_GENETICS", "dev.shadowsoffire.apothic_attributes.api.ALObjects$Attributes.ARROW_VELOCITY", "dev.shadowsoffire.apothic_attributes.api.ALObjects$Attributes.DRAW_SPEED"),
        WILDEN_STALK("trstarlight:wilden_stalk", "com.github.propheticeclipse.tensurastarlight.ability.skill.extra.arsnouveau.wildenStalkSkill", "WILDEN_STALK", "dev.shadowsoffire.apothic_attributes.api.ALObjects$Attributes.ARROW_DAMAGE"),
        WILDEN_STALKER_GENETICS("trstarlight:wilden_stalker_genetics", "com.github.propheticeclipse.tensurastarlight.ability.skill.intrinsic.arsnoveau.wildenStalkerGeneticsSkill", "WILDEN_STALKER_GENETICS", "net.minecraft.world.entity.ai.attributes.Attributes.SNEAKING_SPEED", "net.minecraft.world.entity.ai.attributes.Attributes.GRAVITY");
        final ResourceLocation id; final String impl, modifierField; final String[] attrFields;
        final int modes=1;
        Route(String id,String impl,String mod,String... attrs){
            this.id=ResourceLocation.parse(id);this.impl=impl;modifierField=mod;attrFields=attrs;
        }
        boolean cross(){return !"trstarlight".equals(id.getNamespace());}
        boolean configured(){return cross()?Settings.crossAddonNativeStances:Settings.starlightNativeStances;}
        boolean useful(Mob a){return switch(this){
            case CONCENTRATOR -> recoveryFits(a);
            case WILDEN_HUNTER_GENETICS,WILDEN_STALK -> a instanceof RangedAttackMob && a.getMainHandItem().getItem() instanceof BowItem;
            case HYPER_METABOLISTIC -> a.getHealth()<a.getMaxHealth();
            default -> true;
        };}
    }
    private record Binding(ResourceLocation key,List<Holder<Attribute>> attrs){}
    private static final class Profile {
        static final Set<String> PINS=pins();
        static Set<String> pins(){
            if(!VerifiedLanes.pinnedCore())return Set.of();
            var out=new HashSet<String>();
            var providers=Map.of("trstarlight","7dd4342d931daeec3befcc0cdfdf354bdc4b7b73171b124d7b0196d8e055fdee",
                "trarcane","95244f59c6b0e6848527d9f2123ba3dd454488a5e659c5c9f6a7dada14b7b6d6",
                "trorigins","0eb8d2c57a782c6a88df3ffc2e6bc9f38f6569a0c5e1ab78d5f4a00f00e9fa3a",
                "trvirtuoso","2b8f158f2fdb92c88436edd9ec03d156d5ff1d520d168660fa4ca270249d3bbb");
            for(var pair:providers.entrySet())try{if(NightmareDiscovery.hasDigest(pair.getKey(),pair.getValue()))out.add(pair.getKey());}
                catch(java.io.IOException|java.security.GeneralSecurityException|RuntimeException|LinkageError absent){/* independent providers */}
            return Set.copyOf(out);
        }
        static final Map<Route,Binding> bindings=bind();
        @SuppressWarnings("unchecked")
        static Map<Route,Binding> bind(){
            var out=new EnumMap<Route,Binding>(Route.class);if(PINS.isEmpty())return out;
            for(var r:Route.values())try{
                var loader=StarlightNativeStances.class.getClassLoader();
                if(!PINS.contains(r.id.getNamespace())||r==Route.CONCENTRATOR)continue;
                var keyClass=r==Route.CELESTIAL_EYE?io.github.manasmods.tensura.registry.attribute.TensuraGlobalAttributeIds.class:Class.forName(r.impl,false,loader);
                var keyField=keyClass.getDeclaredField(r.modifierField);
                if(!keyField.trySetAccessible()||!(keyField.get(null) instanceof ResourceLocation key))continue;
                List<Holder<Attribute>> attrs=new ArrayList<>();
                for(var path:r.attrFields){int n=path.lastIndexOf('.');
                    var value=Class.forName(path.substring(0,n),false,loader).getField(path.substring(n+1)).get(null);
                    if(!(value instanceof Holder<?> h)||!(h.value() instanceof Attribute))break;attrs.add((Holder<Attribute>)h);}
                if(attrs.size()==r.attrFields.length)out.put(r,new Binding(key,List.copyOf(attrs)));
            }catch(ReflectiveOperationException|RuntimeException|LinkageError missing){/* optional provider absent */}
            return Map.copyOf(out);
        }
    }
    private static boolean trusted(Route r){return r!=null&&Profile.PINS.contains(r.id.getNamespace());}
    private static boolean enabled(Route r){return Settings.enabled&&Settings.verifiedDefaults&&r.configured()
        &&!Settings.legacyNativeAdapters&&trusted(r)&&StockCastOwnership.pinnedPair();}
    private static AttributeModifier[] mods(Mob a,Route r){
        if(r==Route.CONCENTRATOR)return new AttributeModifier[0];
        var b=Profile.bindings.get(r);if(b==null)return null;var list=new AttributeModifier[b.attrs.size()];
        for(int k=0;k<list.length;k++){var v=a.getAttribute(b.attrs.get(k));if(v==null)return null;list[k]=v.getModifier(b.key);}
        return list;
    }
    private static final class Lease {
        final Route route;final WeakReference<Mob> foe;final WeakReference<ManasSkillInstance> skill;final long expires;
        AttributeModifier[] mods;
        boolean captured,foreign;
        Lease(Route route,Mob foe,ManasSkillInstance skill,long expires){
            this.route=route;this.foe=new WeakReference<>(foe);this.skill=new WeakReference<>(skill);this.expires=expires;
        }
    }
    private static final Map<Mob,Lease> ACTIVE=new WeakHashMap<>();
    private static final Map<Mob,Long> LAST=new WeakHashMap<>();
    private static final Map<ManasSkillInstance,Lease> OBSERVED=new WeakHashMap<>();
    private static final ThreadLocal<ManasSkillInstance> OUR_SET=new ThreadLocal<>();
    private static Route route(ManasSkillInstance i){
        if(i==null||i.getSkillId()==null)return null;
        for(Route r:Route.values())if(i.getModes()==r.modes&&r.id.equals(i.getSkillId())&&r.impl.equals(i.getSkill().getClass().getName()))return r;
        return null;
    }
    private static boolean same(Mob a,Mob t,SkillStorage b,ManasSkillInstance i,Route r){
        return Settings.enabled&&Settings.verifiedDefaults&&r.configured()&&!Settings.legacyNativeAdapters
            &&trusted(r)&&StockCastOwnership.pinnedPair()
            &&t!=null&&a!=t&&!Combat.operatorDisabled(a)&&a.canAttack(t)
            &&a.level() instanceof ServerLevel l&&t.level()==l&&l.getServer().isSameThread()
            &&l.getEntity(a.getUUID())==a&&l.getEntity(t.getUUID())==t
            &&a.getTarget()==t&&t.getTarget()==a&&a.isAlive()&&t.isAlive()&&!a.isBaby()&&!t.isBaby()
            &&!a.isNoAi()&&!t.isNoAi()&&!a.isSleeping()&&!a.isUsingItem()&&!a.isShiftKeyDown()
            &&!a.isPassenger()&&!a.isVehicle()&&!t.isPassenger()&&!t.isVehicle()
            &&a.hasLineOfSight(t)&&a.distanceToSqr(t)<=144
            &&Combat.eligibleBaseDelayedAttack(a,t)&&Combat.ordinaryMovementMob(a)
            &&!NativeOrigins.changing(a)&&!StockCastOwnership.blocksAci(a)
            &&!SerpentLance.summoned(a)&&!SerpentLance.summoned(t)
            &&NativeOwnership.confirmedUnowned(a)&&NativeOwnership.confirmedUnowned(t)
            &&NativeOwnership.singleOwnerLane(a,t,null)&&SkillAPI.getSkillsFrom(a)==b
            &&b.getSkill(r.id).orElse(null)==i&&route(i)==r&&!i.shouldRemove()&&!i.isTemporarySkill()&&!i.isSubInstance()
            &&Double.isFinite(i.getMastery())&&i.getMastery()>=0&&b.getHeldSkills().isEmpty()&&!DragonForceModes.carrying(a)
            &&i.canBeToggled(a)&&i.canInteractSkill(a);
    }


    private static boolean exclusiveEye(Mob a,SkillStorage b,ManasSkillInstance own){
        // Multiple toggled sense providers can share the exact same registry key. Never borrow from them.
        return b.getLearnedSkills().size()<=128&&b.getLearnedSkills().stream().noneMatch(other->other!=own&&other.isToggled());
    }
    private static final class RecoveryRate {
        static final java.lang.reflect.Field CONFIG=find();
        static java.lang.reflect.Field find(){
            if(!trusted(Route.CONCENTRATOR))return null;
            try{var f=Class.forName(Route.CONCENTRATOR.impl,false,StarlightNativeStances.class.getClassLoader()).getDeclaredField("CONFIG");
                return f.trySetAccessible()?f:null;}catch(ReflectiveOperationException|LinkageError|RuntimeException absent){return null;}
        }
    }
    private static boolean recoveryFits(Mob a){
        var store=io.github.manasmods.tensura.storage.TensuraStorages.getExistenceFrom(a);
        if(store==null||a.hasInfiniteMaterials()||RecoveryRate.CONFIG==null)return false;
        try{var config=RecoveryRate.CONFIG.get(null);if(config==null)return false;
            double pct=config.getClass().getField("magiculeRegenPercent").getDouble(config);
            double mp=store.getMagicule(),max=io.github.manasmods.tensura.util.EnergyHelper.getBaseMaxMagicule(a),next=mp*(1D+pct/100D);
            return Double.isFinite(pct)&&Double.isFinite(mp)&&Double.isFinite(max)&&Double.isFinite(next)&&mp>0&&mp<max&&next>mp&&next<=max;
        }catch(ReflectiveOperationException|RuntimeException ex){return false;}
    }
    /** Only gate our own recovery lease. All foreign and already-enabled instances execute normally. */
    public static boolean allowNativeRecoveryTick(ManasSkillInstance i,LivingEntity owner){
        if(!(owner instanceof Mob a)||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread())return true;
        var lease=ACTIVE.get(a);
        if(lease==null||lease.route!=Route.CONCENTRATOR||lease.foreign||lease.skill.get()!=i||!marked(a,i,lease.route))return true;
        var b=SkillAPI.getSkillsFrom(a);
        if(b!=null&&w.getGameTime()<lease.expires&&same(a,lease.foe.get(),b,i,lease.route)&&recoveryFits(a))return true;
        if(b!=null)retire(a,b,i,lease);
        return false;
    }
    private static boolean canStart(Mob a,Mob t,SkillStorage b,ManasSkillInstance i,Route r){
        if(a.getPersistentData().contains(TAG)||!same(a,t,b,i,r)||i.isToggled()
            ||i.onCoolDown(0)||!r.cross()&&!i.canActivateSkill(a,0)||!r.useful(a)
            ||r==Route.CELESTIAL_EYE&&!exclusiveEye(a,b,i)
            ||i.getTag()!=null&&i.getTag().contains(TAG))return false;
        var at=mods(a,r);return at!=null&&Arrays.stream(at).allMatch(Objects::isNull);
    }
    static boolean start(Mob a,LivingEntity target,SkillStorage b){
        if((!Settings.starlightNativeStances&&!Settings.crossAddonNativeStances)||!(target instanceof Mob t)||OUR_SET.get()!=null
            ||a.getPersistentData().contains(TAG)||ACTIVE.containsKey(a)||a.level().getGameTime()<LAST.getOrDefault(a,0L))return false;
        var routes=Route.values();
        for(int n=0;n<routes.length;n++){var r=routes[(n+Math.floorMod(a.level().getGameTime()/60L+a.getId(),routes.length))%routes.length];
            if(!enabled(r))continue;
            var i=b.getSkill(r.id).orElse(null);if(i==null||!canStart(a,t,b,i,r))continue;
            long now=a.level().getGameTime();LAST.put(a,now+SPACING);boolean changed=false;
            try{
                changed=ExtraToggles.change(a,b,i,true,()->{
                    if(!canStart(a,t,b,i,r))return false;
                    var data=new CompoundTag();data.putString("id",r.id.toString());
                    a.getPersistentData().put(TAG,data);i.getOrCreateTag().putUUID(TAG,a.getUUID());
                    var lease=new Lease(r,t,i,now+WINDOW);ACTIVE.put(a,lease);
                    OBSERVED.put(i,lease);
                    OUR_SET.set(i);return true;
                });
            }catch(RuntimeException|LinkageError unavailable){return false;}
            finally{
                OUR_SET.remove();var lease=ACTIVE.get(a);
                if(lease!=null&&lease.skill.get()==i){
                    var at=mods(a,r);
                    if(at!=null&&!lease.foreign&&i.isToggled()){
                        lease.mods=at;lease.captured=true;var data=a.getPersistentData().getCompound(TAG);
                        data.putBoolean("captured",true);data.putInt("size",at.length);
                        for(int k=0;k<at.length;k++)writeSig(data,"m"+k,at[k]);a.getPersistentData().put(TAG,data);
                    }
                    if(!lease.captured||Arrays.stream(lease.mods).anyMatch(v->v==null||!Double.isFinite(v.amount()))
                        ||r!=Route.CONCENTRATOR&&Arrays.stream(lease.mods).noneMatch(v->v.amount()!=0D))retire(a,b,i,lease);
                }
            }
            return changed&&i.isToggled()&&ACTIVE.containsKey(a);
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
        if(!trusted(r)||!marked(a,i,r)||b.getSkill(r.id).orElse(null)!=i)return false;
        if(r==Route.CELESTIAL_EYE&&!exclusiveEye(a,b,i))return false;
        var at=mods(a,r);if(at==null)return false;
        if(lease!=null){if(!lease.captured||lease.foreign||lease.skill.get()!=i||lease.route!=r)return false;
            for(int k=0;k<at.length;k++)if(lease.mods[k]!=at[k])return false;return true;}
        var data=a.getPersistentData().getCompound(TAG);if(!data.getBoolean("captured")||data.getInt("size")!=at.length)return false;
        for(int k=0;k<at.length;k++)if(!matches(data,"m"+k,at[k]))return false;return true;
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
        if(OUR_SET.get()==i){OUR_SET.remove();return;}
        // Give up our shared PRESENCE_SENSE modifier before a different native toggle writes it.
        var store=i.getOwningStorage();
        if(on&&store!=null&&store.getOwner() instanceof Mob a&&a.level() instanceof ServerLevel w&&w.getServer().isSameThread()){
            var active=ACTIVE.get(a);
            var b=SkillAPI.getSkillsFrom(a);
            if(b==store&&active!=null&&active.route==Route.CELESTIAL_EYE&&active.skill.get()!=i)retire(a,b,active.skill.get(),active);
        }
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
    private StarlightNativeStances(){}
}
