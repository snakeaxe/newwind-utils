package newwindutils.client.mixin;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.world.inventory.ContainerInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(AbstractContainerScreen.class)
public abstract class AuctionSelectionMixin {
    // The mouse-event overload has different arguments; never select both by name alone.
    @Inject(method="slotClicked(Lnet/minecraft/client/gui/components/inventory/SlotWidget;IILnet/minecraft/world/inventory/ContainerInput;)V",at=@At("HEAD"))
    private void newwindutils$selectAuction(SlotWidget widget,int index,int button,ContainerInput input,CallbackInfo ci){
        var client=net.minecraft.client.Minecraft.getInstance();var slot=widget==null?null:widget.slot();
        if(slot!=null && client.player!=null && slot.container!=client.player.getInventory())newwindutils.client.AuctionReminders.select((Screen)(Object)this,slot.getItem());
    }
}
