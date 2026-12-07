package net.createmod.catnip.impl.fabric.service;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;

import org.jspecify.annotations.Nullable;

import fuzs.forgeconfigapiport.fabric.api.v5.ConfigRegistry;
import fuzs.forgeconfigapiport.fabric.api.v5.ModConfigEvents;
import net.createmod.catnip.api.config.CatnipConfigRegistry;
import net.createmod.catnip.api.config.ConfigId;
import net.createmod.catnip.api.config.definition.CatnipConfig;
import net.createmod.catnip.api.config.definition.ConfigValue;
import net.createmod.catnip.api.config.validator.RangeValidator;
import net.createmod.catnip.api.config.validator.Validator;
import net.createmod.catnip.impl.config.ConfigHelper;
import net.fabricmc.loader.api.FabricLoader;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.ModConfigSpec;

/// Fabric counterpart of `NeoForgeCatnipConfigRegistry`, on Forge Config API Port (bundled in Catnip),
/// which provides NeoForge's config system on Fabric, as Catnip used on 1.21.1. Writes the same TOML files
/// as NeoForge. Upstream's 26.1 version threw "NYI", which crashed every Fabric client at startup.
/// Approach as in JoseMaria04/Ponder's 26.3 Fabric port.
public final class FabricCatnipConfigRegistry implements CatnipConfigRegistry {
	private static final Map<ConfigId, CatnipConfig.Root> registeredConfigs = new ConcurrentHashMap<>();

	@Override
	public void register(ConfigId id, CatnipConfig.Root config) {
		if (!FabricLoader.getInstance().isModLoaded(id.modId())) {
			throw new IllegalArgumentException("No loaded mod with ID " + id.modId());
		}

		if (registeredConfigs.putIfAbsent(id, config) != null) {
			throw new IllegalArgumentException("Duplicate config registration with ID " + id);
		}

		ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
		List<Runnable> valueSyncers = new ArrayList<>();
		walk(builder, config, valueSyncers);
		ModConfigSpec spec = builder.build();

		// NeoForge 26.x names these LOCAL and SYNCED; the port still uses COMMON and SERVER, with the same meaning
		ModConfig.Type type = switch (id.side()) {
			case CLIENT -> ModConfig.Type.CLIENT;
			case COMMON -> ModConfig.Type.COMMON;
			case SERVER -> ModConfig.Type.SERVER;
		};

		// listeners first: client and common configs are loaded during registration
		ModConfigEvents.loading(id.modId()).register(modConfig -> {
			if (modConfig.getSpec() == spec) {
				valueSyncers.forEach(Runnable::run);
				config.onLoad();
			}
		});

		ModConfigEvents.reloading(id.modId()).register(modConfig -> {
			if (modConfig.getSpec() == spec) {
				valueSyncers.forEach(Runnable::run);
				config.onReload();
			}
		});

		ConfigRegistry.INSTANCE.register(id.modId(), type, spec);
	}

	@Override
	public Optional<CatnipConfig.Root> get(ConfigId id) {
		return Optional.ofNullable(registeredConfigs.get(id));
	}

	private static void walk(ModConfigSpec.Builder builder, CatnipConfig config, List<Runnable> valueSyncers) {
		config.values().forEach(value -> valueSyncers.add(define(builder, value)));
		config.nested().sequencedValues().forEach(nested -> walk(builder, nested, valueSyncers));
	}

	/// @return a runnable that syncs the value from the config file to Catnip when invoked
	private static <T> Runnable define(ModConfigSpec.Builder builder, ConfigValue<T> value) {
		Class<T> clazz = ConfigHelper.getActualClass(value.defaultValue);
		Predicate<Object> validator = wrapValidator(clazz, value.validator);

		builder.comment(value.comment());
		builder.comment(" Default: " + value.defaultValue);

		if (value.validator instanceof RangeValidator<?>(Number min, Number max)) {
			builder.comment(" Min: " + min);
			builder.comment(" Max: " + max);
		}

		T[] enumConstants = clazz.getEnumConstants();
		if (enumConstants != null) {
			builder.comment(" Allowed values: " + Arrays.toString(enumConstants));
		}

		ModConfigSpec.ConfigValue<T> defined = builder.define(value.path.components, () -> value.defaultValue, validator, clazz);

		// sync changes back and forth
		value.registerChangeCallback((_, newValue) -> {
			defined.set(newValue);
			defined.save();
		});

		return () -> value.set(defined.get());
	}

	private static <T> Predicate<Object> wrapValidator(Class<T> clazz, @Nullable Validator<T> validator) {
		return validator == null ? (_ -> true) : object -> {
			if (clazz.isInstance(object)) {
				T casted = clazz.cast(object);
				return validator.test(casted).isEmpty();
			}

			return false;
		};
	}
}
