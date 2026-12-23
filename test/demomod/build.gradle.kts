// A Lich mod for 1.7.10 that does nothing in the game: it fills in every field of lich.mod.json that the mods screen shows
// (icon, links, license, credits, a long description, a config screen). Its config screen has a button that crashes the
// game, to look at Lich's part of a crash report. :demomod:installDev copies it into devlaunch's Lich 1.7.10 profiles.
plugins {
    id("lich.java")
    id("dev.lich.mod")
}

lich {
    minecraft("1.7.10")
}

tasks.register<Copy>("installDev") {
    group = "lich"
    description = "Copies the demo mod into the mods folders of devlaunch's Lich 1.7.10 profiles."
    val run = rootProject.layout.projectDirectory.dir("run")
    from(tasks.named("reobfJar"))
    into(run.dir("lich-1.7.10/mods"))
    doLast {
        // Copy can only have one destination; the Forge profile's folder gets the same jar.
        val jar = destinationDir.listFiles { file -> file.name.startsWith("lich-demomod") }!!.single()
        val forgeMods = run.dir("lich-forge-1.7.10/mods").asFile
        forgeMods.mkdirs()
        jar.copyTo(forgeMods.resolve(jar.name), overwrite = true)
    }
}
