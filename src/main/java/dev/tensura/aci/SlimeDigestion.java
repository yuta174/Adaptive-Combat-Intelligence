package dev.tensura.aci;
import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.ability.skill.intrinsic.AbsorbDissolveSkill;
import io.github.manasmods.tensura.config.ability.skill.IntrinsicSkillConfig;
import io.github.manasmods.tensura.entity.monster.*;
import io.github.manasmods.tensura.registry.data.TensuraCustomData;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.storage.effect.EffectStorage;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.item.*;
import java.util.function.BooleanSupplier;

/** Only the native skill may consume the actual, plain food in this unowned slime's hand. */
public final class SlimeDigestion {
    static final ResourceLocation ID=ResourceLocation.parse("tensura:absorb_and_dissolve");
    static final AciApi.Adapter INPUT=new StandardCast.Profile(AciApi.Role.HEAL,0,73,false,true,
            (a,i)->1,(a,i,r)->null,(a,t,i)->a==t&&candidate(a,i),t->null,true);
    private static final class Claim{
        final Mob actor; final ManasSkillInstance skill; final ItemStack hand; final int slot; boolean admitted;
        Claim(Mob a,ManasSkillInstance i,int k){actor=a;skill=i;slot=k;hand=SlimeForage.selected(a);}
    }
    private static final ThreadLocal<Claim> CLAIM=new ThreadLocal<>();
    public static boolean scoped(LivingEntity a){var c=CLAIM.get();return c!=null&&c.actor==a&&c.admitted;}
    static boolean matches(ManasSkillInstance i){return Settings.enabled&&(Settings.slimeDigestion||Settings.slimeForage)&&Settings.verifiedDefaults&&!Settings.legacyNativeAdapters
            &&i!=null&&ID.equals(i.getSkillId())&&i.getSkill().getClass()==AbsorbDissolveSkill.class&&i.getModes()==1;}
    static boolean candidate(Mob a,ManasSkillInstance i){
        if(!matches(i)||(a.getClass()!=SlimeEntity.class&&a.getClass()!=MetalSlimeEntity.class&&a.getClass()!=Slime.class)
                ||a.isBaby()||a.isPassenger()||a.isVehicle()||a.isSleeping()||a.isUsingItem()||a.isShiftKeyDown()
                ||a.isNoAi()||!a.isAlive()||Combat.owner(a)!=null||StockCastOwnership.blocksAci(a)
                ||!NativeOwnership.matched()||!OfflinePackProjectileProfile.matches()||i.isTemporarySkill()||i.shouldRemove()||i.isToggled()
                ||i.onCoolDown(0)||!(i.getMastery()>=0))return false;
        var hand=SlimeForage.selected(a);
        boolean forage=Settings.slimeForage&&NativeOwnership.confirmedUnowned(a)&&!Combat.operatorDisabled(a);
        if(hand.isEmpty()){if(!forage)return false;var drop=SlimeForage.find(a);if(drop==null)return false;hand=drop.getItem();}
        else if(!Settings.slimeDigestion&&!(forage&&SlimeForage.borrowed(a,hand)))return false;
        if(hand.isEmpty()||hand.getCount()!=1||!hand.getComponentsPatch().isEmpty())return false;
        double hp,mp;if(hand.is(Items.APPLE)){hp=2.4;mp=12;}else if(hand.is(Items.BREAD)){hp=6;mp=15;}
        else if(hand.is(Items.COOKED_BEEF)){hp=12.8;mp=24;}else return false;
        if(io.github.manasmods.tensura.ability.SkillUtils.shouldCancelHealing(a))return false;
        var usable=EffectStorage.getSeveranceMaxHealth(a);
        if(!(a.getHealth()>0&&a.getHealth()<a.getMaxHealth()*.75&&usable-a.getHealth()>=hp))return false;
        var food=hand.get(DataComponents.FOOD);if(food==null||!food.effects().isEmpty()||hand.has(DataComponents.POTION_CONTENTS))return false;
        var storage=SkillAPI.getSkillsFrom(a);var exist=TensuraStorages.getExistenceFrom(a);
        if(storage==null||storage.getSkill(ID).orElse(null)!=i||exist==null||exist.getPermanentOwner()!=null||exist.getTemporaryOwner()!=null)return false;
        var cfg=ConfigRegistry.getConfig(IntrinsicSkillConfig.class).AbsorbDissolve;var sk=(AbsorbDissolveSkill)i.getSkill();
        if(cfg.magiculeMultiplier!=1||cfg.healthMultiplier!=1||sk.getMagiculeCost(a,i,0)!=0||sk.getAuraCost(a,i,0)!=0)return false;
        var item=BuiltInRegistries.ITEM.getKey(hand.getItem());var reg=a.level().registryAccess().registry(TensuraCustomData.ITEM_DISSOLVING);
        if(reg.isEmpty())return false;
        var rows=reg.get().stream().filter(r->item.equals(r.item())).limit(2).toList();
        return rows.size()==1&&Math.abs(rows.getFirst().health()-hp)<.00001&&rows.getFirst().magicule()==mp
                &&rows.getFirst().aura()==0&&rows.getFirst().spiritualHealth()==0;
    }
    static boolean press(Mob a,ManasSkillInstance i,int k,BooleanSupplier run){
        if(CLAIM.get()!=null||!candidate(a,i))return false;
        if(a.getMainHandItem().isEmpty())return SlimeForage.feed(a,()->consume(a,i,k,run));
        return consume(a,i,k,run);
    }
    private static boolean consume(Mob a,ManasSkillInstance i,int k,BooleanSupplier run){
        if(!candidate(a,i))return false;
        var c=new Claim(a,i,k);CLAIM.set(c);
        try{return run.getAsBoolean()&&c.admitted&&c.hand.isEmpty();}
        finally{CLAIM.remove();}
    }
    public static ItemStack nativeFood(LivingEntity actor){return SlimeForage.nativeItem(actor);}
    public static boolean admit(LivingEntity a,ManasSkillInstance i,int key,int mode){
        var c=CLAIM.get();if(c==null||c.actor!=a)return true;
        if(c.admitted||i!=c.skill||key!=c.slot||mode!=0||SlimeForage.selected(c.actor)!=c.hand||!candidate(c.actor,i))return false;
        c.admitted=true;return true;
    }
    private SlimeDigestion(){}
}
