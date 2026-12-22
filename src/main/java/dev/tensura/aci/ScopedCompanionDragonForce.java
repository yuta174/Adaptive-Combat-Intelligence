package dev.tensura.aci;

import com.github.hvnbael.trnightmare.config.ability.magic.NightmareShadowDragonMagicConfig;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmareWhiteDragonMagicConfig;
import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.manascore.skill.impl.SkillStorage;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.EnergyHelper;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Zombie;

/** A true native Force toggle for one already committed, synchronous school impact. */
public final class ScopedCompanionDragonForce {
    public interface Woven {}
    private enum Form {
        WHITE("light.dragon.White","white_dragon_force","white_dragon_roar",360F),
        SHADOW("shadow.dragon.Shadow","shadow_dragon_force","shadow_dragon_wing_attack",75F);
        final String type;final ResourceLocation force,impact;final float maxRaw;
        Form(String type,String force,String impact,float maxRaw){
            this.type="com.github.hvnbael.trnightmare.ability.magic."+type+"DragonForceMagic";
            this.force=ResourceLocation.parse("trnightmare:"+force);this.impact=ResourceLocation.parse("trnightmare:"+impact);this.maxRaw=maxRaw;
        }
    }
    private static final ThreadLocal<Frame> CURRENT=new ThreadLocal<>();
    private static final Map<Mob,Long> NEXT=new WeakHashMap<>();
    private static final double FEE=30000D;
    private static final float FACTOR=1.4F;
    private static final class Frame {
        final Form form;final Mob a,t;final ManasSkillInstance i,companion;final ServerLevel w;
        final SkillStorage book;final BooleanSupplier authority;final Object cast;
        boolean expectsOn,on,expectsOff,foreign,attempted,paid,power,read,writing,damageBound,split;
        DamageSource direct,first,second;
        Frame(Form form,Mob a,Mob t,ManasSkillInstance i,ManasSkillInstance companion,
              ServerLevel w,SkillStorage book,Object cast,BooleanSupplier authority){
            this.form=form;this.a=a;this.t=t;this.i=i;this.companion=companion;this.w=w;this.book=book;this.cast=cast;this.authority=authority;
        }
        boolean ownSkill(){return SkillAPI.getSkillsFrom(a)==book&&book.getSkill(form.force).orElse(null)==i;}
        boolean book(){return ownSkill()&&book.getSkill(form.impact).orElse(null)==companion&&known(i)&&known(companion);}
        boolean live(){
            return authority.getAsBoolean()&&a.isAlive()&&t.isAlive()&&a.level()==w&&t.level()==w&&w.getServer().isSameThread()
                &&w.getEntity(a.getUUID())==a&&w.getEntity(t.getUUID())==t&&a.getTarget()==t&&t.getTarget()==a
                &&NativeOwnership.confirmedUnowned(a)&&NativeOwnership.confirmedUnowned(t)&&!a.isPassenger()&&!a.isVehicle()
                &&!t.isPassenger()&&!t.isVehicle()&&!t.isInvulnerable()&&!a.isAlliedTo(t)&&!t.isAlliedTo(a)&&book()&&!foreign;
        }
        boolean active(){return on&&!expectsOff&&i.isToggled()&&paid&&live()&&defaults(form);}
    }
    private static boolean known(ManasSkillInstance i){
        return i!=null&&!i.isTemporarySkill()&&!i.isSubInstance()&&!i.shouldRemove()&&Double.isFinite(i.getMastery())&&i.getMastery()>=0D;
    }
    private static boolean defaults(Form f){
        if(f==Form.WHITE){
            var root=ConfigRegistry.getConfig(NightmareWhiteDragonMagicConfig.class);
            if(root==null||root.WhiteDragonForce==null)return false;var c=root.WhiteDragonForce;
            return c.activationCost==FEE&&c.magiculePerSecond==250D&&c.damageMultiplier==FACTOR;
        }
        var root=ConfigRegistry.getConfig(NightmareShadowDragonMagicConfig.class);
        if(root==null||root.ShadowDragonForce==null)return false;var c=root.ShadowDragonForce;
        return c.activationCost==FEE&&c.magiculePerSecond==250D&&c.damageMultiplier==FACTOR;
    }
    private static boolean funds(Mob a){
        var ep=TensuraStorages.getExistenceFrom(a);
        var max=EnergyHelper.getMaxMagicule(a);
        return ep!=null&&Double.isFinite(ep.getMagicule())&&Double.isFinite(ep.getAura())&&Double.isFinite(max)&&max>0D
            &&ep.getMagicule()>=FEE+Math.max(1D,.1D*max);
    }
    static boolean contact(Mob a,Mob t,ManasSkillInstance companion,Object cast,boolean white,
                           BooleanSupplier authority,BooleanSupplier stock){
        if(!Settings.scopedCompanionDragonForce||CURRENT.get()!=null||!VerifiedLanes.pinnedCore()
            ||!(a.level() instanceof ServerLevel w)||a.getClass()!=GoblinEntity.class||t.getClass()!=Zombie.class
            ||a.tickCount%20==0||w.getGameTime()<NEXT.getOrDefault(a,0L)||w.getNearestPlayer(a,64)!=null
            ||w.getNearestPlayer(t,64)!=null||!authority.getAsBoolean())return stock.getAsBoolean();
        var form=white?Form.WHITE:Form.SHADOW;
        if(!known(companion)||!form.impact.equals(companion.getSkillId())||!defaults(form))return stock.getAsBoolean();
        var book=SkillAPI.getSkillsFrom(a);var i=book==null?null:book.getSkill(form.force).orElse(null);
        if(!known(i)||!form.type.equals(i.getSkill().getClass().getName())||!(i.getSkill() instanceof Woven)||i.getModes()!=1
            ||i.isToggled()||i.isMastered(a)||i.onCoolDown(0)||!i.canBeToggled(a)||!i.canInteractSkill(a)
            ||!i.canActivateSkill(a,0)||!funds(a))return stock.getAsBoolean();
        var f=new Frame(form,a,t,i,companion,w,book,cast,authority);
        CURRENT.set(f);
        try {
            boolean opened=ExtraToggles.change(a,book,i,true,()->{
                if(f.foreign||i.isToggled()||!f.live()||!funds(a)||!defaults(form))return false;
                f.expectsOn=true;return true;
            })&&f.active();
            if(opened){
                f.writing=true;
                try{return stock.getAsBoolean();}finally{f.writing=false;}
            }
        } finally{
            try {
                if(f.on&&!f.foreign&&i.isToggled()&&f.ownSkill()){
                    f.expectsOff=true;
                    i.setToggled(false);
                    if(!f.foreign&&!i.isToggled())i.onToggleOff(a);
                    book.checkAndMarkDirty(i);
                }
            } finally {
                if(f.attempted)NEXT.put(a,w.getGameTime()+240L);
                CURRENT.remove();
            }
        }
        return f.authority.getAsBoolean()&&!f.foreign&&stock.getAsBoolean();
    }
    public static void setter(ManasSkillInstance i,boolean on){
        var f=CURRENT.get();if(f==null||f.i!=i)return;
        if(on&&f.expectsOn&&!f.on&&!f.foreign){f.expectsOn=false;f.on=true;return;}
        if(!on&&f.on&&f.expectsOff&&!f.foreign){f.expectsOff=false;f.on=false;return;}
        if(!on&&f.on&&f.attempted&&!f.paid&&!f.foreign){f.on=false;return;} // provider's real rejected-payment path
        f.foreign=true;
    }
    public static boolean bill(LivingEntity a,ManasSkillInstance i,double aura,double mp,BooleanSupplier stock){
        var f=CURRENT.get();if(f==null||f.a!=a||f.i!=i||f.foreign)return stock.getAsBoolean();
        if(!f.on||!i.isToggled()||f.attempted||f.expectsOff||!f.live()||!defaults(f.form)||aura!=0D||mp!=FEE||!funds(f.a))return true;
        f.attempted=true;
        var ep=TensuraStorages.getExistenceFrom(a);double before=ep.getMagicule(),oldAura=ep.getAura();
        if(stock.getAsBoolean())return true;
        f.paid=f.live()&&TensuraStorages.getExistenceFrom(a)==ep&&Double.isFinite(ep.getMagicule())
            &&Math.abs(before-ep.getMagicule()-FEE)<=1.e-6&&ep.getAura()==oldAura;
        return !f.paid;
    }
    public static boolean serialized(ManasSkillInstance i,String key,boolean nativeValue){
        var f=CURRENT.get();
        return nativeValue&&(f==null||f.i!=i||!f.on||f.foreign||!"Toggled".equals(key));
    }
    public static boolean nativeTick(LivingEntity a,ManasSkillInstance i){
        var f=CURRENT.get();return f==null||f.a!=a||f.i!=i||f.foreign;
    }
    public static boolean trackNative(LivingEntity a){
        var f=CURRENT.get();return f==null||f.a!=a||f.foreign;
    }
    public static boolean forceNative(LivingEntity a,boolean white,BooleanSupplier stock){
        var f=CURRENT.get();
        if(f==null||f.a!=a||f.foreign||f.form!=(white?Form.WHITE:Form.SHADOW))return stock.getAsBoolean();
        return f.power&&f.writing&&f.active()&&stock.getAsBoolean();
    }
    public static float power(LivingEntity a,LivingEntity t,ManasSkillInstance i,Object cast,boolean white,Supplier<Float> stock){
        var f=CURRENT.get();if(f==null||f.foreign||f.a!=a||f.form!=(white?Form.WHITE:Form.SHADOW)
            ||!f.writing||f.power||f.read||f.cast!=cast||f.companion!=i||f.t!=t||!f.active())return stock.get();
        f.power=true;
        try{float value=stock.get();f.read=value==FACTOR;return value;}
        finally{f.power=false;}
    }
    private static boolean source(Frame f,DamageSource d){
        if(d==null||d.getEntity()!=f.a||d.getDirectEntity()!=f.a)return false;
        return d instanceof io.github.manasmods.tensura.damage.TensuraDamageSource typed
            &&typed.tensura$getAbilityInstance()==f.companion&&typed.tensura$getAbilityMode()==0;
    }
    public static boolean damageCall(LivingEntity a,Entity t,ManasSkillInstance i,boolean white,BooleanSupplier stock){
        var f=CURRENT.get();
        if(f==null||f.foreign||!f.writing||f.damageBound||f.a!=a||f.companion!=i||f.form!=(white?Form.WHITE:Form.SHADOW))
            return stock.getAsBoolean();
        if(!f.read||!f.active()||f.t!=t)return false;
        f.damageBound=true;try{return stock.getAsBoolean();}finally{f.damageBound=false;}
    }
    public static boolean split(Entity t,DamageSource a,float x,DamageSource b,float y,BooleanSupplier stock){
        var f=CURRENT.get();
        if(f==null||!f.damageBound||f.split||f.direct!=null)return stock.getAsBoolean();
        if(t!=f.t||!source(f,a)||!source(f,b)||!f.active()||!Float.isFinite(x)||!Float.isFinite(y)||x<=0F||y<=0F||x+y>f.form.maxRaw*FACTOR+.001F)return false;
        f.split=true;f.first=a;f.second=b;
        try{return stock.getAsBoolean();}finally{f.first=f.second=null;f.split=false;}
    }
    public static boolean direct(Entity t,DamageSource a,float amount,BooleanSupplier stock){
        var f=CURRENT.get();
        if(f==null||!f.damageBound||f.split||f.direct!=null)return stock.getAsBoolean();
        if(t!=f.t||!source(f,a)||!f.active()||!Float.isFinite(amount)||amount<=0F||amount>f.form.maxRaw*FACTOR+.001F)return false;
        f.direct=a;try{return stock.getAsBoolean();}finally{f.direct=null;}
    }
    public static boolean late(Entity t,DamageSource source){
        var f=CURRENT.get();
        return f==null||source!=f.first&&source!=f.second&&source!=f.direct||t==f.t&&f.active();
    }
    private ScopedCompanionDragonForce(){}
}
