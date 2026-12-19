package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.TensuraSkill;
import io.github.manasmods.tensura.ability.skill.Skill;
import io.github.manasmods.tensura.entity.monster.LizardmanEntity;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import io.github.manasmods.tensura.storage.TensuraStorages;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Zombie;
import net.neoforged.fml.ModList;

/** Shared single self-effect press. A mode must be audited and supply a guarded native callback. */
public final class NativeSelfEffectPress {
    private record Mode(ResourceLocation id,String type,int mode,String nativeMode,int modeCount,
                        Supplier<Holder<MobEffect>> effect,BooleanSupplier enabled){}
    private static final Mode FORTUNA=new Mode(ResourceLocation.parse("foxablazeultimate:fortuna"),
        "com.foxablazeultimate.ability.skill.fortuna.FortunaSkill",3,"fortuna.sacred_haki_coat",4,
        ()->TensuraMobEffects.getReference(TensuraMobEffects.HAKI_COAT),()->Settings.fortunaCoat);
    private static final StandardCast.Profile PROFILE=new StandardCast.Profile(AciApi.Role.BUFF,FORTUNA.mode(),67,false,true,
        (m,s)->1,(m,s,r)->null,(m,t,s)->m==t&&eligible(FORTUNA,m,Combat.currentHostile(m),s),t->null,true);
    /** Applied only by the version- and digest-pinned optional mixin. */
    public interface ExcitationHook {}
    public interface ElementalHook {}
    private static final ResourceLocation FORM_KEY=ResourceLocation.parse("tensura:magic_earth_transform");
    private static final Mode FORM=new Mode(FORM_KEY,"",0,"",1,ElementalForms::effect,()->Settings.elementalForms);
    private static final StandardCast.Profile FORM_INPUT=new StandardCast.Profile(AciApi.Role.BUFF,0,68,false,true,
        (m,s)->1,(m,s,r)->null,(m,t,s)->m==t&&eligible(FORM,m,Combat.currentHostile(m),s),t->null,true);
    static boolean elementalAdapter(AciApi.Adapter a){return a==FORM_INPUT;}
    private static final ResourceLocation EXCITATION_EFFECT = ResourceLocation.parse("foxablazeultimate:velgrynd_excitation");
    private static final Mode VELGRYND = new Mode(ResourceLocation.parse("foxablazeultimate:velgrynd"),
        "com.foxablazeultimate.ability.skill.velgrynd.VelgryndSkill",1,"velgrynd.excitation",4,
        () -> net.minecraft.core.registries.BuiltInRegistries.MOB_EFFECT.getHolder(EXCITATION_EFFECT).orElse(null),
        () -> Settings.foxExcitation);
    // The native press charges before constructing the effect. Validate the public
    // config first, lazily and only on a matching Fox install. Never alter its values.
    private record ExcitationConfig(java.lang.reflect.Method settings, java.lang.reflect.Field seconds,
                                    java.lang.reflect.Field cooldown) {
        static final ExcitationConfig ACCESS = bind();
        private static ExcitationConfig bind() {
            try {
                var type = Class.forName("com.foxablazeultimate.config.VelgryndConfig",false,
                    NativeSelfEffectPress.class.getClassLoader());
                var getter = type.getMethod("settings");
                var values = getter.getReturnType();
                return new ExcitationConfig(getter,values.getField("excitationDurationSeconds"),
                    values.getField("excitationCooldown"));
            } catch (ReflectiveOperationException | RuntimeException | LinkageError unavailable) { return null; }
        }
        static boolean supported() {
            if (ACCESS == null) return false;
            try {
                var config = ACCESS.settings.invoke(null);
                int duration = ACCESS.seconds.getInt(config);
                return duration > 0 && duration <= 300 && ACCESS.cooldown.getInt(config) > 0;
            } catch (ReflectiveOperationException | RuntimeException | LinkageError unavailable) { return false; }
        }
    }
    private static final StandardCast.Profile EXCITATION = new StandardCast.Profile(AciApi.Role.BUFF,1,68,false,false,
        (m,s)->1,(m,s,r)->null,(m,t,s)->m==t && eligible(VELGRYND,m,Combat.currentHostile(m),s),t->null,true);
    private static final ThreadLocal<Scope> ACTIVE=new ThreadLocal<>();
    private static final class Scope{
        final Mode mode; final Mob actor; final LivingEntity enemy; final ManasSkillInstance skill; final int key;
        final double cost,before;
        boolean storing,dispatching,entered,triedDebit,paid,triedInstall,installed;
        MobEffectInstance pending;
        Scope(Mode mode,Mob actor,LivingEntity enemy,ManasSkillInstance skill,int key){
            this.mode=mode;this.actor=actor;this.enemy=enemy;this.skill=skill;this.key=key;
            cost=cost(mode,actor,skill);before=mp(actor);
        }
    }
    private static final class Stack {
        static final boolean READY=ready();
        static boolean ready(){
            var list=ModList.get();
            if(!ScopedFields.baseVersion()||!list.isLoaded("foxablazeultimate"))return false;
            var allowed=Set.of("minecraft","neoforge","architectury","geckolib","smartbrainlib","terrablender",
                "tensura","tensura_aci","aci_fixture","foxablazeultimate","trnightmare","nightmareutils","textanimator",
                "manascore","manascore_architectury","manascore_attribute","manascore_command","manascore_config",
                "manascore_inventory","manascore_keybind","manascore_network","manascore_race","manascore_skill","manascore_storage");
            if(list.getMods().stream().anyMatch(x->!allowed.contains(x.getModId())))return false;
            boolean pair=list.isLoaded("trnightmare");
            if(pair!=list.isLoaded("nightmareutils")||pair!=list.isLoaded("textanimator"))return false;
            try{
                return NightmareDiscovery.hasDigest("tensura","e89a4c8d3c67082ce4c21e8f0bf53098cf4cccf1b26499aa1ebb7b38b5540549")
                    &&NightmareDiscovery.hasDigest("manascore","29c4bbdb2ff97518a655d189cb94fdca1f8807380e93c27d260bd75a188a508d")
                    &&NightmareDiscovery.hasDigest("foxablazeultimate","90cab0f9274f804e2e6eafac15dd1521385d317a563a0583661e089d911e5472")
                    &&(!pair||NightmareDiscovery.hasDigest("trnightmare","46b7164fdbbc01e3261d85f8fd967133ae0f9ac3aa4bb1e479c797ae85db0fd0")
                      &&NightmareDiscovery.hasDigest("nightmareutils","1355bcb85cf7d74994910ab507ead0f87e97975f4146bd0231f06b1cef743b85")
                      &&NightmareDiscovery.hasDigest("textanimator","fee59166ca0328d3acf9548beaa123ca096cbebbe88c0a50251cfa86ac18d7b0"));
            }catch(java.io.IOException|java.security.GeneralSecurityException|RuntimeException e){return false;}
        }
    }
    static AciApi.Adapter adapter(ManasSkillInstance s){
        if (Settings.elementalForms && s.getSkill() instanceof ElementalHook && ElementalForms.element(s)!=null) return FORM_INPUT;
        if (FORTUNA.id().equals(s.getSkillId())) return (Stack.READY || VerifiedLanes.foxPack()) && exact(FORTUNA,s) ? PROFILE : null;
        return Settings.foxExcitation && VELGRYND.id().equals(s.getSkillId()) && (Stack.READY || VerifiedLanes.foxPack())
            && s.getSkill() instanceof ExcitationHook && exact(VELGRYND,s)
            && VELGRYND.effect().get()!=null ? EXCITATION : null;
    }
    static boolean excitationAdapter(AciApi.Adapter p){return p==EXCITATION;}
    static boolean tracked(AciApi.Adapter p){return p==PROFILE || p==EXCITATION || p==FORM_INPUT;}
    static boolean exact(Mode m,ManasSkillInstance s){
        if(m==FORM)return s!=null&&s.getSkill() instanceof ElementalHook&&ElementalForms.element(s)!=null;
        return s!=null&&m.id().equals(s.getSkillId())&&s.getSkill() instanceof Skill skill
            &&skill.getClass().getName().equals(m.type())&&s.getModes()==m.modeCount()
            &&m.nativeMode().equals(skill.getModeId(s,m.mode()));
    }
    private static double cost(Mode mode,Mob a,ManasSkillInstance s){return ((TensuraSkill)s.getSkill()).getMagiculeCost(a,s,mode.mode());}
    private static double mp(LivingEntity a){return TensuraStorages.getExistenceFrom(a).getMagicule();}
    private static boolean valid(Mode mode,Mob a,LivingEntity foe,ManasSkillInstance s,boolean paid){
        if(!Settings.enabled||!exact(mode,s))return false;
        if(mode==FORM){
            if(!ElementalForms.eligible(a,foe,s))return false;
        }else if(!Stack.READY&&!VerifiedLanes.foxFighter(a,s))return false;
        if (mode == VELGRYND) {
            if (!VerifiedLanes.excitation(a,s) || !ExcitationConfig.supported()) return false;
        } else if (mode!=FORM && (!(mode.enabled().getAsBoolean() || VerifiedLanes.fortuna(a,s,mode.mode()))
                || (a.getClass()!=LizardmanEntity.class && a.getClass()!=Zombie.class && !VerifiedLanes.frontlineCoat(a,s)))) return false;
        if(!Combat.ordinaryMovementMob(a)||a.isPassenger()
            ||a.getPersistentData().getBoolean("ego_body")||StockCastOwnership.blocksAci(a)||foe==null||!(foe instanceof Mob)
            ||!Combat.stillTargets(a,foe)||a.distanceToSqr(foe)>144||!NativeOwnership.singleOwnerLane(a,foe,Combat.owner(a))
            ||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()||w.getEntity(a.getUUID())!=a
            ||s.isToggled()||s.shouldRemove()||(!(mode==FORM&&paid)&&(s.onCoolDown(mode.mode())||!s.canActivateSkill(a,mode.mode())))||!s.canInteractSkill(a))return false;
        double cost=cost(mode,a,s);
        return Double.isFinite(cost)&&cost>0&&cost<=(mode==FORM?1_000_000:10_000)&&((TensuraSkill)s.getSkill()).getAuraCost(a,s,mode.mode())==0;
    }
    private static boolean eligible(Mode mode,Mob a,LivingEntity foe,ManasSkillInstance s){
        return valid(mode,a,foe,s,false)&&!a.hasEffect(mode.effect().get())&&mp(a)>=cost(mode,a,s);
    }
    static boolean press(Mob a,LivingEntity foe,ManasSkillInstance s,int key,BooleanSupplier original){
        var mode = ElementalForms.element(s)!=null?FORM:VELGRYND.id().equals(s.getSkillId()) ? VELGRYND : FORTUNA;
        if(ACTIVE.get()!=null||!eligible(mode,a,foe,s)||!Combat.authorizesSelfEffectPress(a,foe,s,key,mode.mode()))return false;
        var c=new Scope(mode,a,foe,s,key);ACTIVE.set(c);
        try{boolean dispatched=original.getAsBoolean();return dispatched&&c.installed;}
        finally{ACTIVE.remove();}
    }
    private static Scope scope(LivingEntity a){var c=ACTIVE.get();return c!=null&&c.actor==a?c:null;}
    public static boolean scoped(LivingEntity a){return scope(a)!=null;}
    private static boolean match(Scope c,ManasSkillInstance s,int key,int mode){return c.skill==s&&c.key==key&&c.mode.mode()==mode;}
    private static boolean authority(Scope c){
        return valid(c.mode,c.actor,c.enemy,c.skill,c.paid)&&cost(c.mode,c.actor,c.skill)==c.cost
            &&Combat.authorizesSelfEffectPress(c.actor,c.enemy,c.skill,c.key,c.mode.mode());
    }
    public static boolean store(LivingEntity a,ManasSkillInstance s,int key,int mode,BooleanSupplier original){
        var c=scope(a);if(c==null)return original.getAsBoolean();
        if(c.storing||!match(c,s,key,mode))return false;
        c.storing=true;try{return original.getAsBoolean();}finally{c.storing=false;}
    }
    public static void dispatch(LivingEntity a,ManasSkillInstance s,int key,int mode,Runnable original){
        var c=scope(a);if(c==null){original.run();return;}
        if(!c.storing||c.dispatching||!match(c,s,key,mode)||!eligible(c.mode,c.actor,c.enemy,s)||!authority(c))return;
        c.dispatching=true;try{original.run();}finally{c.dispatching=false;}
    }
    public static boolean enter(LivingEntity a,ManasSkillInstance s,int key,int mode){
        var c=scope(a);if(c==null)return true;
        if(!c.dispatching||c.entered||!match(c,s,key,mode)||!authority(c)||a.hasEffect(c.mode.effect().get()))return false;
        c.entered=true;return true;
    }
    public static boolean debit(LivingEntity a,ManasSkillInstance s,int mode,BooleanSupplier original){
        var c=scope(a);if(c==null)return original.getAsBoolean();
        if(!c.entered||c.triedDebit||c.skill!=s||c.mode.mode()!=mode||!authority(c)||a.hasEffect(c.mode.effect().get())||mp(a)!=c.before)return true;
        c.triedDebit=true;
        boolean refused=original.getAsBoolean();
        c.paid=!refused&&Math.abs(c.before-mp(a)-c.cost)<.001;
        return !c.paid;
    }
    public static boolean install(LivingEntity a,MobEffectInstance effect,BooleanSupplier original){
        var c=scope(a);if(c==null)return original.getAsBoolean();
        if(!c.paid||c.triedInstall||!authority(c)||a.hasEffect(c.mode.effect().get())||!effect.is(c.mode.effect().get())
            ||effect.getDuration()<1||effect.getDuration()>(c.mode==FORM?7200:c.mode==VELGRYND?6000:3600)||effect.getAmplifier()!=0)return false;
        if(c.mode==FORM&&!ElementalForms.stamp(c.actor,c.enemy,c.skill,effect))return false;
        c.triedInstall=true;c.pending=effect;
        try{
            boolean installed=original.getAsBoolean();
            c.installed=installed&&a.getEffect(c.mode.effect().get())==effect;
            if(c.installed&&Settings.debug)System.getLogger("TensuraACI").log(System.Logger.Level.INFO,
                "ACI native self-effect applied "+c.mode.id()+" mode="+c.mode.mode()+" actor="+a.getUUID());
            return installed;
        }finally{c.pending=null;}
    }
    public static boolean allowWrite(LivingEntity a,MobEffectInstance effect,Entity source){
        var c=scope(a);
        return c==null||c.pending!=effect||(source==null&&!a.hasEffect(c.mode.effect().get())&&authority(c));
    }
    /** A native apply event can inspect whether it belongs to the exact live ACI transaction. */
    public static boolean applying(LivingEntity a,MobEffectInstance exact){var c=scope(a);return c!=null&&c.paid&&c.pending==exact;}
    private NativeSelfEffectPress(){}
}
