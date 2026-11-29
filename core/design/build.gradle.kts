import com.android.build.api.variant.LibraryAndroidComponentsExtension

plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.compose)
    id("tend.tokens")
}

android {
    namespace = "com.norgrove.tend.design"
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }
    defaultConfig {
        minSdk = 34
    }
    buildFeatures {
        compose = true
    }
}

kotlin {
    jvmToolchain(21)
}

// The tokens are generated from design-system/tokens.json on every build.
extensions.configure<LibraryAndroidComponentsExtension> {
    onVariants { variant ->
        variant.sources.kotlin?.addGeneratedSourceDirectory(
            tasks.named<GenerateTendTokensTask>("generateTendTokens"),
            GenerateTendTokensTask::outputDir,
        )
    }
}

dependencies {
    api(platform(libs.compose.bom))
    api(libs.compose.ui)
    api(libs.compose.ui.graphics)
    api(libs.compose.foundation)
    api(libs.compose.animation)
    api(libs.compose.material3)
    api(libs.compose.ui.tooling.preview)
    debugImplementation(libs.compose.ui.tooling)
}
