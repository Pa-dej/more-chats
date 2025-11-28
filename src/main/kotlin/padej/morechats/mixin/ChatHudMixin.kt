package padej.morechats.mixin

import net.minecraft.client.MinecraftClient
import net.minecraft.client.gui.DrawContext
import net.minecraft.client.gui.hud.ChatHud
import net.minecraft.client.gui.hud.MessageIndicator
import net.minecraft.client.gui.screen.ChatScreen
import net.minecraft.network.message.MessageSignatureData
import net.minecraft.text.Text
import org.spongepowered.asm.mixin.Final
import org.spongepowered.asm.mixin.Mixin
import org.spongepowered.asm.mixin.Shadow
import org.spongepowered.asm.mixin.injection.At
import org.spongepowered.asm.mixin.injection.Inject
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo
import padej.morechats.chat.WindowManager.onChatMessage
import padej.morechats.chat.WindowManager.render

@Mixin(ChatHud::class)
abstract class ChatHudMixin {
    @Shadow
    @Final
    private val client: MinecraftClient? = null

    @Inject(
        method = ["addMessage(Lnet/minecraft/text/Text;Lnet/minecraft/network/message/MessageSignatureData;Lnet/minecraft/client/gui/hud/MessageIndicator;)V"],
        at = [At("HEAD")]
    )
    private fun onAddMessage(
        message: Text,
        signatureData: MessageSignatureData?,
        indicator: MessageIndicator?,
        ci: CallbackInfo?
    ) {
        onChatMessage(message)
    }

    @Inject(method = ["render"], at = [At("HEAD")], cancellable = true)
    private fun onRender(
        context: DrawContext,
        currentTick: Int,
        mouseX: Int,
        mouseY: Int,
        focused: Boolean,
        ci: CallbackInfo
    ) {
        // Check if chat screen is open (edit mode)
        val isEditMode = client!!.currentScreen is ChatScreen

        // Render our custom windows instead of vanilla chat
        render(context, mouseX, mouseY, isEditMode)
        ci.cancel()
    }
}
