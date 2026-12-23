// Fixes to Minecraft that are the same in 1.7.10 and 1.8.9 (same code, same SRG names). The version
// modules register the ones that apply to them. ClassPatches until Lich has Mixin (Phase 4).
plugins {
    id("lich.java")
}

dependencies {
    implementation(project(":transform"))
    // The Lich mod count in the branding. The loader is a class loader exclusion: one copy at runtime.
    compileOnly(project(":loader"))
    testRuntimeOnly(project(":loader"))
    // The game's log4j, from its class path at runtime.
    compileOnly(libs.log4j.api.legacy)
    // Lich's logo on Forge's loading screen; the calls are the same in LWJGL 2.
    compileOnly(libs.lwjgl3.asProvider())
    compileOnly(libs.lwjgl3.opengl)
    testRuntimeOnly(libs.log4j.api.legacy)
    testImplementation(libs.asm)
    testImplementation(libs.asm.tree)
}
