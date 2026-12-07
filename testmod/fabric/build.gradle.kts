plugins {
    alias(libs.plugins.loom)
    alias(libs.plugins.configure.platform)
}

loom {
    mods.register("testmod") {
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

// Client game test (src/gametest, never in the published jars): ./gradlew :testmod-fabric:runClientGameTest
// walks the Ponder and Catnip screens and saves screenshots to build/run/clientGameTest/screenshots.
// -PtestWindow=secondary (default) | primary | default picks where the test window opens; "default" is
// Minecraft's own behaviour (main display, takes focus).
fabricApi {
    configureTests {
        createSourceSet = true
        modId = "ponder_testmod_gametest"
        enableGameTests = false
        enableClientGameTests = true
    }
}

val testWindow = providers.gradleProperty("testWindow").orElse("secondary").get()
require(testWindow in listOf("secondary", "primary", "default")) {
    "-PtestWindow must be secondary, primary or default, not '$testWindow'"
}
loom.runs.matching { it.name == "clientGameTest" }.configureEach {
    vmArg("-Dponder.test.window=$testWindow")
    // LWJGL extracts its natives to one shared %TEMP%\lwjgl_<user> folder by default; a Minecraft that is
    // already running keeps those DLLs locked, and then the test client cannot start. Give it its own folder.
    vmArg("-Dorg.lwjgl.system.SharedLibraryExtractPath=" + layout.buildDirectory.dir("run/clientGameTest/lwjgl").get().asFile.absolutePath)
}

dependencies {
    minecraft(libs.minecraft)
    implementation(libs.bundles.fabric)
    api(project(":ponder-fabric"))
    clientCompileOnly(project(":ponder-fabric", configuration = "client"))
    clientCompileOnly(project(":catnip-fabric", configuration = "client"))

    "gametestImplementation"(sourceSets.client.get().output)
    "gametestCompileOnly"(project(":ponder-fabric", configuration = "client"))
    "gametestCompileOnly"(project(":catnip-fabric", configuration = "client"))
}
