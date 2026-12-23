import net.neoforged.moddevgradle.dsl.NeoForgeExtension as NeoForge

plugins {
    id("com.refinedmods.refinedarchitect.neoforge")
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
        name = "Modmaven"
        url = uri("https://modmaven.dev/")
        content {
            includeGroup("mekanism")
            includeGroup("dev.technici4n")
        }
    }
    maven {
        url = uri("https://cursemaven.com")
        content {
            includeGroup("curse.maven")
        }
    }
    maven {
        url = uri("https://maven.blamejared.com/")
    }
    maven {
        url = uri("https://maven.theillusivec4.top/")
        content {
            includeGroup("top.theillusivec4.curios")
        }
    }
    maven {
        name = "GeckoLib"
        url = uri("https://dl.cloudsmith.io/public/geckolib3/geckolib/maven/")
        content {
            includeGroup("software.bernie.geckolib")
        }
    }
    maven {
        name = "TerraBlender"
        url = uri("https://maven.minecraftforge.net")
    }
    maven {
        url = uri("https://api.modrinth.com/maven")
    }
}

val modVersion = providers.gradleProperty("modVersion").get()

refinedarchitect {
    modId = "cabletiers"
    version = modVersion
    neoForge()
    dataGeneration(project(":common"))
}

base {
    archivesName.set("cabletiers-neoforge")
}

val minecraftVersion = providers.gradleProperty("minecraftVersion").get()
val refinedstorageVersion = providers.gradleProperty("refinedstorageVersion").get()
//val refinedstorageMekanismIntegrationVersion = providers.gradleProperty("refinedstorageMekanismIntegrationVersion").get()
//val mekanismVersion = providers.gradleProperty("mekanismVersion").get()
val refinedTypesVersion = providers.gradleProperty("refinedTypesVersion").get()
//val grandPowerVersion = providers.gradleProperty("grandPowerVersion").get()
//val arsNouveauVersion = providers.gradleProperty("arsNouveauVersion").get()
//val industrialForegoingVersion = providers.gradleProperty("industrialForegoingVersion").get()
//val industrialForegoingSoulsVersion = providers.gradleProperty("industrialForegoingSoulsVersion").get()
val jadeVersionNeoForge = providers.gradleProperty("jadeVersionNeoForge").get()

val commonJava = configurations.named("commonJava")
val commonResources = configurations.named("commonResources")

dependencies {
    compileOnly(project(":common"))
    commonJava(project(path = ":common", configuration = "commonJava"))
    commonResources(project(path = ":common", configuration = "commonResources"))
    api("com.refinedmods.refinedstorage:refinedstorage-neoforge:${refinedstorageVersion}")

//    compileOnly("com.refinedmods.refinedstorage:refinedstorage-mekanism-integration:${refinedstorageMekanismIntegrationVersion}")  {
//        isTransitive = false
//    }
//    compileOnly("mekanism:Mekanism:${mekanismVersion}")
    implementation("curse.maven:refined-types-1327983:${refinedTypesVersion}")

//    implementation("com.hollingsworth.ars_nouveau:ars_nouveau-${minecraftVersion}:${arsNouveauVersion}")
//    implementation("com.buuz135:industrialforegoing:1.21-${industrialForegoingVersion}")
//    implementation("curse.maven:industrial-foregoing-souls-904394:${industrialForegoingSoulsVersion}")
    runtimeOnly("maven.modrinth:jade:${jadeVersionNeoForge}+neoforge");
}

