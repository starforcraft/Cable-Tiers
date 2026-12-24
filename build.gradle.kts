import me.modmuss50.mpp.PublishModTask

plugins {
    id("com.refinedmods.refinedarchitect.root")
    id("com.refinedmods.refinedarchitect.base")
    id("me.modmuss50.mod-publish-plugin") version "2.1.1"
}

refinedarchitect {

}

val runRequiredTests = tasks.register("runRequiredTests") {
    group = LifecycleBasePlugin.VERIFICATION_GROUP
    description = "Runs tests required before building or publishing Cable Tiers."

    dependsOn(":common:test")
}

tasks.withType<PublishModTask>().configureEach {
    dependsOn(runRequiredTests)
}

tasks.named("build") {
    dependsOn(runRequiredTests)
}

val modVersion = providers.gradleProperty("modVersion").get()
val minecraftVersion = providers.gradleProperty("minecraftVersion").get()
val currentChangelog = providers.gradleProperty("currentChangelog").get()

publishMods {
    version = modVersion
    changelog = currentChangelog
    type = STABLE

    val cfOptions = curseforgeOptions {
        accessToken = providers.environmentVariable("CURSEFORGE_TOKEN")
        projectId = "454382"
        minecraftVersions.add(minecraftVersion)
        client = true
        server = true
    }

    val mrOptions = modrinthOptions {
        accessToken = providers.environmentVariable("MODRINTH_TOKEN")
        projectId = "UsLNxQgK"
        displayName = "Cable Tiers $modVersion"
        minecraftVersions.add(minecraftVersion)
    }

    curseforge("curseforgeFabric") {
        from(cfOptions)
        file(project(":fabric"))
        modLoaders.add("fabric")
        displayName = file.map { it.asFile.name }
        requires("refined-storage", "fabric-api")
    }

    curseforge("curseforgeNeoforge") {
        from(cfOptions)
        file(project(":neoforge"))
        modLoaders.add("neoforge")
        displayName = file.map { it.asFile.name }
        requires("refined-storage")
    }

    modrinth("modrinthFabric") {
        from(mrOptions)
        file(project(":fabric"))
        modLoaders.add("fabric")
        requires("refined-storage", "fabric-api")
    }

    modrinth("modrinthNeoforge") {
        from(mrOptions)
        file(project(":neoforge"))
        modLoaders.add("neoforge")
        requires("refined-storage")
    }
}

subprojects {
    group = "com.ultramega.cabletiers"
}