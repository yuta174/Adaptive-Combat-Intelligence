package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import java.lang.reflect.Field;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Zombie;

/** The addon's taunt normally retargets every mob in a cube. Permit its native press only
 * when the current foe is the sole other living entity in that cube. Never replace a target. */
final class IsolatedTaunt {
    private static final ResourceLocation ID=ResourceLocation.parse("mysticism:clangorous_soul");
    private static final String TYPE="io.github.Memoires.mysticism.ability.skill.intrinsic.ClangorousSoulSkill";
    private static final AciApi.Adapter INPUT=new StandardCast.Profile(AciApi.Role.CONTROL,0,66,false,false,
        (a,i)->16,(a,i,r)->Combat.currentHostile(a),(a,t,i)->t==Combat.currentHostile(a)&&candidate(a,i),t->null,true);
    private record NativeConfig(Object data,Field radius,Field large,Field cooldown,Field masteredCooldown){}
    private static final class Pinned {static final NativeConfig CONFIG=read();}
    private static NativeConfig read(){
        try{
            if(!NightmareDiscovery.hasDigest("mysticism","61e98fe4666cb2baa35396dca7d4e1bb7e41069f2ddfc4af9799b2bb5eb442d3"))return null;
            var f=Class.forName(TYPE,false,IsolatedTaunt.class.getClassLoader()).getDeclaredField("CONFIG");
            if(!f.trySetAccessible())return null;
            var t=f.getType();
            return new NativeConfig(f.get(null),t.getField("tauntRadius"),t.getField("tauntRadiusMastered"),
                t.getField("cooldown"),t.getField("cooldownMastered"));
        }catch(ReflectiveOperationException|java.io.IOException|java.security.GeneralSecurityException|RuntimeException|LinkageError ex){return null;}
    }
    static AciApi.Adapter adapter(ManasSkillInstance i){
        if(!Settings.enabled||!Settings.isolatedTaunt||!Settings.verifiedDefaults||Settings.legacyNativeAdapters||i==null
            ||!ID.equals(i.getSkillId())||i.getSkill()==null||!TYPE.equals(i.getSkill().getClass().getName())||i.getModes()!=1)return null;
        return Pinned.CONFIG!=null?INPUT:null;
    }
    static boolean routed(AciApi.Adapter a){return a==INPUT;}
    static boolean candidate(Mob a,ManasSkillInstance i){
        if(adapter(i)==null||a.getClass()!=Zombie.class)return false;
        var t=AddonPressLanes.opponent(a,i);
        if(t==null||t instanceof net.minecraft.world.entity.NeutralMob||t.isAggressive()||t.getTarget()!=null||t.getLastHurtByMob()!=null||!t.canAttack(a)||t.isAlliedTo(a)||StockCastOwnership.blocksAci(t))return false;
        var c=Pinned.CONFIG;
        try{
            boolean m=i.isMastered(a);
            int r=(m?c.large:c.radius).getInt(c.data), cd=(m?c.masteredCooldown:c.cooldown).getInt(c.data);
            if(r<=0||r>16||cd<5||cd>120||a.distanceToSqr(t)>(double)r*r)return false;
            var nearby=a.level().getEntitiesOfClass(LivingEntity.class,a.getBoundingBox().inflate(r),e->e!=a&&e.isAlive());
            return nearby.size()==1&&nearby.get(0)==t;
        }catch(IllegalAccessException ex){return false;}
    }
    private IsolatedTaunt(){}
}
