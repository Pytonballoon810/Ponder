plugins {
    alias(libs.plugins.loom)
    alias(libs.plugins.configure.platform)
}

loom {
    accessWidenerPath = file("src/main/resources/catnip.accesswidener")

    mods.register("catnip") {
        sourceSet(sourceSets.main.get())
        sourceSet(sourceSets.client.get())
    }

    runs {
        named("server") {
            runDirectory = file("run/server")
        }

        configureEach {
            generateRunConfig = true
            jvmArguments.add("-Dmixin.debug.export=true")
            jvmArguments.add("-XX:+IgnoreUnrecognizedVMOptions")
            jvmArguments.add("-XX:+AllowEnhancedClassRedefinition")
        }
    }
}

dependencies {
    minecraft(libs.minecraft)
    implementation(libs.bundles.fabric)

    // Catnip's Fabric config registry needs it; bundled (jar-in-jar) so players need no extra download.
    api(libs.forge.config.api.port)
    include(libs.forge.config.api.port)

    compileOnly(libs.flywheel.fabric) {
        capabilities {
            requireFeature("api")
        }
    }
    // No Flywheel build for 26.3 yet. Ponder runs without it; only Create needs it.
    // runtimeOnly(libs.flywheel.fabric)
}
