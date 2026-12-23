// Lich's API for Minecraft 1.7.10: the events that carry game types, KeyBindings, and the hooks (Mixins on the
// game, woven only for hooks a loaded mod asks for) that fire them, with and without Forge (DOCS.md §5.2).
// Built against vanilla 1.7.10 with MCP names and reobfuscated to SRG by the dev.lich.mod plugin.
plugins {
    id("lich.java")
    id("dev.lich.mod")
}

lich {
    minecraft("1.7.10")
    mixinRefmap("lich.hooks.refmap.json")
}

// The few Forge classes the Forge-only hooks name (GuiIngameForge, RenderGameOverlayEvent), as compile-time stubs: Lich never
// depends on Forge, and the Mixins only apply when Forge is there.
val forgeStubs = sourceSets.create("forgeStubs")

// Events whose source is the same for 1.7.10 and 1.8.9, compiled against each version's game.
sourceSets.main {
    java.srcDir("../../shared/api/src/main/java")
    resources.srcDir("../../shared/api/src/main/resources")
}

dependencies {
    api(project(":api"))
    implementation(project(":loader"))
    // The mod count the mods screen shows. A class loader exclusion, like the loader: one copy at runtime.
    compileOnly(project(":shared-compat-mc"))
    compileOnly(forgeStubs.output)
    "forgeStubsCompileOnly"(lich.minecraftClasspath)
}
