package padej.morechats.client

import net.fabricmc.api.ClientModInitializer
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback
import padej.morechats.command.MoreChatsCommand
import padej.morechats.config.Config

class Client : ClientModInitializer {

    override fun onInitializeClient() {
        // Load saved configuration
        Config.load()

        ClientCommandRegistrationCallback.EVENT.register { dispatcher, registryAccess ->
            MoreChatsCommand.register(dispatcher, registryAccess)
        }
    }
}
