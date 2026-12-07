package net.createmod.ponder.testmod.gametest;

import net.createmod.catnip.api.config.ConfigId;
import net.createmod.catnip.api.config.ConfigSide;
import net.createmod.catnip.api.config.CatnipConfigRegistry;
import net.createmod.catnip.api.config.definition.CatnipConfig;
import net.createmod.catnip.api.config.definition.ConfigValue;
import net.createmod.ponder.testmod.Testmod;

/// Test client only: a client config with two levels of sub-categories, so the client test can check that
/// the config search finds values in sub-categories (1.21.1 #84).
public final class GameTestConfig extends CatnipConfig.Root {
	public static final GameTestConfig INSTANCE = new GameTestConfig();
	public static final ConfigId ID = new ConfigId(Testmod.MOD_ID, ConfigSide.CLIENT);

	public final ConfigValue<Boolean> topLevelToggle = b(true, "topLevelToggle", "A value at the top level.");
	public final Machines machines = nested(Machines::new, "machines", "Settings for machines.");

	public static final class Machines extends CatnipConfig.Nested {
		public final ConfigValue<Integer> rotationSpeed = i(16, 0, 256, "rotationSpeed", "How fast machines spin.");
		public final Stress stress = nested(Stress::new, "stress", "Stress settings.");

		Machines(CatnipConfig parent, String name, String comment) {
			super(parent, name, comment);
		}
	}

	public static final class Stress extends CatnipConfig.Nested {
		public final ConfigValue<Integer> stressLimit = i(1024, 0, "stressLimit", "Maximum stress before overloading.");

		Stress(CatnipConfig parent, String name, String comment) {
			super(parent, name, comment);
		}
	}

	static void register() {
		CatnipConfigRegistry.INSTANCE.register(ID, INSTANCE);
	}
}
