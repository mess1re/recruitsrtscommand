plugins {
    id("dev.kikugie.stonecutter")
    id("dev.architectury.loom") version "1.17-SNAPSHOT" apply false
    id("architectury-plugin") version "3.5-SNAPSHOT" apply false
}

stonecutter active "1.20.1"

subprojects {
    extra["loom.platform"] = when (name) {
        "1.20.1" -> "forge"
        "1.21.1" -> "neoforge"
        else -> error("No loader for $name")
    }
}

stonecutter parameters {
    properties { tags(current.version) }
    replacements {
        string(current.parsed >= "1.21") {
            replace("net.minecraftforge.common.ForgeConfigSpec", "net.neoforged.neoforge.common.ModConfigSpec")
            replace("ForgeConfigSpec", "ModConfigSpec")
            replace("net.minecraftforge.event.entity.", "net.neoforged.neoforge.event.entity.")
            replace("net.minecraftforge.eventbus.api.SubscribeEvent", "net.neoforged.bus.api.SubscribeEvent")
        }
    }
}
