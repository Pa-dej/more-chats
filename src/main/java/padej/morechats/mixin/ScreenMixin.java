package padej.morechats.mixin;

import net.minecraft.client.gui.Element;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.gui.screen.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import padej.morechats.chat.WindowManager;

@Mixin(Element.class)
public interface ScreenMixin {

    @Inject(method = "mouseDragged", at = @At("HEAD"), cancellable = true)
    default void morechats$onMouseDragged(double mouseX, double mouseY, int button, double deltaX, double deltaY, CallbackInfoReturnable<Boolean> cir) {
        if (((Object) this) instanceof ChatScreen) {
            if (WindowManager.INSTANCE.handleMouseDrag((int) mouseX, (int) mouseY)) {
                cir.setReturnValue(true);
            }
        }
    }

    @Inject(method = "mouseReleased", at = @At("HEAD"))
    default void morechats$onMouseReleased(double mouseX, double mouseY, int button, CallbackInfoReturnable<Boolean> cir) {
        if (((Object) this) instanceof ChatScreen) {
            WindowManager.INSTANCE.handleMouseRelease((int) mouseX, (int) mouseY, button);
        }
    }
}
