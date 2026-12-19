package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.skill.unique.EngorgerSkill;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.phys.AABB;

/** Charge-up only. The same native input can dash at amplifier one, which this lane never permits. */
final class EngorgerCharge {
    private static final ResourceLocation ID=ResourceLocation.parse("tensura:engorger");
    private static final ResourceLocation EFFECT=ResourceLocation.parse("tensura:engorgement");
    private static final AciApi.Adapter INPUT=new StandardCast.Profile(AciApi.Role.BUFF,0,69,false,true,
        (a,i)->1,(a,i,r)->null,(a,t,i)->t==a&&candidate(a,i),t->null,true);
    static AciApi.Adapter adapter(ManasSkillInstance i){
        return Settings.enabled&&Settings.engorgerCharge&&Settings.verifiedDefaults&&!Settings.legacyNativeAdapters
            &&i!=null&&ID.equals(i.getSkillId())&&i.getSkill()!=null&&i.getSkill().getClass()==EngorgerSkill.class
            &&i.getModes()==1?INPUT:null;
    }
    static boolean routed(AciApi.Adapter a){return a==INPUT;}
    static boolean candidate(Mob a,ManasSkillInstance i){
        if(adapter(i)==null||a.getClass()!=Zombie.class||!a.onGround()||a.isInWaterOrBubble()
                ||a.isShiftKeyDown())return false;
        var foe=AddonPressLanes.opponent(a,i,true);
        if(foe==null||a.distanceToSqr(foe)>64)return false;
        var effect=a.getEffect(TensuraMobEffects.getReference(TensuraMobEffects.ENGORGEMENT));
        if(effect==null||effect.getAmplifier()!=0||effect.getDuration()<=0)return false;
        var scale=a.getAttribute(Attributes.SCALE);
        var modifier=scale==null?null:scale.getModifier(EFFECT);
        if(modifier==null)return false;
        double m=modifier.amount(),cost=((EngorgerSkill)i.getSkill()).getMagiculeCost(a,i,0);
        if(!Double.isFinite(m)||m<0||m>1||!Double.isFinite(cost)||cost<=0)return false;
        // Native ADD_MULTIPLIED_TOTAL upgrades this contribution from m to 2*m.
        double factor=(1+2*m)/(1+m);
        var box=a.getBoundingBox();
        double half=box.getXsize()*factor/2;
        var grown=new AABB(a.getX()-half,box.minY,a.getZ()-half,a.getX()+half,
                           box.minY+box.getYsize()*factor,a.getZ()+half);
        return a.level().getWorldBorder().isWithinBounds(grown)&&a.level().noCollision(a,grown);
    }
    private EngorgerCharge(){}
}
