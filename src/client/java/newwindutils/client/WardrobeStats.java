package newwindutils.client;

import java.util.*;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemAttributeModifiers;

/** Read the preview gear's real components; do not borrow live-player buffs. */
public final class WardrobeStats {
    public record Defense(double armor,double toughness,double knockback){}
    private WardrobeStats(){}
    public static double evaluate(Collection<AttributeModifier> modifiers){
        double added=0,baseMultiplier=0,total=1;
        for(var m:modifiers)switch(m.operation()){
            case ADD_VALUE->added+=m.amount();
            case ADD_MULTIPLIED_BASE->baseMultiplier+=m.amount();
            case ADD_MULTIPLIED_TOTAL->total*=1+m.amount();
        }
        return Math.max(0,(added+added*baseMultiplier)*total);
    }
    private static double value(Map<EquipmentSlot,ItemStack> gear,Holder<Attribute> attribute){
        Map<Identifier,AttributeModifier> values=new LinkedHashMap<>();
        gear.forEach((slot,item)->item.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS,ItemAttributeModifiers.EMPTY).forEach(slot,(a,m)->{if(a.equals(attribute))values.put(m.id(),m);}));
        return attribute.value().sanitizeValue(evaluate(values.values()));
    }
    public static Defense defense(Map<EquipmentSlot,ItemStack> gear){return new Defense(value(gear,Attributes.ARMOR),value(gear,Attributes.ARMOR_TOUGHNESS),value(gear,Attributes.KNOCKBACK_RESISTANCE));}
    public static int heartIcons(double hp){return Math.max(1,(int)Math.ceil(hp/2));}
}
