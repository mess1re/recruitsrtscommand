plugins {
    `maven-publish`
    id("dev.architectury.loom")
    id("architectury-plugin")
}

val mc = stonecutter.current.version
val loader = project.property("loom.platform").toString()
val forgeBuild = loader == "forge"
val modId = project.property("mod.id").toString()
val javaLevel = project.property("mod.java").toString().toInt()
val arch = project.property("deps.architectury").toString()
val platformSrc = rootProject.file("$loader/src/main")

group = project.property("mod.group").toString()
version = "${project.property("mod.version")}+$mc"
base { archivesName.set("$modId-$loader") }

architectury {
    platformSetupLoomIde()
    if (forgeBuild) forge() else neoForge()
}

loom {
    silentMojangMappingsLicense()
    mixin { useLegacyMixinAp.set(false) }
    if (forgeBuild) forge { mixinConfig("$modId.mixins.json") }
    runs {
        named("client") { runDirectory.set(rootProject.file("run/$mc-$loader")) }
        named("server") {
            runDirectory.set(rootProject.file("run/$mc-$loader"))
            programArguments.add("--nogui")
        }
    }
}

repositories {
    if (!forgeBuild) maven("https://maven.neoforged.net/releases/")
    if (forgeBuild) exclusiveContent {
        forRepository { maven("https://www.cursemaven.com") }
        filter { includeGroup("curse.maven") }
    }
    mavenCentral()
    maven("https://maven.architectury.dev/")
    exclusiveContent {
        forRepository { maven("https://api.modrinth.com/maven") }
        filter { includeGroup("maven.modrinth") }
    }
}

dependencies {
    minecraft("com.mojang:minecraft:$mc")
    mappings(loom.officialMojangMappings())
    val loaderVersion = project.property("deps.loader")
    if (forgeBuild) add("forge", "net.minecraftforge:forge:$loaderVersion")
    else add("neoForge", "net.neoforged:neoforge:$loaderVersion")
    modImplementation("dev.architectury:architectury-$loader:$arch")
    modImplementation("maven.modrinth:villager-recruits:${project.property("deps.recruits")}")
    if (forgeBuild) {
        modCompileOnly("maven.modrinth:immersive-aircraft:${project.property("deps.aircraft")}")
        modCompileOnly("curse.maven:immersiveaircraftscompat-1548862:${project.property("deps.aircraft_compat")}")
    }
    testImplementation("org.junit.jupiter:junit-jupiter:5.11.4")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

java {
    toolchain.languageVersion.set(JavaLanguageVersion.of(21))
    withSourcesJar()
    sourceSets.main {
        java.srcDir(platformSrc.resolve("java"))
        resources.srcDir(platformSrc.resolve("resources"))
    }
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.release.set(javaLevel)
}

tasks.test { useJUnitPlatform() }

tasks.processResources {
    val props = mapOf(
        "mod_id" to modId, "mod_name" to project.property("mod.name"),
        "mod_version" to project.property("mod.version"), "mod_license" to project.property("mod.license"),
        "mod_authors" to project.property("mod.authors"), "mod_description" to project.property("mod.description"),
        "minecraft_version_range" to "[$mc]", "recruits_version_range" to project.property("deps.recruits_range"),
        "architectury_version" to arch, "pack_format" to project.property("mod.pack"), "java_level" to javaLevel
    )
    inputs.properties(props)
    filesMatching(listOf("META-INF/*.toml", "pack.mcmeta", "$modId.mixins.json")) { expand(props) }
}

tasks.jar {
    if (forgeBuild) manifest.attributes("MixinConfigs" to "$modId.mixins.json")
    from(rootProject.file("LICENSE")) { into("META-INF") }
}

publishing {
    publications {
        create<MavenPublication>("mod") {
            groupId = "com.github.mess1re.recruitsrtscommand"
            artifactId = "$mc-$loader"
            version = project.property("mod.version").toString()
            artifact(tasks.named("remapJar"))
            artifact(tasks.named("remapSourcesJar")) { classifier = "sources" }
        }
    }
}
