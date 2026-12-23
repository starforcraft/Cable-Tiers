plugins {
    id("com.refinedmods.refinedarchitect.common")
}

repositories {
    maven {
        name = "Refined Storage"
        url = uri("https://maven.creeperhost.net")
        content {
            includeGroup("com.refinedmods.refinedstorage")
        }
    }
    maven {
        url = uri("https://cursemaven.com")
        content {
            includeGroup("curse.maven")
        }
    }
}

val modVersion = providers.gradleProperty("modVersion").get()

refinedarchitect {
    version = modVersion
    common()
    testing()
    publishing {
        maven = true
    }
}

base {
    archivesName.set("cabletiers-common")
}

val minecraftVersion = providers.gradleProperty("minecraftVersion").get()
val refinedstorageVersion = providers.gradleProperty("refinedstorageVersion").get()

dependencies {
    api("com.refinedmods.refinedstorage:refinedstorage-common:${refinedstorageVersion}")

    testImplementation(libs.junit.api)
    testImplementation(libs.junit.params)
    testImplementation(libs.assertj)
    testRuntimeOnly(libs.junit.engine)
}
