package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.skill.extra.MultilayerBarrierSkill;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Zombie;

/** Bare self-barrier activation only. Never removes, replaces or grants an ally barrier. */
final class MultilayerSelfCast {
    private static final ResourceLocation ID=ResourceLocation.parse("tensura:multilayer_barrier");
    private static final AciApi.Adapter INPUT=new StandardCast.Profile(AciApi.Role.BUFF,0,70,false,true,
        (a,i)->1,(a,i,r)->null,(a,t,i)->t==a&&candidate(a,i),t->null,true);
    static AciApi.Adapter adapter(ManasSkillInstance i){
        return Settings.enabled&&Settings.multilayerSelf&&Settings.verifiedDefaults&&!Settings.legacyNativeAdapters
            &&i!=null&&ID.equals(i.getSkillId())&&i.getSkill()!=null&&i.getSkill().getClass()==MultilayerBarrierSkill.class
            &&i.getModes()==1?INPUT:null;
    }
    static boolean routed(AciApi.Adapter a){return a==INPUT;}
    static boolean candidate(Mob a,ManasSkillInstance i){
        if(adapter(i)==null||a.getClass()!=Zombie.class||a.isShiftKeyDown())return false;
        var foe=AddonPressLanes.opponent(a,i);
        if(foe==null||a.distanceToSqr(foe)>64)return false;
        var x=a.getAttribute(TensuraAttributes.MULTILAYER_BARRIER);
        if(x==null||x.getBaseValue()!=0||x.getValue()!=0||!x.getModifiers().isEmpty())return false;
        var c=MultilayerBarrierSkill.CONFIG;
        double points=a.getMaxHealth()*c.pointMultiplier;
        return Double.isFinite(points)&&points>=1&&points<=128&&c.cooldown>=5&&c.cooldown<=120
            &&Double.isFinite(c.magiculeCost)&&c.magiculeCost>0&&c.magiculeCost<=100;
    }
    private MultilayerSelfCast(){}
}
