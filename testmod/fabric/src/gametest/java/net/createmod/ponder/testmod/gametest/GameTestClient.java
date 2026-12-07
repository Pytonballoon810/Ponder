package net.createmod.ponder.testmod.gametest;

import net.fabricmc.api.ClientModInitializer;

/// Test client only: registers the nested test config used by {@link PonderClientTest}.
public final class GameTestClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		GameTestConfig.register();
	}
}
