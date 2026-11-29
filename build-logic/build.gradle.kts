plugins {
    `kotlin-dsl`
}

dependencies {
    implementation(localGroovy())
}

gradlePlugin {
    plugins {
        register("tendTokens") {
            id = "tend.tokens"
            implementationClass = "TendTokensPlugin"
        }
    }
}
