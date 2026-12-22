package dev.tensura.aci;

public final class AspectualProjectilesTest {
    private static int checks;
    private static void expect(int expected,String id,String type,int modes,String alternate) {
        if(ProjectileSpells.aspectualShape(id,type,modes,alternate)!=expected)
            throw new AssertionError(id+" "+type+" "+modes+" "+alternate);
        checks++;
    }
    public static void main(String[] args) {
        String p="io.github.manasmods.tensura.ability.magic.aspectual.";
        String fire="tensura:fire_aspectual",water="tensura:water_cutter_aspectual";
        String a=p+"fire.FireMagic",b=p+"water.WaterCutterMagic";
        expect(1,fire,a,1,null);
        expect(2,water,b,2,"water_cutter.repeat");
        expect(0,fire,b,1,null);
        expect(0,water,a,2,"water_cutter.repeat");
        expect(0,fire,a,2,"other");
        expect(0,water,b,1,null);
        expect(0,water,b,2,null);
        expect(0,water,b,2,"water_cutter.other");
        expect(0,"tensura:fire_bolt",a,1,null);
        expect(0,"tensura:water_cutter",b,2,"water_cutter.repeat");
        expect(0,"addon:fire_aspectual",a,1,null);
        expect(0,water,b+"Subclass",2,"water_cutter.repeat");
        System.out.println("Aspectual native projectile identity checks: "+checks);
    }
}
