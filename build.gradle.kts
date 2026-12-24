// Base adaptada de https://github.com/nea89o/Forge1.8.9Template (Unlicense / CC0).
import org.apache.commons.lang3.SystemUtils

plugins {
    idea
    java
    id("gg.essential.loom") version "0.10.0.+"
    id("dev.architectury.architectury-pack200") version "0.1.3"
    id("com.github.johnrengelman.shadow") version "8.1.1"
}

val baseGroup: String by project
val mcVersion: String by project
val modid: String by project

group = baseGroup

java {
    toolchain.languageVersion.set(JavaLanguageVersion.of(8))
}

loom {
    launchConfigs {
        "client" {
            arg("--tweakClass", "org.spongepowered.asm.launch.MixinTweaker")
        }
    }
    runConfigs {
        "client" {
            if (SystemUtils.IS_OS_MAC_OSX) {
                vmArgs.remove("-XstartOnFirstThread")
            }
        }
        remove(getByName("server"))
    }
    forge {
        pack200Provider.set(dev.architectury.pack200.java.Pack200Adapter())
        mixinConfig("mixins.$modid.json")
    }
    mixin {
        defaultRefmapName.set("mixins.$modid.refmap.json")
    }
}

sourceSets.main {
    output.setResourcesDir(sourceSets.main.flatMap { it.java.classesDirectory })
}

repositories {
    mavenCentral()
    maven("https://repo.spongepowered.org/maven/")
}

// Dependências embutidas dentro do .jar final.
val shadowImpl: Configuration by configurations.creating {
    configurations.implementation.get().extendsFrom(this)
}

dependencies {
    minecraft("com.mojang:minecraft:1.8.9")
    mappings("de.oceanlabs.mcp:mcp_stable:22-1.8.9")
    forge("net.minecraftforge:forge:1.8.9-11.15.1.2318-1.8.9")

    shadowImpl("org.spongepowered:mixin:0.7.11-SNAPSHOT") {
        isTransitive = false
    }
    annotationProcessor("org.spongepowered:mixin:0.8.5-SNAPSHOT")
}

tasks.withType(JavaCompile::class) {
    options.encoding = "UTF-8"
}

// A task "runClient" do Loom 0.10 falha na validação do Gradle 8 (propriedade "main"
// sem anotação). "runGame" abre o jogo com a mesma configuração numa task JavaExec comum.
tasks.register<JavaExec>("runGame") {
    group = "loom"
    description = "Abre o Minecraft de desenvolvimento com o client."

    val loomRun = tasks.getByName<net.fabricmc.loom.task.RunGameTask>("runClient")
    dependsOn(loomRun.dependsOn)
    dependsOn(tasks.classes)

    classpath = loomRun.classpath
    mainClass.set(provider { loomRun.main })
    jvmArgs = loomRun.jvmArgs
    args = loomRun.args
    javaLauncher.set(javaToolchains.launcherFor(java.toolchain))
    workingDir = file("run")
    doFirst { workingDir.mkdirs() }
}

// Servidor de equipe: roda a partir das mesmas fontes, sem abrir o jogo.
tasks.register<JavaExec>("runStaffServer") {
    group = "yin"
    description = "Inicia o servidor de equipe neste computador."
    classpath = sourceSets.main.get().runtimeClasspath
    mainClass.set("com.yinclient.staff.server.ServerMain")
    javaLauncher.set(javaToolchains.launcherFor(java.toolchain))
    standardInput = System.`in`
    workingDir = file("run")
    doFirst { workingDir.mkdirs() }
}

// Testes de integração do chat global: sobe o servidor neste computador e conversa com ele.
tasks.register<JavaExec>("testeChat") {
    group = "yin"
    description = "Testa autenticação, mensagens e moderação do chat global."
    classpath = sourceSets.test.get().runtimeClasspath
    mainClass.set("com.yinclient.staff.server.ChatServerTest")
    javaLauncher.set(javaToolchains.launcherFor(java.toolchain))
    jvmArgs("-Dfile.encoding=UTF-8")
}

tasks.register<JavaExec>("testePerfis") {
    group = "yin"
    description = "Testa o perfil automático por servidor."
    classpath = sourceSets.test.get().runtimeClasspath
    mainClass.set("com.yinclient.profile.ServerProfileTest")
    javaLauncher.set(javaToolchains.launcherFor(java.toolchain))
    jvmArgs("-Dfile.encoding=UTF-8")
}

tasks.register<JavaExec>("testeJanelas") {
    group = "yin"
    description = "Testa os chats à parte."
    classpath = sourceSets.test.get().runtimeClasspath
    mainClass.set("com.yinclient.staff.client.ChatWindowsTest")
    javaLauncher.set(javaToolchains.launcherFor(java.toolchain))
    jvmArgs("-Dfile.encoding=UTF-8")
}

// Sem JUnit, estes são os testes do projeto: rodam junto do `build`.
tasks.named("check") {
    dependsOn("testeChat", "testePerfis", "testeJanelas")
}

// Pacote do servidor para uma hospedagem de sites (Discloud): só o servidor e o Gson.
val servidorJar = tasks.register<org.gradle.jvm.tasks.Jar>("servidorJar") {
    group = "yin"
    destinationDirectory.set(layout.buildDirectory.dir("discloud"))
    archiveFileName.set("app.jar")
    dependsOn(tasks.classes)
    from(sourceSets.main.get().java.classesDirectory) {
        include("com/yinclient/staff/common/**", "com/yinclient/staff/server/**")
    }
    from({
        configurations.compileClasspath.get().filter { it.name.startsWith("gson-") }.map { zipTree(it) }
    }) {
        include("com/google/gson/**")
    }
    manifest.attributes["Main-Class"] = "com.yinclient.staff.server.CloudMain"
}

tasks.register<Zip>("pacoteDiscloud") {
    group = "yin"
    description = "Gera o .zip do servidor para enviar à Discloud. Use -Psubdominio=nome."
    destinationDirectory.set(layout.buildDirectory.dir("discloud"))
    archiveFileName.set("yinclient-servidor.zip")
    val subdomain = (findProperty("subdominio") as String?) ?: "yinclient"
    inputs.property("subdominio", subdomain)
    from(servidorJar)
    from("servidor/discloud.config") {
        filter { line: String -> line.replace("SUBDOMINIO", subdomain) }
    }
}

tasks.withType(org.gradle.jvm.tasks.Jar::class).matching { it.name != "servidorJar" }.configureEach {
    archiveBaseName.set(modid)
    manifest.attributes.run {
        this["FMLCorePluginContainsFMLMod"] = "true"
        this["ForceLoadAsMod"] = "true"
        this["TweakClass"] = "org.spongepowered.asm.launch.MixinTweaker"
        this["MixinConfigs"] = "mixins.$modid.json"
    }
}

tasks.processResources {
    inputs.property("version", project.version)
    inputs.property("mcversion", mcVersion)
    inputs.property("modid", modid)
    inputs.property("basePackage", baseGroup)

    filesMatching(listOf("mcmod.info", "mixins.$modid.json")) {
        expand(inputs.properties)
    }
}

val remapJar by tasks.named<net.fabricmc.loom.task.RemapJarTask>("remapJar") {
    archiveClassifier.set("")
    from(tasks.shadowJar)
    input.set(tasks.shadowJar.get().archiveFile)
}

tasks.jar {
    archiveClassifier.set("without-deps")
    destinationDirectory.set(layout.buildDirectory.dir("intermediates"))
}

tasks.shadowJar {
    destinationDirectory.set(layout.buildDirectory.dir("intermediates"))
    archiveClassifier.set("non-obfuscated-with-deps")
    configurations = listOf(shadowImpl)
}

tasks.assemble.get().dependsOn(tasks.remapJar)

// O atualizador compara YinClient.VERSION com a release: diferente do build, baixa para sempre.
require(file("src/main/java/com/yinclient/YinClient.java").readText().contains("VERSION = \"$version\"")) {
    "YinClient.VERSION precisa ser $version, como no gradle.properties."
}
