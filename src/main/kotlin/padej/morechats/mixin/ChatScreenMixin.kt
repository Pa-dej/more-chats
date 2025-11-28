package padej.morechats.mixin

import net.minecraft.client.gui.DrawContext
import net.minecraft.client.gui.screen.ChatScreen
import net.minecraft.client.gui.screen.Screen
import net.minecraft.text.Text
import org.spongepowered.asm.mixin.Mixin
import org.spongepowered.asm.mixin.injection.At
import org.spongepowered.asm.mixin.injection.Inject
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable
import padej.morechats.chat.WindowManager.handleMouseClick
import padej.morechats.chat.WindowManager.handleMouseDrag
import padej.morechats.chat.WindowManager.handleMouseRelease
import padej.morechats.chat.WindowManager.handleScroll
import padej.morechats.chat.WindowManager.isAnyWindowDraggingOrResizing

@Mixin(ChatScreen::class)
abstract class ChatScreenMixin protected constructor(title: Text?) : Screen(title) {
    @Inject(method = ["render"], at = [At("HEAD")])
    private fun onRender(context: DrawContext?, mouseX: Int, mouseY: Int, delta: Float, ci: CallbackInfo?) {
        // Only handle dragging, rendering is done in ChatHud
        if (isAnyWindowDraggingOrResizing()) {
            handleMouseDrag(mouseX, mouseY)
        }
    }

    @Inject(method = ["mouseClicked"], at = [At("HEAD")], cancellable = true)
    private fun onMouseClicked(mouseX: Double, mouseY: Double, button: Int, cir: CallbackInfoReturnable<Boolean?>) {
        if (handleMouseClick(mouseX.toInt(), mouseY.toInt(), button, true)) {
            cir.setReturnValue(true)
        }
    }

    override fun mouseReleased(mouseX: Double, mouseY: Double, button: Int): Boolean {
        if (button == 0) {
            handleMouseRelease()
        }
        return super.mouseReleased(mouseX, mouseY, button)
    }

    @Inject(method = ["mouseScrolled"], at = [At("HEAD")], cancellable = true)
    private fun onMouseScrolled(
        mouseX: Double,
        mouseY: Double,
        horizontalAmount: Double,
        verticalAmount: Double,
        cir: CallbackInfoReturnable<Boolean?>
    ) {
        if (handleScroll(mouseX.toInt(), mouseY.toInt(), verticalAmount)) {
            cir.setReturnValue(true)
        }
    }
}
