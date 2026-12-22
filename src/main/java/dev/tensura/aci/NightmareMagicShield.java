package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.magic.Magic;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Zombie;

/** Delegates held input and release. Only the native damage hook decides what to absorb and what to pay. */
final class NightmareMagicShield {
    private static final ResourceLocation ID=ResourceLocation.parse("trnightmare:magic_shield");
    private static final String TYPE="com.github.hvnbael.trnightmare.ability.magic.misc.MagicShieldMagic";
    private static final AciApi.Adapter INPUT=new StandardCast.Profile(AciApi.Role.BUFF,0,68,false,true,
        (a,i)->1,(a,i,r)->null,(a,t,i)->t==a&&candidate(a,i),t->null);
    static AciApi.Adapter adapter(ManasSkillInstance i){
        return Settings.enabled&&Settings.nightmareMagicShield&&Settings.verifiedDefaults&&!Settings.legacyNativeAdapters
            &&i!=null&&ID.equals(i.getSkillId())&&i.getSkill() instanceof Magic m&&TYPE.equals(m.getClass().getName())
            &&i.getModes()==1&&NightmaresSupport.matched()?INPUT:null;
    }
    static boolean routed(AciApi.Adapter a){return a==INPUT;}
    static boolean candidate(Mob a,ManasSkillInstance i){
        if(adapter(i)==null||a.getClass()!=Zombie.class)return false;
        var t=AddonPressLanes.opponent(a,i);
        if(t==null||a.distanceToSqr(t)>64)return false;
        var tag=i.getTag();
        if(tag!=null&&tag.contains("MagicShieldTicks")&&(!tag.contains("MagicShieldTicks",Tag.TAG_INT)||tag.getInt("MagicShieldTicks")!=0))return false;
        var barrier=a.getAttribute(TensuraAttributes.MULTILAYER_BARRIER);
        if(barrier==null||barrier.getValue()!=0||!barrier.getModifiers().isEmpty())return false;
        var x=TensuraStorages.getExistenceFrom(a);
        int time=((Magic)i.getSkill()).getCastingTime(i,a);
        return time>=0&&time<=120&&x!=null&&Double.isFinite(x.getMagicule())&&x.getMagicule()>=3;
    }
    private NightmareMagicShield(){}
}
