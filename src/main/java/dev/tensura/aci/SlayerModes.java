package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.manascore.skill.impl.SkillStorage;
import io.github.manasmods.tensura.ability.magic.Magic;
import io.github.manasmods.tensura.storage.TensuraStorages;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.LivingEntity;
import java.lang.reflect.Method;
import static dev.tensura.aci.SlayerArms.*;

/** Charge a matching native school mode only for the lifetime of an accepted Arms or paired cone chant. */
final class SlayerModes {
    private static final String KEY="tensura_aci_arms_mode", STAMP="tensura_aci_arms_actor";
    private record Api(Method element,Method mode,Method location,Method config,Method cost){
        static final Api API=bind();
        static Api bind(){
            try{
                var base=type(PREFIX+"ArcaneSlayerMagicBase");
                var art=type(PREFIX+"SlayerArts");
                var element=base.getMethod("element");
                var school=element.getReturnType();
                return new Api(element,art.getMethod("modeSpell",school),type(PREFIX+"ArcaneSpell").getMethod("location"),
                    art.getMethod("cfg"),type(ROOT+"feature.dragonslayer.ArcaneSlayerProgression")
                    .getMethod("magiculeCost",LivingEntity.class,school,double.class));
            }catch(ReflectiveOperationException|RuntimeException|LinkageError e){return null;}
        }
    }
    private static boolean breath(ManasSkillInstance spell){
        if(!Settings.pairedBreathModes || !Settings.slayerChannels)return false;
        var id=spell.getSkillId();
        return id!=null && id.getNamespace().equals("trnightmare")
            && (id.getPath().equals("fire_god_bellow") || id.getPath().equals("ice_devil_rage"));
    }
    static boolean paired(AciApi.Adapter input,ManasSkillInstance spell){
        return Settings.pairedGravityModes && input==SlayerGravityCones.INPUT
            || breath(spell) && input==SlayerChannels.INPUT;
    }
    private static boolean coneReady(Mob a,ManasSkillInstance spell,ManasSkillInstance mode){
        if(!breath(spell))return Settings.pairedGravityModes && SlayerGravityCones.candidate(a,spell);
        boolean fire=spell.getSkillId().getPath().equals("fire_god_bellow");
        String expected=fire?"trnightmare:fire_god_divine_aura":"trnightmare:devil_slayer_mode";
        if(!expected.equals(mode.getSkillId().toString()) || spell.onCoolDown(0) || !spell.canActivateSkill(a,0)
            || !spell.canInteractSkill(a) || spell.isMastered(a) || a.level().getNearestPlayer(a,32)!=null
            || !SlayerChannels.candidate(a,spell))return false;
        var magic=(Magic)spell.getSkill();
        return magic.getMagiculeCost(a,spell,0)==(fire?14000:13000) && magic.getCastingTime(spell,a)==12
            && magic.getAuraCost(a,spell,0)==0;
    }
    private static boolean valid(Mob a,SkillStorage book,ManasSkillInstance arms,ManasSkillInstance mode,LivingEntity enemy,boolean paired){
        if(!(paired?(breath(arms)||Settings.pairedGravityModes):Settings.slayerModes) || enemy!=a.getTarget() || a.getPersistentData().contains(KEY)
            || book.getSkill(arms.getSkillId()).orElse(null)!=arms || !(paired?coneReady(a,arms,mode):SlayerArms.candidate(a,arms))
            || book.getSkill(mode.getSkillId()).orElse(null)!=mode || !VerifiedLanes.extendedActor(a,mode)
            || mode.getModes()!=1 || mode.onCoolDown(0) || !mode.canActivateSkill(a,0)
            || !mode.getSkill().getClass().getName().equals(PREFIX+"ArcaneSlayerToggleMagic"))return false;
        try{
            var api=Api.API;
            Object element=api.element.invoke(arms.getSkill());
            if(element!=api.element.invoke(mode.getSkill()))return false;
            String school=((Enum<?>)element).name();
            String section=school.endsWith("_GOD")?"DivineAura":school.endsWith("_DEVIL")?"DevilMode":
                school.endsWith("_DRAGON")?"DragonForce":null;
            if(section==null)return false;
            Object cfg=api.config.invoke(null);
            Object values=cfg.getClass().getField(section).get(cfg);
            var c=values.getClass();
            double start=(double)api.cost.invoke(null,a,element,c.getField("activationCost").getDouble(values));
            double sustain=(double)api.cost.invoke(null,a,element,c.getField("magiculePerSecond").getDouble(values));
            var spell=(Magic)arms.getSkill();
            double total=start+sustain*(2+Math.ceil(spell.getCastingTime(arms,a)/20.0))+spell.getMagiculeCost(a,arms,0);
            if(paired)total+=.1*a.getAttributeValue(io.github.manasmods.tensura.registry.attribute.TensuraAttributes.MAX_MAGICULE);
            return start>0 && sustain>=0 && c.getField("damageBonus").getDouble(values)>0
                && RecoveryBudget.affordable(total,TensuraStorages.getExistenceFrom(a).getMagicule());
        }catch(ReflectiveOperationException|RuntimeException|LinkageError e){return false;}
    }
    static void start(Mob a,SkillStorage book,ManasSkillInstance arms){
        start(a,book,arms,null);
    }
    static void start(Mob a,SkillStorage book,ManasSkillInstance arms,LivingEntity coneTarget){
        boolean paired=coneTarget!=null;
        if(!(paired?(breath(arms)||Settings.pairedGravityModes):Settings.slayerModes) || Api.API==null)return;
        try{
            var api=Api.API;
            Object spell=api.mode.invoke(null,api.element.invoke(arms.getSkill()));
            if(spell==null)return;
            var id=(ResourceLocation)api.location.invoke(spell);
            var mode=book.getSkill(id).orElse(null);
            var enemy=paired?coneTarget:a.getTarget();
            if(mode==null || !valid(a,book,arms,mode,enemy,paired))return;
            ExtraToggles.change(a,book,mode,true,()->{
                if(!valid(a,book,arms,mode,enemy,paired))return false;
                a.getPersistentData().putString(KEY,id.toString());
                mode.getOrCreateTag().putUUID(STAMP,a.getUUID());
                return true;
            });
        }catch(ReflectiveOperationException|LinkageError e){/* Optional school unavailable. */}
    }
    static boolean pending(Mob a){return a.getPersistentData().contains(KEY);}
    static void end(Mob a){
        if(!pending(a))return;
        var id=ResourceLocation.tryParse(a.getPersistentData().getString(KEY));
        var book=SkillAPI.getSkillsFrom(a);
        if(book==null)return;
        var mode=id==null?null:book.getSkill(id).orElse(null);
        if(mode!=null && mode.getSkill().getClass().getName().equals(PREFIX+"ArcaneSlayerToggleMagic")
            && mode.getTag()!=null && mode.getTag().hasUUID(STAMP) && a.getUUID().equals(mode.getTag().getUUID(STAMP))){
            if(mode.isToggled() && !ExtraToggles.change(a,book,mode,false,()->book.getSkill(id).orElse(null)==mode))return;
            mode.getOrCreateTag().remove(STAMP);
            book.checkAndMarkDirty(mode);
        }
        a.getPersistentData().remove(KEY);
    }
}
